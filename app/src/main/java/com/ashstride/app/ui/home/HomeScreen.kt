package com.ashstride.app.ui.home

import com.ashstride.app.ui.components.rememberShaderTime
import com.ashstride.app.ui.components.ShaderRing
import com.ashstride.app.ui.components.RingShaders
import androidx.compose.animation.core.Animatable
import com.ashstride.app.domain.Words
import kotlin.math.floor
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import com.ashstride.app.domain.FlameEngine
import com.ashstride.app.ui.components.RingWaveform
import com.ashstride.app.ui.components.glintPath
import com.ashstride.app.ui.components.rippleStrength
import com.ashstride.app.ui.components.starRadius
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
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.exp
import kotlin.math.sqrt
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
                    (if (s.streak.total == 1) "Day" else "Days") + " · ${flameName(fl)}",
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
                OpenStat(Words.FLAWLESS, Fmt.n(s.streak.pure), Modifier.weight(1f))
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
                    TrackedLabel("${lv.rankTitle} · Lv ${lv.level}", color = Sky.Dust, size = 12.sp, spacing = 1.8.sp)
                    Text("${Fmt.n(lv.xpIntoLevel)} / ${Fmt.n(lv.xpForLevel)} XP", color = Sky.Silver, fontSize = 13.sp)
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
                            ChallengeText.title(p) + " · " + ChallengeText.tierName(p.tier) + "\n" +
                                if (sh.status == WeekStatus.WON) "Complete" else ChallengeText.progress(p, prog) + " · ${Words.count(sh.daysLeft, "day")} left",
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
                        "\n${j.chapter.title} · ${Fmt.n(Math.round(j.km))} of ${Fmt.n(Math.round(j.routeKm))} km",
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
                bestPure = flameNow.streak.bestPure,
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
private const val GLINTS = 44
/** How far back along the ring a moon's trail reaches (a fraction of the ring), how much of its orbit it winds through, and how smooth it is. */
private const val TRAIL_LENGTH = 0.34f
private const val TRAIL_SPAN = 0.55f
private const val TRAIL_SEGMENTS = 64
private val HALF_TURN: Float = PI.toFloat()
private val FULL_TURN: Float = (2.0 * PI).toFloat()

/**
 * The steps ring: an ellipse centred on ([cx], [cy]) and leaning by [tilt] radians.
 */
private class Ring(val cx: Float, val cy: Float, val rx: Float, val ry: Float, val tilt: Float) {
    private fun flatAt(theta: Float): Offset {
        val x = rx * cos(theta)
        val y = ry * sin(theta)
        val ct = cos(tilt)
        val st = sin(tilt)
        return Offset(cx + x * ct - y * st, cy + x * st + y * ct)
    }

    /** Where the ring is seen at [theta] (radians, 0 = the right end, going clockwise on screen). */
    fun point(theta: Float): Offset = flatAt(theta)

    /** The unit vector along the ring at [theta], and the one across it pointing away from the middle. */
    fun frame(theta: Float): Pair<Offset, Offset> {
        val a = flatAt(theta - 0.01f)
        val b = flatAt(theta + 0.01f)
        var tx = b.x - a.x
        var ty = b.y - a.y
        val len = sqrt(tx * tx + ty * ty).coerceAtLeast(1e-4f)
        tx /= len
        ty /= len
        var nx = ty
        var ny = -tx
        val p = flatAt(theta)
        if (nx * (p.x - cx) + ny * (p.y - cy) < 0f) { nx = -nx; ny = -ny }
        return Offset(tx, ty) to Offset(nx, ny)
    }
}

/** True when [turn] (0 = left end, 1 = once round) is on the near half of the ring. */
private fun isFront(turn: Float): Boolean = sin(HALF_TURN + FULL_TURN * turn) > 0f

/**
 * The part of the ring between [from] and [to] that lies on the near half ([front] = true) or the far half. The far half is
 * drawn behind the star and the near half in front of it, so the ring really circles the star.
 */
private fun orbitPath(ring: Ring, from: Float, to: Float, front: Boolean): Path {
    val path = Path()
    val n = max(2, ceil((to - from) * ORBIT_STEPS).toInt())
    var pen = false
    for (i in 0 until n) {
        val a = from + (to - from) * i / n
        val b = from + (to - from) * (i + 1) / n
        if (isFront((a + b) / 2f) == front) {
            if (!pen) {
                val pa = ring.point(HALF_TURN + FULL_TURN * a)
                path.moveTo(pa.x, pa.y)
                pen = true
            }
            val pb = ring.point(HALF_TURN + FULL_TURN * b)
            path.lineTo(pb.x, pb.y)
        } else {
            pen = false
        }
    }
    return path
}

