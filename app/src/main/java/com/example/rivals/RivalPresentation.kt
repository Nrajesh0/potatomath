package com.example.rivals

internal typealias StateMap = Map<String, Any?>
// Keep a stable slot in Games. Only a confirmed session carries a launch action.
data class RivalsEntry(val label: String, val open: (() -> Unit)? = null)

internal fun rivalEntry(state: StateMap, online: Boolean, retrying: Boolean, open: () -> Unit): RivalsEntry =
    when {
        !online -> RivalsEntry("Waiting for connection")
        state["enabled"] == true -> RivalsEntry("Play a friend", open)
        state["updateRequired"] == true -> RivalsEntry("Update to play")
        state["enabled"] == false -> RivalsEntry("Currently unavailable")
        retrying -> RivalsEntry("Reconnecting…")
        else -> RivalsEntry("Connecting…")
    }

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

internal fun StateMap.incomingRefs(): List<String> = buildList {
    if (text("phase") == "invited" && friendFor(text("opponent"))?.get("muted") != true)
        add(text("id"))
    records("friends").filter { it.text("status") == "received" && it["muted"] != true }
        .forEach { add(it.text("linkId")) }
}.filter(String::isNotBlank).distinct()

internal fun StateMap.incomingRef() = incomingRefs().firstOrNull().orEmpty()

@Suppress("UNCHECKED_CAST")
internal fun StateMap.previousDuel(): StateMap? {
    if (text("phase") !in setOf("invited", "waiting", "ready")) return null
    val previous = this["previousResult"] as? StateMap ?: return null
    return previous.takeIf { it.text("id").isNotBlank() && it.text("id") != text("id") }
}

internal fun StateMap.earnedRoundId(): String {
    val round = if (text("phase") == "result") this else previousDuel()
    return round?.takeIf { it.text("reason") == "earned" || it.number("entryPaid") > 0 }?.text("id").orEmpty()
}

// Only advance the local queue by indices confirmed for this particular duel.
// A delayed previous round can never consume answers from the next one.
internal fun StateMap.remainingAnswers(prior: StateMap, pending: List<Int>): List<Int> {
    if (text("phase") != "playing" || text("id") != prior.text("id")) return emptyList()
    val advanced = number("index") - prior.number("index")
    check(advanced >= 0) { "Outdated round response" }
    return pending.drop(advanced)
}

internal fun rivalReadBack(action: String, code: String) =
    action in setOf("join", "ready", "cancel", "leave", "invite", "add", "accept", "withdraw", "decline",
        "unfriend", "block", "unblock", "mute", "alias") &&
        code in setOf("unavailable", "deadline-exceeded", "internal", "already-exists", "failed-precondition")

// Only live frames omit lobby metadata. A full reply always replaces the
// previous state, including on account removal, cancellation and settlement.
internal fun StateMap.withRivalReply(reply: StateMap): StateMap {
    if (reply["lobbyCancelled"] == true) return filterKeys { it in lobbyFields } + ("enabled" to true)
    if (reply["lobbyFrame"] == true) {
        val peer = reply.text("opponent")
        val link = reply.text("frameLink")
        check(peer.isNotBlank() && link.isNotBlank() && friendFor(peer)?.text("linkId") == link)
        check(reply.text("id").isNotBlank())
        if (text("phase") in setOf("waiting","invited","ready")) check(reply.text("id") == text("id"))
        return filterKeys { it in lobbyFields } + reply
    }
    if (reply["inviteOnly"] == true) {
        val peer = reply.text("opponent")
        val link = reply.text("frameLink")
        check(peer.isNotBlank() && link.isNotBlank() && reply.friendFor(peer)?.text("linkId") == link)
        check(reply.text("phase") in setOf("waiting","invited","ready"))
        val others = records("friends").filterNot { it.text("code") == peer }
        return reply + ("friends" to (reply.records("friends") + others))
    }
    if (reply["frameOnly"] == true) {
        val peer = text("opponent")
        check(peer.isNotBlank() && peer == reply.text("opponent"))
        check(text("id").isNotBlank() && text("id") == reply.text("id"))
        check(reply.text("frameLink").isNotBlank() && friendFor(peer)?.text("linkId") == reply.text("frameLink"))
        check(reply.text("phase") in setOf("waiting","invited","ready","countdown","playing","result"))
        return filterKeys { it == "friends" || it == "alerts" } + reply
    }
    if (reply["liveOnly"] != true) return reply
    check(text("id").isNotEmpty() && text("id") == reply.text("id"))
    check(reply.text("phase") in listOf("playing", "countdown"))
    return filterKeys { it in lobbyFields } + reply
}

