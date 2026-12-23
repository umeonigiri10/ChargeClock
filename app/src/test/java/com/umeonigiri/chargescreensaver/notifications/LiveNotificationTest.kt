package com.umeonigiri.chargescreensaver.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ライブ通知（計測中・進行中）まわりの検証。v1.0.16
 * - 通知のクロノメーター（base の時間基準・表示文字列）
 * - フィルタのライブ判定と、ライブを許可するアプリ
 * - カードの「同じ通知キーは中身だけ更新」「通知が消えたら閉じる」
 * - 整形（時間だけのライブ通知）
 */
class LiveNotificationTest {

    private val now = 1_800_000_000_000L
    private val nowElapsed = 5_000_000L

    private fun preferences(packages: Set<String> = setOf("jp.naver.line.android")) =
        NotificationPreferences(enabled = true, selectedPackages = packages, showBody = true)

    // ------------------------------------------------------------ Chronometer

    @Test
    fun `elapsed realtime base is used as is`() {
        val base = 4_000_000L
        assertEquals(base, Chronometer.toElapsedBase(base, now, nowElapsed))
    }

    @Test
    fun `wall clock base is converted to elapsed time`() {
        // 25分前に投稿された壁時計 base
        val base = now - 25 * 60_000L
        assertEquals(nowElapsed - 25 * 60_000L, Chronometer.toElapsedBase(base, now, nowElapsed))
    }

    @Test
    fun `invalid base becomes null`() {
        assertNull(Chronometer.toElapsedBase(0L, now, nowElapsed))
        assertNull(Chronometer.toElapsedBase(-1L, now, nowElapsed))
    }

    @Test
    fun `future base never shows negative time`() {
        // 端末の時計が少しずれていても、未来の base は「0秒」から始める
        val base = now + 60_000L
        val elapsedBase = Chronometer.toElapsedBase(base, now, nowElapsed)!!
        assertTrue(elapsedBase >= nowElapsed)
        assertEquals(0L, Chronometer.elapsedMs(elapsedBase, nowElapsed, countDown = false))
    }

    @Test
    fun `elapsed seconds count up and down`() {
        val base = 1_000_000L
        assertEquals(30_000L, Chronometer.elapsedMs(base, base + 30_000L, countDown = false))
        assertEquals(30_000L, Chronometer.elapsedMs(base + 30_000L, base, countDown = true))
        // 通り過ぎたら 0
        assertEquals(0L, Chronometer.elapsedMs(base, base - 5_000L, countDown = false))
        assertEquals(0L, Chronometer.elapsedMs(base, base + 5_000L, countDown = true))
    }

    @Test
    fun `timer text is mm ss under an hour and h mm ss above`() {
        assertEquals("00:00", Chronometer.format(0L))
        assertEquals("00:09", Chronometer.format(9_000L))
        assertEquals("25:30", Chronometer.format(25 * 60_000L + 30_000L))
        assertEquals("59:59", Chronometer.format(59 * 60_000L + 59_000L))
        assertEquals("1:00:00", Chronometer.format(60 * 60_000L))
        assertEquals("1:05:12", Chronometer.format(65 * 60_000L + 12_000L))
        assertEquals("00:00", Chronometer.format(-10_000L))
    }

    // ------------------------------------------------------------ フィルタ

    @Test
    fun `live flags are detected from ongoing chronometer and progress`() {
        assertTrue(IncomingNotification("a", isOngoing = true).isLive)
        assertTrue(IncomingNotification("a", showChronometer = true).isLive)
        assertTrue(IncomingNotification("a", chronometerBaseElapsedMs = 10L).isLive)
        assertTrue(IncomingNotification("a", progressMax = 100).isLive)
        org.junit.Assert.assertFalse(IncomingNotification("a").isLive)
    }

    @Test
    fun `selected app live notifications pass every noise check`() {
        val prefs = preferences(setOf(MessageNotificationFilter.STUDYPLUS_PACKAGE))
        listOf(
            "progress", "transport", "navigation", "alarm", "service", "call"
        ).forEach { category ->
            val event = IncomingNotification(
                packageName = MessageNotificationFilter.STUDYPLUS_PACKAGE,
                title = "勉強記録中",
                text = "数学 00:25:30",
                category = category,
                isOngoing = true,
                postedAtMs = now
            )
            assertNull(
                category,
                MessageNotificationFilter.rejectReason(event, prefs, now)
            )
        }
    }

    @Test
    fun `studyplus timer is allowed without selection but nothing else is`() {
        val empty = preferences(emptySet())
        assertTrue(MessageNotificationFilter.isAlwaysAllowedLive("jp.studyplus.android.app"))
        assertTrue(
            MessageNotificationFilter.shouldDisplay(
                IncomingNotification(
                    packageName = "jp.studyplus.android.app",
                    title = "勉強記録中",
                    showChronometer = true
                ),
                empty,
                now
            )
        )
        assertEquals(
            NotificationRejectReason.APP_NOT_SELECTED,
            MessageNotificationFilter.rejectReason(
                IncomingNotification(
                    packageName = "com.example.timer",
                    title = "タイマー",
                    showChronometer = true
                ),
                empty,
                now
            )
        )
    }

    @Test
    fun `plain ongoing service notification is still dropped`() {
        // 「バックグラウンドで実行中」のような常駐通知は、タイマーでも進捗でもないので出さない
        val event = IncomingNotification(
            packageName = "jp.naver.line.android",
            title = "通知サービス実行中",
            text = "通知を表示しています",
            category = "service",
            isOngoing = true
        )
        assertEquals(
            NotificationRejectReason.NOISE_CATEGORY,
            MessageNotificationFilter.rejectReason(
                event,
                preferences(setOf("jp.naver.line.android")),
                now
            )
        )
    }

