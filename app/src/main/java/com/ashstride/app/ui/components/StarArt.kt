package com.ashstride.app.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.ashstride.app.domain.FlameInfo
import com.ashstride.app.ui.theme.Gold
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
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

/**
 * Radius of each star as a fraction of [K.u]. Indices 0..9 are the stars and the collapse; 10..15 are the black holes of the
 * size comparison (V723 Mon, M33 X-7, Sagittarius A*, M87*, OJ 287, TON 618): their radius is the hole, the disk reaches far beyond.
 */
private val RADII = floatArrayOf(
    0.74f, 0.58f, 0.50f, 0.52f, 0.52f, 0.80f, 0.30f, 0.22f,
    0.24f, 0.46f, 0.18f, 0.21f, 0.24f, 0.27f, 0.29f, 0.30f,
)

private val VOID = Color(0xFF010104)

private fun circlePath(c: Offset, r: Float): Path = Path().apply { addOval(Rect(c.x - r, c.y - r, c.x + r, c.y + r)) }

// ---- Shared brushes -----------------------------------------------------------------------------------------------

/** A soft round glow that fades to nothing at [rad]. */
private fun DrawScope.glow(c: Offset, rad: Float, color: Color, a: Float) {
    if (rad <= 0f || a <= 0f) return
    drawCircle(
        Brush.radialGradient(listOf(color.copy(alpha = a), color.copy(alpha = a * 0.32f), Color.Transparent), center = c, radius = rad),
        radius = rad,
        center = c,
    )
}

