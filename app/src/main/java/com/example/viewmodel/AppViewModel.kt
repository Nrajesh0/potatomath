package com.example.viewmodel

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.audio.SoundEffectEngine
import com.example.data.backup.BackupFileHelper
import com.example.data.backup.BackupParseResult
import com.example.data.backup.BackupSnapshot
import com.example.data.backup.BackupSummary
import com.example.data.local.DailyMissionEntity
import com.example.data.local.MemoryFactEntity
import com.example.data.local.MistakeRecordEntity
import com.example.data.local.ModeRecordSummary
import com.example.data.local.OperationStatEntity
import com.example.data.local.QuestProgressEntity
import com.example.data.local.SessionHistoryEntity
import com.example.data.local.UserProfileEntity
import com.example.data.model.ChapterChest
import com.example.data.model.Difficulty
import com.example.data.model.GameCatalog
import com.example.data.model.MascotDefinition
import com.example.data.model.OperationType
import com.example.data.model.RewardCategory
import com.example.data.model.RewardItem
import com.example.data.repository.NumSparkRepository
import com.example.notifications.DailyReminderScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class QuickDrillConfig(
    val difficulty: Difficulty = Difficulty.EASY,
    val durationSeconds: Int = 120,
    val operation: OperationType = OperationType.MIXED
)

data class UnlockCelebrationEvent(
    val id: String,
    val title: String,
    val subtitle: String,
    val rarityLabel: String,
    val perkLabel: String? = null,
    val mascotId: String,
    val hatId: String,
    val colorId: String,
    val fxId: String,
    val accentHex: Long,
    val isMascot: Boolean,
    val ctaLabel: String = "Awesome! Equipped",
    val customNote: String? = null,
    val highlightBadges: List<String> = emptyList()
)

data class PendingBackupImport(
    val snapshot: BackupSnapshot,
    val summary: BackupSummary,
    val fileName: String? = null
)

data class BackupUiState(
    val currentSummary: BackupSummary? = null,
    val isBusy: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val pendingImport: PendingBackupImport? = null
)

class AppViewModel(private val repository: NumSparkRepository) : ViewModel() {

