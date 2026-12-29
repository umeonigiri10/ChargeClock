package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.5.4 の回帰テスト: テーマの明暗 → ステータスバー／ナビゲーションバーのアイコン明暗。
 *
 * 依頼（うらんさんの実機フィードバック）: 端末がライトモードのとき、ダーク背景の設定画面で
 * 時計・電池・アイコンが黒くなって背景に溶けていた。ダークテーマなら必ず白アイコン
 * （isAppearanceLight* = false）、ライトテーマなら黒アイコン（true）になること。
 */
class SystemBarAppearanceTest {

    @Test
    fun `ダークテーマでは白アイコン（ライト外観にしない）`() {
        assertFalse(SystemBarAppearance.appearanceLightBars(darkTheme = true))
    }

    @Test
    fun `ライトテーマでは黒アイコン（ライト外観にする）`() {
        assertTrue(SystemBarAppearance.appearanceLightBars(darkTheme = false))
    }

    @Test
    fun `アプリの黒背景はダークテーマと判定する`() {
        // FallbackDarkColors / dynamicDarkColorScheme の background は Color.Black。
        assertTrue(SystemBarAppearance.isDarkBackground(0xFF000000.toInt()))
        // カード地（surfaceContainer 0xFF141414）もダーク。
        assertTrue(SystemBarAppearance.isDarkBackground(0xFF141414.toInt()))
        // ジャケット色由来のダーク配色の背景も暗い。
        assertTrue(SystemBarAppearance.isDarkBackground(0xFF0B1020.toInt()))
    }

    @Test
    fun `明るい背景はライトテーマと判定する`() {
        assertFalse(SystemBarAppearance.isDarkBackground(0xFFFFFFFF.toInt()))
        assertFalse(SystemBarAppearance.isDarkBackground(0xFFF5F5F5.toInt()))
    }
}
