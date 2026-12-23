package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.7.0: プレーヤーモード最上部の充電の1行のテスト。
 *
 * 充電中は「82% · 満充電まで 24分」、満充電・ダイレクト給電・バッテリー駆動は
 * それぞれに合った短い1行になる。24時間表示・12時間表示の時刻も確かめる。
 */
class PlayerHeaderInfoTest {

    @Test
    fun `charging shows the remaining time to full`() {
        assertEquals(
            "82% · 満充電まで 24分",
            PlayerHeaderInfo.batteryLine(
                levelPercent = 82,
                isCharging = true,
                isFull = false,
                isBypassPower = false,
                isOnBattery = false,
                minutes = 24
            )
        )
        assertEquals(
            "82% · 満充電まで 1時間5分",
            PlayerHeaderInfo.batteryLine(
                levelPercent = 82,
                isCharging = true,
                isFull = false,
                isBypassPower = false,
                isOnBattery = false,
                minutes = 65
            )
        )
    }

    @Test
    fun `charging without an estimate says it is charging`() {
        assertEquals(
            "45% · 充電中",
            PlayerHeaderInfo.batteryLine(45, isCharging = true, isFull = false, isBypassPower = false, isOnBattery = false, minutes = null)
        )
        assertEquals(
            "99% · まもなく満充電",
            PlayerHeaderInfo.batteryLine(99, isCharging = true, isFull = false, isBypassPower = false, isOnBattery = false, minutes = -1)
        )
    }

    @Test
    fun `full and bypass power get their own short line`() {
        assertEquals(
            "100% · 満充電",
            PlayerHeaderInfo.batteryLine(100, isCharging = false, isFull = true, isBypassPower = false, isOnBattery = false, minutes = -1)
        )
        assertEquals(
            "78% · ダイレクト給電",
            PlayerHeaderInfo.batteryLine(78, isCharging = true, isFull = false, isBypassPower = true, isOnBattery = false, minutes = null)
        )
    }

    @Test
    fun `on battery it shows the remaining run time`() {
        assertEquals(
            "64% · 残り 3時間12分",
            PlayerHeaderInfo.batteryLine(64, isCharging = false, isFull = false, isBypassPower = false, isOnBattery = true, minutes = 192)
        )
        assertEquals(
            "64% · バッテリー駆動",
            PlayerHeaderInfo.batteryLine(64, isCharging = false, isFull = false, isBypassPower = false, isOnBattery = true, minutes = null)
        )
    }

    @Test
    fun `a level outside the range is clamped`() {
        assertTrue(
            PlayerHeaderInfo.batteryLine(140, false, true, false, false, null).startsWith("100%")
        )
        assertTrue(
            PlayerHeaderInfo.batteryLine(-5, false, false, false, false, null).startsWith("0%")
        )
    }

    @Test
    fun `durations are written the Japanese way`() {
        assertEquals("まもなく", PlayerHeaderInfo.durationLabel(0))
        assertEquals("まもなく", PlayerHeaderInfo.durationLabel(-1))
        assertEquals("24分", PlayerHeaderInfo.durationLabel(24))
        assertEquals("1時間", PlayerHeaderInfo.durationLabel(60))
        assertEquals("1時間5分", PlayerHeaderInfo.durationLabel(65))
        assertEquals("2時間59分", PlayerHeaderInfo.durationLabel(179))
    }

    @Test
    fun `the clock follows the twenty four hour setting`() {
        assertEquals("18:24", PlayerHeaderInfo.timeLabel(18, 24, use24HourFormat = true))
        assertEquals("06:05", PlayerHeaderInfo.timeLabel(6, 5, use24HourFormat = true))
        assertEquals("6:24", PlayerHeaderInfo.timeLabel(18, 24, use24HourFormat = false))
        assertEquals("12:07", PlayerHeaderInfo.timeLabel(0, 7, use24HourFormat = false))
        assertEquals("12:00", PlayerHeaderInfo.timeLabel(12, 0, use24HourFormat = false))
    }
}
