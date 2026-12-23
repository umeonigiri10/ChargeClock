package com.umeonigiri.chargescreensaver.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * v1.4.9〜v1.5.6: オーディオビジュアライザーの FFT → バー変換のユニットテスト。
 *
 * 実機なしで確かめられるよう、Android に触らない純粋関数だけをここで検証する。
 *
 * v1.4.10 で `Visualizer.getFft(byte[])` の仕様に合わせて作り直したので、
 * テストのバイト列も「8bit 符号付き・実部と虚部のインターリーブ」で組み立てる。
 *
 * v1.5.6（本人の「平等の高さで動くように」「なんかまだ全体の動きが同じなんだよね」）:
 *  - 山型の重みを撤廃し、**全バーの重みは 1.0**（平等）
 *  - 帯域は**左から右へ低音→高音** の対数6分割をそのまま並べる
 *  - **ハイブリッド AGC**：バーごとの基準天井 = `全体 + その帯域` の混合。
 *    全体の天井も帯域の天井も、上げ `1-exp(-8dt)`・下げ `1-exp(-0.8dt)` で追う
 *  - コントラストは `pow(1.30)`（ピーク ~0.94・半分 ~0.38・1/4 ~0.16）
 *  - 60fps 補間・高さ 26dp・丸ドット最小サイズ・上下中央揃えはそのまま
 *
 * v1.5.8（本人の「左しか大きく動いてない」）:
 *  - 帯域を **60Hz〜6kHz** へ集中（5〜15kHz は商業音楽ではほぼ無音だった）
 *  - 傾斜補正を **12dB**、ハイブリッド AGC を **全体 15% ＋ 帯域 85%** へ
 *  - その結果、低音が強い曲でも **右のバーが半分以上まで伸びる**（v1.5.7 までは 0.15 程度）
 */
class VisualizerBandsTest {

    /**
     * Android の `Visualizer.getFft` と同じ並びのバイト列を作る。
     * `bins` は「ビン番号 → (実部, 虚部)」。値は -128..127 の符号付き。
     * 無音（0）はそのまま 0。
     */
    private fun fftOf(captureSize: Int, bins: Map<Int, Pair<Int, Int>> = emptyMap()): ByteArray {
        val fft = ByteArray(captureSize)
        bins.forEach { (bin, parts) ->
            fft[2 * bin] = parts.first.toByte()
            fft[2 * bin + 1] = parts.second.toByte()
        }
        return fft
    }

    /** 全ビンを同じ振幅で埋めた「広帯域の音」（実部・虚部とも同じ値）。 */
    private fun flatFft(amplitude: Int, captureSize: Int = 1024): ByteArray =
        ByteArray(captureSize) { amplitude.toByte() }

    /** バス寄りの音（低いビンほど強い）を模した FFT。 */
    private fun bassHeavyFft(captureSize: Int = 1024): ByteArray {
        val fft = ByteArray(captureSize)
        for (bin in 1 until captureSize / 2) {
            val amplitude = (120.0 * Math.exp(-bin / 60.0)).toInt().coerceIn(0, 127)
            fft[2 * bin] = amplitude.toByte()
            fft[2 * bin + 1] = (amplitude * 0.4).toInt().toByte()
        }
        return fft
    }

    private val bars = VisualizerBands.barLayout(1024, 44_100)

    /** 何フレームも流したあとの値（AGC が落ち着いた状態）。 */
    private fun steady(
        frames: Int = 60,
        fft: ByteArray,
        analyzer: VisualizerAnalyzer = VisualizerAnalyzer()
    ): FloatArray {
        var levels = FloatArray(bars.size)
        repeat(frames) { levels = analyzer.analyze(fft, bars) }
        return levels
    }

    // ---------------------------------------------------------------- 帯域・本数

    @Test
    fun `capture size is the largest power of two within the device range`() {
        assertEquals(1024, VisualizerBands.chooseCaptureSize(128..1024))
        assertEquals(512, VisualizerBands.chooseCaptureSize(128..512))
        assertEquals(256, VisualizerBands.chooseCaptureSize(128..256))
        // 2の累乗でない上限でも、範囲内に収まる2の累乗を選ぶ
        assertEquals(128, VisualizerBands.chooseCaptureSize(128..200))
        assertEquals(128, VisualizerBands.chooseCaptureSize(128..128))
    }

    @Test
    fun `default bar count is six`() {
        assertEquals(6, VisualizerBands.BAR_COUNT)
        assertEquals(6, VisualizerBands.bandRanges(1024, 44_100).size)
    }

    @Test
    fun `band ranges are log spaced, ordered and never empty`() {
        val ranges = VisualizerBands.bandRanges(1024, 44_100)
        assertEquals(6, ranges.size)
        ranges.forEach { range ->
            assertTrue("each bar must cover at least one bin", range.first <= range.last)
            assertTrue("bins must stay below Nyquist", range.last <= 511)
        }
        // 左から右へ単調に進む（低音 → 高音）
        for (index in 1 until ranges.size) {
            assertTrue(ranges[index].first >= ranges[index - 1].first)
            assertTrue(ranges[index].last >= ranges[index - 1].last)
        }
        // 低音側は 60Hz 付近から（44.1kHz / 1024 = 43Hz 刻みなのでビン2から）
        assertEquals(2, ranges.first().first)
        // 高音側は 6kHz まで（ビン139付近）。5〜15kHz は商業音楽ではほぼ無音なので使わない
        assertTrue("the top band must stop at 6kHz: ${ranges.last().last}", ranges.last().last in 130..145)
        // 6kHz より上は見ない（v1.5.8）
        assertTrue(ranges.last().last < 150)
        // どのバーも 2 ビン以上を受け持つ（44.1kHz / 1024）
        ranges.forEach { range ->
            assertTrue("each band must span several bins: $range", range.last - range.first >= 1)
        }
        assertEquals(60f, VisualizerBands.MIN_HZ, 0.0001f)
        assertEquals(6_000f, VisualizerBands.MAX_HZ, 0.0001f)
    }

