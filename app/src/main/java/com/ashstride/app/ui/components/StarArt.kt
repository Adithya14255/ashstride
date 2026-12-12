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
    0.24f, 0.46f, 0.34f, 0.34f, 0.27f, 0.34f,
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

/** A self-lit ball: bright in the middle, darker and redder towards the edge (limb darkening). */
private fun DrawScope.realDisc(c: Offset, r: Float, core: Color, mid: Color, limb: Color) {
    drawCircle(Brush.radialGradient(0f to core, 0.55f to mid, 0.88f to limb, 1f to limb.copy(alpha = 0.85f), center = c, radius = r), r, c)
}

/** Many small mottled cells over the surface, as seen on real stars. */
private fun DrawScope.cells(k: K, n: Int, seed: Int, lo: Float, hi: Float, light: Color, dark: Color, a: Float) {
    for (i in 0 until n) {
        val col = if (i % 2 == 0) light else dark
        spot(k, hash(seed + i), 1.5f * hash(seed + 90 + i) - 0.75f, lo + (hi - lo) * hash(seed + 180 + i), col, a)
    }
}

/** Draws a pre-rendered photographic star; false when its images are missing, so the hand-drawn version is used. */
private fun DrawScope.photoStar(k: K, key: String): Boolean {
    val glowImg = StarImages.get(key + "_glow") ?: return false
    val discImg = StarImages.get(key + "_disc") ?: return false
    val side = (k.r * (672f / 196f)).toInt()
    val off = androidx.compose.ui.unit.IntOffset((k.c.x - side / 2f).toInt(), (k.c.y - side / 2f).toInt())
    val size = androidx.compose.ui.unit.IntSize(side, side)
    val breathe = 0.88f + 0.12f * k.flicker
    drawImage(glowImg, dstOffset = off, dstSize = size, alpha = breathe, filterQuality = androidx.compose.ui.graphics.FilterQuality.High)
    rotate(5f * sin(TAU * k.spin), k.c) {
        drawImage(discImg, dstOffset = off, dstSize = size, filterQuality = androidx.compose.ui.graphics.FilterQuality.High)
    }
    return true
}

private fun DrawScope.brownDwarf(k: K) { if (!photoStar(k, "brown_dwarf")) brownDwarfDrawn(k) }
private fun DrawScope.redDwarf(k: K) { if (!photoStar(k, "red_dwarf")) redDwarfDrawn(k) }
private fun DrawScope.yellowDwarf(k: K) { if (!photoStar(k, "yellow_dwarf")) yellowDwarfDrawn(k) }
private fun DrawScope.blueGiant(k: K) { if (!photoStar(k, "blue_giant")) blueGiantDrawn(k) }
private fun DrawScope.redSupergiant(k: K) { if (!photoStar(k, "red_supergiant")) redSupergiantDrawn(k) }

/** A brown dwarf: dim magenta-brown, banded by turbulent clouds like a failed Jupiter. */
private fun DrawScope.brownDwarfDrawn(k: K) {
    val c = k.c
    val r = k.r
    val deep = Color(0xFF2A0F1C); val dusk = Color(0xFF7A3040); val cloud = Color(0xFFC8805E); val pale = Color(0xFFE8B79A)
    glow(c, r * 1.5f, Color(0xFFB03A4A), 0.14f + 0.03f * k.flicker)
    realDisc(c, r, Color(0xFFA8485A), dusk, deep)
    clipPath(circlePath(c, r)) {
        for (i in 0 until 11) {
            val y0 = c.y - r + (i + 0.5f) * 2f * r / 11f
            bandPath.reset()
            for (j in 0..24) {
                val x = c.x - r + 2f * r * j / 24f
                val y = y0 + sin(TAU * (j / 24f * (1f + (i % 3)) + i * 0.37f + k.spin * (1 + i % 3))) * r * 0.045f
                if (j == 0) bandPath.moveTo(x, y) else bandPath.lineTo(x, y)
            }
            val col = when (i % 3) { 0 -> deep; 1 -> cloud; else -> pale }
            drawPath(bandPath, color = col.copy(alpha = if (i % 3 == 0) 0.45f else 0.22f), style = Stroke(r * (0.12f + 0.10f * hash(i + 3))))
        }
        cells(k, 16, 10, 0.05f, 0.12f, pale, deep, 0.18f)
        spot(k, 0.30f, -0.30f, 0.30f, pale, 0.40f)
        spot(k, 0.30f, -0.30f, 0.14f, deep, 0.55f)
    }
    drawCircle(Brush.radialGradient(0.8f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.55f), center = c, radius = r), r, c)
}

