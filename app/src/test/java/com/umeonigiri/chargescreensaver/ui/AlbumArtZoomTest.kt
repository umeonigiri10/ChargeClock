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
 *
 * v2.3.19: shouldAutoClose は「本当に再生が終わったときだけ」に変更した
 * （曲切替直後の非同期なジャケット取得で albumArt が一瞬 null になっても閉じない）。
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
    fun `再生が止まったときだけ自動で閉じる`() {
        assertFalse(AlbumArtZoom.shouldAutoClose(mediaActive = true))
        assertTrue(AlbumArtZoom.shouldAutoClose(mediaActive = false))
    }

    @Test
    fun `v2_3_19_曲切替でジャケットが一時的にnullでも再生中なら閉じない`() {
        // v2.3.18 の非同期取得では、曲を次へ進めた直後に新しいジャケットが届くまで
        // albumArt == null（hasArt == false）になる。以前の `!mediaActive || !hasArt` だと
        // ここで閉じていた。いまは mediaActive だけを見るので、ジャケットの有無に関係なく
        // 再生中は閉じない（ジャケットが無い曲は音符のプレースホルダーを出す）。
        // タップ受付（canZoom）はジャケットが届くまで false のまま（誤タップ防止）。
        assertFalse(AlbumArtZoom.canZoom(showAlbumArt = true, mediaActive = true, hasArt = false))
        assertFalse(AlbumArtZoom.shouldAutoClose(mediaActive = true))

        // 曲切替のあいだ、isActive が一瞬 false に揺れても猶予の内側では閉じない想定。
        // 猶予は一瞬の揺らぎ（数十〜数百ms）より長く、本当の停止からは1秒程度で戻せる範囲。
        assertTrue(AlbumArtZoom.AUTO_CLOSE_GRACE_MS >= 500L)
        assertTrue(AlbumArtZoom.AUTO_CLOSE_GRACE_MS <= 2_000L)
    }

    @Test
    fun `小さなジャケットの角丸は10dp`() {
        assertEquals(10f, AlbumArtZoom.THUMB_CORNER_RADIUS_DP, 0.0001f)
    }
}
