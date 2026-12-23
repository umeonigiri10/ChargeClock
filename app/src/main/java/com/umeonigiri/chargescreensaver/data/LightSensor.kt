package com.umeonigiri.chargescreensaver.data

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/**
 * 照度センサー（[Sensor.TYPE_LIGHT]）の購読（v1.9.24）。
 *
 * 依頼（メール2）「ChargeScreensaverの画面表示中に必要な範囲でセンサーを利用する」
 * 「画面終了時や画面表示が不要になった時点でセンサーリスナーを確実に解除し、
 * バッテリー消費を抑える」「照度センサーが搭載されていない、または値を取得できない場合は、
 * 自動モードを選択できないようにするか、手動モードへ安全にフォールバックしてユーザーに知らせる」。
 *
 * 購読は [start] から [stop] までだけで、Activity／DreamService の表示中に限る。
 * 解除は何度呼んでも安全（回転・再生成で `stop` が重なっても壊れない）。
 * 値は [onLux] に（lux, その時刻 ms）で渡す。コールバックはメインスレッドで来る。
 */
internal class LightSensorSource(context: Context) : SensorEventListener {

    private val manager: SensorManager? =
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    private val sensor: Sensor? = manager?.getDefaultSensor(Sensor.TYPE_LIGHT)

    private var registered = false

    /** 照度を受け取る先（lux, `SystemClock.elapsedRealtime()`）。 */
    var onLux: ((Float, Long) -> Unit)? = null

    /** この端末に照度センサーがあるか（無ければ自動モードは選べない）。 */
    val isAvailable: Boolean get() = sensor != null

    /** 購読を始める。始められたら true（センサーが無い・登録に失敗したときは false）。 */
    fun start(): Boolean {
        if (registered) return true
        val target = sensor ?: return false
        val service = manager ?: return false
        registered = try {
            service.registerListener(
                this,
                target,
                SensorManager.SENSOR_DELAY_UI,
                Handler(Looper.getMainLooper())
            )
        } catch (_: Exception) {
            false
        }
        return registered
    }

    /** 購読をやめる。何度呼んでも安全。 */
    fun stop() {
        if (!registered) return
        registered = false
        try {
            manager?.unregisterListener(this)
        } catch (_: Exception) {
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (!registered) return
        if (event.sensor?.type != Sensor.TYPE_LIGHT) return
        val lux = event.values.firstOrNull() ?: return
        onLux?.invoke(lux, SystemClock.elapsedRealtime())
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // 照度センサーの精度が変わっても、値はそのまま使う。
    }
}

/** この端末に照度センサーがあるか（設定画面の表示に使う）。 */
internal fun hasLightSensor(context: Context): Boolean {
    val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return false
    return manager.getDefaultSensor(Sensor.TYPE_LIGHT) != null
}
