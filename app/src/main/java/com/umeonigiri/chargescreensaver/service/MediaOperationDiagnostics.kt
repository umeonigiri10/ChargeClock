package com.umeonigiri.chargescreensaver.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * v2.5.19: 「メディア操作（シャッフル・リピート）診断」のための記録。
 *
 * 依頼：「v2.5.18 で実装したプレーヤー左端のシャッフル／リピート、多分効いてない / Android標準の
 * プレーヤー経由とかは？」「とりあえずやってみて（診断画面にいま再生中のアプリが公開してる
 * PlaybackState の対応アクション＆カスタムアクション一覧を表示）」。
 *
 * 再生中アプリが Android の `MediaSession` を通じて公開している情報のうち、
 * シャッフル・リピートが効くかどうかの切り分けに要るものだけを集めて表示する：
 *  - パッケージ名・再生状態・`PlaybackState.actions` のビット（16進数＋名前）
 *  - `PlaybackState.customActions`（action 文字列・name・extras のキー）
 *  - 生の `android.media.session.MediaController` から見える extras のキー
 *    （名前に shuffle / repeat を含むものは値も短く）
 *  - 通知（MediaStyle）のアクション（title・actionIntent の有無）
 *  - プレーヤー左端ボタンを押したときの直近ログ（送ったアクション名・成否・例外）
 *
 * 画面表示とそのまま貼り付けられるテキスト（「内容をコピー」）の両方で同じ内容を使う。
 * Android の型を持たない純粋なデータと文字列化だけにして、軽量ユニットテストで確かめられるようにする。
 */
object MediaOperationDiagnostics {

    /** 左端ボタンのログの保持件数（新しい順）。 */
    const val MAX_LOG_ENTRIES = 12

    /** 通知アクションの記録を残すパッケージ数の上限。 */
    private const val MAX_NOTIFICATION_PACKAGES = 4

    /** `PlaybackState.CustomAction` 1件分。 */
    data class CustomActionRow(
        val action: String,
        val name: String,
        val extrasKeys: List<String>,
        /** v2.5.21: `CustomAction.icon` のリソースID（0 は未設定）。ON/OFFでアイコンが差し替わるアプリの手がかり。 */
        val iconId: Int = 0,
        /** v2.5.22: `CustomAction.icon` のリソース名（`getResourceEntryName` で解決。できなければ空）。 */
        val iconName: String = ""
    )

    /**
     * v2.5.21: 通知（MediaStyle）から控えているシャッフル／リピートの `PendingIntent` の状態。
     * [shuffleKind] / [repeatKind] は控えがあれば種別（Broadcast / Service / ForegroundService /
     * Activity / 不明）、無ければ null。取得時刻は控えた PendingIntent を最初に覚えた時刻（epoch ms）。
     */
    data class ModeIntentStatus(
        val packageName: String,
        val shuffleKind: String? = null,
        val repeatKind: String? = null,
        val shuffleCapturedAtMs: Long = 0L,
        val repeatCapturedAtMs: Long = 0L
    )

    /** 通知アクション 1件分。 */
    data class NotificationActionRow(
        val title: String,
        val hasActionIntent: Boolean,
        /** v2.5.22: 通知アクションの `icon` のリソースID（0 は未設定）。 */
        val iconId: Int = 0,
        /** v2.5.22: 通知アクションの `icon` のリソース名（解決できなければ空）。 */
        val iconName: String = ""
    )

    /** MediaStyle 通知 1件分のアクション一覧。 */
    data class NotificationRow(
        val packageName: String,
        val actions: List<NotificationActionRow>
    )

    /** メディアセッション 1件分の診断内容。 */
    data class SessionRow(
        val packageName: String,
        /** `PlaybackState.state`。読めなかったときは -1。 */
        val stateCode: Int,
        /** `PlaybackState.actions` のビット列。 */
        val actions: Long,
        val customActions: List<CustomActionRow>,
        val controllerExtrasKeys: List<String>,
        val playbackExtrasKeys: List<String>,
        /** controller.extras / PlaybackState.extras のうち、名前に shuffle / repeat を含むキーと値。 */
        val shuffleRepeatExtras: List<String>,
        val fromToken: Boolean,
        val isActive: Boolean,
        val readError: String? = null,
        /** v2.5.22: customAction の icon から判定したシャッフルの実状態と根拠。 */
        val shuffleVerdict: ShuffleActualState = ShuffleActualState.UNKNOWN,
        val shuffleEvidence: String = "",
        /** v2.5.22: customAction の icon から判定したリピートの実状態と根拠。 */
        val repeatVerdict: RepeatActualState = RepeatActualState.UNKNOWN,
        val repeatEvidence: String = ""
    )

