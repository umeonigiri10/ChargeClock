package com.umeonigiri.chargescreensaver.data

import com.umeonigiri.chargescreensaver.data.BatteryDrainEstimator.Sample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * v1.0.15 の回帰テスト。未充電（バッテリー駆動）時の「20%まで / 0%まで」の
 * 稼働目安を、放電電流・残量履歴から安全に推定できることを確認する。
 */
class BatteryDrainEstimatorTest {

    private val delta = 0.01f

    // ---- 放電電流からのペース ----

    @Test
    fun `current based rate - 360mA on a 4500mAh battery is 8 percent per hour`() {
        assertEquals(8f, BatteryDrainEstimator.rateFromCurrent(360, 4500)!!, delta)
    }

    @Test
    fun `current based rate - unknown capacity falls back to 4500mAh`() {
        assertEquals(10f, BatteryDrainEstimator.rateFromCurrent(450, null)!!, delta)
    }

    @Test
    fun `current based rate - zero or missing current gives no estimate`() {
        assertNull(BatteryDrainEstimator.rateFromCurrent(null, 4500))
        assertNull(BatteryDrainEstimator.rateFromCurrent(0, 4500))
    }

    @Test
    fun `current based rate - a huge current spike is clamped`() {
        // 20,000mA / 4500mAh = 444%/h → 上限 60%/h
        assertEquals(
            BatteryDrainEstimator.MAX_RATE_PER_HOUR,
            BatteryDrainEstimator.rateFromCurrent(20_000, 4500)!!,
            delta
        )
    }

    @Test
    fun `current based rate - a tiny current is clamped to the lower bound`() {
        // 2mA / 4500mAh ≒ 0.044%/h → 下限 0.15%/h
        assertEquals(
            BatteryDrainEstimator.MIN_RATE_PER_HOUR,
            BatteryDrainEstimator.rateFromCurrent(2, 4500)!!,
            delta
        )
    }

    // ---- 満充電容量の推定 ----

    @Test
    fun `capacity from the charge counter - 2880mAh left at 72 percent means 4000mAh full`() {
        assertEquals(4000, BatteryDrainEstimator.capacityMahFromChargeCounter(2_880_000, 72))
    }

    @Test
    fun `capacity from the charge counter - invalid values are ignored`() {
        assertNull(BatteryDrainEstimator.capacityMahFromChargeCounter(Int.MIN_VALUE, 50))
        assertNull(BatteryDrainEstimator.capacityMahFromChargeCounter(0, 50))
        assertNull(BatteryDrainEstimator.capacityMahFromChargeCounter(1_000_000, 0))
        assertNull(BatteryDrainEstimator.capacityMahFromChargeCounter(50_000_000, 50))
    }

    // ---- 残量履歴からのペース ----

    @Test
    fun `history based rate - one percent drop in ten minutes is 6 percent per hour`() {
        val samples = listOf(Sample(0L, 80), Sample(600_000L, 79))
        assertEquals(6f, BatteryDrainEstimator.rateFromHistory(samples, 600_000L)!!, delta)
    }

    @Test
    fun `history based rate - a drop faster than the minimum span is not trusted yet`() {
        val samples = listOf(Sample(0L, 80), Sample(13_000L, 79))
        assertNull(BatteryDrainEstimator.rateFromHistory(samples, 13_000L))
    }

    @Test
    fun `history based rate - no drop yet gives no estimate`() {
        val samples = listOf(Sample(0L, 80), Sample(600_000L, 80))
        assertNull(BatteryDrainEstimator.rateFromHistory(samples, 600_000L))
    }

    @Test
    fun `history based rate - a rising level is not a discharge rate`() {
        // 充電中の履歴（残量が増える）が放電側に混ざっても使わない
        val samples = listOf(Sample(0L, 70), Sample(600_000L, 72))
        assertNull(BatteryDrainEstimator.rateFromHistory(samples, 600_000L))
    }

    @Test
    fun `history based rate - fewer than two samples gives no estimate`() {
        assertNull(BatteryDrainEstimator.rateFromHistory(listOf(Sample(0L, 80)), 600_000L))
        assertNull(BatteryDrainEstimator.rateFromHistory(emptyList(), 600_000L))
    }

    // ---- 合成と平滑化 ----

    @Test
    fun `combine - averages history and current, falls back to whichever exists`() {
        assertEquals(7f, BatteryDrainEstimator.combineRates(6f, 8f)!!, delta)
        assertEquals(6f, BatteryDrainEstimator.combineRates(6f, null)!!, delta)
        assertEquals(8f, BatteryDrainEstimator.combineRates(null, 8f)!!, delta)
        assertNull(BatteryDrainEstimator.combineRates(null, null))
    }

    @Test
    fun `smooth - moves partway to the new value and keeps the last good one`() {
        assertEquals(15f, BatteryDrainEstimator.smooth(10f, 20f, 0.5f)!!, delta)
        assertEquals(20f, BatteryDrainEstimator.smooth(null, 20f, 0.5f)!!, delta)
        assertEquals(10f, BatteryDrainEstimator.smooth(10f, null, 0.5f)!!, delta)
        assertNull(BatteryDrainEstimator.smooth(null, null))
    }

    // ---- 到達までの分数 ----

    @Test
    fun `minutes - 80 percent at 8 percent per hour reaches 20 in 450 minutes and 0 in 600`() {
        assertEquals(450, BatteryDrainEstimator.minutesUntil(20, 80, 8f))
        assertEquals(600, BatteryDrainEstimator.minutesUntil(0, 80, 8f))
    }

    @Test
    fun `minutes - already at or below the target is minus one`() {
        assertEquals(-1, BatteryDrainEstimator.minutesUntil(20, 20, 8f))
        assertEquals(-1, BatteryDrainEstimator.minutesUntil(20, 12, 8f))
        assertEquals(-1, BatteryDrainEstimator.minutesUntil(0, 0, 8f))
    }

    @Test
    fun `minutes - no rate yet means still measuring`() {
        assertNull(BatteryDrainEstimator.minutesUntil(20, 80, null))
    }

    @Test
    fun `minutes - an extreme rate is clamped into a sane range`() {
        assertEquals(100, BatteryDrainEstimator.minutesUntil(0, 100, 1_000f))
        assertEquals(
            BatteryDrainEstimator.MAX_MINUTES_AHEAD,
            BatteryDrainEstimator.minutesUntil(0, 100, 0.15f)
        )
    }

    @Test
    fun `minutes - never returns zero`() {
        assertEquals(1, BatteryDrainEstimator.minutesUntil(20, 21, 60f))
    }

    // ---- 充電状態との切り替え ----

    @Test
    fun `discharge minutes - only exist while running on battery`() {
        assertEquals(450, BatteryDrainEstimator.dischargeMinutesUntil(20, 80, 8f, isOnBattery = true))
        // 充電中・満充電・バイパス給電中は 80% / 100% 側を出すので null
        assertNull(BatteryDrainEstimator.dischargeMinutesUntil(20, 80, 8f, isOnBattery = false))
        assertNull(BatteryDrainEstimator.dischargeMinutesUntil(0, 80, null, isOnBattery = true))
    }
}
