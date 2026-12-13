import { settleHolds } from "./walletHolds";
import { generateServerQuestion, serverUtcWeekNumber, type StoredChallengeQuestion } from "./catalog";
import { type DocData, type FirestoreRestClient, SERVER_TIMESTAMP } from "./firestoreRest";
import { ApiError } from "./googleAuth";

const DIVISIONS = ["Bronze", "Silver", "Gold"];
const PRIZES = [{ coins: 300, gems: 15 }, { coins: 200, gems: 10 }, { coins: 100, gems: 5 }];
const WEEK_MS = 7 * 86400000;

export function divisionFor(qpm: number): string {
  return DIVISIONS[qpm >= 40 ? 2 : qpm >= 20 ? 1 : 0];
}

export async function issueSprint(db: FirestoreRestClient, uid: string, data: DocData) {
  if (data.leagueVersion !== 1 || data.mode !== "SPEED_DRILL" || data.difficulty !== "MEDIUM" ||
      data.operationFilter !== "MIXED" || data.durationSeconds !== 60) {
    throw new ApiError("invalid-argument", "Choose a one-minute ranked sprint.");
  }
  const challengeId = "lc_" + crypto.randomUUID().replace(/-/g, "");
  const questions = Array.from({ length: 180 }, (_, i) =>
    generateServerQuestion(i + 1, "MEDIUM", "MIXED", Math.min(4, 1 + Math.floor(i / 18)), {}));
  const issuedAtMs = Date.now();
  const weekKey = "w_" + serverUtcWeekNumber(issuedAtMs);
  const userPath = `users/${uid}`;
  await db.runTransaction(async tx => {
    const user = await tx.get(userPath);
    if (!user.exists || user.data()?.deletingAccount === true) {
      throw new ApiError("failed-precondition", "Sync your account before competing.");
    }
    // Protect the current phone through the entire submission window.
    const active = (await tx.get(`${userPath}/leaderboard_challenges/active`)).data();
    if (active && !active.result && issuedAtMs - Number(active.issuedAtMs) <= 90_000) {
      throw new ApiError("failed-precondition", "A ranked run is already active. Finish it or wait up to 90 seconds.");
    }
    tx.set(`${userPath}/leaderboard_challenges/active`, {
      userId: uid, challengeId, weekKey, issuedAtMs,
      questions: questions.map(({ qid, expectedAnswer }) => ({ qid, expectedAnswer })),
    });
  });
  return { challengeId, weekKey, questions: questions.map(({ qid, prompt, op, tier }) => ({ qid, prompt, op, tier })) };
}

export function gradeSprint(questions: Pick<StoredChallengeQuestion, "qid" | "expectedAnswer">[], answers: unknown) {
  if (!Array.isArray(answers) || answers.length < 1 || answers.length > Math.min(180, questions.length)) {
    throw new ApiError("invalid-argument", "Invalid answer count.");
  }
  let correct = 0, combo = 0, best = 0, lastMs = 0;
  for (const [index, answer] of answers.entries()) {
    const expected = questions[index];
    if (answer?.qid !== expected.qid || !Number.isSafeInteger(answer.answer) ||
        !Number.isSafeInteger(answer.answeredAtOffsetMs) || answer.answeredAtOffsetMs < lastMs + 150 ||
        answer.answeredAtOffsetMs > 60_000) {
      throw new ApiError("invalid-argument", "Invalid answer order or timing.");
    }
    lastMs = answer.answeredAtOffsetMs;
    if (answer.answer === expected.expectedAnswer) {
      correct++;
      best = Math.max(best, ++combo);
    } else combo = 0;
  }
  const bonus = answers.length >= 8 && correct * 10 >= answers.length * 9 ? 25 : 0;
  return { qpm: correct, xp: correct * 7 + best * 2 + bonus };
}

