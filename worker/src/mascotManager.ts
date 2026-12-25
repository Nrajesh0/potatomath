import { MASCOT_COSTS } from "./catalog";
import type { FirestoreRestClient } from "./firestoreRest";
import type { Env } from "./index";
import { dashboard } from "./mascotDashboard";

export const path = "live_config/companions";
export const ids = ["mascot_frost_queen","mascot_rio","mascot_cinderella","mascot_aurelia","mascot_wukong","mascot_akari","mascot_rei","mascot_vespa"];
type Row = {id:string; price:number; mode:string; start:number; end:number};
type Prompt={targetCode:number;title:string;message:string;reminderHours:number};
type Plan = {update?:Prompt;version:number; rows:Row[]; at:number};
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
export function plan(data:any):Plan {
  if (!data) return initial;
  return {...(data.update?{update:data.update}:{}),version:data.version,at:data.at,rows:validate(data.rows)};
}

function decode(s:string){
  return Uint8Array.from(atob(s.replace(/-/g,"+").replace(/_/g,"/")),c=>c.charCodeAt(0));
}
export async function authorized(req:Request,env:Partial<Env>) {
  const {ADMIN_HOST:host,ACCESS_TEAM:team,ACCESS_AUD:aud,ADMIN_EMAIL:email}=env;
  if(!host || !team || !aud || !email || !/^[a-z0-9-]+$/.test(team) ||
      new URL(req.url).origin!=="https://"+host) return false;
  try {
    const parts=(req.headers.get("Cf-Access-Jwt-Assertion")||"").split(".");
    if(parts.length!==3)return false;
    const [h,p,s]=parts;
    const header=JSON.parse(new TextDecoder().decode(decode(h)));
    const claims=JSON.parse(new TextDecoder().decode(decode(p)));
    const issuer="https://"+team+".cloudflareaccess.com";
    const now=Date.now()/1000;
    if(header.alg!=="RS256"||!header.kid||claims.iss!==issuer||!Array.isArray(claims.aud)||
      !claims.aud.includes(aud)||!Number.isFinite(claims.exp)||claims.exp<=now||
      !Number.isFinite(claims.iat)||claims.iat>now+30||claims.nbf>now||!claims.sub||
      claims.email?.toLowerCase()!==email.toLowerCase()) return false;
    const response=await fetch(issuer+"/cdn-cgi/access/certs",{redirect:"error"});
    if(!response.ok)return false;
    const jwk=(await response.json<{keys:(JsonWebKey & {kid:string})[]}>()).keys.find(k=>k.kid===header.kid);
    if(!jwk)return false;
    const key=await crypto.subtle.importKey("jwk",jwk,{name:"RSASSA-PKCS1-v1_5",hash:"SHA-256"},false,["verify"]);
    return crypto.subtle.verify("RSASSA-PKCS1-v1_5",key,decode(s),new TextEncoder().encode(h+"."+p));
  } catch {return false;}
}

