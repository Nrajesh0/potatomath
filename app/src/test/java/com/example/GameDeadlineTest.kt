package com.example

import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.audio.SoundEffectEngine
import com.example.data.local.NumSparkDatabase
import com.example.data.model.Difficulty
import com.example.data.model.GameMode
import com.example.data.model.OperationType
import com.example.data.repository.NumSparkRepository
import com.example.viewmodel.GameSessionViewModel
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GameDeadlineTest {
    private var now = 0L
    private lateinit var db: NumSparkDatabase
    private lateinit var game: GameSessionViewModel
    private val sound = SoundEffectEngine.enabled

    @Before fun setup() {
        SoundEffectEngine.enabled = false
        db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), NumSparkDatabase::class.java).build()
        game = GameSessionViewModel(NumSparkRepository(db.numSparkDao(), db), nowMs = { now })
    }

    @After fun cleanup() {
        game.viewModelScope.cancel()
        db.close()
        SoundEffectEngine.enabled = sound
    }

    private fun start(mode: GameMode, auto: Boolean = true) {
        game.startSession(mode, Difficulty.EASY, 60, OperationType.ADD, auto)
    }

    private fun typeAnswer() {
        game.uiState.value.currentQuestion.correctAnswer.toString().forEach { game.onDigitPressed(it.toString()) }
    }

    @Test fun lateManualSubmissionCannotBeatDelayedTimer() {
        start(GameMode.SPEED_DRILL, false)
        now = 59999
        typeAnswer()
        now = 60000
        game.onManualSubmit()
        assertEquals(0, game.uiState.value.score)
        assertTrue(game.uiState.value.isFinished)
        assertEquals(60, game.uiState.value.elapsedSeconds)
    }

    @Test fun survivalExpirationCostsOneHeartEvenWithQueuedInput() {
        start(GameMode.SURVIVAL, false)
        typeAnswer()
        now = 9500
        game.onManualSubmit()
        game.onManualSubmit()
        assertEquals(2, game.uiState.value.heartsRemaining)
        assertEquals(1, game.uiState.value.wrongCount)
        assertEquals(0, game.uiState.value.correctCount)
    }

    @Test fun autoSubmitAtDeadlineAndJustBefore() {
        start(GameMode.SPEED_DRILL)
        now = 59999
        typeAnswer()
        assertEquals(1, game.uiState.value.correctCount)
        now = 60000
        typeAnswer()
        assertEquals(1, game.uiState.value.correctCount)
        assertTrue(game.uiState.value.isFinished)
    }

    @Test fun survivalClockRestartsAfterACorrectAnswer() {
        start(GameMode.SURVIVAL)
        now = 9499
        typeAnswer()
        now += 9499
        typeAnswer()
        assertEquals(2, game.uiState.value.correctCount)
        assertEquals(3, game.uiState.value.heartsRemaining)
    }

    @Test fun pausePreservesTimeAndComboThresholds() {
        start(GameMode.SPEED_DRILL)
        repeat(4) { now += 1000; typeAnswer() }
        game.setPaused(true)
        now += 90000
        typeAnswer()
        game.setPaused(false)
        now += 1000
        typeAnswer()
        assertEquals(5, game.uiState.value.correctCount)
        assertEquals(96, game.uiState.value.score)
    }
}
