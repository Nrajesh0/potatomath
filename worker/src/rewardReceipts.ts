import { ALLOWED_GAME_MODES, safeFirestoreDocId, sha256Hex, limitOfflineTransfer, IncomingCurrencyEvent } from "./catalog";
import { DocData, FirestoreTx, SERVER_TIMESTAMP } from "./firestoreRest";

export const DAY = 86400000;
const sources = new Set(("SESSION DAILY_MISSION WEEKLY_MISSION DAILY_MILESTONE_CHEST WEEKLY_ALL_MISSIONS_GEM "+
 "QUEST_FIRST_CLEAR QUEST_REPLAY CHAPTER_CHEST DAILY_CHALLENGE_MEDAL DAILY_ARCADE_BONUS BOT_DAILY_WIN BOT_REPEAT_WIN "+
 "FREYA_STREAK STREAK_DAY STREAK_MILESTONE LEVEL_UP LEVEL_UP_BONUS TRAINING_BONUS SPLIT_DUEL_BONUS MISTAKE_MASTERY HIGH_FIVE "+
 "EXAM_LESSON_FIRST EXAM_LESSON_REPLAY ONBOARDING_WELCOME INBOX_GIFT PUBLIC_PROMO LEAGUE_PRIZE RIVALS_REWARD SUPPORT_GRANT TESTER_COINS TESTER_GEMS "+
 "MASCOT_PURCHASE REWARD_PURCHASE STREAK_FREEZE_BUY PRESTIGE_STAR_BUY LEGACY_BALANCE LEGACY_SPEND").split(" "));
const number=(n:unknown)=>typeof n==="number" && Number.isSafeInteger(n) && n>=0?n:0;
const attempts=[60000,300000,1800000];
// Allocate only the actual decrease in refund debt, in settlement order.
// Stage receipt writes until the final wallet is known, still inside the transaction.
export class ReceiptBatch {
  readonly counts:Record<string,number>={};
  count(source:unknown,outcome:"held"|"credited"|"bonus"|"carry"|"recovered"|"duplicate"|"adjusted"){
    if(source==="TESTER_COINS"||source==="TESTER_GEMS")return;
    const key=(typeof source==="string"&&sources.has(source)?source:"OTHER")+"."+outcome;
    this.counts[key]=(this.counts[key]??0)+1;
  }
  private rows: Array<{path:string, fields:DocData, prior:DocData, create:boolean}>=[];
  constructor(private tx:Pick<FirestoreTx,"create"|"update">){}
  add(path:string,fields:DocData,prior:DocData={},create=false){
    this.rows.push({path,fields,prior,create});
  }
  flush(before:DocData,after:DocData){
    let coins=Math.max(0,number(before.refundDebtCoins)-number(after.refundDebtCoins));
    let gems=Math.max(0,number(before.refundDebtGems)-number(after.refundDebtGems));
    for(const {path,fields,prior,create} of this.rows){
      if(fields.direction!=="SPEND"&&fields.syncStatus!=="DUPLICATE_IGNORED"){
        const source=fields.sourceType??prior.sourceType;
        if(create)this.count(source,fields.reviewCoins||fields.reviewGems?"adjusted":"credited");
        else if(fields.previousStatus==="HELD"||fields.reconciledAt)this.count(source,"recovered");
        if(fields.bonusPending&&!prior.bonusPending)this.count(source,"bonus");
        if(create&&(fields.carryCoins||fields.carryGems))this.count(source,"carry");
        const c=Math.min(coins,Math.max(0,number(fields.serverCoinsDelta)-number(prior.serverCoinsDelta)));
        const g=Math.min(gems,Math.max(0,number(fields.serverGemsDelta)-number(prior.serverGemsDelta)));
        if(c)fields.refundCoins=number(prior.refundCoins)+c;
        if(g)fields.refundGems=number(prior.refundGems)+g;
        coins-=c;gems-=g;
      }
      if(create)this.tx.create(path,fields);
      else this.tx.update(path,fields);
    }
    this.rows=[];
  }
}

export function retryAt(n:number, now:number) {return n<attempts.length ? now+attempts[n] : 0}

