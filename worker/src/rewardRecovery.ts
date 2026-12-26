import { aged } from "./commerceMonitoring";
import { evaluateIncomingEvent, evidencePaths, IncomingCurrencyEvent, limitOfflineTransfer,
  safeFirestoreDocId, sha256Hex, validateActivity } from "./catalog";
import { DocData, FirestoreTx, SERVER_TIMESTAMP } from "./firestoreRest";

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
  for (const row of held) {
    const data = row.data();
    if (!data || data.userId !== uid || data.direction !== "EARN" || data.syncStatus !== "HELD" ||
        data.serverCoinsDelta !== 0 || data.serverGemsDelta !== 0 ||
        typeof data.eventId !== "string" || row.id !== await safeFirestoreDocId(data.eventId)) continue;
    const reason = String(data.heldReason);
    const duplicate = reason === `Duplicate reward claim blocked (${data.sourceType}).`;
    const mastery = data.sourceType === "MISTAKE_MASTERY" &&
      reason === "Mistake mastery did not match the backed-up record.";
    if (!duplicate && !mastery) continue;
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
    const key = mastery ? `mastery:${ev.sourceIdHash}` : String(data.claimKey ?? "");
    if (!key) continue;
    const claimPath = `${root}/claimed_rewards/${await safeFirestoreDocId(key)}`;
    paths.add(claimPath);
    const proof = mastery ? evidencePaths(ev)[0] : undefined;
    if (proof) paths.add(`${backupPath}/${proof}`);
    candidates.push({ev, reason, path: row.path, claimPath, key, proof, mastery});
  }
  const docs = new Map((await tx.getAll(...paths)).map(doc => [doc.path, doc.data()]));
  for (const {ev, reason, path, claimPath, key, proof, mastery} of candidates) {
    if (ev.coinsDelta + result.coins > coins || ev.gemsDelta + result.gems > gems) continue;
    const prior = docs.get(claimPath);
    if (prior && (prior.claimKey !== key || prior.userId !== uid || prior.eventId === ev.eventId)) continue;
    const paid = !!prior || claimed.has(claimPath);
    if (!paid) {
      if (!mastery || !proof) continue;
      const record = docs.get(`${backupPath}/${proof}`);
      if (!record || record.expression !== ev.sourceId ||
          validateActivity(ev, profile, new Map([[proof, record]]), []).claimKey !== key ||
          limitOfflineTransfer(ev.coinsDelta, 0, transferred + result.credited, 0).coins !== ev.coinsDelta) continue;
      tx.create(claimPath, { userId: uid, claimKey: key, sourceType: ev.sourceType,
        eventId: ev.eventId, claimedAt: SERVER_TIMESTAMP });
      claimed.add(claimPath);
      result.credited += ev.coinsDelta;
    }
    tx.update(path, {
      syncStatus: paid ? "DUPLICATE_IGNORED" : "ACCEPTED", claimKey: key,
      coinsDelta: paid ? 0 : ev.coinsDelta, gemsDelta: 0,
      serverCoinsDelta: paid ? 0 : ev.coinsDelta,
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
