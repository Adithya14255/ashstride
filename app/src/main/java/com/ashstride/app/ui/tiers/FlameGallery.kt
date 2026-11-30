package com.ashstride.app.ui.tiers

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ashstride.app.domain.FlameEngine
import com.ashstride.app.domain.FlameInfo
import com.ashstride.app.domain.ProgressSnapshot
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.components.FLAME_TIER_NAMES
import com.ashstride.app.ui.components.FlameShowcase
import com.ashstride.app.ui.components.FlameView
import com.ashstride.app.ui.components.SINGULARITY_STAGES
import com.ashstride.app.ui.components.TrackedLabel
import com.ashstride.app.ui.components.crystalPalette
import com.ashstride.app.ui.components.flameRoman
import com.ashstride.app.ui.components.flameStyle
import com.ashstride.app.ui.components.flameTotalDays
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.theme.Sky
import com.ashstride.app.ui.components.SkyHair

data class FlameGalleryEntry(
    val title: String,
    val subtitle: String,
    val unlockDay: Int,
    val info: FlameInfo,
    val reached: Boolean,
    val current: Boolean,
    val accent: Color,
)

fun flameGalleryEntries(total: Int, live: FlameInfo, hasMend: Boolean): List<FlameGalleryEntry> {
    val out = ArrayList<FlameGalleryEntry>()
    val liveTier = flameStyle(live).tier
    val liveTotal = flameTotalDays(live)
    for (tier in 0..9) {
        val days = listOf(tier * 10 + 1, tier * 10 + 5)
        for ((heatIx, day) in days.withIndex()) {
            if (tier == 9 && day > 89) continue
            val info = if (day == liveTotal && tier == liveTier) live.copy(hasMendSeam = hasMend)
            else FlameEngine.info(day, false)
            val reached = total >= day
            val current = tier == liveTier && day == liveTotal
            out.add(
                FlameGalleryEntry(
                    title = "Tier ${flameRoman(tier)} · ${FLAME_TIER_NAMES[tier]}",
                    subtitle = if (tier == 9 && day >= 90) "Day $day" else "Heat ${heatIx + 1} of 2  ·  day $day",
                    unlockDay = day,
                    info = info,
                    reached = reached,
                    current = current,
                    accent = crystalPalette(info).glow,
                ),
            )
        }
    }
    val singIdx = FlameEngine.singularityStageIndex(total)
    val liveSing = FlameEngine.singularityStageIndex(liveTotal)
    for ((i, stage) in SINGULARITY_STAGES.withIndex()) {
        val day = stage.sampleDay
        val info = if (i == liveSing && day == liveTotal) live.copy(hasMendSeam = hasMend)
        else FlameEngine.info(day, false)
        out.add(
            FlameGalleryEntry(
                title = stage.name,
                subtitle = "Singularity  ·  day ${stage.range}",
                unlockDay = stage.fromDay,
                info = info,
                reached = total >= stage.fromDay,
                current = i == singIdx && i >= 0,
                accent = crystalPalette(info).glow,
            ),
        )
    }
    return out
}

@Composable
fun FlameGallery(s: ProgressSnapshot, modifier: Modifier = Modifier) {
    val total = flameTotalDays(s.flame)
    val entries = remember(total, s.flame, s.streak.runHasMend) {
        flameGalleryEntries(total, s.flame, s.streak.runHasMend)
    }
    val currentIx = entries.indexOfFirst { it.current }.coerceAtLeast(0)
    val state = rememberLazyListState()
    LaunchedEffect(currentIx) { state.scrollToItem((currentIx - 2).coerceAtLeast(0)) }
    var showcase by remember { mutableStateOf<FlameInfo?>(null) }

    LazyColumn(state = state, modifier = modifier, contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
        item {
            TrackedLabel(
                "Every colour the fire has learned",
                color = Sky.Muted,
                modifier = Modifier.padding(bottom = 14.dp),
            )
        }
        items(entries, key = { it.unlockDay.toString() + it.title }) { e ->
            GalleryRow(e) { if (e.reached) showcase = e.info }
            SkyHair(Modifier.padding(vertical = 10.dp))
        }
    }

    val picked = showcase
    if (picked != null) {
        FlameShowcase(picked, onOpenTierMap = { showcase = null }, onDismiss = { showcase = null })
    }
}

@Composable
private fun GalleryRow(e: FlameGalleryEntry, onTap: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = e.reached, onClick = onTap)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(width = 58.dp, height = 76.dp).alpha(if (e.reached) 1f else 0.35f)) {
            FlameView(e.info, Modifier.matchParentSize(), halo = e.reached)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                ColorStar(e.accent, lit = e.reached, current = e.current)
                Text(
                    e.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (e.reached) Sky.Bright else Sky.Muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
            Text(e.subtitle, style = MaterialTheme.typography.bodySmall, color = Sky.Muted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            when {
                e.current -> TrackedLabel("You are here", color = Sky.Dust)
                e.reached -> Text("Reached", style = MaterialTheme.typography.labelSmall, color = e.accent)
                else -> Text("Unlocks day ${Fmt.n(e.unlockDay)}", style = MaterialTheme.typography.labelSmall, color = Sky.Muted)
            }
        }
    }
}

@Composable
private fun ColorStar(color: Color, lit: Boolean, current: Boolean) {
    Canvas(Modifier.size(14.dp)) {
        val c = center
        val r = size.minDimension * 0.22f
        if (current) {
            drawCircle(Sky.Fire.copy(alpha = 0.35f), r * 2.2f, c)
            drawPath(sparklePath(c.x, c.y, r * 2.4f, 1.5.dp.toPx()), Sky.Bright.copy(alpha = 0.85f))
        }
        if (lit) {
            drawCircle(color, r, c)
            drawCircle(Sky.Bright, r * 0.45f, c)
        } else {
            drawCircle(Sky.Muted.copy(alpha = 0.5f), r, c, style = Stroke(1.dp.toPx()))
        }
    }
}