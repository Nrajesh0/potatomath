package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.SoundPool
import com.example.data.model.GameCatalog
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadFactory
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Selectable UI and gameplay sound packs.
 */
enum class SoundPackPreset(
    val id: String,
    val label: String,
    val subtitle: String
) {
    CRYSTAL("crystal", "Celesta Bells", "Crisp celesta bells & major-3rd chimes"),
    ARCADE("arcade", "Retro 8-Bit", "Classic chiptune coins, power-ups & arcade chimes"),
    WOOD("wood", "Kalimba", "Bouncy thumb-piano & tactile bubble pops"),
    CYBER("cyber", "Sci-Fi HUD", "Plasma synths, sub-drops & target locks"),
    MINIMAL("minimal", "Zen ASMR", "Mechanical key thocks & warm electric piano");

    companion object {
        fun fromId(id: String?): SoundPackPreset =
            entries.firstOrNull { it.id == id } ?: CRYSTAL
    }
}

/**
 * Offline procedural audio and formant mascot voice synthesizer backed by SoundPool
 * with an AudioTrack streaming fallback.
 */
object SoundEffectEngine {
    internal fun audible(enabled: Boolean, volume: Float) = enabled && volume > 0.005f

    private fun canPreload() = audible(enabled, sfxVolume)

    private const val SAMPLE_RATE = 44100
    private const val CACHE_DIR_NAME = "numspark_sfx_v10"
    private const val MAX_FALLBACK_VOICES = 4
    private const val MAX_LOADED_PACKS = 2

    private fun createIdleTimeoutPool(namePrefix: String, maxThreads: Int): ThreadPoolExecutor {
        val threadNum = AtomicInteger(1)
        val factory = ThreadFactory { runnable ->
            Thread(runnable, "$namePrefix-${threadNum.getAndIncrement()}").apply {
                isDaemon = true
            }
        }
        return ThreadPoolExecutor(
            maxThreads,
            maxThreads,
            30L,
            TimeUnit.SECONDS,
            LinkedBlockingQueue(),
            factory
        ).apply {
            allowCoreThreadTimeOut(true)
        }
    }

    // One queue owns synthesis, publication and eviction for every pack.
    private val packLoadExecutor = createIdleTimeoutPool("sfx-pack", 1)
    private val fallbackExecutor = createIdleTimeoutPool("sfx-fallback", MAX_FALLBACK_VOICES)
    private val activeFallbackVoices = AtomicInteger(0)
    private val lastTapAtMs = AtomicLong(0L)
    private val tapCounter = AtomicInteger(0)
    private val initialized = AtomicBoolean(false)

    @Volatile
    var enabled: Boolean = true

    @Volatile
    var sfxVolume: Float = 0.85f

    @Volatile
    var mascotVoicesEnabled: Boolean = true

    @Volatile
    var isForeground: Boolean = true

    @Volatile
    var currentPack: SoundPackPreset = SoundPackPreset.CRYSTAL
        private set

    @Volatile
    private var appCacheDir: File? = null

    @Volatile
    private var soundPool: SoundPool? = null

    private val clipIds = ConcurrentHashMap<String, Int>()
    private val loadedSampleIds = ConcurrentHashMap.newKeySet<Int>()
    private val loadedPacks = ConcurrentHashMap.newKeySet<String>()
    private val loadedMascots = ConcurrentHashMap.newKeySet<String>()
    private val loadedPackOrder = kotlin.collections.ArrayDeque<String>()
    private val packOrderLock = Any()

    @Volatile
    private var preferredMascotId: String = "mascot_pip"

    private const val COMBO_STEPS = 8

    private val mascotIds = listOf(
        "mascot_pip",
        "mascot_mochi",
        "mascot_kibo",
        "mascot_astro",
        "mascot_bloop",
        "mascot_frost_queen",
        "mascot_cinderella",
        "mascot_aurelia",
        "mascot_wukong",
        GameCatalog.AKARI_MASCOT_ID,
        GameCatalog.RUNE_MASCOT_ID,
        GameCatalog.REI_MASCOT_ID,
        GameCatalog.VESPA_MASCOT_ID,
        GameCatalog.RIO_MASCOT_ID
    )

    private fun isFourVariantPrincess(id: String): Boolean =
        id == "mascot_frost_queen" || id == "mascot_cinderella" || id == "mascot_aurelia" || id == "mascot_wukong"

    private enum class SynthInstrument {
        CELESTA_BELL,    // Mallet transient + celesta fundamental + bell shimmer
        NES_PULSE_25,    // 25% duty cycle pulse wave
        NES_SQUARE_50,   // 50% square wave + triangle sub
        KALIMBA_TINE,    // Thumb-piano metallic tine + warm resonator
        PLASMA_SYNTH,    // Dual-detuned FM saw + sub punch
        RHODES_CHORD,    // Warm electric piano with gentle tremolo
        OCARINA_WOOD,    // Woodwind flute/owl voice
        LIQUID_HARP      // Soft FM water harp
    }

    private data class NoteEvent(
        val freqHz: Double,
        val startMs: Int,
        val durationMs: Int,
        val instrument: SynthInstrument,
        val gain: Double = 0.72,
        val slideToHz: Double = freqHz,
        val attackMs: Double = 3.0,
        val malletClick: Double = 0.0
    )

    private data class FormantSyllable(
        val startHz: Double,
        val endHz: Double,
        val startMs: Int,
        val durationMs: Int,
        val f1StartHz: Double,
        val f1EndHz: Double,
        val f2StartHz: Double,
        val f2EndHz: Double,
        val gain: Double = 0.78,
        val vibratoHz: Double = 6.0,
        val vibratoDepth: Double = 0.018,
        val flutterHz: Double = 0.0,
        val flutterDepth: Double = 0.0,
        val breathiness: Double = 0.08,
        val curveExp: Double = 1.0
    )

