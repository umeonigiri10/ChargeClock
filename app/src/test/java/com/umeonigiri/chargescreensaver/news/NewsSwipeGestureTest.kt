package com.umeonigiri.chargescreensaver.news

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ニュースカードの横スワイプ（記事送り）の判定テスト（v2.6.0）。
 *
 * ・左スワイプで次の記事、右スワイプで前の記事
 * ・末尾の次は先頭へ、先頭の前は末尾へ循環する
 * ・記事が1件以下・スワイプ無効（編集モード等）では送らない
 * ・移動量が届かなくても、その方向へ十分速く振り切れていれば送る
 */
class NewsSwipeGestureTest {

    private val density = 2.5f
    private val width = 800f

    // -------------------------------------------------- 有効・無効

    @Test
    fun `スワイプは記事が2件以上かつ許可された表示のときだけ有効`() {
        assertTrue(NewsSwipeGesture.enabled(articleCount = 2, swipeAllowed = true))
        assertTrue(NewsSwipeGesture.enabled(articleCount = 10, swipeAllowed = true))
        assertFalse(NewsSwipeGesture.enabled(articleCount = 1, swipeAllowed = true))
        assertFalse(NewsSwipeGesture.enabled(articleCount = 0, swipeAllowed = true))
        assertFalse(NewsSwipeGesture.enabled(articleCount = 5, swipeAllowed = false))
    }

    // -------------------------------------------------- 記事番号の循環

    @Test
    fun `次の記事は末尾の次に先頭へ戻る`() {
        assertEquals(1, NewsSwipeGesture.nextIndex(0, 3))
        assertEquals(2, NewsSwipeGesture.nextIndex(1, 3))
        assertEquals(0, NewsSwipeGesture.nextIndex(2, 3))
        assertEquals(0, NewsSwipeGesture.nextIndex(0, 1))
    }

    @Test
    fun `前の記事は先頭の前が末尾へ戻る`() {
        assertEquals(2, NewsSwipeGesture.previousIndex(0, 3))
        assertEquals(0, NewsSwipeGesture.previousIndex(1, 3))
        assertEquals(1, NewsSwipeGesture.previousIndex(2, 3))
        assertEquals(0, NewsSwipeGesture.previousIndex(0, 1))
    }

    @Test
    fun `範囲外の番号や0件でも安全に循環する`() {
        assertEquals(1, NewsSwipeGesture.nextIndex(3, 3))
        assertEquals(2, NewsSwipeGesture.previousIndex(3, 3))
        assertEquals(0, NewsSwipeGesture.nextIndex(0, 0))
        assertEquals(0, NewsSwipeGesture.previousIndex(0, 0))
    }

    @Test
    fun `向きから行き先の記事番号を返す`() {
        assertEquals(0, NewsSwipeGesture.indexFor(2, 3, NewsSwipeDirection.NEXT))
        assertEquals(2, NewsSwipeGesture.indexFor(0, 3, NewsSwipeDirection.PREVIOUS))
        assertEquals(4, NewsSwipeGesture.indexFor(3, 5, NewsSwipeDirection.NEXT))
        assertEquals(2, NewsSwipeGesture.indexFor(3, 5, NewsSwipeDirection.PREVIOUS))
    }

    // -------------------------------------------------- 横スワイプとして受け取るか

    @Test
    fun `横がはっきり優勢なときだけ横スワイプとして受け取る`() {
        assertTrue(NewsSwipeGesture.claimsHorizontal(totalX = 60f, totalY = 10f))
        assertTrue(NewsSwipeGesture.claimsHorizontal(totalX = -60f, totalY = 10f))
        // 縦寄りの動き（通知スクロール・スタックの上下スワイプ）は横スワイプにしない
        assertFalse(NewsSwipeGesture.claimsHorizontal(totalX = 20f, totalY = 40f))
        assertFalse(NewsSwipeGesture.claimsHorizontal(totalX = 40f, totalY = 40f))
    }

    // -------------------------------------------------- 閾値

