package com.umeonigiri.chargescreensaver.audio

import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * 1本のバーが受け持つ帯域・重み・高音補正（v1.5.6）。
 *
 * v1.5.0 で「左から低音→高音の階段」をやめて中央が高い山型にしたが、実機では
 * 「真ん中を高くする必要はない」「平等の高さで動くように」との返答があったため、
 * v1.5.6 で **山型を完全に撤廃**し、王道の「左から右へ低音→高音」へ戻した。
 *  - [range] そのバーが見る FFT ビン（v1.5.8: 60Hz〜6kHz の対数6分割）
 *  - [weight] 高さの重み。v1.5.6 は **すべて `1.0f`（平等）**
 *  - [tiltDb] 高音側の減衰を補うスペクトル傾斜補正（左端が 0dB、右端ほど大きい。v1.5.8 は最大 12dB）
 */
data class VisualizerBar(
    val range: IntRange,
    val weight: Float,
    val tiltDb: Float
)

/**
 * オーディオビジュアライザーの計算部分（v1.4.9〜v1.5.8）。
 *
 * Android の `Visualizer` が返す FFT のバイト列を、低音〜高音を対数的に区切った
 * 縦バー（0f..1f）へ変換する。ここは Android に触らない純粋な関数だけにして、
 * 端末なしでもユニットテストで確かめられるようにしている。
 *
 * FFT の並びは Android の `Visualizer.getFft(byte[])` の仕様どおり（v1.4.10 で修正）:
 *  - 値は **8bit 符号付き**（-128..127、無音は 0）。無音を `(b and 0xFF) - 128` で
 *    扱うと -1.0 になり、バーが振り切れたまま止まるので、そのまま /127 で正規化する。
 *  - 並びは **実部・虚部のインターリーブ**。`fft[0]` は DC の実部、`fft[1]` は Nyquist の実部で、
 *    周波数ビン `k` は `re = fft[2k]`、`im = fft[2k+1]`。前半が実部・後半が虚部ではない。
 *  - ビン `k` の周波数は `k * samplingRate / captureSize` Hz（Nyquist は `captureSize / 2`）。
 *
 * ## v1.5.6: 全バー平等（山型の撤廃）＋ ハイブリッド AGC（全体＋帯域別）
 *
 * v1.5.5 は「真ん中が高くなる必要はない」「平等の高さで動くように」に加えて、
 * **「なんかまだ全体の動きが同じなんだよね」** という返答になった。原因は2つ:
 *  1. 並びが山型（中央ほど高く、外側ほど低い）だったこと
 *  2. **全バーが「全体の最大エネルギー `globalCeiling`」1つだけで割られていた**ため、
 *     曲全体の音量に合わせて全部のバーが同じように上下していたこと
 *     （さらに [CONTRAST_GAMMA] 0.75 が帯域間の差を縮めていた）
 *
 * v1.5.6 で次のように変えた:
 *  1. **山型を撤廃**（[barWeights] はすべて `1.0f`）。帯域は [bandRanges] をそのまま
 *     **左から右へ低音（45Hz）→高音（15kHz）** に並べる（山型の折り畳みはやめた）。
 *  2. **ハイブリッド AGC**。`VisualizerAnalyzer` が全体の天井に加えて**バーごとの天井**
 *     `bandCeilings[i]` を持ち、各バーの基準天井を
 *     `0.35 * globalCeiling + 0.65 * bandCeilings[i]` にする（[effectiveCeiling]）。
 *     → 曲全体の強弱（35%）は保ちつつ、低音（キック/ベース）・中音（ボーカル）・
 *       高音（シンバル/ギター）が **それぞれの鳴り方で独立に伸び縮み** する。
 *       無音帯域は `0.35 * globalCeiling` と [MIN_CEILING] が抑えるので暴走しない。
 *  3. **コントラスト**を [CONTRAST_GAMMA] `0.75` → **`1.30`** へ（v1.5.4 の 1.6 ほど
 *     沈めず、v1.5.5 の 0.75 ほど潰さない中庸）。ピーク帯域 ~0.94・半分 ~0.38・
 *     1/4 ~0.16 となり、曲の中で各バーがバラバラに動く。
 *  4. [HEADROOM] 1.05・60fps 補間・高さ 26dp・丸ドット最小サイズは v1.5.5 のまま。
 *
 * ## v1.5.8: 60Hz〜6kHz へ集中＋高域補正・帯域独立性の強化
 *
 * v1.5.7 で6本が別々に動くようになったが、実機では **「左しか大きく動いてない」**（右の5〜6本目、
 * 特に6本目がほとんど丸ドット）。原因は2つ:
 *  1. [MAX_HZ] 15kHz が高すぎた。5〜15kHz は商業音楽（特に圧縮音源）ではエネルギーが極端に
 *     少なく、数百ビンの RMS 平均ではほぼ無音になる。→ **60Hz〜6kHz** へ集中
 *  2. `0.35 * 全体 + 0.65 * 帯域` の天井と [TILT_DB] 6dB では、低音が大きい曲のときに
 *     右の高音バーが **0.15 程度までしか伸びられなかった** → **0.15 * 全体 + 0.85 * 帯域** と
 *     **12dB** の傾斜補正へ
 *
 * ## v1.5.5: v1.5.3 と v1.5.4 の真ん中へ
 *
 * v1.5.4 は「常に MAX」を解消したが、実機では **中〜弱帯域が 0.09〜0.26 まで沈みすぎて**
 * 「今度は小さくなりすぎてる」となった。そこで天井の余白とコントラストの強さを半分ほどに戻した
 * （[HEADROOM] 1.15 → 1.05、[CONTRAST_GAMMA] 1.6 → 0.75）。
 *
 * ## v1.5.4: dB の 40dB 窓をやめ、リニア RMS ＋ べき乗コントラストへ
 *
 * v1.5.3 は「dB オートレベリング＋40dB 表示ウィンドウ」にしたが、実機では
 * **全部のバーが常に MAX 付近で小刻みに震える**だけになった（本人の言葉で「なんかきもい」）。
 * 現代の商業音楽は帯域間の差が 10〜20dB に収まるため、40dB の窓に写すと一番弱い帯域でも
 * 0.60〜0.88 の上部に張り付いてしまうのが原因だった。
 */
