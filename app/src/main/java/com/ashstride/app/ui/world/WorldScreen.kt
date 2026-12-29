package com.ashstride.app.ui.world

import android.widget.Toast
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
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashstride.app.AshstrideApp
import com.ashstride.app.domain.Brought
import com.ashstride.app.domain.DustSource
import com.ashstride.app.domain.Trait
import com.ashstride.app.domain.Words
import com.ashstride.app.domain.WorldBeast
import com.ashstride.app.domain.WorldRules
import com.ashstride.app.domain.WorldState
import com.ashstride.app.domain.WorldTier
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.celebrate.drawGathering
import com.ashstride.app.ui.components.AshButton
import com.ashstride.app.ui.components.AshDialog
import com.ashstride.app.ui.components.AshGhostButton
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
import com.ashstride.app.ui.guide.GuideTip
import com.ashstride.app.ui.guide.GuideTopic
import com.ashstride.app.ui.theme.Ui
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What is played over the page. */
private sealed interface Film {
    data class Birth(val dust: Int) : Film
    data class Break(val from: WorldTier, val to: WorldTier) : Film
    data class Hatch(val beast: WorldBeast) : Film
    data class Gift(val beast: WorldBeast, val found: Brought) : Film
}

/** "layer 3 of 9", or how deep the last, endless one is by now. */
fun layerText(w: WorldState): String = if (w.tier.next == null) "layer ${Fmt.n(w.layer)}" else "layer ${w.layer} of ${WorldRules.LAYERS}"

/**
 * Your own world. World dust makes it grow, one layer at a time, through nine layers of a size; then, if your level is high enough, it breaks through to the
 * next size. On the way it holds eggs, and your steps hatch them. One of the beasts can walk with you.
 */
