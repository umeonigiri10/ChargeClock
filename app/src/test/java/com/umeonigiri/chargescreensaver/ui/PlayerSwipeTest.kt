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
    fun `v2_5_23_送り出しはジャケット全体が画面の外へ抜けきる距離まで動かす`() {
        val size = 800f
        // 横画面の左ペイン想定: 中心から画面端まで 520px（一辺 800 のジャケット）。
        val edge = 520f
        val next = PlayerSwipe.flyOutPx(size, TrackDirection.NEXT, edge)
        val prev = PlayerSwipe.flyOutPx(size, TrackDirection.PREVIOUS, edge)
        assertTrue("次へは左（負）: $next", next < 0f)
        assertTrue("前へは右（正）: $prev", prev > 0f)
        // 表示上の移動 = flyOutPx × FOLLOW。傾きで外へはみ出す半幅＋余白まで含めて画面端の外へ。
        val halfExtent = PlayerSwipe.rotatedHalfExtentPx(size)
        val margin = size * PlayerSwipe.FLY_OUT_MARGIN_FRACTION
        val visualNext = abs(next) * PlayerSwipe.FOLLOW
        val visualPrev = abs(prev) * PlayerSwipe.FOLLOW
        assertTrue("左へ抜けきる: $visualNext", visualNext >= edge + halfExtent + margin - 0.01f)
        assertTrue("右へ抜けきる: $visualPrev", visualPrev >= edge + halfExtent + margin - 0.01f)
        assertEquals(visualNext, visualPrev, 0.01f)
        // ジャケットの右端（左へ抜けるときの最後の一点）は画面の外（余白 0 未満）にある。
        assertTrue("画面外へ出ている", edge - visualNext + halfExtent <= 0f)
        // 以前（v2.5.22）の 0.81 辺では画面端に 4 割近く残っていたことの確認。
        val oldVisual = size * 1.12f * PlayerSwipe.FOLLOW
        assertTrue("旧距離では残る: ${edge - oldVisual + halfExtent}", edge - oldVisual + halfExtent > 0f)
    }

    @Test
    fun `v2_5_23_画面端までの距離が分からないときは一辺基準の保険で画面外へ出す`() {
        val size = 800f
        val next = PlayerSwipe.flyOutPx(size, TrackDirection.NEXT)
        assertTrue("左（負）: $next", next < 0f)
        val visual = abs(next) * PlayerSwipe.FOLLOW
        // 一辺の 1.12 倍の距離 ＋ 傾きの半幅 ＋ 余白 → 以前（0.81 辺）より十分遠い。
        assertTrue("以前より遠い: $visual", visual > size * 1.12f)
        assertEquals(
            -PlayerSwipe.flyOutTranslationPx(size, size * PlayerSwipe.FLY_OUT_FRACTION) / PlayerSwipe.FOLLOW,
            next,
            0.01f
        )
        // おかしな入力でも落ちない
        assertEquals(
            -PlayerSwipe.flyOutTranslationPx(size, size * PlayerSwipe.FLY_OUT_FRACTION) / PlayerSwipe.FOLLOW,
            PlayerSwipe.flyOutPx(size, TrackDirection.NEXT, Float.NaN),
            0.01f
        )
        assertTrue("一辺0でも有限", PlayerSwipe.flyOutPx(0f, TrackDirection.NEXT, 100f).isFinite())
    }

    @Test
    fun `v2_5_23_傾きで外へはみ出す半幅は一辺の約1_13倍の半分`() {
        assertEquals(400f * 1.12944f, PlayerSwipe.rotatedHalfExtentPx(800f), 0.1f)
        assertEquals(0f, PlayerSwipe.rotatedHalfExtentPx(0f), 0.001f)
        assertEquals(0f, PlayerSwipe.rotatedHalfExtentPx(Float.NaN), 0.001f)
        assertEquals(
            PlayerSwipe.rotatedHalfExtentPx(800f) + 800f * PlayerSwipe.FLY_OUT_MARGIN_FRACTION,
            PlayerSwipe.flyOutTranslationPx(800f, 0f),
            0.01f
        )
    }

    @Test
    fun `v2_5_23_送り出しの時間は距離に比例して下限と上限に収まる`() {
        val size = 800f
        // 1辺ぶんの表示移動で基準の 235ms。
        val oneSideDrag = size / PlayerSwipe.FOLLOW
        assertEquals(235, PlayerSwipe.flyOutDurationMs(oneSideDrag, size))
        // 短い距離は下限 140ms、長い距離は上限 420ms。
        assertTrue(PlayerSwipe.flyOutDurationMs(1f, size) >= PlayerSwipe.FLY_OUT_MIN_MS)
        assertEquals(PlayerSwipe.FLY_OUT_MIN_MS, PlayerSwipe.flyOutDurationMs(1f, size))
        assertEquals(PlayerSwipe.FLY_OUT_MAX_MS, PlayerSwipe.flyOutDurationMs(size * 8f, size))
        // 距離が増えるほど長くなる（上限までは単調）。
        val near = PlayerSwipe.flyOutDurationMs(size * 1.0f, size)
        val far = PlayerSwipe.flyOutDurationMs(size * 2.0f, size)
        assertTrue("$near → $far", far > near)
        // おかしな値でも落ちない
        assertEquals(PlayerSwipe.FLY_OUT_MIN_MS, PlayerSwipe.flyOutDurationMs(Float.NaN, size))
        assertEquals(PlayerSwipe.FLY_OUT_MIN_MS, PlayerSwipe.flyOutDurationMs(size, 0f))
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
