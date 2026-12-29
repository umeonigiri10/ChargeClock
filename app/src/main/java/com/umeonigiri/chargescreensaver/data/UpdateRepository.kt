package com.umeonigiri.chargescreensaver.data

import android.content.Context
import com.umeonigiri.chargescreensaver.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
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
 * アプリ内アップデートの確認（v2.5.2）。
 *
 *  - 設定トップを表示したとき（[onSettingsShown]）: 前回チェックから [UpdateCachePolicy.AUTO_CHECK_INTERVAL_MS]
 *    （6時間）以内なら保存した結果だけを反映し、通信しない。
 *  - 手動「更新を確認」（[checkNow]）: キャッシュを無視して必ず通信する。
 *  - 通信・解析の失敗は静かに [UpdateCheckResult.FAILED]（クラッシュさせない）。失敗時は前回の
 *    チェック時刻を進めず、次に設定を開いたときに再試行する。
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

    /** 設定トップを表示したときの軽量チェック。 */
    fun onSettingsShown(context: Context) {
        val appContext = context.applicationContext ?: context
        loadFromPrefsIfNeeded(appContext)
        if (_state.value.checking) return
        if (!UpdateCachePolicy.shouldAutoCheck(_state.value.lastCheckedAtMs, System.currentTimeMillis())) return
        startCheck(appContext)
    }

    /** 「更新を確認」の手動チェック。キャッシュを無視して必ず通信する。 */
    fun checkNow(context: Context) {
        val appContext = context.applicationContext ?: context
        loadFromPrefsIfNeeded(appContext)
        startCheck(appContext)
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
            _state.value = _state.value.copy(
                available = info,
                lastCheckedAtMs = checkedAt,
                lastResult = result
            )
        }
    }

    private fun startCheck(context: Context) {
        if (!inFlight.compareAndSet(false, true)) return
        _state.value = _state.value.copy(checking = true)
        scope.launch {
            try {
                val info = runCatching {
                    val kind = UpdateSourceConfig.ACTIVE
                    val response = UrlConnectionUpdateHttp().getText(UpdateSourceConfig.checkUrl(kind))
                    response?.let { UpdateSourceConfig.parse(kind, it.body) }
                }.getOrNull()
                val current = _state.value
                if (info == null) {
                    // 通信・解析の失敗。前回の結果とチェック時刻はそのまま残す。
                    _state.value = current.copy(checking = false, lastResult = UpdateCheckResult.FAILED)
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
            } finally {
                inFlight.set(false)
            }
        }
    }

    private fun saveToPrefs(context: Context, checkedAtMs: Long, result: UpdateCheckResult, info: UpdateInfo?) {
        runCatching {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit()
                .putLong(KEY_LAST_CHECKED, checkedAtMs)
                .putString(KEY_LAST_RESULT, result.name)
                .putString(KEY_LAST_INFO, info?.toJson())
                .apply()
        }
    }
}
