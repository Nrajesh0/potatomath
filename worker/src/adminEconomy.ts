import { storeAction } from "./storeControl";
import {sha256Hex} from "./catalog";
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
  if(!data)return {revision:0,perAccount:true,day:caps,month:monthly};
  if(!Number.isSafeInteger(data.revision)||Number(data.revision)<1)throw Error("Daily limit");
  return {revision:Number(data.revision),perAccount:data.perAccount===true,day:values(data.day,caps),month:values(data.month,monthly)};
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
export async function reserve(tx:FirestoreTx,day:number,coins:number,gems:number,grants=1,standardOffer=false){
  const policy=await limits(tx);
  // Only the validated gift/code handler opts in. Never take this flag from
  // a campaign request. Every campaign still consumes one approval slot.
  const individual=standardOffer && policy.perAccount;
  const delta=values(individual?{grants,coins:0,gems:0}:{grants,coins,gems},caps);
  const today=values((await tx.get(daily(day))).data()??empty,caps);
  // Prior reservations can exceed a subsequently lowered currency cap.
  // A per-account offer adds no currency reservation, only an approval.
  const next=values(plus(today,delta),individual?{...caps,grants:policy.day.grants}:policy.day);
  if(policy.revision>0){
    const usage=await totals(tx,day);
    if(keys.some(k=>delta[k]>0&&usage.month[k]+delta[k]>policy.month[k]))throw Error("Monthly limit");
  }
  tx.set(daily(day),next);
}

export async function economyAction(tx:FirestoreTx,b:any){
  if(["storeRead","storeSave","storeRollback"].includes(b?.action)) return storeAction(tx,b);
  if(b?.action==="inventory"||b?.action==="retire"){
    if(!["gift","code"].includes(b.kind))throw Error("Conflict");
    const collection=b.kind==="gift"?"global_gifts":"redeem_codes";
    const valid=(v:unknown)=>typeof v==="string"&&/^[a-zA-Z0-9_-]{1,64}$/.test(v);
    if(b.action==="inventory"){
      if(b.after!==undefined&&!valid(b.after))throw Error("Conflict");
      const docs=await tx.query(collection,[{field:"enabled",op:"EQUAL",value:true}],26,[],b.after);
      const rows=await Promise.all(docs.slice(0,25).map(async d=>{
        const row=d.data()!;
        const capped=Number.isSafeInteger(row.maxClaims)&&Number(row.maxClaims)>0;
        return {id:d.id,capped,expiresAt:Number.isSafeInteger(row.expiresAt)?row.expiresAt:null,
          limit:capped?row.maxClaims:null,claims:Number.isSafeInteger(row.claimedCount)?row.claimedCount:null,
          stamp:!capped&&valid(d.id)&&!row.series?await sha256Hex(JSON.stringify(row)):null};
      }));
      return {rows,next:docs.length>25?docs[24].id:null};
    }
    if(!valid(b.id))throw Error("Conflict");
    const path=collection+"/"+b.id,log="admin_offers/"+b.kind+"_"+b.id;
    const [doc,offer]=await tx.getAll(path,log);
    const row=doc.data();
    if(!row||row.enabled!==true||row.series||Number(row.maxClaims)>0||
      await sha256Hex(JSON.stringify(row))!==b.stamp)throw Error("Conflict");
    tx.update(path,{enabled:false});
    if(offer.exists)tx.update(log,{enabled:false,stopped:Date.now()});
    return {ok:true};
  }
  const at=Date.now(),day=Math.floor(at/dayMs);
  const current=await limits(tx);
  const spent=await totals(tx,day);
  if(b?.action==="read")return {at,day,spent,current,caps,monthly};
  if(b?.action!=="save"||current.revision!==b.revision||day!==b.date||
    typeof b.operation!=="string"||!/^[a-f0-9-]{36}$/.test(b.operation))throw Error("Conflict");
  if(b.perAccount!==undefined && typeof b.perAccount!=="boolean")throw Error("Conflict");
  const next={revision:current.revision+1,perAccount:b.perAccount??false,day:values(b.day,caps),month:values(b.month,monthly)};
  tx.set(path,next);
  tx.create("admin_issuance_log/"+b.operation,{at,before:current,after:next,spent});
  return {ok:true};
}
