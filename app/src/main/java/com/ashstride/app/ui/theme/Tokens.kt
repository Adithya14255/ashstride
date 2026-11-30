package com.ashstride.app.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Ember Night: the single source of truth for the app's look. A deep indigo night, glassy cards with a hairline edge,
 * warm ember for progress and primary actions, starlight blue as the cool counterpoint and gold only for honours.
 */
object Ui {
    val BgTop = Color(0xFF0C1022)
    val BgMid = Color(0xFF080A16)
    val BgBottom = Color(0xFF05060C)

    val Card = Color(0xFF12162A)
    val CardHi = Color(0xFF191E36)
    val CardLo = Color(0xFF0D1020)
    val Stroke = Color(0x17FFFFFF)
    val StrokeHi = Color(0x29FFFFFF)
    val Track = Color(0x1AFFFFFF)

    val Text = Color(0xFFF5F2EC)
    val Text2 = Color(0xFFB4BAD0)
    val Text3 = Color(0xFF7D849E)

    val Ember = Color(0xFFFF9A3D)
    val EmberHot = Color(0xFFFFD27A)
    val EmberDeep = Color(0xFFE0612A)
    val Star = Color(0xFF9DB6FF)
    val Gold = Color(0xFFE9C46A)
    val Good = Color(0xFF7FD9A0)
    val Bad = Color(0xFFFF8A80)

    val Radius = 22.dp
    val RadiusSmall = 14.dp
    val ScreenPad = 20.dp
    val CardPad = 18.dp
    val Gap = 14.dp
    val SectionGap = 26.dp

    val emberBrush: Brush get() = Brush.horizontalGradient(listOf(EmberDeep, Ember, EmberHot))
    val cardBrush: Brush get() = Brush.verticalGradient(listOf(CardHi.copy(alpha = 0.92f), Card.copy(alpha = 0.88f)))
}
