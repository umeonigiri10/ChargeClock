package com.umeonigiri.chargescreensaver.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.5.29: ジャケット色ベースの既定化と、レイアウト設定（appearance）→設定画面全体テーマの同期のテスト。
 *
 * 依頼：公開版 ChargeClock v1.0.0 で「ジャケット色ベース」にしても設定画面・at Music の
 * テーマ色が壁紙ベースのまま変わらない→修正し、初期値もジャケット色ベースにする。
 */
class SettingsThemeSyncTest {

    private val midnight = 0
    private val noon = 12 * 60

    private fun savedLayout(
        id: String,
        appearance: LayoutAppearance = LayoutAppearance()
    ): LayoutDefinition = LayoutDefinition(
        id = id,
        name = "保存済み $id",
        kind = LayoutEntryKind.SAVED,
        config = LayoutConfig(preset = LayoutPreset.CUSTOM, freePlacement = true),
        appearance = appearance
    )

    // --------------------------------------------------------------- 既定値

    @Test
    fun `Material Youのベースカラーの既定はジャケット色ベース`() {
        assertEquals(MaterialYouSource.ALBUM_ART, LayoutAppearance().materialYouSource)
        assertEquals(MaterialYouSource.ALBUM_ART, AppSettings().materialYouSource)
        assertEquals(MaterialYouSource.ALBUM_ART, DesignPreferences().materialYouSource)
    }

    @Test
    fun `未保存のカラーソースはジャケット色ベースを読む`() {
        val read = DesignPreferencesStorage.read(
            getBoolean = { _, default -> default },
            getString = { null }
        )
        assertEquals(MaterialYouSource.ALBUM_ART, read.materialYouSource)
    }

    @Test
    fun `レイアウトJSONにmaterialYouSourceが無い旧データもジャケット色ベースになる`() {
        val appearance = LayoutLibraryCodec.decodeAppearance(null)
        assertEquals(MaterialYouSource.ALBUM_ART, appearance.materialYouSource)
    }

    @Test
    fun `保存された壁紙ベースの値はそのまま読み戻す`() {
        val read = DesignPreferencesStorage.read(
            getBoolean = { _, default -> default },
            getString = { key -> if (key == DesignPreferencesStorage.KEY_MATERIAL_YOU_SOURCE) "WALLPAPER" else null }
        )
        assertEquals(MaterialYouSource.WALLPAPER, read.materialYouSource)
    }

    // ------------------------------------------------- レイアウト→設定画面テーマ

    @Test
    fun `新規インストールの既定レイアウトでは設定画面テーマはジャケット色ベース`() {
        val theme = AppSettings().withActiveLayoutAppearance(
            profile = SettingsProfile.REAL_SCREENSAVER,
            library = LayoutLibrary(),
            realPlan = ProfileLayoutPlan(),
            pseudoPlan = ProfileLayoutPlan(),
            minuteOfDay = midnight
        )
        assertTrue(theme.useMaterialYou)
        assertEquals(MaterialYouSource.ALBUM_ART, theme.materialYouSource)
    }

    @Test
    fun `レイアウトのカラーソースを壁紙ベースへ保存すると設定画面テーマも即変わる`() {
        val wall = LayoutLibrary().withPresetOverride(
            preset = LayoutPreset.DASHBOARD,
            visibility = LayoutVisibility.defaultsForPreset(LayoutPreset.DASHBOARD),
            appearance = LayoutAppearance(materialYouSource = MaterialYouSource.WALLPAPER),
            detail = LayoutDetailSettings(),
            updatedAt = 1L
        )
        val wallTheme = AppSettings().withActiveLayoutAppearance(
            profile = SettingsProfile.REAL_SCREENSAVER,
            library = wall,
            realPlan = ProfileLayoutPlan(),
            pseudoPlan = ProfileLayoutPlan(),
            minuteOfDay = midnight
        )
        assertEquals(MaterialYouSource.WALLPAPER, wallTheme.materialYouSource)

        // ジャケット色ベース（既定値）へ戻して保存すると、保存済みのテーマもジャケット色ベースへ戻る
        val album = wall.withPresetOverride(
            preset = LayoutPreset.DASHBOARD,
            visibility = LayoutVisibility.defaultsForPreset(LayoutPreset.DASHBOARD),
            appearance = LayoutAppearance(materialYouSource = MaterialYouSource.ALBUM_ART),
            detail = LayoutDetailSettings(),
            updatedAt = 2L
        )
        val albumTheme = AppSettings().withActiveLayoutAppearance(
            profile = SettingsProfile.REAL_SCREENSAVER,
            library = album,
            realPlan = ProfileLayoutPlan(),
            pseudoPlan = ProfileLayoutPlan(),
            minuteOfDay = midnight
        )
        assertEquals(MaterialYouSource.ALBUM_ART, albumTheme.materialYouSource)
    }

    @Test
    fun `レイアウトのMaterial YouをOFFにすると設定画面テーマもモノクロ設定になる`() {
        val mono = LayoutLibrary().withPresetOverride(
            preset = LayoutPreset.DASHBOARD,
            visibility = LayoutVisibility.defaultsForPreset(LayoutPreset.DASHBOARD),
            appearance = LayoutAppearance(useMaterialYou = false),
            detail = LayoutDetailSettings(),
            updatedAt = 1L
        )
        val theme = AppSettings().withActiveLayoutAppearance(
            profile = SettingsProfile.REAL_SCREENSAVER,
            library = mono,
            realPlan = ProfileLayoutPlan(),
            pseudoPlan = ProfileLayoutPlan(),
            minuteOfDay = midnight
        )
        assertFalse(theme.useMaterialYou)
    }

