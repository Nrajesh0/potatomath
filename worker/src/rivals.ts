import type { DocData, FirestoreRestClient, FirestoreTx } from "./firestoreRest";
import { ApiError, getGoogleAccessToken, parseServiceAccount } from "./googleAuth";
import type { Env } from "./index";

import { awardDuel, rewardProgress } from "./rivalRewards";
import { sha256Hex } from "./catalog";
import { invalid, settings, startMatch, puzzle, submit, summary, review, type Invitation, type Match } from "./rivalGame";
export { puzzle };

// Read v1 only for migration or account erasure.
const path = "private_rivals/room";
type Player = { id: string; index: number; points: number };
type LegacyMatch = {
  id: string; a: Player; b: Player; mode: string; level: string;
  expires: number; start: number; seed: number; left: string;
};
type Room = {
  friends: { from: string; to: string; accepted: boolean }[];
  games: LegacyMatch[];
  alerts: Record<string, { token: string; generation: string }>;
};
function readRoom(doc?: DocData): Room {
  return doc ? JSON.parse(String(doc.state)) : { friends: [], games: [], alerts: {} };
}
function prune(room: Room, keep: (id: string) => boolean) {
  room.friends = room.friends.filter(f => keep(f.from) && keep(f.to));
  room.games = room.games.filter(g => keep(g.a.id) && keep(g.b.id));
  for (const id of Object.keys(room.alerts)) if (!keep(id)) delete room.alerts[id];
}
export async function eraseRival(tx: FirestoreTx, uid: string) {
  const player = "rivals_players/"+uid;
  const [legacy, profile, device] = await tx.getAll(path, player, "rivals_devices/"+uid);
  const pair = profile.data()?.pair;
  if (typeof pair === "string" && /^[a-f0-9]{64}$/.test(pair)) {
    for (const name of pairPaths(pair)) tx.delete(name);
  }
  if (profile.exists) tx.delete(player);
  if (device.exists) tx.delete("rivals_devices/"+uid);
  const doc = legacy.data();
  if (!doc || !String(doc.state).includes(uid)) return;
  const room = readRoom(doc);
  prune(room, id => id !== uid);
  if (JSON.stringify(room) !== doc.state) tx.set(path, { state: JSON.stringify(room) });
}

export function roster(env: Pick<Env, "RIVALS_ACCESS" | "RIVALS_ROSTER">): Map<string,string> {
  const closed = new Map<string,string>();
  if (env.RIVALS_ACCESS !== "private") return closed;
  try {
    const entries = Object.entries(JSON.parse(env.RIVALS_ROSTER || "{}"));
    if (entries.length !== 2 || new Set(entries.map(e => e[1])).size !== entries.length ||
      entries.some(([uid, code]) => !/^[a-zA-Z0-9_-]{10,128}$/.test(uid) ||
        typeof code !== "string" || !/^[1-9][0-9]{5}$/.test(code))) return closed;
    return new Map(entries as [string,string][]);
  } catch { return closed; }
}

const day = 86400000;
const pairPaths = (pair:string) => ["links","invites","matches","history"].map(name=>"rivals_"+name+"/"+pair);
type Device = {token:string; generation:string; updated:number};
type Push = Device & {target:string; ref:string};
type Link = {lastEnd?:number; id:string; from:number; accepted:boolean; notice:string; noticeAt:number;
  prefs:{alias:string; muted:boolean; blocked:boolean}[]};
const defaults = () => ({alias:"", muted:false, blocked:false});
const actions = new Set(["state","alerts","add","withdraw","decline","accept","unfriend",
  "block","unblock","mute","alias","invite","join","ready","cancel","leave","answer","history"]);
const mascot = (value:unknown) => typeof value==="string" && /^mascot_(pip|mochi|kibo|bloop|astro)$/.test(value) ? value : "mascot_pip";

function liveRound(game:Match,side:number,now:number) {
  const result:DocData={};
  const countdown=now<game.start;
  Object.assign(result,summary(game,side),{phase:countdown?"countdown":"playing",remaining:(countdown?game.start:game.end)-now});
  if (!countdown) {
    const questions=Array.from({length:4},(_,offset)=>{
      const index=game.runs[side].answers.length+offset;
      const {question,options}=puzzle(game,index);
      return {index,question,options};
    });
    Object.assign(result,questions[0],{questions});
  }
  return result;
}

