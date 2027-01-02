import { generateRegistrationOptions, generateAuthenticationOptions, verifyRegistrationResponse,
  verifyAuthenticationResponse } from "@simplewebauthn/server";
import type { FirestoreRestClient, FirestoreTx } from "./firestoreRest";
import type { Env } from "./index";

const securityPath="admin_security/owner";
const idle=900000;
type Key={id:string;publicKey:string;counter:number;created:number};
type State={uid:string;keys:Key[];session?:string;last?:number;locked?:boolean;
  issued?:{challenge:string;scope:string;expires:number};window?:number;attempts?:number};
export class Denied extends Error {
  constructor(readonly reason:"owner_changed"|"locked"|"security_check"="security_check"){super();}
}
function check(ok:unknown):asserts ok { if(!ok)throw new Denied(); }
function encode(bytes:Uint8Array){return btoa(String.fromCharCode(...bytes));}
async function hash(value:string){
  return encode(new Uint8Array(await crypto.subtle.digest("SHA-256",new TextEncoder().encode(value))));
}
export async function firebaseActive(env:Env,authTime:number,access:()=>Promise<string>,fail:(reason:string,status?:number)=>false=()=>false){
  let stage="service_token";
  try {
    const token=await access();
    stage="lookup_transport";
    const response=await fetch("https://identitytoolkit.googleapis.com/v1/projects/"+env.FIREBASE_PROJECT_ID+"/accounts:lookup",{
      // The pinned Workers runtime rejects redirect: "error" before sending.
      // Never forward the bearer token. The response.ok check rejects all 3xx.
      method:"POST",redirect:"manual",headers:{Authorization:"Bearer "+token,"Content-Type":"application/json"},
      body:JSON.stringify({localId:[env.ADMIN_UID]})
    });
    if(!response.ok)return fail("firebase_lookup",response.status);
    stage="lookup_response";
    const user=(await response.json<{users?:{disabled?:boolean;localId:string;validSince:string;email:string;emailVerified:boolean}[]}>()).users?.[0];
    if(!user)return fail("user_missing");
    if(user.disabled)return fail("user_disabled");
    if(user.localId!==env.ADMIN_UID)return fail("lookup_uid");
    if(user.emailVerified!==true)return fail("lookup_unverified");
    if(user.email?.toLowerCase()!==env.ADMIN_EMAIL?.toLowerCase())return fail("lookup_email");
    if(!(Number(user.validSince)<=authTime))return fail("revoked_or_missing_timestamp");
    return true;
  }catch{return fail(stage);}
}

const bucket=new Map<string,{at:number;count:number}>();
export function limited(ip:string,now=Date.now()){
  let slot=bucket.get(ip);
  if(!slot||now-slot.at>=60000){
    if(bucket.size>=2048)bucket.delete(bucket.keys().next().value!);
    slot={at:now,count:0};bucket.set(ip,slot);
  }
  return ++slot.count>60;
}
const headPath="admin_security/activity_head";
type Head={sequence:number;digest:string};
type Entry=Head&{previous:string;at:number;uid:string;action:string;key:string;operation:string};

async function fingerprint(e:Omit<Entry,"digest">){
  return hash(JSON.stringify([e.sequence,e.previous,e.at,e.uid,e.action,e.key,e.operation]));
}
async function head(tx:FirestoreTx):Promise<Head>{
  const doc=await tx.get(headPath);
  if(!doc.exists)return {sequence:0,digest:""};
  const v=doc.data() as Head;
  check(Number.isSafeInteger(v.sequence)&&v.sequence>=1&&typeof v.digest==="string"&&v.digest.length===44);
  return v;
}
export async function audit(tx:FirestoreTx,s:Pick<State,"uid">,action:string,key="",operation=""){
  const previous=await head(tx);
  const entry={sequence:previous.sequence+1,previous:previous.digest,at:Date.now(),uid:s.uid,
    action,key:key.slice(-8),operation};
  const digest=await fingerprint(entry);
  tx.create("admin_activity/record_"+entry.sequence,{...entry,digest});
  tx.set(headPath,{sequence:entry.sequence,digest});
}
// Each checkpoint covers up to 100 more records, including the prior anchor.
export async function advanceCheckpoint(tx:FirestoreTx,prior:Head){
  const latest=await head(tx);
  check(latest.sequence>=prior.sequence);
  const sequence=Math.min(latest.sequence,prior.sequence+100);
  const first=Math.max(1,prior.sequence);
  const paths=Array.from({length:sequence-first+1},(_,i)=>"admin_activity/record_"+(first+i));
  const rows=paths.length?await tx.getAll(...paths):[];
  check(rows.length===paths.length);
  let digest=prior.digest;
  for(const [i,doc] of rows.entries()){
    const row=doc.data() as Entry|undefined;
    check(row&&row.sequence===first+i&&row.digest===await fingerprint(row));
    check(row.sequence===prior.sequence?row.digest===digest:row.previous===digest);
    digest=row.digest;
  }
  if(sequence===latest.sequence)check(digest===latest.digest);
  return {sequence,digest,remaining:latest.sequence-sequence};
}

