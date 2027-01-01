package com.example.ui

import com.example.billing.Shortfall
import com.example.billing.shortfall
import com.example.ui.screens.CurrencyPrompt
import com.example.ui.screens.HelpPage
import com.example.ui.screens.PaymentHelp

import com.google.firebase.Firebase

import com.google.firebase.auth.auth

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.example.data.model.CompanionFeed
import androidx.core.content.ContextCompat
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Style
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.audio.SoundEffectEngine
import com.example.notifications.DailyReminderScheduler
import com.example.billing.PlayBillingManager
import com.example.cloud.CloudRestoreStrategy
import com.example.cloud.CloudSyncRepository
import com.example.cloud.LeaderboardRepository
import com.example.cloud.RemoteConfigManager
import com.example.cloud.CloudAccess
import com.example.cloud.createAccountWithEmail
import com.example.cloud.onGoogleSignInClicked
import com.example.cloud.reauthenticateWithEmailPassword
import com.example.cloud.reauthenticateWithGoogle
import com.example.cloud.refreshEmailVerificationStatus
import com.example.cloud.sendEmailPasswordReset
import com.example.cloud.sendEmailVerificationLink
import com.example.cloud.signInWithEmailAccount
import com.example.cloud.signOutGoogleAccount
import com.example.data.model.Difficulty
import com.example.data.model.ExamTricksCatalog
import com.example.data.model.GameCatalog
import com.example.data.model.GameMode
import com.example.data.model.OperationType
import com.example.data.model.RewardCategory
import com.example.data.repository.NumSparkRepository
import com.example.ui.components.CloudBackupConflictDialog
import com.example.ui.components.FrostThemeTourOverlay
import com.example.ui.components.GuidedAppTourOverlay
import com.example.ui.components.LimitedAureliaPromoDialog
import com.example.ui.components.LocalCalculatorNumpadLayout
import com.example.ui.components.UnlockCelebrationOverlay
import com.example.ui.screens.AuthMode
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BotArenaScreen
import com.example.ui.screens.CustomDrillLabScreen
import com.example.ui.screens.DailyWarmupScreen
import com.example.ui.screens.ExamDojoScreen
import com.example.ui.screens.ExamEliminationScreen
import com.example.ui.screens.GamePlayScreen
import com.example.ui.screens.GamesHubScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MathDropGameScreen
import com.example.ui.screens.MemoryVaultScreen
import com.example.ui.screens.MistakeNotebookScreen
import com.example.ui.screens.OnboardingTourScreen
import com.example.ui.screens.OperatorRushScreen
import com.example.ui.screens.QuestMapScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplitDuelGameScreen
import com.example.ui.screens.StatsScreen
import com.example.ui.screens.StoreScreen
import com.example.ui.screens.Target24GameScreen
import com.example.ui.screens.TargetMatrixScreen
import com.example.ui.screens.TrueFalseBlitzScreen
import com.example.ui.screens.VaultProfileScreen
import com.example.ui.screens.WorkingMemoryScreen
import com.example.ui.theme.AppThemeAtmosphere
import com.example.ui.theme.BricolageFontFamily
import com.example.ui.theme.LocalNumSparkPalette
import com.example.ui.theme.NumSparkTheme
import com.example.ui.theme.SurfaceThemePreset
import com.example.viewmodel.AppViewModel
import com.example.viewmodel.CloudAccountViewModel
import com.example.viewmodel.GameSessionViewModel
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collect

private const val ROUTE_HOME = "home"
private const val ROUTE_QUESTS = "quests"
private const val ROUTE_GAMES = "games"
private const val ROUTE_STATS = "stats"
private const val ROUTE_VAULT = "vault"

private const val ROUTE_BOT_ARENA = "sub/bot_arena"
private const val ROUTE_SETTINGS = "sub/settings"
private const val ROUTE_STORE = "sub/store"
private const val ROUTE_AUTH = "sub/auth?mode={mode}"
private const val ROUTE_EXAM_DOJO = "sub/exam_dojo"
private const val ROUTE_CUSTOM_LAB = "sub/custom_lab"
private const val ROUTE_MEMORY_VAULT = "sub/memory_vault"
private const val ROUTE_MISTAKE_NOTEBOOK = "sub/mistake_notebook"
private const val ROUTE_EXAM_ELIMINATION = "sub/exam_elimination"
private const val ROUTE_WORKING_MEMORY = "sub/working_memory"
private const val ROUTE_DAILY_WARMUP = "sub/daily_warmup"
private const val ROUTE_SPLIT_DUEL = "arcade/split_duel"
private const val ROUTE_GAME_DROP = "arcade/drop/{difficulty}"
private const val ROUTE_GAME_TF = "arcade/tf/{difficulty}"
private const val ROUTE_GAME_MATRIX = "arcade/matrix/{difficulty}"
private const val ROUTE_GAME_OPERATOR = "arcade/operator/{difficulty}"
private const val ROUTE_GAME_TARGET_24 = "arcade/target24/{difficulty}"
private const val ROUTE_PLAY_PATTERN = "play/{mode}/{difficulty}/{duration}/{operation}/{paramId}"

private data class BottomTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val primaryTabs = listOf(
    BottomTab(ROUTE_HOME, "Train", Icons.Rounded.Home, Icons.Outlined.Home),
    BottomTab(ROUTE_QUESTS, "Quests", Icons.Rounded.Explore, Icons.Outlined.Explore),
    BottomTab(ROUTE_GAMES, "Games", Icons.Rounded.SportsEsports, Icons.Outlined.SportsEsports),
    BottomTab(ROUTE_STATS, "Stats", Icons.Rounded.BarChart, Icons.Outlined.BarChart),
    BottomTab(ROUTE_VAULT, "Studio", Icons.Rounded.Style, Icons.Outlined.Style)
)

