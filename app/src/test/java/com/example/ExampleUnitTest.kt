package com.example

import com.example.domain.DutyConstants
import com.example.domain.DutyTimeUtils
import com.example.domain.ShiftType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun defaultEmployeesAndLocationsMatchSpecification() {
        assertEquals(15, DutyConstants.DEFAULT_EMPLOYEES.size)
        assertEquals("Gunman", DutyConstants.DEFAULT_EMPLOYEES[0].designation)
        assertEquals("Nandan Singh", DutyConstants.DEFAULT_EMPLOYEES[0].name)
        assertEquals("Guard", DutyConstants.DEFAULT_EMPLOYEES[14].designation)
        assertEquals("Durgesh Kumar", DutyConstants.DEFAULT_EMPLOYEES[14].name)
        assertEquals(
            listOf("Gate No. 1", "Gate No. 2", "Jali", "Office", "Plant"),
            DutyConstants.LOCATIONS,
        )
    }

    @Test
    fun shiftTimingsAndOvernightFlagAreCorrect() {
        assertEquals("07:00 AM", ShiftType.SHIFT_1.startDisplay)
        assertEquals("02:00 PM", ShiftType.SHIFT_1.endDisplay)
        assertFalse(ShiftType.SHIFT_1.extendsNextDay)

        assertEquals("02:00 PM", ShiftType.SHIFT_2.startDisplay)
        assertEquals("10:00 PM", ShiftType.SHIFT_2.endDisplay)
        assertFalse(ShiftType.SHIFT_2.extendsNextDay)

        assertEquals("10:00 PM", ShiftType.SHIFT_3.startDisplay)
        assertEquals("07:00 AM", ShiftType.SHIFT_3.endDisplay)
        assertTrue(ShiftType.SHIFT_3.extendsNextDay)
    }

    @Test
    fun overlapDetectionHandlesNormalAndOvernightShifts() {
        // Shift 1 (07:00-14:00) vs OT (14:00-18:00): back-to-back, NO overlap
        assertFalse(DutyTimeUtils.doesShiftOverlapOt(ShiftType.SHIFT_1, 14 * 60, 18 * 60))
        // Shift 1 (07:00-14:00) vs OT (12:00-16:00): overlap!
        assertTrue(DutyTimeUtils.doesShiftOverlapOt(ShiftType.SHIFT_1, 12 * 60, 16 * 60))

        // Shift 3 (22:00-07:00+1) vs OT (23:00-02:00+1): overlap!
        assertTrue(DutyTimeUtils.doesShiftOverlapOt(ShiftType.SHIFT_3, 23 * 60, 2 * 60))
        // Shift 3 (22:00-07:00+1) vs OT (06:00-09:00): early-morning overlap with Shift 3 tail!
        assertTrue(DutyTimeUtils.doesShiftOverlapOt(ShiftType.SHIFT_3, 6 * 60, 9 * 60))
        // Shift 3 (22:00-07:00+1) vs OT (14:00-18:00): NO overlap
        assertFalse(DutyTimeUtils.doesShiftOverlapOt(ShiftType.SHIFT_3, 14 * 60, 18 * 60))

        // REST employee can take any OT without overlap
        assertFalse(DutyTimeUtils.doesShiftOverlapOt(ShiftType.REST, 8 * 60, 16 * 60))
    }

    @Test
    fun durationHandlesOvernightCorrectly() {
        assertEquals("9h", DutyTimeUtils.formatDuration(22 * 60, 7 * 60))
        assertEquals("7h", DutyTimeUtils.formatDuration(7 * 60, 14 * 60))
        assertEquals("3h 30m", DutyTimeUtils.formatDuration(14 * 60, 17 * 60 + 30))
    }
}
