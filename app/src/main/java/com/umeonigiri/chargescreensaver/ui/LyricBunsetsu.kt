package com.umeonigiri.chargescreensaver.ui

import java.text.BreakIterator
import java.util.Locale

/**
 * 歌詞の1行を文節に区切る（v1.9.23）。
 *
 * 依頼：「『だけ』『で』みたいに1文字ずつ時刻が付いている歌詞で、伸ばすところが最後の
 * 『で』1文字だけ上がって光ってしまう。文節のまとまり（『だけで』）ごとに上げてほしい」。
 *
 * AMLL などの TTML は `<span>だ</span><span>け</span><span>で</span>` のように1文字ずつ
 * 区切られていることがあり、単語ごとの継続時間だけで判定すると、長く伸ばしている
 * 最後の1文字だけがロングトーンになる。そこで行テキストを文節に区切り、ロングトーンの
 * 判定と演出を文節単位で行う（[LyricLongTone.spans]）。
 *
 * 区切り方（軽量・追加の依存なし）:
 *  1. `java.text.BreakIterator.getWordInstance(Locale.JAPANESE)`（Android ICU の辞書）で
 *     単語の切れ目を出す。
 *  2. ひらがなだけの塊は、末尾から助詞を剥がして細かくする
 *     （「だけで」→「だけ」＋「で」、「ここからは」→「ここ」＋「から」＋「は」）。
 *     文節の頭に付く助詞（「のことが」の「の」）も、頭から剥がして前の文節に付ける。
 *     助動詞（「てる」「だった」など）は剥がさず、その塊ごと直前の語に付ける
 *     （「立っ」＋「てる」＝「立ってる」）。
 *  3. 自立語＋付属語1つまでは1文節。助詞が2つ以上続くところ（「だけで」「からは」
 *     「までに」）は、それだけで1つの文節にする。
 *
 * 例：「頑張ってる いつでも ここに立ってるだけで」
 *  → 「頑張ってる」「いつでも」「ここに」「立ってる」「だけで」
 *
 * 辞書の切り方は端末の ICU によって「立っ／てる／だけ／で」にも
 * 「立／ってるだけで」にもなるので、どちらでも同じ文節になるようにしてある。
 * ひらがなだけの行は辞書が割れないことがあるので、区切れない塊は
 * [LyricLongTone.MAX_SPAN_CHARS] 文字までに絞る側で逃げる。
 */
internal object LyricBunsetsu {

    /** 文節の文字範囲（行テキストの添字。[end] は含まない）。 */
    data class Range(val start: Int, val end: Int)

    /** 塊の種類。どの文節に入るかを決めるのに使う。 */
    private enum class Kind {
        /** 自立語（名詞・動詞・形容詞・副詞・英単語など）。 */
        CONTENT,

        /** 助詞。2つ以上続くところは、それだけで1文節になる。 */
        PARTICLE,

        /** 助動詞・補助動詞（「てる」「た」「だ」「です」「だった」など）。直前の語に付く。 */
        AUXILIARY,

        /** 読点・句点・空白などの約物。直前の文節に付ける。 */
        PUNCT
    }

    private data class Chunk(val start: Int, val end: Int, val kind: Kind)

    /**
     * 助詞（付属語のうち、それだけで文節を作りうるもの）。
     *
     * 長いものから先に当てるので、ここに「でも」「から」などを入れておくと
     * 「いつでも」を「いつ」＋「で」＋「も」に割らずに済む。
     */
    private val PARTICLES = setOf(
        // 格助詞・係助詞・副助詞・終助詞・接続助詞（1文字）
        "が", "を", "に", "へ", "と", "で", "の", "も", "は", "や", "か", "ね", "よ",
        "な", "わ", "ぞ", "ぜ", "さ", "ば", "し", "ろ", "つ",
        // 2文字以上
        "から", "まで", "より", "だけ", "しか", "ばかり", "ばっかり", "くらい", "ぐらい",
        "ほど", "など", "なんか", "なんて", "って", "っても", "ても", "でも", "のに", "ので",
        "けど", "けれど", "けれども", "ながら", "たり", "だり", "には", "では", "とは", "にも",
        "へは", "からは", "からも", "までに", "ってば", "こそ", "さえ", "すら", "のみ", "とか",
        "やら", "かな", "かしら", "だって", "ったら", "だろう", "でしょう", "のです", "のか"
    )

