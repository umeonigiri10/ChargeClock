package com.umeonigiri.chargescreensaver.lyrics

import org.json.JSONObject
import java.io.File
import java.util.LinkedHashMap

/**
 * 現在の曲について、提供元1つごとに「歌詞が存在するか」を判定した状態（v2.2.6）。
 *
 *  - [AVAILABLE]: 現在の曲に対応する有効な同期歌詞を、既存のパーサーと言語フィルターを
 *    通したうえで取得できた。
 *  - [NOT_FOUND]: 正常に検索したが、対応する歌詞（同期歌詞）が見つからなかった。
 *  - [UNKNOWN]: 通信エラー・タイムアウト・未確認などで、歌詞の有無を判断できない。
 *    「歌詞なし」と誤判定して保存してはいけない。
 *  - [CHECKING]: 現在確認中。
 */
enum class LyricProviderAvailability {
    CHECKING,
    AVAILABLE,
    NOT_FOUND,
    UNKNOWN;

    /** 明るく表示してよい状態か（歌詞があると確認できた提供元だけ）。 */
    val isAvailable: Boolean get() = this == AVAILABLE
}

/**
 * 曲・提供元ごとの確認結果のキャッシュ（v2.2.6）。
 *
 * - キーは [LyricsRequest.key]（曲名・アーティスト・長さ）＋提供元。
 * - [LyricProviderAvailability.AVAILABLE] は30日、[LyricProviderAvailability.NOT_FOUND] は
 *   3日で期限切れ（歌詞本体のキャッシュと同じ）。
 * - 通信失敗・未確認（[LyricProviderAvailability.UNKNOWN]）と確認中（CHECKING）は保存しない。
 * - メモリに載せた内容はディスク（cacheDir）にも保存し、次に画面を開いたときにも再利用する。
 */
class LyricProviderAvailabilityStore(
    private val dir: File,
    private val nowMs: () -> Long = { System.currentTimeMillis() }
) {

    private data class Entry(val checkedAtMs: Long, val state: LyricProviderAvailability)

    private val memory = LinkedHashMap<String, Entry>()

    @Volatile
    private var loaded = false

    /** 有効な確認結果があれば返す。無ければ・期限切れなら null。 */
    fun get(songKey: String, provider: LyricsProvider): LyricProviderAvailability? {
        val key = cacheKeyOf(songKey, provider)
        val entry = synchronized(this) {
            ensureLoadedLocked()
            memory[key]
        } ?: return null
        return if (isFresh(entry, nowMs())) entry.state else null
    }

    /** 確認結果を保存する（AVAILABLE / NOT_FOUND のみ。UNKNOWN は保存しない）。 */
    fun put(songKey: String, provider: LyricsProvider, state: LyricProviderAvailability) {
        if (state != LyricProviderAvailability.AVAILABLE && state != LyricProviderAvailability.NOT_FOUND) {
            return
        }
        synchronized(this) {
            ensureLoadedLocked()
            memory[cacheKeyOf(songKey, provider)] = Entry(nowMs(), state)
            trimLocked()
            saveLocked()
        }
    }

    private fun cacheKeyOf(songKey: String, provider: LyricsProvider): String =
        "$songKey|${provider.name}"

    private fun isFresh(entry: Entry, now: Long): Boolean {
        val ttl = when (entry.state) {
            LyricProviderAvailability.AVAILABLE -> AVAILABLE_TTL_MS
            LyricProviderAvailability.NOT_FOUND -> NOT_FOUND_TTL_MS
            else -> 0L
        }
        val age = now - entry.checkedAtMs
        return age in 0L until ttl
    }

    private fun ensureLoadedLocked() {
        if (loaded) return
        loaded = true
        runCatching {
            if (!dir.isDirectory && !dir.mkdirs()) return
            val file = File(dir, FILE_NAME)
            if (!file.isFile) return
            val root = JSONObject(file.readText(Charsets.UTF_8))
            val items = root.optJSONObject("items") ?: return
            val now = nowMs()
            val keys = items.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                // v2.2.10: 削除済みの提供元（QQ_MUSIC / NETEASE / KUGOU）の確認結果は無視する。
                val providerName = key.substringAfterLast('|', "")
                if (LyricsProviderSettings.parseProviderOrNull(providerName) == null) continue
                val item = items.optJSONObject(key) ?: continue
                val state = runCatching {
                    LyricProviderAvailability.valueOf(item.optString("state"))
                }.getOrNull() ?: continue
                val at = item.optLong("at", -1L)
                if (at < 0L) continue
                val entry = Entry(at, state)
                if (isFresh(entry, now)) memory[key] = entry
            }
        }
        trimLocked()
    }

    private fun trimLocked() {
        if (memory.size <= MAX_ENTRIES) return
        val iterator = memory.entries.iterator()
        while (iterator.hasNext() && memory.size > MAX_ENTRIES) {
            iterator.next()
            iterator.remove()
        }
    }

    private fun saveLocked() {
        runCatching {
            if (!dir.isDirectory && !dir.mkdirs()) return
            val items = JSONObject()
            memory.forEach { (key, entry) ->
                items.put(key, JSONObject().put("at", entry.checkedAtMs).put("state", entry.state.name))
            }
            val json = JSONObject().put("v", 1).put("items", items).toString()
            val file = File(dir, FILE_NAME)
            val temp = File(dir, "$FILE_NAME.tmp")
            temp.writeText(json, Charsets.UTF_8)
            if (!temp.renameTo(file)) {
                file.writeText(json, Charsets.UTF_8)
                temp.delete()
            }
        }
    }

    companion object {
        /** 歌詞ありと確認できた結果の有効期間。 */
        const val AVAILABLE_TTL_MS = 30L * 24 * 60 * 60 * 1000

        /** 歌詞なしと確認できた結果の有効期間。 */
        const val NOT_FOUND_TTL_MS = 3L * 24 * 60 * 60 * 1000

        private const val MAX_ENTRIES = 512
        private const val FILE_NAME = "provider_availability.json"
    }
}
