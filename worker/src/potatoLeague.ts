import { readLimits, limitsPath } from "./playerLimits";
import { leagueSafety } from "./playerSafety";
import { ApiError } from "./googleAuth";
import { serverUtcWeekNumber, type IncomingCurrencyEvent } from "./catalog";
import { SERVER_TIMESTAMP, type DocData, type FirestoreRestClient, type FirestoreTx } from "./firestoreRest";
import { settleHolds } from "./walletHolds";
import type { Env } from "./index";

const practiceCap=2000, sprintCap=1000, prizeMinimum=100, prizePlayers=3;
const day = 86400000;
export const start = (week:number) => (week*7-3)*day;
const tiers = ["Bronze","Silver","Gold","Emerald","Sapphire","Diamond","Royal Potato"];
const targets = [350,550,800,1100,1500,2000,2500];
const faces = ["mascot_pip","mascot_mochi","mascot_kibo","mascot_astro","mascot_bloop"];
const names = ("Aarav Ananya Meera Kabir Kavya Ishaan Nila Rohan Aditi Arjun Zoya Aditya Mira Jai Akhil Dev Tara Priya " +
  "Riya Vihaan Isha Kiran Noor Veda Gauri Arnav Amrita Ravi Sanya Parth Roshni Arya Farah Shaan Asha Navya " +
  "Sahil Maya Daksh Neha Raviya Manu Sana Karthik Deepa Vijay Nisha Dhruv Simran Rohit Harini Akash Diya Veer " +
  "Tanvi Surya Ajay Malini Kunal Ishan Kiara Krish Rishi Leela Nikhil Zara Aarohi Siddharth Alia Rani Aman " +
  "Pooja Raghav Anjali Naina Milan Ira Ved Aruna Preeti Ramesh Reva Chitra Rajesh Varun Sid Gita Sanjay").split(" ");
const adjectives = ["Mango","Cosmic","Turbo","Chai","Happy","Lucky","Sunny","Spicy","Royal","Rocket","Masala","Idli"];
const nouns = ["Potato","Aloo","Genius","Wizard","Dynamo","Champion","Panda","Star","Tiger","Chutney"];
const choices = [...new Set([...names,...adjectives.flatMap(a=>nouns.map(n=>a+" "+n))])];

export function controls(env:Partial<Env>) {
  const size = Number(env.LEAGUE_GROUP_SIZE);
  return { ...(env.PLAYER_LIMITS_V1==="true"?{playerLimits:true}:{}),...(env.LEAGUE_SCHEDULE_V1==="true"?{scheduled:true}:{}),size:Number.isInteger(size) && size>=10 && size<=30 ? size:20,
    simulated:env.LEAGUE_SIMULATED_PLAYERS==="true", demotion:env.LEAGUE_DEMOTION==="true",
    rewards:env.LEAGUE_REWARDS==="true" };
}
type Options = ReturnType<typeof controls>;

const seasonPath=(week:number)=>"league_schedule/"+week;
export async function groupSettings(tx:FirestoreTx,opts:Options,week:number){
  if(!opts.scheduled)return opts;
  const config=(await tx.get(seasonPath(week))).data();
  if(!config||config.cancelled===true)return opts;
  if(config.week!==week||!Number.isSafeInteger(config.size)||Number(config.size)<10||Number(config.size)>30||
    typeof config.rewards!=="boolean"||typeof config.demotion!=="boolean")throw Error("Invalid League configuration");
  return {...opts,size:Number(config.size),rewards:opts.rewards&&config.rewards,demotion:opts.demotion&&config.demotion};
}

