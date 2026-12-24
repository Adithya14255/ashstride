package com.ashstride.app.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

private fun ashColors(): ColorScheme = darkColorScheme(
    primary = Ui.Ember,
    onPrimary = Color(0xFF1A0E04),
    primaryContainer = lerp(Ui.Card, Ui.Ember, 0.22f),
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
    outline = Sky.DustLine,
    outlineVariant = Accent.wash(Color(0xFF262B45), 0.2f),
    error = Ui.Bad,
    surfaceContainerLowest = Ui.BgBottom,
    surfaceContainerLow = Ui.CardLo,
    surfaceContainer = Ui.Card,
    surfaceContainerHigh = lerp(Ui.Card, Ui.CardHi, 0.5f),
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
    // Every colour of the scheme is read live from the tokens, so it follows the star being shown.
    val scheme = ashColors()
    MaterialTheme(colorScheme = scheme, typography = AshTypography, shapes = AshShapes) {
        // Dialogs open outside the screen's Scaffold, so the light text colour is set here for them too.
        CompositionLocalProvider(LocalContentColor provides Ui.Text, content = content)
    }
}
