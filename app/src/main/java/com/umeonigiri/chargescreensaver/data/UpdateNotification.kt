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
object UpdateNotification {

    private const val PREFS_NAME = "chargeclock_update_notify"
    private const val KEY_NOTIFIED_CODE = "notified_version_code"
    private const val KEY_NOTIFIED_NAME = "notified_version_name"
    private const val KEY_ENABLED = "notify_enabled"
    private const val REQUEST_CODE = 5501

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
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /** 最後に通知した版（まだ通知していなければ null）。 */
    fun lastNotifiedVersionName(context: Context): String? =
        prefs(context).getString(KEY_NOTIFIED_NAME, null)

    /**
     * 新しい版が [info] のときに通知を出す。出したら true。
     * OFF・権限なし・同じ版に通知済み、のときは何もせず false。
     */
    fun notifyIfNew(context: Context, info: UpdateInfo): Boolean {
        val app = context.applicationContext ?: context
        if (!isEnabled(app)) return false
        if (!hasPermission(app)) return false
        val p = prefs(app)
        val lastCode = p.getInt(KEY_NOTIFIED_CODE, 0).takeIf { it > 0 }
        val lastName = p.getString(KEY_NOTIFIED_NAME, null)
        if (!UpdateNotificationPolicy.shouldNotify(info, lastCode, lastName)) return false
        val manager = app.getSystemService(NotificationManager::class.java) ?: return false
        val posted = runCatching {
            if (manager.getNotificationChannel(UpdateNotificationPolicy.CHANNEL_ID) == null) {
                manager.createNotificationChannel(
                    NotificationChannel(
                        UpdateNotificationPolicy.CHANNEL_ID,
                        UpdateNotificationPolicy.CHANNEL_NAME,
                        NotificationManager.IMPORTANCE_DEFAULT
                    )
                )
            }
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
                .apply()
            true
        }.getOrDefault(false)
        return posted
    }

    private fun prefs(context: Context): android.content.SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