object VisualizerBands {

    /** 既定のバーの本数（v1.4.10: 12 → 6）。 */
    const val BAR_COUNT = 6

    /**
     * 帯域の下限・上限（Hz）（v1.5.8: 45Hz〜15kHz → **60Hz〜6kHz**）。
     *
     * v1.5.7 で6本が別々のビンを見るようになったが、実機では「左しか大きく動いてない」
     * （右の5〜6本目が丸ドット〜わずかな動きだけ）。商業音楽（特に圧縮音源）は
     * 5〜15kHz のエネルギーが極端に少なく、数百ビンの RMS 平均ではほぼ無音になるため。
     * ベース・ボーカル・ギター・スネア・ハイハットが詰まった 60Hz〜6kHz を対数6分割すると、
     * 右のバーにもしっかり音楽のエネルギーが入る。
     */
    const val MIN_HZ = 60f
    const val MAX_HZ = 6_000f

    /** 8bit の FFT 値（符号付き -128..127）をこの値で割って 0f..1f 前後に正規化する。 */
    private const val FULL_SCALE = 127f

    /**
     * 高音側の減衰を補うスペクトル傾斜補正（dB）。右のバーほど大きく持ち上げる。
     *
     * 線形ゲイン（[tiltGain]）として各帯域の RMS に掛ける。6dB で約2倍・12dB で約4倍。
     * v1.5.8: 6dB → **12dB**。帯域を 60Hz〜6kHz へ寄せても right 側（2.8〜6kHz）はまだ
     * 数dB 落ちるため、右端に向かって最大 +12dB まで自然に持ち上げて高域の減衰を補う。
     */
    const val TILT_DB = 12f

