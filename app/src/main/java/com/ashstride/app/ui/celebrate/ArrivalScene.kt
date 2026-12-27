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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.components.AshButton
import com.ashstride.app.ui.components.SerifNumber
import com.ashstride.app.ui.components.SkyLore
import com.ashstride.app.ui.components.TrackedLabel
import com.ashstride.app.ui.components.rememberShaderTime
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.journey.PlaceFrame
import com.ashstride.app.ui.journey.PlacePicture
import com.ashstride.app.ui.journey.drawYou
import com.ashstride.app.ui.theme.Sky
import kotlin.math.hypot
import kotlinx.coroutines.launch

/** When the walker's light gets there and the place opens out of the dark. */
private const val ARRIVE = 2100f
private const val DONE = 5200f

/**
 * Reaching a place. The screen starts dark with only the traveller's lantern on it. It comes up the road while the kilometres
 * count, and where it stops the light opens and the place is there, with the lantern standing in the picture.
 */
@Composable
fun ArrivalScene(c: Celebration.WaypointReached, onDone: () -> Unit) {
    val stage = rememberStageClock(c, DONE, ARRIVE)
    val seconds = rememberShaderTime()
    val scope = rememberCoroutineScope()

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Sky.Zenith)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { scope.launch { stage.finish() } },
    ) {
        val sceneHeight = maxHeight * 0.60f
        Box(
            Modifier
                .fillMaxWidth()
                .height(sceneHeight)
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                    alpha = if (stage.now < ARRIVE) 0f else 1f
                }
                .drawWithContent {
                    drawContent()
                    // Only what the light has reached is shown, and the lower edge melts into the dark.
                    val you = PlaceFrame(size, c.index).you
                    val x = easeInOut(stage.part(ARRIVE, ARRIVE + 1500f))
                    if (x < 1f) {
                        val r = 24.dp.toPx() + hypot(size.width, size.height) * 1.25f * x
                        drawRect(Brush.radialGradient(0f to Color.Black, 0.62f to Color.Black, 1f to Color.Transparent, center = you, radius = r), blendMode = BlendMode.DstIn)
                    }
                    drawRect(Brush.verticalGradient(0f to Color.Black, 0.72f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
                },
        ) {
            // Keeps creeping closer, very slowly, for as long as the screen is open.
            PlacePicture(c.index, c.waypoint.chapterId, Modifier.fillMaxSize(), large = true, zoom = {
                1f + 0.16f * (1f - easeOut(stage.part(ARRIVE, ARRIVE + 2600f)))
            })
        }
        Canvas(Modifier.fillMaxSize()) {
            val scene = Size(size.width, sceneHeight.toPx())
            val zoom = 1f + 0.16f * (1f - easeOut(stage.part(ARRIVE, ARRIVE + 2600f)))
            val you = PlaceFrame(scene, c.index, if (stage.now < ARRIVE) 1.16f else zoom).you
            drawRoad(you, stage, seconds.value)
            drawShock(you, size.height * 0.40f, Sky.Dust, stage.part(ARRIVE, ARRIVE + 1100f))
            drawSparks(you, size.width * 0.55f, Sky.Dust, stage.now - ARRIVE, 48)
            val here = stage.part(ARRIVE + 900f, ARRIVE + 1500f)
            if (here > 0f) drawYou(you, (seconds.value * 0.45f) % 1f, here)
            drawEmbers(size, Sky.Dust, 0.7f * here, seconds.value)
        }
        // The kilometres, counting up while the light walks. They stand on the right, where the road never goes.
        val gone = 1f - stage.part(ARRIVE - 150f, ARRIVE + 250f)
        if (gone > 0f) {
            val walked = easeInOut(stage.part(150f, ARRIVE - 100f))
            Column(
                Modifier.align(Alignment.BottomEnd).padding(end = 28.dp, bottom = maxHeight * 0.17f).graphicsLayer { alpha = gone * stage.part(0f, 350f) },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SerifNumber("${Fmt.n(Math.round(c.fromKm + (c.waypoint.km - c.fromKm) * walked))} km", 44.sp)
                TrackedLabel("On the road", color = Sky.Dust, size = 11.sp, spacing = 3.sp)
            }
        }
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = sceneHeight - 26.dp, bottom = exitRoom())
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val from = ARRIVE + 1100f
            TrackedLabel("You have arrived", color = Sky.Dust, size = 12.sp, spacing = 3.sp, modifier = Modifier.rise(stage, from))
            LitTitle(c.waypoint.name, Sky.Dust, stage.part(from + 150f, from + 950f))
            TrackedLabel(
                "${c.chapterTitle} · ${Fmt.n(Math.round(c.waypoint.km))} km",
                size = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.rise(stage, from + 650f),
            )
            if (c.waypoint.text.isNotEmpty()) SkyLore(c.waypoint.text, textAlign = TextAlign.Center, maxLines = 8, modifier = Modifier.rise(stage, from + 850f))
        }
        AshButton(
            "Continue",
            onClick = onDone,
            color = Sky.Dust,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(bottom = EXIT_LIFT)
                .rise(stage, ARRIVE + 2300f),
        )
    }
}

/** The road up to [you]: footsteps of light left behind the lantern, and the lantern itself. */
private fun DrawScope.drawRoad(you: Offset, stage: StageClock, seconds: Float) {
    val fade = 1f - stage.part(ARRIVE, ARRIVE + 900f)
    if (fade <= 0f) return
    val a = Offset(-0.05f * size.width, size.height * 0.98f)
    val b = Offset(size.width * 0.92f, size.height * 0.86f)
    val d = Offset(size.width * 0.05f, size.height * 0.66f)
    fun road(u: Float): Offset {
        val v = 1f - u
        val p = v * v * v; val q = 3f * v * v * u; val r = 3f * v * u * u; val s = u * u * u
        return Offset(p * a.x + q * b.x + r * d.x + s * you.x, p * a.y + q * b.y + r * d.y + s * you.y)
    }
    val walked = easeInOut(stage.part(0f, ARRIVE - 60f))
    val steps = 46
    for (i in 1..steps) {
        val u = i / steps.toFloat()
        val p = road(u)
        val near = 1.6f - 0.9f * u // the far end of the road is smaller
        if (u <= walked) {
            val fresh = (1f - (walked - u) * 2.2f).coerceIn(0.18f, 1f) * fade
            drawCircle(Sky.Dust.copy(alpha = 0.22f * fresh), 5.dp.toPx() * near, p)
            drawCircle(Sky.Dust.copy(alpha = 0.95f * fresh), 1.7.dp.toPx() * near, p)
        } else {
            drawCircle(Sky.Muted.copy(alpha = 0.28f * fade * stage.part(0f, 400f)), 1.1.dp.toPx() * near, p)
        }
    }
    if (stage.now < ARRIVE) {
        val p = road(walked)
        val swell = 0.92f + 0.08f * kotlin.math.sin(seconds * 9f) + 1.2f * easeIn(stage.part(ARRIVE - 500f, ARRIVE))
        val r = 64.dp.toPx() * swell
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.85f), Sky.Dust.copy(alpha = 0.40f), Color.Transparent), p, r), r, p)
        drawPath(sparklePath(p.x, p.y, 13.dp.toPx() * swell, 3.6.dp.toPx() * swell), Color.White)
    }
}
