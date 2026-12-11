import { onCall, HttpsError } from "firebase-functions/v2/https";
import { onSchedule } from "firebase-functions/v2/scheduler";
import { initializeApp } from "firebase-admin/app";
import { getFirestore, FieldValue } from "firebase-admin/firestore";
import { google } from "googleapis";

initializeApp();

const DATABASE_ID = "ai-studio-android-potatoma-3c20f765-b19e-425b-9dc3-94909886f158";
const PACKAGE_NAME = "com.byrj.potato";

const db = getFirestore(DATABASE_ID);

const PACK_REWARDS: Record<string, { coins: number; gems: number }> = {
  pack_gems_starter: { coins: 0, gems: 80 },
  pack_gems_scholar: { coins: 0, gems: 220 },
  pack_gems_sovereign: { coins: 0, gems: 550 },
  pack_coins_treasury: { coins: 5000, gems: 0 },
};

/**
 * Verifies a Google Play consumable purchase token using Android Publisher API v3,
 * logs an idempotent purchase receipt in Firestore, and credits currency rewards server-side.
 */
export const verifyPlayPurchase = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Google Sign-In required to verify purchases.");
  }

  const uid = request.auth.uid;
  const productId = String(request.data?.productId ?? "");
  const purchaseToken = String(request.data?.purchaseToken ?? "");
  const orderId = String(request.data?.orderId ?? "");
  const quantity = Math.max(1, Math.min(10, Number(request.data?.quantity ?? 1)));

  if (!productId || !purchaseToken || !(productId in PACK_REWARDS)) {
    throw new HttpsError("invalid-argument", "Invalid product ID or purchase token.");
  }

  const receiptRef = db.collection("users").doc(uid).collection("receipts").doc(purchaseToken);
  const existingReceipt = await receiptRef.get();
  if (existingReceipt.exists) {
    return {
      verified: true,
      alreadyCredited: true,
      coinsAdded: 0,
      gemsAdded: 0,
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

  const reward = PACK_REWARDS[productId];
  const coinsAdded = reward.coins * quantity;
  const gemsAdded = reward.gems * quantity;
  const userRef = db.collection("users").doc(uid);

  await db.runTransaction(async (tx) => {
    const receiptCheck = await tx.get(receiptRef);
    if (receiptCheck.exists) return;

    tx.set(receiptRef, {
      userId: uid,
      productId,
      orderId,
      quantity,
      coinsAdded,
      gemsAdded,
      verifiedAt: FieldValue.serverTimestamp(),
    });

    tx.set(
      userRef,
      {
        sparkCoins: FieldValue.increment(coinsAdded),
        sparkGems: FieldValue.increment(gemsAdded),
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );
  });

  return {
    verified: true,
    alreadyCredited: false,
    coinsAdded,
    gemsAdded,
  };
});

/**
 * Deletes all Firestore cloud data (user profile, quests, sessions, receipts, leaderboard entries)
 * belonging to the authenticated caller.
 */
export const deleteUserAccountData = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Sign in required.");
  }

  const uid = request.auth.uid;
  const userRef = db.collection("users").doc(uid);

  for (const sub of ["quests", "sessions", "receipts"]) {
    const snap = await userRef.collection(sub).get();
    const batch = db.batch();
    snap.docs.forEach((d) => batch.delete(d.ref));
    if (!snap.empty) await batch.commit();
  }

  const lbSnap = await db.collection("weekly_leaderboard").where("userId", "==", uid).get();
  if (!lbSnap.empty) {
    const lbBatch = db.batch();
    lbSnap.docs.forEach((d) => lbBatch.delete(d.ref));
    await lbBatch.commit();
  }

  await userRef.delete();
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
