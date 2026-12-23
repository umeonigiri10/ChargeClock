package com.umeonigiri.chargescreensaver.service

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import com.umeonigiri.chargescreensaver.notifications.NotificationCard

/**
 * ダブルタップで通知を開くための、`contentIntent`（PendingIntent）の保管庫（v1.4.0）。
 *
 * 通知カードのデータ（[NotificationCard]）は Android の型を持たないままにしたいので、
 * PendingIntent はここに預けておき、開くときに通知キー・会話キーから引く。
 *
 * 通知リスナーが受け取った `StatusBarNotification.notification.contentIntent` を
 * [remember] で預かり、通知が消えたら [forget] で捨てる。
 *
 * Android 14 以降はバックグラウンドからのアクティビティ起動（BAL）が制限されるため、
 * `ActivityOptions.setPendingIntentBackgroundActivityStartMode(ALLOWED)` を付けて送る。
 * それでも開けなかったときは、そのアプリの起動 Intent で開く（通知の画面そのものではなくなるが、
 * 「開く」という操作を空振りにしない）。
 */
object NotificationLauncher {

    private const val TAG = "NotificationLauncher"

    /** 預かる PendingIntent の上限（通知が多い端末でも増え続けないように）。 */
    private const val MAX_ENTRIES = 64

    private val entries = object : LinkedHashMap<String, PendingIntent>(16, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, PendingIntent>?
        ): Boolean = size > MAX_ENTRIES
    }

    /** 会話まとめの単位で引くキー。 */
    private fun conversationEntryKey(conversationKey: String) = "c:$conversationKey"

    /** 1 件の通知（同じ通知の更新）で引くキー。 */
    private fun notificationEntryKey(notificationKey: String) = "k:$notificationKey"

    /** 通知の contentIntent を預かる。 */
    @Synchronized
    fun remember(
        notificationKey: String,
        conversationKey: String,
        contentIntent: PendingIntent?
    ) {
        val intent = contentIntent ?: return
        if (notificationKey.isNotBlank()) {
            entries[notificationEntryKey(notificationKey)] = intent
        }
        if (conversationKey.isNotBlank()) {
            entries[conversationEntryKey(conversationKey)] = intent
        }
    }

    /** 通知が消えたら、その通知の contentIntent を忘れる。 */
    @Synchronized
    fun forget(notificationKey: String, conversationKey: String = "") {
        if (notificationKey.isNotBlank()) entries.remove(notificationEntryKey(notificationKey))
        if (conversationKey.isNotBlank()) entries.remove(conversationEntryKey(conversationKey))
    }

    @Synchronized
    fun clear() {
        entries.clear()
    }

    /** カードに対応する PendingIntent（会話の最新 → その通知の順で探す）。 */
    @Synchronized
    private fun find(card: NotificationCard): PendingIntent? {
        if (card.conversationKey.isNotBlank()) {
            entries[conversationEntryKey(card.conversationKey)]?.let { return it }
        }
        if (card.key.isNotBlank()) {
            entries[notificationEntryKey(card.key)]?.let { return it }
        }
        return null
    }

    /**
     * カードの通知を開く。開けたら true。
     * 通知の PendingIntent が使えなければ、そのアプリの起動 Intent で開く。
     */
    fun open(context: Context, card: NotificationCard): Boolean {
        val pendingIntent = find(card)
        if (pendingIntent != null) {
            val sent = runCatching { send(context, pendingIntent) }
                .onFailure { error ->
                    Log.w(TAG, "contentIntent を送れませんでした: ${error.message}")
                    forget(card.key, card.conversationKey)
                }
                .isSuccess
            if (sent) return true
        }
        return launchApp(context, card.packageName)
    }

    @Suppress("DEPRECATION")
    private fun send(context: Context, pendingIntent: PendingIntent) {
        val options: Bundle? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                )
                .toBundle()
        } else {
            null
        }
        pendingIntent.send(context, 0, Intent(), null, null, null, options)
    }

    /** 最後の逃げ道：アプリ自体を開く。 */
    private fun launchApp(context: Context, packageName: String): Boolean {
        if (packageName.isBlank()) return false
        return runCatching {
            val launch = context.packageManager.getLaunchIntentForPackage(packageName)
                ?: return false
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
            true
        }.getOrElse { error ->
            Log.w(TAG, "アプリを開けませんでした ($packageName): ${error.message}")
            false
        }
    }
}
