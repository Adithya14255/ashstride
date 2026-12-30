package com.ashstride.app.ui.widget

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.unit.dp
import com.ashstride.app.domain.NoteChoice
import com.ashstride.app.domain.NoteLook
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.components.Glow
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.components.starPalette
import com.ashstride.app.ui.theme.Sky

/** One of the last seven days: its letter and how much of the goal was walked. */
class NoteDay(val letter: String, val fraction: Float)

/** What the notification of today's steps shows. [extra] is the one more thing it may say, [week] ends with today. */
class NoteFacts(val sky: WidgetFacts, val week: List<NoteDay>, val extra: String?)

/**
 * The notification of today's steps, in two layers that lie on each other: the pictures, and the words in white, which the phone then
 * colours to suit its own light or dark notifications. Neither has a ground of its own, so that it looks like part of the notification.
 */
object NoteFace {
    /** All sizes in dp. The small one is as high as a closed notification lets it be. */
    const val WIDTH = 296
    const val SMALL = 44
    fun large(look: NoteLook): Int = when (look) {
        NoteLook.STAR -> 104
        NoteLook.HORIZON -> 98
        NoteLook.TRAIL -> 92
        NoteLook.WEEK -> 104
        NoteLook.NUMBER -> 78
    }
}

/** The pictures. [star] draws your star over the whole drawing area, with the ring of the steps round it or without. [day]: on a light ground. */
fun DrawScope.drawNoteArt(look: NoteLook, large: Boolean, f: NoteFacts, day: Boolean, star: DrawScope.(ringed: Boolean) -> Unit) {
    val tones = starPalette(f.sky.flame.star)
    val tone = if (day) tones.base else tones.light
    val u = 1.dp.toPx()
    fun at(x: Float, y: Float, w: Float, h: Float, ringed: Boolean) {
        // Its light is lost on a light ground, so there it brings a little night along that has no edge.
        if (day) {
            val c = Offset(x + w / 2f, y + h / 2f)
            val r = h * (if (ringed) 0.50f else 0.42f)
            drawCircle(Glow.radial(0f to Sky.Zenith.copy(alpha = 0.60f), 0.45f to Sky.Zenith.copy(alpha = 0.42f), 0.75f to Sky.Zenith.copy(alpha = 0.13f), 1f to Color.Transparent, center = c, radius = r), r, c)
        }
        inset(x, y, size.width - x - w, size.height - y - h) { star(ringed) }
    }
    when (look) {
        NoteLook.STAR -> if (large) at(0f, 0f, 146f * u, size.height, true) else at(0f, 0f, 62f * u, size.height, true)
        NoteLook.HORIZON -> {
            val y = horizon(large)
            val side = if (large) 128f * u else 60f * u
            val x = size.width - (if (large) 92f else 44f) * u
            // At the start of the day only its light shows, and with the goal it stands clear of the line.
            val up = f.sky.fraction.coerceIn(0f, 1f)
            val r = y * 0.98f
            clipRect(0f, 0f, size.width, y) {
                val c = Offset(x, y)
                drawCircle(Glow.radial(listOf(tones.base.copy(alpha = 0.40f), Color.Transparent), c, r), r, c)
                at(x - side / 2f, y - side * (0.24f + 0.54f * up), side, side, false)
            }
            drawLine(Brush.horizontalGradient(listOf(Color.Transparent, tone.copy(alpha = 0.95f), Color.Transparent), x - r, x + r), Offset(x - r, y), Offset(x + r, y), 1.2f * u, StrokeCap.Round)
        }
        NoteLook.TRAIL -> {
            val side = if (large) 40f * u else 20f * u
            val y = trail(large)
            val from = 3f * u
            val x = trailHead(f, large)
            val thick = (if (large) 3.4f else 2.6f) * u
            if (x > from) drawLine(Brush.horizontalGradient(listOf(tone.copy(alpha = 0.25f), tone), from, x), Offset(from, y), Offset(x, y), thick, StrokeCap.Round)
            at(x - side / 2f, y - side / 2f, side, side, false)
        }
        NoteLook.WEEK -> for ((i, d) in f.week.withIndex()) {
            val p = weekPoint(f, i, large)
            val part = d.fraction.coerceIn(0f, 1f)
            val r = (if (large) 6f + 5f * part else 4f + 3f * part) * u
            if (d.fraction >= 1f) drawCircle(Glow.radial(listOf(tone.copy(alpha = if (day) 0.35f else 0.55f), Color.Transparent), p, r * 1.45f), r * 1.45f, p)
            drawPath(sparklePath(p.x, p.y, r, r * 0.26f), tone.copy(alpha = 0.40f + 0.60f * part))
            if (d.fraction >= 1f && !day) drawPath(sparklePath(p.x, p.y, r * 0.6f, r * 0.17f), Color.White)
        }
        NoteLook.NUMBER -> Unit
    }
}

