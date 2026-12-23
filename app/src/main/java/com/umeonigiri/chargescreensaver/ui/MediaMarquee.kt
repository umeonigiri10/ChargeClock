package com.umeonigiri.chargescreensaver.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 曲名・歌手名が収まらないときに右から左へ流すマーキー（v1.4.5）の設定。
 *
 * - 幅が足りて収まる曲は静止したまま（`Modifier.basicMarquee` は内容が収まると動かない）。
 * - 収まらない曲だけ、開始前に少し待ってから右から左へ流れ、ループし続ける。
 * - 速さ・待ち時間はアプリ共通のアニメ速度0.75倍の仕様に合わせる
 *   （既定 30dp/s → 22.5dp/s、既定 1,200ms → 1,600ms）。
 * - 曲が変わったら [restartKey] で作り直して、流れを先頭からやり直す
 *   （新しい曲が前の曲と同じ幅でも途中から流れ出さないように）。
 */
internal object MediaMarquee {

    /** `MarqueeDefaults.Velocity`（30dp/s）を0.75倍した流れる速さ（dp/秒）。 */
    const val VELOCITY_DP_PER_SECOND: Float = 30f * MOTION_SPEED_SCALE

    /** `MarqueeDefaults.Velocity` の基準値（dp/秒）。 */
    const val BASE_VELOCITY_DP_PER_SECOND: Float = 30f

    /** 曲が変わってから流れ出すまでの待ち（ms）。既定 1,200ms を0.75倍仕様の時間へ。 */
    val INITIAL_DELAY_MS: Int = BASE_DELAY_MS.motionMillis()

    /** 1周流れ終わって次の周が始まるまでの待ち（ms）。0.75倍仕様の時間。 */
    val REPEAT_DELAY_MS: Int = BASE_DELAY_MS.motionMillis()

    /** ループ回数。無制限に流し続ける。 */
    const val ITERATIONS: Int = Int.MAX_VALUE

    /** 待ち時間の基準値（`MarqueeDefaults.RepeatDelayMillis`）。 */
    private const val BASE_DELAY_MS = 1_200

    /** 流れる速さ（Dp）。 */
    val velocity: Dp get() = VELOCITY_DP_PER_SECOND.dp

    /**
     * マーキーを作り直すためのキー。
     * 曲（曲名・歌手名）が変わったときだけ変わるので、`key(...)` に渡すと先頭から流れ直す。
     */
    fun restartKey(title: String, artist: String): String = "$title\u0000$artist"
}
