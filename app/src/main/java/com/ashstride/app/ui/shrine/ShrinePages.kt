package com.ashstride.app.ui.shrine

import com.ashstride.app.ui.guide.GuideTopic
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashstride.app.AshstrideApp
import com.ashstride.app.domain.ChallengeGenerator
import com.ashstride.app.domain.ChallengeText
import com.ashstride.app.domain.FeatEngine
import com.ashstride.app.domain.FeatLadder
import com.ashstride.app.domain.FeatSummary
import com.ashstride.app.domain.HonorRules
import com.ashstride.app.domain.MenderRules
import com.ashstride.app.domain.ShrineSky
import com.ashstride.app.domain.WeekStatus
import com.ashstride.app.domain.Words
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.PastWeek
import com.ashstride.app.ui.components.AshButton
import com.ashstride.app.ui.components.BackHeader
import com.ashstride.app.ui.components.HairBar
import com.ashstride.app.ui.components.Page
import com.ashstride.app.ui.components.Section
import com.ashstride.app.ui.components.SerifNumber
import com.ashstride.app.ui.components.SkyBody
import com.ashstride.app.ui.components.SmallLabel
import com.ashstride.app.ui.components.StatRow
import com.ashstride.app.ui.components.rimColor
import com.ashstride.app.ui.theme.Ui
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

/** The number a page is about, large and centred, with what it counts below it. */
@Composable
private fun PageFigure(value: String, label: String) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SerifNumber(value, 52.sp, textAlign = TextAlign.Center)
        SkyBody(label, textAlign = TextAlign.Center)
    }
}

/** Menders: how many you hold, the shards on the way to the next one, and where both come from. */
@Composable
fun MendersPage(app: AshstrideApp, contentPadding: PaddingValues, onBack: () -> Unit) {
    val inventory by app.model.inventory.collectAsStateWithLifecycle()
    Page(contentPadding) {
        BackHeader("Menders", onBack, tip = GuideTopic.MENDERS)
        PageFigure(Fmt.n(inventory.menders), if (inventory.menders == 1) "Mender ready to use" else "Menders ready to use")
        Section("Next Mender", note = "${inventory.shards} of ${MenderRules.SHARDS_PER_MENDER} shards", tip = GuideTopic.SHARDS) { ShardStars(inventory.shards) }
        Section("What it does") {
            SkyBody("A Mender repairs one missed day, so your streak goes on as if you had met your goal. Open the day on the Streak page to use one. You can take it back off that day later and use it somewhere else.")
        }
        Section("Where shards come from") {
            StatRow("A Hard vigil", "1")
            StatRow("A Legendary vigil", "2")
            StatRow("${Fmt.n(HonorRules.SHARD_COST)} honor", "1")
            SkyBody("Long streaks, lifetime steps and far places on the journey pay shards too. There is no limit to how many Menders you can hold.")
        }
    }
}

/** Honor: what it is worth, and the great efforts that earn it. */
@Composable
fun HonorPage(app: AshstrideApp, contentPadding: PaddingValues, onBack: () -> Unit) {
    val feats by app.model.feats.collectAsStateWithLifecycle()
    val honor by app.model.honor.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    Page(contentPadding) {
        BackHeader("Honor", onBack, tip = GuideTopic.HONOR)
        PageFigure(Fmt.n(honor.balance), "honor to spend")
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            HairBar(honor.balance.coerceAtMost(HonorRules.SHARD_COST) / HonorRules.SHARD_COST.toFloat(), color = Ui.Gold)
            AshButton(
                "Trade ${Fmt.n(HonorRules.SHARD_COST)} honor for 1 shard",
                enabled = honor.canRedeem,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    scope.launch {
                        val ok = app.model.redeemHonor()
                        Toast.makeText(context, if (ok) "One shard added" else "That did not work just now", Toast.LENGTH_SHORT).show()
                    }
                },
            )
            SmallLabel(
                when {
                    honor.redeemedThisWeek >= HonorRules.WEEKLY_LIMIT -> "You have traded for ${HonorRules.WEEKLY_LIMIT} shards this week. Your honor keeps until next Monday."
                    honor.balance < HonorRules.SHARD_COST -> "${Fmt.n(HonorRules.SHARD_COST - honor.balance)} more honor for the next shard. At most ${HonorRules.WEEKLY_LIMIT} shards a week."
                    else -> "${honor.redeemedThisWeek} of ${HonorRules.WEEKLY_LIMIT} shards traded this week."
                },
                Modifier.fillMaxWidth(), textAlign = TextAlign.Center, maxLines = 4,
            )
        }
        SkyBody("Honor comes from great feats: single big efforts, whenever they happen. The first time earns a badge and the full honor, and every repeat half as much as the one before, down to a fixed minimum. You have ${Words.count(feats.records.size, "feat")}.")
        for (ladder in FeatLadder.values()) LadderSection(feats, ladder)
    }
}

