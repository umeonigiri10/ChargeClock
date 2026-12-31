package com.umeonigiri.chargescreensaver.service

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.umeonigiri.chargescreensaver.data.AtMusicArtCache
import com.umeonigiri.chargescreensaver.data.AtMusicRepository

/**
 * 1秒ティッカーを回すかの判断（v1.9.12）。Android の型を持たないので、ユニットテストで確かめる。
 *
 * 集計が OFF のとき、曲が無いとき、再生中でないときは回さない。
 * 設定を ON に戻したときも、この判断をその場でもう一度行う（[AtMusicMonitor.onSettingChanged]）。
 */
internal object AtMusicTickGate {
    fun shouldTick(
        enabled: Boolean,
        active: Boolean,
        hasSong: Boolean,
        playing: Boolean
    ): Boolean = enabled && active && hasSong && playing

    /** その状態を観測してよいか（ティッカーを回さない一時停止中でも、締めの1回は観測する）。 */
    fun shouldObserve(enabled: Boolean, active: Boolean, hasSong: Boolean): Boolean =
        enabled && active && hasSong
}

/**
 * v1.8.2: 「at Music」の集計を回す小さなティッカー。
 *
 * ChargeClock はすでに通知リスナー（[MediaNotificationListenerService]）で
 * `MediaController` を掴んでいるので、そのセッション状態が変わるたびに
 * [onMediaState] が呼ばれる。再生中だけ 1 秒おきに [MediaSessionHolder.state] を
 * 読み直して [AtMusicRepository.observe] へ渡す（新しい権限・Foreground Service は
 * 増やさない）。
 *
 * 画面が消えていても再生中なら数え続ける。Doze でティックが数十秒遅れても、
 * 再生位置を書いた時刻からの経過で補うので、その間に進んだ分は数えられる
 * （数え方そのものは [com.umeonigiri.chargescreensaver.data.AtMusicTracker]）。
 */
internal object AtMusicMonitor {

    /** 再生中の観測間隔。 */
    private const val TICK_MS = 1_000L

    private val handler = Handler(Looper.getMainLooper())
    private var appContext: Context? = null
    private var ticking = false

    private val tick = object : Runnable {
        override fun run() {
            val context = appContext ?: run {
                ticking = false
                return
            }
            val state = MediaSessionHolder.state.value
            if (!AtMusicRepository.isEnabled(context)) {
                ticking = false
                return
            }
            if (!state.isActive) {
                // 曲名が消えた・セッションが終わった: 数えている分を締める。
                ticking = false
                AtMusicRepository.onSessionLost(context)
                return
            }
            if (!state.playingStrict) {
                // 一時停止・バッファリング: ティッカーは止める（セッションは締めない）。
                ticking = false
                return
            }
            AtMusicRepository.observe(
                context = context,
                title = state.title,
                artist = state.artist,
                durationMs = state.durationMs,
                playing = true,
                positionMs = state.positionMs,
                positionUpdatedAtElapsedMs = state.lastPositionUpdateElapsedMs,
                playbackSpeed = state.playbackSpeed,
                mediaId = state.mediaId
            )
            // v1.8.3: 曲リスト用のジャケット。同じ曲は2回目以降何もしない（内部で省く）。
            AtMusicArtCache.capture(context, state.title, state.artist, state.albumArt)
            handler.postDelayed(this, TICK_MS)
        }
    }

    /** [MediaSessionHolder.init] から呼ぶ。以後は状態の更新だけで動く。 */
    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    /**
     * セッション状態が変わるたびに呼ぶ（曲・再生／一時停止・シーク・停止）。
     *
     * ここで 1 回観測しておくことで、1 秒ティックを待たずに「止まるまでに
     * 再生されていた分」を数えられる。
     */
    fun onMediaState(state: MediaInfoState) {
        val context = appContext ?: return
        val enabled = AtMusicRepository.isEnabled(context)
        val hasSong = state.isActive && state.title.isNotBlank() && state.artist.isNotBlank()
        if (!AtMusicTickGate.shouldObserve(enabled, state.isActive, hasSong)) {
            stopTicker()
            if (enabled) AtMusicRepository.onSessionLost(context)
            return
        }
        observeState(context, state)
        if (AtMusicTickGate.shouldTick(enabled, state.isActive, hasSong, state.playingStrict)) {
            ensureTicker()
        } else {
            stopTicker()
        }
    }

    /** 設定で集計を OFF にしたとき・アプリを閉じるとき。 */
    fun stop() {
        stopTicker()
    }

    /**
     * 集計の ON/OFF を切り替えたときに呼ぶ（v1.9.12）。
     *
     * v1.9.11 まではティッカーを始めるのが [onMediaState] だけだった。そのため
     * 「OFF → ON に戻す」とき、すでに音楽が再生中でセッション状態がしばらく変わらないと
     * （画面を開いていないときはポーリングも回らないため）**監視が再開しない**ことがあった。
     * 設定を切り替えた時点で、いまの状態を見てティッカーをかけ直す。
     */
    fun onSettingChanged() {
        val context = appContext ?: return
        val enabled = AtMusicRepository.isEnabled(context)
        val state = MediaSessionHolder.state.value
        val hasSong = state.isActive && state.title.isNotBlank() && state.artist.isNotBlank()
        if (!AtMusicTickGate.shouldObserve(enabled, state.isActive, hasSong)) {
            stopTicker()
            return
        }
        // 再生中なら、ON にした時点から数え直せるよう1回観測してからティッカーを回す。
        observeState(context, state)
        if (AtMusicTickGate.shouldTick(enabled, state.isActive, hasSong, state.playingStrict)) {
            ensureTicker()
        } else {
            stopTicker()
        }
    }

    /** 1回ぶん観測し、曲リスト用のジャケットも必要なら保存する。 */
    private fun observeState(context: Context, state: MediaInfoState) {
        AtMusicRepository.observe(
            context = context,
            title = state.title,
            artist = state.artist,
            durationMs = state.durationMs,
            playing = state.playingStrict,
            positionMs = state.positionMs,
            positionUpdatedAtElapsedMs = state.lastPositionUpdateElapsedMs,
            playbackSpeed = state.playbackSpeed,
            mediaId = state.mediaId
        )
        AtMusicArtCache.capture(context, state.title, state.artist, state.albumArt)
    }

    private fun ensureTicker() {
        if (ticking) return
        ticking = true
        handler.postDelayed(tick, TICK_MS)
    }

    private fun stopTicker() {
        ticking = false
        handler.removeCallbacks(tick)
    }

}
