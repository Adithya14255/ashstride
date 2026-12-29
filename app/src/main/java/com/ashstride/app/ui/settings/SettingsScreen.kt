package com.ashstride.app.ui.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashstride.app.AshstrideApp
import com.ashstride.app.data.BackupRepository
import com.ashstride.app.data.NotifyPrefs
import com.ashstride.app.domain.BackupCodec
import com.ashstride.app.domain.BackupData
import com.ashstride.app.domain.CsvResult
import com.ashstride.app.domain.MeteorRules
import com.ashstride.app.domain.NotificationRules
import com.ashstride.app.domain.NotifySettings
import com.ashstride.app.notify.NotificationEngine
import com.ashstride.app.notify.TodayNote
import com.ashstride.app.sync.PhoneCare
import com.ashstride.app.sync.SourceLabels
import com.ashstride.app.sync.SourceRules
import com.ashstride.app.sync.StepSource
import com.ashstride.app.sync.SyncPrefs
import com.ashstride.app.sync.SyncResult
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.components.AshButton
import com.ashstride.app.ui.components.AshDialog
import com.ashstride.app.ui.components.AshGhostButton
import com.ashstride.app.ui.components.AstrideName
import com.ashstride.app.ui.components.BackHeader
import com.ashstride.app.ui.components.DialogButton
import com.ashstride.app.ui.components.FullScreenLayer
import com.ashstride.app.ui.components.LinkRow
import com.ashstride.app.ui.components.Page
import com.ashstride.app.ui.components.Section
import com.ashstride.app.ui.components.SkyBody
import com.ashstride.app.ui.health.rememberPhoneCounting
import com.ashstride.app.ui.open
import com.ashstride.app.ui.rememberSafeScope
import com.ashstride.app.ui.say
import com.ashstride.app.ui.theme.Gold
import com.ashstride.app.ui.theme.Sky
import com.ashstride.app.ui.theme.Ui
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun tryStart(context: Context, intent: Intent) {
    try {
        context.startActivity(intent)
    } catch (e: Exception) {
        say(context, "This phone does not offer that screen. Open Settings > Apps > Astride by hand.", long = true)
    }
}

