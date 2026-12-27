package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.lyrics.TtmlParser
import com.umeonigiri.chargescreensaver.lyrics.WordTiming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.3.18 🟡-4: 歌詞単語の時刻が逆転していても壊れないことのテスト。
 *
 * - TtmlParser.normalize が開始時刻を単調非減少に補正する
 * - 万一非単調な単語列が渡っても LyricSweep.revealedChars の二分探索が線形探索へフォールバックする
 */
class LyricTimeMonotonicTest {

    @Test
    fun `TTMLの単語時刻が逆転していても開始時刻を単調に補正する`() {
        val ttml = """
            <tt><body><div>
              <p begin="1.000" end="6.000"><span begin="1.000" end="2.000">あ</span><span begin="4.000" end="5.000">い</span><span begin="2.500" end="3.000">う</span></p>
            </div></body></tt>
        """.trimIndent()
        val words = TtmlParser.parse(ttml).single().words
        assertEquals(3, words.size)
        for (i in 1 until words.size) {
            assertTrue(
                "開始時刻が逆転しない: ${words.map { it.startMs }}",
                words[i].startMs >= words[i - 1].startMs
            )
        }
        // 逆転していた3語目は直前の開始時刻へ揃えられ、終了時刻は開始より前にならない
        assertEquals(4_000L, words[2].startMs)
        assertTrue(words[2].endMs >= words[2].startMs)
    }

    @Test
    fun `非単調な単語列でも線形探索へフォールバックして正しい文字位置を返す`() {
        // あえて startMs を逆転させた単語列（提供元データ異常を想定）
        val words = listOf(
            WordTiming(0L, 100L, "a"),
            WordTiming(300L, 400L, "b"),
            WordTiming(150L, 250L, "c")
        )
        // 位置 200ms: 線形探索なら startMs <= 200 の最後の添字は 2（c）。文字列 "abc" の3文字目を塗り始める。
        val at200 = LyricSweep.revealedChars("abc", words, 200L)
        assertEquals(2.5f, at200, 0.001f)
        // 位置 50ms: 添字 0（a）の途中 → 0.5文字目
        assertEquals(0.5f, LyricSweep.revealedChars("abc", words, 50L), 0.001f)
        // 位置 350ms: startMs <= 350 の最後の添字は 2（c）で、すでに歌い終わっているので行末
        assertEquals(3f, LyricSweep.revealedChars("abc", words, 350L), 0.001f)
    }
}
