package com.umeonigiri.chargescreensaver.lyrics

import java.util.Locale

/**
 * 歌詞の提供元（v1.6.0）。
 *
 * 1つの提供元だけでは曲のカバー率も精度も足りないため、3つを順番に試す。
 * どれを使ったかは画面のクレジット（`Lyrics by ...`）に出す。
 *
 * [attributionRequired] が true の提供元は、ユーザーがクレジット表示をOFFにしていても
 * 必ず表示する（lrc.red の利用条件）。
 */
enum class LyricsProvider(
    /** 設定画面に出す名前。 */
    val displayName: String,
    /** 画面に出すクレジット。 */
    val attributionLabel: String,
    /** クレジットをタップしたときに開くサイト。 */
    val siteUrl: String,
    /** 何を取れる提供元かの短い説明（設定画面用）。 */
    val description: String
) {
    LRC_RED(
        displayName = "LRC.RED",
        attributionLabel = "Lyrics by lrc.red",
        siteUrl = "https://lrc.red",
        description = "単語ごとのタイミング（カラオケ表示）。クレジット表示は必須"
    ),
    AMLL(
        displayName = "AMLL",
        attributionLabel = "Lyrics by AMLL",
        siteUrl = "https://amll.dev",
        description = "単語・文字ごとのタイミング（TTML）。アニソン・邦楽・中国語の曲に強い"
    ),
    BETTER_LYRICS(
        displayName = "Better Lyrics",
        attributionLabel = "Lyrics by Better Lyrics",
        siteUrl = "https://betterlyrics.org",
        description = "単語同期のTTML。キャッシュ済みの曲はAPIキー不要で取れる（v2.2.5）"
    ),
    UNISON(
        displayName = "Unison",
        attributionLabel = "Lyrics from Unison",
        siteUrl = "https://unison.betterlyrics.org/song/",
        description = "コミュニティ提供の単語同期（TTML）。曲数はまだ少なめ。クレジット表示は必須"
    ),
    QQ_MUSIC(
        displayName = "QQ Music",
        attributionLabel = "Lyrics by QQ Music",
        siteUrl = "https://y.qq.com",
        description = "単語同期（QRC）。Better Lyrics 経由で取得（v2.2.5）。※非公式ルート・規約上リスク要確認のため既定OFF（v2.2.9）"
    ),
    NETEASE(
        displayName = "NetEase Cloud Music",
        attributionLabel = "Lyrics by NetEase",
        siteUrl = "https://music.163.com",
        description = "単語同期（YRC）と行同期（LRC）。※非公式API・利用規約上リスクが高いため既定OFF（v2.2.9）"
    ),
    LRCLIB(
        displayName = "LRCLIB",
        attributionLabel = "Lyrics by LRCLIB",
        siteUrl = "https://lrclib.net",
        description = "行同期のオープンな歌詞データベース。英語圏の曲に強い"
    ),
    KUGOU(
        displayName = "KuGou",
        attributionLabel = "Lyrics by KuGou",
        siteUrl = "https://www.kugou.com",
        description = "行同期（LRC）。Better Lyrics 経由で取得（v2.2.5）。※非公式ルート・規約上リスク要確認のため既定OFF（v2.2.9）"
    ),
    LRCMUX(
        displayName = "lrcmux",
        attributionLabel = "Lyrics by lrcmux",
        siteUrl = "https://lrcmux.dev",
        description = "Deezer・KuGou・YouTube Music をまとめて検索。単語同期と行同期（v2.2.5）"
    ),
    LOCAL(
        displayName = "自分のファイル",
        attributionLabel = "自分の歌詞ファイル",
        siteUrl = "",
        description = "自分で取り込んだ .lrc / .ttml。取り込んだ曲にだけ出る"
    );

    /** クレジット表示をOFFにしていても必ず出すか（lrc.red・Unison は利用条件）。 */
    val attributionRequired: Boolean get() = this == LRC_RED || this == UNISON

    /**
     * v2.2.9: 利用規約の確認で既定OFF（設定で任意ON）とした提供元か。
     * QQ Music・NetEase・KuGou は非公式ルートで、各社の規約が無断利用・複製等を制限している
     * （docs/LYRICS_AUDIT.md 1-5〜1-7）。既定では自動の検索順に含めない。
     */
    val defaultOff: Boolean get() = this in OPT_IN_PROVIDERS

    /** シート・設定に添える注意書き（既定OFFの提供元のみ）。 */
    val riskCaution: String?
        get() = when (this) {
            QQ_MUSIC -> "非公式ルート・規約要確認（既定OFF）"
            NETEASE -> "非公式API・規約上リスク高（既定OFF）"
            KUGOU -> "非公式ルート・規約要確認（既定OFF）"
            else -> null
        }

    companion object {
        /**
         * すべての通信提供元の標準の並び（設定画面の一覧・並び替えに出す順）。
         * v2.2.9: 並び替え画面ですべての提供元を表示できるよう、既定で使う順とは分けた。
         */
        val ALL_ORDER: List<LyricsProvider> = listOf(
            LRC_RED,
            AMLL,
            BETTER_LYRICS,
            UNISON,
            QQ_MUSIC,
            NETEASE,
            LRCLIB,
            KUGOU,
            LRCMUX
        )

        /** v2.2.9: 既定OFF（設定で任意ON）の提供元。 */
        val OPT_IN_PROVIDERS: Set<LyricsProvider> = setOf(QQ_MUSIC, NETEASE, KUGOU)

        /**
         * 既定で検索する提供元（上から順に検索する）。
         * v2.2.9: 利用規約の確認で、QQ Music / NetEase / KuGou を既定OFF・既定の検索順から外した。
         * 残りは v2.2.8 までの順（LRC.RED → AMLL → Better Lyrics → Unison → LRCLIB → lrcmux）。
         */
        val DEFAULT_ORDER: List<LyricsProvider> = ALL_ORDER.filterNot { it in OPT_IN_PROVIDERS }

        /** 歌詞の切り替えシートなどに並べる、選べる提供元（通信する提供元だけ。自分のファイルは除く）。 */
        val SELECTABLE_ORDER: List<LyricsProvider> = ALL_ORDER

        /**
         * v1.6.3 までに存在した提供元。
         *
         * 保存されたON/OFFの文字列には「ONの提供元」しか書かれていないため、「OFFにした」と
         * 「その提供元がまだ存在しなかった」を区別できない。保存された優先順位に名前があるかで
         * 判断するための基準として持つ。
         */
        val LEGACY_PROVIDERS: List<LyricsProvider> = listOf(LRC_RED, NETEASE, LRCLIB)
    }
}