    /**
     * 助動詞・補助動詞（そのままの形で直前の語に付くもの）。
     *
     * 「て」は助詞ではなくここに入れる（「歩い」＋「て」を1文節にするため）。
     */
    private val AUXILIARIES = setOf(
        "た", "だ", "て", "で", "です", "ます", "ません", "でした", "でしょう", "だろう",
        "ない", "ぬ", "ん", "う", "よう", "らしい", "そう", "べき", "たい", "たく",
        "れる", "られる", "せる", "させる", "てる", "でる", "てた", "でた", "ている",
        "でいる", "ていた", "でいた", "ちゃう", "じゃう", "てしまう", "でしまう", "っ"
    )

    /**
     * 塊の末尾がこれで終わっていたら助動詞・補助動詞（動詞の活用の続き）。
     *
     * 辞書が「立ってる」を1塊で返したときも、直前の「立」に付けられるようにするため。
     * 「あなた」「かかった」のような自立語を巻き込まないよう、2文字以上の形だけを置く。
     */
    private val AUXILIARY_SUFFIXES = listOf(
        "てる", "でる", "てた", "でた", "ている", "でいる", "ていた", "でいた",
        "てます", "ています", "ておく", "てしまう", "でしまう", "ちゃう", "じゃう",
        "だった", "でした", "ません", "んだ", "んです", "いた", "いだ", "いて", "いで",
        "えて", "べて", "めて", "せて", "ねて", "って", "んで", "わせて",
        "ない", "なかった", "てく", "でく", "てった"
    )

    /** 約物とみなす文字（空白は別に判定する）。 */
    private const val PUNCTUATION = "、。，．！？!?.,・…‥「」『』（）()［］[]【】〈〉《》〔〕：；:;､｡\"'“”‘’"

    /**
     * 行テキストを文節に区切る。[text] の全体を重なりなく覆う範囲を、前から順に返す。
     */
    fun groups(text: String): List<Range> {
        if (text.isEmpty()) return emptyList()
        val chunks = ArrayList<Chunk>(text.length / 2 + 2)
        val iterator = BreakIterator.getWordInstance(Locale.JAPANESE)
        iterator.setText(text)
        var start = iterator.first()
        var end = iterator.next()
        while (end != BreakIterator.DONE) {
            splitChunk(text, start, end, chunks)
            start = end
            end = iterator.next()
        }
        return group(chunks)
    }

    /** 辞書の1塊を、助詞を剥がして細かい塊に分ける。 */
    private fun splitChunk(text: String, start: Int, end: Int, out: MutableList<Chunk>) {
        if (start >= end) return
        val chunk = text.substring(start, end)
        if (isPunctuation(chunk)) {
            out += Chunk(start, end, Kind.PUNCT)
            return
        }
        if (!isHiraganaOnly(chunk)) {
            out += Chunk(start, end, Kind.CONTENT)
            return
        }
        // 末尾から助詞を1つずつ剥がす（「だけで」→「だけ」＋「で」）。
        val tail = ArrayList<Chunk>(3)
        var tailStart = end
        while (tailStart > start) {
            val length = longestParticleSuffix(text, start, tailStart)
            if (length <= 0) break
            tail.add(0, Chunk(tailStart - length, tailStart, Kind.PARTICLE))
            tailStart -= length
        }
        if (!acceptParticles(tail, tailStart - start)) {
            out += Chunk(start, end, classifyHiragana(chunk))
            return
        }
        if (tailStart <= start) {
            // 塊がまるごと助詞（「だけで」「までに」）。助詞の連続として扱う。
            out += expandCompoundParticles(tail, text)
            return
        }
        // 頭に付く助詞（「のことが」の「の」）は、頭から剥がして前の語に付ける。
        var headStart = start
        val headLength = longestParticlePrefix(text, headStart, tailStart)
        if (headLength >= 1 && (tailStart - headStart) - headLength >= 2) {
            out += Chunk(headStart, headStart + headLength, Kind.PARTICLE)
            headStart += headLength
        }
        if (tailStart > headStart) {
            out += Chunk(headStart, tailStart, classifyHiragana(text.substring(headStart, tailStart)))
        }
        out += expandCompoundParticles(tail, text)
    }

