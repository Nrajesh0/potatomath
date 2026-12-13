package com.example.cloud

import android.util.Log
import com.example.BuildConfig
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

// Versioned controls leave older clients on their existing preview defaults.
private const val CHECKOUT_KEY = "play_checkout_v2_enabled"
private const val LEAGUE_KEY = "weekly_league_v2_enabled"
internal const val FLAG_REFRESH_MS = 15 * 60 * 1000L

internal fun RemoteFeatureFlags.forRelease(
    playPackage: Boolean,
    fetchedAt: Long,
    now: Long
): RemoteFeatureFlags {
    val fresh = fetchedAt > 0 && now - fetchedAt in 0L..FLAG_REFRESH_MS
    return copy(
        storeCurrencyPacksEnabled = playPackage && fresh && storeCurrencyPacksEnabled,
        weeklyLeaderboardEnabled = fresh && weeklyLeaderboardEnabled
    )
}

class RemoteConfigManager {
    private val _flags = MutableStateFlow(RemoteFeatureFlags())
    val flags: StateFlow<RemoteFeatureFlags> = _flags.asStateFlow()

    private var fetchedAt = 0L
    private var expiresAtElapsed = 0L

    fun activeFlags() = flags.value.forRelease(
        playPackage = BuildConfig.APPLICATION_ID == "com.byrj.potato",
        fetchedAt = if (android.os.SystemClock.elapsedRealtime() < expiresAtElapsed) fetchedAt else 0L,
        now = System.currentTimeMillis()
    )

    fun closeLaunchControls() {
        fetchedAt = 0L
        _flags.value = _flags.value.copy(storeCurrencyPacksEnabled = false, weeklyLeaderboardEnabled = false)
    }

    suspend fun refreshFlags() {
        _flags.value = activeFlags()
        try {
            val remoteConfig = Firebase.remoteConfig
            val settings = remoteConfigSettings {
                minimumFetchIntervalInSeconds = FLAG_REFRESH_MS / 2000L
            }
            remoteConfig.setConfigSettingsAsync(settings).await()
            remoteConfig.setDefaultsAsync(
                mapOf(
                    "store_banner_tagline" to "Signature themes & boosts",
                    "bonus_coins_multiplier" to 1.0,
                    "season_two_preview_enabled" to false,
                    CHECKOUT_KEY to RemoteFeatureFlags().storeCurrencyPacksEnabled,
                    LEAGUE_KEY to false
                )
            ).await()
            // A successful fetch can return false when the values have not changed.
            remoteConfig.fetchAndActivate().await()
            fetchedAt = remoteConfig.info.fetchTimeMillis
            val age = System.currentTimeMillis() - fetchedAt
            expiresAtElapsed = if (age in 0L until FLAG_REFRESH_MS) {
                android.os.SystemClock.elapsedRealtime() + FLAG_REFRESH_MS - age
            } else 0L
            _flags.value = readFlags(remoteConfig).forRelease(
                playPackage = BuildConfig.APPLICATION_ID == "com.byrj.potato",
                fetchedAt = fetchedAt,
                now = System.currentTimeMillis()
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            closeLaunchControls()
            Log.w("RemoteConfig", "Release switches unavailable. Keeping previews closed.")
        }
    }

    private fun readFlags(remoteConfig: FirebaseRemoteConfig) = RemoteFeatureFlags(
        storeBannerTagline = remoteConfig.getString("store_banner_tagline")
            .ifBlank { "Signature themes & boosts" },
        bonusCoinsMultiplier = remoteConfig.getDouble("bonus_coins_multiplier")
            .coerceIn(1.0, 5.0),
        seasonTwoPreviewEnabled = remoteConfig.getBoolean("season_two_preview_enabled"),
        storeCurrencyPacksEnabled = remoteConfig.getBoolean(CHECKOUT_KEY),
        weeklyLeaderboardEnabled = remoteConfig.getBoolean(LEAGUE_KEY)
    )
}
