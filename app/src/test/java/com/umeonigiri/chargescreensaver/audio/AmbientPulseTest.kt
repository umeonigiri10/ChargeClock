package com.umeonigiri.chargescreensaver.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.8.1: 音に合わせて動くアンビエントの計算。
 *
 * 依頼：「あとアンビエントをもう少し強化したい」「たとえば音に合わせて動くとか」。
 *
 *  - 低音＝左端の数本、中高音＝右端の数本、全体＝すべての平均
 *  - 無音（すべて0）のときは静止
 *  - フレームごとの値は、上がるのは速く・下がるのはゆっくり追いかける
 */
class AmbientPulseTest {

    private fun levels(vararg values: Float) = values

    // ------------------------------------------------------------------ 帯域

    @Test
    fun `低音は左端の数本の平均`() {
        // 6本 → 低音は2本（0.8, 0.6）
        assertEquals(0.7f, AmbientAudioBands.bass(levels(0.8f, 0.6f, 0.1f, 0.1f, 0.1f, 0.1f)), 0.0001f)
    }

    @Test
    fun `中高音は右端の数本の平均`() {
        assertEquals(0.3f, AmbientAudioBands.treble(levels(0.1f, 0.1f, 0.1f, 0.1f, 0.2f, 0.4f)), 0.0001f)
    }

    @Test
    fun `全体のエネルギーはすべての平均`() {
        assertEquals(0.2f, AmbientAudioBands.energy(levels(0f, 0f, 0f, 0f, 0.6f, 0.6f)), 0.0001f)
    }

    @Test
    fun `バーの本数が少なくても最低1本は低音に使う`() {
        assertEquals(1, AmbientAudioBands.bassBandCount(3))
        assertEquals(1, AmbientAudioBands.bassBandCount(1))
        assertEquals(0, AmbientAudioBands.bassBandCount(0))
        assertEquals(0.4f, AmbientAudioBands.bass(levels(0.4f)), 0.0001f)
        assertEquals(0.4f, AmbientAudioBands.treble(levels(0.4f)), 0.0001f)
    }

    @Test
    fun `空の配列はすべて0`() {
        assertEquals(0f, AmbientAudioBands.bass(FloatArray(0)), 0f)
        assertEquals(0f, AmbientAudioBands.treble(FloatArray(0)), 0f)
        assertEquals(0f, AmbientAudioBands.energy(FloatArray(0)), 0f)
        assertTrue(AmbientAudioBands.pulseOf(FloatArray(0)).isStill)
    }

    @Test
    fun `壊れた値（NaN・Inf・範囲外）は0として扱う`() {
        val pulse = AmbientAudioBands.pulseOf(
            floatArrayOf(Float.NaN, 2f, -1f, 0.5f, Float.POSITIVE_INFINITY, 0f)
        )
        assertTrue(pulse.bass in 0f..1f)
        assertTrue(pulse.energy in 0f..1f)
        assertTrue(pulse.sway in -1f..1f)
    }

    // ------------------------------------------------------------------ 音の写し方

    @Test
    fun `無音は静止`() {
        val pulse = AmbientAudioBands.pulseOf(FloatArray(6))
        assertTrue(pulse.isStill)
        assertEquals(0f, pulse.bass, 0f)
        assertEquals(0f, pulse.energy, 0f)
        assertEquals(0f, pulse.sway, 0f)
    }

    @Test
    fun `低音が強いと光が大きく動き、揺れは低音側へ寄る`() {
        val pulse = AmbientAudioBands.pulseOf(levels(0.9f, 0.8f, 0.05f, 0.05f, 0.05f, 0.05f))
        assertTrue("低音で脈打つ", pulse.bass > 0.6f)
        assertTrue("揺れはマイナス（左）", pulse.sway < 0f)
    }

    @Test
    fun `中高音が強いと揺れは逆側へ`() {
        val pulse = AmbientAudioBands.pulseOf(levels(0.05f, 0.05f, 0.05f, 0.05f, 0.8f, 0.9f))
        assertTrue(pulse.sway > 0f)
        assertTrue("低音は控えめ", pulse.bass < 0.3f)
    }

    @Test
    fun `小さい音でも見えるように少し持ち上げる`() {
        val pulse = AmbientAudioBands.pulseOf(levels(0.25f, 0.25f, 0.25f, 0.25f, 0.25f, 0.25f))
        assertTrue("0.25 より大きい", pulse.bass > 0.25f)
        assertTrue("持ち上げすぎない", pulse.bass < 0.5f)
    }

    // ------------------------------------------------------------------ 補間

    @Test
    fun `時刻0では動かさない（最初のフレームで飛ばない）`() {
        val animator = AmbientPulseAnimator()
        assertEquals(0f, animator.approach(0f, 1f, 0f), 0f)
    }

    @Test
    fun `上がりは下がりより速い`() {
        val animator = AmbientPulseAnimator()
        val rising = animator.approach(0f, 1f, 50f)
        val falling = animator.approach(1f, 0f, 50f)
        assertTrue("上がりのほうが進んでいる", rising > 1f - falling)
    }

    @Test
    fun `目標を追い越さない`() {
        val animator = AmbientPulseAnimator()
        var value = 0f
        repeat(200) { value = animator.approach(value, 0.8f, 16f) }
        assertTrue(value <= 0.8f + 0.0001f)
        assertEquals(0.8f, value, 0.0001f)
    }

    @Test
    fun `時間の上限を超える進みは丸める（止まっていた後に飛ばない）`() {
        val animator = AmbientPulseAnimator()
        val hugeStep = animator.approach(0f, 1f, 10_000f)
        val clampedStep = animator.approach(0f, 1f, AmbientPulseAnimator.MAX_STEP_MS)
        assertEquals(clampedStep, hugeStep, 0.0001f)
    }

    @Test
    fun `無音が続くと静かに静止へ戻る`() {
        val animator = AmbientPulseAnimator()
        // まず音がある状態
        repeat(30) { animator.advance(levels(0.8f, 0.7f, 0.3f, 0.2f, 0.1f, 0.1f), 16f) }
        assertFalse(animator.pulse.isStill)
        // 無音を3秒（約190フレーム）流す
        repeat(200) { animator.advance(FloatArray(6), 16f) }
        assertTrue("点滅せず0へ戻る", animator.pulse.isStill)
        assertEquals(0f, animator.pulse.bass, 0.004f)
    }

    @Test
    fun `reset ですぐ静止に戻る`() {
        val animator = AmbientPulseAnimator()
        animator.advance(levels(1f, 1f, 1f, 1f, 1f, 1f), 100f)
        animator.reset()
        assertTrue(animator.pulse.isStill)
    }

    @Test
    fun `バネのようにガクつかない（1フレームで急に全振りしない）`() {
        val animator = AmbientPulseAnimator()
        val first = animator.advance(levels(1f, 1f, 1f, 1f, 1f, 1f), 16f)
        assertTrue("1フレームでは半分未満", first.bass < 0.5f)
        assertTrue(first.bass > 0f)
    }
}
