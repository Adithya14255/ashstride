package com.ashstride.app.ui.shrine

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.ashstride.app.ui.theme.Sky
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** How the shrine looks right now: a quiet week, a trial just won (brighter, sparks) or a trial just lost (cold, dim). */
internal enum class SceneMood { QUIET, WON, LOST }

/** Where the altar sits in the scene, as fractions of its height. The flame is placed on top of it by the screen. */
internal object SceneGeo {
    const val GROUND = 0.80f
    const val ALTAR_TOP = 0.72f
}

private fun Color.a(f: Float): Color = copy(alpha = (alpha * f).coerceIn(0f, 1f))

/**
 * One shrine scene per chapter, drawn in code (Cosmic Lantern batch 2): 0 ring of cold stones, 1 charred beams, 2 salt-white
 * altar, 3 shards of glass, 4 shrine above the waterline, 5 the flame lights the shrine, 6 golden stair. Everything
 * fades into the night page at the edges, so the scene has no box around it.
 */
internal fun DrawScope.drawShrineScene(index: Int, mood: SceneMood) {
    val w = size.width
    val h = size.height
    val d = 1.dp.toPx()
    drawRect(
        Brush.verticalGradient(
            listOf(Sky.Zenith.copy(alpha = 0.92f), Sky.Mid.copy(alpha = 0.35f), Color.Transparent),
            startY = 0f,
            endY = h * 0.85f,
        ),
    )
    for (i in 0 until 22) {
        val x = w * ((i * 73 + index * 11) % 100) / 100f
        val y = h * ((i * 131 + index * 7) % 100) / 100f
        drawCircle(Sky.Bright.copy(alpha = 0.06f + 0.1f * ((i % 5) / 5f)), (0.9f + (i % 2)) * d, Offset(x, y))
    }
    val tone = if (mood == SceneMood.LOST) 0.55f else 1f
    val glowK = when (mood) {
        SceneMood.WON -> 1.9f
        SceneMood.LOST -> 0.35f
        SceneMood.QUIET -> 1f
    }
    when (index) {
        1 -> sceneCinderwood(w, h, d, tone, glowK)
        2 -> sceneSalt(w, h, d, tone, glowK)
        3 -> sceneGlass(w, h, d, tone, glowK)
        4 -> sceneDrowned(w, h, d, tone, glowK)
        5 -> sceneLongDark(w, h, d, tone, glowK)
        6 -> sceneStair(w, h, d, tone, glowK)
        else -> sceneAshen(w, h, d, tone, glowK)
    }
    if (mood == SceneMood.WON) sparks(w, h, d)
}

// ---- shared pieces ---------------------------------------------------------------------------------------------

private fun DrawScope.ground(w: Float, h: Float, color: Color, tone: Float) {
    val y0 = h * 0.76f
    drawRect(
        Brush.verticalGradient(0f to color.a(0f), 0.25f to color.a(0.9f * tone), 1f to color.a(0f), startY = y0, endY = h),
        topLeft = Offset(0f, y0),
        size = Size(w, h - y0),
    )
}

private fun DrawScope.glow(w: Float, h: Float, color: Color, alpha: Float, radiusK: Float = 0.9f) {
    val c = Offset(w / 2f, h * 0.62f)
    val r = h * radiusK
    drawCircle(
        Brush.radialGradient(listOf(color.copy(alpha = alpha.coerceIn(0f, 1f)), Color.Transparent), center = c, radius = r),
        radius = r,
        center = c,
    )
}

private fun DrawScope.ridge(w: Float, baseY: Float, amp: Float, seed: Float, color: Color) {
    val p = Path()
    p.moveTo(0f, baseY)
    val steps = 28
    for (i in 0..steps) {
        val t = i / steps.toFloat()
        val y = baseY - amp * (0.55f + 0.30f * sin(t * 9f + seed) + 0.15f * sin(t * 23f + seed * 2f))
        p.lineTo(w * t, y)
    }
    p.lineTo(w, baseY)
    p.close()
    drawPath(p, color)
}

