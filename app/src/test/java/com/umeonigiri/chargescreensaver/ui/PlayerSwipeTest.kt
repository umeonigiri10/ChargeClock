package com.umeonigiri.chargescreensaver.ui

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.8.4: ジャケットの左右スワイプの計算（[PlayerSwipe]）。
 *
 * 依頼：「音楽プレーヤーモードのアルバム左右スワイプのアニメーションを滑らかに」。
 * 指を離したときの判断・送り出す距離・曲の入れ替えの向きを、端末なしで確かめる。
 */
class PlayerSwipeTest {

    private val threshold = 56f * 2.625f // 56dp（420dpi = 2.625倍）

    @Test
    fun `左へしきい値以上で次の曲`() {
        val release = PlayerSwipe.release(dragPx = -threshold, thresholdPx = threshold)
        assertEquals(SwipeRelease.Commit(TrackDirection.NEXT), release)
    }

    @Test
    fun `右へしきい値以上で前の曲`() {
        val release = PlayerSwipe.release(dragPx = threshold * 1.4f, thresholdPx = threshold)
        assertEquals(SwipeRelease.Commit(TrackDirection.PREVIOUS), release)
    }

    @Test
    fun `しきい値に届かなければ中央へ戻す`() {
        assertEquals(
            SwipeRelease.Return,
            PlayerSwipe.release(dragPx = -threshold * 0.99f, thresholdPx = threshold)
        )
        assertEquals(SwipeRelease.Return, PlayerSwipe.release(dragPx = 0f, thresholdPx = threshold))
        assertEquals(
            SwipeRelease.Return,
            PlayerSwipe.release(dragPx = threshold * 0.9f, thresholdPx = threshold)
        )
    }

    @Test
    fun `しきい値が0でも壊れない`() {
        // 0 で割らず、しきい値は最低 1px として扱う。
        assertEquals(SwipeRelease.Return, PlayerSwipe.release(dragPx = 0f, thresholdPx = 0f))
        assertEquals(SwipeRelease.Return, PlayerSwipe.release(dragPx = -0.5f, thresholdPx = 0f))
        assertEquals(
            SwipeRelease.Commit(TrackDirection.NEXT),
            PlayerSwipe.release(dragPx = -1.5f, thresholdPx = 0f)
        )
    }

    @Test
    fun `送り出す距離はv2_5_17で控えめになった`() {
        val size = 800f
        assertEquals(-size * PlayerSwipe.FLY_OUT_FRACTION, PlayerSwipe.flyOutPx(size, TrackDirection.NEXT), 0.01f)
        assertEquals(size * PlayerSwipe.FLY_OUT_FRACTION, PlayerSwipe.flyOutPx(size, TrackDirection.PREVIOUS), 0.01f)
        // 表示上の送り出し距離 = flyOutPx × FOLLOW。以前（1.12辺）より狭く、0.5辺以上は動く。
        val visual = abs(PlayerSwipe.flyOutPx(size, TrackDirection.NEXT)) * PlayerSwipe.FOLLOW
        assertTrue("以前より狭い: $visual", visual < size * 1.0f)
        assertTrue("小さすぎない: $visual", visual > size * 0.5f)
    }

    @Test
    fun `ドラッグ中のジャケットの移動は指より控えめで上限がある`() {
        val size = 800f
        // 指の移動 × FOLLOW（1:1 ではない）
        assertEquals(100f * PlayerSwipe.FOLLOW, PlayerSwipe.dragTranslationPx(100f), 0.001f)
        assertTrue("1未満の追従: ${PlayerSwipe.FOLLOW}", PlayerSwipe.FOLLOW in 0.5f..0.9f)
        // しきい値（56dp）を動かしたときの表示上の移動は以前（56dp）より小さい
        assertEquals(56f * PlayerSwipe.FOLLOW, PlayerSwipe.dragTranslationPx(56f), 0.001f)
        assertTrue(PlayerSwipe.dragTranslationPx(56f) < 56f)
        // 指の移動量はジャケットの一辺の MAX_DRAG_FRACTION まで
        assertEquals(size * PlayerSwipe.MAX_DRAG_FRACTION, PlayerSwipe.clampDragPx(size * 5f, size), 0.001f)
        assertEquals(-size * PlayerSwipe.MAX_DRAG_FRACTION, PlayerSwipe.clampDragPx(-size * 5f, size), 0.001f)
        assertEquals(10f, PlayerSwipe.clampDragPx(10f, size), 0.001f)
        // 表示上の最大移動は以前（1辺）より狭い（0.8 × 0.72 = 0.576辺）
        val maxVisual = PlayerSwipe.dragTranslationPx(PlayerSwipe.clampDragPx(size * 5f, size))
        assertTrue("最大移動が1辺未満: $maxVisual", maxVisual < size * 0.6f)
        assertTrue("最大移動が0.4辺以上: $maxVisual", maxVisual > size * 0.4f)
        // おかしな値でも落ちない
        assertEquals(0f, PlayerSwipe.clampDragPx(Float.NaN, size), 0.0001f)
        assertEquals(0f, PlayerSwipe.dragTranslationPx(Float.POSITIVE_INFINITY), 0.0001f)
    }