    /**
     * 天井の何倍を満点（1.0）とするか。
     *
     * いちばん強い帯域がちょうど 1.0 に張り付かないよう、天井の少し上を満点にする。
     * v1.5.6 も **1.05 倍**（最大の帯域は `1 / 1.05 ≈ 0.95`）を維持する。
     */
    const val HEADROOM = 1.05f

    /**
     * 正規化した比に掛けるべき乗カーブ（v1.5.6: `0.75` → **`1.30`**）。
     *
     * v1.5.4 の `pow(1.6)` は弱い帯域を沈めすぎ（`r = 0.25 → 0.11`）、v1.5.5 の `pow(0.75)` は
     * 帯域間の差を縮めて「全部同じ動き」に見せていた。v1.5.6 は **`pow(1.30)`** にして、
     * `r = 0.9524 → 0.94`（ピーク帯域）・`0.5 → 0.38`・`0.25 → 0.16`。
     * ピークは天井近くまで伸び、中〜弱帯域はしっかり沈むので、バーごとのメリハリが出る。
     */
    const val CONTRAST_GAMMA = 1.30f

    /**
     * AGC の天井としてありうる範囲（線形エネルギー）。
     *
     * 無音に近い環境ノイズまで増幅しないための下限が 0.015、耳を壊すような爆音
     * （FFT のフルスケールの2倍＋傾斜補正）までをカバーする上限が 4.0。
     */
    const val MIN_CEILING = 0.015f
    const val MAX_CEILING = 4.0f

    /**
     * 各バーの基準天井のうち、**全体の天井**が占める割合（v1.5.8: 0.35 → **0.15**）。
     *
     * v1.5.6 の 0.35 では、低音がいちばん大きい曲のときに右の高音バーが
     * 「全体の天井 × 0.35」に押さえられて 0.15 程度までしか伸びなかった。
     * 15% まで下げ、曲全体の強弱・静寂ゲート（[quietScale]）の役目だけを残す。
     * 残りの 85%（[BAND_CEILING_WEIGHT]）がその帯域自身のピーク追従で、
     * バーごとに独立した伸び縮みを作る。無音時の暴走は
     * `0.15 * globalCeiling` と [MIN_CEILING]・[quietScale] が引き続き抑える。
     */
    const val GLOBAL_CEILING_WEIGHT = 0.15f

    /** 各バーの基準天井のうち、**その帯域自身の天井**が占める割合（v1.5.8: 0.65 → **0.85**）。 */
    const val BAND_CEILING_WEIGHT = 0.85f

    /**
     * AGC が天井を**上げる**ときの速さ（毎秒）。
     *
     * `1 - exp(-8 * dt)`。1フレーム（1/30秒）で約23%ずつ近づくので、サビ頭の一撃にも
     * 数フレームで追いつく。追いつくまでの数フレームは満点で頭打ちになるが、
     * その後は天井の内側へ戻るので、そのまま張り付くことはない。
     */
    const val RISE_RATE = 8f

    /**
     * AGC が天井を**下げる**ときの速さ（毎秒）。
     *
     * `1 - exp(-0.8 * dt)`。時定数は 1 / 0.8 = 1.25 秒で、約1.5秒かけて静かなパートへ
     * なじむ。急に下げると、静かになった瞬間に残りの帯域が全部伸びて「ポンピング」して見える。
     */
    const val FALL_RATE = 0.8f

    /** 1フレームとして扱う既定の時間（秒）。FFT は最大 30fps で届く。 */
    const val DEFAULT_FRAME_SECONDS = 1f / 30f

    /**
     * 1フレームの dt の上限（秒）。アプリが止まっていた・画面が消えていた等で何秒も
     * 空いたときに、天井が一気に落ちないよう 0.1 秒で頭打ちにする。
     */
    const val MAX_STEP_SECONDS = 0.1f

