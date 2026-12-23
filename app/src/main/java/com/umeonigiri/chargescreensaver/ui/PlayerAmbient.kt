package com.umeonigiri.chargescreensaver.ui

import kotlin.math.abs

/**
 * プレーヤーモードでジャケットを左右にスライドしたときの、背景アンビエントの薄れ方（v1.9.1）。
 *
 * 依頼：「ジャケットをスライドして次の曲に行ったり戻ったりできるやつ、ジャケットを
 * スライドするにつれてアンビエントが薄くなっていったらいいね」。
 *
 * 指の移動量を「曲送りのしきい値（[PlayerModeStyle.ART_SWIPE_THRESHOLD_DP]）で1」に
 * 正規化した値を受け取り、0（触っていない）で 1.0、しきい値まで動かしたところで
 * [DRAG_MIN_FADE] になる倍率を返す。指を離して中央へ戻れば 1.0 に戻り、
 * しきい値を超えて送り出すあいだ（1 を超える）は薄いまま。
 *
 * Android の型を持たない計算だけを置き、ユニットテストで確かめられるようにしている。
 */
internal object PlayerAmbient {

    /** しきい値ぶん動かしたときの濃さ（1 = そのまま）。完全には消さず、面影を残す。 */
    const val DRAG_MIN_FADE = 0.18f

    /**
     * 触りはじめの遊び（しきい値に対する割合）。
     * 指がわずかに触れただけで薄くなり始めないよう、このぶんは濃さを変えない。
     */
    const val DRAG_DEAD_ZONE = 0.06f

    /**
     * スライド量 [ratio]（しきい値を1とする。負は逆方向）に対するアンビエントの倍率（0..1）。
     *
     * 薄れ方は smoothstep で、動かしはじめはゆっくり、しきい値へ近づくほど大きく薄くなる。
     * しきい値を超えた（＝送り出す）あとは [DRAG_MIN_FADE] のまま。
     */
    fun dragFade(ratio: Float): Float {
        // NaN は「触っていない」、無限大は「思いきり動かした」として扱う。
        val r = if (ratio.isNaN()) 0f else abs(ratio)
        val span = 1f - DRAG_DEAD_ZONE
        if (span <= 0f) return DRAG_MIN_FADE
        val t = ((r - DRAG_DEAD_ZONE) / span).coerceIn(0f, 1f)
        val eased = t * t * (3f - 2f * t)
        return 1f - (1f - DRAG_MIN_FADE) * eased
    }

    /**
     * 指の移動量（px）から [dragFade] に渡す比を作る。
     * [thresholdPx] が 0 以下なら触っていないものとして 0 を返す。
     */
    fun dragRatio(dragPx: Float, thresholdPx: Float): Float {
        if (!dragPx.isFinite() || !thresholdPx.isFinite() || thresholdPx <= 0f) return 0f
        return dragPx / thresholdPx
    }
}
