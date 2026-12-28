package com.ashstride.app.ui.world

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashstride.app.AshstrideApp
import com.ashstride.app.domain.DustGrant
import com.ashstride.app.domain.WorldBeast
import com.ashstride.app.domain.WorldRules
import com.ashstride.app.domain.WorldState
import com.ashstride.app.domain.WorldTier
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.celebrate.drawGathering
import com.ashstride.app.ui.components.AshButton
import com.ashstride.app.ui.components.AshDialog
import com.ashstride.app.ui.components.BackHeader
import com.ashstride.app.ui.components.DialogButton
import com.ashstride.app.ui.components.FullScreenLayer
import com.ashstride.app.ui.components.HairBar
import com.ashstride.app.ui.components.NewArt
import com.ashstride.app.ui.components.Page
import com.ashstride.app.ui.components.Section
import com.ashstride.app.ui.components.SerifNumber
import com.ashstride.app.ui.components.SkyBody
import com.ashstride.app.ui.components.SkyLore
import com.ashstride.app.ui.components.SmallLabel
import com.ashstride.app.ui.components.StatRow
import com.ashstride.app.ui.components.WorldView
import com.ashstride.app.ui.components.rememberArt
import com.ashstride.app.ui.components.rememberShaderTime
import com.ashstride.app.ui.components.worldLight
import com.ashstride.app.ui.theme.Ui
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.launch

/** What is played over the page. */
private sealed interface Film {
    data class Birth(val dust: Int) : Film
    data class Break(val from: WorldTier, val to: WorldTier) : Film
    data class Hatch(val beast: WorldBeast) : Film
}

/** "layer 3 of 9", or how deep the last, endless one is by now. */
fun layerText(w: WorldState): String = if (w.tier.next == null) "layer ${Fmt.n(w.layer)}" else "layer ${w.layer} of ${WorldRules.LAYERS}"

/**
 * Your own world. World dust makes it grow through nine layers of a size; then, if your level is high enough, it breaks through to the
 * next size. On the way it holds eggs, and your steps hatch them.
 */
@Composable
fun WorldScreen(app: AshstrideApp, contentPadding: PaddingValues, onBack: () -> Unit) {
    val model = app.model
    val world by model.world.collectAsStateWithLifecycle()
    val met by model.uiPrefs.worldMetFlow.collectAsStateWithLifecycle(true)
    val scope = rememberCoroutineScope()
    val time = rememberShaderTime(everyFrame = false)
    var film by remember { mutableStateOf<Film?>(null) }
    var opened by remember { mutableStateOf<WorldBeast?>(null) }
    var busy by remember { mutableStateOf(false) }
    val pour = remember { Animatable(1f) }

    val w = world
    LaunchedEffect(met, w != null) { if (!met && w != null) film = Film.Birth(w.dust) }

    Page(contentPadding) {
        BackHeader("Your world", onBack)
        if (w == null) {
            SkyBody("Loading your history...", Modifier.fillMaxWidth().padding(vertical = 120.dp), textAlign = TextAlign.Center)
            return@Page
        }
        val growth by animateFloatAsState(w.growth, tween(1500, easing = FastOutSlowInEasing), label = "growth")
        fun act(work: suspend () -> Unit) { if (!busy) { busy = true; scope.launch { try { work() } finally { busy = false } } } }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Hero(w, { growth }, { pour.value }, time)
            SerifNumber(w.tier.title, 28.sp, textAlign = TextAlign.Center, maxLines = 2)
            SmallLabel("World ${w.tier.ordinal + 1} of ${WorldTier.entries.size} · ${layerText(w)}", Modifier.padding(top = 4.dp), textAlign = TextAlign.Center)
            SkyLore(w.tier.line, Modifier.padding(top = 10.dp), textAlign = TextAlign.Center)
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            HairBar(growth, color = worldLight(w.tier))
            val next = w.tier.next
            val left = w.room
            val dust by animateIntAsState(w.dust, tween(1200), label = "dust")
            SkyBody(
                when {
                    next == null -> "It grows on, layer after layer, without an end."
                    left == 0 && w.level < next.level -> "It is full. Reach level ${next.level} to break through; you are level ${w.level}."
                    left == 0 -> "It is full and ready to become a ${next.title}."
                    else -> "${Fmt.n(left ?: 0)} dust until it can become a ${next.title}."
                },
                textAlign = TextAlign.Center,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Canvas(Modifier.size(26.dp)) { drawDustMark(time.value) }
                SerifNumber(Fmt.n(dust), 24.sp)
                SmallLabel("world dust")
            }
            val give = minOf(w.dust, w.room ?: Int.MAX_VALUE)
            when {
                w.canBreakThrough -> AshButton("Break through", onClick = {
                    act { val from = w.tier; if (model.breakThrough()) film = Film.Break(from, from.next ?: from) }
                }, modifier = Modifier.fillMaxWidth(), color = Ui.Gold)
                give > 0 -> AshButton("Feed it ${Fmt.n(give)} dust", enabled = pour.value >= 1f && !busy, onClick = {
                    act {
                        if (model.feedWorld(give) > 0) { pour.snapTo(0f); pour.animateTo(1f, tween(1900, easing = LinearEasing)) }
                    }
                }, modifier = Modifier.fillMaxWidth())
                w.full -> SkyBody("Dust you find now is kept for later.", color = Ui.Text3, textAlign = TextAlign.Center)
                else -> SkyBody("No dust left. The list below says where it comes from.", color = Ui.Text3, textAlign = TextAlign.Center)
            }
        }

        EggSection(w, time, warm = { act { model.warmEgg() } }, hatch = { b -> act { if (model.hatch()) film = Film.Hatch(b) } })

        Section("The twelve beasts", note = "${w.hatched.size} of 12 live in your world.") {
            for (row in WorldRules.BEASTS.chunked(4)) {
                Row(Modifier.fillMaxWidth()) { for (b in row) BeastCell(b, w, Modifier.weight(1f)) { opened = b } }
            }
        }

        Section("Where dust comes from") {
            Column {
                StatRow("Meteor shower", "${WorldRules.showerDust(0)}+", "more with every step in it")
                StatRow("Vigil kept", "${WorldRules.vigilDust(com.ashstride.app.domain.ChallengeTier.EASY)} to ${WorldRules.vigilDust(com.ashstride.app.domain.ChallengeTier.LEGENDARY)}", "the harder, the more")
                StatRow("New place on the journey", "${WorldRules.PLACE}")
                StatRow("Goal met all seven days", "${WorldRules.PERFECT_WEEK}", "Monday to Sunday")
                StatRow("New star or great feat", "10 to 150")
                StatRow("Twice your goal in a day", "${WorldRules.DOUBLE_DAY}", "${WorldRules.GREAT_DAY} for one and a half times")
            }
        }
        val latest = remember(w.grants) { w.grants.take(5) }
        Section("Found lately") { Column { for (g in latest) Found(g) } }
    }

    val b = opened
    if (b != null && w != null) BeastDialog(b, w) { opened = null }

    when (val f = film) {
        null -> Unit
        is Film.Birth -> Layer({ film = null; scope.launch { model.uiPrefs.setWorldMet() } }) { WorldBirthFilm(f.dust, it) }
        is Film.Break -> Layer({ film = null }) { BreakThroughFilm(f.from, f.to, it) }
        is Film.Hatch -> Layer({ film = null }) { HatchFilm(f.beast, it) }
    }
}

