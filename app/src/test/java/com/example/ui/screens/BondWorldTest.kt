package com.example.ui.screens

import com.example.data.model.GameCatalog
import org.junit.Assert.assertEquals
import org.junit.Test

class BondWorldTest {
    @Test fun everyInstalledCompanionHasItsOwnLevelTenWorld() {
        val worlds = GameCatalog.mascots.map { skyFor(it.id) }
        assertEquals(worlds.size, worlds.distinct().size)
        assertEquals(BondWorld.values().toSet(), worlds.toSet())
        assertEquals(10, LANDSCAPE_LEVEL)
        assertEquals(BondWorld.VOID, skyFor(GameCatalog.REI_MASCOT_ID))
        assertEquals(BondWorld.ICE, skyFor(GameCatalog.FROST_QUEEN_MASCOT_ID))
    }
}
