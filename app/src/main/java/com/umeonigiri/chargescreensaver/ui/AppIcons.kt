package com.umeonigiri.chargescreensaver.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * このアプリで使うアイコン。
 *
 * v1.0.10: `material-icons-extended`（全アイコン約1万点を dex に含む＝APKの大部分）を外し、
 * 実際に使っている数点だけを ImageVector として持つ。
 * 色は Icon() の tint で置き換わるので、パスの塗りは単色でよい。
 */
object AppIcons {

    val Bolt: ImageVector by lazy { vector("Bolt", "M13 3L4 14h6l-1 7 9-11h-6l1-7z") }

    val MusicNote: ImageVector by lazy {
        vector(
            "MusicNote",
            "M12 3v10.55c-.59-.34-1.27-.55-2-.55-2.21 0-4 1.79-4 4s1.79 4 4 4 " +
                "4-1.79 4-4V7h4V3h-6z"
        )
    }

    val Pause: ImageVector by lazy {
        vector("Pause", "M6 19h4V5H6v14zm8-14v14h4V5h-4z")
    }

    /** v1.7.0: プレーヤーモードの再生ボタン。 */
    val PlayArrow: ImageVector by lazy {
        vector("PlayArrow", "M8 5v14l11-7z")
    }

    /** v1.7.0: プレーヤーモードを閉じる（⌄）。 */
    val ChevronDown: ImageVector by lazy {
        vector("ChevronDown", "M7.41 8.59L12 13.17l4.59-4.58L18 10l-6 6-6-6 1.41-1.41z")
    }

    /** v2.1.15: タイミング調整カードを閉じる（×）。Icons.Rounded.Close と同じ形。 */
    val Close: ImageVector by lazy {
        vector(
            "Close",
            "M19 6.41L17.59 5 12 10.59 6.41 5 5 6.41 10.59 12 5 17.59 6.41 19 12 13.41 17.59 19 19 17.59 13.41 12z"
        )
    }

    val SkipNext: ImageVector by lazy {
        vector("SkipNext", "M6 18l8.5-6L6 6v12zM16 6v12h2V6h-2z")
    }

    val SkipPrevious: ImageVector by lazy {
        vector("SkipPrevious", "M6 6h2v12H6zm3.5 6l8.5 6V6z")
    }

    /** 左スワイプの「削除」。 */
    val Delete: ImageVector by lazy {
        vector(
            "Delete",
            "M6 19c0 1.1.9 2 2 2h8c1.1 0 2-.9 2-2V7H6v12zM19 4h-3.5l-1-1h-5l-1 1H5v2h14V4z"
        )
    }

    /** 右スワイプの「保留」（時計）。 */
    val Snooze: ImageVector by lazy {
        vector(
            "Snooze",
            "M12 2C6.48 2 2 6.48 2 12s4.48 10 10 10 10-4.48 10-10S17.52 2 12 2zm0 18c-4.42 0-8-3.58-8-8" +
                "s3.58-8 8-8 8 3.58 8 8-3.58 8-8 8zm.5-13H11v6l5.25 3.15.75-1.23-4.5-2.67z"
        )
    }

    /** v1.4.3: 設定カテゴリー「見た目・表示」。 */
    val Palette: ImageVector by lazy {
        vector(
            "Palette",
            "M12 3c-4.97 0-9 4.03-9 9s4.03 9 9 9c.83 0 1.5-.67 1.5-1.5 0-.39-.15-.74-.39-1.01" +
                "-.23-.26-.38-.61-.38-.99 0-.83.67-1.5 1.5-1.5H16c2.76 0 5-2.24 5-5 0-4.42-4.03-8-9-8z"
        )
    }

    /** v1.8.0: 設定カテゴリー「時計・表示」（時計のアイコン）。 */
    val Schedule: ImageVector by lazy {
        vector(
            "Schedule",
            "M11.99 2C6.47 2 2 6.48 2 12s4.47 10 9.99 10C17.52 22 22 17.52 22 12S17.52 2 11.99 2z" +
                "M12 20c-4.42 0-8-3.58-8-8s3.58-8 8-8 8 3.58 8 8-3.58 8-8 8zm.5-13H11v6l5.25 3.15.75-1.23-4.5-2.67z"
        )
    }

