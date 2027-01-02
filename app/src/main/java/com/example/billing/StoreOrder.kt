package com.example.billing

import java.text.DateFormat
import java.util.Date

/** A display-only receipt. Never use this projection to grant or reverse currency. */
internal data class StoreOrder(
    val product: String,
    val number: String?,
    val verifiedAt: Long?,
    val coins: Long,
    val gems: Long,
    val coinsRemoved: Long,
    val gemsRemoved: Long,
    val status: String,
    val quantity: Long = 1,
    val paid: String? = null,
    val movements: List<String> = emptyList(),
    val isTest: Boolean = false
) {
    val title get() = StorePackCatalog.byProductId(product)?.title ?: "Google Play purchase"
    val date get() = verifiedAt?.let { DateFormat.getDateTimeInstance().format(Date(it)) }
    val masked get() = number?.let { "GPA.••••-••••-••••-" + it.takeLast(5) }
    val rewards get() = listOfNotNull(
        if (gems > 0) "$gems gems" else null,
        if (coins > 0) "$coins coins" else null
    ).joinToString(" + ")
}

internal data class OrderPage(val orders: List<StoreOrder>, val next: (suspend () -> OrderPage)? = null,
    val activity: List<String> = emptyList())

internal fun orderFromReceipt(data: Map<String, Any>, verifiedAt: Long?): StoreOrder {
    fun amount(key: String) = (data[key] as? Number)?.toLong()?.coerceAtLeast(0) ?: 0L
    val quantity = amount("quantity").coerceAtLeast(1)
    val status = when {
        data["refunded"] == true || data["status"] == "REFUNDED" || amount("refundedQuantity") >= quantity -> "Refunded"
        amount("refundedQuantity") > 0 || data["status"] == "PARTIALLY_REFUNDED" -> "Partially refunded"
        data["status"] == "VERIFIED" -> "Delivered"
        else -> "Check order"
    }
    val movements = (data["paymentEvents"] as? List<*>)?.take(11)?.mapNotNull { entry ->
        val event = entry as? Map<*, *> ?: return@mapNotNull null
        val id = event["id"] as? String ?: return@mapNotNull null
        val label = when {
            id == "purchase" -> "Original pack"
            id.startsWith("refund-") -> "Refund adjustment"
            else -> return@mapNotNull null
        }
        val gems = (event["gems"] as? Number)?.toLong() ?: return@mapNotNull null
        val coins = (event["coins"] as? Number)?.toLong() ?: return@mapNotNull null
        val at = (event["at"] as? Number)?.toLong() ?: 0L
        val date = if (event["legacy"] == true) "Earlier total" else if (at > 0)
            DateFormat.getDateTimeInstance().format(Date(at)) else "Time unavailable"
        "$date · $label · $gems gems · $coins coins"
    }.orEmpty()
    val test = data["purchaseKind"] == "test"
    val paid = (data["paidPaise"] as? Number)?.toLong()?.takeIf {
        data["purchaseKind"] == "standard" && data["currency"] == "INR" && it in 0L..99999999999L
    }?.let { "₹" + (it / 100) + "." + (it % 100).toString().padStart(2, '0') }
    return StoreOrder(data["productId"] as? String ?: "",
        (data["orderId"] as? String)?.takeIf(::validPlayOrder), verifiedAt,
        amount("coinsAdded"), amount("gemsAdded"), amount("coinsRefunded"), amount("gemsRefunded"), status, quantity, paid, movements, test)
}

internal data class Shortfall(val gems: Boolean, val missing: Int) {
    val unit get() = if (gems) "gems" else "coins"
    val label get() = "You need %,d more %s".format(missing, if (missing == 1) unit.dropLast(1) else unit)
}

internal fun shortfall(cost: Int, balance: Int, gems: Boolean, owned: Boolean): Shortfall? =
    if (owned || cost <= 0 || cost <= balance) null else Shortfall(gems, cost - balance.coerceAtLeast(0))


internal fun orderFingerprint(id: String): String =
    java.security.MessageDigest.getInstance("SHA-256").digest(id.trim().uppercase().toByteArray())
        .joinToString("") { "%02x".format(it) }
