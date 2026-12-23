package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.service.MediaInfoState
import com.umeonigiri.chargescreensaver.service.PlaybackSeek

/**
 * v1.8.2: プレーヤーモードのシークバーの進捗（純粋ロジック・テスト可能）。
 *
 * 依頼：「ジャケット拡大画面での操作バーの動きが滑らかではないから他の操作バーと
 * 同じようにして」。
 *
 * これまでは画面の1秒更新に合わせて進捗を計算していたため、横幅いっぱいの
 * プレーヤーのバーでは1秒ぶんの飛びがはっきり見えていた。そこで描画のたびに
 * **セッションが位置を書いた時刻からの経過×再生速度**で現在位置を進め、
 * 1フレームずつ滑らかに動かす（波の位相も途切れない）。
 *
 * ここには「いまの進捗はいくつか」だけを置き、Compose の状態には触れない。
 */
internal object PlayerSeekSmoothing {

    /**
     * 再生中の進捗。`PlaybackState.position` を、位置を書いた時刻からの経過で
     * [nowElapsedMs] まで進めてから割合にする（[MediaInfoState.currentPositionMs]）。
     */
    fun liveFraction(media: MediaInfoState, durationMs: Long, nowElapsedMs: Long): Float =
        PlaybackSeek.progress(media.currentPositionMs(nowElapsedMs), durationMs)
            .coerceIn(0f, 1f)

    /**
     * 一時停止・ドラッグ中の進捗。ドラッグ中は指の位置をそのまま使う。
     * 一時停止中は画面が持っている位置（1秒更新）のまま止める。
     */
    fun restingFraction(currentMs: Long, durationMs: Long, scrubFraction: Float?): Float =
        if (scrubFraction != null) {
            scrubFraction.coerceIn(0f, 1f)
        } else {
            PlaybackSeek.progress(currentMs, durationMs).coerceIn(0f, 1f)
        }
}
