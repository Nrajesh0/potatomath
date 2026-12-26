import type { FirestoreTx, DocData } from "./firestoreRest";
import { ApiError } from "./googleAuth";

export const scopes={ranked:"Ranked challenges and League scoring",rivals:"New Rivals connections and matches",codes:"Reward code redemption"};
export type Scope=keyof typeof scopes;
export const limitsPath=(uid:string)=>"users/"+uid+"/admin_support/restrictions";
export const limitsHealth="admin_health/player_limits";

export function scopeFor(route:string,data:DocData):Scope|undefined{
  if(route==="rivals"&&["invite","join","add","accept"].includes(String(data.action)))return "rivals";
  if(route==="startLeaderboardChallenge"||route==="publishWeeklyLeaderboard"||
    route==="potatoLeague"&&["join","rename"].includes(String(data.action)))return "ranked";
  if(route==="redeemCode"||route==="developerCode")return "codes";
}

export function readLimits(raw?:DocData){
  const until=(k:Scope)=>Number.isSafeInteger(raw?.[k])?Number(raw?.[k]):0;
  return {ranked:until("ranked"),rivals:until("rivals"),codes:until("codes")};
}
export async function enforceLimit(tx:FirestoreTx,uid:string,scope:Scope){
  const until=readLimits((await tx.get(limitsPath(uid))).data())[scope];
  if(until>Date.now())throw new ApiError("permission-denied","This feature is restricted. Contact support for a review.");
}

export async function updateLimits(tx:FirestoreTx,uid:string,b:any){
  const [status,current]=await tx.getAll(limitsHealth,limitsPath(uid));
  const now=Date.now(),age=now-Number(status.data()?.at);
  if(!(age>=0&&age<900000)||typeof b.scope!=="string"||!Object.hasOwn(scopes,b.scope))throw Error("Conflict");
  const scope=b.scope as Scope;
  const before=readLimits(current.data());
  const lift=b.action==="lift";
  if(lift?before[scope]<=now:before[scope]>now||![1,7,30].includes(b.days))throw Error("Conflict");
  const after={...before,[scope]:lift?0:now+b.days*86400000};
  tx.set(limitsPath(uid),after);
  return {before,after};
}
