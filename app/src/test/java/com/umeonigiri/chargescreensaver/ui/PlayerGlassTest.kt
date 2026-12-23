package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.9.3: ジャケット横スライド時の「すりガラス風」の曇り。
 *
 * 依頼：「ジャケット横スライド時の『すりガラス風』曇り表現」。
 * 指の移動量（曲送りのしきい値を1とする比）に、ぼかしと白い霞みが
 * どう連動するかを、端末なしで確かめる。
 */
class PlayerGlassTest {

    private val threshold = 100f

    @Test
    fun `触っていないときは曇らない`() {
        assertEquals(0f, PlayerGlass.progress(0f, threshold), 1e-6f)
        assertEquals(0f, PlayerGlass.blurDp(0f), 1e-6f)
        assertEquals(0f, PlayerGlass.veilAlpha(0f), 1e-6f)
    }

    @Test
    fun `しきい値ぶん動かすと最大まで曇る`() {
        assertEquals(1f, PlayerGlass.progress(threshold, threshold), 1e-6f)
        assertEquals(PlayerGlass.MAX_BLUR_DP, PlayerGlass.blurDp(1f), 1e-6f)
        assertEquals(PlayerGlass.MAX_VEIL_ALPHA, PlayerGlass.veilAlpha(1f), 1e-6f)
    }

    @Test
    fun `最大のぼかしは14dpで白は0_2`() {
        assertEquals(14f, PlayerGlass.MAX_BLUR_DP, 1e-6f)
        assertEquals(0.20f, PlayerGlass.MAX_VEIL_ALPHA, 1e-6f)
    }

    @Test
    fun `送り出しでさらに動いても最大のまま`() {
        assertEquals(1f, PlayerGlass.progress(threshold * 4f, threshold), 1e-6f)
        assertEquals(1f, PlayerGlass.progress(-threshold * 4f, threshold), 1e-6f)
    }

    @Test
    fun `左右どちらへ動かしても同じように曇る`() {
        val left = PlayerGlass.progress(-60f, threshold)
        val right = PlayerGlass.progress(60f, threshold)
        assertEquals(left, right, 1e-6f)
        assertTrue("動かせば曇りが出る", left > 0f)
    }

    @Test
    fun `触りはじめの遊びでは曇らない`() {
        assertEquals(0f, PlayerGlass.progress(threshold * 0.03f, threshold), 1e-6f)
    }

    @Test
    fun `動かすほど濃く曇り、なめらかに増える`() {
        var previous = 0f
        for (step in 1..10) {
            val progress = PlayerGlass.progress(threshold * step / 10f, threshold)
            assertTrue("$step/10 で前より曇る（$previous → $progress）", progress >= previous)
            previous = progress
        }
        assertEquals(1f, previous, 1e-6f)
    }

    @Test
    fun `しきい値が分からないときは曇らない`() {
        assertEquals(0f, PlayerGlass.progress(80f, 0f), 1e-6f)
        assertEquals(0f, PlayerGlass.progress(Float.NaN, threshold), 1e-6f)
        assertEquals(0f, PlayerGlass.progress(Float.POSITIVE_INFINITY, threshold), 1e-6f)
    }

    @Test
    fun `範囲外の曇り具合は0から1に丸める`() {
        assertEquals(0f, PlayerGlass.blurDp(-1f), 1e-6f)
        assertEquals(0f, PlayerGlass.veilAlpha(Float.NaN), 1e-6f)
        assertEquals(PlayerGlass.MAX_BLUR_DP, PlayerGlass.blurDp(3f), 1e-6f)
    }

    // ------------------------------------- v1.9.7: 動かしはじめの曇りをゆっくりに

    @Test
    fun `半分まで動かしても、まだほんの少ししか曇らない`() {
        // v1.9.3〜v1.9.6 の smoothstep なら 0.44 まで立ち上がっていた。
        // 3乗にしたので、半分の距離では 0.11 ほどしか曇らない。
        val half = PlayerGlass.progress(threshold * 0.5f, threshold)
        assertTrue("動かしはじめが遠すぎる: $half", half < 0.20f)
        assertTrue("まったく曇らない: $half", half > 0.05f)
        val quarter = PlayerGlass.progress(threshold * 0.25f, threshold)
        assertTrue("4分の1ではほとんど曇らない: $quarter", quarter < 0.05f)
        // 立ち上がりがゆっくりで、しきい値の手前で一気に濃くなる。
        assertTrue(
            "右半分で濃くなっていない",
            PlayerGlass.progress(threshold * 0.9f, threshold) > half * 3f
        )
    }

    @Test
    fun `曇りのカーブは3乗（smoothstepより立ち上がりが緩やか）`() {
        for (ratio in listOf(0.2f, 0.4f, 0.6f, 0.8f)) {
            val t = ((ratio - PlayerGlass.DEAD_ZONE) / (1f - PlayerGlass.DEAD_ZONE)).coerceIn(0f, 1f)
            assertEquals("比 $ratio", t * t * t, PlayerGlass.progress(threshold * ratio, threshold), 1e-5f)
            val smoothstep = t * t * (3f - 2f * t)
            if (ratio < 1f) {
                assertTrue(
                    "smoothstep より緩やかでない（比 $ratio）",
                    PlayerGlass.progress(threshold * ratio, threshold) < smoothstep
                )
            }
        }
    }
}
