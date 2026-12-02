package com.ashstride.app.ui.streak

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashstride.app.AshstrideApp
import com.ashstride.app.domain.Constellations
import com.ashstride.app.domain.LedgerDay
import com.ashstride.app.domain.MendCheck
import com.ashstride.app.domain.MenderRules
import com.ashstride.app.domain.StarChart
import com.ashstride.app.domain.StreakEngine
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.components.AshButton
import com.ashstride.app.ui.components.AshCard
import com.ashstride.app.ui.components.AshGhostButton
import com.ashstride.app.ui.components.Chevron
import com.ashstride.app.ui.components.Pill
import com.ashstride.app.ui.components.ScreenHeader
import com.ashstride.app.ui.components.Segmented
import com.ashstride.app.ui.components.SkyBody
import com.ashstride.app.ui.components.StatTile
import com.ashstride.app.ui.components.TileDivider
import com.ashstride.app.ui.components.SerifNumber
import com.ashstride.app.ui.components.SkyLore
import com.ashstride.app.ui.components.TrackedLabel
import com.ashstride.app.ui.theme.Ui
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun StreakScreen(app: AshstrideApp, contentPadding: PaddingValues, onGoalClick: () -> Unit) {
    val model = app.model
    val ledger by model.ledger.collectAsStateWithLifecycle()
    val snap by model.snapshot.collectAsStateWithLifecycle()
    val today by model.today.collectAsStateWithLifecycle()
    val goal by model.goal.collectAsStateWithLifecycle()
    val inventory by model.inventory.collectAsStateWithLifecycle()

    var month by remember { mutableStateOf(YearMonth.from(LocalDate.now())) }
    var yearView by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<LocalDate?>(null) }
    val byDate = remember(ledger) { ledger.associateBy { it.date } }
    val firstYear = ledger.firstOrNull()?.date?.year ?: today.year
    val lastMend = remember(ledger) { ledger.filter { it.mended }.maxByOrNull { it.date }?.date }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = Ui.ScreenPad, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(Ui.Gap),
    ) {
        ScreenHeader("Streak", goal, onGoalClick)

        val s = snap
        if (s != null) {
            AshCard(spacing = 14.dp) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    StatTile(Fmt.n(s.streak.total), "Total", Modifier.weight(1f), accent = Ui.Ember)
                    TileDivider()
                    StatTile(Fmt.n(s.streak.pure), "Pure", Modifier.weight(1f).padding(start = 16.dp))
                    TileDivider()
                    StatTile(Fmt.n(s.streak.bestTotal), "Best", Modifier.weight(1f).padding(start = 16.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Pill("Menders ${inventory.menders} / ${MenderRules.MAX_MENDERS}", Ui.Gold)
                    Pill("${inventory.shards} / ${MenderRules.SHARDS_PER_MENDER} shards", Ui.Text2)
                }
                SkyBody(
                    if (lastMend == null) "No day has been mended yet" else "Last mended " + DateTimeFormatter.ofPattern("d MMM", Locale.getDefault()).format(lastMend),
                    color = Ui.Text3,
                )
            }
        }

        Segmented(listOf("Month", "Year"), if (yearView) 1 else 0, { yearView = it == 1 })

        if (!yearView) {
            val beast = Constellations.forMonth(month.monthValue)
            AshCard(spacing = 8.dp) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Arrow(left = true, enabled = month.year > firstYear || month.monthValue > 1 && month.year == firstYear) { month = month.minusMonths(1) }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        SerifNumber(
                            DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault()).format(month).uppercase(),
                            20.sp,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                        )
                        SkyLore("${beast.latin}  ·  ${beast.name}", color = Ui.Text3, textAlign = TextAlign.Center, maxLines = 2)
                    }
                    Arrow(left = false, enabled = month.isBefore(YearMonth.from(today))) { month = month.plusMonths(1) }
                }
                BeastChart(
                    month = month,
                    byDate = byDate,
                    today = today,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                    onDay = { selected = it },
                )
                val stars = remember(month, byDate, today) { StarChart.stars(month, byDate, today) }
                SkyBody(
                    "${StarChart.litCount(stars)} of ${month.lengthOfMonth()} stars lit",
                    color = Ui.Text2,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Legend()
            SkyBody(
                "Tap a star to see the day or mend it. Bigger stars mean more steps.",
                color = Ui.Text3,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            AshCard(spacing = 8.dp) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Arrow(left = true, enabled = month.year > firstYear) { month = month.minusYears(1) }
                    SerifNumber("THE YEAR'S SKY", 22.sp)
                    Arrow(left = false, enabled = month.year < today.year) { month = month.plusYears(1) }
                }
                Planisphere(
                    year = month.year,
                    byDate = byDate,
                    today = today,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                    onMonth = { month = it; yearView = false },
                )
            }
            Legend()
            SkyBody(
                "Tap a month to open its chart.",
                color = Ui.Text3,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(8.dp))
    }

    val sel = selected
    if (sel != null) {
        DaySheet(
            date = sel,
            day = byDate[sel],
            ledger = ledger,
            today = today,
            menders = inventory.menders,
            onDismiss = { selected = null },
            app = app,
        )
    }
}

