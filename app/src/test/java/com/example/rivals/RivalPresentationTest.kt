package com.example.rivals

import org.junit.Assert.*
import org.junit.Test

class RivalPresentationTest {
    @Test fun closedChecksOnlySendAcceptedLinkIdentityAndMuteState() {
        val peer = mapOf("status" to "friend", "linkId" to "a", "name" to "hidden", "muted" to true)
        val state: StateMap = mapOf("enabled" to true, "friends" to listOf(peer))
        assertEquals(listOf(mapOf("id" to "a", "muted" to true)), state.idleHint()["idleLinks"])
        assertTrue((state + ("phase" to "playing")).idleHint().isEmpty())
        assertTrue((state + ("lobbyV1" to true)).idleHint().isEmpty())
        assertTrue((state + ("friends" to listOf(peer + ("status" to "received")))).idleHint().isEmpty())
    }

    @Test fun renewOnlyForRotationPermissionLossNewSessionOrDailyRefresh() {
        val receipt = RivalTokenReceipt(3L, 100L)
        assertFalse(needsTokenRenewal(receipt, 3L, true, 10000L))
        assertTrue(needsTokenRenewal(receipt, 4L, true, 10000L))
        assertTrue(needsTokenRenewal(receipt, 3L, false, 10000L))
        assertTrue(needsTokenRenewal(null, 3L, true, 10000L))
        assertTrue(needsTokenRenewal(receipt, 3L, true, 86400100L))
    }

    @Test fun preserveUnreviewedRemindersAcrossFailedRefreshAndUnrelatedDismissal() {
        val refs = setOf("first", "second")
        assertTrue(handledReminders(refs, emptyList(), emptySet(), false).isEmpty())
        assertEquals(setOf("first"), handledReminders(refs, refs.toList(), setOf("first"), false))
        assertEquals(setOf("second"), handledReminders(refs, listOf("second"), emptySet(), true))
    }

    @Test fun clockRecomputesAfterPauseWithoutReplayingSkippedSeconds() {
        assertEquals(6, rivalSeconds(5001L))
        assertEquals(5, rivalSeconds(5000L))
        assertEquals(1, rivalSeconds(1L))
        assertEquals(0, rivalSeconds(-5000L))
    }

    @Test fun expiredPhasesAndRecapsBackOffOnlyAfterFailure() {
        for (phase in listOf("ready","waiting","invited","playing","countdown","result")) {
            assertEquals(60000L, rivalNextPoll(phase, 2400L, 6, -1L))
            assertEquals(2400L, rivalNextPoll(phase, 2400L, 0, 0L))
            assertEquals(0L, rivalPollWait(phase, 4L, 0L, true, true, true))
        }
        assertEquals(60000L, rivalNextPoll("result", 24000L, 6, 120000L))
    }

    @Test fun displayLeaseExpiresEvenWhenTheLastFrameNeverChanges() {
        assertEquals(0L, rivalScreenHold("ready", 5000L))
        assertEquals(7000L, rivalScreenHold("countdown", 5000L))
        assertEquals(1000L, rivalScreenHold("playing", -1000L))
        assertEquals(0L, rivalScreenHold("playing", -5000L))
    }

    @Test fun connectedIntervalsFallBackAndClockAligns() {
        assertEquals(15000L, rivalWatchInterval("",true,false,3000L))
        assertEquals(1100L, rivalWatchInterval("ready",false,false,1100L))
        assertEquals(9000L, rivalWatchInterval("playing",false,true,3500L))
        assertEquals(3500L, rivalWatchInterval("playing",false,false,3500L))
        assertEquals(1000L, rivalTickDelay(60000L))
        assertEquals(27L, rivalTickDelay(59027L))
        assertEquals(1L, rivalTickDelay(0L))
    }
    @Test fun lobbyTransitionRequiresTheVerifiedLinkAndDropsOldResults() {
        val prior: StateMap = mapOf("phase" to "result","score" to 90, "friends" to listOf(
            mapOf("code" to "111111","status" to "friend","linkId" to "current")))
        val invite: StateMap = mapOf("enabled" to true,"lobbyFrame" to true,"phase" to "invited",
            "frameLink" to "current","opponent" to "111111","id" to "new")
        val next = prior.withRivalReply(invite)
        assertFalse(next.containsKey("score"))
        assertTrue(runCatching { prior.withRivalReply(invite + ("frameLink" to "stale")) }.isFailure)
        assertTrue(runCatching { next.withRivalReply(invite + ("id" to "other")) }.isFailure)
        assertEquals("", next.withRivalReply(mapOf("lobbyCancelled" to true)).text("phase"))
    }

