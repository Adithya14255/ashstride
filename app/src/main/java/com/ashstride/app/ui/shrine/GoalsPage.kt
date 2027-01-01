package com.ashstride.app.ui.shrine

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashstride.app.AshstrideApp
import com.ashstride.app.domain.FeatEngine
import com.ashstride.app.domain.FeatSpan
import com.ashstride.app.domain.FeatSummary
import com.ashstride.app.domain.FeatUnit
import com.ashstride.app.domain.Goal
import com.ashstride.app.domain.GoalRules
import com.ashstride.app.domain.Words
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.components.BackHeader
import com.ashstride.app.ui.components.Choice
import com.ashstride.app.ui.components.HairBar
import com.ashstride.app.ui.components.Page
import com.ashstride.app.ui.components.Section
import com.ashstride.app.ui.components.SkyBody
import com.ashstride.app.ui.components.SmallLabel
import com.ashstride.app.ui.components.rimColor
import com.ashstride.app.ui.guide.GuideTopic
import com.ashstride.app.ui.theme.Ui
import java.time.LocalDate
import kotlin.math.ceil

/** The great feats as goals: how far today, this week, this month or this year has got, and what comes next. */
@Composable
fun GoalsPage(app: AshstrideApp, contentPadding: PaddingValues, onBack: () -> Unit) {
    val ledger by app.model.ledger.collectAsStateWithLifecycle()
    val feats by app.model.feats.collectAsStateWithLifecycle()
    val today by app.model.today.collectAsStateWithLifecycle()
    var at by rememberSaveable { mutableIntStateOf(FeatSpan.WEEK.ordinal) }
    val span = FeatSpan.values()[at]
    val goals = remember(ledger, feats, today, span) { GoalRules.of(span, ledger, feats, today) }
    Page(contentPadding) {
        BackHeader("Goals", onBack, tip = GuideTopic.HONOR)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Choice(FeatSpan.values().map { it.label }, at, { at = it })
            SmallLabel(GoalText.time(span, today), Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        }
        for (g in goals) GoalSection(g, feats, today)
    }
}

/** One ladder: its four stars, lit once they were reached for the first time, and the way to the next one in the time that is running. */
@Composable
private fun GoalSection(goal: Goal, feats: FeatSummary, today: LocalDate) {
    val ladder = goal.ladder
    val rungs = FeatEngine.rungs(ladder)
    Section(ladder.label, note = "Your best: " + Fmt.feat(ladder.unit, feats.best(ladder))) {
        Row(Modifier.fillMaxWidth()) {
            rungs.forEachIndexed { i, def ->
                val lit = feats.has(def.id)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    LadderStar(
                        rim = def.rim, lit = lit, lineLeftLit = lit && i > 0 && feats.has(rungs[i - 1].id), lineRightLit = lit && i < rungs.lastIndex && feats.has(rungs[i + 1].id),
                        first = i == 0, last = i == rungs.lastIndex,
                    )
                    SmallLabel(def.glyph, color = if (lit) rimColor(def.rim) else Ui.Text3, textAlign = TextAlign.Center)
                }
            }
        }
        val next = goal.next
        if (next == null) {
            HairBar(1f, color = Ui.Gold)
            SkyBody("${ladder.span.now}: ${Fmt.feat(ladder.unit, goal.value)}. All four reached!", color = Ui.Gold)
        } else {
            HairBar((goal.value / next.threshold).toFloat(), color = Ui.Gold)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                SkyBody("${ladder.span.now}: ${Fmt.feat(ladder.unit, goal.value)} of ${next.amount(next.threshold)}", color = Ui.Text)
                SkyBody(GoalText.way(goal, GoalRules.daysLeft(ladder.span, today)))
                if (goal.new && goal.possible) SkyBody("${next.title}: a new badge, +${Fmt.n(next.honor)} honor", color = Ui.Gold)
            }
        }
    }
}

internal object GoalText {
    fun time(span: FeatSpan, today: LocalDate): String {
        val left = GoalRules.daysLeft(span, today)
        return when {
            span == FeatSpan.DAY -> "Until midnight"
            left == 1 -> "Today is the last day"
            else -> "${Words.count(left, "day")} left, today included"
        }
    }

    /** What it takes to get there: "About 5,900 steps a day". */
    fun way(goal: Goal, left: Int): String {
        val next = goal.next ?: return ""
        val span = goal.ladder.span
        if (!goal.possible) return "Out of reach ${span.now.lowercase()}. It starts anew next ${span.label.lowercase()}."
        return when (goal.ladder.unit) {
            FeatUnit.DAYS -> "${Words.count(ceil(next.threshold - goal.value).toInt(), "more day")} to keep"
            FeatUnit.MONTHS -> "${Words.count(ceil(next.threshold - goal.value).toInt(), "more month")} to fill"
            else -> {
                // Rounded up, so that who walks this much really gets there.
                val each = if (goal.ladder.unit == FeatUnit.KM) Fmt.km(ceil(goal.daily * 10) / 10) else "${Fmt.n((ceil(goal.daily / 100) * 100).toLong())} steps"
                if (left == 1) "$each more today" else "$each a day gets you there"
            }
        }
    }
}