@Composable
fun WorldScreen(app: AshstrideApp, contentPadding: PaddingValues, onBack: () -> Unit) {
    val model = app.model
    val world by model.world.collectAsStateWithLifecycle()
    val today by model.today.collectAsStateWithLifecycle()
    val nowMs by model.now.collectAsStateWithLifecycle()
    val met by model.uiPrefs.worldMetFlow.collectAsStateWithLifecycle(true)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val time = rememberShaderTime(everyFrame = false)
    var film by remember { mutableStateOf<Film?>(null) }
    var opened by remember { mutableStateOf<WorldBeast?>(null) }
    var busy by remember { mutableStateOf(false) }
    val pour = remember { Animatable(1f) }

    val w = world
    LaunchedEffect(met, w != null) { if (!met && w != null) film = Film.Birth(w.dust) }

    Page(contentPadding) {
        BackHeader("Your world", onBack, tip = GuideTopic.WORLD)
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

        fun feed(layers: Int) = act {
            if (model.feedWorld(w.costOf(layers)) > 0) { pour.snapTo(0f); pour.animateTo(1f, tween(1500, easing = LinearEasing)) }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val dust by animateIntAsState(w.dust, tween(1200), label = "dust")
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Canvas(Modifier.size(26.dp)) { drawDustMark(time.value) }
                SerifNumber(Fmt.n(dust), 28.sp)
                SmallLabel("world dust")
                GuideTip(GuideTopic.DUST)
            }
            Layers(w)
            val next = w.tier.next
            val within = w.layersWithin
            when {
                w.canBreakThrough -> {
                    SkyBody("All nine layers are full. The next size is waiting: ${next?.title}.", textAlign = TextAlign.Center)
                    AshButton("Break through", onClick = {
                        act { val from = w.tier; if (model.breakThrough()) film = Film.Break(from, from.next ?: from) }
                    }, modifier = Modifier.fillMaxWidth(), color = Ui.Gold)
                }
                w.full -> SkyBody("All nine layers are full. Reach level ${next?.level} to break through; you are level ${w.level}. Dust you find now is kept.", textAlign = TextAlign.Center)
                else -> {
                    val goal = if (next != null && w.layer == WorldRules.LAYERS) "Fill the last layer" else "Grow to layer ${Fmt.n(w.layer + 1)}"
                    AshButton("$goal · ${Fmt.n(w.toLayer)} dust", enabled = within > 0 && pour.value >= 1f && !busy, onClick = { feed(1) }, modifier = Modifier.fillMaxWidth())
                    if (within > 1) AshGhostButton("Grow ${Fmt.n(within)} layers · ${Fmt.n(w.costOf(within))} dust", enabled = pour.value >= 1f && !busy, onClick = { feed(within) }, modifier = Modifier.fillMaxWidth())
                    if (within == 0) SkyBody("${Fmt.n(w.toLayer - w.dust)} more dust for the next layer.", color = Ui.Text3, textAlign = TextAlign.Center)
                }
            }
        }

        if (w.hatched.isNotEmpty()) CompanionSection(w, today, nowMs, time) { b -> act { model.openGift()?.let { film = Film.Gift(b, it) } } }

        EggSection(w, time, warm = { act { model.warmEgg() } }, hatch = { b -> act { if (model.hatch()) film = Film.Hatch(b) } })

        Section("The twelve beasts", note = "${w.hatched.size} of 12 live in your world. Tap one to see its trait.", tip = GuideTopic.BEASTS.takeIf { w.hatched.isEmpty() }) {
            for (row in WorldRules.BEASTS.chunked(4)) {
                Row(Modifier.fillMaxWidth()) { for (b in row) BeastCell(b, w, Modifier.weight(1f)) { opened = b } }
            }
        }

        val found = remember(w.grants, w.brought) { w.found }
        Section("Where your dust came from", note = "${Fmt.n(found.values.sum())} found so far") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { for (d in DustSource.entries) StatRow(d.title, Fmt.n(found[d] ?: 0), d.how) }
        }
    }

    val b = opened
    if (b != null && w != null) BeastDialog(b, w, today, walk = {
        opened = null
        scope.launch {
            val from = model.walkWith(b.beast.key) ?: return@launch
            withContext(Dispatchers.Main) { Toast.makeText(context, if (from == today) "${b.beast.name} walks with you now" else "${b.beast.name} walks with you from tomorrow", Toast.LENGTH_LONG).show() }
        }
    }) { opened = null }

    when (val f = film) {
        null -> Unit
        is Film.Birth -> Layer({ film = null; scope.launch { model.uiPrefs.setWorldMet() } }) { WorldBirthFilm(f.dust, it) }
        is Film.Break -> Layer({ film = null }) { BreakThroughFilm(f.from, f.to, it) }
        is Film.Hatch -> Layer({ film = null }) { HatchFilm(f.beast, it) }
        is Film.Gift -> Layer({ film = null }) { GiftFilm(f.beast, f.found, it) }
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

/** The nine layers of the size it has now: the ones that are grown, and the one that comes next. The last size has no end, so it has no nine. */
@Composable
private fun Layers(w: WorldState) {
    if (w.tier.next == null) return
    val light = worldLight(w.tier)
    Canvas(Modifier.fillMaxWidth().height(8.dp).semantics { contentDescription = "${if (w.full) WorldRules.LAYERS else w.layer - 1} of ${WorldRules.LAYERS} layers grown" }) {
        val gap = 5.dp.toPx()
        val part = (size.width - gap * (WorldRules.LAYERS - 1)) / WorldRules.LAYERS
        val round = CornerRadius(size.height / 2f, size.height / 2f)
        for (i in 0 until WorldRules.LAYERS) {
            val at = Offset(i * (part + gap), 0f)
            drawRoundRect(Ui.Track, at, Size(part, size.height), round)
            if (w.full || i < w.layer - 1) drawRoundRect(light, at, Size(part, size.height), round)
            // What the dust in hand would fill of the next one.
            else if (i == w.layer - 1) {
                val x = (w.dust / maxOf(1, w.toLayer).toFloat()).coerceIn(0f, 1f)
                if (x > 0f) drawRoundRect(light.copy(alpha = 0.38f), at, Size(maxOf(size.height, part * x), size.height), round)
            }
        }
    }
}

/** What a trait or a gift brought, in words: "40 XP, 12 dust". */
internal fun bounty(xp: Int, dust: Int, honor: Int): String =
    listOfNotNull(if (xp > 0) "${Fmt.n(xp)} XP" else null, if (dust > 0) "${Fmt.n(dust)} world dust" else null, if (honor > 0) "${Fmt.n(honor)} honor" else null).joinToString(", ")

/** Who walks with you, what that does, and the gift it finds from time to time. */
@Composable
private fun CompanionSection(w: WorldState, today: LocalDate, nowMs: Long, time: State<Float>, open: (WorldBeast) -> Unit) {
    val b = w.companion(today)
    Section("Your companion", tip = GuideTopic.BEASTS) {
        if (b == null) {
            SkyBody("One of your beasts can walk with you. Each has a trait of its own, and finds gifts on the way. Tap one below to choose.")
            return@Section
        }
        val trait = Trait.of(b.beast.key)
        val art = rememberArt(NewArt.beast(b.beast.key), BEAST_SMALL)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Canvas(Modifier.size(104.dp)) { drawBeast(art, center + Offset(0f, 2.5.dp.toPx() * sin(time.value * 0.9f)), size.minDimension * 0.96f, glow = 1.4f) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(b.beast.name, style = MaterialTheme.typography.titleLarge, color = Ui.Text)
                Text(trait.title, style = MaterialTheme.typography.titleSmall, color = Ui.Gold)
                SkyBody(trait.line)
            }
        }
        val by = w.brought.filter { it.key == b.beast.key }
        if (by.isNotEmpty()) SmallLabel("It has brought you ${bounty(by.sumOf { it.xp }, by.sumOf { it.dust }, by.sumOf { it.honor })}.", maxLines = 3)
        val soon = w.companion(today.plusDays(1))
        if (soon != null && soon !== b) SmallLabel("From tomorrow: ${soon.beast.name}.", color = Ui.Text2)
        val at = w.giftAt(today) ?: return@Section
        if (nowMs >= at) AshButton("Open the gift it found", onClick = { open(b) }, modifier = Modifier.fillMaxWidth(), color = Ui.Gold)
        else SkyBody("It brings a gift ${wait(at - nowMs)}.", color = Ui.Text3)
    }
}

