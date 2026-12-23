package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.lyrics.LyricLine
import com.umeonigiri.chargescreensaver.lyrics.LyricWindow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.3.7: 前奏の「・・・」が、歌詞を展開したときと非展開でズレないこと。
 *
 * v1.3.6 までは展開時に前後の行を必ず描いていたため、前の歌詞が無い前奏でも
 * 空文字の行が [LyricsMetrics.NEIGHBOR_ROW_HEIGHT] ぶん確保され、
 * 「・・・」が1行ぶん下にズレていた（実機スクリーンショットで確認）。
 * 行があるときだけ描くことで、いちばん上の行の上端をそろえる。
 */
class LyricsSlotsTest {

    private val neighbor = LyricsMetrics.NEIGHBOR_ROW_HEIGHT.value
    private val current = LyricsMetrics.CURRENT_MIN_ROW_HEIGHT.value

    /** 前奏：まだどの歌詞にも入っていない（前の歌詞なし・次の歌詞あり）。 */
    private fun introWindow() = LyricWindow(
        index = -1,
        previous = null,
        current = null,
        next = LyricLine(4_500L, "Everything reflects the darkness"),
        isInterlude = true,
        interludeStartMs = 0L,
        interludeEndMs = 4_500L
    )

    /** 曲の終わり：最後の歌詞（次なし・前あり）。 */
    private fun outroWindow() = LyricWindow(
        index = 2,
        previous = LyricLine(1_000L, "前の歌詞"),
        current = LyricLine(5_000L, "最後の歌詞"),
        next = null
    )

    /** ふつうの曲中：前も次もある。 */
    private fun middleWindow() = LyricWindow(
        index = 1,
        previous = LyricLine(1_000L, "前の歌詞"),
        current = LyricLine(5_000L, "いまの歌詞"),
        next = LyricLine(9_000L, "次の歌詞")
    )

    @Test
    fun `前奏では展開しても上の行を描かない`() {
        val window = introWindow()
        assertFalse(LyricsSlots.showPreviousRow(expanded = true, hasPrevious = window.previous != null))
        assertEquals(0f, LyricsSlots.previousRowHeightDp(true, window.previous != null), 0f)
    }

    @Test
    fun `前奏の「・・・」の上端は展開と非展開で同じ`() {
        val window = introWindow()
        val compact = LyricsSlots.mainRowTopOffsetDp(expanded = false, hasPrevious = window.previous != null)
        val expanded = LyricsSlots.mainRowTopOffsetDp(expanded = true, hasPrevious = window.previous != null)
        assertEquals(0f, compact, 0f)
        assertEquals(0f, expanded, 0f)
        assertEquals(compact, expanded, 0f)
    }

    @Test
    fun `展開した前奏では次の歌詞が「・・・」の下に出る`() {
        val window = introWindow()
        assertTrue(LyricsSlots.showNextRow(expanded = true, hasNext = window.next != null))
        assertEquals(neighbor, LyricsSlots.nextRowHeightDp(true, window.next != null), 0f)
        // パネルの高さ＝「・・・」＋次の歌詞1行（v1.3.6 は上の空行のせいで +1行）
        assertEquals(
            current + neighbor,
            LyricsSlots.panelHeightDp(
                expanded = true,
                hasPrevious = window.previous != null,
                hasNext = window.next != null,
                mainHeightDp = current
            ),
            0f
        )
    }

    @Test
    fun `非展開の前奏は「・・・」の1行だけ`() {
        val window = introWindow()
        assertFalse(LyricsSlots.showPreviousRow(false, window.previous != null))
        assertFalse(LyricsSlots.showNextRow(false, window.next != null))
        assertEquals(
            current,
            LyricsSlots.panelHeightDp(
                expanded = false,
                hasPrevious = window.previous != null,
                hasNext = window.next != null,
                mainHeightDp = current
            ),
            0f
        )
    }

    @Test
    fun `曲の終わりは展開しても下の行を描かず現在行の位置が変わらない`() {
        val window = outroWindow()
        assertFalse(LyricsSlots.showNextRow(expanded = true, hasNext = window.next != null))
        assertEquals(0f, LyricsSlots.nextRowHeightDp(true, window.next != null), 0f)
        // 前の行はあるので、展開すると現在行は前の行1行ぶん下がる（v1.3.6 と同じ）
        assertEquals(0f, LyricsSlots.mainRowTopOffsetDp(false, true), 0f)
        assertEquals(neighbor, LyricsSlots.mainRowTopOffsetDp(true, true), 0f)
        // ただし下の空行はもう確保しない（v1.3.6 は current + 2行ぶんあった）
        assertEquals(current + neighbor, LyricsSlots.panelHeightDp(true, true, false, current), 0f)
    }

    @Test
    fun `曲中では展開時に前後1行ずつ足される`() {
        val window = middleWindow()
        assertTrue(LyricsSlots.showPreviousRow(true, window.previous != null))
        assertTrue(LyricsSlots.showNextRow(true, window.next != null))
        assertEquals(neighbor, LyricsSlots.mainRowTopOffsetDp(true, true), 0f)
        assertEquals(current + neighbor * 2f, LyricsSlots.panelHeightDp(true, true, true, current), 0f)
        // 非展開は現在行だけ（今までどおり）
        assertEquals(current, LyricsSlots.panelHeightDp(false, true, true, current), 0f)
    }

    @Test
    fun `前の行が無い最初の歌詞でも展開と非展開で現在行の上端がそろう`() {
        assertEquals(
            LyricsSlots.mainRowTopOffsetDp(false, false),
            LyricsSlots.mainRowTopOffsetDp(true, false),
            0f
        )
    }
}
