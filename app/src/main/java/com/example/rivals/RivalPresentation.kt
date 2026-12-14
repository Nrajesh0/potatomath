package com.example.rivals

internal typealias StateMap = Map<String, Any?>
internal typealias Send = (String, StateMap) -> Unit
internal fun StateMap.text(name: String) = this[name] as? String ?: ""
internal fun StateMap.number(name: String) = (this[name] as? Number)?.toInt() ?: 0
internal fun StateMap.people() = (get("friends") as? List<*>)?.filterIsInstance<Map<*, *>>().orEmpty()
internal val modes = linkedMapOf("Mixed" to "Mixed", "+" to "Addition", "−" to "Subtraction", "×" to "Multiplication", "÷" to "Division")
internal fun StateMap.rules() = "${modes[text("mode")] ?: "Mixed"}  ·  ${text("level")}  ·  ${number("seconds").takeIf { it > 0 } ?: 60}s  ·  ${text("format").ifBlank { "Sprint" }}"

internal fun StateMap.friendCodeProblem(code: String): String = when {
    code.isEmpty() -> ""
    code == text("code") -> "That’s your code. Enter your friend’s instead."
    people().any { it["code"] == code } -> "Check Friends for this player or a pending request."
    code.length == 6 && code.startsWith("0") -> "Check your friend’s code. It can’t start with zero."
    else -> ""
}

internal fun StateMap.canRequest(code: String) =
    code.length == 6 && code.all { it in '0'..'9' } && friendCodeProblem(code).isEmpty()

internal fun StateMap.correctCount(): Int {
    val attempts = number("index").coerceAtLeast(0)
    val penalty = if (text("format") == "Accuracy") 3 else 1
    return ((number("score") + attempts * penalty) / (2 + penalty)).coerceIn(0, attempts)
}

@Suppress("UNCHECKED_CAST")
internal fun StateMap.records(key: String) = (this[key] as? List<*>)?.mapNotNull { it as? StateMap }.orEmpty()

internal fun StateMap.incomingRef(): String = if (text("phase") == "invited") text("id")
    else records("friends").firstOrNull { it.text("status") == "received" }?.text("linkId").orEmpty()

// Only live frames omit lobby metadata. A full reply always replaces the
// previous state, including on account removal, cancellation and settlement.
internal fun StateMap.withRivalReply(reply: StateMap): StateMap {
    if (reply["liveOnly"] != true) return reply
    check(text("id").isNotEmpty() && text("id") == reply.text("id"))
    check(reply.text("phase") in listOf("playing", "countdown"))
    return filterKeys { it in lobbyFields } + reply
}

private val lobbyFields = setOf("code", "friends", "alerts", "opponent", "mascot", "peerMascot",
    "rewards", "rewardCount", "rewardDays")

internal fun rivalPollInterval(phase: String, opened: Boolean, alerts: Boolean): Long = when (phase) {
    "ready" -> 1100L
    "countdown" -> 5000L // the server deadline wakes us for the first question
    "playing" -> 2200L
    "waiting", "invited" -> 2400L
    else -> when {
        opened -> 12000L
        alerts -> 40000L // FCM wakes immediately, fallback fits the 55s presence window
        else -> 30000L
    }
}

internal fun needsRivalPoll(phase: String, sinceReply: Long, untilChange: Long): Boolean =
    phase !in listOf("playing", "countdown") || sinceReply !in 0L..2199L || untilChange <= 0L

internal fun rivalRetryDelay(failures: Int): Long = when {
    failures <= 0 -> 0L
    failures >= 6 -> 60_000L
    else -> 2_000L shl (failures - 1)
}
