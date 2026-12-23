package com.umeonigiri.chargescreensaver.lyrics

import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.Locale

/** 1曲ぶんの検索結果。 */
sealed interface LyricsLookup {
    /** 歌詞が見つかった（同期・プレーン・インスト曲のいずれか）。 */
    data class Found(val song: LyricsSong) : LyricsLookup

    /** どの提供元にもその曲が無い（見つからなかったことを覚えておく）。 */
    data object NotFound : LyricsLookup

    /** オフライン・タイムアウトなど、曲の有無が分からない状態。保存はしない。 */
    data object Unavailable : LyricsLookup
}

/** ディスクに保存する1件ぶんのキャッシュ。 */
data class LyricsCacheEntry(
    val fetchedAtMs: Long,
    val lookup: LyricsLookup
)

/**
 * キャッシュの読み書き形式と、曲キーの作り方。
 * Android に依存しないのでユニットテストで検証する。
 */
object LyricsCacheCodec {

    /**
     * 保存形式の版。
     * v2: 間奏（本文が空のタイムスタンプ行）を落とさずに保存する。
     * v3: 単語ごとのタイミング（v1.6.0）と提供元を保存する。v2 以前は取り直す。
     * v4: 行ごとの背景ボーカル（コーラス）を `b` に保存する（v1.9.12）。
     *     v3 のキャッシュも**そのまま読める**（背景ボーカルなしとして読む）。
     * v5: v2.1.6 で曲名・アーティストの厳格な一致判定と複数提供元の一致確認を入れたため、
     *     以前の判定で保存された（別曲が混ざりうる）キャッシュは読み捨てて取り直す。
     * v6: v2.2.9 で提供元メタデータ（`song.meta`: 曲 ID・曲ページ URL・投稿者名・
     *     投稿者プロフィール URL・元提供元名・取得日時・利用条件の確認状態）を保存する。
     *     v5 のキャッシュも**そのまま読める**（メタデータなしとして読む）。
     * v7: v2.3.0 で `song.meta.etag`（Unison の ETag。再検証の `If-None-Match` 用）を保存する。
     *     v5・v6 のキャッシュも**そのまま読める**（etag なしとして読む）。
     */
    private const val VERSION = 7

    /** 読める版（新しく書くのは [VERSION]）。v5〜v7 を読む（既存キャッシュを捨てない）。 */
    private val READABLE_VERSIONS = setOf(5, 6, 7)

    /** 見つかった歌詞は30日、見つからなかった記録は3日で捨てる。 */
    const val FOUND_TTL_MS = 30L * 24 * 60 * 60 * 1000
    const val NOT_FOUND_TTL_MS = 3L * 24 * 60 * 60 * 1000

    fun isFresh(entry: LyricsCacheEntry, nowMs: Long): Boolean {
        val ttl = when (entry.lookup) {
            is LyricsLookup.Found -> FOUND_TTL_MS
            LyricsLookup.NotFound -> NOT_FOUND_TTL_MS
            LyricsLookup.Unavailable -> 0L
        }
        val age = nowMs - entry.fetchedAtMs
        if (age < 0L || age >= ttl) return false
        // v2.2.9: Unison は投稿者クレジット（規約・期限 2027-02-07）が必須。
        //   メタデータの無い v5 キャッシュはヒットに使わず取り直す。
        val song = (entry.lookup as? LyricsLookup.Found)?.song
        if (song != null && song.provider == LyricsProvider.UNISON && song.metadata.submitter.isNullOrBlank()) {
            return false
        }
        // v2.3.0: lrcmux の保存済み結果が KuGou 等（削除済み3社相当）の由来ならヒットに使わない。
        if (song != null && song.provider == LyricsProvider.LRCMUX &&
            LrcMuxResponseParser.excludedSourceLabel(null, song.metadata.sourceName, song.metadata.providerUrl) != null
        ) {
            return false
        }
        return true
    }

