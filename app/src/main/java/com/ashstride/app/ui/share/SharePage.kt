package com.ashstride.app.ui.share

import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.ashstride.app.ui.components.AshButton
import com.ashstride.app.ui.components.BackHeader
import com.ashstride.app.ui.components.Choice
import com.ashstride.app.ui.components.DialogButton
import com.ashstride.app.ui.components.SmallLabel
import com.ashstride.app.ui.components.StarfieldBackground
import com.ashstride.app.ui.components.rememberReduceMotion
import com.ashstride.app.ui.profile.CardExport
import com.ashstride.app.ui.rememberSafeScope
import com.ashstride.app.ui.say
import com.ashstride.app.ui.theme.Sky
import com.ashstride.app.ui.theme.Ui
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val VIDEO = 1

/** As wide as the preview is on most phones. */
private const val PREVIEW_WIDTH = 1080

/** How long the end of the video stays before it begins again. */
private const val REST = 1.2f

/** A month or a year as a picture or a video for a story: how it will look, and two buttons. */
@Composable
fun SharePage(reel: Reel, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberSafeScope()
    var kind by rememberSaveable { mutableIntStateOf(0) }
    // What has been made of it already, so that saving and then sharing makes it only once.
    val made = remember(reel) { mutableStateMapOf<Int, Uri>() }
    var work by remember { mutableStateOf<Job?>(null) }
    val done = remember { mutableFloatStateOf(0f) }
    val busy = work != null

    fun make(then: (Uri) -> Unit) {
        val what = kind
        done.floatValue = 0f
        val job = scope.launch {
            val here = coroutineContext
            val uri = CardExport.alone {
                made[what]?.takeIf { Photos.there(context, it) }
                    ?: if (what == VIDEO) ReelMaker.saveFilm(context, reel) { here.ensureActive(); done.floatValue = it } else ReelMaker.savePicture(context, reel)
            }
            ensureActive()
            if (uri == null) say(context, if (what == VIDEO) "The video could not be made" else "The picture could not be saved")
            else { made[what] = uri; then(uri) }
        }
        work = job
        // Also right when it has ended already, or was stopped before it began: the buttons always come back.
        job.invokeOnCompletion { work = null }
    }

    if (busy) Awake()
    Box(Modifier.fillMaxSize().background(Sky.Zenith)) {
        StarfieldBackground(Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BackHeader(reel.title, onBack)
            Choice(listOf("Static image", "Cinematic video"), kind, onSelect = { if (!busy) kind = it })
            Box(
                Modifier.weight(1f).aspectRatio(MonthCard.W / MonthCard.H.toFloat(), matchHeightConstraintsFirst = true).clip(RoundedCornerShape(Ui.Radius)).background(Ui.CardLo)
                    .semantics { contentDescription = reel.about },
            ) {
                Preview(reel, video = kind == VIDEO, making = if (busy && kind == VIDEO) ({ done.floatValue }) else null)
            }
            SmallLabel(if (kind == VIDEO) "${Math.round(reel.seconds)} seconds, no sound" else "Full screen, highest quality")
            AshButton(
                when {
                    !busy -> "Share"
                    kind == VIDEO -> "Making it: ${(done.floatValue * 100).toInt()}%"
                    else -> "Making it..."
                },
                onClick = { make { Photos.share(context, it, if (kind == VIDEO) Photos.VIDEO else Photos.PICTURE) } },
                enabled = !busy, modifier = Modifier.fillMaxWidth(),
            )
            Box(Modifier.padding(bottom = 6.dp)) {
                if (busy && kind == VIDEO) DialogButton("Stop", { work?.cancel() })
                else DialogButton("Save to photos", { make { say(context, if (kind == VIDEO) "Saved in Movies, Astride" else "Saved in Pictures, Astride") } }, enabled = !busy)
            }
        }
    }
}

/** The picture as it will be, or the video, over and over. While it is being made it shows the place that has been reached. */
@Composable
private fun Preview(reel: Reel, video: Boolean, making: (() -> Float)?) {
    val context = LocalContext.current
    val painter by produceState<Painter?>(null, reel) { value = withContext(Dispatchers.Default) { reel.painter(context, PREVIEW_WIDTH, chip = true, grain = false) } }
    val paint = painter
    if (paint == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { SmallLabel("Getting it ready...") }
        return
    }
    val still = rememberReduceMotion()
    val time = remember(video) { mutableFloatStateOf(0f) }
    val plays = video && !still && making == null
    LaunchedEffect(plays) {
        if (!plays) return@LaunchedEffect
        var last = -1L
        while (true) withFrameNanos { now ->
            if (last >= 0L) time.floatValue = (time.floatValue + (now - last) / 1e9f).let { if (it > reel.seconds + REST) 0f else it }
            last = now
        }
    }
    Canvas(Modifier.fillMaxSize()) {
        val t = when {
            !video || still && making == null -> reel.seconds
            // In steps: the chip is needed for the video itself.
            making != null -> (making() * reel.seconds * 2f).toInt() / 2f
            else -> time.floatValue.coerceAtMost(reel.seconds)
        }
        paint(t, !video)
    }
}

/** Keeps the screen on: with the phone asleep the video would stand still. */
@Composable
private fun Awake() {
    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}
