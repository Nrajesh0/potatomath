package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.audio.SoundEffectEngine
import com.example.data.local.MemoryFactEntity
import com.example.data.local.MistakeRecordEntity
import com.example.data.local.ModeRecordSummary
import com.example.data.local.OperationStatEntity
import com.example.data.local.QuestProgressEntity
import com.example.data.local.SessionHistoryEntity
import com.example.data.local.UserProfileEntity
import com.example.data.model.ExamTricksCatalog
import com.example.data.model.FactMasteryTier
import com.example.data.model.GameCatalog
import com.example.data.model.GameMode
import com.example.data.model.MemoryCatalog
import com.example.data.model.OperationType
import com.example.data.model.QuestCampaignCatalog
import com.example.ui.components.AppTabHeader
import com.example.ui.components.AtmosphericScreenCanvas
import com.example.ui.components.SegmentedControl
import com.example.ui.components.SettingsGearButton
import com.example.ui.components.StatsActivityHeatmapCard
import com.example.ui.components.StatsJourneySnapshotStrip
import com.example.ui.components.StatsModeRecordRow
import com.example.ui.components.StatsOperationSkillMapCard
import com.example.ui.components.StatsOverviewData
import com.example.ui.components.StatsLeaderboardSection
import com.example.ui.components.StatsPersonalRecordsCarousel
import com.example.ui.components.StatsProgressionCard
import com.example.ui.components.StatsRecentSessionsBlock
import com.example.ui.components.StatsRunFilter
import com.example.ui.components.StatsSpeedIndexHeroCard
import com.example.ui.components.StatsStreakRewardsAndMilestonesCard
import com.example.ui.components.StatsTrendMetric
import com.example.ui.components.StoreHeaderButton
import com.example.ui.components.UnifiedStatusPill
import kotlin.math.roundToInt

private enum class StatsSection(val label: String) {
    OVERVIEW("Overview"),
    LEADERBOARD("Leaderboard")
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(
    leagueShortcut: (@Composable () -> Unit)? = null,
    checkAvailability: (suspend () -> String)? = null,
    profile: UserProfileEntity,
    recentSessions: List<SessionHistoryEntity>,
    modeRecords: Map<String, ModeRecordSummary>,
    operationStats: List<OperationStatEntity>,
    heatmapActivity: Map<Long, Int>,
    todayEpochDay: Long,
    questProgress: Map<String, QuestProgressEntity> = emptyMap(),
    memoryFacts: Map<String, MemoryFactEntity> = emptyMap(),
    mistakes: List<MistakeRecordEntity> = emptyList(),
    beatenBotNames: Set<String> = emptySet(),
    onTrainOperation: (OperationType) -> Unit,
    onOpenQuests: () -> Unit = {},
    onOpenMemoryVault: () -> Unit = {},
    onOpenMistakeNotebook: () -> Unit = {},
    onOpenExamDojo: () -> Unit = {},
    onOpenStore: () -> Unit = {},
    onOpenAuth: () -> Unit = {},
    currentUserUid: String? = null,
    weeklyXp: Int = 0,
    weeklyLeaderboardEnabled: Boolean = false,
    leagueAccount: com.example.viewmodel.CloudAccountViewModel? = null,
    emailVerified: Boolean = false,
    onStartRanked: () -> Unit = {},
    onOpenSettings: () -> Unit,
    practiceDays: List<com.example.data.local.PracticeDay> = emptyList(),
    modifier: Modifier = Modifier
) {
    var activeSection by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(StatsSection.OVERVIEW) }
    var selectedMetric by remember { mutableStateOf(StatsTrendMetric.SPEED) }
    var selectedFilter by remember { mutableStateOf(StatsRunFilter.ALL) }
    var showIndexBreakdown by remember { mutableStateOf(false) }
    var selectedHeatmapDay by remember(todayEpochDay) { mutableStateOf<Long?>(null) }

    val overallAcc = if (profile.totalSolved > 0) {
        ((profile.totalCorrect * 100.0) / profile.totalSolved).roundToInt()
    } else 0
    val statsMap = remember(operationStats) { operationStats.associateBy { it.operation } }
    val botDuelRuns = modeRecords[GameMode.BOT_DUEL.name]?.runCount ?: 0