/** A soft shell: clear inside [r0], brightest there, fading out to [r1]. Draw it before the ball it surrounds. */
private fun DrawScope.halo(c: Offset, r0: Float, r1: Float, color: Color, a: Float) {
    val f = (r0 / r1).coerceIn(0.05f, 0.95f)
    val m = (f + 1f) / 2f
    drawCircle(
        Brush.radialGradient(f to color.copy(alpha = a), m to color.copy(alpha = a * 0.30f), 1f to Color.Transparent, center = c, radius = r1),
        radius = r1,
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
private val bandPath = Path()
private val annPath = Path()

/** A tapered beam along [angle] degrees from [from] to [len] out, [w0] wide at the start and [w1] at the end, fading away. */
private fun DrawScope.cone(c: Offset, angle: Float, from: Float, len: Float, w0: Float, w1: Float, color: Color, a: Float) {
    rotate(angle, c) {
        rayPath.reset()
        rayPath.moveTo(c.x + from, c.y - w0)
        rayPath.lineTo(c.x + len, c.y - w1)
        rayPath.lineTo(c.x + len, c.y + w1)
        rayPath.lineTo(c.x + from, c.y + w0)
        rayPath.close()
        drawPath(
            rayPath,
            Brush.horizontalGradient(
                listOf(color.copy(alpha = a), color.copy(alpha = a * 0.35f), Color.Transparent),
                startX = c.x + from,
                endX = c.x + len,
            ),
        )
    }
}

/** A flat elliptical ring between [rxIn] and [rxOut] (horizontal radii); [ry] is the squash. Zero [rxIn] gives a full ellipse. */
private fun DrawScope.band(c: Offset, rxIn: Float, rxOut: Float, ry: Float, brush: Brush) {
    annPath.reset()
    annPath.fillType = PathFillType.EvenOdd
    annPath.addOval(Rect(c.x - rxOut, c.y - rxOut * ry, c.x + rxOut, c.y + rxOut * ry))
    if (rxIn > 0f) annPath.addOval(Rect(c.x - rxIn, c.y - rxIn * ry, c.x + rxIn, c.y + rxIn * ry))
    drawPath(annPath, brush)
}

/** A four-point glint with a soft dot at its middle. */
private fun DrawScope.sparkle4(x: Float, y: Float, s: Float, a: Float, col: Color, lw: Float) {
    if (a <= 0.02f) return
    val cc = col.copy(alpha = a.coerceIn(0f, 1f))
    drawLine(cc, Offset(x - s, y), Offset(x + s, y), strokeWidth = lw, cap = StrokeCap.Round)
    drawLine(cc, Offset(x, y - s * 1.3f), Offset(x, y + s * 1.3f), strokeWidth = lw, cap = StrokeCap.Round)
    drawCircle(cc, radius = lw * 1.2f, center = Offset(x, y))
}

/** Point on a tilted ellipse at angle [th] (radians). */
private fun ellipsePoint(c: Offset, rx: Float, ry: Float, tilt: Float, th: Float): Offset {
    val ex = rx * cos(th)
    val ey = ry * sin(th)
    val a = (tilt * PI / 180.0).toFloat()
    return Offset(c.x + ex * cos(a) - ey * sin(a), c.y + ex * sin(a) + ey * cos(a))
}

/** A soft patch on the surface of a turning ball: [lon] 0..1 round the equator, [lat] in radians. Hidden on the far side. */
private fun DrawScope.spot(k: K, lon: Float, lat: Float, size: Float, color: Color, a: Float) {
    val ph = TAU * (k.spin + lon)
    val vis = cos(ph)
    if (vis <= 0.05f) return
    val p = Offset(k.c.x + sin(ph) * cos(lat) * k.r, k.c.y + sin(lat) * k.r)
    scale(max(vis, 0.25f), 1f, p) { glow(p, size * k.r, color, a * min(1f, vis * 2f)) }
}

/** A prominence: a smooth loop of gas standing on the edge, [size] across, pointing [angle] degrees. Draw before the ball. */
private fun DrawScope.loop(k: K, angle: Float, size: Float, color: Color, a: Float) {
    val c = k.c
    val x0 = sqrt(max(0f, k.r * k.r - size * size))
    val tl = Offset(c.x + x0 - size, c.y - size)
    val sz = Size(size * 2f, size * 2f)
    rotate(angle, c) {
        drawArc(color.copy(alpha = a * 0.30f), -90f, 180f, false, tl, sz, style = Stroke(k.lw * 6f, cap = StrokeCap.Round))
        drawArc(color.copy(alpha = a), -90f, 180f, false, tl, sz, style = Stroke(k.lw * 1.8f, cap = StrokeCap.Round))
    }
}

private fun DrawScope.planet(p: Offset, rad: Float) {
    drawCircle(
        Brush.radialGradient(
            listOf(Color(0xFF9AD8FF), Color(0xFF3A86D8), Color(0xFF16346E)),
            center = Offset(p.x - rad * 0.3f, p.y - rad * 0.3f),
            radius = rad * 1.5f,
        ),
        radius = rad,
        center = p,
    )
}

// ---- The nine stars -----------------------------------------------------------------------------------------------

private fun DrawScope.protostar(k: K) {
    val c = k.c
    val pal = k.pal
    val r = k.r
    // The cloud it is falling out of.
    for (i in 0 until 5) {
        val a = TAU * (i / 5f + k.spin * 0.25f)
        glow(Offset(c.x + cos(a) * r * 0.55f, c.y + sin(a) * r * 0.45f), r * 0.60f, if (i % 2 == 0) pal.glow else pal.deep, 0.24f)
    }
    glow(c, r * 1.30f, pal.glow, 0.30f + 0.05f * k.flicker)
    // Twin outflows along the poles.
    cone(c, -72f, r * 0.12f, r * 1.30f, r * 0.05f, r * 0.26f, pal.hot, 0.30f)
    cone(c, 108f, r * 0.12f, r * 1.30f, r * 0.05f, r * 0.26f, pal.hot, 0.30f)
    // A flat disk of dust with clumps turning in it.
    rotate(-18f, c) {
        for (i in 0 until 4) {
            val e0 = r * (0.30f + 0.20f * i)
            band(c, e0, e0 + r * 0.16f, 0.30f, SolidColor(lerp(pal.hot, pal.deep, i / 3f).copy(alpha = 0.55f - 0.10f * i)))
        }
        for (i in 0 until 6) {
            val th = TAU * (k.spin * (1 + i % 2) + i / 6f)
            val rad = r * (0.40f + 0.20f * (i % 3))
            drawCircle(pal.hot.copy(alpha = 0.9f), r * 0.04f, Offset(c.x + cos(th) * rad, c.y + sin(th) * rad * 0.30f))
        }
    }
    glow(c, r * 0.50f, pal.hot, 0.85f)
    sphere(c, r * 0.22f, pal)
    drawCircle(Color.White, r * 0.07f, c)
}

private fun DrawScope.brownDwarf(k: K) {
    val c = k.c
    val pal = k.pal
    val r = k.r
    glow(c, r * 1.7f, pal.glow, 0.20f)
    sphere(c, r, pal)
    clipPath(circlePath(c, r)) {
        // Soft cloud bands that sway a little as the ball turns.
        for (i in 0 until 7) {
            val y0 = c.y - r + (i + 0.5f) * 2f * r / 7f
            bandPath.reset()
            for (j in 0..16) {
                val x = c.x - r + 2f * r * j / 16f
                val y = y0 + sin(TAU * (j / 16f * 1.3f + i * 0.21f + k.spin * (1 + i % 2))) * r * 0.035f
                if (j == 0) bandPath.moveTo(x, y) else bandPath.lineTo(x, y)
            }
            val dark = i % 2 == 0
            drawPath(
                bandPath,
                color = (if (dark) pal.deep else pal.hot).copy(alpha = if (dark) 0.30f else 0.16f),
                style = Stroke(r * 0.20f),
            )
        }
        spot(k, 0.1f, 0.35f, 0.30f, pal.hot, 0.45f)
        spot(k, 0.6f, -0.40f, 0.22f, pal.deep, 0.40f)
    }
    limb(c, r, 0.55f)
    drawCircle(pal.rim.copy(alpha = 0.40f), r, c, style = Stroke(k.lw))
}

private fun DrawScope.redDwarf(k: K) {
    val c = k.c
    val pal = k.pal
    val r = k.r
    glow(c, r * 1.9f, pal.glow, 0.32f + 0.07f * k.flicker)
    loop(k, -48f + 14f * k.sway, r * (0.34f + 0.08f * k.dance), pal.hot, 0.80f)
    loop(k, 146f - 10f * k.sway, r * 0.26f, pal.glow, 0.70f)
    sphere(c, r, pal)
    clipPath(circlePath(c, r)) {
        spot(k, 0.00f, 0.30f, 0.34f, pal.deep, 0.50f)
        spot(k, 0.35f, -0.25f, 0.26f, pal.deep, 0.45f)
        spot(k, 0.70f, 0.45f, 0.22f, pal.deep, 0.40f)
        spot(k, 0.18f, -0.50f, 0.30f, pal.hot, 0.30f)
        spot(k, 0.55f, 0.05f, 0.34f, pal.hot, 0.28f)
    }
    limb(c, r, 0.40f)
    drawCircle(pal.rim.copy(alpha = 0.45f), r, c, style = Stroke(k.lw))
}

private fun DrawScope.yellowDwarf(k: K) {
    val c = k.c
    val pal = k.pal
    val r = k.r
    glow(c, r * 1.9f, pal.glow, 0.34f + 0.06f * k.flicker)
    glow(c, r * 1.35f, pal.light, 0.32f)
    loop(k, -38f + 12f * k.sway, r * (0.40f + 0.06f * k.dance), pal.hot, 0.85f)
    loop(k, 120f - 8f * k.sway, r * 0.30f, pal.light, 0.75f)
    loop(k, 200f + 6f * k.sway, r * 0.22f, pal.light, 0.65f)
    // A world on its orbit.
    val tilt = -20f
    val orx = r * 1.78f
    val ory = r * 0.52f
    rotate(tilt, c) {
        drawOval(pal.rim.copy(alpha = 0.20f), Offset(c.x - orx, c.y - ory), Size(orx * 2f, ory * 2f), style = Stroke(k.lw * 0.9f))
    }
    val th = TAU * k.spin * 2f
    val pp = ellipsePoint(c, orx, ory, tilt, th)
    val behind = sin(th) <= 0f
    if (behind) planet(pp, r * 0.10f)
    sphere(c, r, pal)
    clipPath(circlePath(c, r)) {
        spot(k, 0.10f, 0.25f, 0.20f, pal.deep, 0.30f)
        spot(k, 0.55f, -0.30f, 0.16f, pal.deep, 0.28f)
        spot(k, 0.30f, 0.50f, 0.30f, Color.White, 0.22f)
        spot(k, 0.80f, -0.10f, 0.34f, Color.White, 0.18f)
    }
    limb(c, r, 0.30f)
    if (!behind) planet(pp, r * 0.10f)
}

private fun DrawScope.blueGiant(k: K) {
    val c = k.c
    val pal = k.pal
    val r = k.r
    glow(c, r * 1.85f, pal.glow, 0.46f + 0.08f * k.flicker)
    // A fast wind streaming off it.
    for (i in 0 until 18) {
        val p = (k.rise * (1 + i % 2) + hash(i)) % 1f
        val a = hash(i + 50) * TAU
        val d = r * 1.05f + p * (k.u * 0.96f - r * 1.05f)
        drawCircle(pal.rim.copy(alpha = (1f - p) * 0.70f), k.lw * (1.7f - p), Offset(c.x + cos(a) * d, c.y + sin(a) * d))
    }
    sphere(c, r, pal)
    clipPath(circlePath(c, r)) {
        spot(k, 0.10f, 0.30f, 0.55f, Color.White, 0.34f)
        spot(k, 0.55f, -0.30f, 0.45f, Color.White, 0.26f)
        spot(k, 0.85f, 0.45f, 0.40f, pal.deep, 0.30f)
    }
    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.45f), Color.Transparent), center = c, radius = r * 0.7f), r * 0.7f, c)
    drawCircle(pal.rim.copy(alpha = 0.85f), r, c, style = Stroke(k.lw * 1.2f))
    // Four thin glints, turning very slowly.
    for (q in 0 until 4) {
        cone(c, q * 90f + k.spin * 90f, r * 0.9f, k.u * 0.97f, r * 0.05f, r * 0.012f, Color.White, 0.65f)
    }
}

