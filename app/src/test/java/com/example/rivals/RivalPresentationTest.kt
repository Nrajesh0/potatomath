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

    @Test fun accuracyPenaltyAndHistoryUseTheChosenRules() {
        val result = mapOf("index" to 5, "score" to -5, "seconds" to 90, "format" to "Accuracy")
        assertEquals(2, result.correctCount())
        assertTrue(result.rules().contains("90s"))
    }

    @Test fun onlyIncomingRequestsCanBeNotificationDestinations() {
        val lobby: StateMap = mapOf("friends" to listOf(mapOf("status" to "received", "linkId" to "request")))
        assertEquals("request", lobby.incomingRef())
        assertEquals("duel", (lobby + mapOf("phase" to "invited", "id" to "duel")).incomingRef())
        assertEquals("", mapOf("phase" to "waiting", "id" to "outgoing").incomingRef())
    }

    @Test fun incomingRequestsSurviveAnotherInviteAndRespectMute() {
        val lobby: StateMap = mapOf("phase" to "invited", "id" to "match", "friends" to listOf(
            mapOf("status" to "received", "linkId" to "first"),
            mapOf("status" to "received", "linkId" to "second"),
            mapOf("status" to "received", "linkId" to "muted", "muted" to true),
            mapOf("status" to "sent", "linkId" to "outgoing")
        ))
        assertEquals(listOf("match","first","second"),lobby.incomingRefs())
    }

    @Test fun twoPlayerStatsHandleZeroAndMissingPeerData() {
        val result: StateMap = mapOf("index" to 3, "correct" to 2, "rivalIndex" to 0, "rivalCorrect" to 0)
        assertEquals("67%", result.stats(true)?.accuracy)
        assertEquals(1, result.stats(true)?.mistakes)
        assertEquals("—", result.stats(false)?.accuracy)
        assertNull((result - "rivalIndex").stats(false))
    }

    @Test fun nicknamesAndMuteApplyToTheSelectedFriend() {
        val friend = mapOf("code" to "123456", "status" to "friend", "name" to "Neha")
        val other = friend + mapOf("code" to "654321","muted" to true,"alias" to "Ace")
        val duel: StateMap = mapOf("phase" to "invited","id" to "match","opponent" to "123456","friends" to listOf(other,friend))
        assertEquals("Neha",duel.friendName())
        assertEquals("Ace",duel.friendName("654321"))
        assertEquals("match",duel.incomingRef())
        assertEquals("",(duel + ("opponent" to "654321")).incomingRef())
    }

    @Test fun recapExpiresOnRemovalOrNewInviteButNotIdleRefresh() {
        val friend = mapOf("code" to "123456", "status" to "friend","linkId" to "active")
        val idle: StateMap = mapOf("enabled" to true,"friends" to listOf(friend))
        val result = idle + mapOf("phase" to "result","opponent" to "123456","score" to 15)
        assertEquals(result,result.keepOpenRecap(idle))
        for (next in listOf(idle - "friends",idle + ("phase" to "invited"),idle + ("enabled" to false),
            idle + ("friends" to listOf(friend + ("linkId" to "new"))))) {
            assertEquals(next,result.keepOpenRecap(next))
        }
    }

    @Test fun recapChecksForInvitesAndYieldsToAnIncomingDuel() {
        assertEquals(2400L, rivalPollInterval("result", true, true))
        assertEquals(40000L, rivalPollInterval("result", false, true))
        val recap = state + mapOf("phase" to "result", "id" to "old", "opponent" to "456123")
        val incoming = recap + mapOf("enabled" to true, "phase" to "invited", "id" to "new")
        assertEquals(incoming, recap.keepOpenRecap(incoming))
    }

    @Test fun activeRetriesRespectTheClockAndKeepLobbyBackoff() {
        assertEquals(4000L, rivalNextPoll("playing",3500L,6,20000L))
        assertEquals(180L, rivalNextPoll("countdown",5000L,3,100L))
        assertEquals(60000L, rivalNextPoll("",12000L,6,0L))
        assertEquals("", rivalProblem("answer","unavailable","",1))
        assertTrue(rivalProblem("state","unavailable","",2).contains("Reconnecting"))
        assertEquals("Invitation expired.", rivalProblem("join","failed-precondition","Invitation expired.",1))
        assertTrue(rivalProblem("invite","unavailable","",1).contains("invitation"))
    }
}
