package com.ashstride.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import java.time.YearMonth
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.uiStore by settingsFile("ui_state")

/** What the celebration system has already shown. A null field means "never recorded": the first run sets it silently. */
data class SeenMarks(
    val level: Int?,
    val stage: Int?,
    val waypoints: Int?,
    val resolvedAt: Long?,
)

/** The look of a card to share. [place]: a place on the road, -1 for the night, null for what suits the card. [star] -1: the one that is worn. */
data class CardLook(val place: Int? = null, val star: Int = -1, val pure: Boolean = false)

/** How high the star of the live wallpaper stands: its middle, as a part of the screen from the top. */
object WallpaperPlace {
    /** Clear of the clock on the lock screen above it, and of the fingerprint sensor below. */
    const val USUAL = 0.57f
    val RANGE = 0.30f..0.68f
}

/** Profile choices and celebration bookkeeping. Everything stays on the device. */
class UiPrefs(private val context: Context) {
    private val nameKey = stringPreferencesKey("profile_name")
    private val titleKey = stringPreferencesKey("profile_title")
    private val equippedKey = stringPreferencesKey("equipped_badge")
    private val showcaseKey = stringPreferencesKey("showcase_badges")
    private val seenLevelKey = intPreferencesKey("seen_level")
    private val seenStageKey = intPreferencesKey("seen_stage")
    private val seenWaypointsKey = intPreferencesKey("seen_waypoints")
    private val seenResolvedKey = longPreferencesKey("seen_resolved_at")
    private val offersVersionKey = intPreferencesKey("offers_version")
    private val rewardsBaselinedKey = booleanPreferencesKey("rewards_baselined")
    private val seenMonthsKey = stringSetPreferencesKey("seen_lit_months")
    private val seenFeatsKey = stringSetPreferencesKey("seen_feats")
    private val featsRecoveredKey = booleanPreferencesKey("feats_recovered")
    private val honestKey = booleanPreferencesKey("honest_book")
    private val showerSeenKey = stringPreferencesKey("shower_seen")
    private val showerOverKey = stringPreferencesKey("shower_over")
    private val welcomedKey = booleanPreferencesKey("welcomed")
    private val worldMetKey = booleanPreferencesKey("world_met")
    private val wallpaperPlaceKey = floatPreferencesKey("wallpaper_place")
    private val askedNotesKey = booleanPreferencesKey("asked_notes")
    private val askedReadingKey = booleanPreferencesKey("asked_reading")
    private val cardStarKey = intPreferencesKey("card_star")
    private val cardStarPureKey = booleanPreferencesKey("card_star_pure")
    private val cardPlaceKey = intPreferencesKey("card_place")
    private val indicatorKey = intPreferencesKey("indicator_star")
    private val indicatorPureKey = booleanPreferencesKey("indicator_pure")

    /** The star the player chose to show as their indicator (index into the fourteen), or -1 for "always the newest unlocked". */
    val indicatorFlow: Flow<Int> = context.uiStore.data.map { it[indicatorKey] ?: AUTO_STAR }
    suspend fun indicator(): Int = context.uiStore.data.first()[indicatorKey] ?: AUTO_STAR
    suspend fun setIndicator(star: Int, pure: Boolean = false) {
        context.uiStore.edit {
            it[indicatorKey] = star
            it[indicatorPureKey] = pure
        }
    }

    /** True when the star is worn in its flawless form, be it a picked one or always the newest. */
    val indicatorPureFlow: Flow<Boolean> = context.uiStore.data.map { it[indicatorPureKey] ?: false }
    suspend fun indicatorPure(): Boolean = context.uiStore.data.first()[indicatorPureKey] ?: false

    val nameFlow: Flow<String> = context.uiStore.data.map { it[nameKey] ?: DEFAULT_NAME }
    val titleFlow: Flow<String?> = context.uiStore.data.map { it[titleKey] }
    val equippedFlow: Flow<String?> = context.uiStore.data.map { it[equippedKey] }
    val showcaseFlow: Flow<List<String>> = context.uiStore.data.map { prefs ->
        val raw = prefs[showcaseKey].orEmpty()
        if (raw.isEmpty()) emptyList() else raw.split(",")
    }

    suspend fun setName(name: String) { context.uiStore.edit { it[nameKey] = name } }
    suspend fun setTitle(id: String) { context.uiStore.edit { it[titleKey] = id } }
    suspend fun setEquipped(key: String?) {
        context.uiStore.edit { if (key == null) it.remove(equippedKey) else it[equippedKey] = key }
    }
    suspend fun setShowcase(keys: List<String>) {
        context.uiStore.edit { it[showcaseKey] = keys.take(SHOWCASE_SIZE).joinToString(",") }
    }

    suspend fun offersVersion(): Int = context.uiStore.data.first()[offersVersionKey] ?: 1
    suspend fun setOffersVersion(v: Int) { context.uiStore.edit { it[offersVersionKey] = v } }

