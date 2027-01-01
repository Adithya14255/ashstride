package com.ashstride.app.ui.celebrate

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ashstride.app.domain.BadgeKind
import com.ashstride.app.domain.ChallengeText
import com.ashstride.app.domain.Constellations
import com.ashstride.app.domain.FlameEngine
import com.ashstride.app.domain.MenderRules
import com.ashstride.app.domain.MeteorRules
import com.ashstride.app.domain.RewardRules
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.components.AshButton
import com.ashstride.app.ui.components.BadgeArt
import com.ashstride.app.ui.components.FlameView
import com.ashstride.app.ui.components.Glow
import com.ashstride.app.ui.components.SkyBody
import com.ashstride.app.ui.components.SmallLabel
import com.ashstride.app.ui.components.flameColors
import com.ashstride.app.ui.components.flameName
import com.ashstride.app.ui.components.rememberShaderTime
import com.ashstride.app.ui.components.rimColor
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.components.tierColor
import com.ashstride.app.ui.rememberSafeScope
import com.ashstride.app.ui.theme.DisplaySerif
import com.ashstride.app.ui.theme.Gold
import com.ashstride.app.ui.theme.Sky
import com.ashstride.app.ui.theme.Ui
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

/** The moment everything gathers for: the flash, the thump and the prize. */
private const val BEAT = 820f
private const val END = 3300f

/** The words of one celebration, top to bottom. */
internal class Lines(val over: String, val title: String, val sub: String, val prize: String?, val note: String?)

internal fun wordsFor(c: Celebration): Lines = when (c) {
    is Celebration.LevelUp -> Lines(if (c.tierChanged) "A new rank" else "Level up", c.level.rankTitle, "Level ${Fmt.n(c.level.level)}", null, null)
    is Celebration.FlameStage -> Lines(
        if (c.info.star >= FlameEngine.FIRST_FORM) "A new form of the black hole" else "A new star has lit",
        flameName(c.info), "${Fmt.n(c.streak)} day streak", null, null,
    )
    is Celebration.ChallengeWon -> Lines("Vigil complete", ChallengeText.title(c.challenge), ChallengeText.tierName(c.challenge.tier), ChallengeText.rewardText(c.challenge), null)
    is Celebration.FeatEarned -> Lines("Great feat", c.record.def.title, c.record.def.description, "+${Fmt.n(c.record.def.honor)} honor", "Honor buys Mender shards at the observatory.")
    is Celebration.FeatsFound -> Lines(
        "Look what you had done", "${Fmt.n(c.records.size)} new badges", "for great feats of your past", "+${Fmt.n(c.records.sumOf { it.honorEarned })} honor", "You find them all under Badges in your profile.",
    )
    is Celebration.ShardsEarned -> {
        val whole = c.reward.shards >= MenderRules.SHARDS_PER_MENDER
        Lines(if (whole) "A Mender is yours" else if (c.reward.shards == 1) "Shard earned" else "Shards earned", c.reward.title, c.reward.detail, "+" + RewardRules.menderText(c.reward.shards), null)
    }
    is Celebration.WaypointReached -> Lines("You have arrived", c.waypoint.name, c.chapterTitle, null, null)
    is Celebration.MonthLit -> Lines(
        "Fully lit", Constellations.forMonth(c.month.monthValue).name, "All ${c.month.lengthOfMonth()} days of ${DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()).format(c.month)}",
        if (c.mended.isEmpty()) "Not one missed" else null, null,
    )
    is Celebration.MeteorBegins -> if (c.shower.gentle) Lines("The comet falls by itself", "Gentle shower", "${MeteorRules.worth(true)}.", null, "It lasts until nine this evening.")
    else Lines("Your comet falls", "Meteor shower", "${MeteorRules.worth(false)}.", null, "It lasts two hours. Go for a walk!")
    is Celebration.MeteorBrought -> Lines("The shower is over", "+${Fmt.n(c.xp)} XP", "from ${Fmt.n(c.steps)} steps among the meteors", "+${Fmt.n(c.dust)} world dust", null)
}

internal fun accentFor(c: Celebration): Color = when (c) {
    is Celebration.LevelUp -> tierColor(c.level.tier)
    is Celebration.FlameStage -> flameColors(c.info).mid
    is Celebration.ChallengeWon -> rimColor(c.challenge.rim)
    is Celebration.FeatEarned -> rimColor(c.record.def.rim)
    is Celebration.FeatsFound -> rimColor(c.finest.def.rim)
    else -> Gold
}

