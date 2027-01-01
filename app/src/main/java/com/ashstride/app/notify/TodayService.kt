package com.ashstride.app.notify

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import com.ashstride.app.AshstrideApp
import com.ashstride.app.widget.SkyNow
import com.ashstride.app.widget.Widgets
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Keeps the notification of today's steps up and fresh. It reads the steps when the screen comes on and every minute while it stays
 * on. With the screen off it does nothing at all.
 */
class TodayService : Service() {
    private val scope by lazy { CoroutineScope(SupervisorJob() + Dispatchers.Default + (application as AshstrideApp).calm) }
    private var looking: Job? = null
    private var lastLook = 0L

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> looking?.cancel()
                Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> { looking?.cancel(); lastLook = 0L; look() }
                else -> look()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        running = true
        stay()
        val on = IntentFilter().apply {
            for (a in listOf(Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT, Intent.ACTION_SCREEN_OFF, Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIMEZONE_CHANGED)) addAction(a)
        }
        // Only the phone itself can send these.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) registerReceiver(screen, on, Context.RECEIVER_NOT_EXPORTED) else registerReceiver(screen, on)
        if (getSystemService(PowerManager::class.java)?.isInteractive == true) look()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        stay()
        // Started again by the phone itself after it needed the memory: the switch may have been turned off since.
        scope.launch {
            if (!TodayNote.wanted(applicationContext)) stopSelf()
            // What is stored is shown at once, also when the steps cannot be read just now.
            else SkyNow.read(applicationContext)?.let { TodayNote.show(application as AshstrideApp, it) }
        }
        return START_STICKY
    }

    /** The phone went from light to dark or back: the light round the star is made for one of them. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        scope.launch { SkyNow.read(applicationContext)?.let { TodayNote.show(application as AshstrideApp, it) } }
    }

    override fun onDestroy() {
        running = false
        unregisterReceiver(screen)
        scope.cancel()
        super.onDestroy()
    }

    private fun stay() {
        try {
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
            ServiceCompat.startForeground(this, TodayNote.ID, TodayNote.first(this), type)
        } catch (e: RuntimeException) {
            // This phone does not let it: the notification stays all the same, and the quarter-hourly job looks after it.
            stopSelf()
        }
    }

    private fun look() {
        if (looking?.isActive == true) return
        looking = scope.launch {
            while (true) {
                val wait = lastLook + LEAST_MS - System.currentTimeMillis()
                if (wait <= 0 || wait > LEAST_MS) read()
                delay(EVERY_MS)
            }
        }
    }

    private suspend fun read() {
        lastLook = System.currentTimeMillis()
        val app = application as AshstrideApp
        try {
            val before = SkyNow.read(app)
            app.healthSync.sync(background = true, onlyNews = true)
            val now = SkyNow.read(app) ?: return
            // The widgets and the wallpaper are only drawn again when there is something new to show.
            if (before?.facts?.steps != now.facts.steps || before.today != now.today) Widgets.refresh(app) else TodayNote.show(app, now)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            // What is up stays up; the next look tries again.
        }
    }

    companion object {
        /** Whether it is there, so that the quarter-hourly job starts it only when the phone has put an end to it. */
        @Volatile var running = false
            private set

        /** Switching the screen on and off again and again must not read the steps each time. */
        private const val LEAST_MS = 15_000L
        private const val EVERY_MS = 60_000L
    }
}
