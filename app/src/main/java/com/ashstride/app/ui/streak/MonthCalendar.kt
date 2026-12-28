package com.ashstride.app.ui.streak

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ashstride.app.domain.FlameInfo
import com.ashstride.app.domain.SkyDay
import com.ashstride.app.domain.SkyDays
import com.ashstride.app.domain.StarState
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.components.SmallLabel
import com.ashstride.app.ui.components.StarStills
import com.ashstride.app.ui.components.rememberReduceMotion
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.components.starPalette
import com.ashstride.app.ui.components.starPreviewInfo
import com.ashstride.app.ui.theme.LabelSans
import com.ashstride.app.ui.theme.Sky
import com.ashstride.app.ui.theme.Ui
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The star of a day in the look it had: flawless, with the gold dust of a Mender, or plain. */
fun SkyDay.look(): FlameInfo = starPreviewInfo(star).copy(pure = pure && state != StarState.MENDED, hasMendSeam = state == StarState.MENDED)

private const val STILL_PX = 132

/**
 * The month as a calendar, Monday first, in which every day is the star your streak had that evening. The ring round it is that day's
 * share of the goal, gold for a mended day; a day with half as much again carries a glint. Days in a row hang on one thread of light.
 * A missed day is an empty ring, dashed in gold while a Mender can still repair it.
 */
@Composable
fun MonthCalendar(month: YearMonth, days: Map<LocalDate, SkyDay>, today: LocalDate, goal: Int, mendable: Set<LocalDate>, modifier: Modifier = Modifier, onDay: (LocalDate) -> Unit) {
    val cells: List<SkyDay?> = remember(month, days, today, goal) {
        List(month.atDay(1).dayOfWeek.value - 1) { null } + (1..month.lengthOfMonth()).map { SkyDays.of(month.atDay(it), days, today, goal) }
    }
    // The stars of the month are drawn once, off the screen; the page then only shows pictures.
    val looks = remember(cells) { cells.filterNotNull().filter { it.lit }.map { it.look() }.distinctBy { Triple(it.star, it.pure, it.hasMendSeam) } }
    val stills by produceState(emptyMap<Triple<Int, Boolean, Boolean>, ImageBitmap>(), looks) {
        value = withContext(Dispatchers.Default) { looks.associate { Triple(it.star, it.pure, it.hasMendSeam) to StarStills.load(it, STILL_PX) } }
    }
    val still = rememberReduceMotion()
    val rise = remember(month) { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(month) { rise.animateTo(1f, tween(900, easing = LinearEasing)) }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
            for (d in DayOfWeek.values()) {
                SmallLabel(d.getDisplayName(TextStyle.SHORT, Locale.getDefault()), Modifier.weight(1f), textAlign = TextAlign.Center, maxLines = 1)
            }
        }
        cells.chunked(7).forEachIndexed { r, row ->
            Row(Modifier.fillMaxWidth()) {
                for (i in 0 until 7) {
                    val day = row.getOrNull(i)
                    if (day == null) Box(Modifier.weight(1f).height(CELL)) else {
                        val at = (r * 7 + i) / 42f
                        DayCell(
                            day, stills[day.look().let { Triple(it.star, it.pure, it.hasMendSeam) }], day.date == today, day.date in mendable,
                            joinLeft = i > 0 && day.lit && row.getOrNull(i - 1)?.lit == true, joinRight = day.lit && row.getOrNull(i + 1)?.lit == true,
                            Modifier.weight(1f).graphicsLayer {
                                val x = ((rise.value - at * 0.55f) / 0.45f).coerceIn(0f, 1f).let { 1f - (1f - it) * (1f - it) }
                                alpha = x
                                scaleX = 0.6f + 0.4f * x
                                scaleY = scaleX
                            },
                            onDay,
                        )
                    }
                }
            }
        }
        Legend(Modifier.fillMaxWidth().padding(top = 10.dp))
    }
}

private val CELL = 62.dp

/** The day counts for the streak, or is today and may still. */
private val SkyDay.lit: Boolean get() = state == StarState.MET || state == StarState.MENDED

@Composable
private fun DayCell(day: SkyDay, star: ImageBitmap?, isToday: Boolean, mendable: Boolean, joinLeft: Boolean, joinRight: Boolean, modifier: Modifier, onDay: (LocalDate) -> Unit) {
    val open = day.state != StarState.FUTURE && day.state != StarState.NO_DATA
    val words = remember(day, mendable) {
        DateTimeFormatter.ofPattern("d MMMM", Locale.getDefault()).format(day.date) + ", " + when (day.state) {
            StarState.MET -> "${Fmt.n(day.steps)} steps, goal met"
            StarState.MENDED -> "mended"
            StarState.MISSED -> "missed" + if (mendable) ", a Mender can repair it" else ""
            StarState.PENDING -> "today, ${Fmt.n(day.steps)} steps"
            else -> "nothing stored"
        }
    }
    Box(
        modifier.height(CELL).clip(RoundedCornerShape(Ui.RadiusSmall))
            .then(if (open) Modifier.clickable { onDay(day.date) } else Modifier)
            .clearAndSetSemantics { contentDescription = words; if (open) { role = Role.Button; onClick { onDay(day.date); true } } },
        contentAlignment = Alignment.TopCenter,
    ) {
        Canvas(Modifier.fillMaxSize()) { drawDay(day, star, isToday, mendable, joinLeft, joinRight) }
        Text(
            day.date.dayOfMonth.toString(), modifier = Modifier.offset(y = 43.dp), fontFamily = LabelSans, fontSize = 12.sp, lineHeight = 15.sp,
            fontWeight = if (day.lit || isToday) FontWeight.SemiBold else FontWeight.Normal,
            color = when {
                isToday -> Sky.Fire
                day.state == StarState.MENDED -> Sky.Dust
                day.lit -> Sky.Bright
                open -> Sky.Muted
                else -> Sky.Muted.copy(alpha = 0.45f)
            },
        )
    }
}

