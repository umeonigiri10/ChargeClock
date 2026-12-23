package com.umeonigiri.chargescreensaver.lyrics

import org.json.JSONArray
import org.json.JSONObject

/**
 * lrc.red の検索結果（`search.json`）を読む（v1.6.0）。
 *
 * ```json
 * {"hits":[{"isrc":"JPP301900716","title":"夜明けのテスト曲","artist":"Aozora Band","duration":261.013}, ...]}
 * ```
 * `isrc` をそのまま歌詞（`/s/{isrc}.ttml`）の取得に使う。曲の長さは秒（小数）なので秒に丸める。
 */
object LrcRedResponseParser {

    fun parseSearch(body: String?): List<LyricsCandidate> {
        if (body.isNullOrBlank()) return emptyList()
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return emptyList()
        return candidatesOf(root.optJSONArray("hits"))
    }

    fun candidatesOf(array: JSONArray?): List<LyricsCandidate> {
        if (array == null) return emptyList()
        val out = ArrayList<LyricsCandidate>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val isrc = item.optString("isrc", "").trim()
            if (isrc.isEmpty()) continue
            val title = item.optString("title", "").trim()
            if (title.isEmpty()) continue
            out += LyricsCandidate(
                id = isrc,
                title = title,
                artist = item.optString("artist", "").trim(),
                durationSec = item.optDouble("duration", 0.0).toInt()
            )
        }
        return out
    }
}

/**
 * AMLL TTML DB（api.amll.dev）の検索結果と歌詞を読む（v1.6.4）。
 *
 * 検索: `{"status":200,"data":{"items":[{"id":5525974925775713,"musicNames":["夜明けのテスト曲"],"artistNames":["Aozora Band"],
 *   "albumNames":["夜明けのテスト曲"],"ncmMusicIds":["1409311773"], ...}]}}`
 * 歌詞: `{"status":200,"data":{"lyrics":"<tt ...>...</tt>","format":"ttml", ...}}`
 *
 * 検索結果には**曲の長さが無い**ので [LyricsCandidate.durationSec] は 0（＝長さでの足切りはしない）。
 * 曲名・アーティストは配列で返る（別名・別バージョン）ので、リクエストに一番近い名前を採用する。
 */
object AmllResponseParser {

    fun parseSearch(body: String?, title: String = "", artist: String = ""): List<LyricsCandidate> {
        if (body.isNullOrBlank()) return emptyList()
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return emptyList()
        val items = root.optJSONObject("data")?.optJSONArray("items") ?: return emptyList()
        val out = ArrayList<LyricsCandidate>(items.length())
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val id = idOf(item) ?: continue
            val titles = names(item.optJSONArray("musicNames"))
            if (titles.isEmpty()) continue
            out += LyricsCandidate(
                id = id,
                title = bestTitle(titles, title),
                artist = names(item.optJSONArray("artistNames")).joinToString(", "),
                // 検索結果に曲の長さが無い（v1.6.4）
                durationSec = 0,
                // v2.2.9: TTML 投稿者の GitHub ユーザー名（取得できなければ null）。
                submitter = names(item.optJSONArray("authorUsernames")).firstOrNull()
            )
        }
        return out
    }

    /** `data.lyrics` の TTML 本文。TTML でなければ null。 */
    fun parseLyrics(body: String?): String? {
        if (body.isNullOrBlank()) return null
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val data = root.optJSONObject("data") ?: return null
        val format = data.optString("format", "")
        val lyrics = data.optString("lyrics", "").takeIf { it.isNotBlank() } ?: return null
        if (format.isNotBlank() && !format.equals("ttml", ignoreCase = true)) return null
        return lyrics.takeIf { it.contains("<tt", ignoreCase = true) }
    }

    /** `id` は 16桁の数値（JSON の number）。文字列で返ってきた場合も読む。 */
    private fun idOf(item: JSONObject): String? {
        val numeric = item.optLong("id", 0L)
        if (numeric > 0L) return numeric.toString()
        return item.optString("id", "").trim().takeIf { it.isNotEmpty() && it != "0" }
    }

    private fun names(array: JSONArray?): List<String> {
        if (array == null) return emptyList()
        val out = ArrayList<String>(array.length())
        for (i in 0 until array.length()) {
            val name = array.optString(i, "").trim()
            if (name.isNotEmpty()) out += name
        }
        return out
    }

    /** リクエストの曲名に一番近い別名を選ぶ（どれも合わなければ先頭）。 */
    private fun bestTitle(titles: List<String>, wanted: String): String {
        if (wanted.isBlank()) return titles.first()
        return titles.maxByOrNull { LyricsCandidateChooser.titlePoints(wanted, it) ?: -1 } ?: titles.first()
    }
}

