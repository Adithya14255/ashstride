package com.ashstride.app.ui.celebrate

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ashstride.app.domain.Constellations
import com.ashstride.app.ui.components.BeastPlace
import com.ashstride.app.ui.components.Glow
import com.ashstride.app.ui.components.LightRun
import com.ashstride.app.ui.components.SerifNumber
import com.ashstride.app.ui.components.SmallLabel
import com.ashstride.app.ui.components.drawLightRun
import com.ashstride.app.ui.components.drawLitBeast
import com.ashstride.app.ui.components.drawShed
import com.ashstride.app.ui.components.rememberBeastProgram
import com.ashstride.app.ui.components.rememberLitBeast
import com.ashstride.app.ui.theme.Accent
import kotlin.math.pow
import kotlin.math.sin

private const val SETS_OFF = 450f
private const val CLOSES = 3500f
private const val RESTS = 5600f

/**
 * A month of which every day was kept. A light sets off at the first day and runs along the animal, one star after the other; when it reaches
 * the last day the outline is closed, light floods into the animal from there, and it stays alive for as long as the page is open.
 */
@Composable
fun MonthLitScene(c: Celebration.MonthLit, onDone: () -> Unit) {
    val tones = remember { Accent.tones(Accent.mid) }
    val beast = Constellations.forMonth(c.month.monthValue)
    val days = c.month.lengthOfMonth()
    val run = remember(c) { LightRun(beast, days) }
    val lit = rememberLitBeast(beast.key, 1600, rememberBeastProgram())
    Film(
        c, wordsFor(c), tones.hot, beat = CLOSES, end = 6800f, onDone = onDone, wide = 0.90f,
        behind = { s ->
            val awake = easeOut(s.stage.part(CLOSES, CLOSES + 1500f))
            drawRays(s.at, s.reach * 0.95f, tones.mid, awake * 0.45f, s.seconds.value)
            drawEmbers(size, tones.hot, awake, s.seconds.value)
        },
        before = { s ->
            val seconds = s.seconds.value
            val come = easeOut(s.stage.part(0f, 700f))
            val x = s.stage.part(SETS_OFF, CLOSES).pow(1.25f)
            val flood = easeInOut(s.stage.part(CLOSES - 40f, CLOSES + 1500f))
            // It comes slowly nearer while the light runs, and the blow of the light pushes it out a little further before it settles.
            val push = 0.90f + 0.10f * easeInOut(s.stage.part(0f, CLOSES)) + 0.055f * sin((s.stage.part(CLOSES, CLOSES + 1100f) * Math.PI).toFloat()) * (1f - 0.4f * s.stage.part(CLOSES, CLOSES + 1100f))
            val breath = 1f + 0.010f * sin(seconds * 1.1f) * flood
            val stand = BeastPlace(beast, s.at, s.radius * 2f * push * breath)
            val unit = s.radius / 170f
            val last = stand.of(run.stars.last())
            if (lit != null) {
                val sheen = if (flood < 1f) -1f else ((seconds * 0.22f) % 1.6f) * 1.25f - 0.2f
                drawLitBeast(lit, stand.middle, stand.side, tones, seconds, flood, run.stars.last(), ghost = 0.20f * come, sheen = sheen, glow = 0.86f + 0.14f * sin(seconds * 1.4f))
            }
            val fade = 1f - 0.62f * easeOut(s.stage.part(CLOSES + 300f, CLOSES + 1900f))
            // The days wait as faint points.
            for (p in run.stars) drawCircle(tones.hot.copy(alpha = 0.34f * come * (1f - flood)), 1.6f * unit, stand.of(p))
            drawLightRun(run, x, tones, unit, c.mended, fade, seconds, dust = 130, place = stand::of)
            drawShed(run, s.stage.part(CLOSES, CLOSES + 2300f), tones, unit, 240, stand::of)
            drawShock(last, s.reach * 1.05f, tones.hot, s.stage.part(CLOSES, CLOSES + 1500f))
            // Later the light goes round again, quietly.
            if (s.stage.now >= RESTS) {
                val u = (seconds * 0.16f) % 1.5f
                if (u < 1f) {
                    val o = stand.of(run.at(u))
                    drawCircle(Glow.radial(listOf(Color.White.copy(alpha = 0.8f), tones.hot.copy(alpha = 0.28f), Color.Transparent), o, 15f * unit), 15f * unit, o)
                }
            }
        },
    ) { stage, _, _ ->
        val counting by remember(stage) { derivedStateOf { stage.now < CLOSES } }
        if (counting) {
            val day by remember(stage) { derivedStateOf { (1 + stage.part(SETS_OFF, CLOSES).pow(1.25f) * (days - 1)).toInt() } }
            Column(
                Modifier.align(Alignment.BottomCenter).offset(y = 92.dp).graphicsLayer { alpha = stage.part(200f, 700f) * (1f - stage.part(CLOSES - 200f, CLOSES)) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                SerifNumber("$day", 44.sp, color = lerp(Color.White, tones.hot, 0.25f))
                SmallLabel("of $days days")
            }
        }
    }
}