/**
 * TON 618's ring drawn like a line with glints on it, as in a sound-wave sketch: along a thin line sit slim, sharp glints
 * standing across it with wide bodies, tall where the ring is loud (more so near the hole) and small or just dots between. Each one rises and falls on its own beat, like the bars of a music track. Bright over the part
 * of the ring already walked, faint over the rest.
 */
private fun DrawScope.glintTrack(ring: Ring, fraction: Float, amp: Float, phase: Float, front: Boolean) {
    val walked = minOf(fraction, 1f)
    val unit = density
    for (i in 0 until GLINTS) {
        val turn = (i + 0.5f) / GLINTS
        if (isFront(turn) != front) continue
        val theta = HALF_TURN + FULL_TURN * turn
        val p = ring.point(theta)
        val n = ring.frame(theta).second
        // Taller over the middle of the ring, where it passes the hole; the far ends stay calm.
        val near = exp(-(((p.x - ring.cx) / (ring.rx * 0.55f)).let { it * it }).toDouble()).toFloat()
        val h = RingWaveform.height(turn, phase, i, amp * (0.50f + 0.50f * near))
        val lit = turn <= walked
        val col = Sky.Fire.copy(alpha = if (lit) 0.95f else 0.25f)
        if (h < 2.2f * unit) {
            drawCircle(col, 1.1f * unit, p)
        } else {
            // The glint's long spikes run across the ring, so it stands on the line like the glints in the picture.
            drawPath(glintPath(p.x, p.y, h, h, h * 0.42f, atan2(n.x, -n.y)), col)
        }
    }
}

/**
 * The small stars that circle the head of the ring, one per goal met. Each leaves a long, smooth, glowing trail like the paths
 * of planets in a moving solar system: it streams back along the ring behind the head while the star winds round it, so the
 * trail is a loose spiral.
 */
private fun DrawScope.moon(ring: Ring, headTurn: Float, index: Int, phase: Float, front: Boolean) {
    val dir = if (index % 2 == 0) 1f else -1f
    val laps = (2 + index % 3) * dir
    val rad = (7f + 2.4f * index) * density
    val size = (6.4f - 0.3f * index).coerceAtLeast(4.2f) * density

    // Where the star is at [age] (0 = now, 1 = the far end of its trail).
    fun at(age: Float): Offset {
        val t = headTurn - TRAIL_LENGTH * age
        val turn = t - floor(t)
        val theta = HALF_TURN + FULL_TURN * turn
        val base = ring.point(theta)
        val (along, across) = ring.frame(theta)
        val ph = phase - TRAIL_SPAN * age
        val a = FULL_TURN * (ph * laps + index * 0.37f)
        // The star weaves across the ring line (mostly sideways, only a little back and forth), so its trail stays on the ring.
        val x = cos(a) * rad * 0.3f
        val y = sin(a) * rad
        return Offset(base.x + along.x * x + across.x * y, base.y + along.y * x + across.y * y)
    }
    fun frontAt(age: Float): Boolean { val t = headTurn - TRAIL_LENGTH * age; return isFront(t - floor(t)) }

    var prev = at(0f)
    for (k in 1..TRAIL_SEGMENTS) {
        val age = k / TRAIL_SEGMENTS.toFloat()
        val p = at(age)
        if (frontAt(age - 0.5f / TRAIL_SEGMENTS) == front) {
            val fade = (1f - age)
            val col = lerp(Accent.mid, Color.White, 0.35f * fade)
            drawLine(Accent.mid.copy(alpha = 0.24f * fade), prev, p, strokeWidth = (2f + 5f * fade) * density)
            drawLine(col.copy(alpha = fade.pow(0.9f)), prev, p, strokeWidth = (0.9f + 2.0f * fade) * density)
        }
        prev = p
    }
    if (frontAt(0f) == front) {
        val m = at(0f)
        drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.55f), Accent.hot.copy(alpha = 0.22f), Color.Transparent), center = m, radius = size * 2.6f), radius = size * 2.6f, center = m)
        drawPath(sparklePath(m.x, m.y, size, size * 0.34f), Color.White)
        drawCircle(Color.White, size * 0.28f, m)
    }
}

