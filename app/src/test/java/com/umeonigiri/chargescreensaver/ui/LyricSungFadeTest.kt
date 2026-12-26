package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.lyrics.WordTiming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * v2.3.12: 歌唱が終わったあと、現在行の明るい色を未歌唱色へ戻す計算の確認。
 *
 * 依頼（2026-12-26 のメール「歌唱終了後も明るいハイライトが残る」）：
 * 最後の単語の終わりを過ぎたら約350ms で未歌唱色へ戻り、一時停止中は進まず、
 * シークで戻れば明るさも戻ること。終了時刻が不明な歌詞は減光しないこと。
 */
class LyricSungFadeTest {

    private fun words(vararg ends: Pair<Long, Long>): List<WordTiming> =
        ends.mapIndexed { index, (start, end) ->
            WordTiming(startMs = start, endMs = end, text = "w$index")
        }

    @Test
    fun `最終単語の終了時刻を歌唱終了時刻にする`() {
        val w = words(1_000L to 1_500L, 1_500L to 2_400L)
        assertEquals(2_400L, LyricSungFade.songEndMs(w, lineStartMs = 900L, lineEndMs = 3_000L))
    }

    @Test
    fun `最終単語の終了時刻が不明なら一つ前の有効な単語の終わりを使う`() {
        val w = words(1_000L to 1_500L, 1_500L to -1L)
        assertEquals(1_500L, LyricSungFade.songEndMs(w, lineStartMs = 900L, lineEndMs = 3_000L))
    }

    @Test
    fun `単語の終了時刻が無ければ有効な行の終わりを使う`() {
        val w = words(1_000L to -1L)
        assertEquals(3_000L, LyricSungFade.songEndMs(w, lineStartMs = 900L, lineEndMs = 3_000L))
    }

    @Test
    fun `単語も行の終わりも不明なら減光しない（null）`() {
        assertNull(LyricSungFade.songEndMs(words(1_000L to -1L), lineStartMs = 900L, lineEndMs = -1L))
        assertNull(LyricSungFade.songEndMs(emptyList(), lineStartMs = 900L, lineEndMs = -1L))
        // 行の終わりが始まりより前（不正）なら使わない
        assertNull(LyricSungFade.songEndMs(emptyList(), lineStartMs = 900L, lineEndMs = 500L))
    }

    @Test
    fun `終了までは0、終了から350msで1、途中はなめらかに進む`() {
        val end = 2_400L
        assertEquals(0f, LyricSungFade.fadeFraction(2_000L, end), 0.0001f)
        assertEquals(0f, LyricSungFade.fadeFraction(end, end), 0.0001f)
        val quarter = LyricSungFade.fadeFraction(end + 87L, end) // 約25%
        val half = LyricSungFade.fadeFraction(end + 175L, end)
        assertEquals(0.5f, half, 0.01f)
        assertEquals(true, quarter > 0f && quarter < half)
        assertEquals(1f, LyricSungFade.fadeFraction(end + 350L, end), 0.0001f)
        assertEquals(1f, LyricSungFade.fadeFraction(end + 5_000L, end), 0.0001f)
    }

    @Test
    fun `シークで終了より前へ戻れば明るさも戻る（0）`() {
        val end = 2_400L
        assertEquals(1f, LyricSungFade.fadeFraction(2_800L, end), 0.0001f)
        assertEquals(0f, LyricSungFade.fadeFraction(2_300L, end), 0.0001f)
    }

    @Test
    fun `終了時刻が不明なら常に0（従来挙動のまま）`() {
        assertEquals(0f, LyricSungFade.fadeFraction(10_000L, null), 0.0001f)
    }
}
