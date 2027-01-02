import { appendRefund, historyFor, purchaseKind } from "./paymentHistory";
import { storefront, STORE_PATH, pauseVerification } from "./storeControl";
import {finishLobby,shareReceipt,lobbyAction,registerLobby,type LobbyContext} from "./lobbyBridge";
import {usePass} from "./roomClient";
import { prepareRoster, rosterFor, checkRoster, forgetSeat } from "./privateRoster";
import { enforceLimit, limitsHealth, scopeFor } from "./playerLimits";
import { featureFor, guardFeature, heartbeat } from "./emergency";
import * as campaigns from "./mascotManager";
import { wardrobe } from "./catalog";
import { testerAccess, activeKits, developerCode } from "./developers";
import { giftInbox } from "./giftInbox";
import { redeemPublicCode } from "./redeem";
import { commerce, aged } from "./commerceMonitoring";
import { PLAY_ACCOUNTS, PENDING_JOBS, playAccountId, pollPending, pullPlayOrders } from "./playNotifications";
import { leagueBoard, trialOptions, controls, creditPractice, eraseLeague, sweepGroups } from "./potatoLeague";
import { initialRivalsPaths, settleDueDuels, pruneRivals, eraseRival, rivals, notifyRival, roster } from "./rivals";
import { issueReceipt, deletionAccepted } from "./deletionReceipt";
export { issueReceipt, deletionAccepted };
import { claimDevice, deviceGuard, devicePath } from "./deviceSession";
import { DAY, ReceiptBatch, drainRewards, history, proofFor, receipt, retryAt } from "./rewardReceipts";
import { COIN_REVIEW_THRESHOLD, retrySource, reconcileRewardHolds } from "./rewardRecovery";
import { settleHolds } from "./walletHolds";
import { issueSprint, submitSprint, settlePreviousWeek, readStandings } from "./league";
import {
  DAILY_MEDAL_BONUSES, MASCOT_COSTS, REWARD_COSTS, BOT_REWARD_COINS,
  IncomingCurrencyEvent,
  PACK_REWARDS,
  RECENT_AUTH_MAX_AGE_SECONDS,
  SESSION_EVIDENCE_SOURCES,
  serverUtcWeekNumber,
  evaluateIncomingEvent,
  evidencePaths,
  limitOfflineTransfer,
  parseMetadataJson,
  safeFirestoreDocId,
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
  type VerifiedUser,
} from "./googleAuth";
import {
  deleteFirebaseAuthUser,
  getPlayProductPurchase,
  listPlayVoidedPurchases, PlayQueryError, reviewOrder,
} from "./playApi";
import { deliverPlayPurchase, PLAY_DELIVERY_JOBS, queuePlayDelivery, runPlayDeliveryJobs } from "./playDelivery";

declare const POTATO_WORKER_SOURCE: string | undefined;

export interface Env {
  RIVAL_ROOMS?:DurableObjectNamespace;
  RIVAL_FEES_V1?:string;
  RIVAL_LOBBY_V1?:string;
  RIVAL_ROOMS_V1?:string;
  ADMIN_HOST?: string;
  ADMIN_EXTERNAL_ONLY?: string;
  EMERGENCY_V1?: string;
  PLAYER_LIMITS_V1?: string;
  LEAGUE_SCHEDULE_V1?: string;
  ADMIN_REMOTE_CONFIG_JSON?: string;
  ADMIN_EMAIL?: string;
  ADMIN_UID?: string;
  ADMIN_SETUP_SECRET?: string;
  ADMIN_LOCKDOWN?: string;
  FIREBASE_WEB_API_KEY?: string;
  LOG_DB_USAGE?: string;
  RIVALS_ACCESS?: string;
  RIVALS_ROSTER_SOURCE?: string;
  RIVALS_REWARDS?: string;
  RIVALS_ROSTER?: string;
  RIVALS_THIRD?: string;
  RIVALS_FOURTH?: string;
  RIVALS_FIFTH?: string;
  TESTER_COIN_UIDS?: string;
  WEEKLY_LEAGUE_ENABLED?: string;
  LEAGUE_FINAL_WEEK?: string;
  POTATO_LEAGUE_ENABLED?: string;
  LEAGUE_SIMULATED_PLAYERS?: string;
  LEAGUE_GROUP_SIZE?: string;
  LEAGUE_DEMOTION?: string;
  LEAGUE_REWARDS?: string;
  FIREBASE_PROJECT_ID: string;
  FIRESTORE_DATABASE_ID: string;
  PLAY_PACKAGE_NAME: string;
  PLAY_RTDN_SUBSCRIPTION?: string;
  PLAY_ORDER_LOOKUP?: string;
  PLAY_RECOVERY_CHECKOUT?: string;
  PLAY_CHECKOUT_MODE?: string;
  PLAY_CHECKOUT_EMAILS?: string;
  GOOGLE_SERVICE_ACCOUNT_JSON: string;
}

const GOOGLE_SCOPES = [
  "https://www.googleapis.com/auth/datastore",
  "https://www.googleapis.com/auth/androidpublisher",
  "https://www.googleapis.com/auth/identitytoolkit",
];

// Older clients show a warning whenever heldCoins is positive. Project only
// the notice fields at the API boundary. Keep event acknowledgements, actual
// balances, refund obligations and the recovery ledger authoritative.
export function playerWalletNotice(result: unknown): unknown {
  if (!result || typeof result !== "object" || !("heldCoins" in result)) return result;
  const wallet = result as Record<string, unknown>;
  const debt = Number(wallet.refundDebtCoins ?? 0);
  const review = Number(wallet.heldCoins) - debt;
  if (!(review > 0 && review < COIN_REVIEW_THRESHOLD)) return result;
  const keepReason = debt > 0 || Number(wallet.heldGems ?? 0) > 0 ||
    Number(wallet.refundDebtGems ?? 0) > 0 || wallet.pendingSpendConflict;
  return { ...wallet, heldCoins: debt, heldReason: keepReason ? wallet.heldReason : "" };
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
  // Share cold OAuth exchanges only inside this invocation.
  let pending: Promise<string> | undefined;
  const getToken = () => pending ??= getGoogleAccessToken(sa, GOOGLE_SCOPES)
    .finally(() => { pending = undefined; });
  const db = new FirestoreRestClient(
    env.FIREBASE_PROJECT_ID,
    env.FIRESTORE_DATABASE_ID,
    getToken
  );
  return { db, getToken };
}

export async function enforceRateLimit(
  db: FirestoreRestClient,
  uid: string,
  fnName: string,
  maxRequests: number,
  windowMs: number,
  allowWhileDeleting = false
): Promise<void> {
  return db.runTransaction(tx=>chargeRequest(tx,uid,fnName,maxRequests,windowMs,allowWhileDeleting),
    { contentionBackoff: fnName === "giftInbox" });
}

