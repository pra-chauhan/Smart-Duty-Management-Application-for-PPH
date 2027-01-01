package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.RegisterStatus
import com.example.domain.ShiftType
import com.example.ui.theme.ForestGreen
import com.example.ui.theme.ForestGreenContainer
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.NavyContainer
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.OnForestGreenContainer
import com.example.ui.theme.OnRestSlateContainer
import com.example.ui.theme.OnShiftAmberContainer
import com.example.ui.theme.OnShiftIndigoContainer
import com.example.ui.theme.OnWarningCrimsonContainer
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.RestSlate
import com.example.ui.theme.RestSlateContainer
import com.example.ui.theme.ShiftAmber
import com.example.ui.theme.ShiftAmberContainer
import com.example.ui.theme.ShiftIndigo
import com.example.ui.theme.ShiftIndigoContainer
import com.example.ui.theme.WarningCrimson
import com.example.ui.theme.WarningCrimsonContainer

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DutyTopBar(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    actions: @Composable () -> Unit = {},
) {
    TopAppBar(
        title = {
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        },
        navigationIcon = {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("top_bar_back_button"),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                )
            }
        },
        actions = { actions() },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
        ),
    )
}

@Composable
fun StatusPill(
    status: RegisterStatus,
    modifier: Modifier = Modifier,
) {
    val (bg, fg) = when (status) {
        RegisterStatus.PUBLISHED -> ForestGreenContainer to OnForestGreenContainer
        RegisterStatus.DRAFT -> ShiftAmberContainer to OnShiftAmberContainer
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(50),
        modifier = modifier,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (status == RegisterStatus.PUBLISHED) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = status.label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

fun shiftColors(shift: ShiftType): Pair<Color, Color> = when (shift) {
    ShiftType.SHIFT_1 -> ForestGreenContainer to ForestGreen
    ShiftType.SHIFT_2 -> ShiftAmberContainer to ShiftAmber
    ShiftType.SHIFT_3 -> ShiftIndigoContainer to ShiftIndigo
    ShiftType.REST -> RestSlateContainer to RestSlate
    ShiftType.UNASSIGNED -> WarningCrimsonContainer to WarningCrimson
}

fun shiftTextColor(shift: ShiftType): Color = when (shift) {
    ShiftType.SHIFT_1 -> OnForestGreenContainer
    ShiftType.SHIFT_2 -> OnShiftAmberContainer
    ShiftType.SHIFT_3 -> OnShiftIndigoContainer
    ShiftType.REST -> OnRestSlateContainer
    ShiftType.UNASSIGNED -> OnWarningCrimsonContainer
}

@Composable
fun SerialBadge(
    serialNumber: Int,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .size(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(NavyContainer),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = String.format("%02d", serialNumber),
            fontFamily = JetBrainsMono,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = NavyPrimary,
        )
    }
}

@Composable
fun LocationDropdownField(
    selectedLocation: String,
    locations: List<String>,
    onLocationSelected: (String) -> Unit,
    label: String = "Duty Location",
    isError: Boolean = false,
    testTag: String = "location_dropdown",
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = modifier) {
        Surface(
            onClick = { expanded = true },
            shape = RoundedCornerShape(12.dp),
            color = if (isError) WarningCrimsonContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(
                width = if (isError) 1.5.dp else 1.dp,
                color = if (isError) WarningCrimson else OutlineSubtle,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag(testTag),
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
                    Icon(
                        imageVector = Icons.Default.LocationOn,
                        contentDescription = null,
                        tint = if (isError) WarningCrimson else NavyPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = selectedLocation.ifBlank { "Select $label" },
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (selectedLocation.isBlank()) FontWeight.Normal else FontWeight.SemiBold,
                        color = if (selectedLocation.isBlank()) {
                            if (isError) WarningCrimson else MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = Icons.Default.ArrowDropDown,
                    contentDescription = "Choose location",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.fillMaxWidth(0.75f),
        ) {
            locations.forEach { location ->
                val isSelected = location == selectedLocation
                DropdownMenuItem(
                    text = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = if (isSelected) NavyPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = location,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (isSelected) NavyPrimary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        onLocationSelected(location)
                    },
                )
            }
        }
    }
}

@Composable
fun WarningBanner(
    title: String,
    messages: List<String>,
    isCritical: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val bg = if (isCritical) WarningCrimsonContainer else ShiftAmberContainer
    val fg = if (isCritical) OnWarningCrimsonContainer else OnShiftAmberContainer
    val iconColor = if (isCritical) WarningCrimson else ShiftAmber

    Surface(
        color = bg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, iconColor.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = stringResource(R.string.cd_warning),
                tint = iconColor,
                modifier = Modifier
                    .size(24.dp)
                    .padding(top = 2.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = fg,
                    fontWeight = FontWeight.Bold,
                )
                messages.forEach { msg ->
                    Text(
                        text = "• $msg",
                        style = MaterialTheme.typography.bodyMedium,
                        color = fg,
                    )
                }
            }
        }
    }
}

@Composable
fun SummaryStatChip(
    label: String,
    value: String,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                fontFamily = JetBrainsMono,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = contentColor,
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.85f),
                maxLines = 1,
            )
        }
    }
}

@Composable
fun DesignationChip(
    designation: String,
    modifier: Modifier = Modifier,
) {
    val isGunman = designation.equals("Gunman", ignoreCase = true)
    Surface(
        color = if (isGunman) NavyContainer else RestSlateContainer,
        shape = RoundedCornerShape(6.dp),
        modifier = modifier,
    ) {
        Text(
            text = designation,
            style = MaterialTheme.typography.labelSmall,
            color = if (isGunman) NavyPrimary else OnRestSlateContainer,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun ShiftLegendRow(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ShiftLegendPill("Shift 1", "07 AM – 02 PM", ForestGreenContainer, OnForestGreenContainer, Modifier.weight(1f))
        ShiftLegendPill("Shift 2", "02 PM – 10 PM", ShiftAmberContainer, OnShiftAmberContainer, Modifier.weight(1f))
        ShiftLegendPill("Shift 3", "10 PM – 07 AM*", ShiftIndigoContainer, OnShiftIndigoContainer, Modifier.weight(1f))
    }
}

@Composable
private fun ShiftLegendPill(
    title: String,
    time: String,
    bg: Color,
    fg: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = bg,
        shape = RoundedCornerShape(10.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = fg,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = time,
                fontFamily = JetBrainsMono,
                style = MaterialTheme.typography.labelSmall,
                color = fg.copy(alpha = 0.9f),
                maxLines = 1,
            )
        }
    }
}
