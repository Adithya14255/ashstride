package com.ashstride.app.ui.widget

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.ashstride.app.ui.components.Glow
import com.ashstride.app.ui.components.rememberReduceMotion
import com.ashstride.app.ui.components.ringPlane
import com.ashstride.app.ui.components.starPalette
import kotlin.math.cos
import kotlin.math.sin

/** A touch near a star inside the app does what it does on the live wallpaper: light runs out from the finger and the star hurries. */
@Stable
class StarTouch {
    private val life = WallpaperLife()

    /** How many touches there were. */
    var count by mutableIntStateOf(0)
        private set
    var ripples by mutableStateOf(emptyList<Ripple>())
        private set

    /** How brightly the sparks round the star shine, 0 to 1. They are there only for as long as it hurries. */
    var sparks by mutableFloatStateOf(0f)
        private set

    /** Where the sparks are on their way. */
    var seconds by mutableFloatStateOf(life.seconds)
        private set

    /** Seconds since the last touch. */
    var age by mutableFloatStateOf(LONG_AGO)
        private set
    private val gained = mutableFloatStateOf(0f)

    /** How many seconds the star is ahead of the clock because it was hurried. */
    val ahead: State<Float> get() = gained

    fun touch(at: Offset) {
        life.touch(at.x, at.y)
        age = 0f
        count++
    }

    internal val busy: Boolean get() = life.busy || sparks > 0f || age < SURGE_S

    internal fun step(dt: Float) {
        val before = life.seconds
        life.step(dt, 0f)
        gained.floatValue += (life.seconds - before - dt).coerceAtLeast(0f)
        seconds = life.seconds
        ripples = life.ripples
        age += dt
        sparks = (sparks + (life.hurry - sparks) * (dt / 0.14f).coerceAtMost(1f)).let { if (it < 0.01f && life.hurry == 0f) 0f else it }
    }

    internal fun rest() { life.settle(0f); ripples = emptyList(); sparks = 0f; age = LONG_AGO }

    private companion object { const val LONG_AGO = 99f }
}

/** Nothing moves for those who have switched animations off, and nothing is counted while nobody touches it. */
@Composable
fun rememberStarTouch(): StarTouch {
    val still = rememberReduceMotion()
    val touch = remember { StarTouch() }
    LaunchedEffect(touch.count, still) {
        if (touch.count == 0) return@LaunchedEffect
        if (still) { touch.rest(); return@LaunchedEffect }
        var last = -1L
        while (touch.busy) withFrameNanos { now ->
            if (last >= 0L) touch.step(((now - last) / 1e9f).coerceIn(0f, 0.1f))
            last = now
        }
    }
    return touch
}

/** Every finger that comes down here is a touch. It is not used up, so a page can still be scrolled from here. */
fun Modifier.touches(touch: StarTouch): Modifier = pointerInput(touch) { awaitEachGesture { touch.touch(awaitFirstDown(requireUnconsumed = false).position) } }

/** The light that runs out from each finger, up to [far]. */
internal fun DrawScope.drawRipples(ripples: List<Ripple>, star: Int, far: Float) {
    val tones = starPalette(star)
    for (r in ripples) {
        val x = (r.age / RIPPLE_S).coerceIn(0f, 1f)
        val fade = (1f - x) * (1f - x)
        val at = Offset(r.x, r.y)
        val reach = far * (1f - (1f - x) * (1f - x))
        if (reach <= 0f) continue
        drawCircle(Glow.radial(listOf(tones.light.copy(alpha = 0.30f * fade), Color.Transparent), at, reach), reach, at)
        drawCircle(tones.light.copy(alpha = 0.70f * fade), reach, at, style = Stroke((2.4f * (1f - 0.6f * x)).dp.toPx()))
    }
}

private const val SURGE_S = 1.7f

/** The light behind a star at the moment it surges. The star stands before it, so a black hole stays black. */
internal fun DrawScope.drawSurgeLight(star: Int, age: Float, middle: Offset, w: Float) {
    val tones = starPalette(star)
    val glow = (1f - age / 0.9f).coerceIn(0f, 1f).let { it * it } * (age / 0.06f).coerceIn(0f, 1f)
    if (glow > 0f) drawCircle(Glow.radial(listOf(tones.light.copy(alpha = 0.55f * glow), tones.base.copy(alpha = 0.22f * glow), Color.Transparent), middle, w * 0.62f), w * 0.62f, middle)
}

/**
 * The star flings light out: threads of it leave the rim, bend round the star in the plane of its ring and go out. [age] is how many
 * seconds ago it was touched, [w] how wide the star with its ring is.
 */
internal fun DrawScope.drawSurge(star: Int, age: Float, middle: Offset, w: Float) {
    if (age >= SURGE_S) return
    val tones = starPalette(star)
    val (flat, lean) = ringPlane(star)
    val c = cos(lean)
    val s = sin(lean)
    for (i in 0 until 46) {
        val late = 0.22f * lot(i, 21)
        val lasts = 0.85f + 0.55f * lot(i, 22)
        val x = (age - late) / lasts
        if (x <= 0f || x >= 1f) continue
        val from = 6.2832f * lot(i, 23)
        val reach = 0.24f + 0.42f * lot(i, 24)
        // Not all of them stay in the plane, or it would look like a plate.
        val high = flat + (1f - flat) * 0.45f * lot(i, 25)
        fun at(q: Float): Offset {
            val e = 1f - (1f - q) * (1f - q)
            val a = from + 2.1f * e
            val r = (0.15f + reach * e) * w
            val px = cos(a) * r
            val py = sin(a) * r * high
            return Offset(middle.x + px * c - py * s, middle.y + px * s + py * c)
        }
        val light = (1f - x) * (x / 0.10f).coerceAtMost(1f)
        val color = if (i % 3 == 0) Color.White else tones.light
        val thick = (1.1f + 1.4f * lot(i, 26)).dp.toPx() * (1f - 0.5f * x)
        for (k in 0 until 6) {
            val a = x - k * 0.035f
            if (a <= 0f) break
            drawLine(color.copy(alpha = light * 0.75f * (1f - k / 6f)), at(a), at((a - 0.035f).coerceAtLeast(0f)), thick * (1f - 0.12f * k), StrokeCap.Round)
        }
        drawCircle(color.copy(alpha = light), thick * 0.8f, at(x))
    }
}
