package com.example

import com.example.ui.components.TermsUpdates
import com.example.ui.components.PolicyUpdates
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TermsReaderTest {
    @Test fun termsAreSeparateFromPrivacyAndRejectMarkup() {
        val raw = """{"document":"potato-math-terms-v1","revision":2027010201,"date":"January 2, 2027","sections":${org.json.JSONArray(List(9) { org.json.JSONObject().put("title","Contact").put("body","support@potatomath.net") })}}"""
        assertNotNull(TermsUpdates.parse(raw.toByteArray()))
        assertNull(TermsUpdates.parse(raw.replace("support@potatomath.net", "support@potatomath.net:").toByteArray()))
        assertNull(PolicyUpdates.parse(raw.toByteArray()))
        assertNull(TermsUpdates.parse(raw.replace("Contact", "<script>").toByteArray()))
        assertNull(TermsUpdates.parse(raw.replace("2027010201", "2026122401").toByteArray()))
    }
}
