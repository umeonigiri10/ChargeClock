package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.data.LyricsDisplayMode

/**
 * 歌詞パネルに「前の行」「次の行」を出すかどうかと、その高さ（v1.3.7）。
 *
 * v1.3.6 までは展開時に前後の行を必ず描いていた。前の行が無い前奏（イントロ）でも
 * 空文字の行が [LyricsMetrics.NEIGHBOR_ROW_HEIGHT] ぶん上に確保され、
 * 「・・・」が非展開時より1行ぶん下へズレていた（実機スクリーンショットで確認）。
 *
 * そこで「その行があるときだけ描く」ようにする。歌詞パネルは上寄せで、
 * 高さは中身に合わせて伸びるので、いちばん上の行の上端は変わらない。
 * = 前奏の「・・・」も、曲の終わりで次の行が無いときの現在行も、
 * 展開・非展開で同じ高さに留まる。
 *
 * Android の型を持たないので、そのままユニットテストできる。
 */
internal object LyricsSlots {

    // ---- 表示モード（v1.4.6） ----------------------------------------------

    /**
     * 実際に前後の行を出すか（＝レイアウト上「展開」しているか）。
     *
     *  - [LyricsDisplayMode.SINGLE_LINE]: タップしても現在行だけ
     *  - [LyricsDisplayMode.EXPAND_ON_TAP]: 従来どおり [userExpanded] に従う
     *  - [LyricsDisplayMode.ALWAYS_MULTI]: 常に前後行を出す
     */
    fun layoutExpanded(
        mode: LyricsDisplayMode,
        userExpanded: Boolean
    ): Boolean = when (mode) {
        LyricsDisplayMode.SINGLE_LINE -> false
        LyricsDisplayMode.EXPAND_ON_TAP -> userExpanded
        LyricsDisplayMode.ALWAYS_MULTI -> true
    }

    /** タップで展開／折りたたみが切り替わるモードか（1行固定・常時3行では何もしない）。 */
    fun tapTogglesExpansion(mode: LyricsDisplayMode): Boolean =
        mode == LyricsDisplayMode.EXPAND_ON_TAP

    /** モードとタップ状態から、上の行を描くか。 */
    fun showPreviousRow(
        mode: LyricsDisplayMode,
        userExpanded: Boolean,
        hasPrevious: Boolean
    ): Boolean = layoutExpanded(mode, userExpanded) && hasPrevious

    /** モードとタップ状態から、下の行を描くか。 */
    fun showNextRow(
        mode: LyricsDisplayMode,
        userExpanded: Boolean,
        hasNext: Boolean
    ): Boolean = layoutExpanded(mode, userExpanded) && hasNext

    /** モード版の上の行の高さ（dp）。 */
    fun previousRowHeightDp(
        mode: LyricsDisplayMode,
        userExpanded: Boolean,
        hasPrevious: Boolean,
        rowHeightDp: Float = LyricsMetrics.NEIGHBOR_ROW_HEIGHT.value
    ): Float = if (showPreviousRow(mode, userExpanded, hasPrevious)) rowHeightDp else 0f

    /** モード版の下の行の高さ（dp）。 */
    fun nextRowHeightDp(
        mode: LyricsDisplayMode,
        userExpanded: Boolean,
        hasNext: Boolean,
        rowHeightDp: Float = LyricsMetrics.NEIGHBOR_ROW_HEIGHT.value
    ): Float = if (showNextRow(mode, userExpanded, hasNext)) rowHeightDp else 0f

    /** モード版のパネル全体の高さ（dp）。 */
    fun panelHeightDp(
        mode: LyricsDisplayMode,
        userExpanded: Boolean,
        hasPrevious: Boolean,
        hasNext: Boolean,
        mainHeightDp: Float,
        rowHeightDp: Float = LyricsMetrics.NEIGHBOR_ROW_HEIGHT.value
    ): Float = mainHeightDp.coerceAtLeast(0f) +
        previousRowHeightDp(mode, userExpanded, hasPrevious, rowHeightDp) +
        nextRowHeightDp(mode, userExpanded, hasNext, rowHeightDp)

    /** 上の行（前の歌詞）を描くか。前の歌詞が無い前奏では描かない。 */
    fun showPreviousRow(expanded: Boolean, hasPrevious: Boolean): Boolean =
        expanded && hasPrevious

    /** 下の行（次の歌詞）を描くか。次の歌詞が無い曲の終わりでは描かない。 */
    fun showNextRow(expanded: Boolean, hasNext: Boolean): Boolean =
        expanded && hasNext

    /** 上の行が占める高さ（dp）。描かないときは 0。 */
    fun previousRowHeightDp(
        expanded: Boolean,
        hasPrevious: Boolean,
        rowHeightDp: Float = LyricsMetrics.NEIGHBOR_ROW_HEIGHT.value
    ): Float = if (showPreviousRow(expanded, hasPrevious)) rowHeightDp else 0f

    /** 下の行が占める高さ（dp）。描かないときは 0。 */
    fun nextRowHeightDp(
        expanded: Boolean,
        hasNext: Boolean,
        rowHeightDp: Float = LyricsMetrics.NEIGHBOR_ROW_HEIGHT.value
    ): Float = if (showNextRow(expanded, hasNext)) rowHeightDp else 0f

    /**
     * パネルの上端から、メインの行（現在の歌詞、または間奏の「・・・」）の上端までの距離（dp）。
     *
     * ここが展開・非展開で変わらなければ、行の位置はズレない。
     * 前奏（[hasPrevious] = false）では常に 0 になる。
     */
    fun mainRowTopOffsetDp(
        expanded: Boolean,
        hasPrevious: Boolean,
        rowHeightDp: Float = LyricsMetrics.NEIGHBOR_ROW_HEIGHT.value
    ): Float = previousRowHeightDp(expanded, hasPrevious, rowHeightDp)

    /** パネル全体の高さ（dp）。[mainHeightDp] は現在行・「・・・」の行の高さ。 */
    fun panelHeightDp(
        expanded: Boolean,
        hasPrevious: Boolean,
        hasNext: Boolean,
        mainHeightDp: Float,
        rowHeightDp: Float = LyricsMetrics.NEIGHBOR_ROW_HEIGHT.value
    ): Float {
        val main = mainHeightDp.coerceAtLeast(0f)
        return main +
            previousRowHeightDp(expanded, hasPrevious, rowHeightDp) +
            nextRowHeightDp(expanded, hasNext, rowHeightDp)
    }
}
