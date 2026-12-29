package com.ashstride.app.ui.widget

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.unit.dp
import com.ashstride.app.ui.components.Glow
import com.ashstride.app.ui.components.RingShaders
import com.ashstride.app.ui.components.ShaderPaint
import com.ashstride.app.ui.components.drawMeteors
import com.ashstride.app.ui.components.drawNight
import com.ashstride.app.ui.components.ringPlane
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.components.starPalette
import com.ashstride.app.ui.theme.Sky
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin

/** A finger on the wallpaper: where, and how many seconds ago. */
class Ripple(val x: Float, val y: Float, val age: Float)

/**
 * How the live wallpaper moves. It never stands still: the star turns, the small stars twinkle and drift, now and then a meteor falls.
 * A touch or the screen coming on hurries everything along for a moment, and swiping between home screens moves the sky.
 */
class WallpaperLife {
    var seconds = 7f
        private set
    var filled = 0f
        private set
    var shift = 0f
        private set
    var ripples: List<Ripple> = emptyList()
        private set
    private var speed = 1f

    /** Something quick is going on, so every frame counts. */
    var busy = false
        private set

    /** The screen came on. After a while in the dark the ring fills from the start again. */
    fun wake(afresh: Boolean) {
        if (afresh) filled = 0f
        // The programs of the stars lose their fineness in very large numbers.
        if (seconds > 3_600f) seconds = 7f
        speed = HURRY
        busy = true
    }

    fun touch(x: Float, y: Float) {
        ripples = (ripples + Ripple(x, y, 0f)).takeLast(3)
        speed = HURRY
        busy = true
    }

    /** Lets [dt] seconds pass. [goal] is how far the ring should be, [aside] where the home screens stand, -1 to 1. */
    fun step(dt: Float, goal: Float, aside: Float = 0f) {
        val t = if (dt.isFinite()) dt.coerceIn(0f, 0.1f) else 0f
        seconds += t * speed
        speed = 1f + (speed - 1f) * exp(-t / 0.9f)
        filled = near(filled, goal, t / 0.45f)
        shift = near(shift, aside.coerceIn(-1f, 1f), t / 0.12f)
        ripples = ripples.map { Ripple(it.x, it.y, it.age + t) }.filter { it.age < RIPPLE_S }
        busy = speed > 1.12f || filled != goal || shift != aside.coerceIn(-1f, 1f) || ripples.isNotEmpty()
    }

    /** Where everything comes to rest, for those who have switched animations off. */
    fun settle(goal: Float) {
        filled = goal; speed = 1f; ripples = emptyList(); busy = false
    }

    private fun near(from: Float, to: Float, x: Float): Float = (from + (to - from) * (1f - exp(-x))).let { if (abs(it - to) < 0.0015f) to else it }

    private companion object { const val HURRY = 3.4f }
}

private const val RIPPLE_S = 1.3f

private fun lot(i: Int, salt: Int): Float { val v = sin(i * 91.7f + salt * 47.3f) * 24634.63f; return v - floor(v) }

/**
 * The star and the ring of today's steps on the whole screen, with the middle at [place], [seconds] into its life. [filled] is how far the
 * ring has come, [shift] where the home screens stand (-1 to 1); in a [shower] the meteors pour.
 */
