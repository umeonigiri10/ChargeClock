package com.umeonigiri.chargescreensaver.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * アプリ内アップデートの判定（[VersionOrder]・[isUpdateAvailable]・[GitHubReleaseParser]・
 * [UpdateSourceConfig]・[UpdateBrowser]・[UpdateCachePolicy]・[UpdateHttpRedirect]・[UpdateInfo] のキャッシュ）。
 */
class UpdateCheckerTest {

    // ---- VersionOrder ----

    @Test
    fun `版名は先頭の v と空白とビルドメタデータを除いて正規化する`() {
        assertEquals("2.5.2", VersionOrder.normalize("v2.5.2"))
        assertEquals("2.5.2", VersionOrder.normalize("  V2.5.2  "))
        assertEquals("2.5.2", VersionOrder.normalize("2.5.2+build.7"))
        assertEquals("", VersionOrder.normalize("   "))
    }

    @Test
    fun `数字のドット区切りを数値として比較する`() {
        assertTrue(VersionOrder.compare("2.5.2", "2.5.1") > 0)
        assertTrue(VersionOrder.compare("2.5.1", "2.5.2") < 0)
        assertEquals(0, VersionOrder.compare("2.5.2", "2.5.2"))
        assertEquals(0, VersionOrder.compare("v2.5.2", "2.5.2"))
        // 文字列比較だと "2.10.0" < "2.9.9" になってしまう。数値として 10 > 9。
        assertTrue(VersionOrder.compare("2.10.0", "2.9.9") > 0)
        assertTrue(VersionOrder.compare("3.0", "2.99.99") > 0)
        assertTrue(VersionOrder.compare("2.5.2.1", "2.5.2") > 0)
    }

    @Test
    fun `プレリリースは同じ数字の正式版より古い`() {
        assertTrue(VersionOrder.isPrerelease("2.5.2-beta.1"))
        assertFalse(VersionOrder.isPrerelease("2.5.2"))
        assertFalse(VersionOrder.isPrerelease("v2.5.2+build-1"))
        assertTrue(VersionOrder.compare("2.5.2-beta.1", "2.5.2") < 0)
        assertTrue(VersionOrder.compare("2.5.2", "2.5.2-beta.1") > 0)
        assertTrue(VersionOrder.compare("2.5.2-beta.2", "2.5.2-beta.10") < 0)
        assertTrue(VersionOrder.compare("2.5.2-beta.1", "2.5.2-alpha.9") > 0)
        assertTrue(VersionOrder.compare("2.5.2-rc.1", "2.5.2-beta.1") > 0)
    }

    @Test
    fun `解釈できない版名は同じ扱いにして更新と判定しない`() {
        assertEquals(0, VersionOrder.compare("", "2.5.2"))
        assertEquals(0, VersionOrder.compare("abc", "2.5.2"))
        assertEquals(0, VersionOrder.compare("2.5.2", ""))
    }

    // ---- isUpdateAvailable ----

    private fun info(versionName: String, versionCode: Int? = null) =
        UpdateInfo(versionName = versionName, versionCode = versionCode, downloadUrl = "https://example.test/a.apk")

    @Test
    fun `versionCode が大きい新バージョンだけを更新とする`() {
        assertTrue(isUpdateAvailable("2.5.1", 192, info("2.5.2", 193)))
        assertFalse(isUpdateAvailable("2.5.1", 192, info("2.5.1", 192)))
        // 旧版・下げる更新は提示しない
        assertFalse(isUpdateAvailable("2.5.1", 192, info("2.5.0", 191)))
        assertFalse(isUpdateAvailable("2.5.1", 192, info("2.6.0", 191)))
    }

    @Test
    fun `versionCode が無い更新先は版名の比較で判定する`() {
        assertTrue(isUpdateAvailable("2.5.1", 192, info("v2.5.2")))
        assertFalse(isUpdateAvailable("2.5.1", 192, info("2.5.1")))
        assertFalse(isUpdateAvailable("2.5.1", 192, info("2.5.0")))
        assertTrue(isUpdateAvailable("2.5.1", 192, info("2.10.0")))
    }

    @Test
    fun `versionCode が同じなら版名で判定する`() {
        assertTrue(isUpdateAvailable("2.5.1", 192, info("2.5.2", 192)))
        assertFalse(isUpdateAvailable("2.5.1", 192, info("2.5.0", 192)))
    }

    @Test
    fun `プレリリースや空の更新先は提示しない`() {
        assertFalse(isUpdateAvailable("2.5.1", 192, info("2.5.2-beta.1", 193)))
        assertFalse(isUpdateAvailable("2.5.1", 192, info("", 193)))
        assertFalse(isUpdateAvailable("2.5.1", 192, null))
    }

