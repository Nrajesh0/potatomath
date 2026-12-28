package com.example.rivals

import android.app.NotificationManager
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.*
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.cloud.WorkerApiException
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Composable
fun PrivateRivals(uid: String?, canPrompt: Boolean, online: Boolean, equippedMascot: String, onPractice: (String) -> Unit, refreshRewards: suspend () -> Unit): RivalsEntry? {
    if (uid == null) return null
    return key(uid) { RivalSession(uid, canPrompt && online, online, equippedMascot, onPractice, refreshRewards) }
}

@Composable
private fun RivalSession(uid: String, canPrompt: Boolean, online: Boolean, equippedMascot: String, onPractice: (String) -> Unit, refreshRewards: suspend () -> Unit): RivalsEntry? {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val connected by rememberUpdatedState(online)
    var revision by remember { mutableLongStateOf(0L) }
    var pending by remember { mutableStateOf<List<Int>>(emptyList()) }
    var hiddenResult by remember { mutableStateOf("") }
    var historyPeer by remember { mutableStateOf("") }
    var historyLink by remember { mutableStateOf("") }
    var history by remember { mutableStateOf<List<StateMap>>(emptyList()) }
    val registrationLock = remember { Mutex() }
    var tokenReceipt by remember { mutableStateOf<RivalTokenReceipt?>(null) }
    var retryTokenAfter by remember { mutableLongStateOf(0L) }
    var verifiedTap by remember { mutableStateOf("") }
    val destination by pendingInvite.collectAsState()
    var state by remember { mutableStateOf<StateMap>(emptyMap()) }
    var opened by remember { mutableStateOf(false) }
    var page by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf("") }
    var syncProblem by remember { mutableStateOf("") }
    var syncFailures by remember { mutableIntStateOf(0) }
    var dismissed by remember { mutableStateOf(emptySet<String>()) }
    var pollFailures by remember { mutableIntStateOf(0) }
    var lastReply by remember { mutableLongStateOf(-1L) }
    var lastFullLobby by remember { mutableLongStateOf(-1L) }
    var observedWake by remember { mutableStateOf(refreshInvites.value) }
    var lastRoundReply by remember { mutableLongStateOf(-1L) }
    var deadline by remember { mutableLongStateOf(0L) }
    val enabled = state["enabled"] == true
    val phase = state.text("phase")
    var playedRound by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    val id = state.text("id")
    val signals = remember(id) { com.example.DuelSignals() }
    LaunchedEffect(online, owner, id, phase) {
        if (online || phase != "playing") return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            delay(5_000L)
            if (!connected && SystemClock.elapsedRealtime() < deadline) {
                com.example.Reliability.report(com.example.ReliabilityIssue.RIVALS_OFFLINE_DURING_ROUND)
            }
        }
    }
    var room by remember { mutableStateOf<RivalSocket?>(null) }
    val useRoom = online && state["roomV1"] == true && phase in listOf("playing", "countdown")
    val wake = remember { kotlinx.coroutines.channels.Channel<Unit>(kotlinx.coroutines.channels.Channel.CONFLATED) }
    var watching by remember { mutableStateOf(false) }
    var registration by remember { mutableIntStateOf(0) }
    var network by remember { mutableIntStateOf(0) }
    val useWatch = online && opened && state["lobbyV1"] == true &&
        phase in listOf("", "waiting", "invited", "ready")
    LaunchedEffect(owner, useRoom || useWatch) {
        if (!useRoom && !useWatch) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val manager = context.getSystemService(android.net.ConnectivityManager::class.java) ?: return@repeatOnLifecycle
            val callback = object : android.net.ConnectivityManager.NetworkCallback() {
                private var last: android.net.Network? = null
                override fun onAvailable(next: android.net.Network) {
                    if (last != null && last != next) launch { network++; wake.trySend(Unit) }
                    last = next
                }
            }
            if (runCatching { manager.registerDefaultNetworkCallback(callback) }.isSuccess) {
                try { awaitCancellation() } finally { manager.unregisterNetworkCallback(callback) }
            }
        }
    }
    LaunchedEffect(owner, useWatch, registration, network) {
        if (!useWatch) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val listener = RivalSocket(uid, "", watch = { active ->
                launch { watching = active; wake.trySend(Unit) }
            }) { _, _ -> }
            try { listener.run(context, "", "") } finally { watching = false }
        }
    }
    LaunchedEffect(owner, id, useRoom, network) {
        if (!useRoom) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var attempts = 0
            while (isActive && attempts++ < 5) {
                if (state.text("phase") == "playing" && deadline - SystemClock.elapsedRealtime() <= 0L) break
                val current = RivalSocket(uid, id) { index, score ->
                    launch {
                        if (state.text("id") == id && state.text("phase") == "playing" &&
                            index > state.number("rivalIndex")) {
                            state = state + mapOf("rivalIndex" to index, "rival" to score)
                        }
                    }
                }
                room = current
                try { current.run(context, state.text("opponent"), if (attempts == 1) state.text("socketPass") else "") }
                finally { if (room === current) room = null }
                delay(600L * attempts)
            }
        }
    }
    LaunchedEffect(phase, id) {
        if (phase == "result" && id.isNotBlank() && id == playedRound) {
            playedRound = ""
            onPractice(id)
        }
    }
    val refreshBalance by rememberUpdatedState(refreshRewards)
    val earnedRound = state.earnedRoundId()
    LaunchedEffect(earnedRound) {
        if (earnedRound.isNotBlank()) refreshBalance()
    }
    var reminders by remember { mutableStateOf(emptySet<String>()) }
    val incoming = state.incomingRefs()
    val prompt = incoming.firstOrNull { it !in dismissed }.orEmpty()
    val isDuel = phase == "invited" && prompt == id
    val friend = state.records("friends").firstOrNull { it.text("linkId") == prompt }?.text("code").orEmpty()
    suspend fun request(action: String, extra: StateMap = emptyMap()): Boolean {
        if (!connected) return false
        // Polls never hold up a tap. Discard an older response after a mutation.
        if (action == "state" && (busy || pending.isNotEmpty())) return false
        val ticket = ++revision
        try {
            val tokenVersion = rivalTokenVersion.value
            val payload = if (action == "alerts" && extra["token"] != "") {
                val token = withTimeoutOrNull(3000L) { FirebaseMessaging.getInstance().token.await() }
                    ?: throw WorkerApiException("failed-precondition", "Couldn’t enable notifications. In-app invites still work.")
                mapOf("token" to token)
            } else extra
            val wakeAtStart = refreshInvites.value
            val tapAtStart = pendingInvite.value
            val started = SystemClock.elapsedRealtime()
            val live = state.text("phase") in listOf("countdown", "playing") &&
                (action == "state" || action == "answer")
            val hint = if (live) mapOf("liveId" to state.text("id"), "liveCode" to state.text("opponent")) else emptyMap()
            val forced = wakeAtStart != observedWake || tapAtStart != null
            val idle = if (action == "state" && !opened && !forced && pollFailures == 0 &&
                lastFullLobby >= 0L && started - lastFullLobby < 120_000L) state.idleHint() else emptyMap()
            // Bound authentication waits as well as the underlying HTTP calls.
            val response = withTimeoutOrNull(if (live) 9_000L else 15_000L) {
                val liveReply = if (live && (state.text("phase") == "countdown" || SystemClock.elapsedRealtime() < deadline))
                    room?.exchange(action, payload, state.text("id")) else null
                liveReply ?: context.rivalCall(uid, payload + idle + hint + state.frameHint(action) + mapOf("lobbyVersion" to 1, "atBell" to (live && state.text("phase") == "playing" && SystemClock.elapsedRealtime() >= deadline),
                    "lobbyLease" to (state["lobbyV1"] == true), "forceRefresh" to forced,
                    "action" to action, "foreground" to true, "lobbyOpen" to opened))
            } ?: throw WorkerApiException("deadline-exceeded", "Rivals took too long to respond.")
            currentCoroutineContext().ensureActive()
            if (ticket != revision) return false
            if (response["quietContacts"] == true) {
                check(idle.isNotEmpty() && response["enabled"] == true)
                lastReply = SystemClock.elapsedRealtime()
                pollFailures = 0
                syncFailures = 0
                syncProblem = ""
                return false
            }
            if (response["idleLobby"] == true) {
                pollFailures = 0
                return false
            }
            if (action == "state" && response["lobbyV1"] == true && response["lobbyFrame"] != true &&
                response.text("phase").isEmpty()) registration++
            val fresh = state.withRivalReply(response)
            val reply = if ((action == "state" || action == "alerts") && opened && hiddenResult != state.text("id"))
                state.keepOpenRecap(fresh) else fresh
            val remainingAnswers = reply.remainingAnswers(state, pending)
            if (action == "state" || action == "answer") signals.succeeded()
            pollFailures = 0
            syncFailures = 0
            syncProblem = ""
            val received = SystemClock.elapsedRealtime()
            lastReply = received
            if (action == "state") {
                observedWake = wakeAtStart
                if (response["friends"] is List<*> && response.text("phase").isEmpty())
                    lastFullLobby = received
            }
            lastRoundReply = if (reply.text("phase") in listOf("playing", "countdown")) received else -1L
            deadline = received + ((reply["remaining"] as? Number)?.toLong() ?: 0L) - (received-started)/2
            val prior = state
            pending = remainingAnswers
            state = reply
            if (reply["enabled"] != true) {
                if (opened) android.widget.Toast.makeText(context,
                    if (reply["updateRequired"] == true) "Update Potato Math to play Rivals."
                    else "Rivals is unavailable for this account.", android.widget.Toast.LENGTH_LONG).show()
                opened = false
                history = emptyList()
            }
            if (action == "history" && reply.friendFor(extra.text("code"))?.text("linkId") == extra.text("linkId")) {
                historyPeer = extra.text("code")
                historyLink = extra.text("linkId")
                history = reply.records("history")
                page = "history"
            } else if (action == "add" || action == "invite" || reply.text("phase") in listOf("waiting","invited","playing","countdown","ready") ||
                (page == "history" && reply.friendFor(historyPeer)?.text("linkId") != historyLink)) {
                page = ""
                history = emptyList()
            }
            if (action == "alerts") {
                tokenReceipt = if (reply["alerts"] == true) RivalTokenReceipt(tokenVersion, received) else null
                retryTokenAfter = 0L
            }
            if (action == "state" && wakeAtStart == refreshInvites.value) {
                verifiedTap = tapAtStart?.takeIf { it.first == uid }?.second.orEmpty()
                if (reminders.isNotEmpty() && response["friends"] is List<*> &&
                    response["inviteOnly"] != true && response["lobbyFrame"] != true) {
                    val obsolete = reminders - reply.incomingRefs().toSet()
                    val manager = context.getSystemService(NotificationManager::class.java)
                    obsolete.forEach { manager?.cancel(it, INVITE_NOTIFICATION) }
                    reminders = reminders - obsolete
                }
            }
            if (action != "state" || reply.text("phase") != prior.text("phase") || reply["id"] != prior["id"] ||
                (reply["ready"] == true && prior["ready"] != true && problem.startsWith("Couldn’t confirm that action")))
                problem = ""
            return false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (ticket != revision) return false
            val code = (e as? WorkerApiException)?.code.orEmpty()
            val automatic = action == "state" || action == "answer"
            if (action == "state") pollFailures = (pollFailures + 1).coerceAtMost(6)
            if (automatic) {
                signals.failed(state.text("phase") in listOf("playing", "countdown"), code,
                    e is java.io.IOException && code.isEmpty())
            }
            if (automatic) syncFailures = (syncFailures + 1).coerceAtMost(6)
            val message = rivalProblem(action, code, e.message.orEmpty(), syncFailures)
            if (action == "answer" && code == "failed-precondition" &&
                !e.message.orEmpty().contains("slow down")) {
                pending = emptyList()
                problem = message
                scope.launch { request("state") }
            }
            if (code in listOf("permission-denied", "unauthenticated", "not-found")) {
                if (opened) android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
                pending = emptyList()
                state = mapOf("enabled" to false)
                opened = false
            }
            if (automatic) syncProblem = message else problem = message
            return rivalReadBack(action, code)
        }
    }
    fun send(action: String, extra: StateMap = emptyMap()) {
        if (!connected || busy) return
        if (state.text("id") != id) {
            if (action != "answer") problem = "The duel changed. Check the latest invitation."
            return
        }
        if (action == "answer") {
            if (pending.size >= 4 || state.text("phase") != "playing" ||
                extra.number("index") != state.number("index") + pending.size) return
            playedRound = id
            pending = pending + extra.number("answer")
            return
        }
        problem = ""
        busy = true
        val params = extra + ("id" to id) + if (action == "invite")
            mapOf("focusInvite" to true, "linkId" to state.people().firstOrNull { it["code"] == extra["code"] }?.get("linkId")) else emptyMap()
        scope.launch {
            val readBack = try {
                if (action == "alerts") registrationLock.withLock { request(action, params) }
                else request(action, params)
            } finally { busy = false }
            // Never repeat a control after an ambiguous reply. A queued answer
            // will itself read back the latest frame when the control finishes.
            if (readBack && connected && state["enabled"] == true) {
                request("state")
                if (!busy && problem.startsWith("Couldn’t confirm the invitation"))
                    problem = "Rivals hasn’t confirmed the invitation yet. Check the lobby before trying again."
            }
        }
    }
    LaunchedEffect(online, owner, id, phase) {
        if (!online || phase != "playing") return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            var retry = 450L
            while (isActive) {
                snapshotFlow { !busy && pending.isNotEmpty() }.first { it }
                if (state.text("id") != id || state.text("phase") != "playing") break
                if (busy || pending.isEmpty()) continue
                if (SystemClock.elapsedRealtime() >= deadline) {
                    com.example.Reliability.report(com.example.ReliabilityIssue.RIVALS_ANSWERS_UNCONFIRMED)
                    // Reconcile with the authoritative score. Never replay a late batch.
                    pending = emptyList()
                    request("state")
                    // Clock correction can leave the same round playing.
                    continue
                }
                val index = state.number("index")
                request("answer",mapOf("id" to id,"index" to index,"answers" to pending))
                if (state.number("index") == index) {
                    delay(minOf(retry,(deadline-SystemClock.elapsedRealtime()).coerceAtLeast(1)))
                    retry = minOf(4000L, retry * 2)
                } else retry = 450L
            }
        }
    }
    val refresh by refreshInvites.collectAsState()
    // Maintenance must not take the UI busy flag or replace newer game state.
    // Serialize only with explicit notification changes, which always go last.
    fun maintainAlerts() {
        if (registrationLock.isLocked || busy || pending.isNotEmpty() ||
            state["alerts"] != true || state.text("phase").isNotEmpty()) return
        val now = SystemClock.elapsedRealtime()
        val version = rivalTokenVersion.value
        val permitted = context.canNotifyRivals()
        if (now < retryTokenAfter || !needsTokenRenewal(tokenReceipt, version, permitted, now)) return
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            registrationLock.withLock {
                retryTokenAfter = now + 60_000L
                try {
                    val token = if (permitted) withTimeoutOrNull(3000L) {
                        FirebaseMessaging.getInstance().token.await()
                    } ?: return@withLock else ""
                    if (!connected || busy || state["alerts"] != true || state.text("phase").isNotEmpty() ||
                        version != rivalTokenVersion.value || permitted != context.canNotifyRivals()) return@withLock
                    val reply = withTimeoutOrNull(9000L) {
                        context.rivalCall(uid, mapOf("action" to "alerts", "token" to token))
                    } ?: return@withLock
                    if (reply["enabled"] == true && reply["alerts"] == permitted) {
                        tokenReceipt = if (permitted) RivalTokenReceipt(version, SystemClock.elapsedRealtime()) else null
                        retryTokenAfter = 0L
                        if (!permitted && state["alerts"] == true) state = state + ("alerts" to false)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Keep in-app polling and retry on a later successful state check.
                }
            }
        }
    }
    LaunchedEffect(online, owner, refresh, opened, phase) {
        if (!online) return@LaunchedEffect
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            RivalMessages.foreground = true
            try {
                reminders = context.getSystemService(NotificationManager::class.java)
                    ?.activeNotifications?.filter { it.id == INVITE_NOTIFICATION }
                    ?.mapNotNull { it.tag }?.toSet().orEmpty()
                val first = SystemClock.elapsedRealtime()
                val ageAtResume = if (lastReply < 0L) -1L else first - lastReply
                withTimeoutOrNull(rivalPollWait(phase, ageAtResume, deadline - first, opened, state["alerts"] == true,
                    pendingInvite.value != null || refresh != observedWake || (opened && phase.isEmpty()))) { wake.receive() }
                while (isActive) {
                    // Retain the latest push across a busy control or answer batch.
                    val urgent = refreshInvites.value != observedWake || pendingInvite.value != null
                    if (urgent) snapshotFlow { !busy && pending.isEmpty() }.first { it }
                    val now = SystemClock.elapsedRealtime()
                    // An answer already includes the latest opponent score and clock.
                    if (urgent || lastRoundReply < 0L ||
                        needsRivalPoll(state.text("phase"), now - lastRoundReply, deadline - now)) {
                        request("state")
                        // A tap can supersede an in-flight refresh. Retry only the read.
                        if (state["enabled"] != false && refreshInvites.value != observedWake &&
                            pollFailures == 0) continue
                    }
                    if (state["enabled"] == false) break
                    if (state.isEmpty()) {
                        // A transient first failure must not hide the entry for 30 seconds.
                        delay(maxOf(2000L, rivalRetryDelay(pollFailures)))
                        continue
                    }
                    if (pollFailures == 0) maintainAlerts()
                    val currentPhase = state.text("phase")
                    val age = SystemClock.elapsedRealtime() - lastRoundReply
                    val pollPhase = if (currentPhase == "result" && hiddenResult == state.text("id")) "" else currentPhase
                    val baseInterval = if (opened && state["lobbyV1"] == true && currentPhase.isEmpty()) 3000L
                        else if (currentPhase == "playing" && lastRoundReply >= 0L && age in 0L until LIVE_INTERVAL)
                        LIVE_INTERVAL - age else rivalPollInterval(pollPhase, opened, state["alerts"] == true)
                    val interval = if (currentPhase == "result" && pollPhase == "result" && opened) 24000L else rivalWatchInterval(currentPhase, watching && useWatch,
                        room?.available == true, baseInterval)
                    val untilChange = deadline - SystemClock.elapsedRealtime()
                    val normalDelay = if (state.text("phase") in listOf("playing","countdown","waiting","invited","ready") && untilChange > 0)
                        minOf(interval,untilChange + 80L) else interval
                    val wait = rivalNextPoll(pollPhase, normalDelay, pollFailures, untilChange)
                    if (pollFailures > 0) delay(wait) else withTimeoutOrNull(wait) { wake.receive() }
                }
            } finally { RivalMessages.foreground = false }
        }
    }
    LaunchedEffect(opened, page, phase, reminders, incoming, dismissed) {
        val handled = handledReminders(reminders, incoming, dismissed,
            opened && page.isEmpty() && phase.isEmpty())
        val manager = context.getSystemService(NotificationManager::class.java)
        handled.forEach { manager?.cancel(it, INVITE_NOTIFICATION) }
        reminders = reminders - handled
    }
    LaunchedEffect(incoming) { dismissed = dismissed.intersect(incoming.toSet()) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted && context.canNotifyRivals()) send("alerts") else problem = "Enable invitations in Android notification settings. Invites still appear in Potato Math."
    }
    fun show() {
        page = ""
        opened = true
    }
    val entry = rivalEntry(state, online, pollFailures > 0, ::show)
    if (!enabled) return entry
    LaunchedEffect(destination, verifiedTap, canPrompt) {
        val tap = destination ?: return@LaunchedEffect
        if (tap.first != uid) { pendingInvite.value = null; return@LaunchedEffect }
        if (canPrompt && tap.second == verifiedTap) {
            pendingInvite.value = null
            verifiedTap = ""
            show()
            if (tap.second !in state.incomingRefs()) problem = "That invitation is no longer available."
        }
    }
    val recap = phase == "result" && hiddenResult != id
    if (!opened && canPrompt && (phase in listOf("ready","waiting","playing","countdown") || recap)) {
        androidx.compose.ui.window.Popup(alignment = Alignment.BottomCenter) {
            Button(onClick = ::show, modifier = Modifier.navigationBarsPadding().padding(bottom = 86.dp)) {
                Text(if (recap) "View duel results" else if (syncProblem.startsWith("Rivals hasn’t responded")) "Reconnecting · Resume duel" else "Resume duel")
            }
        }
    }
    if (!opened && canPrompt && !recap && prompt.isNotEmpty() && phase in listOf("", "invited", "result")) {
        RivalPrompt(
            mine = equippedMascot, peer = if (isDuel) state.text("peerMascot") else "",
            title = if (isDuel) "Ready for a duel?" else "New friend request",
            message = if (isDuel) "${state.friendName()} invited you to play.\n${state.rules()}"
                else "#$friend wants to play Potato Rivals with you.",
            confirm = "Review", cancel = "Later", accent = Mint,
            dismiss = { dismissed = dismissed + prompt }, accept = ::show
        )
    }
    if (opened) {
        fun close() { opened = false; dismissed = dismissed + incoming; page = "" }
        val showMatch = phase.isNotBlank() && !(phase == "result" && hiddenResult == id)
        fun back() {
            when {
                phase == "result" && showMatch -> { hiddenResult = id; page = "" }
                page.isNotEmpty() && !showMatch -> { page = ""; problem = "" }
                else -> close()
            }
        }
        Dialog(onDismissRequest = ::back, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            val window = (LocalView.current.parent as? DialogWindowProvider)?.window
            LaunchedEffect(owner, window, phase, deadline) {
                val dialog = window ?: return@LaunchedEffect
                val flag = android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
                owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    val hold = rivalScreenHold(phase, deadline - SystemClock.elapsedRealtime())
                    if (hold > 0L) {
                        dialog.addFlags(flag)
                        try { delay(hold) } finally { dialog.clearFlags(flag) }
                    }
                }
            }
            val question = state.records("questions").getOrNull(pending.size.coerceAtMost(3)).orEmpty()
            val display = remember(state, question, pending.size, online, history, historyPeer, equippedMascot) { state + question + mapOf("pendingCount" to pending.size, "offline" to !online, "confirmed" to state.number("index"), "history" to history,
                "historyPeer" to historyPeer, "mascot" to equippedMascot.ifBlank { state.text("mascot") }) }
            val banner = when {
                !online -> "Rivals is offline. Waiting to reconnect…"
                problem.isNotEmpty() -> problem
                else -> syncProblem
            }
            RivalScreen(display,deadline,busy || pending.size >= 4 || !online,banner,if (showMatch) phase else "",page,
                navigate = { page = it; problem = "" }, back = ::back, send = ::send,
                dismissProblem = { problem = ""; syncProblem = "" }, alerts = {
                    when {
                        state["alerts"] == true -> send("alerts",mapOf("token" to ""))
                        Build.VERSION.SDK_INT >= 33 -> permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        !context.canNotifyRivals() -> problem = "Enable duel invitations in Android notification settings."
                        else -> send("alerts")
                    }
                })
        }
    }
    return entry
}

