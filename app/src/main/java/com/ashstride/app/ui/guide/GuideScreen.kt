package com.ashstride.app.ui.guide

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashstride.app.AshstrideApp
import com.ashstride.app.domain.WorldRules
import com.ashstride.app.ui.components.AshGhostButton
import com.ashstride.app.ui.components.BackHeader
import com.ashstride.app.ui.components.FullScreenLayer
import com.ashstride.app.ui.components.Page
import com.ashstride.app.ui.components.SkyBody
import com.ashstride.app.ui.components.SmallLabel
import com.ashstride.app.ui.components.rememberShaderTime
import com.ashstride.app.ui.theme.Sky
import com.ashstride.app.ui.theme.Ui
import com.ashstride.app.ui.welcome.WelcomeScreen
import kotlin.math.sin

/**
 * The guide: a small map of the sky with one star for everything there is. A star that was read shines, and so does the line to the one
 * it hangs on. Nobody has to read anything; each star simply pays a little dust.
 */
@Composable
fun GuideScreen(app: AshstrideApp, contentPadding: PaddingValues, onBack: () -> Unit) {
    val read by app.model.guideRead.collectAsStateWithLifecycle()
    val door = LocalGuide.current
    var film by rememberSaveable { mutableStateOf(false) }
    val lit = read.orEmpty()
    val done = GuideTopic.entries.count { it.key in lit }
    Page(contentPadding) {
        BackHeader("Guide", onBack)
        SkyBody(
            when (done) {
                0 -> "One star for everything there is. Tap the one you wonder about. Each star you light leaves ${WorldRules.GUIDE_STAR} world dust, and the whole map ${WorldRules.GUIDE_ALL} more."
                GuideTopic.entries.size -> "Every star is lit. Come back to any of them whenever you like."
                else -> "$done of ${GuideTopic.entries.size} stars lit. Each new one leaves ${WorldRules.GUIDE_STAR} world dust, and the whole map ${WorldRules.GUIDE_ALL} more."
            },
        )
        StarMap(lit, door.open)
        AshGhostButton("Play the introduction", onClick = { film = true }, modifier = Modifier.fillMaxWidth())
    }
    if (film) FullScreenLayer({ film = false }) { WelcomeScreen(app) { film = false } }
}

@Composable
private fun StarMap(lit: Set<String>, open: (GuideTopic) -> Unit) {
    val time = rememberShaderTime(everyFrame = false)
    // Larger letters get more room between the rows.
    val tall = 560.dp + 90.dp * (LocalDensity.current.fontScale - 1f).coerceIn(0f, 1f)
    BoxWithConstraints(Modifier.fillMaxWidth().height(tall)) {
        val wide = maxWidth
        val high = maxHeight - LABEL
        Canvas(Modifier.fillMaxSize()) {
            fun spot(t: GuideTopic) = Offset(size.width * t.x, high.toPx() * t.y + STAR.toPx() / 2f)
            for (t in GuideTopic.entries) {
                val from = t.from ?: continue
                val a = spot(from)
                val b = spot(t)
                val way = (b - a) / (b - a).getDistance()
                // A line keeps clear of the star, and where it leaves downwards also of the name that stands there.
                fun gap(y: Float, x: Float) = (if (y > 0.15f) minOf(52.dp.toPx() / y, 46.dp.toPx() / maxOf(0.01f, kotlin.math.abs(x))) else 0f).coerceAtLeast(24.dp.toPx())
                val both = t.key in lit && from.key in lit
                drawLine(if (both) t.color.copy(alpha = 0.65f) else Sky.Muted.copy(alpha = 0.22f), a + way * gap(way.y, way.x), b - way * gap(-way.y, way.x), (if (both) 1.4.dp else 1.dp).toPx())
            }
            for ((i, t) in GuideTopic.entries.withIndex()) {
                val at = spot(t)
                val beat = 0.5f + 0.5f * sin(time.value * 1.3f + i * 1.9f)
                val r = (if (t == GuideTopic.STEPS) 27.dp else 21.dp).toPx()
                if (t.key in lit) drawGuideStar(at, r * (1.05f + 0.10f * beat), t.color, 0.8f + 0.2f * beat)
                else {
                    drawCircle(t.color.copy(alpha = 0.05f + 0.10f * beat), r * 0.72f, at)
                    drawCircle(t.color.copy(alpha = 0.40f), r * 0.40f, at, style = Stroke(1.2.dp.toPx()))
                    drawCircle(Color.White.copy(alpha = 0.55f + 0.30f * beat), 1.8.dp.toPx(), at)
                }
            }
        }
        val cell = wide / 3.06f
        for (t in GuideTopic.entries) {
            val left = (wide * t.x - cell / 2).coerceIn(0.dp, wide - cell)
            // Where the edge pushes a cell inwards, its name still stands under the star.
            val shift = (wide * t.x - cell / 2) - left
            Column(
                Modifier.offset(left, high * t.y).width(cell).clip(RoundedCornerShape(Ui.RadiusSmall))
                    .clickable(role = Role.Button) { open(t) }.semantics { stateDescription = if (t.key in lit) "read" else "not read yet" },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Top,
            ) {
                Box(Modifier.size(STAR))
                SmallLabel(t.title, Modifier.offset(x = shift).padding(bottom = 4.dp), color = if (t.key in lit) Ui.Text else Ui.Text3, textAlign = TextAlign.Center, maxLines = 2)
            }
        }
    }
}

private val STAR = 46.dp
private val LABEL = 74.dp
