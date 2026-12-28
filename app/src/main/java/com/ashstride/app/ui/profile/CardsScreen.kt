package com.ashstride.app.ui.profile

import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ashstride.app.AshstrideApp
import com.ashstride.app.ui.components.AshButton
import com.ashstride.app.ui.components.BackHeader
import com.ashstride.app.ui.components.Choice
import com.ashstride.app.ui.components.Page
import com.ashstride.app.ui.components.SkyBody
import com.ashstride.app.ui.theme.Ui
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ashstride.app.domain.Constellations
import com.ashstride.app.domain.StarChart
import com.ashstride.app.domain.TitleEngine
import com.ashstride.app.ui.components.NewArt
import com.ashstride.app.ui.components.flameName
import com.ashstride.app.ui.components.medalName
import com.ashstride.app.ui.widget.WidgetFacts
import java.time.YearMonth

/** Choose one of the three cards and save it as a picture. What stands here is the picture itself, only smaller. */
@Composable
fun CardsScreen(app: AshstrideApp, contentPadding: PaddingValues, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var chosen by rememberSaveable { mutableIntStateOf(0) }
    var saving by remember { mutableStateOf(false) }
    val facts = rememberShareCard(app)
    val card = ShareCard.values()[chosen]
    Page(contentPadding, gap = 18.dp) {
        BackHeader("Share a card", onBack)
        Choice(ShareCard.values().map { it.label }, chosen, onSelect = { chosen = it })
        key(card) {
            val preview by produceState<ImageBitmap?>(null, facts != null) {
                if (facts != null) value = withContext(Dispatchers.Default) { CardExport.render(context, facts, card, card.w * 3 / 4) }
            }
            Box(
                Modifier.fillMaxWidth().aspectRatio(card.w / card.h.toFloat()).clip(RoundedCornerShape(Ui.RadiusSmall)).background(Ui.CardLo),
                contentAlignment = Alignment.Center,
            ) {
                val picture = preview
                if (picture != null) Image(picture, contentDescription = "The card as it will be saved", modifier = Modifier.fillMaxSize()) else SkyBody("Drawing the card...")
            }
        }
        AshButton(
            if (saving) "Saving..." else "Save to photos",
            enabled = facts != null && !saving,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val f = facts ?: return@AshButton
                saving = true
                scope.launch {
                    val ok = try { withContext(Dispatchers.Default) { CardExport.save(context, f, card) } } finally { saving = false }
                    Toast.makeText(context, if (ok) "Saved to Pictures/Astride" else "The card could not be saved", Toast.LENGTH_SHORT).show()
                }
            },
        )
        SkyBody("Your three showcase badges come first. Choose them on the Profile page.")
    }
}

/** Everything the cards show, gathered from the app. Null while the history is loading. */
@Composable
private fun rememberShareCard(app: AshstrideApp): ShareCardData? {
    val model = app.model
    val snap by model.snapshot.collectAsStateWithLifecycle()
    val chosenFlame by model.flame.collectAsStateWithLifecycle()
    val career by model.career.collectAsStateWithLifecycle()
    val stats by model.stats.collectAsStateWithLifecycle()
    val journey by model.journey.collectAsStateWithLifecycle()
    val name by model.profileName.collectAsStateWithLifecycle()
    val titleId by model.profileTitleId.collectAsStateWithLifecycle()
    val showcase by model.showcase.collectAsStateWithLifecycle()
    val badges by model.badgeEntries.collectAsStateWithLifecycle()
    val ledger by model.ledger.collectAsStateWithLifecycle()
    val today by model.today.collectAsStateWithLifecycle()
    val goal by model.goal.collectAsStateWithLifecycle()
    val s = snap ?: return null
    val c = career ?: return null
    val st = stats ?: return null
    val star = chosenFlame ?: s.flame
    val place = ((journey?.reached?.size ?: 1) - 1).coerceAtLeast(0)
    // The showcase comes first, then the newest of the best: a better rim before a plainer one.
    val picked = showcase.mapNotNull { k -> badges.firstOrNull { it.key == k } }
    val shown = (picked + (badges - picked.toSet()).sortedByDescending { it.rim.ordinal }).take(5)
    val byDate = ledger.associateBy { it.date }
    val months = (0L..3L).map { YearMonth.from(today).minusMonths(it) }.map { m ->
        ShareMonth(NewArt.beast(Constellations.forMonth(m.monthValue).key), StarChart.litCount(StarChart.stars(m, byDate, today)) / m.lengthOfMonth().toFloat())
    }
    val facts = ShareFacts(
        name = name,
        title = TitleEngine.resolve(c, titleId).name,
        rank = s.level.rankTitle,
        rankArt = NewArt.badge("rank_${s.level.tier.ordinal}"),
        level = s.level.level,
        xp = s.level.totalXp,
        starName = flameName(star),
        streak = s.streak.total,
        flawless = s.streak.pure,
        place = model.story.waypoints[place].name,
        placeIndex = place,
        places = model.story.waypoints.size,
        steps = st.totalSteps,
        km = st.totalKm,
        bestDay = st.bestDay?.steps ?: 0,
        bestWeek = st.bestWeek?.steps ?: 0L,
        goalDays = st.daysMet,
        days = st.days,
        bestFlawless = s.streak.bestPure,
        badges = shown.map { ShareBadge(NewArt.badge(medalName(it.kind, it.rim, locked = false)), it.rim, shareBadgeName(it.kind, it.glyph, it.title, it.variantLabel), it.variantLabel) },
        months = months,
    )
    val day = byDate[today]
    return ShareCardData(facts, WidgetFacts(day?.steps ?: 0, day?.goal ?: goal, s.streak.total, star))
}
