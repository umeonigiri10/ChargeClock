package com.umeonigiri.chargescreensaver.data

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * v2.5.11: 更新通知が「なぜ届かなかったか」を診断できるようにした変更の検証。
 *  - [UpdateNotification.notifyIfNewDetailed] の結果（NOTIFIED / DISABLED / NO_PERMISSION /
 *    ALREADY_NOTIFIED）と、その理由が SharedPreferences の通知済み版を汚さないこと
 *  - [UpdateNotification.notifyTest]（通知テスト）が本物とは別 ID で出ること
 *  - [UpdateDiagnostics] の記録・読み戻しとラベル
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UpdateDiagnosticsTest {

    private fun app(): Application = RuntimeEnvironment.getApplication()

    private fun info(versionName: String, versionCode: Int?) = UpdateInfo(
        versionName = versionName,
        versionCode = versionCode,
        releaseNotes = "変更点の1行目",
        downloadUrl = "https://example.test/ChargeClock-v$versionName.apk"
    )

    private fun notificationManager(context: Context): NotificationManager =
        context.getSystemService(NotificationManager::class.java)

    @Before
    fun resetStores() {
        val context = app()
        UpdateNotification.setEnabled(context, true)
        context.getSharedPreferences("chargeclock_update_notify", Context.MODE_PRIVATE)
            .edit().clear().commit()
        context.getSharedPreferences("chargeclock_update_diag", Context.MODE_PRIVATE)
            .edit().clear().commit()
    }

    @Test
    fun `通知OFFなら DISABLED を返し通知を出さない`() {
        val context = app()
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        UpdateNotification.setEnabled(context, false)

        val outcome = UpdateNotification.notifyIfNewDetailed(context, info("2.5.11", 202))

        assertEquals(UpdateNotifyOutcome.DISABLED, outcome)
        assertEquals(0, shadowOf(notificationManager(context)).size())
        assertEquals(0, UpdateNotification.lastNotifiedVersionCode(context))
    }

    @Test
    fun `POST_NOTIFICATIONS が未許可なら NO_PERMISSION を返し通知済みに記録しない`() {
        val context = app()
        // Robolectric は既定で危険権限を許可しない（実機の未許可と同じ）。
        assertFalse(UpdateNotification.hasRuntimePermission(context))

        val outcome = UpdateNotification.notifyIfNewDetailed(context, info("2.5.11", 202))

        assertEquals(UpdateNotifyOutcome.NO_PERMISSION, outcome)
        assertEquals(0, shadowOf(notificationManager(context)).size())
        assertEquals(0, UpdateNotification.lastNotifiedVersionCode(context))
        assertNull(UpdateNotification.lastNotifiedVersionName(context))
    }

    @Test
    fun `新着を通知したら NOTIFIED で updates チャンネルに 5501 で出し同じ版は ALREADY_NOTIFIED`() {
        val context = app()
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val manager = notificationManager(context)

        val first = UpdateNotification.notifyIfNewDetailed(context, info("2.5.11", 202))

        assertEquals(UpdateNotifyOutcome.NOTIFIED, first)
        assertNotNull(shadowOf(manager).getNotification(UpdateNotificationPolicy.NOTIFICATION_ID))
        assertNotNull(manager.getNotificationChannel(UpdateNotificationPolicy.CHANNEL_ID))
        assertEquals(202, UpdateNotification.lastNotifiedVersionCode(context))
        assertEquals("2.5.11", UpdateNotification.lastNotifiedVersionName(context))
        assertEquals(UpdateNotificationPolicy.CHANNEL_ID, shadowOf(manager).getNotification(
            UpdateNotificationPolicy.NOTIFICATION_ID
        ).channelId)

        // 同じ版をもう一度 → 二度通知しない
        val second = UpdateNotification.notifyIfNewDetailed(context, info("2.5.11", 202))
        assertEquals(UpdateNotifyOutcome.ALREADY_NOTIFIED, second)

        // さらに新しい版 → また通知する
        val third = UpdateNotification.notifyIfNewDetailed(context, info("2.5.12", 203))
        assertEquals(UpdateNotifyOutcome.NOTIFIED, third)
        assertEquals(203, UpdateNotification.lastNotifiedVersionCode(context))
    }

    @Test
    fun `通知テストは本物と同じチャンネルへ別 ID で出し通知済みの版は変えない`() {
        val context = app()
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        val posted = UpdateNotification.notifyTest(context)

        assertTrue(posted)
        val manager = notificationManager(context)
        assertNotNull(shadowOf(manager).getNotification(UpdateNotification.TEST_NOTIFICATION_ID))
        assertNull(shadowOf(manager).getNotification(UpdateNotificationPolicy.NOTIFICATION_ID))
        val testNotification = shadowOf(manager).getNotification(UpdateNotification.TEST_NOTIFICATION_ID)
        assertEquals(UpdateNotificationPolicy.CHANNEL_ID, testNotification.channelId)
        assertEquals(0, UpdateNotification.lastNotifiedVersionCode(context))
        assertEquals(UpdateNotificationPolicy.TEST_TITLE, testNotification.extras.getString("android.title"))
    }

    @Test
    fun `通知テストは許可が無ければ false を返して何も出さない`() {
        val context = app()

        assertFalse(UpdateNotification.notifyTest(context))
        assertEquals(0, shadowOf(notificationManager(context)).size())
    }

    @Test
    fun `通知の結果は診断結果へ対応づく`() {
        assertEquals(UpdateBackgroundOutcome.UPDATE_AVAILABLE, UpdateDiagnostics.fromNotifyOutcome(UpdateNotifyOutcome.NOTIFIED))
        assertEquals(UpdateBackgroundOutcome.NOTIFY_DISABLED, UpdateDiagnostics.fromNotifyOutcome(UpdateNotifyOutcome.DISABLED))
        assertEquals(UpdateBackgroundOutcome.NOTIFY_NO_PERMISSION, UpdateDiagnostics.fromNotifyOutcome(UpdateNotifyOutcome.NO_PERMISSION))
        assertEquals(UpdateBackgroundOutcome.NOTIFY_ALREADY, UpdateDiagnostics.fromNotifyOutcome(UpdateNotifyOutcome.ALREADY_NOTIFIED))
        assertEquals(UpdateBackgroundOutcome.NOTIFY_FAILED, UpdateDiagnostics.fromNotifyOutcome(UpdateNotifyOutcome.FAILED))
    }

    @Test
    fun `診断は最終実行時刻と結果を保存して読み戻せる`() {
        val context = app()
        assertNull(UpdateDiagnostics.snapshot(context).lastOutcome)
        assertEquals(0L, UpdateDiagnostics.snapshot(context).lastRunAtMs)

        UpdateDiagnostics.recordBackgroundRun(
            context,
            UpdateBackgroundOutcome.NOTIFY_NO_PERMISSION,
            versionName = "2.5.12",
            versionCode = 203,
            atMs = 1_700_000_000_000L
        )
        UpdateDiagnostics.recordScheduleResult(
            context,
            UpdateCheckScheduler.ScheduleResult.SUCCESS_FALLBACK,
            atMs = 1_700_000_100_000L
        )

        val snap = UpdateDiagnostics.snapshot(context)
        assertEquals(1_700_000_000_000L, snap.lastRunAtMs)
        assertEquals(UpdateBackgroundOutcome.NOTIFY_NO_PERMISSION, snap.lastOutcome)
        assertEquals("2.5.12", snap.lastFoundVersionName)
        assertEquals(203, snap.lastFoundVersionCode)
        assertEquals(UpdateCheckScheduler.ScheduleResult.SUCCESS_FALLBACK.name, snap.lastScheduleResult)
        assertEquals(1_700_000_100_000L, snap.lastScheduleAtMs)
    }

    @Test
    fun `v2_5_14 予約の詳細ときっかけとアプリ内チェックの通知結果を保存して読み戻せる`() {
        val context = app()

        UpdateDiagnostics.recordScheduleResult(
            context,
            UpdateCheckScheduler.ScheduleResult.FAILED,
            persistedDetail = "失敗（例外 IllegalArgumentException: persisted 未許可）",
            fallbackDetail = "失敗（戻り値 RESULT_FAILURE=0）",
            trigger = UpdateCheckScheduler.TRIGGER_APP_START,
            atMs = 1_700_000_200_000L
        )
        UpdateDiagnostics.recordInAppRun(
            context,
            UpdateBackgroundOutcome.NOTIFY_ALREADY,
            versionName = "2.5.15",
            versionCode = 206,
            atMs = 1_700_000_300_000L
        )

        val snap = UpdateDiagnostics.snapshot(context)
        assertEquals("失敗（例外 IllegalArgumentException: persisted 未許可）", snap.lastSchedulePersistedDetail)
        assertEquals("失敗（戻り値 RESULT_FAILURE=0）", snap.lastScheduleFallbackDetail)
        assertEquals(UpdateCheckScheduler.TRIGGER_APP_START, snap.lastScheduleTrigger)
        assertEquals(1_700_000_300_000L, snap.lastInAppAtMs)
        assertEquals(UpdateBackgroundOutcome.NOTIFY_ALREADY, snap.lastInAppOutcome)
        assertEquals("2.5.15", snap.lastInAppVersionName)
        assertEquals(206, snap.lastInAppVersionCode)
        // バックグラウンド側の記録とは別枠で、互いに混ざらない。
        assertEquals(0L, snap.lastRunAtMs)
        assertNull(snap.lastOutcome)
    }

    @Test
    fun `v2_5_14 通知を発行した時刻を記録し通知テストでは更新しない`() {
        val context = app()
        shadowOf(context).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        assertEquals(0L, UpdateNotification.lastNotifiedAtMs(context))

        val outcome = UpdateNotification.notifyIfNewDetailed(context, info("2.5.14", 205))
        assertEquals(UpdateNotifyOutcome.NOTIFIED, outcome)
        val postedAt = UpdateNotification.lastNotifiedAtMs(context)
        assertTrue(postedAt > 0L)

        // テスト通知では「最後に通知を発行した時刻」を変えない。
        assertTrue(UpdateNotification.notifyTest(context))
        assertEquals(postedAt, UpdateNotification.lastNotifiedAtMs(context))
    }

    @Test
    fun `v2_5_14 通知OFFや権限なしでは通知発行時刻を記録しない`() {
        val context = app()
        // 通知OFF
        UpdateNotification.setEnabled(context, false)
        assertEquals(UpdateNotifyOutcome.DISABLED, UpdateNotification.notifyIfNewDetailed(context, info("2.5.14", 205)))
        assertEquals(0L, UpdateNotification.lastNotifiedAtMs(context))

        // 権限なし
        UpdateNotification.setEnabled(context, true)
        assertEquals(UpdateNotifyOutcome.NO_PERMISSION, UpdateNotification.notifyIfNewDetailed(context, info("2.5.14", 205)))
        assertEquals(0L, UpdateNotification.lastNotifiedAtMs(context))
    }

    @Test
    fun `診断の結果ラベルはどの結果も空でなく互いに区別できる`() {
        val labels = UpdateBackgroundOutcome.entries.map { UpdateDiagnostics.outcomeLabel(it) }
        assertTrue(labels.all { it.isNotBlank() })
        assertEquals(labels.size, labels.toSet().size)
        assertEquals("まだ実行されていません", UpdateDiagnostics.outcomeLabel(null))
        assertTrue(UpdateDiagnostics.outcomeLabel(UpdateBackgroundOutcome.FETCH_FAILED).contains("エラー"))
        assertTrue(UpdateDiagnostics.outcomeLabel(UpdateBackgroundOutcome.NOTIFY_NO_PERMISSION).contains("権限"))
        assertTrue(UpdateDiagnostics.outcomeLabel(UpdateBackgroundOutcome.UP_TO_DATE).contains("新着なし"))
        assertTrue(UpdateDiagnostics.outcomeLabel(UpdateBackgroundOutcome.UPDATE_AVAILABLE).contains("新着あり"))

        val scheduleLabels = UpdateCheckScheduler.ScheduleResult.entries.map {
            UpdateDiagnostics.scheduleResultLabel(it.name)
        }
        assertTrue(scheduleLabels.all { it.isNotBlank() && it != "未記録" })
        assertEquals("未記録", UpdateDiagnostics.scheduleResultLabel(null))
        assertEquals("未記録", UpdateDiagnostics.scheduleResultLabel("UNKNOWN"))
    }

    @Test
    fun `ジョブ予約の説明は未予約と予約済みで変わる`() {
        val notScheduled = UpdateCheckScheduler.describeStatus(UpdateCheckScheduler.PendingJobStatus(false))
        assertTrue(notScheduled.contains("未予約"))

        val scheduled = UpdateCheckScheduler.describeStatus(
            UpdateCheckScheduler.PendingJobStatus(
                scheduled = true,
                intervalMinutes = 15,
                persisted = true,
                networkType = android.app.job.JobInfo.NETWORK_TYPE_ANY
            )
        )
        assertTrue(scheduled.contains("予約済み"))
        assertTrue(scheduled.contains("15分おき"))
        assertTrue(scheduled.contains("再起動後も継続"))
        assertTrue(scheduled.contains("ネット接続時"))
        assertNotEquals(notScheduled, scheduled)

        val ephemeral = UpdateCheckScheduler.describeStatus(
            UpdateCheckScheduler.PendingJobStatus(true, 15, false, android.app.job.JobInfo.NETWORK_TYPE_ANY)
        )
        assertTrue(ephemeral.contains("再起動で消える"))
    }
}