export async function seasonAction(tx:FirestoreTx,b:any){
  const now=Date.now(),week=serverUtcWeekNumber(now),upcoming=week+1;
  const [signal,config,...markers]=await tx.getAll("admin_health/league",seasonPath(upcoming),
    ...["Bronze","Silver","Gold"].map(d=>"league_settlements/w_"+(week-1)+"_"+d));
  const health=signal.data(),record=config.data();
  const age=now-Number(health?.at),ready=age>=0&&age<900000&&health?.enabled===true;
  const defaults={size:Number(health?.size)||20,rewards:health?.rewards===true&&!health?.trial,
    demotion:health?.demotion===true&&!health?.trial};
  const version=Number(record?.revision??0);
  if(!Number.isSafeInteger(version)||version<0)throw Error("Conflict");
  if(b?.action==="read"){
    if(b.after!==undefined&&b.after!==""&&(typeof b.after!=="string"||!/^[a-f0-9-]{36}$/.test(b.after)))throw Error("Conflict");
    const groups=await tx.query("potato_groups",[],11,[],b.after||undefined);
    return {week,upcoming,boundary:start(upcoming),checkedAt:now,ready,defaults,version,trial:health?.trial===true,
      plan:record&&!record.cancelled?{size:record.size,rewards:record.rewards,demotion:record.demotion}:null,
      settled:markers.map(doc=>doc.exists),next:groups.length>10?groups[9].id:null,
      groups:groups.slice(0,10).map(doc=>{
        const g=doc.data() as Group;
        const active=g.rows.filter(r=>r.xp>0).sort(order);
        return {week:g.week,tier:tiers[g.tier],due:g.due,size:g.size,seats:g.rows.length,active:active.length,
          prizeThresholdMet:prizes(active),rewards:g.rewards,demotion:g.demotion,
          scores:active.map(r=>({xp:Number(r.xp),best:Number(r.best)}))};
      })};
  }
  if(!ready||b.week!==upcoming||b.version!==version||!["schedule","cancel"].includes(b.action)||
     typeof b.operation!=="string"||!/^[a-f0-9-]{36}$/.test(b.operation))throw Error("Conflict");
  const cancelled=b.action==="cancel";
  if(cancelled&&(!record||record.cancelled))throw Error("Conflict");
  if(!cancelled&&(!Number.isSafeInteger(b.size)||b.size<10||b.size>30||typeof b.rewards!=="boolean"||
    typeof b.demotion!=="boolean"||(b.rewards&&!defaults.rewards)||(b.demotion&&!defaults.demotion)))throw Error("Conflict");
  const next={week:upcoming,revision:version+1,at:now,cancelled,
    ...(cancelled?defaults:{size:b.size,rewards:b.rewards,demotion:b.demotion})};
  tx.set(seasonPath(upcoming),next);
  tx.create("admin_season_log/"+b.operation,{at:now,before:record??null,after:next});
  return {ok:true};
}

// During developer testing, Play keeps its own board. Submissions always
// follow the server-stored ticket, never a client-selected destination.
export function trialOptions(env:Partial<Env>,route:string,version?:unknown): Options|undefined {
  if(env.POTATO_LEAGUE_ENABLED==="true") return controls(env);
  if(env.POTATO_LEAGUE_ENABLED!=="trial") return undefined;
  if(route==="readStandings" || (route==="startLeaderboardChallenge" && version===1)) return undefined;
  return {...controls(env),rewards:false,demotion:false};
}
type Row = { reached?:number; sprintDay?:number; sprintXp?:number; uid:string; key:string; name:string; face:string; xp:number; best:number; podium:number; champion:boolean };
type Group = { sequence?:number; week:number; tier:number; size:number; seed:number; rows:Row[]; due:number; demotion:boolean; rewards:boolean };
type Receipt = {week:number; tier:number; next:number; rank:number; xp:number; coins:number; gems:number};
type TicketWindow = { ticket:string; login:number; until:number };
type Member = { login?:number; installation?:string; prior?:TicketWindow[]; joined:number; ticket:string; name:string; tier:number; highest:number; streak:number;
  group:string; week:number; history:Receipt[]; day:number; earned:number; daily?:Record<string,number>; pendingWeek:number; pending:number; pendingAt?:number };
