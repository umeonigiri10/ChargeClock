package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.6.7: 端からスワイプして戻るときの画面の追従。
 *
 * 依頼：「あと戻るアニメーションを追加して」。
 * 予測型戻るの進み具合（0f〜1f）から、縮小・横ずれ・角丸・薄さを決める値を確かめる。
 */
class BackGestureMotionTest {

    @Test
    fun `進み具合は0から1に丸める`() {
        assertEquals(0f, BackGestureMotion.progress(-0.5f), 0.0001f)
        assertEquals(0.5f, BackGestureMotion.progress(0.5f), 0.0001f)
        assertEquals(1f, BackGestureMotion.progress(1.7f), 0.0001f)
    }

    @Test
    fun `指を動かしていないときは元の大きさのまま`() {
        assertEquals(1f, BackGestureMotion.scale(0f), 0.0001f)
        assertEquals(0f, BackGestureMotion.shiftDp(0f), 0.0001f)
        assertEquals(0f, BackGestureMotion.cornerRadiusDp(0f), 0.0001f)
        assertEquals(1f, BackGestureMotion.alpha(0f), 0.0001f)
    }

    @Test
    fun `戻りきったときは控えめに縮小して右へずれる`() {
        assertEquals(1f - BackGestureMotion.MAX_SCALE_REDUCTION, BackGestureMotion.scale(1f), 0.0001f)
        assertEquals(BackGestureMotion.MAX_SHIFT_DP, BackGestureMotion.shiftDp(1f), 0.0001f)
        assertEquals(
            BackGestureMotion.MAX_CORNER_RADIUS_DP,
            BackGestureMotion.cornerRadiusDp(1f),
            0.0001f
        )
        assertEquals(1f - BackGestureMotion.MAX_ALPHA_REDUCTION, BackGestureMotion.alpha(1f), 0.0001f)
        // 縮小は 8% まで、ずれは 24dp まで（時計や歌詞が読みにくくならない範囲）。
        assertTrue(BackGestureMotion.MAX_SCALE_REDUCTION in 0.01f..0.12f)
        assertTrue(BackGestureMotion.MAX_SHIFT_DP in 8f..40f)
    }

    @Test
    fun `途中は進み具合に比例して動く`() {
        assertEquals(0.5f * -BackGestureMotion.MAX_SCALE_REDUCTION + 1f, BackGestureMotion.scale(0.5f), 0.0001f)
        assertEquals(BackGestureMotion.MAX_SHIFT_DP / 2f, BackGestureMotion.shiftDp(0.5f), 0.0001f)
        assertEquals(
            BackGestureMotion.MAX_CORNER_RADIUS_DP / 2f,
            BackGestureMotion.cornerRadiusDp(0.5f),
            0.0001f
        )
    }

    @Test
    fun `進み具合が増えるほど縮小とずれも大きくなる`() {
        var previousScale = BackGestureMotion.scale(0f)
        var previousShift = BackGestureMotion.shiftDp(0f)
        var previousAlpha = BackGestureMotion.alpha(0f)
        for (step in 1..10) {
            val p = step / 10f
            val scale = BackGestureMotion.scale(p)
            val shift = BackGestureMotion.shiftDp(p)
            val alpha = BackGestureMotion.alpha(p)
            assertTrue(scale <= previousScale)
            assertTrue(shift >= previousShift)
            assertTrue(alpha <= previousAlpha)
            previousScale = scale
            previousShift = shift
            previousAlpha = alpha
        }
    }
}
