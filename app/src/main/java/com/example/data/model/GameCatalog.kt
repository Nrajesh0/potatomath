package com.example.data.model

import com.example.BuildConfig
import kotlin.math.roundToInt

object GameCatalog {
    // Keep these limits aligned with Worker catalog.evaluateIncomingEvent.
    const val MAX_TRAINING_SOLVES = 600
    const val MAX_REWARDED_LEVEL = 1000

    fun trainingCoins(requested: Int, solved: Int, warmup: Boolean): Int {
        if (solved !in 1..MAX_TRAINING_SOLVES) return 0
        val limit = if (warmup) 80 + solved else maxOf(50, solved * 4)
        return requested.coerceIn(0, minOf(220, limit))
    }


    val unreleasedCompanionsEnabled: Boolean get() = BuildConfig.DEVELOPER_FEATURES

    fun isDeveloperGear(id: String): Boolean = id.substringBefore('_') in
        setOf("hat", "theme", "fx", "color", "title") && id.substringAfter('_').startsWith("dev_")

    fun isDeveloperMascot(id: String): Boolean = id.startsWith("mascot_dev_") || isPreviewMascot(id)

    fun isPreviewMascot(id: String): Boolean =
        id == AURELIA_MASCOT_ID || id == CINDERELLA_MASCOT_ID || id == WUKONG_MASCOT_ID || id == AKARI_MASCOT_ID || id == RIO_MASCOT_ID

    // Zero-priced preview inventory must never become a public offer.
    internal fun requiresKit(id: String) =
        id.startsWith("mascot_dev_") || BuildConfig.DEVELOPER_FEATURES && (id == RIO_MASCOT_ID || id == AKARI_MASCOT_ID)

    fun isMascotEnabled(id: String): Boolean =
        unreleasedCompanionsEnabled || !id.startsWith("mascot_dev_")

    const val FROST_QUEEN_MASCOT_ID = "mascot_frost_queen"
    const val CINDERELLA_MASCOT_ID = "mascot_cinderella"
    const val AURELIA_MASCOT_ID = "mascot_aurelia"
    const val RUNE_MASCOT_ID = "mascot_dev_rune"
    const val RUNE_NIGHT = "theme_dev_rune_night"
    const val RUNE_DAWN = "theme_dev_rune_dawn"
    val REI_MASCOT_ID = if (BuildConfig.DEVELOPER_FEATURES) "mascot_dev_rei" else "mascot_rei"
    val REI_NIGHT = if (BuildConfig.DEVELOPER_FEATURES) "theme_dev_rei_night" else "theme_rei_night"
    val REI_DAWN = if (BuildConfig.DEVELOPER_FEATURES) "theme_dev_rei_dawn" else "theme_rei_dawn"
    val VESPA_MASCOT_ID = if (BuildConfig.DEVELOPER_FEATURES) "mascot_dev_vespa" else "mascot_vespa"
    val VESPA_NIGHT = if (BuildConfig.DEVELOPER_FEATURES) "theme_dev_vespa_night" else "theme_vespa_night"
    val VESPA_DAWN = if (BuildConfig.DEVELOPER_FEATURES) "theme_dev_vespa_dawn" else "theme_vespa_dawn"
    const val RIO_MASCOT_ID = "mascot_rio"
    const val LIMITED_6_PROMO_CODE = "GETLIMITED6"
    const val UNHIDE_LIMITED_6_MARKER = "secret_unhide_limited_6"
    const val RIO_NIGHT = "theme_rio_night"
    const val RIO_DAWN = "theme_rio_dawn"
    @Volatile internal var rioUnhiddenByCode = false
    val isRioEventActive get() = unreleasedCompanionsEnabled && rioUnhiddenByCode

    const val AKARI_MASCOT_ID = "mascot_akari"
    internal fun normalizeDeveloperCode(raw: String): String =
        raw.filterNot { it.isWhitespace() || it.category == CharCategory.FORMAT }.uppercase()

    const val LIMITED_5_PROMO_CODE = "GETLIMITED5"
    const val UNHIDE_LIMITED_5_MARKER = "secret_unhide_limited_5"
    const val AKARI_NIGHT = "theme_akari_night"
    const val AKARI_DAWN = "theme_akari_dawn"
    @Volatile internal var akariUnhiddenByCode = false
    val isAkariEventActive get() = unreleasedCompanionsEnabled && akariUnhiddenByCode

    const val WUKONG_MASCOT_ID = "mascot_wukong"

    // Feature toggles for Limited #2 (Aurelia) and Limited #3 (Ella)
    // Aurelia runs Dec 15 at 8:00 AM through Jan 15 (3 launch pop-ups max, hidden once owned).
    const val SHOW_AURELIA_EVENT = false
    const val AURELIA_ENFORCE_SCHEDULE_DATES = true
    const val AURELIA_EVENT_START_MONTH = 12
    const val AURELIA_EVENT_START_DAY = 15
    const val AURELIA_EVENT_START_HOUR = 8
    const val AURELIA_EVENT_END_MONTH = 1
    const val AURELIA_EVENT_END_DAY = 15
    const val AURELIA_EVENT_DATE_LABEL = "DEC 15 – JAN 15"
    const val AURELIA_EVENT_DURATION_DAYS = 31
    const val AURELIA_PROMO_MAX_POPUPS = 3
    const val SHOW_CINDERELLA_EVENT = false
    const val SHOW_WUKONG_EVENT = false

    const val FROST_EVENT_DURATION_DAYS = 30
    const val FROST_PROMO_MAX_POPUPS = 3
    const val FROST_PROMO_CODE = "GETFREYA"
    const val LIMITED_2_PROMO_CODE = "GETLIMITED2"
    const val LIMITED_3_PROMO_CODE = "GETLIMITED3"
    const val LIMITED_4_PROMO_CODE = "GETLIMITED4"
    const val UNHIDE_LIMITED_2_MARKER = "secret_unhide_limited_2"
    const val UNHIDE_LIMITED_3_MARKER = "secret_unhide_limited_3"
    const val UNHIDE_LIMITED_4_MARKER = "secret_unhide_limited_4"

    @Volatile
    var aureliaUnhiddenByCode: Boolean = false

    @Volatile
    var cinderellaUnhiddenByCode: Boolean = false

    @Volatile
    var wukongUnhiddenByCode: Boolean = false

    @Volatile
    var overrideCalendarForTesting: Triple<Int, Int, Int>? = null

    val isAureliaEventActive: Boolean
        get() = unreleasedCompanionsEnabled && (SHOW_AURELIA_EVENT || aureliaUnhiddenByCode)

    val isCinderellaEventActive: Boolean
        get() = unreleasedCompanionsEnabled && (SHOW_CINDERELLA_EVENT || cinderellaUnhiddenByCode)

    val isWukongEventActive: Boolean
        get() = unreleasedCompanionsEnabled && (SHOW_WUKONG_EVENT || wukongUnhiddenByCode)

    fun resetHiddenEventOverridesForTesting() {
        aureliaUnhiddenByCode = false
        cinderellaUnhiddenByCode = false
        rioUnhiddenByCode = false
        akariUnhiddenByCode = false
        wukongUnhiddenByCode = false
        overrideCalendarForTesting = null
    }
    const val DEFAULT_THEME_ID = "theme_default"
    const val FROST_THEME_BOREALIS_ID = "fx_frost_blizzard"
    const val FROST_THEME_GLACIER_ID = "fx_glacier_palace"
    const val AURELIA_THEME_LANTERN_NIGHT_ID = "fx_sky_lanterns"
    const val AURELIA_THEME_SUNDROP_BLOOM_ID = "fx_sundrop_bloom"
    const val CINDERELLA_THEME_MIDNIGHT_BALL_ID = "theme_midnight_ball"
    const val CINDERELLA_THEME_GLASS_SLIPPER_ID = "theme_glass_slipper"
    const val WUKONG_THEME_HEAVEN_HAVOC_ID = "theme_wukong_heaven"
    const val WUKONG_THEME_HUAGUOSHAN_ID = "theme_wukong_huaguoshan"
    val frostThemeIds: List<String> = listOf(FROST_THEME_BOREALIS_ID, FROST_THEME_GLACIER_ID)
    val frostGiftThemeIds: List<String> = listOf(FROST_THEME_BOREALIS_ID)
    val aureliaThemeIds: List<String> = listOf(AURELIA_THEME_LANTERN_NIGHT_ID, AURELIA_THEME_SUNDROP_BLOOM_ID)
    val cinderellaThemeIds: List<String> = listOf(CINDERELLA_THEME_MIDNIGHT_BALL_ID, CINDERELLA_THEME_GLASS_SLIPPER_ID)
    val wukongThemeIds: List<String> = listOf(WUKONG_THEME_HEAVEN_HAVOC_ID, WUKONG_THEME_HUAGUOSHAN_ID)