const profile = (uid:string)=>"users/"+uid+"/potato_league/member";
const groupPath = (id:string)=>"potato_groups/"+id;
const face = (u:DocData)=>faces.includes(String(u.equippedMascotId)) ? String(u.equippedMascotId) : faces[0];
function fail(message:string):never { throw new ApiError("failed-precondition",message); }
function member(data?:DocData):Member {
  return structuredClone(data as Member ?? {joined:0,ticket:"",name:"",tier:0,highest:0,streak:0,
    group:"",week:-1,history:[],day:-1,earned:0,pendingWeek:-1,pending:0});
}
const order = (a:Row,b:Row)=>b.xp-a.xp || b.best-a.best || (a.reached??0)-(b.reached??0);
// Firestore retries conflicting writes, so the group sequence is also the
// order in which tied scores were accepted. Legacy rows retain seat order.
function score(g:Group,row:Row,points:number) {
  if(points<=0) return;
  row.xp+=points;
  row.reached=g.sequence=(g.sequence??0)+1;
}
function prizes(rows:Row[]) {
  return rows.filter(r=>r.xp>=prizeMinimum).length>=prizePlayers;
}
function competitionRank(g:Group,row:Row) {
  return g.rows.filter(r=>r.xp>0).sort(order).findIndex(r=>r.uid===row.uid)+1;
}

// Keep the original suggestions for 1.1.16, whose picker requires them.
export function nickname(input:unknown):string {
  const name=typeof input==="string" ? input.trim().replace(/ +/g," ") : "";
  if(!/^[A-Za-z0-9][A-Za-z0-9 _-]{1,17}$/.test(name) || !/[A-Za-z]/.test(name) ||
     (name.match(/[0-9]/g)?.length??0)>6)
    fail("Use 2–18 characters with an English letter. Spaces, numbers, _ and - are allowed.");
  const key=name.toLowerCase().replace(/[ _\d-]/g,"");
  if(/^(admin|moderator|support|potatomath|potatoleague|official|system|staff|developer|team)(admin|official|support|team|staff)?$/.test(key))
    fail("That nickname is reserved. Try another.");
  return name;
}

// Per-slot streams keep opponents stable when a human takes a spare seat.
// Activity is calculated from the weekly clock, never from a player's XP.
export function practiceRows(g:Group, now:number):Row[] {
  const elapsed=Math.min(7*day,now-start(g.week));
  let seed=g.seed;
  const roll=(n:number)=>{seed=(Math.imul(seed,1664525)+1013904223)>>>0;return Math.floor(seed*n/4294967296);};
  const pool=names.slice();
  return Array.from({length:Math.max(0,g.size-g.rows.length)},(_,i)=>{
    const base=pool.splice(roll(pool.length),1)[0], mascot=faces[roll(faces.length)];
    // Advance the original schedule stream to preserve existing base names and faces.
    for(let k=0;k<24;k++) roll(1);
    let state=(seed ^ Math.imul(i+1,0x9e3779b1))>>>0;
    const pick=(n:number)=>{state=(Math.imul(state,1664525)+1013904223)>>>0;return Math.floor(state*n/4294967296);};
    const digits=String(pick(100)).padStart(2,"0"), initial=String.fromCharCode(65+pick(26));
    const lower=base.toLowerCase();
    const name=[lower+digits,base+"_"+digits,base+" "+initial,lower+"_"+initial.toLowerCase(),
      base+pick(1000),base,lower+digits,base+initial][(i+g.seed)%8];
    const pace=20+pick(55), habit=36+pick(58);
    let xp=0;
    for(let d=0;d<7;d++) {
      const early=d===0 && i<3;
      const active=pick(100)<habit || early;
      const first=early ? (i===0 ? 0 : i*7+pick(6)) : pick(1250);
      const sessions=1+pick(3);
      for(let j=0;j<sessions;j++) {
        const minute=first+j*(12+pick(75));
        const gain=4*(3+pick(pace>>2));
        if(active && elapsed>=(d*1440+minute)*60000) xp+=Math.ceil(gain*targets[g.tier]/350);
      }
    }
    return {uid:"",key:"pace-"+i,name,face:mascot,xp,best:0,podium:0,champion:false};
  });
}