@Composable
private fun LadderSection(feats: FeatSummary, ladder: FeatLadder) {
    val rungs = FeatEngine.rungs(ladder)
    val lit = ShrineSky.ladderLit(feats, ladder)
    val next = FeatEngine.nextRung(feats, ladder)
    val best = feats.best(ladder)
    Section(ladder.label, note = "Your best: " + (if (ladder == FeatLadder.DAY_DISTANCE) Fmt.km(best) else Fmt.n(best.toLong()))) {
        Row(Modifier.fillMaxWidth()) {
            rungs.forEachIndexed { i, def ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LadderStar(rim = def.rim, lit = i < lit, lineLeftLit = i < lit, lineRightLit = i + 1 < lit, first = i == 0, last = i == rungs.lastIndex)
                    SmallLabel(def.glyph, color = if (i < lit) rimColor(def.rim) else Ui.Text3, textAlign = TextAlign.Center)
                }
            }
        }
        if (next == null) {
            SkyBody("All of them reached.", color = Ui.Gold)
        } else {
            HairBar((best / next.threshold).toFloat(), color = Ui.Gold)
            SkyBody("Next: ${next.title}. ${next.description.trimEnd('.')}, for ${Fmt.n(next.honor)} honor.")
        }
    }
}

/** The vigils of past weeks: one star for each one won, and the last weeks as a list. */
@Composable
fun VigilsPage(app: AshstrideApp, contentPadding: PaddingValues, onBack: () -> Unit) {
    val wins by app.model.wins.collectAsStateWithLifecycle()
    val shrine by app.model.shrine.collectAsStateWithLifecycle()
    val past = shrine?.past.orEmpty()
    Page(contentPadding) {
        BackHeader("Vigils won", onBack)
        if (wins.isEmpty()) {
            SkyBody("No vigil won yet. The first one lights the first star here.")
        } else {
            PageFigure(Fmt.n(wins.size), "one star for each")
            TrialSky(wins.size)
        }
        if (past.isNotEmpty()) Section("Past weeks") { for (w in past) PastRow(w) }
    }
}

@Composable
private fun PastRow(w: PastWeek) {
    val fmt = DateTimeFormatter.ofPattern("d MMM", Locale.getDefault())
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        TrialMarkStar(ShrineSky.markOf(w.status), w.picked?.let { rimColor(it.rim) } ?: Ui.Text3, Modifier.size(26.dp))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(w.picked?.let { ChallengeText.title(it) } ?: "None chosen", style = MaterialTheme.typography.bodyLarge, color = Ui.Text)
            SmallLabel(listOfNotNull(w.picked?.let { ChallengeText.tierName(it.tier) }, fmt.format(w.weekStart) + " to " + fmt.format(ChallengeGenerator.weekEndFor(w.weekStart))).joinToString(" · "))
        }
        when (w.status) {
            WeekStatus.WON -> SmallLabel("Won", color = Ui.Gold)
            WeekStatus.LOST -> SmallLabel("Missed")
            else -> SmallLabel("Skipped")
        }
    }
}
