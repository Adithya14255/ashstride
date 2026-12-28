package com.ashstride.app.ui.celebrate

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.ashstride.app.ui.components.AshButton
import com.ashstride.app.ui.components.StarfieldBackground
import com.ashstride.app.ui.components.drawComet
import com.ashstride.app.ui.components.drawMeteors
import com.ashstride.app.ui.components.rememberShaderTime
import com.ashstride.app.ui.theme.Sky
import kotlinx.coroutines.launch

/** What a film knows while it draws: its clock, the seconds since it opened, where its subject stands and how large that is. */
internal class Shot(val stage: StageClock, val seconds: State<Float>, val at: Offset, val radius: Float, val reach: Float, val light: Color)

/**
 * A short film with a title: the stage, the words that light up at [beat] and the button that leaves. [behind] and [before] paint under
 * and over the [subject], which stands in a square of its own.
 */
@Composable
internal fun Film(
    id: Any,
    words: Lines,
    light: Color,
    beat: Float,
    end: Float,
    onDone: () -> Unit,
    button: String = "Continue",
    wide: Float = 0.80f,
    behind: DrawScope.(Shot) -> Unit = {},
    before: DrawScope.(Shot) -> Unit = {},
    subject: @Composable BoxScope.(StageClock, State<Float>, Dp) -> Unit = { _, _, _ -> },
) {
    val stage = rememberStageClock(id, end, beat)
    val seconds = rememberShaderTime()
    val scope = rememberCoroutineScope()
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Sky.Zenith)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { scope.launch { stage.finish() } },
    ) {
        StarfieldBackground(Modifier.fillMaxSize())
        val height = remember(id) { mutableIntStateOf(0) }
        val want = minOf(maxWidth * wide, maxHeight * 0.42f, 420.dp)
        val room = prizeRoom(want, maxHeight, maxHeight - exitRoom(), clockRoom(), 18.dp, with(LocalDensity.current) { height.intValue.toDp() })
        fun DrawScope.shot() = Shot(stage, seconds, Offset(size.width / 2f, room.middle.toPx()), room.prize.toPx() / 2f, maxOf(size.width, size.height) * 0.62f, light)
        Canvas(Modifier.fillMaxSize()) { behind(shot()) }
        Box(Modifier.align(Alignment.TopCenter).offset(y = room.middle - room.prize / 2).size(room.prize), contentAlignment = Alignment.Center) {
            subject(stage, seconds, room.prize)
        }
        Canvas(Modifier.fillMaxSize()) { before(shot()) }
        StageWords(room.top, room.most, height) { StageText(words, light, stage, beat + 500f) }
        AshButton(
            button,
            onClick = onDone,
            color = light,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(bottom = EXIT_LIFT)
                .rise(stage, beat + 1600f),
        )
    }
}

private val COMET_LIGHT = Color(0xFFCDB8FF)

/** A great comet crosses the sky; where it passes, the meteors begin to fall. */
@Composable
fun MeteorBeginScene(c: Celebration.MeteorBegins, onDone: () -> Unit) {
    Film(
        c, wordsFor(c), COMET_LIGHT, beat = 1500f, end = 4300f, onDone = onDone, button = "Let's walk",
        behind = { s ->
            val x = easeOut(s.stage.part(0f, 1500f))
            val come = easeOut(s.stage.part(0f, 500f))
            val rest = s.at + Offset(-s.radius * 0.30f, s.radius * 0.24f)
            val from = Offset(size.width * 1.35f, s.at.y - size.height * 0.36f)
            drawMeteors(s.seconds.value, 16, s.stage.part(1300f, 2500f), floor = 0.56f)
            drawComet(from, rest, x, come, grow = 0.9f + 0.5f * x)
        },
        before = { s ->
            drawShock(s.at + Offset(-s.radius * 0.30f, s.radius * 0.24f), size.height * 0.40f, s.light, s.stage.part(1500f, 2900f))
        },
    )
}

/** When it is over: every meteor falls into one light, and what it brought stands under it. */
@Composable
fun MeteorEndScene(c: Celebration.MeteorBrought, onDone: () -> Unit) {
    val count = 1400f
    Film(
        c, wordsFor(c), COMET_LIGHT, beat = count, end = 4300f, onDone = onDone, wide = 0.62f,
        behind = { s ->
            drawMeteors(s.seconds.value, 9, 1f - s.stage.part(600f, 2600f) * 0.75f, floor = 0.50f)
            drawGathering(s.at, s.reach, s.light, s.stage.part(0f, count))
            val lit = easeOut(s.stage.part(count - 60f, count + 700f))
            drawRays(s.at, s.reach * 0.8f, s.light, lit * 0.8f, s.seconds.value)
            drawComet(s.at + Offset(size.width, -size.height * 0.25f), s.at, 1f, lit, grow = 0.75f)
            drawEmbers(size, s.light, lit, s.seconds.value)
        },
        before = { s ->
            drawShock(s.at, size.height * 0.42f, s.light, s.stage.part(count, count + 1200f))
            drawSparks(s.at, s.reach * 0.7f, lerp(s.light, Color.White, 0.3f), s.stage.now - count, 90)
        },
    )
}
