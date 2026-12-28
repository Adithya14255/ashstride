package com.ashstride.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.ashstride.app.ui.LocalCurtain
import com.ashstride.app.ui.theme.Accent
import com.ashstride.app.ui.theme.AppFonts
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

/*
 * The moving lettering the owner picked: the name with a comet for the bar of its A, today's steps as light that rises in the
 * number, and one small motif on the title of each tab. Every drawing shows one moment [t], in seconds since it appeared. All
 * measures are in the units of the font, 2048 to the height of a line, with y going up from the baseline as in the font itself.
 */

private const val EM = 2048f
private const val TAU = (2.0 * PI).toFloat()

/** The A of Marcellus without its bar: the comet is the bar. */
private const val OPEN_A = "M1135 0V4Q1137 9 1138 19Q1139 29 1139 37Q1139 68 1130 106Q1122 143 1098 199L977 471L655 1198L342 471L227 207Q212 170 195 126" +
    "Q178 82 178 37Q178 24 180 16Q182 7 184 4V0H-20V4Q-2 23 25 72Q52 120 84 193L657 1464H737L1280 242Q1299 199 1320 158Q1340 118 1358 86Q1376 54 1390 32Q1404 10 1409 4V0Z"

internal fun settle(v: Float): Float = 1f - (1f - v.coerceIn(0f, 1f)).pow(3)
private fun mix(a: Float, b: Float, k: Float) = a + (b - a) * k
private fun rnd(i: Int): Float { val v = sin(i * 127.1 + 311.7) * 43758.5453; return (v - kotlin.math.floor(v)).toFloat() }

/** Seconds since this appeared. When animations are switched off it stands at a moment when everything has arrived. */
@Composable
private fun rememberMoment(): () -> Float {
    val time = rememberShaderTime(everyFrame = true)
    val still = rememberReduceMotion()
    return { if (still) 6f else time.value - 3f }
}

/** A pen that draws in the units of the font: [k] is how many pixels one unit takes, the origin is the start of the baseline. */
private class Quill(val s: DrawScope, val k: Float) {
    fun at(x: Float, y: Float) = Offset(x * k, -y * k)

    fun glow(x: Float, y: Float, r: Float, color: Color, a: Float = 1f) {
        val o = at(x, y)
        s.drawCircle(Brush.radialGradient(listOf(color.copy(alpha = color.alpha * a.coerceIn(0f, 1f)), color.copy(alpha = 0f)), o, r * k), r * k, o)
    }

    fun star(x: Float, y: Float, r: Float, a: Float = 1f, color: Color = Color.White) {
        if (r <= 0f || a <= 0f) return
        val o = at(x, y)
        s.drawPath(sparklePath(o.x, o.y, r * k, r * k * 0.17f), color.copy(alpha = a.coerceIn(0f, 1f)))
    }