    @Test
    fun `次へは右から入り左へ抜ける`() {
        val width = 800f
        val enter = PlayerSwipe.enterOffsetPx(TrackDirection.NEXT, width)
        val exit = PlayerSwipe.exitOffsetPx(TrackDirection.NEXT, width)
        assertTrue("右（正）から入る: $enter", enter > 0)
        assertTrue("左（負）へ抜ける: $exit", exit < 0)
    }

    @Test
    fun `前へは左から入り右へ抜ける`() {
        val width = 800f
        val enter = PlayerSwipe.enterOffsetPx(TrackDirection.PREVIOUS, width)
        val exit = PlayerSwipe.exitOffsetPx(TrackDirection.PREVIOUS, width)
        assertTrue("左（負）から入る: $enter", enter < 0)
        assertTrue("右（正）へ抜ける: $exit", exit > 0)
    }

    @Test
    fun `曲情報の動きはジャケットより控えめ`() {
        val width = 800f
        assertTrue(
            "入ってくる動き",
            kotlin.math.abs(PlayerSwipe.infoEnterOffsetPx(TrackDirection.NEXT, width)) <
                kotlin.math.abs(PlayerSwipe.enterOffsetPx(TrackDirection.NEXT, width))
        )
        assertTrue(
            "抜けていく動き",
            kotlin.math.abs(PlayerSwipe.infoExitOffsetPx(TrackDirection.NEXT, width)) <
                kotlin.math.abs(PlayerSwipe.exitOffsetPx(TrackDirection.NEXT, width))
        )
    }

    @Test
    fun `ドラッグ中は動かすほど少し縮む`() {
        val rest = PlayerSwipe.dragScale(0f, threshold)
        val half = PlayerSwipe.dragScale(-threshold * 0.5f, threshold)
        val full = PlayerSwipe.dragScale(threshold, threshold)
        assertEquals(1f, rest, 0.0001f)
        assertTrue("半分で少し縮む: $half", half < rest)
        assertTrue("しきい値でいちばん縮む: $full", full < half)
        assertTrue("縮みすぎない: $full", full > 0.9f)
        // 左右どちらでも同じ
        assertEquals(full, PlayerSwipe.dragScale(-threshold, threshold), 0.0001f)
    }

    @Test
    fun `ドラッグ中は向きに合わせて傾き、上限で頭打ち`() {
        val width = 800f
        assertTrue("左へ動かすと左へ傾く", PlayerSwipe.dragRotationDeg(-200f, width) < 0f)
        assertTrue("右へ動かすと右へ傾く", PlayerSwipe.dragRotationDeg(200f, width) > 0f)
        assertEquals(
            PlayerSwipe.MAX_ROTATION_DEG,
            PlayerSwipe.dragRotationDeg(width * 10f, width),
            0.0001f
        )
        assertEquals(
            -PlayerSwipe.MAX_ROTATION_DEG,
            PlayerSwipe.dragRotationDeg(-width * 10f, width),
            0.0001f
        )
    }

    @Test
    fun `向きの反転`() {
        assertEquals(TrackDirection.PREVIOUS, TrackDirection.NEXT.opposite())
        assertEquals(TrackDirection.NEXT, TrackDirection.PREVIOUS.opposite())
    }
}
