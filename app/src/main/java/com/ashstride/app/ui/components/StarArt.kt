package com.ashstride.app.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.ashstride.app.domain.FlameInfo
import com.ashstride.app.ui.theme.Gold
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

private const val TAU = 6.2831855f

/** Cheap deterministic noise in 0..1, stable between frames. */
private fun hash(n: Int): Float {
    var x = n * 374761393 + 668265263
    x = (x xor (x ushr 13)) * 1274126177
    x = x xor (x ushr 16)
    return (x and 0xFFFF) / 65535f
}

/**
 * Everything one star needs to draw itself. [c] is the centre of the box, [u] half its shorter side (every effect stays
 * inside it), [r] the star's own radius. [sway] and [dance] swing 0..1 and back; [rise] and [spin] run 0..1 and restart,
 * so anything built from whole multiples of them loops without a jump.
 */
private class K(
    val c: Offset,
    val u: Float,
    val r: Float,
    val pal: CrystalPalette,
    val lw: Float,
    val sway: Float,
    val dance: Float,
    val flicker: Float,
    val rise: Float,
    val spin: Float,
)

/** Radius of each star as a fraction of [K.u]. The wide effects (rays, jets, disks) are why some are small. */
private val RADII = floatArrayOf(
    0.78f, 0.60f, 0.54f, 0.50f, 0.44f, 0.80f, 0.36f, 0.26f,
    0.25f, 0.46f, 0.40f, 0.30f, 0.26f, 0.36f, 0.30f, 0.12f,
)

private val VOID = Color(0xFF010104)

private fun circlePath(c: Offset, r: Float): Path = Path().apply { addOval(Rect(c.x - r, c.y - r, c.x + r, c.y + r)) }

private fun DrawScope.glow(c: Offset, rad: Float, color: Color, a: Float) {
    if (rad <= 0f || a <= 0f) return
    drawCircle(
        Brush.radialGradient(listOf(color.copy(alpha = a), color.copy(alpha = a * 0.32f), Color.Transparent), center = c, radius = rad),
        radius = rad,
        center = c,
    )
}

/** A lit ball: bright heart high on the left, the shadow side low on the right. */
private fun DrawScope.sphere(c: Offset, r: Float, pal: CrystalPalette) {
    drawCircle(
        Brush.radialGradient(
            listOf(pal.hot, pal.light, pal.base, pal.deep),
            center = Offset(c.x - r * 0.28f, c.y - r * 0.30f),
            radius = r * 1.5f,
        ),
        radius = r,
        center = c,
    )
}

/** Darkens the edge of a ball so it reads as round. */
private fun DrawScope.limb(c: Offset, r: Float, a: Float) {
    drawCircle(
        Brush.radialGradient(0.62f to Color.Transparent, 1f to Color.Black.copy(alpha = a), center = c, radius = r),
        radius = r,
        center = c,
    )
}

private val rayPath = Path()

/** A ring of thin triangular rays from [r0] out to [r1]; every other one is shorter by [short]. */
private fun DrawScope.rays(c: Offset, r0: Float, r1: Float, n: Int, rot: Float, color: Color, a: Float, halfWidth: Float, short: Float = 0.45f, pulse: Float = 0f) {
    for (i in 0 until n) {
        val ang = rot + TAU * i / n
        val len = (if (i % 2 == 0) r1 else r0 + (r1 - r0) * short) * (1f + pulse * (hash(i) - 0.5f))
        val ca = cos(ang)
        val sa = sin(ang)
        val px = -sa
        val py = ca
        rayPath.reset()
        rayPath.moveTo(c.x + ca * r0 + px * halfWidth, c.y + sa * r0 + py * halfWidth)
        rayPath.lineTo(c.x + ca * len, c.y + sa * len)
        rayPath.lineTo(c.x + ca * r0 - px * halfWidth, c.y + sa * r0 - py * halfWidth)
        rayPath.close()
        drawPath(rayPath, color.copy(alpha = a))
    }
}

