package com.umeonigiri.chargescreensaver.service

import java.util.Locale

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

    // ---- v2.5.20: customActions 優先（Apple Music の独自トグル） -----------------

    /** Apple Music が PlaybackState.customActions に公開しているシャッフルのアクション名。 */
    const val APPLE_ACTION_SHUFFLE = "com.apple.android.music.playback.action.SHUFFLE"

    /** Apple Music が PlaybackState.customActions に公開しているリピートのアクション名。 */
    const val APPLE_ACTION_REPEAT = "com.apple.android.music.playback.action.REPEAT"

    /** compat ルートでシャッフルに使うカスタムアクション名。 */
    fun compatActionName(kind: PlayerModeKind): String = when (kind) {
        PlayerModeKind.SHUFFLE -> CUSTOM_ACTION_SET_SHUFFLE_MODE
        PlayerModeKind.REPEAT -> CUSTOM_ACTION_SET_REPEAT_MODE
    }

    /** compat ルートで値を渡す extras のキー。 */
    fun compatArgumentKey(kind: PlayerModeKind): String = when (kind) {
        PlayerModeKind.SHUFFLE -> ARGUMENT_SHUFFLE_MODE
        PlayerModeKind.REPEAT -> ARGUMENT_REPEAT_MODE
    }

    /**
     * v2.5.20: PlaybackState.customActions の1件を、Android の型を持たない形に写したもの。
     * [action] が `CustomAction.action`、[name] が表示名（`CustomAction.name`）。
     */
    data class ModeActionEntry(val action: String, val name: String)

    /** 「シャッフル」「Shuffle」とみなす表示名（前後空白除去・小文字で比較）。 */
    private val SHUFFLE_NAMES = setOf("シャッフル", "shuffle")

    /** 「リピート」「Repeat」とみなす表示名（前後空白除去・小文字で比較）。 */
    private val REPEAT_NAMES = setOf("リピート", "repeat")

    /**
     * 引数で値を設定する型（標準の SET_*_MODE・取得系・調整系）のアクション名か。
     * これらはトグルとして送ると引数が足りず効かないため、customActions の一致から外す。
     */
    private fun isNonToggleModeAction(actionLower: String): Boolean =
        actionLower.contains("set_shuffle") ||
            actionLower.contains("set_repeat") ||
            actionLower.contains("shuffle_mode") ||
            actionLower.contains("repeat_mode") ||
            actionLower.contains("shuffle_enabled") ||
            actionLower.contains("repeat_enabled") ||
            actionLower.contains("adjust_") ||
            actionLower.contains("query") ||
            actionLower.startsWith("get_") ||
            actionLower.contains(".get_") ||
            actionLower.contains(".query")

    /**
     * 1件が「トグル用のシャッフル（またはリピート）」のカスタムアクションか。
     *
     *  - `action` 名にキーワード（shuffle / repeat）を含み、引数付きの設定系でない
     *  - または `action` が空／無関係でも、表示名が「シャッフル」/「Shuffle」（リピートも同様）に完全一致
     *
     * 表示名の一致は、`action` が引数付きの設定系（SET_SHUFFLE_MODE 等）のときは使わない
     * （同じ名前でも引数なしで送ると誤爆するため）。
     */
    private fun isToggleCandidate(entry: ModeActionEntry, keyword: String, names: Set<String>): Boolean {
        val action = entry.action.trim().lowercase(Locale.US)
        val name = entry.name.trim().lowercase(Locale.US)
        if (action.isNotEmpty()) {
            if (isNonToggleModeAction(action)) return false
            if (action.contains(keyword)) return true
        }
        return name in names
    }

    /**
     * v2.5.20: シャッフルのトグル用カスタムアクションの位置を返す（無ければ null）。
     * Apple Music の [APPLE_ACTION_SHUFFLE] を最優先し、次に汎用の判定へ回す。
     */
    fun findShuffleActionIndex(entries: List<ModeActionEntry>): Int? {
        val apple = entries.indexOfFirst {
            it.action.trim().equals(APPLE_ACTION_SHUFFLE, ignoreCase = true)
        }
        if (apple >= 0) return apple
        return entries.indexOfFirst { isToggleCandidate(it, "shuffle", SHUFFLE_NAMES) }
            .takeIf { it >= 0 }
    }

    /**
     * v2.5.20: リピートのトグル用カスタムアクションの位置を返す（無ければ null）。
     * Apple Music の [APPLE_ACTION_REPEAT] を最優先し、次に汎用の判定へ回す。
     */
    fun findRepeatActionIndex(entries: List<ModeActionEntry>): Int? {
        val apple = entries.indexOfFirst {
            it.action.trim().equals(APPLE_ACTION_REPEAT, ignoreCase = true)
        }
        if (apple >= 0) return apple
        return entries.indexOfFirst { isToggleCandidate(it, "repeat", REPEAT_NAMES) }
            .takeIf { it >= 0 }
    }

    /**
     * v2.5.20 → v2.5.21: 1回のタップで送るルートの計画。
     *
     * v2.5.20 の実機確認で、Apple Music の `customActions` トグル（`SHUFFLE` / `REPEAT`）は
     * 例外なく「送信成功」と記録されるのに実際にはシャッフルが切り替わらなかった。
     * そこで v2.5.21 は、Android 標準のメディアプレーヤーがボタンを押したときと完全に同じ
     * 経路である **MediaStyle 通知の `PendingIntent`** を最優先にする。
     *
     * 優先順位：
     *  1. MediaStyle 通知に該当タイトル（シャッフル / リピート）のボタンがあれば
     *     [PlayerModeRoute.NOTIFICATION_INTENT]（通知ボタンの PendingIntent をそのまま送る）。
     *  2. 通知ボタンが無い・送信が例外になったときは、`PlaybackState.customActions` に一致する
     *     トグル用カスタムアクションがあれば [PlayerModeRoute.CUSTOM_ACTION_TOGGLE]。
     *  3. 最後の受け皿として従来の [PlayerModeRoute.COMPAT_SET_MODE]
     *     （SET_SHUFFLE_MODE / SET_REPEAT_MODE。対応ビットの有無はログに出す）。
     *
     * [PlayerModePlan.fallbackRoutes] は、前のルートの送信が例外になったときだけ順に試す
     * （1回のタップで成功した時点で止めるので、二重送信にはならない）。
     */
    fun planPlayerModeSend(
        kind: PlayerModeKind,
        entries: List<ModeActionEntry>,
        actions: Long,
        hasNotificationButton: Boolean
    ): PlayerModePlan {
        val index = when (kind) {
            PlayerModeKind.SHUFFLE -> findShuffleActionIndex(entries)
            PlayerModeKind.REPEAT -> findRepeatActionIndex(entries)
        }
        val toggleFallback = if (index != null) {
            listOf(PlayerModeRoute.CUSTOM_ACTION_TOGGLE)
        } else {
            emptyList()
        }
        if (hasNotificationButton) {
            // v2.5.21: 通知ボタンの PendingIntent が最優先。例外時だけ customAction → compat へ。
            return PlayerModePlan(
                route = PlayerModeRoute.NOTIFICATION_INTENT,
                customActionIndex = index,
                fallbackRoutes = toggleFallback + PlayerModeRoute.COMPAT_SET_MODE
            )
        }
        if (index != null) {
            return PlayerModePlan(
                route = PlayerModeRoute.CUSTOM_ACTION_TOGGLE,
                customActionIndex = index,
                fallbackRoutes = listOf(PlayerModeRoute.COMPAT_SET_MODE)
            )
        }
        // 通知ボタンも customActions も無ければ、従来どおり compat を1回送る（非対応の可能性はログへ）。
        return PlayerModePlan(route = PlayerModeRoute.COMPAT_SET_MODE)
    }

    // ---- v2.5.21: 通知ボタン（title / icon 名）からのシャッフル・リピート判定 ----------------

    /** 通知ボタンの title に含まれていればシャッフルとみなす言葉（小文字比較）。 */
    private val SHUFFLE_TITLE_KEYWORDS = listOf("シャッフル", "shuffle")

    /** 通知ボタンの title に含まれていればリピートとみなす言葉（小文字比較）。 */
    private val REPEAT_TITLE_KEYWORDS = listOf("リピート", "repeat", "繰り返し")

    /**
     * v2.5.21: 通知アクションの `title` からシャッフル／リピートのボタンかを判定する。
     * 「シャッフル」「シャッフルする」「Shuffle」のような表記ゆれを拾うため部分一致にする
     * （メディア通知のボタンに shuffle / repeat を含む別の操作は無い）。
     */
    fun modeKindFromButtonTitle(title: String): PlayerModeKind? {
        val t = title.trim().lowercase(Locale.US)
        if (t.isEmpty()) return null
        if (SHUFFLE_TITLE_KEYWORDS.any { t.contains(it) }) return PlayerModeKind.SHUFFLE
        if (REPEAT_TITLE_KEYWORDS.any { t.contains(it) }) return PlayerModeKind.REPEAT
        return null
    }

    /**
     * v2.5.21: title が空・独自の言葉のとき、通知アクションの icon リソース名
     * （例: `ic_media_shuffle` / `ic_repeat_on`）からシャッフル／リピートを判定する。
     */
    fun modeKindFromIconName(iconName: String): PlayerModeKind? {
        val n = iconName.trim().lowercase(Locale.US)
        if (n.isEmpty()) return null
        if (n.contains("shuffle")) return PlayerModeKind.SHUFFLE
        if (n.contains("repeat") || n.contains("loop")) return PlayerModeKind.REPEAT
        return null
    }

    /**
     * v2.5.21: 通知アクション1件がシャッフル／リピートのボタンかを、title を優先して判定する。
     * title で判定できたときは icon 名を見ない（別の操作へ誤爆するのを避ける）。
     */
    fun modeKindFromButton(title: String, iconName: String): PlayerModeKind? =
        modeKindFromButtonTitle(title) ?: modeKindFromIconName(iconName)
}

