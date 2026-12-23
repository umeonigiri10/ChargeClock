package com.umeonigiri.chargescreensaver.ui

/**
 * 音楽プレーヤーモード「曲」タブ（ジャケット拡大画面）の1行歌詞プレビュー枠が、
 * 歌詞のある曲 ⇄ ない曲で現れたり消えたりするときの見せ方（v1.8.5）。
 *
 * 依頼：「歌詞がある曲とない曲で移り変わる時、空いたスペースを埋める動きがガクガクだから
 * そこにアニメーション追加して」。
 *
 * v1.8.4 までは `when { 歌詞 -> 枠 / 取得中 -> 枠 / else -> Unit }` だったため、枠（と上の
 * [PlayerModeStyle.INFO_TO_PREVIEW_GAP_DP] の余白）が 1 フレームで現れたり消えたりし、
 * ジャケット・曲名・ビジュアライザー・シークバー・再生ボタンがガクッと上下に飛んでいた。
 * 通常画面の歌詞パネル（[LyricsReveal]）と同じく、高さ（expand / shrink）と
 * 濃さ（fadeIn / fadeOut）を同時に動かして、空いたスペースを滑らかに埋める／開く。
 *
 * 所要時間はアプリ共通の 0.75 倍速（[motionMillis]）を通す。
 * 42dp の帯なので、通常画面の歌詞パネルより少し短めにしてある（高さ > 濃さ）。
 */
internal object PlayerPreviewReveal {

    /** 枠が現れるとき（expandVertically）の基準時間。 */
    const val EXPAND_DURATION_BASE_MS = 300

    /** 枠が現れるとき（fadeIn）の基準時間。 */
    const val FADE_IN_DURATION_BASE_MS = 240

    /** 枠が消えるとき（shrinkVertically）の基準時間。 */
    const val SHRINK_DURATION_BASE_MS = 260

    /** 枠が消えるとき（fadeOut）の基準時間。 */
    const val FADE_OUT_DURATION_BASE_MS = 200

    /** 「歌詞取得中…」⇄ 歌詞／「・・・」の入れ替えの基準時間。 */
    const val KIND_FADE_BASE_MS = 220

    fun expandMillis(): Int = EXPAND_DURATION_BASE_MS.motionMillis()

    fun fadeInMillis(): Int = FADE_IN_DURATION_BASE_MS.motionMillis()

    fun shrinkMillis(): Int = SHRINK_DURATION_BASE_MS.motionMillis()

    fun fadeOutMillis(): Int = FADE_OUT_DURATION_BASE_MS.motionMillis()

    fun kindFadeMillis(): Int = KIND_FADE_BASE_MS.motionMillis()

    /**
     * プレビュー枠（上の余白も含む）を出すかどうか。
     *
     * 歌詞の行・間奏の「・・・」・「歌詞取得中…」のどれかを出すときだけ。
     * 歌詞のない曲（インスト曲・見つからない・通信失敗）では出さない。
     */
    fun isVisible(previewDots: Boolean, previewText: Boolean, loading: Boolean): Boolean =
        previewDots || previewText || loading

    /**
     * いま枠の中に描く中身。出さないとき（null）は、閉じるアニメーションのあいだ
     * [closingKind] が「直前まで出ていた中身」をそのまま使う。
     */
    fun liveKind(previewDots: Boolean, previewText: Boolean, loading: Boolean): PlayerPreviewKind? =
        when {
            // 行や「・・・」があるなら、取得中でもそちらを出す（v1.7.4 までの when と同じ順）。
            previewDots || previewText -> PlayerPreviewKind.LYRICS
            loading -> PlayerPreviewKind.LOADING
            else -> null
        }

    /**
     * 閉じるアニメーションのあいだに描く中身。
     *
     * 枠を閉じるとき中身が空だと、「歌詞取得中…」が縮み始めの 1 フレームで消えて
     * 空の帯が縮んでいくように見える。通常画面の歌詞パネル（[LyricsReveal.closingContent]）と
     * 同じく、直前まで出ていた中身のまま縮める。
     */
    fun closingKind(live: PlayerPreviewKind?, held: PlayerPreviewKind): PlayerPreviewKind =
        live ?: held

    /** 枠（上の余白＋1行分の高さ）の合計（dp）。伸縮アニメーションの対象になる高さ。 */
    fun panelHeightDp(): Float =
        PlayerModeStyle.INFO_TO_PREVIEW_GAP_DP + PlayerModeStyle.PREVIEW_HEIGHT_DP
}

/**
 * 「曲」タブの1行歌詞プレビュー枠の中身（v1.8.5）。
 *
 * 「歌詞取得中…」から歌詞（または「・・・」）に変わるときに文字がパッと入れ替わらないよう、
 * この2つを [androidx.compose.animation.AnimatedContent] でクロスフェードさせる。
 */
internal enum class PlayerPreviewKind {

    /** 「歌詞取得中…」。 */
    LOADING,

    /** 歌詞の行、または間奏の「・・・」。 */
    LYRICS
}
