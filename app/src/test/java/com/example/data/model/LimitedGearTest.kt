package com.example.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LimitedGearTest {
    @Test fun limitedCompanionsOnlyShowTheirOwnWearables() {
        val limited = GameCatalog.mascots.filter { it.isLimitedTime }
        assertTrue(limited.isNotEmpty())
        for (mascot in limited) {
            for (item in GameCatalog.rewards) {
                val reset = GameCatalog.gearResetId(item.category)
                val shared = item.category !in listOf(RewardCategory.HAT, RewardCategory.FX, RewardCategory.COLOR)
                val visible = shared || item.exclusiveMascotId == mascot.id
                val label = "${mascot.id} / ${item.id}"
                assertEquals(label, visible, GameCatalog.showInStudio(item, mascot))
                assertEquals(label, visible || item.id == reset, GameCatalog.fitsMascot(item, mascot.id))
            }
        }
    }

    @Test fun standardCompanionsKeepGenericAndMatchingGear() {
        for (mascot in GameCatalog.mascots.filterNot { it.isLimitedTime }) {
            for (item in GameCatalog.rewards) {
                val expected = GameCatalog.gearResetId(item.category) == null ||
                    item.exclusiveMascotId == null || item.exclusiveMascotId == mascot.id
                assertEquals("${mascot.id} / ${item.id}", expected, GameCatalog.showInStudio(item, mascot))
            }
        }
    }
}
