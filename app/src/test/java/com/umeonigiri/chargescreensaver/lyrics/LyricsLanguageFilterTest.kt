package com.umeonigiri.chargescreensaver.lyrics

import com.umeonigiri.chargescreensaver.lyrics.LyricsLanguageFilter.SongLocale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    // ------------------------------------------------------------ 翻訳混在（v2.3.4）

    private fun timed(vararg pairs: Pair<Long, String>): LyricsSong =
        LyricsSong(
            synced = pairs.map { (ms, text) -> LyricLine(ms, text) },
            plain = null,
            instrumental = false
        )

    /** 日本語1行＋ベトナム語訳1行が同じタイムスタンプで交互に並ぶ LRC。 */
    private fun bilingualVietnamese(): LyricsSong = timed(
        1_370L to "テスト用に作った仮歌詞",
        1_370L to "Đây là bài hát thử nghiệm",
        4_040L to "サンプル 仮の歌詞です",
        4_040L to "Nếu xuyên qua, ta sẽ tiến gần hơn",
        6_680L to "光のしずくが落ちてくる",
        6_680L to "Nhắm mắt lại và chạm vào",
        9_420L to "遠い空の向こうまで",
        9_420L to "Cùng hình dạng, cùng nhiệt độ cơ thể",
        14_650L to "今日も一歩ずつ歩いていく",
        14_650L to "Tôi thì không được, còn kẻ kia thì ổn sao?"
    )

    private val pureJapanese: LyricsSong = synced(
        "テスト用に作った仮歌詞",
        "サンプル 仮の歌詞です",
        "光のしずくが落ちてくる",
        "遠い空の向こうまで",
        "今日も一歩ずつ歩いていく",
        "風がそっと頬をなでる",
        "明日はもっと晴れるかな",
        "小さな声で歌ってみる"
    )

    @Test
    fun `bilingual vietnamese lyrics are detected as translation mixed`() {
        assertTrue(LyricsLanguageFilter.isTranslationMixed(bilingualVietnamese()))
        assertEquals("翻訳混在", LyricsLanguageFilter.rejectionReason(bilingualVietnamese()))
        assertTrue(LyricsLanguageFilter.rejects(bilingualVietnamese(), SongLocale.JAPANESE_TITLE))
        // 保存済みの古いキャッシュも取り直す
        assertTrue(
            LyricsLanguageFilter.rejects(
                LyricsLookup.Found(bilingualVietnamese()), "仮歌のテスト", "テスト歌手"
            )
        )
        assertFalse(LyricsLanguageFilter.isTranslationMixed(pureJapanese))
        assertFalse(LyricsLanguageFilter.rejects(pureJapanese, SongLocale.JAPANESE_TITLE))
    }

    @Test
    fun `bilingual english and korean translations are detected`() {
        // 英語訳併記（同タイムスタンプ・括弧書き）
        val english = timed(
            1_280L to "遠い空の向こうへ",
            1_280L to "(This is a sample translation line)",
            5_320L to "光のしずくが落ちてくる",
            5_320L to "(The light drops are falling down)",
            44_990L to "今日も一歩ずつ歩いていく",
            44_990L to "(We walk step by step today)",
            47_630L to "風がそっと頬をなでる",
            47_630L to "(The wind gently touches my cheek)",
            50_520L to "小さな声で歌ってみる",
            50_520L to "(I try singing in a small voice)"
        )
        assertTrue(LyricsLanguageFilter.isTranslationMixed(english))

        // 韓国語訳併記
        val korean = timed(
            1_000L to "テスト用に作った仮歌詞",
            1_000L to "테스트로 만든 가사입니다",
            4_000L to "サンプル 仮の歌詞です",
            4_000L to "샘플 임시 가사입니다",
            7_000L to "光のしずくが落ちてくる",
            7_000L to "빛의 물방울이 떨어져 온다",
            10_000L to "遠い空の向こうまで",
            10_000L to "먼 하늘 저편까지",
            14_000L to "今日も一歩ずつ歩いていく",
            14_000L to "오늘도 한 걸음씩 걸어간다"
        )
        assertTrue(LyricsLanguageFilter.isTranslationMixed(korean))
    }

    @Test
    fun `a romaji block appended with the same timestamps is detected`() {
        // 日本語の歌詞のあとに、同じタイムスタンプのローマ字ブロックが丸ごと続く形。
        val romajiBlock = timed(
            870L to "テスト用に作った仮歌詞",
            3_780L to "サンプル 仮の歌詞です",
            6_330L to "光のしずくが落ちてくる",
            9_430L to "遠い空の向こうまで",
            11_880L to "今日も一歩ずつ歩いていく",
            17_520L to "風がそっと頬をなでる",
            870L to "Tesuto you ni tsukutta kari kashi",
            3_780L to "Sanpuru kari no kashi desu",
            6_330L to "Hikari no shizuku ga ochite kuru",
            9_430L to "Tooi sora no mukou made",
            11_880L to "Kyou mo ippo zutsu aruite iku",
            17_520L to "Kaze ga sotto hoho wo naderu"
        )
        assertTrue(LyricsLanguageFilter.isTranslationMixed(romajiBlock))
    }

    @Test
    fun `j-pop with a few english lines or a repeated english hook is not rejected`() {
        // 同じ英詞フレーズの繰り返しが4割を超えても、重複を除くと1行なので翻訳併記とみなさない。
        val repeatedHook = timed(
            9_510L to "Tomorrow future a beautiful star",
            11_920L to "Tomorrow future a beautiful star",
            14_130L to "Tomorrow future a beautiful star",
            16_480L to "Tomorrow future a beautiful star",
            19_370L to "テスト用に作った仮歌詞",
            23_950L to "サンプル 仮の歌詞です",
            28_290L to "光のしずくが落ちてくる",
            32_530L to "遠い空の向こうまで",
            37_570L to "今日も一歩ずつ歩いていく",
            42_060L to "風がそっと頬をなでる",
            51_750L to "明日はもっと晴れるかな",
            56_430L to "小さな声で歌ってみる",
            66_340L to "Tomorrow future A BEAUTIFUL STAR",
            68_800L to "Tomorrow future A BEAUTIFUL STAR",
            71_160L to "Tomorrow future A BEAUTIFUL STAR"
        )
        assertFalse(LyricsLanguageFilter.isTranslationMixed(repeatedHook))
        assertFalse(LyricsLanguageFilter.rejects(repeatedHook, SongLocale.JAPANESE_TITLE))

        // 数行だけ "I love you"・"Baby" などが混ざる普通のJ-POP
        val fewEnglish = synced(
            "テスト用に作った仮歌詞",
            "I love you",
            "サンプル 仮の歌詞です",
            "光のしずくが落ちてくる",
            "Baby",
            "遠い空の向こうまで",
            "今日も一歩ずつ歩いていく",
            "風がそっと頬をなでる",
            "明日はもっと晴れるかな",
            "Yeah yeah",
            "小さな声で歌ってみる",
            "テスト用に作った仮歌詞"
        )
        assertFalse(LyricsLanguageFilter.isTranslationMixed(fewEnglish))
        assertFalse(LyricsLanguageFilter.rejects(fewEnglish, SongLocale.JAPANESE_TITLE))
    }

    @Test
    fun `stripping a mixed song keeps only japanese lines and interludes`() {
        val withInterlude = LyricsSong(
            synced = listOf(
                LyricLine(0L, "作词 : 山田音楽"),
                LyricLine(0L, "Lời: 山田音楽 (Yamada Ongaku)"),
                LyricLine(1_370L, "テスト用に作った仮歌詞"),
                LyricLine(1_370L, "Đây là bài hát thử nghiệm"),
                LyricLine(4_040L, "サンプル 仮の歌詞です"),
                LyricLine(4_040L, "Nếu xuyên qua, ta sẽ tiến gần hơn"),
                LyricLine(6_680L, "光のしずくが落ちてくる"),
                LyricLine(6_680L, "Nhắm mắt lại và chạm vào"),
                LyricLine(9_420L, "遠い空の向こうまで"),
                LyricLine(9_420L, "Cùng hình dạng, cùng nhiệt độ cơ thể"),
                LyricLine(14_650L, "今日も一歩ずつ歩いていく"),
                LyricLine(14_650L, "Tôi thì không được, còn kẻ kia thì ổn sao?"),
                LyricLine(20_000L, "")
            ),
            plain = null,
            instrumental = false
        )
        val cleaned = LyricsLanguageFilter.stripTranslationLines(withInterlude)!!
        val texts = cleaned.synced.map { it.text }
        assertEquals(
            listOf(
                "テスト用に作った仮歌詞",
                "サンプル 仮の歌詞です",
                "光のしずくが落ちてくる",
                "遠い空の向こうまで",
                "今日も一歩ずつ歩いていく",
                ""
            ),
            texts
        )
        assertFalse(LyricsLanguageFilter.isTranslationMixed(cleaned))
        assertFalse(LyricsLanguageFilter.rejects(cleaned, SongLocale.JAPANESE_TITLE))
        // かなを含まない本文（ローマ字のみ）は抜き出せる日本語行が無いので null
        assertNull(LyricsLanguageFilter.stripTranslationLines(synced("Shine on the screen")))
    }

    @Test
    fun `filtering candidates prefers pure japanese over bilingual and cleans bilingual as a last resort`() {
        val mixed = bilingualVietnamese()
        val preferred = LyricsLanguageFilter.filterCandidates(
            listOf(mixed, pureJapanese), SongLocale.JAPANESE_TITLE
        )
        assertEquals(listOf(pureJapanese), preferred.songs)
        assertEquals(1, preferred.dropped)
        assertEquals("翻訳混在", preferred.reason)
        assertEquals(0, preferred.cleaned)

        // 純日本語の候補が1件も無いときは、翻訳混在から日本語行だけを抜き出して使う。
        val fallback = LyricsLanguageFilter.filterCandidates(listOf(mixed), SongLocale.JAPANESE_TITLE)
        assertEquals(1, fallback.cleaned)
        assertEquals(1, fallback.songs.size)
        assertFalse(LyricsLanguageFilter.isTranslationMixed(fallback.songs[0]))
        assertFalse(LyricsLanguageFilter.displayedText(fallback.songs[0]).contains("Đây"))

        // 英語題＋日本語アーティストの曲は、純日本語の候補があれば混在候補を落とす。
        val artistPreferred = LyricsLanguageFilter.filterCandidates(
            listOf(mixed, pureJapanese), SongLocale.JAPANESE_ARTIST
        )
        assertEquals(listOf(pureJapanese), artistPreferred.songs)
        assertEquals(1, artistPreferred.dropped)
        // 混在しか無ければそのまま通す（全編英語詞の日本のアーティストを消さない）。
        val artistFallback = LyricsLanguageFilter.filterCandidates(listOf(mixed), SongLocale.JAPANESE_ARTIST)
        assertEquals(listOf(mixed), artistFallback.songs)
        assertEquals(0, artistFallback.dropped)
    }
}
