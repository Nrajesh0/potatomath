package com.example

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.example.data.local.UserProfileEntity
import com.example.ui.components.StreakDailyPulseCard
import com.example.ui.theme.NumSparkTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-port-xhdpi")
class StreakCardTest {
    @get:Rule val ui = createComposeRule()

    @Test fun showsActualDaysAndSkipsPreviouslyEarnedBonuses() {
        val today = 20000L
        fun profile(days: Int, claimed: String = "") = UserProfileEntity(
            currentStreak = days, lastPlayedEpochDay = today, lastStreakRewardEpochDay = today,
            claimedStreakMilestones = claimed
        )
        val state = mutableStateOf(profile(7))
        ui.setContent {
            NumSparkTheme { StreakDailyPulseCard(state.value, emptyMap(), today) }
        }
        fun expect(label: String) { ui.onNodeWithText(label).assertExists() }
        expect("Day 7 complete")
        expect("Next milestone · Day 14")
        expect("20 gems")
        ui.runOnIdle { state.value = profile(7).copy(lastPlayedEpochDay = today - 1, lastStreakRewardEpochDay = today - 1) }
        expect("Play for +25 coins")
        expect("8")
        expect("14")
        ui.runOnIdle { state.value = profile(14, "14") }
        expect("Day 14 complete")
        expect("Next milestone · Day 30")
        expect("45 gems + 1 streak freeze")
        ui.runOnIdle { state.value = profile(15, "14") }
        for (day in 15..21) expect(day.toString())
        expect("Day 15 complete")
        ui.runOnIdle { state.value = profile(2, "14,30") }
        expect("Next milestone · Day 60")
        expect("75 gems")
        ui.runOnIdle { state.value = profile(99, "14,30,60") }
        expect("Next milestone · Day 100")
        expect("120 gems")
        ui.runOnIdle { state.value = profile(100, "14,30,60,100") }
        expect("100")
        expect("105")
        expect("Milestones complete · Daily rewards continue")
    }
}
