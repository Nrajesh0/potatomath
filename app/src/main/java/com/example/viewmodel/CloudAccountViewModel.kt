package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cloud.GiftInbox
import com.example.cloud.InboxGift
import com.example.cloud.AccountRequests
import com.example.cloud.acknowledgement
import com.example.cloud.CloudConflictSnapshot
import com.example.cloud.CloudRestoreStrategy
import com.example.cloud.CloudSyncRepository
import com.example.cloud.CloudSyncSummary
import com.example.cloud.CloudUiState
import com.example.cloud.ConflictingSpendItem
import com.example.cloud.HeldCurrencyNotice
import com.example.cloud.LeaderboardRepository
import com.example.cloud.PlayReconcileSummary
import com.example.cloud.ReauthRequiredForDeleteException
import com.example.cloud.LeagueStandings
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

internal fun quietInitialSync(announceSuccess: Boolean = false): Boolean = !announceSuccess

class CloudAccountViewModel(
    private val syncRepository: CloudSyncRepository,
    private val leaderboardRepository: LeaderboardRepository,
    val currentUserId: String
) : ViewModel() {
    internal suspend fun orderHistory() = syncRepository.orderHistory()


    private val _firstSaveChecked = MutableStateFlow(false)
    val firstSaveChecked = _firstSaveChecked.asStateFlow()
    private val _deletionUnknown = MutableStateFlow(false)
    val deletionUnknown = _deletionUnknown.asStateFlow()

    // The account lock also covers quiet inbox checks and automatic backups.
    private val _manualBackup = MutableStateFlow(false)
    val manualBackup = _manualBackup.asStateFlow()
    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _isDeletingAccount = MutableStateFlow(false)
    val isDeletingAccount: StateFlow<Boolean> = _isDeletingAccount.asStateFlow()

    private val _lastSyncSummary = MutableStateFlow<CloudSyncSummary?>(null)
    val lastSyncSummary: StateFlow<CloudSyncSummary?> = _lastSyncSummary.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    private val _pendingAccountSwitch = MutableStateFlow<String?>(null)
    val pendingAccountSwitch: StateFlow<String?> = _pendingAccountSwitch.asStateFlow()

    private val _pendingConflict = MutableStateFlow<CloudConflictSnapshot?>(null)
    val pendingConflict: StateFlow<CloudConflictSnapshot?> = _pendingConflict.asStateFlow()

    private val _resolvingConflictStrategy = MutableStateFlow<CloudRestoreStrategy?>(null)
    val resolvingConflictStrategy: StateFlow<CloudRestoreStrategy?> = _resolvingConflictStrategy.asStateFlow()

    private val _conflictResolveError = MutableStateFlow<String?>(null)
    val conflictResolveError: StateFlow<String?> = _conflictResolveError.asStateFlow()

    private val _heldCurrencyNotice = MutableStateFlow<HeldCurrencyNotice?>(null)
    val heldCurrencyNotice: StateFlow<HeldCurrencyNotice?> = _heldCurrencyNotice.asStateFlow()

    private val _overspendConflict = MutableStateFlow<List<ConflictingSpendItem>>(emptyList())
    val overspendConflict: StateFlow<List<ConflictingSpendItem>> = _overspendConflict.asStateFlow()

    private val _requiresReauthForDelete = MutableStateFlow(false)
    val requiresReauthForDelete: StateFlow<Boolean> = _requiresReauthForDelete.asStateFlow()

    private val _emailVerified = MutableStateFlow<Boolean?>(
        Firebase.auth.currentUser?.let { u ->
            if (u.providerData.any { it.providerId == "password" }) u.isEmailVerified else true
        }
    )
    val emailVerified: StateFlow<Boolean?> = _emailVerified.asStateFlow()

    private val _retryNeeded = MutableStateFlow(false)
    val retryNeeded = _retryNeeded.asStateFlow()
    private val _syncedRevision = MutableStateFlow<Long?>(null)
    val syncedRevision = _syncedRevision.asStateFlow()
    private val recovery = BackupRecovery()
    private var rateLimitedUntil = 0L
    private fun now() = android.os.SystemClock.elapsedRealtime()
    internal fun retryDelayMillis() = maxOf(recovery.waitMillis(now()), rateLimitedUntil - now())

    private val signals = com.example.SaveSignals()

    private fun backupFailed(error: Throwable?, manual: Boolean) {
        signals.failed(error)
        if (generateSequence(error) { it.cause }.any {
                (it is com.example.cloud.WorkerApiException && it.code == "resource-exhausted") ||
                    (it is FirebaseFirestoreException && it.code == FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED)
            }) rateLimitedUntil = now() + 60000L
        if (manual) _syncMessage.value = backupError(error)
        _retryNeeded.value = true
        _syncedRevision.value = null
        recovery.failed(now())
    }

    private var initialCheckDone = false
    private var activeSyncJob: Job? = null
    private var lastEmailReloadAtMs = 0L

    fun standings(division: String?) =
        leaderboardRepository.standings(division)
            .map<LeagueStandings, CloudUiState<LeagueStandings>> { entries ->
                CloudUiState.Success(entries)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(
                    CloudUiState.Error(
                        "Unable to load standings. Check your connection and retry."
                    )
                )
            }

    fun acceptEmailCheck(verified: Boolean) {
        if (Firebase.auth.currentUser?.uid == currentUserId) {
            _emailVerified.value = verified
            lastEmailReloadAtMs = now()
        }
    }

    fun refreshEmailVerification(force: Boolean = false) {
        val user = Firebase.auth.currentUser ?: return
        val usesPassword = user.providerData.any { it.providerId == "password" }
        if (!usesPassword) {
            _emailVerified.value = true
            return
        }
        // Once verified, email verification cannot revert — skip network reload on every resume.
        if (!force && user.isEmailVerified && _emailVerified.value == true) {
            return
        }
        val nowMs = System.nanoTime() / 1_000_000L
        if (!force && lastEmailReloadAtMs > 0L && (nowMs - lastEmailReloadAtMs) < 15_000L) {
            return
        }
        lastEmailReloadAtMs = nowMs
        viewModelScope.launch {
            try {
                user.reload().await()
                if (Firebase.auth.currentUser?.uid != currentUserId) return@launch
                if (user.isEmailVerified && _emailVerified.value != true) user.getIdToken(true).await()
                acceptEmailCheck(user.isEmailVerified)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Keep the last confirmed state if token refresh failed.
            }
        }
    }

    private fun launchSync(manual: Boolean = false, block: suspend () -> Unit) {
        if (_isDeletingAccount.value || _isSyncing.value) return
        _isSyncing.value = true
        _manualBackup.value = manual
        activeSyncJob = viewModelScope.launch {
            try {
                AccountRequests.serial {
                    if (Firebase.auth.currentUser?.uid == currentUserId && !_isDeletingAccount.value) block()
                }
            } finally {
                _resolvingConflictStrategy.value = null
                _manualBackup.value = false
                if (!_isDeletingAccount.value) _isSyncing.value = false
            }
        }
    }

    fun runInitialSignInSyncCheck() {
        if (initialCheckDone || _retryNeeded.value || _pendingConflict.value != null || _isDeletingAccount.value) return
        launchSync {
            val previousOwner = syncRepository.getLocalOwnerMismatchUid(currentUserId)
            if (previousOwner != null) {
                _pendingAccountSwitch.value = previousOwner
                return@launchSync
            }
            proceedWithInitialCloudCheck()
        }
    }

    private suspend fun proceedWithInitialCloudCheck(announceSuccess: Boolean = false) {
        if (_isDeletingAccount.value) {
            return
        }
        val conflictResult = syncRepository.inspectSignIn()
        if (conflictResult.isFailure) {
            backupFailed(conflictResult.exceptionOrNull(), manual = announceSuccess)
            return
        }
        val inspection = conflictResult.getOrThrow()
        if (inspection.version == 0L) _firstSaveChecked.value = true
        val conflict = inspection.conflict
        if (conflict != null) {
            signals.reviewNeeded()
            _pendingConflict.value = conflict
            return
        }

        val res = if (inspection.version > 0L) {
            syncRepository.syncWithStrategy(CloudRestoreStrategy.MERGE_BOTH, inspection.version)
        } else {
            val first = syncRepository.pushBackupToCloud(expectedCloudVersion = 0L)
            if (first.isSuccess && com.example.BuildConfig.DEVELOPER_FEATURES) {
                // The Worker can verify an account only after its first saved profile exists.
                syncRepository.syncWithStrategy(CloudRestoreStrategy.MERGE_BOTH)
            } else first
        }
        initialCheckDone = res.isSuccess
        if (res.isSuccess) _firstSaveChecked.value = true
        // Persistent backup status handles background failures without a startup toast.
        handleSyncResult(res, silent = quietInitialSync(announceSuccess))
    }

    private fun waitForRateLimit(): Boolean {
        if (now() >= rateLimitedUntil) return false
        _syncMessage.value = "Cloud backup is busy. Please try again in a minute."
        return true
    }

    fun reviewSaves(onReady: () -> Unit) {
        if (_pendingConflict.value == null || waitForRateLimit()) return
        launchSync {
            val refreshed = syncRepository.inspectSignIn()
            if (refreshed.isFailure) {
                backupFailed(refreshed.exceptionOrNull(), manual = true)
                return@launchSync
            }
            _conflictResolveError.value = null
            _pendingConflict.value = refreshed.getOrThrow().conflict
            if (_pendingConflict.value == null) proceedWithInitialCloudCheck(announceSuccess = true)
            onReady()
        }
    }

    fun resolveConflict(strategy: CloudRestoreStrategy) {
        val choice = _pendingConflict.value ?: return
        if (waitForRateLimit()) return
        if (_isDeletingAccount.value || _resolvingConflictStrategy.value != null) return
        launchSync {
            _resolvingConflictStrategy.value = strategy
            _conflictResolveError.value = null
            val res = syncRepository.syncWithStrategy(strategy, choice.cloudBackup.syncVersion, choice.localProfile)
            if (generateSequence(res.exceptionOrNull()) { it.cause }.any { it is com.example.cloud.CloudSyncVersionConflictException }) {
                _resolvingConflictStrategy.value = null
                _pendingConflict.value = null
                initialCheckDone = false
                proceedWithInitialCloudCheck(announceSuccess = true)
                return@launchSync
            }
            if (res.isSuccess) {
                _pendingConflict.value = null
                _conflictResolveError.value = null
                initialCheckDone = true
                _firstSaveChecked.value = true
            } else {
                if (res.exceptionOrNull() !is CancellationException) {
                    com.example.Reliability.report(com.example.ReliabilityIssue.RESTORE_FAILED)
                }
                _conflictResolveError.value = backupError(res.exceptionOrNull())
            }
            _resolvingConflictStrategy.value = null
            handleSyncResult(res, silent = res.isFailure, explicitPrefix = when (strategy) {
                CloudRestoreStrategy.MERGE_BOTH -> "Merged device & cloud progress"
                CloudRestoreStrategy.USE_CLOUD -> "Restored cloud backup"
                CloudRestoreStrategy.OVERWRITE_CLOUD_WITH_LOCAL -> "Uploaded device progress to cloud"
            })
        }
    }

    fun syncNow(silent: Boolean = false, automatic: Boolean = false, afterBackup: (() -> Unit)? = null) {
        if (_isSyncing.value || _isDeletingAccount.value) return
        if (now() < rateLimitedUntil) {
            if (!silent) _syncMessage.value = "Cloud backup is busy. Please try again in a minute."
            return
        }
        if (_pendingAccountSwitch.value != null || _pendingConflict.value != null || _overspendConflict.value.isNotEmpty()) {
            return
        }
        launchSync(manual = !silent) {
            val mismatch = syncRepository.getLocalOwnerMismatchUid(currentUserId)
            if (mismatch != null) {
                _pendingAccountSwitch.value = mismatch
                return@launchSync
            }
            if (automatic) {
                if (retryDelayMillis() > 0L) return@launchSync
                if (initialCheckDone && !_retryNeeded.value && rewardDue.value !in 1L..System.currentTimeMillis() &&
                    recovery.justSynced(now(), syncRepository.backupIsCurrent())) return@launchSync
            }
            if (!initialCheckDone) {
                proceedWithInitialCloudCheck(announceSuccess = !silent && afterBackup == null)
            } else {
                val res = syncRepository.pushIncrementalBackupIfInSync(forceRefresh = !silent || rewardDue.value in 1L..System.currentTimeMillis())
                if (generateSequence(res.exceptionOrNull()) { it.cause }.any { it is com.example.cloud.CloudSyncVersionConflictException }) {
                    initialCheckDone = false
                    proceedWithInitialCloudCheck(announceSuccess = !silent && afterBackup == null)
                } else {
                    handleSyncResult(res, silent = silent || (afterBackup != null && res.isSuccess))
                }
            }
            if (afterBackup != null && _pendingConflict.value == null && _overspendConflict.value.isEmpty() &&
                Firebase.auth.currentUser?.uid == currentUserId && !_isDeletingAccount.value) {
                if (initialCheckDone && !_retryNeeded.value && syncRepository.backupIsCurrent()) {
                    afterBackup()
                } else {
                    if (!_retryNeeded.value) recovery.failed(now())
                    _retryNeeded.value = true
                    _syncMessage.value = "Still signed in. Some changes haven’t synced. Try again or choose Sign out anyway."
                }
            }
        }
    }

    internal val rewardDue get() = syncRepository.rewardDue
    private val _history = MutableStateFlow(com.example.cloud.RewardHistory())
    internal val history = _history.asStateFlow()

    internal fun loadRewards(online: Boolean) {
        if (_history.value.loading || _isDeletingAccount.value || _pendingAccountSwitch.value != null) return
        _history.value = _history.value.copy(loading = true, message = null)
        viewModelScope.launch {
            try {
                AccountRequests.serial {
                    if (_isDeletingAccount.value || Firebase.auth.currentUser?.uid != currentUserId) return@serial
                    val local = syncRepository.localRewardHistory()
                    val remote = if (online) syncRepository.rewardHistory() else emptyList()
                    if (Firebase.auth.currentUser?.uid == currentUserId && !_isDeletingAccount.value) {
                        _history.value = com.example.cloud.RewardHistory(local + remote,
                            message = if (online) null else "Offline · Showing unsynced activity only.")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _history.value = com.example.cloud.RewardHistory(message = "Couldn’t refresh rewards. Try again later.")
            } finally {
                _history.value = _history.value.copy(loading = false)
            }
        }
    }

    private val _inbox = MutableStateFlow(GiftInbox())
    internal val inbox = _inbox.asStateFlow()
    private var lastGiftCheck: Long? = null

    internal fun markGiftsSeen() {
        _inbox.value = _inbox.value.copy(newAutomatic = false)
    }

    internal fun refreshGifts(claim: InboxGift? = null, background: Boolean = false) {
        if (_isSyncing.value || _isDeletingAccount.value || !initialCheckDone || _retryNeeded.value ||
            _pendingAccountSwitch.value != null || _pendingConflict.value != null ||
            _overspendConflict.value.isNotEmpty() || _emailVerified.value != true) return
        if (background && lastGiftCheck?.let { now() - it < 300_000L } == true) return
        if (claim != null && (!claim.claimable || claim !in _inbox.value.gifts)) return
        lastGiftCheck = now()
        launchSync {
            _inbox.value = _inbox.value.copy(loading = true, claiming = claim?.id, error = null, notice = null)
            try {
                val reply = syncRepository.loadGifts(claim)
                if (Firebase.auth.currentUser?.uid != currentUserId || _isDeletingAccount.value) return@launchSync
                // A receipt may have committed before a timeout or app restart. Always reconcile
                // from the authoritative save, never add the displayed reward locally.
                if (reply.missingReceipts) {
                    // The server receipt is final. Keep wallet actions locked until reconciliation.
                    _inbox.value = reply.inbox.copy(
                        loading = true,
                        newAutomatic = reply.inbox.newAutomatic || _inbox.value.newAutomatic,
                        notice = listOfNotNull(reply.inbox.notice, "Syncing your wallet… You can close this inbox.")
                            .joinToString(" ")
                    )
                    initialCheckDone = false
                    proceedWithInitialCloudCheck()
                }
                if (Firebase.auth.currentUser?.uid != currentUserId || _isDeletingAccount.value) return@launchSync
                _inbox.value = reply.inbox.copy(
                    newAutomatic = _inbox.value.newAutomatic || (reply.inbox.newAutomatic && !reply.missingReceipts),
                    notice = if (reply.missingReceipts && !initialCheckDone)
                        "Gift saved. Finish cloud sync to see your rewards." else reply.inbox.notice
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                val message = when ((error as? com.example.cloud.WorkerApiException)?.code) {
                    "resource-exhausted" -> "Please wait a minute before refreshing."
                    "permission-denied", "unauthenticated" -> "Check your sign-in and verify your email."
                    "failed-precondition" -> "Finish cloud sync to check your gifts."
                    else -> "Couldn’t confirm delivery. Refresh to check your gifts safely."
                }
                _inbox.value = _inbox.value.copy(error = message)
            } finally {
                _inbox.value = _inbox.value.copy(loading = false, claiming = null)
            }
        }
    }

    fun redeemDeveloperCode(code: String) {
        if (!com.example.BuildConfig.DEVELOPER_FEATURES) return
        if (_isSyncing.value || !initialCheckDone || _retryNeeded.value || _pendingConflict.value != null ||
            _pendingAccountSwitch.value != null || _overspendConflict.value.isNotEmpty()) {
            _syncMessage.value = "Finish syncing before redeeming a developer code."
            return
        }
        launchSync {
            val message = try {
                syncRepository.redeemDeveloperCode(code)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _syncMessage.value = if ((e as? com.example.cloud.WorkerApiException)?.code == "resource-exhausted")
                    "Wait a minute before trying again." else "Couldn’t confirm the grant. Check your wallet and sync."
                return@launchSync
            }
            if (message.isEmpty()) {
                _syncMessage.value = "Invalid developer code or tester access disabled."
                return@launchSync
            }
            initialCheckDone = false
            proceedWithInitialCloudCheck()
            if (Firebase.auth.currentUser?.uid == currentUserId && !_isDeletingAccount.value)
                _syncMessage.value = if (initialCheckDone) message else "Grant saved. Finish syncing to see it."
        }
    }

    fun redeemPublicCode(code: String) {
        if (_isSyncing.value || _isDeletingAccount.value || waitForRateLimit()) return
        if (!initialCheckDone || _retryNeeded.value || _pendingAccountSwitch.value != null ||
            _pendingConflict.value != null || _overspendConflict.value.isNotEmpty()) {
            _syncMessage.value = "Finish cloud sync before redeeming."
            return
        }
        launchSync {
            val receipt = try {
                syncRepository.redeemPublicCode(code)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                if (Firebase.auth.currentUser?.uid != currentUserId) return@launchSync
                _syncMessage.value = when ((error as? com.example.cloud.WorkerApiException)?.code) {
                    "resource-exhausted" -> "Too many attempts. Try again in a minute."
                    "permission-denied" -> "Verify your email and check your sign-in."
                    "failed-precondition", "unauthenticated" -> "Check your account and sync before redeeming."
                    else -> "Couldn’t confirm the gift. Reconnect and retry the same code."
                }
                return@launchSync
            }
            // Never add currency locally. Re-read the server ledger, including on lost-reply retries.
            if (receipt.refresh) {
                initialCheckDone = false
                proceedWithInitialCloudCheck()
            }
            if (Firebase.auth.currentUser?.uid == currentUserId && !_isDeletingAccount.value) {
                _syncMessage.value = if (receipt.refresh && !initialCheckDone)
                    "Gift saved to your account. Finish cloud sync to see it here."
                else receipt.message
            }
        }
    }

    fun resolveOverspend(revertEventIds: List<String>) {
        if (revertEventIds.isEmpty() || _pendingConflict.value != null ||
            revertEventIds.any { id -> _overspendConflict.value.none { it.eventId == id } }) return
        launchSync {
            val res = syncRepository.resolveOverspendConflict(revertEventIds)
            res.onSuccess { summary ->
                _lastSyncSummary.value = summary
                showHold(summary.heldCoins, summary.heldGems, summary.heldReason, summary.refundDebtCoins, summary.refundDebtGems)
                _overspendConflict.value = if (summary.overspendConflict) summary.conflictingSpends else emptyList()
                if (!summary.overspendConflict) {
                    _syncMessage.value = "Your balance is up to date."
                }
            }.onFailure { err ->
                _syncMessage.value = backupError(err)
            }
        }
    }

    suspend fun reconcilePurchasesAndRefresh(
        activePlayPurchases: List<Pair<String, String>>
    ): PlayReconcileSummary? {
        if (_isDeletingAccount.value) return null
        return AccountRequests.serial {
            if (_isDeletingAccount.value) return@serial null
            syncRepository.reconcilePlayPurchases(activePlayPurchases).getOrThrow()
        }?.also { summary ->
            showHold(summary.heldCoins, summary.heldGems, summary.heldReason,
                summary.refundDebtCoins, summary.refundDebtGems)
        }
    }

    private fun handleSyncResult(
        res: Result<CloudSyncSummary>,
        silent: Boolean,
        explicitPrefix: String? = null
    ) {
        _syncedRevision.value = if (res.isSuccess) syncRepository.syncedRevision else null
        res.onSuccess { summary ->
            signals.succeeded()
            recovery.succeeded(now())
            _retryNeeded.value = false
            _lastSyncSummary.value = summary
            showHold(summary.heldCoins, summary.heldGems, summary.heldReason, summary.refundDebtCoins, summary.refundDebtGems)
            if (summary.overspendConflict && summary.conflictingSpends.isNotEmpty()) {
                _overspendConflict.value = summary.conflictingSpends
            } else {
                _overspendConflict.value = emptyList()
            }
            if (!silent) {
                _syncMessage.value = explicitPrefix ?: if (summary.restoredFromCloud) {
                    "Cloud progress restored (${summary.questCount} quests)"
                } else {
                    "Backed up Lv ${summary.level} · ${summary.xp} XP"
                }
            }
        }.onFailure { err ->
            backupFailed(err, manual = !silent)
        }
    }

    private var pendingDeleteEraseLocal: Boolean = false
    private var pendingDeleteOverwriteGuest: Boolean = false

    fun deleteAccountAndCloudData(
        eraseLocalData: Boolean = false,
        overwriteExistingGuest: Boolean = false,
        onDeleted: (Boolean) -> Unit,
        onError: (String) -> Unit
    ) {
        if (_isDeletingAccount.value || Firebase.auth.currentUser?.uid != currentUserId) return
        _isDeletingAccount.value = true
        viewModelScope.launch {
            pendingDeleteEraseLocal = eraseLocalData
            pendingDeleteOverwriteGuest = overwriteExistingGuest
            activeSyncJob?.cancel()
            _isSyncing.value = true
            val res = AccountRequests.serial {
                syncRepository.deleteCloudAccountAndData(eraseLocalData, overwriteExistingGuest)
            }
            if (Firebase.auth.currentUser?.uid != currentUserId) return@launch
            _isSyncing.value = false
            res.onSuccess {
                _requiresReauthForDelete.value = false
                onDeleted(eraseLocalData)
            }.onFailure { err ->
                if (syncRepository.deletionPending()) {
                    _requiresReauthForDelete.value = false
                    _deletionUnknown.value = true
                    return@onFailure
                }
                _isDeletingAccount.value = false
                initialCheckDone = false
                if (err is ReauthRequiredForDeleteException) {
                    val retry = _requiresReauthForDelete.value
                    _requiresReauthForDelete.value = true
                    if (retry) onError("Verification expired. Verify again or cancel and try later.")
                } else {
                    _requiresReauthForDelete.value = false
                    val msg = if (err is com.example.cloud.WorkerApiException && err.code == "permission-denied") {
                        "This device is no longer active. Sign in again before deleting your account."
                    } else {
                        "Unable to confirm deletion. Check your connection and try again. For help, email support@potatomath.net."
                    }
                    onError(msg)
                }
            }
        }
    }

    fun retryDeleteAccountAfterReauth(
        onDeleted: (Boolean) -> Unit,
        onError: (String) -> Unit
    ) {
        deleteAccountAndCloudData(
            eraseLocalData = pendingDeleteEraseLocal,
            overwriteExistingGuest = pendingDeleteOverwriteGuest,
            onDeleted = onDeleted,
            onError = onError
        )
    }

    private var dismissedHold: HeldCurrencyNotice? = null

    private fun showHold(coins: Int, gems: Int, reason: String, debtCoins: Int, debtGems: Int) {
        val notice = com.example.cloud.rewardNotice(coins, gems, reason, debtCoins, debtGems)
        if (notice != dismissedHold) dismissedHold = null
        val saved = syncRepository.rewardAcknowledgement
        val key = notice?.acknowledgement()
        if (saved != null && key != saved) syncRepository.rewardAcknowledgement = null
        _heldCurrencyNotice.value = notice?.takeUnless { it == dismissedHold || (key != null && key == saved) }
    }

    fun dismissHeldCurrencyNotice() {
        val notice = _heldCurrencyNotice.value ?: return
        dismissedHold = notice
        syncRepository.rewardAcknowledgement = notice.acknowledgement()
        _heldCurrencyNotice.value = null
    }

    fun dismissReauthForDelete() {
        _requiresReauthForDelete.value = false
    }

    fun clearSyncMessage() {
        _syncMessage.value = null
    }
}
