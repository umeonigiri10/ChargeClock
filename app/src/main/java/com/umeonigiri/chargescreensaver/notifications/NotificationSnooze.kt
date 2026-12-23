package com.umeonigiri.chargescreensaver.notifications

/**
 * 右スワイプで「保留」した通知を、いつ表に戻すかの判定（v1.4.0）。
 *
 * 保留した通知は画面から隠すだけで捨てない。ユーザーがしばらく画面を触らなかったら
 * （通知のスワイプ・メディア操作・どこかのタップなど、どの操作でも「触った」とみなす）
 * 自動で表に戻す。
 *
 * 戻す時刻は「保留した時刻」と「最後に触った時刻」の遅い方から [idleMs] 後。
 * 触るたびに最後の操作時刻が進むので、操作している間は戻らない。
 * Android の型を持たないので、そのままユニットテストできる。
 */
object NotificationSnooze {

    /** 無操作が続いたら戻すまでの時間。 */
    const val DEFAULT_IDLE_MS = 35_000L

    /** 保留した通知を戻す時刻になったか。 */
    fun isDue(
        heldAtMs: Long,
        lastInteractionMs: Long,
        nowMs: Long,
        idleMs: Long = DEFAULT_IDLE_MS
    ): Boolean {
        val base = maxOf(heldAtMs, lastInteractionMs)
        return nowMs - base >= idleMs
    }

    /** 戻すまであと何ミリ秒か（0 以下なら戻す時刻）。 */
    fun remainingMs(
        heldAtMs: Long,
        lastInteractionMs: Long,
        nowMs: Long,
        idleMs: Long = DEFAULT_IDLE_MS
    ): Long = (idleMs - (nowMs - maxOf(heldAtMs, lastInteractionMs))).coerceAtLeast(0L)
}