    fun themeIdsForMascot(mascotId: String): List<String> = when (mascotId) {
        FROST_QUEEN_MASCOT_ID -> frostThemeIds
        AURELIA_MASCOT_ID -> aureliaThemeIds
        CINDERELLA_MASCOT_ID -> cinderellaThemeIds
        RUNE_MASCOT_ID -> listOf(RUNE_NIGHT, RUNE_DAWN)
        REI_MASCOT_ID -> listOf(REI_NIGHT, REI_DAWN)
        VESPA_MASCOT_ID -> listOf(VESPA_NIGHT, VESPA_DAWN)
        RIO_MASCOT_ID -> listOf(RIO_NIGHT, RIO_DAWN)
        AKARI_MASCOT_ID -> listOf(AKARI_NIGHT, AKARI_DAWN)
        WUKONG_MASCOT_ID -> wukongThemeIds
        else -> emptyList()
    }

    /** Only Freya's Aurora Night UI theme is included as a free launch gift; all other companion themes cost Spark Gems. */
    fun giftThemeIdsForMascot(mascotId: String): List<String> = when (mascotId) {
        FROST_QUEEN_MASCOT_ID -> frostGiftThemeIds
        else -> emptyList()
    }

    val fullAppThemeRewardIds: Set<String> = setOf(
        FROST_THEME_BOREALIS_ID,
        FROST_THEME_GLACIER_ID,
        CINDERELLA_THEME_MIDNIGHT_BALL_ID,
        CINDERELLA_THEME_GLASS_SLIPPER_ID,
        AURELIA_THEME_LANTERN_NIGHT_ID,
        AURELIA_THEME_SUNDROP_BLOOM_ID,
        WUKONG_THEME_HEAVEN_HAVOC_ID,
        WUKONG_THEME_HUAGUOSHAN_ID
    ) + themeIdsForMascot(AKARI_MASCOT_ID) + themeIdsForMascot(RIO_MASCOT_ID) + themeIdsForMascot(REI_MASCOT_ID) + themeIdsForMascot(VESPA_MASCOT_ID) +
        (if (BuildConfig.DEVELOPER_FEATURES) themeIdsForMascot(RUNE_MASCOT_ID) else emptyList())

    val timedDurationsSeconds = listOf(60, 120, 300) // 1 min, 2 min, 5 min

    val mascots: List<MascotDefinition> get() {
        if (BuildConfig.DEVELOPER_FEATURES) return installed
        val config = CompanionFeed.current.value
        return installed.map { mascot ->
            config.rows[mascot.id]?.let { mascot.copy(costCoins = it.price) } ?: mascot
        }
    }

    private val installed: List<MascotDefinition> = listOf(
        MascotDefinition(
            // Keep the original ID for saved profiles, coat ownership, and cloud sync.
            id = "mascot_pip",
            name = "Rook",
            speciesLabel = "Spark Raccoon",
            personality = "Quick-thinking raccoon with a plan for every sprint",
            perkLabel = "+10% Sprint XP",
            costCoins = 0,
            defaultColorHex = 0xFF8B879E,
            accentHex = 0xFF7895FF
        ),
        MascotDefinition(
            id = "mascot_mochi",
            name = "Mochi",
            speciesLabel = "Cloud Bunny",
            personality = "Warm, dreamy cheerleader who celebrates every combo",
            perkLabel = "+15% Combo Coins",
            costCoins = 500,
            defaultColorHex = 0xFFF9A8D4,
            accentHex = 0xFFEC4899
        ),
        MascotDefinition(
            id = "mascot_kibo",
            name = "Kibo",
            speciesLabel = "Scholar Owl",
            personality = "Cool, analytical tactician obsessed with clean patterns",
            perkLabel = "+20% Squares XP",
            costCoins = 1200,
            defaultColorHex = 0xFF38BDF8,
            accentHex = 0xFF0284C7
        ),
        MascotDefinition(
            id = "mascot_astro",
            name = "Lumi",
            speciesLabel = "Starlight Axolotl",
            personality = "Neon bioluminescent axolotl radiating effortless main-character energy",
            perkLabel = "+15% Quest Coins",
            costCoins = 2200,
            defaultColorHex = 0xFFFF7EB6,
            accentHex = 0xFFEC4899
        ),
        MascotDefinition(
            id = "mascot_bloop",
            name = "Byte",
            speciesLabel = "8-Bit Bot",
            personality = "Chaotic retro arcade glitch-hunter chasing top scores",
            perkLabel = "+20% Arcade Coins",
            costCoins = 3500,
            defaultColorHex = 0xFF06B6D4,
            accentHex = 0xFF0891B2
        ),
        MascotDefinition(
            id = FROST_QUEEN_MASCOT_ID,
            name = "Freya",
            speciesLabel = "Lunar Rider",
            personality = "A moonboard pilot who races the aurora with Orbit, her snowy owl",
            perkLabel = "+25% All Rewards",
            costCoins = 6000,
            defaultColorHex = 0xFF14B8A6,
            accentHex = 0xFF38BDF8,
            isLimitedTime = true,
            limitedDurationDays = FROST_EVENT_DURATION_DAYS,
            limitedTagline = "30-Day Limited Event · Keep Forever Once Unlocked"
        ),
        MascotDefinition(
            id = CINDERELLA_MASCOT_ID,
            name = "Ella",
            speciesLabel = "Starlight Weaver",
            personality = "Graceful stargazer who weaves golden constellations, shooting comets & lunar crescents",
            perkLabel = "+25% All Rewards",
            costCoins = 5500,
            defaultColorHex = 0xFF818CF8,
            accentHex = 0xFF6366F1,
            isLimitedTime = true,
            limitedDurationDays = FROST_EVENT_DURATION_DAYS,
            limitedTagline = "30-Day Limited Event · Keep Forever Once Unlocked"
        ),
        MascotDefinition(
            id = AURELIA_MASCOT_ID,
            name = "Aurelia",
            speciesLabel = "Solstice Blossom",
            personality = "Radiant sunlit weaver who summons glowing golden butterflies & blooming sun-lotus flowers with her tiny crowned sunfinch",
            perkLabel = "+25% All Rewards",
            costCoins = 5500,
            defaultColorHex = 0xFFD97706,
            accentHex = 0xFFF59E0B,
            isLimitedTime = true,
            limitedDurationDays = AURELIA_EVENT_DURATION_DAYS,
            limitedTagline = "Dec 15 – Jan 15 Limited Event · Keep Forever Once Unlocked",
            isTrial = false,
            trialTagline = ""
        ),
        MascotDefinition(
            id = WUKONG_MASCOT_ID,
            name = "Wukong",
            speciesLabel = "Great Sage Monkey King",
            personality = "Bold, sharp-witted Monkey King surfing a golden Somersault Cloud with the legendary Ruyi Jingu Bang",
            perkLabel = "+25% All Rewards",
            costCoins = 5500,
            defaultColorHex = 0xFFF59E0B,
            accentHex = 0xFFDC2626,
            isLimitedTime = true,
            limitedDurationDays = FROST_EVENT_DURATION_DAYS,
            limitedTagline = "30-Day Limited Event · Keep Forever Once Unlocked"
        )
    ) + (if (BuildConfig.DEVELOPER_FEATURES) listOf(
        MascotDefinition(
            id = RUNE_MASCOT_ID,
            name = "Rune",
            speciesLabel = "The Shadow Keeper",
            personality = "He hides in his sleeves until someone needs protecting.",
            perkLabel = "Session coins · Tester kit",
            costCoins = 0,
            defaultColorHex = 0xFF573174,
            accentHex = 0xFFD1A6FF,
            isLimitedTime = true,
            limitedTagline = "Howling Moon · Rune & the Wisps"
        ),
    ) else emptyList()) + listOf(
        MascotDefinition(
            id = REI_MASCOT_ID,
            name = "Rei",
            speciesLabel = "The Cosmic Anomaly",
            personality = "He could rewrite the universe. He’d rather take a nap.",
            perkLabel = "Session coins · Tester kit",
            costCoins = 0,
            defaultColorHex = 0xFF283757,
            accentHex = 0xFF59FFD9,
            isLimitedTime = true,
            limitedTagline = "Event Horizon · Rei & Dot"
        ),
        MascotDefinition(
            id = VESPA_MASCOT_ID,
            name = "Vespa",
            speciesLabel = "Circuit racer",
            personality = "Vespa reads the corners. Zip counts the laps and sneaks in a victory dance.",
            perkLabel = "Session coins · Tester kit",
            costCoins = 0,
            defaultColorHex = 0xFFFF188A,
            accentHex = 0xFF59FFD9,
            isLimitedTime = true,
            limitedTagline = "Night Circuit · Vespa & Zip"
        ),
        MascotDefinition(
            id = RIO_MASCOT_ID,
            name = "Rio",
            speciesLabel = "Neon skater",
            personality = "Rio paints the rooftops on eight wheels. Cap always gets the last splash.",
            perkLabel = "+25% Session XP & Coins",
            costCoins = 0,
            defaultColorHex = 0xFF2549CE,
            accentHex = 0xFF13E7FC,
            isLimitedTime = true,
            limitedTagline = "Neon Overpass · Rooftop Rider"
        ),
        MascotDefinition(
            id = AKARI_MASCOT_ID,
            name = "Akari",
            speciesLabel = "Nine-tailed fox",
            personality = "At dusk she catches lost wishes in cherry petals and lights their way home.",
            perkLabel = "+25% Session XP & Coins",
            costCoins = 0,
            defaultColorHex = 0xFFDB1634,
            accentHex = 0xFFFF9268,
            isLimitedTime = true,
            limitedTagline = "Lantern Festival · Keeper of Wishes"
        )
    ).map { if (BuildConfig.DEVELOPER_FEATURES) it else it.copy(costCoins = 5500, perkLabel = "+25% Session XP & Coins") }