    @Test
    fun `studyplus timer written only in the text is still a live notification`() {
        // クロノメーターを使わず、本文を毎秒書き換えるタイマー（「00:25:30」）もライブ扱い
        val timer = IncomingNotification(
            packageName = MessageNotificationFilter.STUDYPLUS_PACKAGE,
            title = "勉強記録中",
            text = "00:25:30",
            postedAtMs = now - 20 * 60_000L
        )
        assertTrue(timer.looksLikeTimer)
        assertTrue(timer.isLive)
        assertTrue(
            MessageNotificationFilter.shouldDisplay(timer, preferences(packages = emptySet()), now)
        )
    }

    @Test
    fun `text without a time is not treated as a timer`() {
        val event = IncomingNotification(
            packageName = MessageNotificationFilter.STUDYPLUS_PACKAGE,
            title = "今週の学習レポート",
            text = "先週より2時間長く勉強しました"
        )
        assertEquals(false, event.looksLikeTimer)
        assertEquals(false, event.isLive)
    }

    @Test
    fun `master switch still stops live notifications`() {
        val event = IncomingNotification(
            packageName = "jp.studyplus.android.app",
            title = "勉強記録中",
            isOngoing = true
        )
        assertEquals(
            NotificationRejectReason.NOTIFICATIONS_DISABLED,
            MessageNotificationFilter.rejectReason(
                event,
                NotificationPreferences(enabled = false),
                now
            )
        )
    }

    // ------------------------------------------------------------ 整形

    @Test
    fun `live notification carries the timer and progress into the card`() {
        val event = IncomingNotification(
            packageName = "jp.studyplus.android.app",
            key = "0|jp.studyplus.android.app|1|null|10001",
            title = "勉強記録中",
            text = "数学",
            isOngoing = true,
            showChronometer = true,
            chronometerBaseElapsedMs = 4_900_000L,
            progress = 30,
            progressMax = 60,
            postedAtMs = now
        )
        val content = MessageNotificationFormatter.format(event, "Studyplus", showBody = true)
        assertEquals("0|jp.studyplus.android.app|1|null|10001", content.key)
        assertTrue(content.isLive)
        assertEquals("勉強記録中", content.sender)
        assertEquals("数学", content.body)
        assertEquals(4_900_000L, content.chronometerBaseElapsedMs)
        assertEquals(30, content.progress ?: -1)
        assertEquals(60, content.progressMax)
    }

    @Test
    fun `live notification without body text does not say new message`() {
        val event = IncomingNotification(
            packageName = "jp.studyplus.android.app",
            title = "勉強記録中",
            isOngoing = true,
            showChronometer = true
        )
        val content = MessageNotificationFormatter.format(event, "Studyplus", showBody = true)
        assertEquals("", content.body)
    }

    @Test
    fun `hiding the body also keeps the live body empty`() {
        val event = IncomingNotification(
            packageName = "jp.studyplus.android.app",
            title = "勉強記録中",
            text = "数学",
            isOngoing = true
        )
        val content = MessageNotificationFormatter.format(event, "Studyplus", showBody = false)
        assertEquals(MessageNotificationFormatter.HIDDEN_BODY_TEXT, content.body)
    }

    // ------------------------------------------------------------ カードの更新

    @Test
    fun `same notification key updates the card in place`() {
        val queue = NotificationCardQueue()
        val first = queue.post(
            packageName = "jp.studyplus.android.app",
            appName = "Studyplus",
            sender = "勉強記録中",
            body = "数学",
            showBody = true,
            nowMs = now,
            key = "key-1",
            isLive = true
        )
        val second = queue.post(
            packageName = "jp.studyplus.android.app",
            appName = "Studyplus",
            sender = "勉強記録中",
            body = "英語",
            showBody = true,
            nowMs = now + 1_000L,
            key = "key-1",
            isLive = true
        )
        assertEquals(first.id, second.id)
        assertEquals("英語", queue.current.value?.body)
        assertEquals(1L, queue.current.value?.id)
    }

    @Test
    fun `different notification key becomes a new card`() {
        val queue = NotificationCardQueue()
        val first = queue.post(
            packageName = "a", appName = "A", sender = "s", body = "b",
            showBody = true, nowMs = now, key = "key-1"
        )
        val second = queue.post(
            packageName = "a", appName = "A", sender = "s", body = "b",
            showBody = true, nowMs = now, key = "key-2"
        )
        assertEquals(first.id + 1, second.id)
    }

    @Test
    fun `removing the matching notification closes the card`() {
        val queue = NotificationCardQueue()
        queue.post(
            packageName = "jp.studyplus.android.app",
            appName = "Studyplus",
            sender = "勉強記録中",
            body = "数学",
            showBody = true,
            nowMs = now,
            key = "key-1",
            isLive = true
        )
        assertEquals(false, queue.dismissByKey("key-2"))
        assertTrue(queue.dismissByKey("key-1"))
        assertNull(queue.current.value)
    }

    @Test
    fun `opening the screen keeps a live card but drops an old message`() {
        val liveQueue = NotificationCardQueue()
        liveQueue.post(
            packageName = "jp.studyplus.android.app", appName = "Studyplus",
            sender = "勉強記録中", body = "数学", showBody = true,
            nowMs = now, key = "key-1", isLive = true
        )
        liveQueue.clearStale(now + 30 * 60_000L)
        assertTrue(liveQueue.current.value != null)

        val messageQueue = NotificationCardQueue()
        messageQueue.post(
            packageName = "jp.naver.line.android", appName = "LINE",
            sender = "太郎", body = "こんにちは", showBody = true,
            nowMs = now
        )
        messageQueue.clearStale(now + 30 * 60_000L)
        assertNull(messageQueue.current.value)
    }
}
