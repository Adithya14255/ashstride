package com.ashstride.app.ui.journey

import com.ashstride.app.ui.components.Glow
import com.ashstride.app.ui.guide.GuideTopic
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashstride.app.AshstrideApp
import com.ashstride.app.domain.JourneyPosition
import com.ashstride.app.domain.Story
import com.ashstride.app.domain.Waypoint
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.components.Page
import com.ashstride.app.ui.components.ScreenHeader
import com.ashstride.app.ui.components.Section
import com.ashstride.app.ui.components.SerifNumber
import com.ashstride.app.ui.components.SkyBody
import com.ashstride.app.ui.components.SkyLore
import com.ashstride.app.ui.components.SmallLabel
import com.ashstride.app.ui.components.fadeWhereMore
import com.ashstride.app.ui.components.rememberReduceMotion
import com.ashstride.app.ui.components.rememberShaderTime
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.theme.Sky
import com.ashstride.app.ui.theme.Ui
import kotlin.math.round

private enum class WpState { REACHED, NEXT, FAR }

@Composable
fun JourneyScreen(app: AshstrideApp, contentPadding: PaddingValues, onOpenPlace: (OpenPlace) -> Unit) {
    val model = app.model
    val journey by model.journey.collectAsStateWithLifecycle()
    val story = model.story

    Page(contentPadding) {
        ScreenHeader("Journey", story.title, tip = GuideTopic.JOURNEY)
        val j = journey
        if (j == null) {
            Text("Loading your journey...", color = Sky.Muted)
        } else {
            JourneyHeader(j)
            val open: (Int, Rect) -> Unit = { index, from -> onOpenPlace(openPlace(story, j, index, from)) }
            WhereYouAre(story, j, open)
            SkyLore(j.chapter.intro)
            Section("Your route") { RouteStrip(story, j) }
            Section("Places") { Trail(story, j, open) }
        }
    }
}

@Composable
private fun JourneyHeader(j: JourneyPosition) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SerifNumber("${Fmt.n(Math.round(j.km))} km", 36.sp)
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
                SmallLabel(if (beyond < 1) "You are here" else "You are here · ${Fmt.n(beyond)} km past", color = Sky.Dust)
                Text(here.name, style = MaterialTheme.typography.headlineMedium, color = Ui.Text)
            }
        }
        if (next != null) {
            Row(
                Modifier.clickable(onClickLabel = "Open the place") { onPlace(index + 1, nextSpot.rect()) },
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmallLabel("Next")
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
            SkyBody("You have reached the last place. The journey is complete.")
        }
    }
}

/** The stretch between two places, with your light at the point you have walked to. */
@Composable
private fun LegBar(fraction: Float) {
    Canvas(Modifier.fillMaxWidth().height(18.dp)) {
        val r = 8.dp.toPx()
        val y = size.height / 2f
        // The light keeps clear of the two points until it is there, so it never sits half on one of them.
        val clear = 2.6f * r
        val x = when {
            fraction <= 0f -> r
            fraction >= 1f -> size.width - r
            else -> (r + (size.width - 2f * r) * fraction).coerceIn(clear, size.width - clear)
        }
        drawLine(Ui.StrokeHi, Offset(r, y), Offset(size.width - r, y), 2.dp.toPx(), StrokeCap.Round)
        drawLine(Sky.Dust, Offset(r, y), Offset(x, y), 2.dp.toPx(), StrokeCap.Round)
        drawCircle(Sky.Dust, 3.dp.toPx(), Offset(r, y))
        drawCircle(Ui.Text3, 3.dp.toPx(), Offset(size.width - r, y), style = Stroke(1.2.dp.toPx()))
        drawCircle(Glow.radial(listOf(Sky.Dust.copy(alpha = 0.6f), Color.Transparent), Offset(x, y), r * 1.1f), r * 1.1f, Offset(x, y))
        drawPath(sparklePath(x, y, r, r * 0.3f), Color.White)
    }
}

/** The least width of one place on the route, and where the line runs. */
private val STOP_WIDTH = 104.dp
private val LINE_TOP = 40.dp

/**
 * The whole journey as one line with its places at even distances, each with its name under its dot. Your light is between the
 * two you are walking between. As many places as fit are shown whole, and it always comes to rest on whole places, so no name is
 * ever cut at the edge. It opens where you are.
 */
@Composable
private fun RouteStrip(story: Story, j: JourneyPosition) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val least = STOP_WIDTH * LocalDensity.current.fontScale.coerceIn(1f, 1.6f)
        val shown = (maxWidth / least).toInt().coerceIn(1, story.waypoints.size)
        RouteStops(story, j, shown, constraints.maxWidth / shown)
    }
}

