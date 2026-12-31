package com.ashstride.app.ui.year

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashstride.app.AshstrideApp
import com.ashstride.app.domain.Constellations
import com.ashstride.app.domain.WorldTier
import com.ashstride.app.domain.YearRecap
import com.ashstride.app.domain.YearRecapEngine
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.celebrate.drawRays
import com.ashstride.app.ui.celebrate.drawShock
import com.ashstride.app.ui.celebrate.easeOut
import com.ashstride.app.ui.components.AshButton
import com.ashstride.app.ui.components.BeastPlace
import com.ashstride.app.ui.components.DialogButton
import com.ashstride.app.ui.components.FlameView
import com.ashstride.app.ui.components.Glow
import com.ashstride.app.ui.components.RingShaders
import com.ashstride.app.ui.components.SerifNumber
import com.ashstride.app.ui.components.SkyBody
import com.ashstride.app.ui.components.StarfieldBackground
import com.ashstride.app.ui.components.WorldView
import com.ashstride.app.ui.components.drawMeteors
import com.ashstride.app.ui.components.drawWaking
import com.ashstride.app.ui.components.fadeWhereMore
import com.ashstride.app.ui.components.rememberBeastProgram
import com.ashstride.app.ui.components.rememberLitBeast
import com.ashstride.app.ui.components.rememberReduceMotion
import com.ashstride.app.ui.components.rememberShaderTime
import com.ashstride.app.ui.components.rememberStarShader
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.components.starPalette
import com.ashstride.app.ui.components.starPreviewInfo
import com.ashstride.app.ui.journey.PlacePicture
import com.ashstride.app.ui.profile.CardExport
import com.ashstride.app.ui.rememberSafeScope
import com.ashstride.app.ui.say
import com.ashstride.app.ui.theme.Accent
import com.ashstride.app.ui.theme.Sky
import com.ashstride.app.ui.theme.Ui
import com.ashstride.app.ui.widget.WidgetFacts
import com.ashstride.app.ui.widget.drawWidgetStar
import com.ashstride.app.ui.world.drawBeast
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

private const val PAGES = 7
private const val PAGE_SECONDS = 6.5f
/** The page of the months stays longer when there are any to wake. */
private const val MONTHS_SECONDS = 9f
private const val MONTHS = 1

/**
 * A year told as a story: seven pages that turn by themselves, the last of which is a picture to keep. A tap on the right goes on, one on
 * the left goes back, and holding a finger down stops the time.
 */
@Composable
fun YearStory(app: AshstrideApp, recap: YearRecap, onDone: () -> Unit) {
    val context = LocalContext.current
    val name by app.model.uiPrefs.nameFlow.collectAsStateWithLifecycle("")
    val card = remember(recap, name) {
        YearCard(recap, name.trim(), app.model.story.waypoints[recap.farthest].name, WidgetFacts(1, 1, recap.endStreak, starPreviewInfo(recap.star)))
    }
    val words = remember(card) { YearWords(recap, card) }
    var page by rememberSaveable { mutableIntStateOf(0) }
    var held by remember { mutableStateOf(false) }
    val still = rememberReduceMotion()
    val long = if (page == MONTHS && recap.full.isNotEmpty()) MONTHS_SECONDS else PAGE_SECONDS
    val seconds = remember(page) { mutableFloatStateOf(if (still) long else 0f) }
    val now by rememberUpdatedState(page)
    fun turn(by: Int) { page = (page + by).coerceIn(0, PAGES - 1) }
    LaunchedEffect(page, held) {
        if (still || held) return@LaunchedEffect
        var last = -1L
        while (true) {
            withFrameNanos { t -> if (last >= 0L) seconds.floatValue += ((t - last) / 1e9f).coerceAtMost(0.05f); last = t }
            if (seconds.floatValue >= long && page < PAGES - 1) { turn(1); break }
        }
    }
    Box(Modifier.fillMaxSize().background(Sky.Zenith)) {
        StarfieldBackground(Modifier.fillMaxSize())
        Box(
            Modifier.fillMaxSize()
                .semantics { contentDescription = "Page ${page + 1} of $PAGES"; onClick("Next page") { turn(1); true } }
                .pointerInput(Unit) {
                    detectTapGestures(
                        onPress = { held = true; try { tryAwaitRelease() } finally { held = false } },
                        onLongPress = { },
                        onTap = { if (it.x < size.width * 0.32f) turn(-1) else turn(1) },
                    )
                },
        )
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Bars(page) { if (page == PAGES - 1) 1f else seconds.floatValue / long }
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), horizontalArrangement = Arrangement.End) { DialogButton("Close", onDone) }
            Crossfade(page, Modifier.weight(1f).fillMaxWidth(), tween(if (still) 0 else 420), label = "page") { p ->
                // The page that leaves keeps the clock it had.
                val t: State<Float> = remember { seconds }
                if (p == PAGES - 1) Keep(context, card, onAgain = { page = 0 }) else Leaf(p, recap, words, t)
            }
        }
    }
}

