package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.lyrics.WordHighlight
import com.umeonigiri.chargescreensaver.lyrics.WordTiming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.9.32: ロングトーンの Apple Music 本家（`AmLyrics.ts`）準拠のバネ物理テスト。
 *
 * 2026-12-18 の「歌詞のやつなんか違うんだよね」「Apple Music のそこら辺を詳しく調査し、
 * 丸パクリするようにして」「もう少し上がる位置を下にしてもいいかな」への対応。
 * テストは指示どおり実行しない（ビルドと署名確認だけ）。
 *
 *  - 高さ：通常 rise 1.25dp + 追加リフト最大 2.5dp * emphasis * envelope。
 *  - 通常 rise：CJK は減衰バネ（stiffness=14, damping=7）、非CJKは臨界減衰スプリング。
 *  - ロングトーン：hold = 2*durationSec/count、response = min(3, durationSec)、
 *    envelope = springProgress(t, response) * (1 - springProgress(t - hold, response))。
 *  - 1文字ずつの伝播ディレイ：factor = cjk ? 0.8 : 0.4。
 *  - グロー：v2.3.14 で復活（v2.3.13 で一時廃止）。v2.0.8 以来の
 *    glowStrength（3秒以上で 1、未満は 0）* glowKeyframe（0%→0, 15%→0.8, 30%→1.0,
 *    60%→0.3, 100%→0）。歌唱終了後の消去は glowScale（[LyricGlowFade]）が担う。
 */
class LyricLongToneTest {

    private val liftPx = 4f
    private val extraPx = 8f
    private val peak = liftPx + extraPx // 1.0 のときの最大（通常 rise + 追加リフト）

    /** 1000〜3000ms の3文字の日本語文節（各文字 200ms、残りは歌唱の余韻）。 */
    private fun threeCharSpan(): LyricLongTone.Span =
        LyricLongTone.Span(
            startChar = 0,
            endChar = 3,
            startMs = 1_000L,
            endMs = 3_000L,
            chars = listOf(
                LyricLongTone.CharSpan(0, 1, 1_000L, 1_200L, grapheme = true),
                LyricLongTone.CharSpan(1, 2, 1_200L, 1_400L, grapheme = true),
                LyricLongTone.CharSpan(2, 3, 1_400L, 1_600L, grapheme = true)
            ),
            intensity = 1f
        )

    private fun riseOf(rises: List<LyricLongTone.CharRise>, charIndex: Int): LyricLongTone.CharRise =
        rises.first { rise -> charIndex in rise.chars }

    private fun raiseAt(rises: List<LyricLongTone.CharRise>, charIndex: Int): Float =
        riseOf(rises, charIndex).raisePx

    // ------------------------------------------------- 高さとしきい値

    @Test
    fun `高さは通常1点25dpプラス追加最大2点5dp`() {
        assertEquals(1.25f, LyricLift.MEDIUM_LIFT_DP, 0.0001f)
        assertEquals(2.5f, LyricLongTone.EXTRA_LIFT_DP, 0.0001f)
        assertEquals(1.25f, LyricLift.liftDp(LyricsMetrics.CURRENT_FONT_SIZE_SP), 0.0001f)
        assertEquals(2.5f, LyricLongTone.extraLiftDp(LyricsMetrics.CURRENT_FONT_SIZE_SP), 0.0001f)
        // 合計のピーク 3.75dp（v1.9.31 の約6割）
        assertEquals(3.75f, LyricLift.MEDIUM_LIFT_DP + LyricLongTone.EXTRA_LIFT_DP, 0.0001f)
    }

