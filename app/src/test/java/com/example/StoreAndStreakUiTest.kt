package com.example

import android.content.Context
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.billing.BillingUiState
import com.example.billing.StoreProductOffer
import com.example.cloud.RemoteFeatureFlags
import com.example.cloud.CloudAccess
import com.example.ui.cloudSyncDetail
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

    @Test fun receiptValidationAndCancellation() {
        val visible = mutableStateOf(true)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    NumSparkTheme {
                        if (visible.value) com.example.ui.screens.ReceiptForm(
                            { visible.value = false }, { error("unexpected submission") })
                    }
                }
            }
            compose.onNodeWithText("Check order").assertIsNotEnabled()
            compose.onNodeWithTag("play_order_number").performTextInput("GPA.1234-5678-9012-34567")
            compose.onNodeWithText("Check order").assertIsEnabled()
            compose.onNodeWithText("Cancel").performClick()
            compose.onNodeWithTag("play_order_number").assertDoesNotExist()
        }
    }

    @Test fun orderSupportCanRemoveOrderNumberBeforeMail() {
        val receipt = com.example.billing.StoreOrder("pack_bundle_starter", "GPA.1234-5678-9012-34567",
            100L, 2000, 50, 0, 0, "Delivered")
        var loads = 0
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    NumSparkTheme {
                        com.example.ui.screens.PaymentHelp(com.example.ui.screens.HelpPage.HISTORY,
                            BillingUiState(), true, true, {
                                loads++
                                com.example.billing.OrderPage(listOf(receipt))
                            }, {}, {}, {})
                    }
                }
            }
            compose.onNodeWithText("Starter Pack").performClick()
            compose.onNodeWithText("Report a problem with this order").performScrollTo().performClick()
            compose.onNodeWithText("Missing coins").performClick()
            compose.onNodeWithText("GPA.1234", substring = true).assertExists()
            compose.onNode(isToggleable()).performClick()
            compose.onNodeWithText("GPA.1234", substring = true).assertDoesNotExist()
            compose.onNodeWithText("Open email app").assertExists()
            assertEquals(1, loads)
        }
    }

    @Test fun currencyButtonsNavigateWithoutStartingPayment() {
        val gap = mutableStateOf<com.example.billing.Shortfall?>(com.example.billing.Shortfall(true, 55))
        val filter = mutableStateOf<String?>(null)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    NumSparkTheme {
                        val missing = gap.value
                        if (missing != null) {
                            com.example.ui.screens.CurrencyPrompt(missing, { gap.value = null }) {
                                filter.value = missing.unit
                                gap.value = null
                            }
                        } else StoreScreen(UserProfileEntity(), emptySet(), 20_000L, {}, {}, {}, {}, {},
                            billingState = BillingUiState(isBillingReady = true, ordersUnavailable = false),
                            remoteFlags = RemoteFeatureFlags(storeCurrencyPacksEnabled = true),
                            isSignedIn = true, onPurchasePack = { _, _ -> error("Unexpected purchase") },
                            onBack = {}, currency = filter.value)
                    }
                }
            }
            for (gems in listOf(true, false)) {
                if (!gems) compose.runOnIdle { gap.value = com.example.billing.Shortfall(false, 2650) }
                compose.onNodeWithText("₹", substring = true).assertDoesNotExist()
                compose.onNodeWithText("Spark Pouch").assertDoesNotExist()
                compose.onNodeWithText("Coin Treasury").assertDoesNotExist()
                compose.onNodeWithTag("open_currency_store").performClick()
                compose.onNodeWithText(if (gems) "Gem Packs" else "Coin Packs").assertExists()
                compose.onNodeWithTag("store_screen").performScrollToNode(
                    hasText(if (gems) "Spark Pouch" else "Coin Treasury"))
                compose.onNodeWithText(if (gems) "Coin Treasury" else "Spark Pouch").assertDoesNotExist()
            }
        }
    }

    @Before
    fun prepare() {
        context = ApplicationProvider.getApplicationContext()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context, FirebaseOptions.Builder()
                .setApplicationId("1:123456789012:android:0000000000000000")
                .setApiKey("A00000000000000000000000000000000000000")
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
                aureliaPromoPopupShownCount = com.example.data.model.GameCatalog.AURELIA_PROMO_MAX_POPUPS,
                lastPlayedEpochDay = repo.currentEpochDay()
            ))
        }
    }

    @Test
    fun lunarRiderUsesTheLargerStudioStageAndRespondsToTaps() {
        val catalog = com.example.data.model.GameCatalog
        val freya = catalog.FROST_QUEEN_MASCOT_ID
        val studio = mutableStateOf(false)
        val profile = UserProfileEntity(
            displayName = "Alex", equippedMascotId = freya,
            equippedHatId = "hat_frost_tiara", equippedColorId = "color_aurora_emerald",
            equippedFxId = "fx_borealis_flurry", equippedThemeId = catalog.FROST_THEME_BOREALIS_ID
        )
        val owned = catalog.rewards.filter { it.exclusiveMascotId == freya }.map { it.id }.toSet() + freya
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    NumSparkTheme(equippedThemeId = profile.equippedThemeId) {
                        if (!studio.value) {
                            StoreScreen(
                                profile = profile, unlockedRewardIds = owned, todayEpochDay = 20_000L,
                                onBuyOrEquipMascot = {}, onBuyOrEquipReward = {},
                                onBuyStreakFreeze = {}, onBuyPrestigeStar = {},
                                onOpenStudio = { studio.value = true }, onBack = {}
                            )
                        } else com.example.ui.screens.VaultProfileScreen(
                            profile = profile, unlockedRewardIds = owned,
                            onBuyOrEquipMascot = {}, onBuyOrEquipReward = {},
                            onBuyStreakFreeze = {}, onBuyPrestigeStar = {},
                            onUpdateDisplayName = {}, onOpenSettings = {}
                        )
                    }
                }
            }
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Freya & Orbit"))
            compose.onNodeWithText("Freya & Orbit").performClick()
            val stage = hasTestTag("studio_mascot_tap")
            compose.onNode(hasContentDescription("Freya and Orbit") and hasAnyAncestor(stage),
                useUnmergedTree = true).assertWidthIsAtLeast(200.dp).assertIsDisplayed()
            compose.onNode(stage).performClick()
            compose.onNodeWithText("One moonflip", substring = true).assertExists()
            compose.onNode(stage).performClick()
            compose.onNodeWithText("Orbit! That’s my head", substring = true).assertExists()
        }
    }

    @Test
    fun runeGrantShowsTheMoonBannersAndBothThemes() {
        if (!BuildConfig.DEVELOPER_FEATURES) return
        val catalog = com.example.data.model.GameCatalog
        val theme = mutableStateOf(catalog.DEFAULT_THEME_ID)
        val owned = mutableStateOf(emptySet<String>())
        var equipped = ""
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    NumSparkTheme(equippedThemeId = theme.value) {
                        val profile = UserProfileEntity(displayName = "Alex", equippedThemeId = theme.value)
                        androidx.compose.foundation.layout.Column {
                            val palette = com.example.ui.theme.LocalNumSparkPalette.current
                            androidx.compose.material3.Text("Active theme = ${palette.atmosphere.label}")
                            if (theme.value == catalog.RUNE_NIGHT) {
                                com.example.ui.screens.VaultProfileScreen(
                                    profile = profile, unlockedRewardIds = owned.value,
                                    onBuyOrEquipMascot = { equipped = it.id }, onBuyOrEquipReward = {},
                                    onBuyStreakFreeze = {}, onBuyPrestigeStar = {},
                                    onUpdateDisplayName = {}, onOpenSettings = {}
                                )
                            } else {
                                StoreScreen(
                                    profile = profile, unlockedRewardIds = owned.value, todayEpochDay = 20_000L,
                                    onBuyOrEquipMascot = {}, onBuyOrEquipReward = {},
                                    onBuyStreakFreeze = {}, onBuyPrestigeStar = {},
                                    onOpenStudio = { theme.value = catalog.RUNE_NIGHT }, onBack = {}
                                )
                            }
                        }
                    }
                }
            }
            compose.onNodeWithText("THE SHADOW KEEPER").assertDoesNotExist()
            compose.runOnIdle {
                owned.value = catalog.rewards.filter { it.exclusiveMascotId == catalog.RUNE_MASCOT_ID }
                    .map { it.id }.toSet() + catalog.RUNE_MASCOT_ID
                theme.value = catalog.RUNE_DAWN
            }
            compose.onNodeWithText("Active theme = Rose Mist UI").assertExists()
            compose.onNodeWithTag("store_screen").performScrollToNode(hasText("Rose Mist"))
            compose.onNodeWithText("Rose Mist").performClick()
            compose.onNodeWithText("Active theme = Howling Moon UI").assertExists()
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Equip Rune"))
            compose.onNodeWithText("Equip Rune").performClick()
            compose.runOnIdle { assertEquals(catalog.RUNE_MASCOT_ID, equipped) }
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("companion_card_mascot_dev_rune"))
            compose.onNodeWithTag("companion_card_mascot_dev_rune").performClick()
            compose.onNodeWithTag("profile_bond_rewards").assertExists()
        }
    }

    @Test
    fun reiGrantShowsTheOrbitBannersAndBothThemes() {
        if (!BuildConfig.DEVELOPER_FEATURES) return
        val catalog = com.example.data.model.GameCatalog
        val theme = mutableStateOf(catalog.DEFAULT_THEME_ID)
        val owned = mutableStateOf(emptySet<String>())
        var equipped = ""
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    NumSparkTheme(equippedThemeId = theme.value) {
                        val profile = UserProfileEntity(displayName = "Alex", equippedThemeId = theme.value)
                        androidx.compose.foundation.layout.Column {
                            val palette = com.example.ui.theme.LocalNumSparkPalette.current
                            androidx.compose.material3.Text("Active theme = ${palette.atmosphere.label}")
                            if (theme.value == catalog.REI_NIGHT) {
                                com.example.ui.screens.VaultProfileScreen(
                                    profile = profile, unlockedRewardIds = owned.value,
                                    onBuyOrEquipMascot = { equipped = it.id }, onBuyOrEquipReward = {},
                                    onBuyStreakFreeze = {}, onBuyPrestigeStar = {},
                                    onUpdateDisplayName = {}, onOpenSettings = {}
                                )
                            } else {
                                StoreScreen(
                                    profile = profile, unlockedRewardIds = owned.value, todayEpochDay = 20_000L,
                                    onBuyOrEquipMascot = {}, onBuyOrEquipReward = {},
                                    onBuyStreakFreeze = {}, onBuyPrestigeStar = {},
                                    onOpenStudio = { theme.value = catalog.REI_NIGHT }, onBack = {}
                                )
                            }
                        }
                    }
                }
            }
            compose.onNodeWithText("THE COSMIC ANOMALY").assertDoesNotExist()
            compose.runOnIdle {
                owned.value = catalog.rewards.filter { it.exclusiveMascotId == catalog.REI_MASCOT_ID }
                    .map { it.id }.toSet() + catalog.REI_MASCOT_ID
                theme.value = catalog.REI_DAWN
            }
            compose.onNodeWithText("Active theme = Daybreak UI").assertExists()
            compose.onNodeWithTag("store_screen").performScrollToNode(hasText("Daybreak"))
            compose.onNodeWithText("Daybreak").performClick()
            compose.onNodeWithText("Active theme = Event Horizon UI").assertExists()
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("equip_mascot_dev_rei"))
            compose.onNodeWithTag("equip_mascot_dev_rei").performClick()
            compose.runOnIdle { assertEquals(catalog.REI_MASCOT_ID, equipped) }
        }
    }

    @Test
    fun vespaGrantShowsTheCircuitBannersAndBothThemes() {
        if (!BuildConfig.DEVELOPER_FEATURES) return
        val catalog = com.example.data.model.GameCatalog
        val theme = mutableStateOf(catalog.DEFAULT_THEME_ID)
        val owned = mutableStateOf(emptySet<String>())
        var equipped = ""
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    NumSparkTheme(equippedThemeId = theme.value) {
                        val profile = UserProfileEntity(displayName = "Alex", equippedThemeId = theme.value)
                        androidx.compose.foundation.layout.Column {
                            val palette = com.example.ui.theme.LocalNumSparkPalette.current
                            androidx.compose.material3.Text("Active theme = ${palette.atmosphere.label}")
                            if (theme.value == catalog.VESPA_NIGHT) {
                                com.example.ui.screens.VaultProfileScreen(
                                    profile = profile, unlockedRewardIds = owned.value,
                                    onBuyOrEquipMascot = { equipped = it.id }, onBuyOrEquipReward = {},
                                    onBuyStreakFreeze = {}, onBuyPrestigeStar = {},
                                    onUpdateDisplayName = {}, onOpenSettings = {}
                                )
                            } else {
                                StoreScreen(
                                    profile = profile, unlockedRewardIds = owned.value, todayEpochDay = 20_000L,
                                    onBuyOrEquipMascot = {}, onBuyOrEquipReward = {},
                                    onBuyStreakFreeze = {}, onBuyPrestigeStar = {},
                                    onOpenStudio = { theme.value = catalog.VESPA_NIGHT }, onBack = {}
                                )
                            }
                        }
                    }
                }
            }
            compose.onNodeWithText("NIGHT CIRCUIT").assertDoesNotExist()
            compose.runOnIdle {
                owned.value = catalog.rewards.filter { it.exclusiveMascotId == catalog.VESPA_MASCOT_ID }
                    .map { it.id }.toSet() + catalog.VESPA_MASCOT_ID
                theme.value = catalog.VESPA_DAWN
            }
            compose.onNodeWithText("Active theme = Mint Grand Prix UI").assertExists()
            compose.onNodeWithTag("store_screen").performScrollToNode(hasText("Mint Grand Prix"))
            compose.onNodeWithText("Mint Grand Prix").performClick()
            compose.onNodeWithText("Active theme = Night Circuit UI").assertExists()
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("equip_mascot_dev_vespa"))
            compose.onNodeWithTag("equip_mascot_dev_vespa").performClick()
            compose.runOnIdle { assertEquals(catalog.VESPA_MASCOT_ID, equipped) }
        }
    }

    @Test
    fun rioBannersAndBothThemesFollowTheDeveloperGrant() {
        val catalog = com.example.data.model.GameCatalog
        val night = catalog.RIO_NIGHT
        val dawn = catalog.RIO_DAWN
        val theme = mutableStateOf(night)
        val owned = mutableStateOf(emptySet<String>())
        catalog.resetHiddenEventOverridesForTesting()
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    activity.setContent {
                        // Freeze the looping backdrop so the Compose test clock can reach idle.
                        NumSparkTheme(equippedThemeId = theme.value) {
                            val palette = com.example.ui.theme.LocalNumSparkPalette.current
                            androidx.compose.foundation.layout.Column {
                                androidx.compose.material3.Text("Active theme = ${palette.atmosphere.label}")
                                val profile = UserProfileEntity(displayName = "Alex", equippedThemeId = theme.value)
                                if (theme.value == night && owned.value.isNotEmpty()) {
                                    com.example.ui.screens.VaultProfileScreen(
                                        profile = profile, unlockedRewardIds = owned.value,
                                        onBuyOrEquipMascot = {}, onBuyOrEquipReward = {},
                                        onBuyStreakFreeze = {}, onBuyPrestigeStar = {},
                                        onUpdateDisplayName = {}, onOpenSettings = {}
                                    )
                                } else {
                                    StoreScreen(
                                        profile = profile, unlockedRewardIds = owned.value, todayEpochDay = 20_000L,
                                        onBuyOrEquipMascot = {}, onBuyOrEquipReward = {},
                                        onBuyStreakFreeze = {}, onBuyPrestigeStar = {},
                                        onOpenStudio = { theme.value = night }, onBack = {}
                                    )
                                }
                            }
                        }
                    }
                }
                compose.onNodeWithText("Active theme = Standard").assertExists()
                compose.onNodeWithText("NEON OVERPASS").assertDoesNotExist()
                compose.runOnIdle {
                    val dao = NumSparkDatabase.getInstance(context).numSparkDao()
                    owned.value = runBlocking {
                        NumSparkRepository(dao).redeemCode("GETLIMITED6")
                        dao.getAllUnlockedRewardsOnce().map { it.rewardId }.toSet()
                    }
                    theme.value = dawn
                }
                compose.onNodeWithText("Active theme = Sunrise Boardwalk UI").assertExists()
                compose.onNodeWithTag("store_screen").performScrollToNode(hasText("Sunrise Boardwalk"))
                compose.onNodeWithText("Sunrise Boardwalk").performClick()
                compose.onNodeWithText("Active theme = Neon Overpass UI").assertExists()
                compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("equip_mascot_rio"))
                compose.onNodeWithTag("equip_mascot_rio").assertExists()
            }
        } finally {
            catalog.resetHiddenEventOverridesForTesting()
        }
    }

    @Test
    fun festivalBannersAndBothThemesFollowTheDeveloperGrant() {
        val catalog = com.example.data.model.GameCatalog
        val night = catalog.AKARI_NIGHT
        val dawn = catalog.AKARI_DAWN
        val theme = mutableStateOf(night)
        val owned = mutableStateOf(emptySet<String>())
        catalog.resetHiddenEventOverridesForTesting()
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    activity.setContent {
                        // Freeze the looping backdrop so the Compose test clock can reach idle.
                        NumSparkTheme(equippedThemeId = theme.value) {
                            val palette = com.example.ui.theme.LocalNumSparkPalette.current
                            androidx.compose.foundation.layout.Column {
                                androidx.compose.material3.Text("Active theme = ${palette.atmosphere.label}")
                                val profile = UserProfileEntity(displayName = "Alex", equippedThemeId = theme.value)
                                if (theme.value == night && owned.value.isNotEmpty()) {
                                    com.example.ui.screens.VaultProfileScreen(
                                        profile = profile, unlockedRewardIds = owned.value,
                                        onBuyOrEquipMascot = {}, onBuyOrEquipReward = {},
                                        onBuyStreakFreeze = {}, onBuyPrestigeStar = {},
                                        onUpdateDisplayName = {}, onOpenSettings = {}
                                    )
                                } else {
                                    StoreScreen(
                                        profile = profile, unlockedRewardIds = owned.value, todayEpochDay = 20_000L,
                                        onBuyOrEquipMascot = {}, onBuyOrEquipReward = {},
                                        onBuyStreakFreeze = {}, onBuyPrestigeStar = {},
                                        onOpenStudio = { theme.value = night }, onBack = {}
                                    )
                                }
                            }
                        }
                    }
                }
                compose.onNodeWithText("Active theme = Standard").assertExists()
                compose.onNodeWithText("LANTERN FESTIVAL").assertDoesNotExist()
                compose.runOnIdle {
                    val dao = NumSparkDatabase.getInstance(context).numSparkDao()
                    owned.value = runBlocking {
                        NumSparkRepository(dao).redeemCode("GETLIMITED5")
                        dao.getAllUnlockedRewardsOnce().map { it.rewardId }.toSet()
                    }
                    theme.value = dawn
                }
                compose.onNodeWithText("Active theme = Sakura Dawn UI").assertExists()
                compose.onNodeWithTag("store_screen").performScrollToNode(hasText("Sakura Dawn"))
                compose.onNodeWithText("Sakura Dawn").performClick()
                compose.onNodeWithText("Active theme = Lantern Festival UI").assertExists()
                compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("equip_mascot_akari"))
                compose.onNodeWithTag("equip_mascot_akari").assertExists()
            }
        } finally {
            catalog.resetHiddenEventOverridesForTesting()
        }
    }

    @Test
    fun limitedShelfLetsPlayersBrowseWithoutOpeningStudio() {
        var opened = 0
        val roster = com.example.data.model.GameCatalog.mascots.filter { it.isLimitedTime }.take(2)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    NumSparkTheme { com.example.ui.screens.LimitedShelf(roster, dark = true) { opened++ } }
                }
            }
            compose.onNodeWithTag("limited_next").performClick()
            compose.waitForIdle()
            compose.runOnIdle { assertEquals(0, opened) }
            compose.onNodeWithTag("limited_banner_" + roster[1].id).assertIsDisplayed().performClick()
            compose.runOnIdle { assertEquals(1, opened) }
        }
    }

    @Test
    fun eachLimitedCompanionHasTwoDistinctEditions() {
        val roster = com.example.data.model.GameCatalog.mascots.filter { it.isLimitedTime }
        val editions = roster.flatMap { mascot ->
            listOf(true, false).map { dawn ->
                val look = com.example.ui.screens.bannerLook(mascot.id, dawn)
                org.junit.Assert.assertTrue(look.name.contains(mascot.name))
                org.junit.Assert.assertTrue(look.edition != "Limited edition")
                look.edition
            }
        }
        assertEquals(editions.size, editions.distinct().size)
    }

    @Test
    fun allLimitedPostersExplainPermanentAccessInBothPalettes() {
        val catalog = com.example.data.model.GameCatalog
        val roster = catalog.mascots.filter { it.isLimitedTime && catalog.isMascotEnabled(it.id) }
        if (BuildConfig.DEVELOPER_FEATURES) assertEquals(8, roster.size)
        val selection = mutableStateOf(roster.first() to false)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    NumSparkTheme {
                        val (mascot, dawn) = selection.value
                        com.example.ui.screens.LimitedLaunchDialog(mascot, dawn, preview = true, close = {})
                    }
                }
            }
            for (mascot in roster) for (dawn in listOf(false, true)) {
                compose.runOnIdle { selection.value = mascot to dawn }
                compose.onNodeWithTag("launch_" + mascot.id).assertIsDisplayed()
                val look = com.example.ui.screens.bannerLook(mascot.id, dawn)
                compose.onNodeWithText(look.edition).assertExists()
                compose.onNodeWithText(look.name).assertExists()
                compose.onNodeWithText("Unlock once. Keep forever.").assertExists()
                if (mascot.id == catalog.FROST_QUEEN_MASCOT_ID) {
                    compose.onNodeWithText("claim Freya free", substring = true).assertExists()
                    compose.onNodeWithText("6,000 coins and claim them back", substring = true).assertExists()
                } else {
                    compose.onNodeWithText("exclusive gear", substring = true).assertExists()
                }
                compose.onNodeWithTag("launch_close").assertIsDisplayed()
            }
        }
    }

    @Test
    fun developerBannerGalleryCyclesWithoutRedemption() {
        if (!com.example.BuildConfig.DEVELOPER_FEATURES) return
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    NumSparkTheme { com.example.ui.screens.DeveloperBanners {} }
                }
            }
            compose.onNodeWithTag("rio_upcoming").assertExists()
            compose.onNodeWithTag("limited_banner_mascot_rio").performClick()
            compose.onNodeWithText("Sunrise Boardwalk").assertExists()
            compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag("preview_launch_mascot_rio"))
            compose.onNodeWithTag("preview_launch_mascot_rio").performClick()
            compose.onNodeWithTag("launch_mascot_rio").assertExists()
            compose.onNodeWithText("Unlock once. Keep forever.").assertExists()
            compose.onNodeWithTag("launch_close").performClick()
            compose.onNodeWithTag("banner_next").performClick()
            compose.onNodeWithTag("rio_upcoming").assertDoesNotExist()
        }
    }

    @Test
    fun bondClaimsAreScopedIdempotentAndPreserveEarlierGifts() {
        val prefs = ApplicationProvider.getApplicationContext<Context>()
            .getSharedPreferences("test_bond_claims", 0)
        val id = "mascot_pip"
        val claims = com.example.ui.screens.BondClaims(prefs, "one")
        claims.initialize(setOf(id)) { 3 }
        assertEquals(true, claims.unlocked(id, 3, 3))
        claims.claim(id, 3, 4)
        assertEquals(true, claims.ready(id, 4))
        assertEquals(true, claims.claim(id, 4, 4))
        assertEquals(false, claims.claim(id, 4, 4))
        assertEquals(false, claims.ready(id, 4))
        assertEquals(true, claims.ready("mascot_mochi", 4))
        assertEquals(true, com.example.ui.screens.BondClaims(prefs, "two").ready(id, 4))
        val reopened = com.example.ui.screens.BondClaims(prefs, "one")
        reopened.initialize(setOf(id)) { 10 }
        assertEquals(false, reopened.ready(id, 4))
        assertEquals(true, reopened.ready(id, 10))
        assertEquals(false, reopened.unlocked(id, 2, 3))
    }

    @Test
    fun studioPreviewsRioAndOpensOwnedProfilesWithoutEquipping() {
        var writes = 0
        val xp = mutableStateOf(0)
        val mochiXp = mutableStateOf(0)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    NumSparkTheme {
                        com.example.ui.screens.VaultProfileScreen(
                            profile = UserProfileEntity(mascotBonds = "mascot_pip=${xp.value},mascot_mochi=${mochiXp.value}"),
                            unlockedRewardIds = setOf("mascot_pip", "mascot_mochi"),
                            onBuyOrEquipMascot = { writes++ },
                            onBuyOrEquipReward = { writes++ },
                            onBuyStreakFreeze = { writes++ },
                            onBuyPrestigeStar = { writes++ },
                            onUpdateDisplayName = {}, onOpenSettings = {}
                        )
                    }
                }
            }
            fun openCard(tag: String) {
                compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag(tag))
                compose.onNodeWithTag(tag).performClick()
            }
            fun confirmGift(title: String) {
                compose.onNodeWithTag("gift_claimed").assertExists()
                compose.onNodeWithTag("claimed_gift_name").assertTextEquals(title)
                compose.onNodeWithTag("gift_continue").performScrollTo().performClick()
                compose.onNodeWithTag("gift_claimed").assertDoesNotExist()
            }
            compose.onNodeWithTag("studio_living_landscape").assertDoesNotExist()
            compose.onNodeWithTag("studio_bond_rewards").performClick()
            compose.onNodeWithTag("bond_reward_3").assertTextEquals("Locked · Lv 3")
            compose.onNodeWithTag("bond_reward_10").assertTextEquals("Locked · Lv 10")
            compose.onNodeWithTag("close_rewards").performClick()
            compose.runOnIdle { xp.value = 160 }
            compose.onNodeWithTag("studio_bond_rewards").performClick()
            compose.onNodeWithTag("bond_reward_3_image").performScrollTo().performClick()
            confirmGift("Signature ring")
            compose.onNodeWithTag("bond_reward_3_image").assertHasNoClickAction()
            compose.onNodeWithTag("bond_reward_3").assertTextEquals("✓ Claimed")
            compose.onNodeWithTag("close_rewards").performClick()
            compose.runOnIdle { xp.value = 719 }
            compose.onNodeWithTag("studio_living_landscape").assertDoesNotExist()
            compose.runOnIdle { xp.value = 720 }
            compose.onNodeWithTag("studio_living_landscape").assertDoesNotExist()
            compose.onNodeWithTag("studio_bond_rewards").performClick()
            compose.onNodeWithTag("bond_reward_10_image").performScrollTo().performClick()
            confirmGift("Ember Ridge")
            compose.onNodeWithTag("close_rewards").performClick()
            compose.onNodeWithTag("studio_living_landscape").assertExists()
            openCard("rio_upcoming")
            compose.onNodeWithTag("rio_close").performClick()
            openCard("companion_card_mascot_mochi")
            fun tap(tag: String) {
                compose.onNodeWithTag("journal_list").performScrollToNode(hasTestTag(tag))
                compose.onNodeWithTag(tag).performClick()
            }
            compose.onNodeWithTag("profile_title").assertTextEquals("Cloud Hopper")
            tap("journal_play")
            compose.onNodeWithTag("journal_list").performScrollToNode(hasTestTag("profile_title_1"))
            compose.onNodeWithTag("profile_title_1").assertIsNotEnabled()
            tap("profile_bond_rewards")
            compose.onNodeWithTag("bond_reward_10").assertTextEquals("Locked · Lv 10")
            compose.onNodeWithTag("bond_reward_3").assertTextEquals("Locked · Lv 3")
            compose.onNodeWithTag("close_rewards").performClick()
            compose.runOnIdle { mochiXp.value = 240 }
            compose.onNodeWithTag("journal_list").performScrollToNode(hasTestTag("profile_title_1"))
            compose.onNodeWithTag("profile_title_1").assertIsNotEnabled()
            tap("profile_bond_rewards")
            compose.onNodeWithTag("bond_xp").assertTextEquals("0 / 80 XP")
            compose.onNodeWithTag("bond_reward_4_image").assertDoesNotExist()
            compose.onNodeWithTag("bond_reward_4_claim").performScrollTo().performClick()
            confirmGift("Rain Dancer")
            compose.onNodeWithTag("bond_reward_4").assertTextEquals("✓ Claimed")
            compose.onNodeWithTag("close_rewards").performClick()
            tap("profile_title_1")
            tap("profile_frame")
            tap("profile_motion")
            tap("journal_back")
            openCard("companion_card_mascot_mochi")
            compose.onNodeWithTag("profile_title").assertTextEquals("Rain Dancer")
            compose.onNodeWithTag("profile_orbit").assertDoesNotExist()
            for (tag in listOf("profile_frame", "profile_motion")) {
                compose.onNodeWithTag("journal_list").performScrollToNode(hasTestTag(tag))
                compose.onNodeWithTag(tag).assertIsOff()
            }
            tap("profile_frame")
            tap("profile_motion")
            tap("profile_title_0")
            assertEquals(0, writes)
        }
    }

    @Test
    fun studioGearPreviewIsReversibleAndNeverPurchases() {
        var writes = 0
        val request = mutableStateOf<com.example.data.model.RewardCategory?>(null)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    NumSparkTheme {
                        com.example.ui.screens.VaultProfileScreen(
                            profile = UserProfileEntity(displayName = "Alex"),
                            unlockedRewardIds = setOf("mascot_pip", "hat_none", "color_default", "fx_none", "title_spark"),
                            requestedCategory = request.value,
                            onConsumeRequestedCategory = { request.value = null },
                            onBuyOrEquipMascot = { writes++ },
                            onBuyOrEquipReward = { writes++ },
                            onBuyStreakFreeze = { writes++ },
                            onBuyPrestigeStar = { writes++ },
                            onUpdateDisplayName = {},
                            onOpenSettings = {}
                        )
                    }
                }
            }
            fun tap(tag: String) {
                compose.onNode(hasScrollToIndexAction()).performScrollToNode(hasTestTag(tag))
                compose.onNodeWithTag(tag).performClick()
            }
            tap("vault_cat_gear")
            tap("try_hat_headphones")
            compose.onNodeWithTag("vault_undo_preview").assertExists()
            tap("vault_undo_preview")
            compose.onNodeWithTag("vault_undo_preview").assertDoesNotExist()
            tap("vault_owned_only")
            compose.onNodeWithTag("try_hat_headphones").assertDoesNotExist()
            tap("vault_cat_boost")
            compose.onNodeWithTag("vault_owned_only").assertDoesNotExist()
            compose.runOnIdle { request.value = com.example.data.model.RewardCategory.COLOR }
            compose.onNodeWithTag("vault_cat_gear").assertIsSelected()
            compose.onNodeWithTag("vault_cat_color").assertIsSelected()
            tap("try_color_pip_sky")
            compose.onNodeWithTag("vault_undo_preview").assertExists()
            tap("vault_cat_theme")
            compose.onNodeWithTag("vault_undo_preview").assertDoesNotExist()
            compose.runOnIdle { assertEquals(0, writes) }
        }
    }

    @Test
    fun conflictCanBeDeferredWithoutReplacingEitherSave() {
        val deferred = mutableStateOf(false)
        var writes = 0
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    NumSparkTheme {
                        if (!deferred.value) com.example.ui.components.CloudBackupConflictDialog(
                            com.example.cloud.CloudConflictSnapshot(
                                com.example.cloud.UserCloudBackup(xp = 500L), UserProfileEntity(xp = 120)
                            ), null, null, { writes++ }, { writes++ }, { deferred.value = true }
                        ) else com.example.ui.SaveReviewNotice(true, false) { deferred.value = false }
                    }
                }
            }
            compose.onNodeWithTag("conflict_later").performScrollTo().performClick()
            compose.onNodeWithText("Review saves").performClick()
            compose.onNodeWithTag("dialog_backup_conflict").assertExists()
            compose.runOnIdle { assertEquals(0, writes) }
        }
    }

    @Test
    fun syncDetailsDistinguishStartupFromAnActualRetry() {
        assertEquals("Checking your cloud save…", cloudSyncDetail(CloudAccess.Checking, true, false, false))
        assertEquals("Saved on this phone. We’ll retry automatically.", cloudSyncDetail(CloudAccess.Ready, true, true, false))
        assertEquals("Saved on this phone. We’ll sync when you reconnect.", cloudSyncDetail(CloudAccess.Paused, false, true, false))
        assertEquals(null, cloudSyncDetail(CloudAccess.Ready, true, false, false))
    }

    @Test
    fun homeStaysQuietUntilAccountActionIsRequired() {
        val access = mutableStateOf(CloudAccess.Checking)
        var actions = 0
        var dismissals = 0
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    NumSparkTheme {
                        com.example.ui.AccountActionNotice(access.value, { actions++ }, { dismissals++ })
                    }
                }
            }
            compose.mainClock.advanceTimeBy(10_000L)
            compose.onNodeWithTag("local_save_notice").assertDoesNotExist()
            for (state in listOf(CloudAccess.Paused, CloudAccess.Ready)) {
                compose.runOnIdle { access.value = state }
                compose.onNodeWithTag("local_save_notice").assertDoesNotExist()
            }
            compose.runOnIdle { access.value = CloudAccess.Reauthenticate }
            compose.onNodeWithText("Sign-in needed for backup").assertExists()
            compose.onNodeWithText("Manage account").performClick()
            compose.runOnIdle { access.value = CloudAccess.SwitchRequired }
            compose.onNodeWithText("Another device is active").assertExists()
            compose.onNodeWithText("Manage account").performClick()
            compose.onNodeWithContentDescription("Dismiss backup notice").performClick()
            compose.runOnIdle {
                assertEquals(2, actions)
                assertEquals(1, dismissals)
            }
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
                            onRecordRedemption = { _, ok, done -> correct = ok; done(false) },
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
    fun guestSaveChoiceDefaultsToSeparateAndRequiresAnActionToMove() {
        val choices = mutableListOf<Boolean>()
        var canceled = false
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    NumSparkTheme {
                        com.example.ui.GuestSaveChoice(
                            UserProfileEntity(displayName = "Sam", xp = 320), "tester@example.com",
                            onChoose = { choices.add(it) }, onCancel = { canceled = true }
                        )
                    }
                }
            }
            compose.onNodeWithTag("guest_keep").assertIsSelected()
            compose.onNodeWithTag("guest_continue").performScrollTo().performClick()
            compose.onNodeWithTag("guest_move").performScrollTo().performClick()
            compose.onNodeWithTag("guest_cancel").performScrollTo().performClick()
            compose.runOnIdle {
                assertEquals(true, canceled)
                assertEquals(listOf(false), choices)
            }
            compose.onNodeWithTag("guest_continue").performScrollTo().performClick()
            compose.runOnIdle { assertEquals(listOf(false, true), choices) }
        }
    }

    @Test
    fun establishedAccountDoesNotOfferGuestMerge() {
        val choices = mutableListOf<Boolean>()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    NumSparkTheme {
                        com.example.ui.GuestSaveChoice(
                            UserProfileEntity(xp = 320), "tester@example.com",
                            onChoose = { choices.add(it) }, onCancel = {},
                            cloud = com.example.cloud.UserCloudBackup(xp = 950, level = 8)
                        )
                    }
                }
            }
            compose.onNodeWithText("Two saves found").assertExists()
            compose.onNodeWithText("950 XP", substring = true).assertExists()
            compose.onNodeWithTag("guest_move").assertDoesNotExist()
            compose.onNodeWithTag("guest_continue").performScrollTo().performClick()
            compose.runOnIdle { assertEquals(listOf(false), choices) }
        }
    }

    @Test
    fun pendingSignOutOffersBackupWithoutCallingImmediateSignOut() {
        var sync = 0
        var leave = 0
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    NumSparkTheme {
                        com.example.ui.screens.SignOutChoice(true, false, true, { sync++ }, { leave++ }, {})
                    }
                }
            }
            compose.onNodeWithText("Stay signed in").assertExists()
            compose.onNodeWithTag("auth_sync_sign_out").performScrollTo().performClick()
            compose.runOnIdle { assertEquals(1, sync); assertEquals(0, leave) }
            compose.onNodeWithTag("auth_sign_out_confirm_button").performScrollTo().performClick()
            compose.runOnIdle { assertEquals(1, leave) }
        }
    }

    @Test
    fun replacingEitherSaveRequiresASecondConfirmation() {
        val choices = mutableListOf<com.example.cloud.CloudRestoreStrategy>()
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    NumSparkTheme {
                        com.example.ui.components.CloudBackupConflictDialog(
                            com.example.cloud.CloudConflictSnapshot(
                                com.example.cloud.UserCloudBackup(xp = 500L), UserProfileEntity(xp = 120)
                            ), null, null, {}, { choices.add(it) }
                        )
                    }
                }
            }
            compose.onNodeWithText("Use the cloud save").performScrollTo().performClick()
            compose.onNodeWithText("Go back").performClick()
            compose.onNodeWithText("Use this phone’s save").performScrollTo().performClick()
            compose.runOnIdle { assertEquals(0, choices.size) }
            compose.onNodeWithTag("confirm_replace_save").performClick()
            compose.runOnIdle {
                assertEquals(listOf(com.example.cloud.CloudRestoreStrategy.OVERWRITE_CLOUD_WITH_LOCAL), choices)
            }
        }
    }

    @Test
    fun routineDeviceCheckKeepsAccountDetailsHiddenAndDelaysOnlyTheSpinner() {
        val state = mutableStateOf<com.example.cloud.DeviceAccess>(com.example.cloud.DeviceAccess.Checking)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            compose.mainClock.autoAdvance = false
            scenario.onActivity { activity ->
                activity.setContent {
                    NumSparkTheme {
                        com.example.ui.DeviceAccessPrompt(state.value, "tester@example.com", {}, {})
                    }
                }
            }
            compose.mainClock.advanceTimeBy(200L)
            compose.onNodeWithText("Checking your account…").assertDoesNotExist()
            compose.onNodeWithText("tester@example.com").assertDoesNotExist()
            compose.onNodeWithTag("device_loading").assertDoesNotExist()
            compose.mainClock.advanceTimeBy(800L)
            compose.onNodeWithTag("device_loading").assertIsDisplayed()
            compose.onNodeWithText("tester@example.com").assertDoesNotExist()
            compose.runOnIdle { state.value = com.example.cloud.DeviceAccess.Retry }
            compose.mainClock.autoAdvance = true
            compose.onNodeWithTag("device_loading").assertDoesNotExist()
            compose.onNodeWithTag("device_continue").performScrollTo().assertIsDisplayed()
        }
    }

    @Test
    fun transferRequiresAnExplicitChoiceAndRetryDoesNotSayTransfer() {
        val state = mutableStateOf<com.example.cloud.DeviceAccess>(com.example.cloud.DeviceAccess.Confirm("one"))
        var confirmed = 0
        var canceled = 0
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    NumSparkTheme {
                        com.example.ui.DeviceAccessPrompt(state.value, "tester@example.com",
                            onContinue = { confirmed++ }, onCancel = { canceled++ })
                    }
                }
            }
            compose.onNodeWithText("tester@example.com").assertIsDisplayed()
            compose.onNodeWithTag("device_cancel").performScrollTo().performClick()
            compose.runOnIdle {
                assertEquals(1, canceled)
                assertEquals(0, confirmed)
            }
            compose.onNodeWithTag("device_continue").performScrollTo().performClick()
            compose.runOnIdle {
                assertEquals(1, confirmed)
                state.value = com.example.cloud.DeviceAccess.Retry
            }
            compose.onNodeWithText("Try again").assertExists()
            compose.onNodeWithText("Continue on this device").assertDoesNotExist()
            compose.runOnIdle { state.value = com.example.cloud.DeviceAccess.ServiceUnavailable }
            compose.onNodeWithText("Device checks are unavailable").assertExists()
            compose.onNodeWithText("Try again").assertExists()
        }
    }

    @Test
    fun failedRoundOffersRetryAndDoesNotShowAnOldScore() {
        var retries = 0
        val state = mutableStateOf<com.example.viewmodel.RoundSave>(com.example.viewmodel.RoundSave.Saving)
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                activity.setContent {
                    NumSparkTheme {
                        com.example.ui.screens.RoundSaveStatus(state.value) {}
                    }
                }
            }
            compose.onNodeWithText("Saving results…").assertIsDisplayed()
            compose.onNodeWithTag("arcade_play_again").assertDoesNotExist()
            compose.runOnIdle {
                state.value = com.example.viewmodel.RoundSave.Failed { retries++ }
            }
            compose.onNodeWithText("Try again").performClick()
            compose.runOnIdle { assertEquals(1, retries) }
        }
    }

    @Test
    fun trainReturnsToHomeFromEveryTabIncludingRestoredTabs() {
        ActivityScenario.launch(MainActivity::class.java).use {
            val home = "home_mascot_avatar"
            fun waitForHome(visible: Boolean) {
                compose.waitUntil(8000) {
                    compose.onAllNodesWithTag(home, useUnmergedTree = true)
                        .fetchSemanticsNodes().isNotEmpty() == visible
                }
            }
            waitForHome(true)
            for (tab in listOf("quests", "games", "stats", "vault", "games")) {
                compose.onNodeWithTag("nav_$tab", useUnmergedTree = true).performClick()
                waitForHome(false)
                compose.onNodeWithTag("nav_home", useUnmergedTree = true).performClick()
                waitForHome(true)
                compose.onNodeWithTag(home, useUnmergedTree = true).assertIsDisplayed()
            }
        }
    }

    @Test
    fun rivalsExplainsOfflinePlayAndShowsAccountActionsOnReconnect() {
        val online = mutableStateOf(false)
        val guest = mutableStateOf(true)
        var action = ""
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { host ->
                host.setContent {
                    NumSparkTheme {
                        com.example.rivals.RivalsAccessDialog(online.value, guest.value, "mascot_pip",
                            signUp = { action = "signup" }, signIn = { action = "login" },
                            splitDuel = { action = "split" }, dismiss = {})
                    }
                }
            }
            compose.onNodeWithText("Create account").assertDoesNotExist()
            compose.onNodeWithText("Split-Screen Duel").performClick()
            compose.runOnIdle {
                org.junit.Assert.assertEquals("split", action)
                online.value = true
            }
            compose.onNodeWithText("Create account").performClick()
            compose.runOnIdle { org.junit.Assert.assertEquals("signup", action) }
            compose.onNodeWithText("Sign in").performClick()
            compose.runOnIdle {
                org.junit.Assert.assertEquals("login", action)
                guest.value = false
                online.value = false
            }
            compose.onNodeWithText("Sign in").assertDoesNotExist()
            compose.onNodeWithText("Create account").assertDoesNotExist()
            compose.onNodeWithText("Reconnect to play", substring = true).assertExists()
        }
    }

    @Test
    fun onboardingOffersGoogleSkipAndEmailSignup() {
        var googleClicks = 0
        var skipped = false
        ActivityScenario.launch(MainActivity::class.java).use { activity ->
            activity.onActivity { host ->
                host.setContent {
                    NumSparkTheme {
                        com.example.ui.screens.AuthScreen(profile = UserProfileEntity(),
                            onboarding = true, onGoogleSignIn = { googleClicks++ }, onBack = { skipped = true })
                    }
                }
            }
            compose.onNodeWithText("Keep your progress on every device.").assertExists()
            compose.onNodeWithTag("auth_google_button").performScrollTo().performClick()
            compose.runOnIdle { org.junit.Assert.assertEquals(1, googleClicks) }
            compose.onNodeWithTag("onboarding_login").assertExists()
            compose.onNodeWithTag("onboarding_skip").performScrollTo().performClick()
            compose.runOnIdle { org.junit.Assert.assertTrue(skipped) }
            compose.onNodeWithTag("auth_continue_offline_button").assertDoesNotExist()
            compose.onNodeWithTag("onboarding_email").performScrollTo().performClick()
            compose.onNodeWithText("Create your account").assertExists()
        }
    }

    @Test
    fun freyaClaimAppearsOnlyAtFifteenAndChangesForOwners() {
        val progress = mutableStateOf(com.example.data.repository.FreyaProgress(14))
        val owner = mutableStateOf(false)
        var clicks = 0
        ActivityScenario.launch(MainActivity::class.java).use { activity ->
            activity.onActivity { host ->
                host.setContent {
                    NumSparkTheme {
                        com.example.ui.components.FreyaStreakReward(progress.value, owner.value, { clicks++ }) {}
                    }
                }
            }
            compose.onNodeWithText("14 / 15 days").assertExists()
            compose.onNodeWithTag("claim_freya").assertDoesNotExist()
            compose.runOnIdle { progress.value = com.example.data.repository.FreyaProgress(15, 20000L) }
            compose.onNodeWithText("Claim Freya").performClick()
            compose.runOnIdle { owner.value = true }
            compose.onNodeWithText("Claim 6,000 coins").performClick()
            compose.runOnIdle {
                org.junit.Assert.assertEquals(2, clicks)
                progress.value = com.example.data.repository.FreyaProgress(15, claimed = true)
            }
            compose.onNodeWithTag("claim_freya").assertDoesNotExist()
            compose.onNodeWithText("Freya unlocked").assertExists()
        }
    }

    @Test
    fun storeUsesLivePriceAndBlocksUnavailableCheckout() {
        val productId = "pack_bundle_starter"
        val buyTag = "store_buy_pack_$productId"
        val signedIn = mutableStateOf(true)
        val flags = mutableStateOf(RemoteFeatureFlags(storeCurrencyPacksEnabled = true))
        val billing = mutableStateOf(BillingUiState(isBillingReady = true, ordersUnavailable = false, offers = mapOf(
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
            val packHeight = compose.onNodeWithTag("store_pack_$productId").getUnclippedBoundsInRoot().let { it.bottom - it.top }
            org.junit.Assert.assertTrue("Compact pack should fit in 144dp, was $packHeight", packHeight <= 144.dp)
            compose.onNodeWithTag(buyTag).assertTextContains("₹99.00").assertIsEnabled().performClick()
            assertEquals(productId, clicked)
            compose.runOnIdle { billing.value = billing.value.copy(isLoadingOffers = true) }
            compose.onNodeWithTag(buyTag).assertTextContains("₹99.00").assertIsNotEnabled()
            compose.runOnIdle { billing.value = billing.value.copy(isLoadingOffers = false) }
            compose.runOnIdle { signedIn.value = false }
            compose.onNodeWithTag(buyTag).assertTextContains("Sign in").assertIsEnabled()
            compose.runOnIdle { billing.value = BillingUiState(statusNotice = "Couldn't connect to Google Play.") }
            list.performScrollToNode(hasTestTag("store_retry_billing"))
            compose.onNodeWithTag("store_retry_billing").performClick()
            assertEquals(1, retries)
            list.performScrollToNode(hasTestTag(buyTag))
            compose.onNodeWithTag(buyTag).assertTextContains("Unavailable").assertIsNotEnabled()
            compose.runOnIdle {
                signedIn.value = true
                flags.value = RemoteFeatureFlags(storeCurrencyPacksEnabled = false)
            }
            list.performScrollToNode(hasTestTag("store_retry_billing"))
            compose.onNodeWithTag("store_retry_billing").performClick()
            assertEquals(2, retries)
            list.performScrollToNode(hasTestTag("store_packs_coming_soon_card"))
            compose.onNodeWithTag(buyTag).assertDoesNotExist()
        }
    }
}
