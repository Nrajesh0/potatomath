package com.example

import android.content.Context
import android.os.Looper
import androidx.compose.material3.Text
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SessionHistoryEntity
import com.example.data.model.CompanionFeed
import com.example.data.model.Campaign
import com.example.cloud.backupIdPrefix
import com.example.cloud.pendingSessionHistory
import com.example.cloud.nextSessionCursor
import com.example.ui.components.MascotPath
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import com.example.data.local.CurrencyChangeEventEntity
import com.example.data.local.MemoryFactEntity
import com.example.data.local.MistakeRecordEntity
import com.example.data.local.NumSparkDatabase
import com.example.data.local.UnlockedRewardEntity
import com.example.data.model.FactMasteryTier
import com.example.data.model.MemoryCatalog
import com.example.ui.screens.AudioAdvance
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PerformanceRegressionTest {
    @get:Rule val ui = createComposeRule()

    @Test fun sessionCursorHandlesRepeatedAndBackdatedTimesAndWalletReadsAreSelective() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, NumSparkDatabase::class.java).build()
        try {
            val dao = db.numSparkDao()
            val row = SessionHistoryEntity(timestampMillis = 100L, epochDay = 1, mode = "SPRINT",
                difficulty = "EASY", durationSeconds = 60, totalAnswered = 2, correctCount = 2,
                wrongCount = 0, accuracyPercent = 100, score = 10, qpm = 2.0, maxCombo = 2,
                peakTier = 1, xpEarned = 5, coinsEarned = 2)
            dao.insertSessions(List(1000) { row.copy(timestampMillis = it.toLong()) })
            val cursor = nextSessionCursor(null, dao.pendingSessionHistory(null))
            assertEquals(1000, cursor.count)
            val older = dao.insertSession(row.copy(timestampMillis = 1L))
            val same = dao.insertSession(row.copy(mode = "QUEST"))
            val delta = dao.pendingSessionHistory(cursor)
            assertEquals(listOf(same, older), delta.map { it.id })
            // A failed push must be repeatable. A clean push advances only through rows read.
            assertEquals(delta, dao.pendingSessionHistory(cursor))
            val next = nextSessionCursor(cursor, delta)
            assertEquals(1002, next.count)
            assertTrue(dao.pendingSessionHistory(next).isEmpty())
            assertEquals(next, nextSessionCursor(next, emptyList()))
            assertEquals(1002, dao.pendingSessionHistory(null).size)
            val events = List(1605) { CurrencyChangeEventEntity("event$it", "EARN", "SESSION") }
            dao.upsertCurrencyEvents(events)
            val selected = events.dropLast(3).map { it.eventId }.toSet()
            assertEquals(selected, dao.affectedCurrencyEvents(selected).map { it.eventId }.toSet())
            assertTrue(dao.affectedCurrencyEvents(emptySet()).isEmpty())
            assertFalse(dao.hasTesterEvents())
            dao.upsertCurrencyEvent(events.first().copy(sourceType = "TESTER_COINS"))
            assertTrue(dao.hasTesterEvents())
            assertFalse(dao.hasCreditedPurchases())
            for (status in listOf("CHECKING", "PENDING", "VERIFIED", "REFUNDED")) {
                dao.insertCreditedPurchase(com.example.data.local.CreditedPurchaseEntity(
                    status, "demo", 1, 0, purchaseState = status))
            }
            assertTrue(dao.hasCreditedPurchases())
            assertEquals(setOf("CHECKING", "PENDING"), dao.unsettledPurchases().map { it.tokenHash }.toSet())
            assertEquals(listOf("REFUNDED"), dao.refundedPurchaseHashes())
        } finally { db.close() }
    }

    @Test fun mutedProfilesDoNotWarmSoundSamples() {
        val audio = com.example.audio.SoundEffectEngine
        assertFalse(audio.audible(false, 1f))
        assertFalse(audio.audible(true, 0f))
        assertFalse(audio.audible(true, 0.005f))
        assertTrue(audio.audible(true, 0.006f))
    }

    @Test fun documentIdsUseIdenticalLowercasePrefixes() {
        for (offset in 0..255 step 12) {
            val bytes = ByteArray(32) { (offset + it).toByte() }
            assertEquals(bytes.joinToString("") { "%02x".format(it) }.take(24), backupIdPrefix(bytes))
        }
    }

    @Test fun feedReuseDoesNotExtendClockOrCampaignBoundaries() {
        val feed = CompanionFeed(emptyMap(), fetched = 100_000L)
        assertEquals(20_000L, CompanionFeed.remainingCacheMs(feed, 10_000L, 110_000L))
        assertEquals(0L, CompanionFeed.remainingCacheMs(feed, 30_000L, 110_000L))
        assertEquals(0L, CompanionFeed.remainingCacheMs(feed, 1L, 90_000L))
        val soon = feed.copy(rows = mapOf("a" to Campaign("soon", 1, 112_000L, 150_000L)))
        assertEquals(2000L, CompanionFeed.remainingCacheMs(soon, 10_000L, 110_000L))
        assertEquals(0L, CompanionFeed.remainingCacheMs(soon, 12_000L, 112_000L))
    }

    @Test fun mascotStylesReuseOnlyIdenticalParameters() {
        val art = MascotPath("M0 0L1 1")
        val fill = art.gradient(Color.Red, Color.Blue, 0, 10)
        assertTrue(fill === art.gradient(Color.Red, Color.Blue, 0, 10))
        assertFalse(fill === art.gradient(Color.Red, Color.Blue, 0, 11))
        val edge = art.stroke(2f)
        assertTrue(edge === art.stroke(2f))
        assertFalse(edge === art.stroke(2f, StrokeCap.Round))
    }

    @Test fun failedOpenRetriesOffMainWithoutShowingAnotherSave() {
        val attempts = AtomicInteger()
        ui.setContent {
            LocalSaveGate(open = {
                check(Looper.myLooper() != Looper.getMainLooper())
                if (attempts.incrementAndGet() == 1) throw java.io.IOException("synthetic")
                "Original save"
            }) { Text(it) }
        }
        ui.waitUntil(8000) { ui.onAllNodesWithText("Retry").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("Original save").assertDoesNotExist()
        ui.onNodeWithText("Retry").performClick()
        ui.waitUntil(8000) { ui.onAllNodesWithText("Original save").fetchSemanticsNodes().isNotEmpty() }
        ui.onNodeWithText("Original save").assertIsDisplayed()
        assertEquals(2, attempts.get())
    }

    @Test fun backgroundingCancelsAudioAdvanceUntilResumed() {
        val owner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }
        var advances = 0
        ui.mainClock.autoAdvance = false
        ui.runOnUiThread { owner.lifecycle.currentState = Lifecycle.State.RESUMED }
        ui.setContent { AudioAdvance(true, true, owner.lifecycle) { advances++ } }
        ui.mainClock.advanceTimeBy(320)
        ui.runOnIdle {
            assertEquals(0, advances)
            owner.lifecycle.currentState = Lifecycle.State.STARTED
        }
        ui.mainClock.advanceTimeBy(2000)
        ui.runOnIdle {
            assertEquals(0, advances)
            owner.lifecycle.currentState = Lifecycle.State.RESUMED
        }
        ui.mainClock.advanceTimeBy(2000)
        ui.runOnIdle {
            assertEquals(1, advances)
            owner.lifecycle.currentState = Lifecycle.State.DESTROYED
        }
    }

    @Test fun aggregateCountsMatchDetailedRecordsAndSaveChecks() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, NumSparkDatabase::class.java).build()
        try {
            val dao = db.numSparkDao()
            dao.insertUnlockedReward(UnlockedRewardEntity("mascot_pip"))
            assertFalse(dao.hasProgressRecords("local:private_guest"))
            assertFalse(dao.hasPendingCurrencyEvents())
            val event = CurrencyChangeEventEntity("demo", "EARN", "SESSION")
            dao.upsertCurrencyEvent(event)
            assertTrue(dao.hasProgressRecords("local:private_guest"))
            assertTrue(dao.hasPendingCurrencyEvents())
            dao.upsertCurrencyEvent(event.copy(syncStatus = "ACCEPTED"))
            assertFalse(dao.hasPendingCurrencyEvents())
            dao.clearAllCurrencyEvents()
            assertFalse(dao.hasProgressRecords("local:private_guest"))
            val mistakes = List(2000) {
                MistakeRecordEntity("m$it", it, mastered = it % 3 == 0, missCount = it % 4)
            }
            dao.upsertMistakes(mistakes)
            assertTrue(dao.hasProgressRecords("local:private_guest"))
            assertEquals(mistakes.count { !it.mastered && it.missCount > 0 }, dao.observeActiveMistakeCount().first())
            val facts = List(1000) {
                MemoryFactEntity("f$it", "squares", attempts = 20, correct = 12 + it % 3,
                    streak = (it / 3) % 4, avgResponseMs = listOf(0L, 1L, 1750L, 1751L)[(it / 12) % 4])
            }
            dao.upsertMemoryFacts(facts)
            assertEquals(facts.count { MemoryCatalog.classifyMastery(it) == FactMasteryTier.INSTANT },
                dao.observeInstantFactCount().first())
            dao.clearAllMistakes()
            assertEquals(0, dao.observeActiveMistakeCount().first())
        } finally {
            db.close()
        }
    }
}
