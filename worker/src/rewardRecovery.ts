import { ReceiptBatch, retryAt } from "./rewardReceipts";
import { aged } from "./commerceMonitoring";
import { BOT_REWARD_COINS, DAILY_MEDAL_BONUSES, ALLOWED_GAME_MODES, evaluateIncomingEvent, evidencePaths, IncomingCurrencyEvent, limitOfflineTransfer,
  safeFirestoreDocId, sha256Hex, validateActivity } from "./catalog";
import { DocData, FirestoreTx, SERVER_TIMESTAMP } from "./firestoreRest";

export const COIN_REVIEW_THRESHOLD = 10_000;

const simple = new Set(["DAILY_MISSION","WEEKLY_MISSION","WEEKLY_ALL_MISSIONS_GEM",
  "DAILY_MILESTONE_CHEST","EXAM_LESSON_FIRST","EXAM_LESSON_REPLAY","ONBOARDING_WELCOME",
  "LEVEL_UP","LEVEL_UP_BONUS","HIGH_FIVE","SPLIT_DUEL_BONUS","CHAPTER_CHEST","STREAK_MILESTONE"]);
const linked = new Set(["SESSION","QUEST_FIRST_CLEAR","QUEST_REPLAY","BOT_REPEAT_WIN","DAILY_ARCADE_BONUS",
  "TRAINING_BONUS","STREAK_DAY","BOT_DAILY_WIN","DAILY_CHALLENGE_MEDAL"]);
export const retrySource=(source:string)=>simple.has(source)||linked.has(source)||source==="MISTAKE_MASTERY";

