package com.ashstride.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.ashstride.app.ui.theme.Sky
import kotlin.math.floor
import kotlin.math.sin

private fun lot(i: Int, salt: Int): Float { val v = sin(i * 127.1f + salt * 311.7f) * 43758.547f; return v - floor(v) }

private val TINTS = listOf(Color.White, Color(0xFFBFD4FF), Color(0xFFD9C2FF), Color(0xFFFFE2B0))

/** All meteors of one shower come from the same corner of the sky, so they fall side by side. */
private val FALL = Offset(-0.80f, 0.60f)

/**
 * Meteors falling across the whole area, [lanes] of them at the most at one time. Each falls quickly, leaves a fine trail and is gone;
 * then its lane stays dark for a while. [strength] fades all of them; below [floor], a fraction of the height, they have gone out.
 */
fun DrawScope.drawMeteors(seconds: Float, lanes: Int, strength: Float = 1f, floor: Float = 1.2f) {
    if (strength <= 0f) return
    val reach = size.width + size.height
    for (i in 0 until lanes) {
        val every = 2.6f + 3.8f * lot(i, 1)
        val turn = seconds / every + lot(i, 2)
        val n = kotlin.math.floor(turn).toInt()
        val u = (turn - n) * every / (0.75f + 0.55f * lot(i + n * 31, 3))
        if (u >= 1f) continue
        val k = i + n * 31
        val from = Offset(size.width * (0.15f + 1.25f * lot(k, 4)), size.height * (-0.10f + 0.62f * lot(k, 5)))
        val far = reach * (0.26f + 0.24f * lot(k, 6))
        val head = from + FALL * (far * u)
        val tail = head - FALL * (far * minOf(u, 0.42f + 0.2f * lot(k, 7)))
        val light = sin(u * Math.PI.toFloat()) * strength * (0.45f + 0.55f * lot(k, 8)) * ((floor - head.y / size.height) / 0.16f).coerceIn(0f, 1f)
        val tint = TINTS[(lot(k, 9) * TINTS.size).toInt().coerceIn(0, TINTS.size - 1)]
        val w = (0.8f + 1.4f * lot(k, 10)).dp.toPx()
        drawLine(Brush.linearGradient(listOf(Color.Transparent, tint.copy(alpha = 0.85f * light)), tail, head), tail, head, w, StrokeCap.Round)
        drawCircle(tint.copy(alpha = 0.22f * light), w * 4f, head)
        drawCircle(Color.White.copy(alpha = light), w * 0.9f, head)
    }
}

/** One great comet with its two tails: the broad one of dust and the straight blue one. [x] takes it across the sky, 0 to 1. */
fun DrawScope.drawComet(from: Offset, to: Offset, x: Float, strength: Float, grow: Float = 1f) {
    if (strength <= 0f) return
    val at = from + (to - from) * x
    val way = (to - from) / (to - from).getDistance()
    val side = Offset(-way.y, way.x)
    val far = size.width * 0.95f * grow
    for (i in 0 until 34) {
        // The dust tail: many thin threads that spread a little and curl to one side.
        val spread = (i / 33f - 0.5f) * 2f
        val len = far * (0.55f + 0.45f * lot(i, 21)) * (1f - 0.35f * spread * spread)
        val end = at - way * len + side * (len * 0.17f * spread + len * 0.05f)
        drawLine(Brush.linearGradient(listOf(Color(0xFFFFE9C4).copy(alpha = 0.21f * strength), Color(0xFFC79BFF).copy(alpha = 0.06f * strength), Color.Transparent), at, end), at, end, (2.2f * grow).dp.toPx(), StrokeCap.Round)
    }
    val ion = at - way * (far * 1.2f) - side * (far * 0.05f)
    drawLine(Brush.linearGradient(listOf(Color(0xFF9CC8FF).copy(alpha = 0.75f * strength), Color.Transparent), at, ion), at, ion, (2.4f * grow).dp.toPx(), StrokeCap.Round)
    val r = (92f * grow).dp.toPx()
    drawCircle(Glow.radial(0f to Color.White.copy(alpha = strength), 0.07f to Color(0xFFFFF4DC).copy(alpha = 0.80f * strength), 0.16f to Color(0xFFE6D6FF).copy(alpha = 0.36f * strength), 0.36f to Color(0xFFC7B0FF).copy(alpha = 0.12f * strength), 0.66f to Color(0xFFB59CFF).copy(alpha = 0.03f * strength), 1f to Color.Transparent, center = at, radius = r), r, at)
    drawCircle(Color.White.copy(alpha = strength), (6f * grow).dp.toPx(), at)
}

/** The sky behind a page while a shower is on. */
@Composable
fun MeteorSky(modifier: Modifier = Modifier, gentle: Boolean = false) {
    val time = rememberShaderTime(everyFrame = false)
    Canvas(modifier) {
        drawRect(Brush.verticalGradient(0f to Color(0xFF7A5BD0).copy(alpha = 0.20f), 0.45f to Sky.Mid.copy(alpha = 0f)))
        drawMeteors(time.value, if (gentle) 3 else 7, if (gentle) 0.7f else 0.85f, floor = 0.52f)
    }
}