private fun DrawScope.redSupergiant(k: K) {
    val c = k.c
    val pal = k.pal
    val r = k.r
    // A hazy, swollen atmosphere.
    halo(c, r * 0.96f, r * 1.20f, pal.glow, 0.34f + 0.05f * k.flicker)
    for (i in 0 until 3) {
        val a = TAU * (i / 3f + k.spin * 0.5f)
        glow(Offset(c.x + cos(a) * r * 1.02f, c.y + sin(a) * r * 1.02f), r * 0.20f, pal.glow, 0.30f)
    }
    sphere(c, r, pal)
    clipPath(circlePath(c, r)) {
        // A few huge convection cells, soft at the edges.
        spot(k, 0.05f, 0.30f, 0.62f, pal.hot, 0.40f)
        spot(k, 0.40f, -0.35f, 0.58f, pal.hot, 0.36f)
        spot(k, 0.72f, 0.20f, 0.66f, pal.hot, 0.34f)
        spot(k, 0.22f, -0.10f, 0.50f, pal.deep, 0.42f)
        spot(k, 0.58f, 0.55f, 0.46f, pal.deep, 0.40f)
        spot(k, 0.90f, -0.55f, 0.44f, pal.deep, 0.38f)
    }
    limb(c, r, 0.50f)
    drawCircle(pal.rim.copy(alpha = 0.40f), r, c, style = Stroke(k.lw))
}

