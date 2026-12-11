package com.ashstride.app.ui.home

import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashstride.app.AshstrideApp
import com.ashstride.app.domain.ChallengeText
import com.ashstride.app.domain.FlameInfo
import com.ashstride.app.domain.StarChart
import com.ashstride.app.domain.StarState
import com.ashstride.app.domain.WeekStatus
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.Tab
import com.ashstride.app.ui.components.FlameShowcase
import com.ashstride.app.ui.components.DISK_TILT_DEG
import com.ashstride.app.ui.components.FlameView
import com.ashstride.app.ui.components.diskOpenness
import com.ashstride.app.ui.components.flameStyle
import com.ashstride.app.ui.components.HairBar
import com.ashstride.app.ui.components.ScreenHeader
import com.ashstride.app.ui.components.SerifNumber
import com.ashstride.app.ui.components.SkyHair
import com.ashstride.app.ui.components.SkyBody
import com.ashstride.app.ui.components.SkyLore
import com.ashstride.app.ui.components.TrackedLabel
import com.ashstride.app.ui.components.flameColors
import com.ashstride.app.ui.components.flameDaysToNextStar
import com.ashstride.app.ui.components.flameNextStarName
import com.ashstride.app.ui.components.flameName
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.health.HealthConnectCard
import com.ashstride.app.ui.theme.Accent
import com.ashstride.app.ui.theme.Sky
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlinx.coroutines.delay
import kotlin.math.sin

