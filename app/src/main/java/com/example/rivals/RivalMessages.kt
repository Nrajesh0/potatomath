package com.example.rivals

import android.app.*
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.cloud.WorkerApiClient
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout

internal val rivalTokenVersion = MutableStateFlow(0L)
internal val refreshInvites = MutableStateFlow(0L)
internal val pendingInvite = MutableStateFlow<Pair<String,String>?>(null)
internal fun captureInvite(intent: Intent) {
    val ref = intent.getStringExtra("rivalRef") ?: return
    val uid = intent.getStringExtra("rivalAccount") ?: return
    intent.removeExtra("rivalRef")
    if (ref.length != 36 || FirebaseAuth.getInstance().currentUser?.uid != uid) return
    pendingInvite.value = uid to ref
    refreshInvites.value++
}

internal fun Context.canNotifyRivals(): Boolean {
    val manager = getSystemService(NotificationManager::class.java) ?: return false
    return manager.areNotificationsEnabled() && (Build.VERSION.SDK_INT < 26 ||
        manager.getNotificationChannel("private_duels")?.importance != NotificationManager.IMPORTANCE_NONE)
}

internal const val INVITE_NOTIFICATION = 8437

internal suspend fun Context.rivalCall(uid: String, payload: Map<String, Any?>) =
    WorkerApiClient.callFunction(getString(R.string.cloud_worker_base_url), "rivals", payload + mapOf("protocol" to 2, "rewardVersion" to 1, "roomVersion" to 1), expectedUid = uid)

class RivalMessages : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        // Ordinary invite pushes must not invalidate the token receipt.
        rivalTokenVersion.value++
        refreshInvites.value++
    }

    override fun onMessageReceived(message: RemoteMessage) {
        if (message.data["rivals"] != "refresh") return
        val alreadyOpen = foreground
        refreshInvites.value++
        // The resumed screen handles refreshInvites and verifies the request.
        if (alreadyOpen || !canNotifyRivals()) return
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        // A token may outlive a sign-out or device transfer. Never display the payload.
        val state = runCatching {
            runBlocking { withTimeout(6000) { rivalCall(uid, mapOf("action" to "state")) } }
        }.getOrNull() ?: return
        if (state["alerts"] != true || FirebaseAuth.getInstance().currentUser?.uid != uid) return
        val ref = message.data["ref"] ?: return
        if (ref !in state.incomingRefs()) return
        val invite = state["phase"] == "invited" && ref == state.text("id")
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (!canNotifyRivals() || foreground) return
        val channel = "private_duels"
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(
            NotificationChannel(channel, "Duel invitations", NotificationManager.IMPORTANCE_HIGH)
        )
        val intent = Intent(this, MainActivity::class.java)
            .putExtra("rivalAccount", uid).putExtra("rivalRef", ref)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val tap = PendingIntent.getActivity(this, ref.hashCode(), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(this, channel)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(if (invite) "New duel invitation" else "New friend request")
            .setContentText("Open Potato Math to review it.")
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setOnlyAlertOnce(true)
            .setTimeoutAfter(if (invite) (state["remaining"] as? Number)?.toLong() ?: 90000L else 90000L)
            .setAutoCancel(true).setContentIntent(tap).build()
        runCatching { manager.notify(ref, INVITE_NOTIFICATION, notification) }
    }

    companion object { @Volatile internal var foreground = false }
}
