package com.example.rivals

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.ui.theme.*
import com.example.billing.*
import com.example.cloud.RemoteFeatureFlags
import com.example.ui.screens.StoreScreen
import com.example.data.local.UserProfileEntity
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34], qualifiers="w393dp-h873dp-port-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RivalsScreenshotTest {
    @get:Rule val ui = createComposeRule()
    @Test fun light() = render("light", SurfaceThemePreset.LIGHT_PAPER)
    @Test fun dark() = render("dark", SurfaceThemePreset.DARK_NAVY)
    @Test fun lightCoins() = render("light", SurfaceThemePreset.LIGHT_PAPER,"coins")
    @Test fun darkCoins() = render("dark", SurfaceThemePreset.DARK_NAVY,"coins")
    @Test fun lightThemes() = render("light", SurfaceThemePreset.LIGHT_PAPER,null)
    @Test fun darkThemes() = render("dark", SurfaceThemePreset.DARK_NAVY,null)
    private fun render(name:String, theme:SurfaceThemePreset, filter:String?="gems") {
        val prices=mapOf("pack_bundle_starter" to 39,"pack_gems_starter" to 39,"pack_gems_scholar" to 89,"pack_gems_sovereign" to 199,"pack_coins_treasury" to 49)
        val offers=prices.mapValues { (id,p)-> StoreProductOffer(id,"₹$p",true,priceMicros=p*1000000L,currencyCode="INR") }
        lateinit var host:View
        ui.mainClock.autoAdvance=false
        ui.setContent {
            host=LocalView.current
            NumSparkTheme(surfaceThemeId=theme.id){
                StoreScreen(currency=filter,profile=UserProfileEntity(),unlockedRewardIds=emptySet(),todayEpochDay=20820,
                    onBuyOrEquipMascot={},onBuyOrEquipReward={},onBuyStreakFreeze={},onBuyPrestigeStar={},
                    onOpenStudio={},onBack={},isSignedIn=true,
                    billingState=BillingUiState(isBillingReady=true,ordersUnavailable=false,offers=offers),
                    remoteFlags=RemoteFeatureFlags(storeCurrencyPacksEnabled=true))
            }
        }
        fun capture(page:String){
            ui.mainClock.advanceTimeBy(800)
            ui.waitForIdle()
            ui.runOnIdle{
                val bmp=Bitmap.createBitmap(host.width,host.height,Bitmap.Config.ARGB_8888)
                host.draw(Canvas(bmp))
                val dir=File("build/rivals-previews").apply{mkdirs()}
                File(dir,"$name-$page.png").outputStream().use{check(bmp.compress(Bitmap.CompressFormat.PNG,100,it))}
                bmp.recycle()
            }
        }
        capture(filter ?: "featured")
    }
}