export async function rivals(db:FirestoreRestClient, ids:Map<string,string>, uid:string, data:DocData, rewards=false) {
  const code=ids.get(uid);
  const disabled={result:{enabled:false},push:null};
  if (!code || ids.size!==2) return disabled;
  const action=data.action;
  if (typeof action!=="string" || !actions.has(action)) invalid();
  const members=[...ids.keys()].sort();
  const side=members.indexOf(uid), other=1-side, target=members[other], opponent=ids.get(target);
  const pair=await sha256Hex(members.join(":"));
  const [links,invites,matches,history]=pairPaths(pair);
  const players=members.map(id=>"rivals_players/"+id);
  const devices=members.map(id=>"rivals_devices/"+id);
  return db.runTransaction(async tx=>{
    // An ID is only a hint. Retain both account, session and friendship
    // checks on every transaction. Ended or changed rounds use the full
    // settlement path below, reusing this transaction's snapshot cache.
    if ((action==="state" || action==="answer") && typeof data.liveId==="string" && data.liveId) {
      const [self,friend,local,otherSession,edge,round]=await tx.getAll(
        "users/"+uid,"users/"+target,"device_sessions/"+uid,"device_sessions/"+target,links,matches);
      const current=round.data() as Match|undefined;
      const relationship=edge.data() as Link|undefined;
      const at=Date.now();
      if (current && current.id===data.liveId && current.end>at &&
          (action==="state" || data.id===current.id) &&
          self.exists && friend.exists && !self.data()?.deletingAccount && !friend.data()?.deletingAccount &&
          local.data()?.generation && otherSession.data()?.generation &&
          relationship?.accepted && !relationship.prefs.some(p=>p.blocked)) {
        if (action==="answer") {
          const before=current.runs[side].answers.length;
          submit(current,side,data,at);
          if (current.runs[side].answers.length!==before) tx.set(matches,current);
        }
        return {result:{enabled:true,liveOnly:true,...liveRound(current,side,at)} as DocData,push:null};
      }
    }
    const [account,peer,session,remote,l,i,m,p0,p1,d0,d1]=await tx.getAll(
      "users/"+uid,"users/"+target,"device_sessions/"+uid,"device_sessions/"+target,
      links,invites,matches,...players,...devices);
    const generation=session.data()?.generation;
    if (!generation || !account.exists || account.data()?.deletingAccount) return disabled;
    const available=peer.exists && !peer.data()?.deletingAccount && !!remote.data()?.generation;
    const now=Date.now();
    const profiles=[p0,p1], registrations=[d0,d1];
    const tokens=registrations.map(doc=>doc.data() as Device|undefined);
    const link:Link=structuredClone(l.data() as Link ?? {id:"",from:-1,accepted:false,notice:"",noticeAt:0,prefs:[defaults(),defaults()]});
    let invite=structuredClone(i.data() as Invitation|undefined);
    let game=structuredClone(m.data() as Match|undefined);
    let push:Push|null=null;
    const notice=(message:string)=>{link.notice=message; link.noticeAt=now;};
    let migrated=false;
    if (!l.exists && available) {
      const legacy=await tx.get(path);
      if (legacy.exists) {
        const room=readRoom(legacy.data());
        const edge=room.friends.find(f=>ids.has(f.from)&&ids.has(f.to)&&f.from!==f.to);
        if (edge) Object.assign(link,{id:crypto.randomUUID(),from:members.indexOf(edge.from),accepted:edge.accepted});
        members.forEach((id,n)=>{
          const old=room.alerts[id];
          if (old && !tokens[n]) tokens[n]={...old,updated:now};
        });
        if (room.games.length) notice("Previous duel closed for the update. Send a new invitation.");
        migrated=true;
      }
    }
    if (!available && action!=="state" && action!=="alerts") invalid("Friend unavailable.");
    const mine=link.prefs[side], theirs=link.prefs[other];
    const active=available && !mine.blocked && !theirs.blocked;
    const validToken=(n:number)=>tokens[n]?.generation===(n===side?generation:remote.data()?.generation)
      && Number(tokens[n]?.updated)>now-30*day;
    const notify=(ref:string)=>{
      if (!theirs.muted && validToken(other)) push={...tokens[other]!,target,ref};
    };
    if (invite && now>=invite.expires) { invite=undefined; notice("Invitation expired."); }
    const ready=(n:number)=>!!invite && invite.ready[n]>now &&
      invite.sessions[n]===(n===side?generation:remote.data()?.generation);
    const busy=()=>!!invite || (!!game && game.end>now);
    const requireLink=()=>{
      if (!link.id || data.linkId!==link.id || data.code!==opponent) invalid();
    };
    const clear=()=>{
      link.lastEnd=0; link.from=-1; link.accepted=false; link.id=crypto.randomUUID();
      link.prefs=[defaults(),defaults()]; notice("");
    };
    switch (action) {
      case "alerts":
        if (data.token==="") tokens[side]=undefined;
        else if (typeof data.token==="string" && /^[a-zA-Z0-9_:-]{40,4096}$/.test(data.token)) {
          const prior=tokens[side];
          if (!validToken(side) || prior?.token!==data.token || now-prior.updated>=day)
            tokens[side]={token:data.token,generation:String(generation),updated:now};
        } else invalid("Couldn't enable notifications.");
        break;
      case "add":
        if (!active || data.code!==opponent) invalid("Check your friend's six-digit code.");
        if (link.from!==-1) invalid("Already added or waiting for a reply.");
        link.from=side; link.id=crypto.randomUUID(); notice(""); notify(link.id);
        break;
      case "accept": case "withdraw": case "decline":
        requireLink();
        if (!active || link.accepted || link.from!==(action==="withdraw"?side:other)) invalid();
        if (action==="accept") {link.accepted=true; link.id=crypto.randomUUID();}
        else { clear(); notice(action==="withdraw"?"Request cancelled.":"Request declined."); }
        break;
      case "unfriend": case "block": case "unblock":
        requireLink();
        if (busy()) invalid("Close your invitation or finish the duel first.");
        if (action==="unblock" ? !mine.blocked : !active || link.from<0 || (action==="unfriend" && !link.accepted)) invalid();
        clear(); link.prefs[side].blocked=action==="block";
        break;
      case "alias": case "mute":
        requireLink();
        if (!active || !link.accepted) invalid();
        if (action==="alias" && typeof data.alias==="string" && /^[^\x00-\x1f\x7f]{0,24}$/.test(data.alias)) mine.alias=data.alias.trim();
        else if (action==="mute" && typeof data.muted==="boolean") mine.muted=data.muted;
        else invalid();
        break;
      case "invite":
        requireLink();
        if (!active || !link.accepted) invalid("Add each other before playing.");
        if (busy()) invalid("A duel is already open.");
        invite={...settings(data),id:crypto.randomUUID(),from:side,expires:now+90000,joined:false,ready:[0,0],sessions:["",""]};
        notice(""); notify(invite.id);
        break;
      case "join": case "cancel": case "ready":
        if (!active || !invite || invite.id!==data.id) invalid("Invitation closed or expired.");
        if (action==="cancel") {
          notice(!invite.joined && invite.from!==side?"Invitation declined.":"Invitation cancelled.");
          invite=undefined;
        } else if (action==="join") {
          if (invite.from===side || invite.joined) invalid();
          invite.joined=true; invite.expires=now+30000;
        } else {
          if (!invite.joined) invalid();
          invite.ready[side]=now+12000; invite.sessions[side]=String(generation);
          invite.rewardClients ??= [false,false];
          invite.rewardClients[side]=data.rewardVersion===1;
          if (ready(other)) {
            game=startMatch(invite,now);
            game.rewards=rewards && invite.rewardClients.every(Boolean);
            invite=undefined;
          }
        }
        break;
      case "answer": case "leave":
        if (!active || !game || game.id!==data.id) {
          // A final tap can race the other phone archiving the result.
          if (active && link.accepted && action==="answer" && !game && !invite && Number(link.lastEnd)>now-120000) {
            const last=((await tx.get(history)).data()?.games as Match[]|undefined)?.[0];
            if (last && last.id===data.id) break;
          }
          invalid();
        }
        if (action==="answer") submit(game,side,data,now);
        else if (game.end>now) {game.left=side; game.end=now;}
        break;
    }

    const finished=game && game.end<=now ? game : undefined;
    const showHistory=action==="history";
    const purge=action==="unfriend" || action==="block";
    let recent:Match[]=[];
    if (available && (finished || showHistory || (!invite && !game && Number(link.lastEnd)>now-120000))) {
      const saved=(await tx.get(history)).data()?.games as Match[]|undefined;
      if (finished) await awardDuel(tx,finished,side===0?[account,peer]:[peer,account],rewards);
      recent=[...(finished?[finished]:[]),...(saved??[])]
        .filter(g=>g.end>now-30*day).slice(0,12);
      if (!purge && (finished || recent.length!==saved?.length)) tx.set(history,{games:recent});
      if (finished) { link.lastEnd=finished.end; game=undefined; }
    }
    if (purge) tx.delete(history);
    if (migrated) tx.delete(path);
    function save(key:string, before:DocData|undefined, after:DocData|undefined) {
      if (JSON.stringify(before)===JSON.stringify(after)) return;
      if (after) tx.set(key,after); else tx.delete(key);
    }
    if (available) {
      save(links,l.data(),link);
      save(invites,i.data(),invite);
      save(matches,m.data(),game);
      profiles.forEach((doc,n)=>{
        const seen=Number(doc.data()?.seen??0);
        if (doc.data()?.pair!==pair || (side===n && data.foreground===true && now-seen>=20000))
          tx.set(players[n],{pair,seen:side===n && data.foreground===true?now:seen});
      });
    }
    registrations.forEach((doc,n)=>{
      if (side===n || migrated) save(devices[n],doc.data(),validToken(n)?tokens[n]:undefined);
    });
    const status=link.prefs[side].blocked ? "blocked" :
      link.accepted?"friend":link.from===side?"sent":"received";
    const friends=available && (link.from>=0 || link.prefs[side].blocked) ? [{
      code:opponent,status,linkId:link.id,alias:link.prefs[side].alias,muted:link.prefs[side].muted,
      ...(link.accepted?{online:Number(profiles[other].data()?.seen)>now-55000,mascot:mascot(peer.data()?.equippedMascotId)}:{})
    }]:[];
    const result:DocData={enabled:true,code,friends,alerts:validToken(side)};
    if(rewards && data.rewardVersion===1) {
      const progress=rewardProgress(account.data()!,now);
      const earned=finished?.awards?.[side]?.reason==="earned" && Math.floor(finished.end/day)===progress.today;
      Object.assign(result,{rewards:true,rewardCount:progress.count+(earned?1:0),
        rewardDays:progress.days+(earned && !progress.count?1:0)});
    }
    if (!active || purge) return {result,push};
    if (link.noticeAt>now-120000) result.notice=link.notice;
    if (!link.accepted) return {result,push};
    Object.assign(result,{opponent,mascot:mascot(account.data()?.equippedMascotId),peerMascot:mascot(peer.data()?.equippedMascotId)});
    if (showHistory) result.history=recent.map(g=>({...summary(g,side),review:review(g,side)}));
    if (invite) Object.assign(result,settings({...invite}),{id:invite.id,phase:invite.joined?"ready":invite.from===side?"waiting":"invited",
      remaining:invite.expires-now,ready:ready(side),peerReady:ready(other)});
    else if (game) {
      Object.assign(result,liveRound(game,side,now));
    } else {
      const latest=recent[0];
      if (latest && latest.end>now-120000 && latest.end>link.noticeAt)
        Object.assign(result,summary(latest,side),{phase:"result",review:review(latest,side)});
    }
    return {result,push};
  });
}