@Composable
fun HomeScreen(app: AshstrideApp, contentPadding: PaddingValues, onGoalClick: () -> Unit, onNavigate: (Tab) -> Unit, onOpenTierMap: (Int) -> Unit) {
    val model = app.model
    var showFlame by remember { mutableStateOf(false) }
    val ledger by model.ledger.collectAsStateWithLifecycle()
    val snap by model.snapshot.collectAsStateWithLifecycle()
    val chosenFlame by model.flame.collectAsStateWithLifecycle()
    val today by model.today.collectAsStateWithLifecycle()
    val goal by model.goal.collectAsStateWithLifecycle()
    val syncedAt by model.lastSyncedAt.collectAsStateWithLifecycle()
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            nowMs = System.currentTimeMillis()
        }
    }
    val shrine by model.shrine.collectAsStateWithLifecycle()
    val journey by model.journey.collectAsStateWithLifecycle()

    val byDate = ledger.associateBy { it.date }
    val todayRow = byDate[today]
    val steps = todayRow?.steps ?: 0
    val todayGoal = todayRow?.goal ?: goal

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        ScreenHeader("Astride", goal, onGoalClick)

        val s = snap
        if (s == null) {
            Text("Loading your history...", color = Sky.Muted)
        } else {
            val shownStreak by animateIntAsState(s.streak.total, tween(900), label = "streak")
            val fl = chosenFlame ?: s.flame
            val tint = flameColors(fl).mid
            val left = (todayGoal - steps).coerceAtLeast(0)

            // The flame inside the orbit ring of today's steps.
            OrbitHero(fl, steps, todayGoal, onClick = { showFlame = true })

            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SkyBody(
                    if (left == 0) "${Fmt.n(steps)} steps today. Your star burns bright." else "${Fmt.n(steps)} steps today, ${Fmt.n(left)} to the goal",
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
                Text(
                    syncLine(syncedAt, nowMs),
                    color = Sky.Muted,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                SerifNumber(
                    Fmt.n(shownStreak),
                    72.sp,
                    color = androidx.compose.ui.graphics.lerp(Sky.Bright, tint, 0.28f),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
                TrackedLabel(
                    "Days  -  ${flameName(fl)}",
                    color = Sky.Dust,
                    size = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    maxLines = 2,
                )
                val phase = phaseLine(fl)
                if (phase != null) {
                    SkyBody(phase, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, maxLines = 2)
                }
                Spacer(Modifier.height(4.dp))
                SkyLore("Every star was a spark once.", modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, maxLines = 2)
            }

            if (s.streak.atRisk) {
                SkyBody(
                    "Keep your star alive: ${Fmt.n(left)} more steps today keeps your ${Fmt.n(s.streak.total)}-day streak going.",
                    color = Sky.Dust,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3,
                )
            }

            SkyHair()

            // Three open stats, no cards.
            Row(Modifier.fillMaxWidth()) {
                OpenStat("Pure", Fmt.n(s.streak.pure), Modifier.weight(1f))
                OpenStat("Best", Fmt.n(s.streak.bestTotal), Modifier.weight(1f))
                OpenStat("Road km", journey?.let { Fmt.n(Math.round(it.km)) } ?: "-", Modifier.weight(1f))
            }

            // The week as seven small stars.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                for (i in 6 downTo 0) {
                    val d = today.minusDays(i.toLong())
                    val state = StarChart.stateOf(byDate[d], d, today)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        TrackedLabel(d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()), size = 11.sp, spacing = 1.sp)
                        WeekStar(state, d == today)
                    }
                }
            }

            SkyHair()

            // Level as one thin line.
            val lv = s.level
            Column(Modifier.fillMaxWidth().clickable { onNavigate(Tab.PROFILE) }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    TrackedLabel("${lv.rankTitle} - Lv ${lv.level}", color = Sky.Dust, size = 12.sp, spacing = 1.8.sp)
                    Text("${Fmt.n(lv.xpIntoLevel)} / ${Fmt.n(lv.xpForLevel)} EXP", color = Sky.Silver, fontSize = 13.sp)
                }
                HairBar(lv.fractionIntoLevel, color = Sky.Fire)
            }

            // Shrine and road, as quiet open rows.
            val sh = shrine
            if (sh != null) {
                val p = sh.picked
                val prog = sh.progress
                when {
                    sh.status == WeekStatus.OPEN ->
                        OpenRow("The Observatory", "Three sealed cards wait. Choose one vigil for this week.", null) { onNavigate(Tab.SHRINE) }
                    p != null && prog != null ->
                        OpenRow(
                            "The Observatory",
                            ChallengeText.title(p) + "  |  " + ChallengeText.tierName(p.tier) + "\n" +
                                if (sh.status == WeekStatus.WON) "Complete" else ChallengeText.progress(p, prog) + "  |  ${sh.daysLeft} day(s) left",
                            prog.fraction.toFloat(),
                        ) { onNavigate(Tab.SHRINE) }
                    else -> OpenRow("The Observatory", "The observatory is quiet.", null) { onNavigate(Tab.SHRINE) }
                }
            }
            val j = journey
            if (j != null) {
                val next = j.next
                OpenRow(
                    "The Road",
                    (if (next == null) "You have arrived." else "${Fmt.n(Math.round(j.kmToNext))} km to ${next.name}") +
                        "\n${j.chapter.title}  |  ${Fmt.n(Math.round(j.km))} of ${Fmt.n(Math.round(j.routeKm))} km",
                    j.legFraction,
                ) { onNavigate(Tab.JOURNEY) }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TrackedLabel("Star gallery  >", color = Sky.Dust, modifier = Modifier.clickable { onOpenTierMap(0) }.padding(vertical = 10.dp))
                TrackedLabel("Rank map  >", color = Sky.Dust, modifier = Modifier.clickable { onOpenTierMap(1) }.padding(vertical = 10.dp))
            }
        }

        val flameNow = snap
        if (showFlame && flameNow != null) {
            FlameShowcase(
                info = chosenFlame ?: flameNow.flame,
                onOpenTierMap = { showFlame = false; onOpenTierMap(0) },
                onDismiss = { showFlame = false },
            )
        }

        HealthConnectCard(app)
        Spacer(Modifier.height(8.dp))
    }
}

/** "3 days to Brown Dwarf" while a star is coming, nothing once all fourteen are lit. */
private fun phaseLine(info: FlameInfo): String? {
    val toNext = flameDaysToNextStar(info) ?: return null
    val next = flameNextStarName(info) ?: return null
    return "${if (toNext == 1) "1 day" else "$toNext days"} to $next"
}

@Composable
private fun OpenStat(label: String, value: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        SerifNumber(value, 32.sp)
        TrackedLabel(label, size = 11.sp, spacing = 2.sp)
    }
}