    val bots: List<BotOpponent> = listOf(
        BotOpponent(
            id = "bot_beeper",
            name = "Beeper",
            title = "Rookie Spark",
            tagline = "Steady warm-up bot. Great for building rhythm!",
            elo = 800,
            difficulty = Difficulty.EASY,
            durationSeconds = 60,
            avgSecondsPerQuestion = 4.6,
            varianceSeconds = 1.1,
            accuracyRate = 0.88,
            rewardCoins = 35,
            rewardXp = 70,
            badgeSymbol = "B1",
            accentHex = 0xFF18B86A,
            playStyle = BotPlayStyle.STEADY
        ),
        BotOpponent(
            id = "bot_zappy",
            name = "Zappy",
            title = "Bolt Runner",
            tagline = "Sprints blazing fast early, then slips under fatigue.",
            elo = 1100,
            difficulty = Difficulty.EASY,
            durationSeconds = 90,
            avgSecondsPerQuestion = 3.5,
            varianceSeconds = 0.9,
            accuracyRate = 0.91,
            rewardCoins = 50,
            rewardXp = 100,
            badgeSymbol = "Z2",
            accentHex = 0xFF0EA5E9,
            playStyle = BotPlayStyle.FAST_OPENER
        ),
        BotOpponent(
            id = "bot_prism",
            name = "Prism-7",
            title = "Grid Tactician",
            tagline = "Strikes in sharp 3-question bursts with calm resets.",
            elo = 1400,
            difficulty = Difficulty.MEDIUM,
            durationSeconds = 120,
            avgSecondsPerQuestion = 3.1,
            varianceSeconds = 0.7,
            accuracyRate = 0.93,
            rewardCoins = 75,
            rewardXp = 145,
            badgeSymbol = "P7",
            accentHex = 0xFF6366F1,
            playStyle = BotPlayStyle.BURST_WAVE
        ),
        BotOpponent(
            id = "bot_nova",
            name = "Nova Core",
            title = "Turbo Solver",
            tagline = "Ignites Overdrive in the final 30 seconds. Hold your combo!",
            elo = 1750,
            difficulty = Difficulty.HARD,
            durationSeconds = 120,
            avgSecondsPerQuestion = 2.7,
            varianceSeconds = 0.6,
            accuracyRate = 0.94,
            rewardCoins = 100,
            rewardXp = 210,
            badgeSymbol = "NC",
            accentHex = 0xFFF59E0B,
            playStyle = BotPlayStyle.LATE_SURGE
        ),
        BotOpponent(
            id = "bot_cipher",
            name = "Cipher X",
            title = "Speed Architect",
            tagline = "Ice-cold mental sniper with near-zero misses.",
            elo = 2100,
            difficulty = Difficulty.HARD,
            durationSeconds = 120,
            avgSecondsPerQuestion = 2.25,
            varianceSeconds = 0.45,
            accuracyRate = 0.96,
            rewardCoins = 130,
            rewardXp = 290,
            badgeSymbol = "CX",
            accentHex = 0xFFEF4444,
            playStyle = BotPlayStyle.PRECISION
        ),
        BotOpponent(
            id = "bot_quantum",
            name = "Quantum Apex",
            title = "Grandmaster AI",
            tagline = "Adapts live and overclocks whenever you take the lead.",
            elo = 2450,
            difficulty = Difficulty.EXPERT,
            durationSeconds = 120,
            avgSecondsPerQuestion = 1.9,
            varianceSeconds = 0.35,
            accuracyRate = 0.97,
            rewardCoins = 165,
            rewardXp = 420,
            badgeSymbol = "QA",
            accentHex = 0xFFD97706,
            playStyle = BotPlayStyle.ADAPTIVE_BOSS
        )
    )

    val questNodes: List<QuestNode> get() = QuestCampaignCatalog.nodes
    val activeQuestNodes: List<QuestNode> get() = QuestCampaignCatalog.activeNodes

    val chapterChests: List<ChapterChest> get() = QuestCampaignCatalog.chests
    val activeChapterChests: List<ChapterChest> get() = QuestCampaignCatalog.activeChests

