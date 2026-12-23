package com.umeonigiri.chargescreensaver.ui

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
    fun `送り出す距離はジャケットの幅を超えて画面の外まで`() {
        val size = 800f
        assertEquals(-size * PlayerSwipe.FLY_OUT_FRACTION, PlayerSwipe.flyOutPx(size, TrackDirection.NEXT), 0.01f)
        assertEquals(size * PlayerSwipe.FLY_OUT_FRACTION, PlayerSwipe.flyOutPx(size, TrackDirection.PREVIOUS), 0.01f)
        assertTrue("幅の外まで抜ける", PlayerSwipe.FLY_OUT_FRACTION > 1f)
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