/** The words, in white. */
fun DrawScope.drawNoteInk(look: NoteLook, large: Boolean, f: NoteFacts, c: NoteChoice, display: Typeface?, label: Typeface?) {
    val u = 1.dp.toPx()
    val s = f.sky
    val steps = Fmt.n(s.steps)
    val goal = when {
        !c.goal -> "steps"
        s.goal > 0 && s.steps >= s.goal -> "goal met"
        else -> "of " + Fmt.n(s.goal)
    }
    /** The number with the goal beside it on one line, the other thing under both. */
    fun line(x: Float, room: Float, number: Float, small: Float, mid: Float, rising: Boolean = false) {
        val base = if (f.extra == null) mid + number * 0.35f else mid + number * 0.35f - small * 0.85f
        val gap = number * 0.28f
        val w = wide(steps, number, display, 0)
        val g = wide(goal, small, label, 500)
        val k = minOf(1f, room / (w + gap + g))
        number(steps, x, base, number * k, display, room, if (rising) s.fraction else 1f)
        text(goal, x + (w + gap) * k, base, small * k, SOFT, label, 500, Paint.Align.LEFT, room)
        if (f.extra != null) text(f.extra, x, base + small * 1.45f, small, SOFT, label, 400, Paint.Align.LEFT, room)
    }
    /** All on one line: the number, the goal, and the other thing at the far end. */
    fun head(base: Float, number: Float, small: Float) {
        val x = 2f * u
        val most = size.width * 0.46f
        number(steps, x, base, number, display, most, 1f)
        val g = x + minOf(wide(steps, number, display, 0), most) + number * 0.26f
        text(goal, g, base, small, SOFT, label, 500, Paint.Align.LEFT, size.width * 0.34f)
        val left = g + wide(goal, small, label, 500) + 12f * u
        if (f.extra != null) text(f.extra, size.width - x, base, small * 0.94f, SOFT, label, 400, Paint.Align.RIGHT, size.width - x - left)
    }
    /** The number with everything else under it. */
    fun stack(x: Float, room: Float, number: Float, small: Float, mid: Float) {
        val rows = listOfNotNull(if (c.goal) (if (goal == "goal met") "Goal met" else "$goal steps") else "steps", f.extra)
        val high = number * 0.70f + rows.size * small * 1.42f
        val base = mid - high / 2f + number * 0.70f
        number(steps, x, base, number, display, room, 1f)
        for ((i, r) in rows.withIndex()) text(r, x, base + small * (1.50f + 1.42f * i), small, SOFT, label, if (i == 0) 500 else 400, Paint.Align.LEFT, room)
    }
    val mid = size.height / 2f
    // In the small one two lines have to share the height.
    val few = (if (f.extra == null) 28f else 23f) * u
    val fine = (if (f.extra == null) 14f else 13f) * u
    when (look) {
        NoteLook.STAR -> if (large) stack(158f * u, size.width - 160f * u, 46f * u, 15f * u, mid) else line(72f * u, size.width - 74f * u, few, fine, mid)
        NoteLook.HORIZON -> {
            if (large) stack(2f * u, 150f * u, 46f * u, 15f * u, mid - 3f * u) else line(2f * u, 200f * u, few, fine, mid)
            val y = horizon(large)
            if (large) drawLine(Color.White.copy(alpha = 0.16f), Offset(0f, y), Offset(size.width, y), 1f * u)
        }
        NoteLook.TRAIL -> {
            val y = trail(large)
            val from = trailHead(f, large) + (if (large) 15f else 7f) * u
            val to = size.width - 3f * u
            if (from < to && f.sky.fraction < 1f) drawLine(Color.White.copy(alpha = 0.24f), Offset(from, y), Offset(to, y), (if (large) 3.4f else 2.6f) * u, StrokeCap.Round)
            if (large) head(36f * u, 40f * u, 15f * u) else head(20f * u, 23f * u, 13f * u)
        }
        NoteLook.WEEK -> {
            for (i in 1 until f.week.size) drawLine(Color.White.copy(alpha = 0.26f), weekPoint(f, i - 1, large), weekPoint(f, i, large), 1f * u)
            if (large) {
                head(32f * u, 36f * u, 15f * u)
                for ((i, d) in f.week.withIndex()) text(d.letter, weekPoint(f, i, true).x, size.height - 2f * u, 12f * u, if (i == f.week.lastIndex) Color.White else SOFT, label, if (i == f.week.lastIndex) 600 else 400, Paint.Align.CENTER, 30f * u)
            } else line(2f * u, size.width - WEEK_SMALL * u - 14f * u, few, fine, mid)
        }
        NoteLook.NUMBER -> if (large) line(2f * u, size.width - 4f * u, (if (f.extra == null) 62f else 52f) * u, 17f * u, mid, rising = true) else line(2f * u, size.width - 4f * u, few * 1.08f, fine, mid, rising = true)
    }
}

