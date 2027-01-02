package com.example.ui.screens

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.billing.BillingUiState
import com.example.billing.gemSavings
import com.example.billing.validPlayOrder
import com.example.billing.StorePackCatalog
import com.example.billing.artId
import com.example.billing.packSections
import com.example.cloud.RemoteFeatureFlags
import com.example.data.local.UserProfileEntity
import com.example.data.model.GameCatalog
import com.example.data.model.MascotDefinition
import com.example.data.model.RewardCategory
import com.example.data.model.RewardItem
import com.example.ui.components.AtmosphericScreenCanvas
import com.example.ui.components.ChunkyButton
import com.example.ui.components.CleanCard
import com.example.ui.components.MascotAvatar2D
import com.example.ui.components.ObsidianHeroCard
import com.example.ui.components.PipMood
import com.example.ui.components.SectionHeader
import com.example.ui.components.SegmentedControl
import com.example.ui.components.UnifiedStatusPill
import com.example.ui.theme.BricolageFontFamily
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import com.example.util.formatCompactCurrency

private enum class StoreTab(val label: String) {
    FEATURED("Featured"),
    THEMES("Themes"),
    COATS("Coats")
}

private enum class CoatFilter(val label: String) {
    ALL("All Coats"),
    LIMITED("Limited"),
    CHAMPION("Champion")
}

