package com.example.domain

enum class ShiftType(
    val code: String,
    val label: String,
    val shortLabel: String,
    val startMinutes: Int?,
    val endMinutes: Int?,
    val startDisplay: String,
    val endDisplay: String,
    val extendsNextDay: Boolean,
) {
    SHIFT_1(
        code = "SHIFT_1",
        label = "Shift 1",
        shortLabel = "S1",
        startMinutes = 7 * 60,        // 07:00 AM
        endMinutes = 14 * 60,         // 02:00 PM
        startDisplay = "07:00 AM",
        endDisplay = "02:00 PM",
        extendsNextDay = false,
    ),
    SHIFT_2(
        code = "SHIFT_2",
        label = "Shift 2",
        shortLabel = "S2",
        startMinutes = 14 * 60,       // 02:00 PM
        endMinutes = 22 * 60,         // 10:00 PM
        startDisplay = "02:00 PM",
        endDisplay = "10:00 PM",
        extendsNextDay = false,
    ),
    SHIFT_3(
        code = "SHIFT_3",
        label = "Shift 3",
        shortLabel = "S3",
        startMinutes = 22 * 60,       // 10:00 PM
        endMinutes = 7 * 60,          // 07:00 AM (next day)
        startDisplay = "10:00 PM",
        endDisplay = "07:00 AM",
        extendsNextDay = true,
    ),
    REST(
        code = "REST",
        label = "REST",
        shortLabel = "REST",
        startMinutes = null,
        endMinutes = null,
        startDisplay = "REST",
        endDisplay = "REST",
        extendsNextDay = false,
    ),
    UNASSIGNED(
        code = "UNASSIGNED",
        label = "Not Assigned",
        shortLabel = "—",
        startMinutes = null,
        endMinutes = null,
        startDisplay = "",
        endDisplay = "",
        extendsNextDay = false,
    );

    val timingRangeText: String
        get() = when (this) {
            SHIFT_1 -> "07:00 AM – 02:00 PM"
            SHIFT_2 -> "02:00 PM – 10:00 PM"
            SHIFT_3 -> "10:00 PM – 07:00 AM (+1 day)"
            REST -> "REST — Off Duty"
            UNASSIGNED -> "Select a shift or REST"
        }

    val isWorkingShift: Boolean
        get() = this == SHIFT_1 || this == SHIFT_2 || this == SHIFT_3

    val regularHours: Double
        get() = when (this) {
            SHIFT_1 -> 7.0
            SHIFT_2 -> 8.0
            SHIFT_3 -> 9.0
            REST, UNASSIGNED -> 0.0
        }

    companion object {
        fun fromCode(code: String): ShiftType =
            entries.firstOrNull { it.code == code } ?: UNASSIGNED

        val selectableShifts: List<ShiftType> = listOf(SHIFT_1, SHIFT_2, SHIFT_3, REST)
    }
}

enum class RegisterStatus(val code: String, val label: String) {
    DRAFT("DRAFT", "Draft"),
    PUBLISHED("PUBLISHED", "Published");

    companion object {
        fun fromCode(code: String): RegisterStatus =
            entries.firstOrNull { it.code == code } ?: DRAFT
    }
}

object DutyConstants {
    const val BOOTSTRAPPED_ADMIN_EMAIL = "prachauhan12@gmail.com"

    val LOCATIONS: List<String> = listOf(
        "Gate No. 1",
        "Gate No. 2",
        "Jali",
        "Office",
        "Plant",
    )

    val DESIGNATIONS: List<String> = listOf(
        "Gunman",
        "Guard",
    )

    fun formatEmployeeCode(number: Int): String =
        java.lang.String.format(java.util.Locale.US, "EMP%03d", number.coerceAtLeast(1))

    data class DefaultEmployee(
        val serialNumber: Int,
        val designation: String,
        val name: String,
    )

    val DEFAULT_EMPLOYEES: List<DefaultEmployee> = listOf(
        DefaultEmployee(1, "Gunman", "Dadan Singh"),
        DefaultEmployee(2, "Gunman", "Sanjay Thapa"),
        DefaultEmployee(3, "Gunman", "S. P. Rai"),
        DefaultEmployee(4, "Gunman", "Vinod Kumar"),
        DefaultEmployee(5, "Guard", "Narendra Kumar"),
        DefaultEmployee(6, "Guard", "Vijay Kumar"),
        DefaultEmployee(7, "Guard", "Yashvant Singh"),
        DefaultEmployee(8, "Guard", "Sachin Kumar"),
        DefaultEmployee(9, "Guard", "Dinanath Singh"),
        DefaultEmployee(10, "Guard", "Naresh Kumar"),
        DefaultEmployee(11, "Guard", "Sumer Singh"),
        DefaultEmployee(12, "Guard", "Arvind Kumar"),
        DefaultEmployee(13, "Guard", "Kuldeep Singh"),
        DefaultEmployee(14, "Guard", "Praveen Kumar"),
        DefaultEmployee(15, "Guard", "Durgesh Kumar"),
    )
}

data class DutySummaryCounts(
    val totalEmployees: Int = 0,
    val assignedCount: Int = 0,
    val unassignedCount: Int = 0,
    val missingLocationCount: Int = 0,
    val shift1Count: Int = 0,
    val shift2Count: Int = 0,
    val shift3Count: Int = 0,
    val restCount: Int = 0,
    val otCount: Int = 0,
    val overlapWarningCount: Int = 0,
) {
    val hasWarnings: Boolean
        get() = unassignedCount > 0 || missingLocationCount > 0 || overlapWarningCount > 0
}

data class OverlapWarning(
    val otEntryId: Int,
    val employeeId: Int,
    val employeeName: String,
    val message: String,
)
