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
        auth: FirebaseAuth = Firebase.auth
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

        val initialToken = user.getIdToken(false).await()?.token
            ?: throw WorkerApiException(code = "unauthenticated", message = "Missing authentication token.")

        val firstAttempt = executePost(cleanBase, functionName, initialToken, payload)
        if (firstAttempt.statusCode == 401) {
            val refreshedToken = user.getIdToken(true).await()?.token
            if (!refreshedToken.isNullOrBlank() && refreshedToken != initialToken) {
                return parseSuccessOrThrow(executePost(cleanBase, functionName, refreshedToken, payload))
            }
        }
        return parseSuccessOrThrow(firstAttempt)
    }

    private data class HttpResult(
        val statusCode: Int,
        val body: String
    )

    private suspend fun executePost(
        cleanBase: String,
        functionName: String,
        idToken: String,
        payload: Map<String, Any?>
    ): HttpResult = withContext(Dispatchers.IO) {
        val url = URL("$cleanBase/$functionName")
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 30_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer $idToken")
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
            val text = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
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

    private fun parseSuccessOrThrow(res: HttpResult): Map<String, Any?> {
        val root = try {
            if (res.body.isBlank()) JSONObject() else JSONObject(res.body)
        } catch (_: Exception) {
            JSONObject()
        }
        if (res.statusCode in 200..299) {
            val resultObj = root.optJSONObject("result") ?: root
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