    @Test
    fun `twelve bars still work when asked explicitly`() {
        val ranges = VisualizerBands.bandRanges(1024, 44_100, barCount = 12)
        assertEquals(12, ranges.size)
        assertTrue(ranges.all { it.first <= it.last })
    }

    @Test
    fun `ranges keep working for 512 and 256 capture sizes`() {
        listOf(512, 256).forEach { size ->
            val ranges = VisualizerBands.bandRanges(size, 44_100)
            assertEquals(6, ranges.size)
            ranges.forEach { range ->
                assertTrue(range.first >= 1)
                assertTrue(range.last <= size / 2 - 1)
            }
        }
    }

    // ------------------------------------------ v1.5.7 サンプリングレート（mHz → Hz）

    @Test
    fun `sampling rate in milli hertz is normalized to hertz`() {
        // Android の Visualizer が返す mHz 表記（実機の値）
        assertEquals(44_100, VisualizerBands.normalizeSamplingRateHz(44_100_000))
        assertEquals(48_000, VisualizerBands.normalizeSamplingRateHz(48_000_000))
        assertEquals(96_000, VisualizerBands.normalizeSamplingRateHz(96_000_000))
        // すでに Hz 表記（テスト値や将来 Hz で返す端末）はそのまま
        assertEquals(44_100, VisualizerBands.normalizeSamplingRateHz(44_100))
        assertEquals(48_000, VisualizerBands.normalizeSamplingRateHz(48_000))
        assertEquals(8_000, VisualizerBands.normalizeSamplingRateHz(8_000))
        // 未取得・壊れた値は既定の 44.1kHz
        assertEquals(44_100, VisualizerBands.normalizeSamplingRateHz(0))
        assertEquals(44_100, VisualizerBands.normalizeSamplingRateHz(-1))
        // 境界（20万ちょうど）は Hz 表記として扱う（v1.5.8: 1_000_000 → 200_000）
        assertEquals(200_000, VisualizerBands.M_HZ_THRESHOLD)
        assertEquals(200_000, VisualizerBands.normalizeSamplingRateHz(200_000))
        assertEquals(200, VisualizerBands.normalizeSamplingRateHz(200_001))
        // 実在する Hz は最大 192kHz なので、それより大きい値は必ず mHz とみなせる
        assertEquals(192_000, VisualizerBands.normalizeSamplingRateHz(192_000))
        assertEquals(8_000, VisualizerBands.normalizeSamplingRateHz(8_000_000))
    }

    @Test
    fun `milli hertz sampled at 48k gives six distinct bars instead of one bin`() {
        // v1.4.9〜v1.5.6 のバグの再現: 生の mHz をそのまま Hz として渡すと
        // binHz = 48_000_000 / 1024 ≈ 46,875Hz になり、45Hz〜15kHz が全部ビン1に潰れる。
        val buggy = VisualizerBands.barLayout(1024, 48_000_000)
        assertEquals(6, buggy.size)
        buggy.forEach { bar -> assertEquals(1..1, bar.range) }

        // v1.5.7: 正規化すれば6本が別々のビン範囲を持つ（回帰テスト）
        val fixed = VisualizerBands.barLayout(
            1024,
            VisualizerBands.normalizeSamplingRateHz(48_000_000)
        )
        assertEquals(6, fixed.size)
        fixed.forEach { bar ->
            assertTrue("must not collapse: ${bar.range}", bar.range.first <= bar.range.last)
            assertTrue("must stay below Nyquist: ${bar.range}", bar.range.last <= 511)
        }
        // 帯域全体が 60Hz〜6kHz の広がりを持つ（旧バグでは6本とも 1..1 に潰れていた）
        assertTrue(
            "the bands must spread across the spectrum: ${fixed.map { it.range }}",
            fixed.last().range.last - fixed.first().range.first > 100
        )
        // 6本すべてが違う範囲で、左から右へ単調に進む
        assertEquals(6, fixed.map { it.range }.toSet().size)
        for (index in 1 until fixed.size) {
            assertTrue(fixed[index].range.first > fixed[index - 1].range.first)
            assertTrue(fixed[index].range.last > fixed[index - 1].range.last)
        }
        // 正規化した値は、はじめから Hz で渡した場合とまったく同じ帯域になる
        assertEquals(
            VisualizerBands.bandRanges(1024, 48_000),
            VisualizerBands.bandRanges(1024, VisualizerBands.normalizeSamplingRateHz(48_000_000))
        )
    }

    @Test
    fun `six bars see different energy once the rate is normalized`() {
        // 低音寄りの音を 48kHz（mHz 表記）で流しても、6本が同じ値にならないこと
        val layout = VisualizerBands.barLayout(
            1024,
            VisualizerBands.normalizeSamplingRateHz(48_000_000)
        )
        val energies = VisualizerBands.bandEnergies(bassHeavyFft(1024), layout)
        assertEquals(6, energies.size)
        energies.forEach { assertTrue("must be a real reading: $it", it.isFinite() && it >= 0f) }
        // 低音の帯域は右端の帯域より強い（同じ1ビンを見ていたら全部同じになる）
        assertTrue("low band must dominate the top: ${energies.toList()}", energies[0] > energies[5])
        assertEquals(6, energies.map { it }.toSet().size)

        // AGC を通した後の高さも、6本がばらける（v1.5.6 のハイブリッド AGC と合わせて）
        val analyzer = VisualizerAnalyzer()
        var levels = FloatArray(0)
        repeat(30) { levels = analyzer.analyze(bassHeavyFft(1024), layout) }
        val spread = levels.max() - levels.min()
        assertTrue("bars must not all move together: ${levels.toList()}", spread > 0.05f)
    }

    // ---------------------------------------------------------------- v1.5.2 RMS

    @Test
    fun `rms energy averages every bin in the band`() {
        // ビン2だけがフルスケール（実部 127 = 1.0）で、ほかは無音
        val fft = fftOf(1024, mapOf(2 to (127 to 0)))
        assertEquals(1f, VisualizerBands.rmsEnergy(fft, 2..2), 0.0001f)
        // 帯域に無音のビンが増えるほど、RMS は下がる（ピークなら下がらない）
        assertEquals(sqrt(0.5f), VisualizerBands.rmsEnergy(fft, 2..3), 0.0001f)
        assertEquals(sqrt(0.25f), VisualizerBands.rmsEnergy(fft, 2..5), 0.0001f)
        assertEquals(sqrt(0.125f), VisualizerBands.rmsEnergy(fft, 2..9), 0.0001f)
    }

