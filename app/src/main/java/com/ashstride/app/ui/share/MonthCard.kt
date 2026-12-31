package com.ashstride.app.ui.share

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import com.ashstride.app.domain.Constellations
import com.ashstride.app.domain.FlameInfo
import com.ashstride.app.domain.LedgerDay
import com.ashstride.app.domain.StarChart
import com.ashstride.app.domain.StarState
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.celebrate.chance
import com.ashstride.app.ui.celebrate.drawShock
import com.ashstride.app.ui.celebrate.easeIn
import com.ashstride.app.ui.celebrate.easeInOut
import com.ashstride.app.ui.celebrate.easeOut
import com.ashstride.app.ui.components.BeastPlace
import com.ashstride.app.ui.components.Glow
import com.ashstride.app.ui.components.GlyphLine
import com.ashstride.app.ui.components.LightRun
import com.ashstride.app.ui.components.LitBeast
import com.ashstride.app.ui.components.ShaderPaint
import com.ashstride.app.ui.components.drawAstride
import com.ashstride.app.ui.components.drawLightRun
import com.ashstride.app.ui.components.drawLitBeast
import com.ashstride.app.ui.components.drawShaderStar
import com.ashstride.app.ui.components.drawShed
import com.ashstride.app.ui.components.drawStar
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.components.starPalette
import com.ashstride.app.ui.theme.Accent
import com.ashstride.app.ui.theme.weigh
import com.ashstride.app.ui.widget.text
import com.ashstride.app.ui.widget.wide
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/** The calendar of one month as it is shared: upright, as large as a story. [star] gives it its light and its colours. */
class MonthCard(val month: YearMonth, byDate: Map<LocalDate, LedgerDay>, today: LocalDate, val star: FlameInfo) {
    val length: Int = month.lengthOfMonth()
    val states: List<StarState> = (1..length).map { month.atDay(it).let { d -> StarChart.stateOf(byDate[d], d, today) } }
    private val walked = (1..length).mapNotNull { byDate[month.atDay(it)] }
    private val byDay = LongArray(length) { byDate[month.atDay(it + 1)]?.steps?.toLong() ?: 0L }
    val steps: Long = walked.sumOf { it.steps.toLong() }
    val km: Double = walked.sumOf { it.distanceKm }
    val kept: Int = states.count { lit(it) }
    val full: Boolean = kept == length
    val gold: Set<Int> = states.indices.filter { states[it] == StarState.MENDED }.mapTo(HashSet()) { it + 1 }

    /** The last day there is something to tell of: the light goes no further. */
    val last: Int = states.indexOfLast { it != StarState.FUTURE && it != StarState.NO_DATA && it != StarState.PENDING } + 1
    val todayAt: Int = if (YearMonth.from(today) == month) today.dayOfMonth else 0

    /** Monday is the first column. */
    val lead: Int = month.atDay(1).dayOfWeek.value - 1
    val rows: Int = (lead + length + 6) / 7
    val tones: Accent.Tones = Accent.tones(starPalette(star.star).base)

    fun walkedOn(day: Int): Long = byDay[day - 1]

    fun keptOn(day: Int): Boolean = day in 1..length && lit(states[day - 1])

    companion object {
        const val W = 1080
        const val H = 1920
        fun lit(s: StarState) = s == StarState.MET || s == StarState.MENDED
    }
}

/** What the painter needs besides the numbers. Programs belong to one thread, so the page, the picture and the film each have their own. */
class MonthInk(val beast: LitBeast?, val star: ShaderPaint?, val display: Typeface?, private val label: Typeface?, val grain: ImageBitmap? = null) {
    private val faces = HashMap<Int, Typeface?>()

    /** The plain font at a weight. It is made once: there are fifty of these texts in every frame. */
    fun label(weight: Int): Typeface? = faces.getOrPut(weight) { Paint().apply { typeface = label; weigh(weight) }.typeface }
}

/**
 * The film of a month, in one take. The star fills the picture; the camera sinks until the calendar lies below it, a light runs over the
 * days and lights them one by one; then the star gathers itself into the light that draws the animal of the month. The picture that is saved
 * is the last moment of it. All times are in seconds.
 */