    fun bindContext(context: Context) {
        if (!initialized.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        packLoadExecutor.execute {
            try {
                // Clean up obsolete audio cache folders from older versions
                for (oldName in listOf("numspark_sfx_v2", "numspark_sfx_v3", "numspark_sfx_v4", "numspark_sfx_v5", "numspark_sfx_v6", "numspark_sfx_v7", "numspark_sfx_v8", "numspark_sfx_v9")) {
                    try {
                        File(appContext.cacheDir, oldName).deleteRecursively()
                    } catch (_: Throwable) {
                    }
                }

                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()

                val pool = SoundPool.Builder()
                    .setMaxStreams(12)
                    .setAudioAttributes(attrs)
                    .build()

                pool.setOnLoadCompleteListener { _, sampleId, status ->
                    if (status == 0) {
                        loadedSampleIds.add(sampleId)
                    } else {
                        // Queue after load() publishes its ID. Do not remove a newer sample.
                        packLoadExecutor.execute {
                            val key = clipIds.entries.firstOrNull { it.value == sampleId }?.key
                            if (key != null && clipIds.remove(key, sampleId)) {
                                when {
                                    key.startsWith("voice_") ->
                                        loadedMascots.remove(key.removePrefix("voice_").substringBeforeLast('_'))
                                    key.startsWith("unlock_") -> loadedMascots.remove(key.removePrefix("unlock_"))
                                }
                            }
                        }
                    }
                }
                soundPool = pool
                val dir = File(appContext.cacheDir, CACHE_DIR_NAME).apply { mkdirs() }
                appCacheDir = dir

                // 1. Preload active Sound Pack immediately so taps & chimes have zero latency.
                // Other packs are lazy-loaded on demand when switched in Settings.
                val active = currentPack
                preloadPackInternal(pool, dir, active)

                // 2. Preload only the active mascot's voices on cold start to avoid
                // synthesizing ~35-40 unused mascot clips and inflating SoundPool heap.
                // Other mascots lazy-load on demand when equipped or previewed.
                preloadMascotInternal(pool, dir, preferredMascotId)
            } catch (_: Throwable) {
                initialized.set(false)
            }
        }
    }

    fun preloadMascotVoices(mascotId: String) {
        val resolvedId = resolveAllowedMascotId(mascotId)
        preferredMascotId = resolvedId
        if (!canPreload() || loadedMascots.contains(resolvedId)) return
        val pool = soundPool ?: return
        val dir = appCacheDir ?: return
        packLoadExecutor.execute {
            preloadMascotInternal(pool, dir, resolvedId)
        }
    }

    private fun resolveAllowedMascotId(mascotId: String?): String {
        val effectiveInput = when {
            !GameCatalog.isAureliaEventActive && mascotId == GameCatalog.AURELIA_MASCOT_ID -> "mascot_pip"
            !GameCatalog.isCinderellaEventActive && mascotId == GameCatalog.CINDERELLA_MASCOT_ID -> "mascot_pip"
            !GameCatalog.unreleasedCompanionsEnabled && mascotId == GameCatalog.RUNE_MASCOT_ID -> "mascot_pip"
            !GameCatalog.unreleasedCompanionsEnabled && mascotId == GameCatalog.REI_MASCOT_ID -> "mascot_pip"
            !GameCatalog.unreleasedCompanionsEnabled && mascotId == GameCatalog.VESPA_MASCOT_ID -> "mascot_pip"
            !GameCatalog.isRioEventActive && mascotId == GameCatalog.RIO_MASCOT_ID -> "mascot_pip"
            !GameCatalog.isAkariEventActive && mascotId == GameCatalog.AKARI_MASCOT_ID -> "mascot_pip"
            !GameCatalog.isWukongEventActive && mascotId == GameCatalog.WUKONG_MASCOT_ID -> "mascot_pip"
            else -> mascotId
        }
        return if (effectiveInput != null && effectiveInput in mascotIds) effectiveInput else "mascot_pip"
    }

    private fun preloadMascotInternal(pool: SoundPool, dir: File, mascotId: String) {
        val resolvedId = resolveAllowedMascotId(mascotId)
        loadMascotSamples(pool, dir, resolvedId)
    }

    // Redemption and equip share the same serialized registry, even when queued together.
    private fun loadMascotSamples(pool: SoundPool, dir: File, resolvedId: String) {
        if (!canPreload() || resolvedId in loadedMascots) return
        try {
            val voices = mascotVoicesEnabled
            val maxVariant = if (isFourVariantPrincess(resolvedId)) 3 else 2
            if (voices) {
                for (variant in 0..maxVariant) {
                    preloadClip(pool, dir, "voice_${resolvedId}_$variant") { synthMascotVoice(resolvedId, variant) }
                }
            }
            val unlock = "unlock_$resolvedId"
            preloadClip(pool, dir, unlock) { synthMascotUnlockFanfare(resolvedId) }
            // Re-enabling speech must still load voices even if the fanfare is ready.
            if (voices && clipIds.containsKey(unlock) &&
                (0..maxVariant).all { clipIds.containsKey("voice_${resolvedId}_$it") }) {
                loadedMascots.add(resolvedId)
            }
        } catch (_: Throwable) {
            loadedMascots.remove(resolvedId)
        }
    }

    fun onPause() {
        isForeground = false
        try {
            soundPool?.autoPause()
        } catch (_: Throwable) {
        }
    }

    fun onResume() {
        isForeground = true
        try {
            soundPool?.autoResume()
        } catch (_: Throwable) {
        }
    }

    fun setSoundPack(packId: String) {
        val next = SoundPackPreset.fromId(packId)
        synchronized(packOrderLock) {
            if (loadedPacks.contains(next.id)) {
                loadedPackOrder.remove(next.id)
                loadedPackOrder.addLast(next.id)
            }
        }
        if (currentPack == next && loadedPacks.contains(next.id)) return
        currentPack = next
        val pool = soundPool
        val dir = appCacheDir
        if (canPreload() && pool != null && dir != null && !loadedPacks.contains(next.id)) {
            packLoadExecutor.execute {
                preloadPackInternal(pool, dir, next)
                trimInactivePacks(pool, activePackId = currentPack.id)
            }
        }
    }

    /**
     * Preloads a mascot's voice clips and unlock fanfare into SoundPool on demand
     * (e.g., when a hidden limited mascot is unlocked mid-session via promo code).
     */
    fun preloadMascotClips(mascotId: String) {
        if (!canPreload() || mascotId !in mascotIds) return
        val pool = soundPool ?: return
        val dir = appCacheDir ?: return
        packLoadExecutor.execute {
            loadMascotSamples(pool, dir, mascotId)
        }
    }

    private fun trimInactivePacks(pool: SoundPool, activePackId: String) {
        val toEvict = mutableListOf<String>()
        synchronized(packOrderLock) {
            while (loadedPackOrder.size > MAX_LOADED_PACKS) {
                val candidate = loadedPackOrder.firstOrNull { it != activePackId } ?: break
                loadedPackOrder.remove(candidate)
                toEvict.add(candidate)
            }
        }
        for (evicted in toEvict) {
            loadedPacks.remove(evicted)
            val prefix = "${evicted}_"
            val keys = clipIds.keys.filter { it.startsWith(prefix) }
            for (k in keys) {
                val sampleId = clipIds.remove(k)
                if (sampleId != null) {
                    loadedSampleIds.remove(sampleId)
                    try {
                        pool.unload(sampleId)
                    } catch (_: Throwable) {
                    }
                }
            }
        }
    }

    private fun preloadPackInternal(pool: SoundPool, dir: File, pack: SoundPackPreset) {
        if (!canPreload() || pack.id in loadedPacks) return
        try {
            val prefix = pack.id
            preloadClip(pool, dir, "${prefix}_tap") { PackSoundPresets.synthTap(pack) }
            preloadClip(pool, dir, "${prefix}_pack_preview") { PackSoundPresets.synthPackPreview(pack) }
            preloadClip(pool, dir, "${prefix}_lesson_step") { PackSoundPresets.synthLessonStep(pack) }
            for (idx in 0 until COMBO_STEPS) {
                preloadClip(pool, dir, "${prefix}_correct_$idx") { PackSoundPresets.synthCorrect(pack, idx) }
            }
            preloadClip(pool, dir, "${prefix}_duel_p1") { PackSoundPresets.synthDuelPoint(pack, true) }
            preloadClip(pool, dir, "${prefix}_duel_p2") { PackSoundPresets.synthDuelPoint(pack, false) }
            preloadClip(pool, dir, "${prefix}_tick_normal") { PackSoundPresets.synthCountdownTick(pack, false) }
            preloadClip(pool, dir, "${prefix}_tick_urgent") { PackSoundPresets.synthCountdownTick(pack, true) }
            preloadClip(pool, dir, "${prefix}_fever") { PackSoundPresets.synthFever(pack) }
            preloadClip(pool, dir, "${prefix}_tier_up") { PackSoundPresets.synthTierUp(pack) }
            preloadClip(pool, dir, "${prefix}_wrong") { PackSoundPresets.synthWrong(pack) }
            preloadClip(pool, dir, "${prefix}_retry_soft") { PackSoundPresets.synthRetrySoft(pack) }
            preloadClip(pool, dir, "${prefix}_pause") { PackSoundPresets.synthPause(pack) }
            preloadClip(pool, dir, "${prefix}_resume") { PackSoundPresets.synthResume(pack) }
            preloadClip(pool, dir, "${prefix}_sprint_start") { PackSoundPresets.synthSprintStart(pack) }
            preloadClip(pool, dir, "${prefix}_quest_start") { PackSoundPresets.synthQuestStart(pack) }
            preloadClip(pool, dir, "${prefix}_block_blast") { PackSoundPresets.synthBlockBlast(pack, false) }
            preloadClip(pool, dir, "${prefix}_block_golden") { PackSoundPresets.synthBlockBlast(pack, true) }
            preloadClip(pool, dir, "${prefix}_heart_lost") { PackSoundPresets.synthHeartLost(pack) }
            for (step in 0..4) {
                preloadClip(pool, dir, "${prefix}_matrix_$step") { PackSoundPresets.synthMatrixSelect(pack, step) }
            }
            preloadClip(pool, dir, "${prefix}_coin_sparkle") { PackSoundPresets.synthCoinSparkle(pack) }
            preloadClip(pool, dir, "${prefix}_purchase") { PackSoundPresets.synthPurchase(pack) }
            preloadClip(pool, dir, "${prefix}_equip") { PackSoundPresets.synthEquip(pack) }
            for (star in 1..3) {
                preloadClip(pool, dir, "${prefix}_star_$star") { PackSoundPresets.synthStarEarned(pack, star) }
            }
            preloadClip(pool, dir, "${prefix}_chest_open") { PackSoundPresets.synthChestOpen(pack) }
            preloadClip(pool, dir, "${prefix}_streak_milestone") { PackSoundPresets.synthStreakMilestone(pack) }
            preloadClip(pool, dir, "${prefix}_victory") { PackSoundPresets.synthVictory(pack) }
            preloadClip(pool, dir, "${prefix}_unlock_fanfare") { PackSoundPresets.synthUnlockFanfare(pack) }

            synchronized(packOrderLock) {
                loadedPacks.add(pack.id)
                loadedPackOrder.remove(pack.id)
                loadedPackOrder.addLast(pack.id)
            }
        } catch (_: Throwable) {
            loadedPacks.remove(pack.id)
        }
    }

    private fun preloadClip(
        pool: SoundPool,
        dir: File,
        key: String,
        synth: () -> ShortArray
    ) {
        try {
            if (clipIds.containsKey(key)) return
            val file = File(dir, "$key.wav")
            if (!file.exists() || file.length() < 64L) {
                writeWavFile(file, synth())
            }
            val sampleId = pool.load(file.absolutePath, 1)
            if (sampleId > 0) {
                clipIds[key] = sampleId
            }
        } catch (_: Throwable) {
            // AudioTrack fallback handles any uncached clip seamlessly
        }
    }

    // Public sound triggers

    fun playTap() {
        if (!enabled) return
        val now = System.currentTimeMillis()
        val prev = lastTapAtMs.get()
        if (now - prev < 20L || !lastTapAtMs.compareAndSet(prev, now)) return
        val pack = currentPack
        val subtlePitch = 0.97f + (tapCounter.incrementAndGet() % 4) * 0.02f
        playPackClip(pack, "tap", priority = 1, droppable = true, rate = subtlePitch) {
            PackSoundPresets.synthTap(pack)
        }
    }

    fun playLessonStep() {
        val pack = currentPack
        playPackClip(pack, "lesson_step", priority = 2, droppable = true) {
            PackSoundPresets.synthLessonStep(pack)
        }
    }

    fun playSprintStart() {
        val pack = currentPack
        playPackClip(pack, "sprint_start", priority = 4) { PackSoundPresets.synthSprintStart(pack) }
    }

    fun playQuestStart() {
        val pack = currentPack
        playPackClip(pack, "quest_start", priority = 4) { PackSoundPresets.synthQuestStart(pack) }
    }

    fun playCorrect(combo: Int = 1) {
        val pack = currentPack
        val idx = (combo - 1).coerceIn(0, COMBO_STEPS - 1)
        playPackClip(pack, "correct_$idx", priority = 3) { PackSoundPresets.synthCorrect(pack, idx) }
    }

    fun playTierUp() {
        val pack = currentPack
        playPackClip(pack, "tier_up", priority = 5) { PackSoundPresets.synthTierUp(pack) }
    }

    fun playDuelPoint(playerOne: Boolean) {
        val pack = currentPack
        val key = if (playerOne) "duel_p1" else "duel_p2"
        playPackClip(pack, key, priority = 3) { PackSoundPresets.synthDuelPoint(pack, playerOne) }
    }

    fun playCountdownTick(urgent: Boolean = false) {
        val pack = currentPack
        val key = if (urgent) "tick_urgent" else "tick_normal"
        playPackClip(pack, key, priority = 2, droppable = true) {
            PackSoundPresets.synthCountdownTick(pack, urgent)
        }
    }

    fun playFever() {
        val pack = currentPack
        playPackClip(pack, "fever", priority = 4) { PackSoundPresets.synthFever(pack) }
    }

    fun playRetrySoft() {
        val pack = currentPack
        playPackClip(pack, "retry_soft", priority = 3) { PackSoundPresets.synthRetrySoft(pack) }
    }

    fun playWrong() {
        val pack = currentPack
        playPackClip(pack, "wrong", priority = 3) { PackSoundPresets.synthWrong(pack) }
    }

    fun playHeartLost() {
        val pack = currentPack
        playPackClip(pack, "heart_lost", priority = 4) { PackSoundPresets.synthHeartLost(pack) }
    }

    fun playBlockBlast(isGolden: Boolean = false) {
        val pack = currentPack
        val key = if (isGolden) "block_golden" else "block_blast"
        playPackClip(pack, key, priority = 4) { PackSoundPresets.synthBlockBlast(pack, isGolden) }
    }

    fun playMatrixSelect(step: Int = 0) {
        val pack = currentPack
        val clamped = step.coerceIn(0, 4)
        playPackClip(pack, "matrix_$clamped", priority = 2, droppable = true) {
            PackSoundPresets.synthMatrixSelect(pack, clamped)
        }
    }

    fun playCoinSparkle() {
        val pack = currentPack
        playPackClip(pack, "coin_sparkle", priority = 4) { PackSoundPresets.synthCoinSparkle(pack) }
    }

    fun playPurchase() {
        val pack = currentPack
        playPackClip(pack, "purchase", priority = 4) { PackSoundPresets.synthPurchase(pack) }
    }

    fun playEquip() {
        val pack = currentPack
        playPackClip(pack, "equip", priority = 3) { PackSoundPresets.synthEquip(pack) }
    }

    fun playStarEarned(starIndex: Int = 1) {
        val pack = currentPack
        val clamped = starIndex.coerceIn(1, 3)
        playPackClip(pack, "star_$clamped", priority = 4) { PackSoundPresets.synthStarEarned(pack, clamped) }
    }

    fun playPause() {
        val pack = currentPack
        playPackClip(pack, "pause", priority = 2) { PackSoundPresets.synthPause(pack) }
    }

    fun playResume() {
        val pack = currentPack
        playPackClip(pack, "resume", priority = 2) { PackSoundPresets.synthResume(pack) }
    }

    /** Plays a formant-synthesized vocal clip for [mascotId]. */
    fun playMascotJoy(variant: Int = 0, mascotId: String? = null) {
        if (!enabled || !mascotVoicesEnabled) return
        val resolvedId = resolveAllowedMascotId(mascotId)
        if (!loadedMascots.contains(resolvedId)) {
            preloadMascotVoices(resolvedId)
        }
        val variantCount = if (isFourVariantPrincess(resolvedId)) 4 else 3
        val v = Math.floorMod(variant, variantCount)
        playClip(key = "voice_${resolvedId}_$v", priority = 5) { synthMascotVoice(resolvedId, v) }
    }

    fun playMascotUnlockFanfare(mascotId: String) {
        if (!enabled) return
        val resolvedId = resolveAllowedMascotId(mascotId)
        if (!loadedMascots.contains(resolvedId)) {
            preloadMascotVoices(resolvedId)
        }
        playClip(key = "unlock_$resolvedId", priority = 6) { synthMascotUnlockFanfare(resolvedId) }
    }

    fun playChestOpen() {
        val pack = currentPack
        playPackClip(pack, "chest_open", priority = 5) { PackSoundPresets.synthChestOpen(pack) }
    }

    fun playStreakMilestone() {
        val pack = currentPack
        playPackClip(pack, "streak_milestone", priority = 5) { PackSoundPresets.synthStreakMilestone(pack) }
    }

    fun playVictory() {
        val pack = currentPack
        playPackClip(pack, "victory", priority = 5) { PackSoundPresets.synthVictory(pack) }
    }

    fun playUnlockFanfare() {
        val pack = currentPack
        playPackClip(pack, "unlock_fanfare", priority = 6) { PackSoundPresets.synthUnlockFanfare(pack) }
    }

    /** Plays a preview clip for [packId] when selecting packs in Settings. */
    fun playPackPreview(packId: String) {
        if (!enabled) return
        val pack = SoundPackPreset.fromId(packId)
        playPackClip(pack, "pack_preview", priority = 5) { PackSoundPresets.synthPackPreview(pack) }
    }

    private fun playPackClip(
        pack: SoundPackPreset,
        clipKey: String,
        priority: Int,
        droppable: Boolean = false,
        rate: Float = 1.0f,
        fallbackSynth: () -> ShortArray
    ) {
        playClip(
            key = "${pack.id}_$clipKey",
            priority = priority,
            droppable = droppable,
            rate = rate,
            fallbackSynth = fallbackSynth
        )
    }

    private fun playClip(
        key: String,
        priority: Int,
        droppable: Boolean = false,
        rate: Float = 1.0f,
        fallbackSynth: () -> ShortArray
    ) {
        if (!enabled || !isForeground) return
        val vol = sfxVolume.coerceIn(0f, 1f)
        if (vol <= 0.005f) return

        val pool = soundPool
        val sampleId = clipIds[key]
        if (pool != null && sampleId != null && loadedSampleIds.contains(sampleId)) {
            try {
                val streamId = pool.play(sampleId, vol, vol, priority, 0, rate.coerceIn(0.85f, 1.15f))
                if (streamId != 0) return
            } catch (_: Throwable) {
                // Fall through to AudioTrack stream fallback
            }
        }
        playViaStreamFallback(droppable = droppable, volume = vol, synth = fallbackSynth)
    }

    private fun playViaStreamFallback(droppable: Boolean, volume: Float, synth: () -> ShortArray) {
        val limit = if (droppable) MAX_FALLBACK_VOICES - 1 else MAX_FALLBACK_VOICES
        while (true) {
            val count = activeFallbackVoices.get()
            if (count >= limit) return
            if (activeFallbackVoices.compareAndSet(count, count + 1)) break
        }
        try {
            fallbackExecutor.execute {
                try {
                    if (!enabled || !isForeground) return@execute
                    val pcm = synth()
                    if (pcm.isEmpty()) return@execute
                    val byteCount = pcm.size * 2
                    val minBuf = AudioTrack.getMinBufferSize(
                        SAMPLE_RATE,
                        AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT
                    ).coerceAtLeast(2048)

                    val track = AudioTrack.Builder()
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_GAME)
                                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                                .build()
                        )
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                .setSampleRate(SAMPLE_RATE)
                                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                .build()
                        )
                        .setBufferSizeInBytes(minBuf.coerceAtLeast(byteCount.coerceAtMost(16384)))
                        .setTransferMode(AudioTrack.MODE_STREAM)
                        .build()

                    try {
                        track.setVolume(volume.coerceIn(0f, 1f))
                        track.play()
                        val written = track.write(pcm, 0, pcm.size)
                        val queued = (written - track.playbackHeadPosition).coerceAtLeast(0)
                        val durationMs = (queued * 1000L) / SAMPLE_RATE
                        var remainingMs = (durationMs + 28L).coerceAtMost(2400L)
                        while (remainingMs > 0L && isForeground && enabled) {
                            val step = remainingMs.coerceAtMost(50L)
                            Thread.sleep(step)
                            remainingMs -= step
                        }
                    } finally {
                        try {
                            track.stop()
                        } catch (_: Throwable) {
                        }
                        track.release()
                    }
                } catch (_: Throwable) {
                } finally {
                    activeFallbackVoices.decrementAndGet()
                }
            }
        } catch (_: Throwable) {
            activeFallbackVoices.decrementAndGet()
        }
    }

    // Mascot voices and unlock fanfares

    private fun synthMascotVoice(mascotId: String, variant: Int): ShortArray {
        val v = Math.floorMod(variant, 3)
        return when (mascotId) {
            "mascot_pip" -> {
                // ROOK (Spark Raccoon): Playful formant-filtered "Nyaa~pip-pip!" vowel chirp + crackling electric spark bells
                val buf = DoubleArray((SAMPLE_RATE * 540) / 1000)
                val syllables = when (v) {
                    0 -> listOf(
                        // "Nyaa~" (opening mouth F1 650->1120 Hz, F2 1500->2380 Hz) + "pip-pip!"
                        FormantSyllable(520.0, 940.0, 0, 145, 650.0, 1120.0, 1500.0, 2380.0, gain = 0.85, flutterHz = 28.0, flutterDepth = 0.08, curveExp = 0.75),
                        FormantSyllable(880.0, 1280.0, 165, 85, 820.0, 1180.0, 1850.0, 2520.0, gain = 0.88, curveExp = 1.2),
                        FormantSyllable(1040.0, 1520.0, 268, 125, 880.0, 1240.0, 1950.0, 2650.0, gain = 0.92, vibratoHz = 9.0, vibratoDepth = 0.025)
                    )
                    1 -> listOf(
                        // "Yip-yip-yaa!"
                        FormantSyllable(740.0, 1180.0, 0, 82, 760.0, 1140.0, 1750.0, 2450.0, gain = 0.86),
                        FormantSyllable(860.0, 1340.0, 98, 82, 820.0, 1200.0, 1850.0, 2550.0, gain = 0.88),
                        FormantSyllable(680.0, 1460.0, 196, 175, 700.0, 1250.0, 1650.0, 2620.0, gain = 0.92, flutterHz = 26.0, flutterDepth = 0.07, curveExp = 0.8)
                    )
                    else -> listOf(
                        // Purr-trill + joyful raccoon leap!
                        FormantSyllable(460.0, 780.0, 0, 135, 620.0, 980.0, 1480.0, 2150.0, gain = 0.84, flutterHz = 32.0, flutterDepth = 0.14),
                        FormantSyllable(820.0, 1380.0, 155, 115, 780.0, 1180.0, 1800.0, 2520.0, gain = 0.90),
                        FormantSyllable(1120.0, 1580.0, 285, 130, 860.0, 1240.0, 1960.0, 2680.0, gain = 0.92)
                    )
                }
                mixFormantVoiceInto(buf, syllables)
                // Layer crackling emerald/gold spark bells underneath
                mixEventsInto(
                    buf,
                    listOf(
                        NoteEvent(1046.50, 45, 120, SynthInstrument.CELESTA_BELL, gain = 0.34, malletClick = 0.50),
                        NoteEvent(1318.51, 145, 130, SynthInstrument.CELESTA_BELL, gain = 0.38, malletClick = 0.50),
                        NoteEvent(1567.98, 255, 220, SynthInstrument.CELESTA_BELL, gain = 0.44, malletClick = 0.55)
                    )
                )
                applyStudioReverb(buf, wet = 0.20)
                finalizePcm(buf)
            }

            "mascot_mochi" -> {
                // MOCHI (Cloud Bunny): Cute bouncy "Pyon-pyon~kyaa!" spring hop + sakura music-box celesta chord
                val buf = DoubleArray((SAMPLE_RATE * 560) / 1000)
                // Bouncy spring hop plops
                mixBubblePop(buf, startMs = 0, durationMs = 45, startHz = 340.0, endHz = 960.0, gain = 0.55)
                mixBubblePop(buf, startMs = 130, durationMs = 45, startHz = 410.0, endHz = 1120.0, gain = 0.58)
                val syllables = when (v) {
                    0 -> listOf(
                        // "Pyon~pyon~yip!"
                        FormantSyllable(620.0, 1140.0, 8, 110, 740.0, 1180.0, 1820.0, 2580.0, gain = 0.84, curveExp = 1.35),
                        FormantSyllable(720.0, 1280.0, 138, 110, 780.0, 1220.0, 1920.0, 2660.0, gain = 0.88, curveExp = 1.35),
                        FormantSyllable(980.0, 1540.0, 268, 165, 860.0, 1280.0, 2050.0, 2760.0, gain = 0.90, vibratoHz = 7.5, vibratoDepth = 0.022)
                    )
                    1 -> listOf(
                        // Cute bunny giggle cascade (4 bubbly high syllables)
                        FormantSyllable(880.0, 1240.0, 0, 75, 820.0, 1180.0, 1950.0, 2580.0, gain = 0.82),
                        FormantSyllable(960.0, 1340.0, 88, 75, 840.0, 1220.0, 2020.0, 2640.0, gain = 0.85),
                        FormantSyllable(1040.0, 1440.0, 176, 80, 860.0, 1250.0, 2080.0, 2700.0, gain = 0.88),
                        FormantSyllable(840.0, 1560.0, 270, 170, 780.0, 1280.0, 1950.0, 2780.0, gain = 0.92, curveExp = 0.8)
                    )
                    else -> listOf(
                        FormantSyllable(580.0, 1080.0, 0, 130, 720.0, 1150.0, 1780.0, 2520.0, gain = 0.85, curveExp = 1.25),
                        FormantSyllable(860.0, 1480.0, 150, 210, 820.0, 1260.0, 1980.0, 2720.0, gain = 0.90, vibratoHz = 7.0, vibratoDepth = 0.025)
                    )
                }
                mixFormantVoiceInto(buf, syllables)
                // Dreamy pastel music-box chord
                mixEventsInto(
                    buf,
                    listOf(
                        NoteEvent(659.25, 30, 260, SynthInstrument.CELESTA_BELL, gain = 0.34, malletClick = 0.35),
                        NoteEvent(830.61, 110, 260, SynthInstrument.CELESTA_BELL, gain = 0.36, malletClick = 0.35),
                        NoteEvent(987.77, 190, 260, SynthInstrument.CELESTA_BELL, gain = 0.40, malletClick = 0.40),
                        NoteEvent(1318.51, 270, 240, SynthInstrument.CELESTA_BELL, gain = 0.44, malletClick = 0.45)
                    )
                )
                applyStudioReverb(buf, wet = 0.26)
                finalizePcm(buf)
            }

            "mascot_kibo" -> {
                // KIBO (Scholar Owl): Rich wooden ocarina/owl "Hoo-hoo... HOO-hoo!" (rounded 'oo' vowel F1 380 Hz, F2 920 Hz)
                // with authentic 24 Hz owl throat flutter + syncopated bamboo marimba flourish!
                val buf = DoubleArray((SAMPLE_RATE * 600) / 1000)
                val syllables = when (v) {
                    0 -> listOf(
                        FormantSyllable(440.0, 493.88, 0, 105, 360.0, 420.0, 880.0, 960.0, gain = 0.86, flutterHz = 24.0, flutterDepth = 0.11, breathiness = 0.12),
                        FormantSyllable(440.0, 523.25, 122, 105, 360.0, 430.0, 880.0, 980.0, gain = 0.88, flutterHz = 24.0, flutterDepth = 0.11, breathiness = 0.12),
                        FormantSyllable(587.33, 659.25, 250, 225, 390.0, 460.0, 920.0, 1080.0, gain = 0.94, vibratoHz = 6.2, vibratoDepth = 0.022, flutterHz = 25.0, flutterDepth = 0.09, breathiness = 0.10)
                    )
                    1 -> listOf(
                        FormantSyllable(392.00, 440.00, 0, 95, 350.0, 410.0, 850.0, 940.0, gain = 0.84, flutterHz = 23.0, flutterDepth = 0.10, breathiness = 0.12),
                        FormantSyllable(523.25, 587.33, 115, 145, 380.0, 450.0, 910.0, 1040.0, gain = 0.90, flutterHz = 25.0, flutterDepth = 0.12, breathiness = 0.10),
                        FormantSyllable(659.25, 783.99, 280, 195, 410.0, 490.0, 960.0, 1150.0, gain = 0.92, vibratoHz = 6.5, vibratoDepth = 0.020, breathiness = 0.10)
                    )
                    else -> listOf(
                        FormantSyllable(493.88, 587.33, 0, 140, 370.0, 440.0, 890.0, 1020.0, gain = 0.88, flutterHz = 26.0, flutterDepth = 0.13, breathiness = 0.12),
                        FormantSyllable(587.33, 739.99, 160, 110, 390.0, 470.0, 940.0, 1120.0, gain = 0.90, breathiness = 0.10),
                        FormantSyllable(739.99, 880.00, 290, 190, 420.0, 510.0, 980.0, 1220.0, gain = 0.94, vibratoHz = 6.0, vibratoDepth = 0.022, breathiness = 0.10)
                    )
                }
                mixFormantVoiceInto(buf, syllables)
                // Syncopated scholar Kalimba/Marimba accompaniment
                mixEventsInto(
                    buf,
                    listOf(
                        NoteEvent(440.00, 10, 130, SynthInstrument.KALIMBA_TINE, gain = 0.44, malletClick = 0.55),
                        NoteEvent(554.37, 130, 140, SynthInstrument.KALIMBA_TINE, gain = 0.48, malletClick = 0.55),
                        NoteEvent(659.25, 255, 220, SynthInstrument.KALIMBA_TINE, gain = 0.54, malletClick = 0.60),
                        NoteEvent(880.00, 325, 210, SynthInstrument.KALIMBA_TINE, gain = 0.52, malletClick = 0.55)
                    )
                )
                applyStudioReverb(buf, wet = 0.22)
                finalizePcm(buf)
            }

            "mascot_astro" -> {
                // Lumi (Starlight Axolotl): 3-stage underwater bubble pop + water-harp ripple
                val buf = DoubleArray((SAMPLE_RATE * 580) / 1000)
                // 3-stage accelerating liquid bubble pops!
                mixBubblePop(buf, startMs = 0, durationMs = 44, startHz = 240.0, endHz = 780.0, gain = 0.78)
                mixBubblePop(buf, startMs = 68, durationMs = 42, startHz = 320.0, endHz = 960.0, gain = 0.82)
                mixBubblePop(buf, startMs = 134, durationMs = 38, startHz = 440.0, endHz = 1320.0, gain = 0.88)
                mixBubblePop(buf, startMs = 178, durationMs = 26, startHz = 860.0, endHz = 180.0, gain = 0.68)

                // Cute aquatic axolotl vowel chirp after the bubble pops
                val chirp = when (v) {
                    0 -> listOf(
                        FormantSyllable(680.0, 1380.0, 195, 190, 720.0, 1220.0, 1780.0, 2650.0, gain = 0.88, vibratoHz = 8.5, vibratoDepth = 0.026, curveExp = 1.35)
                    )
                    1 -> listOf(
                        FormantSyllable(760.0, 1240.0, 190, 100, 740.0, 1180.0, 1820.0, 2540.0, gain = 0.86, curveExp = 1.3),
                        FormantSyllable(940.0, 1560.0, 305, 155, 820.0, 1280.0, 1960.0, 2740.0, gain = 0.90, curveExp = 1.3)
                    )
                    else -> listOf(
                        FormantSyllable(620.0, 1480.0, 190, 210, 680.0, 1250.0, 1720.0, 2680.0, gain = 0.90, flutterHz = 28.0, flutterDepth = 0.08, curveExp = 1.4)
                    )
                }
                mixFormantVoiceInto(buf, chirp)

                // Bioluminescent water-harp shimmer
                val harpNotes = doubleArrayOf(587.33, 739.99, 880.00, 1174.66, 1479.98)
                mixEventsInto(
                    buf,
                    harpNotes.mapIndexed { i, hz ->
                        NoteEvent(hz, 160 + i * 52, 210, SynthInstrument.LIQUID_HARP, gain = 0.44)
                    }
                )
                applyStudioReverb(buf, wet = 0.28)
                finalizePcm(buf)
            }

            "mascot_bloop" -> {
                // Byte (8-bit bot): rapid pulse bleeps, whistle bend, and chiptune finish
                val buf = DoubleArray((SAMPLE_RATE * 540) / 1000)
                val bleepSeq = when (v) {
                    0 -> doubleArrayOf(880.0, 1760.0, 1174.66, 2093.0, 1318.51, 2637.02)
                    1 -> doubleArrayOf(1046.5, 1567.98, 987.77, 1975.53, 1318.51, 2349.32)
                    else -> doubleArrayOf(783.99, 1567.98, 1318.51, 2093.0, 1760.0, 2637.02)
                }
                val events = mutableListOf<NoteEvent>()
                bleepSeq.forEachIndexed { i, hz ->
                    events.add(
                        NoteEvent(
                            freqHz = hz * 0.65,
                            startMs = i * 32,
                            durationMs = 29,
                            instrument = SynthInstrument.NES_PULSE_25,
                            gain = 0.80,
                            slideToHz = hz * 0.72,
                            attackMs = 0.6
                        )
                    )
                }
                // Happy droid whistle bend + coin interval finish
                events.add(NoteEvent(680.0, 200, 115, SynthInstrument.NES_PULSE_25, gain = 0.84, slideToHz = 1480.0, attackMs = 1.0))
                events.add(NoteEvent(987.77, 325, 55, SynthInstrument.NES_PULSE_25, gain = 0.86, attackMs = 0.8))
                events.add(NoteEvent(1318.51, 380, 145, SynthInstrument.NES_PULSE_25, gain = 0.90, attackMs = 0.8))
                events.add(NoteEvent(659.25, 380, 140, SynthInstrument.NES_SQUARE_50, gain = 0.36, attackMs = 1.0))
                mixEventsInto(buf, events)
                finalizePcm(buf)
            }


            "mascot_frost_queen" -> {
                // Freya: 4 arctic wind, ice crackle, snowfall, and celesta variants
                val buf = DoubleArray((SAMPLE_RATE * 720) / 1000)
                val frostVariant = Math.floorMod(variant, 4)
                val events = mutableListOf<NoteEvent>()

                when (frostVariant) {
                    0 -> {
                        // 1. Glacial Wind Whoosh + Crystalline Ice-Chime Arpeggio + Snow Dust Tail
                        mixArcticWindSweepInto(
                            buf = buf,
                            startMs = 0,
                            durationMs = 560,
                            centerStartHz = 620.0,
                            centerPeakHz = 2250.0,
                            centerEndHz = 880.0,
                            q = 3.2,
                            gain = 0.44,
                            seed = 101L
                        )
                        mixIceCrackleFreezeInto(buf, startMs = 45, count = 8, spreadMs = 260, baseFreqHz = 2300.0, gain = 0.34, seed = 202L)
                        mixSnowFlurryDustInto(buf, startMs = 140, durationMs = 520, gain = 0.24, seed = 303L)
                        val notes = doubleArrayOf(1046.50, 1318.51, 1567.98, 1975.53, 2093.00, 2637.02)
                        events.add(NoteEvent(523.25, 0, 560, SynthInstrument.RHODES_CHORD, gain = 0.22, attackMs = 20.0))
                        notes.forEachIndexed { idx, hz ->
                            events.add(NoteEvent(hz, 35 + idx * 44, 240, SynthInstrument.CELESTA_BELL, gain = 0.46 + idx * 0.03, malletClick = 0.44))
                        }
                    }
                    1 -> {
                        // 2. Rapid Ice-Crystal Freeze Crackle + Shimmering Aurora Glass Bells
                        mixIceCrackleFreezeInto(buf, startMs = 0, count = 15, spreadMs = 340, baseFreqHz = 1950.0, gain = 0.48, seed = 404L)
                        mixArcticWindSweepInto(
                            buf = buf,
                            startMs = 90,
                            durationMs = 480,
                            centerStartHz = 950.0,
                            centerPeakHz = 2500.0,
                            centerEndHz = 1350.0,
                            q = 4.0,
                            gain = 0.30,
                            seed = 505L
                        )
                        val notes = doubleArrayOf(1174.66, 1479.98, 1760.00, 2217.46, 2959.96)
                        notes.forEachIndexed { idx, hz ->
                            events.add(NoteEvent(hz, 60 + idx * 52, 260, SynthInstrument.CELESTA_BELL, gain = 0.44 + idx * 0.03, malletClick = 0.50))
                            events.add(NoteEvent(hz * 0.5, 76 + idx * 52, 240, SynthInstrument.LIQUID_HARP, gain = 0.30))
                        }
                    }
                    2 -> {
                        // 3. Soft Drifting Snowfall Flurry + Delicate Icicle Harp Breeze
                        mixSnowFlurryDustInto(buf, startMs = 0, durationMs = 660, gain = 0.36, seed = 606L)
                        mixArcticWindSweepInto(
                            buf = buf,
                            startMs = 20,
                            durationMs = 580,
                            centerStartHz = 780.0,
                            centerPeakHz = 1650.0,
                            centerEndHz = 940.0,
                            q = 2.6,
                            gain = 0.32,
                            seed = 707L
                        )
                        mixIceCrackleFreezeInto(buf, startMs = 120, count = 7, spreadMs = 360, baseFreqHz = 2850.0, gain = 0.28, seed = 808L)
                        val notes = doubleArrayOf(987.77, 1318.51, 1479.98, 1975.53, 2349.32, 2637.02)
                        notes.forEachIndexed { idx, hz ->
                            events.add(NoteEvent(hz, 40 + idx * 58, 250, SynthInstrument.LIQUID_HARP, gain = 0.42))
                            events.add(NoteEvent(hz, 56 + idx * 58, 210, SynthInstrument.CELESTA_BELL, gain = 0.32, malletClick = 0.32))
                        }
                    }
                    else -> {
                        // 4. Arctic Blizzard Gale Swell + Diamond Prism Shatter Burst
                        mixArcticWindSweepInto(
                            buf = buf,
                            startMs = 0,
                            durationMs = 680,
                            centerStartHz = 480.0,
                            centerPeakHz = 2700.0,
                            centerEndHz = 1020.0,
                            q = 3.6,
                            gain = 0.52,
                            seed = 909L
                        )
                        mixIceCrackleFreezeInto(buf, startMs = 150, count = 16, spreadMs = 300, baseFreqHz = 2500.0, gain = 0.50, seed = 1010L)
                        mixSnowFlurryDustInto(buf, startMs = 180, durationMs = 500, gain = 0.30, seed = 1111L)
                        val notes = doubleArrayOf(1318.51, 1567.98, 2093.00, 2637.02, 3135.96)
                        events.add(NoteEvent(392.00, 120, 540, SynthInstrument.RHODES_CHORD, gain = 0.24, attackMs = 18.0))
                        notes.forEachIndexed { idx, hz ->
                            events.add(NoteEvent(hz, 145 + idx * 42, 280, SynthInstrument.CELESTA_BELL, gain = 0.48 + idx * 0.03, malletClick = 0.52))
                        }
                    }
                }
                mixEventsInto(buf, events)
                applyStudioReverb(buf, wet = 0.40)
                finalizePcm(buf)
            }

            "mascot_cinderella" -> {
                // CINDERELLA (Midnight Princess): 4 crystal-ballroom motifs —
                // Royal 3/4 harp waltz, Bibbidi fairy-dust celesta cascade, Midnight XII clock chimes & glass slipper glissando!
                val buf = DoubleArray((SAMPLE_RATE * 760) / 1000)
                val cindyVariant = Math.floorMod(variant, 4)
                val events = mutableListOf<NoteEvent>()

                when (cindyVariant) {
                    0 -> {
                        // 1. Royal Ballroom Waltz: warm Rhodes base + ascending harp & sparkling celesta waltz
                        val waltz = doubleArrayOf(523.25, 659.25, 783.99, 1046.50, 1318.51, 1567.98)
                        events.add(NoteEvent(261.63, 0, 660, SynthInstrument.RHODES_CHORD, gain = 0.28, attackMs = 16.0))
                        events.add(NoteEvent(392.00, 40, 620, SynthInstrument.RHODES_CHORD, gain = 0.24, attackMs = 18.0))
                        waltz.forEachIndexed { idx, hz ->
                            events.add(NoteEvent(hz, 24 + idx * 62, 270, SynthInstrument.LIQUID_HARP, gain = 0.46 + idx * 0.02))
                            events.add(NoteEvent(hz * 2.0, 46 + idx * 62, 230, SynthInstrument.CELESTA_BELL, gain = 0.30, malletClick = 0.40))
                        }
                    }
                    1 -> {
                        // Starlight sparkle sweep
                        mixSnowFlurryDustInto(buf, startMs = 0, durationMs = 560, gain = 0.28, seed = 4102L)
                        val bibbidi = doubleArrayOf(587.33, 739.99, 880.00, 1174.66, 1479.98, 1760.00, 2349.32)
                        bibbidi.forEachIndexed { idx, hz ->
                            events.add(NoteEvent(hz, 20 + idx * 48, 250, SynthInstrument.CELESTA_BELL, gain = 0.46 + idx * 0.02, malletClick = 0.44))
                            events.add(NoteEvent(hz * 0.5, 36 + idx * 48, 230, SynthInstrument.LIQUID_HARP, gain = 0.28))
                        }
                    }
                    2 -> {
                        // 3. Midnight XII Clock Chimes + Crystal Slipper Echoes
                        mixIceCrackleFreezeInto(buf, startMs = 40, count = 8, spreadMs = 340, baseFreqHz = 2400.0, gain = 0.30, seed = 4103L)
                        val chimes = doubleArrayOf(659.25, 783.99, 987.77, 1318.51, 1567.98, 1975.53)
                        events.add(NoteEvent(329.63, 0, 680, SynthInstrument.RHODES_CHORD, gain = 0.26, attackMs = 18.0))
                        chimes.forEachIndexed { idx, hz ->
                            events.add(NoteEvent(hz, 32 + idx * 68, 300, SynthInstrument.CELESTA_BELL, gain = 0.48, malletClick = 0.48))
                        }
                    }
                    else -> {
                        // 4. Crystal Curtsy Harp Glissando: swift royal harp run up to starlight F#6/G6
                        val gliss = doubleArrayOf(493.88, 659.25, 783.99, 987.77, 1174.66, 1567.98, 1975.53, 2349.32)
                        events.add(NoteEvent(246.94, 0, 660, SynthInstrument.RHODES_CHORD, gain = 0.25, attackMs = 15.0))
                        gliss.forEachIndexed { idx, hz ->
                            events.add(NoteEvent(hz, 18 + idx * 42, 260, SynthInstrument.LIQUID_HARP, gain = 0.48))
                            if (idx >= 4) {
                                events.add(NoteEvent(hz, 38 + idx * 42, 240, SynthInstrument.CELESTA_BELL, gain = 0.36, malletClick = 0.38))
                            }
                        }
                    }
                }
                mixEventsInto(buf, events)
                applyStudioReverb(buf, wet = 0.44)
                finalizePcm(buf)
            }

            "mascot_aurelia" -> {
                // Aurelia: 4 sun-lantern soundscapes (vocal hum, harp glissando, finch chirps, twilight bells)
                val buf = DoubleArray((SAMPLE_RATE * 780) / 1000)
                val sunVariant = Math.floorMod(variant, 4)
                val events = mutableListOf<NoteEvent>()

                when (sunVariant) {
                    0 -> {
                        // Sundrop hum + ascending harp glissando
                        mixFormantVoiceInto(
                            buf,
                            listOf(
                                FormantSyllable(523.25, 659.25, 18, 175, 740.0, 920.0, 1380.0, 1720.0, gain = 0.64, vibratoHz = 5.5, vibratoDepth = 0.018, breathiness = 0.14),
                                FormantSyllable(659.25, 783.99, 205, 210, 780.0, 960.0, 1460.0, 1840.0, gain = 0.68, vibratoHz = 6.0, vibratoDepth = 0.020, breathiness = 0.14)
                            )
                        )
                        val harpNotes = doubleArrayOf(523.25, 587.33, 659.25, 783.99, 987.77, 1046.50, 1318.51, 1567.98)
                        events.add(NoteEvent(261.63, 0, 640, SynthInstrument.RHODES_CHORD, gain = 0.28, attackMs = 16.0))
                        events.add(NoteEvent(392.00, 40, 600, SynthInstrument.RHODES_CHORD, gain = 0.24, attackMs = 18.0))
                        harpNotes.forEachIndexed { idx, hz ->
                            events.add(NoteEvent(hz, 24 + idx * 42, 270, SynthInstrument.LIQUID_HARP, gain = 0.46 + idx * 0.02))
                            if (idx >= 5) {
                                events.add(NoteEvent(hz * 1.5, 48 + idx * 42, 230, SynthInstrument.CELESTA_BELL, gain = 0.28, malletClick = 0.30))
                            }
                        }
                    }
                    1 -> {
                        // D-Lydian sundrop celesta cascade + vocal shimmer
                        mixFormantVoiceInto(
                            buf,
                            listOf(
                                FormantSyllable(587.33, 880.00, 30, 260, 720.0, 1040.0, 1420.0, 1980.0, gain = 0.56, vibratoHz = 6.2, vibratoDepth = 0.020, breathiness = 0.14)
                            )
                        )
                        val lydian = doubleArrayOf(587.33, 739.99, 880.00, 1108.73, 1174.66, 1479.98, 1760.00)
                        events.add(NoteEvent(293.66, 0, 660, SynthInstrument.RHODES_CHORD, gain = 0.26, attackMs = 18.0))
                        lydian.forEachIndexed { idx, hz ->
                            events.add(NoteEvent(hz, 30 + idx * 52, 280, SynthInstrument.CELESTA_BELL, gain = 0.44 + idx * 0.02, malletClick = 0.36))
                            events.add(NoteEvent(hz * 0.5, 48 + idx * 52, 260, SynthInstrument.LIQUID_HARP, gain = 0.32))
                        }
                    }
                    2 -> {
                        // Sunfinch double chirp + 3/4 harp & kalimba waltz
                        mixBubblePop(buf, startMs = 10, durationMs = 36, startHz = 480.0, endHz = 1260.0, gain = 0.56)
                        mixBubblePop(buf, startMs = 95, durationMs = 38, startHz = 560.0, endHz = 1480.0, gain = 0.60)
                        val waltz = doubleArrayOf(659.25, 783.99, 987.77, 1318.51, 1174.66, 1567.98)
                        events.add(NoteEvent(329.63, 0, 640, SynthInstrument.RHODES_CHORD, gain = 0.24, attackMs = 15.0))
                        waltz.forEachIndexed { idx, hz ->
                            events.add(NoteEvent(hz, 24 + idx * 72, 265, SynthInstrument.LIQUID_HARP, gain = 0.48))
                            events.add(NoteEvent(hz, 40 + idx * 72, 215, SynthInstrument.KALIMBA_TINE, gain = 0.32, malletClick = 0.36))
                        }
                    }
                    else -> {
                        // 4. Evening Sky-Lantern Festival Chime: warm twilight breeze swell + floating lantern starlight bells
                        mixArcticWindSweepInto(
                            buf = buf,
                            startMs = 0,
                            durationMs = 540,
                            centerStartHz = 520.0,
                            centerPeakHz = 1480.0,
                            centerEndHz = 780.0,
                            q = 2.4,
                            gain = 0.24,
                            seed = 7711L
                        )
                        val festival = doubleArrayOf(783.99, 987.77, 1174.66, 1567.98, 1975.53, 2349.32)
                        events.add(NoteEvent(392.00, 30, 640, SynthInstrument.RHODES_CHORD, gain = 0.30, attackMs = 20.0))
                        festival.forEachIndexed { idx, hz ->
                            events.add(NoteEvent(hz, 55 + idx * 58, 290, SynthInstrument.CELESTA_BELL, gain = 0.46 + idx * 0.02, malletClick = 0.38))
                            events.add(NoteEvent(hz * 0.5, 70 + idx * 58, 265, SynthInstrument.LIQUID_HARP, gain = 0.34))
                        }
                    }
                }
                mixEventsInto(buf, events)
                applyStudioReverb(buf, wet = 0.44)
                finalizePcm(buf)
            }

            GameCatalog.RUNE_MASCOT_ID -> {
                val notes = when (variant) {
                    0 -> listOf(587.33, 880.0, 1174.66)
                    1 -> listOf(783.99, 659.25, 987.77, 1174.66)
                    else -> listOf(493.88, 659.25, 987.77)
                }
                val buf = DoubleArray(SAMPLE_RATE * 7 / 10)
                mixEventsInto(buf, notes.mapIndexed { i, hz ->
                    NoteEvent(hz, i * 113, 145, SynthInstrument.CELESTA_BELL, gain = 0.25, malletClick = 0.28)
                })
                applyStudioReverb(buf, wet = 0.36)
                finalizePcm(buf)
            }
            GameCatalog.REI_MASCOT_ID -> {
                val notes = when (variant) {
                    0 -> listOf(880.0, 659.25, 440.0)
                    1 -> listOf(783.99, 659.25, 987.77, 1174.66)
                    else -> listOf(493.88, 659.25, 987.77)
                }
                val buf = DoubleArray(SAMPLE_RATE * 7 / 10)
                mixEventsInto(buf, notes.mapIndexed { i, hz ->
                    NoteEvent(hz, i * 95, 145, SynthInstrument.CELESTA_BELL, gain = 0.25, malletClick = 0.28)
                })
                applyStudioReverb(buf, wet = 0.36)
                finalizePcm(buf)
            }
            GameCatalog.VESPA_MASCOT_ID -> {
                val notes = when (variant) {
                    0 -> listOf(392.0, 392.0, 783.99)
                    1 -> listOf(783.99, 659.25, 987.77, 1174.66)
                    else -> listOf(493.88, 659.25, 987.77)
                }
                val buf = DoubleArray(SAMPLE_RATE * 7 / 10)
                mixEventsInto(buf, notes.mapIndexed { i, hz ->
                    NoteEvent(hz, i * 95, 145, SynthInstrument.NES_PULSE_25, gain = 0.25, malletClick = 0.28)
                })
                applyStudioReverb(buf, wet = 0.12)
                finalizePcm(buf)
            }
            GameCatalog.RIO_MASCOT_ID -> {
                val notes = when (variant) {
                    0 -> listOf(220.0, 329.63, 440.0)
                    1 -> listOf(554.37, 440.0, 329.63, 493.88)
                    else -> listOf(246.94, 369.99, 739.99)
                }
                val buf = DoubleArray(SAMPLE_RATE * 7 / 10)
                mixEventsInto(buf, notes.mapIndexed { i, hz ->
                    NoteEvent(hz, i * 66, 205, SynthInstrument.KALIMBA_TINE, gain = 0.48, malletClick = 0.28)
                })
                applyStudioReverb(buf, wet = 0.12)
                finalizePcm(buf)
            }
            GameCatalog.AKARI_MASCOT_ID -> {
                val notes = when (variant) {
                    0 -> listOf(659.25, 783.99, 987.77)
                    1 -> listOf(987.77, 783.99, 587.33, 659.25)
                    else -> listOf(587.33, 880.0, 1174.66)
                }
                val buf = DoubleArray(SAMPLE_RATE * 7 / 10)
                mixEventsInto(buf, notes.mapIndexed { i, hz ->
                    NoteEvent(hz, i * 78, 330, SynthInstrument.KALIMBA_TINE, gain = 0.48, malletClick = 0.28)
                })
                applyStudioReverb(buf, wet = 0.30)
                finalizePcm(buf)
            }
            "mascot_wukong" -> {
                // SUN WUKONG (Great Sage Monkey King): 4 energetic pentatonic motifs —
                // 1) Guzheng pentatonic flourish + playful whoop, 2) Ruyi Staff wind-whoosh + bronze gong shimmer,
                // 3) Bamboo Dizi flute cloud-leap trill, 4) Havoc in Heaven heroic gong & pentatonic cadence!
                val buf = DoubleArray((SAMPLE_RATE * 780) / 1000)
                val sageVariant = Math.floorMod(variant, 4)
                val events = mutableListOf<NoteEvent>()

                when (sageVariant) {
                    0 -> {
                        // 1. Guzheng D-Pentatonic Pluck Sweep + bold Monkey King cheer
                        mixFormantVoiceInto(
                            buf,
                            listOf(
                                FormantSyllable(330.0, 520.0, 12, 125, 680.0, 920.0, 1450.0, 2100.0, gain = 0.56, vibratoHz = 8.5, vibratoDepth = 0.025, breathiness = 0.08),
                                FormantSyllable(460.0, 620.0, 148, 145, 720.0, 980.0, 1650.0, 2240.0, gain = 0.52, vibratoHz = 9.0, vibratoDepth = 0.022, breathiness = 0.08)
                            )
                        )
                        val guzheng = doubleArrayOf(293.66, 329.63, 440.00, 587.33, 659.25, 880.00, 1174.66)
                        guzheng.forEachIndexed { idx, hz ->
                            events.add(NoteEvent(hz, 18 + idx * 44, 240, SynthInstrument.LIQUID_HARP, gain = 0.50 + idx * 0.02, malletClick = 0.42))
                            events.add(NoteEvent(hz, 22 + idx * 44, 190, SynthInstrument.KALIMBA_TINE, gain = 0.34, malletClick = 0.46))
                        }
                    }
                    1 -> {
                        // 2. Ruyi Jingu Bang Staff Whoosh + Golden Bronze Bell Strike
                        mixArcticWindSweepInto(
                            buf = buf,
                            startMs = 0,
                            durationMs = 420,
                            centerStartHz = 360.0,
                            centerPeakHz = 2100.0,
                            centerEndHz = 620.0,
                            q = 2.6,
                            gain = 0.48,
                            seed = 7201L
                        )
                        mixIceCrackleFreezeInto(buf, startMs = 130, count = 7, spreadMs = 220, baseFreqHz = 1650.0, gain = 0.36, seed = 7202L)
                        val gongChord = doubleArrayOf(293.66, 440.00, 587.33, 880.00, 1318.51)
                        gongChord.forEachIndexed { idx, hz ->
                            events.add(NoteEvent(hz, 120 + idx * 24, 460, SynthInstrument.CELESTA_BELL, gain = 0.52 - idx * 0.04, malletClick = 0.55))
                        }
                        events.add(NoteEvent(146.83, 115, 560, SynthInstrument.RHODES_CHORD, gain = 0.42, attackMs = 6.0))
                    }
                    2 -> {
                        // 3. Somersault Cloud Bamboo Dizi Flute Trill + Cloud Gust
                        mixArcticWindSweepInto(
                            buf = buf,
                            startMs = 15,
                            durationMs = 520,
                            centerStartHz = 480.0,
                            centerPeakHz = 1680.0,
                            centerEndHz = 920.0,
                            q = 2.4,
                            gain = 0.28,
                            seed = 7203L
                        )
                        val diziNotes = doubleArrayOf(587.33, 659.25, 880.00, 987.77, 1174.66, 1318.51)
                        diziNotes.forEachIndexed { idx, hz ->
                            events.add(NoteEvent(hz, 24 + idx * 62, 220, SynthInstrument.OCARINA_WOOD, gain = 0.54, slideToHz = hz * 1.03))
                            events.add(NoteEvent(hz * 0.5, 38 + idx * 62, 240, SynthInstrument.LIQUID_HARP, gain = 0.30))
                        }
                    }
                    else -> {
                        // 4. Great Sage Heroic Pentatonic Cadence + Spark Crackle
                        mixIceCrackleFreezeInto(buf, startMs = 40, count = 10, spreadMs = 300, baseFreqHz = 1950.0, gain = 0.34, seed = 7204L)
                        val heroic = doubleArrayOf(440.00, 587.33, 659.25, 880.00, 1174.66, 1760.00)
                        events.add(NoteEvent(220.00, 0, 660, SynthInstrument.RHODES_CHORD, gain = 0.34, attackMs = 10.0))
                        events.add(NoteEvent(293.66, 60, 620, SynthInstrument.RHODES_CHORD, gain = 0.30, attackMs = 12.0))
                        heroic.forEachIndexed { idx, hz ->
                            events.add(NoteEvent(hz, 32 + idx * 54, 290, SynthInstrument.KALIMBA_TINE, gain = 0.46, malletClick = 0.48))
                            events.add(NoteEvent(hz, 52 + idx * 54, 280, SynthInstrument.CELESTA_BELL, gain = 0.42, malletClick = 0.40))
                        }
                    }
                }
                mixEventsInto(buf, events)
                applyStudioReverb(buf, wet = 0.36)
                finalizePcm(buf)
            }

            else -> synthMascotVoice("mascot_pip", v)
        }
    }

    /**
     * Synthesizes a sweeping Arctic / northern wind gust using deterministic noise through a
     * time-varying 2-pole State-Variable Bandpass Filter (SVF) with a silky bell amplitude envelope.
     */
    private fun mixArcticWindSweepInto(
        buf: DoubleArray,
        startMs: Int,
        durationMs: Int,
        centerStartHz: Double,
        centerPeakHz: Double,
        centerEndHz: Double,
        q: Double,
        gain: Double,
        seed: Long
    ) {
        val startIdx = ((startMs.toLong() * SAMPLE_RATE) / 1000L).toInt().coerceIn(0, buf.size)
        val len = ((durationMs.toLong() * SAMPLE_RATE) / 1000L).toInt().coerceAtLeast(1)
        val endIdx = (startIdx + len).coerceAtMost(buf.size)
        var rng = seed xor 0x5DEECE66DL
        var low = 0.0
        var band = 0.0
        val damp = (1.0 / q.coerceAtLeast(0.8)).coerceIn(0.08, 1.4)
        for (i in startIdx until endIdx) {
            val t = (i - startIdx).toDouble() / len.toDouble()
            rng = (rng * 6364136223846793005L) + 1442695040888963407L
            val white = ((rng ushr 33).toDouble() / 2147483648.0) - 1.0
            val fc = if (t < 0.45) {
                val u = t / 0.45
                centerStartHz + (centerPeakHz - centerStartHz) * (u * u * (3.0 - 2.0 * u))
            } else {
                val u = (t - 0.45) / 0.55
                centerPeakHz + (centerEndHz - centerPeakHz) * (u * u * (3.0 - 2.0 * u))
            }.coerceIn(180.0, 9500.0)
            val f = (2.0 * sin(PI * fc / SAMPLE_RATE)).coerceIn(0.005, 0.95)
            val high = white - low - damp * band
            band += f * high
            low += f * band
            val env = sin(PI * t).coerceAtLeast(0.0).pow(1.35)
            // Add a faint whistling harmonic overtone when the gust peaks
            val whistle = sin(2.0 * PI * fc * ((i - startIdx).toDouble() / SAMPLE_RATE)) * 0.10 * env
            buf[i] += (band * 0.92 + whistle) * env * gain
        }
    }

    /**
     * Synthesizes delicate powdery falling snow & sparkling frost dust via high-frequency
     * shimmer-filtered noise modulated by gentle fluttering micro-envelopes.
     */
    private fun mixSnowFlurryDustInto(
        buf: DoubleArray,
        startMs: Int,
        durationMs: Int,
        gain: Double,
        seed: Long
    ) {
        val startIdx = ((startMs.toLong() * SAMPLE_RATE) / 1000L).toInt().coerceIn(0, buf.size)
        val len = ((durationMs.toLong() * SAMPLE_RATE) / 1000L).toInt().coerceAtLeast(1)
        val endIdx = (startIdx + len).coerceAtMost(buf.size)
        var rng = seed xor 0x123456789ABCDEFL
        var prev1 = 0.0
        var prev2 = 0.0
        for (i in startIdx until endIdx) {
            val t = (i - startIdx).toDouble() / len.toDouble()
            rng = (rng * 6364136223846793005L) + 1442695040888963407L
            val white = ((rng ushr 33).toDouble() / 2147483648.0) - 1.0
            // 2nd-order crisp high-pass air sparkle (leaves icy powdery hiss cleanly above ~4kHz)
            val hp = white - 1.35 * prev1 + 0.45 * prev2
            prev2 = prev1
            prev1 = white
            val timeSec = (i - startIdx).toDouble() / SAMPLE_RATE
            val flutter = 0.62 + 0.38 * sin(2.0 * PI * 17.5 * timeSec) * cos(2.0 * PI * 9.2 * timeSec)
            val env = sin(PI * t).coerceAtLeast(0.0).pow(1.1)
            buf[i] += hp * 0.28 * flutter * env * gain
        }
    }

    /**
     * Synthesizes physical-modeled freezing ice crackles & clinking crystal shards using
     * staggered inharmonic glass/ice modal partials (1.0, 2.756, 4.07) with razor-fast decay.
     */
    private fun mixIceCrackleFreezeInto(
        buf: DoubleArray,
        startMs: Int,
        count: Int,
        spreadMs: Int,
        baseFreqHz: Double,
        gain: Double,
        seed: Long
    ) {
        var rng = seed xor 0x7F4A7C159E3779B9L
        for (k in 0 until count) {
            rng = (rng * 6364136223846793005L) + 1442695040888963407L
            val r0 = ((rng ushr 33).toDouble() / 4294967296.0)
            rng = (rng * 6364136223846793005L) + 1442695040888963407L
            val r1 = ((rng ushr 33).toDouble() / 4294967296.0)

            val snapStartMs = startMs + (k * spreadMs / count.coerceAtLeast(1)) + (r0 * 18.0).toInt()
            val startIdx = ((snapStartMs.toLong() * SAMPLE_RATE) / 1000L).toInt().coerceIn(0, buf.size)
            val snapDurSamples = ((26 + (r1 * 44).toInt()) * SAMPLE_RATE) / 1000
            val endIdx = (startIdx + snapDurSamples).coerceAtMost(buf.size)
            val freq = (baseFreqHz * (0.78 + r0 * 0.62 + k * 0.03)).coerceIn(1200.0, 6200.0)
            val f2 = (freq * 2.756).coerceAtMost(14500.0)
            val f3 = (freq * 4.07).coerceAtMost(17000.0)
            val snapGain = gain * (0.55 + r1 * 0.45)

            for (i in startIdx until endIdx) {
                val dt = (i - startIdx).toDouble() / SAMPLE_RATE
                val decayFast = exp(-dt * 95.0)
                val decayRing = exp(-dt * 42.0)
                val click = if (i - startIdx < 48) {
                    (1.0 - (i - startIdx) / 48.0) * sin(2.0 * PI * f3 * dt) * 0.55
                } else 0.0
                val crystal = sin(2.0 * PI * freq * dt) * decayRing * 0.65 +
                    sin(2.0 * PI * f2 * dt) * decayFast * 0.35 +
                    click
                buf[i] += crystal * snapGain * 0.36
            }
        }
    }

    private fun synthMascotUnlockFanfare(mascotId: String): ShortArray {
        val voicePcm = synthMascotVoice(mascotId, 0)
        val fanfarePcm = when (mascotId) {
            "mascot_bloop" -> synthLegacyMascotBacking(SoundPackPreset.ARCADE)
            "mascot_kibo" -> synthLegacyMascotBacking(SoundPackPreset.WOOD)
            "mascot_frost_queen" -> {
                val buf = DoubleArray((SAMPLE_RATE * 960) / 1000)
                mixArcticWindSweepInto(buf, startMs = 0, durationMs = 740, centerStartHz = 540.0, centerPeakHz = 2600.0, centerEndHz = 1100.0, q = 3.2, gain = 0.44, seed = 2026L)
                mixIceCrackleFreezeInto(buf, startMs = 60, count = 14, spreadMs = 420, baseFreqHz = 2100.0, gain = 0.42, seed = 2027L)
                mixSnowFlurryDustInto(buf, startMs = 200, durationMs = 700, gain = 0.28, seed = 2028L)
                val frostNotes = doubleArrayOf(523.25, 659.25, 783.99, 987.77, 1046.50, 1318.51, 1567.98, 2093.00)
                val events = frostNotes.mapIndexed { i, hz ->
                    NoteEvent(hz, i * 62, 340, SynthInstrument.CELESTA_BELL, gain = 0.68, malletClick = 0.45)
                } + listOf(
                    NoteEvent(261.63, 0, 820, SynthInstrument.RHODES_CHORD, gain = 0.34, attackMs = 14.0),
                    NoteEvent(392.00, 120, 720, SynthInstrument.RHODES_CHORD, gain = 0.32, attackMs = 14.0),
                    NoteEvent(523.25, 260, 620, SynthInstrument.LIQUID_HARP, gain = 0.38)
                )
                mixEventsInto(buf, events)
                applyStudioReverb(buf, wet = 0.42)
                finalizePcm(buf)
            }
            "mascot_cinderella" -> {
                val buf = DoubleArray((SAMPLE_RATE * 1000) / 1000)
                mixSnowFlurryDustInto(buf, startMs = 0, durationMs = 620, gain = 0.26, seed = 4201L)
                mixIceCrackleFreezeInto(buf, startMs = 110, count = 10, spreadMs = 360, baseFreqHz = 2300.0, gain = 0.30, seed = 4202L)
                val cindyNotes = doubleArrayOf(523.25, 659.25, 783.99, 987.77, 1174.66, 1318.51, 1567.98, 2093.00)
                val events = cindyNotes.mapIndexed { i, hz ->
                    NoteEvent(hz, i * 58, 360, SynthInstrument.LIQUID_HARP, gain = 0.64)
                } + cindyNotes.takeLast(4).mapIndexed { i, hz ->
                    NoteEvent(hz, 240 + i * 70, 340, SynthInstrument.CELESTA_BELL, gain = 0.56, malletClick = 0.42)
                } + listOf(
                    NoteEvent(261.63, 0, 900, SynthInstrument.RHODES_CHORD, gain = 0.34, attackMs = 16.0),
                    NoteEvent(329.63, 100, 820, SynthInstrument.RHODES_CHORD, gain = 0.30, attackMs = 16.0),
                    NoteEvent(392.00, 200, 740, SynthInstrument.RHODES_CHORD, gain = 0.30, attackMs = 16.0)
                )
                mixEventsInto(buf, events)
                applyStudioReverb(buf, wet = 0.48)
                finalizePcm(buf)
            }
            "mascot_aurelia" -> {
                // Lantern Festival Reveal Fanfare
                val buf = DoubleArray((SAMPLE_RATE * 1020) / 1000)
                mixArcticWindSweepInto(
                    buf = buf,
                    startMs = 0,
                    durationMs = 680,
                    centerStartHz = 480.0,
                    centerPeakHz = 1580.0,
                    centerEndHz = 860.0,
                    q = 2.5,
                    gain = 0.25,
                    seed = 3409L
                )
                val coronaNotes = doubleArrayOf(587.33, 739.99, 880.00, 1108.73, 1174.66, 1479.98, 1760.00, 2349.32)
                val events = coronaNotes.mapIndexed { i, hz ->
                    NoteEvent(hz, i * 56, 360, SynthInstrument.LIQUID_HARP, gain = 0.64)
                } + coronaNotes.takeLast(4).mapIndexed { i, hz ->
                    NoteEvent(hz, 230 + i * 72, 340, SynthInstrument.CELESTA_BELL, gain = 0.54, malletClick = 0.38)
                } + listOf(
                    NoteEvent(293.66, 0, 900, SynthInstrument.RHODES_CHORD, gain = 0.36, attackMs = 16.0),
                    NoteEvent(369.99, 110, 800, SynthInstrument.RHODES_CHORD, gain = 0.30, attackMs = 16.0),
                    NoteEvent(440.00, 210, 720, SynthInstrument.RHODES_CHORD, gain = 0.30, attackMs = 16.0)
                )
                mixEventsInto(buf, events)
                applyStudioReverb(buf, wet = 0.48)
                finalizePcm(buf)
            }
            GameCatalog.RUNE_MASCOT_ID -> {
                val buf = DoubleArray(SAMPLE_RATE * 12 / 10)
                val notes = listOf(220.0, 329.63, 493.88, 659.25, 987.77, 880.0, 659.25)
                mixEventsInto(buf, notes.mapIndexed { i, hz ->
                    NoteEvent(hz, i * 106, 340, SynthInstrument.CELESTA_BELL, gain = 0.46, malletClick = 0.26)
                })
                applyStudioReverb(buf, wet = 0.38)
                finalizePcm(buf)
            }
            GameCatalog.REI_MASCOT_ID -> {
                val buf = DoubleArray(SAMPLE_RATE * 12 / 10)
                val notes = listOf(220.0, 329.63, 493.88, 659.25, 987.77, 880.0, 659.25)
                mixEventsInto(buf, notes.mapIndexed { i, hz ->
                    NoteEvent(hz, i * 90, 340, SynthInstrument.CELESTA_BELL, gain = 0.46, malletClick = 0.26)
                })
                applyStudioReverb(buf, wet = 0.38)
                finalizePcm(buf)
            }
            GameCatalog.VESPA_MASCOT_ID -> {
                val buf = DoubleArray(SAMPLE_RATE * 12 / 10)
                val notes = listOf(392.0, 493.88, 587.33, 783.99, 587.33, 987.77, 1567.98)
                mixEventsInto(buf, notes.mapIndexed { i, hz ->
                    NoteEvent(hz, i * 90, 340, SynthInstrument.CELESTA_BELL, gain = 0.46, malletClick = 0.26)
                })
                applyStudioReverb(buf, wet = 0.38)
                finalizePcm(buf)
            }
            GameCatalog.RIO_MASCOT_ID -> {
                val buf = DoubleArray(SAMPLE_RATE * 12 / 10)
                val notes = listOf(329.63, 392.0, 493.88, 220.0, 329.63, 440.0, 1318.51)
                mixEventsInto(buf, notes.mapIndexed { i, hz ->
                    NoteEvent(hz, i * 90, 340, SynthInstrument.CELESTA_BELL, gain = 0.46, malletClick = 0.26)
                })
                applyStudioReverb(buf, wet = 0.38)
                finalizePcm(buf)
            }
            GameCatalog.AKARI_MASCOT_ID -> {
                val buf = DoubleArray(SAMPLE_RATE * 12 / 10)
                val notes = listOf(329.63, 392.0, 493.88, 659.25, 783.99, 987.77, 1318.51)
                mixEventsInto(buf, notes.mapIndexed { i, hz ->
                    NoteEvent(hz, i * 105, 490, SynthInstrument.CELESTA_BELL, gain = 0.46, malletClick = 0.26)
                })
                applyStudioReverb(buf, wet = 0.38)
                finalizePcm(buf)
            }
            "mascot_wukong" -> {
                // Great Sage Ascension Unlock Fanfare: cloud wind rush + imperial gong + blazing pentatonic guzheng & dizi fanfare
                val buf = DoubleArray((SAMPLE_RATE * 1060) / 1000)
                mixArcticWindSweepInto(
                    buf = buf,
                    startMs = 0,
                    durationMs = 680,
                    centerStartHz = 340.0,
                    centerPeakHz = 2350.0,
                    centerEndHz = 840.0,
                    q = 2.8,
                    gain = 0.44,
                    seed = 7272L
                )
                mixIceCrackleFreezeInto(buf, startMs = 90, count = 12, spreadMs = 380, baseFreqHz = 1850.0, gain = 0.38, seed = 7273L)
                val sagePentatonic = doubleArrayOf(293.66, 329.63, 440.00, 587.33, 659.25, 880.00, 1174.66, 1760.00)
                val events = sagePentatonic.mapIndexed { i, hz ->
                    NoteEvent(hz, i * 52, 340, SynthInstrument.LIQUID_HARP, gain = 0.62, malletClick = 0.44)
                } + sagePentatonic.takeLast(5).mapIndexed { i, hz ->
                    NoteEvent(hz, 210 + i * 68, 360, SynthInstrument.CELESTA_BELL, gain = 0.56, malletClick = 0.48)
                } + listOf(
                    NoteEvent(146.83, 0, 940, SynthInstrument.RHODES_CHORD, gain = 0.42, attackMs = 8.0),
                    NoteEvent(220.00, 95, 860, SynthInstrument.RHODES_CHORD, gain = 0.34, attackMs = 12.0),
                    NoteEvent(293.66, 195, 760, SynthInstrument.RHODES_CHORD, gain = 0.32, attackMs = 12.0),
                    NoteEvent(1174.66, 460, 420, SynthInstrument.OCARINA_WOOD, gain = 0.46, slideToHz = 1318.51)
                )
                mixEventsInto(buf, events)
                applyStudioReverb(buf, wet = 0.40)
                finalizePcm(buf)
            }
            else -> synthLegacyMascotBacking(SoundPackPreset.CRYSTAL)
        }
        val offsetSamples = (SAMPLE_RATE * 260) / 1000
        val totalLen = maxOf(fanfarePcm.size, offsetSamples + voicePcm.size)
        val out = ShortArray(totalLen)
        for (i in 0 until totalLen) {
            val a = if (i < fanfarePcm.size) fanfarePcm[i].toInt() else 0
            val b = if (i >= offsetSamples && (i - offsetSamples) < voicePcm.size) voicePcm[i - offsetSamples].toInt() else 0
            out[i] = ((a * 0.78 + b * 0.88).toInt()).coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun synthLegacyMascotBacking(pack: SoundPackPreset): ShortArray {
        return when (pack) {
            SoundPackPreset.ARCADE -> {
                val arcadeSecretNotes = doubleArrayOf(523.25, 659.25, 783.99, 987.77, 1174.66, 987.77, 1318.51, 1567.98)
                val events = arcadeSecretNotes.mapIndexed { i, hz ->
                    NoteEvent(
                        freqHz = hz,
                        startMs = i * 74,
                        durationMs = if (i == 7) 260 else 70,
                        instrument = SynthInstrument.NES_PULSE_25,
                        gain = 0.85,
                        attackMs = 0.8
                    )
                }
                renderEvents(totalMs = 860, reverbWet = 0.0, events = events)
            }
            SoundPackPreset.WOOD -> {
                val buf = DoubleArray((SAMPLE_RATE * 720) / 1000)
                mixBubblePop(buf, startMs = 0, durationMs = 34, startHz = 720.0, endHz = 150.0, gain = 0.74)
                mixBubblePop(buf, startMs = 95, durationMs = 38, startHz = 280.0, endHz = 940.0, gain = 0.76)
                mixBubblePop(buf, startMs = 210, durationMs = 40, startHz = 360.0, endHz = 1180.0, gain = 0.80)
                val notes = doubleArrayOf(523.25, 659.25, 783.99, 1046.50, 1318.51, 1567.98)
                mixEventsInto(
                    buf,
                    notes.mapIndexed { i, hz ->
                        NoteEvent(hz, i * 66 + 35, 250, SynthInstrument.KALIMBA_TINE, gain = 0.84, malletClick = 0.60)
                    }
                )
                applyStudioReverb(buf, wet = 0.18)
                finalizePcm(buf)
            }
            SoundPackPreset.CYBER -> renderEvents(
                totalMs = 720,
                reverbWet = 0.24,
                events = listOf(
                    NoteEvent(180.0, 0, 240, SynthInstrument.PLASMA_SYNTH, gain = 0.68, slideToHz = 720.0, attackMs = 2.0),
                    NoteEvent(155.0, 220, 260, SynthInstrument.RHODES_CHORD, gain = 0.78, slideToHz = 42.0, attackMs = 1.2),
                    NoteEvent(2150.0, 215, 26, SynthInstrument.PLASMA_SYNTH, gain = 0.55, slideToHz = 2840.0, attackMs = 0.8),
                    NoteEvent(523.25, 230, 440, SynthInstrument.PLASMA_SYNTH, gain = 0.74, attackMs = 3.0),
                    NoteEvent(783.99, 275, 410, SynthInstrument.PLASMA_SYNTH, gain = 0.78, attackMs = 3.0),
                    NoteEvent(1046.50, 320, 370, SynthInstrument.PLASMA_SYNTH, gain = 0.84, attackMs = 3.0),
                    NoteEvent(1567.98, 365, 340, SynthInstrument.PLASMA_SYNTH, gain = 0.80, attackMs = 3.0)
                )
            )
            else -> {
                val notes = doubleArrayOf(587.33, 739.99, 880.00, 1174.66, 1479.98, 1760.00)
                val events = notes.mapIndexed { i, hz ->
                    NoteEvent(hz, i * 68, 280, SynthInstrument.CELESTA_BELL, gain = 0.84, malletClick = 0.58)
                } + listOf(
                    NoteEvent(293.66, 0, 680, SynthInstrument.RHODES_CHORD, gain = 0.34),
                    NoteEvent(440.00, 180, 520, SynthInstrument.RHODES_CHORD, gain = 0.34)
                )
                renderEvents(totalMs = 760, reverbWet = 0.28, events = events)
            }
        }
    }

    // Core DSP and formant synthesis helpers

    private fun renderEvents(
        totalMs: Int,
        reverbWet: Double,
        events: List<NoteEvent>
    ): ShortArray {
        val totalSamples = ((SAMPLE_RATE.toLong() * totalMs) / 1000L).toInt().coerceAtLeast(64)
        val buf = DoubleArray(totalSamples)
        mixEventsInto(buf, events)
        if (reverbWet > 0.005) {
            applyStudioReverb(buf, wet = reverbWet)
        }
        return finalizePcm(buf)
    }

    private fun mixEventsInto(buf: DoubleArray, events: List<NoteEvent>) {
        for (ev in events) {
            val startIdx = ((SAMPLE_RATE.toLong() * ev.startMs) / 1000L).toInt().coerceAtLeast(0)
            val durSamples = ((SAMPLE_RATE.toLong() * ev.durationMs) / 1000L).toInt().coerceAtLeast(16)
            if (startIdx >= buf.size) continue
            val endIdx = (startIdx + durSamples).coerceAtMost(buf.size)
            val attackSamples = ((ev.attackMs / 1000.0) * SAMPLE_RATE).coerceAtLeast(8.0)

            var phase = 0.0
            var detunePhaseA = 0.0
            var detunePhaseB = 0.0
            var clickNoiseState = 0x5A3C91E7

            for (i in startIdx until endIdx) {
                val localIdx = i - startIdx
                val progress = localIdx.toDouble() / durSamples.toDouble()
                val tSec = localIdx.toDouble() / SAMPLE_RATE.toDouble()

                val curHz = ev.freqHz + (ev.slideToHz - ev.freqHz) * progress
                val step = (2.0 * PI * curHz) / SAMPLE_RATE.toDouble()
                phase += step

                // Natural percussion/keyboard amplitude envelope
                val attackEnv = (localIdx / attackSamples).coerceIn(0.0, 1.0)
                val releaseEnv = ((endIdx - i) / (SAMPLE_RATE * 0.008)).coerceIn(0.0, 1.0)
                val decayRate = when (ev.instrument) {
                    SynthInstrument.CELESTA_BELL -> 4.2
                    SynthInstrument.KALIMBA_TINE -> 5.4
                    SynthInstrument.NES_PULSE_25, SynthInstrument.NES_SQUARE_50 -> 1.8
                    SynthInstrument.PLASMA_SYNTH -> 2.8
                    SynthInstrument.RHODES_CHORD -> 2.4
                    SynthInstrument.OCARINA_WOOD -> 2.2
                    SynthInstrument.LIQUID_HARP -> 4.6
                }
                val env = attackEnv * releaseEnv * exp(-decayRate * progress)

                val wave = when (ev.instrument) {
                    SynthInstrument.CELESTA_BELL -> {
                        // Celesta fundamental + glockenspiel bell overtone
                        val bellShimmer = exp(-14.0 * progress) * 0.24 * sin(phase * 5.8)
                        val octave = exp(-7.5 * progress) * 0.34 * sin(phase * 2.0)
                        val twelfth = exp(-9.0 * progress) * 0.16 * sin(phase * 3.0)
                        sin(phase) * 0.72 + octave + twelfth + bellShimmer
                    }

                    SynthInstrument.NES_PULSE_25 -> {
                        // Authentic 25% duty cycle NES pulse wave
                        val wrapped = phase % (2.0 * PI)
                        if (wrapped < 0.5 * PI) 0.82 else -0.28
                    }

                    SynthInstrument.NES_SQUARE_50 -> {
                        // Authentic 50% square wave + quantized 8-bit triangle sub-octave
                        val wrapped = phase % (2.0 * PI)
                        val sq = if (wrapped < PI) 0.65 else -0.65
                        val triRaw = (2.0 / PI) * kotlin.math.asin(sin(phase * 0.5))
                        val tri8Bit = kotlin.math.round(triRaw * 8.0) / 8.0
                        sq * 0.68 + tri8Bit * 0.42
                    }

                    SynthInstrument.KALIMBA_TINE -> {
                        // Physical Kalimba thumb-piano: warm fundamental + fast metallic 2.92x tine overtone + 0.5x gourd resonance
                        val tineMetal = exp(-16.0 * progress) * 0.45 * sin(phase * 2.92)
                        val secondHarm = exp(-8.0 * progress) * 0.24 * sin(phase * 2.0)
                        val woodBox = exp(-5.0 * progress) * 0.26 * sin(phase * 0.5)
                        sin(phase) * 0.76 + secondHarm + tineMetal + woodBox
                    }

                    SynthInstrument.PLASMA_SYNTH -> {
                        // Sci-Fi HUD: dual chorus-detuned FM plasma synth (+7 / -7 cents unison)
                        detunePhaseA += step * 1.0042
                        detunePhaseB += step * 0.9958
                        val fmMod = sin(phase * 2.0) * (1.25 * exp(-5.5 * progress) + 0.35)
                        val core = sin(phase + fmMod)
                        val chorusA = sin(detunePhaseA + fmMod * 0.7)
                        val chorusB = sin(detunePhaseB + fmMod * 0.7)
                        (core * 0.52 + chorusA * 0.34 + chorusB * 0.34)
                    }

                    SynthInstrument.RHODES_CHORD -> {
                        // Electric piano with 5.5 Hz tremolo
                        val tine = exp(-11.0 * progress) * 0.22 * sin(phase * 3.0)
                        val warm2nd = exp(-4.5 * progress) * 0.28 * sin(phase * 2.0)
                        val tremolo = 1.0 - 0.12 * (0.5 + 0.5 * sin(2.0 * PI * 5.5 * tSec))
                        (sin(phase) * 0.82 + warm2nd + tine) * tremolo
                    }

                    SynthInstrument.OCARINA_WOOD -> {
                        sin(phase) * 0.85 + 0.18 * sin(phase * 3.0) * exp(-4.0 * progress)
                    }

                    SynthInstrument.LIQUID_HARP -> {
                        val mod = sin(phase * 3.0) * 0.45 * exp(-7.0 * progress)
                        sin(phase + mod) * 0.78 + 0.28 * sin(phase * 2.0) * exp(-5.0 * progress)
                    }
                }

                // Optional physical wood/metal mallet strike transient in the first 4.5ms
                var malletSample = 0.0
                if (ev.malletClick > 0.01 && tSec < 0.0048) {
                    clickNoiseState = clickNoiseState xor (clickNoiseState shl 13)
                    clickNoiseState = clickNoiseState xor (clickNoiseState ushr 17)
                    clickNoiseState = clickNoiseState xor (clickNoiseState shl 5)
                    val white = (clickNoiseState and 0x7FFF).toDouble() / 16384.0 - 1.0
                    val clickEnv = exp(-tSec * 920.0)
                    val woodStrike = sin(2.0 * PI * (curHz * 3.4) * tSec) * 0.65 + white * 0.35
                    malletSample = woodStrike * clickEnv * ev.malletClick
                }

                buf[i] += (wave * env + malletSample) * ev.gain
            }
        }
    }

    /** Bubble pop / water-drop plop pitch sweep. */
    private fun mixBubblePop(
        buf: DoubleArray,
        startMs: Int,
        durationMs: Int,
        startHz: Double,
        endHz: Double,
        gain: Double
    ) {
        val startIdx = ((SAMPLE_RATE.toLong() * startMs) / 1000L).toInt().coerceAtLeast(0)
        val durSamples = ((SAMPLE_RATE.toLong() * durationMs) / 1000L).toInt().coerceAtLeast(16)
        if (startIdx >= buf.size) return
        val endIdx = (startIdx + durSamples).coerceAtMost(buf.size)

        var phase = 0.0
        for (i in startIdx until endIdx) {
            val local = i - startIdx
            val progress = local.toDouble() / durSamples.toDouble()
            // Fast exponential pitch curve gives the authentic liquid cavity snap
            val shaped = if (endHz > startHz) progress.pow(1.65) else 1.0 - (1.0 - progress).pow(2.2)
            val hz = startHz + (endHz - startHz) * shaped
            phase += (2.0 * PI * hz) / SAMPLE_RATE.toDouble()

            val env = sin(PI * progress).pow(0.75) * exp(-1.6 * progress)
            val lipSnap = if (progress > 0.72) sin(phase * 2.4) * 0.28 * (1.0 - progress) * 3.5 else 0.0
            buf[i] += (sin(phase) * 0.88 + lipSnap) * env * gain
        }
    }


    /**
     * 2-Formant Vocal Tract Synthesizer (`F1` mouth opening + `F2` tongue vowel position)
     * that turns harmonic glottal pulses into lifelike, expressive character vowel voices!
     */
    private fun mixFormantVoiceInto(buf: DoubleArray, syllables: List<FormantSyllable>) {
        for (syl in syllables) {
            val startIdx = ((SAMPLE_RATE.toLong() * syl.startMs) / 1000L).toInt().coerceAtLeast(0)
            val durSamples = ((SAMPLE_RATE.toLong() * syl.durationMs) / 1000L).toInt().coerceAtLeast(24)
            if (startIdx >= buf.size) continue
            val endIdx = (startIdx + durSamples).coerceAtMost(buf.size)

            var phase = 0.0
            var rng = 0x7A2B9C4D

            // 2-pole resonant bandpass filter states for Formant 1 (F1) and Formant 2 (F2)
            var f1Y1 = 0.0
            var f1Y2 = 0.0
            var f2Y1 = 0.0
            var f2Y2 = 0.0

            val attackSamples = (SAMPLE_RATE * 0.008).coerceAtLeast(12.0)
            val releaseSamples = (SAMPLE_RATE * 0.016).coerceAtLeast(24.0)

            for (i in startIdx until endIdx) {
                val local = i - startIdx
                val progress = local.toDouble() / durSamples.toDouble()
                val tSec = local.toDouble() / SAMPLE_RATE.toDouble()

                val shaped = progress.pow(syl.curveExp)
                val baseHz = syl.startHz + (syl.endHz - syl.startHz) * shaped
                val vib = if (syl.vibratoHz > 0.0) {
                    1.0 + syl.vibratoDepth * sin(2.0 * PI * syl.vibratoHz * tSec)
                } else {
                    1.0
                }
                val curHz = (baseHz * vib).coerceIn(120.0, 2800.0)
                phase += (2.0 * PI * curHz) / SAMPLE_RATE.toDouble()

                // Harmonic-rich glottal vocal cord source (fundamental + 5 overtones + breath)
                val glottal = sin(phase) * 0.58 +
                    sin(phase * 2.0) * 0.42 +
                    sin(phase * 3.0) * 0.28 +
                    sin(phase * 4.0) * 0.18 +
                    sin(phase * 5.0) * 0.11

                rng = rng xor (rng shl 13)
                rng = rng xor (rng ushr 17)
                rng = rng xor (rng shl 5)
                val breath = ((rng and 0x7FFF).toDouble() / 16384.0 - 1.0) * syl.breathiness
                val source = glottal + breath

                // Dynamic Formant 1 & Formant 2 resonators
                val f1Hz = (syl.f1StartHz + (syl.f1EndHz - syl.f1StartHz) * progress).coerceIn(250.0, 1600.0)
                val f2Hz = (syl.f2StartHz + (syl.f2EndHz - syl.f2StartHz) * progress).coerceIn(750.0, 3200.0)

                val r1 = exp(-PI * 110.0 / SAMPLE_RATE.toDouble())
                val a1F1 = 2.0 * r1 * cos(2.0 * PI * f1Hz / SAMPLE_RATE.toDouble())
                val b1F1 = -(r1 * r1)
                val f1Out = (1.0 - r1) * source + a1F1 * f1Y1 + b1F1 * f1Y2
                f1Y2 = f1Y1
                f1Y1 = f1Out

                val r2 = exp(-PI * 165.0 / SAMPLE_RATE.toDouble())
                val a1F2 = 2.0 * r2 * cos(2.0 * PI * f2Hz / SAMPLE_RATE.toDouble())
                val b1F2 = -(r2 * r2)
                val f2Out = (1.0 - r2) * source + a1F2 * f2Y1 + b1F2 * f2Y2
                f2Y2 = f2Y1
                f2Y1 = f2Out

                val vocalSample = f1Out * 0.65 + f2Out * 0.52 + sin(phase) * 0.30

                val attack = (local / attackSamples).coerceIn(0.0, 1.0)
                val release = ((endIdx - i) / releaseSamples).coerceIn(0.0, 1.0)
                val flutter = if (syl.flutterHz > 0.0) {
                    1.0 - syl.flutterDepth * (0.5 + 0.5 * sin(2.0 * PI * syl.flutterHz * tSec))
                } else {
                    1.0
                }
                val env = attack * release * sin(PI * progress.pow(0.72)).coerceAtLeast(0.18) * flutter

                buf[i] += vocalSample * env * syl.gain
            }
        }
    }

    /** 3-tap plate reverb (31ms, 57ms, 89ms reflections). */
    private fun applyStudioReverb(buf: DoubleArray, wet: Double) {
        val d1 = (SAMPLE_RATE * 0.031).toInt()
        val d2 = (SAMPLE_RATE * 0.057).toInt()
        val d3 = (SAMPLE_RATE * 0.089).toInt()
        val copy = buf.copyOf()
        for (i in buf.indices) {
            var refl = 0.0
            if (i >= d1) refl += copy[i - d1] * 0.52
            if (i >= d2) refl += copy[i - d2] * 0.32
            if (i >= d3) refl += copy[i - d3] * 0.18
            buf[i] = copy[i] * (1.0 - wet * 0.35) + refl * wet
        }
    }

    private fun finalizePcm(buf: DoubleArray): ShortArray {
        val out = ShortArray(buf.size)
        var peak = 0.01
        for (v in buf) {
            val a = abs(v)
            if (a > peak) peak = a
        }
        val norm = if (peak > 0.95) 0.95 / peak else 1.0
        for (i in buf.indices) {
            val limited = tanh(buf[i] * norm * 1.18)
            out[i] = (limited * 30500.0).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    private fun writeWavFile(file: File, pcm: ShortArray) {
        val dataBytes = pcm.size * 2
        val totalBytes = 36 + dataBytes
        val header = ByteArray(44)

        header[0] = 'R'.code.toByte()
        header[1] = 'I'.code.toByte()
        header[2] = 'F'.code.toByte()
        header[3] = 'F'.code.toByte()
        writeIntLE(header, 4, totalBytes)
        header[8] = 'W'.code.toByte()
        header[9] = 'A'.code.toByte()
        header[10] = 'V'.code.toByte()
        header[11] = 'E'.code.toByte()
        header[12] = 'f'.code.toByte()
        header[13] = 'm'.code.toByte()
        header[14] = 't'.code.toByte()
        header[15] = ' '.code.toByte()
        writeIntLE(header, 16, 16)
        writeShortLE(header, 20, 1)
        writeShortLE(header, 22, 1)
        writeIntLE(header, 24, SAMPLE_RATE)
        writeIntLE(header, 28, SAMPLE_RATE * 2)
        writeShortLE(header, 32, 2)
        writeShortLE(header, 34, 16)
        header[36] = 'd'.code.toByte()
        header[37] = 'a'.code.toByte()
        header[38] = 't'.code.toByte()
        header[39] = 'a'.code.toByte()
        writeIntLE(header, 40, dataBytes)

        val pcmBytes = ByteArray(dataBytes)
        var j = 0
        for (s in pcm) {
            val v = s.toInt()
            pcmBytes[j++] = (v and 0xFF).toByte()
            pcmBytes[j++] = ((v ushr 8) and 0xFF).toByte()
        }

        val tmp = File.createTempFile("sfx", ".partial", file.parentFile)
        try {
            FileOutputStream(tmp).use { fos ->
                fos.write(header)
                fos.write(pcmBytes)
            }
            check(tmp.renameTo(file))
        } finally {
            tmp.delete()
        }
    }

    private fun writeIntLE(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = (value and 0xFF).toByte()
        buf[offset + 1] = ((value ushr 8) and 0xFF).toByte()
        buf[offset + 2] = ((value ushr 16) and 0xFF).toByte()
        buf[offset + 3] = ((value ushr 24) and 0xFF).toByte()
    }

    private fun writeShortLE(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = (value and 0xFF).toByte()
        buf[offset + 1] = ((value ushr 8) and 0xFF).toByte()
    }
}
