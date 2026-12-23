package com.umeonigiri.chargescreensaver.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageNotificationFilterTest {

    private val linePackage = "jp.naver.line.android"
    private val now = 1_800_000_000_000L

    private fun preferences(
        enabled: Boolean = true,
        packages: Set<String> = setOf(linePackage),
        showBody: Boolean = true
    ) = NotificationPreferences(
        enabled = enabled,
        selectedPackages = packages,
        showBody = showBody
    )

    private fun incoming(
        packageName: String = linePackage,
        title: String = "太郎",
        text: String = "こんにちは",
        flags: Int = 0,
        category: String? = null,
        isOngoing: Boolean = false,
        postedAtMs: Long = now
    ) = IncomingNotification(
        packageName = packageName,
        title = title,
        text = text,
        flags = flags,
        category = category,
        isOngoing = isOngoing,
        postedAtMs = postedAtMs
    )

    @Test
    fun `selected package is displayable`() {
        assertNull(MessageNotificationFilter.rejectReason(incoming(), preferences(), now))
        assertTrue(MessageNotificationFilter.shouldDisplay(incoming(), preferences(), now))
    }

    @Test
    fun `default empty selection shows nothing`() {
        val defaultPreferences = NotificationPreferences()
        assertEquals(
            NotificationRejectReason.APP_NOT_SELECTED,
            MessageNotificationFilter.rejectReason(
                incoming(packageName = "com.instagram.android"),
                defaultPreferences,
                now
            )
        )
    }

    @Test
    fun `not selected package is rejected`() {
        assertEquals(
            NotificationRejectReason.APP_NOT_SELECTED,
            MessageNotificationFilter.rejectReason(
                incoming(packageName = "com.example.other"),
                preferences(),
                now
            )
        )
    }

    @Test
    fun `blank package is rejected`() {
        assertEquals(
            NotificationRejectReason.APP_NOT_SELECTED,
            MessageNotificationFilter.rejectReason(
                incoming(packageName = ""),
                preferences(packages = setOf("")),
                now
            )
        )
    }

    @Test
    fun `master switch off rejects everything`() {
        assertEquals(
            NotificationRejectReason.NOTIFICATIONS_DISABLED,
            MessageNotificationFilter.rejectReason(incoming(), preferences(enabled = false), now)
        )
    }

    @Test
    fun `group summary is rejected`() {
        assertEquals(
            NotificationRejectReason.GROUP_SUMMARY,
            MessageNotificationFilter.rejectReason(
                incoming(flags = NotificationFlags.GROUP_SUMMARY),
                preferences(),
                now
            )
        )
        assertEquals(
            NotificationRejectReason.GROUP_SUMMARY,
            MessageNotificationFilter.rejectReason(
                incoming(flags = NotificationFlags.AUTO_GROUP_SUMMARY),
                preferences(),
                now
            )
        )
    }

    @Test
    fun `unselected ongoing notification is rejected`() {
        assertEquals(
            NotificationRejectReason.APP_NOT_SELECTED,
            MessageNotificationFilter.rejectReason(
                incoming(flags = NotificationFlags.ONGOING_EVENT),
                preferences(packages = setOf("com.example.other")),
                now
            )
        )
    }

    @Test
    fun `system resident notification is rejected`() {
        assertEquals(
            NotificationRejectReason.NOISE_CATEGORY,
            MessageNotificationFilter.rejectReason(
                incoming(
                    packageName = "com.android.systemui",
                    flags = NotificationFlags.ONGOING_EVENT,
                    isOngoing = true
                ),
                preferences(packages = setOf(linePackage, "com.android.systemui")),
                now
            )
        )
    }

    @Test
    fun `live notification from a selected app is displayed`() {
        // v1.0.16: 選んだアプリの計測中・進行中通知は、常駐（ongoing）でも表示する
        val preferences = preferences()
        listOf(
            incoming(flags = NotificationFlags.ONGOING_EVENT),
            incoming(flags = NotificationFlags.FOREGROUND_SERVICE),
            incoming(isOngoing = true),
            incoming(isOngoing = true, category = "progress"),
            incoming(isOngoing = true, text = "")
        ).forEach { event ->
            assertNull(
                "live=${event.isLive} flags=${event.flags}",
                MessageNotificationFilter.rejectReason(event, preferences, now)
            )
        }
    }

    @Test
    fun `live notification survives the stale window`() {
        // 何十分前から動いているタイマーでも「今の状態」なので出す
        val old = incoming(isOngoing = true, postedAtMs = now - 60 * 60_000L)
        assertNull(MessageNotificationFilter.rejectReason(old, preferences(), now))
        // 通常のメッセージは今までどおり古いものを出さない
        assertEquals(
            NotificationRejectReason.STALE,
            MessageNotificationFilter.rejectReason(
                incoming(postedAtMs = now - 60 * 60_000L),
                preferences(),
                now
            )
        )
    }

    @Test
    fun `studyplus timer is displayed without being selected`() {
        val timer = incoming(
            packageName = MessageNotificationFilter.STUDYPLUS_PACKAGE,
            title = "勉強記録中",
            text = "数学",
            isOngoing = true,
            postedAtMs = now - 30 * 60_000L
        )
        assertTrue(
            MessageNotificationFilter.shouldDisplay(timer, preferences(packages = emptySet()), now)
        )
        // 計測中でない Studyplus の通知は、選んでいなければ出さない
        val ordinary = incoming(
            packageName = MessageNotificationFilter.STUDYPLUS_PACKAGE,
            title = "学習レポート",
            text = "今週の記録",
            postedAtMs = now
        )
        assertEquals(
            NotificationRejectReason.APP_NOT_SELECTED,
            MessageNotificationFilter.rejectReason(
                ordinary,
                preferences(packages = emptySet()),
                now
            )
        )
    }

    @Test
    fun `chronometer only live notification counts as content`() {
        val event = IncomingNotification(
            packageName = linePackage,
            isOngoing = true,
            showChronometer = true,
            postedAtMs = now
        )
        assertNull(MessageNotificationFilter.rejectReason(event, preferences(), now))
    }

    @Test
    fun `ongoing service notification without content is dropped`() {
        val event = IncomingNotification(
            packageName = linePackage,
            isOngoing = true,
            category = "service"
        )
        assertEquals(
            NotificationRejectReason.NOISE_CATEGORY,
            MessageNotificationFilter.rejectReason(event, preferences(), now)
        )
    }

    @Test
    fun `noise categories are rejected`() {
        listOf("call", "progress", "service", "transport", "navigation", "alarm").forEach { category ->
            assertEquals(
                category,
                NotificationRejectReason.NOISE_CATEGORY,
                MessageNotificationFilter.rejectReason(
                    incoming(category = category),
                    preferences(),
                    now
                )
            )
        }
    }

    @Test
    fun `normal message category is accepted`() {
        assertNull(
            MessageNotificationFilter.rejectReason(
                incoming(category = "msg"),
                preferences(),
                now
            )
        )
        assertNull(
            MessageNotificationFilter.rejectReason(
                incoming(category = null),
                preferences(),
                now
            )
        )
    }

    @Test
    fun `notification without any content is rejected`() {
        val event = IncomingNotification(
            packageName = linePackage,
            postedAtMs = now
        )
        assertEquals(
            NotificationRejectReason.EMPTY_CONTENT,
            MessageNotificationFilter.rejectReason(event, preferences(), now)
        )
    }

    @Test
    fun `text lines count as content`() {
        val event = IncomingNotification(
            packageName = linePackage,
            textLines = listOf("1件の新着メッセージ"),
            postedAtMs = now
        )
        assertNull(MessageNotificationFilter.rejectReason(event, preferences(), now))
    }

    @Test
    fun `stale notification is rejected but fresh one is accepted`() {
        val old = incoming(postedAtMs = now - MessageNotificationFilter.MAX_AGE_MS - 1)
        assertEquals(
            NotificationRejectReason.STALE,
            MessageNotificationFilter.rejectReason(old, preferences(), now)
        )

        val fresh = incoming(postedAtMs = now - 5_000L)
        assertNull(MessageNotificationFilter.rejectReason(fresh, preferences(), now))

        val unknownTime = incoming(postedAtMs = 0L)
        assertNull(MessageNotificationFilter.rejectReason(unknownTime, preferences(), now))
    }

    @Test
    fun `multiple selected packages are all accepted`() {
        val preferences = preferences(
            packages = setOf(linePackage, "com.instagram.android", "com.google.android.gm")
        )
        listOf(linePackage, "com.instagram.android", "com.google.android.gm").forEach { packageName ->
            assertTrue(
                packageName,
                MessageNotificationFilter.shouldDisplay(
                    incoming(packageName = packageName),
                    preferences,
                    now
                )
            )
        }
    }

    @Test
    fun `show body setting does not affect filtering`() {
        assertNull(
            MessageNotificationFilter.rejectReason(
                incoming(),
                preferences(showBody = false),
                now
            )
        )
        assertFalse(
            MessageNotificationFilter.shouldDisplay(
                incoming(flags = NotificationFlags.GROUP_SUMMARY),
                preferences(showBody = false),
                now
            )
        )
    }
}
