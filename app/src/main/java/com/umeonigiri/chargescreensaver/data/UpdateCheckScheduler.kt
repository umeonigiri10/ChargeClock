package com.umeonigiri.chargescreensaver.data

import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.Context
import android.util.Log
import com.umeonigiri.chargescreensaver.BuildConfig
import com.umeonigiri.chargescreensaver.service.UpdateCheckJobService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

/**
 * v2.5.5 / v2.5.6: バックグラウンド更新チェックを JobScheduler に登録する（v2.5.9 から1時間おき）。
 *
 * v2.5.5 では WorkManager（androidx.work + Room）を使っていたが、リリースビルドの R8 が
 * Room の生成する `androidx.work.impl.WorkDatabase_Impl` のコンストラクタを削除してしまい、
 * 起動時（androidx.startup の WorkManagerInitializer）に Room のデータベース生成が
 * RuntimeException で失敗してアプリが起動直後にクラッシュしていた。
 * v2.5.6 では WorkManager / Room への依存を外し、Android 標準の JobScheduler だけで
 * 同じ「定期・ネット接続時の更新チェック」を行う（間隔は v2.5.9 で 12時間 → 15分＝OS の下限）。
 *
 * v2.5.7:
 *  - ① 端末の再起動後も続くよう `setPersisted(true)` を付ける（RECEIVE_BOOT_COMPLETED が必要）。
 *    端末によって persisted が使えない場合に備え、失敗したら `setPersisted(false)` へフォールバックする。
 *  - ③ `jobScheduler.schedule()` の戻り値（RESULT_SUCCESS / RESULT_FAILURE）を必ず確認し、
 *    成功・フォールバック成功・失敗を [ScheduleResult] とログで確かめられるようにする。
 *
 * v2.5.14: 実機（Android 17・v2.5.12）で「ジョブ予約: 未予約・直近の予約結果: 失敗」となり、
 *   persisted=true も persisted=false も登録できなかった。原因を切り分けられるよう、
 *   ① 各試行の戻り値・例外クラス名・メッセージを [ScheduleAttemptDetail] に残して診断へ記録し、
 *   ② アプリ起動時（onCreate）に加えて復帰時（onResume）にも未予約なら再登録を試みる。
 *
 * ここでの失敗はすべて握りつぶし、アプリ本体の起動を絶対に止めない。
 */
object UpdateCheckScheduler {

    /** JobScheduler に登録するジョブの ID（値を変えない）。 */
    const val JOB_ID = 5502

    /** v2.5.14: 診断画面に出す、予約を試みたきっかけ。 */
    const val TRIGGER_APP_START = "アプリ起動時"
    const val TRIGGER_RESUME = "復帰時"

    /** v2.5.14: 1回の登録試行（persisted=true / persisted=false それぞれ）の生の結果。 */
    data class ScheduleAttemptDetail(
        val persisted: Boolean,
        val resultCode: Int? = null,
        val errorClassName: String? = null,
        val errorMessage: String? = null
    ) {
        /** 戻り値が RESULT_SUCCESS だった。 */
        val succeeded: Boolean get() = resultCode == JobScheduler.RESULT_SUCCESS

        /** 診断画面・記録用の日本語表現（戻り値の名前と数値、または例外クラス名とメッセージ）。 */
        fun describe(): String = when {
            succeeded -> "成功（RESULT_SUCCESS=1）"
            resultCode != null -> "失敗（戻り値 ${resultCodeName(resultCode)}=$resultCode）"
            else -> "失敗（例外 ${errorClassName ?: "不明"}: ${errorMessage ?: "メッセージなし"}）"
        }

        companion object {
            fun resultCodeName(code: Int): String = when (code) {
                JobScheduler.RESULT_SUCCESS -> "RESULT_SUCCESS"
                JobScheduler.RESULT_FAILURE -> "RESULT_FAILURE"
                else -> "不明な戻り値"
            }
        }
    }

    /** v2.5.14: [schedule] / [scheduleWith] が試した2回分（persisted=true とフォールバック）の詳細を受け渡す箱。 */
    class ScheduleAttempt {
        var persistedDetail: ScheduleAttemptDetail? = null
        var fallbackDetail: ScheduleAttemptDetail? = null
    }

