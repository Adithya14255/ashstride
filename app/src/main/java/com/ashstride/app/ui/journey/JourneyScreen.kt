package com.ashstride.app.ui.journey

import com.ashstride.app.ui.theme.Ui
import com.ashstride.app.ui.theme.LabelSans
import com.ashstride.app.ui.components.rememberShaderTime
import com.ashstride.app.ui.components.rememberReduceMotion
import com.ashstride.app.ui.components.SkyBody
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.border
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontStyle
import com.ashstride.app.ui.theme.DisplaySerif
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashstride.app.AshstrideApp
import com.ashstride.app.domain.JourneyPosition
import com.ashstride.app.domain.Story
import com.ashstride.app.domain.Waypoint
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.components.SerifNumber
import com.ashstride.app.ui.components.SkyHair
import com.ashstride.app.ui.components.TrackedLabel
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.components.ScreenHeader
import com.ashstride.app.ui.theme.Sky

private enum class WpState { REACHED, NEXT, FAR }

@Composable
fun JourneyScreen(app: AshstrideApp, contentPadding: PaddingValues, onGoalClick: () -> Unit, onOpenPlace: (OpenPlace) -> Unit) {
    val model = app.model
    val journey by model.journey.collectAsStateWithLifecycle()
    val goal by model.goal.collectAsStateWithLifecycle()
    val story = model.story

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ScreenHeader("Journey", goal, onGoalClick)
        val j = journey
        if (j == null) {
            Text("Loading the road...", color = Sky.Muted)
        } else {
            JourneyHeader(story, j)
            val open: (Int, Rect) -> Unit = { index, from -> onOpenPlace(openPlace(story, j, index, from)) }
            WhereYouAre(story, j, open)
            Text(
                j.chapter.intro,
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = DisplaySerif, fontStyle = FontStyle.Italic),
                color = Ui.Text2,
            )
            SkyHair()
            TrackedLabel("The road", color = Sky.Dust)
            RoadStrip(story, j)
            SkyHair()
            Trail(story, j, open)
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun JourneyHeader(story: Story, j: JourneyPosition) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        TrackedLabel(story.title, color = Sky.Dust)
        SerifNumber("${Fmt.n(Math.round(j.km))} km", 40.sp)
        SkyBody("${(j.fraction * 100f).toInt()}% of ${Fmt.n(Math.round(j.routeKm))} km · ${j.chapter.title}")
    }
}

/** Remembers where a picture is on the screen, so that the place can open out of it. */
private class Spot {
    var at: LayoutCoordinates? = null

    /** The whole picture in the pixels of the window, also when part of it is scrolled out of sight. */
    fun rect(): Rect = at?.takeIf { it.isAttached }?.let { Rect(it.positionInRoot(), it.size.toSize()) } ?: Rect.Zero
}

private fun openPlace(story: Story, j: JourneyPosition, index: Int, from: Rect): OpenPlace {
    val w = story.waypoints[index]
    val last = (j.reached.size - 1).coerceAtLeast(0)
    val beyond = Math.round(j.km - w.km)
    return OpenPlace(
        index, w, story.chapters.firstOrNull { it.id == w.chapterId }?.title ?: "",
        standing = when {
            index == last && beyond < 1 -> "You are here"
            index == last -> "You are here · ${Fmt.n(beyond)} km past"
            index < last -> "You have been here"
            else -> "Next · ${Fmt.n(Math.round(w.km - j.km).coerceAtLeast(1))} km to go"
        },
        here = index == last, reached = index <= last, from = from,
    )
}

/**
 * The place you are at, or the last one you passed, as a picture with a light on the spot where you stand. Under it, the stretch
 * of road to the next place with your light on it.
 */
