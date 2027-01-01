package com.ashstride.app.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashstride.app.AshstrideApp
import com.ashstride.app.domain.FlameEngine
import com.ashstride.app.domain.FlameInfo
import com.ashstride.app.domain.MeteorRules
import com.ashstride.app.domain.WalkPace
import com.ashstride.app.domain.WeekStatus
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.LocalCurtain
import com.ashstride.app.ui.ShrineState
import com.ashstride.app.ui.SubScreen
import com.ashstride.app.ui.Tab
import com.ashstride.app.ui.components.AshDialog
import com.ashstride.app.ui.components.DISK_TILT_DEG
import com.ashstride.app.ui.components.DialogButton
import com.ashstride.app.ui.components.Figure
import com.ashstride.app.ui.components.FigureLine
import com.ashstride.app.ui.components.FigureRow
import com.ashstride.app.ui.components.FlameView
import com.ashstride.app.ui.components.Glow
import com.ashstride.app.ui.components.RingShaders
import com.ashstride.app.ui.components.RingWaveform
import com.ashstride.app.ui.components.RisingNumber
import com.ashstride.app.ui.components.ShaderRing
import com.ashstride.app.ui.components.SkyBody
import com.ashstride.app.ui.components.SkyHair
import com.ashstride.app.ui.components.SmallLabel
import com.ashstride.app.ui.components.diskOpenness
import com.ashstride.app.ui.components.flameName
import com.ashstride.app.ui.components.flameStyle
import com.ashstride.app.ui.components.glintPath
import com.ashstride.app.ui.components.rememberShaderTime
import com.ashstride.app.ui.components.ringPlane
import com.ashstride.app.ui.components.rippleStrength
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.components.starPalette
import com.ashstride.app.ui.components.starRadius
import com.ashstride.app.ui.guide.GuideStars
import com.ashstride.app.ui.health.SyncLine
import com.ashstride.app.ui.rememberSafeScope
import com.ashstride.app.ui.theme.Accent
import com.ashstride.app.ui.theme.Sky
import com.ashstride.app.ui.theme.Ui
import com.ashstride.app.ui.widget.drawOrbits
import com.ashstride.app.ui.widget.drawRipples
import com.ashstride.app.ui.widget.rememberStarTouch
import com.ashstride.app.ui.widget.touches
import com.ashstride.app.ui.world.WorldOrb
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(app: AshstrideApp, contentPadding: PaddingValues, onGoalClick: () -> Unit, onNavigate: (Tab) -> Unit, onOpenTierMap: (Int) -> Unit, onOpen: (SubScreen) -> Unit) {
    val model = app.model
    val ledger by model.ledger.collectAsStateWithLifecycle()
    val snap by model.snapshot.collectAsStateWithLifecycle()
    val scope = rememberSafeScope()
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

    val world by model.world.collectAsStateWithLifecycle()
    val meteor by model.meteor.collectAsStateWithLifecycle()
    val comet by model.comet.collectAsStateWithLifecycle()
    var showComet by rememberSaveable { mutableStateOf(false) }
    val pace by model.pace.collectAsStateWithLifecycle()

    val todayRow = remember(ledger, today) { ledger.lastOrNull { it.date == today } }
    val steps = todayRow?.steps ?: 0
    val todayGoal = todayRow?.goal ?: goal

    // Everything stands on one screen. Where the phone is short or its text large, the page scrolls instead of squeezing.
    BoxWithConstraints(Modifier.fillMaxSize().padding(contentPadding)) {
        val room = maxHeight
        // The words take the height they need and the star has the rest, within what it needs to stand whole.
        val words = remember { mutableStateMapOf<Int, Int>() }
        fun Modifier.counted(part: Int) = onSizeChanged { words[part] = it.height }
        val rest = with(LocalDensity.current) { words.values.sum().toDp() }
        val heroHeight = (room - 28.dp - rest).coerceIn(if (comet != null || meteor != null) HERO_BESIDE_COMET else HERO_LEAST, HERO_MOST)
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).heightIn(min = room).padding(horizontal = 24.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(Modifier.counted(0), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault()).format(today), style = MaterialTheme.typography.headlineSmall, color = Ui.Text)
                SyncLine(app, syncedAt, nowMs)
                }
                (chosenFlame ?: snap?.flame)?.let { StarsLink(it.star) { onOpenTierMap(0) } }
                GuideStars { onOpen(SubScreen.GUIDE) }
                world?.let { WorldOrb(it, calls = it.calls || it.giftReady(today, nowMs), onClick = { onOpen(SubScreen.WORLD) }) }
            }

            val s = snap
            if (s == null) {
                SkyBody("Loading your history...", Modifier.fillMaxWidth().padding(vertical = 120.dp), textAlign = TextAlign.Center)
            } else {
                val worn = chosenFlame ?: s.flame
                val left = (todayGoal - steps).coerceAtLeast(0)
                val curtain = LocalCurtain.current
                val shownSteps by animateIntAsState(if (curtain) 0 else steps, tween(1100, easing = FastOutSlowInEasing), label = "steps")

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    OrbitHero(worn, steps, todayGoal, heroHeight)
                    Column(Modifier.counted(1), horizontalAlignment = Alignment.CenterHorizontally) {
                        RisingNumber(Fmt.n(shownSteps), if (todayGoal <= 0) 0f else steps / todayGoal.toFloat(), 60.sp)
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable(role = Role.Button, onClickLabel = "Change your daily goal", onClick = onGoalClick)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                (if (left == 0) "Goal met" else "${Fmt.n(left)} to go") + "  ·  goal ${Fmt.n(todayGoal)}",
                                style = MaterialTheme.typography.bodyLarge, color = Ui.Text2,
                            )
                            Pencil(Ui.Text3)
                        }
                        val shower = meteor
                        val line = when {
                            shower != null -> "${if (shower.shower.gentle) "Gentle shower" else "Meteor shower"} · ${MeteorRules.left(shower.shower, nowMs)} left\n" + if (shower.xp > 0) "+${Fmt.n(shower.xp)} XP so far" else MeteorRules.worth(shower.shower.gentle)
                            left > 0 && s.streak.total > 0 -> "Walk ${WalkPace.words(WalkPace.minutes(left, pace))} to keep your ${Fmt.n(s.streak.total)}-day streak."
                            left > 0 -> "Walk ${WalkPace.words(WalkPace.minutes(left, pace))} to reach your goal."
                            else -> null
                        }
                        if (line != null) Text(line, style = MaterialTheme.typography.bodyMedium, color = if (shower != null) METEOR_INK else Ui.Gold, textAlign = TextAlign.Center)
                        if (comet != null) StartShower { showComet = true }
                    }
                }

                Column(Modifier.counted(2).padding(top = 18.dp)) {
                    SkyHair()
                    FigureRow(Modifier.padding(top = 8.dp)) {
                        Figure(Fmt.n(s.streak.total), "day streak", Modifier.weight(1f)) { onNavigate(Tab.STREAK) }
                        FigureLine()
                        Figure("${s.level.level}", s.level.rankTitle, Modifier.weight(1f)) { onOpenTierMap(1) }
                        val vigil = vigilFigure(shrine)
                        if (vigil != null) {
                            FigureLine()
                            Figure(vigil.first, vigil.second, Modifier.weight(1f)) { onNavigate(Tab.SHRINE) }
                        }
                    }
                }
            }
        }
    }

    if (showComet && comet != null) CometDialog(gentleNow = meteor != null, onStart = { showComet = false; scope.launch { model.startShower() } }) { showComet = false }
}

