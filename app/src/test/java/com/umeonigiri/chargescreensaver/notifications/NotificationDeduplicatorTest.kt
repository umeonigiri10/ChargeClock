package com.umeonigiri.chargescreensaver.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationDeduplicatorTest {

    @Test
    fun `first notification is accepted`() {
        val deduplicator = NotificationDeduplicator(windowMs = 4_000L)
        assertTrue(deduplicator.shouldAccept("line|太郎|こんにちは", 1_000L))
    }

    @Test
    fun `same notification within window is dropped`() {
        val deduplicator = NotificationDeduplicator(windowMs = 4_000L)
        assertTrue(deduplicator.shouldAccept("line|太郎|こんにちは", 1_000L))
        assertTrue(!deduplicator.shouldAccept("line|太郎|こんにちは", 1_500L))
        assertTrue(!deduplicator.shouldAccept("line|太郎|こんにちは", 4_999L))
    }

    @Test
    fun `same notification after window is accepted again`() {
        val deduplicator = NotificationDeduplicator(windowMs = 4_000L)
        assertTrue(deduplicator.shouldAccept("line|太郎|こんにちは", 1_000L))
        assertTrue(deduplicator.shouldAccept("line|太郎|こんにちは", 5_000L))
    }

    @Test
    fun `different content is accepted immediately`() {
        val deduplicator = NotificationDeduplicator(windowMs = 4_000L)
        assertTrue(deduplicator.shouldAccept("line|太郎|こんにちは", 1_000L))
        assertTrue(deduplicator.shouldAccept("line|太郎|またね", 1_200L))
        assertTrue(deduplicator.shouldAccept("line|花子|こんにちは", 1_300L))
        assertTrue(deduplicator.shouldAccept("instagram|太郎|こんにちは", 1_400L))
    }

    @Test
    fun `fingerprint uses package key sender and body`() {
        val event = IncomingNotification(packageName = "jp.naver.line.android", key = "k1")
        assertEquals(
            "jp.naver.line.android|k1|太郎|こんにちは",
            NotificationDeduplicator.fingerprint(event, "太郎", "こんにちは")
        )
    }

    @Test
    fun `a different notification with the same text is not dropped`() {
        val deduplicator = NotificationDeduplicator(windowMs = 4_000L)
        val first = NotificationDeduplicator.fingerprint(
            IncomingNotification(packageName = "jp.naver.line.android", key = "k1"),
            "太郎",
            "うん"
        )
        val second = NotificationDeduplicator.fingerprint(
            IncomingNotification(packageName = "jp.naver.line.android", key = "k2"),
            "太郎",
            "うん"
        )
        assertTrue(deduplicator.shouldAccept(first, 1_000L))
        assertTrue(deduplicator.shouldAccept(second, 1_200L))
    }

    @Test
    fun `old entries are pruned so memory stays bounded`() {
        val deduplicator = NotificationDeduplicator(windowMs = 1_000L, maxEntries = 4)
        for (index in 1..10) {
            assertTrue(deduplicator.shouldAccept("fingerprint-$index", index * 2_000L))
        }
        // 直近の通知は覚えていて、すぐには再表示しない
        assertTrue(!deduplicator.shouldAccept("fingerprint-10", 20_500L))
    }

    @Test
    fun `clear forgets history`() {
        val deduplicator = NotificationDeduplicator(windowMs = 4_000L)
        assertTrue(deduplicator.shouldAccept("line|太郎|こんにちは", 1_000L))
        deduplicator.clear()
        assertTrue(deduplicator.shouldAccept("line|太郎|こんにちは", 1_100L))
    }
}
