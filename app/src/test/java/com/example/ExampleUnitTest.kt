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
        assertEquals("Dadan Singh", DutyConstants.DEFAULT_EMPLOYEES[0].name)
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

    @Test
    fun employeeCodesAndDeterministicFirestoreIdsAreStable() {
        assertEquals("EMP001", DutyConstants.formatEmployeeCode(1))
        assertEquals("EMP015", DutyConstants.formatEmployeeCode(15))
        assertEquals("2027-01-01_EMP001", com.example.data.cloud.FirestoreDutyRepository.allocationDocId("2027-01-01", "EMP001"))
        assertEquals("2027-01-01_EMP015_4", com.example.data.cloud.FirestoreDutyRepository.overtimeDocId("2027-01-01", "EMP015", 4))
    }

    @Test
    fun employeeAnalysisCalculatesRegularRestOvernightAndOtTotals() {
        val allocs = listOf(
            com.example.data.cloud.CloudDutyAllocation(
                docId = "2027-01-01_EMP001",
                dateIso = "2027-01-01",
                employeeId = "EMP001",
                shiftCode = ShiftType.SHIFT_1.code,
                regularHours = 7.0,
                published = true,
            ),
            com.example.data.cloud.CloudDutyAllocation(
                docId = "2027-01-02_EMP001",
                dateIso = "2027-01-02",
                employeeId = "EMP001",
                shiftCode = ShiftType.SHIFT_2.code,
                regularHours = 8.0,
                published = true,
            ),
            com.example.data.cloud.CloudDutyAllocation(
                docId = "2027-01-03_EMP001",
                dateIso = "2027-01-03",
                employeeId = "EMP001",
                shiftCode = ShiftType.SHIFT_3.code,
                extendsNextDay = true,
                regularHours = 9.0,
                published = true,
            ),
            com.example.data.cloud.CloudDutyAllocation(
                docId = "2027-01-04_EMP001",
                dateIso = "2027-01-04",
                employeeId = "EMP001",
                shiftCode = ShiftType.REST.code,
                regularHours = 0.0,
                published = true,
            ),
            com.example.data.cloud.CloudDutyAllocation(
                docId = "2027-02-01_EMP001",
                dateIso = "2027-02-01",
                employeeId = "EMP001",
                shiftCode = ShiftType.SHIFT_3.code,
                extendsNextDay = true,
                regularHours = 9.0,
                published = true,
            ),
        )
        val ots = listOf(
            // Overnight OT: 22:00 to 03:00 = 5h (300 min)
            com.example.data.cloud.CloudOvertimeEntry(
                docId = "2027-01-04_EMP001_1",
                dateIso = "2027-01-04",
                employeeId = "EMP001",
                startMinutes = 22 * 60L,
                endMinutes = 3 * 60L,
                durationMinutes = 300L,
                location = "Plant",
                extendsNextDay = true,
                published = true,
            ),
            // February OT: 2h 30m (150 min)
            com.example.data.cloud.CloudOvertimeEntry(
                docId = "2027-02-01_EMP001_2",
                dateIso = "2027-02-01",
                employeeId = "EMP001",
                startMinutes = 14 * 60L,
                endMinutes = 16 * 60L + 30L,
                durationMinutes = 150L,
                location = "Gate No. 1",
                extendsNextDay = false,
                published = true,
            ),
        )

        val jan = com.example.domain.EmployeeAnalysisCalculator.computeSummary(allocs, ots, monthPrefix = "2027-01")
        assertEquals(3, jan.regularDutyDays)
        assertEquals(1, jan.restDays)
        assertEquals(1, jan.shift1Days)
        assertEquals(1, jan.shift2Days)
        assertEquals(1, jan.shift3Days)
        assertEquals(24.0, jan.totalRegularHours, 0.001) // 7 + 8 + 9
        assertEquals(300, jan.totalOtMinutes)
        assertEquals("5h", com.example.domain.EmployeeAnalysisCalculator.formatHoursFromMinutes(jan.totalOtMinutes))

        val year2027 = com.example.domain.EmployeeAnalysisCalculator.computeSummary(allocs, ots, yearPrefix = "2027")
        assertEquals(4, year2027.regularDutyDays)
        assertEquals(1, year2027.restDays)
        assertEquals(33.0, year2027.totalRegularHours, 0.001)
        assertEquals(450, year2027.totalOtMinutes)
        assertEquals("7h 30m", com.example.domain.EmployeeAnalysisCalculator.formatHoursFromMinutes(year2027.totalOtMinutes))
    }
}
