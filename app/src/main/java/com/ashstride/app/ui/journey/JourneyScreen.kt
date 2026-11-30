package com.ashstride.app.ui.journey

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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashstride.app.AshstrideApp
import com.ashstride.app.domain.JourneyPosition
import com.ashstride.app.domain.Story
import com.ashstride.app.domain.Waypoint
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.components.FlameShapes
import com.ashstride.app.ui.components.SerifNumber
import com.ashstride.app.ui.components.SkyHair
import com.ashstride.app.ui.components.TrackedLabel
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.components.ScreenHeader
import com.ashstride.app.ui.theme.Sky

private enum class WpState { REACHED, NEXT, FAR }

@Composable
fun JourneyScreen(app: AshstrideApp, contentPadding: PaddingValues, onGoalClick: () -> Unit) {
    val model = app.model
    val journey by model.journey.collectAsStateWithLifecycle()
    val goal by model.goal.collectAsStateWithLifecycle()
    val story = model.story
    var lore by remember { mutableStateOf<Waypoint?>(null) }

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
            Canvas(Modifier.fillMaxWidth().height(150.dp)) {
                drawChapterPanorama(j.chapter.id, fogged = false)
            }
            Text(
                j.chapter.intro,
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic),
                color = Sky.Muted,
            )
            SkyHair()
            TrackedLabel("The road", color = Sky.Dust)
            RoadStrip(story, j)
            SkyHair()
            Trail(story, j) { lore = it }
        }
        Spacer(Modifier.height(8.dp))
    }

    val w = lore
    if (w != null) {
        AlertDialog(
            onDismissRequest = { lore = null },
            title = { Text(w.name, fontFamily = FontFamily.Serif) },
            text = { Text(w.text, fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic) },
            confirmButton = { TextButton(onClick = { lore = null }) { Text("Close") } },
        )
    }
}

@Composable
private fun JourneyHeader(story: Story, j: JourneyPosition) {
    Text(story.title, style = MaterialTheme.typography.labelLarge, color = Sky.Dust, letterSpacing = 2.sp)
    SerifNumber("${Fmt.n(Math.round(j.km))} km", 38.sp, color = Sky.Bright)
    Text(
        "${(j.fraction * 100f).toInt()}% of ${Fmt.n(Math.round(j.routeKm))} km",
        style = MaterialTheme.typography.bodySmall,
        color = Sky.Muted,
    )
    TrackedLabel(j.chapter.title.uppercase(), color = Sky.Fire)
    val next = j.next
    Text(
        if (next != null) "You are here — ${Fmt.n(Math.round(j.kmToNext))} km to ${next.name}"
        else "You have reached the end of the road.",
        style = MaterialTheme.typography.titleSmall,
        color = Sky.Silver,
    )
}

@Composable
private fun RoadStrip(story: Story, j: JourneyPosition) {
    val scroll = rememberScrollState()
    val roadW = (24 * 28).dp
    Canvas(
        Modifier
            .fillMaxWidth()
            .horizontalScroll(scroll)
            .width(roadW)
            .height(72.dp),
    ) {
        val n = story.waypoints.size
        val step = size.width / (n + 1)
        val y = size.height * 0.55f
        val pathDone = androidx.compose.ui.graphics.Path()
        val pathAhead = androidx.compose.ui.graphics.Path()
        var startedDone = false
        var startedAhead = false
        var lastReachedX = step * 0.5f
        for (i in 0 until n) {
            val x = step * (i + 1)
            val reached = story.waypoints[i].km <= j.km
            if (reached) {
                if (!startedDone) {
                    pathDone.moveTo(step * 0.5f, y)
                    startedDone = true
                }
                pathDone.lineTo(x, y)
                lastReachedX = x
            } else {
                if (!startedAhead) {
                    pathAhead.moveTo(if (startedDone) lastReachedX else step * 0.5f, y)
                    startedAhead = true
                }
                pathAhead.lineTo(x, y)
            }
            val fill = when {
                reached -> Sky.Dust
                j.next?.km == story.waypoints[i].km -> Color.Transparent
                else -> Sky.Muted.copy(alpha = 0.35f)
            }
            if (j.next?.km == story.waypoints[i].km) {
                drawCircle(Sky.Dust, 7.dp.toPx(), Offset(x, y), style = Stroke(2.dp.toPx()))
            } else {
                drawCircle(fill, if (reached) 5.dp.toPx() else 3.dp.toPx(), Offset(x, y))
            }
            if (j.next?.km == story.waypoints[i].km) {
                val lh = 16.dp.toPx()
                drawPath(
                    FlameShapes.silhouetteIn(x - lh * 0.35f, y - lh * 1.1f, lh * 0.7f, lh),
                    Sky.Fire.copy(alpha = 0.9f),
                )
            }
        }
        drawPath(pathDone, Sky.Dust, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        drawPath(
            pathAhead,
            Sky.Muted.copy(alpha = 0.5f),
            style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))),
        )
    }
}

@Composable
private fun Trail(story: Story, j: JourneyPosition, onPlace: (Waypoint) -> Unit) {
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
                    Canvas(Modifier.fillMaxWidth().height(64.dp)) {
                        drawChapterPanorama(ch.id, fogged = ch.startKm > j.km)
                    }
                }
            }
            WaypointRow(w, state, index, onPlace)
        }
    }
}

@Composable
private fun WaypointRow(w: Waypoint, state: WpState, index: Int, onPlace: (Waypoint) -> Unit) {
    val lit = state != WpState.FAR
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = lit, onClick = { onPlace(w) })
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(52.dp, 40.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                drawWaypointGlyph(index, unseen = state == WpState.FAR)
            }
        }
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
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Serif, fontStyle = FontStyle.Italic),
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