export async function submitSprint(db: FirestoreRestClient, uid: string, data: DocData) {
  const userPath = `users/${uid}`;
  const challengePath = `${userPath}/leaderboard_challenges/active`;
  const weekKey = String(data.weekKey);
  if (!/^w_[0-9]{1,8}$/.test(weekKey) || typeof data.challengeId !== "string" || !data.challengeId) {
    throw new ApiError("invalid-argument", "Invalid ranked sprint.");
  }
  const row = `weekly_leaderboard/${weekKey}_${uid}`;
  return db.runTransaction(async tx => {
    const [challenge, user, existing] = await tx.getAll(challengePath, userPath, row);
    const c = challenge.data(), profile = user.data(), old = existing.data();
    if (!profile || profile.deletingAccount === true || !c || c.userId !== uid ||
        c.weekKey !== weekKey || c.challengeId !== data.challengeId) {
      throw new ApiError("failed-precondition", "This ranked run is no longer active.");
    }
    if (c.result) return c.result;
    const elapsed = Date.now() - Number(c.issuedAtMs);
    if (!Number.isFinite(elapsed) || elapsed < 60_000 || elapsed > 90_000) {
      throw new ApiError("failed-precondition", "This ranked run is outside its submission window.");
    }
    const score = gradeSprint(c.questions as StoredChallengeQuestion[], data.answers);
    const bestQpm = Math.max(Number(old?.bestQpm ?? 0), score.qpm);
    const weeklyXp = Math.min(2_000_000, Number(old?.weeklyXp ?? 0) + score.xp);
    const division = divisionFor(bestQpm);
    const result = { weekKey, division, weeklyXp, bestQpm, sessionXpEarned: score.xp };
    tx.set(challengePath, { userId: uid, challengeId: data.challengeId, weekKey, result });
    if (score.xp > 0) {
      tx.set(row, {
        userId: uid, weekKey, division, weeklyXp, bestQpm,
        // The alias is generated once per player per week, never supplied by a client.
        runnerCode: old?.runnerCode ?? crypto.randomUUID().slice(0, 8),
        createdAt: typeof old?.createdAt === "number" ? new Date(old.createdAt) : SERVER_TIMESTAMP, updatedAt: SERVER_TIMESTAMP,
      });
    }
    return result;
  });
}

// Settle after the last Sunday sprint can arrive. Each division and its marker commit together.
export async function settlePreviousWeek(db: FirestoreRestClient, now = Date.now()): Promise<boolean> {
  const week = serverUtcWeekNumber(now);
  if (now - (week * WEEK_MS - 3 * 86400000) < 120_000) return false;
  const weekKey = "w_" + (week - 1);
  let ranSettlement = false;
  for (const division of DIVISIONS) {
    const marker = `league_settlements/${weekKey}_${division}`;
    if ((await db.getDoc(marker)).exists) continue;
    ranSettlement = true;
    await db.runTransaction(async tx => {
      if ((await tx.get(marker)).exists) return;
      const rows = await tx.query("weekly_leaderboard", [
        { field: "weekKey", op: "EQUAL", value: weekKey },
        { field: "division", op: "EQUAL", value: division },
      ], 3, ["weeklyXp", "bestQpm"]);
      const users = await tx.getAll(...rows.map(r => `users/${r.data()!.userId}`));
      users.forEach((user, i) => {
        const profile = user.data();
        if (!profile || profile.deletingAccount === true || Number(rows[i].data()?.weeklyXp) <= 0) return;
        const { coins, gems } = PRIZES[i];
        const baseEarnedCoins = profile.earnedCoins !== undefined
          ? Number(profile.earnedCoins)
          : Math.max(0, Number(profile.sparkCoins ?? 100) - 100 - Number(profile.purchasedCoins ?? 0));
        const baseEarnedGems = profile.earnedGems !== undefined
          ? Number(profile.earnedGems)
          : Math.max(0, Number(profile.sparkGems ?? 0) - Number(profile.purchasedGems ?? 0));
        const earnedCoins = baseEarnedCoins + coins;
        const earnedGems = baseEarnedGems + gems;
        const eventId = "league_" + weekKey;
        const rawCoins = 100 + earnedCoins + Number(profile.purchasedCoins ?? 0) - Number(profile.spentCoins ?? 0);
        const rawGems = earnedGems + Number(profile.purchasedGems ?? 0) - Number(profile.spentGems ?? 0);
        tx.update(user.path, {
          ...settleHolds(profile, rawCoins, rawGems),
          earnedCoins, earnedGems,
          sparkCoins: Math.max(0, rawCoins),
          sparkGems: Math.max(0, rawGems),
          updatedAt: SERVER_TIMESTAMP,
        });
        tx.create(`${user.path}/currency_events/${eventId}`, {
          userId: user.id, eventId, direction: "EARN", sourceType: "LEAGUE_PRIZE", sourceId: weekKey,
          division, rank: i + 1, coinsDelta: coins, gemsDelta: gems, syncStatus: "ACCEPTED",
          epochDay: Math.floor(now / 86400000), createdAtMillis: now, recordedAt: SERVER_TIMESTAMP,
        });
      });
      tx.create(marker, { settledAt: SERVER_TIMESTAMP, weekKey, division });
    });
  }
  return ranSettlement;
}

