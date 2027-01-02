import { scopes } from "./playerLimits";
import { seriesAction } from "./adminEvents";
import { reserve, economyAction } from "./adminEconomy";
import { validItem } from "./redeem";
import { seasonAction } from "./potatoLeague";
import { queueAction } from "./adminQueues";
import { readRoster, editRoster } from "./privateRoster";
import { archiveCheckpoint } from "./adminArchive";
import { websiteProposal } from "./adminWebsite";
import { paymentReport } from "./paymentHistory";
import { accountHistory, insights, websiteChecks, snapshot, history } from "./adminInsights";
import { emergencyState, setEmergency } from "./emergency";
import { supportView, changeSupport, reports, reasons } from "./adminSupport";
import { operations, playerSummary, remoteFlags } from "./adminOperations";
declare const POTATO_WORKER_SOURCE:string|undefined;
import { audit, verifyRecent, Denied, firebaseActive, limited, security, sessionHash, sessionInfo } from "./adminSecurity";
import type { FirestoreTx } from "./firestoreRest";
import { verifyFirebaseIdToken } from "./googleAuth";
import { sha256Hex, MASCOT_COSTS, LIMITED_COMPANIONS } from "./catalog";
import type { FirestoreRestClient } from "./firestoreRest";
import type { Env } from "./index";
import { publicDocument, readEditor, writeDocument } from "./legalPublishing";
import { dashboard } from "./mascotDashboard";

export const path = "live_config/companions";
export const ids = Object.keys(LIMITED_COMPANIONS);
type Row = {id:string; price:number; mode:string; start:number; end:number};
type Prompt={targetCode:number;title:string;message:string;reminderHours:number};
export type Notice={id:string;title:string;message:string;start:number;end:number;minBuild:number;maxBuild:number};
type Plan = {notice?:Notice;released?:string[];update?:Prompt;version:number; rows:Row[]; at:number};
export const initial:Plan = {version:0, at:0, rows:ids.map((id,i)=>({id,price:MASCOT_COSTS[id],mode:i===0?"legacy":i===1?"soon":"hidden",start:0,end:0}))};
export function validate(rows:Row[]):Row[] {
  if (!Array.isArray(rows)||rows.length!==ids.length) throw Error("Invalid roster");
  return ids.map((id,i)=>{
    const r=rows[i];
    if (!r || r.id!==id || !(["soon","hidden","scheduled"].includes(r.mode)||i===0&&r.mode==="legacy")) throw Error("Invalid mode");
    const {mode,start,end}=r;
    if (mode==="scheduled" && (!Number.isSafeInteger(start)||!Number.isSafeInteger(end)||start<=0||end<=start||end-start>90*86400000||end>4102444800000)) throw Error("Invalid dates");
    if(!Number.isInteger(r.price)||r.price<1||r.price>99999)throw Error("Price");
    return {id,price:r.price,mode,start:mode==="scheduled"?start:0,end:mode==="scheduled"?end:0};
  });
}
export function status(r:Row,now:number){
  return r.mode!=="scheduled"?r.mode:now<r.start?"soon":now<r.end?"live":"hidden";
}
// A scheduled launch counts only if it actually opened while this plan was active.
export function released(plan:Plan,now:number){
  return ids.filter(id=>plan.released?.includes(id)||plan.rows.some(r=>r.id===id &&
    (r.mode==="legacy" || (r.mode==="scheduled" && r.start<=now && plan.at<r.end))));
}
export function plan(data:any):Plan {
  if (!data) return initial;
  // Extend previously saved plans without accepting a partial write from an editor.
  if(!Array.isArray(data.rows)||data.rows.length<8||data.rows.length>ids.length)throw Error("Roster");
  const rows=data.rows.concat(initial.rows.slice(data.rows.length));
  return {...(data.notice?{notice:data.notice}:{}),...(data.update?{update:data.update}:{}),released:ids.filter(id=>Array.isArray(data.released)&&data.released.includes(id)),version:data.version,at:data.at,rows:validate(rows)};
}

function adminHost(req:Request,env:Partial<Env>) {
  return !!env.ADMIN_HOST && new URL(req.url).origin==="https://"+env.ADMIN_HOST;
}

