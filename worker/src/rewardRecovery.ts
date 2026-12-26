import { aged } from "./commerceMonitoring";
import { ALLOWED_GAME_MODES, evaluateIncomingEvent, evidencePaths, IncomingCurrencyEvent, limitOfflineTransfer,
  safeFirestoreDocId, sha256Hex, validateActivity } from "./catalog";
import { DocData, FirestoreTx, SERVER_TIMESTAMP } from "./firestoreRest";

export const COIN_REVIEW_THRESHOLD = 10_000;

// Only server-written events with an attributable amount can be reconciled.
// Older accepted migration rows and some bonus rows lost the requested amount.
// Never guess from the profile's last reason or consume the refund portion.
export async function reconcileRewardHolds(
  tx: Pick<FirestoreTx,"query"|"getAll"|"create"|"update">, uid: string, backupPath: string, profile: DocData, transferred: number,
  claimed: Set<string>, transferredGems = 0
) {
  const result = { stale: false, credited: 0, creditedGems: 0, coins: 0, gems: 0, reasons: new Set<string>(),
    cursor: "", resolved: new Set<string>(), duplicates: new Set<string>() };
  const coins = Number(profile.heldCoins ?? 0) - Number(profile.refundDebtCoins ?? 0);
  const gems = Number(profile.heldGems ?? 0) - Number(profile.refundDebtGems ?? 0);
  if (Number(profile.heldCoins) >= 100_000_000 || Number(profile.heldGems) >= 10_000_000) return result;
  const root = `users/${uid}`;
  // Bound the additional reads and writes even on a full 150-event sync.
  const cursor = String(profile.rewardRecoveryCursor ?? "");
  const held = await tx.query(`${root}/currency_events`, [{field:"syncStatus", op:"EQUAL", value:"HELD"}],
    20, [], /^[a-zA-Z0-9_:-]{1,128}$/.test(cursor) ? cursor : undefined);
  if (held.length === 20) result.cursor = held[held.length - 1].id;
  const candidates = [];
  const paths = new Set<string>();
  // Legacy events have no session metadata. Look for a single canonical
  // save in the 100 ms before recording, across all modes. A second game
  // makes the match ambiguous. Never infer identity from the score alone.
  const reasonCompanion = "Session companion bonus did not match unlocked companions.";
  const retryable = new Set(["DAILY_MISSION","WEEKLY_MISSION","WEEKLY_ALL_MISSIONS_GEM",
    "DAILY_MILESTONE_CHEST","EXAM_LESSON_FIRST","EXAM_LESSON_REPLAY","ONBOARDING_WELCOME",
    "LEVEL_UP","HIGH_FIVE","SPLIT_DUEL_BONUS"]);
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
    const retry = !duplicate && retryable.has(String(data.sourceType));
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
    if (retry) {
      // Only fixed, single-claim rewards without secondary grants can
      // replay here. Re-run normal catalog pricing and activity validation.
      if (ev.sourceType === "HIGH_FIVE" && profile.lastMascotGiftDay !== ev.epochDay) continue;
      if (ev.sourceType === "SPLIT_DUEL_BONUS" && profile.dailySplitDuelBonusEpochDay !== ev.epochDay) continue;
      if (ev.sourceType.endsWith("_MISSION") && !/^[DW]_\d{1,6}_[123]_[a-z]{4,9}$/.test(ev.sourceId)) continue;
      const price = evaluateIncomingEvent(ev);
      if (!price.valid || price.extraClaimKey || price.serverCoins !== ev.coinsDelta ||
          price.serverGems !== ev.gemsDelta || ev.sourceId.length > 128) continue;
      const needs = evidencePaths(ev);
      if (needs.length > 3) continue;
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
    candidates.push({ev, reason, path: row.path, key, proof, mastery, session:nearby, payout, retry});
  }
  const evidence = new Map<string,DocData>();
  if (progress.size) for (const doc of await tx.getAll(...progress)) {
    const value = doc.data();
    if (value) evidence.set(doc.path.slice(backupPath.length+1), value);
  }
  const verified = [];
  for (const candidate of candidates) {
    let key = candidate.key;
    if (candidate.retry) {
      const activity = validateActivity(candidate.ev, profile, evidence, []);
      if (activity.reason || !activity.claimKey || (key && key !== activity.claimKey)) continue;
      key = activity.claimKey;
    }
    if (!key) continue;
    const claimPath = `${root}/claimed_rewards/${await safeFirestoreDocId(key)}`;
    paths.add(claimPath);
    verified.push({...candidate, key, claimPath});
  }
  const docs = new Map((await tx.getAll(...paths)).map(doc => [doc.path, doc.data()]));
  for (const {ev, reason, path, claimPath, key, proof, mastery, session, payout, retry} of verified) {
    if (ev.coinsDelta + result.coins > coins || ev.gemsDelta + result.gems > gems) continue;
    const prior = docs.get(claimPath);
    if (prior && (prior.claimKey !== key || prior.userId !== uid || prior.eventId === ev.eventId)) continue;
    const paid = !!prior || claimed.has(claimPath);
    if (!paid) {
      if (!session && !retry) {
        if (!mastery || !proof) continue;
        const record = docs.get(`${backupPath}/${proof}`);
        if (!record || record.expression !== ev.sourceId ||
            validateActivity(ev, profile, new Map([[proof, record]]), []).claimKey !== key) continue;
      }
      const cap = limitOfflineTransfer(payout, ev.gemsDelta, transferred + result.credited, transferredGems + result.creditedGems);
      if (cap.coins !== payout || cap.gems !== ev.gemsDelta) continue;
      tx.create(claimPath, { userId: uid, claimKey: key, sourceType: ev.sourceType,
        eventId: ev.eventId, claimedAt: SERVER_TIMESTAMP });
      claimed.add(claimPath);
      result.credited += payout;
      result.creditedGems += ev.gemsDelta;
    }
    tx.update(path, {
      syncStatus: paid ? "DUPLICATE_IGNORED" : "ACCEPTED", claimKey: key,
      coinsDelta: paid ? 0 : payout, gemsDelta: paid ? 0 : ev.gemsDelta,
      serverGemsDelta: paid ? 0 : ev.gemsDelta,
      serverCoinsDelta: paid ? 0 : payout,
      heldReason: "", reconciledAt: SERVER_TIMESTAMP,
    });
    result.resolved.add(ev.eventId);
    if (paid) result.duplicates.add(ev.eventId);
    result.coins += ev.coinsDelta;
    result.gems += ev.gemsDelta;
    result.reasons.add(reason);
  }
  result.stale = held.some(row => {
    const data = row.data();
    return data?.direction === "EARN" && data.syncStatus === "HELD" &&
      !result.resolved.has(String(data.eventId)) && aged(row.createTime, 24);
  });
  return result;
}
