const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_101";
const BOB_UID = "bob_uid_202";
const WEEK_KEY = "w_2972";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validUserPayload(uid, ts) {
  return {
    userId: uid,
    displayName: "Speedster",
    xp: 450,
    level: 4,
    sparkCoins: 100,
    sparkGems: 0,
    purchasedCoins: 0,
    purchasedGems: 0,
    earnedCoins: 0,
    spentCoins: 0,
    earnedGems: 0,
    spentGems: 0,
    currentStreak: 3,
    bestStreak: 7,
    lastPlayedEpochDay: 20800,
    botElo: 1120,
    totalSolved: 84,
    totalCorrect: 79,
    bestQpm: 28.5,
    bestScore: 1420,
    streakFreezes: 1,
    prestigeStars: 0,
    equippedMascotId: "mascot_pip",
    equippedThemeId: "theme_default",
    equippedHatId: "hat_none",
    equippedColorId: "color_default",
    equippedFxId: "fx_none",
    unlockedRewardIds: ["mascot_pip", "theme_default"],
    claimedChestIds: ["chest_1"],
    completedLessonIds: "l1,l2",
    mascotSavedCoats: "",
    claimedStreakMilestones: "",
    lastStreakRewardEpochDay: 20800,
    dailyGoalMinutes: 10,
    autoSubmitEnabled: true,
    hapticsEnabled: true,
    soundEnabled: true,
    mascotVoicesEnabled: true,
    numpadCalculatorLayout: false,
    surfaceThemeId: "light_paper",
    accentColorId: "accent_indigo",
    soundPackId: "crystal",
    syncVersion: 1,
    createdAt: ts,
    updatedAt: ts,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const pastTs = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, pastTs))
  );
  await assertFails(
    unauthDb
      .collection("weekly_leaderboard")
      .where("weekKey", "==", WEEK_KEY)
      .orderBy("weeklyXp", "desc")
      .limit(50)
      .get()
  );
});

test("Owner can create starter backup and update allowed fields, while currency tampering and cross-user access are blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Reject creating backup with inflated coins or gems
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      ...validUserPayload(ALICE_UID, created),
      sparkCoins: 999999,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      ...validUserPayload(ALICE_UID, created),
      sparkGems: 5000,
    })
  );

  // Create with starter currency (100 coins, 0 gems) succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, created))
  );

  // Update matching Kotlin toUpdateMap() succeeds without currency fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      xp: 620,
      level: 5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject client updates attempting to alter cloud currency or purchased totals
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      sparkCoins: 50000,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      sparkGems: 550,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      purchasedGems: 550,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      earnedCoins: 10000,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      spentGems: 5,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp or immutable createdAt tampering
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      xp: 700,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject ghost @DocumentId 'id' property on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      ...validUserPayload(ALICE_UID, created),
      id: ALICE_UID,
    })
  );

  // Bob cannot read or mutate Alice's backup
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({ xp: 99999, updatedAt: created })
  );
});

