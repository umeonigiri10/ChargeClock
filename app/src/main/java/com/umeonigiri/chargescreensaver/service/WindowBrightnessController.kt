package com.umeonigiri.chargescreensaver.service

import android.content.Context
import android.view.Window
import android.view.WindowManager
import com.umeonigiri.chargescreensaver.data.AutoBrightness
import com.umeonigiri.chargescreensaver.data.LightSensorSource

/**
 * アプリ内のウィンドウ輝度（`window.attributes.screenBrightness`）の適用を1か所に集約する（v1.9.24）。
 *
 * 依頼（メール2）
 *  - 「アプリ内の画面輝度制御として実装し、Android OS全体の明るさ設定は変更しない」
 *    → 触るのは `screenBrightness`（ウィンドウ属性）だけ。`Settings.System` は触らない。
 *  - 「既存の画面輝度設定や画面維持処理と競合しないよう、輝度の適用箇所を整理する」
 *    → v1.9.23 までは Activity と DreamService がそれぞれ手動値を直接書いていた。
 *      手動・自動（照度センサー）の両方をここへ通す。
 *  - 「画面の再表示、画面回転、Activityの再生成などでもセンサー登録・解除や輝度設定が
 *    不整合にならないようにする」
 *    → 購読は [startAuto] から [stopAuto]／[reset] まで。[stopAuto] は何度呼んでも安全。
 *
 * 手動モード（[applyManual]）は従来どおり、設定された明るさ（夜間減光を掛けた値）を
 * そのまま書く。自動モード（[startAuto]）は [AutoBrightness] の計算に従う。
 */
internal class WindowBrightnessController(
    context: Context,
    private val windowProvider: () -> Window?
) {

    private val sensor = LightSensorSource(context)

    private var smoothedLux: Float? = null

    private var lastEventMs = 0L

    /** いま画面に書き込んでいる輝度（0..1）。まだ書いていなければ NaN。 */
    private var appliedLevel = Float.NaN

    private var autoActive = false

    private var minLevel = AutoBrightness.DEFAULT_MIN

    private var maxLevel = AutoBrightness.DEFAULT_MAX

    /** 実際に書き込んだ輝度の通知（DreamService の `isScreenBright` 用）。 */
    var onApplied: ((Float) -> Unit)? = null

    init {
        sensor.onLux = { lux, nowMs -> onLux(lux, nowMs) }
    }

    /**
     * 手動モードの輝度を書く（自動モードは止める）。
     *
     * [level] はそのままの値（夜間減光を掛けたあとの値）を渡すこと。
     */
    fun applyManual(level: Float) {
        stopAuto()
        write(level)
    }

    /**
     * 自動モードを始める。開始できたら true。
     *
     * センサーが無い／登録できないときは false を返す（呼び側が手動へ戻す）。
     * [nightFactor] は夜間減光の倍率で、最低・最高輝度の両方に掛ける
     * （夜は範囲ごと暗くする。設定した最低〜最高の比はそのまま保たれる）。
     */
    fun startAuto(minLevel: Float, maxLevel: Float, nightFactor: Float): Boolean {
        val (low, high) = AutoBrightness.bounds(
            minLevel * nightFactor.coerceIn(0.05f, 1f),
            maxLevel * nightFactor.coerceIn(0.05f, 1f)
        )
        this.minLevel = low
        this.maxLevel = high
        if (!sensor.isAvailable) {
            stopAuto()
            return false
        }
        val started = sensor.start()
        autoActive = started
        if (!started) {
            stopAuto()
            return false
        }
        return true
    }

    /** センサーの購読をやめる（画面を閉じるとき・プレビューを抜けるとき）。 */
    fun stopAuto() {
        autoActive = false
        smoothedLux = null
        lastEventMs = 0L
        sensor.stop()
    }

    /**
     * アプリの制御を手放す（OS の明るさに戻す）。画面を閉じるとき・設定画面へ戻るとき。
     */
    fun reset() {
        stopAuto()
        appliedLevel = Float.NaN
        updateWindow(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
    }

    private fun onLux(lux: Float, nowMs: Long) {
        if (!autoActive) return
        val dt = if (lastEventMs == 0L) 100f else (nowMs - lastEventMs).toFloat()
        lastEventMs = nowMs
        val smoothed = AutoBrightness.smoothLux(smoothedLux, lux, dt)
        smoothedLux = smoothed
        val target = AutoBrightness.target(smoothed, minLevel, maxLevel)
        if (!appliedLevel.isFinite()) {
            write(target)
            return
        }
        // ヒステリシス：目標がほとんど変わっていないときは書き込まない（ちらつき防止）。
        if (!AutoBrightness.isMeaningfulChange(appliedLevel, target)) return
        write(AutoBrightness.approach(appliedLevel, target, dt))
    }

    private fun write(level: Float) {
        val clamped = if (level.isFinite()) level.coerceIn(AutoBrightness.FLOOR, 1f) else Float.NaN
        if (!clamped.isFinite()) return
        appliedLevel = clamped
        updateWindow(clamped)
        onApplied?.invoke(clamped)
    }

    private fun updateWindow(brightness: Float) {
        val window = windowProvider() ?: return
        window.attributes = window.attributes.apply { screenBrightness = brightness }
    }
}
