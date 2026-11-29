package com.ashstride.app.ui.theme

import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val AshColors = darkColorScheme(
    primary = Gold,
    onPrimary = Ash,
    secondary = Gold,
    tertiary = Sky.Fire,
    onSecondary = AshDeep,
    background = Ash,
    onBackground = Parchment,
    surface = AshRaised,
    onSurface = Parchment,
    surfaceVariant = AshHigh,
    onSurfaceVariant = Smoke,
    outline = Cinder,
    outlineVariant = Cinder,
    // Dialogs and menus use the surfaceContainer roles; without these they fall back to a purple-grey default.
    surfaceContainerLowest = AshDeep,
    surfaceContainerLow = Ash,
    surfaceContainer = AshRaised,
    surfaceContainerHigh = AshHigh,
    surfaceContainerHighest = Color(0xFF262D52),
)

/**
 * Dialogs take the extraLarge shape, so they get the same cut corners as the panels. Material's Shapes only accepts
 * corner-based shapes, hence CutCornerShape here instead of [ChamferShape]. Buttons keep Material's pill shape.
 */
private val AshShapes = Shapes(extraLarge = CutCornerShape(18.dp))

@Composable
fun AshstrideTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AshColors, typography = AshTypography, shapes = AshShapes, content = content)
}