    @Test
    fun `ロングトーンは1秒から始まり長さの強さは1秒で0_2秒で1`() {
        assertEquals(1_000L, LyricLongTone.MIN_DURATION_MS)
        assertEquals(0f, LyricLongTone.emphasis(1_000L), 0.0001f)
        assertEquals(0.5f, LyricLongTone.emphasis(1_500L), 0.0001f)
        assertEquals(1f, LyricLongTone.emphasis(2_000L), 0.0001f)
        assertEquals(1f, LyricLongTone.emphasis(5_000L), 0.0001f)
        // v2.3.14: グローは v2.3.13 の廃止を撤回し、v2.0.8 の決定どおり3秒以上で光る。
        assertEquals(0f, LyricLongTone.glowStrength(1_000L), 0.0001f)
        assertEquals(0f, LyricLongTone.glowStrength(1_500L), 0.0001f)
        assertEquals(0f, LyricLongTone.glowStrength(2_999L), 0.0001f)
        assertEquals(1f, LyricLongTone.glowStrength(3_000L), 0.0001f)
        assertEquals(1f, LyricLongTone.glowStrength(5_000L), 0.0001f)
    }

    @Test
    fun `グローのキーフレームは本家の5点を通る`() {
        assertEquals(0f, LyricLongTone.glowKeyframe(0f), 0.0001f)
        assertEquals(0.8f, LyricLongTone.glowKeyframe(0.15f), 0.0001f)
        assertEquals(1.0f, LyricLongTone.glowKeyframe(0.30f), 0.0001f)
        assertEquals(0.3f, LyricLongTone.glowKeyframe(0.60f), 0.0001f)
        assertEquals(0f, LyricLongTone.glowKeyframe(1.0f), 0.0001f)
        assertEquals(0.4f, LyricLongTone.glowKeyframe(0.075f), 0.0001f)
    }

    // ------------------------------------------------- バネ物理

    @Test
    fun `通常riseは減衰バネで0から1へ落ち着く`() {
        assertEquals(0f, LyricRise.riseSpringProgress(0f), 0.0001f)
        val mid = LyricRise.riseSpringProgress(0.5f)
        assertTrue("0.5秒で途中まで上がる: $mid", mid > 0.3f && mid < 1f)
        assertEquals(1f, LyricRise.riseSpringProgress(2.5f), 0.0001f)
        // 1.0秒でほぼ落ち着き（0.9超）、1.5秒以降は 0.98 以上
        assertTrue(LyricRise.riseSpringProgress(1.0f) > 0.9f)
        assertTrue(LyricRise.riseSpringProgress(1.5f) > 0.98f)
        // 式そのもの: exp(-3.5t) * (cos(ωt) + (3.5/ω) sin(ωt))
        val omega = kotlin.math.sqrt(1.75f)
        val t = 0.4f
        val pos = kotlin.math.exp(-3.5f * t) *
            (kotlin.math.cos(omega * t) + (3.5f / omega) * kotlin.math.sin(omega * t))
        assertEquals(1f - pos, LyricRise.riseSpringProgress(t), 0.0001f)
    }

    @Test
    fun `臨界減衰スプリングと通常riseはすべての文字で同じ減衰バネ`() {
        assertEquals(0f, LyricRise.springProgress(0f, 1f), 0.0001f)
        // phase = 2πt/response の 1 - (1+phase) exp(-phase)
        val response = 1f
        val t = 0.25f
        val phase = (2f * Math.PI.toFloat() * t) / response
        val expected = 1f - (1f + phase) * kotlin.math.exp(-phase)
        assertEquals(expected, LyricRise.springProgress(t, response), 0.0001f)
        assertEquals(1f, LyricRise.springProgress(response * 2f, response), 0.0001f)
        // v2.0.8: normalRiseProgress は言語によらず riseSpringProgress と同じ
        assertEquals(
            LyricRise.riseSpringProgress(0.5f),
            LyricRise.normalRiseProgress(positionMs = 500L, startMs = 0L),
            0.0001f
        )
        assertEquals(
            LyricRise.riseSpringProgress(0.2f),
            LyricRise.normalRiseProgress(positionMs = 1_200L, startMs = 1_000L),
            0.0001f
        )
    }

    // ------------------------------------------------- 1文字ずつの動き