/**
 * 提供元の優先順位とON/OFFの保存形式（v1.6.0）。
 *
 * SharedPreferences には「名前をカンマで並べた文字列」で保存する。読むときに
 * 知らない名前を捨て、足りない提供元は既定の順番で末尾に補うので、
 * アプリを更新して提供元が増減しても壊れない。
 */
object LyricsProviderSettings {

    /** 保存された優先順位を読む。[raw] が無ければ全提供元の標準の順番（[LyricsProvider.ALL_ORDER]）。 */
    fun parseOrder(raw: String?): List<LyricsProvider> {
        if (raw.isNullOrBlank()) return LyricsProvider.ALL_ORDER
        val saved = savedOrder(raw)
        // 保存に無い提供元（新しく増えたもの）は、標準の並びでの位置へ差し込む（v1.6.4）。
        return withMissingProviders(saved)
    }

    /**
     * 保存されたON/OFFを読む。[raw] が無ければ既定ONの提供元だけ（v2.2.9: リスクの高い提供元は既定OFF）。
     *
     * v2.2.9: 新しく増えた提供元を自動でONにするのは [LyricsProvider.DEFAULT_ORDER]（既定ON）のものだけ。
     * 既定OFFの提供元（[LyricsProvider.OPT_IN_PROVIDERS]）は、保存文字列に明示的に含まれるときだけONになる。
     */
    fun parseEnabled(raw: String?, knownRaw: String? = null): Set<LyricsProvider> {
        if (raw == null) return LyricsProvider.DEFAULT_ORDER.toSet()
        // 「空文字」は「全部OFF」として扱う（1つも書かれていない＝全部OFF）。
        if (raw.isBlank()) return emptySet()
        val saved = raw.split(',')
            .mapNotNull { name -> providerOf(name) }
            .toSet()
        // v1.6.4: 保存時には存在しなかった新しい提供元は、既定でONにする。
        // 保存済みの優先順位（[knownRaw]）に名前がある提供元は「ユーザーがOFFにした」ものなので触らない。
        val known = if (knownRaw.isNullOrBlank()) {
            LyricsProvider.LEGACY_PROVIDERS.toSet()
        } else {
            savedOrder(knownRaw).toSet()
        }
        val introduced = LyricsProvider.DEFAULT_ORDER.filter { it !in known && it !in saved }
        return saved + introduced
    }

