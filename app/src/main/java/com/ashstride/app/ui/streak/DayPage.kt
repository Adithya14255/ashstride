package com.ashstride.app.ui.streak

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashstride.app.AshstrideApp
import com.ashstride.app.domain.MendCheck
import com.ashstride.app.domain.SkyDay
import com.ashstride.app.domain.SkyDays
import com.ashstride.app.domain.StarState
import com.ashstride.app.domain.StreakEngine
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.celebrate.EXIT_LIFT
import com.ashstride.app.ui.components.AshButton
import com.ashstride.app.ui.components.AshGhostButton
import com.ashstride.app.ui.components.FlameView
import com.ashstride.app.ui.components.Glow
import com.ashstride.app.ui.components.STAR_NAMES
import com.ashstride.app.ui.components.SerifNumber
import com.ashstride.app.ui.components.SkyBody
import com.ashstride.app.ui.components.SmallLabel
import com.ashstride.app.ui.components.StarfieldBackground
import com.ashstride.app.ui.components.rememberReduceMotion
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.components.starPalette
import com.ashstride.app.ui.theme.LabelSans
import com.ashstride.app.ui.theme.Sky
import com.ashstride.app.ui.theme.Ui
import com.ashstride.app.domain.FlameInfo
import com.ashstride.app.ui.components.starPreviewInfo
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

/** The star of a day as it is drawn: mended days carry the seam, flawless ones their own form. */
private fun SkyDay.look(): FlameInfo = starPreviewInfo(star).copy(pure = pure && state != StarState.MENDED, hasMendSeam = state == StarState.MENDED)

/**
 * One day, over the whole screen: its star, its ring, and round it a clock of twenty-four hours that shows when the steps were walked.
 * A missed day is mended here, and a Mender taken back.
 */
@Composable
fun DayPage(app: AshstrideApp, date: LocalDate, onDate: (LocalDate) -> Unit, onDismiss: () -> Unit) {
    val model = app.model
    val ledger by model.ledger.collectAsStateWithLifecycle()
    val days by model.skyDays.collectAsStateWithLifecycle()
    val today by model.today.collectAsStateWithLifecycle()
    val goal by model.goal.collectAsStateWithLifecycle()
    val samples by model.samples.collectAsStateWithLifecycle()
    val inventory by model.inventory.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val day = SkyDays.of(date, days, today, goal)
    val hours = remember(date, samples) { SkyDays.hours(date, samples, ZoneId.systemDefault()) }
    val mend = remember(ledger, date, today) { StreakEngine.previewMend(ledger, date, today) }
    val back = remember(ledger, date, today) { StreakEngine.previewRetrieve(ledger, date, today) }
    val first = ledger.firstOrNull()?.date
    fun act(work: suspend () -> Boolean) { if (!busy) { busy = true; scope.launch { try { work() } finally { busy = false } } } }

    Box(Modifier.fillMaxSize().background(Sky.Zenith)) {
        StarfieldBackground(Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = Ui.ScreenPad, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Arrow(left = true, enabled = first != null && date > first) { onDate(date.minusDays(1)) }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        SerifNumber(if (date == today) "Today" else DateTimeFormatter.ofPattern("EEEE", Locale.getDefault()).format(date), 32.sp)
                        SmallLabel(DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.getDefault()).format(date))
                    }
                    Arrow(left = false, enabled = date < today) { onDate(date.plusDays(1)) }
                }
                Dial(day, hours)
                SerifNumber(Fmt.n(day.steps), 52.sp)
                SkyBody("of ${Fmt.n(day.goal)} steps  ·  ${Fmt.km(day.km)}", textAlign = TextAlign.Center)
                Text(status(day), style = MaterialTheme.typography.titleMedium, color = if (day.state == StarState.MENDED) Ui.Gold else Ui.Text, textAlign = TextAlign.Center)
                if (day.state == StarState.MET) SmallLabel("Under " + STAR_NAMES[day.star])
                when {
                    mend.allowed -> {
                        SkyBody(
                            if (inventory.menders > 0) "Mend it, and your streak goes from ${Fmt.n(mend.totalBefore)} to ${Fmt.n(mend.totalAfter)} days."
                            else "A Mender would bring your streak to ${Fmt.n(mend.totalAfter)} days. Win Hard or Legendary vigils for shards: three make a Mender.",
                            textAlign = TextAlign.Center,
                        )
                        if (inventory.menders > 0) AshButton("Use a Mender", enabled = !busy, color = Ui.Gold, onClick = { act { model.mend(date) } })
                    }
                    back.allowed -> {
                        SkyBody(
                            if (!back.costsStreak) "This day counts either way, so taking the Mender back costs nothing."
                            else if (back.totalAfter < back.totalBefore) "Without its Mender your streak goes from ${Fmt.n(back.totalBefore)} to ${Fmt.n(back.totalAfter)} days."
                            else "Without its Mender your best streak goes from ${Fmt.n(back.bestBefore)} to ${Fmt.n(back.bestAfter)} days.",
                            textAlign = TextAlign.Center,
                        )
                        AshGhostButton("Take the Mender back", enabled = !busy, onClick = { act { model.retrieveMender(date) } })
                    }
                    day.state == StarState.MISSED -> SkyBody(
                        if (mend.check == MendCheck.BELOW_FLOOR) "Too few steps to mend: it takes at least ${Fmt.n(StreakEngine.mendFloor(day.goal))}." else "This day cannot be mended.",
                        color = Ui.Text3, textAlign = TextAlign.Center,
                    )
                }
            }
            AshGhostButton("Close", onClick = onDismiss, modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp, bottom = EXIT_LIFT))
        }
    }
}

