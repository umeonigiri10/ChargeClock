package com.umeonigiri.chargescreensaver.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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
 * 暗転（薄くして黒く落とす）は仕様。v2.5.17 では、送り出したあと暗転を解くタイミングを
 * 「新曲のアンビエント色が揃ってから」に変えた（[AmbientDragFade.holding] を参照）。
 *
 * v2.5.23: 依頼「背景が黒になるのもそれに合わせて」。暗転の進み方はぼかし
 * （[PlayerGlass.progressOfRatio] — 同じ遊び [DEAD_ZONE]・同じ累乗 [CURVE_POWER]）を
 * そのまま参照する。以前は独自の smoothstep（遊び 6%）で、ぼかしより先に背景が黒くなっていた。
 * 送り出し時のいちばん薄い濃さ [DRAG_MIN_FADE] は従来どおり。
 *
 * Android の型を持たない計算だけを置き、ユニットテストで確かめられるようにしている。
 */
internal object PlayerAmbient {

    /** しきい値ぶん動かしたときの濃さ（1 = そのまま）。完全には消さず、面影を残す。 */
    const val DRAG_MIN_FADE = 0.18f

    /**
     * 触りはじめの遊び（しきい値に対する割合）。
     * 指がわずかに触れただけで薄くなり始めないよう、このぶんは濃さを変えない。
     *
     * v2.5.23: ぼかし（[PlayerGlass.DEAD_ZONE]）と共通にした（旧 0.06 → 0.15）。
     */
    const val DRAG_DEAD_ZONE = PlayerGlass.DEAD_ZONE

    /**
     * v2.5.9 / v2.5.17: 曲を送り出し、新曲のアンビエント色が揃ったあと、
     * 暗転（薄さ）を元の濃さへ戻して新曲の色を立ち上げる時間（ms・0.75倍速にする前の値）。
     *
     * v2.5.9 は送り出し直後（新曲の色が来る前）にこの時間で戻していたため、
     * 戻った先がまだ前の曲の色（暗転が解除された瞬間に前曲のアンビエントが復活）だった。
     * v2.5.17 では暗転を保ったまま新曲の色が揃うのを待ち、揃ってからこの時間で立ち上げる。
     */
    const val RELEASE_FADE_MS = 300

    /**
     * v2.5.17: スワイプで送り出したあと、曲が変わるのを待つ上限（ms）。
     * これを過ぎても曲が変わらなければ、送り出しは不成立（キュー末尾など）とみなして暗転を解く。
     */
    const val HOLD_NO_CHANGE_TIMEOUT_MS = 1_500L

    /**
     * v2.5.17: 曲は変わったが、新曲のアンビエント色（ジャケット）が揃うのを待つ上限（ms）。
     * 取得待ちの猶予（2秒）より少し長くとる。過ぎたら暗転を解く。
     */
    const val HOLD_TIMEOUT_MS = 3_000L

    /** v2.5.17: 送り出し後に暗転を保つときの最小の比（しきい値の1倍＝いちばん薄い濃さ [DRAG_MIN_FADE]）。 */
    const val HOLD_MIN_RATIO = 1f

    /**
     * スライド量 [ratio]（しきい値を1とする。負は逆方向）に対するアンビエントの倍率（0..1）。
     *
     * v2.5.23: ぼかしと同じ進行カーブ（[PlayerGlass.progressOfRatio]）で進めるので、
     * 指を少し動かした程度・半分くらいまでは背景もほぼそのまま明るく、
     * しきい値の終盤でぼけと一緒にじわっと暗くなる。
     * しきい値を超えた（＝送り出す）あとは [DRAG_MIN_FADE] のまま。
     */
    fun dragFade(ratio: Float): Float {
        // NaN は「触っていない」、無限大は「思いきり動かした」として扱う。
        val r = if (ratio.isNaN()) 0f else abs(ratio)
        val p = PlayerGlass.progressOfRatio(r)
        return 1f - (1f - DRAG_MIN_FADE) * p
    }

    /**
     * 指の移動量（px）から [dragFade] に渡す比を作る。
     * [thresholdPx] が 0 以下なら触っていないものとして 0 を返す。
     */
    fun dragRatio(dragPx: Float, thresholdPx: Float): Float {
        if (!dragPx.isFinite() || !thresholdPx.isFinite() || thresholdPx <= 0f) return 0f
        return dragPx / thresholdPx
    }

    /**
     * v2.5.17: スワイプで送り出したあと、暗転を解いてよいか（新曲のアンビエント色に切り替わったか）。
     *
     * 曲送り前の色ソース [heldArt] から、新曲の色ソース [currentArt] へ「別のもの」に
     * 切り替わったときだけ true。同じものを指しているあいだ（取得待ちで前のジャケットを
     * 保っているあいだ）は false のままで、暗転を続ける。
     */
    fun colorSourceSwitched(heldArt: Any?, currentArt: Any?): Boolean = heldArt !== currentArt
}