export function outcome(g:Group, r:Row, humans:Row[]) {
  const rank=humans.findIndex(x=>x.uid===r.uid)+1;
  const small=humans.length<10;
  const up=rank>0 && (r.xp>=targets[g.tier] || (!small && rank<=Math.ceil(humans.length*.25)));
  const down=!up && !small && g.demotion && rank>humans.length-Math.floor(humans.length/6);
  return {rank,next:Math.max(0,Math.min(6,g.tier+(up?1:down?-1:0))),target:targets[g.tier],
    promote:small || g.tier===tiers.length-1?0:Math.ceil(humans.length*.25),drop:!small&&g.tier>0&&g.demotion?Math.floor(humans.length/6):0};
}
function view(g:Group,uid:string,opts:Options,now:number) {
  const me=g.rows.find(r=>r.uid===uid)!;
  const humans=g.rows.filter(r=>r.xp>0).sort(order);
  const extra=opts.simulated?practiceRows(g,now):[];
  const rows=[...g.rows,...extra].sort(order);
  const seen=new Set<string>();
  const labels=new Map<string,string>();
  for(const r of [...g.rows,...extra]) {
    let name=r.name, n=1;
    while(seen.has(name.toLowerCase())) name=r.name+" "+(++n);
    seen.add(name.toLowerCase()); labels.set(r.key,name);
  }
  return {...outcome({...g,demotion:g.demotion && opts.demotion},me,humans),week:g.week,tier:g.tier,ends:start(g.week+1),now,
    prizePlayers,prizeMinimum,qualifiers:humans.filter(r=>r.xp>=prizeMinimum).length,
    prizeReady:prizes(humans) && me.xp>=prizeMinimum,
    rewards:g.rewards && opts.rewards, simulated:extra.length, humanCount:humans.length,
    entries:rows.map(({uid:owner,reached,sprintDay,sprintXp,...row})=>({...row,simulated:!owner,name:labels.get(row.key),mine:owner===uid,eligibleRank:humans.findIndex(h=>h.key===row.key)+1}))};
}

// Only accepted, unique wallet events can reach this function. Never use profile XP.
export function activityPoints(ev:IncomingCurrencyEvent,m:Member,now:number,login:number) {
  const meta=ev.metadata, at=ev.createdAtMillis;
  if (!m.ticket || meta.leagueTicket!==m.ticket || !login || ev.direction!=="EARN" ||
    at<Math.max(m.joined,login,start(serverUtcWeekNumber(now))) || at>now+60000 ||
    serverUtcWeekNumber(at)!==serverUtcWeekNumber(now)) return 0;
  if(ev.sourceType==="SESSION") {
    const right=Number(meta.correctCount), elapsed=Number(meta.elapsedSeconds), stamp=Number(meta.sessionTimestamp);
    if(!Number.isSafeInteger(stamp) || Math.abs(stamp-at)>10000 || stamp<m.joined ||
      !Number.isSafeInteger(right) || !Number.isSafeInteger(elapsed) || elapsed<5 || right<1 ||
      right>elapsed*4 || stamp-elapsed*1000<Math.max(login,m.joined)-5000 || meta.ranked===true) return 0;
    return Math.min(300,right*4);
  }
  switch(ev.sourceType) {
    case "EXAM_LESSON_FIRST":return 25;
    case "EXAM_LESSON_REPLAY":return 10;
    case "MISTAKE_MASTERY":return 15;
    case "TRAINING_BONUS":return Math.min(30,Math.max(0,Math.floor(Number(meta.solvedCount)||0)*2));
    default:return 0;
  }
}

