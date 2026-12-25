import { FirestoreRestClient, FirestoreTx, DocData, SERVER_TIMESTAMP } from "./firestoreRest";
import { ApiError } from "./googleAuth";
import { prepareReward } from "./redeem";

export async function testerAccess(tx: FirestoreTx, uid: string, legacy: string) {
  const doc = await tx.get("dev_testers/" + uid);
  if (!doc.exists) {
    const approved = !!uid && legacy.split(",").some(value => value.trim() === uid);
    return { enabled: approved, coins: approved, characters: approved, gems: false };
  }
  const data = doc.data();
  const enabled = data?.enabled === true;
  return { enabled, coins: enabled && data?.allowTestCoins === true,
    characters: enabled && data?.allowDevCharacters === true, gems: enabled && data?.allowTestGems === true };
}

const mascot = /^mascot_dev_[a-z0-9_]{1,40}$/;
const gear = /^(hat|theme|fx|title|color)_dev_[a-z0-9_]{1,48}$/;
function kit(id: string, config?: DocData) {
  if (!mascot.test(id) || config?.enabled !== true || config.testerOnly !== true) return;
  const { includedItems = [], coinMultiplier = 1 } = config;
  if (!Array.isArray(includedItems) || includedItems.length > 30 ||
      !includedItems.every(i => typeof i === "string" && gear.test(i)) ||
      typeof coinMultiplier !== "number" || !Number.isFinite(coinMultiplier) ||
      coinMultiplier < 1 || coinMultiplier > 2) return;
  return { id, includedItems, coinMultiplier };
}

function owned(profile?: DocData): string[] {
  const ids = profile?.devCharacterIds;
  return Array.isArray(ids) ? ids.filter(id => typeof id === "string" && mascot.test(id)).slice(0, 30) : [];
}

// Only call after testerAccess confirms character access. Validate every
// requested preview against the same live configuration as an individual code.
export async function activeKits(tx: FirestoreTx, profile?: DocData, previews?: unknown) {
  const requested = Array.isArray(previews) ? previews.slice(0, 30)
    .filter((id): id is string => typeof id === "string" && mascot.test(id)) : [];
  const ids = [...new Set([...owned(profile), ...requested])].slice(0, 30);
  if (!ids.length) return [];
  const configs = await tx.getAll(...ids.map(id => "dev_characters/" + id));
  return configs.flatMap(doc => kit(doc.id, doc.data()) ?? []);
}

export async function developerCode(db: FirestoreRestClient, uid: string, data: DocData, legacy: string) {
  const path = "users/" + uid;
  return db.runTransaction(async tx => {
    const profile = (await tx.get(path)).data();
    if (!profile?.syncVersion || profile.deletingAccount === true)
      throw new ApiError("failed-precondition", "Finish syncing this account.");
    const access = await testerAccess(tx, uid, legacy);
    if (data.action === "restore") {
      return { kits: access.characters ? await activeKits(tx, profile, data.previewCompanions) : [], characters: access.characters };
    }
    const invalid = { status: "invalid" };
    const code = data.code;
    if (typeof code !== "string" || !/^[A-Z0-9-]{4,24}$/.test(code)) return invalid;
    if (code === "TESTGEMS") {
      if (!access.gems || typeof data.requestId !== "string" || !/^[a-f0-9-]{36}$/.test(data.requestId)) return invalid;
      const eventId = "devgem_" + data.requestId;
      const event = path + "/currency_events/" + eventId;
      if ((await tx.get(event)).exists) return { status: "gems" };
      if (profile.pendingSpendConflict === true) throw new ApiError("failed-precondition", "Resolve wallet first.");
      tx.update(path, prepareReward(profile, 0, 100, "")!.patch);
      const now = Date.now();
      tx.create(event, { eventId, userId: uid, direction: "EARN", sourceType: "TESTER_GEMS",
        sourceId: eventId, coinsDelta: 0, gemsDelta: 100, syncStatus: "ACCEPTED",
        createdAtMillis: now, epochDay: Math.floor(now / 86400000), recordedAt: SERVER_TIMESTAMP });
      return { status: "gems" };
    }
    if (!access.characters || !/^DEV-[A-Z0-9-]+$/.test(code)) return invalid;
    const matches = await tx.query("dev_characters", [{ field: "redeemCode", op: "EQUAL", value: code }], 2);
    if (matches.length !== 1) return invalid;
    const grant = kit(matches[0].id, matches[0].data());
    if (!grant) return invalid;
    const ids = owned(profile);
    if (!ids.includes(grant.id)) {
      if (ids.length >= 30) throw new ApiError("failed-precondition", "Tester inventory full.");
      tx.update(path, { devCharacterIds: [...ids, grant.id], updatedAt: SERVER_TIMESTAMP });
    }
    return { status: "character", id: grant.id };
  }, { contentionBackoff: true });
}
