package com.example.rivals

import android.os.SystemClock
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.audio.SoundEffectEngine
import com.example.ui.components.PipMood
import com.example.ui.theme.OutfitFontFamily
import kotlinx.coroutines.delay

@Composable
private fun ClockFace(seconds: Int, duration: Int, large: Boolean = false) {
    val urgent = seconds <= 10 && duration != 5
    val progress by animateFloatAsState((seconds.toFloat()/duration).coerceIn(0f,1f), tween(450), label = "seconds")
    val tint by animateColorAsState(if (urgent) Peach else Gold,label = "clock")
    Box(Modifier.size(if (large) 92.dp else 62.dp).background(Night,CircleShape)
        .clearAndSetSemantics { contentDescription = "$seconds seconds left" },contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize().padding(3.dp)) {
            val stroke = Stroke(4.dp.toPx(),cap = StrokeCap.Round)
            drawCircle(Line,style = stroke)
            drawArc(tint,-90f,360f*progress,false,style = stroke)
        }
        AnimatedContent(seconds,transitionSpec = { (scaleIn(initialScale = 1.2f) + fadeIn()) togetherWith fadeOut(tween(80)) },
            label = "countdown") { value ->
            Headline(value.toString(),if (large) 40 else 22,tint)
        }
    }
}

@Composable
internal fun Invitation(s: StateMap, seconds: Int, busy: Boolean, send: Send) {
    val phase = s.text("phase")
    val countdown = phase == "countdown"
    val ready = phase == "ready"
    val invited = phase == "invited"
    LaunchedEffect(seconds, countdown) {
        if (countdown && seconds in 1..5) SoundEffectEngine.playCountdownTick()
    }
    Arena(Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(vertical = 26.dp), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Caption(when { ready -> "READY CHECK"; countdown -> "STARTING IN"; invited -> "DUEL INVITATION"; else -> "INVITE SENT" },Gold)
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                FaceOff(minOf(104.dp,maxWidth*.29f),s.text("mascot"),s.text("peerMascot")) { ClockFace(seconds,if (countdown) 5 else if (ready) 30 else 90,countdown) }
            }
            Headline(when { ready -> if (s["peerReady"] == true) "Your friend is ready" else "Waiting for your friend"; countdown -> "Get ready!"; invited -> "${s.friendName()} invited you"; else -> "Waiting for ${s.friendName()}" },22)
            Text(s.rules(),color = Color.White)
        }
    }
    Tile {
        Headline(if (countdown) "Race the clock" else "Friendly duel",20)
        Text("Both players get the same questions. Earn 2 points for each correct answer and lose ${if (s["format"] == "Accuracy") 3 else 1} for a mistake.",color = Mist)
        Text(if (countdown) "Stay here. The clock keeps running if you leave the app."
            else if(s["rewards"]==true && s["xpOnly"]==true) "10 games daily. Both players need 3 correct answers for XP. No coin prizes."
            else if(s["rewards"]==true) "Finish with 3 correct answers each. Only the first 3 qualifying duels each day earn rewards."
            else "No coins or weekly ranking points are at stake.",color = Gold)
    }
    s.previousDuel()?.let { last ->
        Tile {
            Caption("LAST DUEL", Mint)
            Headline("You ${last.number("score")}  ·  ${s.friendName()} ${last.number("rival")}", 18)
            if (last.text("reason") == "earned") {
                Text(last.duelAward(), color = Gold)
            }
        }
    }
    if (ready) {
        val fee = s.number("entryFee")
        if (s.number("extraFee") > 0) {
            Text(if (fee > 0) "Your entry · $fee coins" else "Your entry · Free", color = Gold)
            Text("Both ready starts the duel. Failed starts and unrecoverable server errors return your entry and game. Quit after the start and only your friend gets a refund. Rejoin before time runs out if disconnected.",color = Mist)
        }
        Text("Both players must tap Ready within 12 seconds of each other. Stay here for the countdown.",color = Mist)
        RivalButton(if (s["ready"] == true) "Ready · waiting…" else if (fee > 0) "Ready · Pay $fee coins" else "Ready", Icons.Rounded.Check,
            Modifier.fillMaxWidth(),enabled = s["ready"] != true && !busy && seconds > 0) { send("ready",mapOf("entryFee" to fee, "entryVersion" to 1)) }
    }
    val freeJoin = s["quickFree"] == true && s.number("entryFee") == 0
    if (invited && freeJoin) Text("Stay here for the countdown. Ready lasts 12 seconds.",color = Mint)
    if (invited) RivalButton(if (freeJoin) "Accept & Ready · Free" else "Accept invitation", Icons.Rounded.PlayArrow, Modifier.fillMaxWidth(),enabled = !busy && seconds>0) {
        send("join",mapOf("readyWithAction" to freeJoin,"entryVersion" to 1,"entryFee" to 0))
    }
    if (!countdown) RivalButton(if (invited) "Decline" else "Cancel invitation",Icons.Rounded.Close,
        Modifier.fillMaxWidth(),Panel,!busy && seconds>0) { send("cancel",emptyMap()) }
}

