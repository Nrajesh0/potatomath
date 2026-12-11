import test from "node:test";
import assert from "node:assert/strict";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { rmSync } from "node:fs";
import esbuild from "esbuild";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const outDir = path.join(__dirname, ".compiled");

await esbuild.build({
  entryPoints: [
    path.join(__dirname, "../src/index.ts"),
    path.join(__dirname, "../src/catalog.ts"),
    path.join(__dirname, "../src/firestoreRest.ts"),
    path.join(__dirname, "../src/playDelivery.ts"),
  ],
  outdir: outDir,
  bundle: true,
  format: "esm",
  platform: "neutral",
  target: "es2022",
});

const workerMod = await import(path.join(outDir, "index.js"));
const catalog = await import(path.join(outDir, "catalog.js"));
const firestoreMod = await import(path.join(outDir, "firestoreRest.js"));
const delivery = await import(path.join(outDir, "playDelivery.js"));

test.after(() => {
  rmSync(outDir, { recursive: true, force: true });
});

test("GET /health returns ok", async () => {
  const res = await workerMod.default.fetch(new Request("https://example.com/health"), {
    FIREBASE_PROJECT_ID: "gen-lang-client-0320073518",
    FIRESTORE_DATABASE_ID: "db",
    PLAY_PACKAGE_NAME: "com.byrj.potato",
    GOOGLE_SERVICE_ACCOUNT_JSON: "",
  });
  assert.equal(res.status, 200);
  const json = await res.json();
  assert.deepEqual(json, { ok: true, service: "potatomath-api" });
});

test("POST without Authorization is rejected with 401 unauthenticated", async () => {
  const res = await workerMod.default.fetch(
    new Request("https://example.com/syncCloudWallet", {
      method: "POST",
      body: JSON.stringify({ data: { events: [] } }),
    }),
    {
      FIREBASE_PROJECT_ID: "gen-lang-client-0320073518",
      FIRESTORE_DATABASE_ID: "db",
      PLAY_PACKAGE_NAME: "com.byrj.potato",
      GOOGLE_SERVICE_ACCOUNT_JSON: "",
    }
  );
  assert.equal(res.status, 401);
  const json = await res.json();
  assert.equal(json.error.code, "unauthenticated");
});

test("catalog blocks offline IAP events and prices server items authoritatively", () => {
  const iapAttempt = catalog.evaluateIncomingEvent({
    eventId: "ev_12345",
    direction: "EARN",
    sourceType: "IAP",
    sourceId: "pack_gems_sovereign",
    claimKey: null,
    coinsDelta: 0,
    gemsDelta: 550,
    epochDay: 20000,
    createdAtMillis: Date.now(),
    metadata: {},
  });
  assert.equal(iapAttempt.valid, false);

  const mascotBuy = catalog.evaluateIncomingEvent({
    eventId: "ev_12346",
    direction: "SPEND",
    sourceType: "MASCOT_PURCHASE",
    sourceId: "mascot_wukong",
    claimKey: null,
    coinsDelta: 1,
    gemsDelta: 0,
    epochDay: 20000,
    createdAtMillis: Date.now(),
    metadata: {},
  });
  assert.equal(mascotBuy.valid, true);
  assert.equal(mascotBuy.serverCoins, 5500);
  assert.equal(mascotBuy.serverGems, 0);
});

test("verifiedPackCredit handles quantity and rejects invalid quantities", () => {
  const credit = catalog.verifiedPackCredit("pack_gems_starter", 2, 2);
  assert.equal(credit.gems, 160);
  assert.equal(credit.coins, 0);
  assert.equal(credit.status, "VERIFIED");

  assert.throws(() => catalog.verifiedPackCredit("pack_gems_starter", 99, 99));

  const starterBundle = catalog.verifiedPackCredit("pack_bundle_starter", 1, 1);
  assert.equal(starterBundle.gems, 50);
  assert.equal(starterBundle.coins, 2000);
  assert.equal(starterBundle.status, "VERIFIED");
});

test("offline transfer limits apply to the remaining server-day allowance", () => {
  const { coins, gems } = catalog.OFFLINE_TRANSFER_LIMITS;
  assert.deepEqual(catalog.limitOfflineTransfer(200, 20, 0, 0), { coins: 200, gems: 20 });
  assert.deepEqual(catalog.limitOfflineTransfer(200, 20, coins - 30, gems - 1), { coins: 30, gems: 1 });
  assert.deepEqual(catalog.limitOfflineTransfer(200, 20, coins, gems), { coins: 0, gems: 0 });
});

