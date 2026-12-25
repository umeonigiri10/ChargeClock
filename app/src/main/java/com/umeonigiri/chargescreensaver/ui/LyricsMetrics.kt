package com.umeonigiri.chargescreensaver.ui

import androidx.compose.ui.unit.dp
import com.umeonigiri.chargescreensaver.data.LyricsFontSize
import com.umeonigiri.chargescreensaver.data.LyricsSizeScale
import kotlin.math.max

/**
 * 歌詞パネルの文字と行の寸法（v1.3.1）。
 *
 * 実機（AQUOS R10 / 360dp幅）で現在行が「…」で切れていたため、
 *  - 現在行 18sp → 15sp、前後行 12sp → 11sp
 *  - 現在行は `maxLines = 3` で折り返し（省略記号で切らない）
 *  - 左右の余白を 10dp ずつ詰めて1行の文字数を増やす
 * に変えた。行の高さは最小値だけ決め、行数が増えるときだけ伸びる（v2.3.7）。
 *
 * v2.3.7: 依頼「あと2行で収まってない歌詞があるからその場合は3行でも表示していいよ」。
 * 2行に収まらない歌詞を切らずに3行まで見せるため、現在行の最大行数を 2 → 3 にした。
 * 1〜2行で収まる行の高さは実測のままなので、普通の歌詞の間隔はこれまでと変わらない。
 */
internal object LyricsMetrics {

    /** 現在行の文字サイズ（v1.3.0 は 18sp）。 */
    const val CURRENT_FONT_SIZE_SP = 15f

    /** 現在行の行間。2行になっても詰まって見えない幅。 */
    const val CURRENT_LINE_HEIGHT_SP = 19f

    /**
     * 現在行の最大行数（省略せず折り返す）。
     * v2.3.7: 2 → 3。2行に収まらない歌詞は3行まで表示する。
     */
    const val CURRENT_MAX_LINES = 3

    /** 前後行の文字サイズ（v1.3.0 は 12sp）。 */
    const val NEIGHBOR_FONT_SIZE_SP = 11f

    const val NEIGHBOR_LINE_HEIGHT_SP = 14f

    const val NEIGHBOR_MAX_LINES = 1

    /** 現在行の最小の高さ。1行のときは今までどおりの高さに保つ。 */
    val CURRENT_MIN_ROW_HEIGHT = 24.dp

    /** 前後行の高さ。 */
    val NEIGHBOR_ROW_HEIGHT = 18.dp

    /**
     * 左右へ広げる量（v1.3.1 は 20dp）。
     *
     * v1.6.11: 実機では、広げたぶんが画面に出きらず、長い行の端の文字が切れていた
     * （長い1行の両端の文字が欠けた件）。広げるのをやめ、文字の左右には
     * [LyricRowFit.SIDE_GUTTER_DP] の余白を残す（切れないことを優先する）。
     */
    const val SIDE_EXTRA_WIDTH_DP = 0f

    // ---- 文字サイズ設定（v1.4.6） ------------------------------------------

    /**
     * 文字サイズ設定ごとの寸法。
     * [LyricsFontSize.MEDIUM] は v1.4.5 までの値（現在行 15/19、前後行 11/14）と同じ。
     */
    data class LyricsSizeSpec(
        val currentFontSizeSp: Float,
        val currentLineHeightSp: Float,
        val neighborFontSizeSp: Float,
        val neighborLineHeightSp: Float
    )

    /** 現在行の行の高さにするための、行間への余白。19sp + 5dp = 24dp（従来の最小高さ）。 */
    const val CURRENT_ROW_PADDING_DP = 5f

    /** 前後行の行の高さにするための余白。14sp + 4dp = 18dp（従来の高さ）。 */
    const val NEIGHBOR_ROW_PADDING_DP = 4f

    /** 文字サイズ設定に対応する寸法。[scalePercent]（v1.9.2）は歌詞の大きさの倍率（%）。 */
    fun sizeSpec(
        size: LyricsFontSize,
        scalePercent: Int = LyricsSizeScale.DEFAULT_PERCENT
    ): LyricsSizeSpec {
        val base = when (size) {
            LyricsFontSize.SMALL -> LyricsSizeSpec(
                currentFontSizeSp = 13f,
                currentLineHeightSp = 17f,
                neighborFontSizeSp = 10f,
                neighborLineHeightSp = 13f
            )
            LyricsFontSize.MEDIUM -> LyricsSizeSpec(
                currentFontSizeSp = CURRENT_FONT_SIZE_SP,
                currentLineHeightSp = CURRENT_LINE_HEIGHT_SP,
                neighborFontSizeSp = NEIGHBOR_FONT_SIZE_SP,
                neighborLineHeightSp = NEIGHBOR_LINE_HEIGHT_SP
            )
            LyricsFontSize.LARGE -> LyricsSizeSpec(
                currentFontSizeSp = 18f,
                currentLineHeightSp = 23f,
                neighborFontSizeSp = 13f,
                neighborLineHeightSp = 17f
            )
        }
        // v1.9.2: 歌詞の大きさの設定（80〜140%）。100% はこれまでの見た目と同じ。
        val factor = LyricsSizeScale.factor(scalePercent)
        return base.copy(
            currentFontSizeSp = base.currentFontSizeSp * factor,
            currentLineHeightSp = base.currentLineHeightSp * factor,
            neighborFontSizeSp = base.neighborFontSizeSp * factor,
            neighborLineHeightSp = base.neighborLineHeightSp * factor
        )
    }

