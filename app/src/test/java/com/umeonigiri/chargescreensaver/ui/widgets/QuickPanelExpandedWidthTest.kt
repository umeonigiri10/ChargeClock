package com.umeonigiri.chargescreensaver.ui.widgets

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.3.11: 配置編集のクイックパネル（展開時）の幅の計算を確かめる。
 *
 * 実機スクリーンショット（AQUOS R10 縦 360dp 幅・2026-12-26 10:44）では、展開パネルが
 * 旧式の `max(280dp, 上限幅×0.88)` で 280dp しかなく、左のドラッググリップと右の
 * 「折りたたむ ▼」に挟まれた本文が約 150dp しか使えず、「スタックから外す」の右端切れ・
 * 「−/＋」のバラけ・背後チップとの重なりが起きていた。
 * 縦画面では画面幅いっぱい近く（上限 360dp）まで広げて折り返し表示する。
 */
class QuickPanelExpandedWidthTest {

    @Test
    fun `縦画面（AQUOS R10 360dp幅・左右4dp余白で最大304dp）では最大幅いっぱいまで広げる`() {
        // canvas 312dp − 左右の余白 4dp×2 = 304dp
        val width = quickPanelExpandedWidthDp(panelMaxWidthDp = 304f, isLandscape = false)
        assertEquals("旧式の 280dp より広い（パネル最大幅いっぱい）", 304f, width, 0.01f)
        assertTrue("本文に使える幅が旧式（280dp パネルで約150dp）より大きく増える", width > 280f)
    }

    @Test
    fun `縦画面で最大幅が360dpを超えるときは360dpで止める`() {
        assertEquals(360f, quickPanelExpandedWidthDp(panelMaxWidthDp = 600f, isLandscape = false), 0.01f)
        assertEquals(360f, quickPanelExpandedWidthDp(panelMaxWidthDp = 360f, isLandscape = false), 0.01f)
    }

    @Test
    fun `縦画面で最大幅が狭いときは最大幅を超えない`() {
        assertEquals(240f, quickPanelExpandedWidthDp(panelMaxWidthDp = 240f, isLandscape = false), 0.01f)
    }

    @Test
    fun `横画面は従来どおり最大幅の88パーセント（最小280dp）のまま`() {
        // 横画面のキャンバス上限幅 830dp → 830 × 0.88 = 730.4dp
        assertEquals(730.4f, quickPanelExpandedWidthDp(panelMaxWidthDp = 830f, isLandscape = true), 0.01f)
        // 狭い横画面では最小 280dp（最大幅は超えない）
        assertEquals(280f, quickPanelExpandedWidthDp(panelMaxWidthDp = 300f, isLandscape = true), 0.01f)
        assertEquals(260f, quickPanelExpandedWidthDp(panelMaxWidthDp = 260f, isLandscape = true), 0.01f)
    }

    @Test
    fun `壊れた値でも1dp以上を返す`() {
        assertTrue(quickPanelExpandedWidthDp(panelMaxWidthDp = 0f, isLandscape = false) >= 1f)
        assertTrue(quickPanelExpandedWidthDp(panelMaxWidthDp = 0f, isLandscape = true) >= 1f)
    }
}
