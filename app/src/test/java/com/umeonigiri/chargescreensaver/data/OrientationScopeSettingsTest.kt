package com.umeonigiri.chargescreensaver.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.5.24: レイアウトごとの「両方｜縦画面｜横画面」スコープと、向き別の上書き設定のテスト。
 *
 * 依頼：「昔作ってた本番と疑似、両方みたいに各レイアウトそれぞれで縦画面と横画面で
 * 別の設定をできるようにしたい」「バッテリーカードの配置もその仕組みに統合」。
 */
class OrientationScopeSettingsTest {

    private fun baseLayout(): LayoutDefinition = LayoutDefinition(
        id = "saved-test",
        name = "テスト用",
        kind = LayoutEntryKind.SAVED,
        config = LayoutConfig(preset = LayoutPreset.CUSTOM, freePlacement = true),
        visibility = LayoutVisibility(),
        appearance = LayoutAppearance(),
        detail = LayoutDetailSettings()
    )

    @Test
    fun `両方スコープの変更は共有設定へ入り縦画面と横画面の両方に効く`() {
        val before = baseLayout()
        val after = before.updateVisibilityScoped(OrientationScope.BOTH) { it.copy(showClock = false) }

        assertEquals(false, after.visibility.showClock)
        assertNull(after.portraitOverrides.visibility)
        assertNull(after.landscapeOverrides.visibility)
        assertEquals(false, after.effectiveVisibility(false).showClock)
        assertEquals(false, after.effectiveVisibility(true).showClock)
    }

    @Test
    fun `縦画面スコープの変更は縦画面だけに効き共有設定と横画面は変わらない`() {
        val before = baseLayout()
        val after = before.updateVisibilityScoped(OrientationScope.PORTRAIT) { it.copy(showLyrics = false) }

        assertEquals(true, after.visibility.showLyrics)
        assertNotNull(after.portraitOverrides.visibility)
        assertEquals(false, after.effectiveVisibility(false).showLyrics)
        assertEquals(true, after.effectiveVisibility(true).showLyrics)
        assertNull(after.landscapeOverrides.visibility)
    }

    @Test
    fun `横画面スコープの変更は横画面だけに効く`() {
        val after = baseLayout().updateVisibilityScoped(OrientationScope.LANDSCAPE) {
            it.copy(showBattery = false)
        }

        assertEquals(true, after.visibility.showBattery)
        assertEquals(true, after.effectiveVisibility(false).showBattery)
        assertEquals(false, after.effectiveVisibility(true).showBattery)
    }

    @Test
    fun `縦横で別々にした後に両方スコープで変えると両方へ反映され個別の違いは残る`() {
        val scoped = baseLayout()
            .updateVisibilityScoped(OrientationScope.PORTRAIT) { it.copy(showLyrics = false) }
            .updateVisibilityScoped(OrientationScope.LANDSCAPE) { it.copy(showNewsCards = false) }
        val both = scoped.updateVisibilityScoped(OrientationScope.BOTH) { it.copy(showClock = false) }

        // 両方へ反映された項目
        assertEquals(false, both.effectiveVisibility(false).showClock)
        assertEquals(false, both.effectiveVisibility(true).showClock)
        // 個別に変えた項目の違いは残る
        assertEquals(false, both.effectiveVisibility(false).showLyrics)
        assertEquals(true, both.effectiveVisibility(true).showLyrics)
        assertEquals(true, both.effectiveVisibility(false).showNewsCards)
        assertEquals(false, both.effectiveVisibility(true).showNewsCards)
    }

    @Test
    fun `バッテリーカードの配置は縦横で別々に設定でき両方スコープなら両方に効く`() {
        val splitLandscape = baseLayout().updateVisibilityScoped(OrientationScope.LANDSCAPE) {
            it.copy(chargingLayoutMode = ChargingLayoutMode.LEGACY_SPLIT)
        }
        // 共有設定は既定のまとめて表示のまま、横画面だけ分けて表示
        assertEquals(ChargingLayoutMode.COMBINED, splitLandscape.visibility.chargingLayoutMode)
        assertEquals(ChargingLayoutMode.COMBINED, splitLandscape.effectiveVisibility(false).chargingLayoutMode)
        assertEquals(ChargingLayoutMode.LEGACY_SPLIT, splitLandscape.effectiveVisibility(true).chargingLayoutMode)

        // 描画用の AppSettings へも向きごとに反映される
        val portrait = AppSettings().withLayoutVisibility(splitLandscape, landscape = false)
        val landscape = AppSettings().withLayoutVisibility(splitLandscape, landscape = true)
        assertEquals(ChargingLayoutMode.COMBINED, portrait.chargingLayoutMode)
        assertEquals(ChargingLayoutMode.LEGACY_SPLIT, landscape.chargingLayoutMode)

        // 両方スコープで「分けて表示」にすると縦画面も横画面も分けて表示になる
        val bothSplit = splitLandscape.updateVisibilityScoped(OrientationScope.BOTH) {
            it.copy(chargingLayoutMode = ChargingLayoutMode.LEGACY_SPLIT)
        }
        assertEquals(ChargingLayoutMode.LEGACY_SPLIT, bothSplit.effectiveVisibility(false).chargingLayoutMode)
        assertEquals(ChargingLayoutMode.LEGACY_SPLIT, bothSplit.effectiveVisibility(true).chargingLayoutMode)
        assertEquals(ChargingLayoutMode.LEGACY_SPLIT, bothSplit.visibility.chargingLayoutMode)
    }

