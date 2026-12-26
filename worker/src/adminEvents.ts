import {reserve} from "./adminEconomy";
import type {FirestoreTx} from "./firestoreRest";

const day=86400000;
const campaign=(id:string)=>"admin_series/"+id;
const gift=(id:string)=>"global_gifts/"+id;
const offer=(id:string)=>"admin_offers/gift_"+id;
const validText=(v:unknown,max:number)=>typeof v==="string"&&v.trim().length>0&&v.length<=max&&!/[\u0000-\u001f\u202a-\u202e\u2066-\u2069]/.test(v);
function ids(id:string,days:number){
  if(!Number.isInteger(days)||days<2||days>7)throw Error("Conflict");
  return Array.from({length:days},(_,i)=>id+"-D"+(i+1));
}

export async function seriesAction(tx:FirestoreTx,b:any){
  const now=Date.now();
  if(b?.action==="list"){
    const events=await tx.query("admin_series",[],30,["created"]);
    return {events:events.map(row=>{
      const e=row.data()!;
      return {id:row.id,title:e.title,startsAt:e.startsAt,days:e.days,stopped:e.stopped??null};
    })};
  }
  if(typeof b?.id!=="string"||!/^[A-Z0-9-]{4,20}$/.test(b.id)||/^(DEV-|GETLIMITED|TESTGEMS|FRENCHFRIES|GETALLMASCOTS|GETFREYA)/.test(b.id))throw Error("Conflict");
  const id=b.id,doc=await tx.get(campaign(id)),saved=doc.data();
  if(b.action==="status"||b.action==="stop"){
    if(!saved)throw Error("Conflict");
    const keys=ids(id,Number(saved.days));
    const records=await tx.getAll(...keys.flatMap(k=>[gift(k),offer(k)]));
    const rows=keys.map((key,i)=>{
      const g=records[2*i].data(),o=records[2*i+1].data();
      if(!g||!o||g.series!==id||o.series!==id||!Number.isSafeInteger(g.claimedCount))throw Error("Conflict");
      return {id:key,claims:g.claimedCount,limit:g.maxClaims,enabled:g.enabled===true,startsAt:g.startsAt,expiresAt:g.expiresAt};
    });
    if(b.action==="status")return {rows,coins:saved.coins,gems:saved.gems,stopped:!!saved.stopped};
    if(saved.stopped)throw Error("Conflict");
    for(const row of rows)if(row.enabled){
      tx.update(gift(row.id),{enabled:false});
      tx.update(offer(row.id),{enabled:false,stopped:now});
    }
    tx.update(campaign(id),{stopped:now});
    return {ok:true};
  }
  const {title,message,startsAt,days,coins,gems,maxClaims,audience}=b;
  if(b.action!=="create"||doc.exists||!validText(title,60)||!validText(message,400)||
    ![startsAt,coins,gems,maxClaims].every(Number.isSafeInteger)||startsAt<now-300000||startsAt>now+365*day||
    coins<0||gems<0||coins>5000||gems>250||coins+gems===0||maxClaims<1||maxClaims>1000000||
    !["all","testers","existing","new"].includes(audience))throw Error("Conflict");
  const keys=ids(id,days);
  if((await tx.getAll(...keys.flatMap(k=>[gift(k),offer(k)]))).some(d=>d.exists))throw Error("Conflict");
  const active=await tx.query("global_gifts",[{field:"enabled",op:"EQUAL",value:true}],51);
  const ended=active.filter(g=>Number(g.data()?.expiresAt)>0&&Number(g.data()?.expiresAt)<=now);
  if(active.length>50||active.length-ended.length+days>50)throw Error("Capacity");
  const logs=ended.length?await tx.getAll(...ended.map(g=>offer(g.id))):[];
  await reserve(tx,Math.floor(now/day),coins*maxClaims*days,gems*maxClaims*days,days);
  ended.forEach((g,i)=>{
    tx.update(g.path,{enabled:false});
    if(logs[i].exists)tx.update(offer(g.id),{enabled:false,archivedAt:now});
  });
  tx.create(campaign(id),{title,message,startsAt,days,coins,gems,maxClaims,audience,created:now});
  keys.forEach((key,i)=>{
    const row={series:id,enabled:true,coins,gems,audience,cutoff:startsAt,maxClaims,
      startsAt:startsAt+i*day,expiresAt:startsAt+(i+1)*day,title:title+" · "+(i+1)+"/"+days,message};
    tx.create(gift(key),{...row,delivery:"claim",claimedCount:0});
    tx.create(offer(key),{...row,kind:"gift",id:key,created:now});
  });
  return {ok:true};
}
