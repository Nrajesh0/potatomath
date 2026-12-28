package com.example

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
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

    @Test fun skipFromReminderOpensAccountWithoutPracticeCredit() {
        reachReminder()
        skip()
        assertAccount()
    }

    @Test fun continueFromReminderStillOffersWarmup() {
        reachReminder()
        ui.onNodeWithTag("tour_next_step_2").performClick()
        ui.mainClock.advanceTimeBy(800)
        ui.onNodeWithTag("tour_key_0").assertExists()
        skip()
        assertAccount()
    }

    private val results = mutableListOf<Pair<String, Boolean>>()

    private fun reachReminder() {
        val account = androidx.compose.runtime.mutableStateOf(false)
        ui.mainClock.autoAdvance = false
        ui.setContent {
            NumSparkTheme {
                if (account.value) {
                    com.example.ui.screens.AuthScreen(
                        profile = UserProfileEntity(), onboarding = true, onBack = {}
                    )
                } else {
                    OnboardingTourScreen(
                        profile = UserProfileEntity(),
                        onComplete = { name, _, _, _, _, _, practiced ->
                            results.add(name to practiced)
                            account.value = true
                        }
                    )
                }
            }
        }
        ui.mainClock.advanceTimeBy(800)
        ui.onNodeWithTag("tour_name_input").performTextInput("Rocket")
        ui.mainClock.advanceTimeBy(100)
        skip()
        ui.onNodeWithTag("tour_next_step_1").assertExists()
        skip()
        ui.onNodeWithTag("tour_next_step_2").assertExists()
        ui.runOnIdle { assertEquals(0, results.size) }
    }

    private fun skip() {
        ui.onNodeWithTag("tour_skip_btn").performClick()
        ui.mainClock.advanceTimeBy(800)
    }

    private fun assertAccount() {
        ui.onNodeWithTag("onboarding_skip").assertExists()
        ui.onNodeWithTag("onboarding_email").assertExists()
        ui.runOnIdle { assertEquals(listOf("Rocket" to false), results) }
    }
}