    /**
     * Android の `Visualizer` が返すサンプリングレートを Hz に正規化する（v1.5.7）。
     *
     * `onFftDataCapture(visualizer, fft, samplingRate)` と `Visualizer.getSamplingRate()` の
     * `samplingRate` は **Hz ではなく mHz（ミリヘルツ）**。44.1kHz なら `44_100_000`、
     * 48kHz なら `48_000_000`、96kHz なら `96_000_000` が届く。
     *
     * v1.5.6 まではこれをそのまま Hz として [bandRanges] へ渡していたため、
     * `48_000_000 / 1024 ≈ 46,875 Hz` 刻みになり、45Hz〜15kHz の6バンドが
     * **すべて同じ1ビン（`range = 1..1`）** に潰れていた。その結果、6本のバーが
     * どれも同じビンだけを見て、完全に同じ高さで動いていた（v1.4.9〜v1.5.6）。
     *
     *  - `rawSamplingRate <= 0`（未取得・壊れた値）→ 既定の `44_100`
     *  - `1_000_000` より大きい（mHz 表記）→ `1000` で割って Hz へ
     *  - それ以外はすでに Hz 表記（テスト値など）なのでそのまま
     */
    fun normalizeSamplingRateHz(rawSamplingRate: Int): Int {
        if (rawSamplingRate <= 0) return 44_100
        if (rawSamplingRate > M_HZ_THRESHOLD) return rawSamplingRate / 1000
        return rawSamplingRate
    }

    /**
     * mHz（ミリヘルツ）表記とみなす下限（v1.5.8: 1_000_000 → **200_000**）。
     *
     * mHz 表記の最小は 8_000_000（8kHz）、実際の Hz は最大 192kHz なので、
     * 200_000 でも両者は3桁近く離れており、より頑健に分けられる（Gemini の指摘）。
     */
    const val M_HZ_THRESHOLD = 200_000

    /**
     * `Visualizer.getCaptureSizeRange()` の範囲から、実際に使うキャプチャサイズを選ぶ。
     * FFT は 2 の累乗である必要があるため、範囲内で最大の 2 の累乗（上限 1024）にする。
     */
    fun chooseCaptureSize(range: IntRange): Int {
        val max = range.last.coerceAtLeast(range.first)
        if (max <= 0) return 128
        var size = 1
        while (size * 2 <= max) size *= 2
        // 1024 より大きいと低音の分解能は上がるが、端末負荷とバッテリーを考えて頭打ちにする。
        size = size.coerceAtMost(MAX_CAPTURE_SIZE)
        return size.coerceAtLeast(range.first.coerceAtLeast(MIN_CAPTURE_SIZE))
    }

    const val MIN_CAPTURE_SIZE = 128
    const val MAX_CAPTURE_SIZE = 1024

    /**
     * バーごとの高さの重み（v1.5.6）。
     *
     * v1.5.0〜v1.5.5 の山型エンベロープ（中央 1.0・外側 0.55/0.80）を撤廃し、
     * **すべて `1.0f`（平等の高さ）** にした。本人の「平等の高さで動くように」に合わせる。
     * 高さは帯域のエネルギーだけで決まり、並びは左が低音・右が高音。
     */
    fun barWeights(barCount: Int): FloatArray {
        if (barCount <= 0) return FloatArray(0)
        return FloatArray(barCount) { 1f }
    }

    /**
     * 各バーの帯域・重み（v1.5.6）。
     *
     * 帯域は**左から右へ低音（60Hz）→高音（6kHz）** の対数6分割（[bandRanges]）を
     * そのまま順に割り当てる（v1.5.8）。重みはすべて [barWeights] の 1.0f（平等）。
     * 傾斜補正だけは右のバーほど大きくする（高域の落ち込みを補うため）。
     */
    fun barLayout(
        captureSize: Int,
        sampleRateHz: Int,
        barCount: Int = BAR_COUNT,
        minHz: Float = MIN_HZ,
        maxHz: Float = MAX_HZ
    ): List<VisualizerBar> {
        require(barCount > 0)
        val bands = bandRanges(captureSize, sampleRateHz, barCount, minHz, maxHz)
        val weights = barWeights(barCount)
        return (0 until barCount).map { index ->
            VisualizerBar(
                range = bands[index],
                weight = weights[index],
                // 高音側の減衰ぶんだけ、右のバーほど持ち上げる
                tiltDb = if (barCount > 1) TILT_DB * index / (barCount - 1).toFloat() else 0f
            )
        }
    }