@Composable
internal fun NumSparkApp(
    repository: NumSparkRepository,
    currentUser: FirebaseUser?,
    deviceAccess: CloudAccess,
    retryDevice: () -> Unit,
    updateLaunchPending: Boolean,
    consumeUpdateLaunch: () -> Unit,
    onDarkThemeChanged: (Boolean) -> Unit = {}
) {
    val appViewModel: AppViewModel = viewModel(factory = AppViewModel.Factory(repository))
    val loadedProfile by appViewModel.loadedProfile.collectAsStateWithLifecycle()
    // Keep the branded window visible until the account's saved theme is known.
    val savedProfile = loadedProfile ?: return
    val campaigns = CompanionFeed.current.value
    val appContext = LocalContext.current.applicationContext
    val releaseCache = remember(appContext) { appContext.getSharedPreferences("public_launches", 0) }
    val developerBuild = com.example.BuildConfig.DEVELOPER_FEATURES
    // Only project the visible inventory. Never strip synced ownership or rewrite the saved equipment.
    val hiddenInventoryIds = remember(campaigns.released) {
        val known = campaigns
        (GameCatalog.mascots.map { it.id } + GameCatalog.rewards.map { it.id })
            .filterNot { GameCatalog.isPublicInventory(it, known, developerBuild) }.toSet()
    }
    fun displayed(id: String, fallback: String) =
        if (!developerBuild && (id in hiddenInventoryIds || id.startsWith("mascot_dev_") || GameCatalog.isDeveloperGear(id))) fallback else id
    val profile = remember(savedProfile, hiddenInventoryIds) {
        savedProfile.copy(
            equippedMascotId = displayed(savedProfile.equippedMascotId, "mascot_pip"),
            equippedHatId = displayed(savedProfile.equippedHatId, "hat_none"),
            equippedFxId = displayed(savedProfile.equippedFxId, "fx_none"),
            equippedColorId = displayed(savedProfile.equippedColorId, "color_default"),
            equippedTitleId = displayed(savedProfile.equippedTitleId, "title_spark"),
            equippedThemeId = displayed(savedProfile.equippedThemeId, GameCatalog.DEFAULT_THEME_ID)
        )
    }
    val modeRecords by appViewModel.modeRecords.collectAsStateWithLifecycle()
    val questProgress by appViewModel.questProgress.collectAsStateWithLifecycle()
    val syncedRewards by appViewModel.unlockedRewardIds.collectAsStateWithLifecycle()
    val unlockedRewards = remember(syncedRewards, hiddenInventoryIds) {
        if (developerBuild) syncedRewards else syncedRewards.filterTo(mutableSetOf()) { displayed(it, "") != "" }
    }
    val claimedChests by appViewModel.claimedChestIds.collectAsStateWithLifecycle()
    val quickConfig by appViewModel.quickConfig.collectAsStateWithLifecycle()
    val toastMessage by appViewModel.toastMessage.collectAsStateWithLifecycle()
    val unlockEvent by appViewModel.unlockEvent.collectAsStateWithLifecycle()
    val showAppTour by appViewModel.showAppTour.collectAsStateWithLifecycle()
    val recentQuestClearId by appViewModel.recentQuestClearId.collectAsStateWithLifecycle()
    val showAureliaPromoPopup by appViewModel.showAureliaPromoPopup.collectAsStateWithLifecycle()
    val showFrostThemeTour by appViewModel.showFrostThemeTour.collectAsStateWithLifecycle()
    val requestedVaultCategory by appViewModel.requestedVaultCategory.collectAsStateWithLifecycle()

    val context = LocalContext.current
    var clockRevision by remember { mutableStateOf(0) }
    loadedProfile?.let { saved ->
        LaunchedEffect(saved.reminderEnabled, saved.reminderHour, saved.reminderMinute, clockRevision) {
            if (saved.reminderEnabled) {
                DailyReminderScheduler.scheduleDailyReminder(context, saved.reminderHour, saved.reminderMinute)
            } else {
                DailyReminderScheduler.cancelDailyReminder(context)
            }
        }
    }
    val appScope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val signInState by com.example.cloud.SignInAttempt.state.collectAsStateWithLifecycle()
    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var authNotice by remember { mutableStateOf<String?>(null) }
    val failedEmailUid by com.example.cloud.verificationDeliveryFailure.collectAsStateWithLifecycle()
    var emailAction by remember { mutableStateOf(false) }
    var resendUntil by remember { mutableStateOf(0L) }
    var verifyUntil by remember { mutableStateOf(0L) }
    fun startEmailAction(send: Boolean): Boolean {
        val now = android.os.SystemClock.elapsedRealtime()
        if (emailAction) return false
        if (now < (if (send) resendUntil else verifyUntil)) {
            authNotice = if (send) "Wait a moment before requesting another email." else "Please wait a few seconds before checking again."
            return false
        }
        if (send) resendUntil = now + 30000 else verifyUntil = now + 3000
        emailAction = true
        return true
    }

    val remoteConfigManager = remember { RemoteConfigManager() }
    val fetchedFlags by remoteConfigManager.flags.collectAsStateWithLifecycle()


    val cloudViewModel: CloudAccountViewModel? = if (currentUser != null) {
        val uid = currentUser.uid
        key(uid) {
            viewModel<CloudAccountViewModel>(
                key = "cloud_$uid",
                factory = viewModelFactory {
                    initializer {
                        CloudAccountViewModel(
                            syncRepository = CloudSyncRepository(
                                context = context.applicationContext,
                                repository = repository,
                                accountUid = uid
                            ),
                            leaderboardRepository = LeaderboardRepository(context.applicationContext),
                            currentUserId = uid
                        )
                    }
                }
            )
        }
    } else null

    val firstSaveChecked by (cloudViewModel?.firstSaveChecked?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(true) })
    val deletionUnknown by (cloudViewModel?.deletionUnknown?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(false) })
    val isCloudSyncing by (cloudViewModel?.isSyncing?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(false) })
    val isDeletingAccount by (cloudViewModel?.isDeletingAccount?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(false) })
    val lastSyncSummary by (cloudViewModel?.lastSyncSummary?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(null) })
    val syncedRevision by (cloudViewModel?.syncedRevision?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf<Long?>(null) })
    val syncPending by (cloudViewModel?.retryNeeded?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(false) })
    val cloudSyncMessage by (cloudViewModel?.syncMessage?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(null) })
    val pendingAccountSwitch by (cloudViewModel?.pendingAccountSwitch?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(null) })
    val pendingConflict by (cloudViewModel?.pendingConflict?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(null) })
    val resolvingConflictStrategy by (cloudViewModel?.resolvingConflictStrategy?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(null) })
    val conflictResolveError by (cloudViewModel?.conflictResolveError?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(null) })
    val heldCurrencyNotice by (cloudViewModel?.heldCurrencyNotice?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(null) })
    val overspendConflict by (cloudViewModel?.overspendConflict?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(emptyList()) })
    val requiresReauthForDelete by (cloudViewModel?.requiresReauthForDelete?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(false) })
    val emailVerified by (cloudViewModel?.emailVerified?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(true) })
    LaunchedEffect(cloudSyncMessage) {
        val msg = cloudSyncMessage
        if (msg != null) {
            appViewModel.showToast(msg)
            cloudViewModel?.clearSyncMessage()
        }
    }

    val internetAvailable by remember(context) {
        val connectivity = requireNotNull(context.getSystemService(ConnectivityManager::class.java))
        callbackFlow {
            fun publishConnectivity() {
                val capabilities = connectivity.getNetworkCapabilities(connectivity.activeNetwork)
                trySend(capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true)
            }
            val networkCallback = object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                    trySend(capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))
                }

                override fun onLost(network: Network) {
                    trySend(false)
                }
            }
            connectivity.registerDefaultNetworkCallback(networkCallback)
            publishConnectivity()
            awaitClose { connectivity.unregisterNetworkCallback(networkCallback) }
        }
    }.collectAsStateWithLifecycle(initialValue = false)

    val lifecycleOwner = LocalLifecycleOwner.current
    val deferredSaves = remember { context.getSharedPreferences("deferred_saves", android.content.Context.MODE_PRIVATE) }
    val reviewUid = currentUser?.uid.orEmpty()
    var deferredVersion by remember(reviewUid) { mutableStateOf(deferredSaves.getLong(reviewUid, -1L)) }
    fun deferUntil(version: Long) {
        deferredVersion = version
        if (version < 0) deferredSaves.edit().remove(reviewUid).apply()
        else deferredSaves.edit().putLong(reviewUid, version).apply()
    }
    val reviewDeferred = pendingConflict?.cloudBackup?.syncVersion == deferredVersion
    LaunchedEffect(pendingConflict, firstSaveChecked) {
        if (firstSaveChecked && pendingConflict == null && deferredVersion >= 0) deferUntil(-1)
    }
    val verified = deviceAccess == CloudAccess.Ready
    val cloudReady = verified && internetAvailable && !isDeletingAccount
    // Rivals validates each request against the active device. A retryable save
    // failure must not suspend its answer queue or block a rematch.
    val accountReady = verified && !isDeletingAccount && firstSaveChecked && pendingConflict == null &&
        pendingAccountSwitch == null && overspendConflict.isEmpty()
    val onlineFeatures = accountReady && internetAvailable && !syncPending
    // A network handover may briefly lose validation. Keep in-flight requests
    // alive during that gap, but never delay an account or device restriction.
    var rivalsNetwork by remember(currentUser?.uid) { mutableStateOf(internetAvailable) }
    LaunchedEffect(internetAvailable, currentUser?.uid) {
        if (!internetAvailable) delay(1200L)
        rivalsNetwork = internetAvailable
    }
    val rivalsOnline = accountReady && (internetAvailable || rivalsNetwork)
    LaunchedEffect(lifecycleOwner, internetAvailable) {
        if (!developerBuild) CompanionFeed.restore(releaseCache)
        if (!com.example.BuildConfig.DEVELOPER_FEATURES && internetAvailable) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                while (true) {
                    delay(CompanionFeed.refresh(releaseCache))
                }
            }
        }
    }
    val remoteFlags = if (onlineFeatures) fetchedFlags else fetchedFlags.copy(
        storeCurrencyPacksEnabled = false, weeklyLeaderboardEnabled = false, potatoLeague = false
    )
    val backupNotice = if (currentUser == null || isCloudSyncing) null else
        cloudSyncDetail(deviceAccess, internetAvailable, syncPending, pendingConflict != null)
    var lastRetry by remember { mutableStateOf(-10000L) }
    val retryBackup: () -> Unit = {
        val now = android.os.SystemClock.elapsedRealtime()
        when {
            !internetAvailable -> appViewModel.showToast("You’re offline. We’ll retry when you reconnect.")
            !verified -> retryDevice()
            pendingConflict != null -> {
                cloudViewModel?.reviewSaves { deferUntil(-1) }
            }
            now - lastRetry < 5000L -> appViewModel.showToast("Please wait a few seconds before trying again.")
            else -> {
                lastRetry = now
                cloudViewModel?.syncNow(silent = false)
            }
        }
    }
    var gap by remember(currentUser?.uid) { mutableStateOf<Shortfall?>(null) }
    var packFilter by remember(currentUser?.uid) { mutableStateOf<String?>(null) }
    fun spend(cost: Int, gems: Boolean = false, owned: Boolean = false, action: () -> Unit) {
        if (pendingConflict != null) appViewModel.showToast("Review your saves in Account before spending.")
        else if (!isDeletingAccount) {
            val missing = shortfall(cost, if (gems) profile.sparkGems else profile.sparkCoins, gems, owned)
            if (missing != null && !profile.pendingSpendConflict && remoteFlags.storeCurrencyPacksEnabled) {
                gap = missing
            } else action()
        }
    }
    var dismissedAccountNotice by remember(currentUser?.uid, deviceAccess) { mutableStateOf(false) }
    LaunchedEffect(internetAvailable) {
        if (internetAvailable && deviceAccess == CloudAccess.Paused) retryDevice()
    }
    LaunchedEffect(cloudViewModel, cloudReady) {
        if (cloudReady) {
            cloudViewModel?.runInitialSignInSyncCheck()
            cloudViewModel?.refreshEmailVerification()
        }
    }

    val rewardDeadline by (cloudViewModel?.rewardDue?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(0L) })
    LaunchedEffect(cloudViewModel, rewardDeadline, internetAvailable, cloudReady, firstSaveChecked,
        pendingAccountSwitch, pendingConflict, overspendConflict, isDeletingAccount, lifecycleOwner) {
        if (cloudViewModel != null && firstSaveChecked && rewardDeadline > 0 && cloudReady &&
            internetAvailable && pendingAccountSwitch == null && pendingConflict == null &&
            overspendConflict.isEmpty() && !isDeletingAccount) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                delay((rewardDeadline - System.currentTimeMillis()).coerceAtLeast(0L))
                cloudViewModel.isSyncing.first { !it }
                if (cloudViewModel.rewardDue.value == rewardDeadline && !cloudViewModel.retryNeeded.value) {
                    cloudViewModel.syncNow(silent = true, automatic = true)
                }
            }
        }
    }

    // Do not restart the outage timer on every local XP change. The recovery
    // attempt reads the most recent Room revision when it actually runs.
    LaunchedEffect(
        cloudViewModel, lifecycleOwner, cloudReady, syncPending,
        pendingAccountSwitch, pendingConflict, overspendConflict, isDeletingAccount,
        loadedProfile != null, if (syncPending) null else loadedProfile?.localRevision
    ) {
        if (cloudViewModel != null && cloudReady && loadedProfile != null &&
            pendingAccountSwitch == null && pendingConflict == null &&
            overspendConflict.isEmpty() && !isDeletingAccount
        ) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                if (!syncPending) delay(8000L)
                do {
                    cloudViewModel.isSyncing.first { !it }
                    val wait = cloudViewModel.retryDelayMillis()
                    if (wait > 0L) delay(wait)
                    cloudViewModel.isSyncing.first { !it }
                    if (syncPending && !cloudViewModel.retryNeeded.value) break
                    cloudViewModel.syncNow(silent = true, automatic = true)
                    cloudViewModel.isSyncing.first { !it }
                    // Let account/conflict state propagate even if a sync was refused.
                    if (cloudViewModel.retryNeeded.value) delay(1000L)
                } while (cloudViewModel.retryNeeded.value)
            }
        }
    }

    val requireSignInHandler = remember { mutableStateOf<() -> Unit>({}) }

    val billingManager = remember(context, currentUser?.uid) {
        val billingUid = currentUser?.uid
        PlayBillingManager(
            accountUid = billingUid,
            context = context.applicationContext,
            onPersistVerifiedPurchase = { tokenHash, productId, coinsForToken, gemsForToken, serverSparkCoins, serverSparkGems, serverPurchasedCoins, serverPurchasedGems, label, alreadyCreditedOnServer ->
                appViewModel.applyVerifiedPlayPurchase(
                    tokenHash = tokenHash,
                    productId = productId,
                    coinsForToken = coinsForToken,
                    gemsForToken = gemsForToken,
                    serverSparkCoins = serverSparkCoins,
                    serverSparkGems = serverSparkGems,
                    serverPurchasedCoins = serverPurchasedCoins,
                    serverPurchasedGems = serverPurchasedGems,
                    label = label,
                    alreadyCreditedOnServer = alreadyCreditedOnServer,
                    expectedOwnerUid = checkNotNull(billingUid)
                )
            },
            onRecordPendingPurchase = { hash, id, checking ->
                appViewModel.recordPendingPlayPurchase(hash, id, checking, checkNotNull(billingUid))
            },
            onApplyRefundedPurchase = { hash, id ->
                appViewModel.applyRefundedPlayPurchase(hash, id, checkNotNull(billingUid))
            },
            onRequireSignIn = {
                requireSignInHandler.value.invoke()
            },
            onBillingMessage = { msg ->
                appViewModel.showToast(msg)
            }
        )
    }

    // Keep the purchase callback alive through Play UI and temporary connection loss.
    DisposableEffect(billingManager) {
        onDispose { billingManager.release() }
    }
    val billingState by billingManager.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(billingManager, cloudReady) {
        if (cloudReady && !billingManager.uiState.value.isBillingReady) billingManager.start()
    }
    val checkoutEnabled by androidx.compose.runtime.rememberUpdatedState(onlineFeatures)
    LaunchedEffect(lifecycleOwner, billingManager, cloudReady, billingState.isBillingReady,
        billingState.recoveryVersion, cloudViewModel, pendingConflict, firstSaveChecked) {
        if (cloudReady && billingState.isBillingReady && cloudViewModel != null && pendingConflict == null && firstSaveChecked) {
            lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                billingManager.recoverOrders(cloudViewModel::reconcilePurchasesAndRefresh)
            }
        }
    }

    val today by appViewModel.calendarDay.collectAsStateWithLifecycle()
    val practiceHistory by appViewModel.freyaHistory.collectAsStateWithLifecycle()
    val offersReady = syncedRewards.isNotEmpty() && practiceHistory != null &&
        (currentUser == null || firstSaveChecked)
    val freyaProgress = remember(practiceHistory, today) {
        com.example.data.repository.freyaProgress(practiceHistory.orEmpty(), today)
    }
    LaunchedEffect(lifecycleOwner, remoteConfigManager, internetAvailable) {
        if (!internetAvailable) {
            remoteConfigManager.closeLaunchControls()
            return@LaunchedEffect
        }
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            launch { remoteConfigManager.updates.collect { remoteConfigManager.refreshFlags(pushed = true) } }
            while (true) {
                remoteConfigManager.refreshFlags()
                delay(com.example.cloud.FLAG_REFRESH_MS / 2)
            }
        }
    }
    LaunchedEffect(lifecycleOwner, appViewModel, clockRevision) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                appViewModel.refreshCalendarDay()
                // Sleep once until local midnight instead of polling every 60s.
                val now = java.util.Calendar.getInstance()
                val nextDay = (now.clone() as java.util.Calendar).apply {
                    add(java.util.Calendar.DATE, 1)
                    set(java.util.Calendar.HOUR_OF_DAY, 0)
                    set(java.util.Calendar.MINUTE, 0)
                    set(java.util.Calendar.SECOND, 0)
                    set(java.util.Calendar.MILLISECOND, 0)
                }
                delay((nextDay.timeInMillis - now.timeInMillis).coerceAtLeast(1_000L))
            }
        }
    }
    DisposableEffect(context, appViewModel) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                clockRevision++
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }
    LaunchedEffect(lifecycleOwner, appViewModel) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            appViewModel.refreshCalendarDay()
        }
    }

    LaunchedEffect(
        loadedProfile?.onboardingCompleted,
        loadedProfile?.frostThemeTourEligible,
        loadedProfile?.frostThemeTourCompleted,
        showAppTour,
        showAureliaPromoPopup,
        unlockEvent
    ) {
        if (loadedProfile?.onboardingCompleted == true && !showAppTour) {
            appViewModel.checkAureliaPromoPopupOnLaunch()

            if (!showAureliaPromoPopup && unlockEvent == null) {
                appViewModel.checkFrostThemeTourOnLaunch()
            }
        }
    }

    val activeSurfacePreset = SurfaceThemePreset.fromId(
        id = profile.surfaceThemeId,
        fallbackDark = profile.darkThemeEnabled
    )
    val activeAtmosphere = AppThemeAtmosphere.fromThemeId(profile.equippedThemeId)
    val effectiveIsDark = when (activeAtmosphere) {
        AppThemeAtmosphere.FREYA_BOREALIS_NIGHT -> true
        AppThemeAtmosphere.FREYA_GLACIER_PALACE -> false
        AppThemeAtmosphere.CINDERELLA_MIDNIGHT_BALL -> true
        AppThemeAtmosphere.CINDERELLA_GLASS_SLIPPER -> false
        AppThemeAtmosphere.AURELIA_LANTERN_NIGHT -> true
        AppThemeAtmosphere.AURELIA_SUNDROP_BLOOM -> false
        AppThemeAtmosphere.RUNE_NIGHT -> true
        AppThemeAtmosphere.REI_NIGHT -> true
        AppThemeAtmosphere.VESPA_NIGHT -> true
        AppThemeAtmosphere.RIO_NIGHT -> true
        AppThemeAtmosphere.AKARI_NIGHT -> true
        AppThemeAtmosphere.RUNE_DAWN -> false
        AppThemeAtmosphere.REI_DAWN -> false
        AppThemeAtmosphere.VESPA_DAWN -> false
        AppThemeAtmosphere.RIO_DAWN -> false
        AppThemeAtmosphere.AKARI_DAWN -> false
        AppThemeAtmosphere.WUKONG_HEAVEN_HAVOC -> true
        AppThemeAtmosphere.WUKONG_HUAGUOSHAN -> false
        AppThemeAtmosphere.NONE -> activeSurfacePreset.isDark
    }

    LaunchedEffect(effectiveIsDark) {
        onDarkThemeChanged(effectiveIsDark)
    }

    LaunchedEffect(
        profile.soundEnabled,
        profile.sfxVolume,
        profile.mascotVoicesEnabled,
        profile.soundPackId,
        profile.equippedMascotId
    ) {
        SoundEffectEngine.enabled = profile.soundEnabled
        SoundEffectEngine.sfxVolume = profile.sfxVolume
        SoundEffectEngine.mascotVoicesEnabled = profile.mascotVoicesEnabled
        SoundEffectEngine.setSoundPack(profile.soundPackId)
        SoundEffectEngine.preloadMascotVoices(profile.equippedMascotId)
        if (SoundEffectEngine.audible(profile.soundEnabled, profile.sfxVolume)) {
            SoundEffectEngine.bindContext(appContext)
        }
    }

    val bestScoreByMode = remember(modeRecords) {
        modeRecords.mapValues { (_, summary) -> summary.bestScore }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            appViewModel.clearToast()
        }
    }

    NumSparkTheme(
        surfaceThemeId = profile.surfaceThemeId,
        accentColorId = profile.accentColorId,
        equippedThemeId = profile.equippedThemeId,
        darkThemeFallback = profile.darkThemeEnabled
    ) {
        var historyOpen by remember(currentUser?.uid) { mutableStateOf(false) }
        val openRewardActivity: (() -> Unit)? = if (cloudViewModel != null) ({ historyOpen = true }) else null
        CompositionLocalProvider(
            com.example.ui.components.LocalRewardActivity provides openRewardActivity,
            androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onSurface,
            LocalCalculatorNumpadLayout provides profile.numpadCalculatorLayout,
        ) {
        val navController = rememberNavController()
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentRoute = navBackStackEntry?.destination?.route
        val isFullScreenRoute = currentRoute == "potato_league" || currentRoute?.startsWith("play/") == true ||
            currentRoute?.startsWith("arcade/") == true ||
            currentRoute?.startsWith("sub/") == true

        val rivalsEntry = com.example.rivals.PrivateRivals(
            currentUser?.uid?.takeIf { emailVerified == true && !isDeletingAccount },
            loadedProfile?.onboardingCompleted == true && !showAppTour && pendingConflict == null &&
                currentRoute in listOf(ROUTE_HOME, ROUTE_QUESTS, ROUTE_GAMES, ROUTE_STATS, ROUTE_VAULT),
            online = rivalsOnline,
            equippedMascot = profile.equippedMascotId,
            onPractice = appViewModel::recordRivalPractice,
            refreshRewards = {
                if (onlineFeatures) cloudViewModel?.let { account ->
                    account.isSyncing.first { !it }
                    account.syncNow(silent = true)
                }
            }
        )

        fun leaveScreen() {
            val entry = navController.currentBackStackEntry ?: return
            if (entry.destination.route != ROUTE_HOME && navController.previousBackStackEntry != null &&
                entry.lifecycle.currentState == androidx.lifecycle.Lifecycle.State.RESUMED) {
                navController.popBackStack()
            }
        }

        fun launchGame(
            mode: GameMode,
            difficulty: Difficulty,
            durationSeconds: Int,
            operation: OperationType = OperationType.MIXED,
            paramId: String = "none"
        ) {
            navController.navigate(
                "play/${mode.name}/${difficulty.name}/$durationSeconds/${operation.name}/$paramId"
            )
        }

        val openSettings: () -> Unit = {
            SoundEffectEngine.playTap()
            navController.navigate(ROUTE_SETTINGS)
        }

        val openStore: () -> Unit = {
            packFilter = null
            SoundEffectEngine.playTap()
            navController.navigate(ROUTE_STORE)
        }

        if (currentRoute == ROUTE_STORE || currentRoute == ROUTE_VAULT) {
            gap?.takeIf { remoteFlags.storeCurrencyPacksEnabled }?.let { missing ->
                CurrencyPrompt(missing, close = { gap = null }, open = {
                    gap = null
                    if (remoteConfigManager.activeFlags().storeCurrencyPacksEnabled) {
                        packFilter = missing.unit
                        if (currentRoute != ROUTE_STORE) navController.navigate(ROUTE_STORE)
                    }
                })
            }
        }
        LaunchedEffect(currentRoute, remoteFlags.storeCurrencyPacksEnabled) {
            gap = null
            if (currentRoute != ROUTE_STORE || !remoteFlags.storeCurrencyPacksEnabled) packFilter = null
        }

        val openAuth: () -> Unit = {
            SoundEffectEngine.playTap()
            navController.navigate("sub/auth?mode=${AuthMode.LOGIN.name}")
        }

        val inbox by key(currentUser?.uid) {
            cloudViewModel?.inbox?.collectAsStateWithLifecycle()
                ?: remember { mutableStateOf(com.example.cloud.GiftInbox()) }
        }
        var giftsOpen by remember(currentUser?.uid) { mutableStateOf(false) }
        val giftsReady = cloudViewModel != null && onlineFeatures && emailVerified == true &&
            syncedRevision == profile.localRevision && profile.onboardingCompleted
        val giftScreen = currentRoute == ROUTE_HOME || currentRoute == ROUTE_SETTINGS
        var giftClock by remember(inbox.checkedAt) { mutableStateOf(android.os.SystemClock.elapsedRealtime()) }
        LaunchedEffect(lifecycleOwner, giftScreen, inbox.checkedAt) {
            if (giftScreen && inbox.gifts.isNotEmpty()) lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                while (true) {
                    giftClock = android.os.SystemClock.elapsedRealtime()
                    delay(15_000L)
                }
            }
        }
        val visibleGifts = inbox.active(giftClock)
        val readyCount = visibleGifts.count { it.claimable }
        LaunchedEffect(lifecycleOwner, cloudViewModel, giftsReady, giftScreen, showAppTour) {
            if (giftsReady && giftScreen && !showAppTour && cloudViewModel != null) {
                lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    while (true) {
                        cloudViewModel.isSyncing.first { !it }
                        cloudViewModel.refreshGifts(background = true)
                        delay(300_000L)
                    }
                }
            }
        }
        if (historyOpen && cloudViewModel != null && !isDeletingAccount && pendingAccountSwitch == null &&
            pendingConflict == null && overspendConflict.isEmpty()) {
            val history by cloudViewModel.history.collectAsStateWithLifecycle()
            LaunchedEffect(internetAvailable, isCloudSyncing, cloudReady) {
                if (!isCloudSyncing) cloudViewModel.loadRewards(internetAvailable && cloudReady)
            }
            com.example.ui.components.RewardHistoryDialog(history, isCloudSyncing, internetAvailable && cloudReady,
                sync = { cloudViewModel.syncNow() }, close = { historyOpen = false })
        }
        val openGifts: () -> Unit = {
            SoundEffectEngine.playTap()
            if (currentUser == null || emailVerified != true || deviceAccess.requiresAccountAction) openAuth()
            else {
                giftsOpen = true
                if (giftsReady && !isCloudSyncing) {
                    if (!inbox.freshForOpen(android.os.SystemClock.elapsedRealtime())) cloudViewModel?.refreshGifts()
                }
                else if (!isCloudSyncing && internetAvailable) retryBackup()
            }
        }
        LaunchedEffect(giftsOpen, inbox.newAutomatic) {
            if (giftsOpen && inbox.newAutomatic) cloudViewModel?.markGiftsSeen()
        }
        if (giftsOpen && giftScreen && currentUser != null && !isDeletingAccount && pendingConflict == null &&
            pendingAccountSwitch == null && overspendConflict.isEmpty()) {
            com.example.ui.screens.GiftInboxSheet(
                inbox, visibleGifts, currentUser.email ?: "Your signed-in account",
                availability = when {
                    !internetAvailable -> "You’re offline. Reconnect to collect your gifts."
                    isCloudSyncing && !inbox.loading -> "Syncing your account…"
                    !giftsReady && !inbox.loading -> "Finish cloud sync to collect your gifts."
                    else -> null
                },
                onRefresh = { cloudViewModel?.refreshGifts() },
                onClaim = { cloudViewModel?.refreshGifts(claim = it) },
                onDismiss = { giftsOpen = false }
            )
        }

        val league = repository.league?.takeIf { remoteFlags.potatoLeague && emailVerified == true }
        val openLeague: () -> Unit = {
            if (league == null) openAuth()
            else navController.navigate("potato_league") { launchSingleTop = true }
        }
        LaunchedEffect(repository.league, league) {
            if (league != null) league.load() else repository.league?.clearBoard()
        }

        SideEffect {
            requireSignInHandler.value = {
                appViewModel.showToast("Sign in to buy packs and keep them with your account.")
                openAuth()
            }
        }

        val openSignUp: () -> Unit = {
            SoundEffectEngine.playTap()
            navController.navigate("sub/auth?mode=${AuthMode.SIGN_UP.name}")
        }

        fun navigateTab(route: String) {
            if (navController.currentDestination?.route == route) return
            SoundEffectEngine.playTap()
            // Home already sits below the selected tab. Restoring by the start
            // destination can bring back the very tab we just popped.
            if (route == ROUTE_HOME) {
                if (!navController.popBackStack(ROUTE_HOME, inclusive = false, saveState = true)) {
                    navController.navigate(ROUTE_HOME) { launchSingleTop = true }
                }
                return
            }
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 700.dp && !isFullScreenRoute
            val palette = LocalNumSparkPalette.current

            CompositionLocalProvider(
                androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onBackground
            ) {
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (useRail) {
                        val railActiveBg = if (palette.dockActiveBg != Color.Unspecified) palette.dockActiveBg else palette.heroAccent
                        val railActiveInk = if (palette.dockActiveInk != Color.Unspecified) palette.dockActiveInk else palette.onHeroAccent
                        val railInactiveInk = if (palette.dockInactiveInk != Color.Unspecified) palette.dockInactiveInk else palette.heroMutedInk
                        val railSelectedText = if (palette.isSpatialGlass) railActiveBg else palette.heroInk
                        val railBorder = when {
                            palette.isSpatialGlass -> androidx.compose.foundation.BorderStroke(
                                1.05.dp,
                                Brush.linearGradient(
                                    listOf(
                                        if (palette.glassRimTop != Color.Unspecified) palette.glassRimTop else Color.White,
                                        if (palette.glassRimBottom != Color.Unspecified) palette.glassRimBottom else Color(0xFF7DD3FC).copy(alpha = 0.50f)
                                    )
                                )
                            )
                            palette.atmosphere == com.example.ui.theme.AppThemeAtmosphere.CINDERELLA_MIDNIGHT_BALL ->
                                androidx.compose.foundation.BorderStroke(
                                    1.05.dp,
                                    Brush.linearGradient(
                                        listOf(
                                            Color(0xFFFDE68A).copy(alpha = 0.45f),
                                            Color(0xFF60A5FA).copy(alpha = 0.28f)
                                        )
                                    )
                                )
                            palette.atmosphere == com.example.ui.theme.AppThemeAtmosphere.WUKONG_HEAVEN_HAVOC ->
                                androidx.compose.foundation.BorderStroke(
                                    1.1.dp,
                                    Brush.linearGradient(
                                        listOf(
                                            Color(0xFFF59E0B).copy(alpha = 0.52f),
                                            Color(0xFFDC2626).copy(alpha = 0.34f)
                                        )
                                    )
                                )
                            palette.atmosphere == com.example.ui.theme.AppThemeAtmosphere.WUKONG_HUAGUOSHAN ->
                                androidx.compose.foundation.BorderStroke(
                                    1.05.dp,
                                    Color(0xFF5EEAD4).copy(alpha = 0.34f)
                                )
                            else -> androidx.compose.foundation.BorderStroke(
                                1.dp,
                                Color.White.copy(alpha = 0.12f)
                            )
                        }
                        androidx.compose.foundation.layout.Box(
                            modifier = Modifier
                                .padding(start = 12.dp, top = 16.dp, bottom = 16.dp)
                                .navigationBarsPadding()
                        ) {
                            androidx.compose.material3.Surface(
                                shape = androidx.compose.foundation.shape.RoundedCornerShape(30.dp),
                                color = palette.dockSurface,
                                border = railBorder,
                                shadowElevation = if (palette.isSpatialGlass) 6.dp else 10.dp
                            ) {
                                NavigationRail(
                                    modifier = Modifier.verticalScroll(rememberScrollState()),
                                    containerColor = Color.Transparent
                                ) {
                                    primaryTabs.forEach { tab ->
                                        val selected = currentRoute == tab.route
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { navigateTab(tab.route) },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = null
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = tab.label,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.Bold
                                                        else androidx.compose.ui.text.font.FontWeight.Medium
                                                    )
                                                )
                                            },
                                            colors = androidx.compose.material3.NavigationRailItemDefaults.colors(
                                                selectedIconColor = railActiveInk,
                                                selectedTextColor = railSelectedText,
                                                indicatorColor = railActiveBg,
                                                unselectedIconColor = railInactiveInk,
                                                unselectedTextColor = railInactiveInk
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }

                    val primaryRouteSet = remember { primaryTabs.map { it.route }.toSet() }
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_HOME,
                        modifier = Modifier.weight(1f),
                        enterTransition = {
                            val isTabSwitch = initialState.destination.route in primaryRouteSet &&
                                targetState.destination.route in primaryRouteSet
                            if (isTabSwitch) {
                                androidx.compose.animation.EnterTransition.None
                            } else {
                                slideInHorizontally(
                                    animationSpec = tween(230, easing = FastOutSlowInEasing),
                                    initialOffsetX = { (it * 0.14f).toInt() }
                                ) + fadeIn(animationSpec = tween(200, easing = FastOutSlowInEasing))
                            }
                        },
                        exitTransition = {
                            val isTabSwitch = initialState.destination.route in primaryRouteSet &&
                                targetState.destination.route in primaryRouteSet
                            if (isTabSwitch) {
                                androidx.compose.animation.ExitTransition.None
                            } else {
                                fadeOut(animationSpec = tween(160, easing = FastOutSlowInEasing))
                            }
                        },
                        popEnterTransition = {
                            val isTabSwitch = initialState.destination.route in primaryRouteSet &&
                                targetState.destination.route in primaryRouteSet
                            if (isTabSwitch) {
                                androidx.compose.animation.EnterTransition.None
                            } else {
                                slideInHorizontally(
                                    animationSpec = tween(210, easing = FastOutSlowInEasing),
                                    initialOffsetX = { -(it * 0.08f).toInt() }
                                ) + fadeIn(animationSpec = tween(180, easing = FastOutSlowInEasing))
                            }
                        },
                        popExitTransition = {
                            val isTabSwitch = initialState.destination.route in primaryRouteSet &&
                                targetState.destination.route in primaryRouteSet
                            if (isTabSwitch) {
                                androidx.compose.animation.ExitTransition.None
                            } else {
                                slideOutHorizontally(
                                    animationSpec = tween(200, easing = FastOutSlowInEasing),
                                    targetOffsetX = { (it * 0.16f).toInt() }
                                ) + fadeOut(animationSpec = tween(160, easing = FastOutSlowInEasing))
                            }
                        }
                    ) {
                        composable("potato_league") {
                            if (league == null) {
                                LaunchedEffect(Unit) { navController.popBackStack() }
                            } else {
                                com.example.league.LeagueScreen(league,profile.hapticsEnabled,
                                    back = { navController.popBackStack() },
                                    sprint = {
                                        if (remoteConfigManager.activeFlags().potatoLeague)
                                            launchGame(GameMode.SPEED_DRILL, Difficulty.MEDIUM, 60, OperationType.MIXED, "weekly_ranked")
                                        else appViewModel.showToast("Reconnect to check league availability.")
                                    })
                            }
                        }
                        composable(ROUTE_HOME) {
                            val activeMistakeCount by appViewModel.activeMistakeCount.collectAsStateWithLifecycle()
                            val masteredMemoryCount by appViewModel.instantFactCount.collectAsStateWithLifecycle()
                            val heatmapActivity by appViewModel.heatmapActivity.collectAsStateWithLifecycle()
                            val operationStats by appViewModel.operationStats.collectAsStateWithLifecycle()
                            val weeklyMissions by appViewModel.weeklyMissions.collectAsStateWithLifecycle()
                            val dailyMissions by appViewModel.dailyMissions.collectAsStateWithLifecycle()
                            val completedLessons = remember(profile.completedLessonIds) {
                                ExamTricksCatalog.parseCompletedIds(profile.completedLessonIds).size
                            }
                            HomeScreen(
                                journalAccount = currentUser?.uid?.let { "account:$it" } ?: "guest",
                                giftShortcut = if (!showAppTour && (readyCount > 0 ||
                                    (inbox.newAutomatic && visibleGifts.any { it.automatic && it.status == "claimed" }))) {
                                    { com.example.ui.screens.GiftBanner(readyCount, openGifts) }
                                } else null,
                                backupStatus = if (pendingConflict != null && reviewDeferred) {
                                    { SaveReviewNotice(cloudReady, isCloudSyncing, retryBackup) }
                                } else if (currentUser != null && deviceAccess.requiresAccountAction &&
                                    !dismissedAccountNotice && internetAvailable && !showAppTour &&
                                    pendingConflict == null && !isDeletingAccount) {
                                    { AccountActionNotice(deviceAccess, openAuth) { dismissedAccountNotice = true } }
                                } else null,
                                leagueShortcut = if (remoteFlags.potatoLeague) {
                                    { com.example.league.LeagueShortcut(league,openLeague) }
                                } else null,
                                profile = profile,
                                quickConfig = quickConfig,
                                dailyMissions = dailyMissions,
                                weeklyMissions = weeklyMissions,
                                operationStats = operationStats,
                                heatmapActivity = heatmapActivity,
                                claimedChestIds = claimedChests,
                                completedLessonCount = completedLessons,
                                totalLessonCount = ExamTricksCatalog.lessons.size,
                                todayEpochDay = today,
                                offersReady = offersReady,
                                showStreakReward = offersReady && !showAppTour && loadedProfile?.onboardingCompleted == true,
                                onClaimFreya = appViewModel::claimFreya,
                                freyaProgress = freyaProgress,
                                onOpenSettings = openSettings,
                                onSelectDifficulty = appViewModel::selectDifficulty,
                                onSelectDuration = appViewModel::selectDuration,
                                onSelectOperation = appViewModel::selectOperation,
                                onStartSpeedDrill = {
                                    launchGame(
                                        mode = GameMode.SPEED_DRILL,
                                        difficulty = quickConfig.difficulty,
                                        durationSeconds = quickConfig.durationSeconds,
                                        operation = quickConfig.operation
                                    )
                                },
                                onStartSurvival = {
                                    launchGame(
                                        mode = GameMode.SURVIVAL,
                                        difficulty = quickConfig.difficulty,
                                        durationSeconds = 0,
                                        operation = OperationType.MIXED
                                    )
                                },
                                onStartDailyChallenge = {
                                    launchGame(
                                        mode = GameMode.DAILY_CHALLENGE,
                                        difficulty = Difficulty.MEDIUM,
                                        durationSeconds = 120,
                                        operation = OperationType.MIXED
                                    )
                                },
                                onStartSmartDrill = { targetOp ->
                                    launchGame(
                                        mode = GameMode.SPEED_DRILL,
                                        difficulty = quickConfig.difficulty,
                                        durationSeconds = 60,
                                        operation = targetOp
                                    )
                                },
                                onOpenExamDojo = { navController.navigate(ROUTE_EXAM_DOJO) { launchSingleTop = true } },
                                onOpenCustomLab = { navController.navigate(ROUTE_CUSTOM_LAB) { launchSingleTop = true } },
                                onOpenGamesTab = { navigateTab(ROUTE_GAMES) },
                                onOpenStudioTab = { navigateTab(ROUTE_VAULT) },
                                onOpenStore = openStore,
                                onOpenMemoryVault = { navController.navigate(ROUTE_MEMORY_VAULT) { launchSingleTop = true } },
                                onOpenMistakeNotebook = { navController.navigate(ROUTE_MISTAKE_NOTEBOOK) { launchSingleTop = true } },
                                onStartDailyWarmup = { navController.navigate(ROUTE_DAILY_WARMUP) { launchSingleTop = true } },
                                unlockedRewardIds = unlockedRewards,
                                masteredMemoryCount = masteredMemoryCount,
                                activeMistakeCount = activeMistakeCount,
                                onClaimDailyChest = appViewModel::claimDailyMilestoneChest,
                                onHighFiveMascot = appViewModel::highFiveMascot,
                                onClaimMission = appViewModel::claimMission
                            )
                        }

                        composable(ROUTE_MEMORY_VAULT) {
                            val memoryFacts by appViewModel.memoryFacts.collectAsStateWithLifecycle()
                            MemoryVaultScreen(
                                profile = profile,
                                memoryFacts = memoryFacts,
                                onRecordFactAttempt = appViewModel::recordMemoryFactAttempt,
                                onGrantBonus = appViewModel::grantTrainingBonus,
                                onBack = { leaveScreen() }
                            )
                        }

                        composable(ROUTE_MISTAKE_NOTEBOOK) {
                            val mistakes by appViewModel.mistakes.collectAsStateWithLifecycle()
                            MistakeNotebookScreen(
                                profile = profile,
                                mistakes = mistakes,
                                onRecordRedemption = appViewModel::recordMistakeRedemptionAttempt,
                                onDeleteMistake = appViewModel::deleteMistakeRecord,
                                onBack = { leaveScreen() }
                            )
                        }

                        composable(ROUTE_EXAM_ELIMINATION) {
                            ExamEliminationScreen(
                                onPractice = appViewModel::recordPracticeAttempt,
                                onGrantBonus = appViewModel::grantTrainingBonus,
                                onBack = { leaveScreen() }
                            )
                        }

                        composable(ROUTE_WORKING_MEMORY) {
                            WorkingMemoryScreen(
                                onPractice = appViewModel::recordPracticeAttempt,
                                profile = profile,
                                onGrantBonus = appViewModel::grantTrainingBonus,
                                onBack = { leaveScreen() }
                            )
                        }

                        composable(ROUTE_DAILY_WARMUP) {
                            val mistakes by appViewModel.mistakes.collectAsStateWithLifecycle()
                            val memoryFacts by appViewModel.memoryFacts.collectAsStateWithLifecycle()
                            DailyWarmupScreen(
                                onPractice = appViewModel::recordPracticeAttempt,
                                profile = profile,
                                memoryFacts = memoryFacts,
                                mistakes = mistakes,
                                onRecordMemoryFact = appViewModel::recordMemoryFactAttempt,
                                onRecordMistakeRedemption = { expr, ok ->
                                    appViewModel.recordMistakeRedemptionAttempt(expr, ok)
                                },
                                onCompleteWarmup = appViewModel::saveWarmup,
                                onBack = { leaveScreen() }
                            )
                        }

                        composable(ROUTE_EXAM_DOJO) {
                            ExamDojoScreen(
                                profile = profile,
                                onCompleteLesson = appViewModel::completeExamLesson,
                                onBack = { leaveScreen() }
                            )
                        }

                        composable(ROUTE_CUSTOM_LAB) {
                            CustomDrillLabScreen(
                                profile = profile,
                                onToggleSound = { appViewModel.toggleSound(!profile.soundEnabled) },
                                onToggleHaptics = { appViewModel.toggleHaptics(!profile.hapticsEnabled) },
                                onRecordSession = appViewModel::recordCustomDrill,
                                onBack = { leaveScreen() }
                            )
                        }

                        composable(ROUTE_QUESTS) {
                            QuestMapScreen(
                                questProgress = questProgress,
                                claimedChestIds = claimedChests,
                                equippedMascotId = profile.equippedMascotId,
                                equippedHatId = profile.equippedHatId,
                                equippedColorId = profile.equippedColorId,
                                equippedFxId = profile.equippedFxId,
                                onStartQuest = { node ->
                                    launchGame(
                                        mode = GameMode.QUEST,
                                        difficulty = node.difficulty,
                                        durationSeconds = node.durationSeconds,
                                        operation = node.operation,
                                        paramId = node.id
                                    )
                                },
                                onClaimChest = appViewModel::claimChapterChest,
                                onOpenSettings = openSettings,
                                recentQuestClearId = recentQuestClearId,
                                onConsumeRecentQuestClear = appViewModel::consumeRecentQuestClear
                            )
                        }

                        composable(ROUTE_GAMES) {
                            var explainRivals by remember(currentUser?.uid, isDeletingAccount) { mutableStateOf(false) }
                            val splitDuel: () -> Unit = {
                                explainRivals = false
                                navController.navigate(ROUTE_SPLIT_DUEL) { launchSingleTop = true }
                            }
                            val guest = currentUser == null
                            fun rivalsAuth(mode: AuthMode) {
                                explainRivals = false
                                navController.navigate("sub/auth?mode=RIVALS_${mode.name}") { launchSingleTop = true }
                            }
                            LaunchedEffect(guest, internetAvailable) {
                                if (!guest && internetAvailable) explainRivals = false
                            }
                            if (explainRivals && !isDeletingAccount && (guest || !internetAvailable)) {
                                com.example.rivals.RivalsAccessDialog(
                                    online = internetAvailable, guest = guest, mascot = profile.equippedMascotId,
                                    signUp = { rivalsAuth(AuthMode.SIGN_UP) },
                                    signIn = { rivalsAuth(AuthMode.LOGIN) },
                                    splitDuel = splitDuel, dismiss = { explainRivals = false }
                                )
                            }
                            GamesHubScreen(
                                rivalsEntry = when {
                                    isDeletingAccount -> com.example.rivals.RivalsEntry("Account unavailable")
                                    !internetAvailable -> com.example.rivals.RivalsEntry(
                                        if (guest) "Connect and sign in" else "Reconnect to play"
                                    ) { explainRivals = true }
                                    guest -> com.example.rivals.RivalsEntry("Sign in to play") { explainRivals = true }
                                    emailVerified == false -> com.example.rivals.RivalsEntry("Verify email to play") { rivalsAuth(AuthMode.LOGIN) }
                                    !accountReady || rivalsEntry == null -> com.example.rivals.RivalsEntry("Checking account…")
                                    else -> rivalsEntry
                                },
                                profile = profile,
                                modeRecords = modeRecords,
                                onOpenBotArena = { navController.navigate(ROUTE_BOT_ARENA) { launchSingleTop = true } },
                                onLaunchMathDrop = { diff -> navController.navigate("arcade/drop/${diff.name}") { launchSingleTop = true } },
                                onLaunchTrueFalse = { diff -> navController.navigate("arcade/tf/${diff.name}") { launchSingleTop = true } },
                                onLaunchTargetMatrix = { diff -> navController.navigate("arcade/matrix/${diff.name}") { launchSingleTop = true } },
                                onLaunchOperatorRush = { diff -> navController.navigate("arcade/operator/${diff.name}") { launchSingleTop = true } },
                                onLaunchTarget24 = { diff -> navController.navigate("arcade/target24/${diff.name}") { launchSingleTop = true } },
                                onLaunchSplitDuel = splitDuel,
                                onOpenExamElimination = { navController.navigate(ROUTE_EXAM_ELIMINATION) { launchSingleTop = true } },
                                onOpenWorkingMemory = { navController.navigate(ROUTE_WORKING_MEMORY) { launchSingleTop = true } },
                                onOpenStore = openStore,
                                onOpenSettings = openSettings
                            )
                        }

                        composable(ROUTE_SPLIT_DUEL) {
                            SplitDuelGameScreen(
                                onPractice = appViewModel::recordPracticeAttempt,
                                hapticsEnabled = profile.hapticsEnabled,
                                onMatchComplete = appViewModel::markSplitDuelPlayed,
                                onExit = { leaveScreen() }
                            )
                        }

                        composable(ROUTE_BOT_ARENA) {
                            val beatenBotNames by appViewModel.beatenBotNames.collectAsStateWithLifecycle()
                            BotArenaScreen(
                                profile = profile,
                                botRecord = modeRecords[GameMode.BOT_DUEL.name],
                                beatenBotNames = beatenBotNames,
                                todayEpochDay = today,
                                onChallengeBot = { bot ->
                                    launchGame(
                                        mode = GameMode.BOT_DUEL,
                                        difficulty = bot.difficulty,
                                        durationSeconds = bot.durationSeconds,
                                        operation = OperationType.MIXED,
                                        paramId = bot.id
                                    )
                                },
                                onBack = { leaveScreen() }
                            )
                        }

                        composable(
                            route = ROUTE_GAME_DROP,
                            arguments = listOf(navArgument("difficulty") { type = NavType.StringType })
                        ) { entry ->
                            val diff = Difficulty.entries.firstOrNull {
                                it.name == entry.arguments?.getString("difficulty")
                            } ?: Difficulty.EASY
                            MathDropGameScreen(
                                difficulty = diff,
                                highScore = bestScoreByMode[GameMode.ARCADE_DROP.name] ?: 0,
                                mascotId = profile.equippedMascotId,
                                hatId = profile.equippedHatId,
                                colorId = profile.equippedColorId,
                                fxId = profile.equippedFxId,
                                soundEnabled = profile.soundEnabled,
                                hapticsEnabled = profile.hapticsEnabled,
                                onToggleSound = { appViewModel.toggleSound(!profile.soundEnabled) },
                                onToggleHaptics = { appViewModel.toggleHaptics(!profile.hapticsEnabled) },
                                onRecordSession = appViewModel::recordArcadeSession,
                                onExit = { leaveScreen() }
                            )
                        }

                        composable(
                            route = ROUTE_GAME_TF,
                            arguments = listOf(navArgument("difficulty") { type = NavType.StringType })
                        ) { entry ->
                            val diff = Difficulty.entries.firstOrNull {
                                it.name == entry.arguments?.getString("difficulty")
                            } ?: Difficulty.EASY
                            TrueFalseBlitzScreen(
                                difficulty = diff,
                                highScore = bestScoreByMode[GameMode.ARCADE_TRUE_FALSE.name] ?: 0,
                                mascotId = profile.equippedMascotId,
                                hatId = profile.equippedHatId,
                                colorId = profile.equippedColorId,
                                fxId = profile.equippedFxId,
                                soundEnabled = profile.soundEnabled,
                                hapticsEnabled = profile.hapticsEnabled,
                                onToggleSound = { appViewModel.toggleSound(!profile.soundEnabled) },
                                onToggleHaptics = { appViewModel.toggleHaptics(!profile.hapticsEnabled) },
                                onRecordSession = appViewModel::recordArcadeSession,
                                onExit = { leaveScreen() }
                            )
                        }

                        composable(
                            route = ROUTE_GAME_MATRIX,
                            arguments = listOf(navArgument("difficulty") { type = NavType.StringType })
                        ) { entry ->
                            val diff = Difficulty.entries.firstOrNull {
                                it.name == entry.arguments?.getString("difficulty")
                            } ?: Difficulty.EASY
                            TargetMatrixScreen(
                                difficulty = diff,
                                highScore = bestScoreByMode[GameMode.ARCADE_MATRIX.name] ?: 0,
                                mascotId = profile.equippedMascotId,
                                hatId = profile.equippedHatId,
                                colorId = profile.equippedColorId,
                                fxId = profile.equippedFxId,
                                soundEnabled = profile.soundEnabled,
                                hapticsEnabled = profile.hapticsEnabled,
                                onToggleSound = { appViewModel.toggleSound(!profile.soundEnabled) },
                                onToggleHaptics = { appViewModel.toggleHaptics(!profile.hapticsEnabled) },
                                onRecordSession = appViewModel::recordArcadeSession,
                                onExit = { leaveScreen() }
                            )
                        }

                        composable(
                            route = ROUTE_GAME_OPERATOR,
                            arguments = listOf(navArgument("difficulty") { type = NavType.StringType })
                        ) { entry ->
                            val diff = Difficulty.entries.firstOrNull {
                                it.name == entry.arguments?.getString("difficulty")
                            } ?: Difficulty.EASY
                            OperatorRushScreen(
                                difficulty = diff,
                                highScore = bestScoreByMode[GameMode.ARCADE_OPERATOR.name] ?: 0,
                                mascotId = profile.equippedMascotId,
                                hatId = profile.equippedHatId,
                                colorId = profile.equippedColorId,
                                fxId = profile.equippedFxId,
                                soundEnabled = profile.soundEnabled,
                                hapticsEnabled = profile.hapticsEnabled,
                                onToggleSound = { appViewModel.toggleSound(!profile.soundEnabled) },
                                onToggleHaptics = { appViewModel.toggleHaptics(!profile.hapticsEnabled) },
                                onRecordSession = appViewModel::recordArcadeSession,
                                onExit = { leaveScreen() }
                            )
                        }

                        composable(
                            route = ROUTE_GAME_TARGET_24,
                            arguments = listOf(navArgument("difficulty") { type = NavType.StringType })
                        ) { entry ->
                            val diff = Difficulty.entries.firstOrNull {
                                it.name == entry.arguments?.getString("difficulty")
                            } ?: Difficulty.EASY
                            Target24GameScreen(
                                onPractice = appViewModel::recordPracticeAttempt,
                                initialDifficulty = diff,
                                profile = profile,
                                onGrantBonus = appViewModel::grantTrainingBonus,
                                onBack = { leaveScreen() }
                            )
                        }

                        composable(ROUTE_STATS) {
                            val mistakes by appViewModel.mistakes.collectAsStateWithLifecycle()
                            val memoryFacts by appViewModel.memoryFacts.collectAsStateWithLifecycle()
                            val heatmapActivity by appViewModel.heatmapActivity.collectAsStateWithLifecycle()
                            val operationStats by appViewModel.operationStats.collectAsStateWithLifecycle()
                            val weeklyXp by appViewModel.weeklyXp.collectAsStateWithLifecycle()
                            val beatenBotNames by appViewModel.beatenBotNames.collectAsStateWithLifecycle()
                            val practiceDays by appViewModel.practiceDays.collectAsStateWithLifecycle()
                            val recentSessions by appViewModel.recentSessions.collectAsStateWithLifecycle()
                            StatsScreen(
                                leagueShortcut = if (remoteFlags.potatoLeague && league != null) {
                                    { com.example.league.LeagueShortcut(league,openLeague) }
                                } else null,
                                checkAvailability = { remoteConfigManager.refreshFlags(manual = true) },
                                profile = profile,
                                recentSessions = recentSessions,
                                practiceDays = practiceDays,
                                modeRecords = modeRecords,
                                operationStats = operationStats,
                                heatmapActivity = heatmapActivity,
                                todayEpochDay = today,
                                questProgress = questProgress,
                                memoryFacts = memoryFacts,
                                mistakes = mistakes,
                                beatenBotNames = beatenBotNames,
                                onTrainOperation = { targetOp ->
                                    launchGame(
                                        mode = GameMode.SPEED_DRILL,
                                        difficulty = quickConfig.difficulty,
                                        durationSeconds = 60,
                                        operation = targetOp
                                    )
                                },
                                onOpenQuests = { navigateTab(ROUTE_QUESTS) },
                                onOpenMemoryVault = { navController.navigate(ROUTE_MEMORY_VAULT) { launchSingleTop = true } },
                                onOpenMistakeNotebook = { navController.navigate(ROUTE_MISTAKE_NOTEBOOK) { launchSingleTop = true } },
                                onOpenExamDojo = { navController.navigate(ROUTE_EXAM_DOJO) { launchSingleTop = true } },
                                onOpenStore = openStore,
                                onOpenAuth = openAuth,
                                currentUserUid = currentUser?.uid,
                                weeklyXp = weeklyXp,
                                weeklyLeaderboardEnabled = remoteFlags.weeklyLeaderboardEnabled,
                                leagueAccount = cloudViewModel,
                                emailVerified = emailVerified == true,
                                onStartRanked = {
                                    if (onlineFeatures && remoteConfigManager.activeFlags().weeklyLeaderboardEnabled && emailVerified == true && currentUser != null) {
                                        launchGame(GameMode.SPEED_DRILL, Difficulty.MEDIUM, 60, OperationType.MIXED, "weekly_ranked")
                                    }
                                },
                                onOpenSettings = openSettings
                            )
                        }

                        composable(ROUTE_VAULT) {
                            val canLaunchThemeGuide = profile.frostThemeTourEligible ||
                                unlockedRewards.contains(GameCatalog.FROST_QUEEN_MASCOT_ID)
                            VaultProfileScreen(
                                freyaProgress = freyaProgress,
                                onClaimFreya = appViewModel::claimFreya,
                                journalAccount = currentUser?.uid?.let { "account:$it" } ?: "guest",
                                profile = profile,
                                unlockedRewardIds = unlockedRewards,
                                todayEpochDay = today,
                                requestedCategory = requestedVaultCategory,
                                onConsumeRequestedCategory = appViewModel::consumeRequestedVaultCategory,
                                canLaunchThemeGuide = canLaunchThemeGuide,
                                onOpenThemeGuide = appViewModel::openFrostThemeTour,
                                onOpenAureliaBannerPreview = appViewModel::openAureliaPromoPreview,
                                onBuyOrEquipMascot = { spend(it.costCoins, owned = it.id in unlockedRewards) { appViewModel.buyOrEquipMascot(it) } },
                                onBuyOrEquipReward = { spend(if (it.costGems > 0) it.costGems else it.costCoins,
                                    it.costGems > 0, it.id in unlockedRewards) { appViewModel.buyOrEquipReward(it) } },
                                onBuyStreakFreeze = { spend(GameCatalog.STREAK_FREEZE_COST, owned = profile.streakFreezes >= GameCatalog.STREAK_FREEZE_MAX) { appViewModel.buyStreakFreeze() } },
                                onBuyPrestigeStar = { spend(GameCatalog.PRESTIGE_STAR_COST) { appViewModel.buyPrestigeStar() } },
                                onUpdateDisplayName = appViewModel::updateDisplayName,
                                onOpenStore = openStore,
                                onOpenSettings = openSettings
                            )
                        }

                        composable(ROUTE_STORE) {
                            LaunchedEffect(billingManager, remoteFlags.storeCurrencyPacksEnabled) {
                                if (remoteFlags.storeCurrencyPacksEnabled) billingManager.refreshStore()
                            }
                            var help by remember(currentUser?.uid) { mutableStateOf<HelpPage?>(null) }
                            val retryOrders: () -> Unit = {
                                if (onlineFeatures) {
                                    billingManager.requestRecovery()
                                    billingManager.start()
                                } else retryBackup()
                            }
                            LaunchedEffect(billingState.needsPaymentHelp, billingState.pendingProductIds) {
                                if (help == null && (billingState.needsPaymentHelp || billingState.pendingProductIds.isNotEmpty()))
                                    help = HelpPage.CHECK
                            }
                            val activeHelp = help
                            if (activeHelp != null) {
                                androidx.compose.runtime.key(currentUser?.uid) {
                                    PaymentHelp(activeHelp, billingState, currentUser != null, onlineFeatures,
                                        load = { checkNotNull(cloudViewModel).orderHistory() },
                                        retry = retryOrders, recover = billingManager::recoverReceipt,
                                        close = { help = null; billingManager.dismissPaymentHelp() })
                                }
                            } else StoreScreen(
                                currency = packFilter,
                                clearCurrency = { packFilter = null },
                                onOrders = { help = HelpPage.HISTORY },
                                onSupport = { help = HelpPage.REPORT },
                                profile = profile,
                                unlockedRewardIds = unlockedRewards,
                                todayEpochDay = today,
                                onBuyOrEquipMascot = { spend(it.costCoins, owned = it.id in unlockedRewards) { appViewModel.buyOrEquipMascot(it) } },
                                onBuyOrEquipReward = { spend(if (it.costGems > 0) it.costGems else it.costCoins,
                                    it.costGems > 0, it.id in unlockedRewards) { appViewModel.buyOrEquipReward(it) } },
                                onBuyStreakFreeze = { spend(GameCatalog.STREAK_FREEZE_COST, owned = profile.streakFreezes >= GameCatalog.STREAK_FREEZE_MAX) { appViewModel.buyStreakFreeze() } },
                                onBuyPrestigeStar = { spend(GameCatalog.PRESTIGE_STAR_COST) { appViewModel.buyPrestigeStar() } },
                                onOpenStudio = {
                                    navController.popBackStack()
                                    navigateTab(ROUTE_VAULT)
                                },
                                billingState = billingState,
                                remoteFlags = remoteFlags,
                                isSignedIn = currentUser != null,
                                onPurchasePack = { activity, productId ->
                                    if (onlineFeatures && remoteConfigManager.activeFlags().storeCurrencyPacksEnabled) {
                                        billingManager.launchPurchase(activity, productId) {
                                            checkoutEnabled && remoteConfigManager.activeFlags().storeCurrencyPacksEnabled &&
                                                navController.currentDestination?.route == ROUTE_STORE
                                        }
                                    }
                                },
                                checkoutPaused = !onlineFeatures,
                                onRetryBilling = retryOrders,
                                onRecoverReceipt = billingManager::recoverReceipt,
                                onDismissRefundNotice = billingManager::dismissRefundedNotice,
                                onBack = { leaveScreen() }
                            )
                        }

                        composable(ROUTE_SETTINGS) {
                            val manualBackup by (cloudViewModel?.manualBackup?.collectAsStateWithLifecycle()
                                ?: remember { mutableStateOf(false) })
                            SettingsScreen(
                                manualBackup = manualBackup,
                                profile = profile,
                                onSelectSurfaceTheme = appViewModel::selectSurfaceTheme,
                                onSelectAccentColor = appViewModel::selectAccentColor,
                                onToggleAutoSubmit = appViewModel::toggleAutoSubmit,
                                onToggleNumpadCalculatorLayout = appViewModel::toggleNumpadCalculatorLayout,
                                onToggleSound = appViewModel::toggleSound,
                                onUpdateSfxVolume = appViewModel::updateSfxVolume,
                                onToggleMascotVoices = appViewModel::toggleMascotVoices,
                                onSelectSoundPack = appViewModel::selectSoundPack,
                                onToggleHaptics = appViewModel::toggleHaptics,
                                onUpdateDailyGoalMinutes = appViewModel::updateDailyGoalMinutes,
                                onUpdateReminderSettings = appViewModel::updateReminderSettings,
                                onStartAppTour = {
                                    navController.popBackStack()
                                    appViewModel.startAppTour()
                                },
                                onReplayGuidedTour = {
                                    navController.popBackStack()
                                    appViewModel.replayGuidedTour()
                                },
                                onGiftInbox = openGifts,
                                onRewardHistory = { historyOpen = true },
                                giftCount = readyCount,
                                onDeveloperCode = { raw ->
                                    val code = GameCatalog.normalizeDeveloperCode(raw)
                                    if (code.startsWith("DEV-") || code == "TESTGEMS") {
                                        if (cloudViewModel == null || !cloudReady)
                                            appViewModel.showToast("Sign in and connect to redeem this developer code.")
                                        else cloudViewModel.redeemDeveloperCode(code)
                                    } else appViewModel.redeemCode(code)
                                },
                                onPublicCode = { cloudViewModel?.redeemPublicCode(it) },
                                redemptionReady = cloudViewModel != null && cloudReady && firstSaveChecked &&
                                    !syncPending && syncedRevision == profile.localRevision &&
                                    pendingConflict == null && pendingAccountSwitch == null &&
                                    overspendConflict.isEmpty() && emailVerified == true,
                                backupPending = pendingConflict != null || !cloudReady || syncPending || syncedRevision != profile.localRevision,
                                checkingBackup = deviceAccess == CloudAccess.Checking && internetAvailable,
                                accountActionRequired = deviceAccess.requiresAccountAction,
                                reviewSaves = pendingConflict != null,
                                currentUser = currentUser,
                                isSyncing = isCloudSyncing,
                                emailVerified = emailVerified,
                                onSyncNow = if (deviceAccess.requiresAccountAction) openAuth else retryBackup,
                                onOpenAuth = openAuth,
                                onOpenSignUp = openSignUp,
                                onOpenEmailVerification = openAuth,
                                onBack = { leaveScreen() }
                            )
                        }

                        composable(
                            route = ROUTE_AUTH,
                            arguments = listOf(
                                navArgument("mode") {
                                    type = NavType.StringType
                                    defaultValue = AuthMode.LOGIN.name
                                }
                            )
                        ) { entry ->
                            val initialMode = AuthMode.entries.firstOrNull {
                                it.name == entry.arguments?.getString("mode")?.removePrefix("RIVALS_")
                            } ?: AuthMode.LOGIN
                            val needsBackup = pendingConflict != null || !cloudReady || syncPending || syncedRevision != profile.localRevision
                            val lastSyncLabel = when {
                                isCloudSyncing -> "Syncing…"
                                backupNotice != null -> backupNotice
                                needsBackup -> "Saved here · Waiting for backup"
                                lastSyncSummary != null -> "All progress saved · " + java.text.DateFormat.getTimeInstance(
                                    java.text.DateFormat.SHORT).format(java.util.Date(requireNotNull(lastSyncSummary).syncedAtMillis))
                                else -> "All progress saved"
                            }
                            var hasSavedGuestProgress by remember(currentUser?.uid) { mutableStateOf<Boolean?>(null) }
                            var guestCheckFailed by remember(currentUser?.uid) { mutableStateOf(false) }
                            var guestCheckAttempt by remember { mutableStateOf(0) }
                            LaunchedEffect(currentUser?.uid, guestCheckAttempt) {
                                hasSavedGuestProgress = if (currentUser != null) {
                                    runCatching {
                                        com.example.data.local.NumSparkDatabase.hasSavedGuestProgress(context)
                                    }.onFailure {
                                        if (it is kotlinx.coroutines.CancellationException) throw it
                                        guestCheckFailed = true
                                    }.getOrNull()
                                } else {
                                    null
                                }
                            }
                            AuthScreen(
                                profile = profile,
                                onboarding = entry.arguments?.getString("mode") == "ONBOARDING",
                                returnToGame = entry.arguments?.getString("mode")?.startsWith("RIVALS_") == true,
                                currentUser = currentUser,
                                isSyncing = isCloudSyncing,
                                isSigningIn = isSigningIn || signInState != com.example.cloud.SignInAttempt.State.Idle,
                                waitingForProvider = signInState == com.example.cloud.SignInAttempt.State.Waiting,
                                stayingGuest = signInState == com.example.cloud.SignInAttempt.State.StayGuest,
                                stayGuest = {
                                    if (com.example.cloud.SignInAttempt.stayGuest()) {
                                        isSigningIn = false
                                        leaveScreen()
                                    }
                                },
                                isDeletingAccount = isDeletingAccount,
                                emailVerified = emailVerified,
                                authError = authError,
                                authNotice = authNotice ?: if (currentUser != null && failedEmailUid == currentUser.uid && emailVerified != true)
                                    "We couldn’t send the verification link. Tap Resend Email to try again." else null,
                                emailBusy = emailAction,
                                deletionCheck = { GuestDeletionCheck() },
                                lastSyncLabel = lastSyncLabel,
                                hasSavedGuestProgress = hasSavedGuestProgress,
                                onRetryGuestCheck = if (guestCheckFailed) ({
                                    guestCheckFailed = false
                                    guestCheckAttempt++
                                }) else null,
                                weeklyLeaderboardEnabled = remoteFlags.weeklyLeaderboardEnabled,
                                onGoogleSignIn = onGoogleSignIn@{
                                    if (isSigningIn || Firebase.auth.currentUser != null) return@onGoogleSignIn
                                    isSigningIn = true
                                    authError = null
                                    authNotice = null
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        scope = appScope,
                                        onAuthSuccess = {
                                            isSigningIn = false
                                            authError = null
                                            authNotice = null
                                        },
                                        onAuthError = { err ->
                                            isSigningIn = false
                                            authError = err
                                        },
                                        onAuthCancelled = {
                                            isSigningIn = false
                                            authNotice = "Sign-in cancelled. You’re still playing as Guest."
                                        }
                                    )
                                },
                                onEmailSignIn = onEmailSignIn@{ emailInput, passwordInput ->
                                    if (isSigningIn || Firebase.auth.currentUser != null) return@onEmailSignIn
                                    isSigningIn = true
                                    authError = null
                                    authNotice = null
                                    signInWithEmailAccount(
                                        email = emailInput,
                                        password = passwordInput,
                                        scope = appScope,
                                        onAuthSuccess = {
                                            isSigningIn = false
                                            authError = null
                                            authNotice = null
                                        },
                                        onAuthError = { err ->
                                            isSigningIn = false
                                            authError = err
                                        }
                                    )
                                },
                                onEmailSignUp = onEmailSignUp@{ emailInput, passwordInput ->
                                    if (isSigningIn || Firebase.auth.currentUser != null) return@onEmailSignUp
                                    isSigningIn = true
                                    authError = null
                                    authNotice = null
                                    createAccountWithEmail(
                                        email = emailInput,
                                        password = passwordInput,
                                        scope = appScope,
                                        onAuthSuccess = {
                                            isSigningIn = false
                                            authError = null
                                            authNotice = null
                                        },
                                        onAuthError = { err ->
                                            isSigningIn = false
                                            authError = err
                                        }
                                    )
                                },
                                onPasswordReset = reset@{ emailInput ->
                                    if (!startEmailAction(true)) return@reset
                                    authError = null
                                    authNotice = null
                                    sendEmailPasswordReset(
                                        email = emailInput,
                                        scope = appScope,
                                        onSuccess = { msg ->
                                            emailAction = false
                                            authNotice = msg
                                        },
                                        onError = { err ->
                                            emailAction = false
                                            authError = err
                                        }
                                    )
                                },
                                onResendVerificationEmail = resend@{
                                    if (!startEmailAction(true)) return@resend
                                    authError = null
                                    authNotice = null
                                    sendEmailVerificationLink(
                                        scope = appScope,
                                        onSuccess = { msg ->
                                            emailAction = false
                                            authNotice = msg
                                        },
                                        onError = { err ->
                                            emailAction = false
                                            authError = err
                                        }
                                    )
                                },
                                onRefreshEmailVerification = verify@{
                                    if (!startEmailAction(false)) return@verify
                                    authError = null
                                    authNotice = null
                                    refreshEmailVerificationStatus(
                                        scope = appScope,
                                        onResult = { verified ->
                                            emailAction = false
                                            cloudViewModel?.acceptEmailCheck(verified)
                                            if (verified) {
                                                authNotice = "Your email address is verified."
                                            } else {
                                                authNotice = "Email is not verified yet. Open the link in your inbox, then tap again."
                                            }
                                        },
                                        onError = { err ->
                                            emailAction = false
                                            authError = err
                                        }
                                    )
                                },
                                onClearAuthError = {
                                    authError = null
                                    authNotice = null
                                },
                                onSyncNow = retryBackup,
                                cloudReady = cloudReady,
                                reviewSaves = pendingConflict != null,
                                switchRequired = deviceAccess == CloudAccess.SwitchRequired,
                                backupPending = needsBackup,
                                hasPreviewRewards = com.example.BuildConfig.DEVELOPER_FEATURES &&
                                    unlockedRewards.any { GameCatalog.isDeveloperMascot(it) },
                                onSyncAndSignOut = {
                                    if (cloudReady) cloudViewModel?.syncNow(afterBackup = {
                                        if (currentUser != null && Firebase.auth.currentUser?.uid == currentUser.uid) {
                                            signOutGoogleAccount(credentialManager, appScope)
                                        }
                                    })
                                },
                                onSignOut = {
                                    signOutGoogleAccount(
                                        credentialManager = credentialManager,
                                        scope = appScope,
                                        onSignOutComplete = {
                                            appViewModel.showToast(
                                                "Signed out — switched to guest profile. Sign back in anytime to restore your save."
                                            )
                                        }
                                    )
                                },
                                onDeleteCloudAccount = { eraseLocal, replaceGuest ->
                                    if (cloudReady && pendingConflict == null) cloudViewModel?.deleteAccountAndCloudData(
                                        eraseLocalData = eraseLocal,
                                        overwriteExistingGuest = replaceGuest,
                                        onDeleted = { _ ->
                                            signOutGoogleAccount(
                                                credentialManager = credentialManager,
                                                scope = appScope,
                                                onSignOutComplete = {
                                                    android.widget.Toast.makeText(context.applicationContext,
                                                        "Deletion accepted. Cloud cleanup may continue in the background.",
                                                        android.widget.Toast.LENGTH_LONG).show()
                                                }
                                            )
                                        },
                                        onError = { err ->
                                            authError = err
                                        }
                                    )
                                },
                                onShowToast = appViewModel::showToast,
                                initialMode = initialMode,
                                onBack = { leaveScreen() }
                            )
                        }

                        composable(
                            route = ROUTE_PLAY_PATTERN,
                            arguments = listOf(
                                navArgument("mode") { type = NavType.StringType },
                                navArgument("difficulty") { type = NavType.StringType },
                                navArgument("duration") { type = NavType.IntType },
                                navArgument("operation") { type = NavType.StringType },
                                navArgument("paramId") { type = NavType.StringType }
                            )
                        ) { entry ->
                            val modeArg = entry.arguments?.getString("mode") ?: GameMode.SPEED_DRILL.name
                            val diffArg = entry.arguments?.getString("difficulty") ?: Difficulty.EASY.name
                            val durArg = entry.arguments?.getInt("duration") ?: 120
                            val opArg = entry.arguments?.getString("operation") ?: OperationType.MIXED.name
                            val paramArg = entry.arguments?.getString("paramId") ?: "none"

                            val mode = GameMode.entries.firstOrNull { it.name == modeArg } ?: GameMode.SPEED_DRILL
                            val diff = Difficulty.entries.firstOrNull { it.name == diffArg } ?: Difficulty.EASY
                            val op = OperationType.entries.firstOrNull { it.name == opArg } ?: OperationType.MIXED
                            val resolvedParam = paramArg.takeIf { it != "none" }

                            val leaderboardRepo = remember(context, repository.localDao,league) {
                                LeaderboardRepository(context.applicationContext,league = league)
                            }
                            val sessionVm: GameSessionViewModel = viewModel(
                                viewModelStoreOwner = entry,
                                factory = GameSessionViewModel.Factory(
                                    repository = repository,
                                    leaderboardRepository = if (remoteFlags.weeklyLeaderboardEnabled && resolvedParam == "weekly_ranked" && currentUser != null) {
                                        leaderboardRepo
                                    } else {
                                        null
                                    }
                                )
                            )

                            LaunchedEffect(entry.id) {
                                if (sessionVm.hasStarted) return@LaunchedEffect
                                val assistActive = mode == GameMode.QUEST && resolvedParam != null &&
                                    questProgress[resolvedParam]?.let { it.starsEarned == 0 && it.consecutiveFailures >= 3 } == true
                                sessionVm.startSession(
                                    mode = mode,
                                    difficulty = diff,
                                    durationSeconds = durArg,
                                    operation = op,
                                    autoSubmit = profile.autoSubmitEnabled,
                                    questNodeId = if (mode == GameMode.QUEST) resolvedParam else null,
                                    questAssistActive = assistActive,
                                    botId = if (mode == GameMode.BOT_DUEL) resolvedParam else null
                                )
                            }

                            GamePlayScreen(
                                leagueSummary = if (league != null) {
                                    { com.example.league.LeagueResult(league,openLeague) }
                                } else null,
                                viewModel = sessionVm,
                                highScore = bestScoreByMode[mode.name] ?: 0,
                                soundEnabled = profile.soundEnabled,
                                hapticsEnabled = profile.hapticsEnabled,
                                equippedMascotId = profile.equippedMascotId,
                                equippedHatId = profile.equippedHatId,
                                equippedColorId = profile.equippedColorId,
                                equippedFxId = profile.equippedFxId,
                                onToggleSound = { appViewModel.toggleSound(!profile.soundEnabled) },
                                onToggleHaptics = { appViewModel.toggleHaptics(!profile.hapticsEnabled) },
                                onExit = { leaveScreen() },
                                onPlayAgain = {
                                    val assistActive = mode == GameMode.QUEST && resolvedParam != null && (
                                        sessionVm.uiState.value.summary?.questAssistNextRun == true ||
                                            questProgress[resolvedParam]?.let { it.starsEarned == 0 && it.consecutiveFailures >= 3 } == true
                                        )
                                    sessionVm.startSession(
                                        mode = mode,
                                        difficulty = diff,
                                        durationSeconds = durArg,
                                        operation = op,
                                        autoSubmit = profile.autoSubmitEnabled,
                                        questNodeId = if (mode == GameMode.QUEST) resolvedParam else null,
                                        questAssistActive = assistActive,
                                        botId = if (mode == GameMode.BOT_DUEL) resolvedParam else null
                                    )
                                },
                                onNextQuestStage = { nextNode ->
                                    navController.navigate(
                                        "play/${GameMode.QUEST.name}/${nextNode.difficulty.name}/${nextNode.durationSeconds}/${nextNode.operation.name}/${nextNode.id}"
                                    ) {
                                        popUpTo(ROUTE_PLAY_PATTERN) { inclusive = true }
                                    }
                                },
                                personalBestQpm = if (mode == GameMode.SPEED_DRILL) {
                                    modeRecords[GameMode.SPEED_DRILL.name]?.bestQpm ?: profile.bestQpm
                                } else 0.0,
                                onOpenMistakeNotebook = {
                                    navController.navigate(ROUTE_MISTAKE_NOTEBOOK) {
                                        popUpTo(ROUTE_PLAY_PATTERN) { inclusive = true }
                                    }
                                },
                                onQuestCleared = appViewModel::notifyQuestCleared,
                                questProgress = questProgress
                            )
                        }
                    }
                }

                // Floating capsule navigation dock
                if (!isFullScreenRoute && !useRail) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        MaterialTheme.colorScheme.background.copy(alpha = 0.86f),
                                        MaterialTheme.colorScheme.background
                                    )
                                )
                            )
                            .navigationBarsPadding()
                            .padding(horizontal = 18.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        FloatingCapsuleDock(
                            currentRoute = currentRoute,
                            onSelectTab = ::navigateTab
                        )
                    }
                }

                // Floating Snackbar Host positioned cleanly above the dock
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(
                            bottom = if (!isFullScreenRoute && !useRail) 88.dp else 16.dp,
                            start = 16.dp,
                            end = 16.dp
                        )
                )
            }

            }

            // Full-Screen Modern Mascot-Guided Onboarding Tour (shown only after Room emits profile)
            val currentLoaded = loadedProfile
            val waitingForRestore = currentUser != null && currentLoaded?.onboardingCompleted == false &&
                !firstSaveChecked && pendingConflict == null
            if (deletionUnknown || waitingForRestore) {
                RestoreProgressDialog(deletionUnknown, internetAvailable, isCloudSyncing && !deletionUnknown,
                    retry = {
                        if (deletionUnknown) (context as? android.app.Activity)?.recreate()
                        else retryBackup()
                    },
                    guest = { signOutGoogleAccount(credentialManager, appScope) })
            } else if (currentLoaded != null && !currentLoaded.onboardingCompleted && !isCloudSyncing && pendingConflict == null) {
                OnboardingTourScreen(
                    profile = currentLoaded,
                    onComplete = { name, goal, difficulty, reminder, hour, minute, practiced ->
                        appViewModel.completeOnboarding(name, goal, difficulty, reminder, hour, minute, practiced)
                        if (currentUser == null && currentRoute != ROUTE_AUTH) {
                            navController.navigate("sub/auth?mode=ONBOARDING") { launchSingleTop = true }
                        }
                    }
                )
            }

            // Live 5-tab Mascot Walkthrough Overlay
            GuidedAppTourOverlay(
                visible = showAppTour && currentRoute != ROUTE_AUTH,
                profile = profile,
                onNavigateTab = ::navigateTab,
                onFinish = appViewModel::dismissAppTour
            )

            // Limited-Time Aurelia Launch Pop-Up Banner (Dec 15 8:00 AM – Jan 15, first 3 app opens)
            val (aureliaMonth, aureliaDay, aureliaHour) = GameCatalog.currentCalendarDateTime()
            val aureliaDaysLeft = GameCatalog.aureliaBannerDaysRemaining(aureliaMonth, aureliaDay, aureliaHour)
            val aureliaPromoVisible = showAureliaPromoPopup &&
                GameCatalog.isAureliaBannerOpenNow(aureliaMonth, aureliaDay, aureliaHour) &&
                (!GameCatalog.AURELIA_ENFORCE_SCHEDULE_DATES || !unlockedRewards.contains(GameCatalog.AURELIA_MASCOT_ID)) &&
                !showAppTour &&
                (loadedProfile?.onboardingCompleted == true) &&
                unlockEvent == null
            LimitedAureliaPromoDialog(
                visible = aureliaPromoVisible,
                daysLeft = aureliaDaysLeft,
                hapticsEnabled = profile.hapticsEnabled,
                onOpenStudio = {
                    appViewModel.dismissAureliaPromoPopup()
                    appViewModel.requestVaultCategory(RewardCategory.MASCOT)
                    navigateTab(ROUTE_VAULT)
                },
                onDismiss = appViewModel::dismissAureliaPromoPopup
            )



            val launchPrefs = remember { context.getSharedPreferences("limited_launches", 0) }
            val launchAccount = currentUser?.uid ?: "guest"
            val freyaId = GameCatalog.FROST_QUEEN_MASCOT_ID
            val canShowOffer = offersReady && !deletionUnknown &&
                (developerBuild || campaigns.fetched > 0L) &&
                currentRoute == ROUTE_HOME && internetAvailable &&
                !giftsOpen && !showAppTour && profile.onboardingCompleted && !showFrostThemeTour &&
                !aureliaPromoVisible && unlockEvent == null && pendingConflict == null &&
                pendingAccountSwitch == null && !isSigningIn && !isDeletingAccount && !requiresReauthForDelete &&
                heldCurrencyNotice == null && overspendConflict.isEmpty() &&
                (campaigns.update ?: remoteFlags.updatePrompt)?.targetCode?.let { it > com.example.BuildConfig.VERSION_CODE } != true
            val liveOffers = remember(campaigns, freyaProgress.earnedDay, freyaProgress.claimed) {
                buildList {
                    for (mascot in GameCatalog.mascots) {
                        val row = campaigns.rows[mascot.id] ?: continue
                        if (mascot.id != freyaId && campaigns.mode(mascot.id) == "live") {
                            add(LaunchOffer(mascot.id, row.start))
                        }
                    }
                    if (!freyaProgress.claimed && freyaProgress.earnedDay == null) add(LaunchOffer(freyaId, 0L))
                }
            }
            var activeOffer by remember(launchAccount, today) { mutableStateOf<LaunchOffer?>(null) }
            var decided by remember(launchAccount) { mutableStateOf(false) }
            LaunchedEffect(launchAccount, today, canShowOffer, isCloudSyncing, syncedRewards, liveOffers) {
                if (canShowOffer && !isCloudSyncing && !decided) {
                    activeOffer = nextOffer(launchPrefs, launchAccount, today, liveOffers, syncedRewards)
                    decided = true
                }
            }
            val offer = activeOffer?.takeIf { canShowOffer && it in liveOffers && it.id !in syncedRewards }
            val nextLaunch = offer?.let { GameCatalog.getMascotById(it.id) }
            if (offer != null && nextLaunch != null) {
                LaunchedEffect(launchAccount, offer, today) {
                    recordOfferShown(launchPrefs, launchAccount, offer, today)
                }
                val dismiss: () -> Unit = { activeOffer = null }
                com.example.ui.screens.LimitedLaunchDialog(nextLaunch, dawn = !palette.isDark,
                    preview = false, close = dismiss, openStudio = {
                        dismiss()
                        appViewModel.requestVaultCategory(RewardCategory.MASCOT)
                        navigateTab(ROUTE_VAULT)
                    })
            }
            if (currentRoute != null) {
                StartupUpdateDialog(
                    prompt = campaigns.update ?: remoteFlags.updatePrompt,
                    onHome = currentRoute == ROUTE_HOME,
                    unobstructed = nextLaunch == null && internetAvailable && profile.onboardingCompleted && !showAppTour &&
                        !aureliaPromoVisible && !showFrostThemeTour &&
                        unlockEvent == null && !isSigningIn && !isDeletingAccount && !requiresReauthForDelete &&
                        pendingConflict == null && pendingAccountSwitch == null &&
                        heldCurrencyNotice == null && overspendConflict.isEmpty(),
                    launchPending = updateLaunchPending,
                    consumeLaunch = consumeUpdateLaunch
                )
            }

            // Themes Guided Tour Overlay (prompts on update if skins/Freya owned, otherwise only after buying Freya)
            FrostThemeTourOverlay(
                visible = showFrostThemeTour &&
                    !showAppTour &&
                    !aureliaPromoVisible &&
                    (loadedProfile?.onboardingCompleted == true) &&
                    unlockEvent == null,
                profile = profile,
                onOpenThemesTab = {
                    appViewModel.requestVaultCategory(RewardCategory.THEME)
                    navigateTab(ROUTE_VAULT)
                },
                onApplyTheme = appViewModel::applyThemeById,
                onFinish = appViewModel::dismissFrostThemeTour
            )

            // Full-Screen Celebratory Unlock Showcase Overlay (Sunburst + Confetti + Fanfare)
            UnlockCelebrationOverlay(
                event = unlockEvent,
                hapticsEnabled = profile.hapticsEnabled,
                onDismiss = appViewModel::dismissUnlockEvent
            )

            // Cloud & Local Progress Merge Conflict Dialog
            val activeConflict = pendingConflict
            if (activeConflict != null && !reviewDeferred && cloudReady && !isFullScreenRoute) {
                CloudBackupConflictDialog(
                    conflict = activeConflict,
                    resolvingStrategy = resolvingConflictStrategy,
                    onLater = { deferUntil(activeConflict.cloudBackup.syncVersion) },
                    errorMessage = conflictResolveError,
                    onSignOut = { signOutGoogleAccount(credentialManager, appScope) },
                    onResolve = { strategy -> if (!isCloudSyncing) cloudViewModel?.resolveConflict(strategy) }
                )
            }

            // Account Isolation Switch Confirmation Dialog
            if (pendingAccountSwitch != null) {
                AlertDialog(
                    onDismissRequest = {},
                    modifier = Modifier.testTag("dialog_account_switch"),
                    title = {
                        Text(
                            text = "Switch Cloud Account?",
                            fontFamily = BricolageFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        )
                    },
                    text = {
                        Text(
                            text = "This save belongs to another account. Sign out and sign in again to reopen the right save."
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                signOutGoogleAccount(
                                    credentialManager = credentialManager,
                                    scope = appScope,
                                    onSignOutComplete = {
                                        appViewModel.showToast("Signed out — previous account kept on device")
                                    }
                                )
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("dialog_cancel_account_switch")
                        ) {
                            Text("Sign Out")
                        }
                    }
                )
            }

            // Routine reward updates never block play. Keep refund obligations explicit.
            val activeHeldNotice = heldCurrencyNotice
            if (activeHeldNotice != null && !historyOpen && !isFullScreenRoute && overspendConflict.isEmpty() && pendingConflict == null && pendingAccountSwitch == null) {
                val refund = activeHeldNotice.refundDebtCoins > 0 || activeHeldNotice.refundDebtGems > 0
                val otherCoins = (activeHeldNotice.heldCoins - activeHeldNotice.refundDebtCoins).coerceAtLeast(0)
                val otherGems = (activeHeldNotice.heldGems - activeHeldNotice.refundDebtGems).coerceAtLeast(0)
                if (!refund) {
                    LaunchedEffect(activeHeldNotice) {
                        val amount = listOfNotNull(
                            if (otherCoins > 0) "$otherCoins coins" else null,
                            if (otherGems > 0) "$otherGems gems" else null
                        ).joinToString(" · ")
                        snackbarHostState.showSnackbar(
                            message = "Balance update · $amount outside your balance. " +
                                com.example.cloud.rewardExplanation(activeHeldNotice.reason),
                            withDismissAction = true,
                            duration = androidx.compose.material3.SnackbarDuration.Long
                        )
                        cloudViewModel?.dismissHeldCurrencyNotice()
                    }
                } else AlertDialog(
                    onDismissRequest = { cloudViewModel?.dismissHeldCurrencyNotice() },
                    modifier = Modifier.testTag("dialog_held_currency"),
                    title = {
                        Text(
                            text = "Google Play refund",
                            fontFamily = BricolageFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (refund) {
                                Text("You spent some currency before the refund. Rewards in that currency first cover the difference.")
                                Text("Left to cover: ${activeHeldNotice.refundDebtCoins} coins · ${activeHeldNotice.refundDebtGems} gems",
                                    fontWeight = FontWeight.Bold)
                                Text("Keep practicing and sync your rewards. You don’t need to buy anything.")
                            }
                            if (otherCoins > 0 || otherGems > 0) {
                                Text("$otherCoins coins · $otherGems gems excluded from your balance", fontWeight = FontWeight.Bold)
                                Text(com.example.cloud.rewardExplanation(activeHeldNotice.reason))
                                Text("You can keep practicing. If this looks wrong, contact support@potatomath.net.")
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = { cloudViewModel?.dismissHeldCurrencyNotice() },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("dialog_dismiss_held_currency")
                        ) {
                            Text("Got It", fontWeight = FontWeight.Bold)
                        }
                    }
                )
            }

            // Two-Device Overspend Conflict Resolution Dialog
            if (cloudReady && !isFullScreenRoute && overspendConflict.isNotEmpty() && pendingConflict == null && pendingAccountSwitch == null) {
                var selectedRevertIds by remember(overspendConflict) {
                    mutableStateOf(emptySet<String>())
                }
                AlertDialog(
                    onDismissRequest = {},
                    modifier = Modifier.testTag("dialog_overspend_conflict"),
                    title = {
                        Text(
                            text = "Review recent spending",
                            fontFamily = BricolageFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        )
                    },
                    text = {
                        Column(
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Your recent spending went over your balance. Choose which unlocks to return. This restores in-game currency only."
                            )
                            overspendConflict.forEach { spendItem ->
                                val isChecked = spendItem.eventId in selectedRevertIds
                                val costParts = buildList {
                                    if (spendItem.coinsDelta > 0) add("${spendItem.coinsDelta} Coins")
                                    if (spendItem.gemsDelta > 0) add("${spendItem.gemsDelta} Gems")
                                }.joinToString(" · ")
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            selectedRevertIds = if (isChecked) {
                                                selectedRevertIds - spendItem.eventId
                                            } else {
                                                selectedRevertIds + spendItem.eventId
                                            }
                                        }
                                        .padding(vertical = 4.dp, horizontal = 4.dp)
                                        .testTag("overspend_item_${spendItem.eventId}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked ->
                                            selectedRevertIds = if (checked) {
                                                selectedRevertIds + spendItem.eventId
                                            } else {
                                                selectedRevertIds - spendItem.eventId
                                            }
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = spendItem.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (costParts.isNotEmpty()) {
                                            Text(
                                                text = "Returns $costParts",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = { cloudViewModel?.resolveOverspend(selectedRevertIds.toList()) },
                            enabled = selectedRevertIds.isNotEmpty() && !isCloudSyncing,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("dialog_confirm_overspend_revert")
                        ) {
                            Text("Return Selected", fontWeight = FontWeight.Bold)
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                signOutGoogleAccount(
                                    credentialManager = credentialManager,
                                    scope = appScope,
                                    onSignOutComplete = {
                                        appViewModel.showToast("Signed out")
                                    }
                                )
                            },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("dialog_overspend_sign_out")
                        ) {
                            Text("Sign Out")
                        }
                    }
                )
            }

            // Recent Authentication Required Before Account Deletion Dialog
            val activeUserForReauth = currentUser
            if (requiresReauthForDelete && activeUserForReauth != null) {
                val usesPasswordAuth = activeUserForReauth.providerData.any { it.providerId == "password" }
                var reauthPassword by remember { mutableStateOf("") }
                var reauthError by remember { mutableStateOf<String?>(null) }
                var isReauthenticating by remember { mutableStateOf(false) }

                val retryCloudDeletion = {
                    cloudViewModel?.retryDeleteAccountAfterReauth(
                        onDeleted = { _ ->
                            isReauthenticating = false
                            signOutGoogleAccount(
                                credentialManager = credentialManager,
                                scope = appScope,
                                onSignOutComplete = {
                                    android.widget.Toast.makeText(context.applicationContext,
                                        "Deletion accepted. Cloud cleanup may continue in the background.",
                                        android.widget.Toast.LENGTH_LONG).show()
                                }
                            )
                        },
                        onError = { err ->
                            isReauthenticating = false
                            reauthError = err
                            authError = err
                            appViewModel.showToast(err)
                        }
                    )
                }

                AlertDialog(
                    onDismissRequest = {
                        if (!isReauthenticating) {
                            cloudViewModel?.dismissReauthForDelete()
                        }
                    },
                    modifier = Modifier.testTag("dialog_reauth_delete"),
                    title = {
                        Text(
                            text = "Confirm Identity to Delete",
                            fontFamily = BricolageFontFamily,
                            fontWeight = FontWeight.ExtraBold
                        )
                    },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = if (usesPasswordAuth) {
                                    "For your security, re-enter your password for ${activeUserForReauth.email ?: "your account"} before permanently deleting your cloud data."
                                } else {
                                    "For your security, verify your Google sign-in once more before permanently deleting your cloud data."
                                }
                            )
                            if (usesPasswordAuth) {
                                OutlinedTextField(
                                    value = reauthPassword,
                                    onValueChange = {
                                        reauthPassword = it
                                        reauthError = null
                                    },
                                    enabled = !isReauthenticating,
                                    singleLine = true,
                                    label = { Text("Password") },
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        autoCorrectEnabled = false
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("dialog_reauth_password_input")
                                )
                            }
                            if (reauthError != null) {
                                Text(
                                    text = reauthError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                isReauthenticating = true
                                reauthError = null
                                if (usesPasswordAuth) {
                                    reauthenticateWithEmailPassword(
                                        password = reauthPassword,
                                        scope = appScope,
                                        onSuccess = { retryCloudDeletion() },
                                        onError = { err ->
                                            isReauthenticating = false
                                            reauthError = err
                                        }
                                    )
                                } else {
                                    reauthenticateWithGoogle(
                                        context = context,
                                        credentialManager = credentialManager,
                                        scope = appScope,
                                        onSuccess = { retryCloudDeletion() },
                                        onError = { err ->
                                            isReauthenticating = false
                                            reauthError = err
                                        },
                                        onCancelled = {
                                            isReauthenticating = false
                                        }
                                    )
                                }
                            },
                            enabled = !isReauthenticating && (!usesPasswordAuth || reauthPassword.isNotEmpty()),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("dialog_confirm_reauth_delete")
                        ) {
                            Text(
                                text = when {
                                    isReauthenticating -> "Verifying…"
                                    usesPasswordAuth -> "Verify & Delete"
                                    else -> "Verify with Google & Delete"
                                },
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = { cloudViewModel?.dismissReauthForDelete() },
                            enabled = !isReauthenticating,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Text("Cancel")
                        }
                    }
                )
            }
        }
        }
    }
}