/**
 * v2.5.9 / v2.5.17: ジャケットの左右スライドによる「アンビエントの薄さ」を、いま表示中の
 * ジャケット1枚だけが動かせるようにする共有の入れ物。
 *
 * 曲送りのスワイプ（`PlayerArtCard`）は、`AnimatedContent` の入れ替えで**古いジャケットと
 * 新しいジャケットが一時的に同時に存在**する。素の共有状態にすると、抜けていく古いジャケットの
 * 遅れた書き込みで新しい曲のアンビエントが再び暗くなるため、[takeOver] した持ち主だけが
 * [report] できる。
 *
 * v2.5.17: それでも実機では「暗転（黒） → 前の曲のアンビエント色が復活 → 新曲の色」と
 * 見えていた。原因は、曲送りを確定した時点で暗転を解いてしまい（さらに新しいジャケットが
 * [takeOver] した瞬間に [ratio] を 0 へ戻していた）、その時点の色ソースはまだ前の曲の
 * ジャケットのまま（[ColorSourceArtHold] が新曲のジャケット取得待ちのあいだ前の色を保つ）
 * だったこと。暗転が先に解けて、前の曲の色が明るく戻って見えていた。
 *
 * そこで送り出しを確定したら [holdAfterCommit] で暗転を保持し（[holding]）、
 * 持ち主が新しいジャケットへ移っても [ratio] を戻さないようにした。新曲のアンビエント色が
 * 揃ったことを `PlayerMode` が確かめてから [endHolding] → [writeRelease] で
 * 新曲の色のまま立ち上げる。
 *
 * 描画側（`AlbumAmbientBackground` の `fade` ラムダ）は [ratio] を描画のときに読むので、
 * ドラッグ中も再コンポーズは起きない。
 */
internal class AmbientDragFade {

    /** しきい値を1とするスライド量（0 = 触っていない、±1 = 送り出すしきい値）。描画のときに読む。 */
    val ratio = mutableFloatStateOf(0f)

    /**
     * v2.5.17: スワイプで曲送りを確定してから、新曲のアンビエント色が揃うまで暗転を保っているか。
     * true のあいだは新しいジャケットへの持ち主交代（[takeOver]）でも [ratio] を 0 に戻さない。
     */
    var holding by mutableStateOf(false)
        private set

    /**
     * v2.5.17: 持ち主がスライド量を書くたびに増える。
     * 暗転を解くアニメーション（[writeRelease]）が、始まったあとの新しいドラッグに負けないために使う。
     */
    var reportEpoch by mutableIntStateOf(0)
        private set

    private var owner: Any? = null

    /**
     * このジャケットがスライドの持ち主になる（新しい曲のジャケットが入った直後など）。
     *
     * v2.5.17: 暗転を保持しているあいだ（＝スワイプで曲送りして新曲の色待ち）は、
     * [ratio] を 0 に戻さない。ここで戻すと、まだ前の曲の色ソースのまま明るさだけが
     * 元に戻り、前の曲のアンビエントが復活して見える。
     */
    fun takeOver(newOwner: Any) {
        if (owner !== newOwner) {
            owner = newOwner
            if (!holding) ratio.floatValue = 0f
        }
    }

    /**
     * 持ち主だけがスライド量を書ける。持ち主でない（曲が替わって抜けていく側の）書き込みは無視する。
     * 持ち主が新しくスライド量を書いた＝新しいドラッグが始まったので、前の送り出しの暗転保持は終える。
     */
    fun report(ownerToken: Any, ratioValue: Float) {
        if (owner === ownerToken) {
            ratio.floatValue = ratioValue
            reportEpoch++
            holding = false
        }
    }

    /** この持ち主がまだ薄さを動かせるか。 */
    fun isOwner(ownerToken: Any): Boolean = owner === ownerToken

    /**
     * v2.5.17: スワイプで曲送りを確定した（送り出し完了〜曲送り送信の直前）。
     * いまの薄さ（少なくとも [PlayerAmbient.HOLD_MIN_RATIO]）のまま暗転を保持し、
     * 新曲のアンビエント色が揃うまで明るさを戻さない。
     */
    fun holdAfterCommit(ownerToken: Any, ratioValue: Float) {
        if (owner === ownerToken) {
            ratio.floatValue = maxOf(abs(ratioValue), PlayerAmbient.HOLD_MIN_RATIO)
            holding = true
        }
    }

    /**
     * 暗転の保持を終える（新曲の色が揃った／曲が変わらなかったとき）。
     * [ownerToken] を渡したときは、その持ち主のときだけ終える。
     */
    fun endHolding(ownerToken: Any? = null) {
        if (ownerToken == null || owner === ownerToken) holding = false
    }

    /**
     * 暗転を解くアニメーションからの書き込み。まだ保持中なら無視し、開始時（[epochAtStart]）から
     * 持ち主が新しい値を書いていたら（＝新しいドラッグが始まったら）何もしない。
     */
    fun writeRelease(epochAtStart: Int, ratioValue: Float) {
        if (!holding && reportEpoch == epochAtStart) ratio.floatValue = ratioValue
    }

    /**
     * カードが画面から消えるとき、自分が持ち主なら薄さを 0 に戻して手放す。
     * 新しい曲のカードへ持ち主が移っているときは何もしない。
     */
    fun releaseOwnership(ownerToken: Any) {
        if (owner === ownerToken) {
            owner = null
            holding = false
            ratio.floatValue = 0f
        }
    }
}