@Composable
private fun WhereYouAre(story: Story, j: JourneyPosition, onPlace: (Int, Rect) -> Unit) {
    val index = (j.reached.size - 1).coerceAtLeast(0)
    val here = story.waypoints[index]
    val next = j.next
    val time = rememberShaderTime()
    val beyond = Math.round(j.km - here.km)
    val spot = remember { Spot() }
    val nextSpot = remember { Spot() }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1.32f)
                .onGloballyPositioned { spot.at = it }
                .clip(RoundedCornerShape(Ui.Radius))
                .border(1.dp, Ui.Stroke, RoundedCornerShape(Ui.Radius))
                .clickable(onClickLabel = "Open the place") { onPlace(index, spot.rect()) },
        ) {
            PlacePicture(index, here.chapterId, Modifier.fillMaxSize(), large = true)
            Canvas(Modifier.fillMaxSize()) {
                drawRect(Brush.verticalGradient(0.52f to Color.Transparent, 1f to Sky.Zenith.copy(alpha = 0.92f)))
                drawYou(PlaceFrame(size, index).you, (time.value * 0.45f) % 1f)
            }
            Column(Modifier.align(Alignment.BottomStart).padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                TrackedLabel(if (beyond < 1) "You are here" else "You are here · ${Fmt.n(beyond)} km past", color = Sky.Dust, size = 10.5.sp)
                Text(here.name, style = MaterialTheme.typography.headlineSmall.copy(fontFamily = DisplaySerif), color = Ui.Text)
            }
        }
        if (next != null) {
            Row(
                Modifier.clickable(onClickLabel = "Open the place") { onPlace(index + 1, nextSpot.rect()) },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TrackedLabel("Next", size = 10.5.sp)
                    Text(next.name, style = MaterialTheme.typography.titleMedium, color = Ui.Text)
                    LegBar(j.legFraction)
                    SkyBody("${Fmt.n(Math.round(j.kmToNext).coerceAtLeast(1))} km to go")
                }
                PlacePicture(
                    index + 1, next.chapterId,
                    Modifier.size(112.dp, 84.dp).onGloballyPositioned { nextSpot.at = it }.clip(RoundedCornerShape(Ui.RadiusSmall)).border(1.dp, Ui.Stroke, RoundedCornerShape(Ui.RadiusSmall)),
                    unseen = true,
                )
            }
        } else {
            SkyBody("You have reached the end of the road.")
        }
    }
}

/** The stretch between two places, with your light at the point you have walked to. */
@Composable
private fun LegBar(fraction: Float) {
    Canvas(Modifier.fillMaxWidth().height(18.dp)) {
        val r = 8.dp.toPx()
        val y = size.height / 2f
        val x = r + (size.width - 2f * r) * fraction.coerceIn(0f, 1f)
        drawLine(Ui.StrokeHi, Offset(r, y), Offset(size.width - r, y), 2.dp.toPx(), StrokeCap.Round)
        drawLine(Sky.Dust, Offset(r, y), Offset(x, y), 2.dp.toPx(), StrokeCap.Round)
        drawCircle(Sky.Dust, 3.dp.toPx(), Offset(r, y))
        drawCircle(Ui.Text3, 3.dp.toPx(), Offset(size.width - r, y), style = Stroke(1.2.dp.toPx()))
        drawCircle(Brush.radialGradient(listOf(Sky.Dust.copy(alpha = 0.6f), Color.Transparent), Offset(x, y), r * 1.1f), r * 1.1f, Offset(x, y))
        drawPath(sparklePath(x, y, r, r * 0.3f), Color.White)
    }
}

/** Dp of road for every kilometre on the strip, and the space at each end. */
private const val STRIP_DP_PER_KM = 0.125f
private const val STRIP_PAD = 28f

