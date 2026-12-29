package com.umeonigiri.chargescreensaver.data

import com.umeonigiri.chargescreensaver.lyrics.LyricsTiming
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.4.6: 歌詞の詳細設定の保存・読み込み。
 *
 * [LyricsPreferencesStorage] は SharedPreferences に依存しない形で切り出してあるので、
 * キーと値の対応表をそのまま相手に、保存 → 読み込みの往復と壊れた値の扱いを確かめる。
 */
class LyricsPreferencesStorageTest {

    /** 保存された値の入れ物（SharedPreferences の代わり）。 */
    private class FakePrefs {
        val booleans = mutableMapOf<String, Boolean>()
        val strings = mutableMapOf<String, String>()
        val ints = mutableMapOf<String, Int>()

        fun read(): LyricsPreferences = LyricsPreferencesStorage.read(
            getBoolean = { key, default -> booleans[key] ?: default },
            getString = { key -> strings[key] },
            // v1.6.9: 数値の設定（未保存は既定値）
            getInt = { key, default -> ints[key] ?: default }
        )

        fun write(preferences: LyricsPreferences) {
            booleans.putAll(LyricsPreferencesStorage.writeBooleans(preferences))
            strings.putAll(LyricsPreferencesStorage.writeStrings(preferences))
            ints.putAll(LyricsPreferencesStorage.writeInts(preferences))
        }
    }

    @Test
    fun `何も保存されていなければ従来と同じ既定値`() {
        val prefs = FakePrefs().read()
        assertEquals(
            LyricsPreferences(
                showLyrics = true,
                displayMode = LyricsDisplayMode.EXPAND_ON_TAP,
                fontSize = LyricsFontSize.MEDIUM,
                alignment = LyricsAlignment.CENTER,
                boldCurrent = true,
                showInterludeDots = true,
                showAttribution = true
            ),
            prefs
        )
    }

    @Test
    fun `すべての設定が保存と読み込みで往復する`() {
        val saved = LyricsPreferences(
            showLyrics = false,
            displayMode = LyricsDisplayMode.ALWAYS_MULTI,
            fontSize = LyricsFontSize.LARGE,
            alignment = LyricsAlignment.LEFT,
            boldCurrent = false,
            showInterludeDots = false,
            showAttribution = true
        )
        val prefs = FakePrefs().apply { write(saved) }
        assertEquals(saved, prefs.read())
    }

    @Test
    fun `v2_3_17_提供元クレジットの保存値がfalseでも常にtrueになる`() {
        // 古い端末に残った false：書き込むと true で上書きし、読み込んでも true になる。
        val saved = LyricsPreferences(showAttribution = false)
        val prefs = FakePrefs().apply {
            booleans[LyricsPreferencesStorage.KEY_ATTRIBUTION] = false
        }
        assertTrue("読み込みは常に true", prefs.read().showAttribution)
        prefs.write(saved)
        assertEquals(true, prefs.booleans[LyricsPreferencesStorage.KEY_ATTRIBUTION])
        assertTrue(prefs.read().showAttribution)
    }

    @Test
    fun `v1_4_5から更新した端末ではshowLyricsだけ引き継ぎ残りは既定値`() {
        // v1.4.5 までは showLyrics（キー "showLyrics"）しか保存していなかった。
        val prefs = FakePrefs().apply { booleans[LyricsPreferencesStorage.KEY_SHOW] = false }
        val read = prefs.read()
        assertFalse(read.showLyrics)
        assertEquals(LyricsDisplayMode.EXPAND_ON_TAP, read.displayMode)
        assertEquals(LyricsFontSize.MEDIUM, read.fontSize)
        assertEquals(LyricsAlignment.CENTER, read.alignment)
        assertTrue(read.boldCurrent)
        assertTrue(read.showInterludeDots)
        assertTrue(read.showAttribution)
    }

    @Test
    fun `壊れた保存値や知らない値は既定値へ戻す`() {
        val prefs = FakePrefs().apply {
            strings[LyricsPreferencesStorage.KEY_DISPLAY_MODE] = "SOMETHING_ELSE"
            strings[LyricsPreferencesStorage.KEY_FONT_SIZE] = "huge"
            strings[LyricsPreferencesStorage.KEY_ALIGNMENT] = ""
        }
        val read = prefs.read()
        assertEquals(LyricsDisplayMode.EXPAND_ON_TAP, read.displayMode)
        assertEquals(LyricsFontSize.MEDIUM, read.fontSize)
        assertEquals(LyricsAlignment.CENTER, read.alignment)
    }

