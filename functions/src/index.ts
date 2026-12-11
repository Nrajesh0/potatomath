import { createHash } from "node:crypto";
import { onCall, HttpsError } from "firebase-functions/v2/https";
import { onSchedule } from "firebase-functions/v2/scheduler";
import { initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { getFirestore, FieldValue } from "firebase-admin/firestore";
import { google } from "googleapis";

initializeApp();

const DATABASE_ID = "ai-studio-android-potatoma-3c20f765-b19e-425b-9dc3-94909886f158";
const PACKAGE_NAME = "com.byrj.potato";
const MAX_VERIFIED_QUANTITY = 10;

const db = getFirestore(DATABASE_ID);

const PACK_REWARDS: Record<string, { coins: number; gems: number }> = {
  pack_gems_starter: { coins: 0, gems: 80 },
  pack_gems_scholar: { coins: 0, gems: 220 },
  pack_gems_sovereign: { coins: 0, gems: 550 },
  pack_coins_treasury: { coins: 5000, gems: 0 },
};

const DIFFICULTY_BASE_XP: Record<string, number> = {
  EASY: 4,
  MEDIUM: 7,
  HARD: 11,
  EXPERT: 16,
};

const ALLOWED_GAME_MODES = new Set([
  "SPEED_DRILL",
  "DAILY_CHALLENGE",
  "QUEST",
  "BOT_DUEL",
  "SURVIVAL",
  "ARCADE_DROP",
  "ARCADE_TRUE_FALSE",
  "ARCADE_MATRIX",
  "ARCADE_OPERATOR",
]);

function hashPurchaseToken(token: string): string {
  return createHash("sha256").update(token).digest("hex");
}

function serverUtcWeekNumber(nowMs: number = Date.now()): number {
  const epochDay = Math.floor(nowMs / 86_400_000);
  return Math.floor((epochDay + 3) / 7);
}

/**
 * Verifies a Google Play consumable purchase token using Android Publisher API v3,
 * enforces global single-account token anti-replay via /play_purchase_tokens/{tokenHash},
 * derives rewards strictly from Google Play's verified quantity, and credits server-side balances.
 */
export const verifyPlayPurchase = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Google Sign-In required to verify purchases.");
  }

  const uid = request.auth.uid;
  const productId = String(request.data?.productId ?? "").trim();
  const purchaseToken = String(request.data?.purchaseToken ?? "").trim();

  if (!productId || !purchaseToken || !(productId in PACK_REWARDS)) {
    throw new HttpsError("invalid-argument", "Invalid product ID or purchase token.");
  }

  const tokenHash = hashPurchaseToken(purchaseToken);
  const globalTokenRef = db.collection("play_purchase_tokens").doc(tokenHash);
  const userRef = db.collection("users").doc(uid);
  const userReceiptRef = userRef.collection("receipts").doc(tokenHash);

  const preCheckToken = await globalTokenRef.get();
  if (preCheckToken.exists) {
    const tokenData = preCheckToken.data();
    if (tokenData?.userId !== uid) {
      throw new HttpsError(
        "permission-denied",
        "This Google Play purchase is already redeemed under another account."
      );
    }
    const userSnap = await userRef.get();
    return {
      verified: true,
      alreadyCredited: true,
      tokenHash,
      productId: String(tokenData?.productId ?? productId),
      verifiedQuantity: Number(tokenData?.quantity ?? 1),
      coinsAdded: 0,
      gemsAdded: 0,
      totalCoinsForToken: Number(tokenData?.coinsAdded ?? 0),
      totalGemsForToken: Number(tokenData?.gemsAdded ?? 0),
      serverSparkCoins: Number(userSnap.data()?.sparkCoins ?? 100),
      serverSparkGems: Number(userSnap.data()?.sparkGems ?? 0),
    };
  }

  const authClient = new google.auth.GoogleAuth({
    scopes: ["https://www.googleapis.com/auth/androidpublisher"],
  });
  const androidPublisher = google.androidpublisher({ version: "v3", auth: authClient });

  const verification = await androidPublisher.purchases.products.get({
    packageName: PACKAGE_NAME,
    productId,
    token: purchaseToken,
  });

  // purchaseState: 0 = Purchased, 1 = Canceled, 2 = Pending
  if (verification.data.purchaseState !== 0) {
    throw new HttpsError("failed-precondition", "Purchase is not in completed state.");
  }

  const obfuscatedAccountId = verification.data.obfuscatedExternalAccountId;
  if (obfuscatedAccountId && obfuscatedAccountId !== uid) {
    throw new HttpsError(
      "permission-denied",
      "Google Play purchase belongs to a different account."
    );
  }

  // Strictly trust Google Play's quantity (omitted by Play API for standard single-unit purchases)
  const rawPlayQuantity = verification.data.quantity;
  const verifiedQuantity =
    rawPlayQuantity === null || rawPlayQuantity === undefined ? 1 : Number(rawPlayQuantity);
  if (
    !Number.isInteger(verifiedQuantity) ||
    verifiedQuantity < 1 ||
    verifiedQuantity > MAX_VERIFIED_QUANTITY
  ) {
    throw new HttpsError("failed-precondition", "Unexpected Google Play purchase quantity.");
  }

  const verifiedOrderId = String(verification.data.orderId ?? "");
  const reward = PACK_REWARDS[productId];
  const coinsAdded = reward.coins * verifiedQuantity;
  const gemsAdded = reward.gems * verifiedQuantity;

  const txResult = await db.runTransaction(async (tx) => {
    const tokenSnap = await tx.get(globalTokenRef);
    const userSnap = await tx.get(userRef);

    if (tokenSnap.exists) {
      const existingData = tokenSnap.data();
      if (existingData?.userId !== uid) {
        throw new HttpsError(
          "permission-denied",
          "This Google Play purchase is already redeemed under another account."
        );
      }
      return {
        alreadyCredited: true,
        coinsAdded: 0,
        gemsAdded: 0,
        totalCoinsForToken: Number(existingData?.coinsAdded ?? coinsAdded),
        totalGemsForToken: Number(existingData?.gemsAdded ?? gemsAdded),
        serverSparkCoins: Number(userSnap.data()?.sparkCoins ?? 100),
        serverSparkGems: Number(userSnap.data()?.sparkGems ?? 0),
      };
    }

    const currentCoins = userSnap.exists ? Number(userSnap.data()?.sparkCoins ?? 100) : 100;
    const currentGems = userSnap.exists ? Number(userSnap.data()?.sparkGems ?? 0) : 0;
    const newSparkCoins = currentCoins + coinsAdded;
    const newSparkGems = currentGems + gemsAdded;

    tx.set(globalTokenRef, {
      userId: uid,
      productId,
      orderId: verifiedOrderId,
      quantity: verifiedQuantity,
      coinsAdded,
      gemsAdded,
      verifiedAt: FieldValue.serverTimestamp(),
    });

    tx.set(userReceiptRef, {
      userId: uid,
      tokenHash,
      productId,
      orderId: verifiedOrderId,
      quantity: verifiedQuantity,
      coinsAdded,
      gemsAdded,
      verifiedAt: FieldValue.serverTimestamp(),
    });

    const userUpdatePayload: Record<string, unknown> = {
      userId: uid,
      sparkCoins: newSparkCoins,
      sparkGems: newSparkGems,
      purchasedCoins: FieldValue.increment(coinsAdded),
      purchasedGems: FieldValue.increment(gemsAdded),
      updatedAt: FieldValue.serverTimestamp(),
    };
    if (!userSnap.exists) {
      Object.assign(userUpdatePayload, {
        displayName: "Speedster",
        xp: 0,
        level: 1,
        currentStreak: 0,
        bestStreak: 0,
        totalSolved: 0,
        totalCorrect: 0,
        bestQpm: 0,
        bestScore: 0,
        syncVersion: 1,
        createdAt: FieldValue.serverTimestamp(),
      });
    }
    tx.set(userRef, userUpdatePayload, { merge: true });

    return {
      alreadyCredited: false,
      coinsAdded,
      gemsAdded,
      totalCoinsForToken: coinsAdded,
      totalGemsForToken: gemsAdded,
      serverSparkCoins: newSparkCoins,
      serverSparkGems: newSparkGems,
    };
  });

  return {
    verified: true,
    tokenHash,
    productId,
    verifiedQuantity,
    ...txResult,
  };
});

