package com.ashstride.app.ui.shrine

import com.ashstride.app.ui.components.DialogButton
import com.ashstride.app.ui.components.AshDialog
import com.ashstride.app.domain.Words
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import com.ashstride.app.ui.theme.DisplaySerif
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashstride.app.AshstrideApp
import com.ashstride.app.domain.Challenge
import com.ashstride.app.domain.ChallengeGenerator
import com.ashstride.app.domain.ChallengeOdds
import com.ashstride.app.domain.ChallengeText
import com.ashstride.app.domain.FlameInfo
import com.ashstride.app.domain.RerollRules
import com.ashstride.app.domain.ShrineSky
import com.ashstride.app.domain.WeekStatus
import com.ashstride.app.ui.PastWeek
import com.ashstride.app.ui.ShrineState
import com.ashstride.app.ui.components.FlameShowcase
import com.ashstride.app.ui.components.FlameView
import com.ashstride.app.ui.components.ScreenHeader
import com.ashstride.app.ui.components.SerifNumber
import com.ashstride.app.ui.components.SkyHair
import com.ashstride.app.ui.components.TrackedLabel
import com.ashstride.app.ui.components.rememberReduceMotion
import com.ashstride.app.ui.components.rimColor
import com.ashstride.app.ui.theme.Sky
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The Shrine as a star shrine (Cosmic Lantern batch 2): a scene for the chapter you are walking, your own flame on the
 * altar, three sealed star sigils above it. Picking one ignites it and the other two drift away. Rules are unchanged
 * (ShrineEngine, pick window, one card per week); this file only draws them.
 */
