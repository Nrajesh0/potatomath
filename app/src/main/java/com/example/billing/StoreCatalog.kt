package com.example.billing

/** Titles and ordering are display data. Play prices and server grants never come from this model. */
data class StoreCatalog(
    val packs: List<StoreCurrencyPackCatalogItem>,
    val message: String = "",
    val paused: Boolean = false,
    val revision: Long = 0
)

internal fun supportedPack(id: String) = id.matches(Regex("pack_[a-z0-9_]{1,40}"))

internal fun parseStoreCatalog(raw: Any?): StoreCatalog {
    if (raw == null) return StoreCatalog(StorePackCatalog.packs) // previous Worker
    return runCatching {
        val document = raw as Map<*, *>
        val rows = document["packs"] as List<*>
        require(rows.size <= 20)
        val packs = rows.map { row ->
            val data = row as Map<*, *>
            val id = data["id"] as String
            require(supportedPack(id))
            fun amount(key: String): Int {
                val value = data[key] as Number
                return value.toInt().also { require(it in 0..1_000_000 && it.toDouble() == value.toDouble()) }
            }
            val coins = amount("coins")
            val gems = amount("gems")
            require(coins + gems > 0)
            val known = StorePackCatalog.byProductId(id)
            require(known == null || (known.gemsGranted == gems && known.coinsGranted == coins))
            val title = (data["title"] as String).trim()
            require(title.length in 1..48)
            val label = listOfNotNull(
                if (gems > 0) "$gems Gems" else null,
                if (coins > 0) "$coins Coins" else null
            ).joinToString(" + ")
            StoreCurrencyPackCatalogItem(id, title, known?.amountLabel ?: label, coins, gems, "Play SKU",
                if (data["featured"] == true) "FEATURED" else known?.badgeText)
        }
        require(packs.distinctBy { it.productId }.size == packs.size)
        StoreCatalog(packs, (document["message"] as String).take(120), document["paused"] as Boolean,
            (document["revision"] as Number).toLong())
    }.getOrElse { StoreCatalog(emptyList(), paused = true) }
}

internal fun pricesFresh(last: Long?, now: Long): Boolean =
    last != null && now - last in 0L until 120_000L

// A bundle occupies a row on its own. Never move it ahead of an earlier
// pack just because it has a different layout.
internal fun packSections(packs: List<StoreCurrencyPackCatalogItem>): List<List<StoreCurrencyPackCatalogItem>> {
    val sections = mutableListOf<MutableList<StoreCurrencyPackCatalogItem>>()
    fun bundle(pack: StoreCurrencyPackCatalogItem) = pack.coinsGranted > 0 && pack.gemsGranted > 0
    for (pack in packs) {
        if (sections.isEmpty() || bundle(sections.last().first()) != bundle(pack)) {
            sections.add(mutableListOf())
        }
        sections.last().add(pack)
    }
    return sections
}

internal val StoreCurrencyPackCatalogItem.artId: String
    get() = StorePackCatalog.byProductId(productId)?.productId ?: when {
        coinsGranted == 0 -> "pack_gems_starter"
        gemsGranted == 0 -> "pack_coins_treasury"
        else -> "pack_bundle_starter"
    }
