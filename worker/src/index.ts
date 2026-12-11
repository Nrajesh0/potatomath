import {
  ALLOWED_GAME_MODES,
  ALLOWED_OPERATIONS,
  DAILY_MEDAL_BONUSES,
  DIFFICULTY_BASE_XP,
  IncomingCurrencyEvent,
  PACK_REWARDS,
  RECENT_AUTH_MAX_AGE_SECONDS,
  SESSION_EVIDENCE_SOURCES,
  StoredChallengeQuestion,
  evaluateIncomingEvent,
  evidencePaths,
  generateServerQuestion,
  limitOfflineTransfer,
  parseMetadataJson,
  safeFirestoreDocId,
  serverUtcWeekNumber,
  sha256Hex,
  validateActivity,
  verifiedPackCredit,
} from "./catalog";
import {
  DocData,
  FirestoreDocSnapshot,
  FirestoreRestClient,
  FirestoreTx,
  SERVER_TIMESTAMP,
} from "./firestoreRest";
import {
  ApiError,
  getGoogleAccessToken,
  parseServiceAccount,
  verifyFirebaseIdToken,
} from "./googleAuth";
import {
  deleteFirebaseAuthUser,
  getPlayProductPurchase,
  listPlayVoidedPurchases,
} from "./playApi";
import { deliverPlayPurchase, PLAY_DELIVERY_JOBS, queuePlayDelivery, runPlayDeliveryJobs } from "./playDelivery";

export interface Env {
  FIREBASE_PROJECT_ID: string;
  FIRESTORE_DATABASE_ID: string;
  PLAY_PACKAGE_NAME: string;
  GOOGLE_SERVICE_ACCOUNT_JSON: string;
}

const GOOGLE_SCOPES = [
  "https://www.googleapis.com/auth/datastore",
  "https://www.googleapis.com/auth/androidpublisher",
  "https://www.googleapis.com/auth/identitytoolkit",
];

interface SubmittedChallengeAnswer {
  qid?: unknown;
  answer?: unknown;
  answeredAtOffsetMs?: unknown;
}

function jsonResponse(body: unknown, status = 200): Response {
  return new Response(JSON.stringify(body), {
    status,
    headers: {
      "Content-Type": "application/json; charset=utf-8",
      "Cache-Control": "no-store",
    },
  });
}

function createClients(env: Env) {
  const sa = parseServiceAccount(env.GOOGLE_SERVICE_ACCOUNT_JSON);
  const getToken = () => getGoogleAccessToken(sa, GOOGLE_SCOPES);
  const db = new FirestoreRestClient(
    env.FIREBASE_PROJECT_ID,
    env.FIRESTORE_DATABASE_ID,
    getToken
  );
  return { db, getToken };
}

async function enforceRateLimit(
  db: FirestoreRestClient,
  uid: string,
  fnName: string,
  maxRequests: number,
  windowMs: number
): Promise<void> {
  const ratePath = `users/${uid}/rate_limits/${fnName}`;
  const now = Date.now();
  await db.runTransaction(async (tx) => {
    const [snap, account] = await tx.getAll(ratePath, `users/${uid}`);
    if (account.data()?.deletingAccount === true) {
      throw new ApiError("failed-precondition", "Account deletion is in progress.");
    }
    const data = snap.exists ? snap.data() : undefined;
    const windowStartMs = Number(data?.windowStartMs ?? 0);
    const count = Number(data?.count ?? 0);
    if (!snap.exists || now - windowStartMs >= windowMs) {
      tx.set(ratePath, { windowStartMs: now, count: 1, updatedAt: SERVER_TIMESTAMP });
      return;
    }
    if (count >= maxRequests) {
      throw new ApiError(
        "resource-exhausted",
        "Too many requests right now. Please wait a moment and try again."
      );
    }
    tx.update(ratePath, { count: count + 1, updatedAt: SERVER_TIMESTAMP });
  });
}

function revokePlayPurchaseInTx(
  tx: FirestoreTx,
  params: {
    userPath: string;
    receiptPath: string;
    globalTokenPath: string;
    pendingPath: string;
    userSnap: FirestoreDocSnapshot;
    tokenSnap: FirestoreDocSnapshot;
    receiptSnap: FirestoreDocSnapshot;
    pendingSnap: FirestoreDocSnapshot;
    uid: string;
    productId: string;
    reason: string;
    totalRefundedQuantity?: number;
    voidedTimeMillis?: number;
  }
) {
  const {
    userPath,
    receiptPath,
    globalTokenPath,
    pendingPath,
    userSnap,
    tokenSnap,
    receiptSnap,
    pendingSnap,
    uid,
    productId,
    reason,
  } = params;

  const uData = userSnap.exists ? userSnap.data() : undefined;
  if (uData?.deletingAccount === true) {
    throw new ApiError("failed-precondition", "Account deletion is in progress.");
  }
  let purchasedCoins = Math.max(0, Math.floor(Number(uData?.purchasedCoins ?? 0)));
  let purchasedGems = Math.max(0, Math.floor(Number(uData?.purchasedGems ?? 0)));
  const earnedCoins =
    uData?.earnedCoins !== undefined
      ? Math.max(0, Math.floor(Number(uData.earnedCoins)))
      : Math.max(0, Math.floor(Number(uData?.sparkCoins ?? 100)) - 100 - purchasedCoins);
  const spentCoins = Math.max(0, Math.floor(Number(uData?.spentCoins ?? 0)));
  const earnedGems =
    uData?.earnedGems !== undefined
      ? Math.max(0, Math.floor(Number(uData.earnedGems)))
      : Math.max(0, Math.floor(Number(uData?.sparkGems ?? 0)) - purchasedGems);
  const spentGems = Math.max(0, Math.floor(Number(uData?.spentGems ?? 0)));
  let heldCoins = Math.max(0, Math.floor(Number(uData?.heldCoins ?? 0)));
  let heldGems = Math.max(0, Math.floor(Number(uData?.heldGems ?? 0)));
  let heldReason = String(uData?.heldReason ?? "");
  let sparkCoins = Math.max(0, Math.floor(Number(uData?.sparkCoins ?? 100)));
  let sparkGems = Math.max(0, Math.floor(Number(uData?.sparkGems ?? 0)));
  let pendingSpendConflict = Boolean(uData?.pendingSpendConflict ?? false);

  let refundedNow = false;
  if (tokenSnap.exists) {
    const tokenData = tokenSnap.data()!;
    if (tokenData.userId === uid && tokenData.refunded !== true) {
      const quantity = Math.max(1, Number(tokenData.quantity ?? 1));
      const previousQuantity = Math.min(quantity, Math.max(0, Number(tokenData.refundedQuantity ?? 0)));
      const refundedQuantity = Math.min(
        quantity,
        Math.max(previousQuantity, params.totalRefundedQuantity ?? quantity)
      );
      if (refundedQuantity === previousQuantity) {
        return {
          refunded: false,
          serverSparkCoins: sparkCoins,
          serverSparkGems: sparkGems,
          serverPurchasedCoins: purchasedCoins,
          serverPurchasedGems: purchasedGems,
          heldCoins,
          heldGems,
          heldReason,
        };
      }
      const fullyRefunded = refundedQuantity === quantity;
      const coinsRefunded = Math.floor((Number(tokenData.coinsAdded ?? 0) * refundedQuantity) / quantity);
      const gemsRefunded = Math.floor((Number(tokenData.gemsAdded ?? 0) * refundedQuantity) / quantity);
      const previousRawCoins = 100 + purchasedCoins + earnedCoins - spentCoins;
      const previousRawGems = purchasedGems + earnedGems - spentGems;
      purchasedCoins = Math.max(0, purchasedCoins - (coinsRefunded - Number(tokenData.coinsRefunded ?? 0)));
      purchasedGems = Math.max(0, purchasedGems - (gemsRefunded - Number(tokenData.gemsRefunded ?? 0)));

      const rawCoins = 100 + purchasedCoins + earnedCoins - spentCoins;
      const rawGems = purchasedGems + earnedGems - spentGems;
      if (rawCoins < 0) {
        heldCoins += Math.max(0, -rawCoins - Math.max(0, -previousRawCoins));
        pendingSpendConflict = true;
      }
      if (rawGems < 0) {
        heldGems += Math.max(0, -rawGems - Math.max(0, -previousRawGems));
        pendingSpendConflict = true;
      }
      sparkCoins = Math.max(0, rawCoins);
      sparkGems = Math.max(0, rawGems);
      heldReason =
        rawCoins < 0 || rawGems < 0
          ? `Refunded purchase (${productId}) exceeded remaining balance; revert conflicting items or earn back the difference.`
          : `Google Play purchase (${productId}) was refunded and deducted from your balance.`;

      const refund = {
        refunded: fullyRefunded,
        refundedQuantity,
        coinsRefunded,
        gemsRefunded,
        refundReason: reason,
        ...(params.voidedTimeMillis ? { lastVoidedTimeMillis: params.voidedTimeMillis } : {}),
        refundedAt: SERVER_TIMESTAMP,
      };
      tx.update(globalTokenPath, refund);
      if (receiptSnap.exists) {
        tx.update(receiptPath, {
          ...refund,
          status: fullyRefunded ? "REFUNDED" : "PARTIALLY_REFUNDED",
        });
      }
      if (userSnap.exists) {
        tx.update(userPath, {
          sparkCoins,
          sparkGems,
          purchasedCoins,
          purchasedGems,
          heldCoins,
          heldGems,
          heldReason: heldReason.slice(0, 300),
          pendingSpendConflict,
          updatedAt: SERVER_TIMESTAMP,
        });
      }
      refundedNow = fullyRefunded;
    }
  }

  if (pendingSnap.exists) {
    tx.delete(pendingPath);
  }

  return {
    refunded: refundedNow || Boolean(tokenSnap.exists && tokenSnap.data()?.refunded === true),
    serverSparkCoins: sparkCoins,
    serverSparkGems: sparkGems,
    serverPurchasedCoins: purchasedCoins,
    serverPurchasedGems: purchasedGems,
    heldCoins,
    heldGems,
    heldReason,
  };
}

async function recordPendingPurchase(db: FirestoreRestClient, userPath: string, path: string, data: DocData) {
  await db.runTransaction(async (tx) => {
    const user = await tx.get(userPath);
    if (user.data()?.deletingAccount === true) {
      throw new ApiError("failed-precondition", "Account deletion is in progress.");
    }
    tx.set(path, data);
  });
}

