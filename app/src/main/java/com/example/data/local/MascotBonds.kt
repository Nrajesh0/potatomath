package com.example.data.local

/** A bounded, deterministic profile field. No extra Firestore reads per companion. */
internal object MascotBonds {
    private val validId = Regex("mascot_[a-z0-9_]{1,48}")

    // Rei and Vespa have different catalog IDs in tester and Play builds.
    fun key(id: String) = when (id) {
        "mascot_dev_rei" -> "mascot_rei"
        "mascot_dev_vespa" -> "mascot_vespa"
        else -> id
    }

    fun decode(raw: String): Map<String, Int> {
        if (raw.isEmpty() || raw.length > 4096) return emptyMap()
        val values = mutableMapOf<String, Int>()
        for (pair in raw.split(',')) {
            val id = key(pair.substringBefore('='))
            val xp = pair.substringAfter('=', "").toIntOrNull() ?: continue
            if (xp in 1..9999 && validId.matches(id)) values[id] = maxOf(values[id] ?: 0, xp)
        }
        return values
    }

    private fun encode(values: Map<String, Int>): String =
        values.toSortedMap().entries.joinToString(",") { "${it.key}=${it.value}" }

    // Snapshot ownership once at upgrade. In particular, don't seed later unlocks.
    fun migrate(xp: Long, owned: Collection<String>): String {
        if (xp <= 0) return ""
        val amount = xp.coerceAtMost(9999).toInt()
        val ids = (listOf("mascot_pip") + owned).asSequence().map(::key)
            .filter(validId::matches).distinct().take(64)
        return encode(ids.associateWith { amount })
    }

    fun earn(raw: String, id: String, gain: Int): String {
        val target = key(id)
        if (gain <= 0 || !validId.matches(target)) return raw
        val values = decode(raw)
        val next = ((values[target] ?: 0) + gain.coerceAtMost(9999)).coerceAtMost(9999)
        return encode(values + (target to next)).takeIf { it.length <= 4096 } ?: raw
    }

    fun merge(local: String, remote: String): String {
        val merged = decode(local).toMutableMap()
        for ((id, xp) in decode(remote)) merged[id] = maxOf(merged[id] ?: 0, xp)
        return encode(merged).takeIf { it.length <= 4096 } ?: local
    }
}
