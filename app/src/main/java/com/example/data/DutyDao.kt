package com.example.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface DutyDao {
    // --- Employees ---
    @Query("SELECT * FROM employees WHERE isActive = 1 ORDER BY serialNumber ASC, id ASC")
    fun observeActiveEmployees(): Flow<List<EmployeeEntity>>

    @Query("SELECT * FROM employees WHERE isActive = 1 ORDER BY serialNumber ASC, id ASC")
    suspend fun getActiveEmployeesOnce(): List<EmployeeEntity>

    @Query("SELECT * FROM employees ORDER BY serialNumber ASC, id ASC")
    suspend fun getAllEmployeesOnce(): List<EmployeeEntity>

    @Query("SELECT COUNT(*) FROM employees")
    suspend fun getEmployeeCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEmployees(employees: List<EmployeeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEmployee(employee: EmployeeEntity): Long

    @Update
    suspend fun updateEmployee(employee: EmployeeEntity)

    @Query("UPDATE employees SET linkedUid = :linkedUid, linkedEmail = :linkedEmail WHERE id = :id")
    suspend fun updateEmployeeLink(id: Int, linkedUid: String?, linkedEmail: String?)

    @Query("UPDATE employees SET name = :newName WHERE name = :oldName")
    suspend fun renameEmployeeName(oldName: String, newName: String)

    @Query("UPDATE duty_allocations SET employeeName = :newName WHERE employeeName = :oldName")
    suspend fun renameEmployeeInAllocations(oldName: String, newName: String)

    @Query("UPDATE overtime_entries SET employeeName = :newName WHERE employeeName = :oldName")
    suspend fun renameEmployeeInOvertime(oldName: String, newName: String)

    @Query("UPDATE employees SET isActive = 0 WHERE id = :id")
    suspend fun deactivateEmployee(id: Int)

    @Query("SELECT * FROM duty_registers ORDER BY dateIso DESC")
    suspend fun getAllRegistersOnce(): List<DutyRegisterEntity>

    @Query("SELECT * FROM duty_allocations ORDER BY dateIso DESC, serialNumber ASC, id ASC")
    suspend fun getAllAllocationsOnce(): List<DutyAllocationEntity>

    @Query("SELECT * FROM overtime_entries ORDER BY dateIso DESC, startMinutes ASC, id ASC")
    suspend fun getAllOvertimeOnce(): List<OvertimeEntryEntity>

    @Query("DELETE FROM duty_allocations WHERE dateIso = :dateIso AND employeeId = :employeeId")
    suspend fun deleteAllocationForEmployeeInDate(dateIso: String, employeeId: Int)

    @Query("DELETE FROM overtime_entries WHERE dateIso = :dateIso AND employeeId = :employeeId")
    suspend fun deleteOvertimeForEmployeeInDate(dateIso: String, employeeId: Int)

    // --- Registers ---
    @Query("SELECT * FROM duty_registers WHERE dateIso = :dateIso LIMIT 1")
    fun observeRegister(dateIso: String): Flow<DutyRegisterEntity?>

    @Query("SELECT * FROM duty_registers WHERE dateIso = :dateIso LIMIT 1")
    suspend fun getRegisterOnce(dateIso: String): DutyRegisterEntity?

    @Query("SELECT * FROM duty_registers WHERE dateIso < :beforeDateIso ORDER BY dateIso DESC LIMIT 1")
    suspend fun getPreviousRegisterBefore(beforeDateIso: String): DutyRegisterEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRegisterIgnore(register: DutyRegisterEntity): Long

    @Update
    suspend fun updateRegister(register: DutyRegisterEntity)

    @Query(
        """
        SELECT
            r.dateIso AS dateIso,
            r.status AS status,
            r.updatedAt AS updatedAt,
            r.publishedAt AS publishedAt,
            SUM(CASE WHEN a.shiftCode = 'SHIFT_1' THEN 1 ELSE 0 END) AS shift1Count,
            SUM(CASE WHEN a.shiftCode = 'SHIFT_2' THEN 1 ELSE 0 END) AS shift2Count,
            SUM(CASE WHEN a.shiftCode = 'SHIFT_3' THEN 1 ELSE 0 END) AS shift3Count,
            SUM(CASE WHEN a.shiftCode = 'REST' THEN 1 ELSE 0 END) AS restCount,
            SUM(CASE WHEN a.shiftCode = 'UNASSIGNED' THEN 1 ELSE 0 END) AS unassignedCount,
            (SELECT COUNT(*) FROM overtime_entries o WHERE o.dateIso = r.dateIso) AS otCount
        FROM duty_registers r
        LEFT JOIN duty_allocations a ON a.dateIso = r.dateIso
        GROUP BY r.dateIso
        ORDER BY r.dateIso DESC
        """,
    )
    fun observeAllRegisterSummaries(): Flow<List<DutyRegisterSummaryRow>>

    // --- Duty Allocations ---
    @Query("SELECT * FROM duty_allocations WHERE dateIso = :dateIso ORDER BY serialNumber ASC, id ASC")
    fun observeAllocationsForDate(dateIso: String): Flow<List<DutyAllocationEntity>>

    @Query("SELECT * FROM duty_allocations WHERE dateIso = :dateIso ORDER BY serialNumber ASC, id ASC")
    suspend fun getAllocationsForDateOnce(dateIso: String): List<DutyAllocationEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllocationsIgnore(allocations: List<DutyAllocationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllocations(allocations: List<DutyAllocationEntity>)

    @Update
    suspend fun updateAllocation(allocation: DutyAllocationEntity)

    @Query(
        """
        UPDATE duty_allocations
        SET shiftCode = :shiftCode,
            startTime = :startTime,
            endTime = :endTime,
            location = CASE WHEN :resetLocation = 1 THEN :locationValue WHEN location = 'REST' THEN '' ELSE location END,
            extendsNextDay = :extendsNextDay
        WHERE id = :id
        """,
    )
    suspend fun updateAllocationShiftFields(
        id: Int,
        shiftCode: String,
        startTime: String,
        endTime: String,
        locationValue: String,
        resetLocation: Int,
        extendsNextDay: Boolean,
    )

    @Query(
        """
        UPDATE duty_allocations
        SET location = :newLocation
        WHERE id = :id AND shiftCode != 'REST'
        """,
    )
    suspend fun updateAllocationLocationField(id: Int, newLocation: String)

    @Query("UPDATE duty_allocations SET serialNumber = :serialNumber, employeeName = :name, designation = :designation WHERE dateIso = :dateIso AND employeeId = :employeeId")
    suspend fun syncEmployeeSnapshotInDraft(dateIso: String, employeeId: Int, serialNumber: Int, name: String, designation: String)

    // --- Overtime Entries ---
    @Query("SELECT * FROM overtime_entries WHERE dateIso = :dateIso ORDER BY startMinutes ASC, id ASC")
    fun observeOvertimeForDate(dateIso: String): Flow<List<OvertimeEntryEntity>>

    @Query("SELECT * FROM overtime_entries WHERE dateIso = :dateIso ORDER BY startMinutes ASC, id ASC")
    suspend fun getOvertimeForDateOnce(dateIso: String): List<OvertimeEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOvertime(entry: OvertimeEntryEntity): Long

    @Update
    suspend fun updateOvertime(entry: OvertimeEntryEntity)

    @Query("DELETE FROM overtime_entries WHERE id = :id")
    suspend fun deleteOvertimeById(id: Int)

    @Query("UPDATE overtime_entries SET employeeName = :name, designation = :designation WHERE dateIso = :dateIso AND employeeId = :employeeId")
    suspend fun syncOvertimeSnapshotInDraft(dateIso: String, employeeId: Int, name: String, designation: String)
}