    fun encode(entry: LyricsCacheEntry): String {
        val json = JSONObject()
            .put("v", VERSION)
            .put("at", entry.fetchedAtMs)
        when (val lookup = entry.lookup) {
            is LyricsLookup.Found -> {
                json.put("status", "found")
                val song = JSONObject()
                song.put("instrumental", lookup.song.instrumental)
                song.put("synced", encodeLines(lookup.song.synced))
                song.put("plain", lookup.song.plain ?: "")
                song.put("track", lookup.song.trackName)
                song.put("artist", lookup.song.artistName)
                song.put("duration", lookup.song.durationSec)
                song.put("provider", lookup.song.provider.name)
                // v2.2.9: メタデータ（曲 ID・リンク・投稿者・確認状態）。値の無い項目は書かない。
                encodeMetadata(lookup.song.metadata).let { meta ->
                    if (meta.length() > 0) song.put("meta", meta)
                }
                json.put("song", song)
            }

            LyricsLookup.NotFound -> json.put("status", "notfound")
            LyricsLookup.Unavailable -> json.put("status", "unavailable")
        }
        return json.toString()
    }

    fun decode(raw: String?): LyricsCacheEntry? {
        if (raw.isNullOrBlank()) return null
        val json = runCatching { JSONObject(raw) }.getOrNull() ?: return null
        if (json.optInt("v", 0) !in READABLE_VERSIONS) return null
        val at = json.optLong("at", -1L)
        if (at < 0L) return null
        return when (json.optString("status")) {
            "notfound" -> LyricsCacheEntry(at, LyricsLookup.NotFound)
            "unavailable" -> LyricsCacheEntry(at, LyricsLookup.Unavailable)
            "found" -> {
                val song = json.optJSONObject("song") ?: return null
                // v2.2.10: 削除済みの提供元（QQ_MUSIC / NETEASE / KUGOU）で保存された古いキャッシュは
                //   別の提供元として誤表示せず、そのまま無視（読み捨て）する。
                val provider = LyricsProviderSettings.parseProviderOrNull(song.optString("provider", ""))
                    ?: return null
                // v2.2.9: v6 は meta を読み、v5（meta なし）はメタデータなしとして読む。
                val metadata = decodeMetadata(song.optJSONObject("meta"), provider, at)
                // v2.3.0: lrcmux の旧キャッシュに KuGou 等（削除済み3社相当）の由来が記録されていれば読み捨てる。
                if (provider == LyricsProvider.LRCMUX &&
                    LrcMuxResponseParser.excludedSourceLabel(null, metadata.sourceName, metadata.providerUrl) != null
                ) {
                    return null
                }
                LyricsCacheEntry(
                    at,
                    LyricsLookup.Found(
                        LyricsSong(
                            synced = decodeLines(song.optJSONArray("synced")),
                            plain = song.optString("plain", "").takeIf { it.isNotBlank() },
                            instrumental = song.optBoolean("instrumental", false),
                            trackName = song.optString("track", ""),
                            artistName = song.optString("artist", ""),
                            durationSec = song.optInt("duration", 0),
                            provider = provider,
                            metadata = metadata
                        )
                    )
                )
            }

            else -> null
        }
    }

    /** v2.2.9: メタデータを JSON にする（値の無い項目は書かない）。 */
    private fun encodeMetadata(metadata: LyricsMetadata): JSONObject {
        val meta = JSONObject()
        metadata.songId?.takeIf { it.isNotBlank() }?.let { meta.put("songId", it) }
        metadata.providerUrl?.takeIf { it.isNotBlank() }?.let { meta.put("providerUrl", it) }
        metadata.submitter?.takeIf { it.isNotBlank() }?.let { meta.put("submitter", it) }
        metadata.submitterUrl?.takeIf { it.isNotBlank() }?.let { meta.put("submitterUrl", it) }
        metadata.sourceName?.takeIf { it.isNotBlank() }?.let { meta.put("sourceName", it) }
        metadata.fetchedAtMs?.let { meta.put("fetchedAt", it) }
        // v2.3.0: Unison の ETag（前後の空白を除いた値。弱い ETag もそのまま）。
        metadata.etag?.trim()?.takeIf { it.isNotBlank() }?.let { meta.put("etag", it) }
        meta.put("licenseStatus", metadata.licenseStatus.name)
        return meta
    }