private fun DrawScope.altar(w: Float, h: Float, d: Float, stone: Color, edge: Color, tone: Float) {
    val cx = w / 2f
    val top = h * SceneGeo.ALTAR_TOP
    val base = h * SceneGeo.GROUND
    val p = Path()
    p.moveTo(cx - w * 0.15f, top)
    p.lineTo(cx + w * 0.15f, top)
    p.lineTo(cx + w * 0.19f, base)
    p.lineTo(cx - w * 0.19f, base)
    p.close()
    drawPath(p, Brush.verticalGradient(listOf(stone.a(tone), stone.a(tone * 0.55f)), startY = top, endY = base))
    drawLine(edge.a(tone), Offset(cx - w * 0.155f, top), Offset(cx + w * 0.155f, top), strokeWidth = 3f * d, cap = StrokeCap.Round)
}

/** A few embers rising round the altar after a won trial. */
private fun DrawScope.sparks(w: Float, h: Float, d: Float) {
    val rnd = java.util.Random(5L)
    for (i in 0 until 16) {
        val x = w * (0.22f + 0.56f * rnd.nextFloat())
        val y = h * (0.20f + 0.50f * rnd.nextFloat())
        val r = (0.8f + 1.4f * rnd.nextFloat()) * d
        drawCircle(Sky.Dust.copy(alpha = 0.35f + 0.5f * rnd.nextFloat()), r, Offset(x, y))
    }
}

// ---- 1 The Ashen Plain: a ring of cold stones ------------------------------------------------------------------

private fun DrawScope.ringStones(w: Float, h: Float, d: Float, tone: Float, front: Boolean) {
    val cx = w / 2f
    val cy = h * 0.80f
    val rx = w * 0.40f
    val ry = h * 0.055f
    val n = 9
    for (i in 0 until n) {
        val a = 2.0 * PI * i / n + 0.3
        val sy = cy + ry * sin(a).toFloat()
        val isFront = sin(a) >= 0.0
        if (isFront != front) continue
        val sx = cx + rx * cos(a).toFloat()
        val tall = if (i % 3 == 0) 24f else 18f
        drawOval(Color(0xFF3A3F58).a(tone), topLeft = Offset(sx - 7f * d, sy - tall * d), size = Size(14f * d, tall * d))
        drawOval(Color(0xFF5A6080).a(tone * 0.6f), topLeft = Offset(sx - 5f * d, sy - tall * d), size = Size(7f * d, 6f * d))
    }
}

private fun DrawScope.sceneAshen(w: Float, h: Float, d: Float, tone: Float, glowK: Float) {
    ridge(w, h * 0.72f, h * 0.08f, 1.3f, Color(0xFF151828).a(tone))
    glow(w, h, Color(0xFFFFB067), 0.12f * glowK)
    ground(w, h, Color(0xFF2A2D40), tone)
    ringStones(w, h, d, tone, front = false)
    altar(w, h, d, Color(0xFF2B2F45), Color(0xFF59607F), tone)
    ringStones(w, h, d, tone, front = true)
}

// ---- 2 Cinderwood: charred beams -------------------------------------------------------------------------------

private fun DrawScope.sceneCinderwood(w: Float, h: Float, d: Float, tone: Float, glowK: Float) {
    val trunk = Color(0xFF10101A).a(tone)
    for (i in 0..6) {
        val x = w * (0.05f + 0.15f * i)
        val top = h * (0.25f + 0.07f * ((i * 5) % 4))
        drawLine(trunk, Offset(x, h * 0.78f), Offset(x, top), strokeWidth = 5f * d)
    }
    glow(w, h, Color(0xFFFF8A4D), 0.14f * glowK)
    ground(w, h, Color(0xFF1E1A24), tone)
    val beam = Color(0xFF1B1620).a(tone)
    drawLine(beam, Offset(w * 0.17f, h * 0.80f), Offset(w * 0.20f, h * 0.22f), strokeWidth = 11f * d)
    drawLine(beam, Offset(w * 0.83f, h * 0.80f), Offset(w * 0.79f, h * 0.30f), strokeWidth = 11f * d)
    drawLine(beam, Offset(w * 0.20f, h * 0.30f), Offset(w * 0.42f, h * 0.26f), strokeWidth = 7f * d)
    drawLine(beam, Offset(w * 0.79f, h * 0.38f), Offset(w * 0.62f, h * 0.34f), strokeWidth = 7f * d)
    val ember = Color(0xFFFF9A4D).a(0.55f * tone)
    val glints = listOf(0.19f to 0.35f, 0.18f to 0.52f, 0.185f to 0.66f, 0.81f to 0.45f, 0.82f to 0.62f, 0.30f to 0.285f, 0.70f to 0.355f)
    for (g in glints) drawCircle(ember, 1.8f * d, Offset(w * g.first, h * g.second))
    altar(w, h, d, Color(0xFF241F2C), Color(0xFF6A5A55), tone)
}

