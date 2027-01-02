import test from "node:test";
import assert from "node:assert/strict";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { readFileSync, rmSync } from "node:fs";
import esbuild from "esbuild";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const outDir = path.join(__dirname, ".compiled");

await esbuild.build({
  entryPoints: [
    path.join(__dirname, "../src/rivals.ts"),
    path.join(__dirname, "../src/lobbyBridge.ts"),
    path.join(__dirname, "../src/rivalLobbyRoom.ts"),
    path.join(__dirname, "../src/index.ts"),
    path.join(__dirname, "../src/mascotManager.ts"),
    path.join(__dirname, "../src/adminOperations.ts"),
    path.join(__dirname, "../src/legalPublishing.ts"),
    path.join(__dirname, "../src/adminSecurity.ts"),
    path.join(__dirname, "../src/mascotDashboard.ts"),
    path.join(__dirname, "../src/developers.ts"),
    path.join(__dirname, "../src/catalog.ts"),
    path.join(__dirname, "../src/storeControl.ts"),
    path.join(__dirname, "../src/rewardReceipts.ts"),
    path.join(__dirname, "../src/league.ts"),
    path.join(__dirname, "../src/potatoLeague.ts"),
    path.join(__dirname, "../src/firestoreRest.ts"),
    path.join(__dirname, "../src/playDelivery.ts"),
    path.join(__dirname, "../src/playNotifications.ts"),
  ],
  outdir: outDir,
  bundle: true,
  format: "esm",
  platform: "neutral",
  mainFields: ["module","main"],
  conditions: ["browser","import","default"],
  target: "es2022",
});

const {dashboard}=await import(path.join(outDir,"mascotDashboard.js"));
const securityModule=await import(path.join(outDir,"adminSecurity.js"));
const manager = await import(path.join(outDir,"mascotManager.js"));
test("launch defaults, bounds and admin denial",async()=>{
  const {rows}=manager.initial;
  assert.deepEqual(rows.map(r=>manager.status(r,0)),["legacy","soon",...Array(6).fill("hidden")]);
  const scheduled={...rows[1],mode:"scheduled",start:10,end:20};
  assert.deepEqual([9,10,19,20].map(n=>manager.status(scheduled,n)),["soon","live","live","hidden"]);
  assert.throws(()=>manager.validate(rows.slice(1)));
  assert.throws(()=>manager.validate(rows.map(r=>({...r,price:0}))));
  assert.equal(await manager.authorized(new Request("https://example.org/admin"),{}),false);
});
const receiptMod = await import(path.join(outDir, "rewardReceipts.js"));
const storeMod = await import(path.join(outDir, "storeControl.js"));
const workerMod = await import(path.join(outDir, "index.js"));
const catalog = await import(path.join(outDir, "catalog.js"));
const firestoreMod = await import(path.join(outDir, "firestoreRest.js"));
const delivery = await import(path.join(outDir, "playDelivery.js"));
const notices = await import(path.join(outDir, "playNotifications.js"));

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
    sourceId: "mascot_frost_queen",
    claimKey: null,
    coinsDelta: 1,
    gemsDelta: 0,
    epochDay: 20000,
    createdAtMillis: Date.now(),
    metadata: {},
  });
  assert.equal(mascotBuy.valid, true);
  assert.equal(mascotBuy.serverCoins, 6000);
  assert.equal(mascotBuy.serverGems, 0);
  for (const sourceId of ["mascot_cinderella", "mascot_wukong", "theme_glass_slipper", "hat_phoenix_crown", "mascot_aurelia", "hat_sun_diadem", "fx_sky_lanterns", "color_sundrop_silk"]) {
    const result = catalog.evaluateIncomingEvent({
      direction: "SPEND", sourceType: sourceId.startsWith("mascot_") ? "MASCOT_PURCHASE" : "REWARD_PURCHASE",
      sourceId, metadata: {},
    });
    assert.equal(result.valid, false);
    assert.equal(result.serverCoins + result.serverGems, 0);
  }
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