    /**
     * 定期チェックの間隔（分）。
     *
     * v2.5.9: 12時間 → 15分。Android `JobScheduler` の定期実行の下限は
     * `JobInfo.getMinPeriodMillis()` = 15分（900_000ms）で、それより短くは設定できない。
     */
    const val INTERVAL_MINUTES = 15L

    /** 定期チェックの間隔（ms）。`TimeUnit.MINUTES.toMillis(15)` = 900_000。 */
    val INTERVAL_MS: Long get() = TimeUnit.MINUTES.toMillis(INTERVAL_MINUTES)

    private const val TAG = "UpdateCheckScheduler"

    /** v2.5.7: schedule() の結果。成功・フォールバック成功・失敗を呼び出し側でも確認できるようにする。 */
    enum class ScheduleResult {
        /** すでに再起動後も続く設定（persisted=true）で登録済みだったので、何もしなかった。 */
        ALREADY_SCHEDULED,

        /** persisted=true（再起動後も継続）で登録できた。 */
        SUCCESS,

        /** persisted=true の登録に失敗し、persisted=false へフォールバックして登録できた。 */
        SUCCESS_FALLBACK,

        /** persisted=true も persisted=false も登録できなかった（次の起動でも再試行する）。 */
        FAILED
    }

    /** JobScheduler への登録だけを抽象化した窓口（テストで失敗・例外を再現できるようにする）。 */
    interface JobHandle {
        fun getPendingJob(jobId: Int): JobInfo?
        fun schedule(jobInfo: JobInfo): Int
    }

    private class AndroidJobHandle(private val scheduler: JobScheduler) : JobHandle {
        override fun getPendingJob(jobId: Int): JobInfo? = scheduler.getPendingJob(jobId)
        override fun schedule(jobInfo: JobInfo): Int = scheduler.schedule(jobInfo)
    }

    /** 同じ内容の定期ジョブを登録する（すでに persisted で登録済みなら触らない）。 */
    fun schedule(context: Context, trigger: String = TRIGGER_APP_START): ScheduleResult {
        val appContext = context.applicationContext ?: context
        val attempt = ScheduleAttempt()
        val result = runCatching {
            val scheduler =
                appContext.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
                    ?: return@runCatching fail("JobScheduler を取得できない（jobId=$JOB_ID）")
            scheduleWith(appContext, AndroidJobHandle(scheduler), attempt)
        }.getOrElse { error ->
            // 予約まわりの失敗でアプリの起動を止めない。
            Log.w(TAG, "更新確認ジョブの予約中に例外（無視して続行。jobId=$JOB_ID）", error)
            ScheduleResult.FAILED
        }
        // v2.5.11: 診断画面で「予約が成功したか」を確かめられるよう、直近の予約結果を残す。
        // v2.5.14: 失敗の原因を切り分けられるよう、persisted=true / persisted=false それぞれの
        //   戻り値・例外クラス名・メッセージと、予約を試みたきっかけ（起動時／復帰時）も残す。
        runCatching {
            UpdateDiagnostics.recordScheduleResult(
                appContext,
                result,
                persistedDetail = attempt.persistedDetail?.describe(),
                fallbackDetail = attempt.fallbackDetail?.describe(),
                trigger = trigger
            )
        }
        return result
    }

    /**
     * v2.5.14: 復帰時（MainActivity.onResume）に呼ぶ。すでに予約済みなら何もせず（ログ・診断も変えない）、
     * 未予約のときだけ再登録を試みる。予約に成功するまで、アプリを開き直さなくても復帰のたびに再試行する。
     *
     * @return 再登録を試みたときの結果。すでに予約済みなら null。
     */
    fun ensureScheduledOnResume(context: Context): ScheduleResult? {
        val appContext = context.applicationContext ?: context
        if (pendingStatus(appContext).scheduled) return null
        return schedule(appContext, TRIGGER_RESUME)
    }

    /** v2.5.11: 診断画面に出す、いま JobScheduler に予約されているジョブの状態。 */
    data class PendingJobStatus(
        val scheduled: Boolean,
        val intervalMinutes: Long? = null,
        val persisted: Boolean? = null,
        val networkType: Int? = null
    )

