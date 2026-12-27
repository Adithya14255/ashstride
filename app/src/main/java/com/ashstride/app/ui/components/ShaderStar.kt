package com.ashstride.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.ashstride.app.domain.FlameEngine
import com.ashstride.app.domain.FlameInfo
import com.ashstride.app.ui.theme.Ui
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin

/** What makes one black hole different from the next: how we look at it, how big its shadow is and the colours of its disk. */
private class HoleLook(
    val inc: Float, val tilt: Float, val shadow: Float, val out: Float, val beam: Float, val sharp: Float,
    val hot: Long, val mid: Long, val deep: Long,
    /** The disk is a set of separate broken hoops instead of one sheet of gas. */
    val hoops: Boolean = false,
)

private val HOLES = listOf(
    HoleLook(0.88f, 0.14f, 0.17f, 7.4f, 0.45f, 1.3f, 0xFFF0E0, 0x9A6BFF, 0x3A1A90), // Collapse
    HoleLook(0.62f, 0.14f, 0.215f, 7.6f, 0.35f, 1.0f, 0xF0FFFF, 0x2FD8C4, 0x0A5A78, hoops = true), // V723 Mon
    HoleLook(0.95f, 0.10f, 0.27f, 6.4f, 0.7f, 1.2f, 0xFFF0D0, 0xFF7A24, 0xB02A08), // Sagittarius A*
    HoleLook(0.36f, -0.26f, 0.215f, 6.6f, 1.1f, 1.4f, 0xFFFFFF, 0x5AA0FF, 0x1A3AB8), // M87*
    HoleLook(0.215f, 0.14f, 0.235f, 8.6f, 0.55f, 1.5f, 0xFFF5FF, 0xB070FF, 0x4A18C0), // TON 618
)

/** The colour each star gives the steps ring. */
private val RING_TINTS = longArrayOf(
    0xF0A060, 0xE06050, 0xFF6030, 0xFFC040, 0x50A0FF, 0xFF6A30, 0xE070FF, 0xB0D0FF, 0x50C0FF, 0xA078FF, 0x40E0D0, 0xFF8A34, 0x70B0FF, 0xB070FF,
)

private fun ShaderPaint.setColor(name: String, rgb: Long) {
    fun part(shift: Int) = (((rgb shr shift) and 255L) / 255f).pow(1.6f)
    set(name, part(16), part(8), part(0))
}

/** Seconds since this first appeared, for the shaders. Stands still when animations are switched off in the system settings. */
@Composable
fun rememberShaderTime(everyFrame: Boolean = true): State<Float> {
    val time = remember { mutableFloatStateOf(3f) }
    val still = rememberReduceMotion()
    LaunchedEffect(still, everyFrame) {
        if (still) return@LaunchedEffect
        val from = time.floatValue
        var start = -1L
        var frame = 0
        while (true) withInfiniteAnimationFrameNanos { now ->
            if (start < 0L) start = now
            // Small stars move at half the frame rate: nobody can tell, and a list of them costs half as much.
            if (everyFrame || frame++ % 2 == 0) time.floatValue = from + (now - start) / 1e9f
        }
    }
    return time
}

@Composable
fun rememberStarShader(star: Int): ShaderPaint? = remember(star) { ShaderPaint.compile(StarShaders.star(star)) }

/**
 * How finely the big black holes are drawn, 1 being every pixel of the screen. They trace light round the hole, so a slow phone
 * may not keep up: then the drawing steps down, and stays there until the app starts again.
 */
private object HoleDetail {
    private val steps = floatArrayOf(1f, 0.82f, 0.66f)
    private var step by mutableIntStateOf(0)
    val scale: Float get() = steps[step]
    val canDrop: Boolean get() = step < steps.size - 1
    fun drop() { if (canDrop) step++ }
}

/** Watches the frames while a big black hole is on screen and drops its detail when most of them come late. */
@Composable
private fun WatchHoleSpeed(detail: Float) {
    val still = rememberReduceMotion()
    LaunchedEffect(detail, still) {
        if (still) return@LaunchedEffect
        var settle = 60 // the first second belongs to the screen opening
        while (HoleDetail.canDrop) {
            var last = -1L
            var late = 0
            for (i in 0 until settle + 90) withInfiniteAnimationFrameNanos { now ->
                if (i > settle && now - last > 24_000_000L) late++
                last = now
            }
            settle = 0
            if (late > 60) HoleDetail.drop()
        }
    }
}