/** A four-point glint with a soft dot at its middle. */
private fun DrawScope.sparkle4(x: Float, y: Float, s: Float, a: Float, col: Color, lw: Float) {
    if (a <= 0.02f) return
    val cc = col.copy(alpha = a.coerceIn(0f, 1f))
    drawLine(cc, Offset(x - s, y), Offset(x + s, y), strokeWidth = lw, cap = StrokeCap.Round)
    drawLine(cc, Offset(x, y - s * 1.3f), Offset(x, y + s * 1.3f), strokeWidth = lw, cap = StrokeCap.Round)
    drawCircle(cc, radius = lw * 1.2f, center = Offset(x, y))
}

/** Half of a tilted ellipse: the near half is the lower one on screen. */
private fun DrawScope.ringHalf(c: Offset, rx: Float, ry: Float, tilt: Float, front: Boolean, color: Color, width: Float) {
    if (width <= 0f) return
    rotate(tilt, c) {
        drawArc(
            color = color,
            startAngle = if (front) 0f else 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(c.x - rx, c.y - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(width),
        )
    }
}

/** Point on a tilted ellipse at angle [th] (radians). */
private fun ellipsePoint(c: Offset, rx: Float, ry: Float, tilt: Float, th: Float): Offset {
    val ex = rx * cos(th)
    val ey = ry * sin(th)
    val a = (tilt * PI / 180.0).toFloat()
    return Offset(c.x + ex * cos(a) - ey * sin(a), c.y + ex * sin(a) + ey * cos(a))
}

/** A glowing accretion disk seen at a slant: bands of orange fading outward, with a hot spot orbiting in it. */
private fun DrawScope.diskHalf(k: K, scale: Float, tilt: Float, front: Boolean, color: Color, bands: Int = 4) {
    for (b in 0 until bands) {
        val f = b / (bands - 1).toFloat()
        val rx = k.r * scale * (1.18f + 0.30f * b)
        val ry = rx * 0.27f
        val band = androidx.compose.ui.graphics.lerp(k.pal.hot, color, f)
        ringHalf(k.c, rx, ry, tilt, front, band.copy(alpha = 0.95f - 0.17f * b), k.r * scale * (0.20f - 0.035f * b))
    }
    val rx = k.r * scale * 1.55f
    val ry = rx * 0.27f
    val th = TAU * k.rise
    if ((sin(th) > 0f) == front) {
        val p = ellipsePoint(k.c, rx, ry, tilt, th)
        glow(p, k.r * scale * 0.5f, Color.White, 0.8f)
    }
}

// ---- The nine stars -----------------------------------------------------------------------------------------------

private fun DrawScope.protostar(k: K) {
    val c = k.c
    val pal = k.pal
    glow(c, k.r * 1.5f, pal.glow, 0.30f)
    rotate(-20f, c) {
        // Flat dusty disk.
        drawOval(
            Brush.radialGradient(listOf(pal.glow.copy(alpha = 0.34f), pal.deep.copy(alpha = 0.22f), Color.Transparent), center = c, radius = k.r * 1.2f),
            topLeft = Offset(c.x - k.r * 1.2f, c.y - k.r * 0.72f),
            size = Size(k.r * 2.4f, k.r * 1.44f),
        )
        for (arm in 0 until 3) {
            for (j in 0..34) {
                val t = j / 34f
                val ang = TAU * arm / 3f + t * 3.6f + TAU * k.spin
                val rad = k.r * (0.14f + 1.0f * t)
                val p = Offset(c.x + cos(ang) * rad, c.y + sin(ang) * rad * 0.58f)
                val col = androidx.compose.ui.graphics.lerp(pal.hot, pal.base, t)
                drawCircle(col.copy(alpha = ((1f - t) * 0.85f + 0.1f).coerceIn(0f, 1f)), k.r * 0.075f * (1f - t * 0.55f), p)
            }
        }
    }
    glow(c, k.r * 0.55f, pal.hot, 0.85f)
    drawCircle(pal.hot, k.r * 0.17f, c)
}

private fun DrawScope.brownDwarf(k: K) {
    val c = k.c
    val pal = k.pal
    val r = k.r
    glow(c, r * 1.7f, pal.glow, 0.20f)
    sphere(c, r, pal)
    clipPath(circlePath(c, r)) {
        for (i in 0 until 8) {
            val y = c.y - r + (i + 0.5f) * 2f * r / 8f
            val shift = sin(TAU * (k.spin + i * 0.125f)) * r * 0.05f
            val col = if (i % 2 == 0) pal.deep.copy(alpha = 0.32f) else pal.hot.copy(alpha = 0.16f)
            drawRect(col, Offset(c.x - r, y - r * 0.075f + shift), Size(2f * r, r * 0.15f))
        }
        // A storm drifting round on its band.
        val sx = c.x + sin(TAU * k.spin) * r * 0.55f
        drawOval(pal.hot.copy(alpha = 0.40f), Offset(sx - r * 0.17f, c.y + r * 0.22f), Size(r * 0.34f, r * 0.17f))
    }
    limb(c, r, 0.55f)
    drawCircle(pal.rim.copy(alpha = 0.45f), r, c, style = Stroke(k.lw))
}

private fun DrawScope.redDwarf(k: K) {
    val c = k.c
    val pal = k.pal
    val r = k.r
    glow(c, r * 2.0f, pal.glow, 0.34f + 0.08f * k.flicker)
    // Short prominences licking off the edge.
    rays(c, r * 0.92f, r * (1.30f + 0.10f * k.dance), 14, TAU * k.spin * 0.5f, pal.glow, 0.55f, r * 0.10f, 0.55f, 0.25f * k.flicker)
    sphere(c, r, pal)
    clipPath(circlePath(c, r)) {
        for (i in 0 until 7) {
            val a = hash(i) * TAU + TAU * k.spin
            val d = r * 0.62f * sqrt(hash(i + 9))
            drawCircle(pal.deep.copy(alpha = 0.35f), r * (0.08f + 0.07f * hash(i + 4)), Offset(c.x + cos(a) * d, c.y + sin(a) * d))
        }
    }
    limb(c, r, 0.40f)
    drawCircle(pal.rim.copy(alpha = 0.5f), r, c, style = Stroke(k.lw))
}

private fun DrawScope.yellowDwarf(k: K) {
    val c = k.c
    val pal = k.pal
    val r = k.r
    glow(c, r * 2.6f, pal.glow, 0.34f + 0.06f * k.flicker)
    rays(c, r * 0.95f, r * 1.68f, 18, TAU * k.spin * 0.5f, pal.light, 0.60f, r * 0.075f, 0.55f, 0.18f * k.flicker)
    val tilt = -20f
    ringHalf(c, r * 1.95f, r * 0.62f, tilt, false, pal.rim.copy(alpha = 0.35f), k.lw)
    val th = TAU * k.spin * 2f
    val planetBack = sin(th) <= 0f
    val pp = ellipsePoint(c, r * 1.95f, r * 0.62f, tilt, th)
    if (planetBack) drawCircle(pal.hot, r * 0.11f, pp)
    sphere(c, r, pal)
    clipPath(circlePath(c, r)) {
        for (i in 0 until 9) {
            val a = hash(i + 20) * TAU + TAU * k.spin
            val d = r * 0.78f * sqrt(hash(i + 31))
            drawCircle(pal.deep.copy(alpha = 0.16f), r * (0.05f + 0.06f * hash(i + 2)), Offset(c.x + cos(a) * d, c.y + sin(a) * d))
        }
    }
    limb(c, r, 0.30f)
    ringHalf(c, r * 1.95f, r * 0.62f, tilt, true, pal.rim.copy(alpha = 0.6f), k.lw * 1.2f)
    if (!planetBack) drawCircle(pal.hot, r * 0.11f, pp)
}

private fun DrawScope.blueGiant(k: K) {
    val c = k.c
    val pal = k.pal
    val r = k.r
    glow(c, r * 3.0f, pal.glow, 0.46f + 0.10f * k.flicker)
    rays(c, r * 0.9f, r * 2.1f, 28, TAU * k.spin * 0.5f, pal.rim, 0.55f, r * 0.045f, 0.5f, 0.2f * k.flicker)
    rays(c, r * 0.9f, r * 1.5f, 14, TAU * (k.spin * 0.5f + 0.03f), pal.hot, 0.70f, r * 0.07f, 0.6f)
    sphere(c, r, pal)
    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.55f), Color.Transparent), center = c, radius = r * 0.7f), r * 0.7f, c)
    drawCircle(pal.rim.copy(alpha = 0.85f), r, c, style = Stroke(k.lw * 1.3f))
}

