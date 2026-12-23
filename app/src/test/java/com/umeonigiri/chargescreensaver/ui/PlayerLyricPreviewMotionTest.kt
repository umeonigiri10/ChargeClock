package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.8.1: 音楽プレーヤーモード「曲」タブの1行歌詞が、行の切り替わりで動く向き。
 *
 * 依頼：「音楽プレーヤーモード中のジャケット拡大画面でも1行の歌詞は滑らかなアニメーションで動くようにして」。
 *
 *  - 次の行へ進むとき：下から入り、古い行は上へ抜ける
 *  - 前に戻した（シーク）とき：上から入り、古い行は下へ抜ける
 *  - 同じ行のままなら「進む」と同じ向き（戻ったように見せない）
 */
class PlayerLyricPreviewMotionTest {

    @Test
    fun `次の行へ進むと下から入って上へ抜ける`() {
        assertTrue(PlayerLyricPreviewMotion.isForward(previousIndex = 3, currentIndex = 4))
        assertTrue("入る行は下（＋）", PlayerLyricPreviewMotion.enterOffsetPx(forward = true, heightPx = 40f) > 0f)
        assertTrue("抜ける行は上（−）", PlayerLyricPreviewMotion.exitOffsetPx(forward = true, heightPx = 40f) < 0f)
    }

    @Test
    fun `前の行へ戻すと上から入って下へ抜ける`() {
        assertFalse(PlayerLyricPreviewMotion.isForward(previousIndex = 8, currentIndex = 5))
        assertTrue("入る行は上（−）", PlayerLyricPreviewMotion.enterOffsetPx(forward = false, heightPx = 40f) < 0f)
        assertTrue("抜ける行は下（＋）", PlayerLyricPreviewMotion.exitOffsetPx(forward = false, heightPx = 40f) > 0f)
    }

    @Test
    fun `移動量は枠の高さぶん（枠の外から入る）`() {
        assertEquals(48f, PlayerLyricPreviewMotion.enterOffsetPx(forward = true, heightPx = 48f), 0f)
        assertEquals(-48f, PlayerLyricPreviewMotion.enterOffsetPx(forward = false, heightPx = 48f), 0f)
        assertEquals(-48f, PlayerLyricPreviewMotion.exitOffsetPx(forward = true, heightPx = 48f), 0f)
        assertEquals(48f, PlayerLyricPreviewMotion.exitOffsetPx(forward = false, heightPx = 48f), 0f)
    }

    @Test
    fun `同じ行番号なら進む向き（戻ったように見せない）`() {
        assertTrue(PlayerLyricPreviewMotion.isForward(previousIndex = 2, currentIndex = 2))
        assertTrue("行が分からないとき（−1同士）も同じ", PlayerLyricPreviewMotion.isForward(-1, -1))
    }

    @Test
    fun `前奏から最初の行へ進むのも下から`() {
        assertTrue(PlayerLyricPreviewMotion.isForward(previousIndex = -1, currentIndex = 0))
    }

    @Test
    fun `所要時間はフェードよりスライドが長い（0_75倍速を掛ける前）`() {
        assertTrue(PlayerLyricPreviewMotion.SLIDE_MS > PlayerLyricPreviewMotion.FADE_MS)
        assertTrue(PlayerLyricPreviewMotion.FADE_MS > 0)
    }
}
