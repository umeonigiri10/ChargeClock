package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.AtMusicCategorySummary
import com.umeonigiri.chargescreensaver.data.MaterialYouSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.1.16: 設定カテゴリーの並び（v2.1.0 の 13 カテゴリ）と、トップに出る1行サマリーの文言を確かめる。
 *
 * v2.1.0 でレイアウト／時間帯／システム／診断／再生統計の5つが設定トップに並び、
 * 旧共通設定カテゴリの詳細画面は到達不能になったため削除した（enum は互換のため残す）。
 */
class SettingsCategoriesTest {

    private val defaults = AppSettings()
    private val separator = SettingsCategory.SEPARATOR

    // ------------------------------------------------------------- カテゴリー

    @Test
    fun `カテゴリーは13個でレイアウトが先頭再生統計が最後に並ぶ`() {
        assertEquals(
            listOf(
                SettingsCategory.LAYOUT,
                SettingsCategory.SCHEDULE,
                SettingsCategory.SCREEN,
                SettingsCategory.CLOCK,
                SettingsCategory.MUSIC,
                SettingsCategory.LYRICS,
                SettingsCategory.NEWS,
                SettingsCategory.NOTIFICATIONS,
                SettingsCategory.CHARGING,
                SettingsCategory.AUTOMATION,
                SettingsCategory.SYSTEM,
                SettingsCategory.DIAGNOSTICS,
                SettingsCategory.AT_MUSIC
            ),
            SettingsCategory.entries.toList()
        )
    }

    @Test
    fun `カテゴリー名は設定トップの行に出る文言`() {
        assertEquals("レイアウト", SettingsCategory.LAYOUT.title)
        assertEquals("時間帯切り替え", SettingsCategory.SCHEDULE.title)
        assertEquals("画面の向き・デザイン", SettingsCategory.SCREEN.title)
        assertEquals("時計・日付", SettingsCategory.CLOCK.title)
        assertEquals("音楽プレーヤー", SettingsCategory.MUSIC.title)
        assertEquals("歌詞", SettingsCategory.LYRICS.title)
        assertEquals("ニュース", SettingsCategory.NEWS.title)
        assertEquals("メッセージ通知", SettingsCategory.NOTIFICATIONS.title)
        assertEquals("充電", SettingsCategory.CHARGING.title)
        assertEquals("自動化", SettingsCategory.AUTOMATION.title)
        assertEquals("振動", SettingsCategory.SYSTEM.title)
        assertEquals("診断", SettingsCategory.DIAGNOSTICS.title)
        assertEquals("at Music", SettingsCategory.AT_MUSIC.title)
    }

    @Test
    fun `設定トップの5カテゴリはそれぞれサマリーを持つ`() {
        assertEquals("レイアウトの管理・編集・プレビュー", SettingsCategory.LAYOUT.summary(defaults))
        assertEquals("本番・疑似で独立した時間帯とデフォルト設定", SettingsCategory.SCHEDULE.summary(defaults))
        assertEquals("振動 ON${separator}強さ 70%", SettingsCategory.SYSTEM.summary(defaults))
        assertEquals(
            "歌詞・メディア・充電・Dream",
            SettingsCategory.DIAGNOSTICS.summary(defaults, hasNotificationAccess = true)
        )
        assertEquals("再生を自動で集計", SettingsCategory.AT_MUSIC.summary(defaults, atMusic = null))
    }

    // ------------------------------------------------------------- デザイン（SCREEN）

    @Test
    fun `デザインは既定でMaterial You ONとジャケット色ベースとアンビエントON`() {
        assertEquals(
            "Material You ON${separator}ジャケット色ベース${separator}アンビエント ON",
            SettingsCategory.SCREEN.summary(defaults)
        )
    }

    @Test
    fun `デザインは壁紙ベースとアンビエントONを反映する`() {
        assertEquals(
            "Material You ON${separator}壁紙ベース${separator}アンビエント ON",
            SettingsCategory.SCREEN.summary(
                defaults.copy(materialYouSource = MaterialYouSource.WALLPAPER)
            )
        )
        assertEquals(
            "Material You ON${separator}ジャケット色ベース${separator}アンビエント ON",
            SettingsCategory.SCREEN.summary(
                defaults.copy(materialYouSource = MaterialYouSource.ALBUM_ART)
            )
        )
    }

    @Test
    fun `デザインはモノクロならカラーソースを出さない`() {
        assertEquals(
            "モノクロ${separator}アンビエント ON",
            SettingsCategory.SCREEN.summary(
                defaults.copy(useMaterialYou = false, materialYouSource = MaterialYouSource.ALBUM_ART)
            )
        )
    }

    // ------------------------------------------------------------- 時計・歌詞・ニュース

    @Test
    fun `時計は既定で24時間表記で12時間表記を反映する`() {
        assertEquals("24時間表記", SettingsCategory.CLOCK.summary(defaults))
        assertEquals(
            "12時間表記",
            SettingsCategory.CLOCK.summary(defaults.copy(use24HourFormat = false))
        )
    }

    @Test
    fun `歌詞は表示モードと提供元の件数を並べる`() {
        assertEquals(
            "共通設定${separator}${defaults.lyricsDisplayMode.label}${separator}提供元 ${defaults.lyricsEnabledProviders.size}件",
            SettingsCategory.LYRICS.summary(defaults)
        )
    }

    @Test
    fun `ニュースはOFFならその旨だけを出す`() {
        assertEquals(
            "ニュース OFF",
            SettingsCategory.NEWS.summary(defaults.copy(news = defaults.news.copy(enabled = false)))
        )
        assertTrue(SettingsCategory.NEWS.summary(defaults).contains("RSS フィード"))
    }

    // ------------------------------------------------------------- 通知・振動・再生統計

    @Test
    fun `通知はOFFと通知アクセス未許可を反映する`() {
        assertEquals(
            "通知 OFF",
            SettingsCategory.NOTIFICATIONS.summary(defaults.copy(notificationDisplayEnabled = false))
        )
        assertTrue(
            SettingsCategory.NOTIFICATIONS.summary(defaults, hasNotificationAccess = false)
                .startsWith("通知アクセス未許可")
        )
    }

    @Test
    fun `振動はOFFなら振動OFFだけ`() {
        assertEquals("振動 OFF", SettingsCategory.SYSTEM.summary(defaults.copy(hapticEnabled = false)))
    }

    @Test
    fun `診断は通知アクセス未許可を先頭に添える`() {
        assertEquals(
            "通知アクセス未許可${separator}歌詞・メディア・充電・Dream",
            SettingsCategory.DIAGNOSTICS.summary(defaults, hasNotificationAccess = false)
        )
    }

    @Test
    fun `at Music は集計の状態と今月の時間回数を出す`() {
        assertEquals(
            "集計 OFF",
            SettingsCategory.AT_MUSIC.summary(defaults, atMusic = AtMusicCategorySummary(enabled = false))
        )
        assertEquals(
            "集計 ON${separator}まだ記録なし",
            SettingsCategory.AT_MUSIC.summary(defaults, atMusic = AtMusicCategorySummary(enabled = true))
        )
    }
}