class MonthFilm(val card: MonthCard) {
    private val run = LightRun(Constellations.forMonth(card.month.monthValue), card.length)
    private val firstStar = BeastPlace(run.beast, MID, 620f).of(run.stars.first())

    /** The light needs a moment for a few days and not too long for many. */
    private val walk = 1.3f + 2.3f * card.last / 31f
    private val lights = SETTLES + 0.15f
    private val done = lights + walk
    private val rises = done + 0.75f
    private val closes = rises + 2.0f
    val seconds: Float = closes + 4.0f

    /** From here on everything stands where it is on the picture. */
    val rests: Float = seconds

    private val rowHigh = minOf(92f, 456f / card.rows)
    private val gridHigh = rowHigh * card.rows

    /** Draws the moment [t]. With [still] nothing is left that only means something while it moves. */
    fun DrawScope.drawMonth(ink: MonthInk, t: Float, still: Boolean = false) {
        val k = size.width / MonthCard.W
        val all = drawContext.size
        scale(k, k, Offset.Zero) {
            drawContext.size = Size(MonthCard.W.toFloat(), MonthCard.H.toFloat())
            paint(ink, t, still)
            drawContext.size = all
        }
    }

    private fun part(t: Float, from: Float, to: Float) = ((t - from) / (to - from)).coerceIn(0f, 1f)

