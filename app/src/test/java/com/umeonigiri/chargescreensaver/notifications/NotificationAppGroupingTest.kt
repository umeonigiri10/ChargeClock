package com.umeonigiri.chargescreensaver.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.4.7: 届いてしばらく経った同じアプリの通知を 1 枚にまとめる動き。
 *
 * - 届いた直後（猶予 30 秒のあいだ）は 1 件ずつ見せる
 * - 猶予を過ぎた同じアプリの通知は、古い順のメッセージを持つ 1 枚にまとまる
 * - ライブ通知（勉強タイマー）・保留中のカード・別のアプリは混ぜない
 * - 一度まとまったカードには、あとから猶予を過ぎた同じアプリの通知が合流できる
 */
class NotificationAppGroupingTest {

    private fun queue() = NotificationCardQueue()

    private fun NotificationCardQueue.postLine(
        nowMs: Long,
        body: String = "こんにちは",
        sender: String = "太郎",
        key: String = "",
        isLive: Boolean = false,
        packageName: String = "jp.naver.line.android",
        appName: String = "LINE"
    ) = post(
        packageName = packageName,
        appName = appName,
        sender = sender,
        body = body,
        showBody = true,
        nowMs = nowMs,
        key = key,
        isLive = isLive
    )

    @Test
    fun `猶予の30秒が経つまでは同じアプリでも別々のカードのまま`() {
        val queue = queue()
        queue.postLine(1_000L, body = "1通目", key = "k1")
        queue.postLine(2_000L, body = "2通目", sender = "花子", key = "k2")

        // 30秒未満ではまとまらない
        assertFalse(queue.consolidateSameApp(20_000L))
        assertEquals(2, queue.cards.value.size)
    }

    @Test
    fun `猶予を過ぎた同じアプリの通知は1枚にまとまる`() {
        val queue = queue()
        queue.postLine(1_000L, body = "1通目", sender = "太郎", key = "k1")
        queue.postLine(2_000L, body = "2通目", sender = "花子", key = "k2")

        assertTrue(queue.consolidateSameApp(32_000L))
        assertEquals(1, queue.cards.value.size)

        val card = queue.current.value!!
        assertTrue(card.isAppGrouped)
        assertEquals("LINE（2件）", card.sender)
        assertEquals("2通目", card.body)
        // メッセージは古い順で持ち、表示は新しい順
        assertEquals(listOf("1通目", "2通目"), card.messages.map { it.text })
        assertEquals(listOf("2通目", "1通目"), card.visibleMessages.map { it.text })
        // 送信者はメッセージ側に残り、「送信者: 本文」で読める
        assertEquals(listOf("太郎", "花子"), card.messages.map { it.author })
    }

    @Test
    fun `別のアプリのカードはまとめに混ざらない`() {
        val queue = queue()
        queue.postLine(1_000L, body = "LINEの1通目", key = "k1")
        queue.postLine(1_500L, body = "LINEの2通目", sender = "花子", key = "k2")
        queue.postLine(
            nowMs = 1_800L,
            body = "メールの通知",
            sender = "件名",
            key = "k3",
            packageName = "com.google.android.gm",
            appName = "Gmail"
        )

        assertTrue(queue.consolidateSameApp(32_000L))
        assertEquals(2, queue.cards.value.size)
        val line = queue.cards.value.first { it.packageName == "jp.naver.line.android" }
        assertTrue(line.isAppGrouped)
        assertEquals(2, line.messages.size)
        val mail = queue.cards.value.first { it.packageName == "com.google.android.gm" }
        assertFalse(mail.isAppGrouped)
        assertEquals("メールの通知", mail.body)
    }

    @Test
    fun `ライブ通知はまとめない`() {
        val queue = queue()
        queue.postLine(
            nowMs = 1_000L,
            body = "数学",
            sender = "勉強記録中",
            key = "study",
            isLive = true,
            packageName = "jp.studyplus.android.app",
            appName = "Studyplus"
        )
        queue.postLine(
            nowMs = 1_100L,
            body = "英語",
            sender = "勉強記録中",
            key = "study2",
            isLive = true,
            packageName = "jp.studyplus.android.app",
            appName = "Studyplus"
        )

        assertFalse(queue.consolidateSameApp(60_000L))
        assertEquals(2, queue.cards.value.size)
        assertFalse(queue.cards.value.any { it.isAppGrouped })
    }