    fun encodeOrder(order: List<LyricsProvider>): String =
        parseOrder(order.joinToString(",") { it.name }).joinToString(",") { it.name }

    fun encodeEnabled(enabled: Set<LyricsProvider>): String =
        LyricsProvider.ALL_ORDER.filter { it in enabled }.joinToString(",") { it.name }

    /** 実際に検索する順番（ONの提供元だけを優先順位どおりに並べたもの）。 */
    fun active(order: List<LyricsProvider>, enabled: Set<LyricsProvider>): List<LyricsProvider> =
        parseOrder(order.joinToString(",") { it.name }).filter { it in enabled }

    /**
     * 優先順位を1つ上／下へ動かした並びを返す。
     * [provider] が端にあるときや含まれないときは、そのままの並びを返す。
     */
    fun move(order: List<LyricsProvider>, provider: LyricsProvider, delta: Int): List<LyricsProvider> {
        val current = parseOrder(order.joinToString(",") { it.name })
        val from = current.indexOf(provider)
        if (from < 0) return current
        val to = (from + delta).coerceIn(0, current.lastIndex)
        if (to == from) return current
        return current.toMutableList().also { it.add(to, it.removeAt(from)) }
    }

    /** 保存文字列に並んでいる提供元だけを読む（新しい提供元の自動補完はしない）。 */
    private fun savedOrder(raw: String): List<LyricsProvider> =
        raw.split(',')
            .mapNotNull { name -> providerOf(name) }
            .distinct()

    /**
     * 保存に無い提供元を、既定の並び（[LyricsProvider.DEFAULT_ORDER]）に沿った位置へ差し込む。
     *
     * 既定の並びで自分の1つ前の提供元が保存にあれば、その直後に入れる（AMLL なら LRC_RED の次）。
     * 前が無ければ、自分より後ろで保存にある最初の提供元の手前へ。どちらも無ければ末尾。
     * 例えば保存が `LRC_RED,NETEASE,LRCLIB`（v1.6.3）なら AMLL は LRC_RED の次に入り、
     * 新規インストールと同じ `LRC_RED,AMLL,NETEASE,LRCLIB` になる。
     */
    private fun withMissingProviders(saved: List<LyricsProvider>): List<LyricsProvider> {
        val order = saved.toMutableList()
        val default = LyricsProvider.ALL_ORDER
        default.forEach { provider ->
            if (provider in order) return@forEach
            val previous = default.takeWhile { it != provider }.lastOrNull { it in order }
            val index = if (previous != null) {
                order.indexOf(previous) + 1
            } else {
                val next = default.dropWhile { it != provider }.drop(1)
                next.firstNotNullOfOrNull { later -> order.indexOf(later).takeIf { it >= 0 } }
                    ?: order.size
            }
            order.add(index, provider)
        }
        return order
    }

    private fun providerOf(name: String): LyricsProvider? =
        name.trim().takeIf { it.isNotEmpty() }?.let { value ->
            runCatching { LyricsProvider.valueOf(value.uppercase(Locale.ROOT)) }.getOrNull()
        }

    /** 保存された名前から提供元を戻す（キャッシュの読み戻し用）。不明なら [fallback]。 */
    fun parseProvider(name: String?, fallback: LyricsProvider = LyricsProvider.LRCLIB): LyricsProvider =
        name?.let { providerOf(it) } ?: fallback
}

/**
 * 提供元の検索結果1件（曲そのものではなく「候補」）。
 *
 * LRC.RED は ISRC、NetEase は曲IDを [id] に入れる。
 */
data class LyricsCandidate(
    val id: String,
    val title: String,
    val artist: String,
    val durationSec: Int = 0,
    /** v2.2.9: 投稿者名（AMLL の authorUsernames。無ければ null）。 */
    val submitter: String? = null
)

/**
 * 検索結果から、再生中の曲に一番近い1件を選ぶ（v1.6.0）。
 *
 * 曲名が一致することを必須にし、アーティスト名と曲の長さで並べ替える。
 * 同じ曲でも「- From THE FIRST TAKE」「(Cover ...)」のような別バージョンが混ざるため、
 * 曲名の完全一致を最も重く見る。
 */
object LyricsCandidateChooser {

    /** 曲の長さがこれ以上違う候補は、別の曲として捨てる（v2.1.6: 60→40秒に厳格化）。 */
    const val MAX_DURATION_DIFF_SEC = 40