    /** v2.2.9: メタデータを戻す。[meta] が無い v5 キャッシュは提供元の既定として読む。 */
    private fun decodeMetadata(meta: JSONObject?, provider: LyricsProvider, at: Long): LyricsMetadata {
        if (meta == null) return LyricsMetadata.forProvider(provider, fetchedAtMs = at)
        return LyricsMetadata(
            provider = provider,
            songId = meta.optString("songId", "").takeIf { it.isNotBlank() },
            providerUrl = meta.optString("providerUrl", "").takeIf { it.isNotBlank() },
            submitter = meta.optString("submitter", "").takeIf { it.isNotBlank() },
            submitterUrl = meta.optString("submitterUrl", "").takeIf { it.isNotBlank() },
            sourceName = meta.optString("sourceName", "").takeIf { it.isNotBlank() },
            fetchedAtMs = meta.optLong("fetchedAt", -1L).takeIf { it >= 0L } ?: at,
            // v2.3.0: v7 は ETag を読み、v5・v6（etag なし）は null のまま。
            etag = meta.optString("etag", "").trim().takeIf { it.isNotBlank() },
            licenseStatus = LyricsMetadata.parseLicenseStatus(meta.optString("licenseStatus", ""), provider)
        )
    }

    private fun encodeLines(lines: List<LyricLine>): JSONArray {
        val array = JSONArray()
        lines.forEach { line -> array.put(encodeLine(line, withBackground = true)) }
        return array
    }

    /** 1行を JSON にする（[withBackground] が false のときは背景ボーカルを書かない）。 */
    private fun encodeLine(line: LyricLine, withBackground: Boolean): JSONObject {
        val item = JSONObject()
            .put("t", line.timeMs)
            .put("x", line.text)
        if (line.endMs >= 0L) item.put("e", line.endMs)
        if (line.words.isNotEmpty()) {
            val words = JSONArray()
            line.words.forEach { word ->
                words.put(JSONArray().put(word.startMs).put(word.endMs).put(word.text))
            }
            item.put("w", words)
        }
        // v1.9.12: 背景ボーカル（コーラス）。無い行には書かない（v3 と変わらない大きさ）。
        if (withBackground && line.background.isNotEmpty()) item.put("b", encodeBackground(line.background))
        return item
    }

    private fun decodeLines(array: JSONArray?): List<LyricLine> {
        if (array == null) return emptyList()
        val out = ArrayList<LyricLine>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val timeMs = item.optLong("t", -1L)
            if (timeMs < 0L) continue
            out += LyricLine(
                timeMs = timeMs,
                text = item.optString("x", ""),
                endMs = item.optLong("e", -1L),
                words = decodeWords(item.optJSONArray("w")),
                background = decodeBackground(item.optJSONArray("b"))
            )
        }
        return out.sortedBy { it.timeMs }
    }

    /**
     * 背景ボーカルの区間を保存する（v1.9.12）。
     * 行と同じ形の配列を使い、区間の中の単語は `w`、さらにその中の背景は書かない（入れ子は1段だけ）。
     */
    private fun encodeBackground(segments: List<LyricLine>): JSONArray {
        val array = JSONArray()
        segments.forEach { segment ->
            if (segment.role != LyricRole.BACKGROUND) return@forEach
            array.put(
                encodeLine(segment, withBackground = false)
            )
        }
        return array
    }

    private fun decodeBackground(array: JSONArray?): List<LyricLine> {
        if (array == null) return emptyList()
        val out = ArrayList<LyricLine>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val timeMs = item.optLong("t", -1L)
            if (timeMs < 0L) continue
            out += LyricLine(
                timeMs = timeMs,
                text = item.optString("x", ""),
                endMs = item.optLong("e", -1L),
                words = decodeWords(item.optJSONArray("w")),
                role = LyricRole.BACKGROUND
            )
        }
        return out.sortedBy { it.timeMs }
    }

    private fun decodeWords(array: JSONArray?): List<WordTiming> {
        if (array == null) return emptyList()
        val out = ArrayList<WordTiming>(array.length())
        for (i in 0 until array.length()) {
            val word = array.optJSONArray(i) ?: continue
            if (word.length() < 3) continue
            out += WordTiming(
                startMs = word.optLong(0, -1L),
                endMs = word.optLong(1, -1L),
                text = word.optString(2, "")
            )
        }
        return out
    }

    /** キャッシュのファイル名。曲キーから作る（ファイル名に使えない文字を避ける）。 */
    fun fileName(key: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') } + ".json"
    }
}

