package com.umeonigiri.chargescreensaver.ui

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp
import com.umeonigiri.chargescreensaver.lyrics.LyricLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.3.9: 英語歌詞のカクつき対策と、プレーヤーのモード切替アニメーション軽減の確認。
 *
 * 依頼（2026-12-26 08:26）：
 * 「英語の歌詞表示だけなんかかくかくする時がある」
 * 「あと音楽プレーヤーのモード切りかえの時のアニメーションをもっとなめらかにして」
 *
 * ここでは端末なしで確かめられる純粋な計算（浮き上がりの止まった所の丸め・描くまとまりの
 * グループ化・ロングトーンの文字数・計測結果の持ち回り）を確かめる。
 * 実際のフレーム時間の改善は実機での確認が必要。
 */
class ChargeClockV239PerformanceTest {

    // ------------------------------------------------- 浮き上がりの「止まった」丸め

    @Test
    fun `バネの進みは0_96以上で1に丸められ目に見えない残りだけ省く`() {
        // 0.96 未満はそのまま
        assertEquals(0.5f, LyricRise.settleProgress(0.5f), 0.0001f)
        assertEquals(0.959f, LyricRise.settleProgress(0.959f), 0.0001f)
        // 0.96 以上は 1（上がりきった文字と同じ高さ）
        assertEquals(1f, LyricRise.settleProgress(0.96f), 0.0001f)
        assertEquals(1f, LyricRise.settleProgress(0.999f), 0.0001f)
        assertEquals(1f, LyricRise.settleProgress(1f), 0.0001f)
        // 範囲外
        assertEquals(0f, LyricRise.settleProgress(0f), 0.0001f)
        assertEquals(0f, LyricRise.settleProgress(-1f), 0.0001f)
        assertEquals(1f, LyricRise.settleProgress(Float.NaN), 0.0001f)
    }

    @Test
    fun `丸めで動く残りは15spの浮き上がりの4パーセント以下`() {
        // 15sp の浮き上がりは 1.25dp。0.96 で止めたときの残りは 0.04 * 1.25dp = 0.05dp。
        val liftPx = 3.3f
        val remaining = liftPx * (1f - LyricRise.SETTLE_PROGRESS)
        assertTrue(
            "残りの移動が SETTLE_EPSILON_PX 以下: $remaining",
            remaining <= LyricRise.SETTLE_EPSILON_PX + 0.0001f
        )
    }

    @Test
    fun `動いている最中かは0より大きく0_96未満だけ`() {
        assertFalse(LyricRise.isMovingProgress(0f))
        assertTrue(LyricRise.isMovingProgress(0.01f))
        assertTrue(LyricRise.isMovingProgress(0.5f))
        assertTrue(LyricRise.isMovingProgress(0.959f))
        assertFalse(LyricRise.isMovingProgress(0.96f))
        assertFalse(LyricRise.isMovingProgress(1f))
        assertFalse(LyricRise.isMovingProgress(Float.NaN))
        assertFalse(LyricRise.isMovingProgress(-0.2f))
    }

    @Test
    fun `バネは1_2秒で0_96を超え以前より早く静止扱いになる`() {
        // 以前は 2.5秒まで「動いている」とみなしていた（英語の速い行で同時に何十文字も
        // テクスチャや個別描画になっていた）。
        assertTrue(LyricRise.riseSpringProgress(1.2f) >= LyricRise.SETTLE_PROGRESS)
        assertTrue(LyricRise.riseSpringProgress(2.5f) == 1f)
        // 1秒時点ではまだ動いている（見た目のバネはそのまま）
        assertTrue(LyricRise.isMovingProgress(LyricRise.riseSpringProgress(1.0f)))
    }

    // ------------------------------------------------- 描くまとまりのグループ化

    private fun group(raise: FloatArray, moving: BooleanArray, from: Int = 0, to: Int = raise.size): SweptRunBuffer {
        val out = SweptRunBuffer(raise.size)
        SweptRunGrouping.build(raise, moving, from, to, out)
        return out
    }