    @Test
    fun `既定値はv1_4_5までの見た目と同じ`() {
        // 表示モードはタップで前後、文字サイズは標準、配置は中央、太字・ドット・提供元は表示。
        val defaults = AppSettings()
        assertEquals(LyricsDisplayMode.EXPAND_ON_TAP, defaults.lyricsDisplayMode)
        assertEquals(LyricsFontSize.MEDIUM, defaults.lyricsFontSize)
        assertEquals(LyricsAlignment.CENTER, defaults.lyricsAlignment)
        assertTrue(defaults.lyricsBoldCurrent)
        assertTrue(defaults.showInterludeDots)
        assertTrue(defaults.showLyricsAttribution)
        assertTrue(defaults.showLyrics)
    }

    @Test
    fun `AppSettingsと歌詞設定の変換で値が落ちない`() {
        val settings = AppSettings(
            showLyrics = false,
            lyricsDisplayMode = LyricsDisplayMode.SINGLE_LINE,
            lyricsFontSize = LyricsFontSize.SMALL,
            lyricsAlignment = LyricsAlignment.LEFT,
            lyricsBoldCurrent = false,
            showInterludeDots = false,
            showLyricsAttribution = false
        )
        val lyrics = settings.toLyricsPreferences()
        assertFalse(lyrics.showLyrics)
        assertEquals(LyricsDisplayMode.SINGLE_LINE, lyrics.displayMode)
        assertEquals(LyricsFontSize.SMALL, lyrics.fontSize)
        assertEquals(LyricsAlignment.LEFT, lyrics.alignment)
        assertFalse(lyrics.boldCurrent)
        assertFalse(lyrics.showInterludeDots)
        // v2.3.17: 提供元表記は必須表示のため、古い設定が false でも常に true。
        assertTrue(lyrics.showAttribution)
    }

    @Test
    fun `設定画面に出す日本語ラベルが空でない`() {
        LyricsDisplayMode.entries.forEach { assertTrue(it.label.isNotBlank()); assertTrue(it.description.isNotBlank()) }
        LyricsFontSize.entries.forEach { assertTrue(it.label.isNotBlank()) }
        LyricsAlignment.entries.forEach { assertTrue(it.label.isNotBlank()) }
        assertEquals(3, LyricsDisplayMode.entries.size)
        assertEquals(3, LyricsFontSize.entries.size)
        assertEquals(2, LyricsAlignment.entries.size)
    }

    // ------------------------------------------- v1.4.7 提供元の表示位置

    @Test
    fun `提供元の表示位置は既定で音楽の右上`() {
        assertEquals(LyricsAttributionPosition.MEDIA_TOP_RIGHT, LyricsPreferences().attributionPosition)
        assertEquals(
            LyricsAttributionPosition.MEDIA_TOP_RIGHT,
            AppSettings().lyricsAttributionPosition
        )
        // 何も保存されていなければ既定値
        assertEquals(
            LyricsAttributionPosition.MEDIA_TOP_RIGHT,
            FakePrefs().read().attributionPosition
        )
    }

    @Test
    fun `提供元の表示位置は保存と読み込みで往復する`() {
        LyricsAttributionPosition.entries.forEach { position ->
            val saved = LyricsPreferences(attributionPosition = position)
            val prefs = FakePrefs().apply { write(saved) }
            assertEquals(position, prefs.read().attributionPosition)
        }
    }

    @Test
    fun `壊れた提供元の位置は音楽の右上へ戻す`() {
        val prefs = FakePrefs().apply {
            strings[LyricsPreferencesStorage.KEY_ATTRIBUTION_POSITION] = "BOTTOM_LEFT"
        }
        assertEquals(LyricsAttributionPosition.MEDIA_TOP_RIGHT, prefs.read().attributionPosition)
    }

    @Test
    fun `AppSettingsと歌詞設定の変換で提供元の位置が落ちない`() {
        val settings = AppSettings(lyricsAttributionPosition = LyricsAttributionPosition.LYRICS_TOP_RIGHT)
        assertEquals(
            LyricsAttributionPosition.LYRICS_TOP_RIGHT,
            settings.toLyricsPreferences().attributionPosition
        )
    }

