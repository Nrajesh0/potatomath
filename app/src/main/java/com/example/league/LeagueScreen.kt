package com.example.league

import android.os.SystemClock
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.example.ui.components.AppTabHeader
import com.example.ui.components.AtmosphericScreenCanvas
import com.example.ui.components.ChunkyButton
import com.example.ui.theme.LocalNumSparkPalette
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

internal fun timeLeft(ms:Long):String {
    val minutes=ms.coerceAtLeast(0)/60000
    return when {
        minutes>=1440 -> "${minutes/1440}d ${minutes/60%24}h"
        minutes>=60 -> "${minutes/60}h ${minutes%60}m"
        minutes>0 -> "${minutes}m"
        else -> "under a minute"
    }
}

@Composable
internal fun LeagueScreen(client:LeagueClient,haptics:Boolean,back:()->Unit,sprint:()->Unit) {
    val snapshot by client.snapshot.collectAsState()
    val pending by client.pendingEvents.collectAsState(initial=0)
    val owner=LocalLifecycleOwner.current
    val scope=rememberCoroutineScope()
    val gain by client.gain.collectAsState()
    var notice by remember { mutableStateOf("") }
    val feedback=LocalHapticFeedback.current
    LaunchedEffect(owner,client,gain) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (isActive) {
                client.load()
                val s=client.snapshot.value
                val remaining=minOf(60000L,s.board.time("ends")-s.board.time("now")) -
                    (SystemClock.elapsedRealtime()-s.checked)
                delay(if(s.error.isNotBlank()) 60000L else remaining.coerceIn(1500L,60000L))
            }
        }
    }
    LaunchedEffect(snapshot.checked) {
        val b=snapshot.board
        val last=snapshot.previousRank.takeIf { it>0 } ?: return@LaunchedEffect
        val current=b.num("rank")
        if(current>0 && last!=current && haptics) feedback.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    LaunchedEffect(notice) { if(notice.isNotEmpty()) { delay(2800);notice="" } }
    val receipt=snapshot.board.rows("history").firstOrNull()
    var recap by remember { mutableStateOf<Data?>(null) }
    LaunchedEffect(receipt) {
        if(receipt!=null && !client.sawWeek(receipt.num("week"))) recap=receipt
    }
    recap?.let { last ->
        WeekRecap(last) { client.markWeek(last.num("week")); recap=null }
    }
    LeagueContent(snapshot.copy(pending=pending),notice,back,sprint) { action,name ->
        if (!snapshot.loading) {
            val wait=minOf(60000L,snapshot.board.time("ends")-snapshot.board.time("now"))-(SystemClock.elapsedRealtime()-snapshot.checked)
            if(action=="read" && wait>0 && snapshot.checked>0 && snapshot.error.isEmpty())
                notice="Recently checked · Refresh in ${(wait+999)/1000}s"
            else scope.launch { client.load(action,name) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LeagueContent(snapshot:Snapshot,notice:String,back:()->Unit,sprint:()->Unit,send:(String,String)->Unit) {
    val b=snapshot.board
    val entries=b.rows()
    val dropStart=entries.indexOfFirst {
        it.num("eligibleRank")>b.num("humanCount")-b.num("drop") && it.num("xp")<b.num("target")
    }
    val mine=entries.indexOfFirst { it["mine"]==true }
    var safetyKey by remember(b.str("ticket")) { mutableStateOf("") }
    var modal by remember { mutableStateOf("") }
    var pendingName by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(snapshot.checked,snapshot.loading,snapshot.error,pendingName) {
        if(pendingName!=null && !snapshot.loading) {
            if(snapshot.error.isNotBlank()) pendingName=null
            else if(b.str("nickname")==pendingName) {
                modal=""
                pendingName=null
            }
        }
    }
    val state=rememberLazyListState()
    val scope=rememberCoroutineScope()
    val sticky by remember(mine,state) { derivedStateOf {
        mine>=0 && state.layoutInfo.visibleItemsInfo.none { it.index==mine+1 }
    } }
    var clock by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(snapshot.checked) { while(isActive) { clock=SystemClock.elapsedRealtime();delay(10000) } }
    val age=(clock-snapshot.checked).coerceAtLeast(0)
    val ended=b.isNotEmpty() && b.time("ends")<=b.time("now")+age
    val joined=b["joined"]==true
    val q=MaterialTheme.colorScheme
    val p=LocalNumSparkPalette.current
    val action=if(joined) p.emeraldDeep else lime
    val alert=if(joined) q.error else pink
    Surface(Modifier.fillMaxSize(),color=if(joined) q.background else ink,contentColor=if(joined) q.onSurface else Color.White) {
        AtmosphericScreenCanvas(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().background(if(joined) Color.Transparent else ink).safeDrawingPadding().imePadding().wrapContentWidth().widthIn(max=656.dp).fillMaxSize().padding(horizontal=18.dp),
                horizontalAlignment=Alignment.CenterHorizontally) {
                if(joined) {
                    val left=b.time("ends")-b.time("now")-age
                    val remaining=when {
                        ended -> "Calculating results"
                        left>=86400000 -> "${(left+86399999)/86400000}d left"
                        else -> timeLeft(left)+" left"
                    }
                    AppTabHeader("Potato League","${tiers[b.num("tier")]}  ·  $remaining",trailing={
                        IconButton(onClick={modal="history"}) { Icon(Icons.Rounded.EmojiEvents,"Trophy cabinet",tint=p.amberDeep) }
                        IconButton(onClick={modal="rules"}) { Icon(Icons.Rounded.Info,"League rules",tint=q.onSurfaceVariant) }
                    })
                } else Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    IconButton(onClick=back) { Icon(Icons.Rounded.ChevronLeft,"Back") }
                    Label("Potato League",21,modifier=Modifier.weight(1f))
                    IconButton(onClick={modal="rules"}) { Icon(Icons.Rounded.Info,"League rules") }
                }
                if(snapshot.loading && entries.isEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth(),color=lime)
                if(snapshot.error.isNotBlank()) Row(Modifier.padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically) {
                    Label(snapshot.error,14,alert,Modifier.weight(1f))
                    TextButton(enabled=!snapshot.loading,onClick={send("read","")}) { Label("Retry",14,action) }
                }
                if(notice.isNotEmpty()) Label(notice,14,action)
                if(!joined) {
                    if(b.isNotEmpty()) Identity(b,false,snapshot.loading) { send("join",it) }
                } else {
                    PullToRefreshBox(isRefreshing=snapshot.loading && entries.isNotEmpty(),onRefresh={send("read","")},
                        modifier=Modifier.weight(1f).widthIn(max=620.dp).fillMaxWidth()) {
                        LazyColumn(Modifier.fillMaxSize(),state=state,contentPadding=PaddingValues(top=14.dp)) {
                            item(key="header") {
                                LeagueHero(b,b.num("rank"),snapshot.previousRank.takeIf { it>0 })
                                if(b.num("practiceCap")>0) {
                                    Row(Modifier.fillMaxWidth().padding(top=12.dp),horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                                        DailyMeter("Practice",b.num("practiceToday"),b.num("practiceCap"),Modifier.weight(1f))
                                        DailyMeter("Sprint",b.num("sprintToday"),b.num("sprintCap"),Modifier.weight(1f))
                                    }
                                }
                                if(snapshot.pending>0) Label("Pending uploads · ${snapshot.pending}. XP is confirmed after sync.",13,action,lines=3)
                                if(b["rewards"]==true && b["prizeReady"]==false)
                                    Label("Prizes need ${b.num("prizePlayers")} players with ${b.num("prizeMinimum")} XP each · ${b.num("qualifiers")} qualified",13,q.onSurfaceVariant,lines=3)
                                Row(Modifier.fillMaxWidth().padding(vertical=3.dp),verticalAlignment=Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Label("Standings",20,q.onSurface)
                                        Label("Tap a player to report or block",12,q.onSurfaceVariant)
                                        if(b.num("simulated")>0) {
                                            Label("Includes simulated players",12,q.onSurfaceVariant)
                                            if(b.num("rank")>0) Label("Overall #${mine+1} · ${b.num("humanCount")} scoring player${if(b.num("humanCount")==1) "" else "s"}",12,action)
                                        }
                                    }
                                    Label(if(age<60000) "Just now" else "${age/60000}m ago",12,q.onSurfaceVariant)
                                    IconButton(onClick={send("read","")},enabled=!snapshot.loading) {
                                        Icon(Icons.Rounded.Refresh,"Refresh standings",Modifier.size(18.dp),tint=q.onSurfaceVariant)
                                    }
                                }
                            }
                            itemsIndexed(entries,key={_,r->r.str("key")}) { i,row ->
                                val top=if(i==0) 24.dp else 0.dp
                                val bottom=if(i==entries.lastIndex) 24.dp else 0.dp
                                Column(Modifier.animateItem().background(q.surface,RoundedCornerShape(top,top,bottom,bottom))) {
                                    val rank=row.num("eligibleRank")
                                    if(b.num("tier")>0 && b.num("drop")>0 && i==dropStart)
                                        Boundary("Drop zone",q.error)
                                    PlayerRow(row,i+1,snapshot.previous[row.str("key")],
                                        when {
                                            i==mine -> Modifier.clickable(onClickLabel="Change nickname") { modal="name" }
                                            row["simulated"]==true -> Modifier
                                            else -> Modifier.clickable(onClickLabel="Player safety") { safetyKey=row.str("key") }
                                        })
                                    if(b.num("tier")<6 && rank>0 && rank==b.num("promote"))
                                        Boundary("Top quarter",p.successDeep)
                                    else if(i!=mine && i+1!=mine && i!=entries.lastIndex)
                                        HorizontalDivider(Modifier.padding(start=76.dp,end=16.dp),color=q.onSurfaceVariant.copy(.11f))
                                }
                            }
                            item(key="options") {
                                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
                                    TextButton(onClick={modal="name"}) { Label("Change nickname",14,q.onSurfaceVariant) }
                                    TextButton(onClick={modal="leave"}) { Label("Leave league",14,q.error) }
                                }
                            }
                        }
                    }
                    Column(Modifier.fillMaxWidth().padding(top=12.dp,bottom=16.dp)) {
                        AnimatedVisibility(sticky && mine>=0) {
                            entries.getOrNull(mine)?.let { row ->
                                PlayerRow(row,mine+1,snapshot.previous[row.str("key")],
                                    Modifier.clickable { scope.launch { state.animateScrollToItem(mine+1) } })
                            }
                        }
                        ChunkyButton("Play sprint  ·  60s",sprint,Modifier.fillMaxWidth().padding(top=4.dp),
                            leadingIcon=Icons.Rounded.Bolt,enabled=!ended && !snapshot.loading && snapshot.error.isBlank())
                    }
                }
            }
        }
    }
    if(safetyKey.isNotEmpty()) {
        val peer=entries.firstOrNull { it.str("key")==safetyKey && it["mine"]!=true && it["simulated"]!=true }
        if(peer!=null) {
            val blocked=peer["blocked"]==true
            fun submitSafety(action:String) {
                send(action,safetyKey)
                safetyKey=""
            }
            AlertDialog(onDismissRequest={safetyKey=""},
                title={Text("Player safety")},
                text={Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(if(blocked) "Unblock to show each other’s league nicknames again."
                        else "Blocking hides your league nicknames from each other. Scores stay visible. Report an abusive player or nickname to send their current league name for review and block them.")
                    if(!blocked) TextButton(enabled=!snapshot.loading,onClick={submitSafety("report")}) {
                        Text("Report and block")
                    }
                }},
                confirmButton={TextButton(enabled=!snapshot.loading,onClick={submitSafety(if(blocked) "unblock" else "block")}) {
                    Text(if(blocked) "Unblock" else "Block")
                }},
                dismissButton={TextButton(onClick={safetyKey=""}) { Text("Cancel") }})
        }
    }
    if(modal.isNotEmpty()) {
        ModalBottomSheet(onDismissRequest={modal=""},containerColor=slate,contentColor=Color.White) {
            if(modal=="name") Identity(b,true,snapshot.loading,snapshot.error) {
                pendingName=it
                send("rename",it)
            }
            else Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(22.dp),
                verticalArrangement=Arrangement.spacedBy(14.dp)) {
                when(modal) {
                    "rules" -> Rules(b)
                    "history" -> Cabinet(b)
                    "leave" -> {
                        Label("Leave this week?",24)
                        Label("You’ll lose this week’s score and prize eligibility. Your badges stay. You can rejoin next Monday at 00:00 UTC.",16,haze,lines=6)
                        Button(onClick={send("leave","");modal=""},colors=ButtonDefaults.buttonColors(containerColor=pink)) { Label("Leave league",16,ink) }
                    }
                }
                TextButton(onClick={modal=""}) { Label(if(modal=="leave") "Stay in league" else "Done",16,lime) }
            }
        }
    }
}

