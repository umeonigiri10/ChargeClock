package com.umeonigiri.chargescreensaver.ui

import androidx.compose.ui.unit.dp

/**
 * 再生バーの波の動き（v1.3.1）。
 *
 * material3 1.5.0 の `LinearWavyProgressIndicator` の `waveSpeed` は
 * 「1秒あたりに波が進む dp」で、既定値は `wavelength`（＝1秒に1波長）。
 * 実機で「波の移動が速い」という指摘があったため、波長はそのままに
 * 速さだけ半分（14dp/秒 = 0.45波長/秒）へ落とす。
 */
internal object WaveMotion {

    /** 波の長さ（dp）。v1.2.0 から変更なし。 */
    const val WAVELENGTH_DP = 28f

    /** 既定（1秒に1波長 = 28dp/秒）に対する速さ。0.5 で半分。 */
    const val SPEED_RATIO = 0.5f

    val wavelength = WAVELENGTH_DP.dp

    /** `waveSpeed` に渡す速さ。 */
    val speed = (WAVELENGTH_DP * SPEED_RATIO).dp

    /** 1秒あたりに進む波の長さ（dp）。 */
    fun speedDp(): Float = WAVELENGTH_DP * SPEED_RATIO

    /** 1秒あたりに進む波長の数（既定 1.0）。 */
    fun wavelengthsPerSecond(): Float = SPEED_RATIO
}
