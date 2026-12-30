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
        // v1.9.3〜v1.9.6 の smoothstep なら 0.44、v1.9.7 の3乗なら 0.11、v2.5.18 の4乗は 0.04。
        // v2.5.23 の5乗＋遊び15%では、半分の距離では 0.012 ほどしか曇らない。
        val half = PlayerGlass.progress(threshold * 0.5f, threshold)
        assertTrue("動かしはじめが遠すぎる: $half", half < 0.02f)
        assertTrue("まったく曇らない: $half", half > 0.005f)
        val quarter = PlayerGlass.progress(threshold * 0.25f, threshold)
        assertTrue("4分の1ではほとんど曇らない: $quarter", quarter < 0.001f)
        // 立ち上がりがゆっくりで、しきい値の手前で一気に濃くなる。
        assertTrue(
            "右半分で濃くなっていない",
            PlayerGlass.progress(threshold * 0.9f, threshold) > half * 3f
        )
    }

    @Test
    fun `曇りのカーブは5乗（4乗より立ち上がりが緩やか）`() {
        for (ratio in listOf(0.2f, 0.4f, 0.6f, 0.8f, 0.9f)) {
            val t = ((ratio - PlayerGlass.DEAD_ZONE) / (1f - PlayerGlass.DEAD_ZONE)).coerceIn(0f, 1f)
            assertEquals("比 $ratio", t * t * t * t * t, PlayerGlass.progress(threshold * ratio, threshold), 1e-5f)
        }
    }

    // ------------------------------------- v2.5.18: ぼかしの立ち上がりをさらにゆっくりに

    @Test
    fun `v2_5_23の遊びは15パーセントで5乗カーブ`() {
        assertEquals(0.15f, PlayerGlass.DEAD_ZONE, 1e-6f)
        assertEquals(5, PlayerGlass.CURVE_POWER)
        // 遊びの内側はちょうど 0。
        assertEquals(0f, PlayerGlass.progress(threshold * 0.15f, threshold), 1e-6f)
        assertEquals(0f, PlayerGlass.progress(threshold * 0.149f, threshold), 1e-6f)
        assertTrue(PlayerGlass.progress(threshold * 0.151f, threshold) >= 0f)
    }

    @Test
    fun `v2_5_23は同じスライド量ならv2_5_18の4乗カーブより曇らない`() {
        // v2.5.18: 遊び 8%・4乗。
        fun previous(ratio: Float): Float {
            val t = ((ratio - 0.08f) / 0.92f).coerceIn(0f, 1f)
            return t * t * t * t
        }
        for (ratio in listOf(0.1f, 0.25f, 0.5f, 0.7f, 0.8f, 0.9f)) {
            val now = PlayerGlass.progress(threshold * ratio, threshold)
            val before = previous(ratio)
            assertTrue("比 $ratio: $now は $before より小さいはず", now < before)
        }
        // しきい値で最大・送り出しで最大のままは従来どおり。
        assertEquals(1f, PlayerGlass.progress(threshold, threshold), 1e-6f)
        assertEquals(1f, PlayerGlass.progress(threshold * 2f, threshold), 1e-6f)
        // ぼかし・霞みの最大値は変えない。
        assertEquals(14f, PlayerGlass.MAX_BLUR_DP, 1e-6f)
        assertEquals(0.20f, PlayerGlass.MAX_VEIL_ALPHA, 1e-6f)
    }

    @Test
    fun `v2_5_23の代表的な割合での進み具合`() {
        // 25%・50%・75%・90%・100%
        assertEquals(0.00002f, PlayerGlass.progress(threshold * 0.25f, threshold), 1e-5f)
        assertEquals(0.012f, PlayerGlass.progress(threshold * 0.5f, threshold), 0.002f)
        assertEquals(0.175f, PlayerGlass.progress(threshold * 0.75f, threshold), 0.005f)
        assertEquals(0.535f, PlayerGlass.progress(threshold * 0.9f, threshold), 0.005f)
        assertEquals(1f, PlayerGlass.progress(threshold, threshold), 1e-6f)
    }

    // ------------------------------------- v2.5.23: 暗転と共通の進行カーブ

    @Test
    fun `比から作る進み具合はpx版と同じ`() {
        for (ratio in listOf(-0.9f, 0f, 0.2f, 0.5f, 0.75f, 1f, 1.7f)) {
            assertEquals(
                "比 $ratio",
                PlayerGlass.progressOfRatio(ratio),
                PlayerGlass.progress(threshold * ratio, threshold),
                1e-6f
            )
        }
        assertEquals(0f, PlayerGlass.progressOfRatio(Float.NaN), 1e-6f)
        assertEquals(1f, PlayerGlass.progressOfRatio(Float.POSITIVE_INFINITY), 1e-6f)
        assertEquals(0f, PlayerGlass.progressOfRatio(PlayerGlass.DEAD_ZONE), 1e-6f)
    }

    @Test
    fun `進み具合から比への逆算は両方向で一致する`() {
        assertEquals(0f, PlayerGlass.ratioForProgress(0f), 1e-6f)
        assertEquals(1f, PlayerGlass.ratioForProgress(1f), 1e-6f)
        assertEquals(1f, PlayerGlass.ratioForProgress(3f), 1e-6f)
        assertEquals(0f, PlayerGlass.ratioForProgress(Float.NaN), 1e-6f)
        var previous = -1f
        for (p in listOf(0.001f, 0.012f, 0.1f, 0.25f, 0.5f, 0.75f, 0.9f, 1f)) {
            val ratio = PlayerGlass.ratioForProgress(p)
            assertTrue("単調に増える: p=$p ratio=$ratio prev=$previous", ratio > previous)
            assertEquals("逆算した比での進み具合が元に戻る: p=$p", p, PlayerGlass.progressOfRatio(ratio), 1e-4f)
            assertTrue("比は遊びより大きい: p=$p", ratio >= PlayerGlass.DEAD_ZONE)
            assertTrue("比は1以下: p=$p", ratio <= 1f)
            previous = ratio
        }
    }
}
