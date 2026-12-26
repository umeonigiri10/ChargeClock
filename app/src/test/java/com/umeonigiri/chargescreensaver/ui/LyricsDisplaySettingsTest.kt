package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.data.LyricsDisplayMode
import com.umeonigiri.chargescreensaver.data.LyricsFontSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.4.6: 「歌詞の表示設定」の表示モードとクレジットの判定。
 *
 *  - 1行だけ：タップしても前後の行は出さない
 *  - タップで前後：従来どおり、タップ状態に従う
 *  - 常に前後：タップ状態にかかわらず前後の行を出す
 */
class LyricsDisplaySettingsTest {

    private val current = LyricsMetrics.CURRENT_MIN_ROW_HEIGHT.value
    private val neighbor = LyricsMetrics.NEIGHBOR_ROW_HEIGHT.value

    @Test
    fun `1行だけは展開状態でも前後の行を出さない`() {
        val mode = LyricsDisplayMode.SINGLE_LINE
        assertFalse(LyricsSlots.layoutExpanded(mode, userExpanded = true))
        assertFalse(LyricsSlots.showPreviousRow(mode, userExpanded = true, hasPrevious = true))
        assertFalse(LyricsSlots.showNextRow(mode, userExpanded = true, hasNext = true))
        assertEquals(
            current,
            LyricsSlots.panelHeightDp(mode, true, true, true, current),
            0f
        )
    }

    @Test
    fun `1行だけはタップで切り替えない`() {
        assertFalse(LyricsSlots.tapTogglesExpansion(LyricsDisplayMode.SINGLE_LINE))
    }

    @Test
    fun `常に前後はタップしていなくても前後の行を出す`() {
        val mode = LyricsDisplayMode.ALWAYS_MULTI
        assertTrue(LyricsSlots.layoutExpanded(mode, userExpanded = false))
        assertTrue(LyricsSlots.showPreviousRow(mode, userExpanded = false, hasPrevious = true))
        assertTrue(LyricsSlots.showNextRow(mode, userExpanded = false, hasNext = true))
        assertEquals(
            current + neighbor * 2f,
            LyricsSlots.panelHeightDp(mode, false, true, true, current),
            0f
        )
        assertFalse(LyricsSlots.tapTogglesExpansion(mode))
    }

    @Test
    fun `常に前後でも前後の行が無ければ描かない`() {
        val mode = LyricsDisplayMode.ALWAYS_MULTI
        // 前奏：前の歌詞が無い
        assertFalse(LyricsSlots.showPreviousRow(mode, false, hasPrevious = false))
        assertEquals(
            current + neighbor,
            LyricsSlots.panelHeightDp(mode, false, hasPrevious = false, hasNext = true, mainHeightDp = current),
            0f
        )
    }

    @Test
    fun `タップで前後は従来どおりタップ状態に従う`() {
        val mode = LyricsDisplayMode.EXPAND_ON_TAP
        assertFalse(LyricsSlots.layoutExpanded(mode, userExpanded = false))
        assertTrue(LyricsSlots.layoutExpanded(mode, userExpanded = true))
        assertTrue(LyricsSlots.showPreviousRow(mode, true, hasPrevious = true))
        assertFalse(LyricsSlots.showPreviousRow(mode, false, hasPrevious = true))
        assertTrue(LyricsSlots.tapTogglesExpansion(mode))
    }

    @Test
    fun `文字サイズが大きいほど行の高さも高くなる`() {
        val small = LyricsMetrics.currentRowMinHeight(LyricsFontSize.SMALL).value
        val medium = LyricsMetrics.currentRowMinHeight(LyricsFontSize.MEDIUM).value
        val large = LyricsMetrics.currentRowMinHeight(LyricsFontSize.LARGE).value
        assertTrue(small < medium)
        assertTrue(medium < large)
        assertTrue(LyricsMetrics.neighborRowHeight(LyricsFontSize.SMALL).value <
            LyricsMetrics.neighborRowHeight(LyricsFontSize.LARGE).value)
    }

    @Test
    fun `v2_3_17_提供元クレジットは歌詞がONなら常に出る`() {
        assertTrue(LyricsAttribution.isVisible(showLyrics = true, showAttribution = true))
        assertFalse(LyricsAttribution.isVisible(showLyrics = false, showAttribution = true))
        // v2.3.17: 提供元表記は必須表示。古い設定が OFF でも、歌詞が ON なら出す。
        assertTrue(LyricsAttribution.isVisible(showLyrics = true, showAttribution = false))
        assertFalse(LyricsAttribution.isVisible(showLyrics = false, showAttribution = false))
    }

    @Test
    fun `クレジットの文言はLRCLIBを指している`() {
        assertEquals("Lyrics by LRCLIB", LyricsAttribution.LABEL)
        assertTrue(LyricsAttribution.LABEL.contains(LyricsAttribution.SOURCE_NAME))
        assertEquals("https://lrclib.net", LyricsAttribution.SOURCE_URL)
        assertEquals("LRCLIB (lrclib.net)", LyricsAttribution.SOURCE_LABEL)
        // 歌詞より小さく、控えめな濃さ
        assertTrue(LyricsAttribution.FONT_SIZE_SP in 9.0f..10.0f)
        assertTrue(LyricsAttribution.ALPHA > 0f && LyricsAttribution.ALPHA < 1f)
    }
}
