package com.ashstride.app.ui.celebrate

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import com.ashstride.app.ui.theme.DisplaySerif
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ashstride.app.domain.BadgeKind
import com.ashstride.app.domain.ChallengeText
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.components.BadgeArt
import com.ashstride.app.ui.components.FlameView
import com.ashstride.app.ui.components.NavGlyph
import com.ashstride.app.ui.components.NavIcon
import com.ashstride.app.ui.components.TierEmblem
import com.ashstride.app.ui.components.flameColors
import com.ashstride.app.ui.components.flameName
import com.ashstride.app.ui.components.rimColor
import com.ashstride.app.ui.components.tierColor
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.theme.Ember
import com.ashstride.app.ui.theme.Gold
import com.ashstride.app.ui.theme.Sky
/** Full-screen moment: a burst of embers behind a big emblem, a line of text and a Continue button. */
@Composable
fun CelebrationOverlay(c: Celebration, onDone: () -> Unit) {
    val t = remember(c) { Animatable(0f) }
    LaunchedEffect(c) { t.animateTo(1f, tween(1600, easing = FastOutSlowInEasing)) }

    val accent: Color = when (c) {
        is Celebration.LevelUp -> tierColor(c.level.tier)
        is Celebration.FlameStage -> flameColors(c.info).mid
        is Celebration.WaypointReached -> Ember
        is Celebration.ChallengeWon -> rimColor(c.challenge.rim)
        is Celebration.ShardsEarned -> Gold
        is Celebration.FeatEarned -> rimColor(c.record.def.rim)
    }
    val appear = (t.value * 1.8f).coerceIn(0f, 1f)
    val pop = 0.7f + 0.3f * appear

    Dialog(
        onDismissRequest = onDone,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false),
    ) {
        Box(Modifier.fillMaxSize().background(Sky.Zenith.copy(alpha = 0.96f)), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                val tt = t.value
                val skyCeil = size.height * 0.42f
                for (s in 0 until 3) {
                    val startX = size.width * (0.08f + 0.28f * s)
                    val startY = size.height * (0.04f + 0.06f * s)
                    val endX = startX + size.width * (0.38f + 0.08f * s) * tt
                    val endY = startY + skyCeil * 0.55f * tt
                    val head = Offset(endX, endY)
                    val tail = Offset(endX - size.width * 0.22f * (1f - tt * 0.3f), endY - size.height * 0.06f)
                    drawLine(
                        brush = androidx.compose.ui.graphics.Brush.linearGradient(
                            listOf(Color.Transparent, accent.copy(alpha = 0.15f), accent.copy(alpha = 0.85f)),
                            start = tail,
                            end = head,
                        ),
                        start = tail,
                        end = head,
                        strokeWidth = (2f + s).dp.toPx(),
                        cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    )
                    drawPath(sparklePath(head.x, head.y, 14.dp.toPx() + 6.dp.toPx() * s, 2.dp.toPx()), Sky.Bright.copy(alpha = 0.9f - 0.2f * s))
                    for (p in 0 until 6) {
                        val frac = p / 5f
                        val px = tail.x + (head.x - tail.x) * frac
                        val py = tail.y + (head.y - tail.y) * frac
                        drawCircle(accent.copy(alpha = (1f - frac) * 0.35f * (1f - tt * 0.5f)), 1.8.dp.toPx(), Offset(px, py))
                    }
                }
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .padding(horizontal = 28.dp, vertical = 40.dp)
                    .background(Sky.Mid.copy(alpha = 0.72f), RoundedCornerShape(28.dp))
                    .padding(horizontal = 24.dp, vertical = 28.dp)
                    .graphicsLayer { scaleX = pop; scaleY = pop; alpha = appear },
            ) {
                when (c) {
                    is Celebration.LevelUp -> {
                        TierEmblem(c.level, emblemSize = 150.dp)
                        Spacer(Modifier.height(20.dp))
                        Title(if (c.tierChanged) "A new rank" else "Level up")
                        Sub("Level ${Fmt.n(c.level.level)}  |  ${c.level.rankTitle}")
                    }
                    is Celebration.FlameStage -> {
                        FlameView(c.info, Modifier.size(220.dp))
                        Spacer(Modifier.height(12.dp))
                        Title(if (c.info.star >= com.ashstride.app.domain.FlameEngine.FIRST_FORM) "A new form of the black hole" else "A new star has lit")
                        Sub("${flameName(c.info)}  |  ${Fmt.n(c.streak)} day streak")
                    }
                    is Celebration.WaypointReached -> {
                        NavIcon(NavGlyph.JOURNEY, accent, filled = true, iconSize = 84.dp)
                        Spacer(Modifier.height(20.dp))
                        Title(c.waypoint.name)
                        Sub(c.chapterTitle)
                        if (c.waypoint.text.isNotEmpty()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                c.waypoint.text,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }
                    }
                    is Celebration.ChallengeWon -> {
                        BadgeArt(
                            kind = BadgeKind.CHALLENGE,
                            rim = c.challenge.rim,
                            glyph = "",
                            stitched = false,
                            badgeSize = 130.dp,
                        )
                        Spacer(Modifier.height(20.dp))
                        Title("Vigil complete")
                        Sub(ChallengeText.title(c.challenge))
                        Spacer(Modifier.height(6.dp))
                        Text(
                            ChallengeText.rewardText(c.challenge),
                            color = MaterialTheme.colorScheme.secondary,
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                    is Celebration.FeatEarned -> {
                        BadgeArt(
                            kind = BadgeKind.FEAT,
                            rim = c.record.def.rim,
                            glyph = c.record.def.glyph,
                            stitched = false,
                            badgeSize = 130.dp,
                        )
                        Spacer(Modifier.height(20.dp))
                        Title("Great feat")
                        Sub(c.record.def.title)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            c.record.def.description + "  |  +${c.record.def.honor} honor",
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.secondary,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            "Honor buys Mender Shards at the observatory.",
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    is Celebration.ShardsEarned -> {
                        NavIcon(NavGlyph.SHRINE, accent, filled = true, iconSize = 84.dp)
                        Spacer(Modifier.height(20.dp))
                        Title(if (c.reward.shards >= com.ashstride.app.domain.MenderRules.SHARDS_PER_MENDER) "A Mender is yours" else "Shards earned")
                        Sub(c.reward.title)
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "+" + com.ashstride.app.domain.RewardRules.menderText(c.reward.shards),
                            color = MaterialTheme.colorScheme.secondary,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            c.reward.detail,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                Spacer(Modifier.height(28.dp))
                Button(
                    onClick = onDone,
                    colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color(0xFF0A0C13)),
                ) { Text("Continue") }
            }
        }
    }
}

@Composable
private fun Title(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.headlineMedium.copy(fontFamily = DisplaySerif),
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun Sub(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleMedium.copy(fontFamily = DisplaySerif),
        color = Sky.Muted,
        textAlign = TextAlign.Center,
    )
}