/**
 * NetEase Cloud Music の検索結果と歌詞を読む（v1.6.0）。
 *
 * 検索: `{"result":{"songs":[{"id":1409311773,"name":"夜明けのテスト曲","artists":[{"name":"Aozora Band"}],"duration":261013}, ...]}}`
 * 歌詞: `{"yrc":{"lyric":"[830,4980](830,380,0)光(…" },"lrc":{"lyric":"[00:01.430]光のしずく…"}}`
 *
 * 単語同期（`yrc.lyric`）があればそれを優先し、無ければ従来の行同期（`lrc.lyric`）を使う。
 */
object NeteaseResponseParser {

    fun parseSearch(body: String?): List<LyricsCandidate> {
        if (body.isNullOrBlank()) return emptyList()
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return emptyList()
        val songs = root.optJSONObject("result")?.optJSONArray("songs") ?: return emptyList()
        val out = ArrayList<LyricsCandidate>(songs.length())
        for (i in 0 until songs.length()) {
            val song = songs.optJSONObject(i) ?: continue
            val id = song.optString("id", "").trim()
            if (id.isEmpty() || id == "0") continue
            val title = song.optString("name", "").trim()
            if (title.isEmpty()) continue
            out += LyricsCandidate(
                id = id,
                title = title,
                artist = artistNames(song.optJSONArray("artists")),
                // NetEase の duration はミリ秒
                durationSec = (song.optLong("duration", 0L) / 1000L).toInt()
            )
        }
        return out
    }

    /**
     * 歌詞のJSONから1曲ぶんの歌詞を作る。歌詞がまったく無ければ null。
     * 単語同期（YRC）→ 行同期（LRC）→ プレーン歌詞の順に見る。
     */
    fun parseLyric(
        body: String?,
        trackName: String = "",
        artistName: String = "",
        durationSec: Int = 0
    ): LyricsSong? {
        if (body.isNullOrBlank()) return null
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null

        // 歌詞が無い曲（インスト）はそう返す
        if (root.optBoolean("nolyric", false) || root.optBoolean("uncollected", false)) {
            return LyricsSong(
                synced = emptyList(),
                plain = null,
                instrumental = true,
                trackName = trackName,
                artistName = artistName,
                durationSec = durationSec,
                provider = LyricsProvider.NETEASE
            )
        }

        val yrc = lyricText(root, "yrc")
        val wordSynced = YrcParser.parse(yrc)
        if (wordSynced.any { !it.isInterlude }) {
            return LyricsSong(
                synced = wordSynced,
                plain = null,
                instrumental = false,
                trackName = trackName,
                artistName = artistName,
                durationSec = durationSec,
                provider = LyricsProvider.NETEASE
            )
        }

        val lrc = lyricText(root, "lrc")
        val lineSynced = LrcParser.parse(lrc)
        if (lineSynced.any { !it.isInterlude }) {
            return LyricsSong(
                synced = lineSynced,
                plain = null,
                instrumental = false,
                trackName = trackName,
                artistName = artistName,
                durationSec = durationSec,
                provider = LyricsProvider.NETEASE
            )
        }

        val plain = lrc?.takeIf { it.isNotBlank() }
        if (plain == null) return null
        return LyricsSong(
            synced = emptyList(),
            plain = plain,
            instrumental = false,
            trackName = trackName,
            artistName = artistName,
            durationSec = durationSec,
            provider = LyricsProvider.NETEASE
        )
    }

    private fun lyricText(root: JSONObject, key: String): String? =
        root.optJSONObject(key)?.optString("lyric", "")?.takeIf { it.isNotBlank() }

    private fun artistNames(artists: JSONArray?): String {
        if (artists == null) return ""
        val names = ArrayList<String>(artists.length())
        for (i in 0 until artists.length()) {
            val name = artists.optJSONObject(i)?.optString("name", "")?.trim().orEmpty()
            if (name.isNotEmpty()) names += name
        }
        return names.joinToString(", ")
    }
}


