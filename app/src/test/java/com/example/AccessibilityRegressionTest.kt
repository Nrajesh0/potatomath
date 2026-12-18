package com.example

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.example.ui.components.UnifiedResultSummaryScaffold
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.ui.FloatingCapsuleDock
import com.example.ui.components.SegmentedControl
import com.example.ui.screens.SettingsToggleRow
import com.example.ui.screens.settingsSheetScroll
import com.example.ui.theme.NumSparkTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AccessibilityRegressionTest {
    @get:Rule val ui = createComposeRule()

    private fun compact(content: @Composable () -> Unit) {
        ui.setContent {
            NumSparkTheme {
                val density = Density(LocalDensity.current.density, fontScale = 2f)
                CompositionLocalProvider(LocalDensity provides density) {
                    Box(Modifier.width(272.dp)) { content() }
                }
            }
        }
    }

    @Test fun bottomTabsStayReachableAndAnnounceSelection() {
        compact {
            var route by remember { mutableStateOf("home") }
            FloatingCapsuleDock(route) { route = it }
        }
        val tab = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)
        ui.onAllNodes(tab).assertCountEquals(5)
        ui.onNodeWithContentDescription("Train").assertIsSelected()
        for (label in listOf("Quests", "Games", "Stats", "Studio", "Train")) {
            ui.onNodeWithContentDescription(label).assertIsDisplayed()
                .assertWidthIsAtLeast(48.dp).assertHeightIsAtLeast(48.dp)
                .assertIsNotSelected().performClick().assertIsSelected()
            ui.onAllNodes(tab and isSelected()).assertCountEquals(1)
        }
    }

    @Test fun largeLabelsCanScrollAndChangeSelection() {
        val choices = listOf("Featured", "Themes", "Coats")
        compact {
            var choice by remember { mutableStateOf(choices.last()) }
            SegmentedControl(choices, choice, labelFor = { it }, onSelect = { choice = it })
        }
        ui.onNodeWithText("Coats").assertIsSelected().assertIsDisplayed()
        ui.onNodeWithText("Featured").performScrollTo().assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp).performClick().assertIsSelected()
        ui.onNodeWithText("Coats").assertIsNotSelected()
    }

    @Test fun shortSheetScrollsAndTimeActionDoesNotToggleReminder() {
        var changes = 0
        var timeClicks = 0
        compact {
            Column(Modifier.height(180.dp).settingsSheetScroll()) {
                Spacer(Modifier.height(350.dp))
                var enabled by remember { mutableStateOf(true) }
                SettingsToggleRow(Icons.Rounded.NotificationsActive, "Daily Reminder", enabled,
                    { changes++; enabled = it }, "reminder", if (enabled) "9 AM" else null, { timeClicks++ })
            }
        }
        val reminder = ui.onNodeWithText("Daily Reminder")
        reminder.assertIsNotDisplayed()
        ui.onNodeWithTag("setting_time_custom").performScrollTo().assertIsDisplayed().performClick()
        ui.runOnIdle {
            assertEquals(1, timeClicks)
            assertEquals(0, changes)
        }
        reminder.performScrollTo().assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch))
            .assertIsOn().performClick().assertIsOff()
        ui.onNodeWithTag("setting_time_custom").assertDoesNotExist()
        ui.runOnIdle { assertEquals(1, changes) }
    }

    @Test fun compactSummaryScrollsToAllActions() {
        compact {
            UnifiedResultSummaryScaffold(
                kicker = "Training", headline = "Complete", heroGlow = Color.Blue,
                metrics = emptyList(), primaryActionLabel = "Practice Again",
                primaryActionColor = Color.Black, primaryActionContentColor = Color.White,
                onPrimaryAction = {}, secondaryActionLabel = "Notebook", onSecondaryAction = {},
                onShare = {}, modifier = Modifier.height(300.dp),
                supportingContent = { Spacer(Modifier.height(360.dp)) }
            )
        }
        ui.mainClock.advanceTimeBy(1600)
        for (tag in listOf("summary_primary_action", "summary_secondary_action", "summary_share_button")) {
            ui.onNodeWithTag(tag).performScrollTo().assertIsDisplayed()
                .assertHasClickAction().assertHeightIsAtLeast(48.dp)
        }
    }
}
