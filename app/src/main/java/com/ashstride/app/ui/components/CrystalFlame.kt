package com.ashstride.app.ui.components

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.ashstride.app.domain.FlameInfo
import com.ashstride.app.ui.theme.Gold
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

/** One tongue of fire, relative to the flame: horizontal offset and size in flame widths/heights, lean, wave phase. */
private class Tongue(val dx: Float, val h: Float, val w: Float, val lean: Float, val phase: Float, val amp: Float)

/** Width profile of a tongue from its base (t = 0) to its tip (t = 1): a rounded bulb that tapers to a point. */
private fun profile(t: Float): Float {
    val bulb = 0.24f
    return if (t < bulb) {
        val k = (bulb - t) / bulb
        sqrt(max(0f, 1f - k * k))
    } else {
        (1f - (t - bulb) / (1f - bulb)).coerceAtLeast(0f).pow(1.18f)
    }
}

private const val SAMPLES = 22

/**
 * Fills [into] with one closed, smooth tongue of fire standing on ([cx], [baseY]). A wave runs up the body ([rise] is the
 * 0..1 loop), stronger towards the tip, so the tongue licks upward without ever leaving its base.
 */
private fun tongue(into: Path, cx: Float, baseY: Float, height: Float, width: Float, lean: Float, amp: Float, phase: Float, rise: Float) {
    into.reset()
    val lxBuf = FloatArray(SAMPLES + 1)
    val rxBuf = FloatArray(SAMPLES + 1)
    val yBuf = FloatArray(SAMPLES + 1)
    for (i in 0..SAMPLES) {
        val t = i / SAMPLES.toFloat()
        val hw = width * 0.5f * profile(t)
        val wave = amp * width * t.pow(1.35f) *
            (0.75f * sin(TAU * (1.15f * t - rise + phase)) + 0.25f * sin(TAU * (2.3f * t - 2f * rise + phase * 1.7f)))
        val c = cx + lean * height * t * t * 0.32f + wave
        yBuf[i] = baseY - t * height
        lxBuf[i] = c - hw
        rxBuf[i] = c + hw
    }
    // One loop: up the right edge to the tip, down the left edge back to the base, smoothed through midpoints.
    val total = SAMPLES * 2
    fun px(k: Int): Float = if (k <= SAMPLES) rxBuf[k] else lxBuf[total - k]
    fun py(k: Int): Float = if (k <= SAMPLES) yBuf[k] else yBuf[total - k]
    into.moveTo(px(0), py(0))
    for (k in 1 until total) {
        val mx = (px(k) + px(k + 1)) / 2f
        val my = (py(k) + py(k + 1)) / 2f
        into.quadraticBezierTo(px(k), py(k), mx, my)
    }
    into.close()
}