private val lobbyFields = setOf("code", "friends", "alerts", "opponent", "mascot", "peerMascot",
    "quickFree", "xpOnly", "entryFee", "extraFee", "gamesLeft", "gameLimit", "rewards", "rewardCount", "rewardDays")

internal const val LIVE_INTERVAL = 3500L

internal fun rivalPollInterval(phase: String, opened: Boolean, alerts: Boolean): Long = when (phase) {
    "ready" -> 1100L
    "countdown" -> 5000L // the server deadline wakes us for the first question
    "playing" -> LIVE_INTERVAL
    "waiting", "invited" -> 2400L
    "result" -> if (opened) 12000L else if (alerts) 40000L else 30000L
    else -> when {
        opened -> 12000L
        alerts -> 40000L // FCM wakes immediately, fallback fits the 55s presence window
        else -> 30000L
    }
}

internal fun needsRivalPoll(phase: String, sinceReply: Long, untilChange: Long): Boolean =
    phase !in listOf("playing", "countdown") || sinceReply !in 0L until LIVE_INTERVAL || untilChange <= 0L

internal fun rivalRetryDelay(failures: Int): Long = when {
    failures <= 0 -> 0L
    failures >= 6 -> 60_000L
    else -> 2_000L shl (failures - 1)
}

internal fun StateMap.friendFor(code: String) =
    records("friends").firstOrNull { it.text("code") == code && it.text("status") == "friend" }

internal fun StateMap.friendName(code: String = text("opponent")): String {
    val friend = friendFor(code) ?: return "Friend"
    return friend.text("alias").ifBlank { friend.text("name") }.ifBlank { "Friend" }
}

internal data class RoundStats(val attempts: Int, val correct: Int) {
    val mistakes get() = attempts - correct
    val accuracy get() = if (attempts == 0) "—" else "${(100 * correct + attempts / 2) / attempts}%"
}

internal fun StateMap.stats(mine: Boolean): RoundStats? {
    val attempts = (get(if (mine) "index" else "rivalIndex") as? Number)?.toInt()?.coerceAtLeast(0) ?: return null
    val correct = (get(if (mine) "correct" else "rivalCorrect") as? Number)?.toInt()
        ?: if (mine) correctCount() else return null
    return RoundStats(attempts, correct.coerceIn(0, attempts))
}

// Keep an open recap after the server's two-minute discovery window.
// A new invitation, revoked friendship or disabled account always takes priority.
internal fun StateMap.keepOpenRecap(next: StateMap): StateMap {
    if (text("phase") != "result" || next["enabled"] != true || next.text("phase").isNotEmpty()) return next
    val peer = text("opponent")
    val link = friendFor(peer)?.text("linkId")?.takeIf { it.isNotEmpty() } ?: return next
    if (next.friendFor(peer)?.text("linkId") != link) return next
    return this + next.filterKeys { it in setOf("friends","alerts","rewardDays","rewardCount","mascot") }
}

// A single slow poll isn't evidence that the duel was lost. Answers have their
// own indexed retry loop. Never delay a deadline check by the lobby backoff.
internal fun rivalNextPoll(phase: String, normal: Long, failures: Int, remaining: Long): Long {
    if (failures == 0) return normal
    val retry = rivalRetryDelay(failures)
    if (remaining <= 0L || phase !in setOf("ready","waiting","invited","countdown","playing"))
        return maxOf(normal, retry)
    val delay = minOf(4000L, retry)
    return minOf(delay, remaining + 80L)
}

