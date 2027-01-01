package com.ashstride.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashstride.app.AshstrideApp
import com.ashstride.app.notify.TodayNote
import com.ashstride.app.ui.badges.BadgesScreen
import com.ashstride.app.ui.celebrate.CelebrationOverlay
import com.ashstride.app.ui.components.AshDialog
import com.ashstride.app.ui.components.DialogButton
import com.ashstride.app.ui.components.FullScreenHost
import com.ashstride.app.ui.components.FullScreenLayer
import com.ashstride.app.ui.components.FullScreenLayers
import com.ashstride.app.ui.components.GoalDialog
import com.ashstride.app.ui.components.LocalFullScreenLayers
import com.ashstride.app.ui.components.MeteorSky
import com.ashstride.app.ui.components.NavGlyph
import com.ashstride.app.ui.components.SkyBody
import com.ashstride.app.ui.components.StarfieldBackground
import com.ashstride.app.ui.guide.GuideDoor
import com.ashstride.app.ui.guide.GuidePage
import com.ashstride.app.ui.guide.GuideScreen
import com.ashstride.app.ui.guide.GuideTopic
import com.ashstride.app.ui.guide.LocalGuide
import com.ashstride.app.ui.health.rememberReadingWhenClosed
import com.ashstride.app.ui.home.HomeScreen
import com.ashstride.app.ui.journey.JourneyScreen
import com.ashstride.app.ui.journey.OpenPlace
import com.ashstride.app.ui.journey.PlaceScene
import com.ashstride.app.ui.open
import com.ashstride.app.ui.profile.CardsScreen
import com.ashstride.app.ui.profile.ProfileScreen
import com.ashstride.app.ui.rememberSafeScope
import com.ashstride.app.ui.settings.SettingsScreen
import com.ashstride.app.ui.shrine.GoalsPage
import com.ashstride.app.ui.shrine.HonorPage
import com.ashstride.app.ui.shrine.MendersPage
import com.ashstride.app.ui.shrine.ShrineScreen
import com.ashstride.app.ui.shrine.VigilsPage
import com.ashstride.app.ui.stats.StatsScreen
import com.ashstride.app.ui.streak.StreakScreen
import com.ashstride.app.ui.theme.Sky
import com.ashstride.app.ui.theme.Ui
import com.ashstride.app.ui.tiers.TierMapScreen
import com.ashstride.app.ui.welcome.WelcomeScreen
import com.ashstride.app.ui.world.WorldScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Tab(val label: String, val glyph: NavGlyph) {
    HOME("Home", NavGlyph.HOME),
    STREAK("Streak", NavGlyph.STREAK),
    SHRINE("Observatory", NavGlyph.SHRINE),
    JOURNEY("Journey", NavGlyph.JOURNEY),
    PROFILE("Profile", NavGlyph.PROFILE),
}

/** The pages scroll the whole height of the screen; this keeps what slides up behind the clock from being read through it. */
@Composable
private fun StatusBarShade() {
    val bar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    if (bar > 0.dp) {
        Canvas(Modifier.fillMaxWidth().height(bar + 16.dp)) {
            val solid = bar.toPx() / size.height
            drawRect(Brush.verticalGradient(0f to Sky.Zenith, solid * 0.8f to Sky.Zenith.copy(alpha = 0.94f), 1f to Sky.Zenith.copy(alpha = 0f)))
        }
    }
}

/** Pages opened from one of the tabs. NONE means the tab itself is showing. */
enum class SubScreen { NONE, STATS, BADGES, SETTINGS, TIERS, CARDS, MENDERS, HONOR, GOALS, VIGILS, WORLD, GUIDE }

