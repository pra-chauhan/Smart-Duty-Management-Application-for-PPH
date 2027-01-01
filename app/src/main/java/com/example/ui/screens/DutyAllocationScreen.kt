package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AddAlarm
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DutyAllocationEntity
import com.example.domain.DutyConstants
import com.example.domain.DutyTimeUtils
import com.example.domain.ShiftType
import com.example.ui.ActiveDutyUiState
import com.example.ui.components.DesignationChip
import com.example.ui.components.DutyTopBar
import com.example.ui.components.LocationDropdownField
import com.example.ui.components.SerialBadge
import com.example.ui.components.shiftColors
import com.example.ui.components.shiftTextColor
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NavyContainer
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.OnShiftAmberContainer
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.RestSlateContainer
import com.example.ui.theme.ShiftAmberContainer
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.WarningCrimson
import com.example.ui.theme.WarningCrimsonContainer

private enum class AllocationFilter(val label: String) {
    ALL("All"),
    UNASSIGNED("Pending"),
    SHIFT_1("Shift 1"),
    SHIFT_2("Shift 2"),
    SHIFT_3("Shift 3"),
    REST("REST"),
}

@Composable
fun DutyAllocationScreen(
    state: ActiveDutyUiState,
    onShiftSelected: (DutyAllocationEntity, ShiftType) -> Unit,
    onLocationSelected: (DutyAllocationEntity, String) -> Unit,
    onCopyPreviousDay: () -> Unit,
    onSaveDraft: () -> Unit,
    onOpenOvertime: () -> Unit,
    onOpenPreview: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    var selectedFilter by remember { mutableStateOf(AllocationFilter.ALL) }
    var showCopyConfirm by remember { mutableStateOf(false) }

    val otEmployeeIds = remember(state.overtimeEntries) {
        state.overtimeEntries.map { it.employeeId }.toSet()
    }

    val filteredAllocations = remember(state.allocations, selectedFilter) {
        when (selectedFilter) {
            AllocationFilter.ALL -> state.allocations
            AllocationFilter.UNASSIGNED -> state.allocations.filter {
                val shift = ShiftType.fromCode(it.shiftCode)
                shift == ShiftType.UNASSIGNED || (shift.isWorkingShift && (it.location.isBlank() || it.location == "REST"))
            }
            AllocationFilter.SHIFT_1 -> state.allocations.filter { it.shiftCode == ShiftType.SHIFT_1.code }
            AllocationFilter.SHIFT_2 -> state.allocations.filter { it.shiftCode == ShiftType.SHIFT_2.code }
            AllocationFilter.SHIFT_3 -> state.allocations.filter { it.shiftCode == ShiftType.SHIFT_3.code }
            AllocationFilter.REST -> state.allocations.filter { it.shiftCode == ShiftType.REST.code }
        }
    }

    if (showCopyConfirm) {
        AlertDialog(
            onDismissRequest = { showCopyConfirm = false },
            title = { Text("Copy Previous Day Duty?") },
            text = {
                Text("This will replace the current shift and location selections for ${DutyTimeUtils.formatShortDisplayDate(state.dateIso)} with the most recent previous day's duty sheet. You can still change anything afterwards.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCopyConfirm = false
                        onCopyPreviousDay()
                    },
                    modifier = Modifier.testTag("confirm_copy_previous_button"),
                ) {
                    Text("Copy Shifts")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCopyConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            DutyTopBar(
                title = "Daily Duty",
                subtitle = "${DutyTimeUtils.formatDisplayDate(state.dateIso)} • ${state.summary.assignedCount}/${state.summary.totalEmployees} done",
                onBack = onBack,
                actions = {
                    TextButton(
                        onClick = {
                            if (state.summary.assignedCount > 0) {
                                showCopyConfirm = true
                            } else {
                                onCopyPreviousDay()
                            }
                        },
                        modifier = Modifier.testTag("copy_previous_day_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = stringResource(R.string.cd_copy_previous),
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Copy Prev", fontWeight = FontWeight.Bold)
                    }
                },
            )
        },
        bottomBar = {
            Surface(
                color = SurfaceWhite,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, OutlineSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onSaveDraft,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, NavyPrimary),
                        contentPadding = PaddingValues(vertical = 13.dp, horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("allocation_save_draft_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Save,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Save Draft",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }

                    OutlinedButton(
                        onClick = onOpenOvertime,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.5.dp, NavyPrimary),
                        contentPadding = PaddingValues(vertical = 13.dp, horizontal = 8.dp),
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("allocation_open_ot_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddAlarm,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (state.summary.otCount > 0) "OT (${state.summary.otCount})" else "Add OT",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }

                    Button(
                        onClick = onOpenPreview,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NavyPrimary,
                            contentColor = Color.White,
                        ),
                        contentPadding = PaddingValues(vertical = 13.dp, horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("allocation_preview_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Preview,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Preview",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
            ) {
                if (state.isPublished) {
                    Surface(
                        color = ShiftAmberContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = OnShiftAmberContainer,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "This duty sheet was already published. Changes save immediately — share the updated PDF again when done.",
                                style = MaterialTheme.typography.bodySmall,
                                color = OnShiftAmberContainer,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }

                // Filter chip row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AllocationFilter.entries.forEach { filter ->
                        val count = when (filter) {
                            AllocationFilter.ALL -> state.summary.totalEmployees
                            AllocationFilter.UNASSIGNED -> state.summary.unassignedCount + state.summary.missingLocationCount
                            AllocationFilter.SHIFT_1 -> state.summary.shift1Count
                            AllocationFilter.SHIFT_2 -> state.summary.shift2Count
                            AllocationFilter.SHIFT_3 -> state.summary.shift3Count
                            AllocationFilter.REST -> state.summary.restCount
                        }
                        val selected = selectedFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = { selectedFilter = filter },
                            label = {
                                Text(
                                    text = "${filter.label} ($count)",
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NavyPrimary,
                                selectedLabelColor = Color.White,
                            ),
                            modifier = Modifier.height(40.dp),
                        )
                    }
                }

                LazyColumn(
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(
                        items = filteredAllocations,
                        key = { it.employeeId },
                    ) { allocation ->
                        EmployeeAllocationCard(
                            allocation = allocation,
                            hasOt = otEmployeeIds.contains(allocation.employeeId),
                            onShiftSelected = { shift -> onShiftSelected(allocation, shift) },
                            onLocationSelected = { loc -> onLocationSelected(allocation, loc) },
                        )
                    }

                    if (filteredAllocations.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = "No employees in this filter.",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmployeeAllocationCard(
    allocation: DutyAllocationEntity,
    hasOt: Boolean,
    onShiftSelected: (ShiftType) -> Unit,
    onLocationSelected: (String) -> Unit,
) {
    val currentShift = ShiftType.fromCode(allocation.shiftCode)
    val needsLocation = currentShift.isWorkingShift && (allocation.location.isBlank() || allocation.location == "REST")
    val borderColor = when {
        currentShift == ShiftType.UNASSIGNED -> WarningCrimson.copy(alpha = 0.45f)
        needsLocation -> WarningCrimson.copy(alpha = 0.45f)
        else -> OutlineSubtle
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
        border = BorderStroke(if (currentShift == ShiftType.UNASSIGNED || needsLocation) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("allocation_card_${allocation.serialNumber}"),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Employee Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SerialBadge(serialNumber = allocation.serialNumber)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = allocation.employeeName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        DesignationChip(designation = allocation.designation)
                        if (hasOt) {
                            Surface(
                                color = ShiftAmberContainer,
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                Text(
                                    text = "+ OT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OnShiftAmberContainer,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                }
                if (currentShift == ShiftType.UNASSIGNED) {
                    Surface(
                        color = WarningCrimsonContainer,
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text(
                            text = "Select",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarningCrimson,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            // 4 Large Shift Selection Buttons (S1, S2, S3, REST)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ShiftOptionButton(
                    shift = ShiftType.SHIFT_1,
                    label = "Shift 1",
                    icon = Icons.Default.WbSunny,
                    selected = currentShift == ShiftType.SHIFT_1,
                    onClick = { onShiftSelected(ShiftType.SHIFT_1) },
                    testTag = "shift_1_${allocation.serialNumber}",
                    modifier = Modifier.weight(1f),
                )
                ShiftOptionButton(
                    shift = ShiftType.SHIFT_2,
                    label = "Shift 2",
                    icon = Icons.Default.WbTwilight,
                    selected = currentShift == ShiftType.SHIFT_2,
                    onClick = { onShiftSelected(ShiftType.SHIFT_2) },
                    testTag = "shift_2_${allocation.serialNumber}",
                    modifier = Modifier.weight(1f),
                )
                ShiftOptionButton(
                    shift = ShiftType.SHIFT_3,
                    label = "Shift 3",
                    icon = Icons.Default.Bedtime,
                    selected = currentShift == ShiftType.SHIFT_3,
                    onClick = { onShiftSelected(ShiftType.SHIFT_3) },
                    testTag = "shift_3_${allocation.serialNumber}",
                    modifier = Modifier.weight(1f),
                )
                ShiftOptionButton(
                    shift = ShiftType.REST,
                    label = "REST",
                    icon = null,
                    selected = currentShift == ShiftType.REST,
                    onClick = { onShiftSelected(ShiftType.REST) },
                    testTag = "shift_rest_${allocation.serialNumber}",
                    modifier = Modifier.weight(1f),
                )
            }

            // Auto-populated Timing & Location OR REST banner
            AnimatedVisibility(visible = currentShift.isWorkingShift) {
                val (bg, accent) = shiftColors(currentShift)
                val fg = shiftTextColor(currentShift)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(bg, RoundedCornerShape(10.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.AccessTime,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = currentShift.timingRangeText,
                            fontFamily = JetBrainsMono,
                            style = MaterialTheme.typography.bodyMedium,
                            color = fg,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    LocationDropdownField(
                        selectedLocation = if (allocation.location == "REST") "" else allocation.location,
                        locations = DutyConstants.LOCATIONS,
                        onLocationSelected = onLocationSelected,
                        label = "Duty Location",
                        isError = needsLocation,
                        testTag = "location_${allocation.serialNumber}",
                    )
                }
            }

            AnimatedVisibility(visible = currentShift == ShiftType.REST) {
                Surface(
                    color = RestSlateContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "REST — No shift timing or location today",
                        style = MaterialTheme.typography.bodyMedium,
                        color = shiftTextColor(ShiftType.REST),
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ShiftOptionButton(
    shift: ShiftType,
    label: String,
    icon: ImageVector?,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val (container, accent) = shiftColors(shift)
    val bg = if (selected) accent else MaterialTheme.colorScheme.surfaceVariant
    val fg = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
    val borderColor = if (selected) accent else OutlineSubtle

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = bg,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .height(50.dp)
            .testTag(testTag),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (selected) Color.White else accent,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
            )
        }
    }
}