/** How far the story is: one thin bar for each page. */
@Composable
private fun Bars(page: Int, part: () -> Float) {
    Canvas(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, top = 10.dp).height(3.dp)) {
        val gap = 5.dp.toPx()
        val w = (size.width - gap * (PAGES - 1)) / PAGES
        for (i in 0 until PAGES) {
            val x = i * (w + gap) + size.height / 2f
            val y = size.height / 2f
            val long = w - size.height
            drawLine(Color.White.copy(alpha = 0.20f), Offset(x, y), Offset(x + long, y), size.height, StrokeCap.Round)
            val f = if (i < page) 1f else if (i == page) part().coerceIn(0f, 1f) else 0f
            if (f > 0f) drawLine(Color.White.copy(alpha = 0.9f), Offset(x, y), Offset(x + long * f, y), size.height, StrokeCap.Round)
        }
    }
}

private fun part(t: Float, from: Float, to: Float): Float = ((t - from) / (to - from)).coerceIn(0f, 1f)

@Composable
private fun Leaf(p: Int, r: YearRecap, w: YearWords, t: State<Float>) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val most = maxHeight * 0.46f
        val scroll = rememberScrollState()
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
                val side = minOf(maxWidth, maxHeight)
                when (p) {
                    0 -> Opening(r, t)
                    1 -> Wheel(r, t)
                    2 -> Round(r, t, Modifier.size(side))
                    3 -> Burst(r, t)
                    4 -> Place(r, t, Modifier.size(side, side * 0.9f))
                    else -> Star(r, t, Modifier.size(side))
                }
            }
            Column(
                Modifier.fillMaxWidth().heightIn(max = most).fadeWhereMore(scroll).verticalScroll(scroll).padding(start = 32.dp, end = 32.dp, top = 12.dp, bottom = 56.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val up = easeOut(part(t.value, 0.4f, 2.6f)).toDouble()
                when (p) {
                    0 -> Lines(t, "Your ${r.year}", w.began, 46)
                    1 -> Lines(t, w.kept, w.brightest)
                    2 -> Lines(t, "${Fmt.n((r.km * up).toLong())} km", "${Fmt.n((r.steps * up).toLong())} steps. ${w.far}")
                    3 -> Lines(t, "${Fmt.n((r.best.steps * up).toLong())} steps", "${w.best}: your best day. ${w.weekday}")
                    4 -> Lines(t, w.farthest, w.places)
                    else -> Lines(t, "${Fmt.n((r.longestStreak * up).toLong())} days in a row", w.star)
                }
            }
        }
    }
}

@Composable
private fun Lines(t: State<Float>, title: String, text: String, size: Int = 34) {
    SerifNumber(title, size.sp, Modifier.graphicsLayer { alpha = part(t.value, 0.2f, 0.9f); translationY = (1f - easeOut(part(t.value, 0.2f, 1.1f))) * 24.dp.toPx() }, textAlign = TextAlign.Center, maxLines = 3)
    SkyBody(text.trim(), Modifier.graphicsLayer { alpha = part(t.value, 0.9f, 1.7f) }, textAlign = TextAlign.Center)
}