    /** v2.5.11: 登録済みの定期ジョブを JobScheduler から読み取る（予約されていなければ scheduled=false）。 */
    fun pendingStatus(context: Context): PendingJobStatus = runCatching {
        val appContext = context.applicationContext ?: context
        val scheduler =
            appContext.getSystemService(Context.JOB_SCHEDULER_SERVICE) as? JobScheduler
                ?: return@runCatching PendingJobStatus(false)
        val job = scheduler.getPendingJob(JOB_ID) ?: return@runCatching PendingJobStatus(false)
        PendingJobStatus(
            scheduled = true,
            intervalMinutes = job.intervalMillis / 60_000L,
            persisted = job.isPersisted,
            networkType = job.networkType
        )
    }.getOrDefault(PendingJobStatus(false))

    /** v2.5.11: ジョブ予約状態の日本語表現（診断画面用）。 */
    fun describeStatus(status: PendingJobStatus): String {
        if (!status.scheduled) return "未予約（アプリを開き直すと再登録します）"
        val interval = status.intervalMinutes ?: 0L
        val persisted = if (status.persisted == true) "再起動後も継続" else "再起動で消える"
        val network = when (status.networkType) {
            JobInfo.NETWORK_TYPE_ANY -> "ネット接続時"
            JobInfo.NETWORK_TYPE_UNMETERED -> "Wi-Fi 接続時"
            JobInfo.NETWORK_TYPE_NONE -> "ネット接続不要"
            null -> "条件不明"
            else -> "ネット条件あり"
        }
        return "予約済み（${interval}分おき・$persisted・$network）"
    }

    /**
     * v2.5.7: [JobHandle] 経由の登録本体（テストから直接呼ぶ）。
     *
     * 1. すでに persisted=true のジョブがあれば何もしない（毎回の起動で周期をリセットしない）。
     * 2. persisted=true で登録を試み、RESULT_SUCCESS なら成功。
     * 3. 失敗（RESULT_FAILURE・例外）なら理由をログに出し、persisted=false で再登録する。
     *
     * v2.5.14: 2回の試行の戻り値・例外クラス名・メッセージを [attempt] に詰めて返す（診断用）。
     */
    internal fun scheduleWith(
        context: Context,
        scheduler: JobHandle,
        attempt: ScheduleAttempt = ScheduleAttempt()
    ): ScheduleResult {
        val wantedIntervalMs = INTERVAL_MS
        val existing = runCatching { scheduler.getPendingJob(JOB_ID) }.getOrNull()
        if (existing != null && existing.isPersisted && existing.intervalMillis == wantedIntervalMs) {
            return ScheduleResult.ALREADY_SCHEDULED
        }
        if (existing != null && existing.isPersisted) {
            // v2.5.9: 旧版（v2.5.7/v2.5.8 の 12時間おき）で登録済みのジョブは、同じ ID で
            //   15分おきへ差し替える（JobScheduler.schedule は同じ ID の既存ジョブを置き換える）。
            Log.i(
                TAG,
                "登録済みの更新確認ジョブは間隔が違う（${existing.intervalMillis / 60_000L}分おき）ので " +
                    "${INTERVAL_MINUTES}分おきへ差し替える（jobId=$JOB_ID）"
            )
        }
        if (existing != null && !existing.isPersisted) {
            // 以前 persisted=true で登録できず persisted=false で残っているジョブ。次回の起動で上げ直す。
            Log.i(
                TAG,
                "登録済みの更新確認ジョブは persisted=false のため persisted=true での再登録を試みる" +
                    "（jobId=$JOB_ID）"
            )
        }

        // ① 再起動後も続く persisted=true を優先する。
        val persistedDetail = attemptOnce(context, scheduler, persisted = true)
        attempt.persistedDetail = persistedDetail
        if (persistedDetail.succeeded) {
            Log.i(TAG, "更新確認ジョブを登録した（jobId=$JOB_ID, persisted=true, ${INTERVAL_MINUTES}分おき）")
            return ScheduleResult.SUCCESS
        }
        Log.w(
            TAG,
            "persisted=true の更新確認ジョブ登録に失敗した" +
                "（jobId=$JOB_ID, ${persistedDetail.describe()}, " +
                "networkType=${JobInfo.NETWORK_TYPE_ANY}, intervalMinutes=$INTERVAL_MINUTES）" +
                "→ persisted=false で再登録する"
        )

        // ② persisted=true が使えない端末では persisted=false で再登録する。
        val fallbackDetail = attemptOnce(context, scheduler, persisted = false)
        attempt.fallbackDetail = fallbackDetail
        if (fallbackDetail.succeeded) {
            Log.i(TAG, "更新確認ジョブを persisted=false で登録した（フォールバック成功。jobId=$JOB_ID）")
            return ScheduleResult.SUCCESS_FALLBACK
        }
        Log.w(
            TAG,
            "persisted=false のフォールバック登録にも失敗した" +
                "（jobId=$JOB_ID, ${fallbackDetail.describe()}）"
        )
        return ScheduleResult.FAILED
    }