/**
 * Something earned. Light drifts in from the dark and winds down to a point; at the beat it flashes, a ring of light runs out,
 * sparks fly and the prize is there. Each kind of prize arrives in its own way (levels and ranks have [RankScene]): a star
 * ignites, a feat is struck like a stamp, a vigil's stars join into a constellation and shards fly together.
 */
@Composable
fun MedalScene(c: Celebration, onDone: () -> Unit) {
    val stage = rememberStageClock(c, END, BEAT)
    val seconds = rememberShaderTime()
    val scope = rememberSafeScope()
    val accent = remember(c) { accentFor(c) }
    val light = lerp(accent, Color.White, 0.45f)
    val words = remember(c) { wordsFor(c) }

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .background(Sky.Zenith)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { scope.launch { stage.finish() } },
    ) {
        val height = remember(c) { mutableIntStateOf(0) }
        val want = minOf(maxWidth * 0.62f, maxHeight * 0.34f, 300.dp)
        val gap = (if (c is Celebration.ChallengeWon) want * 0.15f else 0.dp) + 22.dp
        val room = prizeRoom(want, maxHeight, maxHeight - exitRoom(), clockRoom(), gap, with(LocalDensity.current) { height.intValue.toDp() })
        val prize = room.prize
        val middle = room.middle
        Canvas(Modifier.fillMaxSize()) {
            val at = Offset(size.width / 2f, middle.toPx())
            val reach = maxOf(size.width, size.height) * 0.62f
            val lit = easeOut(stage.part(BEAT - 60f, BEAT + 700f))
            drawRect(Glow.radial(listOf(accent.copy(alpha = 0.10f + 0.24f * lit), accent.copy(alpha = 0.07f * lit), Color.Transparent), at, reach * 1.1f))
            drawRays(at, reach * 0.95f, light, lit * 0.9f, seconds.value)
            drawEmbers(size, light, lit, seconds.value)
            drawGathering(at, reach, light, stage.part(0f, BEAT))
            // The seed of light grows as the rest falls into it.
            val seed = stage.part(150f, BEAT)
            if (seed > 0f && stage.now < BEAT) {
                val r = (8f + 46f * easeIn(seed)).dp.toPx() * (0.94f + 0.06f * sin(stage.now * 0.05f))
                drawCircle(Glow.radial(listOf(Color.White, light.copy(alpha = 0.6f), Color.Transparent), at, r), r, at)
            }
            drawExtras(c, stage, at, prize.toPx() / 2f, light)
            drawSparks(at, reach * 0.8f, light, stage.now - BEAT, if (c is Celebration.FlameStage) 110 else 72)
        }
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = middle - prize / 2)
                .size(prize)
                .graphicsLayer {
                    val x = stage.part(BEAT, BEAT + 640f)
                    alpha = if (stage.now < BEAT) 0f else minOf(1f, x * 6f)
                    cameraDistance = 14f * density
                    when (c) {
                        is Celebration.ChallengeWon -> {
                            rotationY = 540f * (1f - easeOut(stage.part(BEAT, BEAT + 1150f)))
                            scaleX = easeBack(x); scaleY = scaleX
                        }
                        is Celebration.FeatEarned, is Celebration.FeatsFound -> {
                            // Struck like a stamp: falls from close to the eye, then a short tremble.
                            val fall = stage.part(BEAT, BEAT + 190f)
                            val shake = 1f - stage.part(BEAT + 190f, BEAT + 620f)
                            scaleX = 2.7f - 1.7f * easeIn(fall) + (if (fall >= 1f) 0.05f * shake * sin(stage.now * 0.045f) else 0f); scaleY = scaleX
                            rotationZ = -16f * (1f - easeIn(fall))
                        }
                        is Celebration.FlameStage -> { scaleX = 0.1f + 0.9f * easeBack(stage.part(BEAT, BEAT + 900f)); scaleY = scaleX }
                        else -> { scaleX = easeBack(x); scaleY = scaleX }
                    }
                }
                .then(if (c is Celebration.FlameStage) Modifier else Modifier.glint { stage.part(BEAT + 1050f, BEAT + 1750f) }),
            contentAlignment = Alignment.Center,
        ) {
            when (c) {
                is Celebration.FlameStage -> FlameView(c.info, Modifier.fillMaxSize())
                is Celebration.ChallengeWon -> BadgeArt(BadgeKind.CHALLENGE, c.challenge.rim, "", stitched = false, badgeSize = prize)
                is Celebration.FeatEarned -> BadgeArt(BadgeKind.FEAT, c.record.def.rim, c.record.def.glyph, stitched = false, badgeSize = prize)
                is Celebration.FeatsFound -> BadgeArt(BadgeKind.FEAT, c.finest.def.rim, c.finest.def.glyph, stitched = false, badgeSize = prize)
                is Celebration.ShardsEarned -> Canvas(Modifier.fillMaxSize()) { drawShards(c.reward.shards, stage.part(BEAT, BEAT + 1100f)) }
                is Celebration.LevelUp, is Celebration.WaypointReached, is Celebration.MeteorBegins, is Celebration.MeteorBrought, is Celebration.MonthLit -> Unit
            }
        }
        // The flash and its rings go over the prize, so it seems to come out of the light.
        Canvas(Modifier.fillMaxSize()) {
            val at = Offset(size.width / 2f, middle.toPx())
            val hit = if (c is Celebration.FeatEarned || c is Celebration.FeatsFound) BEAT + 170f else BEAT
            drawShock(at, size.height * 0.46f, light, stage.part(hit, hit + 1200f))
        }
        StageWords(room.top, room.most, height) {
            StageText(words, light, stage, BEAT + 450f)
        }
        AshButton(
            "Continue",
            onClick = onDone,
            color = accent,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(bottom = EXIT_LIFT)
                .rise(stage, BEAT + 1500f),
        )
    }
}

