package com.ashstride.app.ui.journey

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ashstride.app.domain.Waypoint
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.celebrate.LitTitle
import com.ashstride.app.ui.celebrate.drawEmbers
import com.ashstride.app.ui.celebrate.EXIT_LIFT
import com.ashstride.app.ui.celebrate.easeInOut
import com.ashstride.app.ui.celebrate.easeOut
import com.ashstride.app.ui.celebrate.exitRoom
import com.ashstride.app.ui.celebrate.rememberStageClock
import com.ashstride.app.ui.celebrate.rise
import com.ashstride.app.ui.components.DialogButton
import com.ashstride.app.ui.components.SkyLore
import com.ashstride.app.ui.components.TrackedLabel
import com.ashstride.app.ui.components.rememberReduceMotion
import com.ashstride.app.ui.components.rememberShaderTime
import com.ashstride.app.ui.theme.Sky
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.launch

/** A place the user tapped: which one, how they stand to it, and where its picture was on the screen. */
class OpenPlace(
    val index: Int,
    val waypoint: Waypoint,
    val chapterTitle: String,
    /** The little line above the name: "You are here", "Next · 37 km to go". */
    val standing: String,
    val here: Boolean,
    val reached: Boolean,
    /** The tapped picture in the pixels of the whole window. */
    val from: Rect,
)

private const val ALL_SHOWN = 2600f

/**
 * A place, opened. The tapped picture grows out of the list until it fills the top of the screen, the lantern in it is lit and
 * its light runs over the scene, and then the name and the words rise. Back, a tap or the button sends it back into the list.
 */
@Composable
fun PlaceScene(place: OpenPlace, onClosed: () -> Unit) {
    val open = remember(place) { Animatable(0f) }
    val still = rememberReduceMotion()
    val stage = rememberStageClock(place, ALL_SHOWN, Float.MAX_VALUE)
    val seconds = rememberShaderTime()
    val scope = rememberCoroutineScope()
    val close: () -> Unit = {
        scope.launch {
            if (!still) open.animateTo(0f, tween(360, easing = FastOutSlowInEasing))
            onClosed()
        }
    }
    LaunchedEffect(place) { if (still) open.snapTo(1f) else open.animateTo(1f, tween(620, easing = FastOutSlowInEasing)) }
    BackHandler { close() }

    fun zoom() = 1.02f + 0.20f * (1f - easeOut(stage.part(150f, 2300f))) + 0.02f * sin(seconds.value * 0.25f)

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .drawBehind { drawRect(Sky.Zenith.copy(alpha = open.value)) }
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClickLabel = "Close", onClick = close),
    ) {
        val sceneHeight = maxHeight * 0.68f
        val full = with(LocalDensity.current) { Rect(0f, 0f, maxWidth.toPx(), sceneHeight.toPx()) }
        val corner = with(LocalDensity.current) { 14.dp.toPx() }
        Box(
            Modifier
                .layout { measurable, limits ->
                    val r = lerp(place.from, full, open.value)
                    val p = measurable.measure(Constraints.fixed(r.width.roundToInt().coerceAtLeast(1), r.height.roundToInt().coerceAtLeast(1)))
                    layout(limits.maxWidth, limits.maxHeight) { p.place(r.left.roundToInt(), r.top.roundToInt()) }
                }
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                    clip = true
                    shape = RoundedCornerShape(corner * (1f - open.value))
                }
                .drawWithContent {
                    drawContent()
                    val you = PlaceFrame(size, place.index, zoom()).you
                    // The light of the lantern runs out over the scene; until it gets there the place is in shadow.
                    val x = easeInOut(stage.part(250f, 1700f))
                    if (x < 1f && place.reached) {
                        val r = 30.dp.toPx() + hypot(size.width, size.height) * 1.2f * x
                        val dark = Sky.Zenith.copy(alpha = 0.72f * open.value * (1f - 0.6f * x))
                        drawRect(Brush.radialGradient(0f to Color.Transparent, 0.55f to Color.Transparent, 1f to dark, center = you, radius = r))
                    }
                    if (place.reached) {
                        val flicker = 0.9f + 0.1f * sin(seconds.value * 5.3f) * sin(seconds.value * 2.1f)
                        val r = 88.dp.toPx() * flicker
                        val lit = stage.part(200f, 900f)
                        drawCircle(Brush.radialGradient(listOf(Sky.Dust.copy(alpha = 0.42f * lit), Sky.Dust.copy(alpha = 0.12f * lit), Color.Transparent), you, r), r, you, blendMode = BlendMode.Screen)
                    }
                    // The lower edge melts into the page, and the top is darker so the clock can be read.
                    drawRect(Brush.verticalGradient(0f to Sky.Zenith.copy(alpha = 0.55f * open.value), 0.14f to Color.Transparent))
                    drawRect(Brush.verticalGradient(0f to Color.Black, 0.66f to Color.Black, 1f to Color.Black.copy(alpha = 1f - open.value)), blendMode = BlendMode.DstIn)
                },
        ) {
            PlacePicture(place.index, place.waypoint.chapterId, Modifier.fillMaxSize(), large = true, unseen = !place.reached, zoom = { zoom() })
        }
        Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = open.value * open.value }) {
            if (place.here) {
                val you = PlaceFrame(Size(size.width, sceneHeight.toPx()), place.index, zoom()).you
                drawYou(you, (seconds.value * 0.45f) % 1f, stage.part(900f, 1500f))
            }
            if (place.reached) drawEmbers(size, Sky.Dust, 0.75f * stage.part(700f, 1700f), seconds.value)
        }
        Column(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = sceneHeight - 34.dp, bottom = exitRoom())
                .fillMaxWidth()
                .graphicsLayer { alpha = open.value * open.value }
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TrackedLabel(place.standing, color = Sky.Dust, size = 12.sp, spacing = 3.sp, modifier = Modifier.rise(stage, 550f))
            LitTitle(place.waypoint.name, Sky.Dust, stage.part(700f, 1500f))
            TrackedLabel(
                "${place.chapterTitle} · ${Fmt.n(Math.round(place.waypoint.km))} km",
                size = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.rise(stage, 1150f),
            )
            if (place.waypoint.text.isNotEmpty()) SkyLore(place.waypoint.text, textAlign = TextAlign.Center, maxLines = 10, modifier = Modifier.rise(stage, 1350f))
        }
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(bottom = EXIT_LIFT)
                .graphicsLayer { alpha = open.value * open.value }
                .rise(stage, 1700f),
        ) { DialogButton("Back to the road", onClick = close, quiet = true) }
    }
}