test("DAILY_MILESTONE_CHEST verifies from user workout day/steps even when claimedChestIds overflows", () => {
  const todayEpochDay = Math.floor(Date.now() / 86_400_000);
  const claimedOverflow = Array.from({ length: 100 }, (_, i) => `ch_${i}`);
  const result = catalog.validateActivity(
    {
      eventId: "ev_daily_1",
      direction: "EARN",
      sourceType: "DAILY_MILESTONE_CHEST",
      sourceId: "3",
      claimKey: `daily_milestone_${todayEpochDay}_3`,
      coinsDelta: 120,
      gemsDelta: 0,
      epochDay: todayEpochDay,
      createdAtMillis: Date.now(),
      metadata: {},
    },
    {
      claimedChestIds: claimedOverflow,
      dailyWorkoutEpochDay: todayEpochDay,
      dailyWorkoutStepsMask: 7,
    },
    new Map(),
    []
  );
  assert.equal(result.reason, undefined);
  assert.equal(result.claimKey, `daily_milestone:${todayEpochDay}:3`);
});

test("generateServerQuestion produces valid arithmetic questions", () => {
  const q = catalog.generateServerQuestion(1, "MEDIUM", "ADD", 2, {});
  assert.ok(q.qid.startsWith("q_1_"));
  assert.equal(q.op, "ADD");
  assert.ok(Number.isInteger(q.expectedAnswer));
});

test("FirestoreRestClient executes transaction begin, batchGet, and commit", async () => {
  const calls = [];
  const origFetch = globalThis.fetch;
  globalThis.fetch = async (url, init) => {
    calls.push({ url: String(url), body: JSON.parse(String(init?.body ?? "{}")) });
    if (String(url).endsWith(":beginTransaction")) {
      return new Response(JSON.stringify({ transaction: "tx_abc" }), { status: 200 });
    }
    if (String(url).endsWith(":batchGet")) {
      return new Response(
        JSON.stringify([
          {
            found: {
              name: "projects/p/databases/d/documents/users/u1",
              fields: { sparkCoins: { integerValue: "100" } },
            },
          },
        ]),
        { status: 200 }
      );
    }
    if (String(url).endsWith(":commit")) {
      return new Response(JSON.stringify({ writeResults: [{}] }), { status: 200 });
    }
    return new Response("{}", { status: 200 });
  };

  try {
    const db = new firestoreMod.FirestoreRestClient("p", "d", async () => "tok");
    const out = await db.runTransaction(async (tx) => {
      const snap = await tx.get("users/u1");
      assert.equal(snap.exists, true);
      assert.equal(snap.data().sparkCoins, 100);
      tx.update("users/u1", { sparkCoins: 150, updatedAt: firestoreMod.SERVER_TIMESTAMP });
      return 150;
    });
    assert.equal(out, 150);
    assert.equal(calls.length, 3);
    assert.equal(calls[2].body.transaction, "tx_abc");
    assert.equal(calls[2].body.writes[0].updateTransforms[0].setToServerValue, "REQUEST_TIME");
  } finally {
    globalThis.fetch = origFetch;
  }
});

function memoryFirestore(initial) {
  const docs = new Map(Object.entries(initial));
  const snapshot = (path) => ({
    id: path.split("/").at(-1), path, exists: docs.has(path), data: () => docs.get(path),
  });
  return {
    docs,
    getDoc: async (path) => snapshot(path),
    batchGet: async (paths) => paths.map(snapshot),
    queryCollection: async (collection, filters, limit) => [...docs.keys()].filter((path) =>
      path.slice(0, path.lastIndexOf("/")) === collection &&
      filters.every(({ field, op, value }) => op === "EQUAL" ? docs.get(path)[field] === value : docs.get(path)[field] <= value)
    ).slice(0, limit).map(snapshot),
    listCollectionIds: async () => [],
    deleteDocs: async (paths) => paths.forEach((path) => docs.delete(path)),
    setDoc: async (path, data) => docs.set(path, { ...docs.get(path), ...data }),
    updateDoc: async (path, data) => docs.set(path, { ...docs.get(path), ...data }),
    failBeforeCommit: false,
    async runTransaction(callback) {
      const writes = [];
      const tx = {
        get: async (path) => snapshot(path),
        getAll: async (...paths) => paths.map(snapshot),
        create: (path, data) => writes.push(() => docs.set(path, data)),
        set: (path, data) => writes.push(() => docs.set(path, data)),
        update: (path, data) => writes.push(() => docs.set(path, { ...docs.get(path), ...data })),
        delete: (path) => writes.push(() => docs.delete(path)),
      };
      const result = await callback(tx);
      if (this.failBeforeCommit) {
        this.failBeforeCommit = false;
        throw new Error("simulated interrupted Firestore commit");
      }
      writes.forEach((write) => write());
      return result;
    },
  };
}