private fun DrawScope.redSupergiant(k: K) {
    val c = k.c
    val pal = k.pal
    val r = k.r
    glow(c, r * 1.35f, pal.glow, 0.38f + 0.06f * k.flicker)
    val body = Path()
    val n = 56
    for (i in 0..n) {
        val a = TAU * i / n
        val rad = r * (1f + 0.045f * sin(5f * a + TAU * k.spin) + 0.03f * sin(9f * a - TAU * 2f * k.spin) + 0.015f * k.flicker)
        val x = c.x + cos(a) * rad
        val y = c.y + sin(a) * rad
        if (i == 0) body.moveTo(x, y) else body.lineTo(x, y)
    }
    body.close()
    drawPath(
        body,
        Brush.radialGradient(listOf(pal.hot, pal.light, pal.base, pal.deep), center = Offset(c.x - r * 0.25f, c.y - r * 0.28f), radius = r * 1.5f),
    )
    clipPath(body) {
        for (i in 0 until 14) {
            val a = hash(i) * TAU + TAU * k.spin
            val d = r * 0.82f * sqrt(hash(i + 40))
            val rad = r * (0.13f + 0.12f * hash(i + 70))
            val col = if (i % 2 == 0) pal.hot.copy(alpha = 0.30f) else pal.deep.copy(alpha = 0.36f)
            drawCircle(col, rad, Offset(c.x + cos(a) * d, c.y + sin(a) * d))
        }
    }
    drawPath(body, pal.rim.copy(alpha = 0.55f), style = Stroke(k.lw))
}

