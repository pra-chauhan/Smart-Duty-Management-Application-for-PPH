package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import com.example.data.cloud.CloudDutyAllocation
import com.example.data.cloud.CloudEmployee
import com.example.data.cloud.CloudOvertimeEntry
import com.example.domain.ShiftType
import com.example.ui.employee.EmployeeDashboardScreen
import com.example.ui.employee.EmployeeDashboardUiState
import com.example.ui.employee.EmployeeLoadState
import com.example.ui.theme.DutyRegisterTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainActivityUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun waitForText(text: String, timeoutMillis: Long = 5000) {
        composeRule.waitUntil(timeoutMillis) {
            composeRule.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun employeeDashboardShowsRestAndOtAndNavigatesAllFiveSections() {
        val today = "2027-01-01"
        val sampleState = EmployeeDashboardUiState(
            loadState = EmployeeLoadState.Ready(isOfflineCache = false, hasPendingWrites = false),
            todayIso = today,
            employeeId = "EMP001",
            email = "nandan@example.com",
            displayName = "Dadan Singh",
            uid = "uid_nandan_001",
            profile = CloudEmployee(
                employeeId = "EMP001",
                serialNumber = 1L,
                name = "Dadan Singh",
                designation = "Gunman",
                active = true,
                linkedUid = "uid_nandan_001",
                linkedEmail = "nandan@example.com",
            ),
            allocations = listOf(
                CloudDutyAllocation(
                    docId = "2027-01-01_EMP001",
                    dateIso = today,
                    employeeId = "EMP001",
                    shiftCode = ShiftType.REST.code,
                    startTime = "REST",
                    endTime = "REST",
                    location = "REST",
                    extendsNextDay = false,
                    regularHours = 0.0,
                    published = true,
                ),
                CloudDutyAllocation(
                    docId = "2026-12-31_EMP001",
                    dateIso = "2026-12-31",
                    employeeId = "EMP001",
                    shiftCode = ShiftType.SHIFT_3.code,
                    startTime = "10:00 PM",
                    endTime = "07:00 AM",
                    location = "Gate No. 1",
                    extendsNextDay = true,
                    regularHours = 9.0,
                    published = true,
                ),
            ),
            overtimeEntries = listOf(
                CloudOvertimeEntry(
                    docId = "2027-01-01_EMP001_1",
                    dateIso = today,
                    employeeId = "EMP001",
                    startMinutes = 10 * 60L,
                    endMinutes = 14 * 60L,
                    durationMinutes = 240L,
                    location = "Plant",
                    extendsNextDay = false,
                    notes = "Extra gate support",
                    published = true,
                ),
            ),
            selectedMonth = "2027-01",
            selectedYear = "2027",
        )

        composeRule.setContent {
            DutyRegisterTheme {
                EmployeeDashboardScreen(
                    state = sampleState,
                    onSelectMonth = {},
                    onSelectYear = {},
                    onRetry = {},
                    onSignOut = {},
                )
            }
        }

        // 1. TODAY'S DUTY shows REST + separate OT (scroll to OT item on compact viewport)
        waitForText("TODAY'S DUTY")
        waitForText("REST DAY")
        composeRule.onNode(androidx.compose.ui.test.hasScrollToIndexAction()).performScrollToIndex(3)
        waitForText("Extra gate support")

        // 2. DUTY HISTORY
        composeRule.onNodeWithTag("emp_tab_history").performClick()
        waitForText("DUTY HISTORY")
        waitForText("2 published days recorded")

        // 3. MY OVERTIME
        composeRule.onNodeWithTag("emp_tab_ot").performClick()
        waitForText("MY OVERTIME")
        waitForText("Plant")

        // 4. MY DUTY ANALYSIS
        composeRule.onNodeWithTag("emp_tab_analysis").performClick()
        waitForText("MY DUTY ANALYSIS")
        composeRule.onNode(androidx.compose.ui.test.hasScrollToIndexAction()).performScrollToIndex(3)
        waitForText("Shift-wise Breakdown")

        // 5. MY PROFILE
        composeRule.onNodeWithTag("emp_tab_profile").performClick()
        waitForText("MY PROFILE")
        waitForText("nandan@example.com")
        composeRule.onNode(androidx.compose.ui.test.hasScrollToIndexAction()).performScrollToIndex(2)
        composeRule.onNodeWithTag("employee_sign_out_button").assertIsDisplayed()
    }
}