@Composable
internal fun RivalScreen(
    state: StateMap, deadline: Long, busy: Boolean, problem: String, phase: String, page: String,
    navigate: (String) -> Unit, back: () -> Unit, send: Send, dismissProblem: () -> Unit, alerts: () -> Unit
) {
    val live = phase == "playing" || phase == "countdown"
    val route = phase.ifEmpty { page }
    var confirmLeave by remember(state["id"]) { mutableStateOf(false) }
    fun remaining() = rivalSeconds(deadline - SystemClock.elapsedRealtime())
    var seconds by remember(deadline) { mutableIntStateOf(remaining()) }
    val clockOwner = LocalLifecycleOwner.current
    LaunchedEffect(clockOwner, deadline, phase) {
        if (phase.isEmpty() || phase == "result") return@LaunchedEffect
        clockOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (isActive) {
                val left = deadline - SystemClock.elapsedRealtime()
                seconds = rivalSeconds(left)
                if (left <= 0L) break
                delay(rivalTickDelay(left))
            }
        }
    }
    Surface(Modifier.fillMaxSize(),color = Night,contentColor = Color.White) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().imePadding(),contentAlignment = Alignment.TopCenter) {
            val landscape = maxWidth > maxHeight && maxWidth >= 600.dp
            Column(Modifier.widthIn(max = if (landscape && live) 900.dp else 540.dp)
                .fillMaxSize().padding(horizontal = 16.dp),verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 6.dp),verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    val arrow = phase == "result" || (phase.isEmpty() && page.isNotEmpty())
                    RoundAction(when { arrow -> Icons.Rounded.ChevronLeft; live -> Icons.Rounded.ExpandMore; else -> Icons.Rounded.Close },
                        when { arrow -> "Back to friends"; live -> "Minimize duel"; else -> "Close Rivals" },onClick = back)
                    Column(Modifier.weight(1f)) {
                        Caption(when {
                            live && (state["offline"] == true || problem.startsWith("Rivals hasn’t responded")) -> "Reconnecting · timer continues"
                            live && seconds==0 -> "Confirming score and rewards…"
                            live && state.number("pendingCount")>0 -> "${state.number("pendingCount")} awaiting confirmation"
                            live -> state.rules(); route.isEmpty() -> "FRIENDS   /   ONLINE"; else -> "POTATO RIVALS" },Mint)
                        Headline(when (route) {
                            "history" -> "Duel history"
                            "ready" -> "Ready check"
                            "add" -> "Add friend"
                            "playing" -> "Live duel"
                            "countdown" -> "Starting soon"
                            "invited","waiting" -> "Invitation"
                            "result" -> "Duel results"
                            "" -> "Potato Rivals"
                            else -> "Set up duel"
                        },22)
                    }
                    if (busy) CircularProgressIndicator(Modifier.size(22.dp),color = Mint,strokeWidth = 2.dp)
                    else if (live) RoundAction(Icons.AutoMirrored.Rounded.ExitToApp,"Leave duel",Peach) { confirmLeave = true }
                    else Icon(Icons.Rounded.Lock,null,tint = Mist,modifier = Modifier.size(20.dp))
                }
                AnimatedVisibility(problem.isNotBlank()) {
                    Surface(color = Color(0xff462938),shape = RoundedCornerShape(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(problem,Modifier.weight(1f).padding(12.dp).semantics { liveRegion = LiveRegionMode.Polite },color = Peach)
                            if (state["offline"] != true) IconButton(onClick = dismissProblem) { Icon(Icons.Rounded.Close,"Dismiss",tint = Peach) }
                        }
                    }
                }
                key(route,if (phase.isEmpty()) null else state["id"]) {
                    val visible = remember { androidx.compose.animation.core.Animatable(0f) }
                    LaunchedEffect(Unit) { visible.animateTo(1f,androidx.compose.animation.core.tween(240)) }
                    Box(Modifier.weight(1f).fillMaxWidth().graphicsLayer {
                        alpha = visible.value
                        translationY = (1f-visible.value)*16.dp.toPx()
                    }) {
                        if (phase == "playing") LiveDuel(state,seconds,busy,send) { confirmLeave = true }
                        else Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 32.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            when (route) {
                                "result" -> {
                                    Finish(state,busy,send)
                                    RivalButton("Back to friends", Icons.Rounded.Group,
                                        Modifier.fillMaxWidth(), Panel, true, back)
                                }
                                "history" -> History(state)
                                "ready","waiting","invited","countdown" -> Invitation(state,seconds,busy,send)
                                "add" -> AddFriend(state,busy,send)
                                "" -> Friends(state,busy,send,{ navigate("add") },navigate,alerts)
                                else -> Challenge(page,busy,send,state)
                            }
                        }
                    }
                }

            }
        }
        if (confirmLeave && live) ConfirmRival("End this duel?", "Leaving ends the round for both players. The clock keeps running while you decide.",
            "Leave duel", { confirmLeave = false }) {
            send("leave",emptyMap())
            confirmLeave = false
        }
    }
}

@Composable
internal fun ConfirmRival(title: String, message: String, confirm: String, dismiss: () -> Unit, accept: () -> Unit) =
    RivalPrompt(title,message,confirm,"Cancel",Peach,dismiss,accept)

@Composable
private fun RivalPrompt(title: String, message: String, confirm: String, cancel: String, accent: Color,
                        dismiss: () -> Unit, accept: () -> Unit, mine: String = "", peer: String = "") {
    Dialog(onDismissRequest = dismiss) {
        Surface(shape = RoundedCornerShape(28.dp), color = Night,contentColor = Color.White,border = BorderStroke(1.dp,Line)) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(18.dp),verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (peer.isNotEmpty()) Arena(Modifier.fillMaxWidth().padding(vertical = 10.dp)) { FaceOff(66.dp,mine,peer) }
                Caption("POTATO RIVALS",accent)
                Headline(title,23)
                Text(message,color = Mist)
                RivalButton(confirm,if (accent == Mint) Icons.Rounded.Bolt else Icons.Rounded.Check, Modifier.fillMaxWidth(),accent,onClick = accept)
                RivalButton(cancel,Icons.Rounded.Close,Modifier.fillMaxWidth(),Panel,onClick = dismiss)
            }
        }
    }
}