private fun DrawScope.supernova(k: K) {
    val c = k.c
    val pal = k.pal
    val r = k.r
    // Nebula clouds thrown outward.
    for (i in 0 until 6) {
        val a = TAU * i / 6f + 0.5f + TAU * k.spin * 0.5f
        val d = k.u * (0.42f + 0.1f * hash(i))
        glow(Offset(c.x + cos(a) * d, c.y + sin(a) * d), k.u * 0.40f, if (i % 2 == 0) pal.glow else pal.deep, 0.30f)
    }
    glow(c, k.u * 0.95f, pal.glow, 0.34f + 0.08f * k.flicker)
    // Shock rings spreading out and fading.
    for (i in 0 until 2) {
        val ph = (k.rise + i * 0.5f) % 1f
        drawCircle(pal.rim.copy(alpha = (1f - ph) * 0.55f), r * 1.1f + ph * (k.u * 0.96f - r * 1.1f), c, style = Stroke(k.lw * (1.6f - ph)))
    }
    rays(c, r * 0.5f, k.u * 0.96f, 16, TAU * k.spin * 0.25f, pal.hot, 0.80f, r * 0.12f, 0.42f, 0.2f * k.flicker)
    rays(c, r * 0.5f, k.u * 0.70f, 16, TAU * (k.spin * 0.25f + 0.035f), pal.glow, 0.55f, r * 0.09f, 0.5f)
    // Debris.
    for (i in 0 until 24) {
        val p = (k.rise + hash(i)) % 1f
        val a = hash(i + 100) * TAU
        val d = r * 0.8f + p * (k.u * 0.95f - r * 0.8f)
        drawCircle((if (i % 3 == 0) pal.hot else pal.rim).copy(alpha = (1f - p) * 0.9f), k.lw * (1.8f - p), Offset(c.x + cos(a) * d, c.y + sin(a) * d))
    }
    sphere(c, r, pal)
    glow(c, r * 1.1f, Color.White, 0.8f)
    sparkle4(c.x, c.y, r * 1.2f, 0.9f, Color.White, k.lw * 1.1f)
}

