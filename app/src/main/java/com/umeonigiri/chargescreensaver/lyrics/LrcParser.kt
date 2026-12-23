package com.umeonigiri.chargescreensaver.lyrics

/**
 * 歌詞の中の1単語（または1音節）と、その歌い始め・歌い終わり（v1.6.0）。
 *
 * Apple Music やカラオケのように、現在行の中で「もう歌った単語」を明るく、
 * 「これから歌う単語」を控えめに描くために使う。TTML（lrc.red）と
 * YRC（NetEase Cloud Music）がこの単位のタイムスタンプを持つ。
 *
 * [text] は前後の単語との区切り（英語の空白など）もそのまま含む。
 */
data class WordTiming(
    val startMs: Long,
    val endMs: Long,
    val text: String
)

/**
 * その行がメインの歌詞か、背景ボーカル（コーラス）か（v1.9.12）。
 *
 * 背景ボーカルは、lrc.red の TTML が `ttm:role="x-bg"` で返す、メインの歌詞と
 * 重なって歌われる短い歌詞。メインの歌詞の下に小さく出すため、行の中で区別して持つ。
 */
enum class LyricRole {
    MAIN,
    BACKGROUND
}

/**
 * 同期歌詞の1行。[timeMs] は曲の頭からの経過ミリ秒。
 *
 * v1.3.2: 本文が空のタイムスタンプ行（`[01:23.45]` だけの行）も「間奏」として残すようにした。
 * 表示側ではこの行を Apple Music と同じ「・・・」で見せる。
 *
 * v1.6.0: 単語ごとのタイミング [words]（無ければ空）と、行の終わり [endMs]（不明なら -1）を持つ。
 *
 * v1.9.12: [background] に、この行と一緒に歌われる背景ボーカル（コーラス）の区間を持つ。
 * 背景ボーカルは「`ttm:role="x-bg"` と明示されていたもの」だけを入れる（role が無い・
 * 知らない値のものはメインの歌詞として扱い、推測で背景ボーカルにしない）。
 */
data class LyricLine(
    val timeMs: Long,
    val text: String,
    val endMs: Long = -1L,
    val words: List<WordTiming> = emptyList(),
    /** この行の背景ボーカル（それぞれが独立した歌い始め・歌い終わりを持つ）。 */
    val background: List<LyricLine> = emptyList(),
    /** メインの歌詞か背景ボーカルか（[background] の中身は BACKGROUND）。 */
    val role: LyricRole = LyricRole.MAIN
) {
    /** 本文が無い（＝間奏・イントロを表す）行か。 */
    val isInterlude: Boolean get() = text.isBlank()

    /** 単語ごとのタイミングを持つ行か（＝カラオケ風に塗り分けられる）。 */
    val hasWordTiming: Boolean get() = words.isNotEmpty()

}

/**
 * 間奏・前奏（イントロ）を「・・・」で出すための判定値（v1.3.2 → v1.9.19）。
 *
 * v1.9.17（依頼メール 2026-12-16 22:07「歌詞表示3点」）:
 *  - 前奏：最初の歌詞が始まるまでの空白が [INTRO_DOT_MIN_GAP_MS] 以上の場合のみ表示する。
 *  - 間奏：前の歌詞の終了から次の歌詞が始まるまでの空白が [INTERLUDE_DOT_MIN_GAP_MS] 以上の場合のみ表示する。
 *  - しきい値未満の区間では「・・・」を表示しない。表示対象の区間では、その区間内だけ表示する。
 *  - 前奏・間奏を区別し、実際の空白時間（ミリ秒）で比較する（[shouldShowInterludeDots]）。
 *
 * v1.9.19（依頼メール 2026-12-17「短い間奏でも「・・・」が表示される」）:
 *  - 間奏の長さは「歌い終わり」から「次の歌詞の始まり」までで数える。
 *  - 歌い終わりは本当の終了時刻だけを使う（`endMs`・最後の単語の終わり。TTML / YRC /
 *    Lyricsfile / キャッシュ）。**歌詞の開始時刻を終了時刻として代用しない**。
 *    v1.9.18 までは代用していたため、開始10秒・終了16秒・次19秒の歌詞を「10〜19秒の9秒の
 *    空白」と誤計算し、実際3秒の間奏にも「・・・」を出していた。
 *  - 終了時刻を持たない行同期の LRC は、タイムスタンプだけの空行（間奏行）の時刻を
 *    「ここから間奏」の印として使う（[interludeStartMs]）。
 *  - 終了時刻も空行も無く長さを判定できないときは、誤表示を防ぐため「・・・」を出さない。
 *  - 背景ボーカルがまだ出ているあいだは「・・・」にしない（[BackgroundVocals]、v1.9.14）。
 *
 * v1.9.20（依頼メール 2026-12-17「間奏の「・・・」が早く出る」）:
 *  - 空行の時刻が実際の歌い終わりより前にある曲（直前の歌詞が空行の時刻をまたいで
 *    続いている曲）では、再生位置が歌い終わり [interludeStartMs] に達するまで
 *    「・・・」にしない。達するまでは直前の歌詞を出し続ける。
 */
