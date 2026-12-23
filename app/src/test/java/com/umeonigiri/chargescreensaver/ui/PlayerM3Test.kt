package com.umeonigiri.chargescreensaver.ui

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.7.2: プレーヤーの M3E の色と形のユニットテスト。
 *
 *  - 面の色は白にジャケット色を混ぜた半透明（背景のグラデーションが透ける）
 *  - 夜間減光（dim）が全部の色に効く
 *  - 再生ボタンは再生中＝角丸四角、一時停止中＝円
 *  - シークバーは再生中だけ波打つ
 */
class PlayerM3Test {

    private val scheme = darkColorScheme(
        primary = Color.White,
        onPrimary = Color.Black,
        primaryContainer = Color(0xFF262626),
        onPrimaryContainer = Color.White,
        surfaceContainerHigh = Color(0xFF1E1E1E)
    )

    private val nightBlue = Color(0xFF2B4C8C)
    private val amber = Color(0xFFB07A2A)

    @Test
    fun `mix blends colours and clamps the amount`() {
        val black = Color(0f, 0f, 0f, 1f)
        val white = Color(1f, 1f, 1f, 1f)
        assertEquals(0.5f, PlayerM3.mix(black, white, 0.5f).red, 0.01f)
        assertEquals(0f, PlayerM3.mix(black, white, -3f).red, 0.01f)
        assertEquals(1f, PlayerM3.mix(black, white, 9f).red, 0.01f)
        assertEquals(0f, PlayerM3.mix(black, white, Float.NaN).red, 0.01f)
    }

    @Test
    fun `tonal surfaces keep the jacket tint and stay translucent`() {
        val surface = PlayerM3.tonal(nightBlue, 0.10f)
        assertEquals(0.10f, surface.alpha, 0.01f)
        // 青を混ぜたので、赤より青が強い
        assertTrue("青が残る: $surface", surface.blue > surface.red)
        // 白に寄せた面なので、色は残りつつも明るい（黒地で文字が読める）
        assertTrue("白に寄る: $surface", surface.red > 0.4f)
    }

    @Test
    fun `dim darkens every colour`() {
        val full = PlayerM3Colors.of(scheme, nightBlue, amber, dim = 1f)
        val dimmed = PlayerM3Colors.of(scheme, nightBlue, amber, dim = 0.4f)
        assertEquals(1f, full.onSurface.alpha, 0.01f)
        assertEquals(0.4f, dimmed.onSurface.alpha, 0.01f)
        assertEquals(0.10f, full.surfaceContainer.alpha, 0.01f)
        assertEquals(0.04f, dimmed.surfaceContainer.alpha, 0.01f)
        // 文字は黒地で読めるほぼ白
        assertTrue("ほぼ白: ${full.onSurface}", full.onSurface.red > 0.85f)
    }

    @Test
    fun `the play button morphs between a rounded square and a circle`() {
        val size = PlayerModeStyle.PLAY_BUTTON_DP
        assertEquals("一時停止中は円", size / 2f, PlayerM3.playCornerDp(false), 0.001f)
        assertEquals("再生中は角丸四角", PlayerM3.PLAY_CORNER_DP, PlayerM3.playCornerDp(true), 0.001f)
        assertTrue(
            "角丸四角は円より角ばっている",
            PlayerM3.playCornerDp(true) < PlayerM3.playCornerDp(false)
        )
        // 極端な大きさでも角丸が一辺の半分を超えない
        assertEquals(5f, PlayerM3.playCornerDp(true, sizeDp = 10f), 0.001f)
    }

    @Test
    fun `the selected tab chip becomes a pill`() {
        val height = PlayerModeStyle.TAB_CHIP_HEIGHT_DP
        assertEquals(height / 2f, PlayerM3.tabCornerDp(selected = true), 0.001f)
        assertTrue(
            "非選択は角が立つ",
            PlayerM3.tabCornerDp(selected = false) < PlayerM3.tabCornerDp(selected = true)
        )
    }

    @Test
    fun `pressing shrinks the button`() {
        assertEquals(PlayerM3.PRESS_SCALE, PlayerM3.pressScale(true), 0.001f)
        assertEquals(1f, PlayerM3.pressScale(false), 0.001f)
        assertTrue("押すと小さくなる", PlayerM3.pressScale(true) < 1f)
    }

    @Test
    fun `the seek bar waves only while playing`() {
        assertEquals(PlayerM3.WAVE_AMPLITUDE, PlayerM3.seekAmplitude(isPlaying = true, isScrubbing = false), 0.001f)
        // 一時停止中・ドラッグ中は真っ直ぐ
        assertEquals(0f, PlayerM3.seekAmplitude(isPlaying = false, isScrubbing = false), 0.001f)
        assertEquals(0f, PlayerM3.seekAmplitude(isPlaying = true, isScrubbing = true), 0.001f)
    }
}
