package com.umeonigiri.chargescreensaver.audio

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.audiofx.AudioEffect
import android.media.audiofx.Visualizer
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** オーディオビジュアライザーの状態（v1.4.9）。 */
enum class AudioVisualizerStatus {
    /** 止めている（再生していない・設定がOFF）。 */
    IDLE,

    /** 取得できている。 */
    ACTIVE,

    /** `RECORD_AUDIO` の実行時権限がない。 */
    PERMISSION_REQUIRED,

    /** 端末・再生アプリの都合で取得できない（音声出力が保護されている等）。 */
    UNAVAILABLE
}

/** 起動してよいかの判定（純粋関数。テスト用に切り出し）。 */
object VisualizerActivation {
    fun shouldRun(
        settingEnabled: Boolean,
        isPlaying: Boolean,
        hasPermission: Boolean
    ): Boolean = settingEnabled && isPlaying && hasPermission
}

/** `RECORD_AUDIO` の実行時権限の確認。 */
object AudioVisualizerPermission {

    val PERMISSION: String = Manifest.permission.RECORD_AUDIO

    fun hasPermission(context: Context): Boolean = try {
        context.checkSelfPermission(PERMISSION) == PackageManager.PERMISSION_GRANTED
    } catch (_: RuntimeException) {
        false
    }
}

/**
 * 再生中の音楽に合わせて動くオーディオビジュアライザー（v1.4.9 / v1.4.10）。
 *
 * Android の [Visualizer]（effect id 0 = 出力ミックス）から FFT を受け取り、
 * [VisualizerBands] で作ったバーの値を [levels] として流す。
 *
 * **クラッシュ厳禁**の方針で、権限なし・端末非対応・他アプリによる取得の失敗などは
 * すべて握って [status] に表すだけにし、画面（Activity / DreamService）は絶対に落とさない。
 *
 * v1.4.10: 実機で「バーが動かない」との報告を受け、次の3つを足した。
 *  - 失敗の理由（例外名・メッセージ・API の戻り値）を VisualizerDiagnostics に残す。
 *  - `setCaptureSize` / `setDataCaptureListener` / `setEnabled` は例外ではなく戻り値で
 *    失敗することがあるため、戻り値も確かめる（v1.4.9 までは見ていなかった）。
 *  - 有効化できたのに FFT が届かない場合を [hasStalledFrames] で検出できるようにする。
 *
 * v1.5.2: 解析を [VisualizerAnalyzer]（RMS + AGC + 隣接ブレンド + 山型）に任せ、
 * ここでの時間方向の平滑化はやめた。FFT は最大 30fps で届くが、表示側の
 * `AudioVisualizerBars` がディスプレイのフレーム（60fps+）に合わせて補間するので、
 * ここでさらに鈍らせると動きが遅れて見える。届いたフレームはそのまま流す。
 *
 * v1.5.3: AGC の減衰を実時間で扱うため、前のフレームからの経過時間を計って
 * [VisualizerAnalyzer.analyze] へ渡す。フレームの間隔が端末や曲によって変わっても、
 * 天井の上げ下げの速さは同じになる。
 *
 * v1.5.4: 解析の中身を「リニア RMS ＋ べき乗コントラスト（`pow(1.6f)`）＋
 * 時間独立 AGC（上げ `1-exp(-8dt)`・下げ `1-exp(-0.8dt)`）」へ入れ替えた。
 * ここ（Android に触る側）は FFT を渡して結果を流すだけで、`dt` の計り方は v1.5.3 のまま。
 *
 * v1.5.5: 実機で「小さくなりすぎ」だったため、天井の余白 1.15 → 1.05・コントラスト
 * 1.6 乗 → 0.75 乗へ（計算は [VisualizerAnalyzer] の中だけ。ここは変わらない）。
 *
 * v1.5.6: 実機で「平等の高さで動くように」「全体の動きが同じ」だったため、山型を撤廃し、
 * 全体＋帯域別のハイブリッド AGC とコントラスト 1.30 乗へ（計算は [VisualizerAnalyzer] の中）。
 *
 * v1.5.7: v1.5.6 でも「完全に同じように動いてる」だった真因を修正。
 * `onFftDataCapture` / `getSamplingRate()` の samplingRate は Hz ではなく **mHz** なので、
 * [VisualizerBands.normalizeSamplingRateHz] で Hz へ直してから帯域を組む。
 * v1.4.9〜v1.5.6 は 4800万を Hz として扱い、6バーすべてが同じ1ビンを見ていた。
 *
 * v1.5.8: 実機の「左しか大きく動いてない」を受け、帯域を 60Hz〜6kHz へ集中させ、
 * 高域補正・帯域別天井の比重を強化（計算は [VisualizerAnalyzer] の中）。ここでは、
 * 公式仕様どおり `Visualizer.getSamplingRate()` を `setEnabled(true)` の**後**に読むようにした。
 */
