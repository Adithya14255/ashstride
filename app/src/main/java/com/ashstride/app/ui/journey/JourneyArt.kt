package com.ashstride.app.ui.journey

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.ashstride.app.ui.theme.Sky
import kotlin.math.sin

private val FOG = Color(0xFF070A14)
private val UNSEEN = Color(0xFF12182A)

fun DrawScope.drawNightSky(alpha: Float = 1f) {
    drawRect(
        Brush.verticalGradient(
            listOf(Sky.Zenith.copy(alpha = alpha), Sky.Mid.copy(alpha = alpha), Sky.Horizon.copy(alpha = alpha)),
        ),
    )
    val seed = (size.width * 0.37f + size.height).toInt()
    for (i in 0 until 24) {
        val x = size.width * ((i * 73 + seed) % 997) / 997f
        val y = size.height * ((i * 131 + seed) % 983) / 983f
        drawCircle(Sky.Bright.copy(alpha = 0.15f * alpha), 1.2.dp.toPx(), Offset(x, y))
    }
}

private fun DrawScope.ridgeLine(y: Float, color: Color, points: FloatArray, alpha: Float) {
    val p = Path()
    var i = 0
    while (i < points.size) {
        val x = size.width * points[i]
        val py = y + size.height * points[i + 1]
        if (i == 0) p.moveTo(x, py) else p.lineTo(x, py)
        i += 2
    }
    p.lineTo(size.width, size.height)
    p.lineTo(0f, size.height)
    p.close()
    drawPath(p, color.copy(alpha = alpha))
    drawPath(p, Sky.Silver.copy(alpha = 0.12f * alpha), style = Stroke(1.dp.toPx()))
}

fun DrawScope.drawChapterPanorama(chapterId: String, fogged: Boolean) {
    val a = if (fogged) 0.38f else 1f
    drawNightSky(a)
    when (chapterId) {
        "c1" -> {
            drawRect(
                Brush.verticalGradient(
                    listOf(Color(0xFF1E1A18), Color(0xFF2A2420)),
                    startY = size.height * 0.55f,
                    endY = size.height,
                ),
                topLeft = Offset(0f, size.height * 0.55f),
                size = Size(size.width, size.height * 0.45f),
            )
            ridgeLine(size.height * 0.52f, Color(0xFF3A3430), floatArrayOf(0f, 0.08f, 0.22f, 0.12f, 0.45f, 0.18f, 0.68f, 0.10f, 1f, 0.14f), a)
            for (i in 0..8) {
                val x = size.width * (0.08f + i * 0.1f)
                drawCircle(Color(0xFF4A4038).copy(alpha = 0.7f * a), 3.dp.toPx(), Offset(x, size.height * 0.78f))
            }
        }
        "c2" -> {
            ridgeLine(size.height * 0.50f, Color(0xFF1A1410), floatArrayOf(0f, 0.22f, 0.35f, 0.08f, 0.55f, 0.28f, 0.8f, 0.12f, 1f, 0.20f), a)
            for (i in 0..11) {
                val x = size.width * (0.05f + i * 0.085f)
                val h = size.height * (0.22f + (i % 3) * 0.06f)
                drawLine(Color(0xFF2A2018).copy(alpha = a), Offset(x, size.height * 0.55f), Offset(x + 4.dp.toPx(), size.height * 0.55f - h), strokeWidth = 5.dp.toPx())
            }
        }
        "c3" -> {
            drawRect(Color(0xFFD8D4CC).copy(alpha = 0.25f * a), topLeft = Offset(0f, size.height * 0.62f), size = Size(size.width, size.height * 0.38f))
            ridgeLine(size.height * 0.45f, Color(0xFF9AA4B8).copy(alpha = 0.5f), floatArrayOf(0f, 0.16f, 0.5f, 0.10f, 1f, 0.18f), a * 0.7f)
        }
        "c4" -> {
            ridgeLine(size.height * 0.48f, Color(0xFF5A6A88).copy(alpha = 0.8f), floatArrayOf(0f, 0.30f, 0.3f, 0.12f, 0.55f, 0.28f, 0.8f, 0.14f, 1f, 0.22f), a)
            val spark = Path()
            for (i in 0..20) {
                val t = i / 20f
                val x = size.width * (0.2f + 0.6f * t)
                val y = size.height * (0.58f - 0.25f * t + 0.04f * sin(t * 12f))
                if (i == 0) spark.moveTo(x, y) else spark.lineTo(x, y)
            }
            drawPath(spark, Sky.Bright.copy(alpha = 0.35f * a), style = Stroke(1.5.dp.toPx()))
        }
        "c5" -> {
            drawRect(
                Brush.verticalGradient(
                    listOf(Color(0xFF0A1628), Color(0xFF06101C)),
                    startY = size.height * 0.58f,
                    endY = size.height,
                ),
                topLeft = Offset(0f, size.height * 0.58f),
                size = Size(size.width, size.height * 0.42f),
            )
            ridgeLine(size.height * 0.42f, Color(0xFF2A3A52), floatArrayOf(0f, 0.14f, 0.4f, 0.22f, 0.7f, 0.10f, 1f, 0.18f), a)
            for (i in 0..4) {
                val x = size.width * (0.15f + i * 0.18f)
                drawLine(Sky.Muted.copy(alpha = 0.4f * a), Offset(x, size.height * 0.42f), Offset(x, size.height * 0.70f), strokeWidth = 2.dp.toPx())
            }
        }
        "c6" -> {
            drawRect(Color.Black.copy(alpha = 0.55f * a))
            ridgeLine(size.height * 0.55f, Color(0xFF151A28), floatArrayOf(0f, 0.10f, 0.5f, 0.08f, 1f, 0.12f), a)
            drawCircle(Sky.Dust.copy(alpha = 0.18f * a), size.width * 0.15f, Offset(size.width * 0.82f, size.height * 0.22f), style = Stroke(1.dp.toPx()))
        }
        "c7" -> {
            drawRect(
                Brush.verticalGradient(listOf(Color(0xFF3A2E18).copy(alpha = a), Color(0xFF1A1408).copy(alpha = a))),
                topLeft = Offset(0f, size.height * 0.50f),
                size = Size(size.width, size.height * 0.5f),
            )
            ridgeLine(size.height * 0.38f, Color(0xFF6A5A38), floatArrayOf(0f, 0.26f, 0.35f, 0.14f, 0.7f, 0.20f, 1f, 0.30f), a)
            for (i in 0..6) {
                val x = size.width * (0.55f + i * 0.06f)
                drawLine(Sky.Dust.copy(alpha = 0.6f * a), Offset(x, size.height), Offset(x - 8.dp.toPx(), size.height * 0.35f), strokeWidth = 3.dp.toPx())
            }
        }
        else -> ridgeLine(size.height * 0.5f, Color(0xFF2A3040), floatArrayOf(0f, 0.12f, 1f, 0.12f), a)
    }
    if (fogged) drawRect(Brush.verticalGradient(listOf(Color.Transparent, FOG.copy(alpha = 0.75f))))
}