object LyricInterlude {

    /** 前奏の「・・・」を出す最小の空白（ms、v1.9.17）。 */
    const val INTRO_DOT_MIN_GAP_MS = 2_000L

    /** 間奏の「・・・」を出す最小の空白（ms、v1.9.17）。 */
    const val INTERLUDE_DOT_MIN_GAP_MS = 5_000L

    /** 時刻が分からないことを表す値（v1.9.19）。 */
    const val UNKNOWN_MS = -1L

    /**
     * [gapStartMs] から [gapEndMs] までの空白が、前奏（[isIntro]）・間奏の
     * 「・・・」を表示するしきい値以上か（v1.9.17）。
     * 区間が分からない（終わりが始まり以前、負の値など）ときは表示しない。
     */
    fun shouldShowInterludeDots(gapStartMs: Long, gapEndMs: Long, isIntro: Boolean): Boolean {
        if (gapStartMs < 0L || gapEndMs <= gapStartMs) return false
        val threshold = if (isIntro) INTRO_DOT_MIN_GAP_MS else INTERLUDE_DOT_MIN_GAP_MS
        return gapEndMs - gapStartMs >= threshold
    }

    /**
     * 歌詞の終了時刻（ミリ秒）。行の `endMs`、無ければ最後の単語の終わりを使う。
     * 終了時刻が分からない行は [UNKNOWN_MS] を返す。
     */
    fun knownEndMs(line: LyricLine): Long {
        val wordEnd = line.words.lastOrNull()?.endMs ?: UNKNOWN_MS
        return when {
            line.endMs > line.timeMs -> line.endMs
            wordEnd > line.timeMs -> wordEnd
            else -> UNKNOWN_MS
        }
    }

    /**
     * 間奏の始まり（＝前の歌詞を歌い終わる時刻）の見積もり（v1.9.19）。
     * 分からなければ [UNKNOWN_MS]（＝その間奏は「・・・」にしない）。
     *
     * 1. 本当の終了時刻（[knownEndMs]）があれば、それ。
     * 2. 無ければ LRC の空行（間奏行）の時刻 [markerMs]。ただし前の歌詞の開始より後にあるときだけ
     *    （空行は「ここから間奏」の印。前の歌詞と同時刻の空行は何も言っていないのと同じ）。
     * 3. どちらも無ければ [UNKNOWN_MS]。歌詞の開始時刻を終わりとして代用しない。
     */
    fun interludeStartMs(prev: LyricLine, markerMs: Long = UNKNOWN_MS): Long {
        val end = knownEndMs(prev)
        if (end > prev.timeMs) return end
        if (markerMs > prev.timeMs) return markerMs
        return UNKNOWN_MS
    }

    /**
     * 間奏の進捗 0..1（v1.3.3）。
     *
     * 間奏の開始時刻 [startMs] 〜 次の歌詞の時刻 [endMs] のどこを再生しているかを返す。
     * 画面の「・・・」をこの進捗に合わせて左から少しずつ濃くするために使う。
     * 区間が分からない（終わりが開始以前、曲の長さ不明など）ときは null。
     */
    fun progress(positionMs: Long, startMs: Long, endMs: Long): Float? {
        if (startMs < 0L || endMs <= startMs) return null
        val ratio = (positionMs - startMs).toDouble() / (endMs - startMs).toDouble()
        return ratio.coerceIn(0.0, 1.0).toFloat()
    }
}

