package com.umeonigiri.chargescreensaver.notifications

/**
 * 本番（DreamService）と疑似（プレビュー）で、通知カードの出方を分けるためのルール（v1.4.8）。
 *
 * 通知を「取り込む段階」と「画面に出す段階」で分けて考える。
 *
 * - 取り込み（[admission]）: 本番・疑似のどちらかで許可されていればキューに入れる。
 *   片方だけ選んだアプリの通知も、その画面を開いたときにちゃんと出る。
 * - 表示（[visibleCards]）: 画面ごとの設定で、対象アプリ・通知のON/OFF・本文の表示を絞る。
 *   同じ通知でも「本番は本文あり、疑似は本文なし」のように別々にできる。
 *
 * Android の型に依存しないので、そのままユニットテストできる。
 */
object NotificationProfileRules {

    /**
     * 通知リスナーがキューに入れてよいかを判定するための、2プロファイルの合成設定。
     *
     * - 通知の表示: どちらかが ON なら受け取る
     * - 対象アプリ: どちらかで選ばれていれば通す（[allowAllApps] もどちらかが ON なら全アプリ）
     * - 本文: どちらかが本文を表示するなら、本文を伏せずに持っておく。
     *   実際に出すときに [visibleCards] が、本文を隠す側の設定で伏せ字へ置き換える。
     */
    fun admission(
        real: NotificationPreferences,
        pseudo: NotificationPreferences
    ): NotificationPreferences = NotificationPreferences(
        enabled = real.enabled || pseudo.enabled,
        selectedPackages = real.selectedPackages + pseudo.selectedPackages,
        showBody = real.showBody || pseudo.showBody,
        allowAllApps = real.allowAllApps || pseudo.allowAllApps,
        // 取り込みでは使わない（表示のときに画面の設定を使う）
        iconColorMode = NotificationIconColorMode.ORIGINAL
    )

    /**
     * その画面の設定で、このカードを出してよいか。
     * 通知の表示が OFF なら全部隠す。対象アプリは選んだものだけ
     * （勉強タイマーのようなライブ通知だけは、選んでいなくても従来どおり出す）。
     */
    fun isVisible(card: NotificationCard, preferences: NotificationPreferences): Boolean {
        if (!preferences.enabled) return false
        if (preferences.isPackageSelected(card.packageName)) return true
        return card.isLive && MessageNotificationFilter.isAlwaysAllowedLive(card.packageName)
    }

    /**
     * その画面に出すカードの並び。対象外のカードは落とし、
     * 本文を隠す設定なら本文を伏せ字にしたカードへ置き換える。
     */
    fun visibleCards(
        cards: List<NotificationCard>,
        preferences: NotificationPreferences
    ): List<NotificationCard> = cards
        .filter { isVisible(it, preferences) }
        .map { displayCard(it, preferences) }

    /**
     * 1枚のカードを、その画面の設定に合わせた見え方にする。
     *
     * 取り込みの時点で本文を伏せてあるカード（本番・疑似の両方が本文を隠す設定）は、
     * 元の本文が残っていないのでそのまま返す。
     */
    fun displayCard(
        card: NotificationCard,
        preferences: NotificationPreferences
    ): NotificationCard {
        if (preferences.showBody) return card
        if (!card.showBody) return card
        return card.copy(
            showBody = false,
            body = hiddenText(card.body),
            messages = card.messages.map { it.copy(text = hiddenText(it.text)) }
        )
    }

    /** 本文を隠すときの文字。本文が空（タイマーなど）のところには何も入れない。 */
    fun hiddenText(text: String): String =
        if (text.isBlank()) "" else MessageNotificationFormatter.HIDDEN_BODY_TEXT
}
