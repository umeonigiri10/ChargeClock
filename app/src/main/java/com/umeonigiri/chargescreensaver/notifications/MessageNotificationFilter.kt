package com.umeonigiri.chargescreensaver.notifications

/**
 * 通知を充電画面に出してよいかどうかの判定。
 * Notification の flags / category / 本文などの「値」だけを見るので、ユニットテストできる。
 *
 * v1.0.16: 「計測中」のライブ通知（Studyplus の勉強タイマー、タイマー、配達・ナビの進捗など）を
 * 選んだアプリなら表示できるようにした。ライブ通知は
 * - 常駐・進行中（isOngoing）でも弾かない
 * - 古い投稿でも出す（タイマーは何十分前から動いているのが普通）
 * - 消えたらカードも閉じる（[com.umeonigiri.chargescreensaver.service.MediaNotificationListenerService] 側）
 * 一方で、システムの純粋な常駐通知（OS・SystemUI のもの）は今までどおり出さない。
 */
object MessageNotificationFilter {
    /** これより古い通知（画面が開く前に届いたもの）は出さない。ライブ通知には適用しない。 */
    const val MAX_AGE_MS = 60_000L

    /** Studyplus（勉強記録アプリ）。勉強時間の計測中通知を出すために名前で識別する。 */
    const val STUDYPLUS_PACKAGE = "jp.studyplus.android.app"

    /**
     * アプリ一覧で選んでいなくても、ライブ通知だけは表示するアプリ。
     * 勉強時間のように「今の状態」を見たいだけで、本文の秘匿性が低いものに限る。
     */
    val alwaysAllowedLivePackages: Set<String> = setOf(STUDYPLUS_PACKAGE)

    /**
     * ノイズとして捨てる category（ライブ通知ではない通常通知にだけ適用する）。
     * 通話・アップロード進捗・ナビ・アラーム・サービス常駐など、メッセージではない通知。
     */
    private val noisyCategories = setOf(
        "call",
        "transport",
        "progress",
        "service",
        "alarm",
        "event",
        "reminder",
        "navigation",
        "sys",
        "error",
        "recommendation"
    )

    /** OS・システム UI の常駐通知はライブでも出さない。 */
    private val systemPackages = setOf(
        "android",
        "com.android.systemui",
        "com.android.shell"
    )

    /**
     * 表示しない理由を返す。表示してよければ null。
     */
    fun rejectReason(
        event: IncomingNotification,
        preferences: NotificationPreferences,
        nowMs: Long,
        maxAgeMs: Long = MAX_AGE_MS
    ): NotificationRejectReason? {
        if (!preferences.enabled) return NotificationRejectReason.NOTIFICATIONS_DISABLED

        val live = event.isLive
        val selected = preferences.isPackageSelected(event.packageName)
        if (!selected && !(live && isAlwaysAllowedLive(event.packageName))) {
            return NotificationRejectReason.APP_NOT_SELECTED
        }
        if (isGroupSummary(event)) return NotificationRejectReason.GROUP_SUMMARY
        if (isResidentNoise(event)) return NotificationRejectReason.NOISE_CATEGORY

        if (live) {
            // 計測中・進行中の通知は「今の状態」なので、投稿が古くても表示する。
            // タイマーは本文が空でクロノメーターだけ、ということもある。
            if (hasNoContent(event) && !hasLiveVisual(event)) {
                return NotificationRejectReason.EMPTY_CONTENT
            }
            return null
        }

        if (isOngoing(event)) return NotificationRejectReason.ONGOING
        if (isNoiseCategory(event.category)) return NotificationRejectReason.NOISE_CATEGORY
        if (hasNoContent(event)) return NotificationRejectReason.EMPTY_CONTENT
        if (isStale(event, nowMs, maxAgeMs)) return NotificationRejectReason.STALE
        return null
    }

    fun shouldDisplay(
        event: IncomingNotification,
        preferences: NotificationPreferences,
        nowMs: Long,
        maxAgeMs: Long = MAX_AGE_MS
    ): Boolean = rejectReason(event, preferences, nowMs, maxAgeMs) == null

    /** ライブ通知（計測中・進行中）か。 */
    fun isLive(event: IncomingNotification): Boolean = event.isLive

    /** 選択していなくてもライブ通知を出してよいアプリか。 */
    fun isAlwaysAllowedLive(packageName: String?): Boolean =
        !packageName.isNullOrBlank() && alwaysAllowedLivePackages.contains(packageName)

    fun isGroupSummary(event: IncomingNotification): Boolean {
        val grouped = event.flags and NotificationFlags.GROUP_SUMMARY != 0 ||
            event.flags and NotificationFlags.AUTO_GROUP_SUMMARY != 0
        return grouped
    }

    fun isOngoing(event: IncomingNotification): Boolean {
        val flagged = event.flags and NotificationFlags.ONGOING_EVENT != 0 ||
            event.flags and NotificationFlags.FOREGROUND_SERVICE != 0
        return flagged || event.isOngoing
    }

    /**
     * OS・SystemUI の常駐通知、または「実行中」だけを伝える常駐サービス通知。
     * タイマー（クロノメーター・時間表示）や進捗のあるものはライブとして残す。
     */
    fun isResidentNoise(event: IncomingNotification): Boolean {
        val packageName = event.packageName
        if (packageName in systemPackages) return true
        val category = event.category?.trim()?.lowercase()
        if (event.isOngoing && category == "sys") return true
        return event.isOngoing &&
            !hasLiveVisual(event) &&
            !event.looksLikeTimer &&
            category == "service"
    }

    /** クロノメーターや進捗など、本文以外に見せられる「ライブ感」があるか。 */
    fun hasLiveVisual(event: IncomingNotification): Boolean =
        event.showChronometer || event.chronometerBaseElapsedMs != null || event.progressMax > 0

    fun isNoiseCategory(category: String?): Boolean {
        val normalized = category?.trim()?.lowercase() ?: return false
        return normalized in noisyCategories
    }

    fun hasNoContent(event: IncomingNotification): Boolean {
        return event.title.isBlank() &&
            event.conversationTitle.isBlank() &&
            event.subText.isBlank() &&
            event.text.isBlank() &&
            event.bigText.isBlank() &&
            event.textLines.all { it.isBlank() }
    }

    fun isStale(event: IncomingNotification, nowMs: Long, maxAgeMs: Long = MAX_AGE_MS): Boolean {
        if (event.postedAtMs <= 0L) return false
        return nowMs - event.postedAtMs > maxAgeMs
    }
}
