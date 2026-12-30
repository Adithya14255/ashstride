package com.ashstride.app.ui.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashstride.app.AshstrideApp
import com.ashstride.app.data.NotifyPrefs
import com.ashstride.app.domain.NoteChoice
import com.ashstride.app.domain.NoteExtra
import com.ashstride.app.domain.NoteLook
import com.ashstride.app.domain.NoteSize
import com.ashstride.app.notify.NotificationEngine
import com.ashstride.app.notify.TodayNote
import com.ashstride.app.ui.components.AshButton
import com.ashstride.app.ui.components.BackHeader
import com.ashstride.app.ui.components.Page
import com.ashstride.app.ui.components.Section
import com.ashstride.app.ui.components.SkyBody
import com.ashstride.app.ui.health.openFirst
import com.ashstride.app.ui.health.rememberReadingWhenClosed
import com.ashstride.app.ui.open
import com.ashstride.app.ui.rememberSafeScope
import com.ashstride.app.ui.theme.Ui
import com.ashstride.app.widget.NotePictures
import com.ashstride.app.widget.SkyNow
import com.ashstride.app.widget.noteFacts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The sizes as the page tells of them; the first is no notification at all. */
private val SIZES = listOf<Triple<NoteSize?, String, String>>(
    Triple(null, "None", "No steps in your notifications."),
    Triple(NoteSize.SMALL, "Always small", "One line, also when you open it."),
    Triple(NoteSize.OPENS, "Small, opens to large", "Pull it down to see the picture."),
    Triple(NoteSize.LARGE, "Always large", "Stands open at the top. Your phone may still fold it when others are above it."),
)

private val NoteLook.title: String get() = when (this) {
    NoteLook.STAR -> "Star"
    NoteLook.HORIZON -> "Horizon"
    NoteLook.TRAIL -> "Trail"
    NoteLook.WEEK -> "Week"
    NoteLook.NUMBER -> "Number"
}

private val NoteExtra.title: String get() = when (this) {
    NoteExtra.NONE -> "Nothing"
    NoteExtra.TIME -> "Time left"
    NoteExtra.STREAK -> "Streak"
    NoteExtra.DISTANCE -> "Distance"
}

/** What the notification is like now, for the row in Settings. */
internal fun noteLine(on: Boolean, c: NoteChoice): String =
    if (!on) "None" else "${c.look.title}, ${SIZES.first { it.first == c.size }.second.lowercase()}"

/** How today's steps stand in the notifications: whether, how large, in which design and with which words. Every tap counts at once. */
@Composable
internal fun NotePage(app: AshstrideApp, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberSafeScope()
    val prefs = remember { NotifyPrefs(app) }
    var on by remember { mutableStateOf(true) }
    // Null until it is read: nothing may be chosen over a choice that is not known yet.
    var choice by remember { mutableStateOf<NoteChoice?>(null) }
    LaunchedEffect(Unit) {
        on = prefs.settings().todayEnabled
        choice = prefs.noteFlow.first()
    }
    var allowed by remember { mutableStateOf(NotificationEngine.canPost(context)) }
    var reads by remember { mutableStateOf<Boolean?>(null) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        allowed = NotificationEngine.canPost(context)
        scope.launch { TodayNote.begin(app) }
    }
    fun allow() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) ask.open(context, Manifest.permission.POST_NOTIFICATIONS)
        else openFirst(context, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
    }
    val askReading = rememberReadingWhenClosed(app) { reads = it }
    LifecycleResumeEffect(Unit) {
        allowed = NotificationEngine.canPost(context)
        scope.launch { reads = app.healthSync.readsWhenClosed() }
        onPauseOrDispose { }
    }
    /** [change] is made to the choice as it is at that moment, so that of two quick taps both count. */
    fun keep(show: Boolean, change: NoteChoice.() -> NoteChoice = { this }) {
        val c = choice?.change() ?: return
        on = show
        choice = c
        // Also when the page is left this very moment.
        scope.launch {
            withContext(NonCancellable) {
                prefs.saveNote(show, c)
                if (show) TodayNote.begin(app) else TodayNote.end(app)
            }
        }
        if (show && !allowed) allow()
    }

    Column(Modifier.fillMaxSize().background(Ui.BgBottom).safeDrawingPadding()) {
        Column(Modifier.padding(start = Ui.ScreenPad, end = Ui.ScreenPad, top = 14.dp, bottom = 12.dp)) { BackHeader("Steps notification", onClose) }
        val c = choice ?: return@Column
        val day = NotePictures.day(context).also { LocalConfiguration.current }
        val pictures = rememberNotePictures(app, c, day)
        Box(Modifier.padding(horizontal = Ui.ScreenPad)) {
            if (on) NoteCard(pictures[c.look], c, pictures.star, day)
            else SkyBody("No notification. Your widgets and the wallpaper still show your steps.", Modifier.padding(vertical = 12.dp))
        }
        Box(Modifier.weight(1f)) {
            Page(PaddingValues(0.dp)) {
                if (on && !allowed) {
                    SkyBody("Notifications are off for Astride, so it cannot appear.")
                    AshButton("Allow notifications", ::allow, Modifier.fillMaxWidth())
                }
                if (on && reads == false) {
                    SkyBody("Astride may only read your steps while it is open. Allow it in the background, and they are up to date every minute.")
                    AshButton("Allow in the background", askReading, Modifier.fillMaxWidth())
                }
                Section("Size") {
                    Column {
                        for ((size, title, line) in SIZES) {
                            val picked = if (size == null) !on else on && c.size == size
                            Row(
                                Modifier.fillMaxWidth().selectable(selected = picked, role = Role.RadioButton) { keep(size != null) { if (size == null) this else copy(size = size) } }
                                    .heightIn(min = 48.dp).padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = picked, onClick = null)
                                Column(Modifier.padding(start = 14.dp)) {
                                    Text(title, style = MaterialTheme.typography.bodyLarge, color = Ui.Text)
                                    SkyBody(line)
                                }
                            }
                        }
                    }
                }
                if (on) {
                    Section("Design") {
                        for (look in NoteLook.entries) Column(
                            Modifier.fillMaxWidth().selectable(selected = c.look == look, interactionSource = null, indication = null, role = Role.RadioButton) { keep(true) { copy(look = look) } },
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(look.title, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.bodyLarge, color = if (c.look == look) Ui.Text else Ui.Text2)
                            NoteCard(pictures[look], c, pictures.star, day, picked = c.look == look)
                        }
                    }
                    Section("Words") {
                        ToggleRow("Your goal", "Behind the steps.", c.goal) { yes -> keep(true) { copy(goal = yes) } }
                        ToggleRow("Colour of your star", "For the number and the words.", c.tinted) { yes -> keep(true) { copy(tinted = yes) } }
                        Text("Also show", style = MaterialTheme.typography.bodyLarge, color = Ui.Text)
                        Extras(c.extra) { e -> keep(true) { copy(extra = e) } }
                    }
                }
            }
        }
    }
}