    @Test
    fun `提供元の位置の選択肢は3つでラベルが空でない`() {
        assertEquals(
            listOf("音楽の右上", "歌詞の下", "歌詞の右上"),
            LyricsAttributionPosition.entries.map { it.label }
        )
        LyricsAttributionPosition.entries.forEach {
            assertTrue(it.label.isNotBlank())
            assertTrue(it.description.isNotBlank())
        }
    }

    // ------------------------------------------- v1.6.9 歌詞のタイミング調整

    @Test
    fun `v2_5_18の歌詞のタイミング調整の既定は0秒（標準）`() {
        assertEquals(0, LyricsPreferences().timingOffsetMs)
        assertEquals(0, AppSettings().lyricsTimingOffsetMs)
        assertEquals(0, FakePrefs().read().timingOffsetMs)
        assertEquals(LyricsTiming.DEFAULT_OFFSET_MS, LyricsPreferences().timingOffsetMs)
    }

    @Test
    fun `v2_5_18_旧既定値200の保存値は未移行なら0へ読み替え、移行済みならそのまま`() {
        // 未移行（目印なし）で保存値が 200 → 0
        val legacy = FakePrefs().apply { ints[LyricsPreferencesStorage.KEY_TIMING_OFFSET_MS] = 200 }
        assertEquals(0, legacy.read().timingOffsetMs)
        // 手動で合わせた 350 は未移行でもそのまま
        val custom = FakePrefs().apply { ints[LyricsPreferencesStorage.KEY_TIMING_OFFSET_MS] = 350 }
        assertEquals(350, custom.read().timingOffsetMs)
        // 保存（write）すると移行済みの目印が付き、200 も手動の値として往復する
        val saved = FakePrefs().apply { write(LyricsPreferences(timingOffsetMs = 200)) }
        assertEquals(true, saved.booleans[LyricsPreferencesStorage.KEY_TIMING_DEFAULT_ZERO_MIGRATED])
        assertEquals(200, saved.read().timingOffsetMs)
    }

    @Test
    fun `歌詞のタイミング調整は保存と読み込みで往復する`() {
        var ms = LyricsTiming.MIN_OFFSET_MS
        while (ms <= LyricsTiming.MAX_OFFSET_MS) {
            val saved = LyricsPreferences(timingOffsetMs = ms)
            val prefs = FakePrefs().apply { write(saved) }
            assertEquals(ms, prefs.read().timingOffsetMs)
            ms += LyricsTiming.STEP_MS
        }
    }

    @Test
    fun `壊れた歌詞のタイミング調整は丸めて読み出す`() {
        // 範囲外・刻みから外れた保存値（古い版や手で書き換えられた値）
        FakePrefs().apply { ints[LyricsPreferencesStorage.KEY_TIMING_OFFSET_MS] = 9_999 }
            .read()
            .let { assertEquals(LyricsTiming.MAX_OFFSET_MS, it.timingOffsetMs) }
        FakePrefs().apply { ints[LyricsPreferencesStorage.KEY_TIMING_OFFSET_MS] = -9_999 }
            .read()
            .let { assertEquals(LyricsTiming.MIN_OFFSET_MS, it.timingOffsetMs) }
        // v2.5.18: 未移行の 212 は 200 に丸めたうえで旧既定値とみなし 0 へ。移行済みなら丸めた 200。
        FakePrefs().apply { ints[LyricsPreferencesStorage.KEY_TIMING_OFFSET_MS] = 212 }
            .read()
            .let { assertEquals(0, it.timingOffsetMs) }
        FakePrefs().apply {
            booleans[LyricsPreferencesStorage.KEY_TIMING_DEFAULT_ZERO_MIGRATED] = true
            ints[LyricsPreferencesStorage.KEY_TIMING_OFFSET_MS] = 212
        }.read().let { assertEquals(200, it.timingOffsetMs) }
        // 保存するときも丸める（画面の表示と保存値が食い違わない）
        FakePrefs().apply { write(LyricsPreferences(timingOffsetMs = 237)) }
            .let { assertEquals(250, it.read().timingOffsetMs) }
    }

    @Test
    fun `AppSettingsと歌詞設定の変換で歌詞のタイミング調整が落ちない`() {
        val settings = AppSettings(lyricsTimingOffsetMs = -350)
        assertEquals(-350, settings.toLyricsPreferences().timingOffsetMs)
    }
}