fun DrawScope.drawWaypointGlyph(index: Int, unseen: Boolean) {
    val a = if (unseen) 0.28f else 1f
    val c = center
    val d = 1.dp.toPx()
    if (unseen) drawRect(UNSEEN)
    else drawNightSky(0.82f)
    when (index) {
        0 -> { drawCircle(Sky.Dust.copy(alpha = 0.35f * a), 8 * d, c); drawRect(Color(0xFF3A3430).copy(alpha = 0.7f * a), topLeft = Offset(c.x - 12 * d, c.y), size = Size(24 * d, 10 * d)) }
        1 -> { drawLine(Sky.Muted.copy(alpha = a), Offset(c.x - 14 * d, c.y + 8 * d), Offset(c.x, c.y - 12 * d), 2 * d); drawLine(Sky.Muted.copy(alpha = a), Offset(c.x + 14 * d, c.y + 8 * d), Offset(c.x, c.y - 12 * d), 2 * d) }
        2 -> drawCircle(Sky.Muted.copy(alpha = 0.6f * a), 10 * d, Offset(c.x, c.y + 4 * d), style = Stroke(2 * d))
        3, 4, 5, 6 -> { drawLine(Color(0xFF2A2018).copy(alpha = a), Offset(c.x, size.height - 2 * d), Offset(c.x, c.y), 4 * d); drawLine(Color(0xFF2A2018).copy(alpha = a), Offset(c.x - 6 * d, c.y - 8 * d), Offset(c.x + 6 * d, c.y - 8 * d), 2 * d) }
        7, 8, 9 -> drawRect(Color(0xFFD8D4CC).copy(alpha = 0.35f * a), topLeft = Offset(2 * d, c.y), size = Size(size.width - 4 * d, size.height * 0.35f))
        10, 11, 12 -> { drawOval(Sky.Silver.copy(alpha = 0.25f * a), topLeft = Offset(c.x - 16 * d, c.y - 6 * d), size = Size(32 * d, 14 * d)) }
        13, 14, 15, 16 -> {
            val shard = Path(); shard.moveTo(c.x, c.y - 14 * d); shard.lineTo(c.x + 6 * d, c.y); shard.lineTo(c.x, c.y + 16 * d); shard.lineTo(c.x - 6 * d, c.y); shard.close()
            drawPath(shard, Sky.Bright.copy(alpha = 0.4f * a))
        }
        17, 18, 19 -> drawRect(Color.Black.copy(alpha = 0.5f * a))
        20, 21 -> drawCircle(Sky.Dust.copy(alpha = 0.2f * a), 16 * d, c, style = Stroke(1.5f * d))
        22 -> {
            for (i in 0..4) drawLine(Sky.Dust.copy(alpha = 0.5f * a), Offset(c.x - 14 * d + i * 7 * d, size.height - 2 * d), Offset(c.x - 10 * d + i * 7 * d, c.y - 10 * d), 2 * d)
        }
        else -> drawCircle(Sky.Fire.copy(alpha = 0.55f * a), 14 * d, c)
    }
}