    /**
     * v2.3.1: 2つ以上の助詞が続く複合助詞（「からは」「までに」「からも」「ってば」など）を
     * 1語で [PARTICLES] に載せていると、[group] は「助詞が1つ」と数えて直前の語に付けてしまう
     * （「ここからは」が1文節になる）。先頭が2文字以上の登録済み助詞で、残りも登録済みの
     * 助詞に分けられるときは、ここで2つの助詞の塊に分けておき、[group] が「助詞の連なり」
     * として独立した文節にできるようにする。
     *
     * 「でも」「のに」「には」のように先頭が1文字のものは分けない（「いつでも」を
     * 「いつ」＋「で」＋「も」に割らないなど、これまでの区切りを変えない）。
     */
    private fun expandCompoundParticles(tail: List<Chunk>, text: String): List<Chunk> {
        if (tail.isEmpty()) return tail
        val expanded = ArrayList<Chunk>(tail.size + 1)
        tail.forEach { chunk ->
            val length = chunk.end - chunk.start
            var split: Pair<Int, Int>? = null
            // 先頭は2文字以上（「から」「まで」「って」など）。塊まるごとは1語扱いのまま。
            for (firstLen in (length - 1) downTo 2) {
                val head = text.substring(chunk.start, chunk.start + firstLen)
                val rest = text.substring(chunk.start + firstLen, chunk.end)
                if (head in PARTICLES && rest in PARTICLES) {
                    split = firstLen to (length - firstLen)
                    break
                }
            }
            val s = split
            if (s == null) {
                expanded += chunk
            } else {
                expanded += Chunk(chunk.start, chunk.start + s.first, Kind.PARTICLE)
                expanded += Chunk(chunk.start + s.first, chunk.end, Kind.PARTICLE)
            }
        }
        return expanded
    }

    /**
     * 剥がした助詞の連なりを採用するか。
     *
     * - 助詞が1つだけなら採用（「ここ」＋「に」＝「ここに」）。
     *   ただし頭が1文字だけになるなら剥がさない（「その」の「の」、「立」＋「つ」を割らない）。
     * - 2つ以上なら、いちばん左が2文字以上の助詞で始まるときだけ採用
     *   （「だけ」＋「で」、「から」＋「は」、「まで」＋「に」）。
     *   「が」＋「の」のような1文字ずつの連なりは、自立語の一部（「ことが」など）を
     *   割ってしまうので剥がさない。
     */
    private fun acceptParticles(tail: List<Chunk>, headLength: Int): Boolean {
        if (tail.isEmpty()) return false
        if (tail.size == 1) return headLength != 1
        return tail[0].end - tail[0].start >= 2
    }

    /**
     * ひらがなだけの塊の種類。助動詞・補助動詞なら直前の語に付ける。
     *
     * v1.9.24: 依頼「classifyHiragana() で、1文字のひらがなを助動詞として判定する処理が、
     * 助詞の判定より先に実行されています。このままだと『の』『が』『は』などの1文字の助詞も
     * AUXILIARY と判定される可能性があります」。
     *
     * 判定の順を「助詞として登録されているか」→「1文字だから助動詞」に改めた。
     *  - 助動詞の一覧（[AUXILIARIES]）と語尾（[AUXILIARY_SUFFIXES]）は従来どおり先に見る。
     *    「てる」「だった」のような形は、たとえ助詞と重なる字を含んでいても助動詞として扱う
     *    （「で」「た」は [AUXILIARIES] にも入っているので、ここの順番で従来の
     *    「立ってる」「歌っていた」の分割は変わらない）。
     *  - そのうえで **助詞の一覧に載っている字は、1文字という理由だけで助動詞にしない**。
     *    「が」「は」「の」「を」「に」「も」などが助詞のまま扱われる。
     *  - 助詞に無い1文字（「る」などの動詞の語尾）は、従来どおり助動詞（＝直前の語に付く）とみなす。
     */
    private fun classifyHiragana(text: String): Kind = when {
        text in AUXILIARIES -> Kind.AUXILIARY
        AUXILIARY_SUFFIXES.any { suffix -> text.endsWith(suffix) } -> Kind.AUXILIARY
        // 依頼（v1.9.24）：助詞として明確に登録されている字は、1文字でも助動詞にしない。
        text in PARTICLES -> Kind.PARTICLE
        // 助詞に無い1文字だけのひらがなは、動詞の語尾（「立ってる」の「る」など）とみなす。
        text.length == 1 -> Kind.AUXILIARY
        else -> Kind.CONTENT
    }

