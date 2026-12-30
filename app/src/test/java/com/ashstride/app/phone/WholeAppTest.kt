package com.ashstride.app.phone

import android.provider.Settings
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.ashstride.app.MainActivity
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Starts Astride as the phone does and goes through it as a person would. Any crash on the way fails the test. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestApp::class, sdk = [34], qualifiers = "w364dp-h800dp-560dpi")
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class)
class WholeAppTest {
    /**
     * Pages get their values on the main thread, as on a phone. By default a test may hand them over on any thread, even while the page is
     * being put together, and then now and then one is lost: the introduction did not come.
     */
    @get:Rule val rule = createEmptyComposeRule(StandardTestDispatcher())
    private val app: TestApp = ApplicationProvider.getApplicationContext()

    /** The settings outlive a test, so each one starts as after a fresh installation. */
    @org.junit.Before fun fresh() = kotlinx.coroutines.runBlocking { app.model.uiPrefs.setWelcomed(false) }

    private fun settle(ms: Long = 1_500) { for (i in 0 until 5) { Thread.sleep(25); rule.waitForIdle(); rule.mainClock.advanceTimeBy(ms / 5) }; rule.waitForIdle() }

    private fun texts(): List<String> = rule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text)).fetchSemanticsNodes()
        .flatMap { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } }

    private fun sees(text: String) {
        for (i in 0 until 20) { if (texts().any { text in it }) return; settle(300) }
        throw AssertionError("\"$text\" is not on the screen, but: ${texts()}")
    }

    private fun tap(text: String) {
        sees(text)
        val n = rule.onAllNodes(hasClickAction() and hasText(text, substring = true)).fetchSemanticsNodes()
        assertTrue("\"$text\" cannot be tapped", n.isNotEmpty())
        rule.runOnUiThread { n.last().config[SemanticsActions.OnClick].action!!.invoke() }
        settle()
    }

    /** Taps away whatever is being celebrated, as the first start with a long history shows a few things. */
    private fun clearCelebrations() {
        for (i in 0 until 40) {
            settle(3_000)
            if (texts().any { it == "Continue" }) tap("Continue") else if (app.model.celebrations.value.isEmpty()) return
        }
        throw AssertionError("The celebrations do not end")
    }

    private fun start(): ActivityScenario<MainActivity> {
        app.seedFarAlong()
        rule.mainClock.autoAdvance = false
        return ActivityScenario.launch(MainActivity::class.java)
    }

    private fun walkThrough(phone: ActivityScenario<MainActivity>) {
        settle(6_000)
        // The introduction comes first, once.
        sees("Your steps light a star"); tap("Next"); sees("Every day it grows"); tap("Skip")
        clearCelebrations()
        sees("day streak")
        tap("goal 10,000"); sees("Daily goal"); tap("12,500 steps"); tap("Done")
        assertTrue(app.model.goal.value == 12_500)
        tap("Streak"); tap("Calendar"); sees("days kept"); tap("Year"); sees("Play your"); tap("Sky"); sees("stars lit")
        tap("Observatory")
        tap("Journey"); sees("Your route")
        rule.onAllNodes(isRoot()).fetchSemanticsNodes()
        for (page in listOf("Star gallery and ranks", "Badges", "Stats", "Settings")) {
            tap("Profile"); tap(page); settle()
            phone.onActivity { it.onBackPressedDispatcher.onBackPressed() }
            settle()
        }
        sees("Settings")
        tap("Home"); tap("Guide"); sees("One star for everything there is"); tap("Showers"); tap("See what a shower looks like"); sees("10,000 steps fill half a level.")
        tap("Let's walk"); sees("What happens")
        assertTrue("The shower is closed: ${texts()} ${app.model.celebrations.value}", texts().none { "10,000 steps fill half a level." in it })
        phone.onActivity { it.onBackPressedDispatcher.onBackPressed() }; settle()
        assertTrue("One back leads to the map: ${texts()}", texts().none { "What happens" in it })
        phone.onActivity { it.onBackPressedDispatcher.onBackPressed() }; settle()
        sees("day streak"); tap("Profile"); sees("Settings")
        phone.recreate(); settle(3_000)
        sees("Settings")
        tap("Home"); sees("day streak")
    }

    @Test fun `the whole app, from the opening on`() { start().use(::walkThrough) }

    @Test fun `with animations off`() {
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        start().use(::walkThrough)
    }

    /** The way from Home through the gallery to the star on Home, with a history that has earned the flawless form of its newest star. */
    @Test fun `the flawless form is put on and taken off with a tap`() {
        kotlinx.coroutines.runBlocking { app.model.uiPrefs.setWelcomed(); app.model.uiPrefs.setIndicator(-1) }
        app.seedFarAlong(days = 800)
        rule.mainClock.autoAdvance = false
        ActivityScenario.launch(MainActivity::class.java).use {
            settle(6_000)
            clearCelebrations()
            fun flawless(want: Boolean) { for (i in 0 until 40) { if (app.model.flame.value?.pure == want) return; settle(300) }; throw AssertionError("flawless is not $want") }
            flawless(false)
            rule.runOnUiThread { rule.onAllNodes(hasClickAction()).fetchSemanticsNodes().first { n -> n.config.getOrNull(SemanticsActions.OnClick)?.label == "Open the star gallery" }.config[SemanticsActions.OnClick].action!!.invoke() }
            settle(); tap("Wearing")
            tap("Flawless"); flawless(true); sees("You wear it now")
            assertTrue("still always the newest", app.model.indicator.value == -1)
            tap("Mended"); flawless(false)
        }
    }

    @Test @Config(sdk = [29]) fun `on Android 10`() { start().use(::walkThrough) }

    @Test fun `with the phone turned on its side`() {
        RuntimeEnvironment.setQualifiers("+land")
        start().use(::walkThrough)
    }

    @Test fun `an empty app on its first day`() {
        rule.mainClock.autoAdvance = false
        ActivityScenario.launch(MainActivity::class.java).use {
            settle(6_000)
            for (i in 0 until 6) tap("Next")
            sees("How far each day?"); tap("7,500"); tap("Begin")
            assertTrue(app.model.goal.value == 7_500)
            for (tab in listOf("Streak", "Observatory", "Journey", "Profile", "Home")) tap(tab)
        }
    }

    @Test fun `a phone without a step source offers to count by itself, and does`() {
        app.counter.there = true
        start().use {
            settle(6_000)
            tap("Skip")
            clearCelebrations()
            tap("Count my steps")
            assertTrue(app.counter.started > 0)
            sees("Updated just now")
        }
    }
}
