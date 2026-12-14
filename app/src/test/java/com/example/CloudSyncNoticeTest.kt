package com.example

import com.example.viewmodel.quietInitialSync
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudSyncNoticeTest {
    @Test fun startupSuccessIsQuietButManualSyncAndFailuresRemainVisible() {
        assertTrue(quietInitialSync(success = true))
        assertFalse(quietInitialSync(success = true, announceSuccess = true))
        assertFalse(quietInitialSync(success = false))
        assertFalse(quietInitialSync(success = false, announceSuccess = true))
    }
}
