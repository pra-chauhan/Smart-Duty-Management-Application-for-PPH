package com.example.ui.screens

import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AddAlarm
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Preview
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.EmployeeEntity
import com.example.data.OvertimeEntryEntity
import com.example.domain.DutyConstants
import com.example.domain.DutyTimeUtils
import com.example.domain.ShiftType
import com.example.ui.ActiveDutyUiState
import com.example.ui.components.DesignationChip
import com.example.ui.components.DutyTopBar
import com.example.ui.components.LocationDropdownField
import com.example.ui.components.WarningBanner
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.OnShiftAmberContainer
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.ShiftAmber
import com.example.ui.theme.ShiftAmberContainer
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.WarningCrimson

@Composable
fun OvertimeScreen(
    state: ActiveDutyUiState,
    employees: List<EmployeeEntity>,
    onAddOvertime: (EmployeeEntity, Int, Int, String, String) -> Unit,
    onUpdateOvertime: (OvertimeEntryEntity, EmployeeEntity, Int, Int, String, String) -> Unit,
    onDeleteOvertime: (OvertimeEntryEntity) -> Unit,
    onOpenPreview: () -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val allocationsByEmpId = remember(state.allocations) {
        state.allocations.associateBy { it.employeeId }
    }
    val warningByOtId = remember(state.overlapWarnings) {
        state.overlapWarnings.associateBy { it.otEntryId }
    }

    var editingEntry by remember { mutableStateOf<OvertimeEntryEntity?>(null) }
    var showForm by remember { mutableStateOf(state.overtimeEntries.isEmpty()) }
    var entryToDelete by remember { mutableStateOf<OvertimeEntryEntity?>(null) }

    var selectedEmployee by remember(employees) { mutableStateOf(employees.firstOrNull()) }
    var startMinutes by remember { mutableIntStateOf(14 * 60) } // 02:00 PM default
    var endMinutes by remember { mutableIntStateOf(18 * 60) }   // 06:00 PM default
    var selectedLocation by remember { mutableStateOf(DutyConstants.LOCATIONS.first()) }
    var notes by remember { mutableStateOf("") }
    var employeeMenuExpanded by remember { mutableStateOf(false) }

    val selectedRegularShift = selectedEmployee?.let { emp ->
        allocationsByEmpId[emp.id]?.let { ShiftType.fromCode(it.shiftCode) }
    } ?: ShiftType.UNASSIGNED

    val hasLiveOverlap = remember(selectedRegularShift, startMinutes, endMinutes) {
        selectedRegularShift.isWorkingShift &&
            DutyTimeUtils.doesShiftOverlapOt(selectedRegularShift, startMinutes, endMinutes)
    }

    fun startNewForm() {
        editingEntry = null
        selectedEmployee = employees.firstOrNull()
        startMinutes = 14 * 60
        endMinutes = 18 * 60
        selectedLocation = DutyConstants.LOCATIONS.first()
        notes = ""
        showForm = true
    }

    fun startEditForm(entry: OvertimeEntryEntity) {
        editingEntry = entry
        selectedEmployee = employees.firstOrNull { it.id == entry.employeeId } ?: employees.firstOrNull()
        startMinutes = entry.startMinutes
        endMinutes = entry.endMinutes
        selectedLocation = entry.location
        notes = entry.notes
        showForm = true
    }

    fun openTimePicker(initialMinutes: Int, onPicked: (Int) -> Unit) {
        val hour = initialMinutes / 60
        val minute = initialMinutes % 60
        TimePickerDialog(
            context,
            { _, pickedHour, pickedMinute ->
                onPicked(pickedHour * 60 + pickedMinute)
            },
            hour,
            minute,
            false,
        ).show()
    }

    entryToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { entryToDelete = null },
            title = { Text("Remove OT Entry?") },
            text = {
                Text("Remove overtime duty for ${target.employeeName} (${DutyTimeUtils.formatTimeRange(target.startMinutes, target.endMinutes)})?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteOvertime(target)
                        entryToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WarningCrimson),
                    modifier = Modifier.testTag("confirm_delete_ot_button"),
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { entryToDelete = null }) {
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
                title = "Overtime (OT) Duty",
                subtitle = "${DutyTimeUtils.formatDisplayDate(state.dateIso)} • ${state.overtimeEntries.size} OT entries",
                onBack = onBack,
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
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = { startNewForm() },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ShiftAmber,
                            contentColor = Color.White,
                        ),
                        contentPadding = PaddingValues(vertical = 14.dp, horizontal = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ot_show_form_button"),
                    ) {
                        Icon(Icons.Default.AddAlarm, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_add_ot), fontWeight = FontWeight.Bold, maxLines = 1)
                    }

                    Button(
                        onClick = onOpenPreview,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NavyPrimary,
                            contentColor = Color.White,
                        ),
                        contentPadding = PaddingValues(vertical = 14.dp, horizontal = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ot_preview_button"),
                    ) {
                        Icon(Icons.Default.Preview, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Preview Duty", fontWeight = FontWeight.Bold, maxLines = 1)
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
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (showForm) {
                    item {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                            border = BorderStroke(1.5.dp, ShiftAmber.copy(alpha = 0.65f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(
                                    text = if (editingEntry != null) "Edit OT Duty" else stringResource(R.string.action_add_ot),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = OnShiftAmberContainer,
                                )
                                Text(
                                    text = "OT is listed separately from regular duty. Employees on REST can also receive OT.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )

                                // Employee Selector
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "Employee Name",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Box {
                                        Surface(
                                            onClick = { employeeMenuExpanded = true },
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            border = BorderStroke(1.dp, OutlineSubtle),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(52.dp)
                                                .testTag("ot_employee_dropdown"),
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 14.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                    modifier = Modifier.weight(1f),
                                                ) {
                                                    Icon(Icons.Default.Person, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(20.dp))
                                                    val empLabel = selectedEmployee?.let { emp ->
                                                        "${String.format("%02d", emp.serialNumber)}. ${emp.name} (${selectedRegularShift.shortLabel})"
                                                    } ?: "Select employee"
                                                    Text(
                                                        text = empLabel,
                                                        style = MaterialTheme.typography.bodyLarge,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                                Icon(Icons.Default.ArrowDropDown, contentDescription = "Choose employee")
                                            }
                                        }

                                        DropdownMenu(
                                            expanded = employeeMenuExpanded,
                                            onDismissRequest = { employeeMenuExpanded = false },
                                            modifier = Modifier.fillMaxWidth(0.85f),
                                        ) {
                                            employees.forEach { emp ->
                                                val shift = allocationsByEmpId[emp.id]?.let { ShiftType.fromCode(it.shiftCode) } ?: ShiftType.UNASSIGNED
                                                DropdownMenuItem(
                                                    text = {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically,
                                                        ) {
                                                            Text(
                                                                text = "${String.format("%02d", emp.serialNumber)}. ${emp.name}",
                                                                style = MaterialTheme.typography.bodyLarge,
                                                                fontWeight = if (selectedEmployee?.id == emp.id) FontWeight.Bold else FontWeight.Normal,
                                                            )
                                                            Text(
                                                                text = shift.label,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            )
                                                        }
                                                    },
                                                    onClick = {
                                                        selectedEmployee = emp
                                                        employeeMenuExpanded = false
                                                    },
                                                )
                                            }
                                        }
                                    }
                                    if (selectedEmployee != null) {
                                        Text(
                                            text = "Regular duty today: ${selectedRegularShift.timingRangeText}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }

                                // Time Pickers Row
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    TimePickerCard(
                                        label = "OT Start Time",
                                        timeText = DutyTimeUtils.formatMinutes12Hour(startMinutes),
                                        onClick = { openTimePicker(startMinutes) { startMinutes = it } },
                                        testTag = "ot_start_time_button",
                                        modifier = Modifier.weight(1f),
                                    )
                                    TimePickerCard(
                                        label = "OT End Time",
                                        timeText = DutyTimeUtils.formatMinutes12Hour(endMinutes),
                                        subLabel = if (DutyTimeUtils.isOvernightRange(startMinutes, endMinutes)) "+1 day" else null,
                                        onClick = { openTimePicker(endMinutes) { endMinutes = it } },
                                        testTag = "ot_end_time_button",
                                        modifier = Modifier.weight(1f),
                                    )
                                }

                                Text(
                                    text = "Duration: ${DutyTimeUtils.formatDuration(startMinutes, endMinutes)}" +
                                        if (DutyTimeUtils.isOvernightRange(startMinutes, endMinutes)) " (extends into next day)" else "",
                                    fontFamily = JetBrainsMono,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = OnShiftAmberContainer,
                                    fontWeight = FontWeight.SemiBold,
                                )

                                // Location Dropdown
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "OT Location",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    LocationDropdownField(
                                        selectedLocation = selectedLocation,
                                        locations = DutyConstants.LOCATIONS,
                                        onLocationSelected = { selectedLocation = it },
                                        label = "OT Location",
                                        testTag = "ot_location_dropdown",
                                    )
                                }

                                OutlinedTextField(
                                    value = notes,
                                    onValueChange = { notes = it },
                                    label = { Text("Note (optional)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                if (hasLiveOverlap) {
                                    WarningBanner(
                                        title = "Timing Overlap Warning",
                                        messages = listOf(
                                            "This OT overlaps with ${selectedEmployee?.name}'s regular ${selectedRegularShift.label} (${selectedRegularShift.timingRangeText}). Please verify times before saving.",
                                        ),
                                        isCritical = false,
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    TextButton(
                                        onClick = {
                                            editingEntry = null
                                            showForm = false
                                        },
                                        modifier = Modifier
                                            .weight(0.8f)
                                            .height(48.dp),
                                    ) {
                                        Text(stringResource(R.string.action_cancel))
                                    }
                                    Button(
                                        onClick = {
                                            val emp = selectedEmployee ?: return@Button
                                            val currentEdit = editingEntry
                                            if (currentEdit != null) {
                                                onUpdateOvertime(currentEdit, emp, startMinutes, endMinutes, selectedLocation, notes)
                                            } else {
                                                onAddOvertime(emp, startMinutes, endMinutes, selectedLocation, notes)
                                            }
                                            editingEntry = null
                                            notes = ""
                                            showForm = false
                                        },
                                        enabled = selectedEmployee != null && selectedLocation.isNotBlank(),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ShiftAmber,
                                            contentColor = Color.White,
                                        ),
                                        modifier = Modifier
                                            .weight(1.4f)
                                            .height(48.dp)
                                            .testTag("ot_save_button"),
                                    ) {
                                        Text(
                                            text = if (editingEntry != null) "Update OT" else "Save OT Duty",
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Header for list
                item {
                    Text(
                        text = "Assigned Overtime Entries (${state.overtimeEntries.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }

                if (state.overtimeEntries.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                            border = BorderStroke(1.dp, OutlineSubtle),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddAlarm,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(38.dp),
                                )
                                Text(
                                    text = "No OT duty added yet",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = "Tap ADD OT DUTY if any employee is working extra hours today.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                } else {
                    itemsIndexed(
                        items = state.overtimeEntries,
                        key = { _, entry -> entry.id },
                    ) { index, entry ->
                        val warning = warningByOtId[entry.id]
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                            border = BorderStroke(
                                width = if (warning != null) 1.5.dp else 1.dp,
                                color = if (warning != null) ShiftAmber else OutlineSubtle,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Surface(
                                            color = ShiftAmberContainer,
                                            shape = RoundedCornerShape(8.dp),
                                        ) {
                                            Text(
                                                text = "OT ${index + 1}",
                                                fontFamily = JetBrainsMono,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = OnShiftAmberContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = entry.employeeName,
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            DesignationChip(designation = entry.designation)
                                        }
                                    }
                                    Row {
                                        IconButton(onClick = { startEditForm(entry) }) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = stringResource(R.string.cd_edit_ot),
                                                tint = NavyPrimary,
                                            )
                                        }
                                        IconButton(onClick = { entryToDelete = entry }) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = stringResource(R.string.cd_delete_ot),
                                                tint = WarningCrimson,
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    ) {
                                        Icon(Icons.Default.AccessTime, contentDescription = null, tint = ShiftAmber, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = DutyTimeUtils.formatTimeRange(entry.startMinutes, entry.endMinutes),
                                            fontFamily = JetBrainsMono,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(Icons.Default.LocationOn, contentDescription = null, tint = NavyPrimary, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = entry.location,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }

                                if (entry.notes.isNotBlank()) {
                                    Text(
                                        text = "Note: ${entry.notes}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                if (warning != null) {
                                    WarningBanner(
                                        title = "Overlaps Regular Duty",
                                        messages = listOf(warning.message),
                                        isCritical = false,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TimePickerCard(
    label: String,
    timeText: String,
    subLabel: String? = null,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, OutlineSubtle),
        modifier = modifier.testTag(testTag),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.AccessTime,
                    contentDescription = null,
                    tint = ShiftAmber,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = timeText,
                    fontFamily = JetBrainsMono,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (!subLabel.isNullOrBlank()) {
                Text(
                    text = subLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = ShiftAmber,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
