package com.ashstride.app.ui.guide

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ashstride.app.domain.Constellations
import com.ashstride.app.domain.MenderRules
import com.ashstride.app.domain.WorldTier
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.celebrate.drawGathering
import com.ashstride.app.ui.celebrate.drawShock
import com.ashstride.app.ui.celebrate.drawSparks
import com.ashstride.app.ui.celebrate.easeInOut
import com.ashstride.app.ui.celebrate.easeOut
import com.ashstride.app.ui.components.Glow
import com.ashstride.app.ui.components.NewArt
import com.ashstride.app.ui.components.SerifNumber
import com.ashstride.app.ui.components.SmallLabel
import com.ashstride.app.ui.components.WorldView
import com.ashstride.app.ui.components.drawComet
import com.ashstride.app.ui.components.drawMeteors
import com.ashstride.app.ui.components.rememberArt
import com.ashstride.app.ui.theme.Sky
import com.ashstride.app.ui.welcome.Scene
import com.ashstride.app.ui.welcome.drawForging
import com.ashstride.app.ui.welcome.part
import com.ashstride.app.ui.welcome.rememberSceneClock
import com.ashstride.app.ui.world.PEARL
import com.ashstride.app.ui.world.drawBeast
import com.ashstride.app.ui.world.drawDustMark
import com.ashstride.app.ui.world.drawEgg
import kotlin.math.sin

/** Seconds of one round of a picture that plays again and again. With animations switched off it stands at [rest]. */
@Composable
private fun rememberRound(length: Float, rest: Float): () -> Float {
    val t = rememberSceneClock(true, rest)
    return { t.value % length }
}

private const val MEND = 7f
private const val BEFORE = 12
private const val AFTER = 9

/** Days on a thread with one dark gap. A golden star falls into it, and two short streaks are one long one. */
@Composable
internal fun MendScene() {
    val now = rememberRound(MEND, MEND - 0.5f)
    val joined by remember { derivedStateOf { now() > 3.1f } }
    val count by remember { derivedStateOf { if (now() < 3.1f) AFTER else (AFTER + (BEFORE + 1) * easeOut(part(now(), 3.1f, 4.3f))).toInt() } }
    Scene({
        Canvas(Modifier.fillMaxSize()) {
            val s = now()
            val days = 9
            val gap = 4
            fun spot(i: Int) = Offset(size.width * (0.07f + 0.86f * i / (days - 1)), size.height * (0.62f - 0.10f * sin(i * 0.9f)))
            val hit = part(s, 3.1f, 4.4f)
            for (i in 1 until days) {
                val near = i == gap || i == gap + 1
                val on = if (near) easeOut(part(s, 3.1f, 3.7f)) else 1f
                val a = spot(i - 1); val b = spot(i)
                drawLine(Sky.Muted.copy(alpha = 0.18f), a, b, 1.dp.toPx())
                if (on > 0f) drawLine((if (near) Sky.Dust else Sky.Fire).copy(alpha = 0.6f * on), a, b, 1.6.dp.toPx())
            }
            for (i in 0 until days) if (i != gap) drawGuideStar(spot(i), 15.dp.toPx(), Sky.Fire, 0.8f)
            val at = spot(gap)
            drawCircle(Sky.Muted.copy(alpha = 0.55f), 7.dp.toPx(), at, style = Stroke(1.2.dp.toPx()))
            val fall = easeInOut(part(s, 1.6f, 3.1f))
            if (s > 1.2f) {
                val from = Offset(size.width * 0.72f, size.height * 0.06f)
                val p = Offset(from.x + (at.x - from.x) * fall, from.y + (at.y - from.y) * fall * fall)
                drawGuideStar(p, 26.dp.toPx() * part(s, 1.2f, 1.6f), Sky.Dust, 1f)
            }
            if (hit > 0f && hit < 1f) { drawShock(at, size.minDimension * 0.42f, Sky.Dust, hit); drawSparks(at, size.minDimension * 0.5f, Sky.Dust, hit * 1300f, 22) }
        }
    }) {
        SerifNumber("$count days", 36.sp, textAlign = TextAlign.Center)
        SmallLabel(if (joined) "Mended: one long streak" else "One day missed", textAlign = TextAlign.Center)
    }
}

/** Three shards come together and are a Mender. */
@Composable
internal fun ShardScene() {
    val now = rememberRound(6f, 5f)
    val made by remember { derivedStateOf { now() > 2.7f } }
    Scene({ Canvas(Modifier.fillMaxSize()) { drawForging(now(), from = 0.4f, whole = 2.7f) } }) {
        SerifNumber(if (made) "One Mender" else "${MenderRules.SHARDS_PER_MENDER} shards", 36.sp, textAlign = TextAlign.Center)
        SmallLabel(if (made) "Ready to repair a day" else "Each is a third of it", textAlign = TextAlign.Center)
    }
}

