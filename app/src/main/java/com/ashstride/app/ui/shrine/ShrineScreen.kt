@file:OptIn(ExperimentalFoundationApi::class)

package com.ashstride.app.ui.shrine

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashstride.app.AshstrideApp
import com.ashstride.app.domain.Challenge
import com.ashstride.app.domain.ChallengeGenerator
import com.ashstride.app.domain.ChallengeOdds
import com.ashstride.app.domain.ChallengeText
import com.ashstride.app.domain.RerollRules
import com.ashstride.app.domain.ShrineSky
import com.ashstride.app.domain.WeekStatus
import com.ashstride.app.domain.Words
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.ShrineState
import com.ashstride.app.ui.SubScreen
import com.ashstride.app.ui.components.AshButton
import com.ashstride.app.ui.components.AshDialog
import com.ashstride.app.ui.components.AshGhostButton
import com.ashstride.app.ui.components.DialogButton
import com.ashstride.app.ui.components.Figure
import com.ashstride.app.ui.components.FigureLine
import com.ashstride.app.ui.components.FigureRow
import com.ashstride.app.ui.components.LinkRow
import com.ashstride.app.ui.components.Page
import com.ashstride.app.ui.components.ScreenHeader
import com.ashstride.app.ui.components.SerifNumber
import com.ashstride.app.ui.components.SkyBody
import com.ashstride.app.ui.components.SkyHair
import com.ashstride.app.ui.components.SkyLore
import com.ashstride.app.ui.components.SmallLabel
import com.ashstride.app.ui.components.rimColor
import com.ashstride.app.ui.guide.GuideTopic
import com.ashstride.app.ui.rememberSafeScope
import com.ashstride.app.ui.theme.Ui
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * The Observatory: the vigil of the week in the eyepiece of a telescope. While the week is open, a swipe shows the three on offer
 * and one of them can be chosen; afterwards the chosen one stands there alone and lights up. Menders, honor and the vigils of past
 * weeks have pages of their own, opened from the three figures below.
 */
