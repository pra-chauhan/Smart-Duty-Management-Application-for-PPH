package com.example.ui.employee

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.EventBusy
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreTime
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.cloud.CloudDutyAllocation
import com.example.data.cloud.CloudOvertimeEntry
import com.example.domain.DutyTimeUtils
import com.example.domain.EmployeeAnalysisCalculator
import com.example.domain.ShiftType
import com.example.ui.components.DesignationChip
import com.example.ui.theme.ForestGreenContainer
import com.example.ui.theme.NavyContainer
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.OnForestGreenContainer
import com.example.ui.theme.OnRestSlateContainer
import com.example.ui.theme.OnShiftAmberContainer
import com.example.ui.theme.OnShiftIndigoContainer
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.RestSlateContainer
import com.example.ui.theme.ShiftAmberContainer
import com.example.ui.theme.ShiftIndigoContainer
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.WarningCrimson
import com.example.ui.theme.WarningCrimsonContainer

@Composable
fun TodayDutyTab(state: EmployeeDashboardUiState) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(
                text = "TODAY'S DUTY",
                style = MaterialTheme.typography.labelLarge,
                color = NavyPrimary,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = DutyTimeUtils.formatLongDisplayDate(state.todayIso),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        item {
            val today = state.todayAllocation
            if (today == null) {
                EmptySectionCard(
                    title = "Not Published Yet",
                    subtitle = "Today's duty sheet will appear here automatically as soon as the Admin publishes it. Draft rosters stay hidden.",
                )
            } else {
                RegularDutyHeroCard(today)
            }
        }

        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(Icons.Default.MoreTime, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(20.dp))
                Text(
                    text = "TODAY'S OVERTIME (OT)",
                    style = MaterialTheme.typography.labelLarge,
                    color = NavyPrimary,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        if (state.todayOvertime.isEmpty()) {
            item {
                EmptySectionCard(
                    title = "No Overtime Assigned",
                    subtitle = "If the supervisor assigns extra OT duty today (even on a REST day), it will show here separately from regular shift duty.",
                )
            }
        } else {
            items(state.todayOvertime, key = { it.docId }) { ot ->
                OvertimeEntryCard(ot = ot, showDate = false)
            }
        }
    }
}

@Composable
fun DutyHistoryTab(state: EmployeeDashboardUiState) {
    val otCountByDate = state.overtimeEntries.groupBy { it.dateIso }.mapValues { it.value.size }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Text(
                text = "DUTY HISTORY",
                style = MaterialTheme.typography.labelLarge,
                color = NavyPrimary,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "${state.allocations.size} published days recorded",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (state.allocations.isEmpty()) {
            item {
                EmptySectionCard(
                    title = "No Published History Yet",
                    subtitle = "Only published records assigned to your account (${state.employeeId}) appear here.",
                )
            }
        } else {
            items(state.allocations, key = { it.docId }) { alloc ->
                val otCount = otCountByDate[alloc.dateIso] ?: 0
                HistoryAllocationCard(alloc = alloc, otCount = otCount)
            }
        }
    }
}

