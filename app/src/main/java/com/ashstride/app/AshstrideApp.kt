package com.ashstride.app

import android.app.Application
import android.util.Log
import androidx.room.Room
import com.ashstride.app.data.db.AshDatabase
import com.ashstride.app.notify.NotificationEngine
import com.ashstride.app.notify.ReminderScheduler
import com.ashstride.app.sync.HealthSync
import com.ashstride.app.sync.SyncScheduler
import com.ashstride.app.ui.AppModel
import kotlinx.coroutines.CoroutineExceptionHandler

open class AshstrideApp : Application() {
    val db: AshDatabase by lazy {
        Room.databaseBuilder(this, AshDatabase::class.java, "ashstride.db")
            .addMigrations(AshDatabase.MIGRATION_1_2)
            .build()
    }
    open val healthSync: HealthSync by lazy { HealthSync(this, db) }
    val model: AppModel by lazy { AppModel(this) }

    /** What to do when something goes wrong. */
    protected open fun watch() = Again.watch(this)

    /** Something failed that the app can go on without. */
    open fun failed(e: Throwable) { Log.w("Astride", "Went on without it", e) }

    /** For work of the app itself: one failure must not end everything else. */
    val calm = CoroutineExceptionHandler { _, e -> failed(e) }

    override fun onCreate() {
        super.onCreate()
        // The small process that only opens the app again needs nothing of this.
        if (getProcessName().endsWith(":again")) return
        watch()
        SyncScheduler.schedule(this)
        NotificationEngine.ensureChannels(this)
        ReminderScheduler.schedule(this)
    }
}
