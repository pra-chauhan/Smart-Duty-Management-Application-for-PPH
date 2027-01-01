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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.example.ui.theme.ForestGreenContainer
import com.example.ui.theme.NavyContainer
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.OnForestGreenContainer
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.WarningCrimson

@Composable
fun EmployeesScreen(
    employees: List<EmployeeEntity>,
    onUpdateEmployee: (EmployeeEntity) -> Unit,
    onAddEmployee: (Int, String, String) -> Unit,
    onDeleteEmployee: (EmployeeEntity) -> Unit,
    onBack: () -> Unit,
    onLinkAccount: ((EmployeeEntity, String, String) -> Unit)? = null,
    onUnlinkAccount: ((EmployeeEntity) -> Unit)? = null,
) {
    BackHandler { onBack() }

    var editingEmployee by remember { mutableStateOf<EmployeeEntity?>(null) }
    var deletingEmployee by remember { mutableStateOf<EmployeeEntity?>(null) }
    var linkingEmployee by remember { mutableStateOf<EmployeeEntity?>(null) }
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

    linkingEmployee?.let { emp ->
        LinkAccountDialog(
            employee = emp,
            onDismiss = { linkingEmployee = null },
            onLink = { uid, email ->
                onLinkAccount?.invoke(emp, uid, email)
                linkingEmployee = null
            },
            onUnlink = {
                onUnlinkAccount?.invoke(emp)
                linkingEmployee = null
            },
        )
    }

    deletingEmployee?.let { emp ->
        AlertDialog(
            onDismissRequest = { deletingEmployee = null },
            title = { Text("Delete Employee?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Remove ${emp.name} (${emp.designation}) from the active employee list? " +
                        "Past published duty sheets will keep their original record safely.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteEmployee(emp)
                        deletingEmployee = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WarningCrimson, contentColor = Color.White),
                    modifier = Modifier.testTag("confirm_delete_employee_button"),
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingEmployee = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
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
                        text = "Tap an employee or Edit to update details, or Delete to remove with confirmation. Past published duty sheets remain unchanged.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp),
                    )
                }

                items(
                    items = employees,
                    key = { it.id },
                ) { emp ->
                    Surface(
                        onClick = { editingEmployee = emp },
                        shape = RoundedCornerShape(14.dp),
                        color = SurfaceWhite,
                        border = BorderStroke(1.dp, OutlineSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("employee_card_${emp.serialNumber}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    DesignationChip(designation = emp.designation)
                                    Surface(
                                        color = NavyContainer,
                                        shape = RoundedCornerShape(6.dp),
                                    ) {
                                        Text(
                                            text = emp.resolvedCode,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = NavyPrimary,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                    if (!emp.linkedUid.isNullOrBlank()) {
                                        Surface(
                                            color = ForestGreenContainer,
                                            shape = RoundedCornerShape(6.dp),
                                        ) {
                                            Text(
                                                text = "Linked",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = OnForestGreenContainer,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (onLinkAccount != null) {
                                    IconButton(
                                        onClick = { linkingEmployee = emp },
                                        modifier = Modifier.testTag("link_employee_${emp.serialNumber}"),
                                    ) {
                                        Icon(
                                            imageVector = if (emp.linkedUid.isNullOrBlank()) Icons.Default.Link else Icons.Default.LinkOff,
                                            contentDescription = "Link login for ${emp.name}",
                                            tint = if (emp.linkedUid.isNullOrBlank()) NavyPrimary else OnForestGreenContainer,
                                        )
                                    }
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
                                IconButton(
                                    onClick = { deletingEmployee = emp },
                                    modifier = Modifier.testTag("delete_employee_${emp.serialNumber}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Delete ${emp.name}",
                                        tint = WarningCrimson,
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
                    val serial = serialInt ?: return@Button
                    if (isValid) {
                        onSave(serial, nameText.trim(), designation.trim())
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

@Composable
private fun LinkAccountDialog(
    employee: EmployeeEntity,
    onDismiss: () -> Unit,
    onLink: (String, String) -> Unit,
    onUnlink: () -> Unit,
) {
    var uidText by remember { mutableStateOf(employee.linkedUid.orEmpty()) }
    var emailText by remember { mutableStateOf(employee.linkedEmail.orEmpty()) }
    val cleanUid = uidText.trim()
    val cleanEmail = emailText.trim()
    val isValid = cleanUid.matches(Regex("^[a-zA-Z0-9_-]{1,128}$")) && cleanEmail.contains("@") && cleanEmail.length <= 200

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Link Google Login (${employee.resolvedCode})", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Ask ${employee.name} to sign in once with Google on the app and send you their User ID (UID) and email.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = emailText,
                    onValueChange = { emailText = it },
                    label = { Text("Employee Google Email") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("link_email_input"),
                )
                OutlinedTextField(
                    value = uidText,
                    onValueChange = { uidText = it },
                    label = { Text("Firebase User ID (UID)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("link_uid_input"),
                )
                if (!employee.linkedUid.isNullOrBlank()) {
                    TextButton(
                        onClick = onUnlink,
                        colors = ButtonDefaults.textButtonColors(contentColor = WarningCrimson),
                        modifier = Modifier.testTag("unlink_account_button"),
                    ) {
                        Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Unlink current account")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (isValid) onLink(cleanUid, cleanEmail) },
                enabled = isValid,
                modifier = Modifier.testTag("link_account_save_button"),
            ) {
                Text("Link Account")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