    /** ある時点で取り直したスナップショット。 */
    data class Snapshot(
        val capturedAtText: String = "",
        val activePackage: String = "",
        val sessions: List<SessionRow> = emptyList()
    )

    private val _snapshot = MutableStateFlow(Snapshot())

    /** いま表示しているスナップショット（診断カードが購読する）。 */
    val snapshot: StateFlow<Snapshot> = _snapshot.asStateFlow()

    private val _notifications = MutableStateFlow<List<NotificationRow>>(emptyList())

    /** 通知リスナーが見ている MediaStyle 通知のアクション（パッケージごとに最新）。 */
    val notifications: StateFlow<List<NotificationRow>> = _notifications.asStateFlow()

    private val _leftButtonLog = MutableStateFlow<List<String>>(emptyList())

    /** プレーヤー左端ボタンの直近ログ（新しい順）。 */
    val leftButtonLog: StateFlow<List<String>> = _leftButtonLog.asStateFlow()

    /** 再生中アプリの対応ビットの一覧（`PlaybackStateCompat` と同じ値・ビット0〜22）。 */
    private val ACTION_FLAGS: List<Pair<Long, String>> = listOf(
        (1L shl 0) to "ACTION_STOP",
        (1L shl 1) to "ACTION_PAUSE",
        (1L shl 2) to "ACTION_PLAY",
        (1L shl 3) to "ACTION_REWIND",
        (1L shl 4) to "ACTION_SKIP_TO_PREVIOUS",
        (1L shl 5) to "ACTION_SKIP_TO_NEXT",
        (1L shl 6) to "ACTION_FAST_FORWARD",
        (1L shl 7) to "ACTION_SET_RATING",
        (1L shl 8) to "ACTION_SEEK_TO",
        (1L shl 9) to "ACTION_PLAY_PAUSE",
        (1L shl 10) to "ACTION_PLAY_FROM_MEDIA_ID",
        (1L shl 11) to "ACTION_PLAY_FROM_SEARCH",
        (1L shl 12) to "ACTION_SKIP_TO_QUEUE_ITEM",
        (1L shl 13) to "ACTION_PLAY_FROM_URI",
        (1L shl 14) to "ACTION_PREPARE",
        (1L shl 15) to "ACTION_PREPARE_FROM_MEDIA_ID",
        (1L shl 16) to "ACTION_PREPARE_FROM_SEARCH",
        (1L shl 17) to "ACTION_PREPARE_FROM_URI",
        (1L shl 18) to "ACTION_SET_REPEAT_MODE",
        (1L shl 19) to "ACTION_SET_SHUFFLE_MODE_ENABLED",
        (1L shl 20) to "ACTION_SET_CAPTIONING_ENABLED",
        (1L shl 21) to "ACTION_SET_SHUFFLE_MODE",
        (1L shl 22) to "ACTION_SET_PLAYBACK_SPEED"
    )

    private val KNOWN_ACTIONS_MASK: Long = ACTION_FLAGS.fold(0L) { acc, (bit, _) -> acc or bit }

    /** スナップショットを差し替える（[MediaSessionHolder] が取り直したときに呼ぶ）。 */
    fun updateSnapshot(value: Snapshot) {
        _snapshot.value = value
    }

    /** 通知リスナーが MediaStyle 通知のアクションを控える（同じパッケージは上書き）。 */
    fun rememberNotification(packageName: String, actions: List<NotificationActionRow>) {
        if (packageName.isEmpty()) return
        val updated = _notifications.value.filterNot { it.packageName == packageName } +
            NotificationRow(packageName = packageName, actions = actions)
        _notifications.value = updated.takeLast(MAX_NOTIFICATION_PACKAGES)
    }

    /** プレーヤー左端ボタンの押下ログを1件足す（新しい順・最大 [MAX_LOG_ENTRIES] 件）。 */
    fun recordLeftButton(line: String) {
        _leftButtonLog.value = (listOf(line) + _leftButtonLog.value).take(MAX_LOG_ENTRIES)
    }

    /** 左端ボタンのログを消す。 */
    fun clearLeftButtonLog() {
        _leftButtonLog.value = emptyList()
    }

    /** 通知アクションの記録を消す。 */
    fun clearNotifications() {
        _notifications.value = emptyList()
    }

    /** セッションの `actions` のうち、宣言されているビットの名前（ビットの若い順）。 */
    fun actionFlagNames(actions: Long): List<String> =
        ACTION_FLAGS.filter { (bit, _) -> (actions and bit) != 0L }.map { it.second }

