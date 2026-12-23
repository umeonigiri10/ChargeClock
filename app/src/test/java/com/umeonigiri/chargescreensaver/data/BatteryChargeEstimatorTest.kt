package com.umeonigiri.chargescreensaver.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BatteryChargeEstimator（v1.0.16 の充電時間推定）の検証。
 * 充電電流からの即時推定、CC/CV の区分求積、履歴とのブレンド、OS 予測の扱いを網羅する。
 */
class BatteryChargeEstimatorTest {

    private val epsilon = 0.01f

    // ---------------------------------------------------------------- CC/CV モデル

    @Test
    fun `factor follows the CC CV curve`() {
        assertEquals(1.0f, BatteryChargeEstimator.factorAt(0f), epsilon)
        assertEquals(1.0f, BatteryChargeEstimator.factorAt(74.9f), epsilon)
        assertEquals(0.80f, BatteryChargeEstimator.factorAt(75f), epsilon)
        assertEquals(0.80f, BatteryChargeEstimator.factorAt(84.9f), epsilon)
        assertEquals(0.45f, BatteryChargeEstimator.factorAt(85f), epsilon)
        assertEquals(0.45f, BatteryChargeEstimator.factorAt(94.9f), epsilon)
        assertEquals(0.20f, BatteryChargeEstimator.factorAt(95f), epsilon)
        assertEquals(0.20f, BatteryChargeEstimator.factorAt(95.1f), epsilon)
        assertEquals(0.20f, BatteryChargeEstimator.factorAt(100f), epsilon)
        // 範囲外は端に丸める
        assertEquals(1.0f, BatteryChargeEstimator.factorAt(-5f), epsilon)
        assertEquals(0.20f, BatteryChargeEstimator.factorAt(140f), epsilon)
    }

    @Test
    fun `cc phase is the fastest part of the charge`() {
        // 100%/h のとき、0→75% は 45分（区間係数 1.0）
        assertEquals(45f, BatteryChargeEstimator.chargeMinutes(0f, 75f, 100f)!!, epsilon)
    }

    @Test
    fun `transition to 80 percent adds the 0_8 factor`() {
        // 75→80% は 5% を 80%/h で割って 3.75分
        val minutes = BatteryChargeEstimator.chargeMinutes(75f, 80f, 100f)!!
        assertEquals(3.75f, minutes, epsilon)
        // 0→80% は 45 + 3.75
        assertEquals(48.75f, BatteryChargeEstimator.chargeMinutes(0f, 80f, 100f)!!, epsilon)
    }

    @Test
    fun `cv and trickle phases dominate the last stretch`() {
        // 80→100%: 80〜85 (5%/80), 85〜95 (10%/45), 95〜100 (5%/20)
        val expected = 5f / 80f * 60f + 10f / 45f * 60f + 5f / 20f * 60f
        assertEquals(expected, BatteryChargeEstimator.chargeMinutes(80f, 100f, 100f)!!, epsilon)
        assertTrue("80%以降は0〜80%より時間がかかる", expected > 30f)
    }

    @Test
    fun `whole charge from zero takes the sum of every segment`() {
        // 0〜75 (45分) + 75〜85 (10%/80) + 85〜95 (10%/45) + 95〜100 (5%/20)
        val expected = 45f + (10f / 80f * 60f) + (10f / 45f * 60f) + (5f / 20f * 60f)
        assertEquals(expected, BatteryChargeEstimator.chargeMinutes(0f, 100f, 100f)!!, epsilon)
    }

    @Test
    fun `charge minutes handles a start inside a segment`() {
        // 50→85% は CC 25% と移行期 10%
        val expected = 25f / 100f * 60f + 10f / 80f * 60f
        assertEquals(expected, BatteryChargeEstimator.chargeMinutes(50f, 85f, 100f)!!, epsilon)
    }

    @Test
    fun `charge minutes returns zero when already past the target`() {
        assertEquals(0f, BatteryChargeEstimator.chargeMinutes(90f, 80f, 50f)!!, epsilon)
        assertEquals(0f, BatteryChargeEstimator.chargeMinutes(80f, 80f, 50f)!!, epsilon)
    }

