package com.ashstride.app.ui.celebrate

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ashstride.app.domain.LevelCurve
import com.ashstride.app.domain.LevelInfo
import com.ashstride.app.ui.components.AshButton
import com.ashstride.app.ui.components.TierEmblem
import com.ashstride.app.ui.components.rememberShaderTime
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.components.tierColor
import com.ashstride.app.ui.theme.Sky
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlinx.coroutines.launch

// The hour marks of a new rank, in milliseconds.
private const val CRACK = 520f
private const val BREAK = 1250f
private const val JOIN = 2150f

/** How much room the pieces have to fly in, in medal widths. */
private const val ROOM = 2.6f
private const val TURN: Float = (2.0 * PI).toFloat()

/** The same colour with more of itself in it, for light that would turn grey over the dark sky. */
private fun vivid(c: Color): Color {
    val grey = (c.red + c.green + c.blue) / 3f
    fun up(v: Float) = (grey + (v - grey) * 1.9f).coerceIn(0f, 1f)
    // Dim yellow looks green, so gold light leans towards amber.
    val gold = c.red > c.blue && c.green > c.blue
    return Color(up(c.red), up(c.green) * (if (gold) 0.88f else 1f), up(c.blue) * (if (gold) 0.62f else 1f), c.alpha)
}

/** The last level before [level]'s rank began: what was on the medal that breaks. */
private fun rankBefore(level: LevelInfo): LevelInfo? =
    if (level.tier.firstLevel <= 1) null else LevelCurve.infoFor(LevelCurve.xpToReach(level.tier.firstLevel) - 1)

/**
 * A level or a rank gained. For a new rank the old medal cracks with light and breaks; its pieces swing round in the dark, change
 * their metal, and fall together as the new medal. The medal then turns once on its axis like the solid thing it is, and
 * light runs over it. An ordinary level goes straight to the turn. A tap skips to the end.
 */
@Composable
fun RankScene(c: Celebration.LevelUp, onDone: () -> Unit) {
    val old = remember(c) { if (c.tierChanged) rankBefore(c.level) else null }
    val beat = if (old != null) 2800f else 700f
    val end = beat + 3300f
    val stage = rememberStageClock(c, end, beat)
    val seconds = rememberShaderTime()
    val scope = rememberCoroutineScope()
    val accent = remember(c) { accentFor(c) }
    val before = if (old != null) tierColor(old.tier) else accent
    val light = lerp(accent, Color.White, 0.45f)
    val words = remember(c) { wordsFor(c) }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Sky.Zenith)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { scope.launch { stage.finish() } },
    ) {
        val prize = minOf(maxWidth * 0.68f, maxHeight * 0.36f, 320.dp)
        val middle = maxHeight * 0.34f
        Canvas(Modifier.fillMaxSize()) {
            val at = Offset(size.width / 2f, middle.toPx())
            val reach = maxOf(size.width, size.height) * 0.62f
            val lit = easeOut(stage.part(beat - 60f, beat + 700f))
            // The glow behind changes from the old rank's colour to the new one as the pieces change.
            val turn = if (old != null) stage.part(BREAK, JOIN) else 1f
            val tone = lerp(vivid(before), vivid(accent), turn)
            val calm = if (old != null) 0.16f * stage.part(0f, 400f) else 0.10f
            drawRect(Brush.radialGradient(listOf(tone.copy(alpha = calm + 0.22f * lit), tone.copy(alpha = 0.03f + 0.07f * lit), Color.Transparent), at, reach * 1.1f))
            drawRays(at, reach * 0.95f, vivid(light), lit * 0.8f, seconds.value)
            drawEmbers(size, light, lit, seconds.value)
            if (old == null) drawGathering(at, reach, light, stage.part(0f, beat))
            drawSparks(at, reach * 0.8f, light, stage.now - beat, 84)
            if (old != null) drawSparks(at, reach * 0.45f, lerp(before, Color.White, 0.5f), stage.now - BREAK, 40)
        }
        if (old != null) {
            BrokenMedal(old, c.level, stage, beat, lerp(before, Color.White, 0.6f), light, prize, Modifier.align(Alignment.TopCenter).offset(y = middle - prize / 2))
        }
        // The finished medal.
        Box(Modifier.align(Alignment.TopCenter).offset(y = middle - prize / 2).requiredSize(prize), contentAlignment = Alignment.Center) {
            Box(
                Modifier
                    .requiredSize(prize * 1.2f)
                    .graphicsLayer {
                        alpha = if (stage.now < beat) 0f else 1f
                        val s = if (old != null) 1f + 0.12f * sin(PI.toFloat() * stage.part(beat, beat + 520f)) else easeBack(stage.part(beat, beat + 560f))
                        scaleX = s
                        scaleY = s
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .solidTurn(vivid(accent)) {
                        // One full turn, slowing down, then a slow sway that shows its thickness.
                        val spin = 360f * (1f - easeOut(stage.part(beat + 80f, beat + 2100f)))
                        val sway = easeInOut(stage.part(beat + 1900f, beat + 2900f)) * 11f * sin((seconds.value - 3f) * 0.9f)
                        spin + sway
                    }
                    .sweep { stage.part(beat + 1500f, beat + 2350f) }
                    .sweep { ((seconds.value - 3f) % 5.2f) / 1.1f * (if (stage.now > beat + 3000f) 1f else 0f) },
                contentAlignment = Alignment.Center,
            ) { TierEmblem(c.level, emblemSize = prize, bare = true) }
        }
        Canvas(Modifier.fillMaxSize()) {
            val at = Offset(size.width / 2f, middle.toPx())
            drawShock(at, size.height * 0.46f, light, stage.part(beat, beat + 1200f))
        }
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = middle + prize / 2 + 26.dp, bottom = exitRoom())
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StageText(words, light, stage, beat + 650f)
        }
        AshButton(
            "Continue",
            onClick = onDone,
            color = accent,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(bottom = EXIT_LIFT)
                .rise(stage, beat + 1700f),
        )
    }
}