    /**
     * 対数で区切った各バーが使う FFT ビンの範囲。
     * どのバーも必ず 1 ビン以上を持ち、範囲は左から右へ単調に進む。
     */
    fun bandRanges(
        captureSize: Int,
        sampleRateHz: Int,
        barCount: Int = BAR_COUNT,
        minHz: Float = MIN_HZ,
        maxHz: Float = MAX_HZ
    ): List<IntRange> {
        require(barCount > 0)
        val usableSize = captureSize.coerceAtLeast(16)
        val binCount = usableSize / 2
        val sampleRate = if (sampleRateHz > 0) sampleRateHz else 44_100
        val binHz = sampleRate.toFloat() / usableSize
        val lastBin = (binCount - 1).coerceAtLeast(1)
        val top = maxHz.coerceAtMost(sampleRate / 2f).coerceAtLeast(minHz + binHz)

        return (0 until barCount).map { index ->
            val lowRatio = index.toFloat() / barCount
            val highRatio = (index + 1).toFloat() / barCount
            val lowHz = minHz * (top / minHz).pow(lowRatio)
            val highHz = minHz * (top / minHz).pow(highRatio)
            val start = ceil(lowHz / binHz).toInt().coerceIn(1, lastBin)
            val end = (ceil(highHz / binHz).toInt() - 1).coerceIn(start, lastBin)
            start..end
        }
    }

    /**
     * 1つの帯域の RMS（二乗平均平方根）エネルギー（v1.5.2）。0f 以上の線形値。
     *
     * 帯域に入っているビンの `|re + im i|^2` を平均してから平方根を取る。
     * ピーク（最大の1本）を使っていた v1.5.1 までは、単音の倍音が1本立つだけで
     * バーがビクッと跳ねた。RMS は帯域全体のエネルギーなので、音の厚みに比例して動く。
     */
    fun rmsEnergy(fft: ByteArray, bins: IntRange): Float {
        var sum = 0f
        var count = 0
        for (bin in bins) {
            // v1.4.10: `fft[0]` は DC、`fft[1]` は Nyquist の実部。各ビン k は
            //   re = fft[2k], im = fft[2k+1]（境界は必ず確かめる）。
            if (bin <= 0) continue
            val reIndex = 2 * bin
            if (reIndex + 1 >= fft.size) continue
            val re = fft[reIndex].toFloat() / FULL_SCALE
            val im = fft[reIndex + 1].toFloat() / FULL_SCALE
            sum += re * re + im * im
            count++
        }
        if (count == 0) return 0f
        return sqrt(sum / count)
    }

    /**
     * スペクトル傾斜補正の線形ゲイン。`10^(tiltDb / 20)`。
     *
     * dB の窓を使わないので、補正は「dB を足す」のではなく「何倍するか」として掛ける。
     * 6dB なら約2倍。壊れた値（NaN・無限）は等倍（1.0）として扱う。
     */
    fun tiltGain(tiltDb: Float): Float {
        if (!tiltDb.isFinite()) return 1f
        return 10f.pow(tiltDb / 20f)
    }

    /**
     * 各バーの帯域エネルギー（線形）。
     *
     * 帯域の RMS に、そのバーの傾斜補正 [VisualizerBar.tiltDb] を線形ゲインで掛けたもの。
     * 上限はクランプしない（AGC の天井 [MAX_CEILING] が受け止める）。
     */
    fun bandEnergies(fft: ByteArray, bars: List<VisualizerBar>): FloatArray {
        if (bars.isEmpty()) return FloatArray(0)
        val result = FloatArray(bars.size)
        if (fft.size < 4) return result
        for (index in bars.indices) {
            val bar = bars[index]
            result[index] = rmsEnergy(fft, bar.range) * tiltGain(bar.tiltDb)
        }
        return result
    }

