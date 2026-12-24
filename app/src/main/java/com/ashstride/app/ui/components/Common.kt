package com.ashstride.app.ui.components

import androidx.compose.material3.TextButton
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.theme.DisplaySerif
import com.ashstride.app.ui.theme.LabelSans
import com.ashstride.app.ui.theme.Ui

// ---- Surfaces -----------------------------------------------------------------------------------------------

/**
 * The one card of the app: a glassy night surface with a hairline edge and a faint top highlight. [accent] washes a
 * little colour into the top of the card.
 */
@Composable
fun AshCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    accent: Color? = null,
    padding: Dp = Ui.CardPad,
    spacing: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(Ui.Radius)
    val top = if (accent == null) Ui.CardHi else lerp(Ui.CardHi, accent, 0.10f)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.verticalGradient(listOf(top.copy(alpha = 0.94f), Ui.Card.copy(alpha = 0.90f))))
            .border(1.dp, Brush.verticalGradient(listOf(Ui.StrokeHi, Ui.Stroke)), shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(padding),
        verticalArrangement = Arrangement.spacedBy(spacing),
        content = content,
    )
}

/** Legacy name for [AshCard]. */
@Composable
fun Panel(modifier: Modifier = Modifier, tint: Color? = null, content: @Composable ColumnScope.() -> Unit) {
    AshCard(modifier = modifier, accent = tint, content = content)
}

// ---- Headers ------------------------------------------------------------------------------------------------

/** The goal, always visible and tappable, as a small pill. */
@Composable
fun GoalChip(goal: Int, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .clip(RoundedCornerShape(50))
            .background(Ui.CardHi.copy(alpha = 0.9f))
            .border(1.dp, Ui.StrokeHi, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Canvas(Modifier.size(12.dp)) {
            drawPath(FlameShapes.silhouetteIn(0f, 0f, size.width, size.height), Ui.Ember)
        }
        Text(
            Fmt.n(goal),
            fontFamily = LabelSans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            color = Ui.Text,
            maxLines = 1,
        )
    }
}

/** Title row used on every tab: a serif title, an optional line under it, and the goal pill. */
@Composable
fun ScreenHeader(title: String, goal: Int, onGoalClick: () -> Unit, subtitle: String? = null) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                title,
                fontFamily = DisplaySerif,
                fontWeight = FontWeight.Medium,
                fontSize = 34.sp,
                lineHeight = 38.sp,
                color = Ui.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Ui.Text3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.width(12.dp))
        GoalChip(goal, onGoalClick)
    }
}

/** Header for pages opened from Profile: a round back button beside the title. */
@Composable
fun BackHeader(title: String, goal: Int, onGoalClick: () -> Unit, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Ui.CardHi)
                .border(1.dp, Ui.StrokeHi, CircleShape)
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Chevron(Ui.Text, left = true, modifier = Modifier.size(14.dp))
        }
        Text(
            title,
            fontFamily = DisplaySerif,
            fontWeight = FontWeight.Medium,
            fontSize = 30.sp,
            lineHeight = 34.sp,
            color = Ui.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        GoalChip(goal, onGoalClick)
    }
}

/** Small caps label above a group, with an optional action on the right. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(
        modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TrackedLabel(text, color = Ui.Text3, size = 11.sp, spacing = 1.6.sp, modifier = Modifier.weight(1f), maxLines = 1)
        if (action != null && onAction != null) {
            Row(
                Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onAction).padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(action, fontFamily = LabelSans, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp, color = Ui.Ember)
                Chevron(Ui.Ember, modifier = Modifier.size(9.dp))
            }
        }
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    SectionLabel(text, modifier)
}

/** A labelled group: the label sits above, the content inside one card. */
@Composable
fun SkySection(title: String? = null, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (title != null) SectionLabel(title)
        AshCard(content = content)
    }
}

// ---- Data ---------------------------------------------------------------------------------------------------

@Composable
fun StatRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth().heightIn(min = 32.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = Ui.Text2, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.width(12.dp))
        Text(value, style = MaterialTheme.typography.titleSmall, color = Ui.Text, textAlign = TextAlign.End, maxLines = 1)
    }
}

/** A value with its label under it, for rows of two or three figures. */
@Composable
fun StatTile(value: String, label: String, modifier: Modifier = Modifier, accent: Color = Ui.Text, sub: String? = null) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        SerifNumber(value, 30.sp, color = accent, weight = FontWeight.Normal)
        TrackedLabel(label, color = Ui.Text3, size = 10.5.sp, spacing = 1.2.sp, maxLines = 1)
        if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = Ui.Text3, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** A vertical hairline between tiles. */
@Composable
fun TileDivider(modifier: Modifier = Modifier) {
    Box(modifier.width(1.dp).height(40.dp).background(Ui.Stroke))
}

