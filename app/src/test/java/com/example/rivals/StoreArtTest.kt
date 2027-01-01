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

    @Test fun cute() = render(0)
    @Test fun potato() = render(1)
    @Test fun fantasy() = render(2)
    private fun render(col:Int) {
        assumeTrue(System.getenv("STORE_PREVIEWS")=="true")
        val folder=File("build/store-art").apply { mkdirs() }
        val sheet=android.graphics.BitmapFactory.decodeStream(javaClass.getResourceAsStream("/concepts.png")!!)!!
        val xs=listOf(148,420,732,1024)
        val ys=listOf(88,390,651,904,1207,1510)
        val packs=StorePackCatalog.packs
        art=packs.mapIndexed { i,p ->
            val l=if(col==0 && i==4) 116 else xs[col]
            val icon=Bitmap.createBitmap(sheet,l,ys[i],xs[col+1]-l,ys[i+1]-ys[i]).copy(Bitmap.Config.ARGB_8888,true)!!
            for(x in 0 until icon.width) for(y in 0 until icon.height){
                val c=icon.getPixel(x,y)
                val r=android.graphics.Color.red(c)
                val g=android.graphics.Color.green(c)
                val b=android.graphics.Color.blue(c)
                if((r>213 && g>198 && b>183 && r-b<56)||(col==0 && i==4 && x<32 && y<180)) icon.setPixel(x,y,0)
            }
            p.productId to icon.asImageBitmap()
        }.toMap()
        val offers=packs.zip(listOf(39,39,89,199,49)).associate { (p,n)-> p.productId to StoreProductOffer(p.productId,"₹$n",true) }
        lateinit var host:View
        ui.mainClock.autoAdvance=false
        ui.setContent {
            host=LocalView.current
            NumSparkTheme {
                StoreScreen(UserProfileEntity(),emptySet(),20819L,{},{},{},{},{},
                    billingState=BillingUiState(isBillingReady=true,ordersUnavailable=false,offers=offers),
                    remoteFlags=RemoteFeatureFlags(storeCurrencyPacksEnabled=true),isSignedIn=true,onBack={})
            }
        }
        ui.mainClock.advanceTimeBy(760)
        ui.onNodeWithTag("store_screen").performScrollToNode(hasTestTag("store_pack_pack_coins_treasury"))
        ui.mainClock.advanceTimeBy(500)
        ui.runOnIdle {
            val bitmap = Bitmap.createBitmap(host.width, host.height, Bitmap.Config.ARGB_8888)
            host.draw(Canvas(bitmap))
            File(folder, listOf("A","B","C")[col] + ".png").outputStream().use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
            }
            bitmap.recycle()
        }
    }
}
