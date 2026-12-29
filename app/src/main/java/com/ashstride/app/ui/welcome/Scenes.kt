package com.ashstride.app.ui.welcome

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ashstride.app.domain.Constellations
import com.ashstride.app.domain.FlameEngine
import com.ashstride.app.domain.LevelCurve
import com.ashstride.app.domain.Tier
import com.ashstride.app.domain.WorldTier
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.celebrate.drawGathering
import com.ashstride.app.ui.celebrate.drawRays
import com.ashstride.app.ui.celebrate.drawShock
import com.ashstride.app.ui.celebrate.drawSparks
import com.ashstride.app.ui.celebrate.easeInOut
import com.ashstride.app.ui.celebrate.easeOut
import com.ashstride.app.ui.components.NewArt
import com.ashstride.app.ui.components.RingShaders
import com.ashstride.app.ui.components.STAR_NAMES
import com.ashstride.app.ui.components.SerifNumber
import com.ashstride.app.ui.components.SmallLabel
import com.ashstride.app.ui.components.StarStills
import com.ashstride.app.ui.components.TierEmblem
import com.ashstride.app.ui.components.WorldView
import com.ashstride.app.ui.components.drawMeteors
import com.ashstride.app.ui.components.rememberArt
import com.ashstride.app.ui.components.rememberReduceMotion
import com.ashstride.app.ui.components.rememberStarShader
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.components.starPalette
import com.ashstride.app.ui.components.starPreviewInfo
import com.ashstride.app.ui.components.tierColor
import com.ashstride.app.ui.components.worldLight
import com.ashstride.app.ui.journey.PlacePicture
import com.ashstride.app.ui.theme.Sky
import com.ashstride.app.ui.theme.Ui
import com.ashstride.app.ui.widget.WidgetFacts
import com.ashstride.app.ui.widget.drawWidgetStar
import com.ashstride.app.ui.widget.drawWidgetStarPlain
import com.ashstride.app.ui.world.drawBeast
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Seconds since a page of the introduction came into view. It starts again on every visit; with animations switched off it stands at [end]. */
@Composable
internal fun rememberSceneClock(on: Boolean, end: Float): State<Float> {
    val still = rememberReduceMotion()
    val t = remember { mutableFloatStateOf(if (still) end else 0f) }
    LaunchedEffect(on) {
        if (still) return@LaunchedEffect
        if (!on) { t.floatValue = 0f; return@LaunchedEffect }
        var last = -1L
        while (true) withFrameNanos { now ->
            if (last >= 0L) t.floatValue += ((now - last) / 1e9f).coerceAtMost(0.05f)
            last = now
        }
    }
    return t
}

internal fun part(t: Float, from: Float, to: Float): Float = ((t - from) / (to - from)).coerceIn(0f, 1f)

/** A picture above and one or two lines that count along with it. The words of the page say the same, so screen readers skip all of this. */
@Composable
internal fun Scene(picture: @Composable () -> Unit, words: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().clearAndSetSemantics { }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { picture() }
        words()
    }
}

/** A star whose ring fills to the goal while the steps count up. */
@Composable
internal fun StepsScene(on: Boolean, goal: Int) {
    val t = rememberSceneClock(on, 9f)
    val star = rememberStarShader(SAMPLE_STAR)
    val ring = remember { RingShaders.compile() }
    val facts = remember(goal) { WidgetFacts(goal, goal, 1, starPreviewInfo(SAMPLE_STAR)) }
    val light = starPalette(SAMPLE_STAR).light
    fun full(s: Float) = easeInOut(part(s, 0.5f, 3.7f))
    val steps by remember(goal) { derivedStateOf { (full(t.value) * goal / 10).toInt() * 10 } }
    Scene({
        Canvas(Modifier.fillMaxSize()) {
            val s = t.value
            val hit = part(s, 3.7f, 5.4f)
            drawRays(center, size.minDimension * 0.75f, light, 0.5f * part(s, 3.7f, 4.6f), s)
            if (star != null && ring != null) drawWidgetStar(star, ring, facts, 7f + s, full(s)) else drawWidgetStarPlain(facts, full(s))
            if (hit > 0f && hit < 1f) { drawShock(center, size.minDimension * 0.62f, light, hit); drawSparks(center, size.minDimension * 0.7f, light, hit * 1700f, 26) }
        }
    }) {
        SerifNumber(Fmt.n(steps), 40.sp, textAlign = TextAlign.Center)
        SmallLabel(if (steps >= goal / 10 * 10) "Goal met" else "of ${Fmt.n(goal)} steps", textAlign = TextAlign.Center)
    }
}

