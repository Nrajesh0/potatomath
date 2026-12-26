import { limitsPath,readLimits,updateLimits } from "./playerLimits";
import { recoveryView, remedy } from "./supportRecovery";
import { safetyPath, type Safety } from "./playerSafety";
import type { FirestoreTx, FirestoreRestClient } from "./firestoreRest";
import { testerAccess } from "./developers";
import { sha256Hex } from "./catalog";

const uidPattern=/^[A-Za-z0-9_-]{1,128}$/;
const reasons={
  restrict:["Unfair play","Harassment","Promotional abuse"],
  lift:["Appeal accepted","Review complete"],
  revoke:["Lost device","Player request"],
  grant:["Verified missing reward","Support compensation"],
  recover:["Verified reward evidence"],
  hide:["Abusive name","Impersonation","Personal information"],
  restore:["Appeal accepted","Name corrected"],
  dismiss:["No violation","Insufficient evidence"],
  tester:["Approved test","Testing ended","Permission change"],
  open:["Payment","Sync","Reward","Account","Moderation"],
  resolve:["Resolved","Duplicate","No action required"]
};
type Action=keyof typeof reasons;
function evidence(s:Safety) {
  return (["league","rivals"] as const).flatMap(mode=>{
    const record=s[mode];
    return record?[{mode,label:String(record.label).slice(0,120),at:record.at}]:[];
  });
}

async function state(tx:FirestoreTx,uid:string,legacy:string,restrictions:boolean){
  if(!uidPattern.test(uid))throw Error("Invalid account");
  const [account,snapshot,record,limits]=await tx.getAll("users/"+uid,safetyPath(uid),"users/"+uid+"/admin_support/current",...(restrictions?[limitsPath(uid)]:[]));
  if(!account.exists||account.data()?.deletingAccount||!account.data()?.syncVersion)throw Error("Conflict");
  const safety=(snapshot.data()??{}) as Safety;
  const tester=await testerAccess(tx,uid,legacy);
  const view={uid,limits:restrictions?readLimits(limits?.data()):undefined,hidden:safety.hideNames===true,pending:safety.pending===true,evidence:evidence(safety),
    tester,caseType:record.data()?.caseType??null,revision:Number(record.data()?.revision??0)};
  return {view,safety,profile:account.data()!,version:await sha256Hex(JSON.stringify([account.createTime??"",view]))};
}
export async function supportView(tx:FirestoreTx,uid:string,legacy:string,remedies=false,restrictions=false){
  const {view,version,profile}=await state(tx,uid,legacy,restrictions);
  const recovery=remedies&&["Account","Reward"].includes(String(view.caseType))?await recoveryView(tx,uid,profile):undefined;
  return {...view,version,recovery};
}

export async function reports(db:FirestoreRestClient,after:string){
  if(after&&!uidPattern.test(after))throw Error("Invalid cursor");
  const page=await db.pendingSafety(after);
  const rows=[];
  for(const doc of page.slice(0,10)){
    const uid=doc.path.split("/")[1];
    if(!uidPattern.test(uid)||doc.path!==safetyPath(uid))continue;
    const safety=(doc.data()??{}) as Safety;
    if(safety.pending)rows.push({uid,evidence:evidence(safety)});
  }
  return {rows,next:page.length>10?page[9].path.split("/")[1]:null};
}

export async function changeSupport(tx:FirestoreTx,b:any,legacy:string,remedies=false,restrictions=false){
  if(!b||typeof b.uid!=="string"||!uidPattern.test(b.uid)||typeof b.action!=="string"||
    !Object.hasOwn(reasons,b.action)||typeof b.operation!=="string"||
    !/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/.test(b.operation))throw Error("Invalid action");
  const action=b.action as Action;
  if(!reasons[action].includes(b.reason))throw Error("Invalid reason");
  const path="users/"+b.uid+"/admin_support/";
  const {view,safety,version,profile}=await state(tx,b.uid,legacy,restrictions);
  if(version!==b.version||!Number.isSafeInteger(view.revision)||(await tx.get(path+b.operation)).exists)throw Error("Conflict");
  const revision=view.revision+1;
  let caseType=view.caseType;
  let before:unknown,after:unknown;
  if(action==="restrict"||action==="lift"){
    if(!restrictions||caseType!=="Moderation")throw Error("Conflict");
    ({before,after}=await updateLimits(tx,b.uid,b));
    caseType=null;
  }else if(action==="grant"||action==="recover"||action==="revoke"){
    if(!remedies||caseType!==(action==="revoke"?"Account":"Reward"))throw Error("Conflict");
    ({before,after}=await remedy(tx,b.uid,profile,b));
    caseType=null;
  }else if(action==="tester"){
    const t=b.tester;
    if(!t||![t.enabled,t.coins,t.gems,t.characters].every(v=>typeof v==="boolean")||
      (!t.enabled&&(t.coins||t.gems||t.characters)))throw Error("Invalid permissions");
    before=view.tester;
    after={enabled:t.enabled,coins:t.coins,gems:t.gems,characters:t.characters};
    tx.set("dev_testers/"+b.uid,{enabled:t.enabled,allowTestCoins:t.coins,allowTestGems:t.gems,allowDevCharacters:t.characters},{merge:true});
  }else if(action==="open"||action==="resolve"){
    if((action==="open")!==!caseType)throw Error("Conflict");
    before=caseType;
    after=caseType=action==="open"?b.reason:null;
  }else{
    if(action==="dismiss"&&!view.pending||action==="restore"&&(!view.hidden||view.pending)||action==="hide"&&view.hidden&&!view.pending)throw Error("Conflict");
    before={hidden:view.hidden,pending:view.pending};
    safety.pending=false;
    if(action!=="dismiss")safety.hideNames=action==="hide";
    delete safety.league;
    delete safety.rivals;
    after={hidden:safety.hideNames===true,pending:false};
    tx.set(safetyPath(b.uid),{...safety});
  }
  const at=Date.now();
  tx.set(path+"current",{revision,caseType,at});
  tx.create(path+b.operation,{action,reason:b.reason,before,after,revision,at});
  return {ok:true,revision};
}
export {reasons};
