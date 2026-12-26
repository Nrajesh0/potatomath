package com.example.ui.components

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PolicyUpdatesTest {
    private fun feed(revision: Long, count: Int = 11): ByteArray {
        val rows = JSONArray()
        repeat(count) {
            rows.put(JSONObject().put("title", "Section $it").put("body",
                "Delete cloud account support@potatomath.net Rivals Google Play https://potatomath.net/delete-account https://potatomath.net/privacy-policy"))
        }
        return JSONObject().put("document", "potato-math-privacy-v1").put("revision", revision)
            .put("date", "December 25, 2026").put("sections", rows).toString().toByteArray()
    }

    @Test fun offlineAndDowngradeKeepLastGoodCopy() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertNull(PolicyUpdates.cached(context))
        assertNull(PolicyUpdates.refresh(context) { error("offline") })
        val next = 2026122503L
        assertEquals(next, PolicyUpdates.refresh(context) { feed(next) }?.revision)
        assertNull(PolicyUpdates.refresh(context) { feed(next - 1) })
        assertNull(PolicyUpdates.refresh(context) { feed(next + 1, 2) })
        assertNull(PolicyUpdates.refresh(context) { "<html>".toByteArray() })
        assertNull(PolicyUpdates.refresh(context) { error("offline") })
        assertEquals(next, PolicyUpdates.cached(context)?.revision)
    }

    @Test fun rejectsInvalidAndOversizeResponses() {
        assertNull(PolicyUpdates.parse(feed(2026122601L)))
        assertNull(PolicyUpdates.parse(feed(2026122401L)))
        assertNull(PolicyUpdates.parse(byteArrayOf(-1)))
        assertTrue(runCatching { PolicyUpdates.bounded(ByteArray(65537).inputStream()) }.isFailure)
        assertEquals(65536, PolicyUpdates.bounded(ByteArray(65536).inputStream()).size)
    }
}
