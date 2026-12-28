package com.ashstride.app.ui.profile

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.ashstride.app.domain.BadgeKind
import com.ashstride.app.domain.BadgeRim
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.components.GlyphLine
import com.ashstride.app.ui.components.drawAstride
import com.ashstride.app.ui.components.rimColor
import com.ashstride.app.ui.journey.PlaceFrame
import com.ashstride.app.ui.components.starPalette
import com.ashstride.app.ui.theme.Accent
import com.ashstride.app.ui.theme.weigh
import com.ashstride.app.ui.widget.WidgetFacts
import kotlin.math.roundToInt

/** The three pictures that can be saved, each with the size it is designed in. */
enum class ShareCard(val label: String, val w: Int, val h: Int) {
    SHEET("Sheet", 1536, 864),
    PLACE("Place", 1536, 864),
    STORY("Story", 864, 1536),
}

/** A badge on a card: its picture, its name in a few letters and how it was earned. */
class ShareBadge(val art: String, val rim: BadgeRim, val name: String, val detail: String)

/** A month on a card: the animal of the month and how much of it was lit, 0..1. */
class ShareMonth(val art: String, val lit: Float)

/** What the cards say. The pictures belong to [SharePictures], because they take time to load. */
class ShareFacts(
    val name: String,
    val title: String,
    val rank: String,
    val rankArt: String,
    val level: Int,
    val xp: Long,
    val starName: String,
    val streak: Int,
    val flawless: Int,
    val place: String,
    val placeIndex: Int,
    val places: Int,
    val steps: Long,
    val km: Double,
    val bestDay: Int,
    val bestWeek: Long,
    val goalDays: Int,
    val days: Int,
    val bestFlawless: Int,
    val badges: List<ShareBadge>,
    val months: List<ShareMonth>,
) {
    /** The same with another star on the card. */
    fun on(star: String) = ShareFacts(name, title, rank, rankArt, level, xp, star, streak, flawless, place, placeIndex, places, steps, km, bestDay, bestWeek, goalDays, days, bestFlawless, badges, months)
}

/** The place behind a card, by its number on the road and its name. */
class ShareBackground(val index: Int, val name: String)

/** A card ready to be drawn: what it says, the star with today's walking on its ring, and the place behind it all (null: the night). */
class ShareCardData(val facts: ShareFacts, val star: WidgetFacts, val behind: ShareBackground? = null)

/** The star with its ring ([star], [STAR_W] by [STAR_H] in proportion) and everything that is read from the assets. */
class SharePictures(val star: ImageBitmap?, val place: ImageBitmap?, val rank: ImageBitmap?, val badges: List<ImageBitmap?>, val months: List<ImageBitmap?>)

/** The proportions of the star's picture: the hole and its whole ring fit in it with room to spare. */
const val STAR_W = 660
const val STAR_H = 520

/** What a badge is called on a card, where "5,000,000 lifetime steps" would not fit. How it was earned stands below it. */
fun shareBadgeName(kind: BadgeKind, glyph: String, title: String): String = when (kind) {
    BadgeKind.STREAK -> "$glyph days"
    BadgeKind.STEPS -> "$glyph steps"
    BadgeKind.CHALLENGE, BadgeKind.FEAT -> title
}

/** Draws [card] over the whole canvas, whatever its size. All measures below are in the units the card is designed in. */
fun DrawScope.drawShareCard(card: ShareCard, d: ShareCardData, p: SharePictures, display: Typeface?, label: Typeface?) {
    val f = d.facts
    val k = size.width / card.w
    val whole = drawContext.size
    scale(k, k, Offset.Zero) {
        drawContext.size = Size(card.w.toFloat(), card.h.toFloat())
        val pen = Pen(this, display, label, Accent.tones(starPalette(d.star.flame.star).base))
        when (card) {
            ShareCard.SHEET -> pen.sheet(f, p, d.behind)
            ShareCard.PLACE -> pen.place(f, p, d.behind)
            ShareCard.STORY -> pen.story(f, p, d.behind)
        }
        drawContext.size = whole
    }
}