private val SOFT = Color.White.copy(alpha = 0.78f)
private const val WEEK_SMALL = 112f

private fun DrawScope.horizon(large: Boolean) = size.height - (if (large) 8f else 3f) * 1.dp.toPx()
private fun DrawScope.trail(large: Boolean) = size.height - (if (large) 22f else 11f) * 1.dp.toPx()

/** How far the star has come on its way. It never leaves the picture. */
private fun DrawScope.trailHead(f: NoteFacts, large: Boolean): Float {
    val half = (if (large) 20f else 10f) * 1.dp.toPx()
    return (size.width * f.sky.fraction.coerceIn(0f, 1f)).coerceIn(half, size.width - half)
}

/** Where a day of the week stands: the more was walked, the higher. */
private fun DrawScope.weekPoint(f: NoteFacts, i: Int, large: Boolean): Offset {
    val u = 1.dp.toPx()
    val n = f.week.size.coerceAtLeast(1)
    val up = (f.week[i].fraction / 1.6f).coerceIn(0f, 1f)
    return if (large) Offset(size.width * (i + 0.5f) / n, size.height - (27f + 20f * up) * u)
    else Offset(size.width - (WEEK_SMALL + 3f - WEEK_SMALL * (i + 0.5f) / n) * u, size.height - (12f + 19f * up) * u)
}

/** Today's steps. While they [rise] towards the goal, light stands in the figures as high as they have come. */
private fun DrawScope.number(s: String, x: Float, base: Float, px: Float, face: Typeface?, room: Float, rise: Float) {
    if (rise >= 1f) { text(s, x, base, px, Color.White, face, 0, Paint.Align.LEFT, room); return }
    text(s, x, base, px, Color.White.copy(alpha = 0.38f), face, 0, Paint.Align.LEFT, room)
    clipRect(0f, base - px * 0.70f * rise.coerceAtLeast(0f), size.width, size.height) { text(s, x, base, px, Color.White, face, 0, Paint.Align.LEFT, room) }
}
