package com.ashstride.app.ui

import com.ashstride.app.ui.theme.Ui
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashstride.app.AshstrideApp
import com.ashstride.app.ui.badges.BadgesScreen
import com.ashstride.app.ui.celebrate.CelebrationOverlay
import com.ashstride.app.ui.components.GoalDialog
import com.ashstride.app.ui.components.NavGlyph
import com.ashstride.app.ui.components.StarfieldBackground
import com.ashstride.app.ui.home.HomeScreen
import com.ashstride.app.ui.journey.JourneyScreen
import com.ashstride.app.ui.profile.ProfileScreen
import com.ashstride.app.ui.settings.SettingsScreen
import com.ashstride.app.ui.shrine.ShrineScreen
import com.ashstride.app.ui.tiers.TierMapScreen
import com.ashstride.app.ui.stats.StatsScreen
import com.ashstride.app.ui.streak.StreakScreen
import kotlinx.coroutines.launch

enum class Tab(val label: String, val glyph: NavGlyph) {
    HOME("Home", NavGlyph.HOME),
    STREAK("Streak", NavGlyph.STREAK),
    SHRINE("Observatory", NavGlyph.SHRINE),
    JOURNEY("Journey", NavGlyph.JOURNEY),
    PROFILE("Profile", NavGlyph.PROFILE),
}

/** Pages opened from Profile. NONE means the tab itself is showing. */
enum class SubScreen { NONE, STATS, BADGES, SETTINGS, TIERS }

@Composable
fun AppRoot(app: AshstrideApp, initialTab: Tab = Tab.HOME, initialSub: SubScreen = SubScreen.NONE) {
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    var sub by rememberSaveable { mutableStateOf(initialSub) }
    var tierTab by rememberSaveable { mutableStateOf(0) }
    val openTierMap: (Int) -> Unit = { which -> tierTab = which; sub = SubScreen.TIERS }
    var showGoal by remember { mutableStateOf(false) }
    val goal by app.model.goal.collectAsStateWithLifecycle()
    val celebrations by app.model.celebrations.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val openGoal = { showGoal = true }
    val go: (Tab) -> Unit = { t -> tab = t; sub = SubScreen.NONE }

    BackHandler(enabled = sub != SubScreen.NONE) { sub = SubScreen.NONE }

    Box(Modifier.fillMaxSize()) {
        StarfieldBackground(Modifier.fillMaxSize())
        Scaffold(
            containerColor = Color.Transparent,
            // A clear container has no matching text colour, so without this every plain Text would be black.
            contentColor = Ui.Text,
            bottomBar = { ConstellationNav(selected = tab, onSelect = go) },
        ) { inner ->
            when (sub) {
                SubScreen.STATS -> StatsScreen(app, inner, openGoal) { sub = SubScreen.NONE }
                SubScreen.BADGES -> BadgesScreen(app, inner, openGoal) { sub = SubScreen.NONE }
                SubScreen.SETTINGS -> SettingsScreen(app, inner, openGoal) { sub = SubScreen.NONE }
                SubScreen.TIERS -> TierMapScreen(app, inner, tierTab, openGoal) { sub = SubScreen.NONE }
                SubScreen.NONE -> when (tab) {
                    Tab.HOME -> HomeScreen(app, inner, openGoal, go, openTierMap)
                    Tab.STREAK -> StreakScreen(app, inner, openGoal)
                    Tab.SHRINE -> ShrineScreen(app, inner, openGoal, onOpenBadges = { sub = SubScreen.BADGES }, onOpenTierMap = openTierMap)
                    Tab.JOURNEY -> JourneyScreen(app, inner, openGoal)
                    Tab.PROFILE -> ProfileScreen(app, inner, openGoal) { sub = it }
                }
            }
        }
    }

    if (showGoal) {
        GoalDialog(
            current = goal,
            onPick = { g -> scope.launch { app.model.setGoal(g) } },
            onDismiss = { showGoal = false },
        )
    }

    val head = celebrations.firstOrNull()
    if (head != null) {
        CelebrationOverlay(head) { app.model.dismissCelebration() }
    }
}
