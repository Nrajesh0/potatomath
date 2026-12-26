import type { FirestoreTx } from "./firestoreRest";

const path="live_config/issuance_limits";
const dayMs=86400000;
const caps={grants:10,coins:1000000,gems:50000};
const monthly={grants:310,coins:31000000,gems:1550000};
type Amounts=typeof caps;
const keys=Object.keys(caps) as (keyof Amounts)[];
function values(raw:unknown,max:Amounts):Amounts{
  const a=raw as Amounts;
  if(!a||!keys.every(k=>Number.isSafeInteger(a[k])&&a[k]>=0&&a[k]<=max[k]))throw Error("Daily limit");
  return {grants:a.grants,coins:a.coins,gems:a.gems};
}
function plus(a:Amounts,b:Amounts){
  return {grants:a.grants+b.grants,coins:a.coins+b.coins,gems:a.gems+b.gems};
}
const empty={grants:0,coins:0,gems:0};
const daily=(day:number)=>"admin_budgets/"+day;

async function limits(tx:FirestoreTx){
  const data=(await tx.get(path)).data();
  if(!data)return {revision:0,day:caps,month:monthly};
  if(!Number.isSafeInteger(data.revision)||Number(data.revision)<1)throw Error("Daily limit");
  return {revision:Number(data.revision),day:values(data.day,caps),month:values(data.month,monthly)};
}

async function totals(tx:FirestoreTx,day:number){
  const days=new Date(day*dayMs).getUTCDate();
  const rows=await tx.getAll(...Array.from({length:days},(_,i)=>daily(day-i)));
  if(rows.length!==days)throw Error("Daily limit");
  const spent=rows.map(r=>values(r.data()??empty,caps));
  return {today:spent[0],month:spent.reduce(plus,empty)};
}

// Every creation also reads today's record. Concurrent approvals contend on it.
// Reuse historical daily records so a mid-month cap cannot ignore prior spending.
export async function reserve(tx:FirestoreTx,day:number,coins:number,gems:number,grants=1){
  const delta=values({grants,coins,gems},caps);
  const policy=await limits(tx);
  const today=values((await tx.get(daily(day))).data()??empty,caps);
  const next=values(plus(today,delta),policy.day);
  if(policy.revision>0){
    const usage=await totals(tx,day);
    if(keys.some(k=>delta[k]>0&&usage.month[k]+delta[k]>policy.month[k]))throw Error("Monthly limit");
  }
  tx.set(daily(day),next);
}

export async function economyAction(tx:FirestoreTx,b:any){
  const at=Date.now(),day=Math.floor(at/dayMs);
  const current=await limits(tx);
  const spent=await totals(tx,day);
  if(b?.action==="read")return {at,day,spent,current,caps,monthly};
  if(b?.action!=="save"||current.revision!==b.revision||day!==b.date||
    typeof b.operation!=="string"||!/^[a-f0-9-]{36}$/.test(b.operation))throw Error("Conflict");
  const next={revision:current.revision+1,day:values(b.day,caps),month:values(b.month,monthly)};
  tx.set(path,next);
  tx.create("admin_issuance_log/"+b.operation,{at,before:current,after:next,spent});
  return {ok:true};
}