/** Honor rises with four feats, each larger than the one before. */
@Composable
internal fun HonorScene() {
    val now = rememberRound(6.4f, 5.6f)
    val steps = listOf("20,000 steps in a day" to 10, "120,000 steps in a week" to 25, "400,000 steps in a month" to 60, "5,000,000 steps in a year" to 150)
    val here by remember { derivedStateOf { ((now() - 0.4f) / 1.2f).toInt().coerceIn(0, steps.size - 1) } }
    val tint = GuideTopic.HONOR.color
    Scene({
        Canvas(Modifier.fillMaxSize()) {
            val s = now()
            fun spot(i: Int) = Offset(size.width * (0.14f + 0.24f * i), size.height * (0.80f - 0.19f * i))
            for (i in steps.indices) {
                val x = part(s, 0.4f + 1.2f * i, 1.0f + 1.2f * i)
                if (i > 0) { drawLine(Sky.Muted.copy(alpha = 0.22f), spot(i - 1), spot(i), 1.dp.toPx()); drawLine(tint.copy(alpha = 0.7f), spot(i - 1), spot(i - 1) + (spot(i) - spot(i - 1)) * x, 1.6.dp.toPx()) }
                drawCircle(Sky.Muted.copy(alpha = 0.45f), 4.dp.toPx(), spot(i))
                if (x > 0f) drawGuideStar(spot(i), (17f + 6f * i).dp.toPx() * easeOut(x), tint, 1f)
                part(s, 0.7f + 1.2f * i, 1.7f + 1.2f * i).let { if (it > 0f && it < 1f) drawShock(spot(i), size.minDimension * (0.16f + 0.06f * i), tint, it) }
            }
        }
    }) {
        SerifNumber("+${steps[here].second} honor", 36.sp, textAlign = TextAlign.Center)
        SmallLabel(steps[here].first, textAlign = TextAlign.Center)
    }
}

/** A sky full of meteors with the great comet in it. */
@Composable
internal fun ShowerScene(modifier: Modifier) {
    val t = rememberSceneClock(true, 3f)
    Canvas(modifier.clearAndSetSemantics { }) {
        val s = t.value
        drawMeteors(s, 9)
        val x = (s % 9f) / 9f
        drawComet(Offset(size.width * 1.15f, size.height * 0.02f), Offset(size.width * -0.25f, size.height * 0.80f), x, sin(x * Math.PI.toFloat()), 0.7f)
    }
}

/** Steps leave grains of light, and the grains draw together into a world. */
@Composable
internal fun DustScene() {
    val now = rememberRound(6f, 4.6f)
    val full by remember { derivedStateOf { (easeInOut(part(now(), 0.3f, 3.6f)) * 10).toInt() } }
    Scene({
        Canvas(Modifier.fillMaxSize()) {
            val s = now()
            drawGathering(center, size.width * 0.52f, Sky.Dust, part(s, 0f, 2.4f))
            drawGathering(center, size.width * 0.52f, Color.White, part(s, 1.4f, 3.8f))
            val r = size.minDimension * (0.10f + 0.24f * easeInOut(part(s, 0.4f, 3.8f)))
            drawCircle(Glow.radial(listOf(Sky.Dust.copy(alpha = 0.35f), Color.Transparent), center, r * 1.7f), r * 1.7f)
            if (s < 4.2f) inset(size.width / 2f - r, size.height / 2f - r) { drawDustMark(s, 1f - part(s, 3.4f, 4.2f)) }
        }
        WorldView(WorldTier.DUST, Modifier.fillMaxSize().graphicsLayer { alpha = part(now(), 3.4f, 4.6f) * (1f - part(now(), 5.7f, 6f)) }, growth = { easeInOut(part(now(), 3.4f, 5f)) })
    }) {
        SerifNumber("${Fmt.n(full * 1_000L)} steps", 36.sp, textAlign = TextAlign.Center)
        SmallLabel("$full world dust", textAlign = TextAlign.Center)
    }
}

/** An egg grows warm, opens, and the beast is there. */
@Composable
internal fun EggScene() {
    val now = rememberRound(7f, 5.5f)
    val beast = Constellations.ALL.first()
    val art = rememberArt(NewArt.beast(beast.key), 480)
    val out by remember { derivedStateOf { now() > OPEN } }
    Scene({
        Canvas(Modifier.fillMaxSize()) {
            val s = now()
            val r = size.minDimension * 0.34f
            if (s < OPEN) {
                val x = part(s, 0.4f, OPEN - 0.2f)
                drawEgg(beast, center + Offset(x * x * 5.dp.toPx() * sin(s * 55f), 0f), r * easeOut(part(s, 0f, 0.4f)), x, s)
            } else {
                val x = part(s, OPEN, OPEN + 0.9f)
                drawBeast(art, center + Offset(0f, 3.dp.toPx() * sin(s)), size.minDimension * (0.5f + 0.45f * easeOut(x)), minOf(1f, x * 3f) * (1f - part(s, 6.6f, 7f)), 1.5f)
                if (x < 1f) { drawShock(center, size.minDimension * 0.6f, PEARL, x); drawSparks(center, size.minDimension * 0.7f, PEARL, x * 1300f, 30) }
            }
        }
    }) {
        SerifNumber(if (out) beast.name else "An egg", 36.sp, textAlign = TextAlign.Center)
        SmallLabel(if (out) "It can walk with you now" else "Your steps keep it warm", textAlign = TextAlign.Center)
    }
}

private const val OPEN = 3.6f
