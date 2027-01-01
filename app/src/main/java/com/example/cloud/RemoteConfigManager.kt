package com.example.cloud

import android.util.Log
import com.google.firebase.remoteconfig.ConfigUpdate
import com.google.firebase.remoteconfig.ConfigUpdateListener
import com.google.firebase.remoteconfig.FirebaseRemoteConfigException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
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
    val weeklyLeaderboardEnabled: Boolean = false,
    val potatoLeague: Boolean = false,
    val updatePrompt: UpdatePrompt? = null,
    val storeIntroEndDay: Long = 0L
)

// Versioned controls leave older clients on their existing preview defaults.
private const val CHECKOUT_KEY = "play_checkout_v3_enabled"
private const val POTATO_KEY = "potato_league_v3_enabled"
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
        weeklyLeaderboardEnabled = fresh && weeklyLeaderboardEnabled,
        potatoLeague = fresh && weeklyLeaderboardEnabled && potatoLeague,
        updatePrompt = updatePrompt.takeIf { fresh }
    )
}

// Offline practice can use the last activated league setting. A confirmed
// closure stops new practice events from carrying a membership ticket.
internal fun leaguePracticeEnabled(): Boolean =
    Firebase.remoteConfig.getBoolean(LEAGUE_KEY) && Firebase.remoteConfig.getBoolean(POTATO_KEY)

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
        _flags.value = _flags.value.copy(storeCurrencyPacksEnabled = false, weeklyLeaderboardEnabled = false, potatoLeague = false, updatePrompt = null)
    }

    private val lock = Mutex()
    private var lastCheck = -300000L
    val updates = callbackFlow {
        val registration = Firebase.remoteConfig.addOnConfigUpdateListener(object : ConfigUpdateListener {
            override fun onUpdate(configUpdate: ConfigUpdate) { trySend(Unit) }
            override fun onError(error: FirebaseRemoteConfigException) {
                Log.w("RemoteConfig","Live updates unavailable. Periodic checks remain enabled.")
            }
        })
        awaitClose { registration.remove() }
    }
    suspend fun refreshFlags(manual: Boolean = false, pushed: Boolean = false): String = lock.withLock {
        if (manual) {
            val now = android.os.SystemClock.elapsedRealtime()
            val wait = 300000L - (now-lastCheck)
            if (wait > 0) return@withLock "Check again in ${(wait+59999)/60000} min."
            lastCheck = now
        }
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
                    "store_intro_end_epoch_day" to 0L,
                    CHECKOUT_KEY to RemoteFeatureFlags().storeCurrencyPacksEnabled,
                    POTATO_KEY to false,
                    LEAGUE_KEY to false,
                    PLAY_UPDATE_CODE to 0L,
                    DEV_UPDATE_CODE to 0L,
                    "update_title" to "",
                    "update_message" to "",
                    "update_reminder_hours" to 24L
                )
            ).await()
            // A successful fetch can return false when the values have not changed.
            if (manual) remoteConfig.fetch(0L).await()
            if (manual || pushed) remoteConfig.activate().await() else remoteConfig.fetchAndActivate().await()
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
            if (activeFlags().weeklyLeaderboardEnabled) "Leaderboard available." else "Checked just now. The league is closed."
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            closeLaunchControls()
            Log.w("RemoteConfig", "Release switches unavailable. Keeping previews closed.")
            "Couldn’t check availability. Please try again later."
        }
    }

    private fun readFlags(remoteConfig: FirebaseRemoteConfig) = RemoteFeatureFlags(
        storeBannerTagline = remoteConfig.getString("store_banner_tagline")
            .ifBlank { "Signature themes & boosts" },
        bonusCoinsMultiplier = remoteConfig.getDouble("bonus_coins_multiplier")
            .coerceIn(1.0, 5.0),
        seasonTwoPreviewEnabled = remoteConfig.getBoolean("season_two_preview_enabled"),
        storeCurrencyPacksEnabled = remoteConfig.getBoolean(CHECKOUT_KEY),
        storeIntroEndDay = remoteConfig.getLong("store_intro_end_epoch_day"),
        weeklyLeaderboardEnabled = remoteConfig.getBoolean(LEAGUE_KEY),
        potatoLeague = remoteConfig.getBoolean(POTATO_KEY),
        updatePrompt = remoteConfig.getLong(updateCodeKey(BuildConfig.DEVELOPER_FEATURES))
            .takeIf { it > BuildConfig.VERSION_CODE }?.let { code ->
                UpdatePrompt(
                    targetCode = code,
                    title = remoteConfig.getString("update_title").trim().take(60)
                        .ifBlank { "Update available" },
                    message = remoteConfig.getString("update_message").trim().take(240)
                        .ifBlank { "A newer version of Potato Math is available on Google Play." },
                    reminderHours = remoteConfig.getLong("update_reminder_hours")
                )
            }
    )
}
