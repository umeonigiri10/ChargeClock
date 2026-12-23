package com.umeonigiri.chargescreensaver.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * 設定画面の操作に「触った感触」を返すハプティクス。
 *
 * v1.0.8: 強さを連続的（シームレス）に変えられるようにした。
 * - VibrationEffect.createPredefined() は端末固定の強さしか出せないため、
 *   強さを反映できる VibrationEffect.createOneShot(durationMs, amplitude) を使う。
 * - 振幅制御を持つ端末（AQUOS R10 など近年のAndroid機）では amplitude(1..255) を
 *   hapticStrength から作ることで、スライダーの位置どおりに強さが変わる。
 * - 振幅制御を持たない端末では振幅が無視されるので、durationMs を
 *   hapticStrength に連動させて（click 6〜30ms / tick 4〜16ms）強弱を感じさせる。
 * - hapticEnabled が false、または強さが 0 のときは一切振動しない。
 */
class SettingHaptics internal constructor(
    private val view: View,
    private val vibrator: Vibrator?
) {
    /** 振動のON/OFF。設定画面の再コンポーズで更新される。 */
    @Volatile
    var enabled: Boolean = true

    /** 振動の強さ 0.0〜1.0。設定画面の再コンポーズで更新される。 */
    @Volatile
    var strength: Float = 0.7f

    private var lastSliderStep = Int.MIN_VALUE

    /** 振幅制御のある端末かどうか（テスト表示やデバッグ用）。 */
    val hasAmplitudeControl: Boolean
        get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            (vibrator?.hasAmplitudeControl() ?: false)

    /** 振動してよい状態か（ONかつ強さが0より上）。 */
    private val isActive: Boolean
        get() = enabled && strength > MIN_STRENGTH

    /** スイッチ・ピル・ボタンなど、押した瞬間の「カチッ」。 */
    fun click() {
        if (!isActive) return
        if (!pulse(CLICK_MIN_MS, CLICK_MAX_MS)) fallback(HapticFeedbackConstants.VIRTUAL_KEY)
    }

    /** スライダーの刻み・細かい選択肢向けの「コツッ」。 */
    fun tick() {
        if (!isActive) return
        if (!pulse(TICK_MIN_MS, TICK_MAX_MS)) fallback(HapticFeedbackConstants.CLOCK_TICK)
    }

    /**
     * スライダーのドラッグ中に、一定の刻みをまたいだときだけ tick を返す。
     * steps=20 なら 5% 刻み。連続で振動しすぎないよう、同じ刻みの間は何もしない。
     */
    fun sliderTick(value: Float, steps: Int = 10) {
        val step = (value.coerceIn(0f, 1f) * steps).roundToInt()
        if (step != lastSliderStep) {
            lastSliderStep = step
            tick()
        }
    }

    /** スライダーから指を離したときの「カチッ」。次のドラッグのために刻みをリセットする。 */
    fun sliderReleased() {
        lastSliderStep = Int.MIN_VALUE
        click()
    }

    /**
     * 振動テスト用。現在の強さで2拍鳴らす。
     * スライダーの強さの違いを実機で確かめられるよう、通常のタップより少し長めに返す。
     */
    fun test() {
        if (!isActive) return
        if (!pulse(TEST_MIN_MS, TEST_MAX_MS)) {
            fallback(HapticFeedbackConstants.VIRTUAL_KEY)
            return
        }
        view.postDelayed({
            if (isActive) pulse(TEST_MIN_MS, TEST_MAX_MS)
        }, TEST_INTERVAL_MS)
    }

    /**
     * 強さに応じた1回の振動。鳴らせたら true。
     * amplitude が効く端末では振幅を、効かない端末では長さを強さに連動させる。
     */
    private fun pulse(minDurationMs: Long, maxDurationMs: Long): Boolean {
        val v = vibrator ?: return false
        if (!v.hasVibrator()) return false

        val s = strength.coerceIn(0f, 1f)
        val durationMs = (minDurationMs + (maxDurationMs - minDurationMs) * s)
            .roundToInt()
            .toLong()
            .coerceAtLeast(1L)

        return try {
            val effect = if (hasAmplitudeControl) {
                VibrationEffect.createOneShot(durationMs, amplitudeFor(s))
            } else {
                // 振幅を指定できない端末: 長さだけで強弱を付ける
                VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
            }
            @Suppress("DEPRECATION")
            v.vibrate(effect)
            true
        } catch (_: Exception) {
            false
        }
    }

    /** Vibrator が使えない端末むけの保険。強さは変えられない。 */
    @Suppress("DEPRECATION")
    private fun fallback(constant: Int) {
        if (!enabled) return
        view.performHapticFeedback(constant, HapticFeedbackConstants.FLAG_IGNORE_GLOBAL_SETTING)
    }

    private companion object {
        const val MIN_STRENGTH = 0.001f

        // click: 6ms(弱)〜30ms(強)
        const val CLICK_MIN_MS = 6L
        const val CLICK_MAX_MS = 30L

        // tick: 4ms(弱)〜16ms(強)
        const val TICK_MIN_MS = 4L
        const val TICK_MAX_MS = 16L

        // テスト: 24ms(弱)〜80ms(強)
        const val TEST_MIN_MS = 24L
        const val TEST_MAX_MS = 80L
        const val TEST_INTERVAL_MS = 160L

        /**
         * 強さ 0.0〜1.0 → 振幅 1〜255。
         * 人の感じ方は振幅に対して直線的でないため、gamma 1.6 で低〜中域を
         * 持ち上げ、スライダーを動かしたときにどの位置でも差が分かるようにする。
         */
        fun amplitudeFor(strength: Float): Int {
            val curved = strength.coerceIn(0f, 1f).pow(1.6f)
            return (1f + 254f * curved).roundToInt().coerceIn(1, 255)
        }
    }
}

private fun resolveVibrator(context: Context): Vibrator? = try {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
} catch (_: Exception) {
    null
}

/** 設定画面のツリーに1つだけ置くハプティクス。子のコンポーザブルから参照する。 */
val LocalSettingHaptics = staticCompositionLocalOf<SettingHaptics?> { null }

@Composable
fun rememberSettingHaptics(
    enabled: Boolean = true,
    strength: Float = 0.7f
): SettingHaptics {
    val view = LocalView.current
    val context = LocalContext.current
    val haptics = remember(view, context) { SettingHaptics(view, resolveVibrator(context)) }
    SideEffect {
        haptics.enabled = enabled
        haptics.strength = strength
    }
    return haptics
}

/** 子のコンポーザブルから、親が用意したハプティクスを取得する。 */
@Composable
fun currentSettingHaptics(): SettingHaptics =
    LocalSettingHaptics.current ?: rememberSettingHaptics()