/** Fades and lifts into place at [from] on the clock. */
internal fun Modifier.rise(stage: StageClock, from: Float): Modifier = graphicsLayer {
    val x = easeOut(stage.part(from, from + 520f))
    alpha = x
    translationY = 18.dp.toPx() * (1f - x)
}

/** The lines under a prize or a place, one after another; the name lights up letter by letter. */
@Composable
internal fun StageText(words: Lines, light: Color, stage: StageClock, from: Float) {
    SmallLabel(words.over, color = light, textAlign = TextAlign.Center, modifier = Modifier.rise(stage, from))
    LitTitle(words.title, light, stage.part(from + 150f, from + 950f))
    if (words.sub.isNotEmpty()) SkyBody(words.sub, color = Ui.Text2, textAlign = TextAlign.Center, modifier = Modifier.rise(stage, from + 600f))
    if (words.prize != null) {
        Text(
            words.prize,
            fontFamily = DisplaySerif, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp, color = Ui.Gold, textAlign = TextAlign.Center,
            modifier = Modifier.rise(stage, from + 800f),
        )
    }
    if (words.note != null) SkyBody(words.note, color = Ui.Text3, textAlign = TextAlign.Center, modifier = Modifier.rise(stage, from + 950f))
}

/** A serif name whose letters come alight from left to right as [x] goes from 0 to 1. */
@Composable
internal fun LitTitle(text: String, light: Color, x: Float) {
    val line = buildAnnotatedString {
        for (i in text.indices) {
            val u = (x * (text.length + 7f) - i) / 7f
            val a = u.coerceIn(0f, 1f)
            // Each letter passes through the accent colour on its way to white.
            withStyle(SpanStyle(color = lerp(light, Ui.Text, easeInOut(a)).copy(alpha = a))) { append(text[i]) }
        }
    }
    // A name that is only a little too long is set smaller, so that it stays on one line; a longer one is broken in two.
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        val room = constraints.maxWidth
        val size = remember(text, room, LocalDensity.current) {
            val wide = measurer.measure(text, TextStyle(fontFamily = DisplaySerif, fontWeight = FontWeight.Medium, fontSize = 36.sp), softWrap = false).size.width
            if (wide <= room) 36f else (36f * 0.985f * room / wide).let { if (it >= 27f) it else 30f }
        }
        Text(line, fontFamily = DisplaySerif, fontWeight = FontWeight.Medium, fontSize = size.sp, lineHeight = (size * 1.18f).sp, textAlign = TextAlign.Center)
    }
}