/** The route with [shown] places in view, each [stopPx] pixels wide. */
@Composable
private fun RouteStops(story: Story, j: JourneyPosition, shown: Int, stopPx: Int) {
    val scroll = rememberScrollState()
    val stop = stopPx.toFloat()
    val stopWidth = with(LocalDensity.current) { stopPx.toDp() }
    val last = (j.reached.size - 1).coerceAtLeast(0)
    val beyond = j.km - (story.waypoints.getOrNull(last)?.km ?: 0.0)
    // Between two dots the light keeps clear of both, so it never sits half on one of them.
    val along = if (j.next == null || beyond < 0.5) 0f else j.legFraction.coerceIn(0.24f, 0.76f)
    val you = stop * (last + 0.5f + along)
    val still = rememberReduceMotion()
    LaunchedEffect(scroll.maxValue, scroll.viewportSize) {
        if (scroll.maxValue == Int.MAX_VALUE || scroll.viewportSize == 0) return@LaunchedEffect
        // The place you left is in view with the next one, and the one before it when there is room for three.
        val target = ((last - (shown - 1) / 2) * stopPx).coerceIn(0, scroll.maxValue)
        if (still) scroll.scrollTo(target) else scroll.animateScrollTo(target, tween(1200, easing = FastOutSlowInEasing))
    }
    val time = rememberShaderTime(everyFrame = false)
    val decay = rememberSplineBasedDecay<Float>()
    val settle = remember(scroll, stopPx, decay) {
        object : FlingBehavior {
            override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
                val from = scroll.value.toFloat()
                val to = (round((from + decay.calculateTargetValue(0f, initialVelocity)) / stop) * stop).coerceIn(0f, scroll.maxValue.toFloat())
                var done = 0f
                animate(0f, to - from, initialVelocity, spring(stiffness = Spring.StiffnessMediumLow)) { at, _ -> done += scrollBy(at - done) }
                return 0f
            }
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .fadeWhereMore(scroll, sideways = true, edge = 8.dp)
            .horizontalScroll(scroll, flingBehavior = settle)
            .drawBehind {
                val y = LINE_TOP.toPx()
                val start = Offset(stop / 2f, y)
                val end = Offset(size.width - stop / 2f, y)
                drawLine(
                    Ui.Text3.copy(alpha = 0.5f), Offset(you, y), end, 1.5.dp.toPx(), StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 5.dp.toPx())),
                )
                drawLine(Sky.Dust, start, Offset(you, y), 2.dp.toPx(), StrokeCap.Round)
                for (i in story.waypoints.indices) {
                    val p = Offset(stop * (i + 0.5f), y)
                    if (i <= last) {
                        drawCircle(Sky.Dust, 4.5.dp.toPx(), p)
                    } else {
                        val next = i == last + 1
                        drawCircle(Ui.BgBottom, 5.dp.toPx(), p)
                        drawCircle(if (next) Sky.Dust else Ui.Text3, 5.dp.toPx(), p, style = Stroke(1.4.dp.toPx()))
                    }
                }
                drawYou(Offset(you, y), (time.value * 0.45f) % 1f)
            },
    ) {
        for ((i, w) in story.waypoints.withIndex()) {
            Column(
                Modifier.width(stopWidth).padding(start = 6.dp, end = 6.dp, top = LINE_TOP + 22.dp, bottom = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                SmallLabel(if (i <= last + 1) w.name else "Unseen", color = if (i == last) Sky.Dust else if (i <= last) Ui.Text2 else Ui.Text3, textAlign = TextAlign.Center, maxLines = 3)
                Text("${Fmt.n(Math.round(w.km))} km", style = MaterialTheme.typography.labelSmall, color = Ui.Text3, textAlign = TextAlign.Center)
            }
        }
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
                    Text(ch.title, style = MaterialTheme.typography.titleMedium, color = if (ch.startKm <= j.km) Ui.Text else Ui.Text3, modifier = Modifier.padding(top = 12.dp, bottom = 6.dp))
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
            Text("${Fmt.n(Math.round(w.km))} km", style = MaterialTheme.typography.bodySmall, color = Ui.Text3)
            if (lit && w.text.isNotEmpty()) SkyBody(w.text)
        }
        if (state == WpState.NEXT) {
            Canvas(Modifier.size(18.dp)) {
                drawPath(sparklePath(center.x, center.y, size.minDimension * 0.45f, 1.5.dp.toPx()), Sky.Fire)
            }
        }
    }
}