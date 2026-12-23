package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.3.1: 再生バーの波の移動速度。
 *
 * material3 1.5.0 の `LinearWavyProgressIndicator` は `waveSpeed`（1秒に進む dp）を持ち、
 * 既定値は `wavelength`（＝1秒に1波長）。実機で波の移動が速かったため、
 * 波長はそのままに速さだけ半分へ落としたことを確かめる。
 */
class WaveMotionTest {

    @Test
    fun `波の速さは既定の半分`() {
        assertEquals(14f, WaveMotion.speedDp(), 0.001f)
        assertEquals(0.5f, WaveMotion.wavelengthsPerSecond(), 0.001f)
        assertEquals(WaveMotion.WAVELENGTH_DP, WaveMotion.speedDp() / WaveMotion.wavelengthsPerSecond(), 0.001f)
    }

    @Test
    fun `既定（波長と同じ速さ）より遅い`() {
        assertTrue(WaveMotion.speedDp() < WaveMotion.WAVELENGTH_DP)
        // 波長は v1.2.0 から変えない
        assertEquals(28f, WaveMotion.WAVELENGTH_DP, 0f)
    }

    @Test
    fun `10dpから15dpの落ち着いた速さに収まる`() {
        assertTrue(WaveMotion.speedDp() in 10f..15f)
    }

    @Test
    fun `Dpの値も同じ速さを指す`() {
        assertEquals(WaveMotion.speedDp(), WaveMotion.speed.value, 0f)
        assertEquals(WaveMotion.WAVELENGTH_DP, WaveMotion.wavelength.value, 0f)
    }
}