    @Test
    fun `歌唱開始より前は文字が動かない`() {
        val span = threeCharSpan()
        val rises = LyricLongTone.charRises(span, 900L, liftPx, extraPx, 10f)
        assertEquals(3, rises.size)
        rises.forEach { rise ->
            assertEquals(0f, rise.raisePx, 0f)
            assertEquals(0f, rise.envelope, 0f)
            assertEquals(0f, rise.glow, 0f)
            assertTrue(!rise.moving)
        }
        val atStart = LyricLongTone.charRises(span, 1_000L, liftPx, extraPx, 10f)
        assertEquals(0f, raiseAt(atStart, 0), 0f)
    }

    @Test
    fun `追加リフトはextraPx掛けるemphasis掛けるenvelopeで通常riseと足し合わされる`() {
        val span = threeCharSpan()
        // 1300ms: 1文字目はすでに歌唱開始から0.3秒、ロングトーンのバネも動いている。
        val rises = LyricLongTone.charRises(span, 1_300L, liftPx, extraPx, 10f)
        val first = riseOf(rises, 0)
        val normal = liftPx * LyricRise.riseSpringProgress(0.3f)
        val expectedExtra = extraPx * 1f * first.envelope
        assertEquals(normal + expectedExtra, first.raisePx, 0.001f)
        assertEquals(expectedExtra, first.extraPx, 0.001f)
        assertTrue("バネの盛り上がりは正", first.envelope > 0f)
        assertTrue("通常riseより上", first.raisePx > normal)
        assertTrue("動いている", first.moving)
    }

    @Test
    fun `1文字ずつの伝播ディレイで後の文字ほど遅れて盛り上がる`() {
        val span = threeCharSpan() // 2.0秒・3文字・CJK
        val durationSec = 2f
        val count = 3
        val delaySec = kotlin.math.min((durationSec / count) * 0.8f, 0.8f) // 0.5333秒
        // 1文字目はすぐ(envelope > 0)、2文字目は delay 後まで t<=0 で 0。
        val early = LyricLongTone.charRises(span, 1_200L, liftPx, extraPx, 10f)
        assertTrue("1文字目は動いている", riseOf(early, 0).envelope > 0f)
        assertEquals("2文字目はまだ（delay 0.533秒）", 0f, riseOf(early, 1).envelope, 0f)
        // 2文字目の時刻には2文字目も動き出す。1文字目より小さめ（遅れて来たので）。
        val secondStartMs = 1_000L + (delaySec * 1000f).toLong() + 150L
        val later = LyricLongTone.charRises(span, secondStartMs, liftPx, extraPx, 10f)
        assertTrue("2文字目が動き出した", riseOf(later, 1).envelope > 0f)
        assertTrue("3文字目はまだ", riseOf(later, 2).envelope == 0f)
    }

    @Test
    fun `バネの山は数秒かけて沈みenvelopeの終わりで追加リフトとグローが0になる`() {
        val span = threeCharSpan()
        val durationMs = LyricLongTone.spanEnvelopeDurationMs(span)
        // hold = 2*2/3 = 1.333秒、response = 2秒、spanDuration = max(1.333+4, 3) = 5.333秒
        assertEquals(5_333L, durationMs)
        val beforeEnd = LyricLongTone.charRises(span, span.startMs + durationMs - 100L, liftPx, extraPx, 10f)
        assertTrue("終わり間際はもう小さい", riseOf(beforeEnd, 0).envelope < 0.05f)
        // v2.3.1: 文字ごとの伝播ディレイ（delaySec = (2秒 / 3文字) × 0.8 = 0.533秒）で、
        //   2文字目・3文字目は 0.533秒・1.066秒遅れて山が終わる。全文字の余韻が沈みきった時刻で見る。
        val afterEnd = LyricLongTone.charRises(span, span.startMs + durationMs + 1_200L, liftPx, extraPx, 10f)
        // 通常 rise だけ（CJK は2.5秒で 1f なので liftPx）。
        // v2.3.1: 指数減衰の残差（約 2e-4）を許すため、許容差を 0 から少しだけ開ける。
        afterEnd.forEach { rise ->
            assertEquals(0f, rise.envelope, 1e-3f)
            assertEquals(0f, rise.extraPx, 1e-2f)
            assertEquals(0f, rise.glow, 1e-2f)
            assertTrue(!rise.moving)
        }
        assertEquals(liftPx, raiseAt(afterEnd, 0), 0.0001f)
        // 歌唱中（1000〜3000ms）より後の 4秒付近まで envelope が残っている（急に落ちない）。
        val tail = LyricLongTone.charRises(span, span.startMs + 3_500L, liftPx, extraPx, 10f)
        assertTrue(riseOf(tail, 0).envelope > 0f)
    }

