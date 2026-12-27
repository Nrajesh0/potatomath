package com.example.parity

import android.content.Context
import android.media.SoundPool
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import androidx.test.core.app.ApplicationProvider
import com.example.audio.SoundEffectEngine
import com.example.data.model.Difficulty
import com.example.ui.components.LocalBatterySaver
import com.example.ui.screens.TargetMatrixScreen
import com.example.ui.theme.NumSparkTheme
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], qualifiers="w412dp-h892dp-port-xhdpi")
class InteractionAuditTest {
    @get:Rule val ui = createComposeRule()

    @Test fun matrixTileReturnsToOriginalSizeAfterDeselection() {
        val sound = SoundEffectEngine.enabled
        SoundEffectEngine.enabled = false
        try {
            ui.setContent {
                NumSparkTheme {
                    CompositionLocalProvider(LocalBatterySaver provides true) {
                        TargetMatrixScreen(Difficulty.EASY,0,"mascot_pip","hat_none","color_default","fx_none",
                            false,false,{},{},{ _,_,_,_,_,_,_,_,_,_,_ -> error("early finish") },{})
                    }
                }
            }
            ui.waitForIdle()
            val tile = ui.onNodeWithTag("matrix_tile_0",useUnmergedTree=true)
            fun width() = tile.fetchSemanticsNode().boundsInRoot.width
            val original = width()
            tile.assertIsDisplayed().performClick()
            ui.mainClock.advanceTimeBy(640)
            Assert.assertEquals(original*.93f,width(),1.5f)
            tile.performClick()
            ui.mainClock.advanceTimeBy(640)
            Assert.assertEquals(original,width(),1.5f)
        } finally { SoundEffectEngine.enabled = sound }
    }

    @Test fun mascotSoundSwitchesAndReuse() {
        val audio = SoundEffectEngine
        val oldEnabled = audio.enabled
        val oldVolume = audio.sfxVolume
        val oldVoices = audio.mascotVoicesEnabled
        val pool = SoundPool.Builder().setMaxStreams(4).build()
        val dir = File(ApplicationProvider.getApplicationContext<Context>().cacheDir,"audit76").apply { mkdirs() }
        val method = audio.javaClass.getDeclaredMethod("loadMascotSamples",SoundPool::class.java,File::class.java,String::class.java)
        method.isAccessible = true
        val clips = audio.javaClass.getDeclaredField("clipIds").apply { isAccessible=true }.get(audio) as MutableMap<String,Int>
        val loaded = audio.javaClass.getDeclaredField("loadedMascots").apply { isAccessible=true }.get(audio) as MutableSet<String>
        val id = "mascot_pip"
        fun load() { method.invoke(audio,pool,dir,id) }
        try {
            audio.enabled = false
            audio.sfxVolume = 1f
            load()
            Assert.assertTrue(clips.isEmpty())
            audio.enabled = true
            audio.sfxVolume = 0f
            load()
            Assert.assertTrue(clips.isEmpty())
            audio.sfxVolume = .85f
            audio.mascotVoicesEnabled = false
            load()
            Assert.assertEquals(setOf("unlock_$id"),clips.keys.toSet())
            Assert.assertFalse(id in loaded)
            val unlock = clips["unlock_$id"]
            audio.mascotVoicesEnabled = true
            load()
            Assert.assertTrue(id in loaded)
            Assert.assertEquals(4,clips.size)
            Assert.assertEquals(unlock,clips["unlock_$id"])
            val ready = clips.toMap()
            load()
            Assert.assertEquals(ready,clips.toMap())
            Assert.assertTrue(ready.keys.all { File(dir,"$it.wav").length()>64 })
        } finally {
            audio.enabled = oldEnabled
            audio.sfxVolume = oldVolume
            audio.mascotVoicesEnabled = oldVoices
            loaded.remove(id)
            clips.clear()
            pool.release()
        }
    }
}