/** A red dwarf: small, dim orange-red, mottled and heavily spotted. */
private fun DrawScope.redDwarfDrawn(k: K) {
    val c = k.c
    val r = k.r
    val spotCol = Color(0xFF3A0A02)
    halo(c, r * 0.98f, r * 1.5f, Color(0xFFFF5A1F), 0.22f + 0.05f * k.flicker)
    realDisc(c, r, Color(0xFFFF8A3C), Color(0xFFE8501C), Color(0xFF7A1A08))
    clipPath(circlePath(c, r)) {
        cells(k, 30, 30, 0.06f, 0.12f, Color(0xFFFFB070), Color(0xFF8A2208), 0.22f)
        for (i in 0 until 4) {
            val lon = hash(i + 70); val lat = 0.5f * hash(i + 80) - 0.25f
            spot(k, lon, lat, 0.26f, Color(0xFF8A2208), 0.55f)
            spot(k, lon, lat, 0.13f, spotCol, 0.85f)
        }
    }
    val p = k.rise
    arc(c, r * (1.04f + 0.2f * p), 360f * hash(5) + 360f * k.spin, 36f, Color(0xFFFFA060), (1f - p) * 0.8f, r * 0.05f)
}

/** The Sun: bright, granulated, with sunspots, prominences and a faint corona. */
private fun DrawScope.yellowDwarfDrawn(k: K) {
    val c = k.c
    val r = k.r
    for (i in 0 until 12) {
        cone(c, 30f * i + 10f * k.spin, r * 0.95f, r * (0.6f + 0.7f * hash(i)), r * 0.22f, r * 0.02f, Color.White, 0.06f)
    }
    halo(c, r * 0.98f, r * 1.7f, Color(0xFFFFE29A), 0.32f + 0.04f * k.flicker)
    realDisc(c, r, Color(0xFFFFF6D0), Color(0xFFFFCC55), Color(0xFFE0801A))
    clipPath(circlePath(c, r)) {
        cells(k, 44, 120, 0.04f, 0.09f, Color.White, Color(0xFFD07A12), 0.20f)
        for (g in 0 until 2) {
            val lon = 0.2f + 0.45f * g; val lat = 0.25f - 0.4f * g
            spot(k, lon, lat, 0.20f, Color(0xFF9A4A12), 0.55f)
            spot(k, lon, lat, 0.09f, Color(0xFF3A1204), 0.90f)
            spot(k, lon + 0.05f, lat - 0.06f, 0.06f, Color(0xFF3A1204), 0.80f)
        }
        for (i in 0 until 6) spot(k, hash(i + 150), 0.85f * (if (i % 2 == 0) 1f else -1f), 0.10f, Color.White, 0.30f)
    }
    val red = Color(0xFFFF6A5A)
    arc(c, r * 1.05f, 40f + 90f * k.spin, 46f, red, 0.85f, r * 0.04f)
    arc(c, r * 1.08f, 40f + 90f * k.spin + 6f, 30f, red, 0.5f, r * 0.02f)
    arc(c, r * 1.05f, 220f + 90f * k.spin, 28f, red, 0.7f, r * 0.03f)
}