@Composable
private fun Layer(leave: () -> Unit, content: @Composable (() -> Unit) -> Unit) = FullScreenLayer(leave) { content(leave) }

/** The world with its beasts walking round it. While dust is poured in, light runs to it from all sides. */
@Composable
private fun Hero(w: WorldState, growth: () -> Float, pour: () -> Float, time: State<Float>) {
    val arts = WorldRules.BEASTS.map { b -> if (b.beast.key in w.hatched) rememberArt(NewArt.beast(b.beast.key), BEAST_SMALL) else null }
    Box(
        Modifier.fillMaxWidth().height(330.dp).semantics { contentDescription = "Your world: ${w.tier.title}, ${layerText(w)}" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val x = pour()
            drawGathering(center, size.width * 0.62f, Color(0xFFFFDC9A), x / 0.8f)
        }
        WorldView(w.tier, Modifier.size(272.dp), growth, flash = { val x = pour(); if (x >= 1f) 0f else sin(((x - 0.35f) / 0.65f).coerceIn(0f, 1f) * PI.toFloat()) }, time = time)
        Canvas(Modifier.fillMaxSize()) {
            val r = minOf(size.width / 2f - 22.dp.toPx(), size.height / 2f - 20.dp.toPx())
            for (i in 0 until 12) {
                val a = (-PI / 2 + 2 * PI * i / 12).toFloat() + time.value * 0.022f
                val at = Offset(center.x + r * cos(a), center.y + r * sin(a) + 2.5.dp.toPx() * sin(time.value * 0.8f + i * 1.7f))
                if (WorldRules.BEASTS[i].beast.key in w.hatched) drawBeast(arts[i], at, 46.dp.toPx())
                else drawCircle(PEARL.copy(alpha = 0.22f), 1.6.dp.toPx(), at)
            }
        }
    }
}