interface SubmittedSessionPayload {
  timestampMillis?: unknown;
  epochDay?: unknown;
  mode?: unknown;
  difficulty?: unknown;
  durationSeconds?: unknown;
  totalAnswered?: unknown;
  correctCount?: unknown;
  wrongCount?: unknown;
  accuracyPercent?: unknown;
  score?: unknown;
  qpm?: unknown;
  maxCombo?: unknown;
  xpEarned?: unknown;
}

/**
 * Computes and publishes the caller's weekly leaderboard entry strictly from
 * server-validated, deduplicated gameplay sessions for the requested week.
 */
export const publishWeeklyLeaderboard = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Google Sign-In required to publish leaderboard score.");
  }

  const uid = request.auth.uid;
  const rawWeekKey = String(request.data?.weekKey ?? "").trim();
  const weekMatch = /^w_(\d+)$/.exec(rawWeekKey);
  if (!weekMatch) {
    throw new HttpsError("invalid-argument", "Invalid weekKey format.");
  }

  const requestedWeekNum = Number(weekMatch[1]);
  const currentUtcWeek = serverUtcWeekNumber();
  if (!Number.isInteger(requestedWeekNum) || Math.abs(requestedWeekNum - currentUtcWeek) > 1) {
    throw new HttpsError("failed-precondition", "Leaderboard submissions are only open for the active week.");
  }

  const weekStartEpochDay = requestedWeekNum * 7 - 3;
  const weekEndEpochDay = weekStartEpochDay + 6;
  const minTimestampMillis = (weekStartEpochDay - 1) * 86_400_000;
  const maxTimestampMillis = Date.now() + 5 * 60 * 1000;

  const rawSessions = Array.isArray(request.data?.sessions)
    ? (request.data.sessions as SubmittedSessionPayload[]).slice(0, 80)
    : [];

  const userRef = db.collection("users").doc(uid);
  const leaderboardSessionsRef = userRef.collection("leaderboard_sessions");

  // Validate and persist deduplicated sessions for this week
  for (const s of rawSessions) {
    const timestampMillis = Number(s.timestampMillis ?? 0);
    const epochDay = Number(s.epochDay ?? -1);
    const mode = String(s.mode ?? "").trim();
    const difficulty = String(s.difficulty ?? "").trim();
    const durationSeconds = Number(s.durationSeconds ?? 0);
    const totalAnswered = Number(s.totalAnswered ?? 0);
    const correctCount = Number(s.correctCount ?? 0);
    const wrongCount = Number(s.wrongCount ?? 0);
    const maxCombo = Number(s.maxCombo ?? 0);
    const claimedXp = Number(s.xpEarned ?? 0);

    if (
      !ALLOWED_GAME_MODES.has(mode) ||
      !(difficulty in DIFFICULTY_BASE_XP) ||
      !Number.isFinite(timestampMillis) ||
      timestampMillis < minTimestampMillis ||
      timestampMillis > maxTimestampMillis ||
      !Number.isInteger(epochDay) ||
      epochDay < weekStartEpochDay ||
      epochDay > weekEndEpochDay ||
      !Number.isInteger(durationSeconds) ||
      durationSeconds < 0 ||
      durationSeconds > 3600 ||
      !Number.isInteger(correctCount) ||
      !Number.isInteger(wrongCount) ||
      !Number.isInteger(totalAnswered) ||
      totalAnswered < 1 ||
      totalAnswered > 1000 ||
      correctCount < 0 ||
      wrongCount < 0 ||
      correctCount + wrongCount !== totalAnswered ||
      !Number.isInteger(maxCombo) ||
      maxCombo < 0 ||
      maxCombo > correctCount ||
      !Number.isFinite(claimedXp) ||
      claimedXp < 0
    ) {
      continue;
    }

    const effectiveSeconds = Math.max(durationSeconds, 5);
    const computedQpm = correctCount / (effectiveSeconds / 60);
    if (computedQpm > 200) {
      continue;
    }

    const baseXpPerCorrect = DIFFICULTY_BASE_XP[difficulty];
    const accuracy = Math.round((correctCount / totalAnswered) * 100);
    const accuracyBonus = accuracy >= 90 && totalAnswered >= 8 ? 25 : 0;
    const modeBonusCap = mode === "QUEST" || mode === "BOT_DUEL" ? 300 : 0;
    const baseFormulaMax = correctCount * baseXpPerCorrect + maxCombo * 2 + accuracyBonus;
    // Account for up to +25% companion perk + quest/bot reward while blocking fabricated XP
    const maxPlausibleXp = Math.min(2500, Math.ceil(baseFormulaMax * 1.3 + modeBonusCap));
    const verifiedXp = Math.min(Math.floor(claimedXp), maxPlausibleXp);

    const sessionId = `ls_${Math.floor(timestampMillis)}_${mode}`;
    const sessionDocRef = leaderboardSessionsRef.doc(sessionId);
    await sessionDocRef.set(
      {
        userId: uid,
        weekKey: rawWeekKey,
        timestampMillis: Math.floor(timestampMillis),
        epochDay,
        mode,
        difficulty,
        xpEarned: verifiedXp,
        qpm: Number(computedQpm.toFixed(2)),
        recordedAt: FieldValue.serverTimestamp(),
      },
      { merge: false }
    ).catch(async () => {
      // Document already exists; keep original server-verified XP without overwriting
    });
  }

  const weekSessionsSnap = await leaderboardSessionsRef
    .where("weekKey", "==", rawWeekKey)
    .limit(300)
    .get();

  let serverWeeklyXp = 0;
  let serverBestQpm = 0;
  weekSessionsSnap.docs.forEach((doc) => {
    const data = doc.data();
    serverWeeklyXp += Math.max(0, Number(data.xpEarned ?? 0));
    serverBestQpm = Math.max(serverBestQpm, Math.min(200, Number(data.qpm ?? 0)));
  });
  serverWeeklyXp = Math.min(2_000_000, Math.floor(serverWeeklyXp));
  serverBestQpm = Number(Math.min(200, serverBestQpm).toFixed(2));

  const userSnap = await userRef.get();
  const userData = userSnap.exists ? userSnap.data() : undefined;

  const displayNameRaw = String(
    userData?.displayName ?? request.data?.displayName ?? "Speedster"
  ).trim();
  const displayName = (displayNameRaw || "Speedster").slice(0, 30);
  const equippedMascotId = String(
    userData?.equippedMascotId ?? request.data?.equippedMascotId ?? "mascot_pip"
  ).slice(0, 64) || "mascot_pip";
  const equippedHatId = String(
    userData?.equippedHatId ?? request.data?.equippedHatId ?? "hat_none"
  ).slice(0, 64) || "hat_none";
  const equippedColorId = String(
    userData?.equippedColorId ?? request.data?.equippedColorId ?? "color_default"
  ).slice(0, 64) || "color_default";
  const prestigeStars = Math.max(
    0,
    Math.min(5000, Math.floor(Number(userData?.prestigeStars ?? request.data?.prestigeStars ?? 0)))
  );
  const botElo = Math.max(
    600,
    Math.min(5000, Math.floor(Number(userData?.botElo ?? request.data?.botElo ?? 1000)))
  );

  const entryId = `${rawWeekKey}_${uid}`;
  const lbRef = db.collection("weekly_leaderboard").doc(entryId);
  const existingLb = await lbRef.get();

  if (existingLb.exists) {
    await lbRef.update({
      displayName,
      equippedMascotId,
      equippedHatId,
      equippedColorId,
      prestigeStars,
      weeklyXp: serverWeeklyXp,
      bestQpm: serverBestQpm,
      botElo,
      updatedAt: FieldValue.serverTimestamp(),
    });
  } else {
    await lbRef.set({
      userId: uid,
      weekKey: rawWeekKey,
      displayName,
      equippedMascotId,
      equippedHatId,
      equippedColorId,
      prestigeStars,
      weeklyXp: serverWeeklyXp,
      bestQpm: serverBestQpm,
      botElo,
      createdAt: FieldValue.serverTimestamp(),
      updatedAt: FieldValue.serverTimestamp(),
    });
  }

  return {
    weekKey: rawWeekKey,
    weeklyXp: serverWeeklyXp,
    bestQpm: serverBestQpm,
  };
});

