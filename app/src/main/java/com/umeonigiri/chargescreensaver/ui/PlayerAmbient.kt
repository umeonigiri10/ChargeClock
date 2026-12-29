package com.umeonigiri.chargescreensaver.ui

import androidx.compose.runtime.mutableFloatStateOf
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
 * しきい値を超えて送り出したあいだ（1 を超える）は薄いまま。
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
     * v2.5.9: 曲を送り出したあと、薄くなったアンビエントを元の濃さへ戻す時間（ms・0.75倍速にする前の値）。
     *
     * 以前は次の曲のジャケットが入るまで薄いまま（0.18 倍）で、さらに抜けていく側の
     * ジャケットが中央へ戻るアニメのあいだ再度薄くしてしまい「暗くなって前のアンビエントが
     * 残る」ように見えていた。送り出しが終わったらこの時間で滑らかに戻す。
     */
    const val RELEASE_FADE_MS = 240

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

/**
 * v2.5.9: ジャケットの左右スライドによる「アンビエントの薄さ」を、いま表示中のジャケット1枚だけが
 * 動かせるようにする共有の入れ物。
 *
 * 曲送りのスワイプ（`PlayerArtCard`）は、`AnimatedContent` の入れ替えで**古いジャケットと
 * 新しいジャケットが一時的に同時に存在**する。以前は薄さを素の `MutableFloatState` で共有し、
 * 抜けていく古いジャケットのコルーチン（送り出し→`delay(400)`→中央へ戻すアニメ）が
 * 遅れて書き戻していたため、新しい曲が始まってから**もう一度暗くなり**（薄さ 0.18 倍）、
 * そのあと前の曲の色のまま明るさが戻るように見えていた。
 *
 * そこで「いまのジャケット」を [takeOver] で持ち主にし、持ち主だけが [report] できるようにする。
 * 古いジャケットの遅れた書き込みは無視され、カードが消えるときも自分が持ち主のときだけ
 * [releaseOwnership] で 0 に戻す（新しいジャケットの値を消さない）。
 *
 * 描画側（`AlbumAmbientBackground` の `fade` ラムダ）は [ratio] を描画のときに読むので、
 * ドラッグ中も再コンポーズは起きない。
 */
internal class AmbientDragFade {

    /** しきい値を1とするスライド量（0 = 触っていない、±1 = 送り出すしきい値）。描画のときに読む。 */
    val ratio = mutableFloatStateOf(0f)

    private var owner: Any? = null

    /** このジャケットがスライドの持ち主になる（新しい曲のジャケットが入った直後など）。 */
    fun takeOver(newOwner: Any) {
        if (owner !== newOwner) {
            owner = newOwner
            ratio.floatValue = 0f
        }
    }

    /** 持ち主だけがスライド量を書ける。持ち主でない（曲が替わって抜けていく側の）書き込みは無視する。 */
    fun report(ownerToken: Any, ratioValue: Float) {
        if (owner === ownerToken) ratio.floatValue = ratioValue
    }

    /** この持ち主がまだ薄さを動かせるか。 */
    fun isOwner(ownerToken: Any): Boolean = owner === ownerToken

    /**
     * カードが画面から消えるとき、自分が持ち主なら薄さを 0 に戻して手放す。
     * 新しい曲のカードへ持ち主が移っているときは何もしない。
     */
    fun releaseOwnership(ownerToken: Any) {
        if (owner === ownerToken) {
            owner = null
            ratio.floatValue = 0f
        }
    }
}
