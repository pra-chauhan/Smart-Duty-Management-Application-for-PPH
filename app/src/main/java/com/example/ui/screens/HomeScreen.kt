package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.cloud.SyncState
import com.example.data.cloud.SyncStatusUi
import com.example.domain.DutyTimeUtils
import com.example.domain.RegisterStatus
import com.example.ui.ActiveDutyUiState
import com.example.ui.components.ShiftLegendRow
import com.example.ui.components.StatusPill
import com.example.ui.components.SummaryStatChip
import com.example.ui.theme.ForestGreenContainer
import com.example.ui.theme.NavyContainer
import com.example.ui.theme.NavyDark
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
fun HomeScreen(
    todayIso: String,
    todayState: ActiveDutyUiState,
    employeeCount: Int,
    onCreateTodayDuty: () -> Unit,
    onViewTodayDuty: () -> Unit,
    onOpenPreviousRecords: () -> Unit,
    onOpenEmployees: () -> Unit,
    syncStatus: SyncStatusUi? = null,
    onSyncNow: (() -> Unit)? = null,
    onSignOut: (() -> Unit)? = null,
) {
    val hasStartedToday = todayState.register != null && todayState.summary.assignedCount > 0
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_duty_header_1798795606147)
    } else {
        null
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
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
                    .widthIn(max = 600.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Hero Header Banner Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(156.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(NavyPrimary),
                ) {
                    AsyncImage(
                        model = R.drawable.img_duty_header_1798795606147,
                        contentDescription = stringResource(R.string.cd_header_banner),
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    // High-contrast scrim on the left side for crisp text legibility
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0f to NavyDark.copy(alpha = 0.90f),
                                    0.58f to NavyPrimary.copy(alpha = 0.72f),
                                    1f to Color.Transparent,
                                ),
                            ),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                color = Color.White.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Badge,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "Daily Shift Register",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Duty Register",
                                style = MaterialTheme.typography.displaySmall,
                                color = Color.White,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CalendarMonth,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.9f),
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = DutyTimeUtils.formatDisplayDate(todayIso),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White.copy(alpha = 0.95f),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }

                // Compact Admin Cloud Sync & Sign Out Strip (only shown when signed in)
                if (syncStatus != null || onSignOut != null) {
                    val syncBg: Color = when (syncStatus?.state) {
                        SyncState.SYNCING -> NavyContainer
                        SyncState.SYNCED -> ForestGreenContainer
                        SyncState.ERROR -> WarningCrimsonContainer
                        else -> RestSlateContainer
                    }
                    val syncFg: Color = when (syncStatus?.state) {
                        SyncState.SYNCING -> NavyPrimary
                        SyncState.SYNCED -> OnForestGreenContainer
                        SyncState.ERROR -> WarningCrimson
                        else -> OnRestSlateContainer
                    }
                    val syncIcon: ImageVector = when (syncStatus?.state) {
                        SyncState.SYNCING -> Icons.Default.CloudSync
                        SyncState.SYNCED -> Icons.Default.CloudDone
                        SyncState.ERROR -> Icons.Default.CloudOff
                        else -> Icons.Default.CloudSync
                    }
                    val syncLabel: String = when (syncStatus?.state) {
                        SyncState.SYNCING -> syncStatus.message.ifBlank { "Syncing…" }
                        SyncState.SYNCED -> syncStatus.message.ifBlank { "Cloud synced" }
                        SyncState.ERROR -> syncStatus.message.ifBlank { "Sync failed" }
                        else -> syncStatus?.message?.ifBlank { "Ready to sync" } ?: "Admin signed in"
                    }
                    Surface(
                        color = syncBg,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (syncStatus?.state == SyncState.SYNCING) {
                                CircularProgressIndicator(
                                    color = syncFg,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = syncIcon,
                                    contentDescription = null,
                                    tint = syncFg,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Text(
                                text = syncLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = syncFg,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                modifier = Modifier.weight(1f),
                            )
                            if (onSyncNow != null) {
                                TextButton(
                                    onClick = onSyncNow,
                                    enabled = syncStatus?.state != SyncState.SYNCING,
                                    modifier = Modifier.testTag("home_sync_now_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Sync,
                                        contentDescription = "Sync now",
                                        tint = syncFg,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Sync", color = syncFg, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (onSignOut != null) {
                                IconButton(
                                    onClick = onSignOut,
                                    modifier = Modifier.testTag("home_sign_out_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Logout,
                                        contentDescription = "Sign out",
                                        tint = syncFg,
                                    )
                                }
                            }
                        }
                    }
                }

                // Today's Status Card
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceWhite),
                    border = BorderStroke(1.dp, OutlineSubtle),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "Today's Duty Status",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                                Text(
                                    text = when {
                                        todayState.register == null -> "Not created yet • $employeeCount employees ready"
                                        todayState.summary.unassignedCount > 0 -> "${todayState.summary.assignedCount} of ${todayState.summary.totalEmployees} assigned"
                                        else -> "All ${todayState.summary.totalEmployees} employees assigned"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (todayState.register != null) {
                                StatusPill(status = todayState.status)
                            } else {
                                Surface(
                                    color = NavyContainer,
                                    shape = RoundedCornerShape(50),
                                ) {
                                    Text(
                                        text = "PENDING",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NavyPrimary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            SummaryStatChip(
                                label = "Shift 1",
                                value = todayState.summary.shift1Count.toString(),
                                containerColor = ForestGreenContainer,
                                contentColor = OnForestGreenContainer,
                                modifier = Modifier.weight(1f),
                            )
                            SummaryStatChip(
                                label = "Shift 2",
                                value = todayState.summary.shift2Count.toString(),
                                containerColor = ShiftAmberContainer,
                                contentColor = OnShiftAmberContainer,
                                modifier = Modifier.weight(1f),
                            )
                            SummaryStatChip(
                                label = "Shift 3",
                                value = todayState.summary.shift3Count.toString(),
                                containerColor = ShiftIndigoContainer,
                                contentColor = OnShiftIndigoContainer,
                                modifier = Modifier.weight(1f),
                            )
                            SummaryStatChip(
                                label = "REST",
                                value = todayState.summary.restCount.toString(),
                                containerColor = RestSlateContainer,
                                contentColor = OnRestSlateContainer,
                                modifier = Modifier.weight(1f),
                            )
                            SummaryStatChip(
                                label = "OT",
                                value = todayState.summary.otCount.toString(),
                                containerColor = NavyContainer,
                                contentColor = NavyPrimary,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // Primary Action Button: CREATE TODAY'S DUTY
                Button(
                    onClick = onCreateTodayDuty,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NavyPrimary,
                        contentColor = Color.White,
                    ),
                    contentPadding = PaddingValues(vertical = 18.dp, horizontal = 20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_create_today_button"),
                ) {
                    Icon(
                        imageVector = Icons.Default.EditCalendar,
                        contentDescription = null,
                        modifier = Modifier.size(26.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = stringResource(
                            if (hasStartedToday) R.string.home_edit_today else R.string.home_create_today,
                        ),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }

                // Secondary Large Action Cards
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    HomeMenuCard(
                        icon = Icons.Default.Visibility,
                        iconBg = ForestGreenContainer,
                        iconTint = OnForestGreenContainer,
                        title = stringResource(R.string.home_view_today),
                        subtitle = if (todayState.status == RegisterStatus.PUBLISHED) {
                            "Published • Tap to view or share on WhatsApp"
                        } else {
                            "Preview register sheet, publish & share PDF"
                        },
                        onClick = onViewTodayDuty,
                        testTag = "home_view_today_button",
                    )

                    HomeMenuCard(
                        icon = Icons.Default.History,
                        iconBg = ShiftAmberContainer,
                        iconTint = OnShiftAmberContainer,
                        title = stringResource(R.string.home_previous_records),
                        subtitle = "Open past daily duty sheets by date",
                        onClick = onOpenPreviousRecords,
                        testTag = "home_previous_records_button",
                    )

                    HomeMenuCard(
                        icon = Icons.Default.Group,
                        iconBg = NavyContainer,
                        iconTint = NavyPrimary,
                        title = stringResource(R.string.home_manage_employees),
                        subtitle = "$employeeCount permanent employees • Edit names or roles",
                        onClick = onOpenEmployees,
                        testTag = "home_manage_employees_button",
                    )
                }

                // Quick Reference Shift Timings
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Regular Shift Timings",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                    ShiftLegendRow()
                    Text(
                        text = "*Shift 3 extends into the next calendar day (07:00 AM).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun HomeMenuCard(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = SurfaceWhite,
        border = BorderStroke(1.dp, OutlineSubtle),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(26.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}
