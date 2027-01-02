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
import com.example.cloud.PlayReconcileSummary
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
    val discountBadge: String? = null,
    val priceMicros: Long = 0,
    val currencyCode: String = ""
)

data class BillingUiState(
    val isBillingReady: Boolean = false,
    val isConnecting: Boolean = false,
    val isLoadingOffers: Boolean = false,
    val isPurchasingProductId: String? = null,
    val offers: Map<String, StoreProductOffer> = emptyMap(),
    val pendingProductIds: Set<String> = emptySet(),
    val verifyingProductIds: Set<String> = emptySet(),
    val ordersUnavailable: Boolean = true,
    val checkoutPaused: Boolean = false,
    val checkingOrders: Boolean = false,
    val recoveryVersion: Long = 0,
    val orderLookupEnabled: Boolean = false,
    val recoveringReceipt: Boolean = false,
    val checkedOrderHash: String? = null,
    val checkedTotal: String? = null,
    val needsPaymentHelp: Boolean = false,
    val helpProduct: String? = null,
    val refundedNotice: String? = null,
    val catalog: StoreCatalog = StoreCatalog(StorePackCatalog.packs),
    val statusNotice: String? = null
) {
    fun hasLiveOffer(productId: String): Boolean = isBillingReady &&
        offers[productId]?.let { it.isAvailableInPlay && it.formattedPrice.isNotBlank() } == true

    fun canStartCheckout(productId: String): Boolean =
        !catalog.paused && catalog.packs.any { it.productId == productId } &&
            !isConnecting && !isLoadingOffers && isPurchasingProductId == null &&
            !recoveringReceipt && !checkoutPaused && !ordersUnavailable && !checkingOrders && verifyingProductIds.isEmpty() &&
            productId !in pendingProductIds && hasLiveOffer(productId)
}

internal const val PLAY_RECOVERY_PROTOCOL = 2

internal fun checkoutLaunchAllowed(reply: Map<String, Any?>, elapsedMs: Long): Boolean =
    reply["allowLaunch"] == true && elapsedMs in 0L until 10_000L