@Composable private fun DailyMeter(name:String,earned:Int,cap:Int,modifier:Modifier) {
    val colors=MaterialTheme.colorScheme
    Column(modifier,verticalArrangement=Arrangement.spacedBy(4.dp)) {
        Label("$name · $earned XP",14,colors.onSurface)
        LinearProgressIndicator(progress={ (earned.toFloat()/cap.coerceAtLeast(1)).coerceIn(0f,1f) },
            modifier=Modifier.fillMaxWidth(),color=LocalNumSparkPalette.current.emeraldDeep)
        Label("${(cap-earned).coerceAtLeast(0)} XP left today",12,colors.onSurfaceVariant)
    }
}

@Composable private fun Boundary(text:String,color:Color) {
    Row(Modifier.fillMaxWidth().padding(vertical=10.dp),verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        HorizontalDivider(Modifier.weight(1f),color=color)
        Label(text.uppercase(),12,color)
        HorizontalDivider(Modifier.weight(1f),color=color)
    }
}

private val nicknamePattern=Regex("[A-Za-z0-9][A-Za-z0-9 _-]*")

@Composable private fun Identity(b:Data,edit:Boolean,busy:Boolean,error:String="",submit:(String)->Unit) {
    val current=if(edit) b.str("nickname").ifEmpty { b.me().str("name") } else ""
    var input by rememberSaveable(current) { mutableStateOf(current) }
    val name=input.trim().replace(Regex(" +")," ")
    val count=name.length
    val problem=when {
        input.isEmpty() -> null
        count !in 2..18 -> "Use 2–18 characters."
        !nicknamePattern.matches(name) || !name.any { it.isLetter() } -> "Start with an English letter or number. Include at least one English letter."
        name.count { it.isDigit() }>6 -> "Use up to 6 digits. Keep contact details private."
        else -> null
    }
    val canSave=!busy && name.isNotEmpty() && problem==null && name!=current
    Column(Modifier.widthIn(max=540.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(18.dp),
        verticalArrangement=Arrangement.spacedBy(14.dp),horizontalAlignment=Alignment.CenterHorizontally) {
        if(!edit) Crest(b.num("tier"),92.dp,celebrate=true)
        Label(if(edit) "Change nickname" else "Join Potato League",26)
        if(b["locked"]==true) {
            Label("You left this week’s league. Come back Monday at 00:00 UTC.",16,haze,lines=4)
            return@Column
        }
        Label("Your group sees your nickname, mascot and weekly XP. By saving, you agree to avoid abuse, impersonation and personal details.",15,haze,lines=4)
        OutlinedTextField(input,{input=it.take(80)},singleLine=true,enabled=!busy,
            modifier=Modifier.fillMaxWidth(),isError=problem!=null,
            label={Text("Nickname")},placeholder={Text("e.g. Orbit_42",color=haze)},
            supportingText={Label(problem ?: "English letters, numbers, spaces, _ or -  ·  $count/18",13,if(problem==null) haze else pink,lines=3)},
            colors=OutlinedTextFieldDefaults.colors(focusedTextColor=Color.White,unfocusedTextColor=Color.White,
                focusedBorderColor=lime,focusedLabelColor=lime,unfocusedLabelColor=haze,cursorColor=lime))
        if(error.isNotBlank()) Label(error,14,pink,lines=4)
        if(!edit) Label("Only new practice counts. Membership renews weekly until you leave. Sync before Monday at 00:00 UTC.",14,haze,lines=3)
        Button(onClick={submit(name)},enabled=canSave,
            colors=ButtonDefaults.buttonColors(containerColor=lime,disabledContainerColor=haze.copy(.23f)),
            modifier=Modifier.fillMaxWidth().heightIn(min=52.dp)) {
            Label(if(busy) "Saving…" else if(edit) "Save nickname" else "Join league",17,
                if(canSave) ink else haze)
        }
    }
}

@Composable private fun Rules(b:Data) {
    Label("How to climb",26)
    val notes=listOf(
        "Practice" to "Earn 4 XP per correct answer in eligible sessions, up to 300 per session. Lessons and mistake reviews also count. Practice is capped at 2,000 XP per UTC day.",
        "Bonus sprint" to "60 seconds. Get 7 XP per correct answer, 2 per step of your best streak, and 25 for 90% accuracy on 8+ answers. Up to 1,000 XP per UTC day, based on when the sprint starts. Your best pace still counts for ties after the cap. Pausing ends ranking.",
        "Weekly finish" to "Sync before Monday 00:00 UTC. Weekly XP resets, badges stay. Ties use best sprint pace, then whoever synced that score first.",
        "Promotion" to "Reach your XP target to move up. With 10 or more scoring players, the top quarter also climbs. Bronze is the floor. Royal Potato is the highest tier."
    )
    for((title,copy) in notes) { Label(title,17,lime);Label(copy,15,haze,lines=8) }
    if(b.num("simulated")>0) Label("Simulated players do not affect promotion, demotion or prizes.",15,haze,lines=3)
    if(b.num("tier")>0 && b.num("drop")>0) Label("The bottom ${b.num("drop")} scoring players move down unless they reach the target.",15,pink)
    if(b["rewards"]==true) {
        Label("Podium rewards",18,metals[2])
        if(b.num("prizePlayers")>0) Label("At least ${b.num("prizePlayers")} players must each score ${b.num("prizeMinimum")} XP. Only qualifying players can win.",15,haze,lines=4)
        Label("1st   300 coins + 15 gems\n2nd  200 coins + 10 gems\n3rd   100 coins + 5 gems",16,lines=3)
    }
}

@Composable private fun Cabinet(b:Data) {
    Label("Trophy cabinet",26)
    val rank=b.num("rank")
    if(rank>0) {
        Label("Eligible rank #$rank  ·  ${b.me().num("xp")} XP",17,lime)
        if(b.num("simulated")>0) Label("Only scoring players count for promotion and rewards.",15,haze)
        if(b["rewards"]==true && b["prizeReady"]!=false && rank in 1..3)
            Label("Hold this rank for ${(4-rank)*100} coins and ${(4-rank)*5} gems.",15,metals[2])
    }
    Label("Highest league · ${tiers[b.num("highest")]}",17,metals[b.num("highest")])
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        tiers.indices.forEach { Crest(it,54.dp,it<=b.num("highest")) }
    }
    val last=b.rows("history").firstOrNull()
    if(last!=null && last.num("week")==b.num("week")-1 && last.num("rank") in 1..3) {
        val title=listOf("Champion","Pace setter","Rising star")[last.num("rank")-1]
        Label("$title · Podium frame equipped this week",15,metals[2])
    }
    if(b.num("streak")>0) Label("Royal Potato · ${b.num("streak")} weeks running",16,lime)
    val history=b.rows("history")
    val best=history.maxOfOrNull { it.num("xp") } ?: 0
    val prior=history.firstOrNull { it.num("week")==b.num("week")-1 }
    if(best>0) Label("Best of last 12 finishes · $best XP",15,lime)
    if(prior!=null) {
        val difference=b.me().num("xp")-prior.num("xp")
        Label("${if(difference>0) "+" else ""}$difference XP vs last week",15,haze)
    }
    if(history.isEmpty()) Label("Finish a week to see your results here.",15,haze)
    for(result in history) {
        val tier=result.num("tier")
        val next=result.num("next")
        val date=java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).apply {
            timeZone=java.util.TimeZone.getTimeZone("UTC")
        }.format(java.util.Date((result.num("week")*7L-3)*86400000L))
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)) {
            Crest(tier,52.dp)
            Column {
                Label("Week of $date  ·  #${result.num("rank")}",16)
                Label("${tiers[tier]}  ·  ${result.num("xp")} XP",14,haze)
                if(next!=tier) Label(if(next>tier) "Promoted to ${tiers[next]}" else "Moved to ${tiers[next]}",14,lime)
                if(result.num("coins")>0) Label("+${result.num("coins")} coins · +${result.num("gems")} gems",14,metals[2])
            }
        }
    }
}

