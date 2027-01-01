package com.example.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DutyTimeUtils {
    private const val MINUTES_PER_DAY = 24 * 60

    fun todayIso(): String = formatIsoDate(System.currentTimeMillis())

    fun formatIsoDate(epochMillis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return sdf.format(Date(epochMillis))
    }

    fun parseIsoToMillis(dateIso: String): Long {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            sdf.parse(dateIso)?.time ?: System.currentTimeMillis()
        } catch (_: Exception) {
            System.currentTimeMillis()
        }
    }

    /** Example: "Fri, 01 Jan 2027" */
    fun formatDisplayDate(dateIso: String): String {
        val millis = parseIsoToMillis(dateIso)
        return SimpleDateFormat("EEE, dd MMM yyyy", Locale.US).format(Date(millis))
    }

    /** Example: "Friday, 01 January 2027" */
    fun formatLongDisplayDate(dateIso: String): String {
        val millis = parseIsoToMillis(dateIso)
        return SimpleDateFormat("EEEE, dd MMMM yyyy", Locale.US).format(Date(millis))
    }

    /** Example: "01 Jan 2027" */
    fun formatShortDisplayDate(dateIso: String): String {
        val millis = parseIsoToMillis(dateIso)
        return SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(millis))
    }

    /** Returns ISO date shifted by days (e.g. +1 for next day, -1 for previous day). */
    fun addDays(dateIso: String, days: Int): String {
        val cal = Calendar.getInstance()
        cal.timeInMillis = parseIsoToMillis(dateIso)
        cal.add(Calendar.DAY_OF_MONTH, days)
        return formatIsoDate(cal.timeInMillis)
    }

    /** Formats minutes from midnight (0..1439) to "07:00 AM" / "10:00 PM". */
    fun formatMinutes12Hour(minutesOfDay: Int): String {
        val normalized = ((minutesOfDay % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY
        val hour24 = normalized / 60
        val minute = normalized % 60
        val amPm = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format(Locale.US, "%02d:%02d %s", hour12, minute, amPm)
    }

    fun isOvernightRange(startMinutes: Int, endMinutes: Int): Boolean {
        return endMinutes <= startMinutes
    }

    fun formatTimeRange(startMinutes: Int, endMinutes: Int): String {
        val overnight = isOvernightRange(startMinutes, endMinutes)
        val suffix = if (overnight) " (+1 day)" else ""
        return "${formatMinutes12Hour(startMinutes)} – ${formatMinutes12Hour(endMinutes)}$suffix"
    }

    fun durationMinutes(startMinutes: Int, endMinutes: Int): Int {
        val adjustedEnd = if (endMinutes <= startMinutes) endMinutes + MINUTES_PER_DAY else endMinutes
        return adjustedEnd - startMinutes
    }

    fun formatDuration(startMinutes: Int, endMinutes: Int): String {
        val total = durationMinutes(startMinutes, endMinutes)
        val hours = total / 60
        val mins = total % 60
        return if (mins == 0) "${hours}h" else "${hours}h ${mins}m"
    }

    /**
     * Checks whether a regular shift and an OT interval on the same duty date overlap.
     * Correctly handles overnight Shift 3 (10:00 PM to 07:00 AM next day) as well as overnight OT.
     */
    fun doesShiftOverlapOt(
        shift: ShiftType,
        otStartMinutes: Int,
        otEndMinutes: Int,
    ): Boolean {
        val rStart = shift.startMinutes ?: return false
        val rEndRaw = shift.endMinutes ?: return false
        val rEnd = if (rEndRaw <= rStart) rEndRaw + MINUTES_PER_DAY else rEndRaw

        val oStart = ((otStartMinutes % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY
        val oEndRaw = ((otEndMinutes % MINUTES_PER_DAY) + MINUTES_PER_DAY) % MINUTES_PER_DAY
        val oEnd = if (oEndRaw <= oStart) oEndRaw + MINUTES_PER_DAY else oEndRaw

        // Direct overlap on the duty date timeline [0 .. 2880)
        if (intervalsOverlap(rStart, rEnd, oStart, oEnd)) return true

        // If the regular shift extends past midnight (Shift 3: 22:00..31:00),
        // also check early-morning OT entered on the same date (e.g. 02:00..06:00).
        if (rEnd > MINUTES_PER_DAY && intervalsOverlap(rStart, rEnd, oStart + MINUTES_PER_DAY, oEnd + MINUTES_PER_DAY)) {
            return true
        }

        // Conversely, if OT extends past midnight into early morning of the next day,
        // check against the regular shift shifted +1 day only if the shift starts in early morning (Shift 1).
        if (oEnd > MINUTES_PER_DAY && intervalsOverlap(rStart + MINUTES_PER_DAY, rEnd + MINUTES_PER_DAY, oStart, oEnd)) {
            return true
        }

        return false
    }

    private fun intervalsOverlap(startA: Int, endA: Int, startB: Int, endB: Int): Boolean {
        return maxOf(startA, startB) < minOf(endA, endB)
    }

    fun formatTimestamp(epochMillis: Long): String {
        return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(epochMillis))
    }
}
