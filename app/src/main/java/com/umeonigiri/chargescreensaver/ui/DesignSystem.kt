package com.umeonigiri.chargescreensaver.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * ChargeClock デザインシステムのトークン（v2.3.16）。
 *
 * 主軸は **Material 3 Expressive（M3E / material3 1.5.0）**。動的カラー、ExpressiveShapes の
 * 大きな角丸、`MotionScheme.expressive().slowerMotion()`（0.75倍速）は絶対に崩さない。
 * その上で、6つの公式デザインシステムの考え方を M3E に沿って取り入れている:
 *
 *  - **Apple HIG**: 見出し／本文／補足の役割をはっきり分けた Typography Scale と、
 *    44pt 以上のヒット領域。
 *  - **Google Material 3**: 4dp グリッド、トーナルな面の階層、状態による色の役割（主軸）。
 *  - **Microsoft Fluent 2**: 4/8dp の一貫した余白リズムと、控えめな角丸の段階。
 *  - **IBM Carbon**: 2dp のハーフステップ（Hair）を光学的な微調整だけに限定し、
 *    面と面の重なりを影よりトーンで区切る。
 *  - **Atlassian Design System**: 8dp 間隔のスペーシングスケールと 44dp の最小タッチ領域。
 *  - **Ant Design**: ブレークポイント（狭幅 360dp〜広幅）と最大幅 640dp のアダプティブ思考。
 *
 * 値は既存の M3E の見た目を保てるよう、現行の寸法を基準に 4dp グリッドへ寄せたもの。
 * ルールの全文は `docs/DESIGN_SYSTEM.md`。
 */

/** 余白・間隔のスケール（4dp グリッド。Hair=2dp は光学的な微調整のみ）。 */
internal object CcSpace {
    /** 4dp グリッドの半分。区切り線・バッジなど光学的な微調整だけに使う。 */
    val Hair = 2.dp

    val XS = 4.dp
    val S = 8.dp
    val M = 12.dp
    val L = 16.dp
    val XL = 20.dp
    val XXL = 24.dp
    val XXXL = 32.dp
    val Huge = 40.dp
    val Giant = 48.dp

    // ---- セマンティック（用途で選ぶ） ----
    /** 設定画面の左右の余白。 */
    val ScreenHorizontal = 16.dp
    /** プレーヤー画面の左右の余白（M3E の余裕あるレイアウト）。 */
    val PlayerSide = 20.dp
    /** カード・グループの内側の左右余白。 */
    val CardHorizontal = 16.dp
    /** カード・グループの内側の上下余白。 */
    val CardVertical = 12.dp
    /** セクション（カード）同士の間。 */
    val SectionGap = 12.dp
    /** カード同士の最小間隔・積み重ねの間隔。 */
    val CardGap = 8.dp
    /** 設定の1行の上下余白（行の高さ 48dp 以上を確保する）。 */
    val RowVertical = 8.dp
    /** ピル・チップの左右の内側余白。 */
    val PillHorizontal = 12.dp
}

/** 角丸のスケール（`Theme.kt` の ExpressiveShapes と同じ段階＋部品用）。 */
internal object CcRadius {
    /** ExpressiveShapes.extraSmall（8dp）。バッジ・小さなアイコン枠。 */
    val ExtraSmall = 8.dp
    /** ExpressiveShapes.small（12dp）。小さな道具・ピル枠。 */
    val Small = 12.dp
    /** 小さなカード・行の面（small と medium のあいだ）。 */
    val Row = 16.dp
    /** ExpressiveShapes.medium（20dp）。カード・グループ・選択行。 */
    val Medium = 20.dp
    /** ExpressiveShapes.large（28dp）。シート・大きなパネル。 */
    val Large = 28.dp
    /** ExpressiveShapes.extraLarge（36dp）。 */
    val ExtraLarge = 36.dp

    /** ジャケット（アルバムアート）の角丸。 */
    val Artwork = 20.dp
    /** 通知カードの角丸（1枚表示）。 */
    val Card = 22.dp
    /** 歌詞タブのミニジャケットの角丸。 */
    val MiniArtwork = 12.dp
}

