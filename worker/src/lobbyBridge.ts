import {ApiError} from "./googleAuth";
import {sha256Hex} from "./catalog";
import {invalid,startMatch,type Match} from "./rivalGame";
import {checkGames,gameStatus} from "./publicRivals";
import {price,extraFee,bookEntries} from "./rivalEntry";
import {enforceLimit} from "./playerLimits";
import {guardFeature} from "./emergency";
import {roomCall} from "./roomClient";
import type {DocData,FirestoreRestClient} from "./firestoreRest";
import type {Offer,Reply,Seat} from "./rivalLobbyRoom";

export type LobbyContext={rooms:DurableObjectNamespace;binding:string;uid:string;paid:boolean;
  rewards:boolean;limits:boolean;emergency:boolean};

async function send(c:LobbyContext,action:string,data:DocData,seat?:Seat):Promise<Reply>{
  const res=await c.rooms.get(c.rooms.idFromName("lobby-v1")).fetch("https://room.internal/lobby",{
    method:"POST",body:JSON.stringify({uid:c.uid,binding:c.binding,action,data,seat})
  });
  if(!res.ok)throw new ApiError("unavailable","Lobby unavailable.");
  return res.json<Reply>();
}

export async function registerLobby(c:LobbyContext,generation:string,result:DocData){
  if(!generation||!result.enabled||result.phase||!result.code||!Array.isArray(result.friends))return;
  const links:Record<string,string>={};
  for(const friend of result.friends as DocData[]){
    if(friend.status==="friend" && typeof friend.linkId==="string" && typeof friend.code==="string")
      links[friend.linkId]=friend.code;
  }
  if(!Object.keys(links).length)return;
  const now=Date.now();
  const seat:Seat={generation,uid:c.uid,binding:c.binding,links,code:String(result.code),
    fee:Number(result.entryFee??0),left:Number(result.gamesLeft),seen:now,
    until:Math.min(now+35000,Number(result.gamesResetAt))};
  const response=await send(c,"register",{},seat);
  if(response.frame)result.lobbyV1=true;
}

// No client-provided match, price, side or player identifier enters this transaction.
async function start(c:LobbyContext,db:FirestoreRestClient,g:Offer){
  const {members}=g;
  const side=members.indexOf(c.uid);
  if(side<0||g.bindings[side]!==c.binding||!g.locked||!g.joined)invalid();
  const pair=await sha256Hex(members.join(":"));
  const path="rivals_matches/"+pair;
  // Lobby control limits were applied inside the coordinator. Prefetch only start documents.
  db.startWithReads?.(()=>members.flatMap(u=>["users/"+u,"device_sessions/"+u]));
  return db.runTransaction(async tx=>{
    const [a,b,sa,sb,linkDoc,pending,playing,da,dbb]=await tx.getAll(
      ...members.map(u=>"users/"+u),...members.map(u=>"device_sessions/"+u),
      "rivals_links/"+pair,"rivals_invites/"+pair,path,...members.map(u=>"rivals_directory/"+u));
    const link=linkDoc.data();
    if(!link?.accepted||link.id!==g.link||!Array.isArray(link.prefs)||
       link.prefs.some((p:any)=>p.blocked)||playing.exists||Number(pending.data()?.expires)>Date.now())invalid();
    if([a,b].some(doc=>!doc.exists||doc.data()?.deletingAccount)||
      [sa,sb].some((doc,i)=>!g.sessions[i]||doc.data()?.generation!==g.sessions[i]))invalid();
    const others:string[]=[];
    for(const [i,row] of [da,dbb].entries()){
      const d=row.data();
      if(d?.code!==g.codes[i]||!Array.isArray(d?.peers)||d.peers.length>8||
         !d.peers.some((p:any)=>p.uid===members[1-i]&&p.code===g.codes[1-i]))invalid();
      for(const peer of d.peers){
        if(peer.uid===members[1-i])continue;
        const key=await sha256Hex([members[i],peer.uid].sort().join(":"));
        others.push("rivals_matches/"+key,"rivals_invites/"+key);
      }
      if(c.limits)await enforceLimit(tx,members[i],"rivals");
    }
    if(c.emergency)await guardFeature(tx,"rivals");
    if(others.length && (await tx.getAll(...others)).some((d,i)=>i%2?
      Number(d.data()?.expires)>Date.now():d.exists))invalid("Finish your existing duel first.");
    const now=Date.now();
    if(g.expires<=now||g.ready.some(t=>t<=now))invalid("Ready expired. Try again.");
    const counts=await checkGames(tx,members,now,true);
    const game:Match & {participants:string[]}={...startMatch(g,now),participants:members,
      roomV1:true,xpOnly:true,rewards:c.rewards && g.rewardClients?.every(Boolean)===true};
    if(c.paid)bookEntries(tx,game,[a,b],counts,g.quotes??[],now);
    tx.create(path,game);
    const status=await Promise.all(members.map(uid=>gameStatus(tx,uid,now,true)));
    return {game,status};
  },{contentionBackoff:true});
}

export async function lobbyAction(c:LobbyContext,db:FirestoreRestClient,data:DocData):Promise<DocData|undefined>{
  const action=String(data.action);
  if(!["invite","join","ready","cancel","state"].includes(action)||data.liveId)return;
  if(action==="state"&&!data.lobbyOpen)return;
  const fields=["id","code","linkId","mode","level","format","seconds","readyWithAction","entryFee",
    "entryVersion","rewardVersion","frameId","forceRefresh"];
  const payload=Object.fromEntries(fields.map(k=>[k,data[k]]));
  if(JSON.stringify(payload).length>1200)invalid();
  const reply=await send(c,action,payload);
  if(reply.error)invalid(reply.error);
  if(reply.fallback)return;
  if(!reply.start)return reply.frame;
  const g=reply.start;
  try{
    const {game,status}=await start(c,db,g);
    const frames=await Promise.all(g.members.map(async(_,side)=>{
      const response=await roomCall(c.rooms,{game,side},{action:"admit",binding:g.bindings[side]});
      if(!response.ok)throw new ApiError("unavailable","Reconnect to the duel.");
      const frame=await response.json<DocData>();
      delete frame.liveOnly;
      return {...frame,...status[side],enabled:true,roomV1:true,lobbyFrame:true,
        opponent:g.codes[1-side],frameLink:g.link,sentAt:Date.now(),
        ...(c.paid?{extraFee,entryFee:price(10-status[side].gamesLeft)}:{})};
    }));
    const side=g.members.indexOf(c.uid);
    await send(c,"publish",{id:g.id,end:game.end,frame:frames[1-side]});
    return frames[side];
  }catch(error){
    await send(c,"abort",{id:g.id}).catch(()=>{});
    throw error;
  }
}

export type PeerReceipt={peer:string;link:string;generation:string;frame:DocData};
// The coordinator receives receipts only after Firestore accepts the settlement.
// A timeout, lost lease, device replacement or a cold lobby falls back to Firestore.
export async function finishLobby(c:LobbyContext,id:string):Promise<DocData|undefined>{
  for(const backoff of [0,160,320,640]){
    if(backoff)await new Promise(resolve=>setTimeout(resolve,backoff));
    const {frame}=await send(c,"finish",{id});
    if(!frame?.wait)return frame;
  }
}
export async function shareReceipt(c:LobbyContext,self:DocData,receipt:PeerReceipt){
  const res=await send(c,"settled",{...receipt,id:self.id,self:{gamesLeft:self.gamesLeft,
    gamesResetAt:self.gamesResetAt,entryFee:self.entryFee}});
  if(res.frame)self.lobbyV1=true;
}
