package com.umeonigiri.chargescreensaver.ui

import kotlin.math.abs
import kotlin.math.pow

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
 *   3乗カーブと遊び（[DEAD_ZONE]）をさらに控えめにした（遊び 5% → 8%、4乗）。
 *
 * v2.5.23: 依頼「ついでにもう少しぼける速さを落としてほしい すぐにぼけてるから」。
 *   遊び（[DEAD_ZONE]）を **8% → 15%**、カーブを **4乗 → 5乗（[CURVE_POWER] = 5）** にして、
 *   指を半分動かした程度まではほぼクリアなまま、しきい値の終盤でじわっと濃くなるようにした。
 *   最大のぼかし 14dp・霞み 0.20・しきい値（56dp）で最大になる点・送り出しで曇ったまま飛ぶ
 *   仕様は変えていない。
 *   同じスライド量での曇り（しきい値に対する割合 → 進み具合）：
 *     v2.5.18（遊び8%・4乗）: 25% = 0.0012 / 50% = 0.043 / 75% = 0.281 / 90% = 0.631
 *     v2.5.23（遊び15%・5乗）: 25% = 0.00002 / 50% = 0.012 / 75% = 0.175 / 90% = 0.535
 *
 * 背景の暗転（[PlayerAmbient.dragFade]）も同じ進行カーブ（[progressOfRatio]・[ratioForProgress]）を
 * 参照するので、ぼけと暗転が同じタイミングで進む。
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
     * v2.5.18: 0.05 → 0.08。
     * v2.5.23: 0.08 → 0.15 へ広げ、動かしはじめの曇り出しをさらに遅らせた。
     */
    const val DEAD_ZONE = 0.15f

    /**
     * 遊びを除いた進み具合 [t]（0..1）に掛ける累乗の指数。
     * v1.9.7 の 3乗 → v2.5.18 の 4乗 → v2.5.23 の 5乗にして、
     * 同じスライド量では曇りが立ち上がりにくいようにした。
     */
    const val CURVE_POWER = 5

    /**
     * しきい値に対する比 [ratio]（1 = しきい値ぶん動かした・符号は問わない）から
     * 0..1 の進み具合を作る。ぼかし・霞み・背景の暗転で共通に使う進行カーブ。
     *
     * NaN は「触っていない」、無限大は「思いきり動かした」として扱う。
     */
    fun progressOfRatio(ratio: Float): Float {
        val r = if (ratio.isNaN()) 0f else abs(ratio)
        if (r == Float.POSITIVE_INFINITY) return 1f
        val span = 1f - DEAD_ZONE
        if (span <= 0f) return 1f
        val t = ((r - DEAD_ZONE) / span).coerceIn(0f, 1f)
        var p = 1f
        repeat(CURVE_POWER) { p *= t }
        return p
    }

    /**
     * [progressOfRatio] の逆。進み具合 [progress]（0..1）を返すスライド比 [ratio]（0..1）を作る。
     *
     * v2.5.23: スワイプ曲送り後の暗転解除（保持 → 立ち上げ）で、暗転の濃さを
     * この比へ書き戻すことで、解放アニメの時間に対して明るさがなめらかに（直線的に）戻る。
     * 0 → 0（触っていない）、1 → 1（しきい値）で、そのあいだは単調に増える。
     */
    fun ratioForProgress(progress: Float): Float {
        val p = sanitize(progress)
        if (p <= 0f) return 0f
        if (p >= 1f) return 1f
        val inv = p.toDouble().pow(1.0 / CURVE_POWER).toFloat()
        return DEAD_ZONE + (1f - DEAD_ZONE) * inv
    }

    /**
     * スライド量（px）から 0..1 の曇り具合を作る。
     *
     * 向き（左右）は問わず、しきい値ぶん動かしたところで 1（最大）になり、
     * 送り出しでさらに動いても 1 のまま（＝曇ったまま飛んでいく）。
     */
    fun progress(dragPx: Float, thresholdPx: Float): Float {
        if (!dragPx.isFinite() || !thresholdPx.isFinite() || thresholdPx <= 0f) return 0f
        return progressOfRatio(dragPx / thresholdPx)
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
