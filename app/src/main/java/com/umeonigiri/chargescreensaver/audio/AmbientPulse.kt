package com.umeonigiri.chargescreensaver.audio

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow

/**
 * 音に合わせて動くアンビエントの値（v1.8.1）。
 *
 * 依頼：「あとアンビエントをもう少し強化したい」「たとえば音に合わせて動くとか」。
 *
 * オーディオビジュアライザーの帯域（[AudioVisualizerMonitor.levels] の 0f..1f）から
 * 次の3つを作り、背景（[com.umeonigiri.chargescreensaver.ui.AlbumAmbientBackground]）が
 * 「光の大きさ・濃さ・位置」と「グラデーションの伸び」に写す。
 *
 *  - [bass]   低音（左端の数本）… キックやベース。光の大きさと濃さが脈打つ。
 *  - [energy] 全体のエネルギー … アクセント色の重み。
 *  - [sway]   中高音と低音の差（-1f..1f）… 光の位置がわずかに左右へ揺れる。
 *
 * どれも 0f..1f（[sway] だけ -1f..1f）で、フレームごとの値は [AmbientPulseAnimator] が
 * 時間で滑らかに追いかける（上がるのは速く・下がるのはゆっくり）。音が止まったときは
 * 0 へ静かに戻り、点滅しない。
 */
data class AmbientPulse(
    val bass: Float = 0f,
    val energy: Float = 0f,
    val sway: Float = 0f
) {
    /** ほぼ止まっているか（0 とみなせるか）。 */
    val isStill: Boolean
        get() = abs(bass) < STILL_EPSILON && abs(energy) < STILL_EPSILON && abs(sway) < STILL_EPSILON

    companion object {
        /** これ以下は「動いていない」とみなす。 */
        const val STILL_EPSILON = 0.004f

        /** 動いていないときの値。 */
        val Still = AmbientPulse()
    }
}

/**
 * ビジュアライザーのバー（低音→高音）を、アンビエント用の3つの値にまとめる純粋な計算。
 *
 * バーの本数は端末・画面幅で 4〜6 本に変わるため、本数から「低音側」「高音側」の
 * 何本を使うかを決める（全体の 1/3、最低1本）。
 */
object AmbientAudioBands {

    /** 低音とみなすバーの本数（0f..1f の配列の長さから）。 */
    fun bassBandCount(levelCount: Int): Int = if (levelCount <= 0) 0 else (levelCount / 3).coerceAtLeast(1)

    /** 低音（左端の数本）の平均。空なら0。 */
    fun bass(levels: FloatArray): Float {
        val count = bassBandCount(levels.size)
        if (count <= 0) return 0f
        var sum = 0f
        for (index in 0 until count) sum += levels[index].finiteOrZero()
        return (sum / count).coerceIn(0f, 1f)
    }

    /** 中高音（右端の数本）の平均。空なら0。 */
    fun treble(levels: FloatArray): Float {
        val count = bassBandCount(levels.size)
        if (count <= 0) return 0f
        var sum = 0f
        for (index in levels.size - count until levels.size) sum += levels[index].finiteOrZero()
        return (sum / count).coerceIn(0f, 1f)
    }

    /** 全部のバーの平均（曲全体のエネルギー）。空なら0。 */
    fun energy(levels: FloatArray): Float {
        if (levels.isEmpty()) return 0f
        var sum = 0f
        for (value in levels) sum += value.finiteOrZero()
        return (sum / levels.size).coerceIn(0f, 1f)
    }

    /**
     * バーの値から、目指すアンビエントの値を作る。
     *
     * 小さめの音でも光が動いて見えるよう、低音と全体は `pow(0.8)` で少し持ち上げる
     * （0.25 → 0.33 程度）。揺れ [AmbientPulse.sway] は「中高音 − 低音」で、
     * 低音が強い曲では左へ、高音が強い所では右へ寄る。
     */
    fun pulseOf(levels: FloatArray): AmbientPulse {
        if (levels.isEmpty()) return AmbientPulse.Still
        val bassLevel = bass(levels).shaped()
        val totalEnergy = energy(levels).shaped()
        val swayLevel = (treble(levels) - bassLevelBase(levels)).coerceIn(-1f, 1f)
        return AmbientPulse(bass = bassLevel, energy = totalEnergy, sway = swayLevel)
    }

