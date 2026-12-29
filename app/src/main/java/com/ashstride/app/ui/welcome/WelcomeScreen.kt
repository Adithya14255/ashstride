package com.ashstride.app.ui.welcome

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.ashstride.app.domain.MeteorRules
import com.ashstride.app.domain.XpEngine
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.celebrate.EXIT_LIFT
import com.ashstride.app.ui.components.AshButton
import com.ashstride.app.ui.components.DialogButton
import com.ashstride.app.ui.components.GOAL_CHOICES
import com.ashstride.app.ui.components.SerifNumber
import com.ashstride.app.ui.components.SkyBody
import com.ashstride.app.ui.components.SmallLabel
import com.ashstride.app.ui.components.StarfieldBackground
import com.ashstride.app.ui.components.fadeWhereMore
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.rememberSafeScope
import com.ashstride.app.ui.theme.Sky
import com.ashstride.app.ui.theme.Ui
import kotlinx.coroutines.launch

/** One page of the introduction: what it is about, in a few words. */
private class Leaf(val title: String, val text: String)

private val LEAVES = listOf(
    Leaf("Your steps light a star", "Walk, and the ring round your star fills. When it closes, you have met your goal for the day."),
    Leaf("Every day it grows", "Each goal met adds a day to your streak. The longer the streak, the mightier your star, up to a black hole after a year."),
    Leaf("Steps make you stronger", "${XpEngine.STEPS_PER_XP} steps are 1 XP. XP raises your level, and levels raise your rank, from Wanderer to Immortal."),
    Leaf("You are on a long road", "Every kilometre you walk takes you further along it, past twenty-four places, to the first star."),
    Leaf("One vigil a week", "On Monday you choose a challenge and have until Sunday. Hard ones pay shards, and three shards make a Mender."),
    Leaf("A universe of your own", "Great days leave world dust. Feed it to your world and it grows, until twelve beasts hatch in it. And once a week you can start a meteor shower: two hours of ${MeteorRules.TIMES} times the XP."),
    Leaf("How far each day?", "Choose what you can reach on most days. You can change it whenever you like."),
)

/** The introduction: what Astride is about, told in pictures that move. Shown once, and again whenever somebody asks for it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WelcomeScreen(app: AshstrideApp, onDone: () -> Unit) {
    val model = app.model
    val goal by model.goal.collectAsStateWithLifecycle()
    val pace by model.pace.collectAsStateWithLifecycle()
    val scope = rememberSafeScope()
    val pager = rememberPagerState { LEAVES.size }
    val last = LEAVES.size - 1
    fun go(page: Int) { scope.launch { pager.animateScrollToPage(page.coerceIn(0, last)) } }
    BackHandler { if (pager.currentPage > 0) go(pager.currentPage - 1) else onDone() }

    Box(Modifier.fillMaxSize().background(Sky.Zenith).clickable(remember { MutableInteractionSource() }, null) { }) {
        StarfieldBackground(Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 10.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                if (pager.currentPage < last) DialogButton("Skip", onDone)
            }
            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { i ->
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val scroll = rememberScrollState()
                    val most = maxHeight * 0.52f
                    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 24.dp), contentAlignment = Alignment.Center) {
                            val on = pager.settledPage == i
                            when (i) {
                                0 -> StepsScene(on, goal)
                                1 -> StreakScene(on)
                                2 -> RankScene(on)
                                3 -> RoadScene(on, model.story.waypoints.map { it.name }, model.story.waypoints.map { it.km })
                                4 -> VigilScene(on)
                                5 -> WorldScene(on)
                                else -> GoalChoice(goal, pace) { g -> scope.launch { model.setGoal(g) } }
                            }
                        }
                        Column(
                            Modifier.fillMaxWidth().heightIn(max = most).fadeWhereMore(scroll).verticalScroll(scroll).padding(start = 32.dp, end = 32.dp, top = 22.dp, bottom = 10.dp),
                            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SerifNumber(LEAVES[i].title, 28.sp, textAlign = TextAlign.Center, maxLines = 3)
                            SkyBody(LEAVES[i].text, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
            Thread(LEAVES.size, { pager.currentPage + pager.currentPageOffsetFraction }, Modifier.padding(top = 6.dp).semantics { contentDescription = "Page ${pager.currentPage + 1} of ${LEAVES.size}" })
            AshButton(if (pager.currentPage == last) "Begin" else "Next", { if (pager.currentPage == last) onDone() else go(pager.currentPage + 1) }, Modifier.padding(top = 14.dp, bottom = EXIT_LIFT))
        }
    }
}

/** Where you are in the introduction: stars on a thread that light up one by one. */
@Composable
private fun Thread(count: Int, at: () -> Float, modifier: Modifier) {
    Canvas(modifier.fillMaxWidth(0.52f).height(18.dp)) {
        val x = at().coerceIn(0f, count - 1f)
        val step = (size.width - 16.dp.toPx()) / (count - 1)
        fun spot(i: Float) = Offset(8.dp.toPx() + i * step, size.height / 2f)
        drawLine(Sky.Muted.copy(alpha = 0.30f), spot(0f), spot(count - 1f), 1.dp.toPx())
        drawLine(Sky.Fire.copy(alpha = 0.85f), spot(0f), spot(x), 1.5.dp.toPx())
        for (i in 0 until count) {
            val near = (1f - kotlin.math.abs(x - i)).coerceIn(0f, 1f)
            val p = spot(i.toFloat())
            if (i <= x + 0.01f) drawCircle(Sky.Fire, 2.6.dp.toPx(), p) else drawCircle(Sky.Muted.copy(alpha = 0.7f), 2.2.dp.toPx(), p)
            if (near > 0f) drawPath(sparklePath(p.x, p.y, 8.dp.toPx() * near, 2.4.dp.toPx() * near), Color.White)
        }
    }
}

@Composable
private fun GoalChoice(goal: Int, pace: Int, onPick: (Int) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically)) {
        for (row in GOAL_CHOICES.chunked(2)) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (g in row) {
                val on = g == goal
                val shape = RoundedCornerShape(Ui.RadiusSmall)
                Column(
                    Modifier.weight(1f).clip(shape).background(if (on) Ui.Ember.copy(alpha = 0.16f) else Color.Transparent)
                        .border(if (on) 1.6.dp else 1.dp, if (on) Ui.Ember else Ui.Stroke, shape)
                        .selectable(selected = on, role = Role.RadioButton) { onPick(g) }.padding(vertical = 14.dp, horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    SerifNumber(Fmt.n(g), 26.sp, textAlign = TextAlign.Center)
                    SmallLabel("about ${g / pace.coerceAtLeast(1)} min", textAlign = TextAlign.Center)
                }
            }
        }
    }
}
