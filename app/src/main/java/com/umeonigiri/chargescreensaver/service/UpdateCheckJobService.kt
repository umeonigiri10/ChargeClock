package com.umeonigiri.chargescreensaver.service

import android.app.job.JobParameters
import android.app.job.JobService
import android.content.Context
import android.util.Log
import com.umeonigiri.chargescreensaver.data.UpdateBackgroundCheck
import com.umeonigiri.chargescreensaver.data.UpdateHttpCancellation
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * v2.5.6: JobScheduler から呼ばれる、12時間おきのバックグラウンド更新チェック用 JobService。
 *
 * 前身の WorkManager 版（v2.5.5）は、リリースビルドの R8 が Room 生成クラスのコンストラクタを
 * 削除してしまい起動時クラッシュの原因になったため、Android 標準の JobScheduler に置き換えた。
 *
 * v2.5.7: 実行中のコルーチン（[Job]）と進行中の HTTP 接続（[UpdateHttpCancellation]）を保持し、
 * [onStopJob]・[onDestroy] が呼ばれたら確実にキャンセル・切断する。完了時・停止時に参照を消し、
 * `jobFinished` は1回の実行につき最大1回だけ呼ぶ（二重呼び出し・中断後の呼び出しを防ぐ）。
 * 例外は絶対に外へ出さない。
 */
class UpdateCheckJobService : JobService() {

    /** v2.5.7: テストから差し替えられる実行本体（既定は本物のバックグラウンド更新チェック）。 */
    internal var checkRunner: suspend (Context, UpdateHttpCancellation) -> Unit =
        { context, cancellation -> UpdateBackgroundCheck.runCancellable(context, cancellation) }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private var current: RunningCheck? = null

    /** 1回分の実行状態（呼び出し元の params・中断ハンドル・完了フラグ）。 */
    private class RunningCheck(
        val params: JobParameters?,
        val cancellation: UpdateHttpCancellation = UpdateHttpCancellation()
    ) {
        val cancelled = AtomicBoolean(false)
        val finished = AtomicBoolean(false)

        @Volatile
        var job: Job? = null
    }

    override fun onStartJob(params: JobParameters?): Boolean {
        val session = RunningCheck(params)
        val previous = synchronized(lock) {
            val old = current
            current = session
            old
        }
        // 前の実行がまだ残っていれば先に止める（通常の定期ジョブでは起きない）。
        previous?.let { cancelSession(it) }

        val launched = scope.launch {
            try {
                checkRunner(applicationContext, session.cancellation)
            } catch (_: CancellationException) {
                // onStopJob / onDestroy で中断された。jobFinished は呼ばない。
            } catch (error: Throwable) {
                Log.w(TAG, "バックグラウンド更新チェックで例外（無視して終了）", error)
            } finally {
                finishSession(session)
            }
        }
        session.job = launched
        // launch の直後に onStopJob が来ていた場合に備えて、中断済みならジョブも止める。
        if (session.cancelled.get()) {
            runCatching { launched.cancel() }
        }
        return true
    }

    /**
     * システムがジョブを止めたとき（省電力・ネットワーク切断・新しい実行開始など）。
     * 実行中のコルーチンをキャンセルし、開いている HTTP 接続も切る。
     * 定期ジョブは次の周期があるので、再試行（true）は要求しない。
     */
    override fun onStopJob(params: JobParameters?): Boolean {
        val session = synchronized(lock) { current }
        if (session != null) {
            cancelSession(session)
        }
        return false
    }

    override fun onDestroy() {
        val session = synchronized(lock) { current }
        if (session != null) {
            cancelSession(session)
        }
        runCatching { scope.cancel() }
        super.onDestroy()
    }

    /** 実行中のコルーチン・HTTP 接続を中断する。中断時は jobFinished を呼ばない。 */
    private fun cancelSession(session: RunningCheck) {
        session.cancelled.set(true)
        runCatching { session.cancellation.cancel() }
        runCatching { session.job?.cancel() }
        synchronized(lock) {
            if (current === session) current = null
        }
    }

    /** 正常完了（または中断後の後始末）。1セッションにつき jobFinished は最大1回。 */
    private fun finishSession(session: RunningCheck) {
        if (!session.finished.compareAndSet(false, true)) return
        val shouldTellSystem = !session.cancelled.get()
        synchronized(lock) {
            if (current === session) current = null
        }
        if (shouldTellSystem) {
            runCatching { jobFinished(session.params, false) }
        }
    }

    private companion object {
        const val TAG = "UpdateCheckJobService"
    }
}