@Composable internal fun CheckAvailability(check:suspend ()->String) {
    val scope=rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().padding(bottom=10.dp)) {
        OutlinedButton(onClick={
            busy=true
            scope.launch { try { message=check() } finally { busy=false } }
        },enabled=!busy) {
            Icon(Icons.Rounded.Refresh,null)
            Text(if(busy) " Checking…" else " Check availability")
        }
        if(message.isNotEmpty()) Text(message)
    }
}

@Composable internal fun LeagueResult(client:LeagueClient,open:()->Unit) {
    val gain by client.gain.collectAsState()
    val snapshot by client.snapshot.collectAsState()
    if(snapshot.board["joined"]!=true) return
    val pending by client.pendingEvents.collectAsState(initial=0)
    var change by remember(gain) { mutableStateOf(gain) }
    LaunchedEffect(gain) {
        gain?.let { delay((it.at+30000-SystemClock.elapsedRealtime()).coerceAtLeast(0)) }
        change=null
    }
    Surface(onClick=open,modifier=Modifier.fillMaxWidth(),color=ink,shape=RoundedCornerShape(20.dp)) {
        Row(Modifier.padding(14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
            Crest(snapshot.board.num("tier"),48.dp,celebrate=change!=null)
            Column(Modifier.weight(1f)) {
                Label("Potato League",18)
                AnimatedContent(change,label="League activity") { g ->
                    Label(when {
                        pending>0 -> "Practice pending sync · XP not yet confirmed"
                        g==null -> "Eligible XP appears after sync"
                        g.points==0 -> "No additional league XP this sync"
                        g.after>0 && g.before>g.after -> "Last sync · +${g.points} XP   #${g.before} → #${g.after}"
                        else -> "Last sync · +${g.points} XP"
                    },14,lime)
                }
            }
            Icon(Icons.Rounded.ChevronRight,"View league",tint=lime)
        }
    }
}

@Composable private fun WeekRecap(last:Data,close:()->Unit) {
    val tier=last.num("tier")
    val next=last.num("next")
    val win=next>tier || last.num("rank") in 1..3
    val light=metals[next]
    androidx.compose.ui.window.Dialog(onDismissRequest=close,
        properties=androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth=false)) {
        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.radialGradient(
            listOf(androidx.compose.ui.graphics.lerp(ink,light,.24f),ink))),contentAlignment=Alignment.Center) {
            val shower=remember { Animatable(0f) }
            LaunchedEffect(Unit) { shower.animateTo(1f,tween(2200,easing=LinearEasing)) }
            if(win) Canvas(Modifier.fillMaxSize()) {
                repeat(56) { i ->
                    val t=shower.value
                    val x=size.width*((i*37)%101)/101f
                    val y=size.height*(t*1.6f-((i*29)%40)/100f)
                    drawCircle(metals[i%metals.size].copy(alpha=1-t), (2+i%3).dp.toPx(),androidx.compose.ui.geometry.Offset(x,y))
                }
            }
            Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
                horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(14.dp)) {
                Label("WEEKLY RESULTS",14,light)
                Crest(next,164.dp,celebrate=true)
                Label(when {
                    next>tier -> "You made it to ${tiers[next]}!"
                    next<tier -> "A fresh start in ${tiers[next]}"
                    last.num("rank")==1 -> "You won your group!"
                    else -> "Holding ${tiers[next]}"
                },26)
                Label("#${last.num("rank")}  ·  ${last.num("xp")} XP  ·  ${tiers[tier]}",17,haze)
                if(last.num("coins")>0) Label("+${last.num("coins")} coins  ·  +${last.num("gems")} gems",18,metals[2])
                if(next>tier) Label("League badge unlocked",16,lime)
                Button(onClick=close,colors=ButtonDefaults.buttonColors(containerColor=lime)) { Label("See this week",17,ink) }
            }
        }
    }
}
