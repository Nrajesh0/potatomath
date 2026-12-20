package com.example

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import com.example.cloud.GiftInbox
import com.example.cloud.InboxGift
import com.example.ui.screens.GiftInboxSheet
import com.example.ui.theme.NumSparkTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h740dp-420dpi")
class GiftInboxUiTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun onlyManualGiftsHaveAClaimButtonAndOfflineDisablesIt() {
        val manual = InboxGift("launch", "r", "Launch day", "Thanks for playing", 2000000000000L,
            false, "ready", 20, 3, "", "")
        val automatic = manual.copy(id = "welcome", title = "Welcome", automatic = true, status = "claimed")
        val offline = mutableStateOf(false)
        var claimed = ""
        ActivityScenario.launch(ComponentActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    NumSparkTheme {
                        GiftInboxSheet(GiftInbox(), listOf(manual, automatic), "Player",
                            if (offline.value) "Offline" else null, {}, { claimed = it.id }, {})
                    }
                }
            }
            compose.onNodeWithTag("claim_launch").assertIsEnabled().performClick()
            compose.runOnIdle { assertEquals("launch", claimed); offline.value = true }
            compose.onNodeWithTag("claim_launch").assertIsNotEnabled()
            compose.onNodeWithText("Added automatically").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("claim_welcome").assertDoesNotExist()
        }
    }
}