/**
 * Unison（unison.betterlyrics.org）の検索結果と歌詞を読む（試験追加）。
 *
 * 検索: `{"success":true,"data":[{"id":1584,"song":"Sample Track","artist":"Sample Artist",
 *   "album":"Sample Track","isrc":"JPPC01900265","lyrics":"<tt ...>","format":"ttml",
 *   "syncType":"richsync", ...}]}`
 * 歌詞: `{"success":true,"data":{"id":1584,"lyrics":"<tt ...>","format":"ttml", ...}}`
 * （どちらも 2026-12-12 に実際の API で確認した形）
 *
 * 検索結果に歌詞本文（`lyrics`）が入っていることが多く、そのときは2回目の通信なしで使える。
 * 曲の長さは返らないので [LyricsCandidate.durationSec] は 0（＝長さでの足切りはしない）。
 */
object UnisonResponseParser {

    /** 検索結果の1件。本文つきの候補は [lyrics] が入る。 */
    data class UnisonEntry(
        val id: String,
        val title: String,
        val artist: String,
        val format: String,
        val lyrics: String?,
        /** v2.2.9: 曲ページの ID（`https://unison.betterlyrics.org/song/<videoId>`）。 */
        val videoId: String? = null,
        /** v2.2.9: 投稿者名（`submitter.displayName`）。 */
        val submitterName: String? = null,
        /** v2.2.9: 投稿者のキー（`https://unison.betterlyrics.org/curator/<keyId>`）。 */
        val submitterKeyId: String? = null
    )

    /** v2.2.9: `/lyrics/{id}` の応答から取り出す歌詞と帰属情報。 */
    data class UnisonDetail(
        val lyrics: String,
        val format: String,
        val videoId: String? = null,
        val submitterName: String? = null,
        val submitterKeyId: String? = null
    )

    /** `/lyrics/search` の応答を読む。`success` が true でなければ空。 */
    fun parseSearch(body: String?): List<UnisonEntry> {
        if (body.isNullOrBlank()) return emptyList()
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return emptyList()
        if (!root.optBoolean("success", false)) return emptyList()
        val array = root.optJSONArray("data") ?: return emptyList()
        val out = ArrayList<UnisonEntry>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val id = item.optLong("id", -1L)
            if (id < 0) continue
            val title = item.optString("song", "").trim()
            if (title.isEmpty()) continue
            val submitter = item.optJSONObject("submitter")
            out += UnisonEntry(
                id = id.toString(),
                title = title,
                artist = item.optString("artist", "").trim(),
                format = item.optString("format", "").trim(),
                lyrics = item.optString("lyrics", "").takeIf { it.isNotBlank() },
                videoId = item.optNonBlank("videoId"),
                submitterName = submitter?.optNonBlank("displayName"),
                submitterKeyId = submitter?.optNonBlank("keyId")
            )
        }
        return out
    }

    /** `/lyrics/{id}` の応答から歌詞・形式・帰属情報を取り出す。読めなければ null。 */
    fun parseLyricsDetail(body: String?): UnisonDetail? {
        if (body.isNullOrBlank()) return null
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
        if (!root.optBoolean("success", false)) return null
        val data = root.optJSONObject("data") ?: return null
        val lyrics = data.optString("lyrics", "").takeIf { it.isNotBlank() } ?: return null
        val submitter = data.optJSONObject("submitter")
        return UnisonDetail(
            lyrics = lyrics,
            format = data.optString("format", "").trim(),
            videoId = data.optNonBlank("videoId"),
            submitterName = submitter?.optNonBlank("displayName"),
            submitterKeyId = submitter?.optNonBlank("keyId")
        )
    }

    /** `/lyrics/{id}` の応答から「歌詞本文」と「形式」のペア。読めなければ null。 */
    fun parseLyrics(body: String?): Pair<String, String>? =
        parseLyricsDetail(body)?.let { it.lyrics to it.format }

    private fun JSONObject.optNonBlank(key: String): String? =
        if (!has(key) || isNull(key)) null else optString(key, "").trim().takeIf { it.isNotEmpty() }
}

