package com.umeonigiri.chargescreensaver.ui

import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.text.style.TextAlign
import com.umeonigiri.chargescreensaver.lyrics.LyricInterlude
import com.umeonigiri.chargescreensaver.lyrics.LyricLine
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor

/**
 * 歌詞タブの「1段ずれ」のための計算（v1.7.1 → v1.7.2）。
 *
 * v1.7.1 は行を1段ぶんの枠に固定し、現在行の添字を小数で持つ `Animatable` で列全体を
 * ずらしていたが、**文字の大きさ・行送り・太さを毎フレーム組み直していた**ため、
 * 実機で段の切り替えがガクついた（本人の「ガクつきがひどい」）。
 *
 * v1.7.2 からは、
 *  - 行の**レイアウトは動かさない**（文字は現在行の大きさで1回だけ組み、行の高さは固定）
 *  - 段の移動・拡大縮小・濃さは `graphicsLayer`（translationY / scaleX / scaleY / alpha）だけで行う
 *  - 行の高さは文字の折り返し（1行／2行）に合わせて先に決めておき、その累積の位置で
 *    列全体を平行移動する（＝どの行も同じだけ動く。重なりも隙間も出ない）
 * という作りにした。ここには Android の型を持たない計算だけを置き、ユニットテストで確かめる。
 */
internal object PlayerLyricShelf {

    /**
     * 段が切り替わるときの動き（v1.9.2）。
     *
     * 依頼：「歌詞をもっと自然に上がるように」。
     * v1.9.1 まではバネ（`Spring.DampingRatioNoBouncy` / 硬さ 320）で、初速が銑く
     * 「シュッと跳ねて止まる」動きになっていた。ここでは、動き出しから終わりまで
     * なめらかに減速するイージングの `tween` で上げる（曲線は [PlayerLyricShelfView] 側）。
     *
     * v1.9.16: 改行が遅れて見えるとの報告（「カラオケ型の歌詞、改行するまでが遅い感じがする。
     * 改行する頃には歌詞の真ん中くらいまでいってる時がある」）を受け、420 → 290 に短縮した。
     *
     * v1.9.17: 通常画面の歌詞切替アニメーションをゆったりした動きへ戻す依頼（歌詞表示3点）に
     * 合わせ、通常画面の slideIn（650ms 基準）と同じ基準時間へ戻した。行切替の判定自体は
     * 50ms のままなので、切替の遅れは起きない。
     *
     * v1.9.18: 歌詞の行切り替えアニメだけを v1.9.17 の 1.25 倍速にする依頼を受け、
     * 650 → 520 にした（通常画面の slideIn と基準時間を統一）。
     */
    const val SLIDE_DURATION_BASE_MS = 520

    /** 段が切り替わる時間（アプリ共通の0.75倍速）。 */
    fun slideMillis(): Int = SLIDE_DURATION_BASE_MS.motionMillis()

    /**
     * 歌詞の行切り替え判定（[LyricWindow.at]）を更新する間隔（ms、v1.9.16）。
     *
     * カラオケ塗り（[SweptLyricRow]）は 60fps のフレームごとに進むが、行の切り替え判定が
     * 250ms ごとだったため、行の開始時刻を過ぎてから最大 250ms 遅れて改行していた。
     * 50ms ごとに更新して、行の開始時刻を過ぎてから切り替えが始まるまでの待ちをなくす。
     */
    const val LINE_TICK_INTERVAL_MS = 50L

    /**
     * 歌詞の行 ⇄「・・・」を入れ替えるクロスフェードの基準時間（ms、v1.7.4）。
     *
     * 本人の「『・・・』が出たり消えたりするとき、ガクッってなってる」。
     * v1.7.3 までは `when` で文字と「・・・」を即座に切り替えていたため、
     * いまの行の文字が一瞬で消えて「・・・」がポンと出ていた。
     */
    const val INTERLUDE_CROSSFADE_BASE_MS = 240

    /** クロスフェードの所要時間（アプリ共通の0.75倍速）。 */
    fun interludeCrossfadeMillis(): Int = INTERLUDE_CROSSFADE_BASE_MS.motionMillis()

