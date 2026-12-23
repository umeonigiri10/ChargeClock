package com.umeonigiri.chargescreensaver.lyrics

/**
 * LRCLIB の `lyricsfile`（Lyricsfile 1.0 Draft・YAML）を読み、既存の
 * [LyricLine] / [WordTiming] へ変換する（v1.9.15）。
 *
 * Lyricsfile は「プレーン・行同期・単語同期」を1つの YAML にまとめるドラフト規格で、
 * LRCLIB の歌詞レコードには常に `lyricsfile` が入っている（`hasWordSync` は
 * `lines[].words` がある印）。ここでは**単語同期付きのときだけ**採用できるように
 * 解析・検証し、それ以外（単語なし・壊れた YAML・未知の版）は null を返して
 * 従来の `syncedLyrics`（LRC）や `plainLyrics` へのフォールバックに任せる。
 *
 * 方針:
 *  - 依存ライブラリは足さず、Lyricsfile のドラフトで使う YAML の範囲だけを読む
 *    小さなパーサー（[LyricsfileYaml]）を持つ。版やフィールドの追加に備え、
 *    値の取り出しは [LyricsfileSong] にまとめ、解析は例外を投げず null で返す。
 *  - 仕様どおり `version` が `"1.0"` のときだけ読む（知らない版は 1.0 とみなさない）。
 *  - 行・単語の必須項目（`text` / `start_ms`）と範囲（負でない・`end_ms >= start_ms`）を
 *    確かめる。`end_ms` が無い単語は、次の単語の開始・行の終了・開始時刻の順で
 *    表示用に補う（ファイルへ書き戻すことはしない）。
 *  - 同時進行する行（同じ開始時刻・重なり）は削除も結合もせず、そのままの並びで保持する。
 *    並びは `start_ms` の昇順（同じ時刻は元の順）に整える。
 *  - Lyricsfile には背景ボーカル（コーラス）の役割情報はないものとして扱い、
 *    `background` は空・`role = MAIN` のまま。背景ボーカルの判定は従来どおり
 *    TTML の `ttm:role="x-bg"` だけが根拠。
 */
object LyricsfileParser {

    /** 解析できた Lyricsfile 1 曲ぶん。 */
    data class LyricsfileSong(
        val version: String,
        val title: String,
        val artist: String,
        val language: String?,
        /** 同期行。同時進行・重なり行もそのまま保持し、`start_ms` 昇順に並べる。 */
        val lines: List<LyricLine>,
        /** プレーン歌詞（あれば）。 */
        val plain: String?
    ) {
        /**
         * 実際に解析した内容に有効な単語同期があるか。
         * `hasWordSync = true` というフラグだけでは判断しない。
         */
        val hasWordSync: Boolean
            get() = lines.any { !it.isInterlude && it.hasWordTiming }
    }

    /** この版が前提にしている Lyricsfile の版。 */
    const val SUPPORTED_VERSION = "1.0"

    /** これより長い生テキストは壊れた入力として扱う（LRCLIB の応答上限 2MB と同じ）。 */
    private const val MAX_CHARS = 2 * 1024 * 1024

    /**
     * Lyricsfile の YAML を解析する。単語同期の有無にかかわらず、構造が正しければ
     * [LyricsfileSong] を返す。壊れている・未知の版なら null。
     */
    fun parse(raw: String?): LyricsfileSong? {
        if (raw.isNullOrBlank() || raw.length > MAX_CHARS) return null
        val doc = try {
            LyricsfileYaml.parse(raw)
        } catch (_: Throwable) {
            return null
        }
        if (doc !is Map<*, *>) return null

        val version = (doc["version"] as? String)?.trim() ?: return null
        if (version != SUPPORTED_VERSION) return null

        val metadata = doc["metadata"] as? Map<*, *> ?: return null
        val title = (metadata["title"] as? String).orEmpty()
        val artist = (metadata["artist"] as? String).orEmpty()
        val language = (metadata["language"] as? String)?.trim()?.takeIf { it.isNotEmpty() }

        val linesRaw = doc["lines"]
        val lines: List<LyricLine> = when (linesRaw) {
            null -> emptyList()
            is List<*> -> {
                val out = ArrayList<LyricLine>(linesRaw.size)
                for (item in linesRaw) {
                    out += lineOf(item) ?: return null
                }
                // 安定ソート。同じ開始時刻・重なりの行は落とさず元の順のまま残す。
                out.sortedBy { it.timeMs }
            }

            else -> return null
        }

        val plain = doc["plain"] as? String
        return LyricsfileSong(
            version = version,
            title = title,
            artist = artist,
            language = language,
            lines = lines,
            plain = plain
        )
    }

