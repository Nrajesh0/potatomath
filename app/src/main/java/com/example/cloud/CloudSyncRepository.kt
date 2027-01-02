package com.example.cloud

import android.content.Context
import com.example.R
import com.example.data.repository.NumSparkRepository
import com.example.data.local.ClaimedChestEntity
import com.example.data.local.ClaimedRewardKeyEntity
import com.example.data.local.CreditedPurchaseEntity
import com.example.data.local.CurrencyChangeEventEntity
import com.example.data.local.DailyMissionEntity
import com.example.data.local.MemoryFactEntity
import com.example.data.local.MistakeRecordEntity
import com.example.data.local.NumSparkDao
import com.example.data.local.OperationStatEntity
import com.example.data.local.QuestProgressEntity
import com.example.data.local.SessionHistoryEntity
import com.example.data.local.UnlockedRewardEntity
import com.example.data.local.UserProfileEntity
import com.example.data.local.MascotBonds
import com.example.data.model.GameCatalog
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.Filter
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest
import java.util.Date
import java.util.TimeZone
import java.util.UUID

enum class CloudRestoreStrategy {
    MERGE_BOTH,
    USE_CLOUD,
    OVERWRITE_CLOUD_WITH_LOCAL
}

data class ConflictingSpendItem(
    val eventId: String,
    val sourceType: String,
    val sourceId: String,
    val label: String,
    val coinsDelta: Int,
    val gemsDelta: Int,
    val createdAtMillis: Long
)

data class HeldCurrencyNotice(
    val heldCoins: Int,
    val heldGems: Int,
    val reason: String,
    val refundDebtCoins: Int,
    val refundDebtGems: Int
)

data class CloudSyncSummary(
    val syncedAtMillis: Long,
    val level: Int,
    val xp: Int,
    val questCount: Int,
    val sessionCount: Int,
    val restoredFromCloud: Boolean,
    val heldCoins: Int = 0,
    val heldGems: Int = 0,
    val refundDebtCoins: Int = 0,
    val refundDebtGems: Int = 0,
    val heldReason: String = "",
    val overspendConflict: Boolean = false,
    val conflictingSpends: List<ConflictingSpendItem> = emptyList(),
    val missionsSynced: Int = 0,
    val mistakesSynced: Int = 0
)

data class PlayReconcileSummary(
    val orderLookupEnabled: Boolean,
    val checkoutReady: Boolean,
    val incomplete: Boolean,
    val newlyCreditedCount: Int,
    val pendingProductIds: List<String>,
    val refundedTokenHashes: List<String>,
    val serverSparkCoins: Int,
    val serverSparkGems: Int,
    val serverPurchasedCoins: Int,
    val serverPurchasedGems: Int,
    val heldCoins: Int,
    val heldGems: Int,
    val refundDebtCoins: Int = 0,
    val refundDebtGems: Int = 0,
    val heldReason: String,
    val store: com.example.billing.StoreCatalog = com.example.billing.StoreCatalog(com.example.billing.StorePackCatalog.packs)
)

data class CloudConflictSnapshot(
    val cloudBackup: UserCloudBackup,
    val localProfile: UserProfileEntity,
    val lastSyncMillis: Long = 0L
)

class ReauthRequiredForDeleteException(
    message: String = "For your security, please sign in again right now before deleting your account."
) : IllegalStateException(message)

internal class CloudSyncVersionConflictException(
    message: String = "Another device updated the backup. Please sync again."
) : IllegalStateException(message)

internal fun backupIdPrefix(bytes: ByteArray): String = buildString(24) {
    val digits = "0123456789abcdef"
    for (i in 0 until 12) {
        val value = bytes[i].toInt() and 255
        append(digits[value ushr 4])
        append(digits[value and 15])
    }
}

// Only a clean push establishes a local cursor. Server reads, merges and cold
// starts have no cursor and must compare the complete local session history.
internal data class SessionCursor(val lastId: Long, val count: Int)

internal suspend fun NumSparkDao.pendingSessionHistory(cursor: SessionCursor?): List<SessionHistoryEntity> =
    if (cursor == null) getAllSessionsOnce() else sessionsAfterId(cursor.lastId)

internal fun nextSessionCursor(cursor: SessionCursor?, rows: List<SessionHistoryEntity>) =
    SessionCursor(rows.maxOfOrNull { it.id } ?: cursor?.lastId ?: 0L, (cursor?.count ?: 0) + rows.size)

private data class SubcollectionSyncSnapshot(
    val uid: String,
    val cloudSyncVersion: Long,
    val localRevision: Long = -1L,
    val sessionCursor: SessionCursor? = null,
    val quests: Map<String, CloudQuestNode>,
    val sessions: Map<String, CloudSessionRecord>,
    val missions: Map<String, CloudMissionRecord>,
    val opStats: Map<String, CloudOperationStat>,
    val memoryFacts: Map<String, CloudMemoryFact>,
    val mistakes: Map<String, CloudMistakeRecord>
)

private sealed interface BatchWriteOp {
    data class Set(val ref: DocumentReference, val data: Map<String, Any>) : BatchWriteOp
    data class Update(val ref: DocumentReference, val data: Map<String, Any>) : BatchWriteOp
}

private data class CloudCollectionsFetch(
    val quests: List<CloudQuestNode>,
    val sessions: List<CloudSessionRecord>,
    val missions: List<CloudMissionRecord>,
    val opStats: List<CloudOperationStat>,
    val memoryFacts: List<CloudMemoryFact>,
    val mistakes: List<CloudMistakeRecord>,
    val receiptsSnap: QuerySnapshot,
    val eventsSnap: QuerySnapshot
)

internal fun isSameProgressSnapshot(local: UserProfileEntity, cloud: UserCloudBackup): Boolean =
    local.mascotBonds == cloud.restoredBonds() &&
    local.xp == cloud.xp.toInt() &&
        local.level == cloud.level.toInt() &&
        local.totalSolved == cloud.totalSolved.toInt() &&
        local.totalCorrect == cloud.totalCorrect.toInt() &&
        local.bestStreak == cloud.bestStreak.toInt() &&
        local.lastPlayedEpochDay == cloud.lastPlayedEpochDay &&
        local.dailyChallengeDay == cloud.dailyChallengeDay &&
        local.dailyChallengeBestScore.toLong() == cloud.dailyChallengeBestScore &&
        local.completedLessonIds.split(",").toSet() == cloud.completedLessonIds.split(",").toSet() &&
        // A server payout or refund alone does not require a save selection.
        local.bestScore == cloud.bestScore.toInt()

internal data class SignInInspection(val version: Long, val conflict: CloudConflictSnapshot?)

// A completed sync establishes a common save on this installation. Never
// remember an overwrite choice: later changes use the normal verified merge.
internal data class ConfirmedBackup(
    val uid: String,
    val version: Long,
    val revision: Long,
    val time: Long,
    val generation: String?,
    val xp: Long = -1L
) {
    private fun matches(local: UserProfileEntity, cloud: UserCloudBackup): Boolean =
        uid.isNotBlank() && local.ownerUid == uid && cloud.userId == uid &&
            version > 0 && revision >= 0 && cloud.syncVersion >= version && local.localRevision >= revision

    // Add only a proven server delta to independently earned local XP. Room
    // replaces the profile and receipt IDs together, even if the next push fails.
    fun unmergedDuelXp(
        local: UserProfileEntity, cloud: UserCloudBackup, activeGeneration: String?,
        receipts: Map<String, Long>, appliedIds: Set<String>
    ): Int {
        if (!matches(local, cloud) || generation.isNullOrBlank() || activeGeneration != generation ||
            local.localRevision <= revision || xp < 0 || local.xp <= xp ||
            cloud.rivalRewardVersion != cloud.syncVersion || cloud.rivalBaseXp !in 0L..xp ||
            cloud.xp !in (xp + 1)..100_000_000L) return 0
        val unseen = receipts.filterKeys { it !in appliedIds }
        if (unseen.size.toLong() != cloud.syncVersion - version ||
            unseen.any { (id, amount) -> !id.startsWith("rival_") || amount !in 1L..35L } ||
            unseen.values.sum() != cloud.xp - xp) return 0
        return (cloud.xp - xp).toInt()
    }

    fun reconcile(
        inspection: SignInInspection,
        activeGeneration: String?,
        loginTime: Long
    ): SignInInspection {
        val conflict = inspection.conflict ?: return inspection
        val local = conflict.localProfile
        val cloud = conflict.cloudBackup
        // Older installations saved the checkpoint time but no device generation.
        // Migrate only if the current verified login predates the successful sync.
        val continuingSession = !activeGeneration.isNullOrBlank() && when (generation) {
            null -> loginTime > 0 && time >= loginTime
            else -> generation == activeGeneration
        }
        return if (matches(local, cloud) && continuingSession) inspection.copy(conflict = null)
        else inspection.copy(conflict = conflict.copy(lastSyncMillis = time))
    }
}

internal fun inspectProgress(local: UserProfileEntity, cloud: UserCloudBackup?, hasPending: Boolean): SignInInspection {
    if (cloud == null) return SignInInspection(0, null)
    val hasCloud = cloud.restoredBonds().isNotEmpty() || cloud.totalSolved > 0 || cloud.xp > 0 || cloud.bestStreak > 0 ||
        cloud.completedLessonIds.isNotBlank() || cloud.bestScore > 0 || cloud.lastPlayedEpochDay > 0
    // Only a server-issued award can account for this exact change. Keep
    // ordinary conflicting saves and unrelated local activity on the choice path.
    val duelOnly = !hasPending && local.ownerUid == cloud.userId && cloud.userId.isNotBlank() &&
        cloud.rivalRewardVersion == cloud.syncVersion && cloud.rivalBaseXp == local.xp.toLong() &&
        cloud.xp > cloud.rivalBaseXp &&
        isSameProgressSnapshot(local.copy(xp=cloud.xp.toInt(),level=cloud.level.toInt()),cloud)
    val conflict = if (!duelOnly && (local.hasProgress() || hasPending) && hasCloud && !isSameProgressSnapshot(local, cloud)) {
        CloudConflictSnapshot(cloud, local)
    } else null
    return SignInInspection(cloud.syncVersion, conflict)
}

private fun UserProfileEntity.hasProgress() = mascotBonds.isNotEmpty() || totalSolved > 0 || xp > 0 || bestStreak > 0 ||
    completedLessonIds.isNotBlank() || bestScore > 0 || lastPlayedEpochDay > 0

