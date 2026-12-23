package com.umeonigiri.chargescreensaver.notifications

import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 充電画面に出す 1 枚の通知カード。
 * [icon] は通知を送ってきた相手のアイコン（取れなければアプリのアイコン）、
 * [isSenderIcon] が true のときは右下に [appIcon] を小さく重ねる。
 *
 * v1.0.16: [key] が同じ通知の更新は、[id] を変えずに中身だけ差し替える（カードが毎秒出入りしない）。
 * v1.4.0: 同じ相手・同じ会話のメッセージは 1 枚にまとめる。[conversationKey] がその単位で、
 * [messages] に古い順で積む（[body] はその最新）。右スワイプで保留したカードは [heldAtMs] を持つ。
 * v1.4.7: 同じアプリの通知も、届いてからしばらく経つと 1 枚にまとめる（[isAppGrouped]）。
 * このときの [sender] は「アプリ名（3件）」のような見出しになり、[messages] の各 [CardMessage.author]
 * （送信者）が「送信者: 本文」として並ぶ。
 */
data class NotificationCard(
    val id: Long,
    val packageName: String,
    val appName: String,
    val sender: String,
    val body: String,
    val showBody: Boolean,
    val postedAtMs: Long,
    val icon: ImageBitmap? = null,
    val isSenderIcon: Boolean = false,
    val appIcon: ImageBitmap? = null,
    /** 同じ通知の更新を見分けるキー（`StatusBarNotification.key`）。 */
    val key: String = "",
    /** 計測中・進行中のライブ通知か。 */
    val isLive: Boolean = false,
    val chronometerBaseElapsedMs: Long? = null,
    val chronometerCountDown: Boolean = false,
    val progress: Int? = null,
    val progressMax: Int = 0,
    /** 同じ相手・同じ会話をまとめる単位（空ならまとめない）。 */
    val conversationKey: String = "",
    /** まとめたメッセージ（古い順）。空なら [body] だけのカード。 */
    val messages: List<CardMessage> = emptyList(),
    /** 保留した時刻（0 なら表に出ている）。 */
    val heldAtMs: Long = 0L,
    /** 同じアプリの通知を 1 枚にまとめたカードか（v1.4.7）。 */
    val isAppGrouped: Boolean = false
) {
    /** カードに並べるメッセージ（新しい順・最大 [NotificationGrouping.VISIBLE_MESSAGES] 件）。 */
    val visibleMessages: List<CardMessage>
        get() = messages.asReversed().take(NotificationGrouping.VISIBLE_MESSAGES)

    /** 並べきれずに隠れているメッセージの数。 */
    val hiddenMessageCount: Int
        get() = (messages.size - NotificationGrouping.VISIBLE_MESSAGES).coerceAtLeast(0)

    /** 同じ相手から複数のメッセージがまとまっているか。 */
    val isGrouped: Boolean
        get() = messages.size > 1
}

/**
 * 表示中のカードを最大 [maxCards] 枚まで持つ入れ物。
 * 新しい通知は先頭（一番上）に入り、ユーザーがカードを消したときだけ消す。
 *
 * v1.0.10: 12秒で自動的に消えるタイマーを廃止し、「自分で消すまで出しておく」仕様にした。
 * [staleAgeMs] は、充電画面を開く前に届いていた古いカードを出さないための猶予で、
 * 表示中のカードが勝手に消えることはない。
 *
 * v1.0.16: 同じ [key] の更新は id を保ったまま中身を差し替える（勉強タイマーの秒更新で
 * カードが毎回アニメーションし直さない）。ライブ通知は画面を開いたときに古くても残す。
 *
 * v1.2.0: 1枚だけだったカードを複数枚（既定3枚）まで保持するようにした。
 * - 新しい通知は先頭に積む（新しい＝上）。
 * - 同じキーの更新は、その位置のまま中身だけ差し替える（並びが飛ばない）。
 * - 上限を超えたら、まず古い通常通知を落とし、ライブ通知（勉強タイマー等）は最後まで残す。
 * - [current] は「一番上のカード」で、既存の呼び出し元（アイコンの使い回しなど）との互換用。
 *
 * v1.4.0: 通知欄をスクロールできるよう上限を増やし（既定12枚）、同じ相手・同じ会話の
 * メッセージは 1 枚にまとめる（[conversationKey]）。
 * - まとめたカードはメッセージを古い順に積み、新しいメッセージが来たら位置を一番上へ。
 * - 右スワイプの「保留」は [heldCards] に退避し、無操作が [snoozeIdleMs] 続いたら
 *   [restoreDue] で表に戻す。保留中でも新しいメッセージが来たら更新して表に戻す。
 *
 * v1.4.7: 届いた直後は 1 件ずつ見せ、しばらく経ったら同じアプリの通知を 1 枚にまとめる
 * （[consolidateSameApp]）。会話ごとのまとめ（[conversationKey]）はそのまま残すので、
 * 「最初は会話ごと → 猶予が過ぎたらアプリごとに 1 枚」と段階的にまとまる。
 */