    @Test
    fun `デフォルトのレイアウトを選び直すとテーマもそのレイアウトの設定になる`() {
        val library = LayoutLibrary(
            savedLayouts = listOf(
                savedLayout(
                    id = "saved_wall",
                    appearance = LayoutAppearance(materialYouSource = MaterialYouSource.WALLPAPER)
                )
            )
        )
        val withSavedDefault = ProfileLayoutPlan(defaultLayoutId = "saved_wall")
        val theme = AppSettings().withActiveLayoutAppearance(
            profile = SettingsProfile.REAL_SCREENSAVER,
            library = library,
            realPlan = withSavedDefault,
            pseudoPlan = ProfileLayoutPlan(),
            minuteOfDay = midnight
        )
        assertEquals(MaterialYouSource.WALLPAPER, theme.materialYouSource)

        // 既定のレイアウトを Dashboard へ戻すと既定のジャケット色ベースへ戻る
        val back = AppSettings().withActiveLayoutAppearance(
            profile = SettingsProfile.REAL_SCREENSAVER,
            library = library,
            realPlan = ProfileLayoutPlan(),
            pseudoPlan = ProfileLayoutPlan(),
            minuteOfDay = midnight
        )
        assertEquals(MaterialYouSource.ALBUM_ART, back.materialYouSource)
    }

    @Test
    fun `疑似プロファイルで編集中は疑似プランのアクティブなレイアウトに従う`() {
        val library = LayoutLibrary(
            savedLayouts = listOf(
                savedLayout(
                    id = "saved_pseudo_wall",
                    appearance = LayoutAppearance(materialYouSource = MaterialYouSource.WALLPAPER)
                )
            )
        )
        val pseudoPlan = ProfileLayoutPlan(defaultLayoutId = "saved_pseudo_wall")
        val realTheme = AppSettings().withActiveLayoutAppearance(
            profile = SettingsProfile.REAL_SCREENSAVER,
            library = library,
            realPlan = ProfileLayoutPlan(),
            pseudoPlan = pseudoPlan,
            minuteOfDay = midnight
        )
        val pseudoTheme = AppSettings().withActiveLayoutAppearance(
            profile = SettingsProfile.PSEUDO_SCREENSAVER,
            library = library,
            realPlan = ProfileLayoutPlan(),
            pseudoPlan = pseudoPlan,
            minuteOfDay = midnight
        )
        assertEquals(MaterialYouSource.ALBUM_ART, realTheme.materialYouSource)
        assertEquals(MaterialYouSource.WALLPAPER, pseudoTheme.materialYouSource)
    }

    @Test
    fun `時間帯で切り替わるレイアウトのappearanceにも追従する`() {
        val library = LayoutLibrary(
            savedLayouts = listOf(
                savedLayout(
                    id = "saved_night_wall",
                    appearance = LayoutAppearance(materialYouSource = MaterialYouSource.WALLPAPER)
                )
            )
        )
        val plan = ProfileLayoutPlan(
            defaultLayoutId = LayoutLibrary.DEFAULT_LAYOUT_ID,
            scheduleEnabled = true,
            bands = listOf(
                LayoutTimeBand(id = "band_night", startMinute = 22 * 60, endMinute = 6 * 60, layoutId = "saved_night_wall")
            )
        )
        val night = AppSettings().withActiveLayoutAppearance(
            profile = SettingsProfile.REAL_SCREENSAVER,
            library = library,
            realPlan = plan,
            pseudoPlan = ProfileLayoutPlan(),
            minuteOfDay = 23 * 60
        )
        val day = AppSettings().withActiveLayoutAppearance(
            profile = SettingsProfile.REAL_SCREENSAVER,
            library = library,
            realPlan = plan,
            pseudoPlan = ProfileLayoutPlan(),
            minuteOfDay = noon
        )
        assertEquals(MaterialYouSource.WALLPAPER, night.materialYouSource)
        assertEquals(MaterialYouSource.ALBUM_ART, day.materialYouSource)
    }

    @Test
    fun `縦画面用の向き別上書きのappearanceが設定画面テーマに使われる`() {
        val definition = savedLayout(
            id = "saved_override",
            appearance = LayoutAppearance(materialYouSource = MaterialYouSource.ALBUM_ART)
        ).updateAppearanceScoped(OrientationScope.PORTRAIT) {
            it.copy(materialYouSource = MaterialYouSource.WALLPAPER)
        }
        val library = LayoutLibrary(savedLayouts = listOf(definition))
        val theme = AppSettings().withActiveLayoutAppearance(
            profile = SettingsProfile.REAL_SCREENSAVER,
            library = library,
            realPlan = ProfileLayoutPlan(defaultLayoutId = "saved_override"),
            pseudoPlan = ProfileLayoutPlan(),
            minuteOfDay = midnight
        )
        assertEquals(MaterialYouSource.WALLPAPER, theme.materialYouSource)
    }
}
