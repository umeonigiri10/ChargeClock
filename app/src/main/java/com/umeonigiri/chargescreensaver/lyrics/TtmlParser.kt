package com.umeonigiri.chargescreensaver.lyrics

/**
 * TTML 形式の歌詞（lrc.red が返すもの）を読む（v1.6.0）。
 *
 * 形は W3C の TTML のごく一部で、歌詞の1行が `<p begin="..." end="...">`、
 * その中の単語・音節が `<span begin="..." end="...">text</span>` になっている。
 * 例（英語）: `<p begin="33.642" end="35.909"><span begin="33.642" end="33.958">Sing</span> <span ...>to</span> ...</p>`
 * 例（日本語）: `<p begin="0.789" end="5.392"><span ...>光</span><span ...>の</span><span ...>しずく</span>...</p>`
 *
 * - `<span>` の間の空白テキスト（英語の語間）は、前の単語の末尾に付けて残す。
 * - 日本語のように `<span>` が隙間なく続く場合は、そのまま連結する。
 * - `<br/>` は語間の空白として扱う（1行の歌詞として表示するため）。
 * - `ttm:role="x-bg"`（背景ボーカル・コーラス）は、**メインの歌詞と分けて** その行の
 *   [LyricLine.background] に入れる（v1.9.12）。lrc.red はメインの行の中に
 *   `<span ttm:role="x-bg"><span begin="..." end="...">(We</span> ...</span>` の形で、
 *   背景ボーカルの区間を入れ子の `<span>`（単語のタイミング付き）で返す。
 *   区間そのものの `begin` / `end` が無いときは、中の最初の単語の歌い始めと
 *   最後の単語の歌い終わりから決める。role が無い・知らない値のものはメインの歌詞として
 *   扱い、**推測で背景ボーカルにしない**。
 * - `ttm:role="x-translation"`（訳詞）と `x-roman`（ラテン文字化）は**読み飛ばす**（v1.6.4）。
 *   AMLL の TTML は訳詞とよみを `<p>` の中に並べて返すため、そのまま単語として読むと
 *   歌詞の後ろに中国語の訳とローマ字がつながって表示される。
 * - 行そのものに `ttm:role="x-bg"` が付いた `<p>`（背景ボーカルだけの行）は、
 *   その時刻に重なるメインの行の [LyricLine.background] に付け替える。
 * - 時刻は秒（`19.764`）・分:秒（`1:00.998`）・時:分:秒（`00:01:02.345`）・
 *   `1234ms` / `1.5s` のような単位付きに対応する。
 */
object TtmlParser {