export function proofFor(ev:IncomingCurrencyEvent) {
  // Never retain arbitrary client metadata, questions, answer text or authentication material.
  const proof:DocData={};
  for (const k of ["sessionTimestamp","correctCount","wrongCount","maxCombo","elapsedSeconds","solvedCount","workoutStepBit","streak","practice","earnedDay"]) {
    if (Number.isSafeInteger(ev.metadata[k])) proof[k]=ev.metadata[k];
  }
  for (const k of ["sessionMode","mode","difficulty","mascotId"]) {
    const v=ev.metadata[k];
    if(typeof v==="string" && /^[A-Za-z0-9_]{1,60}$/.test(v))proof[k]=v;
  }
  return proof;
}

export function receipt(ev:IncomingCurrencyEvent,coins:number,gems:number,at:number){
  return {receiptVersion:1,pricingVersion:1,transferDay:Math.floor(at/DAY),requestedCoins:ev.coinsDelta,requestedGems:ev.gemsDelta,
    serverCoinsDelta:coins,serverGemsDelta:gems,decisionAt:at,checks:0};
}

export async function describeReward(d:DocData,path:string) {
  const source=sources.has(String(d.sourceType))?String(d.sourceType):"WALLET";
  const mode=source==="SESSION"&&ALLOWED_GAME_MODES.has(String(d.sourceId))?String(d.sourceId):"";
  const status=String(d.syncStatus);
  const accepted=status==="ACCEPTED";
  const coins=accepted?number(d.serverCoinsDelta??d.coinsDelta):0;
  const gems=accepted?number(d.serverGemsDelta??d.gemsDelta):0;
  const waitingCoins=number(d.carryCoins),waitingGems=number(d.carryGems);
  const attempt=number(d.checks);
  const at=number(d.recordedAt)||number(d.decisionAt)||number(d.createdAtMillis);
  const state=status==="DUPLICATE_IGNORED"?"Already counted":status==="REVERTED"?"Reversed":
    status==="HELD"?(number(d.retryAt)>0?"Checking progress":"Needs review"):
    !accepted?"Unknown":d.direction==="SPEND"?"Spent":
    waitingCoins+waitingGems>0?"Daily limit":d.bonusPending===true?"Checking bonus":
    d.bonusUnverified===true?"Base credited":d.reconciledAt?"Recovered":
    d.receiptVersion===1&&(d.requestedCoins!==coins||d.requestedGems!==gems)?"Adjusted":"Credited";
  return {source,mode,state,at,coins,gems,waitingCoins,waitingGems,
    refundCoins:number(d.refundCoins),refundGems:number(d.refundGems),
    originalRef:typeof d.originalRef==="string"&&/^[a-f0-9]{12}$/.test(d.originalRef)?d.originalRef:"",
    reason:status==="HELD"?(source==="TRAINING_BONUS"?"Practice evidence":source==="TESTER_COINS"?"Tester eligibility":
      source==="SESSION"?"Game evidence":"Reward evidence"):waitingCoins+waitingGems?"Transfer limit":
      d.bonusPending||d.bonusUnverified?"Companion":"",
    reviewCoins:number(d.reviewCoins),reviewGems:number(d.reviewGems),
    requestedCoins:number(d.requestedCoins??d.coinsDelta),requestedGems:number(d.requestedGems??d.gemsDelta),
    attempt,next:number(d.retryAt),resolved:number(d.reconciledAt),ref:(await sha256Hex(path)).slice(0,12)};
}

export async function history(tx:FirestoreTx,uid:string){
  const root="users/"+uid;
  const profile=(await tx.get(root)).data();
  if(!profile||profile.deletingAccount)return {version:1,rows:[]};
  const rows=await tx.query(root+"/currency_events",[],30,["recordedAt"]);
  const held=profile.heldCoins||profile.heldGems?
    await tx.query(root+"/currency_events",[{field:"syncStatus",op:"EQUAL",value:"HELD"}],10):[];
  const pending=profile.rewardQueued?
    await tx.query(root+"/currency_events",[{field:"rewardPending",op:"EQUAL",value:true}],15):[];
  const unique=new Map([...held,...pending,...rows].map(row=>[row.path,row]));
  return {version:1,rows:await Promise.all([...unique.values()].map(row=>describeReward(row.data()!,row.path)))};
}

