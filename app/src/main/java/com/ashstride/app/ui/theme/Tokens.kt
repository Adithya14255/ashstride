package com.ashstride.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * The colours of the Quiet look: a dark sky, pale lettering, thin lines and no boxes. Everything follows the star being shown
 * (see [Accent]); gold is kept for honours.
 */
object Ui {
    val BgTop: Color get() = Accent.tint(Color(0xFF100C24), 0.55f)
    val BgMid: Color get() = Accent.tint(Color(0xFF0A0816), 0.18f)
    val BgBottom: Color get() = Accent.tint(Color(0xFF06050C), 0.08f)

    /** Dialogs and menus, which float over the page. */
    val Card: Color get() = Accent.tint(Color(0xFF141126), 0.24f)
    val CardHi: Color get() = Accent.tint(Color(0xFF1D1934), 0.26f)
    val CardLo: Color get() = Accent.tint(Color(0xFF0E0C1C), 0.22f)
    val Stroke = Color(0x1FFFFFFF)
    val StrokeHi = Color(0x3DFFFFFF)
    val Track = Color(0x26FFFFFF)

    // Every text colour is at least 4.5:1 on every surface above.
    val Text: Color get() = Accent.ink(Color(0xFFF4F2FA), 0.14f)
    val Text2: Color get() = Accent.wash(Color(0xFFC4BFD4), 0.16f)
    val Text3: Color get() = Accent.wash(Color(0xFF9C96B0), 0.16f)

    val Ember: Color get() = Accent.mid
    val EmberHot: Color get() = Accent.hot
    val EmberDeep: Color get() = Accent.deep
    val Star: Color get() = Accent.ink(Color(0xFF9DB6FF), 0.6f)
    val Gold = Color(0xFFF0CC74)
    val Good = Color(0xFF7FD9A0)
    val Bad = Color(0xFFFF8A80)

    /** What stands on a pale button. */
    val OnPale = Color(0xFF140D26)

    val Radius = 22.dp
    val RadiusSmall = 14.dp
    val ScreenPad = 24.dp
}
