package com.example.ui

import android.content.SharedPreferences
import com.example.data.model.GameCatalog

internal data class LaunchOffer(val id: String, val start: Long)

// Dates are local calendar days, scoped to this installation, account and campaign.
internal fun nextOffer(
    prefs: SharedPreferences,
    account: String,
    today: Long,
    live: List<LaunchOffer>,
    owned: Set<String>
): LaunchOffer? {
    if (prefs.getLong("lastPopup:$account", -1L) >= today) return null
    return live.firstOrNull { offer ->
        val key = "$account:${offer.id}"
        // Previously dismissed offers have no reliable first-seen date. Do not reopen them.
        val dismissed = if (offer.id == GameCatalog.FROST_QUEEN_MASCOT_ID) {
            prefs.getBoolean("$account:freya_coin_offer", false)
        } else prefs.getLong(key, -1L) == offer.start
        val first = prefs.getLong("first:$key:${offer.start}", today)
        !dismissed && offer.id !in owned && today - first in 0L..2L
    }
}

internal fun recordOfferShown(prefs: SharedPreferences, account: String, offer: LaunchOffer, today: Long) {
    val key = "first:$account:${offer.id}:${offer.start}"
    prefs.edit().apply {
        if (!prefs.contains(key)) putLong(key, today)
        putLong("lastPopup:$account", today)
    }.apply()
}
