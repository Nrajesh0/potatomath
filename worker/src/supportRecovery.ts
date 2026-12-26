import { ReceiptBatch } from "./rewardReceipts";
import { reserve } from "./adminEconomy";
import { sha256Hex } from "./catalog";
import { devicePath } from "./deviceSession";
import type { FirestoreTx, DocData } from "./firestoreRest";
import { SERVER_TIMESTAMP } from "./firestoreRest";
import { reconcileRewardHolds } from "./rewardRecovery";
import { prepareReward,validItem,count } from "./redeem";
import { prizeBalance } from "./potatoLeague";

function wallet(profile:DocData){
  const keys=["sparkCoins","sparkGems","heldCoins","heldGems","earnedCoins","earnedGems",
    "purchasedCoins","purchasedGems","spentCoins","spentGems","refundDebtCoins","refundDebtGems"];
  return Object.fromEntries(keys.map(key=>[key,Number(profile[key]??0)]));
}

async function recovery(tx:FirestoreTx,uid:string,p:DocData,commit:boolean){
  const day=Math.floor(Date.now()/86400000);
  const transferred=p.offlineTransferDay===day?Number(p.offlineTransferCoins??0):0;
  const gems=p.offlineTransferDay===day?Number(p.offlineTransferGems??0):0;
  const id=String(p.backupSnapshotId??"");
  const root="users/"+uid;
  if(!count(transferred,2147483647)||!count(gems,2147483647)||id&&!/^[a-zA-Z0-9_-]{1,128}$/.test(id))throw Error("Conflict");
  const preview={query:tx.query.bind(tx),getAll:tx.getAll.bind(tx),create:()=>{},update:()=>{}};
  const batch=new ReceiptBatch(tx);
  const r=await reconcileRewardHolds(commit?tx:preview,uid,id?root+"/backup_snapshots/"+id:root,p,transferred,new Set(),gems,20,batch);
  if(!r.resolved.size)return null;
  const heldCoins=Number(p.heldCoins??0)-r.coins,heldGems=Number(p.heldGems??0)-r.gems;
  if(heldCoins<Number(p.refundDebtCoins??0)||heldGems<Number(p.refundDebtGems??0))throw Error("Conflict");
  const patch=prizeBalance({...p,heldCoins,heldGems},r.credited,r.creditedGems);
  if(!count(patch.sparkCoins,100000000)||!count(patch.sparkGems,10000000)||!count(patch.earnedGems,2147483647)||!count(patch.earnedCoins,2147483647)||
    patch.pendingSpendConflict)throw Error("Conflict");
  if(commit)batch.flush(p,patch);
  if(commit)tx.update(root,{...patch,
    ...(r.bonusDue?{rewardQueued:true,rewardNext:Math.min(r.bonusDue,Number(p.rewardNext)||r.bonusDue)}:{}),
    ...(r.solved?{trainingSolvedClaimed:Number(p.trainingSolvedClaimed??0)+r.solved}:{}),
    ...(r.freeze?{streakFreezes:Math.min(2,Number(p.streakFreezes??1)+1)}:{}),offlineTransferDay:day,offlineTransferCoins:transferred+r.credited,
    offlineTransferGems:gems+r.creditedGems,rewardRecoveryCursor:r.cursor});
  return {freeze:r.freeze,solved:r.solved,credit:r.credited,creditGems:r.creditedGems,clearedCoins:r.coins,clearedGems:r.gems,duplicates:r.duplicates.size,
    evidence:await sha256Hex(JSON.stringify([...r.resolved].sort()))};
}

export async function recoveryView(tx:FirestoreTx,uid:string,p:DocData){
  const device=(await tx.get(devicePath(uid))).data();
  const w=wallet(p);
  const safe=!p.pendingSpendConflict&&Object.values(w).every(v=>count(v,2147483647));
  const review=safe&&(w.heldCoins>w.refundDebtCoins||w.heldGems>w.refundDebtGems)
    ?await recovery(tx,uid,p,false):null;
  const stamp=await sha256Hex(JSON.stringify([w,p.syncVersion,p.unlockedRewardIds??[],p.backupSnapshotId??"",
    device?.generation??"",device?.authTime??0,review]));
  return {stamp,review,device:!!device&&Number(device.authTime)>0,
    grant:safe&&!w.heldCoins&&!w.heldGems&&!w.refundDebtCoins&&!w.refundDebtGems};
}

export async function remedy(tx:FirestoreTx,uid:string,p:DocData,b:any){
  const current=await recoveryView(tx,uid,p);
  if(current.stamp!==b.stamp)throw Error("Conflict");
  if(b.action==="revoke"){
    if(!current.device)throw Error("Conflict");
    tx.set(devicePath(uid),{authTime:-2,revokedThrough:Math.floor(Date.now()/1000),
      generation:crypto.randomUUID(),generationStartedMillis:Date.now()});
    return {before:"active",after:"reauthentication required"};
  }
  if(b.action==="recover"){
    if(!current.review)throw Error("Conflict");
    const done=await recovery(tx,uid,p,true);
    if(JSON.stringify(done)!==JSON.stringify(current.review))throw Error("Conflict");
    return {before:wallet(p),after:done};
  }
  const {coins,gems,item}=b;
  if(b.action!=="grant"||!current.grant||!count(coins,5000)||!count(gems,250)||!validItem(item))throw Error("Invalid award");
  const grant=prepareReward(p,coins,gems,item);
  if(!grant||grant.added!==item||grant.patch.pendingSpendConflict||
     grant.patch.sparkCoins!==Number(p.sparkCoins)+coins||grant.patch.sparkGems!==Number(p.sparkGems)+gems)throw Error("Conflict");
  const day=Math.floor(Date.now()/86400000);
  const root="users/"+uid,id="support_"+b.operation;
  // Restrict immediate corrections to one per player per UTC day, across reopened cases.
  const limit=root+"/admin_support/grant_"+day;
  if((await tx.get(limit)).exists)throw Error("Daily limit");
  await reserve(tx,day,coins,gems);
  tx.create(limit,{operation:b.operation});
  tx.create(root+"/claimed_rewards/"+id,{eventId:id,claimedAt:SERVER_TIMESTAMP,coins,gems,itemId:item});
  tx.create(root+"/currency_events/"+id,{userId:uid,eventId:id,sourceType:"SUPPORT_GRANT",sourceId:item||id,
    direction:"EARN",syncStatus:"ACCEPTED",coinsDelta:coins,gemsDelta:gems,epochDay:day,
    createdAtMillis:Date.now(),recordedAt:SERVER_TIMESTAMP});
  tx.update(root,grant.patch);
  return {before:wallet(p),after:{...wallet({...p,...grant.patch}),item}};
}
