package com.umeonigiri.chargescreensaver.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** v1.4.8: 本番／疑似で通知カードの出し方を分けるルール。 */
class NotificationProfileRulesTest {

    private fun card(
        packageName: String = "jp.naver.line.android",
        body: String = "こんにちは",
        sender: String = "太郎",
        showBody: Boolean = true,
        isLive: Boolean = false,
        messages: List<CardMessage> = emptyList()
    ) = NotificationCard(
        id = 1L,
        packageName = packageName,
        appName = "LINE",
        sender = sender,
        body = body,
        showBody = showBody,
        postedAtMs = 1_000L,
        isLive = isLive,
        messages = messages
    )

    private fun preferences(
        enabled: Boolean = true,
        selected: Set<String> = setOf("jp.naver.line.android"),
        showBody: Boolean = true,
        allowAllApps: Boolean = false
    ) = NotificationPreferences(
        enabled = enabled,
        selectedPackages = selected,
        showBody = showBody,
        allowAllApps = allowAllApps
    )

    @Test
    fun `admission takes the union of both profiles`() {
        val real = NotificationPreferences(
            enabled = true,
            selectedPackages = setOf("com.instagram.android"),
            showBody = false
        )
        val pseudo = NotificationPreferences(
            enabled = false,
            selectedPackages = setOf("jp.naver.line.android"),
            showBody = true,
            allowAllApps = true
        )

        val admission = NotificationProfileRules.admission(real, pseudo)

        assertTrue(admission.enabled)
        assertTrue(admission.isPackageSelected("com.instagram.android"))
        assertTrue(admission.isPackageSelected("jp.naver.line.android"))
        assertTrue(admission.showBody)
        assertTrue(admission.allowAllApps)
        assertEquals(
            NotificationIconColorMode.ORIGINAL,
            admission.iconColorMode
        )
    }

    @Test
    fun `admission keeps the body hidden only when both profiles hide it`() {
        val hides = NotificationPreferences(showBody = false)
        val shows = NotificationPreferences(showBody = true)

        assertFalse(NotificationProfileRules.admission(hides, hides).showBody)
        assertTrue(NotificationProfileRules.admission(hides, shows).showBody)
        assertTrue(NotificationProfileRules.admission(shows, hides).showBody)
    }

    @Test
    fun `cards from an app selected only in the other profile are not shown`() {
        val line = card(packageName = "jp.naver.line.android")
        val instagram = card(packageName = "com.instagram.android")

        val shown = NotificationProfileRules.visibleCards(
            listOf(line, instagram),
            preferences(selected = setOf("jp.naver.line.android"))
        )

        assertEquals(listOf(line), shown)
    }

    @Test
    fun `no card is shown when notifications are off`() {
        val shown = NotificationProfileRules.visibleCards(
            listOf(card()),
            preferences(enabled = false)
        )

        assertTrue(shown.isEmpty())
    }

    @Test
    fun `all-apps setting shows cards from unselected apps too`() {
        val shown = NotificationProfileRules.visibleCards(
            listOf(card(packageName = "com.example.other")),
            preferences(selected = emptySet(), allowAllApps = true)
        )

        assertEquals(1, shown.size)
    }

    @Test
    fun `live notification of an always allowed app stays visible`() {
        val studyplus = card(
            packageName = MessageNotificationFilter.STUDYPLUS_PACKAGE,
            body = "数学",
            isLive = true
        )

        val shown = NotificationProfileRules.visibleCards(
            listOf(studyplus),
            preferences(selected = emptySet())
        )

        assertEquals(listOf(studyplus), shown)
    }

    @Test
    fun `ordinary card of an unselected app is hidden even when live allowed list exists`() {
        val studyplusNormal = card(
            packageName = MessageNotificationFilter.STUDYPLUS_PACKAGE,
            isLive = false
        )

        val shown = NotificationProfileRules.visibleCards(
            listOf(studyplusNormal),
            preferences(selected = emptySet())
        )

        assertTrue(shown.isEmpty())
    }

    @Test
    fun `hiding the body replaces body and messages but keeps sender`() {
        val messages = listOf(
            CardMessage(key = "k1", author = "太郎", text = "古い本文", postedAtMs = 900L),
            CardMessage(key = "k2", author = "太郎", text = "新しい本文", postedAtMs = 1_000L)
        )
        val original = card(body = "新しい本文", sender = "太郎", messages = messages)

        val shown = NotificationProfileRules.visibleCards(
            listOf(original),
            preferences(showBody = false)
        ).single()

        assertFalse(shown.showBody)
        assertEquals(MessageNotificationFormatter.HIDDEN_BODY_TEXT, shown.body)
        assertEquals(
            listOf(
                MessageNotificationFormatter.HIDDEN_BODY_TEXT,
                MessageNotificationFormatter.HIDDEN_BODY_TEXT
            ),
            shown.messages.map { it.text }
        )
        assertEquals("太郎", shown.sender)
        assertEquals(listOf("太郎", "太郎"), shown.messages.map { it.author })
    }

    @Test
    fun `hiding the body keeps live cards without body empty`() {
        val timer = card(
            packageName = MessageNotificationFilter.STUDYPLUS_PACKAGE,
            body = "",
            isLive = true
        )

        val shown = NotificationProfileRules.displayCard(timer, preferences(showBody = false))

        assertEquals("", shown.body)
        assertFalse(shown.showBody)
    }

    @Test
    fun `showing the body keeps the original card`() {
        val original = card()

        val shown = NotificationProfileRules.displayCard(original, preferences(showBody = true))

        assertSame(original, shown)
    }

    @Test
    fun `a card already captured without body is not rewritten`() {
        // 本番・疑似の両方が本文を隠していた場合、取り込み時点で本文は残っていない
        val alreadyHidden = card(
            body = MessageNotificationFormatter.HIDDEN_BODY_TEXT,
            showBody = false
        )

        val shown = NotificationProfileRules.displayCard(
            alreadyHidden,
            preferences(showBody = false)
        )

        assertSame(alreadyHidden, shown)
    }
}
