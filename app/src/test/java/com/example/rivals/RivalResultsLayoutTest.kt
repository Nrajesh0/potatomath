package com.example.rivals

import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.ui.theme.NumSparkTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h640dp-port-xhdpi")
class RivalResultsLayoutTest {
    @get:Rule val ui = createComposeRule()

    @Test fun backButtonStaysVisibleWhileReviewingAnswers() {
        var returned = false
        val result: StateMap = mapOf(
            "id" to "test", "phase" to "result", "reason" to "earned",
            "index" to 20, "correct" to 20, "rivalIndex" to 20, "rivalCorrect" to 20,
            "score" to 40, "rival" to 40,
            "review" to List(20) { mapOf("question" to "1 + 1", "answer" to 2, "selected" to 2) }
        )
        ui.setContent {
            NumSparkTheme {
                RivalScreen(result, 0L, false, "", "result", "", {}, { returned = true }, { _, _ -> }, {}, {})
            }
        }
        val back = ui.onNodeWithText("Back to friends")
        back.assertIsDisplayed().assertHeightIsAtLeast(52.dp)
        val initial = back.fetchSemanticsNode().boundsInRoot
        ui.onNodeWithText("Review answers").performScrollTo().performClick()
        ui.onNodeWithText("Invite to rematch").performScrollTo().assertIsDisplayed()
        assertEquals(initial, back.fetchSemanticsNode().boundsInRoot)
        back.assertIsDisplayed().assertHeightIsAtLeast(52.dp).performClick()
        ui.runOnIdle { assertTrue(returned) }
    }
}
