package com.umeonigiri.chargescreensaver.data

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * v2.5.0: サポート（お問い合わせ・不具合報告）フォームの事前入力 URL 組み立て（[SupportLinks]）。
 *
 * フォームの「事前入力したリンクを取得」で確認した entry ID と、端末・OS／アプリバージョンの
 * 自動入力が正しく URL に載ることを確かめる。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SupportLinksTest {

    @Test
    fun `entry ID はフォームで確認した値と一致する`() {
        assertEquals("entry.1011130110", SupportLinks.ENTRY_DEVICE_OS)
        assertEquals("entry.1160380664", SupportLinks.ENTRY_APP_VERSION)
        assertEquals(
            "https://docs.google.com/forms/d/e/1FAIpQLSdOLJZJ9BqRD4m_QNzRlBOpZkDfyRcf4sJAe3T9ubXwnt2lkQ/viewform",
            SupportLinks.CONTACT_FORM_URL
        )
    }

    @Test
    fun `端末・OS の表記は メーカー モデル スラッシュ Android 版 API になる`() {
        assertEquals(
            "SHARP SH-M31 / Android 17 (API 37)",
            SupportLinks.deviceOsText("SHARP", "SH-M31", "17", 37)
        )
    }

    @Test
    fun `メーカー名が空ならモデルだけを使う`() {
        assertEquals(
            "SH-M31 / Android 16 (API 36)",
            SupportLinks.deviceOsText("", "SH-M31", "16", 36)
        )
        assertEquals(
            "Pixel 9 / Android 16 (API 36)",
            SupportLinks.deviceOsText("  ", "Pixel 9", " 16 ", 36)
        )
    }

    @Test
    fun `アプリバージョンは v 版名 括弧 コード になる`() {
        assertEquals("v2.5.0 (191)", SupportLinks.appVersionText("2.5.0", 191))
    }

    @Test
    fun `事前入力 URL は pp_url と2つの entry を持ち 値が復元できる`() {
        val deviceOs = "SHARP SH-M31 / Android 17 (API 37)"
        val appVersion = "v2.5.0 (191)"
        val url = SupportLinks.prefilledContactUrl(deviceOs, appVersion)

        assertTrue(url.startsWith(SupportLinks.CONTACT_FORM_URL + "?"))
        val uri = Uri.parse(url)
        assertEquals("pp_url", uri.getQueryParameter("usp"))
        assertEquals(deviceOs, uri.getQueryParameter(SupportLinks.ENTRY_DEVICE_OS))
        assertEquals(appVersion, uri.getQueryParameter(SupportLinks.ENTRY_APP_VERSION))
    }

    @Test
    fun `空白 スラッシュ 括弧 記号 日本語は URL エンコードされる`() {
        val deviceOs = "シャープ SH-M31 / Android 17 (API 37) & テスト"
        val url = SupportLinks.prefilledContactUrl(deviceOs, "v2.5.0 (191)")
        val query = url.substringAfter("?")
        // 生の空白・スラッシュ・アンパサンドはクエリに残らない。
        assertTrue("空白が生のまま残っている: $query", !query.contains(" "))
        assertTrue("機種名の値に生のスラッシュが残っている: $query", !query.contains("SH-M31 /"))
        assertTrue("値の区切りでない & が残っている: $query", query.split("&").size == 3)
        // 分解して取り出すと元に戻る。
        val uri = Uri.parse(url)
        assertEquals(deviceOs, uri.getQueryParameter(SupportLinks.ENTRY_DEVICE_OS))
        assertEquals("v2.5.0 (191)", uri.getQueryParameter(SupportLinks.ENTRY_APP_VERSION))
    }

    @Test
    fun `事前入力 URL の実際のクエリはこの形になる`() {
        val url = SupportLinks.prefilledContactUrl(
            "SHARP SH-M31 / Android 17 (API 37)",
            "v2.5.0 (191)"
        )
        assertEquals(
            SupportLinks.CONTACT_FORM_URL +
                "?usp=pp_url" +
                "&entry.1011130110=SHARP%20SH-M31%20%2F%20Android%2017%20(API%2037)" +
                "&entry.1160380664=v2.5.0%20(191)",
            url
        )
    }

    @Test
    fun `currentContactUrl は端末情報とビルド版から同じ URL を作る`() {
        val url = SupportLinks.currentContactUrl(
            manufacturer = "SHARP",
            model = "SH-M31",
            release = "17",
            sdkInt = 37,
            versionName = "2.5.0",
            versionCode = 191
        )
        assertEquals(
            SupportLinks.prefilledContactUrl("SHARP SH-M31 / Android 17 (API 37)", "v2.5.0 (191)"),
            url
        )
        assertEquals(
            "SHARP SH-M31 / Android 17 (API 37)",
            Uri.parse(url).getQueryParameter(SupportLinks.ENTRY_DEVICE_OS)
        )
        assertEquals("v2.5.0 (191)", Uri.parse(url).getQueryParameter(SupportLinks.ENTRY_APP_VERSION))
    }
}