    val loadedProfile: StateFlow<UserProfileEntity?> = repository.profile.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    val profile: StateFlow<UserProfileEntity> = repository.profile.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = UserProfileEntity()
    )

    val recentSessions: StateFlow<List<SessionHistoryEntity>> = repository.recentSessions.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val modeRecords: StateFlow<Map<String, ModeRecordSummary>> = repository.modeRecords.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyMap()
    )

    val beatenBotNames: StateFlow<Set<String>> = repository.beatenBotNames.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptySet()
    )

    val questProgress: StateFlow<Map<String, QuestProgressEntity>> = repository.questProgress.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyMap()
    )

    val unlockedRewardIds: StateFlow<Set<String>> = repository.unlockedRewardIds.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = setOf(
            "mascot_pip",
            "title_spark",
            "hat_none",
            "color_default",
            "color_sky",
            "fx_none",
            GameCatalog.DEFAULT_THEME_ID
        )
    )

    val claimedChestIds: StateFlow<Set<String>> = repository.claimedChestIds.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptySet()
    )

    val dailyMissions: StateFlow<List<DailyMissionEntity>> = repository.observeDailyMissions().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val weeklyMissions: StateFlow<List<DailyMissionEntity>> = repository.observeWeeklyMissions().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val operationStats: StateFlow<List<OperationStatEntity>> = repository.operationStats.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val heatmapActivity: StateFlow<Map<Long, Int>> = repository.observeHeatmapActivity(35).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyMap()
    )

    val memoryFacts: StateFlow<Map<String, MemoryFactEntity>> = repository.memoryFacts.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyMap()
    )

    val mistakes: StateFlow<List<MistakeRecordEntity>> = repository.mistakes.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _quickConfig = MutableStateFlow(QuickDrillConfig())
    val quickConfig: StateFlow<QuickDrillConfig> = _quickConfig.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _unlockEvent = MutableStateFlow<UnlockCelebrationEvent?>(null)
    val unlockEvent: StateFlow<UnlockCelebrationEvent?> = _unlockEvent.asStateFlow()

    private val _showStreakBannerThisSession = MutableStateFlow(true)
    val showStreakBannerThisSession: StateFlow<Boolean> = _showStreakBannerThisSession.asStateFlow()

    private val _showAppTour = MutableStateFlow(false)
    val showAppTour: StateFlow<Boolean> = _showAppTour.asStateFlow()

    private val _recentQuestClearId = MutableStateFlow<String?>(null)
    val recentQuestClearId: StateFlow<String?> = _recentQuestClearId.asStateFlow()

    private val _showFrostPromoPopup = MutableStateFlow(false)
    val showFrostPromoPopup: StateFlow<Boolean> = _showFrostPromoPopup.asStateFlow()
    private var checkedFrostPromoThisLaunch = false

    private val _showAureliaPromoPopup = MutableStateFlow(false)
    val showAureliaPromoPopup: StateFlow<Boolean> = _showAureliaPromoPopup.asStateFlow()
    private var checkedAureliaPromoThisLaunch = false

    private val _showFrostThemeTour = MutableStateFlow(false)
    val showFrostThemeTour: StateFlow<Boolean> = _showFrostThemeTour.asStateFlow()
    private var checkedFrostThemeTourThisLaunch = false
    private var openThemeTourAfterUnlock = false

    private val _requestedVaultCategory = MutableStateFlow<RewardCategory?>(null)
    val requestedVaultCategory: StateFlow<RewardCategory?> = _requestedVaultCategory.asStateFlow()

    fun checkFrostPromoPopupOnLaunch() {
        if (checkedFrostPromoThisLaunch) return
        checkedFrostPromoThisLaunch = true
        if (GameCatalog.isAureliaBannerOpenNow()) return
        viewModelScope.launch {
            val shouldShow = repository.consumeFrostPromoPopupIfEligible()
            if (shouldShow) {
                _showFrostPromoPopup.value = true
            }
        }
    }

    fun checkAureliaPromoPopupOnLaunch() {
        if (checkedAureliaPromoThisLaunch) return
        checkedAureliaPromoThisLaunch = true
        viewModelScope.launch {
            val shouldShow = repository.consumeAureliaPromoPopupIfEligible()
            if (shouldShow) {
                _showAureliaPromoPopup.value = true
            }
        }
    }

    fun openAureliaPromoPreview() {
        _showAureliaPromoPopup.value = true
    }

    fun dismissAureliaPromoPopup() {
        _showAureliaPromoPopup.value = false
    }

    fun checkFrostThemeTourOnLaunch() {
        if (checkedFrostThemeTourThisLaunch) return
        checkedFrostThemeTourThisLaunch = true
        if (profile.value.frostThemeTourEligible && !profile.value.frostThemeTourCompleted) {
            _showFrostThemeTour.value = true
        }
    }

    fun openFrostThemeTour() {
        val ownsFreyaOrGift = profile.value.frostThemeTourEligible ||
            unlockedRewardIds.value.contains(GameCatalog.FROST_QUEEN_MASCOT_ID)
        if (ownsFreyaOrGift) {
            _showFrostThemeTour.value = true
        }
    }

    fun dismissFrostThemeTour() {
        _showFrostThemeTour.value = false
        viewModelScope.launch {
            repository.markFrostThemeTourCompleted()
        }
    }

    fun requestVaultCategory(category: RewardCategory) {
        _requestedVaultCategory.value = category
    }

    fun consumeRequestedVaultCategory() {
        _requestedVaultCategory.value = null
    }

    fun dismissFrostPromoPopup() {
        _showFrostPromoPopup.value = false
    }

    fun notifyQuestCleared(questNodeId: String) {
        _recentQuestClearId.value = questNodeId
    }

    fun consumeRecentQuestClear() {
        _recentQuestClearId.value = null
    }

    val todayEpochDay: Long get() = repository.currentEpochDay()

    init {
        viewModelScope.launch {
            repository.ensureInitialized()
        }
    }

    fun selectDifficulty(difficulty: Difficulty) {
        _quickConfig.value = _quickConfig.value.copy(difficulty = difficulty)
    }

    fun selectDuration(seconds: Int) {
        _quickConfig.value = _quickConfig.value.copy(durationSeconds = seconds)
    }

    fun selectOperation(op: OperationType) {
        _quickConfig.value = _quickConfig.value.copy(operation = op)
    }

    fun claimMission(mission: DailyMissionEntity) {
        viewModelScope.launch {
            val ok = repository.claimMission(mission)
            if (ok) {
                SoundEffectEngine.playCoinSparkle()
                _toastMessage.value = "+${mission.rewardCoins} Coins & +${mission.rewardXp} XP claimed!"
            }
        }
    }

    fun claimChapterChest(chest: ChapterChest) {
        viewModelScope.launch {
            val ok = repository.claimChapterChest(chest)
            if (ok) {
                SoundEffectEngine.playChestOpen()
                _toastMessage.value = "Opened ${chest.chapterName}! +${chest.rewardCoins} Coins"
            }
        }
    }

    fun buyOrEquipMascot(mascot: MascotDefinition) {
        viewModelScope.launch {
            val alreadyUnlocked = unlockedRewardIds.value.contains(mascot.id)
            val ok = repository.buyOrEquipMascot(mascot, alreadyUnlocked)
            when {
                !ok -> {
                    val expired = mascot.isLimitedTime && !alreadyUnlocked && if (mascot.id == GameCatalog.AURELIA_MASCOT_ID) {
                        !GameCatalog.isAureliaBannerOpenNow()
                    } else {
                        GameCatalog.limitedEventDaysRemaining(
                            firstSeenEpochDay = profile.value.frostEventFirstSeenEpochDay,
                            todayEpochDay = todayEpochDay,
                            durationDays = mascot.limitedDurationDays
                        ) <= 0
                    }
                    _toastMessage.value = if (expired) {
                        "${mascot.name}'s limited event has ended"
                    } else {
                        "Need ${mascot.costCoins} coins to unlock ${mascot.name}"
                    }
                }
                !alreadyUnlocked -> {
                    val isFreyaUnlock = mascot.id == GameCatalog.FROST_QUEEN_MASCOT_ID
                    val isAureliaUnlock = mascot.id == GameCatalog.AURELIA_MASCOT_ID
                    val hasFreeGiftThemes = GameCatalog.giftThemeIdsForMascot(mascot.id).isNotEmpty()
                    if (isFreyaUnlock) {
                        _showFrostPromoPopup.value = false
                        openThemeTourAfterUnlock = true
                    }
                    if (isAureliaUnlock) {
                        _showAureliaPromoPopup.value = false
                    }
                    SoundEffectEngine.playMascotUnlockFanfare(mascot.id)
                    val rarity = when {
                        mascot.isTrial -> "FREE TRIAL PREVIEW"
                        mascot.isLimitedTime -> "LIMITED EDITION SOVEREIGN"
                        mascot.costCoins >= 1400 -> "LEGENDARY COMPANION"
                        mascot.costCoins >= 700 -> "EPIC COMPANION"
                        else -> "NEW COMPANION"
                    }
                    _unlockEvent.value = UnlockCelebrationEvent(
                        id = mascot.id,
                        title = mascot.name,
                        subtitle = "${mascot.speciesLabel} · ${mascot.personality}",
                        rarityLabel = rarity,
                        perkLabel = mascot.perkLabel,
                        mascotId = mascot.id,
                        hatId = "hat_none",
                        colorId = "color_default",
                        fxId = profile.value.equippedFxId,
                        accentHex = mascot.accentHex,
                        isMascot = true,
                        customNote = if (hasFreeGiftThemes) {
                            "Gift Unlocked: 2 Free Full-App UI Themes in Studio → Themes!"
                        } else null
                    )
                }
                else -> {
                    SoundEffectEngine.playMascotJoy(variant = 0, mascotId = mascot.id)
                    _toastMessage.value = "${mascot.name} is now your active buddy!"
                }
            }
        }
    }

    fun buyOrEquipReward(item: RewardItem) {
        viewModelScope.launch {
            val alreadyUnlocked = unlockedRewardIds.value.contains(item.id)
            val ok = repository.purchaseOrEquipReward(item, alreadyUnlocked)
            when {
                !ok -> {
                    val requiredMascotId = item.exclusiveMascotId
                    _toastMessage.value = if (
                        requiredMascotId != null &&
                        requiredMascotId != "mascot_pip" &&
                        !unlockedRewardIds.value.contains(requiredMascotId)
                    ) {
                        val mascotName = GameCatalog.getMascotById(requiredMascotId).name
                        "Unlock $mascotName first to claim ${item.name}"
                    } else {
                        "Need ${item.costCoins} coins to unlock ${item.name}"
                    }
                }
                !alreadyUnlocked -> {
                    val isFrostGear = item.exclusiveMascotId == GameCatalog.FROST_QUEEN_MASCOT_ID
                    val isCinderellaGear = GameCatalog.isCinderellaEventActive && item.exclusiveMascotId == GameCatalog.CINDERELLA_MASCOT_ID
                    val isAureliaGear = GameCatalog.isAureliaEventActive && item.exclusiveMascotId == GameCatalog.AURELIA_MASCOT_ID
                    when {
                        isFrostGear -> SoundEffectEngine.playMascotUnlockFanfare(GameCatalog.FROST_QUEEN_MASCOT_ID)
                        isCinderellaGear -> SoundEffectEngine.playMascotUnlockFanfare(GameCatalog.CINDERELLA_MASCOT_ID)
                        isAureliaGear -> SoundEffectEngine.playMascotUnlockFanfare(GameCatalog.AURELIA_MASCOT_ID)
                        else -> SoundEffectEngine.playUnlockFanfare()
                    }
                    val p = profile.value
                    val rarity = when {
                        item.costCoins >= 900 -> "LEGENDARY ${item.category.label.uppercase()}"
                        item.costCoins >= 400 -> "EPIC ${item.category.label.uppercase()}"
                        else -> "RARE ${item.category.label.uppercase()}"
                    }
                    val perkText = when (item.category) {
                        RewardCategory.TITLE -> "Profile Badge Equipped"
                        RewardCategory.THEME -> "Full-App UI Theme Applied!"
                        else -> "Auto-Equipped on Your Buddy"
                    }
                    _unlockEvent.value = UnlockCelebrationEvent(
                        id = item.id,
                        title = item.name,
                        subtitle = item.description,
                        rarityLabel = rarity,
                        perkLabel = perkText,
                        mascotId = item.exclusiveMascotId ?: p.equippedMascotId,
                        hatId = if (item.category == RewardCategory.HAT) item.id else p.equippedHatId,
                        colorId = if (item.category == RewardCategory.COLOR) item.id else p.equippedColorId,
                        fxId = if (item.category == RewardCategory.FX || item.category == RewardCategory.THEME) item.id else p.equippedFxId,
                        accentHex = item.accentHex,
                        isMascot = false
                    )
                }
                else -> {
                    val isFrostEquip = item.exclusiveMascotId == GameCatalog.FROST_QUEEN_MASCOT_ID ||
                        profile.value.equippedMascotId == GameCatalog.FROST_QUEEN_MASCOT_ID
                    val isCinderellaEquip = GameCatalog.isCinderellaEventActive &&
                        (item.exclusiveMascotId == GameCatalog.CINDERELLA_MASCOT_ID ||
                            profile.value.equippedMascotId == GameCatalog.CINDERELLA_MASCOT_ID)
                    val isAureliaEquip = GameCatalog.isAureliaEventActive &&
                        (item.exclusiveMascotId == GameCatalog.AURELIA_MASCOT_ID ||
                            profile.value.equippedMascotId == GameCatalog.AURELIA_MASCOT_ID)
                    when {
                        isFrostEquip -> SoundEffectEngine.playMascotJoy(
                            variant = (System.currentTimeMillis() % 12L).toInt(),
                            mascotId = GameCatalog.FROST_QUEEN_MASCOT_ID
                        )
                        isCinderellaEquip -> SoundEffectEngine.playMascotJoy(
                            variant = (System.currentTimeMillis() % 12L).toInt(),
                            mascotId = GameCatalog.CINDERELLA_MASCOT_ID
                        )
                        isAureliaEquip -> SoundEffectEngine.playMascotJoy(
                            variant = (System.currentTimeMillis() % 12L).toInt(),
                            mascotId = GameCatalog.AURELIA_MASCOT_ID
                        )
                        else -> SoundEffectEngine.playEquip()
                    }
                    _toastMessage.value = if (item.category == RewardCategory.THEME) {
                        "Applied ${item.name}!"
                    } else {
                        "Equipped ${item.name}!"
                    }
                }
            }
        }
    }

    fun applyThemeById(themeId: String) {
        val item = GameCatalog.rewards.firstOrNull {
            it.id == themeId && it.category == RewardCategory.THEME
        } ?: return
        buyOrEquipReward(item)
    }

    fun dismissUnlockEvent() {
        _unlockEvent.value = null
        if (openThemeTourAfterUnlock) {
            openThemeTourAfterUnlock = false
            if (!profile.value.frostThemeTourCompleted) {
                _showFrostThemeTour.value = true
            }
        }
    }

    fun buyStreakFreeze() {
        viewModelScope.launch {
            val (ok, msg) = repository.buyStreakFreeze()
            if (ok) SoundEffectEngine.playPurchase() else SoundEffectEngine.playTap()
            _toastMessage.value = msg
        }
    }

    fun buyPrestigeStar() {
        viewModelScope.launch {
            val (ok, msg, newStars) = repository.buyPrestigeStar()
            if (ok) {
                SoundEffectEngine.playUnlockFanfare()
                val p = profile.value
                _unlockEvent.value = UnlockCelebrationEvent(
                    id = "prestige_star_${newStars}_${System.currentTimeMillis()}",
                    title = "Mastery Star ★$newStars",
                    subtitle = "Permanent Prestige Badge & +60 Companion Bond",
                    rarityLabel = "PRESTIGE MILESTONE",
                    perkLabel = "Displayed on Your Profile",
                    mascotId = p.equippedMascotId,
                    hatId = p.equippedHatId,
                    colorId = p.equippedColorId,
                    fxId = p.equippedFxId,
                    accentHex = 0xFFF59E0B,
                    isMascot = false
                )
            } else {
                SoundEffectEngine.playTap()
                _toastMessage.value = msg
            }
        }
    }

    fun toggleAutoSubmit(enabled: Boolean) {
        viewModelScope.launch { repository.updateAutoSubmit(enabled) }
    }

    fun toggleNumpadCalculatorLayout(calculatorLayout: Boolean) {
        viewModelScope.launch { repository.updateNumpadCalculatorLayout(calculatorLayout) }
    }

    fun recordMemoryFactAttempt(factKey: String, deckId: String, isCorrect: Boolean, responseMs: Long) {
        viewModelScope.launch {
            repository.recordMemoryFactAttempt(factKey, deckId, isCorrect, responseMs)
        }
    }

    fun recordMistakeRedemptionAttempt(
        expression: String,
        isCorrect: Boolean,
        onMastered: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val mastered = repository.recordMistakeRedemptionAttempt(expression, isCorrect)
            if (mastered) {
                SoundEffectEngine.playCoinSparkle()
                onMastered()
            }
        }
    }

    fun deleteMistakeRecord(expression: String) {
        viewModelScope.launch { repository.deleteMistakeRecord(expression) }
    }

    fun grantTrainingBonus(
        coins: Int,
        xp: Int,
        solvedCount: Int = 0,
        workoutStepBit: Int = 1,
        toast: String? = null
    ) {
        viewModelScope.launch {
            repository.grantTrainingBonus(coins, xp, solvedCount, workoutStepBit)
            if (toast != null) {
                _toastMessage.value = toast
            }
        }
    }

    fun toggleHaptics(enabled: Boolean) {
        viewModelScope.launch { repository.updateHaptics(enabled) }
    }

    fun toggleSound(enabled: Boolean) {
        SoundEffectEngine.enabled = enabled
        if (enabled) {
            SoundEffectEngine.playCorrect(3)
        }
        viewModelScope.launch { repository.updateSoundEnabled(enabled) }
    }

    fun updateSfxVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        SoundEffectEngine.sfxVolume = clamped
        viewModelScope.launch { repository.updateSfxVolume(clamped) }
    }

    fun toggleMascotVoices(enabled: Boolean) {
        SoundEffectEngine.mascotVoicesEnabled = enabled
        if (enabled) {
            SoundEffectEngine.playMascotJoy(variant = 0, mascotId = profile.value.equippedMascotId)
        }
        viewModelScope.launch { repository.updateMascotVoicesEnabled(enabled) }
    }

    fun selectSoundPack(packId: String) {
        SoundEffectEngine.setSoundPack(packId)
        SoundEffectEngine.playPackPreview(packId)
        viewModelScope.launch { repository.updateSoundPack(packId) }
    }

    fun toggleDarkTheme(enabled: Boolean) {
        viewModelScope.launch { repository.updateDarkTheme(enabled) }
    }

    fun selectSurfaceTheme(themeId: String) {
        viewModelScope.launch { repository.updateSurfaceTheme(themeId) }
    }

    fun selectAccentColor(accentId: String) {
        viewModelScope.launch { repository.updateAccentColor(accentId) }
    }

    fun highFiveMascot() {
        viewModelScope.launch {
            val (firstToday, coins) = repository.highFiveMascot()
            if (firstToday) {
                SoundEffectEngine.playCoinSparkle()
                _toastMessage.value = "Daily High-Five! +$coins Coins & +20 Companion Bond!"
            } else {
                SoundEffectEngine.playMascotJoy(
                    variant = (System.currentTimeMillis() % 12L).toInt(),
                    mascotId = profile.value.equippedMascotId
                )
            }
        }
    }

    fun dismissStreakBanner() {
        _showStreakBannerThisSession.value = false
    }

    fun startAppTour() {
        _showAppTour.value = true
    }

    fun dismissAppTour() {
        _showAppTour.value = false
    }

    fun redeemCode(code: String) {
        if (!BuildConfig.DEBUG) return
        viewModelScope.launch {
            when (val result = repository.redeemCode(code)) {
                is com.example.data.repository.RedeemCodeResult.CoinsGranted -> {
                    SoundEffectEngine.playUnlockFanfare()
                    val p = profile.value
                    _unlockEvent.value = UnlockCelebrationEvent(
                        id = "redeem_${result.code}_${System.currentTimeMillis()}",
                        title = "99,999 Coins",
                        subtitle = "Code ${result.code} redeemed",
                        rarityLabel = "COIN DROP",
                        perkLabel = null,
                        mascotId = p.equippedMascotId,
                        hatId = p.equippedHatId,
                        colorId = p.equippedColorId,
                        fxId = p.equippedFxId,
                        accentHex = 0xFF38BDF8,
                        isMascot = false,
                        ctaLabel = "Awesome!"
                    )
                }
                is com.example.data.repository.RedeemCodeResult.MascotUnlocked -> {
                    _showFrostPromoPopup.value = false
                    if (result.mascot.id == GameCatalog.AURELIA_MASCOT_ID) {
                        _showAureliaPromoPopup.value = false
                    }
                    SoundEffectEngine.preloadMascotClips(result.mascot.id)
                    if (result.alreadyOwned) {
                        SoundEffectEngine.playMascotJoy(variant = 0, mascotId = result.mascot.id)
                        _toastMessage.value = "${result.mascot.name} & all exclusive gear synced and equipped!"
                    } else {
                        val isFreya = result.mascot.id == GameCatalog.FROST_QUEEN_MASCOT_ID
                        openThemeTourAfterUnlock = isFreya
                        SoundEffectEngine.playMascotUnlockFanfare(result.mascot.id)
                        val p = profile.value
                        val note = when (result.mascot.id) {
                            GameCatalog.AURELIA_MASCOT_ID -> "Unlocked via GETLIMITED2 · All Aurelia Hats, Effects, Coats, Titles & UI Themes Unhidden in Studio!"
                            GameCatalog.CINDERELLA_MASCOT_ID -> "Unlocked via GETLIMITED3 · All Ella Hats, Effects, Coats, Titles & UI Themes Unhidden in Studio!"
                            else -> "Unlocked via GETFREYA · Includes All Freya Hats, Effects, Coats, Title & 2 Free Full-App UI Themes!"
                        }
                        _unlockEvent.value = UnlockCelebrationEvent(
                            id = result.mascot.id,
                            title = result.mascot.name,
                            subtitle = "${result.mascot.speciesLabel} · ${result.mascot.personality}",
                            rarityLabel = "LIMITED EDITION UNLOCKED",
                            perkLabel = result.mascot.perkLabel,
                            mascotId = result.mascot.id,
                            hatId = p.equippedHatId,
                            colorId = "color_default",
                            fxId = p.equippedFxId,
                            accentHex = result.mascot.accentHex,
                            isMascot = true,
                            customNote = note
                        )
                    }
                }
                is com.example.data.repository.RedeemCodeResult.Failed -> {
                    SoundEffectEngine.playTap()
                    _toastMessage.value = result.message
                }
            }
        }
    }

    fun updateDisplayName(name: String) {
        viewModelScope.launch {
            repository.updateDisplayName(name)
            _toastMessage.value = "Name updated"
        }
    }

    fun completeOnboarding(
        displayName: String,
        dailyGoalMinutes: Int,
        recommendedDifficulty: Difficulty,
        reminderEnabled: Boolean,
        reminderHour: Int,
        reminderMinute: Int
    ) {
        _quickConfig.value = _quickConfig.value.copy(difficulty = Difficulty.EASY)
        viewModelScope.launch {
            val firstTime = repository.completeOnboarding(
                displayName = displayName,
                dailyGoalMinutes = dailyGoalMinutes,
                reminderEnabled = reminderEnabled,
                reminderHour = reminderHour,
                reminderMinute = reminderMinute
            )
            if (firstTime) {
                SoundEffectEngine.playUnlockFanfare()
                _showAppTour.value = true
            } else {
                SoundEffectEngine.playVictory()
            }
        }
    }

    fun replayGuidedTour() {
        viewModelScope.launch {
            repository.resetOnboardingForReplay()
        }
    }

    fun updateDailyGoalMinutes(minutes: Int) {
        viewModelScope.launch {
            repository.updateDailyGoalMinutes(minutes)
            _toastMessage.value = "Goal set to $minutes min/day"
        }
    }

    fun updateReminderSettings(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            repository.updateReminderSettings(enabled, hour, minute)
        }
    }

    fun claimDailyMilestoneChest(tier: Int, title: String, rewardCoins: Int, rewardXp: Int) {
        viewModelScope.launch {
            val ok = repository.claimDailyMilestoneChest(tier, rewardCoins, rewardXp)
            if (ok) {
                SoundEffectEngine.playChestOpen()
                val p = profile.value
                _unlockEvent.value = UnlockCelebrationEvent(
                    id = "daily_chest_${todayEpochDay}_$tier",
                    title = title,
                    subtitle = "+$rewardCoins Coins · +$rewardXp XP",
                    rarityLabel = "DAILY CHEST",
                    perkLabel = "+12 Bond XP",
                    mascotId = p.equippedMascotId,
                    hatId = p.equippedHatId,
                    colorId = p.equippedColorId,
                    fxId = p.equippedFxId,
                    accentHex = if (tier == 3) 0xFFF59E0B else 0xFF38BDF8,
                    isMascot = false,
                    ctaLabel = "Collect"
                )
            }
        }
    }

    fun markSplitDuelPlayed() {
        viewModelScope.launch {
            repository.markDailyWorkoutStep(4)
        }
    }

    fun completeExamLesson(lessonId: String, lessonTitle: String, rewardCoins: Int, rewardXp: Int) {
        viewModelScope.launch {
            val firstTime = repository.completeExamLesson(lessonId, rewardCoins, rewardXp)
            if (firstTime) {
                SoundEffectEngine.playUnlockFanfare()
                val p = profile.value
                _unlockEvent.value = UnlockCelebrationEvent(
                    id = "dojo_$lessonId",
                    title = lessonTitle,
                    subtitle = "+$rewardCoins Coins · +$rewardXp XP",
                    rarityLabel = "TRICK MASTERED",
                    perkLabel = null,
                    mascotId = p.equippedMascotId,
                    hatId = p.equippedHatId,
                    colorId = p.equippedColorId,
                    fxId = p.equippedFxId,
                    accentHex = 0xFF0EA5E9,
                    isMascot = false,
                    ctaLabel = "Done"
                )
            } else {
                SoundEffectEngine.playVictory()
                _toastMessage.value = "+15 Coins · +20 XP"
            }
        }
    }

    fun recordArcadeSession(
        mode: com.example.data.model.GameMode,
        difficulty: Difficulty,
        durationSeconds: Int,
        elapsedSeconds: Int,
        correctCount: Int,
        wrongCount: Int,
        score: Int,
        maxCombo: Int,
        peakTier: Int = 1,
        attempts: List<com.example.data.repository.OperationAttemptRecord> = emptyList(),
        onResult: (com.example.data.model.SessionSummaryResult) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.recordCompletedSession(
                mode = mode,
                difficulty = difficulty,
                durationSeconds = durationSeconds,
                elapsedSeconds = elapsedSeconds.coerceAtLeast(1),
                correctCount = correctCount,
                wrongCount = wrongCount,
                score = score,
                maxCombo = maxCombo,
                peakTier = peakTier,
                attempts = attempts
            )
            onResult(result)
        }
    }

    private val _backupUiState = MutableStateFlow(BackupUiState())
    val backupUiState: StateFlow<BackupUiState> = _backupUiState.asStateFlow()

    fun refreshBackupSummary() {
        viewModelScope.launch {
            val summary = withContext(Dispatchers.IO) {
                repository.getCurrentBackupSummary()
            }
            _backupUiState.value = _backupUiState.value.copy(
                currentSummary = summary,
                errorMessage = null
            )
        }
    }

    fun exportBackupToUri(context: Context, uri: Uri) {
        val appContext = context.applicationContext
        _backupUiState.value = _backupUiState.value.copy(
            isBusy = true,
            statusMessage = null,
            errorMessage = null
        )
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val (json, summary) = repository.exportBackupJson()
                    BackupFileHelper.writeBackupToUri(appContext, uri, json)
                    summary
                }
            }
            result.onSuccess { summary ->
                SoundEffectEngine.playCoinSparkle()
                _backupUiState.value = _backupUiState.value.copy(
                    currentSummary = summary,
                    isBusy = false,
                    statusMessage = "Backup saved! (${summary.sessionCount} sessions · ${summary.unlockedItemCount} unlocks)",
                    errorMessage = null
                )
                _toastMessage.value = "Backup saved successfully!"
            }.onFailure { err ->
                SoundEffectEngine.playTap()
                _backupUiState.value = _backupUiState.value.copy(
                    isBusy = false,
                    errorMessage = err.message ?: "Could not save backup file."
                )
            }
        }
    }

    fun inspectBackupFromUri(context: Context, uri: Uri) {
        val appContext = context.applicationContext
        _backupUiState.value = _backupUiState.value.copy(
            isBusy = true,
            statusMessage = null,
            errorMessage = null,
            pendingImport = null
        )
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val (rawJson, fileName) = BackupFileHelper.readBackupFromUri(appContext, uri)
                    repository.parseAndValidateBackup(rawJson) to fileName
                }
            }
            result.onSuccess { (parseResult, fileName) ->
                when (parseResult) {
                    is BackupParseResult.Valid -> {
                        SoundEffectEngine.playTap()
                        _backupUiState.value = _backupUiState.value.copy(
                            isBusy = false,
                            errorMessage = null,
                            pendingImport = PendingBackupImport(
                                snapshot = parseResult.snapshot,
                                summary = parseResult.summary,
                                fileName = fileName
                            )
                        )
                    }
                    is BackupParseResult.Invalid -> {
                        SoundEffectEngine.playTap()
                        _backupUiState.value = _backupUiState.value.copy(
                            isBusy = false,
                            errorMessage = parseResult.reason,
                            pendingImport = null
                        )
                    }
                }
            }.onFailure { err ->
                SoundEffectEngine.playTap()
                _backupUiState.value = _backupUiState.value.copy(
                    isBusy = false,
                    errorMessage = err.message ?: "Could not read selected backup file.",
                    pendingImport = null
                )
            }
        }
    }

    fun confirmRestorePendingBackup(context: Context, onRestored: () -> Unit = {}) {
        val pending = _backupUiState.value.pendingImport ?: return
        val appContext = context.applicationContext
        _backupUiState.value = _backupUiState.value.copy(
            isBusy = true,
            errorMessage = null
        )
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    repository.restoreBackupSnapshot(pending.snapshot)
                }
            }
            result.onSuccess { restored ->
                val restoredSummary = restored.summary
                val restoredProfile = restored.profile
                var reminderNeedsReenable = false
                // Re-sync daily reminder schedule safely on device
                if (restoredProfile.reminderEnabled) {
                    val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                        ContextCompat.checkSelfPermission(
                            appContext,
                            Manifest.permission.POST_NOTIFICATIONS
                        ) == PackageManager.PERMISSION_GRANTED
                    if (canNotify) {
                        DailyReminderScheduler.scheduleDailyReminder(
                            appContext,
                            restoredProfile.reminderHour,
                            restoredProfile.reminderMinute
                        )
                    } else {
                        // Keep restored reminder time, but turn toggle off until permission is granted
                        DailyReminderScheduler.cancelDailyReminder(appContext)
                        withContext(Dispatchers.IO) {
                            repository.updateReminderSettings(
                                enabled = false,
                                hour = restoredProfile.reminderHour,
                                minute = restoredProfile.reminderMinute
                            )
                        }
                        reminderNeedsReenable = true
                    }
                } else {
                    DailyReminderScheduler.cancelDailyReminder(appContext)
                }

                // Dismiss any stale overlays from the previous profile
                _showFrostPromoPopup.value = false
                _showAureliaPromoPopup.value = false
                _showFrostThemeTour.value = false
                _unlockEvent.value = null

                // Sync audio preferences immediately before playing fanfare so muted backups stay silent
                SoundEffectEngine.enabled = restoredProfile.soundEnabled
                SoundEffectEngine.sfxVolume = restoredProfile.sfxVolume
                SoundEffectEngine.mascotVoicesEnabled = restoredProfile.mascotVoicesEnabled
                SoundEffectEngine.setSoundPack(restoredProfile.soundPackId)
                SoundEffectEngine.preloadMascotClips(restoredProfile.equippedMascotId)
                SoundEffectEngine.playUnlockFanfare()

                val status = buildString {
                    append("Restored ${restoredSummary.displayName} (Lv ${restoredSummary.level})!")
                    if (reminderNeedsReenable) {
                        append(" Re-enable Daily Reminder in Settings to allow notifications.")
                    }
                }
                _backupUiState.value = BackupUiState(
                    currentSummary = restoredSummary,
                    isBusy = false,
                    statusMessage = status,
                    errorMessage = null,
                    pendingImport = null
                )
                _toastMessage.value = "Backup restored for ${restoredSummary.displayName}!"
                onRestored()
            }.onFailure { err ->
                SoundEffectEngine.playTap()
                _backupUiState.value = _backupUiState.value.copy(
                    isBusy = false,
                    errorMessage = err.message ?: "Restore failed. Your existing progress was kept safe."
                )
            }
        }
    }

    fun cancelPendingImport() {
        _backupUiState.value = _backupUiState.value.copy(
            pendingImport = null,
            errorMessage = null
        )
    }

    fun clearBackupMessages() {
        _backupUiState.value = _backupUiState.value.copy(
            statusMessage = null,
            errorMessage = null
        )
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    class Factory(private val repository: NumSparkRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AppViewModel(repository) as T
        }
    }
}
