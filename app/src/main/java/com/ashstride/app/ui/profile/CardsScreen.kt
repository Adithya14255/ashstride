package com.ashstride.app.ui.profile

import com.ashstride.app.ui.journey.PlacePicture
import com.ashstride.app.ui.components.starPreviewInfo
import com.ashstride.app.ui.components.rememberStarStill
import com.ashstride.app.ui.components.StarfieldBackground
import com.ashstride.app.ui.components.SmallLabel
import com.ashstride.app.ui.components.STAR_NAMES
import com.ashstride.app.domain.Words
import com.ashstride.app.domain.FlameEngine
import com.ashstride.app.data.CardLook
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Shape
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.border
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
    val model = app.model
    val look by model.uiPrefs.cardLookFlow.collectAsStateWithLifecycle(CardLook())
    val snap by model.snapshot.collectAsStateWithLifecycle()
    val worn by model.flame.collectAsStateWithLifecycle()
    val journey by model.journey.collectAsStateWithLifecycle()
    val card = ShareCard.values()[chosen]
    val here = ((journey?.reached?.size ?: 1) - 1).coerceAtLeast(0)
    // Without a choice the Place card shows where you stand and the others the night.
    val place = look.place?.takeIf { it <= here } ?: if (card == ShareCard.PLACE) here else NIGHT
    val star = snap?.let { s ->
        if (look.star < 0) worn ?: s.flame else FlameEngine.withChoice(s.flame, look.star, look.pure, s.streak.pure, s.streak.bestPure, s.streak.runHasMend)
    }
    val base = rememberShareCard(app)
    val facts = remember(base, place, star) {
        if (base == null || star == null) null
        else ShareCardData(
            base.facts.on(flameName(star)), WidgetFacts(base.star.steps, base.star.goal, base.star.streak, star),
            if (place == NIGHT) null else ShareBackground(place, model.story.waypoints[place].name),
        )
    }
    fun choose(v: CardLook) { scope.launch { model.uiPrefs.setCardLook(v) } }
    Page(contentPadding, gap = 18.dp) {
        BackHeader("Share a card", onBack)
        Choice(ShareCard.values().map { it.label }, chosen, onSelect = { chosen = it })
        // The card before this one stays until the new one is drawn, so nothing flickers while you try things out.
        val drawn by produceState<Pair<ShareCard, ImageBitmap>?>(null, card, facts) {
            if (facts != null) value = card to withContext(Dispatchers.Default) { CardExport.render(context, facts, card, card.w * 3 / 4) }
        }
        Box(
            // The tall card stays small enough that what you choose below it can be seen on it.
            (if (card.h > card.w) Modifier.align(Alignment.CenterHorizontally).height(400.dp) else Modifier.fillMaxWidth()).aspectRatio(card.w / card.h.toFloat(), matchHeightConstraintsFirst = card.h > card.w).clip(RoundedCornerShape(Ui.RadiusSmall)).background(Ui.CardLo),
            contentAlignment = Alignment.Center,
        ) {
            val picture = drawn?.takeIf { it.first == card }?.second
            if (picture != null) Image(picture, contentDescription = "The card as it will be saved", modifier = Modifier.fillMaxSize()) else SkyBody("Drawing the card...")
        }
        val s = snap
        if (s != null && star != null) {
            Strip("Background", if (place == NIGHT) "Night sky" else model.story.waypoints[place].name) {
                item { PlaceChoice(NIGHT, "Night sky", place == NIGHT) { choose(look.copy(place = NIGHT)) } }
                items(here + 1) { n ->
                    val i = here - n
                    PlaceChoice(i, model.story.waypoints[i].name, place == i) { choose(look.copy(place = i)) }
                }
            }
            val stars = remember(s.flame.total, s.streak.bestPure) {
                (FlameEngine.STAR_COUNT - 1 downTo 0).flatMap { i ->
                    listOfNotNull(i to false, (i to true).takeIf { FlameEngine.isPureUnlocked(i, s.streak.bestPure) }).filter { FlameEngine.isUnlocked(i, s.flame.total) || it.second }
                }
            }
            Strip("Star", flameName(star) + if (star.pure) ", ${Words.FLAWLESS.lowercase()}" else "") {
                items(stars) { (i, pure) ->
                    StarChoice(i, pure, star.star == i && star.pure == pure) { choose(look.copy(star = i, pure = pure)) }
                }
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

private const val NIGHT = -1

/** A row to choose from, with the name of what is chosen above it. */
@Composable
private fun Strip(what: String, now: String, content: LazyListScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(what, style = MaterialTheme.typography.titleMedium, color = Ui.Text)
            SmallLabel(now, Modifier.weight(1f), textAlign = TextAlign.End, maxLines = 1)
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

private fun Modifier.choice(on: Boolean, name: String, shape: Shape, onClick: () -> Unit) = clip(shape)
    .border(if (on) 2.dp else 1.dp, if (on) Ui.Ember else Ui.Stroke, shape)
    .selectable(selected = on, role = Role.RadioButton, onClick = onClick)
    .semantics { contentDescription = name }

@Composable
private fun PlaceChoice(index: Int, name: String, on: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(96.dp, 62.dp).choice(on, name, RoundedCornerShape(Ui.RadiusSmall), onClick)) {
        if (index == NIGHT) StarfieldBackground(Modifier.fillMaxSize()) else PlacePicture(index, "", Modifier.fillMaxSize())
    }
}

@Composable
private fun StarChoice(star: Int, pure: Boolean, on: Boolean, onClick: () -> Unit) {
    val picture = rememberStarStill(remember(star, pure) { starPreviewInfo(star).copy(pure = pure) }, 180)
    Box(Modifier.size(62.dp).choice(on, STAR_NAMES[star] + if (pure) ", ${Words.FLAWLESS.lowercase()}" else "", CircleShape, onClick), contentAlignment = Alignment.Center) {
        if (picture != null) Image(picture, contentDescription = null, modifier = Modifier.fillMaxSize().padding(3.dp))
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
        badges = shown.map { ShareBadge(NewArt.badge(medalName(it.kind, it.rim, locked = false)), it.rim, shareBadgeName(it.kind, it.glyph, it.title), it.variantLabel) },
        months = months,
    )
    val day = byDate[today]
    return ShareCardData(facts, WidgetFacts(day?.steps ?: 0, day?.goal ?: goal, s.streak.total, star))
}
