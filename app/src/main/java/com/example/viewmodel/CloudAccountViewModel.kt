package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import com.example.cloud.WeeklyLeaderboardEntry
import com.example.data.local.UserProfileEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class CloudAccountViewModel(
    private val syncRepository: CloudSyncRepository,
    private val leaderboardRepository: LeaderboardRepository,
    val currentUserId: String
) : ViewModel() {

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

    private var initialCheckDone = false
    private var activeSyncJob: Job? = null

    val weeklyLeaderboardState: StateFlow<CloudUiState<List<WeeklyLeaderboardEntry>>> =
        leaderboardRepository.observeWeeklyLeaderboard()
            .map<List<WeeklyLeaderboardEntry>, CloudUiState<List<WeeklyLeaderboardEntry>>> { entries ->
                CloudUiState.Success(entries)
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(
                    CloudUiState.Error(
                        firestoreError?.localizedMessage
                            ?: error.localizedMessage
                            ?: "Unable to load weekly leaderboard right now."
                    )
                )
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = CloudUiState.Loading
            )

    fun refreshEmailVerification() {
        val user = Firebase.auth.currentUser ?: return
        val usesPassword = user.providerData.any { it.providerId == "password" }
        if (!usesPassword) {
            _emailVerified.value = true
            return
        }
        viewModelScope.launch {
            try {
                user.reload().await()
                _emailVerified.value = Firebase.auth.currentUser?.isEmailVerified ?: false
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _emailVerified.value = user.isEmailVerified
            }
        }
    }

    fun runInitialSignInSyncCheck() {
        if (initialCheckDone || _isDeletingAccount.value) return
        activeSyncJob?.cancel()
        activeSyncJob = viewModelScope.launch {
            _isSyncing.value = true
            val previousOwner = syncRepository.getLocalOwnerMismatchUid(currentUserId)
            if (previousOwner != null) {
                _pendingAccountSwitch.value = previousOwner
                _isSyncing.value = false
                return@launch
            }
            proceedWithInitialCloudCheck()
        }
    }

    private suspend fun proceedWithInitialCloudCheck() {
        if (_isDeletingAccount.value) {
            _isSyncing.value = false
            return
        }
        val conflictResult = syncRepository.detectSignInConflict()
        if (conflictResult.isFailure) {
            _isSyncing.value = false
            _syncMessage.value = conflictResult.exceptionOrNull()?.localizedMessage
                ?: "Could not verify cloud backup right now. Sync paused to protect your data."
            return
        }
        val conflict = conflictResult.getOrNull()
        if (conflict != null) {
            _pendingConflict.value = conflict
            _isSyncing.value = false
            return
        }

        val cloudBackupResult = syncRepository.checkCloudBackup()
        if (cloudBackupResult.isFailure) {
            _isSyncing.value = false
            _syncMessage.value = cloudBackupResult.exceptionOrNull()?.localizedMessage
                ?: "Cloud check failed. Please retry sync later."
            return
        }

        val cloudExists = cloudBackupResult.getOrNull() != null
        val res = if (cloudExists) {
            syncRepository.syncWithStrategy(CloudRestoreStrategy.MERGE_BOTH)
        } else {
            syncRepository.pushBackupToCloud(expectedCloudVersion = 0L)
        }
        _isSyncing.value = false
        initialCheckDone = res.isSuccess
        handleSyncResult(res, silent = false)
    }

    fun resolveConflict(strategy: CloudRestoreStrategy) {
        if (_isDeletingAccount.value || _resolvingConflictStrategy.value != null) return
        activeSyncJob?.cancel()
        activeSyncJob = viewModelScope.launch {
            _resolvingConflictStrategy.value = strategy
            _conflictResolveError.value = null
            _isSyncing.value = true
            val res = syncRepository.syncWithStrategy(strategy)
            if (res.isSuccess) {
                _pendingConflict.value = null
                _conflictResolveError.value = null
                initialCheckDone = true
            } else {
                _conflictResolveError.value = res.exceptionOrNull()?.localizedMessage
                    ?: "Sync failed. Check your internet connection and tap an option to retry."
            }
            _resolvingConflictStrategy.value = null
            _isSyncing.value = false
            handleSyncResult(res, silent = false, explicitPrefix = when (strategy) {
                CloudRestoreStrategy.MERGE_BOTH -> "Merged device & cloud progress"
                CloudRestoreStrategy.USE_CLOUD -> "Restored cloud backup"
                CloudRestoreStrategy.OVERWRITE_CLOUD_WITH_LOCAL -> "Uploaded device progress to cloud"
            })
        }
    }

    fun syncNow(silent: Boolean = false) {
        if (_isSyncing.value || _isDeletingAccount.value) return
        if (_pendingAccountSwitch.value != null || _pendingConflict.value != null || _overspendConflict.value.isNotEmpty()) {
            return
        }
        activeSyncJob = viewModelScope.launch {
            _isSyncing.value = true
            val mismatch = syncRepository.getLocalOwnerMismatchUid(currentUserId)
            if (mismatch != null) {
                _pendingAccountSwitch.value = mismatch
                _isSyncing.value = false
                return@launch
            }
            if (!initialCheckDone) {
                proceedWithInitialCloudCheck()
                return@launch
            }
            val res = if (silent) {
                syncRepository.pushIncrementalBackupIfInSync()
            } else {
                syncRepository.syncWithStrategy(CloudRestoreStrategy.MERGE_BOTH)
            }
            _isSyncing.value = false
            handleSyncResult(res, silent = silent)
        }
    }

    fun resolveOverspend(revertEventIds: List<String>) {
        if (revertEventIds.isEmpty()) return
        activeSyncJob?.cancel()
        activeSyncJob = viewModelScope.launch {
            _isSyncing.value = true
            val res = syncRepository.resolveOverspendConflict(revertEventIds)
            _isSyncing.value = false
            res.onSuccess { summary ->
                _lastSyncSummary.value = summary
                _overspendConflict.value = if (summary.overspendConflict) summary.conflictingSpends else emptyList()
                if (!summary.overspendConflict) {
                    _syncMessage.value = "Wallet reconciled across devices!"
                }
            }.onFailure { err ->
                _syncMessage.value = err.localizedMessage ?: "Failed to reconcile conflicting spends"
            }
        }
    }

    fun reconcilePurchasesAndRefresh(
        activePlayPurchases: List<Pair<String, String>>,
        onReconciled: (PlayReconcileSummary) -> Unit = {}
    ) {
        if (_isDeletingAccount.value) return
        viewModelScope.launch {
            syncRepository.reconcilePlayPurchases(activePlayPurchases)
                .onSuccess { summary ->
                    if (summary.heldCoins > 0 || summary.heldGems > 0) {
                        _heldCurrencyNotice.value = HeldCurrencyNotice(
                            heldCoins = summary.heldCoins,
                            heldGems = summary.heldGems,
                            reason = summary.heldReason.ifBlank {
                                "Some currency changes are held for review."
                            }
                        )
                    }
                    onReconciled(summary)
                }
        }
    }

    private fun handleSyncResult(
        res: Result<CloudSyncSummary>,
        silent: Boolean,
        explicitPrefix: String? = null
    ) {
        res.onSuccess { summary ->
            _lastSyncSummary.value = summary
            if (summary.heldCoins > 0 || summary.heldGems > 0) {
                _heldCurrencyNotice.value = HeldCurrencyNotice(
                    heldCoins = summary.heldCoins,
                    heldGems = summary.heldGems,
                    reason = summary.heldReason.ifBlank {
                        "Some offline currency changes were held for verification. Your learning progress is safe."
                    }
                )
            }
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
            if (!silent) {
                _syncMessage.value = err.localizedMessage ?: "Backup failed"
            }
        }
    }

    fun publishLeaderboardScore(profile: UserProfileEntity) {
        if (_isDeletingAccount.value) return
        viewModelScope.launch {
            leaderboardRepository.publishCurrentUserScore(profile)
                .onSuccess {
                    _syncMessage.value = "Leaderboard score updated!"
                }
                .onFailure { err ->
                    _syncMessage.value = err.localizedMessage ?: "Could not publish score"
                }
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
        viewModelScope.launch {
            pendingDeleteEraseLocal = eraseLocalData
            pendingDeleteOverwriteGuest = overwriteExistingGuest
            _isDeletingAccount.value = true
            _requiresReauthForDelete.value = false
            activeSyncJob?.cancel()
            _isSyncing.value = true
            val res = syncRepository.deleteCloudAccountAndData(
                eraseLocalData = eraseLocalData,
                overwriteExistingGuest = overwriteExistingGuest
            )
            _isSyncing.value = false
            res.onSuccess {
                onDeleted(eraseLocalData)
            }.onFailure { err ->
                _isDeletingAccount.value = false
                if (err is ReauthRequiredForDeleteException) {
                    _requiresReauthForDelete.value = true
                } else {
                    onError(err.localizedMessage ?: "Unable to delete cloud account right now. Please try again.")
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

    fun dismissHeldCurrencyNotice() {
        _heldCurrencyNotice.value = null
    }

    fun dismissReauthForDelete() {
        _requiresReauthForDelete.value = false
    }

    fun clearSyncMessage() {
        _syncMessage.value = null
    }
}
