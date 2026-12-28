package com.ashstride.app.ui.welcome

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashstride.app.AshstrideApp
import com.ashstride.app.domain.ChallengeTier
import com.ashstride.app.domain.FlameEngine
import com.ashstride.app.domain.LevelCurve
import com.ashstride.app.domain.LevelInfo
import com.ashstride.app.domain.MenderRules
import com.ashstride.app.domain.MeteorRules
import com.ashstride.app.domain.MeteorShower
import com.ashstride.app.domain.Tier
import com.ashstride.app.domain.Words
import com.ashstride.app.domain.WorldTier
import com.ashstride.app.domain.XpEngine
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.celebrate.Celebration
import com.ashstride.app.ui.celebrate.MeteorBeginScene
import com.ashstride.app.ui.components.AshGhostButton
import com.ashstride.app.ui.components.BackHeader
import com.ashstride.app.ui.components.FlameView
import com.ashstride.app.ui.components.FullScreenLayer
import com.ashstride.app.ui.components.HairBar
import com.ashstride.app.ui.components.LinkRow
import com.ashstride.app.ui.components.NewArt
import com.ashstride.app.ui.components.Page
import com.ashstride.app.ui.components.STAR_NAMES
import com.ashstride.app.ui.components.Section
import com.ashstride.app.ui.components.SerifNumber
import com.ashstride.app.ui.components.SkyBody
import com.ashstride.app.ui.components.SmallLabel
import com.ashstride.app.ui.components.StatRow
import com.ashstride.app.ui.components.TierEmblem
import com.ashstride.app.ui.components.WorldView
import com.ashstride.app.ui.components.drawComet
import com.ashstride.app.ui.components.rememberArt
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.components.starPalette
import com.ashstride.app.ui.components.starPreviewInfo
import com.ashstride.app.ui.components.tierColor
import com.ashstride.app.ui.journey.PlacePicture
import com.ashstride.app.ui.theme.Sky
import com.ashstride.app.ui.theme.Ui
import com.ashstride.app.ui.world.drawBeast

/**
 * How everything hangs together, on one page: the star and its streak, where XP comes from, the ranks, and a line or two on each of the
 * other things. With the reader's own numbers wherever there are any.
 */
@Composable
fun GuideScreen(app: AshstrideApp, contentPadding: PaddingValues, onRanks: () -> Unit, onBack: () -> Unit) {
    val model = app.model
    val snap by model.snapshot.collectAsStateWithLifecycle()
    val goal by model.goal.collectAsStateWithLifecycle()
    var film by rememberSaveable { mutableStateOf(false) }
    var shower by rememberSaveable { mutableStateOf(false) }
    val streak = snap?.streak?.total ?: 0
    Page(contentPadding) {
        BackHeader("How it works", onBack)
        Section("Your star", note = "Each day you meet your goal adds one to your streak. The streak decides which star you have.") { StarSlider(streak) }
        Section("Your level", note = "Everything you do pays XP, and XP raises your level.") {
            StatRow("${XpEngine.STEPS_PER_XP} steps", xp(XpEngine.goalMultiplier(goal)))
            StatRow("Meeting your goal", "${XpEngine.scaled(XpEngine.STREAK_BONUS_BASE, goal)} to ${XpEngine.scaled(XpEngine.STREAK_BONUS_MAX, goal)} XP", "More the longer your streak")
            StatRow("Winning a vigil", "${Fmt.n(XpEngine.scaled(ChallengeTier.EASY.baseXp, goal))} to ${Fmt.n(XpEngine.scaled(ChallengeTier.LEGENDARY.baseXp, goal))} XP", "Once a week")
            StatRow("A new badge", "XP once", "More for the rarer ones")
            StatRow("Steps in a meteor shower", "× ${MeteorRules.TIMES}", "Two hours, very rare")
            SkyBody("Worked out for your goal of ${Fmt.n(goal)} steps. A higher goal pays more for each step, a lower one less.", color = Ui.Text3)
        }
        Section("Your rank", note = "Levels carry you from one rank to the next.") {
            snap?.let { Ladder(it.level) }
            LinkRow("All ranks", "What each one asks for", onRanks)
        }
        Section("And the rest") {
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Item("Vigils", "Each Monday three challenges wait in the Observatory. Pick one; it runs until Sunday.") {
                    val art = rememberArt(NewArt.beast("bull"), 160)
                    Canvas(Modifier.fillMaxSize()) { drawBeast(art, center, size.minDimension, 1f, 0.8f) }
                }
                Item("Menders", "A Mender repairs a missed day, so your streak goes on. ${Words.count(MenderRules.SHARDS_PER_MENDER, "shard")} make one; Hard and Legendary vigils pay them.") {
                    Canvas(Modifier.fillMaxSize()) { drawGlint(Sky.Dust) }
                }
                Item("Flawless", "A streak that never needed a Mender is flawless and lights a rarer form of each star.") {
                    FlameView(starPreviewInfo(5).copy(pure = true), Modifier.fillMaxSize(), halo = false)
                }
                Item("Honor", "Single great days and weeks pay honor. It can be traded for shards in the Observatory.") {
                    Canvas(Modifier.fillMaxSize()) { drawGlint(Color(0xFFC9B2FF)) }
                }
                Item("Badges", "For streaks, lifetime steps, vigils and great feats. Pin your three favourites to your profile.") {
                    rememberArt(NewArt.badge("streak_gold"), 160)?.let { Image(it, null, Modifier.fillMaxSize()) }
                }
                Item("The journey", "Your kilometres add up to one long road through twenty-four places.") {
                    PlacePicture(4, "", Modifier.fillMaxSize().padding(2.dp).clip(CircleShape))
                }
                Item("Your universe", "Great days, badges, places and showers leave world dust. Feed it to your world to grow it and to find its twelve beasts.") {
                    WorldView(WorldTier.MIDDLE, Modifier.fillMaxSize(), growth = { 0.8f })
                }
                Item("Meteor showers", "Now and then a comet brings a shower for two hours. Every step in them pays ${MeteorRules.TIMES} times the XP. You get an alert when one begins.") {
                    Canvas(Modifier.fillMaxSize()) { drawComet(Offset(size.width * 0.1f, size.height * 0.1f), Offset(size.width * 0.70f, size.height * 0.66f), 1f, 1f, 0.5f) }
                }
            }
            AshGhostButton("See what a shower looks like", onClick = { shower = true }, modifier = Modifier.fillMaxWidth())
            AshGhostButton("Play the introduction", onClick = { film = true }, modifier = Modifier.fillMaxWidth())
        }
    }
    if (film) FullScreenLayer({ film = false }) { WelcomeScreen(app) { film = false } }
    if (shower) FullScreenLayer({ shower = false }) {
        val now = remember { System.currentTimeMillis() }
        MeteorBeginScene(Celebration.MeteorBegins(remember { MeteorShower(now, now + MeteorRules.MINUTES * 60_000L, java.time.LocalDate.now()) })) { shower = false }
    }
}

