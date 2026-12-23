package com.umeonigiri.chargescreensaver.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.material3.darkColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.9.9: 通常画面と音楽プレーヤーモードの **操作ボタンの色を1組にした**ことを確かめる。
 *
 * 依頼：「操作ボタンが通常画面だと黒なのに音楽プレーヤーモードだと薄い色だから、
 * どちらかに統一して」。
 */
class ClockTransportColorsTest {

    /** アルバムの色から作るダーク配色に近いもの（通常画面が使っていた配色）。 */
    private val scheme = darkColorScheme(
        primary = Color(0xFFE4D8B8),
        onPrimary = Color(0xFF101012),
        primaryContainer = Color(0xFF2A2418),
        onPrimaryContainer = Color(0xFFE4D8B8),
        surfaceContainerHigh = Color(0xFF0E0C0A),
        onSurface = Color(0xFFEDE7E0)
    )

    @Test
    fun `前へ次へは黒ではなく、プレーヤーと同じ薄い色になる`() {
        val colors = ClockTransportColors.of(scheme, useMaterialYou = true, baseAlpha = 1f)
        // 以前はここが surfaceContainerHigh（明度0.13の黒）になっていた。
        assertEquals(ClockTransportColors.SIDE_CONTAINER_ALPHA, colors.sideContainer.alpha, 0.001f)
        assertTrue(
            "丸の地色が暗い（${colors.sideContainer}）",
            luminance(colors.sideContainer) > 0.9f
        )
    }

    @Test
    fun `前へ次への色はプレーヤーのトーナル面と同じ作り`() {
        val colors = ClockTransportColors.of(scheme, useMaterialYou = true, baseAlpha = 1f)
        val player = PlayerM3.tonal(tint = scheme.primary, alpha = ClockTransportColors.SIDE_CONTAINER_ALPHA)
        assertEquals(player, colors.sideContainer)
    }

    @Test
    fun `再生ボタンは明るい primary のまま（真ん中が主役）`() {
        val colors = ClockTransportColors.of(scheme, useMaterialYou = true, baseAlpha = 1f)
        assertEquals(scheme.primary, colors.playContainer)
        assertEquals(scheme.onPrimary, colors.playIcon)
    }

    @Test
    fun `白黒テーマでも前へ次へは同じ薄い色`() {
        val mono = ClockTransportColors.of(scheme, useMaterialYou = false, baseAlpha = 1f)
        assertEquals(ClockTransportColors.SIDE_CONTAINER_ALPHA, mono.sideContainer.alpha, 0.001f)
        assertEquals(Color.White, mono.sideIcon)
    }

    @Test
    fun `夜間減光は丸の濃さにも掛かる`() {
        val dim = ClockTransportColors.of(scheme, useMaterialYou = true, baseAlpha = 0.5f)
        assertEquals(ClockTransportColors.SIDE_CONTAINER_ALPHA * 0.5f, dim.sideContainer.alpha, 0.001f)
        assertEquals(0.5f, dim.playContainer.alpha, 0.01f)
    }

    private fun luminance(color: Color): Float =
        0.2126f * color.red + 0.7152f * color.green + 0.0722f * color.blue
}
