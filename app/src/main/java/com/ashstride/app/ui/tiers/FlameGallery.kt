package com.ashstride.app.ui.tiers

import com.ashstride.app.domain.Words
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ashstride.app.domain.FlameEngine
import com.ashstride.app.domain.FlameInfo
import com.ashstride.app.domain.ProgressSnapshot
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.components.AshGhostButton
import com.ashstride.app.ui.components.FLAME_TIER_NAMES
import com.ashstride.app.ui.components.FlameShowcase
import com.ashstride.app.ui.components.FlameView
import com.ashstride.app.ui.components.STAR_NAMES
import com.ashstride.app.ui.components.TrackedLabel
import com.ashstride.app.ui.components.starPalette
import com.ashstride.app.ui.components.starPreviewInfo
import com.ashstride.app.ui.theme.Ui

/** One star of the cycle as the gallery lists it. */
data class FlameGalleryEntry(
    val star: Int,
    val title: String,
    val subtitle: String,
    val unlockDay: Int,
    val info: FlameInfo,
    val reached: Boolean,
    /** The flawless form of this star is the player's (a run of this many days without a Mender has been reached). */
    val pureOwned: Boolean,
    val newest: Boolean,
    val accent: Color,
)

fun flameGalleryEntries(total: Int, hasMend: Boolean, bestPure: Int = 0): List<FlameGalleryEntry> {
    val newest = FlameEngine.autoStar(total)
    return (0 until FlameEngine.STAR_COUNT).map { star ->
        val form = star - FlameEngine.FIRST_FORM
        FlameGalleryEntry(
            star = star,
            title = STAR_NAMES[star],
            subtitle = if (star < FlameEngine.FIRST_FORM) "Tier ${star + 1} · ${FLAME_TIER_NAMES[star]}"
            else "Tier 10 · ${FLAME_TIER_NAMES.last()}, form ${form + 1} of ${com.ashstride.app.domain.FlameEngine.FORM_COUNT}",
            unlockDay = FlameEngine.starUnlockDay(star),
            info = starPreviewInfo(star, hasMend && star == newest),
            reached = FlameEngine.isUnlocked(star, total),
            pureOwned = FlameEngine.isPureUnlocked(star, bestPure),
            newest = star == newest,
            accent = starPalette(star).glow,
        )
    }
}

/**
 * Every star of the cycle: the nine of stellar life and the five forms of the black hole. Unlocked ones can be opened
 * and worn as your indicator ([chosen] is the star picked, or -1 for the newest).
 */
@Composable
fun FlameGallery(s: ProgressSnapshot, chosen: Int, chosenPure: Boolean, onPick: (star: Int, pure: Boolean) -> Unit, modifier: Modifier = Modifier) {
    val total = s.flame.total
    val bestPure = s.streak.bestPure
    val entries = remember(total, s.streak.runHasMend, bestPure) { flameGalleryEntries(total, s.streak.runHasMend, bestPure) }
    val newest = FlameEngine.autoStar(total)
    val (wearing, wearingPure) = FlameEngine.resolve(total, s.streak.pure, bestPure, chosen, chosenPure)
    val state = rememberLazyListState()
    LaunchedEffect(newest) { state.scrollToItem((newest - 1).coerceAtLeast(0) + 1) }
    var showcase by remember { mutableStateOf<FlameGalleryEntry?>(null) }

    LazyColumn(
        state = state,
        modifier = modifier,
        contentPadding = PaddingValues(bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Ui.Radius))
                    .background(Ui.CardHi.copy(alpha = 0.9f))
                    .border(1.dp, Ui.Stroke, RoundedCornerShape(Ui.Radius))
                    .padding(Ui.CardPad),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TrackedLabel("Your star", color = Ui.Text3)
                Text(
                    STAR_NAMES[wearing] + (if (wearingPure) " · ${Words.FLAWLESS.lowercase()}" else "") + (if (chosen < 0 || chosen == newest) " · newest" else ""),
                    style = MaterialTheme.typography.titleLarge,
                    color = starPalette(wearing).glow,
                )
                Text(
                    "Every ten days a new star lights, up to the black hole on day 90, which has five forms of its own. " +
                        "Tap any unlocked star to wear it as your indicator. A star reached on a run with no Mender in it also unlocks its ${Words.FLAWLESS.lowercase()} form: pick it inside the star's page.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Ui.Text2,
                )
                if (chosen >= 0 && (chosen != newest || chosenPure)) AshGhostButton("Always show the newest", onClick = { onPick(-1, false) })
            }
        }
        items(entries, key = { it.star }) { e ->
            GalleryRow(e, wearing = e.star == wearing, wearingPure = wearingPure) { showcase = e }
        }
    }

    val picked = showcase
    if (picked != null) {
        FlameShowcase(
            picked.info,
            onOpenTierMap = { showcase = null },
            onDismiss = { showcase = null },
            onUse = { star, pure -> onPick(star, pure); showcase = null },
            wearing = wearing to wearingPure,
            bestPure = bestPure,
        )
    }
}

@Composable
private fun GalleryRow(e: FlameGalleryEntry, wearing: Boolean, wearingPure: Boolean, onTap: () -> Unit) {
    val shape = RoundedCornerShape(Ui.Radius)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Ui.Card.copy(alpha = 0.85f))
            .border(1.dp, if (wearing) e.accent.copy(alpha = 0.75f) else Ui.Stroke, shape)
            .clickable(onClick = onTap)
            .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(76.dp).alpha(if (e.reached || e.pureOwned) 1f else 0.30f)) {
            FlameView(if (wearing && wearingPure) e.info.copy(pure = true, hasMendSeam = false) else e.info, Modifier.size(76.dp), halo = e.reached || e.pureOwned)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                e.title,
                style = MaterialTheme.typography.titleMedium,
                color = if (e.reached) Ui.Text else Ui.Text3,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(e.subtitle, style = MaterialTheme.typography.bodySmall, color = Ui.Text3, maxLines = 2, overflow = TextOverflow.Ellipsis)
            when {
                wearing -> TrackedLabel(if (wearingPure) "Wearing · ${Words.FLAWLESS.lowercase()}" else "Wearing", color = e.accent, size = 10.5.sp)
                e.newest -> TrackedLabel("Newest", color = Ui.Gold, size = 10.5.sp)
                e.reached -> Text(if (e.pureOwned) "Unlocked · ${Words.FLAWLESS.lowercase()} form too" else "Unlocked", style = MaterialTheme.typography.labelSmall, color = e.accent)
                e.pureOwned -> Text("${Words.FLAWLESS} form unlocked", style = MaterialTheme.typography.labelSmall, color = e.accent)
                else -> Text("Unlocks on day ${Fmt.n(e.unlockDay)}", style = MaterialTheme.typography.labelSmall, color = Ui.Text3)
            }
        }
    }
}
