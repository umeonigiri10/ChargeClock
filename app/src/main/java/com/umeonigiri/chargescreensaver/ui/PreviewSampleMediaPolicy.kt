package com.umeonigiri.chargescreensaver.ui

/**
 * v2.4.7: 仮の音楽カード・仮の歌詞（[PreviewDummyMedia] / [PreviewDummyLyrics]）を表示してよい
 * 画面の種類。
 *
 * 依頼（2026-12-28 17:30）:
 * 「疑似スクリーンセーバーを起動した場合、仮想の歌カードは表示しないようにして
 *  あくまで編集中のプレビューとかだけ」
 *
 * [LayoutEditEntryPolicy] の編集許可（ドラッグ配置編集に入れるか）とは別の概念として持つ。
 * 編集許可は「ドラッグ配置編集」の入口だけ true だが、サンプル表示は編集画面の
 * インライン・全画面・一覧のプレビューでも true になる。
 */
internal enum class PreviewSurface {
    /** 本番スクリーンセーバー（DreamService）。 */
    REAL_SCREENSAVER,

    /**
     * 設定トップの「疑似スクリーンセーバーを起動」や、通知の見た目確認など、
     * 疑似スクリーンセーバーをそのまま起動した画面。
     */
    PSEUDO_LAUNCH,

    /** レイアウト編集画面のインラインプレビュー、全画面プレビュー、レイアウト一覧の「プレビュー」。 */
    EDITOR_PREVIEW,

    /** レイアウト一覧の「ドラッグ配置編集」から開いた編集モード。 */
    DRAG_EDIT
}

internal object PreviewSampleMediaPolicy {

    /**
     * 仮の音楽カード・仮の歌詞を表示するか。
     *
     * 編集中のプレビュー（[PreviewSurface.EDITOR_PREVIEW]・[PreviewSurface.DRAG_EDIT]）だけ true。
     * 疑似スクリーンセーバーを起動した画面（[PreviewSurface.PSEUDO_LAUNCH]）と本番
     * （[PreviewSurface.REAL_SCREENSAVER]）は false。false のとき、実際にメディアが再生中なら
     * 本物の曲情報・歌詞を表示し、再生していなければ音楽カード・歌詞は非表示になる。
     */
    fun showsSampleMedia(surface: PreviewSurface): Boolean = when (surface) {
        PreviewSurface.EDITOR_PREVIEW,
        PreviewSurface.DRAG_EDIT -> true

        PreviewSurface.PSEUDO_LAUNCH,
        PreviewSurface.REAL_SCREENSAVER -> false
    }

    /**
     * [ScreensaverScreen] へ渡す `showSampleMedia` を、既存の入口フラグの組み合わせから決める。
     *
     * @param isPreview 本番 Dream ではなくアプリ内のプレビュー画面か。
     * @param editorPreview レイアウト編集画面・一覧からのプレビュー（インライン／全画面）か。
     * @param dragEditEntry レイアウト一覧の「ドラッグ配置編集」など、編集専用の入口から開いたか。
     */
    fun showsSampleMedia(
        isPreview: Boolean,
        editorPreview: Boolean,
        dragEditEntry: Boolean
    ): Boolean {
        val surface = when {
            !isPreview -> PreviewSurface.REAL_SCREENSAVER
            dragEditEntry -> PreviewSurface.DRAG_EDIT
            editorPreview -> PreviewSurface.EDITOR_PREVIEW
            else -> PreviewSurface.PSEUDO_LAUNCH
        }
        return showsSampleMedia(surface)
    }
}
