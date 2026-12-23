package com.umeonigiri.chargescreensaver.notifications

/**
 * 通知カードに出すアイコンの取得元。
 * 宣言順がそのまま優先度（上が強い）。v1.0.14 で追加。
 */
enum class SenderIconSource {
    /** MessagingStyle の最新メッセージの senderPerson.icon（LINE・Instagram の DM などの相手のプロフィール画像）。 */
    MESSAGING_SENDER,

    /** Notification.EXTRA_MESSAGING_PERSON の Person.icon。 */
    MESSAGING_PERSON,

    /** Notification.getLargeIcon() / EXTRA_LARGE_ICON_BIG / EXTRA_LARGE_ICON。DM 以外でも相手や中身の画像が入る。 */
    LARGE_ICON,

    /** ここまで取れないときだけ、送ってきたアプリのアイコン。 */
    APP_ICON
}

/** 正方形にセンタークロップした矩形（Bitmap.createBitmap に渡す値）。 */
data class SquareCrop(val left: Int, val top: Int, val side: Int)

/**
 * 通知アイコンの取得元の優先順位と、Bitmap の縮小サイズ計算だけを持つ純粋なロジック。
 * Android の型を持たないので、そのままユニットテストできる。
 */
object SenderIcons {
    /** 保持するアイコンの最大辺（px）。カードでは 46dp 程度でしか使わないので 128px あれば十分。 */
    const val MAX_SIDE_PX = 128

    /**
     * 見つかった取得元の中から、いちばん優先度の高いものを選ぶ。
     * 何も無ければアプリアイコン（＝最後のフォールバック）。
     */
    fun pick(available: Collection<SenderIconSource>): SenderIconSource =
        SenderIconSource.entries.firstOrNull { it in available } ?: SenderIconSource.APP_ICON

    /** 相手（送信者）のアイコンかどうか。アプリアイコンだけがフォールバック扱い。 */
    fun isSender(source: SenderIconSource): Boolean = source != SenderIconSource.APP_ICON

    /** 縦横のうち短いほうを一辺とする中央の正方形。 */
    fun centerCrop(width: Int, height: Int): SquareCrop? {
        if (width <= 0 || height <= 0) return null
        val side = minOf(width, height)
        return SquareCrop(left = (width - side) / 2, top = (height - side) / 2, side = side)
    }

    /** 長辺を [maxSide] に収める縮小後のサイズ。縦横比は保ち、0 にはしない。 */
    fun scaledSize(width: Int, height: Int, maxSide: Int = MAX_SIDE_PX): Pair<Int, Int>? {
        if (width <= 0 || height <= 0 || maxSide <= 0) return null
        val longest = maxOf(width, height)
        if (longest <= maxSide) return width to height
        val ratio = maxSide.toFloat() / longest
        val scaledWidth = (width * ratio).toInt().coerceAtLeast(1)
        val scaledHeight = (height * ratio).toInt().coerceAtLeast(1)
        return scaledWidth to scaledHeight
    }

    /** BitmapFactory の inSampleSize（2の累乗）を、長辺が [maxSide] 以下になるように決める。 */
    fun sampleSize(width: Int, height: Int, maxSide: Int = MAX_SIDE_PX): Int {
        if (width <= 0 || height <= 0 || maxSide <= 0) return 1
        var sample = 1
        while (maxOf(width, height) / (sample * 2) >= maxSide) {
            sample *= 2
        }
        return sample
    }
}
