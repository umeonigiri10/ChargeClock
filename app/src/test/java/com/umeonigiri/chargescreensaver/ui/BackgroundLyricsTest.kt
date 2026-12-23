package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.lyrics.LyricLine
import com.umeonigiri.chargescreensaver.lyrics.LyricRole
import com.umeonigiri.chargescreensaver.lyrics.WordTiming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.9.12: 背景ボーカル（コーラス）を、メインの歌詞の下に小さく出すための決まりごと。
 *
 * 依頼書 §2「LyricsController.kt等でメイン歌詞の下に小さく表示。画面サイズ・長文・
 * 複数行・重なりも考慮」「背景ボーカルを独立したタイミングで同期」。
 *
 * 確かめること:
 *  - 背景ボーカルのある行だけ、下に出す区間を返す（無い行・背景の行自身は空）。
 *  - 空文字の区間は出さない。多すぎるときは [BackgroundLyrics.MAX_ROWS] 件まで。
 *  - 文字は本文より小さく、色は控えめ（メインの歌詞を押し出さない）。
 *  - 区間ごとに自分のタイミングで塗れる（単語の進行率が独立している）。
 */
class BackgroundLyricsTest {

    private fun bg(text: String, start: Long, end: Long, words: List<WordTiming> = emptyList()) =
        LyricLine(timeMs = start, text = text, endMs = end, words = words, role = LyricRole.BACKGROUND)

    private fun main(vararg background: LyricLine) = LyricLine(
        timeMs = 10_000L,
        text = "メインの歌詞",
        endMs = 14_000L,
        words = listOf(WordTiming(10_000L, 14_000L, "メインの歌詞")),
        background = background.toList()
    )

    @Test
    fun `returns the background segments of a main line`() {
        val line = main(bg("（ハモリ）", 11_000L, 12_000L))
        val segments = BackgroundLyrics.segments(line)
        assertEquals(1, segments.size)
        assertEquals("（ハモリ）", segments.single().text)
        assertTrue(BackgroundLyrics.hasSegments(line))
    }

    @Test
    fun `returns nothing for lines without background vocals`() {
        val line = main()
        assertTrue(BackgroundLyrics.segments(line).isEmpty())
        assertFalse(BackgroundLyrics.hasSegments(line))
        assertTrue(BackgroundLyrics.segments(null).isEmpty())
    }

    @Test
    fun `never shows a background line as its own row`() {
        // 背景ボーカルの行自身を「下に出す区間」として扱わない（無限に入れ子にしない）。
        val backgroundLine = bg("（ハモリ）", 11_000L, 12_000L)
        assertTrue(BackgroundLyrics.segments(backgroundLine).isEmpty())
    }

    @Test
    fun `skips blank segments and keeps at most the maximum rows`() {
        val line = main(
            bg("  ", 10_100L, 10_200L),
            bg("いち", 10_300L, 10_500L),
            bg("に", 10_600L, 10_800L),
            bg("さん", 10_900L, 11_000L)
        )
        val segments = BackgroundLyrics.segments(line)
        assertEquals(BackgroundLyrics.MAX_ROWS, segments.size)
        assertEquals("いち", segments[0].text)
        assertEquals("に", segments[1].text)
        assertEquals(2, BackgroundLyrics.MAX_ROWS)
    }

    @Test
    fun `draws background vocals smaller and dimmer than the main line`() {
        assertEquals(11f * BackgroundLyrics.FONT_SCALE, BackgroundLyrics.fontSizeSp(11f), 0.001f)
        assertTrue("メインより小さい", BackgroundLyrics.fontSizeSp(11f) < 11f)
        assertEquals(18f * BackgroundLyrics.FONT_SCALE, BackgroundLyrics.rowHeightDp(18f), 0.001f)
        // 0 や異常値でも崩れない。
        assertEquals(0f, BackgroundLyrics.fontSizeSp(0f), 0.001f)
        assertEquals(0f, BackgroundLyrics.rowHeightDp(0f), 0.001f)
        assertEquals(Float.NaN, BackgroundLyrics.fontSizeSp(Float.NaN), 0f)
    }

    @Test
    fun `background words keep their own timing`() {
        // メインの行の途中から歌われる背景ボーカル。単語の進行率は区間の時刻で決まる。
        val bgLine = bg(
            "(We bring the light)",
            11_000L,
            13_000L,
            words = listOf(
                WordTiming(11_000L, 12_000L, "(We "),
                WordTiming(12_000L, 13_000L, "bring the light)")
            )
        )
        val line = main(bgLine)
        val segment = BackgroundLyrics.segments(line).single()
        assertEquals(11_000L, segment.words.first().startMs)
        assertEquals(13_000L, segment.words.last().endMs)
        // 11秒の時点では背景ボーカルは歌い始めたばかり（メインの行は既に半分以上）。
        val mainProgress = com.umeonigiri.chargescreensaver.lyrics.WordHighlight.progressAt(
            line.words.first(),
            11_000L
        )
        val bgProgress = com.umeonigiri.chargescreensaver.lyrics.WordHighlight.progressAt(
            segment.words.first(),
            11_000L
        )
        assertTrue("メインは進んでいる", mainProgress > bgProgress)
        assertEquals(0f, bgProgress, 0.001f)
        // 区間が終われば背景ボーカルは歌い終わっている。
        assertEquals(
            1f,
            com.umeonigiri.chargescreensaver.lyrics.WordHighlight.progressAt(segment.words.last(), 13_500L),
            0.001f
        )
    }
}
