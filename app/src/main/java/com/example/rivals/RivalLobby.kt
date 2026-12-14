package com.example.rivals

import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay

@Composable
internal fun Tile(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), color = Panel, border = BorderStroke(1.dp,Line), contentColor = Color.White) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
private fun FriendCode(code: String, add: (() -> Unit)? = null) {
    val clipboard = LocalClipboardManager.current
    var copied by remember(code) { mutableStateOf(false) }
    LaunchedEffect(copied) { if (copied) { delay(1800); copied = false } }
    Tile {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val compact = maxWidth < 302.dp || androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.12f
            val copyCode: @Composable () -> Unit = {
                Row(Modifier.heightIn(min = 50.dp).clickable(onClickLabel = "Copy my friend code") {
                    clipboard.setText(AnnotatedString(code))
                    copied = true
                }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column {
                        Caption(if (copied) "COPIED" else "YOUR CODE", if (copied) Mint else Mist)
                        Text(code, fontFamily = JetBrainsMonoFontFamily, fontSize = 22.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    }
                    Icon(if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy, null, Modifier.size(18.dp), tint = Mint)
                }
            }
            if (add == null || compact) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    copyCode()
                    if (add != null) RivalButton("Add friend",Icons.Rounded.PersonAdd,Modifier.fillMaxWidth(),onClick = add)
                }
            } else {
                Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.SpaceBetween,verticalAlignment = Alignment.CenterVertically) {
                    copyCode()
                    RivalButton("Add friend", Icons.Rounded.PersonAdd, onClick = add)
                }
            }
        }
    }
}

