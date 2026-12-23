package com.umeonigiri.chargescreensaver.lyrics

import java.text.Normalizer
import java.util.Locale

/**
 * 複数の歌詞提供元から取得した歌詞本文の一致度を計算する（v2.1.6 → v2.1.7 で改善）。
 *
 * 依頼：「全体的な歌詞取得方法を整理して正しい歌詞を取得するようにして /
 * たとえば複数の歌詞提供元を参照し、被っている部分が多いやつを採用するみたいに」。
 *
 * v2.1.6 までは文字 3-gram の集合で「短い方の集合のうち何割が相手に含まれるか」
 * （包含率）を比べていたため、短いフレーズやサビの一部だけが一致しても、
 * 短い方の歌詞が長い方に含まれているだけで高く評価されていた（v2.1.7 の指示書）。
 *
 * v2.1.7 からは次の条件を組み合わせる:
 *  - 文字 4-gram（[SHINGLE_SIZE]）の集合で比べる。
 *  - 一致度は Jaccard 係数（共通数 / 和集合数）。
 *  - 比較する歌詞が短すぎる（[MIN_TEXT_CODE_POINTS] 未満）場合は 0f。
 *  - 共通している shingle が少なすぎる（[MIN_SHARED_SHINGLES] 未満）場合は 0f。
 *  - しきい値は定数化し、取得診断を見て後から調整できるようにする。
 *
 * 短い歌詞は本文だけでは合議できなくても、曲名・アーティストのメタデータが
 * 強く一致すれば [LyricsProviderChain.resolveConsensus] の単独候補として採用される。
 *
 * Android に依存しないので、ユニットテストでそのまま検証できる。
 */
object LyricsConsensus {

    /** Jaccard 係数の最低値。実データでの確認後に調整できるよう定数化（v2.1.7）。 */
    const val CORROBORATE_THRESHOLD = 0.25f

    /** 比較に使う連続文字数（v2.1.7: 3-gram から 4-gram へ）。 */
    private const val SHINGLE_SIZE = 4

    /** これ未満の歌詞は、本文だけでは合議成立させない（v2.1.7）。 */
    private const val MIN_TEXT_CODE_POINTS = 80

    /** 共通している必要がある shingle の最低数（v2.1.7）。 */
    private const val MIN_SHARED_SHINGLES = 20

    /** 画面に出す主歌詞。間奏・空行を除く。 */
    fun displayedLines(song: LyricsSong): List<String> {
        val synced = song.synced
            .filterNot { it.isInterlude }
            .map { it.text.trim() }
            .filter { it.isNotEmpty() }
        if (synced.isNotEmpty()) return synced

        return song.plain.orEmpty()
            .lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
    }

    /** 比較用テキスト。行の境界は改行として残す。 */
    fun normalizedText(song: LyricsSong): String =
        displayedLines(song)
            .map(::normalizeLine)
            .filter { it.isNotEmpty() }
            .joinToString("\n")

    /** NFKC・小文字化し、文字と数字だけを残す。 */
    fun normalizeLine(line: String): String {
        val nfkc = Normalizer.normalize(line, Normalizer.Form.NFKC)
            .lowercase(Locale.ROOT)
        val out = StringBuilder(nfkc.length)
        var index = 0
        while (index < nfkc.length) {
            val codePoint = nfkc.codePointAt(index)
            if (Character.isLetterOrDigit(codePoint)) {
                out.appendCodePoint(codePoint)
            }
            index += Character.charCount(codePoint)
        }
        return out.toString()
    }

    /** Unicode code point 単位で連続文字列（4-gram）の集合を作る。 */
    fun shingles(text: String): Set<String> {
        val codePoints = text.codePoints().toArray()
        if (codePoints.size < SHINGLE_SIZE) return emptySet()

        return buildSet {
            for (start in 0..(codePoints.size - SHINGLE_SIZE)) {
                add(String(codePoints, start, SHINGLE_SIZE))
            }
        }
    }

    /**
     * 2つの歌詞本文の類似度（0f〜1f）。
     * Jaccard 係数 = 共通 shingle 数 / shingle の和集合数。
     * 短い歌詞や共通部分が少ない歌詞は 0f とし、合議の根拠に使わない。
     */
    fun similarity(a: LyricsSong, b: LyricsSong): Float {
        val textA = normalizedText(a)
        val textB = normalizedText(b)

        val countA = textA.codePointCount(0, textA.length)
        val countB = textB.codePointCount(0, textB.length)
        if (countA < MIN_TEXT_CODE_POINTS || countB < MIN_TEXT_CODE_POINTS) {
            return 0f
        }

        val setA = shingles(textA)
        val setB = shingles(textB)
        if (setA.isEmpty() || setB.isEmpty()) return 0f

        val shared = setA.count { it in setB }
        if (shared < MIN_SHARED_SHINGLES) return 0f

        val unionSize = setA.size + setB.size - shared
        if (unionSize <= 0) return 0f

        return shared.toFloat() / unionSize.toFloat()
    }

    /** しきい値以上なら、同じ曲の歌詞である裏付けがある。 */
    fun corroborates(a: LyricsSong, b: LyricsSong): Boolean =
        similarity(a, b) >= CORROBORATE_THRESHOLD

    /** 診断表示用の整数パーセント。 */
    fun percent(similarity: Float): Int =
        (similarity.coerceIn(0f, 1f) * 100f).toInt()
}
