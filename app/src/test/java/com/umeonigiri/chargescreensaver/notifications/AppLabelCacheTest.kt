package com.umeonigiri.chargescreensaver.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppLabelCacheTest {

    @Test
    fun `put and get return the cached label`() {
        AppLabelCache.clear()
        assertNull(AppLabelCache.get("jp.naver.line.android"))
        AppLabelCache.put("jp.naver.line.android", "LINE")
        assertEquals("LINE", AppLabelCache.get("jp.naver.line.android"))
    }

    @Test
    fun `overwriting a package keeps the newest label`() {
        AppLabelCache.clear()
        AppLabelCache.put("com.example.app", "旧名")
        AppLabelCache.put("com.example.app", "新名")
        assertEquals("新名", AppLabelCache.get("com.example.app"))
    }

    @Test
    fun `cache is bounded`() {
        AppLabelCache.clear()
        repeat(200) { index -> AppLabelCache.put("com.example.app$index", "app$index") }
        // 上限を超えた分は古いものから捨てられ、直近のものは残る
        assertEquals("app199", AppLabelCache.get("com.example.app199"))
        assertTrue(AppLabelCache.get("com.example.app0") == null)
        AppLabelCache.clear()
    }
}