/** The egg that comes next: where it lies, what it still needs, and the button to go on. */
@Composable
private fun EggSection(w: WorldState, time: State<Float>, warm: () -> Unit, hatch: (WorldBeast) -> Unit) {
    val next = w.next ?: return
    val p = w.progress
    Section(
        when { w.canHatch -> "The egg is ready"; p != null -> "Warming an egg"; w.eggFound -> "You found an egg"; else -> "The next egg" },
        note = if (p == null && !w.eggFound) "It waits in the ${next.tier.title}, layer ${next.layer}." else null,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Canvas(Modifier.size(104.dp, 124.dp)) { drawEgg(next.beast, center, size.height * 0.36f, p?.fraction ?: 0f, time.value, found = p != null || w.eggFound) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(next.beast.name, style = androidx.compose.material3.MaterialTheme.typography.titleLarge, color = Ui.Text)
                val d = next.deed
                Need("Steps", p?.steps ?: 0, d.steps.toLong())
                if (d.goals > 0) Need("Goals met", (p?.goals ?: 0).toLong(), d.goals.toLong())
                if (d.day > 0) Need("Best day", (p?.bestDay ?: 0).toLong(), d.day.toLong())
            }
        }
        when {
            w.canHatch -> AshButton("Hatch it", onClick = { hatch(next) }, modifier = Modifier.fillMaxWidth(), color = PEARL)
            p != null -> SkyBody("Counted since you began to warm it.", color = Ui.Text3)
            w.eggFound -> {
                SkyBody("Your steps from now on will warm it.")
                AshButton("Warm the egg", onClick = warm, modifier = Modifier.fillMaxWidth())
            }
            else -> SkyBody("Let your world grow to find it.")
        }
    }
}

@Composable
private fun Need(what: String, have: Long, need: Long) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            SmallLabel(what)
            SmallLabel("${Fmt.n(minOf(have, need))} of ${Fmt.n(need)}", color = if (have >= need) Ui.Gold else Ui.Text2)
        }
        HairBar(have / need.toFloat(), color = if (have >= need) Ui.Gold else PEARL)
    }
}

@Composable
private fun BeastCell(b: WorldBeast, w: WorldState, modifier: Modifier, onClick: () -> Unit) {
    val here = b.beast.key in w.hatched
    val art = if (here) rememberArt(NewArt.beast(b.beast.key), BEAST_SMALL) else null
    Column(
        modifier.clip(RoundedCornerShape(Ui.RadiusSmall)).clickable(role = Role.Button, onClick = onClick).padding(vertical = 8.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Canvas(Modifier.size(64.dp)) {
            if (here) drawBeast(art, center, size.minDimension)
            else drawEgg(b.beast, center, size.minDimension * 0.32f, 0f, 0f, found = b === w.next && (w.eggFound || w.egg != null))
        }
        SmallLabel(b.beast.name.removePrefix("The "), color = if (here) Ui.Text else Ui.Text3, textAlign = TextAlign.Center, maxLines = 2)
    }
}

@Composable
private fun BeastDialog(b: WorldBeast, w: WorldState, onDismiss: () -> Unit) {
    val here = b.beast.key in w.hatched
    val art = if (here) rememberArt(NewArt.beast(b.beast.key), BEAST_LARGE) else null
    val time = rememberShaderTime(everyFrame = false)
    AshDialog(
        title = b.beast.name, onDismissRequest = onDismiss,
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Canvas(Modifier.fillMaxWidth().height(if (here) 220.dp else 130.dp)) {
                    if (here) drawBeast(art, center + Offset(0f, 3.dp.toPx() * sin(time.value * 0.9f)), size.height * 0.92f, glow = 1.4f) else drawEgg(b.beast, center, size.height * 0.36f, 0f, time.value, found = b === w.next && (w.eggFound || w.egg != null))
                }
                SkyBody(if (here) "${b.beast.latin}. It lives in your world." else "Its egg lies in the ${b.tier.title}, layer ${b.layer}.", textAlign = TextAlign.Center)
                if (!here) {
                    val d = b.deed
                    SkyBody(
                        listOfNotNull("${Fmt.n(d.steps)} steps", if (d.goals > 0) "${d.goals} goals met" else null, if (d.day > 0) "one day of ${Fmt.n(d.day)} steps" else null).joinToString(", ") + " to hatch it.",
                        textAlign = TextAlign.Center,
                    )
                }
                SmallLabel(if (here) "It brought you ${Fmt.n(b.xp)} XP" else "Brings ${Fmt.n(b.xp)} XP", color = Ui.Gold)
            }
        },
        confirmButton = { DialogButton("Close", onDismiss, quiet = true) },
    )
}

@Composable
private fun Found(g: DustGrant) = StatRow(g.label, "+${Fmt.n(g.amount)}", DateTimeFormatter.ofPattern("d MMMM", Locale.getDefault()).format(g.date))

/** The small living picture of your world that opens it. A point of gold beside it says that something waits there. */
@Composable
fun WorldOrb(w: WorldState, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val time = rememberShaderTime(everyFrame = false)
    Column(
        modifier.clip(RoundedCornerShape(Ui.RadiusSmall)).clickable(role = Role.Button, onClickLabel = "Open your world", onClick = onClick).padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
            WorldView(w.tier, Modifier.fillMaxSize(), { w.growth }, time = time)
            if (w.calls) Canvas(Modifier.align(Alignment.TopEnd).size(10.dp)) { drawCircle(Ui.Gold.copy(alpha = 0.30f)); drawCircle(Ui.Gold, size.minDimension * 0.30f) }
        }
        SmallLabel("Your\u00A0world\u00A0›", maxLines = 1)
    }
}
