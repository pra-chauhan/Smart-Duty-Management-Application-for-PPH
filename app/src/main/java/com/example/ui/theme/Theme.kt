package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val DutyLightColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = SurfaceWhite,
    primaryContainer = NavyContainer,
    onPrimaryContainer = OnNavyContainer,
    secondary = ForestGreen,
    onSecondary = SurfaceWhite,
    secondaryContainer = ForestGreenContainer,
    onSecondaryContainer = OnForestGreenContainer,
    tertiary = ShiftAmber,
    onTertiary = SurfaceWhite,
    tertiaryContainer = ShiftAmberContainer,
    onTertiaryContainer = OnShiftAmberContainer,
    error = WarningCrimson,
    onError = SurfaceWhite,
    errorContainer = WarningCrimsonContainer,
    onErrorContainer = OnWarningCrimsonContainer,
    background = PaperBackground,
    onBackground = TextPrimary,
    surface = SurfaceWhite,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceVariantTint,
    onSurfaceVariant = TextSecondary,
    outline = OutlineSubtle,
)

private val DutyShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun DutyRegisterTheme(
    content: @Composable () -> Unit,
) {
    // Deliberately light-first paper register aesthetic for maximum daylight readability at gates
    MaterialTheme(
        colorScheme = DutyLightColorScheme,
        typography = AppTypography,
        shapes = DutyShapes,
        content = content,
    )
}
