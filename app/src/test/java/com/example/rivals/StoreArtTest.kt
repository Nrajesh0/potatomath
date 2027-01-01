package com.example.ui.screens
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.components.ChunkyButton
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

    @Test fun history() = render(7)
    @Test fun detail() = render(8)
    @Test fun gems() = render(0)
    @Test fun coins() = render(1)
    @Test fun store() = render(2)
    @Test fun pending() = render(3)
    @Test fun failed() = render(4)
    @Test fun partial() = render(5)
    @Test fun email() = render(6)
    private fun render(i:Int) {
        assumeTrue(System.getenv("STORE_PREVIEWS")=="true")
        val folder=File("build/store-art").apply { mkdirs() }
        val offers=StorePackCatalog.packs.zip(listOf(39,39,89,199,49)).associate { (p,n)->p.productId to StoreProductOffer(p.productId,"₹$n",true,priceMicros=n*1000000L,currencyCode="INR") }
        lateinit var host:View
        val dark=i==1||i==3
        ui.mainClock.autoAdvance=false
        val destination=androidx.compose.runtime.mutableStateOf<String?>(null)
        ui.setContent {
            host=LocalView.current
            NumSparkTheme(surfaceThemeId=if(dark) "dark_navy" else "light_paper", darkThemeFallback=dark) {
                Box(Modifier.fillMaxSize()){
                    androidx.compose.runtime.key(destination.value) {
                    StoreScreen(UserProfileEntity(sparkCoins=if(i<2)850 else 100,sparkGems=65),emptySet(),20819L,{},{},{},{},{},
                        billingState=BillingUiState(orderLookupEnabled=true,isBillingReady=true,ordersUnavailable=false,offers=offers),
                        remoteFlags=RemoteFeatureFlags(storeCurrencyPacksEnabled=true),isSignedIn=true,onBack={},previewCurrency=destination.value)
                    }
                    if(i>=7) orders(i) else if(i!=2 && destination.value==null){
                        Box(Modifier.fillMaxSize().background(Color(0x78041229)))
                        Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth(),shape=RoundedCornerShape(topStart=30.dp,topEnd=30.dp)){
                            sheet(i) { destination.value=if(i==0)"gems" else "coins" }
                        }
                    }
                }
            }
        }
        ui.mainClock.advanceTimeBy(240)
        fun capture(name:String) = ui.runOnIdle {
            val bitmap=Bitmap.createBitmap(host.width,host.height,Bitmap.Config.ARGB_8888)
            host.draw(Canvas(bitmap))
            File(folder,name+".png").outputStream().use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it))
            }
            bitmap.recycle()
        }
        val name=listOf("gems","coins","store","pending","failed","partial","email","history","detail")[i]
        capture(name)
        if(i<2){
            ui.onNodeWithText(if(i==0)"Buy gems in Store" else "Buy coins in Store").performClick()
            ui.mainClock.advanceTimeBy(320)
            ui.onNodeWithText(if(i==0)"Gem Packs" else "Coin Packs").assertExists()
            ui.onNodeWithText(if(i==0)"Coin Treasury" else "Spark Pouch").assertDoesNotExist()
            capture(name+"-store")
        }
    }
    @Composable fun sheet(i:Int,go:()->Unit){
        val c=MaterialTheme.colorScheme
        val t=MaterialTheme.typography
        val accent=if(i==1) Color(0xFFFFCB58) else c.primary
        if(i<2){
            val currency=if(i==0)"gems" else "coins"
            Column(Modifier.fillMaxWidth().padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(14.dp)){
                Box(Modifier.size(42.dp,4.dp).background(c.outlineVariant,RoundedCornerShape(4.dp)))
                PackArt(if(i==0)"pack_gems_starter" else "pack_coins_treasury",Modifier.size(82.dp))
                Text(if(i==0)"You need 55 more gems" else "You need 2,650 more coins",style=t.headlineSmall,fontWeight=FontWeight.Bold)
                ChunkyButton(text="Buy $currency in Store",onClick=go,containerColor=Color(0xFF3155D9),contentColor=Color.White,modifier=Modifier.fillMaxWidth())
                Text("Not now",color=accent,style=t.titleMedium,fontWeight=FontWeight.Bold)
            }
            return
        }
        val label=listOf("PRISM GLASS UI","BYTE","", "PAYMENT PENDING","PAYMENT FAILED","MISSING REWARDS","PAYMENT HELP")[i]
        val heading=listOf("You need 55 more gems","You need 2,650 more coins","","Waiting for Google Play","Payment didn’t go through","Only got part of your pack?","Review your email")[i]
        val detail=listOf("You have 65 gems. This theme costs 120.","You have 850 coins. Byte costs 3,500.","","Please don’t buy again. We’ll check for your gems when you reopen Potato Math online.","Check your Google Play order history first. If you see a charge or a pending order, don’t pay again.","Check your balance again before buying anything else. If something is still missing, tell us which reward you received.","To  ·  support@potatomath.net")[i]
        Column(Modifier.padding(horizontal=22.dp,vertical=16.dp),verticalArrangement=Arrangement.spacedBy(13.dp)){
            Box(Modifier.align(Alignment.CenterHorizontally).size(42.dp,4.dp).background(c.outlineVariant,RoundedCornerShape(4.dp)))
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
                Text(label,color=accent,style=t.labelLarge,fontWeight=FontWeight.Bold)
                Text("Close",color=c.onSurfaceVariant,style=t.labelLarge)
            }
            Text(heading,style=t.headlineSmall,fontWeight=FontWeight.Bold)
            Text(detail,style=t.bodyLarge,color=c.onSurfaceVariant)
            Surface(color=accent.copy(alpha=0.09f),shape=RoundedCornerShape(20.dp)){
                if(i==6) Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
                    Text("Starter Pack • Missing coins",fontWeight=FontWeight.Bold)
                    Text("Received 50 gems. Missing 2,000 coins.\nGoogle Play total  ·  ₹39\nOrder  ·  GPA.••••-••••-••••-•••••\n1 Jan 2027, 4:20 pm IST\nPotato Math 1.1.66 • Android 15",style=t.bodyMedium)
                } else Row(Modifier.fillMaxWidth().padding(12.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                    PackArt(if(i==1)"pack_coins_treasury" else if(i==5)"pack_bundle_starter" else "pack_gems_starter",Modifier.size(70.dp))
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                        Text(if(i==1)"Coin Treasury" else if(i==5)"Starter Pack" else "Spark Pouch",style=t.titleMedium,fontWeight=FontWeight.Bold)
                        Text(if(i==1)"5,000 coins" else if(i==5)"50 gems + 2,000 coins" else "80 gems",style=t.bodyMedium)
                    }
                    Text(if(i==1)"₹49" else "₹39",style=t.titleLarge,fontWeight=FontWeight.Bold)
                }
            }
            Text(when(i){
                0->"You can also earn gems through play."
                1->"You can also earn coins by practising."
                3->"Play Store → Profile → Payments & subscriptions → Budget & history"
                4->"If Play shows Failed, check your payment method in Google Play."
                5->"What’s missing?     Gems     •     Coins     •     Both"
                else->"No receipt? You can still email us. Never share a PIN, OTP, password or card details."
            },style=t.bodyMedium,color=c.onSurfaceVariant)
            if(i>=3) Text("support@potatomath.net  ·  Reply within 24 hours",style=t.labelMedium,color=accent)
            ChunkyButton(text=listOf("View gem packs","View coin packs","","Check order status","Open Play order history","Check my balance","Open email app")[i],onClick={},containerColor=Color(0xFF3155D9),contentColor=Color.White,modifier=Modifier.fillMaxWidth())
            Text(if(i<2)"Keep playing" else if(i==6)"Edit details" else "Email support",Modifier.align(Alignment.CenterHorizontally).padding(bottom=12.dp),color=accent,style=t.titleMedium,fontWeight=FontWeight.Bold)
        }
    }
    @Composable fun orders(i:Int){
        val c=MaterialTheme.colorScheme
        val t=MaterialTheme.typography
        val ids=listOf("pack_bundle_starter","pack_gems_starter","pack_gems_scholar","pack_coins_treasury")
        val labels=listOf("Starter Pack","Spark Pouch","Prism Satchel","Coin Treasury")
        val amounts=listOf("₹39","₹39","₹89","₹49")
        val states=listOf("Delivered","Pending","Refunded","Delivered")
        val colors=listOf(Color(0xFF00765C),Color(0xFF954900),Color(0xFF6246AD),Color(0xFF00765C))
        val dates=listOf("1 Jan 2027","31 Dec 2026","24 Dec 2026","12 Dec 2026")
        val rewards=listOf("50 gems + 2,000 coins","80 gems","220 gems","5,000 coins")
        Column(Modifier.fillMaxSize().background(Color(0xFFF0F4FC)).padding(horizontal=18.dp,vertical=26.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            Text(if(i==7)"←  Store" else "←  Order history",color=c.primary,style=t.titleMedium)
            Text(if(i==7)"Order history" else "Order details",style=t.headlineMedium,fontWeight=FontWeight.Bold,color=c.onSurface)
            Text(if(i==7)"Google Play purchases linked to this account" else "1 Jan 2027  ·  4:20 pm IST",style=t.bodyMedium,color=c.onSurfaceVariant)
            repeat(if(i==7)4 else 1){n->
                Surface(shape=RoundedCornerShape(22.dp),color=Color.White){
                    Row(Modifier.fillMaxWidth().padding(14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
                        PackArt(ids[n],Modifier.size(62.dp))
                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
                            Text(labels[n],style=t.titleMedium,fontWeight=FontWeight.Bold)
                            Text(rewards[n],style=t.bodyMedium)
                            Text(states[n],color=colors[n],style=t.labelLarge,fontWeight=FontWeight.Bold)
                        }
                        Column(horizontalAlignment=Alignment.End,verticalArrangement=Arrangement.spacedBy(6.dp)){
                            Text(amounts[n],style=t.titleLarge,fontWeight=FontWeight.Bold)
                            if(i==7) Text(dates[n],style=t.labelSmall,color=c.onSurfaceVariant)
                            if(i==7) Text("Details ›",style=t.labelLarge,color=c.primary)
                        }
                    }
                }
            }
            if(i==8){
                Surface(shape=RoundedCornerShape(22.dp),color=Color.White){
                    Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
                        Text("Google Play receipt",style=t.titleLarge,fontWeight=FontWeight.Bold)
                        Text("GPA.••••-••••-••••-34567     Copy",color=c.primary,style=t.titleMedium)
                        HorizontalDivider()
                        listOf("Payment" to "Paid  ·  ₹39","Gems credited" to "+50","Coins credited" to "+2,000","Refund" to "None").forEach{(k,v)->
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                                Text(k,style=t.bodyMedium)
                                Text(v,style=t.titleSmall,fontWeight=FontWeight.Bold)
                            }
                        }
                    }
                }
                Text("Something missing?",style=t.titleLarge,fontWeight=FontWeight.Bold)
                Text("Our records show both rewards were added. Check your wallet again or report what’s missing. Don’t buy again.",style=t.bodyLarge)
                ChunkyButton("Refresh wallet",{},modifier=Modifier.fillMaxWidth(),containerColor=Color(0xFF3155D9),contentColor=Color.White)
                Text("Report a problem with this order",color=c.primary,style=t.titleMedium,modifier=Modifier.align(Alignment.CenterHorizontally))
            } else {
                Text("Can’t find an order?",style=t.titleLarge,fontWeight=FontWeight.Bold)
                Text("Look for the Google Play receipt in your email. You can still contact us without a receipt.",style=t.bodyMedium)
                ChunkyButton("Find by order number",{},modifier=Modifier.fillMaxWidth(),containerColor=Color(0xFF3155D9),contentColor=Color.White)
            }
            Text("Email support  ·  Reply within 24 hours",color=c.primary,modifier=Modifier.align(Alignment.CenterHorizontally),style=t.labelLarge)
        }
    }
}
