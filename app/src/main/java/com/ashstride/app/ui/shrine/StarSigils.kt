package com.ashstride.app.ui.shrine

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.ashstride.app.domain.BadgeRim
import com.ashstride.app.domain.MenderRules
import com.ashstride.app.domain.ShrineSky
import com.ashstride.app.domain.TrialMark
import com.ashstride.app.ui.components.rimColor
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.theme.Sky

/** A four-pointed star with a soft halo. */
internal fun DrawScope.drawGlint(center: Offset, outer: Float, color: Color, alpha: Float = 1f, halo: Float = 2.4f) {
    val hr = outer * halo
    drawCircle(
        Brush.radialGradient(listOf(color.copy(alpha = 0.34f * alpha), Color.Transparent), center = center, radius = hr),
        radius = hr,
        center = center,
    )
    drawPath(sparklePath(center.x, center.y, outer, outer * 0.30f), color.copy(alpha = alpha))
}

/** History mark of a past week: won = lit star, lost = cold star, skipped = empty ring. */
@Composable
internal fun TrialMarkStar(mark: TrialMark, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val c = center
        val r = size.minDimension * 0.34f
        when (mark) {
            TrialMark.LIT -> drawGlint(c, r, tint)
            TrialMark.COLD -> drawPath(sparklePath(c.x, c.y, r, r * 0.3f), Sky.Muted.copy(alpha = 0.55f), style = Stroke(width = 1.dp.toPx()))
            TrialMark.EMPTY -> drawCircle(Sky.Muted.copy(alpha = 0.4f), r * 0.45f, c, style = Stroke(width = 1.dp.toPx()))
        }
    }
}

/** Your personal trial sky: one star for every trial you have won. New stars never move the old ones. */
@Composable
fun TrialSky(wins: Int, modifier: Modifier = Modifier) {
    val count = wins.coerceIn(0, 200)
    val h = (52 + minOf(count, 6) * 10).coerceIn(52, 86)
    Canvas(modifier.fillMaxWidth().height(h.dp)) {
        val d = 1.dp.toPx()
        val pts = ShrineSky.skyPoints(count)
        for (i in pts.indices) {
            val p = Offset(pts[i].first * size.width, pts[i].second * size.height * 0.72f + size.height * 0.12f)
            val outer = (3f + (i % 3)) * d
            drawGlint(p, outer, if (i % 4 == 0) Sky.Dust else Sky.Fire, alpha = 0.75f + 0.25f * ((i % 2).toFloat()))
        }
        if (count == 0) {
            for (i in 0 until 5) {
                drawCircle(
                    Sky.Muted.copy(alpha = 0.3f),
                    2f * d,
                    Offset(size.width * (0.15f + 0.17f * i), size.height * 0.48f),
                    style = Stroke(width = 1f * d),
                )
            }
        }
    }
}

// ---- feat ladders ----------------------------------------------------------------------------------------------

/** One rung star of a feat ladder, with a line to its neighbours. Lit stars wear their rim colour. */
@Composable
internal fun LadderStar(rim: BadgeRim, lit: Boolean, lineLeftLit: Boolean, lineRightLit: Boolean, first: Boolean, last: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(26.dp)) {
        val c = center
        val tint = rimColor(rim)
        val d = 1.dp.toPx()
        if (!first) drawLine(if (lineLeftLit) tint.copy(alpha = 0.85f) else Sky.Muted.copy(alpha = 0.25f), Offset(0f, c.y), c, strokeWidth = 1.5f * d)
        if (!last) drawLine(if (lineRightLit) tint.copy(alpha = 0.85f) else Sky.Muted.copy(alpha = 0.25f), c, Offset(size.width, c.y), strokeWidth = 1.5f * d)
        if (lit) drawGlint(c, 8f * d, tint) else drawCircle(Sky.Muted.copy(alpha = 0.55f), 3.5f * d, c, style = Stroke(width = 1f * d))
    }
}

// ---- Mender shards ---------------------------------------------------------------------------------------------

/** The shards on the way to the next Mender: a gold star for each one held, an outline for each one missing. */
@Composable
internal fun ShardStars(shards: Int, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(56.dp)) {
        val d = 1.dp.toPx()
        val need = MenderRules.SHARDS_PER_MENDER
        val step = 72f * d
        val first = size.width / 2f - step * (need - 1) / 2f
        for (i in 0 until need) {
            val c = Offset(first + i * step, size.height / 2f)
            if (i > 0) drawLine(if (i < shards) Sky.Dust.copy(alpha = 0.7f) else Sky.Muted.copy(alpha = 0.25f), Offset(c.x - step + 18f * d, c.y), Offset(c.x - 18f * d, c.y), strokeWidth = 1.2f * d)
            if (i < shards) drawGlint(c, 14f * d, Sky.Dust) else drawPath(sparklePath(c.x, c.y, 13f * d, 4f * d), Sky.Muted.copy(alpha = 0.6f), style = Stroke(width = 1.2f * d))
        }
    }
}