async function handleVerifyPlayPurchase(
  env: Env,
  db: FirestoreRestClient,
  getToken: () => Promise<string>,
  uid: string,
  data: DocData
) {
  await enforceRateLimit(db, uid, "verifyPlayPurchase", 15, 60_000);

  const productId = String(data.productId ?? "").trim();
  const purchaseToken = String(data.purchaseToken ?? "").trim();
  if (!productId || !purchaseToken || !Object.hasOwn(PACK_REWARDS, productId)) {
    throw new ApiError("invalid-argument", "Invalid product ID or purchase token.");
  }

  const tokenHash = await sha256Hex(purchaseToken);
  const globalTokenPath = `play_purchase_tokens/${tokenHash}`;
  const userPath = `users/${uid}`;
  const userReceiptPath = `users/${uid}/receipts/${tokenHash}`;
  const pendingPath = `users/${uid}/pending_purchases/${tokenHash}`;

  const preCheckToken = await db.getDoc(globalTokenPath);
  if (preCheckToken.exists) {
    const tokenData = preCheckToken.data()!;
    if (tokenData.userId !== uid) {
      throw new ApiError("permission-denied", "This Google Play purchase is already redeemed under another account.");
    }
    const userSnap = await db.getDoc(userPath);
    const uData = userSnap.data();
    const refunded = tokenData.refunded === true;
    return {
      verified: !refunded,
      pending: false,
      refunded,
      alreadyCredited: !refunded,
      tokenHash,
      productId: String(tokenData.productId ?? productId),
      verifiedQuantity: Number(tokenData.quantity ?? 1) - Number(tokenData.refundedQuantity ?? 0),
      coinsAdded: 0,
      gemsAdded: 0,
      totalCoinsForToken: Math.max(0, Number(tokenData.coinsAdded ?? 0) - Number(tokenData.coinsRefunded ?? 0)),
      totalGemsForToken: Math.max(0, Number(tokenData.gemsAdded ?? 0) - Number(tokenData.gemsRefunded ?? 0)),
      serverSparkCoins: Number(uData?.sparkCoins ?? 100),
      serverSparkGems: Number(uData?.sparkGems ?? 0),
      serverPurchasedCoins: Number(uData?.purchasedCoins ?? 0),
      serverPurchasedGems: Number(uData?.purchasedGems ?? 0),
    };
  }

  const accessToken = await getToken();
  const verification = await getPlayProductPurchase(
    accessToken,
    env.PLAY_PACKAGE_NAME,
    productId,
    purchaseToken
  );

  if (verification.obfuscatedExternalAccountId !== uid) {
    throw new ApiError("permission-denied", "Google Play purchase belongs to a different account.");
  }

  const playState = Number(verification.purchaseState ?? -1);
  if (playState === 2) {
    await recordPendingPurchase(db, userPath, pendingPath, {
      userId: uid,
      tokenHash,
      productId,
      purchaseToken,
      orderId: String(verification.orderId ?? ""),
      state: "PENDING",
      updatedAt: SERVER_TIMESTAMP,
    });
    const userSnap = await db.getDoc(userPath);
    const uData = userSnap.data();
    return {
      verified: false,
      pending: true,
      refunded: false,
      alreadyCredited: false,
      tokenHash,
      productId,
      verifiedQuantity: 1,
      coinsAdded: 0,
      gemsAdded: 0,
      totalCoinsForToken: 0,
      totalGemsForToken: 0,
      serverSparkCoins: Number(uData?.sparkCoins ?? 100),
      serverSparkGems: Number(uData?.sparkGems ?? 0),
      serverPurchasedCoins: Number(uData?.purchasedCoins ?? 0),
      serverPurchasedGems: Number(uData?.purchasedGems ?? 0),
    };
  }

  if (playState === 1) {
    const rev = await db.runTransaction(async (tx) => {
      const [userSnap, tokenSnap, receiptSnap, pendingSnap] = await tx.getAll(
        userPath,
        globalTokenPath,
        userReceiptPath,
        pendingPath
      );
      return revokePlayPurchaseInTx(tx, {
        userPath,
        receiptPath: userReceiptPath,
        globalTokenPath,
        pendingPath,
        userSnap,
        tokenSnap,
        receiptSnap,
        pendingSnap,
        uid,
        productId,
        reason: "PLAY_PURCHASE_STATE_CANCELED",
      });
    });
    return {
      verified: false,
      pending: false,
      refunded: true,
      alreadyCredited: false,
      tokenHash,
      productId,
      verifiedQuantity: 1,
      coinsAdded: 0,
      gemsAdded: 0,
      totalCoinsForToken: 0,
      totalGemsForToken: 0,
      serverSparkCoins: rev.serverSparkCoins,
      serverSparkGems: rev.serverSparkGems,
      serverPurchasedCoins: rev.serverPurchasedCoins,
      serverPurchasedGems: rev.serverPurchasedGems,
    };
  }

  if (playState !== 0) {
    throw new ApiError("failed-precondition", "Purchase is not in completed state.");
  }

  const payment = verifiedPackCredit(productId, verification.quantity, verification.refundableQuantity);
  const verifiedOrderId = String(verification.orderId ?? "");
  const coinsAdded = payment.coins;
  const gemsAdded = payment.gems;

  const txResult = await db.runTransaction(async (tx) => {
    const [tokenSnap, userSnap, pendingSnap] = await tx.getAll(
      globalTokenPath,
      userPath,
      pendingPath
    );

    if (tokenSnap.exists) {
      const existingData = tokenSnap.data()!;
      if (existingData.userId !== uid) {
        throw new ApiError(
          "permission-denied",
          "This Google Play purchase is already redeemed under another account."
        );
      }
      if (pendingSnap.exists) tx.delete(pendingPath);
      const uData = userSnap.data();
      return {
        alreadyCredited: existingData.refunded !== true,
        refunded: existingData.refunded === true,
        coinsAdded: 0,
        gemsAdded: 0,
        totalCoinsForToken: Math.max(0, Number(existingData.coinsAdded ?? coinsAdded) - Number(existingData.coinsRefunded ?? 0)),
        totalGemsForToken: Math.max(0, Number(existingData.gemsAdded ?? gemsAdded) - Number(existingData.gemsRefunded ?? 0)),
        serverSparkCoins: Number(uData?.sparkCoins ?? 100),
        serverSparkGems: Number(uData?.sparkGems ?? 0),
        serverPurchasedCoins: Number(uData?.purchasedCoins ?? 0),
        serverPurchasedGems: Number(uData?.purchasedGems ?? 0),
      };
    }

    const uData = userSnap.exists ? userSnap.data() : undefined;
    if (uData?.deletingAccount === true) {
      throw new ApiError("failed-precondition", "Account deletion is in progress.");
    }
    const prevPurchasedCoins = Math.max(0, Math.floor(Number(uData?.purchasedCoins ?? 0)));
    const prevPurchasedGems = Math.max(0, Math.floor(Number(uData?.purchasedGems ?? 0)));
    const prevEarnedCoins =
      uData?.earnedCoins !== undefined
        ? Math.max(0, Math.floor(Number(uData.earnedCoins)))
        : Math.max(0, Number(uData?.sparkCoins ?? 100) - 100 - prevPurchasedCoins);
    const prevSpentCoins = Math.max(0, Math.floor(Number(uData?.spentCoins ?? 0)));
    const prevEarnedGems =
      uData?.earnedGems !== undefined
        ? Math.max(0, Math.floor(Number(uData.earnedGems)))
        : Math.max(0, Number(uData?.sparkGems ?? 0) - prevPurchasedGems);
    const prevSpentGems = Math.max(0, Math.floor(Number(uData?.spentGems ?? 0)));

    const nextPurchasedCoins = prevPurchasedCoins + coinsAdded;
    const nextPurchasedGems = prevPurchasedGems + gemsAdded;
    const newSparkCoins = Math.max(0, 100 + nextPurchasedCoins + prevEarnedCoins - prevSpentCoins);
    const newSparkGems = Math.max(0, nextPurchasedGems + prevEarnedGems - prevSpentGems);

    tx.create(globalTokenPath, {
      userId: uid,
      productId,
      orderId: verifiedOrderId,
      ...payment.record,
      verifiedAt: SERVER_TIMESTAMP,
    });

    tx.create(userReceiptPath, {
      userId: uid,
      tokenHash,
      productId,
      orderId: verifiedOrderId,
      ...payment.record,
      status: payment.status,
      verifiedAt: SERVER_TIMESTAMP,
    });
    if (!payment.record.refunded && verification.consumptionState !== 1) {
      queuePlayDelivery(tx, tokenHash, uid, productId, purchaseToken);
    }

    if (pendingSnap.exists) {
      tx.delete(pendingPath);
    }

    const userUpdatePayload: DocData = {
      userId: uid,
      sparkCoins: newSparkCoins,
      sparkGems: newSparkGems,
      purchasedCoins: nextPurchasedCoins,
      purchasedGems: nextPurchasedGems,
      earnedCoins: prevEarnedCoins,
      spentCoins: prevSpentCoins,
      earnedGems: prevEarnedGems,
      spentGems: prevSpentGems,
      updatedAt: SERVER_TIMESTAMP,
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
        createdAt: SERVER_TIMESTAMP,
      });
    }
    tx.set(userPath, userUpdatePayload, { merge: true });

    return {
      alreadyCredited: false,
      refunded: payment.record.refunded,
      coinsAdded,
      gemsAdded,
      totalCoinsForToken: coinsAdded,
      totalGemsForToken: gemsAdded,
      serverSparkCoins: newSparkCoins,
      serverSparkGems: newSparkGems,
      serverPurchasedCoins: nextPurchasedCoins,
      serverPurchasedGems: nextPurchasedGems,
    };
  });

  if (!txResult.refunded && verification.consumptionState !== 1) {
    await deliverPlayPurchase(db, accessToken, env.PLAY_PACKAGE_NAME,
      `${PLAY_DELIVERY_JOBS}/${tokenHash}`, productId, purchaseToken).catch(() => {
      console.warn("Google Play purchase delivery queued for retry");
    });
  }

  return {
    verified: !txResult.refunded,
    pending: false,
    tokenHash,
    productId,
    verifiedQuantity: payment.remaining,
    ...txResult,
  };
}

