package com.example

// Only fixed labels cross the reporting boundary. Never attach a cause or user data.
internal enum class ReliabilityIssue {
    BACKUP_REPEATED_FAILURE,
    SAVE_REVIEW_REPEATED,
    RESTORE_FAILED,
    PASSWORD_RESET_FAILED,
    DELETION_CHECK_FAILED,
    DELETION_RECOVERY_FAILED,
    RIVALS_LIVE_REQUEST_FAILURE,
    RIVALS_OFFLINE_DURING_ROUND,
    RIVALS_ANSWERS_UNCONFIRMED
}

internal class ReportGate(
    private val enabled: () -> Boolean,
    private val record: (ReliabilityIssue) -> Unit
) {
    private val sent = mutableSetOf<ReliabilityIssue>()

    @Synchronized
    fun report(issue: ReliabilityIssue) {
        try {
            if (sent.size >= 5 || issue in sent || !enabled()) return
            sent.add(issue)
            record(issue)
        } catch (_: Exception) {
            // Reporting must never change save, account or game behavior.
        }
    }
}

internal object Reliability {
    @Volatile private var gate: ReportGate? = null

    fun start(application: android.app.Application) {
        if (BuildConfig.DEBUG) return
        gate = ReportGate({ CrashPreference.enabled(application) }, CrashReports::record)
    }

    fun report(issue: ReliabilityIssue) {
        gate?.report(issue)
    }
}

// One instance per account view model. No account key or persistence.
internal class SaveSignals(private val report: (ReliabilityIssue) -> Unit = Reliability::report) {
    private var failures = 0
    private var reviewSeen = false

    fun failed(error: Throwable?) {
        if (error is java.util.concurrent.CancellationException) return
        if (++failures == 3) report(ReliabilityIssue.BACKUP_REPEATED_FAILURE)
    }

    fun succeeded() { failures = 0 }

    fun reviewNeeded() {
        if (reviewSeen) report(ReliabilityIssue.SAVE_REVIEW_REPEATED)
        reviewSeen = true
    }
}

internal class DuelSignals(private val report: (ReliabilityIssue) -> Unit = Reliability::report) {
    private var failures = 0

    fun succeeded() { failures = 0 }

    fun failed(live: Boolean, code: String, networkError: Boolean) {
        if (!live || !(networkError || code == "deadline-exceeded" || code == "unavailable" || code == "internal")) {
            failures = 0
            return
        }
        if (++failures == 2) report(ReliabilityIssue.RIVALS_LIVE_REQUEST_FAILURE)
    }
}
