@file:OptIn(ExperimentalFoundationApi::class)

package com.ashstride.app.ui.shrine

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.ashstride.app.domain.Challenge
import com.ashstride.app.domain.ShrineSky
import com.ashstride.app.domain.TrialShape
import com.ashstride.app.domain.TrialSkyPlan
import com.ashstride.app.ui.components.Chevron
import com.ashstride.app.ui.components.rimColor
import com.ashstride.app.ui.theme.Accent
import com.ashstride.app.ui.theme.Sky
import com.ashstride.app.ui.theme.Ui
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

private val Eyepiece = 252.dp
private val LensBox = 304.dp

/**
 * The eyepiece of the telescope. In it stands the constellation of one vigil; a swipe or the arrows turn to the next one. The arc
 * on the rim is how far this week has already brought you. Once a vigil is chosen it is the only one, and its stars light up one
 * after another as you walk.
 */
@Composable
internal fun Lens(vigils: List<Challenge>, state: PagerState, chosen: Boolean, plan: (Challenge) -> TrialSkyPlan, fraction: Float, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val tint = rimColor(vigils[state.currentPage.coerceIn(vigils.indices)].rim)
    val arc by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(700, easing = FastOutSlowInEasing), label = "arc")
    Box(modifier.fillMaxWidth().height(LensBox), contentAlignment = Alignment.Center) {
        HorizontalPager(state, Modifier.size(Eyepiece).clip(CircleShape), userScrollEnabled = vigils.size > 1) { i ->
            SkyInLens(vigils[i], plan(vigils[i]), chosen)
        }
        Canvas(Modifier.size(LensBox)) { drawRim(Eyepiece.toPx() / 2f, tint, arc) }
        if (vigils.size > 1) {
            Arrow(left = true, enabled = state.currentPage > 0, Modifier.align(Alignment.CenterStart).offset(x = (-14).dp)) {
                scope.launch { state.animateScrollToPage(state.currentPage - 1) }
            }
            Arrow(left = false, enabled = state.currentPage < vigils.lastIndex, Modifier.align(Alignment.CenterEnd).offset(x = 14.dp)) {
                scope.launch { state.animateScrollToPage(state.currentPage + 1) }
            }
        }
    }
}

@Composable
private fun Arrow(left: Boolean, enabled: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier.size(48.dp).clip(CircleShape).clickable(enabled = enabled, role = Role.Button, onClickLabel = if (left) "Previous vigil" else "Next vigil", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Chevron(if (enabled) Ui.Text else Ui.Text3.copy(alpha = 0.35f), left = left, modifier = Modifier.size(20.dp))
    }
}

/** The edge of the eyepiece, its scale of ticks and the arc of progress, which starts at the top. */
private fun DrawScope.drawRim(r: Float, tint: Color, progress: Float) {
    val d = 1.dp.toPx()
    drawCircle(Ui.Text.copy(alpha = 0.45f), r, center, style = Stroke(1.2f * d))
    for (i in 0 until 72) {
        val a = Math.toRadians(i * 5.0)
        val long = i % 18 == 0
        val out = Offset(sin(a).toFloat(), -cos(a).toFloat())
        drawLine(Ui.Text.copy(alpha = if (long) 0.5f else 0.24f), center + out * (r + 5f * d), center + out * (r + (if (long) 13f else 9f) * d), strokeWidth = d)
    }
    if (progress > 0f) {
        val ra = r + 20f * d
        drawArc(tint, -90f, 360f * progress, false, Offset(center.x - ra, center.y - ra), Size(2f * ra, 2f * ra), style = Stroke(2.6f * d, cap = StrokeCap.Round))
    }
}

@Composable
private fun SkyInLens(vigil: Challenge, plan: TrialSkyPlan, chosen: Boolean) {
    val figure = remember(vigil) { ShrineSky.figure(vigil) }
    val lines = remember(vigil) { ShrineSky.lines(vigil) }
    val chief = ShrineSky.chief(vigil)
    // Every vigil has a patch of sky of its own, which stays the same from one look to the next.
    val dust = remember(vigil.id) {
        val rnd = java.util.Random(vigil.id.hashCode().toLong())
        List(46) { Triple(rnd.nextFloat() * 2f - 1f, rnd.nextFloat() * 2f - 1f, rnd.nextFloat()) }
    }
    val tint = rimColor(vigil.rim)
    Canvas(Modifier.fillMaxSize()) {
        val d = 1.dp.toPx()
        val r = size.minDimension / 2f
        drawRect(
            Brush.radialGradient(
                0f to Accent.tint(Color(0xFF1C2A66), 0.30f), 0.62f to Accent.tint(Color(0xFF101A44), 0.24f), 1f to Color(0xFF05060E),
                center = center, radius = r,
            ),
        )
        for ((x, y, b) in dust) drawCircle(Color.White.copy(alpha = 0.18f + 0.45f * b), (0.5f + 0.6f * b) * d, center + Offset(x, y) * r)

        val at = figure.map { (x, y) -> center + Offset(x, y) * r }
        // Before the choice the whole figure shines. Afterwards every star waits for the walking that lights it.
        val done = plan.lit >= plan.total
        fun light(i: Int): Float = when {
            !chosen || done -> 1f
            plan.shape == TrialShape.PEAK -> if (i == chief) 0.25f + 0.6f * plan.partial else 0f
            i < plan.lit -> 1f
            i == plan.lit -> plan.partial * 0.8f
            else -> 0f
        }
        for ((a, b) in lines) {
            val on = minOf(light(a), light(b)) >= 1f
            drawLine(if (on) tint.copy(alpha = 0.65f) else Sky.Silver.copy(alpha = 0.22f), at[a], at[b], strokeWidth = (if (on) 1.4f else 1f) * d)
        }
        for (i in at.indices) {
            val l = light(i)
            val k = if (i == chief) 1.5f else 1f
            drawCircle(Sky.Silver.copy(alpha = 0.45f), 2.6f * k * d, at[i])
            if (l > 0f) {
                drawCircle(tint.copy(alpha = 0.24f * l), 8f * k * d, at[i])
                drawCircle(androidx.compose.ui.graphics.lerp(tint, Color.White, 0.55f).copy(alpha = l), 3.8f * k * d, at[i])
            }
        }
    }
}
