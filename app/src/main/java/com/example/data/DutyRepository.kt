package com.example.data

import com.example.domain.DutySummaryCounts
import com.example.domain.DutyTimeUtils
import com.example.domain.OverlapWarning
import com.example.domain.RegisterStatus
import com.example.domain.ShiftType
import kotlinx.coroutines.flow.Flow

class DutyRepository(private val dao: DutyDao) {

    fun observeEmployees(): Flow<List<EmployeeEntity>> = dao.observeActiveEmployees()

    fun observeRegister(dateIso: String): Flow<DutyRegisterEntity?> = dao.observeRegister(dateIso)

    fun observeAllocations(dateIso: String): Flow<List<DutyAllocationEntity>> =
        dao.observeAllocationsForDate(dateIso)

    fun observeOvertime(dateIso: String): Flow<List<OvertimeEntryEntity>> =
        dao.observeOvertimeForDate(dateIso)

    fun observeAllRegisterSummaries(): Flow<List<DutyRegisterSummaryRow>> =
        dao.observeAllRegisterSummaries()

    suspend fun ensureDefaultEmployeesSeeded() {
        AppDatabase.seedDefaultEmployees(dao)
    }

    /**
     * Ensures a register row and allocation rows exist for all active employees on [dateIso].
     * Safe and idempotent: existing assignments are never overwritten.
     */
    suspend fun ensureRegisterForDate(dateIso: String): DutyRegisterEntity {
        ensureDefaultEmployeesSeeded()
        val now = System.currentTimeMillis()
        val existing = dao.getRegisterOnce(dateIso)
        val register = existing ?: DutyRegisterEntity(
            dateIso = dateIso,
            status = RegisterStatus.DRAFT.code,
            createdAt = now,
            updatedAt = now,
        ).also {
            dao.insertRegisterIgnore(it)
        }

        // Only auto-add missing active employees for drafts (or brand-new registers).
        if (existing == null || RegisterStatus.fromCode(register.status) == RegisterStatus.DRAFT) {
            val employees = dao.getActiveEmployeesOnce()
            val missing = employees.map { emp ->
                DutyAllocationEntity(
                    dateIso = dateIso,
                    employeeId = emp.id,
                    serialNumber = emp.serialNumber,
                    employeeName = emp.name,
                    designation = emp.designation,
                    shiftCode = ShiftType.UNASSIGNED.code,
                    startTime = "",
                    endTime = "",
                    location = "",
                    extendsNextDay = false,
                )
            }
            dao.insertAllocationsIgnore(missing)
        }

        return dao.getRegisterOnce(dateIso) ?: register
    }

    suspend fun updateAllocationShift(
        allocation: DutyAllocationEntity,
        newShift: ShiftType,
    ) {
        when (newShift) {
            ShiftType.REST -> dao.updateAllocationShiftFields(
                id = allocation.id,
                shiftCode = ShiftType.REST.code,
                startTime = "REST",
                endTime = "REST",
                locationValue = "REST",
                resetLocation = 1,
                extendsNextDay = false,
            )

            ShiftType.UNASSIGNED -> dao.updateAllocationShiftFields(
                id = allocation.id,
                shiftCode = ShiftType.UNASSIGNED.code,
                startTime = "",
                endTime = "",
                locationValue = "",
                resetLocation = 1,
                extendsNextDay = false,
            )

            else -> dao.updateAllocationShiftFields(
                id = allocation.id,
                shiftCode = newShift.code,
                startTime = newShift.startDisplay,
                endTime = newShift.endDisplay,
                locationValue = "",
                resetLocation = 0,
                extendsNextDay = newShift.extendsNextDay,
            )
        }
        touchRegisterUpdated(allocation.dateIso)
    }

    suspend fun updateAllocationLocation(
        allocation: DutyAllocationEntity,
        newLocation: String,
    ) {
        dao.updateAllocationLocationField(allocation.id, newLocation)
        touchRegisterUpdated(allocation.dateIso)
    }

    /**
     * Copies shift & location allocations from the most recent earlier date into [targetDateIso].
     * Returns the source dateIso copied from, or null if no earlier register exists.
     */
    suspend fun copyPreviousDayInto(targetDateIso: String): String? {
        val previous = dao.getPreviousRegisterBefore(targetDateIso) ?: return null
        val prevAllocations = dao.getAllocationsForDateOnce(previous.dateIso)
        if (prevAllocations.isEmpty()) return null

        ensureRegisterForDate(targetDateIso)
        val currentAllocations = dao.getAllocationsForDateOnce(targetDateIso)
        val prevByEmployeeId = prevAllocations.associateBy { it.employeeId }

        val updatedList = currentAllocations.map { current ->
            val source = prevByEmployeeId[current.employeeId] ?: return@map current
            val shift = ShiftType.fromCode(source.shiftCode)
            current.copy(
                shiftCode = shift.code,
                startTime = when (shift) {
                    ShiftType.REST -> "REST"
                    ShiftType.UNASSIGNED -> ""
                    else -> shift.startDisplay
                },
                endTime = when (shift) {
                    ShiftType.REST -> "REST"
                    ShiftType.UNASSIGNED -> ""
                    else -> shift.endDisplay
                },
                location = if (shift == ShiftType.REST) "REST" else source.location,
                extendsNextDay = shift.extendsNextDay,
            )
        }

        dao.upsertAllocations(updatedList)
        touchRegisterUpdated(targetDateIso)
        return previous.dateIso
    }