// A settlement may seat several members in the same new group. Firestore reads
// see the pre-transaction snapshot, so share staged seats within this attempt.
type PlacementBatch = { pools:Map<string,string>; groups:Map<string,Group> };
async function place(tx:FirestoreTx,m:Member,uid:string,user:DocData,opts:Options,week:number,batch?:PlacementBatch) {
  let g:Group;
  if(m.group && m.week===week) {
    g=structuredClone((await tx.get(groupPath(m.group))).data() as Group);
    if(!g || !g.rows.some(r=>r.uid===uid)) fail("This group is unavailable. Please refresh.");
  } else {
    const pointer="potato_pools/"+week+"_"+m.tier;
    const open=batch?.pools.get(pointer) ?? ((await tx.get(pointer)).data()?.id as string|undefined);
    const saved=open ? batch?.groups.get(open) ?? ((await tx.get(groupPath(open))).data() as Group) : undefined;
    if(open && saved && saved.rows.length<saved.size) {
      g=structuredClone(saved);
      m.group=open;
    } else {
      m.group=crypto.randomUUID();
      const policy=await groupSettings(tx,opts,week);
      g={week,tier:m.tier,size:policy.size,seed:crypto.getRandomValues(new Uint32Array(1))[0],
        rows:[],due:start(week+1)+120000,demotion:policy.demotion,rewards:policy.rewards};
      if(!batch) tx.set(pointer,{id:m.group,expires:start(week+1)+day});
    }
    batch?.pools.set(pointer,m.group);
    batch?.groups.set(m.group,g);
    m.week=week;
    const last=m.history[0];
    g.rows.push({uid,key:crypto.randomUUID(),name:m.name,face:face(user),xp:0,best:0,
      podium:last?.week===week-1 && last.rank<=3 ? last.rank:0,
      champion:last?.week===week-1 && last.rank===1});
  }
  const row=g.rows.find(r=>r.uid===uid)!;
  const changed=row.face!==face(user);
  row.face=face(user);
  row.name=m.name;
  if(m.pendingWeek===week) score(g,row,m.pending);
  m.pending=0;
  delete m.pendingAt;
  return {g,row,changed};
}

export async function creditPractice(tx:FirestoreTx,uid:string,user:DocData,events:IncomingCurrencyEvent[],opts:Options) {
  if(!events.some(e=>e.metadata.leagueTicket)) return null;
  const [p,s,restrictions]=await tx.getAll(profile(uid),"device_sessions/"+uid,...(opts.playerLimits?[limitsPath(uid)]:[]));
  if(readLimits(restrictions?.data()).ranked>Date.now())return null;
  const m=member(p.data()),now=Date.now(),week=serverUtcWeekNumber(now);
  if(!m.joined || (m.installation && s.data()?.deviceHash!==m.installation)) return null;
  // Enforce the cap on the UTC day played, even for delayed, out-of-order
  // uploads. Carry the previous one-day counter forward on migration.
  const today=Math.floor(now/day);
  const login=Number(s.data()?.authTime)*1000;
  const daily:Record<string,number>=m.daily ?? {[m.day]:m.earned};
  for(const key of Object.keys(daily)) {
    if(serverUtcWeekNumber(Number(key)*day)!==week) delete daily[key];
  }
  let points=0;
  for(const event of events) {
    // An earlier sign-in is valid only for its issued ticket, installation
    // and pre-reauth interval. Never stamp a guest event during upload.
    const same=!!login && !!m.installation && s.data()?.deviceHash===m.installation;
    const previous=same && (m.login??0)<login && event.metadata.leagueTicket===m.ticket
      ? {ticket:m.ticket,login:m.login!,until:login}
      : same ? m.prior?.find(w=>w.ticket===event.metadata.leagueTicket) : undefined;
    const amount=previous
      ? event.createdAtMillis<previous.until ? activityPoints(event,{...m,ticket:previous.ticket},now,previous.login) : 0
      : activityPoints(event,m,now,login);
    if(!Number.isSafeInteger(amount) || amount<=0) continue;
    const played=Math.floor(event.createdAtMillis/day);
    const prior=daily[played]??0;
    const credited=Math.max(0,Math.min(practiceCap-prior,amount));
    daily[played]=prior+credited;
    points+=credited;
  }
  if(!points) return null;
  m.daily=daily;
  m.day=today;
  m.earned=daily[today]??0;
  // Previous group awaiting settlement. Carry only this week's fresh credit.
  if(m.group && m.week!==week) {
    m.pending=(m.pendingWeek===week?m.pending:0)+points;
    m.pendingWeek=week;
    m.pendingAt=now;
    tx.set(profile(uid),m);
    return {points,week};
  }
  const {g,row}=await place(tx,m,uid,user,opts,week);
  const before=competitionRank(g,row);
  score(g,row,points);
  tx.set(profile(uid),m);
  tx.set(groupPath(m.group),g);
  return {points,week,before,after:competitionRank(g,row)};
}