@Composable
fun MyOvertimeTab(state: EmployeeDashboardUiState) {
    val dailyHours = EmployeeAnalysisCalculator.formatHoursFromMinutes(state.todayOtMinutes)
    val monthlyHours = EmployeeAnalysisCalculator.formatHoursFromMinutes(state.monthlyAnalysis.totalOtMinutes)
    val yearlyHours = EmployeeAnalysisCalculator.formatHoursFromMinutes(state.yearlyAnalysis.totalOtMinutes)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "MY OVERTIME",
                style = MaterialTheme.typography.labelLarge,
                color = NavyPrimary,
                fontWeight = FontWeight.Bold,
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MetricTile("Today", dailyHours, NavyContainer, NavyPrimary, Modifier.weight(1f))
                MetricTile(
                    EmployeeAnalysisCalculator.formatMonthLabel(state.selectedMonth),
                    monthlyHours,
                    ShiftAmberContainer,
                    OnShiftAmberContainer,
                    Modifier.weight(1f),
                )
                MetricTile(
                    state.selectedYear,
                    yearlyHours,
                    ForestGreenContainer,
                    OnForestGreenContainer,
                    Modifier.weight(1f),
                )
            }
        }

        if (state.otByDate.isEmpty()) {
            item {
                EmptySectionCard(
                    title = "No Overtime Records",
                    subtitle = "Published overtime entries assigned to you will appear here with date, start/end times, location, and overnight hours.",
                )
            }
        } else {
            items(state.otByDate, key = { it.dateIso }) { day ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                    border = BorderStroke(1.dp, OutlineSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = DutyTimeUtils.formatDisplayDate(day.dateIso),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            Surface(color = NavyContainer, shape = RoundedCornerShape(8.dp)) {
                                Text(
                                    text = EmployeeAnalysisCalculator.formatHoursFromMinutes(day.totalMinutes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NavyPrimary,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                        day.entries.forEach { ot ->
                            OvertimeEntryCard(ot = ot, showDate = false)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MyAnalysisTab(
    state: EmployeeDashboardUiState,
    onSelectMonth: (String) -> Unit,
    onSelectYear: (String) -> Unit,
) {
    val monthly = state.monthlyAnalysis
    val yearly = state.yearlyAnalysis
    val totalMonthShiftDays = (monthly.shift1Days + monthly.shift2Days + monthly.shift3Days).coerceAtLeast(1)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "MY DUTY ANALYSIS",
                style = MaterialTheme.typography.labelLarge,
                color = NavyPrimary,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "Monthly Summary • ${EmployeeAnalysisCalculator.formatMonthLabel(state.selectedMonth)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.availableMonths.forEach { month ->
                    FilterChip(
                        selected = month == state.selectedMonth,
                        onClick = { onSelectMonth(month) },
                        label = { Text(EmployeeAnalysisCalculator.formatMonthLabel(month)) },
                    )
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Regular Days", monthly.regularDutyDays.toString(), ForestGreenContainer, OnForestGreenContainer, Modifier.weight(1f))
                MetricTile("REST Days", monthly.restDays.toString(), RestSlateContainer, OnRestSlateContainer, Modifier.weight(1f))
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MetricTile("Regular Hours", EmployeeAnalysisCalculator.formatDecimalHours(monthly.totalRegularHours), NavyContainer, NavyPrimary, Modifier.weight(1f))
                MetricTile("OT Hours", EmployeeAnalysisCalculator.formatHoursFromMinutes(monthly.totalOtMinutes), ShiftAmberContainer, OnShiftAmberContainer, Modifier.weight(1f))
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                border = BorderStroke(1.dp, OutlineSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Shift-wise Breakdown", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    ShiftBreakdownBar("Shift 1 (7h)", monthly.shift1Days, monthly.shift1Days.toFloat() / totalMonthShiftDays, OnForestGreenContainer, ForestGreenContainer)
                    ShiftBreakdownBar("Shift 2 (8h)", monthly.shift2Days, monthly.shift2Days.toFloat() / totalMonthShiftDays, OnShiftAmberContainer, ShiftAmberContainer)
                    ShiftBreakdownBar("Shift 3 (9h overnight)", monthly.shift3Days, monthly.shift3Days.toFloat() / totalMonthShiftDays, OnShiftIndigoContainer, ShiftIndigoContainer)
                }
            }
        }

        item {
            Text(
                text = "Yearly Summary • ${state.selectedYear}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                state.availableYears.forEach { year ->
                    FilterChip(
                        selected = year == state.selectedYear,
                        onClick = { onSelectYear(year) },
                        label = { Text(year) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                border = BorderStroke(1.dp, OutlineSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProfileKeyValueRow("Regular Duty Days", "${yearly.regularDutyDays}")
                    ProfileKeyValueRow("REST Days", "${yearly.restDays}")
                    ProfileKeyValueRow("Regular Hours", EmployeeAnalysisCalculator.formatDecimalHours(yearly.totalRegularHours))
                    ProfileKeyValueRow("Overtime Hours", EmployeeAnalysisCalculator.formatHoursFromMinutes(yearly.totalOtMinutes))
                    ProfileKeyValueRow("Combined Hours", EmployeeAnalysisCalculator.formatDecimalHours(yearly.totalCombinedHours))
                    ProfileKeyValueRow("Shifts (S1 / S2 / S3)", "${yearly.shift1Days} / ${yearly.shift2Days} / ${yearly.shift3Days}")
                }
            }
        }
    }
}

@Composable
fun MyProfileTab(
    state: EmployeeDashboardUiState,
    onSignOut: () -> Unit,
) {
    val isOffline = (state.loadState as? EmployeeLoadState.Ready)?.isOfflineCache == true
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text(
                text = "MY PROFILE",
                style = MaterialTheme.typography.labelLarge,
                color = NavyPrimary,
                fontWeight = FontWeight.Bold,
            )
        }

        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                border = BorderStroke(1.dp, OutlineSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(NavyContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Default.Person, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(30.dp))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(state.displayName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                DesignationChip(state.profile?.designation?.ifBlank { "Staff" } ?: "Staff")
                                Surface(color = NavyContainer, shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        state.employeeId,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NavyPrimary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                    }

                    ProfileKeyValueRow("Employee ID", state.employeeId)
                    ProfileKeyValueRow("Designation", state.profile?.designation ?: "Assigned by Admin")
                    ProfileKeyValueRow("Google Email", state.email.ifBlank { "Not available" })
                    ProfileKeyValueRow("Account Role", "EMPLOYEE (Read-only)")
                    Column {
                        Text("Firebase UID", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(state.uid, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(
                            imageVector = if (isOffline) Icons.Default.CloudOff else Icons.Default.CloudDone,
                            contentDescription = null,
                            tint = if (isOffline) OnShiftAmberContainer else OnForestGreenContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (isOffline) "Viewing cached offline data" else "Live sync active",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isOffline) OnShiftAmberContainer else OnForestGreenContainer,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        item {
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(containerColor = WarningCrimsonContainer, contentColor = WarningCrimson),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(vertical = 14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("employee_sign_out_button"),
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sign Out", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun RegularDutyHeroCard(alloc: CloudDutyAllocation) {
    val shift = ShiftType.fromCode(alloc.shiftCode)
    val (bg, fg) = shiftColors(shift)
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = bg),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Surface(color = Color.White.copy(alpha = 0.65f), shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = if (shift == ShiftType.REST) "REST DAY" else "REGULAR DUTY",
                        style = MaterialTheme.typography.labelSmall,
                        color = fg,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                if (shift.isWorkingShift) {
                    Text(
                        text = "${EmployeeAnalysisCalculator.formatDecimalHours(shift.regularHours)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = fg,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Text(
                text = shift.label,
                style = MaterialTheme.typography.headlineMedium,
                color = fg,
                fontWeight = FontWeight.ExtraBold,
            )
            if (shift == ShiftType.REST) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.EventBusy, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
                    Text("Off duty from regular shift today", style = MaterialTheme.typography.bodyMedium, color = fg)
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.AccessTime, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
                    val overnight = if (alloc.extendsNextDay) " (+1 day)" else ""
                    Text(
                        text = "${alloc.startTime} – ${alloc.endTime}$overnight",
                        style = MaterialTheme.typography.titleMedium,
                        color = fg,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
                    Text(
                        text = alloc.location.ifBlank { "Location pending" },
                        style = MaterialTheme.typography.titleMedium,
                        color = fg,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun HistoryAllocationCard(alloc: CloudDutyAllocation, otCount: Int) {
    val shift = ShiftType.fromCode(alloc.shiftCode)
    val (bg, fg) = shiftColors(shift)
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
        border = BorderStroke(1.dp, OutlineSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(color = bg, shape = RoundedCornerShape(10.dp)) {
                Text(
                    text = shift.shortLabel,
                    style = MaterialTheme.typography.titleSmall,
                    color = fg,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(DutyTimeUtils.formatDisplayDate(alloc.dateIso), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                val detail = if (shift == ShiftType.REST) {
                    "REST — Off Duty"
                } else {
                    val next = if (alloc.extendsNextDay) " (+1d)" else ""
                    "${alloc.startTime}–${alloc.endTime}$next • ${alloc.location}"
                }
                Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (otCount > 0) {
                Surface(color = NavyContainer, shape = RoundedCornerShape(8.dp)) {
                    Text(
                        "+$otCount OT",
                        style = MaterialTheme.typography.labelSmall,
                        color = NavyPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun OvertimeEntryCard(ot: CloudOvertimeEntry, showDate: Boolean) {
    val range = DutyTimeUtils.formatTimeRange(ot.startMinutes.toInt(), ot.endMinutes.toInt())
    val dur = EmployeeAnalysisCalculator.formatHoursFromMinutes(
        if (ot.durationMinutes > 0L) ot.durationMinutes.toInt()
        else DutyTimeUtils.durationMinutes(ot.startMinutes.toInt(), ot.endMinutes.toInt()),
    )
    Surface(
        color = NavyContainer.copy(alpha = 0.55f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (showDate) DutyTimeUtils.formatDisplayDate(ot.dateIso) else range,
                    style = MaterialTheme.typography.titleSmall,
                    color = NavyPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Surface(color = SurfaceWhite, shape = RoundedCornerShape(6.dp)) {
                    Text(
                        text = dur,
                        style = MaterialTheme.typography.labelSmall,
                        color = NavyPrimary,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
            }
            if (showDate) {
                Text(range, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(Icons.Default.LocationOn, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(16.dp))
                Text(ot.location, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
            }
            if (ot.notes.isNotBlank()) {
                Text(ot.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun MetricTile(label: String, value: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Surface(color = bg, shape = RoundedCornerShape(14.dp), modifier = modifier) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(value, style = MaterialTheme.typography.titleLarge, color = fg, fontWeight = FontWeight.ExtraBold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = fg, textAlign = TextAlign.Center, maxLines = 1)
        }
    }
}

@Composable
private fun ShiftBreakdownBar(label: String, count: Int, fraction: Float, fg: Color, bg: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            Text("$count days", style = MaterialTheme.typography.bodySmall, color = fg, fontWeight = FontWeight.Bold)
        }
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            color = fg,
            trackColor = bg,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(50)),
        )
    }
}

@Composable
private fun ProfileKeyValueRow(key: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(key, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun EmptySectionCard(title: String, subtitle: String) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
        border = BorderStroke(1.dp, OutlineSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(Icons.Default.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(28.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        }
    }
}

private fun shiftColors(shift: ShiftType): Pair<Color, Color> = when (shift) {
    ShiftType.SHIFT_1 -> ForestGreenContainer to OnForestGreenContainer
    ShiftType.SHIFT_2 -> ShiftAmberContainer to OnShiftAmberContainer
    ShiftType.SHIFT_3 -> ShiftIndigoContainer to OnShiftIndigoContainer
    ShiftType.REST -> RestSlateContainer to OnRestSlateContainer
    ShiftType.UNASSIGNED -> RestSlateContainer to OnRestSlateContainer
}