export async function verifyRecent(tx:FirestoreTx){
  const latest=await head(tx);
  const count=Math.min(30,latest.sequence);
  if(!count)return {...latest,count};
  const docs=await tx.getAll(...Array.from({length:count},(_,i)=>"admin_activity/record_"+(latest.sequence-i)));
  let expected=latest.digest;
  for(const [i,doc] of docs.entries()){
    const row=doc.data() as Entry|undefined;
    if(!row||row.sequence!==latest.sequence-i||row.digest!==expected||await fingerprint(row)!==expected)
      throw Error("Activity verification failed");
    expected=row.previous;
  }
  if(count===latest.sequence&&expected!=="")throw Error("Activity verification failed");
  return {...latest,count};
}
function active(s:State,session:string){
  check(session && s.session===session && s.last && Date.now()-s.last<idle);
}
async function state(tx:FirestoreTx,env:Env):Promise<State>{
  const doc=(await tx.get(securityPath)).data();
  const s=doc?doc as State:{uid:env.ADMIN_UID!,keys:[]};
  if(s.uid!==env.ADMIN_UID)throw new Denied("owner_changed");
  if(s.locked||env.ADMIN_LOCKDOWN==="true")throw new Denied("locked");
  return s;
}
export async function sessionHash(req:Request){
  const token=req.headers.get("X-Session");
  return token?hash(JSON.stringify([token,req.headers.get("Authorization")])):"";
}
export async function sessionInfo(db:FirestoreRestClient,env:Env,session:string){
  return db.runTransaction(async tx=>{
    const s=await state(tx,env);
    active(s,session);
    tx.update(securityPath,{last:Date.now()});
    return {keys:s.keys.map(k=>({id:k.id,created:k.created}))};
  });
}
async function scope(action:string,body:unknown,session:string,req:Request){
  return hash(JSON.stringify([action,body,session,req.headers.get("Authorization")]));
}
export async function security(db:FirestoreRestClient,env:Env,req:Request,b:any,write?:(tx:FirestoreTx)=>Promise<unknown>){
  const session=await sessionHash(req);
  const rpID=env.ADMIN_HOST!;
  const origin="https://"+rpID;
  if(b.op==="touch")return sessionInfo(db,env,session);
  if(b.op==="logout")return db.runTransaction(async tx=>{
    const s=await state(tx,env);
    check(session && session===s.session);
    tx.update(securityPath,{session:"",last:0,issued:null});
    await audit(tx,s,"Signed out");
    return {ok:true};
  });
  // Commit the attempt counter even if a later check rejects a credential.
  const count=await db.runTransaction(async tx=>{
    const s=await state(tx,env);
    if(!s.window||Date.now()-s.window>=60000){s.window=Date.now();s.attempts=0;}
    if((s.attempts||0)>=24)return 25;
    s.attempts=(s.attempts||0)+1;
    tx.set(securityPath,{...s});
    return s.attempts;
  });
  check(count<=24);
  return db.runTransaction(async tx=>{
    const s=await state(tx,env);
    const first=!s.keys.length;
    if(b.op==="status")return {first};
    const action=b.action;
    check(["enroll","login","add","remove","lock","revoke","admin/config","admin/offer","admin/legal","admin/player","admin/flags","admin/support","admin/emergency","admin/notice","admin/roster","admin/queue","admin/season","admin/economy","admin/events","admin/archive","admin/snapshot","admin/website"].includes(action));
    const register=action==="enroll";
    if(first){
      check(register && typeof b.secret==="string" && env.ADMIN_SETUP_SECRET && env.ADMIN_SETUP_SECRET.length>=32 &&
        await hash(b.secret)===await hash(env.ADMIN_SETUP_SECRET));
    }else if(action!=="login")active(s,session);
    const binding=await scope(action,b.body,session,req);
    if(b.op==="begin"){
      check(!register||first);
      const ids=s.keys.map(k=>({id:k.id}));
      const options=register?await registration(rpID,s):await generateAuthenticationOptions({
        rpID,userVerification:"required",allowCredentials:ids,timeout:90000
      });
      tx.update(securityPath,{issued:{challenge:options.challenge,scope:binding,expires:Date.now()+90000}});
      return {options};
    }
    check(b.op==="finish" && s.issued && s.issued.scope===binding && s.issued.expires>Date.now());
    const expected={expectedChallenge:s.issued.challenge,expectedOrigin:origin,expectedRPID:rpID,requireUserVerification:true};
    const response=b.response;
    delete s.issued;
    let outcome:unknown;
    if(register){
      const result=await verifyRegistrationResponse({...expected,response});
      check(result.verified && result.registrationInfo && s.keys.length<5);
      const c=result.registrationInfo.credential;
      check(!s.keys.some(k=>k.id===c.id));
      s.keys.push({id:c.id,publicKey:encode(c.publicKey),counter:c.counter,created:Date.now()});
      await audit(tx,s,"Passkey enrolled",c.id);
    }else{
      const key=s.keys.find(k=>k.id===response.id);
      check(key);
      const credential={id:key.id,publicKey:Uint8Array.from(atob(key.publicKey),c=>c.charCodeAt(0)),counter:key.counter};
      const result=await verifyAuthenticationResponse({...expected,response,credential});
      check(result.verified);
      key.counter=result.authenticationInfo.newCounter;
      if(action==="remove"){
        check(s.keys.length>1 && key.id!==b.body.id && s.keys.some(k=>k.id===b.body.id));
        s.keys=s.keys.filter(k=>k.id!==b.body.id);
      }
      if(action==="lock")s.locked=true;
      if(action==="revoke"||action==="lock"){delete s.session;delete s.last;}
      if(action.startsWith("admin/")){
        check(write);
        if(action==="admin/website"&&b.body?.action!=="read")check(s.keys.length>=2);
        if(action==="admin/events"&&!["list","status"].includes(b.body?.action))check(s.keys.length>=2);
        if((action==="admin/season"&&b.body?.action!=="read")||(action==="admin/economy"&&!["read","inventory","storeRead"].includes(b.body?.action)))check(s.keys.length>=2);
        if(action==="admin/queue"&&b.body?.action==="retry")check(s.keys.length>=2);
        if(action==="admin/support"&&["grant","recover","revoke","restrict","lift"].includes(b.body?.action))check(s.keys.length>=2);
        outcome=await write(tx);
      }
      await audit(tx,s,action==="admin/legal"?action+" "+b.body.kind+" "+b.body.operation:action==="admin/offer"?action+" "+b.body.kind+" "+b.body.id+(b.body.stop?" stopped":" created"):
        action==="admin/website"?"Website · "+(b.body.action==="read"?"Read homepage":"Proposal authorized"):
        action==="admin/archive"?"Checkpoint authorized":action==="admin/snapshot"?"Aggregate snapshot authorized":
        action==="admin/events"?"Events · "+b.body.action+(b.body.action==="list"?"":" · "+b.body.id):
        action==="admin/economy"&&b.body.action.startsWith("store")?"Store · "+b.body.action+" · revision "+(b.body.revision??"read"):
        action==="admin/economy"?"Issuance limits · "+b.body.action+(b.body.action==="retire"?" · "+b.body.kind+" "+b.body.id:""):
        action==="admin/season"?"League · "+b.body.action:
        action==="admin/queue"?"Queue · "+b.body.queue+" · "+b.body.action:
        action==="admin/roster"?"Private Rivals · "+b.body.action:
        action==="admin/notice"?"Home announcement · "+(b.body.stop===true?"stopped":"published"):
        action==="admin/emergency"?"Incident · "+b.body.key+(b.body.pause?" paused":" resumed")+" · "+b.body.reason:
        action==="admin/support"?"Support · "+b.body.action+" · "+b.body.reason:
        action==="admin/flags"?"App controls · change authorized":action==="admin/player"?"Player lookup authorized":action==="admin/config"?action+" revision "+(b.body.version+1):action,key.id,
          ["admin/support","admin/emergency","admin/roster","admin/queue","admin/season","admin/economy"].includes(action)&&typeof b.body?.operation==="string"&&
            /^[0-9a-f-]{36}$/.test(b.body.operation)?b.body.operation:"");
      if(action==="add"){
        check(s.keys.length<5);
        const options=await registration(rpID,s);
        s.issued={challenge:options.challenge,scope:await scope("enroll",undefined,session,req),expires:Date.now()+90000};
        tx.set(securityPath,{...s});
        return {options};
      }
    }
    s.last=Date.now();
    if(action==="login"){
      const token=crypto.randomUUID()+crypto.randomUUID();
      s.session=await hash(JSON.stringify([token,req.headers.get("Authorization")]));
      tx.set(securityPath,{...s});
      return {token};
    }
    tx.set(securityPath,{...s});
    return outcome??{ok:true};
  });
}
function registration(rpID:string,s:State){
  return generateRegistrationOptions({rpID,rpName:"Potato Math Admin",userName:"Potato Math owner",
    userID:new TextEncoder().encode(s.uid).slice(0,64),timeout:90000,attestationType:"none",
    authenticatorSelection:{userVerification:"required",residentKey:"preferred"},
    excludeCredentials:s.keys.map(k=>({id:k.id}))});
}