    suspend fun addOvertimeEntry(
        dateIso: String,
        employee: EmployeeEntity,
        startMinutes: Int,
        endMinutes: Int,
        location: String,
        notes: String = "",
    ): Long {
        ensureRegisterForDate(dateIso)
        val id = dao.insertOvertime(
            OvertimeEntryEntity(
                dateIso = dateIso,
                employeeId = employee.id,
                employeeName = employee.name,
                designation = employee.designation,
                startMinutes = startMinutes,
                endMinutes = endMinutes,
                location = location,
                extendsNextDay = DutyTimeUtils.isOvernightRange(startMinutes, endMinutes),
                notes = notes.trim(),
            ),
        )
        touchRegisterUpdated(dateIso)
        return id
    }

    suspend fun updateOvertimeEntry(
        existing: OvertimeEntryEntity,
        employee: EmployeeEntity,
        startMinutes: Int,
        endMinutes: Int,
        location: String,
        notes: String = "",
    ) {
        dao.updateOvertime(
            existing.copy(
                employeeId = employee.id,
                employeeName = employee.name,
                designation = employee.designation,
                startMinutes = startMinutes,
                endMinutes = endMinutes,
                location = location,
                extendsNextDay = DutyTimeUtils.isOvernightRange(startMinutes, endMinutes),
                notes = notes.trim(),
            ),
        )
        touchRegisterUpdated(existing.dateIso)
    }

    suspend fun deleteOvertimeEntry(entry: OvertimeEntryEntity) {
        dao.deleteOvertimeById(entry.id)
        touchRegisterUpdated(entry.dateIso)
    }

    suspend fun publishRegister(dateIso: String) {
        val now = System.currentTimeMillis()
        val register = ensureRegisterForDate(dateIso)
        dao.updateRegister(
            register.copy(
                status = RegisterStatus.PUBLISHED.code,
                updatedAt = now,
                publishedAt = now,
            ),
        )
    }

    suspend fun updateEmployee(
        employee: EmployeeEntity,
        activeDateIsoForDraftSync: String? = null,
    ) {
        dao.updateEmployee(employee)
        if (activeDateIsoForDraftSync != null) {
            val reg = dao.getRegisterOnce(activeDateIsoForDraftSync)
            if (reg != null && RegisterStatus.fromCode(reg.status) == RegisterStatus.DRAFT) {
                dao.syncEmployeeSnapshotInDraft(
                    dateIso = activeDateIsoForDraftSync,
                    employeeId = employee.id,
                    serialNumber = employee.serialNumber,
                    name = employee.name,
                    designation = employee.designation,
                )
                dao.syncOvertimeSnapshotInDraft(
                    dateIso = activeDateIsoForDraftSync,
                    employeeId = employee.id,
                    name = employee.name,
                    designation = employee.designation,
                )
            }
        }
    }

    suspend fun addEmployee(
        serialNumber: Int,
        name: String,
        designation: String,
        activeDateIsoForDraftSync: String? = null,
    ): Long {
        val existingCodes = dao.getAllEmployeesOnce()
            .mapNotNull { it.employeeCode.ifBlank { null } }
            .toSet()
        var candidateNum = serialNumber.coerceAtLeast(1)
        var code = com.example.domain.DutyConstants.formatEmployeeCode(candidateNum)
        while (code in existingCodes) {
            candidateNum++
            code = com.example.domain.DutyConstants.formatEmployeeCode(candidateNum)
        }
        val newId = dao.insertEmployee(
            EmployeeEntity(
                serialNumber = serialNumber,
                name = name.trim(),
                designation = designation.trim(),
                isActive = true,
                employeeCode = code,
            ),
        )
        if (activeDateIsoForDraftSync != null) {
            val reg = dao.getRegisterOnce(activeDateIsoForDraftSync)
            if (reg != null && RegisterStatus.fromCode(reg.status) == RegisterStatus.DRAFT) {
                ensureRegisterForDate(activeDateIsoForDraftSync)
            }
        }
        return newId
    }

    suspend fun updateEmployeeLink(id: Int, linkedUid: String?, linkedEmail: String?) {
        dao.updateEmployeeLink(id, linkedUid?.trim()?.ifBlank { null }, linkedEmail?.trim()?.ifBlank { null })
    }

