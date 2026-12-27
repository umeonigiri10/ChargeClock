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
     * v2.3.19: 自動で閉じるまでの猶予（ms）。
     *
     * 曲切替の途中で再生状態（`isActive`）が一瞬 false に揺らぐことがあるため、
     * 再生が止まってからこの時間だけ待ち、そのあいだに再生中へ戻れば閉じない。
     * 本当に停止したときは約1秒後に通常画面へ戻る。
     */
    const val AUTO_CLOSE_GRACE_MS = 1_000L

    /**
     * ジャケットを拡大できる状態か。
     *
     * 設定でジャケットを表示していて、再生中のメディアがあり、そのジャケットが取れている
     * 3つがそろったときだけタップを受け付ける（取れていない曲で押しても何も起きない）。
     */
    fun canZoom(showAlbumArt: Boolean, mediaActive: Boolean, hasArt: Boolean): Boolean =
        showAlbumArt && mediaActive && hasArt

    /**
     * 拡大表示（音楽プレーヤーモード）を自動で閉じるか。
     *
     * v2.3.18 までは `!mediaActive || !hasArt` だった。v2.3.18 でジャケットの取得・コピーを
     * バックグラウンドへ移してから、曲を次へ進めた直後に新しいジャケットが届くまで
     * `albumArt` が一瞬 null になり、この条件が誤って発火してプレーヤーモードが強制的に
     * 通常画面へ戻されていた（縦横共通）。
     *
     * v2.3.19 からはジャケットの有無では閉じず、再生が本当に終わった（[mediaActive] = false）
     * ときだけ閉じる。ジャケットが無い曲はプレーヤー内で音符のプレースホルダーを出す。
     * 呼び出し側は [AUTO_CLOSE_GRACE_MS] 待ってから閉じ、一瞬の false 揺らぎを吸収する。
     */
    fun shouldAutoClose(mediaActive: Boolean): Boolean = !mediaActive
}
