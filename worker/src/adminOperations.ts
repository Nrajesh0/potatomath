import type { Env } from "./index";
import type { FirestoreRestClient } from "./firestoreRest";
import { getGoogleAccessToken, parseServiceAccount } from "./googleAuth";
import { LIMITED_COMPANIONS } from "./catalog";
import { eligible, parseOffer } from "./giftInbox";
import { testerAccess } from "./developers";

const companions: Record<string,string> = {
  mascot_pip:"Rook", mascot_mochi:"Mochi", mascot_kibo:"Kibo", mascot_astro:"Lumi",
  mascot_bloop:"Byte", ...LIMITED_COMPANIONS
};
const number = (n:unknown)=>typeof n==="number" && Number.isSafeInteger(n) && n>=0 ? n : null;
const recent = (n:unknown)=>number(n) && Number(n)<=Date.now() ? n : null;

export async function playerSummary(db:FirestoreRestClient,uid:string,env:Env) {
  if(!/^[a-zA-Z0-9_-]{1,128}$/.test(uid))throw Error("Unavailable");
  const user="users/"+uid;
  const [account,sync]=await db.batchGet([user,user+"/rate_limits/syncCloudWallet"]);
  const p=account.data();
  if(!p||p.deletingAccount||!number(p.syncVersion))throw Error("Unavailable");
  const inventory=new Set(Array.isArray(p.unlockedRewardIds)?p.unlockedRewardIds:[]);
  const [history,gifts,pending]=await Promise.all([
    db.queryCollection(user+"/claimed_rewards",[],25,undefined,["claimedAt"]),
    db.queryCollection("global_gifts",[{field:"enabled",op:"EQUAL",value:true}],50),
    db.queryCollection(user+"/pending_purchases",[],21)
  ]);
  const now=Date.now(),created=Date.parse(account.createTime??"");
  const candidates=gifts.filter(g=>/^[A-Za-z0-9_-]{1,64}$/.test(g.id));
  const paths=candidates.flatMap(g=>[user+"/claimed_rewards/inbox_gift_"+g.id,user+"/support_gifts/"+g.id]);
  const checks=paths.length?await db.batchGet(paths):[];
  const tester=candidates.some(g=>g.data()?.audience==="testers") &&
    await db.runTransaction(async tx=>(await testerAccess(tx,uid,env.TESTER_COIN_UIDS??"")).enabled);
  const missed=candidates.flatMap((g,i)=>{
    const a=g.data();
    if(!a||checks[i*2].exists)return [];
    if(a.audience==="support" ? checks[i*2+1].data()?.expiresAt!==a.expiresAt :
        !eligible(a,uid,created,tester))return [];
    const o=parseOffer(g.id,a,now);
    if(!o||o.remaining===0||(!a.coins&&!a.gems&&inventory.has(a.itemId)))return [];
    return [{id:g.id,expiresAt:a.expiresAt}];
  });
  const receipts=history.filter(d=>/^(inbox_gift_[a-zA-Z0-9_-]{1,64}|promo_[a-f0-9]{64})$/.test(d.id));
  const events=receipts.length?await db.batchGet(receipts.map(d=>user+"/currency_events/"+d.id)):[];
  const claims=receipts.map((d,i)=>{
    const event=events[i].data();
    const id=String(event?.sourceId??"");
    return {kind:d.id.startsWith("promo_")?"Redeem code":"Gift · "+d.id.slice(11),
      at:recent(d.data()?.claimedAt),coins:number(event?.coinsDelta),gems:number(event?.gemsDelta),
      companion:Object.hasOwn(companions,id)?companions[id]:null};
  });
  return {
    created:recent(created),level:number(p.level),xp:number(p.xp),streak:number(p.currentStreak),
    solved:number(p.totalSolved),correct:number(p.totalCorrect),inventorySize:inventory.size,
    heldCoins:number(p.heldCoins),heldGems:number(p.heldGems),
    debtCoins:number(p.refundDebtCoins),debtGems:number(p.refundDebtGems),
    coins:number(p.sparkCoins),gems:number(p.sparkGems),syncVersion:number(p.syncVersion),
    lastSync:recent(sync.data()?.successAt),lastAttempt:recent(sync.data()?.updatedAt),
    conflict:p.pendingSpendConflict===true,pending:pending.length,claims,missed,
    companions:Object.entries(companions).filter(([id])=>inventory.has(id)||id==="mascot_pip").map(([,name])=>name)};
}

