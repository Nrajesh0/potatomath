package com.example

import com.example.cloud.*
import org.junit.Assert.assertEquals
import org.junit.Test

class OfflineSessionTest {
    @Test fun onlyExistingOwnedSessionsCanSkipTheNetworkCheck() {
        val allowed = mutableListOf<Int>()
        for (mask in 0..31) {
            fun flag(bit: Int) = mask and bit != 0
            if (canResumeLocalSave(flag(1), flag(2), flag(4), flag(8), flag(16))) allowed.add(mask)
        }
        assertEquals(listOf(6, 10, 14), allowed)
    }

    @Test fun onlyConfirmedServerMarkersCanVerifyOrMoveAccounts() {
        val id = "534b4983-d946-4b4e-a237-77d9dbddf104"
        val other = "3d199869-214a-442e-b536-bd1b648300df"
        for (generation in listOf(id, other, null, "", "invalid")) {
            assertEquals(MarkerDecision.Wait, markerDecision(id, generation, true, false))
            assertEquals(MarkerDecision.Wait, markerDecision(id, generation, false, true))
        }
        assertEquals(MarkerDecision.Verified, markerDecision(id, id, false, false))
        assertEquals(MarkerDecision.Moved, markerDecision(id, other, false, false))
        for (generation in listOf(null, "", "invalid")) {
            assertEquals(MarkerDecision.Recheck, markerDecision(id, generation, false, false))
        }
        assertEquals(MarkerDecision.Recheck, markerDecision("invalid", id, false, false))
    }

    @Test fun rateLimitSurvivesListenerRestartAndManualTaps() {
        val window = DeviceRetryWindow()
        window.failed(1000, limited = true)
        assertEquals(59000L, window.waitMillis(2000))
        assertEquals(false, window.request(59999))
        assertEquals(true, window.request(61000))
        assertEquals(false, window.request(61001))
        window.failed(62000, limited = false)
        assertEquals(90000L, window.waitMillis(62000))
        window.verified()
        assertEquals(0L, window.waitMillis(62001))
    }

    @Test fun retriesSlowDownAndStayBounded() {
        assertEquals(listOf(30000L, 90000L, 300000L, 900000L, 900000L), (0..4).map(::deviceRetryDelay))
    }
}
