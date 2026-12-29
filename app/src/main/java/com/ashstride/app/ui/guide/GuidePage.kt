package com.ashstride.app.ui.guide

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashstride.app.AshstrideApp
import com.ashstride.app.domain.FlameEngine
import com.ashstride.app.domain.LevelCurve
import com.ashstride.app.domain.LevelInfo
import com.ashstride.app.domain.MenderRules
import com.ashstride.app.domain.MeteorRules
import com.ashstride.app.domain.MeteorShower
import com.ashstride.app.domain.Tier
import com.ashstride.app.domain.Words
import com.ashstride.app.ui.celebrate.Celebration
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.celebrate.MeteorBeginScene
import com.ashstride.app.ui.components.AshButton
import com.ashstride.app.ui.components.AshGhostButton
import com.ashstride.app.ui.components.BackHeader
import com.ashstride.app.ui.components.FlameView
import com.ashstride.app.ui.components.FullScreenLayer
import com.ashstride.app.ui.components.HairBar
import com.ashstride.app.ui.components.NewArt
import com.ashstride.app.ui.components.STAR_NAMES
import com.ashstride.app.ui.components.SerifNumber
import com.ashstride.app.ui.components.SkyBody
import com.ashstride.app.ui.components.SkyHair
import com.ashstride.app.ui.components.SkyLore
import com.ashstride.app.ui.components.SmallLabel
import com.ashstride.app.ui.components.StarfieldBackground
import com.ashstride.app.ui.components.TierEmblem
import com.ashstride.app.ui.components.fadeWhereMore
import com.ashstride.app.ui.components.rememberArt
import com.ashstride.app.ui.components.starPalette
import com.ashstride.app.ui.components.starPreviewInfo
import com.ashstride.app.ui.components.tierColor
import com.ashstride.app.ui.theme.Sky
import com.ashstride.app.ui.theme.Ui
import com.ashstride.app.ui.welcome.RoadScene
import com.ashstride.app.ui.welcome.StepsScene
import com.ashstride.app.ui.welcome.VigilScene
import com.ashstride.app.ui.welcome.WorldScene
import java.time.LocalDate

/**
 * One star of the guide: a picture that moves, what the thing is and what it is good for, and how much of it you have. Reading it for the
 * first time lights the star. The button leads on to the next one that is still dark.
 */