@Composable
internal fun Friends(s: StateMap, busy: Boolean, send: Send, add: () -> Unit, challenge: (String) -> Unit, alerts: () -> Unit) {
    val people = s.people().sortedBy { when (it["status"]) { "received" -> 0; "friend" -> 1; else -> 2 } }
    val count = people.count { it["status"] == "friend" }
    var requests by remember(people.firstOrNull()?.get("status")) {
        mutableStateOf(people.any { it["status"] == "received" || it["status"] == "sent" })
    }
    val visible = people.filter { (it["status"] in listOf("received","sent")) == requests }
    if (s.text("notice").isNotBlank()) Text(s.text("notice"), color = Gold)
    Arena(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Caption("FRIENDLY DUEL   /   30–90 SEC", Gold)
            BoxWithConstraints(Modifier.fillMaxWidth()) { FaceOff(minOf(105.dp,maxWidth*.30f)) }
            Headline("One clock. Two rivals.",22)
            Text("Same questions  ·  Sprint or Accuracy",color = Color.White,fontSize = 14.sp)
        }
    }
    FriendCode(s.text("code"),add)
    if (s["rewards"]==true) {
        val count=s.number("rewardCount").coerceIn(0,3)
        val days=s.number("rewardDays").coerceIn(0,3)
        Tile {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Caption("DAILY DUELS",Mint)
                Spacer(Modifier.weight(1f))
                Caption("$count / 3",Gold)
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                repeat(3) { i ->
                    Box(Modifier.weight(1f).height(6.dp).background(if(i<count) Mint else Line,RoundedCornerShape(3.dp)))
                }
            }
            Headline(when(count) {
                0 -> "Next duel · 30 XP + 20 coins"
                3 -> "Daily rewards complete"
                else -> "Next duel · 10 XP + 5 coins"
            },18)
            Text(if(count<3) "Both players must finish with 3 or more correct answers. Win for 5 extra XP."
                else "Keep playing for fun. Rewards reset at 00:00 UTC.",color=Mist)
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Rounded.EmojiEvents,null,tint=if(days==3) Gold else Mist)
                Text(if(days==3) "Duo badge earned this week" else "Duo badge · $days of 3 days together this week",
                    color=if(days==3) Gold else Color.White)
            }
        }
    }
    Row(Modifier.fillMaxWidth(),verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Headline("Friends  ·  $count",22)
            Text(if (s["alerts"] == true) "Invite alerts on" else "Invite alerts off",color = Mist,fontSize = 14.sp)
        }
        Switch(checked = s["alerts"] == true, onCheckedChange = { alerts() },enabled = !busy,
            modifier = Modifier.semantics { contentDescription = "Invite alerts" },
            colors = SwitchDefaults.colors(checkedTrackColor = Mint,checkedThumbColor = Night,
                uncheckedTrackColor = Panel,uncheckedThumbColor = Mist))
    }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Choice("All friends", "All friends", !requests, Mint) { requests = false }
        Choice("Requests (${people.count { it["status"] == "received" || it["status"] == "sent" }})", "Requests", requests, Gold) { requests = true }
    }
    if (visible.isEmpty() && requests) Text("No pending requests.",color = Mist)
    if (visible.isEmpty() && !requests) {
        Tile {
            Row(verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Icon(Icons.Rounded.Group,null,Modifier.size(32.dp),tint = Iris)
                Column {
                    Headline("Your first rival",18)
                    Text("Share your code or tap Add friend to enter theirs. Only approved players can join.",color = Mist)
                }
            }
        }
    }
    for (person in visible) key(person["linkId"]) {
        val peer = person["code"].toString()
        val status = person["status"]
        val data = mapOf("code" to peer, "linkId" to person["linkId"])
        var confirmation by remember { mutableStateOf("") }
        var editing by remember { mutableStateOf(false) }
        var alias by remember(person["alias"]) { mutableStateOf(person["alias"] as? String ?: "") }
        Tile {
            Row(Modifier.fillMaxWidth(),verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RivalFace(false,54.dp,mascot = person["mascot"] as? String ?: "")
                Column(Modifier.weight(1f)) {
                    Caption(when (status) { "received" -> "FRIEND REQUEST"; "sent" -> "REQUEST SENT"; "blocked" -> "BLOCKED"; else -> if (person["online"] == true) "ONLINE" else "OFFLINE" },if (status == "received") Gold else Mist)
                    Headline((person["alias"] as? String).orEmpty().ifBlank { "#$peer" },20)
                }
                if (status == "friend") RoundAction(Icons.Rounded.PersonRemove,"Remove friend #$peer",Peach) { confirmation = "unfriend" }
            }
            when (status) {
                "friend" -> {
                    RivalButton("Challenge", Icons.Rounded.Bolt,Modifier.fillMaxWidth(), enabled = !busy) { challenge(peer) }
                    RivalButton("Duel history", Icons.Rounded.History,Modifier.fillMaxWidth(),Panel,!busy) { send("history",data) }
                    TextButton(onClick = { editing = !editing }) { Text("Manage friend  ·  #$peer",color = Mint) }
                    if (editing) {
                        OutlinedTextField(alias, { alias = it.take(24) }, singleLine = true,
                            label = { Text("Nickname only you see",color = Mist) },
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White,unfocusedTextColor = Color.White))
                        TextButton(enabled = !busy, onClick = { send("alias",data + ("alias" to alias)) }) { Text("Save nickname",color = Mint) }
                        val muted = person["muted"] == true
                        TextButton(enabled = !busy, onClick = { send("mute",data + ("muted" to !muted)) }) {
                            Text(if (muted) "Unmute invites" else "Mute invites",color = Mint)
                        }
                    }
                }
                "received" -> {
                    RivalButton("Accept request",Icons.Rounded.Check, Modifier.fillMaxWidth(),enabled = !busy) { send("accept",data) }
                    RivalButton("Decline",Icons.Rounded.Close,Modifier.fillMaxWidth(),Panel,!busy) { send("decline",data) }
                }
                "blocked" -> RivalButton("Unblock",Icons.Rounded.Check,Modifier.fillMaxWidth(),Panel,!busy) { send("unblock",data) }
                else -> RivalButton("Cancel request", Icons.Rounded.Close,Modifier.fillMaxWidth(),Panel,!busy) { send("withdraw",data) }
            }
            if (editing || status == "received") TextButton(onClick = { confirmation = "block" }) { Text("Block player",color = Peach) }
        }
        if (confirmation.isNotEmpty()) {
            val block = confirmation == "block"
            ConfirmRival(if (block) "Block #$peer?" else "Remove #$peer?",
                "This clears your shared duel history and friendship." + if (block) " They can’t send requests until you unblock them." else " You’ll need to add each other again.",
                if (block) "Block" else "Remove friend", { confirmation = "" }) {
                send(confirmation,data)
                confirmation = ""
            }
        }
    }
}

