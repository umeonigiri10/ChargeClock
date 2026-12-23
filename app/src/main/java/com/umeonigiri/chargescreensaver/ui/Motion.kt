package com.umeonigiri.chargescreensaver.ui

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.material3.MotionScheme
import kotlin.math.roundToInt

/**
 * アプリ全体のアニメーション再生速度（1.0 = 既定）。
 * 0.75 で所要時間が 4/3 倍（約1.33倍）になり、ゆっくり動く。
 * 今後「もう少しゆっくり／少し速く」となったらこの値を変えるだけで全体に効く。
 */
const val MOTION_SPEED_SCALE = 0.75f

/** 再生速度 0.75 倍にするときの所要時間倍率（1 / 0.75 = 4/3）。 */
private const val MOTION_TIME_FACTOR = 1f / MOTION_SPEED_SCALE

/** ミリ秒指定の所要時間を、速度0.75倍の所要時間へ変換する。 */
fun Int.motionMillis(): Int = (this * MOTION_TIME_FACTOR).roundToInt()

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