/**
 * ある再生位置で画面に出す前後行。
 * [index] は現在行の [lines] 内の位置（まだ1行目より前なら -1）。
 * [isInterlude] が true のときは現在行の代わりに「・・・」を出す（[current] は null）。
 *
 * v1.3.3: 間奏のときは、その区間の開始・終了時刻（[interludeStartMs] /
 * [interludeEndMs]）も持つ。画面はこの区間に対する現在位置の割合で、
 * 「・・・」の3つのドットを左から順に濃くしていく。
 *
 * v1.9.14: 背景ボーカル（コーラス）がまだ出ているあいだは間奏にしない。
 * メインの歌唱が終わっただけでは「・・・」へ切り替えず、そのメイン歌詞と背景ボーカルを
 * 次のメイン歌詞に切り替わるまで出し続ける（[BackgroundVocals]）。
 *
 * v1.9.19: 間奏の長さは「本当の歌い終わり」（終了時刻・LRC の間奏行の時刻）から次の歌詞までで
 * 数える。長さが分からない LRC は間奏にしない（[LyricInterlude]）。
 *
 * v1.9.20: 空行の間奏は、再生位置が本当の歌い終わり（[interludeStartMs]）に達するまで
 * 「・・・」にしない（空行の時刻だけが先に来ている曲で、まだ歌っているのに切り替わっていた）。
 */