    /** `lines` の1項目を [LyricLine] にする。必須項目が欠けていれば null。 */
    private fun lineOf(item: Any?): LyricLine? {
        val map = item as? Map<*, *> ?: return null
        val text = map["text"] as? String ?: return null
        val start = millisOf(map["start_ms"]) ?: return null
        if (start < 0L) return null
        val endRaw = map["end_ms"]
        val end: Long? = if (endRaw == null) null else millisOf(endRaw) ?: return null
        if (end != null && end < start) return null

        val wordsRaw = map["words"]
        val words: List<WordTiming> = when (wordsRaw) {
            null -> emptyList()
            is List<*> -> {
                val parsed = ArrayList<WordTiming>(wordsRaw.size)
                for (w in wordsRaw) {
                    val wm = w as? Map<*, *> ?: return null
                    val wt = wm["text"] as? String ?: return null
                    val ws = millisOf(wm["start_ms"]) ?: return null
                    if (ws < 0L) return null
                    val weRaw = wm["end_ms"]
                    val we: Long = if (weRaw == null) -1L else millisOf(weRaw) ?: return null
                    if (we >= 0L && we < ws) return null
                    parsed += WordTiming(startMs = ws, endMs = we, text = wt)
                }
                parsed.mapIndexed { index, word ->
                    if (word.endMs >= 0L) {
                        word
                    } else {
                        val nextStart = parsed.getOrNull(index + 1)?.startMs?.takeIf { it > word.startMs }
                        val lineEnd = end?.takeIf { it > word.startMs }
                        word.copy(endMs = nextStart ?: lineEnd ?: word.startMs)
                    }
                }
            }

            else -> return null
        }

        val lineEnd = end ?: words.lastOrNull()?.endMs?.takeIf { it >= start } ?: -1L
        return LyricLine(
            timeMs = start,
            text = text.trim(),
            endMs = lineEnd,
            words = words,
            background = emptyList(),
            role = LyricRole.MAIN
        )
    }

    /** ミリ秒は整数（仕様）。引用符付きの数字も読めるようにしておく。 */
    private fun millisOf(value: Any?): Long? = when (value) {
        is Long -> value
        is Int -> value.toLong()
        is String -> value.trim().toLongOrNull()
        else -> null
    }
}

/**
 * Lyricsfile のドラフトで使う範囲の YAML だけを読む小さなパーサー（v1.9.15）。
 *
 * 対応:
 *  - ブロック形式のマッピングとシーケンス（インデントは空白のみ。タブは不可）
 *  - `- key: value` で始まるシーケンス内マッピングと、同じ列の続きのキー
 *  - `'...'`（`''` エスケープ）と `"..."`（主なバックスラッシュエスケープ）の引用符
 *  - プレーンスカラー、整数、true/false、null/~
 *  - リテラル（`|` / `|-` / `|+`）と折りたたみ（`>` / `>-` / `>+`）のブロックスカラー
 *  - 空のフロー `[]` と `{}`、`#` の行コメント
 * 非対応（見つけたら例外 → [LyricsfileParser.parse] が null を返してフォールバック）:
 *  - 中身のあるフロー形式（`[a, b]` / `{a: b}`）、アンカー・エイリアス・タグ、
 *    文書をまたぐ複数ドキュメント。
 *
 * 値を返すときは Map<String, Any?> / List<Any?> / String / Long / Boolean / null のみ。
 */
internal object LyricsfileYaml {

    class YamlError(message: String) : Exception(message)

    private val SEQ_ITEM = Regex("""^-(\s|$)""")
    private val BLOCK_HEADER = Regex("""^([|>])([+-]?)([1-9]?)([+-]?)(?:\s+#.*)?\s*$""")
    private val INT = Regex("""^[+-]?[0-9][0-9_]*$""")

