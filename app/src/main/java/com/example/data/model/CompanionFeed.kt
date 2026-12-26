package com.example.data.model

import androidx.compose.runtime.mutableStateOf
import com.example.cloud.UpdatePrompt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

internal data class HomeNotice(
    val id: String, val title: String, val message: String, val end: Long,
    val minBuild: Int, val maxBuild: Int
) {
    fun visible(build: Int, fetched: Long, now: Long) =
        build in minBuild..maxBuild && now < end && now - fetched in 0L until 180000L
}

internal data class Campaign(val mode: String, val price: Int, val start: Long, val end: Long)
internal data class CompanionFeed(
    val rows: Map<String, Campaign>,
    val update: UpdatePrompt? = null,
    val fetched: Long = 0,
    val released: Set<String> = emptySet(),
    val notice: HomeNotice? = null
) {
    fun allowsOwned(id: String, developer: Boolean): Boolean =
        developer || id == "mascot_frost_queen" || id in released || mode(id) == "live"

    fun mode(id: String, now: Long = System.currentTimeMillis()): String {
        val row = rows[id] ?: return "hidden"
        if (row.mode == "live" && (now !in row.start until row.end || now - fetched !in 0L..180000L)) return "hidden"
        return row.mode
    }

    companion object {
        val current = mutableStateOf(CompanionFeed(mapOf(
            "mascot_frost_queen" to Campaign("legacy", 6000, 0, 0),
            "mascot_rio" to Campaign("soon", 5500, 0, 0)
        )))

        fun parse(raw: JSONObject, now: Long): CompanionFeed {
            val list = raw.getJSONArray("rows")
            require(list.length() <= 64)
            val rows = buildMap<String, Campaign> {
                for (i in 0 until list.length()) {
                    val item = list.getJSONObject(i)
                    val id = item.getString("id")
                    val mode = item.getString("mode")
                    val price = item.getInt("price")
                    require(price in 1..99999 && id !in keys)
                    require(mode in setOf("live","soon") || mode == "legacy" && id == "mascot_frost_queen")
                    put(id, Campaign(mode, price, item.getLong("start"), item.getLong("end")))
                }
            }
            val update = raw.optJSONObject("update")?.let {
                UpdatePrompt(it.getLong("targetCode"), it.getString("title").take(60),
                    it.getString("message").take(240), it.getLong("reminderHours"))
            }
            val released = buildSet<String> {
                val ids = raw.optJSONArray("released")
                if (ids != null) for (i in 0 until ids.length()) add(ids.getString(i))
                rows.filterValues { it.mode == "live" }.keys.forEach { add(it) }
            }
            val notice = raw.optJSONObject("notice")?.let { n ->
                val id = n.optString("id")
                val title = n.optString("title").trim()
                val message = n.optString("message").trim()
                val start = n.optLong("start")
                val end = n.optLong("end")
                val min = n.optInt("minBuild")
                val max = n.optInt("maxBuild")
                if (id.length == 36 && title.length in 1..60 && message.length in 1..280 &&
                    start > 0 && now in start until end && min in 1..max
                ) HomeNotice(id, title, message, end, min, max) else null
            }
            return CompanionFeed(rows, update, now, released, notice)
        }

        fun restore(cache: android.content.SharedPreferences) {
            val existing = current.value
            val known = cache.getStringSet("released", emptySet()).orEmpty()
            if (!existing.released.containsAll(known)) current.value = existing.copy(released = existing.released + known)
        }

        suspend fun refresh(cache: android.content.SharedPreferences) {
            val feed = withContext(Dispatchers.IO) {
                val c = URL("https://potatomath-api.byrj-dev.workers.dev/companions?roster=2").openConnection() as HttpURLConnection
                try {
                    c.instanceFollowRedirects = false
                    c.connectTimeout = 5000
                    c.readTimeout = 5000
                    if (c.responseCode != 200) return@withContext null
                    val json = c.inputStream.bufferedReader().use { it.readText() }
                    parse(JSONObject(json), System.currentTimeMillis())
                } catch (_: Exception) { null } finally { c.disconnect() }
            }
            if (feed != null) {
                val known = feed.released + current.value.released
                if (known != current.value.released) cache.edit().putStringSet("released", known).apply()
                current.value = feed.copy(released = known)
            }
            else current.value = current.value.copy(rows = current.value.rows.filterValues { it.mode != "live" }, update = null, notice = null)
        }
    }
}
