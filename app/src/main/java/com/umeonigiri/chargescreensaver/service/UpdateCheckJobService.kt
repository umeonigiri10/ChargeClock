package com.umeonigiri.chargescreensaver.service

import android.app.job.JobParameters
import android.app.job.JobService
import com.umeonigiri.chargescreensaver.data.UpdateBackgroundCheck
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * v2.5.6: JobScheduler から呼ばれる、12時間おきのバックグラウンド更新チェック用 JobService。
 *
 * 前身の WorkManager 版（v2.5.5）は、リリースビルドの R8 が Room 生成クラスのコンストラクタを
 * 削除してしまい起動時クラッシュの原因になったため、Android 標準の JobScheduler に置き換えた。
 * 通信・通知は [UpdateBackgroundCheck] に任せ、ここでは例外を絶対に外へ出さない。
 */
class UpdateCheckJobService : JobService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onStartJob(params: JobParameters?): Boolean {
        scope.launch {
            runCatching { UpdateBackgroundCheck.run(applicationContext) }
            runCatching { jobFinished(params, false) }
        }
        return true
    }

    override fun onStopJob(params: JobParameters?): Boolean = false
}
