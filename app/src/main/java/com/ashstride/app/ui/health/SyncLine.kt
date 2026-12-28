package com.ashstride.app.ui.health

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import com.ashstride.app.AshstrideApp
import com.ashstride.app.sync.HealthPermissions
import com.ashstride.app.sync.SyncResult
import com.ashstride.app.ui.components.AshButton
import com.ashstride.app.ui.theme.Ui
import kotlinx.coroutines.launch

/**
 * How fresh the step count is, in one quiet line. Opening Home reads the steps anew, and so does a tap on the line. Only when
 * something stands in the way does it say more and offer the one button that puts it right.
 */
@Composable
fun SyncLine(app: AshstrideApp, syncedAt: Long?, nowMs: Long) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var result by remember { mutableStateOf<SyncResult?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun runSync() {
        if (busy) return
        busy = true
        scope.launch {
            try { result = app.healthSync.sync() } finally { busy = false }
        }
    }
    val askPermission = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { runSync() }
    LaunchedEffect(Unit) { runSync() }

    val r = result
    val trouble = when (r) {
        is SyncResult.NeedsPermission -> "Astride may not read your steps yet."
        is SyncResult.Unavailable -> if (r.updateRequired) "Health Connect needs an update before new steps can be read." else "Health Connect is not available on this phone."
        is SyncResult.Failed -> "New steps could not be read: ${r.message}"
        else -> null
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            if (busy) "Reading your steps..." else trouble ?: freshness(syncedAt, nowMs),
            style = MaterialTheme.typography.bodySmall,
            color = if (trouble != null && !busy) Ui.Gold else Ui.Text3,
            modifier = Modifier.clickable(enabled = !busy, role = Role.Button, onClickLabel = "Read the steps again", onClick = { runSync() }).padding(vertical = 4.dp),
        )
        if (r is SyncResult.NeedsPermission) AshButton("Allow access", onClick = { askPermission.launch(HealthPermissions.all) })
        if (r is SyncResult.Unavailable && r.updateRequired) {
            AshButton("Update Health Connect", onClick = {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.google.android.apps.healthdata")))
            })
        }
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
