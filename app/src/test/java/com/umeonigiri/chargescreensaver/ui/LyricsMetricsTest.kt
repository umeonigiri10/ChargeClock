package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.data.LyricsFontSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.3.1: 歌詞パネルの寸法。
 *
 * 実機で現在行の末尾が「…」で切れていたため、文字を少し小さくし、左右の余白を詰め、
 * 折り返しで全文が読めるようにしたことを確かめる。
 * v2.3.7: 2行に収まらない歌詞を3行まで表示する（CURRENT_MAX_LINES = 3）。
 */
class LyricsMetricsTest {

    /**
     * AQUOS R10（360dp幅）で、画面の左右余白24dpを引いたパネル幅から、
     * 行の箱の左右の余白（v1.6.11 で追加）を引いた「文字が入る幅」。
     */
    private val panelWidthDp = 360f - 24f * 2f + LyricsMetrics.SIDE_EXTRA_WIDTH_DP -
        LyricRowFit.SIDE_GUTTER_DP * 2f

    @Test
    fun `現在行は15spで前後行は11sp`() {
        assertEquals(15f, LyricsMetrics.CURRENT_FONT_SIZE_SP, 0f)
        assertEquals(11f, LyricsMetrics.NEIGHBOR_FONT_SIZE_SP, 0f)
        // v1.3.0 の 18sp より小さい（同じ幅でより多くの文字が入る）
        assertTrue(LyricsMetrics.CURRENT_FONT_SIZE_SP < 18f)
        assertTrue(LyricsMetrics.NEIGHBOR_FONT_SIZE_SP < 12f)
    }

    @Test
    fun `現在行は3行まで折り返し前後行は1行`() {
        // v2.3.7: 依頼「あと2行で収まってない歌詞があるからその場合は3行でも表示していいよ」
        assertEquals(3, LyricsMetrics.CURRENT_MAX_LINES)
        assertEquals(1, LyricsMetrics.NEIGHBOR_MAX_LINES)
    }

    @Test
    fun `1行の文字数が増えて省略されにくくなる`() {
        // 文字が入る幅 300dp ÷ 15sp ≒ 20文字／行、3行で60文字まで読める
        // （v1.6.11 で端の文字が切れないよう左右に余白を取ったぶん、v1.3.1 の22文字から減った）
        assertEquals(20, LyricsMetrics.charsPerLine(panelWidthDp))
        assertEquals(60, LyricsMetrics.visibleChars(panelWidthDp))
        // v1.3.0 相当（18sp・1行）は16文字で切れていた
        assertEquals(16, LyricsMetrics.charsPerLine(panelWidthDp, 18f))
        // v1.3.0 の 18文字より多い（折り返せば十分読める）
        assertTrue(LyricsMetrics.visibleChars(panelWidthDp) >= 60)
    }

    @Test
    fun `実機で切れていた行が2行に収まる`() {
        // スクリーンショットで「…」になっていた行（26文字）まで読める
        val line = "「太宰読んでる？太宰そうそう私みたいな」"
        assertTrue(line.length >= 20)
        assertTrue(
            "line=${line.length} visible=${LyricsMetrics.visibleChars(panelWidthDp)}",
            line.length <= LyricsMetrics.visibleChars(panelWidthDp)
        )
    }

    @Test
    fun `行数が増えるときだけ行の高さが伸びる`() {
        // 1行のときは最小の高さのまま（普通の歌詞の間隔を広げない）
        assertEquals(LyricsMetrics.CURRENT_MIN_ROW_HEIGHT.value, LyricsMetrics.currentRowHeightDp(1), 0f)
        assertEquals(
            LyricsMetrics.CURRENT_LINE_HEIGHT_SP * 2f,
            LyricsMetrics.currentRowHeightDp(2),
            0f
        )
        // v2.3.7: 3行のときは行間×3まで伸びる
        assertEquals(
            LyricsMetrics.CURRENT_LINE_HEIGHT_SP * 3f,
            LyricsMetrics.currentRowHeightDp(3),
            0f
        )
        assertTrue(LyricsMetrics.currentRowHeightDp(2) > LyricsMetrics.currentRowHeightDp(1))
        assertTrue(LyricsMetrics.currentRowHeightDp(3) > LyricsMetrics.currentRowHeightDp(2))
    }

    @Test
    fun `幅や文字サイズが0のときは0文字`() {
        assertEquals(0, LyricsMetrics.charsPerLine(0f))
        assertEquals(0, LyricsMetrics.charsPerLine(300f, 0f))
        assertEquals(0, LyricsMetrics.visibleChars(0f))
    }

    // ---- 文字サイズ設定（v1.4.6） ------------------------------------------

    @Test
    fun `標準サイズはv1_4_5までの寸法と同じ`() {
        val spec = LyricsMetrics.sizeSpec(LyricsFontSize.MEDIUM)
        assertEquals(15f, spec.currentFontSizeSp, 0f)
        assertEquals(19f, spec.currentLineHeightSp, 0f)
        assertEquals(11f, spec.neighborFontSizeSp, 0f)
        assertEquals(14f, spec.neighborLineHeightSp, 0f)
        // 行の高さも従来の 24dp / 18dp のまま
        assertEquals(24f, LyricsMetrics.currentRowMinHeight(LyricsFontSize.MEDIUM).value, 0f)
        assertEquals(18f, LyricsMetrics.neighborRowHeight(LyricsFontSize.MEDIUM).value, 0f)
    }

    @Test
    fun `小は13sp標準は15sp大は18sp`() {
        assertEquals(13f, LyricsMetrics.currentFontSizeSp(LyricsFontSize.SMALL), 0f)
        assertEquals(15f, LyricsMetrics.currentFontSizeSp(LyricsFontSize.MEDIUM), 0f)
        assertEquals(18f, LyricsMetrics.currentFontSizeSp(LyricsFontSize.LARGE), 0f)
        // 小 < 標準 < 大（文字も行間も）
        assertTrue(LyricsMetrics.currentLineHeightSp(LyricsFontSize.SMALL) <
            LyricsMetrics.currentLineHeightSp(LyricsFontSize.MEDIUM))
        assertTrue(LyricsMetrics.currentLineHeightSp(LyricsFontSize.MEDIUM) <
            LyricsMetrics.currentLineHeightSp(LyricsFontSize.LARGE))
        assertTrue(LyricsMetrics.neighborFontSizeSp(LyricsFontSize.SMALL) <
            LyricsMetrics.neighborFontSizeSp(LyricsFontSize.LARGE))
    }

    @Test
    fun `文字を大きくすると1行に入る文字数が減る`() {
        val small = LyricsMetrics.visibleChars(panelWidthDp, LyricsFontSize.SMALL)
        val medium = LyricsMetrics.visibleChars(panelWidthDp, LyricsFontSize.MEDIUM)
        val large = LyricsMetrics.visibleChars(panelWidthDp, LyricsFontSize.LARGE)
        assertTrue("small=$small medium=$medium", small > medium)
        assertTrue("medium=$medium large=$large", medium > large)
    }

    @Test
    fun `大サイズでも長い行が2行で読める`() {
        val line = "「太宰読んでる？太宰そうそう私みたいな」"
        // 大（18sp）でも2行に折り返せば、実機で切れていた26文字が収まる
        assertTrue(
            "line=${line.length} visible=${LyricsMetrics.visibleChars(panelWidthDp, LyricsFontSize.LARGE)}",
            line.length <= LyricsMetrics.visibleChars(panelWidthDp, LyricsFontSize.LARGE)
        )
    }
}