class NotificationCardQueue(
    private val staleAgeMs: Long = DEFAULT_STALE_AGE_MS,
    private val maxCards: Int = DEFAULT_MAX_CARDS,
    private val snoozeIdleMs: Long = NotificationSnooze.DEFAULT_IDLE_MS,
    private val maxHeldCards: Int = DEFAULT_MAX_HELD_CARDS
) {
    private val _cards = MutableStateFlow<List<NotificationCard>>(emptyList())
    val cards: StateFlow<List<NotificationCard>> = _cards.asStateFlow()

    private val _current = MutableStateFlow<NotificationCard?>(null)
    val current: StateFlow<NotificationCard?> = _current.asStateFlow()

    private val _heldCards = MutableStateFlow<List<NotificationCard>>(emptyList())
    val heldCards: StateFlow<List<NotificationCard>> = _heldCards.asStateFlow()

    /** 最後に画面を触った時刻。保留の戻し時刻の基準にする（再コンポーズ不要なので State にしない）。 */
    @Volatile
    private var lastInteractionMs = 0L

    private var nextId = 1L

    private fun publish(list: List<NotificationCard>) {
        _cards.value = list
        _current.value = list.firstOrNull()
    }

    fun post(
        packageName: String,
        appName: String,
        sender: String,
        body: String,
        showBody: Boolean,
        nowMs: Long,
        icon: ImageBitmap? = null,
        isSenderIcon: Boolean = false,
        appIcon: ImageBitmap? = null,
        key: String = "",
        isLive: Boolean = false,
        chronometerBaseElapsedMs: Long? = null,
        chronometerCountDown: Boolean = false,
        progress: Int? = null,
        progressMax: Int = 0,
        conversationKey: String = "",
        messages: List<CardMessage> = emptyList()
    ): NotificationCard {
        // まとめる通知は「相手・会話」単位のカードを探して更新する
        if (conversationKey.isNotBlank()) {
            return postGrouped(
                conversationKey = conversationKey.trim(),
                packageName = packageName,
                appName = appName,
                sender = sender,
                body = body,
                showBody = showBody,
                nowMs = nowMs,
                icon = icon,
                isSenderIcon = isSenderIcon,
                appIcon = appIcon,
                key = key,
                isLive = isLive,
                chronometerBaseElapsedMs = chronometerBaseElapsedMs,
                chronometerCountDown = chronometerCountDown,
                progress = progress,
                progressMax = progressMax,
                incoming = messages.ifEmpty {
                    listOf(CardMessage(key = key, author = sender, text = body, postedAtMs = nowMs))
                }
            )
        }

        val existingIndex = if (key.isNotBlank()) {
            _cards.value.indexOfFirst { it.key == key }
        } else {
            -1
        }

        // 同じ通知の更新なら、カードの id（＝アニメーションの単位）も並び順も変えずに中身だけ更新する
        if (existingIndex >= 0) {
            val existing = _cards.value[existingIndex]
            val updated = existing.copy(
                packageName = packageName,
                appName = appName,
                sender = sender,
                body = body,
                showBody = showBody,
                icon = icon ?: existing.icon,
                isSenderIcon = if (icon != null) isSenderIcon else existing.isSenderIcon,
                appIcon = appIcon ?: existing.appIcon,
                isLive = isLive,
                chronometerBaseElapsedMs = chronometerBaseElapsedMs,
                chronometerCountDown = chronometerCountDown,
                progress = progress,
                progressMax = progressMax
            )
            val list = _cards.value.toMutableList().apply { this[existingIndex] = updated }
            publish(list)
            return updated
        }

        val card = NotificationCard(
            id = nextId++,
            packageName = packageName,
            appName = appName,
            sender = sender,
            body = body,
            showBody = showBody,
            postedAtMs = nowMs,
            icon = icon,
            isSenderIcon = isSenderIcon,
            appIcon = appIcon,
            key = key,
            isLive = isLive,
            chronometerBaseElapsedMs = chronometerBaseElapsedMs,
            chronometerCountDown = chronometerCountDown,
            progress = progress,
            progressMax = progressMax
        )
        // 新しい通知は一番上。上限を超えた分は古いものから落とす。
        publish(trim(listOf(card) + _cards.value))
        return card
    }

    /**
     * 同じ相手・同じ会話のカードを作る／更新する。
     * 新しいメッセージが増えたときは、表に出ているカードなら一番上へ移し、
     * 保留中なら保留から外して表に戻す（知らせたい相手からの新しい連絡なので）。
     */
    private fun postGrouped(
        conversationKey: String,
        packageName: String,
        appName: String,
        sender: String,
        body: String,
        showBody: Boolean,
        nowMs: Long,
        icon: ImageBitmap?,
        isSenderIcon: Boolean,
        appIcon: ImageBitmap?,
        key: String,
        isLive: Boolean,
        chronometerBaseElapsedMs: Long?,
        chronometerCountDown: Boolean,
        progress: Int?,
        progressMax: Int,
        incoming: List<CardMessage>
    ): NotificationCard {
        val visibleIndex = _cards.value.indexOfFirst { it.conversationKey == conversationKey }
        val heldCard = _heldCards.value.firstOrNull { it.conversationKey == conversationKey }
        val existing = if (visibleIndex >= 0) _cards.value[visibleIndex] else heldCard
        val existingMessages = existing?.messages.orEmpty()
        val merged = NotificationGrouping.merge(existingMessages, incoming)
        val latestText = incoming.lastOrNull()?.text ?: body
        val grew = merged != existingMessages

        if (existing == null) {
            val card = NotificationCard(
                id = nextId++,
                packageName = packageName,
                appName = appName,
                sender = sender,
                body = latestText,
                showBody = showBody,
                postedAtMs = nowMs,
                icon = icon,
                isSenderIcon = isSenderIcon,
                appIcon = appIcon,
                key = key,
                isLive = isLive,
                chronometerBaseElapsedMs = chronometerBaseElapsedMs,
                chronometerCountDown = chronometerCountDown,
                progress = progress,
                progressMax = progressMax,
                conversationKey = conversationKey,
                messages = merged
            )
            publish(trim(listOf(card) + _cards.value))
            return card
        }

        val updated = existing.copy(
            packageName = packageName,
            appName = appName,
            sender = sender,
            body = latestText,
            showBody = showBody,
            icon = icon ?: existing.icon,
            isSenderIcon = if (icon != null) isSenderIcon else existing.isSenderIcon,
            appIcon = appIcon ?: existing.appIcon,
            key = key,
            isLive = isLive,
            chronometerBaseElapsedMs = chronometerBaseElapsedMs,
            chronometerCountDown = chronometerCountDown,
            progress = progress,
            progressMax = progressMax,
            messages = merged,
            heldAtMs = 0L
        )

        if (visibleIndex >= 0) {
            // 新しいメッセージが増えたら一番上へ。同じ内容の再投稿なら位置を変えない。
            val list = _cards.value.toMutableList()
            if (grew && visibleIndex != 0) {
                list.removeAt(visibleIndex)
                publish(trim(listOf(updated) + list))
            } else {
                list[visibleIndex] = updated
                publish(list)
            }
            return updated
        }

        // 保留していた相手からの新しいメッセージ：保留から外して表の一番上へ
        if (grew) {
            _heldCards.value = _heldCards.value.filterNot { it.conversationKey == conversationKey }
            publish(trim(listOf(updated) + _cards.value))
        } else {
            _heldCards.value = _heldCards.value.map {
                if (it.conversationKey == conversationKey) updated.copy(heldAtMs = it.heldAtMs) else it
            }
        }
        return updated
    }

    /** 上限を超えたら、古い通常通知から落とす。ライブ通知は最後まで残す。 */
    private fun trim(list: List<NotificationCard>): List<NotificationCard> {
        if (list.size <= maxCards) return list
        val result = list.toMutableList()
        while (result.size > maxCards) {
            val oldestNormal = result.indexOfLast { !it.isLive }
            if (oldestNormal >= 0) {
                result.removeAt(oldestNormal)
            } else {
                result.removeAt(result.lastIndex)
            }
        }
        return result
    }

    /**
     * id を指定すると、そのカードだけを消す（別のカードを消さない）。
     * id を省略したときは、表示中のカードをすべて消す（設定画面やプレビューの後片付け用）。
     */
    fun dismiss(id: Long? = null) {
        if (id == null) {
            if (_cards.value.isNotEmpty()) publish(emptyList())
            return
        }
        val list = _cards.value.filterNot { it.id == id }
        if (list.size != _cards.value.size) publish(list)
        val held = _heldCards.value.filterNot { it.id == id }
        if (held.size != _heldCards.value.size) _heldCards.value = held
    }

    /**
     * 通知キーが一致するカードだけを閉じる。
     * まとめたカードでは、そのキーのメッセージだけを抜き、最後の 1 件が消えたらカードも閉じる。
     * Studyplus の計測終了やタイマー終了、通知の消去に連動してカードを閉じるために使う。
     */
    fun dismissByKey(key: String): Boolean {
        if (key.isBlank()) return false
        var changed = false
        val list = _cards.value.mapNotNull { card ->
            val remaining = removeMessage(card, key)
            if (remaining == null) {
                changed = true
                null
            } else {
                if (remaining !== card) changed = true
                remaining
            }
        }
        if (changed) publish(list)
        var heldChanged = false
        val held = _heldCards.value.mapNotNull { card ->
            val remaining = removeMessage(card, key)
            if (remaining == null) {
                heldChanged = true
                null
            } else {
                if (remaining !== card) heldChanged = true
                remaining
            }
        }
        if (heldChanged) _heldCards.value = held
        return changed || heldChanged
    }

    /**
     * カードから [key] のメッセージを抜く。
     * 戻り値は「そのままのカード（変更なし・同じインスタンス）」「中身を抜いたカード」「null（カードごと消す）」。
     */
    private fun removeMessage(card: NotificationCard, key: String): NotificationCard? {
        // メッセージを持たないカードは、通知キーが一致したらカードごと閉じる。
        // メッセージを持つカード（会話ごと・アプリごとのまとめ）は、その 1 件だけを抜く。
        if (card.messages.isEmpty()) {
            return if (card.key == key) null else card
        }
        val remaining = card.messages.filterNot { it.key == key }
        if (remaining.size == card.messages.size) return card
        if (remaining.isEmpty()) return null
        return card.copy(
            messages = remaining,
            body = remaining.lastOrNull()?.text.orEmpty()
        )
    }

    /**
     * 充電画面を開いた瞬間に呼ぶ。画面が開く前に届いていた古いカード（[staleAgeMs] より前）だけを消す。
     * 開いた直後に届いたカードは残す。
     * ライブ通知（勉強タイマーなど）は投稿が古くても「今も動いている」ので消さない。
     * 保留中のカードはユーザーが退避したものなので、ここでは消さない。
     */
    fun clearStale(nowMs: Long) {
        if (_cards.value.isEmpty()) return
        val list = _cards.value.filterNot { !it.isLive && isStale(it, nowMs) }
        if (list.size != _cards.value.size) publish(list)
    }

    fun isStale(card: NotificationCard?, nowMs: Long): Boolean {
        if (card == null) return false
        return nowMs - card.postedAtMs >= staleAgeMs
    }

    // ------------------------------------------------------------ 右スワイプ「保留」（v1.4.0）

    /** カードを保留して裏へ退避する。表からは消えるが、無操作が続けば戻ってくる。 */
    fun hold(id: Long, nowMs: Long): Boolean {
        val card = _cards.value.firstOrNull { it.id == id } ?: return false
        publish(_cards.value.filterNot { it.id == id })
        val held = card.copy(heldAtMs = nowMs)
        _heldCards.value = (
            listOf(held) + _heldCards.value.filterNot {
                it.id == card.id ||
                    (card.conversationKey.isNotBlank() && it.conversationKey == card.conversationKey)
            }
            ).take(maxHeldCards)
        return true
    }

    /** 画面のどこかを触った（スワイプ・タップ・メディア操作など）。保留の戻し時刻を先送りする。 */
    fun onUserInteraction(nowMs: Long) {
        if (nowMs > lastInteractionMs) lastInteractionMs = nowMs
    }

    /** 無操作が [snoozeIdleMs] 続いた保留カードを表に戻す。戻したカードを返す。 */
    fun restoreDue(nowMs: Long): List<NotificationCard> {
        if (_heldCards.value.isEmpty()) return emptyList()
        val due = _heldCards.value.filter {
            NotificationSnooze.isDue(it.heldAtMs, lastInteractionMs, nowMs, snoozeIdleMs)
        }
        if (due.isEmpty()) return emptyList()
        _heldCards.value = _heldCards.value.filterNot { it in due }
        val restored = due.map { it.copy(heldAtMs = 0L) }.sortedByDescending { it.postedAtMs }
        publish(trim(restored + _cards.value))
        return restored
    }

    /** 保留をすべて表に戻す（画面を開き直したときなど）。 */
    fun releaseHeld(): List<NotificationCard> {
        if (_heldCards.value.isEmpty()) return emptyList()
        val restored = _heldCards.value.map { it.copy(heldAtMs = 0L) }
            .sortedByDescending { it.postedAtMs }
        _heldCards.value = emptyList()
        publish(trim(restored + _cards.value))
        return restored
    }

    // ------------------------------------------------ 同じアプリのまとめ（v1.4.7）

    /**
     * 届いてから [graceMs] 経った普通の通知を、同じアプリ（[NotificationCard.packageName]）ごとに 1 枚へまとめる。
     *
     * - まだ新しいカード（猶予内）は、届いたことを気づいてもらうため 1 件ずつ見せ続ける。
     * - ライブ通知（`isLive`）と保留中のカード（[heldCards]）はまとめない。
     * - 一度アプリ単位にまとまったカード（[NotificationCard.isAppGrouped]）は、あとから猶予を
     *   過ぎた同じアプリのカードをその中に合流させる（同じアプリのカードが 1 枚になる）。
     * - まとめの見出しは「LINE（3件）」のような件数付きのアプリ名にし、メッセージは
     *   「送信者: 本文」で古い順（表示は新しい順）に並べる。
     *
     * まとめたときは true。何も変わらなければ false。
     */
    fun consolidateSameApp(
        nowMs: Long,
        graceMs: Long = DEFAULT_APP_GROUP_GRACE_MS
    ): Boolean {
        val current = _cards.value
        if (current.size < 2) return false

        // 猶予を過ぎた通常カード。ライブ通知は「今の状態」なのでまとめない。
        val maturedIds = current
            .filter { !it.isLive && it.packageName.isNotBlank() && nowMs - it.postedAtMs >= graceMs }
            .map { it.id }
            .toSet()
        if (maturedIds.isEmpty()) return false

        val byPackage = LinkedHashMap<String, MutableList<NotificationCard>>()
        current.forEach { card ->
            if (card.isLive || card.packageName.isBlank()) return@forEach
            if (!card.isAppGrouped && card.id !in maturedIds) return@forEach
            byPackage.getOrPut(card.packageName) { mutableListOf() }.add(card)
        }

        var result = current
        var changed = false
        byPackage.forEach { (_, cards) ->
            // 猶予を過ぎたカードが 1 枚も無ければ、そのアプリは何もしない（まとめ済みの 1 枚だけ等）
            if (cards.size < 2 || cards.none { it.id in maturedIds }) return@forEach
            val ids = cards.map { it.id }.toSet()
            val index = result.indexOfFirst { it.id in ids }
            val merged = mergeAppCards(cards)
            val next = result.toMutableList()
            next.removeAll { it.id in ids }
            next.add(index.coerceIn(0, next.size), merged)
            result = next
            changed = true
        }
        if (!changed) return false
        publish(result)
        return true
    }

    /**
     * 同じアプリのカードを 1 枚にまとめる。一番新しいカードをベースにし、
     * メッセージは古い順のまま積み、見出しは「アプリ名（N件）」にする。
     */
    private fun mergeAppCards(cards: List<NotificationCard>): NotificationCard {
        val ordered = cards.sortedWith(compareBy({ it.postedAtMs }, { it.id }))
        val base = ordered.last()
        val gathered = buildList {
            ordered.forEach { card ->
                if (card.messages.isNotEmpty()) {
                    addAll(card.messages)
                } else if (card.body.isNotBlank() || card.sender.isNotBlank()) {
                    add(
                        CardMessage(
                            key = card.key,
                            author = card.sender,
                            text = card.body,
                            postedAtMs = card.postedAtMs
                        )
                    )
                }
            }
        }
        val messages = NotificationGrouping.merge(emptyList(), gathered)
        val appName = base.appName.ifBlank {
            ordered.lastOrNull { it.appName.isNotBlank() }?.appName.orEmpty()
        }
        val iconCard = ordered.lastOrNull { it.icon != null }
        return base.copy(
            appName = appName,
            sender = if (appName.isBlank()) "${messages.size}件の通知" else "$appName（${messages.size}件）",
            body = messages.lastOrNull()?.text ?: base.body,
            icon = iconCard?.icon ?: base.icon,
            isSenderIcon = if (iconCard != null) iconCard.isSenderIcon else base.isSenderIcon,
            appIcon = ordered.lastOrNull { it.appIcon != null }?.appIcon ?: base.appIcon,
            key = "",
            isLive = false,
            chronometerBaseElapsedMs = null,
            chronometerCountDown = false,
            progress = null,
            progressMax = 0,
            conversationKey = "",
            messages = messages,
            heldAtMs = 0L,
            isAppGrouped = true
        )
    }

    companion object {
        /** 充電画面を開く前に届いていたカードを出さない猶予。 */
        const val DEFAULT_STALE_AGE_MS = 60_000L

        /** 届いてから同じアプリのカードをまとめ始めるまでの猶予（v1.4.7）。 */
        const val DEFAULT_APP_GROUP_GRACE_MS = 30_000L

        /** 画面下部に保持するカードの枚数（v1.4.0 でスクロールできるよう増やした）。 */
        const val DEFAULT_MAX_CARDS = 12

        /** 同時に保留できるカードの枚数。 */
        const val DEFAULT_MAX_HELD_CARDS = 6
    }
}