/**
 * 文字の役割ごとのサイズ（sp）。太さは役割で固定する:
 * 見出し = Bold / SemiBold、項目名 = SemiBold または Normal、本文 = Normal、補足 = Normal / Medium。
 * 行間は本文 13sp→18sp、補足 11sp→15〜16sp、最小注記 10sp→13〜14sp を目安にする。
 */
internal object CcType {
    /** プレーヤー上部の時計（1画面の最も大きい見出し）。 */
    const val ClockHeader = 25f
    /** 設定・シートのページ見出し。 */
    const val PageTitle = 24f
    /** シート・ダイアログの見出し。 */
    const val SheetTitle = 18f
    /** 通知カードの送信者名・カードの題名。 */
    const val CardTitle = 17f
    /** 設定の行の見出し・セクション名。 */
    const val SectionTitle = 15f
    /** 行・リストの項目名、歌手名など第2階層。 */
    const val RowTitle = 14f
    /** 本文。 */
    const val Body = 13f
    /** ラベル・ピル・小見出し。 */
    const val Label = 12f
    /** 補足・クレジット・通知の見出し行。 */
    const val Caption = 11f
    /** 最小の注記（時刻・目印・バッジ）。 */
    const val Micro = 10f
}

/**
 * 不透明度のフロア（コントラスト基準）。
 *
 * アンビエントやスモーク地の上に載る補足テキストは、10〜11sp でも読めるよう
 * [Caption] 未満にしない。無効状態は M3 の標準どおり [Disabled]。
 */
internal object CcAlpha {
    const val Full = 1f
    /** 第2階層の文字（歌手名・サブタイトル）。 */
    const val Secondary = 0.78f
    /** 10〜11sp の補足・ヒント・クレジットの下限。 */
    const val Caption = 0.72f
    /** 無効状態（M3 標準）。 */
    const val Disabled = 0.38f
    /** 輪郭・区切り。 */
    const val Divider = 0.30f
    /** 未再生トラック・下地。 */
    const val Track = 0.16f
    /** シート背後の幕。 */
    const val Scrim = 0.52f
    /** 編集バーなど濃いスモークの地。 */
    const val Smoke = 0.97f
}

/** タッチ領域の基準（HIG 44pt / Atlassian 44px / M3 48dp を M3E の密度に合わせたもの）。 */
internal object CcTouch {
    /** 原則の最小タップ領域（M3 / 余裕のある場所）。 */
    val MinTarget = 48.dp
    /** プレーヤーの操作バーや編集バーなど、密度の高い場所の最小タップ領域。 */
    val CompactMin = 44.dp
}

/** レスポンシブの基準（Ant Design のブレークポイント＋ M3 のアダプティブ）。 */
internal object CcLayout {
    /** 設定画面の本文の最大幅（広幅では中央に寄せる）。 */
    val MaxContentWidth = 640.dp
    /** 狭幅スマホの目安（幅 360dp 前後）。 */
    const val CompactWidthDp = 360f
    /** 大画面・横持ちの目安（600dp 以上）。 */
    const val MediumWidthDp = 600f
    /** タブレット・展開幅の目安（840dp 以上）。 */
    const val ExpandedWidthDp = 840f
}

/**
 * 配色スキーム（[androidx.compose.material3.ColorScheme]）に属さない、
 * 画面をまたいで同じ値を使う固定色。
 */
internal object CcColor {
    /** 配置編集モードの上部バーの地（濃いスモーク）。 */
    val EditBarSurface = Color(0xFF1B1B1F)
    /** プレーヤーの歌唱タイミング調整パネルの地（下の通知カードを透かさない）。 */
    val PanelOverlayBase = Color(0xFF101014)
    /** 明るいコンテナ上の文字（黒に近い色）。 */
    val OnLightContainer = Color(0xFF101012)
    /** クイックパネルの地（折りたたみ）。 */
    val QuickPanelSurface = Color(0xFF131317)
    /** クイックパネルの地（展開時）。 */
    val QuickPanelExpandedSurface = Color(0xFF17171A)
}