/** The violet light of a meteor shower. */
private val METEOR_INK = Color(0xFFD9C6FF)

/** The tail of the little comet: how far each thread reaches, and how bright it is. */
private val TAIL = listOf(Triple(0.62f, 0.50f, 0.9f), Triple(0.56f, 0.32f, 0.5f), Triple(0.40f, 0.60f, 0.5f))

/** This week's comet: a tap asks whether its shower shall begin. */
@Composable
private fun StartShower(onClick: () -> Unit) {
    Row(
        Modifier
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(50))
            .clickable(role = Role.Button, onClick = onClick)
            .border(1.dp, METEOR_INK.copy(alpha = 0.35f), RoundedCornerShape(50))
            .heightIn(min = 48.dp)
            .padding(start = 12.dp, end = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(Modifier.size(28.dp)) {
            val head = Offset(size.width * 0.34f, size.height * 0.66f)
            for ((x, y, a) in TAIL) {
                val end = head + Offset(size.width * x, -size.height * y)
                drawLine(Brush.linearGradient(listOf(METEOR_INK.copy(alpha = a), Color.Transparent), head, end), head, end, 1.6.dp.toPx(), StrokeCap.Round)
            }
            val glow = 7.dp.toPx()
            drawCircle(Glow.radial(0f to METEOR_INK.copy(alpha = 0.7f), 1f to Color.Transparent, center = head, radius = glow), glow, head)
            drawCircle(Color.White, 2.2.dp.toPx(), head)
        }
        Text("Start a meteor shower", style = MaterialTheme.typography.bodyMedium, color = METEOR_INK)
    }
}

