package com.umeonigiri.chargescreensaver.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {

    @Test
    fun `parses centisecond timestamps in order`() {
        val lines = LrcParser.parse(
            """
            [00:12.34]最初の行
            [00:15.00]二番目の行
            """.trimIndent()
        )
        assertEquals(2, lines.size)
        assertEquals(12_340L, lines[0].timeMs)
        assertEquals("最初の行", lines[0].text)
        assertEquals(15_000L, lines[1].timeMs)
        assertEquals("二番目の行", lines[1].text)
    }

    @Test
    fun `treats one digit as tenths and three digits as milliseconds`() {
        val lines = LrcParser.parse("[00:01.5]A\n[00:02.345]B\n[00:03]C")
        assertEquals(1_500L, lines[0].timeMs)
        assertEquals(2_345L, lines[1].timeMs)
        assertEquals(3_000L, lines[2].timeMs)
    }

    @Test
    fun `expands multiple timestamps on one line`() {
        val lines = LrcParser.parse("[00:10.00][01:20.50]サビ")
        assertEquals(2, lines.size)
        assertEquals(10_000L, lines[0].timeMs)
        assertEquals(80_500L, lines[1].timeMs)
        assertEquals("サビ", lines[0].text)
        assertEquals("サビ", lines[1].text)
    }

    @Test
    fun `keeps empty lyric lines as interludes and still skips metadata tags`() {
        val lines = LrcParser.parse(
            """
            [ar:テストバンド]
            [ti:テスト曲]
            [00:05.00]
            [00:06.00]   
            [00:07.00]歌詞
            """.trimIndent()
        )
        // v1.3.2: 本文が空のタイムスタンプ行は間奏として残す（メタデータ行は従来どおり無視）
        assertEquals(3, lines.size)
        assertEquals(5_000L, lines[0].timeMs)
        assertTrue(lines[0].isInterlude)
        assertEquals(6_000L, lines[1].timeMs)
        assertTrue(lines[1].isInterlude)
        assertEquals(7_000L, lines[2].timeMs)
        assertEquals("歌詞", lines[2].text)
    }

    @Test
    fun `interlude line is shown as a gap with the surrounding lyrics`() {
        val lines = LrcParser.parse("[00:10.00]A\n[00:15.00]\n[00:25.00]B")
        assertEquals(3, lines.size)
        assertTrue(lines[1].isInterlude)

        val window = LyricWindow.at(lines, 16_000L)
        assertEquals(1, window.index)
        assertTrue(window.isInterlude)
        assertNull(window.current)
        // 間奏の間は、直前の歌詞ではなく次に歌う歌詞をうすく見せる
        assertNull(window.previous)
        assertEquals("B", window.next?.text)
    }

    @Test
    fun `lyric after an interlude exposes the skipped text as previous`() {
        val lines = LrcParser.parse("[00:10.00]A\n[00:15.00]\n[00:25.00]B")
        val window = LyricWindow.at(lines, 26_000L)
        assertEquals(2, window.index)
        assertEquals("A", window.previous?.text)
        assertEquals("B", window.current?.text)
        assertNull(window.next)
        assertTrue(!window.isInterlude)
    }

    @Test
    fun `gap without an empty line is not an interlude when the lyric end is unknown`() {
        // v1.9.19: 行同期の LRC は歌い終わりが分からない。開始時刻で代用して「長い空白」と
        //   みなすと、短い間奏にも「・・・」が出る（依頼の10秒開始・16秒終了・19秒次のケース）。
        val lines = LrcParser.parse("[00:10.00]A\n[00:30.00]B")

        for (position in longArrayOf(10_000L, 16_000L, 20_000L, 29_900L)) {
            val window = LyricWindow.at(lines, position)
            assertEquals("position=$position", "A", window.current?.text)
            assertFalse("position=$position", window.isInterlude)
        }

        // 次の行が来たら歌詞へ戻る
        assertEquals("B", LyricWindow.at(lines, 31_000L).current?.text)
    }

    @Test
    fun `short gap is never treated as an interlude`() {
        val lines = LrcParser.parse("[00:10.00]A\n[00:17.00]B")
        for (position in longArrayOf(10_000L, 14_000L, 16_900L)) {
            val window = LyricWindow.at(lines, position)
            assertFalse("position=$position", window.isInterlude)
            assertEquals("A", window.current?.text)
        }
    }

    @Test
    fun `known lyric end decides whether the gap is an interlude`() {
        // v1.9.19: 終了時刻が分かる歌詞（TTML / YRC / Lyricsfile）は、その終わりから次の頭までで数える。
        fun line(startMs: Long, endMs: Long, text: String) = LyricLine(startMs, text, endMs = endMs)

        // 依頼の表: 2秒・4秒・4.9秒は出さない。終了16秒の歌詞に対して 18秒（2秒）と 20.9秒（4.9秒）
        val two = listOf(line(10_000L, 16_000L, "A"), line(18_000L, 22_000L, "B"))
        val four = listOf(line(10_000L, 16_000L, "A"), line(20_000L, 24_000L, "B"))
        val fourNine = listOf(line(10_000L, 16_000L, "A"), line(20_900L, 24_900L, "B"))
        for (lines in listOf(two, four, fourNine)) {
            for (position in longArrayOf(17_000L, 19_000L, 20_500L)) {
                assertFalse("position=$position", LyricWindow.at(lines, position).isInterlude)
            }
        }

        // 5秒は出す（歌い終わりから次の歌詞の頭まで）
        val five = listOf(line(10_000L, 16_000L, "A"), line(21_000L, 25_000L, "B"))
        assertFalse(LyricWindow.at(five, 15_000L).isInterlude)
        assertEquals("A", LyricWindow.at(five, 15_000L).current?.text)
        val fiveDots = LyricWindow.at(five, 17_000L)
        assertTrue(fiveDots.isInterlude)
        assertEquals(16_000L, fiveDots.interludeStartMs)
        assertEquals(21_000L, fiveDots.interludeEndMs)
        // 次の歌詞が始まったら必ず終わる
        assertEquals("B", LyricWindow.at(five, 21_000L).current?.text)
        assertFalse(LyricWindow.at(five, 21_000L).isInterlude)

        // 8秒も出す
        val eight = listOf(line(10_000L, 16_000L, "A"), line(24_000L, 28_000L, "B"))
        val eightDots = LyricWindow.at(eight, 20_000L)
        assertTrue(eightDots.isInterlude)
        assertEquals(16_000L, eightDots.interludeStartMs)
        assertEquals(24_000L, eightDots.interludeEndMs)
    }

    @Test
    fun `interlude start comes from the real end or the empty line marker`() {
        // v1.9.19: 終了時刻が無い LRC は、空行の時刻を「ここから間奏」の印にする。
        val prev = LyricLine(10_000L, "A")
        assertEquals(16_000L, LyricInterlude.interludeStartMs(prev, markerMs = 16_000L))
        // 空行が前の歌詞と同時刻なら、何も言っていないのと同じ＝分からない
        assertEquals(
            LyricInterlude.UNKNOWN_MS,
            LyricInterlude.interludeStartMs(prev, markerMs = 10_000L)
        )
        assertEquals(LyricInterlude.UNKNOWN_MS, LyricInterlude.interludeStartMs(prev))
        // 終了時刻があればそちらを優先する
        val ended = LyricLine(10_000L, "A", endMs = 14_000L)
        assertEquals(14_000L, LyricInterlude.interludeStartMs(ended, markerMs = 16_000L))
    }

    @Test
    fun `long intro before the first line is an interlude`() {
        val lines = LrcParser.parse("[00:12.00]A\n[00:20.00]B")
        val intro = LyricWindow.at(lines, 1_000L)
        assertEquals(-1, intro.index)
        assertTrue(intro.isInterlude)
        assertNull(intro.current)
        assertEquals("A", intro.next?.text)

        // 最初の歌詞がすぐ始まる曲では「・・・」を出さない
        val quickStart = LyricWindow.at(LrcParser.parse("[00:01.00]A"), 0L)
        assertFalse(quickStart.isInterlude)
    }

    @Test
    fun `window at a text line skips interlude lines for the neighbours`() {
        val lines = LrcParser.parse("[00:10.00]A\n[00:20.00]\n[00:21.00]\n[00:22.00]B")
        val window = LyricWindow.at(lines, 12_000L)
        assertEquals("A", window.current?.text)
        // A より後ろの次の歌詞は、間奏2行を飛ばした B
        assertEquals("B", window.next?.text)
        assertNull(window.previous)
    }

    @Test
    fun `applies offset to every line`() {
        val lines = LrcParser.parse("[offset:+500]\n[00:10.00]歌詞")
        assertEquals(10_500L, lines[0].timeMs)

        val negative = LrcParser.parse("[offset:-250]\n[00:10.00]歌詞")
        assertEquals(9_750L, negative[0].timeMs)
    }

    @Test
    fun `does not go below zero when offset is negative`() {
        val lines = LrcParser.parse("[offset:-5000]\n[00:01.00]歌詞")
        assertEquals(0L, lines[0].timeMs)
    }

    @Test
    fun `sorts out of order lines and drops exact duplicates`() {
        val lines = LrcParser.parse(
            """
            [00:30.00]あと
            [00:10.00]さき
            [00:10.00]さき
            """.trimIndent()
        )
        assertEquals(listOf(10_000L, 30_000L), lines.map { it.timeMs })
        assertEquals(2, lines.size)
    }

    @Test
    fun `returns empty list for blank or non lrc text`() {
        assertTrue(LrcParser.parse(null).isEmpty())
        assertTrue(LrcParser.parse("").isEmpty())
        assertTrue(LrcParser.parse("タイムスタンプのない普通の歌詞").isEmpty())
    }

    @Test
    fun `current index is minus one before the first line`() {
        val lines = LrcParser.parse("[00:10.00]A\n[00:20.00]B")
        assertEquals(-1, LrcParser.currentIndex(lines, 0L))
        assertEquals(-1, LrcParser.currentIndex(lines, 9_999L))
    }

    @Test
    fun `current index picks the last line at or before the position`() {
        val lines = LrcParser.parse("[00:10.00]A\n[00:20.00]B\n[00:30.00]C")
        assertEquals(0, LrcParser.currentIndex(lines, 10_000L))
        assertEquals(0, LrcParser.currentIndex(lines, 19_999L))
        assertEquals(1, LrcParser.currentIndex(lines, 20_000L))
        assertEquals(2, LrcParser.currentIndex(lines, 999_999L))
        assertEquals(-1, LrcParser.currentIndex(emptyList(), 5_000L))
    }

    @Test
    fun `window exposes previous current and next lines`() {
        val lines = LrcParser.parse("[00:10.00]A\n[00:20.00]B\n[00:30.00]C")
        val window = LyricWindow.at(lines, 21_000L)
        assertEquals(1, window.index)
        assertEquals("A", window.previous?.text)
        assertEquals("B", window.current?.text)
        assertEquals("C", window.next?.text)
    }

    @Test
    fun `window before the first line has no current line`() {
        val lines = LrcParser.parse("[00:10.00]A")
        val window = LyricWindow.at(lines, 3_000L)
        assertEquals(-1, window.index)
        assertNull(window.current)
        assertEquals("A", window.next?.text)
        assertNull(window.previous)
    }

    // ---- v1.3.3: 間奏の区間（・・・を左から濃くしていくための時刻） -----------------

    @Test
    fun `intro interlude runs from the start to the first lyric`() {
        val lines = LrcParser.parse("[00:12.00]A\n[00:20.00]B")
        val intro = LyricWindow.at(lines, 3_000L)
        assertTrue(intro.isInterlude)
        assertEquals(0L, intro.interludeStartMs)
        assertEquals(12_000L, intro.interludeEndMs)

        // 進捗は 3秒 / 12秒 = 0.25
        assertEquals(0.25f, LyricInterlude.progress(3_000L, intro.interludeStartMs, intro.interludeEndMs)!!, 0.0001f)
    }

    @Test
    fun `empty line interlude runs from its timestamp to the next lyric`() {
        val lines = LrcParser.parse("[00:10.00]A\n[00:15.00]\n[00:25.00]B")
        val window = LyricWindow.at(lines, 20_000L)
        assertTrue(window.isInterlude)
        assertEquals(15_000L, window.interludeStartMs)
        assertEquals(25_000L, window.interludeEndMs)
        assertEquals(0.5f, LyricInterlude.progress(20_000L, 15_000L, 25_000L)!!, 0.0001f)
    }

    @Test
    fun `the last interlude falls back to the song duration`() {
        val lines = LrcParser.parse("[00:10.00]A\n[00:15.00]")
        val withDuration = LyricWindow.at(lines, 20_000L, durationMs = 30_000L)
        assertTrue(withDuration.isInterlude)
        assertEquals(15_000L, withDuration.interludeStartMs)
        assertEquals(30_000L, withDuration.interludeEndMs)

        // 曲の長さが分からなければ間奏の長さも分からない（v1.9.19: 誤表示しないため出さない）
        val withoutDuration = LyricWindow.at(lines, 20_000L)
        assertFalse(withoutDuration.isInterlude)
        assertEquals("A", withoutDuration.current?.text)
    }

    @Test
    fun `empty line marker does not show dots before the real lyric end`() {
        // v1.9.20: 空行の時刻（20秒）が直前の歌詞の実際の歌い終わり（22秒）より前にある曲。
        //   20〜22秒のあいだはまだ歌っているので、直前の歌詞を出したままにする。
        val lines = listOf(
            LyricLine(10_000L, "A", endMs = 22_000L),
            LyricLine(20_000L, ""),
            LyricLine(30_000L, "B", endMs = 34_000L)
        )
        for (position in longArrayOf(20_000L, 20_500L, 21_999L)) {
            val window = LyricWindow.at(lines, position)
            assertFalse("position=$position", window.isInterlude)
            assertEquals("position=$position", "A", window.current?.text)
        }
        // 実際の歌い終わりに達したら「・・・」にする
        val dots = LyricWindow.at(lines, 22_000L)
        assertTrue(dots.isInterlude)
        assertEquals(22_000L, dots.interludeStartMs)
        assertEquals(30_000L, dots.interludeEndMs)
    }

    @Test
    fun `interlude starts at the real lyric end`() {
        val lines = listOf(
            LyricLine(10_000L, "A", endMs = 16_000L),
            LyricLine(30_000L, "B", endMs = 34_000L)
        )
        val window = LyricWindow.at(lines, 20_000L)
        assertTrue(window.isInterlude)
        assertEquals(16_000L, window.interludeStartMs)
        assertEquals(30_000L, window.interludeEndMs)
    }

    @Test
    fun `consecutive interlude lines are one interlude`() {
        val lines = LrcParser.parse("[00:10.00]A\n[00:20.00]\n[00:21.00]\n[00:30.00]B")
        val window = LyricWindow.at(lines, 25_000L)
        assertTrue(window.isInterlude)
        // 3行目の空行でも、間奏の始まりは最初の空行（20秒）のまま
        assertEquals(20_000L, window.interludeStartMs)
        assertEquals(30_000L, window.interludeEndMs)
        // 20秒〜30秒のうち25秒なので、進捗は半分
        assertEquals(0.5f, LyricInterlude.progress(25_000L, 20_000L, 30_000L)!!, 0.0001f)
    }

    @Test
    fun `interlude progress is clamped and undefined outside a real range`() {
        assertEquals(0f, LyricInterlude.progress(0L, 10_000L, 20_000L)!!, 0.0001f)
        assertEquals(1f, LyricInterlude.progress(99_000L, 10_000L, 20_000L)!!, 0.0001f)
        assertNull(LyricInterlude.progress(15_000L, 10_000L, 10_000L))
        assertNull(LyricInterlude.progress(15_000L, 20_000L, 10_000L))
        assertNull(LyricInterlude.progress(15_000L, -1L, 20_000L))
    }
}