export async function authorized(req:Request,env:Partial<Env>,access?:()=>Promise<string>, fail:(reason:string,status?:number)=>false=()=>false) {
  const {ADMIN_EMAIL:email,ADMIN_UID:uid,FIREBASE_PROJECT_ID:project}=env;
  if(!adminHost(req,env)||!email||!uid||!project)return fail("configuration");
  try {
    const user=await verifyFirebaseIdToken(req.headers.get("Authorization"),project);
    const age=Math.floor(Date.now()/1000)-user.authTime;
    if(user.uid!==uid)return fail("uid_mismatch");
    if(!user.emailVerified)return fail("unverified_email");
    if(user.provider!=="google.com")return fail("provider");
    if(user.email?.toLowerCase()!==email.toLowerCase())return fail("email_mismatch");
    if(!(age>=-30 && age<1800))return fail("login_age");
    return !access || await firebaseActive(env as Env,user.authTime,access,fail);
  } catch {return fail("firebase_token");}
}

export async function save(db:FirestoreRestClient,body:any,existing?:FirestoreTx){
  const rows=validate(body.rows);
  const update=body.update;
  if(update && (!Number.isSafeInteger(update.targetCode)||(update.targetCode!==1&&update.targetCode<57)||update.targetCode>2100000000||
    !Number.isInteger(update.reminderHours)||update.reminderHours<24||update.reminderHours>720||
    !validText(update.title,60)||!validText(update.message,240))) throw Error("Reminder");
  const apply=async(tx:FirestoreTx)=>{
    const current=plan((await tx.get(path)).data());
    if(current.version!==body.version)return false;
    const at=Date.now();
    // Ordinary restores must never re-publish an old announcement.
    const next={at,...(current.notice?{notice:current.notice}:{}),released:released(current,at),...(update?{update:{title:update.title,message:update.message,targetCode:update.targetCode,reminderHours:update.reminderHours}}:{}),version:current.version+1,rows};
    tx.create(path+"/history/"+current.version,{...current});
    tx.set(path,next);
    return true;
  };
  return existing?apply(existing):db.runTransaction(apply);
}
export async function publishNotice(tx:FirestoreTx,b:any){
  const current=plan((await tx.get(path)).data());
  if(current.version!==b?.version)throw Error("Conflict");
  const at=Date.now();
  const next={...current,version:current.version+1,at};
  if(b.stop===true){
    if(!current.notice)throw Error("Conflict");
    delete next.notice;
  }else{
    const {title,message,start,end,minBuild,maxBuild}=b;
    if(!validText(title,60)||!validText(message,280)||/[\u0000-\u001f\u202a-\u202e\u2066-\u2069]/.test(title+message)||
       ![start,end,minBuild,maxBuild].every(Number.isSafeInteger)||start<=0||end<=Math.max(start,at)||
       end-start>30*86400000||end>at+365*86400000||minBuild<1||maxBuild<minBuild||maxBuild>2100000000)throw Error("Invalid notice");
    next.notice={id:crypto.randomUUID(),title:title.trim(),message:message.trim(),start,end,minBuild,maxBuild};
  }
  tx.create(path+"/history/"+current.version,{...current});
  tx.set(path,next);
  return {ok:true};
}

export function activeNotice(current:Plan,now:number){
  const n=current.notice;
  return n&&n.start<=now&&now<n.end?n:undefined;
}

