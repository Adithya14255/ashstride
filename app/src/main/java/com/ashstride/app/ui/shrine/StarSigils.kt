package com.ashstride.app.ui.shrine

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import com.ashstride.app.domain.BadgeRim
import com.ashstride.app.domain.MenderRules
import com.ashstride.app.domain.ShrineSky
import com.ashstride.app.domain.TrialMark
import com.ashstride.app.domain.TrialShape
import com.ashstride.app.domain.TrialSkyPlan
import com.ashstride.app.ui.components.FlameShapes
import com.ashstride.app.ui.components.SkyHair
import com.ashstride.app.ui.components.TrackedLabel
import com.ashstride.app.ui.components.rimColor
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.theme.Gilt
import com.ashstride.app.ui.theme.Sky
import kotlin.math.PI
import kotlin.math.sin

/** A sigil is sealed (dim star under wax) until its card is picked; the picked one is ignited. */
internal enum class SigilState { SEALED, IGNITED }

/** Section heading of the sky look: small tracked gold capitals over a hairline. */
@Composable
internal fun SkyHeading(text: String, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TrackedLabel(text, color = Sky.Dust)
        SkyHair(alpha = 0.3f)
    }
}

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

/**
 * A star sigil in the rim colour of its card tier: bronze Easy, silver Medium, gold Hard, prismatic Legendary.
 * Sealed = a dim star under a wax seal. Ignited = bright, seal broken, haloed. [pulse] is 0..1 and drives a slow breath.
 */
internal fun DrawScope.drawSigil(center: Offset, radius: Float, rim: BadgeRim, state: SigilState, pulse: Float) {
    val tint = rimColor(rim)
    val ignited = state == SigilState.IGNITED
    val prism = rim == BadgeRim.PRISMATIC
    val breathe = 1f + 0.06f * sin(2.0 * PI * pulse).toFloat()
    val haloR = radius * (if (ignited) 2.6f else 1.7f) * breathe
    drawCircle(
        Brush.radialGradient(listOf(tint.copy(alpha = if (ignited) 0.45f else 0.12f), Color.Transparent), center = center, radius = haloR),
        radius = haloR,
        center = center,
    )
    val big = sparklePath(center.x, center.y, radius, radius * 0.26f)
    val small = sparklePath(center.x, center.y, radius * 0.62f, radius * 0.2f)
    val a = if (ignited) 1f else 0.30f
    if (prism) drawPath(big, Brush.sweepGradient(Gilt.Prism, center), alpha = a) else drawPath(big, tint, alpha = a)
    rotate(45f, center) {
        if (prism) drawPath(small, Brush.sweepGradient(Gilt.Prism, center), alpha = a) else drawPath(small, tint, alpha = a)
    }
    if (ignited) {
        drawCircle(Sky.Bright, radius * 0.16f, center)
    } else {
        drawCircle(Color(0xFF4A1C28), radius * 0.36f, center)
        drawCircle(Color(0xFF7A2E3E).copy(alpha = 0.8f), radius * 0.36f, center, style = Stroke(width = radius * 0.05f))
        drawPath(sparklePath(center.x, center.y, radius * 0.2f, radius * 0.07f), tint.copy(alpha = 0.55f))
    }
    drawCircle(tint.copy(alpha = if (ignited) 0.55f else 0.22f), radius * 0.78f, center, style = Stroke(width = 1.dp.toPx()))
}

// ---- trial progress as a small constellation -------------------------------------------------------------------

private fun constellationPoints(plan: TrialSkyPlan, w: Float, h: Float): List<Offset> {
    val n = plan.total
    if (n <= 1) return listOf(Offset(w / 2f, h / 2f))
    return List(n) { i ->
        val t = i / (n - 1).toFloat()
        val x = w * (0.06f + 0.88f * t)
        val y = when (plan.shape) {
            TrialShape.DAYS -> h * (if (i % 2 == 0) 0.68f else 0.32f)
            TrialShape.ARC -> h * (0.85f - 0.70f * sin(PI * t).toFloat())
            TrialShape.STREAK -> h * (0.5f + 0.18f * sin(i * 1.7f))
            TrialShape.PEAK -> h * 0.5f
        }
        Offset(x, y)
    }
}

/**
 * The chosen trial as a constellation that fills up: one star per day, an arc for totals and distance, one star that
 * brightens for a single great day, a streak of light for a continuous run.
 */
@Composable
internal fun TrialConstellation(plan: TrialSkyPlan, tint: Color, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(64.dp)) {
        val d = 1.dp.toPx()
        val pts = constellationPoints(plan, size.width, size.height)
        for (i in 1 until pts.size) {
            val lit = i < plan.lit
            drawLine(
                if (lit) tint.copy(alpha = 0.9f) else Sky.Muted.copy(alpha = 0.22f),
                pts[i - 1],
                pts[i],
                strokeWidth = (if (lit) 1.6f else 1f) * d,
            )
        }
        val base = if (plan.shape == TrialShape.PEAK) 11f * d else 7f * d
        for (i in pts.indices) {
            val p = pts[i]
            when {
                i < plan.lit -> drawGlint(p, base, tint)
                i == plan.lit && plan.partial > 0f ->
                    drawGlint(p, base * (0.4f + 0.5f * plan.partial), tint, alpha = 0.4f + 0.5f * plan.partial)
                else -> drawCircle(Sky.Muted.copy(alpha = 0.5f), 2.5f * d, p, style = Stroke(width = 1f * d))
            }
        }
    }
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

/** Three shard stars lead to a lantern spark that forges a Mender; Menders are the small flames on the right (the heading counts them all). */
@Composable
internal fun ShardStars(shards: Int, menders: Int, modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(40.dp)) {
        val d = 1.dp.toPx()
        val cy = size.height / 2f
        val need = MenderRules.SHARDS_PER_MENDER
        val first = 20f * d
        val step = 34f * d
        for (i in 0 until need) {
            val x = first + i * step
            if (i > 0) drawLine(Sky.DustLine.copy(alpha = 0.5f), Offset(x - step, cy), Offset(x, cy), strokeWidth = 1f * d)
            if (i < shards) drawGlint(Offset(x, cy), 8f * d, Sky.Dust) else drawPath(sparklePath(x, cy, 8f * d, 2.6f * d), Sky.Muted.copy(alpha = 0.5f), style = Stroke(width = 1f * d))
        }
        val spark = Offset(first + need * step, cy)
        var x = first + (need - 1) * step + 10f * d
        while (x < spark.x - 8f * d) {
            drawCircle(Sky.DustLine.copy(alpha = 0.6f), 1f * d, Offset(x, cy))
            x += 6f * d
        }
        drawGlint(spark, 5f * d, Sky.Fire, alpha = if (shards >= need) 1f else 0.45f)
        val fw = 20f * d
        val fh = 26f * d
        // Menders have no limit: up to four small flames are drawn (two empty ones when you hold none), the number is in the heading.
        val slots = maxOf(2, minOf(menders, 4))
        for (i in 0 until slots) {
            val left = size.width - (slots - i) * (fw + 12f * d)
            val path = FlameShapes.silhouetteIn(left, cy - fh / 2f, fw, fh)
            if (i < menders) drawPath(path, Sky.Dust) else drawPath(path, Sky.Muted.copy(alpha = 0.5f), style = Stroke(width = 1.2f * d))
        }
    }
}
