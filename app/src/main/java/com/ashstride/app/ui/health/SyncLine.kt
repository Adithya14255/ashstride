package com.ashstride.app.ui.health

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import com.ashstride.app.AshstrideApp
import com.ashstride.app.notify.TodayNote
import com.ashstride.app.sync.HealthPermissions
import com.ashstride.app.sync.PhoneRecorder
import com.ashstride.app.sync.SyncResult
import com.ashstride.app.ui.components.AshButton
import com.ashstride.app.ui.components.AshGhostButton
import com.ashstride.app.ui.open
import com.ashstride.app.ui.rememberSafeScope
import com.ashstride.app.ui.say
import com.ashstride.app.ui.theme.Ui
import kotlinx.coroutines.launch

/** Opens the first of [intents] this phone knows; when it knows none, says so instead of closing the app. */
internal fun openFirst(context: Context, vararg intents: Intent) {
    for (i in intents) {
        try {
            context.startActivity(i)
            return
        } catch (e: Exception) {
            // Not on this phone: the next one.
        }
    }
    say(context, "This phone does not offer that screen.", long = true)
}

private fun storePage(context: Context) = openFirst(
    context,
    Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.google.android.apps.healthdata")),
    Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=com.google.android.apps.healthdata")),
)

internal fun appInfo(context: Context) =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName))

/**
 * Lets the phone itself count the steps, for phones where nothing writes them to Health Connect: asks for the permission when it
 * is missing, starts the recorder and reads it. Call what it returns to begin; [onResult] gets how it went.
 */
@Composable
fun rememberPhoneCounting(app: AshstrideApp, onResult: (SyncResult) -> Unit): () -> Unit {
    val scope = rememberSafeScope()
    fun begin() { scope.launch { onResult(app.healthSync.useRecorder()) } }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) begin() else onResult(SyncResult.NeedsStepPermission)
    }
    return { if (app.healthSync.recorder.allowed()) begin() else ask.open(app, PhoneRecorder.PERMISSION) }
}

/**
 * Asks Health Connect whether the steps may also be read while the app is closed. Where it does not put that question any more, its own page
 * opens instead. [onResult] gets whether they may.
 */
@Composable
fun rememberReadingWhenClosed(app: AshstrideApp, onResult: (Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    val scope = rememberSafeScope()
    var asked by remember { mutableLongStateOf(0L) }
    val ask = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { got ->
        val ok = HealthPermissions.READ_BACKGROUND in got
        onResult(ok)
        if (ok) scope.launch { TodayNote.begin(app) }
        // An answer this quick was not given by a person.
        else if (SystemClock.elapsedRealtime() - asked < 600L) openFirst(context, Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS), appInfo(context))
    }
    return {
        asked = SystemClock.elapsedRealtime()
        ask.open(context, setOf(HealthPermissions.READ_BACKGROUND))
    }
}

/**
 * How fresh the step count is, in one quiet line. Opening Home reads the steps anew, and so does a tap on the line. Only when
 * something stands in the way does it say more and offer the one button that puts it right.
 */
@Composable
fun SyncLine(app: AshstrideApp, syncedAt: Long?, nowMs: Long) {
    val context = LocalContext.current
    val scope = rememberSafeScope()
    var result by remember { mutableStateOf<SyncResult?>(null) }
    var busy by remember { mutableStateOf(false) }
    var refused by remember { mutableStateOf(false) }

    fun runSync() {
        if (busy) return
        busy = true
        scope.launch {
            try { result = app.healthSync.sync() } finally { busy = false }
        }
    }
    val askPermission = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { got ->
        refused = !got.containsAll(HealthPermissions.required)
        runSync()
    }
    val countHere = rememberPhoneCounting(app) { result = it }
    LaunchedEffect(Unit) { runSync() }

    val canCount = remember { app.healthSync.recorder.supported() }
    val r = result
    val silent = r is SyncResult.Synced && r.noSource
    val trouble = when {
        r is SyncResult.NeedsPermission ->
            if (refused) "Astride needs both Steps and Distance. If no question appears, allow them in Health Connect." else "Astride may not read your steps yet."
        r is SyncResult.NeedsStepPermission -> "Astride may not count your steps. Allow Physical activity for it."
        r is SyncResult.Unavailable ->
            if (r.updateRequired) "Health Connect needs to be installed or updated before steps can be read."
            else if (canCount) "This phone has no Health Connect, but it can count your steps itself."
            else "Health Connect is not available on this phone."
        r is SyncResult.Failed -> "New steps could not be read just now. Tap here to try again."
        silent && PhoneRecorder.healthConnectCounts() -> "Your phone has started counting. Steps appear here a few minutes after you walk."
        silent && canCount -> "No app writes steps to Health Connect here, but this phone can count them itself."
        silent -> "No app on this phone writes steps to Health Connect yet."
        else -> null
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            if (busy) "Reading your steps..." else trouble ?: freshness(syncedAt, nowMs),
            style = MaterialTheme.typography.bodySmall,
            color = if (trouble != null && !busy) Ui.Gold else Ui.Text3,
            modifier = Modifier.clickable(enabled = !busy, role = Role.Button, onClickLabel = "Read the steps again", onClick = { runSync() }).padding(vertical = 4.dp),
        )
        val update = r is SyncResult.Unavailable && r.updateRequired
        when {
            r is SyncResult.NeedsPermission && refused -> AshButton("Open Health Connect", onClick = {
                openFirst(context, Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS), appInfo(context))
            })
            r is SyncResult.NeedsPermission -> AshButton("Allow access", onClick = { askPermission.open(context, HealthPermissions.all) })
            r is SyncResult.NeedsStepPermission -> AshButton("Open app info", onClick = { openFirst(context, appInfo(context)) })
            update -> AshButton("Get Health Connect", onClick = { storePage(context) })
        }
        val offer = canCount && (r is SyncResult.Unavailable || silent && !PhoneRecorder.healthConnectCounts())
        if (offer && update) AshGhostButton("Count with this phone instead", onClick = countHere)
        else if (offer) AshButton("Count my steps", onClick = countHere)
    }
}

/** "Updated 3 min ago", so that a sync that has stopped is noticed on the first screen. */
private fun freshness(at: Long?, now: Long): String {
    if (at == null) return "Not updated yet"
    val min = ((now - at) / 60_000L).coerceAtLeast(0L)
    return when {
        min < 1 -> "Updated just now"
        min < 60 -> "Updated $min min ago"
        min < 24 * 60 -> "Updated ${min / 60} h ago"
        else -> "Updated ${min / (24 * 60)} d ago"
    }
}