    suspend fun getAllEmployeesOnce(): List<EmployeeEntity> = dao.getAllEmployeesOnce()

    suspend fun getAllRegistersOnce(): List<DutyRegisterEntity> = dao.getAllRegistersOnce()

    suspend fun getAllAllocationsOnce(): List<DutyAllocationEntity> = dao.getAllAllocationsOnce()

    suspend fun getAllOvertimeOnce(): List<OvertimeEntryEntity> = dao.getAllOvertimeOnce()

    suspend fun getRegisterOnce(dateIso: String): DutyRegisterEntity? = dao.getRegisterOnce(dateIso)

    suspend fun getAllocationsForDateOnce(dateIso: String): List<DutyAllocationEntity> =
        dao.getAllocationsForDateOnce(dateIso)

    suspend fun getOvertimeForDateOnce(dateIso: String): List<OvertimeEntryEntity> =
        dao.getOvertimeForDateOnce(dateIso)

    /**
     * Soft-deletes an employee so past published duty sheets keep their historical snapshot.
     * Removes the employee from any active DRAFT register so daily headcount stays accurate.
     */
    suspend fun deleteEmployee(
        employee: EmployeeEntity,
        activeDateIsoForDraftSync: String? = null,
    ) {
        dao.deactivateEmployee(employee.id)
        if (activeDateIsoForDraftSync != null) {
            val reg = dao.getRegisterOnce(activeDateIsoForDraftSync)
            if (reg != null && RegisterStatus.fromCode(reg.status) == RegisterStatus.DRAFT) {
                dao.deleteAllocationForEmployeeInDate(activeDateIsoForDraftSync, employee.id)
                dao.deleteOvertimeForEmployeeInDate(activeDateIsoForDraftSync, employee.id)
                touchRegisterUpdated(activeDateIsoForDraftSync)
            }
        }
    }

    suspend fun saveDraft(dateIso: String): DutyRegisterEntity {
        val reg = ensureRegisterForDate(dateIso)
        val updated = reg.copy(updatedAt = System.currentTimeMillis())
        dao.updateRegister(updated)
        return updated
    }

    private suspend fun touchRegisterUpdated(dateIso: String) {
        val reg = dao.getRegisterOnce(dateIso) ?: return
        dao.updateRegister(reg.copy(updatedAt = System.currentTimeMillis()))
    }

    companion object {
        fun computeOverlapWarnings(
            allocations: List<DutyAllocationEntity>,
            overtimeEntries: List<OvertimeEntryEntity>,
        ): List<OverlapWarning> {
            val byEmployee = allocations.associateBy { it.employeeId }
            return overtimeEntries.mapNotNull { ot ->
                val regular = byEmployee[ot.employeeId] ?: return@mapNotNull null
                val shift = ShiftType.fromCode(regular.shiftCode)
                if (!shift.isWorkingShift) return@mapNotNull null
                if (DutyTimeUtils.doesShiftOverlapOt(shift, ot.startMinutes, ot.endMinutes)) {
                    OverlapWarning(
                        otEntryId = ot.id,
                        employeeId = ot.employeeId,
                        employeeName = ot.employeeName,
                        message = "${ot.employeeName}: OT (${DutyTimeUtils.formatTimeRange(ot.startMinutes, ot.endMinutes)}) overlaps ${shift.label} (${shift.timingRangeText}).",
                    )
                } else {
                    null
                }
            }
        }

        fun computeSummary(
            allocations: List<DutyAllocationEntity>,
            overtimeEntries: List<OvertimeEntryEntity>,
            warnings: List<OverlapWarning>,
        ): DutySummaryCounts {
            var s1 = 0
            var s2 = 0
            var s3 = 0
            var rest = 0
            var unassigned = 0
            var missingLocation = 0
            allocations.forEach { a ->
                when (ShiftType.fromCode(a.shiftCode)) {
                    ShiftType.SHIFT_1 -> {
                        s1++
                        if (a.location.isBlank() || a.location == "REST") missingLocation++
                    }
                    ShiftType.SHIFT_2 -> {
                        s2++
                        if (a.location.isBlank() || a.location == "REST") missingLocation++
                    }
                    ShiftType.SHIFT_3 -> {
                        s3++
                        if (a.location.isBlank() || a.location == "REST") missingLocation++
                    }
                    ShiftType.REST -> rest++
                    ShiftType.UNASSIGNED -> unassigned++
                }
            }
            return DutySummaryCounts(
                totalEmployees = allocations.size,
                assignedCount = allocations.size - unassigned,
                unassignedCount = unassigned,
                missingLocationCount = missingLocation,
                shift1Count = s1,
                shift2Count = s2,
                shift3Count = s3,
                restCount = rest,
                otCount = overtimeEntries.size,
                overlapWarningCount = warnings.size,
            )
        }
    }
}
