package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.3.1: シークバーの現在位置の縦棒。
 *
 * 夜間減光（22:00〜06:00）中に縦棒が半透明になり、後ろの波線の端が透けていた。
 * 縦棒を「不透明な色＋もっと太い黒の下地」で描くことで、後ろが一切透けないことを確かめる。
 */
class SeekThumbStyleTest {

    @Test
    fun `下地は縦棒より左右1dpずつ太い`() {
        assertEquals(5.5f, SeekThumbStyle.backingWidthDp(), 0.001f)
        assertTrue(SeekThumbStyle.backingWidthDp() > SeekThumbStyle.WIDTH_DP)
        // 片側 1dp ずつ広がっている
        assertEquals(
            1f,
            (SeekThumbStyle.backingWidthDp() - SeekThumbStyle.WIDTH_DP) / 2f,
            0.001f
        )
    }

    @Test
    fun `下地は波線の丸い線端を隠せる`() {
        // 再生側の線は 2.5dp。縦棒の中心から 1.25dp まで丸い端が出る
        assertTrue(SeekThumbStyle.coversWaveEnd(waveStrokeDp = 2.5f))
        // 下地の半幅（2.75dp）より太い線は隠しきれない
        assertFalse(SeekThumbStyle.coversWaveEnd(waveStrokeDp = 6f))
    }

    @Test
    fun `縦棒の色は黒に合成した不透明な色になる`() {
        // 夜間減光 alpha 0.78 の白 → 黒の上では 0.78 の明るさで、alpha は 1（透けない）
        assertEquals(0.78f, SeekThumbStyle.overBlack(1f, 0.78f), 0.001f)
        assertEquals(1f, SeekThumbStyle.OPAQUE_ALPHA, 0f)
        // Material You の色成分でも同じく掛け算で落ちる
        assertEquals(0.624f, SeekThumbStyle.overBlack(0.8f, 0.78f), 0.001f)
        // 範囲外の値は 0..1 に丸める
        assertEquals(1f, SeekThumbStyle.overBlack(1.2f, 1f), 0f)
        assertEquals(0f, SeekThumbStyle.overBlack(-0.2f, 1f), 0f)
        assertEquals(0f, SeekThumbStyle.overBlack(1f, 0f), 0f)
    }

    @Test
    fun `シーク中は縦棒が少し伸びる`() {
        assertTrue(SeekThumbStyle.SCRUB_HEIGHT_DP > SeekThumbStyle.HEIGHT_DP)
        assertEquals(14f, SeekThumbStyle.HEIGHT_DP, 0f)
        assertEquals(16f, SeekThumbStyle.SCRUB_HEIGHT_DP, 0f)
    }
}
