package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.lyrics.WordTiming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * v2.3.14: 依頼「歌ってる間の光は欲しい」（v2.3.13 でグローを止めたことへの回答）。
 *
 *  - 歌唱中はロングトーン（3秒以上の文節）のグローが従来どおり光る（v2.3.13 の廃止を撤回）。
 *  - その文節（無ければ行）を歌い終わったあと、約350ms かけて **グローの強さだけ** を
 *    smoothstep で 0 にする（[LyricGlowFade]）。
 *  - 文字色は薄くしない（v2.3.12 の `LyricSungFade` は v2.3.13 の撤去のまま戻さない）。
 *  - 減光は再生位置（クランプされない clockMs）だけで決まるので、一時停止中は進まず、
 *    シークで戻れば再び光る。
 */
class LyricGlowOnlyWhileSungTest {

    private val liftPx = 4f
    private val extraPx = 8f

    /** 1,000〜5,000ms の3文字の日本語文節（4秒。3秒以上のグロー対象）。 */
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

    private fun words(vararg ends: Pair<Long, Long>): List<WordTiming> =
        ends.mapIndexed { index, (start, end) ->
            WordTiming(startMs = start, endMs = end, text = "w$index")
        }

    // ------------------------------------------------- 歌唱中は光る・歌唱後に消える

    @Test
    fun `歌唱中はグローが光り歌唱終了から350msで0になる`() {
        val span = fourSecSpan()
        val spanEnd = LyricGlowFade.spanEndMs(span, lineSongEndMs = 5_000L)
        assertEquals(5_000L, spanEnd)

        // 歌唱中（3文字目 3,600〜5,000ms の途中）は光っている。
        val during = LyricLongTone.charRises(
            span = span,
            positionMs = 4_500L,
            liftPx = liftPx,
            extraPx = extraPx,
            revealedChars = 10f,
            glowScale = LyricGlowFade.glowScale(4_500L, spanEnd)
        )
        assertTrue("歌唱中はグローが正", during.any { it.glow > 0f })

        // 歌唱終了ちょうど（5,000ms）までは減光が始まらないので、まだ光っている。
        val atEnd = LyricLongTone.charRises(
            span = span,
            positionMs = span.endMs,
            liftPx = liftPx,
            extraPx = extraPx,
            revealedChars = 10f,
            glowScale = LyricGlowFade.glowScale(span.endMs, spanEnd)
        )
        assertTrue("終了直後はまだ光っている", atEnd.any { it.glow > 0f })

        // 終了から 175ms（smoothstep の半分）で強さはちょうど半分。
        val halfScale = LyricGlowFade.glowScale(span.endMs + 175L, spanEnd)
        assertEquals(0.5f, halfScale, 0.01f)
        val half = LyricLongTone.charRises(
            span = span,
            positionMs = span.endMs,
            liftPx = liftPx,
            extraPx = extraPx,
            revealedChars = 10f,
            glowScale = halfScale
        )
        atEnd.zip(half).forEach { (full, weaker) ->
            assertEquals(full.glow * 0.5f, weaker.glow, 0.001f)
        }

        // 終了から 350ms 以降はグローが完全に 0（文字の持ち上がりは変えない）。
        listOf(span.endMs + 350L, span.endMs + 500L, span.endMs + 3_000L).forEach { clockMs ->
            val faded = LyricLongTone.charRises(
                span = span,
                positionMs = span.endMs,
                liftPx = liftPx,
                extraPx = extraPx,
                revealedChars = 10f,
                glowScale = LyricGlowFade.glowScale(clockMs, spanEnd)
            )
            faded.forEach { rise -> assertEquals("clock=$clockMs のグローは 0", 0f, rise.glow, 0f) }
            // 文字の高さ（持ち上がり）はグローを掛けても変わらない。
            faded.zip(atEnd).forEach { (weak, full) ->
                assertEquals(full.raisePx, weak.raisePx, 0.0001f)
            }
        }
    }

    @Test
    fun `キーフレームだけでは歌唱終了後に光が残るので350msの消去が必要`() {
        val span = fourSecSpan()
        // envelope（glowKeyframe が 1 になるまで）は 8,667ms で、歌唱終了 5,000ms よりずっと後。
        assertTrue(LyricLongTone.spanEnvelopeDurationMs(span) > span.endMs - span.startMs)
        // glowScale を掛けない従来の計算だと、歌唱終了の位置でもまだ光っている。
        val lingering = LyricLongTone.charRises(span, span.endMs, liftPx, extraPx, 10f)
        assertTrue("キーフレームだけなら終了後も光が残る", lingering.any { it.glow > 0f })
    }

    // ------------------------------------------------- 終了時刻の決め方

