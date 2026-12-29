package com.umeonigiri.chargescreensaver.service

/**
 * v2.5.18: シャッフル・リピートの切り替えを、Android の型を持たない計算としてまとめたもの。
 *
 * 依頼：「音楽プレーヤーモードの操作ボタン、10秒戻しじゃなくてプレイリストのシャッフルにしてほしい」
 * 「1番左のカードには好きな機能を割り当てられるように」。
 *
 * Android 標準の `android.media.session.MediaController` には、シャッフル・リピートを
 * 切り替える公開メソッドが無い（`TransportControls` は play / pause / seek / skip などだけ）。
 * そこで AndroidX の MediaSessionCompat / media3 が公式クライアントとのあいだで使っている
 * **カスタムアクション**を `TransportControls.sendCustomAction` で送る：
 *
 *  - `android.support.v4.media.session.action.SET_SHUFFLE_MODE`
 *    ＋ `...ARGUMENT_SHUFFLE_MODE`（0 = オフ / 1 = 全部 / 2 = グループ）
 *  - `android.support.v4.media.session.action.SET_REPEAT_MODE`
 *    ＋ `...ARGUMENT_REPEAT_MODE`（0 = オフ / 1 = 1曲 / 2 = 全部 / 3 = グループ）
 *
 * セッションが対応しているかは `PlaybackState.actions` のビット（PlaybackStateCompat の
 * `ACTION_SET_SHUFFLE_MODE` = 1<<21・`ACTION_SET_SHUFFLE_MODE_ENABLED` = 1<<19・
 * `ACTION_SET_REPEAT_MODE` = 1<<18）で判断する。対応していないアプリでは送っても何も
 * 起きず、例外も投げない（[MediaSessionHolder] 側で runCatching）。
 */
object MediaModeControl {

    /** PlaybackStateCompat.ACTION_SET_REPEAT_MODE（v2.5.18: 1 << 18）。 */
    const val ACTION_SET_REPEAT_MODE_BIT: Long = 1L shl 18

    /** PlaybackStateCompat.ACTION_SET_SHUFFLE_MODE_ENABLED（1 << 19・旧名）。 */
    const val ACTION_SET_SHUFFLE_MODE_ENABLED_BIT: Long = 1L shl 19

    /** PlaybackStateCompat.ACTION_SET_SHUFFLE_MODE（1 << 21）。 */
    const val ACTION_SET_SHUFFLE_MODE_BIT: Long = 1L shl 21

    /** MediaSessionCompat 互換のカスタムアクション名（シャッフル）。 */
    const val CUSTOM_ACTION_SET_SHUFFLE_MODE = "android.support.v4.media.session.action.SET_SHUFFLE_MODE"

    /** MediaSessionCompat 互換のカスタムアクション名（リピート）。 */
    const val CUSTOM_ACTION_SET_REPEAT_MODE = "android.support.v4.media.session.action.SET_REPEAT_MODE"

    /** シャッフルの値を受け渡す extras のキー。 */
    const val ARGUMENT_SHUFFLE_MODE = "android.support.v4.media.session.action.ARGUMENT_SHUFFLE_MODE"

    /** リピートの値を受け渡す extras のキー。 */
    const val ARGUMENT_REPEAT_MODE = "android.support.v4.media.session.action.ARGUMENT_REPEAT_MODE"

    /** PlaybackStateCompat.SHUFFLE_MODE_NONE。 */
    const val SHUFFLE_MODE_NONE = 0

    /** PlaybackStateCompat.SHUFFLE_MODE_ALL。 */
    const val SHUFFLE_MODE_ALL = 1

    /** PlaybackStateCompat.REPEAT_MODE_NONE。 */
    const val REPEAT_MODE_NONE = 0

    /** PlaybackStateCompat.REPEAT_MODE_ONE。 */
    const val REPEAT_MODE_ONE = 1

    /** PlaybackStateCompat.REPEAT_MODE_ALL。 */
    const val REPEAT_MODE_ALL = 2

    /** セッションがシャッフルの切り替えを宣言しているか。 */
    fun supportsShuffle(actions: Long): Boolean =
        (actions and ACTION_SET_SHUFFLE_MODE_BIT) != 0L ||
            (actions and ACTION_SET_SHUFFLE_MODE_ENABLED_BIT) != 0L

    /** セッションがリピートの切り替えを宣言しているか。 */
    fun supportsRepeat(actions: Long): Boolean =
        (actions and ACTION_SET_REPEAT_MODE_BIT) != 0L

    /** シャッフルを押したときに送る次の値。オフ → 全部、オン → オフ。 */
    fun nextShuffleMode(currentlyOn: Boolean): Int =
        if (currentlyOn) SHUFFLE_MODE_NONE else SHUFFLE_MODE_ALL

    /** 次のシャッフルがオンになるか。 */
    fun nextShuffleOn(currentlyOn: Boolean): Boolean = !currentlyOn

    /** リピートを押したときに送る次の値。オフ → 全曲 → 1曲 → オフ。 */
    fun nextRepeatMode(current: Int): Int = when (current) {
        REPEAT_MODE_NONE -> REPEAT_MODE_ALL
        REPEAT_MODE_ALL -> REPEAT_MODE_ONE
        else -> REPEAT_MODE_NONE
    }

    /** 画面の読み上げ・診断用のリピートのラベル。 */
    fun repeatLabel(mode: Int): String = when (mode) {
        REPEAT_MODE_ALL -> "リピート（全曲）"
        REPEAT_MODE_ONE -> "リピート（1曲）"
        else -> "リピート（オフ）"
    }
}

/**
 * v2.5.18: 再生中アプリのシャッフル・リピートの状態（画面表示用）。
 *
 * Android 標準の `PlaybackState` にはシャッフル・リピートの値が載らないため、このアプリが
 * 最後に送った値をパッケージごとに覚えておく（[packageName] が変わったら初期値に戻して扱う）。
 * 対応を宣言していないアプリへ送ったときは更新しない（実際に切り替わったか分からないため）。
 */
data class PlayerModeState(
    val packageName: String = "",
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = MediaModeControl.REPEAT_MODE_NONE
) {
    /** 表示中の曲のアプリ [pkg] に対する状態を取り出す（別のアプリなら初期値）。 */
    fun forPackage(pkg: String): PlayerModeState =
        if (pkg.isNotEmpty() && pkg == packageName) this else PlayerModeState(packageName = pkg)
}
