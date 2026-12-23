package com.umeonigiri.chargescreensaver.ui

/**
 * 間奏・イントロの「・・・」を、時間に合わせて左から濃くしていくための計算（v1.3.3）。
 *
 * 3つのドットは、間奏の進捗 0..1 を3等分した区間で1つずつ濃くなる。
 * 左のドットが 0〜1/3、真ん中が 1/3〜2/3、右が 2/3〜1 を担当するので、
 * 右のドットが濃くなりきる瞬間が、ちょうど次の歌詞に切り替わる時刻になる。
 *
 * 濃さ（時間連動の進捗）は左から順のままで、大きさだけは v1.3.7 から
 * 3つが同時に拡大縮小する。
 *
 * Android の型を持たないので、そのままユニットテストできる。
 */
object InterludeDots {

    /** ドットの数。 */
    const val COUNT = 3

    /**
     * ドットの拡大縮小の下限（v1.3.5）。
     * v1.3.4 の「上下に揺れる」をやめて、半径そのものをふくらませ／縮ませる。
     */
    const val SCALE_MIN = 0.85f

    /** ドットの拡大縮小の上限（v1.3.5）。半径 2.6dp が 2.2〜3.25dp のあいだで動く。 */
    const val SCALE_MAX = 1.25f

    /**
     * 動かさずに置いておくときの濃さ（v1.7.1）。
     *
     * 歌詞タブで「まだ来ていない間奏」を通り過ぎるときに、呼吸するアニメーションを
     * 起こさず、控えめな3点として見せるための値。読めないほど薄くはしない。
     */
    const val RESTING_ALPHA = 0.8f

    /**
     * ドット1つぶんの位相のずれ（1周期に対する割合・v1.3.7）。
     *
     * v1.3.5 は 0.16f で左→中央→右へ波が流れるように見せていたが、
     * 本人の「3つ同時に拡大縮小するようにしてほしい」で位相差を 0 にした。
     * 3つのドットはいつも同じ大きさで、いっしょにふくらみ／縮む。
     */
    const val SCALE_PHASE_STEP = 0f

    /**
     * [index] 番目のドットの大きさ（半径に掛ける倍率・v1.3.5 / v1.3.7）。
     *
     * [phase] は 0..1 をめぐる時間の位相。sin 波なので、[minScale]〜[maxScale] の範囲を
     * 滑らかに往復する（端で急に折り返さない）。[SCALE_PHASE_STEP] が 0 なので、
     * 3つのドットは同じ位相で動き、同じタイミングで同時に拡大縮小する。
     * [index] はドットの範囲外を弾くためだけに使い、大きさには影響しない。
     */
    fun scaleOf(
        index: Int,
        phase: Float,
        minScale: Float = SCALE_MIN,
        maxScale: Float = SCALE_MAX
    ): Float {
        // 範囲が逆に渡されても破綻しないように入れ替える。
        val from = minScale.coerceAtLeast(0f)
        val to = maxScale.coerceAtLeast(from)
        if (index !in 0 until COUNT) return 1f
        val mid = (from + to) / 2f
        val amplitude = (to - from) / 2f
        val twoPi = (2.0 * Math.PI).toFloat()
        val angle = twoPi * (phase + SCALE_PHASE_STEP * index)
        return mid + amplitude * kotlin.math.sin(angle)
    }

    /**
     * [index] 番目（0 が左端）のドットが、進捗 [progress] でどこまで濃くなっているか（0..1）。
     * 担当区間の外では 0（まだ薄いまま）か 1（濃くなりきった）。
     */
    fun fillOf(index: Int, progress: Float): Float {
        if (index !in 0 until COUNT) return 0f
        val span = 1f / COUNT
        val local = (progress.coerceIn(0f, 1f) - span * index) / span
        return local.coerceIn(0f, 1f)
    }

    /**
     * [index] 番目のドットの不透明度。
     * まだ順番が来ていないドットも完全には消さず、[minAlpha] で控えめに見せておく
     * （焼き付き防止と、間奏であることが分かるようにするため）。
     */
    fun alphaOf(index: Int, progress: Float, minAlpha: Float, maxAlpha: Float): Float {
        val from = minAlpha.coerceIn(0f, 1f)
        val to = maxAlpha.coerceIn(from, 1f)
        return from + (to - from) * fillOf(index, progress)
    }
}