    @Test
    fun `rms energy stays below the peak of a spiky band`() {
        // 1本だけ強いビン（単音の倍音）と、残りはほぼ無音の帯域。
        // v1.5.1 までのピーク方式なら 1.0 で振り切れていたところ。
        val fft = fftOf(1024, mapOf(10 to (127 to 0), 11 to (6 to 0)))
        val rms = VisualizerBands.rmsEnergy(fft, 10..13)
        assertTrue("the spike must be averaged down: $rms", rms < 0.55f)
        assertTrue("but it must not vanish: $rms", rms > 0.4f)
    }

    @Test
    fun `rms energy matches the magnitude of a single bin`() {
        // 実部 90・虚部 0 → 90/127
        val fft = fftOf(1024, mapOf(23 to (90 to 0)))
        assertEquals(90f / 127f, VisualizerBands.rmsEnergy(fft, 23..23), 0.0001f)
        // 虚部だけでも同じ（実部・虚部のインターリーブの確認を兼ねる）
        val imaginary = fftOf(1024, mapOf(23 to (0 to 90)))
        assertEquals(90f / 127f, VisualizerBands.rmsEnergy(imaginary, 23..23), 0.0001f)
    }

    @Test
    fun `rms energy ignores dc, nyquist and bins beyond the buffer`() {
        val fft = fftOf(1024)
        fft[0] = 127 // DC の実部
        fft[1] = 127 // Nyquist の実部
        assertEquals(0f, VisualizerBands.rmsEnergy(fft, 0..0), 0.0001f)
        assertEquals(0f, VisualizerBands.rmsEnergy(fft, 1..1), 0.0001f)
        // バッファの外を指す帯域でも落ちない
        assertEquals(0f, VisualizerBands.rmsEnergy(fft, 600..700), 0.0001f)
        assertEquals(0f, VisualizerBands.rmsEnergy(ByteArray(4), 2..40), 0.0001f)
    }

    // ---------------------------------------------------------------- 線形の傾斜補正

    @Test
    fun `tilt gain is ten to the db over twenty`() {
        assertEquals(1f, VisualizerBands.tiltGain(0f), 0.0001f)
        // 6dB は約2倍・12dB（v1.5.8 の右端）は約4倍・-6dB は約0.5倍
        assertEquals(3.9811f, VisualizerBands.tiltGain(VisualizerBands.TILT_DB), 0.001f)
        assertEquals(1.9953f, VisualizerBands.tiltGain(VisualizerBands.TILT_DB / 2f), 0.001f)
        assertEquals(0.5012f, VisualizerBands.tiltGain(-6f), 0.001f)
        // 壊れた値は等倍
        assertEquals(1f, VisualizerBands.tiltGain(Float.NaN), 0.0001f)
        assertEquals(1f, VisualizerBands.tiltGain(Float.POSITIVE_INFINITY), 0.0001f)
        assertEquals(12f, VisualizerBands.TILT_DB, 0.0001f)
    }

    @Test
    fun `band energies apply the tilt as a linear gain from left to right`() {
        // 小さい広帯域の音で、傾斜補正の倍率だけを見る
        val flat = flatFft(8)
        val energies = VisualizerBands.bandEnergies(flat, bars)
        val noTilt = VisualizerBands.bandEnergies(flat, bars.map { it.copy(tiltDb = 0f) })

        // 左端は tilt 0（そのまま）、右へ行くほど強くなる（6本・12dB だと 1本あたり 2.4dB 刻み）
        assertEquals(noTilt[0], energies[0], 0.0001f)
        assertEquals(noTilt[0] * VisualizerBands.tiltGain(bars[1].tiltDb), energies[1], 0.001f)
        assertEquals(1.3183f, VisualizerBands.tiltGain(bars[1].tiltDb), 0.001f)
        assertEquals(2.4f, bars[1].tiltDb, 0.0001f)
        assertEquals(noTilt[0] * 3.9811f, energies[5], 0.004f)
        // どの帯域も同じ広帯域の音なら、右へ行くほど単調に強くなる
        for (index in 1 until energies.size) {
            assertTrue("the tilt must rise to the right", energies[index] > energies[index - 1])
        }
        energies.forEach { assertTrue("must stay linear and finite: $it", it.isFinite() && it >= 0f) }
    }

    @Test
    fun `band energies are zero for a broken frame`() {
        val broken = VisualizerBands.bandEnergies(ByteArray(2), bars)
        assertEquals(6, broken.size)
        broken.forEach { assertEquals(0f, it, 0.0001f) }
        assertEquals(0, VisualizerBands.bandEnergies(ByteArray(1024), emptyList()).size)
    }

    @Test
    fun `frame peak is the strongest band energy`() {
        assertEquals(3f, VisualizerBands.framePeak(floatArrayOf(0.2f, 3f, 1f)), 0.0001f)
        assertEquals(0f, VisualizerBands.framePeak(floatArrayOf()), 0.0001f)
        // 負・NaN は無視する
        assertEquals(0.5f, VisualizerBands.framePeak(floatArrayOf(Float.NaN, -1f, 0.5f)), 0.0001f)
        // 先頭 n 個だけを見る（本数が変わったときのため）
        assertEquals(0.2f, VisualizerBands.framePeak(floatArrayOf(0.2f, 3f), 1), 0.0001f)
    }

    // ---------------------------------------------------------------- AGC（全体・帯域で共通）

    @Test
    fun `agc starts at the first frame peak and clamps to its range`() {
        // まだ天井を持っていないときは、そのフレームの値へ一気に合わせる
        assertEquals(0.7f, VisualizerBands.agcCeiling(Float.NaN, 0.7f), 0.0001f)
        assertEquals(2f, VisualizerBands.agcCeiling(Float.POSITIVE_INFINITY, 2f), 0.0001f)
        // 範囲外の値はクランプする（無音でも 0 にはしない）
        assertEquals(VisualizerBands.MIN_CEILING, VisualizerBands.agcCeiling(Float.NaN, 0f), 0.0001f)
        assertEquals(VisualizerBands.MAX_CEILING, VisualizerBands.agcCeiling(Float.NaN, 100f), 0.0001f)
        assertEquals(0.015f, VisualizerBands.MIN_CEILING, 0.0001f)
        assertEquals(4f, VisualizerBands.MAX_CEILING, 0.0001f)
    }

