package com.example.data.repository

import com.example.data.local.UserProfileEntity

internal data class StreakProgress(val day: Long, val days: Int, val freezes: Int, val usedFreeze: Boolean)

// Time zones can put local dates up to two calendar days apart. Preserve progress
// across that window without letting a bad future timestamp lock rewards forever.
private fun Long.aheadOf(today: Long) = this in (today + 1)..(today + 2)

internal fun UserProfileEntity.canClaimStreak(today: Long): Boolean =
    lastStreakRewardEpochDay != today && !lastStreakRewardEpochDay.aheadOf(today) &&
        !lastPlayedEpochDay.aheadOf(today)

internal fun UserProfileEntity.streakAfterPractice(today: Long): StreakProgress {
    if (lastPlayedEpochDay.aheadOf(today)) {
        return StreakProgress(lastPlayedEpochDay, currentStreak, streakFreezes, false)
    }
    val useFreeze = lastPlayedEpochDay == today - 2 && currentStreak > 0 && streakFreezes > 0
    val days = when {
        lastPlayedEpochDay == today -> maxOf(1, currentStreak)
        lastPlayedEpochDay == today - 1 || useFreeze -> currentStreak + 1
        else -> 1
    }
    return StreakProgress(today, days, if (useFreeze) streakFreezes - 1 else streakFreezes, useFreeze)
}
