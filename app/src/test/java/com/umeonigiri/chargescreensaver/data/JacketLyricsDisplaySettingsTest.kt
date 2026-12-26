package com.umeonigiri.chargescreensaver.data

import com.umeonigiri.chargescreensaver.lyrics.LyricsTiming
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.3.15: ジャケット拡大中（曲タブ）の歌詞表示スタイル設定。
 *
 * 依頼：
 *  - 「縦画面でもジャケット拡大中に歌詞拡大モードと同じような歌詞表示にしよう」
 *  - 「ジャケット拡大中の歌詞表示はそれぞれの設定で変更できるようにもして」
 *
 * 確かめること：
 *  - 既定値は縦・横とも複数行（歌詞拡大モード風）。
 *  - 縦画面と横画面は独立して保存・読み込みされる。
 *  - 未保存・壊れた値は既定（複数行）に戻る。
 *  - レイアウト別設定（LayoutDetailSettings）の JSON 往復と、描画用 AppSettings への反映
 *    （withLayoutVisibility）・既存設定からの移行・レイアウトコピーでも値が落ちない。
 */
class JacketLyricsDisplaySettingsTest {

    private class FakePrefs {
        val strings = mutableMapOf<String, String>()

        fun read(): LyricsPreferences = LyricsPreferencesStorage.read(
            getBoolean = { _, default -> default },
            getString = { key -> strings[key] },
            getInt = { _, default -> default }
        )

        fun write(preferences: LyricsPreferences) {
            strings.putAll(LyricsPreferencesStorage.writeStrings(preferences))
        }
    }

    // ------------------------------------------------- 既定値

    @Test
    fun `既定は縦も横も複数行で歌詞拡大モード風`() {
        assertEquals(JacketLyricsDisplay.MULTI_LINE, JacketLyricsDisplay.DEFAULT)
        val settings = AppSettings()
        assertEquals(JacketLyricsDisplay.MULTI_LINE, settings.portraitJacketLyricsDisplay)
        assertEquals(JacketLyricsDisplay.MULTI_LINE, settings.landscapeJacketLyricsDisplay)

        val lyrics = LyricsPreferences()
        assertEquals(JacketLyricsDisplay.MULTI_LINE, lyrics.portraitJacketLyricsDisplay)
        assertEquals(JacketLyricsDisplay.MULTI_LINE, lyrics.landscapeJacketLyricsDisplay)

        val detail = LayoutDetailSettings()
        assertEquals(JacketLyricsDisplay.MULTI_LINE, detail.portraitJacketLyricsDisplay)
        assertEquals(JacketLyricsDisplay.MULTI_LINE, detail.landscapeJacketLyricsDisplay)
    }

    @Test
    fun `選択肢は複数行と1行の2つでラベルと説明が空でない`() {
        assertEquals(
            listOf(JacketLyricsDisplay.MULTI_LINE, JacketLyricsDisplay.SINGLE_LINE),
            JacketLyricsDisplay.entries
        )
        assertEquals(listOf("複数行", "1行"), JacketLyricsDisplay.entries.map { it.label })
        JacketLyricsDisplay.entries.forEach {
            assertTrue(it.label.isNotBlank())
            assertTrue(it.description.isNotBlank())
        }
    }

    // ------------------------------------------------- SharedPreferences（歌詞設定）

    @Test
    fun `何も保存されていなければ縦も横も複数行`() {
        val prefs = FakePrefs().read()
        assertEquals(JacketLyricsDisplay.MULTI_LINE, prefs.portraitJacketLyricsDisplay)
        assertEquals(JacketLyricsDisplay.MULTI_LINE, prefs.landscapeJacketLyricsDisplay)
    }

