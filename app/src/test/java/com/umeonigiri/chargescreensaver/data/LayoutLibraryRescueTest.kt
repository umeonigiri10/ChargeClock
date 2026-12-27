package com.umeonigiri.chargescreensaver.data

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.3.18 🟡-3: レイアウトライブラリ JSON 破損時の要素単位救済のテスト。
 *
 * 1件の保存済みレイアウトが壊れていても他のレイアウトは読み込まれ、
 * 壊れた件数が [LayoutLibraryCodec.Decoded.droppedSavedCount] に数えられる。
 * 全体が JSON として壊れている場合は null を返し、呼び出し側が退避してから既定値で起動できる。
 */
class LayoutLibraryRescueTest {

    private fun validEntry(id: String, name: String): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("basePreset", LayoutPreset.CUSTOM.name)
        put("createdAt", 1_000L)
        put("updatedAt", 2_000L)
        put("config", JSONObject().put("preset", LayoutPreset.CUSTOM.name))
        put("visibility", JSONObject())
        put("appearance", JSONObject())
        put("detail", JSONObject())
    }

    @Test
    fun `壊れた1件をスキップして残りの保存済みレイアウトを救う`() {
        val root = JSONObject().apply {
            put("version", 5)
            put(
                "savedLayouts",
                JSONArray().apply {
                    put(validEntry("saved-1", "朝用"))
                    // 文字列などオブジェクトでない破損要素
                    put("broken-entry")
                    put(validEntry("saved-2", "夜用"))
                }
            )
        }
        val decoded = LayoutLibraryCodec.decodeDetailed(root.toString())
        assertNotNull(decoded)
        assertEquals(listOf("朝用", "夜用"), decoded!!.library.savedLayouts.map { it.name })
        assertEquals(1, decoded.droppedSavedCount)
    }

    @Test
    fun `configが欠けた要素もスキップして他を残す`() {
        val broken = JSONObject().apply {
            put("id", "saved-broken")
            put("name", "壊れた設定")
            // config が無い
        }
        val root = JSONObject().apply {
            put("savedLayouts", JSONArray().apply {
                put(validEntry("saved-1", "残る"))
                put(broken)
            })
        }
        val decoded = LayoutLibraryCodec.decodeDetailed(root.toString())
        assertNotNull(decoded)
        assertEquals(listOf("残る"), decoded!!.library.savedLayouts.map { it.name })
        // 意図したスキップ（config なし）は「破損」としては数えない
        assertEquals(0, decoded.droppedSavedCount)
    }

    @Test
    fun `壊れたオーバーライド1件でも他のプリセットの設定は残す`() {
        val override = JSONObject().apply {
            put("visibility", JSONObject().put("showClock", false))
            put("updatedAt", 10L)
        }
        val root = JSONObject().apply {
            put("savedLayouts", JSONArray())
            put("presetOverrides", JSONObject().apply {
                put("DASHBOARD", override)
            })
        }
        val decoded = LayoutLibraryCodec.decodeDetailed(root.toString())
        assertNotNull(decoded)
        assertEquals(false, decoded!!.library.presetOverrides[LayoutPreset.DASHBOARD]?.visibility?.showClock)
    }

    @Test
    fun `全体がJSONとして壊れていればnullを返す`() {
        assertNull(LayoutLibraryCodec.decodeDetailed("{not valid json"))
        assertNull(LayoutLibraryCodec.decodeDetailed(""))
        assertNull(LayoutLibraryCodec.decodeDetailed(null))
    }

    @Test
    fun `正常なライブラリは欠落も破損も報告しない`() {
        val library = LayoutLibrary(
            savedLayouts = listOf(
                LayoutDefinition(
                    id = "saved-1",
                    name = "お気に入り",
                    kind = LayoutEntryKind.SAVED,
                    config = LayoutConfig(preset = LayoutPreset.CUSTOM),
                    basePreset = LayoutPreset.CUSTOM
                )
            )
        )
        val encoded = LayoutLibraryCodec.encode(library)
        val decoded = LayoutLibraryCodec.decodeDetailed(encoded)
        assertNotNull(decoded)
        assertEquals(1, decoded!!.library.savedLayouts.size)
        assertEquals("お気に入り", decoded.library.savedLayouts.single().name)
        assertEquals(0, decoded.droppedSavedCount)
        assertTrue(decoded.missingAppearanceIds.isEmpty())
    }
}
