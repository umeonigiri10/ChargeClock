package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.AtMusicCategorySummary
import com.umeonigiri.chargescreensaver.data.AtMusicText
import kotlin.math.roundToInt

/**
 * 設定画面のカテゴリー（v1.4.3、v1.6.6 で分割、v2.0.0 で再整理）。
 *
 * それまで1本の長い縦スクロールだった設定を、M3E のカテゴリーメニューから
 * 詳細画面へ入る2階層に分けた。ここには「どのカテゴリーがあり、トップの行に
 * どんな1行サマリーを出すか」だけを持たせる（Compose に依存しないのでテストできる）。
 *
 * v1.6.6: 「見た目・表示」を「デザイン・時計」「音楽・ビジュアライザー」「歌詞」へ分割。
 * v1.8.0: 色の調整を先頭の「デザイン」へ分離。
 * v1.8.2: 一番下に「at Music」（再生統計）を追加（v1.8.4 で表示名「再生統計」→ v2.5.27 で本家に合わせて「at Music」に戻した）。
 *
 * v2.0.0: ウィジェットシステム・レイアウト・RSS ニュース・充電情報の整理に合わせて、
 * 仕様書 §7 のカテゴリ（画面・時計・音楽・ニュース・充電・自動化・システム）に再編した。
 *  - SCREEN: レイアウト（プリセット・カスタム配置）、画面の向き、デザイン・カラー、焼き付き防止
 *  - CLOCK: 24時間表記・時計・日付
 *  - MUSIC: 音楽プレイヤー・アルバムアート・オーディオビジュアライザー
 *  - LYRICS: 歌詞
 *  - NEWS: RSS ニュース（カード・テロップ・フィード管理・更新）
 *  - NOTIFICATIONS: メッセージ通知
 *  - CHARGING: バッテリー残量・残り時間の予測・追加のバッテリー情報（1つの枠にまとめて表示）
 *  - AUTOMATION: 画面輝度（手動／照度センサー連動の自動）・夜間減光・電源を抜いたら終了・省電力
 *  - SYSTEM: 操作のフィードバック（振動）とメディア操作の診断
 *  - AT_MUSIC: at Music（再生統計）
 */
internal enum class SettingsCategory(val title: String) {
    /** v2.1.0: 共通レイアウトライブラリ（プリセット＋保存済み）の管理・編集・プレビュー */
    LAYOUT("レイアウト"),

    /** v2.1.0: 本番用・疑似用で独立した時間帯とデフォルトレイアウトの設定 */
    SCHEDULE("時間帯切り替え"),

    /** v2.1.0: 画面の向き・デザイン・焼き付き防止（レイアウト関連は LAYOUT / SCHEDULE へ分離） */
    SCREEN("画面の向き・デザイン"),

    /** 云わば共通の 24時間表記（時計・日付の表示 ON/OFF はレイアウトごと） */
    CLOCK("時計・日付"),

    /** 音楽プレーヤーの外観（アルバムアートのカラー・アンビエント）・ビジュアライザー権限・診断 */
    MUSIC("音楽プレーヤー"),

    /** 歌詞の共通設定（表示モード・提供元の優先順位・歌詞タイミング・大きさ） */
    LYRICS("歌詞"),

    /** RSS ニュースの共通設定（フィード・更新間隔・テロップ・件数） */
    NEWS("ニュース"),

    /** メッセージ通知の共通設定（対象アプリ・本文表示・アイコンの色・プレビュー） */
    NOTIFICATIONS("メッセージ通知"),

    /** 充電情報（レイアウトごとの設定への案内） */
    CHARGING("充電"),

    /** 画面輝度（手動／自動）・夜間減光・電源を抜いたら終了・省電力表示モード */
    AUTOMATION("自動化"),

    /** v2.1.0: 振動（操作のフィードバック）。v2.1.2 で診断を DIAGNOSTICS へ分離。 */
    SYSTEM("振動"),

    /**
     * v2.1.2: 診断。歌詞取得・通知アクセス・メディア操作・スクリーンセーバー（DreamService）・
     * バッテリー・オーディオビジュアライザーなど、アプリ内のすべての診断をここに集約する。
     */
    DIAGNOSTICS("診断"),

    /**
     * at Music（v1.8.2、v1.8.4に表示名だけ変更、v2.5.27 で本家『Music Widget』と同じ名前「at Music」へ）。
     * 集計 ON/OFF・月別／年間まとめ・よく聴いた曲とアーティスト・共有画像・リセット。
     */
    AT_MUSIC("at Music");