    @Test
    fun `縦と横は独立して保存と読み込みで往復する`() {
        val saved = LyricsPreferences(
            portraitJacketLyricsDisplay = JacketLyricsDisplay.SINGLE_LINE,
            landscapeJacketLyricsDisplay = JacketLyricsDisplay.MULTI_LINE
        )
        val prefs = FakePrefs().apply { write(saved) }
        assertEquals(saved, prefs.read())
        assertEquals(JacketLyricsDisplay.SINGLE_LINE, prefs.read().portraitJacketLyricsDisplay)
        assertEquals(JacketLyricsDisplay.MULTI_LINE, prefs.read().landscapeJacketLyricsDisplay)

        // 逆も同じ（横だけ1行、縦は複数行のまま）
        val reversed = FakePrefs().apply {
            write(
                LyricsPreferences(
                    portraitJacketLyricsDisplay = JacketLyricsDisplay.MULTI_LINE,
                    landscapeJacketLyricsDisplay = JacketLyricsDisplay.SINGLE_LINE
                )
            )
        }
        assertEquals(JacketLyricsDisplay.MULTI_LINE, reversed.read().portraitJacketLyricsDisplay)
        assertEquals(JacketLyricsDisplay.SINGLE_LINE, reversed.read().landscapeJacketLyricsDisplay)
    }

    @Test
    fun `壊れた保存値や空の値は既定の複数行へ戻す`() {
        // 縦だけ壊す → 縦は既定へ、横は保存値を保つ
        val prefs = FakePrefs().apply {
            strings[LyricsPreferencesStorage.KEY_PORTRAIT_JACKET_LYRICS] = "SOMETHING_ELSE"
            strings[LyricsPreferencesStorage.KEY_LANDSCAPE_JACKET_LYRICS] =
                JacketLyricsDisplay.SINGLE_LINE.name
        }
        val read = prefs.read()
        assertEquals(JacketLyricsDisplay.MULTI_LINE, read.portraitJacketLyricsDisplay)
        assertEquals(JacketLyricsDisplay.SINGLE_LINE, read.landscapeJacketLyricsDisplay)

        val empty = FakePrefs().apply {
            strings[LyricsPreferencesStorage.KEY_PORTRAIT_JACKET_LYRICS] = ""
            strings[LyricsPreferencesStorage.KEY_LANDSCAPE_JACKET_LYRICS] = ""
        }
        assertEquals(JacketLyricsDisplay.MULTI_LINE, empty.read().portraitJacketLyricsDisplay)
        assertEquals(JacketLyricsDisplay.MULTI_LINE, empty.read().landscapeJacketLyricsDisplay)
    }

    @Test
    fun `AppSettingsと歌詞設定の変換で縦横の値が落ちない`() {
        val settings = AppSettings(
            portraitJacketLyricsDisplay = JacketLyricsDisplay.SINGLE_LINE,
            landscapeJacketLyricsDisplay = JacketLyricsDisplay.MULTI_LINE
        )
        val lyrics = settings.toLyricsPreferences()
        assertEquals(JacketLyricsDisplay.SINGLE_LINE, lyrics.portraitJacketLyricsDisplay)
        assertEquals(JacketLyricsDisplay.MULTI_LINE, lyrics.landscapeJacketLyricsDisplay)
        assertNotEquals(
            lyrics.portraitJacketLyricsDisplay,
            lyrics.landscapeJacketLyricsDisplay
        )
    }

    // ------------------------------------------------- レイアウト別設定（LayoutDetailSettings）

    @Test
    fun `レイアウト別設定はJSONで縦横を独立に往復する`() {
        val detail = LayoutDetailSettings(
            portraitJacketLyricsDisplay = JacketLyricsDisplay.SINGLE_LINE,
            landscapeJacketLyricsDisplay = JacketLyricsDisplay.MULTI_LINE
        )
        val json = LayoutDetailCodec.encode(detail)
        assertEquals("SINGLE_LINE", json.getString("portraitJacketLyricsDisplay"))
        assertEquals("MULTI_LINE", json.getString("landscapeJacketLyricsDisplay"))

        val decoded = LayoutDetailCodec.decode(JSONObject(json.toString()))
        assertEquals(JacketLyricsDisplay.SINGLE_LINE, decoded.portraitJacketLyricsDisplay)
        assertEquals(JacketLyricsDisplay.MULTI_LINE, decoded.landscapeJacketLyricsDisplay)
    }