@Composable
private fun Opening(r: YearRecap, t: State<Float>) {
    val light = starPalette(r.star).light
    Canvas(Modifier.fillMaxSize()) {
        val s = t.value
        drawMeteors(s, 6, 0.9f)
        drawRays(center, size.maxDimension * 0.6f, light, 0.35f * part(s, 0f, 1f), s)
        // The year goes round once.
        val rad = size.minDimension * 0.34f
        val x = easeOut(part(s, 0.2f, 3f))
        drawCircle(light.copy(alpha = 0.15f), rad, style = Stroke(1.5.dp.toPx()))
        drawArc(light, -90f, 360f * x, false, Offset(center.x - rad, center.y - rad), Size(2 * rad, 2 * rad), style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
        for (m in 0 until 12) {
            val a = (-PI / 2 + 2 * PI * m / 12).toFloat()
            if (m / 12f <= x) drawPath(sparklePath(center.x + rad * cos(a), center.y + rad * sin(a), 7.dp.toPx(), 2.2.dp.toPx()), Color.White)
        }
    }
    FlameView(remember(r) { starPreviewInfo(r.star) }, Modifier.size(150.dp).graphicsLayer { val x = easeOut(part(t.value, 0.2f, 1.6f)); alpha = x; scaleX = 0.7f + 0.3f * x; scaleY = scaleX })
}

/** The twelve animals of the months, each as bright as its month was kept. Those of which no day is missing wake up, one after the other. */
@Composable
private fun Wheel(r: YearRecap, t: State<Float>) {
    val program = rememberBeastProgram()
    val beasts = Constellations.ALL.map { rememberLitBeast(it.key, 400, program) }
    val runs = remember(r) { YearWheel.runs(r) }
    val tones = remember(r) { Accent.tones(starPalette(r.star).base) }
    val turns = remember(r) { r.months.map { m -> 0.4f + 0.34f * (m.month - 1) } }
    Canvas(Modifier.fillMaxSize()) {
        val s = t.value
        val cell = minOf(size.width / 3f, size.height / 4f)
        val left = (size.width - 3 * cell) / 2f
        val top = (size.height - 4 * cell) / 2f
        val all = r.full.size == 12
        val end = turns.last() + 2.2f
        if (all) drawMeteors(s, 8, 0.9f * part(s, end - 0.3f, end + 0.6f))
        if (all) drawShock(center, size.maxDimension * 0.8f, tones.hot, part(s, end, end + 1.7f))
        for (m in r.months) {
            val i = m.month - 1
            val beast = beasts[i] ?: continue
            val at = Offset(left + (i % 3 + 0.5f) * cell, top + (i / 3 + 0.5f) * cell)
            if (m.full) {
                // At the end one band of light goes over all of them.
                val band = (s - end) * 1.15f - (i % 3 + i / 3) * 0.24f
                drawWaking(beast, runs[i], at, cell * 0.80f, tones, s - turns[i], s, ghost = 0.12f, pulse = part(band, 0f, 0.5f) * (1f - part(band, 0.6f, 1.4f)), sheen = if (band in 0f..1.6f) band else -1f)
            } else {
                val x = easeOut(part(s, turns[i], turns[i] + 0.9f))
                val stand = BeastPlace(runs[i].beast, at, cell * (0.72f + 0.08f * x))
                drawBeast(beast.art, stand.middle, stand.side, 0.12f + (0.02f + 0.66f * m.light) * x, m.light * x)
            }
        }
    }
}

/** The way walked, drawn round the Earth. */
@Composable
private fun Round(r: YearRecap, t: State<Float>, modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        WorldView(WorldTier.SMALL, Modifier.fillMaxSize(0.80f), growth = { 0.9f }, time = t)
        Canvas(Modifier.fillMaxSize()) {
            val rad = size.minDimension * 0.44f
            val box = Offset(center.x - rad, center.y - rad) to Size(2 * rad, 2 * rad)
            val x = easeOut(part(t.value, 0.4f, 2.8f)) * (r.km / YearRecapEngine.EARTH_KM).toFloat()
            drawCircle(Color.White.copy(alpha = 0.16f), rad, style = Stroke(1.5.dp.toPx()))
            drawArc(Sky.Dust, -90f, 360f * x.coerceAtMost(1f), false, box.first, box.second, style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
            val a = (-PI / 2 + 2 * PI * x).toFloat()
            drawPath(sparklePath(center.x + rad * cos(a), center.y + rad * sin(a), 12.dp.toPx(), 3.4.dp.toPx()), Color.White)
        }
    }
}

@Composable
private fun Burst(r: YearRecap, t: State<Float>) {
    val light = starPalette(r.star).light
    Canvas(Modifier.fillMaxSize()) {
        val s = t.value
        val hit = part(s, 0.5f, 2.2f)
        val grow = easeOut(part(s, 0.2f, 1.2f))
        val side = size.minDimension
        drawCircle(Glow.radial(listOf(light.copy(alpha = 0.30f * grow), Color.Transparent), center, side * 0.55f), side * 0.55f)
        drawRays(center, side * 0.75f, light, grow, s)
        // One great star, with a fainter one behind it that turns very slowly.
        rotate(45f + s * 1.5f) { drawPath(sparklePath(center.x, center.y, side * 0.24f * grow, side * 0.026f * grow), light.copy(alpha = 0.45f)) }
        drawPath(sparklePath(center.x, center.y, side * 0.40f * grow, side * 0.040f * grow), light.copy(alpha = 0.75f))
        drawPath(sparklePath(center.x, center.y, side * 0.26f * grow, side * 0.030f * grow), Color.White)
        drawGlints(center, side * 0.55f, Color.White, s)
        if (hit > 0f && hit < 1f) drawShock(center, side * 0.6f, light, hit)
    }
}

@Composable
private fun Place(r: YearRecap, t: State<Float>, modifier: Modifier) {
    // The places of the year, one after the other, and at the end the furthest.
    val stops = remember(r) { (r.places + r.farthest).distinct().takeLast(5) }
    val now = (t.value / 1.1f).toInt().coerceIn(0, stops.size - 1)
    Crossfade(stops[now], modifier.clip(RoundedCornerShape(Ui.Radius)), tween(500), label = "place") { PlacePicture(it, "", Modifier.fillMaxSize(), large = true, zoom = { 1.02f + 0.015f * t.value }) }
}

@Composable
private fun Star(r: YearRecap, t: State<Float>, modifier: Modifier) {
    val light = starPalette(r.star).light
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawRays(center, size.minDimension * 0.7f, light, 0.6f * part(t.value, 0.4f, 1.4f), t.value)
            part(t.value, 0.5f, 2.1f).let { if (it > 0f && it < 1f) drawShock(center, size.minDimension * 0.6f, light, it) }
        }
        FlameView(remember(r) { starPreviewInfo(r.star) }, Modifier.fillMaxSize(0.86f).graphicsLayer { val x = easeOut(part(t.value, 0.1f, 1.3f)); scaleX = 0.5f + 0.5f * x; scaleY = scaleX; alpha = x })
    }
}