@Composable
private fun OpenRow(title: String, body: String, fraction: Float?, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        TrackedLabel(title, color = Sky.Dust, size = 11.sp, maxLines = 1)
        SkyBody(body, maxLines = 3)
        if (fraction != null) HairBar(fraction, color = Sky.Fire)
    }
}

/** One day of the week strip: a lit star, a gold star, an empty ring, or today's ring. */
@Composable
private fun WeekStar(state: StarState, isToday: Boolean) {
    Canvas(Modifier.size(28.dp)) {
        val c = center
        when (state) {
            StarState.MET -> {
                drawCircle(Sky.Fire.copy(alpha = 0.3f), 11.dp.toPx(), c)
                drawPath(sparklePath(c.x, c.y, 9.dp.toPx(), 2.8.dp.toPx()), Sky.Bright)
            }
            StarState.MENDED -> {
                drawCircle(Sky.Dust.copy(alpha = 0.3f), 10.dp.toPx(), c)
                drawPath(sparklePath(c.x, c.y, 8.dp.toPx(), 2.6.dp.toPx()), Sky.Dust)
            }
            StarState.MISSED, StarState.PENDING -> drawCircle(Sky.Muted.copy(alpha = 0.7f), 4.dp.toPx(), c, style = Stroke(1.dp.toPx()))
            StarState.FUTURE, StarState.NO_DATA -> drawCircle(Sky.Muted.copy(alpha = 0.3f), 1.5.dp.toPx(), c)
        }
        if (isToday) drawCircle(Sky.Bright, 12.dp.toPx(), c, style = Stroke(1.2.dp.toPx()))
    }
}

// --- The orbit ring --------------------------------------------------------------------------------------------

private const val ORBIT_STEPS = 120f
private val HALF_TURN: Float = PI.toFloat()
private val FULL_TURN: Float = (2.0 * PI).toFloat()

/** A point of an ellipse centred on ([cx], [cy]), tilted by [tilt] radians, at the angle [theta]. */
private fun orbitPoint(cx: Float, cy: Float, rx: Float, ry: Float, tilt: Float, theta: Float): Offset {
    val x = rx * cos(theta)
    val y = ry * sin(theta)
    val ct = cos(tilt)
    val st = sin(tilt)
    return Offset(cx + x * ct - y * st, cy + x * st + y * ct)
}

/**
 * The part of the orbit between [from] and [to] (0 = the left end, 1 = once round, clockwise on screen) that lies on
 * the near half ([front] = true) or the far half. The far half is drawn behind the flame and the near half in front
 * of it, so the ring really circles the flame.
 */
private fun orbitPath(cx: Float, cy: Float, rx: Float, ry: Float, tilt: Float, from: Float, to: Float, front: Boolean): Path {
    val path = Path()
    val n = max(2, ceil((to - from) * ORBIT_STEPS).toInt())
    var pen = false
    for (i in 0 until n) {
        val a = from + (to - from) * i / n
        val b = from + (to - from) * (i + 1) / n
        val mid = HALF_TURN + FULL_TURN * (a + b) / 2f
        if ((sin(mid) > 0f) == front) {
            if (!pen) {
                val pa = orbitPoint(cx, cy, rx, ry, tilt, HALF_TURN + FULL_TURN * a)
                path.moveTo(pa.x, pa.y)
                pen = true
            }
            val pb = orbitPoint(cx, cy, rx, ry, tilt, HALF_TURN + FULL_TURN * b)
            path.lineTo(pb.x, pb.y)
        } else {
            pen = false
        }
    }
    return path
}