/** What became of the day, in one line. */
private fun status(d: SkyDay): String = when (d.state) {
    StarState.MET -> if (d.streak > 0) "Goal met, day ${Fmt.n(d.streak)} of the streak" else "Goal met"
    StarState.MENDED -> "Mended, day ${Fmt.n(d.streak)} of the streak"
    StarState.MISSED -> "Goal missed"
    StarState.PENDING -> "Still open"
    else -> "Nothing is stored for this day"
}

/** The star of the day in the middle, the share of the goal round it, and outside a bar of light for every hour. Midnight is at the top. */
@Composable
private fun Dial(day: SkyDay, hours: List<Int>?) {
    val still = rememberReduceMotion()
    val grow = remember(day.date) { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(day.date) { grow.animateTo(1f, tween(1100, easing = FastOutSlowInEasing)) }
    val lit = day.state == StarState.MET || day.state == StarState.MENDED || day.state == StarState.PENDING && day.streak > 0
    val tint = if (day.state == StarState.MENDED) Sky.Dust else if (lit) starPalette(day.star).light else Sky.Muted
    val measurer = rememberTextMeasurer()
    val busiest = hours?.indices?.maxByOrNull { hours[it] }
    Box(
        Modifier.fillMaxWidth().height(300.dp).semantics {
            contentDescription = if (hours == null || busiest == null) "${(day.fraction * 100).toInt()} percent of the goal" else "Most steps between $busiest and ${busiest + 1} o'clock"
        },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Glow.radial(listOf(tint.copy(alpha = 0.16f), Color.Transparent), center, size.height * 0.62f), size.height * 0.62f)
            drawDial(day, hours, tint, grow.value)
            if (hours != null) for (h in 0 until 24 step 6) {
                val t = measurer.measure("$h", TextStyle(fontFamily = LabelSans, fontSize = 12.sp, color = Sky.Muted))
                val a = angle(h.toFloat())
                val p = Offset(center.x + cos(a) * 141.dp.toPx(), center.y + sin(a) * 141.dp.toPx())
                drawText(t, topLeft = Offset(p.x - t.size.width / 2f, p.y - t.size.height / 2f))
            }
        }
        if (lit) FlameView(day.look(), Modifier.size(154.dp), halo = true)
    }
}

private fun angle(hour: Float): Float = (-PI / 2 + 2 * PI * hour / 24).toFloat()

private fun DrawScope.drawDial(day: SkyDay, hours: List<Int>?, tint: Color, x: Float) {
    val c = center
    val r = 88.dp.toPx()
    drawCircle(tint.copy(alpha = 0.18f), r, c, style = Stroke(1.5.dp.toPx()))
    val share = if (day.state == StarState.MENDED) 1f else day.fraction
    drawArc(tint, -90f, 360f * share * x, false, Offset(c.x - r, c.y - r), Size(2 * r, 2 * r), style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
    if (share > 0f) { val a = (-PI / 2 + 2 * PI * share * x).toFloat(); drawPath(sparklePath(c.x + r * cos(a), c.y + r * sin(a), 9.dp.toPx(), 2.6.dp.toPx()), Color.White) }
    if (hours == null) return
    val most = hours.max().coerceAtLeast(1)
    val inner = 97.dp.toPx()
    val room = 34.dp.toPx()
    for (h in 0 until 24) {
        val a = angle(h + 0.5f)
        val way = Offset(cos(a), sin(a))
        val part = hours[h] / most.toFloat()
        val up = ((x - 0.4f * h / 24f) / 0.6f).coerceIn(0f, 1f)
        val from = c + way * inner
        if (part <= 0f) { drawCircle(Sky.Muted.copy(alpha = 0.35f), 1.2.dp.toPx(), from); continue }
        val to = c + way * (inner + room * (0.10f + 0.90f * part) * up)
        drawLine(Brush.linearGradient(listOf(tint.copy(alpha = 0.45f), if (part > 0.75f) Color.White else tint), from, to), from, to, 7.dp.toPx(), StrokeCap.Round)
    }
}