    /**
     * フレームのいちばん強い帯域エネルギー。`energies` の先頭 [size] 個だけを見る
     * （NaN・負は無視）。空なら 0。
     */
    fun framePeak(energies: FloatArray, size: Int = energies.size): Float {
        var peak = 0f
        val limit = size.coerceIn(0, energies.size)
        for (index in 0 until limit) {
            val value = energies[index]
            if (value.isFinite() && value > peak) peak = value
        }
        return peak
    }

    /**
     * 次のフレームの AGC の天井（線形エネルギー）を返す。純粋関数。
     *
     *  - 目標はフレームの（帯域の）エネルギー [peak]。全体の天井にも、バーごとの天井にも
     *    同じ関数を使う（v1.5.6）。時定数が同じなので、帯域ごとの天井も全体と同じ速さで追う。
     *  - 上げるときは `1 - exp(-[riseRate] * dt)` で速く近づく（爆音でも数フレームで追いつき、
     *    天井に張り付いたままにならない）。
     *  - 下げるときは `1 - exp(-[fallRate] * dt)` でゆっくり戻る（時定数 1.25 秒）。
     *  - 結果は [MIN_CEILING]〜[MAX_CEILING] にクランプする（無音・極小ノイズで暴れない）。
     *  - まだ天井を持っていない（NaN・無限）ときは、そのフレームの値へ一気に合わせる。
     */
    fun agcCeiling(
        previous: Float,
        peak: Float,
        dtSeconds: Float = DEFAULT_FRAME_SECONDS,
        riseRate: Float = RISE_RATE,
        fallRate: Float = FALL_RATE
    ): Float {
        val target = if (peak.isFinite()) peak.coerceIn(0f, MAX_CEILING) else 0f
        if (!previous.isFinite()) return target.coerceIn(MIN_CEILING, MAX_CEILING)
        val from = previous.coerceIn(MIN_CEILING, MAX_CEILING)
        val dt = if (dtSeconds.isFinite()) dtSeconds.coerceIn(0f, MAX_STEP_SECONDS) else 0f
        val rate = if (target >= from) riseRate else fallRate
        if (!rate.isFinite() || rate <= 0f || dt <= 0f) return from
        val alpha = 1f - exp(-rate * dt)
        val next = from + (target - from) * alpha
        return next.coerceIn(MIN_CEILING, MAX_CEILING)
    }

    /**
     * あるバーの基準天井（v1.5.6 のハイブリッド AGC）。
     *
     * `0.15 * 全体の天井 + 0.85 * その帯域の天井`（v1.5.8）。
     * 全体の天井が曲の強弱を、帯域の天井がそのパートの鳴り方を担当する。
     * 帯域の比重を上げたことで、低音が大きい曲でも右のバーが自分の鳴りに合わせて伸びる。
     * 全体の天井が壊れている（NaN・無限）ときは帯域の天井で、帯域の天井が壊れているときは
     * 全体の天井で埋め、結果は [MIN_CEILING]〜[MAX_CEILING] に収める。
     */
    fun effectiveCeiling(globalCeiling: Float, bandCeiling: Float): Float {
        val globalOk = globalCeiling.isFinite()
        val bandOk = bandCeiling.isFinite()
        if (!globalOk && !bandOk) return MIN_CEILING
        if (!bandOk) return globalCeiling.coerceIn(MIN_CEILING, MAX_CEILING)
        if (!globalOk) return bandCeiling.coerceIn(MIN_CEILING, MAX_CEILING)
        val global = globalCeiling.coerceIn(MIN_CEILING, MAX_CEILING)
        val band = bandCeiling.coerceIn(MIN_CEILING, MAX_CEILING)
        return (GLOBAL_CEILING_WEIGHT * global + BAND_CEILING_WEIGHT * band)
            .coerceIn(MIN_CEILING, MAX_CEILING)
    }