/** The whole road drawn to scale. It opens scrolled to where you are. */
@Composable
private fun RoadStrip(story: Story, j: JourneyPosition) {
    val scroll = rememberScrollState()
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val you = with(density) { (STRIP_PAD + STRIP_DP_PER_KM * j.km.toFloat()).dp.toPx() }
    val still = rememberReduceMotion()
    LaunchedEffect(scroll.maxValue, scroll.viewportSize) {
        if (scroll.maxValue == Int.MAX_VALUE || scroll.viewportSize == 0) return@LaunchedEffect
        val target = (you - scroll.viewportSize / 2f).toInt().coerceIn(0, scroll.maxValue)
        if (still) scroll.scrollTo(target) else scroll.animateScrollTo(target, tween(1200, easing = FastOutSlowInEasing))
    }
    val time = rememberShaderTime(everyFrame = false)
    val label = TextStyle(fontFamily = LabelSans, fontWeight = FontWeight.SemiBold, fontSize = 10.sp, letterSpacing = 1.2.sp)
    Canvas(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(scroll)
            .width((STRIP_PAD * 2 + STRIP_DP_PER_KM * story.routeKm.toFloat()).dp)
            .height(92.dp),
    ) {
        fun at(km: Double) = (STRIP_PAD + STRIP_DP_PER_KM * km.toFloat()).dp.toPx()
        val y = size.height * 0.52f
        drawLine(
            Ui.Text3.copy(alpha = 0.5f), Offset(you, y), Offset(at(story.routeKm), y), 1.5.dp.toPx(), StrokeCap.Round,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 5.dp.toPx())),
        )
        drawLine(Sky.Dust.copy(alpha = 0.22f), Offset(at(0.0), y), Offset(you, y), 7.dp.toPx(), StrokeCap.Round)
        drawLine(Sky.Dust, Offset(at(0.0), y), Offset(you, y), 2.dp.toPx(), StrokeCap.Round)
        for (w in story.waypoints) {
            val p = Offset(at(w.km), y)
            when {
                w.km <= j.km -> drawCircle(Sky.Dust, 4.5.dp.toPx(), p)
                w.km == j.next?.km -> {
                    drawCircle(Sky.Zenith, 6.dp.toPx(), p)
                    drawCircle(Sky.Dust, 6.dp.toPx(), p, style = Stroke(1.6.dp.toPx()))
                }
                else -> {
                    drawCircle(Sky.Zenith, 4.dp.toPx(), p)
                    drawCircle(Ui.Text3, 4.dp.toPx(), p, style = Stroke(1.2.dp.toPx()))
                }
            }
        }
        // The chapter names stand under the road where each chapter starts.
        for (ch in story.chapters) {
            val t = measurer.measure(ch.title.uppercase(), label)
            drawText(t, if (ch.startKm <= j.km) Ui.Text2 else Ui.Text3, Offset(at(ch.startKm) - 4.dp.toPx(), y + 18.dp.toPx()))
        }
        drawYou(Offset(you, y), (time.value * 0.45f) % 1f)
        val t = measurer.measure("YOU", label)
        drawText(t, Sky.Dust, Offset(you - t.size.width / 2f, y - 34.dp.toPx()))
    }
}

@Composable
private fun Trail(story: Story, j: JourneyPosition, onPlace: (Int, Rect) -> Unit) {
    val nextKm = j.next?.km
    var lastChapter = ""
    Column {
        for ((index, w) in story.waypoints.withIndex()) {
            val state = when {
                w.km <= j.km -> WpState.REACHED
                nextKm != null && w.km == nextKm -> WpState.NEXT
                else -> WpState.FAR
            }
            if (w.chapterId != lastChapter) {
                lastChapter = w.chapterId
                val ch = story.chapters.firstOrNull { it.id == w.chapterId }
                if (ch != null) {
                    TrackedLabel(ch.title.uppercase(), color = if (ch.startKm <= j.km) Sky.Dust else Sky.Muted, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
                }
            }
            WaypointRow(w, state, index, onPlace)
        }
    }
}

@Composable
private fun WaypointRow(w: Waypoint, state: WpState, index: Int, onPlace: (Int, Rect) -> Unit) {
    val spot = remember { Spot() }
    val lit = state != WpState.FAR
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = lit, onClick = { onPlace(index, spot.rect()) })
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlacePicture(index, w.chapterId, Modifier.size(92.dp, 64.dp).onGloballyPositioned { spot.at = it }.clip(RoundedCornerShape(12.dp)).border(1.dp, Ui.Stroke, RoundedCornerShape(12.dp)), unseen = state != WpState.REACHED)
        Column(Modifier.weight(1f)) {
            Text(
                if (state == WpState.FAR) "Unseen" else w.name,
                style = MaterialTheme.typography.titleSmall,
                color = if (lit) Sky.Bright else Sky.Muted,
            )
            Text("${Fmt.n(Math.round(w.km))} km", style = MaterialTheme.typography.labelSmall, color = Sky.Muted)
            if (lit && w.text.isNotEmpty()) {
                Text(
                    w.text,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = DisplaySerif, fontStyle = FontStyle.Italic),
                    color = Sky.Muted,
                    maxLines = 2,
                )
            }
        }
        if (state == WpState.NEXT) {
            Canvas(Modifier.size(18.dp)) {
                drawPath(sparklePath(center.x, center.y, size.minDimension * 0.45f, 1.5.dp.toPx()), Sky.Fire)
            }
        }
    }
}