export async function chargeRequest(tx:FirestoreTx,uid:string,fnName:string,maxRequests:number,
    windowMs:number,allowWhileDeleting=false) {
    const ratePath = `users/${uid}/rate_limits/${fnName}`;
    const now = Date.now();
    const [snap, account] = await tx.getAll(ratePath, `users/${uid}`);
    if (account.data()?.deletingAccount === true) {
      if (!allowWhileDeleting) throw new ApiError("failed-precondition", "Account deletion is in progress.");
      // Never recreate a child collection after cleanup. These counters are
      // purged with the deletion lock, including after a lost response.
      const field = fnName === "claimDevice" ? "deletingClaimRate" : "deletingRetryRate";
      const previous = account.data()?.[field] as DocData | undefined;
      const fresh = previous && now - Number(previous.windowStartMs) < windowMs;
      const count = fresh ? Number(previous.count) : 0;
      if (count >= maxRequests) throw new ApiError("resource-exhausted", "Too many requests right now. Please wait a moment and try again.");
      tx.update(`users/${uid}`, { [field]: { windowStartMs: fresh ? previous.windowStartMs : now, count: count + 1 } });
      return;
    }
    if (fnName === "reconcilePlayPurchases") {
      tx.set(PLAY_ACCOUNTS + "/" + await playAccountId(uid), { userId: uid });
    }
    const data = snap.exists ? snap.data() : undefined;
    const windowStartMs = Number(data?.windowStartMs ?? 0);
    const count = Number(data?.count ?? 0);
    if (!snap.exists || now - windowStartMs >= windowMs) {
      tx.set(ratePath, { windowStartMs: now, count: 1, updatedAt: SERVER_TIMESTAMP }, {merge:true});
      return;
    }
    if (count >= maxRequests) {
      throw new ApiError(
        "resource-exhausted",
        "Too many requests right now. Please wait a moment and try again."
      );
    }
    tx.update(ratePath, { count: count + 1, updatedAt: SERVER_TIMESTAMP });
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


  // Canceled can arrive before a slower PURCHASED response. Leave a terminal
  // token so that no in-flight request can credit it after that cancellation.
  let refundedNow = false;
  if (!tokenSnap.exists && params.totalRefundedQuantity === undefined) {
    tx.create(globalTokenPath, {
      userId: uid, productId, refunded: true, quantity: 1, refundedQuantity: 1,
      coinsAdded: 0, gemsAdded: 0, refundReason: reason, refundedAt: SERVER_TIMESTAMP,
    });
    refundedNow = true;
  }
  if (tokenSnap.exists) {
    const tokenData = tokenSnap.data()!;
    if (tokenData.userId !== uid || tokenData.productId !== productId) {
      throw new ApiError("permission-denied", "Receipt does not match the account and product.");
    }
    if (tokenData.refunded !== true) {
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
      const holds = settleHolds(uData, rawCoins, rawGems,
        Math.max(0, -rawCoins - Math.max(0, -previousRawCoins)),
        Math.max(0, -rawGems - Math.max(0, -previousRawGems)));
      ({ heldCoins, heldGems } = holds);
      sparkCoins = Math.max(0, rawCoins);
      sparkGems = Math.max(0, rawGems);
      heldReason = holds.heldReason ||
        ((holds.refundDebtCoins > 0 || holds.refundDebtGems > 0)
          ? "A refunded purchase exceeded your remaining balance. Keep practicing to cover the shortfall."
          : "");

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
      if (fullyRefunded) tx.delete(PLAY_DELIVERY_JOBS + "/" + tokenSnap.id);
      if (receiptSnap.exists) {
        tx.update(receiptPath, {
          ...refund,
          paymentEvents: appendRefund(receiptSnap.data()!, tokenData, refundedQuantity, coinsRefunded, gemsRefunded),
          status: fullyRefunded ? "REFUNDED" : "PARTIALLY_REFUNDED",
        });
      }
      if (userSnap.exists) {
        tx.update(userPath, {
          sparkCoins,
          sparkGems,
          purchasedCoins,
          purchasedGems,
          ...holds,
          heldReason: heldReason.slice(0, 300),
          updatedAt: SERVER_TIMESTAMP,
        });
      }
      refundedNow = fullyRefunded;
    }
  }

  if (pendingSnap.exists) {
    clearPending(tx, pendingPath);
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

function clearPending(tx: FirestoreTx, path: string) {
  tx.delete(path);
  tx.delete(PENDING_JOBS + "/" + path.split("/").pop());
}

async function recordPendingPurchase(db: FirestoreRestClient, userPath: string, path: string, data: DocData) {
  return db.runTransaction(async (tx) => {
    const [user, finalToken] = await tx.getAll(userPath, `play_purchase_tokens/${data.tokenHash}`);
    if (user.data()?.deletingAccount === true) {
      throw new ApiError("failed-precondition", "Account deletion is in progress.");
    }
    if (finalToken.exists) return false;
    tx.set(path, data);
    tx.set(PENDING_JOBS + "/" + data.tokenHash, {
      userId: data.userId, nextAttemptMillis: Date.now() + 300_000, attempts: 0
    });
    return true;
  });
}

// New checkouts send a namespace-specific digest. Keep existing orders restorable.
async function matchesPlayAccount(value: unknown, uid: string) {
  return value === uid || value === await playAccountId(uid);
}

export async function handleVerifyPlayPurchase(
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

  return processPlayOrder(env, db, getToken, uid, productId, purchaseToken);
}

// Deliberately independent from sales. A paused shop must still support existing orders.
export async function recoverPlayOrder(env: Env, db: FirestoreRestClient, getToken: () => Promise<string>,
  uid: string, data: DocData) {
  const orderId = typeof data.orderId === "string" ? data.orderId.trim().toUpperCase() : "";
  if (!/^GPA[.]\d{4}-\d{4}-\d{4}-\d{5}$/.test(orderId)) {
    throw new ApiError("invalid-argument", "Enter the Google Play GPA order number.");
  }
  if (env.PLAY_ORDER_LOOKUP !== "true") throw new ApiError("failed-precondition", "Order lookup is closed.");
  await enforceRateLimit(db, uid, "recoverPlayOrder", 3, 15 * 60_000);
  // Never return the order, customer data, token or ownership information to the requester.
  try {
    const auth = await getToken();
    const url = "https://androidpublisher.googleapis.com/androidpublisher/v3/applications/" +
      encodeURIComponent(env.PLAY_PACKAGE_NAME) + "/orders/" + encodeURIComponent(orderId);
    const res = await fetch(url, {headers: {Authorization: "Bearer " + auth}, redirect: "error"});
    if (!res.ok) {
      if (res.status === 401 || res.status === 403) commerce("lookup", "permission", "error");
      else if (res.status === 429 || res.status >= 500) commerce("lookup", "unavailable", "warn");
      throw Error();
    }
    const order = await res.json<{orderId?:string; purchaseToken?:string; state?:string;
      total?: {currencyCode?:string; units?:string; nanos?:number};
      lineItems?: {productId?:string; oneTimePurchaseDetails?:object}[]}>();
    const item = order.lineItems?.[0];
    if (order.orderId !== orderId || order.state !== "PROCESSED" ||
        !Array.isArray(order.lineItems) || order.lineItems.length !== 1 || !item?.oneTimePurchaseDetails ||
        typeof item.productId !== "string" || !Object.hasOwn(PACK_REWARDS, item.productId) ||
        typeof order.purchaseToken !== "string" || !order.purchaseToken.trim()) throw Error();
    // Use only the Play customer total. Never infer past charges from the current SKU.
    const total = order.total;
    const nanos = total?.nanos ?? 0;
    const units = total?.units ?? "0";
    const paid = total?.currencyCode === "INR" && (total.units != null || total.nanos != null) &&
      typeof units === "string" && /^\d{1,9}$/.test(units) && Number.isInteger(nanos) &&
      nanos >= 0 && nanos < 1_000_000_000 && nanos % 10_000_000 === 0
      ? {paidPaise: Number(units) * 100 + nanos / 10_000_000} : {};
    const result = await processPlayOrder(env, db, async () => auth, uid, item.productId, order.purchaseToken, orderId, paid.paidPaise);
    if (!result.verified) throw Error();
    return {verified: true, alreadyCredited: result.alreadyCredited, ...paid};
  } catch {
    throw new ApiError("failed-precondition", "Unable to confirm this order for the signed-in account.");
  }
}

// Interactive verification, pending sweeps, notifications and client recovery
// share one state transition. Each caller enforces its own batch/rate limits.
async function processPlayOrder(
  env: Env, db: FirestoreRestClient, getToken: () => Promise<string>,
  uid: string, productId: string, purchaseToken: string, expectedOrderId?: string, paidPaise?: number
) {
  const tokenHash = await sha256Hex(purchaseToken);
  const globalTokenPath = `play_purchase_tokens/${tokenHash}`;
  const userPath = `users/${uid}`;
  const userReceiptPath = `${userPath}/receipts/${tokenHash}`;
  const pendingPath = `${userPath}/pending_purchases/${tokenHash}`;

  const existing = (await db.getDoc(globalTokenPath)).data();
  if (existing && (existing.userId !== uid || existing.productId !== productId)) {
    throw new ApiError("permission-denied", "This Google Play purchase belongs to another account or product.");
  }
  // Full refunds are terminal. A prior successful credit can still be canceled
  // or partially refunded, so it cannot substitute for the latest Play state.
  if (existing?.refunded === true) {
    const user = (await db.getDoc(userPath)).data();
    return {
      verified:false, pending:false, refunded:true, alreadyCredited:false,
      tokenHash, productId, verifiedQuantity:0, coinsAdded:0, gemsAdded:0,
      totalCoinsForToken:0, totalGemsForToken:0,
      serverSparkCoins: Number(user?.sparkCoins ?? 100),
      serverSparkGems: Number(user?.sparkGems ?? 0),
      serverPurchasedCoins: Number(user?.purchasedCoins ?? 0),
      serverPurchasedGems: Number(user?.purchasedGems ?? 0),
    };
  }

  const accessToken = await getToken();
  const verification = await getPlayProductPurchase(
    accessToken,
    env.PLAY_PACKAGE_NAME,
    productId,
    purchaseToken
  ).catch(async error=>{
    if(error instanceof TypeError || error instanceof SyntaxError ||
        (error instanceof PlayQueryError && (error.playStatus>=500 || [401,403,429].includes(error.playStatus)))){
      await pauseVerification(db).catch(()=>commerce("checkout","stale","error"));
    }
    throw error;
  });

  if (!(await matchesPlayAccount(verification.obfuscatedExternalAccountId, uid))) {
    throw new ApiError("permission-denied", "Google Play purchase belongs to a different account.");
  }

  if (expectedOrderId && (verification.orderId !== expectedOrderId || verification.purchaseState !== 0 ||
      (!existing && verification.consumptionState !== 0))) {
    throw new ApiError("failed-precondition", "Order could not be confirmed.");
  }
  const playState = verification.purchaseState;
  if (playState === 2) {
    const pending = await recordPendingPurchase(db, userPath, pendingPath, {
      userId: uid,
      tokenHash,
      productId,
      purchaseToken,
      orderId: String(verification.orderId ?? ""),
      state: "PENDING",
      updatedAt: SERVER_TIMESTAMP,
    });
    if (!pending) throw new ApiError("failed-precondition", "Payment status changed. Refresh purchases.");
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
      verifiedQuantity: 0,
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
  const kind = purchaseKind(verification.purchaseType);
  const metadata = {purchaseKind:kind, ...(kind==="standard" && paidPaise!==undefined
    ? {currency:"INR", paidPaise} : {})};
  const coinsAdded = payment.coins;
  const gemsAdded = payment.gems;

  const txResult = await db.runTransaction(async (tx) => {
    const [tokenSnap, userSnap, pendingSnap, receiptSnap] = await tx.getAll(
      globalTokenPath, userPath, pendingPath, userReceiptPath
    );

    if (userSnap.data()?.deletingAccount === true) {
      throw new ApiError("failed-precondition", "Account deletion is in progress.");
    }
    if (tokenSnap.exists) {
      const saved = tokenSnap.data()!;
      if (saved.userId !== uid || saved.productId !== productId) {
        throw new ApiError("permission-denied", "Receipt does not match the account and product.");
      }
      const quantity = Number(saved.quantity ?? 1);
      if (payment.record.quantity !== quantity) {
        throw new ApiError("failed-precondition", "Play quantity differs from the original order.");
      }
      const previous = Number(saved.refundedQuantity ?? 0);
      const next = saved.refunded === true ? quantity : Math.max(previous, payment.record.refundedQuantity);
      const user = userSnap.data();
      let balance = {
        serverSparkCoins: Number(user?.sparkCoins ?? 100),
        serverSparkGems: Number(user?.sparkGems ?? 0),
        serverPurchasedCoins: Number(user?.purchasedCoins ?? 0),
        serverPurchasedGems: Number(user?.purchasedGems ?? 0),
      };
      if (saved.refunded !== true && next > previous) {
        const refund = revokePlayPurchaseInTx(tx, {
          userPath, receiptPath:userReceiptPath, globalTokenPath, pendingPath,
          userSnap, tokenSnap, receiptSnap, pendingSnap, uid, productId,
          reason:"PLAY_VERIFIED_QUANTITY", totalRefundedQuantity:next,
        });
        balance = {
          serverSparkCoins: refund.serverSparkCoins, serverSparkGems: refund.serverSparkGems,
          serverPurchasedCoins: refund.serverPurchasedCoins, serverPurchasedGems: refund.serverPurchasedGems,
        };
      } else {
        // Only enrich from the authenticated Orders lookup. Never rewrite a
        // previous classification, amount, or a mismatched legacy order.
        if (expectedOrderId && saved.orderId===expectedOrderId && receiptSnap.exists &&
            receiptSnap.data()?.orderId===expectedOrderId && saved.paidPaise==null &&
            (!saved.purchaseKind || saved.purchaseKind===kind) &&
            (!saved.purchaseKind || metadata.paidPaise!==undefined)) {
          tx.update(globalTokenPath, metadata);
          tx.update(userReceiptPath, metadata);
        }
        if (pendingSnap.exists) clearPending(tx, pendingPath);
      }
      // Use the original grant even if pack pricing has changed since checkout.
      const net = (added: unknown) => Number(added ?? 0) - Math.floor(Number(added ?? 0) * next / quantity);
      return {
        verifiedQuantity: quantity - next, alreadyCredited: next < quantity,
        refunded: next === quantity, coinsAdded: 0, gemsAdded: 0,
        totalCoinsForToken: net(saved.coinsAdded), totalGemsForToken: net(saved.gemsAdded),
        ...balance,
      };
    }

    const uData = userSnap.exists ? userSnap.data() : undefined;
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
      ...metadata,
      verifiedAt: SERVER_TIMESTAMP,
    });

    tx.create(userReceiptPath, {
      userId: uid,
      tokenHash,
      productId,
      orderId: verifiedOrderId,
      ...payment.record,
      ...metadata,
      paymentEvents: historyFor(payment.record, Date.now()),
      status: payment.status,
      verifiedAt: SERVER_TIMESTAMP,
    });
    if (!payment.record.refunded && verification.consumptionState !== 1) {
      queuePlayDelivery(tx, tokenHash, uid, productId, purchaseToken);
    }

    if (pendingSnap.exists) {
      clearPending(tx, pendingPath);
    }

    const userUpdatePayload: DocData = {
      userId: uid,
      sparkCoins: newSparkCoins,
      sparkGems: newSparkGems,
      ...settleHolds(uData, 100 + nextPurchasedCoins + prevEarnedCoins - prevSpentCoins,
        nextPurchasedGems + prevEarnedGems - prevSpentGems),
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
      verifiedQuantity: payment.remaining,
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

  if (!txResult.refunded && txResult.verifiedQuantity > 0) {
    const coins = txResult.totalCoinsForToken;
    const gems = txResult.totalGemsForToken;
    if (!Number.isSafeInteger(coins) || !Number.isSafeInteger(gems) ||
        coins < 0 || gems < 0 || coins + gems === 0) {
      commerce("credit", "grant_missing", "error");
    } else if (!txResult.alreadyCredited) {
      commerce("credit", "granted", "info");
    }
  }
  let consumed = verification.consumptionState === 1;
  // Only the transaction that created the grant owns immediate delivery.
  // Existing orders already have a durable retry job or completed delivery.
  if (!txResult.alreadyCredited && !txResult.refunded && !consumed) {
    await deliverPlayPurchase(db, accessToken, env.PLAY_PACKAGE_NAME,
      `${PLAY_DELIVERY_JOBS}/${tokenHash}`, productId, purchaseToken).then(() => { consumed = true; }).catch(() => {
      commerce("delivery", "retry", "warn");
    });
  }

  return {
    consumed,
    verified: !txResult.refunded,
    pending: false,
    tokenHash,
    productId,
    ...txResult,
  };
}

export const MAX_RECONCILE_TOKENS_PER_CALL = 4;

// Gate new sales only. A removed tester must still receive previously paid orders.
function checkoutTester(secret: string | undefined, uid: string, user?: VerifiedUser): boolean {
  if (!user || user.uid !== uid || user.emailVerified !== true || typeof user.email !== "string" ||
      typeof secret !== "string" || secret.length > 4096) return false;
  const entries = secret.split(",").map(value => value.trim().toLowerCase());
  const valid = (address: string) => /^[a-z0-9][a-z0-9._+-]*@gmail[.]com$/.test(address);
  return entries.every(valid) && valid(user.email.toLowerCase()) && entries.includes(user.email.toLowerCase());
}

// Protocol 2 clients also recheck eligibility at the point of opening Play.
// Access decisions never gate settlement, refunds or receipt recovery.
function eligibleBuyer(env: Env, uid: string, user?: VerifiedUser): boolean {
  if (env.PLAY_CHECKOUT_MODE === "testing") return checkoutTester(env.PLAY_CHECKOUT_EMAILS, uid, user);
  return env.PLAY_CHECKOUT_MODE === "public" && !!user && user.uid === uid &&
    user.emailVerified === true && typeof user.email === "string" && /^[^@\s]+@[^@\s]+$/.test(user.email);
}

function checkoutHealthPath(env: Env) {
  return env.PLAY_RTDN_SUBSCRIPTION ? "billing_jobs/play_notifications" : "billing_jobs/voided_play_purchases";
}

function checkoutHealthy(env: Env, health?: DocData): boolean {
  if (env.PLAY_RTDN_SUBSCRIPTION) {
    const age = Date.now() - Number(health?.checkedMillis);
    return health?.subscription === env.PLAY_RTDN_SUBSCRIPTION &&
      Number.isSafeInteger(health?.checkedMillis) && age >= 0 && age < 15 * 60_000;
  }
  const age = Date.now() - Number(health?.throughMillis);
  return env.PLAY_ORDER_LOOKUP === "true" && env.PLAY_RECOVERY_CHECKOUT === "true" &&
    Number.isSafeInteger(health?.throughMillis) && age >= 0 && age < 45 * 60_000 &&
    !health?.pendingPageToken && !health?.pendingThroughMillis;
}

// One bounded check per buy tap, no scheduled polling or purchase API calls.
// Keep the device guard, deletion lock and a separate budget from recovery.
export async function checkPlayCheckout(env: Env, db: FirestoreRestClient, uid: string,
    data: DocData, user: VerifiedUser) {
  if (data.recoveryProtocol !== 2 || !eligibleBuyer(env, uid, user) ||
      typeof data.productId !== "string" || !Object.hasOwn(PACK_REWARDS, data.productId)) {
    return {allowLaunch: false};
  }
  await enforceRateLimit(db, uid, "checkPlayCheckout", 10, 60_000);
  const health = (await db.getDoc(checkoutHealthPath(env))).data();
  const shop = storefront(env.PLAY_RTDN_SUBSCRIPTION ? (await db.getDoc(STORE_PATH)).data() : health);
  return {allowLaunch: checkoutHealthy(env, health) && !shop.paused &&
    shop.packs.some(p=>p.id===data.productId)};
}

export async function handleReconcilePlayPurchases(
  env: Env,
  db: FirestoreRestClient,
  getToken: () => Promise<string>,
  uid: string,
  data: DocData,
  user?: VerifiedUser
) {
  await enforceRateLimit(db, uid, "reconcilePlayPurchases", 10, 60_000);

  const userPath = `users/${uid}`;
  // enforceRateLimit just checked the account deletion lock in a guarded
  // transaction. Preserve the final balance read and each order's own guard.
  // Skip already checked pending orders within this sweep, even if none changed state.
  const checked = new Set(Array.isArray(data.checkedHashes)
    ? data.checkedHashes.slice(0, 54).filter(h => typeof h === "string" && /^[a-f0-9]{64}$/.test(h)) : []);
  const pendingSnap = await db.queryCollection(`${userPath}/pending_purchases`, [], checked.size + 20);
  const candidateTokens = new Map<string, { productId: string; purchaseToken: string }>();

  const incoming = Array.isArray(data.purchases)
    ? (data.purchases as Array<{ productId?: unknown; purchaseToken?: unknown }>).slice(0, 20)
    : [];
  for (const item of incoming) {
    const productId = String(item?.productId ?? "").trim();
    const purchaseToken = String(item?.purchaseToken ?? "").trim();
    if (Object.hasOwn(PACK_REWARDS, productId) && purchaseToken) {
      const tokenHash = await sha256Hex(purchaseToken);
      if (!checked.has(tokenHash)) {
        candidateTokens.set(tokenHash, { productId, purchaseToken });
      }
    }
  }

  pendingSnap.forEach((doc) => {
    if (checked.has(doc.id)) return;
    const d = doc.data() ?? {};
    const productId = String(d.productId ?? "").trim();
    const purchaseToken = String(d.purchaseToken ?? "").trim();
    if (Object.hasOwn(PACK_REWARDS, productId) && purchaseToken && !candidateTokens.has(doc.id)) {
      candidateTokens.set(doc.id, { productId, purchaseToken });
    }
  });

  const allCandidates = [...candidateTokens.entries()];
  const batchCandidates = allCandidates.slice(0, MAX_RECONCILE_TOKENS_PER_CALL);
  const remainingCount = Math.max(0, allCandidates.length - batchCandidates.length);
  const hasMore = remainingCount > 0;

  let failedCount = 0;
  let newlyCreditedCount = 0;
  const refundedTokenHashes: string[] = [];
  const pendingProductIds: string[] = [];
  const pendingTokenHashes: string[] = [];
  let token: Promise<string> | undefined;
  const publisherToken = () => token ??= getToken();
  for (const [tokenHash, candidate] of batchCandidates) {
    try {
      const result = await processPlayOrder(env, db, publisherToken, uid, candidate.productId, candidate.purchaseToken);
      if (result.pending) {
        pendingTokenHashes.push(tokenHash);
        pendingProductIds.push(candidate.productId);
      } else if (result.refunded) {
        refundedTokenHashes.push(tokenHash);
      } else if (result.verified && !result.alreadyCredited) {
        newlyCreditedCount++;
      }
    } catch {
      // Keep processing unrelated orders without logging purchase tokens.
      failedCount++;
    }
  }
  if (failedCount) commerce("reconciliation", "failed", "warn");

  // A consumed order disappears from Play even when its HTTP reply was lost.
  // Read terminal records before the wallet so a returned grant is reflected in the balance.
  const hashes = Array.isArray(data.recoverHashes) ? data.recoverHashes.slice(0, 20)
    .filter((v): v is string => typeof v === "string" && /^[a-f0-9]{64}$/.test(v)) : [];
  const records = hashes.length ? await db.batchGet(hashes.map(h => "play_purchase_tokens/" + h)) : [];
  const recoveredOrders = records.flatMap(doc => {
    const row = doc.data();
    return row?.userId === uid ? [{ tokenHash: doc.id, productId: row.productId,
      refunded: row.refunded === true,
      coins: Number(row.coinsAdded ?? 0) - Number(row.coinsRefunded ?? 0),
      gems: Number(row.gemsAdded ?? 0) - Number(row.gemsRefunded ?? 0) }] : [];
  });
  const [finalUserSnap, notificationStatus] = await db.batchGet([userPath, checkoutHealthPath(env)]);
  const uData = finalUserSnap.data();
  const healthy = checkoutHealthy(env, notificationStatus.data());
  const store = storefront(env.PLAY_RTDN_SUBSCRIPTION ? (await db.getDoc(STORE_PATH)).data() : notificationStatus.data());
  const checkoutReady = healthy && !store.paused && data.recoveryProtocol === 2 && !failedCount && !hasMore &&
    eligibleBuyer(env, uid, user);
  if (!healthy && (env.PLAY_RTDN_SUBSCRIPTION || env.PLAY_RECOVERY_CHECKOUT === "true"))
    commerce("checkout", "stale", "error");
  return {
    recoveredOrders,
    checkoutReady,
    store,
    orderLookupEnabled: env.PLAY_ORDER_LOOKUP === "true",
    processedPendingCount: batchCandidates.length,
    checkedHashes: batchCandidates.map(([hash]) => hash),
    failedCount,
    hasMore,
    remainingCount,
    newlyCreditedCount,
    pendingCount: pendingTokenHashes.length,
    pendingTokenHashes,
    refundedCount: refundedTokenHashes.length,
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
    refundDebtCoins: Number(uData?.refundDebtCoins ?? 0),
    refundDebtGems: Number(uData?.refundDebtGems ?? 0),
    heldCoins: Number(uData?.heldCoins ?? 0),
    heldGems: Number(uData?.heldGems ?? 0),
    heldReason: String(uData?.heldReason ?? ""),
    pendingSpendConflict: Boolean(uData?.pendingSpendConflict ?? false),
  };
}

// Grant and reverse the same bundle. Glacier Palace is sold separately.
function purchaseItems(id: string): string[] {
  return id === "mascot_frost_queen" ? [id, "fx_frost_blizzard"] : [id];
}

export async function handleGiftInbox(
  db: FirestoreRestClient, user: { uid: string; emailVerified: boolean }, data: DocData, testers = "", checkPause=false
) {
  if (!user.emailVerified) throw new ApiError("permission-denied", "Verify your email to collect gifts.");
  await enforceRateLimit(db, user.uid, "giftInbox", 15, 60_000);
  return giftInbox(db, user.uid, data, testers,checkPause);
}

export async function handleRedeemCode(
  db: FirestoreRestClient, user: { uid: string; emailVerified: boolean }, data: DocData
) {
  if (!user.emailVerified) throw new ApiError("permission-denied", "Verify your email before redeeming.");
  await enforceRateLimit(db, user.uid, "redeemCode", 6, 60_000);
  return redeemPublicCode(db, user.uid, data.code);
}

export async function handleSyncCloudWallet(
  db: FirestoreRestClient,
  uid: string,
  data: DocData,
  testerCoinUids = "",
  league?: ReturnType<typeof controls>
) {
  await enforceRateLimit(db, uid, "syncCloudWallet", 15, 60_000);

  if ((data.events !== undefined && (!Array.isArray(data.events) || data.events.length > 150)) ||
      (data.revertEventIds !== undefined && (!Array.isArray(data.revertEventIds) || data.revertEventIds.length > 100))) {
    throw new ApiError("invalid-argument", "Invalid wallet batch size.");
  }
  const rawEvents = Array.isArray(data.events)
    ? (data.events as Array<Record<string, unknown>>).slice(0, 150)
    : [];
  const rawRevertIds = Array.isArray(data.revertEventIds)
    ? (data.revertEventIds as unknown[])
        .map((v) => String(v ?? "").trim())
        .filter((id) => /^[a-zA-Z0-9_:\-]{4,128}$/.test(id))
        .slice(0, 100)
    : [];

  if (Array.isArray(data.revertEventIds) && rawRevertIds.length !== data.revertEventIds.length) {
    throw new ApiError("invalid-argument", "Invalid spending selection.");
  }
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
      eventId.startsWith("devgem_") || sourceType === "TESTER_GEMS" ||
      eventId.startsWith("inbox_gift_") || sourceType === "INBOX_GIFT" ||
      eventId.startsWith("promo_") || sourceType === "PUBLIC_PROMO" ||
      eventId.startsWith("league_") || sourceType === "LEAGUE_PRIZE" ||
      eventId.startsWith("rival_") || sourceType === "RIVALS_REWARD" || sourceType === "RIVALS_ENTRY" ||
      (direction !== "EARN" && direction !== "SPEND") ||
      !/^[A-Z_]{1,48}$/.test(sourceType) ||
      sourceId.length > 128 ||
      ![coinsDelta, gemsDelta, epochDay, createdAtMillis].every(Number.isSafeInteger) ||
      coinsDelta > 1_000_000 ||
      gemsDelta > 1_000_000 ||
      parsedEvents.some(event => event.eventId === eventId)
    ) {
      throw new ApiError("invalid-argument", "Invalid or duplicate wallet event.");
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
  const freyaId = "mascot_frost_queen";
  // One lifetime reward, with at most 15 additional claim reads per upload.
  if (parsedEvents.filter(e => e.sourceType === "FREYA_STREAK").length > 1) {
    throw new ApiError("invalid-argument", "Only one Freya claim can be synced at once.");
  }
  const orderedEvents = parsedEvents.sort(
    (a, b) => Number(b.sourceType === "LEGACY_BALANCE") - Number(a.sourceType === "LEGACY_BALANCE")
  );
  const evidencePathsForEvents = [...new Set(orderedEvents.flatMap(evidencePaths))];
  const decisionAt=Date.now();
  const transferDay = Math.floor(decisionAt / DAY);
  const originalEvents=new Map(parsedEvents.map(e=>[e.eventId,e]));

  const { diagnostics, rewardCounts, ...wallet } = await db.runTransaction(async (tx) => {
    const diagnostics = new Set<"held" | "training" | "transfer_limit" | "adjusted" |
      "recovered" | "duplicate_cleared" | "unresolved" | "stale">();
    const profileSnapshot = await tx.get(userPath);
    const profile = profileSnapshot.data();
    if (profile?.deletingAccount === true) {
      throw new ApiError("failed-precondition", "Account deletion is in progress.");
    }
    if ((parsedEvents.length > 0 && profile?.syncVersion != null && data.backupVersion == null) ||
        (data.backupVersion !== undefined && profile?.syncVersion !== data.backupVersion)) {
      throw new ApiError("failed-precondition", "Backup changed before wallet verification. Sync again.");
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
        .filter((ev) => {
          if (!SESSION_EVIDENCE_SOURCES.has(ev.sourceType) || ev.metadata.sessionTimestamp) return false;
          const utcDay = Math.floor(ev.createdAtMillis / 86_400_000);
          return Number.isSafeInteger(ev.epochDay) &&
            Math.abs(ev.epochDay - utcDay) <= 1 &&
            ev.createdAtMillis <= Date.now() + 86_400_000;
        })
        .map((ev) => ev.epochDay)
    );
    if (fallbackDays.size > 10) {
      throw new ApiError("invalid-argument", "Split older session records into smaller batches.");
    }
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

    // Tester grants never enter the Play inventory. Authorization is server-side.
    const preview: unknown[] = Array.isArray(data.previewCompanions) ? data.previewCompanions.slice(0, 30) : [];
    const needsTester = preview.length > 0 || !!profile?.testerRewardIds || !!profile?.devCharacterIds ||
      (Array.isArray(data.testerRewardIds) && data.testerRewardIds.length > 0) ||
      orderedEvents.some(ev => ev.sourceType === "TESTER_COINS");
    const access = needsTester ? await testerAccess(tx, uid, testerCoinUids) : undefined;
    const tester = access?.characters === true;
    const kits = tester ? await activeKits(tx, profile, preview) : [];
    const rates = new Map(kits.map(k => [k.id, k.coinMultiplier]));
    const testIds = new Set<string>(Array.isArray(profile?.testerRewardIds) ? profile.testerRewardIds as string[] : []);
    const testMarkers = new Set(["dev_grant_all_mascots", "dev_grant_freya", "dev_grant_freya_extras",
      "secret_unhide_limited_2", "secret_unhide_limited_3", "secret_unhide_limited_4",
      // Akari is a tester grant only. No purchase prices exist in the Play catalog.
      "mascot_akari",
      "secret_unhide_limited_5",
      "hat_akari_moon",
      "hat_akari_sakura",
      "fx_akari_fireflies",
      "fx_akari_lanterns",
      "color_akari_indigo",
      "color_akari_jade",
      "color_akari_plum",
      "theme_akari_night",
      "theme_akari_dawn",
      "title_akari_keeper",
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
      "title_rio_rider"]);
    if (tester && Array.isArray(data.testerRewardIds) && profile?.syncVersion != null && data.backupVersion === profile.syncVersion) {
      for (const id of data.testerRewardIds.slice(0,300)) {
        if (typeof id === "string" && (testMarkers.has(id) || Object.hasOwn(MASCOT_COSTS,id) ||
            Object.hasOwn(REWARD_COSTS,id))) testIds.add(id);
      }
    }
    // Session eligibility only. Automatic previews must never become durable grants.
    const previewMascots = new Set(tester ? preview.filter((id): id is string => typeof id === "string" &&
      id.startsWith("mascot_") && (testMarkers.has(id) || Object.hasOwn(MASCOT_COSTS, id))) : []);
    const eligible = new Set(Array.isArray(profile?.unlockedRewardIds) ? profile.unlockedRewardIds : []);
    if (tester) for (const id of testIds) eligible.add(id);
    for (const id of previewMascots) eligible.add(id);
    for (const id of rates.keys()) eligible.add(id);
    const launches = orderedEvents.some(ev=>ev.sourceType==="MASCOT_PURCHASE" && campaigns.ids.includes(ev.sourceId))
      ? campaigns.plan((await tx.get(campaigns.path)).data()).rows : [];
    const practicePaths = new Map<number, string>();
    const acceptedPractice = new Set<number>();
    const evaluatedList = orderedEvents.map((ev) => {
      if (ev.sourceType === "FREYA_STREAK") {
        const end = Number(ev.metadata.earnedDay);
        const valid = ev.direction === "EARN" && ev.sourceId === freyaId && ev.gemsDelta === 0 &&
          (ev.coinsDelta === 0 || ev.coinsDelta === 6000) && Number.isSafeInteger(end) && end >= 15 &&
          end <= ev.epochDay && ev.epochDay <= Math.floor(Date.now()/86400000) + 1 &&
          Number(profile?.lastPlayedEpochDay) >= end && Number(profile?.bestStreak) >= 15;
        if (valid) eligible.add(freyaId);
        const evalRes: ReturnType<typeof evaluateIncomingEvent> = {
          valid, serverCoins: 0, serverGems: 0, heldReason: "Freya requires 15 consecutive days of practice."
        };
        return { ev: { ...ev, claimKey: "freya_streak" }, evalRes };
      }
      if (ev.sourceType === "TESTER_COINS") {
        const authorized = access?.coins === true;
        const valid = authorized && ev.direction === "EARN" && ev.gemsDelta === 0 &&
          ev.coinsDelta > 0 && ev.coinsDelta <= 99_999;
        const evalRes: ReturnType<typeof evaluateIncomingEvent> = valid
          ? { valid: true, serverCoins: ev.coinsDelta, serverGems: 0 }
          : { valid: false, serverCoins: 0, serverGems: 0, heldReason: "Test coins require an approved tester account." };
        return { ev: { ...ev, claimKey: null }, evalRes };
      }
      // A stale companion unlock should only cost the bonus. Require the
      // same session evidence and unique claim as every other base reward.
      const companion = String(ev.metadata.mascotId ?? "mascot_pip").trim();
      if (ev.sourceType === "SESSION" && ev.direction === "EARN" && ev.gemsDelta === 0 &&
          ev.coinsDelta > 0 && ev.coinsDelta < COIN_REVIEW_THRESHOLD &&
          companion !== "mascot_pip" && !eligible.has(companion)) {
        ev = { ...ev, metadata: { ...ev.metadata, mascotId: "mascot_pip" } };
      }
      const launch=ev.sourceType==="MASCOT_PURCHASE" && launches.find(row=>row.id===ev.sourceId);
      const allowed=launch && ["live","legacy"].includes(campaigns.status(launch,Date.now()));
      const owner=ev.sourceType==="REWARD_PURCHASE" && Object.hasOwn(wardrobe,ev.sourceId) ? wardrobe[ev.sourceId] : undefined;
      const price = launch && (!allowed || ev.coinsDelta!==launch.price || ev.gemsDelta!==0)
        ? { valid:false, serverCoins:0, serverGems:0, heldReason:"This event is closed.", extraClaimKey:undefined }
        : evaluateIncomingEvent(ev, rates.get(String(ev.metadata.mascotId ?? "").trim()), Boolean(allowed || owner && eligible.has(owner)));
      if(launch && price.valid)price.serverCoins=launch.price;
      // A session can follow a purchase in the same offline batch. Check actual
      // ownership again after processing the earlier spend, before paying out.
      if (price.valid && ev.direction === "SPEND" && ev.sourceType === "MASCOT_PURCHASE") {
        eligible.add(ev.sourceId);
      }
      const activity = price.valid
        ? validateActivity(ev, { ...profile, unlockedRewardIds: [...eligible] }, evidence, fallbackSessions.get(ev.epochDay) ?? [])
        : { claimKey: null };
      const extraClaimKey = price.extraClaimKey ?? activity.extraClaimKey;
      return {
        ev: { ...ev, claimKey: activity.claimKey },
        evalRes: activity.reason
          ? { valid: false, heldReason: activity.reason, serverCoins: 0, serverGems: 0 }
          : { ...price, ...(extraClaimKey ? { extraClaimKey } : {}) },
      };
    });

    for (const { ev, evalRes } of evaluatedList) {
      if (ev.sourceType === "FREYA_STREAK" && evalRes.valid) {
        const end = Number(ev.metadata.earnedDay);
        for (let day = end - 14; day <= end; day++) {
          const path = `${userPath}/claimed_rewards/${await safeFirestoreDocId("streak_day:" + day)}`;
          practicePaths.set(day, path);
          claimPaths.add(path);
        }
      }
      eventPaths.add(`${userPath}/currency_events/${await safeFirestoreDocId(ev.eventId)}`);
      if (ev.claimKey) {
        claimPaths.add(`${userPath}/claimed_rewards/${await safeFirestoreDocId(ev.claimKey)}`);
      }
      if (ev.sourceType === "BOT_DAILY_WIN" && evalRes.valid) {
        for (const bot of Object.keys(BOT_REWARD_COINS)) {
          const key = await safeFirestoreDocId(`bot_daily:${ev.epochDay}:${bot}`);
          claimPaths.add(`${userPath}/claimed_rewards/${key}`);
        }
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

    if (revertPaths.length) claimPaths.add(`${userPath}/claimed_rewards/${await safeFirestoreDocId("freya_streak")}`);
    const flatSnaps = await tx.getAll(userPath, ...eventPaths, ...claimPaths);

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
    let trainingSolvedClaimed = Math.max(0, Math.floor(Number(uData?.trainingSolvedClaimed ?? 0)));
    let trainingSolvedUpdated = false;
    let inventoryChanged = false;
    let streakFreezeChanged = false;
    let prestigeStarChanged = false;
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
    const newlyEarned: IncomingCurrencyEvent[] = [];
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
    const revertedPaths = new Set<string>();

    const duplicateEventIds = new Set<string>();
    let resolvedRewardIds = new Set<string>();
    const batch=new ReceiptBatch(tx);
    const paidPaths=new Map<string,string>();
    const deferred = uData && !rawRevertIds.length
      ? await drainRewards(tx,uid,uData,transferDay,decisionAt,transferredCoins,transferredGems,
          heldCoins-Number(uData.refundDebtCoins??0),heldGems-Number(uData.refundDebtGems??0),batch)
      : {coins:0,gems:0,cleared:0,clearedGems:0,queued:!!uData?.rewardQueued,next:Number(uData?.rewardNext??0),cursor:String(uData?.rewardQueueCursor??"")};
    earnedCoins+=deferred.coins;earnedGems+=deferred.gems;
    transferredCoins+=deferred.coins;transferredGems+=deferred.gems;
    heldCoins-=deferred.cleared;heldGems-=deferred.clearedGems;
    if(deferred.coins||deferred.gems)diagnostics.add("recovered");
    let nextCheck=0;
    let recoveryCursor = String(uData?.rewardRecoveryCursor ?? "");
    if (uData && !rawRevertIds.length &&
        (heldCoins > Number(uData.refundDebtCoins ?? 0) || heldGems > Number(uData.refundDebtGems ?? 0))) {
      const recovery = await reconcileRewardHolds(tx, uid, backupPath, {...uData,heldCoins,heldGems}, transferredCoins,
        claimedInTx, transferredGems, rawEvents.length>130?8:20,batch);
      if (recovery.credited > 0 || recovery.creditedGems > 0) diagnostics.add("recovered");
      if (recovery.duplicates.size) diagnostics.add("duplicate_cleared");
      if (recovery.stale) diagnostics.add("stale");
      resolvedRewardIds = recovery.resolved;
      recoveryCursor = recovery.cursor;
      nextCheck=recovery.next;
      if(recovery.bonusDue){
        deferred.queued=true;
        if(!deferred.next||recovery.bonusDue<deferred.next)deferred.next=recovery.bonusDue;
      }
      if(recovery.solved){trainingSolvedClaimed+=recovery.solved;trainingSolvedUpdated=true}
      if(recovery.freeze){streakFreezes=Math.min(2,streakFreezes+1);streakFreezeChanged=true}
      recovery.duplicates.forEach(id => duplicateEventIds.add(id));
      earnedCoins += recovery.credited;
      earnedGems += recovery.creditedGems;
      transferredGems += recovery.creditedGems;
      transferredCoins += recovery.credited;
      heldCoins -= recovery.coins;
      heldGems -= recovery.gems;
      if (recovery.reasons.has(heldReason)) heldReason = "";
    }

    for (const revId of rawRevertIds) {
      const docId = await safeFirestoreDocId(revId);
      if (!uData?.pendingSpendConflict || revertedInTx.has(docId)) continue;
      // A concurrent payment or prize may have settled this conflict since the dialog opened.
      if (spentCoins <= 100 + purchasedCoins + earnedCoins && spentGems <= purchasedGems + earnedGems) break;
      revertedInTx.add(docId);
      const revPath = `${userPath}/currency_events/${docId}`;
      const revSnap = snapByPath.get(revPath);
      if (!revSnap?.exists) continue;
      const revData = revSnap.data()!;
      if (
        revData.direction !== "SPEND" ||
        revData.syncStatus !== "ACCEPTED" ||
        revData.sourceType === "LEGACY_SPEND" || revData.sourceType === "RIVALS_ENTRY"
      ) {
        continue;
      }

      const cDelta = Math.max(0, Math.floor(Number(revData.coinsDelta ?? 0)));
      const gDelta = Math.max(0, Math.floor(Number(revData.gemsDelta ?? 0)));
      if (!(cDelta > 0 && spentCoins > 100 + purchasedCoins + earnedCoins + Number(uData.refundDebtCoins ?? 0)) &&
          !(gDelta > 0 && spentGems > purchasedGems + earnedGems + Number(uData.refundDebtGems ?? 0))) continue;
      if ((revData.sourceType === "STREAK_FREEZE_BUY" && streakFreezes === 0) ||
          (revData.sourceType === "PRESTIGE_STAR_BUY" && prestigeStars === 0)) continue;
      spentCoins = Math.max(0, spentCoins - cDelta);
      spentGems = Math.max(0, spentGems - gDelta);
      revertedPaths.add(revPath);

      const sType = String(revData.sourceType ?? "");
      const sId = String(revData.sourceId ?? "");
      if ((sType === "MASCOT_PURCHASE" || sType === "REWARD_PURCHASE") && sId) {
        for (const item of purchaseItems(sId)) {
          if (sId === freyaId && await isClaimUsed("freya_streak")) continue;
          unlockedSet.delete(item);
          revokedRewardIds.push(item);
        }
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
        if (st === "REVERTED") {
          throw new ApiError("failed-precondition", "This spend has already been reversed. Refresh the cloud backup.");
        }
        if (st === "DUPLICATE_IGNORED") duplicateEventIds.add(ev.eventId);
        if (st === "HELD" && !resolvedRewardIds.has(ev.eventId)) heldEventIds.push(ev.eventId);
        else acceptedEventIds.push(ev.eventId);
        continue;
      }

      const mascot = String(ev.metadata.mascotId ?? "mascot_pip").trim();
      const missingMascot = ev.sourceType === "SESSION" && mascot !== "mascot_pip" &&
        !unlockedSet.has(mascot) && !(tester && testIds.has(mascot)) && !rates.has(mascot) && !previewMascots.has(mascot);
      const needsOwner = ev.sourceType==="REWARD_PURCHASE" && Object.hasOwn(wardrobe,ev.sourceId) &&
        !unlockedSet.has(wardrobe[ev.sourceId]);
      const missingPractice = ev.sourceType === "FREYA_STREAK" && (practicePaths.size !== 15 ||
        [...practicePaths].some(([day, path]) => !acceptedPractice.has(day) &&
          snapByPath.get(path)?.data()?.practice !== true));
      if (!evalRes.valid || missingMascot || needsOwner || missingPractice) {
        if (ev.direction === "EARN") {
          batch.count(ev.sourceType,"held");
          diagnostics.add("held");
          heldCoins += Math.max(0, ev.coinsDelta);
          heldGems += Math.max(0, ev.gemsDelta);
        }
        heldReason = evalRes.heldReason || "Reward details could not be confirmed.";
        tx.create(evPath, {
          userId: uid,
          eventId: ev.eventId,
          direction: ev.direction,
          sourceType: ev.sourceType,
          sourceId: ev.sourceId,
          claimKey: ev.claimKey,
          coinsDelta: ev.coinsDelta,
          gemsDelta: ev.gemsDelta,
          epochDay: ev.epochDay,
          createdAtMillis: ev.createdAtMillis,
          syncStatus: "HELD",
          ...receipt(ev,0,0,decisionAt),proof:proofFor(originalEvents.get(ev.eventId)!),
          retryAt:ev.direction==="EARN" && retrySource(ev.sourceType) ? (nextCheck=retryAt(0,decisionAt)) : 0,
          heldReason,
          recordedAt: SERVER_TIMESTAMP,
        });
        heldEventIds.push(ev.eventId);
        continue;
      }

      const existingExtraClaim = Boolean(
        evalRes.extraClaimKey && (await isClaimUsed(evalRes.extraClaimKey))
      );
      const duplicateBonus = existingExtraClaim &&
        (ev.sourceType === "LEVEL_UP_BONUS" || ev.sourceType === "BOT_DAILY_WIN");
      if (duplicateBonus || (ev.claimKey && await isClaimUsed(ev.claimKey))) {
        // Link to the original without exposing a raw event identifier.
        const key=duplicateBonus?evalRes.extraClaimKey:ev.claimKey;
        const refPath=key?await getClaimPath(key):"";
        const prior=snapByPath.get(refPath)?.data();
        const originalPath=paidPaths.get(refPath)??(prior?.userId===uid&&typeof prior.eventId==="string"
          ? userPath+"/currency_events/"+await safeFirestoreDocId(prior.eventId):"");
        const originalRef=originalPath?(await sha256Hex(originalPath)).slice(0,12):"";
        tx.create(evPath, {
          userId: uid, eventId: ev.eventId, direction: ev.direction,
          sourceType: ev.sourceType, sourceId: ev.sourceId, claimKey: ev.claimKey,
          coinsDelta: 0, gemsDelta: 0,
          epochDay: ev.epochDay, createdAtMillis: ev.createdAtMillis,
          ...receipt(ev,0,0,decisionAt),originalRef,
          syncStatus: "DUPLICATE_IGNORED", recordedAt: SERVER_TIMESTAMP,
        });
        batch.count(ev.sourceType,"duplicate");
        duplicateEventIds.add(ev.eventId);
        acceptedEventIds.push(ev.eventId);
        continue;
      }

      let finalServerCoins = evalRes.serverCoins;
      let finalServerGems = existingExtraClaim ? 0 : evalRes.serverGems;

      if (ev.sourceType === "BOT_DAILY_WIN") {
        const wins = await Promise.all(Object.keys(BOT_REWARD_COINS).map(bot =>
          isClaimUsed(`bot_daily:${ev.epochDay}:${bot}`)));
        if (wins.filter(Boolean).length >= 3) {
          finalServerCoins = Math.max(8, Math.round(BOT_REWARD_COINS[ev.sourceId] * 0.2));
        }
      }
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

      const eligibleCoins = finalServerCoins;
      const eligibleGems = finalServerGems;
      let carryCoins=0,carryGems=0,reviewCoins=0,reviewGems=0;
      if (ev.sourceType === "FREYA_STREAK") {
        // Never undo the original purchase. Make even tester ownership permanent.
        const owned = unlockedSet.has(freyaId) || (tester && testIds.has(freyaId));
        finalServerCoins = owned ? 6000 : 0;
        earnedCoins += finalServerCoins;
        for (const item of purchaseItems(freyaId)) unlockedSet.add(item);
        inventoryChanged = true;
      } else if (ev.sourceType === "TESTER_COINS") {
        // Authorized test grants are separate from the daily practice allowance.
        earnedCoins += finalServerCoins;
      } else if (ev.direction === "EARN") {
        if (ev.sourceType === "TRAINING_BONUS" && Number(ev.metadata.workoutStepBit ?? 0) !== 3) {
          const solvedCount = Math.max(0, Math.floor(Number(ev.metadata.solvedCount ?? 0)));
          const totalSolvedCap = Math.max(0, Math.floor(Number(uData?.totalSolved ?? 0)));
          if (trainingSolvedClaimed + solvedCount > totalSolvedCap) {
            heldCoins += Math.max(0, ev.coinsDelta);
            batch.count(ev.sourceType,"held");
            diagnostics.add("training");
            nextCheck=retryAt(0,decisionAt);
            heldReason = "Training bonus exceeded backed-up solved count.";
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
              receiptVersion:1,requestedCoins:ev.coinsDelta,requestedGems:0,proof:proofFor(ev),checks:0,retryAt:nextCheck,
              heldReason,
              recordedAt: SERVER_TIMESTAMP,
            });
            heldEventIds.push(ev.eventId);
            continue;
          }
          trainingSolvedClaimed += solvedCount;
          trainingSolvedUpdated = true;
        }
        const capped = limitOfflineTransfer(finalServerCoins, finalServerGems, transferredCoins, transferredGems);
        const hitTransferLimit = capped.coins < finalServerCoins || capped.gems < finalServerGems;
        carryCoins=finalServerCoins-capped.coins;
        carryGems=finalServerGems-capped.gems;
        finalServerCoins = capped.coins;
        finalServerGems = capped.gems;
        transferredCoins += finalServerCoins;
        transferredGems += finalServerGems;
        // Migration differences and already-paid milestone gems are final
        // adjustments. Keep daily transfer limits and unrelated holds intact.
        const legacy = ev.sourceType === "LEGACY_BALANCE";
        // A second device may still expect the full medal or first-win payout.
        // Only the outstanding portion can hit the cap. Preserve any overclaim
        // above the full catalog price for review.
        const adjusted = ev.sourceType === "DAILY_CHALLENGE_MEDAL" || ev.sourceType === "BOT_DAILY_WIN";
        const expectedCoins = legacy ? eligibleCoins : adjusted
          ? eligibleCoins + Math.max(0, ev.coinsDelta - evalRes.serverCoins)
          : ev.coinsDelta;
        // Settle small verified session differences at the official price.
        // Still track any amount withheld by the daily transfer limit.
        const settleSession = ev.sourceType === "SESSION" && ev.gemsDelta === 0 &&
          ev.coinsDelta > 0 && ev.coinsDelta < COIN_REVIEW_THRESHOLD;
        const excessCoins = Math.max(carryCoins, (settleSession ? eligibleCoins : expectedCoins) - finalServerCoins);
        const excessGems = Math.max(carryGems, (legacy ? eligibleGems :
          existingExtraClaim ? Math.max(0, ev.gemsDelta - evalRes.serverGems) : ev.gemsDelta) - finalServerGems);
        reviewCoins=excessCoins-carryCoins;reviewGems=excessGems-carryGems;
        if (excessCoins > 0 || excessGems > 0) {
          heldCoins += excessCoins;
          heldGems += excessGems;
          diagnostics.add(hitTransferLimit ? "transfer_limit" : "adjusted");
          heldReason = hitTransferLimit
            ? "Some offline rewards exceeded the daily cloud transfer limit. Verified amounts transfer on a later sync."
            : `Adjusted offline reward (${ev.sourceType}) to match official values.`;
        }
        earnedCoins += finalServerCoins;
        earnedGems += finalServerGems;
        if (ev.sourceType === "STREAK_MILESTONE" && Number(ev.sourceId) === 30) {
          streakFreezes = Math.min(2, streakFreezes + 1);
          streakFreezeChanged = true;
        }
      } else {
        spentCoins += finalServerCoins;
        spentGems += finalServerGems;
        if (ev.sourceType === "MASCOT_PURCHASE" || ev.sourceType === "REWARD_PURCHASE") {
          for (const item of purchaseItems(ev.sourceId)) unlockedSet.add(item);
          inventoryChanged = true;
        }
        if (ev.sourceType === "STREAK_FREEZE_BUY") {
          streakFreezes = Math.min(2, streakFreezes + 1);
          streakFreezeChanged = true;
        } else if (ev.sourceType === "PRESTIGE_STAR_BUY") {
          prestigeStars = Math.min(5000, prestigeStars + 1);
          prestigeStarChanged = true;
        }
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
        paidPaths.set(cPath,evPath);
        const practice = ev.sourceType === "STREAK_DAY" && ev.metadata.practice === 1;
        if (practice) acceptedPractice.add(ev.epochDay);
        tx.create(cPath, {
          ...(practice ? { practice: true } : {}),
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
        paidPaths.set(exPath,evPath);
        tx.create(exPath, {
          userId: uid,
          claimKey: evalRes.extraClaimKey,
          sourceType: ev.sourceType,
          eventId: ev.eventId,
          claimedAt: SERVER_TIMESTAMP,
        });
      }

      const original=originalEvents.get(ev.eventId)!;
      const bonusId=String(original.metadata.mascotId??"");
      const gameAt=Number(original.metadata.sessionTimestamp);
      const bonusAmount=ev.sourceType==="SESSION" && ev.metadata.mascotId==="mascot_pip" &&
        original.metadata.mode===ev.sourceId && original.metadata.sessionMode===ev.sourceId &&
        bonusId!=="mascot_pip" && /^mascot_[a-z0-9_]{1,50}$/.test(bonusId) &&
        Number.isSafeInteger(gameAt)&&gameAt>0&&gameAt<=decisionAt
        ? Math.max(0,Math.min(ev.coinsDelta,evaluateIncomingEvent(original,rates.get(bonusId)).serverCoins)-eligibleCoins):0;
      const due=carryCoins+carryGems?(transferDay+1)*DAY:bonusAmount?retryAt(0,decisionAt):0;
      if(due){
        deferred.queued=true;
        if(!deferred.next||deferred.next>due)deferred.next=due;
      }
      batch.add(evPath, {
        ...receipt(ev,finalServerCoins,finalServerGems,decisionAt),
        verifiedCoins:ev.sourceType === "FREYA_STREAK" ? finalServerCoins : eligibleCoins,verifiedGems:eligibleGems,carryCoins,carryGems,reviewCoins,reviewGems,
        rewardPending:!!due,retryAt:due,
        ...(bonusAmount?{bonusPending:true,bonusAmount,bonusId,gameAt}:{}),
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
        ...(ev.sourceType === "LEGACY_BALANCE" ? {
          migrationAdjustedCoins: ev.coinsDelta - eligibleCoins,
          migrationAdjustedGems: ev.gemsDelta - eligibleGems,
        } : {}),
        metadataJson: JSON.stringify(proofFor(ev)),
        syncStatus: "ACCEPTED",
        recordedAt: SERVER_TIMESTAMP,
      },{},true);
      acceptedEventIds.push(ev.eventId);
      if (ev.direction === "EARN" && !existingExtraClaim) newlyEarned.push(ev);
    }

    const leagueGain=league && profile ? await creditPractice(tx,uid,profile,
      newlyEarned,league):null;
    const maxSpendableCoins = 100 + purchasedCoins + earnedCoins;
    const maxSpendableGems = purchasedGems + earnedGems;
    const overspendCoins = Math.max(0, spentCoins - maxSpendableCoins);
    const overspendGems = Math.max(0, spentGems - maxSpendableGems);

    const nextSparkCoins = Math.max(0, maxSpendableCoins - spentCoins);
    const nextSparkGems = Math.max(0, maxSpendableGems - spentGems);

    const holds = settleHolds({ ...uData, heldCoins, heldGems, heldReason },
      maxSpendableCoins - spentCoins, maxSpendableGems - spentGems);
    batch.flush(uData??{},holds);
    ({ heldCoins, heldGems, heldReason } = holds);
    heldCoins = Math.min(100_000_000, heldCoins);
    heldGems = Math.min(10_000_000, heldGems);
    const overspendConflict = holds.pendingSpendConflict;
    if (overspendConflict && !heldReason) {
      heldReason = "Recent spending exceeded your balance. Choose which unlocks to return.";
    }

    // Only a remaining shortfall needs a list of purchases to offer for return.
    // FirestoreTx buffers writes until commit. This query sees the original
    // snapshot, so exclude actual reversals and preserve new in-batch spends.
    if (overspendConflict) {
      const activeSpendsSnap = await tx.query(
        `${userPath}/currency_events`,
        [
          { field: "direction", op: "EQUAL", value: "SPEND" },
          { field: "syncStatus", op: "EQUAL", value: "ACCEPTED" },
        ],
        100, ["createdAtMillis"]
      );
      const remember = (d: (typeof activeSpendsSnap)[number]) => {
        const sd = d.data() ?? {};
        if (sd.sourceType === "LEGACY_SPEND" || sd.sourceType === "RIVALS_ENTRY" || revertedPaths.has(d.path) || activeSpendMap.has(d.id)) return;
        activeSpendMap.set(d.id, {
          eventId: String(sd.eventId ?? d.id),
          sourceType: String(sd.sourceType ?? ""),
          sourceId: String(sd.sourceId ?? ""),
          coinsDelta: Math.max(0, Math.floor(Number(sd.coinsDelta ?? 0))),
          gemsDelta: Math.max(0, Math.floor(Number(sd.gemsDelta ?? 0))),
          createdAtMillis: Math.max(0, Math.floor(Number(sd.createdAtMillis ?? 0))),
        });
      };
      activeSpendsSnap.forEach(remember);
      // An arbitrary number of newer consumables can hide a permanent unlock.
      // Equality-only lookups stay bounded by the catalog (one active claim per
      // item). For consumables skip up to this request's own buffered returns.
      if (activeSpendsSnap.length === 100) {
        const seen = [...activeSpendMap.values()];
        const missingCoins = overspendCoins > holds.refundDebtCoins && !seen.some(e =>
          e.coinsDelta > 0 && (e.sourceType !== "STREAK_FREEZE_BUY" || streakFreezes > 0) &&
          (e.sourceType !== "PRESTIGE_STAR_BUY" || prestigeStars > 0));
        const missingGems = overspendGems > holds.refundDebtGems && !seen.some(e => e.gemsDelta > 0);
        const include = async (sourceType: string, limit: number) => {
          const rows = await tx.query(`${userPath}/currency_events`, [
            {field:"direction", op:"EQUAL", value:"SPEND"},
            {field:"syncStatus", op:"EQUAL", value:"ACCEPTED"},
            {field:"sourceType", op:"EQUAL", value:sourceType},
          ], limit);
          rows.forEach(remember);
        };
        if (missingCoins || missingGems) await include("REWARD_PURCHASE", Object.keys(REWARD_COSTS).length);
        if (missingCoins) {
          await include("MASCOT_PURCHASE", Object.keys(MASCOT_COSTS).length);
          if (streakFreezes) await include("STREAK_FREEZE_BUY", revertedPaths.size + 1);
          if (prestigeStars) await include("PRESTIGE_STAR_BUY", revertedPaths.size + 1);
        }
      }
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
      refundDebtCoins: holds.refundDebtCoins,
      refundDebtGems: holds.refundDebtGems,
      offlineTransferDay: transferDay,
      offlineTransferCoins: transferredCoins,
      offlineTransferGems: transferredGems,
      updatedAt: SERVER_TIMESTAMP,
    };
    if(deferred.queued || uData?.rewardQueued){
      userPatch.rewardQueued=deferred.queued;
      userPatch.rewardQueueCursor=deferred.cursor;
      userPatch.rewardNext=deferred.next;
    }
    if (recoveryCursor || uData?.rewardRecoveryCursor) {
      userPatch.rewardRecoveryCursor = heldCoins > holds.refundDebtCoins || heldGems > holds.refundDebtGems
        ? recoveryCursor : "";
    }
    if (tester && testIds.size > 0) userPatch.testerRewardIds = [...testIds].slice(0,300);
    if (inventoryChanged || revokedRewardIds.length > 0) {
      userPatch.unlockedRewardIds = Array.from(unlockedSet).slice(0, 300);
    }
    if (streakFreezeRefundCount > 0 || streakFreezeChanged) userPatch.streakFreezes = streakFreezes;
    if (prestigeStarRefundCount > 0 || prestigeStarChanged) userPatch.prestigeStars = prestigeStars;
    if (trainingSolvedUpdated) userPatch.trainingSolvedClaimed = trainingSolvedClaimed;

    // A rollback removes cloud inventory. Invalidate stale device uploads as
    // well as the active staged snapshot's pointer version in the same commit.
    if (revertedEventIds.length > 0) {
      userPatch.syncVersion = Number(uData?.syncVersion ?? 1) + 1;
      if (uData?.backupSnapshotId) userPatch.backupSnapshotVersion = userPatch.syncVersion;
    }
    if (userSnap?.exists) {
      // Keep the timestamp stable on a pure balance check. Ledger changes
      // must still invalidate a concurrent restore even if the net is zero.
      const changed = orderedEvents.length || rawRevertIds.length ||
        Object.entries(userPatch).some(([field,value]) => field !== "updatedAt" &&
          JSON.stringify(uData?.[field]) !== JSON.stringify(value));
      if (changed) tx.update(userPath, userPatch);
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

    const eligibleReturns = overspendConflict
      ? Array.from(activeSpendMap.values())
          .filter(e => (e.sourceType !== "STREAK_FREEZE_BUY" || streakFreezes > 0) &&
                       (e.sourceType !== "PRESTIGE_STAR_BUY" || prestigeStars > 0))
          .filter(e => (overspendCoins > holds.refundDebtCoins && e.coinsDelta > 0) || (overspendGems > holds.refundDebtGems && e.gemsDelta > 0))
          .sort((a, b) => b.createdAtMillis - a.createdAtMillis)
      : [];
    const conflictingEvents = eligibleReturns.slice(0, 30);
    // A long run of one currency must not crowd the other out of the dialog.
    if (overspendCoins > holds.refundDebtCoins && overspendGems > holds.refundDebtGems &&
        eligibleReturns.length > conflictingEvents.length) {
      for (const key of ["coinsDelta", "gemsDelta"] as const) {
        if (conflictingEvents.some(item => item[key] > 0)) continue;
        const other = eligibleReturns.find(item => item[key] > 0);
        if (other) conflictingEvents[conflictingEvents.length - 1] = other;
      }
    }

    if ((heldCoins > holds.refundDebtCoins || heldGems > holds.refundDebtGems) &&
        !diagnostics.has("stale") && !diagnostics.has("held") && !diagnostics.has("training") &&
        !diagnostics.has("transfer_limit") && !diagnostics.has("adjusted")) {
      diagnostics.add("unresolved");
    }
    return {
      diagnostics,rewardCounts:batch.counts,
      rewardRetryAt:nextCheck && deferred.next ? Math.min(nextCheck,deferred.next) : nextCheck || deferred.next,
      leagueGain,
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
      refundDebtCoins: holds.refundDebtCoins,
      refundDebtGems: holds.refundDebtGems,
      overspendConflict,
      overspendCoins,
      overspendGems,
      acceptedEventIds,
      resolvedRewardIds: Array.from(resolvedRewardIds),
      duplicateEventIds: Array.from(duplicateEventIds),
      heldEventIds,
      revertedEventIds,
      revokedRewardIds,
      streakFreezeRefundCount,
      prestigeStarRefundCount,
      conflictingEvents,
    };
  });
  // The transaction callback may run more than once. Publish only committed signals.
  try {
    if(Object.keys(rewardCounts).length) console.info({event:"reward_counts_v1",counts:rewardCounts});
  } catch { /* Diagnostics must never affect a committed wallet. */ }
  for (const outcome of diagnostics) {
    commerce("reward", outcome, outcome === "recovered" || outcome === "duplicate_cleared" ? "info" : "warn");
  }
  if (wallet.overspendConflict) commerce("wallet", "spend_conflict", "warn");
  return wallet;
}

const KNOWN_USER_SUBCOLLECTIONS = [
  "player_safety",
  "admin_support",
  "backup_snapshots",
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
  "support_gifts",
  "rate_limits",
  "leaderboard_sessions",
  "leaderboard_challenges",
];

const ACCOUNT_DELETION_JOBS = "account_deletion_jobs";
const DELETION_LEASE_MS = 2 * 60_000;

export async function handleDeleteUserAccountData(
  db: FirestoreRestClient,
  uid: string,
  authTimeSec: number,
  receipt?: unknown
) {
  const nowSec = Math.floor(Date.now() / 1000);
  if (!authTimeSec || nowSec - authTimeSec > RECENT_AUTH_MAX_AGE_SECONDS) {
    throw new ApiError(
      "failed-precondition",
      "REAUTH_REQUIRED: Please confirm your identity before permanently deleting your account."
    );
  }

  const receiptHash = typeof receipt === "string" && receipt.length === 115 ? await sha256Hex(receipt) : null;
  const jobPath = `${ACCOUNT_DELETION_JOBS}/${uid}`;
  await db.runTransaction(async (tx) => {
    const [job, profile] = await tx.getAll(jobPath, `users/${uid}`);
    if (job.exists && profile.data()?.deletingAccount !== true) {
      throw new ApiError("failed-precondition", "Deletion lock is missing.");
    }
    if (!job.exists) {
      tx.set(`users/${uid}`, { deletingAccount: true }, { merge: true });
      tx.create(jobPath, { nextAttemptMillis: 0, ...(receiptHash ? {receiptHash} : {}) });
    }
  });
  // Return once the write lock and retry job are durable. A slow sweep or
  // removal of the Auth session must not turn acceptance into a client error.
  return { deleted: false, continuationRequired: true };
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
  const leaseId = crypto.randomUUID();
  const leaseUntil = now + DELETION_LEASE_MS;
  const job = await db.runTransaction(async (tx) => {
    const [snap, profile] = await tx.getAll(jobPath, userPath);
    const data = snap.data();
    if (data && profile.data()?.deletingAccount !== true) {
      // Let other due jobs run while this inconsistency is investigated.
      tx.update(jobPath, { nextAttemptMillis: now + 3600000 });
      return { data, acquired: false, invalid: true };
    }
    if (data && Number(data.nextAttemptMillis) <= now && Number(data.purgeAfterMillis ?? 0) <= now) {
      tx.update(jobPath, { nextAttemptMillis: leaseUntil, leaseId });
      return { data, acquired: true };
    }
    return { data, acquired: false };
  });
  if (job.invalid) throw new ApiError("failed-precondition", "Deletion lock is missing.");
  const purgeAfter = Number(job.data?.purgeAfterMillis ?? 0);
  if (!job.acquired) {
    const stillRunning = purgeAfter === 0 && !!job.data;
    return { deleted: !stillRunning, continuationRequired: stillRunning, retryLater: stillRunning };
  }

  // A slow sweep can outlive its lease. Fence every destructive commit,
  // including paged deletes, against the job and the profile in one transaction.
  class Superseded extends Error {}
  const guarded = (apply: (tx: FirestoreTx) => void | Promise<void>) =>
    db.runTransaction(async tx => {
      const [current, profile] = await tx.getAll(jobPath, userPath);
      if (current.data()?.leaseId !== leaseId || current.data()?.nextAttemptMillis !== leaseUntil ||
          profile.data()?.deletingAccount !== true || Date.now() >= leaseUntil) throw new Superseded();
      await apply(tx);
    });
  try {
    if (purgeAfter > 0) {
      await guarded(tx => {
        tx.delete("dev_testers/"+uid);
        tx.delete(userPath);
        tx.delete(jobPath);
        tx.delete(devicePath(uid));
      });
      return { deleted: true, continuationRequired: false };
    }

    await guarded(async tx => { await forgetSeat(tx,uid); await eraseRival(tx,uid); await eraseLeague(tx,uid); });
    if (!(await cleanDeletedAccountData(db, uid, guarded))) {
      await guarded(tx => tx.update(jobPath, { nextAttemptMillis: 0 }));
      return { deleted: false, continuationRequired: true };
    }

    // Auth is external to Firestore. Check immediately before calling it and
    // leave the job retryable if ownership changes while the request is in flight.
    const accessToken = await getToken();
    await guarded(() => {});
    await deleteFirebaseAuthUser(accessToken, env.FIREBASE_PROJECT_ID, uid);
    const purgeAfterMillis = Date.now() + 65 * 60_000;
    await guarded(tx => {
      tx.set(userPath, { deletingAccount: true });
      tx.set(jobPath, { purgeAfterMillis, nextAttemptMillis: purgeAfterMillis,
        ...(job.data?.receiptHash ? { receiptHash: job.data.receiptHash } : {}) });
    });
    return { deleted: true, continuationRequired: false };
  } catch (err) {
    if (err instanceof Superseded) return { deleted: false, continuationRequired: true, retryLater: true };
    console.error("Account deletion job will retry", { phase: purgeAfter > 0 ? "purge" : "cleanup" });
    // Yield the next cron slot to other due accounts. Never resurrect a
    // completed job or overwrite a newer lease.
    await db.runTransaction(async tx => {
      const current = (await tx.get(jobPath)).data();
      if (current?.leaseId !== leaseId || current.nextAttemptMillis !== leaseUntil) return;
      const attempts = Number(current.attempts ?? 0) + 1;
      tx.update(jobPath, { attempts, nextAttemptMillis: Date.now() + Math.min(360, 15 * 2 ** Math.min(attempts - 1, 5)) * 60000 });
    }).catch(() => undefined);
    throw err;
  }
}

async function cleanDeletedAccountData(
  db: FirestoreRestClient, uid: string, guarded: (apply: (tx: FirestoreTx) => void) => Promise<void>
): Promise<boolean> {
  const userPath = `users/${uid}`;
  // A guarded mutation uses begin, batchGet and commit requests.
  const writeCost = 3;
  let budget = 28;
  // Drain the first page and list again on the next lease. Never delete the
  // parent or call Auth while a child collection page is outstanding.
  let moreCollections = false;
  const deferPage = () => { moreCollections = true; return false; };
  const discovered = await db.listCollectionIds(userPath, deferPage);
  budget--;
  const collections = new Set([...discovered, ...KNOWN_USER_SUBCOLLECTIONS]);
  if (collections.delete("backup_snapshots")) {
    const snapshots = await db.listBackupParents(userPath);
    budget--;
    for (const path of snapshots.paths) {
      let moreChildren = false;
      const subcollections = await db.listCollectionIds(path, () => { moreChildren = true; return false; });
      budget--;
      for (const collection of subcollections) {
        if (!(await clearCollection(`${path}/${collection}`))) return false;
      }
      if (moreChildren || budget < writeCost) return false;
      await guarded(tx => tx.delete(path));
      budget -= writeCost;
    }
    if (snapshots.more) return false;
    if (snapshots.paths.length) {
      const remaining = await db.listBackupParents(userPath);
      budget--;
      if (remaining.paths.length || remaining.more) return false;
    }
  }
  for (const name of collections) {
    if (!(await clearCollection(`${userPath}/${name}`))) return false;
  }
  if (moreCollections) return false;
  for (const collection of ["weekly_leaderboard", PLAY_DELIVERY_JOBS, REFUND_RETRY_JOBS, PENDING_JOBS, PLAY_ACCOUNTS]) {
    if (!(await clearCollection(collection, uid))) return false;
  }
  while (budget > writeCost) {
    const tokens = await db.queryCollection("play_purchase_tokens", [
      { field: "userId", op: "EQUAL", value: uid },
    ], 300);
    budget--;
    if (tokens.length === 0) return true;
    await guarded(tx => tokens.forEach(token => tx.update(token.path, {
      userId: "__deleted__", orderId: "", purchaseKind:null, currency:null, paidPaise:null, accountDeletedAt: SERVER_TIMESTAMP
    })));
    budget -= writeCost;
    if (tokens.length < 300) return true;
  }
  return false;

  async function clearCollection(path: string, owner?: string): Promise<boolean> {
    const filters = owner ? [{ field: "userId", op: "EQUAL" as const, value: owner }] : [];
    while (budget > writeCost) {
      const batch = await db.queryCollection(path, filters, 300);
      budget--;
      if (batch.length === 0) return true;
      await guarded(tx => batch.forEach(doc => tx.delete(doc.path)));
      budget -= writeCost;
      if (batch.length < 300) return true;
    }
    return false;
  }
}

// Firestore createTime survives retries and the final token grace period.
// No new user fields, persistent audit copies or per-user monitoring labels.
export async function checkDeletionBacklog(db: FirestoreRestClient, now = Date.now()) {
  const jobs = await db.queryCollection(ACCOUNT_DELETION_JOBS, [], 51);
  if (jobs.length > 50 || jobs.some(job => {
    const created = Date.parse(job.createTime ?? "");
    return !Number.isFinite(created) || created <= now - 24 * 60 * 60_000;
  })) throw new Error("Account cleanup queue needs review");
}

async function runAccountDeletionJobs(env: Env, db: FirestoreRestClient, getToken: () => Promise<string>) {
  const jobs = await db.queryCollection(ACCOUNT_DELETION_JOBS, [
    { field: "nextAttemptMillis", op: "LESS_THAN_OR_EQUAL", value: Date.now() },
  ], 1);
  for (const job of jobs) {
    await advanceAccountDeletion(env, db, getToken, job.id);
  }
  return jobs.length > 0;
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
      commerce("refund", "cleared", "info");
    } catch (error) {
      const attempts = Number(data.attempts ?? 0) + 1;
      const needsReview = reviewOrder(error, attempts);
      const nextAttemptMillis = needsReview ? Number.MAX_SAFE_INTEGER : Date.now() + Math.min(24 * 60, 10 * 2 ** Math.min(attempts, 8)) * 60_000;
      const changed = await db.runTransaction(async (tx) => {
        const existing = await tx.get(job.path);
        if (existing.exists) tx.update(job.path, { attempts, nextAttemptMillis, needsReview });
        return existing.exists;
      });
      if (changed) commerce("refund", needsReview ? "review" : aged(job.createTime, 1) ? "delayed" : "retry",
        "error", attempts);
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
  const pendingStart = Number(prevData.pendingStartMillis);
  // Keep the original 29-day window while paging, up to a minute before Play’s 30-day boundary.
  const resume = pendingThrough > now - 29 * day && pendingThrough <= now &&
    Number.isSafeInteger(pendingStart) && pendingStart >= now - 30 * day + 60_000 && pendingStart < pendingThrough;
  const through = resume ? pendingThrough : now;
  const start = resume
    ? Number(prevData.pendingStartMillis)
    : Math.max(now - 29 * day, Math.min(last, through) - 6 * 60 * 60 * 1000);
  let page = resume ? String(prevData.pendingPageToken ?? "") || undefined : undefined;
  let itemOffset = resume ? Math.max(0, Number(prevData.pendingItemOffset ?? 0)) : 0;
  const accessToken = await getToken();
  let processed = 0;

  // Overlapping scheduled runs may both finish. Only the run that read the
  // current cursor can advance it. Retried refunds are independently idempotent.
  async function commitPosition(progress: DocData) {
    await db.runTransaction(async tx => {
      const latest = (await tx.get(checkpointPath)).data();
      if (Number(latest?.revision ?? 0) !== Number(prevData.revision ?? 0)) return;
      tx.set(checkpointPath, { ...progress, revision: Number(prevData.revision ?? 0) + 1 }, {merge:true});
    });
  }

  async function savePosition(nextPage: string | undefined, nextOffset = 0) {
    await commitPosition({
      throughMillis: last,
      pendingStartMillis: start,
      pendingThroughMillis: through,
      pendingPageToken: nextPage ?? "",
      pendingItemOffset: nextOffset,
      updatedAt: SERVER_TIMESTAMP,
    });
  }

  for (let scannedPages = 0; scannedPages < 2; scannedPages++) {
    let response;
    try {
      response = await listPlayVoidedPurchases(accessToken, env.PLAY_PACKAGE_NAME, start, through, page);
    } catch (error) {
      if (!page || !(error instanceof PlayQueryError) || ![400, 410].includes(error.playStatus)) throw error;
      // A token may expire between scheduled runs. Restart this bounded window,
      // never skip to "now". Previously recorded voids are idempotent.
      await savePosition(undefined);
      return;
    }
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
      if (processed >= 3) {
        await savePosition(page, index);
        return;
      }
      processed++;
      const partial = item.voidedQuantity != null;
      try {
        await reconcileVoidedPurchase(env, db, accessToken, item.tokenHash, item.purchaseToken, item.voidedMillis, partial, saved);
      } catch {
        // Persist the retry before advancing the Play cursor.
        const queued = await db.runTransaction(async (tx) => {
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
            return true;
          }
          return false;
        });
        if (queued) commerce("refund", "retry", "error");
      }
    }

    page = response.tokenPagination?.nextPageToken || undefined;
    itemOffset = 0;
    if (!page) {
      await commitPosition({
        throughMillis: through,
        pendingStartMillis: 0,
        pendingThroughMillis: 0,
        pendingPageToken: "",
        pendingItemOffset: 0,
        updatedAt: SERVER_TIMESTAMP,
      });
      return;
    }
  }

  await savePosition(page);
}

export async function runArchiveWeeklyLeaderboard(db: FirestoreRestClient): Promise<void> {
  const cutoffMillis = Date.now() - 30 * 24 * 60 * 60 * 1000;
  for (let page = 0; page < 10; page++) {
    const oldEntries = await db.queryCollection(
      "weekly_leaderboard",
      [{ field: "updatedAt", op: "LESS_THAN", value: new Date(cutoffMillis) }],
      400
    );
    if (!oldEntries.length) return;
    await db.deleteDocs(oldEntries.map((doc) => doc.path));
    if (oldEntries.length < 400) return;
  }
  console.warn("Leaderboard archive reached its weekly batch limit");
}

const MAX_REQUEST_BYTES = 512 * 1024;
const routes = new Set([
  "rivals",
  "claimDevice", "readStandings", "potatoLeague", "redeemCode", "giftInbox", "developerCode",
  "recoverPlayOrder", "verifyPlayPurchase", "reconcilePlayPurchases", "syncCloudWallet",
  "startLeaderboardChallenge", "publishWeeklyLeaderboard", "deleteUserAccountData",
]);

function tooLarge(): ApiError {
  return new ApiError("resource-exhausted", "Request too large.", 413);
}

function isRecord(value: unknown): value is DocData {
  return value !== null && typeof value === "object" && !Array.isArray(value);
}

export async function readRequestData(request: Request, byteLimit = MAX_REQUEST_BYTES): Promise<DocData> {
  const reader = request.body?.getReader();
  if (!reader) throw new ApiError("invalid-argument", "JSON body required.");
  const decoder = new TextDecoder("utf-8", { fatal: true, ignoreBOM: false });
  let size = 0;
  let text = "";
  try {
    while (true) {
      const { value, done } = await reader.read();
      if (done) break;
      size += value.byteLength;
      if (size > byteLimit) {
        await reader.cancel().catch(() => {});
        throw tooLarge();
      }
      text += decoder.decode(value, { stream: true });
    }
    const body: unknown = JSON.parse(text + decoder.decode());
    if (isRecord(body)) {
      const data = Object.hasOwn(body, "data") ? body.data : body;
      if (isRecord(data)) return data;
    }
  } catch (err) {
    if (err instanceof ApiError) throw err;
  } finally {
    reader.releaseLock();
  }
  throw new ApiError("invalid-argument", "Expected a JSON object.");
}

// When closing midweek, existing standings may finish at the next reset.
// This cutoff never enables reads, scoring, enrollment or sprint starts.
export function finishingClosedWeek(env:Partial<Env>,now:number) {
  const final=Number(env.LEAGUE_FINAL_WEEK);
  return env.WEEKLY_LEAGUE_ENABLED==="false" && Number.isSafeInteger(final) &&
    serverUtcWeekNumber(now)===final+1;
}

// Only emit known operation names. Never serialize requests, responses or exceptions.
type Job = "voided_purchases" | "refund_retries" | "pending_purchases" |
  "play_notifications" | "maintenance" | "play_delivery" | "league_settlement" |
  "archive" | "payment_fallback" | "league_groups" | "dispatch" |
  "rival_notification" | "account_cleanup" | "deletion_backlog";

function emit(level: "info" | "warn" | "error", fields: Record<string, string | number | boolean>) {
  try {
    console[level]({ event: "potato_worker_v1", ...fields });
  } catch {
    // Telemetry must never change a response or cause a retry.
  }
}

export async function observeJob(job: Job, work: Promise<unknown>, start = Date.now()): Promise<void> {
  try {
    await work;
  } catch (error) {
    emit("error", { kind: "job", job, outcome: "failed", durationMs: Math.max(0, Date.now() - start) });
    throw error;
  }
  const durationMs = Math.max(0, Date.now() - start);
  emit(durationMs >= 30000 ? "warn" : "info", { kind: "job", job, outcome: "completed", durationMs });
}

type RivalTiming = {action?:string; usage?:FirestoreRestClient["usage"]; result?:boolean};
export async function observeRequest(path: string, run: () => Promise<Response>, timing?:RivalTiming): Promise<Response> {
  const route = !path || path === "health" ? "health" :
    routes.has(path) || path === "deletionStatus" ? path : "unknown";
  const start = Date.now();
  let status = 500;
  try {
    const response = await run();
    status = response.status;
    return response;
  } finally {
    const durationMs = Math.max(0, Date.now() - start);
    const slow = durationMs >= 2000;
    const usage=route==="rivals"?timing?.usage:undefined;
    const action=timing?.result?"result":timing?.action;
    const stage=action&&["invite","join","ready","answer","state","result","accept","leave","cancel"].includes(action)?action:"other";
    const rate = status >= 500 || slow || status === 429 || (usage && (status>=400 || usage.transactions>1 && ["invite","join","ready","answer","state"].includes(stage))) ? 1 : 0.01;
    if (rate === 1 || Math.random() < rate) {
      emit(status >= 500 ? "error" : slow || status === 429 ? "warn" : "info",
        { kind: "request", route, status, durationMs, slow, sampleRate: rate,
          ...(usage?{stage,dbMs:usage.dbMs,commitMs:usage.commitMs,dbRequests:usage.requests,transactions:usage.transactions,aborts:usage.aborts,lookups:usage.lookups,committedWrites:usage.committedWrites}:{}) });
    }
  }
}

const handlers = {
  async fetch(request: Request, env: Env, route: string, ctx?: ExecutionContext, timing?:RivalTiming): Promise<Response> {
    if (request.method === "GET" && (route === "" || route === "health")) {
      const response = jsonResponse({ ok: true, service: "potatomath-api" });
      if (typeof POTATO_WORKER_SOURCE === "string") {
        response.headers.set("X-Potato-Worker", POTATO_WORKER_SOURCE);
      }
      return response;
    }

    const upgrade=route==="rivals" && request.method==="GET" && request.headers.get("Upgrade")?.toLowerCase()==="websocket";
    if(upgrade && (!env.RIVAL_ROOMS || env.RIVALS_ACCESS!=="public" || request.headers.has("Origin")))
      return new Response(null,{status:403});
    if (request.method !== "POST" && !upgrade) {
      return jsonResponse({ error: { code: "invalid-argument", message: "Method not allowed." } }, 405);
    }

    try {
      if (route === "deletionStatus") {
        if (Number(request.headers.get("Content-Length")) > 1024) throw tooLarge();
        const data = await readRequestData(request, 1024);
        const accepted = await deletionAccepted(createClients(env).db, env.GOOGLE_SERVICE_ACCOUNT_JSON, data.uid, data.receipt);
        return jsonResponse({ result: { accepted } });
      }
      if (!routes.has(route)) throw new ApiError("not-found", "Unknown endpoint.");
      if (Number(request.headers.get("Content-Length")) > MAX_REQUEST_BYTES) throw tooLarge();
      const user = await verifyFirebaseIdToken(
        request.headers.get("Authorization"),
        env.FIREBASE_PROJECT_ID
      );

      const data:DocData = upgrade ? {
        action:"state",protocol:2,liveId:request.headers.get("X-Match"),
        liveCode:request.headers.get("X-Opponent"),deviceKey:request.headers.get("X-Device-Key")
      } : await readRequestData(request, route === "recoverPlayOrder" || route === "redeemCode" || route === "giftInbox" || route === "developerCode" ? 1024 : MAX_REQUEST_BYTES);
      const privateIds=route==="rivals"&&user.emailVerified&&env.RIVALS_ACCESS==="private"
        ? await rosterFor(createClients(env).db,env):undefined;
      const openRivals=route==="rivals"&&user.emailVerified&&env.RIVALS_ACCESS==="public";
      if(route==="rivals"&&!openRivals&&!privateIds?.has(user.uid))return jsonResponse({result:{enabled:false}});

      const league=env.WEEKLY_LEAGUE_ENABLED==="true" ? trialOptions(env,route,data.leagueVersion) : undefined;
      if (route === "potatoLeague" && !league) throw new ApiError("failed-precondition","Potato League is paused.");
      if (league && route==="readStandings") throw new ApiError("failed-precondition","Update Potato Math to join Potato League.");
      if (route === "potatoLeague" || route === "startLeaderboardChallenge" || route === "publishWeeklyLeaderboard" || route === "readStandings") {
        const draining = env.WEEKLY_LEAGUE_ENABLED === "draining" && route === "publishWeeklyLeaderboard";
        if (env.WEEKLY_LEAGUE_ENABLED !== "true" && !draining) {
          throw new ApiError("failed-precondition", "Rankings are closed.");
        }
        if (!user.emailVerified) throw new ApiError("permission-denied", "Verify your email before ranking.");
      }
      const { db: serviceDb, getToken } = createClients(env);
      if (route === "claimDevice") {
        await enforceRateLimit(serviceDb, user.uid, route, 15, 60_000, true);
        const result = await claimDevice(serviceDb, user.uid, user.authTime, data);
        if (env.LOG_DB_USAGE === "true") console.info("db-usage", {route, ...serviceDb.usage});
        if (result.status === "active" && data.resume === true && data.deletionReceipt === true) {
          return jsonResponse({result: {...result, receipt: await issueReceipt(env.GOOGLE_SERVICE_ACCOUNT_JSON, user.uid)}});
        }
        return jsonResponse({ result });
      }
      const device = await deviceGuard(user.uid, user.authTime, data.deviceKey);
      const scope=env.PLAYER_LIMITS_V1==="true"?scopeFor(route,data):undefined;
      const feature=env.EMERGENCY_V1==="true"?featureFor(route,data):undefined;
      const combined=openRivals && typeof data.action==="string" && ["invite","join","ready"].includes(data.action);
      let openRivalsRateCheck=openRivals&&data.action!=="state"&&data.action!=="answer";
      let lobbyGeneration="";
      const lobbyEnabled=openRivals && env.RIVAL_LOBBY_V1==="true" && env.RIVAL_ROOMS_V1==="true" &&
        !!env.RIVAL_ROOMS && data.roomVersion===1 && data.lobbyVersion===1 && !upgrade;
      const guard=async (tx:Parameters<typeof device>[0])=>{
        await device(tx);
        if(lobbyEnabled)lobbyGeneration=String((await tx.get("device_sessions/"+user.uid)).data()?.generation??"");
        if(privateIds&&env.RIVALS_ROSTER_SOURCE==="managed"&&data.action!=="state"&&data.action!=="answer")
          await checkRoster(tx,privateIds);
        if(scope)await enforceLimit(tx,user.uid,scope);
        if(feature)await guardFeature(tx,feature);
      };
      // Recheck inside the transaction on every attempt, including retries.
      const db = new FirestoreRestClient(env.FIREBASE_PROJECT_ID, env.FIRESTORE_DATABASE_ID, getToken, guard);
      if(openRivals)db.startWithReads(()=>initialRivalsPaths(user.uid,data.action,openRivalsRateCheck,!!scope,!!feature,!!data.liveId||!!data.frameId,combined));

      let result: unknown;
      switch (route) {
        case "rivals": {
          if (data.protocol !== 2) return jsonResponse({ result: { enabled: false, updateRequired: true } });
          if(timing){timing.action=typeof data.action==="string"?data.action:"other";timing.usage=db.usage;}
          if(!combined){
            if (data.action === "invite" || data.action === "add") await enforceRateLimit(db, user.uid, route, 6, 60000);
            else if (data.action !== "state" && data.action !== "answer")
              await enforceRateLimit(db, user.uid, "rivalControls", 45, 60000);
            openRivalsRateCheck=false;
          }
          const charge=combined?(tx:FirestoreTx)=>chargeRequest(tx,user.uid,data.action==="invite"?"rivals":"rivalControls",data.action==="invite"?6:45,60000):undefined;
          // A pass continues the just-authorized lease. Never extend it or
          // exchange it across Firebase sign-ins, devices, rooms or player sides.
          const binding=openRivals && env.RIVAL_ROOMS && typeof data.deviceKey==="string" &&
            (upgrade || lobbyEnabled || (data.roomVersion===1 && (data.action==="ready" || data.action==="state")))
            ? await sha256Hex(JSON.stringify([user.uid,user.authTime,data.deviceKey])):undefined;
          if(upgrade && binding && env.RIVAL_ROOMS && env.RIVAL_ROOMS_V1==="true"){
            if(request.headers.get("X-Rival-Lobby")==="1" && env.RIVAL_LOBBY_V1==="true"){
              const rooms=env.RIVAL_ROOMS;
              return rooms.get(rooms.idFromName("lobby-v1")).fetch("https://room.internal/watch",
                {headers:{Upgrade:"websocket","X-Seat":user.uid,"X-Binding":binding}});
            }
            const socket=await usePass(env.RIVAL_ROOMS,data.liveId,request.headers.get("X-Rival-Pass"),binding);
            if(socket)return socket;
          }
          const lobby:LobbyContext|undefined=lobbyEnabled && env.RIVAL_ROOMS && binding ?
            {rooms:env.RIVAL_ROOMS,uid:user.uid,binding,paid:env.RIVAL_FEES_V1==="true",
             rewards:env.RIVALS_REWARDS==="true",limits:env.PLAYER_LIMITS_V1==="true",emergency:env.EMERGENCY_V1==="true"}:undefined;
          if(lobby && data.action==="state" && data.atBell===true && typeof data.liveId==="string" &&
             data.liveId===data.frameId && data.liveId.length===36){
            const receipt=await finishLobby(lobby,data.liveId).catch(()=>undefined);
            if(receipt)return jsonResponse({result:receipt});
          }
          if(lobby && data.lobbyLease===true){
            const frame=await lobbyAction(lobby,db,data);
            if(frame)return jsonResponse({result:frame});
          }
          const response = await rivals(db, privateIds??roster({...env,RIVALS_ACCESS:"private"}), user.uid, data, env.RIVALS_REWARDS==="true",openRivals,charge,
            {binding,onReceipt:lobby?(self,r)=>shareReceipt(lobby,self,r):undefined,paid:env.RIVAL_FEES_V1==="true",rooms:env.RIVAL_ROOMS,enabled:env.RIVAL_ROOMS_V1==="true",upgrade});
          if(upgrade)return ("socket" in response?response.socket:null)??new Response(null,{status:409});
          if(timing)timing.result="phase" in response.result && response.result.phase==="result";
          if (response.push) ctx?.waitUntil(observeJob("rival_notification", notifyRival(env, serviceDb, response.push)));
          result = response.result;
          if(lobby && data.action==="state" && data.lobbyOpen===true)
            await registerLobby(lobby,lobbyGeneration,response.result).catch(()=>{});
          break;
        }
        case "verifyPlayPurchase":
          result = await handleVerifyPlayPurchase(env, db, getToken, user.uid, data);
          break;
        case "recoverPlayOrder":
          result = await recoverPlayOrder(env, db, getToken, user.uid, data);
          break;
        case "reconcilePlayPurchases":
          result = data.checkLaunch === true
            ? await checkPlayCheckout(env, db, user.uid, data, user)
            : await handleReconcilePlayPurchases(env, db, getToken, user.uid, data, user);
          break;
        case "developerCode":
          await enforceRateLimit(db, user.uid, "developerCode", 15, 60_000);
          result = await developerCode(db, user.uid, data, env.TESTER_COIN_UIDS ?? "");
          break;
        case "giftInbox":
          result = await handleGiftInbox(db, user, data, env.TESTER_COIN_UIDS,env.EMERGENCY_V1==="true");
          break;
        case "redeemCode":
          result = await handleRedeemCode(db, user, data);
          break;
        case "syncCloudWallet":
          if(data.action==="rewardHistory"){
            await enforceRateLimit(db,user.uid,"rewardHistory",6,60000);
            result=await db.runTransaction(tx=>history(tx,user.uid));
            break;
          }
          try {
            result = await handleSyncCloudWallet(db, user.uid, data, env.TESTER_COIN_UIDS, user.emailVerified ? league:undefined);
            // Update only an existing rate document. Never recreate deleted account data.
            ctx?.waitUntil(serviceDb.updateDoc("users/"+user.uid+"/rate_limits/syncCloudWallet",
              {successAt: SERVER_TIMESTAMP}).catch(()=>{}));
          } catch(error) {
            if(!(error instanceof ApiError) || error.status>=500){
              const at=Date.now();
              ctx?.waitUntil(serviceDb.setDoc("admin_sync_health/"+Math.floor(at/3600000)%24,{at}).catch(()=>{}));
            }
            throw error;
          }
          break;
        case "potatoLeague":
          await enforceRateLimit(db,user.uid,route,12,60000);
          result=await leagueBoard(db,user.uid,data,league!);
          break;
        case "readStandings":
          await enforceRateLimit(db, user.uid, route, 12, 60_000);
          result = await readStandings(db, user.uid, data.division);
          break;
        case "startLeaderboardChallenge":
          await enforceRateLimit(db, user.uid, route, 5, 60_000);
          result = await issueSprint(db, user.uid, data, league);
          break;
        case "publishWeeklyLeaderboard":
          await enforceRateLimit(db, user.uid, route, 5, 60_000);
          result = await submitSprint(db, user.uid, data, league ?? (env.WEEKLY_LEAGUE_ENABLED==="draining" ? controls(env):undefined));
          break;
        case "deleteUserAccountData":
          await enforceRateLimit(db, user.uid, route, 5, 60_000, true);
          result = await handleDeleteUserAccountData(db, user.uid, user.authTime, data.receipt);
          ctx?.waitUntil(observeJob("account_cleanup", advanceAccountDeletion(env, serviceDb, getToken, user.uid)));
          break;
        default:
          throw new ApiError("not-found", `Unknown endpoint: ${route}`);
      }

      if (env.LOG_DB_USAGE === "true") {
        const action = route === "rivals" && (data.action === "state" || data.action === "answer")
          ? data.action : "other";
        console.info("db-usage", {route, action, ...db.usage});
      }
      return jsonResponse({ result: route==="syncCloudWallet" && data.rewardProtocol===1
        ? result : playerWalletNotice(result) });
    } catch (err) {
      if (err instanceof ApiError && err.code === "unavailable") {
        return jsonResponse({error:{code:"unavailable", message:"Cloud storage is unavailable. Try again later."}},503);
      }
      if (err instanceof ApiError && err.status < 500) {
        return jsonResponse({ error: { code: err.code, message: err.message } }, err.status);
      }
      return jsonResponse({ error: { code: "internal", message: "Cloud request failed. Please try again." } }, 500);
    }
  },

  async scheduled(controller: ScheduledController, env: Env, ctx: ExecutionContext): Promise<void> {
    const track = (job: Job, work: Promise<unknown>) => ctx.waitUntil(observeJob(job, work));
    const { db, getToken } = createClients(env);
    // Isolate payment workloads on different minutes to leave headroom for
    // transactional retries within the per-invocation subrequest budget.
    if (controller.cron === "* * * * *") {
      const minute = new Date(controller.scheduledTime).getUTCMinutes();
      if(env.PLAYER_LIMITS_V1==="true"&&minute%10===1)
        ctx.waitUntil(db.setDoc(limitsHealth,{at:controller.scheduledTime}).catch(()=>console.warn("Player restrictions heartbeat delayed")));
      if(env.LEAGUE_SCHEDULE_V1==="true"&&minute%10===9){
        const defaults=trialOptions(env,"settle");
        ctx.waitUntil(db.setDoc("admin_health/league",{at:controller.scheduledTime,
          enabled:env.WEEKLY_LEAGUE_ENABLED==="true"&&!!defaults,
          trial:env.POTATO_LEAGUE_ENABLED==="trial",...(defaults??controls(env))
        }).catch(()=>console.warn("League settings heartbeat delayed")));
      }
      if(env.RIVALS_ROSTER_SOURCE&&minute%10===8)
        ctx.waitUntil(prepareRoster(db,env,controller.scheduledTime).catch(()=>console.warn("Check private roster settings")));
      if(env.EMERGENCY_V1==="true"&&minute%10===6){
        ctx.waitUntil(db.setDoc(heartbeat,{at:controller.scheduledTime}).catch(()=>{
          console.warn("Incident control heartbeat delayed");
        }));
      }
      const verify = (uid: string, productId: string, purchaseToken: string) =>
        handleVerifyPlayPurchase(env, db, getToken, uid, { productId, purchaseToken });
      if (minute % 15 === 1) track("voided_purchases", runReconcileVoidedPlayPurchases(env, db, getToken));
      else if (minute % 5 === 0) track("refund_retries", runRefundRetryJobs(env, db, getToken));
      else if (minute % 5 === 2) track("pending_purchases", pollPending(db, verify));
      else if (minute % 5 === 3 && env.PLAY_RTDN_SUBSCRIPTION) {
        const sub = env.PLAY_RTDN_SUBSCRIPTION;
        track("play_notifications", (async () => {
          const token = await getGoogleAccessToken(parseServiceAccount(env.GOOGLE_SERVICE_ACCOUNT_JSON),
            ["https://www.googleapis.com/auth/pubsub"]);
          await pullPlayOrders(db, sub, env.PLAY_PACKAGE_NAME, token, await getToken(), verify);
        })());
      } else if (minute % 5 === 4) {
        track("maintenance", runMaintenanceSlot(env,db,getToken,new Date(controller.scheduledTime)));
      } else track("play_delivery", runPlayDeliveryJobs(db, getToken, env.PLAY_PACKAGE_NAME));
      return;
    }
    // Retain the six-hour fallback for missed Monday settlements.
    const finishing = finishingClosedWeek(env,controller.scheduledTime);
    const leagueRunning = finishing || env.WEEKLY_LEAGUE_ENABLED === "true" || env.WEEKLY_LEAGUE_ENABLED === "draining";
    if (controller.cron === "10 * * * MON" && leagueRunning) {
      track("league_settlement", settlePreviousWeek(db));
    }
    if (controller.cron === "55 23 * * SUN") {
      track("archive", runArchiveWeeklyLeaderboard(db));
    } else if (controller.cron === "0 */6 * * *") {
      track("deletion_backlog", checkDeletionBacklog(db));
      if (leagueRunning) track("league_settlement", settlePreviousWeek(db));
    } else if (controller.cron === "*/10 * * * *") {
      track("payment_fallback", Promise.all([runPlayDeliveryJobs(db, getToken, env.PLAY_PACKAGE_NAME), runRefundRetryJobs(env, db, getToken)]));
    } else if (controller.cron === "5-55/10 * * * *") {
      const groups=finishing ? controls(env) : trialOptions(env,"settle");
      // A closed board still drains previously enrolled groups. Keep idle
      // scans hourly and preserve the independent reward/demotion switches.
      if (leagueRunning && groups) track("league_groups", sweepGroups(db,groups));
      else if(new Date(controller.scheduledTime).getUTCMinutes()===15)
        track("league_groups", sweepGroups(db,controls(env)));
    }
  },
};

export default {
  async fetch(request: Request, env: Env, ctx?: ExecutionContext): Promise<Response> {
    const route = new URL(request.url).pathname.replace(/^\/+|\/+$/g, "");
    if(env.ADMIN_EXTERNAL_ONLY==="true"&&(route==="admin"||route.startsWith("admin/")))return new Response(null,{status:404});
    if(route==="admin/player"||route==="admin/operations"||route==="admin/flags"||route==="admin/legal"||route==="legal/privacy"||route==="legal/terms"||route==="admin/security"||route==="admin"||route==="admin/offer"||route==="admin/config"||route==="companions"){
      return campaigns.manage(request,env,route,()=>createClients(env).db,()=>readRequestData(request,route==="admin/legal"||route==="admin/security"?98304:32768),()=>createClients(env).getToken());
    }
    const timing:RivalTiming|undefined=route==="rivals"?{}:undefined;
    return observeRequest(route, () => handlers.fetch(request, env, route, ctx, timing), timing);
  },

  async scheduled(controller: ScheduledController, env: Env, ctx: ExecutionContext): Promise<void> {
    const start = Date.now();
    try {
      await handlers.scheduled(controller, env, ctx);
    } catch (error) {
      emit("error", { kind: "job", job: "dispatch", outcome: "failed", durationMs: Math.max(0, Date.now() - start) });
      throw error;
    }
  },
};

// The ten-minute league trigger gets its own subrequest budget. Use existing
// delivery slots for isolated deletion and duel jobs, falling through to
// delivery when idle. Dedicated delivery slots remain even under full load.
export async function runMaintenanceSlot(env:Env,db:FirestoreRestClient,getToken:()=>Promise<string>,tick:Date) {
  const minute=tick.getUTCMinutes();
  if(minute%10===4) {
    if(await runAccountDeletionJobs(env,db,getToken)) return;
  } else {
    // An unavailable roster must not starve Play delivery.
    let active=false;
    try {
      const open=env.RIVALS_ACCESS==="public";
      active=await settleDueDuels(db,open?roster({...env,RIVALS_ACCESS:"private"}):await rosterFor(db,env),env.RIVALS_REWARDS==="true",open,env.RIVAL_ROOMS);
    }catch(error){
      await runPlayDeliveryJobs(db,getToken,env.PLAY_PACKAGE_NAME);
      throw error;
    }
    if(minute===9 && tick.getUTCHours()%6===0) {
      await pruneRivals(db);
      return;
    }
    if(active) return;
  }
  await runPlayDeliveryJobs(db,getToken,env.PLAY_PACKAGE_NAME);
}
