package com.ashstride.app.ui

import com.ashstride.app.ui.components.Glow
import com.ashstride.app.ui.theme.Accent
import com.ashstride.app.ui.components.starPalette
import androidx.compose.ui.graphics.lerp
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.ashstride.app.ui.components.GlyphLine
import com.ashstride.app.ui.components.StarfieldBackground
import com.ashstride.app.ui.components.cometPath
import com.ashstride.app.ui.components.drawAstride
import com.ashstride.app.ui.components.settle
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.theme.AppFonts
import com.ashstride.app.ui.theme.Ui
import kotlin.math.PI
import kotlin.math.sin

/** True while the opening still hides the app: whatever plays once when a page appears waits for it. */
val LocalCurtain = compositionLocalOf { false }

/** Seconds: when the glint leaves the eclipse, when the curtain begins to lift, and when it is gone. */
private const val LEAVE = 0.70f
private const val LIFT = 2.25f
private const val GONE = 2.75f

/** How much faster the name is written here than on a page. */
private const val PACE = 1.45f

/**
 * The opening: the eclipse of the app's icon stands where the system has just shown it, light runs round it, and its glint
 * flies off as the comet that becomes the bar of the A in "Astride". Then the app comes through. A tap goes straight on.
 *
 * The eclipse has the colour of [star]. It starts in that of [before], the star the system's picture was made for, and turns to the
 * other one if they differ (null: the violet of the icon).
 */
@Composable
fun Opening(before: Int?, star: Int?, onLift: () -> Unit, onDone: () -> Unit) {
    var t by remember { mutableFloatStateOf(0f) }
    var skipped by remember { mutableStateOf(false) }
    val lift by rememberUpdatedState(onLift)
    val done by rememberUpdatedState(onDone)
    LaunchedEffect(Unit) {
        var last = -1L
        var lifted = false
        while (t < GONE) withFrameNanos { now ->
            // Starting the app makes some frames late; the film waits for them instead of jumping ahead.
            if (last >= 0L) t += ((now - last) / 1e9f).coerceAtMost(0.034f)
            last = now
            if (skipped && t < LIFT) t = LIFT
            if (t >= LIFT && !lifted) { lifted = true; lift() }
        }
        done()
    }
    val context = LocalContext.current
    val from = remember { eclipseTones(before) }
    val to = remember(star) { eclipseTones(star) }
    val turn by animateFloatAsState(if (star == before) 0f else 1f, tween(700), label = "tones")
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = 1f - settle((t - LIFT) / (GONE - LIFT)) }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { skipped = true }
            .clearAndSetSemantics { contentDescription = "Astride" },
    ) {
        StarfieldBackground(Modifier.fillMaxSize())
        var width by remember { mutableFloatStateOf(0f) }
        val px = width / 4.9f
        val line = remember(px) { if (px > 0f) GlyphLine.of("Astride", AppFonts.display(context), px) else null }
        val most = with(LocalDensity.current) { 520.dp.toPx() }
        Canvas(Modifier.fillMaxSize().onSizeChanged { width = it.width.toFloat().coerceAtMost(most) }) { drawOpening(t, line, px, from, to, turn) }
    }
}

/** The colours of the eclipse: the ones of [star], or those of the app's icon. */
private fun eclipseTones(star: Int?): Accent.Tones =
    if (star == null) Accent.Tones(Color(0xFF8A4DFF), Color(0xFFC79BFF), Color(0xFF5A2FD6), Color(0xFF1B0F38)) else Accent.tones(starPalette(star).base)