    @Test
    fun `閾値はカード幅の2割で下限と上限に収まる`() {
        assertEquals(width * NewsSwipeGesture.THRESHOLD_FRACTION, NewsSwipeGesture.thresholdPx(width, density), 0.01f)
        assertEquals(
            NewsSwipeGesture.MIN_THRESHOLD_DP * density,
            NewsSwipeGesture.thresholdPx(10f, density),
            0.01f
        )
        assertEquals(
            NewsSwipeGesture.MAX_THRESHOLD_DP * density,
            NewsSwipeGesture.thresholdPx(50_000f, density),
            0.01f
        )
    }

    @Test
    fun `幅や density が無くても最小値へフォールバックする`() {
        assertEquals(NewsSwipeGesture.MIN_THRESHOLD_DP * density, NewsSwipeGesture.thresholdPx(0f, density), 0.01f)
        assertEquals(NewsSwipeGesture.MIN_THRESHOLD_DP, NewsSwipeGesture.thresholdPx(width, 0f), 0.01f)
    }

    // -------------------------------------------------- 向き判定

    @Test
    fun `左へ閾値以上スワイプすると次の記事、右なら前の記事`() {
        val threshold = NewsSwipeGesture.thresholdPx(width, density)
        assertEquals(
            NewsSwipeDirection.NEXT,
            NewsSwipeGesture.directionFor(-threshold - 1f, width, density = density)
        )
        assertEquals(
            NewsSwipeDirection.PREVIOUS,
            NewsSwipeGesture.directionFor(threshold + 1f, width, density = density)
        )
    }

    @Test
    fun `閾値に届かず速さも無ければ送らず元へ戻す`() {
        val half = NewsSwipeGesture.thresholdPx(width, density) * 0.5f
        assertNull(NewsSwipeGesture.directionFor(-half, width, velocityPxPerSec = 0f, density = density))
        assertNull(NewsSwipeGesture.directionFor(half, width, velocityPxPerSec = 0f, density = density))
        assertNull(NewsSwipeGesture.directionFor(0f, width, velocityPxPerSec = -2000f, density = density))
    }

    @Test
    fun `閾値未満でもその方向へ速く振り切れば送る`() {
        val quarter = NewsSwipeGesture.thresholdPx(width, density) * 0.25f
        val fling = NewsSwipeGesture.FLING_VELOCITY_DP_PER_SEC * density
        assertEquals(
            NewsSwipeDirection.NEXT,
            NewsSwipeGesture.directionFor(-quarter, width, velocityPxPerSec = -fling - 1f, density = density)
        )
        assertEquals(
            NewsSwipeDirection.PREVIOUS,
            NewsSwipeGesture.directionFor(quarter, width, velocityPxPerSec = fling + 1f, density = density)
        )
        // 逆向きの速さでは送らない
        assertNull(NewsSwipeGesture.directionFor(-quarter, width, velocityPxPerSec = fling + 1f, density = density))
    }

    @Test
    fun `幅が0のときは送らない`() {
        assertNull(NewsSwipeGesture.directionFor(-500f, 0f, velocityPxPerSec = -5000f, density = density))
    }

    // -------------------------------------------------- 送り切る位置と時間

    @Test
    fun `送り切る位置は次の記事が左いっぱい、前の記事が右いっぱい`() {
        assertEquals(-width, NewsSwipeGesture.exitOffsetPx(width, NewsSwipeDirection.NEXT), 0.01f)
        assertEquals(width, NewsSwipeGesture.exitOffsetPx(width, NewsSwipeDirection.PREVIOUS), 0.01f)
        // 幅が0でも0除算しない
        assertEquals(-1f, NewsSwipeGesture.exitOffsetPx(0f, NewsSwipeDirection.NEXT), 0.01f)
    }

    @Test
    fun `送り切る時間は残りの距離に比例し最低90ミリ秒を確保する`() {
        // 端まで来ていれば残りは0 → 最低値
        assertEquals(90, NewsSwipeGesture.settleDurationMillis(-width, width, NewsSwipeDirection.NEXT))
        // 中央からなら基準時間いっぱい
        assertEquals(NewsSwipeGesture.SLIDE_MILLIS, NewsSwipeGesture.settleDurationMillis(0f, width, NewsSwipeDirection.NEXT))
        // 途中なら残り距離に比例（半分残し → 半分の時間）
        assertEquals(
            NewsSwipeGesture.SLIDE_MILLIS / 2,
            NewsSwipeGesture.settleDurationMillis(-width / 2f, width, NewsSwipeDirection.NEXT)
        )
    }
}