    @Test
    fun `静止した文字は同じ高さが続くあいだ1まとまりにまとまる`() {
        val raise = floatArrayOf(0f, 0f, 3.3f, 3.3f, 3.3f, 3.3f)
        val moving = booleanArrayOf(false, false, false, false, false, false)
        val out = group(raise, moving)
        assertEquals(2, out.count)
        assertEquals(0, out.start[0]); assertEquals(2, out.end[0]); assertEquals(0f, out.raise[0], 0.0001f)
        assertFalse(out.moving[0])
        assertEquals(2, out.start[1]); assertEquals(6, out.end[1]); assertEquals(3.3f, out.raise[1], 0.0001f)
        assertFalse(out.moving[1])
    }

    @Test
    fun `近い高さの動いている文字はまとめて平均の高さで描く`() {
        val raise = floatArrayOf(0f, 1.20f, 1.30f, 3.3f)
        val moving = booleanArrayOf(false, true, true, false)
        val out = group(raise, moving)
        assertEquals(3, out.count)
        // 動いている2文字は差 0.10px ≤ 0.35px なので1まとまり、高さは平均 1.25px
        assertEquals(1, out.start[1]); assertEquals(3, out.end[1])
        assertEquals(1.25f, out.raise[1], 0.0001f)
        assertTrue(out.moving[1])
    }

    @Test
    fun `高さの幅が0_35pxを超えたらそこで別のまとまりに分ける`() {
        val raise = floatArrayOf(0.5f, 0.7f, 1.1f)
        val moving = booleanArrayOf(true, true, true)
        val out = group(raise, moving)
        // 0.5 と 0.7 の幅 0.2 は同じ、1.1 を足すと幅 0.6 > 0.35 なので分かれる
        assertEquals(2, out.count)
        assertEquals(0, out.start[0]); assertEquals(2, out.end[0])
        assertEquals(0.6f, out.raise[0], 0.0001f)
        assertEquals(2, out.start[1]); assertEquals(3, out.end[1])
        assertEquals(1.1f, out.raise[1], 0.0001f)
    }

    @Test
    fun `1文字だけの動いているまとまりは高さを変えない`() {
        val raise = floatArrayOf(3.3f, 1.2345f, 1.2345f)
        val moving = booleanArrayOf(false, true, true)
        val out = group(raise, moving)
        assertEquals(2, out.count)
        // 2文字を平均しても同じ値なので 1.2345 のまま
        assertEquals(1.2345f, out.raise[1], 0.0001f)

        val singleRaise = floatArrayOf(0f, 2.71828f, 0f)
        val singleMoving = booleanArrayOf(false, true, false)
        val single = group(singleRaise, singleMoving)
        assertEquals(3, single.count)
        assertEquals(2.71828f, single.raise[1], 0.0000001f)
    }

    @Test
    fun `動いている文字と止まった文字は高さが同じでも混ぜない`() {
        val raise = floatArrayOf(1.0f, 1.0f, 1.0f)
        val moving = booleanArrayOf(false, true, false)
        val out = group(raise, moving)
        assertEquals(3, out.count)
        assertFalse(out.moving[0])
        assertTrue(out.moving[1])
        assertFalse(out.moving[2])
    }

    @Test
    fun `英語の速い行20文字が最大10枚のテクスチャに収まる`() {
        // 1文字ごとに 0.08px ずつ持ち上がっていく20文字（速い英語の行を想定）
        val count = 20
        val raise = FloatArray(count) { index -> index * 0.08f }
        val moving = BooleanArray(count) { true }
        val out = group(raise, moving)
        assertTrue("まとまりの数が10以下: ${out.count}", out.count <= LyricSubpixel.MAX_LAYERS)
        // どの文字も元の高さから 0.175px（まとまりの幅の半分）以上ずれない
        for (r in 0 until out.count) {
            val avg = out.raise[r]
            for (i in out.start[r] until out.end[r]) {
                assertTrue(
                    "文字 $i のずれが 0.175px 以内: raise=${raise[i]} avg=$avg",
                    kotlin.math.abs(raise[i] - avg) <= SweptRunGrouping.MERGE_SPAN_PX / 2f + 0.0001f
                )
            }
        }
        // 文字の並びが抜け落ちない
        assertEquals(0, out.start[0])
        assertEquals(count, out.end[out.count - 1])
        for (r in 1 until out.count) assertEquals(out.end[r - 1], out.start[r])
    }

