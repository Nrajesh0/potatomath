package com.example.ui.components

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.data.local.PracticeDay
import com.example.ui.theme.NumSparkTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private val history = listOf(
    PracticeDay(93, 2, 1, 1, 4.0),
    PracticeDay(94, 10, 8, 1, 10.0),
    PracticeDay(100, 90, 90, 60, 600.0)
)

class PracticeWindowTest {
    @Test fun weightsByQuestionsAndRunsAndKeepsGaps() {
        val window = practiceWindow(history, 100, 7, PracticeMetric.ACCURACY)
        assertEquals(98.0, window.current!!, 0.001)
        assertEquals(50.0, window.previous!!, 0.001)
        assertEquals(61L, window.runs)
        assertEquals(2, window.activeDays)
        assertEquals(listOf(80.0, null, null, null, null, null, 100.0), window.bars)
        assertEquals(10.0, practiceWindow(history, 100, 7, PracticeMetric.PACE).current!!, 0.001)
    }

    @Test fun boundariesAndMissingBaselines() {
        for (days in listOf(7, 30, 90)) {
            val rows = listOf(100L - 2*days, 101L - 2*days, 100L - days, 101L - days, 100L, 101L)
                .map { PracticeDay(it, 5, 0, 1, 0.0) }
            val w = practiceWindow(rows, 100, days, PracticeMetric.VOLUME)
            assertEquals(10.0, w.current!!, 0.001)
            assertEquals(10.0, w.previous!!, 0.001)
            assertEquals(10.0, w.bars.filterNotNull().sum(), 0.001)
            assertNull(practiceWindow(emptyList(), 100, days, PracticeMetric.PACE).current)
            assertNull(practiceWindow(listOf(history.last()), 100, days, PracticeMetric.PACE).previous)
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w320dp-h700dp-320dpi")
class PracticeTrendsUiTest {
    @get:Rule val ui = createComposeRule()

    @Test fun switchesWindowsAndMetricsOnCompactScreen() {
        ui.setContent { NumSparkTheme { PracticeTrendsCard(history, 100) } }
        ui.onNodeWithText("10.0 QPM").assertIsDisplayed()
        ui.onNodeWithTag("trend_ACCURACY").performClick()
        ui.onNodeWithText("98.0%").assertIsDisplayed()
        ui.onNodeWithTag("period_30").performClick()
        ui.onNodeWithText("3-day groups").assertIsDisplayed()
        ui.onNodeWithTag("period_90").performClick()
        ui.onNodeWithTag("trend_VOLUME").performClick()
        ui.onNodeWithText("102").assertIsDisplayed()
        ui.onNodeWithText("9-day groups").assertIsDisplayed()
    }
}
