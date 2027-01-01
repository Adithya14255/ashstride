package com.ashstride.app.ui.share

import android.graphics.Paint as Pen
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.ashstride.app.domain.FlameEngine
import com.ashstride.app.domain.LedgerDay
import com.ashstride.app.domain.StarChart
import com.ashstride.app.domain.StarState
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.celebrate.chance
import com.ashstride.app.ui.celebrate.easeIn
import com.ashstride.app.ui.celebrate.easeInOut
import com.ashstride.app.ui.celebrate.easeOut
import com.ashstride.app.ui.components.BeastPlace
import com.ashstride.app.ui.components.Glow
import com.ashstride.app.ui.components.LitBeast
import com.ashstride.app.ui.components.RingShaders
import com.ashstride.app.ui.components.ShaderPaint
import com.ashstride.app.ui.components.drawLitBeast
import com.ashstride.app.ui.components.drawShaderRing
import com.ashstride.app.ui.components.drawShaderStar
import com.ashstride.app.ui.components.drawStar
import com.ashstride.app.ui.components.drawWaking
import com.ashstride.app.ui.components.ringPlane
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.theme.weigh
import com.ashstride.app.ui.widget.drawWidgetStar
import com.ashstride.app.ui.widget.drawWidgetStarPlain
import com.ashstride.app.ui.widget.text
import com.ashstride.app.ui.widget.wide
import com.ashstride.app.ui.widget.widgetStarSide
import com.ashstride.app.ui.year.YearCard
import com.ashstride.app.ui.year.YearPart
import com.ashstride.app.ui.year.YearWheel
import com.ashstride.app.ui.year.drawYearCircle
import com.ashstride.app.ui.year.drawYearGround
import com.ashstride.app.ui.year.drawYearMonth
import com.ashstride.app.ui.year.drawYearStars
import com.ashstride.app.ui.year.drawYearWords
import com.ashstride.app.ui.year.onYearCard
import com.ashstride.app.ui.year.titleY
import java.time.LocalDate
import java.time.Month
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/** One day of the year, one light of its film. */
class DayLight(val month: Int, /** How far its month is at noon, 0 to 1. */ val part: Float, val steps: Int, val lit: Boolean, val gold: Boolean, val date: LocalDate)

/** What the film of a year needs besides its numbers. [figures] are the places at which the lights stand when they write the year. */
class YearInk(
    val beasts: List<LitBeast?>, val star: ShaderPaint?, val ring: RingShaders?, val display: Typeface?, label: Typeface?, val grain: ImageBitmap?, val figures: List<Offset>,
) {
    /** The glow of one light. Hundreds of them are in every frame, so it is a picture. */
    val spark: ImageBitmap = YearFilm.spark()
    val label: Typeface? = Pen().apply { typeface = label; weigh(500) }.typeface
    val plain: Typeface? = label
}

/**
 * The film of a year, in one take, told by its days: every one of them is a light. The camera falls into the star; in the dark behind it the
 * lights gather and write the year. They burst and become a road that winds round the way of the camera, which flies through it month after
 * month: each animal wakes in front of it and goes by, and the steps add up. At the end is the star. There the days lie round it as a galaxy
 * and fall into it until they are its ring, the animals take their places, and what stands there then is the picture of the year that the
 * app knows already.
 * All times are in seconds, all places in the measures of [YearCard].
 */
class YearFilm(val card: YearCard, byDate: Map<LocalDate, LedgerDay>, today: LocalDate) {
    private val recap = card.recap
    private val tones = card.tones
    private val runs = YearWheel.runs(recap)

    /** The flight leads through the months there is something to tell of. */
    private val first = recap.months.first { it.days > 0 }.month
    private val last = recap.months.last { it.days > 0 }.month
    private val n = last - first + 1
    val days: List<DayLight> = (first..last).flatMap { m ->
        val month = YearMonth.of(recap.year, m)
        (1..month.lengthOfMonth()).map { month.atDay(it) }.filter { !it.isAfter(today) }.map { d ->
            val s = StarChart.stateOf(byDate[d], d, today)
            DayLight(m, (d.dayOfMonth - 0.5f) / month.lengthOfMonth(), byDate[d]?.steps ?: 0, MonthCard.lit(s), s == StarState.MENDED, d)
        }
    }

    /** Where each day lies on the road, in months from its beginning, and the steps up to it. */
    private val road = FloatArray(days.size) { days[it].month - first + days[it].part }
    private val adding = LongArray(days.size + 1).also { a -> days.forEachIndexed { i, d -> a[i + 1] = a[i] + d.steps } }
    private val best = days.indexOfFirst { it.date == recap.best.date }
    private val most = recap.best.steps.coerceAtLeast(1).toFloat()

    /** When the animal of the last month stands in front of the camera, when the star is reached, and when everything is in its place. */
    private val through = HERO + PACE * (n - 1)
    private val arrives = through + 0.50f
    private val closes = arrives + 3.05f
    val seconds: Float = closes + 5.4f

    // ---- The camera -------------------------------------------------------------------------------------------