    /** 知っているビット（0〜22）の外にあるビット。0 なら未定義ビットなし。 */
    fun unknownActionBits(actions: Long): Long = actions and KNOWN_ACTIONS_MASK.inv()

    /** `PlaybackState.state` を、定数名つきの日本語にする。 */
    fun stateName(stateCode: Int): String = when (stateCode) {
        0 -> "STATE_NONE（なし）"
        1 -> "STATE_STOPPED（停止）"
        2 -> "STATE_PAUSED（一時停止）"
        3 -> "STATE_PLAYING（再生中）"
        4 -> "STATE_FAST_FORWARDING（早送り中）"
        5 -> "STATE_REWINDING（巻き戻し中）"
        6 -> "STATE_BUFFERING（読み込み中）"
        7 -> "STATE_ERROR（エラー）"
        8 -> "STATE_CONNECTING（接続中）"
        9 -> "STATE_SKIPPING_TO_PREVIOUS（前へ移動中）"
        10 -> "STATE_SKIPPING_TO_NEXT（次へ移動中）"
        11 -> "STATE_SKIPPING_TO_QUEUE_ITEM（曲へ移動中）"
        -1 -> "読めず"
        else -> "不明（$stateCode）"
    }

    /** `actions` のビット列を 16進数で表す。 */
    fun hexActions(actions: Long): String = "0x" + actions.toString(16).uppercase(Locale.US)

    /**
     * 画面のカードに出す1セッション分の行（テキスト表示用）。
     * 「内容をコピー」でそのまま貼り付けられるテキストと同じ組み立てを使う。
     */
    fun sessionReportLines(row: SessionRow): List<String> = buildList {
        add(
            "■ セッション: ${row.packageName.ifBlank { "（パッケージ不明）" }}" +
                (if (row.isActive) " [アクティブ]" else "") +
                (if (row.fromToken) " [通知由来]" else "")
        )
        if (row.readError != null) add("  読み取りエラー: ${row.readError}")
        add("  状態: ${stateName(row.stateCode)}")
        add("  actions: ${hexActions(row.actions)}")
        val flags = actionFlagNames(row.actions)
        add("  ビット: " + if (flags.isEmpty()) "該当なし" else flags.joinToString("・"))
        val unknown = unknownActionBits(row.actions)
        if (unknown != 0L) add("  未定義ビット: ${hexActions(unknown)}")
        add("  customActions: ${row.customActions.size}件")
        if (row.customActions.isEmpty()) add("    ・なし")
        row.customActions.forEachIndexed { index, action ->
            add("    ・[${index + 1}] action=${action.action.ifBlank { "（空）" }}")
            add("       name=${action.name.ifBlank { "（なし）" }}")
            if (action.iconId != 0) {
                // v2.5.22: リソースIDに加えて、解決できたアイコンリソース名を並べる。
                val namePart = if (action.iconName.isNotBlank()) " (name=${action.iconName})" else ""
                add("       icon=${MediaModeControl.iconIdHex(action.iconId)}$namePart")
            }
            add(
                "       extras=" + if (action.extrasKeys.isEmpty()) {
                    "（なし）"
                } else {
                    action.extrasKeys.joinToString(", ")
                }
            )
        }
        // v2.5.22: アイコンから判定した実状態と根拠を1行ずつ。
        add(
            "  シャッフル実状態判定: ${MediaModeControl.shuffleActualLabel(row.shuffleVerdict)}" +
                if (row.shuffleEvidence.isNotBlank()) "（根拠: ${row.shuffleEvidence}）" else ""
        )
        add(
            "  リピート実状態判定: ${MediaModeControl.repeatActualLabel(row.repeatVerdict)}" +
                if (row.repeatEvidence.isNotBlank()) "（根拠: ${row.repeatEvidence}）" else ""
        )
        add(
            "  MediaController.extras のキー: " +
                if (row.controllerExtrasKeys.isEmpty()) "（なし）" else row.controllerExtrasKeys.joinToString(", ")
        )
        add(
            "  PlaybackState.extras のキー: " +
                if (row.playbackExtrasKeys.isEmpty()) "（なし）" else row.playbackExtrasKeys.joinToString(", ")
        )
        if (row.shuffleRepeatExtras.isEmpty()) {
            add("  shuffle/repeat を含む extras: なし")
        } else {
            add("  shuffle/repeat を含む extras:")
            row.shuffleRepeatExtras.forEach { add("    ・$it") }
        }
    }

