package com.umeonigiri.chargescreensaver.lyrics

import java.util.Locale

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
 * v2.3.4: 日本語1行ごとにベトナム語訳・英訳・ローマ字などが交互に並ぶ
 * 「翻訳併記（バイリンガル）LRC」を検出する [isTranslationMixed] を追加した。
 * 以前は本文全体にかなを1文字でも含めば通していたため、バイリンガルLRCが
 * そのまま表示されていた（例: 日本語の歌詞1行ごとにベトナム語訳が交互に並ぶ LRC）。
 * 純日本語の候補があればそちらを優先し、純日本語が無いときだけ日本語行を抜き出して使う。
 * 同じ英詞フレーズの繰り返しや、数行だけ英詞が混ざる普通のJ-POPは誤って弾かない。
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
     * [cleaned] は翻訳混在の歌詞から外国語行を除外して使った件数（v2.3.4）。
     */
    data class CandidateFilter(
        val songs: List<LyricsSong>,
        val dropped: Int = 0,
        val reason: String? = null,
        val cleaned: Int = 0
    )

    // ------------------------------------------------------------ 翻訳混在の判定値（v2.3.4）

    /** これ未満の行数の歌詞は翻訳混在と判定しない（短い詞・テスト用の小さな本文を守る）。 */
    private const val MIXED_MIN_CONTENT_LINES = 8

    /** かなを含まない外国語行の割合がこれ以上なら翻訳併記を疑う。 */
    private const val MIXED_MIN_FOREIGN_RATIO = 0.30

    /** 重複を除いた外国語行がこれ未満なら翻訳併記とみなさない（同じ英詞の繰り返しを守る）。 */
    private const val MIXED_MIN_UNIQUE_FOREIGN_LINES = 4

    /** 日本語行と外国語行が同じタイムスタンプに重なった組がこれ以上なら翻訳併記。 */
    private const val MIXED_MIN_SAME_TIMESTAMP_PAIRS = 3

    /** ベトナム語・ハングル・キリル文字などの行がこれ以上なら翻訳併記。 */
    private const val MIXED_MIN_STRONG_SCRIPT_LINES = 3

    /** 同タイムスタンプでも特殊文字でもないとき、交互配置とみなす独自外国語行の割合。 */
    private const val MIXED_ALTERNATION_UNIQUE_RATIO = 0.35

    /** 交互配置とみなす日本語行⇄外国語行の切り替わり回数。 */
    private const val MIXED_MIN_ALTERNATIONS = 6

    /** クレジット行（`作词 : ...`・`Nhạc: ...` など）の目印。外国語行を抜いたときにも残さない。 */
    private val CREDIT_LINE = Regex("""^\s*[\p{L}\s]{1,24}[:：]""")

    // ------------------------------------------------------------ 曲の判定

    fun localeOf(title: String, artist: String): SongLocale = when {
        hasJapanese(title) -> SongLocale.JAPANESE_TITLE
        hasJapanese(artist) -> SongLocale.JAPANESE_ARTIST
        else -> SongLocale.FOREIGN
    }

    /**
     * その歌詞を今の規則で不採用にするか。
     * 邦楽（曲名に日本語）で、インスト曲ではなく、
     * 本文にかなを含まないもの・アーティスト名に日本語の無い翻訳併記のものを弾く（v2.3.4）。
     */
    fun rejects(song: LyricsSong, locale: SongLocale = SongLocale.JAPANESE_TITLE): Boolean =
        locale == SongLocale.JAPANESE_TITLE && !song.instrumental &&
            (!hasJapaneseLyrics(song) || isTranslationMixed(song))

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
     * v2.3.4: 翻訳併記の歌詞も、純日本語の候補があれば差し替えたいので true にする。
     */
    fun wantsJapaneseAlternative(song: LyricsSong, locale: SongLocale): Boolean =
        locale != SongLocale.FOREIGN && !song.instrumental &&
            (!hasJapaneseLyrics(song) || isTranslationMixed(song))

    /** 弾いた理由の短い表示（診断用）。 */
    fun rejectionReason(song: LyricsSong): String = when {
        isTranslationMixed(song) -> "翻訳混在"
        looksRomajiOnly(displayedText(song)) -> "ローマ字のみ"
        else -> "日本語の歌詞なし"
    }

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

    // ------------------------------------------------------------ 翻訳混在の判定（v2.3.4）

    /**
     * 日本語の歌詞に、翻訳・ローマ字などの外国語行が大量に混ざっているか。
     *
     * 目安（すべて満たすときだけ true。普通のJ-POPの数行の英詞は弾かない）:
     * 1. かなを含む日本語行があり、かなを含まない意味のある外国語行の割合が 30% 以上。
     * 2. 重複を除いた外国語行が 4 行以上（`努力 未来 a beautiful star` の 20 回繰り返しのような曲を守る）。
     * 3. 次のどれか:
     *    - 日本語行と外国語行が同じタイムスタンプに重なった組が 3 組以上（交互翻訳・ローマ字併記）
     *    - ベトナム語のダイアクリティカル文字・ハングル・キリル文字などのかな以外の文字の行が 3 行以上
     *    - 重複を除いた外国語行の割合が 35% 以上、かつ日本語行と外国語行の切り替わりが 6 回以上
     *
     * 例: 日本語行とベトナム語訳が交互に同タイムスタンプで並ぶもの、英語訳併記、
     * ローマ字ブロック併記は true。同じ英詞フレーズの繰り返しや掛け声は false。
     */
    fun isTranslationMixed(song: LyricsSong): Boolean {
        if (song.instrumental) return false
        val profile = mixedProfile(song)
        return profile.isMixed
    }

    /**
     * 翻訳混在の歌詞から、日本語の行（かなを含み、ベトナム語等の文字を含まない行）だけを残した
     * 歌詞を返す。純日本語の候補が無いときの最後の手段。残せる日本語行が無ければ null。
     * 間奏（本文が空の行）とタイミングはそのまま残す。
     */
    fun stripTranslationLines(song: LyricsSong): LyricsSong? {
        if (song.instrumental) return song
        val cleanedPlain = song.plain?.let { plain ->
            plain.lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() && isKeptJapaneseLine(it) }
                .joinToString("\n")
                .takeIf { it.isNotBlank() }
        }
        if (song.synced.isNotEmpty()) {
            val kept = song.synced.filter { it.isInterlude || isKeptJapaneseLine(it.text) }
            if (kept.none { !it.isInterlude }) return null
            return song.copy(synced = kept, plain = cleanedPlain)
        }
        if (cleanedPlain == null) return null
        return song.copy(plain = cleanedPlain)
    }

    private fun isKeptJapaneseLine(text: String): Boolean =
        hasKana(text) && !hasStrongForeignScript(text) && !CREDIT_LINE.containsMatchIn(text)

    private data class MixedProfile(
        val contentLines: Int = 0,
        val foreignLines: Int = 0,
        val uniqueForeignLines: Int = 0,
        val sameTimestampPairs: Int = 0,
        val strongForeignScriptLines: Int = 0,
        val alternations: Int = 0,
        val isMixed: Boolean = false
    )

    private data class TextLine(val timeMs: Long?, val text: String)

    private fun mixedProfile(song: LyricsSong): MixedProfile {
        val content = contentLinesOf(song).filter { anyCodePoint(it.text) { cp -> Character.isLetter(cp) } }
        val total = content.size
        if (total < MIXED_MIN_CONTENT_LINES) return MixedProfile()

        val japaneseFlags = BooleanArray(total)
        val meaningfulForeignFlags = BooleanArray(total)
        val uniqueForeign = HashSet<String>()
        var foreignLines = 0
        var strongLines = 0

        for (index in content.indices) {
            val text = content[index].text
            if (hasStrongForeignScript(text)) strongLines++
            val japanese = isJapaneseLine(text)
            japaneseFlags[index] = japanese
            if (japanese) continue
            if (!isMeaningfulForeignLine(text)) continue
            meaningfulForeignFlags[index] = true
            foreignLines++
            uniqueForeign += normalizeLine(text)
        }

        val japaneseLines = japaneseFlags.count { it }
        if (japaneseLines == 0 || foreignLines == 0) return MixedProfile()

        var alternations = 0
        for (index in 1 until total) {
            if (japaneseFlags[index] != japaneseFlags[index - 1]) alternations++
        }

        val japaneseTimes = HashSet<Long>()
        val foreignTimes = HashSet<Long>()
        for (index in content.indices) {
            val time = content[index].timeMs ?: continue
            if (japaneseFlags[index]) {
                japaneseTimes += time
            } else if (meaningfulForeignFlags[index]) {
                foreignTimes += time
            }
        }
        val sameTimestampPairs = japaneseTimes.count { it in foreignTimes }

        val foreignRatio = foreignLines.toDouble() / total
        val uniqueRatio = uniqueForeign.size.toDouble() / total
        val isMixed = foreignRatio >= MIXED_MIN_FOREIGN_RATIO &&
            uniqueForeign.size >= MIXED_MIN_UNIQUE_FOREIGN_LINES &&
            (
                sameTimestampPairs >= MIXED_MIN_SAME_TIMESTAMP_PAIRS ||
                    strongLines >= MIXED_MIN_STRONG_SCRIPT_LINES ||
                    (uniqueRatio >= MIXED_ALTERNATION_UNIQUE_RATIO && alternations >= MIXED_MIN_ALTERNATIONS)
                )

        return MixedProfile(
            contentLines = total,
            foreignLines = foreignLines,
            uniqueForeignLines = uniqueForeign.size,
            sameTimestampPairs = sameTimestampPairs,
            strongForeignScriptLines = strongLines,
            alternations = alternations,
            isMixed = isMixed
        )
    }

    private fun contentLinesOf(song: LyricsSong): List<TextLine> {
        val synced = song.synced
            .filterNot { it.isInterlude }
            .map { TextLine(it.timeMs, it.text) }
        if (synced.isNotEmpty()) return synced
        return song.plain.orEmpty()
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { TextLine(null, it) }
            .toList()
    }

    /** かなを含み、ベトナム語・ハングル等の強い外国語文字を含まない行を日本語行とみなす。 */
    private fun isJapaneseLine(text: String): Boolean =
        hasKana(text) && !hasStrongForeignScript(text)

    /** かなを含まない行のうち、短すぎる掛け声（`Oh` 等）を除いた意味のある外国語行か。 */
    private fun isMeaningfulForeignLine(text: String): Boolean {
        var latin = 0
        var other = 0
        var i = 0
        while (i < text.length) {
            val codePoint = text.codePointAt(i)
            if (Character.isLetter(codePoint)) {
                if (Character.UnicodeScript.of(codePoint) == Character.UnicodeScript.LATIN) {
                    latin++
                } else {
                    other++
                }
            }
            i += Character.charCount(codePoint)
        }
        return latin >= 4 || other >= 2
    }

    private fun normalizeLine(text: String): String = buildString {
        for (ch in text.lowercase(Locale.ROOT)) {
            if (ch.isLetterOrDigit()) append(ch)
        }
    }

    // ------------------------------------------------------------ 候補選び

    /**
     * 検索で返ってきた候補から、邦楽の日本語歌詞を優先した並びを作る。
     *
     * - 曲名に日本語（邦楽）: かなを含まない候補・翻訳併記の候補は、ほかに日本語の候補が無くても捨てる
     *   （ユーザーの「邦楽は日本語の歌詞だけ」という指定）。ただし翻訳併記しか無いときだけ、
     *   その中の日本語行を抜き出して最後の手段として使う（v2.3.4）。インスト曲は通す。
     * - アーティスト名だけ日本語: 純日本語の候補が1件でもあれば、かなを含まない候補・
     *   翻訳併記の候補を捨てる。1件も無ければ全員そのまま通す（全編英語詞の日本のアーティストを消さない）。
     * - 洋楽: 何も捨てない。
     */
    fun filterCandidates(songs: List<LyricsSong>, locale: SongLocale): CandidateFilter {
        if (songs.isEmpty() || locale == SongLocale.FOREIGN) return CandidateFilter(songs)
        val pure = songs.filter { it.instrumental || isPureJapaneseLyrics(it) }
        val mixed = songs.filter { isMixedJapaneseLyrics(it) }
        if (locale == SongLocale.JAPANESE_ARTIST) {
            if (pure.isEmpty()) return CandidateFilter(songs)
            val dropped = songs.filterNot { it.instrumental || isPureJapaneseLyrics(it) }
            return CandidateFilter(pure, dropped.size, reasonOf(dropped))
        }
        if (pure.isNotEmpty()) {
            val dropped = songs.filterNot { it.instrumental || isPureJapaneseLyrics(it) }
            return CandidateFilter(pure, dropped.size, reasonOf(dropped))
        }
        if (mixed.isNotEmpty()) {
            val cleaned = mixed.mapNotNull { stripTranslationLines(it) }
            if (cleaned.isNotEmpty()) {
                val dropped = songs.filter { song -> mixed.none { it === song } }
                return CandidateFilter(cleaned, dropped.size, reasonOf(dropped), cleaned = cleaned.size)
            }
        }
        val dropped = songs.filterNot { it.instrumental }
        return CandidateFilter(emptyList(), dropped.size, reasonOf(dropped))
    }

    private fun isPureJapaneseLyrics(song: LyricsSong): Boolean =
        song.instrumental || (hasJapaneseLyrics(song) && !isTranslationMixed(song))

    private fun isMixedJapaneseLyrics(song: LyricsSong): Boolean =
        !song.instrumental && hasJapaneseLyrics(song) && isTranslationMixed(song)

    /** 弾いた候補の理由（すべてローマ字なら「ローマ字のみ」）。 */
    private fun reasonOf(dropped: List<LyricsSong>): String? = when {
        dropped.isEmpty() -> null
        dropped.all { looksRomajiOnly(displayedText(it)) } -> "ローマ字のみ"
        dropped.all { isTranslationMixed(it) } -> "翻訳混在"
        dropped.all { isTranslationMixed(it) || looksRomajiOnly(displayedText(it)) } -> "翻訳混在・ローマ字"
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

    /**
     * ベトナム語特有のダイアクリティカル文字か（v2.3.4）。
     * ベトナム語の声調・母音記号が付いた文字（Latin Extended Additional U+1EA0〜U+1EF9）と
     * ă â đ ê ô ơ ư の各文字。フランス語などの é 単体は含めない。
     */
    fun isVietnameseCodePoint(codePoint: Int): Boolean = when (codePoint) {
        in 0x1EA0..0x1EF9 -> true
        0x0102, 0x0103 -> true // Ă ă
        0x0110, 0x0111 -> true // Đ đ
        0x00C2, 0x00E2 -> true // Â â
        0x00CA, 0x00EA -> true // Ê ê
        0x00D4, 0x00F4 -> true // Ô ô
        0x01A0, 0x01A1 -> true // Ơ ơ
        0x01AF, 0x01B0 -> true // Ư ư
        else -> false
    }

    /**
     * かな以外の強い外国語文字（ベトナム語の記号・ハングル・キリル文字・ギリシャ文字・
     * アラビア文字・ヘブライ文字・タイ文字・デーヴァナーガリー文字）を含むか（v2.3.4）。
     * 漢字は日本語と中国語の区別が付かないため含めない。
     */
    fun hasStrongForeignScript(text: String): Boolean = anyCodePoint(text) { codePoint ->
        isVietnameseCodePoint(codePoint) || when (Character.UnicodeScript.of(codePoint)) {
            Character.UnicodeScript.HANGUL,
            Character.UnicodeScript.CYRILLIC,
            Character.UnicodeScript.GREEK,
            Character.UnicodeScript.ARABIC,
            Character.UnicodeScript.HEBREW,
            Character.UnicodeScript.THAI,
            Character.UnicodeScript.DEVANAGARI -> true

            else -> false
        }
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
