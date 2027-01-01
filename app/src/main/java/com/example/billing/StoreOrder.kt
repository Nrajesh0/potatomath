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
    val paid: String? = null
) {
    val title get() = StorePackCatalog.byProductId(product)?.title ?: "Google Play purchase"
    val date get() = verifiedAt?.let { DateFormat.getDateTimeInstance().format(Date(it)) }
    val masked get() = number?.let { "GPA.••••-••••-••••-" + it.takeLast(5) }
    val rewards get() = listOfNotNull(
        if (gems > 0) "$gems gems" else null,
        if (coins > 0) "$coins coins" else null
    ).joinToString(" + ")
}

internal data class OrderPage(val orders: List<StoreOrder>, val next: (suspend () -> OrderPage)? = null)

internal fun orderFromReceipt(data: Map<String, Any>, verifiedAt: Long?): StoreOrder {
    fun amount(key: String) = (data[key] as? Number)?.toLong()?.coerceAtLeast(0) ?: 0L
    val quantity = amount("quantity").coerceAtLeast(1)
    val status = when {
        data["refunded"] == true || data["status"] == "REFUNDED" || amount("refundedQuantity") >= quantity -> "Refunded"
        amount("refundedQuantity") > 0 || data["status"] == "PARTIALLY_REFUNDED" -> "Partially refunded"
        data["status"] == "VERIFIED" -> "Delivered"
        else -> "Check order"
    }
    return StoreOrder(data["productId"] as? String ?: "",
        (data["orderId"] as? String)?.takeIf(::validPlayOrder), verifiedAt,
        amount("coinsAdded"), amount("gemsAdded"), amount("coinsRefunded"), amount("gemsRefunded"), status, quantity)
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
