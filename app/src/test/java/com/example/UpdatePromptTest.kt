package com.example

import com.example.cloud.*
import org.junit.Assert.*
import org.junit.Test

class UpdatePromptTest {
    private val prompt = UpdatePrompt(42, "Update available", "Try the new version.", 24)
    private val day = 86_400_000L

    @Test fun onlyNewerValidVersionsPrompt() {
        for (code in listOf(-1L, 0L, 40L, 41L, Long.MAX_VALUE)) {
            assertFalse(prompt.copy(targetCode = code).due(41, 0, 0, day))
        }
        assertTrue(prompt.due(41, 0, 0, day))
        assertTrue(prompt.due(41, 41, day, day + 100))
    }

    @Test fun remindersRespectCooldownAndClockChanges() {
        assertFalse(prompt.due(41, 42, day, day * 2 - 1))
        assertTrue(prompt.due(41, 42, day, day * 2))
        assertFalse(prompt.copy(reminderHours = 0).due(41, 42, day, day + 1))
        assertFalse(prompt.copy(reminderHours = 48).due(41, 42, day, day * 2))
        assertTrue(prompt.due(41, 42, day, day - 1))
    }

    @Test fun bothChannelsUseThePlayListingAndIndependentSwitches() {
        assertEquals("update_play_version_code", updateCodeKey(false))
        assertEquals("update_dev_version_code", updateCodeKey(true))
        assertEquals("https://play.google.com/store/apps/details?id=com.byrj.potato", PLAY_LISTING)
        assertNull(RemoteFeatureFlags().updatePrompt)
        val flags = RemoteFeatureFlags(updatePrompt = prompt)
        for (play in listOf(true,false)) {
            assertEquals(prompt,flags.forRelease(play,100,110).updatePrompt)
            assertNull(flags.forRelease(play,0,110).updatePrompt)
            assertNull(flags.forRelease(play,100,1_000_000).updatePrompt)
        }
    }
}
