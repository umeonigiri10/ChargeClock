package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.lyrics.LyricLine
import com.umeonigiri.chargescreensaver.lyrics.LyricsUiState

/**
 * 歌詞パネルに描く中身（v1.6.8）。
 *
 * 「歌詞の行」「歌詞取得中…」「何も描かない」の3つだけ。パネルを閉じるかどうかは
 * 状態から決め、閉じるアニメーションのあいだ何を描くかは [LyricsReveal.closingContent] が決める。
 */
sealed interface LyricsPanelContent {

    /** 何も描かない（パネルを出さない）。 */
    data object None : LyricsPanelContent

    /** 「歌詞取得中…」を出す（[LyricsLoading]）。 */
    data object Loading : LyricsPanelContent

    /** 歌詞の行を出す。 */
    data class Lines(val lines: List<LyricLine>) : LyricsPanelContent
}

/**
 * 歌詞パネルの出入りの見せ方（v1.4.4 / v1.6.8）。
 *
 * 歌詞がない曲 ⇔ ある曲へ切り替わる瞬間、これまではフェードだけだったため
 * パネルの高さが 0dp ↔ パネル高さ へ一気に跳び、下の通知カードがガクッと動いていた。
 * 高さ（expandVertically / shrinkVertically）と透明度（fadeIn / fadeOut）を同時に動かし、
 * 下の要素が滑らかに押し下げ／押し上げされるようにする。
 *
 * 高さのアニメーションはフェードより長めにして、透明になってから高さが残る（＝
 * 見えないのに下の要素がまだ動いている）時間を作らない。
 * 所要時間はアプリ共通の 0.75 倍仕様（[motionMillis]）を通す。
 *
 * v1.6.8: 前の曲の歌詞が一瞬ちらつく問題。
 * 歌詞を取ってきた結果「歌詞なし」だったとき、閉じるアニメーションのあいだに描く中身を
 * 「一つ前の曲の歌詞」に戻していたため、取得中の行が消えた瞬間に前の曲の歌詞が
 * 一瞬（フェードアウトの最初のフレームで不透明のまま）表示されていた。
 * いまは「直前まで表示していた中身」をそのまま閉じるアニメーションに使う
 * （[closingContent]）。取得中だったなら取得中の行のまま、歌詞が出ていたならその歌詞のまま
 * 縮んで消えるので、別の曲の歌詞が現れることはない。
 */
object LyricsReveal {

    /** 出るとき（expandVertically）の基準時間。 */
    const val EXPAND_DURATION_BASE_MS = 420

    /** 出るとき（fadeIn）の基準時間。 */
    const val FADE_IN_DURATION_BASE_MS = 320

    /** 消えるとき（shrinkVertically）の基準時間。 */
    const val SHRINK_DURATION_BASE_MS = 360

    /** 消えるとき（fadeOut）の基準時間。 */
    const val FADE_OUT_DURATION_BASE_MS = 260

    fun expandMillis(): Int = EXPAND_DURATION_BASE_MS.motionMillis()

    fun fadeInMillis(): Int = FADE_IN_DURATION_BASE_MS.motionMillis()

    fun shrinkMillis(): Int = SHRINK_DURATION_BASE_MS.motionMillis()

    fun fadeOutMillis(): Int = FADE_OUT_DURATION_BASE_MS.motionMillis()

    /**
     * いま表示すべき中身を、歌詞の状態から決める。
     *
     *  - 歌詞の表示がOFF → 何も出さない
     *  - 取りに行っている最中 → [LyricsPanelContent.Loading]（「歌詞取得中…」）
     *  - 同期歌詞がある → [LyricsPanelContent.Lines]
     *  - 歌詞なし・インスト曲・見つからない・通信失敗 → 何も出さない
     *
     * ここで「前の曲の歌詞」を混ぜないのが v1.6.8 の要点。前の曲の行は
     * [closingContent] のための「直前まで表示していた中身」としてだけ使う。
     */
    fun contentFor(showLyrics: Boolean, state: LyricsUiState): LyricsPanelContent {
        if (!showLyrics) return LyricsPanelContent.None
        return when (state) {
            LyricsUiState.Loading -> LyricsPanelContent.Loading
            is LyricsUiState.Ready -> {
                val synced = state.song.synced
                if (synced.isNullOrEmpty()) {
                    LyricsPanelContent.None
                } else {
                    LyricsPanelContent.Lines(synced)
                }
            }
            LyricsUiState.Hidden -> LyricsPanelContent.None
        }
    }

    /**
     * 閉じるアニメーションのあいだに描く中身。
     *
     * パネルを閉じるとき（[live] が [LyricsPanelContent.None]）、中身が空だと
     * 高さが一瞬で 0dp になり、縮むアニメーションの対象が消えて下の通知カードが飛ぶ。
     * そこで「直前まで表示していた中身」[held] をそのまま描いて縮める。
     *
     * [held] は「実際に画面に出ていたもの」なので、歌詞取得中だったなら取得中の行、
     * 歌詞が出ていたならその歌詞になる。別の曲の歌詞に差し替わることはない。
     */
    fun closingContent(
        live: LyricsPanelContent,
        held: LyricsPanelContent
    ): LyricsPanelContent = if (live == LyricsPanelContent.None) held else live

    /** パネルを出すかどうか。歌詞が来ていて、設定がONで、描く行があるときだけ。 */
    fun isVisible(
        showLyrics: Boolean,
        hasReadyLyrics: Boolean,
        lines: List<LyricLine>
    ): Boolean = showLyrics && hasReadyLyrics && lines.isNotEmpty()
}