private fun DrawScope.supernova(k: K) {
    val c = k.c
    val pal = k.pal
    val r = k.r
    // Clouds thrown outward.
    for (i in 0 until 6) {
        val a = TAU * i / 6f + 0.5f + TAU * k.spin * 0.5f
        val d = k.u * (0.42f + 0.1f * hash(i))
        glow(Offset(c.x + cos(a) * d, c.y + sin(a) * d), k.u * 0.40f, if (i % 2 == 0) pal.glow else pal.deep, 0.30f)
    }
    glow(c, k.u * 0.95f, pal.glow, 0.34f + 0.08f * k.flicker)
    // Shock rings spreading and fading.
    for (i in 0 until 2) {
        val ph = (k.rise + i * 0.5f) % 1f
        drawCircle(pal.rim.copy(alpha = (1f - ph) * 0.55f), r * 1.1f + ph * (k.u * 0.96f - r * 1.1f), c, style = Stroke(k.lw * (1.6f - ph)))
    }
    // Ten fading beams of light; turning by two steps per loop keeps it seamless.
    for (i in 0 until 10) {
        val long = i % 2 == 0
        cone(c, 36f * i + 72f * k.spin, r * 0.6f, k.u * (if (long) 0.96f else 0.68f), r * 0.13f, r * 0.02f, if (long) pal.hot else pal.glow, if (long) 0.80f else 0.55f)
    }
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
    glow(c, k.u * 0.85f, pal.glow, 0.40f + 0.08f * k.flicker)
    // The shell of gas it shed, a faint tilted ring.
    rotate(-28f, c) {
        val rx = k.u * 0.80f
        val ry = k.u * 0.52f
        drawOval(pal.glow.copy(alpha = 0.10f), Offset(c.x - rx, c.y - ry), Size(rx * 2f, ry * 2f), style = Stroke(k.u * 0.12f))
        drawOval(pal.rim.copy(alpha = 0.30f), Offset(c.x - rx, c.y - ry), Size(rx * 2f, ry * 2f), style = Stroke(k.lw))
    }
    // Four glints, slowly turning, and four short ones between.
    for (q in 0 until 4) {
        cone(c, q * 90f + k.spin * 90f, r * 0.5f, k.u * 0.66f, r * 0.20f, r * 0.02f, Color.White, 0.85f)
        cone(c, 45f + q * 90f + k.spin * 90f, r * 0.5f, k.u * 0.38f, r * 0.12f, r * 0.02f, pal.rim, 0.55f)
    }
    sphere(c, r, pal)
    glow(c, r * 1.3f, Color.White, 0.75f)
    drawCircle(Color.White, r * 0.62f, c)
}