    val rewards: List<RewardItem> = listOf(
        // Universal + Mascot-Exclusive Hats (Balanced for 5-6 week progression)
        RewardItem("hat_none", "Classic Crest", "Natural signature mascot look", RewardCategory.HAT, 0, 0xFF18B86A, "sprout"),
        RewardItem("hat_headphones", "Focus Pods", "Crisp studio headphones for deep flow", RewardCategory.HAT, 150, 0xFF6366F1, "headphones"),
        RewardItem("hat_beanie", "Cozy Beanie", "Soft coral knit beanie with pom-pom", RewardCategory.HAT, 280, 0xFFF43F5E, "beanie"),
        RewardItem("hat_visor", "Sky Speed Visor", "Sleek sky-blue speed visor", RewardCategory.HAT, 450, 0xFF0EA5E9, "visor"),
        RewardItem("hat_halo", "Solar Halo", "Floating golden streak halo", RewardCategory.HAT, 720, 0xFFF59E0B, "halo"),
        RewardItem("hat_crown", "Royal Crown", "Grandmaster jeweled golden crown", RewardCategory.HAT, 1200, 0xFFEAB308, "crown"),
        // Mascot-exclusive hats
        RewardItem("hat_mochi_bow", "Sakura Ribbon", "Mochi Exclusive · Pastel ribbon bow", RewardCategory.HAT, 380, 0xFFEC4899, "bow", exclusiveMascotId = "mascot_mochi"),
        RewardItem("hat_kibo_wizard", "Star Wizard Hat", "Kibo Exclusive · Enchanted scholar cap", RewardCategory.HAT, 650, 0xFF4F46E5, "wizard", exclusiveMascotId = "mascot_kibo"),
        RewardItem("hat_astro_supernova", "Cyber Pearl Halo", "Lumi Exclusive · Iridescent Y2K bubble crown", RewardCategory.HAT, 750, 0xFFEC4899, "supernova", exclusiveMascotId = "mascot_astro"),
        RewardItem("hat_bloop_tiara", "Pixel Crown", "Byte Exclusive · 8-bit golden arcade crown", RewardCategory.HAT, 950, 0xFF0891B2, "tiara", exclusiveMascotId = "mascot_bloop"),
        RewardItem("hat_frost_tiara", "Prism Crown", "Freya Exclusive · Faceted iridescent crown with hovering diamond prism", RewardCategory.HAT, 1800, 0xFF38BDF8, "frost_tiara", exclusiveMascotId = FROST_QUEEN_MASCOT_ID),
        RewardItem("hat_frost_veil_crown", "Borealis Halo", "Freya Exclusive · Orbiting crystal prisms & glowing aurora light ribbon", RewardCategory.HAT, 950, 0xFF7DD3FC, "frost_veil_crown", exclusiveMascotId = FROST_QUEEN_MASCOT_ID),
        RewardItem("hat_glass_tiara", "Crescent Tiara", "Ella Exclusive · Sculpted golden crescent-moon tiara with starlight gem", RewardCategory.HAT, 1400, 0xFF60A5FA, "glass_tiara", exclusiveMascotId = CINDERELLA_MASCOT_ID),
        RewardItem("hat_bibbidi_fascinator", "Nebula Halo", "Ella Exclusive · Orbiting stardust ribbon & celestial crescent crest", RewardCategory.HAT, 850, 0xFFFDE68A, "bibbidi_bow", exclusiveMascotId = CINDERELLA_MASCOT_ID),
        RewardItem("hat_sun_diadem", "Solstice Crown", "Aurelia Exclusive · Golden filigree sunburst crown with blooming lotus gem", RewardCategory.HAT, 1400, 0xFFFBBF24, "sun_diadem", exclusiveMascotId = AURELIA_MASCOT_ID),
        RewardItem("hat_floral_braid_crown", "Blossom Wreath", "Aurelia Exclusive · Woven sunlit meadow flowers & fluttering golden butterfly", RewardCategory.HAT, 650, 0xFFC084FC, "floral_crown", exclusiveMascotId = AURELIA_MASCOT_ID),
        RewardItem("hat_pascal_pal", "Sunfinch Pal", "Aurelia Exclusive · Tiny crowned golden sunfinch perched on her hair", RewardCategory.HAT, 980, 0xFFF59E0B, "pascal_pal", exclusiveMascotId = AURELIA_MASCOT_ID),
        RewardItem("hat_phoenix_crown", "Phoenix-Feather Crown", "Wukong Exclusive · Purple-gold Fengchi Zijinguan crown with twin sweeping crimson phoenix plumes", RewardCategory.HAT, 1400, 0xFFDC2626, "phoenix_crown", exclusiveMascotId = WUKONG_MASCOT_ID),
        RewardItem("hat_sage_headband", "Golden Fillet", "Wukong Exclusive · Radiant engraved Jingu'er headband with blazing ember crest", RewardCategory.HAT, 850, 0xFFF59E0B, "sage_headband", exclusiveMascotId = WUKONG_MASCOT_ID),

        // Live Animated Canvas FX around your Mascot!
        RewardItem("fx_none", "Clean Minimal", "Zero distraction pure canvas", RewardCategory.FX, 0, 0xFF94A3B8, "none"),
        RewardItem("fx_sparkles", "Soft Sparkles", "Gentle twinkling pastel stars", RewardCategory.FX, 280, 0xFFF59E0B, "sparkles"),
        RewardItem("fx_bubbles", "Floating Bubbles", "Dreamy rising pastel bubbles", RewardCategory.FX, 480, 0xFF38BDF8, "bubbles"),
        RewardItem("fx_orbit", "Starlight Orbit", "Twin planets orbiting your mascot", RewardCategory.FX, 780, 0xFF6366F1, "orbit"),
        RewardItem("fx_lightning", "Volt Surge", "High-speed golden sparks pulsing", RewardCategory.FX, 1150, 0xFF18B86A, "lightning"),
        RewardItem("fx_aurora", "Aurora Ring", "Prismatic rotating grandmaster halo", RewardCategory.FX, 1850, 0xFFEC4899, "aurora"),
        RewardItem("fx_borealis_flurry", "Aurora Ribbons", "Freya Exclusive · Undulating northern-lights ribbons & drifting light prisms", RewardCategory.FX, 900, 0xFF67E8F9, "borealis_flurry", exclusiveMascotId = FROST_QUEEN_MASCOT_ID),
        RewardItem("fx_glacier_prisms", "Prism Resonance", "Freya Exclusive · Orbiting diamond prisms & refracting spectrum halo", RewardCategory.FX, 1250, 0xFF38BDF8, "glacier_prisms", exclusiveMascotId = FROST_QUEEN_MASCOT_ID),
        RewardItem("fx_lantern_flotilla", "Golden Butterflies", "Aurelia Exclusive · Fluttering illuminated solar butterflies & warm golden pollen", RewardCategory.FX, 850, 0xFFF59E0B, "lantern_flotilla", exclusiveMascotId = AURELIA_MASCOT_ID),
        RewardItem("fx_sundrop_petals", "Sun-Lotus Bloom", "Aurelia Exclusive · Blooming golden lotus petals & radiant solstice halo", RewardCategory.FX, 1180, 0xFFC084FC, "sundrop_petals", exclusiveMascotId = AURELIA_MASCOT_ID),
        RewardItem("fx_fairy_godmother", "Comet Trail", "Ella Exclusive · Sweeping golden shooting comets & swirling starlight trails", RewardCategory.FX, 800, 0xFFFDE68A, "fairy_godmother", exclusiveMascotId = CINDERELLA_MASCOT_ID),
        RewardItem("fx_midnight_chime", "Constellation Chart", "Ella Exclusive · Rotating golden star-chart mandala & orbiting lunar crescents", RewardCategory.FX, 1150, 0xFF60A5FA, "midnight_chime", exclusiveMascotId = CINDERELLA_MASCOT_ID),
        RewardItem("fx_jindouyun_cloud", "Somersault Cloud", "Wukong Exclusive · Billowing golden Jindouyun cloud scrolls & swift wind-sparks", RewardCategory.FX, 850, 0xFFF59E0B, "jindouyun_cloud", exclusiveMascotId = WUKONG_MASCOT_ID),
        RewardItem("fx_ruyi_orbit", "Ruyi Staff Aura", "Wukong Exclusive · Orbiting crimson-gold Ruyi arcs & blazing Great Sage seal", RewardCategory.FX, 1180, 0xFFDC2626, "ruyi_orbit", exclusiveMascotId = WUKONG_MASCOT_ID),

        // Full-App UI Themes (Freya's Aurora Night UI is a free launch gift; all other companion themes are Gem-exclusive)
        RewardItem(DEFAULT_THEME_ID, "Standard UI", "Uses your Settings palette & accent color", RewardCategory.THEME, 0, 0xFF94A3B8, "default"),
        RewardItem(FROST_THEME_BOREALIS_ID, "Aurora Night UI", "Freya Gift · Ride under a gold crescent, shooting stars and the northern lights", RewardCategory.THEME, 0, 0xFF67E8F9, "frost_blizzard", exclusiveMascotId = FROST_QUEEN_MASCOT_ID, isGift = true),
        RewardItem(FROST_THEME_GLACIER_ID, "Prism Glass UI", "Freya Exclusive · A lavender daylight sky with a violet moon, glass cards and prism light", RewardCategory.THEME, 0, 0xFF38BDF8, "glacier_palace", exclusiveMascotId = FROST_QUEEN_MASCOT_ID, costGems = 120),
        RewardItem(CINDERELLA_THEME_MIDNIGHT_BALL_ID, "Starlight Cosmos UI", "Ella Exclusive · Deep indigo cosmos, golden constellation charts, gilded card filigree & shooting comets", RewardCategory.THEME, 0, 0xFFFDE68A, "midnight_ball", exclusiveMascotId = CINDERELLA_MASCOT_ID, costGems = 120),
        RewardItem(CINDERELLA_THEME_GLASS_SLIPPER_ID, "Lunar Crescent UI", "Ella Exclusive · Silvery moonbeam sky, floating golden crescents & shimmering stardust", RewardCategory.THEME, 0, 0xFF60A5FA, "glass_slipper", exclusiveMascotId = CINDERELLA_MASCOT_ID, costGems = 180),
        RewardItem(AURELIA_THEME_LANTERN_NIGHT_ID, "Butterfly Dusk UI", "Aurelia Exclusive · Full-app twilight amethyst dusk & fluttering golden solar butterflies", RewardCategory.THEME, 0, 0xFFF59E0B, "sky_lanterns", exclusiveMascotId = AURELIA_MASCOT_ID, costGems = 120),
        RewardItem(AURELIA_THEME_SUNDROP_BLOOM_ID, "Solstice Meadow UI", "Aurelia Exclusive · Full-app sunlit ivory & amber theme with blooming sun-lotus petals", RewardCategory.THEME, 0, 0xFFC084FC, "sundrop_bloom", exclusiveMascotId = AURELIA_MASCOT_ID, costGems = 180),
        RewardItem(WUKONG_THEME_HEAVEN_HAVOC_ID, "Havoc in Heaven UI", "Wukong Exclusive · Imperial obsidian lacquer, crimson palace clouds, Great Sage mandala & molten gold embers", RewardCategory.THEME, 0, 0xFFDC2626, "wukong_heaven", exclusiveMascotId = WUKONG_MASCOT_ID, costGems = 120),
        RewardItem(WUKONG_THEME_HUAGUOSHAN_ID, "Flower-Fruit Peak UI", "Wukong Exclusive · Sunlit celadon-jade mist, Water Curtain Cave waterfall shimmer & drifting immortal peach blossoms", RewardCategory.THEME, 0, 0xFF0F766E, "wukong_huaguoshan", exclusiveMascotId = WUKONG_MASCOT_ID, costGems = 180),

        // Per-Mascot Coats (no universal coats; each mascot owns its own wardrobe)
        RewardItem("color_default", "Signature Coat", "Original studio look for this buddy", RewardCategory.COLOR, 0, 0xFF8B879E, "default"),

        // Rook's Coats (Standard · Affordable Coin progression)
        RewardItem("color_pip_sky", "Cloud Sky", "Rook Exclusive · Cool cerulean breeze studio finish", RewardCategory.COLOR, 150, 0xFF38BDF8, "pip_sky", exclusiveMascotId = "mascot_pip"),
        RewardItem("color_pip_peach", "Sunny Apricot", "Rook Exclusive · Warm coral-peach citrus glaze", RewardCategory.COLOR, 250, 0xFFFB923C, "pip_peach", exclusiveMascotId = "mascot_pip"),
        RewardItem("color_pip_lilac", "Soft Lilac", "Rook Exclusive · Dreamy pastel lavender coat", RewardCategory.COLOR, 380, 0xFFA78BFA, "pip_lilac", exclusiveMascotId = "mascot_pip"),
        RewardItem("color_pip_gold", "Champion Gold", "Rook Exclusive · Honey-gold speedster finish", RewardCategory.COLOR, 550, 0xFFFBBF24, "pip_gold", exclusiveMascotId = "mascot_pip"),

        // Mochi's Coats
        RewardItem("color_mochi_matcha", "Matcha Cream", "Mochi Exclusive · Soft Uji matcha & whipped cream coat", RewardCategory.COLOR, 150, 0xFF86EFAC, "mochi_matcha", exclusiveMascotId = "mascot_mochi"),
        RewardItem("color_mochi_berry", "Berry Sorbet", "Mochi Exclusive · Sweet raspberry sorbet glaze", RewardCategory.COLOR, 250, 0xFFFB7185, "mochi_berry", exclusiveMascotId = "mascot_mochi"),
        RewardItem("color_mochi_lavender", "Taro Milk", "Mochi Exclusive · Creamy taro-violet café coat", RewardCategory.COLOR, 380, 0xFFC084FC, "mochi_lavender", exclusiveMascotId = "mascot_mochi"),
        RewardItem("color_mochi_caramel", "Honey Caramel", "Mochi Exclusive · Toasted caramel drizzle & pearl belly", RewardCategory.COLOR, 550, 0xFFF59E0B, "mochi_caramel", exclusiveMascotId = "mascot_mochi"),

        // Kibo's Coats
        RewardItem("color_kibo_amber", "Autumn Amber", "Kibo Exclusive · Warm copper-maple scholar feathers", RewardCategory.COLOR, 150, 0xFFF97316, "kibo_amber", exclusiveMascotId = "mascot_kibo"),
        RewardItem("color_kibo_frost", "Arctic Snowy", "Kibo Exclusive · Frost-white tundra owl plumage", RewardCategory.COLOR, 250, 0xFFBAE6FD, "kibo_frost", exclusiveMascotId = "mascot_kibo"),
        RewardItem("color_kibo_plum", "Starlight Plum", "Kibo Exclusive · Deep twilight plum & gold trim", RewardCategory.COLOR, 380, 0xFF9333EA, "kibo_plum", exclusiveMascotId = "mascot_kibo"),
        RewardItem("color_kibo_obsidian", "Night Owl", "Kibo Exclusive · Sleek midnight slate & cyan visor", RewardCategory.COLOR, 550, 0xFF334155, "kibo_obsidian", exclusiveMascotId = "mascot_kibo"),

        // Lumi's Coats (mascot_astro)
        RewardItem("color_lumi_mint", "Mint Coral", "Lumi Exclusive · Seafoam lagoon glow & coral gills", RewardCategory.COLOR, 150, 0xFF34D399, "lumi_mint", exclusiveMascotId = "mascot_astro"),
        RewardItem("color_lumi_peach", "Sunset Reef", "Lumi Exclusive · Luminous reef peach & turquoise fins", RewardCategory.COLOR, 250, 0xFFFB923C, "lumi_peach", exclusiveMascotId = "mascot_astro"),
        RewardItem("color_lumi_galaxy", "Nebula Violet", "Lumi Exclusive · Deep cosmic violet & bioluminescent cyan", RewardCategory.COLOR, 380, 0xFF8B5CF6, "lumi_galaxy", exclusiveMascotId = "mascot_astro"),
        RewardItem("color_lumi_gold", "Golden Pearl", "Lumi Exclusive · Shimmering golden pearl & opal gills", RewardCategory.COLOR, 550, 0xFFFBBF24, "lumi_gold", exclusiveMascotId = "mascot_astro"),

        // Byte's Coats (mascot_bloop)
        RewardItem("color_byte_lime", "Arcade Lime", "Byte Exclusive · Classic phosphor green 8-bit chassis", RewardCategory.COLOR, 150, 0xFF84CC16, "byte_lime", exclusiveMascotId = "mascot_bloop"),
        RewardItem("color_byte_plasma", "Neon Magenta", "Byte Exclusive · Synthwave hot-magenta cabinet shell", RewardCategory.COLOR, 250, 0xFFEC4899, "byte_plasma", exclusiveMascotId = "mascot_bloop"),
        RewardItem("color_byte_solar", "Turbo Amber", "Byte Exclusive · High-voltage amber arcade casing", RewardCategory.COLOR, 380, 0xFFF59E0B, "byte_solar", exclusiveMascotId = "mascot_bloop"),
        RewardItem("color_byte_stealth", "Stealth Core", "Byte Exclusive · Matte obsidian matte-black & cyan LEDs", RewardCategory.COLOR, 550, 0xFF334155, "byte_stealth", exclusiveMascotId = "mascot_bloop"),

        // Limited Mascot Coats (1 High-Coin Prestige Coat + 2 Gem-Exclusive Coats per Limited Mascot)
        // Freya
        RewardItem("color_aurora_emerald", "Emerald Flight Suit", "Freya Exclusive · Emerald flight suit with amethyst seams", RewardCategory.COLOR, 3500, 0xFF2DD4BF, "aurora_emerald", exclusiveMascotId = FROST_QUEEN_MASCOT_ID),
        RewardItem("color_midnight_glacier", "Sapphire Flight Suit", "Freya Exclusive · Midnight blue flight suit with cyan highlights", RewardCategory.COLOR, 0, 0xFF0284C7, "midnight_glacier", exclusiveMascotId = FROST_QUEEN_MASCOT_ID, costGems = 80),
        RewardItem("color_frost_rose_crystal", "Rose Flight Suit", "Freya Exclusive · Rose flight suit with berry trim and snowflake patches", RewardCategory.COLOR, 0, 0xFFF472B6, "frost_rose_crystal", exclusiveMascotId = FROST_QUEEN_MASCOT_ID, costGems = 150),

        // Aurelia
        RewardItem("color_sundrop_silk", "Solstice Sun-Gown", "Aurelia Exclusive · Sunlit coral-gold wrap gown with embroidered sunburst obi", RewardCategory.COLOR, 3800, 0xFFF59E0B, "sundrop_silk", exclusiveMascotId = AURELIA_MASCOT_ID),
        RewardItem("color_twilight_lagoon", "Twilight Blossom", "Aurelia Exclusive · Deep twilight indigo silk & luminous golden butterfly trim", RewardCategory.COLOR, 0, 0xFF6D28D9, "twilight_lagoon", exclusiveMascotId = AURELIA_MASCOT_ID, costGems = 80),
        RewardItem("color_aurelia_celestial_gold", "Solar Empress Silk", "Aurelia Exclusive · Pure spun-gold ceremonial silk & radiant sunset amber sash", RewardCategory.COLOR, 0, 0xFFFBBF24, "aurelia_celestial_gold", exclusiveMascotId = AURELIA_MASCOT_ID, costGems = 150),

        // Ella
        RewardItem("color_pink_blossom_gown", "Starlight Rose Silk", "Ella Exclusive · Luminous blush-rose nebula silk gown with golden star-filigree", RewardCategory.COLOR, 3800, 0xFFF472B6, "pink_blossom_gown", exclusiveMascotId = CINDERELLA_MASCOT_ID),
        RewardItem("color_midnight_waltz", "Nebula Velvet", "Ella Exclusive · Deep midnight nebula velvet gown stitched with golden constellations", RewardCategory.COLOR, 0, 0xFF2563EB, "midnight_waltz", exclusiveMascotId = CINDERELLA_MASCOT_ID, costGems = 80),
        RewardItem("color_ella_diamond_gala", "Diamond Gala Gown", "Ella Exclusive · Ethereal pearl-ice couture gown spun with platinum stardust", RewardCategory.COLOR, 0, 0xFF7DD3FC, "ella_diamond_gala", exclusiveMascotId = CINDERELLA_MASCOT_ID, costGems = 150),

        // Wukong
        RewardItem("color_jade_pilgrim", "Jade Pilgrim Silk", "Wukong Exclusive · Mountain-jade Huaguoshan silk tunic with tiger-sash & antique gold trim", RewardCategory.COLOR, 4200, 0xFF0F766E, "jade_pilgrim", exclusiveMascotId = WUKONG_MASCOT_ID),
        RewardItem("color_sage_armor", "Great Sage Mail", "Wukong Exclusive · Molten imperial Suozi Huangjinjia golden chainmail & crimson battle cloak", RewardCategory.COLOR, 0, 0xFFF59E0B, "sage_armor", exclusiveMascotId = WUKONG_MASCOT_ID, costGems = 80),
        RewardItem("color_wukong_celestial_ember", "Celestial Crimson Plate", "Wukong Exclusive · Forged vermilion lacquer armor with blazing solar-gold pauldrons", RewardCategory.COLOR, 0, 0xFFDC2626, "wukong_celestial_ember", exclusiveMascotId = WUKONG_MASCOT_ID, costGems = 150),

        // Profile Titles
        RewardItem("title_spark", "Spark Rookie", "Starting profile title", RewardCategory.TITLE, 0, 0xFF18B86A, "bolt"),
        RewardItem("title_flash", "Flash Solver", "Clean rapid mental pace", RewardCategory.TITLE, 220, 0xFF0EA5E9, "flash"),
        RewardItem("title_squares", "Square Savant", "Master of squares up to 50²", RewardCategory.TITLE, 480, 0xFF6366F1, "squares"),
        RewardItem("title_bot_slayer", "Arena Champion", "Conqueror of the Bot Arena", RewardCategory.TITLE, 850, 0xFFF43F5E, "bot"),
        RewardItem("title_grandmaster", "Grandmaster Mind", "Peak mental calculation legend", RewardCategory.TITLE, 1600, 0xFFF59E0B, "crown"),
        RewardItem("title_frost_sovereign", "Moonboard Ace", "Freya Exclusive · Master the moonflip with Freya and Orbit", RewardCategory.TITLE, 900, 0xFF38BDF8, "frost_sovereign", exclusiveMascotId = FROST_QUEEN_MASCOT_ID),
        RewardItem("title_sundrop_luminary", "Solstice Luminary", "Aurelia Exclusive · Weaver of Sun-Lotus Blossoms & Butterflies", RewardCategory.TITLE, 900, 0xFFF59E0B, "sundrop_luminary", exclusiveMascotId = AURELIA_MASCOT_ID),
        RewardItem("title_midnight_royalty", "Starlight Sovereign", "Ella Exclusive · Weaver of Golden Constellations & Comets", RewardCategory.TITLE, 900, 0xFF60A5FA, "midnight_royalty", exclusiveMascotId = CINDERELLA_MASCOT_ID),
        RewardItem("title_great_sage", "Great Sage", "Wukong Exclusive · Equal of Heaven & Master of the 72 Arts", RewardCategory.TITLE, 900, 0xFFDC2626, "great_sage", exclusiveMascotId = WUKONG_MASCOT_ID)
    ) + (if (BuildConfig.DEVELOPER_FEATURES) listOf(
        RewardItem("hat_dev_rune_moon", "Moon Crest", "Rune Exclusive · A gold crescent on the hood", RewardCategory.HAT, 0, 0xFFF6C984, "rune_moon", exclusiveMascotId = RUNE_MASCOT_ID),
        RewardItem("hat_dev_rune_star", "Twin Stars", "Rune Exclusive · Two tiny star clips", RewardCategory.HAT, 0, 0xFFFFCA69, "rune_star", exclusiveMascotId = RUNE_MASCOT_ID),
        RewardItem("fx_dev_rune_dust", "Stardust", "Rune Exclusive · A drifting field of stars", RewardCategory.FX, 0, 0xFF7DDEFF, "rune_dust", exclusiveMascotId = RUNE_MASCOT_ID),
        RewardItem("fx_dev_rune_paws", "Wolf Tracks", "Rune Exclusive · A trail of glowing paw prints", RewardCategory.FX, 0, 0xFFBAA5FF, "rune_paws", exclusiveMascotId = RUNE_MASCOT_ID),
        RewardItem("color_dev_rune_ice", "Ice Blue", "Rune Exclusive · Glacial blue hoodie", RewardCategory.COLOR, 0, 0xFF91D9FF, "rune_ice", exclusiveMascotId = RUNE_MASCOT_ID),
        RewardItem("color_dev_rune_sun", "Apricot", "Rune Exclusive · Warm apricot hoodie", RewardCategory.COLOR, 0, 0xFFFFBD86, "rune_sun", exclusiveMascotId = RUNE_MASCOT_ID),
        RewardItem("color_dev_rune_iris", "Wild Iris", "Rune Exclusive · Lilac hoodie", RewardCategory.COLOR, 0, 0xFFB9A6FF, "rune_iris", exclusiveMascotId = RUNE_MASCOT_ID),
        RewardItem("theme_dev_rune_night", "Howling Moon UI", "Rune Exclusive · Violet pines under moonlight", RewardCategory.THEME, 0, 0xFFDCB6FF, "rune_night", exclusiveMascotId = RUNE_MASCOT_ID),
        RewardItem("theme_dev_rune_dawn", "Rose Mist UI", "Rune Exclusive · Soft pink mist at sunrise", RewardCategory.THEME, 0, 0xFF634BB6, "rune_dawn", exclusiveMascotId = RUNE_MASCOT_ID),
        RewardItem("title_dev_rune_keeper", "Shadow Keeper", "Rune Exclusive · Guardian of the little spirits", RewardCategory.TITLE, 0, 0xFFF6C984, "rune_keeper", exclusiveMascotId = RUNE_MASCOT_ID),
    ) else emptyList()) + listOf(
        RewardItem("hat_dev_rei_orbit", "Orbital Crown", "Rei Exclusive · A tilted halo with a moon in orbit", RewardCategory.HAT, 0, 0xFF64FFF2, "rei_orbit", exclusiveMascotId = REI_MASCOT_ID),
        RewardItem("hat_dev_rei_star", "Twin Stars", "Rei Exclusive · Two tiny star clips", RewardCategory.HAT, 0, 0xFFFFCA69, "rei_star", exclusiveMascotId = REI_MASCOT_ID),
        RewardItem("fx_dev_rei_dust", "Stardust", "Rei Exclusive · A drifting field of stars", RewardCategory.FX, 0, 0xFF7DDEFF, "rei_dust", exclusiveMascotId = REI_MASCOT_ID),
        RewardItem("fx_dev_rei_rings", "Gravity Well", "Rei Exclusive · Two ripples of curved light", RewardCategory.FX, 0, 0xFFBAA5FF, "rei_rings", exclusiveMascotId = REI_MASCOT_ID),
        RewardItem("color_dev_rei_ice", "Ice Blue", "Rei Exclusive · Glacial blue sweatshirt", RewardCategory.COLOR, 0, 0xFF91D9FF, "rei_ice", exclusiveMascotId = REI_MASCOT_ID),
        RewardItem("color_dev_rei_sun", "Apricot", "Rei Exclusive · Warm apricot sweatshirt", RewardCategory.COLOR, 0, 0xFFFFBD86, "rei_sun", exclusiveMascotId = REI_MASCOT_ID),
        RewardItem("color_dev_rei_iris", "Nebula", "Rei Exclusive · Lilac sweatshirt", RewardCategory.COLOR, 0, 0xFFB9A6FF, "rei_iris", exclusiveMascotId = REI_MASCOT_ID),
        RewardItem("theme_dev_rei_night", "Event Horizon UI", "Rei Exclusive · Midnight orbits in cyan", RewardCategory.THEME, 0, 0xFF54F5EA, "rei_night", exclusiveMascotId = REI_MASCOT_ID),
        RewardItem("theme_dev_rei_dawn", "Daybreak UI", "Rei Exclusive · Soft violet skies at dawn", RewardCategory.THEME, 0, 0xFF634BB6, "rei_dawn", exclusiveMascotId = REI_MASCOT_ID),
        RewardItem("title_dev_rei_void", "Cosmic Anomaly", "Rei Exclusive · One nap ahead of time", RewardCategory.TITLE, 0, 0xFF64FFF2, "rei_void", exclusiveMascotId = REI_MASCOT_ID),
        RewardItem("hat_dev_vespa_fins", "Aero Fins", "Vespa Exclusive · A pair of swept wings on the helmet", RewardCategory.HAT, 0, 0xFF57FAD8, "vespa_fins", exclusiveMascotId = VESPA_MASCOT_ID),
        RewardItem("hat_dev_vespa_halo", "Pole Position", "Vespa Exclusive · A gold orbit with a racing star", RewardCategory.HAT, 0, 0xFFFFBD45, "vespa_halo", exclusiveMascotId = VESPA_MASCOT_ID),
        RewardItem("fx_dev_vespa_boost", "Slipstream", "Vespa Exclusive · Twin neon trails behind Vespa", RewardCategory.FX, 0, 0xFFFF409F, "vespa_boost", exclusiveMascotId = VESPA_MASCOT_ID),
        RewardItem("fx_dev_vespa_flags", "Finish Line", "Vespa Exclusive · A shower of checkered flags and stars", RewardCategory.FX, 0, 0xFF55F6D5, "vespa_flags", exclusiveMascotId = VESPA_MASCOT_ID),
        RewardItem("color_dev_vespa_ice", "Glacier Blue", "Vespa Exclusive · Electric blue racing leathers", RewardCategory.COLOR, 0, 0xFF4587FF, "vespa_ice", exclusiveMascotId = VESPA_MASCOT_ID),
        RewardItem("color_dev_vespa_sun", "Tangerine", "Vespa Exclusive · Orange and gold pit crew colors", RewardCategory.COLOR, 0, 0xFFFF8D23, "vespa_sun", exclusiveMascotId = VESPA_MASCOT_ID),
        RewardItem("color_dev_vespa_iris", "Iris Rush", "Vespa Exclusive · Violet and lilac track gear", RewardCategory.COLOR, 0, 0xFFBB73FD, "vespa_iris", exclusiveMascotId = VESPA_MASCOT_ID),
        RewardItem("theme_dev_vespa_night", "Night Circuit UI", "Vespa Exclusive · A floodlit bend under a magenta sky", RewardCategory.THEME, 0, 0xFFFF5FA5, "vespa_night", exclusiveMascotId = VESPA_MASCOT_ID),
        RewardItem("theme_dev_vespa_dawn", "Mint Grand Prix UI", "Vespa Exclusive · A coastal circuit at first light", RewardCategory.THEME, 0, 0xFF007458, "vespa_dawn", exclusiveMascotId = VESPA_MASCOT_ID),
        RewardItem("title_dev_vespa_ace", "Circuit Ace", "Vespa Exclusive · First across the line with Zip", RewardCategory.TITLE, 0, 0xFFFF5096, "vespa_ace", exclusiveMascotId = VESPA_MASCOT_ID),
        RewardItem("hat_rio_bolt", "Voltage Wings", "Rio Exclusive · Twin lightning fins on the headphones", RewardCategory.HAT, 0, 0xFFFFAB32, "rio_bolt", exclusiveMascotId = RIO_MASCOT_ID),
        RewardItem("hat_rio_crown", "Signal Crown", "Rio Exclusive · A floating crown of neon tubing", RewardCategory.HAT, 0, 0xFF56EEFC, "rio_crown", exclusiveMascotId = RIO_MASCOT_ID),
        RewardItem("fx_rio_comets", "Comet Wheels", "Rio Exclusive · Hot sparks spin off the skates", RewardCategory.FX, 0, 0xFFFF852A, "rio_comets", exclusiveMascotId = RIO_MASCOT_ID),
        RewardItem("fx_rio_equalizer", "Bassline", "Rio Exclusive · Twin meters bounce to the beat", RewardCategory.FX, 0, 0xFF23E6F4, "rio_equalizer", exclusiveMascotId = RIO_MASCOT_ID),
        RewardItem("color_rio_mint", "Mint Circuit", "Rio Exclusive · Sea glass and deep teal", RewardCategory.COLOR, 0, 0xFF00B59C, "rio_mint", exclusiveMascotId = RIO_MASCOT_ID),
        RewardItem("color_rio_grape", "Ultraviolet", "Rio Exclusive · Violet with orchid highlights", RewardCategory.COLOR, 0, 0xFF914CE9, "rio_grape", exclusiveMascotId = RIO_MASCOT_ID),
        RewardItem("color_rio_coral", "Heatwave", "Rio Exclusive · Coral with a cherry shadow", RewardCategory.COLOR, 0, 0xFFF44960, "rio_coral", exclusiveMascotId = RIO_MASCOT_ID),
        RewardItem("theme_rio_night", "Neon Overpass UI", "Rio Exclusive · Twin trails over a midnight skyline", RewardCategory.THEME, 0, 0xFF27DDED, "rio_night", exclusiveMascotId = RIO_MASCOT_ID),
        RewardItem("theme_rio_dawn", "Sunrise Boardwalk UI", "Rio Exclusive · Apricot sun over a lagoon skate park", RewardCategory.THEME, 0, 0xFF007881, "rio_dawn", exclusiveMascotId = RIO_MASCOT_ID),
        RewardItem("title_rio_rider", "Rooftop Rider", "Rio Exclusive · Land a trick above the city", RewardCategory.TITLE, 0, 0xFFFF923E, "rio_rider", exclusiveMascotId = RIO_MASCOT_ID),
        RewardItem("hat_akari_moon", "Crescent Comb", "Akari Exclusive · A hammered gold moon framed by tiny stars", RewardCategory.HAT, 0, 0xFFFFCC61, "akari_moon", exclusiveMascotId = AKARI_MASCOT_ID),
        RewardItem("hat_akari_sakura", "Sakura Kanzashi", "Akari Exclusive · A spray of cherry blossoms with dancing pearl drops", RewardCategory.HAT, 0, 0xFFFF87AC, "akari_sakura", exclusiveMascotId = AKARI_MASCOT_ID),
        RewardItem("fx_akari_fireflies", "Wish Lights", "Akari Exclusive · Golden fireflies trace the path home", RewardCategory.FX, 0, 0xFFFFB54D, "akari_fireflies", exclusiveMascotId = AKARI_MASCOT_ID),
        RewardItem("fx_akari_lanterns", "Lantern Procession", "Akari Exclusive · A flotilla of rising paper lanterns", RewardCategory.FX, 0, 0xFFFF684D, "akari_lanterns", exclusiveMascotId = AKARI_MASCOT_ID),
        RewardItem("color_akari_indigo", "Midnight Indigo", "Akari Exclusive · Indigo silk shaded with violet", RewardCategory.COLOR, 0, 0xFF6356CB, "akari_indigo", exclusiveMascotId = AKARI_MASCOT_ID),
        RewardItem("color_akari_jade", "River Jade", "Akari Exclusive · Jade sleeves with seafoam folds", RewardCategory.COLOR, 0, 0xFF169787, "akari_jade", exclusiveMascotId = AKARI_MASCOT_ID),
        RewardItem("color_akari_plum", "Plum Blossom", "Akari Exclusive · Mulberry satin with pink highlights", RewardCategory.COLOR, 0, 0xFFC04185, "akari_plum", exclusiveMascotId = AKARI_MASCOT_ID),
        RewardItem("theme_akari_night", "Lantern Festival UI", "Akari Exclusive · Glowing lanterns over a midnight plum sky", RewardCategory.THEME, 0, 0xFFFF996B, "akari_night", exclusiveMascotId = AKARI_MASCOT_ID),
        RewardItem("theme_akari_dawn", "Sakura Dawn UI", "Akari Exclusive · Soft petals over ivory and rose", RewardCategory.THEME, 0, 0xFFBA345B, "akari_dawn", exclusiveMascotId = AKARI_MASCOT_ID),
        RewardItem("title_akari_keeper", "Keeper of Wishes", "Akari Exclusive · Carry a lost wish safely home", RewardCategory.TITLE, 0, 0xFFF4567E, "akari_keeper", exclusiveMascotId = AKARI_MASCOT_ID),
    ).mapIndexed { index, item ->
        if (BuildConfig.DEVELOPER_FEATURES) item else {
            // Two hats, two effects, three coats, two themes and one title per set.
            val price = listOf(1400, 850, 800, 1150, 3800, -80, -150, -120, -180, 900)[index % 10]
            item.copy(id = item.id.replace("_dev_", "_"), costCoins = maxOf(0, price), costGems = maxOf(0, -price))
        }
    }

