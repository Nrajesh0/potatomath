package com.example.data.model

import androidx.compose.runtime.mutableStateOf
import com.example.cloud.UpdatePrompt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

internal data class Campaign(val mode: String, val price: Int, val start: Long, val end: Long)
internal data class CompanionFeed(
    val rows: Map<String, Campaign>,
    val update: UpdatePrompt? = null,
    val fetched: Long = 0
) {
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
            require(list.length() <= 8)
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
            return CompanionFeed(rows, update, now)
        }

        suspend fun refresh() {
            val feed = withContext(Dispatchers.IO) {
                val c = URL("https://potatomath-api.byrj-dev.workers.dev/companions").openConnection() as HttpURLConnection
                try {
                    c.instanceFollowRedirects = false
                    c.connectTimeout = 5000
                    c.readTimeout = 5000
                    if (c.responseCode != 200) return@withContext null
                    val json = c.inputStream.bufferedReader().use { it.readText() }
                    parse(JSONObject(json), System.currentTimeMillis())
                } catch (_: Exception) { null } finally { c.disconnect() }
            }
            if (feed != null) current.value = feed
            else current.value = current.value.copy(rows = current.value.rows.filterValues { it.mode != "live" }, update = null)
        }
    }
}
