import {bookEntries,price,extraFee,reconcileEntries,reverseEntry} from "./rivalEntry";
import {roomCall,restoreRuns,type RoomAccess,type Entry} from "./roomClient";
import {limitsPath} from "./playerLimits";
import {devicePath} from "./deviceSession";
import {gameStatus, checkGames, publicContacts, emptyLobby, erasePublic, detach} from "./publicRivals";
import { flag, rivalProfile, safetyPath, type Safety } from "./playerSafety";
import type { DocData, FirestoreRestClient, FirestoreTx } from "./firestoreRest";
import { ApiError, getGoogleAccessToken, parseServiceAccount } from "./googleAuth";
import type { Env } from "./index";

import { awardDuel, rewardProgress } from "./rivalRewards";
import { MASCOT_COSTS, sha256Hex } from "./catalog";
import { liveRound, invalid, settings, startMatch, puzzle, submit, summary, review, type Invitation, type Match } from "./rivalGame";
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
  for (const pair of playerPairs(profile.data())) {
    const paths=pairPaths(pair);
    const game=(await tx.get(paths[2])).data() as (Match & {participants?:string[]})|undefined;
    if(game?.fees && game.participants?.includes(uid)){
      const other=1-game.participants.indexOf(uid);
      await reverseEntry(tx,game,await tx.get("users/"+game.participants[other]),other);
    }
    for (const name of paths) tx.delete(name);
  }
  await erasePublic(tx,uid);
  if (profile.exists) tx.delete(player);
  if (device.exists) tx.delete("rivals_devices/"+uid);
  const doc = legacy.data();
  if (!doc || !String(doc.state).includes(uid)) return;
  const room = readRoom(doc);
  prune(room, id => id !== uid);
  if (JSON.stringify(room) !== doc.state) tx.set(path, { state: JSON.stringify(room) });
}

export function roster(env: Pick<Env, "RIVALS_ACCESS" | "RIVALS_ROSTER" | "RIVALS_THIRD" | "RIVALS_FOURTH" | "RIVALS_FIFTH">): Map<string,string> {
  const closed = new Map<string,string>();
  if (env.RIVALS_ACCESS !== "private") return closed;
  try {
    const entries = Object.entries(JSON.parse(env.RIVALS_ROSTER || "{}"));
    if (entries.length !== 2 || new Set(entries.map(e => e[1])).size !== entries.length ||
      entries.some(([uid, code]) => !/^[a-zA-Z0-9_-]{10,128}$/.test(uid) ||
        typeof code !== "string" || !/^[1-9][0-9]{5}$/.test(code))) return closed;
    const approved=new Map(entries as [string,string][]);
    // Resolve earlier slots first so adding a player cannot change existing codes.
    for (const slot of [env.RIVALS_THIRD, env.RIVALS_FOURTH, env.RIVALS_FIFTH]) {
      const extra=typeof slot==="string" && slot.match(/^([a-zA-Z0-9_-]{10,128}):([1-9][0-9]{5})$/);
      if (!extra || approved.has(extra[1])) continue;
      let code=Number(extra[2]);
      while ([...approved.values()].includes(String(code))) code=code===999999?100000:code+1;
      approved.set(extra[1],String(code));
    }
    return approved;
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
  "block","report","unblock","mute","alias","invite","join","ready","cancel","leave","answer","history"]);
const mascot = (value:unknown) => typeof value==="string" && Object.hasOwn(MASCOT_COSTS,value) ? value : "mascot_pip";

// New companions stay private until explicitly released for friends.
const releasedMascots=new Set(["mascot_pip","mascot_mochi","mascot_kibo","mascot_astro","mascot_bloop","mascot_frost_queen"]);
const friendMascot=(value:unknown)=>typeof value==="string" && releasedMascots.has(value)?value:"mascot_pip";