    fun parse(raw: String): Any? = Reader(raw).parseDocument()

    private class Reader(raw: String) {
        private val lines: List<String> = raw
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .split('\n')
        private var pos = 0

        private data class Entry(val rawIndex: Int, val indent: Int, val text: String)

        fun parseDocument(): Any? {
            skipDocumentStart()
            val first = peek() ?: return null
            val value = parseBlock(first.indent)
            skipBlanksAndComments()
            val tail = peek()
            if (tail != null && tail.text.trim() != "...") {
                throw YamlError("unexpected trailing content at line ${tail.rawIndex + 1}")
            }
            return value
        }

        private fun skipDocumentStart() {
            while (true) {
                val e = peek() ?: return
                if (e.indent == 0 && (e.text.trim() == "---" || e.text.trim() == "...")) {
                    pos = e.rawIndex + 1
                    if (e.text.trim() == "...") return
                } else {
                    return
                }
            }
        }

        private fun skipBlanksAndComments() {
            var i = pos
            while (i < lines.size) {
                val trimmed = lines[i].trim()
                if (trimmed.isEmpty() || trimmed.startsWith("#")) i++ else break
            }
            pos = i
        }

        private fun peek(): Entry? {
            var i = pos
            while (i < lines.size) {
                val line = lines[i]
                val trimmed = line.trim()
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    i++
                    continue
                }
                val indent = indentationOf(line, i)
                return Entry(i, indent, line.substring(indent).trimEnd())
            }
            return null
        }

        private fun indentationOf(line: String, index: Int): Int {
            var count = 0
            while (count < line.length && (line[count] == ' ' || line[count] == '\t')) {
                if (line[count] == '\t') throw YamlError("tab indentation at line ${index + 1}")
                count++
            }
            return count
        }

        private fun isSeqItem(text: String): Boolean = SEQ_ITEM.containsMatchIn(text)

        private fun parseBlock(indent: Int): Any {
            val first = peek() ?: return emptyMap<String, Any?>()
            return if (isSeqItem(first.text)) parseSequence(first.indent) else parseMapping(first.indent)
        }

        private fun parseMapping(indent: Int): Map<String, Any?> {
            val map = LinkedHashMap<String, Any?>()
            while (true) {
                val e = peek() ?: break
                if (e.indent < indent) break
                if (e.indent > indent) throw YamlError("unexpected indent at line ${e.rawIndex + 1}")
                if (isSeqItem(e.text)) break
                val colon = findKeyColon(e.text)
                    ?: throw YamlError("expected key: value at line ${e.rawIndex + 1}")
                val key = parseKey(e.text.substring(0, colon))
                if (map.containsKey(key)) throw YamlError("duplicate key: $key")
                val rest = e.text.substring(colon + 1).trim()
                pos = e.rawIndex + 1
                map[key] = parseValueAfterColon(rest, parentIndent = indent)
            }
            return map
        }

        private fun parseSequence(indent: Int): List<Any?> {
            val out = ArrayList<Any?>()
            while (true) {
                val e = peek() ?: break
                if (e.indent != indent || !isSeqItem(e.text)) break
                val afterDash = e.text.substring(1)
                val spaces = afterDash.takeWhile { it == ' ' }.length
                val itemText = afterDash.substring(spaces)
                val itemCol = indent + 1 + spaces
                if (itemText.isBlank()) {
                    pos = e.rawIndex + 1
                    val next = peek()
                    out += if (next != null && next.indent > indent) parseBlock(next.indent) else null
                    continue
                }
                val colon = findKeyColon(itemText)
                if (colon != null) {
                    pos = e.rawIndex + 1
                    val map = LinkedHashMap<String, Any?>()
                    putEntry(map, itemText, colon, parentIndent = itemCol)
                    while (true) {
                        val next = peek() ?: break
                        if (next.indent != itemCol) break
                        if (isSeqItem(next.text)) break
                        val nextColon = findKeyColon(next.text)
                            ?: throw YamlError("expected key: value at line ${next.rawIndex + 1}")
                        pos = next.rawIndex + 1
                        putEntry(map, next.text, nextColon, parentIndent = itemCol)
                    }
                    out += map
                } else if (isSeqItem(itemText)) {
                    throw YamlError("nested inline sequence is not supported")
                } else {
                    pos = e.rawIndex + 1
                    out += parseScalar(itemText)
                }
            }
            return out
        }

