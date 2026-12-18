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
