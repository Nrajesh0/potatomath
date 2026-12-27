package com.example.ui.screens

import com.example.data.model.GameCatalog
import org.junit.Assert.assertEquals
import org.junit.Test
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h800dp-port-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class BondWorldTest {
    @get:Rule val ui = createComposeRule()

    @Test fun switchingCompanionsRedrawsBothSurfaces() {
        val id = mutableStateOf(GameCatalog.FROST_QUEEN_MASCOT_ID)
        val clock = mutableFloatStateOf(.25f)
        lateinit var view: View
        ui.setContent {
            view = LocalView.current
            Column {
                HomeLandscape(id.value, clock, Modifier.fillMaxWidth().height(148.dp))
                CompanionLandscape(id.value, clock, banner = false)
            }
        }
        fun capture(next: String): Pair<Int, Int> {
            ui.runOnIdle { id.value = next }
            ui.waitForIdle()
            return ui.runOnIdle {
                val image = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                view.draw(Canvas(image))
                fun sample(start: Int, end: Int): Int {
                    val density = view.resources.displayMetrics.density
                    var result = 1
                    for (y in (start*density).toInt() until (end*density).toInt() step 8) {
                        for (x in 0 until image.width step 8) result = 31*result + image.getPixel(x, y)
                    }
                    return result
                }
                val hashes = sample(38, 122) to sample(190, 390)
                image.recycle()
                hashes
            }
        }
        val freya = capture(GameCatalog.FROST_QUEEN_MASCOT_ID)
        val renders = GameCatalog.mascots.map { capture(it.id) }
        assertEquals(renders.size, renders.map { it.first }.distinct().size)
        assertEquals(renders.size, renders.map { it.second }.distinct().size)
        capture(GameCatalog.REI_MASCOT_ID)
        assertEquals(freya, capture(GameCatalog.FROST_QUEEN_MASCOT_ID))
    }

    @Test fun runeBondMilestones() {
        val id = GameCatalog.RUNE_MASCOT_ID
        assertEquals(com.example.BuildConfig.DEVELOPER_FEATURES, GameCatalog.mascots.any { it.id == id })
        if (!com.example.BuildConfig.DEVELOPER_FEATURES) return
        assertEquals(BondWorld.PINES, skyFor(id))
        assertEquals(listOf(1, 3, 4, 8, 10), bondGifts(id).map { it.level })
        assertEquals("Guardian of the Pines", bondGifts(id).first { it.level == 8 }.title)
    }

    @Test fun everyInstalledCompanionHasItsOwnLevelTenWorld() {
        val worlds = GameCatalog.mascots.map { skyFor(it.id) }
        assertEquals(worlds.size, worlds.distinct().size)
        assertEquals(BondWorld.values().filter { it != BondWorld.PINES || com.example.BuildConfig.DEVELOPER_FEATURES }.toSet(), worlds.toSet())
        assertEquals(10, LANDSCAPE_LEVEL)
        assertEquals(BondWorld.VOID, skyFor(GameCatalog.REI_MASCOT_ID))
        assertEquals(BondWorld.ICE, skyFor(GameCatalog.FROST_QUEEN_MASCOT_ID))
    }
}
