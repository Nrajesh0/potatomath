import { createHash, randomInt, randomUUID } from "node:crypto";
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

const ALLOWED_OPERATIONS = new Set([
  "MIXED",
  "ADD",
  "SUB",
  "MUL",
  "DIV",
  "SQUARES",
  "PERCENT",
  "ROOTS_CUBES",
  "MISSING",
  "CHAINS",
]);

interface StoredChallengeQuestion {
  qid: string;
  prompt: string;
  expectedAnswer: number;
  op: string;
  tier: number;
  hint: string;
}

interface SubmittedChallengeAnswer {
  qid?: unknown;
  answer?: unknown;
  answeredAtOffsetMs?: unknown;
}

function hashPurchaseToken(token: string): string {
  return createHash("sha256").update(token).digest("hex");
}

function serverUtcWeekNumber(nowMs: number = Date.now()): number {
  const epochDay = Math.floor(nowMs / 86_400_000);
  return Math.floor((epochDay + 3) / 7);
}

function gcd(a: number, b: number): number {
  let x = Math.abs(a);
  let y = Math.abs(b);
  while (y !== 0) {
    const t = x % y;
    x = y;
    y = t;
  }
  return Math.max(1, x);
}

function generateServerQuestion(
  index: number,
  difficulty: string,
  operationFilter: string,
  tier: number,
  options: {
    tableMin?: number;
    tableMax?: number;
    cubeMin?: number;
    cubeMax?: number;
    squareMin?: number;
    squareMax?: number;
    drillFocus?: string;
  }
): StoredChallengeQuestion {
  const qid = `q_${index}_${randomUUID().slice(0, 6)}`;
  const pickOp = (): string => {
    if (operationFilter !== "MIXED") return operationFilter;
    if (options.drillFocus === "ADD_SUB_ONLY") {
      return randomInt(0, 2) === 0 ? "ADD" : "SUB";
    }
    const pool =
      difficulty === "EASY"
        ? ["ADD", "ADD", "SUB", "SUB", "MUL", "DIV"]
        : ["ADD", "SUB", "MUL", "MUL", "DIV", "SQUARES", "PERCENT", "ROOTS_CUBES", "MISSING", "CHAINS"];
    return pool[randomInt(0, pool.length)];
  };

  const op = pickOp();
  const scale = difficulty === "EASY" ? 1 : difficulty === "MEDIUM" ? 2 : difficulty === "HARD" ? 3 : 5;
  const tierFactor = Math.max(1, tier);

  switch (op) {
    case "ADD": {
      const a = randomInt(4 * scale + tierFactor * 2, 18 * scale + tierFactor * 10);
      const b = randomInt(3 * scale + tierFactor * 2, 16 * scale + tierFactor * 8);
      return { qid, prompt: `${a} + ${b}`, expectedAnswer: a + b, op, tier, hint: `Add cleanly: ${a} + ${b}` };
    }
    case "SUB": {
      if (options.drillFocus === "NEAR_TEN_SUB") {
        const nextTen = randomInt(2, 6) * 10;
        const b = nextTen - randomInt(1, 3);
        const a = b + randomInt(6, 28 + tier * 6);
        return { qid, prompt: `${a} − ${b}`, expectedAnswer: a - b, op, tier, hint: `Round ${b} → ${nextTen}` };
      }
      const b = randomInt(3 * scale + tierFactor, 15 * scale + tierFactor * 8);
      const ans = randomInt(3 * scale, 16 * scale + tierFactor * 6);
      const a = b + ans;
      return { qid, prompt: `${a} − ${b}`, expectedAnswer: ans, op, tier, hint: `Gap from ${b} to ${a}` };
    }
    case "MUL": {
      let a: number;
      let b: number;
      if (options.tableMin !== undefined && options.tableMax !== undefined && options.tableMax >= options.tableMin) {
        a = randomInt(options.tableMin, options.tableMax + 1);
        b = randomInt(2, 10);
      } else {
        a = randomInt(2 + scale, 9 + scale * 4 + tierFactor * 2);
        b = randomInt(2 + Math.floor(scale / 2), 8 + scale * 2 + tierFactor);
      }
      if (randomInt(0, 2) === 1) [a, b] = [b, a];
      return { qid, prompt: `${a} × ${b}`, expectedAnswer: a * b, op, tier, hint: `Split multiplication ${a} × ${b}` };
    }
    case "DIV": {
      const divisor = randomInt(2 + Math.floor(scale / 2), 8 + scale * 2 + tierFactor);
      const quotient = randomInt(2 + scale, 10 + scale * 3 + tierFactor * 2);
      const dividend = divisor * quotient;
      return { qid, prompt: `${dividend} ÷ ${divisor}`, expectedAnswer: quotient, op, tier, hint: `Think reverse ×: ${divisor} × ? = ${dividend}` };
    }
    case "SQUARES": {
      let base: number;
      if (options.drillFocus === "SQUARES_ENDING_5") {
        const fives = [15, 25, 35, 45, 55, 65, 75, 85, 95];
        base = fives[randomInt(0, fives.length)];
      } else if (options.squareMin !== undefined && options.squareMax !== undefined && options.squareMax >= options.squareMin) {
        base = randomInt(options.squareMin, options.squareMax + 1);
      } else {
        const lo = 2 + (scale - 1) * 3 + (tierFactor - 1) * 2;
        const hi = Math.min(51, lo + 12 + scale * 3);
        base = randomInt(lo, hi);
      }
      return { qid, prompt: `${base}²`, expectedAnswer: base * base, op, tier, hint: `${base} × ${base}` };
    }
    case "PERCENT": {
      if (options.drillFocus === "PERCENT_EIGHTHS") {
        const eighths: Array<[number, string]> = [
          [1, "12.5"],
          [3, "37.5"],
          [5, "62.5"],
          [7, "87.5"],
        ];
        const [num, label] = eighths[randomInt(0, eighths.length)];
        const mult = randomInt(3, 18 + tierFactor * 3);
        const base = 8 * mult;
        return { qid, prompt: `${label}% of ${base}`, expectedAnswer: num * mult, op, tier, hint: `${label}% = ${num}/8 of ${base}` };
      }
      const pctPool =
        options.drillFocus === "PERCENT_CORE"
          ? [10, 20, 25, 50]
          : options.drillFocus === "PERCENT_TEN_FIVE"
          ? [5, 15, 30, 35, 45]
          : options.drillFocus === "PERCENT_QUARTERS"
          ? [40, 60, 75, 80]
          : difficulty === "EASY"
          ? [10, 20, 25, 50]
          : [5, 10, 15, 20, 25, 30, 40, 50, 75];
      const pct = pctPool[randomInt(0, pctPool.length)];
      const step = Math.max(2, 100 / gcd(pct, 100));
      const mult = randomInt(2, 12 + scale * 2 + tierFactor * 2);
      const base = step * mult;
      return { qid, prompt: `${pct}% of ${base}`, expectedAnswer: Math.round((pct * base) / 100), op, tier, hint: `10% is ${base / 10}` };
    }
    case "ROOTS_CUBES": {
      if (options.cubeMin !== undefined && options.cubeMax !== undefined && options.cubeMax >= options.cubeMin) {
        const base = randomInt(options.cubeMin, options.cubeMax + 1);
        return { qid, prompt: `${base}³`, expectedAnswer: base * base * base, op, tier, hint: `${base}² × ${base}` };
      }
      const kind = options.drillFocus === "CUBE_ROOT_ONLY" ? 1 : randomInt(0, 3);
      if (kind === 0) {
        const base = randomInt(2 + Math.floor(scale / 2), 7 + scale * 2);
        return { qid, prompt: `${base}³`, expectedAnswer: base * base * base, op, tier, hint: `${base}² × ${base}` };
      } else if (kind === 1) {
        const root = randomInt(3, 12 + scale * 3);
        const cube = root * root * root;
        return { qid, prompt: `³√${cube}`, expectedAnswer: root, op, tier, hint: `Cube root of ${cube}` };
      } else {
        const root = randomInt(4, 15 + scale * 6 + tierFactor * 2);
        return { qid, prompt: `√${root * root}`, expectedAnswer: root, op, tier, hint: `Which square equals ${root * root}?` };
      }
    }
    case "MISSING": {
      const kind =
        options.drillFocus === "MISSING_ADD_SUB"
          ? randomInt(0, 2)
          : options.drillFocus === "MISSING_MUL_DIV"
          ? 2 + randomInt(0, 2)
          : randomInt(0, 4);
      if (kind === 0) {
        const a = randomInt(4 * scale, 22 * scale + tierFactor * 6);
        const x = randomInt(3 * scale, 18 * scale + tierFactor * 5);
        const prompt = randomInt(0, 2) === 0 ? `${a} + ? = ${a + x}` : `? + ${a} = ${a + x}`;
        return { qid, prompt, expectedAnswer: x, op, tier, hint: `Subtract ${a} from ${a + x}` };
      } else if (kind === 1) {
        const b = randomInt(3 * scale, 18 * scale + tierFactor * 5);
        const x = randomInt(3 * scale, 16 * scale + tierFactor * 4);
        const start = b + x;
        if (randomInt(0, 2) === 0) {
          return { qid, prompt: `${start} − ? = ${b}`, expectedAnswer: x, op, tier, hint: `${start} − ${b}` };
        }
        return { qid, prompt: `? − ${b} = ${x}`, expectedAnswer: start, op, tier, hint: `${x} + ${b}` };
      } else if (kind === 2) {
        const f = randomInt(2, 8 + scale * 2 + tierFactor);
        const x = randomInt(2, 10 + scale * 3 + tierFactor);
        const prod = f * x;
        const prompt = randomInt(0, 2) === 0 ? `${f} × ? = ${prod}` : `? × ${f} = ${prod}`;
        return { qid, prompt, expectedAnswer: x, op, tier, hint: `${prod} ÷ ${f}` };
      } else {
        const d = randomInt(2, 8 + scale * 2);
        const q = randomInt(3, 10 + scale * 2 + tierFactor);
        const divd = d * q;
        if (randomInt(0, 2) === 0) {
          return { qid, prompt: `${divd} ÷ ? = ${q}`, expectedAnswer: d, op, tier, hint: `${divd} ÷ ${q}` };
        }
        return { qid, prompt: `? ÷ ${d} = ${q}`, expectedAnswer: divd, op, tier, hint: `${d} × ${q}` };
      }
    }
    case "CHAINS":
    default: {
      const tpl = options.drillFocus === "CHAIN_BRACKETS" ? 2 : randomInt(0, 3);
      const useSub = randomInt(0, 2) === 1;
      if (tpl === 0) {
        const a = randomInt(2 + scale, 7 + scale * 2 + tierFactor);
        const b = randomInt(2, 6 + scale + tierFactor);
        const prod = a * b;
        const c = randomInt(2, Math.max(4, Math.min(35, prod - 1)));
        const ans = useSub ? prod - c : prod + c;
        const sym = useSub ? "−" : "+";
        return { qid, prompt: `${a} × ${b} ${sym} ${c}`, expectedAnswer: ans, op, tier, hint: `Multiply ${a} × ${b} first` };
      } else if (tpl === 1) {
        const d = randomInt(2, 7 + scale * 2);
        const q = randomInt(4, 12 + scale * 2);
        const c = randomInt(1, Math.max(3, q - 1));
        const ans = useSub ? q - c : q + c;
        const sym = useSub ? "−" : "+";
        return { qid, prompt: `${d * q} ÷ ${d} ${sym} ${c}`, expectedAnswer: ans, op, tier, hint: `Divide ${d * q} ÷ ${d} first` };
      } else {
        const hi = randomInt(6 * scale, 14 * scale + tierFactor * 3);
        const lo = randomInt(2, hi - 1);
        const mult = randomInt(2, 6 + scale);
        const realSub = useSub && hi > lo;
        const inner = realSub ? hi - lo : hi + lo;
        const sym = realSub ? "−" : "+";
        return { qid, prompt: `(${hi} ${sym} ${lo}) × ${mult}`, expectedAnswer: inner * mult, op, tier, hint: `Brackets first: ${hi} ${sym} ${lo}` };
      }
    }
  }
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
    const uData = userSnap.data();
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
      serverSparkCoins: Number(uData?.sparkCoins ?? 100),
      serverSparkGems: Number(uData?.sparkGems ?? 0),
      serverPurchasedCoins: Number(uData?.purchasedCoins ?? 0),
      serverPurchasedGems: Number(uData?.purchasedGems ?? 0),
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
      const uData = userSnap.data();
      return {
        alreadyCredited: true,
        coinsAdded: 0,
        gemsAdded: 0,
        totalCoinsForToken: Number(existingData?.coinsAdded ?? coinsAdded),
        totalGemsForToken: Number(existingData?.gemsAdded ?? gemsAdded),
        serverSparkCoins: Number(uData?.sparkCoins ?? 100),
        serverSparkGems: Number(uData?.sparkGems ?? 0),
        serverPurchasedCoins: Number(uData?.purchasedCoins ?? 0),
        serverPurchasedGems: Number(uData?.purchasedGems ?? 0),
      };
    }

    const uData = userSnap.exists ? userSnap.data() : undefined;
    const prevPurchasedCoins = Number(uData?.purchasedCoins ?? 0);
    const prevPurchasedGems = Number(uData?.purchasedGems ?? 0);
    const prevEarnedCoins =
      uData?.earnedCoins !== undefined
        ? Number(uData.earnedCoins)
        : Math.max(0, Number(uData?.sparkCoins ?? 100) - 100 - prevPurchasedCoins);
    const prevSpentCoins = Number(uData?.spentCoins ?? 0);
    const prevEarnedGems =
      uData?.earnedGems !== undefined
        ? Number(uData.earnedGems)
        : Math.max(0, Number(uData?.sparkGems ?? 0) - prevPurchasedGems);
    const prevSpentGems = Number(uData?.spentGems ?? 0);

    const nextPurchasedCoins = prevPurchasedCoins + coinsAdded;
    const nextPurchasedGems = prevPurchasedGems + gemsAdded;
    const newSparkCoins = Math.max(0, 100 + nextPurchasedCoins + prevEarnedCoins - prevSpentCoins);
    const newSparkGems = Math.max(0, nextPurchasedGems + prevEarnedGems - prevSpentGems);

    tx.create(globalTokenRef, {
      userId: uid,
      productId,
      orderId: verifiedOrderId,
      quantity: verifiedQuantity,
      coinsAdded,
      gemsAdded,
      verifiedAt: FieldValue.serverTimestamp(),
    });

    tx.create(userReceiptRef, {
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
      purchasedCoins: nextPurchasedCoins,
      purchasedGems: nextPurchasedGems,
      earnedCoins: prevEarnedCoins,
      spentCoins: prevSpentCoins,
      earnedGems: prevEarnedGems,
      spentGems: prevSpentGems,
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
      serverPurchasedCoins: nextPurchasedCoins,
      serverPurchasedGems: nextPurchasedGems,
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

/**
 * Reconciles client earned/spent wallet ledger counters with authoritative server
 * purchased balances and progression-backed upper bounds inside a transaction.
 */
export const syncCloudWallet = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Google Sign-In required to sync wallet.");
  }

  const uid = request.auth.uid;
  const reqEarnedCoins = Number(request.data?.earnedCoins ?? 0);
  const reqSpentCoins = Number(request.data?.spentCoins ?? 0);
  const reqEarnedGems = Number(request.data?.earnedGems ?? 0);
  const reqSpentGems = Number(request.data?.spentGems ?? 0);

  if (
    !Number.isInteger(reqEarnedCoins) ||
    reqEarnedCoins < 0 ||
    !Number.isInteger(reqSpentCoins) ||
    reqSpentCoins < 0 ||
    !Number.isInteger(reqEarnedGems) ||
    reqEarnedGems < 0 ||
    !Number.isInteger(reqSpentGems) ||
    reqSpentGems < 0
  ) {
    throw new HttpsError("invalid-argument", "Wallet ledger counters must be non-negative integers.");
  }

  const userRef = db.collection("users").doc(uid);

  const reconciled = await db.runTransaction(async (tx) => {
    const userSnap = await tx.get(userRef);
    const questsSnap = await tx.get(
      userRef.collection("quests").where("starsEarned", ">", 0).limit(200)
    );

    const data = userSnap.exists ? userSnap.data() : undefined;
    const purchasedCoins = Math.max(0, Math.floor(Number(data?.purchasedCoins ?? 0)));
    const purchasedGems = Math.max(0, Math.floor(Number(data?.purchasedGems ?? 0)));

    const existingEarnedCoins =
      data?.earnedCoins !== undefined
        ? Math.max(0, Math.floor(Number(data.earnedCoins)))
        : Math.max(0, Math.floor(Number(data?.sparkCoins ?? 100)) - 100 - purchasedCoins);
    const existingSpentCoins = Math.max(0, Math.floor(Number(data?.spentCoins ?? 0)));
    const existingEarnedGems =
      data?.earnedGems !== undefined
        ? Math.max(0, Math.floor(Number(data.earnedGems)))
        : Math.max(0, Math.floor(Number(data?.sparkGems ?? 0)) - purchasedGems);
    const existingSpentGems = Math.max(0, Math.floor(Number(data?.spentGems ?? 0)));

    const totalSolved = Math.max(0, Math.floor(Number(data?.totalSolved ?? 0)));
    const level = Math.max(1, Math.floor(Number(data?.level ?? 1)));
    const bestStreak = Math.max(0, Math.floor(Number(data?.bestStreak ?? 0)));
    const claimedChestCount = Array.isArray(data?.claimedChestIds) ? data.claimedChestIds.length : 0;
    const lessonCount = String(data?.completedLessonIds ?? "")
      .split(",")
      .filter((s) => s.trim().length > 0).length;
    const streakMilestoneCount = String(data?.claimedStreakMilestones ?? "")
      .split(",")
      .filter((s) => s.trim().length > 0).length;
    const questsClearedCount = questsSnap.size;

    const maxPlausibleEarnedCoins = Math.max(
      existingEarnedCoins,
      300 +
        totalSolved * 20 +
        (level - 1) * 150 +
        questsClearedCount * 250 +
        claimedChestCount * 350 +
        lessonCount * 150 +
        Math.max(bestStreak, 1) * 150
    );
    const maxPlausibleEarnedGems = Math.max(
      existingEarnedGems,
      20 +
        (level - 1) * 5 +
        claimedChestCount * 20 +
        (streakMilestoneCount + 1) * 50 +
        bestStreak * 10
    );

    const nextEarnedCoins = Math.min(
      maxPlausibleEarnedCoins,
      Math.max(existingEarnedCoins, reqEarnedCoins)
    );
    const nextEarnedGems = Math.min(
      maxPlausibleEarnedGems,
      Math.max(existingEarnedGems, reqEarnedGems)
    );
    const nextSpentCoins = Math.min(
      100 + purchasedCoins + nextEarnedCoins,
      Math.max(existingSpentCoins, reqSpentCoins)
    );
    const nextSpentGems = Math.min(
      purchasedGems + nextEarnedGems,
      Math.max(existingSpentGems, reqSpentGems)
    );

    const nextSparkCoins = Math.max(0, 100 + purchasedCoins + nextEarnedCoins - nextSpentCoins);
    const nextSparkGems = Math.max(0, purchasedGems + nextEarnedGems - nextSpentGems);

    if (userSnap.exists) {
      tx.update(userRef, {
        sparkCoins: nextSparkCoins,
        sparkGems: nextSparkGems,
        earnedCoins: nextEarnedCoins,
        spentCoins: nextSpentCoins,
        earnedGems: nextEarnedGems,
        spentGems: nextSpentGems,
        updatedAt: FieldValue.serverTimestamp(),
      });
    } else {
      tx.set(userRef, {
        userId: uid,
        displayName: "Speedster",
        xp: 0,
        level: 1,
        sparkCoins: nextSparkCoins,
        sparkGems: nextSparkGems,
        purchasedCoins,
        purchasedGems,
        earnedCoins: nextEarnedCoins,
        spentCoins: nextSpentCoins,
        earnedGems: nextEarnedGems,
        spentGems: nextSpentGems,
        currentStreak: 0,
        bestStreak: 0,
        totalSolved: 0,
        totalCorrect: 0,
        bestQpm: 0,
        bestScore: 0,
        syncVersion: 1,
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      });
    }

    return {
      sparkCoins: nextSparkCoins,
      sparkGems: nextSparkGems,
      purchasedCoins,
      purchasedGems,
      earnedCoins: nextEarnedCoins,
      spentCoins: nextSpentCoins,
      earnedGems: nextEarnedGems,
      spentGems: nextSpentGems,
    };
  });

  return reconciled;
});