test("Owner subcollections quests & sessions work while receipts, leaderboard_sessions, and play_purchase_tokens are server-write-only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  const questRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("quests")
    .doc("q_1_1");
  await assertSucceeds(
    questRef.set({
      userId: ALICE_UID,
      nodeId: "q_1_1",
      starsEarned: 3,
      bestScore: 840,
      bestAccuracy: 96,
      consecutiveFailures: 0,
      completedAtMillis: 1733800000000,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    questRef.update({
      bestScore: 910,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  const sessionRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("sessions")
    .doc("s_1733800000000_SPEED_DRILL");
  await assertSucceeds(
    sessionRef.set({
      userId: ALICE_UID,
      timestampMillis: 1733800000000,
      epochDay: 20800,
      mode: "SPEED_DRILL",
      difficulty: "MEDIUM",
      durationSeconds: 60,
      totalAnswered: 32,
      correctCount: 30,
      wrongCount: 2,
      accuracyPercent: 94,
      score: 1200,
      qpm: 32.0,
      maxCombo: 14,
      peakTier: 2,
      xpEarned: 65,
      coinsEarned: 45,
      botScore: 0,
      wonBotMatch: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // List queries succeed on owner's subcollections
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("quests").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").get()
  );

  // Seed server-written receipt & global token registry
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("receipts")
      .doc("hash_abc123")
      .set({
        userId: ALICE_UID,
        tokenHash: "hash_abc123",
        productId: "pack_gems_starter",
        orderId: "GPA.1234",
        quantity: 1,
        coinsAdded: 0,
        gemsAdded: 80,
      });
    await adminDb.collection("play_purchase_tokens").doc("hash_abc123").set({
      userId: ALICE_UID,
      productId: "pack_gems_starter",
      quantity: 1,
      coinsAdded: 0,
      gemsAdded: 80,
    });
  });

  // Owner can read receipts for sync reconciliation, but cannot forge or delete them
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("receipts").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("receipts")
      .doc("forged_hash")
      .set({ productId: "pack_gems_sovereign", gemsAdded: 550 })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("receipts")
      .doc("hash_abc123")
      .delete()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("leaderboard_sessions")
      .doc("ls_1")
      .set({ weekKey: WEEK_KEY, xpEarned: 99999 })
  );

  // leaderboard_challenges (server-issued challenge answers) is completely inaccessible to clients
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("leaderboard_challenges")
      .doc("lc_test_1")
      .set({ userId: ALICE_UID, consumed: false });
  });
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("leaderboard_challenges")
      .doc("lc_test_1")
      .get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("leaderboard_challenges")
      .doc("lc_test_1")
      .set({ userId: ALICE_UID, consumed: false })
  );

  // Global play_purchase_tokens registry is completely inaccessible to clients
  await assertFails(aliceDb.collection("play_purchase_tokens").doc("hash_abc123").get());
  await assertFails(
    aliceDb.collection("play_purchase_tokens").doc("hash_new").set({ userId: ALICE_UID })
  );

  // Cross-user access denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("quests").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("receipts").get()
  );
});

test("Weekly leaderboard allows signed-in reads on server-published entries and blocks all client writes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);
  const entryId = `${WEEK_KEY}_${ALICE_UID}`;

  // Kotlin leaderboard query on empty collection succeeds for signed-in users
  await assertSucceeds(
    aliceDb
      .collection("weekly_leaderboard")
      .where("weekKey", "==", WEEK_KEY)
      .orderBy("weeklyXp", "desc")
      .limit(50)
      .get()
  );

  // Direct client create/update/delete on weekly_leaderboard must all be denied
  await assertFails(
    aliceDb.collection("weekly_leaderboard").doc(entryId).set({
      userId: ALICE_UID,
      weekKey: WEEK_KEY,
      displayName: "Alice",
      equippedMascotId: "mascot_pip",
      equippedHatId: "hat_none",
      equippedColorId: "color_default",
      prestigeStars: 1,
      weeklyXp: 1200,
      bestQpm: 34.2,
      botElo: 1180,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Seed server-published leaderboard entry
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb.collection("weekly_leaderboard").doc(entryId).set({
      userId: ALICE_UID,
      weekKey: WEEK_KEY,
      displayName: "Alice",
      equippedMascotId: "mascot_pip",
      equippedHatId: "hat_none",
      equippedColorId: "color_default",
      prestigeStars: 1,
      weeklyXp: 340,
      bestQpm: 34.2,
      botElo: 1180,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  // Populated filtered query and document read succeed for signed-in users
  await assertSucceeds(
    bobDb
      .collection("weekly_leaderboard")
      .where("weekKey", "==", WEEK_KEY)
      .orderBy("weeklyXp", "desc")
      .limit(50)
      .get()
  );
  await assertSucceeds(bobDb.collection("weekly_leaderboard").doc(entryId).get());

  // Neither Alice nor Bob can mutate or delete leaderboard rows from client SDK
  await assertFails(
    aliceDb.collection("weekly_leaderboard").doc(entryId).update({
      weeklyXp: 999999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceDb.collection("weekly_leaderboard").doc(entryId).delete());
  await assertFails(
    bobDb.collection("weekly_leaderboard").doc(entryId).update({
      weeklyXp: 1,
      updatedAt: ts,
    })
  );
  await assertFails(bobDb.collection("weekly_leaderboard").doc(entryId).delete());
});
