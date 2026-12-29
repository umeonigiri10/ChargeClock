package com.umeonigiri.chargescreensaver.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.View
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * v2.5.4: ステータスバー・ナビゲーションバーの時計・電池・システムアイコンの明暗を、
 * 実際に描いているテーマの明暗へ合わせる判定と適用。
 *
 * 不具合: `enableEdgeToEdge()` の既定（auto）は端末のライト／ダーク設定に従うため、
 * 端末がライトモードだと「ライト背景向けの黒アイコン」を選んだ。一方このアプリの設定画面は
 * 常にダーク配色（黒背景）なので、時計・電池・アイコンが背景に溶けて見えなくなっていた。
 *
 *  - ダークテーマ（暗い背景）→ 白アイコン／白文字: `isAppearanceLight* = false`
 *  - ライトテーマ（明るい背景）→ 黒アイコン／黒文字: `isAppearanceLight* = true`
 */
internal object SystemBarAppearance {

    /** `isAppearanceLightStatusBars` / `isAppearanceLightNavigationBars` に渡す値。 */
    fun appearanceLightBars(darkTheme: Boolean): Boolean = !darkTheme

    /**
     * 配色の背景色（ARGB）からダークテーマかを判定する。
     * sRGB の重み付き輝度（0〜255）が 128 未満なら暗い背景＝ダークテーマ。
     */
    fun isDarkBackground(backgroundArgb: Int): Boolean {
        val r = (backgroundArgb shr 16) and 0xFF
        val g = (backgroundArgb shr 8) and 0xFF
        val b = backgroundArgb and 0xFF
        return (0.299 * r + 0.587 * g + 0.114 * b) < 128.0
    }

    /** ウィンドウのインセットコントローラへステータスバー・ナビゲーションバー両方の明暗を反映する。 */
    fun apply(controller: WindowInsetsControllerCompat, darkTheme: Boolean) {
        val lightBars = appearanceLightBars(darkTheme)
        controller.isAppearanceLightStatusBars = lightBars
        controller.isAppearanceLightNavigationBars = lightBars
    }

    /**
     * Compose の View から Activity のウィンドウをたどって反映する。
     * Activity のウィンドウが無い環境（プレビュー描画・テストなど）では何もしない。
     */
    fun applyToView(view: View, darkTheme: Boolean) {
        val activity = view.context.findActivity() ?: return
        val window = activity.window ?: return
        apply(WindowCompat.getInsetsController(window, view), darkTheme)
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
