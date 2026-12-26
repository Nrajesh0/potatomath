import { roster } from "./rivals";
import { sha256Hex } from "./catalog";
import { ApiError } from "./googleAuth";
import type { FirestoreRestClient, FirestoreTx, DocData } from "./firestoreRest";
import type { Env } from "./index";

const path="live_config/private_roster";
const readyPath="admin_health/private_roster";
const uidFormat=/^[a-zA-Z0-9_-]{10,128}$/;
const codeFormat=/^[1-9][0-9]{5}$/;
type Seat={uid:string;code:string};

function parse(d?:DocData){
  if(!d||!Array.isArray(d.seats)||d.seats.length>5||!Number.isSafeInteger(d.version)||
    d.seats.some(s=>!s||typeof s.uid!=="string"||!uidFormat.test(s.uid)||typeof s.code!=="string"||!codeFormat.test(s.code))||
    new Set(d.seats.map(s=>s.uid)).size!==d.seats.length||new Set(d.seats.map(s=>s.code)).size!==d.seats.length)
    throw new ApiError("unavailable","Private roster unavailable.");
  return {seats:d.seats.map(({uid,code}:Seat)=>({uid,code})),version:Number(d.version)};
}

export async function prepareRoster(db:FirestoreRestClient,env:Env,at:number){
  if(env.RIVALS_ACCESS!=="private")return;
  if(env.RIVALS_ROSTER_SOURCE==="import"){
    const ids=roster(env);
    if(ids.size<2)throw Error("Private settings unavailable");
    await db.runTransaction(async tx=>{
      if((await tx.get(path)).exists)return;
      const profiles=await tx.getAll(...[...ids.keys()].map(uid=>"users/"+uid));
      if(profiles.some(p=>!p.exists||p.data()?.deletingAccount))throw Error("Check private profiles");
      tx.create(path,{version:1,seats:[...ids].map(([uid,code])=>({uid,code}))});
    });
  }
  if(env.RIVALS_ROSTER_SOURCE==="managed")await db.setDoc(readyPath,{at});
}

export async function rosterFor(db:FirestoreRestClient,env:Env){
  if(env.RIVALS_ACCESS!=="private")return new Map<string,string>();
  if(env.RIVALS_ROSTER_SOURCE==="managed"){
    const {seats}=parse((await db.getDoc(path)).data());
    return new Map(seats.map(s=>[s.uid,s.code]));
  }
  if(env.RIVALS_ROSTER_SOURCE&&env.RIVALS_ROSTER_SOURCE!=="import")throw Error("Invalid roster source");
  return roster(env);
}

export async function checkRoster(tx:FirestoreTx,expected:Map<string,string>){
  const {seats}=parse((await tx.get(path)).data());
  if(seats.length!==expected.size||seats.some(s=>expected.get(s.uid)!==s.code))
    throw new ApiError("failed-precondition","Refresh Rivals.");
}

export async function forgetSeat(tx:FirestoreTx,uid:string){
  const doc=await tx.get(path);
  if(!doc.exists)return;
  const {seats,version}=parse(doc.data());
  if(seats.some(s=>s.uid===uid))tx.set(path,{seats:seats.filter(s=>s.uid!==uid),version:version+1});
}

export async function readRoster(tx:FirestoreTx){
  const [doc,live]=await tx.getAll(path,readyPath);
  const age=Date.now()-Number(live.data()?.at);
  return {...parse(doc.data()),ready:age>=0&&age<900000};
}

export async function editRoster(tx:FirestoreTx,b:any){
  const {seats,version,ready}=await readRoster(tx);
  if(!ready||version!==b?.version)throw Error("Conflict");
  if(typeof b.uid!=="string"||!uidFormat.test(b.uid)||typeof b.code!=="string"||!codeFormat.test(b.code)||
    typeof b.operation!=="string"||!/^[a-f0-9-]{36}$/.test(b.operation))throw Error("Invalid seat");
  const {uid,code}=b;
  let next:Seat[];
  if(b.action==="invite"){
    const profile=(await tx.get("users/"+uid)).data();
    if(!profile||profile.deletingAccount||!profile.syncVersion||seats.length>=5||
      seats.some(s=>s.uid===uid||s.code===code))throw Error("Conflict");
    next=[...seats,{uid,code}];
  }else if(b.action==="remove"){
    if(!seats.some(s=>s.uid===uid&&s.code===code))throw Error("Conflict");
    const peers=seats.filter(s=>s.uid!==uid);
    const pairs=await Promise.all(peers.map(s=>sha256Hex([s.uid,uid].sort().join(":"))));
    if(pairs.length){
      const docs=await tx.getAll(...pairs.flatMap(id=>["rivals_matches/"+id,"rivals_invites/"+id]));
      if(docs.some((d,i)=>i%2===0?d.exists:Number(d.data()?.expires)>Date.now()))throw Error("Conflict");
    }
    next=peers;
  }else throw Error("Invalid action");
  tx.set(path,{seats:next,version:version+1});
  tx.create("admin_roster_log/"+b.operation,{at:Date.now(),action:b.action,version:version+1,before:seats.length,after:next.length});
  return {ok:true};
}
