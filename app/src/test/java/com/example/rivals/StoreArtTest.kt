package com.example.ui.screens
import com.example.billing.*
import com.example.cloud.RemoteFeatureFlags
import com.example.data.local.UserProfileEntity
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.*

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
@Config(sdk = [34], qualifiers = "w412dp-h940dp-port-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class StoreArtTest {
    @get:Rule val ui = createComposeRule()

    @Test(timeout=60000) fun light() = render(false)
    @Test(timeout=60000) fun dark() = render(true)
    private fun render(dark:Boolean) {
        assumeTrue(System.getenv("STORE_PREVIEWS")=="true")
        val folder=File("build/store-art").apply { mkdirs() }
        val offers=StorePackCatalog.packs.zip(listOf(39,39,89,199,49)).associate { (p,n)-> p.productId to StoreProductOffer(p.productId,"₹$n",true,priceMicros=n*1000000L,currencyCode="INR") }
        lateinit var host:View
        ui.mainClock.autoAdvance=false
        ui.setContent {
            host=LocalView.current
            NumSparkTheme(surfaceThemeId=if(dark) "dark" else "light", darkThemeFallback=dark) {
                StoreScreen(UserProfileEntity(),emptySet(),20819L,{},{},{},{},{},
                    billingState=BillingUiState(isBillingReady=true,ordersUnavailable=false,offers=offers),
                    remoteFlags=RemoteFeatureFlags(storeCurrencyPacksEnabled=true),isSignedIn=true,onBack={})
            }
        }
        ui.mainClock.advanceTimeBy(128)
        ui.runOnIdle {
            val bitmap = Bitmap.createBitmap(host.width, host.height, Bitmap.Config.ARGB_8888)
            host.draw(Canvas(bitmap))
            File(folder, (if(dark) "dark" else "light") + ".png").outputStream().use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            bitmap.recycle()
        }
    }
}
