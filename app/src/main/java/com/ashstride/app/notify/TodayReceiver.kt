package com.ashstride.app.notify

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.ashstride.app.AshstrideApp
import com.ashstride.app.widget.SkyNow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** Brings the notification of today's steps back: after it was swiped away, after the phone was started, and after an update of the app. */
class TodayReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as AshstrideApp
        val fromAfar = when (intent.action) {
            SWIPED -> false
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED -> true
            else -> return
        }
        val wait = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                if (fromAfar) TodayNote.begin(app, fromAfar = true) else SkyNow.read(app)?.let { TodayNote.show(app, it) }
            } catch (e: Exception) {
                // The quarter-hourly job puts it up.
            } finally {
                wait?.finish()
            }
        }
    }

    companion object {
        const val SWIPED = "com.ashstride.app.TODAY_SWIPED"
    }
}