/** One piece of the medal: its outline and its middle, in medal widths from the centre. */
private class Piece(val corners: List<Offset>, val index: Int) {
    val heart = Offset(corners.map { it.x }.average().toFloat(), corners.map { it.y }.average().toFloat())
    fun path(at: Offset, side: Float) = Path().apply {
        corners.forEachIndexed { i, p -> if (i == 0) moveTo(at.x + p.x * side, at.y + p.y * side) else lineTo(at.x + p.x * side, at.y + p.y * side) }
        close()
    }
}

/** A plate broken from its middle: a heart of three, a ring of seven and a rim of ten, none of them alike. */
private val PIECES: List<Piece> = run {
    val cuts = listOf(3, 7, 10)
    val out = mutableListOf<Piece>()
    for (ring in cuts.indices) {
        val n = cuts[ring]
        val angles = List(n) { TURN * (it + 0.42f * (chance(it, 70 + ring) - 0.5f)) / n + ring * 0.4f }
        for (i in 0 until n) {
            val a = angles[i]
            val b = if (i == n - 1) angles[0] + TURN else angles[i + 1]
            fun edge(q: Int) = List(EDGE_STEPS + 1) { s -> crackAt(q, a + (b - a) * s / EDGE_STEPS) }
            out += Piece(edge(ring + 1) + (if (ring == 0) listOf(Offset.Zero) else edge(ring).reversed()), out.size)
        }
    }
    out
}

private const val EDGE_STEPS = 6

/** The round cracks, at angle [a]: they waver, but always the same way, so the pieces on both sides of one fit together. */
private fun crackAt(ring: Int, a: Float): Offset {
    val r = when (ring) {
        1 -> 0.15f
        2 -> 0.31f
        else -> 0.75f
    } * (1f + 0.13f * sin(a * 5f + ring * 2f) + 0.07f * sin(a * 11f + ring))
    return Offset(r * cos(a), r * sin(a))
}

/** Where a piece is at one moment: its place in medal widths from the centre, how it is turned, and how near it is. */
private class Pose(val at: Offset, val roll: Float, val tumble: Float, val near: Float)