private val Ink = Color(0xFFF6F3FC)
private val Soft = Color(0xFFBDB6D0)
private val Faint = Color(0xFF8F88A6)

/** The left part of the Place card, which stays open for the picture and the traveller in it. */
private const val OPEN_W = 1000f

/** [star]: the colours of the star on the card, which everything else on it follows. */
private class Pen(val s: DrawScope, val display: Typeface?, val label: Typeface?, val star: Accent.Tones) {
    /** Night with a breath of the star's colour in it. */
    val night = lerp(Color(0xFF07060D), star.tint, 0.12f)
    val glow = lerp(Color(0xFF14102A), star.tint, 0.45f)

    fun write(t: String, x: Float, y: Float, px: Float, color: Color = Ink, serif: Boolean = false, weight: Int = 400, align: Paint.Align = Paint.Align.LEFT, room: Float = 0f) {
        s.drawIntoCanvas { c ->
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.typeface = if (serif) display else label
            if (!serif) p.weigh(weight)
            p.color = color.toArgb()
            p.textAlign = align
            p.textSize = px
            val w = p.measureText(t)
            if (room > 0f && w > room) p.textSize = px * room / w
            c.nativeCanvas.drawText(t, x, y, p)
        }
    }

    fun width(t: String, px: Float, serif: Boolean): Float = Paint(Paint.ANTI_ALIAS_FLAG).run {
        typeface = if (serif) display else label
        textSize = px
        measureText(t)
    }

    /** [t] on as many lines as it needs, at most two, centred on [x]. Gives back the baseline after the last one. */
    fun centred(t: String, x: Float, y: Float, px: Float, room: Float, color: Color = Ink, serif: Boolean = false): Float {
        val words = t.split(" ")
        val cut = (words.size - 1 downTo 1).firstOrNull { width(words.take(it).joinToString(" "), px, serif) <= room } ?: 1
        val lines = if (width(t, px, serif) <= room || words.size < 2) listOf(t) else listOf(words.take(cut).joinToString(" "), words.drop(cut).joinToString(" "))
        lines.forEachIndexed { i, l -> write(l, x, y + i * px * 1.18f, px, color, serif, align = Paint.Align.CENTER, room = room) }
        return y + lines.size * px * 1.18f
    }

    fun picture(b: ImageBitmap?, l: Float, t: Float, w: Float, h: Float = if (b == null) 0f else w * b.height / b.width, alpha: Float = 1f) {
        if (b == null) return
        s.drawImage(
            b, srcSize = IntSize(b.width, b.height), dstOffset = IntOffset(l.roundToInt(), t.roundToInt()),
            dstSize = IntSize(w.roundToInt(), h.roundToInt()), alpha = alpha, filterQuality = FilterQuality.High,
        )
    }

    fun backdrop(cx: Float, cy: Float, r: Float, dust: Int) {
        val w = s.size.width
        val h = s.size.height
        s.drawRect(night)
        s.drawRect(Brush.radialGradient(0f to glow, 0.5f to lerp(night, glow, 0.35f), 1f to night, center = Offset(cx, cy), radius = r))
        val rnd = java.util.Random(11L)
        repeat(dust) { s.drawCircle(Color.White.copy(alpha = 0.10f + 0.45f * rnd.nextFloat()), 0.6f + 1.1f * rnd.nextFloat() * rnd.nextFloat(), Offset(rnd.nextFloat() * w, rnd.nextFloat() * h)) }
    }

    /** A panel with two opposite corners cut off. */
    fun cut(l: Float, t: Float, w: Float, h: Float, c: Float): Path = Path().apply {
        moveTo(l, t); lineTo(l + w - c, t); lineTo(l + w, t + c); lineTo(l + w, t + h); lineTo(l + c, t + h); lineTo(l, t + h - c); close()
    }

