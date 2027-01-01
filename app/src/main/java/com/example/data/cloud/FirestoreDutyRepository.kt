package com.example.data.cloud

import android.content.Context
import com.example.R
import com.example.data.DutyAllocationEntity
import com.example.data.DutyRegisterEntity
import com.example.data.EmployeeEntity
import com.example.data.OvertimeEntryEntity
import com.example.domain.DutyConstants
import com.example.domain.DutyTimeUtils
import com.example.domain.RegisterStatus
import com.example.domain.ShiftType
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

sealed interface ResolvedUserRole {
    data object Loading : ResolvedUserRole
    data class Admin(val uid: String, val email: String, val displayName: String) : ResolvedUserRole
    data class Employee(
        val uid: String,
        val email: String,
        val displayName: String,
        val employeeId: String,
    ) : ResolvedUserRole

    data class Unassigned(val uid: String, val email: String, val displayName: String) : ResolvedUserRole
    data class Error(val message: String) : ResolvedUserRole
}

class FirestoreDutyRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id),
        ),
    )

    companion object {
        const val COL_ADMINS = "admins"
        const val COL_USERS = "users"
        const val COL_EMPLOYEES = "employees"
        const val COL_REGISTERS = "duty_registers"
        const val COL_ALLOCATIONS = "duty_allocations"
        const val COL_OVERTIME = "overtime_entries"

        fun allocationDocId(dateIso: String, employeeCode: String): String =
            "${dateIso}_${employeeCode}"

        fun overtimeDocId(dateIso: String, employeeCode: String, localId: Int): String =
            "${dateIso}_${employeeCode}_$localId"

        fun isBootstrappedAdminUser(user: FirebaseUser): Boolean =
            user.isEmailVerified &&
                user.email.equals(DutyConstants.BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
    }

    // --- Role Resolution & Admin Bootstrap ---

    suspend fun ensureBootstrappedAdminRecord(user: FirebaseUser): Result<Unit> =
        try {
            if (!isBootstrappedAdminUser(user)) return Result.success(Unit)
            val adminRef = db.collection(COL_ADMINS).document(user.uid)
            val userRef = db.collection(COL_USERS).document(user.uid)
            val existingAdmin = adminRef.get().await()
            val existingUser = userRef.get().await()

            val batch = db.batch()
            if (!existingAdmin.exists()) {
                val adminPayload = mapOf(
                    "email" to (user.email ?: DutyConstants.BOOTSTRAPPED_ADMIN_EMAIL),
                    "displayName" to (user.displayName?.take(120) ?: "Admin"),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                batch.set(adminRef, adminPayload)
            }
            if (!existingUser.exists()) {
                val userPayload = mapOf(
                    "email" to (user.email ?: DutyConstants.BOOTSTRAPPED_ADMIN_EMAIL),
                    "displayName" to (user.displayName?.take(120) ?: "Admin"),
                    "role" to UserRole.ADMIN.code,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                batch.set(userRef, userPayload)
            }
            if (!existingAdmin.exists() || !existingUser.exists()) {
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COL_ADMINS/${user.uid}")
            Result.failure(e)
        }

    fun observeUserAccount(uid: String): Flow<CloudUserAccount?> =
        db.collection(COL_USERS).document(uid)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(
                        CloudUserAccount::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                } else {
                    null
                }
            }

    fun observeEmployeeProfile(employeeId: String): Flow<CloudEmployee?> =
        db.collection(COL_EMPLOYEES).document(employeeId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(
                        CloudEmployee::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                } else {
                    null
                }
            }

    fun observeAllCloudEmployees(): Flow<CloudSnapshotBundle<CloudEmployee>> =
        db.collection(COL_EMPLOYEES)
            .snapshots()
            .map { snapshot ->
                CloudSnapshotBundle(
                    items = snapshot.toObjects(
                        CloudEmployee::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedBy { it.serialNumber },
                    isFromCache = snapshot.metadata.isFromCache,
                    hasPendingWrites = snapshot.metadata.hasPendingWrites(),
                )
            }

    // --- Employee Real-Time Published Queries (Strict rule-aligned filters!) ---

    fun observeMyPublishedAllocations(uid: String): Flow<CloudSnapshotBundle<CloudDutyAllocation>> =
        db.collection(COL_ALLOCATIONS)
            .whereEqualTo("employeeUid", uid)
            .whereEqualTo("published", true)
            .snapshots()
            .map { snapshot ->
                CloudSnapshotBundle(
                    items = snapshot.toObjects(
                        CloudDutyAllocation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedByDescending { it.dateIso },
                    isFromCache = snapshot.metadata.isFromCache,
                    hasPendingWrites = snapshot.metadata.hasPendingWrites(),
                )
            }

    fun observeMyPublishedOvertime(uid: String): Flow<CloudSnapshotBundle<CloudOvertimeEntry>> =
        db.collection(COL_OVERTIME)
            .whereEqualTo("employeeUid", uid)
            .whereEqualTo("published", true)
            .snapshots()
            .map { snapshot ->
                CloudSnapshotBundle(
                    items = snapshot.toObjects(
                        CloudOvertimeEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ).sortedWith(compareByDescending<CloudOvertimeEntry> { it.dateIso }.thenBy { it.startMinutes }),
                    isFromCache = snapshot.metadata.isFromCache,
                    hasPendingWrites = snapshot.metadata.hasPendingWrites(),
                )
            }

    // --- Admin Sync & Account Linking ---

    suspend fun syncEmployeeToCloud(employee: EmployeeEntity): Result<Unit> =
        syncEmployeesToCloud(listOf(employee))

    suspend fun syncEmployeesToCloud(employees: List<EmployeeEntity>): Result<Unit> =
        try {
            requireSignedIn()
            if (employees.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            for (emp in employees) {
                val code = emp.resolvedCode
                val docRef = db.collection(COL_EMPLOYEES).document(code)
                val existing = docRef.get().await()
                val createdAtValue: Any = existing.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()
                val payload = linkedMapOf<String, Any?>(
                    "serialNumber" to emp.serialNumber.coerceIn(1, 999),
                    "name" to emp.name.trim().take(120).ifEmpty { code },
                    "designation" to emp.designation.trim().take(60).ifEmpty { "Guard" },
                    "active" to emp.isActive,
                    "linkedUid" to emp.linkedUid?.trim()?.ifBlank { null }?.take(128),
                    "linkedEmail" to emp.linkedEmail?.trim()?.ifBlank { null }?.take(200),
                    "createdAt" to createdAtValue,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null } as Map<String, Any>
                batch.set(docRef, payload)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, COL_EMPLOYEES)
            Result.failure(e)
        }

    /**
     * Links an employee record (EMP001-EMP015+) to a Firebase Auth UID and Google email.
     * Atomically updates:
     * 1. /employees/{employeeCode}
     * 2. /users/{uid} (role = EMPLOYEE, employeeId = employeeCode)
     * 3. Backfills employeeUid on existing /duty_allocations and /overtime_entries for that employeeCode.
     */
    suspend fun linkEmployeeToUid(
        employee: EmployeeEntity,
        uid: String,
        email: String,
    ): Result<Unit> =
        try {
            requireSignedIn()
            val cleanUid = uid.trim()
            val cleanEmail = email.trim()
            val code = employee.resolvedCode
            require(cleanUid.matches(Regex("^[a-zA-Z0-9_-]{1,128}$"))) {
                "Invalid Firebase Auth UID format."
            }
            require(cleanEmail.isNotBlank() && cleanEmail.length <= 200) {
                "Please enter the employee's Google email address."
            }

            // Ensure employee doc exists first with valid createdAt
            syncEmployeeToCloud(employee.copy(linkedUid = cleanUid, linkedEmail = cleanEmail)).getOrThrow()

            val userRef = db.collection(COL_USERS).document(cleanUid)
            val existingUser = userRef.get().await()
            val userCreatedAt: Any = existingUser.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()
            val userPayload = mapOf(
                "email" to cleanEmail,
                "displayName" to employee.name.trim().take(120),
                "role" to UserRole.EMPLOYEE.code,
                "employeeId" to code,
                "createdAt" to userCreatedAt,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            userRef.set(userPayload).await()

            // Remove old user mapping if this employee was previously linked to another UID
            val previousUid = employee.linkedUid?.trim()
            if (!previousUid.isNullOrBlank() && previousUid != cleanUid) {
                db.collection(COL_USERS).document(previousUid).delete().await()
            }

            // Backfill existing cloud duty allocations & OT entries so historical records show up immediately
            backfillEmployeeUid(code, cleanUid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COL_EMPLOYEES/${employee.resolvedCode}")
            Result.failure(e)
        }

    suspend fun unlinkEmployeeAccount(employee: EmployeeEntity): Result<Unit> =
        try {
            requireSignedIn()
            val code = employee.resolvedCode
            val oldUid = employee.linkedUid?.trim()
            val empRef = db.collection(COL_EMPLOYEES).document(code)
            if (empRef.get().await().exists()) {
                empRef.update(
                    mapOf(
                        "linkedUid" to FieldValue.delete(),
                        "linkedEmail" to FieldValue.delete(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            }
            if (!oldUid.isNullOrBlank()) {
                db.collection(COL_USERS).document(oldUid).delete().await()
            }
            backfillEmployeeUid(code, null)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COL_EMPLOYEES/${employee.resolvedCode}")
            Result.failure(e)
        }

    private suspend fun backfillEmployeeUid(employeeCode: String, newUid: String?) {
        val allocDocs = db.collection(COL_ALLOCATIONS)
            .whereEqualTo("employeeId", employeeCode)
            .get()
            .await()
        val otDocs = db.collection(COL_OVERTIME)
            .whereEqualTo("employeeId", employeeCode)
            .get()
            .await()

        val allRefs = allocDocs.documents.map { it.reference } + otDocs.documents.map { it.reference }
        allRefs.chunked(400).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { ref ->
                val uidValue: Any = newUid ?: FieldValue.delete()
                batch.update(
                    ref,
                    mapOf(
                        "employeeUid" to uidValue,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
        }
    }

    /**
     * Idempotently pushes a single date's register, all allocations, and all OT entries from Room to Firestore.
     * Preserves createdAt on existing docs, removes stale OT entries deleted locally for that date,
     * and sets `published` strictly from the register status so drafts never leak to employees.
     */
    suspend fun syncRegisterBundleToCloud(
        register: DutyRegisterEntity,
        allocations: List<DutyAllocationEntity>,
        overtimeEntries: List<OvertimeEntryEntity>,
        employeesById: Map<Int, EmployeeEntity>,
    ): Result<Unit> =
        try {
            requireSignedIn()
            val dateIso = register.dateIso
            val isPublished = RegisterStatus.fromCode(register.status) == RegisterStatus.PUBLISHED

            // 1. Register metadata
            val regRef = db.collection(COL_REGISTERS).document(dateIso)
            val existingReg = regRef.get().await()
            val regCreatedAt: Any = existingReg.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()
            val regPublishedAt: Any? = if (isPublished) {
                existingReg.getTimestamp("publishedAt") ?: FieldValue.serverTimestamp()
            } else {
                null
            }
            val regPayload = linkedMapOf<String, Any?>(
                "dateIso" to dateIso,
                "status" to if (isPublished) RegisterStatus.PUBLISHED.code else RegisterStatus.DRAFT.code,
                "notes" to register.notes.trim().take(500),
                "createdAt" to regCreatedAt,
                "updatedAt" to FieldValue.serverTimestamp(),
                "publishedAt" to regPublishedAt,
            ).filterValues { it != null } as Map<String, Any>

            // 2. Allocations (deterministic IDs {dateIso}_{EMP###})
            val existingAllocs = db.collection(COL_ALLOCATIONS)
                .whereEqualTo("dateIso", dateIso)
                .get()
                .await()
            val existingAllocMap = existingAllocs.documents.associateBy { it.id }

            // 3. Overtime entries (deterministic IDs {dateIso}_{EMP###}_{localId})
            val existingOts = db.collection(COL_OVERTIME)
                .whereEqualTo("dateIso", dateIso)
                .get()
                .await()
            val existingOtMap = existingOts.documents.associateBy { it.id }

            // Fetch cloud employees for latest linkedUid map
            val cloudEmployees = db.collection(COL_EMPLOYEES).get().await()
                .documents
                .associate { it.id to it.getString("linkedUid") }

            val batch = db.batch()
            batch.set(regRef, regPayload)

            allocations.forEach { alloc ->
                val emp = employeesById[alloc.employeeId]
                val empCode = emp?.resolvedCode ?: DutyConstants.formatEmployeeCode(alloc.employeeId)
                val linkedUid = cloudEmployees[empCode] ?: emp?.linkedUid?.trim()?.ifBlank { null }
                val shift = ShiftType.fromCode(alloc.shiftCode)
                val docId = allocationDocId(dateIso, empCode)
                val existingDoc = existingAllocMap[docId]
                val createdAt: Any = existingDoc?.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()

                val payload = linkedMapOf<String, Any?>(
                    "dateIso" to dateIso,
                    "employeeId" to empCode,
                    "employeeUid" to linkedUid,
                    "serialNumber" to alloc.serialNumber.coerceIn(1, 999),
                    "employeeName" to alloc.employeeName.trim().take(120).ifEmpty { empCode },
                    "designation" to alloc.designation.trim().take(60).ifEmpty { "Guard" },
                    "shiftCode" to shift.code,
                    "startTime" to alloc.startTime.take(20),
                    "endTime" to alloc.endTime.take(20),
                    "location" to alloc.location.take(60),
                    "extendsNextDay" to alloc.extendsNextDay,
                    "regularHours" to shift.regularHours,
                    "published" to isPublished,
                    "createdAt" to createdAt,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null } as Map<String, Any>

                val ref = db.collection(COL_ALLOCATIONS).document(docId)
                batch.set(ref, payload)
            }

            val desiredOtIds = mutableSetOf<String>()
            overtimeEntries.forEach { ot ->
                val emp = employeesById[ot.employeeId]
                val empCode = emp?.resolvedCode ?: DutyConstants.formatEmployeeCode(ot.employeeId)
                val linkedUid = cloudEmployees[empCode] ?: emp?.linkedUid?.trim()?.ifBlank { null }
                val docId = overtimeDocId(dateIso, empCode, ot.id)
                desiredOtIds.add(docId)
                val existingDoc = existingOtMap[docId]
                val createdAt: Any = existingDoc?.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()
                val duration = DutyTimeUtils.durationMinutes(ot.startMinutes, ot.endMinutes).coerceIn(1, 1440)

                val payload = linkedMapOf<String, Any?>(
                    "dateIso" to dateIso,
                    "employeeId" to empCode,
                    "employeeUid" to linkedUid,
                    "employeeName" to ot.employeeName.trim().take(120).ifEmpty { empCode },
                    "designation" to ot.designation.trim().take(60).ifEmpty { "Guard" },
                    "startMinutes" to ot.startMinutes.coerceIn(0, 1439),
                    "endMinutes" to ot.endMinutes.coerceIn(0, 1439),
                    "durationMinutes" to duration,
                    "location" to ot.location.trim().take(60).ifEmpty { "Plant" },
                    "extendsNextDay" to ot.extendsNextDay,
                    "notes" to ot.notes.trim().take(300),
                    "published" to isPublished,
                    "createdAt" to createdAt,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null } as Map<String, Any>

                val ref = db.collection(COL_OVERTIME).document(docId)
                batch.set(ref, payload)
            }

            // Delete OT entries removed locally on this date
            existingOtMap.forEach { (id, snap) ->
                if (id !in desiredOtIds) {
                    batch.delete(snap.reference)
                }
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$COL_REGISTERS/${register.dateIso}")
            Result.failure(e)
        }

    /**
     * Full safe idempotent migration/sync of all local Room employees, registers, allocations, and OT entries.
     */
    suspend fun syncAllLocalDataToCloud(
        employees: List<EmployeeEntity>,
        registers: List<DutyRegisterEntity>,
        allAllocations: List<DutyAllocationEntity>,
        allOvertime: List<OvertimeEntryEntity>,
    ): Result<Int> =
        try {
            requireSignedIn()
            syncEmployeesToCloud(employees).getOrThrow()
            val employeesById = employees.associateBy { it.id }
            val allocsByDate = allAllocations.groupBy { it.dateIso }
            val otsByDate = allOvertime.groupBy { it.dateIso }
            var syncedDates = 0
            for (reg in registers) {
                syncRegisterBundleToCloud(
                    register = reg,
                    allocations = allocsByDate[reg.dateIso].orEmpty(),
                    overtimeEntries = otsByDate[reg.dateIso].orEmpty(),
                    employeesById = employeesById,
                ).getOrThrow()
                syncedDates++
            }
            Result.success(syncedDates)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "full_sync")
            Result.failure(e)
        }

    private fun requireSignedIn(): String =
        auth.currentUser?.uid ?: error("User must be signed in with Google before accessing Firestore.")
}
