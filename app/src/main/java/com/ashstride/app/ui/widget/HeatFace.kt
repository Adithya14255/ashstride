package com.ashstride.app.ui.widget

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.ashstride.app.domain.LedgerDay
import com.ashstride.app.domain.Words
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.components.starPalette
import com.ashstride.app.ui.theme.Accent
import com.ashstride.app.ui.theme.Sky
import java.time.LocalDate

/** The last [span] days as lights, for the widget and for choosing how many it shows. */
class HeatFacts(val days: Map<LocalDate, LedgerDay>, val today: LocalDate, val span: Int, val star: Int) {
    val first: LocalDate = today.minusDays(span - 1L)
    val met: Int = days.values.count { it.counts && it.date >= first && it.date <= today }
    val title: String get() = if (span == 365) "Last year" else "Last $span days"

    companion object {
        val SPANS = listOf(14, 30, 90, 180, 365)
        const val USUAL = 90
    }
}

/**
 * Where the lights of a heat map go: weeks side by side, or one below the other, whichever gives larger lights. Many weeks that would leave
 * a wide strip of small lights are broken into [bands] below each other, like lines of a text.
 */
class HeatPlan(w: Float, h: Float, f: HeatFacts) {
    private val lead = f.first.dayOfWeek.value - 1
    private val weeks = (lead + f.span + 6) / 7
    val across: Boolean
    val bands: Int
    val cell: Float
    private val left: Float
    private val top: Float

    init {
        val best = (1..4).maxBy { side(w, h, it) * (1f - 0.08f * (it - 1)) }
        val down = minOf(w / 7f, h / weeks)
        across = side(w, h, best) >= down
        bands = if (across) best else 1
        cell = if (across) side(w, h, best) else down
        left = (w - cell * (if (across) perBand(best) else 7)) / 2f
        top = (h - cell * (if (across) 7 * best + BREAK * (best - 1) else weeks.toFloat())) / 2f
    }

    private fun perBand(n: Int) = (weeks + n - 1) / n
    private fun side(w: Float, h: Float, n: Int) = minOf(w / perBand(n), h / (7f * n + BREAK * (n - 1)))

    /** The upper left corner of day [i], counted from the first. */
    fun at(i: Int): Offset {
        val n = lead + i
        val week = n / 7
        val day = n % 7
        if (!across) return Offset(left + day * cell, top + week * cell)
        val band = week / perBand(bands)
        return Offset(left + week % perBand(bands) * cell, top + (day + band * (7 + BREAK)) * cell)
    }

    private companion object {
        /** The space between two bands, in lights. */
        const val BREAK = 0.8f
    }
}

fun DrawScope.drawHeatFace(f: HeatFacts, label: Typeface?) {
    val tones = Accent.tones(starPalette(f.star).base)
    val pad = minOf(16.dp.toPx(), size.minDimension * 0.10f)
    val px = (size.height * 0.105f).coerceIn(10.dp.toPx(), 14.dp.toPx())
    val room = size.width - 2 * pad
    val base = pad + px * 0.85f
    text(f.title, pad, base, px, Sky.Bright, label, 500, Paint.Align.LEFT, room * 0.46f)
    text(Words.count(f.met, "goal") + " met", size.width - pad, base, px, Sky.Silver, label, 400, Paint.Align.RIGHT, room * 0.50f)
    val from = base + px * 0.75f
    val plan = HeatPlan(room, size.height - pad - from, f)
    val gap = plan.cell * 0.14f
    val side = plan.cell - gap
    val round = CornerRadius(side * 0.30f, side * 0.30f)
    for (i in 0 until f.span) {
        val date = f.first.plusDays(i.toLong())
        val day = f.days[date]
        val p = plan.at(i) + Offset(pad + gap / 2f, from + gap / 2f)
        drawRoundRect(heat(day, tones), p, Size(side, side), round)
        if (day != null && day.goal > 0 && day.steps >= day.goal * 3 / 2) drawPath(sparklePath(p.x + side / 2f, p.y + side / 2f, side * 0.34f, side * 0.09f), Color.White)
        if (date == f.today) drawRoundRect(Color.White, p, Size(side, side), round, style = Stroke((side * 0.10f).coerceIn(1f, 1.6.dp.toPx())))
    }
}

/** Dark while nothing was walked, a little brighter towards the goal, lit from the goal on and brightest at twice the goal. Mended days are gold. */
private fun heat(d: LedgerDay?, tones: Accent.Tones): Color {
    val share = if (d == null || d.goal <= 0) 0f else d.steps / d.goal.toFloat()
    return when {
        d == null || d.steps <= 0 && !d.counts -> Color.White.copy(alpha = 0.06f)
        d.counts && !d.met -> Sky.Dust.copy(alpha = 0.85f)
        share < 1f -> tones.mid.copy(alpha = 0.08f + 0.20f * share)
        else -> lerp(lerp(Sky.Zenith, tones.mid, 0.66f), lerp(tones.mid, tones.hot, 0.45f), (share - 1f).coerceIn(0f, 1f))
    }
}
