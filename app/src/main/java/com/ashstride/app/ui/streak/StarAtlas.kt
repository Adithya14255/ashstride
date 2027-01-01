package com.ashstride.app.ui.streak

import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.ashstride.app.domain.Constellations
import com.ashstride.app.domain.LedgerDay
import com.ashstride.app.domain.SkyFrame
import com.ashstride.app.domain.SkyPoint
import com.ashstride.app.domain.Star
import com.ashstride.app.domain.StarChart
import com.ashstride.app.domain.StarMagnitude
import com.ashstride.app.domain.StarState
import com.ashstride.app.domain.Words
import com.ashstride.app.ui.components.Glow
import com.ashstride.app.ui.components.LightRun
import com.ashstride.app.ui.components.NewArt
import com.ashstride.app.ui.components.PreloadArt
import com.ashstride.app.ui.components.drawLitBeast
import com.ashstride.app.ui.components.drawWaking
import com.ashstride.app.ui.components.rememberArt
import com.ashstride.app.ui.components.rememberBeastProgram
import com.ashstride.app.ui.components.rememberLitBeast
import com.ashstride.app.ui.components.rememberReduceMotion
import com.ashstride.app.ui.components.rememberShaderTime
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.theme.Accent
import com.ashstride.app.ui.theme.AppFonts
import com.ashstride.app.ui.theme.Sky
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.sin

/** Maps a picture's unit square to the screen so that the animal's own box ([SkyFrame]) fills the chart as much as it can. */
private class Fit(val ox: Float, val oy: Float, val s: Float) {
    fun at(p: SkyPoint) = Offset(ox + p.x * s, oy + p.y * s)
}

private fun fitFrame(f: SkyFrame, left: Float, top: Float, w: Float, h: Float): Fit {
    val s = minOf(w / f.width, h / f.height) * 0.97f
    return Fit(left + (w - f.width * s) / 2f - f.x0 * s, top + (h - f.height * s) / 2f - f.y0 * s, s)
}

/** Wide enough for the chart on any phone. */
private const val BEAST_PX = 1600

/** The animal, drawn in white light. The bright stars are the days you lit. Months not yet reached are fainter. */
private fun DrawScope.drawBeastArt(art: ImageBitmap, left: Float, top: Float, w: Float, h: Float, reached: Boolean) {
    drawImage(
        art,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(art.width, art.height),
        dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
        dstSize = IntSize(w.roundToInt(), h.roundToInt()),
        alpha = if (reached) 0.92f else 0.42f,
        filterQuality = FilterQuality.High,
    )
}

/** Stars a tap can open: days that exist in the ledger (the same rule as the old calendar). */
private fun tappable(s: Star, byDate: Map<LocalDate, LedgerDay>): Boolean =
    s.state != StarState.FUTURE && s.state != StarState.NO_DATA && byDate[s.date] != null

/**
 * One month as a star chart: the month's beast, one star per day. A lit star is a day that met its goal and a line joins
 * it to the day before; a missed day is an outline star; a mended day is a gold star on a gold thread; today pulses.
 * Star size follows steps like real magnitudes ([StarChart.magnitude]). Tapping a star calls [onDay].
 */