private fun DrawScope.whiteDwarf(k: K) {
    val c = k.c
    val pal = k.pal
    val r = k.r
    glow(c, k.u * 0.85f, pal.glow, 0.42f + 0.08f * k.flicker)
    // Long diffraction spikes, slowly turning.
    rotate(k.spin * 90f, c) {
        for (q in 0 until 4) {
            val len = if (q % 2 == 0) k.u * 0.96f else k.u * 0.96f
            rotate(q * 90f, c) {
                rayPath.reset()
                rayPath.moveTo(c.x, c.y - r * 0.28f)
                rayPath.lineTo(c.x + len, c.y)
                rayPath.lineTo(c.x, c.y + r * 0.28f)
                rayPath.close()
                drawPath(rayPath, Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.9f), pal.glow.copy(alpha = 0.35f), Color.Transparent), startX = c.x, endX = c.x + len))
            }
        }
    }
    rotate(45f + k.spin * 90f, c) {
        for (q in 0 until 4) {
            val len = k.u * 0.5f
            rotate(q * 90f, c) {
                rayPath.reset()
                rayPath.moveTo(c.x, c.y - r * 0.16f)
                rayPath.lineTo(c.x + len, c.y)
                rayPath.lineTo(c.x, c.y + r * 0.16f)
                rayPath.close()
                drawPath(rayPath, Brush.horizontalGradient(listOf(pal.rim.copy(alpha = 0.6f), Color.Transparent), startX = c.x, endX = c.x + len))
            }
        }
    }
    sphere(c, r, pal)
    glow(c, r * 1.3f, Color.White, 0.75f)
    drawCircle(Color.White, r * 0.62f, c)
}

private fun DrawScope.pulsar(k: K) {
    val c = k.c
    val pal = k.pal
    val r = k.r
    glow(c, k.u * 0.8f, pal.glow, 0.30f)
    // Magnetic field lines.
    for (i in 0 until 3) {
        rotate(-30f + i * 60f, c) {
            drawOval(
                pal.glow.copy(alpha = 0.35f),
                topLeft = Offset(c.x - r * 2.9f, c.y - r * 1.25f),
                size = Size(r * 5.8f, r * 2.5f),
                style = Stroke(k.lw),
            )
        }
    }
    // The two beams, sweeping round once a spin.
    rotate(TAU * 0f + k.rise * 360f + 25f, c) {
        for (dir in intArrayOf(-1, 1)) {
            val len = k.u * 0.97f
            rayPath.reset()
            rayPath.moveTo(c.x, c.y - r * 0.55f)
            rayPath.lineTo(c.x + dir * len, c.y - r * 0.12f)
            rayPath.lineTo(c.x + dir * len, c.y + r * 0.12f)
            rayPath.lineTo(c.x, c.y + r * 0.55f)
            rayPath.close()
            drawPath(
                rayPath,
                Brush.horizontalGradient(
                    if (dir > 0) listOf(Color.White.copy(alpha = 0.95f), pal.glow.copy(alpha = 0.45f), Color.Transparent)
                    else listOf(Color.White.copy(alpha = 0.95f), pal.glow.copy(alpha = 0.45f), Color.Transparent).reversed(),
                    startX = if (dir > 0) c.x else c.x - len,
                    endX = if (dir > 0) c.x + len else c.x,
                ),
            )
        }
    }
    sphere(c, r, pal)
    glow(c, r * 1.2f, Color.White, 0.8f)
    drawCircle(Color.White, r * 0.55f, c)
    drawCircle(pal.rim.copy(alpha = 0.9f), r, c, style = Stroke(k.lw))
}

// ---- The seven forms of the black hole ---------------------------------------------------------------------------

private fun DrawScope.collapse(k: K) {
    val c = k.c
    val pal = k.pal
    val r = k.r
    glow(c, k.u * 0.95f, pal.glow, 0.28f)
    // Shells falling inward.
    for (i in 0 until 3) {
        val ph = (k.rise + i / 3f) % 1f
        drawCircle(pal.rim.copy(alpha = ph * 0.6f), r * (2.0f - 1.35f * ph), c, style = Stroke(k.lw * 1.3f))
    }
    // Matter streaming into the core.
    for (i in 0 until 26) {
        val p = (k.rise * (1 + i % 2) + hash(i)) % 1f
        val a = hash(i + 200) * TAU + p * 1.6f
        val d = r * 0.30f + (1f - p) * (k.u * 0.96f - r * 0.30f)
        val col = if (i % 3 == 0) pal.hot else pal.light
        drawCircle(col.copy(alpha = p * 0.9f), k.lw * (0.8f + 1.4f * p), Offset(c.x + cos(a) * d, c.y + sin(a) * d))
    }
    val shrink = 0.80f + 0.06f * k.flicker
    sphere(c, r * 0.62f * shrink, pal)
    glow(c, r * 0.9f, Color.White, 0.8f)
    drawCircle(Color.White, r * 0.16f, c)
}