    const val STREAK_FREEZE_COST = 650
    const val STREAK_FREEZE_MAX = 2
    const val PRESTIGE_STAR_COST = 2000
    const val DAILY_HIGH_FIVE_COINS = 20
    const val MISTAKE_MASTERY_COINS = 10
    const val BOT_DAILY_FIRST_WIN_CAP = 3
    const val DAILY_ARCADE_FIRST_WIN_COINS = 60
    const val DAILY_SPLIT_DUEL_BONUS_COINS = 40
    const val WEEKLY_ALL_MISSIONS_GEMS = 10
    const val LEVEL_FIVE_MILESTONE_GEMS = 10

    val streakCalendarRewards: List<StreakDayReward> = listOf(
        StreakDayReward(1, "Day 1", coins = 25),
        StreakDayReward(2, "Day 2", coins = 40),
        StreakDayReward(3, "Day 3", gems = 5),
        StreakDayReward(4, "Day 4", coins = 60),
        StreakDayReward(5, "Day 5", coins = 80),
        StreakDayReward(6, "Day 6", coins = 100),
        StreakDayReward(7, "Day 7", coins = 150, gems = 15)
    )

    val streakMilestones: List<StreakMilestoneReward> = listOf(
        StreakMilestoneReward(14, "2-Week Habit", gems = 20),
        StreakMilestoneReward(30, "30-Day Flame", gems = 45, bonusFreezes = 1),
        StreakMilestoneReward(60, "60-Day Legend", gems = 75),
        StreakMilestoneReward(100, "100-Day Mythic", gems = 120)
    )