/** A blue giant seen as a telescope would: a blinding blue-white disc with diffraction spikes. */
private fun DrawScope.blueGiantDrawn(k: K) {
    val c = k.c
    val r = k.r
    glow(c, r * 2.6f, Color(0xFF4A78FF), 0.45f + 0.06f * k.flicker)
    glow(c, r * 1.6f, Color(0xFF9CC0FF), 0.55f)
    realDisc(c, r, Color(0xFFFFFFFF), Color(0xFFCFE2FF), Color(0xFF6F9BFF))
    clipPath(circlePath(c, r)) {
        cells(k, 18, 200, 0.10f, 0.22f, Color.White, Color(0xFF7FA6FF), 0.14f)
    }
    for (q in 0 until 4) {
        cone(c, q * 90f + 45f, r * 0.7f, k.u * 0.97f, r * 0.06f, r * 0.004f, Color.White, 0.75f)
    }
    for (q in 0 until 4) {
        cone(c, q * 90f, r * 0.8f, k.u * 0.45f, r * 0.03f, r * 0.004f, Color(0xFFCFE2FF), 0.35f)
    }
}

/** Betelgeuse-like: a vast lumpy ball of a few giant convection cells, trailing a dusty plume. */
private fun DrawScope.redSupergiantDrawn(k: K) {
    val c = k.c
    val r = k.r
    cloud(Offset(c.x + r * 0.35f, c.y - r * 0.2f), r * 1.7f, 5, Color(0xFFB0381A), 0.20f, TAU * k.spin * 0.2f)
    glow(c, r * 1.5f, Color(0xFFFF6A2A), 0.22f + 0.04f * k.flicker)
    val body = Path()
    for (i in 0..60) {
        val a = TAU * i / 60f
        val rr = r * (1f + 0.06f * sin(3f * a + 1.3f + TAU * k.spin) + 0.04f * sin(5f * a + 0.4f - TAU * k.spin) + 0.02f * sin(8f * a))
        if (i == 0) body.moveTo(c.x + cos(a) * rr, c.y + sin(a) * rr) else body.lineTo(c.x + cos(a) * rr, c.y + sin(a) * rr)
    }
    body.close()
    clipPath(body) {
        drawCircle(Brush.radialGradient(0f to Color(0xFFFFB04A), 0.55f to Color(0xFFE5601E), 0.9f to Color(0xFF7A1A08), center = c, radius = r * 1.1f), r * 1.1f, c)
        for (i in 0 until 7) {
            val light = i % 2 == 0
            spot(k, hash(i + 300), 1.2f * hash(i + 320) - 0.6f, 0.45f + 0.30f * hash(i + 340), if (light) Color(0xFFFFC060) else Color(0xFF5A0E04), if (light) 0.55f else 0.50f)
        }
        cells(k, 16, 360, 0.12f, 0.24f, Color(0xFFFFB060), Color(0xFF6A1206), 0.25f)
    }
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
        for (i in 0 until 4) {
            rotate(i * 45f, c) {
                drawOval(pal.glow.copy(alpha = 0.42f), Offset(c.x - r * 2.9f, c.y - r * 1.1f), Size(r * 5.8f, r * 2.2f), style = Stroke(k.lw))
            }
        }
    }
    // The two beams, a lighthouse sweep (two turns per loop).
    val sweep = k.spin * 720f + 25f
    for (dir in 0 until 2) {
        cone(c, sweep + dir * 180f, r * 0.5f, k.u * 0.97f, r * 0.55f, r * 0.14f, pal.glow, 0.40f)
        cone(c, sweep + dir * 180f, r * 0.5f, k.u * 0.97f, r * 0.22f, r * 0.05f, Color.White, 0.90f)
    }
    for (i in 0 until 12) {
        val p = (k.rise * 2f + hash(i)) % 1f
        val ang = (sweep + 180f * (i % 2)) * TAU / 360f
        val d = r * 0.6f + p * (k.u * 0.95f - r * 0.6f)
        drawCircle(Color.White.copy(alpha = (1f - p) * 0.9f), k.lw * (1.4f - 0.7f * p), Offset(c.x + cos(ang) * d, c.y + sin(ang) * d))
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
    Hole(Color(0xFFF6EEFF), Color(0xFFB98CFF), Color(0xFF4F25A0)), // TON 618: violet
)