    val speedIdx = ((profile.bestQpm / 45.0) * 350.0).coerceIn(0.0, 350.0).roundToInt()
    val accIdx = (overallAcc * 2.5).roundToInt()
    val eloIdx = if (botDuelRuns > 0) {
        (((profile.botElo - 600) / 1800.0) * 250.0).coerceIn(0.0, 250.0).roundToInt()
    } else 0
    val streakIdx = (profile.bestStreak * 15).coerceAtMost(150)
    val brainScore = if (profile.totalSolved == 0) 0 else (speedIdx + accIdx + eloIdx + streakIdx).coerceIn(0, 999)

    val rankLabel = when {
        profile.totalSolved == 0 -> "Unranked"
        brainScore >= 850 -> "Grandmaster"
        brainScore >= 700 -> "Virtuoso"
        brainScore >= 550 -> "Prodigy"
        brainScore >= 380 -> "Tactician"
        brainScore >= 200 -> "Sprinter"
        else -> "Rookie"
    }

    val coreOps = remember {
        listOf(
            OperationType.ADD,
            OperationType.SUB,
            OperationType.MUL,
            OperationType.DIV,
            OperationType.SQUARES
        )
    }
    val advancedOps = remember(statsMap) {
        listOf(
            OperationType.PERCENT,
            OperationType.ROOTS_CUBES,
            OperationType.MISSING,
            OperationType.CHAINS
        ).filter { (statsMap[it.name]?.totalAttempts ?: 0) > 0 }
    }
    val masteryOps = remember(coreOps, advancedOps) { coreOps + advancedOps }

    val attemptedOps = remember(coreOps, statsMap) {
        coreOps.mapNotNull { op ->
            val stat = statsMap[op.name]
            if (stat != null && stat.totalAttempts >= 2) op to stat else null
        }
    }
    val strongestOp = remember(attemptedOps) {
        attemptedOps.maxByOrNull { (_, s) ->
            (s.correctAttempts.toDouble() / s.totalAttempts) - (s.totalResponseMs.toDouble() / s.totalAttempts / 20000.0)
        }?.first
    }
    val weakestOp = remember(attemptedOps) {
        attemptedOps.minByOrNull { (_, s) ->
            (s.correctAttempts.toDouble() / s.totalAttempts) - (s.totalResponseMs.toDouble() / s.totalAttempts / 20000.0)
        }?.first ?: OperationType.MIXED
    }

    val activeQuestIds = remember { GameCatalog.activeQuestNodes.map { it.id }.toSet() }
    val questStars = remember(questProgress, activeQuestIds) {
        questProgress.entries.sumOf { (id, entity) -> if (id in activeQuestIds) entity.starsEarned else 0 }
    }
    val maxQuestStars = GameCatalog.activeQuestNodes.size * 3
    val totalChaptersCount = QuestCampaignCatalog.activeMaxChapter
    val unlockedChaptersCount = remember(questProgress, totalChaptersCount) {
        val starsById = questProgress.mapValues { it.value.starsEarned }
        QuestCampaignCatalog.computeUnlockedChapters(starsById).count { it <= totalChaptersCount }
    }
    val campaignRankTitle = remember(questStars) { QuestCampaignCatalog.rankForStars(questStars).title }

    val memoryMasteredCount = remember(memoryFacts) {
        memoryFacts.values.count { MemoryCatalog.classifyMastery(it) == FactMasteryTier.INSTANT }
    }
    val memoryTotalTrackedCount = remember(memoryFacts) {
        memoryFacts.values.count { it.attempts > 0 }
    }
    val completedDojoLessons = remember(profile.completedLessonIds) {
        profile.completedLessonIds.split(",").count { it.isNotBlank() }
    }
    val totalDojoLessons = ExamTricksCatalog.lessons.size
    val activeMistakesCount = remember(mistakes) { mistakes.count { !it.mastered } }

    val chronologicalRuns = remember(recentSessions) { recentSessions.take(12).reversed() }
    val trendValues = remember(chronologicalRuns, selectedMetric) {
        chronologicalRuns.map { s ->
            when (selectedMetric) {
                StatsTrendMetric.SPEED -> s.qpm.toFloat()
                StatsTrendMetric.ACCURACY -> s.accuracyPercent.toFloat()
                StatsTrendMetric.SCORE -> s.score.toFloat()
            }
        }
    }
    val trendLabels = remember(chronologicalRuns) {
        chronologicalRuns.map { s ->
            val questTitle = s.questNodeId?.let { GameCatalog.getQuestById(it) }?.let { "Stage ${it.stageNumber}" }
            val modeLabel = questTitle ?: GameMode.entries.firstOrNull { it.name == s.mode }?.label ?: s.mode
            val diffLabel = s.difficulty.lowercase().replaceFirstChar { it.uppercase() }
            "$modeLabel · $diffLabel"
        }
    }
    val trendDelta = remember(trendValues) {
        if (trendValues.size >= 4) {
            val mid = trendValues.size / 2
            trendValues.drop(mid).average() - trendValues.take(mid).average()
        } else if (trendValues.size >= 2) {
            (trendValues.last() - trendValues.first()).toDouble()
        } else 0.0
    }