    /**
     * 間奏の「・・・」の行が、高さを出し入れするときの基準時間（v1.9.15）。
     *
     * 依頼（2026-12-16 13:48）：「・・・」が表示されていない区間でも高さを確保していたため
     * 空白になっていた。表示する間奏に入ったときだけ高さを展開し、終わったら戻す。
     */
    const val DOTS_HEIGHT_BASE_MS = 260

    /** 「・・・」の行の高さの展開・収納の時間（アプリ共通の0.75倍速）。 */
    fun dotsHeightMillis(): Int = DOTS_HEIGHT_BASE_MS.motionMillis()

    /** "・・・" が消えているときの拡大率（出るときにここから 1.0 へ伸びる）。 */
    const val DOTS_HIDDEN_SCALE = 0.92f

    /**
     * クロスフェードの進み [mix]（0 = 歌詞だけ、1 = 「・・・」だけ）での「・・・」の拡大率。
     * 濃さだけでなく少しだけ伸び縮みさせることで、点が「パッと現れる」印象を消す。
     */
    fun dotsScale(mix: Float): Float {
        val t = if (mix.isFinite()) mix.coerceIn(0f, 1f) else 1f
        return DOTS_HIDDEN_SCALE + (1f - DOTS_HIDDEN_SCALE) * t
    }

    /**
     * 曲の頭が「・・・」（イントロの間奏）になる曲か。
     *
     * [com.umeonigiri.chargescreensaver.lyrics.LyricWindow] と同じ判定（最初の歌詞が
     * [LyricInterlude.INTRO_DOT_MIN_GAP_MS] 以上先）を、再生位置ではなく**歌詞そのもの**から
     * 求める。前奏の枠（-1）を出すかどうかを時間で決めると、イントロの途中で枠が出入りして
     * 歌詞がガクッと飛ぶため、ここはデータだけで決める（v1.7.4）。
     */
    fun hasIntroInterlude(lines: List<LyricLine>): Boolean {
        val first = lines.firstOrNull { !it.isInterlude } ?: return false
        return LyricInterlude.shouldShowInterludeDots(0L, first.timeMs, isIntro = true)
    }

    /**
     * 前奏の枠（-1）を列に並べるか（v1.7.4）。
     *
     * 前奏の「・・・」を出す曲では、**1行目に入った直後も -1 を残す**。
     * すぐに外すと、1行目が上へ32dp飛んでから動かなくなる（＝ガクッ）。
     * 残しておけば、-1 の行が上へ抜けながら1行目が現在行の位置へ滑ってくる。
     */
    fun introSlotVisible(currentIndex: Int, hasIntroInterlude: Boolean): Boolean =
        hasIntroInterlude && currentIndex <= 0

    /**
     * 前奏の枠を出し入れした、実際に並べる行の範囲（v1.7.4）。
     * [range] は [visibleRange] が返した範囲。
     */
    fun rangeWithIntroSlot(range: IntRange, showIntroSlot: Boolean): IntRange {
        if (range.isEmpty()) return range
        return when {
            // 1行目が現在行（先頭が 0）のときだけ、その上に前奏の枠を足す
            showIntroSlot && range.first == 0 -> (range.first - 1)..range.last
            !showIntroSlot && range.first < 0 -> (range.first + 1)..range.last
            else -> range
        }
    }

    /** これだけ離れた行は、もう「前／次の行」として扱う（1段＝1行）。 */
    const val FULL_DISTANCE = 1f

    /**
     * 現在行より上に残しておく行数。
     *
     * v1.7.2 は現在行を歌詞エリアの一番上に置くので、ふだんは上に行が見えない。
     * それでも動きの途中では直前の行が上へ抜けていくので、その行を消さずに残しておく。
     */
    const val ROWS_ABOVE = 2

    /** 画面を埋めるために取る行数の上限（極端に背の高い画面でも組みすぎない）。 */
    const val MAX_ROWS = 30

    /** 間奏として扱う文字（音符・中黒・ピリオドだけの行）。 */
    const val INTERLUDE_CHARS = "♪♫♬♩・･…‥.．"

    /** 前後の行に縮める倍率（現在行 21sp → 前後の行 15sp）。 */
    fun neighborScale(): Float = (
        PlayerModeStyle.LYRIC_NEIGHBOR_FONT_SIZE_SP /
            PlayerModeStyle.LYRIC_CURRENT_FONT_SIZE_SP
        ).coerceIn(0.2f, 1f)

