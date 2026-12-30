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
     * v2.5.22: [iconId] が `CustomAction.icon` のリソースID、[iconName] がそのリソース名
     * （`getResourceEntryName` で解決。解決できなければ空）。
     */
    data class ModeActionEntry(
        val action: String,
        val name: String,
        val iconId: Int = 0,
        val iconName: String = ""
    )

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

    // ---- v2.5.22: 実状態（customAction の icon）からの判定 --------------------------------

    /**
     * v2.5.22: Apple Music のパッケージ名。
     * 実機診断（v2.5.21）で分かった既知アイコンIDのフォールバックは、このアプリにだけ当てる。
     */
    const val APPLE_MUSIC_PACKAGE = "com.apple.android.music"

    /**
     * v2.5.22: リソース名を解決できないときだけ使う Apple Music の既知アイコンID。
     *
     * 2026-12-30 の実機診断＋本人確認で確定した対応：
     *  - [APPLE_KNOWN_SHUFFLE_ON_ICON_ID] = Apple Music 本体 ON（シャッフル中）
     *  - [APPLE_KNOWN_SHUFFLE_OFF_ICON_ID] = Apple Music 本体 OFF
     *
     * アプリのアップデートでIDがズレる可能性があるため、**リソース名の判定を最優先**にし、
     * リソース名が取れない・判別語に当たらないときの安全なフォールバックとしてだけ使う。
     */
    const val APPLE_KNOWN_SHUFFLE_ON_ICON_ID: Int = 0x7F0806F0
    const val APPLE_KNOWN_SHUFFLE_OFF_ICON_ID: Int = 0x7F0806EF

    /** リソース名をトークン（英数字の連なり）へ分ける。Android のリソース名は `a-z0-9_` のみ。 */
    private fun iconNameTokens(iconName: String): List<String> =
        iconName.trim().lowercase(Locale.US)
            .split(Regex("[^a-z0-9]+"))
            .filter { it.isNotEmpty() }

    /** アイコン名の「オン」を表す語（トークン単位・例: shuffle_on / shuffle_active）。 */
    private val ON_ICON_TOKENS = setOf(
        "on", "active", "activated", "selected", "enabled", "true", "checked"
    )

    /** アイコン名の「オフ」を表す語（トークン単位・例: shuffle_off / shuffle_disabled）。 */
    private val OFF_ICON_TOKENS = setOf(
        "off", "inactive", "deactivated", "unselected", "disabled", "false", "unchecked", "normal", "none"
    )

    /** リピート「1曲」を表す語（トークン単位・例: repeat_one）。 */
    private val REPEAT_ONE_TOKENS = setOf("one", "1", "single")

    /** リピート「全曲（オン）」を表す語（トークン単位・例: repeat_all / repeat_on）。 */
    private val REPEAT_ALL_TOKENS = setOf(
        "all", "on", "active", "activated", "selected", "enabled", "true", "checked"
    )

    /**
     * v2.5.22: シャッフルのアイコンリソース名から実状態（ON / OFF）を判定する。
     *
     * 例: `shuffle_on` → ON、`shuffle_off` → OFF、`ic_media_shuffle_active` → ON、
     * `shuffle_disabled` → OFF。`shuffle` を含まない名前・状態を表す語が無い名前
     * （`ic_shuffle` だけ等）・オンとオフの両方の語を含む名前は UNKNOWN。
     */
    fun shuffleStateFromIconName(iconName: String): ShuffleActualState {
        val lower = iconName.trim().lowercase(Locale.US)
        if (lower.isEmpty() || !lower.contains("shuffle")) return ShuffleActualState.UNKNOWN
        val tokens = iconNameTokens(lower)
        val on = tokens.any { it in ON_ICON_TOKENS }
        val off = tokens.any { it in OFF_ICON_TOKENS }
        return when {
            on && !off -> ShuffleActualState.ON
            off && !on -> ShuffleActualState.OFF
            else -> ShuffleActualState.UNKNOWN
        }
    }

    /**
     * v2.5.22: リピートのアイコンリソース名から実状態（OFF / ALL / ONE）を判定する。
     *
     * 例: `repeat_off` → OFF、`repeat_all` → ALL、`repeat_one` → ONE、`loop_one` → ONE、
     * `repeat_on` → ALL、`repeat_one_on` → ONE。`repeat` / `loop` を含まない名前・
     * 状態を表す語が無い名前（`ic_repeat` だけ等）は UNKNOWN。
     */
    fun repeatStateFromIconName(iconName: String): RepeatActualState {
        val lower = iconName.trim().lowercase(Locale.US)
        if (lower.isEmpty() || (!lower.contains("repeat") && !lower.contains("loop"))) {
            return RepeatActualState.UNKNOWN
        }
        val tokens = iconNameTokens(lower)
        val off = tokens.any { it in OFF_ICON_TOKENS }
        val one = tokens.any { it in REPEAT_ONE_TOKENS }
        val all = tokens.any { it in REPEAT_ALL_TOKENS }
        return when {
            off -> RepeatActualState.OFF
            one -> RepeatActualState.ONE
            all -> RepeatActualState.ALL
            else -> RepeatActualState.UNKNOWN
        }
    }

    /** アイコンIDを診断表示用の16進数（`0x7F0806EF` 形式・大文字）にする。 */
    fun iconIdHex(iconId: Int): String = "0x" + iconId.toLong().toString(16).uppercase(Locale.US)

    /** v2.5.22: シャッフルの実状態判定の結果と根拠。 */
    data class ShuffleVerdict(
        val state: ShuffleActualState = ShuffleActualState.UNKNOWN,
        val evidence: String = ""
    )

    /** v2.5.22: リピートの実状態判定の結果と根拠。 */
    data class RepeatVerdict(
        val state: RepeatActualState = RepeatActualState.UNKNOWN,
        val evidence: String = ""
    )

    /** 判定できなかったときの根拠（どの customAction の icon を見たか）。 */
    private fun unknownIconEvidence(entry: ModeActionEntry): String = buildList {
        if (entry.iconId != 0) add("icon=${iconIdHex(entry.iconId)}")
        if (entry.iconName.isNotBlank()) add("name=${entry.iconName}")
    }.joinToString(", ").ifEmpty { "icon 未設定" }

    /**
     * v2.5.22: PlaybackState.customActions の一覧から、シャッフルの実状態を判定する。
     *
     * 1. シャッフル用の customAction の `icon` リソース名を最優先で判定する。
     * 2. リソース名で判定できない・取れないときだけ、Apple Music の既知アイコンID
     *    （[APPLE_KNOWN_SHUFFLE_ON_ICON_ID] / [APPLE_KNOWN_SHUFFLE_OFF_ICON_ID]）を見る。
     * 3. どちらも当てはまらなければ UNKNOWN（他アプリは仮トグルへフォールバック）。
     */
    fun resolveShuffleState(
        entries: List<ModeActionEntry>,
        packageName: String = ""
    ): ShuffleVerdict {
        val index = findShuffleActionIndex(entries)
            ?: return ShuffleVerdict(ShuffleActualState.UNKNOWN, "対象の customAction なし")
        val entry = entries[index]
        val fromName = shuffleStateFromIconName(entry.iconName)
        if (fromName != ShuffleActualState.UNKNOWN) {
            return ShuffleVerdict(fromName, "リソース名 ${entry.iconName}")
        }
        if (packageName.equals(APPLE_MUSIC_PACKAGE, ignoreCase = true)) {
            when (entry.iconId) {
                APPLE_KNOWN_SHUFFLE_ON_ICON_ID -> return ShuffleVerdict(
                    ShuffleActualState.ON,
                    "Apple Music 既知ID ${iconIdHex(entry.iconId)}（リソース名では判定できず）"
                )
                APPLE_KNOWN_SHUFFLE_OFF_ICON_ID -> return ShuffleVerdict(
                    ShuffleActualState.OFF,
                    "Apple Music 既知ID ${iconIdHex(entry.iconId)}（リソース名では判定できず）"
                )
            }
        }
        return ShuffleVerdict(
            ShuffleActualState.UNKNOWN,
            "判定できるアイコン名・既知IDではない（${unknownIconEvidence(entry)}）"
        )
    }

    /**
     * v2.5.22: PlaybackState.customActions の一覧から、リピートの実状態を判定する。
     * シャッフルと同じくリソース名の判定を最優先する（リピートの既知IDは未確認のため持たない）。
     */
    fun resolveRepeatState(
        entries: List<ModeActionEntry>,
        packageName: String = ""
    ): RepeatVerdict {
        val index = findRepeatActionIndex(entries)
            ?: return RepeatVerdict(RepeatActualState.UNKNOWN, "対象の customAction なし")
        val entry = entries[index]
        val fromName = repeatStateFromIconName(entry.iconName)
        if (fromName != RepeatActualState.UNKNOWN) {
            return RepeatVerdict(fromName, "リソース名 ${entry.iconName}")
        }
        return RepeatVerdict(
            RepeatActualState.UNKNOWN,
            "判定できるアイコン名ではない（${unknownIconEvidence(entry)}）"
        )
    }

    /** 診断・ログ用のシャッフル実状態のラベル（ON / OFF / 不明）。 */
    fun shuffleActualLabel(state: ShuffleActualState): String = when (state) {
        ShuffleActualState.ON -> "ON"
        ShuffleActualState.OFF -> "OFF"
        ShuffleActualState.UNKNOWN -> "不明"
    }

    /** 診断・ログ用のリピート実状態のラベル（OFF / ALL / ONE / 不明）。 */
    fun repeatActualLabel(state: RepeatActualState): String = when (state) {
        RepeatActualState.ALL -> "ALL"
        RepeatActualState.ONE -> "ONE"
        RepeatActualState.OFF -> "OFF"
        RepeatActualState.UNKNOWN -> "不明"
    }
}

