package com.ashstride.app.ui.world

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.ashstride.app.domain.Beast
import com.ashstride.app.ui.components.sparklePath
import kotlin.math.sin

/** The soft white the beasts are drawn in. */
internal val PEARL = Color(0xFFEDE9FF)

private fun eggPath(at: Offset, r: Float): Path = Path().apply {
    moveTo(at.x, at.y - r)
    cubicTo(at.x + r * 0.48f, at.y - r, at.x + r * 0.78f, at.y - r * 0.16f, at.x + r * 0.78f, at.y + r * 0.28f)
    cubicTo(at.x + r * 0.78f, at.y + r * 0.74f, at.x + r * 0.42f, at.y + r, at.x, at.y + r)
    cubicTo(at.x - r * 0.42f, at.y + r, at.x - r * 0.78f, at.y + r * 0.74f, at.x - r * 0.78f, at.y + r * 0.28f)
    cubicTo(at.x - r * 0.78f, at.y - r * 0.16f, at.x - r * 0.48f, at.y - r, at.x, at.y - r)
    close()
}

/** The cracks of an egg, each a line of points inside a unit circle; they open one after the other as it gets warmer. */
private val CRACKS = listOf(
    listOf(-0.02f, -0.30f, 0.10f, -0.14f, 0.00f, 0.02f, 0.16f, 0.18f, 0.08f, 0.34f),
    listOf(0.10f, -0.14f, 0.30f, -0.20f, 0.38f, -0.06f, 0.58f, -0.08f),
    listOf(0.00f, 0.02f, -0.22f, 0.06f, -0.30f, 0.22f, -0.56f, 0.20f),
    listOf(-0.02f, -0.30f, -0.18f, -0.42f, -0.14f, -0.60f, -0.28f, -0.68f),
    listOf(0.16f, 0.18f, 0.38f, 0.26f, 0.42f, 0.44f, 0.60f, 0.48f),
    listOf(0.08f, 0.34f, -0.10f, 0.50f, -0.04f, 0.68f, -0.16f, 0.82f),
)

/**
 * The egg of [beast]: a shell of pearl with the beast's own stars faintly on it. [warmth] 0..1 opens the cracks and lets the light out;
 * [found] false draws only its outline.
 */
internal fun DrawScope.drawEgg(beast: Beast, at: Offset, r: Float, warmth: Float, seconds: Float, found: Boolean = true) {
    val shell = eggPath(at, r)
    if (!found) {
        drawPath(shell, PEARL.copy(alpha = 0.07f))
        drawPath(shell, PEARL.copy(alpha = 0.35f), style = Stroke(1.2.dp.toPx()))
        return
    }
    val beat = 0.5f + 0.5f * sin(seconds * (1.3f + 2.2f * warmth))
    val halo = r * (1.7f + 0.25f * beat * warmth)
    drawCircle(Brush.radialGradient(listOf(PEARL.copy(alpha = 0.26f + 0.30f * warmth * (0.6f + 0.4f * beat)), Color.Transparent), at, halo), halo, at)
    // Now and then it stirs; the warmer it is, the more.
    val stir = (sin(seconds * 0.9f) - 0.72f).coerceAtLeast(0f) * sin(seconds * 17f) * (1.5f + 7f * warmth)
    rotate(stir, at + Offset(0f, r)) {
        drawPath(shell, Brush.radialGradient(0f to Color(0xFFFFFFFF), 0.45f to Color(0xFFE2DCF6), 1f to Color(0xFF8A80B8), center = at + Offset(-r * 0.26f, -r * 0.40f), radius = r * 1.75f))
        clipPath(shell) {
            val f = beast.frame
            val w = r * 1.04f / maxOf(f.width, f.height)
            fun spot(x: Float, y: Float) = Offset(at.x + (x - (f.x0 + f.x1) / 2f) * w, at.y + r * 0.12f + (y - (f.y0 + f.y1) / 2f) * w)
            val stars = beast.path.filterIndexed { i, _ -> i % maxOf(1, beast.path.size / 16) == 0 }.map { spot(it.x, it.y) }
            for (i in 1 until stars.size) drawLine(Color(0xFF6A5CA8).copy(alpha = 0.22f), stars[i - 1], stars[i], 1.dp.toPx())
            for (p in stars) drawCircle(Color(0xFF5A4C98).copy(alpha = 0.50f), 1.4.dp.toPx(), p)
            if (warmth > 0f) {
                CRACKS.forEachIndexed { n, line ->
                    val open = (warmth * CRACKS.size - n).coerceIn(0f, 1f)
                    if (open <= 0f) return@forEachIndexed
                    val crack = Path()
                    val parts = line.size / 2 - 1
                    crack.moveTo(at.x + line[0] * r, at.y + line[1] * r)
                    for (k in 1..parts) {
                        val u = (open * parts - (k - 1)).coerceIn(0f, 1f)
                        if (u <= 0f) break
                        val a = Offset(line[2 * k - 2], line[2 * k - 1])
                        val b = Offset(line[2 * k], line[2 * k + 1])
                        val p = a + (b - a) * u
                        crack.lineTo(at.x + p.x * r, at.y + p.y * r)
                    }
                    drawPath(crack, Color(0xFFFFD98A).copy(alpha = 0.45f + 0.35f * beat), style = Stroke(r * 0.09f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    drawPath(crack, Color.White, style = Stroke(maxOf(1f, r * 0.026f), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
            }
        }
        drawPath(shell, Color.White.copy(alpha = 0.55f), style = Stroke(1.dp.toPx()))
    }
}

/** The picture of a beast in the square round [at]: white, with its own soft light. */
internal fun DrawScope.drawBeast(art: ImageBitmap?, at: Offset, side: Float, alpha: Float = 1f, glow: Float = 1f) {
    if (alpha <= 0f || side < 1f) return
    if (glow > 0f) drawCircle(Brush.radialGradient(listOf(PEARL.copy(alpha = 0.20f * alpha * glow), Color.Transparent), at, side * 0.62f), side * 0.62f, at)
    if (art == null) return
    drawImage(
        art, srcSize = IntSize(art.width, art.height), dstOffset = IntOffset((at.x - side / 2f).toInt(), (at.y - side / 2f).toInt()),
        dstSize = IntSize(side.toInt(), side.toInt()), alpha = alpha, filterQuality = FilterQuality.Medium,
    )
}

/** World dust: a small heap of light that never lies quite still. */
internal fun DrawScope.drawDustMark(seconds: Float, alpha: Float = 1f) {
    val c = center
    val r = size.minDimension / 2f
    drawCircle(Brush.radialGradient(listOf(Color(0xFFFFDC9A).copy(alpha = 0.55f * alpha), Color.Transparent), c, r), r, c)
    for (i in 0 until 7) {
        val a = i * 2.4f + seconds * 0.35f
        val d = r * (0.18f + 0.10f * i)
        val p = Offset(c.x + d * kotlin.math.cos(a), c.y + d * sin(a))
        drawCircle((if (i % 2 == 0) Color.White else Color(0xFFFFDC9A)).copy(alpha = alpha), r * (0.05f + 0.02f * (i % 3)), p)
    }
    drawPath(sparklePath(c.x, c.y, r * 0.46f, r * 0.14f), Color.White.copy(alpha = alpha))
}