    /**
     * v2.5.14: JobInfo の作成から schedule() までを1回分まとめて実行し、
     * 戻り値（RESULT_SUCCESS / RESULT_FAILURE）または例外クラス名・メッセージを [ScheduleAttemptDetail] に残す。
     */
    private fun attemptOnce(
        context: Context,
        scheduler: JobHandle,
        persisted: Boolean
    ): ScheduleAttemptDetail = try {
        val code = scheduler.schedule(buildJobInfo(context, persisted = persisted))
        ScheduleAttemptDetail(persisted = persisted, resultCode = code)
    } catch (error: Throwable) {
        // runCatching と同じく Throwable を捕まえ、アプリの起動を止めない。
        ScheduleAttemptDetail(
            persisted = persisted,
            errorClassName = error.javaClass.simpleName.ifBlank { error.javaClass.name },
            errorMessage = error.message
        )
    }

    /** v2.5.7: persisted の有無を付けた JobInfo を作る（テストから isPersisted を確認できる）。 */
    internal fun buildJobInfo(context: Context, persisted: Boolean): JobInfo =
        JobInfo.Builder(JOB_ID, ComponentName(context, UpdateCheckJobService::class.java))
            .setPeriodic(INTERVAL_MS)
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            .setPersisted(persisted)
            .build()

    private fun fail(message: String): ScheduleResult {
        Log.w(TAG, message)
        return ScheduleResult.FAILED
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

    /** 同期版（従来の入口。失敗・解析不能は null）。 */
    fun run(context: Context): UpdateInfo? = runCatching {
        val appContext = context.applicationContext ?: context
        val info = UpdateFetcher.fetch() ?: return@runCatching null
        applyResult(appContext, info)
    }.getOrNull()

    /**
     * v2.5.7: JobService から呼ぶキャンセル可能版。
     *
     * 通信は IO ディスパッチャ上で行い、中断（[CancellationException]）は握りつぶさず
     * 呼び出し側へ投げる。中断されたときは結果の書き戻し・通知を行わない。
     */
    suspend fun runCancellable(
        context: Context,
        cancellation: UpdateHttpCancellation? = null
    ): UpdateInfo? = withContext(Dispatchers.IO) {
        currentCoroutineContext().ensureActive()
        val appContext = context.applicationContext ?: context
        val info = UpdateFetcher.fetchCancellable(cancellation)
        if (info == null) {
            // v2.5.11: 通信・解析の失敗も診断に残す（以前は何も記録されず前回の結果のままだった）。
            runCatching {
                UpdateDiagnostics.recordBackgroundRun(appContext, UpdateBackgroundOutcome.FETCH_FAILED)
            }
            return@withContext null
        }
        currentCoroutineContext().ensureActive()
        if (cancellation?.isCancelled == true) throw CancellationException("update check cancelled")
        runCatching { applyResult(appContext, info) }.getOrNull()
    }

    private fun applyResult(appContext: Context, info: UpdateInfo): UpdateInfo? {
        val available = info.takeIf {
            isUpdateAvailable(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE, it)
        }
        UpdateRepository.applyBackgroundResult(appContext, available)
        if (available != null) {
            // v2.5.11: 通知を出せたか・出せなかった理由（OFF / 権限なし / 通知済み / 失敗）も残す。
            val outcome = UpdateNotification.notifyIfNewDetailed(appContext, available)
            UpdateDiagnostics.recordBackgroundRun(
                appContext,
                UpdateDiagnostics.fromNotifyOutcome(outcome),
                available.versionName,
                available.versionCode
            )
        } else {
            UpdateDiagnostics.recordBackgroundRun(
                appContext,
                UpdateBackgroundOutcome.UP_TO_DATE,
                info.versionName,
                info.versionCode
            )
        }
        return available
    }
}
