package com.umeonigiri.chargescreensaver.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * v1.x の設定から v2.0.0 への移行（v2.0.0）。
 *
 * 方針（仕様 §9）:
 *  1. **先にバックアップ**してから変換する。バックアップが保存できなかったら変換しない。
 *  2. 旧設定のキーは消さない（v1.x の値をそのまま残す）。新しいキー
 *     （`layoutConfigV2` / `newsSettingsV2`）を書き足すだけなので、変換に失敗しても
 *     旧設定は失われない。アプリは旧キーをそのまま読んで従来どおり動く。
 *  3. 何度呼んでも安全（idempotent）。`layoutConfigV2` が既にあるプロファイルは触らない。
 *
 * バックアップ先は専用の SharedPreferences（`charge_clock_v1_backup`）と
 * `filesDir/v1-settings-backup.json`。変換が途中で失敗しても、次回起動時に
 * バックアップ済みのフラグを見て変換だけを再試行する。
 */
object V2Migration {

    /** バックアップ用の SharedPreferences ファイル名。 */
    const val BACKUP_PREFS = "charge_clock_v1_backup"

    private const val KEY_BACKUP_DONE = "backupDone"
    private const val KEY_BACKUP_AT = "backupAtMs"
    private const val KEY_REAL_BACKUP = "v1RealJson"
    private const val KEY_PSEUDO_BACKUP = "v1PseudoJson"
    private const val BACKUP_FILE_NAME = "v1-settings-backup.json"

    /**
     * まだ移行していなければ、バックアップ → 変換の順で実行する。
     *
     * どこで失敗しても例外は外へ出さない（旧設定を守ってアプリは通常どおり起動する）。
     * [SettingsRepository] の初期化時に呼ばれる。
     */
    fun ensureMigrated(context: Context) {
        try {
            val appContext = context.applicationContext ?: context
            val real = appContext.getSharedPreferences(
                SettingsRepository.PREFS_NAME,
                Context.MODE_PRIVATE
            )
            val pseudo = appContext.getSharedPreferences(
                SettingsRepository.PSEUDO_PREFS_NAME,
                Context.MODE_PRIVATE
            )
            val backup = appContext.getSharedPreferences(BACKUP_PREFS, Context.MODE_PRIVATE)

            // 1) バックアップ（一度だけ。必ず commit で確定させてから変換に進む）
            if (!backup.getBoolean(KEY_BACKUP_DONE, false)) {
                val now = System.currentTimeMillis()
                val realJson = snapshot(real)
                val pseudoJson = snapshot(pseudo)
                val fileJson = JSONObject()
                    .put("version", 1)
                    .put("savedAtMs", now)
                    .put("real", realJson)
                    .put("pseudo", pseudoJson)
                    .toString()
                val ok = backup.edit()
                    .putBoolean(KEY_BACKUP_DONE, true)
                    .putLong(KEY_BACKUP_AT, now)
                    .putString(KEY_REAL_BACKUP, realJson.toString())
                    .putString(KEY_PSEUDO_BACKUP, pseudoJson.toString())
                    .commit()
                if (!ok) {
                    // バックアップが書けなかったら変換しない（旧設定を守る）。
                    return
                }
                runCatching {
                    File(appContext.filesDir, BACKUP_FILE_NAME).writeText(fileJson, Charsets.UTF_8)
                }
            }

            // 2) 本番プロファイルを変換（未変換のときだけ）
            migrateProfile(real)

            // 疑似プロファイルは「一度でも保存された」ときだけ変換する。
            // まだ初期化されていなければ、SettingsRepository が本番の設定（移行済み）を
            // そのままコピーして初期化するので、ここで先回りしない。
            if (pseudo.getBoolean(SettingsRepository.KEY_PSEUDO_INITIALIZED, false)) {
                migrateProfile(pseudo)
            }
        } catch (_: Throwable) {
            // 移行できなくてもアプリは止めない。旧設定はそのまま残っている。
        }
    }

    private fun migrateProfile(prefs: SharedPreferences) {
        try {
            if (prefs.contains(SettingsRepository.KEY_LAYOUT_CONFIG_V2)) return
            val layout = buildLayoutFromLegacy(prefs)
            val editor = prefs.edit()
                .putString(SettingsRepository.KEY_LAYOUT_CONFIG_V2, LayoutConfigCodec.encode(layout))
            if (!prefs.contains(SettingsRepository.KEY_NEWS_SETTINGS_V2)) {
                editor.putString(
                    SettingsRepository.KEY_NEWS_SETTINGS_V2,
                    NewsSettingsCodec.encode(NewsSettings())
                )
            }
            editor.putBoolean(SettingsRepository.KEY_V2_MIGRATION_DONE, true)
            editor.apply()
        } catch (_: Throwable) {
            // このプロファイルは変換しない（旧設定のまま動く）。
        }
    }

    /**
     * v1.x の表示トグルから、v2 のウィジェット設定の初期値を作る。
     * プリセットは Dashboard（v1.x の見た目と同じ・v2.1.9で Standard を統合）にし、Custom へ切り替えたときに
     * 既存の ON/OFF が引き継がれるようにウィジェットごとの visible を埋める。
     */
    internal fun buildLayoutFromLegacy(prefs: SharedPreferences): LayoutConfig {
        val showClock = prefs.getBoolean("showClock", true)
        val showDate = prefs.getBoolean("showDate", true)
        val showBattery = prefs.getBoolean("showBattery", true)
        val showChargeEstimate = prefs.getBoolean("showChargeEstimate", true)
        val showMedia = prefs.getBoolean("showMedia", true)
        val showLyrics = prefs.getBoolean("showLyrics", true)
        val showTemperature = prefs.getBoolean("showTemperature", false)
        val showPowerWatt = prefs.getBoolean("showPowerWatt", false)
        val showVoltage = prefs.getBoolean("showVoltage", false)
        val showChargeSpeed = prefs.getBoolean("showChargeSpeed", false)

        val widgets = HashMap<WidgetId, WidgetConfig>()
        for (id in WidgetId.ACTIVE) {
            val visible = when (id) {
                WidgetId.CLOCK -> showClock || showDate
                WidgetId.BATTERY -> showBattery
                WidgetId.CHARGING -> showChargeEstimate || showTemperature ||
                    showPowerWatt || showVoltage || showChargeSpeed
                WidgetId.MUSIC -> showMedia
                WidgetId.LYRICS -> showLyrics
                WidgetId.NEWS_CARDS, WidgetId.NEWS_TICKER -> true
                // v2.0.5: 通知カードは v1.x でも常に表示していたので既定で表示 ON。
                WidgetId.NOTIFICATION -> true
                else -> false
            }
            widgets[id] = WidgetConfig(visible = visible)
        }
        return LayoutConfig(
            preset = LayoutPreset.DASHBOARD,
            customOrder = WidgetId.DEFAULT_ORDER,
            widgets = widgets,
            freePlacement = false
        )
    }

    /** SharedPreferences の全項目を JSON へ（型を保ったまま）。 */
    private fun snapshot(prefs: SharedPreferences): JSONObject {
        val root = JSONObject()
        for ((key, value) in prefs.all) {
            if (key == null || value == null) continue
            when (value) {
                is Boolean -> root.put(key, value)
                is Int -> root.put(key, value)
                is Long -> root.put(key, value)
                is Float -> root.put(key, value.toDouble())
                is String -> root.put(key, value)
                is Set<*> -> {
                    val arr = JSONArray()
                    value.forEach { arr.put(it.toString()) }
                    root.put(key, arr)
                }
                else -> root.put(key, value.toString())
            }
        }
        return root
    }
}