/**
 * Better Lyrics（api.betterlyrics.org）の応答を読む（v2.2.5）。
 *
 *  - `/getLyrics`: `{"ttml":"<tt ...>...</tt>"}`（単語同期の TTML）
 *  - `/qq/getLyrics`: `{"lyrics":"<?xml ...><QrcInfos>...<Lyric_1 LyricContent=\"...\"/>...","provider":"qq"}`
 *  - `/kugou/getLyrics`: `{"lyrics":"[00:01.67]...","provider":"kugou"}`（行同期の LRC）
 *
 * キャッシュミス時は 401（API キー必須）や 429 が返る（アプリはキーを持たないので
 * 呼び側が他の提供元へフォールバックする）。
 */
object BetterLyricsResponseParser {

    /** `/getLyrics` の JSON から TTML 本文を取り出す。 */
    fun parseTtml(body: String?): String? {
        if (body.isNullOrBlank()) return null
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
        return root.optString("ttml", "").takeIf { it.isNotBlank() }
    }

    /** `/qq/getLyrics`・`/kugou/getLyrics` の JSON から歌詞本文を取り出す。 */
    fun parseLyrics(body: String?): String? {
        if (body.isNullOrBlank()) return null
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
        return root.optString("lyrics", "").takeIf { it.isNotBlank() }
    }

    /**
     * QQ Music の QRC XML から `LyricContent="..."` 属性を取り出して復号する。
     * 属性の中に改行や XML エンティティが入るので `[^"]*` で DOT_MATCHES_ALL する。
     */
    fun extractQrcContent(xml: String?): String? {
        if (xml.isNullOrBlank()) return null
        val match = QRC_CONTENT.find(xml) ?: return null
        return decodeXmlEntities(match.groupValues[1]).takeIf { it.isNotBlank() }
    }

    /** XML の基本エンティティを戻す。`&amp;` は最後に戻す（二重復号を防ぐ）。 */
    fun decodeXmlEntities(value: String): String {
        if ('&' !in value) return value
        return value
            .replace("&#10;", "\n")
            .replace("&#13;", "\r")
            .replace("&#9;", "\t")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&#39;", "'")
            .replace("&amp;", "&")
    }

    private val QRC_CONTENT = Regex(
        "LyricContent\\s*=\\s*\"([^\"]*)\"",
        RegexOption.DOT_MATCHES_ALL
    )
}

/**
 * QQ Music の QRC（単語同期）を読む（v2.2.5）。
 *
 * 形式は YRC に似た `[行の開始ms,行の長さms](単語の開始ms,長さms)単語...` の行。
 * YRC との違い:
 *  - 英語などでは語間の空白が別のトークン ` (113,23)` として来る。空白だけのトークンは
 *    直前の語の末尾に付けて残す（歌詞テキストの語間を落とさない）。
 *  - 先頭にメタデータのノイズ行が混ざる（例:「曲名 - アーティスト」「词：…」「曲：…」「編曲：…」
 *    「Lyrics by：…」「Composed by：…」）。歌詞ではないので取り除く。
 *  - `[ti:]` `[ar:]` `[al:]` `[by:]` `[offset:]` `[kana:]` などのヘッダ行は `[数字,数字]` に
 *    一致しないので自然に読み飛ばされる。
 */
object QrcParser {

    private val LINE = Regex("""^\s*\[(\d{1,9}),(\d{1,9})\]\s?(.*)$""")
    private val WORD = Regex("""\((\d{1,9}),(\d{1,9})(?:,-?\d{1,3})?\)""")

    /** 「词：」「曲：」「編曲：」「Lyrics：」など、クレジット行の先頭。 */
    private val CREDIT_PREFIX = Regex(
        """^\s*(?:作词|作詞|作曲|编曲|編曲|词曲|詞曲|词|詞|曲|监制|監制|制作人|製作人|混音|母带|母帶|和声|和聲|录音|錄音|吉他|ベース|贝斯|鼓|弦乐|配唱|策划|统筹|出品人?|作詞作曲|Lyrics|Composer|Arranger|Producer|Written|Mixed|Mastered|Kana)\s*[:：]""",
        RegexOption.IGNORE_CASE
    )

    /** 英語の「Lyrics by：」「Composed by：」など。 */
    private val CREDIT_BY = Regex(
        """(?:lyrics|composed|arranged|written|produced|mixed|mastered|sung)\s+by\s*[:：]""",
        RegexOption.IGNORE_CASE
    )

