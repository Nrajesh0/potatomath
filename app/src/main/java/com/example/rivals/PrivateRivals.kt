package com.example.rivals

import android.app.NotificationManager
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.cloud.WorkerApiException
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await

private val ink = Color(0xff191937)
private val lime = Color(0xffcdff82)
private val violet = Color(0xff5137c9)
private typealias StateMap = Map<String, Any?>
private fun StateMap.text(name: String) = this[name] as? String ?: ""
private fun StateMap.people() = (get("friends") as? List<*>)?.filterIsInstance<Map<*, *>>().orEmpty()

@Composable
fun RivalsCard(open: () -> Unit) {
    Surface(onClick = open, shape = RoundedCornerShape(26.dp), color = ink) {
        Row(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(ink, violet))).padding(22.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("PRIVATE   /   1 VS 1", color = lime, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("Potato Rivals", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Black)
                Text("Challenge a friend in 60 seconds", color = Color.White)
            }
            Text("→", color = lime, fontSize = 32.sp)
        }
    }
}

@Composable
fun PrivateRivals(uid: String?, canPrompt: Boolean): (() -> Unit)? {
    if (uid == null) return null
    return key(uid) { RivalSession(uid, canPrompt) }
}

@Composable
private fun RivalSession(uid: String, canPrompt: Boolean): (() -> Unit)? {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val mutex = remember { Mutex() }
    var state by remember { mutableStateOf<StateMap>(emptyMap()) }
    var opened by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf("") }
    var dismissed by remember { mutableStateOf("") }
    var deadline by remember { mutableLongStateOf(0L) }
    val enabled = state["enabled"] == true
    val phase = state.text("phase")
    val id = state.text("id")
    val friend = state.people().firstOrNull { it["status"] == "received" }?.get("code")?.toString().orEmpty()
    val prompt = if (phase == "invited") id else if (phase.isEmpty()) friend else ""
    suspend fun request(action: String, extra: StateMap = emptyMap()): Unit = mutex.withLock {
        try {
            val payload = if (action == "alerts" && extra["token"] != "") {
                mapOf("token" to FirebaseMessaging.getInstance().token.await())
            } else extra
            val reply = context.rivalCall(uid, payload + ("action" to action))
            currentCoroutineContext().ensureActive()
            deadline = SystemClock.elapsedRealtime() + ((reply["remaining"] as? Number)?.toLong() ?: 0L)
            state = reply
            if (reply["enabled"] != true) opened = false
            if (action != "state" || problem.startsWith("Connection")) problem = ""
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e is WorkerApiException && e.code in listOf("permission-denied", "unauthenticated", "not-found")) {
                state = mapOf("enabled" to false)
                opened = false
            }
            problem = if (e is WorkerApiException && e.code == "failed-precondition") e.message
                else "Connection interrupted. Checking again…"
        }
    }
    fun send(action: String, extra: StateMap = emptyMap()) {
        if (busy) return
        busy = true
        val params = extra + ("id" to id)
        scope.launch { try { request(action, params) } finally { busy = false } }
    }
    val refresh by refreshInvites.collectAsState()
    LaunchedEffect(owner, refresh, opened, phase) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            RivalMessages.foreground = true
            try {
                context.getSystemService(NotificationManager::class.java)?.cancel(INVITE_NOTIFICATION)
                while (isActive) {
                    request("state")
                    if (state["enabled"] == false || state.isEmpty()) break
                    delay(when (state.text("phase")) {
                        "countdown", "playing" -> 1400L
                        "waiting", "invited" -> 2400L
                        else -> if (opened) 6000L else 30000L
                    })
                }
            } finally { RivalMessages.foreground = false }
        }
    }
    LaunchedEffect(prompt) { if (prompt.isEmpty()) dismissed = "" }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) send("alerts") else problem = "Invites will appear only inside Potato Math."
    }
    if (!enabled) return null
    if (!opened && canPrompt && prompt.isNotEmpty() && dismissed != prompt) {
        AlertDialog(onDismissRequest = { dismissed = prompt },
            title = { Text(if (phase == "invited") "Ready for a duel?" else "New friend request") },
            text = { Text(if (phase == "invited") "#${state["opponent"]} invited you to ${state["mode"]} · ${state["level"]}. Review before playing."
                else "#$friend wants to play Potato Rivals with you.") },
            confirmButton = { TextButton(onClick = { opened = true }) { Text("Review") } },
            dismissButton = { TextButton(onClick = { dismissed = prompt }) { Text("Later") } })
    }
    if (opened) {
        fun close() { opened = false; dismissed = prompt }
        Dialog(onDismissRequest = ::close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize(), color = Color(0xfff5f4ff), contentColor = ink) {
                Column(Modifier.safeDrawingPadding().imePadding().fillMaxWidth().wrapContentWidth()
                    .widthIn(max = 540.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Potato Rivals", Modifier.weight(1f), fontSize = 25.sp, fontWeight = FontWeight.Black)
                        TextButton(onClick = ::close) { Text(if (phase in listOf("playing","countdown")) "Minimize" else "Close", color = violet) }
                    }
                    if (problem.isNotEmpty()) Text(problem, color = Color(0xff9d163e))
                    if (phase.isNotBlank()) Match(state, deadline, busy, ::send)
                    if (phase.isEmpty() || phase == "result") Lobby(state, busy, ::send) {
                        when {
                            state["alerts"] == true -> send("alerts", mapOf("token" to ""))
                            Build.VERSION.SDK_INT >= 33 -> permission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                            else -> send("alerts")
                        }
                    }
                }
            }
        }
    }
    return { opened = true }
}

