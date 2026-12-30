package com.umeonigiri.chargescreensaver.ui

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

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

    /**
     * v2.5.23: 画面端までの距離を測れなかったときの保険。ジャケットの中心から退場側の
     * 画面端まで「一辺のこの割合ぶん」離れているものとして送り出し距離を計算する。
     * （v2.5.17 まではこの値がそのまま送り出しの drag 距離だったが、FOLLOW 0.72 が掛かって
     * 表示上は 0.81 辺しか動かず、画面の端に前のジャケットが残っていた）
     */
    const val FLY_OUT_FRACTION = 1.12f

    /**
     * v2.5.23: 送り出しで画面端の外まで余裕を持たせる距離（ジャケットの一辺に対する割合）。
     */
    const val FLY_OUT_MARGIN_FRACTION = 0.05f

    /** 送り出しの基準の速さ（ms / ジャケット一辺ぶんの表示上の移動・0.75倍速にする前の値）。 */
    const val FLY_OUT_MS_PER_SIDE = 235f

    /** 送り出しにかける時間の下限・上限（ms・0.75倍速にする前の値）。 */
    const val FLY_OUT_MIN_MS = 140
    const val FLY_OUT_MAX_MS = 420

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

    /**
     * v2.5.23: 傾いた（[MAX_ROTATION_DEG]）ジャケットの、横方向のはみ出しを含めた半幅（px）。
     */
    fun rotatedHalfExtentPx(sizePx: Float): Float {
        val half = (if (sizePx.isFinite() && sizePx > 0f) sizePx else 0f) / 2f
        val rad = Math.toRadians(MAX_ROTATION_DEG.toDouble())
        return (half * (cos(rad) + sin(rad))).toFloat()
    }

    /**
     * v2.5.23: 送り出しでジャケット全体が画面の外へ抜けきるのに必要な「表示上の移動量」（px）。
     *
     * ジャケットの中心から退場側の画面端までの距離 [centerToEdgePx] に、傾きで外へはみ出す
     * 四隅のぶん [rotatedHalfExtentPx] と余白 [FLY_OUT_MARGIN_FRACTION] を足す。
     */
    fun flyOutTranslationPx(sizePx: Float, centerToEdgePx: Float): Float {
        val size = if (sizePx.isFinite() && sizePx > 0f) sizePx else 0f
        val edge = if (centerToEdgePx.isFinite()) centerToEdgePx.coerceAtLeast(0f) else 0f
        return edge + rotatedHalfExtentPx(size) + size * FLY_OUT_MARGIN_FRACTION
    }

    /**
     * v2.5.23: 送り出しの drag 目標値（px・符号つき）。
     *
     * v2.5.17 で追従倍率を [FOLLOW] 0.72 に下げたとき、送り出しの目標値（旧 1.12辺）を
     * そのままにしたため表示上は 0.81 辺しか動かず、曲が切り替わる瞬間に前のジャケットの
     * 右側 4 割ほどが画面の端に残っていた（そのあと AnimatedContent の exit でぼけた残像が
     * 一瞬残る原因）。ここでは表示上の移動量から [FOLLOW] を割り戻して目標値を出す。
     *
     * [centerToEdgePx]（ジャケットの中心から退場側の画面端までの距離）が分からないときは、
     * 一辺の [FLY_OUT_FRACTION] ぶん離れているものとして計算する。
     */
    fun flyOutPx(sizePx: Float, direction: TrackDirection, centerToEdgePx: Float = Float.NaN): Float {
        val size = if (sizePx.isFinite() && sizePx > 0f) sizePx else 0f
        val edge = if (centerToEdgePx.isFinite() && centerToEdgePx >= 0f) {
            centerToEdgePx
        } else {
            size * FLY_OUT_FRACTION
        }
        val translation = flyOutTranslationPx(size, edge)
        return direction.sign * (translation / FOLLOW)
    }

    /**
     * v2.5.23: 送り出しにかける時間（ms・0.75倍速にする前の値）。
     * 動く距離に比例させて、遠くへ抜けるときも急に弾けないようにする（下限・上限あり）。
     */
    fun flyOutDurationMs(flyOutDragPx: Float, sizePx: Float): Int {
        val size = if (sizePx.isFinite() && sizePx > 0f) sizePx else 0f
        if (size <= 0f || !flyOutDragPx.isFinite()) return FLY_OUT_MIN_MS
        val travel = abs(dragTranslationPx(flyOutDragPx))
        val ms = travel / size * FLY_OUT_MS_PER_SIDE
        if (ms.isNaN()) return FLY_OUT_MIN_MS
        return ms.roundToInt().coerceIn(FLY_OUT_MIN_MS, FLY_OUT_MAX_MS)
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
