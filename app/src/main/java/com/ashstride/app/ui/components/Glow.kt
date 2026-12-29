package com.ashstride.app.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

/**
 * Light that spreads from a point. Android closes the app when such a light has no size, which is how every light that grows out of
 * nothing begins, so each one is made here, where the smallest is a hundredth of a pixel. Nothing else may ask for a radial gradient.
 */
object Glow {
    private fun safe(radius: Float) = if (radius > 0.01f) radius else 0.01f

    fun radial(colors: List<Color>, center: Offset = Offset.Unspecified, radius: Float = Float.POSITIVE_INFINITY): Brush =
        Brush.radialGradient(colors, center, safe(radius))

    fun radial(vararg stops: Pair<Float, Color>, center: Offset = Offset.Unspecified, radius: Float = Float.POSITIVE_INFINITY): Brush =
        Brush.radialGradient(*stops, center = center, radius = safe(radius))
}