@Composable
fun StoreScreen(
    profile: UserProfileEntity,
    unlockedRewardIds: Set<String>,
    todayEpochDay: Long,
    onBuyOrEquipMascot: (MascotDefinition) -> Unit,
    onBuyOrEquipReward: (RewardItem) -> Unit,
    onBuyStreakFreeze: () -> Unit,
    onBuyPrestigeStar: () -> Unit,
    onOpenStudio: () -> Unit,
    billingState: BillingUiState = BillingUiState(),
    remoteFlags: RemoteFeatureFlags = RemoteFeatureFlags(),
    isSignedIn: Boolean = false,
    checkoutPaused: Boolean = false,
    onPurchasePack: (android.app.Activity?, String) -> Unit = { _, _ -> },
    onRetryBilling: () -> Unit = {},
    onDismissRefundNotice: () -> Unit = {},
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onRecoverReceipt: (String) -> Unit = {},
    currency: String? = null,
    clearCurrency: () -> Unit = {},
    onOrders: () -> Unit = {},
    onSupport: () -> Unit = {}
) {
    val palette = LocalNumSparkPalette.current
    val activity = LocalActivity.current
    var selectedTab by remember { mutableStateOf(StoreTab.FEATURED) }
    var selectedCoatFilter by remember { mutableStateOf(CoatFilter.ALL) }

    val limitedMascotIds = remember {
        setOf(
            GameCatalog.FROST_QUEEN_MASCOT_ID,
            GameCatalog.AURELIA_MASCOT_ID,
            GameCatalog.WUKONG_MASCOT_ID,
            GameCatalog.RUNE_MASCOT_ID,
            GameCatalog.REI_MASCOT_ID,
            GameCatalog.VESPA_MASCOT_ID,
            GameCatalog.RIO_MASCOT_ID,
            GameCatalog.AKARI_MASCOT_ID
        )
    }

    // Show only released/active Limited Character Full-App UI Themes in the Store
    val allLimitedThemes = remember(com.example.data.model.CompanionFeed.current.value, unlockedRewardIds, profile.frostEventFirstSeenEpochDay, todayEpochDay) {
        GameCatalog.rewards.filter { reward ->
            reward.category == RewardCategory.THEME &&
                reward.id != GameCatalog.DEFAULT_THEME_ID &&
                GameCatalog.isRewardVisibleInShop(
                    item = reward,
                    unlockedRewardIds = unlockedRewardIds,
                    firstSeenEpochDay = profile.frostEventFirstSeenEpochDay,
                    todayEpochDay = todayEpochDay
                )
        }
    }

    // Collector Coats moved out of Featured into the dedicated Coats tab (excluding unreleased mascots)
    val allCollectorCoats = remember(com.example.data.model.CompanionFeed.current.value, unlockedRewardIds, profile.frostEventFirstSeenEpochDay, todayEpochDay) {
        GameCatalog.rewards.filter { reward ->
            reward.category == RewardCategory.COLOR &&
                reward.id != "color_default" &&
                (reward.exclusiveMascotId in limitedMascotIds || reward.costGems > 0 || reward.costCoins >= 550) &&
                GameCatalog.isRewardVisibleInShop(
                    item = reward,
                    unlockedRewardIds = unlockedRewardIds,
                    firstSeenEpochDay = profile.frostEventFirstSeenEpochDay,
                    todayEpochDay = todayEpochDay
                )
        }
    }

    val filteredCollectorCoats = remember(allCollectorCoats, selectedCoatFilter, limitedMascotIds) {
        when (selectedCoatFilter) {
            CoatFilter.ALL -> allCollectorCoats.sortedByDescending { it.exclusiveMascotId in limitedMascotIds }
            CoatFilter.LIMITED -> allCollectorCoats.filter { it.exclusiveMascotId in limitedMascotIds }
            CoatFilter.CHAMPION -> allCollectorCoats.filter { it.exclusiveMascotId !in limitedMascotIds }
        }
    }
    val limitedThemePairs = remember(allLimitedThemes) { allLimitedThemes.chunked(2) }
    val featuredCoatPairs = remember(allCollectorCoats, limitedMascotIds) {
        allCollectorCoats
            .sortedByDescending { it.exclusiveMascotId in limitedMascotIds }
            .take(4)
            .chunked(2)
    }
    val filteredCollectorCoatPairs = remember(filteredCollectorCoats) { filteredCollectorCoats.chunked(2) }

    val storeCurrencyPacks = remember(currency, billingState.catalog) {
        billingState.catalog.packs.filter {
            when (currency) {
                "gems" -> it.gemsGranted > 0
                "coins" -> it.coinsGranted > 0
                else -> true
            }
        }
    }
    val savings = if (currency == "coins") emptyMap() else billingState.gemSavings()
    var showReceipt by remember(onRecoverReceipt) { mutableStateOf(false) }
    val allowLookup = isSignedIn && !checkoutPaused && billingState.orderLookupEnabled
    val isLoadingPrices = billingState.isConnecting || billingState.isLoadingOffers

    fun checkoutLabel(productId: String): String = when {
        billingState.isPurchasingProductId == productId -> "Opening..."
        productId in billingState.verifyingProductIds -> "Checking..."
        productId in billingState.pendingProductIds -> "Pending..."
        isLoadingPrices && !billingState.hasLiveOffer(productId) -> "Checking…"
        !billingState.hasLiveOffer(productId) -> "Unavailable"
        !isSignedIn -> "Sign in"
        else -> billingState.offers.getValue(productId).formattedPrice
    }

    val listState = androidx.compose.runtime.key(currency) { androidx.compose.foundation.lazy.rememberLazyListState() }
    androidx.activity.compose.BackHandler(enabled = currency != null) { clearCurrency() }
    AtmosphericScreenCanvas(scrollState = listState, modifier = modifier, auraColor = Color(0xFF38BDF8)) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("store_screen"),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Clean Header with compact Coins | Gems pill + Studio link (No Spark Treasury Card)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = {
                                SoundEffectEngine.playTap()
                                if (currency == null) onBack() else clearCurrency()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("store_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Text(
                            text = "Store",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = BricolageFontFamily,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        UnifiedStatusPill(
                            coins = profile.sparkCoins,
                            gems = profile.sparkGems
                        )
                        Surface(
                            onClick = {
                                SoundEffectEngine.playTap()
                                onOpenStudio()
                            },
                            shape = RoundedCornerShape(50),
                            color = palette.subtleSurface,
                            border = BorderStroke(0.9.dp, palette.border.copy(alpha = 0.7f)),
                            modifier = Modifier.testTag("store_open_studio_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Palette,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Studio",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            item(key = "payment_help") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    TextButton(onClick = onOrders, modifier = Modifier.testTag("store_history")) { Text("Order history") }
                    TextButton(onClick = onSupport, modifier = Modifier.testTag("store_support")) { Text("Email support") }
                }
            }

            // Tab Switcher
            if (currency == null) item {
                SegmentedControl(
                    options = StoreTab.entries,
                    selected = selectedTab,
                    labelFor = { it.label },
                    tagFor = { "store_tab_${it.name.lowercase()}" },
                    onSelect = {
                        SoundEffectEngine.playTap()
                        selectedTab = it
                    }
                )
            }

            if (currency == null) when (selectedTab) {
                StoreTab.FEATURED -> {
                    val featured = GameCatalog.mascots.filter {
                        it.isLimitedTime && it.id != GameCatalog.RUNE_MASCOT_ID && it.id in unlockedRewardIds &&
                            GameCatalog.isMascotVisibleInShop(it, true, profile.frostEventFirstSeenEpochDay, todayEpochDay)
                    }
                    if (GameCatalog.unreleasedCompanionsEnabled && GameCatalog.RUNE_MASCOT_ID in unlockedRewardIds) {
                        item(key = "rune_themes") {
                            RuneBanner(dawn = true, action = "Open Studio", onClick = onOpenStudio)
                        }
                    }
                    if (featured.isNotEmpty()) item(key = "limited_companions") {
                        LimitedShelf(featured, dark = palette.isDark, open = onOpenStudio)
                    }
                    item {
                        SectionHeader(
                            title = "Full-App UI Themes",
                            subtitle = remoteFlags.storeBannerTagline
                        )
                    }

                    items(
                        items = limitedThemePairs,
                        key = { pair -> "featured_theme_${pair.joinToString("_") { it.id }}" }
                    ) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEach { item ->
                                StoreRewardGridCard(
                                    item = item,
                                    profile = profile,
                                    unlockedRewardIds = unlockedRewardIds,
                                    onBuyOrEquipReward = onBuyOrEquipReward,
                                    onOpenStudio = onOpenStudio,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }

                    item {
                        SectionHeader(
                            title = "Boosts & Prestige",
                            subtitle = "Streak protection & profile mastery stars"
                        )
                    }

                    item {
                        StoreBoostsAndPrestigeRow(
                            profile = profile,
                            onBuyStreakFreeze = onBuyStreakFreeze,
                            onBuyPrestigeStar = onBuyPrestigeStar
                        )
                    }

                    item {
                        SectionHeader(
                            title = "Featured Collector Coats",
                            subtitle = "Signature & champion finishes",
                            trailing = {
                                Surface(
                                    onClick = {
                                        SoundEffectEngine.playTap()
                                        selectedTab = StoreTab.COATS
                                    },
                                    shape = RoundedCornerShape(50),
                                    color = palette.subtleSurface
                                ) {
                                    Text(
                                        text = "See All",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = palette.emeraldDeep,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        )
                    }

                    items(
                        items = featuredCoatPairs,
                        key = { pair -> "featured_coat_${pair.joinToString("_") { it.id }}" }
                    ) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEach { coat ->
                                StoreRewardGridCard(
                                    item = coat,
                                    profile = profile,
                                    unlockedRewardIds = unlockedRewardIds,
                                    onBuyOrEquipReward = onBuyOrEquipReward,
                                    onOpenStudio = onOpenStudio,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }

                StoreTab.THEMES -> {
                    item {
                        SectionHeader(
                            title = "Full-App UI Themes",
                            subtitle = "Transforms every screen with custom atmospheres"
                        )
                    }

                    items(
                        items = limitedThemePairs,
                        key = { pair -> "themes_tab_${pair.joinToString("_") { it.id }}" }
                    ) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEach { item ->
                                StoreRewardGridCard(
                                    item = item,
                                    profile = profile,
                                    unlockedRewardIds = unlockedRewardIds,
                                    onBuyOrEquipReward = onBuyOrEquipReward,
                                    onOpenStudio = onOpenStudio,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }

                    item {
                        SectionHeader(
                            title = "Boosts & Prestige",
                            subtitle = "Streak protection & profile mastery stars"
                        )
                    }

                    item {
                        StoreBoostsAndPrestigeRow(
                            profile = profile,
                            onBuyStreakFreeze = onBuyStreakFreeze,
                            onBuyPrestigeStar = onBuyPrestigeStar
                        )
                    }
                }

                StoreTab.COATS -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Collector Coats",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = BricolageFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(CoatFilter.entries) { filter ->
                                    val active = selectedCoatFilter == filter
                                    Surface(
                                        onClick = {
                                            SoundEffectEngine.playTap()
                                            selectedCoatFilter = filter
                                        },
                                        shape = RoundedCornerShape(50),
                                        color = if (active) palette.emerald else palette.subtleSurface,
                                        modifier = Modifier.testTag("store_coat_filter_${filter.name.lowercase()}")
                                    ) {
                                        Text(
                                            text = filter.label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (active) palette.contentColorFor(palette.emerald) else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    items(
                        items = filteredCollectorCoatPairs,
                        key = { pair -> "coats_tab_${selectedCoatFilter.name}_${pair.joinToString("_") { it.id }}" }
                    ) { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEach { coat ->
                                StoreRewardGridCard(
                                    item = coat,
                                    profile = profile,
                                    unlockedRewardIds = unlockedRewardIds,
                                    onBuyOrEquipReward = onBuyOrEquipReward,
                                    onOpenStudio = onOpenStudio,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Gem & Coin Packs
            item {
                SectionHeader(
                    title = when (currency) {
                        "coins" -> "Coin Packs"
                        "gems" -> "Gem Packs"
                        else -> "Gem & Coin Packs"
                    },
                    subtitle = when {
                        checkoutPaused && !isSignedIn -> "Sign in to check purchases and pack availability."
                        checkoutPaused -> "Connect and finish account sync to check purchases."
                        billingState.checkingOrders -> "Checking Google Play orders and your balance…"
                        isSignedIn && billingState.ordersUnavailable -> "Order check incomplete. Retry Google Play. If you were charged, don’t buy again."
                        !remoteFlags.storeCurrencyPacksEnabled -> "New pack purchases are closed."
                        billingState.checkoutPaused -> billingState.catalog.message.ifBlank { "New purchases are paused." } + " You can still recover existing orders."
                        isLoadingPrices && billingState.offers.isEmpty() -> "Loading prices from Google Play…"
                        billingState.ordersUnavailable -> "Can’t check past purchases. Retry Google Play before buying."
                        billingState.verifyingProductIds.isNotEmpty() -> "Checking your purchase. If it takes a while, retry Google Play. Please don’t buy again."
                        billingState.statusNotice != null -> billingState.statusNotice
                        !isSignedIn -> "Sign in to buy packs with Google Play."
                        savings.isNotEmpty() -> "Savings per gem vs. Spark Pouch."
                        else -> "Checkout through Google Play."
                    }
                )
            }

            if (allowLookup) {
                item(key = "recover_play_order") {
                    val canRecover = !billingState.recoveringReceipt && !billingState.checkingOrders &&
                        billingState.isPurchasingProductId == null
                    if (showReceipt && canRecover) {
                        ReceiptForm(onDismiss = { showReceipt = false }, onConfirm = {
                            showReceipt = false
                            onRecoverReceipt(it)
                        })
                    } else TextButton(
                        onClick = { showReceipt = true },
                        enabled = canRecover,
                        modifier = Modifier.testTag("recover_play_order")
                    ) {
                        Text(if (billingState.recoveringReceipt) "Checking order…" else "Recover a Google Play purchase")
                    }
                }
            }
            if (billingState.pendingProductIds.isNotEmpty()) {
                item {
                    val pendingNames = billingState.pendingProductIds.mapNotNull { pid ->
                        StorePackCatalog.byProductId(pid)?.title ?: pid
                    }.joinToString(", ")
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.skySoft,
                        border = BorderStroke(1.dp, palette.sky.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("store_pending_purchase_banner")
                    ) {
                        Text(
                            text = "Waiting for Google Play ($pendingNames). Reopen the app online with this account. If charged, keep your Google Play receipt and don’t buy again.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.skyDeep,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                        )
                    }
                }
            }

            val refundedNotice = billingState.refundedNotice
            if (refundedNotice != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = palette.coralSoft,
                        border = BorderStroke(1.dp, palette.coral.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("store_refunded_notice_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = refundedNotice,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.coralDeep,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = onDismissRefundNotice,
                                modifier = Modifier.testTag("store_dismiss_refund_notice")
                            ) {
                                Text(
                                    text = "Dismiss",
                                    color = palette.coralDeep,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            if ((isSignedIn || remoteFlags.storeCurrencyPacksEnabled) && !isLoadingPrices &&
                !billingState.checkingOrders && (billingState.ordersUnavailable ||
                    billingState.pendingProductIds.isNotEmpty() || billingState.verifyingProductIds.isNotEmpty() ||
                    billingState.statusNotice != null || checkoutPaused ||
                    (remoteFlags.storeCurrencyPacksEnabled && billingState.checkoutPaused))) {
                item {
                    TextButton(onClick = onRetryBilling, modifier = Modifier.testTag("store_retry_billing")) {
                        Text(if (checkoutPaused) "Retry account sync" else "Retry Google Play")
                    }
                }
            }

            if (remoteFlags.storeCurrencyPacksEnabled) {
                val best = savings.maxByOrNull { it.value }?.takeIf { candidate ->
                    savings.size == storeCurrencyPacks.count { it.coinsGranted == 0 && it.gemsGranted > 0 } - 1 && savings.values.count { it == candidate.value } == 1
                }?.key
                for (section in packSections(storeCurrencyPacks)) {
                    val (bundlePacks, standardPacks) = section.partition { it.coinsGranted > 0 && it.gemsGranted > 0 }

                    items(bundlePacks, key = { it.productId }) { pack ->
                        val accentColor = Color(0xFF00785C)
                        val liveOffer = billingState.offers[pack.productId]
                        val buttonText = checkoutLabel(pack.productId)
                        val promoPillText = liveOffer?.discountBadge ?: pack.badgeText
                        val isPlayDiscountActive = liveOffer?.discountBadge != null
                        CleanCard(
                            contentPadding = PaddingValues(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("store_pack_${pack.productId}")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    PackArt(pack.artId, Modifier.size(72.dp))
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        if (!promoPillText.isNullOrBlank()) {
                                            Box(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .background(
                                                        if (isPlayDiscountActive) Color(0xFFB51D48)
                                                        else accentColor.copy(alpha = 0.16f)
                                                    )
                                                    .padding(horizontal = 9.dp, vertical = 3.dp)
                                            ) {
                                                Text(
                                                    text = promoPillText,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = FontWeight.ExtraBold,
                                                        letterSpacing = 0.4.sp
                                                    ),
                                                    color = if (isPlayDiscountActive) Color.White else palette.emeraldDeep,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        Text(
                                            text = pack.title,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontFamily = BricolageFontFamily,
                                                fontWeight = FontWeight.ExtraBold
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${pack.gemsGranted} Gems + ${formatCompactCurrency(pack.coinsGranted)} Coins",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(
                                        horizontalAlignment = Alignment.End,
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        ChunkyButton(
                                            text = buttonText,
                                            originalPrice = liveOffer?.formattedFullPrice?.takeIf { buttonText == liveOffer.formattedPrice },
                                            horizontalPadding = 8.dp,
                                            wrapLabel = true,
                                            enabled = billingState.canStartCheckout(pack.productId),
                                            containerColor = accentColor,
                                            contentColor = Color.White,
                                            height = 46.dp,
                                            onClick = {
                                                SoundEffectEngine.playTap()
                                                onPurchasePack(activity, pack.productId)
                                            },
                                            testTag = "store_buy_pack_${pack.productId}",
                                            modifier = Modifier.width(104.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    items(
                        items = standardPacks.chunked(2),
                        key = { pair -> "pack_row_${pair.joinToString("_") { it.productId }}" }
                    ) { pair ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(IntrinsicSize.Max),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            pair.forEach { pack ->
                                val isGemPack = pack.gemsGranted > 0
                                val accentColor = when (pack.productId) {
                                    "pack_gems_starter" -> Color(0xFF036994)
                                    "pack_gems_scholar" -> Color(0xFF075DB3)
                                    "pack_gems_sovereign" -> Color(0xFF6334CC)
                                    else -> Color(0xFFF59E0B)
                                }
                                val liveOffer = billingState.offers[pack.productId]
                                val buttonText = checkoutLabel(pack.productId)
                                val saving = savings[pack.productId]
                                val promoPillText = liveOffer?.discountBadge
                                    ?: pack.badgeText?.takeIf { it == "FEATURED" }
                                    ?: saving?.let { "SAVE $it%" }
                                    ?: pack.badgeText
                                CleanCard(
                                    contentPadding = PaddingValues(16.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .testTag("store_pack_${pack.productId}")
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier.heightIn(min = 48.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            if (!promoPillText.isNullOrBlank()) {
                                                Column(
                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(Color(0xFFB51D48))
                                                        .padding(horizontal = 4.dp, vertical = 5.dp)
                                                ) {
                                                    Text(
                                                        text = promoPillText,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.Black,
                                                        color = Color.White,
                                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                                    )
                                                    if (saving != null) {
                                                        Text(
                                                            "per gem vs Spark",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = Color.White
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        PackArt(pack.artId, Modifier.size(84.dp))
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = pack.amountLabel,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.ExtraBold
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = pack.title,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        if (best == pack.productId) {
                                            Text("Best value", style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                        }
                                        Spacer(Modifier.weight(1f))
                                        ChunkyButton(
                                            text = buttonText,
                                            originalPrice = liveOffer?.formattedFullPrice?.takeIf { buttonText == liveOffer.formattedPrice },
                                            horizontalPadding = 8.dp,
                                            wrapLabel = true,
                                            enabled = billingState.canStartCheckout(pack.productId),
                                            containerColor = accentColor,
                                            contentColor = if (isGemPack) Color.White else palette.contentColorFor(accentColor),
                                            height = 48.dp,
                                            onClick = {
                                                SoundEffectEngine.playTap()
                                                onPurchasePack(activity, pack.productId)
                                            },
                                            testTag = "store_buy_pack_${pack.productId}",
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                            if (pair.size == 1) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            } else {
                item {
                    ObsidianHeroCard(
                        glowColor = palette.sky,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("store_packs_coming_soon_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(palette.heroAccent.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = palette.heroAccent,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = palette.heroAccent.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, palette.heroAccent.copy(alpha = 0.35f))
                                ) {
                                    Text(
                                        text = if (checkoutPaused) "UNAVAILABLE" else "CLOSED",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 0.8.sp
                                        ),
                                        color = palette.heroAccent,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                Text(
                                    text = "Starter Pack & Currency Vaults",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = BricolageFontFamily,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = palette.heroInk
                                )
                                Text(
                                    text = "Keep earning coins and gems through practice. Sign in and connect to check earlier Google Play purchases.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = palette.heroMutedInk
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StoreBoostsAndPrestigeRow(
    profile: UserProfileEntity,
    onBuyStreakFreeze: () -> Unit,
    onBuyPrestigeStar: () -> Unit
) {
    val palette = LocalNumSparkPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        val freezeAtCap = profile.streakFreezes >= GameCatalog.STREAK_FREEZE_MAX
        val canAffordFreeze = profile.sparkCoins >= GameCatalog.STREAK_FREEZE_COST && !freezeAtCap
        CleanCard(
            contentPadding = PaddingValues(15.dp),
            modifier = Modifier.weight(1f)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.skySoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AcUnit,
                        contentDescription = "Streak Freeze",
                        tint = palette.skyDeep,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Text(
                    text = "Streak Freeze",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = BricolageFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${profile.streakFreezes}/${GameCatalog.STREAK_FREEZE_MAX} held · Saves 1 missed day",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
                ChunkyButton(
                    text = if (freezeAtCap) "Max Stocked" else "${GameCatalog.STREAK_FREEZE_COST}c",
                    enabled = !freezeAtCap,
                    containerColor = if (canAffordFreeze) palette.amber else palette.subtleSurface,
                    contentColor = if (canAffordFreeze) palette.contentColorFor(palette.amber) else MaterialTheme.colorScheme.onSurfaceVariant,
                    height = 38.dp,
                    onClick = onBuyStreakFreeze,
                    testTag = "store_buy_streak_freeze",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        val canAffordStar = profile.sparkCoins >= GameCatalog.PRESTIGE_STAR_COST
        CleanCard(
            contentPadding = PaddingValues(15.dp),
            modifier = Modifier.weight(1f)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.amberSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = "Mastery Star",
                        tint = palette.amberDeep,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Text(
                    text = "Mastery Star ★${profile.prestigeStars + 1}",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = BricolageFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "+1 Profile Star & +60 Bond XP",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
                ChunkyButton(
                    text = "${formatCompactCurrency(GameCatalog.PRESTIGE_STAR_COST)}c",
                    containerColor = if (canAffordStar) palette.amber else palette.subtleSurface,
                    contentColor = if (canAffordStar) palette.contentColorFor(palette.amber) else MaterialTheme.colorScheme.onSurfaceVariant,
                    height = 38.dp,
                    onClick = onBuyPrestigeStar,
                    testTag = "store_buy_prestige_star",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun StoreRewardGridCard(
    item: RewardItem,
    profile: UserProfileEntity,
    unlockedRewardIds: Set<String>,
    onBuyOrEquipReward: (RewardItem) -> Unit,
    onOpenStudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalNumSparkPalette.current
    val previewMascotId = item.exclusiveMascotId ?: profile.equippedMascotId
    val unlocked = unlockedRewardIds.contains(item.id)
    val equipped = when (item.category) {
        RewardCategory.COLOR -> profile.equippedMascotId == previewMascotId && profile.equippedColorId == item.id
        RewardCategory.THEME -> profile.equippedThemeId == item.id
        else -> false
    }
    val exclusiveMascot = item.exclusiveMascotId?.let { GameCatalog.getMascotById(it) }
    val lockedByMascot = exclusiveMascot != null &&
        exclusiveMascot.id != "mascot_pip" &&
        !unlockedRewardIds.contains(exclusiveMascot.id) &&
        !unlocked

    val isThemeCategory = item.category == RewardCategory.THEME
    val isFullAppTheme = isThemeCategory && item.id != GameCatalog.DEFAULT_THEME_ID
    val isFrostExclusive = item.exclusiveMascotId == GameCatalog.FROST_QUEEN_MASCOT_ID
    val isAureliaExclusive = item.exclusiveMascotId == GameCatalog.AURELIA_MASCOT_ID
    val isWukongExclusive = item.exclusiveMascotId == GameCatalog.WUKONG_MASCOT_ID

    // Clean short description without repeating "Freya Exclusive · " prefix
    val cleanSubtitle = remember(item.description) {
        item.description.substringAfter("· ", item.description)
    }

    CleanCard(
        borderColor = if (equipped) palette.emerald else Color.Unspecified,
        contentPadding = PaddingValues(14.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            val previewShape = RoundedCornerShape(16.dp)
            val previewBrush = when {
                item.id == GameCatalog.RUNE_DAWN -> Brush.linearGradient(listOf(Color(0xFFFFF4F8), Color(0xFFF4C5DC)))
                item.id == GameCatalog.REI_DAWN -> Brush.linearGradient(listOf(Color(0xFFF5F1FF), Color(0xFFCEBFFF)))
                item.id == GameCatalog.VESPA_DAWN -> Brush.linearGradient(listOf(Color(0xFFE4FFF3), Color(0xFF80EDCE)))
                item.id == GameCatalog.RIO_DAWN -> Brush.linearGradient(listOf(Color(0xFFFFF4CB), Color(0xFF7BDDEB)))
                item.id == GameCatalog.AKARI_DAWN -> Brush.linearGradient(listOf(Color(0xFFFFF5DF), Color(0xFFFFB5C6)))
                item.exclusiveMascotId == GameCatalog.RUNE_MASCOT_ID -> Brush.linearGradient(listOf(Color(0xFF120D26), Color(0xFF593789)))
                item.exclusiveMascotId == GameCatalog.REI_MASCOT_ID -> Brush.linearGradient(listOf(Color(0xFF081426), Color(0xFF164362)))
                item.exclusiveMascotId == GameCatalog.VESPA_MASCOT_ID -> Brush.linearGradient(listOf(Color(0xFF180C2D), Color(0xFF631555)))
                item.exclusiveMascotId == GameCatalog.RIO_MASCOT_ID -> Brush.linearGradient(listOf(Color(0xFF061335), Color(0xFF174E90)))
                item.exclusiveMascotId == GameCatalog.AKARI_MASCOT_ID -> Brush.linearGradient(listOf(Color(0xFF251333), Color(0xFF893650)))
                item.id == GameCatalog.FROST_THEME_GLACIER_ID -> Brush.linearGradient(listOf(Color(0xFFEDEEFF), Color(0xFFC6D0FF)))
                isFrostExclusive -> Brush.linearGradient(listOf(Color(0xFF101440), Color(0xFF223469)))
                isAureliaExclusive -> Brush.linearGradient(listOf(Color(0xFF1A0E2E), Color(0xFF3B1B54)))
                isWukongExclusive -> Brush.linearGradient(listOf(Color(0xFF21090E), Color(0xFF4A141E)))
                else -> Brush.linearGradient(listOf(palette.subtleSurface, palette.subtleSurface))
            }
            val isDarkPreview = (item.exclusiveMascotId == GameCatalog.RUNE_MASCOT_ID && item.id != GameCatalog.RUNE_DAWN) ||
                (item.exclusiveMascotId == GameCatalog.REI_MASCOT_ID && item.id != GameCatalog.REI_DAWN) ||
                (item.exclusiveMascotId == GameCatalog.VESPA_MASCOT_ID && item.id != GameCatalog.VESPA_DAWN) ||
                (item.exclusiveMascotId == GameCatalog.RIO_MASCOT_ID && item.id != GameCatalog.RIO_DAWN) ||
                (item.exclusiveMascotId == GameCatalog.AKARI_MASCOT_ID && item.id != GameCatalog.AKARI_DAWN) ||
                (isFrostExclusive && item.id != GameCatalog.FROST_THEME_GLACIER_ID) || isAureliaExclusive || isWukongExclusive

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(86.dp)
                    .clip(previewShape)
                    .background(previewBrush)
                    .border(
                        width = 1.dp,
                        color = if (item.costGems > 0) Color(0xFF38BDF8).copy(alpha = 0.42f)
                        else palette.border.copy(alpha = 0.45f),
                        shape = previewShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                MascotAvatar2D(
                    mascotId = previewMascotId,
                    mood = PipMood.IDLE,
                    hatId = "hat_none",
                    colorId = if (item.category == RewardCategory.COLOR) item.id else "color_default",
                    fxId = if (isFullAppTheme) item.id else "fx_none",
                    size = 64.dp,
                    animated = equipped
                )

                // Companion tag on TopStart
                if (exclusiveMascot != null) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isDarkPreview) Color.Black.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = exclusiveMascot.name.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp
                            ),
                            color = if (isDarkPreview) Color.White else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                // Tier badge on TopEnd
                if (item.isGift) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF5EEAD4),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = "GIFT",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 9.sp
                            ),
                            color = Color(0xFF042320),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                } else if (item.costGems > 0) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF38BDF8),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = "${item.costGems}G",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 9.sp
                            ),
                            color = Color(0xFF041629),
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = BricolageFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = cleanSubtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            when {
                lockedByMascot -> {
                    Surface(
                        onClick = {
                            SoundEffectEngine.playTap()
                            onOpenStudio()
                        },
                        shape = RoundedCornerShape(50),
                        color = palette.subtleSurface,
                        border = BorderStroke(0.8.dp, palette.border.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Get ${exclusiveMascot.name}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                equipped -> {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = palette.emeraldSoft,
                        border = BorderStroke(0.9.dp, palette.emerald.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (isThemeCategory) "ACTIVE UI" else "EQUIPPED",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold
                            ),
                            color = palette.emeraldDeep,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                }
                unlocked -> {
                    ChunkyButton(
                        text = if (isThemeCategory) "Apply" else "Equip",
                        height = 36.dp,
                        onClick = { onBuyOrEquipReward(item) },
                        testTag = "store_equip_${item.id}",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                else -> {
                    val isGemPriced = item.costGems > 0
                    val isFreeItem = item.costCoins == 0 && item.costGems == 0
                    val canAfford = if (isGemPriced) {
                        profile.sparkGems >= item.costGems
                    } else {
                        profile.sparkCoins >= item.costCoins
                    }
                    val btnLabel = when {
                        item.isGift && isFreeItem -> "Claim Gift"
                        isFreeItem -> "Equip"
                        isGemPriced -> "${formatCompactCurrency(item.costGems)} Gems"
                        else -> "${formatCompactCurrency(item.costCoins)}c"
                    }
                    val itemBg = when {
                        isFreeItem -> palette.emerald
                        isGemPriced && canAfford -> Color(0xFF0284C7)
                        canAfford -> palette.amber
                        else -> palette.subtleSurface
                    }
                    val itemContent = when {
                        isGemPriced && canAfford -> Color.White
                        canAfford || isFreeItem -> palette.contentColorFor(itemBg)
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    ChunkyButton(
                        text = btnLabel,
                        containerColor = itemBg,
                        contentColor = itemContent,
                        leadingIcon = if (isGemPriced) Icons.Rounded.Diamond else null,
                        height = 36.dp,
                        onClick = { onBuyOrEquipReward(item) },
                        testTag = "store_buy_${item.id}",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
internal fun PackArt(productId: String, modifier: Modifier) {
    val asset = when (productId) {
        "pack_bundle_starter" -> com.example.R.drawable.pack_bundle_starter
        "pack_gems_starter" -> com.example.R.drawable.pack_gems_starter
        "pack_gems_scholar" -> com.example.R.drawable.pack_gems_scholar
        "pack_gems_sovereign" -> com.example.R.drawable.pack_gems_sovereign
        "pack_coins_treasury" -> com.example.R.drawable.pack_coins_treasury
        else -> return
    }
    androidx.compose.foundation.Image(
        painter = androidx.compose.ui.res.painterResource(asset),
        contentDescription = null,
        modifier = modifier
    )
}

@Composable
internal fun ReceiptForm(onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    // Keep receipt numbers out of persisted UI state and analytics.
    var number by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Use the Google Play receipt for this Potato Math account. Only completed payments can be recovered.")
        androidx.compose.material3.OutlinedTextField(
            value = number,
            onValueChange = { if (it.length <= 32) number = it },
            label = { Text("Google Play order number") },
            placeholder = { Text("GPA.1234-5678-9012-34567") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("play_order_number")
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("Cancel") }
            TextButton(onClick = { onConfirm(number.trim().uppercase()) }, enabled = validPlayOrder(number)) {
                Text("Check order")
            }
        }
    }
}
