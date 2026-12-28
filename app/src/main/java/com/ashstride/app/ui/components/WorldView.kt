package com.ashstride.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.ashstride.app.domain.WorldTier
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.sin

/** The colour of light each size of world gives off. */
fun worldLight(tier: WorldTier): Color = when (tier) {
    WorldTier.DUST -> Color(0xFFE0A0B8)
    WorldTier.SMALL -> Color(0xFF86BEFF)
    WorldTier.MIDDLE -> Color(0xFF86E8CC)
    WorldTier.GREAT -> Color(0xFFFFC870)
    WorldTier.UNIVERSE -> Color(0xFF9DB0FF)
    WorldTier.ETERNAL -> Color(0xFFF0D8A8)
}

/** Large worlds are drawn a little coarser and enlarged: their clouds are soft, so nobody sees it, and a phone has half the work. */
private const val COARSE = 0.66f

/**
 * Your own world, alive. [growth]: how far it has come inside its size, 0 to 1. [flash]: how brightly it takes up dust right now.
 * Both are read while drawing, so a change costs no new layout.
 */
@Composable
fun WorldView(tier: WorldTier, modifier: Modifier = Modifier, growth: () -> Float, flash: () -> Float = { 0f }, time: State<Float> = rememberShaderTime(everyFrame = false)) {
    val shader = remember(tier) { ShaderPaint.compile(StarShaders.world(tier.ordinal)) }
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight)
        val scale = if (shader != null && side >= 120.dp) COARSE else 1f
        Canvas(
            Modifier.requiredSize(side * scale).graphicsLayer {
                scaleX = 1f / scale
                scaleY = 1f / scale
                if (scale < 1f) compositingStrategy = CompositingStrategy.Offscreen
            },
        ) {
            if (shader != null) drawShaderWorld(shader, growth(), flash(), time.value) else drawPlainWorld(tier, growth(), flash(), time.value)
        }
    }
}

fun DrawScope.drawShaderWorld(shader: ShaderPaint, growth: Float, flash: Float, seconds: Float) {
    shader.set("uSize", size.width, size.height)
    shader.set("uTime", seconds)
    shader.set("uHeat", growth)
    shader.set("uFlaw", flash)
    drawRect(shader.brush())
}

private fun DrawScope.light(at: Offset, r: Float, vararg stops: Pair<Float, Color>) = drawCircle(Brush.radialGradient(*stops, center = at, radius = r), r, at)

private fun DrawScope.ball(at: Offset, r: Float, light: Color, base: Color, deep: Color) =
    drawCircle(Brush.radialGradient(0f to light, 0.45f to base, 1f to deep, center = at + Offset(-r * 0.36f, -r * 0.42f), radius = r * 1.7f), r, at)

private fun spot(i: Int, salt: Int): Float { val v = sin(i * 91.7f + salt * 211.3f) * 43758.547f; return v - floor(v) }

