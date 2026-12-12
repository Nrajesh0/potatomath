package com.example.cloud

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.remoteConfig
import com.google.firebase.remoteconfig.remoteConfigSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await

data class RemoteFeatureFlags(
    val storeBannerTagline: String = "Signature themes & boosts",
    val bonusCoinsMultiplier: Double = 1.0,
    val seasonTwoPreviewEnabled: Boolean = false,
    val storeCurrencyPacksEnabled: Boolean = false,
    val weeklyLeaderboardEnabled: Boolean = false
)

class RemoteConfigManager {
    private val _flags = MutableStateFlow(RemoteFeatureFlags())
    val flags: StateFlow<RemoteFeatureFlags> = _flags.asStateFlow()

    suspend fun refreshFlags() {
        try {
            val remoteConfig = Firebase.remoteConfig
            val settings = remoteConfigSettings {
                minimumFetchIntervalInSeconds = 3600L
            }
            remoteConfig.setConfigSettingsAsync(settings).await()
            remoteConfig.setDefaultsAsync(
                mapOf(
                    "store_banner_tagline" to "Signature themes & boosts",
                    "bonus_coins_multiplier" to 1.0,
                    "season_two_preview_enabled" to false,
                    "store_currency_packs_enabled" to RemoteFeatureFlags().storeCurrencyPacksEnabled,
                    "weekly_leaderboard_enabled" to false
                )
            ).await()
            _flags.value = readFlags(remoteConfig)
            if (remoteConfig.fetchAndActivate().await()) {
                _flags.value = readFlags(remoteConfig)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("RemoteConfig", "Using cached or default remote flags: ${e.message}")
        }
    }

    private fun readFlags(remoteConfig: FirebaseRemoteConfig) = RemoteFeatureFlags(
        storeBannerTagline = remoteConfig.getString("store_banner_tagline")
            .ifBlank { "Signature themes & boosts" },
        bonusCoinsMultiplier = remoteConfig.getDouble("bonus_coins_multiplier")
            .coerceIn(1.0, 5.0),
        seasonTwoPreviewEnabled = remoteConfig.getBoolean("season_two_preview_enabled"),
        storeCurrencyPacksEnabled = remoteConfig.getBoolean("store_currency_packs_enabled"),
        weeklyLeaderboardEnabled = remoteConfig.getBoolean("weekly_leaderboard_enabled")
    )
}