type OwnerFeatures={
  archive?:R2Bucket;trends?:boolean;websiteToken?:string;
  support?:boolean;playerLimits?:boolean;emergency?:boolean;announcements?:boolean;analytics?:boolean;
  privateRoster?:boolean;remedies?:boolean;queueSecret?:string;season?:boolean;economy?:boolean;events?:boolean;
};
export async function manage(req:Request,env:Env,route:string,client:()=>FirestoreRestClient,read:()=>Promise<unknown>,access?:()=>Promise<string>,features:OwnerFeatures={}){
  const {archive,trends=false,websiteToken="",support=false,playerLimits=false,emergency=false,announcements=false,analytics=false,privateRoster=false,
    remedies=false,queueSecret="",season=false,economy=false,events=false}=features;
  const headers={"cache-control":"private, no-store","x-content-type-options":"nosniff","referrer-policy":"strict-origin-when-cross-origin"};
  // Only server-selected stages and numeric status codes may reach live logs.
  let stage="request";
  let upstream:number|undefined;
  const fail=(reason:string,status?:number):false=>{stage=reason;upstream=status;return false;};
  const reply=(data:unknown,status=200,reason=stage)=>{
    if(status>=400&&route.startsWith("admin/")&&route!=="admin/security")
      console.warn(JSON.stringify({event:"admin_request_denied",route,status,reason}));
    if(status>=400 && route==="admin/security"){
      const reference=crypto.randomUUID();
      console.warn(JSON.stringify({event:"admin_security_failure",reference,status,reason,upstream}));
      return Response.json(data,{status,headers:{...headers,"X-Admin-Reference":reference}});
    }
    return Response.json(data,{status,headers});
  };
  try {
    if((route==="legal/privacy"||route==="legal/terms") && req.method==="GET"){
      const key=new Request(new URL("/"+route,req.url).href);
      const cached=await caches.default.match(key);
      if(cached)return cached;
      const response=await publicDocument(client(),route==="legal/privacy"?"privacy":"terms");
      if(response.ok)await caches.default.put(key,response.clone());
      return response;
    }
    if(route==="companions" && req.method==="GET"){
      const expanded=new URL(req.url).searchParams.get("roster")==="2";
      const cacheKey = new Request(new URL(expanded?"/companions?roster=2":"/companions",req.url).href);
      const hit=await caches.default.match(cacheKey);
      if(hit)return hit;
      const current=plan((await client().getDoc(path)).data());
      const now=Date.now();
      const res=Response.json({now,...(expanded?{notice:activeNotice(current,now)}:{}),released:released(current,now),update:current.update,version:current.version,rows:current.rows.slice(0,expanded?64:8).map(r=>({...r,mode:status(r,now)})).filter(r=>r.mode!=="hidden")},
        {headers:{"Cache-Control":"public, max-age=30"}});
      await caches.default.put(cacheKey,res.clone());
      return res;
    }
    if(route==="admin"&&req.method==="GET"){
      const project=env.FIREBASE_PROJECT_ID;
      const apiKey=env.FIREBASE_WEB_API_KEY;
      if(!adminHost(req,env)||!apiKey||!project||!env.ADMIN_UID||!env.ADMIN_EMAIL||
        !/^[a-z0-9-]+$/.test(project)||!/^[A-Za-z0-9_-]+$/.test(apiKey))return reply({},403);
      const nonce=crypto.randomUUID();
      const domain=project+".firebaseapp.com";
      const config=JSON.stringify({apiKey,projectId:project,authDomain:domain});
      return new Response(dashboard.replaceAll("NONCE",nonce).replace("/*FIREBASE*/null",config),{
        headers:{...headers,"Content-Type":"text/html;charset=UTF-8","Cross-Origin-Opener-Policy":"same-origin-allow-popups",
        "Content-Security-Policy":"default-src 'none'; script-src 'nonce-"+nonce+"' https://www.gstatic.com/firebasejs/ https://apis.google.com; style-src 'nonce-"+nonce+"'; connect-src 'self' https://identitytoolkit.googleapis.com https://securetoken.googleapis.com https://www.googleapis.com; frame-src https://"+domain+" https://accounts.google.com; frame-ancestors 'none'; base-uri 'none'; form-action 'none'"}});
    }
    if(!adminHost(req,env))return reply({},403,"host");
    if(env.ADMIN_LOCKDOWN==="true")return reply({},403,"lockdown");
    if(limited(req.headers.get("CF-Connecting-IP")||"unknown"))return reply({},429);
    if(req.method==="POST"&&(req.headers.get("Origin")!==new URL(req.url).origin||
      req.headers.get("Content-Type")!=="application/json"||req.headers.get("X-Publish")!=="reviewed"))return reply({},405);
    if(!access)return reply({},403,"service_binding");
    if(!await authorized(req,env,access,fail))return reply({},403);
    stage="request_body";
    const db=client();
    if(analytics&&req.method==="GET"&&route==="admin/insights"){
      await sessionInfo(db,env,await sessionHash(req));
      if(new URL(req.url).searchParams.has("site"))return reply({pages:await websiteChecks(),checkedAt:Date.now()});
      if(trends&&new URL(req.url).searchParams.has("history"))return reply({history:await history(db)});
      return reply(await insights(db));
    }
    if(req.method==="GET" && (route==="admin/operations"||route==="admin/flags")){
      await sessionInfo(db,env,await sessionHash(req));
      if(route==="admin/flags")return reply(await remoteFlags(db,env));
      return reply({...await operations(db),source:typeof POTATO_WORKER_SOURCE==="string"?POTATO_WORKER_SOURCE.slice(0,12):null});
    }
    if(route==="admin/legal" && req.method==="GET"){
      await sessionInfo(db,env,await sessionHash(req));
      return reply(await readEditor(db,new URL(req.url).searchParams.get("kind")));
    }
    if(route==="admin/config" && req.method==="GET"){
      const info=await sessionInfo(db,env,await sessionHash(req));
      const params=new URL(req.url).searchParams;
      if(params.has("audit")){
        const checkpoint=await db.runTransaction(verifyRecent);
        console.info(JSON.stringify({event:"admin_activity_checkpoint",...checkpoint}));
        return reply(checkpoint);
      }
      if(params.has("campaign")){
        const id=params.get("campaign")||"",kind=params.get("kind");
        if(!/^[A-Z0-9-]{4,24}$/.test(id)||(kind!=="code"&&kind!=="gift"))return reply({},400);
        const saved=(await db.getDoc("admin_offers/"+kind+"_"+id)).data();
        if(!saved)return reply({found:false});
        const current=(await db.getDoc((kind==="gift"?"global_gifts/":"redeem_codes/")+id)).data();
        return reply({found:true,enabled:current?.enabled===true,claimed:current?.claimedCount??null,limit:current?.maxClaims??null});
      }
      const activity=(await db.queryCollection("admin_activity",[],30,undefined,["at"])).map(d=>d.data());
      const current=plan((await db.getDoc(path)).data());
      const history=await Promise.all(Array.from({length:Math.min(10,current.version)},async (_,i)=>plan((await db.getDoc(path+"/history/"+(current.version-i-1))).data())));
      const recent=await db.queryCollection("admin_offers",[],40,undefined,["created"]);
      const active=await db.queryCollection("admin_offers",[{field:"enabled",op:"EQUAL",value:true}],250);
      const offers=Array.from(new Map([...recent,...active].map(d=>[d.id,d.data()])).values());
      const incident=emergency?await db.runTransaction(emergencyState):undefined;
      return reply({current,history,offers,incident,announcements,analytics,privateRoster,season,economy,events,archive:!!archive,trends:analytics&&trends,websiteEditor:analytics&&!!websiteToken,queues:/^[0-9a-f]{64}$/.test(queueSecret),...(support?{reasons,scopes:playerLimits?scopes:undefined}:{}),labels:LIMITED_COMPANIONS,...info,activity});
    }
    if(req.method==="POST"){
      const b=await read() as any;
      if(analytics && route==="admin/insights" && b?.op==="payments"){
        await sessionInfo(db,env,await sessionHash(req));
        if(typeof b.order!=="string" || (b.order && !/^GPA[.]\d{4}-\d{4}-\d{4}-\d{5}$/.test(b.order)))return reply({},422);
        return reply(await paymentReport(db,b.order));
      }
      if((route==="admin/player"||route==="admin/flags")&&b.op==="finish"&&b.action===route){
        // Consume the bound challenge first. Never issue a Firebase PUT inside a retried transaction.
        await security(db,env,req,b,async()=>({ok:true}));
        if(route==="admin/flags"){
          if(!b.body?.values||!b.body?.etag||!env.ADMIN_REMOTE_CONFIG_JSON)return reply({},422);
          const applied=await remoteFlags(db,env,b.body);
          const states=["weekly","league","checkout"].map(k=>k+(b.body.values[k]?" on":" off")).join(", ");
          await db.runTransaction(tx=>audit(tx,{uid:env.ADMIN_UID!},"Published · "+states));
          return reply(applied);
        }
        if(support&&b.body?.queue===true)return reply(await reports(db,b.body.after??""));
        const query=b.body?.query;
        if(typeof query!=="string"||!query||query.length>255)return reply({},422);
        let email=query;
        if(!query.includes("@")){
          if(!/^[a-zA-Z0-9_-]{1,128}$/.test(query))return reply({},422);
          const response=await fetch("https://identitytoolkit.googleapis.com/v1/projects/"+env.FIREBASE_PROJECT_ID+"/accounts:lookup",{
            method:"POST",redirect:"manual",headers:{Authorization:"Bearer "+await access(),"Content-Type":"application/json"},
            body:JSON.stringify({localId:[query]})
          });
          if(!response.ok)return reply({},503);
          const user=(await response.json<{users?:Recipient[]}>()).users?.[0];
          if(!user||user.localId!==query||!user.emailVerified||user.disabled||!user.email)return reply({},404);
          email=user.email;
        }
        const {ids,proof}=await resolveRecipients([email],env,access);
        if(!query.includes("@")&&ids[0]!==query)return reply({},404);
        const care=support?await db.runTransaction(tx=>supportView(tx,ids[0],env.TESTER_COIN_UIDS??"",remedies,playerLimits)):undefined;
        const ledger=analytics?await accountHistory(db,ids[0]).catch(()=>null):undefined;
        return reply({...await playerSummary(db,ids[0],env),email,proof,care,ledger});
      }
      if(b.op==="finish"&&b.action===route){
        // Consume the passkey challenge before any external side effect, outside retrying transactions.
        if(archive&&route==="admin/archive"){
          await security(db,env,req,b,async()=>({ok:true}));
          return reply(await archiveCheckpoint(db,archive));
        }
        if(analytics&&trends&&route==="admin/snapshot"){
          await security(db,env,req,b,async()=>({ok:true}));
          return reply(await snapshot(db));
        }
        if(analytics&&websiteToken&&route==="admin/website"){
          await security(db,env,req,b,async tx=>{
            if(b.body?.action==="read")return {ok:true};
            if(b.body?.action!=="propose"||typeof b.body.operation!=="string"||!/^[a-f0-9-]{36}$/.test(b.body.operation))throw Error("Conflict");
            tx.create("admin_website/"+b.body.operation,{at:Date.now()});
            return {ok:true};
          });
          const result=await websiteProposal(websiteToken,b.body);
          if("number" in result)await db.runTransaction(tx=>audit(tx,{uid:env.ADMIN_UID!},"Website · Draft #"+result.number));
          return reply(result);
        }
      }
      if(events&&route==="admin/events"&&b.op==="finish"&&b.action===route)
        return reply(await security(db,env,req,b,tx=>seriesAction(tx,b.body)));
      if(economy&&route==="admin/economy"&&b.op==="finish"&&b.action===route)
        return reply(await security(db,env,req,b,tx=>economyAction(tx,b.body)));
      if(season&&route==="admin/season"&&b.op==="finish"&&b.action===route)
        return reply(await security(db,env,req,b,tx=>seasonAction(tx,b.body)));
      if(queueSecret&&route==="admin/queue"&&b.op==="finish"&&b.action===route){
        const session=await sessionHash(req);
        return reply(await security(db,env,req,b,tx=>queueAction(tx,b.body,session,queueSecret)));
      }
      if(privateRoster&&route==="admin/roster"&&b.op==="finish"&&b.action===route){
        return reply(await security(db,env,req,b,tx=>b.body?.action==="read"?readRoster(tx):editRoster(tx,b.body)));
      }
      if(announcements&&route==="admin/notice"&&b.op==="finish"&&b.action===route){
        return reply(await security(db,env,req,b,tx=>publishNotice(tx,b.body)));
      }
      if(emergency&&route==="admin/emergency"&&b.op==="finish"&&b.action===route){
        return reply(await security(db,env,req,b,tx=>setEmergency(tx,b.body)));
      }
      if(support&&route==="admin/support"&&b.op==="finish"&&b.action===route){
        return reply(await security(db,env,req,b,tx=>changeSupport(tx,b.body,env.TESTER_COIN_UIDS??"",remedies,playerLimits)));
      }
      if(route==="admin/offer" && b.op==="recipients"){
        await sessionInfo(db,env,await sessionHash(req));
        const {ids,proof}=await resolveRecipients(b.emails,env,access);
        checkProfiles(await db.batchGet(ids.map(id=>"users/"+id)));
        return reply({count:ids.length,proof});
      }
      if(route==="admin/security"){
        stage=b.op==="status"?"status_storage":"passkey_operation";
        return reply(await security(db,env,req,b));
      }
      if((route==="admin/config"||route==="admin/offer"||route==="admin/legal")&&b.op==="finish"&&b.action===route){
        const result=await security(db,env,req,b,async tx=>{
          if(route==="admin/legal")return writeDocument(tx,b.body);
          if(route==="admin/offer"){
            const gift=b.body;
            if(gift.kind==="gift"&&gift.itemId&&!economy)throw Error("Offer");
            if(gift.kind==="gift" && gift.stop!==true && !gift.audience)throw Error("Recipients");
            if(gift.audience==="support"){
              const {ids,proof}=await resolveRecipients(gift.emails,env,access);
              if(proof!==gift.proof)throw Error("Recipients");
              return offer(db,gift,tx,ids);
            }
            return offer(db,gift,tx);
          }
          if(!await save(db,b.body,tx))throw new Error("Conflict");
          return {ok:true};
        });
        return reply(result);
      }
    }
    return reply({},405);
  }catch(e){if(e instanceof Denied)return reply({},403,e.reason);
    if(e instanceof Error && route==="admin/offer"){
      const codes:Record<string,string>={"Companion":"companion","Recipients":"recipients","Duplicate":"duplicate","Offer":"window","ID":"id","Limit":"cap","Daily limit":"budget","Monthly limit":"month","Per-account limit":"reward","Gift":"copy","Disable old gifts first":"capacity"};
      if(Object.hasOwn(codes,e.message))return reply({problem:codes[e.message]},e.message==="Duplicate"?409:422);
    }
    return reply({},e instanceof Error&&e.message==="Conflict"?409:503);}
}


