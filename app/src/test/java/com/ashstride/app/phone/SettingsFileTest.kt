package com.ashstride.app.phone

import androidx.test.core.app.ApplicationProvider
import com.ashstride.app.data.UiPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The settings in their real file, written while others begin to read them. */
@RunWith(RobolectricTestRunner::class)
@Config(application = TestApp::class, sdk = [34])
class SettingsFileTest {
    private val app: TestApp = ApplicationProvider.getApplicationContext()

    @Test fun `whoever listens always hears of the newest value`() = runBlocking {
        val prefs = UiPrefs(app)
        for (n in 0 until 400) {
            val listeners = List(6) { async(Dispatchers.Default) { withTimeoutOrNull(10_000) { prefs.nameFlow.first { it == "name $n" } } } }
            val writer = async(Dispatchers.Default) { prefs.setName("name $n") }
            writer.await()
            assertTrue("round $n", listeners.awaitAll().all { it != null })
        }
    }

    @Test fun `a listener that leaves lets the others go on`() = runBlocking {
        val prefs = UiPrefs(app)
        for (n in 0 until 200) {
            val gone = async(Dispatchers.Default) { prefs.nameFlow.first { it == "never" } }
            val writer = async(Dispatchers.Default) { withTimeoutOrNull(10_000) { prefs.setName("left $n") } }
            gone.cancel()
            assertTrue("round $n", writer.await() != null)
        }
        assertEquals("left 199", withTimeoutOrNull(10_000) { prefs.nameFlow.first() })
    }
}
