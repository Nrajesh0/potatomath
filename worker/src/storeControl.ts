import type { DocData, FirestoreTx, FirestoreRestClient } from "./firestoreRest";
import { PACK_REWARDS } from "./catalog";

// Reuse the existing bounded Play health read. The scanner writes progress
// transactionally and preserves the independently revisioned owner fields.
export const STORE_PATH = "billing_jobs/voided_play_purchases";
const original: Record<string,string> = {
  pack_bundle_starter:"Starter Pack", pack_gems_starter:"Spark Pouch",
  pack_gems_scholar:"Prism Satchel", pack_gems_sovereign:"Sovereign Vault",
  pack_coins_treasury:"Coin Treasury"
};
const ids = () => Object.keys(PACK_REWARDS);
function defaults(id:string) {
  return {id, title:original[id] ?? id, visible:Object.hasOwn(original,id),
    featured:false, starts:0, ends:0};
}
type Catalog = { paused:boolean; message:string; rows:ReturnType<typeof defaults>[] };
function validate(raw:any):Catalog {
  const validText = (v:unknown,max:number) => typeof v==="string" && v.length<=max &&
    !/[\x00-\x1f<>\u202a-\u202e\u2066-\u2069]/.test(v);
  if(typeof raw?.paused!=="boolean" || !validText(raw.message,120) ||
      !Array.isArray(raw.rows) || raw.rows.length>20 || ids().length>20) throw Error("Invalid store");
  const seen = new Set<string>();
  const rows = raw.rows.map((r:any)=>{
    if(typeof r?.id!=="string" || !/^pack_[a-z0-9_]{1,40}$/.test(r.id) || !Object.hasOwn(PACK_REWARDS,r.id) || seen.has(r.id) ||
       !validText(r.title,48) || !r.title.trim() || typeof r.visible!=="boolean" ||
       typeof r.featured!=="boolean" ||
       ![r.starts,r.ends].every(t=>Number.isSafeInteger(t)&&t>=0&&t<4102444800000) ||
       (r.ends && r.ends<=r.starts)) throw Error("Invalid pack");
    seen.add(r.id);
    return {id:r.id,title:r.title.trim(),visible:r.visible,featured:r.featured,starts:r.starts,ends:r.ends};
  });
  for(const id of ids()) if(!seen.has(id)) rows.push({...defaults(id),visible:false});
  return {paused:raw.paused,message:raw.message.trim(),rows};
}
function current(doc:DocData):Catalog {
  return validate(doc.store===undefined ? {paused:false,message:"",rows:ids().map(defaults)} : doc.store);
}
export function storefront(doc:DocData={}, now=Date.now()){
  try {
    const c=current(doc);
    const outage=Number(doc.verificationUntil??0);
    const paused=c.paused || !Number.isSafeInteger(outage) || outage>now;
    return {paused, message:paused && c.paused ? c.message : "",
      revision:Number(doc.storeRevision??0),
      packs:c.rows.filter(r=>r.visible && r.starts<=now && (!r.ends||now<r.ends))
        .map(r=>({id:r.id,title:r.title,featured:r.featured,...PACK_REWARDS[r.id]}))};
  } catch {
    return {paused:true,message:"",revision:-1,packs:[]};
  }
}
export async function storeAction(tx:FirestoreTx,b:any){
  const doc=(await tx.get(STORE_PATH)).data()??{};
  const revision=Number(doc.storeRevision??0);
  const config=current(doc);
  if(b.action==="storeRead") return {revision,config,rewards:PACK_REWARDS,
    previous:doc.storePrevious??null,verificationUntil:Number(doc.verificationUntil??0)};
  if(b.revision!==revision || !Number.isSafeInteger(revision))throw Error("Conflict");
  const next=b.action==="storeRollback"?validate(doc.storePrevious):validate(b.config);
  if(b.action!=="storeRollback" && (b.action!=="storeSave" || b.config.rows.length!==ids().length))
    throw Error("Invalid store action");
  tx.set(STORE_PATH,{store:next,storePrevious:config,storeRevision:revision+1},{merge:true});
  return {revision:revision+1};
}

// Only service failures trip the breaker. Invalid receipts and account
// mismatches must never let a buyer disable checkout for other players.
export async function pauseVerification(db:FirestoreRestClient){
  const now=Date.now();
  await db.runTransaction(async tx=>{
    const doc=(await tx.get(STORE_PATH)).data();
    if(doc && !(Number(doc.verificationUntil)>now))
      tx.set(STORE_PATH,{verificationUntil:now+5*60_000},{merge:true});
  });
}