@Composable
private fun SideScore(mine: Boolean, s: StateMap, compact: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        if (!compact) RivalFace(mine,62.dp,mascot = s.text(if (mine) "mascot" else "peerMascot"))
        Text(if (mine) "You" else s.friendName(),Modifier.widthIn(max = 98.dp),
            fontSize = 14.sp,fontWeight = FontWeight.Bold,color = if (mine) Mint else Peach,
            maxLines = 1,overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        AnimatedContent(s.number(if (mine) "score" else "rival"),
            transitionSpec = { (slideInVertically { it/2 } + fadeIn()) togetherWith fadeOut(tween(80)) },
            label = "points") { score -> Headline(score.toString(),30) }
    }
}

@Composable
private fun Scoreboard(s: StateMap, seconds: Int, compact: Boolean) {
    val lead = s.number("score") - s.number("rival")
    val share by animateFloatAsState(.5f + .43f*lead/(kotlin.math.abs(lead)+5f), label = "lead")
    Column(Modifier.fillMaxWidth(),horizontalAlignment = Alignment.CenterHorizontally,verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.SpaceEvenly,verticalAlignment = Alignment.CenterVertically) {
            SideScore(true,s,compact)
            ClockFace(seconds,s.number("seconds").takeIf { it > 0 } ?: 60)
            SideScore(false,s,compact)
        }
        Row(Modifier.fillMaxWidth().height(6.dp).padding(horizontal = 8.dp),horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Spacer(Modifier.weight(share).fillMaxHeight().background(Mint,CircleShape))
            Spacer(Modifier.weight(1f-share).fillMaxHeight().background(Peach,CircleShape))
        }
    }
}

