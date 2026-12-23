package com.umeonigiri.chargescreensaver.lyrics

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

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
        val submitterKeyId: String? = null,
        /** v2.3.0: `/lyrics?v=` の応答にある曲名・アーティスト名（無ければ null）。 */
        val title: String? = null,
        val artist: String? = null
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
            submitterKeyId = submitter?.optNonBlank("keyId"),
            title = data.optNonBlank("song"),
            artist = data.optNonBlank("artist")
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
 *
 * キャッシュミス時は 401（API キー必須）や 429 が返る（アプリはキーを持たないので
 * 呼び側が他の提供元へフォールバックする）。
 * v2.2.10: QQ Music / KuGou 向けの `/qq/getLyrics`・`/kugou/getLyrics` の読み取りは削除した。
 */
object BetterLyricsResponseParser {

    /** `/getLyrics` の JSON から TTML 本文を取り出す。 */
    fun parseTtml(body: String?): String? {
        if (body.isNullOrBlank()) return null
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
        return root.optString("ttml", "").takeIf { it.isNotBlank() }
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

    /**
     * v2.3.0: 応答の `meta.source`（実際の由来）。`id` / `name` / `url` のどれかがあれば返す。
     */
    data class Source(val id: String?, val name: String?, val url: String?)

    /** 応答 JSON から `meta.source` を読む（読めなければ null）。 */
    fun sourceOf(body: String?): Source? {
        if (body.isNullOrBlank()) return null
        val root = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val source = root.optJSONObject("meta")?.optJSONObject("source") ?: return null
        val id = source.optString("id", "").trim().takeIf { it.isNotEmpty() }
        val name = source.optString("name", "").trim().takeIf { it.isNotEmpty() }
        val url = source.optString("url", "").trim().takeIf { it.isNotEmpty() }
        if (id == null && name == null && url == null) return null
        return Source(id, name, url)
    }

    /**
     * v2.3.0: 除外すべき由来なら、その提供元名（`KuGou` / `QQ Music` / `NetEase`）を返す。
     *
     * v2.2.10 で削除した3社（QQ Music / NetEase / KuGou）に相当する値が lrcmux の
     * `meta.source`（id / name / url）に現れたら除外する。Deezer・YouTube Music などは通す。
     */
    fun excludedSourceLabel(sourceId: String?, sourceName: String?, sourceUrl: String?): String? {
        val id = sourceId?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val name = sourceName?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val url = sourceUrl?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val host = runCatching { java.net.URL(url).host.lowercase(Locale.ROOT) }.getOrDefault("")
        fun hostMatches(domain: String): Boolean =
            host == domain || host.endsWith("." + domain)
        fun urlHas(token: String): Boolean = url.contains(token)

        if (id.contains("kugou") || name.contains("kugou") || name.contains("酷狗") ||
            hostMatches("kugou.com") || urlHas("kugou")
        ) return "KuGou"

        if (id == "qq" || id.startsWith("qq") || id.contains("qqmusic") ||
            name == "qq" || name.contains("qq music") || name.contains("qqmusic") ||
            name.contains("qq音乐") || hostMatches("qq.com") || host == "y.qq.com"
        ) return "QQ Music"

        if (id.contains("netease") || id == "163" || id.startsWith("163") ||
            name.contains("netease") || name.contains("网易") ||
            hostMatches("163.com") || urlHas("music.163.com")
        ) return "NetEase"

        return null
    }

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
        val sourceId = source?.optString("id", "")?.trim()?.takeIf { it.isNotEmpty() }
        val sourceName = source?.optString("name", "")?.trim()?.takeIf { it.isNotEmpty() }
        val sourceUrl = source?.optString("url", "")?.trim()?.takeIf { it.startsWith("http", ignoreCase = true) }
        // v2.3.0: 削除した3社（KuGou / QQ Music / NetEase）に相当する由来は採用しない。
        if (excludedSourceLabel(sourceId, sourceName, sourceUrl) != null) return null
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
