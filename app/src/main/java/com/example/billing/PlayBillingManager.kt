package com.example.billing

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.example.R
import com.example.cloud.AccountRequests
import com.example.cloud.WorkerApiClient
import com.example.cloud.WorkerApiException
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest
import java.text.NumberFormat
import java.util.Collections
import java.util.Currency
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

data class StoreCurrencyPackCatalogItem(
    val productId: String,
    val title: String,
    val amountLabel: String,
    val coinsGranted: Int,
    val gemsGranted: Int,
    val fallbackPriceLabel: String,
    val badgeText: String? = null
)

data class StoreProductOffer(
    val productId: String,
    val formattedPrice: String,
    val isAvailableInPlay: Boolean,
    val formattedFullPrice: String? = null,
    val discountBadge: String? = null
)

data class BillingUiState(
    val isBillingReady: Boolean = false,
    val isConnecting: Boolean = false,
    val isLoadingOffers: Boolean = false,
    val isPurchasingProductId: String? = null,
    val offers: Map<String, StoreProductOffer> = emptyMap(),
    val pendingProductIds: Set<String> = emptySet(),
    val refundedNotice: String? = null,
    val statusNotice: String? = null
) {
    fun hasLiveOffer(productId: String): Boolean = isBillingReady &&
        offers[productId]?.let { it.isAvailableInPlay && it.formattedPrice.isNotBlank() } == true

    fun canStartCheckout(productId: String): Boolean =
        !isConnecting && !isLoadingOffers && isPurchasingProductId == null &&
            productId !in pendingProductIds && hasLiveOffer(productId)
}

object StorePackCatalog {
    val packs = listOf(
        StoreCurrencyPackCatalogItem(
            productId = "pack_bundle_starter",
            title = "Starter Pack",
            amountLabel = "50 Gems + 2,000 Coins",
            coinsGranted = 2000,
            gemsGranted = 50,
            fallbackPriceLabel = "Play SKU",
            badgeText = "STARTER BUNDLE"
        ),
        StoreCurrencyPackCatalogItem(
            productId = "pack_gems_starter",
            title = "Spark Pouch",
            amountLabel = "80 Gems",
            coinsGranted = 0,
            gemsGranted = 80,
            fallbackPriceLabel = "Play SKU"
        ),
        StoreCurrencyPackCatalogItem(
            productId = "pack_gems_scholar",
            title = "Prism Satchel",
            amountLabel = "220 Gems",
            coinsGranted = 0,
            gemsGranted = 220,
            fallbackPriceLabel = "Play SKU",
            badgeText = "10% BONUS"
        ),
        StoreCurrencyPackCatalogItem(
            productId = "pack_gems_sovereign",
            title = "Sovereign Vault",
            amountLabel = "550 Gems",
            coinsGranted = 0,
            gemsGranted = 550,
            fallbackPriceLabel = "Play SKU",
            badgeText = "BEST VALUE"
        ),
        StoreCurrencyPackCatalogItem(
            productId = "pack_coins_treasury",
            title = "Coin Treasury",
            amountLabel = "5,000 Coins",
            coinsGranted = 5000,
            gemsGranted = 0,
            fallbackPriceLabel = "Play SKU",
            badgeText = "MASCOT PACK"
        )
    )

    fun byProductId(productId: String): StoreCurrencyPackCatalogItem? =
        packs.firstOrNull { it.productId == productId }
}