        private fun putEntry(
            map: MutableMap<String, Any?>,
            text: String,
            colon: Int,
            parentIndent: Int
        ) {
            val key = parseKey(text.substring(0, colon))
            if (map.containsKey(key)) throw YamlError("duplicate key: $key")
            val rest = text.substring(colon + 1).trim()
            map[key] = parseValueAfterColon(rest, parentIndent)
        }

        private fun parseValueAfterColon(rest: String, parentIndent: Int): Any? {
            if (rest.isEmpty()) {
                val next = peek() ?: return null
                return if (next.indent > parentIndent) parseBlock(next.indent) else null
            }
            if (rest[0] == '|' || rest[0] == '>') {
                val header = BLOCK_HEADER.matchEntire(rest)
                    ?: throw YamlError("invalid block scalar header: $rest")
                return parseBlockScalar(
                    folded = header.groupValues[1] == ">",
                    chomp = header.groupValues[2].ifEmpty { header.groupValues[4] },
                    explicitIndent = header.groupValues[3].toIntOrNull(),
                    parentIndent = parentIndent
                )
            }
            return parseScalar(rest)
        }

        private fun parseBlockScalar(
            folded: Boolean,
            chomp: String,
            explicitIndent: Int?,
            parentIndent: Int
        ): String {
            var contentIndent: Int? = explicitIndent?.let { parentIndent + it }
            if (contentIndent == null) {
                var i = pos
                while (i < lines.size) {
                    val line = lines[i]
                    if (line.trim().isEmpty()) {
                        i++
                        continue
                    }
                    val indent = indentationOf(line, i)
                    if (indent > parentIndent) contentIndent = indent
                    break
                }
            }
            val indentForContent = contentIndent ?: return ""
            val content = ArrayList<String>()
            var i = pos
            while (i < lines.size) {
                val line = lines[i]
                if (line.trim().isEmpty()) {
                    // ブロック内の空行は内容に含める（末尾の扱いは chomp で決める）。
                    content += ""
                    i++
                    continue
                }
                val indent = indentationOf(line, i)
                if (indent < indentForContent) break
                content += line.substring(indentForContent)
                i++
            }
            pos = i
            val joined = content.joinToString("\n")
            val chomped = applyChomp(joined, chomp)
            return if (folded) {
                val foldedText = foldBlock(content)
                applyChomp(foldedText, chomp)
            } else {
                chomped
            }
        }

        /** `>` の折りたたみ。空行は改行、続く行は空白でつなぐ（シンプルな折りたたみ）。 */
        private fun foldBlock(content: List<String>): String {
            val sb = StringBuilder()
            var previousBlank = true
            var first = true
            content.forEach { line ->
                if (line.isBlank()) {
                    sb.append('\n')
                    previousBlank = true
                } else {
                    if (!first && !previousBlank) sb.append(' ')
                    sb.append(line.trim())
                    previousBlank = false
                    first = false
                }
            }
            return sb.toString()
        }

        /** ブロックスカラーの行末処理（`-` は落とす・`+` は残す・既定は1つの改行）。 */
        private fun applyChomp(joined: String, chomp: String): String {
            val stripped = joined.trimEnd('\n')
            val trailingNewlines = joined.length - stripped.length
            return when (chomp) {
                "-" -> stripped
                "+" -> stripped + "\n".repeat(trailingNewlines + 1)
                else -> if (stripped.isEmpty()) "" else "$stripped\n"
            }
        }

        private fun parseKey(raw: String): String {
            val key = raw.trim()
            if (key.isEmpty()) throw YamlError("empty key")
            if (key[0] == '\'' || key[0] == '"') {
                val value = parseQuoted(key)?.first ?: throw YamlError("broken quoted key")
                if (value.isEmpty()) throw YamlError("empty key")
                return value
            }
            return key
        }

