package com.umeonigiri.chargescreensaver.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.0.14: アイコン付きの通知カードの受け渡し。
 * ImageBitmap そのものは Android 型なのでユニットテストでは作れないため、
 * 「アイコン無しでも従来どおり動くこと」と「相手アイコンかどうかのフラグがカードまで届くこと」を確かめる。
 */
class NotificationCardIconTest {

    @Test
    fun `formatted content has no icon by default`() {
        val content = MessageNotificationFormatter.format(
            event = IncomingNotification(
                packageName = "com.instagram.android",
                title = "ゆずき",
                text = "やっほー"
            ),
            appName = "Instagram",
            showBody = true
        )
        assertNull(content.icon)
        assertFalse(content.isSenderIcon)
        assertNull(content.appIcon)
        assertEquals("ゆずき", content.sender)
    }

    @Test
    fun `sender icon flag is carried into the card`() {
        val content = NotificationCardContent(
            packageName = "com.instagram.android",
            appName = "Instagram",
            sender = "ゆずき",
            body = "やっほー",
            showBody = true,
            isSenderIcon = true
        )
        val card = MessageNotificationCenter.post(content, 1_000L)
        assertEquals("Instagram", card.appName)
        assertTrue(card.isSenderIcon)
        assertNull(card.icon)
        MessageNotificationCenter.dismiss()
    }

    @Test
    fun `a card without an icon keeps the plain fields`() {
        val card = NotificationCardQueue().post(
            packageName = "jp.naver.line.android",
            appName = "LINE",
            sender = "太郎",
            body = "こんにちは",
            showBody = false,
            nowMs = 1_000L
        )
        assertNull(card.icon)
        assertFalse(card.isSenderIcon)
        assertNull(card.appIcon)
        assertEquals("LINE", card.appName)
    }
}