/** What starting it means, so that nobody uses up the week's comet by a stray tap. */
@Composable
private fun CometDialog(gentleNow: Boolean, onStart: () -> Unit, onDismiss: () -> Unit) = AshDialog(
    title = "Ready to walk?",
    onDismissRequest = onDismiss,
    text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SkyBody("It lasts two hours, and ${MeteorRules.worth(false)}, whatever your level. You have one shower a week.", color = Ui.Text)
            SkyBody(
                if (gentleNow) "The gentle shower of today then ends."
                else "If you don't start it, it falls by itself on Sunday: all day, but it pays less than half.",
                color = Ui.Text2,
            )
        }
    },
    confirmButton = { DialogButton("Start now", onClick = onStart) },
    dismissButton = { DialogButton("Later", onClick = onDismiss, quiet = true) },
)

/** The way to all the stars: yours in small, with its ring. */
@Composable
private fun StarsLink(star: Int, onClick: () -> Unit) {
    val tones = starPalette(star)
    Column(
        Modifier.clip(RoundedCornerShape(Ui.RadiusSmall)).clickable(role = Role.Button, onClickLabel = "Open the star gallery", onClick = onClick).padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Canvas(Modifier.size(46.dp)) {
            val r = 7.5.dp.toPx()
            val (flat, lean) = ringPlane(star)
            val hole = star >= FlameEngine.FIRST_FORM
            val ring = Size(38.dp.toPx(), 38.dp.toPx() * flat)
            val corner = Offset(center.x - ring.width / 2f, center.y - ring.height / 2f)
            fun half(from: Float) = rotate(Math.toDegrees(lean.toDouble()).toFloat()) { drawArc(tones.light.copy(alpha = 0.85f), from, 180f, false, corner, ring, style = Stroke(1.3.dp.toPx(), cap = StrokeCap.Round)) }
            drawCircle(Glow.radial(listOf(tones.base.copy(alpha = 0.60f), Color.Transparent), center, r * 2.5f), r * 2.5f)
            half(180f)
            drawCircle(if (hole) Sky.Zenith else tones.light, r)
            if (hole) drawCircle(tones.light, r, style = Stroke(1.8.dp.toPx())) else drawCircle(Glow.radial(listOf(Color.White, tones.light, tones.base), center - Offset(r * 0.25f, r * 0.25f), r * 1.3f), r)
            half(0f)
        }
        SmallLabel("Stars\u00A0›", maxLines = 1)
    }
}

/** A small pencil: this can be changed. */
@Composable
private fun Pencil(color: Color) {
    Canvas(Modifier.size(13.dp)) {
        val u = size.width / 12f
        val body = Path().apply { moveTo(1.2f * u, 10.8f * u); lineTo(1.9f * u, 7.9f * u); lineTo(8.6f * u, 1.2f * u); lineTo(10.8f * u, 3.4f * u); lineTo(4.1f * u, 10.1f * u); close() }
        drawPath(body, color, style = Stroke(1.2f * u, join = StrokeJoin.Round))
    }
}

