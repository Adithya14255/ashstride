package com.ashstride.app.ui.year

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.ashstride.app.domain.Constellations
import com.ashstride.app.domain.YearRecap
import com.ashstride.app.ui.celebrate.drawShock
import com.ashstride.app.ui.components.BeastPlace
import com.ashstride.app.ui.components.Glow
import com.ashstride.app.ui.components.LightRun
import com.ashstride.app.ui.components.LitBeast
import com.ashstride.app.ui.components.drawWaking
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.theme.Accent
import java.time.YearMonth
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * The wheel of the twelve months on the picture of a year. A light goes once round it from January on, like the hand of a clock; every month
 * that is fully lit wakes as it is passed, and a year without a gap closes the ring. Afterwards the light keeps going round, quietly.
 */
object YearWheel {
    val MID = Offset(540f, 760f)
    const val RADIUS = 392f
    val STAR = Rect(210f, 524f, 870f, 996f)

    /** Seconds until the light sets off, once round the wheel, and until everything it woke has settled. */
    private const val SETS_OFF = 0.7f
    private const val ROUND = 4.8f
    private const val CLOSED = SETS_OFF + ROUND
    /** From here on nothing is waking any more: the picture that is saved shows this moment. */
    const val RESTS = CLOSED + 2.6f
    private const val LAP = 9f

    /** Where the middle of a month lies, on a card [YearCard.W] wide. */
    fun at(month: Int): Offset = spot((month - 1) / 12f)

    /** Where its name is written: under it, and beside the ring where that runs downwards through there. */
    fun nameAt(month: Int): Offset = at(month) + Offset(when (month) { 3 -> -14f; 4 -> -50f; 10 -> 50f; 11 -> 14f; else -> 0f }, 82f)

    private fun spot(turn: Float): Offset {
        val a = (-PI / 2 + 2 * PI * turn).toFloat()
        return Offset(MID.x + RADIUS * cos(a), MID.y + RADIUS * sin(a))
    }

    fun runs(r: YearRecap): List<LightRun> = r.months.map { LightRun(Constellations.forMonth(it.month), YearMonth.of(r.year, it.month).lengthOfMonth()) }

    /** Everything on the wheel but the star, [t] seconds after it began. [moving] is false on a picture that is to be saved. */
    fun DrawScope.drawYearWheel(r: YearRecap, beasts: List<LitBeast?>, runs: List<LightRun>, tones: Accent.Tones, t: Float, moving: Boolean = true) {
        val hand = ((t - SETS_OFF) / ROUND).coerceIn(0f, 1f)
        val lap = if (moving && t > RESTS) ((t - RESTS) / LAP) % 1f else -1f
        val year = r.full.size == 12
        drawArcs(r, tones, hand, t)

        // The year closes behind the animals, so that they stay clear.
        if (moving && year) drawShock(MID, 760f, tones.hot, (t - CLOSED) / 1.7f)
        for (m in r.months) {
            val i = m.month - 1
            val beast = beasts.getOrNull(i) ?: continue
            val at = at(m.month)
            val since = t - SETS_OFF - ROUND * i / 12f
            if (m.full) {
                var pulse = 0f
                if (lap >= 0f) { val d = abs(lap - i / 12f).let { minOf(it, 1f - it) }; pulse = exp(-(d / 0.035f) * (d / 0.035f)) }
                // The band of light crosses the animal while the hand passes over it.
                val past = if (lap < 0f) -1f else ((lap - i / 12f + 1f) % 1f) * LAP
                drawWaking(beast, runs[i], at - Offset(0f, 12f), 128f, tones, since, t, ghost = 0.16f, pulse = pulse, sheen = if (past in 0f..1.2f) past * 1.35f - 0.1f else -1f)
            } else {
                val come = (since / 0.9f).coerceIn(0f, 1f)
                val side = BeastPlace(runs[i].beast, at - Offset(0f, 12f), 128f)
                if (m.light > 0f) drawCircle(Glow.radial(listOf(tones.mid.copy(alpha = 0.20f * m.light * come), Color.Transparent), at, 96f), 96f, at)
                drawImage(
                    beast.art, dstOffset = IntOffset((side.middle.x - side.side / 2f).toInt(), (side.middle.y - side.side / 2f).toInt()), dstSize = IntSize(side.side.toInt(), side.side.toInt()),
                    alpha = 0.12f + 0.66f * m.light * come, filterQuality = FilterQuality.High,
                )
            }
        }

        if (!moving) return
        if (hand > 0f && hand < 1f) drawHand(hand, tones, 1f)
        if (lap >= 0f && r.full.isNotEmpty()) drawHand(lap, tones, 0.55f)
    }

