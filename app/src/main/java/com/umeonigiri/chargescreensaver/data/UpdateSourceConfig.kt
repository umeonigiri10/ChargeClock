package com.umeonigiri.chargescreensaver.data

/**
 * アプリ内アップデートの確認元（v2.5.2）。
 *
 * 切り替えは [ACTIVE] の1行だけ:
 *  - [UpdateSourceKind.GITHUB_RELEASES]: リポジトリが Public のとき。匿名の GitHub Releases API
 *    `releases/latest` から最新の安定版（draft / prerelease を除く）と `.apk` アセットを読む。
 *  - [UpdateSourceKind.DRIVE_CATALOG]: 非公開リポジトリの現在の標準。Googleドライブ版の公開カタログ
 *    `catalog.json`（匿名で読める）の chargeclock エントリを読む。
 */
enum class UpdateSourceKind {
    GITHUB_RELEASES,
    DRIVE_CATALOG
}

object UpdateSourceConfig {

    const val GITHUB_OWNER = "umeonigiri10"
    const val GITHUB_REPO = "charge-screensaver"
    const val GITHUB_RELEASES_LATEST_URL =
        "https://api.github.com/repos/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"
    const val GITHUB_RELEASES_PAGE_URL =
        "https://github.com/$GITHUB_OWNER/$GITHUB_REPO/releases/latest"

    /** Googleドライブ版公開カタログ `catalog.json`（APK Manager のクラウドカタログと同じファイル）。 */
    const val CATALOG_FILE_ID = "1Vxi6HyOi8Cs_ETk_wETS4kOJrpL7eHhv"
    const val CATALOG_URL =
        "https://drive.usercontent.google.com/download?id=$CATALOG_FILE_ID&export=download&confirm=t"
    const val CATALOG_APP_ID = "chargeclock"
    const val CATALOG_PACKAGE_NAME = "com.umeonigiri.chargescreensaver"

    /**
     * 現在使う更新元。
     * 2026-12-29時点で `umeonigiri10/charge-screensaver` は Private（匿名の Releases API は 404）なので
     * DRIVE_CATALOG を使う。Public 化したら GITHUB_RELEASES に差し替えるだけで切り替わる。
     */
    val ACTIVE: UpdateSourceKind = UpdateSourceKind.DRIVE_CATALOG

    fun checkUrl(kind: UpdateSourceKind = ACTIVE): String = when (kind) {
        UpdateSourceKind.GITHUB_RELEASES -> GITHUB_RELEASES_LATEST_URL
        UpdateSourceKind.DRIVE_CATALOG -> CATALOG_URL
    }

    fun parse(kind: UpdateSourceKind, body: String): UpdateInfo? = when (kind) {
        UpdateSourceKind.GITHUB_RELEASES -> GitHubReleaseParser.parse(body)
        UpdateSourceKind.DRIVE_CATALOG -> CatalogJsonParser.parse(
            json = body,
            appId = CATALOG_APP_ID,
            packageName = CATALOG_PACKAGE_NAME
        )
    }

    /** 直接インストールを起動できないときにブラウザで開く先。APK の URL があればそれ、無ければリリースページ。 */
    fun fallbackUrl(info: UpdateInfo?): String =
        info?.downloadUrl?.takeIf { it.isNotBlank() } ?: GITHUB_RELEASES_PAGE_URL
}