    /** 曲名が完全一致でない候補は、この秒数より長さが離れていたら別の曲とみなす（v2.1.6）。 */
    const val STRICT_DURATION_DIFF_SEC = 12

    /** 部分一致を許す曲名の最短の長さ（圧縮形の文字数・v2.1.6）。短い曲名は完全一致だけにする。 */
    const val MIN_PARTIAL_TITLE_CHARS = 4

    /** 部分一致を許すアーティスト名の最短の長さ（圧縮形の文字数・v2.1.6）。 */
    const val MIN_PARTIAL_ARTIST_CHARS = 3

    /** 1回の検索で歌詞を取りに行く候補の最大数（v1.6.4）。 */
    const val MAX_CANDIDATE_TRIES = 3

    fun choose(
        candidates: List<LyricsCandidate>,
        title: String,
        artist: String,
        durationSec: Int
    ): LyricsCandidate? = rank(candidates, title, artist, durationSec, limit = 1).firstOrNull()

    /**
     * 相性の良い順に並べた候補を返す（v1.6.4）。
     *
     * v2.1.6: 誤って別の曲を採用しないよう厳格化。
     *  - 再生中のアーティスト名が分かるときは、アーティストが一致（完全・別名の一致または
     *    区切りのある部分一致）しない候補を捨てる。
     *    （例: ILLIT『It's Me』に、別アーティストの『It's Me』が返ってきても採用しない）
     *  - 短い曲名は部分一致で拾わない（完全一致のみ）。
     *  - 曲名が部分一致だけの候補は、アーティストが完全一致するときに限る。
     *  - 長さが大きく離れた候補は、曲名が完全一致でなければ捨てる。
     */
    fun rank(
        candidates: List<LyricsCandidate>,
        title: String,
        artist: String,
        durationSec: Int,
        limit: Int = MAX_CANDIDATE_TRIES
    ): List<LyricsCandidate> {
        if (candidates.isEmpty() || title.isBlank() || limit <= 0) return emptyList()
        val artistWanted = artist.isNotBlank()
        val scored = candidates.mapNotNull { candidate ->
            val titleScore = titlePoints(title, candidate.title) ?: return@mapNotNull null
            val artistScore = artistPoints(artist, candidate.artist)
            // v2.1.6: アーティスト不一致は別曲として除外（空のアーティストも不一致扱い）。
            if (artistWanted && artistScore == 0) return@mapNotNull null
            // v2.1.6: 曲名が部分一致（contains）だけの候補は、アーティストが完全一致のときだけ。
            if (titleScore == 1 && artistWanted && artistScore < 2) return@mapNotNull null
            val diff = durationDiff(durationSec, candidate.durationSec)
            if (diff != null && diff > MAX_DURATION_DIFF_SEC) return@mapNotNull null
            // v2.1.6: 曲名が完全一致でないのに長さが離れている候補は別曲とみなす。
            if (diff != null && diff > STRICT_DURATION_DIFF_SEC && titleScore < 3) return@mapNotNull null
            val durationPoints = when {
                diff == null -> 1
                diff <= 3 -> 3
                diff <= 8 -> 2
                diff <= 20 -> 1
                else -> 0
            }
            Triple(candidate, titleScore * 2 + artistScore * 2 + durationPoints, diff ?: Int.MAX_VALUE)
        }
        // 点が高い → 曲の長さが近い → 検索結果で先に来たもの、の順で選ぶ。
        val comparator = compareBy<Triple<LyricsCandidate, Int, Int>> { it.second }
            .thenByDescending { it.third }
            .thenByDescending { candidates.indexOf(it.first) }
        return scored.sortedWith(comparator.reversed())
            .take(limit)
            .map { it.first }
    }

    /**
     * 曲名の一致度。0 は「別の曲」、3 が完全一致。v2.1.6: 短い曲名の部分一致を禁止。
     */
    fun titlePoints(wanted: String, found: String): Int? {
        val an = normalize(wanted)
        val bn = normalize(found)
        if (an.isEmpty() || bn.isEmpty()) return null
        val a = compact(an)
        val b = compact(bn)
        if (a.isEmpty() || b.isEmpty()) return null
        if (a == b) return 3
        // 短い曲名は部分一致で拾わない（"Me" が "It's Me" に当たるのを防ぐ）。
        if (minOf(a.length, b.length) < MIN_PARTIAL_TITLE_CHARS) return null
        // 単語の境界で一致しているときだけ部分一致を認める（"Idol" と "Idolmaster" を分ける）。
        if (!containsAsWord(bn, an) && !containsAsWord(an, bn)) return null
        return if (bn.startsWith(an) || an.startsWith(bn)) 2 else 1
    }