/** アプリ全体で 1 つだけ使う入り口。 */
object MessageNotificationCenter {
    val queue = NotificationCardQueue()
    val cards: StateFlow<List<NotificationCard>> get() = queue.cards
    val current: StateFlow<NotificationCard?> get() = queue.current
    val heldCards: StateFlow<List<NotificationCard>> get() = queue.heldCards

    fun post(content: NotificationCardContent, nowMs: Long): NotificationCard = queue.post(
        packageName = content.packageName,
        appName = content.appName,
        sender = content.sender,
        body = content.body,
        showBody = content.showBody,
        nowMs = nowMs,
        icon = content.icon,
        isSenderIcon = content.isSenderIcon,
        appIcon = content.appIcon,
        key = content.key,
        isLive = content.isLive,
        chronometerBaseElapsedMs = content.chronometerBaseElapsedMs,
        chronometerCountDown = content.chronometerCountDown,
        progress = content.progress,
        progressMax = content.progressMax,
        conversationKey = content.conversationKey,
        messages = content.messages
    )

    fun dismiss(id: Long? = null) = queue.dismiss(id)

    /** 通知が消えたときに、同じキーのカード（まとめ内ならそのメッセージ）を閉じる。 */
    fun dismissByKey(key: String) = queue.dismissByKey(key)

    fun clearStale(nowMs: Long) = queue.clearStale(nowMs)

    /** 右スワイプの保留。 */
    fun hold(id: Long, nowMs: Long) = queue.hold(id, nowMs)

    fun onUserInteraction(nowMs: Long) = queue.onUserInteraction(nowMs)

    fun restoreDue(nowMs: Long) = queue.restoreDue(nowMs)

    fun releaseHeld() = queue.releaseHeld()

    /** 猶予を過ぎた同じアプリの通知を 1 枚にまとめる（v1.4.7）。 */
    fun consolidateSameApp(nowMs: Long) = queue.consolidateSameApp(nowMs)
}