    /** A tail that grows from nothing along the curve [f], from [from] to [to]. */
    fun tail(from: Float, to: Float, width: Float, colors: List<Color>, f: (Float) -> Offset) {
        val n = 36
        val path = Path()
        for (pass in 0..1) for (j in 0..n) {
            val i = if (pass == 0) j else n - j
            val u = mix(from, to, i / n.toFloat())
            val a = f(u)
            val b = f(u + 0.01f)
            val m = hypot(b.x - a.x, b.y - a.y).coerceAtLeast(0.001f)
            val w = width * (i / n.toFloat()).pow(1.3f) * (if (pass == 0) 1f else -1f)
            val o = at(a.x - (b.y - a.y) / m * w, a.y + (b.x - a.x) / m * w)
            if (pass == 0 && j == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
        }
        path.close()
        val p = f(from)
        val q = f(to)
        s.drawPath(path, Brush.linearGradient(colors, at(p.x, p.y), at(q.x, q.y)))
    }
}

/** Light from above: the letters are white at the top and take the colour of the star towards the baseline. */
private fun pearl(k: Float): Brush = Brush.linearGradient(
    0f to Color.White, 0.45f to Accent.ink(Color(0xFFF3EEFB), 0.35f), 1f to Accent.wash(Color(0xFFD9CFF0), 0.62f), start = Offset(0f, -1450f * k), end = Offset.Zero,
)

// ---- The name -------------------------------------------------------------------------------------------------------

/** Where the comet is at [u], 0 when it sets out and 1 when it has become the bar of the A. */
internal fun cometPath(u: Float) = Offset(mix(-1500f, 1165f, u), 330f + 330f * u * u + 90f * sin(u * 2.2f))

/**
 * "Astride" with a comet for the bar of its A, the baseline starting at the origin. [line] is the word set at [px]. The comet
 * flies along [path] and stops at its end; what stays of its tail begins at [rest].
 */
internal fun DrawScope.drawAstride(line: GlyphLine, px: Float, t: Float, rest: Float = 0.40f, tones: Accent.Tones = Accent.now, path: (Float) -> Offset = ::cometPath) {
    val pen = Quill(this, px / EM)
    val open = PathParser().parsePathString(OPEN_A).toPath()
    val brush = pearl(pen.k)
    line.letters.forEachIndexed { i, letter ->
        val a = settle((t - 0.55f - i * 0.13f) / 0.8f)
        if (a > 0f) translate(0f, (1f - a) * 120f * pen.k) {
            if (i == 0) scale(pen.k, -pen.k, Offset.Zero) { drawPath(open, Brush.linearGradient(listOf(Color.White, lerp(Color(0xFFF3EEFB), tones.hot, 0.35f), lerp(Color(0xFFD9CFF0), tones.mid, 0.62f)), Offset(0f, 1450f), Offset.Zero), alpha = a) }
            else drawPath(letter, brush, alpha = a)
        }
    }
    if (t <= 0f) return
    val fly = settle(t / 1.25f)
    val from = mix(0f, rest, settle((t - 1f) / 1.2f))
    val warm = Color(0xFFFFE3C4)
    if (fly > from + 0.02f) pen.tail(from, fly, 46f, listOf(tones.mid.copy(alpha = 0f), tones.mid, warm, Color.White), path)
    val h = path(fly)
    val pulse = 1f + 0.10f * sin(t * 2.1f)
    pen.glow(h.x, h.y, 420f, tones.hot, 0.55f * pulse)
    pen.star(h.x, h.y, 250f * pulse)
    pen.glow(h.x, h.y, 120f, Color.White)
    if (t > 1.4f) for (i in 0 until 14) {
        val k = (t * 0.22f + rnd(i)) % 1f
        val p = path(mix(fly, rest, k))
        pen.star(p.x, p.y - 40f - k * 260f * rnd(i + 5) + 80f * rnd(i + 9), 46f * (1f - k), (1f - k) * 0.9f * minOf(1f, (t - 1.4f) * 2f), if (i % 3 == 0) warm else tones.hot)
    }
}

/** The name of the app, [size] high. */
@Composable
fun AstrideName(size: TextUnit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val px = with(LocalDensity.current) { size.toPx() }
    val line = remember(px) { GlyphLine.of("Astride", AppFonts.display(context), px) }
    val moment = rememberMoment()
    Canvas(modifier.fillMaxWidth().height(with(LocalDensity.current) { (px * 1.1f).toDp() }).semantics { contentDescription = "Astride" }) {
        translate((this.size.width - line.width) / 2f, px * 0.86f) { drawAstride(line, px, moment()) }
    }
}

// ---- The number of the day -----------------------------------------------------------------------------------------

/**
 * Today's steps as light that rises in the number: it stands as high as you have come towards the goal, and full once the goal
 * is met. The part above the light stays readable. Set in the middle, smaller if it does not fit.
 */
@Composable
fun RisingNumber(text: String, fraction: Float, size: TextUnit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val density = LocalDensity.current
    var goal by remember { mutableStateOf(0f) }
    val curtain = LocalCurtain.current
    LaunchedEffect(fraction, curtain) { if (!curtain) goal = fraction.coerceIn(0f, 1f) }
    val still = rememberReduceMotion()
    val level by animateFloatAsState(goal, tween(if (still) 0 else 2000, easing = FastOutSlowInEasing), label = "level")
    val moment = rememberMoment()
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val room = with(density) { maxWidth.toPx() }
        val face = remember { AppFonts.display(context) }
        // The size goes by how many figures there are, not by their width, so a number that counts up does not keep changing size.
        val full = with(density) { size.toPx() }
        val px = remember(text.length, room, full) { minOf(full, full * room / GlyphLine.of("0".repeat(text.count { it.isDigit() }) + ",".repeat(text.count { !it.isDigit() }), face, full).width) }
        val line = remember(text, px) { GlyphLine.of(text, face, px) }
        Canvas(Modifier.fillMaxWidth().height(with(density) { (px * 1.12f).toDp() }).semantics { this.text = AnnotatedString("$text steps") }) {
            translate((this.size.width - line.width) / 2f, px * 0.90f) { drawRising(line, px, level, moment()) }
        }
    }
}