data class LyricWindow(
    val index: Int,
    val previous: LyricLine?,
    val current: LyricLine?,
    val next: LyricLine?,
    val isInterlude: Boolean = false,
    val interludeStartMs: Long = -1L,
    val interludeEndMs: Long = -1L
) {
    companion object {
        fun at(
            lines: List<LyricLine>,
            positionMs: Long,
            durationMs: Long = 0L
        ): LyricWindow {
            if (lines.isEmpty()) return LyricWindow(-1, null, null, null)
            val index = LrcParser.currentIndex(lines, positionMs)
            // v1.9.14: まだ出している背景ボーカルの親（メイン歌詞）の行番号。無ければ -1。
            val backgroundIndex = BackgroundVocals.activeParentIndex(lines, positionMs, durationMs)

            // 曲の頭〜最初の歌詞：最初の歌詞が始まるまでの空白がしきい値以上なら「・・・」。
            //   v1.9.17: 前奏（0〜最初の歌詞）は INTRO_DOT_MIN_GAP_MS と比較する。
            if (index < 0) {
                val first = nextText(lines, -1)
                val intro = first != null &&
                    LyricInterlude.shouldShowInterludeDots(0L, first.timeMs, isIntro = true)
                return LyricWindow(
                    index = index,
                    previous = null,
                    current = null,
                    next = first,
                    isInterlude = intro,
                    interludeStartMs = if (intro) 0L else -1L,
                    interludeEndMs = if (intro) first!!.timeMs else -1L
                )
            }

            val current = lines[index]
            val next = nextText(lines, index)
            val backgroundStillShowing = backgroundIndex >= 0

            // LRC の空行（間奏）。前後の行は飛ばして、実際の歌詞だけを添える。
            if (current.isInterlude) {
                // v1.9.14: 背景ボーカルがまだ出ているあいだは「・・・」にせず、
                //   その親のメイン歌詞を出したままにする（依頼 §4）。
                if (backgroundStillShowing) return normalWindow(lines, backgroundIndex)
                val prevIndex = previousTextIndex(lines, index)
                val prev = if (prevIndex >= 0) lines[prevIndex] else null
                // 空行（間奏行）の時刻。連続する空行は、最初の時刻を「ここから間奏」の印にする。
                val markerMs = startOfInterludeRun(lines, index)
                val isIntro = prev == null
                // v1.9.19: 間奏の始まりは、本当の歌い終わり（終了時刻）か、空行の時刻だけ。
                //   終了時刻も空行も無く長さを判定できないときは「・・・」を出さない
                //   （v1.9.18 までは歌詞の開始時刻を終わりに代用して、短い間奏にも出していた）。
                val gapStart = if (isIntro) 0L else LyricInterlude.interludeStartMs(prev!!, markerMs)
                val gapEnd = endOfInterlude(next, markerMs, durationMs)
                if (!LyricInterlude.shouldShowInterludeDots(gapStart, gapEnd, isIntro)) {
                    // しきい値未満・長さ不明の間奏には「・・・」を出さない。直前の歌詞をそのまま出し、
                    //   空行のぶんの高さ・空白を残さない（曲頭なら何も出さない）。
                    return if (prevIndex >= 0) {
                        normalWindow(lines, prevIndex)
                    } else {
                        LyricWindow(index = -1, previous = null, current = null, next = next)
                    }
                }
                // v1.9.20: 空行の時刻が実際の歌い終わりより前にある曲（直前の歌詞が空行の時刻を
                //   またいで続いている曲）では、再生位置が歌い終わりに達するまで間奏にしない。
                //   達するまでは直前の歌詞を出し続ける（例: 直前の歌詞10〜22秒・空行20秒の曲は、
                //   20〜22秒のあいだも直前の歌詞のまま）。
                if (positionMs < gapStart) {
                    return if (prevIndex >= 0) {
                        normalWindow(lines, prevIndex)
                    } else {
                        LyricWindow(index = -1, previous = null, current = null, next = next)
                    }
                }
                // 表示対象の区間（歌い終わり〜次の歌詞）の内側だけで「・・・」を出す。
                return LyricWindow(
                    index = index,
                    previous = null,
                    current = null,
                    next = next,
                    isInterlude = true,
                    interludeStartMs = gapStart,
                    interludeEndMs = gapEnd
                )
            }

            // 空行が入っていない曲でも、歌い終わりから次の歌詞までがしきい値以上
            //   空く間奏は「・・・」にする（v1.9.17: 実際の空白時間で比較）。
            if (next != null) {
                // v1.9.19: 使うのは本当の終了時刻だけ（TTML / YRC / Lyricsfile / キャッシュ）。
                //   行同期の LRC は歌い終わりが分からないので、開始時刻で代用せず出さない
                //   （分からない値のまま shouldShowInterludeDots が false を返す）。
                val gapStart = LyricInterlude.knownEndMs(current)
                val gapEnd = next.timeMs
                val qualifies = LyricInterlude.shouldShowInterludeDots(
                    gapStartMs = gapStart,
                    gapEndMs = gapEnd,
                    isIntro = false
                )
                // v1.9.14: 背景ボーカルが残っているあいだは間奏扱いにしない（依頼 §4）。
                //   メインの歌唱が終わったことだけを理由に「・・・」へ切り替えない。
                if (qualifies && !backgroundStillShowing && positionMs >= gapStart) {
                    return LyricWindow(
                        index = index,
                        previous = null,
                        current = null,
                        next = next,
                        isInterlude = true,
                        // 実際の歌い終わりから、次の歌詞の頭までを間奏として数える。
                        interludeStartMs = gapStart,
                        interludeEndMs = gapEnd
                    )
                }
            }

            // 背景ボーカルを出している行が現在行と違う（＝間奏の空行に入った）ときは、
            //   その親の行を現在行として出す。
            if (backgroundStillShowing && backgroundIndex != index) {
                return normalWindow(lines, backgroundIndex)
            }

            return normalWindow(lines, index)
        }

        /** 間奏にしない、ふつうの歌詞の窓（v1.9.14 に切り出し）。 */
        private fun normalWindow(lines: List<LyricLine>, index: Int): LyricWindow =
            LyricWindow(
                index = index,
                previous = previousText(lines, index),
                current = lines[index],
                next = nextText(lines, index),
                isInterlude = false
            )

        /** 間奏の終わり。次の歌詞がなければ曲の終わり（分からなければ未設定）。 */
        private fun endOfInterlude(next: LyricLine?, startMs: Long, durationMs: Long): Long =
            next?.timeMs ?: durationMs.takeIf { it > startMs } ?: -1L

        /**
         * 連続する間奏行は1つの間奏として扱い、その最初の時刻を返す（v1.3.3）。
         * これがないと、空行が何行も続く曲でドットが行ごとに最初からやり直しになる。
         */
        private fun startOfInterludeRun(lines: List<LyricLine>, index: Int): Long {
            var i = index
            while (i - 1 >= 0 && lines[i - 1].isInterlude) i--
            return lines[i].timeMs
        }

        /** [index] より前で、いちばん近い実際の歌詞（間奏行は飛ばす）。 */
        private fun previousText(lines: List<LyricLine>, index: Int): LyricLine? =
            previousTextIndex(lines, index).let { if (it >= 0) lines[it] else null }

        /** [index] より前で、いちばん近い実際の歌詞の行番号（無ければ -1）。 */
        private fun previousTextIndex(lines: List<LyricLine>, index: Int): Int {
            var i = index - 1
            while (i >= 0) {
                if (!lines[i].isInterlude) return i
                i--
            }
            return -1
        }

        /** [index] より後で、いちばん近い実際の歌詞（間奏行は飛ばす）。 */
        private fun nextText(lines: List<LyricLine>, index: Int): LyricLine? {
            var i = index + 1
            while (i < lines.size) {
                if (!lines[i].isInterlude) return lines[i]
                i++
            }
            return null
        }
    }
}

