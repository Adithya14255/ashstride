package com.ashstride.app.ui.components

import com.ashstride.app.ui.guide.GuideTip
import com.ashstride.app.ui.guide.GuideTopic
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.theme.LabelSans
import com.ashstride.app.ui.theme.Ui

// ---- Pages --------------------------------------------------------------------------------------------------

/** A page that scrolls: the margins and the gap between its parts, the same everywhere. */
@Composable
fun Page(contentPadding: PaddingValues, gap: Dp = 22.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(contentPadding)
            .padding(start = Ui.ScreenPad, end = Ui.ScreenPad, top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(gap),
        content = content,
    )
}

/** The title of a tab, with an optional line under it. */
@Composable
fun ScreenHeader(title: String, subtitle: String? = null, tip: GuideTopic? = null) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (tip == null) TitleLettering(title)
        else Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f)) { TitleLettering(title) }; GuideTip(tip) }
        if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = Ui.Text2)
    }
}

/** The title of a page opened from Profile, with the way back in front of it. */
@Composable
fun BackHeader(title: String, onBack: () -> Unit, tip: GuideTopic? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.offset(x = (-14).dp).size(48.dp).clip(CircleShape).clickable(role = Role.Button, onClickLabel = "Back", onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Chevron(Ui.Text, left = true, modifier = Modifier.size(18.dp))
        }
        Text(title, style = MaterialTheme.typography.headlineMedium, color = Ui.Text, modifier = Modifier.weight(1f).offset(x = (-8).dp).semantics { heading() })
        if (tip != null) GuideTip(tip)
    }
}

/** One part of a page: a hairline, its name and what belongs to it. */
@Composable
fun Section(title: String, modifier: Modifier = Modifier, note: String? = null, tip: GuideTopic? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SkyHair()
        Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = Ui.Text, modifier = Modifier.weight(1f, fill = false).semantics { heading() })
                if (tip != null) GuideTip(tip)
            }
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = Ui.Text3)
        }
        content()
    }
}

/** A row that opens another page: its name, what is in it, and an arrow. */
@Composable
fun LinkRow(title: String, detail: String? = null, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)) {
        SkyHair()
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge, color = Ui.Text)
                if (detail != null) Text(detail, style = MaterialTheme.typography.bodySmall, color = Ui.Text3)
            }
            Spacer(Modifier.width(12.dp))
            Chevron(Ui.Text3, modifier = Modifier.size(13.dp))
        }
    }
}

// ---- Data ---------------------------------------------------------------------------------------------------

/** One figure of a row: the number above, what it is below. With [onClick] it opens the page it belongs to. */
@Composable
fun Figure(value: String, label: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    Column(
        modifier
            .then(if (onClick != null) Modifier.clip(RoundedCornerShape(Ui.RadiusSmall)).clickable(role = Role.Button, onClick = onClick) else Modifier)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        SerifNumber(value, 22.sp, textAlign = TextAlign.Center)
        SmallLabel(if (onClick != null) "$label\u00A0›" else label, textAlign = TextAlign.Center)
    }
}

/** Figures side by side with thin lines between them. */
@Composable
fun FigureRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, content = content)
}

/** The thin line between two figures. */
@Composable
fun FigureLine() {
    Box(Modifier.padding(top = 10.dp).width(1.dp).height(38.dp).background(Ui.Stroke))
}

/** A line of a list of figures: what it is on the left, the figure on the right, a remark under what it is. */
@Composable
fun StatRow(label: String, value: String, note: String? = null) {
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = Ui.Text2)
            if (note != null) Text(note, style = MaterialTheme.typography.bodySmall, color = Ui.Text3)
        }
        Spacer(Modifier.width(12.dp))
        SerifNumber(value, 20.sp, textAlign = TextAlign.End)
    }
}

