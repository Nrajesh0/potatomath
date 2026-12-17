package com.example.ui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.BuildConfig
import com.example.cloud.UpdatePrompt
import com.example.ui.theme.NumSparkTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w320dp-h568dp-port-xhdpi")
class UpdateReminderDialogTest {
    @get:Rule val ui = createComposeRule()
    private val prompt = UpdatePrompt(BuildConfig.VERSION_CODE + 1L, "Update available", "Try the new version.", 24)
    private val day = 86_400_000L

    private fun choose(label: String) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("update_reminder_test", Context.MODE_PRIVATE)
        prefs.edit().clear().putLong("code", prompt.targetCode).putLong("time", day).commit()
        var dismissed = false
        ui.setContent {
            NumSparkTheme { UpdateReminderDialog(prompt, prefs) { dismissed = true } }
        }
        ui.onNodeWithText("Open Google Play").assertIsDisplayed()
        ui.onNodeWithText(label).assertIsDisplayed().performClick()
        ui.runOnIdle { assertTrue(dismissed) }
    }

    private fun due(at: Long, target: UpdatePrompt = prompt): Boolean {
        val context = ApplicationProvider.getApplicationContext<Context>()
        return target.shouldShow(context.getSharedPreferences("update_reminder_test", Context.MODE_PRIVATE), at)
    }

    @Test fun skipSurvivesCooldownAndClockChangesButAllowsNextVersion() {
        choose("Skip this version")
        assertFalse(due(day * 60))
        assertFalse(due(day - 1))
        assertTrue(due(day, prompt.copy(targetCode = prompt.targetCode + 1)))
    }

    @Test fun maybeLaterStillRemindsAfterOneDay() {
        choose("Maybe later")
        assertFalse(due(day * 2 - 1))
        assertTrue(due(day * 2))
    }
}
