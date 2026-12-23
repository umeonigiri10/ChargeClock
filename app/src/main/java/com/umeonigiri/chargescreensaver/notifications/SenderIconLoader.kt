package com.umeonigiri.chargescreensaver.notifications

import android.app.Notification
import android.app.Person
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.app.NotificationCompat

/**
 * 通知カードに出すアイコンを、通知そのものから取り出す。
 *
 * v1.0.14: 「通知は通知を送ってきたやつのアイコンも表示するようにして」
 * （さらに「インスタのDMとかだったら送ってきた相手のアイコンを表示してほしい」）への対応。
 *
 * 取得は必ず次の順で行い、最初に見つかったものを使う（[SenderIcons.pick] と同じ順）:
 *  1. [NotificationCompat.MessagingStyle] の最新メッセージの `senderPerson.icon`
 *     … 相手のプロフィール画像。LINE / Instagram などの DM はここに入る。
 *  2. [Notification.EXTRA_MESSAGING_PERSON] の `Person.icon`
 *  3. [Notification.getLargeIcon] / EXTRA_LARGE_ICON_BIG / EXTRA_LARGE_ICON
 *     … MessagingStyle を使わないアプリでも、相手や中身の画像がここに入る。
 *  4. どれも取れないときだけ、送ってきたアプリのアイコン（[SenderIconLoader.appIcon]）。
 *
 * 1〜3 はメモリ節約のため最大辺 [SenderIcons.MAX_SIDE_PX]（128px）に縮小し、
 * センタークロップした正方形にしてから保持する（1枚あたり約64KB）。
 * 4 のアプリアイコンだけは [CardAppIconCache] で使い回す。
 */
object SenderIconLoader {

    /** 取り出した結果。[icon] が null ならカードにはアイコンを出さない。 */
    data class ResolvedIcon(
        val icon: ImageBitmap?,
        val source: SenderIconSource,
        /** 相手アイコンのとき、右下に重ねるアプリの小アイコン。 */
        val appIcon: ImageBitmap? = null
    ) {
        val isSenderIcon: Boolean get() = SenderIcons.isSender(source)
    }

    /**
     * 通知からカード用のアイコンを決める。
     * どの経路も例外を投げうる（他アプリが入れた extras を読むため）ので、経路ごとに握りつぶして次へ進む。
     */
    fun resolve(context: Context, notification: Notification, packageName: String): ResolvedIcon {
        val candidates = listOf(
            SenderIconSource.MESSAGING_SENDER to messagingSenderIcon(context, notification),
            SenderIconSource.MESSAGING_PERSON to messagingPersonIcon(context, notification),
            SenderIconSource.LARGE_ICON to largeIconBitmap(context, notification)
        )
        for ((source, bitmap) in candidates) {
            val normalized = bitmap?.let { normalize(it) } ?: continue
            return ResolvedIcon(
                icon = normalized.asImageBitmap(),
                source = source,
                appIcon = appIcon(context, packageName)
            )
        }
        return ResolvedIcon(
            icon = appIcon(context, packageName),
            source = SenderIconSource.APP_ICON,
            appIcon = null
        )
    }

    /**
     * アプリのアイコンだけを取る（設定画面のプレビューなど、通知オブジェクトが無い場所用）。
     * 同じパッケージならキャッシュから返す。
     */
    fun appIcon(context: Context, packageName: String): ImageBitmap? {
        CardAppIconCache.cached(packageName)?.let { return it }
        val packageManager = context.packageManager
        val bitmap = runCatching {
            val info = packageManager.getApplicationInfo(packageName, 0)
            drawableToSquare(packageManager.getApplicationIcon(info))
        }.getOrNull() ?: return null
        val image = bitmap.asImageBitmap()
        CardAppIconCache.put(packageName, image)
        return image
    }

    /** 1. MessagingStyle の最新メッセージの senderPerson.icon。 */
    private fun messagingSenderIcon(context: Context, notification: Notification): Bitmap? {
        val style = runCatching {
            NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
        }.getOrNull() ?: return null
        val messages = style.messages
        if (messages.isEmpty()) return null
        // 「送ってきた相手」を出したいので、いちばん新しいメッセージの送信者を選ぶ。
        val latest = messages.maxByOrNull { it.timestamp } ?: messages.last()
        val person = latest.person ?: return null
        return drawableToSquare(person.icon?.let { runCatching { it.loadDrawable(context) }.getOrNull() })
    }

