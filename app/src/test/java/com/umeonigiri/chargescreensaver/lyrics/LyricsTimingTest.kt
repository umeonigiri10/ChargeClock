package com.umeonigiri.chargescreensaver.lyrics

import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.LyricsPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.6.9: 歌詞のタイミング調整。
 *
 * 依頼：「カラオケ式の歌詞は0.2秒くらい次の行への切り替えを速くしてくれたら合うかも」「そこら辺調整できるようにして」。
 *
 * ここでは、設定値の丸め（0.05秒刻み・±1.00秒）と、歌詞が見る再生位置のずらし方、
 * 設定画面に出す文言を確かめる。シークバーなど他の表示は [LyricsTiming.apply] を通らない。
 */
class LyricsTimingTest {

    // ------------------------------------------------------------- 既定値

    @Test
    fun `v2_5_18の既定は0秒（標準）`() {
        // v1.6.9〜v2.5.17 は 200（0.2秒早める）が既定だった。
        // v2.5.18: 依頼「歌詞の標準がきょくによってはなぜか0.20秒早くになってるから0.0秒に統一して」。
        assertEquals(0, LyricsTiming.DEFAULT_OFFSET_MS)
        assertEquals(0, LyricsPreferences().timingOffsetMs)
        assertEquals(0, AppSettings().lyricsTimingOffsetMs)
        assertEquals(0, LyricsTiming.snap(LyricsTiming.DEFAULT_OFFSET_MS))
        assertEquals(200, LyricsTiming.LEGACY_DEFAULT_OFFSET_MS)
    }

    @Test
    fun `旧既定値の200だけを一度だけ0へ移行する`() {
        // 未移行・旧既定値ちょうど → 0
        assertEquals(0, LyricsTiming.migrateLegacyDefault(200, migrated = false))
        // 手動で合わせたほかの値は触らない
        assertEquals(350, LyricsTiming.migrateLegacyDefault(350, migrated = false))
        assertEquals(-200, LyricsTiming.migrateLegacyDefault(-200, migrated = false))
        assertEquals(0, LyricsTiming.migrateLegacyDefault(0, migrated = false))
        // 移行済みなら、200 も手動の値としてそのまま
        assertEquals(200, LyricsTiming.migrateLegacyDefault(200, migrated = true))
        assertEquals(150, LyricsTiming.migrateLegacyDefault(150, migrated = true))
        // 刻みから外れた 212 は 200 に丸めてから判定する
        assertEquals(0, LyricsTiming.migrateLegacyDefault(212, migrated = false))
    }

    @Test
    fun `範囲はプラスマイナス1秒で刻みは0点05秒`() {
        assertEquals(-1_000, LyricsTiming.MIN_OFFSET_MS)
        assertEquals(1_000, LyricsTiming.MAX_OFFSET_MS)
        assertEquals(50, LyricsTiming.STEP_MS)
        // -1.00〜+1.00 を0.05秒刻みにすると41段階（両端を除いた中間は39）
        assertEquals(39, LyricsTiming.SLIDER_STEPS)
        assertEquals(41, (1_000 - (-1_000)) / LyricsTiming.STEP_MS + 1)
    }

    // --------------------------------------------------------------- snap

    @Test
    fun `範囲の外は端に丸める`() {
        assertEquals(LyricsTiming.MAX_OFFSET_MS, LyricsTiming.snap(5_000))
        assertEquals(LyricsTiming.MIN_OFFSET_MS, LyricsTiming.snap(-5_000))
        assertEquals(LyricsTiming.MAX_OFFSET_MS, LyricsTiming.snap(1_001))
        assertEquals(LyricsTiming.MIN_OFFSET_MS, LyricsTiming.snap(-1_001))
        assertEquals(0, LyricsTiming.snap(Int.MAX_VALUE).let { it - LyricsTiming.MAX_OFFSET_MS })
        assertEquals(0, LyricsTiming.snap(Int.MIN_VALUE).let { it - LyricsTiming.MIN_OFFSET_MS })
    }

    @Test
    fun `刻みから外れた値は一番近い0点05秒へ丸める`() {
        assertEquals(200, LyricsTiming.snap(200))
        assertEquals(200, LyricsTiming.snap(210))
        assertEquals(200, LyricsTiming.snap(224))
        assertEquals(250, LyricsTiming.snap(225))
        assertEquals(-150, LyricsTiming.snap(-175))
        assertEquals(0, LyricsTiming.snap(24))
        assertEquals(0, LyricsTiming.snap(-24))
    }

    @Test
    fun `丸めた値はいつも範囲と刻みの内側`() {
        var ms = -3_000
        while (ms <= 3_000) {
            val snapped = LyricsTiming.snap(ms)
            assertTrue("ms=$ms snapped=$snapped", snapped in LyricsTiming.MIN_OFFSET_MS..LyricsTiming.MAX_OFFSET_MS)
            assertEquals(0, snapped % LyricsTiming.STEP_MS)
            ms += 7
        }
    }

    // -------------------------------------------------------------- apply

    @Test
    fun `プラスは歌詞を早く進める`() {
        // 200 を足すと、同じ再生位置でも歌詞は0.2秒先を行く＝次の行への切り替えが早い。
        assertEquals(10_200L, LyricsTiming.apply(10_000L, 200))
        assertEquals(10_200L, LyricsTiming.apply(10_000L, 200, durationMs = 200_000L))
    }