    /**
     * 静かな音を自然に 0 へ落とす係数。1f で「そのまま」、0f で「消す」。
     *
     * フレームの最大帯域エネルギーが [MIN_CEILING] 未満なら `peak / MIN_CEILING` で
     * 線形に絞る。無音に近い所で AGC が持ち上げてノイズを踊らせないための門番。
     */
    fun quietScale(peak: Float): Float {
        // NaN・負は 0、無限大（上限なしの呼び出し）は 1 として扱う
        if (peak.isNaN() || peak < 0f) return 0f
        return (peak / MIN_CEILING).coerceIn(0f, 1f)
    }

    /**
     * 帯域エネルギーを、そのバーの基準天井に対する 0f..1f の線形比へ。
     *
     * 天井の [HEADROOM] 倍を満点とする。天井ちょうどの帯域は `1 / 1.05 ≈ 0.95`。
     * 天井より大きい（上げの追従中・爆音）ときは 1.0 で頭打ち、壊れた値は 0。
     */
    fun ratio(energy: Float, ceiling: Float): Float {
        if (!energy.isFinite() || !ceiling.isFinite()) return 0f
        if (ceiling <= 0f) return 0f
        return (energy / (ceiling * HEADROOM)).coerceIn(0f, 1f)
    }

    /** 線形比にコントラスト（べき乗カーブ [CONTRAST_GAMMA]）を掛ける。 */
    fun contrast(linearRatio: Float): Float {
        if (!linearRatio.isFinite()) return 0f
        return linearRatio.coerceIn(0f, 1f).pow(CONTRAST_GAMMA)
    }

    /**
     * 帯域エネルギー → バーの高さ（0f..1f、重みを掛ける前）。
     *
     * [ratio] → [contrast] → [quietScale] の順。静かなフレームは全体が 0 へ寄る。
     */
    fun normalized(
        energy: Float,
        ceiling: Float,
        peak: Float = Float.POSITIVE_INFINITY,
        gamma: Float = CONTRAST_GAMMA
    ): Float {
        val shaped = if (gamma == CONTRAST_GAMMA) {
            contrast(ratio(energy, ceiling))
        } else {
            ratio(energy, ceiling).pow(gamma.coerceAtLeast(0.0001f))
        }
        return (shaped * quietScale(peak)).coerceIn(0f, 1f)
    }

    /** バーの本数。フレーム差分で配列の長さが変わったときに合わせる。 */
    fun resized(values: FloatArray, barCount: Int): FloatArray {
        if (values.size == barCount) return values
        val next = FloatArray(barCount)
        values.copyInto(next, 0, 0, minOf(values.size, barCount))
        return next
    }

    /**
     * 帯域ごとの天井の配列を本数に合わせる（v1.5.6）。
     * 増えた分は NaN（=まだ天井がない）で埋め、次のフレームで一気に合わせる。
     */
    fun resizedCeilings(values: FloatArray, barCount: Int): FloatArray {
        if (values.size == barCount) return values
        val next = FloatArray(barCount) { Float.NaN }
        values.copyInto(next, 0, 0, minOf(values.size, barCount))
        return next
    }

    /**
     * エネルギー配列から、バーごとの天井を1フレーム進める（v1.5.6）。
     * [previous] は書き換えず、新しい配列を返す（テストしやすい純粋関数）。
     */
    fun advanceBandCeilings(
        previous: FloatArray,
        energies: FloatArray,
        dtSeconds: Float = DEFAULT_FRAME_SECONDS
    ): FloatArray {
        val size = minOf(previous.size, energies.size)
        val next = FloatArray(size)
        for (index in 0 until size) {
            next[index] = agcCeiling(previous[index], energies[index], dtSeconds)
        }
        return next
    }
}