export async function eraseLeague(tx:FirestoreTx,uid:string) {
  const m=member((await tx.get(profile(uid))).data());
  if(m.group) {
    const path=groupPath(m.group),g=m.group?(await tx.get(path)).data() as Group|undefined:undefined;
    if(g) tx.set(path,{...g,rows:g.rows.filter(r=>r.uid!==uid)});
  }
  if(m.name) tx.delete(profile(uid));
}

export async function leagueBoard(db:FirestoreRestClient,uid:string,data:DocData,opts:Options) {
  const action=data.action;
  if(!["read","join","leave","rename","report","block","unblock"].includes(String(action)) || typeof action!=="string") fail("Invalid action.");
  const chosen=action==="join" || action==="rename" ? nickname(data.name) : "";
  const now=Date.now(), week=serverUtcWeekNumber(now);
  const prior=member((await db.getDoc(profile(uid))).data());
  if(prior.group && prior.week<week) await settleGroup(db,prior.group,now,opts);
  return db.runTransaction(async tx=>{
    const [p,u,s]=await tx.getAll(profile(uid),"users/"+uid,"device_sessions/"+uid);
    const m=member(p.data()),user=u.data();
    if(!user || user.deletingAccount || !s.exists) fail("Sync your account before joining.");
    if(m.group && m.week!==week) fail("Weekly results are being calculated. Try again in two minutes.");
    if (["report","block","unblock"].includes(action) &&
        (!m.joined || !m.group || data.ticket!==m.ticket)) fail("Refresh your membership first.");
    if(action==="leave" && m.joined) {
      if(data.ticket!==m.ticket) fail("Refresh your membership first.");
      const path=groupPath(m.group),g=m.group?(await tx.get(path)).data() as Group|undefined:undefined;
      if(g) tx.set(path,{...g,rows:g.rows.filter(r=>r.uid!==uid)});
      m.group="";m.joined=0;m.week=week;m.ticket="";m.pending=0;m.prior=[];m.login=0;m.installation="";
      tx.set(profile(uid),m);
    }
    if(action==="join" && !m.joined) {
      if(m.week===week) fail("You can rejoin when the next week begins.");
      m.joined=now;m.ticket=crypto.randomUUID();m.name=chosen;
    }
    if(!m.joined) return {joined:false,choices,locked:m.week===week,ends:start(week+1),tier:m.tier,now};
    if(action==="rename") {
      if(data.ticket!==m.ticket) fail("Refresh your membership first.");
      m.name=chosen;
    }
    const login=Number(s.data()?.authTime||0)*1000;
    const installation=String(s.data()?.deviceHash??"");
    const renewed=m.login!==login || m.installation!==installation;
    if(renewed) {
      if(m.login && m.installation && installation===m.installation && m.login<login) {
        m.prior=[{ticket:m.ticket,login:m.login,until:login},...(m.prior??[])]
          .filter(w=>w.until>start(week)).slice(0,8);
      } else m.prior=[];
      if(m.login) m.ticket=crypto.randomUUID();
      m.login=login;
      m.installation=installation;
    }
    const moved=m.week!==week || !m.group;
    const {g,row,changed}=await place(tx,m,uid,user,opts,week);
    if(renewed || moved || action==="rename" || Number(p.data()?.pending)>0) tx.set(profile(uid),m);
    if(moved || action==="rename" || Number(p.data()?.pending)>0 || changed)
      tx.set(groupPath(m.group),g);
    const today=Math.floor(now/day);
    const visible=await leagueSafety(tx,g.rows,uid,action,data.name);
    return {joined:true,practiceCap,sprintCap,practiceToday:m.daily?.[today]??(today===m.day?m.earned:0),
      sprintToday:row.sprintDay===today?row.sprintXp:0,ticket:m.ticket,nickname:m.name,choices,highest:m.highest,
      streak:m.history[0]?.week===week-1?m.streak:0,history:m.history,
      ...view({...g,rows:visible},uid,opts,now)};
  });
}

