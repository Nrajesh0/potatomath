package com.example

import android.content.Context
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.billing.BillingUiState
import com.example.billing.StoreProductOffer
import com.example.cloud.RemoteFeatureFlags
import com.example.data.local.NumSparkDatabase
import com.example.data.local.UserProfileEntity
import com.example.data.repository.NumSparkRepository
import com.example.ui.screens.StoreScreen
import com.example.ui.screens.MistakeNotebookScreen
import com.example.data.local.MistakeRecordEntity
import com.example.ui.theme.NumSparkTheme
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w393dp-h873dp-440dpi")
class StoreAndStreakUiTest {
    @get:Rule val compose = createEmptyComposeRule()
    private lateinit var context: Context

    @Before
    fun prepare() {
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context, FirebaseOptions.Builder()
                .setApplicationId("1:123456789012:android:0000000000000000")
                .setApiKey("AIzaSy000000000000000000000000000000000")
                .setProjectId("demo-potatomath-tests")
                .build())
        }
        val dao = NumSparkDatabase.getInstance(context).numSparkDao()
        runBlocking {
            dao.clearAllProfiles()
            dao.clearAllClaimedRewardKeys()
            val repo = NumSparkRepository(dao)
            repo.ensureInitialized()
            dao.upsertProfile(dao.getProfileOnce()!!.copy(
                displayName = "Alex", onboardingCompleted = true,
                soundEnabled = false, musicEnabled = false, mascotVoicesEnabled = false,
                frostPromoPopupShownCount = 3, frostThemeTourCompleted = true,
                lastPlayedEpochDay = repo.currentEpochDay()
            ))
        }
    }

    @Test
    fun notebookCanRedeemNegativeCustomDrillAnswers() {
        var correct: Boolean? = null
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    NumSparkTheme {
                        MistakeNotebookScreen(
                            profile = UserProfileEntity(autoSubmitEnabled = true),
                            mistakes = listOf(MistakeRecordEntity("3 − 8", -5)),
                            onRecordRedemption = { _, ok, _ -> correct = ok },
                            onDeleteMistake = {}, onBack = {}
                        )
                    }
                }
            }
            compose.onNodeWithTag("start_redemption_drill_btn").performClick()
            compose.onNodeWithTag("numpad_sign").performClick()
            compose.onNodeWithTag("numpad_5").performClick()
            compose.runOnIdle { assertEquals(true, correct) }
        }
    }

    @Test
    fun claimedStreakCardStaysGoneWhenHomeReopens() {
        ActivityScenario.launch(MainActivity::class.java).use { activity ->
            val tag = "streak_daily_pulse_card"
            compose.waitUntil(8000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithTag(tag).performClick()
            compose.waitUntil(8000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty() }
            activity.recreate()
            compose.waitUntil(8000) {
                compose.onAllNodesWithTag("nav_home", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag(tag).assertDoesNotExist()
        }
    }

    @Test
    fun storeUsesLivePriceAndBlocksUnavailableCheckout() {
        val productId = "pack_bundle_starter"
        val buyTag = "store_buy_pack_$productId"
        val signedIn = mutableStateOf(true)
        val flags = mutableStateOf(RemoteFeatureFlags(storeCurrencyPacksEnabled = true))
        val billing = mutableStateOf(BillingUiState(isBillingReady = true, offers = mapOf(
            productId to StoreProductOffer(productId, "₹99.00", true)
        )))
        var clicked: String? = null
        var retries = 0
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    NumSparkTheme {
                        StoreScreen(
                            profile = UserProfileEntity(),
                            unlockedRewardIds = emptySet(), todayEpochDay = 20_000L,
                            onBuyOrEquipMascot = {}, onBuyOrEquipReward = {},
                            onBuyStreakFreeze = {}, onBuyPrestigeStar = {},
                            onOpenStudio = {}, onBack = {},
                            billingState = billing.value, remoteFlags = flags.value,
                            isSignedIn = signedIn.value,
                            onPurchasePack = { _, id -> clicked = id },
                            onRetryBilling = { retries++ },
                        )
                    }
                }
            }
            val list = compose.onNodeWithTag("store_screen")
            list.performScrollToNode(hasTestTag(buyTag))
            compose.onNodeWithTag(buyTag).assertTextContains("₹99.00").assertIsEnabled().performClick()
            assertEquals(productId, clicked)
            compose.runOnIdle { signedIn.value = false }
            compose.onNodeWithTag(buyTag).assertTextContains("Sign in").assertIsEnabled()
            compose.runOnIdle { billing.value = BillingUiState(statusNotice = "Couldn't connect to Google Play.") }
            list.performScrollToNode(hasTestTag("store_retry_billing"))
            compose.onNodeWithTag("store_retry_billing").performClick()
            assertEquals(1, retries)
            list.performScrollToNode(hasTestTag(buyTag))
            compose.onNodeWithTag(buyTag).assertTextContains("Unavailable").assertIsNotEnabled()
            compose.runOnIdle { flags.value = RemoteFeatureFlags(storeCurrencyPacksEnabled = false) }
            list.performScrollToNode(hasTestTag("store_packs_coming_soon_card"))
            compose.onNodeWithTag(buyTag).assertDoesNotExist()
        }
    }
}