internal fun rivalProblem(action: String, code: String, message: String, failures: Int): String = when (code) {
    "unauthenticated" -> "Sign in again to use Rivals."
    "permission-denied" -> "This device can’t access Rivals. Check your active device and sign in again."
    "not-found" -> "Rivals is unavailable. Check for an app update."
    "resource-exhausted" -> "Too many requests. Wait a minute and try again."
    "failed-precondition" -> message.ifBlank { "This duel changed. Check the latest status." }
    "already-exists", "unavailable", "deadline-exceeded", "internal" -> when {
        action == "invite" -> "Couldn’t confirm the invitation. Checking for an open duel…"
        action !in listOf("state","answer") -> "Couldn’t confirm that action. Check the latest status and try again."
        failures < 2 -> ""
        code == "already-exists" -> "Both players updated the duel. Syncing scores…"
        code == "internal" -> "Rivals is slow to respond. Retrying…"
        else -> "Rivals hasn’t responded yet. Reconnecting…"
    }
    else -> "Couldn’t update Rivals. Please try again."
}

internal fun StateMap.duelAward(): String =
    "+${number("xp")} XP" + if (number("coins") > 0) "  ·  +${number("coins")} coins" else ""

internal fun StateMap.frameHint(action: String): StateMap {
    if (action !in setOf("state", "join", "ready", "answer") ||
        text("phase") !in setOf("waiting","invited","ready","playing","countdown")) return emptyMap()
    val peer = text("opponent")
    val link = friendFor(peer)?.text("linkId").orEmpty()
    return if (peer.isBlank() || link.isBlank() || text("id").isBlank()) emptyMap()
    else mapOf("frameId" to text("id"), "frameCode" to peer, "frameLink" to link)
}

// Compose restarts the effect when the reply changes phase. Do not immediately
// request the state we just received. Notification wakes and timers take priority.
internal fun rivalPollWait(phase: String, age: Long, remaining: Long, opened: Boolean,
    alerts: Boolean, wake: Boolean): Long {
    if (wake || age < 0L) return 0L
    val interval = rivalPollInterval(phase, opened, alerts)
    val wait = (interval - age).coerceAtLeast(0L)
    return if (phase in setOf("ready","waiting","invited","countdown","playing"))
        minOf(wait, if (remaining <= 0) 0L else remaining + 80L) else wait
}

internal fun rivalTickDelay(left: Long) = if (left <= 0L) 1L else (left - 1L) % 1000L + 1L

internal fun rivalWatchInterval(phase: String, watching: Boolean, live: Boolean, normal: Long) = when {
    watching && phase.isEmpty() -> 15000L
    watching && phase in listOf("invited", "waiting", "ready") -> 3000L
    live && phase == "playing" -> 9000L
    else -> normal
}

// A short handoff to the next server frame. Never use this to decide a result.
internal fun rivalScreenHold(phase: String, remaining: Long): Long =
    if (phase == "playing" || phase == "countdown") (remaining + 2000L).coerceAtLeast(0L)
    else 0L

internal fun rivalSeconds(left: Long) = ((left + 999L) / 1000L).coerceAtLeast(0L).toInt()

internal fun handledReminders(reminders: Set<String>, incoming: List<String>,
    dismissed: Set<String>, showingFriends: Boolean): Set<String> =
    reminders.filterTo(mutableSetOf()) { it in dismissed || (showingFriends && it in incoming) }

internal data class RivalTokenReceipt(val version: Long, val checkedAt: Long)

internal fun needsTokenRenewal(receipt: RivalTokenReceipt?, version: Long, permitted: Boolean, now: Long) =
    !permitted || receipt == null || receipt.version != version || now - receipt.checkedAt >= 86_400_000L

// Never send names, aliases or profiles in a closed-screen check.
internal fun StateMap.idleHint(): StateMap {
    if (this["enabled"] != true || text("phase").isNotEmpty() || this["lobbyV1"] == true)
        return emptyMap()
    val contacts = records("friends")
    if (contacts.isEmpty() || contacts.any { it.text("status") != "friend" || it.text("linkId").isBlank() })
        return emptyMap()
    return mapOf("idleAlerts" to (this["alerts"] == true), "idleLinks" to contacts.map {
        mapOf("id" to it.text("linkId"), "muted" to (it["muted"] == true))
    })
}
