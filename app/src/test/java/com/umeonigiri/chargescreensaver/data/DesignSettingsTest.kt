package com.umeonigiri.chargescreensaver.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.8.0: 「デザイン」タブの新しい設定（Material You のカラーソース・メイン画面のアンビエント）の
 * 保存・読み取り・プロファイル間コピーのテスト。
 *
 * SharedPreferences を持ち出さず、`LyricsPreferencesStorage` などと同じ
 * 「キーごとの取得関数／キーと値の対応表」の形で確かめる。
 */
class DesignSettingsTest {

    /** テスト用の SharedPreferences もどき（未保存のキーは contains が false）。 */
    private class FakePrefs {
        val values = mutableMapOf<String, Any>()

        fun readBoolean(key: String, default: Boolean): Boolean =
            if (values.containsKey(key)) values[key] as Boolean else default

        fun readString(key: String): String? = values[key] as String?

        fun read(): DesignPreferences = DesignPreferencesStorage.read(
            getBoolean = ::readBoolean,
            getString = ::readString
        )

        fun write(preferences: DesignPreferences) {
            DesignPreferencesStorage.writeBooleans(preferences).forEach { (key, value) ->
                values[key] = value
            }
            DesignPreferencesStorage.writeStrings(preferences).forEach { (key, value) ->
                values[key] = value
            }
        }
    }

    // ------------------------------------------------------------------ 既定値

    @Test
    fun `既定はジャケット色ベースでアンビエントON（v2_5_29で変更）`() {
        val defaults = DesignPreferences()
        assertEquals(MaterialYouSource.ALBUM_ART, defaults.materialYouSource)
        // v1.9.2: 依頼「アンビエント反映されてないんだよね」で既定をONにした
        assertTrue(defaults.showMainAmbient)
        assertEquals("壁紙ベース", MaterialYouSource.WALLPAPER.label)
        assertEquals("ジャケット色ベース", MaterialYouSource.ALBUM_ART.label)
    }

    @Test
    fun `AppSettingsの既定もジャケット色ベースとアンビエントON`() {
        val settings = AppSettings()
        assertEquals(MaterialYouSource.ALBUM_ART, settings.materialYouSource)
        assertTrue(settings.showMainAmbient)
    }

    @Test
    fun `AppSettingsからデザイン設定を取り出せる`() {
        val settings = AppSettings(
            materialYouSource = MaterialYouSource.ALBUM_ART,
            showMainAmbient = true
        )
        assertEquals(
            DesignPreferences(MaterialYouSource.ALBUM_ART, showMainAmbient = true),
            settings.toDesignPreferences()
        )
    }

    // -------------------------------------------------------------- 読み書き

    @Test
    fun `未保存ならジャケット色ベースとアンビエントONを返す`() {
        val prefs = FakePrefs()
        assertEquals(DesignPreferences(MaterialYouSource.ALBUM_ART, true), prefs.read())
    }

    @Test
    fun `保存したジャケット色ベースとアンビエントONを読み戻せる`() {
        val prefs = FakePrefs()
        prefs.write(DesignPreferences(MaterialYouSource.ALBUM_ART, showMainAmbient = true))
        assertEquals(DesignPreferences(MaterialYouSource.ALBUM_ART, true), prefs.read())
    }

    @Test
    fun `保存キーはmaterialYouSourceとshowMainAmbientと音連動の設定`() {
        assertEquals(
            // v1.8.1: 音連動のON/OFF もデザイン設定に並ぶ
            // v1.9.2: 既定ONへの移行を済ませた印も一緒に書く
            mapOf(
                "showMainAmbient" to true,
                "ambientAudioReactive" to true,
                "showMainAmbientDefaultOn" to true
            ),
            DesignPreferencesStorage.writeBooleans(DesignPreferences(showMainAmbient = true))
        )
        assertEquals(
            // v1.8.1: アンビエントの強さ もデザイン設定に並ぶ
            mapOf("materialYouSource" to "ALBUM_ART", "ambientStrength" to "STANDARD"),
            DesignPreferencesStorage.writeStrings(
                DesignPreferences(MaterialYouSource.ALBUM_ART)
            )
        )
    }

    @Test
    fun `壊れた保存値は既定のジャケット色ベースへ戻す`() {
        val prefs = FakePrefs()
        prefs.values["materialYouSource"] = "SOMETHING_ELSE"
        assertEquals(MaterialYouSource.ALBUM_ART, prefs.read().materialYouSource)
    }

    // -------------------------------------------------- 本番・疑似の両プロファイル

