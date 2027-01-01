package com.ashstride.app.ui.streak

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.font.FontWeight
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
import com.ashstride.app.ui.components.SmallLabel
import com.ashstride.app.ui.theme.Sky
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

/**
 * The month as an ordinary calendar, Monday first, open on the sky like everything else, with nothing but the numbers. A day
 * that met its goal is a bright, bold number on a soft band, and a run of such days joins into one long band along the week,
 * so a streak reads as a streak. A mended day is the same in gold. A missed day is a dim number. Today has a thin ring. A
 * missed day a Mender could still repair carries a dashed gold line under its number, so the days worth mending can be found
 * at a glance. Tapping a day opens the same day sheet as the star chart.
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
                SmallLabel(
                    d.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                )
            }
        }
        for (row in rows) {
            val counts = row.map { d -> d != null && StarChart.stateOf(byDate[d], d, today).let { it == StarState.MET || it == StarState.MENDED } }
            Row(Modifier.fillMaxWidth()) {
                for (i in 0 until 7) {
                    val date = row.getOrNull(i)
                    if (date == null) Box(Modifier.weight(1f).height(DAY_HEIGHT)) else {
                        val day = byDate[date]
                        val state = StarChart.stateOf(day, date, today)
                        val tappable = day != null && state != StarState.FUTURE && state != StarState.NO_DATA
                        DayCell(
                            date = date,
                            state = state,
                            isToday = date == today,
                            mendable = date in mendable,
                            joinLeft = i > 0 && counts[i] && counts.getOrElse(i - 1) { false },
                            joinRight = counts[i] && counts.getOrElse(i + 1) { false },
                            modifier = Modifier
                                .weight(1f)
                                .height(DAY_HEIGHT)
                                .then(if (tappable) Modifier.clickable { onDay(date) } else Modifier),
                        )
                    }
                }
            }
        }
        Legend(Modifier.fillMaxWidth().padding(top = 10.dp))
    }
}

private enum class Mark { MET, MENDED, MISSED, TODAY, MENDABLE }

/** What each look on the calendar means. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Legend(modifier: Modifier) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for ((mark, label) in listOf(Mark.MET to "Goal met", Mark.MENDED to "Mended", Mark.MISSED to "Missed", Mark.TODAY to "Today", Mark.MENDABLE to "Mendable")) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Canvas(Modifier.size(width = 22.dp, height = 16.dp)) {
                    val c = center
                    when (mark) {
                        Mark.MET -> drawBand(size.width, size.height, 0.9f, Sky.Fire.copy(alpha = BAND_ALPHA), joinLeft = false, joinRight = false)
                        Mark.MENDED -> drawBand(size.width, size.height, 0.9f, Sky.Dust.copy(alpha = BAND_ALPHA + 0.04f), joinLeft = false, joinRight = false)
                        Mark.MISSED -> drawLine(Sky.Muted.copy(alpha = 0.7f), Offset(c.x - 4.dp.toPx(), c.y), Offset(c.x + 4.dp.toPx(), c.y), 1.dp.toPx())
                        Mark.TODAY -> drawCircle(Sky.Fire, size.height * 0.46f, c, style = Stroke(1.2.dp.toPx()))
                        Mark.MENDABLE -> drawLine(
                            Sky.Dust, Offset(c.x - 6.dp.toPx(), c.y), Offset(c.x + 6.dp.toPx(), c.y), 1.4.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.5.dp.toPx(), 2.dp.toPx())),
                        )
                    }
                }
                Text(label, color = Sky.Muted, fontSize = 12.sp)
            }
        }
    }
}

private const val BAND_ALPHA = 0.20f

/** The same for all, so that the bands of neighbours meet exactly. */
private val DAY_HEIGHT = 48.dp

/** A soft capsule behind a number; a side that [joinLeft] / [joinRight] reaches the cell edge square, so neighbours run together. */
private fun DrawScope.drawBand(w: Float, h: Float, heightFraction: Float, color: Color, joinLeft: Boolean, joinRight: Boolean) {
    val bh = h * heightFraction
    val top = (h - bh) / 2f
    val inset = if (w > 40.dp.toPx()) 3.dp.toPx() else 1.dp.toPx()
    val round = CornerRadius(bh / 2f, bh / 2f)
    val square = CornerRadius.Zero
    val l = CornerRadius(if (joinLeft) 0f else round.x, if (joinLeft) 0f else round.y)
    val r = CornerRadius(if (joinRight) 0f else round.x, if (joinRight) 0f else round.y)
    val path = Path().apply {
        addRoundRect(
            RoundRect(
                left = if (joinLeft) 0f else inset, top = top, right = if (joinRight) w else w - inset, bottom = top + bh,
                topLeftCornerRadius = l, topRightCornerRadius = r, bottomRightCornerRadius = r, bottomLeftCornerRadius = l,
            ),
        )
    }
    drawPath(path, color)
}

@Composable
private fun DayCell(date: LocalDate, state: StarState, isToday: Boolean, mendable: Boolean, joinLeft: Boolean, joinRight: Boolean, modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val c = center
            when (state) {
                StarState.MET -> drawBand(size.width, size.height, 0.58f, Sky.Fire.copy(alpha = BAND_ALPHA), joinLeft, joinRight)
                StarState.MENDED -> drawBand(size.width, size.height, 0.58f, Sky.Dust.copy(alpha = BAND_ALPHA + 0.04f), joinLeft, joinRight)
                else -> Unit
            }
            if (isToday) drawCircle(Sky.Fire, minOf(size.width, size.height) * 0.30f, c, style = Stroke(1.2.dp.toPx()))
            if (mendable) {
                val y = c.y + minOf(size.width, size.height) * 0.22f
                drawLine(
                    Sky.Dust, Offset(c.x - 8.dp.toPx(), y), Offset(c.x + 8.dp.toPx(), y), 1.4.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.5.dp.toPx())),
                )
            }
        }
        val faint = state == StarState.FUTURE || state == StarState.NO_DATA
        Text(
            date.dayOfMonth.toString(),
            color = when {
                faint -> Sky.Muted.copy(alpha = 0.45f)
                state == StarState.MET -> Sky.Bright
                state == StarState.MENDED -> Sky.Dust
                state == StarState.PENDING -> Sky.Fire
                else -> Sky.Muted
            },
            fontSize = 15.sp,
            fontWeight = if (state == StarState.MET || state == StarState.MENDED) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}
