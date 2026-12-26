import { ApiError } from "./googleAuth";
import type { DocData } from "./firestoreRest";

export const MAX_VERIFIED_QUANTITY = 10;
export const RECENT_AUTH_MAX_AGE_SECONDS = 300;
export const STREAK_FREEZE_COST = 650;
export const PRESTIGE_STAR_COST = 2000;

// Server-day caps apply to credits backed by device activity. Play purchases
// and server-graded leaderboard scores have separate verification paths.
export const OFFLINE_TRANSFER_LIMITS = { coins: 50_000, gems: 1_000 };

export function limitOfflineTransfer(coins: number, gems: number, transferredCoins: number, transferredGems: number) {
  return {
    coins: Math.min(coins, Math.max(0, OFFLINE_TRANSFER_LIMITS.coins - transferredCoins)),
    gems: Math.min(gems, Math.max(0, OFFLINE_TRANSFER_LIMITS.gems - transferredGems)),
  };
}

export const PACK_REWARDS: Record<string, { coins: number; gems: number }> = {
  pack_bundle_starter: { coins: 2000, gems: 50 },
  pack_gems_starter: { coins: 0, gems: 80 },
  pack_gems_scholar: { coins: 0, gems: 220 },
  pack_gems_sovereign: { coins: 0, gems: 550 },
  pack_coins_treasury: { coins: 5000, gems: 0 },
};

// Keep catalogue entries for existing saves. Reject new spends from older developer builds.
export const previewMascots = new Set(["mascot_rei","mascot_vespa","mascot_aurelia", "mascot_cinderella", "mascot_wukong", "mascot_akari", "mascot_rio"]);
export const wardrobe: Record<string,string> = {
  "hat_frost_tiara": "mascot_frost_queen",
  "hat_frost_veil_crown": "mascot_frost_queen",
  "hat_glass_tiara": "mascot_cinderella",
  "hat_bibbidi_fascinator": "mascot_cinderella",
  "hat_sun_diadem": "mascot_aurelia",
  "hat_floral_braid_crown": "mascot_aurelia",
  "hat_pascal_pal": "mascot_aurelia",
  "hat_phoenix_crown": "mascot_wukong",
  "hat_sage_headband": "mascot_wukong",
  "fx_borealis_flurry": "mascot_frost_queen",
  "fx_glacier_prisms": "mascot_frost_queen",
  "fx_lantern_flotilla": "mascot_aurelia",
  "fx_sundrop_petals": "mascot_aurelia",
  "fx_fairy_godmother": "mascot_cinderella",
  "fx_midnight_chime": "mascot_cinderella",
  "fx_jindouyun_cloud": "mascot_wukong",
  "fx_ruyi_orbit": "mascot_wukong",
  "color_aurora_emerald": "mascot_frost_queen",
  "color_midnight_glacier": "mascot_frost_queen",
  "color_frost_rose_crystal": "mascot_frost_queen",
  "color_sundrop_silk": "mascot_aurelia",
  "color_twilight_lagoon": "mascot_aurelia",
  "color_aurelia_celestial_gold": "mascot_aurelia",
  "color_pink_blossom_gown": "mascot_cinderella",
  "color_midnight_waltz": "mascot_cinderella",
  "color_ella_diamond_gala": "mascot_cinderella",
  "color_jade_pilgrim": "mascot_wukong",
  "color_sage_armor": "mascot_wukong",
  "color_wukong_celestial_ember": "mascot_wukong",
  "title_frost_sovereign": "mascot_frost_queen",
  "title_sundrop_luminary": "mascot_aurelia",
  "title_midnight_royalty": "mascot_cinderella",
  "title_great_sage": "mascot_wukong",
  "hat_rei_orbit": "mascot_rei",
  "hat_rei_star": "mascot_rei",
  "fx_rei_dust": "mascot_rei",
  "fx_rei_rings": "mascot_rei",
  "color_rei_ice": "mascot_rei",
  "color_rei_sun": "mascot_rei",
  "color_rei_iris": "mascot_rei",
  "theme_rei_night": "mascot_rei",
  "theme_rei_dawn": "mascot_rei",
  "title_rei_void": "mascot_rei",
  "hat_vespa_fins": "mascot_vespa",
  "hat_vespa_halo": "mascot_vespa",
  "fx_vespa_boost": "mascot_vespa",
  "fx_vespa_flags": "mascot_vespa",
  "color_vespa_ice": "mascot_vespa",
  "color_vespa_sun": "mascot_vespa",
  "color_vespa_iris": "mascot_vespa",
  "theme_vespa_night": "mascot_vespa",
  "theme_vespa_dawn": "mascot_vespa",
  "title_vespa_ace": "mascot_vespa",
  "hat_rio_bolt": "mascot_rio",
  "hat_rio_crown": "mascot_rio",
  "fx_rio_comets": "mascot_rio",
  "fx_rio_equalizer": "mascot_rio",
  "color_rio_mint": "mascot_rio",
  "color_rio_grape": "mascot_rio",
  "color_rio_coral": "mascot_rio",
  "theme_rio_night": "mascot_rio",
  "theme_rio_dawn": "mascot_rio",
  "title_rio_rider": "mascot_rio",
  "hat_akari_moon": "mascot_akari",
  "hat_akari_sakura": "mascot_akari",
  "fx_akari_fireflies": "mascot_akari",
  "fx_akari_lanterns": "mascot_akari",
  "color_akari_indigo": "mascot_akari",
  "color_akari_jade": "mascot_akari",
  "color_akari_plum": "mascot_akari",
  "theme_akari_night": "mascot_akari",
  "theme_akari_dawn": "mascot_akari",
  "title_akari_keeper": "mascot_akari",
  "fx_frost_blizzard": "mascot_frost_queen",
  "fx_glacier_palace": "mascot_frost_queen",
  "fx_sky_lanterns": "mascot_aurelia",
  "fx_sundrop_bloom": "mascot_aurelia",
  "theme_midnight_ball": "mascot_cinderella",
  "theme_glass_slipper": "mascot_cinderella",
  "theme_wukong_heaven": "mascot_wukong",
  "theme_wukong_huaguoshan": "mascot_wukong"
};
const previewGear = new Set([
  ...Object.keys(wardrobe).filter(id=>wardrobe[id]!=="mascot_frost_queen"),
  "hat_glass_tiara", "hat_bibbidi_fascinator", "fx_fairy_godmother", "fx_midnight_chime",
  "theme_midnight_ball", "theme_glass_slipper", "color_pink_blossom_gown", "color_midnight_waltz",
  "color_ella_diamond_gala", "title_midnight_royalty",
  "hat_phoenix_crown", "hat_sage_headband", "fx_jindouyun_cloud", "fx_ruyi_orbit",
  "theme_wukong_heaven", "theme_wukong_huaguoshan", "color_jade_pilgrim", "color_sage_armor",
  "color_wukong_celestial_ember", "title_great_sage",
  "hat_sun_diadem", "hat_floral_braid_crown", "hat_pascal_pal",
  "fx_lantern_flotilla", "fx_sundrop_petals", "fx_sky_lanterns", "fx_sundrop_bloom",
  "color_sundrop_silk", "color_twilight_lagoon", "color_aurelia_celestial_gold", "title_sundrop_luminary",
]);

