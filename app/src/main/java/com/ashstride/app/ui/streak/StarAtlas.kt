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
import com.ashstride.app.domain.SkyPoint
import com.ashstride.app.domain.Star
import com.ashstride.app.domain.StarChart
import com.ashstride.app.domain.StarMagnitude
import com.ashstride.app.domain.StarState
import com.ashstride.app.ui.components.rememberReduceMotion
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.theme.AppFonts
import com.ashstride.app.ui.theme.Sky
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.math.roundToInt

private fun chartPos(p: SkyPoint, left: Float, top: Float, w: Float, h: Float) = Offset(left + p.x * w, top + p.y * h)

/** The picture of a month's beast: a faint glowing drawing of the animal, white on transparent, filling the unit square. */
private fun beastDrawable(key: String): Int = when (key) {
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
private fun DrawScope.drawBeastArt(art: ImageBitmap, left: Float, top: Float, w: Float, h: Float, reached: Boolean) {
    drawImage(
        art,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(art.width, art.height),
        dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
        dstSize = IntSize(w.roundToInt(), h.roundToInt()),
        alpha = if (reached) 0.92f else 0.45f,
        colorFilter = ColorFilter.tint(Color(0xFFDDE7FF)),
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
    val finished = StarChart.isFinished(month, today)
    val beast = Constellations.forMonth(month.monthValue)
    val art = ImageBitmap.imageResource(beastDrawable(beast.key))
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
            typeface = AppFonts.displayItalic(context) ?: Typeface.create(Typeface.SERIF, Typeface.ITALIC)
        }
    }
    val digits = remember(context) {
        android.graphics.Paint().apply {
            isAntiAlias = true
            color = Sky.Muted.toArgb()
            typeface = AppFonts.label(context) ?: Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
    }

    Canvas(
        modifier.pointerInput(stars, byDate, onDay) {
            detectTapGestures { tap ->
                val pad = 30.dp.toPx()
                val w = size.width - 2 * pad
                val h = size.height - 2 * pad
                var best: Star? = null
                var bestDist = 28.dp.toPx()
                for (s in stars) {
                    if (!tappable(s, byDate)) continue
                    val o = chartPos(s.point, pad, pad, w, h)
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
        val pad = 30.dp.toPx()
        val w = size.width - 2 * pad
        val h = size.height - 2 * pad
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

        drawBeastArt(art, pad, pad, w, h, reached = finished || stars.any { it.lit })

        // Lines joining consecutive lit days; a mend makes the thread gold.
        for (l in links) {
            val a = chartPos(stars[l.from].point, pad, pad, w, h)
            val b = chartPos(stars[l.to].point, pad, pad, w, h)
            if (l.gold) drawLine(Sky.Dust.copy(alpha = 0.9f), a, b, strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)
            else drawLine(Sky.Fire.copy(alpha = 0.55f), a, b, strokeWidth = 1.2.dp.toPx(), cap = StrokeCap.Round)
        }

        // The stars themselves.
        for (s in stars) {
            val o = chartPos(s.point, pad, pad, w, h)
            when (s.state) {
                StarState.MET -> litStar(o, s.magnitude)
                StarState.MENDED -> {
                    drawCircle(Sky.Dust.copy(alpha = 0.28f), 10.dp.toPx(), o)
                    drawCircle(Sky.Dust, 4.4.dp.toPx(), o)
                }
                StarState.MISSED -> drawCircle(Sky.Muted.copy(alpha = 0.6f), 3.2.dp.toPx(), o, style = Stroke(1.dp.toPx()))
                StarState.PENDING -> drawCircle(Sky.Bright.copy(alpha = 0.85f), 3.6.dp.toPx(), o, style = Stroke(1.2.dp.toPx()))
                StarState.FUTURE -> drawCircle(Sky.Muted.copy(alpha = 0.3f), 1.3.dp.toPx(), o)
                StarState.NO_DATA -> drawCircle(Sky.Muted.copy(alpha = 0.16f), 1.1.dp.toPx(), o)
            }
            if (s.isToday) {
                drawCircle(
                    (if (s.lit) Sky.Fire else Sky.Bright).copy(alpha = 0.85f - 0.5f * pulse),
                    (9f + 5f * pulse).dp.toPx(),
                    o,
                    style = Stroke(1.3.dp.toPx()),
                )
            }
        }

        // Small day numbers every fifth day, and the Greek letter of the month's brightest star.
        drawIntoCanvas { canvas ->
            digits.textSize = 10.dp.toPx()
            digits.alpha = 140
            for (s in stars) {
                if (s.day == 1 || s.day % 5 == 0) {
                    val o = chartPos(s.point, pad, pad, w, h)
                    canvas.nativeCanvas.drawText(s.day.toString(), o.x + 7.dp.toPx(), o.y + 14.dp.toPx(), digits)
                }
            }
            if (brightest != null) {
                val o = chartPos(stars[brightest].point, pad, pad, w, h)
                letter.textSize = 17.dp.toPx()
                canvas.nativeCanvas.drawText("\u03B1", o.x + 10.dp.toPx(), o.y - 10.dp.toPx(), letter)
            }
        }
    }
}

private fun DrawScope.litStar(o: Offset, magnitude: StarMagnitude) {
    when (magnitude) {
        StarMagnitude.SMALL -> {
            drawCircle(Sky.Fire.copy(alpha = 0.22f), 8.dp.toPx(), o)
            drawCircle(Sky.Bright, 3.2.dp.toPx(), o)
        }
        StarMagnitude.LARGE -> {
            drawCircle(Brush.radialGradient(listOf(Sky.Fire.copy(alpha = 0.5f), Color.Transparent), center = o, radius = 13.dp.toPx()), 13.dp.toPx(), o)
            drawCircle(Sky.Bright, 5.dp.toPx(), o)
        }
        StarMagnitude.BRILLIANT -> {
            drawCircle(Brush.radialGradient(listOf(Sky.Fire.copy(alpha = 0.6f), Color.Transparent), center = o, radius = 18.dp.toPx()), 18.dp.toPx(), o)
            drawPath(sparklePath(o.x, o.y, 17.dp.toPx(), 2.6.dp.toPx()), Sky.Bright.copy(alpha = 0.9f))
            drawCircle(Sky.Bright, 6.2.dp.toPx(), o)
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
    val arts = (1..12).map { ImageBitmap.imageResource(beastDrawable(Constellations.forMonth(it).key)) }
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
            val reached = !YearMonth.of(year, m).atDay(1).isAfter(today)
            val finished = StarChart.isFinished(YearMonth.of(year, m), today)

            if (reached) {
                val litAny = stars.any { it.lit }
                drawBeastArt(arts[m - 1], left, top, box, box, reached = finished || litAny)
            }

            if (reached) {
                for (l in StarChart.links(stars)) {
                    if (!stars[l.from].lit && !stars[l.to].lit) continue
                    val a = chartPos(stars[l.from].point, left, top, box, box)
                    val b = chartPos(stars[l.to].point, left, top, box, box)
                    drawLine(if (l.gold) Sky.Dust.copy(alpha = 0.85f) else Sky.Fire.copy(alpha = 0.45f), a, b, strokeWidth = 0.8.dp.toPx())
                }
                for (s in stars) {
                    val q = chartPos(s.point, left, top, box, box)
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
