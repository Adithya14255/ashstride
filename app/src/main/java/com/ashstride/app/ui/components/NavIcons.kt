package com.ashstride.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The drawings of the bottom bar on a 24-unit grid: a ringed planet, a zigzag of stars, a telescope, a winding road, a person. */
enum class NavGlyph(internal val line: String, internal val dots: List<Offset> = emptyList()) {
    HOME(""),
    STREAK("M5 18L10 7L15 13L19 5", listOf(Offset(5f, 18f), Offset(10f, 7f), Offset(15f, 13f), Offset(19f, 5f))),
    SHRINE("M4 20H20M6 20A6 6 0 0 1 18 20M12 14L17 4M14.6 3L18.6 5"),
    JOURNEY("M8 21C5 16 18 14 15 10C13 7 9 8 10 3.6"),
    PROFILE("M4.5 20.5C5.5 15.5 18.5 15.5 19.5 20.5"),
}

@Composable
fun NavIcon(glyph: NavGlyph, color: Color, modifier: Modifier = Modifier, iconSize: Dp = 24.dp) {
    val path = remember(glyph) { if (glyph.line.isEmpty()) null else PathParser().parsePathString(glyph.line).toPath() }
    Canvas(modifier.size(iconSize)) {
        scale(size.minDimension / 24f, Offset.Zero) {
            val pen = Stroke(width = 1.6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            if (path != null) drawPath(path, color, style = pen)
            for (d in glyph.dots) drawCircle(color, 1.9f, d)
            when (glyph) {
                NavGlyph.HOME -> {
                    drawCircle(color, 4.2f, Offset(12f, 12f), style = pen)
                    rotate(-18f, Offset(12f, 12f)) { drawOval(color, Offset(1.5f, 8.4f), Size(21f, 7.2f), style = pen) }
                }
                NavGlyph.JOURNEY -> drawCircle(color, 1.7f, Offset(10f, 3f))
                NavGlyph.PROFILE -> drawCircle(color, 3.8f, Offset(12f, 8f), style = pen)
                else -> Unit
            }
        }
    }
}
