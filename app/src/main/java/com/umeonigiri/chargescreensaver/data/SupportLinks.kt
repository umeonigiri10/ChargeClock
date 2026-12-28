package com.umeonigiri.chargescreensaver.data

import android.net.Uri
import android.os.Build
import com.umeonigiri.chargescreensaver.BuildConfig

/**
 * サポート窓口（Google フォーム「ChargeClock お問い合わせ・不具合報告」）へのリンク（v2.5.0）。
 *
 * 依頼：「まず通常画面に問い合わせ先(umeonigiri334Googleフォーム)を追加(自動でOSや機種名を打ち込むように)」
 *
 * フォーム（`umeonigiri334@gmail.com`）:
 *  - 回答用 URL: [CONTACT_FORM_URL]
 *  - 編集用 URL: https://docs.google.com/forms/d/1aN0qI36TRbxQj6z3UsdRNXFmNj9QRnjR0DdNr0ec1ow/edit
 *  - 質問: 1) お問い合わせ種別（ラジオ: 不具合報告／機能要望／その他）
 *          2) 内容（段落）
 *          3) 端末・OS（短文記述 — [ENTRY_DEVICE_OS] へ自動入力）
 *          4) アプリバージョン（短文記述 — [ENTRY_APP_VERSION] へ自動入力）
 *          5) 返信先メールアドレス（短文記述・任意）
 *  - メールアドレスの収集なし・回答の制限なし・ログイン不要（リンクを知っている全員が回答可能）。
 *
 * URL の組み立ては [Uri.Builder.appendQueryParameter] に任せ、機種名や OS 表記に
 * 空白・スラッシュ・括弧・日本語が入っても安全に URL エンコードされるようにしている。
 */
object SupportLinks {

    /** 回答用 URL（事前入力なしの素のリンク）。 */
    const val CONTACT_FORM_URL =
        "https://docs.google.com/forms/d/e/1FAIpQLSdOLJZJ9BqRD4m_QNzRlBOpZkDfyRcf4sJAe3T9ubXwnt2lkQ/viewform"

    /** 質問3「端末・OS」の entry ID（フォームの「事前入力したリンクを取得」で確認）。 */
    const val ENTRY_DEVICE_OS = "entry.1011130110"

    /** 質問4「アプリバージョン」の entry ID（同上）。 */
    const val ENTRY_APP_VERSION = "entry.1160380664"

    /** 事前入力リンクであることを示す Google フォームのパラメータ。 */
    const val PARAM_USP = "usp"

    const val PARAM_USP_PREFILL = "pp_url"

    /**
     * 端末・OS の表示文字列。例: `SHARP SH-M31 / Android 17 (API 37)`。
     * メーカー名は Android 11 以降で大文字のことが多いが、そのまま使う。
     */
    fun deviceOsText(
        manufacturer: String,
        model: String,
        release: String,
        sdkInt: Int
    ): String {
        val device = listOf(manufacturer.trim(), model.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" ")
            .ifEmpty { "Unknown device" }
        val osRelease = release.trim().ifEmpty { "?" }
        return "$device / Android $osRelease (API $sdkInt)"
    }

    /** アプリバージョンの表示文字列。例: `v2.5.0 (191)`。 */
    fun appVersionText(versionName: String, versionCode: Int): String =
        "v${versionName.trim()} ($versionCode)"

    /**
     * 端末・OS とアプリバージョンを事前入力した回答用 URL を組み立てる。
     * クエリは `Uri.Builder` が UTF-8 でパーセントエンコードする。
     */
    fun prefilledContactUrl(deviceOs: String, appVersion: String): String =
        Uri.parse(CONTACT_FORM_URL)
            .buildUpon()
            .appendQueryParameter(PARAM_USP, PARAM_USP_PREFILL)
            .appendQueryParameter(ENTRY_DEVICE_OS, deviceOs)
            .appendQueryParameter(ENTRY_APP_VERSION, appVersion)
            .build()
            .toString()

    /**
     * この端末の情報で事前入力した回答用 URL。
     * 例: `...viewform?usp=pp_url&entry.1011130110=SHARP+SH-M31+%2F+Android+17+%28API+37%29&entry.1160380664=v2.5.0+%28191%29`
     */
    fun currentContactUrl(
        manufacturer: String = Build.MANUFACTURER ?: "",
        model: String = Build.MODEL ?: "",
        release: String = Build.VERSION.RELEASE ?: "",
        sdkInt: Int = Build.VERSION.SDK_INT,
        versionName: String = BuildConfig.VERSION_NAME,
        versionCode: Int = BuildConfig.VERSION_CODE
    ): String = prefilledContactUrl(
        deviceOs = deviceOsText(manufacturer, model, release, sdkInt),
        appVersion = appVersionText(versionName, versionCode)
    )
}
