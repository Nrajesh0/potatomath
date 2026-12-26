package com.example.cloud

import android.content.Context
import android.content.SharedPreferences
import com.example.data.local.NumSparkDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** Mutations run under AccountRequests.serial. Only positive acknowledgement authorizes cleanup. */
internal object DeletionRecovery {
    private fun store(context: Context): SharedPreferences {
        val prefs = context.getSharedPreferences("pending_account_deletion", Context.MODE_PRIVATE)
        val old = prefs.getString("uid", null) ?: return prefs
        // Migrate the original one-record journal without losing an interrupted decision.
        check(prefs.edit().putString("op:$old", "legacy")
            .putBoolean("erase:$old", prefs.getBoolean("erase", false))
            .putBoolean("replace:$old", prefs.getBoolean("replace", false))
            .putBoolean("accepted:$old", prefs.getBoolean("accepted", false))
            .remove("uid").remove("erase").remove("replace").remove("accepted").commit())
        return prefs
    }

    suspend fun begin(context: Context, uid: String, erase: Boolean, replace: Boolean, receipt: String? = null) =
        withContext(Dispatchers.IO) {
            val prefs = store(context)
            check(!prefs.contains("op:$uid")) { "Check the previous deletion request first." }
            val guest = if (erase) null else NumSparkDatabase.guestFingerprint(context)
            check(prefs.edit().putString("op:$uid", receipt ?: java.util.UUID.randomUUID().toString())
                .putString("guest:$uid", guest).putBoolean("erase:$uid", erase)
                .putBoolean("replace:$uid", replace && !erase).commit())
        }

    private fun clear(prefs: SharedPreferences, uid: String) {
        val edit = prefs.edit()
        for (field in listOf("op", "accepted", "guest", "erase", "replace")) edit.remove("$field:$uid")
        check(edit.commit())
    }

    suspend fun forgetUnconfirmed(context: Context, uid: String) = withContext(Dispatchers.IO) {
        val prefs = store(context)
        if (!prefs.getBoolean("accepted:$uid", false)) clear(prefs, uid)
    }

    suspend fun pending(context: Context, uid: String): Boolean = withContext(Dispatchers.IO) {
        store(context).contains("op:$uid")
    }

    suspend fun receipt(context: Context, uid: String): String? = withContext(Dispatchers.IO) {
        store(context).getString("op:$uid", null)?.takeIf { it.length == 115 }
    }

    suspend fun accept(context: Context, uid: String) = withContext(NonCancellable + Dispatchers.IO) {
        val prefs = store(context)
        check(prefs.contains("op:$uid"))
        check(prefs.edit().putBoolean("accepted:$uid", true).commit())
        finish(context, prefs, uid)
    }

    private suspend fun finish(context: Context, prefs: SharedPreferences, uid: String) {
        NumSparkDatabase.handleDeletedCloudAccount(
            context, uid, prefs.getBoolean("erase:$uid", false), prefs.getBoolean("replace:$uid", false),
            // Legacy journals have no evidence of which Guest was reviewed.
            expectedGuest = prefs.getString("guest:$uid", null) ?: "unreviewed"
        )
        DeviceSession.erase(context, uid)
        com.example.league.LeagueMembership.erase(context, uid)
        check(context.getSharedPreferences("confirmed_backups", Context.MODE_PRIVATE).edit()
            .remove("cloud:$uid").remove("local:$uid").remove("time:$uid")
            .remove("generation:$uid").remove("xp:$uid").remove("rewardNotice:$uid").remove("rewardDue:$uid").commit())
        check(context.getSharedPreferences("deferred_saves", Context.MODE_PRIVATE).edit().remove(uid).commit())
        clear(prefs, uid)
    }

    suspend fun finishConfirmed(context: Context): String? = withContext(NonCancellable + Dispatchers.IO) {
        val prefs = store(context)
        val uid = prefs.all.keys.firstOrNull { it.startsWith("accepted:") && prefs.getBoolean(it, false) }
            ?.removePrefix("accepted:") ?: return@withContext null
        try {
            finish(context, prefs, uid)
        } catch (changed: com.example.data.local.GuestChangedException) {
            throw GuestConflict(uid, checkNotNull(prefs.getString("op:$uid", null)), changed.fingerprint)
        }
        uid
    }

    class GuestConflict(val uid: String, val operation: String, val fingerprint: String) : Exception()

    suspend fun reviewGuest(context: Context, conflict: GuestConflict, replace: Boolean) = withContext(Dispatchers.IO) {
        val prefs = store(context)
        val uid = conflict.uid
        check(prefs.getBoolean("accepted:$uid", false) && prefs.getString("op:$uid", null) == conflict.operation)
        check(prefs.edit().putBoolean("erase:$uid", !replace).putBoolean("replace:$uid", replace)
            .putString("guest:$uid", conflict.fingerprint).commit())
    }

    suspend fun unresolved(context: Context): List<String> = withContext(Dispatchers.IO) {
        store(context).all.keys.filter { it.startsWith("op:") }.map { it.removePrefix("op:") }
    }

    suspend fun confirmReceipt(context: Context, uid: String, deferCleanup: Boolean = false): Boolean {
        val ticket = receipt(context, uid) ?: return false
        val accepted = try {
            WorkerApiClient.deletionAccepted(context.getString(com.example.R.string.cloud_worker_base_url), uid, ticket)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            com.example.Reliability.report(com.example.ReliabilityIssue.DELETION_CHECK_FAILED)
            false
        }
        if (!accepted) return false
        return AccountRequests.serial {
            if (receipt(context, uid) != ticket) return@serial false
            if (deferCleanup) withContext(Dispatchers.IO) {
                check(store(context).edit().putBoolean("accepted:$uid", true).commit())
            } else accept(context, uid)
            true
        }
    }
}