class AudioVisualizerMonitor(context: Context) {

    private val appContext = context.applicationContext

    private val _levels = MutableStateFlow(FloatArray(VisualizerBands.BAR_COUNT))
    val levels: StateFlow<FloatArray> = _levels.asStateFlow()

    private val _status = MutableStateFlow(AudioVisualizerStatus.IDLE)
    val status: StateFlow<AudioVisualizerStatus> = _status.asStateFlow()

    private var visualizer: Visualizer? = null
    private var bars: List<VisualizerBar> = emptyList()
    private var sampleRateHz: Int = 44_100
    private val analyzer = VisualizerAnalyzer()

    /** 生成した時刻と、最後に FFT を受け取った時刻（[hasStalledFrames] 用）。 */
    private var createdMs: Long = 0L

    @Volatile
    private var lastFftMs: Long = 0L

    /**
     * 取得を開始／停止する。何度呼んでもよく、失敗しても例外は投げない。
     * 返り値は呼び出し後の [status]。
     */
    @Synchronized
    fun setActive(active: Boolean): AudioVisualizerStatus {
        if (!active) {
            stopInternal()
            _status.value = AudioVisualizerStatus.IDLE
            return _status.value
        }
        if (!AudioVisualizerPermission.hasPermission(appContext)) {
            stopInternal()
            VisualizerDiagnostics.record(null)
            _status.value = AudioVisualizerStatus.PERMISSION_REQUIRED
            return _status.value
        }
        if (visualizer != null) {
            _status.value = AudioVisualizerStatus.ACTIVE
            return _status.value
        }

        var created: Visualizer? = null
        try {
            created = Visualizer(0)
            val captureSize = VisualizerBands.chooseCaptureSize(
                Visualizer.getCaptureSizeRange().let { range ->
                    range.first()..range.last()
                }
            )
            val sizeStatus = created.setCaptureSize(captureSize)
            if (sizeStatus != AudioEffect.SUCCESS) {
                fail(VisualizerDiagnostics.describe(sizeStatus, "setCaptureSize"), created)
                return _status.value
            }
            // 30fps 相当（mHz）。端末が対応する最大がそれより低ければ最大まで。
            val rate = minOf(Visualizer.getMaxCaptureRate(), 30_000)
            analyzer.reset()
            lastFftMs = 0L

            val listenerStatus = created.setDataCaptureListener(
                object : Visualizer.OnDataCaptureListener {
                    override fun onWaveFormDataCapture(
                        visualizer: Visualizer?,
                        waveform: ByteArray?,
                        samplingRate: Int
                    ) = Unit

                    override fun onFftDataCapture(
                        visualizer: Visualizer?,
                        fft: ByteArray?,
                        samplingRate: Int
                    ) {
                        onFft(fft, samplingRate)
                    }
                },
                rate,
                false,
                true
            )
            if (listenerStatus != AudioEffect.SUCCESS) {
                fail(VisualizerDiagnostics.describe(listenerStatus, "setDataCaptureListener"), created)
                return _status.value
            }

            val enableStatus = created.setEnabled(true)
            if (enableStatus != AudioEffect.SUCCESS) {
                fail(VisualizerDiagnostics.describe(enableStatus, "setEnabled"), created)
                return _status.value
            }

            // v1.5.8: `Visualizer.getSamplingRate()` は公式仕様上 `setEnabled(true)` の
            //         **後**に正しい値が返るので、初期の帯域はここで組む（それまでは `bars` が空で、
            //         届いた最初の FFT で `onFft` が組み直す）。値は mHz 表記なので Hz へ直す。
            sampleRateHz = VisualizerBands.normalizeSamplingRateHz(
                try {
                    created?.samplingRate ?: 0
                } catch (_: RuntimeException) {
                    0
                }
            )
            bars = VisualizerBands.barLayout(captureSize, sampleRateHz)

            visualizer = created
            createdMs = SystemClock.elapsedRealtime()
            VisualizerDiagnostics.record(null)
            _status.value = AudioVisualizerStatus.ACTIVE
        } catch (e: RuntimeException) {
            // 端末・OS・他アプリの状態（音声出力の保護、Visualizer の数上限、API 非対応など）で
            // RuntimeException / IllegalStateException / UnsupportedOperationException が飛ぶ。
            // ここで落とすとスクリーンセーバーごと消えるので、状態と理由だけ残して諦める。
            fail(VisualizerDiagnostics.describe(e), created)
        } catch (e: LinkageError) {
            // ごく古い端末・特殊な ROM で audiofx 自体がない場合
            fail(VisualizerDiagnostics.describe(e), created)
        }
        return _status.value
    }

