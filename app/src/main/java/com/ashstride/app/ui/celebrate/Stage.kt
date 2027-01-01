package com.ashstride.app.ui.celebrate

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableIntState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ashstride.app.ui.components.Glow
import com.ashstride.app.ui.components.fadeWhereMore
import com.ashstride.app.ui.components.rememberReduceMotion
import com.ashstride.app.ui.components.sparklePath
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** The clock of a celebration, in milliseconds. It runs once from 0 to [end]; a tap can jump it to the end. */
class StageClock(val end: Float) {
    internal val clock = Animatable(0f)
    val now: Float get() = clock.value
    val finished: Boolean get() = clock.value >= end

    /** How far the clock is between two moments, 0 to 1. */
    fun part(from: Float, to: Float): Float = ((now - from) / (to - from)).coerceIn(0f, 1f)

    suspend fun finish() = clock.snapTo(end)
}

/** Starts the clock and gives one tap of the phone's motor at [beat]. With animations switched off it opens at the end. */
@Composable
fun rememberStageClock(key: Any, end: Float, beat: Float): StageClock {
    val stage = remember(key) { StageClock(end) }
    val still = rememberReduceMotion()
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(key) {
        if (still) {
            stage.finish()
        } else {
            var struck = false
            stage.clock.animateTo(end, tween(end.toInt(), easing = LinearEasing)) {
                if (!struck && value >= beat) {
                    struck = true
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            }
        }
    }
    return stage
}

/** How far the button that leaves a full-screen page stands above the navigation bar. */
internal val EXIT_LIFT = 48.dp

/** The room to keep free at the bottom of such a page, so its words never run under that button: bar, lift, button and a gap. */
@Composable
internal fun exitRoom(): Dp = WindowInsets.safeDrawing.asPaddingValues().calculateBottomPadding() + EXIT_LIFT + 50.dp + 16.dp

/**
 * The words under a picture or a prize. They start at [top] and take the height they need, up to [most]; that height goes into
 * [words], so the picture above can make room and nothing has to be scrolled. Only when the words are longer than [most], as with
 * a very large text size, do they scroll, and then they fade out at the edge instead of being cut through.
 */
@Composable
internal fun BoxScope.StageWords(top: Dp, most: Dp, words: MutableIntState, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    Column(
        Modifier
            .align(Alignment.TopCenter)
            .offset(y = top)
            .then(modifier)
            .fillMaxWidth()
            .heightIn(max = most)
            .onSizeChanged { words.intValue = it.height }
            .fadeWhereMore(scroll)
            .verticalScroll(scroll)
            .padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

/** Where a prize stands and how large it is, so that [words] below it all fit above [floor]. */
internal class PrizeRoom(val prize: Dp, val middle: Dp, val top: Dp, val most: Dp)

internal fun prizeRoom(want: Dp, height: Dp, floor: Dp, clock: Dp, gap: Dp, words: Dp): PrizeRoom {
    val smallest = want * 0.55f
    val prize = (floor - clock - gap - words).coerceIn(smallest, want)
    val middle = minOf(height * 0.34f, floor - words - gap - prize / 2).coerceAtLeast(clock + prize / 2)
    return PrizeRoom(prize, middle, middle + prize / 2 + gap, (floor - clock - gap - smallest).coerceAtLeast(80.dp))
}

/** The height of the clock's bar and a little air under it. */
@Composable
internal fun clockRoom(): Dp = WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding() + 12.dp

internal fun easeOut(x: Float): Float { val u = 1f - x; return 1f - u * u * u }
internal fun easeIn(x: Float): Float = x * x * x
internal fun easeInOut(x: Float): Float = x * x * (3f - 2f * x)

/** Overshoots a little before it settles. */
internal fun easeBack(x: Float): Float { val u = x - 1f; return 1f + 2.70f * u * u * u + 1.70f * u * u }

/** A fixed random number from 0 to 1 for spark [i], so every frame draws the same spark in its next position. */
internal fun chance(i: Int, salt: Int): Float { val v = sin(i * 127.1f + salt * 311.7f) * 43758.547f; return v - floor(v) }

private val TURN: Float = (2.0 * PI).toFloat()

/** Wedges of light turning slowly behind the prize. */
internal fun DrawScope.drawRays(at: Offset, reach: Float, color: Color, strength: Float, seconds: Float) {
    if (strength <= 0f) return
    val rays = 14
    for (i in 0 until rays) {
        val a = TURN * i / rays + seconds * 0.09f * (if (i % 2 == 0) 1f else 0.72f)
        val half = 0.045f + 0.07f * chance(i, 3)
        val len = reach * (0.62f + 0.38f * chance(i, 4)) * (0.92f + 0.08f * sin(seconds * 1.3f + i))
        val p = Path()
        p.moveTo(at.x, at.y)
        p.lineTo(at.x + len * cos(a - half), at.y + len * sin(a - half))
        p.lineTo(at.x + len * cos(a + half), at.y + len * sin(a + half))
        p.close()
        drawPath(p, Glow.radial(listOf(color.copy(alpha = 0.34f * strength), color.copy(alpha = 0.10f * strength), Color.Transparent), at, len))
    }
}

/** Light drifting in from the dark and winding down to one point. [x] is 0 at the start and 1 when all of it has arrived. */
internal fun DrawScope.drawGathering(at: Offset, reach: Float, color: Color, x: Float) {
    if (x <= 0f || x >= 1f) return
    for (i in 0 until 54) {
        val late = 0.45f * chance(i, 11)
        val t = ((x - late) / (1f - late)).coerceIn(0f, 1f)
        if (t <= 0f || t >= 1f) continue
        fun spot(u: Float): Offset {
            val e = easeIn(u.coerceIn(0f, 1f))
            val a = TURN * chance(i, 12) + 1.5f * e
            val d = reach * (0.55f + 0.45f * chance(i, 13)) * (1f - e)
            return Offset(at.x + d * cos(a), at.y + d * sin(a))
        }
        val head = spot(t)
        val show = minOf(1f, t * 4f)
        drawLine(Brush.linearGradient(listOf(Color.Transparent, color.copy(alpha = 0.8f * show)), spot(t - 0.10f), head), spot(t - 0.10f), head, (0.8f + 1.4f * chance(i, 14)).dp.toPx(), StrokeCap.Round)
        drawCircle(Color.White.copy(alpha = 0.9f * show), (0.8f + 1.2f * chance(i, 15)).dp.toPx(), head)
    }
}

/** The flash and the rings of light that run out from it. [x] runs 0 to 1. */
internal fun DrawScope.drawShock(at: Offset, reach: Float, color: Color, x: Float) {
    if (x <= 0f || x >= 1f) return
    val flash = (1f - x * 2.6f).coerceAtLeast(0f)
    if (flash > 0f) {
        val r = reach * (0.35f + 0.75f * easeOut(x))
        drawCircle(Glow.radial(listOf(Color.White.copy(alpha = 0.95f * flash), color.copy(alpha = 0.55f * flash), Color.Transparent), at, r), r, at)
    }
    for (k in 0..2) {
        val u = ((x - 0.09f * k) / (1f - 0.09f * k)).coerceIn(0f, 1f)
        if (u <= 0f) continue
        val fade = (1f - u) * (1f - u)
        val r = reach * (1.05f - 0.22f * k) * easeOut(u)
        drawCircle(color.copy(alpha = 0.20f * fade), r, at, style = Stroke(26.dp.toPx() * (1f - 0.5f * u)))
        drawCircle(Color.White.copy(alpha = 0.75f * fade), r, at, style = Stroke((2.6f - 0.7f * k).dp.toPx() * (1f - 0.6f * u)))
    }
}

/** Sparks thrown out by the flash: they slow down in the air, then fall and go out. [ms] counts from the flash. */
internal fun DrawScope.drawSparks(at: Offset, reach: Float, color: Color, ms: Float, count: Int) {
    if (ms <= 0f) return
    for (i in 0 until count) {
        val life = 900f + 1300f * chance(i, 21)
        val t = ms / life
        if (t >= 1f) continue
        val a = TURN * (i + 0.8f * chance(i, 22)) / count
        val v = reach * (0.35f + 0.75f * chance(i, 23))
        fun spot(u: Float): Offset {
            val w = u.coerceAtLeast(0f)
            val d = v * easeOut(w)
            return Offset(at.x + d * cos(a), at.y + d * sin(a) + reach * 0.32f * w * w)
        }
        val p = spot(t)
        val fade = (1f - t) * (1f - t)
        val tint = if (i % 3 == 0) Color.White else color
        if (i % 4 == 0) {
            val r = (5f + 7f * chance(i, 24)).dp.toPx() * (0.5f + 0.5f * sin(ms * 0.018f + i)).coerceAtLeast(0.25f) * (1f - 0.5f * t)
            drawPath(sparklePath(p.x, p.y, r, r * 0.26f), tint.copy(alpha = minOf(1f, fade * 1.5f)))
        } else {
            val back = spot(t - 0.06f)
            drawLine(Brush.linearGradient(listOf(Color.Transparent, tint.copy(alpha = fade)), back, p), back, p, (1f + 1.6f * chance(i, 25)).dp.toPx(), StrokeCap.Round)
        }
    }
}

/** Embers that keep rising for as long as the screen is open. */
internal fun DrawScope.drawEmbers(box: Size, color: Color, strength: Float, seconds: Float) {
    if (strength <= 0f) return
    for (i in 0 until 24) {
        val u = (seconds * (0.035f + 0.05f * chance(i, 31)) + chance(i, 32)) % 1f
        // Up the two sides, so none of them crosses the words.
        val side = 0.24f * chance(i, 33)
        val x = box.width * (if (i % 2 == 0) side else 1f - side) + 10.dp.toPx() * sin(seconds * 0.7f + i)
        val y = box.height * (1.02f - 1.04f * u)
        val glow = sin(u * PI.toFloat()) * (0.55f + 0.45f * sin(seconds * 2.2f + i * 1.7f)) * strength
        val r = (1f + 1.6f * chance(i, 34)).dp.toPx()
        drawCircle(color.copy(alpha = 0.20f * glow), r * 3.2f, Offset(x, y))
        drawCircle(color.copy(alpha = 0.85f * glow), r, Offset(x, y))
    }
}
