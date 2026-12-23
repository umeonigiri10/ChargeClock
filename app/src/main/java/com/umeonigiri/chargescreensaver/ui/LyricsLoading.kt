package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.data.LyricsFontSize
import com.umeonigiri.chargescreensaver.data.LyricsSizeScale
import com.umeonigiri.chargescreensaver.lyrics.LyricsUiState

/**
 * 歌詞を取りに行っているあいだ、歌詞の位置に出す「歌詞取得中…」（v1.6.7）。
 *
 * 依頼：「歌詞取得中は歌詞取得中と歌詞を表示する部分に表示し、歌詞がない場合は
 * Lyrics by 〜の部分は表示しないようにして」。
 *
 *  - 文言・出す条件をここにまとめ、画面とテストで同じ判定を使う。
 *  - 文字は前後行（まだ歌っていない行）と同じ 10/11/13sp にして、歌詞が来たときの
 *    大きさの変化を小さくする。色は画面側で前後行と同じ薄い色を渡す。
 *  - 高さは現在行と同じ最小高さを確保し、歌詞が届いた瞬間にパネルの上端が動かないようにする。
 */
object LyricsLoading {

    /** 歌詞の位置に出す文言。 */
    const val LABEL = "歌詞取得中…"

    /** 「歌詞取得中…」を出すか。歌詞の表示がONで、いま取りに行っているときだけ。 */
    fun isVisible(showLyrics: Boolean, state: LyricsUiState): Boolean =
        showLyrics && state is LyricsUiState.Loading

    /** 文言の文字サイズ（前後行＝まだ歌っていない行と同じ）。 */
    fun fontSizeSp(
        size: LyricsFontSize = LyricsFontSize.MEDIUM,
        scalePercent: Int = LyricsSizeScale.DEFAULT_PERCENT
    ): Float = LyricsMetrics.neighborFontSizeSp(size, scalePercent)

    /** 文言の行間（前後行と同じ）。 */
    fun lineHeightSp(
        size: LyricsFontSize = LyricsFontSize.MEDIUM,
        scalePercent: Int = LyricsSizeScale.DEFAULT_PERCENT
    ): Float = LyricsMetrics.neighborLineHeightSp(size, scalePercent)

    /** 文言の行の最小の高さ。歌詞が届いたときに上端が動かないよう現在行と同じにする。 */
    fun rowMinHeight(
        size: LyricsFontSize = LyricsFontSize.MEDIUM,
        scalePercent: Int = LyricsSizeScale.DEFAULT_PERCENT
    ) = LyricsMetrics.currentRowMinHeight(size, scalePercent)
}
