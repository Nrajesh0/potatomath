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