/** A band of light that passes once across whatever is drawn, as when a medal is tilted. */
private fun Modifier.glint(x: () -> Float): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val u = x()
        if (u > 0f && u < 1f) {
            val m = size.width * (-0.4f + 1.8f * easeInOut(u))
            val w = size.width * 0.20f
            drawRect(
                Brush.linearGradient(
                    listOf(Color.Transparent, Color.White.copy(alpha = 0.75f), Color.Transparent),
                    start = Offset(m - w, 0f),
                    end = Offset(m + w, w * 0.9f),
                ),
                blendMode = BlendMode.SrcAtop,
            )
        }
    }

/** What only one kind of celebration has: the constellation of a vigil. */
private fun DrawScope.drawExtras(c: Celebration, stage: StageClock, at: Offset, r: Float, light: Color) {
    when (c) {
        is Celebration.ChallengeWon -> {
            // Seven stars light round the medal and join up.
            val n = 7
            val spots = List(n) { i ->
                val a = (-0.5 * PI + 2.0 * PI * i / n).toFloat() + 0.16f * (chance(i, 41) - 0.5f)
                val d = r * (1.14f + 0.14f * chance(i, 42))
                Offset(at.x + d * cos(a), at.y + d * sin(a))
            }
            for (i in 0 until n) {
                val x = easeOut(stage.part(BEAT + 350f + 130f * i, BEAT + 700f + 130f * i))
                if (x <= 0f) continue
                val p = spots[i]
                val next = spots[(i + 1) % n]
                val y = easeInOut(stage.part(BEAT + 520f + 130f * i, BEAT + 900f + 130f * i))
                if (y > 0f) drawLine(light.copy(alpha = 0.55f), p, Offset(p.x + (next.x - p.x) * y, p.y + (next.y - p.y) * y), 1.2.dp.toPx())
                drawCircle(Glow.radial(listOf(light.copy(alpha = 0.6f * x), Color.Transparent), p, 16.dp.toPx()), 16.dp.toPx(), p)
                drawPath(sparklePath(p.x, p.y, 10.dp.toPx() * x, 2.6.dp.toPx() * x), Color.White)
            }
        }
        else -> Unit
    }
}

/**
 * Mender shards: three splinters of golden glass that fit together into one star. Those earned fly in; the places of the others
 * stay as outlines, so it is plain how many are still to come.
 */
private fun DrawScope.drawShards(earned: Int, x: Float) {
    val c = center
    val r = size.minDimension * 0.50f
    val whole = MenderRules.SHARDS_PER_MENDER
    val y = easeOut(x)
    for (i in 0 until whole) {
        rotate(360f * i / whole, c) {
            // One third of the star: its long point and the two short facets beside it.
            val tip = Offset(c.x, c.y - r)
            val left = Offset(c.x - r * 0.30f, c.y - r * 0.12f)
            val right = Offset(c.x + r * 0.30f, c.y - r * 0.12f)
            val foot = Offset(c.x, c.y - r * 0.03f)
            fun quad(a: Offset, b: Offset, d: Offset, e: Offset) = Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(d.x, d.y); lineTo(e.x, e.y); close() }
            if (i < earned) {
                val away = r * 0.9f * (1f - y) + r * 0.05f
                val shift = Offset(0f, -away)
                val heart = Offset(c.x, c.y - r * 0.36f)
                drawPath(quad(tip + shift, left + shift, foot + shift, heart + shift), Brush.linearGradient(listOf(Color(0xFFFFF6DC), Color(0xFFE0A63A)), tip + shift, left + shift), alpha = y)
                drawPath(quad(tip + shift, right + shift, foot + shift, heart + shift), Brush.linearGradient(listOf(Color(0xFFF6CF72), Color(0xFF8A4E12)), tip + shift, right + shift), alpha = y)
                drawPath(quad(heart + shift, left + shift, foot + shift, right + shift), Color(0xFFFFE9B4), alpha = 0.55f * y)
                drawPath(quad(tip + shift, left + shift, foot + shift, right + shift), Color.White.copy(alpha = 0.8f * y), style = Stroke(1.2.dp.toPx()))
            } else {
                drawPath(quad(tip, left, foot, right), Gold.copy(alpha = 0.75f * y), style = Stroke(1.6.dp.toPx()))
            }
        }
    }
    if (earned >= whole) {
        val g = r * 0.42f * y
        drawCircle(Glow.radial(listOf(Color.White, Gold.copy(alpha = 0.5f), Color.Transparent), c, g), g, c)
    }
}
