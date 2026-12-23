package com.umeonigiri.chargescreensaver.ui

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.spring
import androidx.compose.ui.unit.dp

/**
 * 端からスワイプして戻るときの、画面の追従（v1.6.7）。
 *
 * 依頼：「あと戻るアニメーションを追加して」。
 *
 * Android 14 以降の予測型戻る（[androidx.activity.compose.PredictiveBackHandler]）は、
 * 指の進み具合（0f〜1f）を [androidx.activity.BackEventCompat.progress] で教えてくれる。
 * その値をそのまま縮小・角丸・横ずれへ変換し、指に付いてくるように見せる。
 *
 * 変換はここにまとめ、画面側は値を当てるだけにする（端・中央の値をユニットテストで確かめる）。
 * どれも「控えめ」な量にして、歌詞や時計の読みやすさを損なわないようにしている。
 */
object BackGestureMotion {

    /** 戻りきったときに縮む量（1f → 0.92f）。 */
    const val MAX_SCALE_REDUCTION = 0.08f

    /** 戻りきったときに右へずれる量。 */
    const val MAX_SHIFT_DP = 24f

    /** 戻りきったときの角丸。 */
    const val MAX_CORNER_RADIUS_DP = 20f

    /** 戻りきったときに薄くなる量（1f → 0.88f）。 */
    const val MAX_ALPHA_REDUCTION = 0.12f

    /** キャンセル時に元の位置へ戻るバネ。アプリ共通の0.75倍速にする。 */
    fun settleSpec(): FiniteAnimationSpec<Float> = spring<Float>(
        dampingRatio = 0.72f,
        stiffness = 380f
    ).slowerMotion()

    /** 指の進み具合（0f〜1f に丸める）。 */
    fun progress(value: Float): Float = value.coerceIn(0f, 1f)

    /** 画面の拡大率。 */
    fun scale(value: Float): Float = 1f - MAX_SCALE_REDUCTION * progress(value)

    /** 横へのずれ（dp）。 */
    fun shiftDp(value: Float): Float = MAX_SHIFT_DP * progress(value)

    /** 角丸（dp）。 */
    fun cornerRadiusDp(value: Float): Float = MAX_CORNER_RADIUS_DP * progress(value)

    /** 不透明度。 */
    fun alpha(value: Float): Float = 1f - MAX_ALPHA_REDUCTION * progress(value)

}
