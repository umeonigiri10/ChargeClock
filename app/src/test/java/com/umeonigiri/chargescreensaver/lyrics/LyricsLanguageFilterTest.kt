package com.umeonigiri.chargescreensaver.lyrics

import com.umeonigiri.chargescreensaver.lyrics.LyricsLanguageFilter.SongLocale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v1.6.5: 邦楽のローマ字歌詞を弾く判定。
 *
 * 例は実際の LRCLIB の応答から採った（仮歌のテスト は `/api/get` が
 * `Kore wa tesuto-you no uta desu` のローマ字を返す）。
 */
class LyricsLanguageFilterTest {

    private fun synced(vararg lines: String): LyricsSong = LyricsSong(
        synced = lines.mapIndexed { index, text -> LyricLine(index * 1_000L, text) },
        plain = null,
        instrumental = false
    )

    private fun plain(text: String): LyricsSong =
        LyricsSong(synced = emptyList(), plain = text, instrumental = false)

    // ------------------------------------------------------------ 曲の判定

    @Test
    fun `a japanese title makes it a japanese song`() {
        assertEquals(
            SongLocale.JAPANESE_TITLE,
            LyricsLanguageFilter.localeOf("仮歌のテスト", "テスト歌手")
        )
        assertEquals(
            SongLocale.JAPANESE_TITLE,
            LyricsLanguageFilter.localeOf("遠い空の向こう", "青木花子")
        )
    }

    @Test
    fun `an english title with a japanese artist is a japanese artist song`() {
        assertEquals(
            SongLocale.JAPANESE_ARTIST,
            LyricsLanguageFilter.localeOf("Sample Track", "音羽テスト")
        )
        assertEquals(
            SongLocale.JAPANESE_ARTIST,
            LyricsLanguageFilter.localeOf("Demo Song", "山田音楽")
        )
    }

    @Test
    fun `foreign songs are not restricted`() {
        assertEquals(SongLocale.FOREIGN, LyricsLanguageFilter.localeOf("Test Song", "Test Artist"))
        assertEquals(SongLocale.FOREIGN, LyricsLanguageFilter.localeOf("Test Beat", "Test Band"))
        assertEquals(SongLocale.FOREIGN, LyricsLanguageFilter.localeOf("테스트곡", "테스트가수"))
    }

    // ------------------------------------------------------------ 文字の判定

    @Test
    fun `kana is told apart from kanji only and punctuation`() {
        assertTrue(LyricsLanguageFilter.hasKana("光のしずく"))
        assertTrue(LyricsLanguageFilter.hasKana("スーパー"))
        assertTrue(LyricsLanguageFilter.hasKana("ｶﾀｶﾅ"))
        // 長音・中黒だけではかなと数えない（中国語の訳詞やローマ字を誤って通さない）
        assertFalse(LyricsLanguageFilter.hasKana("ー・"))
        assertFalse(LyricsLanguageFilter.hasKana("作词 : 山田音楽"))
        assertFalse(LyricsLanguageFilter.hasKana("Kore wa tesuto-you no uta desu"))
    }

    @Test
    fun `japanese script includes kanji and kana`() {
        assertTrue(LyricsLanguageFilter.hasJapanese("山田音楽"))
        assertTrue(LyricsLanguageFilter.hasJapanese("ひらがな"))
        assertFalse(LyricsLanguageFilter.hasJapanese("Test Artist"))
        assertFalse(LyricsLanguageFilter.hasJapanese("테스트가수"))
    }

    @Test
    fun `romaji only means latin letters and nothing else`() {
        assertTrue(LyricsLanguageFilter.looksRomajiOnly("Kore wa tesuto-you no uta desu"))
        assertTrue(LyricsLanguageFilter.looksRomajiOnly("Kore wa tesuto no uta desu"))
        assertFalse(LyricsLanguageFilter.looksRomajiOnly("テスト用に作った仮歌詞"))
        assertFalse(LyricsLanguageFilter.looksRomajiOnly("作词 : 山田音楽"))
        assertFalse(LyricsLanguageFilter.looksRomajiOnly(""))
    }

    // ------------------------------------------------------------ 不採用の判定

    @Test
    fun `a japanese song with romaji lyrics is rejected`() {
        val romaji = synced("Kore wa tesuto-you no uta desu", "Kore wa kari no kashi desu")
        assertTrue(LyricsLanguageFilter.rejects(romaji, SongLocale.JAPANESE_TITLE))
        assertEquals("ローマ字のみ", LyricsLanguageFilter.rejectionReason(romaji))
    }

    @Test
    fun `a japanese song with a kanji only translation is rejected as not japanese`() {
        // 中国語の訳詞（漢字だけ）は日本語の歌詞と区別できないので通さない。
        val chinese = synced("作词 : 山田音楽", "作曲 : 山田音楽")
        assertTrue(LyricsLanguageFilter.rejects(chinese, SongLocale.JAPANESE_TITLE))
        assertEquals("日本語の歌詞なし", LyricsLanguageFilter.rejectionReason(chinese))
    }