// Only share the ranked portion, never a caller's own row or prize receipt.
// Each Worker isolate has at most four current board slices per database.
function publicScore(row: DocData) {
  const code = String(row.runnerCode ?? "");
  return {
    alias: /^[a-f0-9]{8}$/.test(code) ? "Runner " + code.toUpperCase() : "Runner",
    division: DIVISIONS.includes(String(row.division)) ? String(row.division) : "Bronze",
    weeklyXp: Number(row.weeklyXp), bestQpm: Number(row.bestQpm),
  };
}

type BoardRow = { owner: string; score: ReturnType<typeof publicScore> };
const boardCache = new Map<string, { until: number; rows: Promise<BoardRow[]> }>();

export async function readStandings(db: FirestoreRestClient, uid: string, division: unknown, now = Date.now()) {
  if (division !== "All" && (typeof division !== "string" || !DIVISIONS.includes(division))) {
    throw new ApiError("invalid-argument", "Choose a league division.");
  }
  const week = serverUtcWeekNumber(now);
  const weekKey = "w_" + week;
  const key = db.docResourceName("weekly_leaderboard") + "/" + weekKey + "/" + division;
  for (const [id, entry] of boardCache) if (entry.until <= now) boardCache.delete(id);
  let shared = boardCache.get(key);
  if (!shared) {
    const filters = [{field: "weekKey", op: "EQUAL" as const, value: weekKey}];
    if (division !== "All") filters.push({field: "division", op: "EQUAL", value: division});
    const rows = db.queryCollection("weekly_leaderboard", filters, 50, undefined, ["weeklyXp", "bestQpm"])
      .then(docs => docs.map(doc => ({ owner: String(doc.data()!.userId), score: publicScore(doc.data()!) })));
    shared = {until: now + 60_000, rows};
    boardCache.set(key, shared);
    rows.catch(() => { if (boardCache.get(key)?.rows === rows) boardCache.delete(key); });
  }
  const [rows, [own, prize]] = await Promise.all([shared.rows, db.batchGet([
    "weekly_leaderboard/" + weekKey + "_" + uid, "users/" + uid + "/currency_events/league_w_" + (week - 1),
  ])]);
  const receipt = prize.data();
  return {
    weekKey, refreshAfterMillis: Math.max(1000, Math.min(shared.until - now, (week + 1) * WEEK_MS - 259200000 - now)),
    entries: rows.map(({owner, score}) => ({ ...score, isMe: owner === uid })),
    own: own.exists ? publicScore(own.data()!) : null,
    prize: receipt?.sourceType === "LEAGUE_PRIZE" ? {
      division: receipt.division, rank: receipt.rank, coins: receipt.coinsDelta, gems: receipt.gemsDelta,
    } : null,
  };
}
