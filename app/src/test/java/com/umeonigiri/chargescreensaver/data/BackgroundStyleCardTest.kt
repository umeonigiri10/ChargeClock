package com.umeonigiri.chargescreensaver.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.4.3: 曲情報・ジャケットが無いときの「ジャケット連動」カード背景。
 *
 * 依頼：「曲情報がないときはカードは黒くなるようにしてるんだよね」→「（純黒ではなく）
 * カードの輪郭は残したい」。
 *
 *  - [CardBackgroundMode.ALBUM_ART] で曲情報・ジャケットが無い／白黒
 *    （`albumTintNeutral || primary == null`）のときは、純黒に溶かさず、カードの輪郭が
 *    残る「テーマ面」（Material You の `surfaceContainerHigh` / `surfaceContainer` 系）に
 *    統一する。Material You の ON / OFF のどちらでも同じ式（OFF は FallbackDarkColors の
 *    #1E1E1E / #141414）で、白 α0.10 のような半透明の白へは戻らない。
 *  - 有彩ジャケットのときの計算・標準（黒）・Material You・色指定は従来どおり。
 */
class BackgroundStyleCardTest {

    // Material You ON（壁紙ベースの動的ダーク配色の例）
    private val materialYouOnScheme = CardSchemeSnapshot(
        primaryArgb = 0xFFD0BCFF.toInt(),
        primaryContainerArgb = 0xFF4F378B.toInt(),
        surfaceContainerArgb = 0xFF211F26.toInt(),
        surfaceContainerHighArgb = 0xFF2B2930.toInt()
    )

    // Material You OFF（Theme.kt の FallbackDarkColors: surfaceContainer / surfaceContainerHigh）
    private val materialYouOffScheme = CardSchemeSnapshot(
        primaryArgb = 0xFFFFFFFF.toInt(),
        primaryContainerArgb = 0xFF262626.toInt(),
        surfaceContainerArgb = 0xFF141414.toInt(),
        surfaceContainerHighArgb = 0xFF1E1E1E.toInt()
    )

    // ScreensaverScreen が標準（黒）の legacy 値として渡す色（Material You OFF のとき）。
    private val legacyCardOff = BackgroundColorRules.withAlpha(BackgroundColorRules.WHITE, 0.10f)
    private val legacyChargingOff = BackgroundColorRules.withAlpha(BackgroundColorRules.WHITE, 0.08f)
    private val legacyPlaceholderOff = BackgroundColorRules.withAlpha(BackgroundColorRules.WHITE, 0.08f)

    // ScreensaverScreen が標準（黒）の legacy 値として渡す色（Material You ON のとき）。
    private val legacyCardOn = BackgroundColorRules.withAlpha(materialYouOnScheme.surfaceContainerHighArgb, 0.94f)
    private val legacyChargingOn = BackgroundColorRules.withAlpha(materialYouOnScheme.surfaceContainerArgb, 0.90f)
    private val legacyPlaceholderOn = BackgroundColorRules.withAlpha(materialYouOnScheme.surfaceContainerArgb, 0.90f)

    private fun resolve(
        mode: CardBackgroundMode,
        scheme: CardSchemeSnapshot,
        albumPrimaryArgb: Int? = null,
        albumAccentArgb: Int? = null,
        albumTintNeutral: Boolean = true,
        legacyCardArgb: Int = legacyCardOff,
        legacyChargingArgb: Int = legacyChargingOff,
        legacyPlaceholderArgb: Int = legacyPlaceholderOff,
        screenBackgroundArgb: Int = BackgroundColorRules.BLACK,
        customHex: String? = null,
        alphaPercent: Int = BackgroundColorRules.DEFAULT_CARD_ALPHA_PERCENT
    ): CardBackgroundResult = BackgroundColorRules.cardBackground(
        mode = mode,
        customHex = customHex,
        alphaPercent = alphaPercent,
        scheme = scheme,
        albumPrimaryArgb = albumPrimaryArgb,
        albumAccentArgb = albumAccentArgb,
        albumTintNeutral = albumTintNeutral,
        legacyCardArgb = legacyCardArgb,
        legacyChargingArgb = legacyChargingArgb,
        legacyPlaceholderArgb = legacyPlaceholderArgb,
        screenBackgroundArgb = screenBackgroundArgb
    )

    private fun redOf(argb: Int) = (argb shr 16) and 0xFF
    private fun greenOf(argb: Int) = (argb shr 8) and 0xFF
    private fun blueOf(argb: Int) = argb and 0xFF
    private fun alphaOf(argb: Int) = (argb ushr 24) and 0xFF