    /** How far the camera is, in months: at a whole number the animal of that month stands right in front of it, and there it lingers. */
    private fun along(t: Float): Float {
        val x = (t - LEAVES).coerceAtLeast(0f)
        var q = START + (if (x < RAMP) x * x / (2f * RAMP) else x - RAMP / 2f) / PACE
        // Behind the last one it glides to a stop before the star.
        val rest = n - 0.5f
        if (q > rest) q = rest + 0.5f * (1f - exp(-(q - rest) / 0.5f))
        return q - LINGER / TAU * sin(TAU * q)
    }

    /** The way the camera has gone, in the measures of the picture. What floats in space goes by with it. */
    private fun gone(t: Float): Float = 70f * t + 7_600f * easeIn(part(t, 0f, FALLEN + 0.25f)) + along(t) * DEEP

    /** The road winds round the way of the camera, once in every month. */
    private fun winds(s: Float): Float = TAU * (s - 0.30f)

    /** Places in front of the camera as they are seen. */
    private fun seen(x: Float, y: Float, z: Float) = Offset(MID.x + x * EYE / z, MID.y + y * EYE / z)

    // ---- One moment -------------------------------------------------------------------------------------------

    /** Draws the moment [t]. With [still] it is the picture of the year, as it is saved. */
    fun DrawScope.drawYear(ink: YearInk, t: Float, still: Boolean = false) = onYearCard { if (still) picture(ink) else paint(ink, t) }

    private fun DrawScope.picture(ink: YearInk) {
        drawYearGround(card)
        drawYearStars(card)
        drawYearCircle(card)
        star(ink, 7f, 1f, 1f)
        for (m in recap.months) drawYearMonth(card, m, ink.plain)
        drawYearWords(card, ink.display, ink.plain)
        with(YearWheel) { drawYearWheel(recap, ink.beasts, runs, tones, YearWheel.RESTS, moving = false) }
    }

