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
  claimed: Set<string>
) {
  const result = { stale: false, credited: 0, coins: 0, gems: 0, reasons: new Set<string>(),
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
  // Legacy companion holds lost their metadata. Android recorded the event
  // just after the session. Inspect only six canonical IDs per hold, batched.
  const sessionPaths = new Map<string,string[]>();
  const reasonCompanion = "Session companion bonus did not match unlocked companions.";
  for (const row of held) {
    const d = row.data();
    if (d?.sourceType !== "SESSION" || d.heldReason !== reasonCompanion ||
        !ALLOWED_GAME_MODES.has(String(d.sourceId)) || !Number.isSafeInteger(d.createdAtMillis) ||
        d.gemsDelta !== 0 || !(Number(d.coinsDelta) > 0 && Number(d.coinsDelta) < COIN_REVIEW_THRESHOLD)) continue;
    sessionPaths.set(row.path, Array.from({length:6}, (_, i) =>
      `${backupPath}/sessions/s_${Number(d.createdAtMillis)-i}_${d.sourceId}`));
  }
  const lookup = [...new Set([...sessionPaths.values()].flat())];
  const saved = new Map((lookup.length ? await tx.getAll(...lookup) : []).map(doc => [doc.path, doc.data()]));
  for (const row of held) {
    const data = row.data();
    if (!data || data.userId !== uid || data.direction !== "EARN" || data.syncStatus !== "HELD" ||
        data.serverCoinsDelta !== 0 || data.serverGemsDelta !== 0 ||
        typeof data.eventId !== "string" || row.id !== await safeFirestoreDocId(data.eventId)) continue;
    const reason = String(data.heldReason);
    const duplicate = reason === `Duplicate reward claim blocked (${data.sourceType}).`;
    const mastery = data.sourceType === "MISTAKE_MASTERY" &&
      reason === "Mistake mastery did not match the backed-up record.";
    const nearby = sessionPaths.get(row.path);
    if (!duplicate && !mastery && !nearby) continue;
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
    if (nearby) {
      const matches = nearby.filter(path => saved.get(path));
      if (matches.length !== 1) continue;
      const session = saved.get(matches[0])!;
      ev.metadata = { sessionTimestamp:session.timestampMillis, sessionMode:ev.sourceId,
        difficulty:session.difficulty, correctCount:session.correctCount, wrongCount:session.wrongCount,
        maxCombo:session.maxCombo, elapsedSeconds:session.durationSeconds, mascotId:"mascot_pip" };
      const evidence = evidencePaths(ev)[0];
      if (!evidence || matches[0] !== `${backupPath}/${evidence}`) continue;
      const activity = validateActivity(ev, profile, new Map([[evidence, session]]), []);
      const base = evaluateIncomingEvent(ev);
      if (!activity.claimKey || activity.reason || !base.valid || !Number.isSafeInteger(base.serverCoins) ||
          base.serverCoins <= 0 || (key && key !== activity.claimKey)) continue;
      key = activity.claimKey;
      payout = Math.min(payout, base.serverCoins);
    }
    if (!key) continue;
    const claimPath = `${root}/claimed_rewards/${await safeFirestoreDocId(key)}`;
    paths.add(claimPath);
    const proof = mastery ? evidencePaths(ev)[0] : undefined;
    if (proof) paths.add(`${backupPath}/${proof}`);
    candidates.push({ev, reason, path: row.path, claimPath, key, proof, mastery, session:!!nearby, payout});
  }
  const docs = new Map((await tx.getAll(...paths)).map(doc => [doc.path, doc.data()]));
  for (const {ev, reason, path, claimPath, key, proof, mastery, session, payout} of candidates) {
    if (ev.coinsDelta + result.coins > coins || ev.gemsDelta + result.gems > gems) continue;
    const prior = docs.get(claimPath);
    if (prior && (prior.claimKey !== key || prior.userId !== uid || prior.eventId === ev.eventId)) continue;
    const paid = !!prior || claimed.has(claimPath);
    if (!paid) {
      if (!session) {
        if (!mastery || !proof) continue;
        const record = docs.get(`${backupPath}/${proof}`);
        if (!record || record.expression !== ev.sourceId ||
            validateActivity(ev, profile, new Map([[proof, record]]), []).claimKey !== key) continue;
      }
      if (limitOfflineTransfer(payout, 0, transferred + result.credited, 0).coins !== payout) continue;
      tx.create(claimPath, { userId: uid, claimKey: key, sourceType: ev.sourceType,
        eventId: ev.eventId, claimedAt: SERVER_TIMESTAMP });
      claimed.add(claimPath);
      result.credited += payout;
    }
    tx.update(path, {
      syncStatus: paid ? "DUPLICATE_IGNORED" : "ACCEPTED", claimKey: key,
      coinsDelta: paid ? 0 : payout, gemsDelta: 0,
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