/**
 * 曲を一意に決める検索条件。曲名・アーティスト・長さ（秒）と、
 * どの提供元をどの順で使ったか（v1.6.0）から作る。
 */
data class LyricsRequest(
    val title: String,
    val artist: String,
    val durationSec: Int,
    val providers: List<LyricsProvider> = LyricsProvider.DEFAULT_ORDER,
    /**
     * v2.2.6: この曲で手動選択した提供元（null = 自動）。
     *  - null（自動）: 従来どおり取り込み済みローカル歌詞を最優先にする。
     *  - [LyricsProvider.LOCAL]（自分のファイルを手動選択）: ローカル歌詞だけを使う。
     *  - 外部提供元（手動選択）: ローカル歌詞を迂回し、その提供元だけで取りに行く。
     */
    val manualProvider: LyricsProvider? = null
) {
    /** 表記ゆれ（前後の空白・大文字小文字・連続空白）をならしたキー。 */
    val key: String = "${normalize(title)}|${normalize(artist)}|$durationSec"

    /**
     * キャッシュのキー。提供元の並びも含めるので、設定で優先順位やON/OFFを変えると
     * 別のキーになり、新しい提供元で取り直す（古い結果を出し続けない）。
     * 自動モードのキーは v2.2.5 までと変えない（既存キャッシュをそのまま使える）。
     */
    val cacheKey: String
        get() = "$key|${providers.joinToString(",") { it.name }}" +
            (manualProvider?.let { "|manual=${it.name}" } ?: "")

    companion object {
        fun of(
            title: String,
            artist: String,
            durationMs: Long,
            providers: List<LyricsProvider> = LyricsProvider.DEFAULT_ORDER,
            manualProvider: LyricsProvider? = null
        ): LyricsRequest =
            LyricsRequest(
                title = title.trim(),
                artist = artist.trim(),
                durationSec = if (durationMs > 0L) (durationMs / 1000L).toInt() else 0,
                providers = providers,
                manualProvider = manualProvider
            )

        fun normalize(value: String): String =
            value.trim().lowercase(Locale.ROOT).replace(Regex("""\s+"""), " ")
    }
}

/**
 * LRCLIB のリクエストURLを組み立てる（テスト用に分離）。
 */
object LrclibUrls {
    const val BASE = "https://lrclib.net/api"

    /** アプリ名・バージョン・URL が分かる User-Agent（v1.6.0 からは BuildConfig 連動）。 */
    val USER_AGENT: String get() = LyricsApi.USER_AGENT

    fun getUrl(request: LyricsRequest): String =
        "$BASE/get?track_name=${encode(request.title)}" +
            "&artist_name=${encode(request.artist)}" +
            "&duration=${request.durationSec}"

    fun searchUrl(request: LyricsRequest): String =
        "$BASE/search?track_name=${encode(request.title)}" +
            "&artist_name=${encode(request.artist)}"

    private fun encode(value: String): String =
        java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20")
}