export async function checkSprint(tx:FirestoreTx,uid:string,week:number) {
  const [membership,session]=await tx.getAll(profile(uid),"device_sessions/"+uid);
  const m=member(membership.data());
  if(m.installation && session.data()?.deviceHash!==m.installation) fail("Refresh your league membership on this device.");
  if(!m.joined || !m.group || m.week!==week) fail("Open Potato League and join before starting.");
  return m;
}
export async function creditSprint(tx:FirestoreTx,uid:string,week:number,ticket:unknown,xp:number,qpm:number,opts:Options,issuedAtMs=Date.now()) {
  const m=await checkSprint(tx,uid,week);
  const path=groupPath(m.group),g=structuredClone((await tx.get(path)).data() as Group);
  const row=g?.rows.find(r=>r.uid===uid);
  if(!row || ticket!==m.ticket) fail("Your league membership changed.");
  const before=competitionRank(g,row);
  // Only one sprint can be active. Its server issuance binds both week and day,
  // even if a submission or retry crosses midnight.
  const today=Math.floor(issuedAtMs/day);
  if(serverUtcWeekNumber(issuedAtMs)!==week || (row.sprintDay??-1)>today) fail("This sprint has expired.");
  const used=row.sprintDay===today ? row.sprintXp??0 : 0;
  const points=Math.max(0,Math.min(xp,sprintCap-used));
  if(points>0) {
    row.sprintDay=today;
    row.sprintXp=used+points;
    score(g,row,points);
  }
  // The cap applies to XP. A verified personal best still decides tied scores.
  const improved=qpm>row.best;
  if(improved) row.best=qpm;
  if(points>0 || improved) tx.set(path,g);
  return {division:tiers[m.tier],weeklyXp:row.xp,bestQpm:row.best,points,week,before,
    after:competitionRank(g,row)};
}

export async function settleGroup(db:FirestoreRestClient,id:string,now:number,opts:Options,scheduled=false) {
  return db.runTransaction(async tx=>{
    const path=groupPath(id),g=(await tx.get(path)).data() as Group|undefined;
    if(!g || now<g.due) return;
    const key="w_"+g.week;
    const docs=await tx.getAll(...g.rows.flatMap(r=>[profile(r.uid),"users/"+r.uid,
      "users/"+r.uid+"/currency_events/league_"+key]));
    const eligible=g.rows.filter((r,i)=>docs[3*i].data()?.group===id && docs[3*i+1].exists &&
      !docs[3*i+1].data()?.deletingAccount && r.xp>0).sort(order);
    const week=serverUtcWeekNumber(now);
    const waiting:{m:Member; uid:string; user:DocData}[]=[];
    g.rows.forEach((r,i)=>{
      const m=member(docs[3*i].data()),user=docs[3*i+1];
      if(m.group!==id || !user.exists || user.data()?.deletingAccount) return;
      const {rank,next}=outcome({...g,demotion:g.demotion && opts.demotion},r,eligible);
      m.group="";
      if(rank) {
        const pay=g.rewards && opts.rewards && prizes(eligible) && r.xp>=prizeMinimum && rank<=3 && !docs[3*i+2].exists;
        const coins=pay?(4-rank)*100:0, gems=pay?(4-rank)*5:0;
        if(pay) payPrize(tx,user,key,tiers[g.tier],rank,coins,gems,now);
        m.history=[{week:g.week,tier:g.tier,next,rank,xp:r.xp,coins,gems},...m.history].slice(0,12);
        m.streak=next===6 ? (m.history[1]?.week===g.week-1?m.streak:0)+1 : 0;
        m.tier=next;
        m.highest=Math.max(next,m.highest);
      }
      if(!rank) m.streak=0;
      if(m.joined && m.pendingWeek===week && m.pending>0) {
        waiting.push({m,uid:r.uid,user:user.data()!});
      } else tx.set(profile(r.uid),m);
    });
    // Credit Monday practice even if nobody opens the board again. A retry
    // rebuilds the batch together with prize receipts and the old group removal.
    const batch:PlacementBatch={pools:new Map(),groups:new Map()};
    // Warm the transaction cache in two reads even if the cohort splits
    // across promotion, retention and relegation pools.
    if(waiting.length) {
      const paths=new Set(waiting.map(({m})=>"potato_pools/"+week+"_"+m.tier));
      const pools=await tx.getAll(...paths);
      const open=pools.flatMap(p=>p.data()?.id ? [groupPath(String(p.data()!.id))] : []);
      if(open.length) await tx.getAll(...open);
    }
    waiting.sort((a,b)=>(a.m.pendingAt??0)-(b.m.pendingAt??0));
    for(const {m,uid,user} of waiting) {
      await place(tx,m,uid,user,opts,week,batch);
      tx.set(profile(uid),m);
    }
    for(const [pointer,id] of batch.pools) tx.set(pointer,{id,expires:start(week+1)+day});
    for(const [id,group] of batch.groups) tx.set(groupPath(id),group);
    // Consuming the group is the settlement marker. No identities remain in the pool.
    tx.delete(path);
  }, {deferContention:scheduled});
}