    /** 「曲名 - アーティスト」の形のタイトル行。先頭の数行だけを対象にする。 */
    private val TITLE_ARTIST = Regex("""^(.+?)\s+[-–—]\s+(.+)$""")

    fun parse(raw: String?, title: String = "", artist: String = ""): List<LyricLine> {
        if (raw.isNullOrBlank()) return emptyList()
        val kept = ArrayList<String>()
        var qrcLines = 0
        for (rawLine in raw.lineSequence()) {
            // QQ の QRC は CRLF のことがある。末尾の \r は単語のテキストに混ざらないよう落とす。
            val line = rawLine.trimEnd('\r')
            val match = LINE.find(line) ?: continue
            val body = match.groupValues[3]
            val plain = body.replace(WORD, "").replace(Regex("""\s+"""), " ").trim()
            qrcLines++
            if (plain.isEmpty()) continue
            val leading = qrcLines <= 6
            val credit = CREDIT_PREFIX.containsMatchIn(plain) ||
                CREDIT_BY.containsMatchIn(plain) ||
                (leading && looksLikeTitleArtist(plain, title, artist))
            if (!credit) kept += line
        }
        if (kept.isEmpty()) return emptyList()
        val lines = ArrayList<LyricLine>(kept.size)
        for (line in kept) {
            val match = LINE.find(line) ?: continue
            val lineStart = match.groupValues[1].toLongOrNull() ?: continue
            val lineDuration = match.groupValues[2].toLongOrNull() ?: 0L
            val body = match.groupValues[3]
            val words = parseWords(body)
            // 単語の文字列と line.text の文字位置がずれないよう、単語はそのまま連結する。
            val text = if (words.isNotEmpty()) words.joinToString("") { it.text } else body.trim()
            if (text.isEmpty() && words.isEmpty()) continue
            lines += LyricLine(
                timeMs = lineStart,
                text = text,
                endMs = if (lineDuration > 0L) lineStart + lineDuration else -1L,
                words = words
            )
        }
        if (lines.isEmpty()) return emptyList()
        return lines.distinct().sortedBy { it.timeMs }
    }

    private fun looksLikeTitleArtist(plain: String, title: String, artist: String): Boolean {
        val match = TITLE_ARTIST.find(plain) ?: return false
        val left = match.groupValues[1].trim()
        val right = match.groupValues[2].trim()
        if (title.isBlank() && artist.isBlank()) return false
        val titleMatchesLeft = title.isNotBlank() &&
            (LyricsCandidateChooser.titlePoints(title, left) != null || compactStarts(title, left))
        val titleMatchesRight = title.isNotBlank() &&
            (LyricsCandidateChooser.titlePoints(title, right) != null || compactStarts(title, right))
        val artistMatchesRight = artist.isNotBlank() &&
            LyricsCandidateChooser.artistPoints(artist, right) > 0
        val artistMatchesLeft = artist.isNotBlank() &&
            LyricsCandidateChooser.artistPoints(artist, left) > 0
        // 「曲名 - アーティスト」の形で、どちらかが再生中の曲と合えばメタデータ行とみなす
        //   （表記ゆれでアーティスト名が合わないこともあるため、曲名側の一致だけでも十分）。
        return titleMatchesLeft || titleMatchesRight || artistMatchesRight || artistMatchesLeft
    }

    private fun compactStarts(title: String, candidate: String): Boolean {
        val a = LyricsCandidateChooser.compact(title)
        val b = LyricsCandidateChooser.compact(candidate)
        return a.isNotEmpty() && b.isNotEmpty() && (a.startsWith(b) || b.startsWith(a))
    }

