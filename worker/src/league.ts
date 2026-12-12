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
    // Only one current challenge per account. Abandoned runs cannot accumulate.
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
        displayName: String(profile.displayName || "Speedster").trim().slice(0, 30),
        equippedMascotId: String(profile.equippedMascotId || "mascot_pip"),
        equippedHatId: String(profile.equippedHatId || "hat_none"),
        equippedColorId: String(profile.equippedColorId || "color_default"),
        prestigeStars: Number(profile.prestigeStars ?? 0), botElo: Number(profile.botElo ?? 1000),
        createdAt: typeof old?.createdAt === "number" ? new Date(old.createdAt) : SERVER_TIMESTAMP, updatedAt: SERVER_TIMESTAMP,
      });
    }
    return result;
  });
}

// Settle after the last Sunday sprint can arrive. Each division and its marker commit together.
export async function settlePreviousWeek(db: FirestoreRestClient, now = Date.now()) {
  const week = serverUtcWeekNumber(now);
  if (now - (week * WEEK_MS - 3 * 86400000) < 120_000) return;
  const weekKey = "w_" + (week - 1);
  for (const division of DIVISIONS) {
    const marker = `league_settlements/${weekKey}_${division}`;
    if ((await db.getDoc(marker)).exists) continue;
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
        const earnedCoins = Number(profile.earnedCoins ?? 0) + coins;
        const earnedGems = Number(profile.earnedGems ?? 0) + gems;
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
}
