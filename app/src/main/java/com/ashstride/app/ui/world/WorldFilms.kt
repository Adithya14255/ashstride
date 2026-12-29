package com.ashstride.app.ui.world

import com.ashstride.app.ui.theme.Ui
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.domain.Brought
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.ashstride.app.domain.WorldBeast
import com.ashstride.app.domain.WorldTier
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.celebrate.Film
import com.ashstride.app.ui.celebrate.Lines
import com.ashstride.app.ui.celebrate.drawEmbers
import com.ashstride.app.ui.celebrate.drawGathering
import com.ashstride.app.ui.celebrate.drawRays
import com.ashstride.app.ui.celebrate.drawShock
import com.ashstride.app.ui.celebrate.drawSparks
import com.ashstride.app.ui.celebrate.easeBack
import com.ashstride.app.ui.celebrate.easeIn
import com.ashstride.app.ui.celebrate.easeOut
import com.ashstride.app.ui.components.NewArt
import com.ashstride.app.ui.components.WorldView
import com.ashstride.app.ui.components.drawMeteors
import com.ashstride.app.ui.components.rememberArt
import com.ashstride.app.ui.components.worldLight
import kotlin.math.sin

/** How large a picture of a beast is read for its page and its film, and for the small ones that circle the world. */
internal const val BEAST_LARGE = 768
internal const val BEAST_SMALL = 192

/** The first visit: all the dust of the road so far draws together, and in it is a world. */
@Composable
fun WorldBirthFilm(dust: Int, onDone: () -> Unit) {
    val beat = 2600f
    Film(
        "birth", Lines("It has always been here", "Your own world", "Every road you walked left dust. ${Fmt.n(dust)} grains of it are yours to feed.", null, null),
        worldLight(WorldTier.DUST), beat, 5600f, onDone, button = "Enter",
        behind = { s ->
            drawGathering(s.at, s.reach, s.light, s.stage.part(0f, 1700f))
            drawGathering(s.at, s.reach * 0.8f, Color.White, s.stage.part(900f, beat))
            drawRays(s.at, s.reach * 0.7f, s.light, 0.5f * easeOut(s.stage.part(beat, beat + 900f)), s.seconds.value)
        },
        before = { s ->
            val seed = s.stage.part(200f, beat)
            if (seed < 1f) drawCircle(Color.White.copy(alpha = seed), (1.5f + 5f * easeIn(seed)).dp.toPx(), s.at)
            drawShock(s.at, size.height * 0.40f, s.light, s.stage.part(beat, beat + 1300f))
        },
    ) { stage, seconds, _ ->
        WorldView(
            WorldTier.DUST,
            Modifier.fillMaxSize().graphicsLayer { val x = stage.part(beat, beat + 1700f); alpha = minOf(1f, x * 3f); scaleX = 0.05f + 0.95f * easeOut(x); scaleY = scaleX },
            growth = { 0.05f }, flash = { 1f - stage.part(beat, beat + 1500f) }, time = seconds,
        )
    }
}

/** A world too large for its size: it trembles, falls into one point of light, and opens as the next. */
@Composable
fun BreakThroughFilm(from: WorldTier, to: WorldTier, onDone: () -> Unit) {
    val beat = 2700f
    Film(
        "break-$to", Lines("Breakthrough", to.title, to.line, null, null), worldLight(to), beat, 6000f, onDone, wide = 0.92f,
        behind = { s ->
            drawGathering(s.at, s.reach, worldLight(from), s.stage.part(0f, 1500f))
            drawGathering(s.at, s.reach, s.light, s.stage.part(1200f, beat))
            drawRays(s.at, s.reach, s.light, easeOut(s.stage.part(beat, beat + 900f)) * 0.75f, s.seconds.value)
            drawEmbers(size, s.light, s.stage.part(beat, beat + 900f), s.seconds.value)
        },
        before = { s ->
            // The last moment: all of it in one point.
            val point = s.stage.part(1900f, beat)
            if (point > 0f && point < 1f) drawCircle(Color.White.copy(alpha = point), (4f + 9f * point * (0.8f + 0.2f * sin(s.stage.now * 0.06f))).dp.toPx(), s.at)
            drawShock(s.at, size.height * 0.55f, s.light, s.stage.part(beat, beat + 1500f))
            drawSparks(s.at, s.reach * 0.9f, s.light, s.stage.now - beat, 110)
        },
    ) { stage, seconds, _ ->
        if (stage.now < beat) {
            WorldView(
                from,
                Modifier.fillMaxSize().graphicsLayer {
                    val tremble = stage.part(300f, 1700f)
                    val fall = easeIn(stage.part(1700f, beat - 80f))
                    translationX = 7.dp.toPx() * tremble * sin(stage.now * 0.071f) * (1f - fall)
                    translationY = 5.dp.toPx() * tremble * sin(stage.now * 0.093f) * (1f - fall)
                    scaleX = (0.86f + 0.10f * tremble) * (1f - fall); scaleY = scaleX
                    rotationZ = -70f * fall
                    alpha = minOf(1f, stage.now / 350f)
                },
                growth = { 1f }, flash = { stage.part(300f, 1900f) }, time = seconds,
            )
        } else {
            WorldView(
                to, Modifier.fillMaxSize().graphicsLayer { val x = stage.part(beat, beat + 1900f); scaleX = 0.04f + 0.96f * easeOut(x); scaleY = scaleX; rotationZ = 26f * (1f - easeOut(x)) },
                growth = { 0f }, flash = { 1f - stage.part(beat, beat + 1700f) }, time = seconds,
            )
        }
    }
}