    @Test
    fun `行の歌唱終了は最後の有効な単語の終了時刻で無ければlineEndMs`() {
        assertEquals(
            2_400L,
            LyricGlowFade.songEndMs(words(1_000L to 1_500L, 1_500L to 2_400L), 900L, 3_000L)
        )
        // 最後の単語の終了が不明なら、その前の有効な単語を使う。
        assertEquals(
            1_500L,
            LyricGlowFade.songEndMs(words(1_000L to 1_500L, 1_500L to -1L), 900L, 3_000L)
        )
        // 単語の終了が無ければ有効な lineEndMs。
        assertEquals(3_000L, LyricGlowFade.songEndMs(words(1_000L to -1L), 900L, 3_000L))
        // どちらも無効なら null（減光しない）。
        assertNull(LyricGlowFade.songEndMs(words(1_000L to -1L), 900L, -1L))
        assertNull(LyricGlowFade.songEndMs(emptyList(), 900L, -1L))
        // 行の終わりが始まりより前（不正）なら使わない。
        assertNull(LyricGlowFade.songEndMs(emptyList(), 900L, 500L))
    }

    @Test
    fun `文節の終わりは自分のendMsを使い無効なら行の歌唱終了を使う`() {
        val span = fourSecSpan()
        assertEquals(5_000L, LyricGlowFade.spanEndMs(span, lineSongEndMs = 9_000L))
        // endMs が不明・不正なら行の歌唱終了へ。
        assertEquals(7_000L, LyricGlowFade.spanEndMs(span.copy(endMs = -1L), lineSongEndMs = 7_000L))
        assertEquals(7_000L, LyricGlowFade.spanEndMs(span.copy(endMs = 500L), lineSongEndMs = 7_000L))
        // 行の歌唱終了も無ければ null。
        assertNull(LyricGlowFade.spanEndMs(span.copy(endMs = -1L), lineSongEndMs = null))
    }

    // ------------------------------------------------- 減光カーブとシーク

    @Test
    fun `終了までは0、終了から350msで1、途中はsmoothstepでなめらかに進む`() {
        val end = 5_000L
        assertEquals(0f, LyricGlowFade.fadeFraction(3_000L, end), 0.0001f)
        assertEquals(0f, LyricGlowFade.fadeFraction(end, end), 0.0001f)
        val quarter = LyricGlowFade.fadeFraction(end + 87L, end) // 約25%
        val half = LyricGlowFade.fadeFraction(end + 175L, end)
        assertEquals(0.5f, half, 0.01f)
        assertTrue(quarter > 0f && quarter < half)
        // smoothstep は序盤が線形より緩やか（quarter < 0.25）。
        assertTrue("smoothstep が効いている", quarter < 0.25f)
        assertEquals(1f, LyricGlowFade.fadeFraction(end + 350L, end), 0.0001f)
        assertEquals(1f, LyricGlowFade.fadeFraction(end + 5_000L, end), 0.0001f)
    }

    @Test
    fun `シークで終了より前へ戻れば再び光る_停止中は進まない`() {
        val end = 5_000L
        // 同じ再生位置なら何度計算しても同じ（一時停止中は位置が動かないので進まない）。
        assertEquals(0f, LyricGlowFade.glowScale(end + 350L, end), 0.0001f)
        assertEquals(0f, LyricGlowFade.glowScale(end + 350L, end), 0.0001f)
        // シークで終了より前へ戻ると減光は 0 に戻り、倍率は 1（再び光る）。
        assertEquals(0f, LyricGlowFade.fadeFraction(end - 100L, end), 0.0001f)
        assertEquals(1f, LyricGlowFade.glowScale(end - 100L, end), 0.0001f)
        // 終了時刻が不明、または位置が不明なら減光しない。
        assertEquals(0f, LyricGlowFade.fadeFraction(10_000L, null), 0.0001f)
        assertEquals(1f, LyricGlowFade.glowScale(10_000L, null), 0.0001f)
        assertEquals(0f, LyricGlowFade.fadeFraction(Long.MIN_VALUE, end), 0.0001f)
        assertEquals(1f, LyricGlowFade.glowScale(Long.MIN_VALUE, end), 0.0001f)
    }

    // ------------------------------------------------- 文字色は薄くしない

    @Test
    fun `文字色を薄くするLyricSungFadeは戻っていない`() {
        // v2.3.12 の sungColor→dimColor 減光（LyricSungFade）は v2.3.13 で撤去したまま。
        try {
            Class.forName("com.umeonigiri.chargescreensaver.ui.LyricSungFade")
            fail("文字色を減光する LyricSungFade が戻っている")
        } catch (expected: ClassNotFoundException) {
            // 期待どおり存在しない
        }
        // グロー側の計算（LyricGlowFade）に色を変える関数は無い（強さの倍率だけ）。
        val names = LyricGlowFade::class.java.declaredMethods.map { it.name }
        assertTrue(names.none { it.contains("Color", ignoreCase = true) || it.contains("dim", ignoreCase = true) })
        assertTrue(names.any { it == "glowScale" })
        assertTrue(names.any { it == "fadeFraction" })
    }
}
