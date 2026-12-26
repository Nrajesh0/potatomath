import { isPaused } from "./emergency";
import { testerAccess } from "./developers";
import { sha256Hex } from "./catalog";
import { DocData, FirestoreRestClient, SERVER_TIMESTAMP } from "./firestoreRest";
import { ApiError } from "./googleAuth";
import { count, prepareReward, validItem } from "./redeem";

const idPattern = /^[a-zA-Z0-9_-]{1,64}$/;
const maxEnabled = 50;

export function eligible(offer: DocData, uid: string, created: number, tester: boolean): boolean {
  switch (offer.audience) {
    case "all": return true;
    case "testers": return tester;
    case "selected": return Array.isArray(offer.uids) && offer.uids.includes(uid);
    case "existing":
    case "new": {
      const cutoff = offer.cutoff ?? offer.startsAt;
      return Number.isFinite(created) && count(cutoff, Number.MAX_SAFE_INTEGER) &&
        (offer.audience === "existing" ? created < cutoff : created >= cutoff);
    }
    default: return false;
  }
}

export function parseOffer(id: string, data: DocData, now: number) {
  const { title, message = "", delivery, coins, gems, itemId = "", startsAt, expiresAt } = data;
  if (!idPattern.test(id) || data.enabled !== true ||
      typeof title !== "string" || !title.trim() || title.length > 80 ||
      typeof message !== "string" || message.length > 400 ||
      !(delivery === "auto" || delivery === "claim") ||
      !count(startsAt, Number.MAX_SAFE_INTEGER) || !count(expiresAt, Number.MAX_SAFE_INTEGER) ||
      now < startsAt || now >= expiresAt || !count(coins, 99_999) || !count(gems, 9_999) ||
      !validItem(itemId) || (!coins && !gems && !itemId)) return;
  // Uncapped campaigns never write a shared counter, so a launch doesn't serialize all wallets.
  let remaining: number | undefined;
  if (data.maxClaims !== undefined || data.claimedCount !== undefined) {
    if (!count(data.maxClaims, 1_000_000) || !data.maxClaims ||
        !count(data.claimedCount, data.maxClaims)) return;
    remaining = data.maxClaims - data.claimedCount;
  }
  const card = { id, title, message, delivery, coins, gems, itemId, expiresAt };
  return { card, remaining, receipt: "inbox_gift_" + id };
}

