package com.example.data.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole(val code: String) {
    ADMIN("ADMIN"),
    EMPLOYEE("EMPLOYEE");

    companion object {
        fun fromCode(code: String?): UserRole? = entries.firstOrNull { it.code == code }
    }
}

@Keep
@IgnoreExtraProperties
data class CloudUserAccount(
    @DocumentId val uid: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = "",
    val employeeId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val resolvedRole: UserRole?
        get() = UserRole.fromCode(role)
}

@Keep
@IgnoreExtraProperties
data class CloudEmployee(
    @DocumentId val employeeId: String = "",
    val serialNumber: Long = 0L,
    val name: String = "",
    val designation: String = "",
    val active: Boolean = true,
    val linkedUid: String? = null,
    val linkedEmail: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudDutyRegister(
    @DocumentId val docId: String = "",
    val dateIso: String = "",
    val status: String = "DRAFT",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    val publishedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudDutyAllocation(
    @DocumentId val docId: String = "",
    val dateIso: String = "",
    val employeeId: String = "",
    val employeeUid: String? = null,
    val serialNumber: Long = 0L,
    val employeeName: String = "",
    val designation: String = "",
    val shiftCode: String = "UNASSIGNED",
    val startTime: String = "",
    val endTime: String = "",
    val location: String = "",
    val extendsNextDay: Boolean = false,
    val regularHours: Double = 0.0,
    val published: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CloudOvertimeEntry(
    @DocumentId val docId: String = "",
    val dateIso: String = "",
    val employeeId: String = "",
    val employeeUid: String? = null,
    val employeeName: String = "",
    val designation: String = "",
    val startMinutes: Long = 0L,
    val endMinutes: Long = 0L,
    val durationMinutes: Long = 0L,
    val location: String = "",
    val extendsNextDay: Boolean = false,
    val notes: String = "",
    val published: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class CloudSnapshotBundle<T>(
    val items: List<T> = emptyList(),
    val isFromCache: Boolean = false,
    val hasPendingWrites: Boolean = false,
)

enum class SyncState {
    IDLE,
    SYNCING,
    SYNCED,
    OFFLINE_LOCAL,
    ERROR,
}

data class SyncStatusUi(
    val state: SyncState = SyncState.IDLE,
    val message: String = "",
    val lastSyncedEpochMs: Long? = null,
)
