package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * v2.3.7: 歌詞拡大モードのクレジット幅の配分。
 *
 * 依頼「誰が提供してくれたのかが切れてる」への対応。固定 36% をやめ、曲名・歌手名の
 * 自然な幅と行全体の 58% の上限から、クレジットに使ってよい幅を決める。
 */
class LyricsCreditWidthTest {

    private val fraction = PlayerModeStyle.LYRICS_CREDIT_MAX_FRACTION

    @Test
    fun `上限は55から60パーセントの範囲`() {
        assertEquals(0.58f, fraction, 0f)
        assert(fraction >= 0.55f && fraction <= 0.60f)
    }

    @Test
    fun `曲名が短いときは余白をクレジットがフルに使える`() {
        // 行幅 300px・曲名 100px → 残り 200px が上限（58% の 174px より大きい）
        assertEquals(200f, LyricsCreditWidth.maxWidthPx(300f, 100f, fraction), 0f)
    }

    @Test
    fun `曲名が長いときは行幅の上限で頭打ちになる`() {
        // 行幅 300px・曲名 250px → 残り 50px より上限 58%（174px）を優先
        assertEquals(174f, LyricsCreditWidth.maxWidthPx(300f, 250f, fraction), 0.001f)
        // 曲名が行幅を超えても上限を超えない
        assertEquals(174f, LyricsCreditWidth.maxWidthPx(300f, 400f, fraction), 0.001f)
    }

    @Test
    fun `曲名が無いときは行幅いっぱいまで使える`() {
        assertEquals(300f, LyricsCreditWidth.maxWidthPx(300f, 0f, fraction), 0f)
    }

    @Test
    fun `幅が0以下のときは0`() {
        assertEquals(0f, LyricsCreditWidth.maxWidthPx(0f, 100f, fraction), 0f)
        assertEquals(0f, LyricsCreditWidth.maxWidthPx(-10f, 100f, fraction), 0f)
        assertEquals(0f, LyricsCreditWidth.maxWidthPx(Float.NaN, 100f, fraction), 0f)
    }
}
