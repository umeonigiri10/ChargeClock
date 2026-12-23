package com.umeonigiri.chargescreensaver.notifications

import java.util.Locale

/**
 * 通知を「誰から・どの会話か」でまとめるための判定（v1.4.0）。
 *
 * これまでは通知 1 件ごとにカードを 1 枚積んでいたため、同じ相手から続けて届いた
 * メッセージが別々のブロックに分かれていた。同じアプリ・同じ相手（会話）の通常メッセージは
 * [conversationKey] が同じ値になるので、[NotificationCardQueue] はそのキーで 1 枚にまとめる。
 *
 * - ライブ通知（勉強タイマーなど）は「今の状態」なので、まとめず 1 件ずつ扱う（キーは空）。
 * - まとめるのはメッセージ系の category（msg / email / im）か、会話名（conversationTitle）を持つものだけ。
 *   カレンダーの予定や配達通知などを、たまたま同じタイトルというだけで混ぜないため。
 * - 会話名があればそれを、無ければ送信者名（title）を相手の名前として使う。
 *
 * Android の型を持たないので、そのままユニットテストできる。
 */
object NotificationGrouping {

    /** 1 枚のカードに保持するメッセージの上限。 */
    const val MAX_MESSAGES = 4

    /** カードに並べて見せるメッセージの数（新しい順）。 */
    const val VISIBLE_MESSAGES = 3

    /** メッセージとしてまとめてよい category。 */
    private val messageCategories = setOf("msg", "email", "im", "sms", "social")

    /**
     * 同じカードにまとめる単位のキー。まとめない通知は空文字。
     * 例: `jp.naver.line.android|太郎`、`com.google.android.gm|花子`
     */
    fun conversationKey(event: IncomingNotification): String {
        if (event.isLive) return ""
        val category = event.category?.trim()?.lowercase(Locale.ROOT)
        val hasConversation = event.conversationTitle.isNotBlank()
        if (!hasConversation && category !in messageCategories && !event.isMessagingStyle) return ""
        val anchor = if (hasConversation) event.conversationTitle else event.title
        val normalized = MessageNotificationFormatter.normalize(anchor).lowercase(Locale.ROOT)
        if (normalized.isBlank()) return ""
        return "${event.packageName}|$normalized"
    }

    /** まとめ表示するときの見出し（会話名 > 送信者名）。 */
    fun senderLabel(event: IncomingNotification, fallbackSender: String): String {
        if (conversationKey(event).isBlank()) return fallbackSender
        val conversation = MessageNotificationFormatter.normalize(event.conversationTitle)
        if (conversation.isBlank()) return fallbackSender
        return MessageNotificationFormatter.truncate(
            conversation,
            MessageNotificationFormatter.MAX_SENDER_CHARS
        )
    }

    /**
     * 通知から、カードに積むメッセージの並び（古い順）を作る。
     *
     * MessagingStyle のように `EXTRA_TEXT_LINES` に会話の履歴が入っているものは、
     * 1 つの長い本文にせず 1 行ずつ別のメッセージとして扱う（まとめ表示で自然に見える）。
     */
    fun messagesOf(
        event: IncomingNotification,
        body: String,
        senderLabel: String,
        author: String,
        showBody: Boolean
    ): List<CardMessage> {
        if (!showBody) {
            return listOf(
                CardMessage(
                    key = event.key,
                    author = author,
                    text = body,
                    postedAtMs = event.postedAtMs
                )
            )
        }
        val lines = event.textLines
            .map { MessageNotificationFormatter.normalize(it) }
            .filter { it.isNotEmpty() }
        if (lines.size >= 2 && event.bigText.isBlank()) {
            return lines.map { line ->
                CardMessage(
                    key = event.key,
                    author = author,
                    text = MessageNotificationFormatter.truncate(
                        line,
                        MessageNotificationFormatter.MAX_BODY_CHARS
                    ),
                    postedAtMs = event.postedAtMs
                )
            }
        }
        if (body.isBlank()) return emptyList()
        return listOf(
            CardMessage(
                key = event.key,
                author = author.ifBlank { senderLabel },
                text = body,
                postedAtMs = event.postedAtMs
            )
        )
    }

    /**
     * すでにカードにある [existing] に [incoming] を足した並びを返す（古い順・最大 [maxMessages] 件）。
     * 同じ通知キーで同じ本文のものは「更新」とみなして増やさない。
     */
    fun merge(
        existing: List<CardMessage>,
        incoming: List<CardMessage>,
        maxMessages: Int = MAX_MESSAGES
    ): List<CardMessage> {
        if (incoming.isEmpty()) return existing
        val merged = existing.toMutableList()
        for (message in incoming) {
            val duplicate = merged.any { it.sameContentAs(message) }
            if (!duplicate) merged.add(message)
        }
        return merged.takeLast(maxMessages.coerceAtLeast(1))
    }
}