private fun DrawScope.pulsar(k: K) {
    val c = k.c
    val pal = k.pal
    val r = k.r
    glow(c, k.u * 0.8f, pal.glow, 0.28f)
    // Pulses of light spreading out.
    for (i in 0 until 2) {
        val ph = (k.rise + i * 0.5f) % 1f
        drawCircle(pal.rim.copy(alpha = (1f - ph) * 0.35f), r * 1.2f + ph * (k.u * 0.95f - r * 1.2f), c, style = Stroke(k.lw))
    }
    // Magnetic field loops.
    rotate(25f, c) {
        for (i in 0 until 3) {
            rotate(i * 60f, c) {
                drawOval(pal.glow.copy(alpha = 0.30f), Offset(c.x - r * 2.9f, c.y - r * 1.1f), Size(r * 5.8f, r * 2.2f), style = Stroke(k.lw))
            }
        }
    }
    // The two beams, a lighthouse sweep (two turns per loop).
    val sweep = k.spin * 720f + 25f
    for (dir in 0 until 2) {
        cone(c, sweep + dir * 180f, r * 0.5f, k.u * 0.97f, r * 0.55f, r * 0.14f, pal.glow, 0.40f)
        cone(c, sweep + dir * 180f, r * 0.5f, k.u * 0.97f, r * 0.22f, r * 0.05f, Color.White, 0.90f)
    }
    sphere(c, r, pal)
    glow(c, r * 1.2f, Color.White, 0.8f)
    drawCircle(Color.White, r * 0.55f, c)
    drawCircle(pal.rim.copy(alpha = 0.9f), r, c, style = Stroke(k.lw))
}

// ---- The black hole cycle -----------------------------------------------------------------------------------------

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

/**
 * One black hole of the size comparison, drawn in the flat, glowing style of the Kurzgesagt video: a big tilted disk in
 * bands of colour (inner band hottest), the dark body lit round its edge, and the far side of the disk bent over the top
 * and under the bottom of the hole.
 */
private class Hole(val rOut: Float, val bands: List<Color>, val lens: Color, val ry: Float)

