package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.3.13: 依頼「ごめん全体が薄くなってるけど、追加で明るくしてる光を無くしてほしいだけ」。
 *
 *  - v2.3.12 で追加した「歌唱終了後に文字色（sungColor）を未歌唱色（dimColor）へ減光する」
 *    処理（`LyricSungFade`）は撤去した。歌い終わった歌詞も歌唱済みの色のまま残す。
 *    （そのためこの振る舞いを確かめていた LyricSungFadeTest も削除した。）
 *  - ロングトーンの追加発光（グロー）は廃止。長さに関わらず glow は常に 0 で光らない。
 *  - 文字の持ち上がり（追加リフト・バネ）は従来どおり動く。
 */
class LyricGlowRemovedTest {

    private val liftPx = 4f
    private val extraPx = 8f

    /** 1,000〜5,000ms の3文字の日本語文節（4秒。v2.3.12 以前なら強く光っていた長さ）。 */
    private fun fourSecSpan(): LyricLongTone.Span =
        LyricLongTone.Span(
            startChar = 0,
            endChar = 3,
            startMs = 1_000L,
            endMs = 5_000L,
            chars = listOf(
                LyricLongTone.CharSpan(0, 1, 1_000L, 2_300L, grapheme = true),
                LyricLongTone.CharSpan(1, 2, 2_300L, 3_600L, grapheme = true),
                LyricLongTone.CharSpan(2, 3, 3_600L, 5_000L, grapheme = true)
            ),
            intensity = 1f
        )

    @Test
    fun `グローの立ち上がりは長さに関わらず常に0`() {
        assertEquals(0f, LyricLongTone.glowStrength(0L), 0f)
        assertEquals(0f, LyricLongTone.glowStrength(1_000L), 0f)
        assertEquals(0f, LyricLongTone.glowStrength(2_999L), 0f)
        assertEquals(0f, LyricLongTone.glowStrength(3_000L), 0f)
        assertEquals(0f, LyricLongTone.glowStrength(5_000L), 0f)
        assertEquals(0f, LyricLongTone.glowStrength(12_000L), 0f)
    }

    @Test
    fun `4秒のロングトーンでも歌唱中と歌唱後ずっとグローは0`() {
        val span = fourSecSpan()
        // 歌唱前・歌唱中・歌唱終了直後・余韻のあとのすべてで、全文字のグローが 0。
        listOf(
            900L,   // 歌唱開始前
            1_050L, // 1文字目の歌い始め
            2_500L, // 歌唱中
            4_500L, // 3文字目の歌唱中
            5_000L, // 歌唱終了
            5_500L, // 歌唱終了後
            8_000L, // 余韻のあと
            12_000L // 次の歌詞へ切り替わったあと
        ).forEach { positionMs ->
            val rises = LyricLongTone.charRises(span, positionMs, liftPx, extraPx, revealedChars = 10f)
            assertEquals("3文字ぶんの rise", 3, rises.size)
            rises.forEach { rise ->
                assertEquals("pos=$positionMs のグローは 0", 0f, rise.glow, 0f)
            }
        }
    }

    @Test
    fun `光らなくても持ち上がりのバネと追加リフトは従来どおり動く`() {
        val span = fourSecSpan()
        val rises = LyricLongTone.charRises(span, 1_500L, liftPx, extraPx, revealedChars = 10f)
        val first = rises.first { 0 in it.chars }
        assertTrue("バネの盛り上がりは正", first.envelope > 0f)
        assertTrue("追加リフトも正", first.extraPx > 0f)
        assertTrue("歌唱前より上へ持ち上がる", first.raisePx > liftPx * LyricRise.riseSpringProgress(0.5f))
        assertEquals("グローだけは 0", 0f, first.glow, 0f)
        // 余韻（歌唱終了 5,000ms より後）でも持ち上がりは残る。
        val tail = LyricLongTone.charRises(span, 6_000L, liftPx, extraPx, revealedChars = 10f)
        assertTrue("歌唱後の余韻でも envelope は残る", tail.any { it.envelope > 0f })
        assertTrue("歌唱後の余韻でもグローは 0", tail.all { it.glow == 0f })
    }
}