// Append limited companions here after adding costs and Android artwork.
export const LIMITED_COMPANIONS: Record<string,string> = {
  "mascot_frost_queen": "Freya",
  "mascot_rio": "Rio",
  "mascot_cinderella": "Ella",
  "mascot_aurelia": "Aurelia",
  "mascot_wukong": "Wukong",
  "mascot_akari": "Akari",
  "mascot_rei": "Rei",
  "mascot_vespa": "Vespa"
};

export const MASCOT_COSTS: Record<string, number> = {
  mascot_pip: 0,
  mascot_mochi: 500,
  mascot_kibo: 1200,
  mascot_astro: 2200,
  mascot_bloop: 3500,
  mascot_frost_queen: 6000,
  mascot_rei: 5500, mascot_vespa: 5500, mascot_akari: 5500, mascot_rio: 5500,
  mascot_cinderella: 5500,
  mascot_aurelia: 5500,
  mascot_wukong: 5500,
};

export const REWARD_COSTS: Record<string, { coins: number; gems: number }> = {
  hat_rei_orbit: { coins: 1400, gems: 0 },
  hat_rei_star: { coins: 850, gems: 0 },
  fx_rei_dust: { coins: 800, gems: 0 },
  fx_rei_rings: { coins: 1150, gems: 0 },
  color_rei_ice: { coins: 3800, gems: 0 },
  color_rei_sun: { coins: 0, gems: 80 },
  color_rei_iris: { coins: 0, gems: 150 },
  theme_rei_night: { coins: 0, gems: 120 },
  theme_rei_dawn: { coins: 0, gems: 180 },
  title_rei_void: { coins: 900, gems: 0 },
  hat_vespa_fins: { coins: 1400, gems: 0 },
  hat_vespa_halo: { coins: 850, gems: 0 },
  fx_vespa_boost: { coins: 800, gems: 0 },
  fx_vespa_flags: { coins: 1150, gems: 0 },
  color_vespa_ice: { coins: 3800, gems: 0 },
  color_vespa_sun: { coins: 0, gems: 80 },
  color_vespa_iris: { coins: 0, gems: 150 },
  theme_vespa_night: { coins: 0, gems: 120 },
  theme_vespa_dawn: { coins: 0, gems: 180 },
  title_vespa_ace: { coins: 900, gems: 0 },
  hat_rio_bolt: { coins: 1400, gems: 0 },
  hat_rio_crown: { coins: 850, gems: 0 },
  fx_rio_comets: { coins: 800, gems: 0 },
  fx_rio_equalizer: { coins: 1150, gems: 0 },
  color_rio_mint: { coins: 3800, gems: 0 },
  color_rio_grape: { coins: 0, gems: 80 },
  color_rio_coral: { coins: 0, gems: 150 },
  theme_rio_night: { coins: 0, gems: 120 },
  theme_rio_dawn: { coins: 0, gems: 180 },
  title_rio_rider: { coins: 900, gems: 0 },
  hat_akari_moon: { coins: 1400, gems: 0 },
  hat_akari_sakura: { coins: 850, gems: 0 },
  fx_akari_fireflies: { coins: 800, gems: 0 },
  fx_akari_lanterns: { coins: 1150, gems: 0 },
  color_akari_indigo: { coins: 3800, gems: 0 },
  color_akari_jade: { coins: 0, gems: 80 },
  color_akari_plum: { coins: 0, gems: 150 },
  theme_akari_night: { coins: 0, gems: 120 },
  theme_akari_dawn: { coins: 0, gems: 180 },
  title_akari_keeper: { coins: 900, gems: 0 },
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

export const BOT_REWARD_COINS: Record<string, number> = {
  bot_beeper: 35,
  bot_zappy: 50,
  bot_prism: 75,
  bot_nova: 100,
  bot_cipher: 130,
  bot_quantum: 165,
};

export const BOT_NAMES: Record<string, string> = {
  bot_beeper: "Beeper",
  bot_zappy: "Zappy",
  bot_prism: "Prism-7",
  bot_nova: "Nova Core",
  bot_cipher: "Cipher X",
  bot_quantum: "Quantum Apex",
};

export const CHAPTER_CHESTS: Record<string, { coins: number; gems: number }> = {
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

export const EXAM_LESSON_COINS: Record<string, number> = {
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

export const STREAK_DAY_REWARDS: Record<number, { coins: number; gems: number }> = {
  1: { coins: 25, gems: 0 },
  2: { coins: 40, gems: 0 },
  3: { coins: 0, gems: 5 },
  4: { coins: 60, gems: 0 },
  5: { coins: 80, gems: 0 },
  6: { coins: 100, gems: 0 },
  7: { coins: 150, gems: 15 },
};

export const STREAK_MILESTONES: Record<number, number> = {
  14: 20,
  30: 45,
  60: 75,
  100: 120,
};

export const DAILY_MILESTONE_CHESTS: Record<number, number> = {
  1: 30,
  2: 50,
  3: 100,
};

export const DAILY_MEDAL_MIN_SCORES: Record<string, number> = {
  BRONZE: 350,
  SILVER: 750,
  GOLD: 1300,
  DIAMOND: 2000,
};

export const DAILY_MEDAL_BONUSES: Record<string, number> = {
  BRONZE: 25,
  SILVER: 50,
  GOLD: 85,
  DIAMOND: 125,
};

export const MISSION_REWARDS: Record<string, number> = {
  "1_solve": 40,
  "2_accuracy": 50,
  "3_game": 55,
  "1_solve_w": 180,
  "2_games": 210,
  "3_quests": 240,
};

export const DIFFICULTY_SCORE_MULT: Record<string, number> = {
  EASY: 1.0,
  MEDIUM: 1.5,
  HARD: 2.2,
  EXPERT: 3.0,
};

export const DIFFICULTY_BASE_XP: Record<string, number> = {
  EASY: 4,
  MEDIUM: 7,
  HARD: 11,
  EXPERT: 16,
};

export const ALLOWED_GAME_MODES = new Set([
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

export const ALLOWED_OPERATIONS = new Set([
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

export const SESSION_EVIDENCE_SOURCES = new Set([
  "SESSION",
  "QUEST_FIRST_CLEAR",
  "QUEST_REPLAY",
  "BOT_DAILY_WIN",
  "BOT_REPEAT_WIN",
  "DAILY_CHALLENGE_MEDAL",
  "DAILY_ARCADE_BONUS",
]);

export const MISSION_TARGETS: Record<string, number> = {
  "D:1_solve": 40,
  "D:2_accuracy": 1,
  "D:3_game": 1,
  "W:1_solve": 300,
  "W:2_games": 5,
  "W:3_quests": 3,
};

export interface StoredChallengeQuestion {
  qid: string;
  prompt: string;
  expectedAnswer: number;
  op: string;
  tier: number;
  hint: string;
}

export interface IncomingCurrencyEvent {
  eventId: string;
  direction: "EARN" | "SPEND";
  sourceType: string;
  sourceId: string;
  sourceIdHash?: string;
  claimKey: string | null;
  coinsDelta: number;
  gemsDelta: number;
  epochDay: number;
  createdAtMillis: number;
  metadata: Record<string, unknown>;
}

export interface EvaluatedEvent {
  valid: boolean;
  heldReason?: string;
  serverCoins: number;
  serverGems: number;
  extraClaimKey?: string;
}

export async function sha256Hex(raw: string): Promise<string> {
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(raw));
  return Array.from(new Uint8Array(digest))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

export async function safeFirestoreDocId(raw: string): Promise<string> {
  const cleaned = raw.replace(/[^a-zA-Z0-9_:\-]/g, "_");
  if (cleaned.length >= 1 && cleaned.length <= 120) {
    return cleaned;
  }
  const hex = await sha256Hex(raw);
  return `h_${hex.slice(0, 48)}`;
}

export function serverUtcWeekNumber(nowMs: number = Date.now()): number {
  const epochDay = Math.floor(nowMs / 86_400_000);
  return Math.floor((epochDay + 3) / 7);
}

export function questFirstClearCoins(nodeId: string): number | null {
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
  if (Object.hasOwn(legacy, nodeId)) return legacy[nodeId];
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

export function parseMetadataJson(raw: unknown): Record<string, unknown> {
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

export function verifiedPackCredit(
  productId: string,
  playQuantity: number | null | undefined,
  refundableQuantity: number | null | undefined
) {
  const quantity = playQuantity ?? 1;
  const remaining = refundableQuantity ?? quantity;
  if (
    !Number.isInteger(quantity) ||
    quantity < 1 ||
    quantity > MAX_VERIFIED_QUANTITY ||
    !Number.isInteger(remaining) ||
    remaining < 0 ||
    remaining > quantity
  ) {
    throw new ApiError("failed-precondition", "Unexpected Google Play purchase quantity.");
  }
  const pack = PACK_REWARDS[productId];
  return {
    remaining,
    coins: pack.coins * remaining,
    gems: pack.gems * remaining,
    record: {
      quantity,
      coinsAdded: pack.coins * quantity,
      gemsAdded: pack.gems * quantity,
      refundedQuantity: quantity - remaining,
      coinsRefunded: pack.coins * (quantity - remaining),
      gemsRefunded: pack.gems * (quantity - remaining),
      refunded: remaining === 0,
    },
    status: remaining === 0 ? "REFUNDED" : remaining < quantity ? "PARTIALLY_REFUNDED" : "VERIFIED",
  };
}

function randomInt(min: number, maxExclusive: number): number {
  const span = Math.max(1, maxExclusive - min);
  const buf = new Uint32Array(1);
  const maxUnbiased = Math.floor(0x1_0000_0000 / span) * span;
  let val: number;
  do {
    crypto.getRandomValues(buf);
    val = buf[0];
  } while (val >= maxUnbiased);
  return min + (val % span);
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

export function generateServerQuestion(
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
  const qid = `q_${index}_${crypto.randomUUID().slice(0, 6)}`;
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

export function evidencePaths(ev: IncomingCurrencyEvent): string[] {
  const paths: string[] = [];
  const timestamp = Number(ev.metadata.sessionTimestamp);
  const mode = String(ev.metadata.sessionMode ?? ev.metadata.mode ?? "");
  if (
    SESSION_EVIDENCE_SOURCES.has(ev.sourceType) &&
    Number.isSafeInteger(timestamp) &&
    timestamp > 0 &&
    ALLOWED_GAME_MODES.has(mode)
  ) {
    paths.push(`sessions/s_${timestamp}_${mode}`);
  }
  if (ev.sourceType === "QUEST_FIRST_CLEAR" || ev.sourceType === "QUEST_REPLAY") {
    if (questFirstClearCoins(ev.sourceId) !== null) paths.push(`quests/${ev.sourceId}`);
  }
  if (ev.sourceType === "CHAPTER_CHEST" && Object.hasOwn(CHAPTER_CHESTS, ev.sourceId)) {
    const chapter = Number(ev.sourceId.slice("chest_c".length));
    for (let stage = 1; stage <= (chapter <= 2 ? 4 : 9); stage++) {
      paths.push(`quests/q_${chapter}_${stage}`);
    }
  }
  if (ev.sourceType === "DAILY_MISSION" || ev.sourceType === "WEEKLY_MISSION") {
    if (/^[DW]_\d{1,6}_[123]_[a-z]{4,9}$/.test(ev.sourceId)) paths.push(`missions/${ev.sourceId}`);
  }
  if (ev.sourceType === "WEEKLY_ALL_MISSIONS_GEM" && /^\d{1,6}$/.test(ev.sourceId)) {
    for (const mission of ["1_solve", "2_games", "3_quests"]) {
      paths.push(`missions/W_${ev.sourceId}_${mission}`);
    }
  }
  if (ev.sourceType === "DAILY_MILESTONE_CHEST" && Number.isSafeInteger(ev.epochDay) && ev.epochDay > 0) {
    for (const mission of ["1_solve", "2_accuracy", "3_game"]) {
      paths.push(`missions/D_${ev.epochDay}_${mission}`);
    }
  }
  if (ev.sourceType === "MISTAKE_MASTERY" && ev.sourceId.length <= 128 && ev.sourceIdHash) {
    paths.push(`mistakes/m_${ev.sourceIdHash.slice(0, 24)}`);
  }
  return paths;
}

export function matchesSession(ev: IncomingCurrencyEvent, session: DocData): boolean {
  if (session.epochDay !== ev.epochDay) return false;
  switch (ev.sourceType) {
    case "SESSION":
      return (
        session.mode === ev.sourceId &&
        session.difficulty === ev.metadata.difficulty &&
        session.correctCount === ev.metadata.correctCount &&
        session.wrongCount === ev.metadata.wrongCount &&
        session.maxCombo === ev.metadata.maxCombo
      );
    case "QUEST_FIRST_CLEAR":
    case "QUEST_REPLAY":
      return session.mode === "QUEST" && session.questNodeId === ev.sourceId;
    case "BOT_DAILY_WIN":
    case "BOT_REPEAT_WIN": {
      if (session.mode !== "BOT_DUEL" || session.wonBotMatch !== true) return false;
      const expectedBotName = Object.hasOwn(BOT_NAMES, ev.sourceId) ? BOT_NAMES[ev.sourceId] : undefined;
      if (!expectedBotName) return false;
      if (session.botName && session.botName !== expectedBotName) return false;
      return true;
    }
    case "DAILY_ARCADE_BONUS":
      return (
        session.mode === ev.sourceId &&
        String(session.mode).startsWith("ARCADE_") &&
        Number(session.correctCount) >= 3
      );
    case "DAILY_CHALLENGE_MEDAL":
      return session.mode === "DAILY_CHALLENGE" && Number(session.score) >= DAILY_MEDAL_MIN_SCORES[ev.sourceId];
    default:
      return false;
  }
}

export function validateActivity(
  ev: IncomingCurrencyEvent,
  profile: DocData | undefined,
  evidence: Map<string, DocData>,
  fallbackSessions: DocData[]
): { claimKey: string | null; extraClaimKey?: string; reason?: string } {
  const reject = (reason: string) => ({ claimKey: null, reason });
  const claim = (claimKey: string | null = null, extraClaimKey?: string) => ({ claimKey, extraClaimKey });
  if (ev.direction === "SPEND") {
    if (ev.sourceType === "LEGACY_SPEND") return ev.eventId === "legacy_spend_v21" && ev.sourceId === "v21"
      ? claim("legacy_spend_v21") : reject("Invalid legacy spending record.");
    return claim(["MASCOT_PURCHASE", "REWARD_PURCHASE"].includes(ev.sourceType) ? `unlock:${ev.sourceId}` : null);
  }
  if (ev.sourceType !== "LEGACY_BALANCE") {
    const utcDay = Math.floor(ev.createdAtMillis / 86_400_000);
    if (
      !Number.isSafeInteger(ev.epochDay) ||
      Math.abs(ev.epochDay - utcDay) > 1 ||
      ev.createdAtMillis > Date.now() + 86_400_000
    ) {
      return reject("Reward date did not match the saved activity.");
    }
  }
  let session: DocData | undefined;
  if (SESSION_EVIDENCE_SOURCES.has(ev.sourceType)) {
    const sessionPath = evidencePaths(ev).find((path) => path.startsWith("sessions/"));
    session = sessionPath ? evidence.get(sessionPath) : fallbackSessions.find((saved) => matchesSession(ev, saved));
    if (!session || !matchesSession(ev, session)) return reject("Reward did not match a backed-up session.");
  }
  switch (ev.sourceType) {
    case "SESSION": {
      const mascotId = String(ev.metadata.mascotId ?? "mascot_pip").trim();
      const unlocked = Array.isArray(profile?.unlockedRewardIds) ? (profile.unlockedRewardIds as unknown[]) : null;
      if (
        mascotId !== "mascot_pip" &&
        profile &&
        (!unlocked || !unlocked.includes(mascotId))
      ) {
        return reject("Session companion bonus did not match unlocked companions.");
      }
      const savedDuration = Number(session?.durationSeconds ?? 0);
      const elapsedSeconds = Number(ev.metadata.elapsedSeconds ?? 0);
      if (Number.isSafeInteger(savedDuration) && savedDuration > 0 && Math.abs(elapsedSeconds - savedDuration) > 10) {
        return reject("Session duration did not match backed-up activity.");
      }
      return claim(`session:${session?.timestampMillis}:${session?.mode}`);
    }
    case "QUEST_FIRST_CLEAR":
    case "QUEST_REPLAY": {
      const quest = evidence.get(`quests/${ev.sourceId}`);
      if (Number(quest?.starsEarned ?? 0) < 1) return reject("Quest clear did not match backed-up progress.");
      return claim(
        ev.sourceType === "QUEST_FIRST_CLEAR"
          ? `quest_first:${ev.sourceId}`
          : `quest_replay:${ev.sourceId}:${session?.timestampMillis}`
      );
    }
    case "BOT_DAILY_WIN":
      return claim(
        `bot_daily:${ev.epochDay}:${ev.sourceId}`,
        session?.timestampMillis ? `bot_repeat:${session.timestampMillis}` : undefined
      );
    case "BOT_REPEAT_WIN":
      return claim(`bot_repeat:${session?.timestampMillis}`);
    case "DAILY_CHALLENGE_MEDAL":
      return claim(`daily_medal:${ev.epochDay}:${ev.sourceId}`);
    case "DAILY_ARCADE_BONUS":
      return claim(`daily_arcade:${ev.epochDay}`);
    case "SPLIT_DUEL_BONUS":
      return Number(profile?.dailySplitDuelBonusEpochDay ?? 0) >= ev.epochDay
        ? claim(`split_duel:${ev.epochDay}`)
        : reject("Split Duel activity is missing from the backup.");
    case "HIGH_FIVE":
      return Number(profile?.lastMascotGiftDay ?? 0) >= ev.epochDay
        ? claim(`high_five:${ev.epochDay}`)
        : reject("The companion interaction is missing from the backup.");
    case "ONBOARDING_WELCOME":
      return profile?.onboardingCompleted === true ? claim("onboarding") : reject("Onboarding is incomplete.");
    case "STREAK_DAY": {
      if (!/^[1-7]$/.test(ev.sourceId)) return reject("Invalid streak calendar day.");
      const streak = Number(ev.metadata.streak);
      const day = Number(ev.sourceId);
      return Number.isSafeInteger(streak) &&
        streak > 0 &&
        streak <= Number(profile?.bestStreak ?? 0) &&
        ((streak - 1) % 7) + 1 === day &&
        Number(profile?.lastPlayedEpochDay ?? 0) >= ev.epochDay
        ? claim(`streak_day:${ev.epochDay}`)
        : reject("Streak reward did not match backed-up progress.");
    }
    case "STREAK_MILESTONE": {
      if (!/^(14|30|60|100)$/.test(ev.sourceId)) return reject("Invalid streak milestone.");
      const days = Number(ev.sourceId);
      return Number(profile?.bestStreak ?? 0) >= days
        ? claim(`streak_milestone:${days}`)
        : reject("The streak milestone has not been reached.");
    }
    case "LEVEL_UP":
    case "LEVEL_UP_BONUS": {
      if (!/^[1-9]\d{0,3}$/.test(ev.sourceId)) return reject("Invalid level-up value.");
      const level = Number(ev.sourceId);
      const steps = level - 1;
      const requiredXp = 120 * steps + 40 * steps * (steps - 1);
      if (Number(profile?.xp ?? 0) < requiredXp) return reject("The level reward did not match backed-up XP.");
      return claim(`${ev.sourceType === "LEVEL_UP" ? "level_up" : "level_gem"}:${level}`);
    }
    case "DAILY_MISSION":
    case "WEEKLY_MISSION": {
      const match = /^([DW])_(\d{1,6})_([123]_[a-z]+)$/.exec(ev.sourceId);
      const mission = evidence.get(`missions/${ev.sourceId}`);
      const group = ev.sourceType === "DAILY_MISSION" ? "D" : "W";
      const expectedPeriod = group === "D" ? ev.epochDay : Math.floor((ev.epochDay + 3) / 7);
      const missionPeriod = match ? Number(match[2]) : NaN;
      const periodMatches = match?.[2] === String(missionPeriod) && (missionPeriod === expectedPeriod || missionPeriod === expectedPeriod - 1);
      if (
        match?.[1] !== group ||
        !periodMatches ||
        mission?.claimed !== true ||
        Number(mission.currentCount) < (MISSION_TARGETS[`${group}:${match[3]}`] ?? Infinity)
      ) {
        return reject("Mission reward did not match completed progress.");
      }
      return claim(`mission:${ev.sourceId}`);
    }
    case "WEEKLY_ALL_MISSIONS_GEM": {
      if (!/^(0|[1-9]\d{0,5})$/.test(ev.sourceId)) return reject("Invalid weekly mission period.");
      const week = Math.floor((ev.epochDay + 3) / 7);
      const sourceWeek = Number(ev.sourceId);
      const weekMatches = Number.isInteger(sourceWeek) && (sourceWeek === week || sourceWeek === week - 1);
      const completed =
        weekMatches &&
        ["1_solve", "2_games", "3_quests"].every((mission) => {
          const saved = evidence.get(`missions/W_${sourceWeek}_${mission}`);
          return saved?.claimed === true && Number(saved.currentCount) >= MISSION_TARGETS[`W:${mission}`];
        });
      return completed
        ? claim(`weekly_all_missions:${sourceWeek}`)
        : reject("All three weekly missions must be completed.");
    }
    case "CHAPTER_CHEST": {
      const chapter = Number(ev.sourceId.slice("chest_c".length));
      const stars = evidencePaths(ev).reduce((total, path) => total + Number(evidence.get(path)?.starsEarned ?? 0), 0);
      const required = chapter <= 4 ? 8 : chapter === 20 ? 18 : 16;
      return stars >= required ? claim(`chapter_chest:${ev.sourceId}`) : reject("The chapter chest has insufficient stars.");
    }
    case "DAILY_MILESTONE_CHEST": {
      if (!/^[123]$/.test(ev.sourceId)) return reject("Invalid daily milestone chest tier.");
      const tier = Number(ev.sourceId);
      const mask = Number(profile?.dailyWorkoutStepsMask ?? 0);
      const steps = Number(Boolean(mask & 1)) + Number(Boolean(mask & 2)) + Number(Boolean(mask & 4));
      const completedMissions = (["1_solve", "2_accuracy", "3_game"] as const).filter((mission) => {
        const saved = evidence.get(`missions/D_${ev.epochDay}_${mission}`);
        return Number(saved?.currentCount ?? 0) >= MISSION_TARGETS[`D:${mission}`];
      }).length;
      const chestKey = `daily_milestone_${ev.epochDay}_${tier}`;
      const recordedInChests =
        Array.isArray(profile?.claimedChestIds) && profile.claimedChestIds.includes(chestKey);
      const matchingWorkoutDay = Number(profile?.dailyWorkoutEpochDay ?? 0) === ev.epochDay;
      const totalMilestones = Math.max(matchingWorkoutDay ? steps : 0, completedMissions);
      const chestEligible =
        totalMilestones >= tier ||
        (recordedInChests && !matchingWorkoutDay);
      return chestEligible
        ? claim(`daily_milestone:${ev.epochDay}:${tier}`)
        : reject("The daily milestone is incomplete.");
    }
    case "EXAM_LESSON_FIRST":
    case "EXAM_LESSON_REPLAY":
      return String(profile?.completedLessonIds ?? "").split(",").includes(ev.sourceId)
        ? claim(
            ev.sourceType === "EXAM_LESSON_FIRST"
              ? `exam_first:${ev.sourceId}`
              : `exam_replay:${ev.sourceId}:${ev.epochDay}`
          )
        : reject("The exam lesson is incomplete.");
    case "MISTAKE_MASTERY": {
      const mistake = ev.sourceIdHash && evidence.get(`mistakes/m_${ev.sourceIdHash.slice(0, 24)}`);
      return mistake && (mistake.mastered === true ||
        (mistake.masteryEarned === true && mistake.expression === ev.sourceId))
        ? claim(`mastery:${ev.sourceIdHash}`)
        : reject("Mistake mastery did not match the backed-up record.");
    }
    case "TRAINING_BONUS": {
      const solvedCount = Number(ev.metadata.solvedCount);
      const stepBit = Number(ev.metadata.workoutStepBit ?? 0);
      if (
        !Number.isSafeInteger(solvedCount) ||
        solvedCount <= 0 ||
        solvedCount > 600 ||
        Number(profile?.totalSolved ?? 0) < solvedCount
      ) {
        return reject("Training reward did not match backed-up practice.");
      }
      return stepBit === 3 ? claim(`training_warmup:${ev.epochDay}`) : claim();
    }
    case "LEGACY_BALANCE":
      return ev.eventId === "wallet_legacy_v21" && ev.sourceId === "v21"
        ? claim("legacy_wallet_v21") : reject("Invalid legacy transfer record.");
    default:
      return claim();
  }
}

export function evaluateIncomingEvent(ev: IncomingCurrencyEvent, testerRate?: number, permitted=false): EvaluatedEvent {
  if (!permitted && ev.direction === "SPEND" && (
    (ev.sourceType === "MASCOT_PURCHASE" && previewMascots.has(ev.sourceId)) ||
    (ev.sourceType === "REWARD_PURCHASE" && previewGear.has(ev.sourceId))
  )) {
    return { valid: false, heldReason: "This event is not available.", serverCoins: 0, serverGems: 0 };
  }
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
        if (testerRate !== undefined && mascotId.startsWith("mascot_dev_")) {
          coins = Math.round(coins * testerRate);
        } else if (mascotId === "mascot_mochi" && maxCombo >= 5) {
          coins = Math.round(coins * 1.15);
        } else if (mascotId === "mascot_astro" && mode === "QUEST") {
          coins = Math.round(coins * 1.15);
        } else if (mascotId === "mascot_bloop" && mode.startsWith("ARCADE_")) {
          coins = Math.round(coins * 1.2);
        } else if (
          mascotId === "mascot_frost_queen" ||
          mascotId === "mascot_freya" || mascotId === "mascot_aurelia" ||
          mascotId === "mascot_rei" || mascotId === "mascot_vespa" ||
          mascotId === "mascot_cinderella" ||
          mascotId === "mascot_wukong" ||
          mascotId === "mascot_akari" ||
          mascotId === "mascot_rio"
        ) {
          coins = Math.round(coins * 1.25);
        }
        return { valid: true, serverCoins: Math.max(0, Math.min(2500, coins)), serverGems: 0 };
      }
      case "QUEST_FIRST_CLEAR": {
        const expected = questFirstClearCoins(ev.sourceId);
        if (expected === null) {
          return { valid: false, heldReason: `Unknown quest stage "${ev.sourceId}".`, serverCoins: 0, serverGems: 0 };
        }
        return { valid: true, serverCoins: expected, serverGems: 0 };
      }
      case "QUEST_REPLAY": {
        const base = questFirstClearCoins(ev.sourceId);
        if (base === null) {
          return { valid: false, heldReason: `Unknown quest replay stage "${ev.sourceId}".`, serverCoins: 0, serverGems: 0 };
        }
        return { valid: true, serverCoins: Math.max(10, Math.min(45, Math.floor(base / 5))), serverGems: 0 };
      }
      case "BOT_DAILY_WIN": {
        const c = Object.hasOwn(BOT_REWARD_COINS, ev.sourceId) ? BOT_REWARD_COINS[ev.sourceId] : undefined;
        return c === undefined
          ? { valid: false, heldReason: `Unknown bot opponent "${ev.sourceId}".`, serverCoins: 0, serverGems: 0 }
          : { valid: true, serverCoins: c, serverGems: 0 };
      }
      case "BOT_REPEAT_WIN": {
        const base = Object.hasOwn(BOT_REWARD_COINS, ev.sourceId) ? BOT_REWARD_COINS[ev.sourceId] : undefined;
        return base === undefined
          ? { valid: false, heldReason: `Unknown bot opponent "${ev.sourceId}".`, serverCoins: 0, serverGems: 0 }
          : { valid: true, serverCoins: Math.max(8, Math.round(base * 0.2)), serverGems: 0 };
      }
      case "DAILY_CHALLENGE_MEDAL": {
        const bonus = Object.hasOwn(DAILY_MEDAL_BONUSES, ev.sourceId) ? DAILY_MEDAL_BONUSES[ev.sourceId] : undefined;
        return bonus === undefined
          ? { valid: false, heldReason: "Unknown daily challenge medal.", serverCoins: 0, serverGems: 0 }
          : { valid: true, serverCoins: bonus, serverGems: 0 };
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
        const reward = STREAK_DAY_REWARDS[Number(ev.sourceId)];
        return reward
          ? { valid: true, serverCoins: reward.coins, serverGems: reward.gems }
          : { valid: false, heldReason: "Invalid streak calendar day.", serverCoins: 0, serverGems: 0 };
      }
      case "STREAK_MILESTONE": {
        const gems = STREAK_MILESTONES[Number(ev.sourceId)];
        return gems
          ? { valid: true, serverCoins: 0, serverGems: gems }
          : { valid: false, heldReason: "Invalid streak milestone.", serverCoins: 0, serverGems: 0 };
      }
      case "LEVEL_UP": {
        const lv = Number(ev.sourceId);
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
        const lv = Number(ev.sourceId);
        if (!Number.isInteger(lv) || lv < 5 || lv > 1000 || lv % 5 !== 0) {
          return { valid: false, heldReason: "Invalid 5-level gem milestone.", serverCoins: 0, serverGems: 0 };
        }
        return { valid: true, serverCoins: 0, serverGems: 10, extraClaimKey: `level_five_gem:${lv}` };
      }
      case "DAILY_MISSION":
      case "WEEKLY_MISSION": {
        const match = /^([DW])_\d{1,6}_([123]_[a-z]+)$/.exec(ev.sourceId);
        const rewardKey = match ? match[2] + (match[1] === "W" && match[2] === "1_solve" ? "_w" : "") : "";
        const coins = MISSION_REWARDS[rewardKey];
        return coins > 0
          ? { valid: true, serverCoins: coins, serverGems: 0 }
          : { valid: false, heldReason: "Unknown mission reward type.", serverCoins: 0, serverGems: 0 };
      }
      case "WEEKLY_ALL_MISSIONS_GEM":
        return { valid: true, serverCoins: 0, serverGems: 10 };
      case "CHAPTER_CHEST": {
        const ch = Object.hasOwn(CHAPTER_CHESTS, ev.sourceId) ? CHAPTER_CHESTS[ev.sourceId] : undefined;
        return ch
          ? { valid: true, serverCoins: ch.coins, serverGems: ch.gems }
          : { valid: false, heldReason: `Unknown chest "${ev.sourceId}".`, serverCoins: 0, serverGems: 0 };
      }
      case "EXAM_LESSON_FIRST": {
        const c = Object.hasOwn(EXAM_LESSON_COINS, ev.sourceId) ? EXAM_LESSON_COINS[ev.sourceId] : undefined;
        return c === undefined
          ? { valid: false, heldReason: `Unknown exam lesson "${ev.sourceId}".`, serverCoins: 0, serverGems: 0 }
          : { valid: true, serverCoins: c, serverGems: 0 };
      }
      case "EXAM_LESSON_REPLAY":
        return Object.hasOwn(EXAM_LESSON_COINS, ev.sourceId)
          ? { valid: true, serverCoins: 15, serverGems: 0 }
          : { valid: false, heldReason: `Unknown exam lesson "${ev.sourceId}".`, serverCoins: 0, serverGems: 0 };
      case "DAILY_MILESTONE_CHEST": {
        const c = DAILY_MILESTONE_CHESTS[Number(ev.sourceId)];
        return c
          ? { valid: true, serverCoins: c, serverGems: 0 }
          : { valid: false, heldReason: "Invalid daily milestone chest tier.", serverCoins: 0, serverGems: 0 };
      }
      case "MISTAKE_MASTERY":
        return { valid: true, serverCoins: 10, serverGems: 0 };
      case "LEGACY_BALANCE":
        return { valid: true, serverCoins: 0, serverGems: 0 };
      case "TRAINING_BONUS": {
        const solvedCount = Number(m.solvedCount ?? 0);
        const stepBit = Number(m.workoutStepBit ?? 0);
        if (!Number.isInteger(solvedCount) || solvedCount < 1 || solvedCount > 600) {
          return { valid: false, heldReason: "Training bonus missed valid solved count.", serverCoins: 0, serverGems: 0 };
        }
        const maxCoins = stepBit === 3 ? Math.min(220, 80 + solvedCount) : Math.min(220, Math.max(50, solvedCount * 4));
        return ev.gemsDelta > 0 || ev.coinsDelta < 1 || ev.coinsDelta > maxCoins
          ? { valid: false, heldReason: "Training bonus exceeded valid range.", serverCoins: 0, serverGems: 0 }
          : { valid: true, serverCoins: Math.min(ev.coinsDelta, maxCoins), serverGems: 0 };
      }
      default:
        return { valid: false, heldReason: `Unrecognized currency earn source "${ev.sourceType}".`, serverCoins: 0, serverGems: 0 };
    }
  } else {
    switch (ev.sourceType) {
      case "LEGACY_SPEND":
        return { valid: true, serverCoins: 0, serverGems: 0 };
      case "MASCOT_PURCHASE": {
        const cost = Object.hasOwn(MASCOT_COSTS, ev.sourceId) ? MASCOT_COSTS[ev.sourceId] : undefined;
        return cost === undefined
          ? { valid: false, heldReason: `Unknown mascot "${ev.sourceId}".`, serverCoins: 0, serverGems: 0 }
          : { valid: true, serverCoins: cost, serverGems: 0 };
      }
      case "REWARD_PURCHASE": {
        if (ev.sourceId === "fx_frost_blizzard") {
          return { valid: false, heldReason: "Aurora Night is included with Freya.", serverCoins: 0, serverGems: 0 };
        }
        const cost = Object.hasOwn(REWARD_COSTS, ev.sourceId) ? REWARD_COSTS[ev.sourceId] : undefined;
        return cost
          ? { valid: true, serverCoins: cost.coins, serverGems: cost.gems }
          : { valid: false, heldReason: `Unknown store item "${ev.sourceId}".`, serverCoins: 0, serverGems: 0 };
      }
      case "STREAK_FREEZE_BUY":
        return { valid: true, serverCoins: STREAK_FREEZE_COST, serverGems: 0 };
      case "PRESTIGE_STAR_BUY":
        return { valid: true, serverCoins: PRESTIGE_STAR_COST, serverGems: 0 };
      default:
        return { valid: false, heldReason: `Unrecognized currency spend source "${ev.sourceType}".`, serverCoins: 0, serverGems: 0 };
    }
  }
}