/** The tongues of each tier. Higher tiers burn with more of them, and Wildfire and Dragonfire throw them wide. */
private fun tonguesFor(tier: Int): List<Tongue> {
    val main = Tongue(0f, 1f, 1f, 0f, 0f, 0.16f)
    return when (tier) {
        0 -> listOf(Tongue(0f, 1f, 1f, 0f, 0f, 0.10f))
        1 -> listOf(main, Tongue(0.22f, 0.55f, 0.55f, 0.35f, 0.4f, 0.20f))
        2 -> listOf(main, Tongue(-0.24f, 0.62f, 0.58f, -0.35f, 0.3f, 0.20f), Tongue(0.26f, 0.55f, 0.52f, 0.4f, 0.65f, 0.22f))
        3 -> listOf(
            main,
            Tongue(-0.26f, 0.66f, 0.58f, -0.3f, 0.3f, 0.18f), Tongue(0.27f, 0.60f, 0.55f, 0.35f, 0.6f, 0.20f),
            Tongue(-0.12f, 0.82f, 0.50f, -0.1f, 0.8f, 0.14f),
        )
        4 -> listOf(
            Tongue(0f, 1f, 0.92f, 0f, 0f, 0.07f),
            Tongue(-0.25f, 0.62f, 0.52f, -0.15f, 0.25f, 0.06f), Tongue(0.25f, 0.62f, 0.52f, 0.15f, 0.55f, 0.06f),
        )
        5 -> listOf(
            Tongue(0f, 1f, 1f, 0.1f, 0f, 0.24f),
            Tongue(-0.30f, 0.74f, 0.60f, -0.55f, 0.2f, 0.28f), Tongue(0.32f, 0.70f, 0.58f, 0.6f, 0.55f, 0.30f),
            Tongue(-0.46f, 0.46f, 0.46f, -0.9f, 0.75f, 0.30f), Tongue(0.48f, 0.42f, 0.44f, 0.95f, 0.1f, 0.30f),
            Tongue(0.10f, 0.86f, 0.5f, 0.2f, 0.45f, 0.22f),
        )
        6 -> listOf(
            Tongue(0f, 1f, 1f, 0f, 0f, 0.14f),
            Tongue(-0.27f, 0.64f, 0.56f, -0.3f, 0.3f, 0.18f), Tongue(0.28f, 0.60f, 0.54f, 0.35f, 0.6f, 0.18f),
        )
        7 -> listOf(
            Tongue(0f, 1.04f, 1f, 0f, 0f, 0.16f),
            Tongue(-0.26f, 0.70f, 0.6f, -0.4f, 0.3f, 0.2f), Tongue(0.27f, 0.68f, 0.6f, 0.45f, 0.6f, 0.2f),
            Tongue(-0.14f, 0.86f, 0.5f, -0.15f, 0.8f, 0.16f), Tongue(0.14f, 0.84f, 0.5f, 0.15f, 0.15f, 0.16f),
        )
        else -> listOf(
            main,
            Tongue(-0.25f, 0.66f, 0.56f, -0.3f, 0.3f, 0.16f), Tongue(0.26f, 0.64f, 0.55f, 0.32f, 0.6f, 0.16f),
            Tongue(-0.12f, 0.84f, 0.48f, -0.1f, 0.8f, 0.12f), Tongue(0.13f, 0.80f, 0.46f, 0.12f, 0.15f, 0.12f),
        )
    }
}

private fun DrawScope.sparkle4(x: Float, y: Float, s: Float, a: Float, c: Color, lw: Float) {
    if (a <= 0.02f) return
    val col = c.copy(alpha = a.coerceIn(0f, 1f))
    drawLine(col, Offset(x - s, y), Offset(x + s, y), strokeWidth = lw, cap = StrokeCap.Round)
    drawLine(col, Offset(x, y - s * 1.35f), Offset(x, y + s * 1.35f), strokeWidth = lw, cap = StrokeCap.Round)
    drawCircle(col, radius = lw * 1.2f, center = Offset(x, y))
}

/**
 * The streak flame, drawn as living fire. Ten tiers (see [FLAME_TIER_NAMES]) each with their own colour and their own way
 * of burning; the flame grows a little with every day of a tier. [sway], [dance] and [flicker] swing 0..1 and back,
 * [rise] and [spin] run 0..1 and restart, so everything built from whole multiples of them loops without a jump.
 */
