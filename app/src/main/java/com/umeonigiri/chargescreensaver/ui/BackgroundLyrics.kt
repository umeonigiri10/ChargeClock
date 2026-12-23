package com.umeonigiri.chargescreensaver.ui

import androidx.compose.ui.graphics.Color
import com.umeonigiri.chargescreensaver.lyrics.BackgroundVocals
import com.umeonigiri.chargescreensaver.lyrics.LyricLine
import com.umeonigiri.chargescreensaver.lyrics.LyricRole

/**
 * 背景ボーカル（コーラス）の行を、メインの歌詞の下に小さく出すための決まりごと（v1.9.12）。
 *
 * 依頼：「メイン歌詞の下に、背景ボーカルの歌詞を小さめの文字で表示したい。
 * 単に全歌詞を小さくするのではなく、メイン歌詞と背景ボーカルを識別し、それぞれの
 * タイミングで同期させてください」。
 *
 * 背景ボーカルかどうかは TTML の `ttm:role="x-bg"` だけで決める（推測しない）。
 * ここには見た目（文字の大きさ・色）と、行に付いている区間の一覧だけを置く。
 *
 * v1.9.14: 「いつ出すか・いつ消すか」は [BackgroundVocals] に移した。通常画面・
 * プレーヤーの歌詞タブ・1行プレビューが同じ判定を見るようにするため。
 */
internal object BackgroundLyrics {

    /**
     * メインの現在行に対する、背景ボーカルの文字の大きさの比。
     *
     * 通常画面の現在行は 15sp、その前後の行は 11sp。背景ボーカルは前後の行と同じ
     * 11sp のまま少しだけ小さくして、メインの歌詞より「下の、小さい文字」に見せる。
     */
    const val FONT_SCALE = 0.94f

    /** 同時に下へ出す区間の最大数（1行にたくさん入っていても、下を埋め尽くさない）。 */
    const val MAX_ROWS = BackgroundVocals.MAX_ROWS

    /** 背景ボーカルの色の濃さ（メインの前後の行に対する比）。 */
    const val ALPHA_SCALE = 0.88f

    /**
     * 背景ボーカルが出るとき（フェード＋下からの移動＋高さの展開）の基準時間（v1.9.15）。
     * 0.75倍速は [appearMillis] が適用する。
     */
    const val APPEAR_BASE_MS = 300

    /** 背景ボーカルが消えるとき（フェードアウト＋戻りの移動＋高さの収納）の基準時間。 */
    const val DISAPPEAR_BASE_MS = 240

    /** 下から現れる／下へ抜ける移動幅（dp。v1.9.15）。 */
    const val RISE_DP = 8f

    /** 現れるときの時間（アプリ共通の0.75倍速）。 */
    fun appearMillis(): Int = APPEAR_BASE_MS.motionMillis()

    /** 消えるときの時間（アプリ共通の0.75倍速）。 */
    fun disappearMillis(): Int = DISAPPEAR_BASE_MS.motionMillis()

    /**
     * その行の下に出す背景ボーカルの区間（空文字を除き、[MAX_ROWS] 件まで）。
     * メインの歌詞の行でなければ（背景ボーカルの行自身なら）空。
     *
     * これは「その行に付いている区間」で、行の高さを測るために使う。実際に画面へ
     * 出すかどうかは時刻で決める（[BackgroundVocals.isDisplayedAt] / [activeSegments]）。
     */
    fun segments(line: LyricLine?): List<LyricLine> {
        if (line == null || line.role != LyricRole.MAIN) return emptyList()
        return line.background
            .filter { it.role == LyricRole.BACKGROUND && it.text.isNotBlank() }
            .take(MAX_ROWS)
    }

    /** 下に出す背景ボーカルがある行か。 */
    fun hasSegments(line: LyricLine?): Boolean = segments(line).isNotEmpty()

    /**
     * その区間を、いま [positionMs] で出しているか（v1.9.14）。
     *
     * 出し始めは区間自身の歌い始め（単語があれば最初の単語）と親のメイン歌詞の遅いほう。
     * 出し終わり [displayEndMs] は区間の `endMs` ではなく**次のメイン歌詞に切り替わる時刻**
     * （[displayEndOf]）。これでメインの歌唱が終わっても、次の歌詞に移るまで消えない。
     */
    fun isDisplayedAt(
        line: LyricLine,
        segment: LyricLine,
        displayEndMs: Long,
        positionMs: Long
    ): Boolean = BackgroundVocals.isDisplayedAt(line, segment, displayEndMs, positionMs)

    /** 区間の歌い始め（ミリ秒）。単語のタイミングがあれば最初の単語の時刻。 */
    fun startMsOf(segment: LyricLine): Long = BackgroundVocals.startMsOf(segment)

    /**
     * 区間の塗りの終わり（ミリ秒）。単語のタイミングがあれば最後の単語の終わり。
     *
     * v1.9.14: これは**カラオケの塗り**の終わりで、表示を消す時刻ではない
     * （表示は [BackgroundVocals.displayEndOf] まで続く）。
     */
    fun endMsOf(segment: LyricLine): Long = BackgroundVocals.endMsOf(segment)

    /**
     * 歌詞全体 [lines] から、いま出している背景ボーカルの区間（v1.9.13）。
     *
     * 区間は行をまたいで続くこともあるので、現在行ではなく**時刻**で拾う。
     * 同時に鳴っていれば、早く始まった順に [MAX_ROWS] 件。
     */
    fun activeSegments(
        lines: List<LyricLine>,
        positionMs: Long,
        durationMs: Long = 0L
    ): List<LyricLine> = BackgroundVocals.activeSegments(lines, positionMs, durationMs)

    /**
     * その行に付いた背景ボーカルを出し終える時刻（v1.9.14）。
     * ＝ 次のメイン歌詞に切り替わる時刻（最後の行なら曲の終わり）。
     */
    fun displayEndOf(lines: List<LyricLine>, index: Int, durationMs: Long = 0L): Long =
        BackgroundVocals.displayEndOf(lines, index, durationMs)

    /** 背景ボーカルの文字の大きさ（sp）。[baseSp] はメインの前後の行の大きさ。 */
    fun fontSizeSp(baseSp: Float): Float =
        if (baseSp.isFinite() && baseSp > 0f) baseSp * FONT_SCALE else baseSp

    /** 背景ボーカルの行の高さ（dp）。[baseRowHeightDp] はメインの前後の行の高さ。 */
    fun rowHeightDp(baseRowHeightDp: Float): Float =
        if (baseRowHeightDp.isFinite() && baseRowHeightDp > 0f) {
            baseRowHeightDp * FONT_SCALE
        } else {
            baseRowHeightDp
        }

    /** 背景ボーカルの色。前後の行の色を、少しだけ薄くする。 */
    fun colorOf(dimColor: Color): Color =
        dimColor.copy(alpha = (dimColor.alpha * ALPHA_SCALE).coerceIn(0f, 1f))
}
