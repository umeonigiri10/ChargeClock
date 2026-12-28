package com.umeonigiri.chargescreensaver.ui.widgets

/**
 * v2.4.5: 自由配置キャンバス（ドラッグ配置編集モード）の重なり順（zIndex）。
 *
 * 実機報告（2026-12-28 08:40）:
 *  「あと下のニュースカードのやつと被ってて操作できないな」
 *  「最前面にだしてくれたらいいな」
 *
 * これまでは自由配置キャンバスの子を宣言順に並べていたため、下にあるスタックの
 * 切り替えチップ（`1 ニュースカード` `2 メッセージ通知`）が、上にある選択中カードの
 * 右辺・右下リサイズハンドルの上に描かれてタッチを奪っていた。
 *
 * v2.4.5 からは重なり順をこの表で明示する:
 *  - 通常のカード・スタック: [CARD]（同値どうしは宣言順 = 保存した重なり順のまま）
 *  - 非選択スタックの切替チップ: [STACK_CHIPS_BEHIND]（通常カードより上、
 *    選択中カードより下。選択中カードと重なった部分は背面に回り、タッチも奪わない）
 *  - 選択中（または操作中）のカード・スタック本体: [SELECTED_CARD]
 *    （選択枠・リサイズハンドル・移動バーは本体の子なので一緒に最前面へ出る）
 *  - 選択中スタック自身の切替チップ: [SELECTED_STACK_CHIPS]
 *    （自分のカードより上に保ち、ページ切り替えを操作できるようにする）
 *  - スナップガイド線・位置表示・クイックパネル・再表示つまみ・設定シート: さらに上
 *
 * Compose のヒットテストは zIndex の高い子から順に当たるので、数値が大きいほど
 * タッチを先に受け取る。
 */
internal object FreeCanvasZOrder {
    /** 通常のカード・スタック。 */
    const val CARD = 0f

    /** 非選択スタックの切替チップ。 */
    const val STACK_CHIPS_BEHIND = 1f

    /** 選択中（またはドラッグ中）のカード・スタック本体と、その選択枠・ハンドル・移動バー。 */
    const val SELECTED_CARD = 10f

    /** 選択中スタック自身の切替チップ（自分のカードより上）。 */
    const val SELECTED_STACK_CHIPS = 11f

    /** スナップガイド線。 */
    const val GUIDE = 20f

    /** ドラッグ中の位置表示・クイックパネル・投げ消し後の再表示つまみ。 */
    const val PANEL = 30f

    /** 設定シートの暗幕・シート本体。 */
    const val SHEET = 40f

    /** カード・スタック本体の zIndex。選択中または操作中なら最前面へ出す。 */
    fun cardZIndex(selected: Boolean, dragging: Boolean): Float =
        if (selected || dragging) SELECTED_CARD else CARD

    /** スタック切替チップの zIndex。選択中のスタック自身のチップだけは本体より上に保つ。 */
    fun stackChipsZIndex(stackSelected: Boolean): Float =
        if (stackSelected) SELECTED_STACK_CHIPS else STACK_CHIPS_BEHIND
}
