package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "employees")
data class EmployeeEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val serialNumber: Int,
    val designation: String,
    val name: String,
    val isActive: Boolean = true,
    val employeeCode: String = "",
    val linkedUid: String? = null,
    val linkedEmail: String? = null,
) {
    val resolvedCode: String
        get() = employeeCode.ifBlank {
            com.example.domain.DutyConstants.formatEmployeeCode(if (id > 0) id else serialNumber)
        }
}

@Entity(tableName = "duty_registers")
data class DutyRegisterEntity(
    @PrimaryKey val dateIso: String,
    val status: String,
    val createdAt: Long,
    val updatedAt: Long,
    val publishedAt: Long? = null,
    val notes: String = "",
)

@Entity(
    tableName = "duty_allocations",
    foreignKeys = [
        ForeignKey(
            entity = DutyRegisterEntity::class,
            parentColumns = ["dateIso"],
            childColumns = ["dateIso"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["dateIso", "employeeId"], unique = true),
        Index(value = ["dateIso"]),
    ],
)
data class DutyAllocationEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val dateIso: String,
    val employeeId: Int,
    val serialNumber: Int,
    val employeeName: String,
    val designation: String,
    val shiftCode: String,
    val startTime: String,
    val endTime: String,
    val location: String,
    val extendsNextDay: Boolean,
)

@Entity(
    tableName = "overtime_entries",
    foreignKeys = [
        ForeignKey(
            entity = DutyRegisterEntity::class,
            parentColumns = ["dateIso"],
            childColumns = ["dateIso"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["dateIso"]),
        Index(value = ["employeeId"]),
    ],
)
data class OvertimeEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val dateIso: String,
    val employeeId: Int,
    val employeeName: String,
    val designation: String,
    val startMinutes: Int,
    val endMinutes: Int,
    val location: String,
    val extendsNextDay: Boolean,
    val notes: String = "",
)

data class DutyRegisterSummaryRow(
    val dateIso: String,
    val status: String,
    val updatedAt: Long,
    val publishedAt: Long?,
    val shift1Count: Int,
    val shift2Count: Int,
    val shift3Count: Int,
    val restCount: Int,
    val unassignedCount: Int,
    val otCount: Int,
)
