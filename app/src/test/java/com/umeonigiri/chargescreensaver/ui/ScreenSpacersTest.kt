package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.3.1: 画面の縦の余白配分。
 *
 * 「全体をもっと上へ寄せて、下に通知カードを出すスペースを空ける」という実機の指摘に対して、
 * 時計と各セクションの間の余白を減らし、その分を画面下（通知カードの下）へ回したことを確かめる。
 */
class ScreenSpacersTest {

    /** 実機（AQUOS R10 / 360x780dp・歌詞あり）で中身を引いたあとの余りの高さの目安。 */
    private val freeDp = 108f

    @Test
    fun `画面下に余白の大半を回す`() {
        assertTrue(screensaverSpacers.bottomGapDp(freeDp) >= freeDp * 0.85f)
    }

    @Test
    fun `時計より上で使う余白は全体の15パーセント以下`() {
        assertTrue(screensaverSpacers.upperShare <= 0.15f)
        assertTrue(screensaverSpacers.upperShare > 0f)
    }

    @Test
    fun `実機相当の余りで下に90dp以上空く`() {
        val bottom = screensaverSpacers.bottomGapDp(freeDp)
        assertTrue("bottom=$bottom", bottom >= 90f)
        // 比率の合計が1を超えず、下＋上の合計が余りと一致する
        assertEquals(
            freeDp,
            screensaverSpacers.bottomGapDp(freeDp) + screensaverSpacers.upperGapsDp(freeDp),
            0.01f
        )
    }

    @Test
    fun `時計と各セクションの間は18dp以内に収める`() {
        assertTrue(screensaverSpacers.upperGapsDp(freeDp) <= 18f)
    }


    @Test
    fun `通知カード1枚が余裕を持って収まる`() {
        val bottom = screensaverSpacers.bottomGapDp(freeDp)
        // 1枚のときの目安：アバター46dp＋上下の余白13dp×2＋上の間隔14dp
        val oneCard = 46f + 13f * 2f + 14f
        assertTrue("1枚: $oneCard <= $bottom", oneCard <= bottom)
        assertTrue("余り 8dp 以上", bottom - oneCard >= 8f)
    }

    @Test
    fun `余りが無いときは0を返す`() {
        assertEquals(0f, screensaverSpacers.gapDp(screensaverSpacers.bottom, 0f), 0f)
        assertEquals(0f, screensaverSpacers.bottomGapDp(-10f), 0f)
    }
}