    /** 不透明にした RGB が純黒（#000000）でない = 黒画面の上でも輪郭が見える。 */
    private fun assertVisibleOutline(cardArgb: Int, label: String) {
        val composite = BackgroundColorRules.compositeOver(cardArgb, BackgroundColorRules.BLACK)
        assertNotEquals("$label: 黒背景の上で純黒に溶けている", BackgroundColorRules.BLACK, composite)
        assertTrue(
            "$label: 明るすぎる（暗いカード面ではない）",
            BackgroundColorRules.relativeLuminance(composite) < BackgroundColorRules.LIGHT_BACKGROUND_LUMINANCE_THRESHOLD
        )
        assertTrue(
            "$label: 暗すぎてほぼ黒（輪郭が消える）",
            BackgroundColorRules.relativeLuminance(composite) > 0.004f
        )
    }

    // ------------------------------------------------------------ ALBUM_ART フォールバック

    @Test
    fun `曲情報なし_ジャケット連動_MaterialYouONはテーマ面のダークグレーになる`() {
        val r = resolve(
            mode = CardBackgroundMode.ALBUM_ART,
            scheme = materialYouOnScheme,
            legacyCardArgb = legacyCardOn,
            legacyChargingArgb = legacyChargingOn,
            legacyPlaceholderArgb = legacyPlaceholderOn
        )
        assertEquals(
            BackgroundColorRules.withAlpha(materialYouOnScheme.surfaceContainerHighArgb, 0.94f),
            r.cardArgb
        )
        assertEquals(
            BackgroundColorRules.withAlpha(materialYouOnScheme.surfaceContainerArgb, 0.90f),
            r.chargingArgb
        )
        assertEquals(
            BackgroundColorRules.withAlpha(materialYouOnScheme.surfaceContainerArgb, 0.90f),
            r.placeholderArgb
        )
        assertFalse(r.isLight)
        assertTrue(r.isCustomized)
        assertTrue("カードは純黒にならない", (r.cardArgb and 0xFFFFFF) != 0)
        assertTrue("充電カードは純黒にならない", (r.chargingArgb and 0xFFFFFF) != 0)
        assertVisibleOutline(r.cardArgb, "カード")
        assertVisibleOutline(r.chargingArgb, "充電カード")
        assertVisibleOutline(r.placeholderArgb, "プレースホルダー")
    }

    @Test
    fun `曲情報なし_ジャケット連動_MaterialYouOFFでも白ではなくテーマ面のダークグレーになる`() {
        // v2.4.3 以前は legacy の White α0.10 / 0.08 に落ちており、状態ピルが白 α0.85 になっていた。
        val r = resolve(
            mode = CardBackgroundMode.ALBUM_ART,
            scheme = materialYouOffScheme
        )
        assertEquals(
            BackgroundColorRules.withAlpha(materialYouOffScheme.surfaceContainerHighArgb, 0.94f),
            r.cardArgb
        )
        assertEquals(
            BackgroundColorRules.withAlpha(materialYouOffScheme.surfaceContainerArgb, 0.90f),
            r.chargingArgb
        )
        assertEquals(
            BackgroundColorRules.withAlpha(materialYouOffScheme.surfaceContainerArgb, 0.90f),
            r.placeholderArgb
        )
        // 半透明の白（legacy）には戻っていないこと
        assertNotEquals(legacyCardOff, r.cardArgb)
        assertNotEquals(legacyChargingOff, r.chargingArgb)
        assertNotEquals(legacyPlaceholderOff, r.placeholderArgb)
        assertTrue("カードの RGB は白ではない", redOf(r.cardArgb) < 0x80 && greenOf(r.cardArgb) < 0x80 && blueOf(r.cardArgb) < 0x80)
        // 不透明に近いテーマ面（α94%）で、暗いグレー。白文字のコントラストも保たれる。
        assertTrue(alphaOf(r.cardArgb) >= 230)
        assertFalse(r.isLight)
        assertVisibleOutline(r.cardArgb, "カード(MY OFF)")
        assertVisibleOutline(r.chargingArgb, "充電カード(MY OFF)")
        assertVisibleOutline(r.placeholderArgb, "プレースホルダー(MY OFF)")
        // surfaceContainerHigh(#1E1E1E) と surfaceContainer(#141414) は暗いグレー（純黒ではない）
        assertEquals(0x1E, redOf(r.cardArgb))
        assertEquals(0x14, redOf(r.chargingArgb))
        assertNotEquals(0, redOf(r.cardArgb))
        assertNotEquals(0, redOf(r.chargingArgb))
    }

