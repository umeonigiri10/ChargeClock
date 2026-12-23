package com.umeonigiri.chargescreensaver.ui

import kotlin.math.abs
import kotlin.math.exp

/**
 * オーディオビジュアライザーの表示用の補間（v1.5.2）。
 *
 * `Visualizer` の FFT は最大 30fps でしか届かないが、画面は 60fps 以上で描かれる。
 * 届いた値をそのまま描くと「30fps のカクつき」と「更新タイミングのズレ」が出るので、
 * 描画のたびに目標値へ少しずつ寄せて、滑らかに見せる。
 *
 *  - **上げるときは速く**（[RISE_RATE]）、ビートにキレよく反応する。
 *  - **下がるときはゆっくり**（[FALL_RATE]）、スッと落ちずに余韻を残す。
 *  - どちらも `1 - exp(-rate * dt * 60)` の指数スムージングなので、
 *    **フレームレートが変わっても同じ速さ**になる（90Hz・120Hz の端末でも同じ動き）。
 *    60fps では 1フレームあたり上げ 0.30・下げ 0.11 に相当する。
 *
 * Android に触らない純粋な関数だけにして、ユニットテストで確かめられるようにしている。
 */
internal object VisualizerInterpolation {

    /** 上げるときの速さ（60fps で1フレーム 0.35 相当）。 */
    const val RISE_RATE = 0.35f

    /** 下がるときの速さ（60fps で1フレーム 0.12 相当）。 */
    const val FALL_RATE = 0.12f

    /** 指数スムージングの基準フレームレート（[RISE_RATE] / [FALL_RATE] の意味）。 */
    const val REFERENCE_FPS = 60f

    /**
     * 1フレームとして扱う時間の上限（秒）。アプリが止まっていた・画面が消えていた等で
     * 何秒も空いたときに、いきなり目標値へ飛ばないよう 0.1 秒で頭打ちにする。
     */
    const val MAX_STEP_SECONDS = 0.1f

    /** これ以下の差は目標値と同じとみなして、細かな揺れを止める。 */
    const val SNAP_EPSILON = 0.001f

    /** [dtSeconds] のあいだに [current] を [target] へ寄せた値。 */
    fun step(current: Float, target: Float, dtSeconds: Float): Float {
        val from = if (current.isFinite()) current.coerceIn(0f, 1f) else 0f
        // 目標が壊れている（NaN・無限）ときは、今の値をそのまま保つ
        val goal = if (target.isFinite()) target.coerceIn(0f, 1f) else from
        val dt = if (dtSeconds.isFinite()) dtSeconds.coerceIn(0f, MAX_STEP_SECONDS) else 0f
        if (dt <= 0f) return from
        val difference = goal - from
        if (abs(difference) <= SNAP_EPSILON) return goal
        val rate = if (difference > 0f) RISE_RATE else FALL_RATE
        val alpha = 1f - exp(-rate * dt * REFERENCE_FPS)
        return (from + difference * alpha).coerceIn(0f, 1f)
    }

    /**
     * 配列版。`current` を書き換えて返す（毎フレームの配列確保を避ける）。
     * `target` が短いときは足りないぶんを 0 として扱う。
     */
    fun step(current: FloatArray, target: FloatArray, dtSeconds: Float): FloatArray {
        for (index in current.indices) {
            val goal = if (index < target.size) target[index] else 0f
            current[index] = step(current[index], goal, dtSeconds)
        }
        return current
    }
}
