package com.example.ui.components

import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.example.billing.BillingUiState
import com.example.billing.StorePackCatalog
import com.example.data.local.UserProfileEntity
import com.example.data.model.GameCatalog
import com.example.data.model.RewardCategory
import com.example.data.model.RewardItem

internal data class StoreCatalog(
    val limited: Set<String>,
    val themes: List<RewardItem>,
    val coats: List<RewardItem>
)

@Composable
internal fun rememberStoreCatalog(
    profile: UserProfileEntity, unlockedRewardIds: Set<String>, todayEpochDay: Long
): StoreCatalog {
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

    return remember(limitedMascotIds, allLimitedThemes, allCollectorCoats) {
        StoreCatalog(limitedMascotIds, allLimitedThemes, allCollectorCoats)
    }
}

internal fun availablePacks(enabled: Boolean, billing: BillingUiState): Set<String> {
    if (!enabled || billing.isLoadingOffers || billing.isConnecting || billing.checkoutPaused ||
        billing.ordersUnavailable || billing.checkingOrders) return emptySet()
    return StorePackCatalog.packs.map { it.productId }.filterTo(mutableSetOf()) {
        billing.hasLiveOffer(it) && it !in billing.pendingProductIds && it !in billing.verifyingProductIds
    }
}

internal class StoreNews(
    account: String,
    read: (String) -> Set<String>,
    private val save: (String, Set<String>) -> Unit
) {
    private val visitKey = "visit:$account"
    private val viewedKey = "viewed:$account"
    private var visited by mutableStateOf(read(visitKey))
    private var viewed = read(viewedKey)

    fun hasUpdates(ids: Set<String>) = ids.any { it !in visited }
    fun viewedSnapshot(): Set<String> = viewed

    fun visit(ids: Set<String>) {
        if (!hasUpdates(ids)) return
        visited = visited + ids
        save(visitKey, visited)
    }

    fun markViewed(ids: Set<String>) {
        if (viewed.containsAll(ids)) return
        viewed = viewed + ids
        save(viewedKey, viewed)
    }
}

internal data class StoreUpdates(val news: StoreNews, val ids: Set<String>)
internal val LocalStoreUpdates = compositionLocalOf<StoreUpdates?> { null }

@Composable
internal fun rememberStoreUpdates(
    account: String, profile: UserProfileEntity, owned: Set<String>, today: Long,
    enabled: Boolean, billing: BillingUiState
): StoreUpdates {
    val context = LocalContext.current.applicationContext
    val news = remember(context, account) {
        val prefs = context.getSharedPreferences("store_discovery", 0)
        StoreNews(account, { prefs.getStringSet(it, null).orEmpty() }) { key, ids ->
            prefs.edit().putStringSet(key, ids).apply()
        }
    }
    val catalog = rememberStoreCatalog(profile, owned, today)
    return remember(news, catalog, owned, enabled, billing) {
        val ids = (catalog.themes + catalog.coats).map { it.id }.toSet() - owned
        StoreUpdates(news, ids + availablePacks(enabled, billing))
    }
}

internal fun Modifier.storeDot(show: Boolean, inset: Int = 12): Modifier {
    if (!show) return this
    return semantics { stateDescription = "New in store" }.drawWithContent {
        drawContent()
        val center = Offset(size.width - inset.dp.toPx(), inset.dp.toPx())
        drawCircle(Color.White, 5.5.dp.toPx(), center)
        drawCircle(Color(0xFFE11D48), 4.dp.toPx(), center)
    }
}