async function handleReconcilePlayPurchases(
  env: Env,
  db: FirestoreRestClient,
  getToken: () => Promise<string>,
  uid: string,
  data: DocData
) {
  await enforceRateLimit(db, uid, "reconcilePlayPurchases", 10, 60_000);

  const userPath = `users/${uid}`;
  const preUserSnap = await db.getDoc(userPath);
  if (preUserSnap.data()?.deletingAccount === true) {
    throw new ApiError("failed-precondition", "Account deletion is in progress.");
  }
  const pendingSnap = await db.queryCollection(`${userPath}/pending_purchases`, [], 20);
  const candidateTokens = new Map<string, { productId: string; purchaseToken: string }>();
  pendingSnap.forEach((doc) => {
    const d = doc.data() ?? {};
    const productId = String(d.productId ?? "").trim();
    const purchaseToken = String(d.purchaseToken ?? "").trim();
    if (Object.hasOwn(PACK_REWARDS, productId) && purchaseToken) {
      candidateTokens.set(doc.id, { productId, purchaseToken });
    }
  });

  const incoming = Array.isArray(data.purchases)
    ? (data.purchases as Array<{ productId?: unknown; purchaseToken?: unknown }>).slice(0, 20)
    : [];
  for (const item of incoming) {
    const productId = String(item?.productId ?? "").trim();
    const purchaseToken = String(item?.purchaseToken ?? "").trim();
    if (Object.hasOwn(PACK_REWARDS, productId) && purchaseToken) {
      candidateTokens.set(await sha256Hex(purchaseToken), { productId, purchaseToken });
    }
  }

  const accessToken = await getToken();
  let newlyCreditedCount = 0;
  let pendingCount = 0;
  let refundedCount = 0;
  const refundedTokenHashes: string[] = [];
  const pendingProductIds: string[] = [];

  for (const [tokenHash, candidate] of candidateTokens.entries()) {
    try {
      const verification = await getPlayProductPurchase(
        accessToken,
        env.PLAY_PACKAGE_NAME,
        candidate.productId,
        candidate.purchaseToken
      );
      if (verification.obfuscatedExternalAccountId !== uid) continue;

      const playState = Number(verification.purchaseState ?? -1);
      const globalTokenPath = `play_purchase_tokens/${tokenHash}`;
      const userReceiptPath = `${userPath}/receipts/${tokenHash}`;
      const pendingPath = `${userPath}/pending_purchases/${tokenHash}`;

      if (playState === 2) {
        pendingCount++;
        pendingProductIds.push(candidate.productId);
        await recordPendingPurchase(db, userPath, pendingPath, {
          userId: uid,
          tokenHash,
          productId: candidate.productId,
          purchaseToken: candidate.purchaseToken,
          orderId: String(verification.orderId ?? ""),
          state: "PENDING",
          updatedAt: SERVER_TIMESTAMP,
        });
      } else if (playState === 1) {
        const rev = await db.runTransaction(async (tx) => {
          const [userSnap, tokenSnap, receiptSnap, pendSnap] = await tx.getAll(
            userPath,
            globalTokenPath,
            userReceiptPath,
            pendingPath
          );
          return revokePlayPurchaseInTx(tx, {
            userPath,
            receiptPath: userReceiptPath,
            globalTokenPath,
            pendingPath,
            userSnap,
            tokenSnap,
            receiptSnap,
            pendingSnap: pendSnap,
            uid,
            productId: candidate.productId,
            reason: "RECONCILE_PLAY_CANCELED",
          });
        });
        if (rev.refunded) {
          refundedCount++;
          refundedTokenHashes.push(tokenHash);
        }
      } else if (playState === 0) {
        const payment = verifiedPackCredit(
          candidate.productId,
          verification.quantity,
          verification.refundableQuantity
        );
        const coinsAdded = payment.coins;
        const gemsAdded = payment.gems;
        const verifiedOrderId = String(verification.orderId ?? "");

        const creditedNow = await db.runTransaction(async (tx) => {
          const [tokenSnap, userSnap, pendSnap] = await tx.getAll(
            globalTokenPath,
            userPath,
            pendingPath
          );
          if (tokenSnap.exists) {
            if (pendSnap.exists) tx.delete(pendingPath);
            return false;
          }
          const uData = userSnap.exists ? userSnap.data() : undefined;
          if (uData?.deletingAccount === true) {
            throw new ApiError("failed-precondition", "Account deletion is in progress.");
          }
          const prevPurchasedCoins = Math.max(0, Math.floor(Number(uData?.purchasedCoins ?? 0)));
          const prevPurchasedGems = Math.max(0, Math.floor(Number(uData?.purchasedGems ?? 0)));
          const prevEarnedCoins =
            uData?.earnedCoins !== undefined
              ? Math.max(0, Math.floor(Number(uData.earnedCoins)))
              : Math.max(0, Number(uData?.sparkCoins ?? 100) - 100 - prevPurchasedCoins);
          const prevSpentCoins = Math.max(0, Math.floor(Number(uData?.spentCoins ?? 0)));
          const prevEarnedGems =
            uData?.earnedGems !== undefined
              ? Math.max(0, Math.floor(Number(uData.earnedGems)))
              : Math.max(0, Number(uData?.sparkGems ?? 0) - prevPurchasedGems);
          const prevSpentGems = Math.max(0, Math.floor(Number(uData?.spentGems ?? 0)));
          const nextPurchasedCoins = prevPurchasedCoins + coinsAdded;
          const nextPurchasedGems = prevPurchasedGems + gemsAdded;
          const newSparkCoins = Math.max(0, 100 + nextPurchasedCoins + prevEarnedCoins - prevSpentCoins);
          const newSparkGems = Math.max(0, nextPurchasedGems + prevEarnedGems - prevSpentGems);

          tx.create(globalTokenPath, {
            userId: uid,
            productId: candidate.productId,
            orderId: verifiedOrderId,
            ...payment.record,
            verifiedAt: SERVER_TIMESTAMP,
          });
          tx.create(userReceiptPath, {
            userId: uid,
            tokenHash,
            productId: candidate.productId,
            orderId: verifiedOrderId,
            ...payment.record,
            status: payment.status,
            verifiedAt: SERVER_TIMESTAMP,
          });
          if (!payment.record.refunded && verification.consumptionState !== 1) {
            queuePlayDelivery(tx, tokenHash, uid, candidate.productId, candidate.purchaseToken);
          }
          if (pendSnap.exists) tx.delete(pendingPath);
          tx.set(
            userPath,
            {
              ...(!userSnap.exists
                ? {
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
                    createdAt: SERVER_TIMESTAMP,
                  }
                : {}),
              userId: uid,
              sparkCoins: newSparkCoins,
              sparkGems: newSparkGems,
              purchasedCoins: nextPurchasedCoins,
              purchasedGems: nextPurchasedGems,
              earnedCoins: prevEarnedCoins,
              spentCoins: prevSpentCoins,
              earnedGems: prevEarnedGems,
              spentGems: prevSpentGems,
              updatedAt: SERVER_TIMESTAMP,
            },
            { merge: true }
          );
          return payment.remaining > 0;
        });
        if (creditedNow) newlyCreditedCount++;
        if (!payment.record.refunded && verification.consumptionState !== 1) {
          await deliverPlayPurchase(db, accessToken, env.PLAY_PACKAGE_NAME,
            `${PLAY_DELIVERY_JOBS}/${tokenHash}`, candidate.productId, candidate.purchaseToken).catch(() => {
            console.warn("Google Play purchase delivery queued for retry");
          });
        }
      }
    } catch {
      // Transient Play API failures for a single token do not abort reconciliation
    }
  }

  const finalUserSnap = await db.getDoc(userPath);
  const uData = finalUserSnap.data();
  return {
    processedPendingCount: candidateTokens.size,
    newlyCreditedCount,
    pendingCount,
    refundedCount,
    pendingProductIds,
    refundedTokenHashes,
    serverSparkCoins: Number(uData?.sparkCoins ?? 100),
    serverSparkGems: Number(uData?.sparkGems ?? 0),
    serverPurchasedCoins: Number(uData?.purchasedCoins ?? 0),
    serverPurchasedGems: Number(uData?.purchasedGems ?? 0),
    earnedCoins: Number(uData?.earnedCoins ?? 0),
    spentCoins: Number(uData?.spentCoins ?? 0),
    earnedGems: Number(uData?.earnedGems ?? 0),
    spentGems: Number(uData?.spentGems ?? 0),
    heldCoins: Number(uData?.heldCoins ?? 0),
    heldGems: Number(uData?.heldGems ?? 0),
    heldReason: String(uData?.heldReason ?? ""),
    pendingSpendConflict: Boolean(uData?.pendingSpendConflict ?? false),
  };
}