export async function sweepGroups(db:FirestoreRestClient,opts:Options,now=Date.now()) {
  // Six groups at up to seven calls each (including rollback), two scans
  // and one pool cleanup commit. Scheduled settings can add a read per group,
  // so cap that mode at five groups. Contention retries on the next scheduled pass.
  const due=await db.queryCollection("potato_groups",[{field:"due",op:"LESS_THAN_OR_EQUAL",value:now}],opts.scheduled?5:6);
  let failed=0;
  for(const g of due) {
    try { await settleGroup(db,g.id,now,opts,true); }
    catch { failed++; }
  }
  const stale=await db.queryCollection("potato_pools",[{field:"expires",op:"LESS_THAN_OR_EQUAL",value:now}],30);
  if(stale.length) await db.deleteDocs(stale.map(d=>d.path));
  if(failed) throw new Error("League settlement deferred for "+failed+" group(s).");
}

export function payPrize(tx:FirestoreTx,user:import("./firestoreRest").FirestoreDocSnapshot,weekKey:string,
  division:string,rank:number,coins:number,gems:number,now:number) {
  const eventId = "league_" + weekKey;
  tx.update(user.path,prizeBalance(user.data()!,coins,gems));

  tx.create(`${user.path}/currency_events/${eventId}`, {
    userId: user.id, eventId, direction: "EARN", sourceType: "LEAGUE_PRIZE", sourceId: weekKey,
    division, rank, coinsDelta: coins, gemsDelta: gems, syncStatus: "ACCEPTED",
    epochDay: Math.floor(now / 86400000), createdAtMillis: now, recordedAt: SERVER_TIMESTAMP,
  });
}

export function prizeBalance(profile:DocData,coins:number,gems:number) {
  const baseEarnedCoins = profile.earnedCoins !== undefined
    ? Number(profile.earnedCoins)
    : Math.max(0, Number(profile.sparkCoins ?? 100) - 100 - Number(profile.purchasedCoins ?? 0));
  const baseEarnedGems = profile.earnedGems !== undefined
    ? Number(profile.earnedGems)
    : Math.max(0, Number(profile.sparkGems ?? 0) - Number(profile.purchasedGems ?? 0));
  const earnedCoins = baseEarnedCoins + coins;
  const earnedGems = baseEarnedGems + gems;
  const rawCoins = 100 + earnedCoins + Number(profile.purchasedCoins ?? 0) - Number(profile.spentCoins ?? 0);
  const rawGems = earnedGems + Number(profile.purchasedGems ?? 0) - Number(profile.spentGems ?? 0);
  return {
    ...settleHolds(profile, rawCoins, rawGems),
    earnedCoins, earnedGems,
    sparkCoins: Math.max(0, rawCoins),
    sparkGems: Math.max(0, rawGems),
    updatedAt: SERVER_TIMESTAMP,
  };
}