    /**
     * アーティスト名の一致度。0〜2（「A, B」や「A feat. B」の連名も拾う）。
     * v2.1.6: 空のアーティストや別アーティストは 0。短い部分文字列での偶然一致を避ける。
     */
    fun artistPoints(wanted: String, found: String): Int {
        val an = normalize(wanted)
        val bn = normalize(found)
        val a = compact(an)
        val b = compact(bn)
        if (a.isEmpty() || b.isEmpty()) return 0
        if (a == b) return 2
        val wantedParts = artistAliasParts(an)
        val foundParts = artistAliasParts(bn)
        var best = 0
        for (wp in wantedParts) {
            for (fp in foundParts) {
                best = maxOf(best, artistPartLevel(wp, fp))
                if (best == 2) return 2
            }
        }
        if (best == 0) best = artistPartLevel(an, bn)
        return best
    }

    /** アーティスト名が一致しているか（v2.1.6）。 */
    fun artistMatches(wanted: String, found: String): Boolean = artistPoints(wanted, found) > 0

    /**
     * 単独ソースの歌詞（他提供元で裏が取れなかったもの）を採用してよいだけの
     * メタデータ一致があるか（v2.1.6）。曲名とアーティストの両方が一致していること。
     */
    fun metadataIsStrong(title: String, artist: String, foundTitle: String, foundArtist: String): Boolean {
        val titleScore = titlePoints(title, foundTitle) ?: return false
        val artistScore = if (artist.isBlank()) 1 else artistPoints(artist, foundArtist)
        if (titleScore >= 2 && artistScore >= 2) return true
        return titleScore == 3 && artistScore >= 1
    }

    /**
     * 保存済み（キャッシュ）の歌詞が、再生中の曲とアーティスト不一致でないか（v2.1.6）。
     * 判定材料（保存されたアーティスト名）が無いときは通す。
     */
    fun isDifferentArtist(artist: String, foundArtist: String): Boolean {
        if (artist.isBlank() || foundArtist.isBlank()) return false
        return artistPoints(artist, foundArtist) == 0
    }

    private fun artistAliasParts(normalized: String): List<String> {
        val parts = normalized.split(ARTIST_SEPARATOR)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        return if (parts.isEmpty()) listOf(normalized) else listOf(normalized) + parts
    }

    private fun artistPartLevel(wantedPart: String, foundPart: String): Int {
        val a = compact(wantedPart)
        val b = compact(foundPart)
        if (a.isEmpty() || b.isEmpty()) return 0
        if (a == b) return 2
        if (minOf(a.length, b.length) < MIN_PARTIAL_ARTIST_CHARS) return 0
        return if (containsAsWord(foundPart, wantedPart) || containsAsWord(wantedPart, foundPart)) 1 else 0
    }

    /**
     * 曲名・アーティスト名の表記ゆれをならす（大小文字・前後の空白・連続空白・
     * 全角/半角・アポストロフィの種類）。
     */
    fun normalize(value: String): String =
        java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFKC)
            .trim()
            .lowercase(Locale.ROOT)
            .replace('\u2019', '\'')
            .replace('\u2018', '\'')
            .replace('`', '\'')
            .replace(Regex("""\s+"""), " ")

    /** 記号・空白を落とした比較用の形（曲名やアーティストの一致判定に使う）。 */
    fun compact(value: String): String =
        normalize(value).filter { it.isLetterOrDigit() }

    /** [needle] が [haystack] の中に、単語の境界で現れるか。 */
    private fun containsAsWord(haystack: String, needle: String): Boolean {
        val target = needle.trim()
        if (target.isEmpty()) return false
        var from = 0
        while (true) {
            val index = haystack.indexOf(target, from)
            if (index < 0) return false
            val before = haystack.getOrNull(index - 1)
            val after = haystack.getOrNull(index + target.length)
            val okBefore = before == null || !before.isLetterOrDigit()
            val okAfter = after == null || !after.isLetterOrDigit()
            if (okBefore && okAfter) return true
            from = index + 1
        }
    }

    private fun durationDiff(wantedSec: Int, foundSec: Int): Int? =
        if (wantedSec <= 0 || foundSec <= 0) null else kotlin.math.abs(wantedSec - foundSec)

    private val ARTIST_SEPARATOR = Regex(
        """[,，、/&＆;；×]|\s+(?:feat\.?|ft\.?|with)\s+""",
        RegexOption.IGNORE_CASE
    )
}

