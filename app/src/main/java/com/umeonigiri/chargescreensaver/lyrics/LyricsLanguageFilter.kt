package com.umeonigiri.chargescreensaver.lyrics

/**
 * 邦楽の歌詞がローマ字（または英訳）だけで表示されてしまう問題への対処（v1.6.5）。
 *
 * LRCLIB などには、日本語の曲でも「歌詞本文がローマ字だけ」の登録がある
 * （例: 仮歌のテスト → `Kore wa tesuto-you no uta desu`）。すると、せっかく日本語の
 * 歌詞を持つ別の候補があっても、先に見つかったローマ字の1件で確定してしまっていた。
 *
 * ここでは「邦楽かどうか」を曲名・アーティスト名から判定し、邦楽のときだけ
 * 日本語（かな）を含まない歌詞を弾く。洋楽（曲名にもアーティスト名にも日本語が無い）は
 * 英語・韓国語・その他の言語をそのまま通す。
 *
 * 判定は3通り:
 * - [SongLocale.JAPANESE_TITLE]  曲名に日本語 → 邦楽。ローマ字・英訳だけの歌詞は不採用。
 * - [SongLocale.JAPANESE_ARTIST] 曲名は英語だがアーティスト名に日本語 → 邦楽の可能性。
 *   全拒否はせず、日本語の歌詞の候補があればそちらを優先する（無ければそのまま通す）。
 * - [SongLocale.FOREIGN]         どちらにも日本語が無い → 洋楽。一切制限しない。
 *
 * Android に依存しないので、ユニットテストでそのまま検証できる。
 */
object LyricsLanguageFilter {

    /** 曲名・アーティスト名から見た曲の言語的な立ち位置。 */
    enum class SongLocale {
        /** 曲名に日本語（かな・漢字）を含む＝邦楽。ローマ字だけの歌詞は不採用。 */
        JAPANESE_TITLE,

        /** 曲名は英語だが、アーティスト名に日本語を含む。日本語の歌詞があれば優先。 */
        JAPANESE_ARTIST,

        /** 曲名にもアーティスト名にも日本語が無い＝洋楽。制限しない。 */
        FOREIGN
    }

    /**
     * 歌詞候補の絞り込み結果。
     * [dropped] は弾いた件数、[reason] はその理由（弾いていなければ null）。
     */
    data class CandidateFilter(
        val songs: List<LyricsSong>,
        val dropped: Int = 0,
        val reason: String? = null
    )

    // ------------------------------------------------------------ 曲の判定

    fun localeOf(title: String, artist: String): SongLocale = when {
        hasJapanese(title) -> SongLocale.JAPANESE_TITLE
        hasJapanese(artist) -> SongLocale.JAPANESE_ARTIST
        else -> SongLocale.FOREIGN
    }

    /**
     * その歌詞を今の規則で不採用にするか。
     * 邦楽（曲名に日本語）で、インスト曲ではなく、本文にかなを含まないものだけを弾く。
     */
    fun rejects(song: LyricsSong, locale: SongLocale = SongLocale.JAPANESE_TITLE): Boolean =
        locale == SongLocale.JAPANESE_TITLE && !song.instrumental && !hasJapaneseLyrics(song)

    /** 保存済みの結果（キャッシュ）を、今の規則で取り直すべきか。 */
    fun rejects(lookup: LyricsLookup, title: String, artist: String): Boolean {
        val song = (lookup as? LyricsLookup.Found)?.song ?: return false
        return rejects(song, localeOf(title, artist))
    }

    /**
     * 邦楽の可能性があるのに本文に日本語が無い（＝検索で日本語の候補を探す価値がある）か。
     *
     * 曲名が英語でアーティスト名が日本語の曲は、[rejects] では弾かない。
     * 代わりにこれを true にして検索へ回し、日本語の候補があればそちらを使う。
     */
    fun wantsJapaneseAlternative(song: LyricsSong, locale: SongLocale): Boolean =
        locale != SongLocale.FOREIGN && !song.instrumental && !hasJapaneseLyrics(song)

    /** 弾いた理由の短い表示（診断用）。 */
    fun rejectionReason(song: LyricsSong): String =
        if (looksRomajiOnly(displayedText(song))) "ローマ字のみ" else "日本語の歌詞なし"

    // ------------------------------------------------------------ 歌詞本文

    /**
     * 画面に実際に出す本文（同期歌詞があればその行、無ければプレーン歌詞）。
     * 間奏（本文が空の行）は数えない。
     */
    fun displayedText(song: LyricsSong): String {
        val synced = song.synced
            .filterNot { it.isInterlude }
            .joinToString("\n") { it.text }
        return synced.ifBlank { song.plain.orEmpty() }
    }

