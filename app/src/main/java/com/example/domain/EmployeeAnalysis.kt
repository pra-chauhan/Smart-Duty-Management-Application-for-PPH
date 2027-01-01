package com.example.domain

import com.example.data.cloud.CloudDutyAllocation
import com.example.data.cloud.CloudOvertimeEntry
import java.util.Locale

data class DutyAnalysisSummary(
    val regularDutyDays: Int = 0,
    val restDays: Int = 0,
    val totalRegularHours: Double = 0.0,
    val totalOtMinutes: Int = 0,
    val shift1Days: Int = 0,
    val shift2Days: Int = 0,
    val shift3Days: Int = 0,
    val otEntryCount: Int = 0,
) {
    val totalOtHours: Double
        get() = totalOtMinutes / 60.0

    val totalCombinedHours: Double
        get() = totalRegularHours + totalOtHours
}

data class DailyOtSummary(
    val dateIso: String,
    val totalMinutes: Int,
    val entries: List<CloudOvertimeEntry>,
)

object EmployeeAnalysisCalculator {

    fun computeSummary(
        allocations: List<CloudDutyAllocation>,
        overtimeEntries: List<CloudOvertimeEntry>,
        monthPrefix: String? = null,
        yearPrefix: String? = null,
    ): DutyAnalysisSummary {
        val filteredAllocs = allocations.filter { matchesPeriod(it.dateIso, monthPrefix, yearPrefix) }
        val filteredOt = overtimeEntries.filter { matchesPeriod(it.dateIso, monthPrefix, yearPrefix) }

        var regularDays = 0
        var restDays = 0
        var shift1 = 0
        var shift2 = 0
        var shift3 = 0
        var regularHours = 0.0

        filteredAllocs.forEach { alloc ->
            val shift = ShiftType.fromCode(alloc.shiftCode)
            when (shift) {
                ShiftType.SHIFT_1 -> {
                    shift1++
                    regularDays++
                    regularHours += shift.regularHours
                }
                ShiftType.SHIFT_2 -> {
                    shift2++
                    regularDays++
                    regularHours += shift.regularHours
                }
                ShiftType.SHIFT_3 -> {
                    shift3++
                    regularDays++
                    regularHours += shift.regularHours
                }
                ShiftType.REST -> restDays++
                ShiftType.UNASSIGNED -> Unit
            }
        }

        val otMinutes = filteredOt.sumOf { ot ->
            val computed = DutyTimeUtils.durationMinutes(ot.startMinutes.toInt(), ot.endMinutes.toInt())
            if (ot.durationMinutes > 0L) ot.durationMinutes.toInt() else computed
        }

        return DutyAnalysisSummary(
            regularDutyDays = regularDays,
            restDays = restDays,
            totalRegularHours = regularHours,
            totalOtMinutes = otMinutes,
            shift1Days = shift1,
            shift2Days = shift2,
            shift3Days = shift3,
            otEntryCount = filteredOt.size,
        )
    }

    fun groupOvertimeByDate(entries: List<CloudOvertimeEntry>): List<DailyOtSummary> {
        return entries
            .groupBy { it.dateIso }
            .map { (dateIso, list) ->
                val totalMinutes = list.sumOf { ot ->
                    if (ot.durationMinutes > 0L) {
                        ot.durationMinutes.toInt()
                    } else {
                        DutyTimeUtils.durationMinutes(ot.startMinutes.toInt(), ot.endMinutes.toInt())
                    }
                }
                DailyOtSummary(
                    dateIso = dateIso,
                    totalMinutes = totalMinutes,
                    entries = list.sortedBy { it.startMinutes },
                )
            }
            .sortedByDescending { it.dateIso }
    }

    fun availableMonths(
        allocations: List<CloudDutyAllocation>,
        overtimeEntries: List<CloudOvertimeEntry>,
        currentTodayIso: String = DutyTimeUtils.todayIso(),
    ): List<String> {
        val currentMonth = currentTodayIso.take(7)
        val months = mutableSetOf(currentMonth)
        allocations.forEach { if (it.dateIso.length >= 7) months.add(it.dateIso.take(7)) }
        overtimeEntries.forEach { if (it.dateIso.length >= 7) months.add(it.dateIso.take(7)) }
        return months.sortedDescending()
    }

    fun availableYears(
        allocations: List<CloudDutyAllocation>,
        overtimeEntries: List<CloudOvertimeEntry>,
        currentTodayIso: String = DutyTimeUtils.todayIso(),
    ): List<String> {
        val currentYear = currentTodayIso.take(4)
        val years = mutableSetOf(currentYear)
        allocations.forEach { if (it.dateIso.length >= 4) years.add(it.dateIso.take(4)) }
        overtimeEntries.forEach { if (it.dateIso.length >= 4) years.add(it.dateIso.take(4)) }
        return years.sortedDescending()
    }

    fun formatHoursFromMinutes(totalMinutes: Int): String {
        val hours = totalMinutes / 60
        val mins = totalMinutes % 60
        return if (mins == 0) "${hours}h" else "${hours}h ${mins}m"
    }

    fun formatDecimalHours(hours: Double): String {
        return if (hours % 1.0 == 0.0) {
            "${hours.toInt()}h"
        } else {
            String.format(Locale.US, "%.1fh", hours)
        }
    }

    fun formatMonthLabel(yearMonth: String): String {
        if (yearMonth.length < 7) return yearMonth
        val year = yearMonth.take(4)
        val month = yearMonth.substring(5, 7).toIntOrNull() ?: return yearMonth
        val name = when (month) {
            1 -> "Jan"
            2 -> "Feb"
            3 -> "Mar"
            4 -> "Apr"
            5 -> "May"
            6 -> "Jun"
            7 -> "Jul"
            8 -> "Aug"
            9 -> "Sep"
            10 -> "Oct"
            11 -> "Nov"
            12 -> "Dec"
            else -> yearMonth.substring(5, 7)
        }
        return "$name $year"
    }

    private fun matchesPeriod(dateIso: String, monthPrefix: String?, yearPrefix: String?): Boolean {
        if (monthPrefix != null && !dateIso.startsWith(monthPrefix)) return false
        if (yearPrefix != null && !dateIso.startsWith(yearPrefix)) return false
        return true
    }
}