    @Test
    fun `範囲を指定すると行の添字のまま区切る`() {
        val raise = floatArrayOf(9f, 9f, 0f, 0f, 3.3f)
        val moving = booleanArrayOf(true, true, false, false, false)
        val out = group(raise, moving, from = 2, to = 5)
        assertEquals(2, out.count)
        assertEquals(2, out.start[0]); assertEquals(4, out.end[0])
        assertEquals(4, out.start[1]); assertEquals(5, out.end[1])
    }

    // ------------------------------------------------- ロングトーンの文字数

    private fun charSpan(start: Int, end: Int) = LyricLongTone.CharSpan(
        startChar = start,
        endChar = end,
        startMs = 0L,
        endMs = 100L,
        grapheme = true
    )

    @Test
    fun `ロングトーンの文字数は文字単位の並びと同じ数`() {
        // 書記素ごとの範囲3つ（サロゲートペアを含む想定で1つは2コード単位）
        val span = LyricLongTone.Span(
            startChar = 0,
            endChar = 5,
            startMs = 0L,
            endMs = 2_000L,
            chars = listOf(charSpan(0, 1), charSpan(1, 3), charSpan(3, 4), charSpan(4, 5))
        )
        assertEquals(LyricLongTone.animationChars(span).size, LyricLongTone.charCount(span))
        assertEquals(4, LyricLongTone.charCount(span))
    }

    @Test
    fun `文字単位でない複数文字の範囲は1文字ずつに数える`() {
        val span = LyricLongTone.Span(
            startChar = 0,
            endChar = 3,
            startMs = 0L,
            endMs = 1_500L,
            chars = listOf(
                LyricLongTone.CharSpan(startChar = 0, endChar = 3, startMs = 0L, endMs = 1_500L)
            )
        )
        // 英語の単語単位（3文字）→ 3文字に割られる
        assertEquals(LyricLongTone.animationChars(span).size, LyricLongTone.charCount(span))
        assertEquals(3, LyricLongTone.charCount(span))
    }

    @Test
    fun `文字の情報が無い文節は1文字分として数える`() {
        val span = LyricLongTone.Span(startChar = 0, endChar = 4, startMs = 0L, endMs = 1_500L)
        assertEquals(1, LyricLongTone.charCount(span))
    }

    @Test
    fun `activeSpansIntoは同じ結果を入れ物に詰め直す`() {
        val spans = listOf(
            LyricLongTone.Span(startChar = 0, endChar = 2, startMs = 1_000L, endMs = 3_000L, chars = listOf(charSpan(0, 1), charSpan(1, 2))),
            LyricLongTone.Span(startChar = 2, endChar = 4, startMs = 8_000L, endMs = 10_000L, chars = listOf(charSpan(2, 3), charSpan(3, 4)))
        )
        val buffer = ArrayList<LyricLongTone.Span>(2)
        buffer.add(spans[1]) // 前のフレームの残りが消えることを確かめる
        LyricLongTone.activeSpansInto(buffer, spans, positionMs = 2_000L)
        assertEquals(LyricLongTone.activeSpans(spans, 2_000L), buffer)
        assertEquals(listOf(spans[0]), buffer)

        LyricLongTone.activeSpansInto(buffer, spans, positionMs = 500L)
        assertTrue(buffer.isEmpty())

        LyricLongTone.activeSpansInto(buffer, spans, positionMs = 9_000L)
        assertEquals(listOf(spans[1]), buffer)
        // どの文節も始まっていない位置では何も入らない
        assertTrue(LyricLongTone.activeSpans(spans, 500L).isEmpty())
    }

    // ------------------------------------------------- 計測結果の持ち回り

    private fun line(timeMs: Long, text: String) = LyricLine(timeMs = timeMs, text = text)