// Compare unit prices separately from temporary offer discounts.
internal fun BillingUiState.gemSavings(): Map<String, Int> {
    if (isConnecting || isLoadingOffers) return emptyMap()
    val baseId = "pack_gems_starter"
    val base = offers[baseId] ?: return emptyMap()
    if (!hasLiveOffer(baseId) || base.priceMicros <= 0 || base.currencyCode.isBlank()) return emptyMap()
    val baseGems = catalog.packs.find { it.productId == baseId }?.gemsGranted ?: return emptyMap()
    return catalog.packs.mapNotNull { pack ->
        if (pack.coinsGranted != 0 || pack.gemsGranted <= baseGems) return@mapNotNull null
        val offer = offers[pack.productId] ?: return@mapNotNull null
        if (!hasLiveOffer(pack.productId) || offer.currencyCode != base.currencyCode ||
            offer.priceMicros <= 0 || offer.discountBadge != null || offer.formattedFullPrice != null
        ) return@mapNotNull null
        val ratio = offer.priceMicros.toDouble() * baseGems / (base.priceMicros.toDouble() * pack.gemsGranted)
        val percent = ((1 - ratio) * 100).roundToInt()
        if (percent in 1..99) pack.productId to percent else null
    }.toMap()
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
            fallbackPriceLabel = "Play SKU"
        ),
        StoreCurrencyPackCatalogItem(
            productId = "pack_gems_sovereign",
            title = "Sovereign Vault",
            amountLabel = "550 Gems",
            coinsGranted = 0,
            gemsGranted = 550,
            fallbackPriceLabel = "Play SKU"
        ),
        StoreCurrencyPackCatalogItem(
            productId = "pack_coins_treasury",
            title = "Coin Treasury",
            amountLabel = "5,000 Coins",
            coinsGranted = 5000,
            gemsGranted = 0,
            fallbackPriceLabel = "Play SKU"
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
        productId: String,
        checking: Boolean
    ) -> Unit,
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
    private var lastPrices: Long? = null
    private var catalogChanged = false
    private var priceRequest = 0L
    private var priceTimeout: kotlinx.coroutines.Job? = null
    private var lastRecoveryMillis: Long? = null
    private val offerTokens = mutableMapOf<String, String?>()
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
            if (!pricesFresh(lastPrices, android.os.SystemClock.elapsedRealtime())) queryCatalog()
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
                    queryCatalog()
                } else {
                    Log.w(TAG, "Play Billing unavailable (${billingResult.responseCode})")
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
        priceRequest++
        priceTimeout?.cancel()
        lastPrices = null
        catalogChanged = false
        offerTokens.clear()
        _uiState.value = _uiState.value.copy(
            ordersUnavailable = true,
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

    private fun playAccountId(uid: String) = "p1." + sha256Hex("potatomath:play:v1:$uid").take(60)

    private fun Purchase.belongsTo(uid: String): Boolean {
        val id = accountIdentifiers?.obfuscatedAccountId ?: return false
        return id == playAccountId(uid) || id == uid // Legacy orders
    }

    fun refreshStore() {
        val last = lastRecoveryMillis
        if (!_uiState.value.checkingOrders && (last == null || android.os.SystemClock.elapsedRealtime() - last >= 60_000L)) {
            requestRecovery()
        }
        start()
    }

    fun recoverReceipt(orderId: String) {
        val uid = activeAccount() ?: return
        val state = _uiState.value
        if (!state.orderLookupEnabled || state.recoveringReceipt || state.checkingOrders ||
            state.isPurchasingProductId != null || !validPlayOrder(orderId)) return
        _uiState.value = state.copy(recoveringReceipt = true, checkedTotal = null, checkedOrderHash = null)
        scope.launch {
            try {
                val reply = AccountRequests.serial {
                    check(activeAccount() == uid)
                    WorkerApiClient.callFunction(
                        baseUrl = workerBaseUrl, functionName = "recoverPlayOrder",
                        expectedUid = uid, payload = mapOf("orderId" to orderId.trim().uppercase())
                    )
                }
                if (activeAccount() != uid) return@launch
                check(reply["verified"] == true)
                val paid = (reply["paidPaise"] as? Number)?.toLong()?.takeIf { it in 0L..99_999_999_999L }
                _uiState.value = _uiState.value.copy(
                    checkedOrderHash = orderFingerprint(orderId),
                    checkedTotal = paid?.let { if (it == 0L) "₹0" else formatMicrosPrice(it * 10_000L, "INR") }
                )
                onBillingMessage(if (reply["alreadyCredited"] == true)
                    "Already credited. Refreshing your balance." else "Order verified. Refreshing your balance.")
                requestRecovery()
                start()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (activeAccount() == uid) onBillingMessage(
                    "Couldn’t confirm this order. Check the account and order number, then try later."
                )
            } finally {
                _uiState.value = _uiState.value.copy(recoveringReceipt = false)
            }
        }
    }

    fun requestRecovery() {
        val state = _uiState.value
        _uiState.value = state.copy(ordersUnavailable = true, recoveryVersion = state.recoveryVersion + 1)
    }

    // Owned products alone cannot resolve a lost HTTP response after server consumption.
    // Publish readiness only after both Play and the account wallet have been read.
    suspend fun recoverOrders(reconcile: suspend (List<Pair<String, String>>) -> PlayReconcileSummary?) {
        val uid = activeAccount() ?: return
        val version = _uiState.value.recoveryVersion
        _uiState.value = _uiState.value.copy(ordersUnavailable = true, checkingOrders = true)
        try {
            val params = QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.INAPP).build()
            val purchases = kotlinx.coroutines.withTimeoutOrNull(30_000L) {
                suspendCancellableCoroutine<List<Purchase>?> { cont ->
                    billingClient.queryPurchasesAsync(params) { result, rows ->
                        if (cont.isActive) cont.resume(
                            if (result.responseCode == BillingClient.BillingResponseCode.OK) rows else null
                        )
                    }
                }
            } ?: return
            if (activeAccount() != uid) return
            val owned = purchases.filter { it.belongsTo(uid) && it.products.firstOrNull()?.let(::supportedPack) == true }
            AccountRequests.serial {
                for (purchase in owned) {
                    if (activeAccount() != uid) throw CancellationException("Account switched")
                    val purchased = purchase.purchaseState == Purchase.PurchaseState.PURCHASED
                    check(purchased || purchase.purchaseState == Purchase.PurchaseState.PENDING)
                    onRecordPendingPurchase(sha256Hex(purchase.purchaseToken), purchase.products.first(), purchased)
                }
            }
            val summary = reconcile(owned.map { it.products.first() to it.purchaseToken }) ?: return
            val state = _uiState.value
            if (activeAccount() != uid || state.recoveryVersion != version || !billingClient.isReady) return
            if (!summary.incomplete) lastRecoveryMillis = android.os.SystemClock.elapsedRealtime()
            _uiState.value = state.copy(
                ordersUnavailable = summary.incomplete,
                orderLookupEnabled = summary.orderLookupEnabled,
                catalog = summary.store,
                checkoutPaused = !summary.checkoutReady || summary.store.paused,
                pendingProductIds = if (summary.incomplete) state.pendingProductIds + summary.pendingProductIds
                    else summary.pendingProductIds.toSet(),
                refundedNotice = if (summary.refundedTokenHashes.isNotEmpty())
                    "A canceled or refunded Google Play order was reconciled." else state.refundedNotice
            )
            if (state.catalog.packs.map { it.productId } != summary.store.packs.map { it.productId } ||
                state.catalog.revision != summary.store.revision) {
                lastPrices = null
                if (state.isLoadingOffers) catalogChanged = true else queryCatalog()
            }
            if (summary.newlyCreditedCount > 0) onBillingMessage("Google Play purchase restored. Your balance is updated.")
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Log.w(TAG, "Order recovery incomplete")
        } finally {
            _uiState.value = _uiState.value.copy(checkingOrders = false)
        }
    }

    fun dismissPaymentHelp() {
        _uiState.value = _uiState.value.copy(needsPaymentHelp = false, helpProduct = null)
    }

    private fun paymentHelp(product: String?) {
        _uiState.value = _uiState.value.copy(needsPaymentHelp = true, helpProduct = product)
    }

    fun dismissRefundedNotice() {
        _uiState.value = _uiState.value.copy(refundedNotice = null)
    }

    private fun queryCatalog() {
        if (_uiState.value.isLoadingOffers) return
        val packs = _uiState.value.catalog.packs
        if (packs.isEmpty()) {
            offerTokens.clear()
            _uiState.value = _uiState.value.copy(offers = emptyMap(), isLoadingOffers = false)
            return
        }
        _uiState.value = _uiState.value.copy(isLoadingOffers = true, statusNotice = null)
        val productList = packs.map { pack ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(pack.productId)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        }
        val queryParams = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        val request = ++priceRequest
        priceTimeout?.cancel()
        priceTimeout = scope.launch {
            kotlinx.coroutines.delay(15_000)
            if (priceRequest != request) return@launch
            priceRequest++
            lastPrices = null
            catalogChanged = false
            offerTokens.clear()
            _uiState.value = _uiState.value.copy(isLoadingOffers = false, offers = emptyMap(),
                statusNotice = "Google Play took too long to load prices. Please retry.")
        }
        billingClient.queryProductDetailsAsync(queryParams) { result, queryProductDetailsResult ->
            if (released || request != priceRequest) return@queryProductDetailsAsync
            priceTimeout?.cancel()
            if (!billingClient.isReady) {
                markBillingUnavailable()
                return@queryProductDetailsAsync
            }
            if (catalogChanged) {
                catalogChanged = false
                _uiState.value = _uiState.value.copy(isLoadingOffers = false)
                queryCatalog()
                return@queryProductDetailsAsync
            }
            offerTokens.clear()
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                val offersMap = mutableMapOf<String, StoreProductOffer>()
                queryProductDetailsResult.productDetailsList.forEach { details ->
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
                        offerTokens[details.productId] = selectedOffer.offerToken
                        offersMap[details.productId] = StoreProductOffer(
                            productId = details.productId,
                            formattedPrice = offerPrice,
                            isAvailableInPlay = true,
                            formattedFullPrice = discountMetadata.first,
                            discountBadge = discountMetadata.second,
                            priceMicros = selectedOffer.priceAmountMicros,
                            currencyCode = selectedOffer.priceCurrencyCode
                        )
                    }
                }
                lastPrices = if (offersMap.size == packs.size) android.os.SystemClock.elapsedRealtime() else null
                _uiState.value = _uiState.value.copy(
                    isLoadingOffers = false,
                    offers = offersMap,
                    statusNotice = if (offersMap.isEmpty()) {
                        "Google Play has no packs available right now."
                    } else null
                )
            } else {
                Log.w(TAG, "queryProductDetailsAsync failed: ${result.responseCode}")
                _uiState.value = _uiState.value.copy(
                    isLoadingOffers = false,
                    offers = emptyMap(),
                    statusNotice = "Couldn't load prices from Google Play."
                )
            }
        }
    }

    private fun selectBestOneTimeOffer(details: ProductDetails): ProductDetails.OneTimePurchaseOfferDetails? {
        val list = details.oneTimePurchaseOfferDetailsList
        if (!list.isNullOrEmpty()) {
            return list.minByOrNull { it.priceAmountMicros } ?: list.first()
        }
        return details.oneTimePurchaseOfferDetails
    }

    fun launchPurchase(activity: Activity?, productId: String, stillEnabled: () -> Boolean) {
        if (!_uiState.value.canStartCheckout(productId)) return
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
        val checkedAt = lastRecoveryMillis
        if (checkedAt == null || android.os.SystemClock.elapsedRealtime() - checkedAt >= 5 * 60_000L) {
            requestRecovery()
            onBillingMessage("Refreshing your orders. Check your balance, then tap again.")
            return
        }
        val shown = _uiState.value.offers[productId] ?: return
        val shownToken = offerTokens[productId]
        val version = _uiState.value.recoveryVersion
        _uiState.value = _uiState.value.copy(isPurchasingProductId = productId, needsPaymentHelp = false, helpProduct = null)
        scope.launch {
            var launched = false
            try {
                val product = QueryProductDetailsParams.Product.newBuilder().setProductId(productId)
                    .setProductType(BillingClient.ProductType.INAPP).build()
                val query = QueryProductDetailsParams.newBuilder().setProductList(listOf(product)).build()
                val details = kotlinx.coroutines.withTimeoutOrNull(15_000L) {
                    suspendCancellableCoroutine<ProductDetails?> { cont ->
                        billingClient.queryProductDetailsAsync(query) { result, rows ->
                            if (cont.isActive) cont.resume(if (result.responseCode == BillingClient.BillingResponseCode.OK)
                                rows.productDetailsList.singleOrNull { it.productId == productId } else null)
                        }
                    }
                }
                val current = _uiState.value
                if (activeAccount() != uid || !stillEnabled() || activity.isFinishing || activity.isDestroyed ||
                    current.recoveryVersion != version || current.isPurchasingProductId != productId ||
                    !current.copy(isPurchasingProductId = null).canStartCheckout(productId)) return@launch
                val offer = details?.let(::selectBestOneTimeOffer)
                if (details == null || offer == null || offer.formattedPrice != shown.formattedPrice ||
                    offer.offerToken != shownToken || current.offers[productId] != shown) {
                    onBillingMessage("Offer changed or unavailable. Check the refreshed price before buying.")
                    return@launch
                }
                // A prior reconciliation can outlive an emergency stop. Only a
                // fresh response for this tap can authorize opening the sheet.
                val began = android.os.SystemClock.elapsedRealtime()
                val allowed = try {
                    kotlinx.coroutines.withTimeoutOrNull(10_000L) {
                        AccountRequests.serial {
                            check(activeAccount() == uid)
                            WorkerApiClient.callFunction(
                                baseUrl = workerBaseUrl, functionName = "reconcilePlayPurchases",
                                expectedUid = uid, payload = mapOf(
                                    "checkLaunch" to true, "productId" to productId,
                                    "recoveryProtocol" to PLAY_RECOVERY_PROTOCOL
                                )
                            )
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    // A failed preflight never opened a payment sheet.
                    null
                }
                val latest = _uiState.value
                if (activeAccount() != uid || !stillEnabled() || activity.isFinishing || activity.isDestroyed ||
                    !activity.hasWindowFocus() || latest.recoveryVersion != version || latest.isPurchasingProductId != productId ||
                    latest.offers[productId] != shown || offerTokens[productId] != shownToken ||
                    !latest.copy(isPurchasingProductId = null).canStartCheckout(productId)) return@launch
                if (allowed == null || !checkoutLaunchAllowed(allowed, android.os.SystemClock.elapsedRealtime() - began)) {
                    _uiState.value = latest.copy(checkoutPaused = true)
                    onBillingMessage("Checkout unavailable. No payment started.")
                    return@launch
                }
                launched = openPlay(activity, uid, details, offer)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                paymentHelp(productId)
                onBillingMessage("Couldn’t open Google Play. Check your orders first.")
            } finally {
                if (!launched && activeAccount() == uid) {
                    _uiState.value = _uiState.value.copy(isPurchasingProductId = null)
                    lastPrices = null
                    start()
                }
            }
        }
    }

    private fun openPlay(activity: Activity, uid: String, details: ProductDetails,
        offer: ProductDetails.OneTimePurchaseOfferDetails): Boolean {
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
            .setObfuscatedAccountId(playAccountId(uid))
            .build()

        val launchResult = billingClient.launchBillingFlow(activity, flowParams)
        if (launchResult.responseCode != BillingClient.BillingResponseCode.OK) {
            _uiState.value = _uiState.value.copy(isPurchasingProductId = null)
            requestRecovery()
            if (launchResult.responseCode != BillingClient.BillingResponseCode.USER_CANCELED) {
                paymentHelp(details.productId)
                onBillingMessage("Checkout unavailable. Checking orders.")
            }
            return false
        }
        return true
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        if (activeAccount() == null) return
        val attempted = _uiState.value.isPurchasingProductId
        requestRecovery()
        _uiState.value = _uiState.value.copy(isPurchasingProductId = null)
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                if (purchases.isNullOrEmpty()) paymentHelp(attempted)
                purchases?.forEach { handlePurchase(it) }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                onBillingMessage("Purchase cancelled.")
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                onBillingMessage("Checking your existing Google Play purchase.")
            }
            BillingClient.BillingResponseCode.BILLING_UNAVAILABLE -> {
                paymentHelp(attempted)
                onBillingMessage("Google Play Billing is unavailable on this device.")
            }
            else -> {
                paymentHelp(attempted)
                onBillingMessage("Check your Google Play order before trying again.")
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
        if (!supportedPack(productId)) return
        val catalogPack = _uiState.value.catalog.packs.find { it.productId == productId }
            ?: StorePackCatalog.byProductId(productId)
            ?: StoreCurrencyPackCatalogItem(productId, "Google Play pack", productId, 0, 0, "Play SKU")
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
                            onRecordPendingPurchase(localTokenHash, productId, false)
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
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        Log.w(TAG, "Pending order could not be recorded or confirmed")
                        if (activeAccount() == uid) requestRecovery()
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
        _uiState.value = _uiState.value.copy(verifyingProductIds = _uiState.value.verifyingProductIds + productId)

        scope.launch {
            try {
                val (alreadyCreditedOnServer, newlyCreditedLocally, label) = AccountRequests.serial {
                    if (activeAccount() != uid) return@serial null
                    onRecordPendingPurchase(localTokenHash, productId, true)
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
                    if (activeAccount() != uid) return@serial null
                    val isPending = data["pending"] as? Boolean ?: false
                    val isRefunded = data["refunded"] as? Boolean ?: false
                    val verified = data["verified"] as? Boolean ?: false
                    val tokenHash = localTokenHash
                    check(data["tokenHash"] == tokenHash && data["productId"] == productId) {
                        "Google Play returned a different receipt."
                    }

                    if (isPending || isRefunded) {
                        _uiState.value = _uiState.value.copy(verifyingProductIds = _uiState.value.verifyingProductIds - productId)
                    }
                    if (isPending) {
                        _uiState.value = _uiState.value.copy(
                            pendingProductIds = _uiState.value.pendingProductIds + productId
                        )
                        onRecordPendingPurchase(tokenHash, productId, false)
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
                        paymentHelp(productId)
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

                    // The Worker owns delivery. Fall back locally only if confirmation was missed.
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

                    _uiState.value = _uiState.value.copy(verifyingProductIds = _uiState.value.verifyingProductIds - productId)
                    if (data["consumed"] == true) return@serial null
                    Triple(alreadyCreditedOnServer, newlyCreditedLocally, label)
                } ?: return@launch
                val consumeResult = consumePurchaseToken(purchase.purchaseToken)
                val consumeOk = consumeResult.responseCode == BillingClient.BillingResponseCode.OK ||
                    consumeResult.responseCode == BillingClient.BillingResponseCode.ITEM_NOT_OWNED
                if (!consumeOk) {
                    onBillingMessage("Your pack is saved. Google Play is finishing delivery.")
                } else if (alreadyCreditedOnServer && !newlyCreditedLocally) {
                    onBillingMessage("Finalized pending Play delivery for $label.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: WorkerApiException) {
                if (activeAccount() == uid) paymentHelp(productId)
                Log.w(TAG, "Server verification incomplete")
                val message = when (e.code) {
                    "permission-denied" ->
                        "This purchase belongs to a different account."
                    "unauthenticated" ->
                        "Sign in to verify your purchase."
                    else -> "Checking your purchase. Reopen the app online. Please don’t buy again."
                }
                onBillingMessage(message)
            } catch (e: Exception) {
                if (activeAccount() == uid) paymentHelp(productId)
                Log.w(TAG, "Server verification incomplete")
                onBillingMessage("Checking your purchase. Reopen the app online. Please don’t buy again.")
            } finally {
                _uiState.value = _uiState.value.copy(verifyingProductIds = _uiState.value.verifyingProductIds - productId)
                processingTokens.remove(purchase.purchaseToken)
                if (activeAccount() == uid) requestRecovery()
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


internal fun validPlayOrder(value: String) =
    Regex("GPA[.][0-9]{4}-[0-9]{4}-[0-9]{4}-[0-9]{5}").matches(value.trim().uppercase())