    val modeRecordList = remember(modeRecords) {
        GameMode.entries.mapNotNull { mode ->
            val rec = modeRecords[mode.name]
            if ((rec?.runCount ?: 0) > 0 || mode == GameMode.SPEED_DRILL || mode == GameMode.QUEST) {
                StatsModeRecordRow(
                    mode = mode,
                    bestScore = rec?.bestScore ?: 0,
                    runCount = rec?.runCount ?: 0,
                    bestAccuracy = rec?.bestAccuracy ?: 0,
                    bestQpm = rec?.bestQpm ?: 0.0
                )
            } else null
        }.sortedWith(
            compareByDescending<StatsModeRecordRow> { it.runCount > 0 }
                .thenByDescending { it.bestScore }
                .thenByDescending { it.runCount }
        )
    }

    val bestComboEver = remember(modeRecords, recentSessions) {
        maxOf(
            modeRecords.values.maxOfOrNull { it.bestCombo } ?: 0,
            recentSessions.maxOfOrNull { it.maxCombo } ?: 0
        )
    }

    val filteredRuns = remember(recentSessions, selectedFilter) {
        recentSessions.filter { s ->
            when (selectedFilter) {
                StatsRunFilter.ALL -> true
                StatsRunFilter.QUESTS -> s.mode == GameMode.QUEST.name
                StatsRunFilter.SPRINTS -> s.mode == GameMode.SPEED_DRILL.name ||
                    s.mode == GameMode.SURVIVAL.name ||
                    s.mode == GameMode.DAILY_CHALLENGE.name
                StatsRunFilter.ARCADE -> s.mode.startsWith("ARCADE_")
                StatsRunFilter.DUELS -> s.mode == GameMode.BOT_DUEL.name
            }
        }
    }

    val activeDaysLast35 = remember(heatmapActivity, todayEpochDay) {
        val start = todayEpochDay - 34L
        heatmapActivity.count { (day, cnt) -> day in start..todayEpochDay && cnt > 0 }
    }
    val solvedToday = heatmapActivity[todayEpochDay] ?: 0
    val dailyGoalTarget = remember(profile.dailyGoalMinutes) {
        GameCatalog.dailyGoalSolvedTarget(profile.dailyGoalMinutes)
    }

    val overviewData = StatsOverviewData(
        profile = profile,
        overallAcc = overallAcc,
        brainScore = brainScore,
        rankLabel = rankLabel,
        speedIdx = speedIdx,
        accIdx = accIdx,
        eloIdx = eloIdx,
        streakIdx = streakIdx,
        botDuelRuns = botDuelRuns,
        strongestOp = strongestOp,
        weakestOp = weakestOp,
        solvedToday = solvedToday,
        dailyGoalTarget = dailyGoalTarget,
        questStars = questStars,
        maxQuestStars = maxQuestStars,
        unlockedChaptersCount = unlockedChaptersCount,
        totalChaptersCount = totalChaptersCount,
        campaignRankTitle = campaignRankTitle,
        memoryMasteredCount = memoryMasteredCount,
        memoryTotalTrackedCount = memoryTotalTrackedCount,
        completedDojoLessons = completedDojoLessons,
        totalDojoLessons = totalDojoLessons,
        activeMistakesCount = activeMistakesCount,
        heatmapActivity = heatmapActivity,
        todayEpochDay = todayEpochDay,
        trendValues = trendValues,
        trendLabels = trendLabels,
        trendDelta = trendDelta,
        bestComboEver = bestComboEver
    )

    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    var refresh by remember { mutableStateOf(0L) }
    var refreshing by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(refresh) {
        if (refreshing) { kotlinx.coroutines.delay(500); refreshing = false }
    }
    AtmosphericScreenCanvas(scrollState = listState, modifier = modifier) {
        val content: @Composable () -> Unit = {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 580.dp),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 2.dp, bottom = 128.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                AppTabHeader(
                    title = "Stats",
                    subtitle = if (profile.currentStreak > 0) {
                        "${profile.currentStreak}-day streak · $solvedToday/$dailyGoalTarget today"
                    } else {
                        "$campaignRankTitle · $solvedToday/$dailyGoalTarget today"
                    },
                    trailing = {
                        UnifiedStatusPill(
                            coins = profile.sparkCoins,
                            gems = profile.sparkGems,
                            onClick = {
                                SoundEffectEngine.playTap()
                                onOpenStore()
                            }
                        )
                        StoreHeaderButton(
                            onClick = {
                                SoundEffectEngine.playTap()
                                onOpenStore()
                            }
                        )
                        SettingsGearButton(
                            onClick = {
                                SoundEffectEngine.playTap()
                                onOpenSettings()
                            }
                        )
                    }
                )
            }

