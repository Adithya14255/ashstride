package com.ashstride.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.ashstride.app.domain.NoteChoice
import com.ashstride.app.domain.NoteExtra
import com.ashstride.app.domain.NoteLook
import com.ashstride.app.domain.NoteSize
import com.ashstride.app.domain.NotifySettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.notifyStore by preferencesDataStore(name = "notify_state", corruptionHandler = StartAnew)

/** Alert settings and the "already sent" markers that keep each alert to once per day or week. */
class NotifyPrefs(private val context: Context) {
    private val atRiskOn = booleanPreferencesKey("at_risk_on")
    private val atRiskAt = intPreferencesKey("at_risk_at")
    private val shrineOn = booleanPreferencesKey("shrine_on")
    private val shrineAt = intPreferencesKey("shrine_at")
    private val milestoneOn = booleanPreferencesKey("milestone_on")
    private val meteorOn = booleanPreferencesKey("meteor_on")
    private val sentMeteor = stringPreferencesKey("sent_meteor")
    private val todayOn = booleanPreferencesKey("today_on")
    private val noteSize = stringPreferencesKey("note_size")
    private val noteLook = stringPreferencesKey("note_look")
    private val noteExtra = stringPreferencesKey("note_extra")
    private val noteGoal = booleanPreferencesKey("note_goal")
    private val noteTinted = booleanPreferencesKey("note_tinted")
    private val quietOn = booleanPreferencesKey("quiet_on")
    private val quietFrom = intPreferencesKey("quiet_from")
    private val quietTo = intPreferencesKey("quiet_to")
    private val sentRisk = stringPreferencesKey("sent_risk_date")
    private val sentShrine = stringPreferencesKey("sent_shrine_week")

    val settingsFlow: Flow<NotifySettings> = context.notifyStore.data.map { it.toSettings() }

    suspend fun settings(): NotifySettings = context.notifyStore.data.first().toSettings()

    private fun androidx.datastore.preferences.core.Preferences.toSettings(): NotifySettings {
        val d = NotifySettings()
        return NotifySettings(
            atRiskEnabled = this[atRiskOn] ?: d.atRiskEnabled,
            atRiskMinutes = this[atRiskAt] ?: d.atRiskMinutes,
            shrineEnabled = this[shrineOn] ?: d.shrineEnabled,
            shrineMinutes = this[shrineAt] ?: d.shrineMinutes,
            milestonesEnabled = this[milestoneOn] ?: d.milestonesEnabled,
            meteorsEnabled = this[meteorOn] ?: d.meteorsEnabled,
            todayEnabled = this[todayOn] ?: d.todayEnabled,
            quietEnabled = this[quietOn] ?: d.quietEnabled,
            quietStartMinutes = this[quietFrom] ?: d.quietStartMinutes,
            quietEndMinutes = this[quietTo] ?: d.quietEndMinutes,
        )
    }

    suspend fun save(s: NotifySettings) {
        context.notifyStore.edit {
            it[atRiskOn] = s.atRiskEnabled
            it[atRiskAt] = s.atRiskMinutes
            it[shrineOn] = s.shrineEnabled
            it[shrineAt] = s.shrineMinutes
            it[milestoneOn] = s.milestonesEnabled
            it[meteorOn] = s.meteorsEnabled
            it[todayOn] = s.todayEnabled
            it[quietOn] = s.quietEnabled
            it[quietFrom] = s.quietStartMinutes
            it[quietTo] = s.quietEndMinutes
        }
    }

    /** How the notification of today's steps looks. */
    val noteFlow: Flow<NoteChoice> = context.notifyStore.data.map { p ->
        val d = NoteChoice()
        NoteChoice(
            size = NoteSize.entries.firstOrNull { it.name == p[noteSize] } ?: d.size,
            look = NoteLook.entries.firstOrNull { it.name == p[noteLook] } ?: d.look,
            extra = NoteExtra.entries.firstOrNull { it.name == p[noteExtra] } ?: d.extra,
            goal = p[noteGoal] ?: d.goal,
            tinted = p[noteTinted] ?: d.tinted,
        )
    }

    suspend fun note(): NoteChoice = noteFlow.first()

    /** Keeps the look, and whether there is a notification at all, in one go. */
    suspend fun saveNote(on: Boolean, c: NoteChoice) {
        context.notifyStore.edit {
            it[todayOn] = on
            it[noteSize] = c.size.name
            it[noteLook] = c.look.name
            it[noteExtra] = c.extra.name
            it[noteGoal] = c.goal
            it[noteTinted] = c.tinted
        }
    }

    suspend fun sentRiskDate(): String? = context.notifyStore.data.first()[sentRisk]
    suspend fun setSentRiskDate(v: String) { context.notifyStore.edit { it[sentRisk] = v } }
    suspend fun sentShrineWeek(): String? = context.notifyStore.data.first()[sentShrine]
    suspend fun setSentShrineWeek(v: String) { context.notifyStore.edit { it[sentShrine] = v } }
    suspend fun sentMeteor(): String? = context.notifyStore.data.first()[sentMeteor]
    suspend fun setSentMeteor(v: String) { context.notifyStore.edit { it[sentMeteor] = v } }
}