private val HOLES: List<Hole> = listOf(
    // 0 V723 Mon: tiny, warm white to purple
    Hole(3.4f, listOf(Color(0xFFFFF2D6), Color(0xFFFFC27A), Color(0xFFF0793C), Color(0xFFB8407A), Color(0xFF6A2A8A)), Color(0xFFFF9A5A), 0.24f),
    // 1 M33 X-7: orange, red outside
    Hole(3.4f, listOf(Color(0xFFFFEBC8), Color(0xFFFFB060), Color(0xFFF2602C), Color(0xFFC02A24), Color(0xFF6A1A30)), Color(0xFFFF6A3A), 0.26f),
    // 2 Sagittarius A*: the orange ring
    Hole(3.4f, listOf(Color(0xFFFFF4D0), Color(0xFFFFD060), Color(0xFFFF9A28), Color(0xFFE0601C), Color(0xFF8A2A18)), Color(0xFFFFB040), 0.22f),
    // 3 M87*: white to sky blue
    Hole(3.3f, listOf(Color(0xFFFFFFFF), Color(0xFFDCEBFF), Color(0xFF8EC4FF), Color(0xFF4A86E8), Color(0xFF2A3C9A)), Color(0xFF7AB8FF), 0.25f),
    // 4 OJ 287: white to violet
    Hole(3.2f, listOf(Color(0xFFFFFFFF), Color(0xFFE6DCFF), Color(0xFFB49CFF), Color(0xFF7A5CE8), Color(0xFF3E2A9A)), Color(0xFFA58CFF), 0.25f),
    // 5 TON 618: white, cyan, blue, violet
    Hole(2.95f, listOf(Color(0xFFFFFFFF), Color(0xFFC8F6FF), Color(0xFF5AE0FF), Color(0xFF22A8F0), Color(0xFF2A5ADC), Color(0xFF5A3AC0)), Color(0xFF4ADCFF), 0.27f),
)

private const val HOLE_TILT = -10f

private fun DrawScope.diskBands(c: Offset, h: Hole, rIn: Float, rOut: Float, lw: Float, spin: Float, detail: Boolean) {
    val n = h.bands.size
    val ratio = rOut / rIn
    for (i in 0 until n) {
        val e0 = rIn * ratio.pow(i / n.toFloat())
        val e1 = rIn * ratio.pow((i + 1) / n.toFloat())
        val e1g = e1 - (e1 - e0) * 0.12f
        val col = h.bands[i]
        // The side turning towards us is a little brighter.
        band(
            c, e0, e1g, h.ry,
            Brush.horizontalGradient(
                0f to lerp(col, Color.Black, 0.30f),
                0.5f to col,
                1f to lerp(col, Color.White, 0.30f),
                startX = c.x - e1,
                endX = c.x + e1,
            ),
        )
        if (detail && i > 0 && i < n - 1) {
            // Bright streaks flowing round the band.
            val m = (e0 + e1g) / 2f
            drawOval(
                Color.White.copy(alpha = 0.40f),
                Offset(c.x - m, c.y - m * h.ry),
                Size(m * 2f, m * 2f * h.ry),
                style = Stroke(lw, cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(lw * 8f, lw * 28f), -spin * lw * 36f * (2 + i % 2))),
            )
        }
    }
}

/** The dark body, lit round its edge, with the far side of the disk bent over the top and under the bottom. */
private fun DrawScope.lens(c: Offset, r: Float, h: Hole, lw: Float) {
    val hot = lerp(h.lens, Color.White, 0.6f)
    drawCircle(
        Brush.radialGradient(0f to VOID, 0.62f to VOID, 0.84f to h.lens.copy(alpha = 0.55f), 1f to h.lens.copy(alpha = 0.95f), center = c, radius = r),
        radius = r,
        center = c,
    )
    val tl = Offset(c.x - r * 1.08f, c.y - r * 1.08f)
    val sz = Size(r * 2.16f, r * 2.16f)
    drawArc(hot.copy(alpha = 0.95f), 198f, 144f, false, tl, sz, style = Stroke(r * 0.20f, cap = StrokeCap.Round))
    drawArc(h.lens.copy(alpha = 0.60f), 28f, 124f, false, tl, sz, style = Stroke(r * 0.14f, cap = StrokeCap.Round))
    drawCircle(hot.copy(alpha = 0.70f), r, c, style = Stroke(lw * 1.4f))
    drawCircle(hot.copy(alpha = 0.35f), r * 0.82f, c, style = Stroke(lw))
}