async function handleSyncCloudWallet(
  db: FirestoreRestClient,
  uid: string,
  data: DocData
) {
  await enforceRateLimit(db, uid, "syncCloudWallet", 15, 60_000);

  const rawEvents = Array.isArray(data.events)
    ? (data.events as Array<Record<string, unknown>>).slice(0, 150)
    : [];
  const rawRevertIds = Array.isArray(data.revertEventIds)
    ? (data.revertEventIds as unknown[])
        .map((v) => String(v ?? "").trim())
        .filter((id) => /^[a-zA-Z0-9_:\-]{4,128}$/.test(id))
        .slice(0, 100)
    : [];

  if (rawEvents.length > 0 && rawRevertIds.length > 0) {
    throw new ApiError("invalid-argument", "Sync rewards and resolve spending in separate requests.");
  }

  const parsedEvents: IncomingCurrencyEvent[] = [];
  for (const raw of rawEvents) {
    const eventId = String(raw?.eventId ?? "").trim();
    const direction = String(raw?.direction ?? "").trim();
    const sourceType = String(raw?.sourceType ?? "").trim();
    const sourceId = String(raw?.sourceId ?? "").trim();
    const coinsDelta = Math.max(0, Math.floor(Number(raw?.coinsDelta ?? 0)));
    const gemsDelta = Math.max(0, Math.floor(Number(raw?.gemsDelta ?? 0)));
    const epochDay = Math.max(0, Math.floor(Number(raw?.epochDay ?? 0)));
    const createdAtMillis = Math.max(0, Math.floor(Number(raw?.createdAtMillis ?? Date.now())));

    if (
      !/^[a-zA-Z0-9_:\-]{4,128}$/.test(eventId) ||
      (direction !== "EARN" && direction !== "SPEND") ||
      !/^[A-Z_]{1,48}$/.test(sourceType) ||
      sourceId.length > 128 ||
      !Number.isFinite(coinsDelta) ||
      !Number.isFinite(gemsDelta)
    ) {
      continue;
    }

    const sourceIdHash = sourceType === "MISTAKE_MASTERY" ? await sha256Hex(sourceId) : undefined;
    parsedEvents.push({
      eventId,
      direction,
      sourceType,
      sourceId,
      sourceIdHash,
      claimKey: null,
      coinsDelta,
      gemsDelta,
      epochDay,
      createdAtMillis,
      metadata: parseMetadataJson(raw?.metadataJson),
    });
  }

  const userPath = `users/${uid}`;
  const orderedEvents = parsedEvents.sort(
    (a, b) => Number(b.sourceType === "LEGACY_BALANCE") - Number(a.sourceType === "LEGACY_BALANCE")
  );
  const evidencePathsForEvents = [...new Set(orderedEvents.flatMap(evidencePaths))];
  const transferDay = Math.floor(Date.now() / 86_400_000);

  return await db.runTransaction(async (tx) => {
    const profileSnapshot = await tx.get(userPath);
    const profile = profileSnapshot.data();
    if (profile?.deletingAccount === true) {
      throw new ApiError("failed-precondition", "Account deletion is in progress.");
    }
    const snapshotId = String(profile?.backupSnapshotId ?? "");
    const backupPath = /^[a-zA-Z0-9_-]{1,128}$/.test(snapshotId)
      ? `${userPath}/backup_snapshots/${snapshotId}`
      : userPath;
    const savedEvidence = await tx.getAll(...evidencePathsForEvents.map((path) => `${backupPath}/${path}`));
    const evidence = new Map<string, DocData>();
    for (const doc of savedEvidence) {
      const docData = doc.data();
      if (doc.exists && docData) {
        evidence.set(`${doc.parentId}/${doc.id}`, docData);
      }
    }

    const fallbackDays = new Set(
      orderedEvents
        .filter((ev) => SESSION_EVIDENCE_SOURCES.has(ev.sourceType) && !ev.metadata.sessionTimestamp)
        .map((ev) => ev.epochDay)
    );
    const fallbackSessions = new Map<number, DocData[]>();
    for (const day of fallbackDays) {
      const saved = await tx.query(`${backupPath}/sessions`, [{ field: "epochDay", op: "EQUAL", value: day }], 500);
      fallbackSessions.set(
        day,
        saved.map((doc) => doc.data() ?? {})
      );
    }

    const eventPaths = new Set<string>();
    const claimPaths = new Set<string>();

    const evaluatedList = orderedEvents.map((ev) => {
      const price = evaluateIncomingEvent(ev);
      const activity = price.valid
        ? validateActivity(ev, profileSnapshot.data(), evidence, fallbackSessions.get(ev.epochDay) ?? [])
        : { claimKey: null };
      return {
        ev: { ...ev, claimKey: activity.claimKey },
        evalRes: activity.reason
          ? { valid: false, heldReason: activity.reason, serverCoins: 0, serverGems: 0 }
          : price,
      };
    });

    for (const { ev, evalRes } of evaluatedList) {
      eventPaths.add(`${userPath}/currency_events/${await safeFirestoreDocId(ev.eventId)}`);
      if (ev.claimKey) {
        claimPaths.add(`${userPath}/claimed_rewards/${await safeFirestoreDocId(ev.claimKey)}`);
      }
      if (ev.sourceType === "DAILY_CHALLENGE_MEDAL") {
        for (const medal of Object.keys(DAILY_MEDAL_BONUSES)) {
          claimPaths.add(`${userPath}/claimed_rewards/daily_medal:${ev.epochDay}:${medal}`);
        }
      }
      if (evalRes.extraClaimKey) {
        claimPaths.add(`${userPath}/claimed_rewards/${await safeFirestoreDocId(evalRes.extraClaimKey)}`);
      }
    }

    const revertPaths: string[] = [];
    for (const revId of rawRevertIds) {
      const rp = `${userPath}/currency_events/${await safeFirestoreDocId(revId)}`;
      eventPaths.add(rp);
      revertPaths.push(rp);
    }

    const needActiveSpends =
      rawRevertIds.length > 0 ||
      profileSnapshot.data()?.pendingSpendConflict === true ||
      orderedEvents.length > 0;
    const staticPaths = [userPath, ...eventPaths, ...claimPaths];
    const [activeSpendsSnap, flatSnaps] = await Promise.all([
      needActiveSpends
        ? tx.query(
            `${userPath}/currency_events`,
            [
              { field: "direction", op: "EQUAL", value: "SPEND" },
              { field: "syncStatus", op: "EQUAL", value: "ACCEPTED" },
            ],
            100
          )
        : Promise.resolve([]),
      staticPaths.length > 0 ? tx.getAll(...staticPaths) : Promise.resolve([]),
    ]);

    const snapByPath = new Map<string, FirestoreDocSnapshot>();
    flatSnaps.forEach((s) => snapByPath.set(s.path, s));

    const extraClaimPaths = new Set<string>();
    for (const revPath of revertPaths) {
      const revSnap = snapByPath.get(revPath);
      const revClaimKey = revSnap?.exists ? String(revSnap.data()?.claimKey ?? "").trim() : "";
      if (revClaimKey) {
        const cPath = `${userPath}/claimed_rewards/${await safeFirestoreDocId(revClaimKey)}`;
        if (!snapByPath.has(cPath)) extraClaimPaths.add(cPath);
      }
    }
    if (extraClaimPaths.size > 0) {
      const extraSnaps = await tx.getAll(...extraClaimPaths);
      extraSnaps.forEach((s) => snapByPath.set(s.path, s));
    }

    const userSnap = snapByPath.get(userPath);
    const uData = userSnap?.exists ? userSnap.data() : undefined;

    const purchasedCoins = Math.max(0, Math.floor(Number(uData?.purchasedCoins ?? 0)));
    const purchasedGems = Math.max(0, Math.floor(Number(uData?.purchasedGems ?? 0)));
    let earnedCoins =
      uData?.earnedCoins !== undefined
        ? Math.max(0, Math.floor(Number(uData.earnedCoins)))
        : Math.max(0, Math.floor(Number(uData?.sparkCoins ?? 100)) - 100 - purchasedCoins);
    let spentCoins = Math.max(0, Math.floor(Number(uData?.spentCoins ?? 0)));
    let earnedGems =
      uData?.earnedGems !== undefined
        ? Math.max(0, Math.floor(Number(uData.earnedGems)))
        : Math.max(0, Math.floor(Number(uData?.sparkGems ?? 0)) - purchasedGems);
    let spentGems = Math.max(0, Math.floor(Number(uData?.spentGems ?? 0)));
    let heldCoins = Math.max(0, Math.floor(Number(uData?.heldCoins ?? 0)));
    let heldGems = Math.max(0, Math.floor(Number(uData?.heldGems ?? 0)));
    let heldReason = String(uData?.heldReason ?? "");
    const sameTransferDay = Number(uData?.offlineTransferDay) === transferDay;
    let transferredCoins = sameTransferDay ? Number(uData?.offlineTransferCoins ?? 0) : 0;
    let transferredGems = sameTransferDay ? Number(uData?.offlineTransferGems ?? 0) : 0;
    let streakFreezes = Math.max(0, Math.floor(Number(uData?.streakFreezes ?? 1)));
    let prestigeStars = Math.max(0, Math.floor(Number(uData?.prestigeStars ?? 0)));
    const unlockedSet = new Set<string>(
      Array.isArray(uData?.unlockedRewardIds) ? (uData!.unlockedRewardIds as string[]) : []
    );

    const claimedInTx = new Set<string>();
    const eventsInTx = new Set<string>();
    const revertedInTx = new Set<string>();
    const claimPathMap = new Map<string, string>();

    const getClaimPath = async (key: string) => {
      const existing = claimPathMap.get(key);
      if (existing) return existing;
      const built = `${userPath}/claimed_rewards/${await safeFirestoreDocId(key)}`;
      claimPathMap.set(key, built);
      return built;
    };

    const isClaimUsed = async (key: string): Promise<boolean> => {
      const path = await getClaimPath(key);
      return claimedInTx.has(path) || Boolean(snapByPath.get(path)?.exists);
    };

    const acceptedEventIds: string[] = [];
    const heldEventIds: string[] = [];
    const revertedEventIds: string[] = [];
    const revokedRewardIds: string[] = [];
    let streakFreezeRefundCount = 0;
    let prestigeStarRefundCount = 0;

    const activeSpendMap = new Map<
      string,
      {
        eventId: string;
        sourceType: string;
        sourceId: string;
        coinsDelta: number;
        gemsDelta: number;
        createdAtMillis: number;
      }
    >();
    activeSpendsSnap.forEach((d) => {
      const sd = d.data() ?? {};
      if (sd.sourceType === "LEGACY_SPEND") return;
      activeSpendMap.set(d.id, {
        eventId: String(sd.eventId ?? d.id),
        sourceType: String(sd.sourceType ?? ""),
        sourceId: String(sd.sourceId ?? ""),
        coinsDelta: Math.max(0, Math.floor(Number(sd.coinsDelta ?? 0))),
        gemsDelta: Math.max(0, Math.floor(Number(sd.gemsDelta ?? 0))),
        createdAtMillis: Math.max(0, Math.floor(Number(sd.createdAtMillis ?? 0))),
      });
    });

    for (const revId of rawRevertIds) {
      const docId = await safeFirestoreDocId(revId);
      if (!uData?.pendingSpendConflict || revertedInTx.has(docId)) continue;
      revertedInTx.add(docId);
      const revPath = `${userPath}/currency_events/${docId}`;
      const revSnap = snapByPath.get(revPath);
      if (!revSnap?.exists) continue;
      const revData = revSnap.data()!;
      if (
        revData.direction !== "SPEND" ||
        revData.syncStatus !== "ACCEPTED" ||
        revData.sourceType === "LEGACY_SPEND"
      ) {
        continue;
      }

      const cDelta = Math.max(0, Math.floor(Number(revData.coinsDelta ?? 0)));
      const gDelta = Math.max(0, Math.floor(Number(revData.gemsDelta ?? 0)));
      spentCoins = Math.max(0, spentCoins - cDelta);
      spentGems = Math.max(0, spentGems - gDelta);
      activeSpendMap.delete(docId);

      const sType = String(revData.sourceType ?? "");
      const sId = String(revData.sourceId ?? "");
      if ((sType === "MASCOT_PURCHASE" || sType === "REWARD_PURCHASE") && sId) {
        unlockedSet.delete(sId);
        revokedRewardIds.push(sId);
      } else if (sType === "STREAK_FREEZE_BUY") {
        streakFreezes = Math.max(0, streakFreezes - 1);
        streakFreezeRefundCount++;
      } else if (sType === "PRESTIGE_STAR_BUY") {
        prestigeStars = Math.max(0, prestigeStars - 1);
        prestigeStarRefundCount++;
      }

      const revClaimKey = revData.claimKey ? String(revData.claimKey).trim() : "";
      if (revClaimKey) {
        const cPath = await getClaimPath(revClaimKey);
        if (snapByPath.get(cPath)?.exists) tx.delete(cPath);
      }

      tx.update(revPath, {
        syncStatus: "REVERTED",
        revertedAt: SERVER_TIMESTAMP,
      });
      revertedEventIds.push(String(revData.eventId ?? revId));
    }

    for (const { ev, evalRes } of evaluatedList) {
      const docId = await safeFirestoreDocId(ev.eventId);
      if (eventsInTx.has(docId)) continue;
      eventsInTx.add(docId);
      const evPath = `${userPath}/currency_events/${docId}`;
      const existingEvSnap = snapByPath.get(evPath);

      if (existingEvSnap?.exists) {
        const st = String(existingEvSnap.data()?.syncStatus ?? "ACCEPTED");
        if (st === "HELD") heldEventIds.push(ev.eventId);
        else acceptedEventIds.push(ev.eventId);
        continue;
      }

      if (!evalRes.valid) {
        if (ev.direction === "EARN") {
          heldCoins += Math.max(0, ev.coinsDelta);
          heldGems += Math.max(0, ev.gemsDelta);
        }
        heldReason = evalRes.heldReason || "Suspicious offline currency event held for review.";
        tx.create(evPath, {
          userId: uid,
          eventId: ev.eventId,
          direction: ev.direction,
          sourceType: ev.sourceType,
          sourceId: ev.sourceId,
          claimKey: ev.claimKey,
          coinsDelta: ev.coinsDelta,
          gemsDelta: ev.gemsDelta,
          serverCoinsDelta: 0,
          serverGemsDelta: 0,
          epochDay: ev.epochDay,
          createdAtMillis: ev.createdAtMillis,
          syncStatus: "HELD",
          heldReason,
          recordedAt: SERVER_TIMESTAMP,
        });
        heldEventIds.push(ev.eventId);
        continue;
      }

      if (ev.claimKey && (await isClaimUsed(ev.claimKey))) {
        if (ev.direction === "EARN") {
          heldCoins += Math.max(0, ev.coinsDelta);
          heldGems += Math.max(0, ev.gemsDelta);
          heldReason = `Duplicate reward claim blocked (${ev.sourceType}).`;
          tx.create(evPath, {
            userId: uid,
            eventId: ev.eventId,
            direction: ev.direction,
            sourceType: ev.sourceType,
            sourceId: ev.sourceId,
            claimKey: ev.claimKey,
            coinsDelta: ev.coinsDelta,
            gemsDelta: ev.gemsDelta,
            serverCoinsDelta: 0,
            serverGemsDelta: 0,
            epochDay: ev.epochDay,
            createdAtMillis: ev.createdAtMillis,
            syncStatus: "HELD",
            heldReason,
            recordedAt: SERVER_TIMESTAMP,
          });
          heldEventIds.push(ev.eventId);
        } else {
          tx.create(evPath, {
            userId: uid,
            eventId: ev.eventId,
            direction: ev.direction,
            sourceType: ev.sourceType,
            sourceId: ev.sourceId,
            claimKey: ev.claimKey,
            coinsDelta: 0,
            gemsDelta: 0,
            serverCoinsDelta: 0,
            serverGemsDelta: 0,
            epochDay: ev.epochDay,
            createdAtMillis: ev.createdAtMillis,
            syncStatus: "DUPLICATE_IGNORED",
            recordedAt: SERVER_TIMESTAMP,
          });
          acceptedEventIds.push(ev.eventId);
        }
        continue;
      }

      let finalServerCoins = evalRes.serverCoins;
      let finalServerGems = evalRes.serverGems;
      const existingExtraClaim = Boolean(
        evalRes.extraClaimKey && (await isClaimUsed(evalRes.extraClaimKey))
      );

      if (ev.sourceType === "DAILY_CHALLENGE_MEDAL") {
        let previous = 0;
        for (const [medal, reward] of Object.entries(DAILY_MEDAL_BONUSES)) {
          if (await isClaimUsed(`daily_medal:${ev.epochDay}:${medal}`)) {
            previous = Math.max(previous, reward);
          }
        }
        finalServerCoins = Math.max(0, finalServerCoins - previous);
      }

      if (ev.sourceType === "LEGACY_BALANCE") {
        const solved = Math.max(0, Number(uData?.totalSolved ?? 0));
        const xp = Math.max(0, Number(uData?.xp ?? 0));
        finalServerCoins = Math.max(
          0,
          Math.min(ev.coinsDelta, 25_000, 300 + solved * 6 + Math.floor(xp / 2)) -
            Math.max(0, earnedCoins - spentCoins)
        );
        finalServerGems = Math.max(
          0,
          Math.min(ev.gemsDelta, 500, Math.floor(xp / 100) + Math.floor(solved / 15)) -
            Math.max(0, earnedGems - spentGems)
        );
      }

      if (existingExtraClaim) {
        if (ev.sourceType === "LEVEL_UP_BONUS") {
          tx.create(evPath, {
            userId: uid,
            eventId: ev.eventId,
            direction: ev.direction,
            sourceType: ev.sourceType,
            sourceId: ev.sourceId,
            claimKey: ev.claimKey,
            coinsDelta: 0,
            gemsDelta: 0,
            serverCoinsDelta: 0,
            serverGemsDelta: 0,
            epochDay: ev.epochDay,
            createdAtMillis: ev.createdAtMillis,
            syncStatus: "HELD",
            heldReason: "Duplicate 5-level gem milestone blocked.",
            recordedAt: SERVER_TIMESTAMP,
          });
          heldCoins += Math.max(0, ev.coinsDelta);
          heldGems += Math.max(0, ev.gemsDelta);
          heldReason = "Duplicate 5-level gem milestone blocked.";
          heldEventIds.push(ev.eventId);
          continue;
        } else {
          finalServerGems = 0;
        }
      }

      if (ev.sourceType === "LEGACY_SPEND") {
        finalServerCoins = Math.max(
          0,
          Math.min(ev.coinsDelta - spentCoins, 100 + purchasedCoins + earnedCoins - spentCoins)
        );
        finalServerGems = Math.max(
          0,
          Math.min(ev.gemsDelta - spentGems, purchasedGems + earnedGems - spentGems)
        );
      }

      if (ev.direction === "EARN") {
        const capped = limitOfflineTransfer(finalServerCoins, finalServerGems, transferredCoins, transferredGems);
        const hitTransferLimit = capped.coins < finalServerCoins || capped.gems < finalServerGems;
        finalServerCoins = capped.coins;
        finalServerGems = capped.gems;
        transferredCoins += finalServerCoins;
        transferredGems += finalServerGems;
        const excessCoins = Math.max(0, ev.coinsDelta - finalServerCoins);
        const excessGems = Math.max(0, ev.gemsDelta - finalServerGems);
        if (excessCoins > 0 || excessGems > 0) {
          heldCoins += excessCoins;
          heldGems += excessGems;
          heldReason = hitTransferLimit
            ? "Some offline rewards exceeded the daily cloud transfer limit. Contact support if you need help."
            : `Adjusted offline reward (${ev.sourceType}) to match official values.`;
        }
        earnedCoins += finalServerCoins;
        earnedGems += finalServerGems;
      } else {
        spentCoins += finalServerCoins;
        spentGems += finalServerGems;
        if (ev.sourceType !== "LEGACY_SPEND") {
          activeSpendMap.set(docId, {
            eventId: ev.eventId,
            sourceType: ev.sourceType,
            sourceId: ev.sourceId,
            coinsDelta: evalRes.serverCoins,
            gemsDelta: finalServerGems,
            createdAtMillis: ev.createdAtMillis,
          });
        }
      }

      if (ev.claimKey) {
        const cPath = await getClaimPath(ev.claimKey);
        claimedInTx.add(cPath);
        tx.create(cPath, {
          userId: uid,
          claimKey: ev.claimKey,
          sourceType: ev.sourceType,
          eventId: ev.eventId,
          claimedAt: SERVER_TIMESTAMP,
        });
      }
      if (evalRes.extraClaimKey && !existingExtraClaim) {
        const exPath = await getClaimPath(evalRes.extraClaimKey);
        claimedInTx.add(exPath);
        tx.create(exPath, {
          userId: uid,
          claimKey: evalRes.extraClaimKey,
          sourceType: ev.sourceType,
          eventId: ev.eventId,
          claimedAt: SERVER_TIMESTAMP,
        });
      }

      tx.create(evPath, {
        userId: uid,
        eventId: ev.eventId,
        direction: ev.direction,
        sourceType: ev.sourceType,
        sourceId: ev.sourceId,
        claimKey: ev.claimKey,
        coinsDelta: finalServerCoins,
        gemsDelta: finalServerGems,
        epochDay: ev.epochDay,
        createdAtMillis: ev.createdAtMillis,
        metadataJson: JSON.stringify(ev.metadata ?? {}).slice(0, 1000),
        syncStatus: "ACCEPTED",
        recordedAt: SERVER_TIMESTAMP,
      });
      acceptedEventIds.push(ev.eventId);
    }

    const maxSpendableCoins = 100 + purchasedCoins + earnedCoins;
    const maxSpendableGems = purchasedGems + earnedGems;
    const overspendCoins = Math.max(0, spentCoins - maxSpendableCoins);
    const overspendGems = Math.max(0, spentGems - maxSpendableGems);
    const overspendConflict = overspendCoins > 0 || overspendGems > 0;
    const nextSparkCoins = Math.max(0, maxSpendableCoins - spentCoins);
    const nextSparkGems = Math.max(0, maxSpendableGems - spentGems);

    if (overspendConflict && !heldReason) {
      heldReason = "Two devices spent more currency than owned. Choose which recent unlock(s) to keep.";
    }

    const userPatch: DocData = {
      userId: uid,
      sparkCoins: nextSparkCoins,
      sparkGems: nextSparkGems,
      purchasedCoins,
      purchasedGems,
      earnedCoins,
      spentCoins,
      earnedGems,
      spentGems,
      heldCoins,
      heldGems,
      heldReason: heldReason.slice(0, 300),
      pendingSpendConflict: overspendConflict,
      offlineTransferDay: transferDay,
      offlineTransferCoins: transferredCoins,
      offlineTransferGems: transferredGems,
      updatedAt: SERVER_TIMESTAMP,
    };
    if (revokedRewardIds.length > 0) {
      userPatch.unlockedRewardIds = Array.from(unlockedSet).slice(0, 300);
    }
    if (streakFreezeRefundCount > 0) userPatch.streakFreezes = streakFreezes;
    if (prestigeStarRefundCount > 0) userPatch.prestigeStars = prestigeStars;

    if (userSnap?.exists) {
      tx.update(userPath, userPatch);
    } else {
      tx.set(userPath, {
        ...userPatch,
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
        createdAt: SERVER_TIMESTAMP,
      });
    }

    const conflictingEvents = overspendConflict
      ? Array.from(activeSpendMap.values())
          .sort((a, b) => b.createdAtMillis - a.createdAtMillis)
          .slice(0, 30)
      : [];

    return {
      sparkCoins: nextSparkCoins,
      sparkGems: nextSparkGems,
      purchasedCoins,
      purchasedGems,
      earnedCoins,
      spentCoins,
      earnedGems,
      spentGems,
      heldCoins,
      heldGems,
      heldReason,
      overspendConflict,
      overspendCoins,
      overspendGems,
      acceptedEventIds,
      heldEventIds,
      revertedEventIds,
      revokedRewardIds,
      streakFreezeRefundCount,
      prestigeStarRefundCount,
      conflictingEvents,
    };
  });
}