    /** 通知アクションの行（テキスト表示用）。 */
    fun notificationReportLines(rows: List<NotificationRow>): List<String> = buildList {
        add("■ 通知（MediaStyle）のアクション: ${rows.size}パッケージ")
        if (rows.isEmpty()) {
            add("  まだ記録がありません（メディア通知が届くと記録されます）")
        }
        rows.forEach { row ->
            add("  ${row.packageName}: ${row.actions.size}件")
            if (row.actions.isEmpty()) add("    ・アクションなし")
            row.actions.forEachIndexed { index, action ->
                // v2.5.22: 通知アクションも icon のリソースIDと解決できたリソース名を並べる。
                val iconPart = if (action.iconId != 0) {
                    " / icon=${MediaModeControl.iconIdHex(action.iconId)}" +
                        if (action.iconName.isNotBlank()) " (name=${action.iconName})" else ""
                } else {
                    ""
                }
                add(
                    "    ・[${index + 1}] title=${action.title.ifBlank { "（タイトルなし）" }} / " +
                        "actionIntent=${if (action.hasActionIntent) "あり" else "なし"}$iconPart"
                )
            }
        }
    }

    /** v2.5.21: 診断の取得時刻（HH:mm:ss）に使う形。0 以下なら「時刻不明」。 */
    fun formatCapturedTime(epochMs: Long): String {
        if (epochMs <= 0L) return "時刻不明"
        return runCatching {
            java.time.Instant.ofEpochMilli(epochMs)
                .atZone(java.time.ZoneId.systemDefault())
                .format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"))
        }.getOrDefault("時刻不明")
    }

    /**
     * v2.5.21: 通知の `PendingIntent` の控え状態の行（テキスト表示用）。
     * 1パッケージを1行（シャッフル＝あり/なし・種別・取得時刻／リピート＝あり/なし・種別・取得時刻）。
     */
    fun notificationIntentReportLines(rows: List<ModeIntentStatus>): List<String> = buildList {
        add("■ 通知 PendingIntent の控え（シャッフル・リピート）: ${rows.size}パッケージ")
        if (rows.isEmpty()) {
            add("  なし（MediaStyle通知に「シャッフル」/「リピート」ボタンが届くと控えます）")
        }
        rows.forEach { row ->
            fun side(kind: String?, atMs: Long): String =
                if (kind == null) "なし" else "あり($kind・${formatCapturedTime(atMs)})"
            add("  ${row.packageName}: シャッフル=${side(row.shuffleKind, row.shuffleCapturedAtMs)} / " +
                "リピート=${side(row.repeatKind, row.repeatCapturedAtMs)}")
        }
    }

    /** 左端ボタンのログの行（テキスト表示用）。 */
    fun leftButtonLogReportLines(entries: List<String>): List<String> = buildList {
        add("■ プレーヤー左端ボタンの直近ログ: ${entries.size}件")
        if (entries.isEmpty()) {
            add("  まだ押されていません")
        } else {
            entries.forEach { add("  ・$it") }
        }
    }

    /** 「内容をコピー」でクリップボードへ入れるテキスト全体。 */
    fun formatReport(
        snapshot: Snapshot,
        notifications: List<NotificationRow>,
        leftButtonLog: List<String>,
        notificationIntents: List<ModeIntentStatus> = emptyList()
    ): String = buildString {
        appendLine("== ChargeClock Dev メディア操作（シャッフル・リピート）診断 ==")
        appendLine("取得時刻: ${snapshot.capturedAtText.ifBlank { "不明" }}")
        appendLine("再生中アプリ: ${snapshot.activePackage.ifBlank { "なし" }}")
        if (snapshot.sessions.isEmpty()) {
            appendLine("セッション: なし")
        } else {
            snapshot.sessions.forEach { row ->
                appendLine()
                sessionReportLines(row).forEach { appendLine(it) }
            }
        }
        appendLine()
        notificationReportLines(notifications).forEach { appendLine(it) }
        appendLine()
        notificationIntentReportLines(notificationIntents).forEach { appendLine(it) }
        appendLine()
        leftButtonLogReportLines(leftButtonLog).forEach { appendLine(it) }
    }.trimEnd()

    /** いまのスナップショット・通知・ログから、コピー用のテキストを組み立てる。 */
    fun report(notificationIntents: List<ModeIntentStatus> = emptyList()): String = formatReport(
        snapshot = _snapshot.value,
        notifications = _notifications.value,
        leftButtonLog = _leftButtonLog.value,
        notificationIntents = notificationIntents
    )
}