    @Test
    fun `agc rises with one minus exp minus eight dt`() {
        // 1フレーム（1/30秒）で新しいピークへ 23% 近づく
        val alpha = 1f - exp(-VisualizerBands.RISE_RATE / 30f)
        assertEquals(1f + 3f * alpha, VisualizerBands.agcCeiling(1f, 4f, 1f / 30f), 0.001f)
        // 上げは速い：0.5 秒あれば天井がほぼ新しいピークへ着く
        var ceiling = 0.2f
        repeat(16) { ceiling = VisualizerBands.agcCeiling(ceiling, 2f, 0.5f / 16f) }
        assertTrue("must nearly reach the new peak: $ceiling", ceiling > 1.9f)
        assertEquals(8f, VisualizerBands.RISE_RATE, 0.0001f)
    }

    @Test
    fun `agc falls with one minus exp minus zero point eight dt`() {
        // 1フレーム（1/30秒）で 0.015 の下限へ 2.6% 近づく
        val alpha = 1f - exp(-VisualizerBands.FALL_RATE / 30f)
        val expected = 4f + (VisualizerBands.MIN_CEILING - 4f) * alpha
        assertEquals(expected, VisualizerBands.agcCeiling(4f, 0f, 1f / 30f), 0.001f)
        // 下げは遅い：1フレームではほとんど動かない
        assertTrue(VisualizerBands.agcCeiling(4f, 0f, 1f / 30f) > 3.8f)

        // 時定数 1.25 秒。1.27 秒（38フレーム）で初期値の約 36% まで下がる
        var ceiling = 4f
        repeat(38) { ceiling = VisualizerBands.agcCeiling(ceiling, 0f, 1f / 30f) }
        assertEquals(4f * exp(-VisualizerBands.FALL_RATE * 38f / 30f), ceiling, 0.02f)
        assertTrue("must be around a third of the start: $ceiling", ceiling in 1.3f..1.6f)
        assertEquals(1.25f, 1f / VisualizerBands.FALL_RATE, 0.0001f)
    }

    @Test
    fun `agc never falls below the current frame peak`() {
        // 音がまだ 0.5 あるのに、天井をそれより下へ落とさない
        val next = VisualizerBands.agcCeiling(1f, 0.5f, 0.1f, fallRate = 1000f)
        assertEquals(0.5f, next, 0.001f)
        assertTrue(next.isFinite())
    }

    @Test
    fun `agc caps the frame gap at a tenth of a second`() {
        // 何秒空いても 1フレームあたり 0.1 秒ぶんしか動かさない（止まっていた後に一気に落とさない）
        assertEquals(
            VisualizerBands.agcCeiling(4f, 0f, 0.1f),
            VisualizerBands.agcCeiling(4f, 0f, 5f),
            0.0001f
        )
        assertEquals(0.1f, VisualizerBands.MAX_STEP_SECONDS, 0.0001f)
    }

    @Test
    fun `agc ignores a broken peak and stays inside its range`() {
        // NaN のピークは 0 として扱い、ゆっくり下げる
        val next = VisualizerBands.agcCeiling(1f, Float.NaN)
        assertTrue("must stay near the previous ceiling: $next", next in 0.95f..1f)
        // 無音を千フレーム流しても下限で止まる
        var ceiling = 1f
        repeat(1000) { ceiling = VisualizerBands.agcCeiling(ceiling, 0f) }
        assertEquals(VisualizerBands.MIN_CEILING, ceiling, 0.0001f)
        // 爆音を千フレーム流しても上限で止まる
        repeat(1000) { ceiling = VisualizerBands.agcCeiling(ceiling, 100f) }
        assertEquals(VisualizerBands.MAX_CEILING, ceiling, 0.0001f)
    }

    // ---------------------------------------------------------------- v1.5.6 ハイブリッド AGC

    @Test
    fun `the hybrid ceiling mixes the global and the band ceiling`() {
        // 全体 15% ＋ 帯域 85%（v1.5.8）
        assertEquals(0.15f, VisualizerBands.GLOBAL_CEILING_WEIGHT, 0.0001f)
        assertEquals(0.85f, VisualizerBands.BAND_CEILING_WEIGHT, 0.0001f)
        assertEquals(1f, VisualizerBands.GLOBAL_CEILING_WEIGHT + VisualizerBands.BAND_CEILING_WEIGHT, 0.0001f)
        assertEquals(0.32f, VisualizerBands.effectiveCeiling(1f, 0.2f), 0.0001f)
        assertEquals(1f, VisualizerBands.effectiveCeiling(1f, 1f), 0.0001f)
        // 帯域の天井が無い（NaN）ときは全体の天井で埋める
        assertEquals(1f, VisualizerBands.effectiveCeiling(1f, Float.NaN), 0.0001f)
        assertEquals(1f, VisualizerBands.effectiveCeiling(Float.NaN, 1f), 0.0001f)
        // 壊れた・範囲外の値でも MIN〜MAX に収まる
        val broken = VisualizerBands.effectiveCeiling(Float.NaN, Float.NaN)
        assertEquals(VisualizerBands.MIN_CEILING, broken, 0.0001f)
        assertEquals(VisualizerBands.MAX_CEILING, VisualizerBands.effectiveCeiling(100f, 100f), 0.0001f)
    }