async function handleStartLeaderboardChallenge(
  db: FirestoreRestClient,
  uid: string,
  data: DocData
) {
  await enforceRateLimit(db, uid, "startLeaderboardChallenge", 10, 60_000);
  const mode = String(data.mode ?? "").trim();
  const difficulty = String(data.difficulty ?? "").trim();
  const durationSeconds = Number(data.durationSeconds ?? 120);
  const operationFilter = String(data.operationFilter ?? "MIXED").trim();
  const requestedWeekKey = String(data.weekKey ?? "").trim();

  if (
    !ALLOWED_GAME_MODES.has(mode) ||
    !(difficulty in DIFFICULTY_BASE_XP) ||
    !ALLOWED_OPERATIONS.has(operationFilter) ||
    !Number.isInteger(durationSeconds) ||
    durationSeconds < 0 ||
    durationSeconds > 600
  ) {
    throw new ApiError("invalid-argument", "Invalid challenge parameters.");
  }

  const currentUtcWeek = serverUtcWeekNumber();
  const weekMatch = /^w_(\d+)$/.exec(requestedWeekKey);
  const resolvedWeekKey =
    weekMatch && Math.abs(Number(weekMatch[1]) - currentUtcWeek) <= 1
      ? requestedWeekKey
      : `w_${currentUtcWeek}`;

  const toOptionalInt = (v: unknown): number | undefined => {
    const n = Number(v);
    return Number.isInteger(n) ? n : undefined;
  };
  const genOptions = {
    tableMin: toOptionalInt(data.tableMin),
    tableMax: toOptionalInt(data.tableMax),
    cubeMin: toOptionalInt(data.cubeMin),
    cubeMax: toOptionalInt(data.cubeMax),
    squareMin: toOptionalInt(data.squareMin),
    squareMax: toOptionalInt(data.squareMax),
    drillFocus: data.drillFocus ? String(data.drillFocus).trim() : undefined,
  };

  const questionCount = durationSeconds >= 180 || mode === "SURVIVAL" ? 220 : 150;
  const questions: StoredChallengeQuestion[] = [];
  for (let i = 0; i < questionCount; i++) {
    const tier = Math.min(4, 1 + Math.floor(i / 18));
    questions.push(generateServerQuestion(i + 1, difficulty, operationFilter, tier, genOptions));
  }

  const issuedAtMs = Date.now();
  const maxRunSeconds = mode === "SURVIVAL" ? 600 : Math.max(durationSeconds, 30);
  const expiresAtMs = issuedAtMs + maxRunSeconds * 1000 + 180_000;
  const challengeId = `lc_${crypto.randomUUID().replace(/-/g, "")}`;

  await db.runTransaction(async (tx) => {
    const user = await tx.get(`users/${uid}`);
    if (user.data()?.deletingAccount === true) {
      throw new ApiError("failed-precondition", "Account deletion is in progress.");
    }
    tx.create(`users/${uid}/leaderboard_challenges/${challengeId}`, {
      userId: uid,
      weekKey: resolvedWeekKey,
      mode,
      difficulty,
      durationSeconds,
      operationFilter,
      issuedAtMs,
      expiresAtMs,
      consumed: false,
      questions,
      createdAt: SERVER_TIMESTAMP,
    });
  });

  return {
    challengeId,
    weekKey: resolvedWeekKey,
    issuedAtMs,
    expiresAtMs,
    questions: questions.map(({ qid, prompt, op, tier, hint }) => ({
      qid,
      prompt,
      op,
      tier,
      hint,
    })),
  };
}