/** A small rounded label. */
@Composable
fun Pill(text: String, color: Color = Ui.Text2, modifier: Modifier = Modifier) {
    Text(
        text,
        fontFamily = LabelSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        color = color,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.15f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** A thin chevron arrow. */
@Composable
fun Chevron(color: Color, modifier: Modifier = Modifier, left: Boolean = false) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val p = Path()
        if (left) {
            p.moveTo(w * 0.70f, h * 0.10f); p.lineTo(w * 0.28f, h * 0.5f); p.lineTo(w * 0.70f, h * 0.90f)
        } else {
            p.moveTo(w * 0.30f, h * 0.10f); p.lineTo(w * 0.72f, h * 0.5f); p.lineTo(w * 0.30f, h * 0.90f)
        }
        drawPath(p, color, style = Stroke(width = maxOf(1.5.dp.toPx(), w * 0.14f), cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

// ---- Controls -----------------------------------------------------------------------------------------------

/** The main thing to do on a page: a pale pill with dark lettering. */
@Composable
fun AshButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, color: Color? = null) {
    val fill = if (!enabled) Ui.Track else color?.let { lerp(it, Color.White, 0.25f) } ?: Ui.Text
    PillButton(text, if (enabled) Ui.OnPale else Ui.Text3, modifier.background(fill, RoundedCornerShape(50)), enabled, FontWeight.SemiBold, onClick)
}

/** Anything else there is to do: an outlined pill. */
@Composable
fun AshGhostButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    PillButton(text, if (enabled) Ui.Text else Ui.Text3, modifier.border(1.dp, if (enabled) Ui.StrokeHi else Ui.Stroke, RoundedCornerShape(50)), enabled, FontWeight.Medium, onClick)
}

@Composable
private fun PillButton(text: String, ink: Color, modifier: Modifier, enabled: Boolean, weight: FontWeight, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontFamily = LabelSans, fontWeight = weight, fontSize = 16.sp, lineHeight = 20.sp, color = ink, textAlign = TextAlign.Center)
    }
}

/** A choice between a few views of the same page; the chosen one is bright and underlined. */
@Composable
fun Choice(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth()) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Column(
                Modifier.weight(1f).selectable(selected = on, role = Role.Tab) { onSelect(i) }.heightIn(min = 48.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
            ) {
                Text(label, fontFamily = LabelSans, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, fontSize = 15.sp, color = if (on) Ui.Text else Ui.Text3, maxLines = 1, modifier = Modifier.padding(vertical = 12.dp))
                Box(Modifier.fillMaxWidth().height(if (on) 2.dp else 1.dp).background(if (on) Ui.Ember else Ui.Stroke))
            }
        }
    }
}

// ---- Dialogs ------------------------------------------------------------------------------------------------

/** Every dialog in the app. */
@Composable
fun AshDialog(
    title: String,
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    dismissButton: (@Composable () -> Unit)? = null,
    text: @Composable () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        containerColor = Ui.Card,
        titleContentColor = Ui.Text,
        textContentColor = Ui.Text,
        title = { Text(title, style = MaterialTheme.typography.headlineMedium) },
        text = text,
        confirmButton = confirmButton,
        dismissButton = dismissButton,
    )
}

/** A button in a dialog's bottom row. [quiet] is for the way out. */
@Composable
fun DialogButton(text: String, onClick: () -> Unit, enabled: Boolean = true, quiet: Boolean = false) {
    TextButton(onClick = onClick, enabled = enabled) {
        Text(text, fontFamily = LabelSans, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = if (!enabled) Ui.Text3 else if (quiet) Ui.Text2 else Ui.EmberHot)
    }
}

internal val GOAL_CHOICES = listOf(5_000, 7_500, 10_000, 12_500, 15_000, 20_000)

@Composable
fun GoalDialog(current: Int, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    AshDialog(
        title = "Daily goal",
        onDismissRequest = onDismiss,
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Applies from today. Past days keep the goal they had. XP and vigil targets scale with it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Ui.Text2,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
                GOAL_CHOICES.forEach { g ->
                    val on = current == g
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (on) Ui.Ember.copy(alpha = 0.14f) else Color.Transparent)
                            .border(1.dp, if (on) Ui.Ember.copy(alpha = 0.5f) else Ui.Stroke, RoundedCornerShape(14.dp))
                            .clickable { onPick(g) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            Fmt.n(g) + " steps",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (on) Ui.EmberHot else Ui.Text,
                            modifier = Modifier.weight(1f),
                        )
                        if (on) {
                            Canvas(Modifier.size(14.dp)) {
                                val p = Path()
                                p.moveTo(size.width * 0.1f, size.height * 0.55f)
                                p.lineTo(size.width * 0.4f, size.height * 0.85f)
                                p.lineTo(size.width * 0.92f, size.height * 0.15f)
                                drawPath(p, Ui.EmberHot, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { DialogButton("Done", onDismiss) },
    )
}

