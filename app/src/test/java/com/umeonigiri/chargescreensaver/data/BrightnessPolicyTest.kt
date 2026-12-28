package com.umeonigiri.chargescreensaver.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.5.0: 画面の明るさの適用ポリシー（[BrightnessPolicy]）。
 *
 *  - 自動（brightnessAuto）は OS の明るさ設定にそのまま従う（`BRIGHTNESS_OVERRIDE_NONE` = -1f）。
 *  - 手動は設定値の固定。夜間減光（22:00〜6:00）は手動のときだけ 0.35 倍（下限 0.03）。
 */
class BrightnessPolicyTest {

    @Test
    fun `自動はOS追従になり 画面に書く値は -1 になる`() {
        val target = BrightnessPolicy.target(
            brightnessAuto = true,
            brightness = 0.65f,
            nightDimmingEnabled = true,
            hour = 23
        )
        assertEquals(BrightnessTarget.FollowOs, target)
        assertEquals(-1f, BrightnessPolicy.screenBrightness(target))
        assertEquals(BrightnessPolicy.OVERRIDE_NONE, BrightnessPolicy.screenBrightness(target))
    }

    @Test
    fun `手動は昼なら設定した明るさをそのまま固定で使う`() {
        val target = BrightnessPolicy.target(
            brightnessAuto = false,
            brightness = 0.65f,
            nightDimmingEnabled = true,
            hour = 12
        )
        assertEquals(BrightnessTarget.Fixed(0.65f), target)
        assertEquals(0.65f, BrightnessPolicy.screenBrightness(target))
    }

    @Test
    fun `手動は夜間減光ONの22時から6時未満で 0_35 倍になる`() {
        val expected = 0.65f * 0.35f
        for (hour in listOf(22, 23, 0, 3, 5)) {
            val target = BrightnessPolicy.target(false, 0.65f, true, hour)
            assertEquals("hour=$hour", BrightnessTarget.Fixed(expected), target)
        }
    }

    @Test
    fun `夜間減光の時間帯の境目は 6時と21時が対象外`() {
        assertTrue(BrightnessPolicy.isNightHour(22))
        assertTrue(BrightnessPolicy.isNightHour(5))
        assertFalse(BrightnessPolicy.isNightHour(6))
        assertFalse(BrightnessPolicy.isNightHour(21))
        assertEquals(BrightnessTarget.Fixed(0.65f), BrightnessPolicy.target(false, 0.65f, true, 6))
        assertEquals(BrightnessTarget.Fixed(0.65f), BrightnessPolicy.target(false, 0.65f, true, 21))
    }

    @Test
    fun `夜間減光がOFFなら夜でも設定値のまま`() {
        assertEquals(
            BrightnessTarget.Fixed(0.8f),
            BrightnessPolicy.target(false, 0.8f, false, 23)
        )
    }

    @Test
    fun `夜間減光後の下限は 0_03`() {
        assertEquals(
            BrightnessTarget.Fixed(BrightnessPolicy.NIGHT_FLOOR),
            BrightnessPolicy.target(false, 0.05f, true, 23)
        )
    }

    @Test
    fun `手動の明るさは 0_05 から 1_0 に収め 壊れた値は既定値を使う`() {
        assertEquals(BrightnessTarget.Fixed(0.05f), BrightnessPolicy.target(false, 0.0001f, false, 12))
        assertEquals(BrightnessTarget.Fixed(1f), BrightnessPolicy.target(false, 5f, false, 12))
        assertEquals(
            BrightnessTarget.Fixed(BrightnessPolicy.MANUAL_DEFAULT),
            BrightnessPolicy.target(false, Float.NaN, false, 12)
        )
    }

    @Test
    fun `自動は夜間減光や手動スライダーの値に関係なく OS 追従`() {
        val target = BrightnessPolicy.target(
            brightnessAuto = true,
            brightness = 0.05f,
            nightDimmingEnabled = true,
            hour = 23
        )
        assertEquals(BrightnessTarget.FollowOs, target)
    }
}