    @Test
    fun `charge minutes is null for an invalid rate`() {
        assertNull(BatteryChargeEstimator.chargeMinutes(10f, 80f, 0f))
        assertNull(BatteryChargeEstimator.chargeMinutes(10f, 80f, -12f))
        assertNull(BatteryChargeEstimator.chargeMinutes(10f, 80f, Float.NaN))
    }

    @Test
    fun `higher current shortens the estimate`() {
        val slow = BatteryChargeEstimator.chargeMinutes(20f, 100f, 30f)!!
        val fast = BatteryChargeEstimator.chargeMinutes(20f, 100f, 90f)!!
        assertTrue(fast < slow)
    }

    // ---------------------------------------------------------------- 電流からの瞬時ペース

    @Test
    fun `rate from current uses capacity and efficiency`() {
        // 3,000mA / 5,000mAh * 0.92 = 55.2 %/h
        val rate = BatteryChargeEstimator.rateFromCurrent(3_000, 5_000)!!
        assertEquals(55.2f, rate, epsilon)
    }

    @Test
    fun `rate from current falls back to the default capacity`() {
        val rate = BatteryChargeEstimator.rateFromCurrent(3_000, null)!!
        assertEquals(3_000f * 0.92f / 4_500f * 100f, rate, epsilon)
    }

    @Test
    fun `rate from current is null when the current is unknown`() {
        assertNull(BatteryChargeEstimator.rateFromCurrent(null, 5_000))
        assertNull(BatteryChargeEstimator.rateFromCurrent(0, 5_000))
        assertNull(BatteryChargeEstimator.rateFromCurrent(-900, 5_000))
    }

    @Test
    fun `rate from current clamps absurd values`() {
        val huge = BatteryChargeEstimator.rateFromCurrent(20_000, 1_000)!!
        assertEquals(BatteryChargeEstimator.MAX_RATE_PER_HOUR, huge, epsilon)
        val tiny = BatteryChargeEstimator.rateFromCurrent(1, 20_000)!!
        assertEquals(BatteryChargeEstimator.MIN_RATE_PER_HOUR, tiny, epsilon)
    }

    @Test
    fun `custom efficiency is respected but invalid ones fall back`() {
        assertEquals(
            3_000f / 5_000f * 100f,
            BatteryChargeEstimator.rateFromCurrent(3_000, 5_000, 1f)!!,
            epsilon
        )
        assertEquals(
            55.2f,
            BatteryChargeEstimator.rateFromCurrent(3_000, 5_000, 2f)!!,
            epsilon
        )
    }

    // ---------------------------------------------------------------- 履歴とのブレンド

    @Test
    fun `history weight ramps up over the first minutes`() {
        assertEquals(0f, BatteryChargeEstimator.historyWeight(0L), epsilon)
        assertEquals(0f, BatteryChargeEstimator.historyWeight(60_000L), epsilon)
        assertEquals(
            BatteryChargeEstimator.MAX_HISTORY_WEIGHT,
            BatteryChargeEstimator.historyWeight(6 * 60_000L),
            epsilon
        )
        val mid = BatteryChargeEstimator.historyWeight(3 * 60_000L)
        assertTrue(mid > 0f && mid < BatteryChargeEstimator.MAX_HISTORY_WEIGHT)
    }

    @Test
    fun `blend uses current right after plugging in`() {
        val blended = BatteryChargeEstimator.blendRate(
            historyRate = 40f,
            currentRate = 60f,
            historySpanMs = 0L
        )!!
        assertEquals(60f, blended, epsilon)
    }

    @Test
    fun `blend moves toward history as the session goes on`() {
        val blended = BatteryChargeEstimator.blendRate(
            historyRate = 40f,
            currentRate = 60f,
            historySpanMs = 6 * 60_000L
        )!!
        assertEquals(60f - 20f * BatteryChargeEstimator.MAX_HISTORY_WEIGHT, blended, epsilon)
        assertTrue(blended < 60f)
    }

    @Test
    fun `blend uses whichever rate exists`() {
        assertEquals(42f, BatteryChargeEstimator.blendRate(42f, null, 0L)!!, epsilon)
        assertEquals(42f, BatteryChargeEstimator.blendRate(null, 42f, 0L)!!, epsilon)
        assertNull(BatteryChargeEstimator.blendRate(null, null, 0L))
    }

