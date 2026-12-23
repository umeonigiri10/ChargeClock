package com.umeonigiri.chargescreensaver.service

import android.content.Context
import android.content.SharedPreferences

/**
 * 「そのアプリの再生／一時停止は、コントローラー操作よりメディアキーのほうが届く」という
 * 学習結果を覚えておく（v1.3.4）。
 *
 * Apple Music のように、`PlaybackState.actions` で操作を宣言していても外部コントローラーからの
 * `play()` / `pause()` を捨てるアプリがある。毎回それを1.4秒かけて確かめ直すと
 * 「押しても反応しない」と感じる時間が生まれるので、一度分かったら次からはキーを先に送る。
 *
 * 保存先は設定と同じ `charge_clock_prefs`（充電画面が消えても覚えている）。
 */
object PlaybackRouteMemory {

    private const val PREFIX = "media_keys_first_"

    private var preferences: SharedPreferences? = null

    /** メモリ上のキャッシュ（SharedPreferences の読み直しを減らす）。 */
    private val cache = mutableMapOf<String, Boolean>()

    fun init(context: Context) {
        val prefs = context.applicationContext
            .getSharedPreferences(MediaNotificationListenerService.PREFS_NAME, Context.MODE_PRIVATE)
        preferences = prefs
        for (key in prefs.all.keys) {
            if (!key.startsWith(PREFIX)) continue
            val packageName = key.removePrefix(PREFIX)
            cache[packageName] = prefs.getBoolean(key, false)
        }
    }

    /** そのアプリではキーを先に送るべきか。 */
    fun prefersKeys(packageName: String): Boolean {
        if (packageName.isEmpty()) return false
        return cache[packageName] ?: false
    }

    /**
     * 1つの操作の結果を記録する。
     *
     * - キーだけの手で成功した（コントローラー操作は効かなかった）→ 次からキーを先に。
     * - キーを先に送ったのに効かず、コントローラー操作で成功した → 学習を取り消す。
     * - `TransportAndKey`（同時送信）で成功したときは、どちらが効いたか分からないので変えない。
     */
    fun noteResult(packageName: String, step: PlayPauseStep, success: Boolean) {
        if (packageName.isEmpty() || !success) return
        when (step) {
            is PlayPauseStep.Key -> set(packageName, true)
            PlayPauseStep.Transport -> set(packageName, false)
            is PlayPauseStep.TransportAndKey, PlayPauseStep.Notification -> Unit
        }
    }

    /** 学習を忘れる（診断画面のリセット用）。 */
    fun forget(packageName: String) {
        if (packageName.isEmpty()) return
        cache.remove(packageName)
        preferences?.edit()?.remove(PREFIX + packageName)?.apply()
    }

    private fun set(packageName: String, keysFirst: Boolean) {
        if (cache[packageName] == keysFirst) return
        cache[packageName] = keysFirst
        preferences?.edit()?.putBoolean(PREFIX + packageName, keysFirst)?.apply()
    }
}