@Composable
fun ShrineScreen(app: AshstrideApp, contentPadding: PaddingValues, onOpen: (SubScreen) -> Unit) {
    val model = app.model
    val shrine by model.shrine.collectAsStateWithLifecycle()
    val inventory by model.inventory.collectAsStateWithLifecycle()
    val honor by model.honor.collectAsStateWithLifecycle()
    val journey by model.journey.collectAsStateWithLifecycle()
    val snap by model.snapshot.collectAsStateWithLifecycle()
    val wins by model.wins.collectAsStateWithLifecycle()
    val scope = rememberSafeScope()
    var confirm by remember { mutableStateOf<Challenge?>(null) }
    val dayFmt = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.getDefault())

    val sh = shrine
    val picked = sh?.picked
    val nextWeek = sh?.let { dayFmt.format(ChallengeGenerator.weekEndFor(it.weekStart).plusDays(1)) }
    Page(contentPadding, gap = 18.dp) {
        ScreenHeader(
            "Observatory",
            when {
                sh == null -> "Loading..."
                sh.status == ShrineState.NONE -> "Your first vigils appear once your history has loaded."
                sh.status == WeekStatus.OPEN -> "A vigil is a task for the week. Pick one, ${Words.count(sh.daysLeft, "day")} left."
                sh.status == WeekStatus.WON -> "This week's vigil is won. New ones come on $nextWeek."
                else -> "Your vigil for this week, ${Words.count(sh.daysLeft, "day")} left. New ones come on $nextWeek."
            },
            tip = GuideTopic.VIGILS,
        )

        val vigils = if (picked != null) listOf(picked) else sh?.offers.orEmpty()
        if (sh != null && vigils.isNotEmpty()) {
            val pager = rememberPagerState { vigils.size }
            val shown = vigils[pager.currentPage.coerceIn(vigils.indices)]
            Lens(
                vigils, pager,
                chosen = picked != null,
                plan = { ShrineSky.plan(it, sh.soFar[it.id]) },
                fraction = sh.soFar[shown.id]?.fraction?.toFloat() ?: 0f,
            )
            Crossfade(shown, animationSpec = tween(260), label = "vigil") { c -> VigilText(sh, c) }

            if (picked == null && sh.canPick) {
                val streak = snap?.streak?.total ?: 0
                val level = snap?.level?.level ?: 1
                val rerolls = RerollRules.left(sh.offers, streak, level)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AshButton("Choose", onClick = { confirm = shown }, modifier = Modifier.weight(1f))
                    AshGhostButton(
                        "Reroll ($rerolls left)", enabled = rerolls > 0, modifier = Modifier.weight(1f),
                        onClick = { scope.launch { model.rerollChallenge(sh.weekStart, shown.id) } },
                    )
                }
                RerollRules.nextHint(streak, level)?.let { SmallLabel(it.replace("One more", "One more reroll"), Modifier.fillMaxWidth(), textAlign = TextAlign.Center) }
            }
            if (sh.status == WeekStatus.WON) {
                journey?.let { model.story.sceneFor(it.chapter.id).won }?.let { SkyLore(it, Modifier.fillMaxWidth(), textAlign = TextAlign.Center) }
            }
        }

        Column(Modifier.padding(top = 4.dp)) {
            SkyHair()
            FigureRow(Modifier.padding(top = 8.dp)) {
                Figure(Fmt.n(inventory.menders), "Menders", Modifier.weight(1f)) { onOpen(SubScreen.MENDERS) }
                FigureLine()
                Figure(Fmt.n(honor.balance), "Honor", Modifier.weight(1f)) { onOpen(SubScreen.HONOR) }
                FigureLine()
                Figure(Fmt.n(wins.size), "Vigils won", Modifier.weight(1f)) { onOpen(SubScreen.VIGILS) }
            }
        }
        LinkRow("Goals", "This week, this month, this year") { onOpen(SubScreen.GOALS) }
    }

    val c = confirm
    if (c != null) {
        AshDialog(
            onDismissRequest = { confirm = null },
            title = "Choose ${ChallengeText.title(c)}?",
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(ChallengeText.describe(c))
                    Text(ChallengeText.rewardText(c), color = Ui.Gold)
                    Text("You cannot change it afterwards, and the other two are gone for this week.")
                }
            },
            confirmButton = {
                DialogButton("Choose", onClick = {
                    val ws = shrine?.weekStart
                    confirm = null
                    if (ws != null) scope.launch { model.pickChallenge(ws, c.id) }
                })
            },
            dismissButton = { DialogButton("Cancel", onClick = { confirm = null }, quiet = true) },
        )
    }
}

/** What the vigil in the eyepiece asks for, what it gives and how far you are. */
@Composable
private fun VigilText(sh: ShrineState, c: Challenge) {
    val progress = sh.soFar[c.id]
    Column(
        // The three are not equally long; a common height keeps the buttons in their place while you look through them.
        Modifier.fillMaxWidth().heightIn(min = 166.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        SmallLabel(ChallengeText.tierName(c.tier) + " vigil", color = rimColor(c.rim), textAlign = TextAlign.Center)
        SerifNumber(ChallengeText.title(c), 30.sp, textAlign = TextAlign.Center, maxLines = 2)
        SkyBody(ChallengeText.describe(c), color = Ui.Text, textAlign = TextAlign.Center)
        SkyBody(ChallengeText.rewardText(c), color = Ui.Gold, textAlign = TextAlign.Center)
        if (progress != null) {
            SkyBody(
                if (sh.status == WeekStatus.WON) "Done: " + ChallengeText.progress(c, progress) else "This week so far: " + ChallengeText.progress(c, progress),
                textAlign = TextAlign.Center,
            )
        }
        ChallengeOdds.label(sh.odds[c.id])?.let { SmallLabel("$it.", textAlign = TextAlign.Center) }
    }
}
