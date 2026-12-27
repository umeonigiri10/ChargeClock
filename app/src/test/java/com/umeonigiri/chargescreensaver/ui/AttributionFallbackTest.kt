package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.data.LyricsAttributionPosition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.3.18 🔴-1: 提供元クレジットの可視フォールバックのテスト。
 *
 * 提供元の表示位置が既定の「音楽の右上（MEDIA_TOP_RIGHT）」でも、音楽ウィジェットが
 * 描画されていないときは歌詞パネルの右上へフォールバックし、クレジットが消えないことを確かめる。
 */
class AttributionFallbackTest {

    @Test
    fun `音楽欄が非表示ならMEDIA_TOP_RIGHTは歌詞パネルの右上にフォールバックする`() {
        assertEquals(
            LyricsAttributionPosition.LYRICS_TOP_RIGHT,
            LyricsAttribution.resolvedPosition(LyricsAttributionPosition.MEDIA_TOP_RIGHT, musicVisible = false)
        )
        assertTrue(LyricsAttribution.showsInPanel(LyricsAttributionPosition.MEDIA_TOP_RIGHT, musicVisible = false))
    }

    @Test
    fun `音楽欄が表示中ならMEDIA_TOP_RIGHTは従来どおり音楽欄に出してパネルには出さない`() {
        assertEquals(
            LyricsAttributionPosition.MEDIA_TOP_RIGHT,
            LyricsAttribution.resolvedPosition(LyricsAttributionPosition.MEDIA_TOP_RIGHT, musicVisible = true)
        )
        assertFalse(LyricsAttribution.showsInPanel(LyricsAttributionPosition.MEDIA_TOP_RIGHT, musicVisible = true))
    }

    @Test
    fun `歌詞パネル側の位置は音楽欄の有無に関係なくそのまま使う`() {
        for (position in listOf(LyricsAttributionPosition.LYRICS_TOP_RIGHT, LyricsAttributionPosition.LYRICS_BOTTOM)) {
            for (musicVisible in listOf(true, false)) {
                assertEquals(position, LyricsAttribution.resolvedPosition(position, musicVisible))
                assertTrue(LyricsAttribution.showsInPanel(position, musicVisible))
            }
        }
    }

    @Test
    fun `提供元クレジットは歌詞表示中は常に必須表示`() {
        assertTrue(LyricsAttribution.isVisible(showLyrics = true, showAttribution = false))
        assertFalse(LyricsAttribution.isVisible(showLyrics = false, showAttribution = true))
    }
}
