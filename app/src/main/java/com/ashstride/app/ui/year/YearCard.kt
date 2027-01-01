package com.ashstride.app.ui.year

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.ashstride.app.domain.RecapMonth
import com.ashstride.app.domain.Words
import com.ashstride.app.domain.YearRecap
import com.ashstride.app.domain.YearRecapEngine
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.components.Glow
import com.ashstride.app.ui.components.GlyphLine
import com.ashstride.app.ui.components.STAR_NAMES
import com.ashstride.app.ui.components.drawAstride
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.components.starPalette
import com.ashstride.app.ui.theme.Accent
import com.ashstride.app.ui.widget.WidgetFacts
import com.ashstride.app.ui.components.starPreviewInfo
import com.ashstride.app.domain.Story
import com.ashstride.app.ui.widget.text
import java.time.Month
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/** The picture of the year [recap] tells of, for somebody called [name]. */
fun yearCard(recap: YearRecap, name: String, story: Story) =
    YearCard(recap, name.trim(), story.waypoints[recap.farthest].name, WidgetFacts(1, 1, recap.endStreak, starPreviewInfo(recap.star)))

/** A year on one upright picture: what the story ends with and what is saved. [farthest] is the furthest place that was reached. */
class YearCard(val recap: YearRecap, val name: String, val farthest: String, val star: WidgetFacts) {
    /** The picture has the colours of its own star, whichever one the app wears just now. */
    val tones: Accent.Tones = Accent.tones(starPalette(recap.star).base)

    companion object {
        const val W = 1080
        const val H = 1920
    }
}

/** Draws as if this were the card at the size it is designed in. */
internal fun DrawScope.onYearCard(draw: DrawScope.() -> Unit) {
    val k = size.width / YearCard.W
    val all = drawContext.size
    scale(k, k, Offset.Zero) {
        drawContext.size = Size(YearCard.W.toFloat(), YearCard.H.toFloat())
        draw()
        drawContext.size = all
    }
}

/** The card without its wheel: the sky, the words, the names of the months, and the [star] unless that is drawn alive on top. */
fun DrawScope.drawYearCard(card: YearCard, star: ImageBitmap?, display: Typeface?, label: Typeface?) = onYearCard { paint(card, star, display, label) }

private fun DrawScope.paint(card: YearCard, star: ImageBitmap?, display: Typeface?, label: Typeface?) {
    drawYearGround(card)
    drawYearStars(card)
    drawYearCircle(card)
    if (star != null) drawImage(star, dstOffset = IntOffset(YearWheel.STAR.left.toInt(), YearWheel.STAR.top.toInt()), dstSize = IntSize(YearWheel.STAR.width.toInt(), YearWheel.STAR.height.toInt()), filterQuality = FilterQuality.High)
    for (m in card.recap.months) drawYearMonth(card, m, label)
    drawYearWords(card, display, label)
}

private val NIGHT = Color(0xFF06070F)

private fun pale(card: YearCard) = lerp(Color(0xFFC6CADB), card.tones.hot, 0.20f)

// The parts of the card. The film of the year brings them in one after the other: [a] and [show] are how much of each is there.

internal fun DrawScope.drawYearGround(card: YearCard) {
    drawRect(NIGHT)
    drawRect(Glow.radial(0f to card.tones.tint, 0.55f to lerp(NIGHT, card.tones.tint, 0.45f), 1f to NIGHT, center = YearWheel.MID, radius = 1150f))
}

internal fun DrawScope.drawYearStars(card: YearCard, a: Float = 1f) {
    if (a <= 0f) return
    val rnd = java.util.Random(card.recap.year.toLong())
    repeat(210) { drawCircle(Color.White.copy(alpha = (0.10f + 0.5f * rnd.nextFloat()) * a), 0.8f + 1.9f * rnd.nextFloat() * rnd.nextFloat(), Offset(rnd.nextFloat() * size.width, rnd.nextFloat() * size.height)) }
}

/** The year as a wheel: each month's animal shines as brightly as the month was kept. The star of the last day stands in the middle. */
internal fun DrawScope.drawYearCircle(card: YearCard, a: Float = 1f) = drawCircle(card.tones.hot.copy(alpha = 0.22f * a), YearWheel.RADIUS, YearWheel.MID, style = Stroke(2f))

/** The dark behind the animal of [m] and its name. */
internal fun DrawScope.drawYearMonth(card: YearCard, m: RecapMonth, label: Typeface?, a: Float = 1f) {
    if (a <= 0f) return
    val at = YearWheel.at(m.month)
    drawCircle(Glow.radial(listOf(NIGHT.copy(alpha = 0.9f * a), Color.Transparent), at, 92f), 92f, at)
    val name = YearWheel.nameAt(m.month)
    val color = if (m.full) card.tones.hot else if (m.days > 0) pale(card) else lerp(Color(0xFF7C8198), card.tones.hot, 0.10f)
    text(Month.of(m.month).getDisplayName(TextStyle.SHORT, Locale.getDefault()), name.x, name.y, 24f, color.copy(alpha = a), label, if (m.full) 600 else 400, Paint.Align.CENTER, 120f)
}

/** What [drawYearWords] brings in, in the order in which it is read. */
internal enum class YearPart { TITLE, STEPS, AVERAGE, FIRST, SECOND, THIRD, BEST, FAR, NAME }