    @Test fun inviteRefreshesOnlySelectedFriend() {
        val peer = mapOf("code" to "111111","linkId" to "edge","status" to "friend")
        val prior: StateMap = mapOf("friends" to listOf(peer, peer + ("code" to "222222")))
        val update: StateMap = mapOf("friends" to listOf(peer + ("alias" to "New")),
            "inviteOnly" to true, "opponent" to "111111", "frameLink" to "edge", "phase" to "waiting")
        val merged = prior.withRivalReply(update)
        assertEquals("New", merged.friendName("111111"))
        assertEquals(2, merged.records("friends").size)
        assertTrue(runCatching { prior.withRivalReply(update + ("frameLink" to "bad")) }.isFailure)
    }

    @Test fun freshRepliesSuppressDuplicateRequestsButNeverHidePushOrDeadline() {
        assertEquals(1090L, rivalPollWait("ready",10L,12000L,true,true,false))
        assertEquals(11990L, rivalPollWait("result",10L,0L,true,true,false))
        assertEquals(0L, rivalPollWait("result",10L,0L,true,true,true))
        assertEquals(0L, rivalPollWait("playing",1L,0L,true,true,false))
        assertEquals(100L, rivalPollWait("countdown",10L,20L,true,true,false))
    }

    @Test fun focusedRepliesRequireSameDuelAndFriendshipAndDropOldGameplay() {
        val prior: StateMap = mapOf("phase" to "playing", "id" to "r", "opponent" to "123456",
            "questions" to listOf(1), "alerts" to true, "friends" to listOf(mapOf(
                "code" to "123456", "linkId" to "l", "status" to "friend")))
        val frame: StateMap = mapOf("frameOnly" to true, "frameLink" to "l",
            "id" to "r","phase" to "result","opponent" to "123456","score" to 4)
        val merged = prior.withRivalReply(frame)
        assertEquals(4, merged.number("score"))
        assertEquals(prior["friends"], merged["friends"])
        assertFalse(merged.containsKey("questions"))
        assertTrue(runCatching { prior.withRivalReply(frame + ("frameLink" to "old")) }.isFailure)
        assertTrue(runCatching { prior.withRivalReply(frame + ("id" to "other")) }.isFailure)
        assertTrue(merged.frameHint("state").isEmpty())
    }

    @Test fun entryShowsStatusBeforeFirstReplyAndNeverOpensWithoutAccess() {
        var taps = 0
        val launch: () -> Unit = { taps++ }
        val connecting = rivalEntry(emptyMap(), true, false, launch)
        assertEquals("Connecting…", connecting.label)
        assertNull(connecting.open)
        assertEquals("Reconnecting…", rivalEntry(emptyMap(), true, true, launch).label)
        assertNull(rivalEntry(mapOf("enabled" to false), true, false, launch).open)
        val enabled = mapOf("enabled" to true)
        assertNull(rivalEntry(enabled, false, false, launch).open)
        rivalEntry(enabled, true, false, launch).open!!.invoke()
        assertEquals(1, taps)
    }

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
        assertEquals(12000L, rivalPollInterval("result", true, true))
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

    @Test fun retryOnlyDropsConfirmedIndicesAndNeverTransfersAnswersToANewRound() {
        val prior: StateMap = mapOf("phase" to "playing", "id" to "first", "index" to 8)
        val pending = listOf(9, 3, 4, 12)
        assertEquals(pending, prior.remainingAnswers(prior, pending))
        assertEquals(listOf(4,12), (prior + ("index" to 10)).remainingAnswers(prior, pending))
        assertTrue((prior + ("id" to "second")).remainingAnswers(prior, pending).isEmpty())
        assertTrue((prior + ("phase" to "result")).remainingAnswers(prior, pending).isEmpty())
        assertThrows(IllegalStateException::class.java) {
            (prior + ("index" to 7)).remainingAnswers(prior, pending)
        }
    }

    @Test fun controlTimeoutsRequestStateWithoutRepeatingTheAction() {
        for (action in listOf("invite", "join", "ready", "cancel", "leave", "accept")) {
            assertTrue(rivalReadBack(action, "deadline-exceeded"))
            assertTrue(rivalReadBack(action, "unavailable"))
            assertFalse(rivalReadBack(action, "permission-denied"))
            assertFalse(rivalReadBack(action, "resource-exhausted"))
        }
        assertFalse(rivalReadBack("answer", "unavailable"))
        assertFalse(rivalReadBack("state", "unavailable"))
    }

    @Test fun aRematchRetainsOnlyThePreviousEarnedRoundForBalanceRefresh() {
        val recap: StateMap = mapOf("phase" to "result", "id" to "old", "reason" to "earned")
        val next: StateMap = mapOf("phase" to "invited", "id" to "new", "previousResult" to recap)
        assertEquals("old", recap.earnedRoundId())
        assertEquals("old", next.earnedRoundId())
        assertEquals("new", next.incomingRef())
        assertEquals("", (next + ("id" to "old")).earnedRoundId())
        assertEquals("", (next + ("phase" to "playing")).earnedRoundId())
        assertEquals("", (next + ("previousResult" to (recap + ("reason" to "left")))).earnedRoundId())
    }
}