@Composable
internal fun AddFriend(s: StateMap, busy: Boolean, send: Send) {
    var code by remember { mutableStateOf("") }
    val keyboard = LocalSoftwareKeyboardController.current
    val message = s.friendCodeProblem(code)
    val valid = s.canRequest(code) && !busy
    fun submit() {
        if (!valid) return
        keyboard?.hide()
        send("add",mapOf("code" to code))
    }
    Tile {
        Caption("PRIVATE INVITE",Mint)
        Headline("Enter a friend code")
        Text("Ask your friend for the six digits shown in their Rivals lobby.", color = Mist)
        OutlinedTextField(value = code, onValueChange = { code = it.filter { c -> c in '0'..'9' }.takeIf { digits -> digits.length <= 6 } ?: code },
            modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Friend code") },
            textStyle = androidx.compose.ui.text.TextStyle(fontFamily = JetBrainsMonoFontFamily,fontSize = 24.sp,letterSpacing = 4.sp),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number,imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { submit() }),shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White,unfocusedTextColor = Color.White,
                focusedBorderColor = Mint,unfocusedBorderColor = Mist,focusedLabelColor = Mint,unfocusedLabelColor = Mist,cursorColor = Mint))
        if (message.isNotEmpty()) Text(message,color = Peach)
        RivalButton("Send request", Icons.Rounded.PersonAdd,Modifier.fillMaxWidth(),enabled = valid,onClick = ::submit)
    }
    FriendCode(s.text("code"))
    Text("Keep your code private. A friend request needs approval before either of you can start a duel.",color = Mist)
}

@Composable
internal fun Challenge(peer: String, busy: Boolean, send: Send, rewards:Boolean=false) {
    var duration by remember(peer) { mutableIntStateOf(60) }
    var format by remember(peer) { mutableStateOf("Sprint") }
    var mode by remember(peer) { mutableStateOf("Mixed") }
    var level by remember(peer) { mutableStateOf("Easy") }
    Arena(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp),horizontalAlignment = Alignment.CenterHorizontally) {
            FaceOff(74.dp)
            Headline("You vs #$peer",22)
        }
    }
    Tile {
        Caption("MODE   /   ${modes[mode]?.uppercase()}",Mint)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            modes.forEach { (symbol, name) ->
                Choice(if (symbol == "Mixed") "Mix" else symbol,name,mode == symbol,Mint) { mode = symbol }
            }
        }
        Caption("DIFFICULTY",Gold)
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Easy","Medium","Hard").forEach { value -> Choice(value,value,level == value,Gold) { level = value } }
        }
    }
    Tile {
        Caption("DURATION",Mint)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (n in listOf(30,60,90)) Choice("${n}s","$n seconds",duration == n,Mint) { duration = n }
        }
        Caption("SCORING",Gold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (f in listOf("Sprint","Accuracy")) Choice(f,f,format == f,Gold) { format = f }
        }
    }
    Text("$duration seconds  ·  +2 correct  ·  −${if (format == "Sprint") 1 else 3} wrong",color = Mist)
    Text(if(rewards) "Both players need version 1.1.18 or newer. Finish with at least 3 correct answers each to earn daily rewards. No league XP."
        else "Friendly duels don’t affect coins or weekly rankings.",color=Mist)
    RivalButton("Send duel invite", Icons.Rounded.Bolt, Modifier.fillMaxWidth(),enabled = !busy) {
        send("invite",mapOf("code" to peer,"mode" to mode,"level" to level,"seconds" to duration,"format" to format))
    }
}

@Composable
private fun Choice(label: String, name: String, active: Boolean, accent: Color, select: () -> Unit) {
    val bg by animateColorAsState(if (active) accent else Night,label = "selection")
    Surface(onClick = select, modifier = Modifier.semantics { selected = active; contentDescription = name },
        shape = RoundedCornerShape(15.dp),color = bg,contentColor = if (active) Night else Color.White) {
        Box(Modifier.sizeIn(minWidth = 48.dp,minHeight = 48.dp).padding(horizontal = 12.dp),contentAlignment = Alignment.Center) {
            Text(label,fontSize = if (label.length == 1) 23.sp else 15.sp,fontWeight = FontWeight.Bold)
        }
    }
}
