package com.umeonigiri.chargescreensaver.data

/**
 * 更新通知の重複抑止と本文の整形（v2.5.5）。Android に依存しない純粋なルールだけを置く。
 */
object UpdateNotificationPolicy {

    /** 更新通知専用の通知チャンネル。 */
    const val CHANNEL_ID = "updates"
    const val CHANNEL_NAME = "アプリの更新"
    const val NOTIFICATION_ID = 5501

    /** 通知タップで MainActivity を開き、更新ダイアログまで進めるための Intent 付帯情報。 */
    const val ACTION_OPEN_UPDATE = "com.umeonigiri.chargescreensaver.action.OPEN_UPDATE"
    const val EXTRA_OPEN_UPDATE = "com.umeonigiri.chargescreensaver.extra.OPEN_UPDATE"

    /** 変更点が空のときに本文へ出す文言。 */
    const val BODY_FALLBACK = "タップして更新"
    const val BODY_MAX_CHARS = 80

    /** v2.5.11: 診断画面の「通知テスト」で出す通知のタイトルと本文（同じ `updates` チャンネル）。 */
    const val TEST_TITLE = "通知テスト（ChargeClock Dev）"
    const val TEST_BODY = "この通知が見えていれば、ChargeClock Dev の通知は OS 側で届いています。"

    /** 通知タイトル（例: `ChargeClock Dev v2.5.6 が利用可能です`）。 */
    fun title(versionName: String): String = "ChargeClock Dev v$versionName が利用可能です"

    /**
     * 同じ版（またはそれより古い版）は二度通知しない。まだ知らせていない、より新しい版のときだけ true。
     *
     *  - 通知済みの版が無ければ true。
     *  - 両方に versionCode があれば数値で比較（違う値ならその大小で決める）。
     *  - versionCode が無い・同じなら版名の比較で決める（[VersionOrder]）。
     */
    fun shouldNotify(
        remote: UpdateInfo,
        notifiedVersionCode: Int?,
        notifiedVersionName: String?
    ): Boolean {
        if (notifiedVersionCode == null && notifiedVersionName.isNullOrBlank()) return true
        val remoteCode = remote.versionCode
        if (notifiedVersionCode != null && remoteCode != null && remoteCode != notifiedVersionCode) {
            return remoteCode > notifiedVersionCode
        }
        if (notifiedVersionName.isNullOrBlank()) return true
        return VersionOrder.compare(remote.versionName, notifiedVersionName) > 0
    }

    /**
     * 通知の本文。releaseNotes の先頭の1行（空行は飛ばす）を使い、無ければ [fallback]。
     * 長すぎる行は [BODY_MAX_CHARS] 文字に収めて末尾を `…` にする。
     */
    fun body(releaseNotes: String, fallback: String = BODY_FALLBACK): String {
        val line = releaseNotes.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() }
            ?: return fallback
        return if (line.length > BODY_MAX_CHARS) {
            line.take(BODY_MAX_CHARS - 1).trimEnd() + "…"
        } else {
            line
        }
    }
}