// Only an accepted friend receives the first word of the game nickname. Never fall back to auth data.
function friendName(profile?:DocData) {
  const name=profile?.displayName;
  if (typeof name!=="string" || name.includes("@") || /[.:/\\]/u.test(name) || (name.match(/\p{N}/gu)?.length??0)>=7) return "";
  const first=name.trim().split(/\s+/u)[0];
  return /^[\p{L}\p{M}][\p{L}\p{M}\p{N}_.’'-]{0,29}$/u.test(first) ? first : "";
}

function playerPairs(doc?:DocData):string[] {
  return [...new Set([doc?.pair,...(Array.isArray(doc?.pairs)?doc.pairs:[])])]
    .filter((v):v is string=>typeof v==="string" && /^[a-f0-9]{64}$/.test(v));
}

function friendRow(link:Link, side:number, code:string, seen:unknown, profile?:DocData) {
  const mine=link.prefs[side];
  if (link.from<0 && !mine.blocked) return [];
  const status=mine.blocked?"blocked":link.accepted?"friend":link.from===side?"sent":"received";
  return [{code,status,linkId:link.id,alias:mine.alias,muted:mine.muted,
    ...(link.accepted?{online:Number(seen)>Date.now()-55000,name:friendName(profile),mascot:friendMascot(profile?.equippedMascotId)}:{})}];
}

// Public matches carry server-written participants. Older matches use the private roster.
export async function settleDueDuels(db:FirestoreRestClient,ids:Map<string,string>,rewards:boolean,open=false,rooms?:DurableObjectNamespace) {
  if(!open&&(ids.size<2 || ids.size>5)) return false;
  const now=Date.now();
  const due=await db.queryCollection("rivals_matches",[{field:"end",op:"LESS_THAN_OR_EQUAL",value:now}],open?5:12);
  if(!due.length) return false;
  const users=[...ids.keys()].sort();
  const pairs=new Map<string,string[]>();
  for(const [n,a] of users.entries()) for(const b of users.slice(n+1))
    pairs.set(await sha256Hex(a+":"+b),[a,b]);
  for(const candidate of due){
    const members=candidate.data()?.participants??pairs.get(candidate.id);
    if(!Array.isArray(members)||members.length!==2||!members.every(m=>typeof m==="string"&&/^[A-Za-z0-9_-]{1,128}$/.test(m))||members[0]>=members[1])continue;
    const [a,b]=members;
    const [edge,,match,history]=pairPaths(await sha256Hex(a+":"+b));
    if(candidate.path!==match)continue;
    await db.runTransaction(async tx=>{
      const [m,l,h,first,second,local,remote]=await tx.getAll(match,edge,history,
        "users/"+a,"users/"+b,"device_sessions/"+a,"device_sessions/"+b);
      const game=structuredClone(m.data() as Match|undefined);
      const link=l.data() as Link|undefined;
      if(!game || game.id!==candidate.data()?.id || !(game.end<=now)) return;
      if(!link?.accepted || link.prefs.some(p=>p.blocked) ||
          [first,second].some(p=>!p.exists || p.data()?.deletingAccount)) return;
      if(game.end>now-30*day) {
        applyTransfer(game,[local.data(),remote.data()],now);
        await restoreRuns(game,rooms);
        await reconcileEntries(tx,game,[first,second]);
        await awardDuel(tx,game,[first,second],rewards);
        const games=(h.data()?.games as Match[]|undefined)??[];
        tx.set(history,{games:[game,...games.filter(g=>g.id!==game.id && g.end>now-30*day)].slice(0,12)});
        tx.set(edge,{...link,lastEnd:game.end});
      }
      tx.delete(match);
    }, {contentionBackoff:true});
  }
  return true;
}

function changedDevice(game:Match,side:number,local:unknown,remote:unknown) {
  if(!game.sessions) return -1;
  return game.sessions[side]!==local ? side : game.sessions[1-side]!==remote ? 1-side : -1;
}

// Settlement may be the first read after a device change. A switch after
// the final bell must not forfeit an already completed match.
function applyTransfer(game:Match, sessions:(DocData|undefined)[], now:number) {
  if (!game.sessions || game.left!==-1) return;
  for (const [side,session] of sessions.entries()) {
    if (game.sessions[side]===session?.generation) continue;
    const changedAt=Number(session?.generationStartedMillis);
    if (game.end<=now && !(changedAt>0 && changedAt<game.end)) continue;
    game.left=side;
    game.transferred=true;
    game.end=Math.min(game.end,now);
    return;
  }
}

// Select only among the caller's own pairs. Check both endpoints in the
// same transaction so concurrent invitations cannot double-book a player.
async function contactPairs(ids:Map<string,string>, uid:string) {
  return Promise.all([...ids.keys()].filter(id=>id!==uid).map(async target=>{
    const members=[uid,target].sort();
    const pair=await sha256Hex(members.join(":"));
    return {target,members,pair,paths:pairPaths(pair)};
  }));
}

type Contacts = Awaited<ReturnType<typeof contactPairs>>;

// Closed screens only need to know whether a full response is required.
// No client hint supplies a document path. Check every current relationship,
// invitation, game and account in the same guarded transaction as presence.
async function quietContacts(tx:FirestoreTx, uid:string, choices:Contacts, data:DocData) {
  const known=data.idleLinks;
  if(!Array.isArray(known) || known.length!==choices.length ||
     data.foreground!==true || data.lobbyOpen!==false || data.forceRefresh ||
     data.liveId || data.frameId || data.lobbyLease) return false;
  const player="rivals_players/"+uid;
  const [profile,device,session,...rows]=await tx.getAll(player,"rivals_devices/"+uid,devicePath(uid),
    ...choices.flatMap(c=>[...c.paths.slice(0,3),"users/"+c.target,devicePath(c.target)]));
  const now=Date.now();
  const token=device.data();
  const alerts=!!token && token.generation===session.data()?.generation && Number(token.updated)>now-30*day;
  if(alerts!==data.idleAlerts || (device.exists && !alerts))return false;
  const pairs=playerPairs(profile.data());
  for(const [n,c] of choices.entries()){
    const [edge,invite,match,user,remote]=rows.slice(5*n,5*n+5);
    const link=edge.data() as Link|undefined;
    if(!link?.accepted || link.from<0 || !pairs.includes(c.pair) ||
       link.prefs.some(p=>p.blocked) || invite.exists || match.exists ||
       Number(link.lastEnd)>now-120000 || (link.notice && link.noticeAt>now-120000) ||
       !user.exists || user.data()?.deletingAccount || !remote.data()?.generation)return false;
    const mine=link.prefs[c.members.indexOf(uid)];
    if(!known.some(k=>k?.id===link.id && k.muted===mine.muted))return false;
  }
  if(now-Number(profile.data()?.seen??0)>=20000)tx.set(player,{pairs,seen:now});
  return true;
}

async function selectPair(tx:FirestoreTx, ids:Map<string,string>, data:DocData, open:boolean, choices:Contacts) {
  if (choices.length===1) return choices[0];
  if(open && data.action==="invite" && data.focusInvite===true){
    const chosen=choices.find(c=>ids.get(c.target)===data.code);
    if(!chosen)invalid("Check your friend's six-digit code.");
    // Check for active games on all pairs, without pulling unrelated link metadata.
    const paths=choices.filter(c=>c!==chosen).flatMap(c=>c.paths.slice(1,3));
    const otherGames=await tx.getAll(...paths);
    const now=Date.now();
    if(otherGames.some((doc,i)=>Number(doc.data()?.[i%2?"end":"expires"])>now))
      invalid("A player has another duel open. Finish it first.");
    return chosen;
  }
  if ((data.action==="state" || data.action==="answer") && data.liveId) {
    const hint=choices.find(c=>ids.get(c.target)===data.liveCode);
    if(hint){
      // The hint is resolved only against the authenticated caller's own contacts.
      const [round]=await tx.getAll(hint.paths[2],...(open?
        ["users/"+hint.target,"device_sessions/"+hint.target,hint.paths[0]]:[]));
      if(round.data()?.id===data.liveId)return hint;
    }
    const games=await tx.getAll(...choices.map(c=>c.paths[2]));
    const live=games.findIndex(g=>g.data()?.id===data.liveId && Number(g.data()?.end)>Date.now());
    if (live>=0) return choices[live];
  }
  // A hint only selects an existing directory member. Verify the invitation
  // or match in this transaction, and fall back on cancellation or replacement.
  if(open && data.frameId && ["state","join","ready","answer"].includes(String(data.action))){
    const focused=choices.find(c=>ids.get(c.target)===data.frameCode);
    if(focused){
      const [invite,match]=await tx.getAll(focused.paths[1],focused.paths[2]);
      if(match.data()?.id===data.frameId || invite.data()?.id===data.frameId)return focused;
    }
  }
  const docs=await tx.getAll(...choices.flatMap(c=>c.paths.slice(0,3)));
  const rows=choices.map((c,n)=>({...c,link:docs[3*n].data(),invite:docs[3*n+1].data(),game:docs[3*n+2].data()}));
  const now=Date.now();
  const direct=["add","withdraw","decline","accept","unfriend","block","report","unblock","mute","alias","invite","history"].includes(String(data.action));
  const selected=direct ? rows.find(c=>ids.get(c.target)===data.code) :
    rows.find(c=>Number(c.invite?.expires)>now || Number(c.game?.end)>now) ??
    rows.find(c=>c.game || c.invite) ??
    rows.sort((a,b)=>Math.max(Number(b.link?.lastEnd||0),Number(b.link?.noticeAt||0))-
      Math.max(Number(a.link?.lastEnd||0),Number(a.link?.noticeAt||0)))[0];
  if (!selected) invalid("Check your friend's six-digit code.");
  if (data.action==="invite") {
    const others=rows.filter(c=>c!==selected);
    if(open){
      if(others.some(c=>Number(c.game?.end)>now||Number(c.invite?.expires)>now))
        invalid("A player has another duel open. Finish it first.");
      return selected;
    }
    const paths=await Promise.all(others.map(async other=>
      pairPaths(await sha256Hex([selected.target,other.target].sort().join(":"))).slice(1,3)));
    const remote=await tx.getAll(...paths.flat());
    if (others.some((other,n)=>other.game || Number(other.invite?.expires)>now ||
        remote[2*n+1].exists || Number(remote[2*n].data()?.expires)>now))
      invalid("A player has another duel open. Finish it first.");
  }
  return selected;
}

// Prime only this transaction's cache. The normal guards still decide access,
// including on retries. Never share player data across requests.
export function initialRivalsPaths(uid:string,action:unknown,
    rateCheck:boolean,restricted:boolean,emergency:boolean,live=false,combined=false){
  const paths=[devicePath(uid),"users/"+uid];
  if(restricted)paths.push(limitsPath(uid));
  if(emergency)paths.push("live_config/emergency");
  if(rateCheck){
    const name=action==="invite"||action==="add"?"rivals":"rivalControls";
    paths.push("users/"+uid+"/rate_limits/"+name);
  }
  if(!rateCheck||combined){
    paths.push("rivals_directory/"+uid);
    if(action==="state"&&!live)paths.push("rivals_devices/"+uid);
  }
  return paths;
}

export async function rivals(db:FirestoreRestClient, reserved:Map<string,string>, uid:string, data:DocData, rewards=false, open=false, charge?:(tx:FirestoreTx)=>Promise<void>,access:RoomAccess={}) {
  const disabled={result:{enabled:false},push:null};
  if (!open && (!reserved.has(uid) || reserved.size<2 || reserved.size>5)) return disabled;
  const action=data.action;
  if (typeof action!=="string" || !actions.has(action)) invalid();
  if(!open && action==="invite") await settleDueDuels(db,reserved,rewards);
  const play=async (tx:FirestoreTx)=>{
    const ids=open?await publicContacts(tx,uid,data,reserved):reserved;
    if(!ids)return disabled;
    const code=ids.get(uid)!;
    if(open&&ids.size===1)return emptyLobby(tx,uid,code,data,mascot((await tx.get("users/"+uid)).data()?.equippedMascotId));
    const choices=await contactPairs(ids,uid);
    if(open && action==="state" && !access.upgrade && await quietContacts(tx,uid,choices,data))
      return {result:{enabled:true,quietContacts:true} as DocData,push:null};
    const {members,target,pair,paths:[links,invites,matches,history]}=await selectPair(tx,ids,data,open,choices);
    const side=members.indexOf(uid), other=1-side, opponent=ids.get(target)!;
    const players=members.map(id=>"rivals_players/"+id);
    const devices=members.map(id=>"rivals_devices/"+id);
    // An ID is only a hint. Retain both account, session and friendship
    // checks on every transaction. Ended or changed rounds use the full
    // settlement path below, reusing this transaction's snapshot cache.
    const finishing:string[]=[];
    if ((action==="state" || action==="answer") && typeof data.liveId==="string" && data.liveId) {
      const [self,friend,local,otherSession,edge,round]=await tx.getAll(
        "users/"+uid,"users/"+target,"device_sessions/"+uid,"device_sessions/"+target,links,matches);
      const current=round.data() as Match|undefined;
      const relationship=edge.data() as Link|undefined;
      const at=Date.now();
      // Both phones can reach the bell together. Batch the history and any
      // eligible receipts with the remaining lobby reads, using server IDs only.
      if(open && relationship?.accepted && !relationship.prefs.some(p=>p.blocked) &&
          friend.exists && !friend.data()?.deletingAccount && otherSession.data()?.generation){
        if(current && current.end<=at){
          finishing.push(history);
          if(rewards && current.rewards && current.left===-1 &&
             members.every((_,n)=>summary(current,n).correct>=3))
            finishing.push(...members.map(id=>"users/"+id+"/currency_events/rival_"+current.id));
        }else if(!current && Number(relationship.lastEnd)>at-120000){
          finishing.push(history);
        }
      }
      if (current && current.id===data.liveId && current.end>at &&
          (action==="state" || data.id===current.id) &&
          self.exists && friend.exists && !self.data()?.deletingAccount && !friend.data()?.deletingAccount &&
          local.data()?.generation && otherSession.data()?.generation &&
          changedDevice(current,side,local.data()?.generation,otherSession.data()?.generation)<0 &&
          relationship?.accepted && !relationship.prefs.some(p=>p.blocked)) {
        if(current.roomV1)return {result:{enabled:true} as DocData,push:null,entry:{game:current,side}};
        if (action==="answer") {
          const before=current.runs[side].answers.length;
          submit(current,side,data,at);
          if (current.runs[side].answers.length!==before) tx.set(matches,current);
        }
        return {result:{enabled:true,liveOnly:true,...liveRound(current,side,at)} as DocData,push:null};
      }
    }
    const focusedInvite=open && action==="invite" && data.focusInvite===true && data.code===opponent;
    const wantsFrame=open && typeof data.frameId==="string" && !!data.frameId &&
      data.frameCode===opponent && typeof data.frameLink==="string" && !!data.frameLink &&
      ["state","join","ready","answer"].includes(action);
    const [account,peer,session,remote,l,i,m,...details]=await tx.getAll(
      "users/"+uid,"users/"+target,"device_sessions/"+uid,"device_sessions/"+target,
      links,invites,matches,...(wantsFrame?[]:[...players,...devices,safetyPath(target)]),...finishing,
      ...(open&&(action==="invite"||action==="ready")?["rivals_directory/"+target]:[]));
    const generation=session.data()?.generation;
    if (!generation || !account.exists || account.data()?.deletingAccount) return disabled;
    const available=peer.exists && !peer.data()?.deletingAccount && !!remote.data()?.generation;
    const now=Date.now();
    const edgeData=l.data() as Link|undefined;
    const compact=wantsFrame && available && !!edgeData && edgeData.id===data.frameLink && edgeData.accepted &&
      !edgeData.prefs.some(p=>p.blocked) &&
      ((i.data()?.id===data.frameId && Number(i.data()?.expires)>now) ||
       m.data()?.id===data.frameId || (!m.exists && !i.exists && Number(edgeData.lastEnd)>now-120000 &&
        ( (await tx.get(history)).data()?.games as Match[]|undefined)?.[0]?.id===data.frameId));
    const [p0,p1,d0,d1,peerSafety]=wantsFrame && !compact?
      await tx.getAll(...players,...devices,safetyPath(target)):details;
    const profiles=compact?[]:[p0,p1], registrations=compact?[]:[d0,d1];
    const tokens=registrations.map(doc=>doc.data() as Device|undefined);
    const link:Link=structuredClone(l.data() as Link ?? {id:"",from:-1,accepted:false,notice:"",noticeAt:0,prefs:[defaults(),defaults()]});
    let invite=structuredClone(i.data() as Invitation|undefined);
    let game=structuredClone(m.data() as Match|undefined);
    let push:Push|null=null;
    const notice=(message:string)=>{link.notice=message; link.noticeAt=now;};
    let started=false;
    let migrated=false;
    if (!open && !l.exists && available && ids.size===2) {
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
    if (game && active) {
      applyTransfer(game,side===0 ? [session.data(),remote.data()] : [remote.data(),session.data()],now);
    }
    const busy=()=>!!invite || (!!game && game.end>now);
    const requireLink=()=>{
      if (!link.id || data.linkId!==link.id || data.code!==opponent) invalid();
    };
    const clear=()=>{
      link.lastEnd=0; link.from=-1; link.accepted=false; link.id=crypto.randomUUID();
      link.prefs=[defaults(),defaults()]; notice("");
    };
    const quickReady=open && access.enabled===true && !!access.rooms && data.roomVersion===1 &&
      data.readyWithAction===true && data.entryVersion===1 && data.entryFee===0;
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
      case "report": case "unfriend": case "block": case "unblock":
        requireLink();
        if (busy()) invalid("Close your invitation or finish the duel first.");
        if (action==="unblock" ? !mine.blocked : !active || link.from<0 || (action==="unfriend" && !link.accepted)) invalid();
        if (action==="report") {
          const path=safetyPath(target);
          const state=structuredClone(peerSafety.data() ?? {}) as Safety;
          flag(state,"rivals",link.accepted ? friendName(peer.data()) : "Friend request");
          tx.set(path,state);
        }
        clear(); link.prefs[side].blocked=action==="block" || action==="report";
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
        if(open){
          await checkGames(tx,members,now,false);
          // Public friends do not necessarily have each other in their own lists.
          const others=playerPairs(profiles[other].data()).filter(p=>p!==pair);
          if(others.length){
            const rows=await tx.getAll(...others.flatMap(p=>pairPaths(p).slice(1,3)));
            if(rows.some((row,n)=>n%2?Number(row.data()?.end)>now:Number(row.data()?.expires)>now))
              invalid("A player has another duel open. Finish it first.");
          }
        }
        // Both recap screens can send before either sees the other invitation.
        // Return the existing pair's invitation without joining or resetting it.
        if (invite && typeof data.id==="string" && data.id) {
          const last=((await tx.get(history)).data()?.games as Match[]|undefined)?.[0];
          if (last && last.id===data.id) break;
        }
        if (busy()) invalid("A duel is already open.");
        invite={...settings(data),id:crypto.randomUUID(),from:side,expires:now+90000,joined:false,ready:[0,0],sessions:["",""]};
        // Only an explicit free Ready tap may be combined. If a slot changed,
        // keep the invitation unready and require a separate price confirmation.
        if(quickReady && (!access.paid || price((await checkGames(tx,members,now,false))[side])===0)){
          invite.ready[side]=now+12000;
          invite.sessions[side]=String(generation);
          invite.roomClients=[false,false];invite.roomClients[side]=true;
          invite.rewardClients=[false,false];invite.rewardClients[side]=data.rewardVersion===1;
          invite.quotes=[-1,-1];invite.quotes[side]=0;
        }
        notice(""); notify(invite.id);
        break;
      case "join": case "cancel": case "ready":
        if (!active || !invite || invite.id!==data.id) invalid("Invitation closed or expired.");
        if (action==="cancel") {
          notice(!invite.joined && invite.from!==side?"Invitation declined.":"Invitation cancelled.");
          invite=undefined;
        } else {
          if(action==="join"){
            if (invite.from===side || invite.joined) invalid();
            invite.joined=true; invite.expires=now+30000;
            if(!quickReady || (access.paid && price((await checkGames(tx,members,now,false))[side])!==0))break;
          }
          if (!invite.joined) invalid();
          if(open && access.paid){
            const used=await checkGames(tx,members,now,false);
            const quote=price(used[side]);
            if(quote && (data.entryFee!==quote || data.entryVersion!==1))
              invalid("Review the entry price in the latest app before playing.");
            invite.quotes??=[-1,-1];
            invite.quotes[side]=quote;
          }
          invite.ready[side]=now+12000; invite.sessions[side]=String(generation);
          invite.roomClients ??= [false,false];
          invite.roomClients[side]=open && !!access.rooms && access.enabled===true && data.roomVersion===1;
          invite.rewardClients ??= [false,false];
          invite.rewardClients[side]=data.rewardVersion===1;
          if (ready(other)) {
            game=startMatch(invite,now);
            if(open){
              const counts=await checkGames(tx,members,now,true);
              if(access.paid)bookEntries(tx,game,side===0?[account,peer]:[peer,account],counts,invite.quotes??[],now);
              started=true;
            }
            if(invite.roomClients.every(Boolean))game.roomV1=true;
            if(open)Object.assign(game,{participants:members});
            game.rewards=rewards && invite.rewardClients.every(Boolean);
            if(open) game.xpOnly=true;
            invite=undefined;
          }
        }
        break;
      case "answer": case "leave":
        if (!active || !game || game.id!==data.id) {
          // A final tap can race the other phone archiving the result.
          if (active && link.accepted && action==="answer" && !game && link.lastEnd && link.lastEnd>now-120000) {
            const last=((await tx.get(history)).data()?.games as Match[]|undefined)?.[0];
            if (last && last.id===data.id) break;
          }
          invalid();
        }
        if (action==="answer") {
          if(game.roomV1 && game.end>now)invalid("Reconnect to the active match.");
          submit(game,side,data,now);
        }
        else if (game.end>now) {game.left=side; game.end=now;}
        break;
    }

    const finished=game && game.end<=now ? game : undefined;
    const showHistory=action==="history";
    const purge=action==="report" || action==="unfriend" || action==="block";
    let recent:Match[]=[];
    if (available && (finished || showHistory || (!game && link.lastEnd && link.lastEnd>now-120000))) {
      const saved=(await tx.get(history)).data()?.games as Match[]|undefined;
      if (finished) await restoreRuns(finished,access.rooms);
      if (finished) await reconcileEntries(tx,finished,side===0?[account,peer]:[peer,account]);
      if (finished) await awardDuel(tx,finished,side===0?[account,peer]:[peer,account],rewards);
      recent=[...(finished?[finished]:[]),...(saved??[])]
        .filter(g=>g.end>now-30*day).slice(0,12);
      if (!purge && (finished || recent.length!==saved?.length)) tx.set(history,{games:recent});
      if (finished) { link.lastEnd=finished.end; game=undefined; }
    }
    if (purge && (!open || action!=="unfriend")) tx.delete(history);
    const disconnected=open&&["withdraw","decline","unfriend","unblock"].includes(action);
    if(disconnected){
      await detach(tx,uid,target);
      await detach(tx,target,uid);
      tx.delete(links);
      tx.delete(history);
    }
    if (migrated) tx.delete(path);
    function save(key:string, before:DocData|undefined, after:DocData|undefined) {
      if (JSON.stringify(before)===JSON.stringify(after)) return;
      if (after) tx.set(key,after); else tx.delete(key);
    }
    if (available) {
      if(!disconnected)save(links,l.data(),link);
      save(invites,i.data(),invite);
      save(matches,m.data(),game);
      profiles.forEach((doc,n)=>{
        const seen=Number(doc.data()?.seen??0);
        const pairs=playerPairs(doc.data());
        if(disconnected){
          tx.set(players[n],{pairs:pairs.filter(p=>p!==pair),seen});
          return;
        }
        if (!pairs.includes(pair) || (side===n && data.foreground===true && now-seen>=20000 && !(open && (finished || finishing.length))))
          tx.set(players[n],{pairs:[...new Set([...pairs,pair])],seen:side===n && data.foreground===true?now:seen});
      });
    }
    registrations.forEach((doc,n)=>{
      if (side===n || migrated) save(devices[n],doc.data(),validToken(n)?tokens[n]:undefined);
    });
    const friends=available && !compact ? friendRow(link,side,opponent,profiles[other].data()?.seen,link.accepted ? rivalProfile(peerSafety.data(),peer.data()) : undefined) : [];
    const extras=compact||focusedInvite?[]:[...ids.keys()].filter(id=>!members.includes(id));
    // Batch the rest of the lobby. Keep the same link visibility checks before
    // fetching profiles, even for blocked or deleted peers.
    if(extras.length){
      const paths=await Promise.all(extras.map(async extra=>
        pairPaths(await sha256Hex([uid,extra].sort().join(":")))[0]));
      const links=await tx.getAll(...paths);
      const visible=extras.flatMap((extra,n)=>{
        const side=[uid,extra].sort().indexOf(uid);
        const edge=links[n].data() as Link|undefined;
        return edge&&(edge.from>=0||edge.prefs[side].blocked)?[{extra,side,edge}]:[];
      });
      if(visible.length){
        const rows=await tx.getAll(...visible.flatMap(({extra})=>
          ["users/"+extra,"device_sessions/"+extra,"rivals_players/"+extra,safetyPath(extra)]));
        visible.forEach(({extra,side,edge},n)=>{
          const [user,session,profile,safety]=rows.slice(4*n,4*n+4);
          if(user.exists&&!user.data()?.deletingAccount&&session.data()?.generation)
            friends.push(...friendRow(edge,side,ids.get(extra)!,profile.data()?.seen,
              edge.accepted?rivalProfile(safety.data(),user.data()):undefined));
        });
      }
    }
    // Reveal status only for friends participating in each other duel.
    if(!open && extras.length && data.lobbyOpen===true && action==="state" && !game && !invite) {
      const peers=[target,...extras];
      for (const [i,a] of peers.entries()) for (const b of peers.slice(i+1)) {
        const affected=friends.filter(f=>f.status==="friend" && (f.code===ids.get(a) || f.code===ids.get(b)));
        if (!affected.length) continue;
        const paths=pairPaths(await sha256Hex([a,b].sort().join(":")));
        const [pending,round]=await tx.getAll(paths[1],paths[2]);
        const status=Number(round.data()?.end)>now ? "Playing" :
          Number(pending.data()?.expires)>now ? "Invited" : "";
        if(status) for(const f of affected) Object.assign(f,{availability:status});
      }
    }
    const result:DocData={enabled:true,xpOnly:open,code,mascot:mascot(account.data()?.equippedMascotId),
      ...(compact?{frameOnly:true,frameLink:link.id}:{friends,alerts:validToken(side)})};
    if(open && access.enabled && access.rooms)result.quickFree=true;
    if(rewards && data.rewardVersion===1) {
      const progress=rewardProgress(account.data()!,now);
      const earned=finished?.awards?.[side]?.reason==="earned" && Math.floor(finished.end/day)===progress.today;
      Object.assign(result,{rewards:true,rewardCount:progress.count+(earned?1:0),
        rewardDays:progress.days+(earned && !progress.count?1:0)});
    }
    const message=active&&!purge&&link.noticeAt>now-120000?link.notice:"";
    if(open){
      const status=await gameStatus(tx,uid,now,started);
      if(finished?.refunded?.[side] && finished.entryDay===Math.floor(now/day)){
        status.gamesLeft=Math.min(status.gameLimit,status.gamesLeft+1);
        status.notice=status.notice.replace(/^\d+/,String(status.gamesLeft));
      }
      Object.assign(result,status);
      if(access.paid)Object.assign(result,{extraFee,entryFee:price(status.gameLimit-status.gamesLeft)});
      if(message)result.notice=message+"\n"+result.notice;
    }else if(message)result.notice=message;
    if (!active || purge) return {result,push};
    if (!link.accepted) return {result,push};
    Object.assign(result,{opponent,peerMascot:friendMascot(peer.data()?.equippedMascotId)});
    if (showHistory) result.history=recent.map(g=>({...summary(g,side),review:review(g,side)}));
    if (invite) {
      if(focusedInvite)Object.assign(result,{inviteOnly:true,frameLink:link.id});
      Object.assign(result,settings({...invite}),{id:invite.id,phase:invite.joined?"ready":invite.from===side?"waiting":"invited",
        remaining:invite.expires-now,ready:ready(side),peerReady:ready(other)});
      // A new invitation can arrive before the second phone sees the final
      // score. Include only this pair's last summary, never its answer stream.
      const last=recent[0];
      if (last && last.end>now-120000) result.previousResult=summary(last,side);
    }
    else if (game) {
      Object.assign(result,liveRound(game,side,now));
      if(game.roomV1 && active && link.accepted) return {result,push,entry:{game,side}};
    } else {
      const latest=recent[0];
      if (latest && (finished || (latest.end>now-120000 && latest.end>link.noticeAt)))
        Object.assign(result,summary(latest,side),{phase:"result",review:review(latest,side)});
    }
    if(access.onReceipt && compact && finished?.roomV1 && !finished.transferred && finished.left===-1 &&
       !finished.voided && result.phase==="result" && finished.id===data.liveId &&
       changedDevice(finished,side,generation,remote.data()?.generation)<0){
      const status=await gameStatus(tx,target,now);
      const progress=rewardProgress(peer.data()!,now);
      const earned=finished.awards?.[other]?.reason==="earned" && Math.floor(finished.end/day)===progress.today;
      const frame:DocData={enabled:true,phase:"result",frameOnly:true,frameLink:link.id,opponent:code,
        code:opponent,lobbyV1:true,xpOnly:true,quickFree:true,...status,...summary(finished,other),
        review:review(finished,other),mascot:mascot(peer.data()?.equippedMascotId),
        peerMascot:friendMascot(account.data()?.equippedMascotId),
        ...(rewards?{rewards:true,rewardCount:progress.count+(earned?1:0),
          rewardDays:progress.days+(earned&&!progress.count?1:0)}:{}),
        ...(access.paid?{extraFee,entryFee:price(status.gameLimit-status.gamesLeft)}:{})};
      return {result,push,receipt:{peer:target,link:link.id,generation:String(remote.data()?.generation),frame}};
    }
    return {result,push};
  };
  // Never publish an action from a speculative transaction attempt.
  async function deliver(out:{result:DocData;push:Push|null;entry?:Entry;receipt?:import("./lobbyBridge").PeerReceipt}):Promise<{result:DocData;push:Push|null;socket?:Response}> {
    if(out.receipt && access.onReceipt)await access.onReceipt(out.result,out.receipt).catch(()=>{});
    if(!out.entry)return {result:out.result,push:out.push};
    const {game,side}=out.entry;
    if(access.upgrade && data.liveId!==game.id)invalid();
    const reply=await roomCall(access.rooms,{game,side},access.upgrade?{action:"connect",binding:access.binding}:
      action==="answer"?data:access.enabled && access.binding && (out.result.phase || (data.renewSocket===true && data.liveId===game.id))?
        {action:"admit",binding:access.binding}:{action:"state"});
    if(access.upgrade && reply.status===101)return {result:{},push:null,socket:reply};
    if(!reply.ok)throw new ApiError("unavailable","Refresh the round.");
    const fresh=await reply.json<DocData>();
    if(out.result.phase)delete fresh.liveOnly;
    return {result:{...out.result,...fresh},push:out.push};
  }
  if(!charge)return deliver(await db.runTransaction(play,{contentionBackoff:true}));
  // Rejected actions still consume their rate slot. Discard every pending
  // gameplay write on a validation error, never a partial game or reward.
  const outcome=await db.runTransaction(async tx=>{
    await charge(tx);
    const writes=tx.getPendingWrites();
    const checkpoint=writes.length;
    try { return await play(tx); }
    catch(err){
      if(!(err instanceof ApiError && ["failed-precondition","invalid-argument"].includes(err.code)))throw err;
      writes.length=checkpoint;
      return err;
    }
  },{contentionBackoff:true});
  if(outcome instanceof ApiError)throw outcome;
  return deliver(outcome);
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

// Bounded by the private trial. Run independently of the access switch.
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
  });
  // Keep public history cleanup bounded. Resume when more than 64 pairs exist.
  const marker="rivals_maintenance/history";
  const saved=(await db.getDoc(marker)).data()?.after;
  let after: string | undefined=typeof saved==="string"?saved:undefined;
  for (let page=0;page<8;page++) {
    const cursor: string | undefined = after;
    after = await db.runTransaction(async tx => {
      const rows = await tx.query("rivals_history",[],8,[],cursor);
      for (const doc of rows) {
        const games=doc.data()?.games as Match[];
        const keep=games.filter(g=>g.end>Date.now()-30*day);
        if (!keep.length) tx.delete(doc.path);
        else if (keep.length!==games.length) tx.set(doc.path,{games:keep});
      }
      return rows.length===8 ? rows[7].id : undefined;
    });
    if (!after) {
      if(saved)await db.setDoc(marker,{after:""});
      return;
    }
  }
  await db.setDoc(marker,{after});
}