@Composable
fun BeastChart(
    month: YearMonth,
    byDate: Map<LocalDate, LedgerDay>,
    today: LocalDate,
    modifier: Modifier = Modifier,
    onDay: (LocalDate) -> Unit,
) {
    val stars = remember(month, byDate, today) { StarChart.stars(month, byDate, today) }
    val links = remember(stars) { StarChart.links(stars) }
    val brightest = remember(stars) { StarChart.brightest(stars) }
    val gaps = remember(stars) { StarChart.nearestGaps(stars) }
    val finished = StarChart.isFinished(month, today)
    val beast = Constellations.forMonth(month.monthValue)
    val art = rememberArt(NewArt.beast(beast.key), BEAST_PX)
    PreloadArt(remember(month) { listOf(-1L, 1L).map { NewArt.beast(Constellations.forMonth(month.plusMonths(it).monthValue).key) } }, BEAST_PX)
    val frame = beast.frame
    val outline = remember(beast, stars.size) { Constellations.outline(beast, stars.size) }
    val sides = remember(beast, stars.size) { Constellations.numberSides(beast, stars.size) }
    val context = LocalContext.current
    val reduce = rememberReduceMotion()
    // A month without a gap is alive: when it is opened, light comes into the animal from its last day.
    val full = stars.all { it.lit }
    val lit = if (full) rememberLitBeast(beast.key, BEAST_PX, rememberBeastProgram()) else null
    val time = if (full) rememberShaderTime(everyFrame = false) else null
    val tones = Accent.tones(Accent.mid)
    val run = remember(beast, stars.size) { LightRun(beast, stars.size) }
    val flood = remember(month, full) { Animatable(if (reduce) 1f else 0f) }
    val ready = lit != null
    LaunchedEffect(flood, ready) { if (ready) flood.animateTo(1f, tween(1500, delayMillis = 150)) }
    val transition = rememberInfiniteTransition(label = "chartPulse")
    val pulseState = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1700, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse",
    )
    val letter = remember(context) {
        android.graphics.Paint().apply {
            isAntiAlias = true
            color = Sky.Dust.toArgb()
            typeface = AppFonts.label(context) ?: Typeface.create(Typeface.SERIF, Typeface.ITALIC)
        }
    }
    val digits = remember(context) {
        android.graphics.Paint().apply {
            isAntiAlias = true
            color = Sky.Muted.toArgb()
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = AppFonts.label(context) ?: Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
    }

    Canvas(
        modifier.pointerInput(stars, byDate, onDay, frame) {
            detectTapGestures { tap ->
                val pad = 24.dp.toPx()
                val fit = fitFrame(frame, pad, pad, size.width - 2 * pad, size.height - 2 * pad)
                var best: Star? = null
                var bestDist = 28.dp.toPx()
                for (s in stars) {
                    if (!tappable(s, byDate)) continue
                    val o = fit.at(s.point)
                    val d = (o - tap).getDistance()
                    if (d < bestDist) {
                        bestDist = d
                        best = s
                    }
                }
                best?.let { onDay(it.date) }
            }
        },
    ) {
        val pad = 24.dp.toPx()
        val w = size.width - 2 * pad
        val h = size.height - 2 * pad
        val fit = fitFrame(frame, pad, pad, w, h)
        val pulse = if (reduce) 0.5f else pulseState.value

        // Real-chart dressing: a celestial grid, a dashed ecliptic and tick marks along the frame.
        val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 7.dp.toPx()))
        for (i in 1..3) {
            val gx = pad + w * i / 4f
            val gy = pad + h * i / 4f
            drawLine(Sky.Muted.copy(alpha = 0.07f), Offset(gx, pad), Offset(gx, pad + h), strokeWidth = 1.dp.toPx(), pathEffect = dash)
            drawLine(Sky.Muted.copy(alpha = 0.07f), Offset(pad, gy), Offset(pad + w, gy), strokeWidth = 1.dp.toPx(), pathEffect = dash)
        }
        val ecliptic = Path().apply {
            moveTo(pad, pad + h * 0.80f)
            cubicTo(pad + w * 0.30f, pad + h * 0.95f, pad + w * 0.65f, pad + h * 0.05f, pad + w, pad + h * 0.22f)
        }
        drawPath(ecliptic, Sky.Dust.copy(alpha = 0.25f), style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))))
        for (i in 0..10) {
            val t = i / 10f
            val len = if (i % 5 == 0) 8.dp.toPx() else 4.dp.toPx()
            drawLine(Sky.Muted.copy(alpha = 0.4f), Offset(pad + w * t, pad - 12.dp.toPx()), Offset(pad + w * t, pad - 12.dp.toPx() + len), strokeWidth = 1.dp.toPx())
            drawLine(Sky.Muted.copy(alpha = 0.4f), Offset(pad - 12.dp.toPx(), pad + h * t), Offset(pad - 12.dp.toPx() + len, pad + h * t), strokeWidth = 1.dp.toPx())
        }

        if (lit != null && time != null) {
            val t = time.value
            drawLitBeast(
                lit, fit.at(SkyPoint(0.5f, 0.5f)), fit.s, tones, t, flood.value, run.stars.last(), ghost = 0.42f,
                strength = 0.86f, sheen = if (reduce) -1f else ((t * 0.20f) % 2.2f) * 1.25f - 0.2f, glow = 0.52f + 0.10f * sin(t * 1.4f),
            )
        } else if (art != null) drawBeastArt(art, fit.ox, fit.oy, fit.s, fit.s, reached = finished || stars.any { it.lit })

        // The outline of the animal lights up from each lit day to the next; a mend makes the thread gold.
        for (l in links) drawThread(outline[l.from].map { fit.at(it) }, l.gold, 1.dp.toPx())

        // The stars themselves.
        for ((idx, s) in stars.withIndex()) {
            val o = fit.at(s.point)
            // Stars shrink where the animal is crowded: no star may reach further than its nearest neighbour allows.
            val k = (gaps[idx] * fit.s / 30.dp.toPx()).coerceIn(0.42f, 1f)
            when (s.state) {
                StarState.MET -> litStar(o, s.magnitude, k)
                StarState.MENDED -> {
                    drawCircle(Sky.Dust.copy(alpha = 0.16f), 9.dp.toPx() * k, o)
                    drawCircle(Sky.Dust, 4.4.dp.toPx() * k.coerceAtLeast(0.6f), o)
                }
                StarState.MISSED -> drawCircle(Sky.Muted.copy(alpha = 0.6f), 3.2.dp.toPx() * k.coerceAtLeast(0.6f), o, style = Stroke(1.dp.toPx()))
                StarState.PENDING -> drawCircle(Sky.Bright.copy(alpha = 0.85f), 3.6.dp.toPx() * k.coerceAtLeast(0.6f), o, style = Stroke(1.2.dp.toPx()))
                StarState.FUTURE -> drawCircle(Sky.Muted.copy(alpha = 0.3f), 1.3.dp.toPx(), o)
                StarState.NO_DATA -> drawCircle(Sky.Muted.copy(alpha = 0.16f), 1.1.dp.toPx(), o)
            }
            if (s.isToday) {
                drawCircle(
                    (if (s.lit) Sky.Fire else Sky.Bright).copy(alpha = 0.85f - 0.5f * pulse),
                    (9f + 5f * pulse).dp.toPx() * k.coerceAtLeast(0.7f),
                    o,
                    style = Stroke(1.3.dp.toPx()),
                )
            }
        }

        // In a full month a light goes round the animal from day to day.
        if (lit != null && time != null && !reduce && flood.value >= 1f) {
            val u = (time.value * 0.13f) % 1.4f
            if (u < 1f) {
                val o = fit.at(run.at(u))
                val r = 17.dp.toPx()
                drawCircle(Glow.radial(0f to Color.White, 0.16f to Color.White.copy(alpha = 0.8f), 0.4f to tones.hot.copy(alpha = 0.35f), 1f to Color.Transparent, center = o, radius = r), r, o)
            }
        }

        // Small day numbers every fifth day, and the Greek letter of the month's brightest star.
        drawIntoCanvas { canvas ->
            digits.textSize = 11.dp.toPx()
            digits.alpha = if (full) 255 else 200
            // On a lit animal the numbers get an edge of night, so that they can be read.
            if (full) digits.setShadowLayer(4.dp.toPx(), 0f, 0f, Sky.Zenith.toArgb()) else digits.clearShadowLayer()
            for (s in stars) {
                if (s.day == 1 || s.day % 5 == 0) {
                    val o = fit.at(s.point)
                    val side = sides[s.day - 1]
                    canvas.nativeCanvas.drawText(s.day.toString(), o.x + side.x * 14.dp.toPx(), o.y + side.y * 13.dp.toPx() + 3.5.dp.toPx(), digits)
                }
            }
            if (brightest != null) {
                val o = fit.at(stars[brightest].point)
                letter.textSize = 17.dp.toPx()
                canvas.nativeCanvas.drawText("\u03B1", o.x + 10.dp.toPx(), o.y - 10.dp.toPx(), letter)
            }
        }
    }
}