fun DrawScope.drawWallpaper(
    facts: WidgetFacts, star: ShaderPaint?, ring: RingShaders?, seconds: Float, filled: Float, place: Float,
    shift: Float = 0f, ripples: List<Ripple> = emptyList(), shower: Boolean = false,
) {
    val tones = starPalette(facts.flame.star)
    drawNight((seconds / 9f) % 1f)
    drawDrift(seconds, shift)
    drawMeteors(seconds, if (shower) 14 else 2, 0.9f)

    val w = minOf(size.width, size.height * 0.62f)
    val h = w * 236f / 330f
    // The star floats, and stands nearer than the sky, so it moves less with the home screens.
    val left = (size.width - w) / 2f - shift * 10.dp.toPx()
    val top = size.height * place - h / 2f + sin(seconds * 0.7f) * 5.dp.toPx()
    val middle = Offset(left + w / 2f, top + h / 2f)
    val breath = 0.5f + 0.5f * sin(seconds * 1.1f)
    drawCircle(Glow.radial(listOf(tones.base.copy(alpha = 0.13f + 0.11f * breath), Color.Transparent), middle, w * 0.75f), w * 0.75f, middle)
    drawOrbits(facts.flame.star, seconds, middle, w, front = false)
    inset(left, top, size.width - w - left, size.height - top - h) {
        if (star != null && ring != null) drawWidgetStar(star, ring, facts, seconds, filled) else drawWidgetStarPlain(facts, filled)
    }
    drawOrbits(facts.flame.star, seconds, middle, w, front = true)
    for (r in ripples) {
        val x = (r.age / RIPPLE_S).coerceIn(0f, 1f)
        val fade = (1f - x) * (1f - x)
        val at = Offset(r.x, r.y)
        val far = size.width * 0.55f * (1f - (1f - x) * (1f - x))
        drawCircle(Glow.radial(listOf(tones.light.copy(alpha = 0.30f * fade), Color.Transparent), at, far), far, at)
        drawCircle(tones.light.copy(alpha = 0.70f * fade), far, at, style = Stroke((2.4f * (1f - 0.6f * x)).dp.toPx()))
    }
}

/** Sparks on their way round the star, each on a path of its own: the closer, the faster. The half behind the star is drawn before it. */
private fun DrawScope.drawOrbits(star: Int, seconds: Float, middle: Offset, w: Float, front: Boolean) {
    val (flat, lean) = ringPlane(star)
    val tones = starPalette(star)
    val c = cos(lean)
    val s = sin(lean)
    for (i in 0 until 40) {
        val out = 0.30f + 0.19f * lot(i, 6)
        val pace = 0.75f * (0.30f / out).pow(1.5f) * (0.9f + 0.2f * lot(i, 7))
        val from = 6.2832f * lot(i, 8) + seconds * pace
        if ((sin(from) > 0f) != front) continue
        fun at(a: Float): Offset {
            val x = cos(a) * out * w
            val y = sin(a) * out * w * flat
            return Offset(middle.x + x * c - y * s, middle.y + x * s + y * c)
        }
        // It comes out from behind the star and goes back there without a jump, and those that are nearer to us are brighter.
        val light = (0.45f + 0.45f * lot(i, 9)) * (0.60f + 0.40f * sin(from))
        val color = if (i % 3 == 0) Color.White else tones.light
        val thick = (0.9f + 0.9f * lot(i, 10)).dp.toPx()
        for (k in 0 until TAIL) drawLine(color.copy(alpha = light * 0.55f * (1f - k / TAIL.toFloat())), at(from - k * 0.05f), at(from - (k + 1) * 0.05f), thick * (1f - 0.7f * k / TAIL), StrokeCap.Round)
        drawCircle(color.copy(alpha = light), thick * 0.8f, at(from))
    }
}

private const val TAIL = 5

/** A few brighter stars that twinkle, drift by slowly, and move with the home screens: the nearer, the further. */
private fun DrawScope.drawDrift(seconds: Float, shift: Float) {
    for (i in 0 until 34) {
        val near = 0.35f + 0.65f * lot(i, 1)
        val u = (lot(i, 2) + seconds * 0.0022f * near - shift * 0.055f * near).let { it - floor(it) }
        // Faint at both edges, where one leaves and comes in again on the other side.
        val edge = (minOf(u, 1f - u) / 0.05f).coerceIn(0f, 1f)
        val beat = 0.5f + 0.5f * sin(seconds * (0.8f + 1.5f * lot(i, 3)) + 6.28f * lot(i, 4))
        val light = edge * (0.12f + 0.78f * beat * beat) * near
        val at = Offset(u * size.width, lot(i, 5) * size.height)
        if (i % 4 == 0) {
            val r = (3.2f + 3.6f * near * beat).dp.toPx()
            drawPath(sparklePath(at.x, at.y, r, r * 0.20f), Sky.Bright.copy(alpha = light))
        } else drawCircle(Sky.Bright.copy(alpha = light), (0.7f + 0.9f * near).dp.toPx(), at)
    }
}
