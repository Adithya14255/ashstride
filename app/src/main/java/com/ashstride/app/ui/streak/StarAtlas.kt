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
import androidx.compose.ui.unit.dp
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

private fun chartPos(p: SkyPoint, left: Float, top: Float, w: Float, h: Float) = Offset(left + p.x * w, top + p.y * h)

/** Cheap deterministic noise in 0..1 for the stardust, so the animal looks the same every frame. */
private fun dust(n: Int): Float {
    var x = n * 374761393 + 668265263
    x = (x xor (x ushr 13)) * 1274126177
    x = x xor (x ushr 16)
    return (x and 0xFFFF) / 65535f
}

/**
 * The animal as a faded illusion made of stardust: no outline and no filled shape, just a thin mist of fine specks gathered
 * inside where the beast stands, thicker towards its middle, with a few very soft clouds of light behind them. The lit
 * stars of the month sit on top of it.
 */
private fun DrawScope.drawBeastSilhouette(
    path: Path,
    points: List<SkyPoint>,
    left: Float,
    top: Float,
    w: Float,
    h: Float,
    reached: Boolean,
) {
    if (points.size < 3) return
    val pts = points.map { chartPos(it, left, top, w, h) }
    var minX = Float.MAX_VALUE
    var minY = Float.MAX_VALUE
    var maxX = -Float.MAX_VALUE
    var maxY = -Float.MAX_VALUE
    var cx = 0f
    var cy = 0f
    for (o in pts) {
        minX = minOf(minX, o.x); maxX = maxOf(maxX, o.x)
        minY = minOf(minY, o.y); maxY = maxOf(maxY, o.y)
        cx += o.x
        cy += o.y
    }
    cx /= pts.size
    cy /= pts.size
    val seed = (pts[0].x * 31f + pts[0].y * 17f).toInt() + pts.size * 101
    val reach = maxOf(maxX - minX, maxY - minY) * 0.5f
    if (reach <= 0f) return
    val strong = if (reached) 1f else 0.5f

    fun inside(x: Float, y: Float): Boolean {
        var c = false
        var j = pts.size - 1
        for (i in pts.indices) {
            val a = pts[i]
            val b = pts[j]
            if ((a.y > y) != (b.y > y) && x < (b.x - a.x) * (y - a.y) / (b.y - a.y) + a.x) c = !c
            j = i
        }
        return c
    }

    // A few very soft clouds of light inside the shape.
    var clouds = 0
    var tries = 0
    while (clouds < 12 && tries < 120) {
        val x = minX + dust(seed + tries * 3) * (maxX - minX)
        val y = minY + dust(seed + tries * 3 + 1) * (maxY - minY)
        tries++
        if (!inside(x, y)) continue
        clouds++
        drawCircle(
            Brush.radialGradient(
                listOf((if (clouds % 2 == 0) Sky.Dust else Sky.Bright).copy(alpha = 0.07f * strong), Color.Transparent),
                center = Offset(x, y),
                radius = reach * 0.22f,
            ),
            radius = reach * 0.22f,
            center = Offset(x, y),
        )
    }

    // The stardust itself.
    val attempts = ((w * h) / (9.dp.toPx() * 9.dp.toPx())).toInt().coerceIn(140, 1500)
    for (i in 0 until attempts) {
        val x = minX + dust(seed + 1000 + i * 4) * (maxX - minX)
        val y = minY + dust(seed + 1001 + i * 4) * (maxY - minY)
        if (!inside(x, y)) continue
        val d = kotlin.math.hypot(x - cx, y - cy) / reach
        if (dust(seed + 1002 + i * 4) < d * 0.55f) continue
        val k = dust(seed + 1003 + i * 4)
        val col = if (i % 3 == 0) Sky.Dust else if (i % 3 == 1) Sky.Bright else Sky.Muted
        drawCircle(
            col.copy(alpha = (0.10f + 0.34f * k) * strong * (1f - 0.5f * d.coerceAtMost(1f))),
            (0.35f + 0.8f * k).dp.toPx(),
            Offset(x, y),
        )
    }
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

        val ink = Path()
        drawBeastSilhouette(ink, beast.path, pad, pad, w, h, reached = finished || stars.any { it.lit })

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

            val ink = Path()
            if (reached) {
                val litAny = stars.any { it.lit }
                drawBeastSilhouette(ink, beast.path, left, top, box, box, reached = finished || litAny)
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