// ---- 3 The Salt Roads: salt-white altar under open sky ---------------------------------------------------------

private fun DrawScope.sceneSalt(w: Float, h: Float, d: Float, tone: Float, glowK: Float) {
    glow(w, h, Color(0xFFBFC8F0), 0.16f * glowK)
    drawLine(Color(0xFFB9C0DD).a(0.35f * tone), Offset(0f, h * 0.745f), Offset(w, h * 0.745f), strokeWidth = 1f * d)
    ground(w, h, Color(0xFF9AA2C2), tone)
    val rnd = java.util.Random(3L)
    val salt = Color(0xFFE9ECF8).a(0.6f * tone)
    for (i in 0 until 14) {
        val x = w * (0.04f + 0.92f * rnd.nextFloat())
        val y = h * (0.79f + 0.12f * rnd.nextFloat())
        val s = (4f + 8f * rnd.nextFloat()) * d
        val p = Path()
        p.moveTo(x, y - s)
        p.lineTo(x + s * 0.55f, y)
        p.lineTo(x - s * 0.55f, y)
        p.close()
        drawPath(p, salt)
    }
    altar(w, h, d, Color(0xFFDDE2F5), Color(0xFFFFFFFF), tone)
}

// ---- 4 The Glass Hills: shards of glass ------------------------------------------------------------------------

private fun DrawScope.shard(cx: Float, topY: Float, baseY: Float, halfW: Float, d: Float, tone: Float) {
    val p = Path()
    p.moveTo(cx, topY)
    p.lineTo(cx + halfW, topY + (baseY - topY) * 0.55f)
    p.lineTo(cx + halfW * 0.2f, baseY)
    p.lineTo(cx - halfW, topY + (baseY - topY) * 0.62f)
    p.close()
    drawPath(p, Sky.Fire.a(0.16f * tone))
    drawLine(Sky.Fire.a(0.35f * tone), Offset(cx, topY), Offset(cx + halfW * 0.2f, baseY), strokeWidth = 1f * d)
    drawPath(p, Sky.Fire.a(0.55f * tone), style = Stroke(width = 1.2f * d))
}

private fun DrawScope.sceneGlass(w: Float, h: Float, d: Float, tone: Float, glowK: Float) {
    ridge(w, h * 0.74f, h * 0.10f, 4.1f, Color(0xFF14203A).a(tone))
    glow(w, h, Sky.Fire, 0.14f * glowK)
    ground(w, h, Color(0xFF1B2A48), tone)
    shard(w * 0.16f, h * 0.28f, h * 0.80f, w * 0.06f, d, tone)
    shard(w * 0.85f, h * 0.22f, h * 0.80f, w * 0.065f, d, tone)
    shard(w * 0.70f, h * 0.46f, h * 0.80f, w * 0.035f, d, tone)
    altar(w, h, d, Color(0xFF263552), Color(0xFF8FA6D8), tone)
}

// ---- 5 The Drowned Spires: shrine above the waterline ----------------------------------------------------------