@Composable
private fun OrbitRings(fraction: Float, openness: Float, shadow: Float, front: Boolean, modifier: Modifier, phase: Float) {
    Canvas(modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val rx = minOf(size.width / 2f - 6.dp.toPx(), 172.dp.toPx())
        // The steps ring lies in the plane of the black hole's accretion disk: same lean, same openness (see StarArt.kt).
        val ry = rx * openness
        val tilt = Math.toRadians(DISK_TILT_DEG.toDouble()).toFloat()
        val ring = Ring(cx, cy, rx, ry, tilt)
        val faint = Ring(cx, cy, rx * 0.8f, rx * 0.42f, 0.42f)

        // A second faint ring tilted the other way. The mend ring is drawn with the star.
        drawPath(orbitPath(faint, 0f, 1f, front), Accent.deep.copy(alpha = 0.5f), style = Stroke(1.dp.toPx()))
        // Today's steps: the star (Earth) keeps moving round as usual; every goal met adds a small star circling it.
        drawPath(orbitPath(ring, 0f, 1f, front), Sky.Fire.copy(alpha = 0.22f), style = Stroke(1.dp.toPx()))
        if (shadow > 0f) glintTrack(ring, fraction, shadow * 0.85f, phase, front)
        if (fraction > 0f) {
            val arc = orbitPath(ring, 0f, minOf(fraction, 1f), front)
            // TON 618's ring is a thin drawn line with glints on it; every other star keeps the soft glowing line.
            if (shadow <= 0f) drawPath(arc, Sky.Fire.copy(alpha = 0.26f), style = Stroke(7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            drawPath(arc, Sky.Fire, style = Stroke((if (shadow > 0f) 1.3f else 2.2f).dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            val lap = floor(fraction).toInt()
            val head = if (fraction > 1f) fraction - lap else fraction
            for (i in 0 until minOf(lap, 8)) moon(ring, head, i, phase, front)
            val e = HALF_TURN + FULL_TURN * head
            if ((sin(e) > 0f) == front) {
                val o = ring.point(e)
                val size = 11.dp.toPx()
                drawCircle(Brush.radialGradient(listOf(Accent.hot.copy(alpha = 0.9f), Color.Transparent), center = o, radius = size * 1.6f), radius = size * 1.6f, center = o)
                drawPath(sparklePath(o.x, o.y, size, size * 0.3f), Accent.hot)
            }
        }
    }
}

@Composable
private fun OrbitHero(info: FlameInfo, steps: Int, goal: Int, onClick: () -> Unit) {
    val target = if (goal <= 0) 0f else (steps.toFloat() / goal.toFloat()).coerceIn(0f, 10f)
    val fraction by animateFloatAsState(target, tween(1100, easing = FastOutSlowInEasing), label = "orbit")
    val phase by rememberInfiniteTransition(label = "moons").animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "moons")
    val star = flameStyle(info).star
    // TON 618 has room to spread: the hero is wider than the star's usual box, so the king is drawn larger here.
    val starSize = if (rippleStrength(star) > 0f) TON_HERO_SIZE else 224.dp
    val shaders = remember { RingShaders.compile() }
    if (shaders != null) {
        ShaderHero(shaders, info, fraction, onClick)
        return
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(330.dp)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        val openness = diskOpenness(star)
        // The waveform is sized from the black hole's own shadow, so it fits at any size.
        val shadow = rippleStrength(star) * starRadius(star, FlameEngine.heatFor(info.total, star), with(LocalDensity.current) { starSize.toPx() } / 2f)
        OrbitRings(fraction, openness, shadow, front = false, modifier = Modifier.fillMaxSize(), phase = phase)
        FlameView(info, Modifier.size(starSize), halo = true)
        OrbitRings(fraction, openness, shadow, front = true, modifier = Modifier.fillMaxSize(), phase = phase)
    }
}

/** The star inside its ring, both drawn by shaders. */
@Composable
private fun ShaderHero(shaders: RingShaders, info: FlameInfo, fraction: Float, onClick: () -> Unit) {
    val time = rememberShaderTime()
    // A flash of light runs once round the ring at the moment the goal is met, and never on a day that opens already met.
    val flash = remember { Animatable(1f) }
    val met = fraction >= 1f
    val wasMet = remember { mutableStateOf(met) }
    LaunchedEffect(met) {
        if (met && !wasMet.value) {
            flash.snapTo(0f)
            flash.animateTo(1f, tween(1600, easing = LinearEasing))
        }
        wasMet.value = met
    }
    val size = if (rippleStrength(info.star) > 0f) TON_HERO_SIZE else 236.dp
    Box(
        Modifier
            .fillMaxWidth()
            .height(330.dp)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        ShaderRing(shaders, info.star, fraction, flash.value, front = false, time = time, modifier = Modifier.fillMaxSize())
        FlameView(info, Modifier.size(size), halo = true)
        ShaderRing(shaders, info.star, fraction, flash.value, front = true, time = time, modifier = Modifier.fillMaxSize())
    }
}

private val TON_HERO_SIZE = 300.dp

/** "Synced 3 min ago": how fresh the step count is, so a stalled sync is noticed on the first screen. */
private fun syncLine(at: Long?, now: Long): String {
    if (at == null) return "Not synced yet"
    val min = ((now - at) / 60_000L).coerceAtLeast(0L)
    return when {
        min < 1 -> "Synced just now"
        min < 60 -> "Synced $min min ago"
        min < 24 * 60 -> "Synced ${min / 60} h ago" + if (min >= 180) " · see Settings if this looks old" else ""
        else -> "Last synced ${min / (24 * 60)} d ago · see Settings"
    }
}
