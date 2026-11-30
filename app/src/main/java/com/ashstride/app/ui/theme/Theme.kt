package com.ashstride.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val AshColors = darkColorScheme(
    primary = Ui.Ember,
    onPrimary = Color(0xFF1A0E04),
    primaryContainer = Color(0xFF3A2312),
    onPrimaryContainer = Ui.EmberHot,
    secondary = Ui.Gold,
    onSecondary = Color(0xFF1A1405),
    tertiary = Ui.Star,
    onTertiary = Color(0xFF0A1030),
    background = Ui.BgMid,
    onBackground = Ui.Text,
    surface = Ui.Card,
    onSurface = Ui.Text,
    surfaceVariant = Ui.CardHi,
    onSurfaceVariant = Ui.Text2,
    outline = Color(0xFF3A4060),
    outlineVariant = Color(0xFF262B45),
    error = Ui.Bad,
    surfaceContainerLowest = Ui.BgBottom,
    surfaceContainerLow = Ui.CardLo,
    surfaceContainer = Ui.Card,
    surfaceContainerHigh = Color(0xFF161A30),
    surfaceContainerHighest = Ui.CardHi,
)

private val AshShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun AshstrideTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = AshColors, typography = AshTypography, shapes = AshShapes, content = content)
}