/**
 * 単語ごとのタイミングから、いま何割まで歌ったかを決める（v1.6.0）。
 *
 * 歌い終わった単語は明るく（1.0）、これからの単語は控えめ（[DIM_ALPHA]）、
 * 歌っている最中の単語は進行率に応じてその間を滑らかに埋める。
 *
 * v1.6.2: カラオケ風に「文字が左から塗りつぶされていく」表示のため、
 *  - [progressAt]（0f..1f の進行率）を追加し、
 *  - 未唱の濃さを 0.40 → 0.32 に下げて既唱とのコントラストをくっきりさせ、
 *  - 塗りつぶしの境目をぼかす幅 [WIPE_FEATHER] と、発声中の単語の浮き上がり [liftAt] を足した。
 *
 * v1.6.3: 日本語の歌詞が文節（数文字）単位でしか時刻を持たないため、
 *  - [charLevelWords] で CJK のトークンを1文字ずつに割り、
 *  - [featherFor] で1文字でも境目が柔らかく見えるようぼかし幅を広げた。
 */
object WordHighlight {

    /** まだ歌っていない単語の濃さ（v1.6.2: 0.40 → 0.32）。 */
    const val DIM_ALPHA = 0.32f

    /**
     * 塗りつぶしの境目をぼかす幅（トークンの描画幅に対する割合）。
     * v1.6.2 は 0.10 だったが、1文字ずつに割ると幅が十数dpしかなく、
     * 境目が1〜2dpの直線になってパキッと切れて見えたため v1.6.3 で 0.30 に広げた。
     * 長い英単語は [WIPE_FEATHER_LONG] まで狭める（[featherFor]）。
     */
    const val WIPE_FEATHER = 0.30f

    /** 長いトークン（6文字以上）のぼかし幅。英単語がにじんで見えないようにする。v1.6.3 */
    const val WIPE_FEATHER_LONG = 0.12f

    /** 発声中の単語が浮き上がりきるまでの時間（ミリ秒。速度0.75倍にする前の値）。v1.6.2 */
    const val LIFT_RAMP_MS = 90L

    /**
     * 曲の頭からの位置 [positionMs] で、その単語をどこまで歌ったか（0f..1f）。
     * 歌い始めより前は 0f、歌い終わり以降は 1f。0ms 幅の単語でも 0除算しない。
     */
    fun progressAt(word: WordTiming, positionMs: Long): Float {
        if (positionMs <= word.startMs) return 0f
        if (positionMs >= word.endMs) return 1f
        val span = (word.endMs - word.startMs).coerceAtLeast(1L)
        return ((positionMs - word.startMs).toFloat() / span).coerceIn(0f, 1f)
    }

    /**
     * 進行率を、未唱 [DIM_ALPHA] 〜既唱 1.0 の均一な濃さに写す。
     * 左→右ワイプを使えないとき（幅0px・空白だけの単語など）のフォールバック用。
     */
    fun alphaAt(word: WordTiming, positionMs: Long): Float =
        DIM_ALPHA + (1f - DIM_ALPHA) * progressAt(word, positionMs)

    /**
     * 歌っている最中の単語だけ 0f..1f の「浮き上がり量」を返す（v1.6.2）。
     * 単語の頭と尻で [rampMs] かけて 0→1→0 と滑らかに上下させ（smoothstep）、
     * 歌っていない単語は 0f のまま。単語が短いときは区間の半分までに縮める。
     */
    fun liftAt(word: WordTiming, positionMs: Long, rampMs: Long = LIFT_RAMP_MS): Float {
        if (positionMs <= word.startMs || positionMs >= word.endMs) return 0f
        val span = (word.endMs - word.startMs).coerceAtLeast(1L)
        val ramp = rampMs.coerceAtMost(span / 2).coerceAtLeast(1L)
        val elapsed = positionMs - word.startMs
        val remaining = word.endMs - positionMs
        val linear = when {
            elapsed < ramp -> elapsed.toFloat() / ramp
            remaining < ramp -> remaining.toFloat() / ramp
            else -> 1f
        }.coerceIn(0f, 1f)
        return linear * linear * (3f - 2f * linear)
    }