    /**
     * 画面を埋めるのに要る、現在行より下の行数（v1.7.2）。
     *
     * 現在行が一番上に来るので、下は歌詞エリアの高さいっぱいを使える。
     * 1段ぶんずれる途中でも下端が空かないよう、1行ぶん余分に取る。
     * [minRowHeightDp] はいちばん低い行（1行の歌詞・間奏の行）の高さ。
     */
    fun rowsBelowCount(
        viewportHeightDp: Float,
        minRowHeightDp: Float,
        maxRows: Int = MAX_ROWS
    ): Int {
        if (!viewportHeightDp.isFinite() || viewportHeightDp <= 0f) return maxRows.coerceAtLeast(1)
        if (!minRowHeightDp.isFinite() || minRowHeightDp <= 0f) return maxRows.coerceAtLeast(1)
        val rows = ceil(viewportHeightDp / minRowHeightDp).toInt() + 1
        return rows.coerceIn(1, maxRows.coerceAtLeast(1))
    }

    /**
     * 表示する行の範囲。[anchor] は現在行の添字で、-1 は前奏（まだ1行目より前）。
     * 前奏のときは「間奏のスロット」として -1 も含める。
     */
    fun visibleRange(
        count: Int,
        anchor: Int,
        below: Int,
        above: Int = ROWS_ABOVE
    ): IntRange {
        if (count <= 0) return IntRange.EMPTY
        val a = anchor.coerceIn(-1, count - 1)
        val lowest = if (a < 0) -1 else 0
        val start = (a - above.coerceAtLeast(0)).coerceAtLeast(lowest)
        val end = (a + below.coerceAtLeast(0)).coerceAtMost(count - 1)
        return if (start > end) IntRange.EMPTY else start..end
    }

    /** 行の高さ（dp）。文字を組んだ高さに、次の行とのあいだを足したもの。 */
    fun rowHeightDp(
        textHeightDp: Float,
        gapDp: Float = PlayerModeStyle.LYRIC_LINE_GAP_DP
    ): Float {
        val text = if (textHeightDp.isFinite() && textHeightDp > 0f) textHeightDp else 0f
        return text + gapDp.coerceAtLeast(0f)
    }

    /**
     * 計測した文字の高さ（px）から、行の枠の高さ（dp）を決める（v1.7.5）。
     *
     * 依頼：「2行になると歌詞の色が薄いまま＆下の歌詞と被る」。
     *
     * v1.7.4 までは実際に描く高さより枠が低いことがあり、2行に折り返した行が枠から
     * 上下にはみ出して、下の歌詞に被り、上は歌詞エリア上端の透明フェードに突っ込んで
     * 薄く見えていた。ここでは実描画と同じ高さ
     * （[LyricRowFit.drawnHeightPx]＝文字の高さ＋浮き上がり分の余白）に次の行との
     * あいだを足して、**枠が実描画より必ず高くなる**ようにする。
     *
     * [textHeightPx] は [LyricRowFit.measureConstraints] で測った組の高さ（px）、
     * [liftPx] は浮き上がり量（px）、[density] は dp→px の倍率。
     */
    fun measuredRowHeightDp(
        textHeightPx: Float,
        liftPx: Float,
        density: Float,
        gapDp: Float = PlayerModeStyle.LYRIC_LINE_GAP_DP,
        // v1.9.21: ロングトーンのある行の追加の持ち上がり（px）。無い行は 0f。
        extraLiftPx: Float = 0f
    ): Float {
        val d = if (density.isFinite() && density > 0f) density else 1f
        return rowHeightDp(LyricRowFit.drawnHeightPx(textHeightPx, liftPx, extraLiftPx) / d, gapDp)
    }

    /**
     * 間奏の行（文字の無い行）の高さ（dp）。
     *
     * 歌詞のあいだに空行がある曲でも行の高さを固定しておきたいので、文字の無い行も
     * 1行ぶんの高さを持つ。ただし歌詞1行（29dp）と同じだと「詰めて並べる」という
     * 依頼に対して空きが広く見えるため、少し低い高さにして、間奏のときだけ
     * 「・・・」をその中に出す（v1.7.2）。
     */
    fun interludeRowHeightDp(
        gapDp: Float = PlayerModeStyle.LYRIC_LINE_GAP_DP,
        // v1.9.2: 歌詞の大きさの設定に合わせて高さも変える
        interludeRowDp: Float = PlayerModeStyle.LYRIC_INTERLUDE_ROW_DP
    ): Float = interludeRowDp + gapDp.coerceAtLeast(0f)