/** One day: the thread to its neighbours, its star and its ring. */
private fun DrawScope.drawDay(day: SkyDay, star: ImageBitmap?, isToday: Boolean, mendable: Boolean, joinLeft: Boolean, joinRight: Boolean) {
    val c = Offset(size.width / 2f, 22.dp.toPx())
    val r = minOf(size.width / 2f - 2.dp.toPx(), 18.5.dp.toPx())
    val tint = if (day.state == StarState.MENDED) Sky.Dust else starPalette(day.star).light
    if (joinLeft) drawLine(Brush.horizontalGradient(listOf(tint.copy(alpha = 0.55f), tint.copy(alpha = 0f)), 0f, c.x - r), Offset(0f, c.y), Offset(c.x - r, c.y), 1.6.dp.toPx())
    if (joinRight) drawLine(Brush.horizontalGradient(listOf(tint.copy(alpha = 0f), tint.copy(alpha = 0.55f)), c.x + r, size.width), Offset(c.x + r, c.y), Offset(size.width, c.y), 1.6.dp.toPx())
    val box = Offset(c.x - r, c.y - r) to Size(2 * r, 2 * r)
    when (day.state) {
        StarState.MET, StarState.MENDED -> {
            // More steps, larger star: from the goal to twice the goal.
            val far = if (day.goal <= 0) 0f else ((day.steps / day.goal.toFloat() - 1f)).coerceIn(0f, 1f)
            val side = r * (1.75f + 0.55f * far)
            if (star != null) drawImage(
                star, srcSize = IntSize(star.width, star.height), dstOffset = IntOffset((c.x - side / 2f).toInt(), (c.y - side / 2f).toInt()),
                dstSize = IntSize(side.toInt(), side.toInt()), filterQuality = FilterQuality.Medium,
            )
            drawCircle(tint.copy(alpha = 0.16f), r, c, style = Stroke(1.dp.toPx()))
            drawArc(tint.copy(alpha = 0.95f), -90f, 360f * if (day.state == StarState.MENDED) 1f else day.fraction, false, box.first, box.second, style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))
            if (day.great) drawPath(sparklePath(c.x + r * 0.72f, c.y - r * 0.72f, 5.5.dp.toPx(), 1.5.dp.toPx()), Color.White)
        }
        StarState.MISSED, StarState.PENDING -> {
            val ink = if (isToday) Sky.Fire else Sky.Muted
            drawCircle(ink.copy(alpha = 0.28f), r, c, style = Stroke(1.2.dp.toPx()))
            if (mendable) drawCircle(Sky.Dust, r, c, style = Stroke(1.6.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.5.dp.toPx()))))
            else if (day.fraction > 0f) drawArc(ink.copy(alpha = if (isToday) 1f else 0.7f), -90f, 360f * day.fraction, false, box.first, box.second, style = Stroke(1.8.dp.toPx(), cap = StrokeCap.Round))
            drawCircle(ink.copy(alpha = if (isToday) 0.9f else 0.45f), 2.dp.toPx(), c)
        }
        else -> drawCircle(Sky.Muted.copy(alpha = 0.35f), 1.4.dp.toPx(), c)
    }
}

/** What each look on the calendar means. */
@Composable
private fun Legend(modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
        for ((i, label) in listOf("Goal met", "Mended", "Missed", "Can be mended").withIndex()) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Canvas(Modifier.size(13.dp)) {
                    val r = size.minDimension / 2f - 1.dp.toPx()
                    when (i) {
                        0 -> { drawCircle(Sky.Fire, r, style = Stroke(1.8.dp.toPx())); drawCircle(Sky.Bright, r * 0.45f) }
                        1 -> { drawCircle(Sky.Dust, r, style = Stroke(1.8.dp.toPx())); drawCircle(Sky.Dust, r * 0.45f) }
                        2 -> drawCircle(Sky.Muted.copy(alpha = 0.6f), r, style = Stroke(1.2.dp.toPx()))
                        else -> drawCircle(Sky.Dust, r, style = Stroke(1.6.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.6.dp.toPx(), 2.2.dp.toPx()))))
                    }
                }
                Text(label, color = Ui.Text3, fontFamily = LabelSans, fontSize = 12.sp, lineHeight = 15.sp)
            }
        }
    }
}