    /**
     * トークンの文字数に応じたぼかし幅を返す（v1.6.3）。
     *
     * 1〜2文字（日本語を1文字ずつに割ったもの）は [WIPE_FEATHER]、
     * 6文字以上は [WIPE_FEATHER_LONG]、そのあいだは直線でつなぐ。
     * 同じ割合でも、幅の狭い1文字では数dpの柔らかい境目になり、
     * 幅の広い英単語ではぼやけすぎずに済む。
     */
    fun featherFor(length: Int): Float {
        if (length <= 2) return WIPE_FEATHER
        if (length >= 6) return WIPE_FEATHER_LONG
        val t = (length - 2).toFloat() / 4f
        return WIPE_FEATHER + (WIPE_FEATHER_LONG - WIPE_FEATHER) * t
    }

    /**
     * 左→右ワイプの色の停止位置（0f..1f の4つ）を返す（v1.6.2）。
     * 先頭から [progress] までが既唱、そこから [feather] 幅で未唱へ繋ぐ。
     * まだ歌っていない（0f 以下）・歌い終わった（1f 以上）ときは null（単色でよい）。
     */
    fun wipeStops(progress: Float, feather: Float = WIPE_FEATHER): FloatArray? {
        if (progress <= 0f || progress >= 1f) return null
        val half = (feather.coerceAtLeast(0f) / 2f)
        val solidEnd = (progress - half).coerceIn(0f, 1f)
        val dimStart = (progress + half).coerceIn(0f, 1f)
        return floatArrayOf(0f, solidEnd, dimStart, 1f)
    }

    /** 曲の頭からの位置 [positionMs] で、その行の単語が1つでも歌い始めているか。 */
    fun started(line: LyricLine, positionMs: Long): Boolean =
        line.words.any { it.startMs <= positionMs }

    /**
     * 単語の並びを、行全体の文字列に戻す（前後の空白だけ落とす）。
     * 単語の間の空白（英語の語間など）はそのまま残す。
     */
    fun joinedText(words: List<WordTiming>): String =
        words.joinToString("") { it.text }.trim()

    /**
     * 日本語（CJK）のトークンを1文字ずつに割る（v1.6.3）。
     *
     * lrc.red の TTML は `<span begin="48.577" end="49.537">静かに</span>` のように
     * 数文字の塊（文節・フレーズ）で時刻を持つため、そのままだと塊ごとに色が変わって
     * 「変なところで切れて」見えていた。塊の区間を文字数で均等に分け、1文字ずつ
     * 左から塗りつぶされるようにする。
     *
     * - 英単語（ASCII英字＋数字＋アポストロフィ等）は割らず、単語のまま残す。
     * - 日本語と英単語が混ざるトークン（「YouTubeで」など）は、英単語を1つの塊、
     *   日本語を1文字ずつに分ける。
     * - 空白・約物は直前の文字に付ける（空白だけの独立トークンを作らない）。
     * - 歌詞キャッシュ（`LyricsCache` v3）の形式は変えず、表示する直前にこの関数を通す。
     */
    fun charLevelWords(words: List<WordTiming>): List<WordTiming> {
        if (words.isEmpty()) return words
        var changed = false
        val out = ArrayList<WordTiming>(words.size * 2)
        words.forEach { word ->
            val units = splitUnits(word.text)
            if (units.size <= 1) {
                out += word
                return@forEach
            }
            changed = true
            val span = (word.endMs - word.startMs).coerceAtLeast(0L)
            val count = units.size
            units.forEachIndexed { index, unit ->
                // 端数は切り捨てで配るが、最後の文字の終わりだけは元の終わりに合わせる。
                val start = word.startMs + span * index / count
                val end = word.startMs + span * (index + 1) / count
                out += WordTiming(startMs = start, endMs = end, text = unit)
            }
        }
        return if (changed) out else words
    }

    /**
     * トークンを「1文字ずつの単位」に分ける。日本語（CJK）を含まないトークンは
     * そのまま1つの単位として返す（＝英単語は割らない）。
     */
    fun splitUnits(text: String): List<String> {
        if (text.isEmpty()) return emptyList()
        if (!containsCjk(text)) return listOf(text)
        val units = ArrayList<String>()
        val leading = StringBuilder()
        graphemes(text).forEach { cluster ->
            val first = cluster.codePointAt(0)
            val last = units.lastOrNull()
            when {
                cluster.isBlank() -> {
                    // 空白は直前の文字に付ける（トークンの先頭に来たときは次の文字に付ける）。
                    if (last == null) leading.append(cluster)
                    else units[units.lastIndex] = last + cluster
                }

                last != null && isLatinWordCodePoint(first) &&
                    !last.last().isWhitespace() && isLatinWordCodePoint(last.codePointAt(0)) -> {
                    // 英単語の途中（Look → Look）はまとめたまま。
                    units[units.lastIndex] = last + cluster
                }

                else -> units += leading.toString() + cluster
            }
        }
        if (units.isEmpty()) return listOf(text)
        return units
    }

