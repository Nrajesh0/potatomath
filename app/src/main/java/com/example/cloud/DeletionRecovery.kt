package com.example.cloud

import android.content.Context
import com.example.data.local.NumSparkDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** Only one deletion can run on the device at a time (AccountRequests.serial).
 * Never infer acceptance from a missing profile, expired login or network failure. */
internal object DeletionRecovery {
    private fun store(context: Context) =
        context.getSharedPreferences("pending_account_deletion", Context.MODE_PRIVATE)

    suspend fun begin(context: Context, uid: String, erase: Boolean, replace: Boolean) =
        withContext(Dispatchers.IO) {
            val prefs = store(context)
            check(!prefs.getBoolean("accepted", false)) { "Restart to finish local cleanup first." }
            check(prefs.edit().clear().putString("uid", uid)
                .putBoolean("erase", erase).putBoolean("replace", replace && !erase).commit()) {
                "Could not save your deletion choice. Free some storage and retry."
            }
        }

    suspend fun forgetUnconfirmed(context: Context, uid: String) = withContext(Dispatchers.IO) {
        val prefs = store(context)
        if (prefs.getString("uid", null) == uid && !prefs.getBoolean("accepted", false)) {
            // A failed best-effort discard must not mask a reauthentication request.
            prefs.edit().clear().apply()
        }
    }

    suspend fun pending(context: Context, uid: String): Boolean = withContext(Dispatchers.IO) {
        store(context).getString("uid", null) == uid
    }

    suspend fun accept(context: Context, uid: String) = withContext(NonCancellable + Dispatchers.IO) {
        val prefs = store(context)
        check(prefs.getString("uid", null) == uid)
        check(prefs.edit().putBoolean("accepted", true).commit())
        finishConfirmed(context)
    }

    // Called before opening the first database after a process restart.
    suspend fun finishConfirmed(context: Context): String? = withContext(NonCancellable + Dispatchers.IO) {
        val prefs = store(context)
        if (!prefs.getBoolean("accepted", false)) return@withContext null
        val uid = requireNotNull(prefs.getString("uid", null))
        NumSparkDatabase.handleDeletedCloudAccount(
            context, uid, prefs.getBoolean("erase", false), prefs.getBoolean("replace", false)
        )
        DeviceSession.erase(context, uid)
        check(prefs.edit().clear().commit())
        uid
    }
}
