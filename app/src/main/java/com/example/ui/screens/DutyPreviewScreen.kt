package com.example.ui.screens

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAlarm
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DutyAllocationEntity
import com.example.domain.DutyTimeUtils
import com.example.domain.ShiftType
import com.example.ui.ActiveDutyUiState
import com.example.ui.components.DutyTopBar
import com.example.ui.components.StatusPill
import com.example.ui.components.WarningBanner
import com.example.ui.components.shiftTextColor
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.ForestGreenContainer
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NavyContainer
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.OnForestGreenContainer
import com.example.ui.theme.OnRestSlateContainer
import com.example.ui.theme.OnShiftAmberContainer
import com.example.ui.theme.OnShiftIndigoContainer
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.RestSlate
import com.example.ui.theme.RestSlateContainer
import com.example.ui.theme.ShiftAmber
import com.example.ui.theme.ShiftAmberContainer
import com.example.ui.theme.ShiftIndigo
import com.example.ui.theme.ShiftIndigoContainer
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.WarningCrimson
import com.example.ui.theme.WarningCrimsonContainer
import com.example.ui.theme.WhatsAppGreen

private enum class PreviewOrder(val label: String) {
    BY_SHIFT("By Shift"),
    BY_SERIAL("By Sr. No."),
}

@Composable
fun DutyPreviewScreen(
    state: ActiveDutyUiState,
    isBusy: Boolean,
    onEditRegularDuty: () -> Unit,
    onEditOvertime: () -> Unit,
    onPublishAndShare: (Context) -> Unit,
    onShareWhatsApp: (Context) -> Unit,
    onSharePdfOther: (Context) -> Unit,
    onGenerateAndOpenPdf: (Context) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    var showValidationDialog by remember { mutableStateOf(false) }
    var previewOrder by remember { mutableStateOf(PreviewOrder.BY_SHIFT) }

    val warningMessages = remember(state.summary, state.overlapWarnings) {
        buildList {
            if (state.summary.unassignedCount > 0) {
                add("${state.summary.unassignedCount} employee(s) still need a Shift (1/2/3) or REST status.")
            }
            if (state.summary.missingLocationCount > 0) {
                add("${state.summary.missingLocationCount} working employee(s) are missing a duty location.")
            }
            state.overlapWarnings.forEach { add(it.message) }
        }
    }

    val needsRegularFix = state.summary.unassignedCount > 0 || state.summary.missingLocationCount > 0
    val needsOtFix = state.overlapWarnings.isNotEmpty()

    if (showValidationDialog) {
        AlertDialog(
            onDismissRequest = { showValidationDialog = false },
            title = { Text("Complete Before Publishing", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Every employee must have a shift/REST and location, and OT must not overlap regular duty:")
                    warningMessages.forEach { msg ->
                        Text("• $msg", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showValidationDialog = false
                        if (needsRegularFix) onEditRegularDuty() else onEditOvertime()
                    },
                    modifier = Modifier.testTag("validation_fix_now_button"),
                ) {
                    Text(if (needsRegularFix) "Fix Duty" else "Fix OT")
                }
            },
            dismissButton = {
                if (needsRegularFix && needsOtFix) {
                    TextButton(
                        onClick = {
                            showValidationDialog = false
                            onEditOvertime()
                        },
                    ) {
                        Text("Fix OT")
                    }
                } else {
                    TextButton(onClick = { showValidationDialog = false }) {
                        Text("Close")
                    }
                }
            },
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            DutyTopBar(
                title = "Duty Sheet Preview",
                subtitle = DutyTimeUtils.formatDisplayDate(state.dateIso),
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
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (!state.isPublished) {
                        Button(
                            onClick = {
                                if (warningMessages.isNotEmpty()) {
                                    showValidationDialog = true
                                } else {
                                    onPublishAndShare(context)
                                }
                            },
                            enabled = !isBusy && state.allocations.isNotEmpty(),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = WhatsAppGreen,
                                contentColor = Color.White,
                            ),
                            contentPadding = PaddingValues(vertical = 15.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("publish_and_share_button"),
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(22.dp),
                                )
                            } else {
                                Icon(Icons.Default.Publish, contentDescription = null, modifier = Modifier.size(22.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = stringResource(R.string.action_publish_share),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    } else {
                        Button(
                            onClick = { onShareWhatsApp(context) },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = WhatsAppGreen,
                                contentColor = Color.White,
                            ),
                            contentPadding = PaddingValues(vertical = 15.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("share_whatsapp_button"),
                        ) {
                            if (isBusy) {
                                CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(22.dp),
                                )
                            } else {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(22.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = stringResource(R.string.action_share_whatsapp),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onGenerateAndOpenPdf(context) },
                            enabled = !isBusy && state.allocations.isNotEmpty(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1.1f)
                                .height(48.dp)
                                .testTag("open_pdf_button"),
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = stringResource(R.string.cd_open_pdf), modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Generate PDF", fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onSharePdfOther(context) },
                            enabled = !isBusy && state.allocations.isNotEmpty(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(0.9f)
                                .height(48.dp)
                                .testTag("share_pdf_other_button"),
                        ) {
                            Icon(Icons.Default.Share, contentDescription = stringResource(R.string.cd_share_pdf), modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share", fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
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
                    .widthIn(max = 660.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (warningMessages.isNotEmpty()) {
                    WarningBanner(
                        title = "Required before publishing",
                        messages = warningMessages,
                        isCritical = needsRegularFix,
                    )
                }

                // Quick Edit Action Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = onEditRegularDuty,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("preview_edit_regular_button"),
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Edit Duty", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onEditOvertime,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("preview_edit_ot_button"),
                    ) {
                        Icon(Icons.Default.AddAlarm, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Edit OT (${state.summary.otCount})", fontWeight = FontWeight.Bold)
                    }
                }

                // Grouping toggle: By Shift vs By Sr. No.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "View:",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    PreviewOrder.entries.forEach { order ->
                        FilterChip(
                            selected = previewOrder == order,
                            onClick = { previewOrder = order },
                            label = { Text(order.label, fontWeight = FontWeight.SemiBold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NavyPrimary,
                                selectedLabelColor = Color.White,
                            ),
                            modifier = Modifier.testTag("preview_order_${order.name.lowercase()}"),
                        )
                    }
                }

                // Printed Register Sheet Preview Card
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = SurfaceWhite,
                    border = BorderStroke(1.2.dp, NavyPrimary.copy(alpha = 0.25f)),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column {
                        // Register Sheet Header
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(NavyPrimary)
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        text = "DAILY DUTY REGISTER",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = DutyTimeUtils.formatLongDisplayDate(state.dateIso),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.88f),
                                    )
                                }
                                StatusPill(status = state.status)
                            }
                        }

                        // Summary Strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(NavyContainer)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                        ) {
                            MiniCount("Total", state.summary.totalEmployees, NavyPrimary)
                            MiniCount("S1", state.summary.shift1Count, OnForestGreenContainer)
                            MiniCount("S2", state.summary.shift2Count, OnShiftAmberContainer)
                            MiniCount("S3", state.summary.shift3Count, OnShiftIndigoContainer)
                            MiniCount("REST", state.summary.restCount, OnRestSlateContainer)
                            MiniCount("OT", state.summary.otCount, ShiftAmber)
                        }

                        if (previewOrder == PreviewOrder.BY_SHIFT) {
                            val groupedOrder = listOf(
                                ShiftType.SHIFT_1,
                                ShiftType.SHIFT_2,
                                ShiftType.SHIFT_3,
                                ShiftType.REST,
                                ShiftType.UNASSIGNED,
                            )
                            groupedOrder.forEach { shiftGroup ->
                                val members = state.allocations.filter {
                                    ShiftType.fromCode(it.shiftCode) == shiftGroup
                                }
                                if (members.isNotEmpty()) {
                                    val bandBg = when (shiftGroup) {
                                        ShiftType.SHIFT_1 -> ForestGreen
                                        ShiftType.SHIFT_2 -> ShiftAmber
                                        ShiftType.SHIFT_3 -> ShiftIndigo
                                        ShiftType.REST -> RestSlate
                                        ShiftType.UNASSIGNED -> WarningCrimson
                                    }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(bandBg)
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${shiftGroup.label.uppercase()} (${members.size})",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = if (shiftGroup.isWorkingShift) shiftGroup.timingRangeText else "",
                                            fontFamily = JetBrainsMono,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.92f),
                                        )
                                    }
                                    members.forEachIndexed { idx, alloc ->
                                        PreviewAllocationRow(index = idx, alloc = alloc)
                                    }
                                }
                            }
                        } else {
                            // Regular Duty Table Header
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Sr", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.width(26.dp), textAlign = TextAlign.Center)
                                Text("Employee", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.35f))
                                Text("Time", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.05f))
                                Text("Location", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, modifier = Modifier.weight(0.95f), textAlign = TextAlign.End)
                            }
                            HorizontalDivider(color = OutlineSubtle)
                            state.allocations.forEachIndexed { index, alloc ->
                                PreviewAllocationRow(index = index, alloc = alloc)
                            }
                        }

                        // Separate OT Section
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ShiftAmber)
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                        ) {
                            Text(
                                text = "OVERTIME (OT) DUTY (${state.overtimeEntries.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                        }

                        if (state.overtimeEntries.isEmpty()) {
                            Text(
                                text = "No overtime duty assigned for this date.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                            )
                        } else {
                            state.overtimeEntries.forEachIndexed { idx, ot ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (idx % 2 == 0) ShiftAmberContainer.copy(alpha = 0.45f) else SurfaceWhite)
                                        .padding(horizontal = 10.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = String.format("%02d", idx + 1),
                                        fontFamily = JetBrainsMono,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = OnShiftAmberContainer,
                                        modifier = Modifier.width(26.dp),
                                        textAlign = TextAlign.Center,
                                    )
                                    Column(modifier = Modifier.weight(1.3f).padding(end = 4.dp)) {
                                        Text(
                                            text = ot.employeeName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = ot.designation,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = "${DutyTimeUtils.formatMinutes12Hour(ot.startMinutes)} –\n${DutyTimeUtils.formatMinutes12Hour(ot.endMinutes)}${if (ot.extendsNextDay) " (+1)" else ""}",
                                        fontFamily = JetBrainsMono,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = OnShiftAmberContainer,
                                        modifier = Modifier.weight(1.1f),
                                    )
                                    Text(
                                        text = ot.location,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = NavyPrimary,
                                        textAlign = TextAlign.End,
                                        modifier = Modifier.weight(0.95f),
                                    )
                                }
                                HorizontalDivider(color = OutlineSubtle.copy(alpha = 0.6f))
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun PreviewAllocationRow(
    index: Int,
    alloc: DutyAllocationEntity,
) {
    val shift = ShiftType.fromCode(alloc.shiftCode)
    val rowBg = when {
        shift == ShiftType.REST -> RestSlateContainer.copy(alpha = 0.45f)
        shift == ShiftType.UNASSIGNED -> WarningCrimsonContainer.copy(alpha = 0.45f)
        index % 2 == 1 -> MaterialTheme.colorScheme.background
        else -> SurfaceWhite
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = String.format("%02d", alloc.serialNumber),
            fontFamily = JetBrainsMono,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(26.dp),
            textAlign = TextAlign.Center,
        )
        Column(modifier = Modifier.weight(1.35f).padding(end = 4.dp)) {
            Text(
                text = alloc.employeeName,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = alloc.designation,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Column(modifier = Modifier.weight(1.05f).padding(end = 4.dp)) {
            when (shift) {
                ShiftType.REST -> Text(
                    text = "REST",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = OnRestSlateContainer,
                )
                ShiftType.UNASSIGNED -> Text(
                    text = "Not set",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = WarningCrimson,
                )
                else -> {
                    Text(
                        text = "${shift.startDisplay} –",
                        fontFamily = JetBrainsMono,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                    )
                    Text(
                        text = shift.endDisplay + if (shift.extendsNextDay) " (+1)" else "",
                        fontFamily = JetBrainsMono,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = shiftTextColor(shift),
                    )
                }
            }
        }
        Box(
            modifier = Modifier.weight(0.95f),
            contentAlignment = Alignment.CenterEnd,
        ) {
            val locText = when (shift) {
                ShiftType.REST -> "REST"
                ShiftType.UNASSIGNED -> "—"
                else -> alloc.location.ifBlank { "Missing" }
            }
            val locBg = when (shift) {
                ShiftType.REST -> RestSlateContainer
                ShiftType.SHIFT_1 -> ForestGreenContainer
                ShiftType.SHIFT_2 -> ShiftAmberContainer
                ShiftType.SHIFT_3 -> ShiftIndigoContainer
                ShiftType.UNASSIGNED -> WarningCrimsonContainer
            }
            val locFg = if (shift.isWorkingShift && alloc.location.isBlank()) {
                WarningCrimson
            } else {
                shiftTextColor(shift)
            }
            Surface(color = locBg, shape = RoundedCornerShape(6.dp)) {
                Text(
                    text = locText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = locFg,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                )
            }
        }
    }
    HorizontalDivider(color = OutlineSubtle.copy(alpha = 0.6f))
}

@Composable
private fun MiniCount(label: String, count: Int, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = count.toString(),
            fontFamily = JetBrainsMono,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = color,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