/** v2.5.22: リソース名・既知IDから判定したシャッフルの実状態。 */
enum class ShuffleActualState { UNKNOWN, OFF, ON }

/** v2.5.22: リソース名から判定したリピートの実状態。 */
enum class RepeatActualState { UNKNOWN, OFF, ALL, ONE }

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
 * v2.5.18 → v2.5.22: 再生中アプリのシャッフル・リピートの状態（画面表示用）。
 *
 * v2.5.22 からは、再生中アプリの `PlaybackState.customActions` の `icon`（リソース名優先・
 * Apple Music は既知IDも）から判定した**実状態**（[shuffleActual] / [repeatActual]）を持ち、
 * 画面の左端ボタンの表示（[shuffleEnabled] / [repeatMode]）は実状態を優先する。
 * 実状態が UNKNOWN のアプリでは、従来どおり最後に送った値（仮トグル）を表示する。
 */
data class PlayerModeState(
    val packageName: String = "",
    /** 画面表示用のシャッフル状態（実状態が分かればそれ、UNKNOWN なら仮トグル）。 */
    val shuffleEnabled: Boolean = false,
    /** 画面表示用のリピート状態（実状態が分かればそれ、UNKNOWN なら仮トグル）。 */
    val repeatMode: Int = MediaModeControl.REPEAT_MODE_NONE,
    /** v2.5.22: 判定した実状態（UNKNOWN なら仮トグルに従う）。 */
    val shuffleActual: ShuffleActualState = ShuffleActualState.UNKNOWN,
    val repeatActual: RepeatActualState = RepeatActualState.UNKNOWN,
    /** v2.5.22: 判定の根拠（診断・ログ用）。 */
    val shuffleEvidence: String = "",
    val repeatEvidence: String = ""
) {
    /** 表示中の曲のアプリ [pkg] に対する状態を取り出す（別のアプリなら初期値）。 */
    fun forPackage(pkg: String): PlayerModeState =
        if (pkg.isNotEmpty() && pkg == packageName) this else PlayerModeState(packageName = pkg)

    /** v2.5.22: シャッフルの実状態が分かっているか。 */
    val shuffleIsActual: Boolean get() = shuffleActual != ShuffleActualState.UNKNOWN

    /** v2.5.22: リピートの実状態が分かっているか。 */
    val repeatIsActual: Boolean get() = repeatActual != RepeatActualState.UNKNOWN
}