    @Test
    fun `v2_3_14でグローが復活し3秒以上は歌唱中に光る`() {
        // 2秒（v2.0.8 からそもそも光らない長さ）は 0 のまま、3秒以上（4秒）は歌唱中に光る。
        val twoSec = threeCharSpan()
        val fourSec = twoSec.copy(endMs = twoSec.startMs + 4_000L)
        listOf(0L, 50L, 500L, 1_500L, 2_500L, 4_000L, 6_000L, 9_000L).forEach { offset ->
            val rises = LyricLongTone.charRises(twoSec, twoSec.startMs + offset, liftPx, extraPx, 10f)
            rises.forEach { rise -> assertEquals(0f, rise.glow, 0f) }
        }
        // 4秒の文節：歌唱中（1,500ms）は光り、envelope の終わりでは 0。
        val singing = LyricLongTone.charRises(fourSec, fourSec.startMs + 1_500L, liftPx, extraPx, 10f)
        assertTrue("歌唱中はグローが正", singing.any { it.glow > 0f })
        val durationMs = LyricLongTone.spanEnvelopeDurationMs(fourSec)
        // 最後の文字（index=2）は伝播ディレイ 0.8秒×2 だけ遅れて山が終わるので、その分も待つ。
        val afterEnvelope = LyricLongTone.charRises(
            fourSec, fourSec.startMs + durationMs + 3_000L, liftPx, extraPx, 10f
        )
        afterEnvelope.forEach { rise -> assertEquals("envelope の終わりでグローは 0", 0f, rise.glow, 0f) }
        // 光っても、持ち上がり（追加リフト・バネ）の計算は従来どおり。
        assertTrue(singing.any { it.envelope > 0f && it.extraPx > 0f })
    }

    @Test
    fun `グローの強さはグローの立ち上がりとキーフレームの積でglowScaleを掛ける`() {
        val span = threeCharSpan() // 2秒 → glowStrength = 1f
        val durationMs = LyricLongTone.spanEnvelopeDurationMs(span)
        val atStart = LyricLongTone.charRises(span, span.startMs + 50L, liftPx, extraPx, 10f)
        val rise = riseOf(atStart, 0)
        // u = 50 / 5333 ≈ 0.0094 → keyframe = u/0.15 * 0.8 ≈ 0.05
        val u = 50f / durationMs.toFloat()
        val expectedGlow = LyricLongTone.glowStrength(span.endMs - span.startMs) *
            LyricLongTone.glowKeyframe(u)
        assertEquals(expectedGlow, rise.glow, 0.001f)
        // v2.3.14: glowScale を掛けると、その倍率だけでグローが弱まる（持ち上がりは変わらない）。
        val half = LyricLongTone.charRises(span, span.startMs + 50L, liftPx, extraPx, 10f, glowScale = 0.5f)
        assertEquals(expectedGlow * 0.5f, riseOf(half, 0).glow, 0.001f)
        assertEquals(rise.raisePx, riseOf(half, 0).raisePx, 0.0001f)
        val gone = LyricLongTone.charRises(span, span.startMs + 50L, liftPx, extraPx, 10f, glowScale = 0f)
        assertEquals(0f, riseOf(gone, 0).glow, 0f)
        // 1秒の文節はグローの立ち上がりが 0（glowStrength = 0）。
        val oneSec = span.copy(endMs = span.startMs + 1_000L)
        val shortRise = LyricLongTone.charRises(oneSec, oneSec.startMs + 200L, liftPx, extraPx, 10f)
        assertEquals(0f, riseOf(shortRise, 0).glow, 0.0001f)
    }

    // ------------------------------------------------- 文節の判定

