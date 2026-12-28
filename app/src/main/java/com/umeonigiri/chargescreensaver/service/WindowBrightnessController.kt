package com.umeonigiri.chargescreensaver.service

import android.view.Window
import android.view.WindowManager
import com.umeonigiri.chargescreensaver.data.BrightnessPolicy
import com.umeonigiri.chargescreensaver.data.BrightnessTarget

/**
 * アプリ内のウィンドウ輝度（`window.attributes.screenBrightness`）の適用を1か所に集約する（v1.9.24）。
 *
 *  - 触るのは `screenBrightness`（ウィンドウ属性）だけ。`Settings.System` は触らない。
 *  - v2.5.0: 「自動」は照度センサーの独自計算（[com.umeonigiri.chargescreensaver.data.AutoBrightness]）を
 *    やめ、`WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE`（-1f）を書いて
 *    **OS の明るさ設定（端末の自動明るさ調整を含む）にそのまま従う**（[followSystem]）。
 *    手動は従来どおり固定値 [applyFixed]。
 *  - 画面を閉じるとき・設定画面へ戻るときは [reset] で OS へ返す。
 */
internal class WindowBrightnessController(
    private val windowProvider: () -> Window?
) {

    /** いま画面に書き込んでいる値（0..1、OS追従は -1f）。まだ書いていなければ NaN。 */
    private var appliedLevel = Float.NaN

    /** 実際に書き込んだ値の通知（DreamService の `isScreenBright` 用）。 */
    var onApplied: ((Float) -> Unit)? = null

    /** 手動モード: 明るさを固定値として書く（0.05..1.0）。 */
    fun applyFixed(level: Float) {
        val clamped = if (level.isFinite()) level.coerceIn(BrightnessPolicy.MANUAL_MIN, 1f) else Float.NaN
        if (!clamped.isFinite()) return
        appliedLevel = clamped
        updateWindow(clamped)
        onApplied?.invoke(clamped)
    }

    /** 自動モード: アプリからの上書きをやめ、OS の明るさ設定にそのまま従う。 */
    fun followSystem() {
        appliedLevel = BrightnessPolicy.OVERRIDE_NONE
        updateWindow(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
        onApplied?.invoke(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
    }

    /** ポリシー（[BrightnessPolicy.target]）の結果をそのまま適用する。 */
    fun apply(target: BrightnessTarget) {
        when (target) {
            BrightnessTarget.FollowOs -> followSystem()
            is BrightnessTarget.Fixed -> applyFixed(target.level)
        }
    }

    /**
     * アプリの制御を手放す（OS の明るさに戻す）。画面を閉じるとき・設定画面へ戻るとき。
     */
    fun reset() {
        appliedLevel = Float.NaN
        updateWindow(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
    }

    private fun updateWindow(brightness: Float) {
        val window = windowProvider() ?: return
        window.attributes = window.attributes.apply { screenBrightness = brightness }
    }
}