    /** v1.4.3: 設定カテゴリー「明るさ・保護・動作」。 */
    val Brightness: ImageVector by lazy {
        vector(
            "Brightness",
            "M20 15.31L23.31 12 20 8.69V4h-4.69L12 .69 8.69 4H4v4.69L.69 12 4 15.31V20h4.69L12 23.31 " +
                "15.31 20H20v-4.69zM12 18V6c3.31 0 6 2.69 6 6s-2.69 6-6 6z"
        )
    }

    /** v1.4.3: 設定カテゴリー「操作・診断」。 */
    val Tune: ImageVector by lazy {
        vector(
            "Tune",
            "M3 17v2h6v-2H3zM3 5v2h10V5H3zm10 16v-2h8v-2h-8v-2h-2v6h2zM7 9v2H3v2h4v2h2V9H7zm14 4v-2H11v2h10z" +
                "m-6-4h2V7h4V5h-4V3h-2v6z"
        )
    }

    /** v1.6.6: 設定カテゴリー「歌詞」（字幕のようなアイコン）。 */
    val Subtitles: ImageVector by lazy {
        vector(
            "Subtitles",
            "M20 4H4c-1.1 0-2 .9-2 2v12c0 1.1.9 2 2 2h16c1.1 0 2-.9 2-2V6c0-1.1-.9-2-2-2z" +
                "M4 12h4v2H4v-2zm10 6H4v-2h10v2zm6 0h-4v-2h4v2zm0-4H10v-2h10v2z"
        )
    }

    /** v1.6.6: 歌詞提供元の並び替えの取っ手（≡）。長押しして上下に動かす。 */
    val DragHandle: ImageVector by lazy {
        vector("DragHandle", "M20 9H4v2h16V9zM4 15h16v-2H4v2z")
    }

    /** v2.0.2: ウィジェットのサイズ変更ハンドル（右下の対角矢印）。 */
    val Resize: ImageVector by lazy {
        vector(
            "Resize",
            "M21 11V3h-8v2h4.59L12 10.59 13.41 12 19 6.41V11h2z" +
                "M3 13v8h8v-2H6.41L12 13.41 10.59 12 5 17.59V13H3z"
        )
    }

    /** v1.4.3: 設定カテゴリー行の右向き矢印。 */
    val ChevronRight: ImageVector by lazy {
        vector(
            "ChevronRight",
            "M9.29 6.71c-.39.39-.39 1.02 0 1.41L13.17 12l-3.88 3.88c-.39.39-.39 1.02 0 1.41" +
                ".39.39 1.02.39 1.41 0l4.59-4.59c.39-.39.39-1.02 0-1.41L10.7 6.7c-.38-.38-1.02-.38-1.41.01z"
        )
    }

    /** v1.4.3: カテゴリー詳細から設定トップへ戻る矢印。 */
    val ArrowBack: ImageVector by lazy {
        vector(
            "ArrowBack",
            "M19 11H7.83l4.88-4.88c.39-.39.39-1.03 0-1.42-.39-.39-1.02-.39-1.41 0l-6.59 6.59c-.39.39-.39 1.02 0 " +
                "1.41l6.59 6.59c.39.39 1.02.39 1.41 0 .39-.39.39-1.02 0-1.41L7.83 13H19c.55 0 1-.45 1-1s-.45-1-1-1z"
        )
    }

    /** v1.8.2: at Music（再生統計）のカテゴリーアイコン。 */
    val Headphones: ImageVector by lazy {
        vector(
            "Headphones",
            "M12 3a9 9 0 0 0-9 9v7c0 1.1.9 2 2 2h3v-8H5v-1c0-3.87 3.13-7 7-7s7 3.13 7 7v1h-3v8h3c1.1 0 " +
                "2-.9 2-2v-7a9 9 0 0 0-9-9z"
        )
    }

