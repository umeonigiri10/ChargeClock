package com.umeonigiri.chargescreensaver.data

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import com.umeonigiri.chargescreensaver.BuildConfig
import com.umeonigiri.chargescreensaver.service.UpdateCheckJobService
import java.util.concurrent.TimeUnit

/**
 * v2.5.5 / v2.5.6: 12時間おきのバックグラウンド更新チェックを JobScheduler に登録する。
 *
 * v2.5.5 では WorkManager（androidx.work + Room）を使っていたが、リリースビルドの R8 が
 * Room の生成する `androidx.work.impl.WorkDatabase_Impl` のコンストラクタを削除してしまい、
 * 起動時（androidx.startup の WorkManagerInitializer）に Room のデータベース生成が
 * RuntimeException で失敗してアプリが起動直後にクラッシュしていた。
 * v2.5.6 では WorkManager / Room への依存を外し、Android 標準の JobScheduler だけで
 * 同じ「12時間おき・ネット接続時の更新チェック」を行う。
 *
 * ここでの失敗はすべて握りつぶし、アプリ本体の起動を絶対に止めない。
 */
object UpdateCheckScheduler {

    /** JobScheduler に登録するジョブの ID（値を変えない）。 */
    const val JOB_ID = 5502

    /** 定期チェックの間隔（時間）。 */
    const val INTERVAL_HOURS = 12L

    /** 同じ内容の定期ジョブを登録する（すでに登録済みなら触らない）。 */
    fun schedule(context: Context) {
        runCatching {
            val appContext = context.applicationContext ?: context
            val scheduler =
                appContext.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            // すでに同じジョブがあれば再登録しない（アプリを開くたびに12時間のカウントをリセットしない）。
            if (scheduler.getPendingJob(JOB_ID) != null) return
            val component = ComponentName(appContext, UpdateCheckJobService::class.java)
            val job = JobInfo.Builder(JOB_ID, component)
                .setPeriodic(TimeUnit.HOURS.toMillis(INTERVAL_HOURS))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                .build()
            scheduler.schedule(job)
        }
    }

    /** 登録済みの定期ジョブを取り消す。 */
    fun cancel(context: Context) {
        runCatching {
            val appContext = context.applicationContext ?: context
            val scheduler =
                appContext.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler ?: return
            scheduler.cancel(JOB_ID)
        }
    }
}

/**
 * v2.5.6: バックグラウンドの定期チェック1回分の中身。
 *
 * 新しい版の情報を取得し（[UpdateFetcher]）、今の版より新しければ [UpdateRepository] へ
 * 書き戻して [UpdateNotification] で通知する。通信失敗・権限なしを含め、例外は外へ出さない。
 *
 * @return 新しい版が見つかったときだけその情報、無ければ null。
 */
object UpdateBackgroundCheck {

    fun run(context: Context): UpdateInfo? = runCatching {
        val appContext = context.applicationContext ?: context
        val info = UpdateFetcher.fetch() ?: return@runCatching null
        val available = info.takeIf {
            isUpdateAvailable(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE, it)
        }
        UpdateRepository.applyBackgroundResult(appContext, available)
        if (available != null) {
            UpdateNotification.notifyIfNew(appContext, available)
        }
        available
    }.getOrNull()
}
