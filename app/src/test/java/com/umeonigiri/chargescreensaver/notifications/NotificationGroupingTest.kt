package com.umeonigiri.chargescreensaver.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationGroupingTest {

    private fun event(
        packageName: String = "jp.naver.line.android",
        title: String = "太郎",
        conversationTitle: String = "",
        text: String = "こんにちは",
        bigText: String = "",
        textLines: List<String> = emptyList(),
        category: String? = "msg",
        isOngoing: Boolean = false,
        showChronometer: Boolean = false,
        progressMax: Int = 0
    ) = IncomingNotification(
        packageName = packageName,
        key = "key",
        title = title,
        conversationTitle = conversationTitle,
        text = text,
        bigText = bigText,
        textLines = textLines,
        category = category,
        isOngoing = isOngoing,
        showChronometer = showChronometer,
        progressMax = progressMax
    )

    // ------------------------------------------------------------ まとめる単位

    @Test
    fun `message notification is grouped by app and sender`() {
        assertEquals(
            "jp.naver.line.android|太郎",
            NotificationGrouping.conversationKey(event(title = "太郎"))
        )
    }

    @Test
    fun `conversation title wins over the sender name`() {
        assertEquals(
            "jp.naver.line.android|大学の友達",
            NotificationGrouping.conversationKey(
                event(title = "太郎", conversationTitle = "大学の友達")
            )
        )
    }

    @Test
    fun `different senders are different groups`() {
        val taro = NotificationGrouping.conversationKey(event(title = "太郎"))
        val hanako = NotificationGrouping.conversationKey(event(title = "花子"))
        assertTrue(taro != hanako)
    }

    @Test
    fun `different apps are different groups`() {
        val line = NotificationGrouping.conversationKey(event(packageName = "jp.naver.line.android"))
        val slack = NotificationGrouping.conversationKey(event(packageName = "com.Slack"))
        assertTrue(line != slack)
    }

    @Test
    fun `sender name is normalized for grouping`() {
        assertEquals(
            NotificationGrouping.conversationKey(event(title = "Taro  Yamada")),
            NotificationGrouping.conversationKey(event(title = " taro yamada "))
        )
    }

    @Test
    fun `live notifications are never grouped`() {
        assertEquals("", NotificationGrouping.conversationKey(event(isOngoing = true)))
        assertEquals(
            "",
            NotificationGrouping.conversationKey(event(showChronometer = true))
        )
        assertEquals(
            "",
            NotificationGrouping.conversationKey(event(progressMax = 60))
        )
    }

    @Test
    fun `non message notification without a conversation is not grouped`() {
        assertEquals("", NotificationGrouping.conversationKey(event(category = "alarm")))
        assertEquals("", NotificationGrouping.conversationKey(event(category = null)))
        assertEquals("", NotificationGrouping.conversationKey(event(category = "status")))
    }

    @Test
    fun `email is grouped like a message`() {
        assertEquals(
            "com.google.android.gm|花子",
            NotificationGrouping.conversationKey(
                event(packageName = "com.google.android.gm", title = "花子", category = "email")
            )
        )
    }

    @Test
    fun `conversation title alone is enough to group`() {
        assertEquals(
            "com.Slack|#general",
            NotificationGrouping.conversationKey(
                event(packageName = "com.Slack", title = "誰か", conversationTitle = "#general", category = null)
            )
        )
    }

    @Test
    fun `blank title and conversation stay ungrouped`() {
        assertEquals(
            "",
            NotificationGrouping.conversationKey(event(title = "", conversationTitle = ""))
        )
    }

    // ------------------------------------------------------------ 見出し

    @Test
    fun `sender label uses the conversation title when grouped`() {
        assertEquals(
            "大学の友達",
            NotificationGrouping.senderLabel(
                event(title = "太郎", conversationTitle = "大学の友達"),
                fallbackSender = "太郎"
            )
        )
    }

    @Test
    fun `sender label falls back for ungrouped notifications`() {
        assertEquals(
            "太郎",
            NotificationGrouping.senderLabel(event(category = "alarm"), fallbackSender = "太郎")
        )
        assertEquals(
            "太郎",
            NotificationGrouping.senderLabel(event(title = "太郎"), fallbackSender = "太郎")
        )
    }

    // ------------------------------------------------------------ メッセージの並び

    @Test
    fun `text lines become separate messages`() {
        val messages = NotificationGrouping.messagesOf(
            event = event(text = "", textLines = listOf("おはよう", "いま駅", "10分遅れる")),
            body = "10分遅れる",
            senderLabel = "太郎",
            author = "太郎",
            showBody = true
        )
        assertEquals(listOf("おはよう", "いま駅", "10分遅れる"), messages.map { it.text })
    }

    @Test
    fun `a big text keeps one message even with text lines`() {
        val messages = NotificationGrouping.messagesOf(
            event = event(text = "おはよう", bigText = "おはよう いま駅", textLines = listOf("おはよう", "いま駅")),
            body = "おはよう いま駅",
            senderLabel = "太郎",
            author = "太郎",
            showBody = true
        )
        assertEquals(1, messages.size)
        assertEquals("おはよう いま駅", messages.first().text)
    }

    @Test
    fun `hidden body keeps a single masked message`() {
        val messages = NotificationGrouping.messagesOf(
            event = event(text = "こんにちは"),
            body = MessageNotificationFormatter.HIDDEN_BODY_TEXT,
            senderLabel = "太郎",
            author = "太郎",
            showBody = false
        )
        assertEquals(1, messages.size)
        assertEquals(MessageNotificationFormatter.HIDDEN_BODY_TEXT, messages.first().text)
    }

    @Test
    fun `empty live body makes no message`() {
        val messages = NotificationGrouping.messagesOf(
            event = event(text = "", category = "progress"),
            body = "",
            senderLabel = "勉強記録中",
            author = "勉強記録中",
            showBody = true
        )
        assertTrue(messages.isEmpty())
    }

    // ------------------------------------------------------------ 結合

    @Test
    fun `merge appends a new message`() {
        val merged = NotificationGrouping.merge(
            existing = listOf(CardMessage(key = "a", author = "太郎", text = "おはよう")),
            incoming = listOf(CardMessage(key = "b", author = "太郎", text = "いま駅"))
        )
        assertEquals(listOf("おはよう", "いま駅"), merged.map { it.text })
    }

    @Test
    fun `merge does not duplicate the same notification update`() {
        val merged = NotificationGrouping.merge(
            existing = listOf(CardMessage(key = "a", author = "太郎", text = "おはよう")),
            incoming = listOf(CardMessage(key = "a", author = "太郎", text = "おはよう"))
        )
        assertEquals(1, merged.size)
    }

    @Test
    fun `merge keeps the same text when the notification key differs`() {
        val merged = NotificationGrouping.merge(
            existing = listOf(CardMessage(key = "a", author = "太郎", text = "うん")),
            incoming = listOf(CardMessage(key = "b", author = "太郎", text = "うん"))
        )
        assertEquals(2, merged.size)
    }

    @Test
    fun `merge keeps only the newest messages up to the cap`() {
        var messages = emptyList<CardMessage>()
        for (index in 1..6) {
            messages = NotificationGrouping.merge(
                existing = messages,
                incoming = listOf(CardMessage(key = "k$index", author = "太郎", text = "メッセージ$index"))
            )
        }
        assertEquals(NotificationGrouping.MAX_MESSAGES, messages.size)
        assertEquals("メッセージ6", messages.last().text)
        assertFalse(messages.any { it.text == "メッセージ1" })
    }

    @Test
    fun `merge of an empty incoming list keeps the existing messages`() {
        val existing = listOf(CardMessage(key = "a", text = "おはよう"))
        assertEquals(existing, NotificationGrouping.merge(existing, emptyList()))
    }
}