    /** 2. EXTRA_MESSAGING_PERSON の Person.icon（Person は API 28 以降）。 */
    @Suppress("DEPRECATION")
    private fun messagingPersonIcon(context: Context, notification: Notification): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        val extras = notification.extras ?: return null
        val person = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelable(Notification.EXTRA_MESSAGING_PERSON, Person::class.java)
            } else {
                extras.getParcelable(Notification.EXTRA_MESSAGING_PERSON) as? Person
            }
        }.getOrNull() ?: return null
        val icon = person.icon ?: return null
        return drawableToSquare(runCatching { icon.loadDrawable(context) }.getOrNull())
    }

    /** 3. largeIcon（Icon）→ EXTRA_LARGE_ICON_BIG → EXTRA_LARGE_ICON（Bitmap）の順。 */
    @Suppress("DEPRECATION")
    private fun largeIconBitmap(context: Context, notification: Notification): Bitmap? {
        val icon = runCatching { notification.getLargeIcon() }.getOrNull()
        if (icon != null) {
            val fromIcon = drawableToSquare(
                runCatching { icon.loadDrawable(context) }.getOrNull()
            )
            if (fromIcon != null) return fromIcon
        }
        val extras = notification.extras ?: return null
        val keys = listOf(Notification.EXTRA_LARGE_ICON_BIG, Notification.EXTRA_LARGE_ICON)
        for (key in keys) {
            val bitmap = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    extras.getParcelable(key, Bitmap::class.java)
                } else {
                    extras.getParcelable(key) as? Bitmap
                }
            }.getOrNull() ?: continue
            normalize(bitmap)?.let { return it }
        }
        return null
    }

    /** Drawable を、最大辺 128px の正方形 Bitmap に描き起こす。 */
    private fun drawableToSquare(drawable: Drawable?): Bitmap? {
        val source = drawable ?: return null
        val (width, height) = SenderIcons.scaledSize(source.intrinsicWidth, source.intrinsicHeight)
            ?: (SenderIcons.MAX_SIDE_PX to SenderIcons.MAX_SIDE_PX)
        return runCatching {
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            source.setBounds(0, 0, width, height)
            source.draw(Canvas(bitmap))
            normalize(bitmap)
        }.getOrNull()
    }

    /** センタークロップで正方形にし、長辺を [SenderIcons.MAX_SIDE_PX] 以下へ縮小する。 */
    private fun normalize(source: Bitmap): Bitmap? {
        if (source.isRecycled || source.width <= 0 || source.height <= 0) return null
        val crop = SenderIcons.centerCrop(source.width, source.height) ?: return null
        val square = if (crop.side == source.width && crop.side == source.height) {
            source
        } else {
            runCatching { Bitmap.createBitmap(source, crop.left, crop.top, crop.side, crop.side) }
                .getOrNull() ?: return null
        }
        val (width, height) = SenderIcons.scaledSize(square.width, square.height) ?: return null
        if (width == square.width && height == square.height) return square
        return runCatching { Bitmap.createScaledBitmap(square, width, height, true) }.getOrNull()
    }
}

/**
 * 通知カード用のアプリアイコンのキャッシュ（最大辺128px・8件）。
 * 設定画面の一覧用 [AppIconCache]（64px・96件）とは用途が違うので分けている。
 */
object CardAppIconCache {
    private const val MAX_ENTRIES = 8

    private val entries = object : LinkedHashMap<String, ImageBitmap>(MAX_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>): Boolean =
            size > MAX_ENTRIES
    }

    fun cached(packageName: String): ImageBitmap? = synchronized(entries) { entries[packageName] }

    fun put(packageName: String, icon: ImageBitmap) {
        synchronized(entries) { entries[packageName] = icon }
    }

    fun clear() {
        synchronized(entries) { entries.clear() }
    }
}
