package com.umeonigiri.chargescreensaver.data

import android.content.Context

/**
 * v2.1.17: レイアウト編集画面上部の説明カード（「レイアウト編集：タップで選択…」）を
 * 次回から表示するかどうかの保存先。
 *
 * 既定は「表示する」。編集画面の「×」から「次回から表示しない」を選んだときだけ
 * true を保存し、以降は自動表示しない（編集モード上部の「？使い方」でその回だけ再表示できる）。
 */
object LayoutEditGuideStore {
    private const val PREFS_NAME = "chargeclock_layout_edit_guide"
    private const val KEY_NEVER_SHOW = "never_show_edit_guide"

    fun isNeverShow(context: Context): Boolean =
        prefs(context).getBoolean(KEY_NEVER_SHOW, false)

    fun setNeverShow(context: Context, neverShow: Boolean) {
        prefs(context).edit().putBoolean(KEY_NEVER_SHOW, neverShow).apply()
    }

    fun reset(context: Context) {
        prefs(context).edit().remove(KEY_NEVER_SHOW).apply()
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
