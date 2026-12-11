package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cloud.CloudConflictSnapshot
import com.example.cloud.CloudRestoreStrategy
import com.example.cloud.CloudSyncRepository
import com.example.cloud.CloudSyncSummary
import com.example.cloud.CloudUiState
import com.example.cloud.LeaderboardRepository
import com.example.cloud.WeeklyLeaderboardEntry
import com.example.data.local.UserProfileEntity
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CloudAccountViewModel(
    private val syncRepository: CloudSyncRepository,
    private val leaderboardRepository: LeaderboardRepository,
    val currentUserId: String
) : ViewModel() {

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _lastSyncSummary = MutableStateFlow<CloudSyncSummary?>(null)
    val lastSyncSummary: StateFlow<CloudSyncSummary?> = _lastSyncSummary.asStateFlow()

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    private val _pendingConflict = MutableStateFlow<CloudConflictSnapshot?>(null)
    val pendingConflict: StateFlow<CloudConflictSnapshot?> = _pendingConflict.asStateFlow()

    private var initialCheckDone = false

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

    fun runInitialSignInSyncCheck() {
        if (initialCheckDone) return
        initialCheckDone = true
        viewModelScope.launch {
            _isSyncing.value = true
            val conflictResult = syncRepository.detectSignInConflict()
            val conflict = conflictResult.getOrNull()
            if (conflict != null) {
                _pendingConflict.value = conflict
                _isSyncing.value = false
                return@launch
            }
            val cloudExists = syncRepository.checkCloudBackup().getOrNull() != null
            val res = if (cloudExists) {
                syncRepository.syncWithStrategy(CloudRestoreStrategy.MERGE_BOTH)
            } else {
                syncRepository.pushBackupToCloud()
            }
            _isSyncing.value = false
            res.onSuccess { summary ->
                _lastSyncSummary.value = summary
                _syncMessage.value = if (summary.restoredFromCloud) {
                    "Cloud progress restored (${summary.questCount} quests)"
                } else {
                    "Cloud backup synced"
                }
            }.onFailure { err ->
                _syncMessage.value = err.localizedMessage ?: "Cloud sync unavailable"
            }
        }
    }

    fun resolveConflict(strategy: CloudRestoreStrategy) {
        viewModelScope.launch {
            _pendingConflict.value = null
            _isSyncing.value = true
            val res = syncRepository.syncWithStrategy(strategy)
            _isSyncing.value = false
            res.onSuccess { summary ->
                _lastSyncSummary.value = summary
                _syncMessage.value = when (strategy) {
                    CloudRestoreStrategy.MERGE_BOTH -> "Merged device & cloud progress"
                    CloudRestoreStrategy.USE_CLOUD -> "Restored cloud backup"
                    CloudRestoreStrategy.OVERWRITE_CLOUD_WITH_LOCAL -> "Uploaded device progress to cloud"
                }
            }.onFailure { err ->
                _syncMessage.value = err.localizedMessage ?: "Sync conflict resolution failed"
            }
        }
    }

    fun syncNow(silent: Boolean = false) {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            val res = syncRepository.pushBackupToCloud()
            _isSyncing.value = false
            res.onSuccess { summary ->
                _lastSyncSummary.value = summary
                if (!silent) {
                    _syncMessage.value = "Backed up Lv ${summary.level} · ${summary.xp} XP"
                }
            }.onFailure { err ->
                if (!silent) {
                    _syncMessage.value = err.localizedMessage ?: "Backup failed"
                }
            }
        }
    }

    fun publishLeaderboardScore(profile: UserProfileEntity) {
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

    fun deleteAccountAndCloudData(onDeleted: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            _isSyncing.value = true
            val res = syncRepository.deleteCloudAccountAndData()
            _isSyncing.value = false
            res.onSuccess {
                onDeleted()
            }.onFailure { err ->
                onError(err.localizedMessage ?: "Unable to delete cloud account right now. Please try again.")
            }
        }
    }

    fun clearSyncMessage() {
        _syncMessage.value = null
    }
}
