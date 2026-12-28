package com.ashstride.app.ui.settings

import com.ashstride.app.ui.components.LinkRow
import com.ashstride.app.widget.StarWidgetProvider
import com.ashstride.app.widget.HeatWidgetProvider
import com.ashstride.app.widget.AshWidgetProvider
import com.ashstride.app.wallpaper.StarWallpaper
import android.content.ComponentName
import android.appwidget.AppWidgetManager
import android.app.WallpaperManager
import com.ashstride.app.domain.MeteorRules
import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import com.ashstride.app.ui.components.AstrideName
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashstride.app.AshstrideApp
import com.ashstride.app.data.BackupRepository
import com.ashstride.app.data.NotifyPrefs
import com.ashstride.app.domain.BackupCodec
import com.ashstride.app.domain.BackupData
import com.ashstride.app.domain.CsvResult
import com.ashstride.app.domain.NotificationRules
import com.ashstride.app.domain.NotifySettings
import com.ashstride.app.notify.NotificationEngine
import com.ashstride.app.sync.PhoneCare
import com.ashstride.app.sync.SourceLabels
import com.ashstride.app.sync.SourceRules
import com.ashstride.app.sync.StepSource
import com.ashstride.app.sync.SyncPrefs
import com.ashstride.app.sync.SyncResult
import com.ashstride.app.sync.describe
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.components.AshButton
import com.ashstride.app.ui.components.AshDialog
import com.ashstride.app.ui.components.AshGhostButton
import com.ashstride.app.ui.components.BackHeader
import com.ashstride.app.ui.components.DialogButton
import com.ashstride.app.ui.components.Page
import com.ashstride.app.ui.components.Pill
import com.ashstride.app.ui.components.Section
import com.ashstride.app.ui.components.SkyBody
import com.ashstride.app.ui.health.rememberPhoneCounting
import com.ashstride.app.ui.theme.Gold
import com.ashstride.app.ui.theme.Sky
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun toast(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

private fun tryStart(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (e: Exception) {
        toast(context, "This phone does not offer that screen. Open Settings > Apps > Astride by hand.")
    }
}

@Composable
fun SettingsScreen(app: AshstrideApp, contentPadding: PaddingValues, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val goal by app.model.goal.collectAsStateWithLifecycle()
    val np = remember { NotifyPrefs(app) }
    val repo = remember { BackupRepository(app) }
    val settings by np.settingsFlow.collectAsStateWithLifecycle(initialValue = NotifySettings())
    fun save(s: NotifySettings) { scope.launch { np.save(s) } }

    var showSources by remember { mutableStateOf(false) }
    var sourceList by remember { mutableStateOf<List<StepSource>>(emptyList()) }

    var notifOk by remember { mutableStateOf(NotificationEngine.canPost(context)) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notifOk = NotificationEngine.canPost(context) }

    var pendingText by remember { mutableStateOf("") }
    val saveJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                try { context.contentResolver.openOutputStream(uri)?.use { it.write(pendingText.toByteArray()) }; true } catch (e: Exception) { false }
            }
            toast(context, if (ok) "Backup saved" else "Could not save the file")
        }
    }
    val saveCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                try { context.contentResolver.openOutputStream(uri)?.use { it.write(pendingText.toByteArray()) }; true } catch (e: Exception) { false }
            }
            toast(context, if (ok) "Steps exported" else "Could not save the file")
        }
    }
    var restoreJson by remember { mutableStateOf<BackupData?>(null) }
    var importCsv by remember { mutableStateOf<CsvResult?>(null) }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) scope.launch {
            try {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
                }
                if (text.trimStart().startsWith("{")) restoreJson = BackupCodec.decode(text)
                else importCsv = BackupCodec.parseCsv(text, goal)
            } catch (e: Exception) {
                toast(context, e.message ?: "That file could not be read")
            }
        }
    }

    val pm = context.getSystemService(PowerManager::class.java)
    var unrestricted by remember { mutableStateOf(pm?.isIgnoringBatteryOptimizations(context.packageName) == true) }
    val version = remember {
        try { context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "" } catch (e: Exception) { "" }
    }

    Page(contentPadding) {
        BackHeader("Settings", onBack)

        Section("Alerts") {
            if (!notifOk) {
                SkyBody("Notifications are off for Astride, so no alert can appear.")
                AshButton("Allow notifications", onClick = {
                    if (Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else tryStart(context, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                })
            } else {
                AshGhostButton("Send a test alert", onClick = {
                    toast(context, if (NotificationEngine.sendTest(context)) "Test alert sent" else "Notifications are blocked")
                })
            }
            ToggleRow("Streak at risk", "One nudge while there is still time to walk.", settings.atRiskEnabled) { save(settings.copy(atRiskEnabled = it)) }
            if (settings.atRiskEnabled) TimeRow("Send by", settings.atRiskMinutes) { save(settings.copy(atRiskMinutes = it)) }
            ToggleRow("New vigils", "Monday: three new vigils to pick from.", settings.shrineEnabled) { save(settings.copy(shrineEnabled = it)) }
            if (settings.shrineEnabled) TimeRow("Send after", settings.shrineMinutes) { save(settings.copy(shrineMinutes = it)) }
            ToggleRow("Meteor showers", "Rare. Two hours of ${MeteorRules.TIMES} times the XP.", settings.meteorsEnabled) { save(settings.copy(meteorsEnabled = it)) }
            ToggleRow("Milestones", "New streak and lifetime-step badges.", settings.milestonesEnabled) { save(settings.copy(milestonesEnabled = it)) }
            ToggleRow("Quiet hours", "No alerts between these times.", settings.quietEnabled) { save(settings.copy(quietEnabled = it)) }
            if (settings.quietEnabled) {
                TimeRow("From", settings.quietStartMinutes) { save(settings.copy(quietStartMinutes = it)) }
                TimeRow("Until", settings.quietEndMinutes) { save(settings.copy(quietEndMinutes = it)) }
                if (settings.atRiskEnabled && NotificationRules.inQuietHours(settings, settings.atRiskMinutes)) {
                    Text(
                        "The streak alert time falls inside quiet hours, so it will never fire. Move one of them.",
                        color = Gold, style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        Section("On your home screen") {
            SkyBody("Everything here follows your star and today's steps.")
            Column {
                fun pin(widget: Class<*>) {
                    val mgr = AppWidgetManager.getInstance(context)
                    val asked = try { mgr.isRequestPinAppWidgetSupported && mgr.requestPinAppWidget(ComponentName(context, widget), null, null) } catch (e: RuntimeException) { false }
                    if (!asked) toast(context, "Press and hold an empty spot on the home screen, then choose Widgets and Astride")
                }
                LinkRow("Live wallpaper", "Your star behind your apps. Its ring fills as you walk.") {
                    if (!openWallpaper(context)) toast(context, "Choose Astride under Wallpaper, Live wallpapers in the phone's settings")
                }
                LinkRow("Star widget", "Only your star. It stirs now and then.") { pin(StarWidgetProvider::class.java) }
                LinkRow("Your days widget", "One light for each day, from two weeks to a year.") { pin(HeatWidgetProvider::class.java) }
                LinkRow("Steps and star widget", "Today's steps, the goal ring and your streak.") { pin(AshWidgetProvider::class.java) }
            }
        }

        Section("Backup and export") {
            SkyBody("Everything stays on this phone. A backup file holds your steps, XP, vigils, Menders and badges, so you can move to a new phone or recover from a bad day.")
            AshButton("Save backup file", onClick = {
                scope.launch {
                    pendingText = withContext(Dispatchers.IO) { repo.exportJson() }
                    saveJson.launch("ashstride-backup-" + LocalDate.now() + ".json")
                }
            }, modifier = Modifier.fillMaxWidth())
            AshGhostButton("Export steps as CSV", onClick = {
                scope.launch {
                    pendingText = withContext(Dispatchers.IO) { repo.exportCsv() }
                    saveCsv.launch("ashstride-steps-" + LocalDate.now() + ".csv")
                }
            }, modifier = Modifier.fillMaxWidth())
            AshGhostButton("Restore or import a file", onClick = { openFile.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth())
            SkyBody("Restoring a backup replaces everything. Importing a CSV only adds or replaces the days it lists. Either way a safety copy is kept inside the app first.")
        }

        Section("Keep syncing in the background") {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill(if (unrestricted) "Unrestricted" else "Battery limits apply", if (unrestricted) Gold else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            // What the last sync did, so a silent failure is visible, plus a button that runs one and shows the real outcome.
            val resultPrefs = remember { SyncPrefs(context) }
            val lastResult by resultPrefs.lastResult.collectAsStateWithLifecycle(initialValue = null)
            val lastAt by resultPrefs.lastResultAt.collectAsStateWithLifecycle(initialValue = null)
            val syncScope = rememberCoroutineScope()
            var syncing by remember { mutableStateOf(false) }
            val whenText = lastAt?.let { java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT).format(java.util.Date(it)) }
            SkyBody(
                if (lastResult == null) "No sync has run yet." else "Last sync $whenText: $lastResult",
            )
            AshButton(
                if (syncing) "Syncing..." else "Sync now",
                enabled = !syncing,
                onClick = {
                    syncing = true
                    syncScope.launch {
                        try { app.healthSync.sync() } finally { syncing = false }
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            val care = remember { PhoneCare.forPhone(Build.MANUFACTURER.orEmpty(), Build.BRAND.orEmpty()) }
            SkyBody(care.intro)
            for ((i, s) in care.steps.withIndex()) {
                SkyBody("${i + 1}.  $s")
            }
            AshButton("Open app info", onClick = {
                tryStart(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName)))
            }, modifier = Modifier.fillMaxWidth())
            AshGhostButton("Open battery optimisation list", onClick = {
                tryStart(context, Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
                unrestricted = pm?.isIgnoringBatteryOptimizations(context.packageName) == true
            }, modifier = Modifier.fillMaxWidth())
            AshGhostButton("Check again", onClick = { unrestricted = pm?.isIgnoringBatteryOptimizations(context.packageName) == true })
        }

        Section("Where your steps come from") {
            SkyBody("Steps are read from one source only, so a phone and a watch (or two apps) recording the same walk are never added together.")
            val syncPrefs = remember { SyncPrefs(context) }
            val chosen by syncPrefs.primarySourceFlow.collectAsStateWithLifecycle(initialValue = null)
            val auto by syncPrefs.autoSourceFlow.collectAsStateWithLifecycle(initialValue = null)
            Text(
                "Source: " + when {
                    chosen != null -> SourceLabels.label(context, chosen!!)
                    auto != null -> SourceLabels.label(context, auto!!) + " (auto)"
                    else -> "Auto, picked on the next sync"
                },
                style = MaterialTheme.typography.titleMedium,
            )
            val distChoice by syncPrefs.distanceChoiceFlow.collectAsStateWithLifecycle(initialValue = null)
            val distPkg = distChoice?.split("|")?.getOrNull(2)
            SkyBody(
                "Distance: " + when {
                    chosen == SourceRules.RECORDER -> "worked out from your steps"
                    distChoice == null -> "worked out on the next sync"
                    distPkg == null || distPkg == "-" -> "estimated from your steps (no app has written distance)"
                    else -> "from " + SourceLabels.label(context, distPkg) + ", never below your steps at 0.77 m each"
                },
            )
            AshGhostButton("Choose the source", onClick = {
                scope.launch {
                    sourceList = app.healthSync.listSources()
                    showSources = true
                }
            }, modifier = Modifier.fillMaxWidth())
            SkyBody("Astride only reads. It never writes steps to Health Connect.")
        }

        AstrideName(44.sp, Modifier.padding(top = 20.dp))
        SkyBody("Version $version. No account, no ads, no cloud.", Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    }

    if (showSources) {
        val prefsForPick = SyncPrefs(context)
        val current by prefsForPick.primarySourceFlow.collectAsStateWithLifecycle(initialValue = null)
        val countHere = rememberPhoneCounting(app) {
            showSources = false
            toast(context, if (it is SyncResult.Synced) "This phone counts your steps from now on" else it.describe(background = false))
        }
        fun pick(pkg: String?) {
            showSources = false
            scope.launch {
                prefsForPick.setPrimarySource(pkg)
                app.healthSync.sync()
                toast(context, "Source changed")
            }
        }
        AshDialog(
            onDismissRequest = { showSources = false },
            title = "Step source",
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        "Only the one you choose is counted. The numbers are the steps of the last 14 days. Days already stored are read again from it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(Modifier.fillMaxWidth().clickable { pick(null) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = current == null, onClick = null)
                        Text("Auto (the source with the most steps)", modifier = Modifier.padding(start = 12.dp))
                    }
                    for (src in sourceList) {
                        Row(Modifier.fillMaxWidth().clickable { pick(src.packageName) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = current == src.packageName, onClick = null)
                            Column(Modifier.padding(start = 12.dp)) {
                                Text(SourceLabels.label(context, src.packageName))
                                Text(
                                    Fmt.n(src.steps) + " steps",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    if (app.healthSync.recorder.supported()) {
                        Row(Modifier.fillMaxWidth().clickable { if (current == SourceRules.RECORDER) showSources = false else countHere() }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = current == SourceRules.RECORDER, onClick = null)
                            Column(Modifier.padding(start = 12.dp)) {
                                Text(SourceLabels.label(context, SourceRules.RECORDER))
                                Text(
                                    "Works without Health Connect. Counts from the day you choose it.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    if (sourceList.isEmpty()) {
                        Text(
                            "No app has written steps to Health Connect in the last 14 days, or Astride may not read them yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = { DialogButton("Close", onClick = { showSources = false }, quiet = true) },
        )
    }

    val rj = restoreJson
    if (rj != null) {
        AshDialog(
            onDismissRequest = { restoreJson = null },
            title = "Replace everything?",
            text = {
                Text(
                    "This backup holds ${Fmt.n(rj.days.size)} days, ${rj.xp.size} XP events and ${rj.weeks.size} weeks of vigils. " +
                        "Restoring replaces all data on this phone. A safety copy is saved first.",
                )
            },
            confirmButton = {
                DialogButton("Restore", onClick = {
                    restoreJson = null
                    scope.launch {
                        val n = withContext(Dispatchers.IO) { repo.restore(rj) }
                        toast(context, "Restored $n days")
                    }
                })
            },
            dismissButton = { DialogButton("Cancel", onClick = { restoreJson = null }, quiet = true) },
        )
    }
    val ic = importCsv
    if (ic != null) {
        AshDialog(
            onDismissRequest = { importCsv = null },
            title = "Import steps?",
            text = {
                Text(
                    "${Fmt.n(ic.days.size)} days found" + (if (ic.skipped > 0) ", ${ic.skipped} unreadable rows skipped" else "") +
                        ". Days already stored with the same date are replaced. A safety copy is saved first.",
                )
            },
            confirmButton = {
                DialogButton("Import", enabled = ic.days.isNotEmpty(), onClick = {
                    importCsv = null
                    scope.launch {
                        val n = withContext(Dispatchers.IO) { repo.importCsv(ic) }
                        toast(context, "Imported $n days")
                    }
                })
            },
            dismissButton = { DialogButton("Cancel", onClick = { importCsv = null }, quiet = true) },
        )
    }
}

@Composable
private fun ToggleRow(title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = Sky.Silver)
            SkyBody(sub)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun TimeRow(label: String, minutes: Int, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        AshGhostButton("-30", onClick = { onChange(NotificationRules.shift(minutes, -30)) })
        Text(NotificationRules.clockText(minutes), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 12.dp))
        AshGhostButton("+30", onClick = { onChange(NotificationRules.shift(minutes, 30)) })
    }
}

/** Opens the phone's own page that shows the wallpaper and asks whether to use it. */
private fun openWallpaper(context: Context): Boolean {
    val direct = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, ComponentName(context, StarWallpaper::class.java))
    for (way in listOf(direct, Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))) try {
        context.startActivity(way)
        return true
    } catch (e: RuntimeException) {
        // This phone has no such page: try the next one.
    }
    return false
}
