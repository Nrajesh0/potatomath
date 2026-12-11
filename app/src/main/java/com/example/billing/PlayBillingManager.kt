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
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.functions.functions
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
import java.util.Collections
import kotlin.coroutines.resume

data class StoreCurrencyPackCatalogItem(
    val productId: String,
    val title: String,
    val amountLabel: String,
    val coinsGranted: Int,
    val gemsGranted: Int,
    val fallbackPriceLabel: String
)

data class StoreProductOffer(
    val productId: String,
    val formattedPrice: String,
    val isAvailableInPlay: Boolean
)

data class BillingUiState(
    val isBillingReady: Boolean = false,
    val isConnecting: Boolean = false,
    val isPurchasingProductId: String? = null,
    val offers: Map<String, StoreProductOffer> = emptyMap(),
    val pendingProductIds: Set<String> = emptySet(),
    val refundedNotice: String? = null,
    val statusNotice: String? = null
)

object StorePackCatalog {
    val packs = listOf(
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

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val productDetailsCache = mutableMapOf<String, ProductDetails>()
    private val processingTokens: MutableSet<String> = Collections.synchronizedSet(mutableSetOf())

    private val _uiState = MutableStateFlow(BillingUiState(isConnecting = true))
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
        if (billingClient.isReady) {
            queryCatalogAndPendingPurchases()
            return
        }
        _uiState.value = _uiState.value.copy(isConnecting = true)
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
                    _uiState.value = _uiState.value.copy(
                        isBillingReady = false,
                        isConnecting = false,
                        statusNotice = "Google Play Billing activates after Play Console internal testing setup."
                    )
                }
            }

            override fun onBillingServiceDisconnected() {
                Log.w(TAG, "Play Billing service disconnected")
                _uiState.value = _uiState.value.copy(
                    isBillingReady = false,
                    isConnecting = false
                )
            }
        })
    }

    fun refreshPurchases() {
        if (!billingClient.isReady) return
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        billingClient.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                val livePendingIds = purchases
                    .filter { it.purchaseState == Purchase.PurchaseState.PENDING }
                    .mapNotNull { it.products.firstOrNull() }
                    .toSet()
                _uiState.value = _uiState.value.copy(pendingProductIds = livePendingIds)
                purchases.forEach { handlePurchase(it) }
            }
        }
    }

    suspend fun getOwnedInAppPurchases(): List<Pair<String, String>> {
        if (!billingClient.isReady) return emptyList()
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        return suspendCancellableCoroutine { cont ->
            billingClient.queryPurchasesAsync(params) { result, purchases ->
                if (!cont.isActive) return@queryPurchasesAsync
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    val mapped = purchases.mapNotNull { p ->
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
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                val offersMap = mutableMapOf<String, StoreProductOffer>()
                queryProductDetailsResult.productDetailsList.forEach { details ->
                    productDetailsCache[details.productId] = details
                    val offerPrice = details.oneTimePurchaseOfferDetailsList
                        ?.firstOrNull()
                        ?.formattedPrice
                        ?: details.oneTimePurchaseOfferDetails?.formattedPrice
                    if (!offerPrice.isNullOrBlank()) {
                        offersMap[details.productId] = StoreProductOffer(
                            productId = details.productId,
                            formattedPrice = offerPrice,
                            isAvailableInPlay = true
                        )
                    }
                }
                _uiState.value = _uiState.value.copy(
                    offers = offersMap,
                    statusNotice = if (offersMap.isEmpty()) {
                        "Products appear with live pricing once configured in Google Play Console."
                    } else null
                )
            } else {
                Log.w(TAG, "queryProductDetailsAsync failed: ${result.responseCode} ${result.debugMessage}")
            }
            refreshPurchases()
        }
    }

    fun launchPurchase(activity: Activity?, productId: String) {
        val uid = Firebase.auth.currentUser?.uid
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
            onBillingMessage("Play Store Billing isn't ready yet on this build.")
            return
        }
        val details = productDetailsCache[productId]
        if (details == null) {
            queryCatalogAndPendingPurchases()
            onBillingMessage("This SKU ($productId) needs to be published in Play Console first.")
            return
        }
        val offerToken = details.oneTimePurchaseOfferDetailsList?.firstOrNull()?.offerToken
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
                        onRecordPendingPurchase(localTokenHash, productId)
                        if (!Firebase.auth.currentUser?.uid.isNullOrBlank()) {
                            runCatching {
                                Firebase.functions
                                    .getHttpsCallable("verifyPlayPurchase")
                                    .call(
                                        hashMapOf(
                                            "productId" to productId,
                                            "purchaseToken" to purchase.purchaseToken
                                        )
                                    )
                                    .await()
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

        val uid = Firebase.auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            onBillingMessage("Sign in to verify and claim your Google Play purchase.")
            return
        }
        if (!processingTokens.add(purchase.purchaseToken)) return

        scope.launch {
            try {
                // Server verifies token directly with Google Play Android Publisher API,
                // derives quantity from Play's response, and atomically credits Firestore balance.
                val verifyPayload = hashMapOf(
                    "productId" to productId,
                    "purchaseToken" to purchase.purchaseToken
                )
                val verifyResult = Firebase.functions
                    .getHttpsCallable("verifyPlayPurchase")
                    .call(verifyPayload)
                    .await()
                if (Firebase.auth.currentUser?.uid != uid) return@launch
                val data = verifyResult.data as? Map<*, *>
                val isPending = data?.get("pending") as? Boolean ?: false
                val isRefunded = data?.get("refunded") as? Boolean ?: false
                val verified = data?.get("verified") as? Boolean ?: false
                val tokenHash = (data?.get("tokenHash") as? String).orEmpty().ifBlank { localTokenHash }

                if (isPending) {
                    _uiState.value = _uiState.value.copy(
                        pendingProductIds = _uiState.value.pendingProductIds + productId
                    )
                    onRecordPendingPurchase(tokenHash, productId)
                    onBillingMessage("Payment is pending confirmation in Google Play.")
                    return@launch
                }

                if (isRefunded) {
                    _uiState.value = _uiState.value.copy(
                        pendingProductIds = _uiState.value.pendingProductIds - productId,
                        refundedNotice = "A canceled/refunded purchase (${catalogPack.title}) was adjusted on your account."
                    )
                    onApplyRefundedPurchase(tokenHash, productId)
                    onBillingMessage("Purchase for ${catalogPack.title} was canceled or refunded by Google Play.")
                    return@launch
                }

                if (!verified) {
                    onBillingMessage("Purchase verification failed. Contact support if charged.")
                    return@launch
                }

                _uiState.value = _uiState.value.copy(
                    pendingProductIds = _uiState.value.pendingProductIds - productId
                )

                val alreadyCreditedOnServer = data?.get("alreadyCredited") as? Boolean ?: false
                val verifiedQuantity = (data?.get("verifiedQuantity") as? Number)?.toInt()?.coerceAtLeast(1) ?: 1
                val totalCoinsForToken = (data?.get("totalCoinsForToken") as? Number)?.toInt()
                    ?: (catalogPack.coinsGranted * verifiedQuantity)
                val totalGemsForToken = (data?.get("totalGemsForToken") as? Number)?.toInt()
                    ?: (catalogPack.gemsGranted * verifiedQuantity)
                val serverSparkCoins = (data?.get("serverSparkCoins") as? Number)?.toInt() ?: 0
                val serverSparkGems = (data?.get("serverSparkGems") as? Number)?.toInt() ?: 0
                val serverPurchasedCoins = (data?.get("serverPurchasedCoins") as? Number)?.toInt() ?: 0
                val serverPurchasedGems = (data?.get("serverPurchasedGems") as? Number)?.toInt() ?: 0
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

                val consumeResult = consumePurchaseToken(purchase.purchaseToken)
                if (consumeResult.responseCode != BillingClient.BillingResponseCode.OK) {
                    onBillingMessage("Purchase saved to account; finalizing Play delivery (${consumeResult.responseCode}).")
                } else if (alreadyCreditedOnServer && !newlyCreditedLocally) {
                    onBillingMessage("Finalized pending Play delivery for $label.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: FirebaseFunctionsException) {
                Log.w(TAG, "Server verification error for $productId (${e.code}): ${e.message}")
                val message = when (e.code) {
                    FirebaseFunctionsException.Code.PERMISSION_DENIED ->
                        "This purchase belongs to a different account."
                    FirebaseFunctionsException.Code.UNAUTHENTICATED ->
                        "Sign in to verify your purchase."
                    else -> "Purchase verification pending — please retry in a moment."
                }
                onBillingMessage(message)
            } catch (e: Exception) {
                Log.w(TAG, "Server verification error for $productId: ${e.message}")
                onBillingMessage("Server verification pending — ensure Cloud Functions & Play API are deployed.")
            } finally {
                processingTokens.remove(purchase.purchaseToken)
            }
        }
    }

    fun release() {
        scope.cancel()
        if (billingClient.isReady) {
            billingClient.endConnection()
        }
    }
}
