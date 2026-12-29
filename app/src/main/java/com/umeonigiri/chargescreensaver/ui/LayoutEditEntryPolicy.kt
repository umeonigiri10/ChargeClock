package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.data.LayoutEntryKind
import com.umeonigiri.chargescreensaver.data.LayoutPreset

/**
 * v2.4.5: 配置編集（ドラッグ配置編集モード）に入ってよいかを決める判定。
 *
 * 依頼（2026-12-28 08:53）:
 * 「プレビューから入ったら配置編集にはならないようにしてほしい」
 *
 * プレビューの入口は 2 種類に分かれる:
 *  - 表示専用のプレビュー: 設定トップの「疑似スクリーンセーバーを起動（プレビュー）」、
 *    レイアウト編集画面の「全画面でプレビュー」、レイアウト一覧の「プレビュー」。
 *    → 鉛筆ボタン・ドラッグ枠・リサイズハンドル・編集バーを出さず、レイアウトを変更しない。
 *  - 配置編集の入口: レイアウト一覧の「ドラッグ配置編集」ボタン。
 *    → ここから入ったときだけドラッグ配置編集モードになる。
 *
 * v2.4.4 までは全画面プレビューを開いた直後に、保存済みの Custom 自由配置レイアウトなら
 * 自動でドラッグ配置編集モードに入っていた（[fullPreviewStartsEditOnOpen]）。
 * また、表示専用のプレビューでも onUpdateLayout が渡されていれば画面内の鉛筆ボタンから
 * 編集モードへ入れた。v2.4.5 からは両方とも許可しない。
 *
 * v2.5.10（依頼「プレビューからドラッグ配置編集できるような鉛筆マークをつけて」）:
 * プレビュー画面の鉛筆ボタン（[showsPreviewEditPencil]）をタップしたときだけ
 * [allowsDragEditing] の `previewPencilEntry` が true になり、その場でドラッグ配置編集モードに
 * 入れる。開いた直後は従来どおり閲覧のみ（自動では編集モードに入らない）。
 */
internal object LayoutEditEntryPolicy {

    /**
     * ドラッグ配置編集を許可するか。
     *
     * @param isPreview プレビュー画面か（本番 Dream は false）。
     * @param hasUpdateLayout レイアウトの保存先（onUpdateLayout）が渡されているか。
     * @param dragEditEntry レイアウト一覧の「ドラッグ配置編集」など、編集専用の入口から開いたか。
     * @param previewPencilEntry v2.5.10: プレビュー画面の鉛筆ボタンをタップして編集を始めたか。
     */
    fun allowsDragEditing(
        isPreview: Boolean,
        hasUpdateLayout: Boolean,
        dragEditEntry: Boolean,
        previewPencilEntry: Boolean = false
    ): Boolean = isPreview && hasUpdateLayout && (dragEditEntry || previewPencilEntry)

    /**
     * v2.5.10: プレビュー画面の操作ピルに「配置を編集」の鉛筆ボタンを出すか。
     *
     * 対象は表示専用のプレビュー（レイアウト一覧の「プレビュー」・編集画面の「全画面でプレビュー」）の
     * うち、保存先（onUpdateLayout）が配線されていて、ドラッグ配置編集できる保存済みレイアウト
     * （[editableLayout]）のみ。
     *  - 本番スクリーンセーバー（isPreview=false）には絶対に出さない。
     *  - 組み込みプリセット・マイプリセットなどの読み取り専用レイアウト（editableLayout=false）にも出さない。
     *  - ボタンを出しても、タップするまでは編集モードに入らない（開いた直後は閲覧のみ）。
     */
    fun showsPreviewEditPencil(
        isPreview: Boolean,
        hasUpdateLayout: Boolean,
        editableLayout: Boolean
    ): Boolean = isPreview && hasUpdateLayout && editableLayout

    /**
     * 全画面プレビューを開いた直後に自動でドラッグ配置編集モードにするか。
     *
     * v2.4.4 までは保存済みの Custom 自由配置レイアウト（ユーザープリセット以外）で true にしていた。
     * v2.4.5 からはプレビューは表示専用なので、どのレイアウトでも false。
     * v2.5.10 で鉛筆ボタンから編集に入れるようにした後も、開いた直後の自動開始は false のまま。
     * 引数は旧判定と同じ条件を受け取り、テストで「以前の条件でも false になる」ことを確かめられるようにしている。
     */
    @Suppress("UNUSED_PARAMETER")
    fun fullPreviewStartsEditOnOpen(
        kind: LayoutEntryKind?,
        isUserPreset: Boolean,
        preset: LayoutPreset?,
        freePlacement: Boolean
    ): Boolean = false
}