/**
 * LRC 形式（`[mm:ss.xx]歌詞`）のパーサー。
 *
 * 対応するもの:
 * - `[00:12.34]` / `[00:12.345]` / `[00:12.3]` / `[00:12]`（小数桁は 1〜3 桁、なければ 0）
 * - 1行に複数のタイムスタンプ（`[00:12.00][01:20.50]サビ`）
 * - `[offset:+500]`（全行の時刻をまとめてずらす。ミリ秒）
 * - `[ar:]` `[ti:]` `[al:]` `[by:]` などのメタデータ行（無視する）
 * - 時刻だけの空行（v1.3.2 からは**間奏行**として残す。表示は「・・・」）
 *
 * 時刻順に並べ替え、まったく同じ（時刻・本文）の行は重複を除く。
 */
object LrcParser {

    /** `[分:秒]` または `[分:秒.小数]`。分は3桁まで許容する（長い曲・誤記対策）。 */
    private val TIME_TAG = Regex("""\[(\d{1,3}):(\d{1,2})(?:[.:](\d{1,3}))?]""")

    /** `[offset:+500]` / `[offset:-250]` */
    private val OFFSET_TAG = Regex("""\[offset:\s*([+-]?\d{1,7})]""", RegexOption.IGNORE_CASE)

    fun parse(raw: String?): List<LyricLine> {
        if (raw.isNullOrBlank()) return emptyList()

        val offsetMs = OFFSET_TAG.find(raw)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
        val parsed = ArrayList<LyricLine>()

        for (line in raw.lineSequence()) {
            val stamps = TIME_TAG.findAll(line).toList()
            if (stamps.isEmpty()) continue

            // 最後のタイムスタンプより後ろが歌詞本文。空なら「間奏」として残す。
            val text = line.substring(stamps.last().range.last + 1).trim()

            for (stamp in stamps) {
                val minutes = stamp.groupValues[1].toLongOrNull() ?: continue
                val seconds = stamp.groupValues[2].toLongOrNull() ?: continue
                val fraction = stamp.groupValues[3]
                val fractionMs = when (fraction.length) {
                    0 -> 0L
                    1 -> fraction.toLong() * 100L
                    2 -> fraction.toLong() * 10L
                    else -> fraction.toLong()
                }
                val timeMs = ((minutes * 60L + seconds) * 1000L + fractionMs + offsetMs)
                    .coerceAtLeast(0L)
                parsed += LyricLine(timeMs = timeMs, text = text)
            }
        }

        if (parsed.isEmpty()) return emptyList()
        return parsed
            .distinct()
            .sortedBy { it.timeMs }
    }

    /**
     * [positionMs] の時点で表示すべき行の添字。
     * まだ最初の行より前なら -1。時刻が同じ行が複数あるときは、その中で最後の行を返す。
     */
    fun currentIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty()) return -1
        var low = 0
        var high = lines.size - 1
        var answer = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].timeMs <= positionMs) {
                answer = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return answer
    }
}
