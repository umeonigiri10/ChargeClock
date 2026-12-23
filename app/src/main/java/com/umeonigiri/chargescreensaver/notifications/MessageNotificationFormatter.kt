package com.umeonigiri.chargescreensaver.notifications

import androidx.compose.ui.graphics.ImageBitmap

/**
 * 通知から、カードに出す送信者名と本文を作る。
 * アプリ名は PackageManager から渡してもらう（Android 非依存を保つため）。
 */
object MessageNotificationFormatter {
    const val HIDDEN_BODY_TEXT = "新着メッセージ"
    const val UNKNOWN_SENDER_TEXT = "新着メッセージ"
    const val MAX_BODY_CHARS = 160
    const val MAX_SENDER_CHARS = 60

    /** 送信者名（タイトル）。空なら「新着メッセージ」。 */
    fun senderOf(event: IncomingNotification): String {
        val raw = event.title.ifBlank { event.conversationTitle }
        val cleaned = normalize(raw)
        if (cleaned.isEmpty()) return UNKNOWN_SENDER_TEXT
        return truncate(cleaned, MAX_SENDER_CHARS)
    }

    /** 本文。bigText > text > textLines > subText の順で、いちばん情報が多いものを使う。 */
    fun bodyOf(event: IncomingNotification): String {
        val candidates = buildList {
            if (event.bigText.isNotBlank()) add(event.bigText)
            if (event.text.isNotBlank()) add(event.text)
            val lines = event.textLines.filter { it.isNotBlank() }
            if (lines.isNotEmpty()) add(lines.joinToString("\n"))
            if (event.subText.isNotBlank()) add(event.subText)
        }
        val cleaned = candidates
            .map { normalize(it) }
            .filter { it.isNotEmpty() }
            .maxByOrNull { it.length }
            ?: return ""
        return truncate(cleaned, MAX_BODY_CHARS)
    }

    /**
     * カードの中身を作る。本文を隠す設定なら送信者名だけを残し、本文は伏せる。
     * ライブ通知（勉強タイマーなど）は、本文が無くてもクロノメーター側で時間を出すので
     * 「新着メッセージ」を入れない。
     *
     * v1.4.0: 同じ相手・同じ会話のメッセージを 1 枚にまとめるため、まとめの単位
     * （[NotificationCardContent.conversationKey]）と、積むメッセージの並び
     * （[NotificationCardContent.messages]）も作る。
     */
    fun format(
        event: IncomingNotification,
        appName: String,
        showBody: Boolean
    ): NotificationCardContent {
        val conversationKey = NotificationGrouping.conversationKey(event)
        val sender = NotificationGrouping.senderLabel(event, senderOf(event))
        val rawBody = if (showBody) bodyOf(event) else ""
        val bodyFallback = when {
            !showBody -> HIDDEN_BODY_TEXT
            rawBody.isNotEmpty() -> rawBody
            event.isLive -> ""
            else -> HIDDEN_BODY_TEXT
        }
        val messages = NotificationGrouping.messagesOf(
            event = event,
            body = bodyFallback,
            senderLabel = sender,
            author = normalize(event.title),
            showBody = showBody
        )
        // 履歴を 1 行ずつに分けた場合は、最後の行がいちばん新しい本文
        val body = messages.lastOrNull()?.text.orEmpty()
        return NotificationCardContent(
            packageName = event.packageName,
            key = event.key,
            appName = appName.ifBlank { event.packageName },
            sender = sender,
            body = body,
            showBody = showBody,
            isLive = event.isLive,
            chronometerBaseElapsedMs = event.chronometerBaseElapsedMs,
            chronometerCountDown = event.chronometerCountDown,
            progress = event.progress.takeIf { event.progressMax > 0 && it >= 0 },
            progressMax = event.progressMax.coerceAtLeast(0),
            conversationKey = conversationKey,
            messages = messages
        )
    }

    /** 改行・連続空白をつぶして 1 行にする（カード側で 1〜2 行に折り返す）。 */
    fun normalize(value: String): String =
        value.replace('\n', ' ')
            .replace('\r', ' ')
            .replace('\u200b', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()

    fun truncate(value: String, maxChars: Int): String {
        if (maxChars <= 0) return ""
        if (value.length <= maxChars) return value
        if (maxChars == 1) return "…"
        return value.take(maxChars - 1).trimEnd() + "…"
    }
}

/**
 * 整形済みのカード内容。
 *
 * v1.0.14: 通知を送ってきた相手のアイコン（無ければアプリアイコン）も持ち運ぶ。
 * 画像の取得は Android 依存の [SenderIconLoader] 側で行い、ここは受け取ったものを運ぶだけ。
 */
data class NotificationCardContent(
    val packageName: String,
    val appName: String,
    val sender: String,
    val body: String,
    val showBody: Boolean,
    val icon: ImageBitmap? = null,
    val isSenderIcon: Boolean = false,
    /** 相手アイコンのときに右下へ重ねるアプリの小アイコン。 */
    val appIcon: ImageBitmap? = null,
    /** 同じ通知の更新を見分けるキー（`StatusBarNotification.key`）。v1.0.16 */
    val key: String = "",
    /** 計測中・進行中のライブ通知か。 */
    val isLive: Boolean = false,
    /** クロノメーターの開始（elapsedRealtime 基準）。時間を自分で進めて表示する。 */
    val chronometerBaseElapsedMs: Long? = null,
    /** true なら base までの残り時間を表示する。 */
    val chronometerCountDown: Boolean = false,
    /** 進捗バーの現在値（不明なら null）。 */
    val progress: Int? = null,
    val progressMax: Int = 0,
    /** 同じ相手・同じ会話をまとめる単位（空ならまとめない）。v1.4.0 */
    val conversationKey: String = "",
    /** カードに積むメッセージ（古い順）。v1.4.0 */
    val messages: List<CardMessage> = emptyList()
)