    // ---- GitHubReleaseParser ----

    private val githubJson = """
        {
          "tag_name": "v2.5.2",
          "name": "ChargeClock v2.5.2",
          "draft": false,
          "prerelease": false,
          "body": " アプリ内アップデート確認を追加。\n",
          "assets": [
            {"name": "notes.txt", "browser_download_url": "https://example.test/notes.txt", "size": 10},
            {
              "name": "ChargeClock-v2.5.2.apk",
              "browser_download_url": "https://github.com/umeonigiri10/ChargeClock/releases/download/v2.5.2/ChargeClock-v2.5.2.apk",
              "size": 2600000,
              "digest": "sha256:ABCDEF0123456789ABCDEF0123456789ABCDEF0123456789ABCDEF0123456789"
            }
          ]
        }
    """.trimIndent()

    @Test
    fun `GitHub Releases の JSON から apk アセットと変更点を読む`() {
        val parsed = GitHubReleaseParser.parse(githubJson)
        assertNotNull(parsed)
        parsed!!
        assertEquals("2.5.2", parsed.versionName)
        assertNull(parsed.versionCode)
        assertEquals("アプリ内アップデート確認を追加。", parsed.releaseNotes)
        assertEquals("ChargeClock-v2.5.2.apk", parsed.fileName)
        assertEquals(2_600_000L, parsed.sizeBytes)
        assertEquals("abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789", parsed.sha256)
        assertTrue(parsed.downloadUrl.endsWith("/ChargeClock-v2.5.2.apk"))
    }

    @Test
    fun `draft や prerelease や apk の無いリリースは更新先にしない`() {
        assertNull(GitHubReleaseParser.parse(githubJson.replace("\"draft\": false", "\"draft\": true")))
        assertNull(GitHubReleaseParser.parse(githubJson.replace("\"prerelease\": false", "\"prerelease\": true")))
        assertNull(GitHubReleaseParser.parse(githubJson.replace("ChargeClock-v2.5.2.apk", "ChargeClock-v2.5.2.zip")))
        assertNull(GitHubReleaseParser.parse("not json"))
        assertNull(GitHubReleaseParser.parse("{\"tag_name\":\"v2.5.2\"}"))
        // 匿名で Private リポジトリを読んだときの 404 本文
        assertNull(GitHubReleaseParser.parse("{\"message\":\"Not Found\",\"documentation_url\":\"https://docs.github.com/rest\"}"))
    }

    // ---- UpdateSourceConfig ----

    @Test
    fun `公開版 v1_0_0 の更新元は GitHub Releases の ChargeClock リポジトリ`() {
        assertEquals(UpdateSourceKind.GITHUB_RELEASES, UpdateSourceConfig.ACTIVE)
        assertEquals(UpdateSourceConfig.GITHUB_RELEASES_LATEST_URL, UpdateSourceConfig.checkUrl())
        assertEquals(
            "https://api.github.com/repos/umeonigiri10/ChargeClock/releases/latest",
            UpdateSourceConfig.checkUrl(UpdateSourceKind.GITHUB_RELEASES)
        )
        assertEquals("umeonigiri10", UpdateSourceConfig.GITHUB_OWNER)
        assertEquals("ChargeClock", UpdateSourceConfig.GITHUB_REPO)
        assertEquals(
            "https://github.com/umeonigiri10/ChargeClock/releases/latest",
            UpdateSourceConfig.GITHUB_RELEASES_PAGE_URL
        )
        assertEquals("2.5.2", UpdateSourceConfig.parse(UpdateSourceKind.GITHUB_RELEASES, githubJson)?.versionName)
        // 非公開のうちに匿名で叩くと返る 404 本文や壊れた本文は null（クラッシュしない）
        assertNull(
            UpdateSourceConfig.parse(
                UpdateSourceKind.GITHUB_RELEASES,
                "{\"message\":\"Not Found\",\"documentation_url\":\"https://docs.github.com/rest\"}"
            )
        )
        assertNull(UpdateSourceConfig.parse(UpdateSourceKind.GITHUB_RELEASES, "not json"))
    }

    @Test
    fun `ブラウザのフォールバック先は APK の URL かリリースページ`() {
        assertEquals("https://example.test/a.apk", UpdateSourceConfig.fallbackUrl(info("2.5.2").copy(downloadUrl = "https://example.test/a.apk")))
        assertEquals(UpdateSourceConfig.GITHUB_RELEASES_PAGE_URL, UpdateSourceConfig.fallbackUrl(null))
        assertEquals(UpdateSourceConfig.GITHUB_RELEASES_PAGE_URL, UpdateSourceConfig.fallbackUrl(info("2.5.2").copy(downloadUrl = "")))
    }

