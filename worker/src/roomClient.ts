import {ApiError} from "./googleAuth";
import type {Match} from "./rivalGame";
import type {DocData} from "./firestoreRest";

export type RoomAccess={paid?:boolean;rooms?:DurableObjectNamespace; enabled?:boolean; upgrade?:boolean};
export type Entry={game:Match;side:number};
export async function roomCall(ns:DurableObjectNamespace|undefined,entry:Entry,data:DocData) {
  if(!ns)throw new ApiError("unavailable","Room unavailable.");
  const {game:g,side}=entry;
  // Never pass player identifiers, credentials, session keys or arbitrary headers.
  const game:Match={mode:g.mode,format:g.format,seconds:g.seconds,level:g.level,
    seed:g.seed,start:g.start,end:g.end,id:g.id,left:g.left,rewards:g.rewards,runs:g.runs};
  const action=data.action;
  const input=action==="answer"?{action,index:data.index,answers:data.answers,answer:data.answer}:{action};
  const payload=encodeURIComponent(JSON.stringify({game,side,data:input}));
  if(payload.length>16384)throw new ApiError("invalid-argument","Invalid room action.");
  const headers=new Headers({"X-Room":payload});
  if(action==="connect")headers.set("Upgrade","websocket");
  return ns.get(ns.idFromName("duel-v1:"+g.id)).fetch("https://room.internal/",{headers});
}

export async function restoreRuns(game:Match,rooms?:DurableObjectNamespace){
  if(!game.roomV1)return;
  // An abandoned round has no XP; never strand its refund behind a room outage.
  if(game.left!==-1)return;
  const res=await roomCall(rooms,{game,side:0},{action:"snapshot"}).catch(()=>null);
  if(!res?.ok && (res?.status===410 || Date.now()>=game.end+300000)){
    game.voided=true;
    game.rewards=false;
    return;
  }
  if(!res?.ok)throw new ApiError("unavailable","Awaiting final score.");
  game.runs=await res.json<Match["runs"]>();
}