    @Test
    fun `レイアウト別設定の古いJSONやnullは既定の複数行で読む`() {
        // キー自体が無い旧データ
        val old = LayoutDetailCodec.decode(JSONObject().put("version", 2))
        assertEquals(JacketLyricsDisplay.MULTI_LINE, old.portraitJacketLyricsDisplay)
        assertEquals(JacketLyricsDisplay.MULTI_LINE, old.landscapeJacketLyricsDisplay)

        // 壊れた値
        val broken = LayoutDetailCodec.decode(
            JSONObject()
                .put("portraitJacketLyricsDisplay", "BROKEN")
                .put("landscapeJacketLyricsDisplay", "BROKEN")
        )
        assertEquals(JacketLyricsDisplay.MULTI_LINE, broken.portraitJacketLyricsDisplay)
        assertEquals(JacketLyricsDisplay.MULTI_LINE, broken.landscapeJacketLyricsDisplay)

        assertEquals(LayoutDetailSettings(), LayoutDetailCodec.decode(null))
    }

    @Test
    fun `描画用のAppSettingsへレイアウト別の縦横設定が反映される`() {
        val layout = LayoutDefinition(
            id = "test",
            name = "テスト",
            kind = LayoutEntryKind.SAVED,
            config = LayoutConfig(),
            detail = LayoutDetailSettings(
                portraitJacketLyricsDisplay = JacketLyricsDisplay.SINGLE_LINE,
                landscapeJacketLyricsDisplay = JacketLyricsDisplay.MULTI_LINE
            )
        )
        val applied = AppSettings().withLayoutVisibility(layout)
        assertEquals(JacketLyricsDisplay.SINGLE_LINE, applied.portraitJacketLyricsDisplay)
        assertEquals(JacketLyricsDisplay.MULTI_LINE, applied.landscapeJacketLyricsDisplay)
    }

    @Test
    fun `旧共通設定からの移行でも縦横の値が引き継がれる`() {
        val legacy = AppSettings(
            portraitJacketLyricsDisplay = JacketLyricsDisplay.SINGLE_LINE,
            landscapeJacketLyricsDisplay = JacketLyricsDisplay.SINGLE_LINE
        )
        val migrated = LayoutDetailSettings.fromLegacy(legacy)
        assertEquals(JacketLyricsDisplay.SINGLE_LINE, migrated.portraitJacketLyricsDisplay)
        assertEquals(JacketLyricsDisplay.SINGLE_LINE, migrated.landscapeJacketLyricsDisplay)
    }

    @Test
    fun `レイアウトのコピーで歌詞スタイルと一緒に縦横のジャケット歌詞設定もコピーされる`() {
        val source = LayoutDefinition(
            id = "src",
            name = "コピー元",
            kind = LayoutEntryKind.SAVED,
            config = LayoutConfig(),
            detail = LayoutDetailSettings(
                portraitJacketLyricsDisplay = JacketLyricsDisplay.SINGLE_LINE,
                landscapeJacketLyricsDisplay = JacketLyricsDisplay.SINGLE_LINE
            )
        )
        val target = LayoutDefinition(
            id = "dst",
            name = "コピー先",
            kind = LayoutEntryKind.SAVED,
            config = LayoutConfig(),
            detail = LayoutDetailSettings()
        )
        val copied = LayoutCopyItems.applyTo(
            source = source,
            target = target,
            items = setOf(LayoutCopyItem.LYRICS_STYLE),
            allowConfig = false
        )
        assertEquals(JacketLyricsDisplay.SINGLE_LINE, copied.detail.portraitJacketLyricsDisplay)
        assertEquals(JacketLyricsDisplay.SINGLE_LINE, copied.detail.landscapeJacketLyricsDisplay)

        // 歌詞提供元・タイミング調整だけのコピーでは変わらない
        val untouched = LayoutCopyItems.applyTo(
            source = source,
            target = target,
            items = setOf(LayoutCopyItem.LYRICS_SOURCE),
            allowConfig = false
        )
        assertEquals(JacketLyricsDisplay.MULTI_LINE, untouched.detail.portraitJacketLyricsDisplay)
        assertEquals(JacketLyricsDisplay.MULTI_LINE, untouched.detail.landscapeJacketLyricsDisplay)
    }

    @Test
    fun `タイミング調整の既定値は従来のまま`() {
        // 既存の歌詞設定に触れていないことの確認（回帰）
        assertEquals(LyricsTiming.DEFAULT_OFFSET_MS, AppSettings().lyricsTimingOffsetMs)
    }
}
