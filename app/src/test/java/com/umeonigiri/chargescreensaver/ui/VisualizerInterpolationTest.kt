package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.5.2: ビジュアライザーの表示補間（60fps 同期）のユニットテスト。
 *
 * `Visualizer` の FFT は最大 30fps でしか届かないので、描画のたびに目標値へ寄せて
 * 滑らかに見せる部分。[VisualizerInterpolation] は Android に触らない純粋関数。
 */
class VisualizerInterpolationTest {

    private val frame = 1f / 60f

    @Test
    fun `rising is faster than falling at the same distance`() {
        val rising = VisualizerInterpolation.step(0f, 1f, frame)
        val falling = 1f - VisualizerInterpolation.step(1f, 0f, frame)
        assertTrue("rise=$rising fall=$falling", rising > falling)
        // 60fps で上げ 0.30・下げ 0.11 相当
        assertEquals(0.295f, rising, 0.005f)
        assertEquals(0.113f, falling, 0.005f)
    }

    @Test
    fun `the speed does not depend on the frame rate`() {
        // 1フレーム（1/60秒）と、2フレーム（1/120秒×2）がほぼ同じ結果になる
        val one = VisualizerInterpolation.step(0f, 1f, frame)
        var two = 0f
        repeat(2) { two = VisualizerInterpolation.step(two, 1f, frame / 2f) }
        assertEquals(one, two, 0.0005f)

        var three = 0f
        repeat(3) { three = VisualizerInterpolation.step(three, 1f, frame / 3f) }
        assertEquals(one, three, 0.0005f)
    }

    @Test
    fun `a target is reached smoothly within a second`() {
        var value = 0f
        repeat(60) { value = VisualizerInterpolation.step(value, 1f, frame) }
        assertEquals(1f, value, 0.001f)

        // 下がるときも1秒あれば 0 に落ちる
        var down = 1f
        repeat(120) { down = VisualizerInterpolation.step(down, 0f, frame) }
        assertEquals(0f, down, 0.001f)
    }

    @Test
    fun `a long gap does not jump straight to the target`() {
        // アプリが止まっていた・画面が消えていた等の数秒の空白は 0.1 秒として扱う
        val huge = VisualizerInterpolation.step(0f, 1f, 5f)
        val capped = VisualizerInterpolation.step(0f, 1f, VisualizerInterpolation.MAX_STEP_SECONDS)
        assertEquals(capped, huge, 0.0001f)
        assertTrue("a long gap must still move, but not to the top: $huge", huge in 0.5f..1f)
        assertTrue(huge < 1f)
    }

    @Test
    fun `zero time changes nothing`() {
        assertEquals(0.4f, VisualizerInterpolation.step(0.4f, 1f, 0f), 0.0001f)
        assertEquals(0.4f, VisualizerInterpolation.step(0.4f, 0f, -1f), 0.0001f)
        assertEquals(0.4f, VisualizerInterpolation.step(0.4f, 1f, Float.NaN), 0.0001f)
    }

    @Test
    fun `tiny differences snap to the target`() {
        // 差がごく小さいときは目標値そのものにする（毎フレームの微揺れを止める）
        assertEquals(0.5005f, VisualizerInterpolation.step(0.5f, 0.5005f, frame), 0.00001f)
        // 差が大きければ動く
        assertTrue(VisualizerInterpolation.step(0.5f, 1f, frame) > 0.5f)
    }

    @Test
    fun `values are clamped to zero to one and broken input is safe`() {
        val values = listOf(
            VisualizerInterpolation.step(-1f, 2f, frame),
            VisualizerInterpolation.step(2f, -1f, frame),
            VisualizerInterpolation.step(Float.NaN, 1f, frame),
            VisualizerInterpolation.step(0.5f, Float.NaN, frame)
        )
        values.forEach { assertTrue("must stay in range: $it", it.isFinite() && it in 0f..1f) }
    }

    @Test
    fun `the array version updates in place and pads short targets`() {
        val current = floatArrayOf(0f, 1f, 0.5f)
        val returned = VisualizerInterpolation.step(current, floatArrayOf(1f, 0f), frame)
        assertTrue("the same array must be reused", returned === current)
        assertTrue(current[0] > 0f)
        assertTrue(current[1] < 1f)
        // 目標が短いときは 0（無音）として扱う
        assertTrue(current[2] < 0.5f)

        val empty = VisualizerInterpolation.step(FloatArray(0), floatArrayOf(1f), frame)
        assertEquals(0, empty.size)
    }

    @Test
    fun `a steady target settles without visible jitter`() {
        val current = floatArrayOf(0f)
        repeat(120) { VisualizerInterpolation.step(current, floatArrayOf(0.8f), frame) }
        assertEquals(0.8f, current[0], 0.001f)
    }
}