    private fun parseWords(body: String): List<WordTiming> {
        val matches = WORD.findAll(body).toList()
        if (matches.isEmpty()) return emptyList()
        val words = ArrayList<WordTiming>(matches.size)
        val pending = StringBuilder()
        matches.forEachIndexed { index, match ->
            val start = match.groupValues[1].toLongOrNull() ?: return@forEachIndexed
            val duration = match.groupValues[2].toLongOrNull() ?: 0L
            val textEnd = matches.getOrNull(index + 1)?.range?.first ?: body.length
            val raw = body.substring(match.range.last + 1, textEnd)
            if (raw.isBlank()) {
                // 空白だけのトークン（英語の語間）は直前の語に付ける。先頭なら次の語の頭に付ける。
                if (words.isNotEmpty()) {
                    val last = words.removeAt(words.lastIndex)
                    words += last.copy(text = last.text + raw)
                } else {
                    pending.append(raw)
                }
            } else {
                val text = pending.toString() + raw
                pending.setLength(0)
                words += WordTiming(
                    startMs = start.coerceAtLeast(0L),
                    endMs = (start.coerceAtLeast(0L) + duration).coerceAtLeast(start.coerceAtLeast(0L)),
                    text = text
                )
            }
        }
        if (words.isEmpty()) return emptyList()
        return words.sortedBy { it.startMs }
    }
}

/**
 * lrcmux（api.lrcmux.dev）の JSON 応答を読む（v2.2.5）。
 *
 * ```
 * {"track":{"title":"...","artist":"...","duration":326,...},
 *  "meta":{"source":{"id":"deezer",...},"level":"word"},
 *  "lines":[{"text":"...","start":18800,"end":21900,
 *            "words":[{"text":"We're ","start":18800,"end":18887}, ...]}]}
 * ```
 * `words` は単語同期があるときだけ入る（行同期・プレーンでは省かれる）。
 * 表示テキストは単語の連結（末尾の空白を除いたもの）を優先し、単語の区切りと必ず一致させる。
 */
object LrcMuxResponseParser {

    fun parse(
        body: String?,
        fallbackTitle: String = "",
        fallbackArtist: String = "",
        fallbackDurationSec: Int = 0
    ): LyricsSong? {
        if (body.isNullOrBlank()) return null
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val array = root.optJSONArray("lines") ?: return null
        val lines = ArrayList<LyricLine>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val start = item.optLong("start", -1L)
            if (start < 0L) continue
            val end = item.optLong("end", -1L)
            val words = parseWords(item.optJSONArray("words"))
            val rawText = item.optString("text", "")
            // 単語の文字列と line.text の文字位置がずれないよう、単語はそのまま連結する。
            val text = if (words.isNotEmpty()) words.joinToString("") { it.text } else rawText
            if (text.isBlank() && words.isEmpty() && end <= start) continue
            lines += LyricLine(timeMs = start, text = text, endMs = end, words = words)
        }
        if (lines.none { !it.isInterlude }) return null
        val track = root.optJSONObject("track")
        val title = track?.optString("title", "").orEmpty().trim().takeIf { it.isNotEmpty() } ?: fallbackTitle
        val artist = track?.optString("artist", "").orEmpty().trim().takeIf { it.isNotEmpty() } ?: fallbackArtist
        val duration = track?.optInt("duration", 0)?.takeIf { it > 0 } ?: fallbackDurationSec
        // v2.2.9: meta.source{id,name,url} と track.isrc をメタデータとして保持する。
        val source = root.optJSONObject("meta")?.optJSONObject("source")
        val sourceName = source?.optString("name", "")?.trim()?.takeIf { it.isNotEmpty() }
        val sourceUrl = source?.optString("url", "")?.trim()?.takeIf { it.startsWith("http", ignoreCase = true) }
        val isrc = track?.optString("isrc", "")?.trim()?.takeIf { it.isNotEmpty() }
        return LyricsSong(
            synced = lines.sortedBy { it.timeMs },
            plain = null,
            instrumental = false,
            trackName = title,
            artistName = artist,
            durationSec = duration,
            provider = LyricsProvider.LRCMUX,
            metadata = LyricsMetadata.forProvider(LyricsProvider.LRCMUX).copy(
                songId = isrc,
                providerUrl = sourceUrl,
                sourceName = sourceName
            )
        )
    }

    private fun parseWords(array: JSONArray?): List<WordTiming> {
        if (array == null) return emptyList()
        val out = ArrayList<WordTiming>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val start = item.optLong("start", -1L)
            val text = item.optString("text", "")
            if (start < 0L || text.isEmpty()) continue
            val end = item.optLong("end", -1L).let { if (it < start) start else it }
            out += WordTiming(startMs = start, endMs = end, text = text)
        }
        return out.sortedBy { it.startMs }
    }
}
