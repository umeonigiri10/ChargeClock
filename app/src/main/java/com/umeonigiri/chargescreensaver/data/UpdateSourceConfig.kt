package com.umeonigiri.chargescreensaver.data

/**
 * アプリ内アップデートの確認元（公開版 v1.0.0）。
 *
 * GitHub Releases（`umeonigiri10/ChargeClock`）の `releases/latest` を読む。
 * 公開リポジトリなので認証なしで取得でき、非公開のうち（404 など）や通信できないときは
 * 静かに「確認できませんでした」として扱う（クラッシュしない）。
 *
 * 新しい版が見つかったときは、そのアセットの `browser_download_url` を外部ブラウザで開く
 * 1タップ直リンク方式（[UpdateBrowser]）。アプリ内でのダウンロード・インストールは行わない。
 */
enum class UpdateSourceKind {
    GITHUB_RELEASES
}

object UpdateSourceConfig {

    const val GITHUB_OWNER = "umeonigiri10"
    const val GITHUB_REPO = "ChargeClock"
    const val GITHUB_RELEASES_LATEST_URL =
        "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
    const val GITHUB_RELEASES_PAGE_URL =
        "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"

    /** 現在使う更新元。 */
    val ACTIVE: UpdateSourceKind = UpdateSourceKind.GITHUB_RELEASES

    fun checkUrl(kind: UpdateSourceKind = ACTIVE): String = when (kind) {
        UpdateSourceKind.GITHUB_RELEASES -> GITHUB_RELEASES_LATEST_URL
    }

    fun parse(kind: UpdateSourceKind, body: String): UpdateInfo? = when (kind) {
        UpdateSourceKind.GITHUB_RELEASES -> GitHubReleaseParser.parse(body)
    }

    /** ブラウザで開く先。APK の URL があればそれ、無ければリリースページ。 */
    fun fallbackUrl(info: UpdateInfo?): String =
        info?.downloadUrl?.takeIf { it.isNotBlank() } ?: GITHUB_RELEASES_PAGE_URL
}