    @Test
    fun `ジャケットの主色がnullなら白黒フラグが立っていなくても同じテーマ面になる`() {
        val r = resolve(
            mode = CardBackgroundMode.ALBUM_ART,
            scheme = materialYouOffScheme,
            albumPrimaryArgb = null,
            albumAccentArgb = null,
            albumTintNeutral = false
        )
        assertEquals(
            BackgroundColorRules.withAlpha(materialYouOffScheme.surfaceContainerHighArgb, 0.94f),
            r.cardArgb
        )
        assertTrue(r.isCustomized)
        assertFalse(r.isLight)
    }

    @Test
    fun `白黒ジャケットでもテーマ面になり主色を混ぜない`() {
        val r = resolve(
            mode = CardBackgroundMode.ALBUM_ART,
            scheme = materialYouOnScheme,
            albumPrimaryArgb = 0xFFE0E0E0.toInt(), // 白黒扱いだが値は入っているケース
            albumAccentArgb = 0xFF808080.toInt(),
            albumTintNeutral = true,
            legacyCardArgb = legacyCardOn,
            legacyChargingArgb = legacyChargingOn,
            legacyPlaceholderArgb = legacyPlaceholderOn
        )
        assertEquals(
            BackgroundColorRules.withAlpha(materialYouOnScheme.surfaceContainerHighArgb, 0.94f),
            r.cardArgb
        )
        assertEquals(
            BackgroundColorRules.withAlpha(materialYouOnScheme.surfaceContainerArgb, 0.90f),
            r.chargingArgb
        )
        assertFalse(r.isLight)
    }

    @Test
    fun `有彩ジャケットのときは従来どおりprimaryを混ぜたテーマ面のまま`() {
        val primary = 0xFFE02020.toInt()
        val accent = 0xFF2040E0.toInt()
        val r = resolve(
            mode = CardBackgroundMode.ALBUM_ART,
            scheme = materialYouOnScheme,
            albumPrimaryArgb = primary,
            albumAccentArgb = accent,
            albumTintNeutral = false
        )
        assertEquals(
            BackgroundColorRules.withAlpha(
                BackgroundColorRules.blendArgb(materialYouOnScheme.surfaceContainerHighArgb, primary, 0.42f),
                0.94f
            ),
            r.cardArgb
        )
        assertEquals(
            BackgroundColorRules.withAlpha(
                BackgroundColorRules.blendArgb(materialYouOnScheme.surfaceContainerArgb, accent, 0.34f),
                0.90f
            ),
            r.chargingArgb
        )
        assertEquals(
            BackgroundColorRules.withAlpha(
                BackgroundColorRules.blendArgb(materialYouOnScheme.surfaceContainerArgb, primary, 0.28f),
                0.90f
            ),
            r.placeholderArgb
        )
        assertFalse(r.isLight)
        assertTrue(r.isCustomized)
    }

    @Test
    fun `有彩から無彩へ切り替わっても下地と不透明度が同じで滑らかに補間できる`() {
        val colored = resolve(
            mode = CardBackgroundMode.ALBUM_ART,
            scheme = materialYouOnScheme,
            albumPrimaryArgb = 0xFFE02020.toInt(),
            albumAccentArgb = 0xFF2040E0.toInt(),
            albumTintNeutral = false
        )
        val neutral = resolve(
            mode = CardBackgroundMode.ALBUM_ART,
            scheme = materialYouOnScheme,
            legacyCardArgb = legacyCardOn,
            legacyChargingArgb = legacyChargingOn,
            legacyPlaceholderArgb = legacyPlaceholderOn
        )
        // 通常カード・充電カード・プレースホルダーとも、同じ不透明度のまま色だけが変わる
        assertEquals(alphaOf(colored.cardArgb), alphaOf(neutral.cardArgb))
        assertEquals(alphaOf(colored.chargingArgb), alphaOf(neutral.chargingArgb))
        assertEquals(alphaOf(colored.placeholderArgb), alphaOf(neutral.placeholderArgb))
        // 無彩側は「primary を 0% 混ぜた有彩側」と完全に同じ式になる
        assertEquals(
            BackgroundColorRules.withAlpha(
                BackgroundColorRules.blendArgb(materialYouOnScheme.surfaceContainerHighArgb, 0xFFE02020.toInt(), 0f),
                0.94f
            ),
            neutral.cardArgb
        )
    }

