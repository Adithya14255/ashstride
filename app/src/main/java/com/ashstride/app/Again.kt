package com.ashstride.app

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Process
import kotlin.system.exitProcess

/**
 * If something goes wrong on a page, Android closes the whole app. This opens it again on Home instead, once: when it goes wrong again
 * within a minute, the app closes as usual, so it can never go round in circles.
 */
object Again {
    const val TOLD = "again"
    private const val STORE = "again"
    private const val AT = "at"
    private const val PAUSE_MS = 60_000L
    private var seen = 0

    fun watch(app: Application) {
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) { seen++ }
            override fun onActivityStopped(activity: Activity) { seen-- }
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
        val usual = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, fault ->
            val opened = try { seen > 0 && open(app, System.currentTimeMillis()) } catch (e: Throwable) { false }
            if (opened) { Process.killProcess(Process.myPid()); exitProcess(10) } else usual?.uncaughtException(thread, fault)
        }
    }

    /** Opens the app anew, unless it did so a moment ago. Says whether it did. */
    internal fun open(context: Context, now: Long): Boolean {
        val store = context.getSharedPreferences(STORE, Context.MODE_PRIVATE)
        if (now - store.getLong(AT, 0L) in 0 until PAUSE_MS) return false
        // Written at once: a moment later this process is gone.
        if (!store.edit().putLong(AT, now).commit()) return false
        context.startActivity(Intent(context, AgainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        return true
    }
}

/** Lives in a process of its own, which goes on when that of the app has ended, and does nothing but open the app. */
class AgainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(Intent(this, MainActivity::class.java).putExtra(Again.TOLD, true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        finish()
    }
}
