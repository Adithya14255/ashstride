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
import androidx.compose.runtime.rememberCoroutineScope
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
import com.ashstride.app.domain.LedgerDay
import com.ashstride.app.domain.MendCheck
import com.ashstride.app.domain.StarChart
import com.ashstride.app.domain.StreakEngine
import com.ashstride.app.domain.Words
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.components.AshDialog
import com.ashstride.app.ui.components.Chevron
import com.ashstride.app.ui.components.Choice
import com.ashstride.app.ui.components.DialogButton
import com.ashstride.app.ui.components.Figure
import com.ashstride.app.ui.components.FigureLine
import com.ashstride.app.ui.components.FigureRow
import com.ashstride.app.ui.components.Page
import com.ashstride.app.ui.components.ScreenHeader
import com.ashstride.app.ui.components.SerifNumber
import com.ashstride.app.ui.components.SmallLabel
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.theme.Sky
import com.ashstride.app.ui.theme.Ui
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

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
    val byDate = remember(ledger) { ledger.associateBy { it.date } }
    val firstYear = ledger.firstOrNull()?.date?.year ?: today.year
    val lastMend = remember(ledger) { ledger.filter { it.mended }.maxByOrNull { it.date }?.date }

    Page(contentPadding, gap = 18.dp) {
        ScreenHeader("Streak")

        val s = snap
        if (s != null) {
            FigureRow {
                Figure(Fmt.n(s.streak.total), "days now", Modifier.weight(1f))
                FigureLine()
                Figure(Fmt.n(s.streak.pure), Words.FLAWLESS.lowercase(), Modifier.weight(1f))
                FigureLine()
                Figure(Fmt.n(s.streak.bestTotal), "best", Modifier.weight(1f))
            }
            SmallLabel(
                "${Words.count(inventory.menders, "Mender")} ready" +
                    (if (lastMend == null) "" else " · last mended day " + DateTimeFormatter.ofPattern("d MMMM", Locale.getDefault()).format(lastMend)),
                Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
            )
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
                else "${StarChart.litCount(stars)} of ${month.lengthOfMonth()} stars lit",
                color = Ui.Text,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            if (mode != 1) Legend()
            Text(
                if (mode == 1) "Tap a day to see it, mend it, or take a Mender back off it. A bright number on a band is a goal met, gold is mended, and a dashed gold line under a number marks a missed day a Mender can still repair."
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

    val sel = selected
    if (sel != null) {
        DayDialog(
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

@Composable
private fun DayDialog(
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
    val retrieve = StreakEngine.previewRetrieve(ledger, date, today)

    AshDialog(
        onDismissRequest = onDismiss,
        title = DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", Locale.getDefault()).format(date),
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (day != null) {
                    Text("${Fmt.n(day.steps)} of ${Fmt.n(day.goal)} steps · ${Fmt.km(day.distanceKm)}")
                    val status = when {
                        day.met && day.mended -> "Goal met, and also mended."
                        day.met -> "Goal met."
                        day.mended -> "Mended: counts for the streak, no steps or XP."
                        else -> "Goal missed."
                    }
                    Text(status, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (preview.allowed) {
                    Text(
                        "Mend this day? Total streak ${Fmt.n(preview.totalBefore)} → ${Fmt.n(preview.totalAfter)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Text(
                        "A mended day counts for streak and badges only. You can take the Mender back later to use it on another day, but this day then stops counting.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (menders <= 0) {
                        Text(
                            "You have no Menders. Win Hard or Legendary vigils in the Observatory to earn shards: three shards make a Mender.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else if (retrieve.allowed) {
                    Text(
                        "Take the Mender back? Total streak ${Fmt.n(retrieve.totalBefore)} → ${Fmt.n(retrieve.totalAfter)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    if (retrieve.bestAfter < retrieve.bestBefore) {
                        Text(
                            "Best streak ${Fmt.n(retrieve.bestBefore)} → ${Fmt.n(retrieve.bestAfter)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        if (retrieve.costsStreak) {
                            "The Mender goes back to your stash, ready for another missed day. This day stops counting, so the mended streak gets shorter."
                        } else {
                            "This day counts either way, so taking the Mender back costs nothing. It goes back to your stash."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (day != null && !day.met && !day.mended) {
                    val reason = when (preview.check) {
                        MendCheck.BELOW_FLOOR -> "Too few steps to mend: needs at least ${Fmt.n(StreakEngine.mendFloor(day.goal))} (25% of that day's goal)."
                        else -> "This day cannot be mended."
                    }
                    Text(reason, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        },
        confirmButton = {
            if (preview.allowed && menders > 0) {
                DialogButton(
                    "Use Mender",
                    enabled = !busy,
                    onClick = {
                        busy = true
                        scope.launch {
                            app.model.mend(date)
                            busy = false
                            onDismiss()
                        }
                    },
                )
            } else if (retrieve.allowed) {
                DialogButton(
                    "Take Mender back",
                    enabled = !busy,
                    onClick = {
                        busy = true
                        scope.launch {
                            app.model.retrieveMender(date)
                            busy = false
                            onDismiss()
                        }
                    },
                )
            } else {
                DialogButton("Close", onClick = onDismiss, quiet = true)
            }
        },
        dismissButton = {
            if ((preview.allowed && menders > 0) || retrieve.allowed) DialogButton("Cancel", onClick = onDismiss, quiet = true)
        },
    )
}