/** A tappable row inside a card: optional leading art, a title and a line, a value or chevron on the right. */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: String? = null,
    onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Ui.RadiusSmall))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (leading != null) leading()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = Ui.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (subtitle != null) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = Ui.Text2, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        if (trailing != null) Text(trailing, style = MaterialTheme.typography.labelLarge, color = Ui.Text2, maxLines = 1)
        if (onClick != null) Chevron(Ui.Text3, modifier = Modifier.size(10.dp))
    }
}

/** A small rounded label. */
@Composable
fun Pill(text: String, color: Color = Ui.Text2, modifier: Modifier = Modifier) {
    Text(
        text,
        fontFamily = LabelSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.5.sp,
        letterSpacing = 0.4.sp,
        color = color,
        maxLines = 1,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.13f))
            .border(1.dp, color.copy(alpha = 0.22f), RoundedCornerShape(50))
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

/** Rounded progress bar. */
@Composable
fun SoftBar(fraction: Float, modifier: Modifier = Modifier, color: Color = Ui.Ember, height: Int = 8) {
    HairBar(fraction, modifier, color, height.toFloat())
}

/** Hairline with a small diamond in the middle. */
@Composable
fun GiltDivider(modifier: Modifier = Modifier) {
    Canvas(modifier.fillMaxWidth().height(10.dp)) {
        val y = size.height / 2f
        val mid = size.width / 2f
        val gap = 12.dp.toPx()
        drawLine(Ui.StrokeHi, Offset(0f, y), Offset(mid - gap, y), strokeWidth = 1.dp.toPx())
        drawLine(Ui.StrokeHi, Offset(mid + gap, y), Offset(size.width, y), strokeWidth = 1.dp.toPx())
        val r = 3.5.dp.toPx()
        val p = Path()
        p.moveTo(mid, y - r * 1.3f); p.lineTo(mid + r, y); p.lineTo(mid, y + r * 1.3f); p.lineTo(mid - r, y); p.close()
        drawPath(p, Ui.Gold)
    }
}

// ---- Controls -----------------------------------------------------------------------------------------------

/** The primary action: an ember pill with dark lettering. */
@Composable
fun AshButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, color: Color? = null) {
    val shape = RoundedCornerShape(50)
    val fill = if (color == null) Ui.emberBrush else Brush.horizontalGradient(listOf(lerp(color, Color.Black, 0.12f), color, lerp(color, Color.White, 0.25f)))
    Box(
        modifier
            .heightIn(min = 50.dp)
            .clip(shape)
            .then(if (enabled) Modifier.background(fill) else Modifier.background(Ui.CardHi))
            .border(1.dp, if (enabled) Color.White.copy(alpha = 0.18f) else Ui.Stroke, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            fontFamily = LabelSans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            letterSpacing = 0.2.sp,
            color = if (enabled) Color(0xFF1A0E04) else Ui.Text3,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

/** The secondary action: an outlined pill. */
@Composable
fun AshGhostButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, color: Color = Ui.Text) {
    val shape = RoundedCornerShape(50)
    Box(
        modifier
            .heightIn(min = 46.dp)
            .clip(shape)
            .background(Color.White.copy(alpha = 0.04f))
            .border(1.dp, Ui.StrokeHi, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text,
            fontFamily = LabelSans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.5.sp,
            color = if (enabled) color else Ui.Text3,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}

/** A segmented control: one pill track, the chosen option lifted. */
@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(50))
            .background(Ui.CardLo)
            .border(1.dp, Ui.Stroke, RoundedCornerShape(50))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        options.forEachIndexed { i, label ->
            val on = i == selected
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(50))
                    .background(if (on) Ui.CardHi else Color.Transparent)
                    .then(if (on) Modifier.border(1.dp, Ui.StrokeHi, RoundedCornerShape(50)) else Modifier)
                    .clickable { onSelect(i) }
                    .padding(vertical = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    fontFamily = LabelSans,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = if (on) Ui.Text else Ui.Text3,
                    maxLines = 1,
                )
            }
        }
    }
}

/** A row of figures with hairlines between them. */
@Composable
fun TileRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, content = content)
}

// ---- Dialogs ------------------------------------------------------------------------------------------------

/** Every dialog in the app: the card colour, a serif title and light text. */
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
        title = { Text(title, style = MaterialTheme.typography.headlineSmall.copy(fontFamily = DisplaySerif, fontWeight = FontWeight.Medium, fontSize = 26.sp)) },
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

private val GOAL_CHOICES = listOf(5_000, 7_500, 10_000, 12_500, 15_000, 20_000)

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

/** Screen padding shared by every tab. */
val ScreenPadding = PaddingValues(horizontal = Ui.ScreenPad, vertical = 12.dp)
