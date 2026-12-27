package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

import com.example.data.model.GameCatalog

/**
 * Collectible app-wide UI atmospheres unlocked in Studio -> Themes.
 */
enum class AppThemeAtmosphere(val label: String) {
    NONE("Standard"),
    RUNE_NIGHT("Howling Moon UI"),
    REI_NIGHT("Event Horizon UI"),
    VESPA_NIGHT("Night Circuit UI"),
    RIO_NIGHT("Neon Overpass UI"),
    AKARI_NIGHT("Lantern Festival UI"),
    RUNE_DAWN("Rose Mist UI"),
    REI_DAWN("Daybreak UI"),
    VESPA_DAWN("Mint Grand Prix UI"),
    RIO_DAWN("Sunrise Boardwalk UI"),
    AKARI_DAWN("Sakura Dawn UI"),
    FREYA_BOREALIS_NIGHT("Aurora Night UI"),
    FREYA_GLACIER_PALACE("Prism Glass UI"),
    CINDERELLA_MIDNIGHT_BALL("Starlight Cosmos UI"),
    CINDERELLA_GLASS_SLIPPER("Lunar Crescent UI"),
    AURELIA_LANTERN_NIGHT("Butterfly Dusk UI"),
    AURELIA_SUNDROP_BLOOM("Solstice Meadow UI"),
    WUKONG_HEAVEN_HAVOC("Havoc in Heaven UI"),
    WUKONG_HUAGUOSHAN("Flower-Fruit Peak UI");

    companion object {
        fun fromThemeId(themeId: String): AppThemeAtmosphere = when (themeId) {
            GameCatalog.RUNE_NIGHT -> if (GameCatalog.unreleasedCompanionsEnabled) RUNE_NIGHT else NONE
            GameCatalog.RUNE_DAWN -> if (GameCatalog.unreleasedCompanionsEnabled) RUNE_DAWN else NONE
            GameCatalog.REI_NIGHT -> REI_NIGHT
            GameCatalog.VESPA_NIGHT -> VESPA_NIGHT
            GameCatalog.RIO_NIGHT -> if (!com.example.BuildConfig.DEVELOPER_FEATURES || GameCatalog.isRioEventActive) RIO_NIGHT else NONE
            GameCatalog.AKARI_NIGHT -> if (!com.example.BuildConfig.DEVELOPER_FEATURES || GameCatalog.isAkariEventActive) AKARI_NIGHT else NONE
            GameCatalog.REI_DAWN -> REI_DAWN
            GameCatalog.VESPA_DAWN -> VESPA_DAWN
            GameCatalog.RIO_DAWN -> if (!com.example.BuildConfig.DEVELOPER_FEATURES || GameCatalog.isRioEventActive) RIO_DAWN else NONE
            GameCatalog.AKARI_DAWN -> if (!com.example.BuildConfig.DEVELOPER_FEATURES || GameCatalog.isAkariEventActive) AKARI_DAWN else NONE
            GameCatalog.FROST_THEME_BOREALIS_ID -> FREYA_BOREALIS_NIGHT
            GameCatalog.FROST_THEME_GLACIER_ID -> FREYA_GLACIER_PALACE
            GameCatalog.CINDERELLA_THEME_MIDNIGHT_BALL_ID -> if (GameCatalog.isMascotEnabled(GameCatalog.CINDERELLA_MASCOT_ID)) CINDERELLA_MIDNIGHT_BALL else NONE
            GameCatalog.CINDERELLA_THEME_GLASS_SLIPPER_ID -> if (GameCatalog.isMascotEnabled(GameCatalog.CINDERELLA_MASCOT_ID)) CINDERELLA_GLASS_SLIPPER else NONE
            "fx_sky_lanterns" -> if (GameCatalog.isMascotEnabled(GameCatalog.AURELIA_MASCOT_ID)) AURELIA_LANTERN_NIGHT else NONE
            "fx_sundrop_bloom" -> if (GameCatalog.isMascotEnabled(GameCatalog.AURELIA_MASCOT_ID)) AURELIA_SUNDROP_BLOOM else NONE
            GameCatalog.WUKONG_THEME_HEAVEN_HAVOC_ID -> if (GameCatalog.isMascotEnabled(GameCatalog.WUKONG_MASCOT_ID)) WUKONG_HEAVEN_HAVOC else NONE
            GameCatalog.WUKONG_THEME_HUAGUOSHAN_ID -> if (GameCatalog.isMascotEnabled(GameCatalog.WUKONG_MASCOT_ID)) WUKONG_HUAGUOSHAN else NONE
            else -> NONE
        }

        fun fromFxId(fxId: String): AppThemeAtmosphere = fromThemeId(fxId)
    }
}

/**
 * Light and dark surface theme presets. IDs are kept stable for persisted user settings.
 */
enum class SurfaceThemePreset(
    val id: String,
    val label: String,
    val subtitle: String,
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val subtleSurface: Color,
    val border: Color,
    val onBackground: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val keyShadow: Color,
    val heroSurface: Color,
    val heroSurfaceElevated: Color,
    val dockSurface: Color
) {
    // Light palettes
    LIGHT_PAPER(
        id = "light_paper",
        label = "Mineral Porcelain",
        subtitle = "Crisp 2026 studio light",
        isDark = false,
        background = Color(0xFFF2F2F5),
        surface = Color(0xFFFFFFFF),
        subtleSurface = Color(0xFFE7E8EE),
        border = Color(0xFFD9DCE5),
        onBackground = Color(0xFF0E1117),
        onSurface = Color(0xFF0E1117),
        onSurfaceVariant = Color(0xFF5A6270),
        keyShadow = Color(0xFFCFD4DF),
        heroSurface = Color(0xFF11141C),
        heroSurfaceElevated = Color(0xFF1D2230),
        dockSurface = Color(0xFF12151E)
    ),
    LIGHT_SNOW(
        id = "light_snow",
        label = "Pure Snow",
        subtitle = "High-key glacier white",
        isDark = false,
        background = Color(0xFFF4F6FA),
        surface = Color(0xFFFFFFFF),
        subtleSurface = Color(0xFFE9EDF5),
        border = Color(0xFFD6DDE9),
        onBackground = Color(0xFF0B1220),
        onSurface = Color(0xFF0B1220),
        onSurfaceVariant = Color(0xFF4C5A70),
        keyShadow = Color(0xFFCBD4E3),
        heroSurface = Color(0xFF0D1526),
        heroSurfaceElevated = Color(0xFF18243D),
        dockSurface = Color(0xFF0E1729)
    ),
    LIGHT_MIST(
        id = "light_mist",
        label = "Sage Mist",
        subtitle = "Soft botanical mineral",
        isDark = false,
        background = Color(0xFFEDF2EE),
        surface = Color(0xFFFAFDFB),
        subtleSurface = Color(0xFFDFE9E2),
        border = Color(0xFFC8D7CC),
        onBackground = Color(0xFF0F1F17),
        onSurface = Color(0xFF0F1F17),
        onSurfaceVariant = Color(0xFF465C50),
        keyShadow = Color(0xFFBCD0C2),
        heroSurface = Color(0xFF101D17),
        heroSurfaceElevated = Color(0xFF1B2E25),
        dockSurface = Color(0xFF111F18)
    ),

    // Dark palettes
    DARK_NAVY(
        id = "dark_navy",
        label = "Midnight Navy",
        subtitle = "Deep spatial cobalt",
        isDark = true,
        background = Color(0xFF080C15),
        surface = Color(0xFF111827),
        subtleSurface = Color(0xFF1B2437),
        border = Color(0xFF28344D),
        onBackground = Color(0xFFF8FAFC),
        onSurface = Color(0xFFF8FAFC),
        onSurfaceVariant = Color(0xFF9EABC2),
        keyShadow = Color(0xFF050810),
        heroSurface = Color(0xFF162036),
        heroSurfaceElevated = Color(0xFF22304D),
        dockSurface = Color(0xFF182236)
    ),
    DARK_CARBON(
        id = "dark_carbon",
        label = "Warm Espresso",
        subtitle = "Nocturne warm ink",
        isDark = true,
        background = Color(0xFF11100E),
        surface = Color(0xFF1C1A17),
        subtleSurface = Color(0xFF282520),
        border = Color(0xFF3A352E),
        onBackground = Color(0xFFF7F4EE),
        onSurface = Color(0xFFF7F4EE),
        onSurfaceVariant = Color(0xFFB5ADA0),
        keyShadow = Color(0xFF090807),
        heroSurface = Color(0xFF23201B),
        heroSurfaceElevated = Color(0xFF312D26),
        dockSurface = Color(0xFF24211C)
    ),
    DARK_OBSIDIAN(
        id = "dark_obsidian",
        label = "Graphite",
        subtitle = "Neutral studio dark",
        isDark = true,
        background = Color(0xFF0C0E13),
        surface = Color(0xFF151821),
        subtleSurface = Color(0xFF202532),
        border = Color(0xFF30374A),
        onBackground = Color(0xFFF8FAFC),
        onSurface = Color(0xFFF8FAFC),
        onSurfaceVariant = Color(0xFFA2ABB9),
        keyShadow = Color(0xFF06070A),
        heroSurface = Color(0xFF1B202D),
        heroSurfaceElevated = Color(0xFF282F40),
        dockSurface = Color(0xFF1C212E)
    ),
    DARK_AMOLED(
        id = "dark_amoled",
        label = "AMOLED Pitch",
        subtitle = "True #000000 OLED",
        isDark = true,
        background = Color(0xFF000000),
        surface = Color(0xFF0E1016),
        subtleSurface = Color(0xFF191D26),
        border = Color(0xFF29303E),
        onBackground = Color(0xFFFFFFFF),
        onSurface = Color(0xFFFFFFFF),
        onSurfaceVariant = Color(0xFFA8B3C7),
        keyShadow = Color(0xFF000000),
        heroSurface = Color(0xFF141822),
        heroSurfaceElevated = Color(0xFF202636),
        dockSurface = Color(0xFF151923)
    );

    companion object {
        fun fromId(id: String, fallbackDark: Boolean = false): SurfaceThemePreset {
            return entries.firstOrNull { it.id == id }
                ?: if (fallbackDark) DARK_NAVY else LIGHT_PAPER
        }
    }
}