export async function operations(db:FirestoreRestClient) {
  const now=Date.now();
  const queues=await Promise.all(Object.entries({
    "Purchase deliveries":"play_delivery_jobs","Pending payments":"play_pending_jobs",
    "Refund retries":"play_refund_retry_jobs","Account deletions":"account_deletion_jobs"
  }).map(async ([name,path])=>{
    try {
      const [count,retries,due,review]=await Promise.all([
        db.countCollection(path),
        db.countCollection(path,{field:"attempts",op:"GREATER_THAN",value:0}),
        db.countCollection(path,{field:"nextAttemptMillis",op:"LESS_THAN_OR_EQUAL",value:now}),
        db.countCollection(path,{field:"needsReview",op:"EQUAL",value:true})
      ]);
      return {name,count,retries,due,review};
    } catch { return {name,unavailable:true}; }
  }));
  const failures=(await db.queryCollection("admin_sync_health",[],24,undefined,["at"]))
    .flatMap(doc=>{const at=Number(doc.data()?.at);return at>Date.now()-86400000&&at<=Date.now()?[at]:[]});
  const budget=await db.getDoc("admin_budgets/"+Math.floor(now/86400000));
  const spent=budget.data();
  const reserved=budget.exists?{coins:number(spent?.coins),gems:number(spent?.gems),grants:number(spent?.grants)}:{coins:0,gems:0,grants:0};
  return {queues,failures,checkedAt:now,reserved};
}

const keys = {weekly:"weekly_league_v2_enabled",league:"potato_league_v3_enabled",checkout:"play_checkout_v3_enabled"};
type Flag = keyof typeof keys;
type Flags = Record<Flag,boolean>;
const flags=Object.keys(keys) as Flag[];
type Parameter = {defaultValue?:{value?:string};conditionalValues?:Record<string,unknown>;valueType?:string};
type Template = {parameters?:Record<string,Parameter>;parameterGroups?:Record<string,{parameters?:Record<string,Parameter>}>;version?:unknown};

function parameters(template:Template,key:string) {
  const groups=[template.parameters,...Object.values(template.parameterGroups??{}).map(g=>g.parameters)];
  return groups.flatMap(g=>g&&Object.hasOwn(g,key)?[g[key]]:[]);
}

export function readFlags(template:Template) {
  const values={} as Flags;
  for(const flag of flags){
    const matches=parameters(template,keys[flag]),p=matches[0];
    if(matches.length>1||Object.keys(p?.conditionalValues??{}).length||
       (p && !["true","false"].includes(p.defaultValue?.value??"")))throw Error("Conditional");
    values[flag]=p?.defaultValue?.value==="true";
  }
  return values;
}

export function applyFlags(template:Template,desired:Flags,ready:Flags) {
  const old=readFlags(template);
  for(const flag of flags){
    if(typeof desired?.[flag]!=="boolean"||(!old[flag]&&desired[flag]&&!ready[flag]))throw Error("Readiness");
  }
  if(desired.league&&!desired.weekly)throw Error("Readiness");
  if(desired.weekly&&desired.league!==ready.league)throw Error("Readiness");
  for(const flag of flags){
    if(old[flag]===desired[flag])continue;
    const key=keys[flag];
    const p=parameters(template,key)[0]??((template.parameters??={})[key]={valueType:"BOOLEAN"});
    p.defaultValue={value:String(desired[flag])};
  }
  delete template.version;
  return template;
}

export async function remoteFlags(db:FirestoreRestClient,env:Env,change?:{etag:string;values:Flags}) {
  const status=(await db.getDoc("billing_jobs/play_notifications")).data();
  const age=Date.now()-Number(status?.checkedMillis??0);
  const ready={weekly:env.WEEKLY_LEAGUE_ENABLED==="true" && env.POTATO_LEAGUE_ENABLED!=="trial",
    league:env.POTATO_LEAGUE_ENABLED==="true",checkout:!!env.PLAY_RTDN_SUBSCRIPTION &&
      status?.subscription===env.PLAY_RTDN_SUBSCRIPTION && age>=0 && age<900000};
  if(!env.ADMIN_REMOTE_CONFIG_JSON)return {ready,disabled:"No Remote Config credential configured"};
  const token=await getGoogleAccessToken(parseServiceAccount(env.ADMIN_REMOTE_CONFIG_JSON),
    ["https://www.googleapis.com/auth/firebase.remoteconfig"]);
  const url="https://firebaseremoteconfig.googleapis.com/v1/projects/"+env.FIREBASE_PROJECT_ID+"/remoteConfig";
  const headers={Authorization:"Bearer "+token,"Accept-Encoding":"gzip"};
  const response=await fetch(url,{headers,redirect:"manual"});
  const etag=response.headers.get("etag");
  if(!response.ok||!etag||etag==="*")throw Error("Firebase");
  const template=await response.json<Template>();
  if(!change)return {ready,etag,values:readFlags(template)};
  if(change.etag!==etag)throw Error("Conflict");
  const update=applyFlags(template,change.values,ready);
  const write=await fetch(url,{method:"PUT",redirect:"manual",headers:{...headers,"If-Match":etag,
    "Content-Type":"application/json"},body:JSON.stringify(update)});
  if(!write.ok)throw Error(write.status===412?"Conflict":"Firebase");
  const applied=readFlags(await write.json<Template>());
  if(flags.some(f=>applied[f]!==change.values[f]))throw Error("Firebase");
  return {ok:true};
}
