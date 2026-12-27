package com.example.parity

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.NumSparkDatabase
import com.example.data.repository.NumSparkRepository
import com.example.data.model.GameCatalog
import com.example.data.model.GameMode
import com.example.ui.components.LocalBatterySaver
import com.example.ui.components.PipMood
import com.example.ui.screens.signatureRing as newRing
import com.example.ui.theme.NumSparkTheme
import com.example.ui.theme.SurfaceThemePreset
import com.example.viewmodel.*
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.*
import com.example.data.local.CurrencyChangeEventEntity
import com.example.data.local.UserProfileEntity
import kotlinx.coroutines.runBlocking
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w412dp-h892dp-port-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FrameParityTest {
    @get:Rule val ui = createComposeRule()
    private lateinit var host: View
    private var drawn = ""
    private val reference = mutableStateOf(false)
    private val scene = mutableIntStateOf(0)
    private val clock = mutableFloatStateOf(0f)

    private fun render(n: Int, old: Boolean, ms: Long): IntArray {
        ui.waitForIdle()
        ui.mainClock.autoAdvance = false
        ui.runOnUiThread { reference.value = old; scene.intValue = n }
        androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications()
        ui.mainClock.advanceTimeByFrame()
        ui.mainClock.advanceTimeBy(ms)
        ui.waitForIdle()
        return ui.runOnIdle {
            check(drawn == "$n/$old") { "Expected $n/$old but composed $drawn" }
            val image = Bitmap.createBitmap(host.width,host.height,Bitmap.Config.ARGB_8888)
            host.draw(Canvas(image))
            val pixels = IntArray(host.width*host.height)
            image.getPixels(pixels,0,host.width,0,0,host.width,host.height)
            image.recycle()
            check(pixels.any { it != pixels[0] }) { "Blank n=$n old=$old dimensions=${host.width}x${host.height}" }
            pixels
        }
    }

    private fun compare(n: Int, ms: Long): Int {
        val first = render(n,true,ms)
        val second = render(n,false,ms)
        val changed = first.indices.count { first[it] != second[it] }
        Assert.assertEquals("case $n at $ms ms, pixels changed",0,changed)
        return first.contentHashCode()
    }

    @Test fun compareArtwork() {
        val mascots = GameCatalog.mascots
        ui.setContent {
            host = LocalView.current
            Spacer(Modifier.fillMaxSize())
            val n = scene.intValue
            val old = reference.value
            SideEffect { drawn = "$n/$old" }
            if (n >= 0) key(n,old) {
                val i = n % mascots.size
                val id = mascots[i].id
                val mood = PipMood.entries[n%6]
                val ak = listOf("color_default","color_akari_jade","color_akari_indigo","color_akari_plum")[n%4]
                val fr = listOf("color_default","color_aurora_emerald","color_midnight_glacier","color_frost_rose_crystal")[n%4]
                val hat = listOf("hat_none","hat_akari_moon","hat_akari_sakura")[n%3]
                val fx = listOf("fx_akari_lanterns","fx_akari_fireflies","fx_none")[n%3]
                val tap = n%7
                val mod = Modifier.size(if (n%2==0) 192.dp else 76.dp)
                Column(Modifier.fillMaxSize().background(Color.DarkGray)) {
                    Row {
                        if (old) {
                            AkariAvatar(mood,hat,ak,fx,tap,1,true,mod)
                            FreyaAvatar(mood,hat,fr,"fx_none",tap,1,true,mod)
                        } else {
                            com.example.ui.components.AkariAvatar(mood,hat,ak,fx,tap,1,true,mod)
                            com.example.ui.components.FreyaAvatar(mood,hat,fr,"fx_none",tap,1,true,mod)
                        }
                    }
                    val banner = Modifier.fillMaxWidth().height(148.dp)
                    val ring = Modifier.size(88.dp)
                    if (old) {
                        HomeLandscape(id,clock,banner)
                        CompanionLandscape(id,clock,false)
                        Box(ring.signatureRing(id,Color.Red,clock))
                    } else {
                        com.example.ui.screens.HomeLandscape(id,clock,banner)
                        com.example.ui.screens.CompanionLandscape(id,clock,false)
                        Box(ring.newRing(id,Color.Red,clock))
                    }
                }
            }
        }
        val hashes = mutableSetOf<Int>()
        repeat(mascots.size*3) { n ->
            val t = n / mascots.size
            ui.runOnIdle { clock.floatValue = listOf(.02f,.38f,.79f)[t] }
            hashes.add(compare(n,listOf(96L,832L,1872L)[t]))
        }
        Assert.assertEquals(mascots.size*3,hashes.size)
    }

    @Test fun compareGameHud() {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), NumSparkDatabase::class.java).build()
        val vm = GameSessionViewModel(NumSparkRepository(db.numSparkDao(),db))
        fun field(name: String) = GameSessionViewModel::class.java.getDeclaredField(name).apply { isAccessible = true }.get(vm)
        val state = field("_uiState") as MutableStateFlow<GameSessionUiState>
        val progress = field("_survivalProgress") as MutableStateFlow<Float>
        try {
            ui.setContent {
                host = LocalView.current
            Spacer(Modifier.fillMaxSize())
                val n = scene.intValue
                val old = reference.value
            SideEffect { drawn = "$n/$old" }
                if (n >= 0) key(n,old) {
                    val theme = if(n%2==0) SurfaceThemePreset.LIGHT_PAPER else SurfaceThemePreset.DARK_NAVY
                    NumSparkTheme(surfaceThemeId = theme.id) {
                        CompositionLocalProvider(LocalBatterySaver provides true) {
                            if(old) GamePlayScreen(null,vm,80,false,false,"mascot_pip","hat_none","color_default","fx_none",{},{},{},{}, personalBestQpm=37.0)
                            else com.example.ui.screens.GamePlayScreen(null,vm,80,false,false,"mascot_pip","hat_none","color_default","fx_none",{},{},{},{}, personalBestQpm=37.0)
                        }
                    }
                }
            }
            val hashes = mutableSetOf<Int>()
            repeat(12) { n ->
                ui.runOnIdle {
                    baselineProgress = listOf(1f,.3f,.29f)[n/2%3]
                    progress.value = baselineProgress
                    state.value = GameSessionUiState(mode=if(n<6) GameMode.SPEED_DRILL else GameMode.SURVIVAL,
                        remainingSeconds=listOf(60,11,9)[n/2%3],elapsedSeconds=n*4,
                        score=n*10, correctCount=n, triesRemaining=3-n%3,
                        feedbackFlash=listOf(FeedbackFlash.NONE, FeedbackFlash.CORRECT, FeedbackFlash.WRONG)[n/2%3])
                }
                hashes.add(compare(n,320L))
            }
            Assert.assertEquals(12,hashes.size)
            ui.runOnIdle { state.value = GameSessionUiState(mode=GameMode.SPEED_DRILL, remainingSeconds=21) }
            ui.mainClock.advanceTimeBy(96)
            ui.onNodeWithText("0:21").assertIsDisplayed()
            ui.runOnIdle { state.value = state.value.copy(remainingSeconds=9, elapsedSeconds=51) }
            ui.mainClock.advanceTimeBy(96)
            ui.onNodeWithText("0:09").assertIsDisplayed()
            ui.runOnIdle { state.value = state.value.copy(mode=GameMode.SURVIVAL) }
            ui.mainClock.advanceTimeBy(512)
            progress.value = 0.8f
            fun bar(): Float {
                val property = androidx.compose.ui.semantics.SemanticsProperties.ProgressBarRangeInfo
                return ui.onNode(androidx.compose.ui.test.SemanticsMatcher.keyIsDefined(property),useUnmergedTree=true)
                    .fetchSemanticsNode().config[property].current
            }
            val full = render(11,false,128L)
            Assert.assertEquals(.8f,bar(),.001f)
            progress.value = 0.2f
            val low = render(11,false,128L)
            Assert.assertEquals(.2f,bar(),.001f)
            Assert.assertFalse(full.contentEquals(low))
        } finally {
            vm.viewModelScope.cancel()
            db.close()
        }
    }

    @Test fun walletTransitions() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), NumSparkDatabase::class.java).build()
        try {
            val dao = db.numSparkDao()
            dao.upsertProfile(UserProfileEntity(ownerUid="owner",localRevision=7L))
            val ids = List(1601) { "id$it" }.toSet()
            val untouched = CurrencyChangeEventEntity("old","EARN","SESSION",coinsDelta=3,syncStatus="ACCEPTED")
            dao.upsertCurrencyEvents(ids.map { CurrencyChangeEventEntity(it,"EARN","SESSION",coinsDelta=2) } +
                listOf(untouched,untouched.copy(eventId="held",syncStatus="HELD"),
                    untouched.copy(eventId="repeated",syncStatus="HELD"),untouched.copy(eventId="later",syncStatus="PENDING")))
            val clean = dao.reconcileServerWalletAtomically(6L,ids-"id2",setOf("id2"),
                120,0,0,0,20,0,0,0,2,0,"",false,
                resolvedRewardIds=setOf("held","repeated"),duplicateEventIds=setOf("repeated","id1600"),
                expectedOwnerUid="owner")
            Assert.assertFalse(clean)
            val rows = dao.getAllCurrencyEventsOnce().associateBy { it.eventId }
            Assert.assertEquals(untouched,rows["old"])
            Assert.assertEquals(123,dao.getProfileOnce()!!.sparkCoins)
            Assert.assertEquals("PENDING",rows["later"]!!.syncStatus)
            Assert.assertEquals("HELD",rows["id2"]!!.syncStatus)
            Assert.assertEquals("ACCEPTED",rows["held"]!!.syncStatus)
            Assert.assertEquals("ACCEPTED",rows["id800"]!!.syncStatus)
            for (id in listOf("repeated","id1600")) {
                Assert.assertEquals("DUPLICATE_IGNORED",rows[id]!!.syncStatus)
                Assert.assertEquals(0,rows[id]!!.coinsDelta)
            }
            dao.rollbackSpentEventsAtomically(ids,emptySet(),0,0,120,0,0,0,20,0,0,0,expectedOwnerUid="owner")
            Assert.assertEquals(1601,dao.getAllCurrencyEventsOnce().count { it.syncStatus=="REVERTED" })
        } finally { db.close() }
    }
}
