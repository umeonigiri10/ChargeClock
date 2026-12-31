package com.umeonigiri.chargescreensaver.data

import android.content.Context
import com.umeonigiri.chargescreensaver.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/** 更新チェックの結果。 */
enum class UpdateCheckResult {
    /** 新しい版がある。 */
    UPDATE_AVAILABLE,

    /** この端末が最新。 */
    UP_TO_DATE,

    /** 通信できなかった・更新先の内容を読めなかった。 */
    FAILED
}

/** 設定トップに出す更新チェックの状態。 */
data class UpdateUiState(
    val checking: Boolean = false,
    val available: UpdateInfo? = null,
    val lastCheckedAtMs: Long = 0L,
    val lastResult: UpdateCheckResult? = null
)

/**
 * 更新先から最新版の情報を1回取得する（v2.5.5）。
 * 失敗・解析不能は静かに null。設定画面のチェックとバックグラウンドの定期チェックで共有する。
 */
object UpdateFetcher {
    fun fetch(): UpdateInfo? = runCatching { fetchBlocking(null) }.getOrNull()

    /**
     * v2.5.7: バックグラウンドの定期チェック用のキャンセル可能な取得。
     *
     * IO ディスパッチャ上で実行し、[cancellation] が中断されたとき・コルーチンがキャンセルされたときは
     * [CancellationException] を投げる（通信失敗の null と区別する）。中断時は接続も [UpdateHttpCancellation] が切る。
     */
    suspend fun fetchCancellable(cancellation: UpdateHttpCancellation? = null): UpdateInfo? =
        withContext(Dispatchers.IO) {
            currentCoroutineContext().ensureActive()
            val result = runCatching { fetchBlocking(cancellation) }
            if (cancellation?.isCancelled == true) throw CancellationException("update check cancelled")
            currentCoroutineContext().ensureActive()
            result.getOrNull()
        }

    private fun fetchBlocking(cancellation: UpdateHttpCancellation?): UpdateInfo? {
        val kind = UpdateSourceConfig.ACTIVE
        val response = UrlConnectionUpdateHttp(cancellation = cancellation)
            .getText(UpdateSourceConfig.checkUrl(kind))
        return response?.let { UpdateSourceConfig.parse(kind, it.body) }
    }
}

/**
 * アプリ内アップデートの確認（v2.5.2）。
 *
 *  - 設定トップを表示したとき（[onSettingsShown]）と、アプリへ戻ったとき（[onResume]）:
 *    前回の確認・試行から [UpdateCachePolicy.AUTO_CHECK_INTERVAL_MS]（v2.5.11 から2分）以内なら
 *    保存した結果だけを反映し、過ぎていれば自動で最新のリリース情報を取りに行く。
 *    v2.5.11: それまでは 6時間キャッシュだったため、新しい版が出ていても「更新を確認」を押すまで
 *    更新カードが出なかった。短いスロットルにしてボタンなしで新着を表示する。
 *  - 手動「更新を確認」（[checkNow]）: スロットルを無視して必ず通信する。
 *  - 通信・解析の失敗は静かに [UpdateCheckResult.FAILED]（クラッシュさせない）。失敗時は前回の
 *    チェック時刻を進めず、スロットル経過後にまた試みる。
 *  - v2.5.14: アプリ内チェック（自動・手動の両方、[startCheck]）でも、新しい版が見つかったら
 *    [UpdateNotification.notifyIfNewDetailed] で通知する（従来はバックグラウンドの定期チェックだけが
 *    通知を出しており、アプリ内で「アップデートあり」を検出しても通知が出なかった）。
 *    通知OFF・権限なし・同じ版は通知済み・発行失敗のどの結果も [UpdateDiagnostics.recordInAppRun] に残し、
 *    同じ versionCode の重複通知は [UpdateNotification] 側の記録で抑える。
 *  - v2.5.5: 保存した「更新あり」のキャッシュを、いま動いているアプリの版（[BuildConfig.VERSION_CODE] /
 *    [BuildConfig.VERSION_NAME]）と突き合わせる（[UpdateCacheReconciler]）。アプリを更新して現在版が
 *    更新先と同じか新しくなっていたら、通信を待たずに即座に「最新」として扱い、キャッシュも破棄する。
 *    画面に戻るたびに確認する [onResume] と、バックグラウンドの定期チェック
 *    [applyBackgroundResult] からも同じ検証を通る。
 */