async function handlePublishWeeklyLeaderboard(
  db: FirestoreRestClient,
  uid: string,
  data: DocData
) {
  if (data.sessions !== undefined) {
    throw new ApiError(
      "invalid-argument",
      "Raw client session summaries are not accepted; submit a server-issued challengeId."
    );
  }

  await enforceRateLimit(db, uid, "publishWeeklyLeaderboard", 15, 60_000);

  const rawWeekKey = String(data.weekKey ?? "").trim();
  const weekMatch = /^w_(\d+)$/.exec(rawWeekKey);
  if (!weekMatch) {
    throw new ApiError("invalid-argument", "Invalid weekKey format.");
  }

  const requestedWeekNum = Number(weekMatch[1]);
  const currentUtcWeek = serverUtcWeekNumber();
  if (!Number.isInteger(requestedWeekNum) || Math.abs(requestedWeekNum - currentUtcWeek) > 1) {
    throw new ApiError("failed-precondition", "Leaderboard submissions are only open for the active week.");
  }

  const rawChallengeId = data.challengeId ? String(data.challengeId).trim() : "";
  const hasChallengeSubmission = rawChallengeId.length > 0;
  if (hasChallengeSubmission && !/^[a-zA-Z0-9_-]{8,64}$/.test(rawChallengeId)) {
    throw new ApiError("invalid-argument", "Invalid challengeId format.");
  }

  const userPath = `users/${uid}`;
  const lbSessionsCol = `${userPath}/leaderboard_sessions`;
  const lbPath = `weekly_leaderboard/${rawWeekKey}_${uid}`;

  if (hasChallengeSubmission) {
    const rawAnswers = Array.isArray(data.answers)
      ? (data.answers as SubmittedChallengeAnswer[]).slice(0, 300)
      : [];
    if (rawAnswers.length < 1) {
      throw new ApiError("invalid-argument", "Submitted challenge must include answered questions.");
    }

    const challengePath = `${userPath}/leaderboard_challenges/${rawChallengeId}`;
    const sessionDocPath = `${lbSessionsCol}/ls_${rawChallengeId}`;

    return await db.runTransaction(async (tx) => {
      const [challengeSnap, sessionSnap, userSnap, existingLb] = await tx.getAll(
        challengePath,
        sessionDocPath,
        userPath,
        lbPath
      );
      if (userSnap.data()?.deletingAccount === true) {
        throw new ApiError("failed-precondition", "Account deletion is in progress.");
      }

      if (!challengeSnap.exists) {
        throw new ApiError("not-found", "Leaderboard challenge was not issued by the server.");
      }
      const challengeData = challengeSnap.data()!;
      if (challengeData.userId !== uid || challengeData.weekKey !== rawWeekKey) {
        throw new ApiError("permission-denied", "Challenge does not match active player or week.");
      }
      if (challengeData.consumed === true || sessionSnap.exists) {
        throw new ApiError("already-exists", "This challenge session has already been recorded.");
      }

      const issuedAtMs = Number(challengeData.issuedAtMs ?? 0);
      const expiresAtMs = Number(challengeData.expiresAtMs ?? 0);
      const serverNowMs = Date.now();
      const actualElapsedMs = serverNowMs - issuedAtMs;
      if (actualElapsedMs < 5000) {
        throw new ApiError(
          "failed-precondition",
          "Challenge submitted too quickly to represent real gameplay."
        );
      }
      if (serverNowMs > expiresAtMs) {
        throw new ApiError("deadline-exceeded", "Challenge submission window has expired.");
      }

      const storedQuestions = Array.isArray(challengeData.questions)
        ? (challengeData.questions as StoredChallengeQuestion[])
        : [];
      const questionById = new Map<string, StoredChallengeQuestion>();
      storedQuestions.forEach((q) => {
        if (q?.qid) questionById.set(String(q.qid), q);
      });

      const seenQids = new Set<string>();
      let prevOffsetMs = 0;
      let correctCount = 0;
      let wrongCount = 0;
      let currentCombo = 0;
      let maxCombo = 0;
      let solvedSquare = false;

      for (const ans of rawAnswers) {
        const qid = String(ans.qid ?? "").trim();
        const submittedVal = Number(ans.answer);
        const offsetMs = Number(ans.answeredAtOffsetMs ?? -1);
        const q = questionById.get(qid);
        if (
          !q ||
          seenQids.has(qid) ||
          !Number.isInteger(submittedVal) ||
          !Number.isInteger(offsetMs) ||
          offsetMs < prevOffsetMs + 150 ||
          offsetMs > actualElapsedMs + 5000
        ) {
          continue;
        }
        seenQids.add(qid);
        prevOffsetMs = offsetMs;
        if (q.op === "SQUARES") solvedSquare = true;
        if (submittedVal === q.expectedAnswer) {
          correctCount++;
          currentCombo++;
          maxCombo = Math.max(maxCombo, currentCombo);
        } else {
          wrongCount++;
          currentCombo = 0;
        }
      }

      const totalAnswered = correctCount + wrongCount;
      if (totalAnswered < 1) {
        throw new ApiError("invalid-argument", "No valid timed answers were found in submission.");
      }

      const mode = String(challengeData.mode ?? "SPEED_DRILL");
      const difficulty = String(challengeData.difficulty ?? "EASY");
      const durationSeconds = Number(challengeData.durationSeconds ?? 120);
      const effectiveSeconds = Math.max(
        5,
        Math.min(durationSeconds > 0 ? durationSeconds : 600, Math.round(actualElapsedMs / 1000))
      );
      const computedQpm = correctCount / (effectiveSeconds / 60);
      if (computedQpm > 180) {
        throw new ApiError("failed-precondition", "Answer rate exceeds human speed threshold.");
      }

      const userData = userSnap.exists ? userSnap.data() : undefined;
      const baseXpPerCorrect = DIFFICULTY_BASE_XP[difficulty] ?? 4;
      const accuracy = Math.round((correctCount / totalAnswered) * 100);
      const accuracyBonus = accuracy >= 90 && totalAnswered >= 8 ? 25 : 0;
      let xpRaw = correctCount * baseXpPerCorrect + maxCombo * 2 + accuracyBonus;

      const equippedMascotId = String(userData?.equippedMascotId ?? "mascot_pip");
      if (equippedMascotId === "mascot_pip" && mode === "SPEED_DRILL") {
        xpRaw = Math.round(xpRaw * 1.1);
      } else if (equippedMascotId === "mascot_kibo" && solvedSquare) {
        xpRaw = Math.round(xpRaw * 1.2);
      } else if (
        equippedMascotId === "mascot_frost_queen" ||
        equippedMascotId === "mascot_freya" ||
        equippedMascotId === "mascot_cinderella" ||
        equippedMascotId === "mascot_aurelia" ||
        equippedMascotId === "mascot_wukong"
      ) {
        xpRaw = Math.round(xpRaw * 1.25);
      }

      const verifiedXp = Math.max(0, Math.min(2500, xpRaw));
      const cleanQpm = Number(computedQpm.toFixed(2));

      const rawCache =
        typeof userData?.weeklyLeaderboardCache === "object" &&
        userData.weeklyLeaderboardCache !== null
          ? (userData.weeklyLeaderboardCache as Record<string, { xp?: unknown; bestQpm?: unknown }>)
          : {};
      const cachedWeek = rawCache[rawWeekKey];
      const hasCachedWeek =
        cachedWeek != null &&
        Number.isFinite(Number(cachedWeek.xp)) &&
        Number.isFinite(Number(cachedWeek.bestQpm));

      let serverWeeklyXp = verifiedXp;
      let serverBestQpm = cleanQpm;
      if (hasCachedWeek) {
        serverWeeklyXp += Math.max(0, Number(cachedWeek.xp));
        serverBestQpm = Math.max(serverBestQpm, Math.min(180, Number(cachedWeek.bestQpm)));
      } else {
        const weekSessionsSnap = await tx.query(
          lbSessionsCol,
          [{ field: "weekKey", op: "EQUAL", value: rawWeekKey }],
          300
        );
        weekSessionsSnap.forEach((doc) => {
          const d = doc.data() ?? {};
          serverWeeklyXp += Math.max(0, Number(d.xpEarned ?? 0));
          serverBestQpm = Math.max(serverBestQpm, Math.min(180, Number(d.qpm ?? 0)));
        });
      }
      serverWeeklyXp = Math.min(2_000_000, Math.floor(serverWeeklyXp));
      serverBestQpm = Number(Math.min(180, serverBestQpm).toFixed(2));

      if (userSnap.exists) {
        const nextCache: Record<string, { xp: number; bestQpm: number }> = {};
        const weekEntries = Object.entries(rawCache)
          .filter(([wk]) => wk !== rawWeekKey)
          .slice(-2);
        for (const [wk, val] of weekEntries) {
          nextCache[wk] = {
            xp: Math.max(0, Math.floor(Number(val?.xp ?? 0))),
            bestQpm: Number(Math.min(180, Math.max(0, Number(val?.bestQpm ?? 0))).toFixed(2)),
          };
        }
        nextCache[rawWeekKey] = { xp: serverWeeklyXp, bestQpm: serverBestQpm };
        tx.update(userPath, { weeklyLeaderboardCache: nextCache });
      }

      const displayName = (String(userData?.displayName ?? "Speedster").trim() || "Speedster").slice(0, 30);
      const equippedHatId = String(userData?.equippedHatId ?? "hat_none").slice(0, 64) || "hat_none";
      const equippedColorId = String(userData?.equippedColorId ?? "color_default").slice(0, 64) || "color_default";
      const prestigeStars = Math.max(0, Math.min(5000, Math.floor(Number(userData?.prestigeStars ?? 0))));
      const botElo = Math.max(600, Math.min(5000, Math.floor(Number(userData?.botElo ?? 1000))));

      tx.update(challengePath, {
        consumed: true,
        consumedAt: SERVER_TIMESTAMP,
        correctCount,
        wrongCount,
        verifiedXp,
        qpm: cleanQpm,
      });

      tx.create(sessionDocPath, {
        userId: uid,
        challengeId: rawChallengeId,
        weekKey: rawWeekKey,
        timestampMillis: serverNowMs,
        mode,
        difficulty,
        correctCount,
        wrongCount,
        maxCombo,
        xpEarned: verifiedXp,
        qpm: cleanQpm,
        recordedAt: SERVER_TIMESTAMP,
      });

      if (existingLb.exists) {
        tx.update(lbPath, {
          displayName,
          equippedMascotId,
          equippedHatId,
          equippedColorId,
          prestigeStars,
          weeklyXp: serverWeeklyXp,
          bestQpm: serverBestQpm,
          botElo,
          updatedAt: SERVER_TIMESTAMP,
        });
      } else {
        tx.create(lbPath, {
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
          createdAt: SERVER_TIMESTAMP,
          updatedAt: SERVER_TIMESTAMP,
        });
      }

      return {
        weekKey: rawWeekKey,
        weeklyXp: serverWeeklyXp,
        bestQpm: serverBestQpm,
        sessionXpEarned: verifiedXp,
      };
    });
  }

  return db.runTransaction(async (tx) => {
    const [userSnap, existingLb] = await tx.getAll(userPath, lbPath);
    const userData = userSnap.exists ? userSnap.data() : undefined;
    if (userData?.deletingAccount === true) {
      throw new ApiError("failed-precondition", "Account deletion is in progress.");
    }

    const rawCache =
      typeof userData?.weeklyLeaderboardCache === "object" && userData.weeklyLeaderboardCache !== null
        ? (userData.weeklyLeaderboardCache as Record<string, { xp?: unknown; bestQpm?: unknown }>)
        : {};
    const cachedWeek = rawCache[rawWeekKey];
    let serverWeeklyXp = 0;
    let serverBestQpm = 0;

    if (
      cachedWeek != null &&
      Number.isFinite(Number(cachedWeek.xp)) &&
      Number.isFinite(Number(cachedWeek.bestQpm))
    ) {
      serverWeeklyXp = Math.max(0, Number(cachedWeek.xp));
      serverBestQpm = Math.min(180, Number(cachedWeek.bestQpm));
    } else {
      const weekSessionsSnap = await tx.query(
        lbSessionsCol,
        [{ field: "weekKey", op: "EQUAL", value: rawWeekKey }],
        300
      );
      weekSessionsSnap.forEach((doc) => {
        const d = doc.data() ?? {};
        serverWeeklyXp += Math.max(0, Number(d.xpEarned ?? 0));
        serverBestQpm = Math.max(serverBestQpm, Math.min(180, Number(d.qpm ?? 0)));
      });
    }
    serverWeeklyXp = Math.min(2_000_000, Math.floor(serverWeeklyXp));
    serverBestQpm = Number(Math.min(180, serverBestQpm).toFixed(2));

    const displayName =
      (String(userData?.displayName ?? data.displayName ?? "Speedster").trim() || "Speedster").slice(0, 30);
    const equippedMascotId =
      String(userData?.equippedMascotId ?? data.equippedMascotId ?? "mascot_pip").slice(0, 64) || "mascot_pip";
    const equippedHatId =
      String(userData?.equippedHatId ?? data.equippedHatId ?? "hat_none").slice(0, 64) || "hat_none";
    const equippedColorId =
      String(userData?.equippedColorId ?? data.equippedColorId ?? "color_default").slice(0, 64) || "color_default";
    const prestigeStars = Math.max(
      0,
      Math.min(5000, Math.floor(Number(userData?.prestigeStars ?? data.prestigeStars ?? 0)))
    );
    const botElo = Math.max(600, Math.min(5000, Math.floor(Number(userData?.botElo ?? data.botElo ?? 1000))));

    if (existingLb.exists) {
      tx.update(lbPath, {
        displayName,
        equippedMascotId,
        equippedHatId,
        equippedColorId,
        prestigeStars,
        weeklyXp: serverWeeklyXp,
        bestQpm: serverBestQpm,
        botElo,
        updatedAt: SERVER_TIMESTAMP,
      });
    } else {
      tx.create(lbPath, {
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
        createdAt: SERVER_TIMESTAMP,
        updatedAt: SERVER_TIMESTAMP,
      });
    }

    return {
      weekKey: rawWeekKey,
      weeklyXp: serverWeeklyXp,
      bestQpm: serverBestQpm,
    };
  });
}

