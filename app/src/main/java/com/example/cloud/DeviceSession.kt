package com.example.cloud

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

internal sealed interface DeviceAccess {
    data object Checking : DeviceAccess
    data class Active(val generation: String) : DeviceAccess
    data class Confirm(val generation: String) : DeviceAccess
    data object Retry : DeviceAccess
    data object ServiceUnavailable : DeviceAccess
    data object Reauthenticate : DeviceAccess
    data object Moved : DeviceAccess
    data object Deleting : DeviceAccess
}

internal fun deviceAccess(response: Map<String, Any?>): DeviceAccess {
    val generation = (response["generation"] as? String)?.takeIf { it.isNotBlank() }
    return when (response["status"]) {
        "active" -> DeviceAccess.Active(generation ?: return DeviceAccess.Retry)
        "confirm" -> DeviceAccess.Confirm(generation ?: return DeviceAccess.Retry)
        "moved" -> DeviceAccess.Moved
        "reauth" -> DeviceAccess.Reauthenticate
        "deleting" -> DeviceAccess.Deleting
        else -> DeviceAccess.Retry
    }
}

internal object DeviceSession {
    private val context get() = FirebaseApp.getInstance().applicationContext
    private fun store(context: Context) = context.getSharedPreferences("active_device", Context.MODE_PRIVATE)
    private val prefs get() = store(context)

    fun erase(context: Context, uid: String) {
        check(store(context).edit().remove("key:$uid").remove("generation:$uid")
            .remove("login:$uid").remove("review:$uid").commit())
    }

    // Separate installation secrets per account. Persist before submitting, so
    // losing the reply never requires another takeover on the same phone.
    @Synchronized
    fun key(uid: String): String {
        val name = "key:$uid"
        prefs.getString(name, null)?.let { return it }
        val secret = (UUID.randomUUID().toString() + UUID.randomUUID()).replace("-", "")
        check(prefs.edit().putString(name, secret).commit())
        return secret
    }

    fun needsReview(uid: String) = prefs.getBoolean("review:$uid", false)
    fun reviewed(uid: String) { prefs.edit().remove("review:$uid").apply() }

    fun forget(uid: String) {
        prefs.edit().remove("generation:$uid").remove("login:$uid").apply()
    }

    suspend fun cached(uid: String, login: Long): DeviceAccess.Active? = withContext(Dispatchers.IO) {
        if (login <= 0 || prefs.getLong("login:$uid", -1) != login || !prefs.contains("key:$uid")) {
            return@withContext null
        }
        prefs.getString("generation:$uid", null)?.let { DeviceAccess.Active(it) }
    }

    private val blockedUntil = java.util.concurrent.ConcurrentHashMap<String, Long>()

    suspend fun claim(uid: String, confirm: String? = null, resume: Boolean = false, onReceipt: ((String) -> Unit)? = null): DeviceAccess {
        val user = Firebase.auth.currentUser
        check(user != null && user.uid == uid)
        if (android.os.SystemClock.elapsedRealtime() < (blockedUntil[uid] ?: 0L)) {
            throw WorkerApiException("resource-exhausted", "Wait a minute before checking again.")
        }
        val response = try {
            WorkerApiClient.callFunction(
                baseUrl = context.getString(R.string.cloud_worker_base_url),
                functionName = "claimDevice",
                expectedUid = uid,
                payload = mapOf("confirmGeneration" to confirm, "resume" to resume, "deletionReceipt" to (onReceipt != null))
            )
        } catch (error: WorkerApiException) {
            if (error.code == "resource-exhausted") blockedUntil[uid] = android.os.SystemClock.elapsedRealtime() + 60000L
            throw error
        }
        blockedUntil.remove(uid)
        val result = deviceAccess(response)
        (response["receipt"] as? String)?.takeIf { it.length == 115 }?.let { onReceipt?.invoke(it) }
        if (result is DeviceAccess.Active) withContext(Dispatchers.IO) {
            check(Firebase.auth.currentUser?.uid == uid)
            val edit = prefs.edit()
            if (!resume) edit.putBoolean("review:$uid", true)
            check(edit.putString("generation:$uid", result.generation)
                .putLong("login:$uid", user.metadata?.lastSignInTimestamp ?: 0L).commit())
        }
        return result
    }
}