private const val SAMPLE_STAR = 3
private const val STAR_BEAT = 0.85f

/** The star of the streak from the first day to the first year: every star there is, one after the other. */
@Composable
internal fun StreakScene(on: Boolean) {
    val last = FlameEngine.STAR_COUNT - 1
    val t = rememberSceneClock(on, last * STAR_BEAT + 3f)
    val pictures by produceState(emptyMap<Int, ImageBitmap>()) {
        for (i in 0..last) { val p = withContext(Dispatchers.Default) { StarStills.load(starPreviewInfo(i), 480) }; value = value + (i to p) }
    }
    // The next star comes only once its picture is there, so slow phones see the same film, a little later.
    val now by remember { derivedStateOf { minOf((t.value / STAR_BEAT).toInt(), last, (pictures.size - 1).coerceAtLeast(0)) } }
    val day by remember {
        derivedStateOf {
            val from = FlameEngine.starUnlockDay(now).coerceAtLeast(1)
            if (now == last) from else from + ((FlameEngine.starUnlockDay(now + 1) - from) * (t.value / STAR_BEAT - now).coerceAtMost(0.99f)).toInt()
        }
    }
    Scene({
        Canvas(Modifier.fillMaxSize()) {
            val u = t.value - now * STAR_BEAT
            val side = size.minDimension * 0.98f
            fun star(i: Int, alpha: Float, scale: Float) {
                val p = pictures[i] ?: return
                val s = side * scale
                drawImage(p, srcSize = IntSize(p.width, p.height), dstOffset = IntOffset((center.x - s / 2f).toInt(), (center.y - s / 2f).toInt()), dstSize = IntSize(s.toInt(), s.toInt()), alpha = alpha, filterQuality = FilterQuality.Medium)
            }
            val x = easeOut(part(u, 0f, 0.36f))
            val light = starPalette(now).light
            drawCircle(Brush.radialGradient(listOf(light.copy(alpha = 0.18f), Color.Transparent), center, side * 0.7f), side * 0.7f)
            if (now > 0 && x < 1f) star(now - 1, 1f - x, 1f + 0.12f * x)
            star(now, x, 0.82f + 0.18f * x + 0.012f * sin(t.value * 1.7f))
            if (now > 0) part(u, 0f, 0.75f).let { if (it < 1f) drawShock(center, side * 0.6f, light, it) }
        }
    }) {
        SerifNumber("Day ${Fmt.n(day)}", 40.sp, textAlign = TextAlign.Center)
        SmallLabel(STAR_NAMES[now], textAlign = TextAlign.Center)
    }
}

private const val RANK_BEAT = 1.15f

