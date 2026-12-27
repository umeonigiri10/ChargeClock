package com.umeonigiri.chargescreensaver.data

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * v2.3.18 の保存データ防御のテスト（Robolectric の実 SharedPreferences を使用）。
 *
 * - 🟡-5: 設定キーの型が壊れていても SettingsRepository.load() が落ちず既定値で起動する
 * - 🟡-3: レイアウトライブラリ JSON が全体破損・一部要素破損したら、元の JSON を退避して起動する
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class V2318RobustnessTest {

    private val context: Context = RuntimeEnvironment.getApplication()

    @Before
    fun clearPrefs() {
        listOf(
            SettingsRepository.PREFS_NAME,
            SettingsRepository.PSEUDO_PREFS_NAME,
            LayoutRepository.PREFS_LAYOUT_LIBRARY,
            LayoutRepository.PREFS_LAYOUT_REAL,
            LayoutRepository.PREFS_LAYOUT_PSEUDO,
            LayoutRepository.PREFS_LAYOUT_BACKUP
        ).forEach { name ->
            context.getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().commit()
        }
    }

    @Test
    fun `設定キーの型が壊れていてもSettingsRepositoryが既定値で起動する`() {
        val prefs = context.getSharedPreferences(SettingsRepository.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString("showClock", "broken-string")   // 本来 Boolean
            .putString("brightness", "broken-string")   // 本来 Float
            .putString("pixelShiftIntervalSec", "not-int") // 本来 Int
            .putBoolean("layoutConfigV2", true)         // 本来 String
            .putString(LyricsPreferencesStorage.KEY_SHOW, "broken-string") // 本来 Boolean（歌詞設定）
            .putString(LyricsPreferencesStorage.KEY_TIMING_OFFSET_MS, "x") // 本来 Int
            .putString("pixelShiftIntervalSec", "not-int")
            .commit()
        val pseudoPrefs = context.getSharedPreferences(SettingsRepository.PSEUDO_PREFS_NAME, Context.MODE_PRIVATE)
        pseudoPrefs.edit()
            .putString(SettingsRepository.KEY_PSEUDO_INITIALIZED, "x") // 本来 Boolean
            .putString("brightness", "broken-string")
            .commit()

        val repository = SettingsRepository(context)
        val real = repository.realSettings.value
        assertEquals(true, real.showClock)
        assertEquals(0.65f, real.brightness, 0.001f)
        assertEquals(120, real.pixelShiftIntervalSec)
        assertTrue(real.showLyrics)
        assertNotNull(repository.pseudoSettings.value)
    }

    @Test
    fun `レイアウトライブラリ全体が破損したら元のJSONを退避して既定値で起動する`() {
        val corrupt = "{this is not valid json"
        val libraryPrefs = context.getSharedPreferences(LayoutRepository.PREFS_LAYOUT_LIBRARY, Context.MODE_PRIVATE)
        // 通常の既存端末と同じく初回移行は済んでいる状態にする（移行で上書きさせない）
        libraryPrefs.edit()
            .putBoolean(LayoutRepository.KEY_MIGRATION_DONE, true)
            .putBoolean(LayoutRepository.KEY_APPEARANCE_MIGRATION_DONE, true)
            .putBoolean(LayoutRepository.KEY_DETAIL_MIGRATION_DONE, true)
            .putInt(LayoutRepository.KEY_APPEARANCE_DATA_VERSION, 2)
            .putInt(LayoutRepository.KEY_DETAIL_DATA_VERSION, 3)
            .putString(LayoutRepository.KEY_LAYOUT_LIBRARY, corrupt)
            .commit()

        val repository = LayoutRepository(context)
        assertTrue(repository.library.value.savedLayouts.isEmpty())

        val backupPrefs = context.getSharedPreferences(LayoutRepository.PREFS_LAYOUT_BACKUP, Context.MODE_PRIVATE)
        assertEquals(corrupt, backupPrefs.getString(LayoutRepository.KEY_CORRUPT_LIBRARY_BACKUP, null))
        assertTrue(backupPrefs.getLong(LayoutRepository.KEY_CORRUPT_LIBRARY_BACKUP_AT, 0L) > 0L)
    }

    @Test
    fun `一部の要素が壊れていたら残りを読み込みつつ元のJSONを退避する`() {
        val valid = org.json.JSONObject().apply {
            put("id", "saved-1")
            put("name", "残るレイアウト")
            put("basePreset", LayoutPreset.CUSTOM.name)
            put("config", org.json.JSONObject().put("preset", LayoutPreset.CUSTOM.name))
            put("visibility", org.json.JSONObject())
            put("appearance", org.json.JSONObject())
            put("detail", org.json.JSONObject())
        }
        val raw = org.json.JSONObject().apply {
            put("savedLayouts", org.json.JSONArray().apply {
                put(valid)
                put("broken")
            })
        }.toString()
        val libraryPrefs = context.getSharedPreferences(LayoutRepository.PREFS_LAYOUT_LIBRARY, Context.MODE_PRIVATE)
        libraryPrefs.edit()
            .putBoolean(LayoutRepository.KEY_MIGRATION_DONE, true)
            .putBoolean(LayoutRepository.KEY_APPEARANCE_MIGRATION_DONE, true)
            .putBoolean(LayoutRepository.KEY_DETAIL_MIGRATION_DONE, true)
            .putInt(LayoutRepository.KEY_APPEARANCE_DATA_VERSION, 2)
            .putInt(LayoutRepository.KEY_DETAIL_DATA_VERSION, 3)
            .putString(LayoutRepository.KEY_LAYOUT_LIBRARY, raw)
            .commit()

        val repository = LayoutRepository(context)
        assertEquals(listOf("残るレイアウト"), repository.library.value.savedLayouts.map { it.name })
        val backupPrefs = context.getSharedPreferences(LayoutRepository.PREFS_LAYOUT_BACKUP, Context.MODE_PRIVATE)
        assertEquals(raw, backupPrefs.getString(LayoutRepository.KEY_CORRUPT_LIBRARY_BACKUP, null))
        assertTrue(repository.migrationNotices.value.any { it.contains("1 件") })
    }
}
