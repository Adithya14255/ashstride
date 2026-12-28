package com.ashstride.app.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ashstride.app.ui.components.AshButton
import com.ashstride.app.ui.components.Choice
import com.ashstride.app.ui.components.SerifNumber
import com.ashstride.app.ui.components.SkyBody
import com.ashstride.app.ui.components.StarfieldBackground
import com.ashstride.app.ui.theme.AppFonts
import com.ashstride.app.ui.theme.AshstrideTheme
import com.ashstride.app.ui.theme.Ui
import com.ashstride.app.ui.widget.HeatFacts
import com.ashstride.app.ui.widget.drawHeatFace
import kotlinx.coroutines.launch

/** Opened by the home screen when the heat map is placed or changed: how many days it should show, with a look at the result. */
class HeatWidgetActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Going back without choosing leaves everything as it was.
        setResult(Activity.RESULT_CANCELED)
        val id = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID) ?: AppWidgetManager.INVALID_APPWIDGET_ID
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }
        enableEdgeToEdge()
        setContent {
            AshstrideTheme {
                val scope = rememberCoroutineScope()
                HeatChoice(HeatWidgetProvider.span(this, id)) { days ->
                    HeatWidgetProvider.setSpan(this, id, days)
                    scope.launch {
                        try {
                            Widgets.refresh(applicationContext)
                        } finally {
                            setResult(Activity.RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
                            finish()
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HeatChoice(now: Int, onDone: (Int) -> Unit) {
    val context = LocalContext.current
    var days by rememberSaveable { mutableIntStateOf(now) }
    val sky by produceState<SkyNow?>(null) { value = SkyNow.read(context) }
    val byDate = remember(sky) { sky?.ledger?.associateBy { it.date }.orEmpty() }
    Box(Modifier.fillMaxSize()) {
        StarfieldBackground(Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(horizontal = Ui.ScreenPad, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            SerifNumber("Your days", 32.sp)
            SkyBody("One light for each day, brighter the more you walked. How many days back?", textAlign = TextAlign.Center)
            Choice(HeatFacts.SPANS.map { if (it == 365) "1 year" else "$it" }, HeatFacts.SPANS.indexOf(days).coerceAtLeast(0), { days = HeatFacts.SPANS[it] })
            Canvas(Modifier.fillMaxWidth().height(190.dp)) {
                sky?.let { drawHeatFace(HeatFacts(byDate, it.today, days, it.facts.flame.star), AppFonts.label(context)) }
            }
            AshButton("Show these days", { onDone(days) }, Modifier.fillMaxWidth())
        }
    }
}