private fun DrawScope.singularity(k: K) {
    val c = k.c
    val pal = k.pal
    val r = k.r
    // Lensed light round the edge.
    drawCircle(
        Brush.radialGradient(0.55f to Color.Transparent, 0.74f to pal.glow.copy(alpha = 0.55f), 0.88f to pal.glow.copy(alpha = 0.18f), 1f to Color.Transparent, center = c, radius = r * 1.95f),
        radius = r * 1.95f,
        center = c,
    )
    drawCircle(VOID, r, c)
    drawCircle(pal.rim.copy(alpha = 0.95f), r * 1.04f, c, style = Stroke(k.lw * 1.8f))
    drawCircle(pal.glow.copy(alpha = 0.40f), r * 1.20f, c, style = Stroke(k.lw))
    // A bright arc of light sweeping round the ring.
    rotate(k.spin * 720f, c) {
        drawArc(Color.White.copy(alpha = 0.9f), -20f, 60f, false, Offset(c.x - r * 1.04f, c.y - r * 1.04f), Size(r * 2.08f, r * 2.08f), style = Stroke(k.lw * 2.4f, cap = StrokeCap.Round))
    }
    // A star bent round the hole.
    val th = TAU * k.spin * 2f
    val sx = c.x + cos(th) * r * 1.95f
    val sy = c.y + sin(th) * r * 1.95f * 0.75f
    sparkle4(sx, sy, k.lw * 4f, 0.9f, pal.hot, k.lw * 0.9f)
}

private fun DrawScope.accretionDisk(k: K) {
    val c = k.c
    val pal = k.pal
    val r = k.r
    glow(c, k.u * 0.98f, pal.glow, 0.26f + 0.05f * k.flicker)
    val tilt = -14f
    diskHalf(k, 1f, tilt, false, pal.base)
    // The far side of the disk, bent over the top and under the bottom of the hole.
    drawArc(pal.light.copy(alpha = 0.8f), 200f, 140f, false, Offset(c.x - r * 1.28f, c.y - r * 1.28f), Size(r * 2.56f, r * 2.56f), style = Stroke(r * 0.16f, cap = StrokeCap.Round))
    drawArc(pal.base.copy(alpha = 0.55f), 20f, 140f, false, Offset(c.x - r * 1.28f, c.y - r * 1.28f), Size(r * 2.56f, r * 2.56f), style = Stroke(r * 0.09f, cap = StrokeCap.Round))
    drawCircle(VOID, r, c)
    drawCircle(pal.rim.copy(alpha = 0.7f), r * 1.02f, c, style = Stroke(k.lw * 1.2f))
    diskHalf(k, 1f, tilt, true, pal.base)
}