type Recipient = {localId:string;email:string;emailVerified?:boolean;disabled?:boolean};
export async function resolveRecipients(input:unknown,env:Env,access:()=>Promise<string>){
  if(!Array.isArray(input)||input.length<1||input.length>10)throw Error("Recipients");
  const emails=input.map(value=>{
    if(typeof value!=="string"||value.length>255||!/^[^\s@,;]+@[^\s@,;]+\.[^\s@,;]+$/.test(value))throw Error("Recipients");
    return value.toLowerCase();
  }).sort();
  if(new Set(emails).size!==emails.length)throw Error("Recipients");
  const token=await access();
  const response=await fetch("https://identitytoolkit.googleapis.com/v1/projects/"+env.FIREBASE_PROJECT_ID+"/accounts:lookup",{
    method:"POST",redirect:"manual",headers:{Authorization:"Bearer "+token,"Content-Type":"application/json"},
    body:JSON.stringify({email:emails})
  });
  if(!response.ok)throw Error("Lookup unavailable");
  const users=(await response.json<{users?:Recipient[]}>()).users??[];
  if(users.length!==emails.length)throw Error("Recipients");
  const ids=emails.map(email=>{
    const user=users.find(u=>u.email?.toLowerCase()===email);
    if(!user||user.disabled||user.emailVerified!==true||typeof user.localId!=="string"||!/^[a-zA-Z0-9_-]{1,128}$/.test(user.localId))throw Error("Recipients");
    return user.localId;
  });
  if(new Set(ids).size!==ids.length)throw Error("Recipients");
  return {ids,proof:await sha256Hex(JSON.stringify([emails,ids]))};
}
function checkProfiles(profiles:{exists:boolean;data():any}[]){
  for(const snapshot of profiles){
    const profile=snapshot.data();
    if(!snapshot.exists||!profile||profile.deletingAccount||!Number.isSafeInteger(profile.syncVersion)||profile.syncVersion<1)throw Error("Recipients");
  }
}

