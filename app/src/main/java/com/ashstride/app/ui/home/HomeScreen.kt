package com.ashstride.app.ui.home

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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
import com.ashstride.app.ui.components.AshCard
import com.ashstride.app.ui.components.FlameShowcase
import com.ashstride.app.ui.components.FlameView
import com.ashstride.app.ui.components.HairBar
import com.ashstride.app.ui.components.ListRow
import com.ashstride.app.ui.components.ScreenHeader
import com.ashstride.app.ui.components.SectionLabel
import com.ashstride.app.ui.components.StatTile
import com.ashstride.app.ui.components.TileDivider
import com.ashstride.app.ui.components.SerifNumber
import com.ashstride.app.ui.components.SkyBody
import com.ashstride.app.ui.components.TrackedLabel
import com.ashstride.app.ui.components.flameColors
import com.ashstride.app.ui.components.flameDaysToNextStar
import com.ashstride.app.ui.components.flameNextStarName
import com.ashstride.app.ui.components.flameName
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.health.HealthConnectCard
import com.ashstride.app.ui.theme.Sky
import com.ashstride.app.ui.theme.Ui
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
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
            .padding(horizontal = Ui.ScreenPad, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(Ui.Gap),
    ) {
        ScreenHeader("Astride", goal, onGoalClick)

        val s = snap
        if (s == null) {
            Text("Loading your history...", color = Ui.Text3)
        } else {
            val shownStreak by animateIntAsState(s.streak.total, tween(900), label = "streak")
            val fl = chosenFlame ?: s.flame
            val tint = flameColors(fl).mid
            val left = (todayGoal - steps).coerceAtLeast(0)

            // The star inside the orbit ring of today's steps.
            OrbitHero(fl, steps, todayGoal, onClick = { showFlame = true })

            // One card: the streak, the star it has lit, and what is next.
            AshCard(accent = tint, spacing = 6.dp) {
                SerifNumber(
                    Fmt.n(shownStreak),
                    64.sp,
                    color = androidx.compose.ui.graphics.lerp(Ui.Text, tint, 0.28f),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
                TrackedLabel(
                    "Day streak  -  ${flameName(fl)}",
                    color = Ui.Text2,
                    size = 11.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 2,
                )
                val phase = phaseLine(fl)
                if (phase != null) {
                    SkyBody(phase, color = Ui.Text3, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center, maxLines = 2)
                }
                Spacer(Modifier.height(4.dp))
                SkyBody(
                    if (left == 0) "${Fmt.n(steps)} steps today. Your star burns bright." else "${Fmt.n(steps)} steps today, ${Fmt.n(left)} to the goal",
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
                if (s.streak.atRisk) {
                    SkyBody(
                        "Keep your star alive: ${Fmt.n(left)} more steps today keeps your ${Fmt.n(s.streak.total)}-day streak going.",
                        color = Ui.Ember,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 3,
                    )
                }
            }

            // Three figures in one card.
            AshCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    StatTile(Fmt.n(s.streak.pure), "Pure", Modifier.weight(1f))
                    TileDivider()
                    StatTile(Fmt.n(s.streak.bestTotal), "Best", Modifier.weight(1f).padding(start = 16.dp))
                    TileDivider()
                    StatTile(journey?.let { Fmt.n(Math.round(it.km)) } ?: "-", "Road km", Modifier.weight(1f).padding(start = 16.dp))
                }
            }

            // The week as seven dots in one card.
            AshCard {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    for (i in 6 downTo 0) {
                        val d = today.minusDays(i.toLong())
                        val state = StarChart.stateOf(byDate[d], d, today)
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            TrackedLabel(d.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()), size = 11.sp, spacing = 1.sp, maxLines = 1)
                            WeekDot(state, d == today)
                        }
                    }
                }
            }

            // Level.
            val lv = s.level
            AshCard(onClick = { onNavigate(Tab.PROFILE) }, spacing = 10.dp) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("${lv.rankTitle}  -  Lv ${lv.level}", style = MaterialTheme.typography.titleSmall, color = Ui.Text)
                    Text("${Fmt.n(lv.xpIntoLevel)} / ${Fmt.n(lv.xpForLevel)} EXP", style = MaterialTheme.typography.bodySmall, color = Ui.Text2)
                }
                HairBar(lv.fractionIntoLevel, color = Ui.Ember)
            }

            Spacer(Modifier.height(Ui.SectionGap - Ui.Gap))

            // The Shrine and the Road.
            val sh = shrine
            if (sh != null) {
                val p = sh.picked
                val prog = sh.progress
                AshCard(spacing = 8.dp) {
                    SectionLabel("The Shrine")
                    when {
                        sh.status == WeekStatus.OPEN ->
                            ListRow("Three sealed cards wait", subtitle = "Choose one trial for this week.", onClick = { onNavigate(Tab.SHRINE) })
                        p != null && prog != null -> {
                            ListRow(
                                ChallengeText.title(p) + "  |  " + ChallengeText.tierName(p.tier),
                                subtitle = if (sh.status == WeekStatus.WON) "Complete" else ChallengeText.progress(p, prog) + "  |  ${sh.daysLeft} day(s) left",
                                onClick = { onNavigate(Tab.SHRINE) },
                            )
                            HairBar(prog.fraction.toFloat(), color = Ui.Ember)
                        }
                        else -> ListRow("The shrine is quiet", onClick = { onNavigate(Tab.SHRINE) })
                    }
                }
            }
            val j = journey
            if (j != null) {
                val next = j.next
                AshCard(spacing = 8.dp) {
                    SectionLabel("The Road")
                    ListRow(
                        if (next == null) "You have arrived." else "${Fmt.n(Math.round(j.kmToNext))} km to ${next.name}",
                        subtitle = "${j.chapter.title}  |  ${Fmt.n(Math.round(j.km))} of ${Fmt.n(Math.round(j.routeKm))} km",
                        onClick = { onNavigate(Tab.JOURNEY) },
                    )
                    HairBar(j.legFraction, color = Ui.Ember)
                }
            }

            AshCard(spacing = 0.dp) {
                ListRow("Star gallery", subtitle = "Every star and black hole, and which one you wear", onClick = { onOpenTierMap(0) })
                ListRow("Rank map", subtitle = "Ranks and levels", onClick = { onOpenTierMap(1) })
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

/** One day of the week strip: a filled ember dot (met), a gold one (mended), a hollow ring (missed or still open) or a speck (not yet). Today is ringed in ember. */
@Composable
private fun WeekDot(state: StarState, isToday: Boolean) {
    Canvas(Modifier.size(28.dp)) {
        val c = center
        when (state) {
            StarState.MET -> drawCircle(Ui.Ember.copy(alpha = 0.85f), 8.dp.toPx(), c)
            StarState.MENDED -> drawCircle(Ui.Gold, 8.dp.toPx(), c)
            StarState.MISSED, StarState.PENDING -> drawCircle(Ui.Text3, 7.dp.toPx(), c, style = Stroke(1.4.dp.toPx()))
            StarState.FUTURE, StarState.NO_DATA -> drawCircle(Ui.Text3.copy(alpha = 0.45f), 2.dp.toPx(), c)
        }
        if (isToday) drawCircle(Ui.Ember, 12.dp.toPx(), c, style = Stroke(1.6.dp.toPx()))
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
private fun OrbitRings(fraction: Float, front: Boolean, modifier: Modifier) {
    Canvas(modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val rx = minOf(size.width / 2f - 6.dp.toPx(), 172.dp.toPx())
        val ry = rx * 0.30f
        val tilt = -0.26f

        // A faint gold second ring, tilted the other way.
        drawPath(
            orbitPath(cx, cy, rx * 0.8f, rx * 0.42f, 0.42f, 0f, 1f, front),
            Sky.Dust.copy(alpha = 0.3f),
            style = Stroke(1.dp.toPx()),
        )
        // The orbit of today's steps: a track, then the Cosmic Fire arc that ends in a bright star.
        drawPath(orbitPath(cx, cy, rx, ry, tilt, 0f, 1f, front), Sky.Fire.copy(alpha = 0.22f), style = Stroke(1.dp.toPx()))
        if (fraction > 0f) {
            val arc = orbitPath(cx, cy, rx, ry, tilt, 0f, fraction, front)
            drawPath(arc, Sky.Fire.copy(alpha = 0.26f), style = Stroke(7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(arc, Sky.Fire, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            val end = HALF_TURN + FULL_TURN * fraction
            if ((sin(end) > 0f) == front) {
                val o = orbitPoint(cx, cy, rx, ry, tilt, end)
                val glow = 18.dp.toPx()
                drawCircle(Brush.radialGradient(listOf(Sky.Bright.copy(alpha = 0.85f), Color.Transparent), center = o, radius = glow), radius = glow, center = o)
                drawPath(sparklePath(o.x, o.y, 11.dp.toPx(), 3.dp.toPx()), Sky.Bright)
            }
        }
    }
}

@Composable
private fun OrbitHero(info: FlameInfo, steps: Int, goal: Int, onClick: () -> Unit) {
    val target = if (goal <= 0) 0f else (steps.toFloat() / goal.toFloat()).coerceIn(0f, 1f)
    val fraction by animateFloatAsState(target, tween(1100, easing = FastOutSlowInEasing), label = "orbit")
    Box(
        Modifier
            .fillMaxWidth()
            .height(330.dp)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        OrbitRings(fraction, front = false, modifier = Modifier.fillMaxSize())
        FlameView(info, Modifier.size(224.dp), halo = true)
        OrbitRings(fraction, front = true, modifier = Modifier.fillMaxSize())
    }
}
