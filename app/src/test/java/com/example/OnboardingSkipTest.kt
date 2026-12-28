package com.example

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.data.local.UserProfileEntity
import com.example.ui.screens.OnboardingTourScreen
import com.example.ui.theme.NumSparkTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h892dp-port-xhdpi")
class OnboardingSkipTest {
    @get:Rule val ui = createComposeRule()

    @Test fun skipAdvancesOnePageAtATimeBeforeAccountHandoff() {
        var completions = 0
        ui.mainClock.autoAdvance = false
        ui.setContent {
            NumSparkTheme {
                OnboardingTourScreen(
                    profile = UserProfileEntity(),
                    onComplete = { _, _, _, _, _, _ -> completions++ }
                )
            }
        }
        for (tag in listOf("tour_next_step_0", "tour_next_step_1", "tour_next_step_2", "tour_key_0")) {
            ui.mainClock.advanceTimeBy(800)
            ui.onNodeWithTag(tag).assertExists()
            ui.runOnIdle { assertEquals(0, completions) }
            ui.onNodeWithTag("tour_skip_btn").performClick()
        }
        ui.runOnIdle { assertEquals(1, completions) }
    }
}