/**
 * Accent color presets for light and dark surfaces.
 */
enum class AccentColorPreset(
    val id: String,
    val label: String,
    val lightPrimary: Color,
    val onLightPrimary: Color,
    val lightTextOnSoft: Color,
    val lightSoft: Color,
    val lightLip: Color,
    val darkPrimary: Color,
    val onDarkPrimary: Color,
    val darkTextOnSoft: Color,
    val darkSoft: Color,
    val darkLip: Color
) {
    INDIGO(
        id = "accent_indigo",
        label = "Electric Cobalt",
        lightPrimary = Color(0xFF2E5BFF),
        onLightPrimary = Color.White,
        lightTextOnSoft = Color(0xFF1D40C4),
        lightSoft = Color(0xFFE9EEFF),
        lightLip = Color(0xFF1F42CC),
        darkPrimary = Color(0xFF6B8EFF),
        onDarkPrimary = Color(0xFF06102B),
        darkTextOnSoft = Color(0xFFB5C8FF),
        darkSoft = Color(0xFF19274D),
        darkLip = Color(0xFF4769D6)
    ),
    EMERALD(
        id = "accent_emerald",
        label = "Mint Volt",
        lightPrimary = Color(0xFF0D9488),
        onLightPrimary = Color.White,
        lightTextOnSoft = Color(0xFF0F766E),
        lightSoft = Color(0xFFE5F7F5),
        lightLip = Color(0xFF0B736A),
        darkPrimary = Color(0xFF2DD4BF),
        onDarkPrimary = Color(0xFF03221F),
        darkTextOnSoft = Color(0xFF81EFE0),
        darkSoft = Color(0xFF0E322E),
        darkLip = Color(0xFF17A090)
    ),
    CYAN(
        id = "accent_cyan",
        label = "Hyper Sky",
        lightPrimary = Color(0xFF0284C7),
        onLightPrimary = Color.White,
        lightTextOnSoft = Color(0xFF0369A1),
        lightSoft = Color(0xFFE5F4FD),
        lightLip = Color(0xFF036499),
        darkPrimary = Color(0xFF38BDF8),
        onDarkPrimary = Color(0xFF041C2B),
        darkTextOnSoft = Color(0xFF8ADCFC),
        darkSoft = Color(0xFF0E2C42),
        darkLip = Color(0xFF178CC2)
    ),
    AMBER(
        id = "accent_amber",
        label = "Solar Amber",
        lightPrimary = Color(0xFFD97706),
        onLightPrimary = Color.White,
        lightTextOnSoft = Color(0xFF92400E),
        lightSoft = Color(0xFFFEF3DC),
        lightLip = Color(0xFFA65803),
        darkPrimary = Color(0xFFFBBF24),
        onDarkPrimary = Color(0xFF211602),
        darkTextOnSoft = Color(0xFFFDE28A),
        darkSoft = Color(0xFF38290D),
        darkLip = Color(0xFFC28C0E)
    ),
    ROSE(
        id = "accent_rose",
        label = "Neon Coral",
        lightPrimary = Color(0xFFE11D48),
        onLightPrimary = Color.White,
        lightTextOnSoft = Color(0xFF9F1239),
        lightSoft = Color(0xFFFDE8ED),
        lightLip = Color(0xFFB31438),
        darkPrimary = Color(0xFFFB7185),
        onDarkPrimary = Color(0xFF26070D),
        darkTextOnSoft = Color(0xFFFDA4B4),
        darkSoft = Color(0xFF3C1722),
        darkLip = Color(0xFFC93E56)
    ),
    VIOLET(
        id = "accent_violet",
        label = "Ultraviolet",
        lightPrimary = Color(0xFF7C3AED),
        onLightPrimary = Color.White,
        lightTextOnSoft = Color(0xFF5B21B6),
        lightSoft = Color(0xFFF1EBFE),
        lightLip = Color(0xFF5C28BD),
        darkPrimary = Color(0xFFA78BFA),
        onDarkPrimary = Color(0xFF160A2E),
        darkTextOnSoft = Color(0xFFD9CAFF),
        darkSoft = Color(0xFF281D4D),
        darkLip = Color(0xFF7756CC)
    );

    companion object {
        fun fromId(id: String): AccentColorPreset {
            return entries.firstOrNull { it.id == id } ?: INDIGO
        }
    }
}

@Immutable
data class NumSparkPalette(
    // Active User Accent Tokens
    val emerald: Color,
    val emeraldDeep: Color,
    val emeraldSoft: Color,
    val accentLip: Color,
    val onAccent: Color,

    // Fixed Semantic Success Tokens
    val success: Color,
    val successDeep: Color,
    val successSoft: Color,
    val successLip: Color,
    val onSuccess: Color,

    // Fixed Semantic Info Tokens
    val sky: Color,
    val skyDeep: Color,
    val skySoft: Color,

    // Fixed Semantic Reward / Streak / Gold Tokens
    val amber: Color,
    val amberDeep: Color,
    val amberSoft: Color,
    val amberLip: Color,
    val onAmber: Color,

    // Fixed Semantic Error / Danger Tokens
    val coral: Color,
    val coralDeep: Color,
    val coralSoft: Color,
    val coralLip: Color,
    val onCoral: Color,

    // Fixed Semantic Study / Indigo Tokens
    val indigo: Color,
    val indigoDeep: Color,
    val indigoSoft: Color,

    // Hero card & bottom dock tokens
    val heroSurface: Color,
    val heroSurfaceElevated: Color,
    val heroInk: Color,
    val heroMutedInk: Color,
    val heroAccent: Color,
    val onHeroAccent: Color,
    val dockSurface: Color,

    // Neutral Structural Tokens
    val border: Color,
    val subtleSurface: Color,
    val keyShadow: Color,
    val isDark: Boolean,
    val atmosphere: AppThemeAtmosphere = AppThemeAtmosphere.NONE,
    val cardAccentBorder: Color? = null,

    // Translucent glass surface tokens (glacier/crystal themes)
    val isSpatialGlass: Boolean = false,
    val glassCardSurface: Color = Color.Unspecified,
    val glassSubtleSurface: Color = Color.Unspecified,
    val glassRimTop: Color = Color.Unspecified,
    val glassRimBottom: Color = Color.Unspecified,
    val glassSheenTop: Color = Color.Unspecified,
    val heroRimTop: Color = Color.Unspecified,
    val heroRimBottom: Color = Color.Unspecified,
    val dockActiveBg: Color = Color.Unspecified,
    val dockActiveInk: Color = Color.Unspecified,
    val dockInactiveInk: Color = Color.Unspecified
) {
    fun contentColorFor(fill: Color): Color {
        val luma = 0.299f * fill.red + 0.587f * fill.green + 0.114f * fill.blue
        return if (luma > 0.56f) Color(0xFF0B111C) else Color.White
    }

    fun lipColorFor(fill: Color): Color = Color(
        red = (fill.red * 0.74f).coerceIn(0f, 1f),
        green = (fill.green * 0.74f).coerceIn(0f, 1f),
        blue = (fill.blue * 0.74f).coerceIn(0f, 1f),
        alpha = fill.alpha
    )
}

