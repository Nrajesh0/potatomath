const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const { serverTimestamp } = require("firebase/firestore");
const fs = require("node:fs");
const assert = require("node:assert/strict");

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
    equippedTitleId: "title_spark",
    equippedThemeId: "theme_default",
    equippedHatId: "hat_none",
    equippedColorId: "color_default",
    equippedFxId: "fx_none",
    mascotBondXp: 40,
    lastMascotGiftDay: 20800,
    dailyBotWinsEpochDay: 20800,
    dailyBotWinsIds: "bot_beeper",
    dailyChallengeDay: 20800,
    dailyChallengeBestScore: 1200,
    dailyChallengeMedal: "SILVER",
    onboardingCompleted: true,
    reminderEnabled: false,
    reminderHour: 19,
    reminderMinute: 0,
    dailyWorkoutEpochDay: 20800,
    dailyWorkoutStepsMask: 3,
    frostEventFirstSeenEpochDay: 20790,
    frostPromoPopupShownCount: 1,
    frostThemeUpgradeChecked: true,
    frostThemeTourEligible: false,
    frostThemeTourCompleted: false,
    aureliaPromoPopupShownCount: 0,
    dailyArcadeBonusEpochDay: 20800,
    dailySplitDuelBonusEpochDay: 0,
    weeklyGemBonusWeekKey: WEEK_KEY,
    unlockedRewardIds: ["mascot_pip", "theme_default"],
    claimedChestIds: ["chest_c1"],
    completedLessonIds: "trick_scale25",
    mascotSavedCoats: "",
    claimedStreakMilestones: "",
    lastStreakRewardEpochDay: 20800,
    dailyGoalMinutes: 10,
    autoSubmitEnabled: true,
    hapticsEnabled: true,
    soundEnabled: true,
    musicEnabled: true,
    musicVolume: 0.55,
    sfxVolume: 0.85,
    musicStyleId: "auto",
    darkThemeEnabled: false,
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

test("Owner can create starter backup and update allowed fields, while currency/held tampering and cross-user access are blocked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      ...validUserPayload(ALICE_UID, created),
      sparkCoins: 999999,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      ...validUserPayload(ALICE_UID, created),
      heldCoins: 100,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      ...validUserPayload(ALICE_UID, created),
      pendingSpendConflict: true,
    })
  );

  // Create with starter currency (100 coins, 0 gems) succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, created))
  );

  // Update matching Kotlin toUpdateMap() succeeds including music/companion fields
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      xp: 620,
      level: 5,
      musicEnabled: false,
      musicVolume: 0.4,
      mascotBondXp: 75,
      mascotBonds: "mascot_mochi=240,mascot_pip=720",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  for (const bad of ["mascot_pip=10000", "mascot_pip=-1", "hat_fake=900", 720, "mascot_pip=5,".repeat(400)]) {
    await assertFails(aliceDb.collection("users").doc(ALICE_UID).update({mascotBonds: bad}));
  }

  // Reject client updates attempting to alter cloud currency, held currency, or conflict flags
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      sparkCoins: 50000,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      heldCoins: 0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      pendingSpendConflict: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot read or mutate Alice's backup
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({ xp: 99999, updatedAt: created })
  );
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).delete());
});

test("deletion freezes queued profile, legacy and staged writes while the other account stays usable", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const user = alice.doc("users/" + ALICE_UID);
  const old = new Date(Date.now() - 10000);
  await assertSucceeds(user.set(validUserPayload(ALICE_UID, old)));
  const staged = user.collection("backup_snapshots").doc("pending");
  await assertSucceeds(staged.set({ createdAt: serverTimestamp() }));
  const quest = {
    userId: ALICE_UID, nodeId: "chapter_1", starsEarned: 1, bestScore: 60,
    bestAccuracy: 90, createdAt: old, updatedAt: old,
  };
  const legacy = user.collection("quests").doc(quest.nodeId);
  await assertSucceeds(legacy.set(quest));
  await testEnv.withSecurityRulesDisabled(async ctx => {
    await ctx.firestore().doc(user.path).update({ deletingAccount: true });
  });
  await assertFails(user.update({ xp: 500, syncVersion: 2, updatedAt: serverTimestamp() }));
  await assertFails(legacy.delete());
  await assertFails(staged.collection("quests").doc(quest.nodeId).set(quest));
  await assertFails(staged.delete());
  await assertFails(user.collection("backup_snapshots").doc("new").set({ createdAt: serverTimestamp() }));
  await assertSucceeds(bob.doc("users/" + BOB_UID).set(validUserPayload(BOB_UID, old)));
});