@Composable
fun SettingsScreen(app: AshstrideApp, contentPadding: PaddingValues, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberSafeScope()
    val goal by app.model.goal.collectAsStateWithLifecycle()
    val np = remember { NotifyPrefs(app) }
    val repo = remember { BackupRepository(app) }
    val settings by np.settingsFlow.collectAsStateWithLifecycle(initialValue = NotifySettings())
    fun save(s: NotifySettings) { scope.launch { np.save(s) } }

    var showSources by remember { mutableStateOf(false) }
    var showCare by remember { mutableStateOf(false) }
    var widget by remember { mutableStateOf<HomeWidget?>(null) }
    var placing by rememberSaveable { mutableStateOf(false) }
    var sourceList by remember { mutableStateOf<List<StepSource>>(emptyList()) }

    var notifOk by remember { mutableStateOf(NotificationEngine.canPost(context)) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notifOk = NotificationEngine.canPost(context)
        scope.launch { TodayNote.begin(app) }
    }
    fun allowNotes() {
        if (Build.VERSION.SDK_INT >= 33) permission.open(context, Manifest.permission.POST_NOTIFICATIONS)
        else tryStart(context, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
    }

    var pendingText by remember { mutableStateOf("") }
    val saveJson = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri: Uri? ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                try { context.contentResolver.openOutputStream(uri)?.use { it.write(pendingText.toByteArray()) }; true } catch (e: Exception) { false }
            }
            say(context, if (ok) "Backup saved" else "Could not save the file", long = true)
        }
    }
    val saveCsv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri: Uri? ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                try { context.contentResolver.openOutputStream(uri)?.use { it.write(pendingText.toByteArray()) }; true } catch (e: Exception) { false }
            }
            say(context, if (ok) "Steps exported" else "Could not save the file", long = true)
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
                say(context, e.message ?: "That file could not be read", long = true)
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
                AshButton("Allow notifications", onClick = ::allowNotes)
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

        Section("Outside the app", note = "Everything here follows your star and today's steps.") {
            ToggleRow("Steps in your notifications", "Always there and silent. Swipe it away and it comes back.", settings.todayEnabled && notifOk) { on ->
                if (on && !notifOk) allowNotes()
                scope.launch {
                    np.save(settings.copy(todayEnabled = on))
                    if (on) TodayNote.begin(app) else TodayNote.end(context)
                }
            }
            Column {
                LinkRow("Live wallpaper", "Your star behind your apps. Its ring fills as you walk.") { placing = true }
                for (w in HomeWidget.entries) LinkRow(w.title, w.line) { widget = w }
            }
        }

        Section("Backup and export") {
            SkyBody("Everything stays on this phone. A backup file holds your steps, XP, vigils, Menders and badges, so you can move to a new phone or recover from a bad day.")
            AshButton("Save backup file", onClick = {
                scope.launch {
                    pendingText = withContext(Dispatchers.IO) { repo.exportJson() }
                    saveJson.open(context, "ashstride-backup-" + LocalDate.now() + ".json")
                }
            }, modifier = Modifier.fillMaxWidth())
            AshGhostButton("Export steps as CSV", onClick = {
                scope.launch {
                    pendingText = withContext(Dispatchers.IO) { repo.exportCsv() }
                    saveCsv.open(context, "ashstride-steps-" + LocalDate.now() + ".csv")
                }
            }, modifier = Modifier.fillMaxWidth())
            AshGhostButton("Restore or import a file", onClick = { openFile.open(context, arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth())
            SkyBody("Restoring a backup replaces everything. Importing a CSV only adds or replaces the days it lists. Either way a safety copy is kept inside the app first.")
        }

        Section("Your steps") {
            Column {
                val syncPrefs = remember { SyncPrefs(context) }
                val chosen by syncPrefs.primarySourceFlow.collectAsStateWithLifecycle(initialValue = null)
                val auto by syncPrefs.autoSourceFlow.collectAsStateWithLifecycle(initialValue = null)
                val source = chosen ?: auto
                LinkRow("Counted by", if (source == null) "Chosen by itself as soon as there are steps" else SourceLabels.label(context, source)) {
                    scope.launch {
                        sourceList = app.healthSync.listSources()
                        showSources = true
                    }
                }
                LinkRow("Do steps or alerts come late?", if (unrestricted) "What to set on this phone" else "This phone limits Astride in the background. See what to set.") { showCare = true }
            }
            SkyBody("Astride only reads your steps, and only from one app, so no walk is ever counted twice.")
        }

        AstrideName(44.sp, Modifier.padding(top = 20.dp))
        SkyBody("Version $version. No account, no ads, no cloud.", Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
    }

    // What was changed on a page of the phone's own settings is true when the person comes back from it.
    LifecycleResumeEffect(Unit) {
        notifOk = NotificationEngine.canPost(context)
        unrestricted = pm?.isIgnoringBatteryOptimizations(context.packageName) == true
        onPauseOrDispose { }
    }

    widget?.let { WidgetDialog(it) { widget = null } }
    if (placing) FullScreenLayer({ placing = false }) { WallpaperPage(app) { placing = false } }
    if (showCare) {
        val care = remember { PhoneCare.forPhone(Build.MANUFACTURER.orEmpty(), Build.BRAND.orEmpty()) }
        AshDialog(
            onDismissRequest = { showCare = false },
            title = "Steps on time",
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SkyBody(care.intro)
                    for ((i, step) in care.steps.withIndex()) SkyBody("${i + 1}.  $step", color = Ui.Text)
                }
            },
            confirmButton = {
                DialogButton("Open app info", onClick = {
                    tryStart(context, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + context.packageName)))
                })
            },
            dismissButton = { DialogButton("Close", onClick = { showCare = false }, quiet = true) },
        )
    }

    if (showSources) {
        val prefsForPick = SyncPrefs(context)
        val current by prefsForPick.primarySourceFlow.collectAsStateWithLifecycle(initialValue = null)
        val countHere = rememberPhoneCounting(app) {
            showSources = false
            say(context, if (it is SyncResult.Synced) "This phone counts your steps from now on" else "This phone may not count your steps yet. Allow Physical activity for Astride.", long = true)
        }
        fun pick(pkg: String?) {
            showSources = false
            scope.launch {
                prefsForPick.setPrimarySource(pkg)
                app.healthSync.sync()
                say(context, "Source changed", long = true)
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
                        say(context, "Restored $n days", long = true)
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
                        say(context, "Imported $n days", long = true)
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