    private val P_BLOCK = Regex(
        """<p\b([^>]*)>(.*?)</p\s*>""",
        setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE)
    )

    /** 開始タグ・終了タグ・自己終了タグを拾う（属性値の中の `>` に惑わされないようにする）。 */
    private val TAG = Regex(
        """<\s*(/?)\s*([A-Za-z][\w:.-]*)((?:[^>"']|"[^"]*"|'[^']*')*?)\s*(/?)>""",
        RegexOption.DOT_MATCHES_ALL
    )

    private val ATTR = Regex("""([\w:.-]+)\s*=\s*"([^"]*)"""")

    fun parse(raw: String?): List<LyricLine> {
        if (raw.isNullOrBlank()) return emptyList()

        val lines = ArrayList<LyricLine>()
        // 行そのものが背景ボーカルの `<p>`（v1.9.12）。メインの行が決まってから付け替える。
        val backgroundParagraphs = ArrayList<LyricLine>()
        for (block in P_BLOCK.findAll(raw)) {
            val attrs = attributes(block.groupValues[1])
            val begin = TtmlTime.parse(attrs["begin"]) ?: continue
            val end = TtmlTime.parse(attrs["end"]) ?: -1L
            val isBackgroundParagraph = isBackgroundRole(attrs)
            val parsed = parseWords(block.groupValues[2], lineBeginMs = begin, lineEndMs = end)
            val words = parsed.words
            val text = WordHighlight.joinedText(words)
            // 単語も本文も無い <p> は行として残さない（空行はタイミングだけの行として残す）。
            if (words.isEmpty() && text.isEmpty() && begin <= 0L) continue
            val line = LyricLine(
                timeMs = begin,
                text = text,
                endMs = end,
                words = words,
                background = parsed.background,
                role = if (isBackgroundParagraph) LyricRole.BACKGROUND else LyricRole.MAIN
            )
            if (isBackgroundParagraph) backgroundParagraphs += line else lines += line
        }
        if (lines.isEmpty()) return emptyList()
        val sorted = lines.distinct().sortedBy { it.timeMs }
        if (backgroundParagraphs.isEmpty()) return sorted
        return attachBackgroundParagraphs(sorted, backgroundParagraphs)
    }

    /**
     * 背景ボーカルだけの行（`<p ttm:role="x-bg">`）を、時刻の重なるメインの行へ付ける（v1.9.12）。
     *
     * 行の中の `<span ttm:role="x-bg">`（lrc.red の形）と表示のしかたを揃えるため、
     * 行としては並べず、歌っているメインの行の [LyricLine.background] に入れる。
     * 重なる行が無いときは、直前のメインの行（先頭の行より前なら先頭の行）に付ける。
     */
    private fun attachBackgroundParagraphs(
        lines: List<LyricLine>,
        background: List<LyricLine>
    ): List<LyricLine> {
        val extra = HashMap<Int, MutableList<LyricLine>>()
        background.forEach { bg ->
            val index = bestHostIndex(lines, bg)
            extra.getOrPut(index) { ArrayList() } += bg.copy(role = LyricRole.BACKGROUND)
        }
        return lines.mapIndexed { index, line ->
            val attached = extra[index] ?: return@mapIndexed line
            line.copy(background = (line.background + attached).sortedBy { it.timeMs })
        }
    }

    /** その背景ボーカル行を付けるメイン行の添字（重なりがいちばん大きい行→直前の行）。 */
    private fun bestHostIndex(lines: List<LyricLine>, background: LyricLine): Int {
        val bgEnd = background.endMs.takeIf { it > background.timeMs }
            ?: (background.words.lastOrNull()?.endMs ?: background.timeMs)
        var best = -1
        var bestOverlap = 0L
        lines.forEachIndexed { index, line ->
            val lineEnd = line.endMs.takeIf { it > line.timeMs }
                ?: (line.words.lastOrNull()?.endMs ?: line.timeMs)
            val overlap = minOf(bgEnd, lineEnd) - maxOf(background.timeMs, line.timeMs)
            if (overlap > bestOverlap) {
                bestOverlap = overlap
                best = index
            }
        }
        if (best >= 0) return best
        // 重なりが無いときは、背景ボーカルより前に始まった最後の行（無ければ先頭）。
        return lines.indexOfLast { it.timeMs <= background.timeMs }.coerceAtLeast(0)
    }

    /** `<p>` の中身から単語（`<span>`）とその間の空白を読む。 */
    private fun parseWords(body: String, lineBeginMs: Long, lineEndMs: Long): ParsedWords {
        val words = ArrayList<WordTiming>()
        val background = ArrayList<LyricLine>()
        var depth = 0
        /** 読み飛ばしている要素（訳詞・よみ）の入れ子の深さ（v1.6.4）。0 なら読み飛ばしていない。 */
        var skipDepth = 0
        /** 背景ボーカル（`ttm:role="x-bg"`）の中にいるか（v1.9.12。1 なら中）。 */
        var inBackground = 0
        var bgBegin = -1L
        var bgEnd = -1L
        val bgWords = ArrayList<WordTiming>()
        var begin = -1L
        var end = -1L
        val buffer = StringBuilder()
        var cursor = 0

        /** いま単語として並べている深さ（メインは 0、背景ボーカルの中は 1）。 */
        fun wordLevel(): Int = if (inBackground > 0) 1 else 0

        /** いま単語を入れている先（メインの歌詞か、背景ボーカルか）。 */
        fun sink(): MutableList<WordTiming> = if (inBackground > 0) bgWords else words

        fun finishWord() {
            val text = buffer.toString()
            buffer.setLength(0)
            if (text.isBlank()) return
            val word = WordTiming(startMs = begin, endMs = end, text = text)
            if (inBackground > 0) bgWords += word else words += word
        }

        /** 背景ボーカルの区間を閉じる（中の単語から時刻を決めて保持する）。 */
        fun finishBackground() {
            if (inBackground == 0) return
            if (buffer.isNotEmpty()) finishWord()
            if (bgWords.isNotEmpty()) {
                val fixed = normalize(
                    bgWords.toList(),
                    lineBeginMs = if (bgBegin >= 0L) bgBegin else lineBeginMs,
                    lineEndMs = if (bgEnd >= 0L) bgEnd else lineEndMs
                )
                val text = WordHighlight.joinedText(fixed)
                if (text.isNotBlank()) {
                    background += LyricLine(
                        timeMs = fixed.first().startMs,
                        text = text,
                        endMs = fixed.last().endMs,
                        words = fixed,
                        role = LyricRole.BACKGROUND
                    )
                }
            }
            bgWords.clear()
            bgBegin = -1L
            bgEnd = -1L
            inBackground = 0
            begin = -1L
            end = -1L
        }

        TAG.findAll(body).forEach { tag ->
            // タグの手前のテキストノード（読み飛ばしている中の文字は捨てる）
            if (tag.range.first > cursor && skipDepth == 0) {
                appendText(
                    text = body.substring(cursor, tag.range.first),
                    target = sink(),
                    buffer = buffer,
                    insideWord = depth > wordLevel(),
                    // 背景ボーカルは `<span ttm:role="x-bg">（ハモリ）</span>` のように
                    // 中の `<span>` を持たないことがある。そのときの文字も区間の歌詞にする。
                    leadingAsWord = inBackground > 0
                )
            }
            cursor = tag.range.last + 1
            val closing = tag.groupValues[1] == "/"
            val name = tag.groupValues[2].lowercase().substringAfter(':')
            val selfClosing = tag.groupValues[4] == "/"

            // 訳詞・よみの中は、対応する </span> が来るまで何も読まない。
            if (skipDepth > 0) {
                if (name == "span") {
                    if (closing) skipDepth-- else if (!selfClosing) skipDepth++
                }
                return@forEach
            }

            if (name == "br") {
                if (depth > wordLevel()) buffer.append(' ') else appendSpaceToLastWord(sink())
                return@forEach
            }
            if (name != "span") return@forEach

            if (closing) {
                if (depth == 0) return@forEach
                depth--
                // 単語は「その深さの span」が閉じたときに確定する（メインは 0、背景は 1）。
                if (depth == wordLevel()) finishWord()
                // 背景ボーカルの区間そのものが閉じたら、区間をまとめて保持する。
                if (depth == 0 && inBackground > 0) finishBackground()
                return@forEach
            }
            if (selfClosing) return@forEach
            if (depth == wordLevel()) {
                val attrs = attributes(tag.groupValues[3])
                if (isNonSpokenRole(attrs)) {
                    skipDepth = 1
                    return@forEach
                }
                // v1.9.12: メインの行の中の x-bg は、ここから閉じるまでを背景ボーカルとして読む。
                if (depth == 0 && isBackgroundRole(attrs)) {
                    finishWord()
                    inBackground = 1
                    bgBegin = TtmlTime.parse(attrs["begin"]) ?: -1L
                    bgEnd = TtmlTime.parse(attrs["end"]) ?: -1L
                    /// 中の `<span>` を持たない背景ボーカルは、区間の時刻をそのまま使う。
                    begin = bgBegin
                    end = bgEnd
                    buffer.setLength(0)
                    depth++
                    return@forEach
                }
                begin = TtmlTime.parse(attrs["begin"]) ?: -1L
                end = TtmlTime.parse(attrs["end"]) ?: -1L
                buffer.setLength(0)
            }
            depth++
        }
        if (cursor < body.length && skipDepth == 0) {
            appendText(
                text = body.substring(cursor),
                target = sink(),
                buffer = buffer,
                insideWord = depth > wordLevel(),
                leadingAsWord = inBackground > 0
            )
        }
        if (depth > 0) finishWord()
        if (inBackground > 0) finishBackground()

        return ParsedWords(normalize(words, lineBeginMs, lineEndMs), background)
    }

    /** 1つの `<p>` から読んだもの（メインの単語と、背景ボーカルの区間）。 */
    private class ParsedWords(
        val words: List<WordTiming>,
        val background: List<LyricLine>
    )

    /**
     * 歌詞として読まない（訳詞・よみ）の `<span>` か（v1.6.4）。
     * AMLL の TTML は `ttm:role="x-translation"` / `x-roman` で行の中に並べて返す。
     */
    fun isNonSpokenRole(attrs: Map<String, String>): Boolean {
        val role = roleOf(attrs) ?: return false
        return role == "x-translation" || role == "x-roman" || role == "x-transliteration"
    }

    /**
     * 背景ボーカル（コーラス）を表す `<span>` / `<p>` か（v1.9.12）。
     *
     * TTML の `ttm:role="x-bg"` が根拠で、**明示されているときだけ** true。
     * 属性名は名前空間を考慮して `ttm:role`（接頭辞が違う場合はローカル名 `role`）を見る。
     * 値の一部が `x-bg` を含むだけのもの（`x-bg-foo` など）は背景ボーカルとしない。
     */
    fun isBackgroundRole(attrs: Map<String, String>): Boolean = roleOf(attrs) == "x-bg"

    /** `ttm:role`（または接頭辞の違う `*:role`・裸の `role`）の値を小文字で返す。 */
    private fun roleOf(attrs: Map<String, String>): String? {
        val raw = attrs["ttm:role"]
            ?: attrs.entries.firstOrNull { it.key.substringAfter(':') == "role" }?.value
            ?: return null
        val value = raw.trim().lowercase()
        return value.takeIf { it.isNotEmpty() }
    }

    /**
     * 単語の外側のテキストは、直前の単語の末尾へ足す（英語の語間の空白・記号）。
     * 最初の単語より前の空白は捨てる。
     * [insideWord] が true のとき（単語の `<span>` の中）は、その単語の文字として溜める。
     */
    private fun appendText(
        text: String,
        target: MutableList<WordTiming>,
        buffer: StringBuilder,
        insideWord: Boolean,
        leadingAsWord: Boolean = false
    ) {
        if (text.isEmpty()) return
        val decoded = decodeEntities(text)
        if (insideWord) {
            buffer.append(decoded)
            return
        }
        if (decoded.isBlank()) {
            if (target.isNotEmpty()) appendToLastWord(target, " ")
            return
        }
        if (target.isEmpty() && leadingAsWord) {
            // 区間の中に単語の `<span>` が無い形の背景ボーカル。本文をそのまま1単語にする。
            buffer.append(decoded)
            return
        }
        appendToLastWord(target, decoded)
    }

    private fun appendToLastWord(words: MutableList<WordTiming>, text: String) {
        if (words.isEmpty()) return
        val last = words.removeAt(words.lastIndex)
        words += last.copy(text = last.text + text)
    }

    private fun appendSpaceToLastWord(words: MutableList<WordTiming>) {
        if (words.isEmpty()) return
        val last = words.removeAt(words.lastIndex)
        if (!last.text.endsWith(' ')) words += last.copy(text = last.text + " ") else words += last
    }

    /**
     * 時刻の穴埋めと、行の前後の空白の整理。
     * 開始時刻が無い単語は直前の単語の終わり（無ければ行の頭）から歌い始めたことにする。
     *
     * v2.3.18: 提供元データに時刻の逆転（前の単語より前の開始時刻）があっても、
     * 開始時刻が単調非減少になるよう補正する（後続の二分探索・カラオケ進捗の前提を守る）。
     */
    private fun normalize(words: List<WordTiming>, lineBeginMs: Long, lineEndMs: Long): List<WordTiming> {
        if (words.isEmpty()) return emptyList()
        val fixed = ArrayList<WordTiming>(words.size)
        var previousEnd = lineBeginMs
        var previousStart = lineBeginMs
        words.forEachIndexed { index, word ->
            val rawStart = if (word.startMs >= 0L) word.startMs else previousEnd
            val start = rawStart.coerceAtLeast(previousStart)
            var end = word.endMs
            if (end <= start) {
                val nextStart = words.getOrNull(index + 1)?.let { next ->
                    if (next.startMs >= 0L) next.startMs.coerceAtLeast(start) else null
                }
                end = nextStart?.takeIf { it > start }
                    ?: lineEndMs.takeIf { it > start }
                    ?: start
            }
            fixed += word.copy(startMs = start, endMs = end)
            previousStart = start
            previousEnd = end
        }
        val first = fixed.first()
        fixed[0] = first.copy(text = first.text.trimStart())
        val last = fixed.last()
        fixed[fixed.lastIndex] = last.copy(text = last.text.trimEnd())
        return fixed
    }

    private fun attributes(raw: String): Map<String, String> =
        ATTR.findAll(raw).associate { it.groupValues[1].lowercase() to it.groupValues[2] }
    /** XML の実体参照を戻す（`&amp;` `&#39;` など）。 */
    fun decodeEntities(text: String): String {
        if (!text.contains('&')) return text
        val builder = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c != '&') {
                builder.append(c)
                i++
                continue
            }
            val semicolon = text.indexOf(';', i + 1)
            if (semicolon < 0 || semicolon - i > 10) {
                builder.append(c)
                i++
                continue
            }
            val entity = text.substring(i + 1, semicolon)
            val decoded = when {
                entity == "amp" -> "&"
                entity == "lt" -> "<"
                entity == "gt" -> ">"
                entity == "quot" -> "\""
                entity == "apos" -> "'"
                entity.startsWith("#x") || entity.startsWith("#X") ->
                    entity.substring(2).toIntOrNull(16)?.let { codePoint(it) }

                entity.startsWith("#") -> entity.substring(1).toIntOrNull()?.let { codePoint(it) }
                else -> null
            }
            if (decoded != null) {
                builder.append(decoded)
                i = semicolon + 1
            } else {
                builder.append(c)
                i++
            }
        }
        return builder.toString()
    }

    private fun codePoint(value: Int): String? =
        if (value in 0..0x10FFFF) String(Character.toChars(value)) else null
}