/**
 * Issues a server-generated mental-arithmetic challenge set with hidden answers
 * stored privately under /users/{uid}/leaderboard_challenges/{challengeId}.
 */
export const startLeaderboardChallenge = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Google Sign-In required to start ranked run.");
  }

  const uid = request.auth.uid;
  const mode = String(request.data?.mode ?? "").trim();
  const difficulty = String(request.data?.difficulty ?? "").trim();
  const durationSeconds = Number(request.data?.durationSeconds ?? 120);
  const operationFilter = String(request.data?.operationFilter ?? "MIXED").trim();
  const requestedWeekKey = String(request.data?.weekKey ?? "").trim();

  if (
    !ALLOWED_GAME_MODES.has(mode) ||
    !(difficulty in DIFFICULTY_BASE_XP) ||
    !ALLOWED_OPERATIONS.has(operationFilter) ||
    !Number.isInteger(durationSeconds) ||
    durationSeconds < 0 ||
    durationSeconds > 600
  ) {
    throw new HttpsError("invalid-argument", "Invalid challenge parameters.");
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
    tableMin: toOptionalInt(request.data?.tableMin),
    tableMax: toOptionalInt(request.data?.tableMax),
    cubeMin: toOptionalInt(request.data?.cubeMin),
    cubeMax: toOptionalInt(request.data?.cubeMax),
    squareMin: toOptionalInt(request.data?.squareMin),
    squareMax: toOptionalInt(request.data?.squareMax),
    drillFocus: request.data?.drillFocus ? String(request.data.drillFocus).trim() : undefined,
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
  const challengeId = `lc_${randomUUID().replace(/-/g, "")}`;

  const challengeRef = db
    .collection("users")
    .doc(uid)
    .collection("leaderboard_challenges")
    .doc(challengeId);

  await challengeRef.create({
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
    createdAt: FieldValue.serverTimestamp(),
  });

  return {
    challengeId,
    weekKey: resolvedWeekKey,
    issuedAtMs,
    expiresAtMs,
    // Strictly omit expectedAnswer so clients must solve each prompt themselves
    questions: questions.map(({ qid, prompt, op, tier, hint }) => ({
      qid,
      prompt,
      op,
      tier,
      hint,
    })),
  };
});