@Composable
private fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = RoundedCornerShape(24.dp), color = ink, contentColor = Color.White) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
private fun Action(label: String, enabled: Boolean, modifier: Modifier = Modifier, click: () -> Unit) {
    Button(click, modifier.heightIn(min = 48.dp), enabled = enabled,
        colors = ButtonDefaults.buttonColors(containerColor = lime, contentColor = ink)) {
        Text(label, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Lobby(s: StateMap, busy: Boolean, send: (String, StateMap) -> Unit, alerts: () -> Unit) {
    var code by remember { mutableStateOf("") }
    var level by remember { mutableStateOf("Easy") }
    var mode by remember { mutableStateOf("Mixed") }
    var remove by remember { mutableStateOf("") }
    Panel {
        Text("YOUR PRIVATE FRIEND CODE", color = lime, fontSize = 12.sp)
        Text(s.text("code"), fontSize = 32.sp, fontWeight = FontWeight.Black, letterSpacing = 5.sp)
        Text("Only approved testers can add you. Share this code privately.")
        Action(if (s["alerts"] == true) "Turn off invite alerts" else "Notify me about invites", !busy, click = alerts)
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(Modifier.weight(1f), color = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(16.dp)) {
            OutlinedTextField(code, { code = it.filter(Char::isDigit).take(6) }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                label = { Text("Friend code") }, shape = RoundedCornerShape(16.dp))
        }
        Action("Add", !busy && code.length == 6) { send("add", mapOf("code" to code)) }
    }
    Text("Set up a duel", fontWeight = FontWeight.Bold, fontSize = 20.sp)
    Text("60 seconds · Correct +2 · Wrong −1\nFriendly matches have no coins or ranking points.")
    Picks(listOf("Mixed","+","−","×","÷"), mode) { mode = it }
    Picks(listOf("Easy","Medium","Hard"), level) { level = it }
    Text("Friends", fontWeight = FontWeight.Bold, fontSize = 20.sp)
    if (s.people().isEmpty()) Text("Add a friend above to start your first duel.")
    for (person in s.people()) {
        val peer = person["code"].toString()
        val status = person["status"]
        val data = mapOf("code" to peer)
        Panel {
            Text("#$peer  ·  " + when (status) {
                "sent" -> "Request sent"
                "received" -> "Wants to play"
                else -> "Friend"
            })
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (status == "friend") Action("Invite", !busy) { send("invite", data + mapOf("mode" to mode, "level" to level)) }
                if (status == "received") Action("Accept", !busy) { send("accept", data) }
                TextButton(onClick = { if (status == "friend") remove = peer else send("remove", data) }, enabled = !busy) {
                    Text(when (status) { "friend" -> "Remove"; "sent" -> "Cancel request"; else -> "Decline" }, color = Color.White)
                }
            }
        }
    }
    if (remove.isNotEmpty()) AlertDialog(onDismissRequest = { remove = "" }, title = { Text("Remove #$remove?") },
        text = { Text("You’ll need to add each other again to play.") },
        confirmButton = { TextButton(onClick = { send("remove",mapOf("code" to remove)); remove = "" }) { Text("Remove") } },
        dismissButton = { TextButton(onClick = { remove = "" }) { Text("Keep friend") } })
}

@Composable
private fun Picks(values: List<String>, selected: String, pick: (String) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEach { value ->
            Surface(onClick = { pick(value) }, shape = RoundedCornerShape(16.dp),
                color = if (selected == value) violet else Color.White, contentColor = if (selected == value) Color.White else ink) {
                Box(Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp).padding(horizontal = 12.dp), contentAlignment = Alignment.Center) {
                    Text(value, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun Match(s: StateMap, deadline: Long, busy: Boolean, send: (String, StateMap) -> Unit) {
    var seconds by remember(deadline) { mutableLongStateOf(((deadline-SystemClock.elapsedRealtime()+999)/1000).coerceAtLeast(0)) }
    var confirm by remember(s["id"]) { mutableStateOf(false) }
    val phase = s.text("phase")
    LaunchedEffect(deadline) {
        while (seconds > 0) {
            delay(200)
            seconds = ((deadline-SystemClock.elapsedRealtime()+999)/1000).coerceAtLeast(0)
        }
    }
    val score = (s["score"] as? Number)?.toInt() ?: 0
    val rival = (s["rival"] as? Number)?.toInt() ?: 0
    Panel {
        Text("#${s["opponent"]}   /   ${s["mode"]}   ·   ${s["level"]}", color = lime)
        Text(when (phase) {
            "invited" -> "Duel invitation"
            "waiting" -> "Waiting for your friend"
            "countdown" -> "Get ready"
            "result" -> when {
                s["left"] == "you" -> "You left the duel"
                s["left"] == "friend" -> "Your friend left"
                score == rival -> "It’s a draw"
                score > rival -> "You won!"
                else -> "Your friend won"
            }
            else -> "Time left"
        }, fontWeight = FontWeight.Black, fontSize = 24.sp)
        if (phase != "result") Text("${seconds}s", fontSize = 32.sp, color = lime, fontWeight = FontWeight.Bold)
        if (phase in listOf("playing","result")) Text("You   $score       /       Friend   $rival", fontSize = 20.sp)
        else Text("60 seconds · Correct +2 · Wrong −1")
        if (phase == "invited") Action("Accept and play", !busy && seconds > 0) { send("join", emptyMap()) }
    }
    if (phase == "playing") {
        Text(s.text("question"), Modifier.fillMaxWidth().wrapContentWidth(), fontWeight = FontWeight.Black, fontSize = 42.sp)
        (s["options"] as? List<*>)?.chunked(2)?.forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { answer ->
                    Button(onClick = { send("answer", mapOf("index" to s["index"], "answer" to answer)) },
                        modifier = Modifier.weight(1f).heightIn(min = 72.dp), enabled = !busy && seconds > 0,
                        colors = ButtonDefaults.buttonColors(containerColor = violet, contentColor = Color.White)) {
                        Text(answer.toString(), fontSize = 26.sp)
                    }
                }
            }
        }
        Text("Minimizing keeps the clock running.")
    }
    if (phase != "result") TextButton(onClick = {
        if (phase == "waiting" || phase == "invited") send("cancel", emptyMap()) else confirm = true
    }, enabled = !busy) {
        Text(when (phase) { "waiting" -> "Cancel invitation"; "invited" -> "Decline"; else -> "Leave duel" }, color = violet)
    }
    if (confirm && phase != "result") AlertDialog(onDismissRequest = { confirm = false },
        title = { Text("End this duel for both players?") },
        confirmButton = { TextButton(onClick = { send("leave",emptyMap()); confirm = false }) { Text("Leave duel") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Keep playing") } })
}
