package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.View
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performClick
import com.example.ui.theme.NumSparkTheme
import java.io.File
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// Only the CI preview job opts in. No authentication, invitations or live data.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h892dp-port-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SignupPreviewTest {
    @get:Rule val ui = createComposeRule()

    @Test fun one() = render(1)
    @Test fun two() = render(2)
    @Test fun three() = render(3)
    @Test fun four() = render(4)
    @Test fun five() = render(5)
    private fun render(choice: Int) {
        lateinit var host: View
        ui.mainClock.autoAdvance = false
        ui.setContent {
            host = LocalView.current
            NumSparkTheme {
                com.example.ui.screens.AuthScreen(
                    profile = com.example.data.local.UserProfileEntity(onboardingCompleted = true, currentStreak = 1, level = choice),
                    onboarding = true, onBack = {}
                )
            }
        }
        ui.mainClock.advanceTimeBy(760)
        ui.waitForIdle()
        ui.onNodeWithText("Sign in").assertIsDisplayed()
        ui.runOnIdle {
            val bitmap = Bitmap.createBitmap(host.width, host.height, Bitmap.Config.ARGB_8888)
            host.draw(Canvas(bitmap))
            File("build/signup$choice.png").outputStream().use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            bitmap.recycle()
        }
    }
}