// Only server-written events with an attributable amount can be reconciled.
// Older accepted migration rows and some bonus rows lost the requested amount.
// Never guess from the profile's last reason or consume the refund portion.
export async function reconcileRewardHolds(
  tx: Pick<FirestoreTx,"query"|"getAll"|"create"|"update">, uid: string, backupPath: string, profile: DocData, transferred: number,
  claimed: Set<string>, transferredGems = 0, pageSize = 20, batch?: ReceiptBatch
) {
  const result = { bonusDue:0, next:0, solved:0, freeze:false, stale: false, credited: 0, creditedGems: 0, coins: 0, gems: 0, reasons: new Set<string>(),
    cursor: "", resolved: new Set<string>(), duplicates: new Set<string>() };
  const coins = Number(profile.heldCoins ?? 0) - Number(profile.refundDebtCoins ?? 0);
  const gems = Number(profile.heldGems ?? 0) - Number(profile.refundDebtGems ?? 0);
  if (Number(profile.heldCoins) >= 100_000_000 || Number(profile.heldGems) >= 10_000_000) return result;
  const root = `users/${uid}`;
  // Bound the additional reads and writes even on a full 150-event sync.
  const cursor = String(profile.rewardRecoveryCursor ?? "");
  const held = await tx.query(`${root}/currency_events`, [{field:"syncStatus", op:"EQUAL", value:"HELD"}],
    pageSize, [], /^[a-zA-Z0-9_:-]{1,128}$/.test(cursor) ? cursor : undefined);
  if (held.length === pageSize) result.cursor = held[held.length - 1].id;
  const candidates = [];
  const paths = new Set<string>();
  // Legacy events have no session metadata. Look for a single canonical
  // save in the 100 ms before recording, across all modes. A second game
  // makes the match ambiguous. Never infer identity from the score alone.
  const reasonCompanion = "Session companion bonus did not match unlocked companions.";
  let chapters=0;
  const progress = new Set<string>();
  for (const row of held) {
    const data = row.data();
    if (!data || data.userId !== uid || data.direction !== "EARN" || data.syncStatus !== "HELD" ||
        data.serverCoinsDelta !== 0 || data.serverGemsDelta !== 0 ||
        typeof data.eventId !== "string" || row.id !== await safeFirestoreDocId(data.eventId)) continue;
    const reason = String(data.heldReason);
    const duplicate = reason === `Duplicate reward claim blocked (${data.sourceType}).`;
    const mastery = data.sourceType === "MISTAKE_MASTERY" &&
      reason === "Mistake mastery did not match the backed-up record.";
    const nearby = data.sourceType === "SESSION" && reason === reasonCompanion;
    const type=String(data.sourceType);
    const retry = !duplicate && !nearby && (simple.has(type) || (data.receiptVersion===1 && linked.has(type)));
    if(type==="CHAPTER_CHEST" && ++chapters>2)continue;
    if (!duplicate && !mastery && !nearby && !retry) continue;
    const ev: IncomingCurrencyEvent = {
      eventId: data.eventId, direction: "EARN", sourceType: String(data.sourceType),
      sourceId: String(data.sourceId ?? ""), claimKey: null, metadata: {},
      epochDay: Number(data.epochDay), createdAtMillis: Number(data.createdAtMillis),
      coinsDelta: Number(data.coinsDelta), gemsDelta: Number(data.gemsDelta),
    };
    if (![ev.coinsDelta, ev.gemsDelta, ev.createdAtMillis, ev.epochDay].every(
      n => Number.isSafeInteger(n) && n >= 0)) continue;
    if (mastery) {
      if (!ev.sourceId || ev.sourceId.length > 128 || ev.coinsDelta !== evaluateIncomingEvent(ev).serverCoins ||
          ev.gemsDelta !== 0) continue;
      ev.sourceIdHash = await sha256Hex(ev.sourceId);
    }
    let key = mastery ? `mastery:${ev.sourceIdHash}` : String(data.claimKey ?? "");
    let payout = ev.coinsDelta;
    let extra="",solved=0,bonusId="",bonusAmount=0;
    if (retry) {
      if(data.receiptVersion===1 && data.proof && typeof data.proof==="object")ev.metadata=data.proof as DocData;
      if(ev.sourceType==="SESSION"){
        if(!ALLOWED_GAME_MODES.has(ev.sourceId)||ev.metadata.sessionMode!==ev.sourceId||
          ev.metadata.mode!==ev.sourceId||!Number.isSafeInteger(ev.metadata.sessionTimestamp))continue;
        const id=String(ev.metadata.mascotId??"");
        if(/^mascot_[a-z0-9_]{1,50}$/.test(id)&&id!=="mascot_pip"&&
          Number(ev.metadata.sessionTimestamp)>0&&Number(ev.metadata.sessionTimestamp)<=Date.now()){
          const full=evaluateIncomingEvent(ev);
          if(full.valid){bonusId=id;bonusAmount=Math.min(full.serverCoins,ev.coinsDelta)}
        }
        // Never upgrade an old session based on a later unlock.
        ev.metadata={...ev.metadata,mascotId:"mascot_pip"};
      }
      if(ev.sourceType==="TRAINING_BONUS" && Number(ev.metadata.workoutStepBit??0)!==3){
        solved=Number(ev.metadata.solvedCount);
        if(!Number.isSafeInteger(solved)||solved<1||solved>600)continue;
      }
      if (ev.sourceType === "HIGH_FIVE" && profile.lastMascotGiftDay !== ev.epochDay) continue;
      if (ev.sourceType === "SPLIT_DUEL_BONUS" && profile.dailySplitDuelBonusEpochDay !== ev.epochDay) continue;
      if (ev.sourceType.endsWith("_MISSION") && !/^[DW]_\d{1,6}_[123]_[a-z]{4,9}$/.test(ev.sourceId)) continue;
      const price = evaluateIncomingEvent(ev);
      if (ev.sourceType==="SESSION" && price.valid && ev.coinsDelta>0 && ev.coinsDelta<COIN_REVIEW_THRESHOLD)
        payout=Math.min(price.serverCoins,ev.coinsDelta);
      if (!price.valid || (ev.sourceType==="SESSION"?payout<1||ev.coinsDelta>=COIN_REVIEW_THRESHOLD:price.serverCoins !== ev.coinsDelta) ||
          price.serverGems !== ev.gemsDelta || ev.sourceId.length > 128) continue;
      const needs = evidencePaths(ev);
      extra=price.extraClaimKey??"";
      if (needs.length > 40) continue;
      for (const path of needs) progress.add(`${backupPath}/${path}`);
    }
    if (nearby) {
      if (!ALLOWED_GAME_MODES.has(ev.sourceId) || ev.gemsDelta !== 0 ||
          ev.coinsDelta <= 0 || ev.coinsDelta >= COIN_REVIEW_THRESHOLD) continue;
      const matches = await tx.query(`${backupPath}/sessions`, [
        {field:"timestampMillis",op:"GREATER_THAN",value:ev.createdAtMillis-101},
        {field:"timestampMillis",op:"LESS_THAN_OR_EQUAL",value:ev.createdAtMillis},
      ],2);
      if (matches.length !== 1) continue;
      const session = matches[0].data();
      if (!session || !Number.isSafeInteger(session.timestampMillis) ||
          Number(session.timestampMillis) > ev.createdAtMillis ||
          ev.createdAtMillis - Number(session.timestampMillis) > 100) continue;
      ev.metadata = { sessionTimestamp:session.timestampMillis, sessionMode:ev.sourceId,
        difficulty:session.difficulty, correctCount:session.correctCount, wrongCount:session.wrongCount,
        maxCombo:session.maxCombo, elapsedSeconds:session.durationSeconds, mascotId:"mascot_pip" };
      const evidence = evidencePaths(ev)[0];
      if (!evidence || matches[0].path !== `${backupPath}/${evidence}`) continue;
      const activity = validateActivity(ev, profile, new Map([[evidence, session]]), []);
      const base = evaluateIncomingEvent(ev);
      if (!activity.claimKey || activity.reason || !base.valid || !Number.isSafeInteger(base.serverCoins) ||
          base.serverCoins <= 0 || (key && key !== activity.claimKey)) continue;
      key = activity.claimKey;
      payout = Math.min(payout, base.serverCoins);
    }
    const proof = mastery ? evidencePaths(ev)[0] : undefined;
    if (proof) paths.add(`${backupPath}/${proof}`);
    candidates.push({ev, reason, path: row.path, key, proof, mastery, session:nearby, payout, retry, extra, solved,bonusId,bonusAmount});
  }
  const evidence = new Map<string,DocData>();
  if (progress.size) for (const doc of await tx.getAll(...progress)) {
    const value = doc.data();
    if (value) evidence.set(doc.path.slice(backupPath.length+1), value);
  }
  const verified = [];
  for (const candidate of candidates) {
    let key = candidate.key;
    const group=new Map<string,number>();
    if (candidate.retry) {
      const activity = validateActivity(candidate.ev, profile, evidence, []);
      if (activity.reason) continue;
      if(activity.extraClaimKey){
        if(candidate.ev.sourceType!=="BOT_DAILY_WIN")continue;
        candidate.extra=activity.extraClaimKey;
        for(const bot of Object.keys(BOT_REWARD_COINS))group.set(`${root}/claimed_rewards/bot_daily:${candidate.ev.epochDay}:${bot}`,1);
      }
      if(candidate.ev.sourceType==="DAILY_CHALLENGE_MEDAL"){
        for(const [medal,value] of Object.entries(DAILY_MEDAL_BONUSES))
          group.set(`${root}/claimed_rewards/daily_medal:${candidate.ev.epochDay}:${medal}`,value);
      }
      for(const ref of group.keys())paths.add(ref);
      const verifiedKey=activity.claimKey || (candidate.solved ? "training_event:"+candidate.ev.eventId : "");
      if(!verifiedKey || (key && key!==verifiedKey))continue;
      key=verifiedKey;
    }
    if (!key) continue;
    const claimPath = `${root}/claimed_rewards/${await safeFirestoreDocId(key)}`;
    paths.add(claimPath);
    const extraPath=candidate.extra?`${root}/claimed_rewards/${await safeFirestoreDocId(candidate.extra)}`:"";
    if(extraPath)paths.add(extraPath);
    verified.push({...candidate, key, claimPath,extraPath,group});
  }
  const docs = new Map((await tx.getAll(...paths)).map(doc => [doc.path, doc.data()]));
  for (const {ev, reason, path, claimPath, key, proof, mastery, session, payout:basePayout, retry,extra,extraPath,solved,group,bonusId,bonusAmount} of verified) {
    if (ev.coinsDelta + result.coins > coins || ev.gemsDelta + result.gems > gems) continue;
    const prior = docs.get(claimPath);
    if (prior && (prior.claimKey !== key || prior.userId !== uid || prior.eventId === ev.eventId)) continue;
    const extraUsed=!!extraPath && (docs.has(extraPath) && !!docs.get(extraPath)||claimed.has(extraPath));
    const paid = !!prior || claimed.has(claimPath) || (extraUsed && ["LEVEL_UP_BONUS","BOT_DAILY_WIN"].includes(ev.sourceType));
    const previous=[...group].filter(([ref])=>docs.get(ref)||claimed.has(ref)).map(([,value])=>value);
    const payout=ev.sourceType==="DAILY_CHALLENGE_MEDAL"?Math.max(0,basePayout-Math.max(0,...previous)):
      ev.sourceType==="BOT_DAILY_WIN"&&previous.length>=3?Math.max(8,Math.round(basePayout*.2)):basePayout;
    const gemsDue=extraUsed?0:ev.gemsDelta;
    if (!paid) {
      if (!session && !retry) {
        if (!mastery || !proof) continue;
        const record = docs.get(`${backupPath}/${proof}`);
        if (!record || record.expression !== ev.sourceId ||
            validateActivity(ev, profile, new Map([[proof, record]]), []).claimKey !== key) continue;
      }
      if(solved && (Number(profile.trainingSolvedClaimed??0)+result.solved+solved>Number(profile.totalSolved??0)))continue;
      const cap = limitOfflineTransfer(payout, gemsDue, transferred + result.credited, transferredGems + result.creditedGems);
      if (cap.coins !== payout || cap.gems !== gemsDue) continue;
      tx.create(claimPath, { userId: uid, claimKey: key, sourceType: ev.sourceType,
        eventId: ev.eventId, claimedAt: SERVER_TIMESTAMP });
      claimed.add(claimPath);
      result.credited += payout;
      if(extraPath && !extraUsed){
        tx.create(extraPath,{userId:uid,claimKey:extra,sourceType:ev.sourceType,eventId:ev.eventId,claimedAt:SERVER_TIMESTAMP});
        claimed.add(extraPath);
      }
      result.solved+=solved;
      if(ev.sourceType==="STREAK_MILESTONE"&&ev.sourceId==="30")result.freeze=true;
      result.creditedGems += gemsDue;
    }
    const pendingBonus=!paid&&bonusAmount>payout;
    if(pendingBonus&&!result.bonusDue)result.bonusDue=retryAt(0,Date.now());
    const settlement = {
      previousStatus:"HELD",transferDay:Math.floor(Date.now()/86400000),
      ...(pendingBonus?{bonusId,bonusAmount:bonusAmount-payout,bonusPending:true,rewardPending:true,
        verifiedCoins:payout,verifiedGems:gemsDue,carryCoins:0,carryGems:0,checks:0,gameAt:ev.metadata.sessionTimestamp}:{}),
      syncStatus: paid ? "DUPLICATE_IGNORED" : "ACCEPTED", claimKey: key,
      coinsDelta: paid ? 0 : payout, gemsDelta: paid ? 0 : gemsDue,
      serverGemsDelta: paid ? 0 : gemsDue,
      serverCoinsDelta: paid ? 0 : payout,
      retryAt:pendingBonus?result.bonusDue:0,heldReason: "", reconciledAt: SERVER_TIMESTAMP,
    };
    if(batch){
      if(paid)batch.count(ev.sourceType,"duplicate");
      batch.add(path,settlement,{sourceType:ev.sourceType});
    }
    else tx.update(path,settlement);
    result.resolved.add(ev.eventId);
    if (paid) result.duplicates.add(ev.eventId);
    result.coins += ev.coinsDelta;
    result.gems += ev.gemsDelta;
    result.reasons.add(reason);
  }
  const now=Date.now();
  for(const row of held){
    const d=row.data();
    if(!d || result.resolved.has(String(d.eventId)) || d.receiptVersion!==1 || d.direction!=="EARN")continue;
    let at=Number(d.retryAt??0);
    if(at>0 && at<=now){
      const checks=Number(d.checks??0)+1;
      at=retryAt(checks,now);
      tx.update(row.path,{checks,retryAt:at});
    }
    if(at && (!result.next || at<result.next))result.next=at;
  }
  if(result.cursor && (!result.next || result.next>now+60000))result.next=now+60000;
  result.stale = held.some(row => {
    const data = row.data();
    return data?.direction === "EARN" && data.syncStatus === "HELD" &&
      !result.resolved.has(String(data.eventId)) && aged(row.createTime, 24);
  });
  return result;
}