/** Everything that is written. [steps] runs up to the steps of the year, [counted] does the same for the figures, and [sign] is how long the name of the app has been there. */
internal fun DrawScope.drawYearWords(
    card: YearCard, display: Typeface?, label: Typeface?, steps: Long = card.recap.steps, counted: (YearPart) -> Float = { 1f }, sign: Float = 6f, show: (YearPart) -> Float = { 1f },
) {
    val r = card.recap
    val pale = pale(card)
    // What comes in rises a little into its place.
    fun line(part: YearPart, s: String, y: Float, px: Float, color: Color, face: Typeface?, weight: Int = 0, x: Float = 540f, room: Float = 940f, align: Paint.Align = Paint.Align.CENTER) {
        val a = show(part)
        if (a > 0f) text(s, x, y + 24f * (1f - a), px, color.copy(alpha = color.alpha * a), face, weight, align, room)
    }
    fun rule(part: YearPart, y: Float) { val a = show(part); if (a > 0f) drawLine(Color.White.copy(alpha = 0.16f * a), Offset(540f - 450f * a, y), Offset(540f + 450f * a, y), 2f) }

    if (card.name.isNotEmpty()) line(YearPart.TITLE, card.name, 118f, 40f, pale, label, 500)
    line(YearPart.TITLE, "My ${r.year}", titleY(card), 104f, Color.White, display)
    line(YearPart.STEPS, Fmt.n(steps), 1420f, 148f, Color.White, display)
    line(YearPart.AVERAGE, "steps, ${Fmt.n(r.average)} a day", 1474f, 38f, pale, label, 400)
    rule(YearPart.FIRST, 1524f)
    val figures = listOf(Triple(YearPart.FIRST, r.km.toLong(), "kilometres"), Triple(YearPart.SECOND, r.goalsMet.toLong(), "goals met"), Triple(YearPart.THIRD, r.longestStreak.toLong(), "days in a row"))
    figures.forEachIndexed { i, (part, n, what) ->
        val x = counted(part)
        line(part, Fmt.n(if (x >= 1f) n else (n * x.toDouble()).toLong()), 1612f, 72f, card.tones.hot, display, x = 230f + 310f * i, room = 290f)
        line(part, what, 1658f, 32f, pale, label, 400, x = 230f + 310f * i, room = 290f)
    }
    rule(YearPart.BEST, 1704f)
    val best = "Best day: ${DateTimeFormatter.ofPattern("d MMMM", Locale.getDefault()).format(r.best.date)}, ${Fmt.n(r.best.steps)} steps"
    line(YearPart.BEST, best, 1764f, 34f, Color.White, label, 500, x = 90f, room = 900f, align = Paint.Align.LEFT)
    line(YearPart.FAR, "As far as ${card.farthest}", 1816f, 34f, pale, label, 400, x = 90f, room = 680f, align = Paint.Align.LEFT)
    if (show(YearPart.NAME) > 0f) {
        val name = GlyphLine.of("Astride", display, 46f)
        translate(990f - name.width, 1862f) { drawAstride(name, 46f, sign, tones = card.tones) }
    }
}

/** The line the title stands on. */
internal fun titleY(card: YearCard): Float = if (card.name.isNotEmpty()) 226f else 200f

/** The words of the story, page by page. Kept together so that they can be read, and tested, as one text. */
class YearWords(r: YearRecap, card: YearCard) {
    val began = if (r.days >= 365) "Every single day of it is here." else "${Words.count(r.days, "day")} of walking."
    val kept = when (r.full.size) { 0 -> "${Words.count(r.goalsMet, "goal")} met"; 12 -> "Every month\nfully lit"; else -> "${Words.count(r.full.size, "month")} fully lit" }
    val brightest = (if (r.full.isEmpty()) "" else "${Words.count(r.goalsMet, "goal")} met. ") + r.months.filter { it.days > 0 }.maxWith(compareBy({ it.light }, { it.steps })).let { Month.of(it.month).getDisplayName(TextStyle.FULL, Locale.getDefault()) + " shone brightest." }
    val far = YearRecapEngine.compare(r.km)
    val best = DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault()).format(r.best.date)
    val weekday = r.bestWeekday?.let { it.getDisplayName(TextStyle.FULL, Locale.getDefault()) + " was your day of the week, with ${Fmt.n(r.bestWeekdaySteps)} steps on average." }.orEmpty()
    val places = when (r.places.size) { 0 -> "You are on your way to the next place."; 1 -> "One new place reached."; else -> "${r.places.size} new places reached." }
    val star = if (r.endStreak == 0) "Your longest streak of the year." else if (r.endStreak == r.longestStreak) "Your longest streak, and it is still going: ${STAR_NAMES[r.star]}." else "Your longest streak. Today you stand at ${Words.count(r.endStreak, "day")}: ${STAR_NAMES[r.star]}."
    val farthest = card.farthest
}

/** A few glints round a point, for the pages that celebrate a number. */
internal fun DrawScope.drawGlints(at: Offset, r: Float, color: Color, seconds: Float) {
    for (i in 0 until 9) {
        val a = i * 2.399f + 0.4f
        val far = r * (0.55f + 0.45f * ((i * 0.618f) % 1f))
        val x = 0.5f + 0.5f * sin(seconds * (1.1f + 0.23f * i) + i)
        val p = sparklePath(at.x + far * cos(a), at.y + far * sin(a) * 0.62f, r * (0.05f + 0.06f * x), r * 0.018f)
        drawPath(p, color.copy(alpha = 0.25f + 0.65f * x))
    }
}