    private fun DrawScope.paint(ink: YearInk, t: Float) {
        drawYearGround(card)
        val flies = part(t, LEAVES, LEAVES + 1f) * (1f - part(t, arrives, arrives + 1.2f))
        rotate(2.4f * flies * sin(t * 0.9f), MID) {
            space(t, 1f - 0.75f * part(t, closes - 1f, closes + 0.5f))
            if (t < WRITTEN) fall(ink, t)
            // The year closes behind everything, so that the star and the animals stay clear.
            wave(MID, if (recap.full.size == 12) 2100f else 1000f, part(t, closes - 0.05f, closes + 1.5f))
            if (t > LEAVES) ahead(ink, t)
            if (t > LEAVES && t < arrives + 0.4f) thread(t)
            lights(ink, t)
            if (t > LEAVES) flight(ink, t)
        }
        written(ink, t)
        telling(ink, t)
        if (t > arrives) ending(ink, t)
        // The edges fall off a little, as through a lens.
        drawRect(Glow.radial(0.62f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.34f * (1f - part(t, closes, closes + 1f))), center = Offset(540f, 900f), radius = 1280f))
        if (t < 0.5f) drawRect(Color(0xFF020308).copy(alpha = 0.30f * (1f - t / 0.5f)))
        ink.grain?.let { drawGrain(it, t) }
    }

    // ---- Space ------------------------------------------------------------------------------------------------

    /** Stars and veils of gas on all sides of the way. The faster the camera, the longer the stars. */
    private fun DrawScope.space(t: Float, a: Float) {
        val way = gone(t)
        val fast = (way - gone(t - 1f / 32f)) * 1.5f
        for (i in 0 until 9) {
            val z = depth(chance(i, 61) * FAR, way, FAR)
            val turn = TAU * chance(i, 62)
            val out = 700f + 900f * chance(i, 63)
            val fade = part(z, 400f, 1500f) * (1f - part(z, FAR * 0.6f, FAR))
            val at = seen(out * cos(turn), out * sin(turn), z)
            val r = 1500f * EYE / z
            if (fade > 0f) drawCircle(Glow.radial(listOf(lerp(tones.deep, tones.mid, chance(i, 64) * 0.6f).copy(alpha = 0.17f * fade * a), Color.Transparent), at, r), r, at)
        }
        for (i in 0 until 430) {
            val z = depth(chance(i, 41) * FAR, way, FAR)
            val turn = TAU * chance(i, 42)
            val out = 230f + 2300f * sqrt(chance(i, 43))
            val x = out * cos(turn)
            val y = out * sin(turn) * 1.3f
            val at = seen(x, y, z)
            if (at.x < -60f || at.x > 1140f || at.y < -60f || at.y > 1980f) continue
            val shine = (1f - z / FAR) * (0.35f + 0.65f * chance(i, 44)) * a
            val r = (0.6f + 2.1f * (1f - z / FAR)) * (0.7f + 0.6f * chance(i, 45))
            val tail = seen(x, y, z + fast)
            val c = Color.White.copy(alpha = (shine * (0.9f + fast / 400f)).coerceIn(0f, 1f) * (if (way > 9_000f) clear(at) else 1f))
            val long = (tail - at).getDistance()
            // Only long ones need to fade out behind them: there are hundreds in every frame.
            if (long > 3f && long < 22f) drawLine(c.copy(alpha = c.alpha * 0.7f), tail, at, 2f * r, StrokeCap.Round)
            else if (long >= 22f) drawLine(Brush.linearGradient(listOf(Color.Transparent, c), tail, at), tail, at, 2f * r, StrokeCap.Round) else drawCircle(c, r, at)
        }
    }

    /** How deep something lies that returns every [far]. */
    private fun depth(z0: Float, way: Float, far: Float): Float { val z = (z0 - way) % far; return if (z < 40f) z + far else z }

    /** A flash, and a soft front of light that runs out from it. [x] runs from 0 to 1. */
    private fun DrawScope.wave(at: Offset, reach: Float, x: Float) {
        if (x <= 0f || x >= 1f) return
        val u = 1f - x
        val flash = part(u, 0.45f, 1f).let { it * it } * easeInOut(part(x, 0f, 0.09f))
        if (flash > 0f) drawCircle(Glow.radial(listOf(lerp(tones.hot, Color.White, 0.5f).copy(alpha = 0.75f * flash), tones.mid.copy(alpha = 0.35f * flash), Color.Transparent), at, reach * 0.55f), reach * 0.55f, at)
        val r = reach * easeOut(x)
        if (r > 20f) drawCircle(Glow.radial(0f to Color.Transparent, 0.62f to Color.Transparent, 0.86f to tones.hot.copy(alpha = 0.20f * u * u), 1f to Color.Transparent, center = at, radius = r), r, at)
    }

    // ---- The star ---------------------------------------------------------------------------------------------

    /** The star round the middle, [scale] times as large as on the picture, with its ring [filled]. [ringed] lets the ring come in. */
    private fun DrawScope.star(ink: YearInk, seconds: Float, scale: Float, filled: Float, ringed: Float = 1f) {
        fun box(w: Float, h: Float, draw: DrawScope.() -> Unit) = inset(MID.x - w / 2f, MID.y - h / 2f, size.width - MID.x - w / 2f, size.height - MID.y - h / 2f) { draw() }
        val w = YearWheel.STAR.width * scale
        val h = YearWheel.STAR.height * scale
        if (ink.star == null || ink.ring == null) { box(w, h) { drawWidgetStarPlain(card.star, filled, ringed = ringed > 0f) }; return }
        if (ringed >= 1f) { box(w, h) { drawWidgetStar(ink.star, ink.ring, card.star, seconds, filled) }; return }
        val form = card.star.flame.star
        fun half(front: Boolean) {
            if (ringed <= 0f) return
            drawIntoCanvas { it.saveLayer(Rect(Offset.Zero, size), Paint().apply { alpha = ringed }) }
            box(w, h) { drawShaderRing(ink.ring, form, filled, 1f, front, seconds, RING * scale) }
            drawIntoCanvas { it.restore() }
        }
        half(front = false)
        // As large as it stands in its ring.
        val side = scale * widgetStarSide(form, YearWheel.STAR.width, YearWheel.STAR.height)
        box(side, side) { drawShaderStar(ink.star, card.star.flame, seconds) }
        half(front = true)
    }

    /** The fall: the star grows until there is nothing else, and then there is only the dark behind it. */
    private fun DrawScope.fall(ink: YearInk, t: Float) {
        val u = part(t, 0f, FALLEN)
        if (u < 1f) {
            val side = 1250f * exp(2.15f * (0.25f * u + 0.75f * u * u * u))
            val box = Rect(MID.x - side / 2f, MID.y - side / 2f, MID.x + side / 2f, MID.y + side / 2f)
            drawCircle(Glow.radial(listOf(tones.mid.copy(alpha = 0.26f), Color.Transparent), MID, side * 0.9f), side * 0.9f, MID)
            inset(box.left, box.top, size.width - box.right, size.height - box.bottom) {
                if (ink.star != null) drawShaderStar(ink.star, card.star.flame, 7f + t) else inset(size.width * 0.17f) { drawStar(card.star.flame, 0.5f, 0.4f, 0.8f, 0.3f, 0.2f, false) }
            }
        }
        // A hole ends in the dark. A burning star is so bright at last that the eye sees nothing else, and the dark comes after it.
        val hole = card.star.flame.star >= FlameEngine.FIRST_FORM
        val dark = (if (hole) easeInOut(part(t, FALLEN - 0.32f, FALLEN - 0.04f)) else if (t < FALLEN - 0.1f) 0f else 1f) * (1f - part(t, FALLEN + 0.2f, FALLEN + 1.3f))
        if (dark > 0f) drawRect(DARK.copy(alpha = dark))
        if (!hole) {
            // It cools through the colour of the star.
            val cools = part(t, FALLEN, FALLEN + 0.7f)
            val flash = lerp(lerp(tones.hot, Color.White, 0.5f), tones.mid, easeOut(part(cools, 0f, 0.5f)))
            drawRect(flash.copy(alpha = easeIn(part(t, FALLEN - 0.75f, FALLEN - 0.1f)) * (1f - easeInOut(cools))))
        }
    }

    /** The star at the end of the road: a point at first, and all there is to see when the camera comes to rest. */
    private fun DrawScope.ahead(ink: YearInk, t: Float) {
        val z = EYE + (n - along(t)).coerceAtLeast(0f) * DEEP
        val scale = EYE / z
        val come = part(t, LEAVES + 0.5f, LEAVES + 1.8f)
        if (come <= 0f) return
        val glow = 60f + 620f * scale
        drawCircle(Glow.radial(0f to tones.hot.copy(alpha = 0.50f * come), 0.25f to tones.mid.copy(alpha = 0.26f * come), 1f to Color.Transparent, center = MID, radius = glow), glow, MID)
        if (scale < 0.05f) { drawCircle(Color.White.copy(alpha = come), 2f + 60f * scale, MID); return }
        if (t > arrives) drawYearCircle(card, part(t, arrives + 0.6f, closes))
        val swell = 1f + 0.10f * sin(PI.toFloat() * part(t, closes - 0.05f, closes + 0.9f))
        star(ink, 7f + t, scale * swell, filled(t), ringed = part(t, arrives + 0.30f, arrives + 0.9f))
    }

    /** How much of the ring is there: as much as lights have come. */
    private fun filled(t: Float) = part(t, arrives + 0.40f + FALLS, closes - 0.05f)

    // ---- The lights -------------------------------------------------------------------------------------------

    /** A light with the glow round it. */
    private fun DrawScope.glow(ink: YearInk, o: Offset, r: Float, c: Color) {
        val side = (2f * r).toInt().coerceAtLeast(2)
        drawImage(ink.spark, dstOffset = IntOffset((o.x - r).toInt(), (o.y - r).toInt()), dstSize = IntSize(side, side), colorFilter = ColorFilter.tint(c), filterQuality = FilterQuality.Low)
    }

    /** Nothing bright behind what is to be read: the name of the month above and the steps below. */
    private fun clear(o: Offset): Float {
        fun near(y0: Float, y1: Float, half: Float): Float {
            val dy = maxOf(y0 - o.y, o.y - y1, 0f) / 70f
            val dx = maxOf(kotlin.math.abs(o.x - 540f) - half, 0f) / 90f
            return (dx + dy).coerceAtMost(1f)
        }
        return 0.06f + 0.94f * minOf(near(1300f, 1590f, 400f), near(130f, 240f, 270f))
    }

    /** Up to here the days are lit: when the animal of a month stands there, all of its days are. */
    private fun head(t: Float) = along(t) + 1f

    private fun deep(s: Float, t: Float) = (s - 0.5f - along(t)) * DEEP + EYE

    /** The thread the days of the road hang on. */
    private fun DrawScope.thread(t: Float) {
        val m = along(t)
        val head = head(t)
        val come = part(t, LEAVES + 0.9f, LEAVES + 1.9f) * (1f - part(t, arrives, arrives + 0.4f))
        if (come <= 0f) return
        val from = (m + 0.5f + (NEAR - EYE) / DEEP).coerceAtLeast(0f)
        val to = minOf(m + 0.5f + (FAR * 0.8f - EYE) / DEEP, n.toFloat())
        var s = to
        var before: Offset? = null
        while (s > from) {
            val z = deep(s, t)
            val a = winds(s)
            val o = seen(WIDE * cos(a), WIDE * sin(a), z)
            val fade = come * part(z, NEAR, NEAR + 260f) * (1f - part(z, FAR * 0.3f, FAR * 0.8f)) * clear(o)
            val on = part(head - s, -0.01f, 0.06f)
            val k = (EYE / z).coerceAtMost(2f)
            before?.let { b ->
                if (on > 0f) drawLine(tones.mid.copy(alpha = 0.20f * fade * on), b, o, 15f * k, StrokeCap.Butt)
                drawLine(lerp(tones.mid, tones.hot, on).copy(alpha = (0.14f + 0.40f * on) * fade), b, o, (1f + 1.1f * on) * k, StrokeCap.Butt)
            }
            before = o
            s -= 0.008f + 0.012f * part(z, 900f, 3000f)
        }
    }

    /** All days, and fine dust that goes with them. */
    private fun DrawScope.lights(ink: YearInk, t: Float) {
        if (t < FALLEN - 0.1f || t > closes + 0.1f) return
        val head = head(t)
        for (i in days.size + DUST - 1 downTo 0) {
            val day = days.getOrNull(i)
            val k = i - days.size
            val s = if (day != null) road[i] else n * chance(k, 71)
            val hue = if (day?.gold == true) GOLD else tones.hot
            val share = if (day != null) day.steps / most else 0f
            val lit = day == null || day.lit
            if (t > arrives) { pour(ink, t, i, s / n, share, hue, lit, day != null); if (t > arrives + 0.35f) continue }

            val leave = easeInOut(part(t, LEAVES - 0.15f + 0.45f * chance(i, 73), LEAVES + 1.35f + 0.45f * chance(i, 73)))
            var x = 0f; var y = 0f; var z = EYE
            if (leave > 0f) {
                val a = winds(s) + (if (day != null) 0f else 0.5f * (chance(k, 74) - 0.5f))
                val out = WIDE * (if (day != null) 1f else 0.80f + 0.42f * chance(k, 75))
                x = out * cos(a)
                y = out * sin(a)
                z = deep(s, t)
            }
            if (leave < 1f) {
                val f = ink.figures[i % ink.figures.size]
                // They come from all around in a wide turn, those on the left first.
                val late = 0.75f * f.x / 1080f + 0.35f * chance(i, 76)
                val u = easeOut(part(t, FALLEN + 0.05f + late, FALLEN + 1.15f + late))
                if (u <= 0f) continue
                val out = (620f + 900f * chance(i, 78)) * (1f - u)
                val a = TAU * chance(i, 77) + 2.3f * (1f - u)
                val burst = sin(PI.toFloat() * leave)
                x = mix(f.x - MID.x + out * cos(a), x, leave) + burst * 1500f * (chance(i, 79) - 0.5f)
                y = mix(f.y - MID.y + out * sin(a), y, leave) + burst * 1500f * (chance(i, 80) - 0.5f)
                z = mix(EYE, z, leave) - burst * 900f * chance(i, 81)
            }
            if (z < 90f || z > FAR) continue
            val near = mix(part(z, NEAR, NEAR + 190f), 1f, 1f - leave)
            val o = seen(x, y, z)
            if (o.x < -90f || o.x > 1170f || o.y < -90f || o.y > 2010f) continue
            val fade = near * (1f - part(z, FAR * 0.5f, FAR)) * mix(1f, clear(o), leave) * (1f - part(t, arrives, arrives + 0.35f))
            if (fade <= 0f) continue
            val large = (EYE / z).coerceAtMost(2.4f)
            val twinkle = 0.78f + 0.22f * sin(t * 3f + i * 1.7f)
            // On the road a day is lit when the light reaches it; in the figures all of them shine.
            val reached = part(head - s, 0f, 0.04f)
            val on = if (leave >= 1f) reached else 1f - leave * (1f - reached)
            if (day == null) {
                drawCircle(tones.hot.copy(alpha = ((0.22f + 0.50f * on) * fade * twinkle).coerceIn(0f, 1f)), (1.1f + 1.3f * chance(k, 82)) * large, o)
                continue
            }
            val fresh = if (leave >= 1f && lit) (1f - part(head - s, 0.02f, 0.16f)) * on else 0f
            val top = i == best && leave >= 1f && on > 0f
            val r = (3.0f + 3.6f * share) * large
            if (lit && on > 0f) glow(ink, o, r * (4.2f + 4f * fresh), hue.copy(alpha = ((0.55f + 0.45f * fresh) * fade * on).coerceIn(0f, 1f)))
            if (top) {
                glow(ink, o, r * 17f, hue.copy(alpha = 0.8f * fade))
                drawPath(sparklePath(o.x, o.y, r * 13f * twinkle, r * 1.1f), Color.White.copy(alpha = 0.95f * fade))
            }
            val shine = (if (lit) 0.30f + 0.70f * on else 0.26f) * fade
            drawCircle((if (lit) lerp(Color.White, hue, if (day.gold) 0.65f else 0.10f) else tones.mid).copy(alpha = shine.coerceIn(0f, 1f)), r, o)
        }
    }

    /**
     * At the end the year lies round the star as a galaxy, January innermost, and falls into it: faster and faster, day after day, until
     * all of it is the ring of the star. [s] is how far in the year a light is.
     */
    private fun DrawScope.pour(ink: YearInk, t: Float, i: Int, s: Float, share: Float, hue: Color, lit: Boolean, day: Boolean) {
        val from = arrives + 0.45f + 1.22f * s + 0.10f * chance(i, 83)
        val u = part(t, from, from + FALLS)
        if (u >= 1f) return
        val (flat, lean) = ringPlane(card.star.flame.star)
        val comes = 1f + 0.9f * (1f - easeOut(part(t, arrives, arrives + 1.3f)))
        val off = if (day) 0f else 95f * (chance(i, 85) - 0.5f)
        fun spot(x: Float, at: Float): Offset {
            val w = x * x * (0.35f + 0.65f * x)
            val r = RING + (125f + 1180f * s + off) * (1f - w) * comes
            val a = PI.toFloat() + TAU * ARMS * s + 0.30f * (at - arrives) + 2.7f * w + (if (day) 0f else 0.30f * (chance(i, 86) - 0.5f))
            // Near the star it lies in the plane of its ring; further out it is seen more from above.
            val ex = r * cos(a)
            val ey = r * sin(a) * mix(flat, maxOf(flat, 0.58f), part(r, RING, RING * 2.6f))
            return Offset(MID.x + ex * cos(lean) - ey * sin(lean), MID.y + ex * sin(lean) + ey * cos(lean))
        }
        val o = spot(u, t)
        if (o.x < -60f || o.x > 1140f || o.y < -60f || o.y > 1980f) return
        val fade = part(t, arrives, arrives + 0.7f) * clear(o) * (1f - part(u, 0.92f, 1f))
        if (fade <= 0f) return
        val large = mix(1.15f, 0.72f, u) * (0.8f + 0.5f * s)
        // What falls fast draws a line, as on a film.
        val tail = spot(part(t - 0.05f, from, from + FALLS), t - 0.05f)
        val px = if (day) (3.0f + 3.8f * share) * large else (1.1f + 1.4f * chance(i, 82)) * large
        if (!day) drawLine(hue.copy(alpha = 0.22f * fade), tail, o, px, StrokeCap.Round)
        else if ((o - tail).getDistance() > 2f * px) drawLine(Brush.linearGradient(listOf(Color.Transparent, hue.copy(alpha = 0.75f * fade)), tail, o), tail, o, px * 1.5f, StrokeCap.Round)
        if (!day) { drawCircle(tones.hot.copy(alpha = 0.60f * fade), px, o); return }
        if (lit) glow(ink, o, px * 4.6f, hue.copy(alpha = 0.66f * fade))
        drawCircle((if (lit) lerp(Color.White, hue, if (hue == GOLD) 0.65f else 0.10f) else tones.mid).copy(alpha = fade * (if (lit) 1f else 0.35f)), px, o)
    }

    // ---- The months -------------------------------------------------------------------------------------------

    /** The animals in the way of the camera, the furthest first, and at the end on their way to their places round the star. */
    private fun DrawScope.flight(ink: YearInk, t: Float) {
        val m = along(t)
        if (t < arrives + 0.3f) for (i in n - 1 downTo 0) {
            val z = EYE + (i - m) * DEEP
            if (z > 3.1f * DEEP || z < 330f) continue
            val month = recap.months[first - 1 + i]
            val beast = ink.beasts.getOrNull(month.month - 1) ?: continue
            val left = if (i % 2 == 0) -1f else 1f
            val at = seen(left * 62f, -20f, z)
            val a = (1f - part(z, 1.05f * DEEP, 3.1f * DEEP)).let { it * it } * part(z, 430f, 640f) * part(t, LEAVES + 0.5f, LEAVES + 1.6f)
            val room = 590f * EYE / z
            val since = t - (HERO + PACE * i) + 0.80f
            val run = runs[month.month - 1]
            if (month.full) drawWaking(beast, run, at, room, tones, since * 1.6f, t, ghost = 0.20f, sheen = (since - 1.0f) * 2.2f, strength = a, wave = false)
            else {
                val come = easeInOut(part(since, 0f, 0.8f))
                val side = BeastPlace(run.beast, at, room)
                if (month.light > 0f) drawCircle(Glow.radial(listOf(tones.mid.copy(alpha = 0.30f * month.light * come * a), Color.Transparent), at, room * 0.7f), room * 0.7f, at)
                drawLitBeast(beast, side.middle, side.side, tones, t, flood = 0f, ghost = 0.14f + 0.62f * month.light * come, strength = a)
            }
        }
        if (t <= arrives) return
        if (t >= closes) {
            // From here on the wheel lives as it does in the app.
            for (month in recap.months) drawYearMonth(card, month, ink.plain)
            with(YearWheel) { drawYearWheel(recap, ink.beasts, runs, tones, YearWheel.RESTS + t - closes) }
            return
        }
        for (month in recap.months) drawYearMonth(card, month, ink.plain, landed(month.month, t))
        with(YearWheel) { drawArcs(recap, tones, part(t, arrives + 1.5f, closes), t) }
        for (month in recap.months) {
            val beast = ink.beasts.getOrNull(month.month - 1) ?: continue
            val u = part(t, arrives + 0.75f + SEAT * (month.month - 1), arrives + 1.65f + SEAT * (month.month - 1))
            if (u <= 0f) continue
            val v = easeOut(u)
            val to = YearWheel.at(month.month) - Offset(0f, 12f)
            // From the camera down to its place, large at first.
            val at = MID + (to - MID) * mix(1.05f, 1f, v)
            val room = mix(330f, 128f, v)
            val run = runs[month.month - 1]
            val show = part(u, 0f, 0.45f)
            if (month.full) drawWaking(beast, run, at, room, tones, 99f, t, ghost = 0.16f, strength = show)
            else {
                val side = BeastPlace(run.beast, at, room)
                if (month.light > 0f) drawCircle(Glow.radial(listOf(tones.mid.copy(alpha = 0.20f * month.light * show), Color.Transparent), at, room * 0.75f), room * 0.75f, at)
                drawLitBeast(beast, side.middle, side.side, tones, t, flood = 0f, ghost = 0.12f + 0.66f * month.light, strength = show)
            }
        }
    }

    private fun landed(month: Int, t: Float) = part(t, arrives + 1.25f + SEAT * (month - 1), arrives + 1.75f + SEAT * (month - 1))

    // ---- The words --------------------------------------------------------------------------------------------

    /** The year, written by its days: when all are there the figures fill with light. */
    private fun DrawScope.written(ink: YearInk, t: Float) {
        wave(Offset(540f, MID.y), 1300f, part(t, WRITTEN - 0.15f, WRITTEN + 1.1f))
        wave(Offset(540f, MID.y), 1700f, part(t, LEAVES - 0.05f, LEAVES + 1.0f))
        val a = easeInOut(part(t, WRITTEN - 0.75f, WRITTEN)) * (1f - part(t, LEAVES - 0.1f, LEAVES + 0.30f))
        if (a > 0f) {
            val px = figuresPx(recap.year, ink.display)
            drawCircle(Glow.radial(listOf(tones.hot.copy(alpha = 0.26f * a), Color.Transparent), Offset(540f, MID.y), 760f), 760f, Offset(540f, MID.y))
            text("${recap.year}", 540f, FIGURES, px, Color.White.copy(alpha = a), ink.display, 0, Pen.Align.CENTER, 1000f)
        }
        val b = easeOut(part(t, WRITTEN - 0.35f, WRITTEN + 0.35f)) * (1f - part(t, LEAVES - 0.25f, LEAVES + 0.15f))
        if (b > 0f) text("Every light is a day", 540f, FIGURES + 120f + 20f * (1f - b), 42f, lerp(Color(0xFFC6CADB), tones.hot, 0.35f).copy(alpha = b), ink.label, 0, Pen.Align.CENTER, 900f)
    }

    /** During the flight: the month that stands there, the steps so far, and the best day when the light passes it. */
    private fun DrawScope.telling(ink: YearInk, t: Float) {
        if (t < LEAVES || t > closes) return
        for (i in 0 until n) {
            val at = HERO + PACE * i
            val a = easeOut(part(t, at - 0.62f, at - 0.22f)) * (1f - part(t, at + 0.34f, at + 0.60f))
            if (a <= 0f) continue
            val name = Month.of(first + i).getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault()).replaceFirstChar { it.titlecase(Locale.getDefault()) }
            text(name, 540f, titleY(card) + 26f * (1f - part(t, at - 0.62f, at - 0.22f)), 104f, Color.White.copy(alpha = a), ink.display, 0, Pen.Align.CENTER, 900f)
        }
        val a = easeOut(part(t, HERO - 1.2f, HERO - 0.6f))
        if (a <= 0f) return
        drawYearWords(card, ink.display, ink.plain, steps = stepsAt(t)) { if (it == YearPart.STEPS) a else 0f }
        val b = a * (1f - part(t, closes - 1f, closes - 0.7f))
        text("steps", 540f, 1474f, 38f, lerp(Color(0xFFC6CADB), tones.hot, 0.20f).copy(alpha = b), ink.plain, 0, Pen.Align.CENTER, 940f)
        // It stays as long as it takes to read, also when the day is at the very end.
        if (best >= 0) {
            val from = reaches(road[best])
            val c = easeOut(part(t, from, from + 0.35f)) * (1f - part(t, from + 1.9f, from + 2.3f)) * (1f - part(t, closes - 0.6f, closes - 0.3f))
            if (c > 0f) text("Best day: ${Fmt.n(recap.best.steps)} on ${DateTimeFormatter.ofPattern("d MMMM", Locale.getDefault()).format(recap.best.date)}", 540f, 1572f + 20f * (1f - c), 40f, tones.hot.copy(alpha = c), ink.label, 0, Pen.Align.CENTER, 940f)
        }
    }

    /** The steps that stand in the picture at [t]. */
    fun stepsAt(t: Float): Long = walked(head(t))

    /** The steps up to the place [s] on the road. */
    private fun walked(s: Float): Long {
        if (s >= road.last()) return recap.steps
        val i = road.binarySearch(s).let { if (it < 0) -it - 1 else it }
        if (i >= days.size) return recap.steps
        val before = if (i == 0) 0f else road[i - 1]
        val x = ((s - before) / (road[i] - before).coerceAtLeast(0.0001f)).coerceIn(0f, 1f)
        return adding[i] + ((adding[i + 1] - adding[i]) * x).toLong()
    }

    /** When the light reaches the place [s]. */
    private fun reaches(s: Float): Float {
        var a = LEAVES
        var b = arrives + 1f
        repeat(18) { val x = (a + b) / 2f; if (head(x) < s) a = x else b = x }
        return b
    }

    /** The last words of it are those of the picture. They come when the wheel closes. */
    private fun DrawScope.ending(ink: YearInk, t: Float) {
        drawYearStars(card, part(t, closes - 1f, closes + 0.5f))
        if (recap.full.size == 12) shed(part(t, closes - 0.05f, closes + 2.4f))
        fun at(p: YearPart) = closes + when (p) {
            YearPart.TITLE -> -0.55f; YearPart.STEPS -> -9f; YearPart.AVERAGE -> -0.5f; YearPart.FIRST -> 0.25f; YearPart.SECOND -> 0.40f; YearPart.THIRD -> 0.55f
            YearPart.BEST -> 0.95f; YearPart.FAR -> 1.10f; YearPart.NAME -> 1.25f
        }
        drawYearWords(card, ink.display, ink.plain, counted = { easeOut(part(t, at(it), at(it) + 1.3f)) }, sign = t - at(YearPart.NAME)) {
            if (it == YearPart.STEPS) (if (t > closes) 1f else 0f) else if (t < at(it)) 0f else easeOut(part(t, at(it), at(it) + 0.7f))
        }
    }

    /** A year without a gap throws its light out over the whole picture. */
    private fun DrawScope.shed(x: Float) {
        if (x <= 0f || x >= 1f) return
        for (i in 0 until 300) {
            val late = 0.18f * chance(i, 91)
            val u = part(x, late, 1f)
            if (u <= 0f || u >= 1f) continue
            val a = TAU * chance(i, 92)
            val out = RING + (200f + 900f * chance(i, 93)) * easeOut(u)
            val o = Offset(MID.x + out * cos(a), MID.y + out * sin(a) + 90f * u * u)
            val shine = (1f - u) * (1f - u) * (0.7f + 0.3f * sin(u * 34f + i))
            val c = (if (i % 3 == 0) Color.White else tones.hot).copy(alpha = shine.coerceIn(0f, 1f))
            if (i % 8 == 0) drawPath(sparklePath(o.x, o.y, (9f + 11f * chance(i, 94)) * (1f - u), 2.4f * (1f - u)), c) else drawCircle(c, 1.2f + 2.6f * chance(i, 94), o)
        }
    }

    companion object {
        /** The camera has fallen through, the year stands written, and its lights become the road. */
        private const val FALLEN = 1.75f
        private const val WRITTEN = 3.75f
        private const val LEAVES = 5.0f
        private const val RAMP = 1.2f

        /** The time from one month to the next, and when the first stands in front of the camera. */
        private const val PACE = 1.2f
        private const val START = -1.05f
        private const val HERO = LEAVES + RAMP / 2f - START * PACE

        /** How much slower it is in front of an animal than on average. */
        private const val LINGER = 0.86f

        /** From the camera to the animal it stands before, from one month to the next, and as far as anything can be seen. */
        private const val EYE = 900f
        private const val DEEP = 2000f
        private const val FAR = 7000f
        private const val NEAR = 420f
        /**
         * How far the road is from the way of the camera, how often it lies round the star at the end, and how long
         * a light falls. */
        private const val WIDE = 455f
        private const val ARMS = 3.6f
        private const val FALLS = 1.25f
        private const val DUST = 520
        private const val SPARK = 64

        /** How long one animal waits for the one before it. */
        private const val SEAT = 0.12f
        private const val RING = 292f

        private val MID = YearWheel.MID
        /** The line the figures of the year stand on. */
        private const val FIGURES = 905f
        private val DARK = Color(0xFF020308)
        private val GOLD = Color(0xFFFFD27A)
        private const val TAU = (2.0 * PI).toFloat()

        private fun part(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)
        private fun mix(a: Float, b: Float, x: Float) = a + (b - a) * x

        private fun figuresPx(year: Int, display: Typeface?) = 400f * 920f / wide("$year", 400f, display, 0).coerceAtLeast(1f)

        fun spark(): ImageBitmap = ImageBitmap(SPARK, SPARK).also {
            val c = Offset(SPARK / 2f, SPARK / 2f)
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(it), Size(SPARK.toFloat(), SPARK.toFloat())) {
                drawCircle(Glow.radial(0f to Color.White, 0.18f to Color.White.copy(alpha = 0.62f), 0.45f to Color.White.copy(alpha = 0.17f), 1f to Color.Transparent, center = c, radius = c.x), c.x, c)
            }
        }

        /** Places spread evenly over the figures of [year], as many as there can be lights. */
        fun figures(year: Int, display: Typeface?): List<Offset> {
            val w = 270
            val h = 200
            val mask = ImageBitmap(w, h)
            val k = w / 1080f
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(mask), Size(w.toFloat(), h.toFloat())) {
                text("$year", w / 2f, 165f, figuresPx(year, display) * k, Color.White, display, 0, Pen.Align.CENTER, w.toFloat())
            }
            val px = IntArray(w * h).also { mask.readPixels(it) }
            val out = ArrayList<Offset>()
            // A sequence that fills a plane without lumps and without rows.
            var i = 1
            while (out.size < DUST + 366 && i < 60_000) {
                val x = (0.5f + i * 0.7548777f) % 1f * w
                val y = (0.5f + i * 0.5698403f) % 1f * h
                if (px[y.toInt().coerceAtMost(h - 1) * w + x.toInt().coerceAtMost(w - 1)] ushr 24 > 128) out += Offset(x / k, FIGURES + (y - 165f) / k)
                i++
            }
            // A phone whose letters cannot be read gets a band of light.
            while (out.size < 60) out += Offset(80f + 920f * chance(out.size, 95), MID.y + 160f * (chance(out.size, 96) - 0.5f))
            // Mixed, so that neighbours on the road do not come from neighbours in the figures.
            return out.indices.sortedBy { chance(it, 97) }.map { out[it] }
        }
    }
}