internal fun DrawScope.drawRising(line: GlyphLine, px: Float, level: Float, t: Float) {
    val pen = Quill(this, px / EM)
    val top = 1434f
    drawPath(line.whole, Accent.ink(Color.White, 0.25f).copy(alpha = 0.36f))
    if (level <= 0f) return
    val w = line.width / pen.k
    // The surface lies still at the very bottom and at the very top.
    val calm = minOf(1f, level * 6f, (1f - level) * 12f + 0.0f).coerceAtLeast(0f)
    val y = if (level >= 1f) top + 200f else level * top
    val light = Path().apply {
        moveTo(-60f * pen.k, 420f * pen.k)
        var x = -60f
        while (x <= w + 60f) {
            val o = pen.at(x, y + calm * (16f * sin(x * 0.0032f + t * 1.5f) + 9f * sin(x * 0.0071f - t)))
            lineTo(o.x, o.y)
            x += 60f
        }
        lineTo((w + 60f) * pen.k, 420f * pen.k)
        close()
    }
    clipPath(line.whole) {
        val h = minOf(y, top)
        drawPath(light, Brush.verticalGradient(listOf(Color.White, Accent.hot, Accent.mid), startY = -maxOf(h, 60f) * pen.k, endY = 50f * pen.k))
        for (i in 0 until 26) {
            val k = (t * (0.07f + 0.06f * rnd(i)) + rnd(i + 3)) % 1f
            pen.star(rnd(i + 11) * w, k * h, 26f + 44f * rnd(i + 5), sin(k * PI.toFloat()) * 0.95f)
        }
    }
}

// ---- The titles of the tabs ----------------------------------------------------------------------------------------

/** The title of a tab with the one small thing that belongs to it. A word that has no motif is just set in the same light. */
@Composable
fun TitleLettering(title: String, size: TextUnit = 36.sp, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val moment = rememberMoment()
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val full = with(density) { size.toPx() }
        val room = with(density) { maxWidth.toPx() } * 0.86f
        val line = remember(title, full, room) { GlyphLine.of(title, AppFonts.display(context), full).let { if (it.width <= room) it else GlyphLine.of(title, AppFonts.display(context), full * room / it.width) } }
        val px = remember(line) { if (line.width < room * 0.999f) full else full * room / GlyphLine.of(title, AppFonts.display(context), full).width }
        // The road of the Journey runs under its word.
        val deep = if (title == "Journey") 1.42f else 1.16f
        Canvas(Modifier.fillMaxWidth().height(with(density) { (px * deep).toDp() }).semantics { text = AnnotatedString(title); heading() }) {
            translate(0f, px * 0.90f) { drawTitle(title, line, px, moment()) }
        }
    }
}