    // ---- UpdateCachePolicy ----

    @Test
    fun `自動チェックは未確認か2分経過のときだけ行う`() {
        // v2.5.11: 6時間 → 2分（開いたとき・戻ったときに新着を自動で出すため）。
        val now = 10_000_000_000L
        assertTrue(UpdateCachePolicy.shouldAutoCheck(0L, now))
        assertFalse(UpdateCachePolicy.shouldAutoCheck(now - 60 * 1000L, now))
        assertTrue(UpdateCachePolicy.shouldAutoCheck(now - 2 * 60 * 1000L, now))
        assertTrue(UpdateCachePolicy.shouldAutoCheck(now + 1_000L, now)) // 時計が戻った
        assertEquals(2 * 60 * 1000L, UpdateCachePolicy.AUTO_CHECK_INTERVAL_MS)
    }

    @Test
    fun `スロットルは最後の確認と最後の試行の新しい方から2分経ったら自動確認する`() {
        val now = 10_000_000_000L
        val twoMin = UpdateCachePolicy.AUTO_CHECK_INTERVAL_MS
        // 未確認・未試行はすぐ確認する
        assertTrue(UpdateCachePolicy.shouldAutoRefresh(0L, 0L, now))
        // 1分前に確認できていれば見送り、2分経過で確認する
        assertFalse(UpdateCachePolicy.shouldAutoRefresh(now - 60_000L, 0L, now))
        assertTrue(UpdateCachePolicy.shouldAutoRefresh(now - twoMin, 0L, now))
        // 失敗しても試行時刻で間隔を空ける（確認時刻は古いままでも連続で通信しない）
        assertFalse(UpdateCachePolicy.shouldAutoRefresh(now - 10 * 60 * 60 * 1000L, now - 30_000L, now))
        assertTrue(UpdateCachePolicy.shouldAutoRefresh(now - 10 * 60 * 60 * 1000L, now - twoMin, now))
        // 時計が戻ったら確認する
        assertTrue(UpdateCachePolicy.shouldAutoRefresh(now + 1_000L, 0L, now))
    }

    // ---- UpdateInfo のキャッシュ ----

    @Test
    fun `UpdateInfo を JSON にして戻すと全項目が残る`() {
        val original = UpdateInfo(
            versionName = "2.5.2",
            versionCode = 193,
            releaseNotes = "変更点\n2行目",
            downloadUrl = "https://example.test/ChargeClock-v2.5.2.apk",
            fileName = "ChargeClock-v2.5.2.apk",
            sizeBytes = 2_600_000L,
            sha256 = "abc123"
        )
        val restored = UpdateInfo.fromJson(original.toJson())
        assertEquals(original, restored)
        assertNull(UpdateInfo.fromJson("{}"))
        assertNull(UpdateInfo.fromJson("not json"))
    }

    // ---- UpdateHttpRedirect ----

    @Test
    fun `リダイレクト先は絶対 URL も相対 URL も http https だけ解決する`() {
        val base = "https://example.test/download?id=abc"
        assertEquals(
            "https://objects.githubusercontent.com/x/y.apk",
            UpdateHttpRedirect.resolve(base, "https://objects.githubusercontent.com/x/y.apk")
        )
        assertEquals(
            "https://example.test/next/path?q=1",
            UpdateHttpRedirect.resolve(base, "/next/path?q=1")
        )
        assertEquals(
            "https://other.example/path",
            UpdateHttpRedirect.resolve(base, "//other.example/path")
        )
        assertNull(UpdateHttpRedirect.resolve(base, "javascript:alert(1)"))
        assertNull(UpdateHttpRedirect.resolve(base, "file:///etc/passwd"))
        assertNull(UpdateHttpRedirect.resolve(base, "   "))
    }

    // ---- UpdateBrowser ----

    @Test
    fun `外部ブラウザで開く URL は http https だけ通す`() {
        assertEquals("https://github.com/umeonigiri10/ChargeClock/releases/download/v1.0.1/ChargeClock-v1.0.1.apk",
            UpdateBrowser.safeUrl("  https://github.com/umeonigiri10/ChargeClock/releases/download/v1.0.1/ChargeClock-v1.0.1.apk  "))
        assertEquals("http://example.test/a.apk", UpdateBrowser.safeUrl("http://example.test/a.apk"))
        assertNull(UpdateBrowser.safeUrl(null))
        assertNull(UpdateBrowser.safeUrl(""))
        assertNull(UpdateBrowser.safeUrl("   "))
        assertNull(UpdateBrowser.safeUrl("javascript:alert(1)"))
        assertNull(UpdateBrowser.safeUrl("file:///etc/hosts"))
        assertNull(UpdateBrowser.safeUrl("intent://example"))
    }
}
