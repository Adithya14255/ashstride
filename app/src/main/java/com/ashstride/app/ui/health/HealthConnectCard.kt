package com.ashstride.app.ui.health

import com.ashstride.app.domain.Words
import com.ashstride.app.ui.components.AshGhostButton
import com.ashstride.app.ui.components.AshButton
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import com.ashstride.app.AshstrideApp
import com.ashstride.app.sync.HealthPermissions
import com.ashstride.app.sync.SyncResult
import com.ashstride.app.ui.components.SectionTitle
import com.ashstride.app.ui.components.SkyBody
import com.ashstride.app.ui.components.SkyHair
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

@Composable
fun HealthConnectCard(app: AshstrideApp) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var result by remember { mutableStateOf<SyncResult?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun runSync() {
        if (busy) return
        busy = true
        scope.launch {
            result = app.healthSync.sync()
            busy = false
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract(),
    ) { runSync() }

    LaunchedEffect(Unit) { runSync() }

    Column(Modifier.fillMaxWidth().padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SkyHair()
        SectionTitle("Health Connect")
        val r = result
        SkyBody(
            when {
                busy -> "Syncing..."
                r == null -> "Checking..."
                r is SyncResult.Synced -> {
                    val t = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(r.atEpochMs))
                    "Synced at $t. Checked ${Words.count(r.daysChecked, "day")}, updated ${r.daysWritten}."
                }
                r is SyncResult.NeedsPermission -> "Allow Astride to read steps and distance so new days count."
                r is SyncResult.Unavailable ->
                    if (r.updateRequired) "Health Connect needs an update before it can be used."
                    else "Health Connect is not available on this device."
                r is SyncResult.Skipped -> "Background sync is waiting for permission."
                r is SyncResult.Failed -> "Sync failed: ${r.message}"
                else -> ""
            },
            maxLines = 4,
        )
        when (r) {
            is SyncResult.NeedsPermission ->
                AshButton("Allow access", onClick = { permissionLauncher.launch(HealthPermissions.all) })
            is SyncResult.Unavailable ->
                if (r.updateRequired) {
                    AshButton("Update Health Connect", onClick = {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.google.android.apps.healthdata")),
                        )
                    })
                }
            else -> AshGhostButton("Sync now", onClick = { runSync() }, enabled = !busy)
        }
        SkyHair()
    }
}