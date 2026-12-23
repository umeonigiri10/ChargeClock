package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.9.1: ジャケットをスライドしたときの、背景アンビエントの薄れ方。
 *
 * 依頼：「ジャケットをスライドするにつれてアンビエントが薄くなっていったらいいね」。
 *
 *  - 触っていないときは元の濃さ（1.0）
 *  - 指のわずかな動き（遊びの範囲）では変わらない
 *  - 曲送りのしきい値まで動かすと、いちばん薄くなる（消しきらず面影を残す）
 *  - 動かすほど単調に薄くなり、しきい値を超えてもそれ以上は薄くならない
 */
class PlayerAmbientTest {

    @Test
    fun `触っていないときは元の濃さ`() {
        assertEquals(1f, PlayerAmbient.dragFade(0f), 0.0001f)
    }

    @Test
    fun `指のわずかな動きでは薄くならない`() {
        assertEquals(1f, PlayerAmbient.dragFade(PlayerAmbient.DRAG_DEAD_ZONE / 2f), 0.0001f)
        assertEquals(1f, PlayerAmbient.dragFade(PlayerAmbient.DRAG_DEAD_ZONE), 0.0001f)
    }

    @Test
    fun `しきい値まで動かすといちばん薄くなる`() {
        assertEquals(PlayerAmbient.DRAG_MIN_FADE, PlayerAmbient.dragFade(1f), 0.0001f)
        // 送り出したあと（しきい値の2倍）も同じ濃さ（それ以上は薄くしない）
        assertEquals(PlayerAmbient.DRAG_MIN_FADE, PlayerAmbient.dragFade(2f), 0.0001f)
    }

    @Test
    fun `逆方向でも同じように薄くなる`() {
        assertEquals(PlayerAmbient.dragFade(0.6f), PlayerAmbient.dragFade(-0.6f), 0.0001f)
    }

    @Test
    fun `動かすほど単調に薄くなる`() {
        var previous = 1f
        var ratio = 0f
        while (ratio <= 1.0001f) {
            val fade = PlayerAmbient.dragFade(ratio)
            assertTrue("薄くなる: ratio=$ratio fade=$fade prev=$previous", fade <= previous + 0.0001f)
            assertTrue("濃さは 0..1: $fade", fade in 0f..1f)
            previous = fade
            ratio += 0.05f
        }
        assertTrue("最後はしきい値の濃さ", previous <= PlayerAmbient.DRAG_MIN_FADE + 0.0001f)
    }

    @Test
    fun `薄れきって見えなくならない`() {
        assertTrue("面影は残す", PlayerAmbient.DRAG_MIN_FADE > 0f)
        assertTrue("十分に薄い", PlayerAmbient.DRAG_MIN_FADE < 0.3f)
    }

    @Test
    fun `おかしな値でも落ちない`() {
        assertEquals(1f, PlayerAmbient.dragFade(Float.NaN), 0.0001f)
        assertEquals(PlayerAmbient.DRAG_MIN_FADE, PlayerAmbient.dragFade(Float.POSITIVE_INFINITY), 0.0001f)
    }

    @Test
    fun `指の移動量からしきい値を1とした比を作る`() {
        assertEquals(1f, PlayerAmbient.dragRatio(56f, 56f), 0.0001f)
        assertEquals(0.5f, PlayerAmbient.dragRatio(28f, 56f), 0.0001f)
        assertEquals(-0.5f, PlayerAmbient.dragRatio(-28f, 56f), 0.0001f)
        // しきい値が分からないときは触っていない扱い
        assertEquals(0f, PlayerAmbient.dragRatio(40f, 0f), 0.0001f)
        assertEquals(0f, PlayerAmbient.dragRatio(Float.NaN, 56f), 0.0001f)
    }
}
