package com.ashstride.app.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.ashstride.app.domain.FlameEngine
import com.ashstride.app.domain.FlameInfo
import com.ashstride.app.domain.Words
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.theme.Ui
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private const val TAU = 6.2831855f

private class Mote(val x: Float, val cycles: Int, val offset: Float, val size: Float, val sway: Float)

/**
 * Full-screen showcase of one star: a slow drift of dust, rings of light spreading from it, and a burst when it is tapped.
 * Tinted by the star's own palette. [onUse] (gallery only) wears the star as your indicator; [inUse] says whether it
 * already is. On the last tier the five black hole forms are listed under the star.
 */
@Composable
fun FlameShowcase(
    info: FlameInfo,
    onOpenTierMap: () -> Unit,
    onDismiss: () -> Unit,
    onUse: ((star: Int, pure: Boolean) -> Unit)? = null,
    /** The star and form the player wears now (gallery only). */
    wearing: Pair<Int, Boolean>? = null,
    /** The longest run without a Mender, which decides whether this star's flawless form is theirs. */
    bestPure: Int = 0,
    /** Changes the form of the star that is worn now. Given wherever [info] is, or may be, that star. */
    onForm: ((pure: Boolean) -> Unit)? = null,
    /** The running streak has been mended, so the plain form of the star is the mended one. */
    mended: Boolean = info.hasMendSeam,
) {
    val pureOwned = FlameEngine.isPureUnlocked(info.star, bestPure)
    // The flawless form can be looked at by everyone; only its owner can wear it.
    var shownPure by remember(info.star) { mutableStateOf(info.pure) }
    val seam = mended && !shownPure
    val worn = onForm != null && (wearing == null || wearing.first == info.star)
    val drawn = info.copy(pure = shownPure, hasMendSeam = seam)
    val inUse = wearing != null && wearing == (info.star to shownPure)
    val pal = crystalPalette(info)
    val style = flameStyle(info)
    val total = flameTotalDays(info)
    val tint = pal.glow
    val dark = Ui.BgBottom
    val unlocked = FlameEngine.isUnlocked(info.star, total)

    val inf = rememberInfiniteTransition(label = "showcase")
    val t by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "t")
    var burstCount by remember { mutableIntStateOf(0) }
    val burst = remember { Animatable(1f) }
    fun form(pure: Boolean) {
        if (pure != shownPure) burstCount += 1
        shownPure = pure
        if (worn && (pureOwned || !pure)) onForm?.invoke(pure)
    }
    LaunchedEffect(burstCount) {
        if (burstCount > 0) {
            burst.snapTo(0f)
            burst.animateTo(1f, tween(1200, easing = FastOutSlowInEasing))
        }
    }
    val motes = remember {
        List(44) { i ->
            val h1 = ((i * 7919) % 1000) / 1000f
            val h2 = ((i * 104729) % 1000) / 1000f
            Mote(x = h1 - 0.5f, cycles = 1 + i % 3, offset = h2, size = 1.2f + (i % 4) * 0.7f, sway = 6f + (i % 5) * 3f)
        }
    }
    val scroll = rememberScrollState()

    FullScreenLayer(onBack = onDismiss) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(dark, lerp(dark, pal.deep, 0.45f), dark))),
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height * 0.22f
                val md = size.minDimension

                drawCircle(
                    Glow.radial(listOf(tint.copy(alpha = 0.26f), Color.Transparent), Offset(cx, cy), md * 0.8f),
                    radius = md * 0.8f, center = Offset(cx, cy),
                )
                for (k in 0 until 3) {
                    val ph = (t * 3f + k / 3f) % 1f
                    drawCircle(
                        color = pal.rim.copy(alpha = (1f - ph) * 0.30f),
                        radius = md * 0.14f + ph * md * 0.62f,
                        center = Offset(cx, cy),
                        style = Stroke(width = 1.5.dp.toPx()),
                    )
                }
                for (m in motes) {
                    val p = (t * m.cycles + m.offset) % 1f
                    val x = cx + m.x * size.width + sin(p * TAU * 2f) * m.sway.dp.toPx()
                    val y = size.height * 0.86f - p * size.height * 0.80f
                    val a = sin(p * PI.toFloat()).coerceIn(0f, 1f)
                    drawCircle(lerp(tint, pal.hot, 0.5f).copy(alpha = a * 0.75f), m.size.dp.toPx(), Offset(x, y))
                }
                val b = burst.value
                if (burstCount > 0 && b < 1f) {
                    val fade = 1f - b
                    drawCircle(pal.hot.copy(alpha = fade * 0.5f), md * 0.10f + b * md * 0.55f, Offset(cx, cy), style = Stroke(3.dp.toPx()))
                    for (i in 0 until 36) {
                        val a = Math.toRadians(i * 10.0 + (i % 3) * 4.0)
                        val d = md * (0.12f + b * (0.30f + 0.35f * ((i * 5) % 7) / 6f))
                        drawCircle(
                            color = (if (i % 2 == 0) pal.hot else tint).copy(alpha = fade),
                            radius = (if (i % 3 == 0) 4f else 2.5f).dp.toPx() * (1f - b * 0.5f),
                            center = Offset(cx + d * cos(a).toFloat(), cy + d * sin(a).toFloat()),
                        )
                    }
                }
            }

            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(scroll)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.fillMaxWidth().height(320.dp), contentAlignment = Alignment.Center) {
                    FlameView(
                        drawn,
                        Modifier
                            .fillMaxWidth(0.86f)
                            .aspectRatio(1f)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { burstCount += 1 },
                        halo = true,
                    )
                }
                SmallLabel(flameTierLabel(info) + if (shownPure) " · ${Words.FLAWLESS}" else "", color = if (shownPure) Color.White else Ui.Gold, textAlign = TextAlign.Center)
                Text(
                    flameName(info),
                    style = MaterialTheme.typography.displaySmall,
                    color = tint,
                    textAlign = TextAlign.Center,
                )
                if (unlocked) {
                    Text("${Fmt.n(total)} day streak", style = MaterialTheme.typography.titleMedium, color = Ui.Text)
                } else {
                    Text("Unlocks on day ${Fmt.n(FlameEngine.starUnlockDay(info.star))}", style = MaterialTheme.typography.titleMedium, color = pal.rim)
                }
                Text(
                    STAR_DESCRIPTIONS[style.star],
                    style = MaterialTheme.typography.bodyMedium,
                    color = pal.rim,
                    textAlign = TextAlign.Center,
                )
                if (unlocked || pureOwned) {
                    Spacer(Modifier.height(2.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FormChip(if (mended) "Mended" else "Standard", selected = !shownPure, tint = tint) { form(false) }
                        FormChip(Words.FLAWLESS, selected = shownPure, tint = Color.White) { form(true) }
                    }
                    if (shownPure) {
                        Text(
                            if (style.isBlackHole) "One small white star burns in the middle of its shadow." else "A clean rim of pale light runs all the way round it.",
                            style = MaterialTheme.typography.bodyMedium, color = Color.White, textAlign = TextAlign.Center,
                        )
                        if (pureOwned) Text(
                            if (worn) "You wear it now. You earned it without a single Mender." else "Yours. You earned it without a single Mender.",
                            style = MaterialTheme.typography.bodySmall, color = pal.light, textAlign = TextAlign.Center,
                        ) else {
                            val need = FlameEngine.pureUnlockDay(info.star)
                            Text(
                                "Not yours yet. It takes ${Words.count(need, "day")} in a row without a Mender. Your longest such run is ${Words.count(bestPure, "day")}.",
                                style = MaterialTheme.typography.bodySmall, color = pal.light, textAlign = TextAlign.Center,
                            )
                            HairBar((bestPure.toFloat() / need).coerceIn(0f, 1f), color = Color.White)
                        }
                    }
                }
                val next = FlameEngine.nextUnlock(total)
                if (shownPure && !pureOwned) Unit
                else if (next != null) {
                    val from = FlameEngine.starUnlockDay(maxOf(0, next.first - 1))
                    val to = FlameEngine.starUnlockDay(next.first)
                    HairBar(((total - from).toFloat() / (to - from).toFloat()).coerceIn(0f, 1f), color = tint)
                    Text("${Words.count(next.second, "day")} to ${STAR_NAMES[next.first]}", style = MaterialTheme.typography.bodySmall, color = pal.light)
                } else {
                    Text("Every star is unlocked. The cycle goes round again.", style = MaterialTheme.typography.bodySmall, color = pal.light)
                }
                if (style.isBlackHole || total >= FlameEngine.starUnlockDay(FlameEngine.FIRST_FORM)) {
                    Spacer(Modifier.height(4.dp))
                    BlackHoleStrip(total, info.star, onPick = if (onUse != null) { s -> onUse(s, false) } else null)
                }
                if (seam && unlocked) {
                    Text(
                        "The gold dust round the star is the work of a Mender. It holds the star steady: this streak was repaired once.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Ui.Gold,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(8.dp))
                if (onUse != null && (if (shownPure) pureOwned else unlocked)) {
                    if (inUse) Text(if (shownPure) "This is your star, ${Words.FLAWLESS.lowercase()}" else "This is your star", style = MaterialTheme.typography.titleSmall, color = tint)
                    else AshButton(if (shownPure) "Wear the ${Words.FLAWLESS.lowercase()} form" else "Wear this star", onClick = { onUse(info.star, shownPure) }, color = tint)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AshGhostButton("Star gallery", onOpenTierMap)
                    AshGhostButton("Close", onDismiss)
                }
                Text("Tap the star for a burst of light", style = MaterialTheme.typography.bodySmall, color = pal.light)
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** One of the two forms of a star, as a small pill: lit when picked. */
@Composable
private fun FormChip(label: String, selected: Boolean, tint: Color, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .clip(shape)
            .background(if (selected) tint.copy(alpha = 0.20f) else Color.Transparent)
            .border(1.dp, tint.copy(alpha = if (selected) 0.9f else 0.45f), shape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected) Color.White else tint.copy(alpha = 0.85f))
    }
}