    /** 揺れの基準にする低音（持ち上げる前の値）。 */
    private fun bassLevelBase(levels: FloatArray): Float = bass(levels)

    /** 0f..1f を持ち上げる（小さい音でも見えるように）。 */
    private fun Float.shaped(): Float =
        if (this <= 0f) 0f else pow(0.8f).coerceIn(0f, 1f)

    private fun Float.finiteOrZero(): Float = if (isFinite()) coerceIn(0f, 1f) else 0f
}

/**
 * アンビエントの値をフレームごとに滑らかに追いかける（v1.8.1）。
 *
 * FFT は 30fps でしか届かないので、そのまま背景に写すとカクつく。表示のフレーム（60fps 以上）で
 * 前の値から目標値へ指数的に近づける（時定数の違う「上がり」と「下がり」）。
 *  - 上がり [attackTauMs] は短く（音の立ち上がりに付いていく）
 *  - 下がり [releaseTauMs] は長く（拍のあいだが暗くならない）
 *
 * Android に触らない純粋なクラスなので、ユニットテストで時間を進めて確かめられる。
 */
class AmbientPulseAnimator(
    private val attackTauMs: Float = DEFAULT_ATTACK_TAU_MS,
    private val releaseTauMs: Float = DEFAULT_RELEASE_TAU_MS
) {

    /** いまの値（補間の途中を含む）。 */
    var pulse: AmbientPulse = AmbientPulse.Still
        private set

    /** 目標値を [dtMs] ミリ秒ぶん追いかけて、新しい値を返す。 */
    fun advance(target: AmbientPulse, dtMs: Float): AmbientPulse {
        val dt = if (dtMs.isFinite()) dtMs.coerceIn(0f, MAX_STEP_MS) else 0f
        pulse = AmbientPulse(
            bass = approach(pulse.bass, target.bass, dt),
            energy = approach(pulse.energy, target.energy, dt),
            sway = approachSway(pulse.sway, target.sway, dt)
        )
        return pulse
    }

    /** バーの値から目標値を作って追いかける。 */
    fun advance(levels: FloatArray, dtMs: Float): AmbientPulse =
        advance(AmbientAudioBands.pulseOf(levels), dtMs)

    /** すぐに止まった状態へ戻す（画面を開き直したときなど）。 */
    fun reset() {
        pulse = AmbientPulse.Still
    }

    /** 時間の進み方（[dtMs] と時定数）から、1フレームぶんの近づき具合を出す。 */
    fun approach(current: Float, target: Float, dtMs: Float): Float {
        val from = if (current.isFinite()) current else 0f
        val to = if (target.isFinite()) target else 0f
        // 長く止まっていた後に一気に飛ばないよう、進める時間は上限で丸める。
        val dt = if (dtMs.isFinite()) dtMs.coerceIn(0f, MAX_STEP_MS) else 0f
        if (dt <= 0f || from == to) return from
        val tau = if (abs(to) > abs(from)) attackTauMs else releaseTauMs
        val k = 1f - exp(-dt / tau.coerceAtLeast(1f))
        return from + (to - from) * k
    }

    /** 揺れ（-1f..1f）は絶対値の大小で上がり／下がりを決める。 */
    private fun approachSway(current: Float, target: Float, dtMs: Float): Float {
        val from = if (current.isFinite()) current else 0f
        val to = if (target.isFinite()) target else 0f
        if (dtMs <= 0f || from == to) return to
        val tau = if (abs(to) > abs(from)) attackTauMs else releaseTauMs
        val k = 1f - exp(-dtMs / tau.coerceAtLeast(1f))
        return (from + (to - from) * k).coerceIn(-1f, 1f)
    }

    companion object {
        /** 音の立ち上がりに付いていく速さ。 */
        const val DEFAULT_ATTACK_TAU_MS = 90f

        /** 拍のあいだで暗くならないよう、下がるのをゆっくりにする。 */
        const val DEFAULT_RELEASE_TAU_MS = 300f

        /** 1フレームで進める時間の上限（アプリが止まっていた後に飛ばないように）。 */
        const val MAX_STEP_MS = 120f
    }
}
