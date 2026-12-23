package com.umeonigiri.chargescreensaver.notifications

/**
 * 同じ通知が短時間に何度も届いたときに暴れないための重複判定。
 * 通知の更新（同じ会話の再投稿）は本文が変われば別物として通す。
 */
class NotificationDeduplicator(
    private val windowMs: Long = 4_000L,
    private val maxEntries: Int = 32
) {
    private val seenAt = LinkedHashMap<String, Long>()

    @Synchronized
    fun shouldAccept(fingerprint: String, nowMs: Long): Boolean {
        prune(nowMs)
        val last = seenAt[fingerprint]
        if (last != null && nowMs - last < windowMs) return false
        seenAt[fingerprint] = nowMs
        trim()
        return true
    }

    @Synchronized
    fun clear() {
        seenAt.clear()
    }

    private fun prune(nowMs: Long) {
        val iterator = seenAt.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (nowMs - entry.value >= windowMs) iterator.remove()
        }
    }

    private fun trim() {
        while (seenAt.size > maxEntries) {
            val oldest = seenAt.keys.firstOrNull() ?: break
            seenAt.remove(oldest)
        }
    }

    companion object {
        /**
         * 重複判定のキー。
         * v1.4.0: 通知キーも含める。同じ本文を続けて別の通知として送ってくるメッセージ（別メッセージ）を
         * 落とさず、同じ通知の再投稿（同じキー）だけを間引く。
         */
        fun fingerprint(event: IncomingNotification, sender: String, body: String): String =
            "${event.packageName}|${event.key}|$sender|$body"
    }
}
