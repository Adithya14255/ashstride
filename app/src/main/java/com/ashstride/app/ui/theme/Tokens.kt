package com.ashstride.app.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Ember Night: the single source of truth for the app's look. A deep indigo night, glassy cards with a hairline edge,
 * warm ember for progress and primary actions, starlight blue as the cool counterpoint and gold only for honours.
 */
object Ui {
    // Every colour below follows the star being shown (see [Accent]): the night, the cards, the hairlines and all text.
    val BgTop: Color get() = Accent.tint(Color(0xFF0C1022), 0.30f)
    val BgMid: Color get() = Accent.tint(Color(0xFF080A16), 0.26f)
    val BgBottom: Color get() = Accent.tint(Color(0xFF05060C), 0.22f)

    val Card: Color get() = Accent.tint(Color(0xFF12162A), 0.26f)
    val CardHi: Color get() = Accent.tint(Color(0xFF191E36), 0.28f)
    val CardLo: Color get() = Accent.tint(Color(0xFF0D1020), 0.24f)
    val Stroke: Color get() = Accent.ink(Color.White, 0.75f).copy(alpha = 0.10f)
    val StrokeHi: Color get() = Accent.ink(Color.White, 0.75f).copy(alpha = 0.18f)
    val Track: Color get() = Accent.ink(Color.White, 0.75f).copy(alpha = 0.12f)

    val Text: Color get() = Accent.ink(Color(0xFFF5F2EC), 0.38f)
    val Text2: Color get() = Accent.wash(Color(0xFFB4BAD0), 0.55f)
    val Text3: Color get() = Accent.wash(Color(0xFF7D849E), 0.55f)

    // Follow the star being shown (see [Accent]); amber when none is chosen yet.
    val Ember: Color get() = Accent.mid
    val EmberHot: Color get() = Accent.hot
    val EmberDeep: Color get() = Accent.deep
    val Star: Color get() = Accent.ink(Color(0xFF9DB6FF), 0.6f)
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
