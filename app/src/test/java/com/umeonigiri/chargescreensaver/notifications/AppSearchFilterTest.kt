package com.umeonigiri.chargescreensaver.notifications

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSearchFilterTest {

    @Test
    fun `empty query matches everything`() {
        assertTrue(AppSearchFilter.matches("LINE", "jp.naver.line.android", ""))
        assertTrue(AppSearchFilter.matches("LINE", "jp.naver.line.android", "   "))
    }

    @Test
    fun `matches by label ignoring case and spaces`() {
        assertTrue(AppSearchFilter.matches("Instagram", "com.instagram.android", "insta"))
        assertTrue(AppSearchFilter.matches("Gmail", "com.google.android.gm", "  GMAIL "))
    }

    @Test
    fun `matches by package name`() {
        assertTrue(AppSearchFilter.matches("メール", "com.google.android.gm", "google"))
    }

    @Test
    fun `does not match unrelated query`() {
        assertFalse(AppSearchFilter.matches("LINE", "jp.naver.line.android", "instagram"))
    }
}
