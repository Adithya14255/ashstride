package com.ashstride.app.ui.tiers

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import com.ashstride.app.AshstrideApp
import com.ashstride.app.domain.LevelCurve
import com.ashstride.app.domain.LevelInfo
import com.ashstride.app.domain.ProgressSnapshot
import com.ashstride.app.domain.Tier
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.components.BackHeader
import com.ashstride.app.ui.components.HairBar
import com.ashstride.app.ui.components.SkyBody
import com.ashstride.app.ui.components.SkyHair
import com.ashstride.app.ui.components.TierEmblem
import com.ashstride.app.ui.components.TrackedLabel
import com.ashstride.app.ui.components.tierColor
import com.ashstride.app.ui.theme.Sky

@Composable
fun TierMapScreen(app: AshstrideApp, contentPadding: PaddingValues, initialTab: Int, onGoalClick: () -> Unit, onBack: () -> Unit) {
    val snap by app.model.snapshot.collectAsStateWithLifecycle()
    val goal by app.model.goal.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(initialTab) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BackHeader("Stars & ranks", goal, onGoalClick, onBack)
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(50))
                .background(Sky.Horizon.copy(alpha = 0.85f))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            SegButton("Stars", tab == 0, Modifier.weight(1f)) { tab = 0 }
            SegButton("Rank", tab == 1, Modifier.weight(1f)) { tab = 1 }
        }
        val s = snap
        if (s == null) {
            Text("Loading...", color = Sky.Muted)
        } else if (tab == 0) {
            val chosen by app.model.indicator.collectAsStateWithLifecycle()
            val chosenPure by app.model.indicatorPure.collectAsStateWithLifecycle()
            FlameGallery(s, chosen, chosenPure, { star, pure -> scope.launch { app.model.setIndicator(star, pure) } }, Modifier.weight(1f))
        } else {
            RankMap(s.level, Modifier.weight(1f))
        }
    }
}

@Composable
private fun SegButton(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Sky.Dust else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        TrackedLabel(
            label,
            color = if (selected) Sky.Zenith else Sky.Silver,
            size = 11.sp,
            spacing = 1.6.sp,
            maxLines = 1,
        )
    }
}

@Composable
private fun StarRail(accent: Color, reached: Boolean, current: Boolean, first: Boolean, last: Boolean, litAbove: Boolean, litBelow: Boolean) {
    Canvas(Modifier.width(36.dp).fillMaxHeight()) {
        val x = size.width / 2f
        val y = size.height / 2f
        val stroke = 2.dp.toPx()
        if (!first) drawLine(if (litAbove) accent.copy(alpha = 0.85f) else Sky.Muted.copy(alpha = 0.25f), Offset(x, 0f), Offset(x, y), stroke)
        if (!last) drawLine(if (litBelow) accent.copy(alpha = 0.85f) else Sky.Muted.copy(alpha = 0.25f), Offset(x, y), Offset(x, size.height), stroke)
        val r = (if (current) 10.dp else 7.dp).toPx()
        if (current) drawCircle(Sky.Fire.copy(alpha = 0.35f), r * 2f, Offset(x, y))
        drawCircle(if (reached) accent else Sky.Muted.copy(alpha = 0.45f), r, Offset(x, y))
        if (current) drawCircle(Sky.Bright, 3.5.dp.toPx(), Offset(x, y))
    }
}

private class RankNode(
    val title: String,
    val tier: Tier,
    val startLevel: Int,
    val endLevel: Int?,
    val color: Color,
)

private val IMMORTAL_COLORS = listOf(
    Color(0xFFFF6E9C), Color(0xFFE040FB), Color(0xFF7C8CFF), Color(0xFF40C4FF), Color(0xFF69F0AE), Color(0xFFFFD740),
)