// Check the same launch document when publishing and on every claim.
export async function openForCode(tx:FirestoreTx, itemId:string, expiresAt:number) {
  const row=plan((await tx.get(path)).data()).rows.find(r=>r.id===itemId);
  if(!row)return false;
  return row.mode==="legacy" || (status(row,Date.now())==="live" && expiresAt<=row.end);
}

const validText=(s:unknown,n:number)=>typeof s==="string"&&s.trim().length>0&&s.length<=n;
export async function offer(db:FirestoreRestClient,b:any,existing?:FirestoreTx,recipients:string[]=[]){
  const {kind,id,coins,gems,startsAt,expiresAt,title,message,maxClaims}=b;
  const audience=b.audience===undefined?"all":b.audience;
  const direct=audience==="support";
  if(direct){
    if(kind!=="gift"||!recipients.length||recipients.length>10||new Set(recipients).size!==recipients.length||maxClaims!==recipients.length)throw Error("Recipients");
  }else if(recipients.length||"emails" in b||"proof" in b||"uids" in b)throw Error("Recipients");
  if(kind==="gift" && !["all","testers","existing","new","support"].includes(audience))throw Error("Gift");
  if(!["gift","code"].includes(kind)||typeof id!=="string"||!/^[A-Z0-9-]{4,24}$/.test(id)||
    /^(DEV-|GETLIMITED|TESTGEMS|FRENCHFRIES|GETALLMASCOTS|GETFREYA)/.test(id))throw Error("ID");
  const target=(kind==="gift"?"global_gifts/":"redeem_codes/")+id;
  const log="admin_offers/"+kind+"_"+id;
  const apply=async(tx:FirestoreTx)=>{
    const [prior,record]=await tx.getAll(target,log);
    if(b.stop===true&&prior.exists&&record.exists){
      if(record.data()?.series)throw Error("Conflict");
      tx.update(target,{enabled:false});
      tx.update(log,{enabled:false,stopped:Date.now()});
      return {ok:true};
    }
    if(prior.exists||record.exists)throw Error("Duplicate");
    const itemId = b.itemId === undefined ? "" : b.itemId;
    if(typeof itemId !== "string" || (itemId && (kind==="gift"?!validItem(itemId):!ids.includes(itemId)))) throw Error("Offer");
    if(kind==="code" && !["all","new"].includes(audience)) throw Error("Offer");
    if(b.stop===true||![startsAt,expiresAt,coins,gems].every(Number.isSafeInteger)||
       coins<0||coins>99999||gems<0||gems>9999||(coins+gems===0&&!itemId)||startsAt<1||
       expiresAt<=startsAt||expiresAt<=Date.now()||expiresAt-startsAt>90*86400000)throw Error("Offer");
    if(kind==="code"&&itemId && !await openForCode(tx,itemId,expiresAt))throw Error("Companion");
    if(coins>5000||gems>250)throw Error("Per-account limit");
    const day=Math.floor(Date.now()/86400000);
    if(!Number.isSafeInteger(maxClaims)||maxClaims<1||maxClaims>1000000)throw Error("Limit");
    // Recipient targeting changes who may claim an inbox gift. It remains a
    // once-per-account offer, unlike a direct wallet credit or a daily series.
    await reserve(tx,day,coins*maxClaims,gems*maxClaims,1,true);
    const common={enabled:true,coins,gems,startsAt,expiresAt,...(itemId?(kind==="code"?{itemId,limitedCode:true}:{itemId}):{}),...(kind==="code"&&audience==="new"?{audience}:{}),maxClaims};
    if(kind==="gift"){
      if(!validText(title,80)||!validText(message,400))throw Error("Gift");
      const gifts=await tx.query("global_gifts",[{field:"enabled",op:"EQUAL",value:true}],51);
      const ended=gifts.filter(g=>Number(g.data()?.expiresAt)>0 && Number(g.data()?.expiresAt)<=Date.now());
      if(gifts.length>=51||gifts.length-ended.length>=50)throw Error("Disable old gifts first");
      const records=ended.length?await tx.getAll(...ended.map(g=>"admin_offers/gift_"+g.id)):[];
      if(direct){
        checkProfiles(await tx.getAll(...recipients.map(uid=>"users/"+uid)));
        for(const uid of recipients)tx.create("users/"+uid+"/support_gifts/"+id,{expiresAt});
      }
      ended.forEach((g,i)=>{
        tx.update(g.path,{enabled:false});
        if(records[i].exists)tx.update("admin_offers/gift_"+g.id,{enabled:false,archivedAt:Date.now()});
      });
      tx.create(target,{...common,claimedCount:0,title,message,audience,delivery:"claim"});
    }else{
      tx.create(target,{...common,maxClaims,claimedCount:0});
    }
    tx.create(log,{...common,kind,id,created:Date.now(),...(kind==="gift"?{title,message,audience}:{maxClaims})});
    return {ok:true};
  };
  return existing?apply(existing):db.runTransaction(apply);
}
