package com.umeonigiri.chargescreensaver.service

import kotlin.math.roundToLong

/**
 * 再生位置バーの計算（v1.2.0）。
 * Android の型を持たないので、シーク位置や進捗の計算をそのままユニットテストできる。
 */
object PlaybackSeek {

    /** 曲の長さに対する進捗 0..1。長さが不明（0以下）なら 0。 */
    fun progress(currentMs: Long, durationMs: Long): Float {
        if (durationMs <= 0L) return 0f
        return (currentMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    }

    /**
     * バー上の指の位置（px）→ バー全体に対する割合 0..1。
     * 波打つバーの進捗の頭も `fraction * width` の位置にあるので、タップした位置と
     * [thumbCenterX] が指の下で一致する（v1.2.2）。
     */
    fun fractionAt(xPx: Float, widthPx: Float): Float {
        if (widthPx <= 0f) return 0f
        return (xPx / widthPx).coerceIn(0f, 1f)
    }

    /** 割合 0..1 → シーク先のミリ秒。長さが不明なら 0。 */
    fun positionMsAt(fraction: Float, durationMs: Long): Long {
        if (durationMs <= 0L) return 0L
        val clamped = fraction.coerceIn(0f, 1f).toDouble()
        return (clamped * durationMs.toDouble()).roundToLong().coerceIn(0L, durationMs)
    }

    /**
     * 進捗 0..1 → 再生バー上のサム（現在位置の縦棒）の中心 X（px）。
     *
     * v1.2.2: 波打つバー（`LinearWavyProgressIndicator`）は、進捗の頭の中心を
     * `fraction * width` に置き、丸い線端（StrokeCap.Round）を線幅の半分だけ外へ出す
     * （material3 の `LinearWavyProgressModifiers.kt` / `updateDrawPaths`）。
     * そこで縦棒はその頭の中心に置く。丸い線端は縦棒の半幅（約 1.75dp > 線幅の半分 1.25dp）
     * の内側に隠れるので、波線が縦棒の右へ飛び出して見えない。
     * v1.2.1 は両端から縦棒の半幅だけ内側へ寄せた範囲を割合で割っていたため、
     * 終盤（fraction > 0.5）で縦棒が波線の頭より内側へずれ、丸い先端が右へ突き抜けていた。
     * 端だけは縦棒の半分がバーの外へはみ出さない位置で止める。
     */
    fun thumbCenterX(
        fraction: Float,
        widthPx: Float,
        thumbHalfWidthPx: Float
    ): Float {
        if (widthPx <= 0f) return 0f
        val half = thumbHalfWidthPx.coerceAtLeast(0f)
        val start = half
        val end = widthPx - half
        // バーが縦棒2本分より狭いときは中央に置く
        if (end <= start) return widthPx / 2f
        return (fraction.coerceIn(0f, 1f) * widthPx).coerceIn(start, end)
    }

    /** シーク要求を 0..曲の長さ に収める（長さが不明なら 0 以上だけ保証）。 */
    fun targetMs(requestedMs: Long, durationMs: Long): Long {
        val floor = requestedMs.coerceAtLeast(0L)
        return if (durationMs > 0L) floor.coerceAtMost(durationMs) else floor
    }

    /**
     * `PlaybackState` が持つ「位置の基準」から、いまの再生位置を求める（v1.3.5）。
     *
     * `PlaybackState.position` は、そのアプリが最後に `setPlaybackState()` した時点の
     * 位置そのもので、再生中でもそこから時間ぶん進んだ値にはなっていない。
     * Android の通知プレイヤーのシークバーも同じように、
     * 「位置＋（いま - 更新時刻）× 再生速度」で今の位置を出している。
     *
     * ここを生の position のままでシークの成否を判定していたため、
     * 位置の基準をたまにしか更新しないアプリ（例：Apple Music）では、
     * シークが効いていても「効いていない」と誤判定し、表示を古い位置へ戻してしまっていた。
     */
    fun extrapolatedPositionMs(
        basePositionMs: Long,
        playing: Boolean,
        speed: Float,
        lastUpdateElapsedMs: Long,
        nowElapsedMs: Long
    ): Long {
        val base = basePositionMs.coerceAtLeast(0L)
        if (!playing) return base
        if (lastUpdateElapsedMs <= 0L) return base
        val elapsed = (nowElapsedMs - lastUpdateElapsedMs).coerceAtLeast(0L)
        val rate = if (speed > 0f) speed else 1f
        return base + (elapsed * rate).toLong()
    }
}