    /** v1.8.2: 統計カードの共有。 */
    val Share: ImageVector by lazy {
        vector(
            "Share",
            "M18 16.08c-.76 0-1.44.3-1.96.77L8.91 12.7c.05-.23.09-.46.09-.7s-.04-.47-.09-.7l7.05-4.11c.54.5 1.25.81 " +
                "2.04.81 1.66 0 3-1.34 3-3s-1.34-3-3-3-3 1.34-3 3c0 .24.04.47.09.7L8.04 9.81C7.5 9.31 6.79 9 6 9c-1.66 " +
                "0-3 1.34-3 3s1.34 3 3 3c.79 0 1.5-.31 2.04-.81l7.12 4.16c-.05.21-.08.43-.08.65 0 1.61 1.31 2.92 2.92 2.92s2.92" +
                "-1.31 2.92-2.92-1.31-2.92-2.92-2.92z"
        )
    }

    /** v1.8.2: 集計のリセット。 */
    val Restore: ImageVector by lazy {
        vector(
            "Restore",
            "M13 3c-4.97 0-9 4.03-9 9H1l3.89 3.89.07.14L9 12H6c0-3.87 3.13-7 7-7s7 3.13 7 7-3.13 7-7 7c-1.93 " +
                "0-3.68-.79-4.94-2.06l-1.42 1.42C8.27 19.99 10.51 21 13 21c4.97 0 9-4.03 9-9s-4.03-9-9-9zm-1 5v5l4.28 " +
                "2.54.72-1.21-3.5-2.08V8H12z"
        )
    }

    /** v2.0.0: 設定カテゴリー「ニュース」・ニュースカードのアイコン。 */
    val Newspaper: ImageVector by lazy {
        vector(
            "Newspaper",
            "M22 3H5c-1.1 0-2 .9-2 2v14c0 1.1.9 2 2 2h14c1.1 0 2-.9 2-2V3zm-2 16H5V5h15v14zM7 7h10v2H7V7zm0 4h10v2H7v-2zm0 4h7v2H7v-2z"
        )
    }

    /** v2.0.0: ニュースの更新ボタン。 */
    val Refresh: ImageVector by lazy {
        vector(
            "Refresh",
            "M17.65 6.35C16.2 4.9 14.21 4 12 4c-4.42 0-7.99 3.58-7.99 8s3.57 8 7.99 8c3.73 0 6.84-2.55 " +
                "7.73-6h-2.08c-.82 2.33-3.04 4-5.65 4-3.31 0-6-2.69-6-6s2.69-6 6-6c1.66 0 3.14.69 4.22 " +
                "1.78L13 11h7V4l-2.35 2.35z"
        )
    }

    /** v2.0.0: ニュースカードの前の記事ボタン。 */
    val ChevronLeft: ImageVector by lazy {
        vector("ChevronLeft", "M15.41 7.41L14 6l-6 6 6 6 1.41-1.41L10.83 12z")
    }

    /** v2.0.0: 充電情報カードの温度アイコン。 */
    val Thermostat: ImageVector by lazy {
        vector(
            "Thermostat",
            "M15 13V5c0-1.66-1.34-3-3-3S9 3.34 9 5v8c-1.21.91-2 2.37-2 4 0 2.76 2.24 5 5 5s5-2.24 5-5c0-1.63-.79-3.09-2-4zm-3-11c.55 " +
                "0 1 .45 1 1v1h-2V3c0-.55.45-1 1-1zm0 16c-1.66 0-3-1.34-3-3 0-1.17.67-2.18 1.65-2.68L11 12v-1h2v1l.35.32C14.33 " +
                "12.82 15 13.83 15 15c0 1.66-1.34 3-3 3z"
        )
    }

    /** v2.0.0: フィードを追加するボタン。 */
    val Add: ImageVector by lazy {
        vector("Add", "M19 13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z")
    }

