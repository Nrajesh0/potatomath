package com.example

import com.google.firebase.crashlytics.FirebaseCrashlytics
import java.util.concurrent.atomic.AtomicBoolean

internal object CrashReports {
    fun record(issue: ReliabilityIssue) {
        FirebaseCrashlytics.getInstance().recordException(IllegalStateException(issue.name))
    }

    private val reported = AtomicBoolean()

    fun start(enabled: Boolean) {
        val sdk = FirebaseCrashlytics.getInstance()
        sdk.setCustomKey("edition", BuildConfig.BUILD_TYPE)
        // Never enable automatic collection. Decide about the previous session only.
        handlePendingReports(enabled, sdk::sendUnsentReports, sdk::deleteUnsentReports)
    }

    fun localOpenFailed(context: android.content.Context) {
        runCatching {
            if (CrashPreference.enabled(context) && reported.compareAndSet(false, true)) {
                // Never include the database exception, path or account identifier.
                FirebaseCrashlytics.getInstance().recordException(
                    IllegalStateException("Local progress could not be opened")
                )
            }
        }
    }
}