    fun streakRewardForStreak(streakDays: Int): StreakDayReward {
        val idx = ((streakDays.coerceAtLeast(1) - 1) % streakCalendarRewards.size)
        return streakCalendarRewards[idx]
    }

    fun questReplayCoins(baseRewardCoins: Int): Int =
        (baseRewardCoins / 5).coerceIn(10, 45)

    fun botRepeatCoins(baseRewardCoins: Int): Int =
        (baseRewardCoins * 0.20).roundToInt().coerceAtLeast(8)

    fun dailyChallengeMedalForScore(score: Int): String = when {
        score >= 2000 -> "DIAMOND"
        score >= 1300 -> "GOLD"
        score >= 750 -> "SILVER"
        score >= 350 -> "BRONZE"
        else -> ""
    }

    fun dailyChallengeMedalRank(medal: String): Int = when (medal) {
        "DIAMOND" -> 4
        "GOLD" -> 3
        "SILVER" -> 2
        "BRONZE" -> 1
        else -> 0
    }

    fun dailyChallengeMedalBonus(medal: String): Int = when (medal) {
        "DIAMOND" -> 125
        "GOLD" -> 85
        "SILVER" -> 50
        "BRONZE" -> 25
        else -> 0
    }

    fun dailyGoalSolvedTarget(minutes: Int): Int = when {
        minutes <= 5 -> 25
        minutes <= 10 -> 45
        minutes <= 15 -> 70
        else -> 110
    }

