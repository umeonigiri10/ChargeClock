package com.umeonigiri.chargescreensaver.notifications

/**
 * 通知カードの中に積む 1 件のメッセージ（v1.4.0）。
 *
 * 同じ相手・同じ会話から届いたメッセージを 1 枚のカードにまとめるため、
 * カードは本文 1 つではなく、この [CardMessage] の並びを持つ。
 *
 * [key] は送られてきた通知の `StatusBarNotification.key`。
 * 通知が消えたときに「どのメッセージを消すか」を [NotificationCardQueue.dismissByKey] が見分ける。
 */
data class CardMessage(
    /** 元になった通知のキー（分からなければ空）。 */
    val key: String = "",
    /** 送信者（グループ会話では発言者）。 */
    val author: String = "",
    /** 本文（本文を隠す設定なら伏せ字）。 */
    val text: String,
    /** 元になった通知の投稿時刻。 */
    val postedAtMs: Long = 0L
) {
    /**
     * 同じメッセージか。
     * 通知キーが分かるものはキーと本文の両方で見分ける（同じ本文の連投も別件として残す）。
     * キーが無い（テスト・プレビューなど）ときは本文と送信者で見分ける。
     */
    fun sameContentAs(other: CardMessage): Boolean {
        if (key.isNotBlank() && other.key.isNotBlank()) {
            return key == other.key && text == other.text
        }
        return text == other.text && author == other.author
    }
}