object UpdateRepository {

    private const val PREFS_NAME = "chargeclock_update_check"
    private const val KEY_LAST_CHECKED = "last_checked_at_ms"
    private const val KEY_LAST_RESULT = "last_result"
    private const val KEY_LAST_INFO = "last_info_json"

    private val _state = MutableStateFlow(UpdateUiState())
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val inFlight = AtomicBoolean(false)
    private var loaded = false

    /** v2.5.11: 最後に確認を試みた時刻（失敗しても更新する）。短いスロットルの判定に使う。 */
    @Volatile
    private var lastAttemptAtMs: Long = 0L

    /** 設定トップを表示したときの自動チェック（v2.5.11: 2分のスロットル付き）。 */
    fun onSettingsShown(context: Context) {
        val appContext = context.applicationContext ?: context
        loadFromPrefsIfNeeded(appContext)
        reconcileAndPersist(appContext)
        autoCheckIfDue(appContext)
    }

    /** 「更新を確認」の手動チェック。スロットルを無視して必ず通信する。 */
    fun checkNow(context: Context) {
        val appContext = context.applicationContext ?: context
        loadFromPrefsIfNeeded(appContext)
        reconcileAndPersist(appContext)
        startCheck(appContext)
    }

    /**
     * v2.5.5: 画面に戻るたび（MainActivity.onResume）に呼ぶ。
     * アプリを上書き更新して戻ってきたとき、更新前に保存した「更新あり」のキャッシュが
     * 現在の版と同じか古ければ即座に破棄して「最新」に切り替える（カード・ダイアログを引っ込める）。
     * v2.5.11: さらに、前回の確認・試行から2分以上経っていれば最新のリリース情報を自動で確認し、
     *   新着があればボタンを押さなくても更新カードを出す。
     */
    fun onResume(context: Context) {
        runCatching {
            val appContext = context.applicationContext ?: context
            loadFromPrefsIfNeeded(appContext)
            reconcileAndPersist(appContext)
            autoCheckIfDue(appContext)
        }
    }

    /** v2.5.11: スロットルの範囲内なら何もしない自動チェック。 */
    private fun autoCheckIfDue(context: Context) {
        if (_state.value.checking) return
        val now = System.currentTimeMillis()
        if (!UpdateCachePolicy.shouldAutoRefresh(_state.value.lastCheckedAtMs, lastAttemptAtMs, now)) return
        startCheck(context)
    }

    /**
     * v2.5.5: バックグラウンドの定期チェック（v2.5.6 から UpdateCheckJobService / UpdateBackgroundCheck）の結果を保存して画面へ反映する。
     * @param available 新しい版があるときだけ更新先情報、無ければ null。
     */
    fun applyBackgroundResult(context: Context, available: UpdateInfo?) {
        val appContext = context.applicationContext ?: context
        val now = System.currentTimeMillis()
        val result = if (available != null) UpdateCheckResult.UPDATE_AVAILABLE else UpdateCheckResult.UP_TO_DATE
        saveToPrefs(appContext, now, result, available)
        _state.value = _state.value.copy(
            available = available,
            lastCheckedAtMs = now,
            lastResult = result
        )
    }

