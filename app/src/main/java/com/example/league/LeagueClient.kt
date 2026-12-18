package com.example.league

import android.content.Context
import android.os.SystemClock
import com.example.R
import com.example.cloud.WorkerApiClient
import com.example.cloud.WorkerApiException
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal typealias Data = Map<String, Any?>
internal fun Data.num(key: String) = (get(key) as? Number)?.toInt() ?: 0
internal fun Data.time(key: String) = (get(key) as? Number)?.toLong() ?: 0L
internal fun Data.str(key: String) = get(key) as? String ?: ""
@Suppress("UNCHECKED_CAST")
internal fun Data.rows(key: String = "entries") = (get(key) as? List<*>)?.mapNotNull { it as? Data }.orEmpty()
internal fun Data.me() = rows().firstOrNull { it["mine"] == true }.orEmpty()
internal val tiers = listOf("Bronze","Silver","Gold","Emerald","Sapphire","Diamond","Royal Potato")

internal data class Snapshot(
    val board: Data = emptyMap(), val previous: Map<String,Int> = emptyMap(),
    val checked: Long = 0, val previousRank:Int = 0, val pending:Int = 0, val loading: Boolean = false, val error: String = ""
)
internal data class Gain(val points: Int, val before: Int, val after: Int, val at: Long)

// Reject writes from an old screen after confirmed account cleanup.
internal object LeagueMembership {
    private val owners = mutableMapOf<String, Any>()

    @Synchronized fun register(uid: String): Any = owners.getOrPut(uid) { Any() }

    @Synchronized fun update(uid: String, owner: Any, write: () -> Unit) {
        if (owners[uid] === owner) write()
    }

    @Synchronized fun erase(context: Context, uid: String) {
        owners.remove(uid)
        check(context.getSharedPreferences("league_membership", Context.MODE_PRIVATE).edit()
            .remove("login:$uid").remove("ticket:$uid").remove("week:$uid").commit())
    }
}

// A separate instance for each account database. Never add tickets during upload.
class LeagueClient(context: Context, private val uid: String, internal val pendingEvents: kotlinx.coroutines.flow.Flow<Int>) {
    private val owner = LeagueMembership.register(uid)
    private val prefs = context.getSharedPreferences("league_membership",Context.MODE_PRIVATE)
    private val url = context.getString(R.string.cloud_worker_base_url)
    private val mutex = Mutex()
    private val login = Firebase.auth.currentUser?.metadata?.lastSignInTimestamp ?: 0L
    private val key = "ticket:$uid"
    internal fun sawWeek(week:Int) = prefs.getInt("week:$uid",-1) >= week
    internal fun markWeek(week:Int) = LeagueMembership.update(uid,owner) { prefs.edit().putInt("week:$uid",week).apply() }
    @Volatile private var ticket = if (login > 0 && prefs.getLong("login:$uid",0) == login)
        prefs.getString(key,null) else null
    internal val snapshot = MutableStateFlow(Snapshot())
    internal val gain = MutableStateFlow<Gain?>(null)
    @Volatile private var dirty = false
    internal fun ticket(): String? = ticket?.takeIf {
        val user = Firebase.auth.currentUser
        user?.uid == uid && user.isEmailVerified && user.metadata?.lastSignInTimestamp == login &&
            com.example.cloud.leaguePracticeEnabled()
    }
    internal fun earned(value: Any?) {
        val map = value as? Map<*,*> ?: return
        if (ticket() == null) return
        dirty = true
        fun n(k:String) = (map[k] as? Number)?.toInt() ?: 0
        gain.value = Gain(n("points"),n("before"),n("after"),SystemClock.elapsedRealtime())
    }
    internal suspend fun clearBoard() = mutex.withLock {
        snapshot.value = Snapshot()
        gain.value = null
        dirty = false
    }
    internal suspend fun load(action: String = "read", name: String = "") = mutex.withLock {
        val old = snapshot.value
        val age = SystemClock.elapsedRealtime() - old.checked
        if (action == "read" && !dirty && old.checked != 0L && old.error.isBlank() &&
            age < minOf(60000L,old.board.time("ends")-old.board.time("now"))) return@withLock
        snapshot.value = old.copy(loading = true,error = "")
        dirty = false
        try {
            val result = WorkerApiClient.callFunction(url,"potatoLeague",mapOf(
                "action" to action, "name" to name, "ticket" to ticket.orEmpty()
            ),expectedUid = uid)
            check(Firebase.auth.currentUser?.uid == uid)
            ticket = result.str("ticket").ifEmpty { null }
            LeagueMembership.update(uid,owner) {
                prefs.edit().putString(key,ticket).putLong("login:$uid",login).apply()
            }
            if (ticket == null) gain.value = null
            if (result["week"] != old.board["week"]) gain.value = null
            val previous = if (old.board["week"] == result["week"] && old.board["simulated"] == result["simulated"])
                old.board.rows().mapIndexed { i,r -> r.str("key") to i+1 }.toMap() else emptyMap()
            snapshot.value = Snapshot(result,previous,SystemClock.elapsedRealtime(),
                previousRank=if(old.board["week"]==result["week"]) old.board.num("rank") else 0)
        } catch (e: CancellationException) {
            dirty = true
            snapshot.value = old
            throw e
        } catch (e: Exception) {
            val denied = e is WorkerApiException && e.code in listOf("permission-denied","unauthenticated")
            val message = when {
                denied -> "Sign in again on this device."
                e is WorkerApiException && e.code == "failed-precondition" -> e.message
                e is WorkerApiException && e.code == "resource-exhausted" -> "Too many requests. Try again in a minute."
                else -> "Couldn’t update the league. Check your connection."
            }
            snapshot.value = if (denied) Snapshot(error = message) else old.copy(error = message)
        }
    }
}