export async function save(db:FirestoreRestClient,body:any){
  const rows=validate(body.rows);
  const update=body.update;
  if(update && (!Number.isSafeInteger(update.targetCode)||(update.targetCode!==1&&update.targetCode<57)||update.targetCode>2100000000||
    !Number.isInteger(update.reminderHours)||update.reminderHours<24||update.reminderHours>720||
    !validText(update.title,60)||!validText(update.message,240))) throw Error("Reminder");
  return db.runTransaction(async tx=>{
    const current=plan((await tx.get(path)).data());
    if(current.version!==body.version)return false;
    const next={...(update?{update:{title:update.title,message:update.message,targetCode:update.targetCode,reminderHours:update.reminderHours}}:{}),version:current.version+1,at:Date.now(),rows};
    tx.create(path+"/history/"+current.version,{...current});
    tx.set(path,next);
    return true;
  });
}
export async function manage(req:Request,env:Env,route:string,client:()=>FirestoreRestClient,read:()=>Promise<unknown>){
  const headers={"cache-control":"private, no-store","x-content-type-options":"nosniff","referrer-policy":"no-referrer"};
  const reply=(data:unknown,status=200)=>Response.json(data,{status,headers});
  try {
    if(route==="companions" && req.method==="GET"){
      const cacheKey = new Request(new URL("/companions",req.url).href);
      const hit=await caches.default.match(cacheKey);
      if(hit)return hit;
      const current=plan((await client().getDoc(path)).data());
      const now=Date.now();
      const res=Response.json({now,update:current.update,version:current.version,rows:current.rows.map(r=>({...r,mode:status(r,now)})).filter(r=>r.mode!=="hidden")},
        {headers:{"Cache-Control":"public, max-age=30"}});
      await caches.default.put(cacheKey,res.clone());
      return res;
    }
    if(!await authorized(req,env))return reply({},403);
    if(route==="admin"&&req.method==="GET"){
      const nonce=crypto.randomUUID();
      return new Response(dashboard.replaceAll("NONCE",nonce),{headers:{...headers,"Content-Type":"text/html;charset=UTF-8",
        "Content-Security-Policy":"default-src 'none'; script-src 'nonce-"+nonce+"'; style-src 'nonce-"+nonce+"'; connect-src 'self'; frame-ancestors 'none'; base-uri 'none'; form-action 'none'"}});
    }
    const db=client();
    if(route==="admin/config" && req.method==="GET"){
      const current=plan((await db.getDoc(path)).data());
      const history=await Promise.all(Array.from({length:Math.min(10,current.version)},async (_,i)=>plan((await db.getDoc(path+"/history/"+(current.version-i-1))).data())));
      const recent=await db.queryCollection("admin_offers",[],40,undefined,["created"]);
      const active=await db.queryCollection("admin_offers",[{field:"enabled",op:"EQUAL",value:true}],250);
      const offers=Array.from(new Map([...recent,...active].map(d=>[d.id,d.data()])).values());
      return reply({current,history,offers});
    }
    if((route==="admin/config"||route==="admin/offer") && req.method==="POST"&&req.headers.get("Origin")===new URL(req.url).origin&&
       req.headers.get("Content-Type")==="application/json"&&req.headers.get("X-Publish")==="reviewed"){
      if(route==="admin/offer")return reply(await offer(db,await read()));
      return await save(db,await read())?reply({ok:true}):reply({},409);
    }
    return reply({},405);
  }catch{return reply({},503);}
}

const validText=(s:unknown,n:number)=>typeof s==="string"&&s.trim().length>0&&s.length<=n;
export async function offer(db:FirestoreRestClient,b:any){
  const {kind,id,coins,gems,startsAt,expiresAt,title,message,maxClaims}=b;
  if(!["gift","code"].includes(kind)||typeof id!=="string"||!/^[A-Z0-9-]{4,24}$/.test(id)||
    /^(DEV-|GETLIMITED|TESTGEMS|FRENCHFRIES|GETALLMASCOTS|GETFREYA)/.test(id))throw Error("ID");
  const target=(kind==="gift"?"global_gifts/":"redeem_codes/")+id;
  const log="admin_offers/"+kind+"_"+id;
  return db.runTransaction(async tx=>{
    const [prior,record]=await tx.getAll(target,log);
    if(b.stop===true&&prior.exists&&record.exists){
      tx.update(target,{enabled:false});
      tx.update(log,{enabled:false,stopped:Date.now()});
      return {ok:true};
    }
    if(prior.exists||record.exists||![startsAt,expiresAt,coins,gems].every(Number.isSafeInteger)||
       coins<0||coins>99999||gems<0||gems>9999||coins+gems===0||startsAt<1||
       expiresAt<=startsAt||expiresAt<=Date.now()||expiresAt-startsAt>90*86400000)throw Error("Offer");
    const common={enabled:true,coins,gems,startsAt,expiresAt};
    if(kind==="gift"){
      if(!validText(title,80)||!validText(message,400))throw Error("Gift");
      const gifts=await tx.query("global_gifts",[{field:"enabled",op:"EQUAL",value:true}],51);
      if(gifts.length>=50)throw Error("Disable old gifts first");
      tx.create(target,{...common,title,message,audience:"all",delivery:"claim"});
    }else{
      if(!Number.isSafeInteger(maxClaims)||maxClaims<1||maxClaims>1000000)throw Error("Limit");
      tx.create(target,{...common,maxClaims,claimedCount:0});
    }
    tx.create(log,{...common,kind,id,created:Date.now(),...(kind==="gift"?{title,message}:{maxClaims})});
    return {ok:true};
  });
}