/** [ds] shrinks just the disk (used for the little comparison holes). [detail] adds the flowing streaks. */
private fun DrawScope.blackHole(c: Offset, r: Float, h: Hole, lw: Float, spin: Float, detail: Boolean, ds: Float = 1f) {
    val rIn = r * 1.14f
    val rOut = r * h.rOut * ds
    val ext = rOut * 1.3f
    glow(c, r * 2.0f, h.lens, if (detail) 0.30f else 0.22f)
    scale(1f, 0.5f, c) { glow(c, rOut * 1.05f, h.bands[2], 0.18f) }
    // The far half of the disk, behind the hole.
    rotate(HOLE_TILT, c) {
        clipRect(c.x - ext, c.y - ext, c.x + ext, c.y) { diskBands(c, h, rIn, rOut, lw, spin, detail) }
    }
    lens(c, r, h, lw)
    // The near half, in front of it.
    rotate(HOLE_TILT, c) {
        clipRect(c.x - ext, c.y, c.x + ext, c.y + ext) { diskBands(c, h, rIn, rOut, lw, spin, detail) }
    }
}

private fun DrawScope.miniHole(p: Offset, rad: Float, ring: Color, lw: Float) {
    glow(p, rad * 3.2f, ring, 0.45f)
    drawCircle(VOID, rad, p)
    drawCircle(ring.copy(alpha = 0.95f), rad * 1.1f, p, style = Stroke(lw * 1.4f))
}

private fun quad(a: Offset, b: Offset, d: Offset, t: Float): Offset {
    val s = 1f - t
    return Offset(s * s * a.x + 2f * s * t * b.x + t * t * d.x, s * s * a.y + 2f * s * t * b.y + t * t * d.y)
}

/** The smaller holes of the comparison, lined up small in the lower left corner, as in the video. */
private fun DrawScope.ghosts(k: K, form: Int) {
    val n = min(3, form)
    for (j in 1..n) {
        val gr = k.r * 0.5f.pow(j)
        val dx = if (j == 1) -0.20f else if (j == 2) -0.76f else -0.86f
        val dy = if (j == 1) 0.72f else if (j == 2) 0.70f else 0.86f
        blackHole(Offset(k.c.x + dx * k.u, k.c.y + dy * k.u), gr, HOLES[form - j], k.lw, k.spin, false, 0.7f)
    }
}

