package com.example.data.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeNoticeTest {
    @Test fun noticeRequiresAnEligibleBuildAndFreshFeed() {
        val notice = HomeNotice("sample", "Title", "Body", 500000L, 60, 72)
        assertFalse(notice.visible(59, 100L, 100L))
        assertTrue(notice.visible(60, 100L, 100L))
        assertTrue(notice.visible(72, 100L, 180099L))
        assertFalse(notice.visible(73, 100L, 100L))
        assertFalse(notice.visible(60, 100L, 99L))
        assertFalse(notice.visible(60, 100L, 180100L))
        assertFalse(notice.visible(60, 400000L, 500000L))
    }
}