    /** The name of the app as it is written everywhere, with the comet at rest. */
    fun signature() {
        val px = s.size.minDimension * 0.040f
        val line = GlyphLine.of("Astride", display, px)
        s.translate(s.size.width - 52f - line.width, s.size.height - 26f) { drawAstride(line, px, 6f, tones = star) }
    }

    fun record(f: ShareFacts): List<Pair<String, String>> = listOf(
        "Total steps" to Fmt.n(f.steps),
        "Distance walked" to "${Fmt.n(Math.round(f.km))} km",
        "Best day" to Fmt.n(f.bestDay),
        "Best 7 days" to Fmt.n(f.bestWeek),
        "Goal days" to "${Fmt.n(f.goalDays)} of ${Fmt.n(f.days)}",
        "Best flawless streak" to daysText(f.bestFlawless),
    )

    fun daysText(n: Int) = Fmt.n(n) + if (n == 1) " day" else " days"

    /** The console sheet: the star and the name on the left, the figures and the badges in two columns on the right. */
    fun sheet(f: ShareFacts, p: SharePictures, behind: ShareBackground?) {
        if (p.place != null && behind != null) {
            scenery(p.place, behind.index)
            // The star needs a dark sky, and the name below it as well.
            s.drawRect(Brush.radialGradient(0f to night.copy(alpha = 0.62f), 0.55f to night.copy(alpha = 0.42f), 1f to night.copy(alpha = 0.18f), center = Offset(378f, 367f), radius = 620f))
            s.drawRect(Brush.verticalGradient(listOf(night.copy(alpha = 0f), night.copy(alpha = 0.88f)), 520f, 864f), Offset(0f, 520f), Size(s.size.width, 344f))
            s.drawRect(Brush.horizontalGradient(listOf(night.copy(alpha = 0f), night.copy(alpha = 0.36f)), 600f, 860f), Offset(600f, 0f), Size(s.size.width - 600f, s.size.height))
        } else backdrop(385f, 340f, 900f, 130)
        write(f.starName, 36f, 250f, 270f, Color.White.copy(alpha = 0.045f), serif = true, room = 720f)
        picture(p.star, -22f, 52f, 800f)
        picture(p.rank, 48f, 36f, 96f)
        write(f.rank, 162f, 80f, 32f, serif = true)
        write("Level ${f.level}", 162f, 108f, 19f, Soft)

        write("${f.starName}, day ${Fmt.n(f.streak)}", 56f, 678f, 29f, star.hot, serif = true, room = 680f)
        write(f.name, 52f, 768f, 104f, serif = true, room = 680f)
        write("${f.title}, now at ${f.place}", 56f, 812f, 21f, Soft, room = 680f)

        write("Record", 806f, 76f, 25f, star.hot, serif = true)
        record(f).forEachIndexed { i, (what, value) ->
            val y = 96f + i * 88f
            if (i % 2 == 0) s.drawRect(Color.White.copy(alpha = 0.055f), Offset(790f, y), Size(330f, 88f))
            write(what, 806f, y + 32f, 17.5f, Soft)
            write(value, 806f, y + 68f, 33f, serif = true, room = 300f)
        }
        s.drawPath(cut(790f, 656f, 330f, 78f, 18f), star.hot)
        val dark = Color(0xFF140D26)
        write("XP", 812f, 705f, 21f, dark, weight = 600)
        write(Fmt.n(f.xp), 1098f, 708f, 38f, dark, serif = true, align = Paint.Align.RIGHT, room = 220f)

        write("Badges", 1166f, 76f, 25f, star.hot, serif = true)
        if (f.badges.isEmpty()) write("None yet", 1166f, 122f, 19f, Soft)
        f.badges.take(5).forEachIndexed { i, b ->
            val y = 96f + i * 141f
            s.drawPath(cut(1150f, y, 334f, 128f, 18f), lerp(night, rimColor(b.rim), 0.20f))
            picture(p.badges.getOrNull(i), 1164f, y + 14f, 100f)
            write(b.name, 1282f, y + 60f, 27f, serif = true, room = 186f)
            write(b.detail, 1282f, y + 88f, 17f, Soft, room = 186f)
        }
        signature()
    }

