package com.umeonigiri.chargescreensaver.data

/**
 * 画面の明るさの適用ポリシー（v2.5.0）。
 *
 * 依頼：「あと画面の明るさの自動設定はOSの明るさに合わせるようにできる？」
 *
 * v1.9.24 以降の「自動」は照度センサー（`Sensor.TYPE_LIGHT`）を読んでアプリ独自に
 * 輝度を計算してウィンドウへ書いていた（[AutoBrightness]）。v2.5.0 からは
 * **自動＝OS の明るさ設定（端末の自動明るさ調整を含む）にそのまま従う**。
 * ウィンドウ属性 `screenBrightness` に `WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE`（-1f）を
 * 書くと、アプリからの上書きが外れて OS 側の明るさがそのまま使われる。
 *
 *  - 自動（`brightnessAuto = true`）: [BrightnessTarget.FollowOs]（OS 追従。夜間減光・手動スライダーは使わない）
 *  - 手動（`brightnessAuto = false`）: [BrightnessTarget.Fixed]。設定値 [AppSettings.brightness] を固定で使い、
 *    夜間減光（22:00〜6:00）が ON なら従来どおり 0.35 倍（下限 0.03）にする。
 */
internal sealed interface BrightnessTarget {
    /** OS の明るさにそのまま従う（`screenBrightness = BRIGHTNESS_OVERRIDE_NONE = -1f`）。 */
    data object FollowOs : BrightnessTarget

    /** アプリのウィンドウだけ固定の明るさ（0..1）にする。 */
    data class Fixed(val level: Float) : BrightnessTarget
}

internal object BrightnessPolicy {

    /** 夜間減光（22:00〜6:00）の倍率。v1.9.24 のまま。 */
    const val NIGHT_FACTOR = 0.35f

    /** 夜間減光後の下限（これ以下にしない）。 */
    const val NIGHT_FLOOR = 0.03f

    /** 手動スライダーの範囲。 */
    const val MANUAL_MIN = 0.05f
    const val MANUAL_MAX = 1f
    const val MANUAL_DEFAULT = 0.65f

    /** `WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE` と同じ値。 */
    const val OVERRIDE_NONE = -1f

    /** 夜間減光の時間帯（22:00〜翌 6:00 の前）。 */
    fun isNightHour(hour: Int): Boolean = hour >= 22 || hour < 6

    /**
     * いま適用すべき明るさを決める（純粋計算）。
     *
     * @param brightnessAuto 自動（OS の明るさに合わせる）か。
     * @param brightness 手動の明るさ（0.05..1.0、既定 0.65）。
     * @param nightDimmingEnabled 夜間減光が ON か。
     * @param hour いまの時刻（0..23）。
     */
    fun target(
        brightnessAuto: Boolean,
        brightness: Float,
        nightDimmingEnabled: Boolean,
        hour: Int
    ): BrightnessTarget {
        if (brightnessAuto) return BrightnessTarget.FollowOs
        val base = if (brightness.isFinite()) {
            brightness.coerceIn(MANUAL_MIN, MANUAL_MAX)
        } else {
            MANUAL_DEFAULT
        }
        val dimmed = if (nightDimmingEnabled && isNightHour(hour)) {
            (base * NIGHT_FACTOR).coerceAtLeast(NIGHT_FLOOR)
        } else {
            base
        }
        return BrightnessTarget.Fixed(dimmed)
    }

    /**
     * ウィンドウの `screenBrightness` に書く値へ変換する。
     * OS 追従は [OVERRIDE_NONE]（= `BRIGHTNESS_OVERRIDE_NONE`）、固定は 0..1 の値。
     */
    fun screenBrightness(target: BrightnessTarget): Float = when (target) {
        BrightnessTarget.FollowOs -> OVERRIDE_NONE
        is BrightnessTarget.Fixed -> target.level
    }
}