export async function notifyRival(env: Env, db: FirestoreRestClient, push: Push) {
  try {
    const access = await getGoogleAccessToken(parseServiceAccount(env.GOOGLE_SERVICE_ACCOUNT_JSON),
      ["https://www.googleapis.com/auth/firebase.messaging"]);
    const response = await fetch("https://fcm.googleapis.com/v1/projects/"+env.FIREBASE_PROJECT_ID+"/messages:send", {
      method: "POST", headers: { Authorization: "Bearer "+access, "Content-Type":"application/json" },
      body: JSON.stringify({message:{token:push.token, data:{rivals:"refresh",ref:push.ref}, android:{ttl:"90s",priority:"high"}}})
    });
    if (!response.ok) {
      const body=await response.json() as {error?:{details?:{errorCode?:string}[]}};
      if (body.error?.details?.some(e=>e.errorCode==="UNREGISTERED")) {
        await db.runTransaction(async tx=>{
          const key="rivals_devices/"+push.target;
          const device=(await tx.get(key)).data();
          if (device?.token===push.token && device.generation===push.generation) tx.delete(key);
        });
      }
    }
  } catch { console.warn("Private invitation delivery unavailable"); }
}

// Bounded by the two-person trial. Run independently of the access switch.
// Re-read in one transaction so a concurrent refresh cannot lose a new token.
export async function pruneRivals(db:FirestoreRestClient) {
  await db.runTransaction(async tx=>{
    const now=Date.now();
    const expired=async (name:string,field:string,value:number)=>{
      const docs=await tx.query("rivals_"+name,[{field,op:"LESS_THAN_OR_EQUAL",value}],8);
      for (const doc of docs) tx.delete(doc.path);
    };
    await expired("devices","updated",now-30*day);
    await expired("invites","expires",now-120000);
    await expired("matches","end",now-30*day);
    for (const doc of await tx.query("rivals_history",[],8)) {
      const games=doc.data()?.games as Match[];
      const keep=games.filter(g=>g.end>now-30*day);
      if (!keep.length) tx.delete(doc.path);
      else if (keep.length!==games.length) tx.set(doc.path,{games:keep});
    }
  });
}
