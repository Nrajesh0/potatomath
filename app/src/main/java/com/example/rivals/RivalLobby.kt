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
    var remove by remember { mutableStateOf("") }
    Arena(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Caption("FRIENDLY DUEL   /   60 SEC", Gold)
            BoxWithConstraints(Modifier.fillMaxWidth()) { FaceOff(minOf(105.dp,maxWidth*.30f)) }
            Headline("One minute. Two rivals.",22)
            Text("Same questions  ·  +2 correct  ·  −1 wrong",color = Color.White,fontSize = 14.sp)
        }
    }
    FriendCode(s.text("code"),add)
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
    if (people.isEmpty()) {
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
    for (person in people) key(person["code"]) {
        val peer = person["code"].toString()
        val status = person["status"]
        val data = mapOf("code" to peer)
        Tile {
            Row(Modifier.fillMaxWidth(),verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                RivalFace(false,54.dp)
                Column(Modifier.weight(1f)) {
                    Caption(when (status) { "received" -> "FRIEND REQUEST"; "sent" -> "REQUEST SENT"; else -> "FRIEND" },if (status == "received") Gold else Mist)
                    Headline("#$peer",20)
                }
                if (status == "friend") RoundAction(Icons.Rounded.PersonRemove,"Remove friend #$peer",Peach) { remove = peer }
            }
            when (status) {
                "friend" -> RivalButton("Challenge", Icons.Rounded.Bolt,Modifier.fillMaxWidth(), enabled = !busy) { challenge(peer) }
                "received" -> {
                    RivalButton("Accept request",Icons.Rounded.Check, Modifier.fillMaxWidth(),enabled = !busy) { send("accept",data) }
                    RivalButton("Decline",Icons.Rounded.Close,Modifier.fillMaxWidth(),Panel,!busy) { send("remove",data) }
                }
                else -> RivalButton("Cancel request", Icons.Rounded.Close,Modifier.fillMaxWidth(),Panel,!busy) { send("remove",data) }
            }
        }
    }
    if (remove.isNotEmpty()) ConfirmRival("Remove #$remove?", "You’ll need to add each other again to play.", "Remove friend",
        { remove = "" }) { send("remove",mapOf("code" to remove)); remove = "" }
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
internal fun Challenge(peer: String, busy: Boolean, send: Send) {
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
    Text("60 seconds  ·  +2 correct  ·  −1 wrong\nFriendly duels don’t affect coins or weekly rankings.",color = Mist)
    RivalButton("Send duel invite", Icons.Rounded.Bolt, Modifier.fillMaxWidth(),enabled = !busy) {
        send("invite",mapOf("code" to peer,"mode" to mode,"level" to level))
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