/** "in 2 days", "in 5 hours", "within the hour". */
private fun wait(ms: Long): String {
    val hours = ms / 3_600_000L
    return when {
        hours < 1 -> "within the hour"
        hours < 24 -> "in ${Words.count(hours.toInt(), "hour")}"
        else -> "in ${Words.count(((hours + 12) / 24).toInt(), "day")}"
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
                Text(next.beast.name, style = MaterialTheme.typography.titleLarge, color = Ui.Text)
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
internal fun BeastDialog(b: WorldBeast, w: WorldState, today: LocalDate, walk: () -> Unit, onDismiss: () -> Unit) {
    val here = b.beast.key in w.hatched
    val art = if (here) rememberArt(NewArt.beast(b.beast.key), BEAST_LARGE) else null
    val time = rememberShaderTime(everyFrame = false)
    val trait = Trait.of(b.beast.key)
    // The one of tomorrow, if that is another one already.
    val chosen = here && (w.companion(today.plusDays(1)) === b)
    AshDialog(
        title = b.beast.name, onDismissRequest = onDismiss,
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Canvas(Modifier.fillMaxWidth().height(if (here) 190.dp else 120.dp)) {
                    if (here) drawBeast(art, center + Offset(0f, 3.dp.toPx() * sin(time.value * 0.9f)), size.height * 0.92f, glow = 1.4f) else drawEgg(b.beast, center, size.height * 0.36f, 0f, time.value, found = b === w.next && (w.eggFound || w.egg != null))
                }
                Text(trait.title, style = MaterialTheme.typography.titleMedium, color = Ui.Gold, textAlign = TextAlign.Center)
                SkyBody(trait.line, textAlign = TextAlign.Center)
                if (here) {
                    SmallLabel(if (chosen) "It walks with you." else if (w.companion(today) == null) "One beast at a time walks with you." else "It takes over from tomorrow.", textAlign = TextAlign.Center)
                } else {
                    val d = b.deed
                    SkyBody(
                        "Its egg lies in the ${b.tier.title}, layer ${b.layer}. To hatch it: " +
                            listOfNotNull("${Fmt.n(d.steps)} steps", if (d.goals > 0) "${d.goals} goals met" else null, if (d.day > 0) "one day of ${Fmt.n(d.day)} steps" else null).joinToString(", ") + ".",
                        color = Ui.Text3, textAlign = TextAlign.Center,
                    )
                    SmallLabel("Hatching brings ${Fmt.n(b.xp)} XP", textAlign = TextAlign.Center)
                }
            }
        },
        confirmButton = { if (here && !chosen) DialogButton("Walk with it", walk) else DialogButton("Close", onDismiss, quiet = true) },
        dismissButton = if (here && !chosen) { { DialogButton("Close", onDismiss, quiet = true) } } else null,
    )
}

/** The small living picture of your world that opens it. A point of gold beside it says that something waits there. */
@Composable
fun WorldOrb(w: WorldState, calls: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val time = rememberShaderTime(everyFrame = false)
    Column(
        modifier.clip(RoundedCornerShape(Ui.RadiusSmall)).clickable(role = Role.Button, onClickLabel = "Open your world", onClick = onClick).padding(horizontal = 6.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
            WorldView(w.tier, Modifier.fillMaxSize(), { w.growth }, time = time)
            if (calls) Canvas(Modifier.align(Alignment.TopEnd).size(10.dp)) { drawCircle(Ui.Gold.copy(alpha = 0.30f)); drawCircle(Ui.Gold, size.minDimension * 0.30f) }
        }
        SmallLabel("Your\u00A0world\u00A0›", maxLines = 1)
    }
}
