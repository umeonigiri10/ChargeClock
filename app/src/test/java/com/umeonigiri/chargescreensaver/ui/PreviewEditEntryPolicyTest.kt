package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.data.LayoutEntryKind
import com.umeonigiri.chargescreensaver.data.LayoutPreset
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v2.4.5 の回帰テスト。
 *
 * 依頼（2026-12-28 08:53）「プレビューから入ったら配置編集にはならないようにしてほしい」。
 * 設定・レイアウト一覧の「プレビュー」「全画面でプレビュー」からは表示専用で、
 * レイアウト一覧の「ドラッグ配置編集」など編集専用の入口から入ったときだけ
 * ドラッグ配置編集モードに入れること。
 */
class PreviewEditEntryPolicyTest {

    @Test
    fun `設定のプレビューや全画面プレビューではドラッグ配置編集を許可しない`() {
        // 表示専用のプレビュー: isPreview=true でも編集入口（dragEditEntry）が false なら不可。
        assertFalse(
            LayoutEditEntryPolicy.allowsDragEditing(
                isPreview = true,
                hasUpdateLayout = true,
                dragEditEntry = false
            )
        )
        assertFalse(
            LayoutEditEntryPolicy.allowsDragEditing(
                isPreview = true,
                hasUpdateLayout = false,
                dragEditEntry = false
            )
        )
    }

    @Test
    fun `ドラッグ配置編集ボタンから入ったときだけドラッグ配置編集を許可する`() {
        assertTrue(
            LayoutEditEntryPolicy.allowsDragEditing(
                isPreview = true,
                hasUpdateLayout = true,
                dragEditEntry = true
            )
        )
        // 保存先が無い・本番 Dream（isPreview=false）では編集不可（従来どおり）。
        assertFalse(
            LayoutEditEntryPolicy.allowsDragEditing(
                isPreview = true,
                hasUpdateLayout = false,
                dragEditEntry = true
            )
        )
        assertFalse(
            LayoutEditEntryPolicy.allowsDragEditing(
                isPreview = false,
                hasUpdateLayout = true,
                dragEditEntry = true
            )
        )
    }

    @Test
    fun `全画面プレビューを開いた直後に自動で配置編集モードに入る条件はどれもfalse`() {
        // v2.4.4 まではこの条件（保存済み・ユーザープリセットでない・Custom 自由配置）が true だった。
        assertFalse(
            LayoutEditEntryPolicy.fullPreviewStartsEditOnOpen(
                kind = LayoutEntryKind.SAVED,
                isUserPreset = false,
                preset = LayoutPreset.CUSTOM,
                freePlacement = true
            )
        )
        // それ以外の組み合わせも当然 false。
        for (kind in listOf(null, LayoutEntryKind.BUILT_IN, LayoutEntryKind.SAVED)) {
            for (preset in listOf(null, LayoutPreset.CUSTOM, LayoutPreset.DASHBOARD)) {
                for (userPreset in listOf(false, true)) {
                    for (free in listOf(false, true)) {
                        assertFalse(
                            LayoutEditEntryPolicy.fullPreviewStartsEditOnOpen(kind, userPreset, preset, free)
                        )
                    }
                }
            }
        }
    }

    @Test
    fun `プレビュー用の設定は既定で保存先も編集開始要求も持たない`() {
        val config = LayoutPreviewConfig(showControlsOnStart = true)
        assertNull("プレビューからは配置を更新させない", config.onUpdateLayout)
        assertNull("プレビューからはパーツを追加させない", config.onAddLayoutWidget)
        assertFalse("プレビューを開いただけで編集モードにしない", config.startLayoutEdit)
    }

    // ---- v2.5.10: プレビュー画面の鉛筆ボタン（「配置を編集」）

    @Test
    fun `v2_5_10 プレビューの鉛筆ボタンは保存先付きの保存済みプレビューでだけ出す`() {
        assertTrue(
            LayoutEditEntryPolicy.showsPreviewEditPencil(
                isPreview = true,
                hasUpdateLayout = true,
                editableLayout = true
            )
        )
        // 本番 Dream（isPreview=false）には絶対に出さない。
        assertFalse(
            LayoutEditEntryPolicy.showsPreviewEditPencil(
                isPreview = false,
                hasUpdateLayout = true,
                editableLayout = true
            )
        )
        // 保存先（onUpdateLayout）がない読み取り専用プレビューには出さない。
        assertFalse(
            LayoutEditEntryPolicy.showsPreviewEditPencil(
                isPreview = true,
                hasUpdateLayout = false,
                editableLayout = true
            )
        )
        // 組み込みプリセット・マイプリセットなど編集不可レイアウトには出さない。
        assertFalse(
            LayoutEditEntryPolicy.showsPreviewEditPencil(
                isPreview = true,
                hasUpdateLayout = true,
                editableLayout = false
            )
        )
    }

    @Test
    fun `v2_5_10 プレビューの鉛筆をタップしたときだけドラッグ配置編集を許可する`() {
        // 鉛筆を押した後（previewPencilEntry=true）: 保存先付きのプレビューなら編集可。
        assertTrue(
            LayoutEditEntryPolicy.allowsDragEditing(
                isPreview = true,
                hasUpdateLayout = true,
                dragEditEntry = false,
                previewPencilEntry = true
            )
        )
        // 開いた直後（鉛筆を押す前）は編集不可＝閲覧のみのまま。
        assertFalse(
            LayoutEditEntryPolicy.allowsDragEditing(
                isPreview = true,
                hasUpdateLayout = true,
                dragEditEntry = false,
                previewPencilEntry = false
            )
        )
        // 本番 Dream・保存先なしでは鉛筆からでも編集不可。
        assertFalse(
            LayoutEditEntryPolicy.allowsDragEditing(
                isPreview = false,
                hasUpdateLayout = true,
                dragEditEntry = false,
                previewPencilEntry = true
            )
        )
        assertFalse(
            LayoutEditEntryPolicy.allowsDragEditing(
                isPreview = true,
                hasUpdateLayout = false,
                dragEditEntry = false,
                previewPencilEntry = true
            )
        )
    }
}