    @Test
    fun `画面設定と詳細設定も向きごとに分けて更新できる`() {
        val layout = baseLayout()
            .updateAppearanceScoped(OrientationScope.LANDSCAPE) { it.copy(useMaterialYou = false) }
            .updateDetailScoped(OrientationScope.PORTRAIT) { it.copy(use24HourFormat = false) }

        assertEquals(true, layout.appearance.useMaterialYou)
        assertEquals(true, layout.effectiveAppearance(false).useMaterialYou)
        assertEquals(false, layout.effectiveAppearance(true).useMaterialYou)

        assertEquals(true, layout.detail.use24HourFormat)
        assertEquals(false, layout.effectiveDetail(false).use24HourFormat)
        assertEquals(true, layout.effectiveDetail(true).use24HourFormat)

        val settings = AppSettings().withLayoutVisibility(layout, landscape = true)
        assertEquals(true, settings.use24HourFormat)
        assertEquals(false, settings.useMaterialYou)
    }

    @Test
    fun `向き別の上書きとプリセットの上書きは保存と読み込みで保たれる`() {
        val saved = baseLayout()
            .updateVisibilityScoped(OrientationScope.LANDSCAPE) {
                it.copy(chargingLayoutMode = ChargingLayoutMode.LEGACY_SPLIT, showClock = false)
            }
            .updateDetailScoped(OrientationScope.PORTRAIT) { it.copy(use24HourFormat = false) }
            .updateAppearanceScoped(OrientationScope.PORTRAIT) { it.copy(useMaterialYou = false) }

        val library = LayoutLibrary(
            savedLayouts = listOf(saved),
            presetOverrides = mapOf(
                LayoutPreset.MUSIC to LayoutPresetOverride(
                    visibility = LayoutVisibility.defaultsForPreset(LayoutPreset.MUSIC),
                    portraitOverrides = LayoutOrientationOverrides(
                        visibility = LayoutVisibility.defaultsForPreset(LayoutPreset.MUSIC)
                            .copy(chargingLayoutMode = ChargingLayoutMode.LEGACY_SPLIT)
                    ),
                    updatedAt = 123L
                )
            )
        )
        val decoded = LayoutLibraryCodec.decode(LayoutLibraryCodec.encode(library))
        assertNotNull(decoded)
        val restored = decoded!!.findSaved("saved-test")
        assertNotNull(restored)
        assertEquals(ChargingLayoutMode.COMBINED, restored!!.visibility.chargingLayoutMode)
        assertEquals(ChargingLayoutMode.LEGACY_SPLIT, restored.effectiveVisibility(true).chargingLayoutMode)
        assertEquals(false, restored.effectiveVisibility(true).showClock)
        assertEquals(true, restored.effectiveVisibility(false).showClock)
        assertEquals(false, restored.effectiveDetail(false).use24HourFormat)
        assertEquals(true, restored.effectiveDetail(true).use24HourFormat)
        assertEquals(false, restored.effectiveAppearance(false).useMaterialYou)
        assertEquals(true, restored.effectiveAppearance(true).useMaterialYou)

        val restoredPreset = decoded.find(LayoutLibrary.builtInId(LayoutPreset.MUSIC))
        assertNotNull(restoredPreset)
        assertEquals(
            ChargingLayoutMode.LEGACY_SPLIT,
            restoredPreset!!.effectiveVisibility(false).chargingLayoutMode
        )
        assertEquals(
            ChargingLayoutMode.COMBINED,
            restoredPreset.effectiveVisibility(true).chargingLayoutMode
        )
    }

    @Test
    fun `向き別の上書きが無い旧データは両方とも共有設定を使う`() {
        val root = JSONObject().apply {
            put("version", 5)
            put("savedLayouts", org.json.JSONArray().apply {
                put(JSONObject().apply {
                    put("id", "saved-old")
                    put("name", "旧レイアウト")
                    put("basePreset", LayoutPreset.CUSTOM.name)
                    put("config", JSONObject().put("preset", LayoutPreset.CUSTOM.name))
                    put(
                        "visibility",
                        JSONObject().apply {
                            put("showClock", false)
                            put("chargingLayoutMode", ChargingLayoutMode.LEGACY_SPLIT.name)
                        }
                    )
                })
            })
        }
        val decoded = LayoutLibraryCodec.decode(root.toString())
        assertNotNull(decoded)
        val old = decoded!!.findSaved("saved-old")
        assertNotNull(old)
        assertTrue(old!!.portraitOverrides.isEmpty)
        assertTrue(old.landscapeOverrides.isEmpty)
        assertEquals(false, old.effectiveVisibility(false).showClock)
        assertEquals(false, old.effectiveVisibility(true).showClock)
        assertEquals(ChargingLayoutMode.LEGACY_SPLIT, old.effectiveVisibility(false).chargingLayoutMode)
        assertEquals(ChargingLayoutMode.LEGACY_SPLIT, old.effectiveVisibility(true).chargingLayoutMode)
    }

    @Test
    fun `充電カードの文言にv1_x表記が残っていない`() {
        assertEquals("まとめて表示", ChargingLayoutMode.COMBINED.label)
        assertEquals("分けて表示", ChargingLayoutMode.LEGACY_SPLIT.label)
        ChargingLayoutMode.entries.forEach { mode ->
            assertTrue(!mode.label.contains("v1.x"))
            assertTrue(!mode.description.contains("v1.x"))
        }
    }
}
