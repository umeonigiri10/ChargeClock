package com.umeonigiri.chargescreensaver.data

import android.content.Context
import android.content.SharedPreferences

/**
 * v2.5.9: 本番スクリーンセーバー（`DreamService`）の傾き自動回転の診断記録。
 *
 * 実機で「回らない」ときに、OS 側でセンサーが止められているのか、こちらの設定・配線で
 * 弾かれているのかを切り分けられるよう、最後の夢セッションの状態を残す。
 * 画面いっぱいの夢の最中に設定を開けないので、**次にアプリを開いたとき**に「診断」カードで読める。
 */
data class DreamRotationSnapshot(
    /** 記録した時刻（epoch ms）。0 は未記録。 */
    val updatedAtMs: Long = 0L,
    /** 夢の間にアクティブだったレイアウトの「横向きを許可する」。 */
    val allowLandscape: Boolean = false,
    /** 加速度（または重力）センサーの購読に成功したか。 */
    val sensorRegistered: Boolean = false,
    /** 購読したセンサーの名前。 */
    val sensorName: String? = null,
    /** 夢の間に受け取ったセンサーのイベント数。 */
    val callbacks: Int = 0,
    /** 最後に受け取った角度（0..359、決められなければ -1）。未受信は null。 */
    val lastAngle: Int? = null,
    /** デバウンス後の回転角（0 / 90 / -90）。 */
    val rotationDegrees: Int = 0,
    /** 夢の窓の実測幅（px）。 */
    val windowWidthPx: Int = 0,
    /** 夢の窓の実測高さ（px）。 */
    val windowHeightPx: Int = 0,
    /** 実際にコンテンツへ適用した回転角（0 / 90 / -90）。 */
    val appliedDegrees: Int = 0
) {
    /** 記録が1件でもあるか。 */
    val hasRecord: Boolean get() = updatedAtMs > 0L

    /**
     * 診断カードに出す1行の要約。Android に依存しない純粋な文字列整形。
     */
    fun summary(): String {
        if (!hasRecord) return "まだ本番スクリーンセーバーの記録がありません"
        val sensor = when {
            !sensorRegistered -> "センサー購読: 失敗（センサーなし／登録不可）"
            sensorName.isNullOrBlank() -> "センサー購読: 成功"
            else -> "センサー購読: 成功（$sensorName）"
        }
        val angle = lastAngle?.let { "$it°" } ?: "未受信"
        val win = if (windowWidthPx > 0 && windowHeightPx > 0) {
            "${windowWidthPx}×${windowHeightPx}px"
        } else {
            "未計測"
        }
        return listOf(
            sensor,
            "受信: ${callbacks}回・最後の角度: $angle",
            "横向き許可: ${if (allowLandscape) "ON" else "OFF"}",
            "窓: $win",
            "判定: ${rotationDegrees}° → 適用: ${appliedDegrees}°"
        ).joinToString("\n")
    }
}

/** 最後の夢セッションの傾き自動回転の記録を SharedPreferences に保存・読み出しする。 */
object DreamRotationDiagnostics {

    private const val PREFS_NAME = "chargeclock_dream_rotation"
    private const val KEY_UPDATED = "updated_at_ms"
    private const val KEY_ALLOW = "allow_landscape"
    private const val KEY_REGISTERED = "sensor_registered"
    private const val KEY_SENSOR_NAME = "sensor_name"
    private const val KEY_CALLBACKS = "callbacks"
    private const val KEY_LAST_ANGLE = "last_angle"
    private const val KEY_ROTATION = "rotation_degrees"
    private const val KEY_WINDOW_W = "window_width_px"
    private const val KEY_WINDOW_H = "window_height_px"
    private const val KEY_APPLIED = "applied_degrees"

    fun save(context: Context, snapshot: DreamRotationSnapshot) {
        runCatching {
            prefs(context).edit()
                .putLong(KEY_UPDATED, snapshot.updatedAtMs)
                .putBoolean(KEY_ALLOW, snapshot.allowLandscape)
                .putBoolean(KEY_REGISTERED, snapshot.sensorRegistered)
                .putString(KEY_SENSOR_NAME, snapshot.sensorName)
                .putInt(KEY_CALLBACKS, snapshot.callbacks)
                .putInt(KEY_LAST_ANGLE, snapshot.lastAngle ?: -100)
                .putInt(KEY_ROTATION, snapshot.rotationDegrees)
                .putInt(KEY_WINDOW_W, snapshot.windowWidthPx)
                .putInt(KEY_WINDOW_H, snapshot.windowHeightPx)
                .putInt(KEY_APPLIED, snapshot.appliedDegrees)
                .apply()
        }
    }

    fun load(context: Context): DreamRotationSnapshot = runCatching {
        val p = prefs(context)
        val angleRaw = p.getInt(KEY_LAST_ANGLE, -100)
        DreamRotationSnapshot(
            updatedAtMs = p.getLong(KEY_UPDATED, 0L),
            allowLandscape = p.getBoolean(KEY_ALLOW, false),
            sensorRegistered = p.getBoolean(KEY_REGISTERED, false),
            sensorName = p.getString(KEY_SENSOR_NAME, null),
            callbacks = p.getInt(KEY_CALLBACKS, 0),
            lastAngle = if (angleRaw == -100) null else angleRaw,
            rotationDegrees = p.getInt(KEY_ROTATION, 0),
            windowWidthPx = p.getInt(KEY_WINDOW_W, 0),
            windowHeightPx = p.getInt(KEY_WINDOW_H, 0),
            appliedDegrees = p.getInt(KEY_APPLIED, 0)
        )
    }.getOrDefault(DreamRotationSnapshot())

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