@Composable
fun GuidePage(app: AshstrideApp, topic: GuideTopic, onTopic: (GuideTopic) -> Unit, onBack: () -> Unit) {
    val model = app.model
    val goal by model.goal.collectAsStateWithLifecycle()
    val read by model.guideRead.collectAsStateWithLifecycle()
    var paid by remember(topic) { mutableIntStateOf(0) }
    LaunchedEffect(topic) { paid = model.readGuide(topic) }
    val facts = remember(topic, goal) { topic.facts(GuideFacts(goal, model.story.waypoints.size, model.story.waypoints.last().km)) }
    Box(Modifier.fillMaxSize().background(Sky.Zenith)) {
        StarfieldBackground(Modifier.fillMaxSize())
        key(topic) {
            val scroll = rememberScrollState()
            Column(
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).fadeWhereMore(scroll).verticalScroll(scroll)
                    .padding(start = Ui.ScreenPad, end = Ui.ScreenPad, top = 14.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                BackHeader(topic.title, onBack)
                Picture(app, topic, goal)
                SkyLore(topic.hook, Modifier.fillMaxWidth(), color = topic.color, textAlign = TextAlign.Center)
                if (paid > 0) SmallLabel("Star lit: +$paid world dust", Modifier.fillMaxWidth(), color = Ui.Gold, textAlign = TextAlign.Center)
                for (f in facts) Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(f.title, style = MaterialTheme.typography.titleMedium, color = Ui.Text, modifier = Modifier.semantics { heading() })
                    SkyBody(f.text)
                }
                Yours(app, topic)
                val next = GuideTopic.after(topic, read.orEmpty())
                AshButton("Next: ${next.title}", onClick = { onTopic(next) }, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

/** What you have of it right now. */
@Composable
private fun Yours(app: AshstrideApp, topic: GuideTopic) {
    val model = app.model
    val snap by model.snapshot.collectAsStateWithLifecycle()
    val inventory by model.inventory.collectAsStateWithLifecycle()
    val honor by model.honor.collectAsStateWithLifecycle()
    val wins by model.wins.collectAsStateWithLifecycle()
    val badges by model.badgeEntries.collectAsStateWithLifecycle()
    val journey by model.journey.collectAsStateWithLifecycle()
    val world by model.world.collectAsStateWithLifecycle()
    val s = snap ?: return
    val line = when (topic) {
        GuideTopic.FLAWLESS -> "${Words.count(s.streak.pure, "flawless day")} right now, ${Fmt.n(s.streak.bestPure)} at best."
        GuideTopic.MENDERS -> "${Words.count(inventory.menders, "Mender")} ready to use."
        GuideTopic.SHARDS -> "${inventory.shards} of ${MenderRules.SHARDS_PER_MENDER} shards for the next Mender."
        GuideTopic.VIGILS -> "${Words.count(wins.size, "vigil")} won so far."
        GuideTopic.HONOR -> "${Fmt.n(honor.balance)} honor to spend."
        GuideTopic.BADGES -> "${Words.count(badges.size, "badge")} earned."
        GuideTopic.JOURNEY -> journey?.let { "${Fmt.km(it.km)} walked." }
        GuideTopic.DUST -> world?.let { "${Fmt.n(it.found.values.sum())} found, ${Fmt.n(it.dust)} still to use." }
        GuideTopic.WORLD -> world?.let { "${it.tier.title}, layer ${Fmt.n(it.layer)}." }
        GuideTopic.BEASTS -> world?.let { "${it.hatched.size} of 12 hatched." }
        GuideTopic.STEPS, GuideTopic.LEVELS, GuideTopic.STREAK, GuideTopic.SHOWERS -> null
    } ?: return
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SkyHair()
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Canvas(Modifier.size(28.dp)) { drawGuideStar(center, size.minDimension / 2f, topic.color, 1f) }
            Text("You: $line", style = MaterialTheme.typography.titleSmall, color = Ui.Text, modifier = Modifier.weight(1f))
        }
    }
}

@Composable
private fun Picture(app: AshstrideApp, topic: GuideTopic, goal: Int) {
    val model = app.model
    val snap by model.snapshot.collectAsStateWithLifecycle()
    var shower by rememberSaveable { mutableStateOf(false) }
    val stage = Modifier.fillMaxWidth().height(250.dp)
    when (topic) {
        GuideTopic.STEPS -> Box(stage) { StepsScene(true, goal) }
        GuideTopic.LEVELS -> snap?.let { Ladder(it.level) }
        GuideTopic.STREAK -> StarSlider(snap?.streak?.total ?: 0)
        GuideTopic.FLAWLESS -> Row(Modifier.fillMaxWidth().clearAndSetSemantics { }) {
            for (pure in listOf(false, true)) Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                FlameView(remember { starPreviewInfo(FLAWLESS_SAMPLE).copy(pure = pure) }, Modifier.size(140.dp), halo = pure)
                SmallLabel(if (pure) Words.FLAWLESS else "Ordinary", color = if (pure) Ui.Text else Ui.Text3)
            }
        }
        GuideTopic.MENDERS -> Box(stage) { MendScene() }
        GuideTopic.SHARDS -> Box(stage) { ShardScene() }
        GuideTopic.VIGILS -> Box(stage) { VigilScene(true) }
        GuideTopic.HONOR -> Box(stage) { HonorScene() }
        GuideTopic.BADGES -> Row(Modifier.fillMaxWidth().height(130.dp).clearAndSetSemantics { }, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (b in listOf("steps_gold", "streak_gold", "vigil_gold")) Box(Modifier.weight(1f).fillMaxSize(), contentAlignment = Alignment.Center) { rememberArt(NewArt.badge(b), 320)?.let { Image(it, null, Modifier.fillMaxSize()) } }
        }
        GuideTopic.JOURNEY -> Box(stage) { RoadScene(true, model.story.waypoints.map { it.name }, model.story.waypoints.map { it.km }) }
        GuideTopic.SHOWERS -> Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            ShowerScene(Modifier.fillMaxWidth().height(190.dp))
            AshGhostButton("See what a shower looks like", onClick = { shower = true }, modifier = Modifier.fillMaxWidth())
        }
        GuideTopic.DUST -> Box(stage) { DustScene() }
        GuideTopic.WORLD -> Box(stage) { WorldScene(true) }
        GuideTopic.BEASTS -> Box(stage) { EggScene() }
    }
    if (shower) FullScreenLayer({ shower = false }) {
        val now = remember { System.currentTimeMillis() }
        MeteorBeginScene(Celebration.MeteorBegins(remember { MeteorShower(now, now + MeteorRules.MINUTES * 60_000L, LocalDate.now()) })) { shower = false }
    }
}

private const val FLAWLESS_SAMPLE = 5

