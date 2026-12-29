package com.umeonigiri.chargescreensaver.ui

import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 曲送り・曲戻しの向き（v1.8.4）。
 *
 * ジャケットを左右にスワイプしたときも、操作バーの前へ／次へを押したときも、
 * この向きを持たせて「どちらから入ってどちらへ抜けるか」を揃える。
 *
 * 依頼：「音楽プレーヤーモードのアルバム左右スワイプのアニメーションを滑らかに」。
 */
internal enum class TrackDirection(
    /** 画面の横方向の符号（NEXT は左へ抜けるので -1）。 */
    val sign: Int
) {
    /** 次の曲（左スワイプ）。ジャケットは左へ抜け、次のジャケットが右から入る。 */
    NEXT(-1),

    /** 前の曲（右スワイプ）。ジャケットは右へ抜け、前のジャケットが左から入る。 */
    PREVIOUS(1);

    /** 逆向き。 */
    fun opposite(): TrackDirection = if (this == NEXT) PREVIOUS else NEXT
}

/** 指を離したときの判断（v1.8.4）。 */
internal sealed interface SwipeRelease {
    /** しきい値に届かなかった：中央へ滑らかに戻す。 */
    data object Return : SwipeRelease

    /** しきい値を超えた：その向きへ送り出す。 */
    data class Commit(val direction: TrackDirection) : SwipeRelease
}

/**
 * ジャケットの左右スワイプ（v1.8.4）の計算。
 *
 * v1.8.3 までは `mutableFloatStateOf` に生のドラッグ量を持ち、`onDragEnd` で
 * アニメーションなしに `0f` へ戻していたため、手を離した瞬間にガクッと戻り、
 * ジャケット自体も指の 16% しか動かず、曲の切り替えもパッと差し替わるだけだった。
 *
 * ここでは「指にどれだけ付いてくるか・どれだけ傾くか・どれだけ縮むか・
 * どちらへ送り出すか」を、Android の型を持たない純粋な計算としてまとめる。
 * 実際の動きは [PlayerMode] 側が [androidx.compose.animation.core.Animatable] /
 * `animate()` で、アプリ共通の 0.75 倍速のバネに合わせて再生する。
 */
internal object PlayerSwipe {

    /**
     * 指の横移動に対するジャケットの表示上の横移動の倍率。
     * v2.5.17: 1.0（指にそのまま付いてくる）→ 0.72 へ控えめにした（依頼「ジャケットの移動範囲は
     * もう少し狭くしてもいいかも」）。曲送りのしきい値（[PlayerModeStyle.ART_SWIPE_THRESHOLD_DP]）は
     * 指の移動量（px）で判定するので、スワイプの反応のしやすさは変わらない。
     */
    const val FOLLOW = 0.72f

    /**
     * v2.5.17: ドラッグ中に指が動かせる上限（ジャケットの一辺に対する割合）。
     * 表示上の移動はこれに [FOLLOW] を掛けた幅（0.8 × 0.72 = 0.576 辺）まで。
     * 以前は指の移動量 1 辺ぶんまで（表示も 1 辺ぶん）動かせていた。
     */
    const val MAX_DRAG_FRACTION = 0.8f

    /** ドラッグ中に縮む量（しきい値ぶん動かしたときの倍率の減り）。 */
    const val DRAG_SCALE_DIP = 0.045f

    /** 傾きの上限（度）。 */
    const val MAX_ROTATION_DEG = 8f

    /** ジャケットの幅1つぶん動かしたときの傾き（度）。 */
    const val ROTATION_PER_WIDTH = 7f

    /** 送り出す距離（ジャケットの一辺に対する割合）。画面の外まで抜ける。 */
    const val FLY_OUT_FRACTION = 1.12f

    /** 送り出しにかける時間（ms・0.75倍速にする前の値）。 */
    const val FLY_OUT_MS = 190

    /** しきい値未満で離したときに中央へ戻るバネ。 */
    const val RETURN_DAMPING = 0.62f
    const val RETURN_STIFFNESS = 320f

    /** 曲が入ってくるときの横位置（幅に対する割合）。奥から少しだけ入ってくる。 */
    const val ENTER_FRACTION = 0.55f

    /** 曲が抜けていくときの横位置（幅に対する割合）。 */
    const val EXIT_FRACTION = 0.35f

    /** 入ってくるとき・抜けていくときの縮み（1 = そのまま）。 */
    const val TRACK_SCALE = 0.92f

