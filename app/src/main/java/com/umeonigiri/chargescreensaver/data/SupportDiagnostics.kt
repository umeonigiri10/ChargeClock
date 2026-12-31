package com.umeonigiri.chargescreensaver.data

import com.umeonigiri.chargescreensaver.service.MediaNotificationActions
import com.umeonigiri.chargescreensaver.service.MediaOperationDiagnostics

/**
 * v1.0.0: お問い合わせのときにコピーできる診断情報。
 *
 * 設定「診断 → メディア操作（シャッフル・リピート）診断」の「内容をコピー」と同じ文字列を使う
 * （組み立ては [MediaOperationDiagnostics.formatReport] に任せる）。
 * 含まれるのは再生中アプリのパッケージ名・対応操作・通知ボタン名・操作ログなどで、
 * 曲名や通知の本文は含まない。
 */
object SupportDiagnostics {

    /** クリップボードへ入れるときのラベル。 */
    const val CLIPBOARD_LABEL = "ChargeClock 診断情報"

    /**
     * 診断テキストを組み立てる（純粋な文字列生成）。
     * いまの記録は呼び出し側が [MediaOperationDiagnostics] から渡す。
     */
    fun buildText(
        snapshot: MediaOperationDiagnostics.Snapshot,
        notifications: List<MediaOperationDiagnostics.NotificationRow>,
        leftButtonLog: List<String>,
        notificationIntents: List<MediaOperationDiagnostics.ModeIntentStatus>
    ): String = MediaOperationDiagnostics.formatReport(
        snapshot = snapshot,
        notifications = notifications,
        leftButtonLog = leftButtonLog,
        notificationIntents = notificationIntents
    )

    /** いまの記録から診断テキストを組み立てる。 */
    fun currentText(): String = buildText(
        snapshot = MediaOperationDiagnostics.snapshot.value,
        notifications = MediaOperationDiagnostics.notifications.value,
        leftButtonLog = MediaOperationDiagnostics.leftButtonLog.value,
        notificationIntents = MediaNotificationActions.modeIntentStatuses()
    )
}
