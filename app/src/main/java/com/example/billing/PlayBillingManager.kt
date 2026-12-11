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
import kotlinx.coroutines.tasks.await
import java.util.Collections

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
    private val onPurchaseCredited: (productId: String, coinsDelta: Int, gemsDelta: Int, label: String) -> Unit,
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
                purchases.forEach { handlePurchase(it) }
            }
        }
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

    private fun handlePurchase(purchase: Purchase) {
        if (purchase.purchaseState == Purchase.PurchaseState.PENDING) {
            onBillingMessage("Payment is pending confirmation in Google Play.")
            return
        }
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return
        if (!processingTokens.add(purchase.purchaseToken)) return

        val productId = purchase.products.firstOrNull() ?: run {
            processingTokens.remove(purchase.purchaseToken)
            return
        }
        val catalogPack = StorePackCatalog.byProductId(productId) ?: run {
            processingTokens.remove(purchase.purchaseToken)
            return
        }
        val quantity = purchase.quantity.coerceAtLeast(1)

        scope.launch {
            try {
                // Server-side receipt verification via Cloud Function when signed in and deployed
                if (Firebase.auth.currentUser != null) {
                    val verifyPayload = hashMapOf(
                        "productId" to productId,
                        "purchaseToken" to purchase.purchaseToken,
                        "orderId" to (purchase.orderId ?: ""),
                        "quantity" to quantity
                    )
                    val verifyResult = Firebase.functions
                        .getHttpsCallable("verifyPlayPurchase")
                        .call(verifyPayload)
                        .await()
                    val data = verifyResult.data as? Map<*, *>
                    val verified = data?.get("verified") as? Boolean ?: false
                    if (!verified) {
                        onBillingMessage("Purchase verification failed. Contact support if charged.")
                        processingTokens.remove(purchase.purchaseToken)
                        return@launch
                    }
                }

                // Consume the one-time consumable pack so it can be bought again cleanly
                val consumeParams = ConsumeParams.newBuilder()
                    .setPurchaseToken(purchase.purchaseToken)
                    .build()
                billingClient.consumeAsync(consumeParams) { consumeResult, _ ->
                    processingTokens.remove(purchase.purchaseToken)
                    if (consumeResult.responseCode == BillingClient.BillingResponseCode.OK) {
                        val coins = catalogPack.coinsGranted * quantity
                        val gems = catalogPack.gemsGranted * quantity
                        onPurchaseCredited(productId, coins, gems, catalogPack.amountLabel)
                    } else {
                        onBillingMessage("Could not finalize item delivery (${consumeResult.responseCode}).")
                    }
                }
            } catch (e: CancellationException) {
                processingTokens.remove(purchase.purchaseToken)
                throw e
            } catch (e: Exception) {
                processingTokens.remove(purchase.purchaseToken)
                Log.w(TAG, "Server verification error for $productId: ${e.message}")
                onBillingMessage("Server verification pending — ensure Cloud Functions & Play API are deployed.")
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