    @Test
    fun `本番と疑似で別々の値を持てる`() {
        // 本番はジャケット色ベース、疑似は壁紙ベースのまま
        val real = FakePrefs()
        val pseudo = FakePrefs()
        real.write(DesignPreferences(MaterialYouSource.ALBUM_ART, showMainAmbient = true))
        pseudo.write(DesignPreferences(MaterialYouSource.WALLPAPER, showMainAmbient = false))

        assertEquals(MaterialYouSource.ALBUM_ART, real.read().materialYouSource)
        assertTrue(real.read().showMainAmbient)
        assertEquals(MaterialYouSource.WALLPAPER, pseudo.read().materialYouSource)
        assertFalse(pseudo.read().showMainAmbient)
    }

    @Test
    fun `プロファイル間のコピーでデザイン設定も一緒に移る`() {
        val source = AppSettings(
            materialYouSource = MaterialYouSource.ALBUM_ART,
            showMainAmbient = true,
            brightness = 0.3f
        )
        val copied = SettingsProfiles.copiedValue(source)
        assertEquals(MaterialYouSource.ALBUM_ART, copied.materialYouSource)
        assertTrue(copied.showMainAmbient)
        assertEquals(0.3f, copied.brightness, 0.0001f)
    }

    @Test
    fun `疑似の初回引き継ぎでもデザイン設定が移る`() {
        val real = AppSettings(materialYouSource = MaterialYouSource.ALBUM_ART, showMainAmbient = true)
        val initial = SettingsProfiles.initialPseudo(real, saved = null)
        assertEquals(MaterialYouSource.ALBUM_ART, initial.materialYouSource)
        assertTrue(initial.showMainAmbient)
    }

    // ------------------------------------------ v1.8.1: 音連動・アンビエントの強さ

    @Test
    fun `アンビエントは既定で音連動ON・標準の強さ`() {
        val defaults = DesignPreferences()
        assertTrue(defaults.ambientAudioReactive)
        assertEquals(AmbientStrength.STANDARD, defaults.ambientStrength)
        assertEquals(AmbientStrength.STANDARD, AmbientStrength.DEFAULT)
    }

    @Test
    fun `音連動と強さが保存され、読み直せる`() {
        val prefs = FakePrefs()
        prefs.write(
            DesignPreferences(
                ambientAudioReactive = false,
                ambientStrength = AmbientStrength.STRONG
            )
        )
        val read = prefs.read()
        assertFalse(read.ambientAudioReactive)
        assertEquals(AmbientStrength.STRONG, read.ambientStrength)
    }

    @Test
    fun `未知の強さの値は既定へ戻す`() {
        val prefs = FakePrefs()
        prefs.values[DesignPreferencesStorage.KEY_AMBIENT_STRENGTH] = "NOISY"
        assertEquals(AmbientStrength.DEFAULT, prefs.read().ambientStrength)
    }

    @Test
    fun `強さはアンビエントと動きの倍率を持つ（くっきりでも1_35倍まで）`() {
        assertEquals(listOf("控えめ", "標準", "くっきり"), AmbientStrength.entries.map { it.label })
        assertTrue(AmbientStrength.SUBTLE.alphaScale < AmbientStrength.STANDARD.alphaScale)
        assertTrue(AmbientStrength.STANDARD.alphaScale <= AmbientStrength.STRONG.alphaScale)
        assertTrue("文字の見やすさのため上げすぎない", AmbientStrength.STRONG.alphaScale <= 1.35f)
        assertTrue(AmbientStrength.SUBTLE.pulseScale < AmbientStrength.STRONG.pulseScale)
    }

    @Test
    fun `AppSettings からデザイン設定への変換に音連動と強さが含まれる`() {
        val settings = AppSettings(
            ambientAudioReactive = false,
            ambientStrength = AmbientStrength.SUBTLE
        )
        val design = settings.toDesignPreferences()
        assertFalse(design.ambientAudioReactive)
        assertEquals(AmbientStrength.SUBTLE, design.ambientStrength)
    }

    // ------------------------------ v1.9.2: 既存端末を一度だけアンビエントONにする

    @Test
    fun `まだ移行していない端末は保存がOFFでもアンビエントをONにする`() {
        val saved = DesignPreferences(showMainAmbient = false)
        val migrated = DesignPreferencesStorage.withMainAmbientDefaultOn(saved, migrated = false)
        assertTrue(migrated.showMainAmbient)
    }

    @Test
    fun `移行済みの端末はユーザーの選択（OFF）をそのまま使う`() {
        val saved = DesignPreferences(showMainAmbient = false)
        val migrated = DesignPreferencesStorage.withMainAmbientDefaultOn(saved, migrated = true)
        assertFalse(migrated.showMainAmbient)
    }

    @Test
    fun `保存すると移行済みの印が付く`() {
        val prefs = FakePrefs()
        prefs.write(DesignPreferences(showMainAmbient = false))
        assertTrue(prefs.values.containsKey(DesignPreferencesStorage.KEY_MAIN_AMBIENT_DEFAULT_ON))
        // 印があるので、保存した OFF がそのまま読める
        assertFalse(prefs.read().showMainAmbient)
    }
}