    @Test
    fun `band ceilings advance on their own with the same time constants`() {
        val next = VisualizerBands.advanceBandCeilings(
            floatArrayOf(1f, Float.NaN),
            floatArrayOf(2f, 0.5f),
            0.1f
        )
        // 上げは 1-exp(-8*dt)
        assertEquals(1f + (2f - 1f) * (1f - exp(-0.8f)), next[0], 0.0001f)
        // 天井を持っていない帯域は、そのフレームの値へ一気に合わせる
        assertEquals(0.5f, next[1], 0.0001f)
        // 本数が増えた分は NaN で埋め、減った分は切り捨てる
        val padded = VisualizerBands.resizedCeilings(floatArrayOf(1f, 2f), 4)
        assertEquals(4, padded.size)
        assertEquals(1f, padded[0], 0.0001f)
        assertTrue(padded[3].isNaN())
        assertEquals(1, VisualizerBands.resizedCeilings(floatArrayOf(1f, 2f), 1).size)
    }

    @Test
    fun `each band keeps its own ceiling in a steady frame`() {
        val analyzer = VisualizerAnalyzer()
        repeat(60) { analyzer.analyze(bassHeavyFft(), bars) }
        val energies = VisualizerBands.bandEnergies(bassHeavyFft(), bars)
        val ceilings = analyzer.bandCeilings()
        assertEquals(6, ceilings.size)
        // 定常状態では、各帯域の天井がその帯域のエネルギーに追いついている
        energies.indices.forEach { index ->
            assertEquals(
                "band $index must track its own energy",
                energies[index],
                ceilings[index],
                energies[index] * 0.01f + 0.001f
            )
        }
        // 全体の天井はいちばん強い帯域（低音）に合わせられる
        assertEquals(VisualizerBands.framePeak(energies), analyzer.ceiling, 0.01f)
    }

    @Test
    fun `a band that is quiet against the whole song stays low`() {
        // 全体が大きい（=1.0）とき、その 1/50 しかない帯域は、自分の天井を持っていても
        // 全体 15% ぶんに押さえられて暴走しない（無音帯域のノイズ対策）
        val weak = VisualizerBands.normalized(
            0.02f,
            VisualizerBands.effectiveCeiling(1f, 0.02f),
            1f
        )
        assertEquals(0.060f, weak, 0.006f)
        assertTrue("a weak band must not ride the global ceiling: $weak", weak < 0.15f)
        // それでも 0 にはならず、わずかには動く
        assertTrue("but it must stay visible: $weak", weak > 0.005f)
    }

    @Test
    fun `bars move independently when the bands take turns`() {
        val analyzer = VisualizerAnalyzer()
        // 低音は 1本目（バンド1: ビン4〜6）、高音は 6本目（バンド5: ビン65〜139）に置く
        val bass = fftOf(1024, (4..6).associateWith { 127 to 0 })
        val treble = fftOf(1024, listOf(80, 100, 120, 135).associateWith { 127 to 0 })

        // 低音だけを 30 フレーム：低音のバーだけが伸びる
        var levels = FloatArray(6)
        repeat(30) { levels = analyzer.analyze(bass, bars) }
        assertTrue("the bass bar must be tall: ${levels[1]}", levels[1] > 0.9f)
        assertEquals(0f, levels[5], 0.0001f)

        // 低音が鳴ったまま高音が 1 フレーム重なる：高音のバーだけが跳ね、低音のバーはそのまま
        val together = fftOf(1024, (4..6).associateWith { 127 to 0 } + listOf(80, 100, 120, 135).associateWith { 127 to 0 })
        val hat = analyzer.analyze(together, bars)
        assertTrue("the treble bar must jump on its own: ${hat[5]}", hat[5] > 0.2f)
        assertTrue("the bass bar must not follow: ${hat[1]}", hat[1] > 0.9f)

        // 高音だけを 30 フレーム：低音のバーは落ち、高音のバーだけが残る
        repeat(30) { levels = analyzer.analyze(treble, bars) }
        assertEquals(0f, levels[1], 0.0001f)
        assertTrue("the treble bar must stay up: ${levels[5]}", levels[5] > 0.45f)
    }

    // ---------------------------------------------------------------- 比とコントラスト

    @Test
    fun `quiet scale fades near silence to zero`() {
        assertEquals(0f, VisualizerBands.quietScale(0f), 0.0001f)
        assertEquals(0.5f, VisualizerBands.quietScale(VisualizerBands.MIN_CEILING / 2f), 0.0001f)
        assertEquals(1f, VisualizerBands.quietScale(VisualizerBands.MIN_CEILING), 0.0001f)
        assertEquals(1f, VisualizerBands.quietScale(1f), 0.0001f)
        // 上限なし（Infinity）の呼び出しはそのまま
        assertEquals(1f, VisualizerBands.quietScale(Float.POSITIVE_INFINITY), 0.0001f)
        assertEquals(0f, VisualizerBands.quietScale(Float.NaN), 0.0001f)
        assertEquals(0f, VisualizerBands.quietScale(-1f), 0.0001f)
    }

    @Test
    fun `ratio puts the strongest band at 095 under the one point zero five headroom`() {
        // 天井ちょうどは 1 / 1.05 = 0.9524、天井の半分は 0.4762
        assertEquals(0.9524f, VisualizerBands.ratio(1f, 1f), 0.001f)
        assertEquals(1f, VisualizerBands.ratio(VisualizerBands.HEADROOM, 1f), 0.0001f)
        assertEquals(0.4762f, VisualizerBands.ratio(0.5f, 1f), 0.001f)
        // 天井を超える（上げの追従中・爆音）ときは 1 で頭打ち
        assertEquals(1f, VisualizerBands.ratio(2f, 1f), 0.0001f)
        // 壊れた値・ゼロの天井は 0
        assertEquals(0f, VisualizerBands.ratio(Float.NaN, 1f), 0.0001f)
        assertEquals(0f, VisualizerBands.ratio(1f, 0f), 0.0001f)
        assertEquals(0f, VisualizerBands.ratio(1f, Float.NaN), 0.0001f)
        assertEquals(1.05f, VisualizerBands.HEADROOM, 0.0001f)
    }

