package com.umeonigiri.chargescreensaver.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageNotificationFormatterTest {

    private val packageName = "jp.naver.line.android"

    private fun incoming(
        title: String = "太郎",
        conversationTitle: String = "",
        text: String = "こんにちは！",
        bigText: String = "",
        textLines: List<String> = emptyList()
    ) = IncomingNotification(
        packageName = packageName,
        title = title,
        conversationTitle = conversationTitle,
        text = text,
        bigText = bigText,
        textLines = textLines,
        category = "msg"
    )

    @Test
    fun `sender comes from title`() {
        assertEquals("太郎", MessageNotificationFormatter.senderOf(incoming(title = "太郎")))
    }

    @Test
    fun `sender falls back to conversation title`() {
        assertEquals(
            "大学の友達",
            MessageNotificationFormatter.senderOf(
                incoming(title = "", conversationTitle = "大学の友達")
            )
        )
    }

    @Test
    fun `sender falls back to placeholder when nothing exists`() {
        assertEquals(
            MessageNotificationFormatter.UNKNOWN_SENDER_TEXT,
            MessageNotificationFormatter.senderOf(incoming(title = "", conversationTitle = ""))
        )
    }

    @Test
    fun `body prefers big text and joins newlines`() {
        assertEquals(
            "1行目 2行目 3行目",
            MessageNotificationFormatter.bodyOf(
                incoming(text = "1行目", bigText = "1行目\n2行目\r\n3行目")
            )
        )
    }

    @Test
    fun `body uses text lines when only lines exist`() {
        assertEquals(
            "新着 2件",
            MessageNotificationFormatter.bodyOf(
                incoming(
                    text = "",
                    textLines = listOf("新着", "2件", " ")
                )
            )
        )
    }

    @Test
    fun `body is truncated with ellipsis`() {
        val longText = "あ".repeat(MessageNotificationFormatter.MAX_BODY_CHARS + 20)
        val formatted = MessageNotificationFormatter.bodyOf(incoming(text = longText))
        assertEquals(MessageNotificationFormatter.MAX_BODY_CHARS, formatted.length)
        assertTrue(formatted.endsWith("…"))
    }

    @Test
    fun `sender is truncated`() {
        val longName = "け".repeat(MessageNotificationFormatter.MAX_SENDER_CHARS + 5)
        val formatted = MessageNotificationFormatter.senderOf(incoming(title = longName))
        assertEquals(MessageNotificationFormatter.MAX_SENDER_CHARS, formatted.length)
        assertTrue(formatted.endsWith("…"))
    }

    @Test
    fun `format keeps body when show body is on`() {
        val content = MessageNotificationFormatter.format(
            event = incoming(title = "花子", text = "今日の18時に駅でいい？"),
            appName = "LINE",
            showBody = true
        )
        assertEquals("LINE", content.appName)
        assertEquals("花子", content.sender)
        assertEquals("今日の18時に駅でいい？", content.body)
        assertTrue(content.showBody)
    }

    @Test
    fun `format hides body when show body is off`() {
        val content = MessageNotificationFormatter.format(
            event = incoming(title = "花子", text = "今日の18時に駅でいい？"),
            appName = "LINE",
            showBody = false
        )
        assertEquals("花子", content.sender)
        assertEquals(MessageNotificationFormatter.HIDDEN_BODY_TEXT, content.body)
        assertFalse(content.showBody)
    }

    @Test
    fun `empty body becomes placeholder even when show body is on`() {
        val content = MessageNotificationFormatter.format(
            event = incoming(title = "花子", text = "", bigText = ""),
            appName = "LINE",
            showBody = true
        )
        assertEquals(MessageNotificationFormatter.HIDDEN_BODY_TEXT, content.body)
    }

    @Test
    fun `app name falls back to package name`() {
        val content = MessageNotificationFormatter.format(
            event = incoming(),
            appName = "  ",
            showBody = true
        )
        assertEquals(packageName, content.appName)
    }

    @Test
    fun `normalize collapses whitespace`() {
        assertEquals(
            "a b c",
            MessageNotificationFormatter.normalize("  a\n\tb\u200b  c  ")
        )
    }

    @Test
    fun `format uses the real app name it is given`() {
        val content = MessageNotificationFormatter.format(
            event = IncomingNotification(
                packageName = "com.google.android.gm",
                title = "件名",
                text = "本文です"
            ),
            appName = "Gmail",
            showBody = true
        )
        assertEquals("Gmail", content.appName)
        assertEquals("com.google.android.gm", content.packageName)
    }

    // ------------------------------------------------------------ まとめ（v1.4.0）

    @Test
    fun `format gives message notifications a conversation key`() {
        val content = MessageNotificationFormatter.format(
            event = incoming(title = "花子", text = "今日の18時に駅でいい？"),
            appName = "LINE",
            showBody = true
        )
        assertEquals("jp.naver.line.android|花子", content.conversationKey)
        assertEquals(1, content.messages.size)
        assertEquals("今日の18時に駅でいい？", content.messages.first().text)
    }

    @Test
    fun `group chat uses the conversation name and keeps each author`() {
        val content = MessageNotificationFormatter.format(
            event = IncomingNotification(
                packageName = packageName,
                key = "k1",
                title = "太郎",
                conversationTitle = "大学の友達",
                text = "集合いつ？",
                category = "msg"
            ),
            appName = "LINE",
            showBody = true
        )
        assertEquals("大学の友達", content.sender)
        assertEquals("jp.naver.line.android|大学の友達", content.conversationKey)
        assertEquals("太郎", content.messages.first().author)
    }

    @Test
    fun `text lines become separate messages in the content`() {
        val content = MessageNotificationFormatter.format(
            event = incoming(text = "", textLines = listOf("おはよう", "いま駅")),
            appName = "LINE",
            showBody = true
        )
        assertEquals(listOf("おはよう", "いま駅"), content.messages.map { it.text })
        assertEquals("いま駅", content.body)
    }

    @Test
    fun `hidden body still groups by conversation`() {
        val content = MessageNotificationFormatter.format(
            event = incoming(title = "花子", text = "今日の18時に駅でいい？"),
            appName = "LINE",
            showBody = false
        )
        assertTrue(content.conversationKey.isNotBlank())
        assertEquals(1, content.messages.size)
        assertEquals(MessageNotificationFormatter.HIDDEN_BODY_TEXT, content.messages.first().text)
    }

    @Test
    fun `live notifications are not grouped`() {
        val content = MessageNotificationFormatter.format(
            event = IncomingNotification(
                packageName = "jp.studyplus.android.app",
                key = "study-1",
                title = "勉強記録中",
                text = "数学",
                isOngoing = true,
                category = "progress",
                showChronometer = true
            ),
            appName = "Studyplus",
            showBody = true
        )
        assertEquals("", content.conversationKey)
    }
}