@Composable
private fun Arrow(left: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(50))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Chevron(if (enabled) Ui.Text2 else Ui.Text3.copy(alpha = 0.3f), modifier = Modifier.size(12.dp), left = left)
    }
}

/** What the three kinds of star mean. */
@Composable
private fun Legend() {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        Pill("Met", Ui.Ember)
        Spacer(Modifier.width(8.dp))
        Pill("Mended", Ui.Gold)
        Spacer(Modifier.width(8.dp))
        Pill("Missed", Ui.Text3)
    }
}

/** A day opened from the chart, as a card rising from the bottom: its steps, and the mend if one is possible. */
@Composable
private fun DaySheet(
    date: LocalDate,
    day: LedgerDay?,
    ledger: List<LedgerDay>,
    today: LocalDate,
    menders: Int,
    onDismiss: () -> Unit,
    app: AshstrideApp,
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val preview = StreakEngine.previewMend(ledger, date, today)
    val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(Ui.Card)
                    .border(1.dp, Ui.StrokeHi, shape)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                    .navigationBarsPadding()
                    .padding(start = Ui.ScreenPad, end = Ui.ScreenPad, top = 22.dp, bottom = 22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.getDefault()).format(date),
                    style = MaterialTheme.typography.titleLarge,
                    color = Ui.Text,
                )
                if (day != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        when {
                            day.met -> Pill("Goal met", Ui.Good)
                            day.mended -> Pill("Mended", Ui.Gold)
                            else -> Pill("Goal missed", Ui.Bad)
                        }
                        Text("${Fmt.n(day.steps)} of ${Fmt.n(day.goal)} steps  |  ${Fmt.km(day.distanceKm)}", style = MaterialTheme.typography.bodySmall, color = Ui.Text2)
                    }
                    if (day.mended) {
                        SkyBody("Counts for the streak, no steps or XP.", color = Ui.Text3)
                    }
                }
                if (preview.allowed) {
                    Text(
                        "Mend this day? Total streak ${Fmt.n(preview.totalBefore)} -> ${Fmt.n(preview.totalAfter)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = Ui.Gold,
                    )
                    SkyBody("Using a Mender is permanent. A mended day counts for streak and badges only.", color = Ui.Text3)
                    if (menders <= 0) {
                        SkyBody(
                            "You have no Menders. Win Hard or Legendary trials at the Shrine to earn shards: three shards forge a Mender.",
                            color = Ui.Text3,
                        )
                    }
                    AshButton(
                        "Use Mender",
                        onClick = {
                            busy = true
                            scope.launch {
                                app.model.mend(date)
                                busy = false
                                onDismiss()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = menders > 0 && !busy,
                    )
                    AshGhostButton("Cancel", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
                } else {
                    if (day != null && !day.met && !day.mended) {
                        val reason = when (preview.check) {
                            MendCheck.BELOW_FLOOR -> "Too few steps to mend: needs at least ${Fmt.n(StreakEngine.mendFloor(day.goal))} (25% of that day's goal)."
                            else -> "This day cannot be mended."
                        }
                        SkyBody(reason, color = Ui.Text2)
                    }
                    AshGhostButton("Close", onClick = onDismiss, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}
