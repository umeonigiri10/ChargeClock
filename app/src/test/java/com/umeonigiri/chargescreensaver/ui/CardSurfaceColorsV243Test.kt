package com.umeonigiri.chargescreensaver.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.BackgroundColorRules
import com.umeonigiri.chargescreensaver.data.CardBackgroundMode
import com.umeonigiri.chargescreensaver.data.ScreenBackgroundMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.4.3: [resolveCardSurfaceColors] の「ジャケット連動・曲情報なし」の見た目。
 *
 * 依頼：「曲情報がないときはカードは黒くなるようにしてるんだよね」→「カードの輪郭は残したい」。
 *
 *  - 曲情報・ジャケットが無い／白黒のときは、Material You の ON / OFF のどちらでも
 *    カードが純黒に溶けず、ダークグレーのテーマ面（surfaceContainerHigh / surfaceContainer 系）になる。
 *  - Material You OFF のときに従来起きていた「カードは白 α0.10・状態ピルは白 α0.85」の
 *    不整合が無くなり、ピルもダークグレーになる。
 *  - 標準（黒）・有彩ジャケット・色指定は従来どおり。
 */
class CardSurfaceColorsV243Test {

    private val fallbackOff = darkColorScheme(
        primary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFF262626),
        surfaceContainer = Color(0xFF141414),
        surfaceContainerHigh = Color(0xFF1E1E1E),
        onSurfaceVariant = Color(0xFFA0A0A0),
        outlineVariant = Color(0xFF333333)
    )

    private val dynamicOn = darkColorScheme(
        primary = Color(0xFFD0BCFF),
        primaryContainer = Color(0xFF4F378B),
        surfaceContainer = Color(0xFF211F26),
        surfaceContainerHigh = Color(0xFF2B2930),
        onSurfaceVariant = Color(0xFFCAC4D0),
        outlineVariant = Color(0xFF49454F)
    )

    private val neutralTint = AlbumArtPalette.Tint(
        primaryArgb = 0xFF000000.toInt(),
        accentArgb = 0xFF000000.toInt(),
        isNeutral = true
    )

    private val colorfulTint = AlbumArtPalette.Tint(
        primaryArgb = 0xFFE02020.toInt(),
        accentArgb = 0xFF2040E0.toInt(),
        isNeutral = false
    )

    private fun resolve(
        useMaterialYou: Boolean,
        scheme: ColorScheme,
        mode: CardBackgroundMode = CardBackgroundMode.ALBUM_ART,
        tint: AlbumArtPalette.Tint? = neutralTint
    ): CardSurfaceColors {
        val legacyCard = if (useMaterialYou) {
            scheme.surfaceContainerHigh.copy(alpha = 0.94f)
        } else {
            Color.White.copy(alpha = 0.10f)
        }
        val legacyCharging = if (useMaterialYou) {
            scheme.surfaceContainer.copy(alpha = 0.90f)
        } else {
            Color.White.copy(alpha = 0.08f)
        }
        val legacyPill = if (useMaterialYou) {
            scheme.surfaceContainer.copy(alpha = 0.85f)
        } else {
            Color.Transparent
        }
        val legacyPlaceholder = if (useMaterialYou) {
            scheme.surfaceContainer.copy(alpha = 0.9f)
        } else {
            Color.White.copy(alpha = 0.08f)
        }
        return resolveCardSurfaceColors(
            settings = AppSettings(
                useMaterialYou = useMaterialYou,
                cardBackgroundMode = mode,
                screenBackgroundMode = ScreenBackgroundMode.PURE_BLACK
            ),
            colorScheme = scheme,
            albumTint = tint,
            baseAlpha = 1f,
            legacyCardColor = legacyCard,
            legacyChargingColor = legacyCharging,
            legacyPillColor = legacyPill,
            legacyPlaceholderColor = legacyPlaceholder,
            baseTitle = Color.White,
            baseSecondary = Color(0xFFCCCCCC),
            baseAccent = Color.White,
            baseSubtle = Color(0xFF888888),
            baseBarTrack = Color(0xFF555555),
            baseBadge = Color(0xFF333333),
            baseOnBadge = Color.White
        )
    }

    private fun assertDarkGrayOutline(color: Color, label: String) {
        val argb = color.toArgb()
        val composite = BackgroundColorRules.compositeOver(argb, BackgroundColorRules.BLACK)
        assertNotEquals("$label: 黒背景の上で純黒に溶けている", BackgroundColorRules.BLACK, composite)
        assertTrue(
            "$label: 明るすぎる（暗いカード面ではない）",
            BackgroundColorRules.relativeLuminance(composite) < BackgroundColorRules.LIGHT_BACKGROUND_LUMINANCE_THRESHOLD
        )
        assertTrue(
            "$label: 暗すぎてほぼ黒（輪郭が消える）",
            BackgroundColorRules.relativeLuminance(composite) > 0.004f
        )
        val r = (composite shr 16) and 0xFF
        assertTrue("$label: 白系になっている", r < 0x80)
    }

    @Test
    fun `ジャケット連動_曲情報なし_MaterialYouONはカードもピルもテーマ面のダークグレー`() {
        val colors = resolve(useMaterialYou = true, scheme = dynamicOn)
        assertEquals(Color(0x2B2930).copy(alpha = 0.94f), colors.container)
        assertEquals(Color(0x211F26).copy(alpha = 0.90f), colors.chargingContainer)
        assertEquals(Color(0x211F26).copy(alpha = 0.90f), colors.placeholder)
        // 非標準モードの状態ピル = カード RGB の α0.85（ダークグレーであって白ではない）
        assertEquals(Color(0x2B2930).copy(alpha = 0.85f), colors.pillContainer)
        assertFalse(colors.isLight)
        // 白文字のまま
        assertEquals(Color.White, colors.title)
        assertDarkGrayOutline(colors.container, "カード(MY ON)")
        assertDarkGrayOutline(colors.chargingContainer, "充電カード(MY ON)")
        assertDarkGrayOutline(colors.pillContainer, "状態ピル(MY ON)")
        assertDarkGrayOutline(colors.placeholder, "プレースホルダー(MY ON)")
    }

    @Test
    fun `ジャケット連動_曲情報なし_MaterialYouOFFは白ではなくダークグレーのテーマ面になる`() {
        val colors = resolve(useMaterialYou = false, scheme = fallbackOff)
        // v2.4.3 以前: container = White α0.10、pillContainer = White α0.85 になっていた。
        assertEquals(Color(0x1E1E1E).copy(alpha = 0.94f), colors.container)
        assertEquals(Color(0x141414).copy(alpha = 0.90f), colors.chargingContainer)
        assertEquals(Color(0x141414).copy(alpha = 0.90f), colors.placeholder)
        assertEquals(Color(0x1E1E1E).copy(alpha = 0.85f), colors.pillContainer)
        assertNotEquals(Color.White.copy(alpha = 0.10f), colors.container)
        assertNotEquals(Color.White.copy(alpha = 0.85f), colors.pillContainer)
        assertFalse(colors.isLight)
        assertEquals(Color.White, colors.title)
        assertDarkGrayOutline(colors.container, "カード(MY OFF)")
        assertDarkGrayOutline(colors.chargingContainer, "充電カード(MY OFF)")
        assertDarkGrayOutline(colors.pillContainer, "状態ピル(MY OFF)")
        assertDarkGrayOutline(colors.placeholder, "プレースホルダー(MY OFF)")
    }

    @Test
    fun `ジャケット連動_アルバム情報がnullでもMaterialYouのONとOFFで同じ式のテーマ面`() {
        val cases = listOf(
            listOf(true, dynamicOn, 0x2B2930L, 0x211F26L),
            listOf(false, fallbackOff, 0x1E1E1EL, 0x141414L)
        )
        for (case in cases) {
            val useMaterialYou = case[0] as Boolean
            val scheme = case[1] as ColorScheme
            val expectedHigh = case[2] as Long
            val expectedLow = case[3] as Long
            val colors = resolve(useMaterialYou = useMaterialYou, scheme = scheme, tint = null)
            assertEquals(Color(expectedHigh).copy(alpha = 0.94f), colors.container)
            assertEquals(Color(expectedLow).copy(alpha = 0.90f), colors.chargingContainer)
            assertFalse(colors.isLight)
        }
    }

    @Test
    fun `ジャケット連動_有彩ジャケットは従来どおりprimaryを混ぜた面のまま`() {
        val colors = resolve(useMaterialYou = true, scheme = dynamicOn, tint = colorfulTint)
        val expectedCard = BackgroundColorRules.withAlpha(
            BackgroundColorRules.blendArgb(0xFF2B2930.toInt(), 0xFFE02020.toInt(), 0.42f),
            0.94f
        )
        assertEquals(
            BackgroundColorRules.blendArgb(0xFF2B2930.toInt(), 0xFFE02020.toInt(), 0.42f) and 0xFFFFFF,
            colors.container.toArgb() and 0xFFFFFF
        )
        assertEquals(0.94f, colors.container.alpha, 0.01f)
        assertEquals(expectedCard, colors.container.toArgb())
        assertFalse(colors.isLight)
    }

    @Test
    fun `標準モードは従来のlegacy値をそのまま使う`() {
        val onColors = resolve(useMaterialYou = true, scheme = dynamicOn, mode = CardBackgroundMode.STANDARD, tint = null)
        assertEquals(Color(0x2B2930).copy(alpha = 0.94f), onColors.container)
        assertEquals(Color(0x211F26).copy(alpha = 0.85f), onColors.pillContainer)
        val offColors = resolve(useMaterialYou = false, scheme = fallbackOff, mode = CardBackgroundMode.STANDARD, tint = null)
        assertEquals(Color.White.copy(alpha = 0.10f), offColors.container)
        assertEquals(Color.Transparent, offColors.pillContainer)
        assertFalse(offColors.isLight)
        assertDarkGrayOutline(offColors.container, "標準カード(MY OFF)")
    }

    @Test
    fun `滑らかな色補間の仕様は変わらず800msのまま`() {
        val spec = dynamicColorFadeSpec()
        assertEquals(800, spec.durationMillis)
    }
}