/**
 * Deletes all Firestore cloud data (user profile, quests, sessions, receipts,
 * leaderboard_sessions, all weekly_leaderboard rows), scrubs play_purchase_tokens user linkage,
 * and deletes the Firebase Authentication account.
 */
export const deleteUserAccountData = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Sign in required.");
  }

  const uid = request.auth.uid;
  const userRef = db.collection("users").doc(uid);

  // Recursively delete user document and all nested subcollections (quests, sessions, receipts, leaderboard_sessions)
  await db.recursiveDelete(userRef);

  // Delete all leaderboard entries across all weeks in bounded chunks
  while (true) {
    const lbSnap = await db
      .collection("weekly_leaderboard")
      .where("userId", "==", uid)
      .limit(400)
      .get();
    if (lbSnap.empty) break;
    const lbBatch = db.batch();
    lbSnap.docs.forEach((d) => lbBatch.delete(d.ref));
    await lbBatch.commit();
  }

  // Scrub user identity from global purchase token registry while keeping tokenHash non-replayable
  while (true) {
    const tokensSnap = await db
      .collection("play_purchase_tokens")
      .where("userId", "==", uid)
      .limit(400)
      .get();
    if (tokensSnap.empty) break;
    const tokenBatch = db.batch();
    tokensSnap.docs.forEach((d) =>
      tokenBatch.update(d.ref, {
        userId: "__deleted__",
        orderId: "",
        accountDeletedAt: FieldValue.serverTimestamp(),
      })
    );
    await tokenBatch.commit();
  }

  try {
    await getAuth().deleteUser(uid);
  } catch (err: unknown) {
    const code = (err as { code?: string })?.code;
    if (code !== "auth/user-not-found") {
      throw err;
    }
  }

  return { deleted: true };
});

/**
 * Scheduled weekly cleanup archiving old leaderboard weeks after 30 days.
 */
export const archiveWeeklyLeaderboard = onSchedule("every sunday 23:55", async () => {
  const cutoffMillis = Date.now() - 30 * 24 * 60 * 60 * 1000;
  const oldEntries = await db
    .collection("weekly_leaderboard")
    .where("updatedAt", "<", new Date(cutoffMillis))
    .limit(400)
    .get();

  if (oldEntries.empty) return;
  const batch = db.batch();
  oldEntries.docs.forEach((doc) => batch.delete(doc.ref));
  await batch.commit();
});
