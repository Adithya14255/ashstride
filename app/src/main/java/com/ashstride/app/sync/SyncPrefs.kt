package com.ashstride.app.sync

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.syncStore by preferencesDataStore(name = "sync_state")

/** Sync bookkeeping and the current daily goal (SPEC section 3: default 10,000). */
class SyncPrefs(private val context: Context) {
    private val tokenKey = stringPreferencesKey("changes_token")
    private val lastSyncDateKey = stringPreferencesKey("last_sync_date")
    private val lastSyncEpochKey = longPreferencesKey("last_sync_epoch_ms")
    private val goalKey = intPreferencesKey("goal")
    private val lastResultKey = stringPreferencesKey("last_result")
    private val lastResultAtKey = longPreferencesKey("last_result_at")
    private val primaryKey = stringPreferencesKey("primary_source")
    private val autoSourceKey = stringPreferencesKey("auto_source")
    private val autoCheckedKey = stringPreferencesKey("auto_checked")
    private val autoSinceKey = stringPreferencesKey("auto_since")
    private val phoneNamesKey = stringSetPreferencesKey("phone_names")
    private val distanceChoiceKey = stringPreferencesKey("distance_choice")
    private val replaceKey = booleanPreferencesKey("replace_days")
    private val jogRereadKey = stringPreferencesKey("jog_reread")

    suspend fun token(): String? = context.syncStore.data.first()[tokenKey]
    suspend fun lastSyncDate(): String? = context.syncStore.data.first()[lastSyncDateKey]
    suspend fun goal(): Int = context.syncStore.data.first()[goalKey] ?: DEFAULT_GOAL

    val goalFlow: Flow<Int> = context.syncStore.data.map { it[goalKey] ?: DEFAULT_GOAL }

    val lastSyncEpochMs: Flow<Long?> = context.syncStore.data.map { it[lastSyncEpochKey] }

    /** The latest sync outcome as a sentence, and when it happened (works or not, unlike [lastSyncEpochMs]). */
    val lastResult: Flow<String?> = context.syncStore.data.map { it[lastResultKey] }
    val lastResultAt: Flow<Long?> = context.syncStore.data.map { it[lastResultAtKey] }
    suspend fun saveResult(text: String, epochMs: Long) {
        context.syncStore.edit {
            it[lastResultKey] = text
            it[lastResultAtKey] = epochMs
        }
    }

    suspend fun saveSync(token: String, date: String, epochMs: Long) {
        context.syncStore.edit {
            it[tokenKey] = token
            it[lastSyncDateKey] = date
            it[lastSyncEpochKey] = epochMs
        }
    }

    /** Package the person chose as the only source of steps, or null for Auto. */
    suspend fun primarySource(): String? = context.syncStore.data.first()[primaryKey]
    val primarySourceFlow: Flow<String?> = context.syncStore.data.map { it[primaryKey] }

    /** Package Auto picked (the source with the most steps), kept until the person chooses or resets. */
    suspend fun autoSource(): String? = context.syncStore.data.first()[autoSourceKey]
    val autoSourceFlow: Flow<String?> = context.syncStore.data.map { it[autoSourceKey] }

    /** "<steps source or ->|<yyyy-MM-dd>|<distance source or ->", worked out once a day so distance reads are cheap. */
    suspend fun distanceChoice(): String? = context.syncStore.data.first()[distanceChoiceKey]
    val distanceChoiceFlow: Flow<String?> = context.syncStore.data.map { it[distanceChoiceKey] }
    suspend fun setDistanceChoice(v: String) {
        context.syncStore.edit { it[distanceChoiceKey] = v }
    }

    /** The day Auto last looked whether its source still writes. */
    suspend fun autoChecked(): String? = context.syncStore.data.first()[autoCheckedKey]

    /** First day that is read from the source Auto went over to; the days before it belong to the one it had. Null when it never changed. */
    suspend fun autoSince(): String? = context.syncStore.data.first()[autoSinceKey]

    /**
     * Keeps what Auto reads, looked at on [checked]. [since] is given when it went over to another source: the change token is then
     * dropped, so that every day from there on is read from it, by a later sync if this one fails.
     */
    suspend fun setAutoSource(pkg: String, checked: String, since: String?) {
        context.syncStore.edit {
            it[autoSourceKey] = pkg
            it[autoCheckedKey] = checked
            if (since != null) {
                it[autoSinceKey] = since
                it.remove(tokenKey)
            }
        }
    }

    /** Every name Health Connect has used on this phone for the phone's own steps. */
    suspend fun phoneNames(): Set<String> = context.syncStore.data.first()[phoneNamesKey] ?: emptySet()
    suspend fun addPhoneNames(names: Set<String>) {
        if (names.isEmpty() || phoneNames().containsAll(names)) return
        context.syncStore.edit { it[phoneNamesKey] = (it[phoneNamesKey] ?: emptySet()) + names }
    }

    /** A finished reading of the phone's own recorder, which knows no change token. */
    suspend fun saveRecorderSync(date: String, epochMs: Long) {
        context.syncStore.edit {
            it[lastSyncDateKey] = date
            it[lastSyncEpochKey] = epochMs
        }
    }

    /** From now on the phone's own recorder is read. Every stored day stays as it is: the recorder knows nothing of the past. */
    suspend fun useRecorder() {
        context.syncStore.edit {
            it[primaryKey] = SourceRules.RECORDER
            it.remove(replaceKey)
        }
    }

    /**
     * Chooses the single source steps are read from; null goes back to Auto. The change token is dropped so the
     * next sync re-reads every Health Connect day from this source alone.
     */
    suspend fun setPrimarySource(pkg: String?) {
        context.syncStore.edit {
            if (pkg == null) {
                it.remove(primaryKey)
                it.remove(autoSourceKey)
            } else {
                it[primaryKey] = pkg
            }
            it.remove(autoCheckedKey)
            it.remove(autoSinceKey)
            it.remove(tokenKey)
            it.remove(distanceChoiceKey)
            it[replaceKey] = true
        }
    }

    /** True from the moment the person chooses a source until one sync has re-read the days from it. Only then may a day go down. */
    suspend fun replaceDays(): Boolean = context.syncStore.data.first()[replaceKey] ?: false
    suspend fun clearReplaceDays() {
        context.syncStore.edit { it.remove(replaceKey) }
    }

    /**
     * The one-time re-read that gives days their jogs back after 0.12.1: [JOG_REREAD_DONE], or the date of the last try, or
     * null. It is tried once a day until Health Connect lets the whole history be read.
     */
    suspend fun jogReread(): String? = context.syncStore.data.first()[jogRereadKey]
    suspend fun setJogReread(v: String) {
        context.syncStore.edit { it[jogRereadKey] = v }
    }

    suspend fun clearToken() {
        context.syncStore.edit { it.remove(tokenKey) }
    }

    suspend fun setGoal(goal: Int) {
        context.syncStore.edit { it[goalKey] = goal }
    }

    companion object {
        const val DEFAULT_GOAL = 10_000
        const val JOG_REREAD_DONE = "done"
    }
}