    /**
     * The place over the whole card. The traveller stays in the open left part; where the picture ends it runs on as its own
     * reflection, so there is no edge, and the night slowly thickens to the right until the figures can be read on it.
     */
    fun scenery(b: ImageBitmap, index: Int) {
        val frame = PlaceFrame(Size(OPEN_W, s.size.height), index)
        val end = (frame.left + frame.width).roundToInt().toFloat()
        val left = end - frame.width
        s.clipRect {
            picture(b, left, frame.top, frame.width, frame.height)
            s.scale(-1f, 1f, Offset(end, 0f)) { picture(b, left, frame.top, frame.width, frame.height) }
        }
        s.drawRect(
            Brush.horizontalGradient(
                0f to night.copy(alpha = 0f), 0.30f to night.copy(alpha = 0.06f), 0.42f to night.copy(alpha = 0.30f), 0.54f to night.copy(alpha = 0.60f),
                0.70f to night.copy(alpha = 0.68f), 1f to night.copy(alpha = 0.70f),
            ),
        )
    }

    /** The showcase: the place where you stand on the left, the star, the figures and the badges on the right. */
    fun place(f: ShareFacts, p: SharePictures, behind: ShareBackground?) {
        s.drawRect(night)
        if (p.place != null && behind != null) scenery(p.place, behind.index) else backdrop(380f, 430f, 800f, 160)
        s.drawRect(Brush.verticalGradient(listOf(night.copy(alpha = 0.85f), night.copy(alpha = 0f)), 0f, 270f), size = Size(s.size.width, 270f))
        s.drawRect(Brush.verticalGradient(listOf(night.copy(alpha = 0f), night.copy(alpha = 0.90f)), 620f, 864f), Offset(0f, 620f), Size(s.size.width, 244f))

        write(f.name, 50f, 98f, 62f, serif = true, room = 660f)
        write("${f.rank}, level ${f.level}", 52f, 136f, 23f, Color(0xFFE7E2F4))
        write(behind?.name ?: f.place, 52f, 790f, 34f, serif = true, room = 660f)
        write("Place ${(behind?.index ?: f.placeIndex) + 1} of ${f.places} on the journey", 52f, 820f, 20f, Color(0xFFCFCBE0))
        f.months.take(4).forEachIndexed { i, m ->
            val c = Offset(94f, 238f + i * 100f)
            s.drawCircle(night.copy(alpha = 0.88f), 42f, c)
            picture(p.months.getOrNull(i), c.x - 35f, c.y - 35f, 70f, 70f)
            s.drawCircle(Color.White.copy(alpha = 0.28f), 42f, c, style = Stroke(2f))
            s.drawArc(Color(0xFFF0D9A0), -90f, 360f * m.lit, false, Offset(c.x - 42f, c.y - 42f), Size(84f, 84f), style = Stroke(3f))
        }

        s.drawRoundRect(Brush.linearGradient(listOf(lerp(glow, star.mid, 0.16f).copy(alpha = 0.62f), glow.copy(alpha = 0.46f)), Offset(792f, 46f), Offset(1484f, 300f)), Offset(792f, 46f), Size(692f, 252f), CornerRadius(20f))
        picture(p.star, 794f, 44f, 325f)
        write(f.starName, 1140f, 108f, 36f, serif = true, room = 320f)
        write(Fmt.n(f.streak), 1136f, 212f, 104f, serif = true, room = 320f)
        write("day streak, ${Fmt.n(f.flawless)} flawless", 1140f, 256f, 20f, Color(0xFFD5CCEE), room = 320f)

        record(f).forEachIndexed { i, (what, value) ->
            val x = 792f + (i % 2) * 368f
            val y = 362f + (i / 2) * 58f
            write(what, x, y, 19f, Color(0xFFD9D3E8))
            write(value, x + 324f, y + 1f, 27f, serif = true, align = Paint.Align.RIGHT, room = 150f)
            if (i < 4) s.drawRect(Color.White.copy(alpha = 0.13f), Offset(x, y + 21f), Size(324f, 1.2f))
        }

        if (f.badges.isEmpty()) write("No badges yet", 792f, 580f, 20f, Soft)
        f.badges.take(5).forEachIndexed { i, b ->
            val x = 792f + i * 141f
            val tint = rimColor(b.rim)
            s.drawRoundRect(night.copy(alpha = 0.40f), Offset(x, 528f), Size(128f, 270f), CornerRadius(16f))
            s.drawRoundRect(Color.White.copy(alpha = 0.075f), Offset(x, 528f), Size(128f, 270f), CornerRadius(16f))
            val top = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(x, 528f, x + 128f, 676f, topLeftCornerRadius = CornerRadius(16f), topRightCornerRadius = CornerRadius(16f))) }
            s.drawPath(top, Brush.linearGradient(listOf(lerp(night, tint, 0.62f).copy(alpha = 0.86f), lerp(night, tint, 0.26f).copy(alpha = 0.72f)), Offset(x, 528f), Offset(x + 60f, 676f)))
            picture(p.badges.getOrNull(i), x + 9f, 546f, 110f)
            val y = centred(b.name, x + 64f, 710f, 23f, 112f, serif = true)
            centred(b.detail, x + 64f, y + 2f, 17f, 112f, Color(0xFFD9D3E8))
        }
        signature()
    }

    /** The story: upright, with the star, the streak and little else. */
    fun story(f: ShareFacts, p: SharePictures, behind: ShareBackground?) {
        backdrop(432f, 560f, 1000f, 170)
        if (p.place != null && behind != null) {
            // The place fills the upper part and sinks into the night below the star.
            val frame = PlaceFrame(Size(s.size.width, 1010f), behind.index)
            s.clipRect(bottom = 1010f) { picture(p.place, frame.left, frame.top, frame.width, frame.height) }
            s.drawRect(night.copy(alpha = 0.30f), size = Size(s.size.width, 1012f))
            s.drawRect(Brush.radialGradient(0f to night.copy(alpha = 0.55f), 0.7f to night.copy(alpha = 0.20f), 1f to night.copy(alpha = 0f), center = Offset(432f, 550f), radius = 470f), size = Size(s.size.width, 1012f))
            s.drawRect(Brush.verticalGradient(listOf(night.copy(alpha = 0.80f), night.copy(alpha = 0f)), 0f, 230f), size = Size(s.size.width, 230f))
            s.drawRect(Brush.verticalGradient(listOf(night.copy(alpha = 0f), night), 640f, 1006f), Offset(0f, 640f), Size(s.size.width, 372f))
        }
        write(f.name, 62f, 122f, 54f, serif = true, room = 420f)
        write("${f.rank}, level ${f.level}", 802f, 118f, 25f, Soft, align = Paint.Align.RIGHT, room = 320f)
        picture(p.star, 0f, 210f, 864f)
        write(f.starName, 64f, 976f, 36f, star.hot, serif = true, room = 560f)
        write(Fmt.n(f.streak), 54f, 1188f, 262f, serif = true, room = 590f)
        write(if (f.streak == 1) "day" else "days in a row", 64f, 1252f, 36f, Color(0xFFD8D0EA))
        f.badges.take(3).forEachIndexed { i, _ -> picture(p.badges.getOrNull(i), 690f, 936f + i * 118f, 112f) }
        s.drawRect(Color.White.copy(alpha = 0.18f), Offset(64f, 1322f), Size(736f, 2f))
        listOf(Fmt.n(f.steps) to "steps", Fmt.n(Math.round(f.km)) to "km", Fmt.n(f.bestDay) to "best day").forEachIndexed { i, (value, what) ->
            val x = 64f + floatArrayOf(0f, 300f, 530f)[i]
            write(value, x, 1390f, 46f, serif = true, room = if (i == 1) 200f else 206f)
            write(what, x, 1426f, 24f, Soft)
        }
        signature()
    }
}
