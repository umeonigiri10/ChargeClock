package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.lyrics.WordHighlight
import com.umeonigiri.chargescreensaver.lyrics.WordTiming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.6.6: BitChord 式の滑らかな歌詞スイープの中核ロジックを確かめる。
 *
 * - `spans`: 単語の並びを、行の文字列（`joinedText`）の文字範囲へ対応付ける
 * - `revealedChars`: 再生位置を「行の何文字目（小数）」の連続値に変換する
 *   （歌い始め前・途中・単語間の隙間・歌い終わり後）
 */
class LyricSweepTest {

    private fun word(startMs: Long, endMs: Long, text: String) = WordTiming(startMs, endMs, text)

    // ---------------------------------------------------------------- spans

    @Test
    fun `spans は英語の単語を文字範囲に対応付ける`() {
        val words = listOf(word(0, 100, "Look"), word(100, 200, " at"), word(200, 300, " me"))
        val text = WordHighlight.joinedText(words)
        assertEquals("Look at me", text)
        assertEquals(listOf(0..3, 4..6, 7..9), LyricSweep.spans(words, text))
    }

    @Test
    fun `spans は隙間なく続く日本語の文節を1文字ずつに割った範囲で返す`() {
        val words = WordHighlight.charLevelWords(listOf(word(0, 600, "明るく")))
        val text = WordHighlight.joinedText(words)
        assertEquals("明るく", text)
        assertEquals(listOf(0..0, 1..1, 2..2), LyricSweep.spans(words, text))
    }

    @Test
    fun `spans は行末で落とされた空白の単語でも空の範囲にして位置を保つ`() {
        val words = listOf(word(0, 100, "Hello"), word(100, 200, "   "))
        val spans = LyricSweep.spans(words, "Hello")
        assertEquals(0..4, spans[0])
        assertTrue("末尾の空白だけの単語は空の範囲", spans[1].isEmpty())
        assertEquals("空の範囲は行末の位置", 5, spans[1].first)
    }

    @Test
    fun `spans は空の行や単語が無いときに空を返す`() {
        assertTrue(LyricSweep.spans(emptyList(), "text").isEmpty())
        assertTrue(LyricSweep.spans(listOf(word(0, 1, "a")), "").isEmpty())
    }

    // -------------------------------------------------------- revealedChars

    @Test
    fun `歌い始める前は0文字目`() {
        val words = listOf(word(1_000, 2_000, "abc"))
        assertEquals(0f, LyricSweep.revealedChars("abc", words, 0L), 0.001f)
        assertEquals(0f, LyricSweep.revealedChars("abc", words, 999L), 0.001f)
        assertEquals(0f, LyricSweep.revealedChars("abc", words, 1_000L), 0.001f)
    }

    @Test
    fun `歌っている途中は文字と文字のあいだも連続で進む`() {
        val words = listOf(word(1_000, 2_000, "abc"))
        // 1000ms で0文字目、2000ms で3文字目。ちょうど半分なら1.5文字目。
        assertEquals(0.75f, LyricSweep.revealedChars("abc", words, 1_250L), 0.001f)
        assertEquals(1.5f, LyricSweep.revealedChars("abc", words, 1_500L), 0.001f)
        assertEquals(2.25f, LyricSweep.revealedChars("abc", words, 1_750L), 0.001f)
    }

    @Test
    fun `日本語の文節は1文字ずつ均等に進む`() {
        val words = WordHighlight.charLevelWords(listOf(word(0, 600, "明るく")))
        // 600ms を3文字で割ると1文字200ms。300ms は「く」の途中。
        val at300 = LyricSweep.revealedChars("明るく", words, 300L)
        assertEquals(1.5f, at300, 0.001f)
        assertEquals(3f, LyricSweep.revealedChars("明るく", words, 600L), 0.001f)
    }

    @Test
    fun `単語と単語の隙間では直前の単語の終わりで止まる`() {
        val words = listOf(word(0, 100, "aa"), word(500, 600, "bb"))
        assertEquals(2f, LyricSweep.revealedChars("aabb", words, 300L), 0.001f)
        // 次の単語が始まる瞬間も、同じ2文字目から続く（段差がない）。
        assertEquals(2f, LyricSweep.revealedChars("aabb", words, 500L), 0.001f)
        assertEquals(3f, LyricSweep.revealedChars("aabb", words, 550L), 0.001f)
    }

    @Test
    fun `歌い終わったあとは行末`() {
        val words = listOf(word(0, 100, "aa"), word(100, 200, "bb"))
        assertEquals(4f, LyricSweep.revealedChars("aabb", words, 200L), 0.001f)
        assertEquals(4f, LyricSweep.revealedChars("aabb", words, 60_000L), 0.001f)
    }

