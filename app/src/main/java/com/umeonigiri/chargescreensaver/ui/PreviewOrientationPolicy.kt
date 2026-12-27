package com.umeonigiri.chargescreensaver.ui

import android.content.pm.ActivityInfo
import com.umeonigiri.chargescreensaver.data.LayoutDefinition

/**
 * v2.4.2: 全画面プレビューの表示状態から MainActivity の `requestedOrientation` を決める純粋なルール。
 *
 * 画面の向きを緩める（端末の向きに合わせて回転できるようにする）のは
 * 「全画面のスクリーンセーバー表示を見ている間」だけで、どの経路から開いたかに関係なく、
 * 映しているレイアウトの「横向きを許可する」（[LayoutDefinition.appearance] の `allowLandscape`）に従う。
 *
 *  - 経路A: レイアウト一覧の「ドラッグ配置編集」（MainActivity 側のプレビューオーバーレイ）
 *  - 経路B: レイアウト編集画面・レイアウト一覧の「全画面」（SettingsScreen 側の全画面プレビュー）
 *
 * v2.4.1 までは経路A（[previewOverlayActive]）だけを見ていたため、経路B では
 * 横向きを許可したレイアウトでも `PORTRAIT` のまま回転できなかった。
 * 依頼：「ドラッグ配置編集から入ったら横向きにできるけど、編集画面からは全画面にしたら
 * そのときは横向きにできない」。
 */
internal object PreviewOrientationPolicy {

    /**
     * @param previewOverlayActive MainActivity 側のプレビュー（疑似スクリーンセーバー／ドラッグ配置編集）を表示中か。
     * @param previewAllowLandscape MainActivity 側のプレビューに映しているレイアウトが横向きを許可しているか。
     * @param fullPreviewActive SettingsScreen 側の全画面プレビュー（編集画面・レイアウト一覧から）を表示中か。
     * @param fullPreviewAllowLandscape その全画面プレビューに映しているレイアウトが横向きを許可しているか。
     */
    fun requestedOrientation(
        previewOverlayActive: Boolean,
        previewAllowLandscape: Boolean,
        fullPreviewActive: Boolean,
        fullPreviewAllowLandscape: Boolean
    ): Int {
        val allowLandscape = when {
            previewOverlayActive -> previewAllowLandscape
            fullPreviewActive -> fullPreviewAllowLandscape
            else -> false
        }
        return if (allowLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }

    /**
     * 全画面プレビューに映しているレイアウトが横向きを許可しているか。
     * 表示していないとき・対象のレイアウトが無いときは false（縦固定）。
     */
    fun fullPreviewAllowsLandscape(active: Boolean, definition: LayoutDefinition?): Boolean =
        active && definition?.appearance?.allowLandscape == true
}
