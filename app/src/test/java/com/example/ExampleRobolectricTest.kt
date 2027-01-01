package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.AppDatabase
import com.example.data.DutyRepository
import com.example.domain.DutyTimeUtils
import com.example.domain.RegisterStatus
import com.example.domain.ShiftType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repository: DutyRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = DutyRepository(db.dutyDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun appNameMatchesDutyRegister() {
        assertEquals("Duty Register", context.getString(R.string.app_name))
    }

    @Test
    fun fullDutyWorkflowCreatesCopiesPublishesAndGeneratesPdf() = runTest {
        val day1 = "2027-01-01"
        val day2 = "2027-01-02"

        repository.ensureRegisterForDate(day1)
        val employees = repository.observeEmployees().first()
        assertEquals(15, employees.size)

        val allocsDay1 = repository.observeAllocations(day1).first()
        assertEquals(15, allocsDay1.size)

        // Assign all 15 employees (multiple allowed at Gate No. 1)
        allocsDay1.forEachIndexed { idx, alloc ->
            when {
                idx < 5 -> {
                    repository.updateAllocationShift(alloc, ShiftType.SHIFT_1)
                    repository.updateAllocationLocation(alloc, "Gate No. 1")
                }
                idx < 10 -> {
                    repository.updateAllocationShift(alloc, ShiftType.SHIFT_2)
                    repository.updateAllocationLocation(alloc, "Plant")
                }
                idx < 13 -> {
                    repository.updateAllocationShift(alloc, ShiftType.SHIFT_3)
                    repository.updateAllocationLocation(alloc, "Office")
                }
                else -> repository.updateAllocationShift(alloc, ShiftType.REST)
            }
        }

        // Add OT for a REST employee (allowed!) and an overlapping OT for Shift 1 employee (warning!)
        repository.addOvertimeEntry(
            dateIso = day1,
            employee = employees[14], // Durgesh Kumar (REST)
            startMinutes = 10 * 60,
            endMinutes = 14 * 60,
            location = "Gate No. 2",
        )
        repository.addOvertimeEntry(
            dateIso = day1,
            employee = employees[0], // Dadan Singh (Shift 1)
            startMinutes = 12 * 60,
            endMinutes = 16 * 60,
            location = "Jali",
        )

        repository.publishRegister(day1)
        val finalReg = repository.observeRegister(day1).first()
        val finalAllocs = repository.observeAllocations(day1).first()
        val finalOts = repository.observeOvertime(day1).first()
        val warnings = DutyRepository.computeOverlapWarnings(finalAllocs, finalOts)
        val summary = DutyRepository.computeSummary(finalAllocs, finalOts, warnings)

        assertEquals(RegisterStatus.PUBLISHED.code, finalReg?.status)
        assertEquals(5, summary.shift1Count)
        assertEquals(5, summary.shift2Count)
        assertEquals(3, summary.shift3Count)
        assertEquals(2, summary.restCount)
        assertEquals(2, summary.otCount)
        assertEquals(1, warnings.size) // Only Dadan Singh overlaps

        // Copy previous day into day 2
        val copiedFrom = repository.copyPreviousDayInto(day2)
        assertEquals(day1, copiedFrom)
        val allocsDay2 = repository.observeAllocations(day2).first()
        assertEquals("Gate No. 1", allocsDay2[0].location)
        assertEquals(ShiftType.SHIFT_3.code, allocsDay2[10].shiftCode)
        assertEquals(ShiftType.REST.code, allocsDay2[14].shiftCode)

        // Verify WhatsApp share caption and FileProvider URI resolution
        val caption = com.example.pdf.DutyShareUtils.buildShareCaption(day1, summary)
        assertTrue(caption.contains("01 Jan 2027"))
        assertTrue(caption.contains("Shift 1: 5"))
        assertTrue(caption.contains("Shift 2: 5"))
        assertTrue(caption.contains("Shift 3: 3"))
        assertTrue(caption.contains("REST: 2"))
        assertTrue(caption.contains("OT: 2"))

        val dummyDir = java.io.File(context.cacheDir, "duty_sheets").apply { mkdirs() }
        val dummyPdf = java.io.File(dummyDir, "Duty_Register_$day1.pdf").apply { writeText("PDF") }
        val uri = com.example.pdf.DutyShareUtils.getPdfUri(context, dummyPdf)
        assertTrue(uri.toString().contains("fileprovider"))
        assertTrue(uri.toString().contains("Duty_Register_$day1.pdf"))
        assertEquals("Duty_Register_${DutyTimeUtils.formatIsoDate(DutyTimeUtils.parseIsoToMillis(day1))}.pdf", dummyPdf.name)
    }

    @Test
    fun defaultEmployeesHaveStableCodesAndLinkUidPersists() = runTest {
        repository.ensureDefaultEmployeesSeeded()
        val employees = repository.observeEmployees().first()
        assertEquals("EMP001", employees[0].resolvedCode)
        assertEquals("EMP015", employees[14].resolvedCode)

        val emp1 = employees[0]
        repository.updateEmployeeLink(emp1.id, "uid_nandan_123", "nandan@example.com")
        val reloaded = repository.observeEmployees().first().first { it.id == emp1.id }
        assertEquals("uid_nandan_123", reloaded.linkedUid)
        assertEquals("nandan@example.com", reloaded.linkedEmail)
    }
}
