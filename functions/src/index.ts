import { createHash, randomInt, randomUUID } from "node:crypto";
import { onCall, HttpsError } from "firebase-functions/v2/https";
import { setGlobalOptions } from "firebase-functions/v2/options";
import { onSchedule } from "firebase-functions/v2/scheduler";
import { initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import {
  getFirestore,
  FieldValue,
  DocumentReference,
  DocumentSnapshot,
  Transaction,
} from "firebase-admin/firestore";
import { google } from "googleapis";

initializeApp();
setGlobalOptions({
  maxInstances: 10,
  memory: "256MiB",
});

const DATABASE_ID = "ai-studio-android-potatoma-3c20f765-b19e-425b-9dc3-94909886f158";
const PACKAGE_NAME = "com.byrj.potato";
const MAX_VERIFIED_QUANTITY = 10;
const RECENT_AUTH_MAX_AGE_SECONDS = 300;

const db = getFirestore(DATABASE_ID);

const PACK_REWARDS: Record<string, { coins: number; gems: number }> = {
  pack_gems_starter: { coins: 0, gems: 80 },
  pack_gems_scholar: { coins: 0, gems: 220 },
  pack_gems_sovereign: { coins: 0, gems: 550 },
  pack_coins_treasury: { coins: 5000, gems: 0 },
};

const MASCOT_COSTS: Record<string, number> = {
  mascot_pip: 0,
  mascot_mochi: 500,
  mascot_kibo: 1200,
  mascot_astro: 2200,
  mascot_bloop: 3500,
  mascot_frost_queen: 6000,
  mascot_cinderella: 5500,
  mascot_aurelia: 5500,
  mascot_wukong: 5500,
};

const REWARD_COSTS: Record<string, { coins: number; gems: number }> = {
  // Hats
  hat_none: { coins: 0, gems: 0 },
  hat_headphones: { coins: 150, gems: 0 },
  hat_beanie: { coins: 280, gems: 0 },
  hat_visor: { coins: 450, gems: 0 },
  hat_halo: { coins: 720, gems: 0 },
  hat_crown: { coins: 1200, gems: 0 },
  hat_mochi_bow: { coins: 380, gems: 0 },
  hat_kibo_wizard: { coins: 650, gems: 0 },
  hat_astro_supernova: { coins: 750, gems: 0 },
  hat_bloop_tiara: { coins: 950, gems: 0 },
  hat_frost_tiara: { coins: 1800, gems: 0 },
  hat_frost_veil_crown: { coins: 950, gems: 0 },
  hat_glass_tiara: { coins: 1400, gems: 0 },
  hat_bibbidi_fascinator: { coins: 850, gems: 0 },
  hat_sun_diadem: { coins: 1400, gems: 0 },
  hat_floral_braid_crown: { coins: 650, gems: 0 },
  hat_pascal_pal: { coins: 980, gems: 0 },
  hat_phoenix_crown: { coins: 1400, gems: 0 },
  hat_sage_headband: { coins: 850, gems: 0 },
  // FX
  fx_none: { coins: 0, gems: 0 },
  fx_sparkles: { coins: 280, gems: 0 },
  fx_bubbles: { coins: 480, gems: 0 },
  fx_orbit: { coins: 780, gems: 0 },
  fx_lightning: { coins: 1150, gems: 0 },
  fx_aurora: { coins: 1850, gems: 0 },
  fx_borealis_flurry: { coins: 900, gems: 0 },
  fx_glacier_prisms: { coins: 1250, gems: 0 },
  fx_lantern_flotilla: { coins: 850, gems: 0 },
  fx_sundrop_petals: { coins: 1180, gems: 0 },
  fx_fairy_godmother: { coins: 800, gems: 0 },
  fx_midnight_chime: { coins: 1150, gems: 0 },
  fx_jindouyun_cloud: { coins: 850, gems: 0 },
  fx_ruyi_orbit: { coins: 1180, gems: 0 },
  // Full-app themes
  theme_default: { coins: 0, gems: 0 },
  fx_frost_blizzard: { coins: 0, gems: 0 },
  fx_glacier_palace: { coins: 0, gems: 120 },
  theme_midnight_ball: { coins: 0, gems: 120 },
  theme_glass_slipper: { coins: 0, gems: 180 },
  fx_sky_lanterns: { coins: 0, gems: 120 },
  fx_sundrop_bloom: { coins: 0, gems: 180 },
  theme_wukong_heaven: { coins: 0, gems: 120 },
  theme_wukong_huaguoshan: { coins: 0, gems: 180 },
  // Coats
  color_default: { coins: 0, gems: 0 },
  color_pip_sky: { coins: 150, gems: 0 },
  color_pip_peach: { coins: 250, gems: 0 },
  color_pip_lilac: { coins: 380, gems: 0 },
  color_pip_gold: { coins: 550, gems: 0 },
  color_mochi_matcha: { coins: 150, gems: 0 },
  color_mochi_berry: { coins: 250, gems: 0 },
  color_mochi_lavender: { coins: 380, gems: 0 },
  color_mochi_caramel: { coins: 550, gems: 0 },
  color_kibo_amber: { coins: 150, gems: 0 },
  color_kibo_frost: { coins: 250, gems: 0 },
  color_kibo_plum: { coins: 380, gems: 0 },
  color_kibo_obsidian: { coins: 550, gems: 0 },
  color_lumi_mint: { coins: 150, gems: 0 },
  color_lumi_peach: { coins: 250, gems: 0 },
  color_lumi_galaxy: { coins: 380, gems: 0 },
  color_lumi_gold: { coins: 550, gems: 0 },
  color_byte_lime: { coins: 150, gems: 0 },
  color_byte_plasma: { coins: 250, gems: 0 },
  color_byte_solar: { coins: 380, gems: 0 },
  color_byte_stealth: { coins: 550, gems: 0 },
  color_aurora_emerald: { coins: 3500, gems: 0 },
  color_midnight_glacier: { coins: 0, gems: 80 },
  color_frost_rose_crystal: { coins: 0, gems: 150 },
  color_sundrop_silk: { coins: 3800, gems: 0 },
  color_twilight_lagoon: { coins: 0, gems: 80 },
  color_aurelia_celestial_gold: { coins: 0, gems: 150 },
  color_pink_blossom_gown: { coins: 3800, gems: 0 },
  color_midnight_waltz: { coins: 0, gems: 80 },
  color_ella_diamond_gala: { coins: 0, gems: 150 },
  color_jade_pilgrim: { coins: 4200, gems: 0 },
  color_sage_armor: { coins: 0, gems: 80 },
  color_wukong_celestial_ember: { coins: 0, gems: 150 },
  // Titles
  title_spark: { coins: 0, gems: 0 },
  title_flash: { coins: 220, gems: 0 },
  title_squares: { coins: 480, gems: 0 },
  title_bot_slayer: { coins: 850, gems: 0 },
  title_grandmaster: { coins: 1600, gems: 0 },
  title_frost_sovereign: { coins: 900, gems: 0 },
  title_sundrop_luminary: { coins: 900, gems: 0 },
  title_midnight_royalty: { coins: 900, gems: 0 },
  title_great_sage: { coins: 900, gems: 0 },
};

const BOT_REWARD_COINS: Record<string, number> = {
  bot_beeper: 35,
  bot_zappy: 50,
  bot_prism: 75,
  bot_nova: 100,
  bot_cipher: 130,
  bot_quantum: 165,
};

const CHAPTER_CHESTS: Record<string, { coins: number; gems: number }> = {
  chest_c1: { coins: 150, gems: 10 },
  chest_c2: { coins: 200, gems: 10 },
  chest_c3: { coins: 240, gems: 10 },
  chest_c4: { coins: 280, gems: 10 },
  chest_c5: { coins: 320, gems: 10 },
  chest_c6: { coins: 360, gems: 10 },
  chest_c7: { coins: 400, gems: 10 },
  chest_c8: { coins: 440, gems: 10 },
  chest_c9: { coins: 480, gems: 10 },
  chest_c10: { coins: 520, gems: 10 },
  chest_c11: { coins: 560, gems: 10 },
  chest_c12: { coins: 600, gems: 10 },
  chest_c13: { coins: 650, gems: 10 },
  chest_c14: { coins: 700, gems: 10 },
  chest_c15: { coins: 750, gems: 10 },
  chest_c16: { coins: 800, gems: 10 },
  chest_c17: { coins: 850, gems: 10 },
  chest_c18: { coins: 900, gems: 10 },
  chest_c19: { coins: 950, gems: 10 },
  chest_c20: { coins: 1200, gems: 15 },
};

const EXAM_LESSON_COINS: Record<string, number> = {
  trick_scale25: 60,
  trick_pct_split: 60,
  trick_complement: 60,
  trick_squares50: 65,
  trick_cuberoot: 70,
  trick_diff_sq: 90,
  trick_divisibility: 90,
  trick_base100: 95,
  trick_frac_pct: 95,
  trick_cyclicity: 95,
  trick_successive: 100,
  trick_alligation: 100,
  trick_crisscross: 135,
  trick_markup_ratio: 135,
  trick_mod_power: 140,
  trick_lcm_work: 145,
};

const STREAK_DAY_REWARDS: Record<number, { coins: number; gems: number }> = {
  1: { coins: 25, gems: 0 },
  2: { coins: 40, gems: 0 },
  3: { coins: 0, gems: 5 },
  4: { coins: 60, gems: 0 },
  5: { coins: 80, gems: 0 },
  6: { coins: 100, gems: 0 },
  7: { coins: 150, gems: 15 },
};

const STREAK_MILESTONES: Record<number, number> = {
  14: 20,
  30: 45,
  60: 75,
  100: 120,
};

const DAILY_MILESTONE_CHESTS: Record<number, number> = {
  1: 30,
  2: 50,
  3: 100,
};

const DAILY_MEDAL_BONUSES: Record<string, number> = {
  BRONZE: 25,
  SILVER: 50,
  GOLD: 85,
  DIAMOND: 125,
};

const MISSION_REWARDS: Record<string, number> = {
  "1_solve": 40,
  "2_accuracy": 50,
  "3_game": 55,
  "1_solve_w": 180,
  "2_games": 210,
  "3_quests": 240,
};

const DIFFICULTY_SCORE_MULT: Record<string, number> = {
  EASY: 1.0,
  MEDIUM: 1.5,
  HARD: 2.2,
  EXPERT: 3.0,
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

const STREAK_FREEZE_COST = 650;
const PRESTIGE_STAR_COST = 2000;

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

interface IncomingCurrencyEvent {
  eventId: string;
  direction: "EARN" | "SPEND";
  sourceType: string;
  sourceId: string;
  claimKey: string | null;
  coinsDelta: number;
  gemsDelta: number;
  epochDay: number;
  createdAtMillis: number;
  metadata: Record<string, unknown>;
}

function hashPurchaseToken(token: string): string {
  return createHash("sha256").update(token).digest("hex");
}

function safeFirestoreDocId(raw: string): string {
  const cleaned = raw.replace(/[^a-zA-Z0-9_:\-]/g, "_");
  if (cleaned.length >= 1 && cleaned.length <= 120) {
    return cleaned;
  }
  return `h_${createHash("sha256").update(raw).digest("hex").slice(0, 48)}`;
}

function serverUtcWeekNumber(nowMs: number = Date.now()): number {
  const epochDay = Math.floor(nowMs / 86_400_000);
  return Math.floor((epochDay + 3) / 7);
}

function questFirstClearCoins(nodeId: string): number | null {
  const legacy: Record<string, number> = {
    q_1_1: 45,
    q_1_2: 50,
    q_1_3: 60,
    q_1_4: 100,
    q_2_1: 65,
    q_2_2: 75,
    q_2_3: 85,
    q_2_4: 130,
  };
  if (nodeId in legacy) return legacy[nodeId];
  const m = /^q_(\d+)_(\d+)$/.exec(nodeId);
  if (!m) return null;
  const ch = Number(m[1]);
  const stage = Number(m[2]);
  if (!Number.isInteger(ch) || !Number.isInteger(stage) || ch < 3 || ch > 20 || stage < 1 || stage > 9) {
    return null;
  }
  const idx = stage - 1;
  const base = 55 + (ch - 1) * 10 + idx * 4;
  const isBoss = idx === 4 || idx === 8;
  const raw =
    ch === 20 && idx === 8
      ? 500
      : isBoss && idx === 8
      ? Math.floor(base * 1.5)
      : isBoss
      ? Math.floor(base * 1.25)
      : base;
  return Math.floor((raw + 2) / 5) * 5;
}

function parseMetadataJson(raw: unknown): Record<string, unknown> {
  if (typeof raw === "object" && raw !== null && !Array.isArray(raw)) {
    return raw as Record<string, unknown>;
  }
  if (typeof raw === "string" && raw.trim().startsWith("{")) {
    try {
      const parsed = JSON.parse(raw);
      if (typeof parsed === "object" && parsed !== null && !Array.isArray(parsed)) {
        return parsed as Record<string, unknown>;
      }
    } catch {
      return {};
    }
  }
  return {};
}

async function enforceRateLimit(
  uid: string,
  fnName: string,
  maxRequests: number,
  windowMs: number
): Promise<void> {
  const rateRef = db.collection("users").doc(uid).collection("rate_limits").doc(fnName);
  const now = Date.now();
  await db.runTransaction(async (tx) => {
    const snap = await tx.get(rateRef);
    const data = snap.exists ? snap.data() : undefined;
    const windowStartMs = Number(data?.windowStartMs ?? 0);
    const count = Number(data?.count ?? 0);
    if (!snap.exists || now - windowStartMs >= windowMs) {
      tx.set(rateRef, { windowStartMs: now, count: 1, updatedAt: FieldValue.serverTimestamp() });
      return;
    }
    if (count >= maxRequests) {
      throw new HttpsError(
        "resource-exhausted",
        "Too many requests right now. Please wait a moment and try again."
      );
    }
    tx.update(rateRef, { count: count + 1, updatedAt: FieldValue.serverTimestamp() });
  });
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

function revokePlayPurchaseInTx(
  tx: Transaction,
  params: {
    userRef: DocumentReference;
    receiptRef: DocumentReference;
    globalTokenRef: DocumentReference;
    pendingRef: DocumentReference;
    userSnap: DocumentSnapshot;
    tokenSnap: DocumentSnapshot;
    receiptSnap: DocumentSnapshot;
    pendingSnap: DocumentSnapshot;
    uid: string;
    productId: string;
    reason: string;
  }
): {
  refunded: boolean;
  serverSparkCoins: number;
  serverSparkGems: number;
  serverPurchasedCoins: number;
  serverPurchasedGems: number;
  heldCoins: number;
  heldGems: number;
  heldReason: string;
} {
  const {
    userRef,
    receiptRef,
    globalTokenRef,
    pendingRef,
    userSnap,
    tokenSnap,
    receiptSnap,
    pendingSnap,
    uid,
    productId,
    reason,
  } = params;

  const uData = userSnap.exists ? userSnap.data() : undefined;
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
      const coinsAdded = Math.max(0, Math.floor(Number(tokenData.coinsAdded ?? 0)));
      const gemsAdded = Math.max(0, Math.floor(Number(tokenData.gemsAdded ?? 0)));
      purchasedCoins = Math.max(0, purchasedCoins - coinsAdded);
      purchasedGems = Math.max(0, purchasedGems - gemsAdded);

      const rawCoins = 100 + purchasedCoins + earnedCoins - spentCoins;
      const rawGems = purchasedGems + earnedGems - spentGems;
      if (rawCoins < 0) {
        heldCoins += Math.abs(rawCoins);
        pendingSpendConflict = true;
      }
      if (rawGems < 0) {
        heldGems += Math.abs(rawGems);
        pendingSpendConflict = true;
      }
      sparkCoins = Math.max(0, rawCoins);
      sparkGems = Math.max(0, rawGems);
      heldReason =
        rawCoins < 0 || rawGems < 0
          ? `Refunded purchase (${productId}) exceeded remaining balance; revert conflicting items or earn back the difference.`
          : `Google Play purchase (${productId}) was refunded and deducted from your balance.`;

      tx.update(globalTokenRef, {
        refunded: true,
        refundReason: reason,
        refundedAt: FieldValue.serverTimestamp(),
      });
      if (receiptSnap.exists) {
        tx.update(receiptRef, {
          status: "REFUNDED",
          refunded: true,
          refundReason: reason,
          refundedAt: FieldValue.serverTimestamp(),
        });
      }
      if (userSnap.exists) {
        tx.update(userRef, {
          sparkCoins,
          sparkGems,
          purchasedCoins,
          purchasedGems,
          heldCoins,
          heldGems,
          heldReason: heldReason.slice(0, 300),
          pendingSpendConflict,
          updatedAt: FieldValue.serverTimestamp(),
        });
      }
      refundedNow = true;
    }
  }

  if (pendingSnap.exists) {
    tx.delete(pendingRef);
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

/**
 * Verifies a Google Play consumable purchase token using Android Publisher API v3,
 * handles PENDING and REFUNDED states explicitly, enforces global single-account token
 * anti-replay via /play_purchase_tokens/{tokenHash}, derives rewards strictly from Google
 * Play's verified quantity, and credits server-side balances.
 */
export const verifyPlayPurchase = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Sign in required to verify purchases.");
  }

  const uid = request.auth.uid;
  await enforceRateLimit(uid, "verifyPlayPurchase", 30, 60_000);

  const productId = String(request.data?.productId ?? "").trim();
  const purchaseToken = String(request.data?.purchaseToken ?? "").trim();

  if (!productId || !purchaseToken || !(productId in PACK_REWARDS)) {
    throw new HttpsError("invalid-argument", "Invalid product ID or purchase token.");
  }

  const tokenHash = hashPurchaseToken(purchaseToken);
  const globalTokenRef = db.collection("play_purchase_tokens").doc(tokenHash);
  const userRef = db.collection("users").doc(uid);
  const userReceiptRef = userRef.collection("receipts").doc(tokenHash);
  const pendingRef = userRef.collection("pending_purchases").doc(tokenHash);

  const preCheckToken = await globalTokenRef.get();
  if (preCheckToken.exists) {
    const tokenData = preCheckToken.data()!;
    if (tokenData.userId !== uid) {
      throw new HttpsError(
        "permission-denied",
        "This Google Play purchase is already redeemed under another account."
      );
    }
    if (tokenData.refunded === true) {
      const userSnap = await userRef.get();
      const uData = userSnap.data();
      return {
        verified: false,
        pending: false,
        refunded: true,
        alreadyCredited: false,
        tokenHash,
        productId: String(tokenData.productId ?? productId),
        verifiedQuantity: Number(tokenData.quantity ?? 1),
        coinsAdded: 0,
        gemsAdded: 0,
        totalCoinsForToken: Number(tokenData.coinsAdded ?? 0),
        totalGemsForToken: Number(tokenData.gemsAdded ?? 0),
        serverSparkCoins: Number(uData?.sparkCoins ?? 100),
        serverSparkGems: Number(uData?.sparkGems ?? 0),
        serverPurchasedCoins: Number(uData?.purchasedCoins ?? 0),
        serverPurchasedGems: Number(uData?.purchasedGems ?? 0),
      };
    }
    const userSnap = await userRef.get();
    const uData = userSnap.data();
    return {
      verified: true,
      pending: false,
      refunded: false,
      alreadyCredited: true,
      tokenHash,
      productId: String(tokenData.productId ?? productId),
      verifiedQuantity: Number(tokenData.quantity ?? 1),
      coinsAdded: 0,
      gemsAdded: 0,
      totalCoinsForToken: Number(tokenData.coinsAdded ?? 0),
      totalGemsForToken: Number(tokenData.gemsAdded ?? 0),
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

  const obfuscatedAccountId = verification.data.obfuscatedExternalAccountId;
  if (obfuscatedAccountId && obfuscatedAccountId !== uid) {
    throw new HttpsError(
      "permission-denied",
      "Google Play purchase belongs to a different account."
    );
  }

  const playState = Number(verification.data.purchaseState ?? -1);
  if (playState === 2) {
    // Pending Google Play payment (e.g., cash/delayed settlement) - store and return pending cleanly
    await pendingRef.set({
      userId: uid,
      tokenHash,
      productId,
      purchaseToken,
      orderId: String(verification.data.orderId ?? ""),
      state: "PENDING",
      updatedAt: FieldValue.serverTimestamp(),
    });
    const userSnap = await userRef.get();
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
        userRef,
        globalTokenRef,
        userReceiptRef,
        pendingRef
      );
      return revokePlayPurchaseInTx(tx, {
        userRef,
        receiptRef: userReceiptRef,
        globalTokenRef,
        pendingRef,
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
    throw new HttpsError("failed-precondition", "Purchase is not in completed state.");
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
    const [tokenSnap, userSnap, pendingSnap] = await tx.getAll(
      globalTokenRef,
      userRef,
      pendingRef
    );

    if (tokenSnap.exists) {
      const existingData = tokenSnap.data()!;
      if (existingData.userId !== uid) {
        throw new HttpsError(
          "permission-denied",
          "This Google Play purchase is already redeemed under another account."
        );
      }
      if (pendingSnap.exists) tx.delete(pendingRef);
      const uData = userSnap.data();
      return {
        alreadyCredited: existingData.refunded !== true,
        refunded: existingData.refunded === true,
        coinsAdded: 0,
        gemsAdded: 0,
        totalCoinsForToken: Number(existingData.coinsAdded ?? coinsAdded),
        totalGemsForToken: Number(existingData.gemsAdded ?? gemsAdded),
        serverSparkCoins: Number(uData?.sparkCoins ?? 100),
        serverSparkGems: Number(uData?.sparkGems ?? 0),
        serverPurchasedCoins: Number(uData?.purchasedCoins ?? 0),
        serverPurchasedGems: Number(uData?.purchasedGems ?? 0),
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

    tx.create(globalTokenRef, {
      userId: uid,
      productId,
      orderId: verifiedOrderId,
      quantity: verifiedQuantity,
      coinsAdded,
      gemsAdded,
      refunded: false,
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
      status: "VERIFIED",
      refunded: false,
      verifiedAt: FieldValue.serverTimestamp(),
    });

    if (pendingSnap.exists) {
      tx.delete(pendingRef);
    }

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
      refunded: false,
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
    verified: !txResult.refunded,
    pending: false,
    tokenHash,
    productId,
    verifiedQuantity,
    ...txResult,
  };
});

/**
 * Reconciles Google Play pending purchases and checks Play Voided Purchases API
 * for refunds/chargebacks, revoking any voided receipts idempotently.
 */
export const reconcilePlayPurchases = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Sign in required to reconcile purchases.");
  }

  const uid = request.auth.uid;
  await enforceRateLimit(uid, "reconcilePlayPurchases", 20, 60_000);

  const userRef = db.collection("users").doc(uid);
  const pendingSnap = await userRef.collection("pending_purchases").limit(20).get();

  const candidateTokens = new Map<string, { productId: string; purchaseToken: string }>();
  pendingSnap.docs.forEach((doc) => {
    const d = doc.data();
    const productId = String(d.productId ?? "").trim();
    const purchaseToken = String(d.purchaseToken ?? "").trim();
    if (productId in PACK_REWARDS && purchaseToken) {
      candidateTokens.set(doc.id, { productId, purchaseToken });
    }
  });

  const incoming = Array.isArray(request.data?.purchases)
    ? (request.data.purchases as Array<{ productId?: unknown; purchaseToken?: unknown }>).slice(0, 20)
    : [];
  for (const item of incoming) {
    const productId = String(item?.productId ?? "").trim();
    const purchaseToken = String(item?.purchaseToken ?? "").trim();
    if (productId in PACK_REWARDS && purchaseToken) {
      candidateTokens.set(hashPurchaseToken(purchaseToken), { productId, purchaseToken });
    }
  }

  const authClient = new google.auth.GoogleAuth({
    scopes: ["https://www.googleapis.com/auth/androidpublisher"],
  });
  const androidPublisher = google.androidpublisher({ version: "v3", auth: authClient });

  let newlyCreditedCount = 0;
  let pendingCount = 0;
  let refundedCount = 0;
  const refundedTokenHashes: string[] = [];
  const pendingProductIds: string[] = [];

  for (const [tokenHash, candidate] of candidateTokens.entries()) {
    try {
      const verification = await androidPublisher.purchases.products.get({
        packageName: PACKAGE_NAME,
        productId: candidate.productId,
        token: candidate.purchaseToken,
      });
      const obfuscatedAccountId = verification.data.obfuscatedExternalAccountId;
      if (obfuscatedAccountId && obfuscatedAccountId !== uid) {
        continue;
      }

      const playState = Number(verification.data.purchaseState ?? -1);
      const globalTokenRef = db.collection("play_purchase_tokens").doc(tokenHash);
      const userReceiptRef = userRef.collection("receipts").doc(tokenHash);
      const pendingRef = userRef.collection("pending_purchases").doc(tokenHash);

      if (playState === 2) {
        pendingCount++;
        pendingProductIds.push(candidate.productId);
        await pendingRef.set({
          userId: uid,
          tokenHash,
          productId: candidate.productId,
          purchaseToken: candidate.purchaseToken,
          orderId: String(verification.data.orderId ?? ""),
          state: "PENDING",
          updatedAt: FieldValue.serverTimestamp(),
        });
      } else if (playState === 1) {
        const rev = await db.runTransaction(async (tx) => {
          const [userSnap, tokenSnap, receiptSnap, pendSnap] = await tx.getAll(
            userRef,
            globalTokenRef,
            userReceiptRef,
            pendingRef
          );
          return revokePlayPurchaseInTx(tx, {
            userRef,
            receiptRef: userReceiptRef,
            globalTokenRef,
            pendingRef,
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
        const rawQty = verification.data.quantity;
        const verifiedQuantity = rawQty === null || rawQty === undefined ? 1 : Number(rawQty);
        if (!Number.isInteger(verifiedQuantity) || verifiedQuantity < 1 || verifiedQuantity > MAX_VERIFIED_QUANTITY) {
          continue;
        }
        const reward = PACK_REWARDS[candidate.productId];
        const coinsAdded = reward.coins * verifiedQuantity;
        const gemsAdded = reward.gems * verifiedQuantity;
        const verifiedOrderId = String(verification.data.orderId ?? "");

        const creditedNow = await db.runTransaction(async (tx) => {
          const [tokenSnap, userSnap, pendSnap] = await tx.getAll(globalTokenRef, userRef, pendingRef);
          if (tokenSnap.exists) {
            if (pendSnap.exists) tx.delete(pendingRef);
            return false;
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

          tx.create(globalTokenRef, {
            userId: uid,
            productId: candidate.productId,
            orderId: verifiedOrderId,
            quantity: verifiedQuantity,
            coinsAdded,
            gemsAdded,
            refunded: false,
            verifiedAt: FieldValue.serverTimestamp(),
          });
          tx.create(userReceiptRef, {
            userId: uid,
            tokenHash,
            productId: candidate.productId,
            orderId: verifiedOrderId,
            quantity: verifiedQuantity,
            coinsAdded,
            gemsAdded,
            status: "VERIFIED",
            refunded: false,
            verifiedAt: FieldValue.serverTimestamp(),
          });
          if (pendSnap.exists) tx.delete(pendingRef);
          tx.set(
            userRef,
            {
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
            },
            { merge: true }
          );
          return true;
        });
        if (creditedNow) newlyCreditedCount++;
      }
    } catch {
      // Transient Play API failures for a single token do not abort reconciliation of other tokens
    }
  }

  // Check Play Voided Purchases list to revoke any refunded receipts belonging to uid
  try {
    const voidedRes = await androidPublisher.purchases.voidedpurchases.list({
      packageName: PACKAGE_NAME,
      maxResults: 50,
    });
    const voidedList = voidedRes.data.voidedPurchases ?? [];
    for (const voided of voidedList) {
      const pToken = String(voided.purchaseToken ?? "").trim();
      if (!pToken) continue;
      const tokenHash = hashPurchaseToken(pToken);
      const globalTokenRef = db.collection("play_purchase_tokens").doc(tokenHash);
      const userReceiptRef = userRef.collection("receipts").doc(tokenHash);
      const pendingRef = userRef.collection("pending_purchases").doc(tokenHash);

      const globalSnapPre = await globalTokenRef.get();
      if (!globalSnapPre.exists) continue;
      const gData = globalSnapPre.data()!;
      if (gData.userId !== uid || gData.refunded === true) continue;

      const productId = String(gData.productId ?? "");
      const rev = await db.runTransaction(async (tx) => {
        const [userSnap, tokenSnap, receiptSnap, pendSnap] = await tx.getAll(
          userRef,
          globalTokenRef,
          userReceiptRef,
          pendingRef
        );
        return revokePlayPurchaseInTx(tx, {
          userRef,
          receiptRef: userReceiptRef,
          globalTokenRef,
          pendingRef,
          userSnap,
          tokenSnap,
          receiptSnap,
          pendingSnap: pendSnap,
          uid,
          productId,
          reason: "PLAY_VOIDED_PURCHASE",
        });
      });
      if (rev.refunded) {
        refundedCount++;
        refundedTokenHashes.push(tokenHash);
      }
    }
  } catch {
    // Non-fatal if Play Console voided purchases scope/data is empty or unavailable in test environments
  }

  const finalUserSnap = await userRef.get();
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
});

interface EvaluatedEvent {
  valid: boolean;
  heldReason?: string;
  serverCoins: number;
  serverGems: number;
  extraClaimKey?: string;
}

function evaluateIncomingEvent(ev: IncomingCurrencyEvent): EvaluatedEvent {
  const m = ev.metadata;
  if (ev.direction === "EARN") {
    switch (ev.sourceType) {
      case "DEBUG_PROMO":
      case "PLAY_BILLING":
      case "IAP":
      case "PURCHASE":
        return {
          valid: false,
          heldReason: `Offline source "${ev.sourceType}" cannot grant currency directly in cloud sync.`,
          serverCoins: 0,
          serverGems: 0,
        };
      case "SESSION": {
        const mode = String(m.mode ?? ev.sourceId ?? "").trim();
        const difficulty = String(m.difficulty ?? "").trim();
        const correctCount = Number(m.correctCount ?? 0);
        const wrongCount = Number(m.wrongCount ?? 0);
        const maxCombo = Number(m.maxCombo ?? 0);
        const elapsedSeconds = Number(m.elapsedSeconds ?? 0);
        const mascotId = String(m.mascotId ?? "mascot_pip").trim();
        if (
          !ALLOWED_GAME_MODES.has(mode) ||
          !(difficulty in DIFFICULTY_SCORE_MULT) ||
          !Number.isInteger(correctCount) ||
          correctCount < 1 ||
          correctCount > 600 ||
          !Number.isInteger(wrongCount) ||
          wrongCount < 0 ||
          wrongCount > 600 ||
          !Number.isInteger(maxCombo) ||
          maxCombo < 0 ||
          maxCombo > correctCount ||
          !Number.isInteger(elapsedSeconds) ||
          elapsedSeconds < 5 ||
          elapsedSeconds > 3600
        ) {
          return {
            valid: false,
            heldReason: "Session coin event failed server parameter validation.",
            serverCoins: 0,
            serverGems: 0,
          };
        }
        const maxPlausibleCorrect = Math.max(25, Math.ceil((elapsedSeconds / 60) * 200));
        if (correctCount > maxPlausibleCorrect) {
          return {
            valid: false,
            heldReason: "Session solve rate exceeded plausible speed bounds.",
            serverCoins: 0,
            serverGems: 0,
          };
        }
        let coins =
          Math.round(correctCount * 0.85 * DIFFICULTY_SCORE_MULT[difficulty]) +
          Math.floor(maxCombo / 3);
        if (mascotId === "mascot_mochi" && maxCombo >= 5) {
          coins = Math.round(coins * 1.15);
        } else if (mascotId === "mascot_astro" && mode === "QUEST") {
          coins = Math.round(coins * 1.15);
        } else if (mascotId === "mascot_bloop" && mode.startsWith("ARCADE_")) {
          coins = Math.round(coins * 1.2);
        } else if (
          mascotId === "mascot_frost_queen" ||
          mascotId === "mascot_freya" ||
          mascotId === "mascot_cinderella" ||
          mascotId === "mascot_aurelia" ||
          mascotId === "mascot_wukong"
        ) {
          coins = Math.round(coins * 1.25);
        }
        return { valid: true, serverCoins: Math.max(0, Math.min(2500, coins)), serverGems: 0 };
      }
      case "QUEST_FIRST_CLEAR": {
        const expected = questFirstClearCoins(ev.sourceId);
        if (expected === null) {
          return {
            valid: false,
            heldReason: `Unknown quest stage "${ev.sourceId}".`,
            serverCoins: 0,
            serverGems: 0,
          };
        }
        return { valid: true, serverCoins: expected, serverGems: 0 };
      }
      case "QUEST_REPLAY": {
        const base = questFirstClearCoins(ev.sourceId);
        if (base === null) {
          return {
            valid: false,
            heldReason: `Unknown quest replay stage "${ev.sourceId}".`,
            serverCoins: 0,
            serverGems: 0,
          };
        }
        const replay = Math.max(10, Math.min(45, Math.floor(base / 5)));
        return { valid: true, serverCoins: replay, serverGems: 0 };
      }
      case "BOT_DAILY_WIN": {
        const c = BOT_REWARD_COINS[ev.sourceId];
        if (c === undefined) {
          return {
            valid: false,
            heldReason: `Unknown bot opponent "${ev.sourceId}".`,
            serverCoins: 0,
            serverGems: 0,
          };
        }
        return { valid: true, serverCoins: c, serverGems: 0 };
      }
      case "BOT_REPEAT_WIN": {
        const base = BOT_REWARD_COINS[ev.sourceId];
        if (base === undefined) {
          return {
            valid: false,
            heldReason: `Unknown bot opponent "${ev.sourceId}".`,
            serverCoins: 0,
            serverGems: 0,
          };
        }
        return { valid: true, serverCoins: Math.max(8, Math.round(base * 0.2)), serverGems: 0 };
      }
      case "DAILY_CHALLENGE_MEDAL": {
        const medal = String(m.medal ?? ev.sourceId ?? "").trim();
        const prevMedal = String(m.prevMedal ?? "").trim();
        const nextBonus = DAILY_MEDAL_BONUSES[medal];
        const prevBonus = prevMedal ? DAILY_MEDAL_BONUSES[prevMedal] ?? 0 : 0;
        if (nextBonus === undefined || nextBonus <= prevBonus) {
          return {
            valid: false,
            heldReason: "Invalid daily challenge medal progression.",
            serverCoins: 0,
            serverGems: 0,
          };
        }
        return { valid: true, serverCoins: nextBonus - prevBonus, serverGems: 0 };
      }
      case "DAILY_ARCADE_BONUS":
        return { valid: true, serverCoins: 60, serverGems: 0 };
      case "SPLIT_DUEL_BONUS":
        return { valid: true, serverCoins: 40, serverGems: 0 };
      case "HIGH_FIVE":
        return { valid: true, serverCoins: 20, serverGems: 0 };
      case "ONBOARDING_WELCOME":
        return { valid: true, serverCoins: 60, serverGems: 0 };
      case "STREAK_DAY": {
        const day = Number(m.dayInCycle ?? ev.sourceId ?? 0);
        const reward = STREAK_DAY_REWARDS[day];
        if (!reward) {
          return { valid: false, heldReason: "Invalid streak calendar day.", serverCoins: 0, serverGems: 0 };
        }
        return { valid: true, serverCoins: reward.coins, serverGems: reward.gems };
      }
      case "STREAK_MILESTONE": {
        const days = Number(m.streakDays ?? ev.sourceId ?? 0);
        const gems = STREAK_MILESTONES[days];
        if (!gems) {
          return { valid: false, heldReason: "Invalid streak milestone.", serverCoins: 0, serverGems: 0 };
        }
        return { valid: true, serverCoins: 0, serverGems: gems };
      }
      case "LEVEL_UP": {
        const lv = Number(m.level ?? ev.sourceId ?? 0);
        if (!Number.isInteger(lv) || lv < 2 || lv > 1000) {
          return { valid: false, heldReason: "Invalid level-up value.", serverCoins: 0, serverGems: 0 };
        }
        return {
          valid: true,
          serverCoins: 50,
          serverGems: lv % 5 === 0 ? 10 : 0,
          extraClaimKey: lv % 5 === 0 ? `level_five_gem:${lv}` : undefined,
        };
      }
      case "LEVEL_UP_BONUS": {
        const lv = Number(m.level ?? ev.sourceId ?? 0);
        if (!Number.isInteger(lv) || lv < 5 || lv > 1000 || lv % 5 !== 0) {
          return { valid: false, heldReason: "Invalid 5-level gem milestone.", serverCoins: 0, serverGems: 0 };
        }
        return {
          valid: true,
          serverCoins: 0,
          serverGems: 10,
          extraClaimKey: `level_five_gem:${lv}`,
        };
      }
      case "DAILY_MISSION":
      case "WEEKLY_MISSION": {
        const missionType = String(m.missionType ?? "").trim();
        let coins = 0;
        if (missionType === "SOLVE_COUNT") coins = MISSION_REWARDS["1_solve"];
        else if (missionType === "HIGH_ACCURACY") coins = MISSION_REWARDS["2_accuracy"];
        else if (missionType === "PLAY_ARCADE_OR_QUEST") coins = MISSION_REWARDS["3_game"];
        else if (missionType === "WEEKLY_SOLVE") coins = MISSION_REWARDS["1_solve_w"];
        else if (missionType === "WEEKLY_GAMES") coins = MISSION_REWARDS["2_games"];
        else if (missionType === "WEEKLY_QUESTS") coins = MISSION_REWARDS["3_quests"];
        else if (ev.sourceId.includes("1_solve")) {
          coins = ev.sourceId.startsWith("W_") ? MISSION_REWARDS["1_solve_w"] : MISSION_REWARDS["1_solve"];
        } else if (ev.sourceId.includes("2_accuracy")) coins = MISSION_REWARDS["2_accuracy"];
        else if (ev.sourceId.includes("3_game")) coins = MISSION_REWARDS["3_game"];
        else if (ev.sourceId.includes("2_games")) coins = MISSION_REWARDS["2_games"];
        else if (ev.sourceId.includes("3_quests")) coins = MISSION_REWARDS["3_quests"];
        if (coins <= 0) {
          return { valid: false, heldReason: "Unknown mission reward type.", serverCoins: 0, serverGems: 0 };
        }
        return { valid: true, serverCoins: coins, serverGems: 0 };
      }
      case "WEEKLY_ALL_MISSIONS_GEM":
        return { valid: true, serverCoins: 0, serverGems: 10 };
      case "CHAPTER_CHEST": {
        const ch = CHAPTER_CHESTS[ev.sourceId];
        if (!ch) {
          return { valid: false, heldReason: `Unknown chest "${ev.sourceId}".`, serverCoins: 0, serverGems: 0 };
        }
        return { valid: true, serverCoins: ch.coins, serverGems: ch.gems };
      }
      case "EXAM_LESSON_FIRST": {
        const c = EXAM_LESSON_COINS[ev.sourceId];
        if (c === undefined) {
          return { valid: false, heldReason: `Unknown exam lesson "${ev.sourceId}".`, serverCoins: 0, serverGems: 0 };
        }
        return { valid: true, serverCoins: c, serverGems: 0 };
      }
      case "EXAM_LESSON_REPLAY":
        if (!(ev.sourceId in EXAM_LESSON_COINS)) {
          return { valid: false, heldReason: `Unknown exam lesson "${ev.sourceId}".`, serverCoins: 0, serverGems: 0 };
        }
        return { valid: true, serverCoins: 15, serverGems: 0 };
      case "DAILY_MILESTONE_CHEST": {
        const tier = Number(m.tier ?? ev.sourceId ?? 0);
        const c = DAILY_MILESTONE_CHESTS[tier];
        if (!c) {
          return { valid: false, heldReason: "Invalid daily milestone chest tier.", serverCoins: 0, serverGems: 0 };
        }
        return { valid: true, serverCoins: c, serverGems: 0 };
      }
      case "MISTAKE_MASTERY":
        return { valid: true, serverCoins: 10, serverGems: 0 };
      case "TRAINING_BONUS": {
        if (ev.gemsDelta > 0 || ev.coinsDelta < 1 || ev.coinsDelta > 220) {
          return { valid: false, heldReason: "Training bonus exceeded valid range.", serverCoins: 0, serverGems: 0 };
        }
        return { valid: true, serverCoins: ev.coinsDelta, serverGems: 0 };
      }
      default:
        return {
          valid: false,
          heldReason: `Unrecognized currency earn source "${ev.sourceType}".`,
          serverCoins: 0,
          serverGems: 0,
        };
    }
  } else {
    // SPEND event - resolve price from authoritative server catalog
    switch (ev.sourceType) {
      case "MASCOT_PURCHASE": {
        const cost = MASCOT_COSTS[ev.sourceId];
        if (cost === undefined) {
          return { valid: false, heldReason: `Unknown mascot "${ev.sourceId}".`, serverCoins: 0, serverGems: 0 };
        }
        return { valid: true, serverCoins: cost, serverGems: 0 };
      }
      case "REWARD_PURCHASE": {
        const cost = REWARD_COSTS[ev.sourceId];
        if (!cost) {
          return { valid: false, heldReason: `Unknown store item "${ev.sourceId}".`, serverCoins: 0, serverGems: 0 };
        }
        return { valid: true, serverCoins: cost.coins, serverGems: cost.gems };
      }
      case "STREAK_FREEZE_BUY":
        return { valid: true, serverCoins: STREAK_FREEZE_COST, serverGems: 0 };
      case "PRESTIGE_STAR_BUY":
        return { valid: true, serverCoins: PRESTIGE_STAR_COST, serverGems: 0 };
      default:
        return {
          valid: false,
          heldReason: `Unrecognized currency spend source "${ev.sourceType}".`,
          serverCoins: 0,
          serverGems: 0,
        };
    }
  }
}

/**
 * Reconciles pending local CurrencyChangeEvent records against authoritative server
 * rewards/prices inside a single Firestore transaction, enforces unique claimKey single-claims,
 * holds suspicious claims cleanly in heldCoins/heldGems, combines multi-device SPEND events,
 * and supports explicit conflict resolution by reverting selected SPEND events.
 */
export const syncCloudWallet = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Sign in required to sync wallet.");
  }

  const uid = request.auth.uid;
  await enforceRateLimit(uid, "syncCloudWallet", 40, 60_000);

  const rawEvents = Array.isArray(request.data?.events)
    ? (request.data.events as Array<Record<string, unknown>>).slice(0, 250)
    : [];
  const rawRevertIds = Array.isArray(request.data?.revertEventIds)
    ? (request.data.revertEventIds as unknown[])
        .map((v) => String(v ?? "").trim())
        .filter((id) => /^[a-zA-Z0-9_:\-]{4,128}$/.test(id))
        .slice(0, 100)
    : [];

  const parsedEvents: IncomingCurrencyEvent[] = [];
  for (const raw of rawEvents) {
    const eventId = String(raw?.eventId ?? "").trim();
    const direction = String(raw?.direction ?? "").trim();
    const sourceType = String(raw?.sourceType ?? "").trim();
    const sourceId = String(raw?.sourceId ?? "").trim();
    const rawClaimKey = raw?.claimKey ? String(raw.claimKey).trim() : "";
    const coinsDelta = Math.max(0, Math.floor(Number(raw?.coinsDelta ?? 0)));
    const gemsDelta = Math.max(0, Math.floor(Number(raw?.gemsDelta ?? 0)));
    const epochDay = Math.max(0, Math.floor(Number(raw?.epochDay ?? 0)));
    const createdAtMillis = Math.max(0, Math.floor(Number(raw?.createdAtMillis ?? Date.now())));

    if (
      !/^[a-zA-Z0-9_:\-]{4,128}$/.test(eventId) ||
      (direction !== "EARN" && direction !== "SPEND") ||
      !sourceType ||
      !Number.isFinite(coinsDelta) ||
      !Number.isFinite(gemsDelta)
    ) {
      continue;
    }

    parsedEvents.push({
      eventId,
      direction,
      sourceType,
      sourceId,
      claimKey: rawClaimKey || null,
      coinsDelta,
      gemsDelta,
      epochDay,
      createdAtMillis,
      metadata: parseMetadataJson(raw?.metadataJson),
    });
  }

  const userRef = db.collection("users").doc(uid);

  const result = await db.runTransaction(async (tx) => {
    // 1. Collect EVERY ref we need to read BEFORE performing any writes.
    const eventDocsToRead = new Map<string, DocumentReference>();
    const claimDocsToRead = new Map<string, DocumentReference>();

    const evaluatedList = parsedEvents.map((ev) => ({
      ev,
      evalRes: evaluateIncomingEvent(ev),
    }));

    for (const { ev, evalRes } of evaluatedList) {
      const evRef = userRef.collection("currency_events").doc(safeFirestoreDocId(ev.eventId));
      eventDocsToRead.set(evRef.path, evRef);
      if (ev.claimKey) {
        const cRef = userRef.collection("claimed_rewards").doc(safeFirestoreDocId(ev.claimKey));
        claimDocsToRead.set(cRef.path, cRef);
      }
      if (evalRes.extraClaimKey) {
        const exRef = userRef.collection("claimed_rewards").doc(safeFirestoreDocId(evalRes.extraClaimKey));
        claimDocsToRead.set(exRef.path, exRef);
      }
    }

    const revertRefs: DocumentReference[] = [];
    for (const revId of rawRevertIds) {
      const revRef = userRef.collection("currency_events").doc(safeFirestoreDocId(revId));
      eventDocsToRead.set(revRef.path, revRef);
      revertRefs.push(revRef);
    }

    const activeSpendsQuery = userRef
      .collection("currency_events")
      .where("direction", "==", "SPEND")
      .where("syncStatus", "==", "ACCEPTED")
      .limit(100);

    const staticRefs: DocumentReference[] = [
      userRef,
      ...eventDocsToRead.values(),
      ...claimDocsToRead.values(),
    ];

    const [activeSpendsSnap, flatSnaps] = await Promise.all([
      tx.get(activeSpendsQuery),
      staticRefs.length > 0
        ? tx.getAll(...staticRefs)
        : Promise.resolve([] as DocumentSnapshot[]),
    ]);

    const snapByPath = new Map<string, DocumentSnapshot>();
    flatSnaps.forEach((s) => snapByPath.set(s.ref.path, s));

    // Also ensure claimKey docs for any reverted spend events are read before writes
    const extraClaimRefs = new Map<string, DocumentReference>();
    for (const revRef of revertRefs) {
      const revSnap = snapByPath.get(revRef.path);
      const revClaimKey = revSnap?.exists ? String(revSnap.data()?.claimKey ?? "").trim() : "";
      if (revClaimKey) {
        const cRef = userRef.collection("claimed_rewards").doc(safeFirestoreDocId(revClaimKey));
        if (!snapByPath.has(cRef.path)) {
          extraClaimRefs.set(cRef.path, cRef);
        }
      }
    }
    if (extraClaimRefs.size > 0) {
      const extraSnaps = await tx.getAll(...extraClaimRefs.values());
      extraSnaps.forEach((s) => snapByPath.set(s.ref.path, s));
    }

    // 2. Initialize authoritative wallet state from existing user doc
    const userSnap = snapByPath.get(userRef.path);
    const data = userSnap?.exists ? userSnap.data() : undefined;

    const purchasedCoins = Math.max(0, Math.floor(Number(data?.purchasedCoins ?? 0)));
    const purchasedGems = Math.max(0, Math.floor(Number(data?.purchasedGems ?? 0)));
    let earnedCoins =
      data?.earnedCoins !== undefined
        ? Math.max(0, Math.floor(Number(data.earnedCoins)))
        : Math.max(0, Math.floor(Number(data?.sparkCoins ?? 100)) - 100 - purchasedCoins);
    let spentCoins = Math.max(0, Math.floor(Number(data?.spentCoins ?? 0)));
    let earnedGems =
      data?.earnedGems !== undefined
        ? Math.max(0, Math.floor(Number(data.earnedGems)))
        : Math.max(0, Math.floor(Number(data?.sparkGems ?? 0)) - purchasedGems);
    let spentGems = Math.max(0, Math.floor(Number(data?.spentGems ?? 0)));
    let heldCoins = Math.max(0, Math.floor(Number(data?.heldCoins ?? 0)));
    let heldGems = Math.max(0, Math.floor(Number(data?.heldGems ?? 0)));
    let heldReason = String(data?.heldReason ?? "");
    let streakFreezes = Math.max(0, Math.floor(Number(data?.streakFreezes ?? 1)));
    let prestigeStars = Math.max(0, Math.floor(Number(data?.prestigeStars ?? 0)));
    const unlockedSet = new Set<string>(
      Array.isArray(data?.unlockedRewardIds) ? (data!.unlockedRewardIds as string[]) : []
    );

    const claimedInTx = new Set<string>();
    const isClaimUsed = (key: string): boolean => {
      const path = userRef.collection("claimed_rewards").doc(safeFirestoreDocId(key)).path;
      return claimedInTx.has(path) || Boolean(snapByPath.get(path)?.exists);
    };

    const acceptedEventIds: string[] = [];
    const heldEventIds: string[] = [];
    const revertedEventIds: string[] = [];
    const revokedRewardIds: string[] = [];
    let streakFreezeRefundCount = 0;
    let prestigeStarRefundCount = 0;

    // Maintain live active SPEND event list for overspend conflict detection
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
    activeSpendsSnap.docs.forEach((d) => {
      const sd = d.data();
      activeSpendMap.set(d.id, {
        eventId: String(sd.eventId ?? d.id),
        sourceType: String(sd.sourceType ?? ""),
        sourceId: String(sd.sourceId ?? ""),
        coinsDelta: Math.max(0, Math.floor(Number(sd.coinsDelta ?? 0))),
        gemsDelta: Math.max(0, Math.floor(Number(sd.gemsDelta ?? 0))),
        createdAtMillis: Math.max(0, Math.floor(Number(sd.createdAtMillis ?? 0))),
      });
    });

    // 3. Process explicit spend-conflict rollbacks FIRST
    for (const revId of rawRevertIds) {
      const docId = safeFirestoreDocId(revId);
      const revRef = userRef.collection("currency_events").doc(docId);
      const revSnap = snapByPath.get(revRef.path);
      if (!revSnap?.exists) continue;
      const revData = revSnap.data()!;
      if (revData.direction !== "SPEND" || revData.syncStatus !== "ACCEPTED") continue;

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
        const cRef = userRef.collection("claimed_rewards").doc(safeFirestoreDocId(revClaimKey));
        if (snapByPath.get(cRef.path)?.exists) {
          tx.delete(cRef);
        }
      }

      tx.update(revRef, {
        syncStatus: "REVERTED",
        revertedAt: FieldValue.serverTimestamp(),
      });
      revertedEventIds.push(String(revData.eventId ?? revId));
    }

    // 4. Process incoming currency events
    for (const { ev, evalRes } of evaluatedList) {
      const docId = safeFirestoreDocId(ev.eventId);
      const evRef = userRef.collection("currency_events").doc(docId);
      const existingEvSnap = snapByPath.get(evRef.path);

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
        tx.create(evRef, {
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
          recordedAt: FieldValue.serverTimestamp(),
        });
        heldEventIds.push(ev.eventId);
        continue;
      }

      if (ev.claimKey && isClaimUsed(ev.claimKey)) {
        if (ev.direction === "EARN") {
          heldCoins += Math.max(0, ev.coinsDelta);
          heldGems += Math.max(0, ev.gemsDelta);
          heldReason = `Duplicate reward claim blocked (${ev.sourceType}).`;
          tx.create(evRef, {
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
            recordedAt: FieldValue.serverTimestamp(),
          });
          heldEventIds.push(ev.eventId);
        } else {
          // Unlock already purchased on another device — do not double-charge
          tx.create(evRef, {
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
            recordedAt: FieldValue.serverTimestamp(),
          });
          acceptedEventIds.push(ev.eventId);
        }
        continue;
      }

      // Guard against duplicate 5-level gem claims across SESSION vs MISSION/CHEST paths
      let finalServerGems = evalRes.serverGems;
      if (evalRes.extraClaimKey && isClaimUsed(evalRes.extraClaimKey)) {
        if (ev.sourceType === "LEVEL_UP_BONUS") {
          tx.create(evRef, {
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
            recordedAt: FieldValue.serverTimestamp(),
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

      if (ev.direction === "EARN") {
        // Hold any excess client-claimed coins/gems beyond the server catalog value
        const excessCoins = Math.max(0, ev.coinsDelta - evalRes.serverCoins);
        const excessGems = Math.max(0, ev.gemsDelta - finalServerGems);
        if (excessCoins > 0 || excessGems > 0) {
          heldCoins += excessCoins;
          heldGems += excessGems;
          heldReason = `Adjusted offline reward (${ev.sourceType}) to match official values.`;
        }
        earnedCoins += evalRes.serverCoins;
        earnedGems += finalServerGems;
      } else {
        spentCoins += evalRes.serverCoins;
        spentGems += finalServerGems;
        activeSpendMap.set(docId, {
          eventId: ev.eventId,
          sourceType: ev.sourceType,
          sourceId: ev.sourceId,
          coinsDelta: evalRes.serverCoins,
          gemsDelta: finalServerGems,
          createdAtMillis: ev.createdAtMillis,
        });
      }

      if (ev.claimKey) {
        const cRef = userRef.collection("claimed_rewards").doc(safeFirestoreDocId(ev.claimKey));
        claimedInTx.add(cRef.path);
        tx.create(cRef, {
          userId: uid,
          claimKey: ev.claimKey,
          sourceType: ev.sourceType,
          eventId: ev.eventId,
          claimedAt: FieldValue.serverTimestamp(),
        });
      }
      if (evalRes.extraClaimKey) {
        const exRef = userRef.collection("claimed_rewards").doc(safeFirestoreDocId(evalRes.extraClaimKey));
        claimedInTx.add(exRef.path);
        tx.create(exRef, {
          userId: uid,
          claimKey: evalRes.extraClaimKey,
          sourceType: ev.sourceType,
          eventId: ev.eventId,
          claimedAt: FieldValue.serverTimestamp(),
        });
      }

      tx.create(evRef, {
        userId: uid,
        eventId: ev.eventId,
        direction: ev.direction,
        sourceType: ev.sourceType,
        sourceId: ev.sourceId,
        claimKey: ev.claimKey,
        coinsDelta: evalRes.serverCoins,
        gemsDelta: finalServerGems,
        epochDay: ev.epochDay,
        createdAtMillis: ev.createdAtMillis,
        syncStatus: "ACCEPTED",
        recordedAt: FieldValue.serverTimestamp(),
      });
      acceptedEventIds.push(ev.eventId);
    }

    // 5. Strict wallet balance equation & cross-device overspend check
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

    const userPatch: Record<string, unknown> = {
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
      updatedAt: FieldValue.serverTimestamp(),
    };
    if (revokedRewardIds.length > 0) {
      userPatch.unlockedRewardIds = Array.from(unlockedSet).slice(0, 300);
    }
    if (streakFreezeRefundCount > 0) {
      userPatch.streakFreezes = streakFreezes;
    }
    if (prestigeStarRefundCount > 0) {
      userPatch.prestigeStars = prestigeStars;
    }

    if (userSnap?.exists) {
      tx.update(userRef, userPatch);
    } else {
      tx.set(userRef, {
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
        createdAt: FieldValue.serverTimestamp(),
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

  return result;
});

/**
 * Issues a server-generated mental-arithmetic challenge set with hidden answers
 * stored privately under /users/{uid}/leaderboard_challenges/{challengeId}.
 */
export const startLeaderboardChallenge = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Sign in required to start ranked run.");
  }

  const uid = request.auth.uid;
  await enforceRateLimit(uid, "startLeaderboardChallenge", 20, 60_000);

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
    throw new HttpsError("unauthenticated", "Sign in required to publish leaderboard score.");
  }

  if (request.data?.sessions !== undefined) {
    throw new HttpsError(
      "invalid-argument",
      "Raw client session summaries are not accepted; submit a server-issued challengeId."
    );
  }

  const uid = request.auth.uid;
  await enforceRateLimit(uid, "publishWeeklyLeaderboard", 30, 60_000);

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
 * Deletes all Firestore cloud data (user profile, quests, sessions, missions, op_stats,
 * memory_facts, mistakes, currency_events, receipts, pending_purchases, claimed_rewards,
 * rate_limits, leaderboard_sessions, leaderboard_challenges, all weekly_leaderboard rows),
 * scrubs play_purchase_tokens user linkage, and deletes the Firebase Auth account.
 * Requires recent authentication (auth_time <= 300s).
 */
export const deleteUserAccountData = onCall(async (request) => {
  if (!request.auth) {
    throw new HttpsError("unauthenticated", "Sign in required.");
  }

  const uid = request.auth.uid;
  const authTimeSec = Number(request.auth.token?.auth_time ?? 0);
  const nowSec = Math.floor(Date.now() / 1000);
  if (!authTimeSec || nowSec - authTimeSec > RECENT_AUTH_MAX_AGE_SECONDS) {
    throw new HttpsError(
      "failed-precondition",
      "REAUTH_REQUIRED: Please confirm your identity before permanently deleting your account."
    );
  }

  await enforceRateLimit(uid, "deleteUserAccountData", 5, 300_000);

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