/** The wheel of the year, alive, over the picture it belongs to. */
@Composable
private fun LiveWheel(card: YearCard) {
    val context = LocalContext.current
    val shader = rememberStarShader(card.recap.star)
    val ring = remember { RingShaders.compile() }
    val live = shader != null && ring != null
    val sky by produceState<ImageBitmap?>(null, card) { value = CardExport.alone { CardExport.renderYearSky(context, card, 1080, star = !live) } }
    val program = rememberBeastProgram()
    val beasts = Constellations.ALL.map { rememberLitBeast(it.key, 200, program) }
    val runs = remember(card) { YearWheel.runs(card.recap) }
    val picture = sky ?: return
    val time = rememberShaderTime()
    val still = rememberReduceMotion()
    val begun = remember { time.value }
    Image(picture, "Your ${card.recap.year} on one picture", Modifier.fillMaxSize())
    Canvas(Modifier.fillMaxSize()) {
        val t = if (still) YearWheel.RESTS else time.value - begun
        onYearCard {
            val box = YearWheel.STAR
            if (shader != null && ring != null) inset(box.left, box.top, size.width - box.right, size.height - box.bottom) { drawWidgetStar(shader, ring, card.star, time.value) }
            with(YearWheel) { drawYearWheel(card.recap, beasts, runs, card.tones, t, moving = !still) }
        }
    }
}

/** The last page: the year on one picture, to be saved. */
@Composable
private fun Keep(context: android.content.Context, card: YearCard, onAgain: () -> Unit) {
    val scope = rememberSafeScope()
    var busy by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.weight(1f).aspectRatio(YearCard.W / YearCard.H.toFloat(), matchHeightConstraintsFirst = true).clip(RoundedCornerShape(Ui.Radius)).background(Ui.CardLo), contentAlignment = Alignment.Center) {
            LiveWheel(card)
        }
        AshButton(
            if (busy) "Saving..." else "Save to photos",
            onClick = {
                busy = true
                scope.launch {
                    val ok = CardExport.alone { CardExport.saveYear(context, card) } == true
                    busy = false
                    say(context, if (ok) "Saved in Pictures, Astride" else "The picture could not be saved")
                }
            },
            enabled = !busy, modifier = Modifier.fillMaxWidth(),
        )
        DialogButton("Play again", onAgain)
        Box(Modifier.height(18.dp))
    }
}
