package com.example.rivals

import android.content.Context
import com.example.R
import com.example.cloud.DeviceSession
import com.example.cloud.WorkerApiClient
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await
import okhttp3.*
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

private val roomClient by lazy { OkHttpClient.Builder().followRedirects(false)
    .followSslRedirects(false).retryOnConnectionFailure(false).build() }

internal class RivalSocket(private val uid: String, private val match: String,
    private val watch: ((Boolean) -> Unit)? = null,
    private val peer: (Int, Int) -> Unit) : WebSocketListener() {
    private val sequence = AtomicInteger()
    private val pending = ConcurrentHashMap<Int, CompletableDeferred<StateMap?>>()
    private val ended = CompletableDeferred<Unit>()
    @Volatile private var socket: WebSocket? = null
    val available get() = socket != null && !ended.isCompleted
    fun disconnect() { finish() }
    private fun current() = FirebaseAuth.getInstance().currentUser?.uid == uid

    suspend fun run(context: Context, opponent: String, pass: String) {
        var transport: WebSocket? = null
        try {
            val user = FirebaseAuth.getInstance().currentUser?.takeIf { it.uid == uid } ?: return
            val token = user.getIdToken(false).await().token ?: return
            val key = withContext(Dispatchers.IO) { DeviceSession.key(uid) }
            val base = context.getString(R.string.cloud_worker_base_url).trimEnd('/')
            if (!current() || !base.startsWith("https://")) return
            val request = Request.Builder().apply { if (watch != null) header("X-Rival-Lobby", "1") }.url("$base/rivals")
                .header("Authorization", "Bearer $token").header("X-Device-Key", key)
                .apply { if (pass.isNotBlank()) header("X-Rival-Pass", pass) }
                .header("X-Match", match).header("X-Opponent", opponent).build()
            transport = roomClient.newWebSocket(request, this)
            if (watch != null) {
                withTimeoutOrNull(29_000L) { ended.await() }
            } else {
                while (withTimeoutOrNull(31_500L) { ended.await() } == null) {
                    if (!available) break
                    val lease = withTimeoutOrNull(3000L) {
                        context.rivalCall(uid, mapOf("action" to "state", "liveId" to match,
                            "liveCode" to opponent, "foreground" to true, "renewSocket" to true))
                    } ?: break
                    val ticket = lease.text("socketPass")
                    if (ticket.isBlank() || exchange("renew", mapOf("ticket" to ticket), match) == null) break
                    // No second authentication when this lease covers the final bell.
                    if (lease.text("phase") == "playing" && lease.number("remaining") in 1..34000) {
                        withTimeoutOrNull(34_000L) { ended.await() }
                        break
                    }
                }
            }
        } catch (cancel: CancellationException) { throw cancel }
        catch (_: Exception) { /* Existing authenticated HTTP path stays available. */ }
        finally { finish(); transport?.cancel() }
    }

    suspend fun exchange(action: String, data: StateMap, id: String): StateMap? {
        val live = socket ?: return null
        if (id != match || !current()) return null
        val seq = sequence.incrementAndGet()
        val reply = CompletableDeferred<StateMap?>()
        pending[seq] = reply
        return try {
            val payload = JSONObject(data).put("action", action).put("id", match).put("seq", seq)
            if (!live.send(payload.toString())) null
            else withTimeoutOrNull(if (action == "answer") 2200L else 1400L) { reply.await() }?.takeIf { current() } ?: run { finish(); null }
        } finally { pending.remove(seq) }
    }

    override fun onOpen(webSocket: WebSocket, response: Response) {
        if (ended.isCompleted || !current()) webSocket.cancel() else { socket = webSocket; watch?.invoke(true) }
    }
    override fun onMessage(webSocket: WebSocket, text: String) {
        if (webSocket !== socket || !current()) return
        try {
            val msg = JSONObject(text)
            if (watch != null) { if (msg.optBoolean("wake")) watch.invoke(true); return }
            if (msg.has("peer") && msg.getString("id") == match) {
                peer(msg.getInt("index"), msg.getInt("peer"))
            } else {
                val result = msg.getJSONObject("result")
                if (result.getString("id") == match)
                    pending[msg.getInt("seq")]?.complete(WorkerApiClient.jsonObjectToMap(result))
            }
        } catch (_: Exception) { finish() }
    }
    private fun finish() {
        socket = null
        if (ended.complete(Unit)) watch?.invoke(false)
        pending.values.forEach { it.complete(null) }
    }
    override fun onClosing(webSocket: WebSocket, code: Int, reason: String) = finish()
    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = finish()
}
