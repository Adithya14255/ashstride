package com.ashstride.app.ui.theme

import androidx.compose.ui.graphics.Color

// Legacy names kept so older call sites compile; they all point at the Ember Night palette in [Ui].
// Every text colour below is at least 4.5:1 on every surface.
val Ash = Color(0xFF080A14)          // page background
val AshHigh = Color(0xFF1B2038)      // chips, tracks, selected rows
val Cinder = Color(0xFF2E3350)       // lines and strokes only, never text
val Smoke = Color(0xFFB4BAD0)        // secondary text
val Parchment = Color(0xFFF5F2EC)    // primary text
val Ember: Color get() = Accent.mid                  // fills: ring, star accents (follows the shown star)
val Gold = Color(0xFFE9C46A)

val Bronze = Color(0xFFD08A4C)
val Silver = Color(0xFFD7DCE2)