@Composable
private fun Question(s: StateMap, feedback: String, compact: Boolean) {
    Surface(Modifier.fillMaxWidth(),shape = RoundedCornerShape(22.dp),color = Panel) {
        Column(Modifier.fillMaxWidth().padding(vertical = if (compact) 10.dp else 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Caption("QUESTION ${s.number("index")+1}",Color.White)
            AnimatedContent(s.number("index") to s.text("question"), label = "equation",
                transitionSpec = { (slideInHorizontally(tween(115)) { it/9 } + fadeIn(tween(90))) togetherWith fadeOut(tween(45)) }) {
                Headline(it.second,if (compact) 38 else 48)
            }
            AnimatedContent(feedback,label = "feedback") {
                Caption(it.ifEmpty { "CHOOSE AN ANSWER" }, when { it.startsWith("+") -> Mint; it.isEmpty() -> Mist; else -> Peach })
            }
        }
    }
}

@Composable
private fun Answers(s: StateMap, busy: Boolean, seconds: Int, compact: Boolean, send: Send) {
    val index = s.number("index")
    var selected by remember(index) { mutableStateOf<Int?>(null) }
    val choices = (s["options"] as? List<*>)?.filterIsInstance<Number>()?.map { it.toInt() }.orEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        choices.chunked(2).forEachIndexed { row, pair ->
            Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEachIndexed { col, answer ->
                    val active = busy && selected == answer
                    val tint = when (row*2+col) { 0 -> Mint; 1 -> Iris; 2 -> Gold; else -> Peach }
                    val fill by animateColorAsState(if (active) tint else Panel,tween(110),label = "selection")
                    val zoom by animateFloatAsState(if (active) .94f else 1f,label = "answer press")
                    Surface(onClick = {
                        selected = answer
                        send("answer",mapOf("index" to index,"answer" to answer))
                    },modifier = Modifier.weight(1f).graphicsLayer { scaleX = zoom; scaleY = zoom }
                        .heightIn(min = if (compact) 64.dp else 88.dp),
                        enabled = !busy && seconds > 0, shape = RoundedCornerShape(22.dp),
                        color = fill, border = BorderStroke(1.dp,tint.copy(.58f))) {
                        Box(Modifier.padding(10.dp),contentAlignment = Alignment.Center) {
                            Spacer(Modifier.align(Alignment.TopStart).size(7.dp).background(if (active) Night else tint,CircleShape))
                            Headline(answer.toString(),29,if (active) Night else Color.White)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun LiveDuel(s: StateMap, seconds: Int, busy: Boolean, send: Send, leave: () -> Unit) {
    val index = (s["confirmed"] as? Number)?.toInt() ?: s.number("index")
    var previous by remember { mutableStateOf(index to s.number("score")) }
    var feedback by remember { mutableStateOf("") }
    LaunchedEffect(index) {
        val score = s.number("score")
        val diff = score - previous.second
        val advanced = index == previous.first + 1
        feedback = ""
        previous = index to score
        if (advanced && (diff == 2 || diff == -1 || diff == -3)) {
            feedback = if (diff == 2) "+2   CORRECT" else "$diff   TRY THE NEXT ONE"
            if (diff == 2) SoundEffectEngine.playCorrect() else SoundEffectEngine.playWrong()
            delay(500)
            feedback = ""
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth >= 600.dp && maxHeight < 510.dp
        val compact = maxHeight < 580.dp
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally) {
            if (wide) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.spacedBy(16.dp),verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f),verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Scoreboard(s,seconds,true)
                        Question(s,feedback,true)
                    }
                    Box(Modifier.weight(1f)) { Answers(s,busy,seconds,true,send) }
                }
            } else {
                Scoreboard(s,seconds,compact)
                Question(s,feedback,compact)
                Answers(s,busy,seconds,compact,send)
            }
            if (seconds == 0) Text("Checking the final score…",color = Gold)
            else Text("Minimizing keeps the timer running.",color = Mist,fontSize = 13.sp)
            TextButton(onClick = leave) { Text("Leave duel",color = Peach) }
        }
    }
}

@Composable
internal fun Finish(s: StateMap, busy: Boolean, send: Send) {
    val score = s.number("score")
    val rival = s.number("rival")
    val left = s.text("left")
    val win = left.isEmpty() && score > rival
    val title = when { s["voided"]==true -> "Duel cancelled"; s["transferred"]==true -> "Duel ended · device changed"; left == "you" -> "You left the duel"; left == "friend" -> "Your friend left"
        win -> "You won!"; score == rival -> "It’s a draw"; else -> "Your friend won" }
    Arena(Modifier.fillMaxWidth(),celebrate = win) {
        Column(Modifier.fillMaxWidth().padding(vertical = 24.dp),horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Rounded.EmojiEvents,null,Modifier.size(42.dp),tint = Gold)
            Headline(title,30)
            Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.SpaceEvenly,verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    RivalFace(true,82.dp,if (win) PipMood.VICTORY else PipMood.IDLE,s.text("mascot"))
                    SideScore(true,s,true)
                }
                Headline("VS",18,Gold)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    RivalFace(false,82.dp,if (left.isEmpty() && rival>score) PipMood.VICTORY else PipMood.IDLE,s.text("peerMascot"))
                    SideScore(false,s,true)
                }
            }
            Text(s.rules(),color = Color.White)
        }
    }
    if (s["entryReturned"] == true) {
        Text(if (s.number("entryPaid") > 0) "${s.number("entryPaid")} coins refunded · game returned" else "Free game returned",color = Mint)
    } else if (s.number("entryPaid") > 0) Text("Entry · ${s.number("entryPaid")} coins",color = Mist)
    DuelComparison(s,s.friendName())
    if(s["voided"]!=true && (s["rewards"]==true || s.text("reason").isNotEmpty())) Tile {
        Caption("DUEL REWARDS",Mint)
        when(s.text("reason")) {
            "earned" -> {
                Headline(s.duelAward(),21,Gold)
                Text("Added to your account. No weekly league XP.",color=Mist)
            }
            "limit" -> Text("Daily rewards complete. Play again after 00:00 UTC.",color=Mist)
            "left" -> Text(if(s["transferred"]==true) "Switching devices ends the duel for both players. No rewards this round." else "No reward for an early exit.",color=Mist)
            "practice" -> Text("You both need at least 3 correct answers to earn rewards.",color=Mist)
            "paused" -> Text("Duel rewards are paused.",color=Mist)
            else -> Text("Practice match. Both players need 1.1.18 or newer for rewards.",color=Mist)
        }
    }
    Review(s)
    RivalButton("Invite to rematch",Icons.Rounded.Replay,Modifier.fillMaxWidth(),enabled = !busy) {
        send("invite",mapOf("code" to s.text("opponent"),"mode" to s.text("mode"),"level" to s.text("level"),"seconds" to s.number("seconds"),"format" to s.text("format")))
    }
}