    @Test
    fun `マイナスは歌詞を遅らせる`() {
        assertEquals(9_800L, LyricsTiming.apply(10_000L, -200))
        assertEquals(9_800L, LyricsTiming.apply(10_000L, -200, durationMs = 200_000L))
    }

    @Test
    fun `調整なしなら位置はそのまま`() {
        assertEquals(10_000L, LyricsTiming.apply(10_000L, 0))
        assertEquals(10_000L, LyricsTiming.apply(10_000L, 0, durationMs = 200_000L))
    }

    @Test
    fun `曲の頭では0で止まる`() {
        assertEquals(0L, LyricsTiming.apply(0L, -1_000))
        assertEquals(0L, LyricsTiming.apply(100L, -500))
        assertEquals(0L, LyricsTiming.apply(0L, -1_000, durationMs = 200_000L))
    }

    @Test
    fun `曲の終わりでは曲の長さで止まる`() {
        assertEquals(200_000L, LyricsTiming.apply(199_950L, 1_000, durationMs = 200_000L))
        assertEquals(200_000L, LyricsTiming.apply(200_000L, 500, durationMs = 200_000L))
    }

    @Test
    fun `曲の長さが分からないときは0未満にしない`() {
        assertEquals(0L, LyricsTiming.apply(0L, -200, durationMs = 0L))
        assertEquals(12_300L, LyricsTiming.apply(12_500L, -200, durationMs = 0L))
        assertEquals(12_700L, LyricsTiming.apply(12_500L, 200, durationMs = -1L))
    }

    @Test
    fun `ずらした位置で次の行への切り替えが早まる`() {
        // 8秒と12秒に歌詞がある曲。10秒ちょうどでは2行目だが、
        // 0.2秒早めると 10.2秒を見るので、切り替えは 11.8秒で起きる。
        val lines = LrcParser.parse("[00:08.00]A\n[00:12.00]B")
        assertEquals("A", LyricWindow.at(lines, LyricsTiming.apply(11_700L, 200)).current?.text)
        assertEquals("B", LyricWindow.at(lines, LyricsTiming.apply(11_800L, 200)).current?.text)
        // 調整なしなら 12.0秒で切り替わる（0.2秒ぶん早い）。
        assertEquals("A", LyricWindow.at(lines, LyricsTiming.apply(11_950L, 0)).current?.text)
    }

    @Test
    fun `ずらしても位置は時間とともに単調に進む`() {
        var previous = -1L
        var position = 0L
        while (position <= 5_000L) {
            val shifted = LyricsTiming.apply(position, 200, durationMs = 10_000L)
            assertTrue("position=$position", shifted >= previous)
            previous = shifted
            position += 37L
        }
        assertEquals(LyricsTiming.apply(4_995L, 200, durationMs = 10_000L), previous)
    }

    // ------------------------------------------------- 設定スライダーと文言

    @Test
    fun `スライダーの秒とミリ秒は往復する`() {
        assertEquals(0.2f, LyricsTiming.toSeconds(200), 0.0001f)
        assertEquals(-0.2f, LyricsTiming.toSeconds(-200), 0.0001f)
        assertEquals(200, LyricsTiming.fromSeconds(0.2f))
        assertEquals(-200, LyricsTiming.fromSeconds(-0.2f))
        assertEquals(0, LyricsTiming.fromSeconds(0f))
        // 触った位置が半端でも0.05秒刻みに丸める
        assertEquals(150, LyricsTiming.fromSeconds(0.16f))
        assertEquals(1_000, LyricsTiming.fromSeconds(1.4f))
        assertEquals(-1_000, LyricsTiming.fromSeconds(-1.4f))
    }

    @Test
    fun `スライダーの値と保存値が一致する`() {
        var ms = LyricsTiming.MIN_OFFSET_MS
        while (ms <= LyricsTiming.MAX_OFFSET_MS) {
            assertEquals(ms, LyricsTiming.fromSeconds(LyricsTiming.toSeconds(ms)))
            ms += LyricsTiming.STEP_MS
        }
    }

    @Test
    fun `文言は符号と早い遅くの両方で分かる`() {
        assertEquals("+0.20秒（早く）", LyricsTiming.label(200))
        assertEquals("-0.20秒（遅く）", LyricsTiming.label(-200))
        assertEquals("0.00秒（標準）", LyricsTiming.label(0))
        assertEquals("+1.00秒（早く）", LyricsTiming.label(LyricsTiming.MAX_OFFSET_MS))
        assertEquals("-1.00秒（遅く）", LyricsTiming.label(LyricsTiming.MIN_OFFSET_MS))
        // 刻みから外れていても、丸めた値で出す（表示と保存が食い違わない）
        assertEquals("+0.20秒（早く）", LyricsTiming.label(212))
    }

    @Test
    fun `補助説明も早い遅くを言い切る`() {
        assertEquals("歌詞を曲より0.20秒早く出します", LyricsTiming.description(200))
        assertEquals("歌詞を曲より0.20秒遅く出します", LyricsTiming.description(-200))
        assertEquals("歌詞を曲のタイミングどおりに出します", LyricsTiming.description(0))
    }
}
