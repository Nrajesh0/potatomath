package com.example.cloud

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class WorkerApiException(
    val code: String,
    override val message: String
) : Exception(message)

object WorkerApiClient {

    suspend fun callFunction(
        baseUrl: String,
        functionName: String,
        payload: Map<String, Any?> = emptyMap(),
        auth: FirebaseAuth = Firebase.auth,
        expectedUid: String? = auth.currentUser?.uid
    ): Map<String, Any?> {
        val cleanBase = baseUrl.trim().trimEnd('/')
        if (cleanBase.isBlank()) {
            throw WorkerApiException(
                code = "unavailable",
                message = "Cloud backend URL is not configured yet."
            )
        }
        val user = auth.currentUser
            ?: throw WorkerApiException(code = "unauthenticated", message = "Sign in required.")

        fun checkAccount() {
            if (user.uid != expectedUid || auth.currentUser?.uid != expectedUid) {
                throw WorkerApiException("unauthenticated", "Your account changed. Please try again.")
            }
        }
        checkAccount()
        val initialToken = user.getIdToken(false).await()?.token
            ?: throw WorkerApiException("unauthenticated", "Missing authentication token.")
        checkAccount()
        val requestData = payload + ("deviceKey" to withContext(Dispatchers.IO) { DeviceSession.key(user.uid) })
        checkAccount()
        var response = executePost(cleanBase, functionName, initialToken, requestData)
        checkAccount()
        if (response.statusCode == 401) {
            val refreshedToken = user.getIdToken(true).await()?.token
            checkAccount()
            if (!refreshedToken.isNullOrBlank() && refreshedToken != initialToken) {
                response = executePost(cleanBase, functionName, refreshedToken, requestData)
                checkAccount()
            }
        }
        return parseSuccessOrThrow(response)
    }

    internal fun readResponse(stream: java.io.InputStream): String {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val size = stream.read(buffer)
            if (size < 0) break
            if (out.size() + size > 512 * 1024) {
                throw WorkerApiException("internal", "Cloud response too large.")
            }
            out.write(buffer, 0, size)
        }
        return out.toString("UTF-8")
    }

    internal data class HttpResult(
        val statusCode: Int,
        val body: String
    )

    internal suspend fun deletionAccepted(base: String, uid: String, receipt: String): Boolean {
        val response = executePost(base.trimEnd('/'), "deletionStatus", null,
            mapOf("uid" to uid, "receipt" to receipt))
        return parseSuccessOrThrow(response)["accepted"] == true
    }

    private suspend fun executePost(
        cleanBase: String,
        functionName: String,
        idToken: String?,
        payload: Map<String, Any?>
    ): HttpResult = withContext(Dispatchers.IO) {
        val url = URL("$cleanBase/$functionName")
        if (url.protocol != "https") throw WorkerApiException("unavailable", "Secure connection required.")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            instanceFollowRedirects = false
            requestMethod = "POST"
            connectTimeout = if (functionName in listOf("rivals", "deletionStatus")) 4_000 else 15_000
            readTimeout = if (functionName in listOf("rivals", "deletionStatus")) 5_000 else 30_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
            if (idToken != null) setRequestProperty("Authorization", "Bearer $idToken")
        }
        try {
            val bodyJson = JSONObject().apply {
                put("data", toJsonValue(payload))
            }.toString()
            conn.outputStream.use { os ->
                os.write(bodyJson.toByteArray(Charsets.UTF_8))
            }
            val status = conn.responseCode
            val stream = if (status in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.use(::readResponse).orEmpty()
            HttpResult(statusCode = status, body = text)
        } catch (e: IOException) {
            throw WorkerApiException(
                code = "unavailable",
                message = e.localizedMessage ?: "Network error contacting cloud backend."
            )
        } finally {
            conn.disconnect()
        }
    }

    internal fun parseSuccessOrThrow(res: HttpResult): Map<String, Any?> {
        val root = try {
            if (res.body.isBlank()) JSONObject() else JSONObject(res.body)
        } catch (_: Exception) {
            JSONObject()
        }
        if (res.statusCode in 200..299) {
            val resultObj = root.optJSONObject("result")?.takeUnless { root.has("error") }
                ?: throw WorkerApiException("internal", "Invalid cloud response. Please try again.")
            return jsonObjectToMap(resultObj)
        }
        val errObj = root.optJSONObject("error")
        val code = errObj?.optString("code").orEmpty().ifBlank {
            when (res.statusCode) {
                400 -> "invalid-argument"
                401 -> "unauthenticated"
                403 -> "permission-denied"
                404 -> "not-found"
                409 -> "already-exists"
                412 -> "failed-precondition"
                429 -> "resource-exhausted"
                502, 503 -> "unavailable"
                504 -> "deadline-exceeded"
                else -> "internal"
            }
        }
        val msg = errObj?.optString("message").orEmpty().ifBlank {
            "Cloud request failed (${res.statusCode})."
        }
        throw WorkerApiException(code = code, message = msg)
    }

    private fun toJsonValue(value: Any?): Any = when (value) {
        null -> JSONObject.NULL
        is JSONObject, is JSONArray, is Boolean, is Number, is String -> value
        is Map<*, *> -> JSONObject().apply {
            value.forEach { (k, v) ->
                if (k != null) put(k.toString(), toJsonValue(v))
            }
        }
        is Iterable<*> -> JSONArray().apply {
            value.forEach { put(toJsonValue(it)) }
        }
        is Array<*> -> JSONArray().apply {
            value.forEach { put(toJsonValue(it)) }
        }
        else -> value.toString()
    }

    private fun jsonObjectToMap(obj: JSONObject): Map<String, Any?> {
        val out = LinkedHashMap<String, Any?>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            out[k] = fromJsonValue(obj.get(k))
        }
        return out
    }

    private fun fromJsonValue(value: Any?): Any? = when (value) {
        null, JSONObject.NULL -> null
        is JSONObject -> jsonObjectToMap(value)
        is JSONArray -> List(value.length()) { idx -> fromJsonValue(value.get(idx)) }
        else -> value
    }
}