val LocalNumSparkPalette = staticCompositionLocalOf {
    NumSparkPalette(
        emerald = AccentColorPreset.INDIGO.lightPrimary,
        emeraldDeep = AccentColorPreset.INDIGO.lightTextOnSoft,
        emeraldSoft = AccentColorPreset.INDIGO.lightSoft,
        accentLip = AccentColorPreset.INDIGO.lightLip,
        onAccent = AccentColorPreset.INDIGO.onLightPrimary,
        success = BrandSuccess,
        successDeep = BrandSuccessDeep,
        successSoft = BrandSuccessSoft,
        successLip = BrandSuccessLip,
        onSuccess = Color.White,
        sky = BrandSky,
        skyDeep = BrandSkyDeep,
        skySoft = BrandSkySoft,
        amber = BrandAmber,
        amberDeep = BrandAmberDeep,
        amberSoft = BrandAmberSoft,
        amberLip = BrandAmberLip,
        onAmber = Color(0xFF1F1503),
        coral = BrandCoral,
        coralDeep = BrandCoralDeep,
        coralSoft = BrandCoralSoft,
        coralLip = BrandCoralLip,
        onCoral = Color.White,
        indigo = BrandIndigo,
        indigoDeep = BrandIndigoDeep,
        indigoSoft = BrandIndigoSoft,
        heroSurface = HeroObsidian,
        heroSurfaceElevated = HeroObsidianElevated,
        heroInk = HeroObsidianInk,
        heroMutedInk = HeroObsidianMuted,
        heroAccent = AccentColorPreset.INDIGO.darkPrimary,
        onHeroAccent = AccentColorPreset.INDIGO.onDarkPrimary,
        dockSurface = Color(0xFF12151E),
        border = HairlineBorder,
        subtleSurface = SoftGrayContainer,
        keyShadow = Color(0xFFCFD4DF),
        isDark = false
    )
}

val NumSparkShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun NumSparkTheme(
    surfaceThemeId: String = SurfaceThemePreset.LIGHT_PAPER.id,
    accentColorId: String = AccentColorPreset.INDIGO.id,
    equippedThemeId: String = GameCatalog.DEFAULT_THEME_ID,
    darkThemeFallback: Boolean = false,
    content: @Composable () -> Unit
) {
    val atmosphere = AppThemeAtmosphere.fromThemeId(equippedThemeId)
    val surfacePreset = SurfaceThemePreset.fromId(surfaceThemeId, fallbackDark = darkThemeFallback)
    val accentPreset = AccentColorPreset.fromId(accentColorId)

    val isDark = when (atmosphere) {
        AppThemeAtmosphere.FREYA_BOREALIS_NIGHT -> true
        AppThemeAtmosphere.FREYA_GLACIER_PALACE -> false
        AppThemeAtmosphere.CINDERELLA_MIDNIGHT_BALL -> true
        AppThemeAtmosphere.CINDERELLA_GLASS_SLIPPER -> false
        AppThemeAtmosphere.AURELIA_LANTERN_NIGHT -> true
        AppThemeAtmosphere.AURELIA_SUNDROP_BLOOM -> false
        AppThemeAtmosphere.RUNE_NIGHT -> true
        AppThemeAtmosphere.REI_NIGHT -> true
        AppThemeAtmosphere.VESPA_NIGHT -> true
        AppThemeAtmosphere.RIO_NIGHT -> true
        AppThemeAtmosphere.AKARI_NIGHT -> true
        AppThemeAtmosphere.RUNE_DAWN -> false
        AppThemeAtmosphere.REI_DAWN -> false
        AppThemeAtmosphere.VESPA_DAWN -> false
        AppThemeAtmosphere.RIO_DAWN -> false
        AppThemeAtmosphere.AKARI_DAWN -> false
        AppThemeAtmosphere.WUKONG_HEAVEN_HAVOC -> true
        AppThemeAtmosphere.WUKONG_HUAGUOSHAN -> false
        AppThemeAtmosphere.NONE -> surfacePreset.isDark
    }

    val resolvedBg: Color
    val resolvedSurface: Color
    val resolvedSubtleSurface: Color
    val resolvedBorder: Color
    val resolvedOnBg: Color
    val resolvedOnSurface: Color
    val resolvedOnSurfaceVariant: Color
    val resolvedKeyShadow: Color
    val resolvedHeroSurface: Color
    val resolvedHeroSurfaceElevated: Color
    val resolvedDockSurface: Color
    val primaryMain: Color
    val onPrimaryMain: Color
    val primaryText: Color
    val primaryLip: Color
    val resolvedHeroAccent: Color
    val resolvedOnHeroAccent: Color
    val resolvedCardBorder: Color?
    val isSpatialGlass = atmosphere == AppThemeAtmosphere.FREYA_GLACIER_PALACE ||
        atmosphere == AppThemeAtmosphere.CINDERELLA_GLASS_SLIPPER
    val resolvedGlassCardSurface: Color
    val resolvedGlassSubtleSurface: Color
    val resolvedGlassRimTop: Color
    val resolvedGlassRimBottom: Color
    val resolvedGlassSheenTop: Color
    val resolvedHeroRimTop: Color
    val resolvedHeroRimBottom: Color
    val resolvedDockActiveBg: Color
    val resolvedDockActiveInk: Color
    val resolvedDockInactiveInk: Color

    when (atmosphere) {
        AppThemeAtmosphere.FREYA_BOREALIS_NIGHT -> {
            resolvedBg = Color(0xFF090A30)
            resolvedSurface = Color(0xFF131942)
            resolvedSubtleSurface = Color(0xFF202859)
            resolvedBorder = Color(0xFF214A78)
            resolvedOnBg = Color(0xFFF0FAFF)
            resolvedOnSurface = Color(0xFFF0FAFF)
            resolvedOnSurfaceVariant = Color(0xFFAAD8F5)
            resolvedKeyShadow = Color(0xFF020812)
            resolvedHeroSurface = Color(0xFF101440)
            resolvedHeroSurfaceElevated = Color(0xFF223469)
            resolvedDockSurface = Color(0xFF101534)
            primaryMain = Color(0xFF38BDF8)
            onPrimaryMain = Color(0xFF03192B)
            primaryText = Color(0xFFBAE6FD)
            primaryLip = Color(0xFF0284C7)
            resolvedHeroAccent = Color(0xFFFFCE69)
            resolvedOnHeroAccent = Color(0xFF042320)
            resolvedCardBorder = Color(0xFF67E8F9).copy(alpha = 0.24f)
            resolvedGlassCardSurface = Color.Unspecified
            resolvedGlassSubtleSurface = Color.Unspecified
            resolvedGlassRimTop = Color.Unspecified
            resolvedGlassRimBottom = Color.Unspecified
            resolvedGlassSheenTop = Color.Unspecified
            resolvedHeroRimTop = Color.Unspecified
            resolvedHeroRimBottom = Color.Unspecified
            resolvedDockActiveBg = Color.Unspecified
            resolvedDockActiveInk = Color.Unspecified
            resolvedDockInactiveInk = Color.Unspecified
        }
        AppThemeAtmosphere.FREYA_GLACIER_PALACE -> {
            resolvedBg = Color(0xFFEDEEFF)
            resolvedSurface = Color(0xFFFCFBFF)
            resolvedSubtleSurface = Color(0xFFE2E5FC)
            resolvedBorder = Color(0xFF38BDF8).copy(alpha = 0.48f)
            resolvedOnBg = Color(0xFF051428)
            resolvedOnSurface = Color(0xFF051428)
            resolvedOnSurfaceVariant = Color(0xFF1A3A5E)
            resolvedKeyShadow = Color(0xFFB3D4EE)
            resolvedHeroSurface = Color(0xFF17153B)
            resolvedHeroSurfaceElevated = Color(0xFF302D67)
            resolvedDockSurface = Color(0xFFF9FDFF).copy(alpha = 0.95f)
            primaryMain = Color(0xFF0284C7)
            onPrimaryMain = Color.White
            primaryText = Color(0xFF034E7B)
            primaryLip = Color(0xFF035E91)
            resolvedHeroAccent = Color(0xFF7DD3FC)
            resolvedOnHeroAccent = Color(0xFF041628)
            resolvedCardBorder = Color(0xFF38BDF8).copy(alpha = 0.46f)
            resolvedGlassCardSurface = Color(0xFFFAFDFF).copy(alpha = 0.94f)
            resolvedGlassSubtleSurface = Color(0xFFE1EFFB).copy(alpha = 0.92f)
            resolvedGlassRimTop = Color.White
            resolvedGlassRimBottom = Color(0xFF38BDF8).copy(alpha = 0.54f)
            resolvedGlassSheenTop = Color.White.copy(alpha = 0.24f)
            resolvedHeroRimTop = Color(0xFFBAE6FD).copy(alpha = 0.58f)
            resolvedHeroRimBottom = Color(0xFF38BDF8).copy(alpha = 0.28f)
            resolvedDockActiveBg = Color(0xFF0284C7)
            resolvedDockActiveInk = Color.White
            resolvedDockInactiveInk = Color(0xFF1E3F63)
        }
        AppThemeAtmosphere.CINDERELLA_MIDNIGHT_BALL -> {
            resolvedBg = Color(0xFF040A1A)
            resolvedSurface = Color(0xFF0B1836)
            resolvedSubtleSurface = Color(0xFF152754)
            resolvedBorder = Color(0xFF2D4B8E)
            resolvedOnBg = Color(0xFFF9FBFF)
            resolvedOnSurface = Color(0xFFF6F9FF)
            resolvedOnSurfaceVariant = Color(0xFFC2D6FA)
            resolvedKeyShadow = Color(0xFF020612)
            resolvedHeroSurface = Color(0xFF12275A)
            resolvedHeroSurfaceElevated = Color(0xFF1D3A7D)
            resolvedDockSurface = Color(0xFF0A1736)
            primaryMain = Color(0xFF60A5FA)
            onPrimaryMain = Color(0xFF04142E)
            primaryText = Color(0xFFBAE6FD)
            primaryLip = Color(0xFF2563EB)
            resolvedHeroAccent = Color(0xFFFDE68A)
            resolvedOnHeroAccent = Color(0xFF1F1402)
            resolvedCardBorder = Color(0xFFFDE68A).copy(alpha = 0.30f)
            resolvedGlassCardSurface = Color.Unspecified
            resolvedGlassSubtleSurface = Color.Unspecified
            resolvedGlassRimTop = Color.Unspecified
            resolvedGlassRimBottom = Color.Unspecified
            resolvedGlassSheenTop = Color.Unspecified
            resolvedHeroRimTop = Color.Unspecified
            resolvedHeroRimBottom = Color.Unspecified
            resolvedDockActiveBg = Color.Unspecified
            resolvedDockActiveInk = Color.Unspecified
            resolvedDockInactiveInk = Color.Unspecified
        }
        AppThemeAtmosphere.CINDERELLA_GLASS_SLIPPER -> {
            resolvedBg = Color(0xFFEAF1FD)
            resolvedSurface = Color(0xFFF8FBFF)
            resolvedSubtleSurface = Color(0xFFDFEBFC)
            resolvedBorder = Color(0xFF93C5FD).copy(alpha = 0.50f)
            resolvedOnBg = Color(0xFF07132C)
            resolvedOnSurface = Color(0xFF07132C)
            resolvedOnSurfaceVariant = Color(0xFF233E6B)
            resolvedKeyShadow = Color(0xFFB7CDF0)
            resolvedHeroSurface = Color(0xFF091A3E)
            resolvedHeroSurfaceElevated = Color(0xFF14316B)
            resolvedDockSurface = Color(0xFFF8FBFF).copy(alpha = 0.95f)
            primaryMain = Color(0xFF2563EB)
            onPrimaryMain = Color.White
            primaryText = Color(0xFF1E3A8A)
            primaryLip = Color(0xFF1D4ED8)
            resolvedHeroAccent = Color(0xFFFDE68A)
            resolvedOnHeroAccent = Color(0xFF1F1402)
            resolvedCardBorder = Color(0xFF93C5FD).copy(alpha = 0.50f)
            resolvedGlassCardSurface = Color(0xFFFAFCFF).copy(alpha = 0.94f)
            resolvedGlassSubtleSurface = Color(0xFFE2EDFC).copy(alpha = 0.92f)
            resolvedGlassRimTop = Color.White
            resolvedGlassRimBottom = Color(0xFF93C5FD).copy(alpha = 0.56f)
            resolvedGlassSheenTop = Color.White.copy(alpha = 0.26f)
            resolvedHeroRimTop = Color(0xFFFDE68A).copy(alpha = 0.58f)
            resolvedHeroRimBottom = Color(0xFF60A5FA).copy(alpha = 0.34f)
            resolvedDockActiveBg = Color(0xFF2563EB)
            resolvedDockActiveInk = Color.White
            resolvedDockInactiveInk = Color(0xFF294472)
        }
        AppThemeAtmosphere.AURELIA_LANTERN_NIGHT -> {
            resolvedBg = Color(0xFF120822)
            resolvedSurface = Color(0xFF1D1034)
            resolvedSubtleSurface = Color(0xFF2B184B)
            resolvedBorder = Color(0xFF4E3080)
            resolvedOnBg = Color(0xFFFFFBF2)
            resolvedOnSurface = Color(0xFFFFF9EA)
            resolvedOnSurfaceVariant = Color(0xFFD6BEEF)
            resolvedKeyShadow = Color(0xFF0A0415)
            resolvedHeroSurface = Color(0xFF231140)
            resolvedHeroSurfaceElevated = Color(0xFF341A5E)
            resolvedDockSurface = Color(0xFF1C0E36)
            primaryMain = Color(0xFFFBBF24)
            onPrimaryMain = Color(0xFF251202)
            primaryText = Color(0xFFFDE68A)
            primaryLip = Color(0xFFD97706)
            resolvedHeroAccent = Color(0xFFFBBF24)
            resolvedOnHeroAccent = Color(0xFF251202)
            resolvedCardBorder = Color(0xFFFBBF24).copy(alpha = 0.22f)
            resolvedGlassCardSurface = Color.Unspecified
            resolvedGlassSubtleSurface = Color.Unspecified
            resolvedGlassRimTop = Color.Unspecified
            resolvedGlassRimBottom = Color.Unspecified
            resolvedGlassSheenTop = Color.Unspecified
            resolvedHeroRimTop = Color.Unspecified
            resolvedHeroRimBottom = Color.Unspecified
            resolvedDockActiveBg = Color.Unspecified
            resolvedDockActiveInk = Color.Unspecified
            resolvedDockInactiveInk = Color.Unspecified
        }
        AppThemeAtmosphere.AURELIA_SUNDROP_BLOOM -> {
            resolvedBg = Color(0xFFFBF5EC)
            resolvedSurface = Color(0xFFFFFFFF)
            resolvedSubtleSurface = Color(0xFFF3E8FB)
            resolvedBorder = Color(0xFFE0CAF0)
            resolvedOnBg = Color(0xFF23113A)
            resolvedOnSurface = Color(0xFF23113A)
            resolvedOnSurfaceVariant = Color(0xFF6A5285)
            resolvedKeyShadow = Color(0xFFDDC8EB)
            resolvedHeroSurface = Color(0xFF241140)
            resolvedHeroSurfaceElevated = Color(0xFF361B5E)
            resolvedDockSurface = Color(0xFF241140)
            primaryMain = Color(0xFF8B35D6)
            onPrimaryMain = Color.White
            primaryText = Color(0xFF6B21A8)
            primaryLip = Color(0xFF6D28D9)
            resolvedHeroAccent = Color(0xFFFBBF24)
            resolvedOnHeroAccent = Color(0xFF251202)
            resolvedCardBorder = Color(0xFF9333EA).copy(alpha = 0.16f)
            resolvedGlassCardSurface = Color.Unspecified
            resolvedGlassSubtleSurface = Color.Unspecified
            resolvedGlassRimTop = Color.Unspecified
            resolvedGlassRimBottom = Color.Unspecified
            resolvedGlassSheenTop = Color.Unspecified
            resolvedHeroRimTop = Color.Unspecified
            resolvedHeroRimBottom = Color.Unspecified
            resolvedDockActiveBg = Color.Unspecified
            resolvedDockActiveInk = Color.Unspecified
            resolvedDockInactiveInk = Color.Unspecified
        }
        AppThemeAtmosphere.WUKONG_HEAVEN_HAVOC -> {
            // Havoc in Heaven (Danao Tiangong): Imperial Obsidian Lacquer, Crimson Velvet & Molten Gold
            resolvedBg = Color(0xFF0E0608)
            resolvedSurface = Color(0xFF1A0C10)
            resolvedSubtleSurface = Color(0xFF2B131A)
            resolvedBorder = Color(0xFF6B2430)
            resolvedOnBg = Color(0xFFFFFAF0)
            resolvedOnSurface = Color(0xFFFFF8EB)
            resolvedOnSurfaceVariant = Color(0xFFE7C2B2)
            resolvedKeyShadow = Color(0xFF070204)
            resolvedHeroSurface = Color(0xFF220E14)
            resolvedHeroSurfaceElevated = Color(0xFF35151E)
            resolvedDockSurface = Color(0xFF1B0C11)
            primaryMain = Color(0xFFF59E0B)
            onPrimaryMain = Color(0xFF1F0C02)
            primaryText = Color(0xFFFDE68A)
            primaryLip = Color(0xFFB45309)
            resolvedHeroAccent = Color(0xFFFDE047)
            resolvedOnHeroAccent = Color(0xFF210E02)
            resolvedCardBorder = Color(0xFFF59E0B).copy(alpha = 0.28f)
            resolvedGlassCardSurface = Color.Unspecified
            resolvedGlassSubtleSurface = Color.Unspecified
            resolvedGlassRimTop = Color.Unspecified
            resolvedGlassRimBottom = Color.Unspecified
            resolvedGlassSheenTop = Color.Unspecified
            resolvedHeroRimTop = Color.Unspecified
            resolvedHeroRimBottom = Color.Unspecified
            resolvedDockActiveBg = Color.Unspecified
            resolvedDockActiveInk = Color.Unspecified
            resolvedDockInactiveInk = Color.Unspecified
        }
        AppThemeAtmosphere.WUKONG_HUAGUOSHAN -> {
            // Flower-Fruit Peak (Huaguoshan): Sunlit Celadon Mist, Mountain Jade & Immortal Peach Gold
            resolvedBg = Color(0xFFEBF4F0)
            resolvedSurface = Color(0xFFFAFDFA)
            resolvedSubtleSurface = Color(0xFFDCECE5)
            resolvedBorder = Color(0xFF9AC9BA)
            resolvedOnBg = Color(0xFF0A201D)
            resolvedOnSurface = Color(0xFF0A201D)
            resolvedOnSurfaceVariant = Color(0xFF3B5E58)
            resolvedKeyShadow = Color(0xFFBBD7CC)
            resolvedHeroSurface = Color(0xFF0C2421)
            resolvedHeroSurfaceElevated = Color(0xFF163B36)
            resolvedDockSurface = Color(0xFF0E2623)
            primaryMain = Color(0xFF0F766E)
            onPrimaryMain = Color.White
            primaryText = Color(0xFF115E59)
            primaryLip = Color(0xFF0D5B55)
            resolvedHeroAccent = Color(0xFFFBBF24)
            resolvedOnHeroAccent = Color(0xFF1F1202)
            resolvedCardBorder = Color(0xFF0F766E).copy(alpha = 0.22f)
            resolvedGlassCardSurface = Color.Unspecified
            resolvedGlassSubtleSurface = Color.Unspecified
            resolvedGlassRimTop = Color.Unspecified
            resolvedGlassRimBottom = Color.Unspecified
            resolvedGlassSheenTop = Color.Unspecified
            resolvedHeroRimTop = Color.Unspecified
            resolvedHeroRimBottom = Color.Unspecified
            resolvedDockActiveBg = Color.Unspecified
            resolvedDockActiveInk = Color.Unspecified
            resolvedDockInactiveInk = Color.Unspecified
        }
        AppThemeAtmosphere.RUNE_NIGHT -> {
            resolvedBg = Color(0xFF120D26)
            resolvedSurface = Color(0xFF241738)
            resolvedSubtleSurface = Color(0xFF382450)
            resolvedBorder = Color(0xFF73588C)
            resolvedOnBg = Color(0xFFF1FAFF)
            resolvedOnSurface = Color(0xFFF1FAFF)
            resolvedOnSurfaceVariant = Color(0xFFB6D7EB)
            resolvedKeyShadow = Color(0xFF040A15)
            resolvedHeroSurface = Color(0xFF302049)
            resolvedHeroSurfaceElevated = Color(0xFF542F75)
            resolvedDockSurface = Color(0xFF211439)
            primaryMain = Color(0xFFDCB6FF)
            onPrimaryMain = Color(0xFF28143D)
            primaryText = Color(0xFFE5C8FF)
            primaryLip = Color(0xFF8542B1)
            resolvedHeroAccent = Color(0xFFFFD891)
            resolvedOnHeroAccent = Color(0xFF201544)
            resolvedCardBorder = Color(0xFFDCB6FF).copy(alpha = 0.28f)
            resolvedGlassCardSurface = Color.Unspecified
            resolvedGlassSubtleSurface = Color.Unspecified
            resolvedGlassRimTop = Color.Unspecified
            resolvedGlassRimBottom = Color.Unspecified
            resolvedGlassSheenTop = Color.Unspecified
            resolvedHeroRimTop = Color.Unspecified
            resolvedHeroRimBottom = Color.Unspecified
            resolvedDockActiveBg = Color.Unspecified
            resolvedDockActiveInk = Color.Unspecified
            resolvedDockInactiveInk = Color.Unspecified
        }
        AppThemeAtmosphere.RUNE_DAWN -> {
            resolvedBg = Color(0xFFFFF4F8)
            resolvedSurface = Color(0xFFFFFFFF)
            resolvedSubtleSurface = Color(0xFFFFE3EC)
            resolvedBorder = Color(0xFFDBA8C3)
            resolvedOnBg = Color(0xFF221939)
            resolvedOnSurface = Color(0xFF221939)
            resolvedOnSurfaceVariant = Color(0xFF544178)
            resolvedKeyShadow = Color(0xFFC5B6EB)
            resolvedHeroSurface = Color(0xFF25214A)
            resolvedHeroSurfaceElevated = Color(0xFF453D78)
            resolvedDockSurface = Color(0xFF201D41)
            primaryMain = Color(0xFF5839A2)
            onPrimaryMain = Color(0xFFFFFFFF)
            primaryText = Color(0xFF493183)
            primaryLip = Color(0xFF311861)
            resolvedHeroAccent = Color(0xFFFFD4AC)
            resolvedOnHeroAccent = Color(0xFF062C30)
            resolvedCardBorder = Color(0xFF6546AC).copy(alpha = 0.28f)
            resolvedGlassCardSurface = Color.Unspecified
            resolvedGlassSubtleSurface = Color.Unspecified
            resolvedGlassRimTop = Color.Unspecified
            resolvedGlassRimBottom = Color.Unspecified
            resolvedGlassSheenTop = Color.Unspecified
            resolvedHeroRimTop = Color.Unspecified
            resolvedHeroRimBottom = Color.Unspecified
            resolvedDockActiveBg = Color.Unspecified
            resolvedDockActiveInk = Color.Unspecified
            resolvedDockInactiveInk = Color.Unspecified
        }
        AppThemeAtmosphere.REI_NIGHT -> {
            resolvedBg = Color(0xFF081426)
            resolvedSurface = Color(0xFF10243A)
            resolvedSubtleSurface = Color(0xFF193650)
            resolvedBorder = Color(0xFF386581)
            resolvedOnBg = Color(0xFFF1FAFF)
            resolvedOnSurface = Color(0xFFF1FAFF)
            resolvedOnSurfaceVariant = Color(0xFFB6D7EB)
            resolvedKeyShadow = Color(0xFF040A15)
            resolvedHeroSurface = Color(0xFF0B2740)
            resolvedHeroSurfaceElevated = Color(0xFF16496A)
            resolvedDockSurface = Color(0xFF0C2037)
            primaryMain = Color(0xFF67F4EB)
            onPrimaryMain = Color(0xFF022932)
            primaryText = Color(0xFF8CF9F3)
            primaryLip = Color(0xFF147883)
            resolvedHeroAccent = Color(0xFFC2B2FF)
            resolvedOnHeroAccent = Color(0xFF201544)
            resolvedCardBorder = Color(0xFF67F4EB).copy(alpha = 0.28f)
            resolvedGlassCardSurface = Color.Unspecified
            resolvedGlassSubtleSurface = Color.Unspecified
            resolvedGlassRimTop = Color.Unspecified
            resolvedGlassRimBottom = Color.Unspecified
            resolvedGlassSheenTop = Color.Unspecified
            resolvedHeroRimTop = Color.Unspecified
            resolvedHeroRimBottom = Color.Unspecified
            resolvedDockActiveBg = Color.Unspecified
            resolvedDockActiveInk = Color.Unspecified
            resolvedDockInactiveInk = Color.Unspecified
        }
        AppThemeAtmosphere.REI_DAWN -> {
            resolvedBg = Color(0xFFF5F1FF)
            resolvedSurface = Color(0xFFFFFFFF)
            resolvedSubtleSurface = Color(0xFFE7E1FF)
            resolvedBorder = Color(0xFFB8AAE6)
            resolvedOnBg = Color(0xFF221939)
            resolvedOnSurface = Color(0xFF221939)
            resolvedOnSurfaceVariant = Color(0xFF544178)
            resolvedKeyShadow = Color(0xFFC5B6EB)
            resolvedHeroSurface = Color(0xFF25214A)
            resolvedHeroSurfaceElevated = Color(0xFF453D78)
            resolvedDockSurface = Color(0xFF201D41)
            primaryMain = Color(0xFF5839A2)
            onPrimaryMain = Color(0xFFFFFFFF)
            primaryText = Color(0xFF493183)
            primaryLip = Color(0xFF311861)
            resolvedHeroAccent = Color(0xFF87F6EC)
            resolvedOnHeroAccent = Color(0xFF062C30)
            resolvedCardBorder = Color(0xFF6546AC).copy(alpha = 0.28f)
            resolvedGlassCardSurface = Color.Unspecified
            resolvedGlassSubtleSurface = Color.Unspecified
            resolvedGlassRimTop = Color.Unspecified
            resolvedGlassRimBottom = Color.Unspecified
            resolvedGlassSheenTop = Color.Unspecified
            resolvedHeroRimTop = Color.Unspecified
            resolvedHeroRimBottom = Color.Unspecified
            resolvedDockActiveBg = Color.Unspecified
            resolvedDockActiveInk = Color.Unspecified
            resolvedDockInactiveInk = Color.Unspecified
        }
        AppThemeAtmosphere.VESPA_NIGHT -> {
            resolvedBg = Color(0xFF180C2D)
            resolvedSurface = Color(0xFF261537)
            resolvedSubtleSurface = Color(0xFF38214C)
            resolvedBorder = Color(0xFF78476E)
            resolvedOnBg = Color(0xFFFFF5FC)
            resolvedOnSurface = Color(0xFFFFF5FC)
            resolvedOnSurfaceVariant = Color(0xFFE7C4DF)
            resolvedKeyShadow = Color(0xFF0C0518)
            resolvedHeroSurface = Color(0xFF30153C)
            resolvedHeroSurfaceElevated = Color(0xFF562455)
            resolvedDockSurface = Color(0xFF281434)
            primaryMain = Color(0xFFFF79B8)
            onPrimaryMain = Color(0xFF340923)
            primaryText = Color(0xFFFF9DCC)
            primaryLip = Color(0xFFA81B68)
            resolvedHeroAccent = Color(0xFF70FFDB)
            resolvedOnHeroAccent = Color(0xFF002F22)
            resolvedCardBorder = Color(0xFFFF79B8).copy(alpha = 0.28f)
            resolvedGlassCardSurface = Color.Unspecified
            resolvedGlassSubtleSurface = Color.Unspecified
            resolvedGlassRimTop = Color.Unspecified
            resolvedGlassRimBottom = Color.Unspecified
            resolvedGlassSheenTop = Color.Unspecified
            resolvedHeroRimTop = Color.Unspecified
            resolvedHeroRimBottom = Color.Unspecified
            resolvedDockActiveBg = Color.Unspecified
            resolvedDockActiveInk = Color.Unspecified
            resolvedDockInactiveInk = Color.Unspecified
        }
        AppThemeAtmosphere.VESPA_DAWN -> {
            resolvedBg = Color(0xFFEFFFF8)
            resolvedSurface = Color(0xFFFFFFFF)
            resolvedSubtleSurface = Color(0xFFCFF8EA)
            resolvedBorder = Color(0xFF83CDB9)
            resolvedOnBg = Color(0xFF0B322E)
            resolvedOnSurface = Color(0xFF0B322E)
            resolvedOnSurfaceVariant = Color(0xFF275A50)
            resolvedKeyShadow = Color(0xFF97D5C0)
            resolvedHeroSurface = Color(0xFF13323F)
            resolvedHeroSurfaceElevated = Color(0xFF14544E)
            resolvedDockSurface = Color(0xFF102F37)
            primaryMain = Color(0xFF006454)
            onPrimaryMain = Color(0xFFFFFFFF)
            primaryText = Color(0xFF005A48)
            primaryLip = Color(0xFF003E32)
            resolvedHeroAccent = Color(0xFFFF91BD)
            resolvedOnHeroAccent = Color(0xFF390A28)
            resolvedCardBorder = Color(0xFF008668).copy(alpha = 0.28f)
            resolvedGlassCardSurface = Color.Unspecified
            resolvedGlassSubtleSurface = Color.Unspecified
            resolvedGlassRimTop = Color.Unspecified
            resolvedGlassRimBottom = Color.Unspecified
            resolvedGlassSheenTop = Color.Unspecified
            resolvedHeroRimTop = Color.Unspecified
            resolvedHeroRimBottom = Color.Unspecified
            resolvedDockActiveBg = Color.Unspecified
            resolvedDockActiveInk = Color.Unspecified
            resolvedDockInactiveInk = Color.Unspecified
        }
        AppThemeAtmosphere.RIO_NIGHT -> {
            resolvedBg = Color(0xFF080E2C)
            resolvedSurface = Color(0xFF111C41)
            resolvedSubtleSurface = Color(0xFF1D2D57)
            resolvedBorder = Color(0xFF405C85)
            resolvedOnBg = Color(0xFFF3FAFF)
            resolvedOnSurface = Color(0xFFF3FAFF)
            resolvedOnSurfaceVariant = Color(0xFFBDD5EB)
            resolvedKeyShadow = Color(0xFF03051B)
            resolvedHeroSurface = Color(0xFF101A46)
            resolvedHeroSurfaceElevated = Color(0xFF1D3473)
            resolvedDockSurface = Color(0xFF101936)
            primaryMain = Color(0xFF45EAFF)
            onPrimaryMain = Color(0xFF041B32)
            primaryText = Color(0xFF85F6FF)
            primaryLip = Color(0xFF09859E)
            resolvedHeroAccent = Color(0xFFFFA550)
            resolvedOnHeroAccent = Color(0xFF2C1105)
            resolvedCardBorder = Color(0xFF53DFF9).copy(alpha = 0.28f)
            resolvedGlassCardSurface = Color.Unspecified
            resolvedGlassSubtleSurface = Color.Unspecified
            resolvedGlassRimTop = Color.Unspecified
            resolvedGlassRimBottom = Color.Unspecified
            resolvedGlassSheenTop = Color.Unspecified
            resolvedHeroRimTop = Color.Unspecified
            resolvedHeroRimBottom = Color.Unspecified
            resolvedDockActiveBg = Color.Unspecified
            resolvedDockActiveInk = Color.Unspecified
            resolvedDockInactiveInk = Color.Unspecified
        }
        AppThemeAtmosphere.RIO_DAWN -> {
            resolvedBg = Color(0xFFEFFBFF)
            resolvedSurface = Color(0xFFFFFFFF)
            resolvedSubtleSurface = Color(0xFFD5F5F6)
            resolvedBorder = Color(0xFF90CDD3)
            resolvedOnBg = Color(0xFF092444)
            resolvedOnSurface = Color(0xFF092444)
            resolvedOnSurfaceVariant = Color(0xFF34566B)
            resolvedKeyShadow = Color(0xFFA6CEDE)
            resolvedHeroSurface = Color(0xFF102655)
            resolvedHeroSurfaceElevated = Color(0xFF164577)
            resolvedDockSurface = Color(0xFF0F2545)
            primaryMain = Color(0xFF006778)
            onPrimaryMain = Color(0xFFFFFFFF)
            primaryText = Color(0xFF005D70)
            primaryLip = Color(0xFF003D57)
            resolvedHeroAccent = Color(0xFFFFAC60)
            resolvedOnHeroAccent = Color(0xFF301407)
            resolvedCardBorder = Color(0xFF007E96).copy(alpha = 0.28f)
            resolvedGlassCardSurface = Color.Unspecified
            resolvedGlassSubtleSurface = Color.Unspecified
            resolvedGlassRimTop = Color.Unspecified
            resolvedGlassRimBottom = Color.Unspecified
            resolvedGlassSheenTop = Color.Unspecified
            resolvedHeroRimTop = Color.Unspecified
            resolvedHeroRimBottom = Color.Unspecified
            resolvedDockActiveBg = Color.Unspecified
            resolvedDockActiveInk = Color.Unspecified
            resolvedDockInactiveInk = Color.Unspecified
        }
        AppThemeAtmosphere.AKARI_NIGHT -> {
            resolvedBg = Color(0xFF170F27)
            resolvedSurface = Color(0xFF26182F)
            resolvedSubtleSurface = Color(0xFF39233F)
            resolvedBorder = Color(0xFF703F58)
            resolvedOnBg = Color(0xFFFFF6EB)
            resolvedOnSurface = Color(0xFFFFF6EB)
            resolvedOnSurfaceVariant = Color(0xFFEBC8D3)
            resolvedKeyShadow = Color(0xFF0D0618)
            resolvedHeroSurface = Color(0xFF291433)
            resolvedHeroSurfaceElevated = Color(0xFF44203E)
            resolvedDockSurface = Color(0xFF24132F)
            primaryMain = Color(0xFFFFAA76)
            onPrimaryMain = Color(0xFF37152C)
            primaryText = Color(0xFFFFD195)
            primaryLip = Color(0xFFD25859)
            resolvedHeroAccent = Color(0xFFFFD589)
            resolvedOnHeroAccent = Color(0xFF361428)
            resolvedCardBorder = Color(0xFFFFB078).copy(alpha = 0.28f)
            resolvedGlassCardSurface = Color.Unspecified
            resolvedGlassSubtleSurface = Color.Unspecified
            resolvedGlassRimTop = Color.Unspecified
            resolvedGlassRimBottom = Color.Unspecified
            resolvedGlassSheenTop = Color.Unspecified
            resolvedHeroRimTop = Color.Unspecified
            resolvedHeroRimBottom = Color.Unspecified
            resolvedDockActiveBg = Color.Unspecified
            resolvedDockActiveInk = Color.Unspecified
            resolvedDockInactiveInk = Color.Unspecified
        }
        AppThemeAtmosphere.AKARI_DAWN -> {
            resolvedBg = Color(0xFFFFF4EB)
            resolvedSurface = Color(0xFFFFFCF7)
            resolvedSubtleSurface = Color(0xFFFCE4E4)
            resolvedBorder = Color(0xFFEDB2BC)
            resolvedOnBg = Color(0xFF40152B)
            resolvedOnSurface = Color(0xFF40152B)
            resolvedOnSurfaceVariant = Color(0xFF794257)
            resolvedKeyShadow = Color(0xFFEBC4C0)
            resolvedHeroSurface = Color(0xFF40152B)
            resolvedHeroSurfaceElevated = Color(0xFF6F294A)
            resolvedDockSurface = Color(0xFF40152B)
            primaryMain = Color(0xFFB12C56)
            onPrimaryMain = Color(0xFFFFFFFF)
            primaryText = Color(0xFF971B48)
            primaryLip = Color(0xFF751637)
            resolvedHeroAccent = Color(0xFFFFCDA4)
            resolvedOnHeroAccent = Color(0xFF40152B)
            resolvedCardBorder = Color(0xFFB12C56).copy(alpha = 0.28f)
            resolvedGlassCardSurface = Color.Unspecified
            resolvedGlassSubtleSurface = Color.Unspecified
            resolvedGlassRimTop = Color.Unspecified
            resolvedGlassRimBottom = Color.Unspecified
            resolvedGlassSheenTop = Color.Unspecified
            resolvedHeroRimTop = Color.Unspecified
            resolvedHeroRimBottom = Color.Unspecified
            resolvedDockActiveBg = Color.Unspecified
            resolvedDockActiveInk = Color.Unspecified
            resolvedDockInactiveInk = Color.Unspecified
        }
        AppThemeAtmosphere.NONE -> {
            resolvedBg = surfacePreset.background
            resolvedSurface = surfacePreset.surface
            resolvedSubtleSurface = surfacePreset.subtleSurface
            resolvedBorder = surfacePreset.border
            resolvedOnBg = surfacePreset.onBackground
            resolvedOnSurface = surfacePreset.onSurface
            resolvedOnSurfaceVariant = surfacePreset.onSurfaceVariant
            resolvedKeyShadow = surfacePreset.keyShadow
            resolvedHeroSurface = surfacePreset.heroSurface
            resolvedHeroSurfaceElevated = surfacePreset.heroSurfaceElevated
            resolvedDockSurface = surfacePreset.dockSurface
            primaryMain = if (isDark) accentPreset.darkPrimary else accentPreset.lightPrimary
            onPrimaryMain = if (isDark) accentPreset.onDarkPrimary else accentPreset.onLightPrimary
            primaryText = if (isDark) accentPreset.darkTextOnSoft else accentPreset.lightTextOnSoft
            primaryLip = if (isDark) accentPreset.darkLip else accentPreset.lightLip
            resolvedHeroAccent = accentPreset.darkPrimary
            resolvedOnHeroAccent = accentPreset.onDarkPrimary
            resolvedCardBorder = null
            resolvedGlassCardSurface = Color.Unspecified
            resolvedGlassSubtleSurface = Color.Unspecified
            resolvedGlassRimTop = Color.Unspecified
            resolvedGlassRimBottom = Color.Unspecified
            resolvedGlassSheenTop = Color.Unspecified
            resolvedHeroRimTop = Color.Unspecified
            resolvedHeroRimBottom = Color.Unspecified
            resolvedDockActiveBg = Color.Unspecified
            resolvedDockActiveInk = Color.Unspecified
            resolvedDockInactiveInk = Color.Unspecified
        }
    }

    fun softTint(accent: Color, lightAlpha: Float = 0.10f, darkAlpha: Float = 0.18f): Color {
        val alpha = if (isDark) darkAlpha else lightAlpha
        val r = accent.red * alpha + resolvedSurface.red * (1f - alpha)
        val g = accent.green * alpha + resolvedSurface.green * (1f - alpha)
        val b = accent.blue * alpha + resolvedSurface.blue * (1f - alpha)
        return Color(r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f), 1f)
    }

    val primarySoft = softTint(primaryMain, lightAlpha = 0.12f, darkAlpha = 0.22f)
    val successMain = if (isDark) Color(0xFF34D399) else BrandSuccess
    val skyMain = if (isDark) Color(0xFF38BDF8) else BrandSky
    val amberMain = if (isDark) Color(0xFFFBBF24) else BrandAmber
    val coralMain = if (isDark) Color(0xFFF87171) else BrandCoral
    val indigoMain = when (atmosphere) {
        AppThemeAtmosphere.FREYA_BOREALIS_NIGHT -> Color(0xFF5EEAD4)
        AppThemeAtmosphere.FREYA_GLACIER_PALACE -> Color(0xFF0EA5E9)
        AppThemeAtmosphere.CINDERELLA_MIDNIGHT_BALL -> Color(0xFF60A5FA)
        AppThemeAtmosphere.CINDERELLA_GLASS_SLIPPER -> Color(0xFF3B82F6)
        AppThemeAtmosphere.AURELIA_LANTERN_NIGHT -> Color(0xFFC084FC)
        AppThemeAtmosphere.AURELIA_SUNDROP_BLOOM -> Color(0xFF9333EA)
        AppThemeAtmosphere.WUKONG_HEAVEN_HAVOC -> Color(0xFFF87171)
        AppThemeAtmosphere.WUKONG_HUAGUOSHAN -> Color(0xFF0D9488)
        AppThemeAtmosphere.RUNE_NIGHT -> Color(0xFFEACBFF)
        AppThemeAtmosphere.REI_NIGHT -> Color(0xFF75F9EF)
        AppThemeAtmosphere.VESPA_NIGHT -> Color(0xFFFF80BD)
        AppThemeAtmosphere.RIO_NIGHT -> Color(0xFF54EDFF)
        AppThemeAtmosphere.AKARI_NIGHT -> Color(0xFFFF94AB)
        AppThemeAtmosphere.RUNE_DAWN -> Color(0xFF503599)
        AppThemeAtmosphere.REI_DAWN -> Color(0xFF503599)
        AppThemeAtmosphere.VESPA_DAWN -> Color(0xFF00654F)
        AppThemeAtmosphere.RIO_DAWN -> Color(0xFF006879)
        AppThemeAtmosphere.AKARI_DAWN -> Color(0xFFAC285B)
        AppThemeAtmosphere.NONE -> if (isDark) Color(0xFF8BA0FF) else BrandIndigo
    }

    val successSoftHarmonized = softTint(successMain, lightAlpha = 0.11f, darkAlpha = 0.18f)
    val skySoftHarmonized = softTint(skyMain, lightAlpha = 0.10f, darkAlpha = 0.18f)
    val amberSoftHarmonized = softTint(amberMain, lightAlpha = 0.14f, darkAlpha = 0.19f)
    val coralSoftHarmonized = softTint(coralMain, lightAlpha = 0.10f, darkAlpha = 0.18f)
    val indigoSoftHarmonized = softTint(indigoMain, lightAlpha = 0.10f, darkAlpha = 0.18f)

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = primaryMain,
            onPrimary = onPrimaryMain,
            primaryContainer = primarySoft,
            onPrimaryContainer = primaryText,
            secondary = skyMain,
            onSecondary = Color(0xFF061524),
            secondaryContainer = skySoftHarmonized,
            onSecondaryContainer = Color(0xFF7DD3FC),
            tertiary = amberMain,
            onTertiary = Color(0xFF1F1503),
            tertiaryContainer = amberSoftHarmonized,
            onTertiaryContainer = Color(0xFFFDE068),
            error = coralMain,
            onError = Color(0xFF26070A),
            background = resolvedBg,
            onBackground = resolvedOnBg,
            surface = resolvedSurface,
            onSurface = resolvedOnSurface,
            surfaceVariant = resolvedSubtleSurface,
            onSurfaceVariant = resolvedOnSurfaceVariant,
            outline = resolvedBorder
        )
    } else {
        lightColorScheme(
            primary = primaryMain,
            onPrimary = onPrimaryMain,
            primaryContainer = primarySoft,
            onPrimaryContainer = primaryText,
            secondary = skyMain,
            onSecondary = Color.White,
            secondaryContainer = skySoftHarmonized,
            onSecondaryContainer = BrandSkyDeep,
            tertiary = amberMain,
            onTertiary = Color(0xFF1F1503),
            tertiaryContainer = amberSoftHarmonized,
            onTertiaryContainer = BrandAmberDeep,
            error = coralMain,
            onError = Color.White,
            background = resolvedBg,
            onBackground = resolvedOnBg,
            surface = resolvedSurface,
            onSurface = resolvedOnSurface,
            surfaceVariant = resolvedSubtleSurface,
            onSurfaceVariant = resolvedOnSurfaceVariant,
            outline = resolvedBorder
        )
    }

    val extra = if (isDark) {
        NumSparkPalette(
            emerald = primaryMain,
            emeraldDeep = primaryText,
            emeraldSoft = primarySoft,
            accentLip = primaryLip,
            onAccent = onPrimaryMain,
            success = successMain,
            successDeep = Color(0xFF7AEAB4),
            successSoft = successSoftHarmonized,
            successLip = Color(0xFF189458),
            onSuccess = Color(0xFF052113),
            sky = skyMain,
            skyDeep = Color(0xFF7DD3FC),
            skySoft = skySoftHarmonized,
            amber = amberMain,
            amberDeep = Color(0xFFFDE068),
            amberSoft = amberSoftHarmonized,
            amberLip = Color(0xFFB5820E),
            onAmber = Color(0xFF1F1503),
            coral = coralMain,
            coralDeep = Color(0xFFFCA5A5),
            coralSoft = coralSoftHarmonized,
            coralLip = Color(0xFFB83B45),
            onCoral = Color(0xFF26070A),
            indigo = indigoMain,
            indigoDeep = when (atmosphere) {
                AppThemeAtmosphere.FREYA_BOREALIS_NIGHT -> Color(0xFF99F6E4)
                AppThemeAtmosphere.CINDERELLA_MIDNIGHT_BALL -> Color(0xFFBAE6FD)
                AppThemeAtmosphere.AURELIA_LANTERN_NIGHT -> Color(0xFFE9D5FF)
                AppThemeAtmosphere.WUKONG_HEAVEN_HAVOC -> Color(0xFFFDE68A)
                else -> Color(0xFFC7D2FE)
            },
            indigoSoft = indigoSoftHarmonized,
            heroSurface = resolvedHeroSurface,
            heroSurfaceElevated = resolvedHeroSurfaceElevated,
            heroInk = HeroObsidianInk,
            heroMutedInk = when (atmosphere) {
                AppThemeAtmosphere.FREYA_BOREALIS_NIGHT -> Color(0xFFAAD8F5)
                AppThemeAtmosphere.CINDERELLA_MIDNIGHT_BALL -> Color(0xFFC5D7FA)
                AppThemeAtmosphere.AURELIA_LANTERN_NIGHT -> Color(0xFFCDB4EB)
                AppThemeAtmosphere.WUKONG_HEAVEN_HAVOC -> Color(0xFFEBC8B8)
                else -> HeroObsidianMuted
            },
            heroAccent = resolvedHeroAccent,
            onHeroAccent = resolvedOnHeroAccent,
            dockSurface = resolvedDockSurface,
            border = resolvedBorder,
            subtleSurface = resolvedSubtleSurface,
            keyShadow = resolvedKeyShadow,
            isDark = true,
            atmosphere = atmosphere,
            cardAccentBorder = resolvedCardBorder,
            isSpatialGlass = isSpatialGlass,
            glassCardSurface = resolvedGlassCardSurface,
            glassSubtleSurface = resolvedGlassSubtleSurface,
            glassRimTop = resolvedGlassRimTop,
            glassRimBottom = resolvedGlassRimBottom,
            glassSheenTop = resolvedGlassSheenTop,
            heroRimTop = resolvedHeroRimTop,
            heroRimBottom = resolvedHeroRimBottom,
            dockActiveBg = resolvedDockActiveBg,
            dockActiveInk = resolvedDockActiveInk,
            dockInactiveInk = resolvedDockInactiveInk
        )
    } else {
        NumSparkPalette(
            emerald = primaryMain,
            emeraldDeep = primaryText,
            emeraldSoft = primarySoft,
            accentLip = primaryLip,
            onAccent = onPrimaryMain,
            success = successMain,
            successDeep = BrandSuccessDeep,
            successSoft = successSoftHarmonized,
            successLip = BrandSuccessLip,
            onSuccess = Color.White,
            sky = skyMain,
            skyDeep = when (atmosphere) {
                AppThemeAtmosphere.FREYA_GLACIER_PALACE -> Color(0xFF034E7B)
                AppThemeAtmosphere.CINDERELLA_GLASS_SLIPPER -> Color(0xFF1E3A8A)
                else -> BrandSkyDeep
            },
            skySoft = skySoftHarmonized,
            amber = amberMain,
            amberDeep = BrandAmberDeep,
            amberSoft = amberSoftHarmonized,
            amberLip = BrandAmberLip,
            onAmber = Color(0xFF1F1503),
            coral = coralMain,
            coralDeep = BrandCoralDeep,
            coralSoft = coralSoftHarmonized,
            coralLip = BrandCoralLip,
            onCoral = Color.White,
            indigo = indigoMain,
            indigoDeep = when (atmosphere) {
                AppThemeAtmosphere.FREYA_GLACIER_PALACE -> Color(0xFF034E7B)
                AppThemeAtmosphere.CINDERELLA_GLASS_SLIPPER -> Color(0xFF1E3A8A)
                AppThemeAtmosphere.WUKONG_HUAGUOSHAN -> Color(0xFF115E59)
                else -> BrandIndigoDeep
            },
            indigoSoft = indigoSoftHarmonized,
            heroSurface = resolvedHeroSurface,
            heroSurfaceElevated = resolvedHeroSurfaceElevated,
            heroInk = HeroObsidianInk,
            heroMutedInk = when (atmosphere) {
                AppThemeAtmosphere.FREYA_GLACIER_PALACE -> Color(0xFFD8F1FF)
                AppThemeAtmosphere.CINDERELLA_GLASS_SLIPPER -> Color(0xFFDCEAFE)
                AppThemeAtmosphere.AURELIA_SUNDROP_BLOOM -> Color(0xFFD5BCEA)
                AppThemeAtmosphere.WUKONG_HUAGUOSHAN -> Color(0xFFB7DDD5)
                else -> HeroObsidianMuted
            },
            heroAccent = resolvedHeroAccent,
            onHeroAccent = resolvedOnHeroAccent,
            dockSurface = resolvedDockSurface,
            border = resolvedBorder,
            subtleSurface = resolvedSubtleSurface,
            keyShadow = resolvedKeyShadow,
            isDark = false,
            atmosphere = atmosphere,
            cardAccentBorder = resolvedCardBorder,
            isSpatialGlass = isSpatialGlass,
            glassCardSurface = resolvedGlassCardSurface,
            glassSubtleSurface = resolvedGlassSubtleSurface,
            glassRimTop = resolvedGlassRimTop,
            glassRimBottom = resolvedGlassRimBottom,
            glassSheenTop = resolvedGlassSheenTop,
            heroRimTop = resolvedHeroRimTop,
            heroRimBottom = resolvedHeroRimBottom,
            dockActiveBg = resolvedDockActiveBg,
            dockActiveInk = resolvedDockActiveInk,
            dockInactiveInk = resolvedDockInactiveInk
        )
    }

    CompositionLocalProvider(LocalNumSparkPalette provides extra) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = NumSparkTypography,
            shapes = NumSparkShapes,
            content = content
        )
    }
}