    /** 現在行の文字サイズ（設定に応じて 13 / 15 / 18sp。倍率も掛ける）。 */
    fun currentFontSizeSp(
        size: LyricsFontSize = LyricsFontSize.MEDIUM,
        scalePercent: Int = LyricsSizeScale.DEFAULT_PERCENT
    ): Float = sizeSpec(size, scalePercent).currentFontSizeSp

    /** 現在行の行間。 */
    fun currentLineHeightSp(
        size: LyricsFontSize = LyricsFontSize.MEDIUM,
        scalePercent: Int = LyricsSizeScale.DEFAULT_PERCENT
    ): Float = sizeSpec(size, scalePercent).currentLineHeightSp

    /** 前後行の文字サイズ（10 / 11 / 13sp）。 */
    fun neighborFontSizeSp(
        size: LyricsFontSize = LyricsFontSize.MEDIUM,
        scalePercent: Int = LyricsSizeScale.DEFAULT_PERCENT
    ): Float = sizeSpec(size, scalePercent).neighborFontSizeSp

    /** 前後行の行間。 */
    fun neighborLineHeightSp(
        size: LyricsFontSize = LyricsFontSize.MEDIUM,
        scalePercent: Int = LyricsSizeScale.DEFAULT_PERCENT
    ): Float = sizeSpec(size, scalePercent).neighborLineHeightSp

    /** 現在行の最小の高さ（dp）。文字サイズと倍率が大きいほど高くなる。 */
    fun currentRowMinHeight(
        size: LyricsFontSize = LyricsFontSize.MEDIUM,
        scalePercent: Int = LyricsSizeScale.DEFAULT_PERCENT
    ) = (currentLineHeightSp(size, scalePercent) + CURRENT_ROW_PADDING_DP).dp

    /** 前後行の高さ（dp）。 */
    fun neighborRowHeight(
        size: LyricsFontSize = LyricsFontSize.MEDIUM,
        scalePercent: Int = LyricsSizeScale.DEFAULT_PERCENT
    ) = (neighborLineHeightSp(size, scalePercent) + NEIGHBOR_ROW_PADDING_DP).dp

    // ---- 間奏・イントロの「・・・」（v1.3.2 / v1.3.3） -----------------------

    /** ドット1つの半径。控えめに見える大きさ。 */
    const val INTERLUDE_DOT_RADIUS_DP = 2.6f

    /** ドットどうしの間隔。 */
    const val INTERLUDE_DOT_GAP_DP = 6f

    const val INTERLUDE_DOT_COUNT = 3

    /**
     * まだ順番の来ていないドットの不透明度（v1.3.3、v1.3.2 は 0.32）。
     * 左から順に濃くなっていくので、右側はこの薄さで待っている。
     */
    const val INTERLUDE_DOT_MIN_ALPHA = 0.22f

    /** 順番が来て濃くなりきったときの不透明度。 */
    const val INTERLUDE_DOT_MAX_ALPHA = 1f

    /** 3つのドットを収める領域と高さ。 */
    val INTERLUDE_DOTS_WIDTH = 28.dp
    val INTERLUDE_DOTS_HEIGHT = 16.dp

    /**
     * 間奏の区間（開始〜終了）が分からないときの、控えめな明滅の不透明度。
     * 曲の長さが不明なときだけ使うフォールバック。
     */
    const val INTERLUDE_FALLBACK_MIN_ALPHA = 0.22f
    const val INTERLUDE_FALLBACK_MAX_ALPHA = 0.5f

    /**
     * 1行に入る全角文字数の目安。
     * 日本語の全角1文字はフォントサイズとほぼ同じ幅なので、幅 ÷ 文字サイズで見積もる。
     */
    fun charsPerLine(widthDp: Float, fontSizeSp: Float = CURRENT_FONT_SIZE_SP): Int {
        if (widthDp <= 0f || fontSizeSp <= 0f) return 0
        return (widthDp / fontSizeSp).toInt()
    }

    /** 1行の表示で読める全角文字数の目安（現在行は `CURRENT_MAX_LINES` 行まで折り返す）。 */
    fun visibleChars(widthDp: Float, size: LyricsFontSize = LyricsFontSize.MEDIUM): Int {
        val perLine = charsPerLine(widthDp, currentFontSizeSp(size))
        return if (perLine == 0) 0 else perLine * CURRENT_MAX_LINES
    }

    /** 現在行の高さ（dp）。1行なら最小値、2行・3行なら行間×行数。 */
    fun currentRowHeightDp(
        maxLines: Int = CURRENT_MAX_LINES,
        size: LyricsFontSize = LyricsFontSize.MEDIUM
    ): Float = max(currentRowMinHeight(size).value, currentLineHeightSp(size) * maxLines)
}
