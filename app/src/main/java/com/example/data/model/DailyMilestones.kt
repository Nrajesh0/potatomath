package com.example.data.model

internal data class MilestoneChestSpec(
    val tier: Int,
    val title: String,
    val shortLabel: String,
    val requiredSteps: Int,
    val coins: Int,
    val xp: Int
)

internal val dailyMilestoneChests = listOf(
    MilestoneChestSpec(1, "Bronze Pouch", "Bronze", 1, 30, 35),
    MilestoneChestSpec(2, "Silver Crate", "Silver", 2, 50, 60),
    MilestoneChestSpec(3, "Royal Chest", "Royal", 3, 100, 100)
)
