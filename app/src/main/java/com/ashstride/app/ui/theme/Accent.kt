package com.ashstride.app.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * The colour of the star the player is showing, used wherever the app used to be a fixed amber: progress, rings, the
 * active tab, links and the page tint. It is state, so everything that reads it redraws when the star changes. Gold
 * is not part of it: gold stays for honours.
 *
 * Stars differ a lot (a brown dwarf is dim, a white dwarf nearly white), so every colour is lifted until it reads well
 * as text on the night background (about 6:1) before it is used.
 */
object Accent {
    /** The colours a star gives to everything around it. */
    class Tones(val mid: Color, val hot: Color, val deep: Color, val tint: Color)

    private val DEFAULT_MID = Color(0xFFFF9A3D)
    private val DEFAULT_HOT = Color(0xFFFFD27A)
    private val DEFAULT_DEEP = Color(0xFFE0612A)
    private val DEFAULT_TINT = Color(0xFF3A2218)

    private var midState by mutableStateOf(DEFAULT_MID)
    private var hotState by mutableStateOf(DEFAULT_HOT)
    private var deepState by mutableStateOf(DEFAULT_DEEP)
    private var tintState by mutableStateOf(DEFAULT_TINT)

    /** Fills, rings and text of the main accent. */
    val mid: Color get() = midState

    /** Brighter partner of [mid]: highlights and selected text. */
    val hot: Color get() = hotState

    /** Darker partner of [mid]: the start of gradients. */
    val deep: Color get() = deepState

    /** Dark colour of the star, mixed faintly into the page behind everything. */
    val tintColor: Color get() = tintState

    /** The colours of the star that is shown now. */
    val now: Tones get() = Tones(mid, hot, deep, tintColor)

    /** Mixes a little of the star's bright colour into a light colour (text, hairlines), keeping it readable. */
    fun ink(light: Color, amount: Float): Color = lerp(light, hotState, amount)

    /** Mixes a little of the star's main colour into a mid-tone (secondary text). */
    fun wash(mid: Color, amount: Float): Color = lerp(mid, midState, amount)

    /** Mixes a little of the star's shadow colour into a night-sky colour. */
    fun tint(night: Color, amount: Float = 0.09f): Color = lerp(night, tintState, amount)

    /**
     * The colours a star with the body colour [base] gives. Only its hue is used: the accent, the bright partner and the night tint
     * are rebuilt from that hue at fixed vivid strengths, so every star gives a clearly different theme and every theme reads well
     * (a pale or near-black palette colour cannot wash it out).
     */
    fun tones(base: Color): Tones {
        val (h, sat) = hueAndSaturation(base)
        val s = sat.coerceIn(0.60f, 0.95f)
        return Tones(hsl(h, s, 0.62f), hsl(h, s * 0.9f, 0.82f), hsl(h, s, 0.42f), hsl(h, (s * 0.9f).coerceAtLeast(0.5f), 0.17f))
    }

    /** Takes the colours from a star whose body has the colour [base]. */
    fun set(base: Color) {
        val t = tones(base)
        midState = t.mid
        hotState = t.hot
        deepState = t.deep
        tintState = t.tint
    }

    fun reset() = set(Color(0xFFFF9A28))

    /** Hue in degrees and HSL saturation of [c]. A near-grey colour (the white dwarf) gets a cool blue hue. */
    private fun hueAndSaturation(c: Color): Pair<Float, Float> {
        val r = c.red
        val g = c.green
        val b = c.blue
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val d = max - min
        val l = (max + min) / 2f
        val sat = if (d <= 0f) 0f else d / (1f - kotlin.math.abs(2f * l - 1f))
        if (sat < 0.2f) return 220f to 0.55f
        val h = when (max) {
            r -> 60f * (((g - b) / d) % 6f)
            g -> 60f * ((b - r) / d + 2f)
            else -> 60f * ((r - g) / d + 4f)
        }
        return (if (h < 0f) h + 360f else h) to sat
    }

    private fun hsl(h: Float, s: Float, l: Float): Color {
        val c = (1f - kotlin.math.abs(2f * l - 1f)) * s
        val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
        val m = l - c / 2f
        val (r, g, b) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        return Color(r + m, g + m, b + m)
    }
}