/** Light gathers, the level rises, and every so often the medal turns into the next one. */
@Composable
internal fun RankScene(on: Boolean) {
    val ranks = Tier.entries
    val t = rememberSceneClock(on, ranks.size * RANK_BEAT + 2f)
    val now by remember { derivedStateOf { minOf((t.value / RANK_BEAT).toInt(), ranks.size - 1) } }
    val level by remember {
        derivedStateOf {
            val from = ranks[now].firstLevel
            if (now == ranks.size - 1) from else from + ((ranks[now + 1].firstLevel - from) * (t.value / RANK_BEAT - now)).toInt()
        }
    }
    Scene({
        val tint = tierColor(ranks[now])
        Canvas(Modifier.fillMaxSize()) {
            val r = size.minDimension * 0.40f
            val u = (t.value / RANK_BEAT - now).coerceIn(0f, 1f)
            val done = now == ranks.size - 1
            drawRays(center, size.minDimension * 0.7f, tint, 0.35f, t.value)
            if (!done) drawGathering(center, size.minDimension * 0.8f, tint, u)
            drawCircle(tint.copy(alpha = 0.18f), r, style = Stroke(2.dp.toPx()))
            drawArc(tint, -90f, 360f * if (done) 1f else u, false, Offset(center.x - r, center.y - r), Size(2 * r, 2 * r), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
            if (now > 0) drawShock(center, size.minDimension * 0.62f, tint, part(t.value - now * RANK_BEAT, 0f, 0.8f).takeIf { it < 1f } ?: return@Canvas)
        }
        Crossfade(now, animationSpec = tween(260), label = "medal") { TierEmblem(remember(it) { LevelCurve.infoFor(LevelCurve.xpToReach(ranks[it].firstLevel)) }, emblemSize = 150.dp, bare = true) }
    }) {
        SerifNumber("Level $level", 40.sp, textAlign = TextAlign.Center)
        SmallLabel(ranks[now].title, textAlign = TextAlign.Center)
    }
}

private const val PLACE_BEAT = 1.9f

/** Some of the places on the road, and a light that walks from one to the next. */
@Composable
internal fun RoadScene(on: Boolean, names: List<String>, km: List<Double>) {
    val stops = remember(names) { List(6) { it * (names.size - 1) / 5 } }
    val t = rememberSceneClock(on, stops.size * PLACE_BEAT + 1f)
    val now by remember { derivedStateOf { minOf((t.value / PLACE_BEAT).toInt(), stops.size - 1) } }
    val walked by remember {
        derivedStateOf {
            val x = (t.value / PLACE_BEAT - now).coerceIn(0f, 1f)
            if (now == stops.size - 1) km[stops[now]] else km[stops[now]] + (km[stops[now + 1]] - km[stops[now]]) * easeInOut(x)
        }
    }
    Scene({
        BoxWithConstraints(contentAlignment = Alignment.Center) {
            val side = minOf(maxWidth, maxHeight * 0.86f)
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Crossfade(now, Modifier.size(side, side * 0.84f).clip(RoundedCornerShape(Ui.Radius)), tween(600), label = "place") {
                    PlacePicture(stops[it], "", Modifier.fillMaxSize(), zoom = { 1.02f + 0.05f * (t.value / PLACE_BEAT - it).coerceIn(0f, 2f) })
                }
                Canvas(Modifier.size(side, 14.dp)) {
                    val y = size.height / 2f
                    val x = ((t.value / PLACE_BEAT).coerceAtMost(stops.size - 1f)).let { val n = it.toInt(); (n + easeInOut(it - n)) / (stops.size - 1) }
                    val r = 4.dp.toPx()
                    val w = size.width - 2 * r
                    drawLine(Sky.Muted.copy(alpha = 0.35f), Offset(r, y), Offset(r + w, y), 1.5.dp.toPx())
                    drawLine(Sky.Dust, Offset(r, y), Offset(r + w * x, y), 2.dp.toPx())
                    for (i in stops.indices) { val at = i / (stops.size - 1f); drawCircle(if (at <= x + 0.001f) Sky.Dust else Sky.Muted, r * 0.8f, Offset(r + w * at, y)) }
                    drawPath(sparklePath(r + w * x, y, 9.dp.toPx(), 2.6.dp.toPx()), Color.White)
                }
            }
        }
    }) {
        SerifNumber("${Fmt.n(walked.toLong())} km", 40.sp, textAlign = TextAlign.Center)
        SmallLabel(names[stops[now]], textAlign = TextAlign.Center)
    }
}

/** Seven days light up round an animal of the sky; it wakes, and three shards become a golden star. */
@Composable
internal fun VigilScene(on: Boolean) {
    val t = rememberSceneClock(on, 12f)
    val art = rememberArt(NewArt.beast(Constellations.ALL[1].key), 480)
    val won by remember { derivedStateOf { t.value > WON } }
    val mended by remember { derivedStateOf { t.value > FORGED } }
    val lit by remember { derivedStateOf { ((t.value - 0.5f) / DAY_BEAT).toInt().coerceIn(0, 7) } }
    Scene({
        Canvas(Modifier.fillMaxSize()) {
            val s = t.value
            val r = size.minDimension * 0.40f
            val wake = part(s, WON, WON + 0.7f)
            val rest = 1f - 0.75f * part(s, SHARDS, SHARDS + 0.6f)
            drawBeast(art, center, r * 1.35f, (0.16f + 0.10f * part(s, 0.5f, WON) + 0.74f * wake) * rest, wake * rest)
            for (i in 0 until 7) {
                val a = (-PI / 2 + 2 * PI * i / 7).toFloat()
                val at = Offset(center.x + r * cos(a), center.y + r * sin(a))
                val x = part(s, 0.5f + i * DAY_BEAT, 0.5f + (i + 1) * DAY_BEAT)
                if (i > 0 && x > 0f) { val b = (-PI / 2 + 2 * PI * (i - 1) / 7).toFloat(); val from = Offset(center.x + r * cos(b), center.y + r * sin(b)); drawLine(Sky.Fire.copy(alpha = 0.6f * rest), from, from + (at - from) * x, 1.5.dp.toPx()) }
                drawCircle(Sky.Muted.copy(alpha = 0.6f * rest), 3.dp.toPx(), at)
                if (x >= 1f) { drawCircle(Brush.radialGradient(listOf(Sky.Fire.copy(alpha = 0.5f * rest), Color.Transparent), at, 14.dp.toPx()), 14.dp.toPx(), at); drawPath(sparklePath(at.x, at.y, 9.dp.toPx(), 3.dp.toPx()), Color.White.copy(alpha = rest)) }
            }
            part(s, WON, WON + 1.2f).let { if (it > 0f && it < 1f) drawShock(center, size.minDimension * 0.6f, Sky.Fire, it) }
            drawForging(s)
        }
    }) {
        SerifNumber(if (mended) "One Mender" else if (won) "Vigil won" else "Day ${lit.coerceAtLeast(1)} of 7", 40.sp, textAlign = TextAlign.Center)
        SmallLabel(if (mended) "Repairs a missed day" else if (won) "Three shards make a Mender" else "One vigil a week", textAlign = TextAlign.Center)
    }
}

