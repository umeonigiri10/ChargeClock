package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.notifications.CardMessage
import com.umeonigiri.chargescreensaver.notifications.NotificationCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * v2.2.7: スタック再計測キー（notificationStackRevisionKey）。
 *
 * 同じ通知件数のまま本文の長さ・改行が変わったときはキーが変わり（再計測される）、
 * 高さに関係しない文字の差し替えやクロノメーターの表示には反応しないことを確かめる。
 */
class NotificationStackRevisionKeyTest {

    private fun card(
        id: Long = 1L,
        sender: String = "太郎",
        body: String = "こんにちは",
        showBody: Boolean = true,
        messages: List<CardMessage> = emptyList(),
        chronometerBaseElapsedMs: Long? = null,
        progress: Int? = null,
        progressMax: Int = 0
    ) = NotificationCard(
        id = id,
        packageName = "com.example.chat",
        appName = "Chat",
        sender = sender,
        body = body,
        showBody = showBody,
        postedAtMs = 1L,
        chronometerBaseElapsedMs = chronometerBaseElapsedMs,
        progress = progress,
        progressMax = progressMax,
        messages = messages
    )

    @Test
    fun `same cards produce the same key`() {
        val cards = listOf(card(body = "こんにちは"), card(id = 2L, body = "おはよう"))
        assertEquals(
            notificationStackRevisionKey(cards, heldCount = 0, dummyShown = false),
            notificationStackRevisionKey(cards, heldCount = 0, dummyShown = false)
        )
    }

    @Test
    fun `a longer body with the same count changes the key`() {
        val short = listOf(card(body = "短い"))
        val long = listOf(card(body = "とても長い本文に変わって折り返しが増える"))
        assertNotEquals(
            notificationStackRevisionKey(short, heldCount = 0, dummyShown = false),
            notificationStackRevisionKey(long, heldCount = 0, dummyShown = false)
        )
    }

    @Test
    fun `an added line break changes the key`() {
        val oneLine = listOf(card(body = "一行の本文"))
        val twoLines = listOf(card(body = "一行の\n本文"))
        assertNotEquals(
            notificationStackRevisionKey(oneLine, heldCount = 0, dummyShown = false),
            notificationStackRevisionKey(twoLines, heldCount = 0, dummyShown = false)
        )
    }

    @Test
    fun `same-length text swap does not change the key`() {
        val a = listOf(card(body = "あいうえお"))
        val b = listOf(card(body = "かきくけこ"))
        assertEquals(
            notificationStackRevisionKey(a, heldCount = 0, dummyShown = false),
            notificationStackRevisionKey(b, heldCount = 0, dummyShown = false)
        )
    }

    @Test
    fun `grouped messages of the same count react to a longer latest message`() {
        val short = listOf(
            card(
                body = "古い",
                messages = listOf(
                    CardMessage(author = "太郎", text = "古い"),
                    CardMessage(author = "太郎", text = "新")
                )
            )
        )
        val long = listOf(
            card(
                body = "古い",
                messages = listOf(
                    CardMessage(author = "太郎", text = "古い"),
                    CardMessage(author = "太郎", text = "新しいメッセージがもっと長くなった")
                )
            )
        )
        assertNotEquals(
            notificationStackRevisionKey(short, heldCount = 0, dummyShown = false),
            notificationStackRevisionKey(long, heldCount = 0, dummyShown = false)
        )
    }

    @Test
    fun `progress value and chronometer presence are tracked without value churn`() {
        val base = listOf(card(body = "本文", progress = 10, progressMax = 100))
        val progressed = listOf(card(body = "本文", progress = 80, progressMax = 100))
        assertEquals(
            notificationStackRevisionKey(base, heldCount = 0, dummyShown = false),
            notificationStackRevisionKey(progressed, heldCount = 0, dummyShown = false)
        )
        val withTimer = listOf(card(body = "本文", chronometerBaseElapsedMs = 1000L))
        val withFlippedTimer = listOf(card(body = "本文", chronometerBaseElapsedMs = 2000L))
        val withoutTimer = listOf(card(body = "本文"))
        assertEquals(
            notificationStackRevisionKey(withTimer, 0, false),
            notificationStackRevisionKey(withFlippedTimer, 0, false)
        )
        assertNotEquals(
            notificationStackRevisionKey(withTimer, 0, false),
            notificationStackRevisionKey(withoutTimer, 0, false)
        )
    }

    @Test
    fun `count and held count still change the key`() {
        val one = listOf(card())
        val two = listOf(card(), card(id = 2L))
        assertNotEquals(
            notificationStackRevisionKey(one, 0, false),
            notificationStackRevisionKey(two, 0, false)
        )
        assertNotEquals(
            notificationStackRevisionKey(one, 0, false),
            notificationStackRevisionKey(one, 1, false)
        )
    }
}