/** An egg opens. */
@Composable
fun HatchFilm(b: WorldBeast, onDone: () -> Unit) {
    val beat = 2500f
    val last = b.index == 11
    val art = rememberArt(NewArt.beast(b.beast.key), BEAST_LARGE)
    val light = lerp(PEARL, Color(0xFFFFE3A8), if (last) 0.6f else 0.15f)
    Film(
        "hatch-${b.beast.key}", Lines(if (last) "The last of the twelve" else "Beast ${b.index + 1} of 12", b.beast.name, if (last) "Your universe is complete." else "It lives in your world now.", "+${Fmt.n(b.xp)} XP", null),
        light, beat, 5400f, onDone, wide = 0.84f,
        behind = { s ->
            if (last) drawMeteors(s.seconds.value, 12, s.stage.part(beat, beat + 1200f))
            drawGathering(s.at, s.reach, s.light, s.stage.part(400f, beat))
            val lit = easeOut(s.stage.part(beat - 60f, beat + 800f))
            drawRays(s.at, s.reach * if (last) 1f else 0.75f, s.light, lit * 0.7f, s.seconds.value)
            drawEmbers(size, s.light, lit, s.seconds.value)
        },
        before = { s ->
            drawShock(s.at, size.height * 0.46f, s.light, s.stage.part(beat, beat + 1300f))
            drawSparks(s.at, s.reach * 0.8f, s.light, s.stage.now - beat, if (last) 130 else 80)
        },
    ) { stage, seconds, _ ->
        Canvas(Modifier.fillMaxSize()) {
            if (stage.now < beat) {
                val x = stage.part(0f, beat - 200f)
                val come = easeOut(stage.part(0f, 500f))
                val shake = x * x * 6.dp.toPx() * sin(stage.now * 0.085f)
                drawEgg(b.beast, center + Offset(shake, 0f), size.minDimension * 0.30f * come, 0.25f + 0.75f * x, seconds.value)
            } else {
                val x = stage.part(beat, beat + 1100f)
                drawBeast(art, center + Offset(0f, 4.dp.toPx() * sin(seconds.value * 0.9f)), size.minDimension * (0.35f + 0.65f * easeBack(x)), minOf(1f, x * 3f), 1.6f)
            }
        }
    }
}

/** Your companion comes with a light that it found, and it opens. */
@Composable
fun GiftFilm(b: WorldBeast, found: Brought, onDone: () -> Unit) {
    val beat = 1500f
    val art = rememberArt(NewArt.beast(b.beast.key), BEAST_LARGE)
    Film(
        "gift-${found.atMs}-${found.date}", Lines("A gift from ${b.beast.name.replaceFirst("The ", "the ")}", bounty(found.xp, found.dust, found.honor), "Found while it walked with you.", null, null),
        Ui.Gold, beat, 3800f, onDone, wide = 0.84f,
        behind = { s ->
            drawGathering(s.at, s.reach, s.light, s.stage.part(100f, beat))
            val lit = easeOut(s.stage.part(beat - 60f, beat + 700f))
            drawRays(s.at, s.reach * 0.75f, s.light, lit * 0.6f, s.seconds.value)
            drawEmbers(size, s.light, lit, s.seconds.value)
        },
        before = { s ->
            // The light it carries grows until it opens.
            val x = s.stage.part(0f, beat)
            if (x < 1f) {
                val r = (6f + 20f * easeIn(x)).dp.toPx()
                drawCircle(Brush.radialGradient(listOf(s.light.copy(alpha = 0.7f * x), Color.Transparent), s.at, r * 2.6f), r * 2.6f, s.at)
                drawPath(sparklePath(s.at.x, s.at.y, r * 1.3f, r * 0.38f), Color.White)
            }
            drawShock(s.at, size.height * 0.42f, s.light, s.stage.part(beat, beat + 1200f))
            drawSparks(s.at, s.reach * 0.75f, s.light, s.stage.now - beat, 70)
        },
    ) { stage, seconds, _ ->
        Canvas(Modifier.fillMaxSize()) {
            val come = stage.part(0f, 900f)
            val awake = stage.part(beat, beat + 700f)
            drawBeast(art, center + Offset(0f, 4.dp.toPx() * sin(seconds.value * 0.9f)), size.minDimension * (0.80f + 0.15f * easeOut(awake)), 0.25f * easeOut(come) + 0.75f * awake, 0.4f + 1.2f * awake)
        }
    }
}