private fun rankNodes(level: LevelInfo): List<RankNode> {
    val nodes = ArrayList<RankNode>()
    val tiers = Tier.values().filter { it != Tier.IMMORTAL }
    for ((i, t) in tiers.withIndex()) {
        val end = (if (i + 1 < tiers.size) tiers[i + 1].firstLevel else Tier.IMMORTAL.firstLevel) - 1
        nodes.add(RankNode(t.title, t, t.firstLevel, end, tierColor(t)))
    }
    val shown = maxOf(3, level.immortalRank + 2)
    for (r in 1..shown) {
        val start = LevelCurve.IMMORTAL_START + (r - 1) * LevelCurve.LEVELS_PER_IMMORTAL_RANK
        nodes.add(
            RankNode(
                "Immortal " + LevelCurve.roman(r), Tier.IMMORTAL, start,
                start + LevelCurve.LEVELS_PER_IMMORTAL_RANK - 1,
                IMMORTAL_COLORS[(r - 1) % IMMORTAL_COLORS.size],
            ),
        )
    }
    return nodes.reversed()
}

@Composable
private fun RankMap(level: LevelInfo, modifier: Modifier) {
    val nodes = rankNodes(level)
    val curIndex = nodes.indexOfFirst { n -> level.level >= n.startLevel && (n.endLevel == null || level.level <= n.endLevel) }
    val state = rememberLazyListState()
    LaunchedEffect(Unit) { state.scrollToItem((curIndex - 1).coerceAtLeast(0)) }
    LazyColumn(state = state, modifier = modifier, contentPadding = PaddingValues(bottom = 88.dp)) {
        item {
            TrackedLabel("The road of ranks", color = Sky.Muted, modifier = Modifier.padding(bottom = 12.dp))
        }
        items(nodes.size) { i ->
            RankRow(nodes[i], level, current = i == curIndex, first = i == 0, last = i == nodes.size - 1, aboveReached = i - 1 >= 0 && level.level >= nodes[i - 1].startLevel, isNext = i == curIndex - 1)
            SkyHair(Modifier.padding(vertical = 8.dp))
        }
    }
}

@Composable
private fun RankRow(n: RankNode, level: LevelInfo, current: Boolean, first: Boolean, last: Boolean, aboveReached: Boolean, isNext: Boolean) {
    val reached = level.level >= n.startLevel
    val accent = n.color
    val emblemInfo = LevelCurve.infoFor(LevelCurve.xpToReach(n.startLevel))
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        StarRail(accent, reached, current, first, last, litAbove = aboveReached, litBelow = reached)
        Row(
            Modifier
                .weight(1f)
                .padding(start = 10.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.alpha(if (reached) 1f else 0.45f)) { TierEmblem(emblemInfo, emblemSize = 62.dp) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TrackedLabel(
                        if (n.endLevel == null) "Lv ${n.startLevel}+" else "Lv ${n.startLevel}-${n.endLevel}",
                        color = if (reached) accent else Sky.Muted,
                        size = 10.sp,
                        maxLines = 1,
                    )
                    if (current) TrackedLabel("Here", color = Sky.Dust, size = 10.sp, maxLines = 1)
                }
                Text(
                    n.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (reached) Sky.Bright else Sky.Muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                val need = LevelCurve.xpToReach(n.startLevel)
                SkyBody(
                    if (n.tier == Tier.IMMORTAL) "From ${Fmt.n(need)} XP. A new rank every ${LevelCurve.LEVELS_PER_IMMORTAL_RANK} levels."
                    else "From ${Fmt.n(need)} XP. A new gem every 5 levels.",
                    maxLines = 3,
                )
                when {
                    current -> {
                        SkyBody("Level ${level.level}  |  ${Fmt.n(level.xpIntoLevel)} / ${Fmt.n(level.xpForLevel)} XP", maxLines = 2)
                        HairBar(level.fractionIntoLevel, color = accent)
                    }
                    reached -> TrackedLabel("Reached", color = accent, size = 10.sp)
                    else -> {
                        val toGo = need - level.totalXp
                        SkyBody((if (isNext) "Next: " else "") + "${Fmt.n(toGo)} XP to go", maxLines = 2)
                    }
                }
            }
        }
    }
}