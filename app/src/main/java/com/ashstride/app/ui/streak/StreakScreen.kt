package com.ashstride.app.ui.streak

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashstride.app.AshstrideApp
import com.ashstride.app.domain.Constellations
import com.ashstride.app.domain.StarChart
import com.ashstride.app.domain.Words
import com.ashstride.app.domain.YearRecapEngine
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.celebrate.Celebration
import com.ashstride.app.ui.celebrate.MonthLitScene
import com.ashstride.app.ui.components.AshButton
import com.ashstride.app.ui.components.AshGhostButton
import com.ashstride.app.ui.components.Chevron
import com.ashstride.app.ui.components.Choice
import com.ashstride.app.ui.components.Figure
import com.ashstride.app.ui.components.FigureLine
import com.ashstride.app.ui.components.FigureRow
import com.ashstride.app.ui.components.FullScreenLayer
import com.ashstride.app.ui.components.Page
import com.ashstride.app.ui.components.ScreenHeader
import com.ashstride.app.ui.components.SerifNumber
import com.ashstride.app.ui.components.SmallLabel
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.guide.GuideTip
import com.ashstride.app.ui.guide.GuideTopic
import com.ashstride.app.ui.share.MonthCard
import com.ashstride.app.ui.share.MonthReel
import com.ashstride.app.ui.share.SharePage
import com.ashstride.app.ui.share.YearReel
import com.ashstride.app.ui.theme.Sky
import com.ashstride.app.ui.theme.Ui
import com.ashstride.app.ui.year.YearStory
import com.ashstride.app.ui.year.yearCard
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun StreakScreen(app: AshstrideApp, contentPadding: PaddingValues) {
    val model = app.model
    val ledger by model.ledger.collectAsStateWithLifecycle()
    val snap by model.snapshot.collectAsStateWithLifecycle()
    val today by model.today.collectAsStateWithLifecycle()
    val inventory by model.inventory.collectAsStateWithLifecycle()

    var month by remember { mutableStateOf(YearMonth.from(LocalDate.now())) }
    // 0 = the star chart of the month, 1 = an ordinary calendar of it, 2 = the year's sky.
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var monthMode by rememberSaveable { mutableIntStateOf(0) }
    val yearView = mode == 2
    var selected by remember { mutableStateOf<LocalDate?>(null) }
    var story by rememberSaveable { mutableStateOf<Int?>(null) }
    var film by remember { mutableStateOf<Celebration.MonthLit?>(null) }
    var share by remember { mutableStateOf<YearMonth?>(null) }
    var shareYear by remember { mutableStateOf<Int?>(null) }
    val name by model.uiPrefs.nameFlow.collectAsStateWithLifecycle("")
    val flame by model.flame.collectAsStateWithLifecycle()
    val byDate = remember(ledger) { ledger.associateBy { it.date } }
    val firstYear = ledger.firstOrNull()?.date?.year ?: today.year
    val lastMend = remember(ledger) { ledger.filter { it.mended }.maxByOrNull { it.date }?.date }

    Page(contentPadding, gap = 18.dp) {
        ScreenHeader("Streak", tip = GuideTopic.STREAK)

        val s = snap
        if (s != null) {
            FigureRow {
                Figure(Fmt.n(s.streak.total), "days now", Modifier.weight(1f))
                FigureLine()
                Figure(Fmt.n(s.streak.pure), Words.FLAWLESS.lowercase(), Modifier.weight(1f))
                FigureLine()
                Figure(Fmt.n(s.streak.bestTotal), "best", Modifier.weight(1f))
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                SmallLabel(
                    "${Words.count(inventory.menders, "Mender")} ready" +
                        (if (lastMend == null) "" else " · last mended day " + DateTimeFormatter.ofPattern("d MMMM", Locale.getDefault()).format(lastMend)),
                    Modifier.weight(1f, fill = false), textAlign = TextAlign.Center,
                )
                GuideTip(GuideTopic.MENDERS)
            }
        }

        Choice(listOf("Sky", "Calendar", "Year"), mode, onSelect = { mode = it; if (it != 2) monthMode = it })

        if (!yearView) {
            val beast = Constellations.forMonth(month.monthValue)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Arrow(left = true, enabled = month.year > firstYear || month.monthValue > 1 && month.year == firstYear) { month = month.minusMonths(1) }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    SerifNumber(
                        DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()).format(month),
                        24.sp,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                    )
                    SmallLabel("${beast.latin} · ${beast.name}", textAlign = TextAlign.Center, maxLines = 2)
                }
                Arrow(left = false, enabled = month.isBefore(YearMonth.from(today))) { month = month.plusMonths(1) }
            }

            if (mode == 1) {
                MonthCalendar(month, ledger, byDate, today, Modifier.fillMaxWidth(), onDay = { selected = it })
            } else {
                BeastChart(
                    month = month,
                    byDate = byDate,
                    today = today,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                    onDay = { selected = it },
                )
            }

            val stars = remember(month, byDate, today) { StarChart.stars(month, byDate, today) }
            Text(
                if (mode == 1) "${StarChart.litCount(stars)} of ${month.lengthOfMonth()} days kept"
                else if (stars.all { it.lit }) "Fully lit: all ${stars.size} stars"
                else "${StarChart.litCount(stars)} of ${month.lengthOfMonth()} stars lit",
                color = Ui.Text,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            if (mode != 1 && stars.all { it.lit }) AshButton("Watch it light up", { film = model.monthLit(month) }, Modifier.align(Alignment.CenterHorizontally))
            if (stars.any { it.lit }) AshGhostButton("Share this month", { share = month }, Modifier.align(Alignment.CenterHorizontally))
            if (mode != 1) Legend()
            Text(
                if (mode == 1) "Tap a day to open it, mend it, or take a Mender back off it."
                else "Tap a star to see the day or mend it. Bigger stars mean more steps.",
                color = Ui.Text3,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Arrow(left = true, enabled = month.year > firstYear) { month = month.minusYears(1) }
                SerifNumber("${month.year}", 24.sp)
                Arrow(left = false, enabled = month.year < today.year) { month = month.plusYears(1) }
            }
            // In the first days of January there is nothing to tell of the new year yet: then the last one still stands here.
            val told = remember(ledger, month.year, today) {
                listOf(month.year, today.year - 1).firstOrNull { (it == month.year || month.year == today.year) && YearRecapEngine.of(it, ledger, model.story.waypoints.map { w -> w.km }, today) != null }
            }
            if (told != null) {
                AshButton("Play your $told", { story = told }, Modifier.align(Alignment.CenterHorizontally))
                AshGhostButton(if (told == month.year) "Share this year" else "Share your $told", { shareYear = told }, Modifier.align(Alignment.CenterHorizontally))
            }
            Planisphere(
                year = month.year,
                byDate = byDate,
                today = today,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                onMonth = { month = it; mode = monthMode },
            )
            Text(
                "Tap a month to open its chart.",
                color = Ui.Text3,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            Legend()
        }
    }

    story?.let { year ->
        val recap = remember(ledger, year, today) { YearRecapEngine.of(year, ledger, model.story.waypoints.map { it.km }, today) }
        if (recap != null) FullScreenLayer({ story = null }) { YearStory(app, recap) { story = null } }
    }
    film?.let { FullScreenLayer({ film = null }) { MonthLitScene(it) { film = null } } }
    share?.let { m ->
        val star = flame ?: snap?.flame
        if (star != null) FullScreenLayer({ share = null }) { SharePage(remember(m, byDate, today, star) { MonthReel(MonthCard(m, byDate, today, star)) }) { share = null } }
    }
    shareYear?.let { year ->
        val reel = remember(ledger, year, today, name) {
            YearRecapEngine.of(year, ledger, model.story.waypoints.map { it.km }, today)?.let { YearReel(yearCard(it, name, model.story), byDate, today) }
        }
        if (reel != null) FullScreenLayer({ shareYear = null }) { SharePage(reel) { shareYear = null } }
    }
    val sel = selected
    if (sel != null) {
        FullScreenLayer({ selected = null }) { DayPage(app, sel, onDate = { selected = it }) { selected = null } }
    }
}

@Composable
internal fun Arrow(left: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).clickable(enabled = enabled, role = Role.Button, onClickLabel = if (left) "Earlier" else "Later", onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Chevron(if (enabled) Ui.Text else Ui.Text3.copy(alpha = 0.35f), left = left, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun Legend() {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        LegendMark(0, "Met")
        LegendMark(1, "Mended")
        LegendMark(2, "Missed")
        LegendMark(3, "Today")
    }
}

@Composable
private fun LegendMark(kind: Int, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(20.dp)) {
            val c = center
            when (kind) {
                0 -> drawPath(sparklePath(c.x, c.y, 8.dp.toPx(), 2.4.dp.toPx()), Sky.Bright)
                1 -> drawCircle(Sky.Dust, 4.dp.toPx(), c)
                2 -> drawCircle(Sky.Muted.copy(alpha = 0.7f), 3.dp.toPx(), c, style = Stroke(1.dp.toPx()))
                else -> drawCircle(Sky.Fire, 7.dp.toPx(), c, style = Stroke(1.2.dp.toPx()))
            }
        }
        Spacer(Modifier.width(4.dp))
        Text(label, color = Ui.Text3, style = MaterialTheme.typography.bodySmall)
    }
}
