package com.example

import android.app.Application
import android.content.Context

class PotatoApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        Reliability.start(this)
        // Decide once per process, including launches for background work.
        runCatching { CrashReports.start(CrashPreference.enabled(this)) }
    }
}

object CrashPreference {
    private fun prefs(context: Context) =
        context.getSharedPreferences("device_diagnostics", Context.MODE_PRIVATE)

    fun enabled(context: Context) = prefs(context).getBoolean("share_reports", false)

    fun set(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("share_reports", enabled).apply()
    }
}

internal fun handlePendingReports(enabled: Boolean, send: () -> Unit, discard: () -> Unit) {
    if (enabled) send() else discard()
}
