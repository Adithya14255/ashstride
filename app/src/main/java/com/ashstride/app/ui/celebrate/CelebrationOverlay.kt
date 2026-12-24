package com.ashstride.app.ui.celebrate

import androidx.compose.runtime.Composable
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** Full-screen moment for something earned or reached. Places get the arrival scene, everything else the medal scene. */
@Composable
fun CelebrationOverlay(c: Celebration, onDone: () -> Unit) {
    Dialog(
        onDismissRequest = onDone,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false, decorFitsSystemWindows = false),
    ) {
        when (c) {
            is Celebration.WaypointReached -> ArrivalScene(c, onDone)
            is Celebration.LevelUp -> RankScene(c, onDone)
            else -> MedalScene(c, onDone)
        }
    }
}