    private fun loadFromPrefsIfNeeded(context: Context) {
        if (loaded) return
        loaded = true
        runCatching {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val checkedAt = prefs.getLong(KEY_LAST_CHECKED, 0L)
            val info = prefs.getString(KEY_LAST_INFO, null)?.let { UpdateInfo.fromJson(it) }
            val result = prefs.getString(KEY_LAST_RESULT, null)
                ?.let { name -> UpdateCheckResult.entries.firstOrNull { it.name == name } }
            val reconciled = UpdateCacheReconciler.reconcile(
                currentVersionName = BuildConfig.VERSION_NAME,
                currentVersionCode = BuildConfig.VERSION_CODE,
                result = result,
                info = info
            )
            _state.value = _state.value.copy(
                available = reconciled.available,
                lastCheckedAtMs = checkedAt,
                lastResult = reconciled.result
            )
            // 古くなった「更新あり」は保存し直して破棄する（次の読み込みでも復活させない）。
            if (reconciled.available != info || reconciled.result != result) {
                saveToPrefs(context, checkedAt, reconciled.result, reconciled.available)
            }
        }
    }

    /** 現在の版とキャッシュを突き合わせ、変わっていれば状態と保存内容の両方を更新する。 */
    private fun reconcileAndPersist(context: Context) {
        val current = _state.value
        val reconciled = UpdateCacheReconciler.reconcile(
            currentVersionName = BuildConfig.VERSION_NAME,
            currentVersionCode = BuildConfig.VERSION_CODE,
            result = current.lastResult,
            info = current.available
        )
        if (reconciled.available == current.available && reconciled.result == current.lastResult) return
        _state.value = current.copy(
            available = reconciled.available,
            lastResult = reconciled.result
        )
        saveToPrefs(context, current.lastCheckedAtMs, reconciled.result, reconciled.available)
    }

    private fun startCheck(context: Context) {
        if (!inFlight.compareAndSet(false, true)) return
        lastAttemptAtMs = System.currentTimeMillis()
        _state.value = _state.value.copy(checking = true)
        scope.launch {
            try {
                val info = UpdateFetcher.fetch()
                val current = _state.value
                if (info == null) {
                    // 通信・解析の失敗。前回の結果とチェック時刻はそのまま残す。
                    _state.value = current.copy(checking = false, lastResult = UpdateCheckResult.FAILED)
                    // v2.5.14: アプリ内チェックの失敗も診断に残す。
                    runCatching {
                        UpdateDiagnostics.recordInAppRun(context, UpdateBackgroundOutcome.FETCH_FAILED)
                    }
                    return@launch
                }
                val now = System.currentTimeMillis()
                val result = if (isUpdateAvailable(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE, info)) {
                    UpdateCheckResult.UPDATE_AVAILABLE
                } else {
                    UpdateCheckResult.UP_TO_DATE
                }
                val available = info.takeIf { result == UpdateCheckResult.UPDATE_AVAILABLE }
                saveToPrefs(context, now, result, available)
                _state.value = UpdateUiState(
                    checking = false,
                    available = available,
                    lastCheckedAtMs = now,
                    lastResult = result
                )
                // v2.5.14: アプリ内チェック（自動・手動）でも新着を見つけたら通知する。
                //   通知OFF・権限なし・同じ版は通知済み・発行失敗はここで結果として記録する。
                //   例外が出てもチェック結果の表示（上の _state）は壊さない。
                runCatching {
                    if (available != null) {
                        val outcome = UpdateNotification.notifyIfNewDetailed(context, available)
                        UpdateDiagnostics.recordInAppRun(
                            context,
                            UpdateDiagnostics.fromNotifyOutcome(outcome),
                            available.versionName,
                            available.versionCode,
                            atMs = now
                        )
                    } else {
                        UpdateDiagnostics.recordInAppRun(
                            context,
                            UpdateBackgroundOutcome.UP_TO_DATE,
                            info.versionName,
                            info.versionCode,
                            atMs = now
                        )
                    }
                }
            } finally {
                inFlight.set(false)
            }
        }
    }

    private fun saveToPrefs(context: Context, checkedAtMs: Long, result: UpdateCheckResult?, info: UpdateInfo?) {
        runCatching {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit()
                .putLong(KEY_LAST_CHECKED, checkedAtMs)
                .putString(KEY_LAST_RESULT, result?.name)
                .putString(KEY_LAST_INFO, info?.toJson())
                .apply()
        }
    }
}