test("two clients on an approved session see one committed backup across a 400-row stage, 200-row edit and stale retry", async () => {
  await testEnv.withSecurityRulesDisabled(async ctx => {
    await ctx.firestore().doc("device_sessions/" + ALICE_UID).set({authTime: 100});
  });
  const a = testEnv.authenticatedContext(ALICE_UID, {auth_time:100}).firestore();
  const b = testEnv.authenticatedContext(ALICE_UID, {auth_time:100}).firestore();
  const user = a.doc("users/" + ALICE_UID);
  const peer = b.doc(user.path);
  const server = { source: "server" };
  const old = new Date(Date.now() - 2000);
  await user.set(validUserPayload(ALICE_UID, old));
  const root = user.collection("backup_snapshots").doc("large");
  await root.set({ createdAt: serverTimestamp() });
  const stage = a.batch();
  for (let i = 0; i < 400; i++) {
    const ref = root.collection("quests").doc("q_" + i);
    stage.set(ref, {
      userId: ALICE_UID, nodeId: ref.id, starsEarned: 1, bestScore: 60,
      bestAccuracy: 90, createdAt: serverTimestamp(), updatedAt: serverTimestamp(),
    });
  }
  await assertSucceeds(stage.commit());
  assert.equal((await peer.get(server)).data().backupSnapshotId, undefined);
  await user.update({ backupSnapshotId: root.id, backupSnapshotVersion: 2, syncVersion: 2 });
  const viewed = (await peer.get(server)).data();
  const peerRows = b.collection(root.path + "/quests");
  assert.equal((await peerRows.get(server)).size, 400);
  const stale = b.batch();
  stale.update(peer, { syncVersion: viewed.syncVersion + 1, backupSnapshotVersion: 3 });
  stale.update(peerRows.doc("q_399"), { starsEarned: 3 });
  await a.runTransaction(async tx => {
    assert.equal((await tx.get(user)).data().syncVersion, 2);
    for (let i = 0; i < 200; i++) {
      tx.update(root.collection("quests").doc("q_" + i), { starsEarned: 2, updatedAt: serverTimestamp() });
    }
    tx.update(user, { syncVersion: 3, backupSnapshotVersion: 3 });
  });
  await assertFails(stale.commit());
  const rows = (await peerRows.get(server)).docs;
  assert.equal(rows.filter(row => row.data().starsEarned === 2).length, 200);
  assert.equal(rows.filter(row => row.data().starsEarned === 1).length, 200);
  assert.equal((await peer.get(server)).data().syncVersion, 3);
});

test("Staged rows publish through the owner backup version and protect the active snapshot", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID).firestore();
  const other = testEnv.authenticatedContext(BOB_UID).firestore();
  const user = db.collection("users").doc(ALICE_UID);
  const old = new Date(Date.now() - 2000);
  const backup = validUserPayload(ALICE_UID, old);
  await assertSucceeds(user.set(backup));

  const snapshotId = "save_1";
  const snapshot = user.collection("backup_snapshots").doc(snapshotId);
  const quest = snapshot.collection("quests").doc("chapter_1");
  const row = {
    userId: ALICE_UID, nodeId: quest.id, starsEarned: 1, bestScore: 60,
    bestAccuracy: 90, createdAt: old, updatedAt: old,
  };
  await assertFails(quest.set(row));
  await assertSucceeds(snapshot.set({ createdAt: serverTimestamp() }));
  await assertSucceeds(quest.set(row));
  await assertFails(other.doc(quest.path).get());

  const version = backup.syncVersion + 1;
  await assertSucceeds(user.update({ backupSnapshotId: snapshotId, backupSnapshotVersion: version, syncVersion: version }));
  await assertFails(quest.update({ starsEarned: 2 }));
  await assertFails(snapshot.delete());
  await assertFails(user.update({ syncVersion: version + 1 }));
  await assertFails(user.collection("quests").doc(quest.id).set(row));
  await assertFails(user.collection("quests").get());

  const batch = db.batch();
  batch.update(quest, { starsEarned: 2 });
  batch.update(user, { syncVersion: version + 1, backupSnapshotVersion: version + 1 });
  await assertSucceeds(batch.commit());
  await assertFails(user.update({ offlineTransferCoins: 0 }));
});