// Replay only amounts reserved by this Worker. Never infer a debt from the
// client request, account total or last reason. A row is both receipt and lock.
export async function drainRewards(tx:FirestoreTx,uid:string,p:DocData,day:number,now:number,
  transferred:number, transferredGems:number,held:number,heldGems:number,batch:ReceiptBatch) {
  const root="users/"+uid;
  const out={coins:0,gems:0,cleared:0,clearedGems:0,queued:false,next:0,cursor:""};
  if(!p.rewardQueued)return out;
  if(number(p.rewardNext)>now){out.queued=true;out.next=number(p.rewardNext);out.cursor=String(p.rewardQueueCursor??"");return out}
  const cursor=String(p.rewardQueueCursor??"");
  const rows=await tx.query(root+"/currency_events",[{field:"rewardPending",op:"EQUAL",value:true}],9,[],
    /^[a-zA-Z0-9_:-]{1,120}$/.test(cursor)?cursor:undefined);
  if(rows.length>8||cursor){out.queued=true;out.next=rows.length>8?now+60000:now+1800000}
  if(rows.length>8)out.cursor=rows[7].id;
  for(const row of rows.slice(0,8)){
    const d=row.data();
    if(!d||d.receiptVersion!==1||d.userId!==uid||d.direction!=="EARN"||d.syncStatus!=="ACCEPTED"||
       d.rewardPending!==true||row.id!==await safeFirestoreDocId(String(d.eventId)))continue;
    const keep=(at:number)=>{out.queued=true;if(at&&(!out.next||out.next>at))out.next=at};
    if(number(d.retryAt)>now){keep(number(d.retryAt));continue}
    const oldCoins=number(d.carryCoins),oldGems=number(d.carryGems);
    if(oldCoins>held-out.cleared||oldGems>heldGems-out.clearedGems||
      oldCoins+number(d.serverCoinsDelta)!==d.verifiedCoins||oldGems+number(d.serverGemsDelta)!==d.verifiedGems) {
      keep((day+1)*DAY);continue;
    }
    let bonus=0,pending=d.bonusPending===true;
    const checks=number(d.checks)+1;
    if(pending && d.sourceType==="SESSION" && typeof d.bonusId==="string" && /^mascot_[a-z0-9_]{1,50}$/.test(d.bonusId)){
      const key="unlock:"+d.bonusId;
      const claim=(await tx.get(root+"/claimed_rewards/"+key)).data();
      // Never apply an item acquired after the game or one that was reversed.
      if(claim?.userId===uid&&claim.claimKey===key&&claim.sourceType==="MASCOT_PURCHASE"&&
          number(claim.claimedAt)>0 && number(claim.claimedAt)<=number(d.gameAt)&&
          Array.isArray(p.unlockedRewardIds)&&p.unlockedRewardIds.includes(d.bonusId)){
        bonus=number(d.bonusAmount);pending=false;
      }
    }
    const unverified=pending&&checks>=3;
    if(unverified)pending=false;
    const cap=limitOfflineTransfer(oldCoins+bonus,oldGems,transferred+out.coins,transferredGems+out.gems);
    const carryCoins=oldCoins+bonus-cap.coins,carryGems=oldGems-cap.gems;
    const coins=number(d.serverCoinsDelta)+cap.coins,gems=number(d.serverGemsDelta)+cap.gems;
    out.coins+=cap.coins;out.gems+=cap.gems;
    out.cleared+=oldCoins-carryCoins;out.clearedGems+=oldGems-carryGems;
    const next=carryCoins+carryGems?(day+1)*DAY:pending?retryAt(checks,now):0;
    if(next)keep(next);
    batch.add(row.path,{transferDay:day,carryCoins,carryGems,checks,rewardPending:!!next,retryAt:next,
      bonusPending:pending,bonusUnverified:unverified||d.bonusUnverified===true,
      verifiedCoins:coins+carryCoins,coinsDelta:coins,gemsDelta:gems,serverCoinsDelta:coins,serverGemsDelta:gems,
      ...(cap.coins||cap.gems?{reconciledAt:SERVER_TIMESTAMP}:{})},d);
  }
  return out;
}
