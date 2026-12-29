package com.ashstride.app.ui.components

import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.ashstride.app.ui.theme.Ui

/**
 * The pages that cover the whole screen, bars included. They are drawn by AppRoot in the window of the app itself. A Dialog
 * will not do for this: it makes itself as tall as the display, is then placed below the clock, and loses its lower edge
 * (with the button on it) behind the navigation bar.
 */
class FullScreenLayers {
    internal class Layer(val onBack: State<() -> Unit>, val content: State<@Composable () -> Unit>) {
        var full by mutableStateOf(false)
    }

    internal val open = mutableStateListOf<Layer>()
    val any: Boolean get() = open.isNotEmpty()

    /** One of them hides everything below, so that need not be drawn. */
    val hiding: Boolean get() = open.any { it.full }
}

val LocalFullScreenLayers = staticCompositionLocalOf<FullScreenLayers?> { null }

/** Shows [content] over everything for as long as this is in the composition. */
@Composable
fun FullScreenLayer(onBack: () -> Unit, content: @Composable () -> Unit) {
    val layers = LocalFullScreenLayers.current
    if (layers == null) {
        // Never drawn where it was asked for: inside a page that scrolls there is no whole screen to fill, and the app would close.
        Dialog(onBack, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) { content() }
        return
    }
    val back = rememberUpdatedState(onBack)
    val body = rememberUpdatedState(content)
    DisposableEffect(layers) {
        val layer = FullScreenLayers.Layer(back, body)
        layers.open.add(layer)
        onDispose { layers.open.remove(layer) }
    }
}

/** Where the open layers are drawn, the last one on top. A page in a layer may open another one: it then lies over it, not inside it. */
@Composable
fun FullScreenHost(layers: FullScreenLayers) {
    for (layer in layers.open) {
        key(layer) {
            val still = rememberReduceMotion()
            val shown = remember { Animatable(if (still) 1f else 0f) }
            LaunchedEffect(Unit) { shown.animateTo(1f, tween(220)); layer.full = true }
            BackHandler { layer.onBack.value() }
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = shown.value }) {
                CompositionLocalProvider(LocalFullScreenLayers provides layers, LocalContentColor provides Ui.Text) { layer.content.value() }
            }
        }
    }
}
