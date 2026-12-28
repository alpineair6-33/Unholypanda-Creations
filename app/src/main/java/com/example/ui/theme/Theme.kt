package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val ColorContainerGold = androidx.compose.ui.graphics.Color(0xFF331F00)
private val ColorContainerLavender = androidx.compose.ui.graphics.Color(0xFF2D1F30)

private val LcarsColorScheme = darkColorScheme(
    primary = LcarsGold,
    onPrimary = LcarsInkDark,
    primaryContainer = ColorContainerGold,
    onPrimaryContainer = LcarsPeach,
    secondary = LcarsBlue,
    onSecondary = LcarsInkDark,
    secondaryContainer = CyanLaserContainer,
    onSecondaryContainer = LcarsSky,
    tertiary = LcarsLavender,
    onTertiary = LcarsInkDark,
    tertiaryContainer = ColorContainerLavender,
    onTertiaryContainer = LcarsLavender,
    background = LcarsVoid,
    onBackground = LcarsTextPrimary,
    surface = LcarsPanel,
    onSurface = LcarsTextPrimary,
    surfaceVariant = LcarsPanelElevated,
    onSurfaceVariant = LcarsTextSecondary,
    surfaceContainerLowest = LcarsVoid,
    surfaceContainerLow = LcarsPanel,
    surfaceContainer = LcarsPanelElevated,
    surfaceContainerHigh = LcarsPanelHighest,
    surfaceContainerHighest = LcarsPanelHighest,
    outline = BlueprintOutline,
    outlineVariant = BlueprintOutlineSubtle,
    error = LcarsCoral,
    onError = LcarsInkDark,
    errorContainer = CoralContainer,
    onErrorContainer = LcarsCoral,
)

val SpaceMeasureShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun SpaceMeasureTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = false
                controller.isAppearanceLightNavigationBars = false
            }
        }
    }

    MaterialTheme(
        colorScheme = LcarsColorScheme,
        typography = SpaceMeasureTypography,
        shapes = SpaceMeasureShapes,
        content = content,
    )
}