    /**
     * 画面に出す本文に、日本語の歌詞らしい文字（ひらがな・カタカナ）を含むか。
     *
     * 漢字だけでは判定しない。中国語の訳詞（例: Demo Song の `作词 : 山田音楽`）や
     * 漢字だけの中文訳と区別できず、日本語の歌詞が無いのに通してしまうため。
     * インスト曲は本文が無くても不採用にしないので true を返す。
     */
    fun hasJapaneseLyrics(song: LyricsSong): Boolean =
        song.instrumental || hasKana(displayedText(song))

    /**
     * 本文がローマ字（ラテン文字）だけか。診断の文言を「ローマ字のみ」と
     * 「日本語の歌詞なし」で分けるために使う。
     */
    fun looksRomajiOnly(text: String): Boolean {
        var sawLetter = false
        var i = 0
        while (i < text.length) {
            val codePoint = text.codePointAt(i)
            if (Character.isLetter(codePoint)) {
                sawLetter = true
                if (Character.UnicodeScript.of(codePoint) != Character.UnicodeScript.LATIN) return false
            }
            i += Character.charCount(codePoint)
        }
        return sawLetter
    }

    // ------------------------------------------------------------ 候補選び

    /**
     * 検索で返ってきた候補から、邦楽の日本語歌詞を優先した並びを作る。
     *
     * - 曲名に日本語（邦楽）: かなを含まない候補は、ほかに日本語の候補が無くても捨てる
     *   （ユーザーの「邦楽は日本語の歌詞だけ」という指定）。インスト曲は通す。
     * - アーティスト名だけ日本語: 日本語の候補が1件でもあれば、かなを含まない候補を捨てる。
     *   1件も無ければ全員そのまま通す（全編英語詞の日本のアーティストを消さない）。
     * - 洋楽: 何も捨てない。
     */
    fun filterCandidates(songs: List<LyricsSong>, locale: SongLocale): CandidateFilter {
        if (songs.isEmpty() || locale == SongLocale.FOREIGN) return CandidateFilter(songs)
        val japanese = songs.filter { !it.instrumental && hasJapaneseLyrics(it) }
        if (locale == SongLocale.JAPANESE_ARTIST && japanese.isEmpty()) return CandidateFilter(songs)
        val kept = songs.filter { it.instrumental || hasJapaneseLyrics(it) }
        val dropped = songs.filterNot { it.instrumental || hasJapaneseLyrics(it) }
        return CandidateFilter(kept, dropped.size, reasonOf(dropped))
    }

    /** 弾いた候補の理由（すべてローマ字なら「ローマ字のみ」）。 */
    private fun reasonOf(dropped: List<LyricsSong>): String? = when {
        dropped.isEmpty() -> null
        dropped.all { looksRomajiOnly(displayedText(it)) } -> "ローマ字のみ"
        else -> "日本語以外"
    }

    // ------------------------------------------------------------ 文字の判定

    /** 日本語の文字（ひらがな・カタカナ・漢字）を1文字でも含むか。 */
    fun hasJapanese(text: String): Boolean = anyCodePoint(text) { isJapaneseCodePoint(it) }

    /** かな（ひらがな・カタカナ。半角カナを含む）を1文字でも含むか。 */
    fun hasKana(text: String): Boolean = anyCodePoint(text) { isKanaCodePoint(it) }

    fun isJapaneseCodePoint(codePoint: Int): Boolean =
        isKanaCodePoint(codePoint) || isKanjiCodePoint(codePoint)

    /**
     * かなの文字か。
     *
     * 長音「ー」(U+30FC) と中黒「・」(U+30FB) は数えない。ローマ字の歌詞や
     * 中国語の訳詞に紛れても「日本語の歌詞がある」と誤判定しないため。
     */
    fun isKanaCodePoint(codePoint: Int): Boolean = when (codePoint) {
        in 0x3041..0x3096 -> true    // ひらがな（ぁ〜ゖ）
        in 0x309D..0x309F -> true    // ゝゞゟ
        in 0x30A1..0x30FA -> true    // カタカナ（ァ〜ヺ）
        in 0x30FD..0x30FF -> true    // ヽヾヿ
        in 0xFF66..0xFF9F -> true    // 半角カタカナ・半角の濁点
        else -> false
    }

    /** 漢字（CJK統合漢字・拡張A〜・互換漢字）か。 */
    fun isKanjiCodePoint(codePoint: Int): Boolean = when (codePoint) {
        in 0x3400..0x4DBF -> true    // 拡張A
        in 0x4E00..0x9FFF -> true    // 基本
        in 0xF900..0xFAFF -> true    // 互換漢字
        in 0x20000..0x3FFFF -> true  // 拡張B以降
        else -> false
    }

    private inline fun anyCodePoint(text: String, predicate: (Int) -> Boolean): Boolean {
        var i = 0
        while (i < text.length) {
            val codePoint = text.codePointAt(i)
            if (predicate(codePoint)) return true
            i += Character.charCount(codePoint)
        }
        return false
    }
}