private fun poseOf(p: Piece, now: Float, beat: Float): Pose {
    val i = p.index
    val out = easeOut(((now - BREAK) / 620f).coerceIn(0f, 1f))
    // They fall back one after another, the heart first and the rim last.
    val start = JOIN - 260f + 330f * i / PIECES.size
    val back = ((now - start) / (beat - 40f - start)).coerceIn(0f, 1f)
    val home = back * back * (2.6f * back - 1.6f * back * back)
    val away = out * (1f - home.coerceIn(0f, 1f))
    val d0 = hypot(p.heart.x, p.heart.y)
    // Thrown outwards, then carried once round on a flat ring that leans, like the ring round the star.
    val round = TURN * easeInOut(((now - BREAK) / (beat - BREAK)).coerceIn(0f, 1f))
    val a = atan2(p.heart.y, p.heart.x) + round
    // The burst throws them wide for a moment; the ring they settle on fits a narrow phone.
    val burst = 0.20f * sin(PI.toFloat() * ((now - BREAK) / 560f).coerceIn(0f, 1f))
    val d = d0 + away * (0.34f + 0.26f * chance(i, 51) - d0) + burst
    val flat = 1f - 0.42f * away
    return Pose(
        Offset(d * cos(a), d * sin(a) * flat),
        Math.toDegrees(round.toDouble()).toFloat() + away * 160f * (chance(i, 52) - 0.5f),
        away * TURN * (0.8f + 1.1f * chance(i, 53)) * (if (i % 2 == 0) 1f else -1f) + away * (now - BREAK) * 0.0022f,
        1f + 0.34f * away * sin(a),
    )
}

/**
 * The old medal cracking and flying apart, and its pieces turning into the new one. Both medals are cut into the same pieces and
 * move together, so one can melt into the other in the air.
 */
@Composable
private fun BrokenMedal(old: LevelInfo, new: LevelInfo, stage: StageClock, beat: Float, glow: Color, light: Color, prize: Dp, modifier: Modifier) {
    Box(modifier.requiredSize(prize), contentAlignment = Alignment.Center) {
        // Trails of light behind the pieces.
        Canvas(Modifier.requiredSize(prize * ROOM)) {
            val side = prize.toPx()
            val t = stage.now
            if (t in BREAK..beat) {
                val fade = minOf(1f, (t - BREAK) / 200f) * minOf(1f, (beat - t) / 160f)
                val tone = lerp(vivid(glow), vivid(light), stage.part(BREAK, JOIN))
                for (p in PIECES) {
                    var ahead = poseOf(p, t, beat)
                    for (k in 1..12) {
                        val was = poseOf(p, (t - 20f * k).coerceAtLeast(BREAK), beat)
                        val left = 1f - k / 13f
                        val from = center + ahead.at * side
                        val to = center + was.at * side
                        drawLine(tone.copy(alpha = 0.16f * fade * left), from, to, (15f * left).dp.toPx(), StrokeCap.Butt, blendMode = BlendMode.Plus)
                        drawLine(tone.copy(alpha = 0.60f * fade * left), from, to, (4.4f * left).dp.toPx(), StrokeCap.Butt, blendMode = BlendMode.Plus)
                        drawLine(Color.White.copy(alpha = 0.70f * fade * left * left), from, to, (1.5f * left).dp.toPx(), StrokeCap.Butt, blendMode = BlendMode.Plus)
                        ahead = was
                    }
                }
            }
        }
        for (isNew in listOf(false, true)) {
            Box(
                Modifier
                    .requiredSize(prize * ROOM)
                    .graphicsLayer {
                        val change = easeInOut(stage.part(BREAK + 260f, JOIN))
                        alpha = when {
                            stage.now >= beat -> 0f
                            isNew -> change
                            else -> stage.part(0f, 380f) * (1f - stage.part(JOIN - 40f, JOIN + 120f))
                        }
                        compositingStrategy = CompositingStrategy.Offscreen
                    }
                    .drawWithContent {
                        if (stage.now >= beat || (isNew && stage.now < BREAK)) return@drawWithContent
                        drawPieces(prize.toPx(), stage, beat, if (isNew) light else glow)
                    },
                contentAlignment = Alignment.Center,
            ) { TierEmblem(if (isNew) new else old, emblemSize = prize, bare = true) }
        }
    }
}