@Composable
fun AppRoot(app: AshstrideApp, initialTab: Tab = Tab.HOME, initialSub: SubScreen = SubScreen.NONE, quiet: Boolean = false) {
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    var sub by rememberSaveable { mutableStateOf(initialSub) }
    var tierTab by rememberSaveable { mutableStateOf(0) }
    val openTierMap: (Int) -> Unit = { which -> tierTab = which; sub = SubScreen.TIERS }
    var showGoal by remember { mutableStateOf(false) }
    val goal by app.model.goal.collectAsStateWithLifecycle()
    val celebrations by app.model.celebrations.collectAsStateWithLifecycle()
    val meteor by app.model.meteor.collectAsStateWithLifecycle()
    val scope = rememberSafeScope()
    // Null until it is read: nothing may be celebrated before it is known that the introduction is over.
    val met by app.model.welcomed.collectAsStateWithLifecycle()
    val welcomed = met != false
    // A star of the guide opens over whatever page asked for it.
    var topic by rememberSaveable { mutableStateOf<GuideTopic?>(null) }
    val guideRead by app.model.guideRead.collectAsStateWithLifecycle()
    var place by remember { mutableStateOf<OpenPlace?>(null) }
    var celebrated by remember { mutableIntStateOf(0) }
    val openGoal = { showGoal = true }
    val go: (Tab) -> Unit = { t -> tab = t; sub = SubScreen.NONE }

    BackHandler(enabled = sub != SubScreen.NONE) { sub = SubScreen.NONE }

    // [quiet]: the opening is still on, so a celebration waits until it can be seen.
    val head = if (quiet || met != true) null else celebrations.firstOrNull()
    val layers = remember { FullScreenLayers() }
    val door = GuideDoor(guideRead) { topic = it }
    val covered = layers.any || place != null || head != null || !welcomed

    // What a full-screen page hides is not drawn: the page then has the phone to itself.
    val seen = Modifier.drawWithContent { if (!layers.hiding && welcomed) drawContent() }
    Box(Modifier.fillMaxSize()) {
        StarfieldBackground(Modifier.fillMaxSize().then(seen))
        meteor?.let { MeteorSky(Modifier.fillMaxSize().then(seen), it.shower.gentle) }
        CompositionLocalProvider(LocalFullScreenLayers provides layers, LocalGuide provides door) {
            Scaffold(
                // Screen readers must not read the page that is hidden under a full-screen one.
                modifier = if (covered) seen.clearAndSetSemantics { } else seen,
                containerColor = Color.Transparent,
                // A clear container has no matching text colour, so without this every plain Text would be black.
                contentColor = Ui.Text,
                bottomBar = { BottomBar(selected = tab, onSelect = go) },
            ) { inner ->
                when (sub) {
                    SubScreen.STATS -> StatsScreen(app, inner) { sub = SubScreen.NONE }
                    SubScreen.BADGES -> BadgesScreen(app, inner) { sub = SubScreen.NONE }
                    SubScreen.SETTINGS -> SettingsScreen(app, inner) { sub = SubScreen.NONE }
                    SubScreen.TIERS -> TierMapScreen(app, inner, tierTab) { sub = SubScreen.NONE }
                    SubScreen.CARDS -> CardsScreen(app, inner) { sub = SubScreen.NONE }
                    SubScreen.MENDERS -> MendersPage(app, inner) { sub = SubScreen.NONE }
                    SubScreen.HONOR -> HonorPage(app, inner) { sub = SubScreen.NONE }
                    SubScreen.GOALS -> GoalsPage(app, inner) { sub = SubScreen.NONE }
                    SubScreen.VIGILS -> VigilsPage(app, inner) { sub = SubScreen.NONE }
                    SubScreen.WORLD -> WorldScreen(app, inner) { sub = SubScreen.NONE }
                    SubScreen.GUIDE -> GuideScreen(app, inner) { sub = SubScreen.NONE }
                    SubScreen.NONE -> when (tab) {
                        Tab.HOME -> HomeScreen(app, inner, openGoal, go, openTierMap) { sub = it }
                        Tab.STREAK -> StreakScreen(app, inner)
                        Tab.SHRINE -> ShrineScreen(app, inner) { sub = it }
                        Tab.JOURNEY -> JourneyScreen(app, inner) { place = it }
                        Tab.PROFILE -> ProfileScreen(app, inner) { sub = it }
                    }
                }
            }
            topic?.let { t -> FullScreenLayer({ topic = null }) { GuidePage(app, t, { topic = it }) { topic = null } } }
        }
        StatusBarShade()
        place?.let { PlaceScene(it) { place = null } }
        CompositionLocalProvider(LocalGuide provides door) { FullScreenHost(layers) }
        // Before anything else, once: what all of this is about.
        if (!welcomed) WelcomeScreen(app) { scope.launch { app.model.uiPrefs.setWelcomed() } }
        if (head != null) {
            // A number of its own for each one, so two alike in a row still both start from the beginning.
            key(celebrated) { CelebrationOverlay(head) { celebrated += 1; app.model.dismissCelebration() } }
        }
    }

    val calm = !quiet && met == true && !covered && !showGoal
    AskForNotes(app, ready = calm)
    AskForReading(app, ready = calm)

    if (showGoal) {
        GoalDialog(
            current = goal,
            onPick = { g -> scope.launch { app.model.setGoal(g) } },
            onDismiss = { showGoal = false },
        )
    }
}

/**
 * Today's steps stay in the notifications, which Android only allows after a question of its own. It is put once, when nothing else is on
 * the screen; later the switch in Settings asks again.
 */
@Composable
private fun AskForNotes(app: AshstrideApp, ready: Boolean) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val scope = rememberSafeScope()
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) scope.launch { TodayNote.begin(app) } }
    LaunchedEffect(ready) {
        if (!ready || app.model.uiPrefs.askedNotes()) return@LaunchedEffect
        delay(1_500)
        app.model.uiPrefs.setAskedNotes()
        if (ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) ask.open(app, Manifest.permission.POST_NOTIFICATIONS)
    }
}

/**
 * The steps in the notifications, on the widgets and on the wallpaper stay as they were while the app is closed, unless Health Connect lets it
 * read then as well. This is said once, on a later visit than the question about notifications; the page of the notification offers it again.
 */
@Composable
private fun AskForReading(app: AshstrideApp, ready: Boolean) {
    val scope = rememberSafeScope()
    var show by remember { mutableStateOf(false) }
    val prefs = app.model.uiPrefs
    // Known from the start: a question that is answered during this visit is not followed by the next one.
    var may by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { may = (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || prefs.askedNotes()) && !prefs.askedReading() }
    LaunchedEffect(ready, may) {
        if (!ready || !may) return@LaunchedEffect
        delay(1_500)
        if (app.healthSync.readsWhenClosed() == false) show = true
    }
    val ask = rememberReadingWhenClosed(app) { }
    fun done() {
        show = false
        may = false
        scope.launch { prefs.setAskedReading() }
    }
    if (show) AshDialog(
        onDismissRequest = ::done,
        title = "Steps up to date, always",
        text = { SkyBody("Astride may only read your steps while it is open. Allow it in the background, and your notification, widgets and wallpaper follow every step by themselves.") },
        confirmButton = { DialogButton("Allow", onClick = { done(); ask() }) },
        dismissButton = { DialogButton("Not now", onClick = ::done, quiet = true) },
    )
}
