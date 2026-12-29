package com.ashstride.app.ui.settings

import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.ashstride.app.AshstrideApp
import com.ashstride.app.R
import com.ashstride.app.data.WallpaperPlace
import com.ashstride.app.ui.components.AshButton
import com.ashstride.app.ui.components.AshDialog
import com.ashstride.app.ui.components.AshGhostButton
import com.ashstride.app.ui.components.DialogButton
import com.ashstride.app.ui.components.RingShaders
import com.ashstride.app.ui.components.SerifNumber
import com.ashstride.app.ui.components.SkyBody
import com.ashstride.app.ui.components.drawNight
import com.ashstride.app.ui.components.rememberShaderTime
import com.ashstride.app.ui.components.rememberStarShader
import com.ashstride.app.ui.theme.Ui
import com.ashstride.app.ui.widget.drawWallpaper
import com.ashstride.app.wallpaper.StarWallpaper
import com.ashstride.app.widget.SkyNow
import java.util.Date
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** The widgets there are, as Settings tells of them. */
enum class HomeWidget(val title: String, val line: String, @DrawableRes val picture: Int) {
    STAR("Star widget", "Only your star. It stirs now and then.", R.drawable.widget_star_preview),
    DAYS("Your days widget", "One light for each day, from two weeks to a year.", R.drawable.widget_heat_preview),
    STEPS("Steps and star widget", "Today's steps, the goal ring and your streak.", R.drawable.widget_preview),
}

/**
 * How to put a widget where it is wanted. An app may ask the home screen to add one, but not where: it then lands in the first free
 * spot of any page. Dragging it there by hand is the only way to choose the place, so that is what this explains.
 */
@Composable
internal fun WidgetDialog(w: HomeWidget, onClose: () -> Unit) {
    val context = LocalContext.current
    AshDialog(
        onDismissRequest = onClose,
        title = w.title,
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Image(painterResource(w.picture), null, Modifier.fillMaxWidth().height(130.dp).padding(bottom = 6.dp))
                SkyBody("1.  Press and hold an empty spot on your home screen.", color = Ui.Text)
                SkyBody("2.  Tap Widgets and find Astride.", color = Ui.Text)
                SkyBody("3.  Hold this widget and drag it to the place you want.", color = Ui.Text)
            }
        },
        confirmButton = {
            DialogButton("Go to home screen", onClick = {
                onClose()
                try {
                    context.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (e: RuntimeException) {
                    // The way there is known to everyone.
                }
            })
        },
        dismissButton = { DialogButton("Close", onClick = onClose, quiet = true) },
    )
}

/** The live wallpaper as it will look, under a clock like that of the lock screen. The star is dragged to where nothing covers it. */
@Composable
internal fun WallpaperPage(app: AshstrideApp, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = app.model.uiPrefs
    val now by produceState<SkyNow?>(null) { value = SkyNow.read(context) }
    var place by remember { mutableFloatStateOf(WallpaperPlace.USUAL) }
    LaunchedEffect(Unit) { place = prefs.wallpaperPlaceFlow.first() }
    var high by remember { mutableFloatStateOf(1f) }
    fun keep() { scope.launch { prefs.setWallpaperPlace(place) } }
    val drag = rememberDraggableState { d -> place = (place + d / high).coerceIn(WallpaperPlace.RANGE) }
    val star = rememberStarShader(now?.facts?.flame?.star ?: 0)
    val ring = remember { RingShaders.compile() }
    val time = rememberShaderTime()
    var used by remember { mutableStateOf(false) }
    // Also when the person comes back from the phone's own page.
    LifecycleResumeEffect(Unit) { used = inUse(context); onPauseOrDispose { } }
    Box(
        Modifier.fillMaxSize().onSizeChanged { high = it.height.toFloat().coerceAtLeast(1f) }
            .draggable(drag, Orientation.Vertical, onDragStopped = { keep() })
            .semantics {
                contentDescription = "Height of the star"
                progressBarRangeInfo = ProgressBarRangeInfo(place, WallpaperPlace.RANGE)
                setProgress { v -> place = v.coerceIn(WallpaperPlace.RANGE); keep(); true }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val f = now?.facts
            if (f == null) drawNight(0f) else drawWallpaper(f, star, ring, time.value, f.fraction, place)
        }
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = Ui.ScreenPad, vertical = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.weight(1f).padding(top = 44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val clock = remember { DateFormat.getTimeFormat(context).format(Date()).substringBefore(' ') }
                SerifNumber(clock, 76.sp, textAlign = TextAlign.Center)
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                SkyBody(if (used) "Drag the star up or down. The wallpaper follows at once." else "Drag the star up or down, so that nothing covers it.", textAlign = TextAlign.Center)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (used) AshButton("Done", onClose, Modifier.weight(1f))
                    else {
                        AshGhostButton("Close", onClose, Modifier.weight(1f))
                        AshButton("Use it", {
                            scope.launch {
                                prefs.setWallpaperPlace(place)
                                if (!openWallpaper(context)) Toast.makeText(context, "Choose Astride under Wallpaper, Live wallpapers in the phone's settings", Toast.LENGTH_LONG).show()
                            }
                        }, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** True while the live wallpaper of Astride is the one that is set. */
private fun inUse(context: Context): Boolean = try {
    WallpaperManager.getInstance(context).wallpaperInfo?.packageName == context.packageName
} catch (e: RuntimeException) {
    false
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