    fun getBotById(id: String): BotOpponent = bots.firstOrNull { it.id == id } ?: bots.first()
    fun getQuestById(id: String): QuestNode = questNodes.firstOrNull { it.id == id } ?: questNodes.first()
    fun getMascotById(id: String): MascotDefinition = mascots.firstOrNull { it.id == id } ?: mascots.first()

    /**
     * Returns how many days remain in the 30-day limited-time mascot window starting from
     * the day the user first updated to v3.7+ ([firstSeenEpochDay]).
     */
    fun limitedEventDaysRemaining(
        firstSeenEpochDay: Long,
        todayEpochDay: Long,
        durationDays: Int = FROST_EVENT_DURATION_DAYS
    ): Int {
        if (durationDays <= 0) return 0
        if (firstSeenEpochDay <= 0L) return durationDays
        val elapsedDays = (todayEpochDay - firstSeenEpochDay).coerceAtLeast(0L)
        return (durationDays.toLong() - elapsedDays).coerceIn(0L, durationDays.toLong()).toInt()
    }

    fun currentCalendarDateTime(): Triple<Int, Int, Int> {
        overrideCalendarForTesting?.let { return it }
        val cal = java.util.Calendar.getInstance()
        return Triple(
            cal.get(java.util.Calendar.MONTH) + 1,
            cal.get(java.util.Calendar.DAY_OF_MONTH),
            cal.get(java.util.Calendar.HOUR_OF_DAY)
        )
    }