private val CARD = RoundedCornerShape(24.dp)

/** The pictures of all designs, as the notification itself would show them, and the star they were made with. */
private class NoteSheet(val all: Map<NoteLook, NotePictures>, val star: Int) {
    operator fun get(look: NoteLook): NotePictures? = all[look]
}

@Composable
private fun rememberNotePictures(app: AshstrideApp, c: NoteChoice, day: Boolean): NoteSheet {
    val now by produceState<SkyNow?>(null) { value = SkyNow.read(app) }
    val pace by app.model.pace.collectAsStateWithLifecycle()
    // Neither of these two changes a picture.
    val words = c.copy(look = NoteLook.STAR, tinted = false)
    // What was there stays until the new one is ready, so nothing flickers. The chosen design comes first.
    val sheet by produceState(NoteSheet(emptyMap(), 0), now, pace, words, day) {
        val sky = now ?: return@produceState
        val facts = noteFacts(sky, words, pace)
        for (look in listOf(c.look) + (NoteLook.entries - c.look)) {
            val p = withContext(Dispatchers.Default) { NotePictures.of(app, large = words.size != NoteSize.SMALL, facts, words.copy(look = look), day) }
            value = NoteSheet(value.all + (look to p), sky.facts.flame.star)
        }
    }
    return sheet
}

/** A notification, light or dark as the phone shows it. */
@Composable
private fun NoteCard(p: NotePictures?, c: NoteChoice, star: Int, day: Boolean, picked: Boolean = false) {
    Box(
        Modifier.fillMaxWidth().clip(CARD).background(if (day) Color(0xFFF4F2F8) else Color(0xFF26222F))
            .border(if (picked) 2.dp else 1.dp, if (picked) Ui.Ember else Ui.Stroke, CARD).padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        if (p == null) Box(Modifier.heightIn(min = 44.dp)) else {
            val whole = Modifier.fillMaxWidth().aspectRatio(p.ink.width.toFloat() / p.ink.height)
            p.art?.let { Image(it.asImageBitmap(), null, whole, contentScale = ContentScale.FillBounds) }
            Image(p.ink.asImageBitmap(), null, whole, contentScale = ContentScale.FillBounds, colorFilter = ColorFilter.tint(NotePictures.ink(c, star, day)))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Extras(now: NoteExtra, onPick: (NoteExtra) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (e in NoteExtra.entries) {
            val on = e == now
            val shape = RoundedCornerShape(50)
            Box(
                Modifier.clip(shape).background(if (on) Ui.Ember.copy(alpha = 0.22f) else Color.Transparent).border(1.dp, if (on) Ui.Ember else Ui.StrokeHi, shape)
                    .selectable(selected = on, role = Role.RadioButton) { onPick(e) }.heightIn(min = 48.dp).padding(horizontal = 18.dp),
                contentAlignment = Alignment.Center,
            ) { Text(e.title, style = MaterialTheme.typography.bodyMedium, color = if (on) Ui.Text else Ui.Text2) }
        }
    }
}