test("Owner missions, op_stats, memory_facts, and mistakes subcollections work; currency_events, pending_purchases, claimed_rewards, and rate_limits are server-controlled", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("missions")
      .doc("D_20800_1_solve")
      .set({
        userId: ALICE_UID,
        missionKey: "D_20800_1_solve",
        epochDay: 20800,
        periodType: "DAILY",
        missionType: "SOLVE_COUNT",
        title: "Solve 40 calculations today",
        targetCount: 40,
        currentCount: 25,
        rewardCoins: 40,
        rewardXp: 65,
        claimed: false,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("op_stats")
      .doc("MUL")
      .set({
        userId: ALICE_UID,
        operation: "MUL",
        totalAttempts: 120,
        correctAttempts: 112,
        totalResponseMs: 240000,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("memory_facts")
      .doc("fact_12_7")
      .set({
        userId: ALICE_UID,
        factKey: "12×7",
        deckId: "tables",
        attempts: 10,
        correct: 9,
        streak: 4,
        avgResponseMs: 1400,
        bestResponseMs: 900,
        nextReviewAtMillis: 1734000000000,
        lastPracticedMillis: 1733900000000,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("mistakes")
      .doc("m_abc123")
      .set({
        userId: ALICE_UID,
        mistakeId: "m_abc123",
        expression: "17 × 14",
        correctAnswer: 238,
        lastWrongAnswer: "248",
        hint: "17×10 + 17×4",
        operation: "MUL",
        missCount: 2,
        redemptionStreak: 1,
        mastered: false,
        lastMissedMillis: 1733900000000,
        createdAt: ts,
        updatedAt: ts,
      })
  );

  const deletedMistake = aliceDb.doc(`users/${ALICE_UID}/mistakes/m_abc123`);
  await assertSucceeds(deletedMistake.update({missCount: 0, lastWrongAnswer: "", updatedAt: ts}));
  await assertSucceeds(deletedMistake.update({masteryEarned: true, mastered: false, updatedAt: ts}));
  await assertFails(deletedMistake.update({masteryEarned: "yes", updatedAt: ts}));
  await assertFails(deletedMistake.update({missCount: -1, updatedAt: ts}));

  // Seed server-only collections
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const adminDb = ctx.firestore();
    await adminDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("currency_events")
      .doc("ev_test_1")
      .set({
        userId: ALICE_UID,
        eventId: "ev_test_1",
        direction: "EARN",
        sourceType: "SESSION",
        coinsDelta: 30,
        gemsDelta: 0,
        syncStatus: "ACCEPTED",
      });
    await adminDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pending_purchases")
      .doc("hash_pend_1")
      .set({
        userId: ALICE_UID,
        tokenHash: "hash_pend_1",
        productId: "pack_gems_starter",
        state: "PENDING",
      });
    await adminDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("claimed_rewards")
      .doc("quest_first_q_1_1")
      .set({ userId: ALICE_UID });
    await adminDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("rate_limits")
      .doc("syncCloudWallet")
      .set({ count: 1, windowStartMs: Date.now() });
  });

  // Only the Worker reads pending Play tokens. Owners can still read their ledger.
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("currency_events").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("pending_purchases").doc("hash_pend_1").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("pending_purchases").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("currency_events")
      .doc("forged_ev")
      .set({ direction: "EARN", coinsDelta: 9999 })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("pending_purchases")
      .doc("forged_pend")
      .set({ productId: "pack_gems_sovereign" })
  );

  // claimed_rewards & rate_limits are completely hidden to clients
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("claimed_rewards")
      .doc("quest_first_q_1_1")
      .get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("rate_limits")
      .doc("syncCloudWallet")
      .set({ count: 0 })
  );

  // Bob denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("missions").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("mistakes").get()
  );
});

test("Private leaderboard records cannot be read or written from a signed-in client", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);
  const entryId = `${WEEK_KEY}_${ALICE_UID}`;

  await assertFails(
    aliceDb
      .collection("weekly_leaderboard")
      .where("weekKey", "==", WEEK_KEY)
      .orderBy("weeklyXp", "desc")
      .limit(50)
      .get()
  );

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

  await assertFails(
    bobDb
      .collection("weekly_leaderboard")
      .where("weekKey", "==", WEEK_KEY)
      .orderBy("weeklyXp", "desc")
      .limit(50)
      .get()
  );
  await assertFails(bobDb.collection("weekly_leaderboard").doc(entryId).get());

  await assertFails(
    aliceDb.collection("weekly_leaderboard").doc(entryId).update({
      weeklyXp: 999999,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(aliceDb.collection("weekly_leaderboard").doc(entryId).delete());
});

test("direct league queries are disabled and challenge, settlement and prize writes are server only", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const board = alice.collection("weekly_leaderboard").where("weekKey", "==", WEEK_KEY)
    .where("division", "==", "Gold").orderBy("weeklyXp", "desc").orderBy("bestQpm", "desc");
  await assertFails(board.limit(50).get());
  await assertFails(board.limit(51).get());
  await assertFails(board.get());
  const prize = `users/${ALICE_UID}/currency_events/league_${WEEK_KEY}`;
  await assertSucceeds(alice.doc(prize).get());
  await assertFails(bob.doc(prize).get());
  await assertFails(alice.doc(prize).set({ coinsDelta: 300 }));
  for (const path of [`users/${ALICE_UID}/leaderboard_challenges/active`, `league_settlements/${WEEK_KEY}_Gold`]) {
    await assertFails(alice.doc(path).get());
    await assertFails(alice.doc(path).set({ weeklyXp: 100 }));
  }
});

