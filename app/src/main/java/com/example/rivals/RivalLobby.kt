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
            BoxWithConstraints(Modifier.fillMaxWidth()) { FaceOff(minOf(74.dp,maxWidth*.25f),s.text("mascot"),s.records("friends").firstOrNull { it.text("status")=="friend" }?.text("mascot").orEmpty()) }
            Headline("One clock. Two rivals.",22)
            Text("Same questions  ·  Sprint or Accuracy",color = Color.White,fontSize = 14.sp)
        }
    }
    if (s.number("extraFee") > 0) Tile {
        Caption("DAILY GAMES  ·  ${s.number("gamesLeft")} LEFT", Mint)
        Text("First 5 free · games 6–10 cost ${s.number("extraFee")} coins each",color=Color.White)
        Text("Your price depends on your own games today. Resets at 00:00 UTC.",color=Mist)
    }
    FriendCode(s.text("code"),add)
    Text("Only add people you know. Friends see the first word of your nickname and online status. Keep contact details private. Use the friend menu to report abuse.",color = Mist,fontSize = 13.sp)
    if (s["rewards"]==true) {
        val xpOnly=s["xpOnly"]==true
        val maxDuels=if(xpOnly) 10 else 3
        val count=s.number("rewardCount").coerceIn(0,maxDuels)
        val days=s.number("rewardDays").coerceIn(0,3)
        var details by remember { mutableStateOf(false) }
        Surface(onClick = { details = true },modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),color = Panel,contentColor = Color.White) {
            Row(Modifier.padding(horizontal = 14.dp,vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f),verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Caption("DAILY DUELS  $count/$maxDuels",Mint)
                    Text(when (count) {
                        0 -> if (xpOnly) "Next · 30 XP" else "Next · 30 XP + 20 coins"
                        maxDuels -> "Daily rewards complete"
                        else -> if (xpOnly) "Next · 10 XP" else "Next · 10 XP + 5 coins"
                    },fontWeight = FontWeight.SemiBold,fontSize = 15.sp)
                }
                Icon(Icons.Rounded.EmojiEvents,"Duo badge",Modifier.size(18.dp),tint = Gold)
                Text("$days/3",color = Gold,fontWeight = FontWeight.Bold)
                Icon(Icons.Rounded.ChevronRight,"Reward details",Modifier.size(18.dp),tint = Mist)
            }
        }
        if (details) AlertDialog(onDismissRequest = { details = false },
            title = { Text("Daily duels · $count/$maxDuels") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Finish a duel with at least 3 correct answers each.")
                    Text(if (xpOnly) "First qualifying duel · 30 XP. Next qualifying duels · 10 XP. Wins add 5 XP. No coin prizes." else "The first duel earns 30 XP and 20 coins. The next two earn 10 XP and 5 coins each. Each win adds 5 XP on those three duels.")
                    Text("Daily games and rewards reset at 00:00 UTC.")
                    Text("Duo badge · $days/3 days",fontWeight = FontWeight.Bold)
                    Text(if (days == 3) "You earned this week’s badge!" else "Earn duel rewards on three different days this week.")
                }
            },confirmButton = { TextButton(onClick = { details = false }) { Text("Got it") } })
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
        val name = if (status == "friend") s.friendName(peer) else "#$peer"
        var menu by remember { mutableStateOf(false) }
        val muted = person["muted"] == true
        val availability = person["availability"] as? String
        Surface(Modifier.fillMaxWidth(),color = Panel,contentColor = Color.White,shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.padding(horizontal = 12.dp,vertical = 8.dp)) {
                Row(Modifier.fillMaxWidth(),verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RivalFace(false,44.dp,mascot = person["mascot"] as? String ?: "")
                    Column(Modifier.weight(1f)) {
                        Text(name,fontWeight = FontWeight.Bold,fontSize = 17.sp,maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                        val online = person["online"] == true
                        Text(when (status) {
                            "received" -> "Friend request"
                            "sent" -> "Request sent"
                            "blocked" -> "Blocked"
                            else -> availability ?: if (online) "Online" else "Offline"
                        },color = if (online) Mint else Mist,fontSize = 13.sp)
                    }
                    if (status == "friend") {
                        FilledIconButton(onClick = { challenge(peer) },enabled = !busy && availability == null,
                            colors = IconButtonDefaults.filledIconButtonColors(containerColor = Mint,contentColor = Night)) {
                            Icon(Icons.Rounded.Bolt,"Challenge $name")
                        }
                        Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert,"Options for $name") }
                            DropdownMenu(expanded = menu,onDismissRequest = { menu = false }) {
                                fun choose(action: () -> Unit) { menu = false; action() }
                                DropdownMenuItem(text = { Text("Duel history") }, enabled = !busy,
                                    onClick = { choose { send("history",data) } })
                                DropdownMenuItem(text = { Text("Edit nickname") },
                                    onClick = { choose { alias = person["alias"] as? String ?: ""; editing = true } })
                                DropdownMenuItem(text = { Text(if (muted) "Unmute invites" else "Mute invites") },
                                    enabled = !busy,onClick = { choose { send("mute",data + ("muted" to !muted)) } })
                                DropdownMenuItem(text = { Text("Remove friend") },onClick = { choose { confirmation = "unfriend" } })
                                DropdownMenuItem(text = { Text("Report and block") },onClick = { choose { confirmation = "report" } })
                                DropdownMenuItem(text = { Text("Block player") },onClick = { choose { confirmation = "block" } })
                            }
                        }
                    }
                }
                if (status != "friend") Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
                    when (status) {
                        "received" -> {
                            TextButton(enabled = !busy,onClick = { send("accept",data) }) { Text("Accept",color = Mint) }
                            TextButton(enabled = !busy,onClick = { send("decline",data) }) { Text("Decline",color = Mist) }
                            TextButton(onClick = { confirmation = "block" }) { Text("Block",color = Peach) }
                            TextButton(enabled = !busy,onClick = { confirmation = "report" }) { Text("Report",color = Peach) }
                        }
                        "blocked" -> TextButton(enabled = !busy,onClick = { send("unblock",data) }) { Text("Unblock",color = Mint) }
                        else -> TextButton(enabled = !busy,onClick = { send("withdraw",data) }) { Text("Cancel request",color = Mint) }
                    }
                }
            }
        }
        if (editing) AlertDialog(onDismissRequest = { editing = false },
            title = { Text("Private nickname") },
            text = { OutlinedTextField(alias,{ alias = it.take(24) },singleLine = true,
                supportingText = { Text("Leave blank to use your friend’s nickname.") }) },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("Cancel") } },
            confirmButton = { TextButton(enabled = !busy,onClick = {
                editing = false
                send("alias",data + ("alias" to alias.trim()))
            }) { Text("Save") } })
        if (confirmation.isNotEmpty()) {
            val report = confirmation == "report"
            val block = confirmation == "block" || report
            ConfirmRival(if (report) "Report and block $name?" else if (block) "Block $name?" else "Remove $name?",
                (if (report) "Send this player’s nickname or request for review. " else "") +
                "This clears your shared duel history and friendship." + if (block) " They can’t send requests until you unblock them." else " You’ll need to add each other again.",
                if (report) "Report and block" else if (block) "Block" else "Remove friend", { confirmation = "" }) {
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
        Text("Enter the six digits from their Rivals lobby. Once you’re friends, you’ll see the first word of each other’s nickname and the equipped mascot.", color = Mist)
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
internal fun Challenge(peer: String, busy: Boolean, send: Send, s: StateMap) {
    val rewards = s["rewards"] == true
    var duration by remember(peer) { mutableIntStateOf(60) }
    var format by remember(peer) { mutableStateOf("Sprint") }
    var mode by remember(peer) { mutableStateOf("Mixed") }
    var level by remember(peer) { mutableStateOf("Easy") }
    Arena(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp),horizontalAlignment = Alignment.CenterHorizontally) {
            FaceOff(74.dp,s.text("mascot"),s.friendFor(peer)?.text("mascot").orEmpty())
            Headline("You vs ${s.friendName(peer)}",22)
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
    if (s["quickFree"] != true || s.number("entryFee") > 0) Text(if(s.number("extraFee") > 0) "Your entry · " + (if (s.number("entryFee") > 0) "${s.number("entryFee")} coins" else "Free") + ". Confirm at Ready." else if(rewards) "Both players need version 1.1.18 or newer. Finish with at least 3 correct answers each to earn daily rewards. No league XP."
        else "Friendly duels don’t affect coins or weekly rankings.",color=Mist)
    val quick = s["quickFree"] == true && s.number("entryFee") == 0
    if (quick) Text("Your free Ready lasts 12 seconds. Stay here for the countdown.",color=Mint)
    RivalButton(if (quick) "Invite & Ready · Free" else "Send duel invite", Icons.Rounded.Bolt, Modifier.fillMaxWidth(),enabled = !busy) {
        send("invite",mapOf("readyWithAction" to quick,"entryVersion" to 1,"entryFee" to 0,"code" to peer,"mode" to mode,"level" to level,"seconds" to duration,"format" to format))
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
