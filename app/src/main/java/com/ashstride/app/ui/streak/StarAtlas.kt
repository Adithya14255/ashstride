package com.ashstride.app.ui.streak

import android.graphics.Typeface
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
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
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.ashstride.app.R
import com.ashstride.app.domain.Constellations
import com.ashstride.app.domain.LedgerDay
import com.ashstride.app.domain.SkyFrame
import com.ashstride.app.domain.SkyPoint
import com.ashstride.app.domain.Star
import com.ashstride.app.domain.StarChart
import com.ashstride.app.domain.StarMagnitude
import com.ashstride.app.domain.StarState
import com.ashstride.app.ui.components.rememberReduceMotion
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.components.NewArt
import com.ashstride.app.ui.components.rememberArt
import com.ashstride.app.ui.theme.AppFonts
import com.ashstride.app.ui.theme.Accent
import com.ashstride.app.ui.theme.Sky
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.math.roundToInt

private fun chartPos(p: SkyPoint, left: Float, top: Float, w: Float, h: Float) = Offset(left + p.x * w, top + p.y * h)

/** Maps a picture's unit square to the screen so that the animal's own box ([SkyFrame]) fills the chart as much as it can. */
private class Fit(val ox: Float, val oy: Float, val s: Float) {
    fun at(p: SkyPoint) = Offset(ox + p.x * s, oy + p.y * s)
}

private fun fitFrame(f: SkyFrame, left: Float, top: Float, w: Float, h: Float): Fit {
    val s = minOf(w / f.width, h / f.height) * 0.97f
    return Fit(left + (w - f.width * s) / 2f - f.x0 * s, top + (h - f.height * s) / 2f - f.y0 * s, s)
}

/** The picture of a month's beast: a faint glowing drawing of the animal, white on transparent, filling the unit square. */
private fun beastDrawable(key: String, small: Boolean = false): Int = if (small) when (key) {
    "wolf" -> R.drawable.beast_wolf_s
    "whale" -> R.drawable.beast_whale_s
    "ram" -> R.drawable.beast_ram_s
    "bull" -> R.drawable.beast_bull_s
    "lion" -> R.drawable.beast_lion_s
    "swan" -> R.drawable.beast_swan_s
    "scorpion" -> R.drawable.beast_scorpion_s
    "pegasus" -> R.drawable.beast_pegasus_s
    "eagle" -> R.drawable.beast_eagle_s
    "bear" -> R.drawable.beast_bear_s
    "hound" -> R.drawable.beast_hound_s
    else -> R.drawable.beast_dragon_s
} else when (key) {
    "wolf" -> R.drawable.beast_wolf
    "whale" -> R.drawable.beast_whale
    "ram" -> R.drawable.beast_ram
    "bull" -> R.drawable.beast_bull
    "lion" -> R.drawable.beast_lion
    "swan" -> R.drawable.beast_swan
    "scorpion" -> R.drawable.beast_scorpion
    "pegasus" -> R.drawable.beast_pegasus
    "eagle" -> R.drawable.beast_eagle
    "bear" -> R.drawable.beast_bear
    "hound" -> R.drawable.beast_hound
    else -> R.drawable.beast_dragon
}

/**
 * The animal as a faded drawing made of starlight, in the box of the chart. Its own baked-in stars are dim on purpose:
 * the bright stars are the days you lit. Months not yet reached are fainter still.
 */