/** How open the Home steps ring looks. */
internal fun diskOpenness(star: Int): Float = DEFAULT_OPENNESS

private fun sw(w: Float): Float = if (w < 0.45f) 0.45f else w

/** M87*, after the owner's reference: an upright ribbon just off centre, the left half of the halo sweeping up into it. */
private fun DrawScope.blackHole(k: K, h: Hole) = rotate(90f + DISK_TILT_DEG, k.c) { upright(k, h) }

private fun DrawScope.upright(k: K, h: Hole) {
    val c = k.c
    val r = k.r
    fun x(v: Float) = c.x + v * r
    fun y(v: Float) = c.y + v * r
    val vertical = Brush.verticalGradient(0f to Color.Transparent, 0.2f to h.mid, 0.5f to h.hot, 0.8f to h.mid, 1f to Color.Transparent, startY = y(-3.4f), endY = y(3.4f))
    halo(c, r * 1.4f, r * 2.1f, h.mid, 0.22f)
    for (m in listOf(1f, -1f)) for (sx in listOf(1f, -1f)) {
        fun fx(v: Float) = x(0.16f + sx * (v - 0.16f))
        val sweep = Path().apply {
            moveTo(fx(-0.82f), y(-0.92f * m))
            cubicTo(fx(-0.45f), y(-1.65f * m), fx(0.04f), y(-1.85f * m), fx(0.10f), y(-3.0f * m))
            lineTo(fx(0.22f), y(-3.0f * m))
            lineTo(fx(0.22f), y(-1.0f * m))
            close()
        }
        drawPath(sweep, vertical, alpha = 0.9f)
    }
    // Beams out of both poles, straight up and down once the star is level.
    for (side in 0..1) {
        cone(c, 180f * side, r * 1.2f, k.u * 0.98f, r * 0.10f, r * 0.30f, h.mid, 0.40f)
        cone(c, 180f * side, r * 1.2f, k.u * 0.98f, r * 0.025f, r * 0.07f, Color.White, 0.65f)
    }
    fun ring(out: Float) = Brush.radialGradient(
        0.66f to Color.Transparent, 0.70f to h.mid, 0.80f to h.hot, 0.88f to h.hot.copy(alpha = 0.85f),
        0.94f to h.mid.copy(alpha = 0.8f), 1f to Color.Transparent, center = c, radius = r * out,
    )
    clipRect(right = x(0.2f)) { drawCircle(ring(1.50f), r * 1.50f, c) }
    clipRect(left = x(0.2f)) { drawCircle(ring(1.42f), r * 1.42f, c) }
    for (i in 0 until 4) arc(c, r * (1.13f + 0.08f * i), 360f * k.spin + 137f * i, 80f, Color.White, 0.28f, r * 0.025f)
    drawCircle(VOID, r, c)
    drawCircle(h.hot.copy(alpha = 0.55f), r * 0.84f, c, style = Stroke(sw(r * 0.018f)))
    fun ribbon(left: Float, right: Float) = Path().apply {
        moveTo(x(0.16f), y(-3.4f))
        cubicTo(x(0.12f), y(-2.2f), x(left), y(-1.2f), x(left), y(0f))
        cubicTo(x(left), y(1.2f), x(0.12f), y(2.2f), x(0.16f), y(3.4f))
        cubicTo(x(0.22f), y(2.2f), x(right), y(1.2f), x(right), y(0f))
        cubicTo(x(right), y(-1.2f), x(0.22f), y(-2.2f), x(0.16f), y(-3.4f))
        close()
    }
    drawPath(ribbon(0.0f, 0.38f), vertical)
    drawPath(ribbon(0.10f, 0.28f), h.rim, alpha = 0.7f)
    drawPath(ribbon(0.02f, 0.14f), vertical, style = Stroke(sw(r * 0.025f)))
    drawPath(ribbon(0.22f, 0.32f), Color.White, alpha = 0.45f, style = Stroke(sw(r * 0.018f)))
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

/** Sagittarius A*: smooth ribbons of fire flowing round the hole, each fading in and out with no hard ends. */
private fun DrawScope.fireHole(k: K, h: Hole) {
    val c = k.c
    val r = k.r
    halo(c, r, k.u * 0.96f, h.rim, 0.55f)
    for (i in 0 until 12) {
        val t = i / 11f
        val flow = Brush.sweepGradient(
            0f to Color.Transparent, 0.35f to h.rim, 0.62f to h.mid, 0.78f to h.hot, 1f to Color.Transparent, center = c,
        )
        rotate(360f * k.spin * (if (i % 2 == 0) 2f else 1f) + 360f * hash(i), c) {
            drawCircle(flow, r * (1.08f + 0.92f * t), c, alpha = 0.95f - 0.65f * t, style = Stroke(r * (0.16f - 0.09f * t)))
        }
    }
    glow(c, r * 1.7f, h.mid, 0.5f + 0.15f * k.flicker)
    drawCircle(VOID, r, c)
    drawCircle(h.hot, r * 1.03f, c, style = Stroke(sw(r * 0.07f)))
}

/** TON 618, the king: slow light rays, shockwaves and a vast whirlpool, all in violet and white. */
private fun DrawScope.spiralHole(k: K, h: Hole) {
    val c = k.c
    val r = k.r
    val u = k.u
    val lilac = Color(0xFFD9C2FF)
    val deep = Color(0xFF7A3FE0)
    halo(c, r, u, h.rim, 0.9f)
    for (i in 0 until 12) {
        cone(c, 30f * i + 360f * k.spin, r * 1.1f, u * (0.8f + 0.2f * hash(i)), r * 0.03f, r * 0.24f, if (i % 2 == 0) Color.White else lilac, 0.14f + 0.08f * k.flicker)
    }
    for (i in 0..2) {
        val t = (k.rise + i / 3f) % 1f
        drawCircle(lilac.copy(alpha = (1f - t) * 0.5f), r * 1.1f + (u - r * 1.1f) * t, c, style = Stroke(k.lw * 1.6f))
    }
    rotate(-38f, c) {
        scale(1f, 0.52f, c) {
            for (arm in 0 until 4) for (layer in 0..3) {
                val col = when (layer) { 0 -> deep; 1 -> h.mid; 2 -> lilac; else -> Color.White }
                val wk = 1f - 0.27f * layer
                val p = Path()
                for (i in 0..44) {
                    val t = i / 44f
                    val a = TAU * (arm / 4f + k.spin) + t * 3.9f
                    val d = r * 1.04f + (u * 0.98f - r * 1.04f) * t + wk * r * (0.46f * (1f - t) * (1f - t) + 0.03f)
                    if (i == 0) p.moveTo(c.x + cos(a) * d, c.y + sin(a) * d) else p.lineTo(c.x + cos(a) * d, c.y + sin(a) * d)
                }
                for (i in 44 downTo 0) {
                    val t = i / 44f
                    val a = TAU * (arm / 4f + k.spin) + t * 3.9f
                    val d = r * 1.04f + (u * 0.98f - r * 1.04f) * t - wk * r * (0.46f * (1f - t) * (1f - t) + 0.03f)
                    p.lineTo(c.x + cos(a) * d, c.y + sin(a) * d)
                }
                p.close()
                val fade = Brush.radialGradient(0f to col, 0.45f to col, 1f to Color.Transparent, center = c, radius = u)
                drawPath(p, fade, alpha = if (layer == 0) 0.45f else if (layer == 3) 0.95f else 0.8f)
            }
        }
    }
    glow(c, r * 2f, h.hot, 0.6f + 0.2f * k.flicker)
    drawCircle(VOID, r, c)
    rotate(720f * k.spin, c) {
        drawCircle(Brush.sweepGradient(listOf(Color.White, h.mid, deep, h.mid, Color.White), center = c), r * 1.05f, c, style = Stroke(r * 0.12f))
    }
    sparkle4(c.x - r * 0.74f, c.y - r * 0.74f, r * 0.5f, 0.7f + 0.3f * k.flicker, Color.White, k.lw)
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
