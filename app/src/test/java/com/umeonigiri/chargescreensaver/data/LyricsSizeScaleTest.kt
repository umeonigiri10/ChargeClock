package com.umeonigiri.chargescreensaver.data

import com.umeonigiri.chargescreensaver.ui.LyricsMetrics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.9.2: 歌詞の大きさ（80〜140%・5%刻み）の計算と保存のテスト。
 *
 *  - 範囲外の値・刻みから外れた値は [LyricsSizeScale.snap] で整える
 *  - 100% はこれまでの見た目とまったく同じ（倍率 1.0）
 *  - プレーヤー／通常画面それぞれの倍率と「変える範囲」が保存・読み込みで往復する
 */
class LyricsSizeScaleTest {

    @Test
    fun `範囲と刻みに合わせて整える`() {
        assertEquals(100, LyricsSizeScale.snap(100))
        assertEquals(80, LyricsSizeScale.snap(10))
        assertEquals(140, LyricsSizeScale.snap(999))
        // 5%刻みへ丸める
        assertEquals(105, LyricsSizeScale.snap(103))
        assertEquals(110, LyricsSizeScale.snap(108))
        assertEquals(95, LyricsSizeScale.snap(96))
    }

    @Test
    fun `100パーセントはこれまでの見た目と同じ`() {
        assertEquals(1f, LyricsSizeScale.factor(100), 0.0001f)
        assertEquals(21f, LyricsSizeScale.sp(21f, 100), 0.0001f)
        assertEquals(29f, LyricsSizeScale.dp(29f, 100), 0.0001f)
    }

    @Test
    fun `倍率が文字サイズと行の高さに同じだけ掛かる`() {
        assertEquals(25.2f, LyricsSizeScale.sp(21f, 120), 0.001f)
        assertEquals(34.8f, LyricsSizeScale.dp(29f, 120), 0.001f)
        assertEquals(16.8f, LyricsSizeScale.sp(21f, 80), 0.001f)
        assertEquals(29.4f, LyricsSizeScale.sp(21f, 140), 0.001f)
    }

    @Test
    fun `表示はパーセント付き`() {
        assertEquals("100%", LyricsSizeScale.label(100))
        assertEquals("115%", LyricsSizeScale.label(115))
    }

    @Test
    fun `標準の範囲と刻み`() {
        assertEquals(80, LyricsSizeScale.MIN_PERCENT)
        assertEquals(140, LyricsSizeScale.MAX_PERCENT)
        assertEquals(5, LyricsSizeScale.STEP_PERCENT)
        assertEquals(100, LyricsSizeScale.DEFAULT_PERCENT)
        // 上限・下限はスライダーの刻みに乗っている
        assertEquals(0, LyricsSizeScale.MIN_PERCENT % LyricsSizeScale.STEP_PERCENT)
        assertEquals(0, LyricsSizeScale.MAX_PERCENT % LyricsSizeScale.STEP_PERCENT)
    }

    @Test
    fun `変える範囲の既定は両方`() {
        assertEquals(LyricsSizeTarget.BOTH, LyricsSizeTarget.DEFAULT)
        assertEquals(
            listOf("両方", "プレーヤー", "通常画面"),
            LyricsSizeTarget.entries.map { it.label }
        )
        assertEquals(LyricsSizeTarget.BOTH, AppSettings().lyricsSizeTarget)
        assertEquals(100, AppSettings().playerLyricsScalePercent)
        assertEquals(100, AppSettings().mainLyricsScalePercent)
    }

    // ------------------------------------------------------------ 保存と読み込み

    private class FakePrefs {
        val booleans = mutableMapOf<String, Boolean>()
        val strings = mutableMapOf<String, String>()
        val ints = mutableMapOf<String, Int>()

        fun read(): LyricsPreferences = LyricsPreferencesStorage.read(
            getBoolean = { key, default -> booleans[key] ?: default },
            getString = { key -> strings[key] },
            getInt = { key, default -> ints[key] ?: default }
        )

        fun write(preferences: LyricsPreferences) {
            booleans.putAll(LyricsPreferencesStorage.writeBooleans(preferences))
            strings.putAll(LyricsPreferencesStorage.writeStrings(preferences))
            ints.putAll(LyricsPreferencesStorage.writeInts(preferences))
        }
    }

    @Test
    fun `歌詞の大きさが保存と読み込みで往復する`() {
        val saved = LyricsPreferences(
            sizeTarget = LyricsSizeTarget.PLAYER,
            playerFontScalePercent = 120,
            mainFontScalePercent = 90
        )
        val prefs = FakePrefs().apply { write(saved) }
        val read = prefs.read()
        assertEquals(LyricsSizeTarget.PLAYER, read.sizeTarget)
        assertEquals(120, read.playerFontScalePercent)
        assertEquals(90, read.mainFontScalePercent)
    }

    @Test
    fun `未保存なら両方と100パーセント`() {
        val read = FakePrefs().read()
        assertEquals(LyricsSizeTarget.BOTH, read.sizeTarget)
        assertEquals(100, read.playerFontScalePercent)
        assertEquals(100, read.mainFontScalePercent)
    }

    @Test
    fun `範囲外の保存値は読み込みのときに整える`() {
        val prefs = FakePrefs().apply {
            ints[LyricsPreferencesStorage.KEY_PLAYER_FONT_SCALE] = 500
            ints[LyricsPreferencesStorage.KEY_MAIN_FONT_SCALE] = 3
            strings[LyricsPreferencesStorage.KEY_SIZE_TARGET] = "SOMETHING"
        }
        val read = prefs.read()
        assertEquals(140, read.playerFontScalePercent)
        assertEquals(80, read.mainFontScalePercent)
        assertEquals(LyricsSizeTarget.BOTH, read.sizeTarget)
    }

    @Test
    fun `AppSettingsと歌詞設定の変換で大きさが落ちない`() {
        val settings = AppSettings(
            lyricsSizeTarget = LyricsSizeTarget.MAIN,
            playerLyricsScalePercent = 110,
            mainLyricsScalePercent = 125
        )
        val lyrics = settings.toLyricsPreferences()
        assertEquals(LyricsSizeTarget.MAIN, lyrics.sizeTarget)
        assertEquals(110, lyrics.playerFontScalePercent)
        assertEquals(125, lyrics.mainFontScalePercent)
    }

    @Test
    fun `通常画面の文字サイズ設定と倍率が両方効く`() {
        // 小（13sp）× 120% = 15.6sp。100% なら 13sp のまま。
        assertEquals(15.6f, LyricsMetrics.currentFontSizeSp(LyricsFontSize.SMALL, 120), 0.001f)
        assertEquals(13f, LyricsMetrics.currentFontSizeSp(LyricsFontSize.SMALL, 100), 0.001f)
        assertTrue(
            "行の最小の高さも倍率で高くなる",
            LyricsMetrics.currentRowMinHeight(LyricsFontSize.MEDIUM, 130) >
                LyricsMetrics.currentRowMinHeight(LyricsFontSize.MEDIUM, 100)
        )
    }
}