/** One moment of the opening. */
private fun DrawScope.drawOpening(t: Float, line: GlyphLine?, px: Float, from: Accent.Tones, to: Accent.Tones, turn: Float) {
    // The colour behind the icon of the system, gone as the stars come out.
    drawRect(Ui.BgBottom, alpha = 1f - settle(t / 0.6f))
    val rise = 104.dp.toPx() * ease((t - LEAVE + 0.1f) / 0.9f)
    val unit = 288.dp.toPx() / 108f
    val c = Offset(size.width / 2f, size.height / 2f - rise)
    val glint = c + Offset(-17.5f, -17.55f) * (0.9f * unit)
    val left = settle((t - LEAVE) / 0.35f)
    drawEclipse(c, unit, t, left, lerp(from.mid, to.mid, turn), lerp(from.hot, to.hot, turn), lerp(from.deep, to.deep, turn))
    if (line == null) return
    val k = px / 2048f
    val origin = Offset((size.width - line.width) / 2f, size.height / 2f + px * 0.62f)
    // Where the glint is, seen from the name: units of the font, y upwards.
    val from = Offset((glint.x - origin.x) / k, (origin.y - glint.y) / k)
    val bar = cometPath(0.40f)
    val before = cometPath(0.38f)
    // It swings out to the left and comes in along the line of the bar.
    val out = Offset(from.x - 1900f, from.y + 250f)
    val lead = bar + (before - bar) * 42f
    val path = { u: Float -> if (u >= 0.55f) cometPath(0.40f + 0.60f * (u - 0.55f) / 0.45f) else cubic(from, out, lead, bar, u / 0.55f) }
    translate(origin.x, origin.y) { drawAstride(line, px, (t - LEAVE) * PACE, rest = 0.55f, path = path) }
}

private fun ease(v: Float): Float = v.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }

private fun cubic(a: Offset, b: Offset, c: Offset, d: Offset, u: Float): Offset {
    val v = 1f - u
    return a * (v * v * v) + b * (3f * v * v * u) + c * (3f * v * u * u) + d * (u * u * u)
}

/** The eclipse of the icon round [c], [unit] pixels to a unit of the icon. [left]: how far its glint has gone, 0..1. */
private fun DrawScope.drawEclipse(c: Offset, unit: Float, t: Float, left: Float, mid: Color, hot: Color, deep: Color) {
    val r = 27f * 0.9f * unit
    val breath = 1f + 0.10f * settle(t / 0.7f) + 0.02f * sin(t * 3f)
    val halo = 37f * 0.9f * unit * breath
    drawCircle(Glow.radial(0f to mid.copy(alpha = 0.55f), 0.6f / breath to mid.copy(alpha = 0.55f), 1f to mid.copy(alpha = 0f), center = c, radius = halo), halo, c)
    val d = r / 27f
    drawCircle(
        Brush.linearGradient(0f to Color.White, 0.45f to hot, 1f to deep.copy(alpha = 0.25f), start = c + Offset(-23.2f, -30.9f) * d, end = c + Offset(23.2f, 30.9f) * d),
        r, c,
    )
    drawCircle(Color(0xFF05040A), 23f * d, c + Offset(2.6f, 1.2f) * d)
    // The light that runs once round the edge.
    val run = ease((t - 0.10f) / 0.75f)
    if (run > 0f && run < 1f) rotate(225f + 360f * run, c) {
        val w = 2.2f * d
        drawArc(
            Brush.sweepGradient(0f to Color.White.copy(alpha = 0f), 0.70f to Color.White.copy(alpha = 0f), 1f to Color.White, center = c), 250f, 110f, false,
            Offset(c.x - r + w / 2f, c.y - r + w / 2f), Size(2f * r - w, 2f * r - w), alpha = sin(run * PI.toFloat()), style = Stroke(w, cap = StrokeCap.Butt),
        )
    }
    val g = c + Offset(-17.5f, -18.5f) * d
    val swell = 13f * d * (1f + 0.55f * ease((t - 0.30f) / 0.35f)) * (1f - left)
    if (swell > 0f) {
        val shine = 0.60f * settle(t / 0.4f)
        drawCircle(Glow.radial(0f to Color.White.copy(alpha = shine), 0.35f to hot.copy(alpha = shine * 0.35f), 1f to mid.copy(alpha = 0f), center = g, radius = swell * 1.5f), swell * 1.5f, g)
        drawPath(sparklePath(g.x, g.y, swell, swell * 0.17f), Color.White)
    }
}
