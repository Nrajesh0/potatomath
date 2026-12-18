package com.example

import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CancellationException

class ReliabilityTest {
    @Test fun consentRevocationDeduplicationAndBudget() {
        var consent = false
        val recorded = mutableListOf<ReliabilityIssue>()
        val gate = ReportGate({ consent }) { recorded.add(it) }
        val issues = ReliabilityIssue.values()
        gate.report(issues[0])
        assertTrue(recorded.isEmpty())
        consent = true
        repeat(30) { gate.report(issues[0]) }
        consent = false
        gate.report(issues[1])
        assertEquals(listOf(issues[0]), recorded)
        consent = true
        issues.forEach(gate::report)
        assertEquals(issues.take(5), recorded)
    }

    @Test fun throwingPreferenceAndReporterAreIsolated() {
        val issue = ReliabilityIssue.RESTORE_FAILED
        ReportGate({ error("storage") }) { fail() }.report(issue)
        var attempts = 0
        val gate = ReportGate({ true }) { attempts++; error("SDK") }
        repeat(2) { gate.report(issue) }
        assertEquals(1, attempts)
    }

    @Test fun backupRetryAndFirstSaveChoiceStayQuiet() {
        val events = mutableListOf<ReliabilityIssue>()
        val signals = SaveSignals { events.add(it) }
        signals.reviewNeeded()
        repeat(2) { signals.failed(Exception("PRIVATE")) }
        signals.failed(CancellationException())
        signals.succeeded()
        repeat(2) { signals.failed(null) }
        assertTrue(events.isEmpty())
        signals.failed(null)
        signals.failed(null)
        signals.reviewNeeded()
        SaveSignals { events.add(it) }.reviewNeeded()
        assertEquals(listOf(ReliabilityIssue.BACKUP_REPEATED_FAILURE,
            ReliabilityIssue.SAVE_REVIEW_REPEATED), events)
    }

    @Test fun liveFailuresExcludeLobbyStaleControlsAndRecoveredRequests() {
        val events = mutableListOf<ReliabilityIssue>()
        val signals = DuelSignals { events.add(it) }
        repeat(4) { signals.failed(false, "unavailable", false) }
        signals.failed(true, "unavailable", false)
        signals.failed(true, "failed-precondition", false)
        signals.failed(true, "", true)
        signals.succeeded()
        signals.failed(true, "deadline-exceeded", false)
        assertTrue(events.isEmpty())
        signals.failed(true, "", true)
        signals.failed(true, "internal", false)
        assertEquals(listOf(ReliabilityIssue.RIVALS_LIVE_REQUEST_FAILURE), events)
    }
}