    @Test
    fun `時間が進むほど文字位置は戻らない`() {
        val words = WordHighlight.charLevelWords(
            listOf(word(0, 400, "光の"), word(400, 900, "しずく"), word(900, 1_200, " La la"))
        )
        val text = WordHighlight.joinedText(words)
        var previous = -1f
        var position = 0L
        while (position <= 1_500L) {
            val revealed = LyricSweep.revealedChars(text, words, position)
            assertTrue("位置 $position で戻った（$previous → $revealed）", revealed >= previous - 0.0001f)
            assertTrue(revealed <= text.length.toFloat() + 0.0001f)
            previous = revealed
            position += 17L
        }
        assertEquals(text.length.toFloat(), previous, 0.001f)
    }

    @Test
    fun `0ms幅の単語があっても0除算せずに進む`() {
        val words = listOf(word(0, 0, "a"), word(0, 100, "b"))
        // 幅0の単語はすぐ歌い終わるので、その文字を飛ばして次の文字から進む。
        assertEquals(1f, LyricSweep.revealedChars("ab", words, 0L), 0.001f)
        assertEquals(1.5f, LyricSweep.revealedChars("ab", words, 50L), 0.001f)
        assertEquals(2f, LyricSweep.revealedChars("ab", words, 100L), 0.001f)
    }

    @Test
    fun `単語が無いときや範囲が合わないときは0`() {
        assertEquals(0f, LyricSweep.revealedChars("abc", emptyList(), 1_000L), 0.001f)
        assertEquals(
            0f,
            LyricSweep.revealedChars("abc", listOf(word(0, 100, "abc")), 50L, spans = emptyList()),
            0.001f
        )
    }

    // --------------------------------------------------------- 表示（補助）

    // -------------------------------------------- 行の外に出たライブ位置（v1.6.11）

    @Test
    fun `ライブ位置が行の中ならそのまま使う`() {
        val position = LyricSweep.resolvePosition(
            liveMs = 158_400L,
            fallbackMs = 158_300L,
            lineStartMs = 152_647L,
            lineEndMs = 161_425L
        )
        assertEquals(158_400L, position)
    }

    @Test
    fun `ライブ位置が曲の頭に落ちていたら画面の位置で取り戻す（暗いままの不具合）`() {
        // 実機のスクショ：L20（2:32.647〜2:41.425）を 2:38 に再生しているのに、
        // 行が未唱の暗い色（alpha 0.32）のままだった。ライブ位置が 0 付近に落ちていたケース。
        val position = LyricSweep.resolvePosition(
            liveMs = 0L,
            fallbackMs = 158_400L,
            lineStartMs = 152_647L,
            lineEndMs = 161_425L
        )
        assertEquals(158_400L, position)
    }

    @Test
    fun `ライブ位置が次の行へ行っていても行の中の画面位置を使う`() {
        val position = LyricSweep.resolvePosition(
            liveMs = 170_000L,
            fallbackMs = 155_000L,
            lineStartMs = 152_647L,
            lineEndMs = 161_425L
        )
        assertEquals(155_000L, position)
    }

    @Test
    fun `どちらも行の外ならライブ位置のまま`() {
        val position = LyricSweep.resolvePosition(
            liveMs = 170_000L,
            fallbackMs = 171_000L,
            lineStartMs = 152_647L,
            lineEndMs = 161_425L
        )
        assertEquals(170_000L, position)
    }

    @Test
    fun `行の終わりが分からないときは開始以降すべてを行の中として扱う`() {
        assertTrue(LyricSweep.inLine(60_000L, 20_000L, -1L))
        assertFalse(LyricSweep.inLine(10_000L, 20_000L, -1L))
        assertTrue(LyricSweep.inLine(20_000L, 20_000L, -1L))
        // 終わりが開始と同じ（＝長さ0で不明扱い）なら、開始以降すべてを行の中とする。
        assertTrue(LyricSweep.inLine(60_000L, 20_000L, 20_000L))
    }

    @Test
    fun `行の外の位置では1文字も歌っていないことになる（暗い色の条件）`() {
        // 2:38 の位置を行に与えると歌った文字が進む（＝明るい部分が出る）。
        val words = WordHighlight.charLevelWords(
            listOf(word(152_647, 152_945, "You"), word(155_835, 161_425, "仮の歌詞をつなぎあわせて"))
        )
        val text = WordHighlight.joinedText(words)
        val inside = LyricSweep.resolvePosition(158_400L, 158_300L, 152_647L, 161_425L)
        assertTrue("行の中なら色が進む", LyricSweep.revealedChars(text, words, inside) > 0f)
        assertEquals("行の外なら0", 0f, LyricSweep.revealedChars(text, words, 0L), 0.001f)
    }
}