class PlayBillingManager(
    context: Context,
    private val accountUid: String?,
    private val onPersistVerifiedPurchase: suspend (
        tokenHash: String,
        productId: String,
        coinsForToken: Int,
        gemsForToken: Int,
        serverSparkCoins: Int,
        serverSparkGems: Int,
        serverPurchasedCoins: Int,
        serverPurchasedGems: Int,
        label: String,
        alreadyCreditedOnServer: Boolean
    ) -> Boolean,
    private val onRecordPendingPurchase: suspend (
        tokenHash: String,
        productId: String
    ) -> Unit = { _, _ -> },
    private val onApplyRefundedPurchase: suspend (
        tokenHash: String,
        productId: String
    ) -> Unit = { _, _ -> },
    private val onRequireSignIn: () -> Unit,
    private val onBillingMessage: (String) -> Unit
) : PurchasesUpdatedListener {

    companion object {
        private const val TAG = "PlayBilling"
    }

    private val workerBaseUrl: String by lazy {
        runCatching { context.applicationContext.getString(R.string.cloud_worker_base_url) }.getOrDefault("")
    }

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val productDetailsCache = mutableMapOf<String, ProductDetails>()
    private val processingTokens: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())

    private val _uiState = MutableStateFlow(BillingUiState())
    val uiState: StateFlow<BillingUiState> = _uiState.asStateFlow()

    private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
        .setListener(this)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .enableAutoServiceReconnection()
        .build()

    fun start() {
        if (_uiState.value.isConnecting || _uiState.value.isLoadingOffers) return
        if (billingClient.isReady) {
            _uiState.value = _uiState.value.copy(isBillingReady = true)
            queryCatalogAndPendingPurchases()
            return
        }
        _uiState.value = _uiState.value.copy(isConnecting = true, statusNotice = null)
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    _uiState.value = _uiState.value.copy(
                        isBillingReady = true,
                        isConnecting = false,
                        statusNotice = null
                    )
                    queryCatalogAndPendingPurchases()
                } else {
                    Log.w(TAG, "Play Billing unavailable (${billingResult.responseCode}): ${billingResult.debugMessage}")
                    markBillingUnavailable()
                }
            }

            override fun onBillingServiceDisconnected() {
                Log.w(TAG, "Play Billing service disconnected")
                markBillingUnavailable()
            }
        })
    }

    private fun markBillingUnavailable() {
        productDetailsCache.clear()
        _uiState.value = _uiState.value.copy(
            isBillingReady = false,
            isConnecting = false,
            isLoadingOffers = false,
            offers = emptyMap(),
            statusNotice = "Couldn't connect to Google Play."
        )
    }

    private var released = false
    private fun activeAccount() = accountUid?.takeIf {
        !released &&
        it.isNotBlank() && it == Firebase.auth.currentUser?.uid
    }

    private fun Purchase.belongsTo(uid: String) = accountIdentifiers?.obfuscatedAccountId == uid

    fun refreshPurchases() {
        val uid = activeAccount() ?: return
        if (!billingClient.isReady) return
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        billingClient.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                if (activeAccount() != uid) return@queryPurchasesAsync
                val owned = purchases.filter { it.belongsTo(uid) }
                val livePendingIds = owned
                    .filter { it.purchaseState == Purchase.PurchaseState.PENDING }
                    .mapNotNull { it.products.firstOrNull() }
                    .toSet()
                _uiState.value = _uiState.value.copy(pendingProductIds = livePendingIds)
                owned.forEach { handlePurchase(it) }
            }
        }
    }

    suspend fun refreshAndGetOwnedInAppPurchases(): List<Pair<String, String>> {
        val uid = activeAccount() ?: return emptyList()
        if (!billingClient.isReady) return emptyList()
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        return suspendCancellableCoroutine { cont ->
            billingClient.queryPurchasesAsync(params) { result, purchases ->
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    if (activeAccount() != uid) {
                        if (cont.isActive) cont.resume(emptyList())
                        return@queryPurchasesAsync
                    }
                    val owned = purchases.filter { it.belongsTo(uid) }
                    val livePendingIds = owned
                        .filter { it.purchaseState == Purchase.PurchaseState.PENDING }
                        .mapNotNull { it.products.firstOrNull() }
                        .toSet()
                    _uiState.value = _uiState.value.copy(pendingProductIds = livePendingIds)
                    owned.forEach { handlePurchase(it) }
                    val mapped = owned.mapNotNull { p ->
                        val pid = p.products.firstOrNull() ?: return@mapNotNull null
                        pid to p.purchaseToken
                    }
                    if (cont.isActive) cont.resume(mapped)
                } else {
                    if (cont.isActive) cont.resume(emptyList())
                }
            }
        }
    }

    suspend fun getOwnedInAppPurchases(): List<Pair<String, String>> {
        val uid = activeAccount() ?: return emptyList()
        if (!billingClient.isReady) return emptyList()
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        return suspendCancellableCoroutine { cont ->
            billingClient.queryPurchasesAsync(params) { result, purchases ->
                if (!cont.isActive) return@queryPurchasesAsync
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    val mapped = purchases.mapNotNull { p ->
                        if (activeAccount() != uid || !p.belongsTo(uid)) return@mapNotNull null
                        val pid = p.products.firstOrNull() ?: return@mapNotNull null
                        pid to p.purchaseToken
                    }
                    cont.resume(mapped)
                } else {
                    cont.resume(emptyList())
                }
            }
        }
    }

    fun updatePendingFromReconcile(pendingIds: Set<String>, refundedCount: Int) {
        val currentNotice = if (refundedCount > 0) {
            "A canceled/refunded Google Play purchase was reconciled and balances were adjusted."
        } else {
            _uiState.value.refundedNotice
        }
        _uiState.value = _uiState.value.copy(
            pendingProductIds = (_uiState.value.pendingProductIds + pendingIds),
            refundedNotice = currentNotice
        )
    }

    fun dismissRefundedNotice() {
        _uiState.value = _uiState.value.copy(refundedNotice = null)
    }

    private fun queryCatalogAndPendingPurchases() {
        if (_uiState.value.isLoadingOffers) return
        _uiState.value = _uiState.value.copy(isLoadingOffers = true, statusNotice = null)
        val productList = StorePackCatalog.packs.map { pack ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(pack.productId)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        }
        val queryParams = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        billingClient.queryProductDetailsAsync(queryParams) { result, queryProductDetailsResult ->
            if (!billingClient.isReady) {
                markBillingUnavailable()
                return@queryProductDetailsAsync
            }
            productDetailsCache.clear()
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                val offersMap = mutableMapOf<String, StoreProductOffer>()
                queryProductDetailsResult.productDetailsList.forEach { details ->
                    productDetailsCache[details.productId] = details
                    val selectedOffer = selectBestOneTimeOffer(details)
                    val offerPrice = selectedOffer?.formattedPrice
                    if (!offerPrice.isNullOrBlank()) {
                        val discountMetadata = buildOfferDiscountDisplay(
                            priceAmountMicros = selectedOffer.priceAmountMicros,
                            fullPriceMicros = selectedOffer.fullPriceMicros,
                            currencyCode = selectedOffer.priceCurrencyCode,
                            percentageDiscount = selectedOffer.discountDisplayInfo?.percentageDiscount,
                            formattedDiscountAmount = selectedOffer.discountDisplayInfo?.discountAmount?.formattedDiscountAmount
                        )
                        offersMap[details.productId] = StoreProductOffer(
                            productId = details.productId,
                            formattedPrice = offerPrice,
                            isAvailableInPlay = true,
                            formattedFullPrice = discountMetadata.first,
                            discountBadge = discountMetadata.second
                        )
                    }
                }
                _uiState.value = _uiState.value.copy(
                    isLoadingOffers = false,
                    offers = offersMap,
                    statusNotice = if (offersMap.isEmpty()) {
                        "Google Play has no packs available right now."
                    } else null
                )
            } else {
                Log.w(TAG, "queryProductDetailsAsync failed: ${result.responseCode} ${result.debugMessage}")
                _uiState.value = _uiState.value.copy(
                    isLoadingOffers = false,
                    offers = emptyMap(),
                    statusNotice = "Couldn't load prices from Google Play."
                )
            }
            refreshPurchases()
        }
    }

    private fun selectBestOneTimeOffer(details: ProductDetails): ProductDetails.OneTimePurchaseOfferDetails? {
        val list = details.oneTimePurchaseOfferDetailsList
        if (!list.isNullOrEmpty()) {
            return list.minByOrNull { it.priceAmountMicros } ?: list.first()
        }
        return details.oneTimePurchaseOfferDetails
    }

    fun launchPurchase(activity: Activity?, productId: String) {
        if (_uiState.value.isPurchasingProductId != null || productId in _uiState.value.pendingProductIds) return
        val uid = activeAccount()
        if (uid.isNullOrBlank()) {
            onRequireSignIn()
            return
        }
        if (activity == null) {
            onBillingMessage("Unable to open Play checkout from this context.")
            return
        }
        if (!billingClient.isReady) {
            start()
            onBillingMessage("Couldn't connect to Google Play. Try again in a moment.")
            return
        }
        val details = productDetailsCache[productId]
        val offer = details?.let(::selectBestOneTimeOffer)
        if (details == null || offer == null || offer.formattedPrice.isBlank()) {
            queryCatalogAndPendingPurchases()
            onBillingMessage("This pack is currently unavailable in Google Play.")
            return
        }
        val offerToken = offer.offerToken
        val productDetailsParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .apply {
                if (!offerToken.isNullOrEmpty()) {
                    setOfferToken(offerToken)
                }
            }
            .build()

        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productDetailsParams))
            .setObfuscatedAccountId(uid)
            .build()

        _uiState.value = _uiState.value.copy(isPurchasingProductId = productId)
        val launchResult = billingClient.launchBillingFlow(activity, flowParams)
        if (launchResult.responseCode != BillingClient.BillingResponseCode.OK) {
            _uiState.value = _uiState.value.copy(isPurchasingProductId = null)
            onBillingMessage("Checkout canceled or unavailable (${launchResult.responseCode}).")
        }
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        _uiState.value = _uiState.value.copy(isPurchasingProductId = null)
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                purchases?.forEach { handlePurchase(it) }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                onBillingMessage("Purchase cancelled.")
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                refreshPurchases()
            }
            BillingClient.BillingResponseCode.BILLING_UNAVAILABLE -> {
                onBillingMessage("Google Play Billing is unavailable on this device.")
            }
            else -> {
                onBillingMessage("Play Billing returned status ${billingResult.responseCode}.")
            }
        }
    }

    private suspend fun consumePurchaseToken(purchaseToken: String): BillingResult =
        suspendCancellableCoroutine { cont ->
            val consumeParams = ConsumeParams.newBuilder()
                .setPurchaseToken(purchaseToken)
                .build()
            billingClient.consumeAsync(consumeParams) { result, _ ->
                if (cont.isActive) {
                    cont.resume(result)
                }
            }
        }

    private fun sha256Hex(raw: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private fun handlePurchase(purchase: Purchase) {
        val uid = activeAccount() ?: return
        if (!purchase.belongsTo(uid)) return
        val productId = purchase.products.firstOrNull() ?: return
        val catalogPack = StorePackCatalog.byProductId(productId) ?: return
        val localTokenHash = sha256Hex(purchase.purchaseToken)

        if (purchase.purchaseState == Purchase.PurchaseState.PENDING) {
            _uiState.value = _uiState.value.copy(
                pendingProductIds = _uiState.value.pendingProductIds + productId
            )
            if (processingTokens.add("pending_${purchase.purchaseToken}")) {
                scope.launch {
                    try {
                        AccountRequests.serial {
                            if (activeAccount() != uid) return@serial
                            onRecordPendingPurchase(localTokenHash, productId)
                            runCatching {
                                WorkerApiClient.callFunction(
                                    baseUrl = workerBaseUrl,
                                    functionName = "verifyPlayPurchase",
                                    expectedUid = uid,
                                    payload = hashMapOf(
                                        "productId" to productId,
                                        "purchaseToken" to purchase.purchaseToken
                                    )
                                )
                            }
                        }
                    } finally {
                        processingTokens.remove("pending_${purchase.purchaseToken}")
                    }
                }
            }
            onBillingMessage("Payment for ${catalogPack.title} is pending confirmation in Google Play.")
            return
        }
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return

        if (!processingTokens.add(purchase.purchaseToken)) return

        scope.launch {
            try {
                val (alreadyCreditedOnServer, newlyCreditedLocally, label) = AccountRequests.serial {
                    if (activeAccount() != uid) return@serial null
                    // Server verifies token directly with Google Play Android Publisher API,
                    // derives quantity from Play's response, and atomically credits Firestore balance.
                    val verifyPayload = hashMapOf(
                        "productId" to productId,
                        "purchaseToken" to purchase.purchaseToken
                    )
                    val data = WorkerApiClient.callFunction(
                        baseUrl = workerBaseUrl,
                        functionName = "verifyPlayPurchase",
                        expectedUid = uid,
                        payload = verifyPayload
                    )
                    if (Firebase.auth.currentUser?.uid != uid) return@serial null
                    val isPending = data["pending"] as? Boolean ?: false
                    val isRefunded = data["refunded"] as? Boolean ?: false
                    val verified = data["verified"] as? Boolean ?: false
                    val tokenHash = localTokenHash
                    check(data["tokenHash"] == tokenHash && data["productId"] == productId) {
                        "Google Play returned a different receipt."
                    }

                    if (isPending) {
                        _uiState.value = _uiState.value.copy(
                            pendingProductIds = _uiState.value.pendingProductIds + productId
                        )
                        onRecordPendingPurchase(tokenHash, productId)
                        onBillingMessage("Payment is pending confirmation in Google Play.")
                        return@serial null
                    }

                    if (isRefunded) {
                        _uiState.value = _uiState.value.copy(
                            pendingProductIds = _uiState.value.pendingProductIds - productId,
                            refundedNotice = "A canceled/refunded purchase (${catalogPack.title}) was adjusted on your account."
                        )
                        onApplyRefundedPurchase(tokenHash, productId)
                        onBillingMessage("Purchase for ${catalogPack.title} was canceled or refunded by Google Play.")
                        return@serial null
                    }

                    if (!verified) {
                        onBillingMessage("Purchase verification failed. Contact support if charged.")
                        return@serial null
                    }

                    _uiState.value = _uiState.value.copy(
                        pendingProductIds = _uiState.value.pendingProductIds - productId
                    )

                    fun amount(key: String): Int {
                        val value = data[key] as? Number ?: error("Incomplete Google Play verification.")
                        check(value.toDouble() == value.toInt().toDouble() && value.toInt() >= 0)
                        return value.toInt()
                    }
                    val alreadyCreditedOnServer = data["alreadyCredited"] as? Boolean ?: false
                    val verifiedQuantity = amount("verifiedQuantity")
                    val totalCoinsForToken = amount("totalCoinsForToken")
                    val totalGemsForToken = amount("totalGemsForToken")
                    val serverSparkCoins = amount("serverSparkCoins")
                    val serverSparkGems = amount("serverSparkGems")
                    val serverPurchasedCoins = amount("serverPurchasedCoins")
                    val serverPurchasedGems = amount("serverPurchasedGems")
                    check(verifiedQuantity > 0 && (totalCoinsForToken > 0 || totalGemsForToken > 0))
                    val label = if (verifiedQuantity > 1) {
                        "${verifiedQuantity}× ${catalogPack.amountLabel}"
                    } else {
                        catalogPack.amountLabel
                    }

                    // Persist locally BEFORE consuming so an interrupted consume never causes loss or double-credit.
                    val newlyCreditedLocally = onPersistVerifiedPurchase(
                        tokenHash,
                        productId,
                        totalCoinsForToken,
                        totalGemsForToken,
                        serverSparkCoins,
                        serverSparkGems,
                        serverPurchasedCoins,
                        serverPurchasedGems,
                        label,
                        alreadyCreditedOnServer
                    )

                    Triple(alreadyCreditedOnServer, newlyCreditedLocally, label)
                } ?: return@launch
                val consumeResult = consumePurchaseToken(purchase.purchaseToken)
                val consumeOk = consumeResult.responseCode == BillingClient.BillingResponseCode.OK ||
                    consumeResult.responseCode == BillingClient.BillingResponseCode.ITEM_NOT_OWNED
                if (!consumeOk) {
                    onBillingMessage("Purchase saved to account; finalizing Play delivery (${consumeResult.responseCode}).")
                } else if (alreadyCreditedOnServer && !newlyCreditedLocally) {
                    onBillingMessage("Finalized pending Play delivery for $label.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: WorkerApiException) {
                Log.w(TAG, "Server verification error for $productId (${e.code}): ${e.message}")
                val message = when (e.code) {
                    "permission-denied" ->
                        "This purchase belongs to a different account."
                    "unauthenticated" ->
                        "Sign in to verify your purchase."
                    else -> "Purchase verification pending — please retry in a moment."
                }
                onBillingMessage(message)
            } catch (e: Exception) {
                Log.w(TAG, "Server verification error for $productId: ${e.message}")
                onBillingMessage("Purchase verification is pending. Please try again later.")
            } finally {
                processingTokens.remove(purchase.purchaseToken)
            }
        }
    }

    fun release() {
        released = true
        scope.cancel()
        billingClient.endConnection()
    }
}

internal fun buildOfferDiscountDisplay(
    priceAmountMicros: Long,
    fullPriceMicros: Long?,
    currencyCode: String,
    percentageDiscount: Int?,
    formattedDiscountAmount: String?
): Pair<String?, String?> {
    if (fullPriceMicros == null || fullPriceMicros <= priceAmountMicros || priceAmountMicros < 0L) {
        return null to null
    }
    val formattedFull = formatMicrosPrice(fullPriceMicros, currencyCode)
    val badge = when {
        percentageDiscount != null && percentageDiscount > 0 -> "$percentageDiscount% OFF"
        !formattedDiscountAmount.isNullOrBlank() -> "SAVE $formattedDiscountAmount"
        else -> {
            val computedPct = (((fullPriceMicros - priceAmountMicros) * 100.0) / fullPriceMicros).roundToInt()
            if (computedPct > 0) "$computedPct% OFF" else null
        }
    }
    return formattedFull to badge
}

internal fun formatMicrosPrice(micros: Long, currencyCode: String): String? {
    if (micros <= 0L || currencyCode.isBlank()) return null
    return try {
        val currency = Currency.getInstance(currencyCode.uppercase(Locale.US))
        val formatter = NumberFormat.getCurrencyInstance(Locale.getDefault()).apply {
            this.currency = currency
            val fractionDigits = currency.defaultFractionDigits.coerceAtLeast(0)
            maximumFractionDigits = fractionDigits
            minimumFractionDigits = if (micros % 1_000_000L == 0L) 0 else fractionDigits
        }
        formatter.format(micros / 1_000_000.0)
    } catch (_: Exception) {
        null
    }
}
