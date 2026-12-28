package com.umeonigiri.chargescreensaver.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.4.7 の回帰テスト。
 *
 * 依頼（2026-12-28 17:30）「疑似スクリーンセーバーを起動した場合、仮想の歌カードは表示しないようにして
 * あくまで編集中のプレビューとかだけ」。
 *
 * 仮の音楽カード・仮の歌詞（[PreviewDummyMedia] / [PreviewDummyLyrics]）は、
 * 編集画面のプレビュー（インライン・全画面・一覧）とドラッグ配置編集だけで表示し、
 * 設定トップの「疑似スクリーンセーバーを起動」・通知の見た目確認・本番では表示しない。
 * また、編集許可（[LayoutEditEntryPolicy.allowsDragEditing]）とは別の概念であることを確かめる。
 */
class PreviewSampleMediaPolicyTest {

    @Test
    fun `疑似スクリーンセーバーを起動した画面ではサンプルの音楽カードと歌詞を出さない`() {
        // 設定トップ「疑似スクリーンセーバーを起動」・通知の見た目確認・Studyplus の見た目確認。
        assertFalse(
            PreviewSampleMediaPolicy.showsSampleMedia(
                isPreview = true,
                editorPreview = false,
                dragEditEntry = false
            )
        )
        assertFalse(PreviewSampleMediaPolicy.showsSampleMedia(PreviewSurface.PSEUDO_LAUNCH))
    }

    @Test
    fun `本番スクリーンセーバーではサンプルを出さない`() {
        // DreamService（isPreview=false）。入口フラグが何であっても本番なら出さない。
        for (editor in listOf(false, true)) {
            for (drag in listOf(false, true)) {
                assertFalse(
                    PreviewSampleMediaPolicy.showsSampleMedia(
                        isPreview = false,
                        editorPreview = editor,
                        dragEditEntry = drag
                    )
                )
            }
        }
        assertFalse(PreviewSampleMediaPolicy.showsSampleMedia(PreviewSurface.REAL_SCREENSAVER))
    }

    @Test
    fun `編集中のプレビューではサンプルを出す`() {
        // 設定画面インラインプレビュー・レイアウト編集画面の全画面プレビュー・一覧の「プレビュー」。
        assertTrue(
            PreviewSampleMediaPolicy.showsSampleMedia(
                isPreview = true,
                editorPreview = true,
                dragEditEntry = false
            )
        )
        assertTrue(PreviewSampleMediaPolicy.showsSampleMedia(PreviewSurface.EDITOR_PREVIEW))
    }

    @Test
    fun `ドラッグ配置編集ではサンプルを出す`() {
        assertTrue(
            PreviewSampleMediaPolicy.showsSampleMedia(
                isPreview = true,
                editorPreview = false,
                dragEditEntry = true
            )
        )
        assertTrue(PreviewSampleMediaPolicy.showsSampleMedia(PreviewSurface.DRAG_EDIT))
    }

    @Test
    fun `編集許可フラグとサンプル表示フラグは別の概念として扱う`() {
        // インライン・全画面・一覧のプレビュー: 編集は許可しない（v2.4.5）が、サンプルは出す。
        assertFalse(
            LayoutEditEntryPolicy.allowsDragEditing(
                isPreview = true,
                hasUpdateLayout = false,
                dragEditEntry = false
            )
        )
        assertTrue(
            PreviewSampleMediaPolicy.showsSampleMedia(
                isPreview = true,
                editorPreview = true,
                dragEditEntry = false
            )
        )

        // ドラッグ配置編集: 編集もサンプルも許可。
        assertTrue(
            LayoutEditEntryPolicy.allowsDragEditing(
                isPreview = true,
                hasUpdateLayout = true,
                dragEditEntry = true
            )
        )
        assertTrue(
            PreviewSampleMediaPolicy.showsSampleMedia(
                isPreview = true,
                editorPreview = false,
                dragEditEntry = true
            )
        )

        // 疑似SS起動: 編集もサンプルも許可しない。
        assertFalse(
            LayoutEditEntryPolicy.allowsDragEditing(
                isPreview = true,
                hasUpdateLayout = true,
                dragEditEntry = false
            )
        )
        assertFalse(
            PreviewSampleMediaPolicy.showsSampleMedia(
                isPreview = true,
                editorPreview = false,
                dragEditEntry = false
            )
        )
    }

    @Test
    fun `全画面プレビューが自動で編集モードに入らない仕様は変わらない`() {
        assertFalse(
            LayoutEditEntryPolicy.fullPreviewStartsEditOnOpen(
                kind = null,
                isUserPreset = false,
                preset = null,
                freePlacement = true
            )
        )
    }
}
