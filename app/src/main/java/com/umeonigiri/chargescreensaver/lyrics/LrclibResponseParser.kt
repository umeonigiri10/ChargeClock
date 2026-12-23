package com.umeonigiri.chargescreensaver.lyrics

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

/**
 * 取得した1曲ぶんの歌詞。
 * [synced] が空でも [plain] があれば「歌詞はある」と分かる（画面は同期歌詞だけを出す）。
 *
 * v1.6.0: どの提供元から取ったか [provider] を持つ（画面のクレジットに使う）。
 */
data class LyricsSong(
    val synced: List<LyricLine>,
    val plain: String?,
    val instrumental: Boolean,
    val trackName: String = "",
    val artistName: String = "",
    val durationSec: Int = 0,
    val provider: LyricsProvider = LyricsProvider.LRCLIB,
    /** v2.2.9: 提供元・投稿者・利用条件の確認状態（既定は [provider] から作る）。 */
    val metadata: LyricsMetadata = LyricsMetadata.forProvider(provider)
) {
    /** 画面に同期表示できる歌詞があるか。間奏（本文が空の行）だけの LRC は歌詞なしとして扱う。 */
    val hasSynced: Boolean get() = synced.any { !it.isInterlude }

    /** 歌詞がまったく無い（インスト曲など）か。 */
    val isEmpty: Boolean get() = synced.isEmpty() && plain.isNullOrBlank() && !instrumental

    /**
     * 画面に小さく添えるクレジット（`Lyrics by ...`）。
     * v2.2.9: Unison は規約どおり投稿者名を添える（`Lyrics from Unison · submitted by <name>`）。
     */
    val attributionLabel: String get() = metadata.attributionText

    /** そのクレジットを設定に関係なく必ず出すか（lrc.red・Unison）。 */
    val attributionRequired: Boolean get() = provider.attributionRequired

}

/**
 * LRCLIB API のレスポンス JSON を読む。
 * 通信を伴わないので、ユニットテストでそのまま検証できる。
 */
object LrclibResponseParser {

    /** `/api/get`（1曲ぶんのオブジェクト）を読む。歌詞が無ければ null。 */
    fun parseTrack(body: String?): LyricsSong? {
        if (body.isNullOrBlank()) return null
        val json = runCatching { JSONObject(body) }.getOrNull() ?: return null
        return songOf(json)
    }

    /**
     * `/api/search`（配列）を読んで、歌詞のある曲をすべて返す（v1.6.5）。
     *
     * どの候補を採用するかは [choose]（または v1.6.5 の
     * [LyricsLanguageFilter.filterCandidates] を通したうえでの [choose]）が決める。
     */
    fun parseSongs(body: String?): List<LyricsSong> {
        if (body.isNullOrBlank()) return emptyList()
        val array = runCatching { JSONArray(body) }.getOrNull() ?: return emptyList()
        val songs = ArrayList<LyricsSong>(array.length())
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            songOf(item)?.let { songs += it }
        }
        return songs
    }

    /**
     * `/api/search`（配列）から、再生中の曲に一番近い1件を選ぶ。
     *
     * 選び方:
     * 1. 同期歌詞があるもの → 2. プレーン歌詞があるもの → 3. インスト曲の情報
     * 同条件では曲の長さが [durationMs] に一番近いもの（±10秒を超えるものは後回し）。
     */
    fun parseSearch(body: String?, durationMs: Long = 0L): LyricsSong? =
        choose(parseSongs(body), durationMs)

    /**
     * 歌詞のある候補の並びから1件を選ぶ（v1.6.5。選び方は [parseSearch] と同じ）。
     *
     * 邦楽でローマ字だけの候補を弾いたあとに呼ぶために、[parseSongs] と分けている。
     */
    fun choose(songs: List<LyricsSong>, durationMs: Long = 0L): LyricsSong? {
        if (songs.isEmpty()) return null

        val targetSec = durationMs / 1000L
        fun distance(song: LyricsSong): Long {
            if (targetSec <= 0L || song.durationSec <= 0) return Long.MAX_VALUE / 2
            return abs(song.durationSec.toLong() - targetSec)
        }
        fun closest(candidates: List<LyricsSong>): LyricsSong? {
            if (candidates.isEmpty()) return null
            val near = candidates.filter { distance(it) <= 10L }
            return (near.ifEmpty { candidates }).minByOrNull { distance(it) }
        }

        closest(songs.filter { it.hasSynced })?.let { return it }
        closest(songs.filter { !it.plain.isNullOrBlank() })?.let { return it }
        return closest(songs.filter { it.instrumental })
    }

    private fun songOf(json: JSONObject): LyricsSong? {
        // v1.9.15: 単語同期付きの Lyricsfile があれば、行同期の LRC（syncedLyrics）より優先する。
        //   無い・単語同期なし・解析失敗なら、従来どおり syncedLyrics → plainLyrics へフォールバック。
        //   Lyricsfile の解析失敗で LRCLIB の取得全体を失敗にしない（runCatching で null）。
        val lyricsfile = json.optStringOrNull("lyricsfile")
        val wordSyncHint = json.optBoolean("hasWordSync", false)
        val wordSynced = lyricsfileWordSync(lyricsfile, wordSyncHint)
        val synced = wordSynced ?: LrcParser.parse(json.optStringOrNull("syncedLyrics"))
        val plain = json.optStringOrNull("plainLyrics")?.takeIf { it.isNotBlank() }
        val instrumental = json.optBoolean("instrumental", false)
        // 歌詞もインスト情報も無いレスポンスは、曲として扱わない。
        if (synced.isEmpty() && plain == null && !instrumental) return null
        return LyricsSong(
            synced = synced,
            plain = plain,
            instrumental = instrumental,
            trackName = json.optStringOrNull("trackName").orEmpty(),
            artistName = json.optStringOrNull("artistName").orEmpty(),
            durationSec = json.optDouble("duration", 0.0).toInt(),
            // v2.2.9: レコード ID を保持（曲ページ URL の公式仕様は未確認なので providerUrl は null のまま）。
            metadata = LyricsMetadata.forProvider(LyricsProvider.LRCLIB).copy(
                songId = json.optLong("id", 0L).takeIf { it > 0L }?.toString()
            )
        )
    }

    /**
     * Lyricsfile を解析して、有効な単語同期付きの行が得られたときだけ返す（v1.9.15）。
     *
     * `hasWordSync = true` は手掛かりとして使い、フラグだけで採用はしない
     * （実際に `lines[].words` を解析でき、本文のある行に単語タイミングがあることを確かめる）。
     * フラグが false でも中身に `words` があれば読んで確かめる。
     */
    private fun lyricsfileWordSync(raw: String?, hasWordSyncHint: Boolean): List<LyricLine>? {
        if (raw.isNullOrBlank()) return null
        if (!hasWordSyncHint && !raw.contains("words")) return null
        val song = runCatching { LyricsfileParser.parse(raw) }.getOrNull() ?: return null
        if (!song.hasWordSync) return null
        return song.lines.takeIf { it.any { line -> !line.isInterlude && line.hasWordTiming } }
    }

    /** JSON の null（JSONObject.NULL）を null として返す optString。 */
    private fun JSONObject.optStringOrNull(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).takeIf { it.isNotEmpty() }
    }
}
