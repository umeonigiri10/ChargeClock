package com.umeonigiri.chargescreensaver.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.8.0: ジャケットの色から Material You のダーク配色を作る計算のテスト。
 *
 *  - 有彩色のジャケット → ジャケットに寄った色の配色ができる（赤と青で別の色）
 *  - 白黒・ジャケット無し → null（呼び出し側が壁紙のダイナミックカラーへ戻す）
 *  - 黒地でも文字・ボタンが見える明暗差（コントラスト比）が保たれる
 *  - 背景・サーフェスは AMOLED の黒のまま
 */
class AlbumArtColorSchemeTest {

    private fun jacketOf(argb: Int, count: Int = 64): AlbumArtPalette.Tint =
        AlbumArtPalette.fromPixels(IntArray(count) { argb }, 8, 8)

    private val redJacket = jacketOf(0xFFE02020.toInt())
    private val blueJacket = jacketOf(0xFF2030E0.toInt())

    private fun scheme(tint: AlbumArtPalette.Tint): ColorScheme =
        requireNotNull(AlbumArtColorScheme.from(tint)) { "配色が作れなかった" }

    // ------------------------------------------------------------- ジャケット色

    @Test
    fun `赤いジャケットの配色は赤寄りのアクセントになる`() {
        val primary = scheme(redJacket).primary
        assertTrue("赤が青より強い: $primary", primary.red > primary.blue)
        assertTrue("赤が緑より強い: $primary", primary.red > primary.green)
    }

    @Test
    fun `赤と青のジャケットで違う配色になる`() {
        val red = scheme(redJacket)
        val blue = scheme(blueJacket)
        assertNotEquals(red.primary, blue.primary)
        assertTrue("青いジャケットは青が強い", blue.primary.blue > blue.primary.red)
    }

    @Test
    fun `アクセントは黒地で見える明るさになる`() {
        val scheme = scheme(redJacket)
        // 相対輝度で 0.3 以上（黒地に置いて十分明るい）
        assertTrue(
            "primary が明るい: ${scheme.primary}",
            AlbumArtColorScheme.relativeLuminance(scheme.primary) >= 0.3f
        )
    }

    @Test
    fun `primaryの上の文字は黒でコントラストが足りる`() {
        val scheme = scheme(redJacket)
        assertTrue(
            "primary / onPrimary のコントラスト ${AlbumArtColorScheme.contrastRatio(scheme.primary, scheme.onPrimary)}",
            AlbumArtColorScheme.contrastRatio(scheme.primary, scheme.onPrimary) >=
                AlbumArtColorScheme.MIN_TEXT_CONTRAST
        )
    }

    @Test
    fun `primaryContainerの上の文字もコントラストが足りる`() {
        val scheme = scheme(blueJacket)
        assertTrue(
            AlbumArtColorScheme.contrastRatio(
                scheme.primaryContainer,
                scheme.onPrimaryContainer
            ) >= AlbumArtColorScheme.MIN_TEXT_CONTRAST
        )
    }

    @Test
    fun `本文とサーフェスのコントラストが足りる`() {
        val scheme = scheme(redJacket)
        assertTrue(
            AlbumArtColorScheme.contrastRatio(scheme.onSurface, scheme.surface) >=
                AlbumArtColorScheme.MIN_TEXT_CONTRAST
        )
        assertTrue(
            AlbumArtColorScheme.contrastRatio(
                scheme.onSurfaceVariant,
                scheme.surfaceContainerHigh
            ) >= AlbumArtColorScheme.MIN_TEXT_CONTRAST
        )
    }

    @Test
    fun `背景とサーフェスはAMOLEDの黒のまま`() {
        val scheme = scheme(redJacket)
        assertEquals(Color.Black, scheme.background)
        assertEquals(Color.Black, scheme.surface)
    }

    // -------------------------------------------------------------- フォールバック

    @Test
    fun `白黒のジャケットでは配色を作らず壁紙へ戻す`() {
        val gray = jacketOf(0xFF8A8A8A.toInt())
        assertTrue(gray.isNeutral)
        assertNull(AlbumArtColorScheme.from(gray))
    }

    @Test
    fun `ジャケット無しの無難な色でも配色を作らない`() {
        val none = AlbumArtPalette.Tint(
            AlbumArtPalette.NEUTRAL_PRIMARY_ARGB,
            AlbumArtPalette.NEUTRAL_ACCENT_ARGB,
            isNeutral = true
        )
        assertNull(AlbumArtColorScheme.from(none))
    }

    @Test
    fun `有彩色のジャケットなら配色が作れる`() {
        assertNotNull(AlbumArtColorScheme.from(redJacket))
        assertTrue(!redJacket.isNeutral)
    }
}