    @Test
    fun `contrast is r to the power of one point three`() {
        // ピーク帯域（r = 1/1.05）は 0.94 まで伸び、中〜弱帯域はしっかり沈む
        assertEquals(0.9385f, VisualizerBands.contrast(1f / 1.05f), 0.001f)
        assertEquals(0.4061f, VisualizerBands.contrast(0.5f), 0.001f)
        assertEquals(0.1649f, VisualizerBands.contrast(0.25f), 0.001f)
        // 仕様どおりのべき乗（締めすぎ・緩めすぎの回帰を止める）
        listOf(0.1f, 0.33f, 0.75f, 0.99f).forEach { r ->
            assertEquals(r.pow(1.3f), VisualizerBands.contrast(r), 0.0001f)
        }
        assertEquals(1.3f, VisualizerBands.CONTRAST_GAMMA, 0.0001f)
        // 壊れた値は 0
        assertEquals(0f, VisualizerBands.contrast(Float.NaN), 0.0001f)
    }

    @Test
    fun `middling bands land between the peak and the floor`() {
        // v1.5.6 の要：ピークは天井近くまで伸び、中〜弱帯域は沈んでメリハリが出る
        val peak = VisualizerBands.normalized(1f, 1f, 1f)
        val half = VisualizerBands.normalized(0.5f, 1f, 1f)
        val quarter = VisualizerBands.normalized(0.25f, 1f, 1f)
        assertEquals(0.94f, peak, 0.01f)
        assertEquals(0.38f, half, 0.01f)
        assertEquals(0.16f, quarter, 0.01f)
        // 帯域どうしの差がはっきり出る（v1.5.5 の 0.75 乗では差が縮んでいた）
        assertTrue("the gap must show: $peak vs $half", peak - half > 0.5f)
        assertTrue("the gap must show: $half vs $quarter", half - quarter > 0.2f)
        // それでも満点には張り付かない
        assertTrue("must not pin at max: $peak", peak < 0.96f)
    }

    @Test
    fun `normalizing fades quiet frames to zero and clamps`() {
        assertEquals(0f, VisualizerBands.normalized(0f, 1f), 0.0001f)
        assertEquals(1f, VisualizerBands.normalized(10f, 1f), 0.0001f)
        // 静かなフレーム（ピークが下限未満）は quietScale で絞られる
        val quiet = VisualizerBands.normalized(0.0075f, 0.0075f, 0.0075f)
        assertEquals(0.9385f * 0.5f, quiet, 0.001f)
        // ガンマを渡せば任意のカーブも試せる（2乗なら r = 0.4762 の二乗）
        assertEquals(0.2268f, VisualizerBands.normalized(0.5f, 1f, 1f, gamma = 2f), 0.001f)
    }

    // ---------------------------------------------------------------- 解析（ハイブリッド AGC）

    @Test
    fun `silence gives zero on every bar and keeps the agc floor`() {
        val analyzer = VisualizerAnalyzer()
        val levels = analyzer.analyze(ByteArray(1024), bars)
        assertEquals(6, levels.size)
        levels.forEach { assertEquals(0f, it, 0.0001f) }
        assertEquals(VisualizerBands.MIN_CEILING, analyzer.ceiling, 0.0001f)
        analyzer.bandCeilings().forEach { assertEquals(VisualizerBands.MIN_CEILING, it, 0.0001f) }
    }

    @Test
    fun `a tone lights only the band that contains it`() {
        // 左端のバーが受け持つ帯域にだけフルスケールの音を入れる
        val fft = fftOf(1024, bars[0].range.associateWith { 127 to 0 })
        val analyzer = VisualizerAnalyzer()
        val levels = analyzer.analyze(fft, bars)

        assertTrue("the band with the tone must rise: ${levels[0]}", levels[0] > 0.9f)
        // ほかのバーは動かない（素直に自分の帯域だけを見る）
        for (index in 1 until 6) {
            assertEquals("bar $index must stay still", 0f, levels[index], 0.0001f)
        }
        // 全体の天井も、その帯域の天井も、その帯域のエネルギーに合わせられる
        assertEquals(1f, analyzer.ceiling, 0.01f)
        assertEquals(1f, analyzer.bandCeilings()[0], 0.01f)
        assertEquals(VisualizerBands.MIN_CEILING, analyzer.bandCeilings()[1], 0.0001f)
    }

    @Test
    fun `a bass heavy song still lights every bar up to the treble edge`() {
        val silent = steady(fft = ByteArray(1024))
        silent.forEach { assertEquals(0f, it, 0.0001f) }

        // v1.5.7 までは MAX_HZ = 15kHz だったため、右の2本（5〜15kHz）は商業音楽では
        // ほぼ無音で、実機でも「左しか大きく動いてない」になっていた。
        // v1.5.8 は 60Hz〜6kHz に集中し、右端に 12dB の傾斜補正を掛ける。
        val energies = VisualizerBands.bandEnergies(bassHeavyFft(), bars)
        energies.forEach { energy ->
            assertTrue(
                "every band must receive music energy: ${energies.toList()}",
                energy > 0.1f
            )
        }

        val bassy = steady(fft = bassHeavyFft())
        // 右端のバーも丸ドットではなく、半分以上まで伸びる（旧版は 0.15 程度）
        assertTrue("the treble edge must move with the music: ${bassy[5]}", bassy[5] > 0.55f)
        // 6本すべてが息をしている（左だけ・右はドット、をやめた）
        bassy.forEach { assertTrue("every bar must stay alive: ${bassy.toList()}", it > 0.6f) }
        // 満点には張り付かない
        bassy.forEach { assertTrue("must not pin at max: $it", it < 0.99f) }
    }

    @Test
    fun `a flat frame rises to the right through the tilt gain`() {
        // 全帯域が同じ広帯域ノイズなら、傾斜補正（右ほど最大 12dB ＝ 4倍）で右へ行くほど高くなる。
        // 実際の音楽は高域が 10〜20dB 落ちているので、この補正で高音のバーも細い線にならない。
        val levels = steady(fft = flatFft(64))
        for (index in 1 until levels.size) {
            assertTrue(
                "the tilt must lift the right side: ${levels[index - 1]} → ${levels[index]}",
                levels[index] > levels[index - 1]
            )
        }
        assertTrue("the treble edge must reach the top: ${levels[5]}", levels[5] > 0.9f)
        assertTrue("the bass edge must stay visible: ${levels[0]}", levels[0] > 0.5f)
        // 満点には張り付かない（天井の 1.05 倍を満点にしてある）
        levels.forEach { assertTrue("must not pin at max: $it", it < 0.99f) }
    }