    /**
     * 有効化できたのに FFT が届かないまま [NO_FRAME_TIMEOUT_MS] 以上たったか。
     * 呼び出し側は [reportStalledFrames] で状態を落として取り直す。
     */
    fun hasStalledFrames(nowMs: Long = SystemClock.elapsedRealtime()): Boolean {
        if (visualizer == null) return false
        val base = if (lastFftMs > 0L) lastFftMs else createdMs
        return base > 0L && nowMs - base > NO_FRAME_TIMEOUT_MS
    }

    /** FFT が来ないまま止まっていることを、理由つきで UNAVAILABLE として残す。 */
    @Synchronized
    fun reportStalledFrames() {
        if (visualizer == null) return
        fail("no-fft-frames (${NO_FRAME_TIMEOUT_MS}ms)", visualizer)
    }

    /** 画面の破棄時に必ず呼ぶ。Visualizer を無効化して解放する。 */
    fun close() {
        setActive(false)
    }

    private fun fail(reason: String, current: Visualizer?) {
        releaseQuietly(current)
        visualizer = null
        bars = emptyList()
        createdMs = 0L
        lastFftMs = 0L
        analyzer.reset()
        _levels.value = FloatArray(VisualizerBands.BAR_COUNT)
        VisualizerDiagnostics.record(reason)
        _status.value = AudioVisualizerStatus.UNAVAILABLE
    }

    private fun releaseQuietly(target: Visualizer?) {
        if (target == null) return
        try {
            target.setEnabled(false)
        } catch (_: Throwable) {
            // すでに無効・解放済みなら何もしない
        }
        try {
            target.release()
        } catch (_: Throwable) {
            // 解放の失敗も無視する（アプリを落とさないことを優先）
        }
    }

    private fun onFft(fft: ByteArray?, samplingRate: Int) {
        if (fft == null || fft.isEmpty()) return
        // v1.5.3: AGC の上げ下げを実時間で扱うため、前のフレームからの経過時間を渡す。
        val nowMs = SystemClock.elapsedRealtime()
        val previousMs = lastFftMs
        val dtSeconds = if (previousMs <= 0L || nowMs <= previousMs) {
            VisualizerBands.DEFAULT_FRAME_SECONDS
        } else {
            (nowMs - previousMs) / 1000f
        }
        lastFftMs = nowMs
        try {
            // v1.5.7: onFftDataCapture の samplingRate は **mHz（ミリヘルツ）** で届く
            //         （44.1kHz = 44_100_000）。正規化せず Hz として使うと全バーが 1 ビンに潰れる。
            val normalizedHz = VisualizerBands.normalizeSamplingRateHz(samplingRate)
            if (normalizedHz != sampleRateHz) {
                sampleRateHz = normalizedHz
                bars = VisualizerBands.barLayout(fft.size, sampleRateHz, bars.size.coerceAtLeast(1))
            }
            if (bars.isEmpty()) {
                bars = VisualizerBands.barLayout(fft.size, sampleRateHz)
                analyzer.reset()
            }
            // v1.5.6: RMS → 線形傾斜補正 → 全体＋帯域別 AGC（上げ 1-exp(-8dt)・下げ 1-exp(-0.8dt)）
            //         → バーごとの天井（v1.5.8: 全体 15%＋帯域 85%）の1.05倍を満点に pow(1.30) → 平等な重み。
            _levels.value = analyzer.analyze(fft, bars, dtSeconds)
        } catch (_: RuntimeException) {
            // 壊れた FFT が来ても落とさない（次のフレームを待つ）
        }
    }

    private fun stopInternal() {
        val current = visualizer
        visualizer = null
        createdMs = 0L
        lastFftMs = 0L
        analyzer.reset()
        releaseQuietly(current)
        _levels.value = FloatArray(VisualizerBands.BAR_COUNT)
    }

    companion object {
        /** これ以上 FFT が来なければ「動いていない」とみなす（無音でも FFT は届く）。 */
        const val NO_FRAME_TIMEOUT_MS = 4_000L
    }
}
