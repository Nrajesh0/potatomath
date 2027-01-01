package com.example.ui.screens
import com.example.billing.*
import com.example.cloud.RemoteFeatureFlags
import com.example.data.local.UserProfileEntity
import androidx.compose.ui.graphics.asAndroidBitmap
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
    @GraphicsMode(GraphicsMode.Mode.LEGACY)
    @Config(sdk = [36])
    @Test fun receipt() = render(false,true)
    private fun render(dark:Boolean, receipt:Boolean=false) {
        assumeTrue(System.getenv("STORE_PREVIEWS")=="true")
        val folder=File("build/store-art").apply { mkdirs() }
        val offers = StorePackCatalog.packs.mapIndexed { index, p ->
            val n = listOf(39,39,89,199,49)[index]
            val full = listOf(79,99,199,449,99)[index]
            val (old, badge) = buildOfferDiscountDisplay(n*1000000L,full*1000000L,"INR",null,null)
            p.productId to StoreProductOffer(p.productId,"₹$n",true,formattedFullPrice=old,discountBadge=badge,priceMicros=n*1000000L,currencyCode="INR")
        }.toMap()
        lateinit var host:View
        ui.mainClock.autoAdvance=receipt
        ui.setContent {
            host=LocalView.current
            NumSparkTheme(surfaceThemeId=if(dark) "dark_navy" else "light_paper", darkThemeFallback=dark) {
                if (receipt) {
                    val visible = remember { androidx.compose.runtime.mutableStateOf(true) }
                    if (visible.value) ReceiptDialog({ visible.value = false }, { error("unexpected submission") })
                } else
                StoreScreen(UserProfileEntity(),emptySet(),20819L,{},{},{},{},{},
                    billingState=BillingUiState(orderLookupEnabled=true,isBillingReady=true,ordersUnavailable=false,offers=offers),
                    remoteFlags=RemoteFeatureFlags(storeCurrencyPacksEnabled=!receipt),isSignedIn=true,onBack={})
            }
        }
        if (!receipt) ui.mainClock.advanceTimeBy(128)
        if(receipt) {
            ui.onNodeWithText("Check order").assertIsNotEnabled()
            ui.onNodeWithTag("play_order_number").performTextInput("GPA.1234-5678-9012-34567")
            ui.onNodeWithText("Check order").assertIsEnabled()
        }
        if (receipt) {
            ui.onNodeWithText("Cancel").performClick()
            ui.onNodeWithTag("play_order_number").assertDoesNotExist()
            return
        }
        ui.runOnIdle {
            val bitmap = Bitmap.createBitmap(host.width, host.height, Bitmap.Config.ARGB_8888)
            host.draw(Canvas(bitmap))
            File(folder, (if(receipt) "receipt" else if(dark) "dark" else "light") + ".png").outputStream().use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            bitmap.recycle()
        }
    }
}
