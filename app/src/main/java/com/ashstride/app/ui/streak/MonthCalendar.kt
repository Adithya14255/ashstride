package com.ashstride.app.ui.streak

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.Text
import com.ashstride.app.domain.LedgerDay
import com.ashstride.app.domain.StarChart
import com.ashstride.app.domain.StarState
import com.ashstride.app.domain.StreakEngine
import com.ashstride.app.ui.components.TrackedLabel
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.theme.Sky
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * The month as an ordinary calendar, Monday first, open on the sky like everything else. A lit day is a star, a mended day
 * a gold dot, a missed day a hollow ring, today an amber ring. A missed day a Mender could still repair carries a dashed
 * gold ring, so the days worth mending can be found at a glance. Tapping a day opens the same day sheet as the star chart.
 */
@Composable
fun MonthCalendar(
    month: YearMonth,
    ledger: List<LedgerDay>,
    byDate: Map<LocalDate, LedgerDay>,
    today: LocalDate,
    modifier: Modifier = Modifier,
    onDay: (LocalDate) -> Unit,
) {
    val mendable = remember(month, ledger, today) {
        (1..month.lengthOfMonth()).map { month.atDay(it) }
            .filter { !it.isAfter(today) && byDate[it] != null && StreakEngine.previewMend(ledger, it, today).allowed }
            .toSet()
    }
    val lead = month.atDay(1).dayOfWeek.value - 1 // Monday = 0
    val cells: List<LocalDate?> = List(lead) { null } + (1..month.lengthOfMonth()).map { month.atDay(it) }
    val rows = cells.chunked(7)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth()) {
            for (d in DayOfWeek.values()) {
                TrackedLabel(
                    d.getDisplayName(TextStyle.SHORT, Locale.getDefault()).uppercase(),
                    size = 10.sp,
                    spacing = 1.sp,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
        for (row in rows) {
            Row(Modifier.fillMaxWidth()) {
                for (i in 0 until 7) {
                    val date = row.getOrNull(i)
                    if (date == null) Box(Modifier.weight(1f).aspectRatio(1f)) else {
                        val day = byDate[date]
                        val state = StarChart.stateOf(day, date, today)
                        val tappable = day != null && state != StarState.FUTURE && state != StarState.NO_DATA
                        DayCell(
                            date = date,
                            state = state,
                            mendable = date in mendable,
                            modifier = Modifier
                                .weight(1f)
                                .aspectRatio(1f)
                                .heightIn(min = 44.dp)
                                .then(if (tappable) Modifier.clickable { onDay(date) } else Modifier),
                        )
                    }
                }
            }
        }
        Legend(Modifier.fillMaxWidth().padding(top = 10.dp))
    }
}

private enum class Mark { LIT, MENDED, MISSED, TODAY, MENDABLE }

/** What each mark on the calendar means. */
@Composable
private fun Legend(modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        for ((mark, label) in listOf(Mark.LIT to "Lit", Mark.MENDED to "Mended", Mark.MISSED to "Missed", Mark.TODAY to "Today", Mark.MENDABLE to "Mendable")) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Canvas(Modifier.size(14.dp)) {
                    val c = center
                    val r = size.minDimension * 0.36f
                    when (mark) {
                        Mark.LIT -> drawPath(sparklePath(c.x, c.y, r * 1.2f, r * 0.34f), Sky.Bright.copy(alpha = 0.9f))
                        Mark.MENDED -> drawCircle(Sky.Dust, r * 0.7f, c)
                        Mark.MISSED -> drawCircle(Sky.Muted.copy(alpha = 0.6f), r, c, style = Stroke(1.dp.toPx()))
                        Mark.TODAY -> drawCircle(Sky.Fire, r, c, style = Stroke(1.4.dp.toPx()))
                        Mark.MENDABLE -> drawCircle(
                            Sky.Dust.copy(alpha = 0.9f), r * 1.1f, c,
                            style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.dp.toPx(), 2.dp.toPx()))),
                        )
                    }
                }
                Text(label, color = Sky.Muted, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun DayCell(date: LocalDate, state: StarState, mendable: Boolean, modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val c = center
            val r = minOf(size.width, size.height) * 0.36f
            when (state) {
                StarState.MET -> {
                    drawCircle(Sky.Fire.copy(alpha = 0.22f), r * 1.15f, c)
                    drawPath(sparklePath(c.x, c.y, r * 1.05f, r * 0.30f), Sky.Bright.copy(alpha = 0.9f))
                }
                StarState.MENDED -> {
                    drawCircle(Sky.Dust.copy(alpha = 0.28f), r * 1.1f, c)
                    drawCircle(Sky.Dust, r * 0.55f, c)
                }
                StarState.MISSED -> drawCircle(Sky.Muted.copy(alpha = 0.6f), r * 0.8f, c, style = Stroke(1.dp.toPx()))
                StarState.PENDING -> drawCircle(Sky.Fire, r, c, style = Stroke(1.4.dp.toPx()))
                else -> Unit
            }
            if (mendable) {
                drawCircle(
                    Sky.Dust.copy(alpha = 0.9f), r * 1.12f, c,
                    style = Stroke(1.2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))),
                )
            }
        }
        val faint = state == StarState.FUTURE || state == StarState.NO_DATA
        Text(
            date.dayOfMonth.toString(),
            color = when {
                faint -> Sky.Muted.copy(alpha = 0.55f)
                state == StarState.MET -> Sky.Bright
                state == StarState.MENDED -> Sky.Dust
                else -> Sky.Silver
            },
            fontSize = 13.sp,
        )
    }
}