private fun ContentDrawScope.drawPieces(side: Float, stage: StageClock, beat: Float, glow: Color) {
    val t = stage.now
    val crack = stage.part(CRACK, BREAK)
    if (t < BREAK) {
        // Whole still: it shakes harder and harder while light opens along the cracks.
        val shake = crack * crack * 0.016f * side
        withTransform({ translate(shake * sin(t * 0.11f), shake * cos(t * 0.137f)) }) {
            this@drawPieces.drawContent()
            if (crack > 0f) {
                for (p in PIECES) {
                    val near = ((crack * 1.5f) - hypot(p.heart.x, p.heart.y) * 1.1f).coerceIn(0f, 1f)
                    if (near <= 0f) continue
                    val line = p.path(center, side)
                    drawPath(line, glow.copy(alpha = 0.35f * near), style = Stroke(9.dp.toPx() * crack), blendMode = BlendMode.SrcAtop)
                    drawPath(line, Color.White.copy(alpha = near), style = Stroke((0.6f + 2.4f * crack).dp.toPx()), blendMode = BlendMode.SrcAtop)
                }
            }
            drawRect(Color.White.copy(alpha = 0.75f * easeIn(stage.part(BREAK - 200f, BREAK))), blendMode = BlendMode.SrcAtop)
        }
        return
    }
    val poses = PIECES.map { it to poseOf(it, t, beat) }.sortedBy { it.second.near }
    val hot = 1f - stage.part(BREAK, BREAK + 380f)
    val fuse = easeIn(stage.part(beat - 260f, beat))
    for ((p, pose) in poses) {
        val heart = center + p.heart * side
        val to = center + pose.at * side
        val turned = cos(pose.tumble)
        // A piece seen edge-on is thin but never quite gone.
        val thin = if (abs(turned) < 0.12f) (if (turned < 0f) -0.12f else 0.12f) else turned
        withTransform({
            translate(to.x - heart.x, to.y - heart.y)
            rotate(pose.roll, heart)
            scale(thin * pose.near, pose.near, heart)
        }) {
            val shape = p.path(center, side)
            clipPath(shape) {
                this@drawPieces.drawContent()
                // Metal catches the light as it tumbles, and is dark on its back.
                val flash = maxOf(0f, cos(pose.tumble * 2f - 0.9f)).let { it * it * it * it * it * it }
                val away = 1f - fuse
                if (turned < 0f) drawRect(Color.Black.copy(alpha = 0.55f * away), blendMode = BlendMode.SrcAtop)
                drawRect(Color.White.copy(alpha = (0.55f * flash * away * (1f - hot) + 0.8f * hot * hot + 0.85f * fuse).coerceIn(0f, 1f)), blendMode = BlendMode.SrcAtop)
            }
            drawPath(shape, glow.copy(alpha = 0.85f * (1f - fuse)), style = Stroke(1.3.dp.toPx() + 2.dp.toPx() * hot), blendMode = BlendMode.SrcAtop)
        }
    }
}

/**
 * Turns whatever is drawn about its upright axis as a solid with a real edge: the same outline is laid down in slices from back to
 * front, the ones behind darker, and the far side is plain struck metal with a star on it.
 */