/** A piece of the animal's outline, lit: a soft glow with a bright thread in it. [unit] is one dp of the chart. */
private fun DrawScope.drawThread(points: List<Offset>, gold: Boolean, unit: Float) {
    val path = Path()
    points.forEachIndexed { i, p -> if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y) }
    val color = if (gold) Sky.Dust else Sky.Fire
    drawPath(path, color.copy(alpha = 0.10f), style = Stroke(4f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, color.copy(alpha = if (gold) 0.95f else 0.80f), style = Stroke(1.7f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.litStar(o: Offset, magnitude: StarMagnitude, k: Float) {
    when (magnitude) {
        StarMagnitude.SMALL -> {
            drawCircle(Sky.Fire.copy(alpha = 0.12f), 7.dp.toPx() * k, o)
            drawCircle(Sky.Bright, 3.2.dp.toPx() * k.coerceAtLeast(0.6f), o)
        }
        StarMagnitude.LARGE -> {
            val g = 11.dp.toPx() * k
            drawCircle(Glow.radial(listOf(Sky.Fire.copy(alpha = 0.28f), Color.Transparent), center = o, radius = g), g, o)
            drawCircle(Sky.Bright, 5.dp.toPx() * k.coerceAtLeast(0.6f), o)
        }
        StarMagnitude.BRILLIANT -> {
            val g = 14.dp.toPx() * k
            drawCircle(Glow.radial(listOf(Sky.Fire.copy(alpha = 0.34f), Color.Transparent), center = o, radius = g), g, o)
            drawPath(sparklePath(o.x, o.y, 17.dp.toPx() * k, 2.6.dp.toPx() * k), Sky.Bright.copy(alpha = 0.9f))
            drawCircle(Sky.Bright, 6.2.dp.toPx() * k.coerceAtLeast(0.6f), o)
        }
    }
}

/**
 * The whole year as a planisphere: the twelve beasts round a ring, January at the top and clockwise. Months not yet
 * reached are dim, the running month is partly drawn. Tapping a month calls [onMonth].
 */
@Composable
fun Planisphere(
    year: Int,
    byDate: Map<LocalDate, LedgerDay>,
    today: LocalDate,
    modifier: Modifier = Modifier,
    onMonth: (YearMonth) -> Unit,
) {
    val months = remember(year, byDate, today) { (1..12).map { StarChart.stars(YearMonth.of(year, it), byDate, today) } }
    val outlines = remember(months) { months.mapIndexed { i, stars -> Constellations.outline(Constellations.forMonth(i + 1), stars.size) } }
    val arts = (1..12).map { rememberArt(NewArt.beast(Constellations.forMonth(it).key), 384) }
    val context = LocalContext.current
    val yearPaint = remember(context) {
        android.graphics.Paint().apply {
            isAntiAlias = true
            color = Sky.Bright.toArgb()
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = AppFonts.display(context) ?: Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
    }
    val small = remember(context) {
        android.graphics.Paint().apply {
            isAntiAlias = true
            color = Sky.Muted.toArgb()
            typeface = AppFonts.label(context) ?: Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
    }
    val centre = remember(context) {
        android.graphics.Paint().apply {
            isAntiAlias = true
            color = Sky.Muted.toArgb()
            textAlign = android.graphics.Paint.Align.CENTER
            typeface = AppFonts.label(context) ?: Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
    }

    fun centreOf(m: Int, w: Float, h: Float): Offset {
        val a = Math.toRadians(-90.0 + (m - 1) * 30.0)
        val r = 0.36f * minOf(w, h)
        return Offset(w / 2f + (r * Math.cos(a)).toFloat(), h / 2f + (r * Math.sin(a)).toFloat())
    }

    // The full months are alive, on a page of their own under the chart, so that only they are drawn again and again.
    val full = remember(months) { months.map { m -> m.all { it.lit } } }
    Box(modifier) {
    if (full.any { it }) LitMonthsLayer(full, remember(months) { months.mapIndexed { i, m -> LightRun(Constellations.forMonth(i + 1), m.size) } }, ::centreOf)
    Canvas(
        Modifier.fillMaxSize().pointerInput(year, today, onMonth) {
            detectTapGestures { tap ->
                val boxHalf = 0.19f * minOf(size.width, size.height) / 2f
                var best = 0
                var bestDist = boxHalf * 1.25f
                for (m in 1..12) {
                    if (YearMonth.of(year, m).atDay(1).isAfter(today)) continue
                    val d = (centreOf(m, size.width.toFloat(), size.height.toFloat()) - tap).getDistance()
                    if (d < bestDist) {
                        bestDist = d
                        best = m
                    }
                }
                if (best != 0) onMonth(YearMonth.of(year, best))
            }
        },
    ) {
        val side = minOf(size.width, size.height)
        val box = 0.19f * side
        val c = Offset(size.width / 2f, size.height / 2f)

        drawCircle(Sky.Muted.copy(alpha = 0.12f), 0.455f * side, c, style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 7.dp.toPx()))))
        drawCircle(Sky.Dust.copy(alpha = 0.18f), 0.235f * side, c, style = Stroke(1.dp.toPx()))

        for (m in 1..12) {
            val stars = months[m - 1]
            val o = centreOf(m, size.width, size.height)
            val left = o.x - box / 2f
            val top = o.y - box / 2f
            val beast = Constellations.forMonth(m)
            val fit = fitFrame(beast.frame, left, top, box, box)
            val reached = !YearMonth.of(year, m).atDay(1).isAfter(today)
            val finished = StarChart.isFinished(YearMonth.of(year, m), today)

            if (reached && !full[m - 1]) {
                val litAny = stars.any { it.lit }
                arts[m - 1]?.let { drawBeastArt(it, fit.ox, fit.oy, fit.s, fit.s, reached = finished || litAny) }
            }

            if (reached) {
                for (l in StarChart.links(stars)) {
                    if (!stars[l.from].lit && !stars[l.to].lit) continue
                    drawThread(outlines[m - 1][l.from].map { fit.at(it) }, l.gold, 0.6.dp.toPx())
                }
                for (s in stars) {
                    val q = fit.at(s.point)
                    when (s.state) {
                        StarState.MET -> drawCircle(Sky.Bright, (if (s.magnitude == StarMagnitude.SMALL) 1.5f else 2.3f).dp.toPx(), q)
                        StarState.MENDED -> drawCircle(Sky.Dust, 2.1.dp.toPx(), q)
                        StarState.MISSED, StarState.PENDING -> drawCircle(Sky.Muted.copy(alpha = 0.55f), 1.5.dp.toPx(), q, style = Stroke(0.8.dp.toPx()))
                        StarState.FUTURE, StarState.NO_DATA -> drawCircle(Sky.Muted.copy(alpha = 0.2f), 0.9.dp.toPx(), q)
                    }
                }
            }
        }

        drawIntoCanvas { canvas ->
            small.textSize = 11.dp.toPx()
            for (m in 1..12) {
                small.alpha = if (full[m - 1]) 255 else 210
                if (full[m - 1]) small.setShadowLayer(3.dp.toPx(), 0f, 0f, Sky.Zenith.toArgb()) else small.clearShadowLayer()
                val o = centreOf(m, size.width, size.height)
                val abbr = YearMonth.of(year, m).month.getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault())
                canvas.nativeCanvas.drawText(abbr, o.x - box / 2f, o.y - box / 2f + 8.dp.toPx(), small)
            }
            yearPaint.textSize = 34.dp.toPx()
            canvas.nativeCanvas.drawText(year.toString(), c.x, c.y + 6.dp.toPx(), yearPaint)
            val lit = months.sumOf { StarChart.litCount(it) }
            centre.textSize = 12.5.dp.toPx()
            canvas.nativeCanvas.drawText(Words.count(lit, "star") + " lit", c.x, c.y + 28.dp.toPx(), centre)
        }
    }
    }
}

@Composable
private fun LitMonthsLayer(full: List<Boolean>, runs: List<LightRun>, centreOf: (Int, Float, Float) -> Offset) {
    val program = rememberBeastProgram()
    val beasts = full.mapIndexed { i, on -> if (on) rememberLitBeast(runs[i].beast.key, 200, program) else null }
    val ready = beasts.indices.all { !full[it] || beasts[it] != null }
    val time = rememberShaderTime(everyFrame = false)
    val still = rememberReduceMotion()
    val begun = remember(ready, full) { time.value }
    val tones = Accent.tones(Accent.mid)
    Canvas(Modifier.fillMaxSize()) {
        if (!ready) return@Canvas
        val room = 0.19f * minOf(size.width, size.height) * 0.97f
        val s = if (still) 60f else time.value - begun
        beasts.forEachIndexed { i, b ->
            // Every ten seconds a band of light goes over the year.
            val band = if (still || s < 5f) -1f else ((s - 0.18f * i) % 10f) * 1.2f - 0.1f
            if (b != null) drawWaking(b, runs[i], centreOf(i + 1, size.width, size.height), room, tones, s - 0.2f - 0.16f * i, s, ghost = 0.42f, sheen = if (band < 1.6f) band else -1f, grow = 0f)
        }
    }
}