const KNOWN_USER_SUBCOLLECTIONS = [
  "quests",
  "sessions",
  "missions",
  "op_stats",
  "memory_facts",
  "mistakes",
  "receipts",
  "currency_events",
  "pending_purchases",
  "claimed_rewards",
  "rate_limits",
  "leaderboard_sessions",
  "leaderboard_challenges",
];

const ACCOUNT_DELETION_JOBS = "account_deletion_jobs";
const DELETION_LEASE_MS = 2 * 60_000;

async function handleDeleteUserAccountData(
  env: Env,
  db: FirestoreRestClient,
  getToken: () => Promise<string>,
  uid: string,
  authTimeSec: number
) {
  const nowSec = Math.floor(Date.now() / 1000);
  if (!authTimeSec || nowSec - authTimeSec > RECENT_AUTH_MAX_AGE_SECONDS) {
    throw new ApiError(
      "failed-precondition",
      "REAUTH_REQUIRED: Please confirm your identity before permanently deleting your account."
    );
  }

  const jobPath = `${ACCOUNT_DELETION_JOBS}/${uid}`;
  await db.runTransaction(async (tx) => {
    const job = await tx.get(jobPath);
    if (!job.exists) {
      tx.set(`users/${uid}`, { deletingAccount: true }, { merge: true });
      tx.create(jobPath, { nextAttemptMillis: 0 });
    }
  });
  return advanceAccountDeletion(env, db, getToken, uid);
}

export async function advanceAccountDeletion(
  env: Env,
  db: FirestoreRestClient,
  getToken: () => Promise<string>,
  uid: string
) {
  const userPath = `users/${uid}`;
  const jobPath = `${ACCOUNT_DELETION_JOBS}/${uid}`;
  const now = Date.now();
  const job = await db.runTransaction(async (tx) => {
    const snap = await tx.get(jobPath);
    const data = snap.data();
    if (data && Number(data.nextAttemptMillis) <= now) {
      tx.update(jobPath, { nextAttemptMillis: now + DELETION_LEASE_MS });
      return { data, acquired: true };
    }
    return { data, acquired: false };
  });
  const purgeAfter = Number(job.data?.purgeAfterMillis ?? 0);
  if (!job.acquired) {
    const stillRunning = purgeAfter === 0 && !!job.data;
    return { deleted: !stillRunning, continuationRequired: stillRunning, retryLater: stillRunning };
  }

  try {
    if (purgeAfter > 0) {
      await db.deleteDocs([userPath, jobPath]);
      return { deleted: true, continuationRequired: false };
    }

    if (!(await cleanDeletedAccountData(db, uid))) {
      await db.updateDoc(jobPath, { nextAttemptMillis: 0 });
      return { deleted: false, continuationRequired: true };
    }

    // The job survives a failure after Auth deletion. Redact the profile and
    // keep the write lock until previously issued ID tokens have expired.
    const accessToken = await getToken();
    await deleteFirebaseAuthUser(accessToken, env.FIREBASE_PROJECT_ID, uid);
    const purgeAfterMillis = Date.now() + 65 * 60_000;
    await db.runTransaction(async (tx) => {
      tx.set(userPath, { deletingAccount: true });
      tx.set(jobPath, { purgeAfterMillis, nextAttemptMillis: purgeAfterMillis });
    });
    return { deleted: true, continuationRequired: false };
  } catch (err) {
    console.error("Account deletion job will retry", { phase: purgeAfter > 0 ? "purge" : "cleanup" });
    // The lease expires even when the failure prevents another database write.
    throw err;
  }
}

async function cleanDeletedAccountData(db: FirestoreRestClient, uid: string): Promise<boolean> {
  const userPath = `users/${uid}`;
  let budget = 28;
  const discovered = await db.listCollectionIds(userPath);
  budget--;
  const collections = new Set([...KNOWN_USER_SUBCOLLECTIONS, ...discovered]);
  if (collections.delete("backup_snapshots")) {
    const snapshots = await db.queryCollection(`${userPath}/backup_snapshots`, [], 2);
    budget--;
    for (const snapshot of snapshots) {
      const subcollections = await db.listCollectionIds(snapshot.path);
      budget--;
      for (const collection of subcollections) {
        if (!(await clearCollection(`${snapshot.path}/${collection}`))) return false;
      }
      if (budget < 1) return false;
      await db.deleteDocs([snapshot.path]);
      budget--;
    }
    if (snapshots.length === 2) return false;
  }
  for (const name of collections) {
    if (!(await clearCollection(`${userPath}/${name}`))) return false;
  }
  for (const collection of ["weekly_leaderboard", PLAY_DELIVERY_JOBS, REFUND_RETRY_JOBS]) {
    if (!(await clearCollection(collection, uid))) return false;
  }
  while (budget >= 2) {
    const tokens = await db.queryCollection("play_purchase_tokens", [
      { field: "userId", op: "EQUAL", value: uid },
    ], 300);
    budget--;
    if (tokens.length === 0) return true;
    await db.updateDocs(tokens.map((token) => ({
      path: token.path,
      data: { userId: "__deleted__", orderId: "", accountDeletedAt: SERVER_TIMESTAMP },
    })));
    budget--;
    if (tokens.length < 300) return true;
  }
  return false;

  async function clearCollection(path: string, owner?: string): Promise<boolean> {
    const filters = owner ? [{ field: "userId", op: "EQUAL" as const, value: owner }] : [];
    while (budget >= 2) {
      const batch = await db.queryCollection(path, filters, 300);
      budget--;
      if (batch.length === 0) return true;
      await db.deleteDocs(batch.map((doc) => doc.path));
      budget--;
      if (batch.length < 300) return true;
    }
    return false;
  }
}

async function runAccountDeletionJobs(env: Env, db: FirestoreRestClient, getToken: () => Promise<string>) {
  const jobs = await db.queryCollection(ACCOUNT_DELETION_JOBS, [
    { field: "nextAttemptMillis", op: "LESS_THAN_OR_EQUAL", value: Date.now() },
  ], 1);
  for (const job of jobs) {
    await advanceAccountDeletion(env, db, getToken, job.id);
  }
}

const REFUND_RETRY_JOBS = "play_refund_retry_jobs";

