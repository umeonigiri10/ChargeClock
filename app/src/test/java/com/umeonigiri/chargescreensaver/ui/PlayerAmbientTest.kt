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

    // ---- v2.5.23: 暗転はぼかし（PlayerGlass）と同じ進行カーブ ----

    @Test
    fun `v2_5_23_暗転はぼかしと同じカーブで進む`() {
        assertEquals(PlayerGlass.DEAD_ZONE, PlayerAmbient.DRAG_DEAD_ZONE, 1e-6f)
        for (ratio in listOf(0.05f, 0.15f, 0.25f, 0.5f, 0.6f, 0.75f, 0.9f, 1f, 1.8f)) {
            val expected = 1f - (1f - PlayerAmbient.DRAG_MIN_FADE) * PlayerGlass.progressOfRatio(ratio)
            assertEquals("比 $ratio", expected, PlayerAmbient.dragFade(ratio), 1e-5f)
            assertEquals("逆方向も同じ: $ratio", expected, PlayerAmbient.dragFade(-ratio), 1e-5f)
        }
    }

    @Test
    fun `v2_5_23_半分までは背景がほぼ明るいまま_終盤でじわっと暗くなる`() {
        // ぼかしと同じく、遊びの内側・4分の1・半分はほぼ変化なし。
        assertEquals(1f, PlayerAmbient.dragFade(0.15f), 1e-6f)
        assertTrue("4分の1: ${PlayerAmbient.dragFade(0.25f)}", PlayerAmbient.dragFade(0.25f) > 0.999f)
        assertTrue("半分: ${PlayerAmbient.dragFade(0.5f)}", PlayerAmbient.dragFade(0.5f) > 0.985f)
        // 7割5分で少し暗くなり、9割でしっかり暗くなり、しきい値で従来の最低の濃さへ。
        assertTrue("75%: ${PlayerAmbient.dragFade(0.75f)}", PlayerAmbient.dragFade(0.75f) in 0.80f..0.90f)
        assertTrue("90%: ${PlayerAmbient.dragFade(0.9f)}", PlayerAmbient.dragFade(0.9f) in 0.50f..0.62f)
        assertEquals(PlayerAmbient.DRAG_MIN_FADE, PlayerAmbient.dragFade(1f), 1e-5f)
    }

    @Test
    fun `v2_5_23_暗転の解除は進み具合から比を逆算してなめらかに立ち上がる`() {
        // 保持中（しきい値以上）は完全に暗転。解除アニメは進み具合 1 → 0 で明るさが直線的に戻る。
        for (p in listOf(0.9f, 0.75f, 0.5f, 0.25f, 0.1f, 0f)) {
            val ratio = PlayerGlass.ratioForProgress(p)
            val expected = 1f - (1f - PlayerAmbient.DRAG_MIN_FADE) * p
            assertEquals("進み具合 $p", expected, PlayerAmbient.dragFade(ratio), 1e-4f)
        }
        assertEquals(1f, PlayerAmbient.dragFade(PlayerGlass.ratioForProgress(0f)), 1e-5f)
        assertEquals(
            PlayerAmbient.DRAG_MIN_FADE,
            PlayerAmbient.dragFade(PlayerGlass.ratioForProgress(1f)),
            1e-5f
        )
    }
}