    /** False until the shard-reward system has run once; that first run marks past rewards as paid without paying them. */
    suspend fun rewardsBaselined(): Boolean = context.uiStore.data.first()[rewardsBaselinedKey] ?: false
    suspend fun setRewardsBaselined(v: Boolean) { context.uiStore.edit { it[rewardsBaselinedKey] = v } }

    /** The last meteor shower that was announced, and the last one that was summed up when it was over. */
    suspend fun showerSeen(): String? = context.uiStore.data.first()[showerSeenKey]
    suspend fun setShowerSeen(ref: String) { context.uiStore.edit { it[showerSeenKey] = ref } }
    suspend fun showerOver(): String? = context.uiStore.data.first()[showerOverKey]
    suspend fun setShowerOver(ref: String) { context.uiStore.edit { it[showerOverKey] = ref } }

    /** True once the introduction has been seen or skipped. */
    val welcomedFlow: Flow<Boolean> = context.uiStore.data.map { it[welcomedKey] ?: false }
    suspend fun setWelcomed(seen: Boolean = true) { context.uiStore.edit { it[welcomedKey] = seen } }

    /** True once the film of how the own world is born has been shown. */
    val worldMetFlow: Flow<Boolean> = context.uiStore.data.map { it[worldMetKey] ?: false }
    suspend fun setWorldMet() { context.uiStore.edit { it[worldMetKey] = true } }

    /** How high the star of the live wallpaper stands. */
    val wallpaperPlaceFlow: Flow<Float> = context.uiStore.data.map { it[wallpaperPlaceKey] ?: WallpaperPlace.USUAL }
    suspend fun setWallpaperPlace(v: Float) { context.uiStore.edit { it[wallpaperPlaceKey] = v.coerceIn(WallpaperPlace.RANGE) } }

    /** True once the phone's question about notifications has been put. */
    suspend fun askedNotes(): Boolean = context.uiStore.data.first()[askedNotesKey] ?: false
    suspend fun setAskedNotes() { context.uiStore.edit { it[askedNotesKey] = true } }

    /** True once the person was told that the steps can also be read while the app is closed. */
    suspend fun askedReading(): Boolean = context.uiStore.data.first()[askedReadingKey] ?: false
    suspend fun setAskedReading() { context.uiStore.edit { it[askedReadingKey] = true } }

    /** What was last chosen for a card to share: background (-1: the night) and star (-1: the one that is worn). */
    val cardLookFlow: Flow<CardLook> = context.uiStore.data.map { CardLook(it[cardPlaceKey], it[cardStarKey] ?: AUTO_STAR, it[cardStarPureKey] ?: false) }
    suspend fun setCardLook(v: CardLook) {
        context.uiStore.edit {
            if (v.place == null) it.remove(cardPlaceKey) else it[cardPlaceKey] = v.place
            it[cardStarKey] = v.star
            it[cardStarPureKey] = v.pure
        }
    }

    /** Great feats already shown, or null before the first run (which records the current ones silently). */
    /** The fully lit months already celebrated, or null before the first look. */
    suspend fun seenMonths(): Set<YearMonth>? = context.uiStore.data.first()[seenMonthsKey]?.mapTo(HashSet()) { YearMonth.parse(it) }
    suspend fun setSeenMonths(v: Set<YearMonth>) { context.uiStore.edit { it[seenMonthsKey] = v.mapTo(HashSet()) { m -> m.toString() } } }

    suspend fun seenFeats(): Set<String>? = context.uiStore.data.first()[seenFeatsKey]
    suspend fun setSeenFeats(v: Set<String>) { context.uiStore.edit { it[seenFeatsKey] = v } }

    /** True once feats celebrated before 0.12.1, when they were not yet kept on record, have been put on record. */
    suspend fun featsRecovered(): Boolean = context.uiStore.data.first()[featsRecoveredKey] ?: false
    suspend fun setFeatsRecovered() { context.uiStore.edit { it[featsRecoveredKey] = true } }

    /** Whether the books were looked through for what was not earned. */
    suspend fun honest(): Boolean = context.uiStore.data.first()[honestKey] ?: false
    suspend fun setHonest() { context.uiStore.edit { it[honestKey] = true } }

    suspend fun seen(): SeenMarks {
        val p = context.uiStore.data.first()
        return SeenMarks(p[seenLevelKey], p[seenStageKey], p[seenWaypointsKey], p[seenResolvedKey])
    }

    suspend fun setSeenLevel(v: Int) { context.uiStore.edit { it[seenLevelKey] = v } }
    suspend fun setSeenStage(v: Int) { context.uiStore.edit { it[seenStageKey] = v } }
    suspend fun setSeenWaypoints(v: Int) { context.uiStore.edit { it[seenWaypointsKey] = v } }
    suspend fun setSeenResolved(v: Long) { context.uiStore.edit { it[seenResolvedKey] = v } }

    companion object {
        const val AUTO_STAR = -1
        const val DEFAULT_NAME = "Wanderer"
        const val SHOWCASE_SIZE = 3
    }
}