internal fun DrawScope.drawFlame(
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
    val tier = st.tier
    val w = size.width
    val h = size.height

    val grow = 0.60f + 0.044f * tier + 0.035f * st.heat
    val flameH = min(h * 0.66f, w * 1.10f) * grow
    val flameW = flameH * (if (tier == 4) 0.50f else 0.56f)
    val cx = w / 2f
    val baseY = h * 0.84f
    val lw = max(1.dp.toPx(), flameH * 0.012f)
    val pulse = 0.92f + 0.08f * flicker
    val leanNow = (sway - 0.5f) * 0.28f
    val midY = baseY - flameH * 0.45f
    val glowK = when (tier) { 0 -> 0.30f; 1 -> 0.55f; 2 -> 0.75f; else -> 1f }

    // 1. Aura.
    if (halo) {
        val r = flameH * (if (tier >= 8) 1.05f else 0.90f)
        drawCircle(
            Brush.radialGradient(
                listOf(pal.glow.copy(alpha = 0.34f * glowK * pulse), pal.glow.copy(alpha = 0.10f * glowK), Color.Transparent),
                center = Offset(cx, midY),
                radius = r,
            ),
            radius = r,
            center = Offset(cx, midY),
        )
    }

    // 2. Rays behind the high tiers.
    if (tier >= 8) {
        rotate(spin * 360f, Offset(cx, midY)) {
            for (i in 0 until 12) {
                val a0 = TAU * i / 12f
                val a1 = a0 + 0.07f
                val reach = flameH * 1.05f
                val p = Path()
                p.moveTo(cx, midY)
                p.lineTo(cx + reach * cos(a0), midY + reach * sin(a0))
                p.lineTo(cx + reach * cos(a1), midY + reach * sin(a1))
                p.close()
                drawPath(p, Brush.radialGradient(listOf(pal.glow.copy(alpha = 0.16f), Color.Transparent), Offset(cx, midY), reach))
            }
        }
    }

    // 3. Orbit rings (Singularity), back halves.
    val rings = if (tier == 9) 1 + min(st.layers / 4, 3) else 0
    val tilts = floatArrayOf(-18f, 24f, -52f, 58f)
    for (i in 0 until rings) orbitHalf(cx, midY, flameW * (1.25f + i * 0.16f), flameH * 0.20f, tilts[i], pal, lw, front = false)

    // 4. Celestial halo ring.
    if (tier == 8) {
        val rw = flameW * 0.95f
        drawOval(
            pal.rim.copy(alpha = 0.55f),
            topLeft = Offset(cx - rw, baseY - flameH * 1.08f),
            size = Size(rw * 2f, flameH * 0.18f),
            style = Stroke(lw * 1.6f),
        )
    }

    // 5. Dragonfire wings: two great tongues sweeping out and up.
    val tPath = Path()
    if (tier == 7) {
        for (side in intArrayOf(-1, 1)) {
            val wx = cx + side * flameW * 0.30f
            tongue(tPath, wx, baseY - flameH * 0.08f, flameH * 0.78f, flameW * 0.62f, side * 2.1f, 0.18f, if (side < 0) 0.2f else 0.7f, rise)
            drawPath(
                tPath,
                Brush.verticalGradient(
                    listOf(pal.deep.copy(alpha = 0.0f), pal.deep.copy(alpha = 0.75f), pal.base),
                    startY = baseY - flameH,
                    endY = baseY,
                ),
            )
        }
    }

    // 6. Ground glow and coal bed.
    drawOval(
        Brush.radialGradient(
            listOf(pal.glow.copy(alpha = 0.55f * glowK * pulse), Color.Transparent),
            center = Offset(cx, baseY),
            radius = flameW * 1.1f,
        ),
        topLeft = Offset(cx - flameW * 1.1f, baseY - flameW * 0.32f),
        size = Size(flameW * 2.2f, flameW * 0.64f),
    )
    coals(cx, baseY, flameW, pal, flicker, tier)

    // 7. Smoke for the dull spark and for Shadowfire.
    if (tier == 0 || tier == 6) smoke(cx, baseY, flameH, flameW, rise, if (tier == 6) pal.deep else Color(0xFF6B6560))

    // 8. The fire itself: outer body, inner body, core.
    val tongues = tonguesFor(tier)
    val top = baseY - flameH * 1.06f
    val shadow = tier == 6
    val outerBrush = Brush.verticalGradient(
        if (shadow) listOf(pal.light.copy(alpha = 0.0f), pal.light.copy(alpha = 0.8f), pal.base)
        else listOf(pal.deep.copy(alpha = 0.0f), pal.deep.copy(alpha = 0.85f), pal.base, pal.light),
        startY = top,
        endY = baseY,
    )
    val innerBrush = Brush.verticalGradient(
        if (shadow) listOf(pal.base.copy(alpha = 0f), pal.deep, Color(0xFF0B0418))
        else listOf(pal.base.copy(alpha = 0.0f), pal.light, pal.hot),
        startY = top + flameH * 0.18f,
        endY = baseY,
    )
    val coreBrush = Brush.verticalGradient(
        if (shadow) listOf(Color(0xFF12062A).copy(alpha = 0f), Color(0xFF12062A), Color(0xFF05010C))
        else listOf(pal.light.copy(alpha = 0f), pal.hot, Color.White),
        startY = top + flameH * 0.40f,
        endY = baseY,
    )
    val danceLean = (dance - 0.5f) * 0.22f
    for ((i, tg) in tongues.withIndex()) {
        val lean = tg.lean + leanNow + if (i % 2 == 0) danceLean else -danceLean
        tongue(tPath, cx + tg.dx * flameW, baseY, flameH * tg.h * pulse, flameW * tg.w, lean, tg.amp, tg.phase, rise)
        drawPath(tPath, outerBrush)
    }
    for ((i, tg) in tongues.withIndex()) {
        if (i > 2) break
        val lean = tg.lean * 0.8f + leanNow
        tongue(tPath, cx + tg.dx * flameW * 0.8f, baseY, flameH * tg.h * 0.74f, flameW * tg.w * 0.64f, lean, tg.amp * 0.9f, tg.phase + 0.08f, rise)
        drawPath(tPath, innerBrush)
    }
    tongue(tPath, cx, baseY, flameH * 0.50f * (0.96f + 0.06f * flicker), flameW * 0.36f, leanNow * 0.6f, 0.08f, 0.15f, rise)
    drawPath(tPath, coreBrush)
    if (!shadow) {
        drawCircle(
            Brush.radialGradient(listOf(Color.White.copy(alpha = 0.55f * pulse), pal.hot.copy(alpha = 0.18f), Color.Transparent), Offset(cx, baseY - flameH * 0.14f), flameW * 0.42f),
            radius = flameW * 0.42f,
            center = Offset(cx, baseY - flameH * 0.14f),
        )
    }
    // Rim light along the main tongue.
    val main = tongues[0]
    tongue(tPath, cx, baseY, flameH * main.h * pulse, flameW * main.w, main.lean + leanNow + danceLean, main.amp, main.phase, rise)
    drawPath(tPath, pal.rim.copy(alpha = if (shadow) 0.65f else 0.28f), style = Stroke(lw * 1.1f, join = StrokeJoin.Round))

    // 9. Cobalt: a steady ring of small blue jets at the base, like a burner.
    if (tier == 4) {
        for (k in 0 until 9) {
            val u = (k - 4) / 4f
            val jx = cx + u * flameW * 0.62f
            val jh = flameH * (0.16f + 0.05f * sin(TAU * (rise * 2f + k * 0.21f)))
            tongue(tPath, jx, baseY + flameW * 0.04f, jh, flameW * 0.13f, u * 0.3f, 0.05f, k * 0.17f, rise)
            drawPath(tPath, Brush.verticalGradient(listOf(pal.light.copy(alpha = 0f), pal.light, pal.hot), startY = baseY - jh, endY = baseY))
        }
    }

    // 10. Orbit rings (Singularity), front halves, with a star riding each one; then the crown.
    for (i in 0 until rings) {
        val rx = flameW * (1.25f + i * 0.16f)
        val ry = flameH * 0.20f
        orbitHalf(cx, midY, rx, ry, tilts[i], pal, lw, front = true)
        val th = TAU * (spin * (2 + i) + i * 0.37f)
        val ex = rx * cos(th)
        val ey = ry * sin(th)
        val rad = Math.toRadians(tilts[i].toDouble())
        val sx = cx + (ex * cos(rad) - ey * sin(rad)).toFloat()
        val sy = midY + (ex * sin(rad) + ey * cos(rad)).toFloat()
        drawCircle(Color.White, lw * 1.7f, Offset(sx, sy))
        sparkle4(sx, sy, lw * 5f, 0.85f, pal.hot, lw * 0.9f)
    }
    if (tier == 9) crown(cx, baseY - flameH * 1.12f, flameW, pal, lw, rise)
    if (tier == 8) {
        for (i in 0 until 5) {
            val a = TAU * (i / 5f + spin)
            val tw = max(0f, sin(TAU * (rise * 2f + i * 0.23f)))
            sparkle4(cx + cos(a) * flameW * 1.05f, midY + sin(a) * flameH * 0.48f, lw * 4.5f, tw * tw, pal.hot, lw * 0.9f)
        }
    }

    // 11. A mended streak: a gold thread stitched up the heart of the fire.
    if (info.hasMendSeam) {
        val seam = Path()
        for (i in 0..12) {
            val t = i / 12f * 0.72f
            val x = cx + leanNow * flameH * t * t * 0.32f + 0.10f * flameW * t * sin(TAU * (1.15f * t - rise))
            val y = baseY - t * flameH
            if (i == 0) seam.moveTo(x, y) else seam.lineTo(x, y)
        }
        drawPath(seam, Gold.copy(alpha = 0.30f), style = Stroke(lw * 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawPath(
            seam,
            Gold,
            style = Stroke(
                lw * 1.5f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(lw * 4.5f, lw * 3.2f), rise * lw * 7.7f),
            ),
        )
    }

    // 12. Embers rising, the odd four-point spark among them.
    val embers = if (tier == 0) 3 else min(5 + tier * 2 + (st.heat * 4f).toInt(), 28)
    for (i in 0 until embers) {
        val speed = 1 + (i % 2)
        val p = (rise * speed + hash(i) ) % 1f
        val drift = (hash(i + 50) - 0.5f) * flameW * (if (tier == 5 || tier == 7) 1.8f else 1.2f)
        val x = cx + drift * (0.3f + p) + sin(TAU * (p * 2f + hash(i + 9))) * flameW * 0.10f
        val y = baseY - flameH * 0.25f - p * flameH * 1.15f
        val r = (0.9f + (i % 3) * 0.7f) * lw * (1f - p * 0.55f)
        val a = ((1f - p) * (0.55f + 0.45f * flicker)).coerceIn(0f, 1f)
        val col = if (i % 3 == 0) pal.hot else pal.glow
        if (tier >= 3 && i % 5 == 0) sparkle4(x, y, r * 2.6f, a, col, lw * 0.7f)
        drawCircle(col.copy(alpha = a), radius = r, center = Offset(x, y))
    }
}

/** Half of a tilted orbit ellipse round the flame: the far half is drawn behind the fire, the near half in front. */
private fun DrawScope.orbitHalf(cx: Float, cy: Float, rx: Float, ry: Float, tilt: Float, pal: CrystalPalette, lw: Float, front: Boolean) {
    rotate(tilt, Offset(cx, cy)) {
        drawArc(
            color = (if (front) pal.rim else pal.glow).copy(alpha = if (front) 0.70f else 0.32f),
            startAngle = if (front) 0f else 180f,
            sweepAngle = 180f,
            useCenter = false,
            topLeft = Offset(cx - rx, cy - ry),
            size = Size(rx * 2f, ry * 2f),
            style = Stroke(lw * (if (front) 1.3f else 1f), cap = StrokeCap.Round),
        )
    }
}

/** Five star points in an arc above the Singularity. */
private fun DrawScope.crown(cx: Float, y: Float, flameW: Float, pal: CrystalPalette, lw: Float, rise: Float) {
    for (i in 0 until 5) {
        val u = (i - 2) / 2f
        val x = cx + u * flameW * 0.62f
        val yy = y + u * u * flameW * 0.22f
        val s = lw * (if (i == 2) 6.5f else 4.2f)
        val tw = 0.65f + 0.35f * sin(TAU * (rise * 2f + i * 0.2f))
        drawPath(sparklePath(x, yy, s, s * 0.32f), pal.hot.copy(alpha = tw))
        drawCircle(Brush.radialGradient(listOf(pal.glow.copy(alpha = 0.5f * tw), Color.Transparent), Offset(x, yy), s * 2.2f), s * 2.2f, Offset(x, yy))
    }
}

/** Glowing coals the fire stands on. */
private fun DrawScope.coals(cx: Float, baseY: Float, flameW: Float, pal: CrystalPalette, flicker: Float, tier: Int) {
    val n = 6
    for (i in 0 until n) {
        val u = (i - (n - 1) / 2f) / ((n - 1) / 2f)
        val cw = flameW * (0.30f + 0.08f * hash(i + 3))
        val ch = cw * 0.52f
        val x = cx + u * flameW * 0.62f - cw / 2f
        val y = baseY - ch * 0.45f + kotlin.math.abs(u) * ch * 0.35f
        val heat = (0.65f + 0.35f * sin(TAU * (flicker * 0.5f + hash(i)))).coerceIn(0f, 1f)
        val hot = if (tier == 0) Color(0xFFB06A40) else pal.hot
        drawOval(
            Brush.verticalGradient(listOf(lerp(pal.deep, hot, 0.55f * heat), lerp(Color(0xFF14100E), pal.deep, 0.6f)), startY = y, endY = y + ch),
            topLeft = Offset(x, y),
            size = Size(cw, ch),
        )
    }
}

/** Soft smoke puffs drifting up. */
private fun DrawScope.smoke(cx: Float, baseY: Float, flameH: Float, flameW: Float, rise: Float, color: Color) {
    for (i in 0 until 5) {
        val p = (rise + i / 5f) % 1f
        val x = cx + sin(TAU * (p + i * 0.3f)) * flameW * 0.35f
        val y = baseY - flameH * (0.55f + p * 0.9f)
        val r = flameW * (0.18f + p * 0.30f)
        drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.22f * (1f - p)), Color.Transparent), Offset(x, y), r), r, Offset(x, y))
    }
}
