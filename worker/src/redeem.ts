import { ids, openForCode } from "./mascotManager";
import { sha256Hex } from "./catalog";
import { DocData, FirestoreRestClient, SERVER_TIMESTAMP } from "./firestoreRest";
import { ApiError } from "./googleAuth";
import { prizeBalance } from "./potatoLeague";

// Explicitly public permanent items only. Never infer eligibility from tester inventory.
const publicItems = new Set([
  "mascot_mochi", "mascot_kibo", "mascot_astro", "mascot_bloop",
  "hat_headphones", "hat_beanie", "hat_visor", "hat_halo", "hat_crown",
]);
const invalid = { status: "invalid" } as const;
export function count(value: unknown, max: number): value is number {
  return typeof value === "number" && Number.isSafeInteger(value) && value >= 0 && value <= max;
}

export function validItem(itemId: unknown): itemId is string {
  return typeof itemId === "string" && (itemId === "" || publicItems.has(itemId));
}

export function prepareReward(profile: DocData, coins: number, gems: number, itemId: string) {
  const inventory = profile.unlockedRewardIds ?? [];
  if (!Array.isArray(inventory)) throw new ApiError("failed-precondition", "Check your inventory.");
  const added = itemId && !inventory.includes(itemId) ? itemId : "";
  if (!added && !coins && !gems) return null;
  const patch: DocData = prizeBalance(profile, coins, gems);
  // Keep the account writable under the Android integer and Firestore profile limits.
  if (!count(patch.sparkCoins, 100_000_000) || !count(patch.sparkGems, 10_000_000) ||
    !count(patch.earnedCoins, 2_147_483_647) || !count(patch.earnedGems, 2_147_483_647) ||
    (added && inventory.length >= 300)) {
    throw new ApiError("failed-precondition", "Reward exceeds account limits.");
  }
  if (added) {
    patch.unlockedRewardIds = [...inventory, added];
    // An item-only gift must invalidate a quiet device's inventory snapshot.
    patch.syncVersion = Number(profile.syncVersion) + 1;
    if (profile.backupSnapshotId) patch.backupSnapshotVersion = patch.syncVersion;
  }
  return { patch, added };
}

export async function redeemPublicCode(db: FirestoreRestClient, uid: string, input: unknown) {
  if (typeof input !== "string" || !/^[a-zA-Z0-9-]{4,24}$/.test(input.trim())) return invalid;
  const code = input.trim().toUpperCase();
  if (code.startsWith("DEV-") || code === "TESTGEMS" || code === "FRENCHFRIES" || code === "GETALLMASCOTS" || code === "GETFREYA" || code.startsWith("GETLIMITED")) return invalid;

  const campaign = "redeem_codes/" + code;
  const user = "users/" + uid;
  const key = "promo_" + await sha256Hex(code);
  const claim = user + "/claimed_rewards/" + key;
  const event = user + "/currency_events/" + key;
  return db.runTransaction(async tx => {
    const [account, receipt, config, ledger] = await tx.getAll(user, claim, campaign, event);
    const profile = account.data();
    if (!profile || profile.deletingAccount === true || !count(profile.syncVersion, Number.MAX_SAFE_INTEGER - 1) || profile.syncVersion < 1) {
      throw new ApiError("failed-precondition", "Finish syncing before redeeming.");
    }
    // A lost response can be retried even after the last slot or expiry.
    if (receipt.exists) return { status: "claimed" };
    const offer = config.data();
    const now = Date.now();
    if (offer?.enabled !== true) return invalid;
    const { startsAt, expiresAt, maxClaims, claimedCount, coins, gems, itemId = "" } = offer;
    const limited = offer.limitedCode === true && typeof itemId === "string" && ids.includes(itemId);
    if (!count(startsAt, Number.MAX_SAFE_INTEGER) || !count(expiresAt, Number.MAX_SAFE_INTEGER) ||
        now < startsAt || now >= expiresAt || !count(maxClaims, 1_000_000) ||
        !count(claimedCount, maxClaims) || claimedCount >= maxClaims ||
        !count(coins, 99_999) || !count(gems, 9_999) ||
        (!validItem(itemId) && !limited) ||
        (!coins && !gems && !itemId)) return invalid;

    if (offer.audience === "new") {
      const created = Date.parse(account.createTime ?? "");
      if (!Number.isFinite(created) || created < startsAt || created > now) return invalid;
    } else if (offer.audience !== undefined && offer.audience !== "all") return invalid;
    if (limited && !await openForCode(tx, itemId as string, expiresAt)) return invalid;

    if (ledger.exists || profile.pendingSpendConflict === true) {
      throw new ApiError("failed-precondition", "Review your wallet before redeeming.");
    }
    const grant = prepareReward(profile, coins, gems, itemId as string);
    if (!grant) return { status: "owned" };
    const { patch, added } = grant;
    tx.update(user, patch);
    tx.update(campaign, { claimedCount: claimedCount + 1 });
    tx.create(claim, { eventId: key, claimedAt: SERVER_TIMESTAMP });
    tx.create(event, {
      userId: uid, eventId: key, direction: "EARN", sourceType: "PUBLIC_PROMO",
      sourceId: added || key, coinsDelta: coins, gemsDelta: gems, syncStatus: "ACCEPTED",
      epochDay: Math.floor(now / 86400000), createdAtMillis: now, recordedAt: SERVER_TIMESTAMP,
    });
    return { status: "granted", coins, gems, itemId: added };
  }, { contentionBackoff: true });
}
