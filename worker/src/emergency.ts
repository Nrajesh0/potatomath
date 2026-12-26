import type { FirestoreTx, DocData } from "./firestoreRest";
import { ApiError } from "./googleAuth";

export const switches={
  gifts:"Gift claims",codes:"Public codes",testing:"Developer codes",
  rivals:"Rivals invitations and joins",league:"New League memberships",
  challenges:"New ranked challenges",submissions:"Weekly score submissions"
};
type Feature=keyof typeof switches;
const features=Object.keys(switches) as Feature[];
const path="live_config/emergency";
export const heartbeat="admin_health/controls";
export function featureFor(route:string,data:DocData):Feature|undefined{
  switch(route){
    case "giftInbox":return data.claimId!==undefined?"gifts":undefined;
    case "redeemCode":return "codes";
    case "developerCode":return "testing";
    case "rivals":return data.action==="invite"||data.action==="join"?"rivals":undefined;
    case "potatoLeague":return data.action==="join"?"league":undefined;
    case "startLeaderboardChallenge":return "challenges";
    case "publishWeeklyLeaderboard":return "submissions";
  }
}
function read(value?:DocData){
  if(!value)return {revision:0,paused:[] as Feature[]};
  if(!Number.isSafeInteger(value.revision)||Number(value.revision)<1||
     !Array.isArray(value.paused)||value.paused.some(k=>!features.includes(k)))throw Error("Invalid controls");
  return {revision:Number(value.revision),paused:value.paused as Feature[]};
}
export async function isPaused(tx:FirestoreTx,k:Feature){
  return read((await tx.get(path)).data()).paused.includes(k);
}
export async function guardFeature(tx:FirestoreTx,k:Feature){
  if(await isPaused(tx,k))throw new ApiError("unavailable","Temporarily paused. Please try again later.");
}
export async function emergencyState(tx:FirestoreTx){
  const [config,status]=await tx.getAll(path,heartbeat);
  const last=Number(status.data()?.at);
  const age=Date.now()-last;
  return {...read(config.data()),ready:age>=0&&age<15*60000,last:Number.isSafeInteger(last)?last:null,labels:switches};
}
export async function setEmergency(tx:FirestoreTx,b:any){
  if(!b||!Object.hasOwn(switches,b.key)||typeof b.key!=="string"||typeof b.pause!=="boolean"||
    !["Incident","Maintenance","Review complete"].includes(b.reason)||
    !/^[0-9a-f-]{36}$/.test(b.operation)||typeof b.operation!=="string")throw Error("Invalid operation");
  const current=await emergencyState(tx);
  if(!current.ready||current.revision!==b.revision||current.paused.includes(b.key)===b.pause)throw Error("Conflict");
  const paused=features.filter(k=>k===b.key?b.pause:current.paused.includes(k));
  const revision=current.revision+1;
  const at=Date.now();
  tx.create("admin_emergency_log/"+b.operation,{at,revision,reason:b.reason,before:current.paused,after:paused});
  tx.set(path,{at,revision,paused});
  return {ok:true,revision};
}