            item {
                SegmentedControl(
                    options = StatsSection.entries,
                    selected = activeSection,
                    labelFor = { it.label },
                    tagFor = { "stats_tab_${it.name.lowercase()}" },
                    onSelect = {
                        SoundEffectEngine.playTap()
                        activeSection = it
                    }
                )
            }

            when (activeSection) {
                StatsSection.OVERVIEW -> {
                    item {
                        StatsSpeedIndexHeroCard(
                            data = overviewData,
                            showBreakdown = showIndexBreakdown,
                            onToggleBreakdown = { showIndexBreakdown = !showIndexBreakdown },
                            onTrainOperation = onTrainOperation,
                            onOpenMistakeNotebook = onOpenMistakeNotebook
                        )
                    }
                    item {
                        com.example.ui.components.PracticeTrendsCard(practiceDays, todayEpochDay)
                    }
                    item {
                        StatsStreakRewardsAndMilestonesCard(
                            profile = profile,
                            solvedToday = solvedToday,
                            dailyGoalTarget = dailyGoalTarget
                        )
                    }
                    item {
                        StatsJourneySnapshotStrip(
                            data = overviewData,
                            onOpenQuests = onOpenQuests,
                            onOpenMemoryVault = onOpenMemoryVault,
                            onOpenMistakeNotebook = onOpenMistakeNotebook,
                            onOpenExamDojo = onOpenExamDojo
                        )
                    }
                    item {
                        StatsProgressionCard(
                            selectedMetric = selectedMetric,
                            onSelectMetric = { selectedMetric = it },
                            values = trendValues,
                            labels = trendLabels,
                            delta = trendDelta
                        )
                    }
                    item {
                        StatsOperationSkillMapCard(
                            coreOps = coreOps,
                            masteryOps = masteryOps,
                            statsMap = statsMap,
                            strongestOp = strongestOp,
                            weakestOp = weakestOp,
                            onTrainOperation = onTrainOperation
                        )
                    }
                    item {
                        StatsActivityHeatmapCard(
                            heatmapActivity = heatmapActivity,
                            todayEpochDay = todayEpochDay,
                            activeDaysLast35 = activeDaysLast35,
                            bestStreak = profile.bestStreak,
                            selectedHeatmapDay = selectedHeatmapDay,
                            onSelectDay = { selectedHeatmapDay = it }
                        )
                    }
                    item {
                        StatsPersonalRecordsCarousel(modeRecordList = modeRecordList)
                    }
                    item {
                        StatsRecentSessionsBlock(
                            selectedFilter = selectedFilter,
                            onSelectFilter = { selectedFilter = it },
                            filteredRuns = filteredRuns,
                            todayEpochDay = todayEpochDay
                        )
                    }
                }

                StatsSection.LEADERBOARD -> {
                    item {
                        if (leagueShortcut != null) leagueShortcut() else StatsLeaderboardSection(
                            checkAvailability = checkAvailability,
                            refresh = refresh,
                            profile = profile,
                            weeklyXp = weeklyXp,
                            currentUserUid = currentUserUid,
                            weeklyLeaderboardEnabled = weeklyLeaderboardEnabled,
                            leagueAccount = leagueAccount,
                            emailVerified = emailVerified,
                            onStartRanked = onStartRanked,
                            onOpenAuth = onOpenAuth
                        )
                    }
                }
            }
        }
        }
        if (activeSection == StatsSection.LEADERBOARD && weeklyLeaderboardEnabled &&
            leagueShortcut == null && emailVerified && leagueAccount != null) {
            androidx.compose.material3.pulltorefresh.PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = {
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (refresh == 0L || now - refresh >= 60000L) {
                        refresh = now
                        refreshing = true
                    }
                }
            ) { content() }
        } else content()
    }
}