    @Test
    fun `まとめる相手は通常の通知だけ`() {
        val queue = queue()
        queue.postLine(1_000L, body = "通常の通知", key = "k1")
        queue.postLine(
            nowMs = 1_200L,
            body = "計測中",
            sender = "勉強記録中",
            key = "k2",
            isLive = true
        )

        // 通常カードが1枚しかないので、ライブ通知と混ぜてまとめることはない
        assertFalse(queue.consolidateSameApp(60_000L))
        assertEquals(2, queue.cards.value.size)
    }

    @Test
    fun `保留中のカードはまとめに混ぜない`() {
        val queue = queue()
        val first = queue.postLine(1_000L, body = "1通目", key = "k1")
        queue.postLine(2_000L, body = "2通目", sender = "花子", key = "k2")
        queue.hold(first.id, 3_000L)

        // 表に残っているのは1枚だけなので、保留中のカードを引きずり出してまとめない
        assertFalse(queue.consolidateSameApp(32_000L))
        assertEquals(1, queue.cards.value.size)
        assertEquals(1, queue.heldCards.value.size)
        assertEquals("1通目", queue.heldCards.value.first().body)
    }

    @Test
    fun `まとまったカードにあとから猶予を過ぎた通知が合流する`() {
        val queue = queue()
        queue.postLine(1_000L, body = "1通目", key = "k1")
        queue.postLine(2_000L, body = "2通目", sender = "花子", key = "k2")
        assertTrue(queue.consolidateSameApp(32_000L))
        assertEquals(1, queue.cards.value.size)

        // まとまったあとに届いた3通目は、まず1件のカードとして並ぶ
        queue.postLine(40_000L, body = "3通目", sender = "次郎", key = "k3")
        assertEquals(2, queue.cards.value.size)
        assertFalse(queue.consolidateSameApp(50_000L))

        // 猶予を過ぎたら、まとめカードへ合流して1枚に戻る
        assertTrue(queue.consolidateSameApp(71_000L))
        assertEquals(1, queue.cards.value.size)
        val card = queue.current.value!!
        assertTrue(card.isAppGrouped)
        assertEquals("LINE（3件）", card.sender)
        assertEquals(listOf("1通目", "2通目", "3通目"), card.messages.map { it.text })
    }

    @Test
    fun `まとめても通知が消えたらその1件だけが抜ける`() {
        val queue = queue()
        queue.postLine(1_000L, body = "1通目", key = "k1")
        queue.postLine(2_000L, body = "2通目", sender = "花子", key = "k2")
        assertTrue(queue.consolidateSameApp(32_000L))

        assertTrue(queue.dismissByKey("k1"))
        assertEquals(1, queue.cards.value.size)
        assertEquals(listOf("2通目"), queue.cards.value.first().messages.map { it.text })

        assertTrue(queue.dismissByKey("k2"))
        assertTrue(queue.cards.value.isEmpty())
    }

    @Test
    fun `何も変わらないときはfalse`() {
        val queue = queue()
        queue.postLine(1_000L, body = "1通目", key = "k1")

        assertFalse(queue.consolidateSameApp(60_000L))
        assertFalse(queue.consolidateSameApp(61_000L))
        assertEquals(1, queue.cards.value.size)
        assertFalse(queue.cards.value.first().isAppGrouped)
    }

    @Test
    fun `会話ごとのまとめはそのまま残り、猶予を過ぎるとアプリごとに1枚へ`() {
        val queue = queue()
        // 同じ相手・同じ会話のメッセージは、届いた時点で1枚にまとまっている
        queue.post(
            packageName = "jp.naver.line.android",
            appName = "LINE",
            sender = "太郎",
            body = "おはよう",
            showBody = true,
            nowMs = 1_000L,
            key = "k1",
            conversationKey = "jp.naver.line.android|太郎"
        )
        queue.post(
            packageName = "jp.naver.line.android",
            appName = "LINE",
            sender = "花子",
            body = "やあ",
            showBody = true,
            nowMs = 2_000L,
            key = "k2",
            conversationKey = "jp.naver.line.android|花子"
        )
        assertEquals(2, queue.cards.value.size)
        assertTrue(queue.cards.value.all { !it.isAppGrouped && it.isGrouped.not() })

        assertTrue(queue.consolidateSameApp(32_000L))
        assertEquals(1, queue.cards.value.size)
        assertEquals("LINE（2件）", queue.current.value!!.sender)
    }
}