    /** v2.5.2: 設定トップの「アップデートあり」カード。 */
    val SystemUpdate: ImageVector by lazy {
        vector(
            "SystemUpdate",
            "M17 1H7c-1.1 0-2 .9-2 2v18c0 1.1.9 2 2 2h10c1.1 0 2-.9 2-2V3c0-1.1-.9-2-2-2zm0 18H7V5h10v14zm-1-6h-3V8h-2v5H8l4 4 4-4z"
        )
    }

    /** v2.5.2: 更新のダウンロード。 */
    val Download: ImageVector by lazy {
        vector("Download", "M19 9h-4V3H9v6H5l7 7 7-7zM5 18v2h14v-2H5z")
    }

    /** v2.5.4: レイアウトカード右上の「その他の操作」オーバーフローメニュー。 */
    val MoreVert: ImageVector by lazy {
        vector(
            "MoreVert",
            "M12 8c1.1 0 2-.9 2-2s-.9-2-2-2-2 .9-2 2 .9 2 2 2zm0 2c-1.1 0-2 .9-2 2s.9 2 2 2 " +
                "2-.9 2-2-.9-2-2-2zm0 6c-1.1 0-2 .9-2 2s.9 2 2 2 2-.9 2-2-.9-2-2-2z"
        )
    }

    /** v2.5.5: 設定トップ「更新の通知」行のベル。 */
    val Notifications: ImageVector by lazy {
        vector(
            "Notifications",
            "M12 22c1.1 0 2-.9 2-2h-4c0 1.1.9 2 2 2zm6-6v-5c0-3.07-1.63-5.64-4.5-6.32V4" +
                "c0-.83-.67-1.5-1.5-1.5S10.5 3.17 10.5 4v.68C7.64 5.36 6 7.92 6 11v5l-2 2v1h16v-1l-2-2z"
        )
    }

    /** v2.5.18: 音楽プレーヤー左端の「シャッフル」ボタン（Icons.Rounded.Shuffle と同じ形）。 */
    val Shuffle: ImageVector by lazy {
        vector(
            "Shuffle",
            "M10.59 9.17 5.41 4 4 5.41l5.17 5.17 1.42-1.41zM14.5 4l2.04 2.04L4 18.59 5.41 20 " +
                "17.96 7.46 20 9.5V4h-5.5zm.33 9.41-1.41 1.41 3.13 3.13L14.5 20H20v-5.5l-2.04 " +
                "2.04-3.13-3.13z"
        )
    }

    /** v2.5.18: 音楽プレーヤー左端の「リピート」ボタン（Icons.Rounded.Repeat と同じ形）。 */
    val Repeat: ImageVector by lazy {
        vector(
            "Repeat",
            "M7 7h10v3l4-4-4-4v3H5v6h2V7zm10 10H7v-3l-4 4 4 4v-3h12v-6h-2v4z"
        )
    }

    /** v2.5.18: 音楽プレーヤー左端の「リピート（1曲）」ボタン（Icons.Rounded.RepeatOne と同じ形）。 */
    val RepeatOne: ImageVector by lazy {
        vector(
            "RepeatOne",
            "M7 7h10v3l4-4-4-4v3H5v6h2V7zm10 10H7v-3l-4 4 4 4v-3h12v-6h-2v4zm-4-2V9h-1l-2 " +
                "1v1h1.5v4H13z"
        )
    }

    /** v2.5.27: at Music の共有カードを X（旧 Twitter）で共有するボタンのロゴ。 */
    val XLogo: ImageVector by lazy {
        vector(
            "XLogo",
            "M18.244 2.25h3.308l-7.227 8.26 8.502 11.24H16.17l-5.214-6.817L4.99 21.75H1.68l7.73-8.835L1.254 2.25H8.08l4.713 " +
                "6.231zm-1.161 17.52h1.833L7.084 4.126H5.117z"
        )
    }

    private fun vector(name: String, pathData: String): ImageVector =
        ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(
            pathData = addPathNodes(pathData),
            fill = SolidColor(Color.Black)
        ).build()
}
