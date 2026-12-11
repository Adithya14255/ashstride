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
import androidx.compose.ui.graphics.StrokeJoin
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
 * Radius of each star as a fraction of [K.u]. Indices 0..9 are the stars and the collapse; 10..13 are the black holes (V723 Mon,
 * Sagittarius A*, M87*, TON 618): their radius is the shadow. The disk wings and both lensed lobes reach beyond it.
 */
private val RADII = floatArrayOf(
    0.74f, 0.58f, 0.50f, 0.52f, 0.52f, 0.80f, 0.30f, 0.22f,
    0.24f, 0.46f, 0.34f, 0.34f, 0.28f, 0.34f,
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
private val diskPath = Path()
private val holeClip = Path()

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
    halo(c, r * 0.96f, r * 1.9f, pal.glow, 0.40f + 0.08f * k.flicker)
    sphere(c, r, pal)
    clipPath(circlePath(c, r)) {
        spot(k, 0.00f, 0.30f, 0.34f, pal.deep, 0.50f)
        spot(k, 0.35f, -0.25f, 0.26f, pal.deep, 0.45f)
        spot(k, 0.70f, 0.45f, 0.22f, pal.deep, 0.40f)
        spot(k, 0.18f, -0.50f, 0.30f, pal.hot, 0.30f)
        spot(k, 0.55f, 0.05f, 0.34f, pal.hot, 0.28f)
    }
    limb(c, r, 0.40f)
}