test("takeover fences the old login across profile, legacy and staged backups", async () => {
  const first = testEnv.authenticatedContext(ALICE_UID, { auth_time: 100 }).firestore();
  const next = testEnv.authenticatedContext(ALICE_UID, { auth_time: 101 }).firestore();
  const session = "device_sessions/" + ALICE_UID;
  const path = "users/" + ALICE_UID;
  const switchTo = time => testEnv.withSecurityRulesDisabled(async ctx => {
    await ctx.firestore().doc(session).set({ authTime: time, generation: String(time) });
  });
  await switchTo(100);
  await assertSucceeds(first.doc(path).set(validUserPayload(ALICE_UID, new Date(Date.now() - 10000))));
  await assertFails(next.doc(path).get({source:"server"}));
  await assertFails(next.doc(session).set({ authTime:101 }));
  await assertFails(testEnv.authenticatedContext(BOB_UID).firestore().doc(session).get());
  const staged = first.doc(path + "/backup_snapshots/pending");
  await assertSucceeds(staged.set({ createdAt:serverTimestamp() }));
  await switchTo(101);
  await assertSucceeds(first.doc(session).get({source:"server"}));
  await assertFails(first.doc(path).update({xp:999, syncVersion:2, updatedAt:serverTimestamp()}));
  await assertFails(first.doc(path + "/quests/old").delete());
  await assertFails(staged.delete());
  await assertSucceeds(next.doc(path).update({xp:500, syncVersion:2, updatedAt:serverTimestamp()}));
  await assertSucceeds(next.doc(staged.path).delete());
});

test("prestigeStars and streakFreezes inflation and unbounded session counts are denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const user = aliceDb.collection("users").doc(ALICE_UID);
  const old = new Date(Date.now() - 5000);
  await assertFails(user.set({ ...validUserPayload(ALICE_UID, old), unlockedRewardIds: ["mascot_mochi"] }));
  await assertFails(user.set({ ...validUserPayload(ALICE_UID, old), prestigeStars: 5 }));
  await assertFails(user.set({ ...validUserPayload(ALICE_UID, old), streakFreezes: 3 }));
  await assertSucceeds(user.set(validUserPayload(ALICE_UID, old)));
  await assertFails(user.update({ unlockedRewardIds: ["mascot_mochi"], syncVersion: 2, updatedAt: serverTimestamp() }));
  await assertFails(user.update({ testerRewardIds: ["mascot_mochi"], syncVersion: 2, updatedAt: serverTimestamp() }));
  await assertFails(user.update({ prestigeStars: 1, syncVersion: 2, updatedAt: serverTimestamp() }));
  await assertFails(user.update({ streakFreezes: 2, syncVersion: 2, updatedAt: serverTimestamp() }));
  await assertSucceeds(user.update({ streakFreezes: 0, syncVersion: 2, updatedAt: serverTimestamp() }));
  await assertFails(user.collection("sessions").doc("bad").set({
    userId: ALICE_UID, timestampMillis: Date.now() - 1000, epochDay: 20800,
    mode: "SPEED_DRILL", difficulty: "EASY", accuracyPercent: 100, score: 10, qpm: 10,
    correctCount: 99999, createdAt: old, updatedAt: old,
  }));
});

test("private duels are Worker-only even for verified accounts", async () => {
  const db = testEnv.authenticatedContext(ALICE_UID, { email_verified: true }).firestore();
  for (const name of ["links","invites","matches","history","players","devices"]) {
    const ref = db.doc("rivals_"+name+"/"+ALICE_UID);
    await assertFails(ref.get());
    await assertFails(ref.set({enabled:true}));
    await assertFails(ref.delete());
  }
  const room = db.doc("private_rivals/room");
  await assertFails(room.get());
  await assertFails(room.set({ state: "{}" }));
  await assertFails(room.delete());
  await assertFails(db.collection("private_rivals").get());
});

