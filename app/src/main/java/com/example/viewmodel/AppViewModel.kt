package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.audio.SoundEffectEngine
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
import com.example.data.model.MissedQuestionReview
import com.example.data.model.OperationType
import com.example.data.model.RewardCategory
import com.example.data.model.RewardItem
import com.example.data.repository.NumSparkRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AppViewModel(private val repository: NumSparkRepository) : ViewModel() {

    private val activeDay = MutableStateFlow(repository.currentEpochDay())
    val calendarDay = activeDay.asStateFlow()

    suspend fun refreshCalendarDay() {
        val today = repository.currentEpochDay()
        if (activeDay.value != today) {
            repository.ensureMissions()
            activeDay.value = today
        }
    }

    val loadedProfile: StateFlow<UserProfileEntity?> = repository.profile.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    private val profile: UserProfileEntity
        get() = loadedProfile.value ?: UserProfileEntity()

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
            "fx_none",
            GameCatalog.DEFAULT_THEME_ID
        )
    )

    val claimedChestIds: StateFlow<Set<String>> = repository.claimedChestIds.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptySet()
    )

    val dailyMissions: StateFlow<List<DailyMissionEntity>> = activeDay.flatMapLatest { repository.observeDailyMissions() }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val weeklyMissions: StateFlow<List<DailyMissionEntity>> = activeDay.flatMapLatest { repository.observeWeeklyMissions() }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val operationStats: StateFlow<List<OperationStatEntity>> = repository.operationStats.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val practiceDays = activeDay.flatMapLatest { repository.observePracticeDays(it) }.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList()
    )

    val heatmapActivity: StateFlow<Map<Long, Int>> = activeDay.flatMapLatest { repository.observeHeatmapActivity(35) }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyMap()
    )

    val activeMistakeCount = repository.activeMistakeCount.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    val instantFactCount = repository.instantFactCount.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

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

    val weeklyXp: StateFlow<Int> = activeDay.flatMapLatest { repository.observeCurrentWeekXp() }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0
    )

    private val _quickConfig = MutableStateFlow(QuickDrillConfig())
    val quickConfig: StateFlow<QuickDrillConfig> = _quickConfig.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _unlockEvent = MutableStateFlow<UnlockCelebrationEvent?>(null)
    val unlockEvent: StateFlow<UnlockCelebrationEvent?> = _unlockEvent.asStateFlow()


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
        if (profile.frostThemeTourEligible && !profile.frostThemeTourCompleted) {
            _showFrostThemeTour.value = true
        }
    }

    fun openFrostThemeTour() {
        val ownsFreyaOrGift = profile.frostThemeTourEligible ||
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
            val (ok, bonusGems) = repository.claimMissionWithBonus(mission)
            if (ok) {
                if (bonusGems > 0) {
                    SoundEffectEngine.playUnlockFanfare()
                    _toastMessage.value = "+${mission.rewardCoins}c, +${mission.rewardXp} XP & +$bonusGems Gems!"
                } else {
                    SoundEffectEngine.playCoinSparkle()
                    _toastMessage.value = "+${mission.rewardCoins} Coins & +${mission.rewardXp} XP claimed!"
                }
            }
        }
    }

    fun claimChapterChest(chest: ChapterChest) {
        viewModelScope.launch {
            val ok = repository.claimChapterChest(chest)
            if (ok) {
                SoundEffectEngine.playChestOpen()
                val gemSuffix = if (chest.rewardGems > 0) " & +${chest.rewardGems} Gems" else ""
                _toastMessage.value = "Opened ${chest.chapterName}! +${chest.rewardCoins} Coins$gemSuffix"
            }
        }
    }

    private val storeActions = mutableSetOf<String>()

    private fun storeAction(id: String, action: suspend (Boolean) -> Unit) {
        if (!storeActions.add(id)) return
        viewModelScope.launch {
            try {
                action(id in unlockedRewardIds.value || repository.localDao.isRewardUnlocked(id))
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (_: android.database.sqlite.SQLiteException) {
                _toastMessage.value = "Couldn’t save this change. Check device storage and try again."
            } finally {
                storeActions.remove(id)
            }
        }
    }

    fun buyOrEquipMascot(mascot: MascotDefinition) = unlockOrEquip(mascot, claimStreak = false)

    private fun unlockOrEquip(mascot: MascotDefinition, claimStreak: Boolean) {
        storeAction(mascot.id) { alreadyUnlocked ->
            val ok = repository.buyOrEquipMascot(mascot, alreadyUnlocked, claimFreyaStreak = claimStreak)
            when {
                !ok && claimStreak -> _toastMessage.value = "Check your streak and try again."
                !ok && profile.pendingSpendConflict -> _toastMessage.value = "Spending is paused. Keep practicing and sync your rewards."
                !ok -> {
                    val expired = mascot.isLimitedTime && mascot.id != GameCatalog.FROST_QUEEN_MASCOT_ID && !alreadyUnlocked && if (mascot.id == GameCatalog.AURELIA_MASCOT_ID) {
                        !GameCatalog.isAureliaBannerOpenNow()
                    } else {
                        GameCatalog.limitedEventDaysRemaining(
                            firstSeenEpochDay = profile.frostEventFirstSeenEpochDay,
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
                        fxId = if (mascot.isLimitedTime) "fx_none" else profile.equippedFxId,
                        accentHex = mascot.accentHex,
                        isMascot = true,
                        customNote = if (hasFreeGiftThemes) {
                            "Bonus Unlocked: Aurora Night UI Theme in Studio → Themes!"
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
        storeAction(item.id) { alreadyUnlocked ->
            val ok = repository.purchaseOrEquipReward(item, alreadyUnlocked)
            when {
                !ok && profile.pendingSpendConflict -> _toastMessage.value = "Spending is paused. Keep practicing and sync your rewards."
                !ok -> {
                    val requiredMascotId = item.exclusiveMascotId
                    _toastMessage.value = if (
                        requiredMascotId != null &&
                        requiredMascotId != "mascot_pip" &&
                        !unlockedRewardIds.value.contains(requiredMascotId)
                    ) {
                        val mascotName = GameCatalog.getMascotById(requiredMascotId).name
                        "Unlock $mascotName first to claim ${item.name}"
                    } else if (item.costGems > 0 && profile.sparkGems < item.costGems) {
                        "Need ${item.costGems} Gems to unlock ${item.name}"
                    } else {
                        "Need ${item.costCoins} coins to unlock ${item.name}"
                    }
                }
                !alreadyUnlocked -> {
                    val isFrostGear = item.exclusiveMascotId == GameCatalog.FROST_QUEEN_MASCOT_ID
                    val isCinderellaGear = item.exclusiveMascotId == GameCatalog.CINDERELLA_MASCOT_ID
                    val isAureliaGear = item.exclusiveMascotId == GameCatalog.AURELIA_MASCOT_ID
                    val isWukongGear = item.exclusiveMascotId == GameCatalog.WUKONG_MASCOT_ID
                    when {
                        isFrostGear -> SoundEffectEngine.playMascotUnlockFanfare(GameCatalog.FROST_QUEEN_MASCOT_ID)
                        isCinderellaGear -> SoundEffectEngine.playMascotUnlockFanfare(GameCatalog.CINDERELLA_MASCOT_ID)
                        isAureliaGear -> SoundEffectEngine.playMascotUnlockFanfare(GameCatalog.AURELIA_MASCOT_ID)
                        isWukongGear -> SoundEffectEngine.playMascotUnlockFanfare(GameCatalog.WUKONG_MASCOT_ID)
                        else -> SoundEffectEngine.playUnlockFanfare()
                    }
                    val p = profile
                    val rarity = when {
                        item.costGems >= 120 || item.costCoins >= 3000 -> "LEGENDARY ${item.category.label.uppercase()}"
                        item.costGems > 0 || item.costCoins >= 400 -> "EPIC ${item.category.label.uppercase()}"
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
                        mascotId = p.equippedMascotId,
                        hatId = if (item.category == RewardCategory.HAT) item.id else p.equippedHatId,
                        colorId = if (item.category == RewardCategory.COLOR) item.id else p.equippedColorId,
                        fxId = if (item.category == RewardCategory.FX || item.category == RewardCategory.THEME) item.id else p.equippedFxId,
                        accentHex = item.accentHex,
                        isMascot = false
                    )
                }
                else -> {
                    val isFrostEquip = item.exclusiveMascotId == GameCatalog.FROST_QUEEN_MASCOT_ID ||
                        profile.equippedMascotId == GameCatalog.FROST_QUEEN_MASCOT_ID
                    val isCinderellaEquip = (item.exclusiveMascotId == GameCatalog.CINDERELLA_MASCOT_ID ||
                            profile.equippedMascotId == GameCatalog.CINDERELLA_MASCOT_ID)
                    val isAureliaEquip = (item.exclusiveMascotId == GameCatalog.AURELIA_MASCOT_ID ||
                            profile.equippedMascotId == GameCatalog.AURELIA_MASCOT_ID)
                    val isWukongEquip = (item.exclusiveMascotId == GameCatalog.WUKONG_MASCOT_ID ||
                            profile.equippedMascotId == GameCatalog.WUKONG_MASCOT_ID)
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
                        isWukongEquip -> SoundEffectEngine.playMascotJoy(
                            variant = (System.currentTimeMillis() % 12L).toInt(),
                            mascotId = GameCatalog.WUKONG_MASCOT_ID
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
            if (!profile.frostThemeTourCompleted) {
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
                val p = profile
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
        onSaved: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val mastered = try {
                repository.recordMistakeRedemptionAttempt(expression, isCorrect)
            } catch (_: android.database.sqlite.SQLiteException) {
                _toastMessage.value = "Couldn’t save this answer. Check device storage."
                false
            }
            if (mastered) SoundEffectEngine.playCoinSparkle()
            onSaved(mastered)
        }
    }

    fun deleteMistakeRecord(expression: String) {
        viewModelScope.launch { repository.deleteMistakeRecord(expression) }
    }

    fun saveWarmup(coins: Int, xp: Int, solved: Int, done: (Boolean?) -> Unit) {
        viewModelScope.launch {
            val saved = try {
                repository.grantTrainingBonus(coins, xp, solved, workoutStepBit = 3)
            } catch (cancel: kotlinx.coroutines.CancellationException) {
                throw cancel
            } catch (_: Exception) {
                null
            }
            done(saved)
        }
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
            SoundEffectEngine.playMascotJoy(variant = 0, mascotId = profile.equippedMascotId)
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
                    mascotId = profile.equippedMascotId
                )
            }
        }
    }

    val freyaHistory = repository.localDao.observeFreyaHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun recordPracticeAttempt() {
        if (profile.lastStreakRewardEpochDay == repository.currentEpochDay()) return
        viewModelScope.launch { repository.recordPracticeAttempt() }
    }

    fun recordRivalPractice(id: String) {
        viewModelScope.launch { repository.recordRivalPractice(id) }
    }

    fun claimFreya() {
        val id = GameCatalog.FROST_QUEEN_MASCOT_ID
        if (id !in unlockedRewardIds.value) {
            unlockOrEquip(GameCatalog.getMascotById(id), claimStreak = true)
            return
        }
        storeAction(id) {
            if (repository.claimFreyaOwnerCoins()) {
                SoundEffectEngine.playCoinSparkle()
                _toastMessage.value = "+6,000 coins · Freya is yours to keep!"
            }
        }
    }

    fun startAppTour() {
        _showAppTour.value = true
    }

    fun dismissAppTour() {
        _showAppTour.value = false
    }

    fun redeemCode(code: String) {
        if (!BuildConfig.DEVELOPER_FEATURES) return
        viewModelScope.launch {
            when (val result = repository.redeemCode(code)) {
                com.example.data.repository.RedeemCodeResult.AllMascotsGranted -> {
                    SoundEffectEngine.playUnlockFanfare()
                    _toastMessage.value = "Current and future built-ins unlocked. Approved tester companions appear after sync."
                }
                is com.example.data.repository.RedeemCodeResult.CoinsGranted -> {
                    SoundEffectEngine.playUnlockFanfare()
                    val p = profile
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
                        _toastMessage.value = if (result.mascot.id == GameCatalog.AKARI_MASCOT_ID || result.mascot.id == GameCatalog.RIO_MASCOT_ID)
                            "${result.mascot.name}’s full kit is already in Studio."
                        else "${result.mascot.name} & all exclusive gear equipped!"
                    } else {
                        val isFreya = result.mascot.id == GameCatalog.FROST_QUEEN_MASCOT_ID
                        openThemeTourAfterUnlock = isFreya
                        SoundEffectEngine.playMascotUnlockFanfare(result.mascot.id)
                        val note = when (result.mascot.id) {
                            GameCatalog.AURELIA_MASCOT_ID -> "Unlocked via GETLIMITED2 · All Aurelia Hats, Effects, Coats, Titles & UI Themes Unhidden in Studio!"
                            GameCatalog.CINDERELLA_MASCOT_ID -> "Unlocked via GETLIMITED3 · All Ella Hats, Effects, Coats, Titles & UI Themes Unhidden in Studio!"
                            GameCatalog.RIO_MASCOT_ID -> "Neon Overpass · All ten Rio items unlocked"
                            GameCatalog.AKARI_MASCOT_ID -> "Lantern Festival · All ten Akari items unlocked"
                            GameCatalog.WUKONG_MASCOT_ID -> "Unlocked via GETLIMITED4 · All Wukong Crowns, Effects, Armor, Title & UI Themes Unhidden in Studio!"
                            else -> "Unlocked via GETFREYA · Includes All Freya Hats, Effects, Coats, Title & UI Themes!"
                        }
                        _unlockEvent.value = UnlockCelebrationEvent(
                            id = result.mascot.id,
                            title = result.mascot.name,
                            subtitle = "${result.mascot.speciesLabel} · ${result.mascot.personality}",
                            rarityLabel = "LIMITED EDITION UNLOCKED",
                            perkLabel = result.mascot.perkLabel,
                            mascotId = result.mascot.id,
                            hatId = "hat_none",
                            colorId = "color_default",
                            fxId = "fx_none",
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
        reminderMinute: Int,
        practiced: Boolean = false
    ) {
        _quickConfig.value = _quickConfig.value.copy(difficulty = recommendedDifficulty)
        viewModelScope.launch {
            val firstTime = repository.completeOnboarding(
                displayName = displayName,
                dailyGoalMinutes = dailyGoalMinutes,
                reminderEnabled = reminderEnabled,
                reminderHour = reminderHour,
                reminderMinute = reminderMinute,
                practiced = practiced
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
                val p = profile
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
            val bonusCoins = repository.claimSplitDuelDailyBonus()
            if (bonusCoins > 0) {
                SoundEffectEngine.playCoinSparkle()
                _toastMessage.value = "+$bonusCoins Coins · Daily Split Duel Bonus!"
            }
        }
    }

    fun completeExamLesson(lessonId: String, lessonTitle: String, rewardCoins: Int, rewardXp: Int) {
        viewModelScope.launch {
            val firstTime = repository.completeExamLesson(lessonId, rewardCoins, rewardXp)
            if (firstTime) {
                SoundEffectEngine.playUnlockFanfare()
                val p = profile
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
                _toastMessage.value = "Lesson complete. Replay rewards are available once per lesson each day."
            }
        }
    }

    private fun saveRound(
        report: (RoundSave) -> Unit,
        write: suspend () -> com.example.data.model.SessionSummaryResult
    ) {
        report(RoundSave.Saving)
        viewModelScope.launch {
            val saved = try {
                write()
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (_: Exception) {
                var retried = false
                report(RoundSave.Failed {
                    if (!retried) {
                        retried = true
                        saveRound(report, write)
                    }
                })
                return@launch
            }
            report(RoundSave.Saved(saved))
        }
    }

    fun recordCustomDrill(
        difficulty: Difficulty,
        duration: Int,
        correct: Int,
        wrong: Int,
        score: Int,
        combo: Int,
        attempts: List<com.example.data.repository.OperationAttemptRecord>,
        misses: List<MissedQuestionReview>,
        onResult: (RoundSave) -> Unit
    ) {
        saveRound(onResult) {
            repository.recordCompletedSession(
                mode = com.example.data.model.GameMode.SPEED_DRILL,
                difficulty = difficulty, durationSeconds = duration, elapsedSeconds = duration,
                correctCount = correct, wrongCount = wrong, score = score, maxCombo = combo,
                peakTier = 2, attempts = attempts, missedQuestions = misses
            )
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
        onResult: (RoundSave) -> Unit
    ) {
        saveRound(onResult) {
            repository.recordCompletedSession(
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
        }
    }

    suspend fun applyVerifiedPlayPurchase(
        tokenHash: String,
        productId: String,
        coinsForToken: Int,
        gemsForToken: Int,
        serverSparkCoins: Int,
        serverSparkGems: Int,
        serverPurchasedCoins: Int,
        serverPurchasedGems: Int,
        label: String,
        alreadyCreditedOnServer: Boolean,
        expectedOwnerUid: String
    ): Boolean {
        val newlyCreditedLocally = repository.applyVerifiedPlayPurchase(
            tokenHash = tokenHash,
            productId = productId,
            coinsForToken = coinsForToken,
            gemsForToken = gemsForToken,
            serverSparkCoins = serverSparkCoins,
            serverSparkGems = serverSparkGems,
            serverPurchasedCoins = serverPurchasedCoins,
            serverPurchasedGems = serverPurchasedGems,
            expectedOwnerUid = expectedOwnerUid
        )
        if (newlyCreditedLocally && !alreadyCreditedOnServer) {
            SoundEffectEngine.playUnlockFanfare()
            _toastMessage.value = "Unlocked $label!"
        }
        return newlyCreditedLocally
    }

    suspend fun recordPendingPlayPurchase(tokenHash: String, productId: String, checking: Boolean, expectedOwnerUid: String) {
        repository.recordPendingPlayPurchase(tokenHash, productId, checking, expectedOwnerUid)
    }

    suspend fun applyRefundedPlayPurchase(tokenHash: String, productId: String, expectedOwnerUid: String) {
        repository.applyRefundedPlayPurchase(tokenHash = tokenHash, productId = productId, expectedOwnerUid = expectedOwnerUid)
    }

    fun showToast(message: String) {
        _toastMessage.value = message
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


sealed interface RoundSave {
    data object Saving : RoundSave
    class Saved(val result: com.example.data.model.SessionSummaryResult) : RoundSave
    class Failed(val retry: () -> Unit) : RoundSave
}
