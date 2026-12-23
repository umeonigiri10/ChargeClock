package com.umeonigiri.chargescreensaver.notifications

/**
 * NotificationListenerService が受け取った通知から、判定に必要な値だけを取り出したもの。
 * Android の型を持たないので、フィルタや整形のロジックをそのままテストできる。
 *
 * v1.0.16: 「計測中」のライブ通知（Studyplus の勉強タイマー、タイマー、配達・ナビの進捗など）を
 * 見分けられるように、クロノメーターと進捗バーの情報も持つ。
 */
data class IncomingNotification(
    val packageName: String,
    val key: String = "",
    val title: String = "",
    val conversationTitle: String = "",
    val subText: String = "",
    val text: String = "",
    val bigText: String = "",
    val textLines: List<String> = emptyList(),
    val flags: Int = 0,
    val category: String? = null,
    val isOngoing: Boolean = false,
    val isClearable: Boolean = true,
    val postedAtMs: Long = 0L,
    /** `Notification.EXTRA_SHOW_CHRONOMETER`（タイマー表示） */
    val showChronometer: Boolean = false,
    /** `SystemClock.elapsedRealtime()` 基準へ正規化したクロノメーターの開始時刻 */
    val chronometerBaseElapsedMs: Long? = null,
    /** `Notification.EXTRA_CHRONOMETER_COUNT_DOWN`（残り時間を数える） */
    val chronometerCountDown: Boolean = false,
    /** `Notification.EXTRA_PROGRESS`（不明なら -1） */
    val progress: Int = -1,
    /** `Notification.EXTRA_PROGRESS_MAX`（0 以下ならプログレスバー無し） */
    val progressMax: Int = 0,
    /**
     * MessagingStyle の通知か（`Notification.template` や `EXTRA_MESSAGING_PERSON` から判定）。v1.4.0
     * category を付けないアプリでも、会話のメッセージなら同じ相手でまとめられるようにする。
     */
    val isMessagingStyle: Boolean = false
) {
    /**
     * タイマー・勉強時間らしい文字列（`00:25:30` や `25:30`）を含むか。
     * Studyplus のように、クロノメーターを使わず本文を毎秒書き換えるタイマーも拾うため。
     */
    val looksLikeTimer: Boolean
        get() = TIMER_PATTERN.containsMatchIn(title) ||
            TIMER_PATTERN.containsMatchIn(text) ||
            TIMER_PATTERN.containsMatchIn(bigText) ||
            TIMER_PATTERN.containsMatchIn(subText) ||
            textLines.any { TIMER_PATTERN.containsMatchIn(it) }

    /**
     * 計測中・進行中の「ライブ通知」か。
     * 常駐（ongoing）・クロノメーター・プログレスバー・時間表示のどれかがあればライブ扱い。
     * ライブ通知は「今の状態」を表すので、古い投稿でも表示し、消えたらカードも閉じる。
     */
    val isLive: Boolean
        get() = isOngoing ||
            (flags and (NotificationFlags.ONGOING_EVENT or NotificationFlags.FOREGROUND_SERVICE)) != 0 ||
            showChronometer || chronometerBaseElapsedMs != null || progressMax > 0 ||
            looksLikeTimer

    companion object {
        /** `25:30` / `1:05:12` のような時間表記。 */
        private val TIMER_PATTERN = Regex("""\d{1,3}:\d{2}""")
    }
}

/** android.app.Notification のフラグ値（Android 非依存で扱うための写し）。 */
object NotificationFlags {
    const val ONGOING_EVENT = 0x00000002
    const val FOREGROUND_SERVICE = 0x00000040
    const val GROUP_SUMMARY = 0x00000200
    const val AUTO_GROUP_SUMMARY = 0x00000400
}

enum class NotificationRejectReason {
    APP_NOT_SELECTED,
    NOTIFICATIONS_DISABLED,
    GROUP_SUMMARY,
    ONGOING,
    NOISE_CATEGORY,
    EMPTY_CONTENT,
    STALE,
    FORMAT_FAILED
}