    @Test
    fun `1秒以上の文節は言語を問わずロングトーンになる`() {
        val jp = WordTiming(0L, 1_200L, "だけで")
        assertTrue(LyricLongTone.isLongWord(jp))
        assertTrue(!LyricLongTone.isLongWord(WordTiming(0L, 999L, "だけ")))
        // v2.0.8: 文字数・言語による違いはない（1秒以上なら長音として扱う）
        assertTrue(LyricLongTone.isLongWord(WordTiming(0L, 1_100L, "Look")))
        assertTrue(LyricLongTone.isLongWord(WordTiming(0L, 1_100L, "a")))
        assertTrue(LyricLongTone.isLongWord(WordTiming(0L, 1_100L, "Beautiful")))
        assertTrue(!LyricLongTone.isLongWord(WordTiming(0L, 1_100L, "  ")))
    }

    @Test
    fun `日本語の文節と英語の単語のどちらも文節を検出し英単語は1文字ずつの時刻になる`() {
        val jpWords = listOf(WordTiming(1_000L, 2_500L, "だけで"))
        val jpChar = WordHighlight.charLevelWords(jpWords)
        val jpText = WordHighlight.joinedText(jpWords)
        val jpSpans = LyricLongTone.spans(jpWords, jpChar, LyricSweep.spans(jpChar, jpText), jpText)
        assertEquals(1, jpSpans.size)

        val enWords = listOf(WordTiming(1_000L, 4_000L, "Look "))
        val enChar = WordHighlight.charLevelWords(enWords)
        val enText = WordHighlight.joinedText(enWords)
        val enSpans = LyricLongTone.spans(enWords, enChar, LyricSweep.spans(enChar, enText), enText)
        assertEquals(1, enSpans.size)
        assertEquals(listOf(1_000L, 1_750L, 2_500L, 3_250L), enSpans[0].chars.map { it.startMs })
    }

    @Test
    fun `activeSpansはenvelopeの余韻のあいだ文節を返す`() {
        val span = threeCharSpan()
        assertEquals(0, LyricLongTone.activeSpans(listOf(span), 900L).size)
        assertEquals(1, LyricLongTone.activeSpans(listOf(span), 1_001L).size)
        // 歌唱終了(3000ms)より後でも envelope 中なら返す。
        assertEquals(1, LyricLongTone.activeSpans(listOf(span), 4_000L).size)
        val endMs = span.startMs + LyricLongTone.spanEnvelopeDurationMs(span)
        assertEquals(0, LyricLongTone.activeSpans(listOf(span), endMs).size)
    }

    @Test
    fun `charTimelineは文字ごとの歌唱時刻を返す`() {
        val words = WordHighlight.charLevelWords(
            listOf(WordTiming(1_000L, 1_400L, "あ"), WordTiming(1_400L, 1_900L, "い"))
        )
        val text = WordHighlight.joinedText(words)
        val spans = LyricSweep.spans(words, text)
        val timeline = LyricLongTone.charTimeline(words, spans, text)
        assertTrue(timeline.hasTiming)
        assertEquals(2, timeline.length)
        assertEquals(0f, timeline.normalProgress(0, 1_000L), 0.0001f)
        assertEquals(
            LyricRise.riseSpringProgress(0.2f),
            timeline.normalProgress(0, 1_200L),
            0.0001f
        )
        assertEquals(0f, timeline.normalProgress(1, 1_400L), 0.0001f)
        assertTrue(timeline.normalProgress(1, 1_600L) > 0f)
    }

    @Test
    fun `同じ動きの隣り合う文字はsplitでまとめられる仕様を維持する`() {
        val span = threeCharSpan()
        val rises = LyricLongTone.charRises(span, 500L, liftPx, extraPx, 0f)
        assertEquals(3, rises.size)
        val runs = LyricRise.runs(0, 3, revealedChars = 0f)
        val pieces = LyricLongTone.split(runs, rises)
        assertEquals(1, pieces.size)
        assertEquals(0, pieces[0].run.startChar)
        assertEquals(3, pieces[0].run.endChar)
        assertTrue(pieces[0].inTone)
        assertEquals(0f, pieces[0].raisePx, 0f)
    }
}