    @Test
    fun `smooth approaches the new value with the EMA alpha`() {
        assertEquals(36f, BatteryChargeEstimator.smooth(20f, 60f)!!, epsilon)
        assertEquals(60f, BatteryChargeEstimator.smooth(null, 60f)!!, epsilon)
        assertEquals(20f, BatteryChargeEstimator.smooth(20f, null)!!, epsilon)
        assertNull(BatteryChargeEstimator.smooth(null, null))
    }

    @Test
    fun `rate from history needs a gain and a minute`() {
        val base = 1_000_000L
        // 2分で2%増 → 60%/h
        val rate = BatteryChargeEstimator.rateFromHistory(
            listOf(
                BatteryChargeEstimator.Sample(base, 40),
                BatteryChargeEstimator.Sample(base + 120_000L, 42)
            ),
            nowMs = base + 120_000L
        )!!
        assertEquals(60f, rate, epsilon)

        // 1分未満はまだ使わない
        assertNull(
            BatteryChargeEstimator.rateFromHistory(
                listOf(
                    BatteryChargeEstimator.Sample(base, 40),
                    BatteryChargeEstimator.Sample(base + 30_000L, 41)
                ),
                nowMs = base + 30_000L
            )
        )
        // 増えていなければ使わない
        assertNull(
            BatteryChargeEstimator.rateFromHistory(
                listOf(
                    BatteryChargeEstimator.Sample(base, 40),
                    BatteryChargeEstimator.Sample(base + 120_000L, 40)
                ),
                nowMs = base + 120_000L
            )
        )
        assertNull(BatteryChargeEstimator.rateFromHistory(emptyList(), base))
    }

    @Test
    fun `history span reflects the sample window`() {
        val samples = listOf(
            BatteryChargeEstimator.Sample(1_000L, 10),
            BatteryChargeEstimator.Sample(4_000L, 11)
        )
        assertEquals(3_000L, BatteryChargeEstimator.historySpanMs(samples))
        assertEquals(0L, BatteryChargeEstimator.historySpanMs(emptyList()))
        assertEquals(0L, BatteryChargeEstimator.historySpanMs(listOf(samples.first())))
    }

    // ---------------------------------------------------------------- 総合推定

    private fun estimate(
        levelPercent: Int = 50,
        isCharging: Boolean = true,
        isFull: Boolean = false,
        isBypassPower: Boolean = false,
        systemMinutesTo100: Int? = null,
        historyRatePerHour: Float? = null,
        currentRatePerHour: Float? = null,
        historySpanMs: Long = 0L,
        previousSmoothedRatePerHour: Float? = null,
        fallbackRatePerHour: Float? = null
    ) = BatteryChargeEstimator.estimate(
        levelPercent = levelPercent,
        isCharging = isCharging,
        isFull = isFull,
        isBypassPower = isBypassPower,
        systemMinutesTo100 = systemMinutesTo100,
        historyRatePerHour = historyRatePerHour,
        currentRatePerHour = currentRatePerHour,
        historySpanMs = historySpanMs,
        previousSmoothedRatePerHour = previousSmoothedRatePerHour,
        fallbackRatePerHour = fallbackRatePerHour
    )

    @Test
    fun `full battery shows reached for both targets`() {
        val result = estimate(levelPercent = 100, isFull = true)
        assertEquals(-1, result.minutesTo80)
        assertEquals(-1, result.minutesTo100)
        assertFalse(result.usedSystemEstimate)
    }

    @Test
    fun `hundred percent counts as full even without the flag`() {
        val result = estimate(levelPercent = 100)
        assertEquals(-1, result.minutesTo80)
        assertEquals(-1, result.minutesTo100)
    }

    @Test
    fun `bypass power shows the paused marker`() {
        val result = estimate(isBypassPower = true)
        assertEquals(-2, result.minutesTo80)
        assertEquals(-2, result.minutesTo100)
    }

    @Test
    fun `on battery shows nothing`() {
        val result = estimate(isCharging = false, currentRatePerHour = 60f)
        assertNull(result.minutesTo80)
        assertNull(result.minutesTo100)
        assertNull(result.ratePerHour)
    }

    @Test
    fun `no rate at all leaves both targets calculating`() {
        val result = estimate()
        assertNull(result.minutesTo80)
        assertNull(result.minutesTo100)
        assertNull(result.ratePerHour)
    }