private fun DrawScope.drawBeastArt(art: ImageBitmap, left: Float, top: Float, w: Float, h: Float, reached: Boolean, painted: Boolean) {
    drawImage(
        art,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(art.width, art.height),
        dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
        dstSize = IntSize(w.roundToInt(), h.roundToInt()),
        alpha = if (reached) 0.95f else 0.45f,
        // A painted beast keeps its own colours; a plain white drawing takes the tint of the star.
        colorFilter = if (painted) null else ColorFilter.tint(Accent.ink(Color(0xFFDDE7FF), 0.35f)),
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
    val painted = rememberArt(NewArt.beast(beast.key), 1600)
    val art = painted ?: ImageBitmap.imageResource(beastDrawable(beast.key))
    val frame = beast.frame
    val outline = remember(beast, stars.size) { Constellations.outline(beast, stars.size) }
    val sides = remember(beast, stars.size) { Constellations.numberSides(beast, stars.size) }
    val context = LocalContext.current
    val reduce = rememberReduceMotion()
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
            fontFeatureSettings = "lnum" // figures as tall as capitals, like every other number in the app
            typeface = AppFonts.displayItalic(context) ?: Typeface.create(Typeface.SERIF, Typeface.ITALIC)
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

        drawBeastArt(art, fit.ox, fit.oy, fit.s, fit.s, reached = finished || stars.any { it.lit }, painted = painted != null)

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
                    drawCircle(Sky.Dust.copy(alpha = 0.28f), 10.dp.toPx() * k, o)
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

        // Small day numbers every fifth day, and the Greek letter of the month's brightest star.
        drawIntoCanvas { canvas ->
            digits.textSize = 10.dp.toPx()
            digits.alpha = 170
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
    drawPath(path, color.copy(alpha = 0.20f), style = Stroke(5f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round))
    drawPath(path, color.copy(alpha = if (gold) 0.95f else 0.80f), style = Stroke(1.7f * unit, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun DrawScope.litStar(o: Offset, magnitude: StarMagnitude, k: Float) {
    when (magnitude) {
        StarMagnitude.SMALL -> {
            drawCircle(Sky.Fire.copy(alpha = 0.22f), 8.dp.toPx() * k, o)
            drawCircle(Sky.Bright, 3.2.dp.toPx() * k.coerceAtLeast(0.6f), o)
        }
        StarMagnitude.LARGE -> {
            val g = 13.dp.toPx() * k
            drawCircle(Brush.radialGradient(listOf(Sky.Fire.copy(alpha = 0.5f), Color.Transparent), center = o, radius = g), g, o)
            drawCircle(Sky.Bright, 5.dp.toPx() * k.coerceAtLeast(0.6f), o)
        }
        StarMagnitude.BRILLIANT -> {
            val g = 18.dp.toPx() * k
            drawCircle(Brush.radialGradient(listOf(Sky.Fire.copy(alpha = 0.6f), Color.Transparent), center = o, radius = g), g, o)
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
    val painted = (1..12).map { rememberArt(NewArt.beast(Constellations.forMonth(it).key), 384) }
    val arts = (1..12).map { painted[it - 1] ?: ImageBitmap.imageResource(beastDrawable(Constellations.forMonth(it).key, small = true)) }
    val context = LocalContext.current
    val yearPaint = remember(context) {
        android.graphics.Paint().apply {
            isAntiAlias = true
            color = Sky.Bright.toArgb()
            textAlign = android.graphics.Paint.Align.CENTER
            fontFeatureSettings = "lnum" // figures as tall as capitals, like every other number in the app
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

    Canvas(
        modifier.pointerInput(year, today, onMonth) {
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

            if (reached) {
                val litAny = stars.any { it.lit }
                drawBeastArt(arts[m - 1], fit.ox, fit.oy, fit.s, fit.s, reached = finished || litAny, painted = painted[m - 1] != null)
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
            small.textSize = 9.dp.toPx()
            small.alpha = 150
            for (m in 1..12) {
                val o = centreOf(m, size.width, size.height)
                val abbr = YearMonth.of(year, m).month.getDisplayName(java.time.format.TextStyle.SHORT, Locale.getDefault()).uppercase()
                canvas.nativeCanvas.drawText(abbr, o.x - box / 2f, o.y - box / 2f + 8.dp.toPx(), small)
            }
            yearPaint.textSize = 34.dp.toPx()
            canvas.nativeCanvas.drawText(year.toString(), c.x, c.y + 6.dp.toPx(), yearPaint)
            val lit = months.sumOf { StarChart.litCount(it) }
            centre.textSize = 11.dp.toPx()
            canvas.nativeCanvas.drawText("$lit STARS LIT", c.x, c.y + 28.dp.toPx(), centre)
        }
    }
}