async function reconcileVoidedPurchase(
  env: Env,
  db: FirestoreRestClient,
  accessToken: string,
  tokenHash: string,
  purchaseToken: string,
  voidedMillis: number,
  partial: boolean,
  saved: DocData | undefined
) {
  if (!saved || saved.refunded === true || saved.userId === "__deleted__" ||
      (voidedMillis > 0 && Number(saved.lastVoidedTimeMillis ?? 0) >= voidedMillis)) return;

  let totalRefundedQuantity: number | undefined;
  if (partial) {
    const verified = await getPlayProductPurchase(accessToken, env.PLAY_PACKAGE_NAME, String(saved.productId), purchaseToken);
    const refundable = verified.refundableQuantity;
    const quantity = Number(saved.quantity ?? 1);
    if (verified.purchaseState === 1) {
      totalRefundedQuantity = quantity;
    } else if (refundable != null && Number.isInteger(refundable) && refundable >= 0 && refundable <= quantity) {
      totalRefundedQuantity = quantity - refundable;
      if (totalRefundedQuantity === 0) throw new Error("Google Play has not confirmed the partial refund quantity.");
    } else {
      throw new Error("Google Play did not report the remaining refundable quantity.");
    }
  }

  const tokenPath = `play_purchase_tokens/${tokenHash}`;
  const uid = String(saved.userId);
  const userPath = `users/${uid}`;
  const receiptPath = `${userPath}/receipts/${tokenHash}`;
  const pendingPath = `${userPath}/pending_purchases/${tokenHash}`;
  await db.runTransaction(async (tx) => {
    const [token, user, receipt, pending] = await tx.getAll(tokenPath, userPath, receiptPath, pendingPath);
    const entry = token.data();
    if (!entry || entry.userId !== uid || entry.refunded === true || !user.exists ||
        user.data()?.deletingAccount === true ||
        (voidedMillis > 0 && Number(entry.lastVoidedTimeMillis ?? 0) >= voidedMillis)) return;
    revokePlayPurchaseInTx(tx, {
      userPath,
      receiptPath,
      globalTokenPath: tokenPath,
      pendingPath,
      userSnap: user,
      tokenSnap: token,
      receiptSnap: receipt,
      pendingSnap: pending,
      uid,
      productId: String(entry.productId ?? ""),
      reason: "PLAY_VOIDED_PURCHASE",
      totalRefundedQuantity,
      voidedTimeMillis: voidedMillis > 0 ? voidedMillis : undefined,
    });
  });
}

async function runRefundRetryJobs(env: Env, db: FirestoreRestClient, getToken: () => Promise<string>) {
  const jobs = await db.queryCollection(REFUND_RETRY_JOBS, [
    { field: "nextAttemptMillis", op: "LESS_THAN_OR_EQUAL", value: Date.now() },
  ], 2);
  if (jobs.length === 0) return;
  const accessToken = await getToken();
  for (const job of jobs) {
    const data = job.data()!;
    const tokenHash = String(data.tokenHash);
    try {
      const token = await db.getDoc(`play_purchase_tokens/${tokenHash}`);
      await reconcileVoidedPurchase(env, db, accessToken, tokenHash, String(data.purchaseToken),
        Number(data.voidedMillis), data.partial === true, token.data());
      await db.deleteDocs([job.path]);
    } catch {
      const attempts = Number(data.attempts ?? 0) + 1;
      const nextAttemptMillis = Date.now() + Math.min(24 * 60, 10 * 2 ** Math.min(attempts, 8)) * 60_000;
      console.error("Google Play refund reconciliation will retry", { attempts });
      await db.runTransaction(async (tx) => {
        const existing = await tx.get(job.path);
        if (existing.exists) tx.update(job.path, { attempts, nextAttemptMillis });
      });
    }
  }
}

export async function runReconcileVoidedPlayPurchases(
  env: Env,
  db: FirestoreRestClient,
  getToken: () => Promise<string>
): Promise<void> {
  const checkpointPath = "billing_jobs/voided_play_purchases";
  const prevData = (await db.getDoc(checkpointPath)).data() ?? {};
  const now = Date.now();
  const day = 86_400_000;
  const last = Number(prevData.throughMillis ?? now - 29 * day);
  const pendingThrough = Number(prevData.pendingThroughMillis ?? 0);
  const resume = pendingThrough > now - 29 * day;
  const through = resume ? pendingThrough : now;
  const start = resume
    ? Number(prevData.pendingStartMillis)
    : Math.max(now - 29 * day, Math.min(last, through) - 6 * 60 * 60 * 1000);
  let page = resume ? String(prevData.pendingPageToken ?? "") || undefined : undefined;
  let itemOffset = resume ? Math.max(0, Number(prevData.pendingItemOffset ?? 0)) : 0;
  const accessToken = await getToken();
  let processed = 0;

  async function savePosition(nextPage: string | undefined, nextOffset = 0) {
    await db.setDoc(checkpointPath, {
      throughMillis: last,
      pendingStartMillis: start,
      pendingThroughMillis: through,
      pendingPageToken: nextPage ?? "",
      pendingItemOffset: nextOffset,
      updatedAt: SERVER_TIMESTAMP,
    }, { merge: true });
  }

  for (let scannedPages = 0; scannedPages < 3; scannedPages++) {
    const response = await listPlayVoidedPurchases(accessToken, env.PLAY_PACKAGE_NAME, start, through, page);
    const items = await Promise.all((response.voidedPurchases ?? [])
      .filter((item): item is typeof item & { purchaseToken: string } => !!item.purchaseToken)
      .map(async (item) => {
        const tokenHash = await sha256Hex(item.purchaseToken);
        const voidedMillis = Number(item.voidedTimeMillis) || 0;
        return { ...item, tokenHash, voidedMillis, retryPath: `${REFUND_RETRY_JOBS}/${tokenHash}_${voidedMillis}` };
      }));
    const paths = [...new Set(items.flatMap((item) => [`play_purchase_tokens/${item.tokenHash}`, item.retryPath]))];
    const snapshots = paths.length ? await db.batchGet(paths) : [];
    const savedByPath = new Map(snapshots.map((snap) => [snap.path, snap.data()]));

    for (let index = itemOffset; index < items.length; index++) {
      const item = items[index];
      const saved = savedByPath.get(`play_purchase_tokens/${item.tokenHash}`);
      if (!saved || saved.refunded === true || saved.userId === "__deleted__" ||
          savedByPath.get(item.retryPath) ||
          (item.voidedMillis > 0 && Number(saved.lastVoidedTimeMillis ?? 0) >= item.voidedMillis)) continue;
      if (processed >= 5) {
        await savePosition(page, index);
        return;
      }
      processed++;
      const partial = item.voidedQuantity != null;
      try {
        await reconcileVoidedPurchase(env, db, accessToken, item.tokenHash, item.purchaseToken, item.voidedMillis, partial, saved);
      } catch {
        // Persist the retry before advancing the Play cursor.
        await db.runTransaction(async (tx) => {
          const uid = String(saved.userId);
          const [user, retry] = await tx.getAll(`users/${uid}`, item.retryPath);
          if (user.exists && user.data()?.deletingAccount !== true && !retry.exists) {
            tx.create(item.retryPath, {
              userId: uid,
              tokenHash: item.tokenHash,
              purchaseToken: item.purchaseToken,
              voidedMillis: item.voidedMillis,
              partial,
              attempts: 0,
              nextAttemptMillis: Date.now(),
            });
          }
        });
        console.error("Google Play refund queued for reconciliation");
      }
    }

    page = response.tokenPagination?.nextPageToken || undefined;
    itemOffset = 0;
    if (!page) {
      await db.setDoc(checkpointPath, {
        throughMillis: through,
        pendingStartMillis: 0,
        pendingThroughMillis: 0,
        pendingPageToken: "",
        pendingItemOffset: 0,
        updatedAt: SERVER_TIMESTAMP,
      }, { merge: true });
      return;
    }
  }

  await savePosition(page);
}

async function runArchiveWeeklyLeaderboard(db: FirestoreRestClient): Promise<void> {
  const cutoffMillis = Date.now() - 30 * 24 * 60 * 60 * 1000;
  const oldEntries = await db.queryCollection(
    "weekly_leaderboard",
    [{ field: "updatedAt", op: "LESS_THAN", value: new Date(cutoffMillis) }],
    400
  );
  if (oldEntries.length === 0) return;
  await db.deleteDocs(oldEntries.map((doc) => doc.path));
}

export default {
  async fetch(request: Request, env: Env): Promise<Response> {
    const url = new URL(request.url);
    const route = url.pathname.replace(/^\/+|\/+$/g, "");

    if (request.method === "GET" && (route === "" || route === "health")) {
      return jsonResponse({ ok: true, service: "potatomath-api" });
    }

    if (request.method !== "POST") {
      return jsonResponse({ error: { code: "invalid-argument", message: "Method not allowed." } }, 405);
    }

    try {
      const user = await verifyFirebaseIdToken(
        request.headers.get("Authorization"),
        env.FIREBASE_PROJECT_ID
      );

      let rawBody: unknown = {};
      const bodyText = await request.text();
      if (bodyText.trim()) {
        try {
          rawBody = JSON.parse(bodyText);
        } catch {
          throw new ApiError("invalid-argument", "Invalid JSON body.");
        }
      }
      const parsedBody =
        typeof rawBody === "object" && rawBody !== null && !Array.isArray(rawBody)
          ? (rawBody as DocData)
          : {};
      const data =
        typeof parsedBody.data === "object" && parsedBody.data !== null && !Array.isArray(parsedBody.data)
          ? (parsedBody.data as DocData)
          : parsedBody;

      const { db, getToken } = createClients(env);

      let result: unknown;
      switch (route) {
        case "verifyPlayPurchase":
          result = await handleVerifyPlayPurchase(env, db, getToken, user.uid, data);
          break;
        case "reconcilePlayPurchases":
          result = await handleReconcilePlayPurchases(env, db, getToken, user.uid, data);
          break;
        case "syncCloudWallet":
          result = await handleSyncCloudWallet(db, user.uid, data);
          break;
        case "startLeaderboardChallenge":
          result = await handleStartLeaderboardChallenge(db, user.uid, data);
          break;
        case "publishWeeklyLeaderboard":
          result = await handlePublishWeeklyLeaderboard(db, user.uid, data);
          break;
        case "deleteUserAccountData":
          result = await handleDeleteUserAccountData(env, db, getToken, user.uid, user.authTime);
          break;
        default:
          throw new ApiError("not-found", `Unknown endpoint: ${route}`);
      }

      return jsonResponse({ result });
    } catch (err) {
      if (err instanceof ApiError) {
        return jsonResponse({ error: { code: err.code, message: err.message } }, err.status);
      }
      const msg = err instanceof Error ? err.message : "Internal server error.";
      return jsonResponse({ error: { code: "internal", message: msg } }, 500);
    }
  },

  async scheduled(controller: ScheduledController, env: Env, ctx: ExecutionContext): Promise<void> {
    const { db, getToken } = createClients(env);
    if (controller.cron === "55 23 * * SUN") {
      ctx.waitUntil(runArchiveWeeklyLeaderboard(db));
    } else if (controller.cron === "0 */6 * * *") {
      ctx.waitUntil(runReconcileVoidedPlayPurchases(env, db, getToken));
    } else if (controller.cron === "*/10 * * * *") {
      ctx.waitUntil(Promise.all([runPlayDeliveryJobs(db, getToken, env.PLAY_PACKAGE_NAME), runRefundRetryJobs(env, db, getToken)]));
    } else if (controller.cron === "5-55/10 * * * *") {
      ctx.waitUntil(runAccountDeletionJobs(env, db, getToken));
    }
  },
};