test("Rivals contention retries fresh transactions, never duplicate-key failures", async t => {
  let begins=0, commits=0, rollbacks=0;
  let failure="ABORTED";
  t.mock.method(globalThis,"fetch",async url=>{
    if (String(url).endsWith(":beginTransaction")) return Response.json({transaction:"tx"+(++begins)});
    if (String(url).endsWith(":rollback")) { rollbacks++; return Response.json({}); }
    assert.ok(String(url).endsWith(":commit"));
    if (++commits!==5) return Response.json({error:{status:failure}},{status:409});
    return Response.json({});
  });
  const db=new firestoreMod.FirestoreRestClient("p","d",async()=>"token");
  const run=()=>db.runTransaction(async()=>begins,{contentionBackoff:true});
  assert.equal(await run(),5);
  assert.deepEqual([begins,commits,rollbacks],[5,5,4]);
  failure="ALREADY_EXISTS";
  await assert.rejects(run(),e=>e.status===409);
  assert.deepEqual([begins,commits,rollbacks],[6,6,5]);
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

function memoryFirestore(initial, createdAt = {}) {
  const docs = new Map(Object.entries(initial));
  const snapshot = (path) => ({
    createTime: createdAt[path],
    id: path.split("/").at(-1), parentId: path.split("/").at(-2) ?? "", path, exists: docs.has(path), data: () => docs.get(path),
  });
  return {
    docs,
    getDoc: async (path) => snapshot(path),
    batchGet: async (paths) => paths.map(snapshot),
    async countCollection(collection, filter) {
      return (await this.queryCollection(collection,filter?[filter]:[],Number.MAX_SAFE_INTEGER)).length;
    },
    queryCollection: async (collection, filters, limit, descending = [], afterId) => {
      if(Array.isArray(afterId))descending=afterId;
      const matched = [...docs.keys()].filter((path) =>
        path.slice(0, path.lastIndexOf("/")) === collection && (typeof afterId !== "string" || path > collection+"/"+afterId) &&
        filters.every(({ field, op, value }) => op === "EQUAL" ? docs.get(path)[field] === value : op === "GREATER_THAN" ? docs.get(path)[field] > value : docs.get(path)[field] <= value)
      );
      if (Array.isArray(descending) && descending.length > 0) {
        matched.sort((a, b) => {
          for (const field of descending) {
            const av = Number(docs.get(a)?.[field] ?? 0);
            const bv = Number(docs.get(b)?.[field] ?? 0);
            if (av !== bv) return bv - av;
          }
          return 0;
        });
      }
      return matched.slice(0, limit).map(snapshot);
    },
    listBackupParents: async user => {
      const parents = [...new Set([...docs.keys()]
        .filter(path => path.startsWith(user + "/backup_snapshots/"))
        .map(path => path.split("/").slice(0, 4).join("/")))];
      return { paths: parents.slice(0, 2), more: parents.length > 2 };
    },
    listCollectionIds: async () => [],
    deleteDocs: async (paths) => paths.forEach((path) => docs.delete(path)),
    setDoc: async (path, data) => docs.set(path, { ...docs.get(path), ...data }),
    updateDoc: async (path, data) => docs.set(path, { ...docs.get(path), ...data }),
    failBeforeCommit: false,
    async runTransaction(callback) {
      const writes = [];
      const tx = {
        getPendingWrites:()=>writes,
        get: async (path) => snapshot(path),
        getAll: async (...paths) => paths.map(snapshot),
        query: (...args) => this.queryCollection(...args),
        create: (path, data) => writes.push(() => docs.set(path, data)),
        set: (path, data, options) => writes.push(() => docs.set(path, options?.merge ? {...docs.get(path), ...data} : data)),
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
  const log = captureCommerce(t);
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
  assert.ok(log.some(e=>e.operation==="refund" && e.outcome==="retry"));
  assert.ok(db.docs.has(`play_refund_retry_jobs/${first}_${when}`));
  assert.equal(db.docs.get(`play_purchase_tokens/${second}`).refunded, true);
  assert.ok(db.docs.get("billing_jobs/voided_play_purchases").throughMillis > when);
});

test("deletion needs a matching profile lock for cleanup and purge", async t => {
  let calls = 0;
  t.mock.method(globalThis, "fetch", async () => { calls++; return Response.json({}); });
  for (const purgeAfterMillis of [0, 1]) {
    const db = memoryFirestore({
      "users/u": { xp: 7 }, "users/u/sessions/s": { score: 4 },
      "account_deletion_jobs/u": { nextAttemptMillis: 0, purgeAfterMillis },
    });
    await assert.rejects(workerMod.advanceAccountDeletion({}, db, async () => "test", "u"), { code: "failed-precondition" });
    assert.equal(calls, 0);
    assert.equal(db.docs.get("users/u").xp, 7);
    assert.ok(db.docs.has("users/u/sessions/s"));
    await assert.rejects(workerMod.handleDeleteUserAccountData(db, "u", Math.floor(Date.now()/1000)), { code: "failed-precondition" });
  }
});

test("deletion loses its lock between a page read and its commit", async () => {
  const path = "account_deletion_jobs/u";
  const session = "users/u/sessions/s";
  const db = memoryFirestore({
    "users/u": { deletingAccount: true }, [path]: { nextAttemptMillis: 0 }, [session]: { score: 4 }
  });
  const query = db.queryCollection.bind(db);
  db.queryCollection = async (...args) => {
    const rows = await query(...args);
    if (args[0] === "users/u/sessions") db.docs.set("users/u", { xp: 7 });
    return rows;
  };
  const result = await workerMod.advanceAccountDeletion({}, db, async () => "test", "u");
  assert.equal(result.deleted, false);
  assert.equal(db.docs.get(session).score, 4);
  assert.equal(db.docs.get("users/u").xp, 7);
});

for (const stage of ["partial", "before Auth", "after Auth"]) {
  test("expired deletion cannot overwrite successor " + stage, async t => {
    const path = "account_deletion_jobs/u";
    const db = memoryFirestore({ "users/u": { deletingAccount: true }, [path]: { nextAttemptMillis: 0 } });
    const newer = { nextAttemptMillis: Date.now() + 300000, receiptHash: "newer" };
    const takeover = () => db.docs.set(path, { ...newer });
    let calls = 0;
    if (stage === "partial") db.listBackupParents = async () => { takeover(); return { paths: [], more: true }; };
    t.mock.method(globalThis, "fetch", async () => { calls++; takeover(); return Response.json({}); });
    const result = await workerMod.advanceAccountDeletion({}, db, async () => {
      if (stage === "before Auth") takeover();
      return "test";
    }, "u");
    assert.deepEqual(db.docs.get(path), newer);
    assert.equal(result.deleted, false);
    assert.equal(calls, stage === "after Auth" ? 1 : 0);
  });
}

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

test("deletion acknowledges a durable lock before cleanup and retries preserve the lease", async () => {
  const db = memoryFirestore({ "users/a": { xp: 10 } });
  const request = time => workerMod.handleDeleteUserAccountData(db, "a", time);
  await assert.rejects(request(0), { code: "failed-precondition" });
  assert.equal(db.docs.size, 1);
  const now = Math.floor(Date.now() / 1000);
  assert.deepEqual(await request(now), { deleted: false, continuationRequired: true });
  assert.equal(db.docs.get("users/a").deletingAccount, true);
  const job = db.docs.get("account_deletion_jobs/a");
  assert.equal(job.nextAttemptMillis, 0);
  job.nextAttemptMillis = Date.now() + 60000;
  await request(now);
  assert.equal(db.docs.get("account_deletion_jobs/a").nextAttemptMillis, job.nextAttemptMillis);
});

test("weekly cleanup drains multiple pages without touching recent standings", async () => {
  const db = memoryFirestore({ "weekly_leaderboard/current": { updatedAt: Date.now() } });
  for (let i = 0; i < 801; i++) db.docs.set("weekly_leaderboard/old_" + i, { updatedAt: 1 });
  await workerMod.runArchiveWeeklyLeaderboard(db);
  assert.deepEqual([...db.docs.keys()], ["weekly_leaderboard/current"]);
});

test("large account deletion resumes across passes, isolates another user and waits to purge", async t => {
  const job = "account_deletion_jobs/a";
  const other = {
    "users/b": { xp: 11 },
    "users/b/sessions/1": { userId: "b" },
    "weekly_leaderboard/week_b": { userId: "b" },
    "play_purchase_tokens/b": { userId: "b", orderId: "other" },
  };
  const db = memoryFirestore({
    ...other, [job]: { nextAttemptMillis: 0 }, "users/a": { deletingAccount: true },
    "weekly_leaderboard/week_a": { userId: "a" },
    "play_purchase_tokens/a": { userId: "a", orderId: "old", paidPaise:3900, currency:"INR", purchaseKind:"standard" },
    "users/a/receipts/paid": {paymentEvents:[{id:"purchase"}]},
    "users/a/receipts/r": { userId: "a" },
  });
  for (let i = 0; i < 3; i++) {
    const root = "users/a/backup_snapshots/" + i;
    db.docs.set(root, {});
    for (let j = 0; j < 301; j++) db.docs.set(root + "/sessions/" + j, { userId: "a" });
  }
  db.listCollectionIds = async path => [...new Set([...db.docs.keys()]
    .filter(key => key.startsWith(path + "/")).map(key => key.slice(path.length + 1).split("/")[0]))];
  db.updateDocs = async rows => { for (const row of rows) await db.updateDoc(row.path, row.data); };
  const auth = t.mock.method(globalThis, "fetch", async () => Response.json({}));
  const advance = () => workerMod.advanceAccountDeletion({ FIREBASE_PROJECT_ID: "demo" }, db, async () => "test", "a");
  assert.equal((await advance()).continuationRequired, true);
  assert.equal(auth.mock.callCount(), 0);
  for (let i = 0; i < 10 && !db.docs.get(job)?.purgeAfterMillis; i++) await advance();
  assert.ok(db.docs.get(job)?.purgeAfterMillis > Date.now());
  await advance();
  assert.deepEqual(db.docs.get("users/a"), { deletingAccount: true });
  assert.equal(db.docs.get("play_purchase_tokens/a").userId, "__deleted__");
  assert.equal(db.docs.get("play_purchase_tokens/a").orderId, "");
  assert.equal(db.docs.has("users/a/receipts/paid"),false);
  for(const key of ["paidPaise","currency","purchaseKind"]) assert.equal(db.docs.get("play_purchase_tokens/a")[key],null);
  db.docs.get(job).nextAttemptMillis = 0;
  db.docs.get(job).purgeAfterMillis = Date.now() - 1;
  await advance();
  assert.equal(auth.mock.callCount(), 1);
  db.docs.delete("play_purchase_tokens/a");
  assert.deepEqual(Object.fromEntries(db.docs), other);
});

test("request decoding rejects malformed envelopes and limits streamed bytes", async () => {
  const read = body => workerMod.readRequestData(new Request("https://example.com/", { method: "POST", body }));
  assert.deepEqual(await read('{"data":{"events":[]}}'), { events: [] });
  assert.deepEqual(await read("{}"), {});
  for (const invalid of ["", "null", "[]", '{"data":null}', '{"data":[]}']) {
    await assert.rejects(read(invalid), { status: 400 });
  }
  await assert.rejects(read(" ".repeat(512 * 1024) + "{}"), { status: 413 });
});

test("authentication verifies a signed token locally and keeps provider details private", async t => {
  const env = { FIREBASE_PROJECT_ID: "test-project", GOOGLE_SERVICE_ACCOUNT_JSON: "" };
  const keys = await crypto.subtle.generateKey({
    name: "RSASSA-PKCS1-v1_5", modulusLength: 2048,
    publicExponent: new Uint8Array([1, 0, 1]), hash: "SHA-256",
  }, true, ["sign", "verify"]);
  const jwk = await crypto.subtle.exportKey("jwk", keys.publicKey);
  let outage = true;
  const mock = t.mock.method(globalThis, "fetch", async () => outage
    ? Response.json({error:"synthetic-private-marker"},{status:503})
    : Response.json({ keys: [{ ...jwk, kid: "test" }] }));
  const now = Math.floor(Date.now() / 1000);
  const claims = { sub: "sample", aud: "test-project", iss: "https://securetoken.google.com/test-project",
    iat: now, auth_time: now, exp: now + 3600 };
  const encode = obj => Buffer.from(JSON.stringify(obj)).toString("base64url");
  const request = async (payload, kid = "test", route = "syncCloudWallet") => {
    const input = encode({ alg: "RS256", kid }) + "." + encode(payload);
    const signature = await crypto.subtle.sign("RSASSA-PKCS1-v1_5", keys.privateKey, Buffer.from(input));
    return workerMod.default.fetch(new Request("https://example.com/" + route, {
      method: "POST", body: "{}", headers: { Authorization: "Bearer " + input + "." + Buffer.from(signature).toString("base64url") },
    }), env);
  };
  assert.equal((await request(claims, "test", "unknown")).status, 404);
  for (const payload of [null, { ...claims, auth_time: "invalid" }, { ...claims, aud: "other" }, { ...claims, exp: now - 1 }]) {
    assert.equal((await request(payload)).status, 401);
  }
  assert.equal(mock.mock.callCount(), 0);
  const unavailable = await request(claims);
  assert.equal(unavailable.status,503);
  assert.equal((await unavailable.json()).error.code,"unavailable");
  outage = false;
  mock.mock.resetCalls();
  for(const mode of ["false","draining"]) {
    env.WEEKLY_LEAGUE_ENABLED=mode;
    env.POTATO_LEAGUE_ENABLED="trial";
    for(const route of ["startLeaderboardChallenge","readStandings","potatoLeague",...(mode==="false"?["publishWeeklyLeaderboard"]:[])]) {
      const closed=await request({...claims,email_verified:true},"test",route);
      assert.equal((await closed.json()).error.code,"failed-precondition");
    }
  }
  env.WEEKLY_LEAGUE_ENABLED = "draining";
  const blockedStart = await request({...claims, email_verified:true}, "test", "startLeaderboardChallenge");
  assert.equal((await blockedStart.json()).error.code, "failed-precondition");
  const finishing = await request(claims, "test", "publishWeeklyLeaderboard");
  assert.equal((await finishing.json()).error.code, "permission-denied");
  env.WEEKLY_LEAGUE_ENABLED = "true";
  const unverified = await request(claims, "test", "publishWeeklyLeaderboard");
  assert.equal((await unverified.json()).error.code, "permission-denied");
  const result = await request(claims);
  assert.equal(result.status, 500);
  assert.doesNotMatch(await result.text(), /SECRET|GOOGLE_SERVICE_ACCOUNT_JSON/i);
  assert.equal((await request(claims, "other")).status, 401);
  assert.equal(mock.mock.callCount(), 1);
});

const league = await import(path.join(outDir, "league.js"));

test("ranked accuracy requires the exact ratio before awarding bonus XP", () => {
  function score(correct, count) {
    const questions = Array.from({length: count}, (_, i) => ({qid: String(i), expectedAnswer: 1}));
    return league.gradeSprint(questions, questions.map(({qid}, i) => ({
      qid, answer: i < correct ? 1 : 0, answeredAtOffsetMs: (i + 1) * 150
    })));
  }
  assert.deepEqual(score(26, 29), {qpm: 26, xp: 26 * 9});
  assert.deepEqual(score(9, 10), {qpm: 9, xp: 9 * 9 + 25});
  assert.deepEqual(score(7, 7), {qpm: 7, xp: 7 * 9});
});

test("league grades an ordered prefix and derives XP and divisions", () => {
  assert.deepEqual([19, 20, 39, 40].map(league.divisionFor), ["Bronze", "Silver", "Silver", "Gold"]);
  const questions = Array.from({length: 10}, (_, i) => ({qid: String(i), expectedAnswer: i}));
  const answers = questions.map(({qid, expectedAnswer}, i) =>
    ({qid, answer: expectedAnswer, answeredAtOffsetMs: (i + 1) * 6000}));
  answers[4].answer = -1;
  assert.deepEqual(league.gradeSprint(questions, answers), {qpm: 9, xp: 98});
  assert.throws(() => league.gradeSprint(questions, []));
  assert.throws(() => league.gradeSprint(questions, answers.slice(1)));
  for (const patch of [{answeredAtOffsetMs: 60001}, {answeredAtOffsetMs: 54001}, {qid: "0"}, {answer: 1.5}]) {
    assert.throws(() => league.gradeSprint(questions, [...answers.slice(0, 9), {...answers[9], ...patch}]));
  }
});

function leagueFixture() {
  const docs = new Map();
  const get = path => ({path, id: path.split("/").at(-1), exists: docs.has(path), data: () => docs.get(path)});
  const tx = {
    get, getAll: (...paths) => paths.map(get),
    set: (path, value) => docs.set(path, value),
    create: (path, value) => { assert(!docs.has(path)); docs.set(path, value); },
    update: (path, value) => docs.set(path, {...docs.get(path), ...value}),
    query: (collection, filters, limit, fields) => {
      assert.deepEqual(fields, ["weeklyXp", "bestQpm"]);
      return [...docs.keys()].filter(k => k.startsWith(collection + "/"))
        .map(get).filter(s => filters.every(f => s.data()[f.field] === f.value))
        .sort((a,b) => b.data().weeklyXp - a.data().weeklyXp || b.data().bestQpm - a.data().bestQpm ||
          b.id.localeCompare(a.id)).slice(0, limit);
    },
  };
  return {docs, getDoc: get, runTransaction: fn => fn(tx)};
}

const ranked = {leagueVersion:1,mode:"SPEED_DRILL",difficulty:"MEDIUM",durationSeconds:60,operationFilter:"MIXED"};
test("ranked run stays in its issue week, rejects another player and credits once", async t => {
  const db = leagueFixture();
  let now = Date.parse("2026-12-13T23:59:30Z");
  t.mock.method(Date, "now", () => now);
  db.docs.set("users/a", {displayName:"Ada", earnedCoins:10, purchasedCoins:100, spentCoins:30});
  db.docs.set("users/b", {});
  await assert.rejects(league.issueSprint(db,"a",{...ranked, durationSeconds:5}));
  const run = await league.issueSprint(db,"a",ranked);
  assert.equal(run.questions.length,180);
  assert(!("expectedAnswer" in run.questions[0]));
  const answers = db.docs.get("users/a/leaderboard_challenges/active").questions.slice(0,20)
    .map(({qid, expectedAnswer},i)=>({qid,answer:expectedAnswer,answeredAtOffsetMs:(i+1)*1000}));
  const payload = {challengeId:run.challengeId, weekKey:run.weekKey, answers, weeklyXp:123456};
  await assert.rejects(league.submitSprint(db,"a",payload));
  now += 60000;
  await assert.rejects(league.submitSprint(db,"b",payload));
  await assert.rejects(league.submitSprint(db,"a",{...payload,weekKey:"w_9999"}));
  const result = await league.submitSprint(db,"a",payload);
  assert.equal(result.weeklyXp,205);
  assert.equal(result.division,"Silver");
  assert.deepEqual(await league.submitSprint(db,"a",payload), result);
  await league.settlePreviousWeek(db);
  assert.equal(db.docs.get("users/a").earnedCoins,10);
  now += 600000;
  assert.equal(await league.settlePreviousWeek(db), true);
  assert.equal(await league.settlePreviousWeek(db), false);
  assert.equal(db.docs.get("users/a").sparkCoins,480);
  assert.equal(db.docs.get("users/a").sparkGems,15);
  assert.equal(db.docs.get("users/a/currency_events/league_"+run.weekKey).rank,1);
  const stale = await league.issueSprint(db,"a",ranked);
  now += 91000;
  await assert.rejects(league.submitSprint(db,"a",{...stale,answers}));
});

test("only the top three per division receive the correct prize, breaking ties by pace", async () => {
  const db = leagueFixture();
  const now = Date.parse("2026-12-14T00:10:00Z");
  const weekKey = "w_" + (catalog.serverUtcWeekNumber(now) - 1);
  for (const division of ["Bronze","Silver","Gold"]) {
    for (const i of [1,2,3,4]) {
      const userId = division + i;
      db.docs.set("users/"+userId,{});
      db.docs.set("weekly_leaderboard/"+weekKey+"_"+userId,
        {weekKey, userId, division, weeklyXp:100, bestQpm:i});
    }
  }
  await league.settlePreviousWeek(db, now);
  for (const division of ["Bronze","Silver","Gold"]) {
    assert.deepEqual([1,2,3,4].map(i=>db.docs.get("users/"+division+i).earnedGems),[undefined,5,10,15]);
  }
});

test("active challenges survive a second start and promotions carry XP without duplicate rankings", async t => {
  const db = leagueFixture();
  let now = Date.parse("2026-12-09T15:00:00Z");
  t.mock.method(Date, "now", () => now);
  db.docs.set("users/player", {});
  await assert.rejects(league.issueSprint(db,"player",{...ranked,leagueVersion:undefined}));
  const run = async count => {
    const {weekKey,challengeId} = await league.issueSprint(db,"player",ranked);
    const answers = db.docs.get("users/player/leaderboard_challenges/active").questions.slice(0,count)
      .map(({qid,expectedAnswer},i)=>({qid, answer:expectedAnswer, answeredAtOffsetMs:1000*(i+1)}));
    now += 60_000;
    return {weekKey,challengeId,answers};
  };
  const stale = await run(10);
  await assert.rejects(league.issueSprint(db,"player",ranked), /already active/);
  assert.equal(db.docs.get("users/player/leaderboard_challenges/active").challengeId, stale.challengeId);
  now += 30_001;
  const first = await run(12);
  await assert.rejects(league.submitSprint(db,"player",stale));
  const bronze = await league.submitSprint(db,"player",first);
  assert.equal(bronze.division,"Bronze");
  const path = "weekly_leaderboard/"+first.weekKey+"_player";
  // Simulate the REST client's decoded Firestore timestamp.
  db.docs.get(path).createdAt = now;
  const gold = await league.submitSprint(db,"player",await run(40));
  assert.equal(gold.division,"Gold");
  assert.equal(gold.weeklyXp,bronze.weeklyXp+385);
  assert(db.docs.get(path).createdAt instanceof Date);
  const slower = await league.submitSprint(db,"player",await run(1));
  assert.equal(slower.division,"Gold");
  assert.equal(slower.bestQpm,40);
  assert.equal([...db.docs.keys()].filter(k => k.startsWith("weekly_leaderboard/")).length,1);
  db.docs.get("users/player").deletingAccount = true;
  await assert.rejects(league.issueSprint(db,"player",ranked));
  await league.settlePreviousWeek(db, Date.parse("2026-12-14T00:10:00Z"));
  assert.equal(db.docs.get("users/player").sparkGems,undefined);
});

const playEnv = {PLAY_PACKAGE_NAME: "com.byrj.potato"};
const verifySample = (db, token = "sample", uid = "alice", productId = "pack_gems_starter") =>
  workerMod.handleVerifyPlayPurchase(playEnv, db, async () => "test", uid, {purchaseToken:token,productId});
const playResponse = (purchaseState, extra = {}) =>
  Response.json({obfuscatedExternalAccountId:"alice", consumptionState:1, purchaseState, ...extra});

test("a delayed purchase confirmation cannot credit an already canceled token", async t => {
  const db = memoryFirestore({"users/alice":{sparkGems:25, earnedGems:25}});
  let first = true;
  t.mock.method(globalThis, "fetch", async () => {
    if (!first) return playResponse(1);
    first = false;
    assert.equal((await verifySample(db)).refunded, true);
    return playResponse(0);
  });
  assert.equal((await verifySample(db)).refunded,true);
  assert.equal((await verifySample(db)).verified,false);
  assert.equal(db.docs.get("users/alice").sparkGems,25);
  assert(![...db.docs.keys()].some(k=>k.includes("/receipts/")));
});

test("late pending response, retry, wrong product and wrong account cannot disturb a settled order", async t => {
  const db = memoryFirestore({"users/alice":{sparkGems:0}});
  let first = true;
  t.mock.method(globalThis, "fetch", async () => {
    if (!first) return playResponse(0);
    first = false;
    assert.equal((await verifySample(db)).verified,true);
    return playResponse(2);
  });
  await assert.rejects(verifySample(db), {code:"failed-precondition"});
  assert(![...db.docs.keys()].some(k=>k.includes("/pending_purchases/")));
  assert.equal((await verifySample(db)).alreadyCredited,true);
  await assert.rejects(verifySample(db,"sample","bob"), {code:"permission-denied"});
  await assert.rejects(verifySample(db,"sample","alice","pack_gems_scholar"), {code:"permission-denied"});
  assert.equal(db.docs.get("users/alice").purchasedGems,80);
});

test("account deletion during Play verification prevents credit and delivery", async t => {
  const db = memoryFirestore({"users/alice":{}});
  t.mock.method(globalThis, "fetch", async () => {
    db.docs.set("users/alice",{deletingAccount:true});
    return playResponse(0, {consumptionState:0});
  });
  await assert.rejects(verifySample(db),{code:"failed-precondition"});
  assert(![...db.docs.keys()].some(k=>k.startsWith("play_")));
});

test("partial then full refund and duplicate scans debit only the initial credit", async t => {
  const db = memoryFirestore({"users/alice":{purchasedGems:50, sparkGems:50}});
  let remaining = 3;
  const now = Date.now()-10000;
  t.mock.method(globalThis, "fetch", async url => String(url).includes("voidedpurchases")
    ? Response.json({voidedPurchases:[{purchaseToken:"sample",voidedQuantity:1,voidedTimeMillis:now-remaining}]})
    : playResponse(0, {quantity:3, refundableQuantity:remaining}));
  await verifySample(db);
  for (remaining of [2,2,1,0,0]) {
    await workerMod.runReconcileVoidedPlayPurchases(playEnv,db,async ()=>"test");
    assert.equal(db.docs.get("users/alice").purchasedGems,50+80*remaining);
  }
  assert.equal((await verifySample(db)).refunded,true);
});

test("wallet rollback invalidates the previous staged backup and cannot be applied twice", async () => {
  const db = memoryFirestore({
    "users/alice":{userId:"alice",syncVersion:4,backupSnapshotId:"staged",backupSnapshotVersion:4,
      pendingSpendConflict:true,spentGems:10,unlockedRewardIds:["hat_red"]},
    "users/alice/currency_events/spend_123":{direction:"SPEND",syncStatus:"ACCEPTED",sourceType:"REWARD_PURCHASE",
      sourceId:"hat_red",gemsDelta:10,eventId:"spend_123"},
  });
  const request = () => workerMod.handleSyncCloudWallet(db,"alice",{revertEventIds:["spend_123","spend_123"]});
  assert.deepEqual((await request()).revertedEventIds,["spend_123"]);
  assert.deepEqual((await request()).revertedEventIds,[]);
  assert.equal(db.docs.get("users/alice").syncVersion,5);
  assert.equal(db.docs.get("users/alice").backupSnapshotVersion,5);
  await assert.rejects(workerMod.handleSyncCloudWallet(db,"alice",{backupVersion:4,events:[]}),{code:"failed-precondition"});
});

test("a slow refund poll cannot overwrite a newer checkpoint", async t => {
  const path = "billing_jobs/voided_play_purchases";
  const db = memoryFirestore({});
  t.mock.method(globalThis, "fetch", async () => {
    db.docs.set(path,{revision:1,pendingPageToken:"later"});
    return Response.json({});
  });
  await workerMod.runReconcileVoidedPlayPurchases(playEnv,db,async ()=>"test");
  assert.equal(db.docs.get(path).pendingPageToken,"later");
});

test("repaying refund debt clears only that hold and an old dialog cannot revoke extra items", async t => {
  const db = memoryFirestore({
    "users/alice": {heldGems:5, spentGems:60, purchasedGems:80, sparkGems:20, unlockedRewardIds:["hat"]},
    "users/alice/currency_events/spend_123":{eventId:"spend_123",direction:"SPEND",sourceType:"REWARD_PURCHASE",
      sourceId:"hat",gemsDelta:60,syncStatus:"ACCEPTED"},
    ["play_purchase_tokens/"+await catalog.sha256Hex("old")]:{userId:"alice",productId:"pack_gems_starter",quantity:1,gemsAdded:80},
  });
  t.mock.method(globalThis,"fetch",async url => String(url).includes("voidedpurchases")
    ? Response.json({voidedPurchases:[{purchaseToken:"old",voidedTimeMillis:Date.now()-10}]}) : playResponse(0));
  await workerMod.runReconcileVoidedPlayPurchases(playEnv,db,async()=>"test");
  assert.equal(db.docs.get("users/alice").heldGems,65);
  const debt = await workerMod.handleSyncCloudWallet(db,"alice",{revertEventIds:["spend_123"]});
  assert.equal(debt.refundDebtGems,60);
  assert.equal(debt.overspendConflict,false);
  assert.ok(debt.heldReason);
  assert.deepEqual(debt.conflictingEvents,[]);
  assert.deepEqual(debt.revertedEventIds,[]);
  await verifySample(db,"new");
  assert.equal(db.docs.get("users/alice").heldGems,5);
  assert.equal(db.docs.get("users/alice").pendingSpendConflict,false);
  const reply = await workerMod.handleSyncCloudWallet(db,"alice",{revertEventIds:["spend_123"]});
  assert.deepEqual(reply.revertedEventIds,[]);
  assert.deepEqual(db.docs.get("users/alice").unlockedRewardIds,["hat"]);
});

test("wallet rejects ambiguous batches without writing an incomplete ledger", async () => {
  const db = memoryFirestore({"users/alice":{sparkCoins:100}});
  const item = {eventId:"event_one",sourceType:"SESSION",direction:"EARN"};
  for (const data of [{events:[item,item]}, {events:[item,null]}, {events:Array(151).fill(item)},
                      {events:[item],revertEventIds:["spend_123"]}, {revertEventIds:["bad"]}]) {
    await assert.rejects(workerMod.handleSyncCloudWallet(db,"alice",data),{code:"invalid-argument"});
  }
  assert.equal(db.docs.get("users/alice").sparkCoins,100);
  assert(![...db.docs.keys()].some(k=>k.includes("/currency_events/")));
});

test("daily milestone chest accepts completed daily missions without workout steps and holds unearned tiers", async () => {
  const today = Math.floor(Date.now() / 86400000);
  const db = memoryFirestore({
    "users/alice": { sparkCoins: 100, sparkGems: 0, dailyWorkoutEpochDay: today, dailyWorkoutStepsMask: 0 },
    [`users/alice/missions/D_${today}_1_solve`]: { claimed: true, currentCount: 40, targetCount: 40 },
    [`users/alice/missions/D_${today}_2_accuracy`]: { claimed: false, currentCount: 1, targetCount: 1 },
    [`users/alice/missions/D_${today}_3_game`]: { claimed: false, currentCount: 0, targetCount: 1 },
  });
  db.queryCollection = async () => assert.fail("An earning-only sync must not query historical spends");
  const ok = await workerMod.handleSyncCloudWallet(db, "alice", {
    events: [{
      eventId: "ev_chest_2",
      direction: "EARN",
      sourceType: "DAILY_MILESTONE_CHEST",
      sourceId: "2",
      claimKey: `daily_milestone:${today}:2`,
      coinsDelta: 50,
      gemsDelta: 0,
      epochDay: today,
      createdAtMillis: Date.now(),
      metadataJson: "{}",
    }],
  });
  assert.deepEqual(ok.acceptedEventIds, ["ev_chest_2"]);
  assert.deepEqual(ok.heldEventIds, []);

  const held = await workerMod.handleSyncCloudWallet(db, "alice", {
    events: [{
      eventId: "ev_chest_3",
      direction: "EARN",
      sourceType: "DAILY_MILESTONE_CHEST",
      sourceId: "3",
      claimKey: `daily_milestone:${today}:3`,
      coinsDelta: 100,
      gemsDelta: 0,
      epochDay: today,
      createdAtMillis: Date.now(),
      metadataJson: "{}",
    }],
  });
  assert.deepEqual(held.acceptedEventIds, []);
  assert.deepEqual(held.heldEventIds, ["ev_chest_3"]);
});

test("daily and weekly mission claims survive midnight and week rollover while rejecting older periods", async () => {
  const today = Math.floor(Date.now() / 86400000);
  const yesterday = today - 1;
  const twoDaysAgo = today - 2;
  const thisWeek = Math.floor((today + 3) / 7);
  const lastWeek = thisWeek - 1;
  const db = memoryFirestore({
    "users/alice": { sparkCoins: 100, sparkGems: 0 },
    [`users/alice/missions/D_${yesterday}_1_solve`]: { claimed: true, currentCount: 40, targetCount: 40 },
    [`users/alice/missions/D_${twoDaysAgo}_1_solve`]: { claimed: true, currentCount: 40, targetCount: 40 },
    [`users/alice/missions/W_${lastWeek}_1_solve`]: { claimed: true, currentCount: 300, targetCount: 300 },
    [`users/alice/missions/W_${lastWeek}_2_games`]: { claimed: true, currentCount: 5, targetCount: 5 },
    [`users/alice/missions/W_${lastWeek}_3_quests`]: { claimed: true, currentCount: 3, targetCount: 3 },
  });
  const reply = await workerMod.handleSyncCloudWallet(db, "alice", {
    events: [
      {
        eventId: "ev_dm_prev",
        direction: "EARN",
        sourceType: "DAILY_MISSION",
        sourceId: `D_${yesterday}_1_solve`,
        claimKey: `mission:D_${yesterday}_1_solve`,
        coinsDelta: 40,
        gemsDelta: 0,
        epochDay: today,
        createdAtMillis: Date.now(),
        metadataJson: "{}",
      },
      {
        eventId: "ev_dm_old",
        direction: "EARN",
        sourceType: "DAILY_MISSION",
        sourceId: `D_${twoDaysAgo}_1_solve`,
        claimKey: `mission:D_${twoDaysAgo}_1_solve`,
        coinsDelta: 40,
        gemsDelta: 0,
        epochDay: today,
        createdAtMillis: Date.now(),
        metadataJson: "{}",
      },
      {
        eventId: "ev_wm_prev",
        direction: "EARN",
        sourceType: "WEEKLY_MISSION",
        sourceId: `W_${lastWeek}_1_solve`,
        claimKey: `mission:W_${lastWeek}_1_solve`,
        coinsDelta: 180,
        gemsDelta: 0,
        epochDay: today,
        createdAtMillis: Date.now(),
        metadataJson: "{}",
      },
      {
        eventId: "ev_wall_prev",
        direction: "EARN",
        sourceType: "WEEKLY_ALL_MISSIONS_GEM",
        sourceId: String(lastWeek),
        claimKey: `weekly_all_missions:${lastWeek}`,
        coinsDelta: 0,
        gemsDelta: 10,
        epochDay: today,
        createdAtMillis: Date.now(),
        metadataJson: "{}",
      },
    ],
  });
  assert.deepEqual(reply.acceptedEventIds, ["ev_dm_prev", "ev_wm_prev", "ev_wall_prev"]);
  assert.deepEqual(reply.heldEventIds, ["ev_dm_old"]);
});

test("reconcilePlayPurchases processes bounded batches and reports remaining work", async (t) => {
  const db = memoryFirestore({ "users/alice": { sparkGems: 0, purchasedGems: 0 } });
  for (let i = 0; i < 8; i++) {
    const token = `pending_tok_${i}`;
    const hash = await catalog.sha256Hex(token);
    db.docs.set(`users/alice/pending_purchases/${hash}`, {
      userId: "alice",
      tokenHash: hash,
      productId: "pack_gems_starter",
      purchaseToken: token,
      state: "PENDING",
    });
  }
  t.mock.method(globalThis, "fetch", async () => playResponse(0));

  const first = await workerMod.handleReconcilePlayPurchases(playEnv, db, async () => "test", "alice", {
    purchases: [],
  });
  assert.equal(first.processedPendingCount, workerMod.MAX_RECONCILE_TOKENS_PER_CALL);
  assert.equal(first.newlyCreditedCount, workerMod.MAX_RECONCILE_TOKENS_PER_CALL);
  assert.equal(first.hasMore, true);
  assert.equal(first.remainingCount, 8 - workerMod.MAX_RECONCILE_TOKENS_PER_CALL);

  const second = await workerMod.handleReconcilePlayPurchases(playEnv, db, async () => "test", "alice", {
    purchases: [],
  });
  assert.equal(second.processedPendingCount, 8 - workerMod.MAX_RECONCILE_TOKENS_PER_CALL);
  assert.equal(second.newlyCreditedCount, 8 - workerMod.MAX_RECONCILE_TOKENS_PER_CALL);
  assert.equal(second.hasMore, false);
  assert.equal(second.remainingCount, 0);
  assert.equal(db.docs.get("users/alice").purchasedGems, 8 * 80);
});

test("overspend conflict query returns the newest active spends first", async () => {
  const initial = {
    "users/alice": {
      sparkCoins: 0,
      sparkGems: 0,
      earnedGems: 50,
      spentGems: 350,
      pendingSpendConflict: true,
    },
  };
  for (let i = 1; i <= 35; i++) {
    initial[`users/alice/currency_events/spend_${String(i).padStart(2, "0")}`] = {
      eventId: `spend_${String(i).padStart(2, "0")}`,
      direction: "SPEND",
      syncStatus: "ACCEPTED",
      sourceType: "STREAK_FREEZE_BUY",
      sourceId: `freeze_${i}`,
      coinsDelta: 0,
      gemsDelta: 10,
      createdAtMillis: i * 1000,
    };
  }
  const db = memoryFirestore(initial);
  const reply = await workerMod.handleSyncCloudWallet(db, "alice", { events: [] });
  assert.equal(reply.overspendConflict, true);
  assert.equal(reply.conflictingEvents.length, 30);
  assert.equal(reply.conflictingEvents[0].eventId, "spend_35");
  assert.equal(reply.conflictingEvents.at(-1).eventId, "spend_06");
});

test("Play products grant identical coins and gems on Android and the Worker", () => {
  const source = readFileSync(path.join(__dirname,
    "../../app/src/main/java/com/example/billing/PlayBillingManager.kt"), "utf8");
  const packs = [...source.matchAll(/productId = "(pack_[a-z_]+)"[^)]*?coinsGranted = (\d+),[^)]*?gemsGranted = (\d+)/g)];
  assert.equal(packs.length, 5);
  assert.deepEqual(Object.fromEntries(packs.map(([, id, coins, gems]) =>
    [id, { coins: Number(coins), gems: Number(gems) }])), catalog.PACK_REWARDS);
});

test("digest-bound purchases credit once and a mixed batch reports every failed check", async t => {
  const db = memoryFirestore({"users/alice":{sparkGems:0}});
  const id = "p1." + (await catalog.sha256Hex("potatomath:play:v1:alice")).slice(0,60);
  t.mock.method(globalThis, "fetch", async url => {
    if (String(url).endsWith("/offline")) throw Error("unavailable");
    if (String(url).endsWith("/wrong")) return playResponse(0,{obfuscatedExternalAccountId:"bob"});
    if (String(url).endsWith("/unknown")) return playResponse(9);
    return playResponse(0,{obfuscatedExternalAccountId:id});
  });
  await verifySample(db,"paid");
  const allPurchases = ["offline","wrong","unknown","paid","second"].map(purchaseToken=>({purchaseToken,productId:"pack_gems_starter"}));
  const firstReply = await workerMod.handleReconcilePlayPurchases(playEnv,db,async()=>"test","alice",{
    purchases: allPurchases
  });
  assert.equal(firstReply.failedCount,3);
  assert.equal(firstReply.hasMore,true);
  const secondReply = await workerMod.handleReconcilePlayPurchases(playEnv,db,async()=>"test","alice",{
    purchases: allPurchases,
    checkedHashes: firstReply.checkedHashes,
  });
  assert.equal(secondReply.newlyCreditedCount,1);
  assert.equal(secondReply.serverSparkGems,160);
});

test("a full page of still pending orders cannot hide the next order", async t => {
  const db = memoryFirestore({"users/alice":{}});
  for (let i=0;i<7;i++) {
    const purchaseToken = "sweep"+i;
    db.docs.set("users/alice/pending_purchases/"+await catalog.sha256Hex(purchaseToken),
      {productId:"pack_gems_starter",purchaseToken});
  }
  t.mock.method(globalThis,"fetch",async()=>playResponse(2));
  const sweep = checkedHashes => workerMod.handleReconcilePlayPurchases(playEnv,db,async()=>"test","alice",{checkedHashes});
  const page = await sweep([]);
  assert.equal(page.pendingCount, workerMod.MAX_RECONCILE_TOKENS_PER_CALL);
  const next = await sweep(page.checkedHashes);
  assert.equal(next.pendingCount, 7 - workerMod.MAX_RECONCILE_TOKENS_PER_CALL);
  assert.equal(next.hasMore,false);
  assert.equal(new Set([...page.checkedHashes,...next.checkedHashes]).size,7);
});

test("the Worker confirms consumption only after the wallet and retry job commit", async t => {
  const db = memoryFirestore({"users/alice":{}});
  const job = "play_delivery_jobs/" + await catalog.sha256Hex("delivery");
  let calls = 0;
  t.mock.method(globalThis, "fetch", async url => {
    if (!String(url).endsWith(":consume")) return playResponse(0, {consumptionState:0});
    calls++;
    assert.equal(db.docs.get("users/alice").sparkGems,80);
    assert(db.docs.has(job));
    return new Response(null,{status:204});
  });
  assert.equal((await verifySample(db,"delivery")).consumed,true);
  assert.equal(calls,1);
  assert(!db.docs.has(job));
  assert.equal((await verifySample(db,"delivery")).alreadyCredited,true);
  assert.equal(calls,1);
});

test("a failed leaderboard query is evicted and the next request can recover", async () => {
  const db = memoryFirestore({});
  db.docResourceName = () => "standings-retry";
  let queries = 0;
  db.queryCollection = async () => {
    if (++queries === 1) throw Error("unavailable");
    return [];
  };
  const now = Date.parse("2026-12-13T23:59:58Z");
  await assert.rejects(league.readStandings(db,"alice","All",now),/unavailable/);
  const board = await league.readStandings(db,"alice","All",now);
  assert.equal(board.refreshAfterMillis,2000);
  assert.deepEqual(board.entries,[]);
  assert.equal(queries,2);
});

test("concurrent inbox requests use contention backoff without relaxing the limit", async () => {
  const db = memoryFirestore({ "users/alice": { syncVersion: 1 } });
  const transact = db.runTransaction.bind(db);
  db.runTransaction = (callback, options) => {
    assert.equal(options.contentionBackoff, true);
    return transact(callback);
  };
  const request = () => workerMod.enforceRateLimit(db, "alice", "giftInbox", 1, 60_000);
  await request();
  await assert.rejects(request(), { code: "resource-exhausted" });
});

test("rate limits block excess calls and allow allowWhileDeleting routes while deletion is active", async () => {
  const db = memoryFirestore({"users/alice":{deletingAccount:true}});
  await assert.rejects(
    workerMod.enforceRateLimit(db, "alice", "syncCloudWallet", 5, 60_000, false),
    /Account deletion is in progress/
  );
  await workerMod.enforceRateLimit(db, "alice", "deleteUserAccountData", 2, 60_000, true);
  await workerMod.enforceRateLimit(db, "alice", "deleteUserAccountData", 2, 60_000, true);
  assert.equal(db.docs.has("users/alice/rate_limits/deleteUserAccountData"),false);
  await assert.rejects(
    workerMod.enforceRateLimit(db, "alice", "deleteUserAccountData", 2, 60_000, true),
    /Too many requests right now/
  );
});

test("level payouts match the XP curve and stop after level 1000", () => {
  for (const level of [2, 5, 10, 999, 1000, 1001]) {
    const event = {direction: "EARN", sourceType: "LEVEL_UP", sourceId: String(level), metadata: {},
      epochDay: Math.floor(Date.now()/86400000), createdAtMillis: Date.now()};
    const reward = catalog.evaluateIncomingEvent(event);
    assert.equal(reward.valid, level <= 1000);
    if (!reward.valid) continue;
    assert.equal(reward.serverCoins, 50);
    assert.equal(reward.serverGems, level % 5 === 0 ? 10 : 0);
    const xp = 40 * (level * level - 1);
    assert.ok(catalog.validateActivity(event, {xp: xp - 1}, new Map(), []).reason);
    assert.equal(catalog.validateActivity(event, {xp}, new Map(), []).claimKey, "level_up:" + level);
  }
});

test("large practice rewards require bounded amounts and backed-up solves", () => {
  const event = { direction: "EARN", sourceType: "TRAINING_BONUS", coinsDelta: 220, gemsDelta: 0,
    metadata: { solvedCount: 240, workoutStepBit: 2 }, epochDay: Math.floor(Date.now()/86400000), createdAtMillis: Date.now() };
  assert.equal(catalog.evaluateIncomingEvent(event).valid, true);
  assert.equal(catalog.evaluateIncomingEvent({...event, coinsDelta: 720}).valid, false);
  assert.equal(catalog.validateActivity(event, { totalSolved: 240 }, new Map(), []).reason, undefined);
  assert.ok(catalog.validateActivity(event, { totalSolved: 239 }, new Map(), []).reason);
});

test("Phase A hardening blocks training/replay farming, non-canonical milestone IDs, and unowned mascot spoofing", async () => {
  const today = Math.floor(Date.now() / 86400000);
  const now = Date.now();
  const db = memoryFirestore({
    "users/alice": {
      sparkCoins: 100,
      sparkGems: 0,
      totalSolved: 5,
      bestStreak: 100,
      completedLessonIds: "trick_scale25",
      equippedMascotId: "mascot_pip",
      unlockedRewardIds: ["mascot_pip"],
    },
    [`users/alice/sessions/s_${now}_SPEED_DRILL`]: {
      timestampMillis: now,
      epochDay: today,
      mode: "SPEED_DRILL",
      difficulty: "EASY",
      durationSeconds: 30,
      correctCount: 10,
      wrongCount: 0,
      maxCombo: 10,
    },
  });

  const res = await workerMod.handleSyncCloudWallet(db, "alice", {
    events: [
      {
        eventId: "ev_train_over",
        direction: "EARN",
        sourceType: "TRAINING_BONUS",
        sourceId: "",
        coinsDelta: 220,
        gemsDelta: 0,
        epochDay: today,
        createdAtMillis: now,
        metadataJson: JSON.stringify({ solvedCount: 1 }),
      },
      {
        eventId: "ev_train_ok",
        direction: "EARN",
        sourceType: "TRAINING_BONUS",
        sourceId: "",
        coinsDelta: 24,
        gemsDelta: 0,
        epochDay: today,
        createdAtMillis: now,
        metadataJson: JSON.stringify({ solvedCount: 5 }),
      },
      {
        eventId: "ev_train_exceed_total",
        direction: "EARN",
        sourceType: "TRAINING_BONUS",
        sourceId: "",
        coinsDelta: 24,
        gemsDelta: 0,
        epochDay: today,
        createdAtMillis: now,
        metadataJson: JSON.stringify({ solvedCount: 1 }),
      },
      {
        eventId: "ev_exam_1",
        direction: "EARN",
        sourceType: "EXAM_LESSON_REPLAY",
        sourceId: "trick_scale25",
        coinsDelta: 15,
        gemsDelta: 0,
        epochDay: today,
        createdAtMillis: now,
        metadataJson: "{}",
      },
      {
        eventId: "ev_exam_2",
        direction: "EARN",
        sourceType: "EXAM_LESSON_REPLAY",
        sourceId: "trick_scale25",
        coinsDelta: 15,
        gemsDelta: 0,
        epochDay: today,
        createdAtMillis: now,
        metadataJson: "{}",
      },
      {
        eventId: "ev_ms_bad",
        direction: "EARN",
        sourceType: "STREAK_MILESTONE",
        sourceId: "0100",
        coinsDelta: 0,
        gemsDelta: 120,
        epochDay: today,
        createdAtMillis: now,
        metadataJson: "{}",
      },
      {
        eventId: "ev_sess_bad_mascot",
        direction: "EARN",
        sourceType: "SESSION",
        sourceId: "SPEED_DRILL",
        coinsDelta: 50,
        gemsDelta: 0,
        epochDay: today,
        createdAtMillis: now,
        metadataJson: JSON.stringify({
          sessionTimestamp: now,
          sessionMode: "SPEED_DRILL",
          difficulty: "EASY",
          correctCount: 10,
          wrongCount: 0,
          maxCombo: 10,
          elapsedSeconds: 30,
          mascotId: "mascot_frost_queen",
        }),
      },
    ],
  });

  assert.deepEqual(res.acceptedEventIds.sort(), ["ev_train_ok", "ev_exam_1", "ev_exam_2", "ev_sess_bad_mascot"].sort());
  assert.equal(db.docs.get("users/alice/currency_events/ev_sess_bad_mascot").coinsDelta, 12);
  assert.equal(db.docs.get("users/alice/currency_events/ev_exam_2").syncStatus, "DUPLICATE_IGNORED");
  assert.equal(db.docs.get("users/alice/currency_events/ev_exam_2").coinsDelta, 0);
  assert.deepEqual(res.heldEventIds.sort(), ["ev_ms_bad", "ev_train_exceed_total", "ev_train_over"].sort());
});

test("player coin notices start at 10,000 pending coins without changing the ledger", () => {
  const wallet = Object.freeze({heldCoins:9999, heldGems:0, heldReason:"review",
    heldEventIds:["pending"], earnedCoins:42});
  const notice = workerMod.playerWalletNotice;
  assert.deepEqual(notice(wallet), {...wallet,heldCoins:0,heldReason:""});
  for (const heldCoins of [10000,10001]) {
    const above = {...wallet,heldCoins};
    assert.deepEqual(notice(above),above);
  }
  assert.deepEqual(notice({...wallet,heldGems:2}), {...wallet,heldCoins:0,heldGems:2});
  const refund = {...wallet,heldCoins:10004,refundDebtCoins:5};
  assert.deepEqual(notice(refund),{...refund,heldCoins:5});
  assert.equal(notice({...wallet,pendingSpendConflict:true}).heldReason,"review");
  assert.equal(wallet.heldCoins,9999);
});

test("expired Play page restarts the same window without advancing the watermark", async t => {
  const path = "billing_jobs/voided_play_purchases";
  const now = Date.now();
  const db = memoryFirestore({[path]: {revision: 4, throughMillis: now-90000,
    pendingStartMillis: now-100000, pendingThroughMillis: now-1000, pendingPageToken: "stale", pendingItemOffset: 7}});
  t.mock.method(globalThis,"fetch",async url => String(url).includes("token=stale")
    ? new Response(null, {status:400}) : Response.json({}));
  await workerMod.runReconcileVoidedPlayPurchases(playEnv, db, async()=>"test");
  assert.equal(db.docs.get(path).pendingPageToken, "");
  assert.equal(db.docs.get(path).pendingItemOffset, 0);
  assert.equal(db.docs.get(path).throughMillis, now-90000);
  await workerMod.runReconcileVoidedPlayPurchases(playEnv, db, async()=>"test");
  assert.equal(db.docs.get(path).throughMillis, now-1000);
});

test("missing delivery is retained for review after bounded retries", async t => {
  const log = captureCommerce(t);
  const path = "play_delivery_jobs/missing";
  const db = memoryFirestore({[path]: {attempts:2, productId:"pack_gems_starter",purchaseToken:"missing",nextAttemptMillis:0}});
  t.mock.method(globalThis,"fetch",async()=>new Response(null,{status:404}));
  await delivery.runPlayDeliveryJobs(db,async()=>"test","com.byrj.potato");
  assert.equal(db.docs.get(path).needsReview,true);
  assert.ok(log.some(e=>e.operation==="delivery" && e.outcome==="review" && e.retries==="2-4"));
  assert.equal(db.docs.get(path).nextAttemptMillis,Number.MAX_SAFE_INTEGER);
});

test("versioned backups require a matching version for non-empty wallet batches", async () => {
  const db = memoryFirestore({"users/alice": {syncVersion:3}});
  await assert.rejects(workerMod.handleSyncCloudWallet(db,"alice",{events:[{
    eventId:"daily_test",direction:"EARN",sourceType:"HIGH_FIVE",coinsDelta:5
  }]}),{code:"failed-precondition"});
  assert.deepEqual(db.docs.get("users/alice"), {syncVersion:3});
  assert.ok(![...db.docs.keys()].some(path => path.includes("/currency_events/")));
});

test("tester rewards require approval and never become Play ownership", async () => {
  const db = memoryFirestore({"users/alice": {syncVersion:4, unlockedRewardIds:["mascot_pip"]}});
  const preview = ["mascot_akari", "secret_unhide_limited_5", "theme_akari_night", "theme_akari_dawn",
    "color_akari_jade", "color_akari_plum", "color_akari_indigo", "fx_akari_fireflies", "fx_akari_lanterns",
    "hat_akari_sakura", "hat_akari_moon", "title_akari_keeper",
      "mascot_rio",
      "secret_unhide_limited_6",
      "hat_rio_bolt",
      "hat_rio_crown",
      "fx_rio_comets",
      "fx_rio_equalizer",
      "color_rio_mint",
      "color_rio_grape",
      "color_rio_coral",
      "theme_rio_night",
      "theme_rio_dawn",
      "title_rio_rider"];
  for (const sourceId of preview) {
    const sourceType = sourceId.startsWith("mascot_") ? "MASCOT_PURCHASE" : "REWARD_PURCHASE";
    assert.equal(catalog.evaluateIncomingEvent({direction:"SPEND", sourceType, sourceId, metadata:{}}).valid, false);
  }
  const request = {events:[],backupVersion:4,testerRewardIds:["mascot_frost_queen","dev_grant_freya",...preview,"unexpected"]};
  await workerMod.handleSyncCloudWallet(db,"alice",request,"bob");
  assert.equal(db.docs.get("users/alice").testerRewardIds,undefined);
  await workerMod.handleSyncCloudWallet(db,"alice",request,"alice");
  assert.deepEqual(db.docs.get("users/alice").testerRewardIds,["mascot_frost_queen","dev_grant_freya",...preview]);
  assert.deepEqual(db.docs.get("users/alice").unlockedRewardIds,["mascot_pip"]);
});

test("verified mascot spending adds ownership once and retains previous rewards", async () => {
  const db = memoryFirestore({"users/alice": {syncVersion:1,earnedCoins:1000,sparkCoins:1100,unlockedRewardIds:["mascot_pip"]}});
  const request = {backupVersion:1,events:[{eventId:"purchase_mochi",direction:"SPEND",sourceType:"MASCOT_PURCHASE",
    sourceId:"mascot_mochi",coinsDelta:500,gemsDelta:0,createdAtMillis:Date.now()}]};
  await workerMod.handleSyncCloudWallet(db,"alice",request);
  await workerMod.handleSyncCloudWallet(db,"alice",request);
  assert.deepEqual(db.docs.get("users/alice").unlockedRewardIds,["mascot_pip","mascot_mochi"]);
  assert.equal(db.docs.get("users/alice").sparkCoins,600);
});

const { settleDueDuels, rivals, roster, puzzle, eraseRival, pruneRivals } = await import(path.join(outDir, "rivals.js"));
const alice = "tester_alice", bob = "tester_bobby";
const privateConfig = { RIVALS_ACCESS:"private", RIVALS_ROSTER:JSON.stringify({[alice]:"123456",[bob]:"654321"}) };
test("Rivals fails closed even when a roster remains configured", async () => {
  for (const config of [{}, { ...privateConfig, RIVALS_ACCESS:"closed" }, {...privateConfig,RIVALS_ACCESS:"public"},
    {...privateConfig,RIVALS_ROSTER:"bad"}, {...privateConfig,RIVALS_ROSTER:'{"tester_alice":"123456","tester_bobby":"123456"}'}]) {
    assert.equal(roster(config).size, 0);
  }
  assert.equal((await rivals(null, roster(privateConfig), "unlisted", {})).result.enabled,false);
});
function privateRoom(rewards=false) {
  const db = memoryFirestore({ ["users/"+alice]:{}, ["users/"+bob]:{},
    ["device_sessions/"+alice]:{generation:"1"}, ["device_sessions/"+bob]:{generation:"2"} });
  const ids = roster(privateConfig);
  const call = async (uid,action="state",extra={}) => (await rivals(db,ids,uid,{action,...extra},rewards)).result;
  let linkId;
  const invite = () => call(alice,"invite",{linkId,code:"654321",mode:"+",level:"Easy"});
  const connect = async () => {
    const request=await call(alice,"add",{code:"654321"});
    linkId=(await call(bob,"accept",{code:"123456",linkId:request.friends[0].linkId})).friends[0].linkId;
  };
  return { db, ids, call, invite, connect };
}
test("Rivals requires mutual friendship, verified game recipient and one answer per question", async t => {
  let now = 100000;
  t.mock.method(Date,"now",()=>now);
  const { call, invite, connect } = privateRoom();
  await assert.rejects(invite);
  await connect();
  const {id} = await invite();
  await assert.rejects(call(alice,"join",{id}));
  assert.equal((await call(bob,"join",{id})).phase,"ready");
  assert.equal((await call(bob,"ready",{id})).phase,"ready");
  assert.equal((await call(alice,"ready",{id})).phase,"countdown");
  await assert.rejects(call(alice,"cancel",{id}));
  await assert.rejects(call(alice,"answer",{id,index:0,answer:2}));
  now += 5100;
  const a = await call(alice);
  assert.equal(a.question,(await call(bob)).question);
  assert.equal(a.answer,undefined);
  assert.ok(!JSON.stringify(a).includes(bob));
  const payload = { id, index:0, answer:a.question.split(" + ").map(Number).reduce((x,y)=>x+y) };
  await call(alice,"answer",payload);
  assert.equal((await call(alice,"answer",payload)).score,2);
  now += 60000;
  assert.equal((await call(alice,"answer",{...payload,index:1})).phase,"result");
  assert.equal((await call(bob)).phase,"result");
  assert.equal((await call(bob)).rival,2);
  const result=await call(bob);
  assert.equal(result.rivalIndex,1);
  assert.equal(result.rivalCorrect,1);
  assert.equal(result.index,0);
  assert.deepEqual(result.review,[]);
  assert.equal((await call(alice)).rivalIndex,0);
});
test("Rivals expires invitations and removes revoked peers and stale device notifications", async t => {
  let now = 100000;
  t.mock.method(Date,"now",()=>now);
  const { db, ids, call, invite, connect } = privateRoom();
  await connect();
  await call(bob,"alerts",{token:"x".repeat(60)});
  db.docs.set("device_sessions/"+bob,{generation:"3"});
  assert.equal((await call(bob)).alerts,false);
  const {id} = await invite();
  now += 91000;
  await assert.rejects(call(bob,"join",{id}));
  await invite();
  ids.delete(bob);
  assert.equal((await call(bob)).enabled,false);
  assert.equal((await call(alice)).phase,undefined);
  assert.equal((await call(alice)).enabled,false);
});
test("Rivals clears messages and relationships on account deletion",async () => {
  const { db, call, invite, connect } = privateRoom();
  await connect();
  await invite();
  await call(bob,"alerts",{token:"y".repeat(60)});
  await workerMod.handleDeleteUserAccountData(db,bob,Math.floor(Date.now()/1000));
  await db.runTransaction(tx=>eraseRival(tx,bob));
  assert.ok(![...db.docs.keys()].some(k=>k.startsWith("rivals_") && (k.endsWith(bob)||!k.endsWith(alice))));
  assert.equal((await call(bob)).enabled,false);
  assert.deepEqual((await call(alice)).friends,[]);
});

test("Rivals distributes correct values across all four ranks in every mode",()=>{
  for (const mode of ["Mixed","+","−","×","÷"]) for (const level of ["Easy","Medium","Hard"]) {
    const counts=[0,0,0,0];
    for(let seed=1;seed<=100;seed++) for(let i=0;i<20;i++) {
      const {answer,options,question}=puzzle({mode,level,seed:seed*239801},i);
      const [x,op,y]=question.split(" ");
      assert.equal(answer,{"+":+x + +y,"−":x-y,"×":x*y,"÷":x/y}[op]);
      assert.equal(new Set(options).size,4);
      assert.ok(options.every(n=>Number.isInteger(n)&&n>=0));
      counts[options.sort((a,b)=>a-b).indexOf(answer)]++;
    }
    assert.ok(counts.every(n=>n>400&&n<600));
  }
});

test("Rivals protects accepted friendships from stale cancellations and hides private preferences",async()=>{
  const {call,ids,db}=privateRoom();
  const linkId=(await call(alice,"add",{code:"654321"})).friends[0].linkId;
  const friend=(await call(bob,"accept",{code:"123456",linkId})).friends[0];
  await assert.rejects(call(alice,"withdraw",{code:"654321",linkId}));
  const data={code:"123456",linkId:friend.linkId};
  await call(bob,"alias",{...data,alias:"My friend"});
  assert.equal((await call(alice)).friends[0].alias,"");
  await call(bob,"alerts",{token:"z".repeat(60)});
  await call(bob,"mute",{...data,muted:true});
  const {result,push}=await rivals(db,ids,alice,{action:"invite",code:"654321",linkId:friend.linkId,mode:"+",level:"Hard"});
  assert.equal(push,null);
  await assert.rejects(call(bob,"unfriend",data));
  await call(bob,"cancel",{id:result.id});
  assert.equal((await call(alice)).notice,"Invitation declined.");
  const blocked=await call(bob,"block",data);
  await assert.rejects(call(alice,"add",{code:"654321"}));
  await call(bob,"unblock",{...data,linkId:blocked.friends[0].linkId});
  assert.equal((await call(alice)).friends.length,0);
});

test("Rivals readiness expires without the host and after a session change",async t=>{
  let now=100000;
  t.mock.method(Date,"now",()=>now);
  const {db,call,connect,invite}=privateRoom();
  await connect();
  const {id}=await invite();
  now+=85000;
  await call(bob,"join",{id});
  await call(bob,"ready",{id});
  db.docs.set("device_sessions/"+bob,{generation:"new"});
  assert.equal((await call(alice,"ready",{id})).phase,"ready");
  now+=13000;
  assert.equal((await call(bob,"ready",{id})).phase,"ready");
  now+=18000;
  assert.equal((await call(alice)).notice,"Invitation expired.");
});

test("Rivals rematches from two open recaps reuse the invitation and still require consent",async t=>{
  let now=100000;
  t.mock.method(Date,"now",()=>now);
  const {call,connect,invite}=privateRoom();
  await connect();
  const {id}=await invite();
  await call(bob,"join",{id});
  await call(bob,"ready",{id});
  await call(alice,"ready",{id});
  now+=66000;
  const a=await call(alice), b=await call(bob);
  assert.equal(a.phase,"result");
  assert.equal(b.phase,"result");
  const rematch=(uid,s)=>call(uid,"invite",{id:s.id,code:s.opponent,linkId:s.friends[0].linkId,
    mode:s.mode,level:s.level,seconds:s.seconds,format:s.format});
  const waiting=await rematch(alice,a);
  assert.equal(waiting.phase,"waiting");
  now+=1000;
  const incoming=await rematch(bob,b);
  assert.equal(incoming.phase,"invited");
  assert.equal(incoming.id,waiting.id);
  assert.equal(incoming.remaining,waiting.remaining-1000);
  assert.equal((await rematch(alice,a)).id,waiting.id);
  assert.equal((await call(bob,"join",{id:incoming.id})).phase,"ready");
});

test("Rivals grades batches once and preserves reviews over immediate rematches",async t=>{
  let now=100000;
  t.mock.method(Date,"now",()=>now);
  const {call,connect,invite}=privateRoom();
  await connect();
  const {id}=await invite();
  await call(bob,"join",{id});
  await call(bob,"ready",{id});
  await call(alice,"ready",{id});
  now+=6200;
  const questions=(await call(alice)).questions;
  assert.equal(questions.length,4);
  assert.ok(questions.every(q=>!("answer" in q)&&!("seed" in q)));
  const batch={id,index:0,answers:questions.map(q=>q.question.split(" + ").map(Number).reduce((a,b)=>a+b))};
  assert.equal((await call(alice,"answer",batch)).score,8);
  assert.equal((await call(alice,"answer",batch)).index,4);
  now+=60000;
  await invite();
  const history=(await call(bob,"history")).history;
  assert.equal(history[0].rival,8);
  assert.equal(history[0].review.length,0);
  assert.equal((await call(alice,"history")).history[0].review.length,4);
});

test("Rivals migrates accepted links and isolates deletion from malformed legacy state",async()=>{
  const {db,call}=privateRoom();
  db.docs.set("private_rivals/room",{state:JSON.stringify({friends:[{from:alice,to:bob,accepted:true}],games:[],alerts:{}})});
  assert.equal((await call(bob)).friends[0].status,"friend");
  assert.equal(db.docs.has("private_rivals/room"),false);
  db.docs.set("private_rivals/room",{state:"{"+bob});
  await workerMod.handleDeleteUserAccountData(db,bob,Math.floor(Date.now()/1000));
  assert.equal(db.docs.get("users/"+bob).deletingAccount,true);
  await assert.rejects(db.runTransaction(tx=>eraseRival(tx,bob)));
  await db.runTransaction(tx=>eraseRival(tx,"nonparticipant"));
});

test("Rivals removes expired records even when the private switch is closed",async t=>{
  let now=100000;
  t.mock.method(Date,"now",()=>now);
  const {db,call,connect,invite}=privateRoom();
  await connect();
  await call(alice,"alerts",{token:"y".repeat(60)});
  const {id}=await invite();
  await call(bob,"join",{id});
  await call(bob,"ready",{id});
  await call(alice,"ready",{id});
  now+=67000;
  await call(bob);
  assert.equal((await call(alice,"answer",{id,index:0,answers:[1]})).phase,"result");
  await invite();
  now+=31*86400000;
  await pruneRivals(db);
  assert.ok(![...db.docs.keys()].some(k=>/^rivals_(history|matches|invites|devices)/.test(k)));
  assert.equal((await call(bob)).friends[0].status,"friend");
});

const cups=await import(path.join(outDir,"potatoLeague.js"));
const options={size:20,rewards:true,demotion:false,simulated:true};
function cupFixture(t) {
  let now=Date.parse("2026-12-16T05:00:00Z");
  t.mock.method(Date,"now",()=>now);
  const db=memoryFirestore({});
  const add=async(uid,name="Meera")=>{
    db.docs.set("users/"+uid,{completedLessonIds:"trick_scale25",equippedMascotId:"mascot_mochi"});
    db.docs.set("device_sessions/"+uid,{authTime:Math.floor(now/1000)-100});
    return cups.leagueBoard(db,uid,{action:"join",name},options);
  };
  const read=(uid,opts=options)=>cups.leagueBoard(db,uid,{action:"read"},opts);
  return {db,add,read,tick:n=>now+=n};
}
test("League gates names and groups, hides IDs and keeps simulations independent",async t=>{
  const {db,add,read}=cupFixture(t);
  await assert.rejects(add("test_account_name","not-an-approved-name"));
  const board=await add("test_account_name");
  assert.equal(board.entries.length,20);
  assert.equal(board.simulated,19);
  assert.ok(!JSON.stringify(board).includes("test_account_name"));
  const peers=b=>b.entries.filter(e=>!e.mine);
  assert.deepEqual(peers(board),peers(await read("test_account_name")));
  assert.equal((await read("test_account_name",{...options,simulated:false})).entries.length,1);
  for(let i=0;i<20;i++) await add("other_"+i,"Isha");
  assert.equal((await read("test_account_name")).simulated,0);
  assert.equal((await read("other_19")).simulated,19);
  await db.runTransaction(tx=>cups.eraseLeague(tx,"other_1"));
  assert.equal((await read("test_account_name")).simulated,1);
});
test("League wallet credits only fresh accepted activity after membership, once",async t=>{
  const {db,add,read,tick}=cupFixture(t);
  const {ticket}=await add("runner");
  tick(61000);
  const now=Date.now(),epochDay=Math.floor(now/86400000);
  const ev={eventId:"lesson123",sourceType:"EXAM_LESSON_REPLAY",sourceId:"trick_scale25",direction:"EARN",
    coinsDelta:15,gemsDelta:0,epochDay,createdAtMillis:now,metadataJson:JSON.stringify({leagueTicket:ticket})};
  const upload=events=>workerMod.handleSyncCloudWallet(db,"runner",{events},"",options);
  await assert.rejects(upload([ev,ev]));
  assert.equal((await upload([ev])).leagueGain.points,10);
  assert.equal((await upload([ev])).leagueGain,null);
  assert.equal((await upload([{...ev,eventId:"lesson124"}])).leagueGain,null);
  assert.equal((await read("runner")).entries.find(e=>e.mine).xp,10);
  const m=db.docs.get("users/runner/potato_league/member");
  const session={...ev,sourceType:"SESSION",metadata:{leagueTicket:ticket,sessionTimestamp:now,correctCount:20,elapsedSeconds:30}};
  const points=(item,login=now-70000)=>cups.activityPoints(item,m,now,login);
  assert.equal(points(session),80);
  for(const change of [{createdAtMillis:now-80000},{sourceType:"DEV_COINS"},{metadata:{}},
      {metadata:{...session.metadata,leagueTicket:"other"}},{metadata:{...session.metadata,ranked:true}}])
    assert.equal(points({...session,...change}),0);
  assert.equal(points(session,now-10000),0);
  await cups.leagueBoard(db,"runner",{action:"leave",ticket},options);
  await assert.rejects(cups.leagueBoard(db,"runner",{action:"join",name:"Meera"},options));
  assert.equal((await read("runner")).joined,false);
});
test("League simulated leaders never take prizes or demote a person and rollover pays once",async t=>{
  const {db,add,read,tick}=cupFixture(t);
  const {ticket,week,ends}=await add("runner");
  await db.runTransaction(tx=>cups.creditSprint(tx,"runner",week,ticket,400,42,options));
  for(const uid of ["runner2","runner3"]) {
    const other=await add(uid);
    await db.runTransaction(tx=>cups.creditSprint(tx,uid,week,other.ticket,100,22,options));
  }
  tick(ends-Date.now()+130000);
  await cups.sweepGroups(db,options);
  await cups.sweepGroups(db,options);
  const b=await read("runner");
  assert.equal(b.tier,1);
  assert.equal(b.history[0].rank,1);
  assert.equal(b.history[0].coins,300);
  assert.equal(db.docs.get("users/runner").earnedCoins,300);
  assert.equal(b.entries.find(e=>e.mine).xp,0);
  assert.equal(b.entries.find(e=>e.mine).champion,true);
  assert.equal(b.entries.find(e=>e.mine).podium,1);
});
test("League promotions and demotions use human slots and respect tier boundaries",()=>{
  const people=Array.from({length:20},(_,i)=>({uid:String(i),xp:20-i}));
  const g={tier:2,demotion:true};
  assert.equal(cups.outcome(g,people[4],people).next,3);
  assert.equal(cups.outcome(g,people[5],people).next,2);
  assert.equal(cups.outcome(g,people[19],people).next,1);
  assert.equal(cups.outcome({...g,tier:0},people[19],people).next,0);
  assert.equal(cups.outcome({...g,tier:6},people[0],people).next,6);
  assert.equal(cups.outcome(g,people[8],people.slice(0,9)).next,2);
});

test("League sprint needs enrollment and publishes exactly once to the correct group",async t=>{
  const {db,add,read,tick}=cupFixture(t);
  const args={...ranked,leagueVersion:3};
  db.docs.set("users/runner",{});
  await assert.rejects(league.issueSprint(db,"runner",args,options));
  await add("runner");
  await assert.rejects(league.issueSprint(db,"runner",ranked,options));
  const {weekKey,challengeId}=await league.issueSprint(db,"runner",args,options);
  const answers=db.docs.get("users/runner/leaderboard_challenges/active").questions.slice(0,10)
    .map(({qid,expectedAnswer},i)=>({qid,answer:expectedAnswer,answeredAtOffsetMs:1000*(i+1)}));
  tick(60000);
  for(let i=0;i<2;i++) {
    const result=await league.submitSprint(db,"runner",{weekKey,challengeId,answers},options);
    assert.equal(result.sessionXpEarned,115);
  }
  assert.equal((await read("runner")).entries.find(e=>e.mine).xp,115);
  assert.equal(db.docs.has("weekly_leaderboard/"+weekKey+"_runner"),false);
});

test("League keeps this week’s offline practice separate while last week settles",async t=>{
  const {db,add,read,tick}=cupFixture(t);
  const {ticket,ends}=await add("runner");
  tick(ends-Date.now()+60000);
  const now=Date.now(),epochDay=Math.floor(now/86400000);
  const session={eventId:"after_reset",sourceType:"SESSION",sourceId:"SPEED_DRILL",direction:"EARN",
    coinsDelta:12,gemsDelta:0,epochDay,createdAtMillis:now,metadataJson:JSON.stringify({
      leagueTicket:ticket,sessionTimestamp:now,sessionMode:"SPEED_DRILL",difficulty:"EASY",
      correctCount:10,wrongCount:0,maxCombo:10,elapsedSeconds:30,mascotId:"mascot_pip"})};
  db.docs.set("users/runner/sessions/s_"+now+"_SPEED_DRILL",{timestampMillis:now,epochDay,mode:"SPEED_DRILL",
    difficulty:"EASY",durationSeconds:30,correctCount:10,wrongCount:0,maxCombo:10});
  const uploaded=await workerMod.handleSyncCloudWallet(db,"runner",{events:[session]},"",options);
  assert.equal(uploaded.leagueGain.points,40);
  tick(70000);
  const b=await read("runner");
  assert.equal(b.entries.find(e=>e.mine).xp,40);
  assert.equal(b.history.length,0);
  assert.equal((await read("runner")).entries.find(e=>e.mine).xp,40);
});

test("Developer trial keeps Play standings and routes submissions by issued ticket",async t=>{
  const env={POTATO_LEAGUE_ENABLED:"trial",LEAGUE_SIMULATED_PLAYERS:"true",LEAGUE_REWARDS:"true",LEAGUE_DEMOTION:"true"};
  const route=(r,v)=>cups.trialOptions(env,r,v);
  assert.equal(route("readStandings"),undefined);
  assert.equal(route("startLeaderboardChallenge",1),undefined);
  assert.deepEqual(route("settle"),{...options,rewards:false});
  assert.ok(cups.trialOptions({POTATO_LEAGUE_ENABLED:"true"},"readStandings"));
  assert.equal(cups.trialOptions({},"potatoLeague"),undefined);
  const {db,tick}=cupFixture(t);
  db.docs.set("users/runner",{});
  db.docs.set("device_sessions/runner",{authTime:Math.floor(Date.now()/1000)-100});
  const board=await cups.leagueBoard(db,"runner",{action:"join",name:"Meera"},route("potatoLeague"));
  assert.equal(board.simulated,19);
  assert.equal(board.rewards,false);
  for (const version of [1,3]) {
    const {weekKey,challengeId}=await league.issueSprint(db,"runner",{...ranked,leagueVersion:version},route("startLeaderboardChallenge",version));
    const [q]=db.docs.get("users/runner/leaderboard_challenges/active").questions;
    tick(60000);
    await league.submitSprint(db,"runner",{weekKey,challengeId,leagueVersion:4-version,answers:[{qid:q.qid,answer:q.expectedAnswer,answeredAtOffsetMs:1000}]},route("publishWeeklyLeaderboard",4-version));
    assert.equal(db.docs.get("weekly_leaderboard/"+weekKey+"_runner").weeklyXp,9);
    const data=await cups.leagueBoard(db,"runner",{action:"read"},route("potatoLeague"));
    assert.equal(data.entries.find(e=>e.mine).xp,version===3?9:0);
  }
});

test("League allows custom English nicknames, separates display suffixes and rejects unsafe input",async t=>{
  const {db,add,read}=cupFixture(t);
  for(const n of [null,"","a","@x","12345","a\nB","a\u202eB","a".repeat(19),"a1234567","Admin","\u00e904","\u092804","x@y.in","https://example.com"])
    assert.throws(()=>cups.nickname(n));
  const first=await add("u1","  My   Potato_04  ");
  assert.equal(first.nickname,"My Potato_04");
  for(const n of first.choices) assert.equal(cups.nickname(n),n);
  const second=await add("u2","my potato_04");
  assert.equal(second.entries.find(r=>r.mine).name,"my potato_04 2");
  assert.equal(second.nickname,"my potato_04");
  await cups.leagueBoard(db,"u2",{action:"rename",ticket:second.ticket,name:"Neha04"},options);
  assert.equal((await read("u2")).nickname,"Neha04");
  assert.equal((await read("u1")).nickname,"My Potato_04");
});

test("Practice handles and XP schedules stay stable and start early each Monday",()=>{
  for(let seed=0;seed<100;seed++){
    const g={week:2950,size:20,tier:0,seed,rows:[{}]};
    const at=m=>cups.practiceRows(g,cups.start(g.week)+m*60000);
    assert.ok(at(0).some(r=>r.xp>0));
    const early=at(20),later=at(1400);
    assert.ok(early.filter(r=>r.xp>0).length>=3);
    assert.ok(early.some(r=>r.xp===0));
    assert.ok(early.some(r=>/\d/.test(r.name)));
    assert.ok(early.every((r,i)=>r.name===later[i].name && r.xp<=later[i].xp));
    assert.equal(new Set(later.map(r=>r.name)).size,19);
    g.rows.push({});
    assert.deepEqual(at(1400),later.slice(0,-1));
  }
});

test("Late uploads respect each practice day's UTC cap and migrate existing totals", async t=>{
  const {db,add,tick,read}=cupFixture(t);
  const {ticket}=await add("runner");
  const path="users/runner/potato_league/member";
  const played=Date.now();
  db.docs.set(path,{...db.docs.get(path),day:Math.floor(played/86400000),earned:1995});
  tick(86400000);
  const event=at=>({direction:"EARN",sourceType:"EXAM_LESSON_FIRST",createdAtMillis:at,metadata:{leagueTicket:ticket}});
  const credit=events=>db.runTransaction(tx=>cups.creditPractice(tx,"runner",{},events,options));
  assert.equal((await credit([event(Date.now()),event(played)])).points,30);
  assert.equal(await credit([event(played)]),null);
  assert.equal((await credit(Array.from({length:90},()=>event(Date.now())))).points,1975);
  assert.equal(await credit([event(Date.now())]),null);
  assert.equal((await read("runner")).entries.find(r=>r.mine).xp,2005);
});

test("A prior group prize cannot duplicate or block legacy settlement",async ()=>{
  const db=leagueFixture();
  const now=Date.parse("2026-12-14T00:10:00Z");
  const weekKey="w_"+(catalog.serverUtcWeekNumber(now)-1);
  for(const userId of ["first","second"]){
    db.docs.set("users/"+userId,{earnedCoins:10});
    db.docs.set("weekly_leaderboard/"+weekKey+"_"+userId,
      {weekKey,userId,division:"Gold",weeklyXp:userId==="first"?200:100,bestQpm:40});
  }
  db.docs.set("users/first/currency_events/league_"+weekKey,{sourceType:"LEAGUE_PRIZE"});
  assert.equal(await league.settlePreviousWeek(db,now),true);
  assert.equal(await league.settlePreviousWeek(db,now),false);
  assert.equal(db.docs.get("users/first").earnedCoins,10);
  assert.equal(db.docs.get("users/second").earnedCoins,210);
});

test("Closing midweek only permits final settlement during the following week",()=>{
  const week=3000;
  const env={WEEKLY_LEAGUE_ENABLED:"false",LEAGUE_FINAL_WEEK:String(week)};
  assert.equal(workerMod.finishingClosedWeek(env,cups.start(week)),false);
  assert.equal(workerMod.finishingClosedWeek(env,cups.start(week+1)),true);
  assert.equal(workerMod.finishingClosedWeek(env,cups.start(week+2)),false);
  assert.equal(workerMod.finishingClosedWeek({},cups.start(week+1)),false);
});

test("Private Rivals pays both accounts once, caps rematches and tracks distinct UTC days",async t=>{
  let now=Date.parse("2026-12-14T06:00:00Z");
  t.mock.method(Date,"now",()=>now);
  const {db,call,connect,invite}=privateRoom(true);
  db.docs.set("users/"+alice,{xp:90,level:1,backupSnapshotId:"s",backupSnapshotVersion:4,syncVersion:4});
  await connect();
  const play=async (mode="win")=>{
    const {id}=await invite();
    await call(bob,"join",{id});
    await call(alice,"ready",{id,rewardVersion:1});
    await call(bob,"ready",{id,rewardVersion:mode==="old"?0:1});
    now+=6500;
    const q=(await call(alice)).questions;
    const answers=q.map(x=>x.question.split(" + ").map(Number).reduce((a,b)=>a+b));
    await call(alice,"answer",{id,index:0,answers});
    await call(bob,"answer",{id,index:0,answers:answers.slice(0,mode==="idle"?1:mode==="draw"?4:3)});
    if(mode==="leave") await call(alice,"leave",{id});
    now+=61000;
    if(mode==="win"){
      db.failBeforeCommit=true;
      await assert.rejects(call(bob));
      assert.equal(db.docs.has("users/"+alice+"/currency_events/rival_"+id),false);
    }
    const b=await call(bob,"state",{rewardVersion:1});
    const a=await call(alice,"state",{rewardVersion:1});
    assert.equal((await call(alice)).xp,a.xp);
    assert.equal((await call(bob,"history")).history[0].coins,b.coins);
    return {a,b};
  };
  assert.equal((await play("old")).a.xp,undefined);
  assert.equal((await play("leave")).a.reason,"left");
  assert.equal((await play("idle")).a.reason,"practice");
  assert.equal(db.docs.get("users/"+alice).xp,90);
  const {a,b}=await play();
  assert.deepEqual([a.xp,a.coins,b.xp,b.coins,a.rewardCount,b.rewardDays],[35,20,30,20,1,1]);
  assert.equal(db.docs.get("users/"+alice).level,2);
  assert.equal(db.docs.get("users/"+alice).backupSnapshotVersion,5);
  assert.equal((await play("draw")).b.xp,10);
  assert.equal((await play()).a.xp,15);
  assert.equal((await play()).a.reason,"limit");
  assert.equal(db.docs.get("users/"+alice).xp,150);
  assert.equal(db.docs.get("users/"+alice).earnedCoins,30);
  assert.equal(db.docs.get("users/"+bob).earnedCoins,30);
  assert.equal(db.docs.get("users/"+alice).rivalBaseXp,90);
  now+=86400000;
  assert.equal((await play()).a.rewardDays,2);
  now+=86400000;
  assert.equal((await play()).b.rewardDays,3);
  now+=5*86400000;
  assert.equal((await play()).a.rewardDays,1);
  assert.ok(![...db.docs.keys()].some(k=>k.includes("weekly_leaderboard") || k.includes("potato_groups")));
});

test("Rivals live frames keep access checks, skip lobby reads and settle on the full path", async t => {
  let now=200000;
  t.mock.method(Date,"now",()=>now);
  const {db,call,connect,invite}=privateRoom(true);
  await connect();
  const {id}=await invite();
  await call(bob,"join",{id});
  await call(bob,"ready",{id,rewardVersion:1});
  await call(alice,"ready",{id,rewardVersion:1});
  const paths=new Set();
  let writes=0;
  const run=db.runTransaction.bind(db);
  db.runTransaction=fn=>run(tx=>fn({...tx,
    get:async path=>{paths.add(path);return tx.get(path);},
    getAll:async (...keys)=>{keys.forEach(k=>paths.add(k));return tx.getAll(...keys);},
    set:(...args)=>{writes++;return tx.set(...args);}
  }));
  const hint={liveId:id,foreground:true,rewardVersion:1};
  assert.equal((await call(alice,"state",hint)).phase,"countdown");
  now+=5100;
  paths.clear();
  const full=await call(alice);
  assert.ok(paths.has("users/"+bob+"/player_safety/state"));
  assert.equal(paths.size,12);
  paths.clear();
  const frame=await call(alice,"state",hint);
  assert.equal(paths.size,6);
  assert.ok(!paths.has("users/"+bob+"/player_safety/state"));
  for (const uid of [alice,bob]) for(const collection of ["users","device_sessions"])
    assert.ok(paths.has(collection+"/"+uid));
  assert.equal(frame.liveOnly,true);
  assert.deepEqual(frame.questions,full.questions);
  assert.ok(!JSON.stringify(frame).includes(bob));
  const answer={...hint,id,index:0,answer:frame.options[0]};
  writes=0;
  await call(alice,"answer",answer);
  await call(alice,"answer",answer);
  assert.equal(writes,1);
  assert.equal(paths.size,6);
  assert.equal((await call(alice,"state",{liveId:"wrong"})).liveOnly,undefined);
  db.docs.get("users/"+bob).deletingAccount=true;
  assert.equal((await call(alice,"state",hint)).questions,undefined);
  await assert.rejects(call(alice,"answer",answer));
  db.docs.get("users/"+bob).deletingAccount=false;
  now+=60000;
  const ended=await call(alice,"state",hint);
  assert.equal(ended.phase,"result");
  assert.equal(ended.liveOnly,undefined);
  assert.equal(ended.reason,"practice");
});

test("repeated notification registration and balance checks keep unchanged documents", async t=>{
  let now=1700000000000;
  t.mock.method(Date,"now",()=>now);
  const {db,call,connect}=privateRoom();
  await connect();
  const token="t".repeat(80);
  await call(alice,"alerts",{token});
  const path="rivals_devices/"+alice;
  const before=db.docs.get(path);
  now+=60000;
  await call(alice,"alerts",{token});
  assert.equal(db.docs.get(path),before);
  await call(alice,"alerts",{token:"n".repeat(80)});
  assert.notEqual(db.docs.get(path),before);
  const query=t.mock.method(db,"queryCollection");
  await workerMod.handleSyncCloudWallet(db,alice,{events:[]});
  const profile=db.docs.get("users/"+alice);
  await workerMod.handleSyncCloudWallet(db,alice,{events:[]});
  assert.equal(db.docs.get("users/"+alice),profile);
  assert.equal(query.mock.callCount(),0);
});

test("a Firestore service denial is not a player device rejection", async t => {
  const db=new firestoreMod.FirestoreRestClient("p","d",async()=>"token");
  for (const [status,code] of [[403,"PERMISSION_DENIED"],[401,"UNAUTHENTICATED"],
                              [429,"RESOURCE_EXHAUSTED"],[503,"UNAVAILABLE"]]) {
    const mock=t.mock.method(globalThis,"fetch", async()=>Response.json(
      {error:{status:code,message:"internal project information"}},{status}));
    await assert.rejects(db.getDoc("users/alice"),err=>
      err.status===503 && err.code==="unavailable" && !err.message.includes("internal project"));
    mock.mock.restore();
  }
});

test("Optional third slot preserves the original pair, stays private and cannot add a fourth tester",async()=>{
  const config={...privateConfig,RIVALS_THIRD:"tester_third:123456"};
  const ids=roster(config);
  assert.equal(ids.size,3);
  assert.equal(ids.get(alice),"123456");
  assert.equal(ids.get(bob),"654321");
  assert.equal(ids.get("tester_third"),"123457");
  assert.equal(roster({...config,RIVALS_ACCESS:"closed"}).size,0);
  assert.equal(roster({...config,RIVALS_ROSTER:"{}"}).size,0);
  for(const slot of ["","tester_alice:333333","tester_third:123456,tester_fourth:111111","tester_third:12345"]) {
    assert.deepEqual(roster({...config,RIVALS_THIRD:slot}),roster(privateConfig));
  }
  assert.equal((await rivals(null,ids,"unlisted_tester",{action:"state"})).result.enabled,false);
});

test("Fourth private slot preserves codes, lists all friends and prevents double booking",async()=>{
  const c="third_player", d="fourth_player";
  const config={...privateConfig,RIVALS_THIRD:c+":123456",RIVALS_FOURTH:d+":123456"};
  const {db,ids,call,connect}=privateRoom();
  await connect();
  const roster4=roster(config);
  assert.deepEqual([...roster4.values()],["123456","654321","123457","123458"]);
  assert.equal(roster({...config,RIVALS_ACCESS:"closed"}).size,0);
  for (const invalid of [c+":111111","bad",d+":000000",d+":111111,other:123456"])
    assert.deepEqual(roster({...config,RIVALS_FOURTH:invalid}),roster({...config,RIVALS_FOURTH:undefined}));
  for(const uid of [c,d]){
    ids.set(uid,roster4.get(uid));
    db.docs.set("users/"+uid,{});
    db.docs.set("device_sessions/"+uid,{generation:"1"});
  }
  assert.equal((await call("outside_user")).enabled,false);
  async function link(a,b){
    const request=await call(a,"add",{code:ids.get(b)});
    const linkId=request.friends.find(f=>f.code===ids.get(b)).linkId;
    const accepted=await call(b,"accept",{code:ids.get(a),linkId});
    const current=accepted.friends.find(f=>f.code===ids.get(a)).linkId;
    return (from,to)=>call(from,"invite",{linkId:current,code:ids.get(to),mode:"+",level:"Easy"});
  }
  await link(alice,c);
  await link(alice,d);
  const bd=await link(bob,d);
  const cd=await link(c,d);
  assert.equal((await cd(c,d)).phase,"waiting");
  const lobby=await call(alice,"state",{lobbyOpen:true});
  assert.equal(lobby.friends.length,3);
  for(const peer of [bob,c,d])
    assert.equal(lobby.friends.find(f=>f.code===ids.get(peer)).availability,peer===bob?undefined:"Invited");
  await assert.rejects(bd(bob,d),/another duel/);
  await assert.rejects(bd(d,bob),/another duel/);
});

test("A fifth private player can duel the fourth without blocking a separate pair",async()=>{
  const c="third_player",d="fourth_player",e="fifth_player";
  const config={...privateConfig,RIVALS_THIRD:c+":333333",RIVALS_FOURTH:d+":444444"};
  const five=roster({...config,RIVALS_FIFTH:e+":444444"});
  assert.equal(five.get(e),"444445");
  assert.deepEqual(roster({...config,RIVALS_FIFTH:d+":111111"}),roster(config));
  const {ids,call,connect,db,invite}=privateRoom();
  await connect();
  for (const uid of [c,d,e]) {
    ids.set(uid,five.get(uid));
    db.docs.set("users/"+uid,{});
    db.docs.set("device_sessions/"+uid,{generation:"1"});
  }
  const request=await call(d,"add",{code:ids.get(e)});
  const accepted=await call(e,"accept",{code:ids.get(d),linkId:request.friends[0].linkId});
  const round=await call(e,"invite",{code:ids.get(d),linkId:accepted.friends[0].linkId,mode:"+",level:"Easy"});
  assert.equal(round.phase,"waiting");
  assert.equal((await invite()).phase,"waiting");
  assert.equal((await call(d)).id,round.id);
  assert.equal((await call(c)).friends.length,0);
});

test("Rivals shows nickname prefixes and equipped companions only after acceptance", async()=>{
  const {db,call}=privateRoom();
  db.docs.set("users/"+bob,{displayName:"Neha Rao",equippedMascotId:"mascot_frost_queen"});
  db.docs.set("users/"+alice,{displayName:"Mira Shah",equippedMascotId:"mascot_wukong"});
  const request=await call(alice,"add",{code:"654321"});
  assert.equal(request.mascot,"mascot_wukong");
  assert.equal(request.friends[0].name,undefined);
  assert.equal((await call(bob)).friends[0].mascot,undefined);
  const accepted=await call(bob,"accept",{code:"123456",linkId:request.friends[0].linkId});
  assert.equal(accepted.friends[0].name,"Mira");
  assert.equal(accepted.peerMascot,"mascot_pip");
  for (const preview of ["mascot_wukong","mascot_cinderella","mascot_aurelia"]) {
    db.docs.set("users/"+alice,{displayName:"Mira Shah",equippedMascotId:preview});
    const friend=await call(bob);
    assert.equal(friend.friends[0].mascot,"mascot_pip");
    assert.equal(friend.peerMascot,"mascot_pip");
    assert.equal(JSON.stringify(friend).includes(preview),false);
    assert.equal((await call(alice)).mascot,preview);
  }
  const a=await call(alice);
  assert.equal(a.friends[0].name,"Neha");
  assert.equal(a.friends[0].mascot,"mascot_frost_queen");
  db.docs.set("users/"+bob,{displayName:"private@example.com",equippedMascotId:"invalid"});
  assert.equal((await call(alice)).friends[0].name,"");
  for(const displayName of ["contact.example","Name1234567","Name 123 456 789"]){
    db.docs.set("users/"+bob,{displayName,equippedMascotId:"invalid"});
    assert.equal((await call(alice)).friends[0].name,"");
  }
  assert.equal((await call(alice)).peerMascot,"mascot_pip");
  await call(bob,"block",{code:"123456",linkId:accepted.friends[0].linkId});
  assert.deepEqual((await call(alice)).friends,[]);
});

test("lost deletion response has a scoped receipt which never authorizes a mutation", async () => {
  const db = memoryFirestore({"users/a": {xp: 17}});
  const ticket = await workerMod.issueReceipt("test-key","a");
  const check = (uid, value) => workerMod.deletionAccepted(db,"test-key",uid,value);
  assert.equal(await check("a", ticket), false);
  await workerMod.handleDeleteUserAccountData(db, "a", Math.floor(Date.now()/1000), ticket);
  assert.equal(await check("a", ticket), true);
  assert.equal(await check("b", ticket), false);
  assert.equal(await check("a", ticket.slice(0,-1)+"!"), false);
  assert.equal(await check("a", await workerMod.issueReceipt("test-key","a")), false);
  db.docs.set("users/a", { xp: 17 });
  assert.equal(await check("a", ticket), false);
  db.docs.set("users/a", { deletingAccount: true });
  db.docs.delete("account_deletion_jobs/a");
  assert.equal(await check("a", ticket), false);
});

test("League retains same-installation ticket credit before reauthentication, never after",async t=>{
  const {db,add,read,tick}=cupFixture(t);
  await add("runner");
  const session=db.docs.get("device_sessions/runner");
  session.deviceHash="phone";
  const {ticket}=await read("runner");
  tick(41000);
  const at=Date.now();
  const event=(time,proof=ticket)=>({createdAtMillis:time,sourceType:"SESSION",direction:"EARN",
    metadata:{sessionTimestamp:time,correctCount:10,elapsedSeconds:30,leagueTicket:proof}});
  const credit=ev=>db.runTransaction(tx=>cups.creditPractice(tx,"runner",{},[ev],options));
  tick(60000);
  session.authTime=Math.floor(Date.now()/1000);
  assert.equal((await credit(event(at))).points,40);
  const renewed=await read("runner");
  assert.notEqual(renewed.ticket,ticket);
  assert.equal((await credit(event(at-1000))).points,40);
  tick(40000);
  assert.equal(await credit(event(Date.now())),null);
  assert.equal(await credit(event(at,renewed.ticket)),null);
  session.deviceHash="other";
  assert.equal(await credit(event(at-2000)),null);
});
test("League solo participation pays nothing and sprint gains stop at the UTC cap",async t=>{
  const {db,add,read,tick}=cupFixture(t);
  const {ticket,week,ends}=await add("solo");
  const score=xp=>db.runTransaction(tx=>cups.creditSprint(tx,"solo",week,ticket,xp,30,options));
  assert.equal((await score(990)).points,990);
  assert.equal((await score(55)).points,10);
  assert.equal((await score(100)).points,0);
  assert.equal((await read("solo")).sprintToday,1000);
  tick(86400000);
  assert.equal((await score(4)).points,4);
  tick(ends-Date.now()+130000);
  await cups.sweepGroups(db,options);
  assert.equal((await read("solo")).history[0].coins,0);
});
test("League keeps earned target at ten scorers and breaks ties by first accepted score",async t=>{
  const {db,add,read}=cupFixture(t);
  const people=Array.from({length:10},(_,i)=>({uid:String(i),xp:380-i*10}));
  for(const n of [9,10]) assert.equal(cups.outcome({tier:0},people[3],people.slice(0,n)).next,1);
  const a=await add("a"),b=await add("b");
  for(const [uid,board] of [["b",b],["a",a]])
    await db.runTransaction(tx=>cups.creditSprint(tx,uid,board.week,board.ticket,400,42,options));
  assert.equal((await read("b")).rank,1);
  assert.equal((await read("a")).rank,2);
  assert.equal((await read("b")).prizeReady,false);
});
test("Rivals third friend can invite after time runs out without either player returning",async t=>{
  let now=900000;
  t.mock.method(Date,"now",()=>now);
  const {db,call,ids,invite,connect}=privateRoom(true);
  await connect();
  const c="third_player";
  ids.set(c,"333333");
  db.docs.set("users/"+c,{});
  db.docs.set("device_sessions/"+c,{generation:"3"});
  const added=await call(c,"add",{code:ids.get(bob)});
  const accepted=await call(bob,"accept",{code:ids.get(c),linkId:added.friends[0].linkId});
  const next=()=>call(c,"invite",{mode:"+",level:"Easy",code:ids.get(bob),
    linkId:accepted.friends.find(f=>f.code===ids.get(c)).linkId});
  const {id}=await invite();
  await call(bob,"join",{id});
  for(const uid of [alice,bob]) await call(uid,"ready",{id,rewardVersion:1});
  now+=7000;
  assert.equal((await call(c,"state",{lobbyOpen:true})).friends[0].availability,"Playing");
  await assert.rejects(next,/another duel/);
  const answers=(await call(alice)).questions.map(q=>q.question.split(" + ").map(Number).reduce((a,b)=>a+b));
  for(const uid of [alice,bob]) await call(uid,"answer",{id,index:0,answers});
  now+=61000;
  db.failBeforeCommit=true;
  await assert.rejects(settleDueDuels(db,ids,true));
  assert.equal(db.docs.get("users/"+alice).xp,undefined);
  assert.equal((await next()).phase,"waiting");
  await settleDueDuels(db,ids,true);
  assert.equal(db.docs.get("users/"+alice).xp,30);
  assert.equal(db.docs.get("users/"+bob).earnedCoins,20);
  assert.equal((await call(alice,"history",{code:ids.get(bob)})).history.length,1);
});
test("Rivals session transfer stops the round without rewards",async t=>{
  let now=900000;
  t.mock.method(Date,"now",()=>now);
  const {db,call,invite,connect}=privateRoom(true);
  await connect();
  const {id}=await invite();
  await call(bob,"join",{id});
  for(const uid of [alice,bob]) await call(uid,"ready",{id,rewardVersion:1});
  now+=7000;
  db.docs.set("device_sessions/"+bob,{generation:"different"});
  const result=await call(bob,"state",{liveId:id});
  assert.equal(result.phase,"result");
  assert.equal(result.transferred,true);
  assert.equal(result.reason,"left");
  assert.equal(result.questions,undefined);
});

test("a pending payment settles while the app is closed and a lost reply restores just its owner", async t => {
  const db = memoryFirestore({"users/alice":{}, "users/bob":{}});
  let state = 2;
  t.mock.method(globalThis,"fetch",async () => playResponse(state));
  const {tokenHash} = await verifySample(db);
  const job = "play_pending_jobs/" + tokenHash;
  assert.equal(db.docs.get("users/alice").purchasedGems, undefined);
  db.docs.get(job).nextAttemptMillis = 0;
  const verify = (uid, id, token) => verifySample(db, token, uid, id);
  await notices.pollPending(db, verify);
  assert.ok(db.docs.get(job).nextAttemptMillis > Date.now());
  db.docs.get(job).nextAttemptMillis = 0;
  state = 0;
  await notices.pollPending(db, verify);
  assert(!db.docs.has(job));
  assert.equal(db.docs.get("users/alice").purchasedGems,80);
  const recover = uid => workerMod.handleReconcilePlayPurchases(playEnv, db, async()=>"test", uid,
    {recoverHashes:[tokenHash], purchases:[]});
  assert.deepEqual((await recover("bob")).recoveredOrders,[]);
  const result = await recover("alice");
  assert.deepEqual(result.recoveredOrders,[{tokenHash, productId:"pack_gems_starter", refunded:false, coins:0, gems:80}]);
  assert.equal(result.serverSparkGems,80);
});

test("a failed pending check retries and cancellation removes the job without granting", async t => {
  const db = memoryFirestore({"users/alice":{}});
  let state = 2;
  t.mock.method(globalThis,"fetch",async () => playResponse(state));
  const {tokenHash} = await verifySample(db);
  const job = "play_pending_jobs/" + tokenHash;
  db.docs.get(job).nextAttemptMillis = 0;
  await notices.pollPending(db, async () => {throw Error("offline")});
  assert.equal(db.docs.get(job).attempts,1);
  db.docs.get(job).nextAttemptMillis = 0;
  state = 1;
  await notices.pollPending(db, (uid,id,token) => verifySample(db,token,uid,id));
  assert(!db.docs.has(job));
  assert.equal(db.docs.get("play_purchase_tokens/"+tokenHash).refunded,true);
  assert.equal(db.docs.get("users/alice").purchasedGems ?? 0,0);
});

test("Play notifications recover a missing upload, deduplicate and defer unbound orders", async t => {
  const db = memoryFirestore({"users/alice":{}});
  await workerMod.handleReconcilePlayPurchases(playEnv,db,async()=>"test","alice",{});
  const account = await notices.playAccountId("alice");
  const receivedMessages = ["known","unknown"].map(ackId => ({ackId, message:{data:btoa(JSON.stringify({
    packageName:playEnv.PLAY_PACKAGE_NAME,oneTimeProductNotification:{sku:"pack_gems_starter",purchaseToken:ackId}
  }))}}));
  let acknowledgements=0;
  t.mock.method(globalThis,"fetch",async (url,init) => {
    if(url.endsWith(":pull")) return Response.json({receivedMessages});
    if(url.endsWith(":acknowledge")) {
      assert.deepEqual(JSON.parse(init.body).ackIds,["known"]);
      assert.equal(db.docs.get("users/alice").sparkGems,80);
      acknowledgements++;
      return Response.json({});
    }
    return playResponse(0,{obfuscatedExternalAccountId:url.endsWith("/known")?account:undefined});
  });
  for (let i=0;i<2;i++) await notices.pullPlayOrders(db,"projects/demo/subscriptions/play",
    playEnv.PLAY_PACKAGE_NAME,"test","test",(uid,id,token)=>verifySample(db,token,uid,id));
  assert.equal(acknowledgements,2);
  assert.equal(db.docs.get("users/alice").purchasedGems,80);
});

test("cold-start refund scan resumes its original page on the next quarter hour", async t => {
  const now = Date.now();
  const start = now - 29 * 86400000 - 900000;
  const path = "billing_jobs/voided_play_purchases";
  const db = memoryFirestore({[path]:{pendingStartMillis:start,pendingThroughMillis:now-900000,
    pendingPageToken:"next",throughMillis:start}});
  t.mock.method(globalThis,"fetch",async url=>{
    assert.equal(new URL(url).searchParams.get("token"),"next");
    assert.equal(new URL(url).searchParams.get("startTime"),String(start));
    return Response.json({});
  });
  await workerMod.runReconcileVoidedPlayPurchases(playEnv,db,async()=>"test");
  assert.equal(db.docs.get(path).throughMillis,now-900000);
});

const checkoutIdentity = {uid:"alice",authTime:1,emailVerified:true,email:"tester@gmail.com"};
const checkoutSecret = {PLAY_CHECKOUT_MODE:"testing",PLAY_CHECKOUT_EMAILS:"tester@gmail.com"};

test("new checkout requires a recent successful pull on the configured subscription", async t => {
  const db = memoryFirestore({"users/alice":{}});
  const sub = "projects/demo/subscriptions/play";
  const env = {...playEnv, ...checkoutSecret, PLAY_RTDN_SUBSCRIPTION:sub};
  const reconcile = () => workerMod.handleReconcilePlayPurchases(env,db,async()=>"test","alice",{recoveryProtocol:2},checkoutIdentity);
  assert.equal((await reconcile()).checkoutReady,false);
  t.mock.method(globalThis,"fetch",async () => Response.json({}));
  await notices.pullPlayOrders(db,sub,env.PLAY_PACKAGE_NAME,"test","test",verifySample);
  assert.equal((await reconcile()).checkoutReady,true);
  db.docs.get("billing_jobs/play_notifications").checkedMillis -= 16 * 60_000;
  assert.equal((await reconcile()).checkoutReady,false);
});

function rewardFixture(profile = {}) {
  const now = Date.now();
  const day = Math.floor(now / 86400000);
  const db = memoryFirestore({"users/alice": {sparkCoins: 100, lastMascotGiftDay: day, ...profile}});
  const sync = (...events) => workerMod.handleSyncCloudWallet(db, "alice", {events});
  const gift = {eventId:"highfive_1", direction:"EARN", sourceType:"HIGH_FIVE", sourceId:"",
    coinsDelta:20, gemsDelta:0, epochDay:day, createdAtMillis:now, metadataJson:"{}"};
  return {db, sync, gift, day};
}

test("separate copies and network retries acknowledge one high five without another payout or hold", async () => {
  const {db, sync, gift} = rewardFixture();
  const duplicate = {...gift, eventId:"highfive_2"};
  for (const events of [[gift, duplicate], [duplicate], [{...gift, eventId:"highfive_3"}], []]) {
    const res = await sync(...events);
    assert.equal(res.sparkCoins, 120);
    assert.equal(res.heldCoins, 0);
    assert.deepEqual(res.acceptedEventIds, events.map(e => e.eventId));
    assert.deepEqual(res.heldEventIds, []);
  }
  assert.equal(db.docs.get("users/alice/currency_events/highfive_2").coinsDelta, 0);
  assert.equal(db.docs.get("users/alice").offlineTransferCoins, 20);
});

test("a level with an already credited gem bonus still pays the level coins once", async () => {
  const {gift} = rewardFixture({xp:1000});
  const bonus = {...gift, eventId:"gem_5", sourceType:"LEVEL_UP_BONUS", sourceId:"5", coinsDelta:0, gemsDelta:10};
  const level = {...bonus, eventId:"level_5", sourceType:"LEVEL_UP", coinsDelta:50};
  for (const events of [[bonus,level],[level,bonus]]) {
    const run = rewardFixture({xp:1000});
    const result = await run.sync(...events);
    assert.equal(result.sparkCoins,150);
    assert.equal(result.sparkGems,10);
    assert.equal(result.heldGems,0);
  }
});

test("migration adjustments are recorded separately and still respect the daily transfer ceiling", async () => {
  const {db, sync, gift, day} = rewardFixture({totalSolved:10,xp:100});
  const legacy = {...gift,eventId:"wallet_legacy_v21",sourceType:"LEGACY_BALANCE",sourceId:"v21",coinsDelta:500,gemsDelta:15};
  const result = await sync(legacy);
  assert.equal(result.sparkCoins,510);
  assert.equal(result.sparkGems,1);
  assert.equal(result.heldCoins + result.heldGems,0);
  const row = db.docs.get("users/alice/currency_events/wallet_legacy_v21");
  assert.equal(row.migrationAdjustedCoins,90);
  assert.equal(row.migrationAdjustedGems,14);
  assert.equal((await sync(legacy)).sparkCoins,510);
  const capped = rewardFixture({totalSolved:10,xp:100,offlineTransferDay:day,offlineTransferCoins:49990});
  const limited = await capped.sync(legacy);
  assert.equal(limited.heldCoins,400);
  assert.equal(limited.sparkCoins,110);
  assert.match(limited.heldReason,/daily cloud transfer limit/);
});

test("legacy companion rechecks require unique evidence and never pay a session twice", async () => {
  const heldReason = "Session companion bonus did not match unlocked companions.";
  const {db,sync,day} = rewardFixture({heldCoins:30,heldReason});
  const now = Date.now();
  for (const eventId of ["old_a","old_b"]) {
    db.docs.set("users/alice/currency_events/"+eventId,{eventId,userId:"alice",
      sourceType:"SESSION",sourceId:"SPEED_DRILL",epochDay:day,createdAtMillis:now,
      direction:"EARN",coinsDelta:15,gemsDelta:0,serverCoinsDelta:0,serverGemsDelta:0,
      syncStatus:"HELD",heldReason});
  }
  assert.equal((await sync()).heldCoins,30);
  const path = n => "users/alice/sessions/s_"+(now-n)+"_SPEED_DRILL";
  for (const n of [1,17]) db.docs.set(path(n),{timestampMillis:now-n,mode:"SPEED_DRILL",
    difficulty:"EASY",correctCount:10,wrongCount:0,maxCombo:10,durationSeconds:30,epochDay:day});
  assert.equal((await sync()).heldCoins,30);
  db.docs.delete(path(1));
  const recovered = await sync();
  assert.equal(recovered.heldCoins,0);
  assert.equal(recovered.sparkCoins,112);
  assert.equal(recovered.duplicateEventIds.length,1);
  assert.equal((await sync()).sparkCoins,112);
});

test("late proof releases missions and weekly gems once and ignores inflated amounts",async()=>{
  const {db,sync,gift,day} = rewardFixture();
  const week=Math.floor((day+3)/7);
  const mission={...gift,eventId:"late_daily",sourceId:"D_"+day+"_1_solve",sourceType:"DAILY_MISSION",coinsDelta:40};
  const gems={...gift,eventId:"late_week",sourceId:String(week),sourceType:"WEEKLY_ALL_MISSIONS_GEM",coinsDelta:0,gemsDelta:10};
  const first=await sync(mission,gems,{...mission,eventId:"inflated",coinsDelta:999});
  assert.equal(first.heldCoins,1039);
  assert.equal(first.heldGems,10);
  db.docs.set("users/alice/missions/"+mission.sourceId,{claimed:true,currentCount:40});
  for(const suffix of ["1_solve","2_games","3_quests"])
    db.docs.set("users/alice/missions/W_"+week+"_"+suffix,{claimed:true,currentCount:500});
  const fixed=await sync();
  assert.equal(fixed.sparkCoins,140);
  assert.equal(fixed.sparkGems,10);
  assert.equal(fixed.heldCoins,999);
  assert.equal(fixed.heldGems,0);
  const repeat=await sync(mission,gems);
  assert.equal(repeat.sparkCoins,140);
  assert.equal(repeat.sparkGems,10);
});

test("prior mastery survives a new miss, while missing or mismatched evidence stays held", async () => {
  const expression = "6 + 7";
  const id = (await catalog.sha256Hex(expression)).slice(0,24);
  const {db,sync,gift} = rewardFixture({backupSnapshotId:"active"});
  const path = "users/alice/backup_snapshots/active/mistakes/m_" + id;
  const event = {...gift,eventId:"mastery_1",sourceType:"MISTAKE_MASTERY",sourceId:expression,coinsDelta:10};
  db.docs.set(path,{expression:"different",masteryEarned:true,mastered:false});
  assert.equal((await sync(event)).heldCoins,10);
  db.docs.set(path,{expression,mastered:false});
  assert.equal((await sync()).heldCoins,10);
  db.docs.set(path,{expression,mastered:false,masteryEarned:true});
  const recovered = await sync(event, {...event,eventId:"mastery_2"});
  assert.deepEqual(recovered.resolvedRewardIds,["mastery_1"]);
  assert.deepEqual(recovered.duplicateEventIds,["mastery_2"]);
  assert.equal(recovered.heldCoins,0);
  assert.equal(recovered.sparkCoins,110);
  assert.deepEqual(recovered.acceptedEventIds,["mastery_1","mastery_2"]);
  assert.equal((await sync()).sparkCoins,110);
  const fresh = rewardFixture({backupSnapshotId:"active"});
  fresh.db.docs.set(path, db.docs.get(path));
  assert.equal((await fresh.sync(event)).sparkCoins,110);
});

test("recovery requires proof, respects transfer limits and commits once after an interruption", async t => {
  const log = captureCommerce(t);
  const {db,sync,gift,day} = rewardFixture();
  const expression = "2 + 8";
  const id = (await catalog.sha256Hex(expression)).slice(0,24);
  const event = {...gift,eventId:"mastery_3",sourceType:"MISTAKE_MASTERY",sourceId:expression,coinsDelta:10};
  await sync(event);
  db.docs.set("users/alice/mistakes/m_"+id,{expression,mastered:true});
  Object.assign(db.docs.get("users/alice"),{offlineTransferDay:day,offlineTransferCoins:49995});
  assert.equal((await sync()).heldCoins,10);
  db.docs.get("users/alice").offlineTransferDay = day-1;
  // The rate-limit transaction commits first. Interrupt only the ledger transaction.
  const transact = db.runTransaction.bind(db);
  db.runTransaction = callback => transact(async tx => {
    const reply = await callback(tx);
    if (reply?.resolvedRewardIds?.includes(event.eventId)) db.failBeforeCommit = true;
    return reply;
  });
  await assert.rejects(sync(),/interrupted/);
  assert.equal(log.some(e=>e.outcome==="recovered"),false);
  db.runTransaction = transact;
  assert.equal(db.docs.get("users/alice").heldCoins,10);
  assert.equal((await sync()).sparkCoins,110);
  assert.equal((await sync()).sparkCoins,110);
  assert.equal(db.docs.get("users/alice").offlineTransferCoins,10);
  assert.equal(log.filter(e=>e.outcome==="recovered").length,1);
});

test("old duplicates clear only with a paid claim and leave unrelated holds and refund debt intact", async () => {
  const reason = "Duplicate reward claim blocked (HIGH_FIVE).";
  const {db,sync,gift,day} = rewardFixture({heldCoins:37,heldGems:3,heldReason:reason,spentCoins:110,refundDebtCoins:10});
  const key = "high_five:"+day;
  const path = "users/alice/currency_events/highfive_1";
  db.docs.set(path,{...gift, userId:"alice",syncStatus:"HELD",claimKey:key,serverCoinsDelta:0,serverGemsDelta:0,heldReason:reason});
  assert.equal((await sync()).heldCoins,37);
  db.docs.set("users/alice/claimed_rewards/"+key,{userId:"alice",claimKey:key,eventId:"paid_before"});
  for (const events of [[],[gift],[]]) {
    const reply = await sync(...events);
    assert.equal(reply.heldCoins,17);
    assert.equal(reply.heldGems,3);
    assert.equal(reply.refundDebtCoins,10);
    assert.equal(reply.sparkCoins,0);
    assert.equal(reply.earnedCoins,0);
  }
  assert.equal(db.docs.get(path).syncStatus,"DUPLICATE_IGNORED");
});

test("invalid mastery amounts and unattributed legacy holds cannot be released by a matching last reason", async () => {
  const reason = "Adjusted offline reward (LEGACY_BALANCE) to match official values.";
  const {db,sync,gift} = rewardFixture({heldCoins:90,heldReason:reason});
  assert.equal((await sync()).heldCoins,90);
  const sourceId = "3 + 4";
  const id = (await catalog.sha256Hex(sourceId)).slice(0,24);
  const event = {...gift,eventId:"mastery_wrong",sourceType:"MISTAKE_MASTERY",sourceId,coinsDelta:500};
  assert.equal((await sync(event)).heldCoins,590);
  db.docs.set("users/alice/mistakes/m_"+id,{expression:sourceId,mastered:true});
  const reply = await sync();
  assert.equal(reply.heldCoins,590);
  assert.equal(reply.sparkCoins,100);
  assert.deepEqual(reply.resolvedRewardIds,[]);
});

test("a returned Freya takes only her gift with her and permits a fresh purchase", async () => {
  const db = memoryFirestore({"users/alice": {syncVersion:1, unlockedRewardIds:["fx_glacier_palace"]}});
  const buy = eventId => workerMod.handleSyncCloudWallet(db,"alice",{
    backupVersion:db.docs.get("users/alice").syncVersion, events:[{eventId, direction:"SPEND",
      sourceType:"MASCOT_PURCHASE",sourceId:"mascot_frost_queen",coinsDelta:6000,createdAtMillis:Date.now()}]});
  const inventory = () => db.docs.get("users/alice").unlockedRewardIds;
  await buy("buy_freya");
  assert.ok(inventory().includes("fx_frost_blizzard"));
  const undo = () => workerMod.handleSyncCloudWallet(db,"alice",{revertEventIds:["buy_freya"]});
  assert.deepEqual((await undo()).revokedRewardIds,["mascot_frost_queen","fx_frost_blizzard"]);
  assert.deepEqual(inventory(),["fx_glacier_palace"]);
  assert.deepEqual((await undo()).revokedRewardIds,[]);
  await buy("buy_freya_again");
  assert.ok(inventory().includes("fx_frost_blizzard"));
});

test("medals out of order pay the highest tier once without a false review", async () => {
  const now = Date.now(), epochDay = Math.floor(now/86400000);
  const db = memoryFirestore({"users/alice": {syncVersion:1},
    [`users/alice/sessions/s_${now}_DAILY_CHALLENGE`]: {
      timestampMillis:now,epochDay,mode:"DAILY_CHALLENGE",score:9999}});
  const medal = (sourceId,coinsDelta) => ({eventId:"medal_"+sourceId,sourceId,coinsDelta,
    sourceType:"DAILY_CHALLENGE_MEDAL",direction:"EARN",epochDay,createdAtMillis:now,
    metadataJson:JSON.stringify({sessionTimestamp:now,sessionMode:"DAILY_CHALLENGE"})});
  const sync = () => workerMod.handleSyncCloudWallet(db,"alice",{backupVersion:1,
    events:[medal("SILVER",50),medal("GOLD",85),medal("BRONZE",25)]});
  for (const result of [await sync(),await sync()]) {
    assert.equal(result.earnedCoins,85);
    assert.equal(result.heldCoins,0);
    assert.equal(result.heldReason,"");
  }
});

test("a gem return remains available behind 100 newer coin spends", async () => {
  const db = memoryFirestore({"users/alice":{earnedCoins:65000,spentCoins:65000,spentGems:10},
    "users/alice/currency_events/gem_purchase":{direction:"SPEND",syncStatus:"ACCEPTED",
      sourceType:"REWARD_PURCHASE",sourceId:"hat_red",gemsDelta:10,createdAtMillis:1}});
  for(let i=0;i<100;i++) db.docs.set("users/alice/currency_events/freeze_"+i,{
    direction:"SPEND",syncStatus:"ACCEPTED",sourceType:"STREAK_FREEZE_BUY",coinsDelta:650,createdAtMillis:i+2});
  const result = await workerMod.handleSyncCloudWallet(db,"alice",{events:[]});
  assert.deepEqual(result.conflictingEvents.map(e => e.eventId),["gem_purchase"]);
});

test("fourth bot win reviews only the transfer overflow and above-catalog amount", async () => {
  const now = Date.now(), epochDay = Math.floor(now/86400000);
  const db = memoryFirestore({"users/alice":{syncVersion:1,offlineTransferDay:epochDay,offlineTransferCoins:49990},
    [`users/alice/sessions/s_${now}_BOT_DUEL`]:{
      epochDay,timestampMillis:now,mode:"BOT_DUEL",botName:"Nova Core",wonBotMatch:true}});
  for (const bot of ["beeper","zappy","prism"]) {
    db.docs.set(`users/alice/claimed_rewards/bot_daily:${epochDay}:bot_${bot}`,{userId:"alice"});
  }
  const win = {eventId:"win_nova",direction:"EARN",sourceType:"BOT_DAILY_WIN",sourceId:"bot_nova",
    coinsDelta:103,epochDay,createdAtMillis:now,metadataJson:JSON.stringify({sessionTimestamp:now,sessionMode:"BOT_DUEL"})};
  const result = await workerMod.handleSyncCloudWallet(db,"alice",{backupVersion:1,events:[win]});
  assert.equal(result.earnedCoins,10);
  assert.equal(result.heldCoins,13);
  assert.match(result.heldReason,/transfer limit/);
});

test("a full return dialog includes both currencies when both are short", async () => {
  const db = memoryFirestore({"users/alice":{spentCoins:20000,spentGems:10,streakFreezes:1},
    "users/alice/currency_events/old_gems":{direction:"SPEND",syncStatus:"ACCEPTED",
      sourceType:"REWARD_PURCHASE",sourceId:"hat_red",gemsDelta:10,createdAtMillis:1}});
  for (let i=0;i<31;i++) db.docs.set("users/alice/currency_events/freeze_"+i,{
    direction:"SPEND",syncStatus:"ACCEPTED",sourceType:"STREAK_FREEZE_BUY",coinsDelta:650,createdAtMillis:i+2});
  const result = await workerMod.handleSyncCloudWallet(db,"alice",{events:[]});
  assert.equal(result.conflictingEvents.length,30);
  assert.equal(result.conflictingEvents.at(-1).eventId,"old_gems");
});

test("Freya's gift cannot be purchased separately for zero coins", async () => {
  const db = memoryFirestore({"users/alice":{syncVersion:1,unlockedRewardIds:[]}});
  const response = await workerMod.handleSyncCloudWallet(db,"alice",{backupVersion:1,events:[{
    eventId:"gift_only",direction:"SPEND",sourceType:"REWARD_PURCHASE",sourceId:"fx_frost_blizzard",
    coinsDelta:0,createdAtMillis:Date.now()}]});
  assert.deepEqual(response.heldEventIds,["gift_only"]);
  assert.deepEqual(db.docs.get("users/alice").unlockedRewardIds,[]);
});

test("recovery reconciles an existing partial refund once and ignores older Play quantities", async t => {
  const db = memoryFirestore({"users/alice":{purchasedGems:50, sparkGems:50}});
  let remaining = 3;
  t.mock.method(globalThis,"fetch", async () => playResponse(0,{quantity:3,refundableQuantity:remaining}));
  const {tokenHash} = await verifySample(db);
  for (remaining of [2,2,3,1,0,0]) {
    const result = await workerMod.handleReconcilePlayPurchases(playEnv,db,async()=>"test","alice",{
      purchases:[{productId:"pack_gems_starter",purchaseToken:"sample"}], recoverHashes:[tokenHash]
    });
    const net = Math.min(remaining,2)*80;
    assert.equal(result.failedCount,0);
    assert.equal(result.newlyCreditedCount,0);
    assert.equal(result.serverSparkGems,50+net);
    assert.equal(result.recoveredOrders[0].gems,net);
    assert.equal(db.docs.get("users/alice/receipts/"+tokenHash).gemsRefunded,240-net);
  }
  assert.deepEqual(db.docs.get("users/alice/receipts/"+tokenHash).paymentEvents.map(e=>[e.id,e.gems]),
    [["purchase",240],["refund-1",-80],["refund-2",-80],["refund-3",-80]]);
});

test("verification refreshes cancellation after credit even when the order token is known", async t => {
  const db = memoryFirestore({"users/alice":{sparkGems:10,earnedGems:10}});
  let state = 0;
  t.mock.method(globalThis,"fetch",async () => playResponse(state));
  assert.equal((await verifySample(db)).serverSparkGems,90);
  state = 1;
  for (const reply of [await verifySample(db),await verifySample(db)]) {
    assert.equal(reply.refunded,true);
    assert.equal(reply.serverSparkGems,10);
    assert.equal(reply.totalGemsForToken,0);
  }
});

test("a non-numeric Play state must never become a completed purchase", async t => {
  const db = memoryFirestore({"users/alice":{sparkGems:0}});
  t.mock.method(globalThis,"fetch", async () => playResponse(false));
  await assert.rejects(verifySample(db),{code:"failed-precondition"});
  const result = await workerMod.handleReconcilePlayPurchases(playEnv,db,async()=>"test","alice",{
    purchases:[{productId:"pack_gems_starter",purchaseToken:"sample"}]});
  assert.equal(result.failedCount,1);
  assert.equal(result.serverSparkGems,0);
  assert.ok(![...db.docs.keys()].some(k=>k.startsWith("play_purchase_tokens/")));
});

test("recovery names the pending token and never confuses it with a second sale of the same SKU", async t => {
  const db = memoryFirestore({"users/alice":{}});
  t.mock.method(globalThis,"fetch",async url => playResponse(url.endsWith("/waiting")?2:0));
  const result = await workerMod.handleReconcilePlayPurchases(playEnv,db,async()=>"test","alice",{
    purchases:["waiting","paid"].map(purchaseToken=>({productId:"pack_gems_starter",purchaseToken}))});
  assert.deepEqual(result.pendingTokenHashes,[await catalog.sha256Hex("waiting")]);
  assert.deepEqual(result.pendingProductIds,["pack_gems_starter"]);
  assert.equal(result.newlyCreditedCount,1);
  assert.equal(result.serverSparkGems,80);
});

test("refund cancels delayed delivery and a conflicting quantity cannot change original credit", async t => {
  const db = memoryFirestore({"users/alice":{}});
  let quantity=2, state=0;
  t.mock.method(globalThis,"fetch",async url => url.endsWith(":consume")
    ? new Response(null,{status:503}) : playResponse(state,{quantity,consumptionState:0}));
  const first = await verifySample(db);
  const path = "play_delivery_jobs/"+first.tokenHash;
  assert.ok(db.docs.has(path));
  quantity=1;
  await assert.rejects(verifySample(db),{code:"failed-precondition"});
  assert.equal(db.docs.get("users/alice").sparkGems,160);
  state=1;
  assert.equal((await verifySample(db)).refunded,true);
  assert.equal(db.docs.has(path),false);
  assert.equal(db.docs.get("users/alice").sparkGems,0);
});

test("void notifications refresh Play quantities before acknowledgement and cannot charge twice", async t => {
  const db = memoryFirestore({"users/alice":{}});
  let remaining = 3, refundType = 2, acks = 0;
  t.mock.method(globalThis,"fetch",async url => {
    if (url.endsWith(":pull")) return Response.json({receivedMessages:[{
      ackId:"notice", message:{data:btoa(JSON.stringify({packageName:playEnv.PLAY_PACKAGE_NAME,
        voidedPurchaseNotification:{productType:2,refundType,purchaseToken:"sample"}}))}
    }]});
    if (url.endsWith(":acknowledge")) {
      acks++;
      assert.equal(db.docs.get("users/alice").purchasedGems,remaining*80);
      return Response.json({});
    }
    return playResponse(0,{quantity:3,refundableQuantity:remaining});
  });
  await verifySample(db);
  const pull = () => notices.pullPlayOrders(db,"projects/demo/subscriptions/play",
    playEnv.PLAY_PACKAGE_NAME,"test","test",(uid,id,token)=>verifySample(db,token,uid,id));
  await pull();
  assert.equal(acks,0);
  for (remaining of [2,2,1]) await pull();
  refundType=1;
  await pull();
  assert.equal(acks,3);
  remaining=0;
  await pull();
  await pull();
  assert.equal(acks,5);
  assert.equal(db.docs.get("users/alice").sparkGems,0);
});

async function completedRivalRound(t, transfer = "none") {
  let now = 900000;
  t.mock.method(Date,"now",()=>now);
  const room = privateRoom(true);
  const {connect,call,db,invite} = room;
  await connect();
  const {id} = await invite();
  await call(bob,"join",{id});
  for (const uid of [alice,bob]) await call(uid,"ready",{id,rewardVersion:1});
  now += 7000;
  const answers = (await call(alice)).questions.map(q=>q.question.split(" + ").map(Number).reduce((a,b)=>a+b));
  for (const uid of [alice,bob]) await call(uid,"answer",{id,index:0,answers});
  if (transfer === "during") db.docs.set("device_sessions/"+bob,{generation:"new",generationStartedMillis:now});
  now += 61000;
  if (transfer === "after") db.docs.set("device_sessions/"+bob,{generation:"new",generationStartedMillis:now});
  return {...room,id,answers};
}

test("an indexed retry after the rematch invite returns the invite and prior score without joining",async t=>{
  const {call,id,answers,db} = await completedRivalRound(t);
  const recap = await call(alice);
  const next = await call(alice,"invite",{id,code:recap.opponent,linkId:recap.friends[0].linkId,mode:"+",level:"Easy"});
  const late = await call(bob,"answer",{id,liveId:id,index:0,answers});
  assert.equal(late.phase,"invited");
  assert.equal(late.id,next.id);
  assert.equal(late.previousResult.id,id);
  assert.equal(late.previousResult.score,8);
  assert.equal(late.previousResult.reason,"earned");
  assert.equal((await call(bob)).previousResult.id,id);
  assert.equal((await call(alice)).phase,"waiting");
  assert.equal(db.docs.get("users/"+bob).xp,30);
  await assert.rejects(call(bob,"answer",{id:"foreign",index:0,answers}));
});

for(const via of ["scheduler","poll"]) for(const timing of ["during","after"]) {
  test("Rivals "+via+" checks transfer "+timing+" a finished round when neither phone polled",async t=>{
    const {call,db,ids} = await completedRivalRound(t,timing);
    if (via==="scheduler") await settleDueDuels(db,ids,true);
    const result=await call(alice);
    assert.equal(result.transferred,timing==="during");
    assert.equal(result.reason,timing==="during"?"left":"earned");
    for(const uid of [alice,bob]) assert.equal(db.docs.get("users/"+uid).xp,timing==="during"?undefined:30);
  });
}

test("League posts rollover practice without another visit, in acceptance order, exactly once",async t=>{
  const {db,add,tick}=cupFixture(t);
  const a=await add("a"),b=await add("b");
  const member=uid=>db.docs.get("users/"+uid+"/potato_league/member");
  const old=member("a").group;
  tick(a.ends-Date.now()+30000);
  for(const [uid,board] of [["b",b],["a",a]]) {
    tick(1000);
    const event={createdAtMillis:Date.now(),sourceType:"TRAINING_BONUS",direction:"EARN",
      metadata:{solvedCount:10,leagueTicket:board.ticket}};
    const gain=await db.runTransaction(tx=>cups.creditPractice(tx,uid,{},[event],options));
    assert.equal(gain.points,20);
  }
  tick(100000);
  db.failBeforeCommit=true;
  await assert.rejects(cups.settleGroup(db,old,Date.now(),options),/interrupted/);
  assert.equal(member("a").pending,20);
  await cups.sweepGroups(db,options);
  await cups.settleGroup(db,old,Date.now(),options);
  assert.ok(member("a").group);
  assert.equal(member("a").group,member("b").group);
  const group=db.docs.get("potato_groups/"+member("b").group);
  assert.equal(group.week,a.week+1);
  assert.deepEqual(group.rows.map(r=>[r.uid,r.xp]),[["b",20],["a",20]]);
  tick(7*86400000);
  await cups.sweepGroups(db,options);
  assert.equal(member("b").history[0].rank,1);
  assert.equal(member("a").history[0].rank,2);
});

test("League sprint across UTC midnight keeps the issuance day budget",async t=>{
  const {db,add,read,tick}=cupFixture(t);
  const a=await add("a");
  tick(Date.parse("2026-12-16T23:59:30Z")-Date.now());
  await db.runTransaction(tx=>cups.creditSprint(tx,"a",a.week,a.ticket,990,30,options));
  const {weekKey,challengeId}=await league.issueSprint(db,"a",{...ranked,leagueVersion:3},options);
  const answers=db.docs.get("users/a/leaderboard_challenges/active").questions.slice(0,10)
    .map(({qid,expectedAnswer},i)=>({qid,answer:expectedAnswer,answeredAtOffsetMs:1000*(i+1)}));
  tick(60000);
  const submit=()=>league.submitSprint(db,"a",{weekKey,challengeId,answers},options);
  assert.equal((await submit()).points,10);
  assert.equal((await submit()).weeklyXp,1000);
  assert.equal((await read("a")).sprintToday,0);
  assert.equal((await db.runTransaction(tx=>cups.creditSprint(tx,"a",a.week,a.ticket,1000,40,options))).points,1000);
});

test("League cannot score with another installation's ticket before refreshing membership",async t=>{
  const {db,add,read,tick}=cupFixture(t);
  await add("a");
  const session=db.docs.get("device_sessions/a");
  session.deviceHash="first";
  const {ticket}=await read("a");
  tick(3000);
  session.deviceHash="second";
  session.authTime=Math.floor(Date.now()/1000);
  tick(1000);
  const event={createdAtMillis:Date.now(),sourceType:"TRAINING_BONUS",direction:"EARN",
    metadata:{solvedCount:10,leagueTicket:ticket}};
  const score=()=>db.runTransaction(tx=>cups.creditPractice(tx,"a",{},[event],options));
  assert.equal(await score(),null);
  await assert.rejects(league.issueSprint(db,"a",{...ranked,leagueVersion:3},options));
  event.metadata.leagueTicket=(await read("a")).ticket;
  assert.equal((await score()).points,20);
});

test("League displays only possible tier changes",()=>{
  const people=Array.from({length:10},(_,i)=>({uid:String(i),xp:100-i}));
  const projection=tier=>cups.outcome({tier,demotion:true},people[9],people);
  assert.equal(projection(0).drop,0);
  assert.equal(projection(6).promote,0);
  assert.equal(projection(1).drop,1);
  assert.equal(projection(1).promote,3);
});

test("League sprint pace still breaks XP ties once both players reach the daily XP cap",async t=>{
  const {db,add,read}=cupFixture(t);
  const a=await add("a"),b=await add("b");
  for(const [uid,board] of [["a",a],["b",b]])
    await db.runTransaction(tx=>cups.creditSprint(tx,uid,board.week,board.ticket,1000,30,options));
  const result=await db.runTransaction(tx=>cups.creditSprint(tx,"b",b.week,b.ticket,115,40,options));
  assert.equal(result.points,0);
  assert.equal(result.bestQpm,40);
  assert.equal((await read("b")).rank,1);
  assert.equal((await read("a")).rank,2);
});

test("Batch reads require explicit existence and never commit from a partial response",async t=>{
  const calls=[];
  t.mock.method(globalThis,"fetch",async url=>{
    const method=String(url).split(":").at(-1);
    calls.push(method);
    if(method==="beginTransaction") return Response.json({transaction:"tx"});
    if(method==="batchGet") return Response.json([{missing:"projects/p/databases/d/documents/users/one"}]);
    return Response.json({});
  });
  const db=new firestoreMod.FirestoreRestClient("p","d",async()=>"token");
  await assert.rejects(db.runTransaction(async tx=>{
    const [,second]=await tx.getAll("users/one","users/two");
    if(!second.exists) tx.set("users/two",{xp:0});
  }),{code:"unavailable"});
  assert.deepEqual(calls,["beginTransaction","batchGet","rollback"]);
});

test("Batch reads deduplicate before chunking and restore caller order",async t=>{
  const batches=[];
  t.mock.method(globalThis,"fetch",async (_,init)=>{
    const paths=JSON.parse(init.body).documents;
    batches.push(paths.length);
    return Response.json([...new Set(paths)].reverse().map(missing=>({missing})));
  });
  const db=new firestoreMod.FirestoreRestClient("p","d",async()=>"token");
  const paths=Array.from({length:201},(_,i)=>"users/"+(i%100));
  assert.deepEqual((await db.batchGet(paths)).map(s=>s.path),paths);
  assert.deepEqual(batches,[100]);
  assert.equal(db.usage.lookups,100);
});

test("A missing Firestore transaction identifier never degrades into an unguarded write",async t=>{
  let entered=false;
  t.mock.method(globalThis,"fetch",async()=>Response.json({}));
  const db=new firestoreMod.FirestoreRestClient("p","d",async()=>"token");
  await assert.rejects(db.runTransaction(async tx=>{
    entered=true;
    tx.set("users/a",{xp:1});
  }),{code:"unavailable"});
  assert.equal(entered,false);
});

test("Firestore collection discovery follows page tokens for account cleanup",async t=>{
  const tokens=[];
  t.mock.method(globalThis,"fetch",async (_,init)=>{
    const token=JSON.parse(init.body).pageToken;
    tokens.push(token);
    return Response.json(token ? {collectionIds:["sessions"]} : {collectionIds:["quests"],nextPageToken:"two"});
  });
  const db=new firestoreMod.FirestoreRestClient("p","d",async()=>"token");
  assert.deepEqual(await db.listCollectionIds("users/a"),["quests","sessions"]);
  assert.deepEqual(tokens,[undefined,"two"]);
});

test("Account cleanup makes progress even when many additional collections exist",async t=>{
  const job="account_deletion_jobs/a";
  const db=memoryFirestore({[job]:{nextAttemptMillis:0},"users/a":{deletingAccount:true}});
  for(let i=0;i<18;i++) db.docs.set("users/a/extra"+i+"/x",{});
  db.listCollectionIds=async path=>[...new Set([...db.docs.keys()].filter(k=>k.startsWith(path+"/")).map(k=>k.split("/")[2]))];
  const auth=t.mock.method(globalThis,"fetch",async()=>Response.json({}));
  for(let i=0;i<10&&!db.docs.get(job).purgeAfterMillis;i++)
    await workerMod.advanceAccountDeletion({FIREBASE_PROJECT_ID:"demo"},db,async()=>"token","a");
  assert.ok(db.docs.get(job).purgeAfterMillis);
  assert.equal(auth.mock.callCount(),1);
  assert.ok(![...db.docs.keys()].some(k=>k.startsWith("users/a/")));
});

test("One failed group does not block other due groups or pool cleanup",async()=>{
  const db=memoryFirestore({"potato_pools/expired":{expires:1}});
  for(let i=0;i<7;i++) db.docs.set("potato_groups/g"+i,{due:1,week:1,rows:[]});
  const transaction=db.runTransaction.bind(db);
  let attempts=0;
  db.runTransaction=async fn=>{
    if(++attempts===1) throw Error("interrupted commit");
    return transaction(fn);
  };
  await assert.rejects(cups.sweepGroups(db,options));
  assert.equal(attempts,6);
  assert.deepEqual([...db.docs.keys()],["potato_groups/g0","potato_groups/g6"]);
  await cups.sweepGroups(db,options);
  assert.equal(db.docs.size,0);
});

test("Maintenance separates deletion and duel scans and returns idle slots to Play",async t=>{
  const db=memoryFirestore({});
  const query=t.mock.method(db,"queryCollection");
  const env={RIVALS_ACCESS:"private",RIVALS_ROSTER:JSON.stringify({player_one:"123456",player_two:"234567"})};
  const run=async minute=>{
    query.mock.resetCalls();
    await workerMod.runMaintenanceSlot(env,db,async()=>"token",new Date(Date.UTC(2026,11,21,1,minute)));
    return query.mock.calls.map(c=>c.arguments[0]);
  };
  assert.deepEqual(await run(4),["account_deletion_jobs","play_delivery_jobs"]);
  assert.deepEqual(await run(9),["rivals_matches","play_delivery_jobs"]);
  db.docs.set("account_deletion_jobs/u",{nextAttemptMillis:1,purgeAfterMillis:1});
  db.docs.set("users/u",{deletingAccount:true});
  assert.deepEqual(await run(14),["account_deletion_jobs"]);
  assert.ok(!db.docs.has("users/u"));
});

test("A truncated commit response is ambiguous and does not retry the transaction",async t=>{
  let attempts=0;
  t.mock.method(globalThis,"fetch",async url=>Response.json(String(url).endsWith(":beginTransaction")?{transaction:"tx"}:{}));
  const db=new firestoreMod.FirestoreRestClient("p","d",async()=>"token");
  await assert.rejects(db.runTransaction(async tx=>{
    attempts++;
    tx.set("users/a",{xp:1});
  }),{code:"unavailable"});
  assert.equal(attempts,1);
});

test("Repeated collection page tokens stop cleanup safely",async t=>{
  t.mock.method(globalThis,"fetch",async()=>Response.json({collectionIds:["quests"],nextPageToken:"same"}));
  const db=new firestoreMod.FirestoreRestClient("p","d",async()=>"token");
  await assert.rejects(db.listCollectionIds("users/a"),{code:"unavailable"});
  assert.equal(db.usage.requests,2);
});

test("Auth deletion failures omit provider diagnostics and preserve the recovery job",async t=>{
  const db=memoryFirestore({"users/u":{deletingAccount:true},"account_deletion_jobs/u":{nextAttemptMillis:0}});
  t.mock.method(globalThis,"fetch",async()=>Response.json({error:{message:"synthetic-private-marker"}},{status:503}));
  await assert.rejects(workerMod.advanceAccountDeletion({FIREBASE_PROJECT_ID:"demo"},db,async()=>"token","u"),
    error=>error.code==="internal" && !error.message.includes("synthetic-private-marker"));
  assert.ok(!db.docs.get("account_deletion_jobs/u").purgeAfterMillis);
});

test("Auth deletion requires structured confirmation before final cleanup",async t=>{
  const db=memoryFirestore({"users/u":{deletingAccount:true},"account_deletion_jobs/u":{nextAttemptMillis:0}});
  t.mock.method(globalThis,"fetch",async()=>Response.json({error:{message:"UNAVAILABLE",details:"USER_NOT_FOUND"}},{status:503}));
  await assert.rejects(workerMod.advanceAccountDeletion({FIREBASE_PROJECT_ID:"demo"},db,async()=>"token","u"));
  assert.ok(!db.docs.get("account_deletion_jobs/u").purgeAfterMillis);
});

test("Deletion status applies its byte limit even without a declared length",async()=>{
  const req=new Request("https://example.com/deletionStatus",{method:"POST",body:JSON.stringify({receipt:"x".repeat(1024)})});
  const response=await workerMod.default.fetch(req,{});
  assert.equal(response.status,413);
});


test("monitoring keeps 503, throttled and slow requests without exposing user data", async t => {
  const events = [];
  for (const level of ["info", "warn", "error"]) t.mock.method(console, level, event => events.push({level,event}));
  let now = 1000;
  t.mock.method(Date, "now", () => now);
  t.mock.method(Math, "random", () => 0.9);
  const unavailable = new Response("SECRET", { status: 503, headers: { "x-data": "SECRET" } });
  assert.equal(await workerMod.observeRequest("SECRET", async () => unavailable), unavailable);
  assert.equal(await unavailable.text(), "SECRET");
  await workerMod.observeRequest("rivals", async () => new Response(null, {status:429}));
  await workerMod.observeRequest("syncCloudWallet", async () => { now += 2000; return new Response(); });
  await workerMod.observeRequest("health", async () => new Response());
  assert.deepEqual(events.map(({level,event:e}) => [level,e.route,e.status,e.durationMs,e.sampleRate]), [
    ["error","unknown",503,0,1], ["warn","rivals",429,0,1], ["warn","syncCloudWallet",200,2000,1]
  ]);
  assert.ok(!JSON.stringify(events).includes("SECRET"));
});

test("fetch path sampling preserves client errors and hides arbitrary request fields", async t => {
  const events = [];
  t.mock.method(console, "info", e => events.push(e));
  t.mock.method(Math, "random", () => 0);
  const res = await workerMod.default.fetch(new Request("https://example.com/SECRET?uid=SECRET", {
    method:"POST", headers:{ Authorization:"Bearer SECRET" }, body:"SECRET"
  }), {});
  assert.equal(res.status,404);
  assert.equal(events.length,1);
  assert.equal(events[0].route,"unknown");
  assert.equal(events[0].sampleRate,0.01);
  assert.ok(!JSON.stringify(events).includes("SECRET"));
});

test("background monitoring follows completion and preserves rejected work", async t => {
  const events = [];
  for (const level of ["info","warn","error"]) t.mock.method(console,level,e => events.push(e));
  let finish;
  const work = workerMod.observeJob("refund_retries",new Promise(resolve => { finish = resolve; }));
  assert.equal(events.length,0);
  finish("SECRET");
  await work;
  const error = new Error("SECRET");
  await assert.rejects(workerMod.observeJob("play_delivery",Promise.reject(error)), e => e === error);
  await assert.rejects(workerMod.default.scheduled({cron:"* * * * *",scheduledTime:0},
    {GOOGLE_SERVICE_ACCOUNT_JSON:"SECRET"},{}));
  assert.deepEqual(events.map(e=>[e.job,e.outcome]), [
    ["refund_retries","completed"],["play_delivery","failed"],["dispatch","failed"]
  ]);
  assert.ok(!JSON.stringify(events).includes("SECRET"));
});

test("a broken logger cannot change request or job results", async t => {
  t.mock.method(console,"error",()=>{ throw Error("logger unavailable"); });
  const error = new Error("original");
  await assert.rejects(workerMod.observeRequest("rivals",async()=>{throw error;}), e=>e===error);
  await assert.rejects(workerMod.observeJob("archive",Promise.reject(error)), e=>e===error);
  const response = new Response(null,{status:500});
  assert.equal(await workerMod.observeRequest("rivals",async()=>response),response);
});

function captureCommerce(t) {
  const events = [];
  for (const level of ["warn","error","info"]) t.mock.method(console,level,e=>{
    if (e?.event === "potato_commerce_v1") events.push(e);
  });
  return events;
}

function ageJobs(db, hours) {
  const query = db.queryCollection.bind(db);
  db.queryCollection = async (...args) => (await query(...args)).map(row => ({
    ...row, createTime: new Date(Date.now() - hours * 3600000).toISOString()
  }));
}

test("commerce detects missing credit without counting a replay as a new grant", async t => {
  const log = captureCommerce(t);
  const db = memoryFirestore({"users/alice":{}});
  t.mock.method(globalThis,"fetch",async()=>playResponse(0));
  const order = await verifySample(db,"SECRET");
  await verifySample(db,"SECRET");
  assert.deepEqual(log.map(e=>e.outcome),["granted"]);
  db.docs.get("play_purchase_tokens/"+order.tokenHash).gemsAdded = 0;
  await verifySample(db,"SECRET");
  assert.deepEqual(log.map(e=>e.outcome),["granted","grant_missing"]);
  assert.equal(db.docs.get("users/alice").purchasedGems,80);
  assert.ok(!JSON.stringify(log).includes(order.tokenHash));
  assert.doesNotMatch(JSON.stringify(log),/alice|SECRET|pack_gems|80/);
});

test("commerce flags old pending payments only while still pending", async t => {
  const log = captureCommerce(t);
  const db = memoryFirestore({"play_pending_jobs/key":{userId:"alice",nextAttemptMillis:0},
    "users/alice/pending_purchases/key": {purchaseToken:"SECRET",productId:"sku"}});
  await notices.pollPending(db,async()=>({pending:true}));
  ageJobs(db,25);
  await notices.pollPending(db,async()=>({pending:false}));
  assert.equal(log.length,0);
  await notices.pollPending(db,async()=>({pending:true}));
  assert.deepEqual(log.map(e=>[e.operation,e.outcome]),[["pending","delayed"]]);
});

test("commerce distinguishes an old reward hold from pure refund debt", async t => {
  const log = captureCommerce(t);
  const debt = rewardFixture({heldGems:10,refundDebtGems:10,spentGems:10});
  await debt.sync();
  assert.equal(log.some(e=>e.operation==="reward"),false);
  const {db,sync,gift} = rewardFixture({heldCoins:10,heldReason:"SECRET"});
  db.docs.set("users/alice/currency_events/highfive_1",{
    ...gift, userId:"alice",syncStatus:"HELD",heldReason:"SECRET",serverCoinsDelta:0,serverGemsDelta:0
  });
  ageJobs(db,25);
  const result = await sync();
  assert.equal(result.heldCoins,10);
  assert.ok(!("diagnostics" in result));
  assert.ok(log.some(e=>e.operation==="reward" && e.outcome==="stale"));
  assert.doesNotMatch(JSON.stringify(log),/alice|SECRET|highfive/);
});

test("commerce detects stale checkout notification heartbeat without exposing subscription",async t=>{
  const log = captureCommerce(t);
  const env = {...playEnv, ...checkoutSecret, PLAY_RTDN_SUBSCRIPTION:"SECRET"};
  const db = memoryFirestore({"users/alice":{}});
  const run = ()=>workerMod.handleReconcilePlayPurchases(env,db,async()=>"test","alice",{purchases:[],recoveryProtocol:2},checkoutIdentity);
  assert.equal((await run()).checkoutReady,false);
  db.docs.set("billing_jobs/play_notifications",{subscription:"SECRET",checkedMillis:Date.now()});
  assert.equal((await run()).checkoutReady,true);
  assert.deepEqual(log.map(e=>[e.operation,e.outcome]),[["checkout","stale"]]);
  assert.doesNotMatch(JSON.stringify(log),/SECRET/);
});

test("commerce logger failure cannot interrupt a credit",async t=>{
  t.mock.method(console,"info",()=>{throw Error("logger unavailable")});
  t.mock.method(globalThis,"fetch",async()=>playResponse(0));
  const db = memoryFirestore({"users/alice":{}});
  await verifySample(db);
  await verifySample(db);
  assert.equal(db.docs.get("users/alice").purchasedGems,80);
});

test("League reports are group scoped, private and compatible with moderator decisions",async t=>{
  const {add,read,db}=cupFixture(t);
  await add("caller","Pilot");
  await add("subject","Custom");
  const me=await read("caller");
  const key=me.entries.find(e=>e.name==="Custom").key;
  const send=(action,name=key,ticket=me.ticket)=>cups.leagueBoard(db,"caller",{action,name,ticket},options);
  await assert.rejects(send("report","subject"));
  await assert.rejects(send("block",key,"expired"));
  await assert.rejects(send("report",me.entries.find(e=>e.mine).key));
  const result=await send("report");
  const path="users/subject/player_safety/state";
  const state=db.docs.get(path);
  assert.equal(state.league.label,"Custom");
  assert.equal(state.pending,true);
  assert.equal(JSON.stringify(state).includes("caller"),false);
  assert.equal(result.entries.find(e=>e.key===key).blocked,true);
  assert.equal(JSON.stringify(result).includes("Custom"),false);
  assert.equal(JSON.stringify(result).includes(state.ref),false);
  assert.equal(JSON.stringify(await read("subject")).includes("Pilot"),false);
  assert.equal((await send("unblock")).entries.find(e=>e.key===key).name,"Custom");
  db.docs.set(path,{...state,hideNames:true,pending:false});
  assert.equal((await read("caller")).entries.find(e=>e.key===key).name,"Player");
});
test("Rivals reports require a current link, save only the public name, and block",async()=>{
  const {db,call}=privateRoom();
  db.docs.set("users/"+alice,{displayName:"Mira Shah"});
  const request=await call(alice,"add",{code:"654321"});
  const ok=await call(bob,"accept",{code:"123456",linkId:request.friends[0].linkId});
  const linkId=ok.friends[0].linkId;
  await assert.rejects(call(bob,"report",{code:"123456",linkId:"stale"}));
  const path="users/"+alice+"/player_safety/state";
  db.docs.set(path,{hideNames:true});
  assert.equal((await call(bob)).friends[0].name,"Player");
  db.docs.delete(path);
  const result=await call(bob,"report",{code:"123456",linkId});
  assert.equal(result.friends[0].status,"blocked");
  assert.equal(db.docs.get(path).rivals.label,"Mira");
  assert.equal(db.docs.get(path).pending,true);
  assert.equal(JSON.stringify(result).includes("Mira"),false);
});

test("Incoming reports block requests without recording a private profile",async()=>{
  const {db,call}=privateRoom();
  db.docs.set("users/"+alice,{displayName:"Private Person"});
  const req=await call(alice,"add",{code:"654321"});
  const reply=await call(bob,"report",{code:"123456",linkId:req.friends[0].linkId});
  assert.equal(reply.friends[0].status,"blocked");
  assert.equal(db.docs.get("users/"+alice+"/player_safety/state").rivals.label,"Friend request");
});

function promoFixture(overrides = {}, profile = {}) {
  const offer = { enabled: true, startsAt: 0, expiresAt: Date.now() + 60000,
    coins: 250, gems: 5, claimedCount: 0, maxClaims: 1, ...overrides };
  const db = memoryFirestore({ "users/alice": { syncVersion: 2, ...profile },
    "users/bob": { syncVersion: 1 }, "redeem_codes/HELLO": offer });
  const redeem = (code = "HELLO", uid = "alice", emailVerified = true) =>
    workerMod.handleRedeemCode(db, { uid, emailVerified }, { code, uid: "bob", coins: 999999, itemId: "mascot_akari" });
  return { db, redeem, offer };
}

test("public codes require authentication, verification, a synced save and a live account", async () => {
  const response = await workerMod.default.fetch(new Request("https://example.com/redeemCode", {
    method: "POST", body: JSON.stringify({ data: { code: "HELLO" } }),
  }), { FIREBASE_PROJECT_ID: "demo" });
  assert.equal(response.status, 401);
  const { db, redeem } = promoFixture();
  await assert.rejects(redeem("HELLO", "alice", false), { code: "permission-denied" });
  await assert.rejects(redeem("HELLO", "missing"), { code: "failed-precondition" });
  db.docs.get("users/alice").deletingAccount = true;
  await assert.rejects(redeem(), { code: "failed-precondition" });
  assert.equal(db.docs.get("redeem_codes/HELLO").claimedCount, 0);
});

test("public promo uses server amounts, settles debt, preserves holds and survives retries and sync", async () => {
  const { db, redeem } = promoFixture({}, { purchasedCoins: 10, spentCoins: 120, heldCoins: 17,
    refundDebtCoins: 10, heldReason: "review", earnedGems: 8, spentGems: 2 });
  assert.deepEqual(await redeem(" hello "), { status: "granted", coins: 250, gems: 5, itemId: "" });
  assert.equal((await redeem()).status, "claimed");
  assert.equal((await redeem("HELLO", "bob")).status, "invalid");
  db.docs.delete("redeem_codes/HELLO");
  assert.equal((await redeem()).status, "claimed");
  const wallet = await workerMod.handleSyncCloudWallet(db, "alice", { events: [] });
  assert.equal(wallet.sparkCoins, 240);
  assert.equal(wallet.sparkGems, 11);
  assert.equal(wallet.heldCoins, 7);
  assert.equal(db.docs.get("users/bob").earnedCoins, undefined);
  assert.equal([...db.docs.values()].filter(d => d.sourceType === "PUBLIC_PROMO").length, 1);
});

test("Rio stays private even if configured as a public code", async () => {
  const { db, redeem, offer } = promoFixture();
  db.docs.set("redeem_codes/GETALLMASCOTS", offer);
  assert.equal((await redeem("GETALLMASCOTS")).status, "invalid");
  db.docs.set("redeem_codes/GETLIMITED6", offer);
  assert.equal((await redeem("GETLIMITED6")).status, "invalid");
});

test("developer codes stay invalid even if accidentally configured, and guesses are limited", async () => {
  const { db, redeem, offer } = promoFixture();
  for (const code of ["FRENCHFRIES", "GETFREYA", "GETLIMITED2", "GETLIMITED3", "GETLIMITED4", "GETLIMITED5"]) {
    db.docs.set("redeem_codes/" + code, offer);
    assert.equal((await redeem(code)).status, "invalid");
  }
  await assert.rejects(redeem(), { code: "resource-exhausted" });
  assert.deepEqual(db.docs.get("users/alice"), { syncVersion: 2 });
  assert.equal([...db.docs.keys()].some(k => k.includes("currency_events")), false);
});

test("campaigns fail closed on invalid windows, limits, rewards and codes", async () => {
  for (const patch of [{ enabled: false }, { enabled: "true" }, { startsAt: Date.now() + 60000 },
    { expiresAt: Date.now() }, { expiresAt: undefined }, { claimedCount: 1 }, { maxClaims: -1 },
    { coins: "10" }, { coins: 1.2 }, { gems: -1 }, { coins: 0, gems: 0 }, { itemId: "mascot_akari" }]) {
    assert.equal((await promoFixture(patch).redeem()).status, "invalid");
  }
  for (const code of [null, {}, "../HELLO", "A".repeat(25), "HEL LO"]) {
    assert.equal((await promoFixture().redeem(code)).status, "invalid");
  }
});

test("item gifts invalidate staged inventory and do not waste a slot on an owned item", async () => {
  const { db, redeem } = promoFixture({ coins: 0, gems: 0, itemId: "hat_beanie" },
    { backupSnapshotId: "save", unlockedRewardIds: ["hat_beanie"] });
  assert.equal((await redeem()).status, "owned");
  db.docs.get("users/alice").unlockedRewardIds = ["hat_visor"];
  assert.equal((await redeem()).status, "granted");
  const user = db.docs.get("users/alice");
  assert.deepEqual(user.unlockedRewardIds, ["hat_visor", "hat_beanie"]);
  assert.equal(user.syncVersion, 3);
  assert.equal(user.backupSnapshotVersion, 3);
  assert.equal(db.docs.get("redeem_codes/HELLO").claimedCount, 1);
});

test("device wallet uploads cannot mint a promo or reserve its event ID", async () => {
  const { db } = promoFixture();
  for (const [eventId, sourceType] of [["fake", "PUBLIC_PROMO"], ["promo_fake", "SESSION"]]) {
    await assert.rejects(workerMod.handleSyncCloudWallet(db, "alice", { backupVersion: 2, events: [
      { eventId, sourceType, direction: "EARN", coinsDelta: 50, epochDay: 20000, createdAtMillis: Date.now() },
    ] }), { code: "invalid-argument" });
  }
});

test("a rejected wallet update never takes the last campaign slot", async () => {
  for (const profile of [{ pendingSpendConflict: true }, { earnedCoins: 99_999_900 },
    { earnedGems: 10_000_000 }, { unlockedRewardIds: Array(300).fill("full") }]) {
    const { db, redeem } = promoFixture({ itemId: "mascot_mochi" }, profile);
    await assert.rejects(redeem(), { code: "failed-precondition" });
    assert.equal(db.docs.get("redeem_codes/HELLO").claimedCount, 0);
    assert.equal((await redeem("HELLO", "bob")).status, "granted");
  }
});

function giftsFixture(profile = {}) {
  const offer = { enabled: true, title: "Welcome", message: "Enjoy!", startsAt: 0,
    expiresAt: Date.now() + 60000, delivery: "claim", audience: "all", coins: 20, gems: 2 };
  const db = memoryFirestore({ "users/alice": { syncVersion: 3, ...profile }, "users/bob": { syncVersion: 1 } });
  const put = (id, fields = {}) => db.docs.set("global_gifts/" + id, { ...offer, ...fields });
  const inbox = (data = {}, uid = "alice", verified = true) =>
    workerMod.handleGiftInbox(db, { uid, emailVerified: verified }, data, "alice");
  return { db, put, inbox };
}

test("inbox credits a batch of automatic gifts once and preserves the original payout on edits", async () => {
  const { db, put, inbox } = giftsFixture({ backupSnapshotId: "save", earnedCoins: 10, spentCoins: 5 });
  put("a", { delivery: "auto", itemId: "hat_beanie" });
  put("b", { delivery: "auto", itemId: "mascot_mochi" });
  put("c");
  const first = await inbox();
  assert.deepEqual(first.gifts.map(g => g.status), ["claimed", "claimed", "ready"]);
  const account = db.docs.get("users/alice");
  assert.deepEqual(account.unlockedRewardIds, ["hat_beanie", "mascot_mochi"]);
  assert.equal(account.backupSnapshotVersion, 4);
  assert.equal(account.syncVersion, 4);
  assert.equal(account.sparkCoins, 145);
  assert.equal(account.sparkGems, 4);
  put("b", { delivery: "auto", gems: 999 });
  assert.equal((await inbox()).gifts.find(g => g.id === "b").gems, 2);
  assert.equal(db.docs.get("users/alice").sparkGems, 4);
  assert.equal([...db.docs.values()].filter(d => d.sourceType === "INBOX_GIFT").length, 2);
  const wallet = await workerMod.handleSyncCloudWallet(db, "alice", { events: [] });
  assert.equal(wallet.sparkCoins, 145);
});

test("manual gift rechecks changes, expiry, target, quantities and last slot on each request", async () => {
  const { db, put, inbox } = giftsFixture();
  put("one");
  const card = (await inbox()).gifts[0];
  assert.equal(db.docs.get("users/alice").earnedCoins, undefined);
  const request = { claimId: "one", revision: card.revision, uid: "bob", coins: 99999 };
  put("one", { enabled: false });
  assert.equal((await inbox(request)).result, "unavailable");
  put("one", { expiresAt: Date.now() });
  assert.equal((await inbox(request)).result, "unavailable");
  put("one", { coins: 30, maxClaims: 1, claimedCount: 0 });
  const edited = await inbox(request);
  assert.equal(edited.result, "changed");
  request.revision = edited.gifts[0].revision;
  assert.equal((await inbox(request)).result, "granted");
  assert.equal((await inbox(request)).result, "claimed");
  assert.equal((await inbox(request, "bob")).result, "unavailable");
  assert.equal(db.docs.get("users/alice").earnedCoins, 30);
  assert.equal(db.docs.get("users/bob").earnedCoins, undefined);
  assert.equal(db.docs.get("global_gifts/one").claimedCount, 1);
});

test("inbox rejects guests, unverified accounts, deleted saves, forged events and bad configurations", async () => {
  const response = await workerMod.default.fetch(new Request("https://example.com/giftInbox", {
    method: "POST", body: JSON.stringify({ data: {} }),
  }), { FIREBASE_PROJECT_ID: "demo" });
  assert.equal(response.status, 401);
  const { db, put, inbox } = giftsFixture();
  await assert.rejects(inbox({}, "alice", false), { code: "permission-denied" });
  await assert.rejects(inbox({ claimId: "../bad" }), { code: "invalid-argument" });
  for (const [i, patch] of [{ startsAt: Date.now() + 60000 }, { coins: -5 }, { gems: "2" },
    { audience: "everyone" }, { delivery: "other" }, { maxClaims: 2 }, { itemId: "mascot_akari" },
    { enabled: false }, { audience: "selected", uids: ["bob"] }].entries()) put("bad" + i, patch);
  put("testers", { audience: "testers" });
  put("mine", { audience: "selected", uids: ["alice"] });
  const gifts = (await inbox()).gifts;
  assert.deepEqual(gifts.map(g => g.id), ["testers", "mine"]);
  assert.ok(gifts.every(g => !("uids" in g)));
  assert.deepEqual((await inbox({}, "bob")).gifts.map(g => g.id), ["bad8"]);
  for (const [eventId, sourceType] of [["fake", "INBOX_GIFT"], ["inbox_gift_one", "SESSION"]]) {
    await assert.rejects(workerMod.handleSyncCloudWallet(db, "alice", { backupVersion: 3, events: [
      { eventId, sourceType, direction: "EARN", coinsDelta: 1000, epochDay: 1, createdAtMillis: Date.now() },
    ] }), { code: "invalid-argument" });
  }
  db.docs.get("users/alice").deletingAccount = true;
  await assert.rejects(inbox(), { code: "failed-precondition" });
});

test("blocked and owned gifts do not consume a slot or prevent other gifts", async () => {
  const { db, put, inbox } = giftsFixture({ unlockedRewardIds: ["hat_beanie"], pendingSpendConflict: true });
  put("owned", { delivery: "auto", coins: 0, gems: 0, itemId: "hat_beanie", maxClaims: 1, claimedCount: 0 });
  put("coins", { delivery: "auto" });
  assert.ok((await inbox()).gifts.every(g => g.status === "blocked"));
  db.docs.get("users/alice").pendingSpendConflict = false;
  assert.deepEqual((await inbox()).gifts.map(g => g.status), ["owned", "claimed"]);
  assert.equal(db.docs.get("global_gifts/owned").claimedCount, 0);
});

const { developerCode } = await import(path.join(outDir, "developers.js"));
const luna = { enabled: true, testerOnly: true, redeemCode: "DEV-LUNA", coinMultiplier: 1.25,
  includedItems: ["hat_dev_luna"] };
test("Firebase tester overrides are authoritative and existing whitelist still grants legacy coins", async () => {
  const db = memoryFirestore({"users/alice": {syncVersion:1}});
  const coins = eventId => workerMod.handleSyncCloudWallet(db,"alice",{backupVersion:1,events:[{
    eventId, sourceType:"TESTER_COINS", direction:"EARN", coinsDelta:100, gemsDelta:0,
  }]},"alice");
  assert.equal((await coins("first")).sparkCoins,200);
  db.docs.set("dev_testers/alice",{enabled:false,allowTestCoins:true});
  assert.equal((await coins("blocked")).sparkCoins,200);
  db.docs.set("dev_testers/alice",{enabled:true,allowDevCharacters:true});
  assert.equal((await coins("disabled")).sparkCoins,200);
  db.docs.set("dev_testers/alice",{enabled:true,allowTestCoins:true});
  assert.equal((await coins("next")).sparkCoins,300);
});

test("configured kits require a grant and recheck the current tester, items and bonus", async () => {
  const db = memoryFirestore({"users/alice":{syncVersion:1},"dev_characters/mascot_dev_luna":luna});
  const grant = () => developerCode(db,"alice",{code:"DEV-LUNA"},"");
  const restore = () => developerCode(db,"alice",{action:"restore"},"");
  assert.equal((await grant()).status,"invalid");
  db.docs.set("dev_testers/alice",{enabled:true,allowDevCharacters:true});
  await workerMod.handleSyncCloudWallet(db,"alice",{events:[],backupVersion:1,testerRewardIds:["mascot_dev_luna"]});
  assert.deepEqual((await restore()).kits,[]);
  assert.equal((await grant()).status,"character");
  await grant();
  assert.deepEqual(db.docs.get("users/alice").devCharacterIds,["mascot_dev_luna"]);
  assert.deepEqual((await restore()).kits,[{id:"mascot_dev_luna",includedItems:["hat_dev_luna"],coinMultiplier:1.25}]);
  const now=Date.now(),epochDay=Math.floor(now/86400000);
  const session={timestampMillis:now,epochDay,mode:"SPEED_DRILL",difficulty:"EASY",
    durationSeconds:30,correctCount:10,wrongCount:0,maxCombo:10};
  db.docs.set("users/alice/sessions/s_"+now+"_SPEED_DRILL",session);
  const event={eventId:"luna_session",sourceType:"SESSION",sourceId:"SPEED_DRILL",direction:"EARN",
    coinsDelta:15,gemsDelta:0,epochDay,createdAtMillis:now,metadataJson:JSON.stringify({...session,
      sessionTimestamp:now,sessionMode:"SPEED_DRILL",elapsedSeconds:30,mascotId:"mascot_dev_luna",coinMultiplier:500})};
  const result=await workerMod.handleSyncCloudWallet(db,"alice",{events:[event],backupVersion:1});
  assert.equal(result.sparkCoins,115);
  assert.ok(!db.docs.get("users/alice").unlockedRewardIds?.includes("mascot_dev_luna"));
  db.docs.set("dev_characters/mascot_dev_luna",{...luna,enabled:false});
  assert.deepEqual((await restore()).kits,[]);
  db.docs.set("dev_characters/mascot_dev_luna",luna);
  db.docs.set("dev_testers/alice",{enabled:false});
  assert.deepEqual((await restore()).kits,[]);
});

test("developer namespaces, bad config and duplicate codes fail closed",async()=>{
  const db=memoryFirestore({"users/alice":{syncVersion:1}});
  const grant=()=>developerCode(db,"alice",{code:"DEV-LUNA"},"alice");
  for(const patch of [{testerOnly:false},{coinMultiplier:20},{includedItems:["hat_beanie"]}]) {
    db.docs.set("dev_characters/mascot_dev_luna",{...luna,...patch});
    assert.equal((await grant()).status,"invalid");
  }
  db.docs.set("dev_characters/mascot_dev_luna",luna);
  db.docs.set("dev_characters/mascot_dev_other",luna);
  assert.equal((await grant()).status,"invalid");
  for(const code of ["DEV-LUNA","TESTGEMS"]) {
    const fixture=promoFixture();
    fixture.db.docs.set("redeem_codes/"+code,fixture.offer);
    assert.equal((await fixture.redeem(code)).status,"invalid");
  }
});

test("test gems need separate permission and a retried request pays once",async()=>{
  const db=memoryFirestore({"users/alice":{syncVersion:1}});
  const data={code:"TESTGEMS",requestId:crypto.randomUUID(),gems:999999};
  const grant=()=>developerCode(db,"alice",data,"alice");
  assert.equal((await grant()).status,"invalid");
  db.docs.set("dev_testers/alice",{enabled:true,allowTestGems:true});
  await grant(); await grant();
  assert.equal(db.docs.get("users/alice").sparkGems,100);
});

test("Vespa example grants exactly the ten Android kit items to approved testers", async () => {
  const id = "mascot_dev_vespa";
  const kit = JSON.parse(readFileSync(path.join(__dirname, "../vespa.example.json"), "utf8"));
  const catalog = readFileSync(path.join(__dirname,
    "../../app/src/main/java/com/example/data/model/GameCatalog.kt"), "utf8");
  const items = [...catalog.matchAll(/RewardItem\("([a-z]+_dev_vespa_\w+)"/g)].map(m => m[1]);
  assert.equal(new Set(items).size, 10);
  assert.deepEqual([...kit.includedItems].sort(), items.sort());
  const db = memoryFirestore({"users/alice": {syncVersion: 1}, ["dev_characters/" + id]: kit});
  const grant = () => developerCode(db, "alice", {code: kit.redeemCode}, "");
  assert.equal((await grant()).status, "invalid");
  db.docs.set("dev_testers/alice", {enabled: true, allowDevCharacters: true});
  assert.equal((await grant()).id, id);
  const restore = () => developerCode(db, "alice", {action: "restore"}, "");
  assert.deepEqual((await restore()).kits, [{id, includedItems: kit.includedItems, coinMultiplier: 1.25}]);
  db.docs.set("dev_characters/" + id, {...kit, enabled: false});
  assert.deepEqual((await restore()).kits, []);
});
test("Rei example grants exactly the ten Android kit items to approved testers", async () => {
  const id = "mascot_dev_rei";
  const kit = JSON.parse(readFileSync(path.join(__dirname, "../rei.example.json"), "utf8"));
  const catalog = readFileSync(path.join(__dirname,
    "../../app/src/main/java/com/example/data/model/GameCatalog.kt"), "utf8");
  const items = [...catalog.matchAll(/RewardItem\("([a-z]+_dev_rei_\w+)"/g)].map(m => m[1]);
  assert.equal(new Set(items).size, 10);
  assert.deepEqual([...kit.includedItems].sort(), items.sort());
  const db = memoryFirestore({"users/alice": {syncVersion: 1}, ["dev_characters/" + id]: kit});
  const grant = () => developerCode(db, "alice", {code: kit.redeemCode}, "");
  assert.equal((await grant()).status, "invalid");
  db.docs.set("dev_testers/alice", {enabled: true, allowDevCharacters: true});
  assert.equal((await grant()).id, id);
  const restore = () => developerCode(db, "alice", {action: "restore"}, "");
  assert.deepEqual((await restore()).kits, [{id, includedItems: kit.includedItems, coinMultiplier: 1.25}]);
  db.docs.set("dev_characters/" + id, {...kit, enabled: false});
  assert.deepEqual((await restore()).kits, []);
});

test("Rune example grants exactly the ten Android kit items to approved testers", async () => {
  const id = "mascot_dev_rune";
  const kit = JSON.parse(readFileSync(path.join(__dirname, "../rune.example.json"), "utf8"));
  const catalog = readFileSync(path.join(__dirname,
    "../../app/src/main/java/com/example/data/model/GameCatalog.kt"), "utf8");
  const items = [...catalog.matchAll(/RewardItem\("([a-z]+_dev_rune_\w+)"/g)].map(m => m[1]);
  assert.equal(new Set(items).size, 10);
  assert.deepEqual([...kit.includedItems].sort(), items.sort());
  const db = memoryFirestore({"users/alice": {syncVersion: 1}, ["dev_characters/" + id]: kit});
  const grant = () => developerCode(db, "alice", {code: kit.redeemCode}, "");
  assert.equal((await grant()).status, "invalid");
  db.docs.set("dev_testers/alice", {enabled: true, allowDevCharacters: true});
  assert.equal((await grant()).id, id);
  const restore = () => developerCode(db, "alice", {action: "restore"}, "");
  assert.deepEqual((await restore()).kits, [{id, includedItems: kit.includedItems, coinMultiplier: 1.25}]);
  db.docs.set("dev_characters/" + id, {...kit, enabled: false});
  assert.deepEqual((await restore()).kits, []);
});

test("developer gallery previews require current character access and never redeem a kit", async () => {
  const db = memoryFirestore({"users/alice":{syncVersion:1},"dev_characters/mascot_dev_luna":luna,
    "dev_characters/mascot_dev_disabled":{...luna,enabled:false}});
  const restore = () => developerCode(db,"alice",{action:"restore",previewCompanions:[
    "mascot_dev_luna","mascot_dev_disabled","mascot_dev_luna","invalid",null]},"");
  assert.deepEqual((await restore()).kits, []);
  db.docs.set("dev_testers/alice",{enabled:true,allowDevCharacters:true});
  assert.deepEqual((await restore()).kits.map(k=>k.id), ["mascot_dev_luna"]);
  assert.equal(db.docs.get("users/alice").devCharacterIds, undefined);
  db.docs.set("dev_testers/alice",{enabled:true,allowTestCoins:true});
  assert.deepEqual((await restore()).kits, []);
});

test("history retention reaches later pairs without retaining the cursor or deleting current games", async () => {
  const db = memoryFirestore({});
  const fresh = {id:"fresh",end:Date.now()};
  const old = {id:"old",end:Date.now()-31*86400000};
  for (let i=0;i<8;i++) db.docs.set("rivals_history/"+i,{games:[fresh]});
  db.docs.set("rivals_history/8",{games:[old]});
  db.docs.set("rivals_history/9",{games:[fresh,old]});
  const original = db.queryCollection;
  const seen = [];
  db.queryCollection = async (name,filters,limit,order,after) => {
    if (name !== "rivals_history") return original(name,filters,limit,order);
    seen.push(after);
    return (await original(name,filters,100)).filter(r=>!after||r.id>after).slice(0,limit);
  };
  await pruneRivals(db);
  assert.deepEqual(seen,[undefined,"7"]);
  assert.equal(db.docs.size,9);
  assert.equal(db.docs.has("rivals_history/8"),false);
  assert.deepEqual(db.docs.get("rivals_history/9").games,[fresh]);
});

test("deletion monitoring checks original age across retries, never prints user data or changes jobs",async()=>{
  const now=Date.UTC(2026,11,25);
  const job=hours=>({id:"private-user",createTime:new Date(now-hours*3600000).toISOString()});
  const check=rows=>workerMod.checkDeletionBacklog({queryCollection:async(name,filters,limit)=>{
    assert.equal(name,"account_deletion_jobs");
    assert.equal(limit,51);
    return rows;
  }},now);
  await check([]);
  await check([job(2),job(23)]);
  for (const rows of [[job(24)],[job(48)],[{}],Array(51).fill(job(1))]) {
    await assert.rejects(check(rows),{message:"Account cleanup queue needs review"});
  }
});

test("admin browser shell loads and rejects a cross-origin publish", async()=>{
  const {Script}=await import("node:vm");
  new Script(dashboard.split('<script nonce="NONCE">')[1].split('</script>')[0]);
  let read=false;
  for(const route of ["admin","admin/config","admin/offer"]){
    const r=await manager.manage(new Request("https://evil.example/"+route,{
      method:"POST",headers:{"Origin":"https://evil.example","Cf-Access-Jwt-Assertion":"bogus"}
    }),{ADMIN_HOST:"ops.example",ADMIN_EMAIL:"owner@example.com",ADMIN_UID:"owner",FIREBASE_PROJECT_ID:"test"},
      route,()=>{read=true},async()=>({}));
    assert.equal(r.status,403);
  }
  assert.equal(read,false);
});
test("Rio scheduled price, ownership after close and concurrent review",async()=>{
  const db=memoryFirestore({"users/alice":{syncVersion:1,earnedCoins:10000,sparkCoins:10100,unlockedRewardIds:["mascot_pip"]}});
  const now=Date.now();
  const launch={version:0,rows:manager.initial.rows.map(r=>r.id==="mascot_rio"?
    {...r,start:now-10000,end:now+86400000,mode:"scheduled",price:5200}:r)};
  assert.equal(await manager.save(db,launch),true);
  assert.equal(await manager.save(db,launch),false);
  const spend=async(sourceId,coinsDelta)=>workerMod.handleSyncCloudWallet(db,"alice",{
    backupVersion:db.docs.get("users/alice").syncVersion,events:[{eventId:"buy_"+sourceId,direction:"SPEND",
    sourceType:sourceId.startsWith("mascot_")?"MASCOT_PURCHASE":"REWARD_PURCHASE",sourceId,coinsDelta,gemsDelta:0,createdAtMillis:Date.now()}]});
  await spend("mascot_rio",5200);
  assert.equal(db.docs.get("users/alice").sparkCoins,4900);
  assert.equal(await manager.save(db,{version:1,rows:manager.initial.rows}),true);
  const savedPlan=manager.plan(db.docs.get(manager.path));
  assert.deepEqual(manager.released(savedPlan,Date.now()),["mascot_frost_queen","mascot_rio"]);
  await spend("hat_rio_bolt",1400);
  assert.equal(db.docs.get("users/alice").sparkCoins,3500);
  assert.ok(db.docs.get("users/alice").unlockedRewardIds.includes("hat_rio_bolt"));
});
test("campaigns are immutable and can be stopped without resetting counters",async()=>{
  const db=memoryFirestore({});
  for(const kind of ["gift","code"]){
    const offer={kind,id:"MATH-TEST",title:"Holiday",message:"Thanks",coins:100,gems:0,startsAt:Date.now()-10,expiresAt:Date.now()+100000,maxClaims:5};
    await manager.offer(db,offer);
    await assert.rejects(manager.offer(db,offer));
    await manager.offer(db,{...offer,stop:true});
    const path=(kind==="gift"?"global_gifts/":"redeem_codes/")+offer.id;
    assert.equal(db.docs.get(path).enabled,false);
    await assert.rejects(manager.offer(db,offer));
  }
});

test("dashboard mobile and desktop review flow in Chrome", {skip:process.env.GITHUB_ACTIONS!=="true"}, async()=>{
  const {execFileSync}=await import("node:child_process");
  const {writeFileSync,mkdtempSync}=await import("node:fs");
  const {tmpdir}=await import("node:os");
  const dir=mkdtempSync(path.join(tmpdir(),"potato-dashboard-"));
  try{
    const mock=dashboard.replace("startLogin()\n</script>",`
      window.onerror=(message,src,line)=>{document.body.dataset.failure=String(message)+" at "+line+" on tab "+tab+" / "+$("#error").textContent};
      if(!$("#workspace").hidden)throw Error("initial access");
      $("#factor").hidden=false;
      showFactor(true);
      if(!$("#secret").getClientRects().length||$("#secret").disabled)throw Error("missing enrollment input");
      $("#secret").value="test-only";
      showFactor(false);
      if($("#secret").getClientRects().length||!$("#secret").disabled||$("#secret").value||
         $("#key").textContent!=="Verify passkey")throw Error("setup field exposed during verification");
      $("#workspace").hidden=false;$("#login").hidden=true;
      data={current:${JSON.stringify(manager.initial)},labels:{mascot_rio:"Rio"},history:[],offers:[],keys:[],activity:[]};
      render();
      if(grid.children.length!==8)throw Error("roster");
      grid.children[1].querySelector("button").click();
      fields.querySelector("select").value="scheduled";
      fields.querySelector("select").onchange();
      document.querySelector("#ok").click();
      if(!fields.querySelector('pre')?.textContent.includes("Rio"))throw Error("review");
      modal.close();
      tab=8;render();
      simulate(data.current);
      if(!fields.textContent.includes("Coming soon"))throw Error("preview");
      modal.close();
      if(!grid.textContent.includes("30-day window")||!grid.querySelector(".metrics"))throw Error("overview");
      tab=0;render();
      const find=tools.querySelector("input");find.value="Rio";find.oninput();
      if(grid.querySelectorAll("article:not([hidden])").length!==1)throw Error("filter");
      promotion(true,{audience:"support",coins:50,gems:2});
      const recipients=fields.querySelector("textarea");
      if(!recipients.required||recipients.disabled||!recipients.getClientRects().length)throw Error("support audience");
      recipients.value="one@example.org,two@example.org";recipients.oninput();
      if(!fields.querySelector(".preview").textContent.includes("100 coins"))throw Error("recipient total");
      modal.close();
      promotion(true,{maxClaims:10,coins:50,gems:2});
      if(!fields.querySelector(".preview").textContent.includes("500 coins"))throw Error("payout");
      modal.close();
      tab=9;render();
      if(!grid.querySelector('input')||!grid.textContent.includes("Verify and find"))throw Error("player lookup");
      showPlayer(grid.querySelector('.results'),{companions:['Rio'],coins:500,gems:10,claims:[],missed:[],syncVersion:1});
      if(!grid.textContent.includes("Prepare support gift")||document.documentElement.scrollWidth>innerWidth+2)throw Error("support view");
      const prior=data.current;
      data.current=structuredClone(prior);
      Object.assign(data.current.rows[1],{mode:'scheduled',start:Date.now()+60000,end:Date.now()+120000,price:6000});
      tab=0;render();
      [...grid.querySelectorAll('button')].find(b=>b.textContent==='Cancel launch, keep teaser').click();
      if(!fields.textContent.includes("6000 coins")||!fields.textContent.includes('Rio'))throw Error("cancel review");
      modal.close();data.current=prior;
      Object.assign(data,{analytics:true,events:true,economy:true,season:true,queues:true,privateRoster:true,reasons:{open:['Sync']},announcements:true,
        incident:{ready:true,paused:[],revision:1,last:Date.now(),labels:{gifts:'Gift claims'}}});
      tab=13;render();
      const navSearch=document.querySelector("nav input");
      navSearch.value="wallet";navSearch.oninput();
      if(document.querySelector("nav button:not([hidden])")?.textContent!=="Players")throw Error('navigation search');
      navSearch.value="";navSearch.oninput();
      if(document.querySelector("nav select").options.length!==23)throw Error("mobile destinations");
      if((innerWidth<=840)!==!!document.querySelector("nav select").getClientRects().length)throw Error("responsive navigation");
      [...grid.querySelectorAll("button")].find(b=>b.textContent==="Pause").click();
      document.querySelector("#ok").click();
      if(!fields.querySelector('pre')?.textContent.includes('Gift claims'))throw Error('incident preview');
      modal.close();
      tab=21;render();
      if([...grid.querySelectorAll("button")].some(b=>b.textContent==="Schedule event"))throw Error("backup key required");
      data.keys=[{id:'first'},{id:'second'}];render();
      [...grid.querySelectorAll("button")].find(b=>b.textContent==="Schedule event").click();
      const eventInputs=fields.querySelectorAll('input[type=text]');
      eventInputs[0].value="test-1";eventInputs[1].value="Weekend";eventInputs[2].value="Enjoy";
      document.querySelector("#ok").click();
      const preview=fields.querySelector('pre')?.textContent;
      if(!preview?.includes('TEST-1')||!preview.includes('300 coins and 0 gems'))throw Error('event exposure preview');
      modal.close();data.keys=[];
      tab=14;render();
      [...grid.querySelectorAll("button")].find(b=>b.textContent==="Create announcement").click();
      const textInputs=fields.querySelectorAll('input[type=text]');
      textInputs[0].value="Welcome";textInputs[1].value="Available now";
      document.querySelector("#ok").click();
      if(!fields.querySelector('pre')?.textContent.includes('Available now'))throw Error('announcement preview');
      modal.close();
      tab=9;render();
      showPlayer(grid.querySelector('.results'),{companions:['Rio'],coins:500,gems:10,claims:[],missed:[],syncVersion:1,
        ledger:{totals:[],payments:[],events:[],cases:[]},care:{tester:{enabled:false},evidence:[],hidden:false}});
      if(!grid.textContent.includes('Open case')||!grid.textContent.includes('Play receipts'))throw Error('player care');
      const playerTabs=grid.querySelector('[aria-label="Player details"]');
      if(playerTabs.children.length!==4)throw Error('player detail navigation');
      for(const btn of playerTabs.children){
        btn.click();
        if(btn.getAttribute('aria-pressed')!=='true'||grid.querySelectorAll('.results>.results:not([hidden])').length!==1)throw Error('player section');
        if(document.documentElement.scrollWidth>innerWidth+2)throw Error('player overflow');
      }
      data.offers=[{id:"WEEKEND",title:"Weekend gift",coins:20,gems:1,maxClaims:5},{id:"BONUS",coins:100,gems:2}].map(o=>({...o,kind:"gift",enabled:true,startsAt:Date.now()-1000,expiresAt:Date.now()+3600000}));
      tab=4;render();
      const sortBy=tools.querySelector('[aria-label="Sort results"]');
      sortBy.value="coins";sortBy.onchange();
      if(grid.querySelector('h3').textContent!=='BONUS')throw Error('sort coins');
      const limits=tools.querySelector('[aria-label="Filter by claim limit"]');
      limits.value="capped";limits.onchange();
      if(grid.querySelectorAll('article:not([hidden])').length!==1||grid.querySelector('article:not([hidden]) h3').textContent!=='WEEKEND')throw Error('filter limits');
      const campaignSearch=tools.querySelector('input');campaignSearch.value="notpresent";campaignSearch.oninput();
      if(!tools.textContent.includes('0 of 2'))throw Error('zero results');
      [...tools.querySelectorAll('button')].find(b=>b.textContent==='Reset').click();
      [...tools.querySelectorAll('button')].find(b=>b.textContent==='List view').click();
      if(!grid.classList.contains('compact-list')||grid.querySelectorAll('article:not([hidden])').length!==2)throw Error('list toggle');
      data.activity=[{at:1000,action:'Login'},{at:2000,action:'Published'}];
      tab=6;render();
      const auditSearch=grid.querySelector('[aria-label="Search activity"]');
      auditSearch.value='login';auditSearch.oninput();
      if(grid.querySelectorAll('.ledger').length!==1||!grid.querySelector('.ledger').textContent.includes('Login'))throw Error('activity search');
      for(tab=0;tab<23;tab++){
        render();
        if(tab===1&&grid.querySelectorAll(".days button").length<28)throw Error("calendar");
        if(tab===7&&grid.children.length!==2)throw Error("documents");
        if(document.documentElement.scrollWidth>innerWidth+2)throw Error("horizontal overflow");
      }
      tab=7;render();
      const sections=Array.from({length:9},(_,i)=>({title:"Section "+i,body:"support@potatomath.net"}));
      editor("terms","Terms of Service",{live:{revision:2026122601,date:"December 26, 2026",sections},history:[]},sections);
      fields.querySelector("textarea").value="Updated support@potatomath.net";
      fields.querySelector("textarea").oninput();
      document.querySelector("#ok").click();
      if(!fields.querySelector("pre")?.textContent.includes("Updated support@potatomath.net"))throw Error("document review");
      modal.close();
      tab=22;session='test';data.keys=[{id:'a'},{id:'b'}];render();
      approve=async(action,body)=>{
        if(action!=='admin/economy'||body.action!=='storeRead')throw Error('unexpected store request');
        return {revision:8,rewards:{pack_gems_starter:{coins:0,gems:80}},config:{
          message:'',paused:false,rows:[{id:'pack_gems_starter',title:'Spark Pouch',visible:true,featured:false,starts:0,ends:0}]}};
      };
      const loadStore=[...grid.querySelectorAll('button')].find(b=>b.textContent==='Load store');
      loadStore.onclick().then(()=>{
        if(!grid.textContent.includes('80 gems')||document.documentElement.scrollWidth>innerWidth+2)throw Error('store controls');
        [...grid.querySelectorAll('button')].find(b=>b.textContent==='Emergency pause all').click();
        if(!fields.textContent.includes('PAUSE ALL NEW PURCHASES'))throw Error('store emergency review');
        document.body.dataset.checked="passed";
      }).catch(e=>document.body.dataset.failure=String(e));
    </script>`);
    const file=path.join(dir,"test.html");
    writeFileSync(file,mock);
    for(const width of [320,390,768,1024,1280]){
      const result=execFileSync("google-chrome",["--headless","--disable-gpu","--no-first-run","--disable-background-networking",
        "--user-data-dir="+dir+"/profile"+width,"--window-size="+width+",840","--dump-dom","file://"+file],{encoding:"utf8",timeout:30000});
      assert.ok(result.includes('data-checked="passed"'),width+"px: "+result.match(/<body[^>]*>/)?.[0]);
    }
  }finally{rmSync(dir,{recursive:true,force:true});}
});

test("Firebase Google sign-in, owner identity, recent authentication and POST origin are mandatory",async t=>{
  const env={ADMIN_HOST:"ops.example.org",FIREBASE_PROJECT_ID:"example",ADMIN_UID:"owner",FIREBASE_WEB_API_KEY:"web-key",ADMIN_EMAIL:"owner@example.org"};
  const pair=await crypto.subtle.generateKey({name:"RSASSA-PKCS1-v1_5",modulusLength:2048,publicExponent:new Uint8Array([1,0,1]),hash:"SHA-256"},true,["sign","verify"]);
  const key=await crypto.subtle.exportKey("jwk",pair.publicKey);
  t.mock.method(globalThis,"fetch",async url=>{
    assert.equal(url,"https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com");
    return Response.json({keys:[{...key,kid:"test"}]});
  });
  const encode=x=>Buffer.from(JSON.stringify(x)).toString("base64url");
  const now=Math.floor(Date.now()/1000);
  async function bearer(overrides={}){
    const input=encode({alg:"RS256",kid:"test"})+"."+encode({iss:"https://securetoken.google.com/example",
      email:env.ADMIN_EMAIL,email_verified:true,sub:"owner",aud:"example",iat:now,auth_time:now,
      firebase:{sign_in_provider:"google.com"},exp:now+120,...overrides});
    const sig=Buffer.from(await crypto.subtle.sign("RSASSA-PKCS1-v1_5",pair.privateKey,new TextEncoder().encode(input))).toString("base64url");
    return "Bearer "+input+"."+sig;
  }
  const headers={Authorization:await bearer(),Origin:"https://other.example.org","Content-Type":"application/json","X-Publish":"reviewed"};
  const request=new Request("https://ops.example.org/admin/config",{method:"POST",headers});
  assert.equal(await manager.authorized(request,env),true);
  assert.equal(await manager.authorized(request,{...env,FIREBASE_PROJECT_ID:"other"}),false);
  assert.equal(await manager.authorized(request,{...env,ADMIN_EMAIL:"other@example.org"}),false);
  const db=memoryFirestore({});
  assert.equal((await manager.manage(request,env,"admin/config",()=>db,async()=>manager.initial)).status,405);
  assert.equal(db.docs.size,0);
  request.headers.set("Origin","https://ops.example.org");
  assert.equal((await manager.manage(request,env,"admin/config",()=>db,async()=>manager.initial)).status,403);
  const logs=[];
  t.mock.method(console,"warn",line=>logs.push(JSON.parse(line)));
  const denied=await manager.manage(request,{...env,ADMIN_UID:"wrong"},"admin/security",()=>db,async()=>({op:"status"}),async()=>"unused");
  assert.equal(denied.status,403);
  assert.deepEqual(await denied.json(),{});
  const reference=denied.headers.get("X-Admin-Reference");
  assert.match(reference,/^[a-f0-9-]{36}$/);
  assert.deepEqual(logs,[{event:"admin_security_failure",reference,status:403,reason:"uid_mismatch"}]);
  assert.equal(db.docs.size,0);
  for(const claims of [{email_verified:false},{sub:"other"},{email:"someone@example.org"},{auth_time:now-1801},
    {firebase:{sign_in_provider:"password"}},{exp:now-1},{aud:"other"}]){
    request.headers.set("Authorization",await bearer(claims));
    assert.equal(await manager.authorized(request,env),false);
  }
  const login=await manager.manage(new Request("https://ops.example.org/admin"),env,"admin",()=>db,async()=>({}));
  assert.equal(login.status,200);
  const html=await login.text();
  assert.ok(html.includes("Continue with Google")&&!html.includes(env.ADMIN_EMAIL));
  request.headers.set("Authorization",headers.Authorization.slice(0,headers.Authorization.lastIndexOf("."))+".AAAA");
  assert.equal(await manager.authorized(request,env),false);
});

test("enrollment needs the bootstrap secret and a real authenticator",async()=>{
 const db=memoryFirestore({});
 const env={ADMIN_UID:"owner",ADMIN_HOST:"ops.example.org",ADMIN_SETUP_SECRET:"s".repeat(40)};
 const req=new Request("https://ops.example.org/admin/security",{headers:{Authorization:"Bearer test"}});
 const call=b=>securityModule.security(db,env,req,b);
 await assert.rejects(call({op:"begin",action:"enroll"}));
 const {options}=await call({op:"begin",action:"enroll",secret:env.ADMIN_SETUP_SECRET});
 assert.equal(options.rp.id,env.ADMIN_HOST);
 assert.equal(options.authenticatorSelection.userVerification,"required");
 await assert.rejects(call({op:"finish",action:"enroll",secret:env.ADMIN_SETUP_SECRET,response:{}}));
 await assert.rejects(securityModule.sessionInfo(db,env,"invented"));
 assert.equal(db.docs.get("admin_security/owner").keys.length,0);
});
test("inactivity, lockdown, logout and reward limits are enforced",async()=>{
 const env={ADMIN_UID:"owner"};
 const req=new Request("https://ops.example.org/admin/security",{headers:{"X-Session":"session"}});
 const session=await securityModule.sessionHash(req);
 const path="admin_security/owner";
 const state={uid:"owner",keys:[],session,last:Date.now()-901000};
 const db=memoryFirestore({[path]:state});
 await assert.rejects(securityModule.sessionInfo(db,env,session));
 db.docs.set(path,{...state,last:Date.now()});
 await assert.rejects(securityModule.sessionInfo(db,{...env,ADMIN_LOCKDOWN:"true"},session));
 await securityModule.security(db,env,req,{op:"logout"});
 await assert.rejects(securityModule.sessionInfo(db,env,session));
 for(let i=0;i<60;i++)assert.equal(securityModule.limited("test",1000),false);
 assert.equal(securityModule.limited("test",1001),true);
 const offer={id:"TEST1",kind:"code",maxClaims:1000,startsAt:1,expiresAt:Date.now()+1000,coins:5001,gems:0};
 await assert.rejects(manager.offer(db,{...offer,startsAt:Date.now()}));
 await manager.offer(db,{...offer,startsAt:Date.now(),coins:2000});
});

test("Chrome virtual passkey enrollment, login, step-up, replay and lockdown", {skip:process.env.GITHUB_ACTIONS!=="true",timeout:60000},async()=>{
  const {spawn}=await import("node:child_process");
  const {mkdtempSync}=await import("node:fs");
  const {tmpdir}=await import("node:os");
  const dir=mkdtempSync(path.join(tmpdir(),"potato-passkey-"));
  const chrome=spawn("google-chrome",["--headless","--disable-gpu","--no-first-run","--disable-background-networking",
    "--user-data-dir="+dir,"--remote-debugging-pipe","about:blank"],{stdio:["ignore","ignore","ignore","pipe","pipe"]});
  let id=0,buffer="",sessionId;
  const pending=new Map();
  const call=(method,params={})=>new Promise((resolve,reject)=>{
    const n=++id;pending.set(n,{resolve,reject});
    chrome.stdio[3].write(JSON.stringify({id:n,sessionId,method,params})+"\0");
  });
  chrome.stdio[4].setEncoding("utf8");
  chrome.stdio[4].on("data",chunk=>{
    buffer+=chunk;
    while(buffer.includes("\0")){
      const pos=buffer.indexOf("\0");
      const msg=JSON.parse(buffer.slice(0,pos));buffer=buffer.slice(pos+1);
      if(msg.method==="Fetch.requestPaused"){
        void call("Fetch.fulfillRequest",{requestId:msg.params.requestId,responseCode:200,
          responseHeaders:[{name:"Content-Type",value:"text/html"}],body:Buffer.from("<title>Local fixture</title>").toString("base64")});
      }
      const job=pending.get(msg.id);
      if(job){pending.delete(msg.id);if(msg.error)job.reject(Error(msg.error.message));else job.resolve(msg.result)}
    }
  });
  const timeout=setTimeout(()=>chrome.kill(),45000);
  chrome.on("exit",()=>{for(const p of pending.values())p.reject(Error("Chrome exited"))});
  try{
    const {targetId}=await call("Target.createTarget",{url:"about:blank"});
    sessionId=(await call("Target.attachToTarget",{targetId,flatten:true})).sessionId;
    await call("Fetch.enable");
    await call("Page.navigate",{url:"https://ops.example.org/admin"});
    for(let i=0;i<50;i++){
      const page=await call("Runtime.evaluate",{expression:"document.title"}).catch(()=>null);
      if(page?.result.value==="Local fixture")break;
      await new Promise(resolve=>setTimeout(resolve,50));
    }
    await call("WebAuthn.enable");
    await call("WebAuthn.addVirtualAuthenticator",{options:{protocol:"ctap2",transport:"internal",hasResidentKey:true,
      hasUserVerification:true,isUserVerified:true,automaticPresenceSimulation:true}});
    async function use(options,create=false){
      const expr="navigator.credentials."+(create?"create":"get")+"({publicKey:PublicKeyCredential."+
        (create?"parseCreationOptionsFromJSON":"parseRequestOptionsFromJSON")+"("+JSON.stringify(options)+")}).then(c=>c.toJSON())";
      const run=await call("Runtime.evaluate",{expression:expr,awaitPromise:true,returnByValue:true,userGesture:true});
      assert.ok(!run.exceptionDetails,run.exceptionDetails?.exception?.description);
      return run.result.value;
    }
    const db=memoryFirestore({});
    const env={ADMIN_UID:"owner",ADMIN_HOST:"ops.example.org",ADMIN_SETUP_SECRET:"s".repeat(40)};
    const req=new Request("https://ops.example.org/admin/security",{headers:{Authorization:"Bearer test"}});
    const op=(b,fn)=>securityModule.security(db,env,req,b,fn);
    const proof=async(action,body)=>{
      const start={action,body,...(action==="enroll"?{secret:env.ADMIN_SETUP_SECRET}:{})};
      const {options}=await op({...start,op:"begin"});
      return {...start,op:"finish",response:await use(options,action==="enroll")};
    };
    await op(await proof("enroll"));
    await assert.rejects(op({op:"begin",action:"enroll",secret:env.ADMIN_SETUP_SECRET}));
    const login=await op(await proof("login"));
    req.headers.set("X-Session",login.token);
    const session=await securityModule.sessionHash(req);
    assert.equal((await securityModule.sessionInfo(db,env,session)).keys.length,1);
    const body={...manager.initial,version:0};
    const approval=await proof("admin/config",body);
    const save=tx=>manager.save(db,body,tx);
    await assert.rejects(op({...approval,body:{...body,version:3}},save));
    assert.equal(await op(approval,save),true);
    await assert.rejects(op(approval,save));
    assert.equal(db.docs.get(manager.path).version,1);
    await op(await proof("lock"));
    await assert.rejects(securityModule.sessionInfo(db,env,session));
  }finally{
    clearTimeout(timeout);
    if(chrome.exitCode===null&&!chrome.signalCode){
      const closed=new Promise(resolve=>chrome.once("close",resolve));
      sessionId=undefined;
      const kill=setTimeout(()=>chrome.kill(),3000);
      void call("Browser.close").catch(()=>{});
      await closed;
      clearTimeout(kill);
    }
    const {rm}=await import("node:fs/promises");
    await rm(dir,{recursive:true,force:true,maxRetries:10,retryDelay:200});
  }
});

test("Firebase disabled, revoked and missing users fail closed",async t=>{
 const env={ADMIN_UID:"owner",ADMIN_EMAIL:"admin@example.org",FIREBASE_PROJECT_ID:"example"};
 let user={localId:"owner",email:"admin@example.org",emailVerified:true,validSince:"99"};
 t.mock.method(globalThis,"fetch",async(url,opts)=>{
   assert.equal(url,"https://identitytoolkit.googleapis.com/v1/projects/example/accounts:lookup");
   assert.deepEqual(JSON.parse(opts.body),{localId:["owner"]});
   return Response.json({users:user?[user]:[]});
 });
 const active=()=>securityModule.firebaseActive(env,100,async()=>"fixture");
 assert.equal(await active(),true);
 user.disabled=true;assert.equal(await active(),false);
 user.disabled=false;user.validSince="101";assert.equal(await active(),false);
 user=null;assert.equal(await active(),false);
});

test("administrator diagnostics never copy Google response bodies or credential errors",async t=>{
  const diagnostics=[];
  const fail=(...args)=>{diagnostics.push(args);return false;};
  t.mock.method(globalThis,"fetch",async()=>new Response("private upstream detail",{status:403}));
  assert.equal(await securityModule.firebaseActive({},100,async()=>"secret",fail),false);
  assert.equal(await securityModule.firebaseActive({},100,async()=>{throw Error("private key");},fail),false);
  assert.deepEqual(diagnostics,[["firebase_lookup",403],["service_token"]]);
  assert.ok(dashboard.includes("X-Admin-Reference"));
  assert.ok(dashboard.includes("auth/popup-blocked"));
  assert.ok(!dashboard.includes("Sign-in did not finish. Allow pop-ups"));
});

test("Firebase lookup uses a Workers-compatible mode and never follows redirects",async t=>{
  const calls=[];
  const failures=[];
  t.mock.method(globalThis,"fetch",async(url,options)=>{
    calls.push([url,options.redirect]);
    return new Response(null,{status:307,headers:{Location:"https://example.invalid/other"}});
  });
  const env={FIREBASE_PROJECT_ID:"example",ADMIN_UID:"owner"};
  const ok=await securityModule.firebaseActive(env,100,async()=>"fixture",(reason,status)=>{
    failures.push([reason,status]);
    return false;
  });
  assert.equal(ok,false);
  assert.deepEqual(calls,[["https://identitytoolkit.googleapis.com/v1/projects/example/accounts:lookup","manual"]]);
  assert.deepEqual(failures,[["firebase_lookup",307]]);
});

test("future and retrospectively expired campaigns do not unlock previews",()=>{
  const plan={...manager.initial,at:200,rows:manager.initial.rows.map(r=>
    r.id==="mascot_rio"?{...r,mode:"scheduled",start:300,end:400}:
    r.id==="mascot_aurelia"?{...r,mode:"scheduled",start:100,end:150}:r)};
  assert.deepEqual(manager.released(plan,299),["mascot_frost_queen"]);
  assert.deepEqual(manager.released(plan,401),["mascot_frost_queen","mascot_rio"]);
});

test("private drafts, immutable publication snapshots, stale writes and safe legal text",async()=>{
 const api=await import(path.join(outDir,"legalPublishing.js"));
 const db=memoryFirestore({});
 const now=new Date("2027-01-02T12:00:00Z");
 const write=body=>db.runTransaction(tx=>api.writeDocument(tx,body,now));
 for(const kind of ["privacy","terms"]){
  const source=api.original[kind];
  if(kind==="terms"){
    assert.match(source.sections[1].body,/harass/);
    assert.throws(()=>api.sectionsOf(kind,source.sections.map((s,i)=>i===1?{...s,body:"You agree not to:"}:s)));
  }
  const draft={base:source.revision,version:0,kind,sections:source.sections,operation:"draft"};
  await write(draft);
  assert.equal(db.docs.has("legal_live/"+kind),false);
  assert.equal((await api.publicDocument(db,kind)).status,404);
  await assert.rejects(write(draft),/Conflict/);
  await write({...draft,version:1,operation:"publish"});
  assert.equal(db.docs.get("legal_live/"+kind).revision,source.revision+1);
  const published=await (await api.publicDocument(db,kind)).json();
  assert.equal(published.date,"January 2, 2027");
  assert.deepEqual(published.sections,source.sections);
  assert.equal(published.draft,undefined);
  assert.equal(db.docs.get("legal_live/"+kind+"/history/"+source.revision).revision,source.revision);
  assert.equal(db.docs.get("legal_drafts/"+kind).sections,undefined);
  assert.throws(()=>api.sectionsOf(kind,[...source.sections,{title:"Title",body:"<script>"}]));
  assert.throws(()=>api.sectionsOf(kind,[]));
 }
});
test("new server companions default hidden when loading an older saved plan",()=>{
 const current=manager.initial;
 const old={...current,rows:current.rows.slice(0,8)};
 assert.equal(manager.plan(old).rows.length,manager.ids.length);
 assert.ok(manager.plan(old).rows.slice(8).every(r=>r.mode==="hidden"));
 assert.throws(()=>manager.validate(current.rows.slice(0,-1)));
});

test("a fully reserved code budget cannot block a per-account New Year gift",async()=>{
  const day=Math.floor(Date.now()/86400000),path="admin_budgets/"+day;
  const budget={grants:1,coins:1000000,gems:20000};
  const db=memoryFirestore({[path]:budget});
  const gift={kind:"gift",id:"NEW-YEAR",title:"Happy New Year",message:"Enjoy",audience:"all",
    startsAt:Date.now()-5,expiresAt:Date.now()+60000,coins:500,gems:0,maxClaims:100};
  await manager.offer(db,gift);
  assert.deepEqual(db.docs.get(path),{...budget,grants:2});
  assert.equal(db.docs.get("global_gifts/NEW-YEAR").coins,500);
  await assert.rejects(manager.offer(db,gift),/Duplicate/);
  await assert.rejects(manager.offer(db,{...gift,id:"MORE",gems:251}),/Per-account limit/);
  db.docs.set("users/alice",{syncVersion:1});
  const targeted={...gift,id:"HELP",audience:"support",maxClaims:1,coins:5000,gems:241};
  await manager.offer(db,targeted,undefined,["alice"]);
  assert.deepEqual(db.docs.get(path),{...budget,grants:3});
  assert.ok(db.docs.has("users/alice/support_gifts/HELP"));
  assert.equal(db.docs.get("global_gifts/HELP").maxClaims,1);
  await assert.rejects(manager.offer(db,targeted,undefined,["alice"]),/Duplicate/);
  await assert.rejects(manager.offer(db,{...targeted,id:"OVER",gems:251},undefined,["alice"]),/Per-account limit/);
  await assert.rejects(manager.offer(db,{...targeted,id:"OVER",coins:5001},undefined,["alice"]),/Per-account limit/);
  db.docs.set(path,{...budget,grants:10});
  await assert.rejects(manager.offer(db,{...gift,id:"FULL"}),/Daily limit/);
  await assert.rejects(manager.offer(db,{...targeted,id:"FULL"},undefined,["alice"]),/Daily limit/);
  db.docs.set(path,budget);
  const policy={revision:1,day:{grants:10,coins:1000000,gems:50000},month:{grants:310,coins:31000000,gems:1550000}};
  db.docs.set("live_config/issuance_limits",policy);
  await assert.rejects(manager.offer(db,{...gift,id:"SAFE",perAccount:true}),/Daily limit/);
  await assert.rejects(manager.offer(db,{...targeted,id:"SAFE",perAccount:true},undefined,["alice"]),/Daily limit/);
  db.docs.set("live_config/issuance_limits",{...policy,day:{...policy.day,coins:0,gems:0},perAccount:true});
  await manager.offer(db,{...gift,id:"SAFE"});
  assert.equal(db.docs.get(path).coins,1000000);
});

test("capped gifts count once and archive expired records without touching claims", async()=>{
  const db=memoryFirestore({"global_gifts/PAST":{enabled:true,expiresAt:1,claimedCount:5},"admin_offers/gift_PAST":{enabled:true}});
  const item={kind:"gift",id:"HELLO",title:"Thanks",message:"Enjoy",startsAt:Date.now()-5,expiresAt:Date.now()+60000,coins:500,gems:10,maxClaims:10};
  await assert.rejects(manager.offer(db,{...item,coins:5001}),/Per-account limit/);
  await assert.rejects(manager.offer(db,{...item,maxClaims:0}),/Limit/);
  await assert.rejects(manager.offer(db,{...item,audience:"invalid"}),/Gift/);
  await manager.offer(db,{...item,audience:"testers"});
  assert.equal(db.docs.get("global_gifts/HELLO").audience,"testers");
  assert.equal(db.docs.get("global_gifts/PAST").enabled,false);
  assert.equal(db.docs.get("global_gifts/PAST").claimedCount,5);
  assert.equal(db.docs.get("admin_offers/gift_PAST").enabled,false);
  assert.equal(db.docs.get("global_gifts/HELLO").maxClaims,10);
  assert.equal(db.docs.get("global_gifts/HELLO").claimedCount,0);
  assert.equal([...db.docs.entries()].find(([p])=>p.startsWith("admin_budgets/"))[1].coins,0);
});

test("support gifts bind one verified account per address and fail the entire selection on errors",async t=>{
  const env={FIREBASE_PROJECT_ID:"demo"};
  const access=async()=>"synthetic";
  const alice={localId:"alice",email:"a@example.org",emailVerified:true};
  const bob={localId:"bob",email:"b@example.org",emailVerified:true};
  let users=[bob,alice];
  t.mock.method(globalThis,"fetch",async(_url,init)=>{
    assert.equal(init.redirect,"manual");
    assert.equal(init.method,"POST");
    return Response.json({users});
  });
  const emails=["a@example.org","B@example.org"];
  const resolve=values=>manager.resolveRecipients(values,env,access);
  const match=await resolve(emails);
  assert.deepEqual(match.ids,["alice","bob"]);
  assert.equal(match.proof,(await resolve([...emails].reverse())).proof);
  for(const bad of [[],["bad"],["b@example.org","B@example.org"],Array(11).fill("b@example.org")])await assert.rejects(resolve(bad));
  for(const group of [[alice],[alice,{...bob,disabled:true}],[alice,{...bob,emailVerified:false}],[alice,{...bob,localId:"alice"}]]){
    users=group;
    await assert.rejects(resolve(emails),/Recipients/);
  }
  users=[alice,{...bob,localId:"different"}];
  assert.notEqual(match.proof,(await resolve(emails)).proof);
});
test("support gifts are private, once per verified recipient, and stop without revoking claims",async()=>{
  const {db,inbox}=giftsFixture();
  const gift={kind:"gift",audience:"support",id:"THANKS",coins:30,gems:2,maxClaims:1,
    startsAt:Date.now()-1000,expiresAt:Date.now()+100000,title:"Thank you",message:"Thanks for helping",emails:["a@example.org"]};
  await assert.rejects(manager.offer(db,gift),/Recipients/);
  await assert.rejects(manager.offer(db,{...gift,audience:"all"}),/Recipients/);
  await assert.rejects(manager.offer(db,{...gift,maxClaims:2},undefined,["alice","missing"]),/Recipients/);
  assert.equal(db.docs.has("global_gifts/THANKS"),false);
  await manager.offer(db,gift,undefined,["alice"]);
  for(const path of ["global_gifts/THANKS","admin_offers/gift_THANKS"]){
    assert.doesNotMatch(JSON.stringify(db.docs.get(path)),/alice|example.org/);
  }
  const [card]=(await inbox()).gifts;
  assert.equal(card.id,"THANKS");
  assert.deepEqual((await inbox({},"bob")).gifts,[]);
  const claim={claimId:card.id,revision:card.revision};
  assert.equal((await inbox(claim,"bob")).result,"unavailable");
  assert.equal((await inbox(claim)).result,"granted");
  assert.equal((await inbox(claim)).result,"claimed");
  assert.equal(db.docs.get("global_gifts/THANKS").claimedCount,1);
  await manager.offer(db,{kind:"gift",id:"THANKS",stop:true});
  assert.deepEqual((await inbox()).gifts,[]);
  assert.equal(db.docs.get("users/alice").earnedCoins,30);
});

test("limited codes check release state again on claim and never enable hidden kits", async()=>{
  const {db,redeem}=promoFixture();
  const itemId="mascot_frost_queen";
  const offer={kind:"code",id:"SNOW",itemId,coins:0,gems:0,startsAt:Date.now()-1000,expiresAt:Date.now()+60000,maxClaims:1};
  for(const invalid of ["mascot_rio","mascot_dev_rei","mascot_aurelia","mascot_mochi","hat_beanie"])
    await assert.rejects(manager.offer(db,{...offer,itemId:invalid}));
  await assert.rejects(manager.offer(db,{...offer,kind:"gift",title:"Hi",message:"Gift"}));
  await manager.offer(db,offer);
  assert.equal(db.docs.get("admin_offers/code_SNOW").itemId,itemId);
  const config=structuredClone(manager.initial);
  config.rows[0].mode="hidden";
  db.docs.set(manager.path,config);
  assert.equal((await redeem("SNOW")).status,"invalid");
  assert.equal(db.docs.get("redeem_codes/SNOW").claimedCount,0);
  config.rows[0].mode="legacy";
  assert.equal((await redeem("SNOW")).itemId,itemId);
  assert.equal((await redeem("SNOW")).status,"claimed");
  assert.deepEqual(db.docs.get("users/alice").unlockedRewardIds,[itemId]);
});

test("new player codes use cloud creation time, with scheduled launch boundaries", async()=>{
  const now=Date.now(), config=structuredClone(manager.initial);
  Object.assign(config.rows[1],{mode:"scheduled",start:now-10000,end:now+120000});
  const db=memoryFirestore({[manager.path]:config,"users/alice":{syncVersion:1},"users/bob":{syncVersion:1}},
    {"users/alice":new Date(now-2000).toISOString(),"users/bob":new Date(now).toISOString()});
  const offer={kind:"code",id:"RIDE",audience:"new",itemId:"mascot_rio",coins:0,gems:0,startsAt:now-1000,expiresAt:now+120000,maxClaims:1};
  await assert.rejects(manager.offer(db,{...offer,expiresAt:offer.expiresAt+1}));
  await manager.offer(db,offer);
  const claim=uid=>workerMod.handleRedeemCode(db,{uid,emailVerified:true},{code:"RIDE"});
  assert.equal((await claim("alice")).status,"invalid");
  assert.equal((await claim("bob")).itemId,"mascot_rio");
});

const ops=await import(path.join(outDir,"adminOperations.js"));
test("support views project only wallet facts, available gifts and recent receipts",async()=>{
  const base="users/abc",now=Date.now();
  const db=memoryFirestore({
    [base]:{syncVersion:2,sparkCoins:500,sparkGems:3,unlockedRewardIds:["mascot_rio","hat_private"],email:"private@example.org"},
    [base+"/rate_limits/syncCloudWallet"]:{successAt:now-5},
    [base+"/claimed_rewards/inbox_gift_DONE"]:{claimedAt:now},
    [base+"/currency_events/inbox_gift_DONE"]:{coinsDelta:50,gemsDelta:0,purchaseToken:"secret-value"},
    [base+"/claimed_rewards/private_action"]:{claimedAt:now},
    "play_delivery_jobs/private":{purchaseToken:"secret-value",attempts:3,nextAttemptMillis:1},
    "admin_sync_health/1":{at:now},
  });
  for(const id of ["OPEN","DONE","PRIVATE","FULL"])db.docs.set("global_gifts/"+id,{enabled:true,startsAt:now-2000,expiresAt:now+100000,
    audience:id==="PRIVATE"?"support":"all",coins:50,gems:0,delivery:"claim",title:"Gift",message:"Hello",maxClaims:5,claimedCount:id==="FULL"?5:0});
  const player=await ops.playerSummary(db,"abc",{});
  assert.deepEqual(player.companions,["Rook","Rio"]);
  assert.equal(player.lastSync,now-5);
  assert.deepEqual(player.missed.map(g=>g.id),["OPEN"]);
  assert.equal(player.claims.length,1);
  assert.equal(player.claims[0].coins,50);
  const report=await ops.operations(db);
  assert.equal(report.queues[0].retries,1);
  assert.deepEqual(report.failures,[now]);
  assert.doesNotMatch(JSON.stringify([player,report]),/secret-value|private@example|hat_private|private_action/);
  db.docs.get(base).deletingAccount=true;
  await assert.rejects(ops.playerSummary(db,"abc",{}));
  await assert.rejects(ops.playerSummary(db,"../abc",{}));
});
test("remote switches preserve unrelated settings and reject conditional or unready launches",async()=>{
  const off={weekly:false,league:false,checkout:false},on={weekly:true,league:true,checkout:true};
  assert.throws(()=>ops.applyFlags({},on,off));
  assert.throws(()=>ops.applyFlags({},{...on,weekly:false},on));
  assert.throws(()=>ops.applyFlags({},{...on,checkout:'true'},on));
  const template={version:{versionNumber:3},parameters:{other:{defaultValue:{value:"keep"}}},
    parameterGroups:{play:{parameters:{play_checkout_v3_enabled:{defaultValue:{value:"false"}}}}}};
  const output=ops.applyFlags(template,on,on);
  assert.deepEqual(ops.readFlags(output),on);
  assert.equal(output.parameters.other.defaultValue.value,"keep");
  assert.equal(output.parameters.play_checkout_v3_enabled,undefined);
  assert.equal(output.version,undefined);
  output.parameters.weekly_league_v2_enabled.conditionalValues={trial:{value:"false"}};
  assert.throws(()=>ops.applyFlags(output,off,off));
});
test("missing control credential keeps writes unavailable",async()=>{
  const result=await ops.remoteFlags(memoryFirestore({}),{});
  assert.ok(result.disabled);
  assert.equal(result.values,undefined);
});

test("receipt history is redacted, explicit about duplicates and distinguishes pending and paid",async()=>{
  const {db,sync,gift}=rewardFixture();
  await sync(gift,{...gift,eventId:"other_high_five"});
  const result=await db.runTransaction(tx=>receiptMod.history(tx,"alice"));
  assert.equal(result.rows.length,2);
  assert.equal(result.rows.find(r=>r.state==="Credited").coins,20);
  assert.equal(result.rows.find(r=>r.state==="Already counted").coins,0);
  assert.equal(result.rows.find(r=>r.state==="Already counted").originalRef,result.rows.find(r=>r.state==="Credited").ref);
  assert.doesNotMatch(JSON.stringify(result),/alice|other_high_five|claimKey|userId|metadataJson/);
  assert.equal(new Set(result.rows.map(r=>r.ref)).size,2);
  assert.equal((await db.runTransaction(tx=>receiptMod.history(tx,"bob"))).rows.length,0);
});

test("verified overflow carries to next UTC day once across retries; inflated requests do not carry",async t=>{
  const now=Date.now(),day=Math.floor(now/86400000);
  const {db,sync,gift}=rewardFixture({offlineTransferDay:day,offlineTransferCoins:49990});
  const first=await sync({...gift,coinsDelta:400});
  assert.equal(first.sparkCoins,110);
  const path="users/alice/currency_events/"+gift.eventId;
  assert.equal(db.docs.get(path).carryCoins,10);
  assert.equal(first.rewardRetryAt,(day+1)*86400000);
  assert.equal((await sync()).sparkCoins,110);
  t.mock.method(Date,"now",()=>now+86400000);
  const transact=db.runTransaction.bind(db);
  db.runTransaction=callback=>transact(async tx=>{
    const result=await callback(tx);
    if(result?.sparkCoins===120)db.failBeforeCommit=true;
    return result;
  });
  await assert.rejects(sync(),/interrupted/);
  db.runTransaction=transact;
  assert.equal(db.docs.get(path).carryCoins,10);
  const paid=await sync();
  assert.equal(paid.sparkCoins,120);
  assert.equal(db.docs.get(path).carryCoins,0);
  assert.equal(db.docs.get(path).serverCoinsDelta,20);
  assert.equal((await sync(gift)).sparkCoins,120);
});

test("exact late session evidence pays base with no raw client notes in proof",async()=>{
  const {db,sync,gift,day}=rewardFixture();
  const now=gift.createdAtMillis;
  const info={sessionTimestamp:now,sessionMode:"SPEED_DRILL",mode:"SPEED_DRILL",difficulty:"EASY",elapsedSeconds:30,
    correctCount:10,wrongCount:0,maxCombo:10,mascotId:"mascot_pip",note:"private text"};
  const e={...gift,sourceType:"SESSION",sourceId:info.mode,coinsDelta:12,metadataJson:JSON.stringify(info)};
  const result=await sync(e);
  assert.equal(result.heldCoins,12);
  assert.ok(result.rewardRetryAt>0);
  assert.doesNotMatch(JSON.stringify(db.docs.get("users/alice/currency_events/"+gift.eventId)),/private text/);
  db.docs.set("users/alice/sessions/s_"+now+"_SPEED_DRILL",{...info,durationSeconds:30,timestampMillis:now,epochDay:day});
  assert.equal((await sync()).sparkCoins,112);
  assert.equal((await sync(e)).sparkCoins,112);
});

test("a delayed companion claim credits only the earned bonus, never a later purchase",async t=>{
  let clock=Date.now();t.mock.method(Date,"now",()=>clock);
  for(const prior of [true,false])for(const delayed of [false,true]){
    const {db,sync,gift,day}=rewardFixture();
    const now=clock;
    const info={sessionTimestamp:now,sessionMode:"SPEED_DRILL",mode:"SPEED_DRILL",difficulty:"EASY",elapsedSeconds:30,
      correctCount:10,wrongCount:0,maxCombo:10,mascotId:"mascot_frost_queen"};
    db.docs.set("users/alice/sessions/s_"+now+"_SPEED_DRILL",{...info,durationSeconds:30,timestampMillis:now,epochDay:day});
    const e={...gift,sourceType:"SESSION",sourceId:info.mode,coinsDelta:15,metadataJson:JSON.stringify(info)};
    if(delayed){
      const path="users/alice/sessions/s_"+now+"_SPEED_DRILL";
      const saved=db.docs.get(path);
      db.docs.delete(path);
      assert.equal((await sync(e)).sparkCoins,100);
      db.docs.set(path,saved);
    }
    assert.equal((await sync(e)).sparkCoins,112);
    const key="unlock:"+info.mascotId;
    db.docs.set("users/alice/claimed_rewards/"+key,{userId:"alice",claimKey:key,sourceType:"MASCOT_PURCHASE",claimedAt:now+(prior?-1000:1000)});
    db.docs.get("users/alice").unlockedRewardIds=[info.mascotId];
    clock+=61000;
    assert.equal((await sync()).sparkCoins,prior?115:112);
    assert.equal((await sync(e)).sparkCoins,prior?115:112);
  }
});

test("late fifth level and separate bonus share a single entitlement in either order",async()=>{
  for(const reversed of [true,false]){
    const {db,sync,gift}=rewardFixture({xp:0});
    const events=[{...gift,eventId:"level_five",sourceType:"LEVEL_UP",sourceId:"5",coinsDelta:50,gemsDelta:10},
      {...gift,eventId:"level_five_bonus",sourceType:"LEVEL_UP_BONUS",sourceId:"5",coinsDelta:0,gemsDelta:10}];
    if(reversed)events.reverse();
    const initial=await sync(...events);
    assert.equal(initial.heldGems,20);
    db.docs.get("users/alice").xp=1000;
    for(const call of [[],events]){
      const result=await sync(...call);
      assert.equal(result.sparkCoins,150);
      assert.equal(result.sparkGems,10);
      assert.equal(result.heldGems,0);
    }
  }
});

test("training rechecks cannot use the same solved allowance twice",async()=>{
  const {db,sync,gift}=rewardFixture({totalSolved:0});
  const event={...gift,sourceType:"TRAINING_BONUS",coinsDelta:10,metadataJson:JSON.stringify({solvedCount:10})};
  await sync(event,{...event,eventId:"second_training"});
  db.docs.get("users/alice").totalSolved=10;
  const paid=await sync();
  assert.equal(paid.heldCoins,10);
  assert.equal(paid.sparkCoins,110);
  assert.equal((await sync()).sparkCoins,110);
  assert.equal(db.docs.get("users/alice").trainingSolvedClaimed,10);
});

test("a limited gem receipt completes without a second level claim",async t=>{
  const now=Date.now(),day=Math.floor(now/86400000);
  const {db,sync,gift}=rewardFixture({xp:1000,offlineTransferDay:day,offlineTransferGems:997});
  const e={...gift,sourceType:"LEVEL_UP",sourceId:"5",coinsDelta:50,gemsDelta:10};
  const partial=await sync(e);
  assert.equal(partial.sparkGems,3);
  assert.equal(partial.heldGems,7);
  t.mock.method(Date,"now",()=>now+86400000);
  const full=await sync(e);
  assert.equal(full.heldGems,0);
  assert.equal(full.sparkGems,10);
  assert.equal(full.sparkCoins,150);
  assert.equal(db.docs.get("users/alice").offlineTransferGems,7);
  assert.equal((await sync(e)).sparkGems,10);
});

test("missing evidence backs off to manual review without endlessly scheduling sync",async t=>{
  let now=Date.now();t.mock.method(Date,"now",()=>now);
  const {sync,gift,day}=rewardFixture();
  const first=await sync({...gift,sourceType:"DAILY_MISSION",sourceId:"D_"+day+"_1_solve",coinsDelta:40});
  assert.equal(first.rewardRetryAt,now+60000);
  for(const delay of [300000,1800000,0]){
    now=(await sync()).rewardRetryAt;
    assert.equal((await sync()).rewardRetryAt,delay?now+delay:0);
  }
  assert.equal((await sync()).sparkCoins,100);
});

test("older unresolved records cannot starve a later duplicate or consume its unrelated balance",async()=>{
  const {db,sync,gift,day}=rewardFixture({heldCoins:40});
  const root="users/alice/currency_events/";
  for(let i=0;i<20;i++)db.docs.set(root+"a"+String(i).padStart(2,"0"),{syncStatus:"HELD",direction:"EARN"});
  const key="high_five:"+day;
  db.docs.set(root+gift.eventId,{...gift,userId:"alice",syncStatus:"HELD",claimKey:key,serverCoinsDelta:0,serverGemsDelta:0,
    heldReason:"Duplicate reward claim blocked (HIGH_FIVE)."});
  db.docs.set("users/alice/claimed_rewards/"+key,{userId:"alice",claimKey:key,eventId:"paid_before"});
  assert.equal((await sync()).heldCoins,40);
  assert.equal((await sync()).heldCoins,20);
  assert.equal((await sync()).sparkCoins,100);
});

test("legacy evidence uses inclusive 100 ms and excludes future saves",async()=>{
  for(const delta of [-1,0,5,17,100,101]){
    const heldReason="Session companion bonus did not match unlocked companions.";
    const {db,sync,day,gift}=rewardFixture({heldCoins:15,heldReason});
    const time=gift.createdAtMillis-delta;
    db.docs.set("users/alice/currency_events/"+gift.eventId,{...gift,userId:"alice",coinsDelta:15,
      sourceType:"SESSION",sourceId:"SPEED_DRILL",syncStatus:"HELD",heldReason,serverCoinsDelta:0,serverGemsDelta:0});
    db.docs.set("users/alice/sessions/s_"+time+"_SPEED_DRILL",{timestampMillis:time,mode:"SPEED_DRILL",
      difficulty:"EASY",correctCount:10,wrongCount:0,maxCombo:10,durationSeconds:30,epochDay:day});
    const eligible=delta>=0&&delta<=100;
    assert.equal((await sync()).heldCoins,eligible?0:15);
    assert.equal((await sync()).sparkCoins,eligible?112:100);
  }
});

test("history attributes only settled refund debt and leaves unrelated holds alone",async()=>{
  const {db,sync,gift}=rewardFixture({sparkCoins:0,earnedCoins:0,spentCoins:110,refundDebtCoins:10,heldCoins:15});
  const settled=await sync(gift);
  assert.equal(settled.sparkCoins,10);
  assert.equal(settled.heldCoins,5);
  await sync(gift);
  const result=await db.runTransaction(tx=>receiptMod.history(tx,"alice"));
  assert.equal(result.rows.length,1);
  assert.equal(result.rows[0].coins,20);
  assert.equal(result.rows[0].refundCoins,10);
});

test("reward diagnostics use fixed source names without identifiers and never count retries",async t=>{
  const log=[];
  t.mock.method(console,"info",e=>{if(e?.event==="reward_counts_v1")log.push(e.counts)});
  const {sync,gift}=rewardFixture();
  await sync(gift);
  await sync(gift);
  assert.deepEqual(log,[{"HIGH_FIVE.credited":1}]);
});

test("recipient review retries a dropped connection once, never follows redirects or retries a publish",async()=>{
  const {runInNewContext}=await import("node:vm");
  const code=dashboard.slice(dashboard.indexOf("async function request("),dashboard.indexOf("async function load()"));
  const calls=[];
  const ctx={auth:{currentUser:{getIdToken:async()=>"mock"}},session:"session",navigator:{onLine:true},
    setTimeout:f=>f(),fetch:async(path,options)=>{calls.push({path,options});throw TypeError("Failed to fetch")}};
  const request=runInNewContext(code+"\nrequest",ctx);
  const review={op:"recipients",emails:["a@example.org"]};
  await assert.rejects(request("offer",review),/No gift was sent/);
  assert.equal(calls.length,2);
  assert.ok(calls.every(c=>c.options.redirect==="manual"&&c.path==="/admin/offer"));
  await assert.rejects(request("offer",{op:"finish"}),/before retrying/);
  assert.equal(calls.length,3);
  let attempts=0;
  ctx.fetch=async()=>{if(!attempts++)throw TypeError("offline");return {ok:true,status:200,json:async()=>({count:1})}};
  assert.equal((await request("offer",review)).count,1);
  assert.equal(attempts,2);
  ctx.fetch=async()=>({type:"opaqueredirect",status:0});
  await assert.rejects(request("offer",review),/Cloudflare sign-in required/);
  ctx.fetch=async()=>{ctx.session="different";throw TypeError("offline")};
  await assert.rejects(request("offer",review),/Session changed/);
});

function publicRoom(){
  const {db}=privateRoom();
  const third="public_third";
  db.docs.set("users/"+third,{});
  db.docs.set("device_sessions/"+third,{generation:"3"});
  const ids=roster(privateConfig);
  const call=async(uid,action="state",data={})=>(await rivals(db,ids,uid,{action,...data},false,true)).result;
  async function connect(a,b){
    const first=await call(a),second=await call(b);
    const req=await call(a,"add",{code:second.code});
    const linkId=req.friends.find(f=>f.code===second.code).linkId;
    const reply=await call(b,"accept",{code:first.code,linkId});
    return reply.friends.find(f=>f.code===first.code).linkId;
  }
  const invite=(a,code,linkId)=>call(a,"invite",{code,linkId,mode:"+",level:"Easy"});
  return {db,call,connect,invite,third};
}

test("Public Rivals reserves tester codes, requires consent and removes deleted connections",async()=>{
  const {db,call,connect,third}=publicRoom();
  assert.equal((await call(alice)).code,"123456");
  const lobby=await call(third);
  assert.match(lobby.code,/^[1-9][0-9]{5}$/);
  assert.ok(!["123456","654321"].includes(lobby.code));
  assert.deepEqual(lobby.friends,[]);
  assert.match(lobby.notice,/10 of 10 games left today/);
  assert.equal((await call(third)).code,lobby.code);
  await assert.rejects(call(third,"add",{code:lobby.code}));
  await assert.rejects(call(third,"add",{code:"abcdef"}));
  await connect(third,alice);
  assert.equal((await call(alice)).friends[0].status,"friend");
  await db.runTransaction(tx=>eraseRival(tx,third));
  assert.equal(db.docs.has("rivals_codes/"+lobby.code),false);
  assert.deepEqual((await call(alice)).friends,[]);
});

test("Public Rivals counts both players once on game 10, rejects game 11 across friends and resets at UTC midnight",async t=>{
  let now=86400000+100000;
  t.mock.method(Date,"now",()=>now);
  const {db,call,connect,invite,third}=publicRoom();
  const link=await connect(alice,bob),other=await connect(third,bob);
  const used=uid=>db.docs.get("rivals_directory/"+uid)?.count;
  db.docs.set("rivals_directory/"+bob,{...db.docs.get("rivals_directory/"+bob),day:1,count:9});
  const {id}=await invite(alice,"654321",link);
  await assert.rejects(invite(third,"654321",other));
  await call(bob,"join",{id});
  await call(alice,"ready",{id});
  assert.equal(used(bob),9);
  db.failBeforeCommit=true;
  await assert.rejects(call(bob,"ready",{id}),/interrupted/);
  assert.equal(used(alice),undefined);
  assert.equal((await call(bob,"ready",{id})).phase,"countdown");
  await assert.rejects(call(bob,"ready",{id}));
  assert.equal(used(alice),1);
  assert.equal(used(bob),10);
  assert.equal((await call(bob)).gamesLeft,0);
  assert.equal((await call(alice)).gamesLeft,9);
  await call(alice,"leave",{id});
  await assert.rejects(invite(third,"654321",other),/10 games/);
  await assert.rejects(invite(alice,"654321",link),/10 games/);
  assert.match((await call(bob)).notice,/0 of 10 games left today/);
  now=2*86400000;
  assert.equal((await call(bob)).gamesLeft,10);
  const next=await invite(third,"654321",other);
  await call(bob,"join",{id:next.id});
  await call(bob,"ready",{id:next.id});
  await call(third,"ready",{id:next.id});
  assert.equal(used(bob),1);
  assert.equal(used(third),1);
  now+=100000;
  await settleDueDuels(db,new Map(),false,true);
  assert.equal([...db.docs.keys()].filter(k=>k.startsWith("rivals_matches/")).length,0);
});

test("Public Rivals rechecks both budgets at final readiness and ignores client counters",async()=>{
  const {db,call,connect,invite}=publicRoom();
  const link=await connect(alice,bob);
  const {id}=await invite(alice,"654321",link);
  await call(bob,"join",{id});
  await call(bob,"ready",{id});
  db.docs.set("rivals_directory/"+bob,{...db.docs.get("rivals_directory/"+bob),day:Math.floor(Date.now()/86400000),count:10});
  await assert.rejects(call(alice,"ready",{id,count:0,day:0}),/10 games/);
  assert.equal(db.docs.get("rivals_directory/"+alice).count,undefined);
  await call(alice,"cancel",{id});
});

test("Public lobby batches multiple friends without exposing another player's profile",async()=>{
  const {db,call,connect,third}=publicRoom();
  const fourth="public_fourth";
  db.docs.set("users/"+fourth,{displayName:"Fourth"});
  db.docs.set("device_sessions/"+fourth,{generation:"4"});
  await connect(alice,bob);
  await connect(alice,third);
  await connect(alice,fourth);
  const batches=[];
  const run=db.runTransaction.bind(db);
  db.runTransaction=fn=>run(tx=>{
    const read=tx.getAll.bind(tx);
    const seen=new Set();
    tx.getAll=async(...paths)=>{
      const fresh=paths.filter(p=>!seen.has(p));
      if(fresh.length)batches.push(fresh);
      paths.forEach(p=>seen.add(p));
      return read(...paths);
    };
    tx.get=async path=>(await tx.getAll(path))[0];
    return fn(tx);
  });
  const lobby=await call(alice);
  assert.equal(lobby.friends.length,3);
  assert.equal(lobby.friends.find(f=>f.name==="Fourth").code,db.docs.get("rivals_directory/"+fourth).code);
  assert.ok(batches.length<=4,"lobby reads must not grow one round trip per friend");
  db.docs.set("users/"+third,{deletingAccount:true});
  assert.equal((await call(alice)).friends.length,2);
});

test("Rivals invite, join and final ready share guard snapshots without carrying reads across transactions",async()=>{
  const {initialRivalsPaths}=await import(path.join(outDir,"rivals.js"));
  const {db,connect}=publicRoom();
  const linkId=await connect(alice,bob);
  const ids=roster(privateConfig);
  const guarded=async(uid,action,extra)=>{
    const limited=action!=="ready";
    const makeTx=async(rateCheck)=>{
      const reads=[];
      const tx=new firestoreMod.FirestoreTx({batchGet:paths=>{
        reads.push(paths);
        return db.batchGet(paths);
      }},"isolated");
      await tx.getAll(...initialRivalsPaths(uid,action,rateCheck,limited,limited));
      await tx.get("device_sessions/"+uid);
      if(limited){
        await tx.get("users/"+uid+"/admin_support/restrictions");
        await tx.get("live_config/emergency");
      }
      return {reads,tx};
    };
    const rate=await makeTx(true);
    await rate.tx.getAll("users/"+uid,"users/"+uid+"/rate_limits/"+(action==="invite"?"rivals":"rivalControls"));
    assert.equal(rate.reads.length,1);
    const {reads,tx}=await makeTx(false);
    const service={runTransaction:fn=>db.runTransaction(write=>fn({...write,get:tx.get.bind(tx),getAll:tx.getAll.bind(tx)}))};
    const reply=await rivals(service,ids,uid,{action,...extra},false,true);
    assert.equal(reads.length,2,action);
    return reply.result;
  };
  const {id}=await guarded(alice,"invite",{linkId,code:"654321",mode:"+",level:"Easy"});
  await guarded(bob,"join",{id});
  await guarded(alice,"ready",{id});
  assert.equal((await guarded(bob,"ready",{id})).phase,"countdown");
  assert.equal(db.docs.get("rivals_directory/"+alice).count,1);
  assert.equal(db.docs.get("rivals_directory/"+bob).count,1);
});

test("Public live refresh reuses the device guard and validates the hinted peer in two batches",async()=>{
  const {initialRivalsPaths}=await import(path.join(outDir,"rivals.js"));
  const {db,call,connect,invite,third}=publicRoom();
  const link=await connect(alice,bob);
  await connect(alice,third);
  const {id}=await invite(alice,"654321",link);
  await call(bob,"join",{id});
  await call(alice,"ready",{id});
  await call(bob,"ready",{id});
  const batches=[];
  const service={runTransaction:async fn=>{
    const tx=new firestoreMod.FirestoreTx({batchGet:paths=>{
      batches.push(paths);
      return db.batchGet(paths);
    }},"isolated");
    await tx.getAll(...initialRivalsPaths(alice,"state",false,false,false,true));
    return fn(tx);
  }};
  for(const frame of [{},{frameId:id,frameCode:"654321",frameLink:link}]){
    batches.length=0;
    const {result}=await rivals(service,roster(privateConfig),alice,
      {action:"state",liveId:id,liveCode:"654321",...frame},false,true);
    assert.equal(result.liveOnly,true);
    assert.equal(batches.length,2);
    assert.ok(!batches.flat().some(p=>/^rivals_(devices|invites)\//.test(p)));
    assert.ok(batches.flat().includes("device_sessions/"+bob));
  }
});

test("Rivals starts with a guarded batch and retries with fresh snapshots after contention",async t=>{
  const calls=[];
  let n=0,changed=false,partial=false;
  t.mock.method(globalThis,"fetch",async (url,options)=>{
    const method=String(url).split(":").at(-1);
    const body=JSON.parse(options.body);
    calls.push(method);
    if(method==="batchGet"){
      assert.deepEqual(body.newTransaction,{readWrite:{}});
      const [session,account]=body.documents;
      const rows=[{transaction:"tx"+(++n)},{missing:account}];
      if(!partial)rows.push({found:{name:session,fields:{generation:{stringValue:changed?"changed":"ok"+n}}}});
      return Response.json(rows);
    }
    assert.equal(body.transaction,"tx"+n);
    if(method==="commit"&&n===1)return Response.json({error:{status:"ABORTED"}},{status:409});
    assert.ok(["commit","rollback"].includes(method));
    return Response.json({});
  });
  const db=new firestoreMod.FirestoreRestClient("p","d",async()=>"token",async tx=>{
    if((await tx.get("device_sessions/a")).data().generation==="changed")throw Error("stale session");
  });
  db.startWithReads(()=>["device_sessions/a","users/a"]);
  const run=()=>db.runTransaction(async tx=>(await tx.get("device_sessions/a")).data().generation);
  assert.equal(await run(),"ok2");
  assert.deepEqual(calls,["batchGet","commit","batchGet","commit"]);
  changed=true;
  await assert.rejects(run(),/stale session/);
  partial=true;
  await assert.rejects(run(),/Incomplete database batch/);
  assert.deepEqual(calls.slice(-4),["batchGet","rollback","batchGet","rollback"]);
});

test("Public final frame batches receipts with history and both players receive the same settlement once",async t=>{
  const {initialRivalsPaths}=await import(path.join(outDir,"rivals.js"));
  let now=Date.parse("2026-12-27T06:00:00Z");
  t.mock.method(Date,"now",()=>now);
  const {db,connect,invite}=publicRoom();
  await connect(alice,bob).then(async link=>{
    const {id}=await invite(alice,"654321",link);
    const ids=roster(privateConfig);
    const call=async(uid,action,extra={})=>(await rivals(db,ids,uid,{action,id,rewardVersion:1,...extra},true,true)).result;
    await call(bob,"join");
    await call(alice,"ready");
    await call(bob,"ready");
    now+=6500;
    const answers=(await call(alice,"state")).questions.map(x=>x.question.split(" + ").map(Number).reduce((a,b)=>a+b));
    for(const uid of [alice,bob])await call(uid,"answer",{index:0,answers});
    now+=61000;
    for(const uid of [alice,bob]){
      const batches=[];
      const service={runTransaction:fn=>db.runTransaction(async writes=>{
        const tx=new firestoreMod.FirestoreTx({batchGet:paths=>{
          batches.push(paths);
          return db.batchGet(paths);
        }},"isolated");
        await tx.getAll(...initialRivalsPaths(uid,"state",false,false,false,true));
        return fn({...writes,get:tx.get.bind(tx),getAll:tx.getAll.bind(tx)});
      })};
      const {result}=await rivals(service,ids,uid,{action:"state",liveId:id,rewardVersion:1},true,true);
      assert.equal(result.phase,"result");
      assert.equal(result.reason,"earned");
      assert.equal(result.review.length,4);
      assert.equal(batches.length,3);
      assert.equal(batches[2].filter(x=>x.includes("/currency_events/")).length,uid===alice?2:0);
      assert.ok(batches[2].some(p=>p.startsWith("rivals_history/")));
    }
    assert.equal([...db.docs.keys()].filter(k=>k.includes("/currency_events/")).length,2);
    for(const uid of [alice,bob])assert.equal(db.docs.get("users/"+uid).rivalCount,1);
  });
});

test("Public invite, join and ready use one transaction each and keep rejected attempts rate limited",async()=>{
  const {db,connect}=publicRoom();
  const linkId=await connect(alice,bob);
  let transactions=0;
  const run=db.runTransaction.bind(db);
  db.runTransaction=fn=>{transactions++;return run(fn)};
  const call=async(uid,action,args)=>rivals(db,roster(privateConfig),uid,{action,...args},false,true,
    tx=>workerMod.chargeRequest(tx,uid,action==="invite"?"rivals":"rivalControls",action==="invite"?6:45,60000));
  const config={linkId,code:"654321",mode:"+",level:"Easy"};
  const {result:{id}}=await call(alice,"invite",config);
  await call(bob,"join",{id});
  await call(alice,"ready",{id});
  db.failBeforeCommit=true;
  await assert.rejects(call(bob,"ready",{id}),/interrupted/);
  assert.equal(db.docs.get("users/"+bob+"/rate_limits/rivalControls").count,1);
  assert.equal(db.docs.get("rivals_directory/"+bob).count,undefined);
  assert.equal((await call(bob,"ready",{id})).result.phase,"countdown");
  assert.equal(transactions,5);
  for(let i=0;i<5;i++)await assert.rejects(call(alice,"invite",config),e=>e.code==="failed-precondition");
  await assert.rejects(call(alice,"invite",config),e=>e.code==="resource-exhausted");
  assert.equal(db.docs.get("rivals_directory/"+alice).count,1);
  assert.equal(db.docs.get("users/"+alice+"/rate_limits/rivals").count,6);
});

test("Rivals timings use fixed action names and no user payloads",async t=>{
  const events=[];
  for(const level of ["info","warn","error"])t.mock.method(console,level,e=>events.push(e));
  t.mock.method(Math,"random",()=>0);
  const usage={transactions:1,dbMs:115,commitMs:27,aborts:0,requests:3};
  for(const action of ["invite","join","ready","answer","state","SECRET"])
    await workerMod.observeRequest("rivals",async()=>new Response(),{action,usage});
  await workerMod.observeRequest("rivals",async()=>new Response(),{action:"answer",result:true,usage});
  assert.deepEqual(events.map(e=>e.stage),["invite","join","ready","answer","state","other","result"]);
  assert.ok(events.every(e=>e.dbMs===115&&e.commitMs===27&&e.dbRequests===3));
  assert.ok(!JSON.stringify(events).includes("SECRET"));
});

test("Two finishing phones converge after a conflicting settlement without paying twice",async t=>{
  let now=Date.parse("2026-12-27T06:00:00Z");
  t.mock.method(Date,"now",()=>now);
  const {db,connect,invite}=publicRoom();
  const link=await connect(alice,bob);
  const {id}=await invite(alice,"654321",link);
  const play=async(uid,action,extra={})=>(await rivals(db,roster(privateConfig),uid,{action,id,rewardVersion:1,...extra},true,true)).result;
  await play(bob,"join");
  await play(alice,"ready");
  await play(bob,"ready");
  now+=6500;
  const answers=(await play(alice,"state")).questions.map(q=>q.question.split(" + ").map(Number).reduce((a,b)=>a+b));
  for(const uid of [alice,bob])await play(uid,"answer",{answers,index:0});
  now+=61000;
  const args={liveId:id,foreground:true};
  const run=db.runTransaction.bind(db);
  let second;
  db.runTransaction=async(fn,options)=>{
    assert.equal(options.contentionBackoff,true);
    db.runTransaction=run;
    // Let the second phone win after the first has buffered its writes.
    return run(async tx=>{
      await fn(tx);
      tx.getPendingWrites().length=0;
      second=await play(bob,"state",args);
      return run(fn);
    });
  };
  const first=await play(alice,"state",args);
  for(const result of [first,second]){
    assert.equal(result.phase,"result");
    assert.equal(result.reason,"earned");
    assert.equal(result.id,id);
  }
  for(const uid of [alice,bob])assert.equal(db.docs.get("users/"+uid).rivalCount,1);
  assert.equal([...db.docs.entries()].find(([key])=>key.startsWith("rivals_history/"))[1].games.length,1);
});

test("Room negotiation, legacy fallback, transaction boundaries and Firestore budget",async t=>{
  let now=86400000;
  t.mock.method(Date,"now",()=>now);
  for(const modern of [true,false]){
    const {db,connect}=publicRoom();
    const linkId=await connect(alice,bob);
    const run=db.runTransaction.bind(db);
    let reads=0,writes=0,requests=0;
    db.runTransaction=fn=>run(async tx=>{
      const paths=new Set();
      const value=await fn({...tx,
        get:async path=>{paths.add(path);return tx.get(path);},
        getAll:async(...keys)=>{keys.forEach(k=>paths.add(k));return tx.getAll(...keys);}
      });
      reads+=paths.size;
      writes+=tx.getPendingWrites().length;
      return value;
    });
    const rooms={idFromName:name=>name,get:()=>({fetch:async(url,{headers})=>{
      requests++;
      const {game,data}=JSON.parse(decodeURIComponent(headers.get("X-Room")));
      assert.equal(game.sessions,undefined);
      assert.equal(game.participants,undefined);
      if(data.action==="snapshot")return Response.json(game.runs.map(r=>({...r,answers:[1],score:2})));
      return Response.json({roomV1:true,liveOnly:true,id:game.id,phase:"countdown",remaining:5000});
    }})};
    const call=async(uid,action,extra={})=>(await rivals(db,roster(privateConfig),uid,
      {action,...extra,roomVersion:uid===alice||modern?1:0},false,true,undefined,{rooms,enabled:true})).result;
    const {id}=await call(alice,"invite",{linkId,code:"654321",mode:"+",level:"Easy"});
    await call(bob,"join",{id});
    await call(bob,"ready",{id});
    db.failBeforeCommit=true;
    await assert.rejects(call(alice,"ready",{id}),/interrupted/);
    assert.equal(requests,0);
    reads=0;writes=0;
    const started=await call(alice,"ready",{id});
    assert.equal(!!started.roomV1,modern);
    assert.equal(requests,modern?1:0);
    const second=await call(bob,"state");
    assert.equal(!!second.roomV1,modern);
    now+=66000;
    const result=await call(alice,"state");
    assert.equal(result.phase,"result");
    assert.equal(result.score,modern?2:0);
    assert.equal((await call(bob,"state")).phase,"result");
    if(modern)t.diagnostic("Firestore lower bound for final ready, second player state and two results: "+reads+" lookups, "+writes+" writes");
  }
});

test("Public XP-only results credit XP once, preserve balances and pay no coins",async t=>{
  let now=86400000+2000;
  t.mock.method(Date,"now",()=>now);
  const {db,connect}=publicRoom();
  const linkId=await connect(alice,bob);
  const call=async(uid,action,extra={})=>(await rivals(db,roster(privateConfig),uid,
    {action,...extra,rewardVersion:1},true,true)).result;
  const {id}=await call(alice,"invite",{linkId,code:"654321",mode:"+",level:"Easy"});
  await call(bob,"join",{id});
  await call(bob,"ready",{id});
  assert.equal((await call(alice,"ready",{id})).xpOnly,true);
  now+=6000;
  const g=[...db.docs.entries()].find(([key])=>key.startsWith("rivals_matches/"))[1];
  for(const uid of [alice,bob]){
    await call(uid,"answer",{id,index:0,answers:[0,1,2].map(n=>puzzle(g,n).answer)});
  }
  now+=65000;
  const result=await call(alice,"state");
  assert.equal(result.xp,30);assert.equal(result.coins,0);
  await call(bob,"state");
  for(const uid of [alice,bob]){
    const p=db.docs.get("users/"+uid);
    assert.equal(p.xp,30);
    assert.equal(p.earnedCoins,undefined);
    assert.equal(db.docs.get("users/"+uid+"/currency_events/rival_"+id).coinsDelta,0);
  }
});

test("Entry quotes belong to the player; rejected, repeated and refunded starts are atomic",async t=>{
  let now=86400000+3000;
  t.mock.method(Date,"now",()=>now);
  for(const outcome of ["countdown","quit","payerQuit","finish","failedRoom"]){
    const {db,connect}=publicRoom();
    const linkId=await connect(alice,bob);
    const dir=id=>"rivals_directory/"+id;
    const used=id=>db.docs.get(dir(id)).count;
    const balance=id=>db.docs.get("users/"+id).sparkCoins;
    const rooms={idFromName:x=>x,get:()=>({fetch:async()=>new Response(null,{status:410})})};
    const call=async(uid,action,extra={})=>(await rivals(db,roster(privateConfig),uid,
      {action,...extra,roomVersion:1},true,true,undefined,{paid:true,enabled:outcome==="failedRoom",rooms})).result;
    for(const [user,count] of [[alice,5],[bob,4]]){
      db.docs.set(dir(user),{...db.docs.get(dir(user)),day:1,count});
      db.docs.set("users/"+user,{sparkCoins:100});
    }
    const {id}=await call(alice,"invite",{linkId,code:"654321",mode:"+",level:"Easy"});
    assert.equal((await call(bob,"join",{id})).entryFee,0);
    assert.equal((await call(alice,"state")).entryFee,50);
    await assert.rejects(call(alice,"ready",{id}),/price/);
    await assert.rejects(call(alice,"ready",{id,entryFee:0,entryVersion:1}),/price/);
    await call(alice,"ready",{id,entryFee:50,entryVersion:1});
    db.docs.set("users/"+alice,{sparkCoins:30,spentCoins:70});
    await assert.rejects(call(bob,"ready",{id}),/50 available/);
    assert.deepEqual([balance(alice),used(alice),used(bob)],[30,5,4]);
    db.docs.set("users/"+alice,{sparkCoins:100});
    db.failBeforeCommit=true;
    await assert.rejects(call(bob,"ready",{id}),/interrupted/);
    assert.deepEqual([balance(alice),used(alice),used(bob)],[100,5,4]);
    if(outcome==="failedRoom")await assert.rejects(call(bob,"ready",{id}));
    else await call(bob,"ready",{id});
    await assert.rejects(call(bob,"ready",{id}));
    assert.deepEqual([balance(alice),balance(bob),used(alice),used(bob)],[50,100,6,5]);
    if(outcome==="countdown")await call(alice,"leave",{id});
    if(outcome==="quit"){now+=7000;await call(bob,"leave",{id});}
    if(outcome==="payerQuit"){now+=7000;await call(alice,"leave",{id});}
    now+=70000;
    await settleDueDuels(db,new Map(),true,true,rooms);
    await settleDueDuels(db,new Map(),true,true,rooms);
    const both=outcome==="countdown"||outcome==="failedRoom";
    const refunded=both||outcome==="quit";
    assert.deepEqual([balance(alice),balance(bob),used(alice),used(bob)],
      [refunded?100:50,100,refunded?5:6,both||outcome==="payerQuit"?4:5]);
    assert.equal(db.docs.get("users/"+alice+"/currency_events/rival_entry_"+id).syncStatus,
      refunded?"REVERTED":"ACCEPTED");
  }
});

test("Focused public duel from invite through settlement, no unrelated roster reads or cross-link reuse",async t=>{
  let now=86_400_000;
  t.mock.method(Date,"now",()=>now);
  for(const compact of [false,true]){
    const {db,connect,third}=publicRoom();
    const linkId=await connect(alice,bob);
    await connect(alice,third);
    const run=db.runTransaction.bind(db);
    const counts=[];
    let writes=0;
    const paths=new Set();
    db.runTransaction=fn=>run(async tx=>{
      paths.clear();
      const result=await fn({...tx,get:async k=>{paths.add(k);return tx.get(k);},
        getAll:async(...keys)=>{keys.forEach(k=>paths.add(k));return tx.getAll(...keys);}});
      counts.push(paths.size);writes+=tx.getPendingWrites().length;
      return result;
    });
    let id;
    const call=async(uid,action,extra={})=>{
      const hint=compact&&id?{frameId:id,frameLink:linkId,frameCode:uid===alice?"654321":"123456"}:{};
      const result=(await rivals(db,roster(privateConfig),uid,{rewardVersion:1,
        action,id,...hint,...extra},true,true,undefined,{paid:true})).result;
      if(compact && hint.frameId && !extra.frameLink){
        assert.equal(result.frameOnly,true);
        assert.equal(result.friends,undefined);
        assert.equal(paths.has("rivals_devices/"+uid),false);
        assert.equal(paths.has("users/"+third),false);
      }
      return result;
    };
    const invited=await call(alice,"invite",{linkId,code:"654321",mode:"+",level:"Easy",focusInvite:compact});
    assert.equal(!!invited.inviteOnly,compact);
    if(compact)assert.equal(paths.has("users/"+third),false);
    id=invited.id;
    assert.equal((await call(bob,"join")).phase,"ready");
    await call(bob,"ready");
    assert.equal((await call(alice,"ready")).phase,"countdown");
    assert.equal((await call(bob,"state")).phase,"countdown");
    now+=66000;
    const result=await call(alice,"state");
    assert.equal(result.phase,"result");
    assert.equal((await call(bob,"state")).phase,"result");
    t.diagnostic(JSON.stringify({compact,counts,lookups:counts.reduce((a,b)=>a+b,0),writes}));
    if(compact){
      assert.ok(counts.slice(3).reduce((a,b)=>a+b,0)<40);
      const stale=await call(bob,"state",{frameLink:"stale"});
      assert.ok(stale.friends);
      assert.equal(stale.frameOnly,undefined);
    }
  }
});

test("Public room budget includes limits, two sockets, renewal, XP and settlement", async t=>{
  for(const paidPlayers of [0,1,2]){
  let now=86400000+1000;
  const clock=t.mock.method(Date,"now",()=>now);
  const {db,connect}=publicRoom();
  const linkId=await connect(alice,bob);
  for(const uid of [alice,bob].slice(0,paidPlayers)){
    const path="rivals_directory/"+uid;
    db.docs.set(path,{...db.docs.get(path),day:1,count:5});
    db.docs.set("users/"+uid,{sparkCoins:100});
  }
  const run=db.runTransaction.bind(db);
  const totals={};
  let stage="",actor="";
  db.runTransaction=fn=>run(async tx=>{
    const keys=new Set();
    let deletes=0;
    const instrumented={...tx,delete:k=>{deletes++;tx.delete(k);},
      get:async k=>{keys.add(k);return tx.get(k);},
      getAll:async(...ks)=>{ks.forEach(k=>keys.add(k));return tx.getAll(...ks);}
    };
    await instrumented.get("device_sessions/"+actor);
    if(["invite","join"].includes(stage)){
      await instrumented.get("users/"+actor+"/admin_support/restrictions");
      await instrumented.get("live_config/emergency");
    }
    const result=await fn(instrumented);
    const bucket=totals[stage]??={lookups:0,writes:0,deletes:0};
    bucket.lookups+=keys.size;bucket.writes+=tx.getPendingWrites().length-deletes;bucket.deletes+=deletes;
    return result;
  });
  const rooms={idFromName:k=>k,get:()=>({fetch:async(url,{headers})=>{
    const {data,game}=JSON.parse(decodeURIComponent(headers.get("X-Room")));
    if(data.action==="connect")return {status:101};
    if(data.action==="snapshot")return Response.json([0,1].map(()=>({
      answers:[0,1,2].map(i=>puzzle(game,i).answer),score:6,last:now-1
    })));
    return Response.json({socketPass:data.action==="admit"?"issued":undefined,roomV1:true,liveOnly:true,id:game.id,phase:"countdown",remaining:5000});
  }})};
  let id;
  async function call(uid,label,extra={}){
    stage=label;actor=uid;
    const upgrade=label==="connect" || label==="renew";
    const action=upgrade||label==="result"||label==="incoming"?"state":label;
    const code=uid===alice?"654321":"123456";
    const data={action,entryVersion:1,entryFee:[alice,bob].slice(0,paidPlayers).includes(uid)?50:0,foreground:true,roomVersion:1,rewardVersion:1,id,...extra};
    if(id && !upgrade && label!=="incoming")Object.assign(data,{frameCode:code,frameId:id,frameLink:linkId});
    if(upgrade||label==="result")Object.assign(data,{liveId:id,liveCode:code});
    const charge=["invite","join","ready"].includes(action)?
      tx=>workerMod.chargeRequest(tx,uid,action==="invite"?"rivals":"rivalControls",action==="invite"?6:45,60000):undefined;
    const response=await rivals(db,roster(privateConfig),uid,data,true,true,charge,{binding:uid,rooms,enabled:true,paid:true,upgrade});
    if(upgrade)assert.equal(response.socket.status,101);
    return response.result;
  }
  id=(await call(alice,"invite",{readyWithAction:paidPlayers===0,focusInvite:true,linkId,code:"654321",mode:"+",level:"Easy"})).id;
  assert.equal((await call(bob,"incoming")).phase,"invited");
  const joined=await call(bob,"join",{readyWithAction:paidPlayers<2});
  if(paidPlayers===0){
    assert.equal(joined.socketPass,"issued");
    assert.equal((await call(alice,"state")).socketPass,"issued");
  }else{
    if(paidPlayers===2)await call(bob,"ready");
    assert.equal((await call(alice,"ready")).socketPass,"issued");
    assert.equal((await call(bob,"state")).socketPass,"issued");
  }
  // Successful one-use admission is tested against real sockets in rooms.test.mjs.
  // Missed admission falls back to the same reads as a renewal.
  now+=32000;
  for(const who of [alice,bob])await call(who,"renew");
  now+=34000;
  for(const who of [alice,bob]){
    const result=await call(who,"result");
    assert.equal(result.phase,"result");assert.equal(result.xp,30);assert.equal(result.coins,0);
  }
  const lookups=Object.values(totals).reduce((sum,b)=>sum+b.lookups,0);
  const writes=Object.values(totals).reduce((sum,b)=>sum+b.writes,0);
  const deletes=Object.values(totals).reduce((sum,b)=>sum+b.deletes,0);
  t.diagnostic(JSON.stringify({fullSession:totals,paidPlayers,lookups,writes,deletes}));
  assert.equal(totals.result.writes,6);
  assert.equal(deletes,2);
  assert.ok(lookups<=[85,95,104][paidPlayers]);
  clock.mock.restore();
  }
});

test("Combined free taps never authorize a charge and expire after twelve seconds",async t=>{
  let now=86400000+20000;
  t.mock.method(Date,"now",()=>now);
  for(const stale of [true,false]){
    const {db,connect}=publicRoom();
    const linkId=await connect(alice,bob);
    const dir="rivals_directory/"+alice;
    if(stale)db.docs.set(dir,{...db.docs.get(dir),day:1,count:5});
    const call=async(uid,action,extra)=>(await rivals(db,roster(privateConfig),uid,
      {action,roomVersion:1,readyWithAction:true,entryVersion:1,entryFee:0,...extra},true,true,
      undefined,{rooms:{},enabled:true,paid:true})).result;
    const invite=await call(alice,"invite",{linkId,code:"654321",mode:"+",level:"Easy"});
    assert.equal(invite.ready,!stale);
    if(!stale)now+=12001;
    const join=await call(bob,"join",{id:invite.id});
    assert.equal(join.phase,"ready");
    assert.equal(join.peerReady,false);
    assert.equal(db.docs.get(dir).count,stale?5:undefined);
    assert.equal(db.docs.get("users/"+alice).spentCoins,undefined);
  }
});

test("Durable lobby budgets include cold registration, warm game, renewal, and both receipts", async t=>{
  const {registerLobby,lobbyAction,finishLobby,shareReceipt}=await import(path.join(outDir,"lobbyBridge.js"));
  const {routeLobby}=await import(path.join(outDir,"rivalLobbyRoom.js"));
  const day={games:0,lookups:0,writes:0,deletes:0};
  for(let scenario=-4;scenario<100;scenario++){
  const series=scenario>=0;
  let paidPlayers=series?0:scenario===-4?2:-scenario-1;
  let now=86400000+1000;
  const clock=t.mock.method(Date,"now",()=>now);
  const {db,connect}=publicRoom();
  const linkId=await connect(alice,bob);
  for(const uid of [alice,bob].slice(0,paidPlayers)){
    const path="rivals_directory/"+uid;
    db.docs.set(path,{...db.docs.get(path),day:1,count:5});
    db.docs.set("users/"+uid,{sparkCoins:100});
  }
  const run=db.runTransaction.bind(db);
  const totals={};
  let stage="",actor="";
  db.runTransaction=fn=>run(async tx=>{
    const keys=new Set();
    let deletes=0;
    const instrumented={...tx,delete:k=>{deletes++;tx.delete(k);},
      get:async k=>{keys.add(k);return tx.get(k);},
      getAll:async(...ks)=>{ks.forEach(k=>keys.add(k));return tx.getAll(...ks);}
    };
    await instrumented.get("device_sessions/"+actor);
    if(["invite","join"].includes(stage)){
      await instrumented.get("users/"+actor+"/admin_support/restrictions");
      await instrumented.get("live_config/emergency");
    }
    const result=await fn(instrumented);
    const bucket=totals[stage]??={lookups:0,writes:0,deletes:0};
    bucket.lookups+=keys.size;bucket.writes+=tx.getPendingWrites().length-deletes;bucket.deletes+=deletes;
    return result;
  });
  const map=new Map();
  const storage={get:async k=>structuredClone(map.get(k)),put:async(k,v)=>map.set(k,structuredClone(v))};
  const rooms={idFromName:k=>k,get:()=>({fetch:async(url,{headers,body})=>{
    if(body)return Response.json(await routeLobby(storage,JSON.parse(body),now));
    const {data,game}=JSON.parse(decodeURIComponent(headers.get("X-Room")));
    if(data.action==="connect")return {status:101};
    if(data.action==="snapshot")return Response.json([0,1].map(()=>({
      answers:[0,1,2].map(i=>puzzle(game,i).answer),score:6,last:now-1
    })));
    return Response.json({socketPass:data.action==="admit"?"issued":undefined,roomV1:true,liveOnly:true,id:game.id,phase:"countdown",remaining:5000});
  }})};
  let id;
  async function call(uid,label,extra={}){
    stage=label;actor=uid;
    const upgrade=label==="connect";
    const renewing=label==="renew";
    const action=upgrade||renewing||label==="result"||label==="incoming"?"state":label;
    const code=uid===alice?"654321":"123456";
    const data={action,entryVersion:1,entryFee:[alice,bob].slice(0,paidPlayers).includes(uid)?50:0,foreground:true,roomVersion:1,rewardVersion:1,id,...extra};
    if(id && !upgrade && label!=="incoming")Object.assign(data,{frameCode:code,frameId:id,frameLink:linkId});
    if(renewing)data.renewSocket=true;
    if(upgrade||renewing||label==="result")Object.assign(data,{liveId:id,liveCode:code});
    const c={rooms,uid,binding:uid,paid:true,rewards:true,limits:true,emergency:true};
    if(label==="result"){
      const saved=await finishLobby(c,id);
      if(saved)return saved;
    }
    if(!upgrade && !renewing && label!=="result"){
      const frame=await lobbyAction(c,db,{...data,lobbyOpen:true});
      assert.ok(frame,"expected lobby reply for "+label);
      return frame;
    }
    const charge=["invite","join","ready"].includes(action)?
      tx=>workerMod.chargeRequest(tx,uid,action==="invite"?"rivals":"rivalControls",action==="invite"?6:45,60000):undefined;
    const response=await rivals(db,roster(privateConfig),uid,data,true,true,charge,{onReceipt:(self,r)=>shareReceipt(c,self,r),binding:uid,rooms,enabled:true,paid:true,upgrade});
    if(upgrade)assert.equal(response.socket.status,101);
    if(renewing)assert.equal(response.result.socketPass,"issued");
    return response.result;
  }
  for(const uid of [alice,bob]){
    actor=uid;stage="cold";
    const lobby=(await rivals(db,roster(privateConfig),uid,{action:"state",foreground:true,lobbyOpen:true,
      roomVersion:1,rewardVersion:1},true,true,undefined,{rooms,enabled:true,paid:true})).result;
    await registerLobby({rooms,uid,binding:uid,paid:true,rewards:true,limits:true,emergency:true},
      db.docs.get("device_sessions/"+uid).generation,lobby);
    assert.equal(lobby.lobbyV1,true);
  }
  const cold=totals.cold;delete totals.cold;
  if(series){
    for(const uid of [alice,bob])db.docs.set("users/"+uid,{sparkCoins:350,earnedCoins:250});
    for(const k of Object.keys(cold))day[k]+=cold[k];
  }
  for(let round=0;round<(series?10:1);round++){
  if(series)paidPlayers=round<5?0:2;
  id=undefined;
  assert.equal((await call(alice,"state")).idleLobby,true);
  id=(await call(alice,"invite",{readyWithAction:paidPlayers===0,focusInvite:true,linkId,code:"654321",mode:"+",level:"Easy"})).id;
  assert.equal((await call(bob,"incoming")).phase,"invited");
  if(scenario===-4){
    await call(bob,"join");
    await call(bob,"ready");
    db.docs.set("device_sessions/"+bob,{generation:"replaced"});
    await assert.rejects(call(alice,"ready"));
    assert.equal(db.docs.get("users/"+alice).sparkCoins,100);
    assert.equal(db.docs.get("users/"+bob).sparkCoins,100);
    assert.equal(db.docs.get("rivals_directory/"+alice).count,5);
    break;
  }
  const joined=await call(bob,"join",{readyWithAction:paidPlayers<2});
  if(paidPlayers===0){
    assert.equal(joined.socketPass,"issued");
    assert.equal((await call(alice,"state")).socketPass,"issued");
  }else{
    if(paidPlayers===2)await call(bob,"ready");
    assert.equal((await call(alice,"ready")).socketPass,"issued");
    assert.equal((await call(bob,"state")).socketPass,"issued");
  }
  // Successful one-use admission is tested against real sockets in rooms.test.mjs.
  // Missed admission falls back to the same reads as a renewal.
  now+=32000;
  for(const who of [alice,bob])await call(who,"renew");
  now+=34000;
  for(const who of [alice,bob]){
    const result=await call(who,"result");
    assert.equal(result.phase,"result");assert.equal(result.xp,round===0?30:10);assert.equal(result.coins,0);
  }
  const lookups=Object.values(totals).reduce((sum,b)=>sum+b.lookups,0);
  const writes=Object.values(totals).reduce((sum,b)=>sum+b.writes,0);
  const deletes=Object.values(totals).reduce((sum,b)=>sum+b.deletes,0);
  if(!series)t.diagnostic(JSON.stringify({durableLobby:totals,cold,paidPlayers,lookups,writes,deletes}));
  assert.equal(totals.result.writes,6);
  assert.equal(deletes,1);
  assert.ok(lookups<=38);
  assert.equal(totals.result.lookups,12);
  if(series){
    day.games++;day.lookups+=lookups;day.writes+=writes;day.deletes+=deletes;
    for(const k of Object.keys(totals))delete totals[k];
    for(const uid of [alice,bob]){
      assert.equal(db.docs.get("rivals_directory/"+uid).count,round+1);
      assert.equal(db.docs.get("users/"+uid).sparkCoins,350-50*Math.max(0,round-4));
    }
    now+=3000;
    continue;
  }
  id=undefined;
  assert.equal((await call(bob,"state")).idleLobby,true);
  id=(await call(alice,"invite",{linkId,code:"654321",mode:"+",level:"Easy"})).id;
  assert.equal((await call(bob,"incoming")).phase,"invited");
  assert.equal((await call(bob,"cancel")).lobbyCancelled,true);
  }
  clock.mock.restore();
  }
  t.diagnostic(JSON.stringify({lobbyDay:day}));
  assert.equal(day.games,1000);
  assert.ok(day.lookups<=41000 && day.writes<=12000 && day.deletes===1000);
});

test("Closed public lobby checks every pair and presence without loading peer profiles",async()=>{
  const {call,db,connect,invite,third}=publicRoom();
  const link=await connect(alice,bob);
  await connect(alice,third);
  const lobby=await call(alice);
  const hint={action:"state",foreground:true,lobbyOpen:false,idleAlerts:false,
    idleLinks:lobby.friends.map(f=>({id:f.linkId,muted:f.muted}))};
  const batches=[];
  const service={runTransaction:async fn=>{
    const tx=new firestoreMod.FirestoreTx({
      docResourceName:p=>p,
      batchGet:paths=>{ batches.push(paths); return db.batchGet(paths); }
    },"idle");
    const response=await fn(tx);
    assert.deepEqual(tx.getPendingWrites().map(w=>w.update?.name),["rivals_players/"+alice]);
    return response;
  }};
  const {result}=await rivals(service,roster(privateConfig),alice,hint,false,true);
  assert.deepEqual(result,{enabled:true,quietContacts:true});
  assert.equal(batches.flat().length,15);
  assert.equal(batches.length,2);
  assert.ok(!batches.flat().includes("rivals_players/"+bob));
  assert.equal((await call(alice,"state",hint)).quietContacts,true);
  assert.ok(db.docs.get("rivals_players/"+alice).seen>0);
  for(const change of [{lobbyOpen:true},{forceRefresh:true},{idleLinks:[]},{idleAlerts:true}]){
    assert.equal((await call(alice,"state",{...hint,...change})).friends.length,2);
  }
  db.docs.delete("device_sessions/"+bob);
  assert.equal((await call(alice,"state",hint)).friends.length,1);
  db.docs.set("device_sessions/"+bob,{generation:"2"});
  const {id}=await invite(bob,"123456",link);
  const incoming=await call(alice,"state",hint);
  assert.equal(incoming.phase,"invited");
  assert.equal(incoming.id,id);
});

test("Closed lobby falls back for new requests and removed friendships",async()=>{
  const {call,connect,third}=publicRoom();
  const link=await connect(alice,bob);
  const hint={foreground:true,lobbyOpen:false,idleAlerts:false,idleLinks:[{id:link,muted:false}]};
  assert.equal((await call(alice,"state",hint)).quietContacts,true);
  await call(third,"add",{code:"123456"});
  assert.ok((await call(alice,"state",hint)).friends.some(f=>f.status==="received"));
  await call(bob,"unfriend",{code:"123456",linkId:link});
  assert.ok(!(await call(alice,"state",hint)).friends.some(f=>f.linkId===link));
});

test("Freya requires 15 consecutive activity receipts and pays exactly one lifetime reward", async () => {
  const day = Math.floor(Date.now()/86400000);
  const freya = "mascot_frost_queen";
  for (const source of ["new", "inventory", "tester"]) {
    const owned = source !== "new";
    const db = memoryFirestore({"users/alice": {syncVersion:1, bestStreak:15, lastPlayedEpochDay:day,
      unlockedRewardIds:source === "inventory" ? [freya] : [],
      testerRewardIds:source === "tester" ? [freya] : []}});
    if (source === "tester") db.docs.set("dev_testers/alice",{enabled:true,allowDevCharacters:true});
    const profile = () => db.docs.get("users/alice");
    const sync = events => workerMod.handleSyncCloudWallet(db,"alice",{backupVersion:profile().syncVersion, events});
    const days = Array.from({length:15}, (_,i) => ({
      eventId:"practice_"+i, sourceType:"STREAK_DAY", direction:"EARN",
      sourceId:String(i%7+1),epochDay:day-14+i,createdAtMillis:Date.now()-(14-i)*86400000,
      coinsDelta:[25,40,0,60,80,100,150][i%7],gemsDelta:[0,0,5,0,0,0,15][i%7],
      metadataJson:JSON.stringify({practice:1,streak:i+1})
    }));
    const claim = eventId => ({eventId,sourceId:freya,direction:"EARN",sourceType:"FREYA_STREAK",
      epochDay:day,createdAtMillis:Date.now(),metadataJson:JSON.stringify({earnedDay:day}),
      coinsDelta:owned ? 6000 : 0});
    await sync(days.slice(0,14));
    const before = profile().earnedCoins;
    assert.ok((await sync([claim("early")])).heldEventIds.includes("early"));
    assert.equal(profile().unlockedRewardIds.includes(freya),source === "inventory");
    const reply = await sync([days[14],claim("claim_freya")]);
    assert.ok(reply.acceptedEventIds.includes("claim_freya"));
    assert.equal(profile().earnedCoins,before + 25 + (owned ? 6000 : 0));
    for (const item of [freya,"fx_frost_blizzard"]) assert.ok(profile().unlockedRewardIds.includes(item));
    const paid = profile().earnedCoins;
    db.docs.delete("dev_testers/alice");
    await sync([{...claim("claim_again"),coinsDelta:6000}]);
    assert.equal(profile().earnedCoins,paid);
    assert.ok(profile().unlockedRewardIds.includes(freya));
  }
});

const receiptId = "GPA.1234-5678-9012-34567";
const lookupEnv = {...playEnv, PLAY_ORDER_LOOKUP:"true"};
const recover = (db, env = lookupEnv, orderId = receiptId) =>
  workerMod.recoverPlayOrder(env, db, async () => "test", "alice", {orderId});
const orderFixture = (productId = "pack_gems_starter") => ({
  orderId:receiptId, purchaseToken:"server-only", state:"PROCESSED",
  lineItems:[{productId,oneTimePurchaseDetails:{}}]
});

test("order lookup credits all five catalog packs once and never returns tokens", async t => {
  let sku, consumed;
  const id = await catalog.sha256Hex("potatomath:play:v1:alice");
  t.mock.method(globalThis,"fetch",async url=>{
    if (url.endsWith("/orders/"+receiptId)) return Response.json(orderFixture(sku));
    if (url.endsWith(":consume")) { consumed = true; return new Response(null,{status:204}); }
    assert.ok(url.endsWith("/products/"+sku+"/tokens/server-only"));
    return playResponse(0,{orderId:receiptId,consumptionState:consumed?1:0,obfuscatedExternalAccountId:"p1."+id.slice(0,60)});
  });
  for (const [product,rewards] of Object.entries(catalog.PACK_REWARDS)) {
    sku=product;
    consumed=false;
    const db=memoryFirestore({"users/alice":{}});
    assert.deepEqual(await recover(db),{verified:true,alreadyCredited:false});
    assert.equal(consumed,true);
    assert.deepEqual(await recover(db),{verified:true,alreadyCredited:true});
    assert.equal(db.docs.get("users/alice").purchasedGems,rewards.gems);
    assert.equal(db.docs.get("users/alice").purchasedCoins,rewards.coins);
  }
});

test("receipt exposes only the verified INR total, with no customer data or current price fallback", async t => {
  const id = await catalog.sha256Hex("potatomath:play:v1:alice");
  let total;
  t.mock.method(globalThis,"fetch",async url => {
    if (url.includes("/orders/")) return Response.json({...orderFixture(),total,buyerAddress:{country:"IN"}});
    if (url.endsWith(":consume")) return new Response(null,{status:204});
    return playResponse(0,{orderId:receiptId,consumptionState:0,obfuscatedExternalAccountId:"p1."+id.slice(0,60)});
  });
  for (const [value,expected] of [
    [{currencyCode:"INR",units:"38",nanos:500000000},{paidPaise:3850}],
    [{currencyCode:"USD",units:"39"},{}], [{currencyCode:"INR"},{}],
    [{currencyCode:"INR",units:"39",nanos:-1},{}]
  ]) {
    total=value;
    const db=memoryFirestore({"users/alice":{}});
    assert.deepEqual(await recover(db),{verified:true,alreadyCredited:false,...expected});
    const hash=await catalog.sha256Hex("server-only");
    for(const path of ["play_purchase_tokens/","users/alice/receipts/"]){
      const row=db.docs.get(path+hash);
      assert.equal(row.paidPaise,expected.paidPaise);
      assert.equal(row.currency,expected.paidPaise?"INR":undefined);
      assert.equal(row.buyerAddress,undefined);
    }
  }
});

test("receipt lookup rejects malformed, unrelated, pending, refunded and previously consumed orders", async t=>{
  let order, product;
  t.mock.method(globalThis,"fetch",async url=>url.includes("/orders/") ? Response.json(order) :
    playResponse(0,{orderId:receiptId,consumptionState:0,...product}));
  for (const [patch,details] of [
    [{state:"PENDING"},{}], [{state:"REFUNDED"},{}], [{orderId:"other"},{}],
    [{lineItems:[]},{}], [{lineItems:[...orderFixture().lineItems,...orderFixture().lineItems]},{}],
    [orderFixture("unknown"),{}], [{purchaseToken:""},{}], [{},{purchaseState:2}],
    [{},{purchaseState:1}], [{},{orderId:"other"}], [{},{obfuscatedExternalAccountId:"bob"}],
    [{},{consumptionState:1}]
  ]) {
    order={...orderFixture(),...patch};
    product=details;
    const db=memoryFirestore({"users/alice":{}});
    await assert.rejects(recover(db),/Unable to confirm/);
    assert.deepEqual(db.docs.get("users/alice"),{});
  }
});

test("manual recovery defaults off, bounds requests and does not leak failed lookups",async t=>{
  const db=memoryFirestore({"users/alice":{}});
  let calls=0;
  t.mock.method(globalThis,"fetch",async()=>{calls++;return new Response(null,{status:404})});
  await assert.rejects(recover(db,playEnv),/closed/);
  await assert.rejects(recover(db,lookupEnv,"GPA.12"),/order number/);
  for(let i=0;i<3;i++) await assert.rejects(recover(db),/Unable to confirm/);
  await assert.rejects(recover(db),/Too many/);
  assert.equal(calls,3);
});

test("alternative checkout requires opt-in, current client, fresh completed refund scan and no stale RTDN", async()=>{
  const path="billing_jobs/voided_play_purchases";
  const db=memoryFirestore({"users/alice":{}});
  const ready={...lookupEnv,...checkoutSecret, PLAY_RECOVERY_CHECKOUT:"true"};
  const check=async(env=ready,protocol=2)=>(await workerMod.handleReconcilePlayPurchases(
    env,db,async()=>"test","alice",{recoveryProtocol:protocol},checkoutIdentity)).checkoutReady;
  assert.equal(await check(),false);
  db.docs.set(path,{throughMillis:Date.now()});
  assert.equal(await check(playEnv),false);
  assert.equal(await check(lookupEnv),false);
  assert.equal(await check(ready,0),false);
  assert.equal(await check({...ready,PLAY_RTDN_SUBSCRIPTION:"configured"}),false);
  assert.equal(await check(),true);
  db.docs.set(path,{throughMillis:Date.now(),pendingPageToken:"more"});
  assert.equal(await check(),false);
  db.docs.set(path,{throughMillis:Date.now()-46*60000});
  assert.equal(await check(),false);
});

test("only a verified allowlisted identity can get new checkout on either readiness path", async () => {
  for (const rtdn of [false,true]) {
    for (const [secret,identity,protocol,expected] of [
      [" tester@gmail.com, SECOND@gmail.com ",{email:"second@GMAIL.com"},2,true],
      ["tester@gmail.com",{},2,true],
      [undefined,{},2,false], ["",{},2,false], ["*",{},2,false],
      ["tester@gmail.com,*",{},2,false], ["tester@gmail.com",{},0,false],
      ["tester@gmail.com",{emailVerified:false},2,false],
      ["tester@gmail.com",{email:undefined},2,false],
      ["tester@gmail.com",{uid:"bob"},2,false],
      ["tester@gmail.com",{email:"tester+other@gmail.com"},2,false],
      ["tester@gmail.com",{email:"tester@gmail.com.invalid"},2,false],
      ["tester@gmail.com",{email:"other@gmail.com"},2,false],
      ["tester@gmail.com",null,2,false]
    ]) {
      const env={...lookupEnv,PLAY_RECOVERY_CHECKOUT:"true",PLAY_CHECKOUT_MODE:"testing",PLAY_CHECKOUT_EMAILS:secret,
        PLAY_RTDN_SUBSCRIPTION:rtdn?"test-sub":undefined};
      const db=memoryFirestore({"users/alice":{sparkCoins:754},
        "billing_jobs/play_notifications":{subscription:"test-sub",checkedMillis:Date.now()},
        "billing_jobs/voided_play_purchases":{throughMillis:Date.now()}});
      const result=await workerMod.handleReconcilePlayPurchases(env,db,async()=>"test","alice",
        {recoveryProtocol:protocol,email:"tester@gmail.com",emailVerified:true,checkoutReady:true},
        identity===null?undefined:{...checkoutIdentity,...identity});
      assert.equal(result.checkoutReady,expected);
      assert.equal(result.orderLookupEnabled,true);
      assert.doesNotMatch(JSON.stringify(result),/@gmail/i);
    }
  }
});


test("sales mode, identity and protocol are enforced on recovery and again at launch", async () => {
  const path="billing_jobs/voided_play_purchases";
  const request={productId:"pack_gems_starter",recoveryProtocol:2,checkLaunch:true,mode:"public"};
  for (const [mode,claims,protocol,expected] of [
    [undefined,{},2,false],["closed",{},2,false],["PUBLIC",{},2,false],["*",{},2,false],
    ["testing",{},2,true],["testing",{email:"different@example.org"},2,false],
    ["public",{email:"different@example.org"},2,true],["public",{emailVerified:false},2,false],
    ["public",{uid:"other"},2,false],["public",{email:" "},2,false],
    ["public",{},1,false],["testing",{},1,false],["public",{},3,false]
  ]) {
    const db=memoryFirestore({"users/alice":{},[path]:{throughMillis:Date.now()}});
    const env={...lookupEnv,...checkoutSecret,PLAY_RECOVERY_CHECKOUT:"true",PLAY_CHECKOUT_MODE:mode};
    const user={...checkoutIdentity,...claims};
    const data={...request,recoveryProtocol:protocol};
    const result=await workerMod.handleReconcilePlayPurchases(env,db,async()=>"test","alice",data,user);
    assert.equal(result.checkoutReady,expected);
    assert.equal(result.orderLookupEnabled,true);
    assert.deepEqual(await workerMod.checkPlayCheckout(env,db,"alice",data,user),{allowLaunch:expected});
  }
});

test("closing sales, stale refunds and account deletion stop an already displayed offer", async()=>{
  const path="billing_jobs/voided_play_purchases";
  const db=memoryFirestore({"users/alice":{},[path]:{throughMillis:Date.now()}});
  const env={...lookupEnv,PLAY_RECOVERY_CHECKOUT:"true",PLAY_CHECKOUT_MODE:"public"};
  const launch=async(overrides={},productId="pack_gems_starter")=>(await workerMod.checkPlayCheckout(
    {...env,...overrides},db,"alice",{productId,recoveryProtocol:2},checkoutIdentity)).allowLaunch;
  assert.equal(await launch(),true);
  assert.equal(await launch({PLAY_CHECKOUT_MODE:"closed"}),false);
  assert.equal(await launch({PLAY_ORDER_LOOKUP:"false"}),false);
  assert.equal(await launch({PLAY_RECOVERY_CHECKOUT:"false"}),false);
  assert.equal(await launch({},"unknown"),false);
  assert.equal(await launch({PLAY_RTDN_SUBSCRIPTION:"stale"}),false);
  for (const health of [{throughMillis:Date.now()-46*60000},{throughMillis:Date.now()+60000},
    {throughMillis:Date.now(),pendingPageToken:"next"},{throughMillis:Date.now(),pendingThroughMillis:1}]) {
    db.docs.set(path,health);
    assert.equal(await launch(),false);
  }
  db.docs.set("users/alice",{deletingAccount:true});
  await assert.rejects(launch(),/deletion/);
});

test("Orders permission errors are visible to operators without sending receipt data to logs",async t=>{
  const events=[];
  t.mock.method(console,"error",value=>events.push(value));
  t.mock.method(globalThis,"fetch",async()=>new Response("private diagnostics",{status:403}));
  await assert.rejects(recover(memoryFirestore({"users/alice":{}})),/Unable to confirm/);
  assert.ok(events.some(e=>e.operation==="lookup" && e.outcome==="permission"));
  assert.doesNotMatch(JSON.stringify(events),/GPA\.|private diagnostics|alice/);
});

test("owner store controls protect each tap and preserve refund state",async()=>{
  const path=storeMod.STORE_PATH;
  const now=Date.now();
  const db=memoryFirestore({"users/alice":{},[path]:{throughMillis:now}});
  const env={...lookupEnv,PLAY_RECOVERY_CHECKOUT:"true",PLAY_CHECKOUT_MODE:"public"};
  const launch=async(productId="pack_gems_starter")=>(await workerMod.checkPlayCheckout(
    env,db,"alice",{productId,recoveryProtocol:2},checkoutIdentity)).allowLaunch;
  const edit=body=>db.runTransaction(tx=>storeMod.storeAction(tx,body));
  const {config}=await edit({action:"storeRead"});
  const row=config.rows.find(r=>r.id==="pack_gems_starter");
  row.starts=now+60000; row.ends=now+120000;
  await edit({action:"storeSave",revision:0,config});
  assert.equal(await launch(),false);
  assert.equal(await launch("pack_gems_scholar"),true);
  const visible=t=>storeMod.storefront(db.docs.get(path),t).packs.some(p=>p.id===row.id);
  assert.equal(visible(row.starts),true);
  assert.equal(visible(row.ends),false);
  await assert.rejects(edit({action:"storeSave",revision:0,config}));
  await edit({action:"storeRollback",revision:1});
  assert.equal(await launch(),true);
  await edit({action:"storeSave",revision:2,config:{...config,paused:true}});
  assert.equal(await launch("pack_gems_scholar"),false);
  await edit({action:"storeRollback",revision:3});
  await storeMod.pauseVerification(db);
  assert.equal(await launch("pack_gems_scholar"),false);
  assert.equal(db.docs.get(path).throughMillis,now);
  assert.equal(storeMod.storefront(db.docs.get(path),now+360000).paused,false);
});

test("paused sales still deliver paid orders once and survive scanner writes",async t=>{
  const path=storeMod.STORE_PATH;
  const db=memoryFirestore({"users/alice":{sparkGems:0},[path]:{throughMillis:Date.now()-1000}});
  const edit=body=>db.runTransaction(tx=>storeMod.storeAction(tx,body));
  const {config}=await edit({action:"storeRead"});
  await edit({action:"storeSave",revision:0,config:{...config,paused:true}});
  t.mock.method(globalThis,"fetch",async url=>String(url).includes("voidedpurchases")?Response.json({}):playResponse(0));
  await workerMod.runReconcileVoidedPlayPurchases(playEnv,db,async()=>"test");
  assert.equal(storeMod.storefront(db.docs.get(path)).paused,true);
  assert.equal((await verifySample(db)).verified,true);
  assert.equal((await verifySample(db)).alreadyCredited,true);
  assert.equal(db.docs.get("users/alice").sparkGems,80);
});

test("invalid tokens cannot trigger the shared verification hold",async t=>{
  const path=storeMod.STORE_PATH;
  const db=memoryFirestore({"users/alice":{},[path]:{throughMillis:Date.now()}});
  let status=404;
  t.mock.method(globalThis,"fetch",async()=>new Response("",{status}));
  await assert.rejects(verifySample(db));
  assert.equal(storeMod.storefront(db.docs.get(path)).paused,false);
  status=503;
  await assert.rejects(verifySample(db));
  assert.equal(storeMod.storefront(db.docs.get(path)).paused,true);
});

test("order lookups enrich an older standard receipt once and never price a license test",async t=>{
  let type,units="39";
  const id=await catalog.sha256Hex("potatomath:play:v1:alice");
  const hash=await catalog.sha256Hex("server-only");
  t.mock.method(globalThis,"fetch",async url=>{
    if(url.includes("/orders/"))return Response.json({...orderFixture(),total:{currencyCode:"INR",units}});
    if(url.endsWith(":consume"))return new Response(null,{status:204});
    return playResponse(0,{orderId:receiptId,purchaseType:type,consumptionState:0,obfuscatedExternalAccountId:"p1."+id.slice(0,60)});
  });
  const token="play_purchase_tokens/"+hash, receipt="users/alice/receipts/"+hash;
  const old={userId:"alice",orderId:receiptId,productId:"pack_gems_starter",quantity:1,gemsAdded:80};
  const db=memoryFirestore({"users/alice":{sparkGems:80,purchasedGems:80},[token]:old,[receipt]:{...old}});
  await recover(db);
  units="89";
  await recover(db);
  for(const path of [token,receipt])assert.equal(db.docs.get(path).paidPaise,3900);
  assert.equal(db.docs.get("users/alice").sparkGems,80);
  type=0;
  const sample=memoryFirestore({"users/alice":{}});
  await recover(sample);
  for(const path of [token,receipt]){
    assert.equal(sample.docs.get(path).purchaseKind,"test");
    assert.equal(sample.docs.get(path).paidPaise,undefined);
  }
});