private fun DrawScope.yellowDwarf(k: K) {
    val c = k.c
    val pal = k.pal
    val r = k.r
    halo(c, r * 0.96f, r * 1.9f, pal.glow, 0.42f + 0.07f * k.flicker)
    halo(c, r * 0.96f, r * 1.35f, pal.light, 0.34f)
    sphere(c, r, pal)
    clipPath(circlePath(c, r)) {
        spot(k, 0.10f, 0.25f, 0.20f, pal.deep, 0.28f)
        spot(k, 0.55f, -0.30f, 0.16f, pal.deep, 0.26f)
        spot(k, 0.30f, 0.50f, 0.30f, Color.White, 0.22f)
        spot(k, 0.80f, -0.10f, 0.34f, Color.White, 0.18f)
    }
    limb(c, r, 0.30f)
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

private fun DrawScope.cloud(c: Offset, rad: Float, seed: Int, color: Color, a: Float, turn: Float) {
    val p = Path()
    val n = 18
    fun at(i: Int, k: Float): Offset {
        val j = ((i % n) + n) % n
        val t = TAU * i / n + turn
        val d = rad * k * (0.72f + 0.42f * hash(seed + j))
        return Offset(c.x + cos(t) * d, c.y + sin(t) * d)
    }
    p.moveTo(at(0, 1f).x, at(0, 1f).y)
    for (i in 0 until n) {
        val m = at(i, 1f); val e = at(i + 1, 1f)
        val q = Offset((m.x + e.x) / 2f, (m.y + e.y) / 2f)
        val out = Offset(c.x + (q.x - c.x) * 1.18f, c.y + (q.y - c.y) * 1.18f)
        p.quadraticBezierTo(out.x, out.y, e.x, e.y)
    }
    drawPath(p, Brush.radialGradient(0f to color.copy(alpha = a), 0.65f to color.copy(alpha = a * 0.7f), 1f to Color.Transparent, center = c, radius = rad * 1.2f))
}

private fun DrawScope.supernova(k: K) {
    val c = k.c
    val u = k.u
    val pulse = 0.94f + 0.06f * k.flicker
    val violet = Color(0xFF6B22C9); val magenta = Color(0xFFD62BAA); val pink = Color(0xFFFF7FCB)
    glow(c, u, violet, 0.55f)
    cloud(c, u * 0.82f * pulse, 11, violet, 0.75f, TAU * k.spin)
    cloud(c, u * 0.62f * pulse, 57, magenta, 0.80f, -TAU * k.spin)
    cloud(c, u * 0.42f * pulse, 91, pink, 0.90f, TAU * k.spin)
    for (i in 0 until 64) {
        val p = (k.rise + hash(i)) % 1f
        val a = TAU * hash(i + 300)
        val d0 = u * (0.12f + 0.62f * p)
        val d1 = d0 + u * (0.08f + 0.20f * hash(i + 400)) * (1f - p * 0.5f)
        val col = if (i % 4 == 0) Color.White else if (i % 2 == 0) pink else Color(0xFFB78BFF)
        drawLine(col.copy(alpha = (1f - p) * 0.9f), Offset(c.x + cos(a) * d0, c.y + sin(a) * d0), Offset(c.x + cos(a) * min(d1, u), c.y + sin(a) * min(d1, u)), k.lw * (0.6f + 1.2f * hash(i)), StrokeCap.Round)
    }
    drawCircle(pink.copy(alpha = (1f - k.rise) * 0.7f), u * (0.2f + 0.76f * k.rise), c, style = Stroke(k.lw * 2f))
    glow(c, u * 0.42f, Color.White, 1f)
    drawCircle(Color.White, u * 0.11f * pulse, c)
    sparkle4(c.x, c.y, u * 0.55f, 0.9f, Color.White, k.lw * 1.2f)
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
    val u = k.u
    val violet = Color(0xFF9A6BFF); val pink = Color(0xFFFF9AD8)
    glow(c, u * 0.9f, Color(0xFF4A2C9E), 0.55f)
    // Spiral arms winding into the core.
    rotate(360f * k.spin, c) {
        for (arm in 0 until 5) {
            var last = c
            for (i in 0..22) {
                val t = i / 22f
                val a = TAU * arm / 5f + t * 4.2f
                val d = u * (0.94f - 0.76f * t)
                val p = Offset(c.x + cos(a) * d, c.y + sin(a) * d)
                if (i > 0) drawLine(lerp(violet, pink, t).copy(alpha = 0.1f + 0.8f * t), last, p, k.lw * (0.6f + 3f * t), StrokeCap.Round)
                last = p
            }
        }
    }
    for (i in 0 until 3) {
        val ph = (k.rise + i / 3f) % 1f
        drawCircle(violet.copy(alpha = ph * 0.6f), u * (0.9f - 0.72f * ph), c, style = Stroke(k.lw))
    }
    glow(c, u * 0.40f, Color.White, 0.75f + 0.2f * k.flicker)
    drawCircle(VOID, u * 0.13f, c)
    drawCircle(Color.White, u * 0.14f, c, style = Stroke(k.lw * 1.6f))
}

/** One black hole's colours: [hot] at the heart of the light, [mid] around it, [rim] where it fades. */
private class Hole(val hot: Color, val mid: Color, val rim: Color)

internal const val DISK_TILT_DEG = -8f
internal const val DEFAULT_OPENNESS = 0.26f

/** Lean of the accretion disk: 90 is upright, 0 is level. */
private const val HOLE_ROLL = 90f

private val HOLES: List<Hole> = listOf(
    Hole(Color(0xFFF0FFFF), Color(0xFF7FE0D8), Color(0xFF1E5C78)), // V723 Mon: quiet ice
    Hole(Color(0xFFFFF4DC), Color(0xFFFFA84A), Color(0xFF9A2E18)), // Sgr A*: embers
    Hole(Color(0xFFFFFFFF), Color(0xFF7AB8FF), Color(0xFF2A3C9A)), // M87*: blue
    Hole(Color(0xFFFFF6FA), Color(0xFFE9B8D8), Color(0xFF6B4A8E)), // TON 618: pearl
)

/** How open the Home steps ring looks. */
internal fun diskOpenness(star: Int): Float = DEFAULT_OPENNESS

private fun sw(w: Float): Float = if (w < 0.45f) 0.45f else w

/**
 * One end of the disk ([side] is 1 or -1): it leaves the round halo along its tangent and curves in to a thin tail.
 * [k] below 1 gives the inner streak lines.
 */
private fun flarePath(c: Offset, r: Float, len: Float, side: Float, k: Float): Path {
    fun x(v: Float) = c.x + side * v * r
    fun y(v: Float) = c.y + v * r
    return Path().apply {
        moveTo(x(0.50f), y(-1.30f * k))
        cubicTo(x(1.20f), y(-1.05f * k), x(1.35f), y(-0.14f * k), x(2.5f), y(-0.06f * k))
        lineTo(c.x + side * len, c.y)
        lineTo(x(2.5f), y(0.06f * k))
        cubicTo(x(1.35f), y(0.14f * k), x(1.20f), y(1.05f * k), x(0.50f), y(1.30f * k))
        lineTo(c.x, c.y)
        close()
    }
}

private fun DrawScope.blackHole(k: K, h: Hole) {
    val c = k.c
    val r = k.r
    val len = min(r * 2.9f, k.u * 0.98f)
    val full = k.u > 56.dp.toPx()
    val glowOut = Brush.radialGradient(
        0f to h.hot, 0.48f to h.hot, 0.66f to h.mid, 0.85f to h.rim, 1f to Color.Transparent,
        center = c, radius = len,
    )
    val along = Brush.horizontalGradient(
        0f to Color.Transparent, 0.18f to h.rim, 0.34f to h.mid, 0.5f to h.hot,
        0.66f to h.mid, 0.82f to h.rim, 1f to Color.Transparent,
        startX = c.x - len, endX = c.x + len,
    )
    rotate(HOLE_ROLL, c) {
        halo(c, r * 1.45f, r * 2.1f, h.mid, 0.22f)
        for (side in 0..1) {
            val dir = 1f - 2f * side
            drawPath(flarePath(c, r, len, dir, 1f), glowOut, alpha = 0.85f)
            if (full) for (i in 1..3) {
                drawPath(flarePath(c, r, len, dir, 1f - 0.2f * i), Color.White, alpha = 0.22f, style = Stroke(sw(r * 0.018f)))
            }
        }

        // The lensed halo: one smooth round band.
        val rings = if (full) 22 else 10
        for (i in 0 until rings) {
            val t = i / (rings - 1f)
            val col = if (t < 0.45f) lerp(h.mid, h.hot, t / 0.45f) else lerp(h.hot, h.rim, (t - 0.45f) / 0.55f)
            drawCircle(col.copy(alpha = 0.95f - 0.55f * t * t), r * (1.05f + 0.50f * t), c, style = Stroke(sw(r * 0.65f / rings)))
        }
        for (i in 0 until 4) {
            val rr = r * (1.14f + 0.09f * i)
            drawArc(Color.White.copy(alpha = 0.30f), 360f * k.spin + 137f * i, 60f + 15f * i, false, Offset(c.x - rr, c.y - rr), Size(rr * 2f, rr * 2f), style = Stroke(sw(r * 0.025f), cap = StrokeCap.Round))
        }
        drawCircle(VOID, r, c)
        drawCircle(h.hot.copy(alpha = 0.45f + 0.15f * k.flicker), r * 0.80f, c, style = Stroke(sw(r * 0.015f)))

        // Near side of the disk: one solid, smooth blade across the shadow with a lit edge.
        val blade = Path().apply {
            moveTo(c.x - len, c.y)
            quadraticBezierTo(c.x, c.y - r * 0.34f, c.x + len, c.y)
            quadraticBezierTo(c.x, c.y + r * 0.34f, c.x - len, c.y)
            close()
        }
        drawPath(blade, VOID, alpha = 0.55f, style = Stroke(r * 0.09f))
        drawPath(blade, along)
        for (i in -2..2) {
            val streak = Path().apply {
                moveTo(c.x - len * 0.92f, c.y)
                quadraticBezierTo(c.x, c.y + r * 0.11f * i, c.x + len * 0.92f, c.y)
            }
            val col = if (i % 2 == 0) Color.White else h.rim
            drawPath(streak, col, alpha = if (i == 2) 0.95f else 0.55f, style = Stroke(sw(r * 0.022f), cap = StrokeCap.Round))
        }
    }
}

private fun DrawScope.arc(c: Offset, rad: Float, start: Float, sweep: Float, color: Color, a: Float, w: Float) {
    drawArc(color.copy(alpha = a.coerceIn(0f, 1f)), start, sweep, false, Offset(c.x - rad, c.y - rad), Size(rad * 2f, rad * 2f), style = Stroke(sw(w), cap = StrokeCap.Round))
}

/** V723 Mon: no disk at all. It shows only by bending starlight into paired arcs. */
private fun DrawScope.lensHole(k: K, h: Hole) {
    val c = k.c
    val r = k.r
    halo(c, r, r * 2f, h.mid, 0.30f)
    for (i in 0 until 11) {
        val rad = r * 1.22f + (k.u * 0.90f - r * 1.22f) * i / 10f
        val start = 360f * k.spin * (if (i % 3 == 0) 2f else 1f) + 360f * hash(i)
        val sweep = 18f + 55f * hash(i + 40)
        for (m in 0..1) arc(c, rad, start + 180f * m, sweep * (1f - 0.4f * m), if (i % 2 == 0) h.hot else h.mid, 0.95f - 0.06f * i - 0.2f * m, r * (0.07f - 0.004f * i))
    }
    drawCircle(VOID, r, c)
    drawCircle(h.mid.copy(alpha = 0.5f), r * 1.05f, c, style = Stroke(r * 0.12f))
    drawCircle(h.hot, r * 1.02f, c, style = Stroke(sw(r * 0.035f)))
    sparkle4(c.x + r * 0.74f, c.y - r * 0.74f, r * 0.5f, 0.6f + 0.4f * k.flicker, Color.White, k.lw)
}

/** Sagittarius A*: face on, fine tongues of fire curling off a tight bright ring, with embers drifting out. */
private fun DrawScope.fireHole(k: K, h: Hole) {
    val c = k.c
    val r = k.r
    val u = k.u
    fun polar(a: Float, d: Float) = Offset(c.x + cos(a) * d, c.y + sin(a) * d)
    halo(c, r, r * 2.4f, h.rim, 0.45f)
    for (i in 0 until 28) {
        val a = TAU * (i / 28f + k.spin)
        val reach = r * 1.15f + (u * 0.92f - r * 1.15f) * (0.25f + 0.75f * hash(i)) * (0.85f + 0.15f * sin(TAU * (k.rise + hash(i + 5))))
        val from = polar(a, r * 1.08f)
        val bend = polar(a + 0.45f, (r * 1.08f + reach) * 0.52f)
        val tip = polar(a + 1.05f, reach)
        val p = Path().apply { moveTo(from.x, from.y); quadraticBezierTo(bend.x, bend.y, tip.x, tip.y) }
        drawPath(p, Brush.linearGradient(listOf(h.hot, h.mid, Color.Transparent), start = from, end = tip), style = Stroke(sw(r * (0.04f + 0.05f * hash(i + 11))), cap = StrokeCap.Round))
    }
    for (i in 0 until 18) {
        val t = (k.rise + hash(i + 60)) % 1f
        drawCircle(h.hot.copy(alpha = 1f - t), k.lw * (1.4f - t), polar(TAU * hash(i + 80) + t * 1.4f, r * 1.2f + (u * 0.95f - r * 1.2f) * t))
    }
    drawCircle(h.mid.copy(alpha = 0.6f), r * 1.12f, c, style = Stroke(r * 0.24f))
    drawCircle(VOID, r, c)
    drawCircle(h.hot, r * 1.03f, c, style = Stroke(sw(r * 0.07f)))
    for (i in 0..2) arc(c, r * (1.12f + 0.08f * i), 720f * k.spin + 120f * i, 70f, Color.White, 0.9f - 0.2f * i, r * 0.05f)
}

/** TON 618: a vast whirlpool of four braided arms feeding a blazing rim. */
private fun DrawScope.spiralHole(k: K, h: Hole) {
    val c = k.c
    val r = k.r
    val u = k.u
    val gold = Color(0xFFFFD9A0)
    val violet = Color(0xFF9A7BFF)
    halo(c, r, u * 0.96f, h.rim, 0.65f)
    rotate(-18f, c) {
        scale(1f, 0.74f, c) {
            for (arm in 0 until 4) for (strand in 0 until 4) {
                var last = c
                val col = when (strand) { 0 -> h.hot; 1 -> h.mid; 2 -> violet; else -> gold }
                for (i in 0..24) {
                    val t = i / 24f
                    val a = TAU * (arm / 4f + k.spin) + t * 3.9f + strand * 0.17f
                    val d = r * 1.04f + (u * 0.98f - r * 1.04f) * t * (1f - 0.05f * strand)
                    val p = Offset(c.x + cos(a) * d, c.y + sin(a) * d)
                    if (i > 0) drawLine(col.copy(alpha = 1f - 0.9f * t), last, p, sw(r * (0.11f - 0.08f * t)), StrokeCap.Round)
                    if (i % 6 == 3 && strand == 1) drawCircle(Color.White.copy(alpha = 1f - 0.7f * t), k.lw, p)
                    last = p
                }
            }
        }
    }
    glow(c, r * 1.7f, h.mid, 0.55f + 0.15f * k.flicker)
    drawCircle(VOID, r, c)
    drawCircle(h.hot, r * 1.03f, c, style = Stroke(sw(r * 0.08f)))
    sparkle4(c.x - r * 0.74f, c.y - r * 0.74f, r * 0.55f, 0.6f + 0.4f * k.flicker, Color.White, k.lw)
}

/** [form] 0..3, all the same size, each built differently. */
private fun DrawScope.holeForm(k: K, form: Int) {
    val h = HOLES[form]
    when (form) {
        0 -> lensHole(k, h)
        1 -> fireHole(k, h)
        2 -> blackHole(k, h)
        else -> spiralHole(k, h)
    }
}

/**
 * Draws the star [info] describes into the whole drawing area, centred. Fourteen stars (see [com.ashstride.app.domain.FlameEngine]);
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
        else -> holeForm(k, (st.star - 10).coerceIn(0, 3))
    }

    // A mended streak: a thin dashed gold thread circling the star.
    if (info.hasMendSeam) {
        rotate(spin * 360f, c) {
            drawCircle(Gold.copy(alpha = 0.8f), u * 0.94f, c, style = Stroke(lw * 1.1f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(lw * 6f, lw * 5f))))
        }
    }
}