class CloudSyncRepository(
    private val db: FirebaseFirestore,
    private val localDao: NumSparkDao,
    private val auth: FirebaseAuth = Firebase.auth,
    private val accountUid: String? = auth.currentUser?.uid,
    private val workerBaseUrl: String = "",
    private val appContext: Context? = null,
    private val repository: NumSparkRepository = NumSparkRepository(localDao)
) {
    constructor(context: Context, repository: NumSparkRepository, accountUid: String) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        localDao = repository.localDao,
        repository = repository,
        accountUid = accountUid,
        workerBaseUrl = context.applicationContext.getString(R.string.cloud_worker_base_url),
        appContext = context.applicationContext
    )

    private val checkpoints get() = appContext?.getSharedPreferences("confirmed_backups", Context.MODE_PRIVATE)
    internal val rewardDue = kotlinx.coroutines.flow.MutableStateFlow(
        accountUid?.let { checkpoints?.getLong("rewardDue:$it", 0L) } ?: 0L
    )

    // Only an explicit history request reads receipts. A snapshot cursor handles identical timestamps.
    internal suspend fun orderHistory(after: DocumentSnapshot? = null): com.example.billing.OrderPage {
        val uid = requireUserId()
        check(localDao.getProfileOnce()?.ownerUid == uid)
        val query = db.collection("users").document(uid).collection("receipts")
            .orderBy("verifiedAt", com.google.firebase.firestore.Query.Direction.DESCENDING)
        val docs = (after?.let { query.startAfter(it) } ?: query).limit(10).get(Source.SERVER).await().documents
        check(requireUserId() == uid && localDao.getProfileOnce()?.ownerUid == uid)
        val orders = docs.map { doc ->
            val data = checkNotNull(doc.data)
            check(data["userId"] == uid)
            com.example.billing.orderFromReceipt(data, doc.getTimestamp("verifiedAt")?.toDate()?.time)
        }
        val cursor = docs.lastOrNull()
        // Optional, local-only activity. A display failure must not block recovery.
        val activity = if (after != null) emptyList() else try {
            val format = java.text.DateFormat.getDateTimeInstance()
            localDao.recentSettledCurrency().map { event ->
                val action = if (event.direction == "SPEND") "Spent" else "Earned"
                val source = event.sourceType.lowercase().replace('_', ' ')
                val time = format.format(java.util.Date(event.createdAtMillis))
                "$time · $source · $action ${event.gemsDelta} gems and ${event.coinsDelta} coins"
            }
        } catch (cancel: kotlinx.coroutines.CancellationException) {
            throw cancel
        } catch (_: Exception) { emptyList() }
        check(requireUserId() == uid && localDao.getProfileOnce()?.ownerUid == uid)
        return com.example.billing.OrderPage(orders,
            if (docs.size == 10 && cursor != null) ({ orderHistory(cursor) }) else null, activity)
    }

    internal suspend fun rewardHistory(): List<RewardEntry> {
        val uid = requireUserId()
        check(localDao.getProfileOnce()?.ownerUid == uid)
        val result = WorkerApiClient.callFunction(baseUrl = workerBaseUrl, functionName = "syncCloudWallet",
            payload = mapOf("action" to "rewardHistory"), auth = auth, expectedUid = uid)
        requireUserId()
        check((result["version"] as? Number)?.toInt() == 1)
        return (result["rows"] as? List<*>)?.take(55)?.mapNotNull { row ->
            (row as? Map<*, *>)?.let(::rewardEntry)
        } ?: error("Missing history")
    }

    internal suspend fun localRewardHistory(): List<RewardEntry> {
        val uid = requireUserId()
        check(localDao.getProfileOnce()?.ownerUid == uid)
        return localDao.getPendingCurrencyEventsOnce().asReversed().filter { it.direction == "EARN" }.take(10).map {
            RewardEntry("", rewardLabel(it.sourceType, it.sourceId), "Saved on device", it.createdAtMillis,
                0, 0, 0, 0, 0, it.coinsDelta.toLong(), it.gemsDelta.toLong())
        }
    }

    internal var rewardAcknowledgement: String?
        get() = accountUid?.let { checkpoints?.getString("rewardNotice:$it", null) }
        set(value) {
            val uid = accountUid ?: return
            checkpoints?.edit()?.putString("rewardNotice:$uid", value)?.apply()
        }

    private fun checkpoint(uid: String): ConfirmedBackup? = checkpoints?.let { saved ->
        ConfirmedBackup(
            uid, saved.getLong("cloud:$uid", -1L), saved.getLong("local:$uid", -1L),
            saved.getLong("time:$uid", 0L), saved.getString("generation:$uid", null),
            saved.getLong("xp:$uid", -1L)
        )
    }

    private suspend fun recordCheckpoint(uid: String, version: Long, revision: Long, xp: Int) {
        val saved = checkpoints ?: return
        val login = auth.currentUser?.metadata?.lastSignInTimestamp ?: 0L
        val generation = DeviceSession.cached(uid, login)?.generation.orEmpty()
        requireUserId()
        saved.edit().putLong("cloud:$uid", version)
            .putLong("local:$uid", revision)
            .putString("generation:$uid", generation)
            .putLong("xp:$uid", xp.toLong())
            .putLong("time:$uid", System.currentTimeMillis()).apply()
    }

    suspend fun deletionPending(): Boolean = appContext?.let { context ->
        accountUid?.let { DeletionRecovery.pending(context, it) }
    } == true

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in before accessing cloud backup." }
        check(uid == accountUid) { "The active cloud account changed. Please sync again." }
        return uid
    }

    fun currentEpochDay(): Long {
        val now = System.currentTimeMillis()
        val tzOffset = TimeZone.getDefault().getOffset(now)
        return (now + tzOffset) / 86_400_000L
    }

    fun currentWeekKey(epochDay: Long = currentEpochDay()): String {
        val weekNum = (epochDay + 3L) / 7L
        return "w_$weekNum"
    }

    private val unsafeDocChars = Regex("[^a-zA-Z0-9_\\-]")

    private fun safeDocId(raw: String): String =
        raw.replace(unsafeDocChars, "_").take(120).ifBlank { "doc" }

    private fun deterministicHashId(prefix: String, raw: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        val hex = backupIdPrefix(bytes)
        return "${prefix}_$hex"
    }

    @Volatile
    private var cachedSyncSnapshot: SubcollectionSyncSnapshot? = null

    private fun sessionDocIdFor(timestampMillis: Long, mode: String): String {
        val sessionKey = "s_${timestampMillis}_${mode.replace(unsafeDocChars, "")}"
        return safeDocId(sessionKey)
    }

    private fun sameQuestState(a: CloudQuestNode, b: CloudQuestNode): Boolean =
        a.starsEarned == b.starsEarned &&
            a.bestScore == b.bestScore &&
            a.bestAccuracy == b.bestAccuracy &&
            a.consecutiveFailures == b.consecutiveFailures &&
            a.completedAtMillis == b.completedAtMillis

    private fun sameMissionState(a: CloudMissionRecord, b: CloudMissionRecord): Boolean =
        a.currentCount == b.currentCount && a.claimed == b.claimed

    private fun sameOpStatState(a: CloudOperationStat, b: CloudOperationStat): Boolean =
        a.totalAttempts == b.totalAttempts &&
            a.correctAttempts == b.correctAttempts &&
            a.totalResponseMs == b.totalResponseMs

    private fun sameMemoryFactState(a: CloudMemoryFact, b: CloudMemoryFact): Boolean =
        a.attempts == b.attempts &&
            a.correct == b.correct &&
            a.streak == b.streak &&
            a.avgResponseMs == b.avgResponseMs &&
            a.bestResponseMs == b.bestResponseMs &&
            a.nextReviewAtMillis == b.nextReviewAtMillis &&
            a.lastPracticedMillis == b.lastPracticedMillis

    private fun sameMistakeState(a: CloudMistakeRecord, b: CloudMistakeRecord): Boolean =
        a.lastWrongAnswer == b.lastWrongAnswer &&
            a.missCount == b.missCount &&
            a.redemptionStreak == b.redemptionStreak &&
            a.mastered == b.mastered &&
            a.masteryEarned == b.masteryEarned &&
            a.lastMissedMillis == b.lastMissedMillis

    private fun buildBaselineFromCloud(
        uid: String,
        cloudSyncVersion: Long,
        cloudQuests: List<CloudQuestNode>,
        cloudSessions: List<CloudSessionRecord>,
        cloudMissions: List<CloudMissionRecord>,
        cloudOpStats: List<CloudOperationStat>,
        cloudMemory: List<CloudMemoryFact>,
        cloudMistakes: List<CloudMistakeRecord>
    ): SubcollectionSyncSnapshot = SubcollectionSyncSnapshot(
        uid = uid,
        cloudSyncVersion = cloudSyncVersion,
        quests = cloudQuests.associateBy { it.id.ifBlank { safeDocId(it.nodeId) } },
        sessions = cloudSessions.associateBy {
            it.id.ifBlank { sessionDocIdFor(it.timestampMillis, it.mode) }
        },
        missions = cloudMissions.associateBy { it.id.ifBlank { safeDocId(it.missionKey) } },
        opStats = cloudOpStats.associateBy { it.id.ifBlank { safeDocId(it.operation) } },
        memoryFacts = cloudMemory.associateBy { it.id.ifBlank { deterministicHashId("f", it.factKey) } },
        mistakes = cloudMistakes.associateBy {
            it.id.ifBlank { it.mistakeId.ifBlank { deterministicHashId("m", it.expression) } }
        }
    )

    private fun backupRoot(user: DocumentReference, snapshotId: String?): DocumentReference =
        if (snapshotId.isNullOrBlank()) user else user.collection("backup_snapshots").document(snapshotId)

    private suspend fun fetchSubcollectionSyncSnapshot(
        uid: String,
        userDocRef: DocumentReference,
        cloudSyncVersion: Long
    ): SubcollectionSyncSnapshot = coroutineScope {
        val questsDeferred = async {
            userDocRef.collection("quests").get(Source.SERVER).await()
                .toObjects(CloudQuestNode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        val sessionsDeferred = async {
            userDocRef.collection("sessions").get(Source.SERVER).await()
                .toObjects(CloudSessionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        val missionsDeferred = async {
            userDocRef.collection("missions").get(Source.SERVER).await()
                .toObjects(CloudMissionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        val opStatsDeferred = async {
            userDocRef.collection("op_stats").get(Source.SERVER).await()
                .toObjects(CloudOperationStat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        val memoryDeferred = async {
            userDocRef.collection("memory_facts").get(Source.SERVER).await()
                .toObjects(CloudMemoryFact::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        val mistakesDeferred = async {
            userDocRef.collection("mistakes").get(Source.SERVER).await()
                .toObjects(CloudMistakeRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }
        buildBaselineFromCloud(
            uid = uid,
            cloudSyncVersion = cloudSyncVersion,
            cloudQuests = questsDeferred.await(),
            cloudSessions = sessionsDeferred.await(),
            cloudMissions = missionsDeferred.await(),
            cloudOpStats = opStatsDeferred.await(),
            cloudMemory = memoryDeferred.await(),
            cloudMistakes = mistakesDeferred.await()
        )
    }

    private suspend fun commitBatchedWrites(ops: List<BatchWriteOp>) {
        if (ops.isEmpty()) return
        for (chunk in ops.chunked(400)) {
            val batch = db.batch()
            for (op in chunk) {
                when (op) {
                    is BatchWriteOp.Set -> batch.set(op.ref, op.data)
                    is BatchWriteOp.Update -> batch.update(op.ref, op.data)
                }
            }
            batch.commit().await()
        }
    }

    private suspend fun pruneInactiveBackupSnapshot(user: DocumentReference, activeSnapshotId: String) {
        try {
            val cutoff = Date(System.currentTimeMillis() - 48 * 60 * 60 * 1000L)
            val oldSnapshot = user.collection("backup_snapshots")
                .whereLessThan("createdAt", cutoff).limit(2).get(Source.SERVER).await()
                .documents.firstOrNull { it.id != activeSnapshotId } ?: return
            val collections = listOf("quests", "sessions", "missions", "op_stats", "memory_facts", "mistakes")
            for (collection in collections) {
                val records = oldSnapshot.reference.collection(collection).get(Source.SERVER).await()
                for (chunk in records.documents.chunked(350)) {
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
            }
            oldSnapshot.reference.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Cleanup is opportunistic. Account deletion also removes staged backups.
        }
    }

    suspend fun getLocalOwnerMismatchUid(newUid: String): String? {
        val local = localDao.getProfileOnce() ?: return null
        return if (local.ownerUid.isNotBlank() && local.ownerUid != newUid) {
            cachedSyncSnapshot = null
            local.ownerUid
        } else {
            null
        }
    }

    suspend fun checkCloudBackup(): Result<UserCloudBackup?> {
        var docPath = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val snap = docRef.get(Source.SERVER).await()
            check(!snap.metadata.isFromCache && !snap.metadata.hasPendingWrites())
            if (snap.getBoolean("deletingAccount") == true && appContext != null &&
                DeletionRecovery.pending(appContext, uid)) {
                requireUserId()
                DeletionRecovery.accept(appContext, uid)
                if (auth.currentUser?.uid == uid) auth.signOut()
            }
            if (snap.exists() && snap.getBoolean("deletingAccount") != true && appContext != null &&
                DeletionRecovery.pending(appContext, uid)) {
                DeletionRecovery.forgetUnconfirmed(appContext, uid)
            }
            check(snap.getBoolean("deletingAccount") != true) { "Account deletion is in progress. Sign out to continue offline." }
            val backup = if (snap.exists()) {
                snap.toObject(UserCloudBackup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            Result.success(backup)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    internal val syncedRevision: Long? get() = cachedSyncSnapshot?.localRevision

    internal suspend fun backupIsCurrent(): Boolean {
        val snapshot = cachedSyncSnapshot ?: return false
        val profile = localDao.getProfileOnce() ?: return false
        return snapshot.uid == requireUserId() && profile.ownerUid == snapshot.uid &&
            snapshot.localRevision == profile.localRevision && !localDao.hasPendingCurrencyEvents()
    }

    internal suspend fun inspectSignIn(): Result<SignInInspection> = checkCloudBackup().mapCatching { cloud ->
        val local = localDao.getProfileOnce() ?: UserProfileEntity()
        val uid = requireUserId()
        check(local.ownerUid == uid)
        check(cloud == null || cloud.userId.isBlank() || cloud.userId == uid)
        val saved = checkpoint(uid)
        val inspection = inspectProgress(local, cloud, localDao.hasPendingCurrencyEvents())
        if (inspection.conflict == null || saved == null) return@mapCatching inspection
        val login = auth.currentUser?.metadata?.lastSignInTimestamp ?: 0L
        val active = DeviceSession.cached(uid, login)
        requireUserId()
        saved.reconcile(inspection, active?.generation, login)
    }.onFailure { if (it is CancellationException) throw it }

    suspend fun pushIncrementalBackupIfInSync(forceRefresh: Boolean = false): Result<CloudSyncSummary> {
        val uid = auth.currentUser?.uid
        val baseline = cachedSyncSnapshot?.takeIf { !uid.isNullOrBlank() && it.uid == uid }
            // Let the ViewModel recheck ownership and durable history before merging.
            ?: return Result.failure(CloudSyncVersionConflictException())
        val profile = localDao.getProfileOnce()
        if (profile != null &&
            profile.ownerUid == uid &&
            baseline.localRevision >= 0L &&
            profile.localRevision == baseline.localRevision &&
            !localDao.hasPendingCurrencyEvents()
        ) {
            // A quiet device can still be behind another phone or a server payout.
            val remote = checkCloudBackup().getOrElse { return Result.failure(it) }
                ?: return Result.failure(IllegalStateException("Cloud backup missing. Check your account before syncing."))
            if (remote.syncVersion != baseline.cloudSyncVersion || !isSameProgressSnapshot(profile, remote)) {
                cachedSyncSnapshot = null
                return Result.failure(CloudSyncVersionConflictException())
            }
            if (forceRefresh || profile.pendingSpendConflict || remote.pendingSpendConflict ||
                remote.sparkCoins != profile.sparkCoins.toLong() ||
                remote.sparkGems != profile.sparkGems.toLong() ||
                remote.heldCoins != profile.heldCoins.toLong() ||
                remote.heldGems != profile.heldGems.toLong()) {
                cachedSyncSnapshot = null
                return syncWithStrategy(CloudRestoreStrategy.MERGE_BOTH, remote.syncVersion)
            }
            return Result.success(
                CloudSyncSummary(
                    syncedAtMillis = System.currentTimeMillis(),
                    level = profile.level,
                    xp = profile.xp,
                    questCount = baseline.quests.size,
                    sessionCount = baseline.sessions.size,
                    restoredFromCloud = false,
                    heldCoins = profile.heldCoins,
                    heldGems = profile.heldGems,
                    heldReason = remote.heldReason,
                    refundDebtCoins = remote.refundDebtCoins.toInt(),
                    refundDebtGems = remote.refundDebtGems.toInt(),
                    overspendConflict = profile.pendingSpendConflict,
                    missionsSynced = baseline.missions.size,
                    mistakesSynced = baseline.mistakes.values.count { it.missCount > 0L }
                )
            )
        }
        val res = pushBackupToCloudInternal(
            expectedCloudVersion = baseline.cloudSyncVersion,
            preloadedBaseline = baseline
        )
        // Reinspect divergent saves in the account UI before resolving a stale upload.
        return res
    }

    suspend fun pushBackupToCloud(expectedCloudVersion: Long? = null): Result<CloudSyncSummary> =
        pushBackupToCloudInternal(expectedCloudVersion = expectedCloudVersion, preloadedBaseline = null)

    private suspend fun pushBackupToCloudInternal(
        expectedCloudVersion: Long? = null,
        preloadedBaseline: SubcollectionSyncSnapshot? = null,
        replaceRecords: Boolean = false,
        verifiedRoot: DocumentSnapshot? = null
    ): Result<CloudSyncSummary> = withContext(Dispatchers.Default) {
        pushBackupToCloudInternalInBackground(expectedCloudVersion, preloadedBaseline, replaceRecords, verifiedRoot)
    }

    private suspend fun pushBackupToCloudInternalInBackground(
        expectedCloudVersion: Long?,
        preloadedBaseline: SubcollectionSyncSnapshot?,
        replaceRecords: Boolean,
        verifiedRoot: DocumentSnapshot?
    ): Result<CloudSyncSummary> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val profile = requireNotNull(localDao.getProfileOnce())
            check(profile.ownerUid == uid) { "Open this account’s save before syncing." }

            val revisionSnapshot = profile.localRevision
            val unlocked = localDao.getAllUnlockedRewardsOnce().map { it.rewardId }.distinct()
            val chests = localDao.getAllClaimedChestsOnce().map { it.chestId }.distinct()
            val quests = localDao.getAllQuestProgressOnce()
            val missions = localDao.getAllMissionsOnce()
            val opStats = localDao.getAllOperationStatsOnce()
            val memoryFacts = localDao.getAllMemoryFactsOnce()
            val mistakes = localDao.getAllMistakesOnce()
            val pendingEvents = localDao.getPendingCurrencyEventsOnce()

            val userDocRef = db.collection("users").document(uid)
            path = userDocRef.path
            val payload = profile.toCloudBackup(uid = uid, unlockedIds = permanentInventory(unlocked).filterNot(::managedDeveloperItem), chestIds = chests)
            requireUserId()
            // A merge just verified this root. Use it only for preparing the diff.
            // The transaction below re-reads it before any change can go live.
            val existingBeforePush = verifiedRoot?.takeIf {
                !replaceRecords && it.reference == userDocRef && !it.metadata.isFromCache && !it.metadata.hasPendingWrites()
            } ?: userDocRef.get(Source.SERVER).await()
            check(existingBeforePush.getBoolean("deletingAccount") != true) { "Account deletion is in progress." }
            val observedVersion = if (existingBeforePush.exists()) {
                existingBeforePush.getLong("syncVersion") ?: 1L
            } else {
                0L
            }
            if (expectedCloudVersion != null && observedVersion != expectedCloudVersion) {
                throw CloudSyncVersionConflictException()
            }

            val cloudSnapshotId = existingBeforePush.getString("backupSnapshotId")
            val recordsRoot = backupRoot(userDocRef, cloudSnapshotId)
            val baseline = if (replaceRecords) SubcollectionSyncSnapshot(uid, observedVersion, quests = emptyMap(),
                sessions = emptyMap(), missions = emptyMap(), opStats = emptyMap(), memoryFacts = emptyMap(),
                mistakes = emptyMap()) else preloadedBaseline?.takeIf { it.uid == uid && it.cloudSyncVersion == observedVersion }
                ?: if (observedVersion == 0L) {
                    SubcollectionSyncSnapshot(
                        uid = uid,
                        cloudSyncVersion = 0L,
                        quests = emptyMap(),
                        sessions = emptyMap(),
                        missions = emptyMap(),
                        opStats = emptyMap(),
                        memoryFacts = emptyMap(),
                        mistakes = emptyMap()
                    )
                } else {
                    fetchSubcollectionSyncSnapshot(uid, recordsRoot, observedVersion)
                }

            val batchOps = mutableListOf<BatchWriteOp>()
            val nextQuestsMap = baseline.quests.toMutableMap()
            quests.forEach { q ->
                val safeNodeId = safeDocId(q.nodeId)
                val questModel = CloudQuestNode(
                    userId = uid,
                    nodeId = safeNodeId,
                    starsEarned = q.starsEarned.toLong(),
                    bestScore = q.bestScore.toLong(),
                    bestAccuracy = q.bestAccuracy.toLong(),
                    consecutiveFailures = q.consecutiveFailures.toLong(),
                    completedAtMillis = q.completedAtMillis
                )
                val existingQuest = baseline.quests[safeNodeId]
                if (existingQuest == null) {
                    batchOps.add(BatchWriteOp.Set(recordsRoot.collection("quests").document(safeNodeId), questModel.toCreateMap()))
                    nextQuestsMap[safeNodeId] = questModel
                } else if (!sameQuestState(existingQuest, questModel)) {
                    batchOps.add(BatchWriteOp.Update(recordsRoot.collection("quests").document(safeNodeId), questModel.toUpdateMap()))
                    nextQuestsMap[safeNodeId] = questModel
                }
            }

            // Game sessions are append-only. Timestamps can repeat or move backwards.
            val sessions = localDao.pendingSessionHistory(baseline.sessionCursor)
            val nextCursor = nextSessionCursor(baseline.sessionCursor, sessions)
            val additions = linkedMapOf<String, CloudSessionRecord>()
            sessions.forEach { s ->
                val sessionDocId = sessionDocIdFor(s.timestampMillis, s.mode)
                if (sessionDocId !in baseline.sessions && sessionDocId !in additions) {
                    val safeCorrect = s.correctCount.coerceAtLeast(0).toLong()
                    val safeWrong = s.wrongCount.coerceAtLeast(0).toLong()
                    val sessionModel = CloudSessionRecord(
                        userId = uid,
                        timestampMillis = s.timestampMillis,
                        epochDay = s.epochDay,
                        mode = s.mode,
                        difficulty = s.difficulty,
                        durationSeconds = s.durationSeconds.toLong(),
                        totalAnswered = safeCorrect + safeWrong,
                        correctCount = safeCorrect,
                        wrongCount = safeWrong,
                        accuracyPercent = s.accuracyPercent.toLong(),
                        score = s.score.toLong(),
                        qpm = s.qpm,
                        maxCombo = s.maxCombo.toLong(),
                        peakTier = s.peakTier.toLong(),
                        xpEarned = s.xpEarned.toLong(),
                        coinsEarned = s.coinsEarned.toLong(),
                        botName = s.botName,
                        botScore = s.botScore.toLong(),
                        wonBotMatch = s.wonBotMatch,
                        questNodeId = s.questNodeId
                    )
                    batchOps.add(BatchWriteOp.Set(recordsRoot.collection("sessions").document(sessionDocId), sessionModel.toCreateMap()))
                    additions[sessionDocId] = sessionModel
                }
            }

            val nextSessions = if (additions.isEmpty()) baseline.sessions else baseline.sessions + additions
            val nextMissionsMap = baseline.missions.toMutableMap()
            missions.forEach { m ->
                val safeMissionId = safeDocId(m.missionKey)
                val missionModel = CloudMissionRecord(
                    userId = uid,
                    missionKey = m.missionKey,
                    epochDay = m.epochDay,
                    periodType = m.periodType,
                    missionType = m.missionType,
                    title = m.title,
                    targetCount = m.targetCount.coerceAtLeast(1).toLong(),
                    currentCount = m.currentCount.coerceAtLeast(0).toLong(),
                    rewardCoins = m.rewardCoins.coerceAtLeast(0).toLong(),
                    rewardXp = m.rewardXp.coerceAtLeast(0).toLong(),
                    claimed = m.claimed
                )
                val existingMission = baseline.missions[safeMissionId]
                if (existingMission == null) {
                    batchOps.add(BatchWriteOp.Set(recordsRoot.collection("missions").document(safeMissionId), missionModel.toCreateMap()))
                    nextMissionsMap[safeMissionId] = missionModel
                } else if (!sameMissionState(existingMission, missionModel)) {
                    batchOps.add(BatchWriteOp.Update(recordsRoot.collection("missions").document(safeMissionId), missionModel.toUpdateMap()))
                    nextMissionsMap[safeMissionId] = missionModel
                }
            }

            val nextOpStatsMap = baseline.opStats.toMutableMap()
            opStats.forEach { stat ->
                val safeOpId = safeDocId(stat.operation)
                val statModel = CloudOperationStat(
                    userId = uid,
                    operation = safeOpId,
                    totalAttempts = stat.totalAttempts.toLong(),
                    correctAttempts = stat.correctAttempts.toLong(),
                    totalResponseMs = stat.totalResponseMs
                )
                val existingStat = baseline.opStats[safeOpId]
                if (existingStat == null) {
                    batchOps.add(BatchWriteOp.Set(recordsRoot.collection("op_stats").document(safeOpId), statModel.toCreateMap()))
                    nextOpStatsMap[safeOpId] = statModel
                } else if (!sameOpStatState(existingStat, statModel)) {
                    batchOps.add(BatchWriteOp.Update(recordsRoot.collection("op_stats").document(safeOpId), statModel.toUpdateMap()))
                    nextOpStatsMap[safeOpId] = statModel
                }
            }

            val nextMemoryFactsMap = baseline.memoryFacts.toMutableMap()
            memoryFacts.forEach { fact ->
                val safeFactId = deterministicHashId("f", fact.factKey)
                val factModel = CloudMemoryFact(
                    userId = uid,
                    factKey = fact.factKey,
                    deckId = fact.deckId,
                    attempts = fact.attempts.toLong(),
                    correct = fact.correct.toLong(),
                    streak = fact.streak.toLong(),
                    avgResponseMs = fact.avgResponseMs,
                    bestResponseMs = fact.bestResponseMs,
                    nextReviewAtMillis = fact.nextReviewAtMillis,
                    lastPracticedMillis = fact.lastPracticedMillis
                )
                val existingFact = baseline.memoryFacts[safeFactId]
                if (existingFact == null) {
                    batchOps.add(BatchWriteOp.Set(recordsRoot.collection("memory_facts").document(safeFactId), factModel.toCreateMap()))
                    nextMemoryFactsMap[safeFactId] = factModel
                } else if (!sameMemoryFactState(existingFact, factModel)) {
                    batchOps.add(BatchWriteOp.Update(recordsRoot.collection("memory_facts").document(safeFactId), factModel.toUpdateMap()))
                    nextMemoryFactsMap[safeFactId] = factModel
                }
            }

            // Missing a question again resets the notebook, but the one-time reward key
            // survives. Keep that evidence independent of the current redemption streak.
            val earnedMasteries = if (mistakes.isEmpty()) emptySet() else
                localDao.getAllClaimedRewardKeysOnce().asSequence()
                    .map { it.claimKey }.filter { it.startsWith("mastery:") }
                    .map { it.removePrefix("mastery:") }.toSet()
            val nextMistakesMap = baseline.mistakes.toMutableMap()
            mistakes.forEach { mistake ->
                val safeMistakeId = deterministicHashId("m", mistake.expression)
                val mistakeModel = CloudMistakeRecord(
                    userId = uid,
                    mistakeId = safeMistakeId,
                    expression = mistake.expression,
                    correctAnswer = mistake.correctAnswer.toLong(),
                    lastWrongAnswer = mistake.lastWrongAnswer,
                    hint = mistake.hint,
                    operation = mistake.operation,
                    missCount = mistake.missCount.coerceAtLeast(0).toLong(),
                    redemptionStreak = mistake.redemptionStreak.toLong(),
                    mastered = mistake.mastered,
                    masteryEarned = mistake.expression in earnedMasteries ||
                        baseline.mistakes[safeMistakeId]?.masteryEarned == true,
                    lastMissedMillis = mistake.lastMissedMillis
                )
                val existingMistake = baseline.mistakes[safeMistakeId]
                if (existingMistake == null) {
                    batchOps.add(BatchWriteOp.Set(recordsRoot.collection("mistakes").document(safeMistakeId), mistakeModel.toCreateMap()))
                    nextMistakesMap[safeMistakeId] = mistakeModel
                } else if (!sameMistakeState(existingMistake, mistakeModel)) {
                    batchOps.add(BatchWriteOp.Update(recordsRoot.collection("mistakes").document(safeMistakeId), mistakeModel.toUpdateMap()))
                    nextMistakesMap[safeMistakeId] = mistakeModel
                }
            }

            check(localDao.getProfileOnce() == profile) { "Device progress changed. Please sync again." }

            // Small backups commit records and the version together. Large saves stage
            // a complete copy so that a failed or competing upload cannot change the live backup.
            val stagedSnapshotId = if (replaceRecords || batchOps.size > 200) UUID.randomUUID().toString() else null
            val stagedRoot = stagedSnapshotId?.let { backupRoot(userDocRef, it) }
            if (stagedRoot != null) {
                path = stagedRoot.path
                stagedRoot.set(mapOf("createdAt" to FieldValue.serverTimestamp())).await()
                val stagedWrites = buildList {
                    fun <T> addRecords(collection: String, records: Map<String, T>, createMap: (T) -> Map<String, Any>) {
                        records.forEach { (id, record) ->
                            add(BatchWriteOp.Set(stagedRoot.collection(collection).document(id), createMap(record)))
                        }
                    }
                    addRecords("quests", nextQuestsMap, CloudQuestNode::toCreateMap)
                    addRecords("sessions", nextSessions, CloudSessionRecord::toCreateMap)
                    addRecords("missions", nextMissionsMap, CloudMissionRecord::toCreateMap)
                    addRecords("op_stats", nextOpStatsMap, CloudOperationStat::toCreateMap)
                    addRecords("memory_facts", nextMemoryFactsMap, CloudMemoryFact::toCreateMap)
                    addRecords("mistakes", nextMistakesMap, CloudMistakeRecord::toCreateMap)
                }
                commitBatchedWrites(stagedWrites)
            }

            path = userDocRef.path
            requireUserId()
            check(localDao.getProfileOnce() == profile) { "Device progress changed. Please sync again." }
            val committedVersion = db.runTransaction { transaction ->
                requireUserId()
                val existing = transaction.get(userDocRef)
                check(existing.getBoolean("deletingAccount") != true) { "Account deletion is in progress." }
                val version = if (existing.exists()) existing.getLong("syncVersion") ?: 1L else 0L
                if (version != observedVersion || existing.getString("backupSnapshotId") != cloudSnapshotId) {
                    throw CloudSyncVersionConflictException()
                }
                val nextVersion = version + 1L
                val nextPayload = payload.copy(syncVersion = nextVersion)
                val snapshotUpdate = (stagedSnapshotId ?: cloudSnapshotId)?.let {
                    mapOf("backupSnapshotId" to it, "backupSnapshotVersion" to nextVersion)
                }.orEmpty()
                if (stagedRoot == null) {
                    batchOps.forEach { op ->
                        when (op) {
                            is BatchWriteOp.Set -> transaction.set(op.ref, op.data)
                            is BatchWriteOp.Update -> transaction.update(op.ref, op.data)
                        }
                    }
                }
                if (existing.exists()) {
                    val serverFreezes = existing.getLong("streakFreezes") ?: 1L
                    val update = nextPayload.toUpdateMap(maxAllowedStreakFreezes = serverFreezes) + snapshotUpdate
                    if (canReuseBackupVersion(existing.data, update,
                            replaceRecords || stagedRoot != null || batchOps.isNotEmpty() || pendingEvents.isNotEmpty())) {
                        return@runTransaction version
                    }
                    transaction.update(userDocRef, update)
                } else {
                    transaction.set(userDocRef, nextPayload.toCreateMap() + snapshotUpdate)
                }
                nextVersion
            }.await()

            requireUserId()
            cachedSyncSnapshot = null
            val walletOutcome = uploadWalletEventsChunked(pendingEvents, committedVersion, revisionSnapshot, unlocked)
            requireUserId()
            val postSyncRevision = localDao.getProfileOnce()?.localRevision
            cachedSyncSnapshot = if (walletOutcome.reconciledCleanly && postSyncRevision == revisionSnapshot) {
                SubcollectionSyncSnapshot(
                    uid = uid,
                    cloudSyncVersion = committedVersion,
                    localRevision = postSyncRevision,
                    sessionCursor = nextCursor,
                    quests = nextQuestsMap,
                    sessions = nextSessions,
                    missions = nextMissionsMap,
                    opStats = nextOpStatsMap,
                    memoryFacts = nextMemoryFactsMap,
                    mistakes = nextMistakesMap
                )
            } else {
                null
            }

            // A concurrent edit invalidates the fast path, not the successful
            // backup. Only mark the revision actually committed, never a later edit.
            if (postSyncRevision != null && postSyncRevision >= revisionSnapshot) {
                recordCheckpoint(uid, committedVersion, revisionSnapshot, profile.xp)
            }
            if (stagedSnapshotId != null) pruneInactiveBackupSnapshot(userDocRef, stagedSnapshotId)

            Result.success(
                CloudSyncSummary(
                    syncedAtMillis = System.currentTimeMillis(),
                    level = profile.level,
                    xp = profile.xp,
                    questCount = quests.size,
                    sessionCount = nextCursor.count,
                    restoredFromCloud = false,
                    heldCoins = walletOutcome.heldCoins,
                    heldGems = walletOutcome.heldGems,
                    refundDebtCoins = walletOutcome.refundDebtCoins,
                    refundDebtGems = walletOutcome.refundDebtGems,
                    heldReason = walletOutcome.heldReason,
                    overspendConflict = walletOutcome.overspendConflict,
                    conflictingSpends = walletOutcome.conflictingSpends,
                    missionsSynced = missions.size,
                    mistakesSynced = mistakes.count { it.missCount > 0 }
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun syncWithStrategy(
        strategy: CloudRestoreStrategy,
        expectedVersion: Long? = null,
        selectedDevice: UserProfileEntity? = null
    ): Result<CloudSyncSummary> = withContext(Dispatchers.Default) {
        syncWithStrategyInBackground(strategy, expectedVersion, selectedDevice)
    }

    private suspend fun syncWithStrategyInBackground(
        strategy: CloudRestoreStrategy,
        expectedVersion: Long?,
        selectedDevice: UserProfileEntity?
    ): Result<CloudSyncSummary> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val userDocRef = db.collection("users").document(uid)
            path = userDocRef.path

            val deviceAtStart = localDao.getProfileOnce() ?: UserProfileEntity()
            check(deviceAtStart.ownerUid == uid)
            if (selectedDevice != null && deviceAtStart != selectedDevice) throw CloudSyncVersionConflictException()

            val cloudSnap = userDocRef.get(Source.SERVER).await()
            check(!cloudSnap.metadata.isFromCache && !cloudSnap.metadata.hasPendingWrites())
            check(cloudSnap.getBoolean("deletingAccount") != true) { "Account deletion is in progress. Sign out to continue offline." }
            val cloud = if (cloudSnap.exists()) {
                cloudSnap.toObject(UserCloudBackup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null

            check(cloud == null || cloud.userId.isBlank() || cloud.userId == uid)
            if (expectedVersion != null && cloud?.syncVersion != expectedVersion) throw CloudSyncVersionConflictException()
            if (cloud == null) {
                return pushBackupToCloud(expectedCloudVersion = 0L)
            }

            val fetchGameplayCollections = strategy != CloudRestoreStrategy.OVERWRITE_CLOUD_WITH_LOCAL
            val recordsRoot = backupRoot(userDocRef, cloudSnap.getString("backupSnapshotId"))
            val (
                cloudQuests,
                cloudSessions,
                cloudMissions,
                cloudOpStats,
                cloudMemory,
                cloudMistakes,
                cloudReceiptsSnap,
                cloudEventsSnap
            ) = coroutineScope {
                val questsDeferred = async {
                    if (!fetchGameplayCollections) emptyList()
                    else recordsRoot.collection("quests").get(Source.SERVER).await()
                        .toObjects(CloudQuestNode::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                val sessionsDeferred = async {
                    if (!fetchGameplayCollections) emptyList()
                    else recordsRoot.collection("sessions").get(Source.SERVER).await()
                        .toObjects(CloudSessionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                val missionsDeferred = async {
                    if (!fetchGameplayCollections) emptyList()
                    else recordsRoot.collection("missions").get(Source.SERVER).await()
                        .toObjects(CloudMissionRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                val opStatsDeferred = async {
                    if (!fetchGameplayCollections) emptyList()
                    else recordsRoot.collection("op_stats").get(Source.SERVER).await()
                        .toObjects(CloudOperationStat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                val memoryDeferred = async {
                    if (!fetchGameplayCollections) emptyList()
                    else recordsRoot.collection("memory_facts").get(Source.SERVER).await()
                        .toObjects(CloudMemoryFact::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                val mistakesDeferred = async {
                    if (!fetchGameplayCollections) emptyList()
                    else recordsRoot.collection("mistakes").get(Source.SERVER).await()
                        .toObjects(CloudMistakeRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                val receiptsDeferred = async {
                    userDocRef.collection("receipts").get(Source.SERVER).await()
                }
                val eventsDeferred = async {
                    userDocRef.collection("currency_events").get(Source.SERVER).await()
                }
                CloudCollectionsFetch(
                    questsDeferred.await(),
                    sessionsDeferred.await(),
                    missionsDeferred.await(),
                    opStatsDeferred.await(),
                    memoryDeferred.await(),
                    mistakesDeferred.await(),
                    receiptsDeferred.await(),
                    eventsDeferred.await()
                )
            }
            val cloudReceipts = cloudReceiptsSnap.documents.map { doc ->
                val isRefunded = doc.getBoolean("refunded") == true || doc.getString("status") == "REFUNDED"
                CreditedPurchaseEntity(
                    tokenHash = doc.id,
                    productId = doc.getString("productId") ?: "",
                    coinsCredited = ((doc.getLong("coinsAdded") ?: 0L) - (doc.getLong("coinsRefunded") ?: 0L)).toInt().coerceAtLeast(0),
                    gemsCredited = ((doc.getLong("gemsAdded") ?: 0L) - (doc.getLong("gemsRefunded") ?: 0L)).toInt().coerceAtLeast(0),
                    purchaseState = if (isRefunded) "REFUNDED" else "VERIFIED"
                )
            }
            val cloudEvents = cloudEventsSnap.documents.mapNotNull { doc ->
                val eventId = doc.getString("eventId") ?: doc.id
                if (eventId.isBlank()) null else {
                    CurrencyChangeEventEntity(
                        eventId = eventId,
                        direction = doc.getString("direction") ?: "EARN",
                        sourceType = doc.getString("sourceType") ?: "UNKNOWN",
                        sourceId = doc.getString("sourceId") ?: "",
                        claimKey = doc.getString("claimKey"),
                        coinsDelta = (doc.getLong("coinsDelta") ?: 0L).toInt().coerceAtLeast(0),
                        gemsDelta = (doc.getLong("gemsDelta") ?: 0L).toInt().coerceAtLeast(0),
                        epochDay = doc.getLong("epochDay") ?: 0L,
                        createdAtMillis = doc.getLong("createdAtMillis") ?: 0L,
                        metadataJson = doc.getString("metadataJson") ?: "{}",
                        syncStatus = doc.getString("syncStatus") ?: "ACCEPTED"
                    )
                }
            }

            val localProfile = requireNotNull(localDao.getProfileOnce())
            check(localProfile.ownerUid == uid)
            if (selectedDevice != null && localProfile != selectedDevice) throw CloudSyncVersionConflictException()
            val localUnlocked = permanentInventory(localDao.getAllUnlockedRewardsOnce().map { it.rewardId })
            val localChests = localDao.getAllClaimedChestsOnce().map { it.chestId }.toSet()
            val localQuests = localDao.getAllQuestProgressOnce().associateBy { it.nodeId }
            val localSessions = localDao.getAllSessionsOnce()
            val localMissions = localDao.getAllMissionsOnce()
            val localOpStats = localDao.getAllOperationStatsOnce()
            val localMemory = localDao.getAllMemoryFactsOnce()
            val localMistakes = localDao.getAllMistakesOnce()
            val localCredited = localDao.getAllCreditedPurchasesOnce()
            val localPendingEvents = localDao.getPendingCurrencyEventsOnce()
            val localClaimedKeys = localDao.getAllClaimedRewardKeysOnce()

            val cloudEventIds = cloudEvents.mapTo(HashSet()) { it.eventId }
            val unconfirmedEvents = localPendingEvents.filterNot { it.eventId in cloudEventIds }
            val freshDevice = !localProfile.onboardingCompleted && !localProfile.hasProgress() &&
                localPendingEvents.isEmpty() && localSessions.isEmpty() && localQuests.isEmpty() &&
                localMemory.isEmpty() && localMistakes.isEmpty() && localChests.isEmpty()
            val baseProfile = when (strategy) {
                CloudRestoreStrategy.USE_CLOUD -> cloud.toLocalProfile(localProfile, uid)
                CloudRestoreStrategy.MERGE_BOTH -> if (freshDevice) cloud.toLocalProfile(localProfile, uid)
                    else {
                        val saved = checkpoint(uid)
                        val duelXp = if (saved != null && cloud.rivalRewardVersion == cloud.syncVersion &&
                            cloud.syncVersion > saved.version && localProfile.xp > saved.xp && saved.xp >= 0) {
                            val login = auth.currentUser?.metadata?.lastSignInTimestamp ?: 0L
                            val receipts = cloudEventsSnap.documents.mapNotNull { doc ->
                                if (doc.getString("sourceType") != "RIVALS_REWARD" ||
                                    doc.getString("userId") != uid || doc.getString("syncStatus") != "ACCEPTED" ||
                                    doc.getString("eventId") != doc.id || doc.getString("direction") != "EARN") null
                                else doc.id to (doc.getLong("xpAdded") ?: 0L)
                            }.toMap()
                            saved.unmergedDuelXp(localProfile, cloud, DeviceSession.cached(uid, login)?.generation,
                                receipts, localDao.appliedRivalEventIds().toSet())
                        } else 0
                        mergeProfiles(localProfile, cloud, uid, unconfirmedEvents, duelXp)
                    }
                CloudRestoreStrategy.OVERWRITE_CLOUD_WITH_LOCAL -> localProfile.copy(ownerUid = uid)
            }

            val developer = com.example.BuildConfig.DEVELOPER_FEATURES
            val access = if (developer) {
                WorkerApiClient.callFunction(baseUrl = workerBaseUrl, functionName = "developerCode",
                    payload = mapOf("action" to "restore", "previewCompanions" to
                        GameCatalog.mascots.map { it.id }.filter { it.startsWith("mascot_dev_") }),
                    auth = auth, expectedUid = uid).also { requireUserId() }
            } else null
            val approved = access?.get("characters") == true
            val managed = if (approved) developerInventory(access?.get("kits") as List<*>,
                (GameCatalog.mascots.map { it.id } + GameCatalog.rewards.map { it.id }).toSet()) else emptySet()
            val testerItems = if (approved) cloud.testerRewardIds + managed else emptyList()
            val removedUnlocks = revokedPurchaseItems(cloudEvents, unconfirmedEvents, testerItems)
            val cloudInventory = permanentInventory(cloud.unlockedRewardIds).filterNot(::managedDeveloperItem).toSet() + testerItems
            val mergedUnlockedIds = (if (strategy == CloudRestoreStrategy.USE_CLOUD) {
                cloudInventory
            } else {
                localUnlocked.filterNot(::managedDeveloperItem).toSet() + cloudInventory
            }) - removedUnlocks

            val mergedProfile = applyCloudRevocations(baseProfile, cloud, cloudEvents, unconfirmedEvents, removedUnlocks)
            val mergedChestIds = when (strategy) {
                CloudRestoreStrategy.USE_CLOUD -> cloud.claimedChestIds.toSet()
                CloudRestoreStrategy.MERGE_BOTH -> localChests + cloud.claimedChestIds
                CloudRestoreStrategy.OVERWRITE_CLOUD_WITH_LOCAL -> localChests
            }

            val mergedQuestsMap = LinkedHashMap<String, QuestProgressEntity>()
            if (strategy != CloudRestoreStrategy.USE_CLOUD) mergedQuestsMap.putAll(localQuests)
            cloudQuests.forEach { cq ->
                val nodeId = cq.nodeId.ifBlank { cq.id }
                val incoming = QuestProgressEntity(
                    nodeId = nodeId,
                    starsEarned = cq.starsEarned.toInt(),
                    bestScore = cq.bestScore.toInt(),
                    bestAccuracy = cq.bestAccuracy.toInt(),
                    completedAtMillis = cq.completedAtMillis,
                    consecutiveFailures = cq.consecutiveFailures.toInt()
                )
                val existing = mergedQuestsMap[nodeId]
                mergedQuestsMap[nodeId] = if (existing == null) incoming else QuestProgressEntity(
                    nodeId = nodeId,
                    starsEarned = maxOf(existing.starsEarned, incoming.starsEarned),
                    bestScore = maxOf(existing.bestScore, incoming.bestScore),
                    bestAccuracy = maxOf(existing.bestAccuracy, incoming.bestAccuracy),
                    completedAtMillis = maxOf(existing.completedAtMillis, incoming.completedAtMillis),
                    consecutiveFailures = if (maxOf(existing.starsEarned, incoming.starsEarned) > 0) 0
                        else maxOf(existing.consecutiveFailures, incoming.consecutiveFailures)
                )
            }

            val mergedSessions = if (strategy == CloudRestoreStrategy.USE_CLOUD) mutableListOf() else localSessions.toMutableList()
            val existingSessionKeys = mergedSessions.map { sessionDocIdFor(it.timestampMillis, it.mode) }.toMutableSet()
            cloudSessions.forEach { cs ->
                val key = sessionDocIdFor(cs.timestampMillis, cs.mode)
                if (existingSessionKeys.add(key)) {
                    mergedSessions.add(
                        SessionHistoryEntity(
                            timestampMillis = cs.timestampMillis,
                            epochDay = cs.epochDay,
                            mode = cs.mode,
                            difficulty = cs.difficulty,
                            durationSeconds = cs.durationSeconds.toInt(),
                            totalAnswered = cs.totalAnswered.toInt(),
                            correctCount = cs.correctCount.toInt(),
                            wrongCount = cs.wrongCount.toInt(),
                            accuracyPercent = cs.accuracyPercent.toInt(),
                            score = cs.score.toInt(),
                            qpm = cs.qpm,
                            maxCombo = cs.maxCombo.toInt(),
                            peakTier = cs.peakTier.toInt(),
                            xpEarned = cs.xpEarned.toInt(),
                            coinsEarned = cs.coinsEarned.toInt(),
                            botName = cs.botName,
                            botScore = cs.botScore.toInt(),
                            wonBotMatch = cs.wonBotMatch,
                            questNodeId = cs.questNodeId
                        )
                    )
                }
            }

            val missionsMap = LinkedHashMap<String, DailyMissionEntity>()
            if (strategy != CloudRestoreStrategy.USE_CLOUD) localMissions.forEach { missionsMap[it.missionKey] = it }
            cloudMissions.forEach { cm ->
                val key = cm.missionKey.ifBlank { cm.id }
                val incoming = DailyMissionEntity(
                    missionKey = key,
                    epochDay = cm.epochDay,
                    periodType = cm.periodType,
                    missionType = cm.missionType,
                    title = cm.title,
                    targetCount = cm.targetCount.toInt().coerceAtLeast(1),
                    currentCount = cm.currentCount.toInt().coerceAtLeast(0),
                    rewardCoins = cm.rewardCoins.toInt().coerceAtLeast(0),
                    rewardXp = cm.rewardXp.toInt().coerceAtLeast(0),
                    claimed = cm.claimed
                )
                val existing = missionsMap[key]
                missionsMap[key] = if (existing == null) incoming else existing.copy(
                    currentCount = maxOf(existing.currentCount, incoming.currentCount),
                    claimed = existing.claimed || incoming.claimed
                )
            }

            val opStatsMap = LinkedHashMap<String, OperationStatEntity>()
            if (strategy != CloudRestoreStrategy.USE_CLOUD) localOpStats.forEach { opStatsMap[it.operation] = it }
            cloudOpStats.forEach { cs ->
                val op = cs.operation.ifBlank { cs.id }
                val incoming = OperationStatEntity(
                    operation = op,
                    totalAttempts = cs.totalAttempts.toInt(),
                    correctAttempts = cs.correctAttempts.toInt(),
                    totalResponseMs = cs.totalResponseMs
                )
                val existing = opStatsMap[op]
                opStatsMap[op] = if (existing == null || incoming.totalAttempts > existing.totalAttempts) incoming else existing
            }

            val memoryMap = LinkedHashMap<String, MemoryFactEntity>()
            if (strategy != CloudRestoreStrategy.USE_CLOUD) localMemory.forEach { memoryMap[it.factKey] = it }
            cloudMemory.forEach { cf ->
                val incoming = MemoryFactEntity(
                    factKey = cf.factKey,
                    deckId = cf.deckId,
                    attempts = cf.attempts.toInt(),
                    correct = cf.correct.toInt(),
                    streak = cf.streak.toInt(),
                    avgResponseMs = cf.avgResponseMs,
                    bestResponseMs = cf.bestResponseMs,
                    nextReviewAtMillis = cf.nextReviewAtMillis,
                    lastPracticedMillis = cf.lastPracticedMillis
                )
                val existing = memoryMap[cf.factKey]
                memoryMap[cf.factKey] = if (existing == null || incoming.lastPracticedMillis > existing.lastPracticedMillis) incoming else existing
            }

            val mistakeMap = LinkedHashMap<String, MistakeRecordEntity>()
            if (strategy != CloudRestoreStrategy.USE_CLOUD) localMistakes.forEach { mistakeMap[it.expression] = it }
            cloudMistakes.forEach { cm ->
                val incoming = MistakeRecordEntity(
                    expression = cm.expression,
                    correctAnswer = cm.correctAnswer.toInt(),
                    lastWrongAnswer = cm.lastWrongAnswer,
                    hint = cm.hint,
                    operation = cm.operation,
                    missCount = cm.missCount.toInt().coerceAtLeast(0),
                    redemptionStreak = cm.redemptionStreak.toInt(),
                    mastered = cm.mastered,
                    lastMissedMillis = cm.lastMissedMillis
                )
                val existing = mistakeMap[cm.expression]
                mistakeMap[cm.expression] = if (existing == null) incoming else mergeMistake(existing, incoming)
            }

            val mergedCreditedPurchases = restorePlayReceipts(
                localCredited, cloudReceipts, useCloud = strategy == CloudRestoreStrategy.USE_CLOUD
            )

            val eventsMap = LinkedHashMap<String, CurrencyChangeEventEntity>()
            cloudEvents.forEach { eventsMap[it.eventId] = it }
            if (strategy != CloudRestoreStrategy.USE_CLOUD) {
                localPendingEvents.forEach { if (!eventsMap.containsKey(it.eventId)) eventsMap[it.eventId] = it }
            }

            val claimKeySet = linkedSetOf<ClaimedRewardKeyEntity>()
            if (strategy != CloudRestoreStrategy.USE_CLOUD) {
                val returnedKeys = removedUnlocks.mapTo(hashSetOf()) { "unlock:$it" }
                localClaimedKeys.filterTo(claimKeySet) { it.claimKey !in returnedKeys }
            }
            eventsMap.values.forEach { ev ->
                if (!ev.claimKey.isNullOrBlank() && (ev.syncStatus == "ACCEPTED" || ev.syncStatus == "PENDING")) {
                    claimKeySet.add(ClaimedRewardKeyEntity(ev.claimKey))
                }
            }

            // Validate server wallet BEFORE replacing local device data when choosing USE_CLOUD
            val preCheckedWallet = if (strategy == CloudRestoreStrategy.USE_CLOUD) {
                uploadWalletEventsChunked(emptyList(), cloud.syncVersion)
            } else {
                null
            }
            preCheckedWallet?.resolvedRewardIds?.forEach { id ->
                val old = eventsMap[id] ?: return@forEach
                if (old.syncStatus == "HELD" && old.direction == "EARN") {
                    eventsMap[id] = if (id in preCheckedWallet.duplicateEventIds)
                        old.copy(syncStatus = "DUPLICATE_IGNORED", coinsDelta = 0, gemsDelta = 0)
                    else old.copy(syncStatus = "ACCEPTED")
                }
            }
            val effectiveMergedProfile = if (preCheckedWallet != null) {
                mergedProfile.copy(
                    sparkCoins = preCheckedWallet.serverSparkCoins,
                    sparkGems = preCheckedWallet.serverSparkGems,
                    purchasedCoinsSynced = preCheckedWallet.serverPurchasedCoins,
                    purchasedGemsSynced = preCheckedWallet.serverPurchasedGems,
                    earnedCoins = preCheckedWallet.serverEarnedCoins,
                    spentCoins = preCheckedWallet.serverSpentCoins,
                    earnedGems = preCheckedWallet.serverEarnedGems,
                    spentGems = preCheckedWallet.serverSpentGems,
                    heldCoins = preCheckedWallet.heldCoins,
                    heldGems = preCheckedWallet.heldGems,
                    heldReason = preCheckedWallet.heldReason,
                    pendingSpendConflict = preCheckedWallet.overspendConflict
                )
            } else {
                mergedProfile
            }

            requireUserId()
            val latestCloud = userDocRef.get(Source.SERVER).await()
            if (latestCloud.metadata.isFromCache || latestCloud.metadata.hasPendingWrites() || !latestCloud.exists() || latestCloud.getBoolean("deletingAccount") == true ||
                listOf("syncVersion", "backupSnapshotId").any { latestCloud.get(it) != cloudSnap.get(it) } ||
                (preCheckedWallet == null && latestCloud.get("updatedAt") != cloudSnap.get("updatedAt")) ||
                (preCheckedWallet != null && (latestCloud.getLong("purchasedCoins") != preCheckedWallet.serverPurchasedCoins.toLong() ||
                    latestCloud.getLong("purchasedGems") != preCheckedWallet.serverPurchasedGems.toLong()))) {
                throw CloudSyncVersionConflictException()
            }
            requireUserId()
            // A replacement can change row identities even if subsequent upload fails.
            cachedSyncSnapshot = null
            val restored = localDao.replaceAllDataAtomically(
                expectedProfile = if (strategy == CloudRestoreStrategy.USE_CLOUD) deviceAtStart else localProfile,
                profile = effectiveMergedProfile.copy(id = 1, ownerUid = uid, onboardingCompleted = true),
                sessions = mergedSessions.sortedByDescending { it.timestampMillis },
                questProgress = mergedQuestsMap.values.toList(),
                unlockedRewards = withDeveloperPreviews(mergedUnlockedIds, approved).map { UnlockedRewardEntity(it) },
                claimedChests = mergedChestIds.map { ClaimedChestEntity(it) },
                dailyMissions = missionsMap.values.toList(),
                operationStats = opStatsMap.values.toList(),
                memoryFacts = memoryMap.values.toList(),
                mistakes = mistakeMap.values.toList(),
                creditedPurchases = mergedCreditedPurchases,
                currencyEvents = eventsMap.values.toList(),
                claimedRewardKeys = claimKeySet.distinctBy { it.claimKey }
            )

            check(restored) { "Device progress changed while loading the backup. Please sync again." }
            repository.ensureMissions()
            val postRestoreRevision = localDao.getProfileOnce()?.localRevision ?: -1L
            val loadedCloudBaseline = buildBaselineFromCloud(
                uid = uid,
                cloudSyncVersion = cloud.syncVersion,
                cloudQuests = cloudQuests,
                cloudSessions = cloudSessions,
                cloudMissions = cloudMissions,
                cloudOpStats = cloudOpStats,
                cloudMemory = cloudMemory,
                cloudMistakes = cloudMistakes
            ).copy(localRevision = postRestoreRevision)
            if (strategy == CloudRestoreStrategy.MERGE_BOTH || strategy == CloudRestoreStrategy.OVERWRITE_CLOUD_WITH_LOCAL) {
                val pushRes = pushBackupToCloudInternal(
                    expectedCloudVersion = cloud.syncVersion,
                    preloadedBaseline = if (strategy == CloudRestoreStrategy.MERGE_BOTH) loadedCloudBaseline else null,
                    replaceRecords = strategy == CloudRestoreStrategy.OVERWRITE_CLOUD_WITH_LOCAL,
                    verifiedRoot = latestCloud
                )
                return pushRes.map { it.copy(restoredFromCloud = strategy == CloudRestoreStrategy.MERGE_BOTH) }
            }

            val walletCheck = requireNotNull(preCheckedWallet)
            cachedSyncSnapshot = loadedCloudBaseline
            recordCheckpoint(uid, cloud.syncVersion, postRestoreRevision, effectiveMergedProfile.xp)
            Result.success(
                CloudSyncSummary(
                    syncedAtMillis = System.currentTimeMillis(),
                    level = effectiveMergedProfile.level,
                    xp = mergedProfile.xp,
                    questCount = mergedQuestsMap.size,
                    sessionCount = mergedSessions.size,
                    restoredFromCloud = true,
                    heldCoins = walletCheck.heldCoins,
                    heldGems = walletCheck.heldGems,
                    refundDebtCoins = walletCheck.refundDebtCoins,
                    refundDebtGems = walletCheck.refundDebtGems,
                    heldReason = walletCheck.heldReason,
                    overspendConflict = walletCheck.overspendConflict,
                    conflictingSpends = walletCheck.conflictingSpends,
                    missionsSynced = missionsMap.size,
                    mistakesSynced = mistakeMap.values.count { it.missCount > 0 }
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    internal suspend fun redeemDeveloperCode(code: String): String {
        check(com.example.BuildConfig.DEVELOPER_FEATURES)
        val uid = requireUserId()
        if (!backupIsCurrent()) throw WorkerApiException("failed-precondition", "Sync first.")
        val result = WorkerApiClient.callFunction(baseUrl = workerBaseUrl, functionName = "developerCode",
            payload = mapOf("code" to code, "requestId" to UUID.randomUUID().toString()), auth = auth, expectedUid = uid)
        requireUserId()
        return when (result["status"]) {
            "gems" -> "100 test gems credited."
            "character" -> GameCatalog.mascots.find { it.id == result["id"] }?.let { "${it.name} unlocked in Studio." }
                ?: "Character saved. Install a developer build with this character."
            else -> ""
        }
    }

    internal suspend fun loadGifts(claim: InboxGift?): GiftReply {
        val uid = requireUserId()
        if (!backupIsCurrent()) throw WorkerApiException("failed-precondition", "Sync before collecting.")
        val payload = if (claim == null) emptyMap() else {
            check(claim.claimable)
            mapOf("claimId" to claim.id, "revision" to claim.revision)
        }
        val response = WorkerApiClient.callFunction(
            baseUrl = workerBaseUrl, functionName = "giftInbox",
            payload = payload, auth = auth, expectedUid = uid
        )
        requireUserId()
        check(localDao.getProfileOnce()?.ownerUid == uid)
        val applied = localDao.appliedGiftIds().toSet()
        requireUserId()
        return giftReply(response, applied, android.os.SystemClock.elapsedRealtime())
    }

    internal suspend fun redeemPublicCode(code: String): PublicRedemption {
        val uid = requireUserId()
        if (!backupIsCurrent()) throw WorkerApiException("failed-precondition", "Sync before redeeming.")
        val response = WorkerApiClient.callFunction(
            baseUrl = workerBaseUrl, functionName = "redeemCode",
            payload = mapOf("code" to code), auth = auth, expectedUid = uid
        )
        requireUserId()
        return publicRedemption(response)
    }

    suspend fun resolveOverspendConflict(revertEventIds: List<String>): Result<CloudSyncSummary> {
        return try {
            val uid = requireUserId()
            check(localDao.getProfileOnce()?.ownerUid == uid) { "Open this account’s save before syncing." }
            val payload = hashMapOf("revertEventIds" to revertEventIds)
            val map = WorkerApiClient.callFunction(
                baseUrl = workerBaseUrl,
                functionName = "syncCloudWallet",
                payload = payload,
                auth = auth,
                expectedUid = accountUid
            )
            requireUserId()
            requireWalletTotals(map)
            val reverted = walletIds(map, "revertedEventIds")
            check(revertEventIds.containsAll(reverted) && map["overspendConflict"] is Boolean)
            val revokedRewards = walletIds(map, "revokedRewardIds")
            val freezeRefunds = walletCount(map, "streakFreezeRefundCount")
            val starRefunds = walletCount(map, "prestigeStarRefundCount")
            check(freezeRefunds.toLong() + starRefunds <= reverted.size)

            // A retry may acknowledge only part of a selection if another phone
            // already returned an item. Read the ledger even if a deficit remains.
            if (reverted.isEmpty() || !reverted.containsAll(revertEventIds)) {
                cachedSyncSnapshot = null
                return syncWithStrategy(CloudRestoreStrategy.MERGE_BOTH)
            }
            localDao.rollbackSpentEventsAtomically(
                expectedOwnerUid = uid,
                revertedEventIds = reverted,
                revokedRewardIds = purchaseItems(revokedRewards),
                streakFreezeRefundCount = freezeRefunds,
                prestigeStarRefundCount = starRefunds,
                serverSparkCoins = (map["sparkCoins"] as? Number)?.toInt() ?: 0,
                serverSparkGems = (map["sparkGems"] as? Number)?.toInt() ?: 0,
                serverPurchasedCoins = (map["purchasedCoins"] as? Number)?.toInt() ?: 0,
                serverPurchasedGems = (map["purchasedGems"] as? Number)?.toInt() ?: 0,
                serverEarnedCoins = (map["earnedCoins"] as? Number)?.toInt() ?: 0,
                serverSpentCoins = (map["spentCoins"] as? Number)?.toInt() ?: 0,
                serverEarnedGems = (map["earnedGems"] as? Number)?.toInt() ?: 0,
                serverSpentGems = (map["spentGems"] as? Number)?.toInt() ?: 0,
                stillConflicted = map["overspendConflict"] == true,
                serverHeldCoins = (map["heldCoins"] as? Number)?.toInt(),
                serverHeldGems = (map["heldGems"] as? Number)?.toInt(),
                serverHeldReason = map["heldReason"] as? String
            )
            val p = localDao.getProfileOnce() ?: UserProfileEntity()
            val conflictItems = parseConflictingSpends(map["conflictingEvents"])
            Result.success(
                CloudSyncSummary(
                    syncedAtMillis = System.currentTimeMillis(),
                    level = p.level,
                    xp = p.xp,
                    questCount = 0,
                    sessionCount = 0,
                    restoredFromCloud = false,
                    heldCoins = (map["heldCoins"] as? Number)?.toInt() ?: 0,
                    heldGems = (map["heldGems"] as? Number)?.toInt() ?: 0,
                    refundDebtCoins = (map["refundDebtCoins"] as? Number)?.toInt() ?: 0,
                    refundDebtGems = (map["refundDebtGems"] as? Number)?.toInt() ?: 0,
                    heldReason = (map["heldReason"] as? String).orEmpty(),
                    overspendConflict = map["overspendConflict"] as? Boolean ?: false,
                    conflictingSpends = conflictItems
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "functions/syncCloudWallet")
            Result.failure(e)
        }
    }

    suspend fun reconcilePlayPurchases(activePlayPurchases: List<Pair<String, String>>): Result<PlayReconcileSummary> = withContext(Dispatchers.Default) {
        reconcilePlayPurchasesInBackground(activePlayPurchases)
    }

    private suspend fun reconcilePlayPurchasesInBackground(activePlayPurchases: List<Pair<String, String>>): Result<PlayReconcileSummary> {
        return try {
            val uid = requireUserId()
            val profileSnapshot = requireNotNull(localDao.getProfileOnce())
            check(profileSnapshot.ownerUid == uid) { "Open this account’s save before syncing." }
            val revisionSnapshot = profileSnapshot.localRevision
            val incomingChunks = if (activePlayPurchases.isEmpty()) {
                listOf(emptyList())
            } else {
                activePlayPurchases.chunked(4)
            }
            var response: Map<String, Any?> = emptyMap()
            val checked = linkedSetOf<String>()
            var incomplete = false
            var totalNewlyCredited = 0
            val refundedInResponse = mutableListOf<String>()
            val pendingProducts = mutableListOf<String>()
            val confirmedPending = mutableSetOf<String>()
            val unsettled = localDao.unsettledPurchases()
                .sortedByDescending { it.purchaseState == "CHECKING" }.associateBy { it.tokenHash }

            // A permanently pending first page must not hide a consumed order.
            val recoveryPages = unsettled.keys.chunked(20)
            suspend fun callReconcileBatch(
                batch: List<Pair<String, String>>, hashes: List<String> = recoveryPages.firstOrNull().orEmpty()
            ): Map<String, Any?> {
                val payload = hashMapOf(
                    "recoveryProtocol" to com.example.billing.PLAY_RECOVERY_PROTOCOL,
                    "recoverHashes" to hashes,
                    "checkedHashes" to checked.toList(),
                    "purchases" to batch.map { (productId, token) ->
                        hashMapOf("productId" to productId, "purchaseToken" to token)
                    }
                )
                return WorkerApiClient.callFunction(
                    baseUrl = workerBaseUrl,
                    functionName = "reconcilePlayPurchases",
                    payload = payload,
                    auth = auth,
                    expectedUid = accountUid
                )
            }

            fun recordBatchResult(batchResp: Map<String, Any?>): Boolean {
                response = batchResp
                val before = checked.size
                val batchChecked = walletIds(batchResp, "checkedHashes")
                checked += batchChecked
                if (walletCount(batchResp, "failedCount") != 0) incomplete = true
                val batchCredited = walletCount(batchResp, "newlyCreditedCount")
                val batchRefunded = walletIds(batchResp, "refundedTokenHashes")
                val batchPending = batchResp["pendingProductIds"]
                check(batchPending is List<*> && batchPending.all { it is String && it.isNotBlank() })
                check(batchResp["hasMore"] is Boolean && batchChecked.containsAll(batchRefunded))
                if ("pendingTokenHashes" in batchResp) {
                    val waiting = walletIds(batchResp, "pendingTokenHashes")
                    check(waiting.size == batchPending.size && batchChecked.containsAll(waiting))
                    confirmedPending += waiting
                }
                totalNewlyCredited += batchCredited
                refundedInResponse += batchRefunded
                pendingProducts += batchPending.filterIsInstance<String>()
                return checked.size > before
            }

            var madeProgress = false
            for (chunk in incomingChunks) {
                madeProgress = recordBatchResult(callReconcileBatch(chunk)) || madeProgress
            }
            var drainRounds = 0
            var shouldTryPendingDrain = madeProgress
            while ((response["hasMore"] as? Boolean == true) && shouldTryPendingDrain && drainRounds < 4) {
                drainRounds++
                shouldTryPendingDrain = recordBatchResult(callReconcileBatch(emptyList()))
            }

            val recoveredRows = mutableListOf<Any?>()
            fun readRecoveryPage() {
                val rows = response["recoveredOrders"]
                check(rows is List<*>)
                recoveredRows.addAll(rows)
            }
            readRecoveryPage()
            // Keep receipt-only lookups bounded and leave room for retry within
            // the Worker's per-minute reconciliation limit.
            for (page in recoveryPages.drop(1).take((8 - incomingChunks.size - drainRounds).coerceAtLeast(0))) {
                recordBatchResult(callReconcileBatch(emptyList(), page))
                readRecoveryPage()
            }
            val recovered = recoveredRows.mapNotNull { entry ->
                val data = entry as? Map<*, *> ?: error("Invalid Google Play receipt.")
                val hash = data["tokenHash"] as? String ?: error("Missing Google Play receipt.")
                val old = checkNotNull(unsettled[hash])
                check(data["productId"] == old.productId && data["refunded"] is Boolean)
                if (data["refunded"] == true) {
                    refundedInResponse += hash
                    return@mapNotNull null
                }
                val coins = walletCount(data, "coins")
                val gems = walletCount(data, "gems")
                check(coins > 0 || gems > 0)
                old.copy(purchaseState = "VERIFIED", coinsCredited = coins, gemsCredited = gems,
                    verifiedAtMillis = System.currentTimeMillis())
            }
            val distinctRefundedInResponse = refundedInResponse.distinct()
            val cloudRefunds = db.collection("users").document(uid).collection("receipts")
                .where(Filter.or(Filter.equalTo("refunded", true), Filter.greaterThan("refundedQuantity", 0L)))
                .get(Source.SERVER).await().documents
            requireUserId()
            // Receipt reads can observe a refund committed after the HTTP response.
            // Only apply wallet totals read at least as recently as those receipts.
            val map = if (cloudRefunds.isEmpty() && distinctRefundedInResponse.isEmpty()) response else {
                val latest = db.collection("users").document(uid).get(Source.SERVER).await()
                requireUserId()
                val wallet = latest.data
                if (wallet == null) {
                    response
                } else {
                    check(wallet["deletingAccount"] != true)
                    requireWalletTotals(wallet)
                    response + wallet.filterKeys { it in setOf("earnedCoins", "earnedGems", "spentCoins", "spentGems",
                        "heldCoins", "heldGems", "heldReason", "refundDebtCoins", "refundDebtGems", "pendingSpendConflict") } + mapOf(
                        "serverSparkCoins" to wallet["sparkCoins"], "serverSparkGems" to wallet["sparkGems"],
                        "serverPurchasedCoins" to wallet["purchasedCoins"], "serverPurchasedGems" to wallet["purchasedGems"]
                    )
                }
            }
            requireWalletTotals(map + mapOf(
                "sparkCoins" to map["serverSparkCoins"], "sparkGems" to map["serverSparkGems"],
                "purchasedCoins" to map["serverPurchasedCoins"], "purchasedGems" to map["serverPurchasedGems"]
            ))
            val knownRefunds = localDao.refundedPurchaseHashes().toSet()
            val refundedHashes = (distinctRefundedInResponse + cloudRefunds.filter { it.getBoolean("refunded") == true }
                .map { it.id }).distinct().filterNot { it in knownRefunds }
            val partialAdjustments = cloudRefunds.filter { it.getBoolean("refunded") != true }.mapNotNull { doc ->
                val old = recovered.find { it.tokenHash == doc.id } ?: localDao.getCreditedPurchaseOnce(doc.id) ?: return@mapNotNull null
                if (old.purchaseState != "VERIFIED" || doc.id in refundedHashes) return@mapNotNull null
                val coins = ((doc.getLong("coinsAdded") ?: 0L) - (doc.getLong("coinsRefunded") ?: 0L)).toInt().coerceAtLeast(0)
                val gems = ((doc.getLong("gemsAdded") ?: 0L) - (doc.getLong("gemsRefunded") ?: 0L)).toInt().coerceAtLeast(0)
                old.copy(coinsCredited = coins, gemsCredited = gems).takeIf { it != old }
            }
            val terminal = recovered.mapTo(mutableSetOf()) { it.tokenHash } + refundedHashes + knownRefunds
            val outstanding = unresolvedPlayOrders(unsettled.values, terminal, confirmedPending)
            val newlyCredited = maxOf(totalNewlyCredited, recovered.count { it.tokenHash !in refundedHashes })
            val serverPurchasedCoins = (map["serverPurchasedCoins"] as? Number)?.toInt() ?: profileSnapshot.purchasedCoinsSynced
            val serverPurchasedGems = (map["serverPurchasedGems"] as? Number)?.toInt() ?: profileSnapshot.purchasedGemsSynced
            val purchaseBalanceChanged = ((map["earnedCoins"] as? Number)?.toInt() ?: 0) > profileSnapshot.earnedCoins ||
                ((map["earnedGems"] as? Number)?.toInt() ?: 0) > profileSnapshot.earnedGems ||
                serverPurchasedCoins != profileSnapshot.purchasedCoinsSynced ||
                serverPurchasedGems != profileSnapshot.purchasedGemsSynced ||
                (map["heldCoins"] as? Number)?.toInt()?.let { it != profileSnapshot.heldCoins } == true ||
                (map["heldGems"] as? Number)?.toInt()?.let { it != profileSnapshot.heldGems } == true ||
                (map["heldReason"] as? String)?.let { it != profileSnapshot.heldReason } == true ||
                (map["pendingSpendConflict"] as? Boolean)?.let { it != profileSnapshot.pendingSpendConflict } == true


            if (recovered.isNotEmpty() || newlyCredited > 0 || purchaseBalanceChanged || refundedHashes.isNotEmpty() || partialAdjustments.isNotEmpty()) {
                localDao.reconcileServerWalletAtomically(
                    expectedOwnerUid = uid,
                    refundedHashes = refundedHashes,
                    partialAdjustments = partialAdjustments,
                    recoveredOrders = recovered,
                    expectedRevision = revisionSnapshot,
                    acceptedEventIds = emptySet(),
                    heldEventIds = emptySet(),
                    serverSparkCoins = (map["serverSparkCoins"] as? Number)?.toInt() ?: profileSnapshot.sparkCoins,
                    serverSparkGems = (map["serverSparkGems"] as? Number)?.toInt() ?: profileSnapshot.sparkGems,
                    serverPurchasedCoins = serverPurchasedCoins,
                    serverPurchasedGems = serverPurchasedGems,
                    serverEarnedCoins = (map["earnedCoins"] as? Number)?.toInt() ?: profileSnapshot.earnedCoins,
                    serverSpentCoins = (map["spentCoins"] as? Number)?.toInt() ?: profileSnapshot.spentCoins,
                    serverEarnedGems = (map["earnedGems"] as? Number)?.toInt() ?: profileSnapshot.earnedGems,
                    serverSpentGems = (map["spentGems"] as? Number)?.toInt() ?: profileSnapshot.spentGems,
                    serverHeldCoins = (map["heldCoins"] as? Number)?.toInt() ?: profileSnapshot.heldCoins,
                    serverHeldGems = (map["heldGems"] as? Number)?.toInt() ?: profileSnapshot.heldGems,
                    serverHeldReason = (map["heldReason"] as? String) ?: profileSnapshot.heldReason,
                    hasOverspendConflict = map["pendingSpendConflict"] as? Boolean ?: profileSnapshot.pendingSpendConflict
                )
            }

            Result.success(
                PlayReconcileSummary(
                    orderLookupEnabled = response["orderLookupEnabled"] == true,
                    checkoutReady = response["checkoutReady"] == true,
                    store = com.example.billing.parseStoreCatalog(response["store"]),
                    incomplete = incomplete || response["hasMore"] == true ||
                        outstanding.requiresVerification,
                    newlyCreditedCount = newlyCredited,
                    pendingProductIds = (pendingProducts + outstanding.products).distinct(),
                    refundedTokenHashes = refundedHashes,
                    serverSparkCoins = (map["serverSparkCoins"] as? Number)?.toInt() ?: profileSnapshot.sparkCoins,
                    serverSparkGems = (map["serverSparkGems"] as? Number)?.toInt() ?: profileSnapshot.sparkGems,
                    serverPurchasedCoins = serverPurchasedCoins,
                    serverPurchasedGems = serverPurchasedGems,
                    heldCoins = (map["heldCoins"] as? Number)?.toInt() ?: 0,
                    heldGems = (map["heldGems"] as? Number)?.toInt() ?: 0,
                    refundDebtCoins = (map["refundDebtCoins"] as? Number)?.toInt() ?: 0,
                    refundDebtGems = (map["refundDebtGems"] as? Number)?.toInt() ?: 0,
                    heldReason = (map["heldReason"] as? String).orEmpty()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "functions/reconcilePlayPurchases")
            Result.failure(e)
        }
    }

    suspend fun deleteCloudAccountAndData(
        eraseLocalData: Boolean = false,
        overwriteExistingGuest: Boolean = false
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            // Reauthentication can change Firebase auth_time. Only the already
            // active installation may renew it without a new transfer prompt.
            var ticket: String? = null
            if (appContext != null) {
                check(DeviceSession.claim(uid, resume = true, onReceipt = { ticket = it }) is DeviceAccess.Active) {
                    "This device is no longer active. Sign in again before deleting your account."
                }
                DeletionRecovery.begin(appContext, uid, eraseLocalData, overwriteExistingGuest, ticket)
            }
            // The Worker persists a cleanup job before confirming a continuation.
            // Complete the local choice even for large backups that need several cron runs.
            val res = WorkerApiClient.callFunction(
                baseUrl = workerBaseUrl,
                functionName = "deleteUserAccountData",
                payload = mapOf("receipt" to ticket),
                auth = auth,
                expectedUid = accountUid
            )
            check(res["deleted"] == true || res["continuationRequired"] == true) {
                "Could not confirm account deletion. Please try again."
            }
            cachedSyncSnapshot = null
            if (appContext != null) {
                DeletionRecovery.accept(appContext, uid)
            } else if (eraseLocalData) {
                localDao.resetForAccountSwitchAtomically("")
            } else {
                localDao.detachDeletedCloudProfileLocally()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: WorkerApiException) {
            if (e.code == "failed-precondition" &&
                e.message.contains("REAUTH_REQUIRED", ignoreCase = true)
            ) {
                if (appContext != null && accountUid != null) DeletionRecovery.forgetUnconfirmed(appContext, accountUid)
                return Result.failure(ReauthRequiredForDeleteException())
            }
            handleFirestoreError(e, OperationType.DELETE, "functions/deleteUserAccountData")
            Result.failure(e)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "functions/deleteUserAccountData")
            Result.failure(e)
        }
    }

    private fun requireWalletTotals(data: Map<String, Any?>) {
        val totals = listOf("sparkCoins", "sparkGems", "purchasedCoins", "purchasedGems",
            "earnedCoins", "earnedGems", "spentCoins", "spentGems")
        check(totals.all { key ->
            val value = data[key] as? Number ?: return@all false
            value.toDouble() == value.toInt().toDouble() && value.toInt() >= 0
        }) { "Cloud wallet returned an incomplete balance. Device balances were kept." }
    }

    private data class WalletUploadOutcome(
        val resolvedRewardIds: Set<String> = emptySet(),
        val duplicateEventIds: Set<String> = emptySet(),
        val serverSparkCoins: Int = 100,
        val serverSparkGems: Int = 0,
        val serverPurchasedCoins: Int = 0,
        val serverPurchasedGems: Int = 0,
        val serverEarnedCoins: Int = 0,
        val serverSpentCoins: Int = 0,
        val serverEarnedGems: Int = 0,
        val serverSpentGems: Int = 0,
        val heldCoins: Int = 0,
        val heldGems: Int = 0,
        val refundDebtCoins: Int = 0,
        val refundDebtGems: Int = 0,
        val heldReason: String = "",
        val overspendConflict: Boolean = false,
        val conflictingSpends: List<ConflictingSpendItem> = emptyList(),
        val reconciledCleanly: Boolean = true
    )

    private suspend fun uploadWalletEventsChunked(
        pendingEvents: List<CurrencyChangeEventEntity>,
        backupVersion: Long,
        expectedRevision: Long? = null,
        inventory: List<String> = emptyList()
    ): WalletUploadOutcome {
        val permanent = permanentInventory(inventory)
        val previews = if (com.example.BuildConfig.DEVELOPER_FEATURES && FULL_PREVIEW in inventory)
            inventory.filter { it.startsWith("mascot_") }.take(30) else emptyList()
        val testInventory = if (com.example.BuildConfig.DEVELOPER_FEATURES &&
            permanent.any { it.startsWith("dev_grant_") || it.startsWith("secret_unhide_") }) {
            permanent.take(300)
        } else emptyList()
        // Older sessions lack timestamps and need a separate server query per day.
        val legacySources = setOf("SESSION", "QUEST_FIRST_CLEAR", "QUEST_REPLAY", "BOT_DAILY_WIN",
            "BOT_REPEAT_WIN", "DAILY_CHALLENGE_MEDAL", "DAILY_ARCADE_BONUS")
        val chunks = mutableListOf(mutableListOf<CurrencyChangeEventEntity>())
        val days = mutableSetOf<Long>()
        for (event in pendingEvents) {
            val legacy = event.sourceType in legacySources && !event.metadataJson.contains("sessionTimestamp")
            if (chunks.last().size == 150 || (legacy && days.size == 10 && event.epochDay !in days)) {
                chunks.add(mutableListOf())
                days.clear()
            }
            if (legacy) days.add(event.epochDay)
            chunks.last().add(event)
        }
        val allResolved = linkedSetOf<String>()
        val allDuplicates = linkedSetOf<String>()
        var lastMap: Map<*, *> = emptyMap<Any, Any>()
        var reconciledCleanly = true

        for (chunk in chunks) {
            val serializedEvents = chunk.map { ev ->
                hashMapOf(
                    "eventId" to ev.eventId,
                    "direction" to ev.direction,
                    "sourceType" to ev.sourceType,
                    "sourceId" to ev.sourceId,
                    "claimKey" to (ev.claimKey ?: ""),
                    "coinsDelta" to ev.coinsDelta.coerceAtLeast(0),
                    "gemsDelta" to ev.gemsDelta.coerceAtLeast(0),
                    "epochDay" to ev.epochDay.coerceAtLeast(0L),
                    "createdAtMillis" to ev.createdAtMillis.coerceAtLeast(0L),
                    "metadataJson" to ev.metadataJson
                )
            }
            requireUserId()
            val map = WorkerApiClient.callFunction(
                baseUrl = workerBaseUrl,
                functionName = "syncCloudWallet",
                payload = hashMapOf("events" to serializedEvents, "rewardProtocol" to 1, "backupVersion" to backupVersion, "testerRewardIds" to testInventory, "previewCompanions" to previews),
                auth = auth,
                expectedUid = accountUid
            )
            val uid = requireUserId()
            requireWalletTotals(map)
            val (accepted, held, resolved, duplicates) = walletReceipt(chunk.map { it.eventId }, map)
            lastMap = map
            allResolved.addAll(resolved)
            allDuplicates.addAll(duplicates)
            if (expectedRevision != null) {
                reconciledCleanly = localDao.reconcileServerWalletAtomically(
                    expectedOwnerUid = uid,
                    expectedRevision = expectedRevision,
                    acceptedEventIds = accepted,
                    resolvedRewardIds = resolved,
                    duplicateEventIds = duplicates,
                    heldEventIds = held,
                    serverSparkCoins = (map["sparkCoins"] as? Number)?.toInt() ?: 100,
                    serverSparkGems = (map["sparkGems"] as? Number)?.toInt() ?: 0,
                    serverPurchasedCoins = (map["purchasedCoins"] as? Number)?.toInt() ?: 0,
                    serverPurchasedGems = (map["purchasedGems"] as? Number)?.toInt() ?: 0,
                    serverEarnedCoins = (map["earnedCoins"] as? Number)?.toInt() ?: 0,
                    serverSpentCoins = (map["spentCoins"] as? Number)?.toInt() ?: 0,
                    serverEarnedGems = (map["earnedGems"] as? Number)?.toInt() ?: 0,
                    serverSpentGems = (map["spentGems"] as? Number)?.toInt() ?: 0,
                    serverHeldCoins = (map["heldCoins"] as? Number)?.toInt() ?: 0,
                    serverHeldGems = (map["heldGems"] as? Number)?.toInt() ?: 0,
                    serverHeldReason = (map["heldReason"] as? String).orEmpty(),
                    hasOverspendConflict = map["overspendConflict"] as? Boolean ?: false
                ) && reconciledCleanly
            }
            repository.league?.earned(map["leagueGain"])
        }

        val account = requireUserId()
        (lastMap["rewardRetryAt"] as? Number)?.toLong()?.let { deadline ->
            val next = if (deadline > 0) deadline.coerceIn(System.currentTimeMillis() + 60_000,
                System.currentTimeMillis() + 86_400_000) else 0L
            checkpoints?.edit()?.putLong("rewardDue:$account", next)?.apply()
            rewardDue.value = next
        }
        return WalletUploadOutcome(
            resolvedRewardIds = allResolved,
            duplicateEventIds = allDuplicates,
            serverSparkCoins = (lastMap["sparkCoins"] as? Number)?.toInt() ?: 100,
            serverSparkGems = (lastMap["sparkGems"] as? Number)?.toInt() ?: 0,
            serverPurchasedCoins = (lastMap["purchasedCoins"] as? Number)?.toInt() ?: 0,
            serverPurchasedGems = (lastMap["purchasedGems"] as? Number)?.toInt() ?: 0,
            serverEarnedCoins = (lastMap["earnedCoins"] as? Number)?.toInt() ?: 0,
            serverSpentCoins = (lastMap["spentCoins"] as? Number)?.toInt() ?: 0,
            serverEarnedGems = (lastMap["earnedGems"] as? Number)?.toInt() ?: 0,
            serverSpentGems = (lastMap["spentGems"] as? Number)?.toInt() ?: 0,
            heldCoins = (lastMap["heldCoins"] as? Number)?.toInt() ?: 0,
            heldGems = (lastMap["heldGems"] as? Number)?.toInt() ?: 0,
            refundDebtCoins = (lastMap["refundDebtCoins"] as? Number)?.toInt() ?: 0,
            refundDebtGems = (lastMap["refundDebtGems"] as? Number)?.toInt() ?: 0,
            heldReason = (lastMap["heldReason"] as? String).orEmpty(),
            overspendConflict = lastMap["overspendConflict"] as? Boolean ?: false,
            conflictingSpends = parseConflictingSpends(lastMap["conflictingEvents"]),
            reconciledCleanly = reconciledCleanly
        )
    }

    private fun parseConflictingSpends(rawList: Any?): List<ConflictingSpendItem> {
        val list = rawList as? List<*> ?: return emptyList()
        return list.mapNotNull { entry ->
            val m = entry as? Map<*, *> ?: return@mapNotNull null
            val eventId = m["eventId"] as? String ?: return@mapNotNull null
            val sourceType = (m["sourceType"] as? String).orEmpty()
            val sourceId = (m["sourceId"] as? String).orEmpty()
            val label = resolveSpendLabel(sourceType, sourceId)
            ConflictingSpendItem(
                eventId = eventId,
                sourceType = sourceType,
                sourceId = sourceId,
                label = label,
                coinsDelta = (m["coinsDelta"] as? Number)?.toInt() ?: 0,
                gemsDelta = (m["gemsDelta"] as? Number)?.toInt() ?: 0,
                createdAtMillis = (m["createdAtMillis"] as? Number)?.toLong() ?: 0L
            )
        }
    }

    private fun resolveSpendLabel(sourceType: String, sourceId: String): String = when (sourceType) {
        "MASCOT_PURCHASE" -> GameCatalog.mascots.firstOrNull { it.id == sourceId }?.name ?: sourceId
        "REWARD_PURCHASE" -> GameCatalog.rewards.firstOrNull { it.id == sourceId }?.name ?: sourceId
        "STREAK_FREEZE", "STREAK_FREEZE_BUY" -> "Streak Freeze"
        "PRESTIGE_STAR", "PRESTIGE_STAR_BUY" -> "Mastery Star"
        else -> sourceId.ifBlank { sourceType }
    }

    private fun UserProfileEntity.toCloudBackup(
        uid: String,
        unlockedIds: List<String>,
        chestIds: List<String>
    ): UserCloudBackup = UserCloudBackup(
        userId = uid,
        displayName = displayName,
        xp = xp.toLong(),
        level = level.toLong(),
        sparkCoins = sparkCoins.toLong(),
        sparkGems = sparkGems.toLong(),
        purchasedCoins = purchasedCoinsSynced.toLong(),
        purchasedGems = purchasedGemsSynced.toLong(),
        earnedCoins = earnedCoins.toLong(),
        spentCoins = spentCoins.toLong(),
        earnedGems = earnedGems.toLong(),
        spentGems = spentGems.toLong(),
        currentStreak = currentStreak.toLong(),
        bestStreak = bestStreak.toLong(),
        lastPlayedEpochDay = lastPlayedEpochDay,
        botElo = botElo.toLong(),
        totalSolved = totalSolved.toLong(),
        totalCorrect = totalCorrect.toLong(),
        bestQpm = bestQpm,
        bestScore = bestScore.toLong(),
        streakFreezes = streakFreezes.toLong(),
        prestigeStars = prestigeStars.toLong(),
        equippedMascotId = equippedMascotId,
        equippedTitleId = equippedTitleId,
        equippedThemeId = equippedThemeId,
        equippedHatId = equippedHatId,
        equippedColorId = equippedColorId,
        equippedFxId = equippedFxId,
        mascotBondXp = mascotBondXp.toLong(),
        mascotBonds = mascotBonds,
        lastMascotGiftDay = lastMascotGiftDay,
        dailyBotWinsEpochDay = dailyBotWinsEpochDay,
        dailyBotWinsIds = dailyBotWinsIds,
        dailyChallengeDay = dailyChallengeDay,
        dailyChallengeBestScore = dailyChallengeBestScore.toLong(),
        dailyChallengeMedal = dailyChallengeMedal,
        onboardingCompleted = onboardingCompleted,
        reminderEnabled = reminderEnabled,
        reminderHour = reminderHour.toLong(),
        reminderMinute = reminderMinute.toLong(),
        dailyWorkoutEpochDay = dailyWorkoutEpochDay,
        dailyWorkoutStepsMask = dailyWorkoutStepsMask.toLong(),
        frostEventFirstSeenEpochDay = frostEventFirstSeenEpochDay,
        frostPromoPopupShownCount = frostPromoPopupShownCount.toLong(),
        frostThemeUpgradeChecked = frostThemeUpgradeChecked,
        frostThemeTourEligible = frostThemeTourEligible,
        frostThemeTourCompleted = frostThemeTourCompleted,
        aureliaPromoPopupShownCount = aureliaPromoPopupShownCount.toLong(),
        dailyArcadeBonusEpochDay = dailyArcadeBonusEpochDay,
        dailySplitDuelBonusEpochDay = dailySplitDuelBonusEpochDay,
        weeklyGemBonusWeekKey = weeklyGemBonusWeekKey,
        unlockedRewardIds = unlockedIds,
        claimedChestIds = chestIds,
        completedLessonIds = completedLessonIds,
        mascotSavedCoats = mascotSavedCoats,
        claimedStreakMilestones = claimedStreakMilestones,
        lastStreakRewardEpochDay = lastStreakRewardEpochDay,
        dailyGoalMinutes = dailyGoalMinutes.toLong(),
        autoSubmitEnabled = autoSubmitEnabled,
        hapticsEnabled = hapticsEnabled,
        soundEnabled = soundEnabled,
        musicEnabled = musicEnabled,
        musicVolume = musicVolume.toDouble(),
        sfxVolume = sfxVolume.toDouble(),
        musicStyleId = musicStyleId,
        darkThemeEnabled = darkThemeEnabled,
        mascotVoicesEnabled = mascotVoicesEnabled,
        numpadCalculatorLayout = numpadCalculatorLayout,
        surfaceThemeId = surfaceThemeId,
        accentColorId = accentColorId,
        soundPackId = soundPackId,
        syncVersion = 2L
    )

    private fun UserCloudBackup.toLocalProfile(fallback: UserProfileEntity, uid: String): UserProfileEntity {
        val cloudPurchasedCoins = purchasedCoins.toInt().coerceAtLeast(0)
        val cloudPurchasedGems = purchasedGems.toInt().coerceAtLeast(0)
        val effectiveEarnedCoins = maxOf(
            earnedCoins.toInt().coerceAtLeast(0),
            (sparkCoins.toInt() - 100 - cloudPurchasedCoins).coerceAtLeast(0)
        )
        val effectiveEarnedGems = maxOf(
            earnedGems.toInt().coerceAtLeast(0),
            (sparkGems.toInt() - cloudPurchasedGems).coerceAtLeast(0)
        )
        return fallback.copy(
            ownerUid = uid,
            displayName = displayName,
            xp = xp.toInt(),
            level = level.toInt().coerceAtLeast(1),
            sparkCoins = sparkCoins.toInt().coerceAtLeast(0),
            sparkGems = sparkGems.toInt().coerceAtLeast(0),
            purchasedCoinsSynced = cloudPurchasedCoins,
            purchasedGemsSynced = cloudPurchasedGems,
            earnedCoins = effectiveEarnedCoins,
            spentCoins = spentCoins.toInt().coerceAtLeast(0),
            earnedGems = effectiveEarnedGems,
            spentGems = spentGems.toInt().coerceAtLeast(0),
            heldCoins = heldCoins.toInt().coerceAtLeast(0),
            heldGems = heldGems.toInt().coerceAtLeast(0),
            heldReason = heldReason,
            pendingSpendConflict = pendingSpendConflict,
            currentStreak = currentStreak.toInt(),
            bestStreak = bestStreak.toInt(),
            lastPlayedEpochDay = lastPlayedEpochDay,
            botElo = botElo.toInt(),
            totalSolved = totalSolved.toInt(),
            totalCorrect = totalCorrect.toInt(),
            bestQpm = bestQpm,
            bestScore = bestScore.toInt(),
            streakFreezes = streakFreezes.toInt(),
            prestigeStars = prestigeStars.toInt(),
            equippedMascotId = equippedMascotId,
            equippedTitleId = equippedTitleId,
            equippedThemeId = equippedThemeId,
            equippedHatId = equippedHatId,
            equippedColorId = equippedColorId,
            equippedFxId = equippedFxId,
            mascotBondXp = mascotBondXp.toInt().coerceIn(0, 9999),
            mascotBonds = restoredBonds(),
            lastMascotGiftDay = lastMascotGiftDay,
            dailyBotWinsEpochDay = dailyBotWinsEpochDay,
            dailyBotWinsIds = dailyBotWinsIds,
            dailyChallengeDay = dailyChallengeDay,
            dailyChallengeBestScore = dailyChallengeBestScore.toInt(),
            dailyChallengeMedal = dailyChallengeMedal,
            reminderEnabled = reminderEnabled,
            reminderHour = reminderHour.toInt().coerceIn(0, 23),
            reminderMinute = reminderMinute.toInt().coerceIn(0, 59),
            dailyWorkoutEpochDay = dailyWorkoutEpochDay,
            dailyWorkoutStepsMask = dailyWorkoutStepsMask.toInt(),
            frostEventFirstSeenEpochDay = frostEventFirstSeenEpochDay,
            frostPromoPopupShownCount = frostPromoPopupShownCount.toInt(),
            frostThemeUpgradeChecked = frostThemeUpgradeChecked,
            frostThemeTourEligible = frostThemeTourEligible,
            frostThemeTourCompleted = frostThemeTourCompleted,
            aureliaPromoPopupShownCount = aureliaPromoPopupShownCount.toInt(),
            dailyArcadeBonusEpochDay = dailyArcadeBonusEpochDay,
            dailySplitDuelBonusEpochDay = dailySplitDuelBonusEpochDay,
            weeklyGemBonusWeekKey = weeklyGemBonusWeekKey,
            completedLessonIds = completedLessonIds,
            mascotSavedCoats = mascotSavedCoats,
            claimedStreakMilestones = claimedStreakMilestones,
            lastStreakRewardEpochDay = lastStreakRewardEpochDay,
            dailyGoalMinutes = dailyGoalMinutes.toInt().coerceIn(5, 120),
            autoSubmitEnabled = autoSubmitEnabled,
            hapticsEnabled = hapticsEnabled,
            soundEnabled = soundEnabled,
            musicEnabled = musicEnabled,
            musicVolume = musicVolume.toFloat().coerceIn(0f, 1f),
            sfxVolume = sfxVolume.toFloat().coerceIn(0f, 1f),
            musicStyleId = musicStyleId,
            darkThemeEnabled = darkThemeEnabled,
            mascotVoicesEnabled = mascotVoicesEnabled,
            numpadCalculatorLayout = numpadCalculatorLayout,
            surfaceThemeId = surfaceThemeId,
            accentColorId = accentColorId,
            soundPackId = soundPackId,
            onboardingCompleted = true
        )
    }
}

internal fun mergeMistake(local: MistakeRecordEntity, cloud: MistakeRecordEntity): MistakeRecordEntity {
    val newest = if (cloud.lastMissedMillis > local.lastMissedMillis) cloud else local
    val sameAttempt = cloud.lastMissedMillis == local.lastMissedMillis
    // A later genuine miss reopens the exercise. Deletion wins an exact tie.
    if (local.missCount == 0 || cloud.missCount == 0) {
        return if (sameAttempt && cloud.missCount == 0) cloud else newest
    }
    return newest.copy(
        missCount = maxOf(local.missCount, cloud.missCount),
        redemptionStreak = if (sameAttempt) maxOf(local.redemptionStreak, cloud.redemptionStreak) else newest.redemptionStreak,
        mastered = if (sameAttempt) local.mastered || cloud.mastered else newest.mastered
    )
}

internal fun mergeProfiles(
    local: UserProfileEntity,
    cloud: UserCloudBackup,
    uid: String,
    pending: List<CurrencyChangeEventEntity>,
    unmergedDuelXp: Int = 0
): UserProfileEntity {
    val mergedXp = maxOf(local.xp.toLong() + unmergedDuelXp, cloud.xp).coerceAtMost(100_000_000L).toInt()
    val useCloudChallenge = cloud.dailyChallengeDay > local.dailyChallengeDay ||
        (cloud.dailyChallengeDay == local.dailyChallengeDay && cloud.dailyChallengeBestScore > local.dailyChallengeBestScore)
    val localLessons = local.completedLessonIds.split(",").filter { it.isNotBlank() }.toSet()
    val cloudLessons = cloud.completedLessonIds.split(",").filter { it.isNotBlank() }.toSet()
    val localMilestones = local.claimedStreakMilestones.split(",").filter { it.isNotBlank() }.toSet()
    val cloudMilestones = cloud.claimedStreakMilestones.split(",").filter { it.isNotBlank() }.toSet()

    val cloudPurchasedCoins = cloud.purchasedCoins.toInt().coerceAtLeast(0)
    val cloudPurchasedGems = cloud.purchasedGems.toInt().coerceAtLeast(0)
    val cloudEarnedCoins = cloud.earnedCoins.toInt().coerceAtLeast(0)
    val cloudSpentCoins = cloud.spentCoins.toInt().coerceAtLeast(0)
    val cloudEarnedGems = cloud.earnedGems.toInt().coerceAtLeast(0)
    val cloudSpentGems = cloud.spentGems.toInt().coerceAtLeast(0)

    val pendingEarns = pending.filter { it.direction == "EARN" }
    val pendingSpends = pending.filter { it.direction == "SPEND" }
    val earnedCoins = cloudEarnedCoins + pendingEarns.sumOf { it.coinsDelta }
    val spentCoins = cloudSpentCoins + pendingSpends.sumOf { it.coinsDelta }
    val earnedGems = cloudEarnedGems + pendingEarns.sumOf { it.gemsDelta }
    val spentGems = cloudSpentGems + pendingSpends.sumOf { it.gemsDelta }

    return local.copy(
        ownerUid = uid,
        displayName = if (cloud.xp > local.xp) cloud.displayName else local.displayName,
        xp = mergedXp,
        level = maxOf(local.level, cloud.level.toInt(),
            if (unmergedDuelXp > 0) GameCatalog.calculateLevelFromXp(mergedXp).first else 0),
        sparkCoins = (100 + cloudPurchasedCoins + earnedCoins - spentCoins).coerceAtLeast(0),
        sparkGems = (cloudPurchasedGems + earnedGems - spentGems).coerceAtLeast(0),
        purchasedCoinsSynced = cloudPurchasedCoins,
        purchasedGemsSynced = cloudPurchasedGems,
        earnedCoins = earnedCoins,
        spentCoins = spentCoins,
        earnedGems = earnedGems,
        spentGems = spentGems,
        heldCoins = cloud.heldCoins.toInt().coerceAtLeast(0),
        heldGems = cloud.heldGems.toInt().coerceAtLeast(0),
        heldReason = cloud.heldReason,
        pendingSpendConflict = cloud.pendingSpendConflict,
        currentStreak = when {
            cloud.lastPlayedEpochDay > local.lastPlayedEpochDay -> cloud.currentStreak.toInt()
            cloud.lastPlayedEpochDay < local.lastPlayedEpochDay -> local.currentStreak
            else -> maxOf(local.currentStreak, cloud.currentStreak.toInt())
        },
        bestStreak = maxOf(local.bestStreak, cloud.bestStreak.toInt()),
        lastPlayedEpochDay = maxOf(local.lastPlayedEpochDay, cloud.lastPlayedEpochDay),
        botElo = maxOf(local.botElo, cloud.botElo.toInt()),
        totalSolved = maxOf(local.totalSolved, cloud.totalSolved.toInt()),
        totalCorrect = maxOf(local.totalCorrect, cloud.totalCorrect.toInt()),
        bestQpm = maxOf(local.bestQpm, cloud.bestQpm),
        bestScore = maxOf(local.bestScore, cloud.bestScore.toInt()),
        // A newer play day may have consumed a freeze. Preserve local buys
        // that are not yet included in the newer cloud inventory.
        streakFreezes = when {
            local.lastPlayedEpochDay > cloud.lastPlayedEpochDay -> local.streakFreezes
            cloud.lastPlayedEpochDay > local.lastPlayedEpochDay -> cloud.streakFreezes.toInt() +
                pendingSpends.count { it.sourceType == "STREAK_FREEZE_BUY" }
            else -> maxOf(local.streakFreezes, cloud.streakFreezes.toInt())
        }.coerceIn(0, GameCatalog.STREAK_FREEZE_MAX),
        prestigeStars = maxOf(local.prestigeStars, cloud.prestigeStars.toInt()),
        mascotBondXp = maxOf(local.mascotBondXp, cloud.mascotBondXp.toInt()),
        mascotBonds = MascotBonds.merge(local.mascotBonds, cloud.restoredBonds()),
        lastMascotGiftDay = maxOf(local.lastMascotGiftDay, cloud.lastMascotGiftDay),
        dailyBotWinsEpochDay = maxOf(local.dailyBotWinsEpochDay, cloud.dailyBotWinsEpochDay),
        dailyBotWinsIds = when {
            cloud.dailyBotWinsEpochDay > local.dailyBotWinsEpochDay -> cloud.dailyBotWinsIds
            cloud.dailyBotWinsEpochDay < local.dailyBotWinsEpochDay -> local.dailyBotWinsIds
            else -> (local.dailyBotWinsIds + "," + cloud.dailyBotWinsIds).split(",")
                .filter(String::isNotBlank).distinct().joinToString(",")
        },
        dailyChallengeDay = maxOf(local.dailyChallengeDay, cloud.dailyChallengeDay),
        dailyChallengeBestScore = if (useCloudChallenge) cloud.dailyChallengeBestScore.toInt() else local.dailyChallengeBestScore,
        dailyChallengeMedal = if (useCloudChallenge) cloud.dailyChallengeMedal else local.dailyChallengeMedal,
        dailyWorkoutEpochDay = maxOf(local.dailyWorkoutEpochDay, cloud.dailyWorkoutEpochDay),
        dailyWorkoutStepsMask = if (cloud.dailyWorkoutEpochDay == local.dailyWorkoutEpochDay) (local.dailyWorkoutStepsMask or cloud.dailyWorkoutStepsMask.toInt()) else if (cloud.dailyWorkoutEpochDay > local.dailyWorkoutEpochDay) cloud.dailyWorkoutStepsMask.toInt() else local.dailyWorkoutStepsMask,
        frostEventFirstSeenEpochDay = listOf(local.frostEventFirstSeenEpochDay, cloud.frostEventFirstSeenEpochDay).filter { it > 0L }.minOrNull() ?: 0L,
        frostPromoPopupShownCount = maxOf(local.frostPromoPopupShownCount, cloud.frostPromoPopupShownCount.toInt()),
        frostThemeUpgradeChecked = local.frostThemeUpgradeChecked || cloud.frostThemeUpgradeChecked,
        frostThemeTourEligible = local.frostThemeTourEligible || cloud.frostThemeTourEligible,
        frostThemeTourCompleted = local.frostThemeTourCompleted || cloud.frostThemeTourCompleted,
        aureliaPromoPopupShownCount = maxOf(local.aureliaPromoPopupShownCount, cloud.aureliaPromoPopupShownCount.toInt()),
        dailyArcadeBonusEpochDay = maxOf(local.dailyArcadeBonusEpochDay, cloud.dailyArcadeBonusEpochDay),
        dailySplitDuelBonusEpochDay = maxOf(local.dailySplitDuelBonusEpochDay, cloud.dailySplitDuelBonusEpochDay),
        weeklyGemBonusWeekKey = listOf(local.weeklyGemBonusWeekKey, cloud.weeklyGemBonusWeekKey).maxBy { it.toLongOrNull() ?: -1L },
        completedLessonIds = (localLessons + cloudLessons).joinToString(","),
        claimedStreakMilestones = (localMilestones + cloudMilestones).joinToString(","),
        lastStreakRewardEpochDay = maxOf(local.lastStreakRewardEpochDay, cloud.lastStreakRewardEpochDay),
        onboardingCompleted = true
    )
}


// Gameplay restore must not discard an unresolved payment on this account.
// A terminal server receipt supersedes the device entry for the same token.
internal fun restorePlayReceipts(
    local: List<CreditedPurchaseEntity>, cloud: List<CreditedPurchaseEntity>, useCloud: Boolean
): List<CreditedPurchaseEntity> {
    val rows = local.filter { !useCloud || it.purchaseState in setOf("CHECKING", "PENDING") }
        .associateByTo(linkedMapOf()) { it.tokenHash }
    cloud.forEach { rows[it.tokenHash] = it }
    return rows.values.toList()
}

internal data class OutstandingPlayOrders(val products: Set<String>, val requiresVerification: Boolean)

internal fun unresolvedPlayOrders(
    orders: Collection<CreditedPurchaseEntity>, terminal: Set<String>, confirmedPending: Set<String>
): OutstandingPlayOrders {
    val waiting = orders.filter { it.tokenHash !in terminal && it.purchaseState in setOf("CHECKING", "PENDING") }
    return OutstandingPlayOrders(
        products = waiting.mapTo(mutableSetOf()) { it.productId },
        requiresVerification = waiting.any { it.purchaseState == "CHECKING" && it.tokenHash !in confirmedPending }
    )
}

private fun purchaseItems(ids: Collection<String>): Set<String> =
    ids.toSet() + ids.flatMap { GameCatalog.giftThemeIdsForMascot(it) }

internal fun revokedPurchaseItems(
    history: List<CurrencyChangeEventEntity>,
    pending: List<CurrencyChangeEventEntity>,
    testerItems: List<String>
): Set<String> {
    // Returns change the original receipt in place. A duplicate or held attempt
    // is never proof of ownership, and device clocks can disagree.
    val purchases = history.filter { it.direction == "SPEND" &&
        (it.sourceType == "MASCOT_PURCHASE" || it.sourceType == "REWARD_PURCHASE") }
    val returned = purchases.filter { it.syncStatus == "REVERTED" }.map { it.sourceId }
    val active = purchases.filter { it.syncStatus == "ACCEPTED" }.map { it.sourceId } +
        pending.filter { it.direction == "SPEND" }.map { it.sourceId }
    val gifts = history.filter { (it.sourceType == "PUBLIC_PROMO" || it.sourceType == "INBOX_GIFT") && it.direction == "EARN" &&
        it.syncStatus == "ACCEPTED" }.map { it.sourceId }.toSet()
    val streakGifts = (history + pending).filter { it.sourceType == "FREYA_STREAK" &&
        it.syncStatus in setOf("PENDING", "ACCEPTED") }.map { it.sourceId }
    return purchaseItems(returned) - purchaseItems(active) - testerItems.toSet() - gifts - purchaseItems(streakGifts)
}

private fun walletIds(map: Map<String, Any?>, key: String): Set<String> {
    val raw = map[key]
    check(raw is List<*> && raw.all { it is String && it.isNotBlank() })
    return raw.filterIsInstance<String>().toSet().also { check(it.size == raw.size) }
}

private fun walletCount(map: Map<*, *>, key: String): Int {
    val n = map[key]
    check(n is Number && n.toInt() >= 0 && n.toDouble() == n.toInt().toDouble())
    return n.toInt()
}

internal data class WalletReceipt(
    val accepted: Set<String>, val held: Set<String>, val resolved: Set<String>, val duplicates: Set<String>
)

internal fun walletReceipt(sent: List<String>, map: Map<String, Any?>): WalletReceipt {
    val accepted = walletIds(map, "acceptedEventIds")
    val held = walletIds(map, "heldEventIds")
    requireWalletAcknowledgements(sent, accepted.toList(), held.toList())
    // Older Workers may omit historical corrections. An explicit malformed
    // correction must never turn a duplicate into a paid event.
    val resolved = if ("resolvedRewardIds" in map) walletIds(map, "resolvedRewardIds") else emptySet()
    val duplicates = if ("duplicateEventIds" in map) walletIds(map, "duplicateEventIds") else emptySet()
    check(resolved.none { it in held } && duplicates.all { it in accepted || it in resolved })
    return WalletReceipt(accepted, held, resolved, duplicates)
}

internal fun requireWalletAcknowledgements(sent: List<String>, accepted: List<String>, held: List<String>) {
    val received = accepted + held
    check(sent.size == received.size && received.toSet().size == sent.size && sent.toSet() == received.toSet()) {
        "Some wallet changes were not confirmed. Sync again to finish."
    }
}

internal fun applyCloudRevocations(
    profile: UserProfileEntity,
    cloud: UserCloudBackup,
    history: List<CurrencyChangeEventEntity>,
    pending: List<CurrencyChangeEventEntity>,
    removed: Set<String>
): UserProfileEntity {
    // A device that was offline during a rollback can still have the old item equipped.
    // Replaying an old save must not undo the rollback. Preserve new offline purchases.
    fun adjusted(type: String, localCount: Int, cloudCount: Long): Int {
        if (history.none { it.sourceType == type && it.syncStatus == "REVERTED" }) return localCount
        val notUploaded = pending.count { it.direction == "SPEND" && it.sourceType == type }
        return minOf(localCount, cloudCount.toInt() + notUploaded)
    }
    return profile.copy(
        equippedMascotId = profile.equippedMascotId.takeUnless { it in removed } ?: "mascot_pip",
        equippedHatId = profile.equippedHatId.takeUnless { it in removed } ?: "hat_none",
        equippedColorId = profile.equippedColorId.takeUnless { it in removed } ?: "color_default",
        equippedFxId = profile.equippedFxId.takeUnless { it in removed } ?: "fx_none",
        equippedThemeId = profile.equippedThemeId.takeUnless { it in removed } ?: "theme_default",
        equippedTitleId = profile.equippedTitleId.takeUnless { it in removed } ?: "title_spark",
        prestigeStars = adjusted("PRESTIGE_STAR_BUY", profile.prestigeStars, cloud.prestigeStars),
        streakFreezes = adjusted("STREAK_FREEZE_BUY", profile.streakFreezes, cloud.streakFreezes)
    )
}