private fun DrawScope.quasarJet(k: K) {
    val c = k.c
    val pal = k.pal
    val r = k.r
    glow(c, k.u * 0.95f, pal.glow, 0.22f)
    rotate(-12f, c) {
        for (dir in intArrayOf(-1, 1)) {
            val len = k.u * 0.97f * dir
            // Wide faint sheath, then the bright narrow beam.
            rayPath.reset()
            rayPath.moveTo(c.x - r * 0.65f, c.y)
            rayPath.lineTo(c.x - r * 0.22f, c.y + len)
            rayPath.lineTo(c.x + r * 0.22f, c.y + len)
            rayPath.lineTo(c.x + r * 0.65f, c.y)
            rayPath.close()
            drawPath(rayPath, Brush.linearGradient(listOf(pal.glow.copy(alpha = 0.50f), Color.Transparent), start = c, end = Offset(c.x, c.y + len)))
            rayPath.reset()
            rayPath.moveTo(c.x - r * 0.24f, c.y)
            rayPath.lineTo(c.x - r * 0.05f, c.y + len)
            rayPath.lineTo(c.x + r * 0.05f, c.y + len)
            rayPath.lineTo(c.x + r * 0.24f, c.y)
            rayPath.close()
            drawPath(rayPath, Brush.linearGradient(listOf(Color.White.copy(alpha = 0.95f), pal.light.copy(alpha = 0.55f), Color.Transparent), start = c, end = Offset(c.x, c.y + len)))
            // Knots of plasma racing out.
            for (i in 0 until 3) {
                val p = (k.rise + i / 3f) % 1f
                val y = c.y + dir * (r * 0.5f + p * (k.u * 0.92f - r * 0.5f))
                drawCircle(Color.White.copy(alpha = (1f - p) * 0.95f), k.lw * (2.4f - p * 1.4f), Offset(c.x, y))
            }
        }
    }
    val tilt = -14f
    diskHalf(k, 0.9f, tilt, false, pal.base, 3)
    drawCircle(VOID, r, c)
    drawCircle(pal.rim.copy(alpha = 0.8f), r * 1.02f, c, style = Stroke(k.lw * 1.2f))
    diskHalf(k, 0.9f, tilt, true, pal.base, 3)
}

private fun DrawScope.supermassive(k: K) {
    val c = k.c
    val pal = k.pal
    val r = k.r
    glow(c, k.u * 1.0f, pal.glow, 0.30f)
    // Lensed halo.
    drawCircle(
        Brush.radialGradient(0.5f to Color.Transparent, 0.72f to pal.light.copy(alpha = 0.42f), 1f to Color.Transparent, center = c, radius = r * 2.1f),
        radius = r * 2.1f,
        center = c,
    )
    val tilt = 16f
    // Wide violet disk, drawn as broad bands.
    for (b in 0 until 3) {
        val rx = r * (1.55f + 0.38f * b)
        ringHalf(c, rx, rx * 0.30f, tilt, false, androidx.compose.ui.graphics.lerp(pal.light, pal.base, b / 2f).copy(alpha = 0.85f - 0.2f * b), r * (0.26f - 0.06f * b))
    }
    drawCircle(VOID, r, c)
    drawCircle(pal.rim.copy(alpha = 0.8f), r * 1.03f, c, style = Stroke(k.lw * 1.4f))
    for (b in 0 until 3) {
        val rx = r * (1.55f + 0.38f * b)
        ringHalf(c, rx, rx * 0.30f, tilt, true, androidx.compose.ui.graphics.lerp(pal.light, pal.base, b / 2f).copy(alpha = 0.95f - 0.2f * b), r * (0.26f - 0.06f * b))
    }
    // Stars in orbit round it.
    for (i in 0 until 3) {
        val th = TAU * (k.spin * (2 + i) + i / 3f)
        val rx = r * (2.3f + 0.35f * i)
        val p = ellipsePoint(c, rx, rx * 0.30f, tilt, th)
        if (sin(th) > 0f || i == 0) sparkle4(p.x, p.y, k.lw * 3.4f, 0.9f, pal.hot, k.lw * 0.9f)
    }
}

private fun DrawScope.hawkingDecay(k: K) {
    val c = k.c
    val pal = k.pal
    val r = k.r
    glow(c, k.u * 0.9f, pal.glow, 0.16f)
    val core = r * (0.98f - 0.05f * k.flicker)
    drawCircle(Brush.radialGradient(listOf(VOID, VOID, pal.deep), center = c, radius = core * 1.25f), core * 1.25f, c)
    // A fading, dashed event horizon.
    drawCircle(
        pal.rim.copy(alpha = 0.45f + 0.25f * k.flicker),
        r * 1.20f,
        c,
        style = Stroke(k.lw * 1.2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(k.lw * 3.4f, k.lw * 3.4f), k.spin * k.lw * 6.8f * 20f)),
    )
    // Particles slipping away, some in pairs.
    for (i in 0 until 26) {
        val p = (k.rise + hash(i)) % 1f
        val a = hash(i + 300) * TAU + p * 0.6f
        val d = r * 1.2f + p * (k.u * 0.96f - r * 1.2f)
        val col = if (i % 3 == 0) pal.hot else pal.light
        val pos = Offset(c.x + cos(a) * d, c.y + sin(a) * d)
        drawCircle(col.copy(alpha = (1f - p) * 0.9f), k.lw * (2.0f * (1f - p) + 0.5f), pos)
        if (i % 5 == 0) sparkle4(pos.x, pos.y, k.lw * 3f * (1f - p), (1f - p), pal.hot, k.lw * 0.8f)
    }
}

