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
    private val peer: (Int, Int) -> Unit) : WebSocketListener() {
    private val sequence = AtomicInteger()
    private val pending = ConcurrentHashMap<Int, CompletableDeferred<StateMap?>>()
    private val ended = CompletableDeferred<Unit>()
    @Volatile private var socket: WebSocket? = null
    private fun current() = FirebaseAuth.getInstance().currentUser?.uid == uid

    suspend fun run(context: Context, opponent: String, pass: String) {
        var transport: WebSocket? = null
        try {
            val user = FirebaseAuth.getInstance().currentUser?.takeIf { it.uid == uid } ?: return
            val token = user.getIdToken(false).await().token ?: return
            val key = withContext(Dispatchers.IO) { DeviceSession.key(uid) }
            val base = context.getString(R.string.cloud_worker_base_url).trimEnd('/')
            if (!current() || !base.startsWith("https://")) return
            val request = Request.Builder().url("$base/rivals")
                .header("Authorization", "Bearer $token").header("X-Device-Key", key)
                .apply { if (pass.isNotBlank()) header("X-Rival-Pass", pass) }
                .header("X-Match", match).header("X-Opponent", opponent).build()
            transport = roomClient.newWebSocket(request, this)
            withTimeoutOrNull(32_000L) { ended.await() }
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
            else withTimeoutOrNull(1400L) { reply.await() }?.takeIf { current() }
        } finally { pending.remove(seq) }
    }

    override fun onOpen(webSocket: WebSocket, response: Response) {
        if (ended.isCompleted || !current()) webSocket.cancel() else socket = webSocket
    }
    override fun onMessage(webSocket: WebSocket, text: String) {
        if (webSocket !== socket || !current()) return
        try {
            val msg = JSONObject(text)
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
        ended.complete(Unit)
        pending.values.forEach { it.complete(null) }
    }
    override fun onClosing(webSocket: WebSocket, code: Int, reason: String) = finish()
    override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = finish()
}
