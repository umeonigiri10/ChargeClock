package com.umeonigiri.chargescreensaver.ui

/**
 * ジャケットタップでプレーヤーモードを開くときの寸法と開閉条件（v1.5.5 の拡大表示から移行）。
 *
 * スクリーンセーバーの再生中メディア欄にあるジャケット（84dp の小さな四角）をタップすると
 * プレーヤーモードへ移動する。v2.1 で拡大オーバーレイを廃止したため、いまは
 * タップ可否（[canZoom]）・自動で閉じる条件（[shouldAutoClose]）・小ジャケットの角丸だけを使う。
 */
object AlbumArtZoom {

    /** 小さなジャケットの角丸（dp）。`MediaBandStyle` の四角と揃える。 */
    const val THUMB_CORNER_RADIUS_DP = 10f

    /**
     * ジャケットを拡大できる状態か。
     *
     * 設定でジャケットを表示していて、再生中のメディアがあり、そのジャケットが取れている
     * 3つがそろったときだけタップを受け付ける（取れていない曲で押しても何も起きない）。
     */
    fun canZoom(showAlbumArt: Boolean, mediaActive: Boolean, hasArt: Boolean): Boolean =
        showAlbumArt && mediaActive && hasArt

    /**
     * 拡大表示を自動で閉じるか。
     *
     * 再生が終わった・別の曲に変わってジャケットが一時的に消えた、といったときに
     * 古いジャケットを出したままにしないため、表示側はこれが true になったら閉じる。
     */
    fun shouldAutoClose(mediaActive: Boolean, hasArt: Boolean): Boolean = !mediaActive || !hasArt
}
