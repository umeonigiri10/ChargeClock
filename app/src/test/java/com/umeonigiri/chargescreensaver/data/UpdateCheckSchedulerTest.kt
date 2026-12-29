package com.umeonigiri.chargescreensaver.data

import android.Manifest
import android.app.Application
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.umeonigiri.chargescreensaver.service.UpdateCheckJobService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

/**
 * v2.5.6: WorkManager をやめて Android 標準の JobScheduler に置き換えた
 * [UpdateCheckScheduler] の登録内容を Robolectric で確かめる。
 * （v2.5.5 の起動クラッシュは WorkManager + Room の R8 問題だったので、その依存が消えていることも
 *  [Class.forName] で確認する。）
 *
 * v2.5.7 で追加:
 *  - ① 再起動後も続く persisted=true と RECEIVE_BOOT_COMPLETED 権限
 *  - ③ schedule() の戻り値チェック（RESULT_FAILURE 時のログ・persisted=false へのフォールバック）
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UpdateCheckSchedulerTest {

    private fun app(): Application = RuntimeEnvironment.getApplication().also {
        // RECEIVE_BOOT_COMPLETED は通常権限なので、実機ではインストール時に付与される。
        shadowOf(it).grantPermissions(Manifest.permission.RECEIVE_BOOT_COMPLETED)
    }

    private fun jobScheduler(context: Context): JobScheduler =
        context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler

    /** JobScheduler に渡された順に結果を返すテスト用の窓口。 */
    private class FakeJobHandle(
        private val results: List<Int>,
        private val existing: JobInfo? = null,
        private val throwOnSchedule: Boolean = false
    ) : UpdateCheckScheduler.JobHandle {
        val scheduled = mutableListOf<JobInfo>()
        var getPendingJobCalls = 0

        override fun getPendingJob(jobId: Int): JobInfo? {
            getPendingJobCalls++
            return existing
        }

        override fun schedule(jobInfo: JobInfo): Int {
            scheduled += jobInfo
            if (throwOnSchedule) throw IllegalStateException("常駐ジョブが使えない端末")
            return results.getOrElse(scheduled.size - 1) { JobScheduler.RESULT_FAILURE }
        }
    }

    private fun existingJob(persisted: Boolean): JobInfo =
        UpdateCheckScheduler.buildJobInfo(app(), persisted)

    // ---- 基本の登録内容（v2.5.6 から） ----

    @Test
    fun `15分おき・ネット接続時・ジョブID 5502 で JobService を登録する`() {
        val context = app()
        val scheduler = jobScheduler(context)
        UpdateCheckScheduler.cancel(context)

        val result = UpdateCheckScheduler.schedule(context)

        val job = scheduler.getPendingJob(UpdateCheckScheduler.JOB_ID)
        assertNotNull("ジョブが登録されている", job)
        assertEquals(5502, UpdateCheckScheduler.JOB_ID)
        assertEquals(TimeUnit.MINUTES.toMillis(15L), job!!.intervalMillis)
        assertEquals(JobInfo.getMinPeriodMillis(), job.intervalMillis)
        assertEquals(JobInfo.NETWORK_TYPE_ANY, job.networkType)
        assertEquals(
            ComponentName(context, UpdateCheckJobService::class.java),
            job.service
        )
        assertEquals(UpdateCheckScheduler.ScheduleResult.SUCCESS, result)
    }

    @Test
    fun `すでに登録済みなら schedule を何度読んでも1件のまま`() {
        val context = app()
        val scheduler = jobScheduler(context)
        UpdateCheckScheduler.cancel(context)

        UpdateCheckScheduler.schedule(context)
        val second = UpdateCheckScheduler.schedule(context)
        UpdateCheckScheduler.schedule(context)

        val jobs = scheduler.allPendingJobs.filter { it.id == UpdateCheckScheduler.JOB_ID }
        assertEquals(1, jobs.size)
        assertEquals(UpdateCheckScheduler.ScheduleResult.ALREADY_SCHEDULED, second)
    }

    @Test
    fun `cancel で登録を取り消せる`() {
        val context = app()
        val scheduler = jobScheduler(context)

        UpdateCheckScheduler.schedule(context)
        assertNotNull(scheduler.getPendingJob(UpdateCheckScheduler.JOB_ID))

        UpdateCheckScheduler.cancel(context)
        assertNull(scheduler.getPendingJob(UpdateCheckScheduler.JOB_ID))
    }

    @Test
    fun `schedule は例外を出さない`() {
        // 何度呼んでも例外を投げず、アプリの起動を邪魔しないこと。
        val context = app()
        UpdateCheckScheduler.schedule(context)
        UpdateCheckScheduler.schedule(context.applicationContext ?: context)
    }

    @Test
    fun `WorkManager と Room の依存は APK に入っていない`() {
        // v2.5.5 で起動クラッシュを起こした WorkManager / Room がクラスパスから消えたことを確かめる。
        val missing = listOf(
            "androidx.work.WorkManager",
            "androidx.work.WorkManagerInitializer",
            "androidx.room.Room"
        ).filter { name ->
            runCatching { Class.forName(name) }.isSuccess
        }
        assertEquals("WorkManager / Room が残っていない", emptyList<String>(), missing)
    }

    // ---- ① 再起動後も継続（persisted） ----

    @Test
    fun `登録するジョブは persisted が有効になっている`() {
        val context = app()
        val scheduler = jobScheduler(context)
        UpdateCheckScheduler.cancel(context)

        UpdateCheckScheduler.schedule(context)

        val job = scheduler.getPendingJob(UpdateCheckScheduler.JOB_ID)
        assertNotNull(job)
        assertTrue("端末の再起動後も続けるため isPersisted が true", job!!.isPersisted)
    }

    @Test
    fun `RECEIVE_BOOT_COMPLETED がマニフェストに宣言され許可されている`() {
        val context = app()
        val packageInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS
        )
        val requested = packageInfo.requestedPermissions?.toList().orEmpty()
        assertTrue(
            "RECEIVE_BOOT_COMPLETED が宣言されている: $requested",
            requested.contains(Manifest.permission.RECEIVE_BOOT_COMPLETED)
        )
        // persisted ジョブには RECEIVE_BOOT_COMPLETED の許可が必要（通常権限なのでインストール時に付与）。
        assertEquals(
            PackageManager.PERMISSION_GRANTED,
            context.checkSelfPermission(Manifest.permission.RECEIVE_BOOT_COMPLETED)
        )
    }

    @Test
    fun `persisted を指定した JobInfo は isPersisted が一致する`() {
        val context = app()

        assertTrue(UpdateCheckScheduler.buildJobInfo(context, persisted = true).isPersisted)
        assertFalse(UpdateCheckScheduler.buildJobInfo(context, persisted = false).isPersisted)
    }

    @Test
    fun `persisted=false のジョブが残っていれば persisted=true へ再登録する`() {
        val context = app()
        val fake = FakeJobHandle(
            results = listOf(JobScheduler.RESULT_SUCCESS),
            existing = existingJob(persisted = false)
        )

        val result = UpdateCheckScheduler.scheduleWith(context, fake)

        assertEquals(UpdateCheckScheduler.ScheduleResult.SUCCESS, result)
        assertEquals(1, fake.scheduled.size)
        assertTrue(fake.scheduled[0].isPersisted)
        assertEquals(UpdateCheckScheduler.JOB_ID, fake.scheduled[0].id)
    }

    @Test
    fun `すでに persisted=true のジョブがあれば schedule を呼ばない`() {
        val context = app()
        val fake = FakeJobHandle(
            results = listOf(JobScheduler.RESULT_SUCCESS),
            existing = existingJob(persisted = true)
        )

        val result = UpdateCheckScheduler.scheduleWith(context, fake)

        assertEquals(UpdateCheckScheduler.ScheduleResult.ALREADY_SCHEDULED, result)
        assertTrue(fake.scheduled.isEmpty())
    }

    // ---- ③ 予約結果の確認とフォールバック ----

    @Test
    fun `persisted=true が RESULT_FAILURE なら persisted=false で再登録して SUCCESS_FALLBACK`() {
        val context = app()
        val fake = FakeJobHandle(
            results = listOf(JobScheduler.RESULT_FAILURE, JobScheduler.RESULT_SUCCESS)
        )

        val result = UpdateCheckScheduler.scheduleWith(context, fake)

        assertEquals(UpdateCheckScheduler.ScheduleResult.SUCCESS_FALLBACK, result)
        assertEquals("persisted=true → persisted=false の2回登録を試みる", 2, fake.scheduled.size)
        assertTrue("1回目は persisted=true", fake.scheduled[0].isPersisted)
        assertFalse("2回目は persisted=false のフォールバック", fake.scheduled[1].isPersisted)
        assertEquals(UpdateCheckScheduler.JOB_ID, fake.scheduled[1].id)
        assertEquals(TimeUnit.MINUTES.toMillis(15L), fake.scheduled[1].intervalMillis)
        assertEquals(JobInfo.NETWORK_TYPE_ANY, fake.scheduled[1].networkType)
    }

    @Test
    fun `persisted=true が例外でも persisted=false へフォールバックして投げない`() {
        val context = app()
        val throwing = object : UpdateCheckScheduler.JobHandle {
            val scheduled = mutableListOf<JobInfo>()
            var calls = 0
            override fun getPendingJob(jobId: Int): JobInfo? = null
            override fun schedule(jobInfo: JobInfo): Int {
                calls++
                scheduled += jobInfo
                if (calls == 1) throw IllegalArgumentException("persisted 未許可")
                return JobScheduler.RESULT_SUCCESS
            }
        }

        val result = UpdateCheckScheduler.scheduleWith(context, throwing)

        assertEquals(UpdateCheckScheduler.ScheduleResult.SUCCESS_FALLBACK, result)
        assertEquals(2, throwing.scheduled.size)
        assertTrue(throwing.scheduled[0].isPersisted)
        assertFalse(throwing.scheduled[1].isPersisted)
    }

    @Test
    fun `persisted もフォールバックも失敗したら FAILED を返す`() {
        val context = app()
        val fake = FakeJobHandle(
            results = listOf(JobScheduler.RESULT_FAILURE, JobScheduler.RESULT_FAILURE)
        )

        val result = UpdateCheckScheduler.scheduleWith(context, fake)

        assertEquals(UpdateCheckScheduler.ScheduleResult.FAILED, result)
        assertEquals(2, fake.scheduled.size)
    }

    @Test
    fun `JobScheduler が RESULT_FAILURE を返す端末では登録されず FAILED`() {
        val context = app()
        val scheduler = jobScheduler(context)
        UpdateCheckScheduler.cancel(context)
        shadowOf(scheduler).failOnJob(UpdateCheckScheduler.JOB_ID)

        val result = UpdateCheckScheduler.schedule(context)

        assertEquals(UpdateCheckScheduler.ScheduleResult.FAILED, result)
        assertNull(scheduler.getPendingJob(UpdateCheckScheduler.JOB_ID))
    }

    // ---- v2.5.9: 15分おきへの差し替え ----

    @Test
    fun `旧版の12時間おきで登録済みのジョブは15分おきへ差し替える`() {
        val context = app()
        val old12h = JobInfo.Builder(
            UpdateCheckScheduler.JOB_ID,
            ComponentName(context, UpdateCheckJobService::class.java)
        )
            .setPeriodic(TimeUnit.HOURS.toMillis(12L))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPersisted(true)
            .build()
        val fake = FakeJobHandle(
            results = listOf(JobScheduler.RESULT_SUCCESS),
            existing = old12h
        )

        val result = UpdateCheckScheduler.scheduleWith(context, fake)

        assertEquals(UpdateCheckScheduler.ScheduleResult.SUCCESS, result)
        assertEquals("12時間おきの既存ジョブを残さず1件だけ登録し直す", 1, fake.scheduled.size)
        assertEquals(TimeUnit.MINUTES.toMillis(15L), fake.scheduled[0].intervalMillis)
        assertTrue(fake.scheduled[0].isPersisted)
        assertEquals(UpdateCheckScheduler.JOB_ID, fake.scheduled[0].id)
    }

    @Test
    fun `実機のJobSchedulerでも旧12時間ジョブが15分おきに置き換わる`() {
        val context = app()
        val scheduler = jobScheduler(context)
        UpdateCheckScheduler.cancel(context)
        val old12h = JobInfo.Builder(
            UpdateCheckScheduler.JOB_ID,
            ComponentName(context, UpdateCheckJobService::class.java)
        )
            .setPeriodic(TimeUnit.HOURS.toMillis(12L))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPersisted(true)
            .build()
        scheduler.schedule(old12h)
        assertEquals(TimeUnit.HOURS.toMillis(12L), scheduler.getPendingJob(UpdateCheckScheduler.JOB_ID)!!.intervalMillis)

        val result = UpdateCheckScheduler.schedule(context)

        val job = scheduler.getPendingJob(UpdateCheckScheduler.JOB_ID)
        assertNotNull(job)
        assertEquals(UpdateCheckScheduler.ScheduleResult.SUCCESS, result)
        assertEquals(TimeUnit.MINUTES.toMillis(15L), job!!.intervalMillis)
        assertEquals(JobInfo.getMinPeriodMillis(), job.intervalMillis)
        assertEquals(
            1,
            scheduler.allPendingJobs.count { it.id == UpdateCheckScheduler.JOB_ID }
        )
    }

    // ---- v2.5.11: 診断（予約状態と予約結果の記録） ----

    @Test
    fun `pendingStatus は未予約なら scheduled=false で 予約後は15分おき persisted=true`() {
        val context = app()
        val scheduler = jobScheduler(context)
        UpdateCheckScheduler.cancel(context)

        val before = UpdateCheckScheduler.pendingStatus(context)
        assertFalse(before.scheduled)

        UpdateCheckScheduler.schedule(context)

        val after = UpdateCheckScheduler.pendingStatus(context)
        assertTrue(after.scheduled)
        assertEquals(15L, after.intervalMinutes)
        assertEquals(true, after.persisted)
        assertEquals(JobInfo.NETWORK_TYPE_ANY, after.networkType)
    }

    @Test
    fun `schedule は直近の予約結果を診断へ記録する`() {
        val context = app()
        val scheduler = jobScheduler(context)
        UpdateCheckScheduler.cancel(context)
        context.getSharedPreferences("chargeclock_update_diag", Context.MODE_PRIVATE)
            .edit().clear().commit()

        val result = UpdateCheckScheduler.schedule(context)

        val snap = UpdateDiagnostics.snapshot(context)
        assertEquals(result.name, snap.lastScheduleResult)
        assertTrue(snap.lastScheduleAtMs > 0L)
    }

    @Test
    fun `旧版の1時間おきで登録済みのジョブも15分おきへ差し替える`() {
        val context = app()
        val old1h = JobInfo.Builder(
            UpdateCheckScheduler.JOB_ID,
            ComponentName(context, UpdateCheckJobService::class.java)
        )
            .setPeriodic(TimeUnit.HOURS.toMillis(1L))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPersisted(true)
            .build()
        val fake = FakeJobHandle(
            results = listOf(JobScheduler.RESULT_SUCCESS),
            existing = old1h
        )

        val result = UpdateCheckScheduler.scheduleWith(context, fake)

        assertEquals(UpdateCheckScheduler.ScheduleResult.SUCCESS, result)
        assertEquals(1, fake.scheduled.size)
        assertEquals(TimeUnit.MINUTES.toMillis(15L), fake.scheduled[0].intervalMillis)
    }

    // ---- v2.5.14: 予約失敗の詳細（戻り値・例外クラス名・メッセージ）と復帰時の再試行 ----

    @Test
    fun `両方 RESULT_FAILURE のとき persisted=true と false の戻り値を詳細に記録する`() {
        val context = app()
        context.getSharedPreferences("chargeclock_update_diag", Context.MODE_PRIVATE)
            .edit().clear().commit()
        val fake = FakeJobHandle(
            results = listOf(JobScheduler.RESULT_FAILURE, JobScheduler.RESULT_FAILURE)
        )
        val attempt = UpdateCheckScheduler.ScheduleAttempt()

        val result = UpdateCheckScheduler.scheduleWith(context, fake, attempt)

        assertEquals(UpdateCheckScheduler.ScheduleResult.FAILED, result)
        assertEquals("失敗（戻り値 RESULT_FAILURE=0）", attempt.persistedDetail?.describe())
        assertEquals("失敗（戻り値 RESULT_FAILURE=0）", attempt.fallbackDetail?.describe())
        assertFalse(attempt.persistedDetail!!.succeeded)
        assertFalse(attempt.fallbackDetail!!.succeeded)
    }

    @Test
    fun `例外を投げたときは例外クラス名とメッセージを記録する` () {
        val context = app()
        val throwing = object : UpdateCheckScheduler.JobHandle {
            override fun getPendingJob(jobId: Int): JobInfo? = null
            override fun schedule(jobInfo: JobInfo): Int =
                throw IllegalArgumentException("Requested job cannot be persisted")
        }

        val attempt = UpdateCheckScheduler.ScheduleAttempt()
        val result = UpdateCheckScheduler.scheduleWith(context, throwing, attempt)

        assertEquals(UpdateCheckScheduler.ScheduleResult.FAILED, result)
        val detail = attempt.persistedDetail!!
        assertEquals(1, fakeNullCount(detail.resultCode))
        assertEquals("IllegalArgumentException", detail.errorClassName)
        assertEquals("Requested job cannot be persisted", detail.errorMessage)
        assertTrue(detail.describe().contains("例外 IllegalArgumentException"))
        assertTrue(detail.describe().contains("Requested job cannot be persisted"))
        assertEquals("IllegalArgumentException", attempt.fallbackDetail?.errorClassName)
    }

    private fun fakeNullCount(code: Int?): Int = if (code == null) 1 else 0

    @Test
    fun `persisted=true が成功したら成功の詳細だけが入る`() {
        val context = app()
        val fake = FakeJobHandle(results = listOf(JobScheduler.RESULT_SUCCESS))
        val attempt = UpdateCheckScheduler.ScheduleAttempt()

        val result = UpdateCheckScheduler.scheduleWith(context, fake, attempt)

        assertEquals(UpdateCheckScheduler.ScheduleResult.SUCCESS, result)
        assertEquals("成功（RESULT_SUCCESS=1）", attempt.persistedDetail?.describe())
        assertNull(attempt.fallbackDetail)
    }

    @Test
    fun `schedule は失敗の詳細ときっかけを診断へ記録する`() {
        val context = app()
        val scheduler = jobScheduler(context)
        UpdateCheckScheduler.cancel(context)
        context.getSharedPreferences("chargeclock_update_diag", Context.MODE_PRIVATE)
            .edit().clear().commit()
        shadowOf(scheduler).failOnJob(UpdateCheckScheduler.JOB_ID)

        val result = UpdateCheckScheduler.schedule(context, UpdateCheckScheduler.TRIGGER_RESUME)

        assertEquals(UpdateCheckScheduler.ScheduleResult.FAILED, result)
        val snap = UpdateDiagnostics.snapshot(context)
        assertEquals(UpdateCheckScheduler.ScheduleResult.FAILED.name, snap.lastScheduleResult)
        assertTrue(snap.lastSchedulePersistedDetail.orEmpty().contains("RESULT_FAILURE"))
        assertTrue(snap.lastScheduleFallbackDetail.orEmpty().contains("RESULT_FAILURE"))
        assertEquals(UpdateCheckScheduler.TRIGGER_RESUME, snap.lastScheduleTrigger)
    }

    @Test
    fun `ensureScheduledOnResume は予約済みなら何もせず未予約なら復帰時として再登録する`() {
        val context = app()
        val scheduler = jobScheduler(context)
        UpdateCheckScheduler.cancel(context)
        context.getSharedPreferences("chargeclock_update_diag", Context.MODE_PRIVATE)
            .edit().clear().commit()

        // 未予約 → 復帰時に再登録する。
        val first = UpdateCheckScheduler.ensureScheduledOnResume(context)
        assertEquals(UpdateCheckScheduler.ScheduleResult.SUCCESS, first)
        assertEquals(UpdateCheckScheduler.TRIGGER_RESUME, UpdateDiagnostics.snapshot(context).lastScheduleTrigger)
        val scheduledAt = UpdateDiagnostics.snapshot(context).lastScheduleAtMs
        assertTrue(scheduledAt > 0L)

        // 予約済み → 何もしない（診断の時刻も変わらない）。
        val second = UpdateCheckScheduler.ensureScheduledOnResume(context)
        assertNull(second)
        assertEquals(scheduledAt, UpdateDiagnostics.snapshot(context).lastScheduleAtMs)
    }
}
