package com.ashstride.app.ui.celebrate

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalWindowInfo
import com.ashstride.app.ui.components.rememberReduceMotion
import com.ashstride.app.ui.rememberSafeScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Full-screen moment for something earned or reached. Places get the arrival scene, everything else the medal scene.
 * It is drawn in the window of the app (see FullScreenLayers), so while a dialog is open it waits: the dialog would hide it.
 */
@Composable
fun CelebrationOverlay(c: Celebration, onDone: () -> Unit) {
    val window = LocalWindowInfo.current
    var begun by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        snapshotFlow { window.isWindowFocused }.first { it }
        begun = true
    }
    if (!begun) return

    val still = rememberReduceMotion()
    val shown = remember { Animatable(if (still) 1f else 0f) }
    val scope = rememberSafeScope()
    var leaving by remember { mutableStateOf(false) }
    val leave: () -> Unit = {
        if (!leaving) {
            leaving = true
            scope.launch {
                if (!still) shown.animateTo(0f, tween(180))
                onDone()
            }
        }
    }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(220)) }
    BackHandler(onBack = leave)
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = shown.value }) {
        when (c) {
            is Celebration.WaypointReached -> ArrivalScene(c, leave)
            is Celebration.LevelUp -> RankScene(c, leave)
            is Celebration.MonthLit -> MonthLitScene(c, leave)
            is Celebration.MeteorBegins -> MeteorBeginScene(c, leave)
            is Celebration.MeteorBrought -> MeteorEndScene(c, leave)
            else -> MedalScene(c, leave)
        }
    }
}