private fun DrawScope.sceneDrowned(w: Float, h: Float, d: Float, tone: Float, glowK: Float) {
    val spire = Color(0xFF141A2E).a(tone)
    for (x in listOf(0.10f, 0.90f)) {
        drawRect(spire, topLeft = Offset(w * x - 6f * d, h * 0.42f), size = Size(12f * d, h * 0.36f))
        val roof = Path()
        roof.moveTo(w * x - 9f * d, h * 0.42f)
        roof.lineTo(w * x, h * 0.30f)
        roof.lineTo(w * x + 9f * d, h * 0.42f)
        roof.close()
        drawPath(roof, spire)
    }
    glow(w, h, Color(0xFF6FA8D8), 0.12f * glowK)
    val y0 = h * 0.76f
    drawRect(
        Brush.verticalGradient(0f to Color(0xFF16304A).a(0f), 0.2f to Color(0xFF16304A).a(0.85f * tone), 1f to Color(0xFF16304A).a(0f), startY = y0, endY = h),
        topLeft = Offset(0f, y0),
        size = Size(w, h - y0),
    )
    val line = Color(0xFF6FA8D8).a(0.20f * tone)
    for (k in 0..4) {
        val y = h * (0.82f + 0.035f * k)
        var x = w * (0.04f + 0.05f * (k % 2))
        while (x < w * 0.95f) {
            drawLine(line, Offset(x, y), Offset(x + w * 0.07f, y), strokeWidth = 1f * d)
            x += w * 0.13f
        }
    }
    val pillar = Color(0xFF2B2F45).a(tone)
    val cx = w / 2f
    drawLine(pillar, Offset(cx - w * 0.11f, h * SceneGeo.GROUND), Offset(cx - w * 0.11f, h * 0.93f), strokeWidth = 8f * d)
    drawLine(pillar, Offset(cx + w * 0.11f, h * SceneGeo.GROUND), Offset(cx + w * 0.11f, h * 0.93f), strokeWidth = 8f * d)
    for (sx in listOf(-0.11f, 0.11f)) {
        drawOval(
            Color(0xFF6FA8D8).a(0.35f * tone),
            topLeft = Offset(cx + w * sx - 16f * d, h * 0.915f),
            size = Size(32f * d, 7f * d),
            style = Stroke(width = 1f * d),
        )
    }
    drawOval(Sky.Dust.a(0.10f * tone * glowK), topLeft = Offset(cx - w * 0.14f, h * 0.84f), size = Size(w * 0.28f, h * 0.05f))
    altar(w, h, d, Color(0xFF28304A), Color(0xFF7088B0), tone)
}

// ---- 6 The Long Dark: your flame lights the shrine -------------------------------------------------------------

private fun DrawScope.sceneLongDark(w: Float, h: Float, d: Float, tone: Float, glowK: Float) {
    val stone = Color(0xFF0C0D18).a(tone)
    for (x in listOf(0.06f, 0.17f, 0.83f, 0.94f)) {
        drawRect(stone, topLeft = Offset(w * x - 7f * d, h * (0.56f + 0.05f * ((x * 100).toInt() % 3))), size = Size(14f * d, h * 0.25f))
    }
    glow(w, h, Sky.Dust, 0.34f * glowK, radiusK = 1.1f)
    ground(w, h, Color(0xFF0A0B14), tone)
    val cx = w / 2f
    drawOval(
        Brush.radialGradient(listOf(Sky.Dust.copy(alpha = (0.30f * glowK).coerceIn(0f, 1f)), Color.Transparent), center = Offset(cx, h * 0.82f), radius = w * 0.34f),
        topLeft = Offset(cx - w * 0.34f, h * 0.79f),
        size = Size(w * 0.68f, h * 0.07f),
    )
    altar(w, h, d, Color(0xFF14172A), Sky.Dust, tone)
}

// ---- 7 The Sunward Stair: golden stair -------------------------------------------------------------------------

private fun DrawScope.sceneStair(w: Float, h: Float, d: Float, tone: Float, glowK: Float) {
    val cx = w / 2f
    val sun = Offset(cx, h * 0.20f)
    drawCircle(
        Brush.radialGradient(listOf(Sky.Dust.copy(alpha = (0.34f * glowK).coerceIn(0f, 1f)), Color.Transparent), center = sun, radius = h * 0.55f),
        radius = h * 0.55f,
        center = sun,
    )
    ground(w, h, Color(0xFF3A3020), tone)
    for (i in 0 until 7) {
        val width = w * (0.74f - 0.085f * i)
        val y = h * (0.72f - 0.07f * i)
        val tl = Offset(cx - width / 2f, y)
        drawRect(Sky.Dust.a((0.10f + 0.03f * i) * tone), topLeft = tl, size = Size(width, h * 0.062f))
        drawLine(Sky.Dust.a(0.38f * tone), tl, Offset(cx + width / 2f, y), strokeWidth = 1f * d)
    }
    glow(w, h, Sky.Dust, 0.12f * glowK)
    altar(w, h, d, Color(0xFF3A3020), Sky.Dust, tone)
}
