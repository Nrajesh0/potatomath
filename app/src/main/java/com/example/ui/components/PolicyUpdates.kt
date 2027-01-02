package com.example.ui.components

import android.content.Context
import android.util.AtomicFile
import java.io.File
import java.io.InputStream
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

internal data class PolicyCopy(
    val revision: Long,
    val date: String,
    val entries: List<Pair<String, String>>
)

internal object PolicyUpdates : LegalReader("privacy", 11)
internal object TermsUpdates : LegalReader("terms", 9)

internal open class LegalReader(private val kind: String, private val minimum: Int) {
    val BUNDLED = if (kind == "privacy") 2027010203L else 2027010202L
    private val LIMIT = 65536
    private val ENDPOINT = "https://potatomath.net/${kind}-v1.json"
    private val lock = Mutex()

    internal fun parse(bytes: ByteArray): PolicyCopy? = runCatching {
        require(bytes.size in 1..LIMIT)
        val json = JSONObject(bytes.decodeToString(throwOnInvalidSequence = true))
        require(json.getString("document") == "potato-math-${kind}-v1")
        val version = json.getLong("revision")
        require(version in BUNDLED..2999123199L)
        val date = json.getString("date")
        val format = java.text.SimpleDateFormat("MMMM d, yyyy", java.util.Locale.US)
        format.isLenient = false
        format.timeZone = java.util.TimeZone.getTimeZone("UTC")
        val day = requireNotNull(format.parse(date))
        require(format.format(day) == date)
        format.applyPattern("yyyyMMdd")
        require(format.format(day).toLong() == version / 100)
        val rows = json.getJSONArray("sections")
        require(rows.length() in minimum..40)
        val entries = List(rows.length()) { index ->
            val row = rows.getJSONObject(index)
            val title = row.get("title") as String
            val body = row.get("body") as String
            require(title.isNotBlank() && title.length <= 140 && body.isNotBlank() && body.length <= 8000)
            require(listOf(title, body).none { it.contains('<') || it.contains('>') })
            require(kind != "terms" || !body.trimEnd().endsWith(":"))
            title to body
        }
        val content = entries.joinToString("\n") { it.second }
        require("support@potatomath.net" in content)
        if (kind == "privacy") require(listOf( "Delete cloud account", "Rivals", "Google Play",
            "https://potatomath.net/delete-account", "https://potatomath.net/privacy-policy").all { it in content })
        PolicyCopy(version, date, entries)
    }.getOrNull()

    private fun file(context: Context) = AtomicFile(File(context.noBackupFilesDir, "${kind}-v1.json"))

    internal fun bounded(stream: InputStream): ByteArray {
        val buffer = ByteArray(LIMIT + 1)
        var used = 0
        while (used <= LIMIT) {
            val count = stream.read(buffer, used, buffer.size - used)
            if (count < 0) return buffer.copyOf(used)
            require(count > 0)
            used += count
        }
        error("Oversized privacy notice")
    }

    private fun read(context: Context) = runCatching {
        file(context).openRead().use { parse(bounded(it)) }
    }.getOrNull()

    suspend fun cached(context: Context) = withContext(Dispatchers.IO) {
        lock.withLock { read(context)?.takeIf { it.revision > BUNDLED } }
    }

    private fun download(): ByteArray {
        val connection = URL(ENDPOINT).openConnection() as HttpsURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.useCaches = false
            connection.connectTimeout = 4000
            connection.readTimeout = 4000
            connection.setRequestProperty("Accept", "application/json")
            require(connection.responseCode == 200)
            require(connection.contentType?.substringBefore(';')?.trim() == "application/json")
            require(connection.contentLength <= LIMIT)
            return connection.inputStream.use { bounded(it) }
        } finally {
            connection.disconnect()
        }
    }

    suspend fun refresh(context: Context, fetch: () -> ByteArray = ::download): PolicyCopy? =
        withContext(Dispatchers.IO) {
            val bytes = runCatching { fetch() }.getOrNull() ?: return@withContext null
            val fresh = parse(bytes) ?: return@withContext null
            lock.withLock {
                val current = read(context)
                if (fresh.revision < (current?.revision ?: BUNDLED)) return@withLock null
                if (current?.revision == fresh.revision) return@withLock current
                if (fresh.revision > BUNDLED) runCatching {
                    val cache = file(context)
                    val out = cache.startWrite()
                    try {
                        out.write(bytes)
                        cache.finishWrite(out)
                    } catch (e: Exception) {
                        cache.failWrite(out)
                        throw e
                    }
                }
                fresh
            }
        }
}
