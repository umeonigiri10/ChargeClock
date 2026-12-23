package com.umeonigiri.chargescreensaver.lyrics

/**
 * 背景ボーカル（コーラス）を「いつ出すか」の決まりごと（v1.9.14）。
 *
 * 依頼（2026-12-16 08:16 メール）:
 *  - 背景ボーカルは、その背景ボーカル自身の開始時刻に到達するまでは表示しない。
 *  - 表示が始まった後は、メインボーカルの歌唱が終了しても、**次のメイン歌詞に
 *    切り替わるまで**表示を維持する。
 *  - 次のメイン歌詞に切り替わるタイミングで、前のメイン歌詞に紐づく背景ボーカルを消す。
 *    次のメイン歌詞に背景ボーカルがあれば、その開始時刻に従って出す。
 *  - 背景ボーカルが表示対象として残っている間は、間奏アニメーション（「・・・」）に切り替えない。
 *
 * v1.9.13 までは背景ボーカル**自身の歌い終わり**（`endMs`）で消していたため、
 * メインの歌唱が先に終わる曲で、次の歌詞に切り替わる前にコーラスが消えていた。
 * v1.9.14 は「表示の終わり」を次のメイン歌詞の時刻に取り直す。
 *
 * 画面を持たない判断だけをここに置き、通常画面（`ScreensaverScreen`）・プレーヤーの
 * 歌詞タブ（`PlayerLyricShelfView`）・1行プレビュー（`PlayerMode`）が同じ関数を見る。
 */
object BackgroundVocals {

    /** 同時に下へ出す区間の最大数（1行にたくさん入っていても、下を埋め尽くさない）。 */
    const val MAX_ROWS = 2

    /** 区間の歌い始め（ミリ秒）。単語のタイミングがあれば最初の単語の時刻。 */
    fun startMsOf(segment: LyricLine): Long =
        segment.words.firstOrNull()?.startMs ?: segment.timeMs

    /** 区間の歌い終わり（ミリ秒）。単語のタイミングがあれば最後の単語の終わり。 */
    fun endMsOf(segment: LyricLine): Long {
        val start = startMsOf(segment)
        val wordEnd = segment.words.lastOrNull()?.endMs ?: -1L
        return if (wordEnd > start) wordEnd else segment.endMs
    }

    /**
     * その区間を出し始める時刻。区間自身の歌い始めと、親のメイン歌詞の時刻の遅いほう。
     *
     * 親の行より先に区間の時刻が入っている（TTML の並び順など）ことがあるため、
     * メイン歌詞が切り替わる前にコーラスだけが先に出ないようにする。
     */
    fun displayStartOf(line: LyricLine, segment: LyricLine): Long =
        maxOf(startMsOf(segment), line.timeMs)

    /**
     * [index] のメイン歌詞に付いた背景ボーカルを、出し終える時刻（v1.9.14）。
     *
     * ＝ 次のメイン歌詞（間奏の空行は飛ばす）の時刻。次の歌詞が無い曲の最後の行なら、
     * 曲の長さ（分からなければ [UNKNOWN]）まで。
     */
    fun displayEndOf(lines: List<LyricLine>, index: Int, durationMs: Long = 0L): Long {
        nextMainLineMs(lines, index)?.let { return it }
        return if (durationMs > 0L) durationMs else UNKNOWN
    }

    /** 出し終わりが分からないことを表す値。 */
    const val UNKNOWN = -1L

    /**
     * その区間を、いま [positionMs] で出しているか。
     *
     * 歌い始め（[displayStartOf]）に達するまでは出さない。出し終わり [displayEndMs] が
     * 分からない（[UNKNOWN] 以下）ときは、歌い始めから後はずっと出す。
     */
    fun isDisplayedAt(
        line: LyricLine,
        segment: LyricLine,
        displayEndMs: Long,
        positionMs: Long
    ): Boolean {
        if (segment.role != LyricRole.BACKGROUND || segment.text.isBlank()) return false
        val start = displayStartOf(line, segment)
        if (positionMs < start) return false
        // 出し終わり（次のメイン歌詞）が歌い始めより先に来ている区間は出さない。
        //   ここを見逃すと、次の歌詞に移った後もその前の行を出し続けてしまう。
        if (displayEndMs > UNKNOWN && displayEndMs <= start) return false
        return displayEndMs <= UNKNOWN || positionMs < displayEndMs
    }

    /**
     * いま背景ボーカルを出しているメイン歌詞の行番号（無ければ -1）。
     *
     * 表示の終わりが「次のメイン歌詞の時刻」なので、出している区間の親は必ず1行に決まる
     * （次のメイン歌詞に切り替わった時点で、前の行の区間は消える）。
     */
    fun activeParentIndex(
        lines: List<LyricLine>,
        positionMs: Long,
        durationMs: Long = 0L
    ): Int {
        var found = -1
        for (index in lines.indices) {
            val line = lines[index]
            if (line.role != LyricRole.MAIN) continue
            // 歌詞は時刻の順に並んでいるので、まだ来ていない行から先は見なくてよい。
            if (line.timeMs > positionMs) break
            if (line.background.isEmpty()) continue
            val end = displayEndOf(lines, index, durationMs)
            val shown = line.background.any { segment ->
                isDisplayedAt(line, segment, end, positionMs)
            }
            if (shown) found = index
        }
        return found
    }

    /**
     * いま出している背景ボーカルの区間（歌詞全体 [lines] から時刻で拾う）。
     *
     * 早く始まった順に [MAX_ROWS] 件まで。空文字の区間は出さない。
     */
    fun activeSegments(
        lines: List<LyricLine>,
        positionMs: Long,
        durationMs: Long = 0L
    ): List<LyricLine> {
        if (lines.isEmpty()) return emptyList()
        val found = ArrayList<LyricLine>(MAX_ROWS)
        for (index in lines.indices) {
            val line = lines[index]
            if (line.role != LyricRole.MAIN) continue
            if (line.timeMs > positionMs) break
            if (line.background.isEmpty()) continue
            val end = displayEndOf(lines, index, durationMs)
            for (segment in line.background) {
                if (isDisplayedAt(line, segment, end, positionMs)) found += segment
            }
        }
        if (found.isEmpty()) return emptyList()
        if (found.size == 1) return found
        return found.sortedBy { startMsOf(it) }.take(MAX_ROWS)
    }

    /** [index] より後で、いちばん近い実際の歌詞（間奏の空行は飛ばす）の時刻。 */
    fun nextMainLineMs(lines: List<LyricLine>, index: Int): Long? {
        var i = index + 1
        while (i < lines.size) {
            val line = lines[i]
            if (line.role == LyricRole.MAIN && line.text.isNotBlank()) return line.timeMs
            i++
        }
        return null
    }
}
