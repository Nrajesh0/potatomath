import type { FirestoreRestClient, DocData } from "./firestoreRest";
import { describeReward } from "./rewardReceipts";
import { PACK_REWARDS } from "./catalog";

const amount=(v:unknown)=>typeof v==="number"&&Number.isSafeInteger(v)&&v>=0?v:null;
const website=["/","/privacy-policy","/terms","/delete-account","/sitemap.xml","/blog"];
export async function websiteChecks(){
  return Promise.all(website.map(async path=>{
    try{
      const res=await fetch("https://potatomath.net"+path,{method:"HEAD",redirect:"manual",signal:AbortSignal.timeout(5000)});
      return {path,status:res.status};
    }catch{return {path,status:null}}
  }));
}

export async function insights(db:FirestoreRestClient){
  // Separate reads. No user enumeration, persistent metrics, or background polling.
  const metrics=await Promise.all([
    ["Cloud profiles",db.countCollection("users")],
    ["Profiles in deletion",db.countCollection("users",{field:"deletingAccount",op:"EQUAL",value:true})],
    ["Spending conflicts",db.countCollection("users",{field:"pendingSpendConflict",op:"EQUAL",value:true})],
    ["Profiles with held coins",db.countCollection("users",{field:"heldCoins",op:"GREATER_THAN",value:0})],
    ["Profiles with held gems",db.countCollection("users",{field:"heldGems",op:"GREATER_THAN",value:0})],
    ["Pending safety reviews",db.countCollection("player_safety",{field:"pending",op:"EQUAL",value:true},true)],
    ["Purchase token records",db.countCollection("play_purchase_tokens")],
    ["Fully refunded records",db.countCollection("play_purchase_tokens",{field:"refunded",op:"EQUAL",value:true})],
    ["Active tester records",db.countCollection("dev_testers",{field:"enabled",op:"EQUAL",value:true})]
  ].map(async ([label,query])=>{
    try{return {label,value:await query}}catch{return {label,value:null}}
  }));
  return {metrics,checkedAt:Date.now()};
}

// One replaceable aggregate per UTC day in a bounded ring. Never store account IDs.
export async function snapshot(db:FirestoreRestClient){
  const current=await insights(db);
  const day=Math.floor(current.checkedAt/86400000);
  const path="admin_insights/day_"+(day%90);
  const values=current.metrics.map(m=>amount(m.value));
  if(values.every(v=>v===null))throw Error("Unavailable");
  await db.runTransaction(async tx=>{
    const old=(await tx.get(path)).data();
    if(old&&Number(old.checkedAt)>=current.checkedAt)throw Error("Conflict");
    tx.set(path,{day,checkedAt:current.checkedAt,values});
  });
  return {ok:true};
}
export async function history(db:FirestoreRestClient){
  const today=Math.floor(Date.now()/86400000);
  const docs=await db.batchGet(Array.from({length:90},(_,i)=>"admin_insights/day_"+((today-i)%90)));
  return docs.flatMap(d=>{
    const v=d.data();
    if(!v||typeof v.day!=="number"||!Number.isSafeInteger(v.day)||v.day>today||v.day<=today-90||
      !Array.isArray(v.values)||!amount(v.checkedAt)||Math.floor(Number(v.checkedAt)/86400000)!==v.day)return [];
    return [{day:v.day,checkedAt:v.checkedAt,values:v.values.slice(0,9).map(amount)}];
  }).sort((a,b)=>b.day-a.day);
}

function walletTotals(p:DocData){
  return ["earned","purchased","spent"].map(category=>({
    category,coins:amount(p[category+"Coins"]),gems:amount(p[category+"Gems"])
  }));
}

export async function accountHistory(db:FirestoreRestClient,uid:string){
  if(!/^[a-zA-Z0-9_-]{1,128}$/.test(uid))throw Error("Invalid account");
  const user="users/"+uid;
  const [profile,orders,events,actions,retries]=await Promise.all([
    db.getDoc(user),db.queryCollection(user+"/receipts",[],10,undefined,["verifiedAt"]),
    db.queryCollection(user+"/currency_events",[],20,undefined,["recordedAt"]),
    db.queryCollection(user+"/admin_support",[],11,undefined,["at"]),
    db.queryCollection("play_refund_retry_jobs",[{field:"userId",op:"EQUAL",value:uid}],21)
  ]);
  const p=profile.data();
  if(!p||p.deletingAccount)throw Error("Conflict");
  const olderHeld=p.heldCoins||p.heldGems?await db.queryCollection(user+"/currency_events",[{field:"syncStatus",op:"EQUAL",value:"HELD"}],20):[];
  const waiting=p.rewardQueued?await db.queryCollection(user+"/currency_events",[{field:"rewardPending",op:"EQUAL",value:true}],15):[];
  const timeline=new Map([...events,...olderHeld,...waiting].map(doc=>[doc.id,doc]));
  const jobs=orders.flatMap(d=>/^[a-f0-9]{64}$/.test(d.id)?["play_delivery_jobs/"+d.id]:[]);
  const statuses=jobs.length?await db.batchGet(jobs):[];
  const jobSet=new Set(statuses.filter(d=>d.exists).map(d=>d.path));
  return {
    totals:walletTotals(p),
    payments:orders.map(doc=>{
      const d=doc.data()??{};
      const product=typeof d.productId==="string"&&Object.hasOwn(PACK_REWARDS,d.productId)?d.productId:"Other pack";
      return {product,at:amount(d.verifiedAt),quantity:amount(d.quantity),refunded:amount(d.refundedQuantity),
        full:d.refunded===true,delivery:jobSet.has("play_delivery_jobs/"+doc.id),
        retry:retries.some(r=>r.data()?.tokenHash===doc.id)?true:retries.length===21?null:false};
    }),
    events:await Promise.all([...timeline.values()].map(async doc=>{
      const d=doc.data()??{};
      const row=await describeReward(d,doc.path||user+"/currency_events/"+doc.id);
      return {...row,status:row.state};
    })),
    cases:actions.filter(d=>d.id!=="current").slice(0,10).map(d=>{
      const v=d.data()??{};
      const action=["open","resolve","hide","restore","dismiss","tester","recover","grant","revoke","restrict","lift"].find(k=>k===v.action);
      return {action:action??"Review",revision:amount(v.revision),at:amount(v.at)};
    })
  };
}
