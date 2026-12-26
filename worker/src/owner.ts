import { readRequestData, type Env } from "./index";
import { manage } from "./mascotManager";
import { FirestoreRestClient } from "./firestoreRest";
import { parseServiceAccount, getGoogleAccessToken } from "./googleAuth";

type OwnerEnv = Omit<Env,"GOOGLE_SERVICE_ACCOUNT_JSON"|"PLAY_PACKAGE_NAME"> & {
  ADMIN_ACCESS_ISSUER:string;
  ADMIN_ACCESS_AUD:string;
  ADMIN_SUPPORT_V1?:string;
  ADMIN_EMERGENCY_V1?:string;
  ADMIN_ANNOUNCEMENTS_V1?:string;
  ADMIN_INSIGHTS_V1?:string;
  ADMIN_ROSTER_V1?:string;
  ADMIN_RECOVERY_V1?:string;
  ADMIN_QUEUE_KEY?:string;
  ADMIN_LEAGUE_V1?:string;
  ADMIN_ECONOMY_V1?:string;
  ADMIN_ACTIVITY_ARCHIVE?:R2Bucket;
  ADMIN_TRENDS_V1?:string;
  ADMIN_WEBSITE_TOKEN?:string;
  ADMIN_EVENTS_V1?:string;
  ADMIN_PLAYER_LIMITS_V1?:string;
  ADMIN_SERVICE_ACCOUNT_JSON:string;
};
type SigningKey = JsonWebKey & {kid:string};
let cached:{issuer:string;keys:SigningKey[];until:number}|undefined;

function bytes(value:string) {
  if(!/^[A-Za-z0-9_-]+$/.test(value))throw Error("Invalid encoding");
  return Uint8Array.from(atob(value.replace(/-/g,"+").replace(/_/g,"/")+"=".repeat((4-value.length%4)%4)),c=>c.charCodeAt(0));
}
function json(value:string) { return JSON.parse(new TextDecoder().decode(bytes(value))); }

// Only contact the configured team. Never follow a key URL from an assertion.
export async function accessAllowed(request:Request,env:OwnerEnv):Promise<boolean>{
  const issuer=env.ADMIN_ACCESS_ISSUER, audience=env.ADMIN_ACCESS_AUD;
  const assertion=request.headers.get("Cf-Access-Jwt-Assertion");
  if(!assertion||assertion.length>16384||!audience||!env.ADMIN_EMAIL||
      !/^https:\/\/[a-z0-9-]+\.cloudflareaccess\.com$/.test(issuer))return false;
  try {
    const parts=assertion.split(".");
    if(parts.length!==3)return false;
    const [h,p,s]=parts,header=json(h),claims=json(p),now=Math.floor(Date.now()/1000);
    if(header.alg!=="RS256"||!header.kid||typeof header.kid!=="string"||header.crit||
       claims.iss!==issuer||!Array.isArray(claims.aud)||!claims.aud.includes(audience)||
       claims.type!=="app"||typeof claims.sub!=="string"||!claims.sub||
       claims.email?.toLowerCase()!==env.ADMIN_EMAIL.toLowerCase()||
       !Number.isSafeInteger(claims.exp)||claims.exp<=now||
       !Number.isSafeInteger(claims.iat)||claims.iat>now+30||
       (claims.nbf!==undefined&&(!Number.isSafeInteger(claims.nbf)||claims.nbf>now)))return false;
    if(!cached||cached.issuer!==issuer||cached.until<=now){
      const response=await fetch(issuer+"/cdn-cgi/access/certs",{redirect:"manual"});
      if(!response.ok)return false;
      const {keys}=await response.json<{keys:SigningKey[]}>();
      if(!Array.isArray(keys)||!keys.length)return false;
      cached={issuer,keys,until:now+300};
    }
    const key=cached.keys.find(k=>k.kid===header.kid&&k.kty==="RSA"&&(!k.use||k.use==="sig"));
    if(!key)return false;
    const pub=await crypto.subtle.importKey("jwk",key,{name:"RSASSA-PKCS1-v1_5",hash:"SHA-256"},false,["verify"]);
    return await crypto.subtle.verify("RSASSA-PKCS1-v1_5",pub,bytes(s),new TextEncoder().encode(h+"."+p));
  }catch{return false}
}

export async function ownerQuota(db:FirestoreRestClient,now=Date.now()){
  const path="admin_security/access_rate";
  const minute=Math.floor(now/60000);
  return db.runTransaction(async tx=>{
    const previous=(await tx.get(path)).data();
    const used=previous?.minute===minute?Number(previous.count):0;
    if(!Number.isSafeInteger(used)||used<0||used>=60)return false;
    tx.set(path,{minute,count:used+1});
    return true;
  });
}

export default {
  async fetch(request:Request,env:OwnerEnv){
    const url=new URL(request.url),route=url.pathname.replace(/^\/+|\/+$/g,"");
    const reject=(status:number)=>new Response(null,{status,headers:{"Cache-Control":"no-store"}});
    if(!env.ADMIN_HOST||url.origin!=="https://"+env.ADMIN_HOST||
       !/^admin(\/(config|offer|security|legal|flags|operations|player|support|emergency|notice|insights|roster|queue|season|economy|events|archive|snapshot|website))?$/.test(route))return reject(404);
    if(env.ADMIN_LOCKDOWN==="true"||!env.ADMIN_UID||!env.ADMIN_SERVICE_ACCOUNT_JSON||!await accessAllowed(request,env))return reject(403);
    try{
      const account=parseServiceAccount(env.ADMIN_SERVICE_ACCOUNT_JSON);
      if(account.project_id!==env.FIREBASE_PROJECT_ID)return reject(403);
      const token=()=>getGoogleAccessToken(account,["https://www.googleapis.com/auth/datastore","https://www.googleapis.com/auth/identitytoolkit"]);
      const db=new FirestoreRestClient(env.FIREBASE_PROJECT_ID,env.FIRESTORE_DATABASE_ID,token);
      if(!await ownerQuota(db))return reject(429);
      const adapter:Env={...env,GOOGLE_SERVICE_ACCOUNT_JSON:env.ADMIN_SERVICE_ACCOUNT_JSON,PLAY_PACKAGE_NAME:""};
      return await manage(request,adapter,route,()=>db,()=>readRequestData(request,
        route==="admin/legal"||route==="admin/security"?98304:32768),token,{
          support:env.ADMIN_SUPPORT_V1==="true",playerLimits:env.ADMIN_PLAYER_LIMITS_V1==="true",emergency:env.ADMIN_EMERGENCY_V1==="true",
          announcements:env.ADMIN_ANNOUNCEMENTS_V1==="true",analytics:env.ADMIN_INSIGHTS_V1==="true",
          privateRoster:env.ADMIN_ROSTER_V1==="true",remedies:env.ADMIN_RECOVERY_V1==="true",
          archive:env.ADMIN_ACTIVITY_ARCHIVE,trends:env.ADMIN_TRENDS_V1==="true",websiteToken:env.ADMIN_WEBSITE_TOKEN,
          queueSecret:env.ADMIN_QUEUE_KEY,events:env.ADMIN_EVENTS_V1==="true",economy:env.ADMIN_ECONOMY_V1==="true",season:env.ADMIN_LEAGUE_V1==="true"
        });
    }catch{return reject(503)}
  }
};
