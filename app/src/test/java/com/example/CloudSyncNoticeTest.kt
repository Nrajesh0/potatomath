package com.example

import com.example.viewmodel.quietInitialSync
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudSyncNoticeTest {
    @Test fun startupUsesInlineStatusAndManualSyncStillReportsResults() {
        assertTrue(quietInitialSync())
        assertFalse(quietInitialSync(announceSuccess = true))
    }
}
