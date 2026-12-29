package com.umeonigiri.chargescreensaver.data

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.umeonigiri.chargescreensaver.BuildConfig
import java.util.concurrent.TimeUnit

/**
 * v2.5.5: バックグラウンドで新しい版を確認し、あれば Android 通知を送る WorkManager の Worker。
 *
 * 12時間おき（[UpdateCheckScheduler.INTERVAL_HOURS]）・ネット接続ありのときだけ動く。
 * 結果は [UpdateRepository] へも書き戻すので、アプリを開いたときの表示とも食い違わない。
 * 通信に失敗したときは次の定期実行に任せる（結果は success で返し、連続リトライで電池を減らさない）。
 */
class UpdateCheckWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val info = UpdateFetcher.fetch() ?: return Result.success()
        val available = info.takeIf {
            isUpdateAvailable(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE, it)
        }
        UpdateRepository.applyBackgroundResult(applicationContext, available)
        if (available != null) {
            UpdateNotification.notifyIfNew(applicationContext, available)
        }
        return Result.success()
    }
}

/** v2.5.5: 更新の定期チェックを WorkManager に登録する（同じ名前の仕事は KEEP で重複させない）。 */
object UpdateCheckScheduler {

    const val WORK_NAME = "chargeclock_update_check"
    const val INTERVAL_HOURS = 12L

    fun schedule(context: Context) {
        runCatching {
            val request = PeriodicWorkRequestBuilder<UpdateCheckWorker>(INTERVAL_HOURS, TimeUnit.HOURS)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .addTag(WORK_NAME)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}