    /**
     * 各行の上端（列の先頭からの距離、px）。[heightsDp] は行の高さ（dp）を並べたもの。
     * 戻り値は行数＋1 で、最後は列全体の高さ。
     */
    fun offsetsPx(heightsDp: FloatArray, density: Float): FloatArray {
        val d = if (density.isFinite() && density > 0f) density else 1f
        val offsets = FloatArray(heightsDp.size + 1)
        var y = 0f
        for (index in heightsDp.indices) {
            offsets[index] = y
            val height = heightsDp[index]
            y += if (height.isFinite() && height > 0f) height * d else 0f
        }
        offsets[heightsDp.size] = y
        return offsets
    }

    /**
     * 現在行の（小数の）位置 [slideIndex] のときの、列の先頭から現在行の上端までの距離（px）。
     *
     * 行の高さが1行／2行で違っても、その行のあいだは一定の速さで動く（＝列全体の平行移動）。
     * [firstIndex] は列の先頭の行の添字。
     */
    fun anchorOffsetPx(offsetsPx: FloatArray, firstIndex: Int, slideIndex: Float): Float {
        if (offsetsPx.size < 2) return 0f
        val last = offsetsPx.size - 1
        val local = if (slideIndex.isFinite()) slideIndex - firstIndex else 0f
        val clamped = local.coerceIn(0f, (last - 1).toFloat())
        val lower = floor(clamped).toInt().coerceIn(0, last - 1)
        val upper = (lower + 1).coerceAtMost(last)
        val fraction = (clamped - lower).coerceIn(0f, 1f)
        val start = offsetsPx[lower]
        val end = offsetsPx[upper]
        return start + (end - start) * fraction
    }

    /**
     * 列全体の縦の移動量（px）。現在行の上端が [topPaddingPx] の位置に来るようにする。
     * 値が小さいほど、行は上へ動く。
     */
    fun translationPx(
        offsetsPx: FloatArray,
        firstIndex: Int,
        slideIndex: Float,
        topPaddingPx: Float
    ): Float = topPaddingPx - anchorOffsetPx(offsetsPx, firstIndex, slideIndex)

    /** 行 [index] が、いまの位置 [slideIndex] から何段ぶん離れているか（負なら歌い終わり）。 */
    fun distanceOf(index: Int, slideIndex: Float): Float {
        if (!slideIndex.isFinite()) return index.toFloat()
        return index - slideIndex
    }

    /** その行が「いま歌っている行」にどれだけ近いか（1 = ちょうど現在行、0 = 1段以上離れている）。 */
    fun currentness(distance: Float): Float =
        if (!distance.isFinite()) 0f else (1f - abs(distance)).coerceIn(0f, 1f)

    /** 行の拡大率。現在行 1.0 から、1段離れると [neighborScale]。 */
    fun rowScale(distance: Float): Float {
        val near = neighborScale()
        return near + (1f - near) * currentness(distance)
    }

    /**
     * 行の不透明度（0..1）。現在行は 1、歌い終わった行は [pastAlpha]、これからの行は [futureAlpha]。
     * そのあいだは滑らかに繋ぐ（1段ずれる途中でパキッと変わらない）。
     */
    fun rowAlpha(
        distance: Float,
        pastAlpha: Float = PlayerModeStyle.LYRIC_PAST_ALPHA,
        futureAlpha: Float = PlayerModeStyle.LYRIC_FUTURE_ALPHA
    ): Float {
        if (!distance.isFinite()) return futureAlpha
        val past = pastAlpha.coerceIn(0f, 1f)
        val future = futureAlpha.coerceIn(0f, 1f)
        return when {
            distance <= -FULL_DISTANCE -> past
            distance >= FULL_DISTANCE -> future
            distance < 0f -> past + (1f - past) * (1f + distance)
            else -> 1f - (1f - future) * distance
        }
    }