    fun currentCalendarMonthDay(): Pair<Int, Int> {
        val (month, day, _) = currentCalendarDateTime()
        return month to day
    }

    fun isAureliaBannerOpenNow(
        month: Int = currentCalendarDateTime().first,
        dayOfMonth: Int = currentCalendarDateTime().second,
        hourOfDay: Int = currentCalendarDateTime().third
    ): Boolean {
        if (!isAureliaEventActive) return false
        if (!AURELIA_ENFORCE_SCHEDULE_DATES) return true
        return isDateWithinAureliaWindow(month, dayOfMonth, hourOfDay)
    }

    /**
     * Limited-time mascots remain permanently available if unlocked, and remain purchasable
     * while their limited event window is open. After the window ends, unowned limited mascots leave the shop.
     */
    internal fun isPublicInventory(id: String, feed: CompanionFeed, developer: Boolean): Boolean {
        if (developer) return true
        if (id.startsWith("mascot_dev_") || isDeveloperGear(id)) return false
        val owner = if (id.startsWith("mascot_")) id
            else rewards.firstOrNull { it.id == id }?.exclusiveMascotId ?: return true
        return installed.none { it.id == owner && it.isLimitedTime } || feed.allowsOwned(owner, false)
    }

    fun isMascotVisibleInShop(
        mascot: MascotDefinition,
        isOwned: Boolean,
        firstSeenEpochDay: Long,
        todayEpochDay: Long
    ): Boolean {
        if (!isMascotEnabled(mascot.id)) return false
        // The event gates first acquisition only. Managed kits still require a live grant.
        if (!mascot.isLimitedTime) return true
        if (isOwned) return CompanionFeed.current.value.allowsOwned(mascot.id, unreleasedCompanionsEnabled)
        if (!BuildConfig.DEVELOPER_FEATURES) {
            return when (CompanionFeed.current.value.mode(mascot.id)) {
                "legacy" -> limitedEventDaysRemaining(firstSeenEpochDay, todayEpochDay, mascot.limitedDurationDays) > 0
                "live" -> true
                else -> false
            }
        }
        if (requiresKit(mascot.id)) return false
        if (mascot.id == AURELIA_MASCOT_ID) return isAureliaBannerOpenNow()
        if (mascot.id == CINDERELLA_MASCOT_ID && !isCinderellaEventActive) return false
        if (mascot.id == WUKONG_MASCOT_ID && !isWukongEventActive) return false
        return limitedEventDaysRemaining(firstSeenEpochDay, todayEpochDay, mascot.limitedDurationDays) > 0
    }

    /**
     * Exclusive gear for a limited-time mascot disappears with that mascot after its window
     * if unowned, but remains permanently available for owners.
     */
    fun isRewardVisibleInShop(
        item: RewardItem,
        unlockedRewardIds: Set<String>,
        firstSeenEpochDay: Long,
        todayEpochDay: Long
    ): Boolean {
        val id = item.exclusiveMascotId ?: return !isDeveloperGear(item.id)
        if (!isMascotEnabled(id)) return false
        if (!isPublicInventory(id, CompanionFeed.current.value, unreleasedCompanionsEnabled)) return false
        if (requiresKit(id) || isDeveloperGear(item.id)) {
            return id in unlockedRewardIds && item.id in unlockedRewardIds
        }
        val mascot = mascots.firstOrNull { it.id == id } ?: return false
        return isMascotVisibleInShop(mascot, id in unlockedRewardIds, firstSeenEpochDay, todayEpochDay)
    }

    /**
     * Calendar schedule helper for Aurelia's Dec 15 (8:00 AM) – Jan 15 banner window.
     * [month] is 1-based (1 = Jan, 12 = Dec), [hourOfDay] is 0..23 local time.
     */
    fun isDateWithinAureliaWindow(
        month: Int,
        dayOfMonth: Int,
        hourOfDay: Int = AURELIA_EVENT_START_HOUR
    ): Boolean {
        val afterStart = when {
            month == AURELIA_EVENT_START_MONTH && dayOfMonth > AURELIA_EVENT_START_DAY -> true
            month == AURELIA_EVENT_START_MONTH && dayOfMonth == AURELIA_EVENT_START_DAY ->
                hourOfDay >= AURELIA_EVENT_START_HOUR
            else -> false
        }
        val beforeEnd = month == AURELIA_EVENT_END_MONTH && dayOfMonth <= AURELIA_EVENT_END_DAY
        return afterStart || beforeEnd
    }

    /**
     * Days remaining in Aurelia's scheduled Dec 15 (8:00 AM) – Jan 15 window for a given calendar date/time.
     * Returns [AURELIA_EVENT_DURATION_DAYS] while preview mode is active ([AURELIA_ENFORCE_SCHEDULE_DATES] == false).
     */
    fun aureliaBannerDaysRemaining(
        month: Int,
        dayOfMonth: Int,
        hourOfDay: Int = AURELIA_EVENT_START_HOUR
    ): Int {
        if (!AURELIA_ENFORCE_SCHEDULE_DATES) return AURELIA_EVENT_DURATION_DAYS
        if (!isDateWithinAureliaWindow(month, dayOfMonth, hourOfDay)) return 0
        return when {
            month == AURELIA_EVENT_START_MONTH && dayOfMonth >= AURELIA_EVENT_START_DAY ->
                (31 - dayOfMonth) + AURELIA_EVENT_END_DAY + 1
            month == AURELIA_EVENT_END_MONTH && dayOfMonth <= AURELIA_EVENT_END_DAY ->
                (AURELIA_EVENT_END_DAY - dayOfMonth) + 1
            else -> 0
        }.coerceIn(0, AURELIA_EVENT_DURATION_DAYS + 1)
    }

    /**
     * Launch promotional popup banner for the 30-day limited-time Freya mascot:
     * - Shown on app open at most [FROST_PROMO_MAX_POPUPS] (3) times after updating.
     * - Immediately hidden once Freya is owned.
     * - Never shown once the 30-day event window has expired.
     */
    fun shouldShowFrostPromoPopup(
        isOwned: Boolean,
        shownCount: Int,
        firstSeenEpochDay: Long,
        todayEpochDay: Long
    ): Boolean {
        if (isOwned) return false
        if (shownCount >= FROST_PROMO_MAX_POPUPS) return false
        return limitedEventDaysRemaining(firstSeenEpochDay, todayEpochDay) > 0
    }

    /**
     * Launch promotional popup banner for Aurelia (Limited #2, Dec 15 8:00 AM – Jan 15):
     * - Shows at most [AURELIA_PROMO_MAX_POPUPS] (3) times on app open once Dec 15 8:00 AM arrives,
     *   hides immediately once Aurelia is owned, and stops after Jan 15.
     */
    fun shouldShowAureliaPromoPopup(
        isOwned: Boolean,
        shownCount: Int,
        month: Int,
        dayOfMonth: Int,
        hourOfDay: Int = AURELIA_EVENT_START_HOUR
    ): Boolean {
        if (!isAureliaEventActive) return false
        if (!AURELIA_ENFORCE_SCHEDULE_DATES) return true
        if (isOwned) return false
        if (shownCount >= AURELIA_PROMO_MAX_POPUPS) return false
        return isDateWithinAureliaWindow(month, dayOfMonth, hourOfDay)
    }

    /**
     * Public event window. Developer grants are independent of the event.
     */
    fun canRedeemFrostGiveaway(
        firstSeenEpochDay: Long,
        todayEpochDay: Long
    ): Boolean = limitedEventDaysRemaining(firstSeenEpochDay, todayEpochDay) > 0

    fun xpForLevel(level: Int): Int = 120 + (level - 1) * 80

    fun calculateLevelFromXp(totalXp: Int): Pair<Int, Float> {
        var remaining = totalXp
        var level = 1
        while (remaining >= xpForLevel(level)) {
            remaining -= xpForLevel(level)
            level++
        }
        val progress = remaining.toFloat() / xpForLevel(level).toFloat()
        return level to progress.coerceIn(0f, 1f)
    }

    fun calculateMascotBond(bondXp: Int): Pair<Int, Float> {
        // Level 1..10 companion bond
        val clamped = bondXp.coerceAtLeast(0)
        val perLevel = 80
        val level = ((clamped / perLevel) + 1).coerceAtMost(10)
        val progress = if (level >= 10) 1f else (clamped % perLevel).toFloat() / perLevel.toFloat()
        return level to progress
    }
}
