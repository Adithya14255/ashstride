package com.ashstride.app.ui.tiers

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ashstride.app.domain.FlameEngine
import com.ashstride.app.domain.FlameInfo
import com.ashstride.app.domain.ProgressSnapshot
import com.ashstride.app.domain.Words
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.components.AshGhostButton
import com.ashstride.app.ui.components.FLAME_TIER_NAMES
import com.ashstride.app.ui.components.FlameShowcase
import com.ashstride.app.ui.components.FlameView
import com.ashstride.app.ui.components.STAR_NAMES
import com.ashstride.app.ui.components.SkyHair
import com.ashstride.app.ui.components.SmallLabel
import com.ashstride.app.ui.components.fadeUnderHeader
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

/**
 * [mended] draws every star the way it looks on a mended streak. It holds for the whole list or for none of it: which stars carry the
 * gold dust says nothing about the star itself, only about the streak they would all be worn on.
 */
fun flameGalleryEntries(total: Int, mended: Boolean, bestPure: Int = 0): List<FlameGalleryEntry> {
    val newest = FlameEngine.autoStar(total)
    return (0 until FlameEngine.STAR_COUNT).map { star ->
        val form = star - FlameEngine.FIRST_FORM
        FlameGalleryEntry(
            star = star,
            title = STAR_NAMES[star],
            subtitle = if (star < FlameEngine.FIRST_FORM) "Tier ${star + 1} of ${FLAME_TIER_NAMES.size}"
            else "${FLAME_TIER_NAMES.last()} ${form + 1} of ${FlameEngine.FORM_COUNT}",
            unlockDay = FlameEngine.starUnlockDay(star),
            info = starPreviewInfo(star).copy(pure = false, hasMendSeam = mended),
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
fun FlameGallery(s: ProgressSnapshot, chosen: Int, chosenPure: Boolean, onPick: (star: Int, pure: Boolean) -> Unit, onForm: (pure: Boolean) -> Unit, modifier: Modifier = Modifier) {
    val total = s.flame.total
    val bestPure = s.streak.bestPure
    val newest = FlameEngine.autoStar(total)
    val (wearing, wearingPure) = FlameEngine.resolve(total, s.streak.pure, bestPure, chosen, chosenPure)
    val mended = s.streak.runHasMend && !wearingPure
    val entries = remember(total, mended, bestPure) { flameGalleryEntries(total, mended, bestPure) }
    val state = rememberLazyListState()
    LaunchedEffect(newest) { state.scrollToItem((newest - 1).coerceAtLeast(0) + 1) }
    var showcase by remember { mutableStateOf<FlameGalleryEntry?>(null) }

    LazyColumn(
        state = state,
        modifier = modifier.fadeUnderHeader(state),
        contentPadding = PaddingValues(bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(
                Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SmallLabel("You are wearing")
                Text(
                    STAR_NAMES[wearing] + (if (wearingPure) " · ${Words.FLAWLESS.lowercase()}" else "") + (if (chosen < 0 || chosen == newest) " · newest" else ""),
                    style = MaterialTheme.typography.headlineMedium,
                    color = starPalette(wearing).glow,
                )
                Text(
                    "Every ten days a new star lights, up to the black hole on day 90, which has five forms of its own. " +
                        "Tap an unlocked star to wear it. A star reached on a run with no Mender in it also unlocks its ${Words.FLAWLESS.lowercase()} form, which you can pick on the star's own page.",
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
            if (picked.star == wearing) picked.info.copy(pure = wearingPure) else picked.info,
            onOpenTierMap = { showcase = null },
            onDismiss = { showcase = null },
            onUse = { star, pure -> onPick(star, pure); showcase = null },
            wearing = wearing to wearingPure,
            bestPure = bestPure,
            onForm = onForm,
            mended = s.streak.runHasMend,
        )
    }
}

@Composable
private fun GalleryRow(e: FlameGalleryEntry, wearing: Boolean, wearingPure: Boolean, onTap: () -> Unit) {
    SkyHair()
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onTap).padding(top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(76.dp).alpha(if (e.reached || e.pureOwned) 1f else 0.30f)) {
            FlameView(e.info, Modifier.size(76.dp), halo = e.reached || e.pureOwned)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                e.title,
                style = MaterialTheme.typography.titleLarge,
                color = if (e.reached) Ui.Text else Ui.Text3,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(e.subtitle, style = MaterialTheme.typography.bodySmall, color = Ui.Text3, maxLines = 2, overflow = TextOverflow.Ellipsis)
            when {
                wearing -> SmallLabel(if (wearingPure) "Wearing · ${Words.FLAWLESS.lowercase()}" else "Wearing", color = e.accent)
                e.newest -> SmallLabel("Newest", color = Ui.Gold)
                e.reached -> Text(if (e.pureOwned) "Unlocked · ${Words.FLAWLESS.lowercase()} form too" else "Unlocked", style = MaterialTheme.typography.bodySmall, color = e.accent)
                e.pureOwned -> Text("${Words.FLAWLESS} form unlocked", style = MaterialTheme.typography.bodySmall, color = e.accent)
                else -> Text("Unlocks on day ${Fmt.n(e.unlockDay)}", style = MaterialTheme.typography.bodySmall, color = Ui.Text3)
            }
        }
    }
}