private const val DAY_BEAT = 0.42f
private const val WON = 0.5f + 7 * DAY_BEAT + 0.2f
private const val SHARDS = WON + 1.6f
private const val FORGED = SHARDS + 1.7f

/** Three shards appear at [from] and are one Mender at [whole]. */
internal fun DrawScope.drawForging(s: Float, from: Float = SHARDS, whole: Float = FORGED) {
    if (s < from) return
    val come = easeOut(part(s, from, from + 0.6f))
    val join = part(s, from + 0.9f, whole).let { it * it }
    val far = size.minDimension * 0.24f * (1f - join)
    if (s < whole) for (i in 0 until 3) {
        val a = (-PI / 2 + 2 * PI * i / 3 + join * 2.4).toFloat()
        val at = Offset(center.x + far * cos(a), center.y + far * sin(a))
        drawCircle(Brush.radialGradient(listOf(Sky.Dust.copy(alpha = 0.35f * come), Color.Transparent), at, 26.dp.toPx()), 26.dp.toPx(), at)
        drawPath(sparklePath(at.x, at.y, 15.dp.toPx() * come, 5.dp.toPx() * come), Sky.Dust)
    } else {
        val x = part(s, whole, whole + 0.5f)
        val r = size.minDimension * 0.30f
        drawCircle(Brush.radialGradient(listOf(Sky.Dust.copy(alpha = 0.40f), Color.Transparent), center, r), r)
        drawPath(sparklePath(center.x, center.y, size.minDimension * (0.10f + 0.07f * easeOut(x)), size.minDimension * 0.045f), Sky.Dust)
        drawPath(sparklePath(center.x, center.y, size.minDimension * 0.085f, size.minDimension * 0.026f), Color.White)
        part(s, whole, whole + 1.3f).let { if (it < 1f) { drawShock(center, size.minDimension * 0.6f, Sky.Dust, it); drawSparks(center, size.minDimension * 0.66f, Sky.Dust, it * 1300f, 22) } }
    }
}

private const val WORLD_BEAT = 1.7f

/** A world grows from a cloud of dust to a universe while meteors fall behind it. */
@Composable
internal fun WorldScene(on: Boolean) {
    val tiers = WorldTier.entries
    val t = rememberSceneClock(on, tiers.size * WORLD_BEAT + 1f)
    val now by remember { derivedStateOf { minOf((t.value / WORLD_BEAT).toInt(), tiers.size - 1) } }
    Scene({
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val side = minOf(maxWidth, maxHeight)
            Canvas(Modifier.fillMaxSize()) { drawMeteors(t.value, 5, 0.8f) }
            Crossfade(now, animationSpec = tween(420), label = "world") { i ->
                WorldView(tiers[i], Modifier.size(side), growth = { (t.value / WORLD_BEAT - i).coerceIn(0f, 1f) }, time = t)
            }
            Canvas(Modifier.size(side)) {
                val u = t.value / WORLD_BEAT - now
                val light = worldLight(tiers[now])
                if (now < tiers.size - 1) drawGathering(center, size.minDimension * 0.6f, light, u.coerceIn(0f, 1f))
                if (now > 0) (u * 1.8f).let { if (it < 1f) drawShock(center, size.minDimension * 0.52f, light, it) }
            }
        }
    }) {
        SerifNumber(tiers[now].title, 32.sp, textAlign = TextAlign.Center, maxLines = 2)
        SmallLabel("World ${now + 1} of ${tiers.size}", textAlign = TextAlign.Center)
    }
}