    @Test
    fun `歌詞の行の計測キャッシュは同じ設定なら中身を残す`() {
        val lines = listOf(line(0L, "Hello world"), line(3_000L, "Second line"))
        val style = TextStyle(fontSize = 21.sp)
        val cache = LyricShelfMetricsCache()
        val first = cache.forConfig(lines, 1000, 10f, style, style, 100, 2.6f)
        val metrics = ShelfRowMetrics(
            isInterludeRow = false,
            mainHeightDp = 40f,
            interludeHeightDp = 30f,
            textHeightDp = 30f,
            drawnHeightDp = 36f,
            backgroundSegments = emptyList(),
            backgroundHeightsDp = emptyList()
        )
        first[0] = metrics

        // 同じ設定（リストも同じ実体）→ 同じ入れ物を持ち回る
        val again = cache.forConfig(lines, 1000, 10f, style, style, 100, 2.6f)
        assertSame(first, again)
        assertSame(metrics, again[0])

        // 幅が変わったら測り直し（空から）
        val wider = cache.forConfig(lines, 1200, 10f, style, style, 100, 2.6f)
        assertNotSame(first, wider)
        assertTrue(wider.isEmpty())

        // 曲（リストの実体）が変わったら空から
        wider[0] = metrics
        val otherSong = listOf(line(0L, "Another song"))
        val forOther = cache.forConfig(otherSong, 1200, 10f, style, style, 100, 2.6f)
        assertTrue(forOther.isEmpty())
    }

    @Test
    fun `最長行の幅のキャッシュは同じ曲と設定なら測り直さない`() {
        val lines = listOf(line(0L, "short"), line(1_000L, "a much longer line"))
        val cache = LyricFitWidthCache()
        var calls = 0
        val first = cache.getOrMeasure(lines, 42L) { calls++; 321f }
        assertEquals(321f, first, 0.0001f)
        assertEquals(1, calls)

        val again = cache.getOrMeasure(lines, 42L) { calls++; 999f }
        assertEquals(321f, again, 0.0001f)
        assertEquals("同じ設定なら測り直さない", 1, calls)

        // 文字設定が変われば測り直す
        val changed = cache.getOrMeasure(lines, 43L) { calls++; 400f }
        assertEquals(400f, changed, 0.0001f)
        assertEquals(2, calls)

        // 曲が変われば測り直す
        val other = listOf(line(0L, "new song"))
        val measured = cache.getOrMeasure(other, 43L) { calls++; 150f }
        assertEquals(150f, measured, 0.0001f)
        assertEquals(3, calls)
    }

    @Test
    fun `タブ切替の共有部品の移動時間は縦画面のタブ本体のスライドと揃える`() {
        // playerTabTransitionSpec のスライド（320ms 基準）と同じ 0.75倍速の時間
        assertEquals(320.motionMillis(), PlayerModeStyle.TAB_BOUNDS_MOVE_MS.motionMillis())
        assertTrue(PlayerModeStyle.TAB_BOUNDS_MOVE_MS.motionMillis() > 320)
    }

    // ------------------------------------------------- プレーヤーの通知カードの黒い四角

    @Test
    fun `プレーヤーの通知カードは影を消して黒い四角を出さない`() {
        // v2.3.9: プレーヤーの通知カードは横スワイプ用のレイヤーとスロットのクリップに
        //   カード幅ちょうどで囲まれているため、影が角丸の切り欠きの中だけで切られて
        //   黒い四角に見えていた。プレーヤーのカードだけ影を 0dp にする。
        assertEquals(0f, playerCardMetrics().elevation.value, 0.001f)
        // v2.5.15: 通常の通知カードも縦スクロール・スタック枠の矩形クリップで同じ現象が出るため、
        //   枚数によらず影を 0dp にした（1件カードは以前 8dp だった）。
        assertEquals(0f, cardMetrics(1).elevation.value, 0.001f)
        assertEquals(0f, cardMetrics(2).elevation.value, 0.001f)
        assertEquals(0f, cardMetrics(3).elevation.value, 0.001f)
        // 色・文字・形の寸法はプレーヤー用の詰めた値のまま
        assertEquals(10f, playerCardMetrics().paddingVertical.value, 0.001f)
        assertEquals(22f, playerCardMetrics().cornerRadius.value, 0.001f)
    }
}