export async function giftInbox(db: FirestoreRestClient, uid: string, request: DocData, legacy: string, checkPause=false) {
  const target = request.claimId;
  if (target !== undefined && (typeof target !== "string" || !idPattern.test(target) ||
      typeof request.revision !== "string" || !/^[a-f0-9]{64}$/.test(request.revision))) {
    throw new ApiError("invalid-argument", "Refresh the inbox before claiming.");
  }
  const user = "users/" + uid;
  return db.runTransaction(async tx => {
    const account = await tx.get(user);
    const profile = account.data();
    if (!profile || profile.deletingAccount === true || !count(profile.syncVersion, Number.MAX_SAFE_INTEGER - 1) ||
        profile.syncVersion < 1) throw new ApiError("failed-precondition", "Finish syncing before collecting.");
    const created = Date.parse(account.createTime ?? "");
    const docs = await tx.query("global_gifts", [{ field: "enabled", op: "EQUAL", value: true }], maxEnabled + 1);
    if (docs.length > maxEnabled) throw new ApiError("unavailable", "Too many enabled gifts.");
    const now = Date.now();
    const tester = docs.some(d => d.data()?.audience === "testers") &&
      (await testerAccess(tx, uid, legacy)).enabled;
    // Private assignments are server-only and purged with the account. Never return the audience.
    const direct=docs.filter(doc=>{
      const d=doc.data();
      return d?.audience==="support" && Number(d.startsAt)<=now && Number(d.expiresAt)>now;
    });
    const allowed=new Set<string>();
    if(direct.length){
      const matches=await tx.getAll(...direct.map(doc=>user+"/support_gifts/"+doc.id));
      matches.forEach((m,i)=>{if(m.exists && m.data()?.expiresAt===direct[i].data()?.expiresAt)allowed.add(direct[i].id)});
    }
    const active = docs.flatMap(doc => {
      const data = doc.data();
      if (!data || !(data.audience==="support"?allowed.has(doc.id):eligible(data, uid, created, tester))) return [];
      const offer = parseOffer(doc.id, data, now);
      return offer ? [offer] : [];
    });
    // Read all receipts before any writes. Campaigns, account and session are rechecked on retry.
    const pauseAuto=checkPause&&active.some(o=>o.card.delivery==="auto")&&await isPaused(tx,"gifts");
    const paths = active.map(o => user + "/claimed_rewards/" + o.receipt);
    const receipts = await tx.getAll(...paths);
    const gifts: DocData[] = [];
    let result = target === undefined ? "ok" : "unavailable";
    const changes: DocData = {};
    for (const [index, offer] of active.entries()) {
      const { card, receipt, remaining } = offer;
      const requested = card.id === target;
      const prior = receipts[index].data();
      if (prior) {
        // Keep the original payout on the receipt even if the campaign was later edited.
        gifts.push({ ...card, coins: prior.coins, gems: prior.gems, itemId: prior.itemId,
          delivery: prior.delivery, status: "claimed", receipt, revision: "" });
        if (requested) result = "claimed";
        continue;
      }
      if (remaining === 0) continue;
      const manual = card.delivery === "claim";
      if(!manual&&pauseAuto)continue;
      let grant;
      try {
        grant = prepareReward({ ...profile, ...changes }, card.coins, card.gems, card.itemId);
      } catch (error) {
        if (!(error instanceof ApiError) || error.code !== "failed-precondition") throw error;
      }
      // Preview only items the player can actually receive. Reconfirm if ownership changes.
      const preview = grant ? { ...card, itemId: grant.added } : card;
      const revision = manual ? await sha256Hex(JSON.stringify(preview)) : "";
      const view = { ...preview, revision, receipt: "" };
      if (grant === undefined || profile.pendingSpendConflict === true) {
        gifts.push({ ...view, status: "blocked" });
        if (requested) result = "blocked";
        continue;
      }
      if (!grant) {
        gifts.push({ ...view, status: "owned" });
        if (requested) result = "changed";
        continue;
      }
      if (manual && (!requested || request.revision !== revision)) {
        gifts.push({ ...view, status: "ready" });
        if (requested) result = "changed";
        continue;
      }
      const { patch, added } = grant;
      // All inventory changes belong to one new backup version.
      if (added) {
        patch.syncVersion = profile.syncVersion + 1;
        if (profile.backupSnapshotId) patch.backupSnapshotVersion = patch.syncVersion;
      }
      Object.assign(changes, patch);
      const payout = { coins: card.coins, gems: card.gems, itemId: added, delivery: card.delivery };
      tx.create(paths[index], { ...payout, eventId: receipt, claimedAt: SERVER_TIMESTAMP });
      tx.create(user + "/currency_events/" + receipt, {
        userId: uid, eventId: receipt, direction: "EARN", sourceType: "INBOX_GIFT",
        sourceId: added || receipt, coinsDelta: card.coins, gemsDelta: card.gems,
        syncStatus: "ACCEPTED", epochDay: Math.floor(now / 86400000),
        createdAtMillis: now, recordedAt: SERVER_TIMESTAMP,
      });
      if (remaining !== undefined) {
        const doc = docs.find(d => d.id === card.id)!;
        tx.update(doc.path, { claimedCount: Number(doc.data()?.claimedCount) + 1 });
      }
      gifts.push({ ...view, ...payout, status: "claimed", receipt });
      if (requested) result = "granted";
    }
    if (Object.keys(changes).length) tx.update(user, changes);
    return { gifts, result, serverTime: now };
  }, { contentionBackoff: true });
}