/** v2.5.20: シャッフル・リピートの種類。 */
enum class PlayerModeKind(val displayName: String) {
    SHUFFLE("シャッフル"),
    REPEAT("リピート")
}

/**
 * v2.5.20: シャッフル・リピートを送るルート。
 * [logNameFor] の名前を診断ログ（MediaControlLog・左端ボタンログ）にそのまま記録する。
 */
enum class PlayerModeRoute {
    /** PlaybackState.customActions のトグル用アクションを引数なしで送る（Apple Music など）。 */
    CUSTOM_ACTION_TOGGLE,

    /** MediaStyle 通知の「シャッフル」「リピート」ボタンの PendingIntent を押す。 */
    NOTIFICATION_INTENT,

    /** 従来の android.support.v4.media.session.action.SET_SHUFFLE_MODE / SET_REPEAT_MODE。 */
    COMPAT_SET_MODE;

    /** 診断ログに書くルート名（customAction / notificationIntent / compatSetShuffleMode・compatSetRepeatMode）。 */
    fun logNameFor(kind: PlayerModeKind): String = when (this) {
        CUSTOM_ACTION_TOGGLE -> "customAction"
        NOTIFICATION_INTENT -> "notificationIntent"
        COMPAT_SET_MODE -> when (kind) {
            PlayerModeKind.SHUFFLE -> "compatSetShuffleMode"
            PlayerModeKind.REPEAT -> "compatSetRepeatMode"
        }
    }
}

/** v2.5.20 → v2.5.21: [MediaModeControl.planPlayerModeSend] の結果。 */
data class PlayerModePlan(
    val route: PlayerModeRoute,
    /** [PlayerModeRoute.CUSTOM_ACTION_TOGGLE] のとき、送る customActions の位置。 */
    val customActionIndex: Int? = null,
    /** 前のルートが例外になったときだけ順に試すフォールバック（先頭から順）。 */
    val fallbackRoutes: List<PlayerModeRoute> = emptyList()
) {
    /** 実際に試す順番（先頭が第1優先・重複なし）。 */
    val routesInOrder: List<PlayerModeRoute>
        get() = (listOf(route) + fallbackRoutes).distinct()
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