private fun DrawScope.microReset(k: K) {
    val c = k.c
    val pal = k.pal
    val r = k.r
    glow(c, k.u * 0.9f, pal.glow, 0.30f + 0.08f * k.flicker)
    // Rebirth: rings of light spreading out from the last point.
    for (i in 0 until 3) {
        val ph = (k.rise + i / 3f) % 1f
        drawCircle(pal.rim.copy(alpha = (1f - ph) * 0.65f), r * 1.6f + ph * (k.u * 0.92f - r * 1.6f), c, style = Stroke(k.lw * (1.8f - ph)))
    }
    // The seed of the next star: a tiny spiral turning round the point.
    for (arm in 0 until 2) {
        for (j in 0..16) {
            val t = j / 16f
            val ang = TAU * arm / 2f + t * 3.2f + TAU * k.spin * 2f
            val rad = r * (2.0f + 3.4f * t)
            drawCircle(pal.hot.copy(alpha = (1f - t) * 0.9f), k.lw * (1.7f - t), Offset(c.x + cos(ang) * rad, c.y + sin(ang) * rad * 0.7f))
        }
    }
    drawCircle(pal.rim.copy(alpha = 0.95f), r * 1.35f, c, style = Stroke(k.lw * 1.4f))
    drawCircle(VOID, r, c)
    drawCircle(Color.White.copy(alpha = 0.9f), r * 1.1f, c, style = Stroke(k.lw * 1.6f))
    sparkle4(c.x, c.y - r * 2.6f, k.lw * 4.5f, 0.55f + 0.45f * k.flicker, pal.hot, k.lw)
}

/**
 * Draws the star [info] describes into the whole drawing area, centred. Sixteen stars (see [com.ashstride.app.domain.FlameEngine]);
 * [halo] adds the wide glow behind them for the big views and leaves it out for small icons. [sway], [dance] and [flicker]
 * swing 0..1 and back, [rise] and [spin] run 0..1 and restart.
 */
internal fun DrawScope.drawStar(
    info: FlameInfo,
    sway: Float,
    dance: Float,
    flicker: Float,
    rise: Float,
    spin: Float,
    halo: Boolean,
) {
    val st = flameStyle(info)
    val pal = crystalPalette(info)
    val u = min(size.width, size.height) / 2f
    if (u <= 0f) return
    val c = Offset(size.width / 2f, size.height / 2f)
    val grow = 0.90f + 0.10f * st.heat
    val r = u * RADII[st.star] * grow
    val lw = max(1.dp.toPx(), u * 0.012f)
    val k = K(c, u, r, pal, lw, sway, dance, flicker, rise, spin)

    if (halo && st.star != 10 && st.star != 15) {
        glow(c, u * 1.0f, pal.glow, 0.16f + 0.04f * flicker)
    }

    when (st.star) {
        0 -> protostar(k)
        1 -> brownDwarf(k)
        2 -> redDwarf(k)
        3 -> yellowDwarf(k)
        4 -> blueGiant(k)
        5 -> redSupergiant(k)
        6 -> supernova(k)
        7 -> whiteDwarf(k)
        8 -> pulsar(k)
        9 -> collapse(k)
        10 -> singularity(k)
        11 -> accretionDisk(k)
        12 -> quasarJet(k)
        13 -> supermassive(k)
        14 -> hawkingDecay(k)
        else -> microReset(k)
    }

    // A mended streak: a thin gold thread orbiting the star.
    if (info.hasMendSeam) {
        rotate(spin * 360f, c) {
            drawCircle(
                Gold.copy(alpha = 0.85f),
                u * 0.94f,
                c,
                style = Stroke(lw * 1.1f, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(lw * 5f, lw * 4f), 0f)),
            )
        }
    }
}