/** Drag through the days and see which star each of them has. */
@Composable
private fun StarSlider(streak: Int) {
    val most = remember(streak) { maxOf(FlameEngine.starUnlockDay(FlameEngine.STAR_COUNT - 1) + 35, streak).coerceAtMost(maxOf(400, streak)) }
    var day by rememberSaveable(streak) { mutableIntStateOf(streak.coerceAtLeast(1)) }
    val star by remember { derivedStateOf { FlameEngine.autoStar(day) } }
    val next = FlameEngine.nextUnlock(day)
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FlameView(remember(star) { starPreviewInfo(star) }, Modifier.size(190.dp), halo = true)
        SerifNumber("Day ${Fmt.n(day)}", 34.sp, textAlign = TextAlign.Center)
        Text(STAR_NAMES[star], style = MaterialTheme.typography.titleMedium, color = starPalette(star).light, textAlign = TextAlign.Center)
        Rail(day, most) { day = it }
        SkyBody(
            (if (day == streak) "This is where your streak stands today. " else "") +
                if (next == null) "There is no greater one." else "${STAR_NAMES[next.first]} comes in ${Words.count(next.second, "day")}.",
            textAlign = TextAlign.Center,
        )
        SmallLabel("Drag to look ahead", textAlign = TextAlign.Center)
    }
}

/** A line of days with a mark for every star on it. */
@Composable
private fun Rail(day: Int, most: Int, onDay: (Int) -> Unit) {
    var width by remember { mutableFloatStateOf(1f) }
    var at by remember { mutableFloatStateOf(0f) }
    fun dayAt(x: Float) = (1 + (x / width).coerceIn(0f, 1f) * (most - 1)).toInt()
    val drag = rememberDraggableState { d -> at = (at + d).coerceIn(0f, width); onDay(dayAt(at)) }
    Canvas(
        Modifier.fillMaxWidth().height(48.dp)
            .semantics {
                contentDescription = "Day of the streak"
                progressBarRangeInfo = ProgressBarRangeInfo(day.toFloat(), 1f..most.toFloat())
                setProgress { onDay(it.toInt().coerceIn(1, most)); true }
            }
            .pointerInput(most) { detectTapGestures { at = it.x; onDay(dayAt(it.x)) } }
            .draggable(drag, Orientation.Horizontal, onDragStarted = { at = it.x; onDay(dayAt(it.x)) }),
    ) {
        width = size.width
        val y = size.height / 2f
        fun x(d: Int) = size.width * (d - 1f) / (most - 1f)
        val light = starPalette(FlameEngine.autoStar(day)).light
        drawLine(Sky.Muted.copy(alpha = 0.35f), Offset(0f, y), Offset(size.width, y), 2.dp.toPx(), StrokeCap.Round)
        drawLine(light, Offset(0f, y), Offset(x(day), y), 2.5.dp.toPx(), StrokeCap.Round)
        for (s in 1 until FlameEngine.STAR_COUNT) {
            val d = FlameEngine.starUnlockDay(s)
            drawCircle(if (d <= day) starPalette(s).light else Sky.Muted.copy(alpha = 0.6f), 3.2.dp.toPx(), Offset(x(d), y))
        }
        drawCircle(Brush.radialGradient(listOf(light.copy(alpha = 0.45f), Color.Transparent), Offset(x(day), y), 22.dp.toPx()), 22.dp.toPx(), Offset(x(day), y))
        drawCircle(Color.White, 8.dp.toPx(), Offset(x(day), y))
    }
}

/** The rank before yours, yours, and the one that comes next. */
@Composable
private fun Ladder(level: LevelInfo) {
    val ranks = Tier.entries
    val here = ranks.indexOf(level.tier)
    val first = (here - 1).coerceIn(0, ranks.size - 3)
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (i in first until first + 3) {
                val t = ranks[i]
                val got = level.level >= t.firstLevel
                Column(Modifier.weight(1f).alpha(if (got) 1f else 0.5f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Box(Modifier.height(76.dp), contentAlignment = Alignment.Center) { TierEmblem(remember(i) { LevelCurve.infoFor(LevelCurve.xpToReach(t.firstLevel)) }, emblemSize = if (i == here) 76.dp else 60.dp, bare = true) }
                    Text(t.title, style = MaterialTheme.typography.titleSmall, color = if (i == here) tierColor(t) else Ui.Text, textAlign = TextAlign.Center)
                    SmallLabel(if (i == here) "You are here" else "Level ${t.firstLevel}", color = if (i == here) Ui.Gold else Ui.Text3, textAlign = TextAlign.Center)
                }
            }
        }
        SkyBody("Level ${level.level}: ${Fmt.n(level.xpIntoLevel)} of ${Fmt.n(level.xpForLevel)} XP to level ${level.level + 1}.")
        HairBar(level.fractionIntoLevel, color = tierColor(level.tier))
    }
}