    /**
     * 塊を文節にまとめる。
     *
     * - 自立語は新しい文節を始める。
     * - 助動詞は直前の文節に付ける。
     * - 助詞が1つだけなら直前の文節に付け、2つ以上続くなら独立した文節にする
     *   （「だけで」「からは」「までに」）。
     * - 約物は直前の文節に付ける（行の先頭なら次の文節に付ける）。
     */
    private fun group(chunks: List<Chunk>): List<Range> {
        val out = ArrayList<Range>(chunks.size / 2 + 2)
        var pendingStart = -1
        var i = 0
        while (i < chunks.size) {
            val chunk = chunks[i]
            when (chunk.kind) {
                Kind.PUNCT -> {
                    if (out.isEmpty()) {
                        if (pendingStart < 0) pendingStart = chunk.start
                    } else {
                        out[out.lastIndex] = Range(out.last().start, chunk.end)
                    }
                    i++
                }

                Kind.AUXILIARY -> {
                    if (out.isEmpty()) out += Range(chunk.start, chunk.end)
                    else out[out.lastIndex] = Range(out.last().start, chunk.end)
                    i++
                }

                Kind.PARTICLE -> {
                    var j = i
                    while (j < chunks.size && chunks[j].kind == Kind.PARTICLE) j++
                    if (j - i >= 2 || out.isEmpty()) {
                        out += Range(if (pendingStart >= 0) pendingStart else chunk.start, chunks[j - 1].end)
                        pendingStart = -1
                    } else {
                        out[out.lastIndex] = Range(out.last().start, chunks[j - 1].end)
                    }
                    i = j
                }

                Kind.CONTENT -> {
                    out += Range(if (pendingStart >= 0) pendingStart else chunk.start, chunk.end)
                    pendingStart = -1
                    i++
                }
            }
        }
        return out
    }

    /** [start]〜[tail] の末尾に重なる、いちばん長い助詞の長さ（無ければ 0）。 */
    private fun longestParticleSuffix(text: String, start: Int, tail: Int): Int {
        for (length in 4 downTo 1) {
            if (tail - length < start) continue
            if (text.substring(tail - length, tail) in PARTICLES) return length
        }
        return 0
    }

    /** [start]〜[end] の先頭に重なる、いちばん長い助詞の長さ（無ければ 0）。 */
    private fun longestParticlePrefix(text: String, start: Int, end: Int): Int {
        for (length in 4 downTo 1) {
            if (start + length > end) continue
            if (text.substring(start, start + length) in PARTICLES) return length
        }
        return 0
    }

    /** 空白・約物だけの塊か。 */
    private fun isPunctuation(chunk: String): Boolean {
        var i = 0
        while (i < chunk.length) {
            val codePoint = chunk.codePointAt(i)
            val count = Character.charCount(codePoint)
            val isSpace = Character.isWhitespace(codePoint) || codePoint == 0x3000
            var isMark = true
            var k = i
            while (k < i + count) {
                if (!isMarkChar(chunk[k])) {
                    isMark = false
                    break
                }
                k++
            }
            if (!isSpace && !isMark) return false
            i += count
        }
        return true
    }

    private fun isMarkChar(char: Char): Boolean = PUNCTUATION.indexOf(char) >= 0

    /** ひらがな（と長音「ー」）だけの塊か。 */
    private fun isHiraganaOnly(chunk: String): Boolean {
        var i = 0
        while (i < chunk.length) {
            val codePoint = chunk.codePointAt(i)
            val hiragana = codePoint in 0x3041..0x3096 || codePoint in 0x309D..0x309F ||
                codePoint == 0x30FC
            if (!hiragana) return false
            i += Character.charCount(codePoint)
        }
        return true
    }
}