/**
 * FFT のフレームを、バーの値（0f..1f）へ変換する係（v1.5.6）。
 *
 * 全体の天井（線形エネルギー）と、バーごとの天井 [bandCeilings] が状態で、ほかは
 * [VisualizerBands] の純粋関数。30fps で届く FFT に対して毎フレーム呼ばれ、
 * **時間方向の平滑化はここではしない**（表示側の `AudioVisualizerBars` が 60fps で補間する。
 * 二重に掛けると鈍るため）。
 *
 * 計算の順番:
 *  1. 帯域ごとの RMS に傾斜補正の線形ゲインを掛ける（[VisualizerBands.bandEnergies]）
 *  2. フレームの最大帯域 [framePeak] を全体の天井が追い（[VisualizerBands.agcCeiling]、
 *     `1 - exp(-8 * dt)` で上げ・`1 - exp(-0.8 * dt)` で下げ）、**同じ速さで各帯域の天井も
 *     自分のエネルギーを追う**（v1.5.6）
 *  3. バーごとの基準天井 `0.15 * 全体 + 0.85 * その帯域`（v1.5.8）を満点にして、比に
 *     `pow(1.30)` のコントラストを掛ける（[VisualizerBands.normalized]）。
 *     静かなフレームは quietScale で 0 へ
 *  4. 重み（v1.5.6 はすべて 1.0 の平等）を掛ける
 */
class VisualizerAnalyzer {

    /**
     * いまの**全体**の AGC の天井（線形エネルギー）。まだフレームを受け取っていなければ NaN。
     * テストと診断のために公開する。
     */
    var ceiling: Float = Float.NaN
        private set

    /** バーごとの AGC の天井（v1.5.6）。バーの本数に合わせて伸縮する。 */
    private var bandCeilingValues: FloatArray = FloatArray(0)

    /** バーごとの天井のコピー（テスト・診断用）。 */
    fun bandCeilings(): FloatArray = bandCeilingValues.copyOf()

    /** 状態（全体・帯域ごとの天井）を捨てる。Visualizer を作り直したときに呼ぶ。 */
    fun reset() {
        ceiling = Float.NaN
        bandCeilingValues = FloatArray(0)
    }

    /**
     * FFT 1フレーム分のバーの値（0f..1f）。[bars] と同じ長さ。
     * [dtSeconds] は前のフレームからの経過時間（AGC の上げ下げの速さに使う）。
     */
    fun analyze(
        fft: ByteArray,
        bars: List<VisualizerBar>,
        dtSeconds: Float = VisualizerBands.DEFAULT_FRAME_SECONDS
    ): FloatArray {
        if (bars.isEmpty()) return FloatArray(0)
        if (bandCeilingValues.size != bars.size) {
            bandCeilingValues = VisualizerBands.resizedCeilings(bandCeilingValues, bars.size)
        }
        if (fft.size < 4) {
            // 壊れたフレームでも天井は下げ方向にだけ進める（急に持ち上がらない）
            ceiling = VisualizerBands.agcCeiling(ceiling, 0f, dtSeconds)
            for (index in bandCeilingValues.indices) {
                bandCeilingValues[index] = VisualizerBands.agcCeiling(
                    bandCeilingValues[index],
                    0f,
                    dtSeconds
                )
            }
            return FloatArray(bars.size)
        }

        val energies = VisualizerBands.bandEnergies(fft, bars)
        val peak = VisualizerBands.framePeak(energies, bars.size)
        ceiling = VisualizerBands.agcCeiling(ceiling, peak, dtSeconds)
        for (index in bandCeilingValues.indices) {
            bandCeilingValues[index] = VisualizerBands.agcCeiling(
                bandCeilingValues[index],
                energies[index],
                dtSeconds
            )
        }

        val result = FloatArray(bars.size)
        for (index in bars.indices) {
            val ceilingForBar = VisualizerBands.effectiveCeiling(
                ceiling,
                bandCeilingValues[index]
            )
            result[index] = (
                VisualizerBands.normalized(energies[index], ceilingForBar, peak) *
                    bars[index].weight
                ).coerceIn(0f, 1f)
        }
        return result
    }
}