/**
 * Grades a server-issued challenge using hidden expected answers and server wall-clock
 * elapsed bounds, records a write-once leaderboard_sessions document, and updates
 * the caller's weekly_leaderboard ranking. Rejects unverified client session totals.
 */
export const publishWeeklyLeaderboard = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Google Sign-In required to publish leaderboard score.");
  }

  if (request.data?.sessions !== undefined) {
    throw new HttpsError(
      "invalid-argument",
      "Raw client session summaries are not accepted; submit a server-issued challengeId."
    );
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

  const rawChallengeId = request.data?.challengeId ? String(request.data.challengeId).trim() : "";
  const hasChallengeSubmission = rawChallengeId.length > 0;
  if (hasChallengeSubmission && !/^[a-zA-Z0-9_-]{8,64}$/.test(rawChallengeId)) {
    throw new HttpsError("invalid-argument", "Invalid challengeId format.");
  }

  const userRef = db.collection("users").doc(uid);
  const leaderboardSessionsRef = userRef.collection("leaderboard_sessions");
  const entryId = `${rawWeekKey}_${uid}`;
  const lbRef = db.collection("weekly_leaderboard").doc(entryId);

  if (hasChallengeSubmission) {
    const rawAnswers = Array.isArray(request.data?.answers)
      ? (request.data.answers as SubmittedChallengeAnswer[]).slice(0, 300)
      : [];
    if (rawAnswers.length < 1) {
      throw new HttpsError("invalid-argument", "Submitted challenge must include answered questions.");
    }

    const challengeRef = userRef.collection("leaderboard_challenges").doc(rawChallengeId);
    const sessionDocRef = leaderboardSessionsRef.doc(`ls_${rawChallengeId}`);

    const txResult = await db.runTransaction(async (tx) => {
      const challengeSnap = await tx.get(challengeRef);
      const sessionSnap = await tx.get(sessionDocRef);
      const userSnap = await tx.get(userRef);
      const weekSessionsSnap = await tx.get(
        leaderboardSessionsRef.where("weekKey", "==", rawWeekKey).limit(300)
      );
      const existingLb = await tx.get(lbRef);

      if (!challengeSnap.exists) {
        throw new HttpsError("not-found", "Leaderboard challenge was not issued by the server.");
      }

      const challengeData = challengeSnap.data()!;
      if (challengeData.userId !== uid || challengeData.weekKey !== rawWeekKey) {
        throw new HttpsError("permission-denied", "Challenge does not match active player or week.");
      }
      if (challengeData.consumed === true || sessionSnap.exists) {
        throw new HttpsError("already-exists", "This challenge session has already been recorded.");
      }

      const issuedAtMs = Number(challengeData.issuedAtMs ?? 0);
      const expiresAtMs = Number(challengeData.expiresAtMs ?? 0);
      const serverNowMs = Date.now();
      const actualElapsedMs = serverNowMs - issuedAtMs;

      if (actualElapsedMs < 5000) {
        throw new HttpsError(
          "failed-precondition",
          "Challenge submitted too quickly to represent real gameplay."
        );
      }
      if (serverNowMs > expiresAtMs) {
        throw new HttpsError("deadline-exceeded", "Challenge submission window has expired.");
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
        throw new HttpsError("invalid-argument", "No valid timed answers were found in submission.");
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
        throw new HttpsError(
          "failed-precondition",
          "Answer rate exceeds human speed threshold."
        );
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
        equippedMascotId === "mascot_freya" ||
        equippedMascotId === "mascot_cinderella" ||
        equippedMascotId === "mascot_aurelia" ||
        equippedMascotId === "mascot_wukong"
      ) {
        xpRaw = Math.round(xpRaw * 1.25);
      }

      const verifiedXp = Math.max(0, Math.min(2500, xpRaw));
      const cleanQpm = Number(computedQpm.toFixed(2));

      let serverWeeklyXp = verifiedXp;
      let serverBestQpm = cleanQpm;
      weekSessionsSnap.docs.forEach((doc) => {
        const d = doc.data();
        serverWeeklyXp += Math.max(0, Number(d.xpEarned ?? 0));
        serverBestQpm = Math.max(serverBestQpm, Math.min(180, Number(d.qpm ?? 0)));
      });
      serverWeeklyXp = Math.min(2_000_000, Math.floor(serverWeeklyXp));
      serverBestQpm = Number(Math.min(180, serverBestQpm).toFixed(2));

      const displayName = (String(userData?.displayName ?? "Speedster").trim() || "Speedster").slice(0, 30);
      const equippedHatId = String(userData?.equippedHatId ?? "hat_none").slice(0, 64) || "hat_none";
      const equippedColorId = String(userData?.equippedColorId ?? "color_default").slice(0, 64) || "color_default";
      const prestigeStars = Math.max(0, Math.min(5000, Math.floor(Number(userData?.prestigeStars ?? 0))));
      const botElo = Math.max(600, Math.min(5000, Math.floor(Number(userData?.botElo ?? 1000))));

      tx.update(challengeRef, {
        consumed: true,
        consumedAt: FieldValue.serverTimestamp(),
        correctCount,
        wrongCount,
        verifiedXp,
        qpm: cleanQpm,
      });

      // Strict write-once creation prevents session XP overwriting
      tx.create(sessionDocRef, {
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
        recordedAt: FieldValue.serverTimestamp(),
      });

      if (existingLb.exists) {
        tx.update(lbRef, {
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
        tx.create(lbRef, {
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
        sessionXpEarned: verifiedXp,
      };
    });

    return txResult;
  }

  // Refresh-only path: recalculates solely from existing server-verified sessions
  const weekSessionsSnap = await leaderboardSessionsRef
    .where("weekKey", "==", rawWeekKey)
    .limit(300)
    .get();

  let serverWeeklyXp = 0;
  let serverBestQpm = 0;
  weekSessionsSnap.docs.forEach((doc) => {
    const data = doc.data();
    serverWeeklyXp += Math.max(0, Number(data.xpEarned ?? 0));
    serverBestQpm = Math.max(serverBestQpm, Math.min(180, Number(data.qpm ?? 0)));
  });
  serverWeeklyXp = Math.min(2_000_000, Math.floor(serverWeeklyXp));
  serverBestQpm = Number(Math.min(180, serverBestQpm).toFixed(2));

  const userSnap = await userRef.get();
  const userData = userSnap.exists ? userSnap.data() : undefined;

  const displayNameRaw = String(userData?.displayName ?? request.data?.displayName ?? "Speedster").trim();
  const displayName = (displayNameRaw || "Speedster").slice(0, 30);
  const equippedMascotId = String(userData?.equippedMascotId ?? request.data?.equippedMascotId ?? "mascot_pip").slice(0, 64) || "mascot_pip";
  const equippedHatId = String(userData?.equippedHatId ?? request.data?.equippedHatId ?? "hat_none").slice(0, 64) || "hat_none";
  const equippedColorId = String(userData?.equippedColorId ?? request.data?.equippedColorId ?? "color_default").slice(0, 64) || "color_default";
  const prestigeStars = Math.max(0, Math.min(5000, Math.floor(Number(userData?.prestigeStars ?? request.data?.prestigeStars ?? 0))));
  const botElo = Math.max(600, Math.min(5000, Math.floor(Number(userData?.botElo ?? request.data?.botElo ?? 1000))));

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
    await lbRef.create({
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
 * leaderboard_sessions, leaderboard_challenges, all weekly_leaderboard rows),
 * scrubs play_purchase_tokens user linkage, and deletes the Firebase Auth account.
 */
export const deleteUserAccountData = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Sign in required.");
  }

  const uid = request.auth.uid;
  const userRef = db.collection("users").doc(uid);

  await db.recursiveDelete(userRef);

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
