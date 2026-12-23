package com.umeonigiri.chargescreensaver.ui

import androidx.compose.ui.unit.dp
import com.umeonigiri.chargescreensaver.data.LyricsFontSize
import com.umeonigiri.chargescreensaver.lyrics.WordHighlight
import com.umeonigiri.chargescreensaver.lyrics.WordTiming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.6.8: カラオケ方式（単語/文字同期）の歌詞で、色が変わった部分をほんの少し上へ浮かせる。
 *
 * 依頼：「歌詞が同期されるカラオケ方式の場合、色が変わったらほんの少しだけ上に歌詞が移動するようにしてほしい」。
 *
 * ここでは描画に渡す量（[LyricLift]）と、浮き上がりが始まる・進む位置（[LyricSweep]）が
 * 単調で、行の高さに収まることを確かめる。
 *
 * v1.6.9 で描き方が変わり、浮き上がりは [LyricRise] が文字ごとに `0f..1f` で返す進みに
 * 応じて連続的に動く（2枚の層をフェードで入れ替えるのではない）。量そのもの
 * （1.2〜2.0dp）と、色の境目が単調に進むことはここで担保したままにしている。
 */
class LyricLiftTest {

    @Test
    fun `標準の文字サイズでは1点25dp浮く`() {
        // v1.9.32: Apple Music 本家の --am-lyrics-character-rise-peak: -1.25px に合わせた。
        assertEquals(1.25f, LyricLift.liftDp(LyricsMetrics.CURRENT_FONT_SIZE_SP), 0.0001f)
        assertEquals(1.25f, LyricLift.MEDIUM_LIFT_DP, 0.0001f)
    }

    @Test
    fun `文字サイズが大きいほど少しだけ大きく浮く`() {
        val small = LyricLift.liftDp(LyricsMetrics.currentFontSizeSp(LyricsFontSize.SMALL))
        val medium = LyricLift.liftDp(LyricsMetrics.currentFontSizeSp(LyricsFontSize.MEDIUM))
        val large = LyricLift.liftDp(LyricsMetrics.currentFontSizeSp(LyricsFontSize.LARGE))
        assertTrue("小 < 標準", small < medium)
        assertTrue("標準 < 大", medium < large)
        // v1.9.32: 小 約1.08dp / 標準 1.25dp / 大 1.5dp（1.0〜1.5dp の範囲）
        assertEquals(1.0833f, small, 0.001f)
        assertEquals(1.5f, large, 0.001f)
    }

    @Test
    fun `浮き上がりは1dpから1点5dpの間に収まる`() {
        // 「ほんの少しだけ」を超えないこと。極端な文字サイズでも範囲外に出ない。
        listOf(0.5f, 8f, 13f, 15f, 18f, 40f, 100f).forEach { size ->
            val lift = LyricLift.liftDp(size)
            assertTrue("size=$size lift=$lift", lift in LyricLift.MIN_LIFT_DP..LyricLift.MAX_LIFT_DP)
        }
        assertEquals(LyricLift.MIN_LIFT_DP, LyricLift.liftDp(1f), 0.0001f)
        assertEquals(LyricLift.MAX_LIFT_DP, LyricLift.liftDp(100f), 0.0001f)
    }

    @Test
    fun `文字サイズが分からないときは浮かせない`() {
        assertEquals(0f, LyricLift.liftDp(0f), 0.0001f)
        assertEquals(0f, LyricLift.liftDp(-3f), 0.0001f)
    }

    @Test
    fun `浮き上がりは前後行の高さよりずっと小さい`() {
        // 行の箱は動かさないので、浮いた字が前後の行に重なる心配がない。
        val lift = LyricLift.liftDp(LyricsMetrics.currentFontSizeSp(LyricsFontSize.LARGE)).dp
        assertTrue(lift < LyricsMetrics.neighborRowHeight(LyricsFontSize.MEDIUM))
        assertTrue(lift < LyricsMetrics.currentRowMinHeight(LyricsFontSize.MEDIUM))
    }

    @Test
    fun `色が変わる位置は時間とともに進み、行の長さを超えない`() {
        // 浮き上がるのは「色が変わった部分」なので、色の境目（= 浮き上がる境目）が
        // 時間とともに単調に進むことを確かめる。
        val words = WordHighlight.charLevelWords(
            listOf(
                WordTiming(0L, 400L, "光の"),
                WordTiming(400L, 900L, "しずく"),
                WordTiming(900L, 1_400L, " La la")
            )
        )
        val text = WordHighlight.joinedText(words)
        var previousBoundary = -1f
        var position = 0L
        while (position <= 1_600L) {
            val revealed = LyricSweep.revealedChars(text, words, position)
            assertTrue(
                "位置 $position で色の境目が戻った（$previousBoundary → $revealed）",
                revealed >= previousBoundary - 0.0001f
            )
            assertTrue(revealed >= 0f && revealed <= text.length.toFloat() + 0.0001f)
            previousBoundary = revealed
            position += 17L
        }
        assertEquals(text.length.toFloat(), previousBoundary, 0.001f)
    }

    @Test
    fun `歌い終わった単語が続けて浮いたままにならない範囲で計算できる`() {
        // 浮き上がりは「いま色が変わっている部分」に付く。単語が切り替わっても
        // 浮き上がり量そのものは一定（文字サイズだけで決まる）なので、
        // 単語の頭で段差が出たり、行ごとに量がばらついたりしない。
        val sizes = LyricsFontSize.entries.map { LyricsMetrics.currentFontSizeSp(it) }
        val lifts = sizes.map { LyricLift.liftDp(it) }
        assertEquals(lifts, lifts.distinct())
        lifts.zipWithNext().forEach { (a, b) -> assertTrue(a <= b) }
    }
}
