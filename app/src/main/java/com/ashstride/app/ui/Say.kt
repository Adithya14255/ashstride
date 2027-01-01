package com.ashstride.app.ui

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import com.ashstride.app.AshstrideApp
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob

/** Shows a short message over the app. Android closes an app that does so from the wrong thread, so it always happens on the right one. */
fun say(context: Context, text: String, long: Boolean = false) {
    val app = context.applicationContext
    Handler(Looper.getMainLooper()).post { Toast.makeText(app, text, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show() }
}

/** Opens a page of the phone (a question, a place for a file). A phone that has no such page gets a message; by itself Android would close the app. */
fun <T> ActivityResultLauncher<T>.open(context: Context, what: T) {
    try {
        launch(what)
    } catch (e: RuntimeException) {
        say(context, "This phone does not offer that screen.", long = true)
    }
}

/**
 * Where a page starts what a tap asks for. It ends with the page, and when one thing fails (a full disk, a broken file) the person is told
 * so and everything else goes on; in Compose's own scope one failure closes the app.
 */
@Composable
fun rememberSafeScope(): CoroutineScope {
    val app = LocalContext.current.applicationContext
    val page = rememberCoroutineScope()
    return remember(page) {
        CoroutineScope(page.coroutineContext + SupervisorJob(page.coroutineContext[Job]) + CoroutineExceptionHandler { _, e ->
            (app as? AshstrideApp)?.failed(e)
            say(app, "That did not work just now.")
        })
    }
}