    /**
     * トップのカテゴリー行に出す「いまの状態がひと目で分かる」1行サマリー。
     * 長くなりすぎないよう、各カテゴリー2〜3個の短い要素を「 · 」でつなぐ。
     */
    fun summary(
        settings: AppSettings,
        hasNotificationAccess: Boolean = true,
        /** v1.8.2: 再生統計の集計状態（設定トップでは保存から読んだ値を渡す）。 */
        atMusic: AtMusicCategorySummary? = null
    ): String = when (this) {
        LAYOUT -> "レイアウトの管理・編集・プレビュー"

        SCHEDULE -> "本番・疑似で独立した時間帯とデフォルト設定"

        SCREEN -> buildList {
            if (settings.useMaterialYou) {
                add("Material You ON")
                add(settings.materialYouSource.label)
            } else {
                add("モノクロ")
            }
            if (settings.showMainAmbient) add("アンビエント ON")
            if (settings.allowLandscape) add("横向き可")
        }.joinToString(SEPARATOR)

        CLOCK -> if (settings.use24HourFormat) "24時間表記" else "12時間表記"

        MUSIC -> buildList {
            add(if (settings.useMaterialYou) "Material You" else "モノクロ")
            add(
                when (settings.albumArtColorMode) {
                    com.umeonigiri.chargescreensaver.data.AlbumArtColorMode.ORIGINAL -> "ジャケット: オリジナル"
                    com.umeonigiri.chargescreensaver.data.AlbumArtColorMode.MATERIAL_YOU -> "ジャケット: Material You"
                    com.umeonigiri.chargescreensaver.data.AlbumArtColorMode.MONOCHROME -> "ジャケット: モノクロ"
                }
            )
            if (settings.showMainAmbient) add("アンビエント ON")
        }.joinToString(SEPARATOR)

        LYRICS -> join(
            "共通設定",
            settings.lyricsDisplayMode.label,
            "提供元 ${settings.lyricsEnabledProviders.size}件"
        )

        NEWS -> {
            val news = settings.news
            if (!news.enabled) {
                "ニュース OFF"
            } else {
                join("RSS フィード ${news.enabledFeeds.size}件", "カード・テロップの表示はレイアウトごと")
            }
        }

        NOTIFICATIONS -> when {
            !settings.notificationDisplayEnabled -> "通知 OFF"
            // v1.4.7: 「すべてのアプリ」が ON なら件数より先にそれを出す
            settings.notificationAllowAllApps -> if (hasNotificationAccess) {
                join("通知 ON", "全アプリ対象")
            } else {
                join("通知アクセス未許可", "全アプリ対象")
            }
            // 通知アクセスが無いと実際には届かないので、件数より先にそれを出す
            !hasNotificationAccess -> join("通知アクセス未許可", "対象アプリ ${settings.notificationSelectedPackages.size}件")
            else -> join("通知 ON", "対象アプリ ${settings.notificationSelectedPackages.size}件")
        }

        CHARGING -> "レイアウトごとに設定（画面設定 → レイアウト）"

        AUTOMATION -> buildList {
            // v1.9.24 / v2.5.0: 自動（OSの明るさに合わせる）か手動かを一目で分かるようにする
            add(
                if (settings.brightnessAuto) {
                    "明るさ OSの明るさに合わせる（自動）"
                } else {
                    "明るさ ${settings.brightness.percent()}"
                }
            )
            if (settings.nightDimmingEnabled) add("夜間減光 ON")
            if (settings.powerSavingMode) add("省電力")
        }.joinToString(SEPARATOR)

        SYSTEM ->
            if (!settings.hapticEnabled) "振動 OFF"
            else join("振動 ON", "強さ ${settings.hapticStrength.percent()}")

        DIAGNOSTICS -> buildList {
            if (!hasNotificationAccess) add("通知アクセス未許可")
            add("歌詞・メディア・充電・Dream")
        }.joinToString(SEPARATOR)

        AT_MUSIC -> when {
            atMusic == null -> "再生を自動で集計"
            !atMusic.enabled -> "集計 OFF"
            atMusic.monthSeconds <= 0L -> join("集計 ON", "まだ記録なし")
            else -> join(
                "集計 ON",
                "今月 ${AtMusicText.durationText(atMusic.monthSeconds)}",
                "${atMusic.monthPlays}回"
            )
        }
    }

    private fun join(vararg parts: String): String = parts.joinToString(SEPARATOR)

    companion object {
        /** サマリーの区切り。テストでも同じ文字列を確かめる。 */
        const val SEPARATOR = " · "
    }
}

/** 0.65f → "65%"。 */
private fun Float.percent(): String = "${(this * 100).roundToInt()}%"
