package com.ashstride.app.phone

import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.core.app.ActivityOptionsCompat
import androidx.test.core.app.ApplicationProvider
import com.ashstride.app.ui.components.FullScreenHost
import com.ashstride.app.ui.components.FullScreenLayer
import com.ashstride.app.ui.components.FullScreenLayers
import com.ashstride.app.ui.components.LocalFullScreenLayers
import com.ashstride.app.ui.open
import com.ashstride.app.ui.profile.CardExport
import com.ashstride.app.ui.rememberSafeScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowToast
import java.util.concurrent.atomic.AtomicInteger

/** What fails on a phone, on purpose. The app goes on each time. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestApp::class, sdk = [34], qualifiers = "w364dp-h800dp-hdpi")
@OptIn(ExperimentalTestApi::class)
class SafetyTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>(mainThread())
    private val app: TestApp = ApplicationProvider.getApplicationContext()

    @Test fun `one thing that fails does not end the page or what comes after it`() {
        lateinit var scope: CoroutineScope
        val done = AtomicInteger()
        rule.setContent { scope = rememberSafeScope(); Text("still here") }
        rule.runOnUiThread { scope.launch { error("the disk is full") }; scope.launch { delay(50); done.incrementAndGet() } }
        rule.waitUntil(5_000) { done.get() == 1 && app.failures.size == 1 }
        rule.runOnUiThread { scope.launch { done.incrementAndGet() } }
        rule.waitUntil(5_000) { done.get() == 2 }
        rule.onNodeWithText("still here").assertExists()
        assertEquals("That did not work just now.", ShadowToast.getTextOfLatestToast())
    }

    @Test fun `a page of the phone that does not exist is only said to be missing`() {
        val none = object : ActivityResultLauncher<String>() {
            override fun launch(input: String, options: ActivityOptionsCompat?) = throw android.content.ActivityNotFoundException("no files here")
            override fun unregister() = Unit
            override val contract: ActivityResultContract<String, *> get() = ActivityResultContracts.RequestPermission()
        }
        rule.runOnUiThread { none.open(app, "a file") }
        rule.waitForIdle()
        assertEquals("This phone does not offer that screen.", ShadowToast.getTextOfLatestToast())
    }

    @Test fun `a full-screen page opens from anywhere, also from inside another one that scrolls`() {
        val layers = FullScreenLayers()
        rule.setContent {
            FullScreenLayerIn(layers) { Column(androidx.compose.ui.Modifier.verticalScroll(rememberScrollState())) { FullScreenLayer({}) { Scrolling("second") } } }
        }
        rule.onNodeWithText("second").assertExists()
    }

    @Test fun `without a place for it, it gets a window of its own`() {
        rule.setContent { Column(androidx.compose.ui.Modifier.verticalScroll(rememberScrollState())) { FullScreenLayer({}) { Scrolling("alone") } } }
        rule.onNodeWithText("alone").assertExists()
    }

    @Test fun `pictures are made one at a time, and one that fails is only missing`() = runBlocking {
        val now = AtomicInteger(); val most = AtomicInteger()
        val all = List(8) { launch { CardExport.alone { most.accumulateAndGet(now.incrementAndGet(), ::maxOf); Thread.sleep(15); now.decrementAndGet() } } }
        all.drop(4).forEach { it.cancel() }
        all.forEach { it.join() }
        assertEquals(1, most.get())
        assertNull(CardExport.alone<Int> { error("no memory") })
        assertEquals(5, CardExport.alone { 5 })
    }

    @androidx.compose.runtime.Composable
    private fun FullScreenLayerIn(layers: FullScreenLayers, content: @androidx.compose.runtime.Composable () -> Unit) {
        androidx.compose.runtime.CompositionLocalProvider(LocalFullScreenLayers provides layers) { FullScreenLayer({}, content) }
        FullScreenHost(layers)
    }

    @androidx.compose.runtime.Composable
    private fun Scrolling(text: String) = Column(androidx.compose.ui.Modifier.verticalScroll(rememberScrollState())) { Text(text) }
}
