import type { FirestoreTx, FirestoreDocSnapshot } from "./firestoreRest";
import { sha256Hex } from "./catalog";

const paths={delivery:"play_delivery_jobs",pending:"play_pending_jobs",refund:"play_refund_retry_jobs",deletion:"account_deletion_jobs"};
type Queue=keyof typeof paths;
const conflict=()=>new Error("Conflict");
const utf8=new TextEncoder();

function validId(q:Queue,id:string){
  return typeof id==="string"&&(q==="deletion"?/^[a-zA-Z0-9_-]{1,128}$/:q==="refund"?/^[a-f0-9]{64}_\d{1,16}$/:/^[a-f0-9]{64}$/).test(id);
}

// Keep job IDs and pagination cursors private, even for read-only deletion jobs.
async function handles(secret:string,session:string,q:Queue,mode:string){
  if(!session||!secret||!/^[0-9a-f]{64}$/.test(secret))throw conflict();
  const key=await crypto.subtle.importKey("raw",Uint8Array.from(secret.match(/../g)!,s=>parseInt(s,16)),"AES-GCM",false,["encrypt","decrypt"]);
  const additionalData=utf8.encode(JSON.stringify(["owner-queue-v1",session,q,mode]));
  return {
    async seal(id:string,type:string,version=""){
      if(!validId(q,id))throw conflict();
      const iv=crypto.getRandomValues(new Uint8Array(12));
      const payload=utf8.encode(JSON.stringify({id,type,version,until:Date.now()+300000}));
      const bytes=await crypto.subtle.encrypt({name:"AES-GCM",iv,additionalData},key,payload);
      return btoa(String.fromCharCode(...iv,...new Uint8Array(bytes)));
    },
    async open(handle:string,kind:string){
      try{
        if(typeof handle!=="string"||handle.length>1024)throw conflict();
        const bytes=Uint8Array.from(atob(handle),c=>c.charCodeAt(0));
        const raw=await crypto.subtle.decrypt({name:"AES-GCM",iv:bytes.slice(0,12),additionalData},key,bytes.slice(12));
        const value=JSON.parse(new TextDecoder().decode(raw));
        if(value.type!==kind||value.until<=Date.now()||!validId(q,value.id))throw conflict();
        return value as {id:string;version:string};
      }catch{throw conflict()}
    }
  };
}
function snapshot(doc:FirestoreDocSnapshot){
  const d=doc.data()??{};
  return sha256Hex(JSON.stringify([doc.path,doc.createTime,d.attempts,d.needsReview,d.nextAttemptMillis,d.userId,d.lastOwnerRetry,d.partial,d.productId,d.voidedMillis]));
}
function eligible(doc:FirestoreDocSnapshot){
  const d=doc.data();
  return d?.needsReview===true&&d.nextAttemptMillis===Number.MAX_SAFE_INTEGER&&
    Number.isSafeInteger(d.attempts)&&Number(d.attempts)>0&&Date.now()-Number(d.lastOwnerRetry??0)>=3600000;
}

export async function queueAction(tx:FirestoreTx,b:any,session:string,secret:string){
  if(typeof b?.queue!=="string"||!Object.hasOwn(paths,b.queue)||!["all","review"].includes(b.mode))throw conflict();
  const queue=b.queue as Queue,path=paths[queue],refs=await handles(secret,session,queue,b.mode);
  if(b.action==="read"){
    const after=b.cursor?(await refs.open(b.cursor,"cursor")).id:undefined;
    const page=await tx.query(path,b.mode==="review"?[{field:"needsReview",op:"EQUAL",value:true}]:[],11,[],after);
    const rows=await Promise.all(page.slice(0,10).map(async doc=>{
      const d=doc.data()??{},next=Number(d.nextAttemptMillis),version=await snapshot(doc);
      return {ref:version.slice(0,10),created:Date.parse(doc.createTime??"")||null,
        attempts:Number.isSafeInteger(d.attempts)?d.attempts:null,
        next:Number.isSafeInteger(next)&&next>=0&&next<8640000000000000?next:null,
        review:d.needsReview===true,purge:queue==="deletion"&&Number(d.purgeAfterMillis)>0,
        retry:queue!=="deletion"&&eligible(doc)?await refs.seal(doc.id,"retry",version):null};
    }));
    return {rows,next:page.length>10?await refs.seal(page[9].id,"cursor"):null,checkedAt:Date.now()};
  }
  if(queue==="deletion"||b.action!=="retry"||!["Provider status checked","Configuration corrected","Incident resolved"].includes(b.reason)||
    typeof b.operation!=="string"||!/^[a-f0-9-]{36}$/.test(b.operation))throw conflict();
  const {id,version}=await refs.open(b.handle,"retry");
  const job=await tx.get(path+"/"+id);
  if(!eligible(job)||version!==await snapshot(job))throw conflict();
  const d=job.data()!,uid=d.userId;
  if(typeof uid!=="string"||!/^[a-zA-Z0-9_-]{1,128}$/.test(uid)||uid==="__deleted__")throw conflict();
  const hash=id.split("_")[0];
  const [account,source]=await tx.getAll("users/"+uid,
    queue==="pending"?"users/"+uid+"/pending_purchases/"+hash:"play_purchase_tokens/"+hash);
  const saved=source.data(),token=queue==="pending"?saved?.purchaseToken:d.purchaseToken;
  if(!account.exists||account.data()?.deletingAccount||!saved||saved.userId!==uid||
    typeof token!=="string"||!token||await sha256Hex(token)!==hash||
    (queue==="delivery"&&(!d.productId||saved.productId!==d.productId||saved.refunded===true))||
    (queue==="refund"&&(saved.refunded===true||d.tokenHash!==hash||id!==hash+"_"+d.voidedMillis)))throw conflict();
  const now=Date.now();
  tx.update(job.path,{needsReview:false,nextAttemptMillis:now,lastOwnerRetry:now});
  tx.create("admin_queue_log/"+b.operation,{at:now,queue,reason:b.reason,ref:version.slice(0,10),attempts:d.attempts});
  return {ok:true};
}