test("League identity, group membership, scores and assignment are Worker only",async()=>{
  const db=testEnv.authenticatedContext(ALICE_UID,{email_verified:true}).firestore();
  for(const path of ["users/"+ALICE_UID+"/player_safety/state","potato_groups/demo","potato_pools/1_0","users/"+ALICE_UID+"/potato_league/member"]) {
    const doc=db.doc(path);
    await assertFails(doc.get());
    await assertFails(doc.set({xp:500,tier:6}));
    await assertFails(doc.delete());
  }
});

test("only the owner reads receipts and only the backend changes payment records", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const hash = "a".repeat(64);
  const path = "users/" + ALICE_UID + "/receipts/" + hash;
  await testEnv.withSecurityRulesDisabled(async ctx => {
    await ctx.firestore().doc(path).set({userId: ALICE_UID, productId:"pack_gems_starter", gemsAdded:80});
  });
  await assertSucceeds(alice.doc(path).get());
  await assertSucceeds(alice.collection("users/" + ALICE_UID + "/receipts").get());
  await assertFails(bob.doc(path).get());
  await assertFails(bob.collection("users/" + ALICE_UID + "/receipts").get());
  await assertFails(alice.doc(path).update({gemsAdded:81}));
  await assertFails(alice.doc(path).delete());
  await assertFails(alice.doc(path.replace(hash, "b".repeat(64))).set({userId:ALICE_UID}));
  for (const collection of ["play_purchase_tokens","play_accounts","play_delivery_jobs","play_pending_jobs","play_refund_retry_jobs"]) {
    await assertFails(alice.collection(collection).doc(hash).get());
    await assertFails(alice.collection(collection).doc(hash).set({userId:ALICE_UID}));
  }
});

test("deletion locks server reads of private child records while preserving owner recovery",async()=>{
  const alice=testEnv.authenticatedContext(ALICE_UID,{auth_time:100}).firestore();
  const path="users/"+ALICE_UID;
  const records=["backup_snapshots/demo","backup_snapshots/demo/sessions/example",
    "receipts/demo","currency_events/demo","leaderboard_sessions/demo"];
  await testEnv.withSecurityRulesDisabled(async ctx=>{
    const db=ctx.firestore();
    await db.doc("device_sessions/"+ALICE_UID).set({authTime:100});
    await db.doc(path).set({userId:ALICE_UID});
    for(const record of records) await db.doc(path+"/"+record).set({userId:ALICE_UID});
  });
  for(const record of records) await assertSucceeds(alice.doc(path+"/"+record).get({source:"server"}));
  await testEnv.withSecurityRulesDisabled(async ctx=>{
    await ctx.firestore().doc(path).update({deletingAccount:true});
  });
  assert.equal((await assertSucceeds(alice.doc(path).get({source:"server"}))).data().deletingAccount,true);
  for(const record of records) {
    const doc=alice.doc(path+"/"+record);
    await assertFails(doc.get({source:"server"}));
    await assertFails(doc.parent.get({source:"server"}));
  }
});

test("public gift codes cannot be discovered or managed by app clients", async () => {
  for (const ctx of [testEnv.unauthenticatedContext(), testEnv.authenticatedContext(ALICE_UID)]) {
    const db = ctx.firestore();
    const codes = db.collection("redeem_codes");
    const gifts = db.collection("global_gifts");
    await assertFails(gifts.get());
    await assertFails(gifts.doc("launch").get());
    await assertFails(gifts.doc("launch").set({ enabled: true, coins: 100 }));
    await assertFails(gifts.doc("launch").delete());
    await assertFails(codes.get());
    await assertFails(codes.doc("LAUNCH").get());
    await assertFails(codes.doc("LAUNCH").set({ enabled: true, gems: 999 }));
    await assertFails(codes.doc("LAUNCH").delete());
  }
});

test("developer permissions, codes and server grants are private", async () => {
  for (const ctx of [testEnv.authenticatedContext(ALICE_UID),testEnv.unauthenticatedContext()]) {
    const db = ctx.firestore();
    for (const name of ["dev_testers","dev_characters"]) {
      const collection = db.collection(name);
      await assertFails(collection.get());
      await assertFails(collection.doc(ALICE_UID).get());
      await assertFails(collection.doc(ALICE_UID).set({ enabled: true, allowTestGems: true }));
      await assertFails(collection.doc(ALICE_UID).delete());
    }
  }
});
