package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CrashPreferenceTest {
    @Test fun defaultOffOptInAndRevocationControlPendingReports() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val decisions = mutableListOf<String>()
        fun launch() = handlePendingReports(
            CrashPreference.enabled(app),
            { decisions.add("send") },
            { decisions.add("discard") }
        )
        assertFalse(CrashPreference.enabled(app))
        launch()
        CrashPreference.set(app, true)
        launch()
        CrashPreference.set(app, false)
        launch()
        assertEquals(listOf("discard", "send", "discard"), decisions)
    }
}