    @Test
    fun `japanese lyrics and instrumentals pass`() {
        assertFalse(
            LyricsLanguageFilter.rejects(
                synced("テスト用に作った仮歌詞", "サンプル 仮の歌詞です"),
                SongLocale.JAPANESE_TITLE
            )
        )
        val instrumental = LyricsSong(
            synced = emptyList(),
            plain = null,
            instrumental = true
        )
        assertFalse(LyricsLanguageFilter.rejects(instrumental, SongLocale.JAPANESE_TITLE))
        assertTrue(LyricsLanguageFilter.hasJapaneseLyrics(instrumental))
    }

    @Test
    fun `plain lyrics count when there are no synced lines`() {
        val romajiPlain = plain("Kore wa tesuto-you no uta desu")
        assertTrue(LyricsLanguageFilter.rejects(romajiPlain, SongLocale.JAPANESE_TITLE))
        val japanesePlain = plain("テスト用に作った仮歌詞")
        assertFalse(LyricsLanguageFilter.rejects(japanesePlain, SongLocale.JAPANESE_TITLE))
        assertEquals(
            "テスト用に作った仮歌詞",
            LyricsLanguageFilter.displayedText(japanesePlain)
        )
    }

    @Test
    fun `synced lines are judged instead of the plain text`() {
        // 同期歌詞（画面に出す方）がローマ字なら、プレーン歌詞に日本語があっても弾く。
        val song = LyricsSong(
            synced = listOf(LyricLine(0L, "Kore wa tesuto-you no uta desu")),
            plain = "テスト用に作った仮歌詞",
            instrumental = false
        )
        assertTrue(LyricsLanguageFilter.rejects(song, SongLocale.JAPANESE_TITLE))
    }

    @Test
    fun `english titles with a japanese artist are never rejected`() {
        val romaji = synced("Kore wa tesuto no uta desu", "Sore ga seikai desu")
        assertFalse(LyricsLanguageFilter.rejects(romaji, SongLocale.JAPANESE_ARTIST))
        val english = synced("Shine on the screen", "This is a sample line for test")
        assertFalse(LyricsLanguageFilter.rejects(english, SongLocale.FOREIGN))
    }

    @Test
    fun `a cached lookup is judged for re-fetching`() {
        val romaji = LyricsLookup.Found(synced("Kore wa tesuto-you no uta desu"))
        assertTrue(LyricsLanguageFilter.rejects(romaji, "仮歌のテスト", "テスト歌手"))
        assertFalse(LyricsLanguageFilter.rejects(romaji, "Test Song", "Test Artist"))
        assertFalse(LyricsLanguageFilter.rejects(LyricsLookup.NotFound, "仮歌のテスト", "テスト歌手"))
        assertFalse(LyricsLanguageFilter.rejects(LyricsLookup.Unavailable, "仮歌のテスト", "テスト歌手"))
    }

    // ------------------------------------------------------------ 候補選び

    @Test
    fun `japanese titles drop romaji candidates but keep instrumentals`() {
        val romaji = synced("Kore wa tesuto-you no uta desu")
        val japanese = synced("テスト用に作った仮歌詞")
        val instrumental = LyricsSong(emptyList(), null, instrumental = true)

        val filter = LyricsLanguageFilter.filterCandidates(
            listOf(romaji, japanese, instrumental),
            SongLocale.JAPANESE_TITLE
        )

        assertEquals(1, filter.dropped)
        assertEquals("ローマ字のみ", filter.reason)
        assertEquals(listOf(japanese, instrumental), filter.songs)
    }

    @Test
    fun `japanese titles drop every romaji candidate when no japanese lyrics exist`() {
        val filter = LyricsLanguageFilter.filterCandidates(
            listOf(synced("Kore wa tesuto-you no uta desu"), plain("Kore wa kari no kashi")),
            SongLocale.JAPANESE_TITLE
        )
        assertEquals(2, filter.dropped)
        assertTrue(filter.songs.isEmpty())
    }

    @Test
    fun `japanese artist songs prefer japanese lyrics but keep everything else as a fallback`() {
        val romaji = synced("Kore wa tesuto no uta desu")
        val japanese = synced("これはテストの歌です")

        val preferred = LyricsLanguageFilter.filterCandidates(
            listOf(romaji, japanese),
            SongLocale.JAPANESE_ARTIST
        )
        assertEquals(listOf(japanese), preferred.songs)
        assertEquals(1, preferred.dropped)

        // 日本語の候補が1件も無ければ、全編英語詞の日本のアーティストを消さない。
        val fallback = LyricsLanguageFilter.filterCandidates(listOf(romaji), SongLocale.JAPANESE_ARTIST)
        assertEquals(listOf(romaji), fallback.songs)
        assertEquals(0, fallback.dropped)
    }

    @Test
    fun `foreign songs keep every candidate`() {
        val korean = synced("'Cause I, I, I'm in the test tonight")
        val english = synced("Shine on the screen")
        val filter = LyricsLanguageFilter.filterCandidates(listOf(korean, english), SongLocale.FOREIGN)
        assertEquals(listOf(korean, english), filter.songs)
        assertEquals(0, filter.dropped)
        assertEquals(null, filter.reason)
    }
}
