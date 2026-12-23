package com.umeonigiri.chargescreensaver.lyrics

/**
 * YRC 形式の歌詞（NetEase Cloud Music の単語同期歌詞）を読む（v1.6.0）。
 *
 * 1行が `[行の開始ms,行の長さms](単語の開始ms,単語の長さms,0)単語(…)単語…` の形。
 * 例:
 * ```
 * [830,4980](830,380,0)光(1210,330,0)の(1540,200,0)う(1740,430,0)た…
 * ```
 * 単語のテキストは、次の `(` の手前までとする。行の長さが 0 の行や、
 * 単語が1つも無い行は、時刻だけの「間奏」として残す。
 */
object YrcParser {

    private val LINE = Regex("""^\s*\[(\d{1,9}),(\d{1,9})\]\s?(.*)$""")

    private val WORD = Regex("""\((\d{1,9}),(\d{1,9})(?:,-?\d{1,3})?\)""")

    fun parse(raw: String?): List<LyricLine> {
        if (raw.isNullOrBlank()) return emptyList()

        val lines = ArrayList<LyricLine>()
        for (line in raw.lineSequence()) {
            val match = LINE.find(line) ?: continue
            val lineStart = match.groupValues[1].toLongOrNull() ?: continue
            val lineDuration = match.groupValues[2].toLongOrNull() ?: 0L
            val body = match.groupValues[3]
            val words = parseWords(body)
            val text = if (words.isNotEmpty()) WordHighlight.joinedText(words) else body.trim()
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

    private fun parseWords(body: String): List<WordTiming> {
        val matches = WORD.findAll(body).toList()
        if (matches.isEmpty()) return emptyList()
        val words = ArrayList<WordTiming>(matches.size)
        matches.forEachIndexed { index, match ->
            val start = match.groupValues[1].toLongOrNull() ?: return@forEachIndexed
            val duration = match.groupValues[2].toLongOrNull() ?: 0L
            val textEnd = matches.getOrNull(index + 1)?.range?.first ?: body.length
            val text = body.substring(match.range.last + 1, textEnd)
            if (text.isBlank()) return@forEachIndexed
            // 行の外へはみ出す単語（前奏の語など）は行の頭に丸める。
            val wordStart = start.coerceAtLeast(0L)
            words += WordTiming(
                startMs = wordStart,
                endMs = (wordStart + duration).coerceAtLeast(wordStart),
                text = text
            )
        }
        if (words.isEmpty()) return emptyList()
        // 単語が時刻順でないデータでも表示が壊れないように並べ替える。
        return words.sortedBy { it.startMs }
    }
}
