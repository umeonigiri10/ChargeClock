package com.umeonigiri.chargescreensaver.ui

import kotlin.math.abs

/**
 * ジャケットを横にスライドしたときの「すりガラス風」の曇り（v1.9.3）。
 *
 * 依頼：「ジャケット横スライド時の『すりガラス風』曇り表現」。
 * 指の移動量（曲送りのしきい値を1とする比）に連動して、
 *  - ぼかし（0dp → 最大 14dp）
 *  - ほんのり霞むオーバーレイ（0 → 最大 0.20）
 * を強める。指を離して中央へ戻れば自動的に晴れ、そのまま曲送りが成立すれば
 * 曇ったままスッと画面の外へ飛んでいく（送り出しも同じ [drag] 量で進むため）。
 *
 * v1.9.7: 依頼「ジャケット横スライド時のブラーをゆっくりめに」。
 *   [progress] のカーブを `smoothstep`（中間で一気に立ち上がる）から **3乗（`t * t * t`）** へ変え、
 *   動かしはじめはほとんど曇らず、しきい値へ近づいてから濃くなるようにした。
 *
 * v2.5.18: 依頼「ジャケットのぼかしのかかり方はもう少しゆっくりでいいと思う」。
 *   3乗カーブと遊び（[DEAD_ZONE]）をさらに控えめにした。
 *    - 遊び（曇り始めるまでの無反応域）: しきい値の **5% → 8%**
 *    - カーブ: **3乗（`t^3`）→ 4乗（`t^4`）**
 *   最大のぼかし 14dp・霞み 0.20・しきい値（56dp）で最大になる点・送り出しで曇ったまま飛ぶ
 *   仕様は変えていない。同じスライド量での曇りは v2.5.17 より小さく（例：しきい値の半分で
 *   0.11 → 0.04、8割で 0.49 → 0.38、9割で 0.72 → 0.63）、しきい値の手前でようやく濃くなる。
 *
 * Android 11 以前は `Modifier.blur` が効かないが、霞みの層だけは同じように出る。
 */
internal object PlayerGlass {

    /** いちばん曇ったときのぼかし（dp）。 */
    const val MAX_BLUR_DP = 14f

    /** いちばん曇ったときのオーバーレイの濃さ（v1.9.7 で色は黒・不透明度は同じ）。 */
    const val MAX_VEIL_ALPHA = 0.20f

    /**
     * 触りはじめの遊び（しきい値に対する割合）。指がわずかに触れただけで
     * 曇り始めないよう、このぶんは 0 のままにする。
     *
     * v2.5.18: 0.05 → 0.08 へ広げ、動かしはじめの曇り出しをさらに遅らせた。
     */
    const val DEAD_ZONE = 0.08f

    /**
     * v2.5.18: 遊びを除いた進み具合 [t]（0..1）に掛ける累乗の指数。
     * 3乗（v1.9.7）→ 4乗にして、同じスライド量では曇りが立ち上がりにくいようにした。
     */
    const val CURVE_POWER = 4

    /**
     * スライド量（px）から 0..1 の曇り具合を作る。
     *
     * 向き（左右）は問わず、しきい値ぶん動かしたところで 1（最大）になり、
     * 送り出しでさらに動いても 1 のまま（＝曇ったまま飛んでいく）。
     *
     * v1.9.7: カーブを3乗にした（`smoothstep` は中間で 0.5 まで立ち上がっていたが、
     * 3乗は半分動かしても 0.125 しか曇らない）。
     * v2.5.18: 4乗（[CURVE_POWER]）＋遊び 8% に。半分動かしても 0.04 ほどで、
     * しきい値に近づいてから一気に濃くなる。
     */
    fun progress(dragPx: Float, thresholdPx: Float): Float {
        if (!dragPx.isFinite() || !thresholdPx.isFinite() || thresholdPx <= 0f) return 0f
        val ratio = (abs(dragPx) / thresholdPx).coerceIn(0f, 1f)
        val span = 1f - DEAD_ZONE
        if (span <= 0f) return 1f
        val t = ((ratio - DEAD_ZONE) / span).coerceIn(0f, 1f)
        var p = 1f
        repeat(CURVE_POWER) { p *= t }
        return p
    }

    /** 曇り具合 [progress]（0..1）に対するぼかしの半径（dp）。 */
    fun blurDp(progress: Float): Float {
        val p = sanitize(progress)
        return MAX_BLUR_DP * p
    }

    /** 曇り具合 [progress]（0..1）に対する黒いオーバーレイの濃さ。 */
    fun veilAlpha(progress: Float): Float {
        val p = sanitize(progress)
        return MAX_VEIL_ALPHA * p
    }

    private fun sanitize(progress: Float): Float {
        if (progress.isNaN()) return 0f
        return progress.coerceIn(0f, 1f)
    }
}