@Composable
private fun OrbitRings(fraction: Float, openness: Float, seam: Boolean, front: Boolean, modifier: Modifier) {
    Canvas(modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val rx = minOf(size.width / 2f - 6.dp.toPx(), 172.dp.toPx())
        // The steps ring lies in the plane of the black hole's accretion disk: same lean, same openness (see StarArt.kt).
        val ry = rx * openness
        val tilt = Math.toRadians(DISK_TILT_DEG.toDouble()).toFloat()

        // A second faint ring tilted the other way. The mend ring is drawn with the star.
        drawPath(orbitPath(cx, cy, rx * 0.8f, rx * 0.42f, 0.42f, 0f, 1f, front), Accent.deep.copy(alpha = 0.5f), style = Stroke(1.dp.toPx()))
        // Today's steps. Past the goal a small star keeps going, spiralling gently inwards.
        drawPath(orbitPath(cx, cy, rx, ry, tilt, 0f, 1f, front), Sky.Fire.copy(alpha = 0.22f), style = Stroke(1.dp.toPx()))
        if (fraction > 0f) {
            val arc = orbitPath(cx, cy, rx, ry, tilt, 0f, minOf(fraction, 1f), front)
            drawPath(arc, Sky.Fire.copy(alpha = 0.26f), style = Stroke(7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(arc, Sky.Fire, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            fun at(g: Float): Offset {
                val sc = if (g <= 1f) 1f else 1f - 0.05f * (g - 1f)
                return orbitPoint(cx, cy, rx * sc, ry * sc, tilt, HALF_TURN + FULL_TURN * (g % 1f).let { if (it == 0f && g > 0f) 1f else it })
            }
            fun star(g: Float, size: Float, a: Float, col: Color) {
                val e = HALF_TURN + FULL_TURN * g
                if ((sin(e) > 0f) != front) return
                val o = at(g)
                drawCircle(Brush.radialGradient(listOf(col.copy(alpha = 0.9f * a), Color.Transparent), center = o, radius = size * 1.6f), radius = size * 1.6f, center = o)
                drawPath(sparklePath(o.x, o.y, size, size * 0.3f), col.copy(alpha = a))
            }
            if (fraction > 1f) {
                val trail = Path()
                var pen = false
                val steps = ceil((fraction - 1f) * ORBIT_STEPS).toInt().coerceAtLeast(2)
                for (i in 0..steps) {
                    val g = 1f + (fraction - 1f) * i / steps
                    val e = HALF_TURN + FULL_TURN * g
                    if ((sin(e) > 0f) == front) {
                        val o = at(g)
                        if (!pen) { trail.moveTo(o.x, o.y); pen = true } else trail.lineTo(o.x, o.y)
                    } else pen = false
                }
                drawPath(trail, Sky.Fire.copy(alpha = 0.6f), style = Stroke(1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                star(fraction - 0.05f, 3.dp.toPx(), 0.7f, Sky.Fire)
                star(fraction, 6.dp.toPx(), 1f, Accent.hot)
            } else {
                star(fraction, 11.dp.toPx(), 1f, Accent.hot)
            }
        }
    }
}

@Composable
private fun OrbitHero(info: FlameInfo, steps: Int, goal: Int, onClick: () -> Unit) {
    val target = if (goal <= 0) 0f else (steps.toFloat() / goal.toFloat()).coerceIn(0f, 10f)
    val fraction by animateFloatAsState(target, tween(1100, easing = FastOutSlowInEasing), label = "orbit")
    Box(
        Modifier
            .fillMaxWidth()
            .height(330.dp)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        val openness = diskOpenness(flameStyle(info).star)
        OrbitRings(fraction, openness, info.hasMendSeam, front = false, modifier = Modifier.fillMaxSize())
        FlameView(info, Modifier.size(224.dp), halo = true)
        OrbitRings(fraction, openness, info.hasMendSeam, front = true, modifier = Modifier.fillMaxSize())
    }
}

/** "Synced 3 min ago": how fresh the step count is, so a stalled sync is noticed on the first screen. */
private fun syncLine(at: Long?, now: Long): String {
    if (at == null) return "Not synced yet"
    val min = ((now - at) / 60_000L).coerceAtLeast(0L)
    return when {
        min < 1 -> "Synced just now"
        min < 60 -> "Synced $min min ago"
        min < 24 * 60 -> "Synced ${min / 60} h ago" + if (min >= 180) "  -  see Settings if this looks old" else ""
        else -> "Last synced ${min / (24 * 60)} d ago  -  see Settings"
    }
}