    /** The way the light has gone when it stands at [hand]: bright between months that are both lit, a trace elsewhere. */
    fun DrawScope.drawArcs(r: YearRecap, tones: Accent.Tones, hand: Float, t: Float) {
        val box = Size(2 * RADIUS, 2 * RADIUS)
        val corner = Offset(MID.x - RADIUS, MID.y - RADIUS)
        if (r.full.isNotEmpty()) for (i in 0 until 12) {
            val gone = (hand * 12f - i).coerceIn(0f, 1f)
            if (gone <= 0f) break
            val both = r.months[i].full && (r.months[(i + 1) % 12].full && (i < 11 || r.full.size == 12))
            if (!both) continue
            // It fades out before it reaches the animals, so that no line runs through them.
            val from = -90f + 30f * i + 7f
            val far = (30f * gone - 14f).coerceIn(0f, 16f)
            fun along(c: Color) = Brush.linearGradient(0f to Color.Transparent, 0.32f to c, 0.68f to c, 1f to Color.Transparent, start = spot((i + 7f / 30f) / 12f), end = spot((i + 23f / 30f) / 12f))
            drawArc(along(tones.mid.copy(alpha = 0.22f)), from, far, false, corner, box, style = Stroke(16f))
            drawArc(along(tones.hot.copy(alpha = 0.60f)), from, far, false, corner, box, style = Stroke(5f))
            drawArc(along(Color.White), from, far, false, corner, box, style = Stroke(2.2f))
            // A small star half way, where the arc is free.
            val half = spot((i + 0.5f) / 12f)
            val glint = ((hand * 12f - i - 0.5f) * 3f).coerceIn(0f, 1f)
            val beat = 0.72f + 0.28f * sin(t * 1.7f + i * 2.1f)
            if (glint > 0f) {
                drawCircle(Glow.radial(listOf(tones.hot.copy(alpha = 0.5f * glint), Color.Transparent), half, 26f), 26f, half)
                drawPath(sparklePath(half.x, half.y, 19f * glint * beat, 3.4f * glint), Color.White)
            }
        }
    }

    /** The light that goes round, with the tail it draws behind it. */
    private fun DrawScope.drawHand(turn: Float, tones: Accent.Tones, strength: Float) {
        for (k in 0 until 14) {
            val a = turn - 0.0045f * k
            val b = turn - 0.0045f * (k + 1)
            if (b < 0f) break
            drawLine(lerpHot(tones, k / 14f).copy(alpha = (1f - k / 14f) * 0.75f * strength), spot(a), spot(b), 11f * (1f - k / 16f), StrokeCap.Round)
        }
        val o = spot(turn)
        drawCircle(Glow.radial(0f to Color.White.copy(alpha = strength), 0.16f to Color.White.copy(alpha = 0.7f * strength), 0.4f to tones.hot.copy(alpha = 0.30f * strength), 1f to Color.Transparent, center = o, radius = 64f), 64f, o)
        // The star in the middle sends it: a fine beam from there.
        val way = (o - MID) / RADIUS
        drawLine(Brush.linearGradient(listOf(Color.Transparent, tones.hot.copy(alpha = 0.42f * strength)), MID + way * 170f, o), MID + way * 170f, o, 3f, StrokeCap.Round)
    }

    private fun lerpHot(tones: Accent.Tones, x: Float) = lerp(Color.White, tones.hot, x)
}
