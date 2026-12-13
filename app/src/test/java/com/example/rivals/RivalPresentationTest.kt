package com.example.rivals

import org.junit.Assert.*
import org.junit.Test

class RivalPresentationTest {
    private val state: StateMap = mapOf("code" to "123456", "friends" to listOf(
        mapOf("code" to "214365", "status" to "sent"),
        mapOf("code" to "365214", "status" to "received"),
        mapOf("code" to "456123", "status" to "friend")
    ))

    @Test fun onlyNewSixDigitCodesEnableSend() {
        for (code in listOf("", "12345", "012345", "123456", "214365", "365214", "456123", "8675309", "abc456")) {
            assertFalse(code, state.canRequest(code))
        }
        assertTrue(state.canRequest("654321"))
    }

    @Test fun accuracyMatchesServerScoringIncludingNegativeScores() {
        for (total in 0..60) for (correct in 0..total) {
            val result: StateMap = mapOf("index" to total.toLong(), "score" to 2 * correct - (total - correct))
            assertEquals(correct, result.correctCount())
        }
    }
}