    /** 曲情報（曲名・歌手名）の横の動き（幅に対する割合）。ジャケットより控えめ。 */
    const val INFO_ENTER_FRACTION = 0.22f
    const val INFO_EXIT_FRACTION = 0.16f

    /**
     * v2.5.17: ドラッグ中の指の移動量（px）を、ジャケットの表示上の横移動（px）へ。
     * 指に完全追従せず [FOLLOW] 倍だけ控えめに動く。
     */
    fun dragTranslationPx(fingerPx: Float): Float {
        if (!fingerPx.isFinite()) return 0f
        return fingerPx * FOLLOW
    }

    /**
     * v2.5.17: ドラッグ中の指の移動量（px）を、ジャケットの一辺 [sizePx] に対する
     * [MAX_DRAG_FRACTION] の範囲へ収める。
     */
    fun clampDragPx(fingerPx: Float, sizePx: Float): Float {
        if (!fingerPx.isFinite()) return 0f
        val size = if (sizePx.isFinite() && sizePx > 0f) sizePx else 0f
        val limit = size * MAX_DRAG_FRACTION
        return fingerPx.coerceIn(-limit, limit)
    }

    /** ドラッグ中のジャケットの倍率（しきい値に近づくほど少し縮む）。 */
    fun dragScale(dragPx: Float, thresholdPx: Float): Float {
        val threshold = thresholdPx.coerceAtLeast(1f)
        val t = (abs(dragPx) / threshold).coerceIn(0f, 1f)
        return 1f - DRAG_SCALE_DIP * t
    }

    /** ドラッグ中の傾き（度）。指の移動に比例し、[MAX_ROTATION_DEG] で頭打ち。 */
    fun dragRotationDeg(dragPx: Float, widthPx: Float): Float {
        val width = widthPx.coerceAtLeast(1f)
        val deg = dragPx / width * ROTATION_PER_WIDTH
        return deg.coerceIn(-MAX_ROTATION_DEG, MAX_ROTATION_DEG)
    }

    /**
     * 指を離したときの判断。左へ [thresholdDp] 以上で次の曲、右へ [thresholdDp] 以上で前の曲。
     * それ未満は中央へ戻す（v1.8.3 までは即 `0f` へ戻していた）。
     */
    fun release(dragPx: Float, thresholdPx: Float): SwipeRelease {
        val threshold = thresholdPx.coerceAtLeast(1f)
        return when {
            dragPx <= -threshold -> SwipeRelease.Commit(TrackDirection.NEXT)
            dragPx >= threshold -> SwipeRelease.Commit(TrackDirection.PREVIOUS)
            else -> SwipeRelease.Return
        }
    }

    /** 送り出すときの横位置（px・符号つき）。 */
    fun flyOutPx(sizePx: Float, direction: TrackDirection): Float {
        val size = if (sizePx.isFinite() && sizePx > 0f) sizePx else 0f
        return direction.sign * size * FLY_OUT_FRACTION
    }

    /** 入ってくるジャケットの横位置（px・符号つき）。 */
    fun enterOffsetPx(direction: TrackDirection, widthPx: Float): Int {
        val width = if (widthPx.isFinite() && widthPx > 0f) widthPx else 0f
        // 次へ（左へ抜ける）なら右から入る＝符号は逆向き。
        return (-direction.sign * width * ENTER_FRACTION).roundToInt()
    }

    /** 抜けていくジャケットの横位置（px・符号つき）。 */
    fun exitOffsetPx(direction: TrackDirection, widthPx: Float): Int {
        val width = if (widthPx.isFinite() && widthPx > 0f) widthPx else 0f
        return (direction.sign * width * EXIT_FRACTION).roundToInt()
    }

    /** 曲情報（曲名・歌手名）が入ってくるときの横位置（px・符号つき）。 */
    fun infoEnterOffsetPx(direction: TrackDirection, widthPx: Float): Int {
        val width = if (widthPx.isFinite() && widthPx > 0f) widthPx else 0f
        return (-direction.sign * width * INFO_ENTER_FRACTION).roundToInt()
    }

    /** 曲情報が抜けていくときの横位置（px・符号つき）。 */
    fun infoExitOffsetPx(direction: TrackDirection, widthPx: Float): Int {
        val width = if (widthPx.isFinite() && widthPx > 0f) widthPx else 0f
        return (direction.sign * width * INFO_EXIT_FRACTION).roundToInt()
    }
}