private fun Modifier.solidTurn(metal: Color, degrees: () -> Float): Modifier = drawWithContent {
    val a = Math.toRadians(degrees().toDouble()).toFloat()
    val face = cos(a)
    val depth = size.width * 0.052f
    val lean = sin(a) * depth
    val front = face >= 0f
    val wide = maxOf(abs(face), 0.012f)
    val slices = 12
    fun slice(k: Float, content: DrawScope.() -> Unit) = withTransform({ translate(lean * (k - 0.5f) * (if (front) 1f else -1f)); scale(if (front) wide else -wide, 1f, center) }) { content() }
    if (abs(lean) > 0.6f) {
        for (i in 0 until slices) slice(i / slices.toFloat()) { this@drawWithContent.drawContent() }
        // The edge: the medal's own metal in shadow, with one bright line where it faces the light.
        drawRect(lerp(metal, Color.Black, 0.72f).copy(alpha = 0.66f), blendMode = BlendMode.SrcAtop)
        drawRect(
            Brush.horizontalGradient(listOf(metal.copy(alpha = 0.60f), Color.Transparent, metal.copy(alpha = 0.28f)), startX = size.width * (0.5f - 0.42f * wide) - depth, endX = size.width * (0.5f + 0.42f * wide) + depth),
            blendMode = BlendMode.SrcAtop,
        )
    }
    if (front) {
        slice(1f) { this@drawWithContent.drawContent() }
        // The face darkens as it turns from the light and flashes when it meets it.
        val dim = 0.38f * (1f - wide)
        if (dim > 0.02f) drawRect(Color.Black.copy(alpha = dim), blendMode = BlendMode.SrcAtop)
        val flash = maxOf(0f, cos(a - 0.60f)).let { val s = it * it * it * it; s * s * s } * (1f - minOf(1f, wide * 1.02f)) * 1.6f
        if (flash > 0.02f) {
            // It falls on the face only; the edge stays in shadow.
            val far = if (lean > 0f) -1f else 1f
            val rim = center.x + far * (size.width * 0.42f * wide - abs(lean) * 0.4f)
            val lit = Color.White.copy(alpha = minOf(0.42f, flash))
            drawRect(Brush.horizontalGradient(0f to Color.Transparent, 0.22f to lit.copy(alpha = lit.alpha * 0.25f), 0.7f to lit, 1f to lit.copy(alpha = lit.alpha * 0.6f), startX = rim, endX = center.x - far * size.width * 0.42f * wide), blendMode = BlendMode.SrcAtop)
        }
    } else {
        slice(1f) { this@drawWithContent.drawContent() }
        val shine = 0.5f + 0.5f * sin(a * 2f)
        val lit = lerp(metal, Color.White, 0.10f + 0.40f * shine)
        val shade = lerp(metal, Color.Black, 0.62f)
        // The cut faces still show through the shade; the middle is a struck disk that hides the front.
        drawRect(
            Brush.linearGradient(listOf(lit.copy(alpha = 0.40f), shade.copy(alpha = 0.55f), shade.copy(alpha = 0.72f)), Offset(center.x - size.width * 0.4f * wide, 0f), Offset(center.x + size.width * 0.4f * wide, size.height)),
            blendMode = BlendMode.SrcAtop,
        )
        slice(1f) {
            val disk = size.width * 0.235f
            val r = disk * 0.80f
            drawCircle(Brush.linearGradient(listOf(shade, lit), Offset(center.x + disk, center.y - disk), Offset(center.x - disk, center.y + disk)), disk * 1.06f, center, blendMode = BlendMode.SrcAtop)
            drawCircle(Brush.linearGradient(listOf(lerp(metal, Color.Black, 0.22f), shade), Offset(center.x + disk, center.y - disk), Offset(center.x - disk, center.y + disk)), disk, center, blendMode = BlendMode.SrcAtop)
            for (k in 0 until 24) {
                val u = TURN * k / 24f
                drawLine(shade.copy(alpha = 0.55f), Offset(center.x + disk * 0.30f * cos(u), center.y + disk * 0.30f * sin(u)), Offset(center.x + disk * 0.90f * cos(u), center.y + disk * 0.90f * sin(u)), size.width * 0.004f, blendMode = BlendMode.SrcAtop)
            }
            drawPath(sparklePath(center.x + r * 0.03f, center.y + r * 0.05f, r, r * 0.26f), Color.Black.copy(alpha = 0.45f), blendMode = BlendMode.SrcAtop)
            drawPath(sparklePath(center.x, center.y, r, r * 0.25f), Brush.linearGradient(listOf(lerp(metal, Color.White, 0.75f), lerp(metal, Color.Black, 0.12f)), Offset(center.x + r * 0.5f, center.y - r * 0.5f), Offset(center.x - r * 0.5f, center.y + r * 0.5f)), blendMode = BlendMode.SrcAtop)
        }
    }
}

/** A band of light that runs once across the metal while [x] goes from 0 to 1. */
private fun Modifier.sweep(x: () -> Float): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val u = x()
        if (u <= 0f || u >= 1f) return@drawWithContent
        val m = size.width * (-0.35f + 1.7f * easeInOut(u))
        for ((off, w, a) in listOf(Triple(0f, 0.13f, 0.72f), Triple(0.20f, 0.045f, 0.40f))) {
            val o = m - size.width * off
            val h = size.width * w
            drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = a), Color.Transparent), Offset(o - h, 0f), Offset(o + h, h * 0.9f)), blendMode = BlendMode.SrcAtop)
        }
    }
