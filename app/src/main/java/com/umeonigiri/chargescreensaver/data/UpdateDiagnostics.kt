package com.umeonigiri.chargescreensaver.data

import android.content.Context

/**
 * v2.5.11: バックグラウンド更新チェック（JobScheduler → [UpdateCheckJobService]）の1回分の結果。
 *
 * 新しい版が出たのに通知が来ないとき、実機の診断画面だけで
 * 「ジョブが走っていないのか」「走ったが最新と判定したのか」
 * 「新着を見つけたが通知の許可で止まったのか」を切り分けられるように、結果を残す。
 */
enum class UpdateBackgroundOutcome {
    /** 新着あり・更新通知を出した。 */
    UPDATE_AVAILABLE,

    /** 新着なし（この端末が最新）。 */
    UP_TO_DATE,

    /** 通信・解析に失敗した（カタログを取れない・JSON を読めない）。 */
    FETCH_FAILED,

    /** 新着あり・「更新の通知」が OFF のため通知しなかった。 */
    NOTIFY_DISABLED,

    /** 新着あり・通知の許可がない（POST_NOTIFICATIONS 未許可、または端末で通知 OFF）ため通知しなかった。 */
    NOTIFY_NO_PERMISSION,

    /** 新着あり・同じ版（または新しい版）にはすでに通知済みだった。 */
    NOTIFY_ALREADY,

    /** 新着あり・通知の発行自体に失敗した。 */
    NOTIFY_FAILED
}

/**
 * v2.5.11: 更新チェック・通知の診断記録（SharedPreferences）。
 *
 * バックグラウンドの実行時刻・結果と、ジョブ予約の結果を残す。例外は外へ出さない。
 */
object UpdateDiagnostics {

    private const val PREFS_NAME = "chargeclock_update_diag"
    private const val KEY_LAST_RUN_AT = "last_run_at_ms"
    private const val KEY_LAST_OUTCOME = "last_outcome"
    private const val KEY_LAST_VERSION_NAME = "last_found_version_name"
    private const val KEY_LAST_VERSION_CODE = "last_found_version_code"
    private const val KEY_LAST_SCHEDULE_RESULT = "last_schedule_result"
    private const val KEY_LAST_SCHEDULE_AT = "last_schedule_at_ms"

    /** 診断画面に出すスナップショット。 */
    data class Snapshot(
        val lastRunAtMs: Long = 0L,
        val lastOutcome: UpdateBackgroundOutcome? = null,
        val lastFoundVersionName: String? = null,
        val lastFoundVersionCode: Int? = null,
        val lastScheduleResult: String? = null,
        val lastScheduleAtMs: Long = 0L
    )

    /** バックグラウンド更新チェック1回分の結果を記録する。 */
    fun recordBackgroundRun(
        context: Context,
        outcome: UpdateBackgroundOutcome,
        versionName: String? = null,
        versionCode: Int? = null,
        atMs: Long = System.currentTimeMillis()
    ) {
        runCatching {
            val appContext = context.applicationContext ?: context
            prefs(appContext).edit()
                .putLong(KEY_LAST_RUN_AT, atMs)
                .putString(KEY_LAST_OUTCOME, outcome.name)
                .putString(KEY_LAST_VERSION_NAME, versionName)
                .putInt(KEY_LAST_VERSION_CODE, versionCode ?: 0)
                .apply()
        }
    }

    /** [UpdateCheckScheduler.schedule] の予約結果を記録する。 */
    fun recordScheduleResult(
        context: Context,
        result: UpdateCheckScheduler.ScheduleResult,
        atMs: Long = System.currentTimeMillis()
    ) {
        runCatching {
            val appContext = context.applicationContext ?: context
            prefs(appContext).edit()
                .putString(KEY_LAST_SCHEDULE_RESULT, result.name)
                .putLong(KEY_LAST_SCHEDULE_AT, atMs)
                .apply()
        }
    }

    /** 保存済みの診断記録を読む（無ければ初期値）。 */
    fun snapshot(context: Context): Snapshot = runCatching {
        val appContext = context.applicationContext ?: context
        val p = prefs(appContext)
        val outcome = p.getString(KEY_LAST_OUTCOME, null)
            ?.let { name -> UpdateBackgroundOutcome.entries.firstOrNull { it.name == name } }
        val code = p.getInt(KEY_LAST_VERSION_CODE, 0).takeIf { it > 0 }
        Snapshot(
            lastRunAtMs = p.getLong(KEY_LAST_RUN_AT, 0L),
            lastOutcome = outcome,
            lastFoundVersionName = p.getString(KEY_LAST_VERSION_NAME, null)?.takeIf { it.isNotBlank() },
            lastFoundVersionCode = code,
            lastScheduleResult = p.getString(KEY_LAST_SCHEDULE_RESULT, null),
            lastScheduleAtMs = p.getLong(KEY_LAST_SCHEDULE_AT, 0L)
        )
    }.getOrDefault(Snapshot())

    /** [UpdateNotifyOutcome] を診断用の結果へ対応づける。 */
    fun fromNotifyOutcome(outcome: UpdateNotifyOutcome): UpdateBackgroundOutcome = when (outcome) {
        UpdateNotifyOutcome.NOTIFIED -> UpdateBackgroundOutcome.UPDATE_AVAILABLE
        UpdateNotifyOutcome.DISABLED -> UpdateBackgroundOutcome.NOTIFY_DISABLED
        UpdateNotifyOutcome.NO_PERMISSION -> UpdateBackgroundOutcome.NOTIFY_NO_PERMISSION
        UpdateNotifyOutcome.ALREADY_NOTIFIED -> UpdateBackgroundOutcome.NOTIFY_ALREADY
        UpdateNotifyOutcome.FAILED -> UpdateBackgroundOutcome.NOTIFY_FAILED
    }

    /** 診断画面に出す結果の日本語ラベル。 */
    fun outcomeLabel(outcome: UpdateBackgroundOutcome?): String = when (outcome) {
        null -> "まだ実行されていません"
        UpdateBackgroundOutcome.UPDATE_AVAILABLE -> "新着あり（通知済み）"
        UpdateBackgroundOutcome.UP_TO_DATE -> "新着なし（最新）"
        UpdateBackgroundOutcome.FETCH_FAILED -> "エラー（通信・解析に失敗）"
        UpdateBackgroundOutcome.NOTIFY_DISABLED -> "新着あり・通知OFFのため通知せず"
        UpdateBackgroundOutcome.NOTIFY_NO_PERMISSION -> "新着あり・権限拒否（通知の許可なし）"
        UpdateBackgroundOutcome.NOTIFY_ALREADY -> "新着あり・同じ版は通知済み"
        UpdateBackgroundOutcome.NOTIFY_FAILED -> "新着あり・通知の発行に失敗"
    }

    /** 予約結果の日本語ラベル。 */
    fun scheduleResultLabel(resultName: String?): String = when (resultName) {
        UpdateCheckScheduler.ScheduleResult.SUCCESS.name -> "成功（再起動後も継続）"
        UpdateCheckScheduler.ScheduleResult.SUCCESS_FALLBACK.name -> "成功（フォールバック：再起動で消える）"
        UpdateCheckScheduler.ScheduleResult.ALREADY_SCHEDULED.name -> "予約済み（変更なし）"
        UpdateCheckScheduler.ScheduleResult.FAILED.name -> "失敗（ジョブを登録できなかった）"
        else -> "未記録"
    }

    private fun prefs(context: Context): android.content.SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