/** What the third figure says about this week's vigil. */
private fun vigilFigure(sh: ShrineState?): Pair<String, String>? {
    if (sh == null || sh.status == ShrineState.NONE) return null
    val progress = sh.progress
    return when {
        sh.status == WeekStatus.OPEN -> (if (sh.daysLeft == 1) "1 day" else "${sh.daysLeft} days") to "to pick a vigil"
        sh.status == WeekStatus.WON -> "Won" to "your vigil"
        progress != null -> "${(progress.fraction * 100).toInt().coerceIn(0, 99)}%" to "of your vigil"
        else -> null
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
        drawCircle(Glow.radial(listOf(Color.White.copy(alpha = 0.55f), Accent.hot.copy(alpha = 0.22f), Color.Transparent), center = m, radius = size * 2.6f), radius = size * 2.6f, center = m)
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
                drawCircle(Glow.radial(listOf(Accent.hot.copy(alpha = 0.9f), Color.Transparent), center = o, radius = size * 1.6f), radius = size * 1.6f, center = o)
                drawPath(sparklePath(o.x, o.y, size, size * 0.3f), Accent.hot)
            }
        }
    }
}

@Composable
private fun OrbitHero(info: FlameInfo, steps: Int, goal: Int, height: Dp) {
    val target = if (goal <= 0) 0f else (steps.toFloat() / goal.toFloat()).coerceIn(0f, 10f)
    val fraction by animateFloatAsState(target, tween(1100, easing = FastOutSlowInEasing), label = "orbit")
    val phase by rememberInfiniteTransition(label = "moons").animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "moons")
    val star = flameStyle(info).star
    // TON 618 has room to spread: the hero is wider than the star's usual box, so the king is drawn larger here.
    val starSize = if (rippleStrength(star) > 0f) TON_HERO_SIZE else 224.dp
    val touch = rememberStarTouch()
    val shaders = remember { RingShaders.compile() }
    if (shaders != null) {
        ShaderHero(shaders, info, fraction, height)
        return
    }
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .semantics { contentDescription = "Your star, ${flameName(info)}" }
            .touches(touch),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) { drawOrbits(info.star, touch.seconds, center, SPARKS.toPx(), front = false, bright = touch.sparks) }
        val openness = diskOpenness(star)
        // The waveform is sized from the black hole's own shadow, so it fits at any size.
        val shadow = rippleStrength(star) * starRadius(star, FlameEngine.heatFor(info.total, star), with(LocalDensity.current) { starSize.toPx() } / 2f)
        OrbitRings(fraction, openness, shadow, front = false, modifier = Modifier.fillMaxSize(), phase = phase)
        FlameView(info, Modifier.requiredSize(starSize), halo = true, ahead = touch.ahead)
        OrbitRings(fraction, openness, shadow, front = true, modifier = Modifier.fillMaxSize(), phase = phase)
        Canvas(Modifier.fillMaxSize()) {
            drawOrbits(info.star, touch.seconds, center, SPARKS.toPx(), front = true, bright = touch.sparks)
            drawRipples(touch.ripples, info.star, this.size.width * 0.62f)
        }
    }
}

/** The star inside its ring, both drawn by shaders. */
@Composable
private fun ShaderHero(shaders: RingShaders, info: FlameInfo, fraction: Float, height: Dp) {
    val time = rememberShaderTime()
    val touch = rememberStarTouch()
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
            .height(height)
            .semantics { contentDescription = "Your star, ${flameName(info)}" }
            .touches(touch),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) { drawOrbits(info.star, touch.seconds, center, SPARKS.toPx(), front = false, bright = touch.sparks) }
        ShaderRing(shaders, info.star, fraction, flash.value, front = false, time = time, modifier = Modifier.fillMaxSize(), ahead = touch.ahead)
        FlameView(info, Modifier.requiredSize(size), halo = true, ahead = touch.ahead)
        ShaderRing(shaders, info.star, fraction, flash.value, front = true, time = time, modifier = Modifier.fillMaxSize(), ahead = touch.ahead)
        Canvas(Modifier.fillMaxSize()) {
            drawOrbits(info.star, touch.seconds, center, SPARKS.toPx(), front = true, bright = touch.sparks)
            drawRipples(touch.ripples, info.star, this.size.width * 0.62f)
        }
    }
}

/** The height of the star with its ring: as much as there is, but never less than it needs. */
private val HERO_MOST = 330.dp
private val HERO_LEAST = 290.dp

/** With the button of the comet, or the two lines of a shower, under it the star gives up some of the empty sky around it, never of itself. */
private val HERO_BESIDE_COMET = 236.dp

private val TON_HERO_SIZE = 300.dp

/** How wide the star with the sparks round it is, as on the wallpaper. */
private val SPARKS = 330.dp
