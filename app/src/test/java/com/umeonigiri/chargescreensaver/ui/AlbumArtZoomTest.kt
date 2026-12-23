package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.1.16: ジャケットタップでプレーヤーモードを開くときの開閉条件と寸法。
 *
 * v2.1 で拡大オーバーレイを廃止したため、sizeDp などの旧定数は削除した。
 * ここでは現在も使っている canZoom / shouldAutoClose / THUMB_CORNER_RADIUS_DP を確かめる。
 */
class AlbumArtZoomTest {

    @Test
    fun `ジャケットを表示していて再生中でジャケットがあればタップできる`() {
        assertTrue(AlbumArtZoom.canZoom(showAlbumArt = true, mediaActive = true, hasArt = true))
        assertFalse(AlbumArtZoom.canZoom(showAlbumArt = false, mediaActive = true, hasArt = true))
        assertFalse(AlbumArtZoom.canZoom(showAlbumArt = true, mediaActive = false, hasArt = true))
        assertFalse(AlbumArtZoom.canZoom(showAlbumArt = true, mediaActive = true, hasArt = false))
    }

    @Test
    fun `再生が止まったかジャケットが消えたら自動で閉じる`() {
        assertFalse(AlbumArtZoom.shouldAutoClose(mediaActive = true, hasArt = true))
        assertTrue(AlbumArtZoom.shouldAutoClose(mediaActive = false, hasArt = true))
        assertTrue(AlbumArtZoom.shouldAutoClose(mediaActive = true, hasArt = false))
        assertTrue(AlbumArtZoom.shouldAutoClose(mediaActive = false, hasArt = false))
    }

    @Test
    fun `小さなジャケットの角丸は10dp`() {
        assertEquals(10f, AlbumArtZoom.THUMB_CORNER_RADIUS_DP, 0.0001f)
    }
}