test("purchase delivery keeps a failed job and clears it once Play confirms consumption", async (t) => {
  const jobPath = "play_delivery_jobs/example";
  const db = memoryFirestore({
    [jobPath]: { productId: "pack_gems_starter", purchaseToken: "test-purchase", nextAttemptMillis: 0 },
  });
  let consumed = false;
  t.mock.method(globalThis, "fetch", async (url) => String(url).endsWith(":consume")
    ? new Response(null, { status: 400 })
    : Response.json({ consumptionState: consumed ? 1 : 0, purchaseState: 0 }));
  await delivery.runPlayDeliveryJobs(db, async () => "test", "com.byrj.potato");
  assert.equal(db.docs.get(jobPath).attempts, 1);
  assert.ok(db.docs.get(jobPath).nextAttemptMillis > Date.now());
  db.docs.get(jobPath).nextAttemptMillis = 0;
  consumed = true;
  await delivery.runPlayDeliveryJobs(db, async () => "test", "com.byrj.potato");
  assert.equal(db.docs.has(jobPath), false);
});

test("a failed partial refund is queued without blocking the next full refund", async (t) => {
  const first = await catalog.sha256Hex("test-partial");
  const second = await catalog.sha256Hex("test-full");
  const db = memoryFirestore({
    "users/u": { purchasedGems: 160, sparkGems: 160 },
    [`play_purchase_tokens/${first}`]: { userId: "u", productId: "pack_gems_starter", quantity: 2, gemsAdded: 160 },
    [`play_purchase_tokens/${second}`]: { userId: "u", productId: "pack_gems_starter", quantity: 1, gemsAdded: 80 },
  });
  const when = Date.now() - 1000;
  t.mock.method(globalThis, "fetch", async (url) => String(url).includes("voidedpurchases")
    ? Response.json({ voidedPurchases: [
        { purchaseToken: "test-partial", voidedQuantity: 1, voidedTimeMillis: when },
        { purchaseToken: "test-full", voidedTimeMillis: when },
      ] })
    : Response.json({ purchaseState: 0 }));
  await workerMod.runReconcileVoidedPlayPurchases({ PLAY_PACKAGE_NAME: "com.byrj.potato" }, db, async () => "test");
  assert.ok(db.docs.has(`play_refund_retry_jobs/${first}_${when}`));
  assert.equal(db.docs.get(`play_purchase_tokens/${second}`).refunded, true);
  assert.ok(db.docs.get("billing_jobs/voided_play_purchases").throughMillis > when);
});

test("deletion can finish after Auth is removed and the profile cleanup commit fails", async (t) => {
  const jobPath = "account_deletion_jobs/u";
  const db = memoryFirestore({
    "users/u": { deletingAccount: true, displayName: "Example" },
    [jobPath]: { nextAttemptMillis: 0 },
  });
  let deletes = 0;
  t.mock.method(globalThis, "fetch", async () => {
    if (deletes++ === 0) {
      db.failBeforeCommit = true;
      return Response.json({});
    }
    return Response.json({ error: { message: "USER_NOT_FOUND" } }, { status: 404 });
  });
  const env = { FIREBASE_PROJECT_ID: "demo-test" };
  await assert.rejects(workerMod.advanceAccountDeletion(env, db, async () => "test", "u"), /interrupted Firestore commit/);
  assert.ok(db.docs.has(jobPath));
  db.docs.get(jobPath).nextAttemptMillis = 0;
  const completed = await workerMod.advanceAccountDeletion(env, db, async () => "test", "u");
  assert.equal(completed.deleted, true);
  assert.deepEqual(db.docs.get("users/u"), { deletingAccount: true });
  assert.ok(db.docs.get(jobPath).purgeAfterMillis > Date.now());
});
