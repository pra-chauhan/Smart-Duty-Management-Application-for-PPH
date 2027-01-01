package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.EmployeeEntity
import com.example.domain.DutyConstants
import com.example.ui.components.DesignationChip
import com.example.ui.components.DutyTopBar
import com.example.ui.components.SerialBadge
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceWhite

@Composable
fun EmployeesScreen(
    employees: List<EmployeeEntity>,
    onUpdateEmployee: (EmployeeEntity) -> Unit,
    onAddEmployee: (Int, String, String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    var editingEmployee by remember { mutableStateOf<EmployeeEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    editingEmployee?.let { emp ->
        EmployeeEditorDialog(
            title = "Edit Employee",
            initialSerial = emp.serialNumber.toString(),
            initialName = emp.name,
            initialDesignation = emp.designation,
            onDismiss = { editingEmployee = null },
            onSave = { serial, name, designation ->
                onUpdateEmployee(emp.copy(serialNumber = serial, name = name, designation = designation))
                editingEmployee = null
            },
        )
    }

    if (showAddDialog) {
        val nextSerial = (employees.maxOfOrNull { it.serialNumber } ?: 0) + 1
        EmployeeEditorDialog(
            title = "Add Employee",
            initialSerial = nextSerial.toString(),
            initialName = "",
            initialDesignation = "Guard",
            onDismiss = { showAddDialog = false },
            onSave = { serial, name, designation ->
                onAddEmployee(serial, name, designation)
                showAddDialog = false
            },
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            DutyTopBar(
                title = "Employees",
                subtitle = "${employees.size} permanent staff",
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
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Button(
                        onClick = { showAddDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary, contentColor = Color.White),
                        contentPadding = PaddingValues(vertical = 15.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_employee_button"),
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(22.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Add New Employee", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text(
                        text = "Tap Edit to update any employee name, designation, or serial number. Past published duty sheets keep their original records.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
                    )
                }

                items(
                    items = employees,
                    key = { it.id },
                ) { emp ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                        border = BorderStroke(1.dp, OutlineSubtle),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SerialBadge(serialNumber = emp.serialNumber)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = emp.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                DesignationChip(designation = emp.designation)
                            }
                            IconButton(
                                onClick = { editingEmployee = emp },
                                modifier = Modifier.testTag("edit_employee_${emp.serialNumber}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = stringResource(R.string.cd_edit_employee),
                                    tint = NavyPrimary,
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
private fun EmployeeEditorDialog(
    title: String,
    initialSerial: String,
    initialName: String,
    initialDesignation: String,
    onDismiss: () -> Unit,
    onSave: (Int, String, String) -> Unit,
) {
    var serialText by remember { mutableStateOf(initialSerial) }
    var nameText by remember { mutableStateOf(initialName) }
    var designation by remember { mutableStateOf(initialDesignation) }
    val serialInt = serialText.toIntOrNull()
    val isValid = nameText.trim().isNotEmpty() && designation.trim().isNotEmpty() && serialInt != null && serialInt > 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = serialText,
                    onValueChange = { serialText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Serial No.") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it },
                    label = { Text("Employee Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("employee_name_input"),
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Designation",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DutyConstants.DESIGNATIONS.forEach { role ->
                            FilterChip(
                                selected = designation.equals(role, ignoreCase = true),
                                onClick = { designation = role },
                                label = { Text(role, fontWeight = FontWeight.SemiBold) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = designation,
                        onValueChange = { designation = it },
                        label = { Text("Custom Designation (if any)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isValid && serialInt != null) {
                        onSave(serialInt, nameText.trim(), designation.trim())
                    }
                },
                enabled = isValid,
                modifier = Modifier.testTag("employee_save_button"),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
