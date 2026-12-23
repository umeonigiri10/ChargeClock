package com.umeonigiri.chargescreensaver.data

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * v1.6.11: 曲ごとの歌詞タイミング調整を確かめる。
 *
 * 依頼：「（タイミング調整を）曲ごとに覚えておけるようにする機能」→「その機能ほしい」。
 *
 *  - 曲のキー（曲名＋アーティスト名の正規化）
 *  - 値の範囲（-2.00秒〜+2.00秒、0.05秒刻み）
 *  - 保存が無い曲は共通の値を使うこと（個別優先フォールバック）
 *  - 上限（200曲）を超えたら古いものから消えること
 *  - 保存形式（JSON）の往復と、壊れた値の扱い
 *  - 本番・疑似の2つのプロファイルが混ざらないこと
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TrackTimingTest {

    // ------------------------------------------------------------ 曲のキー

    @Test
    fun `曲名とアーティスト名からキーを作る`() {
        assertEquals(
            "killkiss\u0001ave mujica",
            TrackTiming.key("SampleSong", "Sample Artist")
        )
    }

    @Test
    fun `前後の空白・連続空白・全角空白・大小文字をならす`() {
        assertEquals(
            TrackTiming.key("kiLLkiss", "ave  mujica"),
            TrackTiming.key("  SampleSong　", " Ave   Mujica ")
        )
    }

    @Test
    fun `同じ曲名でもアーティストが違えば別の曲`() {
        assertTrue(TrackTiming.key("Manchild", "サブリナ・カーペンター") != TrackTiming.key("Manchild", ""))
    }

    @Test
    fun `曲名もアーティスト名も無ければ空のキー`() {
        assertEquals("", TrackTiming.key("", ""))
        assertEquals("", TrackTiming.key("   ", "　"))
    }

    // ------------------------------------------------------------ 値の範囲

    @Test
    fun `曲ごとの値は2秒までで005秒刻みに丸める`() {
        assertEquals(350, TrackTiming.snap(347))
        assertEquals(-1_200, TrackTiming.snap(-1_180))
        assertEquals(2_000, TrackTiming.snap(9_999))
        assertEquals(-2_000, TrackTiming.snap(-9_999))
        assertEquals(0, TrackTiming.snap(24))
    }

    @Test
    fun `共通の設定より曲ごとの設定が優先される`() {
        val saved = mapOf(TrackTiming.key("SampleSong", "Sample Artist") to 350)
        assertEquals(
            350,
            TrackTiming.effectiveOffset(saved, "SampleSong", "Sample Artist", commonOffsetMs = 200)
        )
    }

    @Test
    fun `保存が無い曲は共通の値を使う`() {
        val saved = mapOf(TrackTiming.key("SampleSong", "Sample Artist") to 350)
        assertEquals(
            200,
            TrackTiming.effectiveOffset(saved, "Manchild", "サブリナ・カーペンター", commonOffsetMs = 200)
        )
        assertFalse(TrackTiming.hasSavedOffset(saved, "Manchild", "サブリナ・カーペンター"))
        assertTrue(TrackTiming.hasSavedOffset(saved, "killkiss", "ave mujica"))
    }

    @Test
    fun `曲が分からないときは共通の値`() {
        val saved = mapOf(TrackTiming.key("SampleSong", "Sample Artist") to 350)
        assertEquals(200, TrackTiming.effectiveOffset(saved, "", "", commonOffsetMs = 200))
    }

    @Test
    fun `範囲外の保存値も読み出しで整える`() {
        val saved = mapOf(TrackTiming.key("A", "B") to 7_000)
        assertEquals(2_000, TrackTiming.effectiveOffset(saved, "A", "B", commonOffsetMs = 200))
    }

    @Test
    fun `スライダーの位置と値を行き来できる`() {
        assertEquals(0f, TrackTiming.toSliderValue(0), 0.0001f)
        assertEquals(0.175f, TrackTiming.toSliderValue(350), 0.0001f)
        assertEquals(-1f, TrackTiming.toSliderValue(-9_999), 0.0001f)
        assertEquals(350, TrackTiming.fromSliderValue(0.175f))
        assertEquals(2_000, TrackTiming.fromSliderValue(5f))
    }

    // ------------------------------------------------------------ 上限と並び

    @Test
    fun `201曲目を足すと一番古い曲が消える`() {
        var entries = emptyList<Pair<String, TrackTiming.SavedOffset>>()
        repeat(TrackTiming.MAX_TRACKS) { index ->
            entries = TrackTiming.upsert(entries, "track$index", 50, savedAtMs = index.toLong())
        }
        assertEquals(TrackTiming.MAX_TRACKS, entries.size)
        entries = TrackTiming.upsert(entries, "newest", 100, savedAtMs = 10_000L)
        assertEquals(TrackTiming.MAX_TRACKS, entries.size)
        assertTrue("一番古い曲は消える", entries.none { it.first == "track0" })
        assertTrue("新しい曲は残る", entries.any { it.first == "newest" })
    }

    @Test
    fun `同じ曲を保存し直すと上書きされ、時刻が新しくなる`() {
        var entries = TrackTiming.upsert(emptyList(), "a", 100, savedAtMs = 1L)
        entries = TrackTiming.upsert(entries, "a", -300, savedAtMs = 2L)
        assertEquals(1, entries.size)
        assertEquals(-300, entries.first().second.offsetMs)
        assertEquals(2L, entries.first().second.savedAtMs)
    }

    @Test
    fun `曲ごとの保存を消せる`() {
        var entries = TrackTiming.upsert(emptyList(), "a", 100, savedAtMs = 1L)
        entries = TrackTiming.remove(entries, "a")
        assertTrue(entries.isEmpty())
    }

    // ------------------------------------------------------------ 保存形式

    @Test
    fun `保存形式を往復できる`() {
        val entries = listOf(
            "killkiss\u0001ave mujica" to TrackTiming.SavedOffset(350, 1_000L),
            "manchild\u0001" to TrackTiming.SavedOffset(-500, 2_000L)
        )
        val decoded = TrackTimingCodec.decode(TrackTimingCodec.encode(entries))
        assertEquals(entries, decoded)
        assertEquals(
            mapOf("killkiss\u0001ave mujica" to 350, "manchild\u0001" to -500),
            TrackTimingCodec.toMap(decoded)
        )
    }

    @Test
    fun `壊れた保存値は空として扱う`() {
        assertTrue(TrackTimingCodec.decode(null).isEmpty())
        assertTrue(TrackTimingCodec.decode("").isEmpty())
        assertTrue(TrackTimingCodec.decode("{").isEmpty())
        assertTrue(TrackTimingCodec.decode("""{"v":1}""").isEmpty())
        assertTrue(TrackTimingCodec.decode("""{"v":1,"tracks":[{"k":""}]}""").isEmpty())
    }

    @Test
    fun `範囲外の値が保存されていても読み出しで整える`() {
        val decoded = TrackTimingCodec.decode(
            """{"v":1,"tracks":[{"k":"a","o":99999,"s":1}]}"""
        )
        assertEquals(2_000, decoded.first().second.offsetMs)
    }

    // ------------------------------------------------------------ カードの内容

    @Test
    fun `再生中でないときは案内だけ`() {
        val state = TrackTiming.cardState(
            isActive = false,
            title = "",
            artist = "",
            savedOffsets = emptyMap(),
            commonOffsetMs = 200
        )
        assertFalse(state.isActive)
        assertFalse(state.isSaved)
        assertEquals(200, state.sliderOffsetMs)
    }

    @Test
    fun `個別設定が無い曲は共通の値をスライダーの初期位置にする`() {
        val state = TrackTiming.cardState(
            isActive = true,
            title = "SampleSong",
            artist = "Sample Artist",
            savedOffsets = emptyMap(),
            commonOffsetMs = 200
        )
        assertTrue(state.isActive)
        assertFalse(state.isSaved)
        assertEquals(200, state.sliderOffsetMs)
        assertEquals("SampleSong · Sample Artist", state.trackLabel)
    }

    @Test
    fun `個別設定がある曲はそれを出して保存中と分かる`() {
        val state = TrackTiming.cardState(
            isActive = true,
            title = "SampleSong",
            artist = "Sample Artist",
            savedOffsets = mapOf(TrackTiming.key("SampleSong", "Sample Artist") to 350),
            commonOffsetMs = 200
        )
        assertTrue(state.isSaved)
        assertEquals(350, state.savedOffsetMs)
        assertEquals("+0.35秒（早く）", TrackTiming.label(350))
    }

    // ------------------------------------------------------------ 保存（本番・疑似の両方）

    @Test
    fun `曲ごとの値は本番と疑似の両方へ保存される`() {
        val context = RuntimeEnvironment.getApplication() as Context
        val store = TrackTimingStore(context)

        store.setOffset("SampleSong", "Sample Artist", 350)
        assertEquals(350, store.savedOffset(SettingsProfile.REAL_SCREENSAVER, "SampleSong", "Sample Artist"))
        assertEquals(350, store.savedOffset(SettingsProfile.PSEUDO_SCREENSAVER, "SampleSong", "Sample Artist"))
        // 本番・疑似のフローも同じ値になる
        assertEquals(store.realOffsets.value, store.pseudoOffsets.value)

        store.setOffset("SampleSong", "Sample Artist", -400)
        assertEquals(-400, store.savedOffset(SettingsProfile.REAL_SCREENSAVER, "SampleSong", "Sample Artist"))
        assertEquals(-400, store.savedOffset(SettingsProfile.PSEUDO_SCREENSAVER, "SampleSong", "Sample Artist"))
    }

    @Test
    fun `保存を消すと両方から消えて共通の値に戻る`() {
        val store = TrackTimingStore(RuntimeEnvironment.getApplication())
        store.setOffset("SampleSong", "Sample Artist", 350)
        store.clearOffset("SampleSong", "Sample Artist")
        assertNull(store.savedOffset(SettingsProfile.REAL_SCREENSAVER, "SampleSong", "Sample Artist"))
        assertNull(store.savedOffset(SettingsProfile.PSEUDO_SCREENSAVER, "SampleSong", "Sample Artist"))
        assertEquals(
            200,
            TrackTiming.effectiveOffset(
                store.realOffsets.value, "SampleSong", "Sample Artist", commonOffsetMs = 200
            )
        )
    }

    @Test
    fun `曲名が空のときは何も保存しない`() {
        val store = TrackTimingStore(RuntimeEnvironment.getApplication())
        store.setOffset("", "", 350)
        assertTrue(store.realOffsets.value.isEmpty())
        assertTrue(store.pseudoOffsets.value.isEmpty())
    }

    @Test
    fun `別のインスタンスが保存した値もすぐに反映される`() {
        // プレビュー（MainActivity）と本番（DreamService）は別々の TrackTimingStore を持つ。
        // v1.9.1 までは互いの変更を知らず、保存しても反映されなかった。
        val context = RuntimeEnvironment.getApplication()
        val previewStore = TrackTimingStore(context)
        val realStore = TrackTimingStore(context)

        previewStore.setOffset("Manchild", "サブリナ・カーペンター", 500)
        assertEquals(500, realStore.savedOffset(SettingsProfile.REAL_SCREENSAVER, "Manchild", "サブリナ・カーペンター"))

        realStore.setOffset("Manchild", "サブリナ・カーペンター", -250)
        assertEquals(-250, previewStore.savedOffset(SettingsProfile.PSEUDO_SCREENSAVER, "Manchild", "サブリナ・カーペンター"))
        assertEquals(-250, previewStore.savedOffset(SettingsProfile.REAL_SCREENSAVER, "Manchild", "サブリナ・カーペンター"))
    }

    @Test
    fun `もう一方のプロファイルへまとめてコピーできる`() {
        val store = TrackTimingStore(RuntimeEnvironment.getApplication())
        store.setOffset("SampleSong", "Sample Artist", 350)
        store.copyOffsets(SettingsProfile.REAL_SCREENSAVER)
        assertEquals(350, store.savedOffset(SettingsProfile.PSEUDO_SCREENSAVER, "SampleSong", "Sample Artist"))
    }
}