    @Test
    fun `current rate gives an immediate estimate right after plugging in`() {
        val result = estimate(levelPercent = 50, currentRatePerHour = 55.2f)
        assertNotNull(result.ratePerHour)
        assertEquals(55.2f, result.ratePerHour!!, epsilon)
        // 50→80% は 25% / 55.2%/h (CC) + 5% / 44.16%/h (移行期) = 33.96分
        assertEquals(34, result.minutesTo80)
        // 50→100% は 25%/55.2 + 10%/44.16 + 10%/24.84 + 5%/11.04
        val expected = (25f / 55.2f + 10f / (55.2f * 0.8f) + 10f / (55.2f * 0.45f) +
            5f / (55.2f * 0.2f)) * 60f
        assertEquals(expected.toInt(), result.minutesTo100)
    }

    @Test
    fun `fallback rate is used when no measurement exists`() {
        val result = estimate(levelPercent = 60, fallbackRatePerHour = 50f)
        assertEquals(50f, result.ratePerHour!!, epsilon)
        assertNotNull(result.minutesTo80)
        assertNotNull(result.minutesTo100)
    }

    @Test
    fun `system estimate is respected and only splits the eighty percent part`() {
        val result = estimate(
            levelPercent = 50,
            systemMinutesTo100 = 60,
            currentRatePerHour = 55.2f
        )
        assertTrue(result.usedSystemEstimate)
        assertEquals(60, result.minutesTo100)
        // モデルの比率（32.6 / 92.2）で按分 ≈ 21分
        assertTrue("80%まで=${result.minutesTo80}", result.minutesTo80!! in 19..23)
        assertTrue(result.minutesTo80!! < result.minutesTo100!!)
    }

    @Test
    fun `system estimate below one minute or beyond a day is ignored`() {
        val zero = estimate(levelPercent = 50, systemMinutesTo100 = 0, currentRatePerHour = 55.2f)
        assertFalse(zero.usedSystemEstimate)
        assertEquals(34, zero.minutesTo80)

        val absurd = estimate(
            levelPercent = 50,
            systemMinutesTo100 = BatteryChargeEstimator.MAX_SYSTEM_MINUTES + 5,
            currentRatePerHour = 55.2f
        )
        assertFalse(absurd.usedSystemEstimate)
        assertEquals(34, absurd.minutesTo80)
    }

    @Test
    fun `above eighty percent only the hundred target is calculated`() {
        val result = estimate(levelPercent = 85, currentRatePerHour = 55.2f)
        assertEquals(-1, result.minutesTo80)
        val expected = (10f / (55.2f * 0.45f) + 5f / (55.2f * 0.2f)) * 60f
        assertEquals(expected.toInt(), result.minutesTo100)
    }

    @Test
    fun `previous smoothed rate is carried into the next estimate`() {
        // 直前 20%/h・今回 60%/h → EMA(0.4) で 36%/h
        val result = estimate(
            levelPercent = 50,
            currentRatePerHour = 60f,
            previousSmoothedRatePerHour = 20f
        )
        assertEquals(36f, result.ratePerHour!!, epsilon)
    }

    @Test
    fun `history and current are blended by session length`() {
        val early = estimate(
            levelPercent = 50,
            historyRatePerHour = 40f,
            currentRatePerHour = 60f,
            historySpanMs = 0L
        )
        val late = estimate(
            levelPercent = 50,
            historyRatePerHour = 40f,
            currentRatePerHour = 60f,
            historySpanMs = 10 * 60_000L
        )
        assertTrue("履歴が育つほど遅い実測側へ寄る", late.ratePerHour!! < early.ratePerHour!!)
    }

    @Test
    fun `estimates stay within a day`() {
        val result = estimate(
            levelPercent = 1,
            currentRatePerHour = BatteryChargeEstimator.MIN_RATE_PER_HOUR
        )
        assertTrue(result.minutesTo100!! <= BatteryChargeEstimator.MAX_MINUTES_AHEAD)
        assertTrue(result.minutesTo80!! <= BatteryChargeEstimator.MAX_MINUTES_AHEAD)
    }

    @Test
    fun `八十 percent target never exceeds the hundred percent target`() {
        val result = estimate(
            levelPercent = 79,
            systemMinutesTo100 = 4,
            currentRatePerHour = 55.2f
        )
        assertEquals(4, result.minutesTo100)
        assertTrue(result.minutesTo80!! in 1..4)
    }
}
