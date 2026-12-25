package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.data.local.UserProfileEntity
import com.example.data.model.GameCatalog
import com.example.ui.screens.*
import com.example.ui.theme.NumSparkTheme
import com.example.ui.theme.SurfaceThemePreset
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h740dp-port-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class JournalScreenshotTest {
    @get:Rule val ui = createComposeRule()
    @Test fun studio() = render("studio", false)
    @Test fun dark() = render("freya", true)
    @Test @Config(sdk=[34], qualifiers="w320dp-h680dp-port-xhdpi")
    fun compact() = render("rook", false)
    private fun render(name:String, dark:Boolean) {
        lateinit var host: View
        val ids = setOf("mascot_pip", "mascot_mochi", "mascot_kibo", GameCatalog.FROST_QUEEN_MASCOT_ID)
        val profile = UserProfileEntity(displayName = "Rajesh", mascotBondXp = 543, soundEnabled = false,
            equippedMascotId = if (dark) GameCatalog.FROST_QUEEN_MASCOT_ID else "mascot_pip")
        ui.mainClock.autoAdvance = false
        ui.setContent {
            host = LocalView.current
            NumSparkTheme(surfaceThemeId = SurfaceThemePreset.entries.first { it.isDark == dark }.id) {
                Surface(Modifier.fillMaxSize()) {
                    VaultProfileScreen(
                        profile = profile, unlockedRewardIds = ids, onBuyOrEquipMascot = {},
                        onBuyOrEquipReward = {}, onBuyStreakFreeze = {}, onBuyPrestigeStar = {},
                        onUpdateDisplayName = {}, onOpenSettings = {})
                }
            }
        }
        ui.mainClock.advanceTimeBy(1000)
        if (name != "studio") {
            ui.onNodeWithTag("studio_journal").performClick()
            ui.mainClock.advanceTimeBy(1200)
            ui.onNodeWithTag("journal_list").assertIsDisplayed()
            ui.onNodeWithTag("journal_pick_" + profile.equippedMascotId).assertIsDisplayed()
        }
        ui.runOnIdle {
            val bitmap = Bitmap.createBitmap(host.width, host.height, Bitmap.Config.ARGB_8888)
            host.draw(Canvas(bitmap))
            val dir = File("build/journal-previews").apply { mkdirs() }
            File(dir, "$name.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
        }
    }
}