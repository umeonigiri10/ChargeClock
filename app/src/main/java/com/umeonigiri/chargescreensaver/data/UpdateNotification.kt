package com.umeonigiri.chargescreensaver.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.umeonigiri.chargescreensaver.MainActivity
import com.umeonigiri.chargescreensaver.R

/**
 * 更新が見つかったときの Android 通知（v2.5.5）。
 *
 *  - チャンネル `updates`／名前「アプリの更新」／重要度 [NotificationManager.IMPORTANCE_DEFAULT]。
 *  - 同じ版（同じ versionCode）には何度も通知しない。通知済みの版は SharedPreferences に記録し、
 *    さらに新しい版が出たときだけ再度通知する。
 *  - 通知タップで [MainActivity] を開き、更新ダイアログへ直接進む（PendingIntent は FLAG_IMMUTABLE）。
 *  - Android 13+ の POST_NOTIFICATIONS 未許可や通知 OFF のときは、クラッシュせず静かにスキップする
 *    （通知していないので「通知済み」にも記録しない）。
 */
/**
 * v2.5.11: 通知の発行結果。診断（なぜ通知が届かなかったか）を残すために、真偽値ではなく理由を返す。
 */
enum class UpdateNotifyOutcome {
    /** 通知を出した。 */
    NOTIFIED,
    /** 「更新の通知」が OFF。 */
    DISABLED,
    /** POST_NOTIFICATIONS 未許可、または端末でアプリの通知が OFF。 */
    NO_PERMISSION,
    /** 同じ版（またはそれより古い版）にはすでに通知済み。 */
    ALREADY_NOTIFIED,
    /** 通知の発行自体に失敗した。 */
    FAILED
}

object UpdateNotification {

    private const val PREFS_NAME = "chargeclock_update_notify"
    private const val KEY_NOTIFIED_CODE = "notified_version_code"
    private const val KEY_NOTIFIED_NAME = "notified_version_name"
    // v2.5.14: 最後に更新通知を実際に発行できた時刻（診断画面に出す）。
    private const val KEY_NOTIFIED_AT = "notified_at_ms"
    private const val KEY_ENABLED = "notify_enabled"
    private const val REQUEST_CODE = 5501

    /** v2.5.11: 通知テスト専用の通知 ID（本物の更新通知 5501 を上書きしない）。 */
    const val TEST_NOTIFICATION_ID = 5511

    /** 更新通知の ON/OFF（既定 ON）。 */
    fun isEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    /** Android 13+ の POST_NOTIFICATIONS が許可されているか（API 32 以下は常に true）。 */
    fun hasRuntimePermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    /** 実際に通知を出せるか（実行時権限＋端末の通知設定）。 */
    fun hasPermission(context: Context): Boolean {
        if (!hasRuntimePermission(context)) return false
        return areNotificationsEnabled(context)
    }

    /** v2.5.11: 端末でアプリの通知が有効か（POST_NOTIFICATIONS の許可とは別）。 */
    fun areNotificationsEnabled(context: Context): Boolean =
        runCatching { NotificationManagerCompat.from(context).areNotificationsEnabled() }.getOrDefault(true)

    /** 最後に通知した版（まだ通知していなければ null）。 */
    fun lastNotifiedVersionName(context: Context): String? =
        prefs(context).getString(KEY_NOTIFIED_NAME, null)

    /** v2.5.11: 最後に通知した版の versionCode（まだ無ければ 0）。 */
    fun lastNotifiedVersionCode(context: Context): Int =
        prefs(context).getInt(KEY_NOTIFIED_CODE, 0)

    /** v2.5.14: 最後に更新通知を発行した時刻（まだ無ければ 0）。通知テストでは更新しない。 */
    fun lastNotifiedAtMs(context: Context): Long =
        prefs(context).getLong(KEY_NOTIFIED_AT, 0L)

    /** v2.5.11: 通知チャンネル `updates` の重要度（未作成なら null）。 */
    fun channelImportance(context: Context): Int? = runCatching {
        context.getSystemService(NotificationManager::class.java)
            ?.getNotificationChannel(UpdateNotificationPolicy.CHANNEL_ID)
            ?.importance
    }.getOrNull()