/** The star drawn by [shader]. */
@Composable
fun ShaderStar(shader: ShaderPaint, info: FlameInfo, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight)
        val time = rememberShaderTime(everyFrame = side >= 160.dp)
        val bigHole = info.star >= FlameEngine.FIRST_FORM && side >= 160.dp
        val scale = if (bigHole) HoleDetail.scale else 1f
        if (bigHole) WatchHoleSpeed(scale)
        Canvas(
            Modifier
                .requiredSize(side * scale)
                .graphicsLayer {
                    scaleX = 1f / scale
                    scaleY = 1f / scale
                    if (scale < 1f) compositingStrategy = CompositingStrategy.Offscreen
                },
        ) {
            drawShaderStar(shader, info, time.value)
        }
        if (info.hasMendSeam) Canvas(Modifier.requiredSize(side)) { drawMendSeam() }
    }
}

/** Draws the star of [info] with its program [shader] over the whole drawing area. */
fun DrawScope.drawShaderStar(shader: ShaderPaint, info: FlameInfo, seconds: Float) {
    shader.set("uSize", size.width, size.height)
    shader.set("uTime", seconds)
    shader.set("uFlaw", if (info.pure) 1f else 0f)
    shader.set("uHeat", FlameEngine.heatFor(info.total, info.star))
    HOLES.getOrNull(info.star - FlameEngine.FIRST_FORM)?.let { h ->
        shader.set("uInc", h.inc)
        shader.set("uTilt", h.tilt)
        shader.set("uShadow", h.shadow)
        shader.set("uOut", h.out)
        shader.set("uBeam", h.beam)
        shader.set("uSharp", h.sharp)
        shader.set("uArcs", if (h.hoops) 1f else 0f)
        shader.setColor("uHot", h.hot)
        shader.setColor("uMid", h.mid)
        shader.setColor("uDeep", h.deep)
    }
    drawRect(shader.brush())
}

/** The gold thread round a star that was mended. */
fun DrawScope.drawMendSeam() {
    val r = size.minDimension * 0.46f
    drawCircle(Ui.Gold.copy(alpha = 0.20f), r, center, style = Stroke(size.minDimension * 0.012f))
    val stitch = size.minDimension * 0.034f
    drawCircle(Ui.Gold.copy(alpha = 0.85f), r, center, style = Stroke(size.minDimension * 0.006f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(stitch, stitch * 0.6f))))
}

/** The two programs of the steps ring, compiled once. */
class RingShaders private constructor(internal val ring: ShaderPaint, internal val comet: ShaderPaint) {
    companion object {
        fun compile(): RingShaders? {
            val ring = ShaderPaint.compile(StarShaders.ring()) ?: return null
            val comet = ShaderPaint.compile(StarShaders.comet()) ?: return null
            return RingShaders(ring, comet)
        }
    }
}

/**
 * One half of the steps ring: the far half goes behind the star and the near half ([front]) in front of it.
 * [fraction] is today's steps over the goal and [goalFlash] runs 0 to 1 once when the goal is met.
 */
@Composable
fun ShaderRing(shaders: RingShaders, star: Int, fraction: Float, goalFlash: Float, front: Boolean, time: State<Float>, modifier: Modifier = Modifier) {
    // Wider than the box it stands in, right to the edges of the screen, so its glow is never cut off.
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) { Canvas(Modifier.requiredSize(maxWidth + 40.dp, maxHeight)) {
        val ton = star == FlameEngine.STAR_COUNT - 1
        // The ring lies in the same plane as the disk of a black hole: the same lean and the same flatness.
        val hole = HOLES.getOrNull(star - FlameEngine.FIRST_FORM)
        val flat = if (hole != null) minOf(0.42f, sin(hole.inc)) else 0.34f
        val lean = if (hole != null) -hole.tilt else Math.toRadians(DISK_TILT_DEG.toDouble()).toFloat()
        val rx = minOf(size.width / 2f - 26.dp.toPx(), 172.dp.toPx())
        val laps = floor(fraction)
        val head = if (fraction > 1f) fraction - laps else fraction
        for (paint in listOf(shaders.ring, shaders.comet)) {
            paint.set("uSize", size.width, size.height)
            paint.set("uTime", time.value)
            paint.set("uFlaw", 0f)
            paint.set("uHeat", 0.6f)
            paint.set("uRing", rx, rx * flat, lean)
            paint.set("uWalk", head, if (fraction > 1f) laps else 0f)
            paint.set("uFront", if (front) 1f else 0f)
            paint.set("uGoal", goalFlash)
            paint.set("uTon", if (ton) 1f else 0f)
            paint.setColor("uTint", RING_TINTS[star.coerceIn(0, RING_TINTS.size - 1)])
        }
        drawRect(shaders.ring.brush())
        drawRect(shaders.comet.brush(), blendMode = BlendMode.Plus)
    } }
}
