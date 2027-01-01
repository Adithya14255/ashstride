package com.ashstride.app.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ashstride.app.AshstrideApp
import com.ashstride.app.data.SkyBook
import com.ashstride.app.domain.MeteorRules
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Wakes the app when a meteor shower begins by itself, so the alert is there at its start and not a quarter of an hour into it. */
class MeteorReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as AshstrideApp
        val wait = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                NotificationEngine.meteor(app)
            } catch (e: Exception) {
                // The quarter-hourly check sends it if this could not.
            } finally {
                wait.finish()
            }
        }
    }
}

object MeteorAlarm {
    /** Sets the alarm for the next shower, if it is near. The time is only roughly kept by the phone, which needs no permission. */
    suspend fun set(app: AshstrideApp) {
        val now = System.currentTimeMillis()
        val next = MeteorRules.next(SkyBook(app.db).showers(LocalDate.now().plusDays(2), ZoneId.systemDefault()), now) ?: return
        val alarms = app.getSystemService(AlarmManager::class.java) ?: return
        val pending = PendingIntent.getBroadcast(app, 0, Intent(app, MeteorReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.startMs + 1_000, pending)
    }
}
