package com.ashstride.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashstride.app.ui.AppRoot
import com.ashstride.app.ui.LocalCurtain
import com.ashstride.app.ui.Opening
import com.ashstride.app.ui.components.rememberReduceMotion
import com.ashstride.app.ui.components.starPalette
import com.ashstride.app.ui.theme.Accent
import com.ashstride.app.ui.theme.AshstrideTheme

class MainActivity : ComponentActivity() {
    private enum class Stage { CLOSED, LIFTING, OPEN }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as AshstrideApp
        setContent {
            // The whole app takes its accent colour from the star being shown.
            val shown by app.model.flame.collectAsStateWithLifecycle()
            // Read during composition (not inside the effect), so this scope is redrawn when the star loads or changes.
            val shownStar: Int? = shown?.star
            SideEffect {
                if (shownStar == null) Accent.reset()
                else starPalette(shownStar).let { Accent.set(it.base, it.light, it.hot, it.glow, it.deep) }
            }
            AshstrideTheme {
                val still = rememberReduceMotion()
                var stage by remember { mutableStateOf(if (opened || still) Stage.OPEN else Stage.CLOSED) }
                SideEffect { opened = true }
                Box {
                    CompositionLocalProvider(LocalCurtain provides (stage == Stage.CLOSED)) {
                        // Not drawn while it cannot be seen: the opening then has the phone to itself.
                        Box(Modifier.drawWithContent { if (stage != Stage.CLOSED) drawContent() }) { AppRoot(app, quiet = stage != Stage.OPEN) }
                    }
                    if (stage != Stage.OPEN) Opening(onLift = { stage = Stage.LIFTING }, onDone = { stage = Stage.OPEN })
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val model = (application as AshstrideApp).model
        model.inForeground = true
        model.refreshToday()
        model.syncNow()
    }

    override fun onPause() {
        super.onPause()
        (application as AshstrideApp).model.inForeground = false
    }

    private companion object {
        /** The opening plays once each time the app is started, not on every return to it or turn of the phone. */
        var opened = false
    }
}