    @Test
    fun `the peak band settles near zero point nine four, never at max`() {
        val analyzer = VisualizerAnalyzer()
        val levels = steady(frames = 60, fft = flatFft(64), analyzer = analyzer)
        val energies = VisualizerBands.bandEnergies(flatFft(64), bars)
        val peak = VisualizerBands.framePeak(energies)
        val bandIndex = energies.indices.first { energies[it] == peak }
        val ceilingForBar = VisualizerBands.effectiveCeiling(
            analyzer.ceiling,
            analyzer.bandCeilings()[bandIndex]
        )
        val top = VisualizerBands.normalized(peak, ceilingForBar, peak)
        assertEquals(0.94f, top, 0.01f)
        assertTrue("must not pin at 1.0: $top", top < 0.96f)
        levels.forEach { assertTrue("must stay below the top: $it", it <= top + 0.001f) }
    }

    @Test
    fun `the steady height does not depend on how loud the song is`() {
        // AGC があるので、小さい曲も大きい曲も同じ高さまで伸びる
        val quiet = steady(fft = flatFft(2))
        val loud = steady(fft = flatFft(24))
        for (index in quiet.indices) {
            assertEquals(
                "bar $index must settle at the same height",
                quiet[index],
                loud[index],
                0.002f
            )
        }
        assertTrue("the bars must be visible: ${quiet[0]}", quiet[0] > 0.5f)
    }

    @Test
    fun `a sudden loud hit is absorbed by the ceilings within a few frames`() {
        val analyzer = VisualizerAnalyzer()
        // 静かな間奏
        var levels = FloatArray(6)
        repeat(20) { levels = analyzer.analyze(flatFft(2), bars) }
        val quietLevel = levels[0]
        val quietCeiling = analyzer.ceiling

        // サビ頭の1フレーム：上げは速いので天井が大きく動き、バーも跳ねる
        val hit = analyzer.analyze(flatFft(120), bars)
        assertTrue("the hit must jump: $quietLevel → ${hit[0]}", hit[0] > quietLevel)
        assertTrue(
            "the ceiling must follow at once: $quietCeiling → ${analyzer.ceiling}",
            analyzer.ceiling > quietCeiling * 2f
        )

        // 数フレームで天井が追いつき、そのあとは満点ではなく元の坂へ落ち着く
        repeat(30) { levels = analyzer.analyze(flatFft(120), bars) }
        assertTrue("it must settle back under the top: ${levels[0]}", levels[0] in 0.55f..0.70f)
        assertTrue("it must not stay pinned: ${levels[0]}", levels[0] < 0.99f)
    }

    @Test
    fun `silence after a loud passage drops to zero while the ceiling eases back`() {
        val analyzer = VisualizerAnalyzer()
        repeat(30) { analyzer.analyze(flatFft(100), bars) }
        val beforeSilence = analyzer.ceiling
        val silent = analyzer.analyze(ByteArray(1024), bars)
        silent.forEach { assertEquals(0f, it, 0.0001f) }
        // 天井はゆっくりしか下がらない（次の音が急に伸びすぎない）
        assertTrue(
            "the ceiling must ease back slowly: $beforeSilence → ${analyzer.ceiling}",
            analyzer.ceiling > beforeSilence * 0.95f
        )
    }

    @Test
    fun `a longer frame gap moves the ceiling further`() {
        val slow = VisualizerAnalyzer()
        val fast = VisualizerAnalyzer()
        listOf(slow, fast).forEach { analyzer -> repeat(10) { analyzer.analyze(flatFft(96), bars) } }
        slow.analyze(ByteArray(1024), bars, dtSeconds = 1f / 30f)
        fast.analyze(ByteArray(1024), bars, dtSeconds = 0.1f)
        assertTrue(
            "a longer gap must fall further: ${slow.ceiling} vs ${fast.ceiling}",
            fast.ceiling < slow.ceiling
        )
    }

    @Test
    fun `reset forgets the global and band ceilings`() {
        val analyzer = VisualizerAnalyzer()
        analyzer.analyze(flatFft(64), bars)
        assertTrue(analyzer.ceiling.isFinite())
        assertEquals(6, analyzer.bandCeilings().size)
        analyzer.reset()
        assertTrue(analyzer.ceiling.isNaN())
        assertEquals(0, analyzer.bandCeilings().size)
    }

    @Test
    fun `broken frames never throw and never leave the range`() {
        val analyzer = VisualizerAnalyzer()
        val broken = listOf(
            ByteArray(0),
            ByteArray(1),
            ByteArray(3),
            ByteArray(100) { 120 },
            ByteArray(1024) { (it % 256 - 128).toByte() }
        )
        broken.forEach { fft ->
            val levels = analyzer.analyze(fft, bars)
            assertEquals(6, levels.size)
            levels.forEach { value ->
                assertTrue("must be finite: $value", value.isFinite())
                assertTrue("must stay in range: $value", value in 0f..1f)
            }
            assertEquals(6, analyzer.bandCeilings().size)
            analyzer.bandCeilings().forEach { assertTrue("band ceiling must be finite: $it", it.isFinite()) }
        }
        // 壊れたフレームのあとでも、次のまともなフレームでちゃんと動く
        val recovered = analyzer.analyze(flatFft(64), bars)
        assertTrue(recovered[0] > 0f)
    }

    @Test
    fun `analyzer with no bars returns an empty frame`() {
        assertEquals(0, VisualizerAnalyzer().analyze(flatFft(64), emptyList()).size)
    }

    @Test
    fun `the treble edge no longer needs the whole song to be quiet`() {
        // 低音が爆音（全体の天井 = 2.0）でも、自分の帯域がそれなりに鳴っていれば、
        // 帯域 85% の天井で半分以上まで伸びる（v1.5.7 までは 0.15 程度で止まっていた）
        val trebleBar = VisualizerBands.normalized(
            0.6f,
            VisualizerBands.effectiveCeiling(2f, 0.6f),
            2f
        )
        assertTrue("the treble bar must reach a real height: $trebleBar", trebleBar > 0.55f)
        assertTrue("but not quite the top: $trebleBar", trebleBar < 0.95f)
        // 同じ帯域が無音なら、しっかり沈む（ノイズで暴れない）
        val silent = VisualizerBands.normalized(
            0.0001f,
            VisualizerBands.effectiveCeiling(2f, 0.015f),
            2f
        )
        assertEquals(0f, silent, 0.001f)
    }