private fun xp(v: Double): String = (if (v % 1.0 == 0.0) "%.0f" else if (v * 10 % 1.0 == 0.0) "%.1f" else "%.2f").format(java.util.Locale.US, v) + " XP"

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

/** The ranks side by side, those that were reached in full light. */
@Composable
private fun Ladder(level: LevelInfo) {
    val ranks = Tier.entries
    val here = ranks.indexOf(level.tier)
    val state = rememberLazyListState()
    LaunchedEffect(here) { state.scrollToItem((here - 1).coerceAtLeast(0)) }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        LazyRow(state = state, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            items(ranks.size) { i ->
                val t = ranks[i]
                val got = level.level >= t.firstLevel
                Column(Modifier.width(104.dp).alpha(if (got) 1f else 0.5f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Box(Modifier.height(76.dp), contentAlignment = Alignment.Center) { TierEmblem(remember(i) { LevelCurve.infoFor(LevelCurve.xpToReach(t.firstLevel)) }, emblemSize = if (i == here) 76.dp else 60.dp, bare = true) }
                    Text(t.title, style = MaterialTheme.typography.titleSmall, color = if (i == here) tierColor(t) else Ui.Text, maxLines = 1)
                    SmallLabel(if (i == here) "You are here" else "Level ${t.firstLevel}", color = if (i == here) Ui.Gold else Ui.Text3, maxLines = 1)
                }
            }
        }
        SkyBody("Level ${level.level}: ${Fmt.n(level.xpIntoLevel)} of ${Fmt.n(level.xpForLevel)} XP to level ${level.level + 1}.")
        HairBar(level.fractionIntoLevel, color = tierColor(level.tier))
    }
}

@Composable
private fun Item(title: String, text: String, picture: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) { picture() }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = Ui.Text)
            SkyBody(text)
        }
    }
}

private fun DrawScope.drawGlint(color: Color) {
    val r = size.minDimension / 2f
    drawCircle(Brush.radialGradient(listOf(color.copy(alpha = 0.35f), Color.Transparent), center, r), r)
    drawPath(sparklePath(center.x, center.y, r * 0.78f, r * 0.24f), color)
    drawPath(sparklePath(center.x, center.y, r * 0.42f, r * 0.13f), Color.White)
}