@Composable
private fun DuelComparison(s: StateMap, friend: String) {
    val mine = s.stats(true)
    val peer = s.stats(false)
    @Composable
    fun metric(label: String, left: String, right: String, header: Boolean = false) {
        Row(Modifier.fillMaxWidth(),verticalAlignment = Alignment.CenterVertically) {
            Text(left,Modifier.weight(1f),color = Mint,fontWeight = FontWeight.Bold,
                maxLines = 1,overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(label,Modifier.weight(1.25f),fontSize = 13.sp,color = if (header) Color.White else Mist,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            Text(right,Modifier.weight(1f),color = Peach,fontWeight = FontWeight.Bold,
                textAlign = androidx.compose.ui.text.style.TextAlign.End,maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
    Tile {
        metric("Round stats","You",friend,true)
        HorizontalDivider(color = Line)
        metric("Answered",mine?.attempts?.toString() ?: "—",peer?.attempts?.toString() ?: "—")
        metric("Correct",mine?.correct?.toString() ?: "—",peer?.correct?.toString() ?: "—")
        metric("Missed",mine?.mistakes?.toString() ?: "—",peer?.mistakes?.toString() ?: "—")
        metric("Accuracy",mine?.accuracy ?: "—",peer?.accuracy ?: "—")
    }
}

@Composable
private fun Review(s: StateMap) {
    val answers = s.records("review")
    if (answers.isEmpty()) return
    var expanded by remember(s["id"]) { mutableStateOf(false) }
    TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Hide answers" else "Review answers", color = Mint) }
    if (expanded) for (q in answers) {
        val correct = q.number("answer") == q.number("selected")
        Text("${q.text("question")} = ${q.number("answer")}" + if (correct) "  ✓" else "   ·   You chose ${q.number("selected")}",
            color = if (correct) Mint else Peach)
    }
}

@Composable
internal fun History(s: StateMap) {
    val games = s.records("history")
    val complete = games.filter { it.text("left").isEmpty() }
    val wins = complete.count { it.number("score") > it.number("rival") }
    val draws = complete.count { it.number("score") == it.number("rival") }
    val friend = s.friendName(s.text("historyPeer"))
    Headline("You vs $friend",22)
    Text("Last 12 duels within 30 days. Early exits don’t count.",color = Mist)
    if (games.isEmpty()) Text("No duels yet.",color = Mist)
    else Text("$wins wins  ·  $draws draws  ·  ${complete.size-wins-draws} losses",color = Mint)
    if (complete.isNotEmpty()) {
        val best = complete.maxOf { it.number("score") }
        val theirs = complete.maxOf { it.number("rival") }
        Text("Best scores · You $best  /  $friend $theirs", color = Gold)
    }
    for (g in games) key(g["id"]) {
        Tile {
            val time = (g["endedAt"] as? Number)?.toLong() ?: 0L
            Caption(java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date(time)))
            Headline("You ${g.number("score")}   ·   $friend ${g.number("rival")}",20)
            Text(g.rules(),color = Mist)
            val mine = g.stats(true)
            val peer = g.stats(false)
            if (mine != null && peer != null) Text("Accuracy   ${mine.accuracy}  ·  ${peer.accuracy}",color = Mint)
            if (g["transferred"]==true) Text("Device changed · no reward",color=Gold)
            else if (g.text("left").isNotEmpty()) Text(if (g["left"] == "you") "You left" else "Your friend left",color = Gold)
            if(g.text("reason")=="earned") Text(g.duelAward(),color=Gold)
            Review(g)
        }
    }
}
