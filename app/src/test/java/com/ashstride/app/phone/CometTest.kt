package com.ashstride.app.phone

import android.app.NotificationManager
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.ashstride.app.data.NotifyPrefs
import com.ashstride.app.notify.NotificationEngine
import com.ashstride.app.ui.AppRoot
import com.ashstride.app.ui.Tab
import com.ashstride.app.ui.celebrate.Celebration
import java.time.Instant
import java.time.ZoneOffset
import java.util.TimeZone
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The way from the comet on Home to its shower. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestApp::class, sdk = [34])
class CometTest : FitTest("w364dp-h800dp-hdpi", 1f) {
    // Six in the evening wherever and whenever this runs, so there is a comet on any day of the week.
    private val home = TimeZone.getDefault()
    init { TimeZone.setDefault(TimeZone.getTimeZone("GMT%+03d:00".format(java.util.Locale.ROOT, 18 - Instant.now().atZone(ZoneOffset.UTC).hour))) }
    @After fun back() = TimeZone.setDefault(home)

    private fun texts() = nodes().flatMap { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } }
    private fun press(text: String) {
        val n = nodes().last { n -> n.config.contains(SemanticsActions.OnClick) && (n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == text } || n.children.any { c -> c.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == text } }) }
        rule.runOnUiThread { n.config[SemanticsActions.OnClick].action!!.invoke() }
        settle(800)
    }

    @Test fun `it waits, asks before it begins, and then falls once`() {
        // The settings outlive a test, and the other one starts the comet of the same week.
        runBlocking { app.model.uiPrefs.setShowerSeen("") }
        waitFor("the comet") { app.model.comet.value != null }
        val gentle = app.model.meteor.value
        show { AppRoot(app, Tab.HOME, quiet = true) }
        assertEquals("Home must fit the screen", 0f, scrollRoom(), 0f)
        press("Start a meteor shower")
        assertTrue(texts().any { "You have one shower a week" in it })
        press("Later")
        assertEquals(gentle, app.model.meteor.value?.copy(steps = gentle?.steps ?: 0, xp = gentle?.xp ?: 0))
        press("Start a meteor shower"); press("Start now")
        waitFor("the shower") { app.model.meteor.value?.shower?.gentle == false && app.model.comet.value == null }
        waitFor("its film") { app.model.celebrations.value.any { it is Celebration.MeteorBegins && !it.shower.gentle } }
        settle(1_500)
        assertTrue("${texts()}", texts().any { "Meteor shower · 2:" in it && "10,000 steps fill half a level" in it } && texts().none { it == "Start a meteor shower" })
        assertEquals(false, runBlocking { app.model.startShower() })
        assertTrue(app.failures.toString(), app.failures.isEmpty())
    }

    @Test fun `it is announced once, and not to somebody who started it`() = runBlocking {
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
        val shadow = shadowOf(app.getSystemService(NotificationManager::class.java))
        NotifyPrefs(app).setSentMeteor("")
        NotificationEngine.meteor(app)
        val sent = NotifyPrefs(app).sentMeteor()!!
        assertTrue(sent, sent.startsWith("comet:") || sent.startsWith("gentle:"))
        app.getSystemService(NotificationManager::class.java).cancelAll()
        NotificationEngine.meteor(app)
        assertEquals(0, shadow.size())
        assertTrue(app.model.startShower())
        NotificationEngine.meteor(app)
        assertEquals(0, shadow.size())
    }
}
