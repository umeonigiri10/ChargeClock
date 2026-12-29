package com.umeonigiri.chargescreensaver.data

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import com.umeonigiri.chargescreensaver.service.UpdateCheckJobService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

/**
 * v2.5.6: WorkManager をやめて Android 標準の JobScheduler に置き換えた
 * [UpdateCheckScheduler] の登録内容を Robolectric で確かめる。
 * （v2.5.5 の起動クラッシュは WorkManager + Room の R8 問題だったので、その依存が消えていることも
 *  [Class.forName] で確認する。）
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UpdateCheckSchedulerTest {

    private fun app(): Context = RuntimeEnvironment.getApplication()

    private fun jobScheduler(context: Context): JobScheduler =
        context.getSystemService(Context.JOB_SCHEDULER_SERVICE) as JobScheduler

    @Test
    fun `12時間おき・ネット接続時・ジョブID 5502 で JobService を登録する`() {
        val context = app()
        val scheduler = jobScheduler(context)
        UpdateCheckScheduler.cancel(context)

        UpdateCheckScheduler.schedule(context)

        val job = scheduler.getPendingJob(UpdateCheckScheduler.JOB_ID)
        assertNotNull("ジョブが登録されている", job)
        assertEquals(5502, UpdateCheckScheduler.JOB_ID)
        assertEquals(TimeUnit.HOURS.toMillis(12L), job!!.intervalMillis)
        assertEquals(JobInfo.NETWORK_TYPE_ANY, job.networkType)
        assertEquals(
            ComponentName(context, UpdateCheckJobService::class.java),
            job.service
        )
    }

    @Test
    fun `すでに登録済みなら schedule を何度読んでも1件のまま`() {
        val context = app()
        val scheduler = jobScheduler(context)
        UpdateCheckScheduler.cancel(context)

        UpdateCheckScheduler.schedule(context)
        UpdateCheckScheduler.schedule(context)
        UpdateCheckScheduler.schedule(context)

        val jobs = scheduler.allPendingJobs.filter { it.id == UpdateCheckScheduler.JOB_ID }
        assertEquals(1, jobs.size)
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
}