    /**
     * 言語に関係なく、トークンを書記素（見た目の1文字）ごとの単位に分ける（v1.9.31）。
     *
     * 依頼「日本語・英語など、言語に関係なく1文字単位で上昇させる」「英語でも単語全体が
     * 一気に浮き上がらないようにする」への対応。色付け（[charLevelWords]）は従来どおり
     * 英単語を割らないが、ロングトーンなどの文字単位アニメーションの時刻は、この関数で
     * 英単語も1文字ずつに分けてから単語の `startMs`〜`endMs` を文字数で配分する。
     *
     * - 英単語も1文字ずつ（`Look` → `L`, `o`, `o`, `k`）に分ける。
     * - 絵文字の合成・濁点の結合・サロゲートペアは書記素の単位のまま割らない。
     * - 空白は直前の単位に付ける（先頭の空白だけは次の単位に付ける）。
     *   空白だけのトークンは、そのまま1つの単位として返す。
     */
    fun graphemeUnits(text: String): List<String> {
        if (text.isEmpty()) return emptyList()
        val units = ArrayList<String>(text.length)
        val leading = StringBuilder()
        graphemes(text).forEach { cluster ->
            if (cluster.isBlank()) {
                if (units.isEmpty()) leading.append(cluster)
                else units[units.lastIndex] = units.last() + cluster
            } else {
                units += leading.toString() + cluster
                leading.setLength(0)
            }
        }
        if (units.isEmpty()) return listOf(text)
        if (leading.isNotEmpty()) units[units.lastIndex] = units.last() + leading
        return units
    }

    /** 書記素（見た目の1文字）ごとに分ける。絵文字の合成や濁点の結合を割らない。 */
    private fun graphemes(text: String): List<String> {
        val iterator = java.text.BreakIterator.getCharacterInstance()
        iterator.setText(text)
        val clusters = ArrayList<String>(text.length)
        var start = iterator.first()
        var end = iterator.next()
        while (end != java.text.BreakIterator.DONE) {
            clusters += text.substring(start, end)
            start = end
            end = iterator.next()
        }
        return clusters
    }

    private fun containsCjk(text: String): Boolean {
        var i = 0
        while (i < text.length) {
            val codePoint = text.codePointAt(i)
            if (isCjkCodePoint(codePoint)) return true
            i += Character.charCount(codePoint)
        }
        return false
    }

    /** 日本語・CJK（ひらがな・カタカナ・漢字・ハングル・全角の記号）の文字か。 */
    fun isCjkCodePoint(codePoint: Int): Boolean = when (codePoint) {
        in 0x1100..0x11FF -> true    // ハングルの字母
        in 0x2E80..0x2EFF -> true    // CJK の部首
        in 0x3000..0x303F -> true    // 和文の記号（、。「」など）
        in 0x3040..0x30FF -> true    // ひらがな・カタカナ（ー・ゝ を含む）
        in 0x3100..0x312F -> true    // 注音符号
        in 0x31F0..0x31FF -> true    // カタカナの小書き
        in 0x3400..0x4DBF -> true    // 漢字（拡張A）
        in 0x4E00..0x9FFF -> true    // 漢字
        in 0xA960..0xA97F -> true    // ハングル（拡張A）
        in 0xAC00..0xD7AF -> true    // ハングルの音節
        in 0xF900..0xFAFF -> true    // 互換漢字
        in 0xFE30..0xFE4F -> true    // CJK の互換形（縦書きの約物など）
        in 0xFF00..0xFF60 -> true    // 全角形（Ａ・！・？など）
        in 0xFF66..0xFF9F -> true    // 半角カタカナ・半角の濁点
        in 0x20000..0x3FFFF -> true  // 漢字（拡張B以降）
        else -> false
    }

    /** 英単語の一部とみなす文字（ASCII英数字とアポストロフィ・ハイフン）。 */
    private fun isLatinWordCodePoint(codePoint: Int): Boolean =
        codePoint in '0'.code..'9'.code ||
            codePoint in 'A'.code..'Z'.code ||
            codePoint in 'a'.code..'z'.code ||
            codePoint == '\''.code ||
            codePoint == '\u2019'.code ||
            codePoint == '-'.code
}