internal fun DrawScope.drawTitle(title: String, line: GlyphLine, px: Float, t: Float) {
    val pen = Quill(this, px / EM)
    val soft = Accent.ink(Color(0xFFE6DDF7), 0.6f)
    fun word() = drawPath(line.whole, pearl(pen.k))
    when (title) {
        // The leg of the k flies off as a comet.
        "Streak" -> {
            word()
            val x = line.starts[5] / pen.k
            val a = settle(t / 1.1f)
            val f = { u: Float -> Offset(x + 330f + u * 1250f, 560f + u * 980f + 120f * sin(u * 2.4f)) }
            if (a > 0.02f) pen.tail(0f, a, 34f, listOf(Accent.mid.copy(alpha = 0f), Accent.hot, Color.White), f)
            val h = f(a)
            pen.glow(h.x, h.y, 300f, Accent.hot, 0.7f)
            pen.star(h.x, h.y, 220f + 20f * sin(t * 2f))
        }
        // The O is the eyepiece, with three stars in it.
        "Observatory" -> {
            word()
            val c = Offset(826f, 714f)
            for (i in 0 until 12) {
                val a = i * TAU / 12f
                drawLine(Color.White.copy(alpha = 0.32f), pen.at(c.x + cos(a) * 420f, c.y + sin(a) * 420f), pen.at(c.x + cos(a) * 480f, c.y + sin(a) * 480f), 14f * pen.k)
            }
            val stars = listOf(Offset(-180f, -90f), Offset(60f, 210f), Offset(220f, -40f))
            for (i in 1..2) {
                val g = settle((t - 0.25f * i) / 0.5f)
                val from = stars[i - 1]
                val to = Offset(mix(from.x, stars[i].x, g), mix(from.y, stars[i].y, g))
                if (g > 0f) drawLine(soft.copy(alpha = 0.7f), pen.at(c.x + from.x, c.y + from.y), pen.at(c.x + to.x, c.y + to.y), 16f * pen.k)
            }
            stars.forEachIndexed { i, p -> pen.star(c.x + p.x, c.y + p.y, 130f + 26f * sin(t * 2f + i * 2f), settle((t - i * 0.3f) / 0.5f)) }
        }
        // A dotted road with a lantern going along it.
        "Journey" -> {
            word()
            val w = line.width / pen.k
            val f = { u: Float -> Offset(mix(-20f, w + 380f, u), -430f - 70f * sin(u * 7.2f) + 230f * u * u) }
            for (i in 0..34) {
                val u = i / 34f
                val p = f(u)
                drawCircle(soft, 24f * pen.k, pen.at(p.x, p.y), alpha = settle((t - u * 1.2f) / 0.3f) * 0.62f)
            }
            val h = f(0.5f - 0.5f * cos(minOf(t * 0.8f, PI.toFloat() * 0.82f)))
            pen.glow(h.x, h.y, 300f, Color(0xFFFFD9A8), 0.8f)
            pen.star(h.x, h.y, 200f + 20f * sin(t * 2f))
        }
        // A star goes round the o.
        "Profile" -> {
            val c = Offset((line.starts[2] + line.starts[3]) / 2f / pen.k, 512f)
            val lean = -Math.toDegrees(0.32).toFloat()
            val o = pen.at(c.x, c.y)
            val box = Size(1600f * pen.k, 340f * pen.k)
            val grow = settle(t / 0.9f)
            fun half(start: Float) = rotate(lean, o) {
                drawArc(soft, start, 180f * grow, false, Offset(o.x - box.width / 2f, o.y - box.height / 2f), box, style = Stroke(30f * pen.k, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            val a = t * 0.9f + 0.6f
            val star = {
                val x = 800f * cos(a)
                val y = 170f * sin(a)
                val r = 0.32f
                pen.star(c.x + x * cos(r) - y * sin(r), c.y + x * sin(r) + y * cos(r), 190f, grow)
            }
            // Half of the way goes behind the word.
            half(180f)
            if (sin(a) > 0f) star()
            word()
            half(0f)
            if (sin(a) <= 0f) star()
        }
        else -> word()
    }
}
