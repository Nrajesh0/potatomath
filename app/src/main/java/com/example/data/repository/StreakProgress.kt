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

data class FreyaProgress(val days: Int = 0, val earnedDay: Long? = null, val claimed: Boolean = false)

// The history is descending and distinct. A completed run can be claimed later,
// even after a gap. Freezes protect the regular streak but cannot invent practice.
internal fun freyaProgress(history: List<Long>, today: Long): FreyaProgress {
    if (-1L in history) return FreyaProgress(15, claimed = true)
    var end = 0L
    var run = 0
    var current = 0
    for (day in history) {
        if (day > today || day <= 0) continue
        if (day != end - run) {
            end = day
            run = 0
        }
        run++
        if (run == 15) return FreyaProgress(15, end)
        if (end >= today - 1) current = run
    }
    return FreyaProgress(current)
}
