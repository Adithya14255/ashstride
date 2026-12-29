package com.ashstride.app.ui.tiers

import com.ashstride.app.ui.guide.GuideTopic
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashstride.app.AshstrideApp
import com.ashstride.app.domain.LevelCurve
import com.ashstride.app.domain.LevelInfo
import com.ashstride.app.domain.Tier
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.components.fadeUnderHeader
import com.ashstride.app.ui.components.BackHeader
import com.ashstride.app.ui.components.Choice
import com.ashstride.app.ui.components.HairBar
import com.ashstride.app.ui.components.SkyBody
import com.ashstride.app.ui.components.SkyHair
import com.ashstride.app.ui.components.SmallLabel
import com.ashstride.app.ui.components.TierEmblem
import com.ashstride.app.ui.components.tierColor
import com.ashstride.app.ui.theme.Sky
import com.ashstride.app.ui.theme.Ui
import kotlinx.coroutines.launch

@Composable
fun TierMapScreen(app: AshstrideApp, contentPadding: PaddingValues, initialTab: Int, onBack: () -> Unit) {
    val snap by app.model.snapshot.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(initialTab) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding)
            .padding(start = Ui.ScreenPad, end = Ui.ScreenPad, top = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BackHeader("Stars and ranks", onBack, tip = GuideTopic.LEVELS)
        Choice(listOf("Stars", "Ranks"), tab, onSelect = { tab = it })
        val s = snap
        if (s == null) {
            Text("Loading...", color = Sky.Muted)
        } else if (tab == 0) {
            val chosen by app.model.indicator.collectAsStateWithLifecycle()
            val chosenPure by app.model.indicatorPure.collectAsStateWithLifecycle()
            FlameGallery(s, chosen, chosenPure, { star, pure -> scope.launch { app.model.setIndicator(star, pure) } }, { pure -> scope.launch { app.model.wearForm(pure) } }, Modifier.weight(1f))
        } else {
            RankMap(s.level, Modifier.weight(1f))
        }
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
    Color(0xFF9FDDF7), Color(0xFFE040FB), Color(0xFF7C8CFF), Color(0xFFFF6E9C), Color(0xFF69F0AE), Color(0xFFFFD740),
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
    LazyColumn(state = state, modifier = modifier.fadeUnderHeader(state), contentPadding = PaddingValues(bottom = 88.dp)) {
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
                    SmallLabel(
                        if (n.endLevel == null) "Level ${n.startLevel} and up" else "Level ${n.startLevel} to ${n.endLevel}",
                        color = if (reached) accent else Sky.Muted,
                        maxLines = 1,
                    )
                    if (current) SmallLabel("You are here", color = Sky.Dust, maxLines = 1)
                }
                Text(
                    n.title,
                    style = MaterialTheme.typography.titleLarge,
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
                        SkyBody("Level ${level.level} · ${Fmt.n(level.xpIntoLevel)} / ${Fmt.n(level.xpForLevel)} XP", maxLines = 2)
                        HairBar(level.fractionIntoLevel, color = accent)
                    }
                    reached -> SmallLabel("Reached", color = accent)
                    else -> {
                        val toGo = need - level.totalXp
                        SkyBody((if (isNext) "Next: " else "") + "${Fmt.n(toGo)} XP to go", maxLines = 2)
                    }
                }
            }
        }
    }
}