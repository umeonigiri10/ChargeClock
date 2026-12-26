package com.umeonigiri.chargescreensaver.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.material3.MotionScheme
import androidx.compose.ui.graphics.Color
import kotlin.math.roundToInt

/**
 * アプリ全体のアニメーション再生速度（1.0 = 既定）。
 * 0.75 で所要時間が 4/3 倍（約1.33倍）になり、ゆっくり動く。
 * 今後「もう少しゆっくり／少し速く」となったらこの値を変えるだけで全体に効く。
 */
const val MOTION_SPEED_SCALE = 0.75f

/**
 * v2.3.15: ジャケット拡大⇄歌詞拡大のモード切替で、共有部品（ジャケット・曲名/歌手名・
 * 操作バー）を移動させる曲線。
 *
 * 依頼：「ジャケット拡大と歌詞拡大モードを切り替えるときのアニメーション、
 * なんか最初と最後がカクカクしてる」。
 *
 * これまでの `FastOutSlowInEasing` は中間の速度が平均の約2.2倍あり、30fps の画面録画では
 * 途中の1フレームで大きく跳ねて見えた（実測で全移動量の約半分が1フレームに集中）。
 * この曲線は x(u) = u の smoothstep（出入りともゆっくり、中間は平均の1.5倍まで）で、
 * 最初の一フレームから動き出し、最後のフレームで静かに着地する。
 */
val TabMoveEasing: Easing = CubicBezierEasing(1f / 3f, 0f, 2f / 3f, 1f)

/** 再生速度 0.75 倍にするときの所要時間倍率（1 / 0.75 = 4/3）。 */
private const val MOTION_TIME_FACTOR = 1f / MOTION_SPEED_SCALE

/** ミリ秒指定の所要時間を、速度0.75倍の所要時間へ変換する。 */
fun Int.motionMillis(): Int = (this * MOTION_TIME_FACTOR).roundToInt()

/**
 * 曲が変わったときの「ジャケット由来の色」の切り替え時間のベース（v2.3.2）。
 *
 * 依頼：「カードとかの色、曲が変わると色も変わるけどその変わりが急すぎるから
 * アニメーションで滑らかに色変化するようにして」。
 *
 * ベース 600ms → 0.75倍速で 800ms。テーマ配色（[rememberAnimatedColorScheme]）・
 * ジャケット色（[rememberAnimatedAlbumTint]）・カード背景・プレーヤー配色・
 * アンビエント背景で**同じ長さ・同じ曲線**を使い、画面のあちこちがバラバラに
 * 変わらず、ひとつながりに溶け合うようにする。
 */
const val DYNAMIC_COLOR_FADE_BASE_MS = 600

/** ジャケット由来の色を切り替えるアニメーション仕様（0.75倍速・FastOutSlowInEasing）。 */
fun dynamicColorFadeSpec(): TweenSpec<Color> = tween(
    durationMillis = DYNAMIC_COLOR_FADE_BASE_MS.motionMillis(),
    easing = FastOutSlowInEasing
)

/**
 * バネの剛性を速度0.75倍へ変換する。
 * バネの固有角周波数は √stiffness に比例するので、速度を s 倍にするには stiffness を s² 倍にする。
 * 減衰比（dampingRatio）は変えないため、跳ね方の印象は保ったまま遅くなる。
 */
fun Float.motionStiffness(): Float = this * MOTION_SPEED_SCALE * MOTION_SPEED_SCALE

/** 1つのアニメーション仕様を速度0.75倍へ変換する（spring は剛性、tween は所要時間を調整）。 */
@Suppress("UNCHECKED_CAST")
fun <T> FiniteAnimationSpec<T>.slowerMotion(scale: Float = MOTION_SPEED_SCALE): FiniteAnimationSpec<T> =
    when (this) {
        is SpringSpec<T> -> spring(
            dampingRatio = dampingRatio,
            stiffness = stiffness * scale * scale,
            visibilityThreshold = visibilityThreshold,
        )

        is TweenSpec<T> -> tween(
            durationMillis = (durationMillis / scale).roundToInt(),
            delayMillis = delay,
            easing = easing,
        )

        else -> this
    }

/** MotionScheme の6つのスペックをまとめて速度0.75倍にするラッパー。 */
class ScaledMotionScheme(
    private val base: MotionScheme,
    private val scale: Float = MOTION_SPEED_SCALE,
) : MotionScheme {
    override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> =
        base.defaultSpatialSpec<T>().slowerMotion(scale)

    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> =
        base.fastSpatialSpec<T>().slowerMotion(scale)

    override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> =
        base.slowSpatialSpec<T>().slowerMotion(scale)

    override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> =
        base.defaultEffectsSpec<T>().slowerMotion(scale)

    override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> =
        base.fastEffectsSpec<T>().slowerMotion(scale)

    override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> =
        base.slowEffectsSpec<T>().slowerMotion(scale)
}

/** Material 3 の MotionScheme を速度0.75倍で使う。 */
fun MotionScheme.slowerMotion(scale: Float = MOTION_SPEED_SCALE): MotionScheme =
    ScaledMotionScheme(this, scale)