@Composable
fun ShrineScreen(app: AshstrideApp, contentPadding: PaddingValues, onGoalClick: () -> Unit, onOpenBadges: () -> Unit, onOpenTierMap: (Int) -> Unit) {
    val model = app.model
    val shrine by model.shrine.collectAsStateWithLifecycle()
    val inventory by model.inventory.collectAsStateWithLifecycle()
    val journey by model.journey.collectAsStateWithLifecycle()
    val snap by model.snapshot.collectAsStateWithLifecycle()
    val chosenFlame by model.flame.collectAsStateWithLifecycle()
    val goal by model.goal.collectAsStateWithLifecycle()
    val wins by model.wins.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf<Challenge?>(null) }
    var showFlame by remember { mutableStateOf(false) }
    val dateFmt = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        ScreenHeader("Observatory", goal, onGoalClick)

        val sh = shrine
        if (sh == null) {
            Text("Loading...", color = Sky.Muted)
        } else {
            val scene = journey?.let { model.story.sceneFor(it.chapter.id) }
            val sceneIndex = journey?.let { ShrineSky.sceneIndex(it.chapter.id) } ?: 0
            val lastLost = sh.past.firstOrNull()?.status == WeekStatus.LOST && sh.status == WeekStatus.OPEN
            val mood = when {
                sh.status == WeekStatus.WON -> SceneMood.WON
                lastLost -> SceneMood.LOST
                else -> SceneMood.QUIET
            }

            ShrineStage(
                index = sceneIndex,
                mood = mood,
                sh = sh,
                flame = chosenFlame,
                onSigil = { c -> if (sh.canPick) confirm = c },
                onFlame = { showFlame = true },
            )
            if (scene != null) {
                Text(
                    when {
                        sh.status == WeekStatus.WON -> scene.won
                        lastLost -> scene.lost
                        else -> scene.arrive
                    },
                    color = Sky.Silver,
                    fontFamily = DisplaySerif,
                    fontStyle = FontStyle.Italic,
                    fontSize = 15.sp,
                    lineHeight = 21.sp,
                )
            }

            // This week runs Monday to Sunday midnight; the next shrine opens on the Monday after.
            val dayFmt = DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault())
            val weekEnd = ChallengeGenerator.weekEndFor(sh.weekStart)
            val nextShrine = weekEnd.plusDays(1)
            val weekLabel = dayFmt.format(sh.weekStart) + " > " + dayFmt.format(weekEnd)
            when {
                sh.status == ShrineState.NONE -> {
                    Text("The observatory is quiet. Sigils appear once your history has loaded.", color = Sky.Muted)
                }
                sh.status == WeekStatus.OPEN -> {
                    SkyHeading("Choose your vigil · $weekLabel")
                    Text(
                        "Touch one sigil. It lights the moment you choose, and progress counts from Monday. The other two drift away.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Sky.Muted,
                    )
                    val streak = snap?.streak?.total ?: 0
                    val level = snap?.level?.level ?: 1
                    val rerolls = RerollRules.left(sh.offers, streak, level)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            TrackedLabel("Rerolls left this week", size = 11.sp)
                            TrackedLabel("$rerolls of ${RerollRules.allowance(streak, level)}", color = if (rerolls > 0) Sky.Dust else Sky.Muted, size = 11.sp)
                        }
                        RerollRules.nextHint(streak, level)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = Sky.Muted) }
                    }
                    Column {
                        sh.offers.forEachIndexed { i, c ->
                            if (i > 0) SkyHair(alpha = 0.18f)
                            Crossfade(c, animationSpec = tween(450), label = "reroll") { shown ->
                                OfferRow(
                                    shown, ChallengeOdds.label(sh.odds[shown.id]), sh.canPick,
                                    onReroll = if (rerolls > 0) ({ scope.launch { model.rerollChallenge(sh.weekStart, shown.id) } }) else null,
                                ) { confirm = shown }
                            }
                        }
                    }
                }
                else -> {
                    SkyHeading("This week's vigil · $weekLabel")
                    val picked = sh.picked
                    if (picked != null) {
                        val tint = rimColor(picked.rim)
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            TrackedLabel(ChallengeText.tierName(picked.tier), color = tint)
                            SerifNumber(ChallengeText.title(picked), 26.sp)
                            Text(ChallengeText.describe(picked), color = Sky.Silver, style = MaterialTheme.typography.bodyMedium)
                            TrialConstellation(ShrineSky.plan(picked, sh.progress), tint)
                            val p = sh.progress
                            if (p != null) {
                                Text(ChallengeText.progress(picked, p), color = Sky.Bright, style = MaterialTheme.typography.titleSmall)
                            }
                            Text(ChallengeText.rewardText(picked), color = Sky.Dust, style = MaterialTheme.typography.labelLarge)
                            val odds = ChallengeOdds.label(sh.odds[picked.id])
                            if (odds != null) Text(odds, color = Sky.Muted, style = MaterialTheme.typography.bodySmall)
                            Text(
                                when (sh.status) {
                                    WeekStatus.WON -> "Complete. Its star now shines in your vigil sky. The next observatory opens ${dayFmt.format(nextShrine)}."
                                    else -> "${Words.count(sh.daysLeft, "day")} left. The next observatory opens ${dayFmt.format(nextShrine)}."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = Sky.Muted,
                            )
                        }
                    }
                }
            }

            // Mender shards: three shard stars forge a Mender at a lantern spark.
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SkyHeading("Mender stash")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TrackedLabel("Shards", size = 11.sp)
                    TrackedLabel("Menders  ${inventory.menders}", size = 11.sp)
                }
                ShardStars(inventory.shards, inventory.menders)
                Text(
                    "Hard vigils give 1 shard, Legendary give 2. Great milestones pay shards too: long streaks, lifetime steps and far destinations on the road. Three shards forge a Mender, which fixes one missed day on the Streak page. You can hold as many as you earn, and take one back off a mended day to use it somewhere else.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Sky.Muted,
                )
            }

            HonorPanel(app, onOpenBadges)

            if (sh.past.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SkyHeading("Past weeks")
                    for (w in sh.past) PastRow(w, dateFmt)
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SkyHeading("Your vigil sky")
                TrialSky(wins.size)
                Text(
                    if (wins.isEmpty()) "No vigil won yet. The first one lights the first star." else "${Words.count(wins.size, "vigil")} won, one star for each.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Sky.Muted,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        Spacer(Modifier.height(8.dp))
    }

    val flameNow = snap
    if (showFlame && flameNow != null) {
        FlameShowcase(
            info = chosenFlame ?: flameNow.flame,
            onOpenTierMap = { showFlame = false; onOpenTierMap(0) },
            onDismiss = { showFlame = false },
            bestPure = flameNow.streak.bestPure,
        )
    }

    val c = confirm
    if (c != null) {
        AshDialog(
            onDismissRequest = { confirm = null },
            title = "Light this sigil?",
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(ChallengeText.tierName(c.tier) + ": " + ChallengeText.title(c), style = MaterialTheme.typography.titleMedium)
                    Text(ChallengeText.describe(c))
                    Text(ChallengeText.rewardText(c), color = MaterialTheme.colorScheme.secondary)
                    Text(
                        "You cannot change your pick afterwards. The other two sigils fade away.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
            confirmButton = {
                DialogButton("Light it", onClick = {
                    val ws = shrine?.weekStart
                    confirm = null
                    if (ws != null) scope.launch { model.pickChallenge(ws, c.id) }
                })
            },
            dismissButton = { DialogButton("Cancel", onClick = { confirm = null }, quiet = true) },
        )
    }
}

private val StageHeight = 300.dp
private val SigilBox = 88.dp
private val SigilGap = 12.dp

/** The scene, your flame on the altar and the weekly sigils floating above it. */
@Composable
private fun ShrineStage(
    index: Int,
    mood: SceneMood,
    sh: ShrineState,
    flame: FlameInfo?,
    onSigil: (Challenge) -> Unit,
    onFlame: () -> Unit,
) {
    val pickedId = sh.picked?.id
    val drift = remember { Animatable(0f) }
    LaunchedEffect(pickedId) {
        if (pickedId != null) drift.animateTo(1f, tween(2200)) else drift.snapTo(0f)
    }
    val reduce = rememberReduceMotion()
    val transition = rememberInfiniteTransition(label = "sigils")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3600, easing = LinearEasing), RepeatMode.Restart),
        label = "sigilPulse",
    )

    Box(Modifier.fillMaxWidth().height(StageHeight)) {
        Canvas(Modifier.fillMaxSize()) { drawShrineScene(index, mood) }

        if (flame != null) {
            FlameView(
                flame,
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = StageHeight * (1f - SceneGeo.ALTAR_TOP))
                    .size(80.dp)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onFlame() },
            )
        }

        if (sh.status != ShrineState.NONE && sh.offers.isNotEmpty()) {
            Row(
                Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(SigilGap),
            ) {
                sh.offers.forEachIndexed { i, c ->
                    val isPick = pickedId == c.id
                    val state = if (pickedId == null || !isPick) SigilState.SEALED else SigilState.IGNITED
                    val tint = rimColor(c.rim)
                    val tap = pickedId == null && sh.canPick
                    Box(
                        Modifier
                            .size(SigilBox)
                            .graphicsLayer {
                                val k = drift.value
                                if (pickedId != null) {
                                    if (isPick) {
                                        translationX = (1 - i) * (SigilBox + SigilGap).toPx() * k
                                        scaleX = 1f + 0.18f * k
                                        scaleY = 1f + 0.18f * k
                                    } else {
                                        alpha = 1f - k
                                        translationY = -46.dp.toPx() * k
                                        translationX = (i - 1) * 14.dp.toPx() * k
                                    }
                                }
                            }
                            .then(
                                if (tap) Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onSigil(c) }
                                else Modifier,
                            ),
                    ) {
                        Canvas(Modifier.fillMaxSize()) {
                            drawSigil(
                                Offset(size.width / 2f, size.height * 0.44f),
                                size.width * 0.34f,
                                c.rim,
                                state,
                                if (reduce) 0f else pulse,
                            )
                        }
                        TrackedLabel(
                            ChallengeText.tierName(c.tier),
                            color = tint,
                            size = 10.sp,
                            spacing = 1.6.sp,
                            modifier = Modifier.align(Alignment.BottomCenter),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OfferRow(c: Challenge, odds: String?, canPick: Boolean, onReroll: (() -> Unit)?, onClick: () -> Unit) {
    val tint = rimColor(c.rim)
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = canPick, onClick = onClick)
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Canvas(Modifier.padding(top = 4.dp).size(24.dp)) {
            drawGlint(center, 8.dp.toPx(), tint, alpha = 0.55f)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            TrackedLabel(ChallengeText.tierName(c.tier), color = tint)
            SerifNumber(ChallengeText.title(c), 21.sp)
            Text(ChallengeText.describe(c), color = Sky.Silver, style = MaterialTheme.typography.bodyMedium)
            Text(ChallengeText.rewardText(c), color = Sky.Dust, style = MaterialTheme.typography.labelLarge)
            if (odds != null) Text(odds, color = Sky.Muted, style = MaterialTheme.typography.bodySmall)
            if (canPick) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    TrackedLabel("Tap to choose", color = Sky.Fire, size = 11.sp)
                    if (onReroll != null) {
                        TrackedLabel(
                            "Reroll", color = Sky.Dust, size = 11.sp,
                            modifier = Modifier.clickable(role = Role.Button, onClickLabel = "Swap for another task", onClick = onReroll).padding(start = 28.dp, top = 16.dp, bottom = 16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PastRow(w: PastWeek, fmt: DateTimeFormatter) {
    val tint = w.picked?.let { rimColor(it.rim) } ?: Sky.Muted
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        TrialMarkStar(ShrineSky.markOf(w.status), tint, Modifier.size(24.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                w.picked?.let { ChallengeText.title(it) + " · " + ChallengeText.tierName(it.tier) } ?: "No sigil chosen",
                style = MaterialTheme.typography.bodyLarge,
                color = Sky.Silver,
            )
            Text(
                fmt.format(w.weekStart) + " > " + fmt.format(ChallengeGenerator.weekEndFor(w.weekStart)),
                style = MaterialTheme.typography.bodySmall,
                color = Sky.Muted,
            )
        }
        when (w.status) {
            WeekStatus.WON -> TrackedLabel("Won", color = Sky.Dust, size = 11.sp)
            WeekStatus.LOST -> TrackedLabel("Cold", color = Sky.Muted, size = 11.sp)
            else -> TrackedLabel("Skipped", color = Sky.Muted, size = 11.sp)
        }
    }
}
