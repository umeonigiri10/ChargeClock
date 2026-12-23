package com.umeonigiri.chargescreensaver.ui

/**
 * 充電画面の縦の余白配分（v1.3.1）。
 *
 * 時計・バッテリー・残り目安・音楽・歌詞を全体に上へ詰め、空いた高さを画面下
 * （通知カードを出すスペース）へ回す。値は `Column` の `Spacer(weight)` へ渡す比率で、
 * 中身の高さを引いた「余りの高さ」をこの比率で分ける。
 *
 * 以前（v1.0.12〜v1.3.0）は上下のバランスを優先して下の比率を 0.90 にしていたため、
 * 残りの約41%が時計と各セクションの間へ回り、通知カードが1枚出るだけで
 * 画面下端にぴったり寄っていた。v1.3.1 は下へ 87% を回し、セクション間は控えめにする。
 *
 * Android の型を持たないので、ユニットテストで配分を確かめられる。
 */
internal data class ScreenSpacers(
    /** 充電状態バッジ → 時計 */
    val top: Float,
    /** 日付 → バッテリー残量 */
    val afterClock: Float,
    /** 追加情報 → 残り時間の目安 */
    val afterBattery: Float,
    /** 残り時間の目安 → 音楽スペース */
    val afterEstimate: Float,
    /** 通知カードの下（画面下の余白） */
    val bottom: Float
) {
    val total: Float get() = top + afterClock + afterBattery + afterEstimate + bottom

    /** 比率 [weight] の Spacer が受け取る高さ（dp）。 */
    fun gapDp(weight: Float, freeDp: Float): Float =
        if (total <= 0f || freeDp <= 0f) 0f else freeDp * weight / total

    /** 画面下（通知カードの下）に空く高さ（dp）。 */
    fun bottomGapDp(freeDp: Float): Float = gapDp(bottom, freeDp)

    /** 時計より上で使う余白の割合。残りが下（通知スペース）に回る。 */
    val upperShare: Float get() = if (total <= 0f) 0f else (total - bottom) / total

    /** 時計より上で使う余白の合計（dp）。 */
    fun upperGapsDp(freeDp: Float): Float =
        gapDp(top + afterClock + afterBattery + afterEstimate, freeDp)
}

/**
 * v1.3.1 の配分。全体を上へ詰め、画面下に通知カード1枚（約84dp）が
 * 余裕を持って収まる高さを残す。
 */
internal val screensaverSpacers = ScreenSpacers(
    top = 0.05f,
    afterClock = 0.12f,
    afterBattery = 0.10f,
    afterEstimate = 0.08f,
    bottom = 2.40f
)