    @Test
    fun `the bar count can change without breaking the ceilings`() {
        val analyzer = VisualizerAnalyzer()
        val fourBars = VisualizerBands.barLayout(1024, 44_100, barCount = 4)
        repeat(10) { analyzer.analyze(flatFft(64), bars) }
        val levels = analyzer.analyze(flatFft(64), fourBars)
        assertEquals(4, levels.size)
        assertEquals(4, analyzer.bandCeilings().size)
        levels.forEach { assertTrue(it in 0f..1f) }
    }

    // ---------------------------------------------------------------- v1.5.6 平等な高さ

    @Test
    fun `every bar carries the same weight of one`() {
        listOf(1, 4, 5, 6, 8, 12).forEach { count ->
            val weights = VisualizerBands.barWeights(count)
            assertEquals(count, weights.size)
            weights.forEach { assertEquals("weight must be equal", 1f, it, 0.0001f) }
        }
        // レイアウトの重みもすべて 1.0（山型は撤廃）
        bars.forEach { assertEquals(1f, it.weight, 0.0001f) }
        // 同じエネルギーなら、どのバーも同じ高さになる
        val analyzer = VisualizerAnalyzer()
        val fft = flatFft(64).copyOf()
        val sameEnergyBars = bars.map { it.copy(tiltDb = 0f) }
        var levels = FloatArray(6)
        repeat(30) { levels = analyzer.analyze(fft, sameEnergyBars) }
        levels.forEach { assertEquals("bars must be equal: ${levels.toList()}", levels[0], it, 0.001f) }
    }

    @Test
    fun `the layout runs from bass on the left to treble on the right`() {
        assertEquals(6, bars.size)
        // 左端がいちばん低い帯域、右端がいちばん高い帯域
        for (index in 1 until bars.size) {
            assertTrue(
                "bands must ascend to the right: ${bars[index - 1].range} → ${bars[index].range}",
                bars[index].range.first > bars[index - 1].range.last
            )
        }
        assertEquals(VisualizerBands.bandRanges(1024, 44_100), bars.map { it.range })
        // 傾斜補正だけは右へ行くほど大きい（0 → 4.8 → 12dB）
        assertEquals(0f, bars[0].tiltDb, 0.0001f)
        assertEquals(VisualizerBands.TILT_DB * 2f / 5f, bars[2].tiltDb, 0.0001f)
        assertEquals(VisualizerBands.TILT_DB, bars[5].tiltDb, 0.0001f)
        // どのバーも1ビン以上を受け持つ
        bars.forEach { bar -> assertTrue(bar.range.first <= bar.range.last) }
    }

    @Test
    fun `four bars also run from bass to treble with equal weights`() {
        val fourBars = VisualizerBands.barLayout(1024, 44_100, barCount = 4)
        assertEquals(4, fourBars.size)
        fourBars.forEach { assertEquals(1f, it.weight, 0.0001f) }
        for (index in 1 until fourBars.size) {
            assertTrue(fourBars[index].range.first > fourBars[index - 1].range.last)
        }
        // 低音が強い曲でも、左のバーはしっかり動く（右だけ伸びて左が死ぬ、の逆もない）
        val analyzer = VisualizerAnalyzer()
        var levels = FloatArray(4)
        repeat(30) { levels = analyzer.analyze(bassHeavyFft(), fourBars) }
        assertTrue("the bass bar must stay tall: ${levels[0]}", levels[0] > 0.6f)
        levels.forEach { assertTrue("every bar must be alive: ${levels.toList()}", it > 0.5f) }
        levels.forEach { assertTrue(it in 0f..1f) }
    }

    @Test
    fun `resize pads or trims the previous frame`() {
        assertEquals(
            listOf(0.1f, 0.2f, 0f).toList(),
            VisualizerBands.resized(floatArrayOf(0.1f, 0.2f), 3).toList()
        )
        assertEquals(
            listOf(0.1f, 0.2f).toList(),
            VisualizerBands.resized(floatArrayOf(0.1f, 0.2f, 0.3f), 2).toList()
        )
    }

    @Test
    fun `activation needs setting, playback and permission together`() {
        assertTrue(VisualizerActivation.shouldRun(settingEnabled = true, isPlaying = true, hasPermission = true))
        assertTrue(!VisualizerActivation.shouldRun(settingEnabled = false, isPlaying = true, hasPermission = true))
        assertTrue(!VisualizerActivation.shouldRun(settingEnabled = true, isPlaying = false, hasPermission = true))
        assertTrue(!VisualizerActivation.shouldRun(settingEnabled = true, isPlaying = true, hasPermission = false))
    }

    @Test
    fun `the agc and contrast constants are the documented ones`() {
        // 上げ 8/秒・下げ 0.8/秒（時定数 1.25秒）・満点は天井の 1.05 倍・コントラスト 1.30 乗
        assertEquals(8f, VisualizerBands.RISE_RATE, 0.0001f)
        assertEquals(0.8f, VisualizerBands.FALL_RATE, 0.0001f)
        assertEquals(1.25f, 1f / VisualizerBands.FALL_RATE, 0.0001f)
        assertEquals(1.05f, VisualizerBands.HEADROOM, 0.0001f)
        assertEquals(1.3f, VisualizerBands.CONTRAST_GAMMA, 0.0001f)
        assertEquals(12f, VisualizerBands.TILT_DB, 0.0001f)
        assertEquals(1f / 30f, VisualizerBands.DEFAULT_FRAME_SECONDS, 0.0001f)
        assertEquals(0.15f, VisualizerBands.GLOBAL_CEILING_WEIGHT, 0.0001f)
        assertEquals(0.85f, VisualizerBands.BAND_CEILING_WEIGHT, 0.0001f)
    }
}