/**
 * TTML の時刻表記をミリ秒にする（v1.6.0）。
 *
 * - 単位付き: `1234ms` / `1.5s` / `2m` / `1h`
 * - コロン区切り: `1:00.998`（分:秒）/ `00:01:02.345`（時:分:秒）
 * - 単位なしの数: 秒として読む（lrc.red は `19.764` の形で返す）
 */
object TtmlTime {

    fun parse(raw: String?): Long? {
        val value = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val ms = runCatching { toMillis(value) }.getOrNull() ?: return null
        if (!ms.isFinite() || ms < 0.0) return null
        return ms.toLong()
    }

    private fun toMillis(value: String): Double = when {
        value.endsWith("ms", ignoreCase = true) -> value.dropLast(2).toDouble() // ミリ秒
        value.endsWith("s", ignoreCase = true) -> value.dropLast(1).toDouble() * 1_000.0
        value.endsWith("m", ignoreCase = true) -> value.dropLast(1).toDouble() * 60_000.0
        value.endsWith("h", ignoreCase = true) -> value.dropLast(1).toDouble() * 3_600_000.0
        value.contains(':') -> fromColons(value)
        else -> value.toDouble() * 1_000.0
    }

    private fun fromColons(value: String): Double {
        val parts = value.split(':')
        if (parts.isEmpty() || parts.size > 3) error("bad time: $value")
        var total = 0.0
        parts.forEachIndexed { index, part ->
            val number = part.toDouble()
            val weight = when (parts.size - index) {
                1 -> 1.0            // 秒
                2 -> 60.0           // 分
                else -> 3_600.0     // 時
            }
            total += number * weight
        }
        return total * 1_000.0
    }
}