/** [form] 0..5: V723 Mon, M33 X-7, Sagittarius A*, M87*, OJ 287, TON 618. */
private fun DrawScope.holeForm(k: K, form: Int) {
    val c = k.c
    val r = k.r
    val u = k.u
    val h = HOLES[form]
    val lw = k.lw
    val th = TAU * k.spin * 3f
    val sTh = sin(th)

    // Behind the hole.
    when (form) {
        0 -> {
            // The red giant it bullies: huge next to the hole.
            val gp = Offset(c.x - u * 0.66f, c.y - u * 0.62f)
            glow(gp, u * 0.42f, Color(0xFFFF6A3A), 0.25f)
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(0xFFFFB07A), Color(0xFFE0501C), Color(0xFF7A1A0C)),
                    center = Offset(gp.x - u * 0.05f, gp.y - u * 0.05f),
                    radius = u * 0.30f,
                ),
                radius = u * 0.22f,
                center = gp,
            )
        }
        1 -> {
            // A blue giant being eaten, a stream of gas pouring onto the disk.
            val gp = Offset(c.x - u * 0.70f, c.y - u * 0.56f)
            val target = ellipsePoint(c, r * h.rOut * 0.66f, r * h.rOut * 0.66f * h.ry, HOLE_TILT, PI.toFloat())
            val mid = Offset(c.x - u * 0.80f, c.y - u * 0.02f)
            glow(gp, u * 0.40f, Color(0xFF5AA8FF), 0.30f)
            drawCircle(
                Brush.radialGradient(
                    listOf(Color(0xFFEAF8FF), Color(0xFF4A9CFF), Color(0xFF123A9A)),
                    center = Offset(gp.x - u * 0.04f, gp.y - u * 0.04f),
                    radius = u * 0.24f,
                ),
                radius = u * 0.16f,
                center = gp,
            )
            val stream = Path()
            stream.moveTo(gp.x, gp.y)
            stream.quadraticBezierTo(mid.x, mid.y, target.x, target.y)
            drawPath(stream, Brush.linearGradient(listOf(Color(0xFF7AB8FF).copy(alpha = 0.40f), Color(0xFFFF8A4A).copy(alpha = 0.45f)), start = gp, end = target), style = Stroke(r * 0.22f, cap = StrokeCap.Round))
            for (i in 0 until 14) {
                val p = (k.rise + i / 14f) % 1f
                val q = quad(gp, mid, target, p)
                drawCircle(lerp(Color(0xFFBFE0FF), Color(0xFFFFB070), p).copy(alpha = 0.95f), lw * (2.2f - p), q)
            }
        }
        3 -> {
            // The jet M87 is known for, and a fainter one the other way.
            val hotLens = lerp(h.lens, Color.White, 0.5f)
            cone(c, -64f, r * 0.4f, u * 0.97f, r * 0.16f, r * 0.42f, hotLens, 0.50f)
            cone(c, -64f, r * 0.4f, u * 0.97f, r * 0.05f, r * 0.12f, Color.White, 0.70f)
            cone(c, 116f, r * 0.4f, u * 0.62f, r * 0.14f, r * 0.30f, h.lens, 0.26f)
            val rad = (-64f * PI / 180.0).toFloat()
            for (i in 0 until 3) {
                val p = (k.rise + i / 3f) % 1f
                val d = r * 0.5f + p * (u * 0.9f - r * 0.5f)
                drawCircle(Color.White.copy(alpha = (1f - p) * 0.9f), lw * (2.4f - p * 1.4f), Offset(c.x + cos(rad) * d, c.y + sin(rad) * d))
            }
        }
        4 -> {
            // Its companion: another black hole, forty times Sagittarius A*, on a long orbit.
            val orx = u * 0.86f
            val ory = u * 0.46f
            rotate(24f, c) {
                drawOval(
                    h.lens.copy(alpha = 0.18f),
                    Offset(c.x - orx, c.y - ory),
                    Size(orx * 2f, ory * 2f),
                    style = Stroke(lw, pathEffect = PathEffect.dashPathEffect(floatArrayOf(lw * 4f, lw * 5f), 0f)),
                )
            }
            val pp = ellipsePoint(c, orx, ory, 24f, TAU * k.spin * 2f)
            if (sin(TAU * k.spin * 2f) <= 0f) miniHole(pp, r * 0.26f, Color(0xFFFFB060), lw)
        }
        5 -> {
            // Faint outer rings of the biggest disk.
            rotate(HOLE_TILT, c) {
                for (i in 0 until 2) {
                    val rx = r * (3.12f + 0.14f * i)
                    drawOval(Color(0xFF7A5AE0).copy(alpha = 0.34f - 0.12f * i), Offset(c.x - rx, c.y - rx * h.ry), Size(rx * 2f, rx * 2f * h.ry), style = Stroke(lw))
                }
            }
        }
        else -> {}
    }

    blackHole(c, r, h, lw, k.spin, true)

    // In front of the hole.
    if (sTh > 0.05f) {
        val rm = r * 1.55f
        glow(ellipsePoint(c, rm, rm * h.ry, HOLE_TILT, th), r * 0.45f, Color.White, 0.85f * min(1f, sTh * 3f))
    }
    when (form) {
        2 -> {
            // Stars whipping round it.
            for (i in 0 until 3) {
                val t = TAU * (k.spin * (2 + i) + i / 3f)
                val rx = r * (2.2f + 0.45f * i)
                val p = ellipsePoint(c, rx, rx * 0.42f, HOLE_TILT + 20f * i, t)
                if (sin(t) > 0f) sparkle4(p.x, p.y, lw * 3.4f, 0.9f, Color(0xFFFFF0C0), lw * 0.9f)
            }
        }
        4 -> {
            val t = TAU * k.spin * 2f
            if (sin(t) > 0f) miniHole(ellipsePoint(c, u * 0.86f, u * 0.46f, 24f, t), r * 0.26f, Color(0xFFFFB060), lw)
        }
        else -> {}
    }
    ghosts(k, form)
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

    if (halo && st.star <= 9) {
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
        else -> holeForm(k, (st.star - 10).coerceIn(0, 5))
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
