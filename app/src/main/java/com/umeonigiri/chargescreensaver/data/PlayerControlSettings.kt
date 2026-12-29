package com.umeonigiri.chargescreensaver.data

/**
 * v2.5.18: 音楽プレーヤーモードの「1番左のボタン」に割り当てる機能。
 *
 * 依頼：「音楽プレーヤーモードの操作ボタン、10秒戻しじゃなくてプレイリストのシャッフルにしてほしい」
 * 「それも選べるようにしたいな / 1番左のカードには好きな機能を割り当てられるように」。
 *
 * 既定は [SHUFFLE]（シャッフル）。選んだ機能はレイアウトごとの見た目設定
 * （[LayoutAppearance.playerLeftButtonAction]）に保存し、音楽プレーヤーの操作系の
 * 左端（前へボタンの左）に出す。設定画面では「レイアウト → 編集 → 音楽・歌詞 →
 * プレーヤー左端のボタン」で選べる。
 *
 * [SHUFFLE] と [REPEAT] は再生中アプリのメディアセッションへ MediaSessionCompat 互換の
 * カスタムアクション（SET_SHUFFLE_MODE / SET_REPEAT_MODE）を送る。対応していないアプリでは
 * 何も起きず、アプリは落ちない（[com.umeonigiri.chargescreensaver.service.MediaModeControl]）。
 */
enum class PlayerLeftButtonAction(val label: String, val description: String) {
    /** シャッフルの切り替え（オフ ⇄ オン）。既定。 */
    SHUFFLE("シャッフル", "再生中のアプリのシャッフルを切り替えます"),

    /** 従来どおりの10秒戻し。 */
    SEEK_BACK("10秒戻し", "曲を10秒前に戻します"),

    /** 10秒送り。 */
    SEEK_FORWARD("10秒送り", "曲を10秒先へ送ります"),

    /** リピートの切り替え（オフ → 全曲 → 1曲）。 */
    REPEAT("リピート", "リピートを「オフ→全曲→1曲」と切り替えます"),

    /** ボタンを表示しない（場所だけ空けて中央のバランスは保つ）。 */
    NONE("なし", "左端のボタンを表示しません");

    companion object {
        /** 既定はシャッフル（v2.5.18 の依頼）。 */
        val DEFAULT: PlayerLeftButtonAction = SHUFFLE

        /** 保存された名前から戻す。未保存・知らない名前は null。 */
        fun fromName(name: String?): PlayerLeftButtonAction? =
            name?.let { runCatching { valueOf(it) }.getOrNull() }
    }
}