        private fun parseScalar(rest: String): Any? {
            val text = rest.trim()
            if (text.isEmpty()) return null
            if (text[0] == '\'' || text[0] == '"') {
                val value = parseQuoted(text) ?: throw YamlError("unterminated quoted string")
                val tail = value.second.trim()
                if (tail.isNotEmpty() && !tail.startsWith("#")) throw YamlError("trailing content after quote")
                return value.first
            }
            if (text == "[]") return emptyList<Any?>()
            if (text == "{}") return emptyMap<String, Any?>()
            if (text[0] == '[' || text[0] == '{') throw YamlError("flow collections are not supported")
            if (text[0] == '&' || text[0] == '*' || text[0] == '!') throw YamlError("anchors/tags are not supported")

            val plain = stripPlainComment(text)
            if (plain.isEmpty()) return null
            return when {
                plain == "~" || plain.equals("null", ignoreCase = true) -> null
                plain.equals("true", ignoreCase = true) -> true
                plain.equals("false", ignoreCase = true) -> false
                INT.matches(plain) -> plain.replace("_", "").toLongOrNull() ?: plain
                else -> plain
            }
        }

        /** 先頭の引用符（' または "）を読む。戻り値は (値, 閉じた引用符の次の位置からの残り)。 */
        private fun parseQuoted(text: String): Pair<String, String>? {
            val quote = text[0]
            val sb = StringBuilder()
            var i = 1
            if (quote == '\'') {
                while (i < text.length) {
                    val c = text[i]
                    if (c == '\'') {
                        if (i + 1 < text.length && text[i + 1] == '\'') {
                            sb.append('\'')
                            i += 2
                            continue
                        }
                        return sb.toString() to text.substring(i + 1)
                    }
                    sb.append(c)
                    i++
                }
                return null
            }
            while (i < text.length) {
                val c = text[i]
                if (c == '\\') {
                    if (i + 1 >= text.length) return null
                    val esc = text[i + 1]
                    i += 2
                    when (esc) {
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        '0' -> sb.append('\u0000')
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        ' ' -> sb.append(' ')
                        'u' -> {
                            if (i + 4 > text.length) return null
                            val code = text.substring(i, i + 4).toIntOrNull(16) ?: return null
                            sb.append(code.toChar())
                            i += 4
                        }
                        'x' -> {
                            if (i + 2 > text.length) return null
                            val code = text.substring(i, i + 2).toIntOrNull(16) ?: return null
                            sb.append(code.toChar())
                            i += 2
                        }
                        else -> sb.append(esc)
                    }
                    continue
                }
                if (c == '"') return sb.toString() to text.substring(i + 1)
                sb.append(c)
                i++
            }
            return null
        }

        /** プレーンスカラーの末尾コメント（空白のあとの `#` 以降）を落とす。 */
        private fun stripPlainComment(text: String): String {
            var i = 0
            while (i < text.length) {
                if (text[i] == '#' && i > 0 && text[i - 1].isWhitespace()) {
                    return text.substring(0, i).trimEnd()
                }
                i++
            }
            return text.trimEnd()
        }

        /**
         * マッピングの `key: value` の区切りコロンの位置。引用符の中と、直後が空白/行末で
         * ないコロン（`12:30` や URL など）は区切りにしない。無ければ -1。
         */
        private fun findKeyColon(text: String): Int? {
            var i = 0
            var inSingle = false
            var inDouble = false
            while (i < text.length) {
                val c = text[i]
                if (inSingle) {
                    if (c == '\'') {
                        if (i + 1 < text.length && text[i + 1] == '\'') i++ else inSingle = false
                    }
                } else if (inDouble) {
                    when (c) {
                        '\\' -> i++
                        '"' -> inDouble = false
                    }
                } else {
                    when {
                        c == '\'' && i == 0 -> inSingle = true
                        c == '"' && i == 0 -> inDouble = true
                        c == ':' -> {
                            val next = text.getOrNull(i + 1)
                            if (next == null || next == ' ' || next == '\t') return i
                        }
                        c == '#' && i > 0 && text[i - 1].isWhitespace() -> return null
                    }
                }
                i++
            }
            return null
        }
    }
}