    @Test
    fun `状態ピルの色_カードRGBを85パーセントにしても白くならずダークグレー`() {
        // CardSurfaceColors と同じ式（非標準モードのピル = カード色の RGB を α0.85 に）
        for (scheme in listOf(materialYouOnScheme, materialYouOffScheme)) {
            val r = resolve(
                mode = CardBackgroundMode.ALBUM_ART,
                scheme = scheme,
                legacyCardArgb = if (scheme === materialYouOffScheme) legacyCardOff else legacyCardOn
            )
            val pillArgb = BackgroundColorRules.withAlpha(r.cardArgb, 0.85f)
            assertEquals(85, (alphaOf(pillArgb) * 100 / 255))
            assertEquals(redOf(r.cardArgb), redOf(pillArgb))
            assertEquals(greenOf(r.cardArgb), greenOf(pillArgb))
            assertEquals(blueOf(r.cardArgb), blueOf(pillArgb))
            assertTrue("ピルの RGB は暗いグレー", redOf(pillArgb) < 0x80)
            assertNotEquals("ピルが白 α85% にならない", 0xFF, redOf(pillArgb))
            assertVisibleOutline(pillArgb, "状態ピル")
        }
    }

    // ------------------------------------------------------------ 他モードは従来どおり

    @Test
    fun `標準モードは従来のlegacy値をそのまま使う_MaterialYouON`() {
        val r = resolve(
            mode = CardBackgroundMode.STANDARD,
            scheme = materialYouOnScheme,
            legacyCardArgb = legacyCardOn,
            legacyChargingArgb = legacyChargingOn,
            legacyPlaceholderArgb = legacyPlaceholderOn
        )
        assertEquals(legacyCardOn, r.cardArgb)
        assertEquals(legacyChargingOn, r.chargingArgb)
        assertEquals(legacyPlaceholderOn, r.placeholderArgb)
        assertFalse(r.isLight)
        assertFalse(r.isCustomized)
    }

    @Test
    fun `標準モード_MaterialYouOFFの白10パーセントも黒画面の上では輪郭が残る`() {
        val r = resolve(
            mode = CardBackgroundMode.STANDARD,
            scheme = materialYouOffScheme
        )
        assertEquals(legacyCardOff, r.cardArgb)
        assertEquals(legacyChargingOff, r.chargingArgb)
        assertEquals(legacyPlaceholderOff, r.placeholderArgb)
        assertFalse(r.isLight)
        assertVisibleOutline(r.cardArgb, "標準カード(MY OFF)")
        assertVisibleOutline(r.chargingArgb, "標準充電カード(MY OFF)")
    }

    @Test
    fun `MaterialYouモードは従来どおりprimaryContainerを混ぜたテーマ面`() {
        val r = resolve(
            mode = CardBackgroundMode.MATERIAL_YOU,
            scheme = materialYouOnScheme
        )
        assertEquals(
            BackgroundColorRules.withAlpha(
                BackgroundColorRules.blendArgb(
                    materialYouOnScheme.surfaceContainerHighArgb,
                    materialYouOnScheme.primaryContainerArgb,
                    0.65f
                ),
                0.94f
            ),
            r.cardArgb
        )
        assertEquals(
            BackgroundColorRules.withAlpha(
                BackgroundColorRules.blendArgb(
                    materialYouOnScheme.surfaceContainerArgb,
                    materialYouOnScheme.primaryContainerArgb,
                    0.65f
                ),
                0.90f
            ),
            r.chargingArgb
        )
        assertFalse(r.isLight)
        assertTrue(r.isCustomized)
    }

    @Test
    fun `色を指定モードは従来どおり指定色と透明度`() {
        val r = resolve(
            mode = CardBackgroundMode.CUSTOM,
            scheme = materialYouOnScheme,
            customHex = "#2A2A2E",
            alphaPercent = 80
        )
        assertEquals(
            BackgroundColorRules.withAlphaPercent(0xFF2A2A2E.toInt(), 80),
            r.cardArgb
        )
        assertEquals(r.cardArgb, r.chargingArgb)
        assertEquals(
            BackgroundColorRules.withAlphaPercent(
                BackgroundColorRules.darkenArgb(0xFF2A2A2E.toInt(), 0.22f),
                80
            ),
            r.placeholderArgb
        )
        assertTrue(r.isCustomized)
    }

    @Test
    fun `ジャケット連動の説明文は曲情報なしでテーマ面にすると案内する`() {
        val description = CardBackgroundMode.ALBUM_ART.description
        assertTrue(description.contains("テーマ面"))
        assertFalse(description.contains("無いときは標準"))
    }
}