@Composable
internal fun FloatingCapsuleDock(
    currentRoute: String?,
    onSelectTab: (String) -> Unit
) {
    val palette = LocalNumSparkPalette.current
    val dockBorder = when {
        palette.atmosphere == AppThemeAtmosphere.CINDERELLA_GLASS_SLIPPER -> remember(palette.heroRimTop, palette.glassRimBottom) {
            BorderStroke(
                width = 1.1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        Color.White,
                        Color(0xFFFDE68A).copy(alpha = 0.42f),
                        Color(0xFF93C5FD).copy(alpha = 0.50f)
                    )
                )
            )
        }
        palette.isSpatialGlass -> remember(palette.glassRimTop, palette.glassRimBottom) {
            BorderStroke(
                width = 1.05.dp,
                brush = Brush.linearGradient(
                    listOf(
                        if (palette.glassRimTop != Color.Unspecified) palette.glassRimTop else Color.White,
                        if (palette.glassRimBottom != Color.Unspecified) palette.glassRimBottom else Color(0xFF7DD3FC).copy(alpha = 0.45f)
                    )
                )
            )
        }
        palette.atmosphere == AppThemeAtmosphere.FREYA_BOREALIS_NIGHT ->
            BorderStroke(1.dp, Color(0xFF67E8F9).copy(alpha = 0.34f))
        palette.atmosphere == AppThemeAtmosphere.CINDERELLA_MIDNIGHT_BALL ->
            remember {
                BorderStroke(
                    width = 1.1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color(0xFFFDE68A).copy(alpha = 0.46f),
                            Color(0xFF60A5FA).copy(alpha = 0.28f)
                        )
                    )
                )
            }
        palette.atmosphere == AppThemeAtmosphere.AURELIA_LANTERN_NIGHT ||
            palette.atmosphere == AppThemeAtmosphere.AURELIA_SUNDROP_BLOOM ->
            BorderStroke(1.dp, Color(0xFFFBBF24).copy(alpha = 0.28f))
        palette.atmosphere == AppThemeAtmosphere.WUKONG_HEAVEN_HAVOC ->
            remember {
                BorderStroke(
                    width = 1.15.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color(0xFFF59E0B).copy(alpha = 0.55f),
                            Color(0xFFDC2626).copy(alpha = 0.36f)
                        )
                    )
                )
            }
        palette.atmosphere == AppThemeAtmosphere.WUKONG_HUAGUOSHAN ->
            BorderStroke(1.05.dp, Color(0xFF5EEAD4).copy(alpha = 0.36f))
        else -> BorderStroke(1.dp, Color.White.copy(alpha = 0.13f))
    }
    val activePillBg = if (palette.dockActiveBg != Color.Unspecified) palette.dockActiveBg else palette.heroAccent
    val activePillInk = if (palette.dockActiveInk != Color.Unspecified) palette.dockActiveInk else palette.onHeroAccent
    val inactiveIconInk = if (palette.dockInactiveInk != Color.Unspecified) palette.dockInactiveInk else palette.heroMutedInk

    Surface(
        shape = RoundedCornerShape(34.dp),
        color = palette.dockSurface,
        border = dockBorder,
        shadowElevation = if (palette.isSpatialGlass) 6.dp else 14.dp,
        modifier = Modifier
            .widthIn(max = 430.dp)
            .fillMaxWidth()
    ) {
        BoxWithConstraints {
            val showLabel = maxWidth >= 332.dp && LocalDensity.current.fontScale <= 1.2f
            Row(
                modifier = Modifier
                    .selectableGroup()
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 7.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                primaryTabs.forEach { tab ->
                    val selected = currentRoute == tab.route
                    val pillBg by animateColorAsState(
                        targetValue = if (selected) activePillBg else Color.Transparent,
                        animationSpec = tween(220),
                        label = "dock_pill_bg"
                    )
                    val iconTint by animateColorAsState(
                        targetValue = if (selected) activePillInk else inactiveIconInk,
                        animationSpec = tween(220),
                        label = "dock_icon_tint"
                    )
                    val interactionSource = remember { MutableInteractionSource() }

                    Row(
                        modifier = Modifier
                            .weight(if (selected && showLabel) 2.3f else 1f)
                            .defaultMinSize(minHeight = 48.dp)
                            .clip(RoundedCornerShape(50))
                            .background(pillBg)
                            .selectable(
                                selected = selected,
                                role = Role.Tab,
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = { onSelectTab(tab.route) }
                            )
                            .padding(
                                horizontal = 4.dp,
                                vertical = 10.dp
                            )
                            .testTag("nav_${tab.route}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.label,
                            tint = iconTint,
                            modifier = Modifier.size(22.dp)
                        )
                        if (selected && showLabel) {
                            Row(
                                modifier = Modifier.clearAndSetSemantics {},
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = tab.label,
                                    color = activePillInk,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    ),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

