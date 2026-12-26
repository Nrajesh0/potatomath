import {advanceCheckpoint} from "./adminSecurity";
import type {FirestoreRestClient} from "./firestoreRest";

// A dedicated locked bucket per environment. Reverse order puts the newest first.
const prefix="owner-activity/v1/";
function key(sequence:number){
  return prefix+String(Number.MAX_SAFE_INTEGER-sequence).padStart(16,"0")+".json";
}
export async function archiveCheckpoint(db:FirestoreRestClient,bucket:R2Bucket){
  const [last]=(await bucket.list({prefix,limit:1})).objects;
  let prior={sequence:0,digest:""};
  if(last){
    const previous=await bucket.get(last.key);
    if(!previous)throw Error("Archive");
    prior=await previous.json<typeof prior>();
    if(!Number.isSafeInteger(prior.sequence)||prior.sequence<1||last.key!==key(prior.sequence)||
      typeof prior.digest!=="string"||!/^[A-Za-z0-9+/]{43}=$/.test(prior.digest))throw Error("Archive");
  }
  const next=await db.runTransaction(tx=>advanceCheckpoint(tx,prior));
  if(next.sequence>prior.sequence){
    const stored=await bucket.put(key(next.sequence),JSON.stringify({sequence:next.sequence,digest:next.digest,at:Date.now()}),
      {onlyIf:{etagDoesNotMatch:"*"}});
    if(!stored)throw Error("Conflict");
  }
  return {...next,previous:prior.sequence};
}
