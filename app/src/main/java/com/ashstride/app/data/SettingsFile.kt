package com.ashstride.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import kotlin.properties.ReadOnlyProperty
import kotlin.reflect.KProperty
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** A file of settings. One the phone has damaged begins anew: without that the app could never open again; steps, XP and badges are kept elsewhere. */
internal fun settingsFile(name: String): ReadOnlyProperty<Context, DataStore<Preferences>> = object : ReadOnlyProperty<Context, DataStore<Preferences>> {
    private val file = preferencesDataStore(name, ReplaceFileCorruptionHandler { emptyPreferences() })
    private var turns: TakingTurns? = null

    override fun getValue(thisRef: Context, property: KProperty<*>): DataStore<Preferences> =
        synchronized(this) { turns ?: TakingTurns(file.getValue(thisRef, property)).also { turns = it } }
}

/**
 * Whoever begins to listen and whoever writes take turns. DataStore 1.1 lets both happen at once, and then a listener can be given the old
 * value as if it were the new one and is never told of the new one: a page or the notification would keep showing what is no longer true.
 */
internal class TakingTurns(private val file: DataStore<Preferences>) : DataStore<Preferences> {
    private val turn = Mutex()

    override val data: Flow<Preferences> = flow {
        turn.lock()
        var mine = true
        fun done() { if (mine) { mine = false; turn.unlock() } }
        try {
            file.data.collect { done(); emit(it) }
        } finally {
            done()
        }
    }

    override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences = turn.withLock { file.updateData(transform) }
}
