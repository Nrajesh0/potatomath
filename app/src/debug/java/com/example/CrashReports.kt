package com.example

// Debug shares the developer package name but has no Crashlytics runtime.
internal object CrashReports {
    fun start(enabled: Boolean) = Unit
    fun localOpenFailed(context: android.content.Context) = Unit
}
