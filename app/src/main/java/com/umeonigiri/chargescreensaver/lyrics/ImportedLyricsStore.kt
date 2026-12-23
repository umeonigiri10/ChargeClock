package com.umeonigiri.chargescreensaver.lyrics

import android.content.Context
import java.io.File
import java.security.MessageDigest
import org.json.JSONArray
import org.json.JSONObject

/**
 * ユーザー自身の歌詞ファイル（.lrc / .ttml）を曲に結びつけて保存する（v1.8.6）。
 *
 * どの提供元にも無い曲の歌詞を、自分で用意したタイムタグつき歌詞で表示するためのもの。
 * ファイルは SAF（ファイルピッカー）で1つだけ選ばせ、アプリの私有フォルダに写すので、
 * ストレージ全体の権限は要らない。ネットワークへは一切送らない。
 *
 * 曲との結びつきは [LyricsRequest.key] と同じ「曲名|アーティスト|長さ（秒）」の
 * 正規化キーで行う。長さが違う別バージョン（同じ曲名のライブ版など）は別のキーになるため、
 * 違うバージョンへ誤って出ることがない。
 */
class ImportedLyricsStore(
    private val rootDir: File
) {

    /** 取り込み済み1件ぶん。 */
    data class ImportedLyric(
        /** [LyricsRequest.key] と同じ正規化キー。 */
        val key: String,
        val title: String,
        val artist: String,
        val durationSec: Int,
        /** 選んだときのファイル名（表示用）。 */
        val originalName: String,
        /** 私有フォルダ内のファイル名。 */
        val storedName: String,
        /** "lrc" または "ttml"。 */
        val format: String,
        val addedAtMs: Long
    )

    /**
     * 歌詞ファイルを取り込む。読めない・大きすぎる・歌詞が入っていないものは弾く。
     *
     * @return 取り込んだ1件。弾いたときは null。
     */
    fun import(
        key: String,
        title: String,
        artist: String,
        durationSec: Int,
        originalName: String,
        text: String,
        nowMs: Long = System.currentTimeMillis()
    ): ImportedLyric? {
        if (key.isBlank() || title.isBlank()) return null
        if (text.isBlank() || text.length > MAX_CHARS) return null
        val format = formatOf(originalName, text) ?: return null
        if (parse(format, text).isEmpty()) return null

        // v1.9.15: ファイル名のハッシュを SHA-256 に（旧 hashCode() は32ビットで衝突し、
        //   別の曲の歌詞を上書きする恐れがあった。例: "Aa" と "BB"）。
        val stored = storedNameOf(key, format)
        if (!rootDir.isDirectory && !rootDir.mkdirs()) return null
        return runCatching {
            File(rootDir, stored).writeText(text, Charsets.UTF_8)
            val lyric = ImportedLyric(key, title, artist, durationSec, originalName, stored, format, nowMs)
            val remaining = readAll().filterNot { it.key == key }
            val items = remaining + lyric
            save(items)
            // 旧方式（hashCode）で保存された同じ曲のファイルは、他から参照されていなければ片付ける。
            val legacy = legacyStoredNameOf(key, format)
            if (legacy != stored && items.none { it.storedName == legacy }) {
                runCatching { File(rootDir, legacy).delete() }
            }
            lyric
        }.getOrNull()
    }

    /**
     * 曲のキーに結びついた1件と歌詞テキスト。無ければ null。
     *
     * v1.9.15: 新しい名前（SHA-256）を優先して読み、無ければ旧来の hashCode() 名や
     * 索引に記録された名前から読む。旧ファイルは新名へコピーして索引を更新し、
     * ほかの曲から参照されていなければ旧ファイルを消す（既存の保存歌詞を失わない）。
     */
    fun find(key: String): Pair<ImportedLyric, String>? {
        val items = readAll()
        val index = items.indexOfFirst { it.key == key }
        if (index < 0) return null
        val lyric = items[index]
        val preferredName = storedNameOf(key, lyric.format)
        val legacyName = legacyStoredNameOf(key, lyric.format)
        val candidates = listOf(preferredName, lyric.storedName, legacyName)
            .filter { it.isNotBlank() }
            .distinct()
            .map { File(rootDir, it) }
        var sourceFile: File? = null
        var text: String? = null
        for (file in candidates) {
            if (!file.isFile) continue
            val read = runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
            if (read != null) {
                sourceFile = file
                text = read
                break
            }
        }
        if (sourceFile == null || text == null) return null
        val preferred = File(rootDir, preferredName)
        val updated = if (sourceFile.absolutePath == preferred.absolutePath && lyric.storedName == preferredName) {
            lyric
        } else {
            migrate(items, index, sourceFile, preferred)
        }
        return updated to text
    }

    /** 取り込み済みの一覧（新しい順）。 */
    fun list(): List<ImportedLyric> = readAll().sortedByDescending { it.addedAtMs }

    /** 1件を消す。ファイルも消す。 */
    fun remove(key: String) {
        val items = readAll()
        val lyric = items.firstOrNull { it.key == key } ?: return
        val remaining = items.filterNot { it.key == key }
        val names = listOf(lyric.storedName, storedNameOf(key, lyric.format), legacyStoredNameOf(key, lyric.format))
            .filter { it.isNotBlank() }
            .distinct()
        names.forEach { name ->
            if (remaining.none { it.storedName == name }) {
                runCatching { File(rootDir, name).delete() }
            }
        }
        save(remaining)
    }

    /** 歌詞テキストを形式に合わせて行へ読む。呼び出し側は [LyricLine] をそのまま使える。 */
    fun parse(format: String, text: String): List<LyricLine> = when (format) {
        "ttml" -> TtmlParser.parse(text)
        else -> LrcParser.parse(text)
    }

    // ------------------------------------------------------------ internal

    private fun formatOf(name: String, text: String): String? {
        val lower = name.lowercase()
        if (lower.endsWith(".ttml") || lower.endsWith(".xml")) return "ttml"
        if (lower.endsWith(".lrc")) return "lrc"
        // 拡張子が取れないファイルは中身で判断する。
        val trimmed = text.trimStart()
        if (trimmed.startsWith("<tt")) return "ttml"
        if (LRC_LINE_HEAD.containsMatchIn(trimmed.lineSequence().firstOrNull() ?: "")) return "lrc"
        return null
    }

    private fun readAll(): List<ImportedLyric> {
        val file = File(rootDir, INDEX_FILE)
        if (!file.isFile) return emptyList()
        val root = runCatching { JSONObject(file.readText(Charsets.UTF_8)) }.getOrNull() ?: return emptyList()
        val items = root.optJSONArray("items") ?: return emptyList()
        val out = ArrayList<ImportedLyric>(items.length())
        for (i in 0 until items.length()) {
            val item = items.optJSONObject(i) ?: continue
            val key = item.optString("key", "")
            val storedName = item.optString("storedName", "")
            val format = item.optString("format", "")
            if (key.isBlank() || storedName.isBlank() || format.isBlank()) continue
            out += ImportedLyric(
                key = key,
                title = item.optString("title", ""),
                artist = item.optString("artist", ""),
                durationSec = item.optInt("durationSec", 0),
                originalName = item.optString("originalName", ""),
                storedName = storedName,
                format = format,
                addedAtMs = item.optLong("addedAtMs", 0L)
            )
        }
        return out
    }

    private fun save(items: List<ImportedLyric>) {
        val array = JSONArray()
        items.forEach { lyric ->
            array.put(JSONObject().apply {
                put("key", lyric.key)
                put("title", lyric.title)
                put("artist", lyric.artist)
                put("durationSec", lyric.durationSec)
                put("originalName", lyric.originalName)
                put("storedName", lyric.storedName)
                put("format", lyric.format)
                put("addedAtMs", lyric.addedAtMs)
            })
        }
        File(rootDir, INDEX_FILE).writeText(
            JSONObject().put("items", array).toString(),
            Charsets.UTF_8
        )
    }

    /** 旧来のファイル名（v1.8.6〜v1.9.14）。読み取りのフォールバックと片付けにだけ使う。 */
    private fun legacyStoredNameOf(key: String, format: String): String =
        "imported_" + Integer.toHexString(key.hashCode()) + "." + format

    /** v1.9.15: 衝突しない SHA-256（64桁の16進）をファイル名にする。 */
    private fun storedNameOf(key: String, format: String): String =
        "imported_" + sha256Hex(key) + "." + format

    private fun sha256Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { byte ->
            (byte.toInt() and 0xFF).toString(16).padStart(2, '0')
        }
    }

    /**
     * 旧名のファイルを新名（[preferred]）へ移す。新名が既にあればそれを使う。
     * 索引の `storedName` を更新し、旧ファイルは他の曲から参照されていなければ消す。
     */
    private fun migrate(
        items: List<ImportedLyric>,
        index: Int,
        sourceFile: File,
        preferred: File
    ): ImportedLyric {
        val lyric = items[index]
        val copied = runCatching {
            if (!rootDir.isDirectory) rootDir.mkdirs()
            if (!preferred.isFile) sourceFile.copyTo(preferred, overwrite = false)
            preferred.isFile && preferred.length() > 0L
        }.getOrDefault(false)
        if (!copied) return lyric
        val updated = lyric.copy(storedName = preferred.name)
        val newItems = items.mapIndexed { i, item -> if (i == index) updated else item }
        val saved = runCatching { save(newItems) }.isSuccess
        if (saved) {
            val stillReferenced = newItems.any { it.storedName == sourceFile.name }
            if (!stillReferenced && sourceFile.absolutePath != preferred.absolutePath) {
                runCatching { sourceFile.delete() }
            }
        }
        return updated
    }

    companion object {
        /** 歌詞ファイルの最大サイズ（文字数）。これ以上は壊れたファイルとして弾く。 */
        const val MAX_CHARS = 1_000_000

        private const val INDEX_FILE = "index.json"

        private val LRC_LINE_HEAD = Regex("""^\[\d{1,3}:\d{1,2}""")

        /** アプリの私有フォルダに置く通常のストア。 */
        fun inAppFiles(context: Context): ImportedLyricsStore =
            ImportedLyricsStore(File(context.applicationContext.filesDir, "imported_lyrics"))
    }
}