    /**
     * 歌詞ではなく間奏として扱う行か（空行、または音符・中黒・ピリオドだけの行）。
     *
     * LRCLIB などは間奏を「♪」や「・・・」で返すことがあり、そのまま出すと
     * 崩れた文字に見える（本人の「文字の . . . になったり空白になったりする」）。
     */
    fun isInterludeText(text: String): Boolean {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return true
        return trimmed.all { it.isWhitespace() || INTERLUDE_CHARS.indexOf(it) >= 0 }
    }

    /**
     * その行に、いま間奏のアニメーション（左から濃くなる3点）を出すか。
     *
     * v1.7.2: **いまその間奏の区間に入っているときだけ**。歌詞を歌っているあいだは、
     * 前後の間奏の行には何も出さない（本人の「『・・・』はその間奏に入った時だけ」）。
     */
    fun showsAnimatedDots(isCurrent: Boolean, positionIsInterlude: Boolean): Boolean =
        isCurrent && positionIsInterlude

    /**
     * 間奏の「・・・」を出した行を、**次の歌詞に移ったあともそのまま「・・・」で抜けさせる**
     * かどうか（v1.7.6）。
     *
     * 依頼：「『・・・』から歌詞に移行するときのアニメーションがガクガクしてるから
     * 滑らかなアニメーションにして」。
     *
     * 歌詞の行の後ろの間奏では、その行（`index = N`）が現在行のまま `positionIsInterlude` に
     * なるため「・・・」に変わる。ところが間奏が終わって `N+1` が現在行になると、`N` は
     * 現在行でなくなるので [showsText] が true に戻り、**上へ抜けていく行が「・・・」を消して
     * 歌詞を生やし直す**（＝「・・・」がパッと消えて上の行がガクッと生えて見える）。
     *
     * そこで「いま現在行で『・・・』を出している」状態を [dotsNow] として覚えておき、
     * 現在行でなくなっても [dotsHold] を保つ。抜けていく行は「・・・」のまま上へ抜け、
     * 行の濃さ（[rowAlpha]）だけで自然に消える。
     *
     * @param holding いま「・・・」を保っているか
     * @param isCurrent この行がいま現在行か
     * @param dotsNow この行がいま現在行で、間奏の「・・・」を出しているか
     */
    fun nextDotsHold(holding: Boolean, isCurrent: Boolean, dotsNow: Boolean): Boolean = when {
        // いま「・・・」を出している行 → 保つ
        dotsNow -> true
        // 現在行に戻って歌詞を出せる状態（シークで戻したときなど）→ 解除
        isCurrent -> false
        // 現在行でない行は、前の状態をそのまま（抜けていく行の「・・・」を消さない）
        else -> holding
    }

    /**
     * 行に文字を出すか（「・・・」を出して抜けていく行は、歌詞を生やし直さない）。
     *
     * 「・・・」自体は [showsAnimatedDots] が false になった時点でクロスフェードで
     * ふわっと消えるので、抜けていく行は「文字も点も無い」状態で上へ抜ける。
     */
    fun showsTextWhileHolding(showsText: Boolean, holding: Boolean): Boolean = showsText && !holding

    /**
     * その行に中身（文字）を出すか。
     *
     * いまその間奏に入ったところの現在行は、文字ではなく「・・・」に切り替わる（通常画面と同じ）。
     */
    fun showsText(isCurrent: Boolean, positionIsInterlude: Boolean, isText: Boolean): Boolean =
        isText && !(isCurrent && positionIsInterlude)

    /** 歌詞が左揃えのときは、間奏の「・・・」も歌詞と同じ左端から出す（v1.7.2）。 */
    fun dotsStartAligned(textAlign: TextAlign): Boolean = textAlign == TextAlign.Start

    /**
     * 行を拡大縮小するときの基準点（v1.7.3）。
     *
     * 左揃え（[TextAlign.Start]）のときは **左端**（x = 0）を基準にする。
     * 中央基準（[TransformOrigin.Center]）のままだと、縮んだ前後の行だけ左端が右へずれ、
     * 段ごとに字下げして見えていた（本人の「歌詞拡大時は歌詞は左詰めにしてほしい」）。
     * 中央揃えのときは今までどおり中央基準で縮む。
     */
    fun rowTransformOrigin(textAlign: TextAlign): TransformOrigin =
        if (textAlign == TextAlign.Start) TransformOrigin(0f, 0.5f) else TransformOrigin.Center
}