    /**
     * 新しい版が [info] のときに通知を出す。出したら true。
     * OFF・権限なし・同じ版に通知済み、のときは何もせず false。
     */
    fun notifyIfNew(context: Context, info: UpdateInfo): Boolean =
        notifyIfNewDetailed(context, info) == UpdateNotifyOutcome.NOTIFIED

    /**
     * v2.5.11: 通知を出す本体。出せなかった理由も返す（バックグラウンド診断用）。
     * OFF・権限なし・同じ版に通知済み、のときは何も投稿しない。
     */
    fun notifyIfNewDetailed(context: Context, info: UpdateInfo): UpdateNotifyOutcome {
        val app = context.applicationContext ?: context
        if (!isEnabled(app)) return UpdateNotifyOutcome.DISABLED
        if (!hasPermission(app)) return UpdateNotifyOutcome.NO_PERMISSION
        val p = prefs(app)
        val lastCode = p.getInt(KEY_NOTIFIED_CODE, 0).takeIf { it > 0 }
        val lastName = p.getString(KEY_NOTIFIED_NAME, null)
        if (!UpdateNotificationPolicy.shouldNotify(info, lastCode, lastName)) {
            return UpdateNotifyOutcome.ALREADY_NOTIFIED
        }
        val manager = app.getSystemService(NotificationManager::class.java)
            ?: return UpdateNotifyOutcome.FAILED
        val posted = runCatching {
            ensureChannel(manager)
            val intent = Intent(app, MainActivity::class.java).apply {
                action = UpdateNotificationPolicy.ACTION_OPEN_UPDATE
                putExtra(UpdateNotificationPolicy.EXTRA_OPEN_UPDATE, true)
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                app,
                REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val body = UpdateNotificationPolicy.body(info.releaseNotes)
            val notification = NotificationCompat.Builder(app, UpdateNotificationPolicy.CHANNEL_ID)
                // モノクロ（白一色）のベクタ小アイコン
                .setSmallIcon(R.drawable.ic_stat_update)
                .setContentTitle(UpdateNotificationPolicy.title(info.versionName))
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .build()
            manager.notify(UpdateNotificationPolicy.NOTIFICATION_ID, notification)
            p.edit()
                .putInt(KEY_NOTIFIED_CODE, info.versionCode ?: 0)
                .putString(KEY_NOTIFIED_NAME, info.versionName)
                .putLong(KEY_NOTIFIED_AT, System.currentTimeMillis())
                .apply()
            true
        }.getOrDefault(false)
        return if (posted) UpdateNotifyOutcome.NOTIFIED else UpdateNotifyOutcome.FAILED
    }

    /**
     * v2.5.11: 診断画面の「通知テスト」。本物の更新通知と同じ `updates` チャンネル・同じ小アイコンで
     * テスト通知を1件出す（通知済みの版の記録は変えない）。通知を出せたら true。
     */
    fun notifyTest(context: Context): Boolean {
        val app = context.applicationContext ?: context
        if (!hasPermission(app)) return false
        val manager = app.getSystemService(NotificationManager::class.java) ?: return false
        return runCatching {
            ensureChannel(manager)
            val intent = Intent(app, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val pendingIntent = PendingIntent.getActivity(
                app,
                REQUEST_CODE + 1,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val notification = NotificationCompat.Builder(app, UpdateNotificationPolicy.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_update)
                .setContentTitle(UpdateNotificationPolicy.TEST_TITLE)
                .setContentText(UpdateNotificationPolicy.TEST_BODY)
                .setStyle(NotificationCompat.BigTextStyle().bigText(UpdateNotificationPolicy.TEST_BODY))
                .setContentIntent(pendingIntent)
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setCategory(NotificationCompat.CATEGORY_STATUS)
                .build()
            manager.notify(TEST_NOTIFICATION_ID, notification)
            true
        }.getOrDefault(false)
    }

    /** 更新通知チャンネルが無ければ作る（重要度は既定）。 */
    private fun ensureChannel(manager: NotificationManager) {
        if (manager.getNotificationChannel(UpdateNotificationPolicy.CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(
                    UpdateNotificationPolicy.CHANNEL_ID,
                    UpdateNotificationPolicy.CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_DEFAULT
                )
            )
        }
    }

    private fun prefs(context: Context): android.content.SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