    private fun DrawScope.paint(ink: MonthInk, t: Float, still: Boolean) {
        val tones = card.tones
        val pale = lerp(Color(0xFFC6CADB), tones.hot, 0.20f)
        val dim = lerp(Color(0xFF7C8198), tones.hot, 0.10f)
        val sink = easeInOut(part(t, SINKS, SETTLES))
        val stand = smooth(part(t, done - 0.15f, done + 1.35f))
        val gather = part(t, done + 0.05f, rises)

        // It opens so close that the star runs out of the picture, and draws back.
        val near = mix(2150f, 1010f, smooth(part(t, -0.35f, 1.75f))) + 22f * t

        // How far the camera has gone down, for what lies behind.
        val drift = 520f * sink - 90f * stand + 10f * t
        val starAt = Offset(mix(540f, firstStar.x, easeIn(gather)), mix(mix(800f, 500f, sink), firstStar.y, easeIn(gather)))
        val u = part(t, SINKS, SETTLES)
        sky(tones, t, drift, 520f * 6f * u * (1f - u) / (SETTLES - SINKS), if (gather < 1f) starAt else MID, stand, still)

        if (gather < 1f) star(ink, t, starAt, mix(mix(near, 640f, sink), 60f, easeIn(gather)), 1f - easeIn(part(gather, 0.72f, 1f)))
        plane(ink, t, stand, sink, pale, dim)
        if (t > done) animal(ink, t, tones, still)

        opening(ink, t, pale)
        counting(ink, t, stand, pale)
        ending(ink, t, tones, pale, still)

        // The edges fall off a little, as through a lens.
        drawRect(Glow.radial(0.62f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.34f), center = Offset(540f, 900f), radius = 1280f))
        if (t < 0.7f) drawRect(Color(0xFF020308).copy(alpha = 0.35f * (1f - part(t, 0f, 0.7f))))
        if (!still) ink.grain?.let { grain(it, t) }
    }


    // ---- Behind everything -------------------------------------------------------------------------------------

    private fun DrawScope.sky(tones: Accent.Tones, t: Float, drift: Float, speed: Float, light: Offset, stand: Float, still: Boolean) {
        drawRect(NIGHT)
        drawRect(Glow.radial(0f to lerp(NIGHT, tones.tint, 0.85f), 0.5f to lerp(NIGHT, tones.tint, 0.38f), 1f to NIGHT, center = light, radius = 1150f))
        // Three veils of gas that hardly move, each at its own depth.
        for (i in 0..2) {
            val at = Offset(540f + (i - 1) * 420f + 26f * sin(t * 0.12f + i * 2f), 420f + 560f * i - drift * (0.12f + 0.06f * i))
            drawCircle(Glow.radial(listOf(lerp(tones.deep, tones.mid, 0.25f * i).copy(alpha = 0.10f), Color.Transparent), at, 620f), 620f, at)
        }
        for (i in 0 until 240) {
            val near = chance(i, 41)
            val y = (chance(i, 42) * 2060f - drift * (0.10f + 0.55f * near * near) + 4120f) % 2060f - 70f
            val x = chance(i, 43) * 1080f
            val beat = if (still) 1f else 0.72f + 0.28f * sin(t * (0.8f + 1.6f * chance(i, 44)) + i)
            val r = 0.7f + 2.0f * near * near
            // None of them where the words and the days will be read.
            val clear = 1f - 0.92f * maxOf(stand, part(drift, 60f, 520f)) * part(y, 860f, 940f) * (1f - part(y, 1700f, 1770f))
            val light0 = Color.White.copy(alpha = (0.12f + 0.55f * chance(i, 45)) * beat * clear)
            // While the camera sinks they draw a line, as on a film that is exposed for a moment.
            val trail = speed * (0.10f + 0.55f * near * near) / 30f * 1.6f
            if (trail > 2f) drawLine(light0.copy(alpha = light0.alpha * 0.8f), Offset(x, y - trail / 2f), Offset(x, y + trail / 2f), 2f * r, StrokeCap.Round) else drawCircle(light0, r, Offset(x, y))
            if (i % 41 == 0) drawPath(sparklePath(x, y, 13f * beat, 1.7f), Color.White.copy(alpha = 0.55f * beat * clear))
        }
    }

    private fun DrawScope.star(ink: MonthInk, t: Float, at: Offset, side: Float, there: Float) {
        // It swells a little with every day that is lit.
        val fed = if (t > lights && t < done + 0.3f) 0.012f * sin(t * 9f) + 0.05f * part(t, lights, done) else 0.05f * part(t, lights, done)
        val s = side * (1f + fed)
        val glow = s * 0.95f
        drawCircle(Glow.radial(listOf(card.tones.mid.copy(alpha = 0.26f * there), Color.Transparent), at, glow), glow, at)
        inset(at.x - s / 2f, at.y - s / 2f, size.width - at.x - s / 2f, size.height - at.y - s / 2f) {
            if (ink.star != null) drawShaderStar(ink.star, card.star, 7f + t) else inset(size.width * 0.17f) { drawStar(card.star, 0.5f + 0.1f * sin(t), 0.4f, 0.8f, 0.3f, 0.2f, false) }
        }
    }

    // ---- The calendar -----------------------------------------------------------------------------------------

    private val cell = GRID / 7f
    private fun column(day: Int) = (card.lead + day - 1) % 7
    private fun row(day: Int) = (card.lead + day - 1) / 7
    private fun middle(day: Int) = Offset(LEFT + cell * (column(day) + 0.5f), TOP + rowHigh * (row(day) + 0.5f))

    /** How many days the light has passed at [t], with the part of the one it is on. */
    private fun passed(t: Float): Float { val x = part(t, lights, done); return card.last * (0.35f * x + 0.65f * easeInOut(x)) }

    /**
     * The calendar lies tilted in space while the light runs over it, the days that are done moving away to the star, and stands up when it is
     * full. [stand] 1 is upright and exactly where it belongs on the picture.
     */
    private fun DrawScope.plane(ink: MonthInk, t: Float, stand: Float, sink: Float, pale: Color, dim: Color) {
        val come = part(t, SINKS + 0.25f, SETTLES)
        if (come <= 0f) return
        val on = passed(t)
        val follow = TOP + rowHigh * ((card.lead + on) / 7f).coerceIn(0.4f, card.rows - 0.4f)
        val tilt = mix(mix(1.30f, 0.70f, easeOut(come)), 0f, stand)
        // The day the light is on stays at one height of the picture, and the calendar turns round that line.
        val pivot = mix(follow, TOP + gridHigh / 2f, stand)
        val height = mix(mix(2050f, 1185f, easeOut(come)), pivot, stand)
        val zoom = mix(1.12f, 1f, stand)
        val show = easeOut(come)
        val c = drawContext.canvas
        c.save()
        c.concat(leaning(tilt, pivot, height, zoom))
        calendar(ink, t, on, stand, pale, dim) { y ->
            // What is near the light is clear, what is far from it fades away, and so does what would lie under the number below.
            val low = 1f - part(seen(Offset(540f, y), tilt, pivot, height, zoom).y, 1370f, 1470f)
            show * (if (stand >= 1f) 1f else mix((1f - abs(y - pivot) / 420f).coerceIn(0.10f, 1f) * low, 1f, stand))
        }
        c.restore()
        // Each day sends a spark up to the star that lit it.
        if (t < done + 0.9f) for (d in 1..card.last) if (card.keptOn(d)) {
            val u = (t - whenLit(d)) / 0.85f
            if (u <= 0f || u >= 1f) continue
            val m = middle(d)
            val from = seen(m, tilt, pivot, height, zoom)
            val to = Offset(540f, 500f)
            val bend = Offset((from.x - 540f) * 0.9f, -60f)
            val e = easeIn(u) * 0.55f + 0.45f * u
            fun spot(v: Float) = Offset(from.x + (to.x - from.x) * v + bend.x * sin(PI.toFloat() * v) * 0.55f, from.y + (to.y - from.y) * v + bend.y * sin(PI.toFloat() * v))
            val hue = if (d in card.gold) GOLD else card.tones.hot
            for (j in 0 until 7) { val v = e - 0.022f * j; if (v > 0f) drawLine(hue.copy(alpha = (1f - j / 7f) * 0.6f * (1f - u)), spot(v), spot((v - 0.022f).coerceAtLeast(0f)), 4.5f * (1f - j / 8f), StrokeCap.Round) }
            val o = spot(e)
            drawCircle(Glow.radial(listOf(hue.copy(alpha = 0.75f * (1f - u)), Color.Transparent), o, 26f), 26f, o)
            drawCircle(Color.White.copy(alpha = 1f - u), 3.6f, o)
        }
    }

    /** When the light reaches day [d]. */
    private val litAt = FloatArray(card.length + 1).also { a ->
        var d = 1
        val fine = 600
        for (i in 0..fine) { val t = lights + walk * i / fine; while (d <= card.last && passed(t) >= d - 0.5f) a[d++] = t }
    }
    private fun whenLit(d: Int) = litAt[d]

    private fun DrawScope.calendar(ink: MonthInk, t: Float, on: Float, stand: Float, pale: Color, dim: Color, near: (Float) -> Float) {
        val tones = card.tones
        for (w in DayOfWeek.values()) {
            val x = LEFT + cell * (w.value - 0.5f)
            text(w.getDisplayName(TextStyle.SHORT, Locale.getDefault()), x, TOP - 16f, 27f, dim.copy(alpha = near(TOP)), ink.label(500), 0, Paint.Align.CENTER, cell - 8f)
        }
        val high = minOf(rowHigh * 0.74f, 64f)
        for (r in 0 until card.rows) {
            val y = TOP + rowHigh * (r + 0.5f)
            val strong = near(y)
            var c = 0
            while (c < 7) {
                val first = r * 7 + c - card.lead + 1
                if (!card.keptOn(first)) { c++; continue }
                var end = c
                while (end < 6 && card.keptOn(r * 7 + end + 1 - card.lead + 1)) end++
                // A run of kept days is one band, and it grows with the light.
                val count = end - c + 1
                val filled = (on - (first - 1)).coerceIn(0f, count.toFloat())
                if (filled > 0f) {
                    val x0 = LEFT + cell * c + 7f
                    val whole = cell * count - 14f
                    val w = (cell * filled - 7f).coerceIn(high.coerceAtMost(whole), whole)
                    val inside = (0 until count).map { i -> (cell * (i + 0.5f) - 7f) / whole to if (first + i in card.gold) GOLD else tones.hot }.toTypedArray()
                    fun paintOf(a: Float) = if (count == 1) Brush.linearGradient(listOf(inside[0].second.copy(alpha = a), inside[0].second.copy(alpha = a)))
                        else Brush.horizontalGradient(*inside.map { it.first to it.second.copy(alpha = a) }.toTypedArray(), startX = x0, endX = x0 + whole)
                    val at = Offset(x0, y - high / 2f)
                    val round = CornerRadius(high / 2f)
                    val soon = (filled * 2f).coerceAtMost(1f) * strong
                    drawRoundRect(paintOf(0.23f * soon), at, Size(w, high), round)
                    drawRoundRect(paintOf(0.42f * soon), at, Size(w, high), round, style = Stroke(1.6f))
                }
                c = end + 1
            }
        }
        for (d in 1..card.length) {
            val m = middle(d)
            val a = near(m.y)
            val s = card.states[d - 1]
            val since = if (d <= card.last && card.keptOn(d)) t - whenLit(d) else -1f
            val lit = if (since >= 0f) (since / 0.18f).coerceAtMost(1f) else 0f
            val gold = d in card.gold
            if (since in 0f..0.9f) {
                val u = 1f - since / 0.9f
                val g = rowHigh * (0.75f + 0.55f * (1f - u))
                drawCircle(Glow.radial(listOf(Color.White.copy(alpha = 0.55f * u * u * a), (if (gold) GOLD else tones.hot).copy(alpha = 0.38f * u * u * a), Color.Transparent), m, g), g, m)
            }
            // Today is marked only while it is open: once it is kept it is a day like the others.
            if (d == card.todayAt && !card.keptOn(d)) drawCircle(tones.hot.copy(alpha = 0.9f * a), high * 0.60f, m, style = Stroke(2.4f))
            val rest = when (s) { StarState.FUTURE, StarState.NO_DATA -> dim.copy(alpha = 0.42f); StarState.PENDING -> pale; else -> dim }
            val shown = lerp(rest, if (gold) GOLD else Color.White, lit)
            text("$d", m.x, m.y + 14f, 39f, shown.copy(alpha = shown.alpha * a), ink.label(if (lit > 0.5f) 600 else 400), 0, Paint.Align.CENTER, cell)
        }
        // The light itself. It goes out at the end of a week and comes in again at the beginning of the next.
        if (on > 0f && on < card.last) {
            val place = card.lead + on
            val r = (place / 7f).toInt()
            val x = place - 7f * r
            val seam = (minOf(x, 7f - x) / 0.35f).coerceIn(0f, 1f)
            val low = if (card.keptOn(on.toInt() + 1)) 1f else 0.35f
            val o = Offset(LEFT + cell * x, TOP + rowHigh * (r + 0.5f))
            val power = seam * low * near(o.y)
            drawCircle(Glow.radial(0f to Color.White.copy(alpha = power), 0.12f to Color.White.copy(alpha = 0.8f * power), 0.34f to tones.hot.copy(alpha = 0.34f * power), 1f to Color.Transparent, center = o, radius = 105f), 105f, o)
            val from = maxOf(LEFT + 6f + (if (r == 0) cell * card.lead else 0f), o.x - 230f)
            if (o.x > from + 2f) drawLine(Brush.horizontalGradient(listOf(Color.Transparent, tones.hot.copy(alpha = 0.5f * power), Color.White.copy(alpha = 0.95f * power)), from, o.x), Offset(from, o.y), o, 5f, StrokeCap.Round)
        }
    }

    // ---- The animal -------------------------------------------------------------------------------------------

    private fun DrawScope.animal(ink: MonthInk, t: Float, tones: Accent.Tones, still: Boolean) {
        val come = easeOut(part(t, done + 0.2f, rises + 0.5f))
        val x = part(t, rises, closes).let { 0.4f * it + 0.6f * easeInOut(it) }
        val blow = part(t, closes, closes + 1.1f)
        val flood = if (card.full) easeInOut(part(t, closes - 0.04f, closes + 1.4f)) else 0f
        val push = 0.93f + 0.07f * easeInOut(part(t, done, closes)) + (if (card.full) 0.045f * sin(blow * PI.toFloat()) * (1f - 0.4f * blow) else 0f) + (if (still) 0f else 0.006f * sin((t - closes) * 1.2f) * part(t, closes, closes + 1f))
        val at = BeastPlace(run.beast, MID, 620f * push)
        val unit = 1.75f
        val share = card.kept / card.length.toFloat()
        ink.beast?.let {
            val sheen = if (still || !card.full) -1f else (part(t, closes + 1.5f, closes + 3.1f)).let { u -> if (u <= 0f || u >= 1f) -1f else 1.7f * u - 0.15f }
            val light = part(t, rises + 0.4f, closes + 0.6f)
            // A month with gaps is there as brightly as it was kept.
            val g = if (card.full) 0.16f * come else (0.14f + 0.56f * share * light) * come
            if (!card.full) drawCircle(Glow.radial(listOf(tones.mid.copy(alpha = 0.26f * share * light), Color.Transparent), MID, 430f), 430f, MID)
            drawLitBeast(it, at.middle, at.side, tones, t, flood, run.stars.last(), ghost = g, sheen = sheen, glow = 0.80f)
        }
        val quiet = 1f - (if (card.full) 0.86f else 0.10f) * easeOut(part(t, closes + 0.3f, closes + 1.7f))
        if (card.full) {
            drawLightRun(run, x, tones, unit, card.gold, quiet, if (still) 1f else t, dust = 110, place = at::of)
            drawShed(run, part(t, closes, closes + 2.2f), tones, unit, 210, at::of)
            drawShock(at.of(run.stars.last()), 900f, tones.hot, part(t, closes, closes + 1.4f))
        } else gaps(t, x, tones, unit, quiet, still, at)
    }

    /** The outline of a month that has gaps: from each kept day to the next, as on the chart in the app. */
    private fun DrawScope.gaps(t: Float, x: Float, tones: Accent.Tones, unit: Float, fade: Float, still: Boolean, at: BeastPlace) {
        val end = card.length - 1f
        val reach = x * (card.last - 1).coerceAtLeast(0) / end
        for (d in 1 until card.last) {
            if (!card.keptOn(d) || !card.keptOn(d + 1)) continue
            val a = (d - 1) / end
            val b = minOf(d / end, reach)
            if (b <= a) continue
            val hue = if (d in card.gold || d + 1 in card.gold) GOLD else tones.hot
            val p = run.path(a, b, at::of)
            drawPath(p, hue.copy(alpha = 0.18f * fade), style = Stroke(8f * unit, cap = StrokeCap.Round))
            drawPath(p, hue.copy(alpha = 0.60f * fade), style = Stroke(2.6f * unit, cap = StrokeCap.Round))
            drawPath(p, Color.White.copy(alpha = 0.92f * fade), style = Stroke(1.2f * unit, cap = StrokeCap.Round))
        }
        for (d in 1..card.length) {
            val o = at.of(run.stars[d - 1])
            val u = (d - 1) / end
            if (x <= 0f || u > reach + 0.0005f || !card.keptOn(d)) { drawCircle(tones.hot.copy(alpha = 0.30f), 1.5f * unit, o); continue }
            val hue = if (d in card.gold) GOLD else tones.hot
            val flash = 1f - ((reach - u) / 0.07f + (if (x >= 1f) part(t, closes, closes + 0.5f) else 0f)).coerceIn(0f, 1f)
            val beat = if (still) 1f else 0.84f + 0.16f * sin(t * 2.1f + d * 1.9f)
            val g = unit * (11f + 13f * flash) * beat
            drawCircle(Glow.radial(listOf(hue.copy(alpha = 0.60f * fade), Color.Transparent), o, g), g, o)
            drawCircle(if (d in card.gold) lerp(Color.White, GOLD, 0.55f) else Color.White, unit * (2.6f + 3f * flash), o)
        }
        if (x > 0f && x < 1f) {
            val o = at.of(run.at(reach))
            drawCircle(Glow.radial(0f to Color.White, 0.14f to Color.White.copy(alpha = 0.85f), 0.34f to tones.hot.copy(alpha = 0.38f), 1f to Color.Transparent, center = o, radius = 54f), 54f, o)
            drawPath(sparklePath(o.x, o.y, 30f, 3.4f), Color.White)
        }
        drawShock(at.of(run.at(reach)), 420f, tones.hot, part(t, closes, closes + 1.1f))
    }

    // ---- The words --------------------------------------------------------------------------------------------

    val name: String = card.month.month.getDisplayName(TextStyle.FULL_STANDALONE, Locale.getDefault()).replaceFirstChar { it.titlecase(Locale.getDefault()) }

    /** The name of the month under its star, letter by letter, and gone again before the camera sinks. */
    private fun DrawScope.opening(ink: MonthInk, t: Float, pale: Color) {
        val leave = easeIn(part(t, SINKS - 0.15f, SINKS + 0.65f))
        if (leave >= 1f) return
        val px = 148f * minOf(1f, 900f / wide(name, 148f, ink.display, 0))
        val x = 540f - wide(name, px, ink.display, 0) / 2f
        name.forEachIndexed { i, ch ->
            val a = easeOut(part(t, 0.40f + 0.07f * i, 1.25f + 0.07f * i))
            val whole = wide(name.substring(0, i + 1), px, ink.display, 0)
            val before = wide(name.substring(0, i), px, ink.display, 0)
            val glow = a * (1f - part(t, 1.0f + 0.07f * i, 1.9f + 0.07f * i))
            val at = Offset(x + before, 1440f + 46f * (1f - a) - 130f * leave)
            if (glow > 0f) { val o = Offset(at.x + (whole - before) / 2f, at.y - px * 0.34f); drawCircle(Glow.radial(listOf(card.tones.hot.copy(alpha = 0.36f * glow), Color.Transparent), o, px * 0.8f), px * 0.8f, o) }
            if (a > 0f) text(ch.toString(), at.x, at.y, px, Color.White.copy(alpha = a * (1f - leave)), ink.display, 0, Paint.Align.LEFT, 2000f)
        }
        val b = easeOut(part(t, 1.0f, 1.8f)) * (1f - leave)
        if (b > 0f) spaced("${card.month.year}", 540f, 1520f - 130f * leave, 40f, 12f, pale.copy(alpha = b), ink.label(500))
    }

    /** The steps of the month, large while the light runs and adds day after day, and then in their place among the figures. */
    private fun DrawScope.counting(ink: MonthInk, t: Float, stand: Float, pale: Color) {
        val a = easeOut(part(t, lights + 0.05f, lights + 0.45f))
        if (a <= 0f) return
        val on = passed(t)
        val whole = on.toInt().coerceIn(0, card.last)
        val steps = if (whole >= card.last) card.steps else adding[whole] + ((adding[whole + 1] - adding[whole]) * (on - whole)).toLong()
        val y = mix(1625f, FIGURES, stand) + 30f * (1f - a)
        val px = mix(168f, 74f, stand)
        text(Fmt.n(steps), 540f, y, px, card.tones.hot.copy(alpha = a), ink.display, 0, Paint.Align.CENTER, mix(960f, 330f, stand))
        text("steps", 540f, y + mix(66f, 46f, stand), mix(42f, 31f, stand), pale.copy(alpha = a), ink.label(400), 0, Paint.Align.CENTER, 330f)
    }

    /** The steps up to and with each day. */
    private val adding = LongArray(card.length + 1).also { a -> for (d in 1..card.length) a[d] = a[d - 1] + card.walkedOn(d) }

    private fun DrawScope.ending(ink: MonthInk, t: Float, tones: Accent.Tones, pale: Color, still: Boolean) {
        val a = easeOut(part(t, done + 0.9f, done + 1.8f))
        if (a <= 0f) return
        text(name, 540f, 950f + 24f * (1f - a), 104f, Color.White.copy(alpha = a), ink.display, 0, Paint.Align.CENTER, 900f)
        val under = "${card.month.year}" + if (card.full) "  ·  fully lit" else ""
        text(under, 540f, 1014f + 24f * (1f - a), 33f, (if (card.full) lerp(pale, tones.hot, 0.6f * part(t, closes, closes + 0.8f)) else pale).copy(alpha = a), ink.label(500), 0, Paint.Align.CENTER, 900f)

        val figures = listOf(card.kept.toLong() to (if (card.kept == 1) "day kept" else "days kept"), null, card.km.toLong() to "kilometres")
        figures.forEachIndexed { i, f ->
            val from = closes - 1.1f + 0.15f * i
            val b = easeOut(part(t, from, from + 0.7f))
            if (f == null || b <= 0f) return@forEachIndexed
            val counted = if (still) 1.0 else easeOut(part(t, from, from + 1.4f)).toDouble()
            val x = 220f + 320f * i
            text(Fmt.n(Math.round(f.first * counted)), x, FIGURES + 22f * (1f - b), 74f, tones.hot.copy(alpha = b), ink.display, 0, Paint.Align.CENTER, 300f)
            text(f.second, x, FIGURES + 46f + 22f * (1f - b), 31f, pale.copy(alpha = b), ink.label(400), 0, Paint.Align.CENTER, 300f)
        }
        val sign = t - closes - 0.2f
        if (sign > 0f) {
            val line = GlyphLine.of("Astride", ink.display, 50f)
            translate(540f - line.width / 2f, 1830f) { drawAstride(line, 50f, if (still) 6f else sign, tones = tones) }
        }
    }

    /** A line with room between its letters. */
    private fun DrawScope.spaced(s: String, x: Float, y: Float, px: Float, gap: Float, color: Color, face: Typeface?) {
        val w = s.map { wide(it.toString(), px, face, 0) }
        var at = x - (w.sum() + gap * (s.length - 1)) / 2f
        s.forEachIndexed { i, ch -> text(ch.toString(), at, y, px, color, face, 0, Paint.Align.LEFT, 2000f); at += w[i] + gap }
    }

    /** A breath of grain, new in every frame. It also keeps a video from drawing steps into the dark of the sky. */
    private fun DrawScope.grain(tile: ImageBitmap, t: Float) {
        val n = (t * 30f + 0.5f).toInt()
        val dx = -(chance(n, 51) * tile.width).toInt()
        val dy = -(chance(n, 52) * tile.height).toInt()
        var y = dy
        while (y < size.height) { var x = dx; while (x < size.width) { drawImage(tile, Offset(x.toFloat(), y.toFloat())); x += tile.width }; y += tile.height }
    }

    companion object {
        /** The camera begins to go down, and has arrived over the calendar. */
        private const val SINKS = 2.35f
        private const val SETTLES = 3.75f

        private val NIGHT = Color(0xFF06070F)
        private val GOLD = Color(0xFFFFD27A)
        /** Where the animal stands. */
        private val MID = Offset(540f, 560f)
        private const val LEFT = 70f
        private const val GRID = 940f
        private const val TOP = 1110f
        private const val FIGURES = 1652f
        /** How far the eye is from the calendar: the smaller, the steeper it runs away. */
        private const val EYE = 1150f

        private fun mix(a: Float, b: Float, x: Float) = a + (b - a) * x
        private fun smooth(x: Float) = x * x * x * (x * (x * 6f - 15f) + 10f)

        /** Where a point of the calendar is seen when that leans back by [tilt] round the line [pivot], which is seen at [height]. */
        internal fun seen(p: Offset, tilt: Float, pivot: Float, height: Float, zoom: Float): Offset {
            val y = p.y - pivot
            val s = zoom * EYE / (EYE - y * sin(tilt)).coerceAtLeast(EYE * 0.25f)
            return Offset(540f + (p.x - 540f) * s, height + y * cos(tilt) * s)
        }

        /** The same as a matrix for the canvas. */
        internal fun leaning(tilt: Float, pivot: Float, height: Float, zoom: Float): Matrix {
            // w = 1 - (y - pivot) * sin / EYE; x and y are divided by it.
            val g = -sin(tilt) / EYE
            val w0 = 1f - pivot * g
            val m = Matrix()
            m.values.fill(0f)
            m[0, 0] = zoom
            m[1, 0] = 540f * g; m[1, 1] = zoom * cos(tilt) + height * g; m[1, 3] = g
            m[2, 2] = 1f
            m[3, 0] = 540f * w0 - 540f * zoom; m[3, 1] = height * w0 - pivot * zoom * cos(tilt); m[3, 3] = w0
            return m
        }

        const val GRAIN = 192

        /** The colours of a tile of fine noise, [GRAIN] points wide and high. */
        fun grain(): IntArray {
            val random = Random(7)
            return IntArray(GRAIN * GRAIN) { val v = random.nextGaussian(); ((abs(v) * 7.5).toInt().coerceAtMost(26) shl 24) or if (v > 0) 0xFFFFFF else 0 }
        }
    }
}