/** The same six worlds in plain shapes, for phones older than Android 13. */
fun DrawScope.drawPlainWorld(tier: WorldTier, growth: Float, flash: Float, seconds: Float) {
    val c = center
    val u = min(size.width, size.height) / 2f
    val glow = worldLight(tier)
    light(c, u, 0f to glow.copy(alpha = 0.34f + 0.4f * flash), 1f to Color.Transparent)
    fun dots(n: Int, arms: Int, flat: Float, lean: Float, reach: Float, near: Color, far: Color) = rotate(lean, c) {
        for (i in 0 until n) {
            val r = 0.06f + (reach - 0.06f) * spot(i, 1)
            val a = 2f * PI.toFloat() * (i % arms) / arms + 2.6f * ln(r + 0.08f) - seconds * 0.05f + 0.9f * (spot(i, 2) - 0.5f)
            val at = c + Offset(cos(a) * r * u, sin(a) * r * u * flat)
            val t = r / reach
            val tint = androidx.compose.ui.graphics.lerp(near, far, t)
            drawCircle(tint.copy(alpha = (1f - 0.75f * t) * (0.65f + 0.35f * sin(seconds + i))), u * (0.006f + 0.012f * spot(i, 3)), at)
        }
    }
    fun halfRing(r: Float, flat: Float, width: Float, color: Color, front: Boolean) = rotate(-17f, c) {
        drawArc(color, if (front) 0f else 180f, 180f, false, Offset(c.x - r, c.y - r * flat), Size(2 * r, 2 * r * flat), style = Stroke(width))
    }
    when (tier) {
        WorldTier.DUST -> {
            dots(150, 5, 0.86f, -12f, 0.76f, Color(0xFFFFD9A0), Color(0xFF9A7BE0))
            light(c, u * (0.22f + 0.16f * growth), 0f to Color.White, 0.3f to Color(0xFFFFE2B0), 1f to Color.Transparent)
            drawCircle(glow.copy(alpha = 0.4f), u * 0.80f, c, style = Stroke(1.dp.toPx()))
        }
        WorldTier.SMALL, WorldTier.MIDDLE -> {
            val jade = tier == WorldTier.MIDDLE
            val r = u * if (jade) 0.40f else 0.60f
            val rings = listOf(1.42f to Color(0xFFF2CF96), 1.66f to Color(0xFFD8B8D8), 1.88f to Color(0xFFB69AE0))
            if (jade) for ((k, tint) in rings) halfRing(r * k, 0.28f, r * 0.13f, tint.copy(alpha = 0.55f), front = false)
            if (jade) ball(c, r, Color(0xFFB4F4DC), Color(0xFF2E9A8C), Color(0xFF06262E)) else ball(c, r, Color(0xFFA8DCFF), Color(0xFF2A72B8), Color(0xFF071A38))
            val land = if (jade) Color(0xFF6CC088) else androidx.compose.ui.graphics.lerp(Color(0xFFA98A6A), Color(0xFF5CA86A), growth)
            for (i in 0 until 6) {
                val a = spot(i, 4) * 6.28f
                val d = r * 0.62f * spot(i, 5)
                val s = r * (0.16f + 0.16f * spot(i, 6))
                drawOval(land.copy(alpha = 0.72f), Offset(c.x + cos(a) * d - s, c.y + sin(a) * d - s * 0.6f), Size(2 * s, 1.2f * s))
            }
            drawCircle(Brush.linearGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)), c + Offset(-r * 0.2f, -r * 0.2f), c + Offset(r * 0.75f, r * 0.75f)), r, c)
            if (jade) {
                for ((k, tint) in rings) halfRing(r * k, 0.28f, r * 0.13f, tint.copy(alpha = 0.85f), front = true)
                for (i in 0 until 2) { val a = seconds * (0.20f - 0.04f * i) + 2.4f * i; ball(c + Offset(cos(a) * u * 0.86f, sin(a) * u * 0.42f), u * (0.06f - 0.02f * i), Color.White, Color(0xFFC8C0DC), Color(0xFF4A4268)) }
            }
        }
        WorldTier.GREAT -> {
            val n = 3 + (growth * 5f).toInt()
            val tints = listOf(0xFFEB9E70, 0xFFFAD68F, 0xFF4DA8F0, 0xFFE66B52, 0xFF70DBA8, 0xFFEBBD85, 0xFF9E9EFF, 0xFFCC8FF0)
            for (i in 0 until n) rotate(-15f, c) { val r = u * (0.31f + 0.086f * i); drawOval(Color.White.copy(alpha = 0.18f), Offset(c.x - r, c.y - r * 0.4f), Size(2 * r, 0.8f * r), style = Stroke(1.dp.toPx())) }
            light(c, u * 0.42f, 0f to Color(0xFFFFE9B0), 0.45f to Color(0xFFFFB648).copy(alpha = 0.6f), 1f to Color.Transparent)
            ball(c, u * 0.20f, Color(0xFFFFF6D0), Color(0xFFFFC458), Color(0xFFE88028))
            rotate(-15f, c) {
                for (i in 0 until n) {
                    val r = u * (0.31f + 0.086f * i)
                    val a = seconds * (0.42f / (1f + 0.55f * i)) + 2.39f * i + 0.6f
                    val tint = Color(tints[i])
                    ball(c + Offset(cos(a) * r, sin(a) * r * 0.4f), u * (0.036f + 0.02f * spot(i, 7)), androidx.compose.ui.graphics.lerp(tint, Color.White, 0.5f), tint, androidx.compose.ui.graphics.lerp(tint, Color.Black, 0.6f))
                }
            }
        }
        WorldTier.UNIVERSE -> {
            dots((260 + 120 * growth).toInt(), 2, 0.52f, -24f, 0.94f, Color(0xFFFFE8BC), Color(0xFF7C94FF))
            light(c, u * 0.30f, 0f to Color(0xFFFFF4D8), 0.35f to Color(0xFFFFDCA0).copy(alpha = 0.7f), 1f to Color.Transparent)
        }
        WorldTier.ETERNAL -> {
            val r = u * 0.74f
            drawCircle(Brush.radialGradient(0f to Color(0xFF1A2A5C), 0.7f to Color(0xFF0C2438), 1f to Color(0xFF6E78C8), center = c, radius = r), r, c)
            for (i in 0 until 5 + (growth * 4f).toInt()) {
                val a = 2.4f * i + seconds * 0.04f
                val d = if (i == 0) 0f else r * (0.44f + 0.05f * i - 0.14f * (i % 2))
                val at = c + Offset(cos(a) * d, sin(a) * d)
                val s = r * if (i == 0) 0.30f else 0.15f
                val tint = listOf(Color(0xFF9DB0FF), Color(0xFFFFA8CC), Color(0xFF8CE8EC))[i % 3]
                rotate(40f * i, at) { drawOval(Brush.radialGradient(listOf(Color(0xFFFFF4DC), tint.copy(alpha = 0.5f), Color.Transparent), at, s), Offset(at.x - s, at.y - s * 0.5f), Size(2 * s, s)) }
            }
            for (i in 0 until 60) { val a = 6.28f * spot(i, 8); val d = r * kotlin.math.sqrt(spot(i, 9)) * 0.95f; drawCircle(Color.White.copy(alpha = 0.3f + 0.4f * spot(i, 10)), 0.8.dp.toPx(), c + Offset(cos(a) * d, sin(a) * d)) }
            drawCircle(Color(0xFFFFE9BC).copy(alpha = 0.75f), r, c, style = Stroke(1.5.dp.toPx()))
        }
    }
}
