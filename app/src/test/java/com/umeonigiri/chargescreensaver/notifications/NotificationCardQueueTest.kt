package com.umeonigiri.chargescreensaver.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationCardQueueTest {

    private fun queue() = NotificationCardQueue()

    private fun NotificationCardQueue.postLine(nowMs: Long, body: String = "こんにちは") = post(
        packageName = "jp.naver.line.android",
        appName = "LINE",
        sender = "太郎",
        body = body,
        showBody = true,
        nowMs = nowMs
    )

    @Test
    fun `post sets the current card`() {
        val queue = queue()
        assertNull(queue.current.value)
        val card = queue.postLine(1_000L)
        assertEquals(card, queue.current.value)
        assertEquals("LINE", card.appName)
        assertEquals("太郎", card.sender)
        assertEquals("こんにちは", card.body)
    }

    @Test
    fun `each card gets a new id`() {
        val queue = queue()
        val first = queue.postLine(1_000L)
        val second = queue.postLine(2_000L, body = "またね")
        assertTrue(second.id > first.id)
        assertEquals(second, queue.current.value)
    }

    @Test
    fun `dismiss removes the current card`() {
        val queue = queue()
        queue.postLine(1_000L)
        queue.dismiss()
        assertNull(queue.current.value)
    }

    @Test
    fun `dismiss with old id does not remove a newer card`() {
        val queue = queue()
        val first = queue.postLine(1_000L)
        val second = queue.postLine(2_000L, body = "またね")
        queue.dismiss(first.id)
        assertEquals(second, queue.current.value)
        queue.dismiss(second.id)
        assertNull(queue.current.value)
    }

    @Test
    fun `dismiss on empty queue is safe`() {
        val queue = queue()
        queue.dismiss()
        assertNull(queue.current.value)
    }

    @Test
    fun `card stays until the user dismisses it`() {
        val queue = queue()
        queue.postLine(1_000L)
        // 12秒では消えない（自動消滅のタイマーは廃止）
        queue.clearStale(13_000L)
        assertEquals("太郎", queue.current.value?.sender)
        // 自分で消したときだけ消える
        queue.dismiss()
        assertNull(queue.current.value)
    }

    @Test
    fun `stale card from before the screen opened is cleared`() {
        val queue = queue()
        queue.postLine(1_000L)
        queue.clearStale(30_000L)
        assertEquals("太郎", queue.current.value?.sender)

        queue.clearStale(61_000L)
        assertNull(queue.current.value)
    }

    @Test
    fun `fresh card survives clearStale`() {
        val queue = queue()
        queue.postLine(1_000L)
        queue.clearStale(60_999L)
        assertTrue(queue.current.value != null)
    }

    @Test
    fun `isStale checks the card age`() {
        val queue = queue()
        val card = queue.postLine(1_000L)
        assertFalse(queue.isStale(card, 1_000L))
        assertFalse(queue.isStale(card, 60_999L))
        assertFalse(queue.isStale(null, 1_000L))
        assertTrue(queue.isStale(card, 61_000L))
    }

    @Test
    fun `custom stale age is honoured`() {
        val queue = NotificationCardQueue(staleAgeMs = 5_000L)
        queue.postLine(1_000L)
        queue.clearStale(6_000L)
        assertNull(queue.current.value)
    }

    // ------------------------------------------------------------ 複数件（v1.2.0）

    @Test
    fun `a second notification stacks above the first`() {
        val queue = queue()
        val first = queue.postLine(1_000L)
        val second = queue.postLine(2_000L, body = "またね")

        assertEquals(listOf(second, first), queue.cards.value)
        assertEquals(second, queue.current.value)
    }

    @Test
    fun `same key updates in place without reordering`() {
        val queue = queue()
        val live = queue.post(
            packageName = "jp.studyplus.android.app",
            appName = "Studyplus",
            sender = "勉強記録中",
            body = "数学",
            showBody = true,
            nowMs = 1_000L,
            key = "study-1",
            isLive = true
        )
        val message = queue.postLine(2_000L, body = "またね")

        // タイマーの秒更新が来ても、位置も id も変わらない
        queue.post(
            packageName = "jp.studyplus.android.app",
            appName = "Studyplus",
            sender = "勉強記録中",
            body = "英語 12:30",
            showBody = true,
            nowMs = 3_000L,
            key = "study-1",
            isLive = true
        )

        assertEquals(listOf(message, live.copy(body = "英語 12:30")), queue.cards.value)
        assertEquals(2, queue.cards.value.size)
    }

    @Test
    fun `cards beyond the limit drop the oldest normal notification`() {
        val queue = NotificationCardQueue(maxCards = 3)
        val first = queue.postLine(1_000L, body = "1")
        queue.postLine(2_000L, body = "2")
        queue.postLine(3_000L, body = "3")
        val newest = queue.postLine(4_000L, body = "4")

        assertEquals(3, queue.cards.value.size)
        assertEquals(newest, queue.cards.value.first())
        assertFalse(queue.cards.value.any { it.id == first.id })
    }

    @Test
    fun `live notification is kept when the limit is exceeded`() {
        val queue = NotificationCardQueue(maxCards = 3)
        val live = queue.post(
            packageName = "jp.studyplus.android.app",
            appName = "Studyplus",
            sender = "勉強記録中",
            body = "数学",
            showBody = true,
            nowMs = 1_000L,
            key = "study-1",
            isLive = true
        )
        queue.postLine(2_000L, body = "1")
        queue.postLine(3_000L, body = "2")
        queue.postLine(4_000L, body = "3")

        // 古い通常通知から落ち、ライブ通知は残る
        assertTrue(queue.cards.value.any { it.id == live.id })
        assertEquals(3, queue.cards.value.size)
    }

    @Test
    fun `dismiss removes only the requested card`() {
        val queue = queue()
        val first = queue.postLine(1_000L)
        val second = queue.postLine(2_000L, body = "またね")

        queue.dismiss(first.id)
        assertEquals(listOf(second), queue.cards.value)

        queue.dismiss()
        assertTrue(queue.cards.value.isEmpty())
    }

    @Test
    fun `dismissByKey removes only the matching card`() {
        val queue = queue()
        queue.post(
            packageName = "a", appName = "A", sender = "s", body = "1",
            showBody = true, nowMs = 1_000L, key = "key-1"
        )
        val other = queue.post(
            packageName = "a", appName = "A", sender = "s", body = "2",
            showBody = true, nowMs = 2_000L, key = "key-2"
        )

        assertTrue(queue.dismissByKey("key-1"))
        assertEquals(listOf(other), queue.cards.value)
    }

    @Test
    fun `clearStale keeps fresh cards and removes old ones`() {
        val queue = queue()
        queue.postLine(1_000L, body = "古い")
        val fresh = queue.postLine(80_000L, body = "新しい")

        queue.clearStale(100_000L)
        assertEquals(listOf(fresh), queue.cards.value)
    }

    // ------------------------------------------------------------ 同じ相手のまとめ（v1.4.0）

    private fun NotificationCardQueue.postChat(
        nowMs: Long,
        body: String,
        sender: String = "太郎",
        conversationKey: String = "jp.naver.line.android|太郎",
        key: String = "",
        packageName: String = "jp.naver.line.android"
    ) = post(
        packageName = packageName,
        appName = "LINE",
        sender = sender,
        body = body,
        showBody = true,
        nowMs = nowMs,
        key = key,
        conversationKey = conversationKey
    )

    @Test
    fun `messages from the same person share one card`() {
        val queue = queue()
        queue.postChat(1_000L, body = "おはよう", key = "k1")
        queue.postChat(2_000L, body = "いま駅", key = "k2")
        val card = queue.postChat(3_000L, body = "10分遅れる", key = "k3")

        assertEquals(1, queue.cards.value.size)
        assertEquals(listOf("おはよう", "いま駅", "10分遅れる"), card.messages.map { it.text })
        assertEquals("10分遅れる", card.body)
        assertEquals(card, queue.current.value)
    }

    @Test
    fun `visible messages are newest first`() {
        val queue = queue()
        queue.postChat(1_000L, body = "1通目", key = "k1")
        queue.postChat(2_000L, body = "2通目", key = "k2")
        val card = queue.postChat(3_000L, body = "3通目", key = "k3")

        assertEquals(listOf("3通目", "2通目", "1通目"), card.visibleMessages.map { it.text })
        assertTrue(card.isGrouped)
    }

    @Test
    fun `more than three messages report the hidden count`() {
        val queue = queue()
        for (index in 1..4) {
            queue.postChat(index * 1_000L, body = "${index}通目", key = "k$index")
        }
        val card = queue.current.value!!
        assertEquals(4, card.messages.size)
        assertEquals(3, card.visibleMessages.size)
        assertEquals(1, card.hiddenMessageCount)
    }

    @Test
    fun `different people get different cards`() {
        val queue = queue()
        val taro = queue.postChat(1_000L, body = "おはよう", conversationKey = "line|太郎", key = "k1")
        val hanako = queue.postChat(2_000L, body = "やあ", sender = "花子", conversationKey = "line|花子", key = "k2")

        assertEquals(listOf(hanako, taro), queue.cards.value)
    }

    @Test
    fun `a new message moves the conversation to the top`() {
        val queue = queue()
        val taro = queue.postChat(1_000L, body = "おはよう", conversationKey = "line|太郎", key = "k1")
        val hanako = queue.postChat(2_000L, body = "やあ", sender = "花子", conversationKey = "line|花子", key = "k2")
        queue.postChat(3_000L, body = "またね", conversationKey = "line|太郎", key = "k3")

        assertEquals(2, queue.cards.value.size)
        assertEquals("太郎", queue.cards.value.first().sender)
        assertEquals(listOf("おはよう", "またね"), queue.cards.value.first().messages.map { it.text })
        assertEquals(hanako.id, queue.cards.value[1].id)
        assertTrue(taro.id == queue.cards.value.first().id)
    }

    @Test
    fun `an unchanged update keeps the card in place`() {
        val queue = queue()
        queue.postChat(1_000L, body = "おはよう", conversationKey = "line|太郎", key = "k1")
        val hanako = queue.postChat(2_000L, body = "やあ", sender = "花子", conversationKey = "line|花子", key = "k2")
        queue.postChat(3_000L, body = "おはよう", conversationKey = "line|太郎", key = "k1")

        // 同じ通知の再投稿では増えず、並びも飛ばない
        assertEquals(hanako, queue.cards.value.first())
        assertEquals(1, queue.cards.value[1].messages.size)
    }

    @Test
    fun `a new message with the same notification key is appended`() {
        val queue = queue()
        queue.postChat(1_000L, body = "おはよう", key = "k1")
        val card = queue.postChat(2_000L, body = "いま駅", key = "k1")

        assertEquals(listOf("おはよう", "いま駅"), card.messages.map { it.text })
    }

    @Test
    fun `grouped messages keep at most the configured maximum`() {
        val queue = queue()
        var card = queue.postChat(1_000L, body = "0", key = "k0")
        for (index in 1..6) {
            card = queue.postChat(index * 1_000L, body = "$index", key = "k$index")
        }
        assertEquals(NotificationGrouping.MAX_MESSAGES, card.messages.size)
        assertEquals("6", card.messages.last().text)
    }

    // ------------------------------------------------------------ 右スワイプの保留（v1.4.0）

    @Test
    fun `hold hides the card and keeps it in the held list`() {
        val queue = queue()
        val card = queue.postLine(1_000L)

        assertTrue(queue.hold(card.id, 2_000L))
        assertTrue(queue.cards.value.isEmpty())
        assertEquals(1, queue.heldCards.value.size)
        assertEquals(2_000L, queue.heldCards.value.first().heldAtMs)
    }

    @Test
    fun `holding an unknown id does nothing`() {
        val queue = queue()
        queue.postLine(1_000L)
        assertFalse(queue.hold(999L, 2_000L))
        assertEquals(1, queue.cards.value.size)
    }

    @Test
    fun `held card returns after the idle time`() {
        val queue = queue()
        val card = queue.postLine(1_000L)
        queue.hold(card.id, 10_000L)

        assertTrue(queue.restoreDue(44_999L).isEmpty())
        val restored = queue.restoreDue(45_000L)
        assertEquals(1, restored.size)
        assertEquals(listOf(card.copy(heldAtMs = 0L)), queue.cards.value)
        assertTrue(queue.heldCards.value.isEmpty())
    }

    @Test
    fun `touching the screen delays the return`() {
        val queue = queue()
        val card = queue.postLine(1_000L)
        queue.hold(card.id, 10_000L)
        queue.onUserInteraction(30_000L)

        assertTrue(queue.restoreDue(60_000L).isEmpty())
        assertEquals(1, queue.restoreDue(65_000L).size)
    }

    @Test
    fun `a new message from a held conversation comes back immediately`() {
        val queue = queue()
        queue.postChat(1_000L, body = "おはよう", conversationKey = "line|太郎", key = "k1")
        val card = queue.current.value!!
        queue.hold(card.id, 2_000L)

        val updated = queue.postChat(3_000L, body = "いま駅", conversationKey = "line|太郎", key = "k2")
        assertEquals(1, queue.cards.value.size)
        assertTrue(queue.heldCards.value.isEmpty())
        assertEquals(listOf("おはよう", "いま駅"), updated.messages.map { it.text })
    }

    @Test
    fun `an unchanged update keeps a held card hidden`() {
        val queue = queue()
        queue.postChat(1_000L, body = "おはよう", conversationKey = "line|太郎", key = "k1")
        val card = queue.current.value!!
        queue.hold(card.id, 2_000L)

        queue.postChat(3_000L, body = "おはよう", conversationKey = "line|太郎", key = "k1")
        assertTrue(queue.cards.value.isEmpty())
        assertEquals(1, queue.heldCards.value.size)
    }

    @Test
    fun `releaseHeld brings every held card back at once`() {
        val queue = queue()
        val first = queue.postChat(1_000L, body = "おはよう", conversationKey = "line|太郎", key = "k1")
        val second = queue.postChat(2_000L, body = "やあ", sender = "花子", conversationKey = "line|花子", key = "k2")
        queue.hold(first.id, 3_000L)
        queue.hold(second.id, 3_000L)

        val restored = queue.releaseHeld()
        assertEquals(2, restored.size)
        assertEquals(listOf("花子", "太郎"), queue.cards.value.map { it.sender })
        assertTrue(queue.heldCards.value.isEmpty())
    }

    @Test
    fun `dismiss also removes a held card`() {
        val queue = queue()
        val card = queue.postLine(1_000L)
        queue.hold(card.id, 2_000L)

        queue.dismiss(card.id)
        assertTrue(queue.heldCards.value.isEmpty())
    }

    // ------------------------------------------------------------ 通知が消えたときのまとめの扱い

    @Test
    fun `dismissByKey removes only that message from a grouped card`() {
        val queue = queue()
        queue.postChat(1_000L, body = "おはよう", key = "k1")
        queue.postChat(2_000L, body = "いま駅", key = "k2")

        assertTrue(queue.dismissByKey("k1"))
        val card = queue.current.value!!
        assertEquals(listOf("いま駅"), card.messages.map { it.text })
        assertEquals("いま駅", card.body)
    }

    @Test
    fun `dismissByKey closes the card when its last message is gone`() {
        val queue = queue()
        queue.postChat(1_000L, body = "おはよう", key = "k1")
        queue.postChat(2_000L, body = "いま駅", key = "k2")

        assertTrue(queue.dismissByKey("k1"))
        assertTrue(queue.dismissByKey("k2"))
        assertTrue(queue.cards.value.isEmpty())
    }

    @Test
    fun `a trimmed grouped card keeps the newest messages only`() {
        val queue = NotificationCardQueue(maxCards = 1)
        queue.postChat(1_000L, body = "おはよう", key = "k1")
        queue.postChat(2_000L, body = "いま駅", key = "k2")
        queue.postChat(3_000L, body = "10分遅れる", key = "k3")

        assertEquals(1, queue.cards.value.size)
        assertEquals(3, queue.cards.value.first().messages.size)
    }

    @Test
    fun `clearStale does not remove held cards`() {
        val queue = queue()
        val card = queue.postLine(1_000L)
        queue.hold(card.id, 2_000L)

        queue.clearStale(500_000L)
        assertEquals(1, queue.heldCards.value.size)
    }
}
