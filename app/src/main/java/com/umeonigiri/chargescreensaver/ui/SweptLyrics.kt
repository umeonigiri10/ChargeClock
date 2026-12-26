package com.umeonigiri.chargescreensaver.ui

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.umeonigiri.chargescreensaver.lyrics.LyricsTiming
import com.umeonigiri.chargescreensaver.lyrics.WordHighlight
import com.umeonigiri.chargescreensaver.lyrics.WordTiming
import com.umeonigiri.chargescreensaver.service.MediaInfoState
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 単語ごとのタイミングを持つ現在行（v1.6.6、Apple Music 風の滑らかなスイープ）。
 *
 * 行は1本のテキストとして組み（カーニング・折り返し・中央寄せは今までどおり）、
 * 描画は文字量ごとのまとまり（[LyricRise.Run]）に切り出して行う。
 *
 *  - 色：行全体を [lyricSweepBrush] のグラデーションで塗る（境目は 30dp のフェザー）
 *  - 位置：歌った文字から順に、その文字だけを持ち上げる（[LyricRise]）
 *
 * 歌っているあいだだけ `withFrameNanos` で再生位置を進め、位置は描画フェーズで読むので
 * 再コンポーズ・再レイアウトは起きない（時計やシークバーの更新周期は変えない）。
 * 1本のテキストを文字ごとに切り出すだけなので、カーニング・折り返しは崩れず、
 * 二重写し（残像）も出ない。
 *
 * v1.6.9: 歌詞のタイミング調整（[LyricsTiming]）を、この行のライブ位置にも一貫して効かせる。
 * v1.8.3: 浮き上がりの最中の文字だけ、切り出したテクスチャを小数の Y で置いて
 * ぬるぬる動かす（[LyricSubpixel]）。
 */
@Composable
internal fun SweptLyricRow(
    text: String,
    words: List<WordTiming>,
    media: MediaInfoState,
    fallbackPositionMs: Long,
    color: Color,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    minRowHeight: Dp,
    bold: Boolean,
    textAlign: TextAlign,
    /** いま表示している行の開始・終了（ミリ秒。終わりが不明なら -1）。v1.6.11 */
    lineStartMs: Long = Long.MIN_VALUE,
    lineEndMs: Long = -1L,
    maxLines: Int = LyricsMetrics.CURRENT_MAX_LINES,
    timingOffsetMs: Int = 0
) {
    // 日本語の文節を1文字ずつに割って、文字の幅の中でも滑らかに進むようにする（v1.6.3）。
    val charWords = remember(words) { WordHighlight.charLevelWords(words) }
    val spans = remember(charWords, text) { LyricSweep.spans(charWords, text) }

    // v1.6.11: フレームを進めるためだけの値。位置は毎回「時計」から計算し直す（下の [clockPositionMs]）。
    //   こうしておくと、フレームが来ない・Effectが作り直された直後でも「曲の頭（0）」の値を
    //   抱えたままにならない（実機の「暗いまま」の原因）。
    val frameTick = remember { mutableLongStateOf(0L) }
    LaunchedEffect(media.isPlaying) {
        if (!media.isPlaying) return@LaunchedEffect
        while (true) {
            withFrameNanos { frameNanos -> frameTick.longValue = frameNanos }
        }
    }

    /**
     * 描く瞬間の再生位置。
     *
     * [LyricsTiming.apply] は `media.currentPositionMs()` の値（スナップショット）を
     * そのまま使わず、時計で進めているので、250msの画面更新のあいだも滑らかに進む。
     * 一時停止中は、画面が持っている位置（250ms更新）のまま止めておく。
     */
    val clockPositionMs: () -> Long = {
        val offset = if (media.isPlaying) {
            LyricsTiming.apply(
                positionMs = media.currentPositionMs(SystemClock.elapsedRealtime()),
                offsetMs = timingOffsetMs,
                durationMs = media.durationMs
            )
        } else {
            fallbackPositionMs
        }
        LyricSweep.resolvePosition(
            liveMs = offset,
            fallbackMs = fallbackPositionMs,
            lineStartMs = lineStartMs,
            lineEndMs = lineEndMs
        )
    }

    val density = LocalDensity.current
    val liftDp = LyricLift.liftDp(fontSize.value).dp
    val liftPx = with(density) { liftDp.toPx() }
    val featherPx = with(density) { LyricSweep.FEATHER_DP.dp.toPx() }
    // v1.6.11: 行の箱を画布より左右に狭くする余白（端の文字が切れないように）。
    val gutterPx = with(density) { LyricRowFit.SIDE_GUTTER_DP.dp.toPx() }
    val dimColor = color.copy(alpha = color.alpha * WordHighlight.DIM_ALPHA)

    // v1.9.21: 2秒以上伸ばす語（ロングトーン）の文字範囲（v1.9.27から2秒）。行の高さの余白は、
    //   その行にロングトーンがあるときだけ広げる（無い行の見た目・位置は従来のまま）。
    // v1.9.23: 日本語は文節単位で判定する（「だけで」全体が対象）。
    val longTones = remember(words, charWords, spans, text) {
        LyricLongTone.spans(words, charWords, spans, text)
    }
    // v1.9.32: 行の全文字の歌唱時刻。通常の rise（1.25dp）をバネ物理で計算するのに使う。
    val charTimeline = remember(charWords, spans, text) {
        LyricLongTone.charTimeline(charWords, spans, text)
    }
    val extraLiftPx = with(density) {
        if (longTones.isEmpty()) 0f else LyricLongTone.extraLiftDp(fontSize.value).dp.toPx()
    }
    // グロー用の濃さ。文字の色（夜間減光・背景ボーカルの薄さを含む）に合わせる。
    // v1.9.26: 濃さは [LyricLongTone.GLOW_ALPHA] を基本にし、長さに応じた強さは描くときに
    //   `alpha` へ掛ける（[LyricLongTone.glowFactor]）。ぼかしも文節ごとに変わるので、
    //   組を作るとき（[longToneSegments]）に決める。
    // v2.3.14: v2.3.13 で止めたロングトーンのグローを復活（依頼「歌ってる間の光は欲しい」）。
    //   歌い終わったあとは [LyricGlowFade] でグローの強さだけを 0 へ戻す（文字色は変えない）。
    val glowColor = color.copy(alpha = color.alpha * LyricLongTone.GLOW_ALPHA)

    // 行の組み方はテーマの文字設定（フォント・字間など）を引き継ぐ（v1.6.9）。
    // v1.7.5: 高さを測る側とまったく同じ組み方にするため、作り方を [LyricRowFit] に集約した。
    val baseStyle = LocalTextStyle.current
    val style = remember(baseStyle, fontSize, lineHeight, bold, textAlign) {
        LyricRowFit.rowTextStyle(
            base = baseStyle,
            fontSize = fontSize,
            lineHeight = lineHeight,
            bold = bold,
            textAlign = textAlign
        )
    }
    val measurer: TextMeasurer = rememberTextMeasurer()

    // v2.3.14: 歌唱が終わる時刻（最終単語の有効な終了時刻。無ければ有効な lineEndMs）。
    //   両方不正なら null で、従来どおり glowKeyframe だけで消える。
    //   歌唱終了後のグロー消去（[LyricGlowFade]）にだけ使う。文字色の減光には使わない。
    val songEndMs = remember(words, lineStartMs, lineEndMs) {
        LyricGlowFade.songEndMs(words, lineStartMs, lineEndMs)
    }

    // v1.9.9: カラオケ色を進める位置（後ろへ戻さず・止まらない）。行が変わればやり直す。
    val playhead = remember { LyricPlayhead() }

    // v1.8.3: 動いている文字を「小数の Y で置けるテクスチャ」として描くためのレイヤー。
    //   `CompositingStrategy.Offscreen` で、レイヤーの中身をいったん別のテクスチャに描き、
    //   置くときに GPU のバイリニア補間で半端な Y 座標を埋めてもらう（＝階段状のガクつきが消える）。
    //   `rememberGraphicsLayer` はコンポジションでしか作れないので、使う分だけ先に作っておく。
    val smoothLayer0 = rememberGraphicsLayer()
    val smoothLayer1 = rememberGraphicsLayer()
    val smoothLayer2 = rememberGraphicsLayer()
    val smoothLayer3 = rememberGraphicsLayer()
    val smoothLayer4 = rememberGraphicsLayer()
    val smoothLayer5 = rememberGraphicsLayer()
    val smoothLayer6 = rememberGraphicsLayer()
    val smoothLayer7 = rememberGraphicsLayer()
    val smoothLayer8 = rememberGraphicsLayer()
    val smoothLayer9 = rememberGraphicsLayer()
    val smoothLayers = remember(
        smoothLayer0,
        smoothLayer1,
        smoothLayer2,
        smoothLayer3,
        smoothLayer4,
        smoothLayer5,
        smoothLayer6,
        smoothLayer7,
        smoothLayer8,
        smoothLayer9
    ) {
        listOf(
            smoothLayer0,
            smoothLayer1,
            smoothLayer2,
            smoothLayer3,
            smoothLayer4,
            smoothLayer5,
            smoothLayer6,
            smoothLayer7,
            smoothLayer8,
            smoothLayer9
        ).also { layers ->
            layers.forEach { it.compositingStrategy = CompositingStrategy.Offscreen }
        }
    }

    // v1.9.21: ロングトーンのグローを「濃さを掛けて置ける」レイヤーで置いていた。
    //   v1.9.22: グローの組を「ロングトーンの文字だけ・文字は透明・影だけ」で測るようにして、
    //   影の濃さは `drawText` の alpha で毎フレーム渡せるようになったので、レイヤーは使わない。

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = minRowHeight),
        contentAlignment = Alignment.Center
    ) {
        val canvasWidthPx = with(density) { maxWidth.roundToPx() }.coerceAtLeast(1)
        // v1.6.11: 行の箱は画布より左右 gutterPx ずつ狭く組み、画布の中央に置く。
        val widthPx = LyricRowFit.measureWidthPx(canvasWidthPx, gutterPx)
        val layout = remember(text, style, widthPx, maxLines) {
            measurer.measure(
                text = AnnotatedString(text),
                style = style,
                overflow = TextOverflow.Clip,
                softWrap = true,
                maxLines = maxLines,
                // v1.6.10: 幅を固定で渡す（`maxWidth` だけだと狭い箱になり中央揃えが効かない）。
                constraints = LyricRowFit.measureConstraints(widthPx)
            )
        }
        // 浮いた字が切れないよう、上下に浮き上がり量ぶんの余白を確保した画布に描く。
        // 中身は中央に置くので、行の見た目の位置は今までと変わらない。
        // v1.7.5: 同じ計算（[LyricRowFit.drawnHeightPx]）を行の高さの計測側でも使う。
        // v1.9.21: ロングトーンの行は、追加の持ち上がりぶんも上下に確保する。
        val topPaddingPx = liftPx + extraLiftPx
        val canvasHeight = with(density) {
            LyricRowFit.drawnHeightPx(layout.size.height.toFloat(), liftPx, extraLiftPx).toDp()
        }
        // v1.9.22: ロングトーンは「その文字だけ」で組み直したものを使う。
        //   行全体の組ではなく、トーンの文字だけの組を描くので、隣の文字の輪郭が
        //   持ち上がった組の中に入り込むことも、光の組に混ざることもない。
        // v1.9.26: グローのぼかしは文節の強さで変わるので、dp→px の変換だけ渡す
        //   （密度が変われば測り直す）。
        val toneSegments = remember(layout, longTones, text, style, glowColor, density) {
            longToneSegments(
                measurer = measurer,
                text = text,
                layout = layout,
                style = style,
                tones = longTones,
                glowColor = glowColor,
                dpToPx = { dp -> with(density) { dp.dp.toPx() } }
            )
        }
        // v2.3.9: 描くたびに使う配列と、ロングトーンの文字単位の並びを使い回す
        //   （英語歌詞のように文字数の多い行で、毎フレームの確保とリスト作りをなくす）。
        val drawScratch = remember(layout) {
            SweptDrawScratch(layout.layoutInput.text.length)
        }
        val toneCharItems = remember(longTones) {
            if (longTones.isEmpty()) emptyMap() else {
                val map = HashMap<LyricLongTone.Span, List<LyricLongTone.CharSpan>>(longTones.size)
                longTones.forEach { span -> map[span] = LyricLongTone.animationChars(span) }
                map
            }
        }
        // v2.3.9: いま動いているロングトーンの文節を詰め直す入れ物（毎フレーム新しいリストを作らない）。
        val activeToneBuffer = remember { ArrayList<LyricLongTone.Span>(2) }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(canvasHeight)
        ) {
            // フレームごとに描き直すための依存（値そのものは使わない）。
            frameTick.longValue
            // v1.9.9: 描く位置は [LyricPlayhead] が決める（ちらつき・止まりを無くす）。
            val clockMs = clockPositionMs()
            val positionMs = playhead.advance(
                lineStartMs = lineStartMs,
                lineEndMs = lineEndMs,
                liveMs = clockMs,
                fallbackMs = fallbackPositionMs,
                playing = media.isPlaying,
                nowMs = SystemClock.elapsedRealtime()
            )
            val revealed = LyricSweep.revealedChars(
                text = text,
                words = charWords,
                positionMs = positionMs,
                spans = spans
            )
            // v2.3.13: v2.3.12 の「歌唱終了後に sungColor を dimColor へ減光する」処理は
            //   依頼「全体が薄くなってるけど、追加で明るくしてる光を無くしてほしいだけ」で
            //   撤去した。v2.3.14 でも戻さない（歌い終わった歌詞も歌唱済みの色のまま残す）。
            //   v2.3.14: 歌唱終了後に消すのは **グローの強さだけ**。グローの減光は
            //   クランプされない再生位置 [clockMs] から計算する（一時停止中は進まず、
            //   シークで戻れば再び光る）。[LyricPlayhead] は行の終わりで止まるので使わない。
            // v1.9.32: いま動いているロングトーンの文節（複数可）。
            LyricLongTone.activeSpansInto(activeToneBuffer, longTones, positionMs)
            drawSweptLyric(
                layout = layout,
                revealedChars = revealed,
                sungColor = color,
                dimColor = dimColor,
                top = topPaddingPx,
                liftPx = liftPx,
                featherPx = featherPx,
                smoothLayers = smoothLayers,
                originXPx = gutterPx,
                clipRightPx = size.width - gutterPx,
                tones = activeToneBuffer,
                // v1.9.24: 文節内の各文字の開始・終了時刻から、文字ごとの進みを作る。
                positionMs = positionMs,
                longToneExtraPx = extraLiftPx,
                // v1.9.22: ロングトーンの文字だけの組（グローもこの組から描く）。
                toneSegments = toneSegments,
                // v2.3.14: 歌唱終了後にグローの強さだけを 0 へ戻すための再生位置と行の終わり。
                glowClockMs = clockMs,
                lineSongEndMs = songEndMs,
                // v1.9.32: 全文字の歌唱時刻（通常 rise のバネ物理用）。
                timeline = charTimeline,
                // v2.3.9: 配列の使い回しと、文節ごとの文字単位の並び。
                scratch = drawScratch,
                toneCharItems = toneCharItems
            )
        }
    }
}

/**
 * v2.3.14: 歌唱が終わったあとに、ロングトーンの **グローの強さ（alpha / strength）だけ** を
 * 約350ms かけて 0f へ戻すための計算（端末が無くても確かめられる純粋関数）。
 *
 * 依頼（2026-12-26「歌ってる間の光は欲しい」）:
 * v2.3.13 で止めたロングトーンのグローを歌唱中は従来どおり出し、歌い終わったあとに
 * 光だけを消す。歌詞の文字色は減光しない（v2.3.12 の sungColor→dimColor の減光は
 * v2.3.13 の撤去のまま戻さない）。
 *
 *  - その文節の歌唱の終わりは、有効な [LyricLongTone.Span.endMs]（`endMs > 0` で
 *    `startMs` 以上）。無ければ行の歌唱終了 [songEndMs]（最後の有効な単語の終了時刻、
 *    無ければ有効な lineEndMs）を使う。
 *  - どちらも不明・不正なら null を返し、減光しない（従来どおり glowKeyframe だけで消える）。
 *  - [fadeFraction] は再生位置だけから決まるので、一時停止中は進まず、シークで
 *    終わりより前へ戻れば 0（＝再び光る）に戻る。
 *  - グローは [LyricLongTone.glowKeyframe] が文節の終わり（spanEnvelopeDurationMs。
 *    最大でホールド＋応答×2 の数秒後）まで続くため、それを待たずに歌唱終了から
 *    350ms で 0 にするのがこの計算の役目。
 */
internal object LyricGlowFade {

    /** 歌唱が終わってからグローを消しきるまでの時間（ms）。 */
    const val AFTER_END_MS = 350L

    /**
     * 行の歌唱が終わる時刻（ms）。最後の単語から順に見て、最初に見つかった有効な終了時刻を
     * 使う。単語の終了時刻がどれも有効でなければ、有効な [lineEndMs] を使う。
     * どちらも無効なら null。
     *
     * 有効な単語の終了時刻：`endMs > 0` で、`startMs` より前になっていないもの。
     * 有効な行の終わり：`lineEndMs > 0` で、行の始まり [lineStartMs] より後にあるもの
     * （[lineStartMs] が不明な [Long.MIN_VALUE] などのときは正の値なら有効）。
     */
    fun songEndMs(words: List<WordTiming>, lineStartMs: Long, lineEndMs: Long): Long? {
        for (i in words.indices.reversed()) {
            val word = words[i]
            if (word.endMs > 0L && word.endMs >= word.startMs) return word.endMs
        }
        if (lineEndMs > 0L && lineEndMs > lineStartMs) return lineEndMs
        return null
    }

    /**
     * 文節 [span] のグローを消し始める時刻（ms）。
     *
     * その文節自身に有効な終了時刻（`endMs > 0` かつ `endMs >= startMs`）があればそれ。
     * 無ければ行の歌唱終了 [lineSongEndMs]（無ければ null で減光しない）。
     */
    fun spanEndMs(span: LyricLongTone.Span, lineSongEndMs: Long?): Long? {
        if (span.endMs > 0L && span.endMs >= span.startMs) return span.endMs
        return lineSongEndMs
    }

    /**
     * 再生位置 [positionMs] のときの減光の進み（0f = 光ったまま、1f = 完全に消えた）。
     *
     * [songEndMs] 以前は 0f。そこから [AFTER_END_MS] かけて 0f→1f へ
     * 両端がなだらかなカーブ（smoothstep）で進み、それ以降は 1f のまま。
     * 位置が不明（[Long.MIN_VALUE]）のときは 0f（減光しない）。
     */
    fun fadeFraction(positionMs: Long, songEndMs: Long?): Float {
        if (songEndMs == null || positionMs == Long.MIN_VALUE) return 0f
        val elapsed = positionMs - songEndMs
        if (elapsed <= 0L) return 0f
        val t = (elapsed.toFloat() / AFTER_END_MS.toFloat()).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /**
     * グローの強さに掛ける倍率（1f = 減光なし、0f = 完全に消えた）。
     * [fadeFraction] の逆で、[LyricLongTone.charRises] の `glowScale` に渡す。
     */
    fun glowScale(positionMs: Long, songEndMs: Long?): Float =
        (1f - fadeFraction(positionMs, songEndMs)).coerceIn(0f, 1f)
}

/**
 * 行のテキストを、歌った位置の色グラデーションと、文字ごとの浮き上がりで描く（v1.6.9、v1.6.11）。
 *
 * 1本のレイアウトをそのまま使い、文字の範囲ごとに横をクリップして描く。
 * 同じ浮き上がり量が続くあいだは1回にまとめるので、1行あたり数回の描画で済む。
 *
 * v1.6.11: 行の箱（[layout]）は画布より左右 [originXPx] ずつ狭いので、画布の中央に置いて描く。
 * クリップの右端は行の箱の右端（画布の幅から [originXPx] を引いた位置）までとする。
 *
 * v1.8.3: 浮き上がりの**最中**のまとまりだけ、横に切り出した小さなテクスチャ
 * （[smoothLayers]）を小数の Y で置く（[LyricSubpixel]）。ほかのまとまり（上がりきった所・
 * まだの所）は従来どおりのテキスト描画なので、文字のくっきりさは変わらない。
 *
 * v1.9.21: ロングトーン（2秒以上伸ばす語、v1.9.27から2秒）の文字だけ、通常の浮き上がりに
 * [longToneExtraPx] ぶんを足し、後ろにグロー（[drawLongToneGlow]）を置く。
 * 帯はその行だけ追加の持ち上がりぶん上へ広げ、行は下から上へ描いて、広げた分に入る
 * 1つ上の行の下端を上の行の描画で上書きする。
 *
 * v1.9.24: 追加の持ち上がりは文節で1つではなく、**文字ごとの進み**（[LyricLongTone.charRises]）
 * で決める。先頭の文字から順に時間差で上がる。
 * v1.9.27: 戻りも字ごとではなく、文節の終わり手前で全員がいっしょに戻る。
 * グローも同じ進みで字ごとに置く（いま持ち上がっている字だけが光る）。
 *
 * v1.9.26: 進みに長さの強さ（[LyricLongTone.Span.intensity]）を掛け、持ち上がりと
 * グローの濃さ・ぼかしにも同じように掛ける。
 *
 * v1.9.27: **拡大（scale）を撤去**した。和文のメトリクスで字の輪郭が左右に膨らみ、行の
 * 中央寄せと合わさって「左にずれて」見えていた（実機の依頼）。上下（Y方向）の持ち上がりと
 * グローだけにして、横方向には一切動かさない（隣の字への食い込みも無くなる）。
 * あわせて、小数Y描画（[LyricSubpixel]）を **2行目以降でも使う**ようにした。
 *
 * v1.9.28: ロングトーンの文節の文字は、通常の小浮き（`liftPx * run.rise`）を先に乗せず、
 * [LyricLongTone.charPhaseAt] の1本のカーブ（[LyricLongTone.RunPiece.raisePx]）だけで
 * 構えの高さ → 頂点 → 歌い終わった文字の高さへ動く。グローも同じ
 * [LyricLongTone.CharRise.raisePx] を使うので、文字とグローの高さが完全に一致する。
 *
 * v1.9.29: 構え（歌い出し250ms前から全体が `liftPx * 0.7` へ）→ 各文字が自分の
 * `WordTiming.startMs` から400msで頂点へ → 余韻 → 最後450msで着地。
 *
 * v1.9.31: 構えを廃止し、各文字は自分の歌唱開始時刻から直接上昇する（日本語・英語とも
 * 1文字単位）。下降も文節全体ではなく、各文字自身の歌唱終了時刻から順に行う。
 * グローは 1文字ずつ組んだ [LongToneSegment.charGlows] をその文字の raisePx で描き、
 * 発光（[LyricLongTone.CharRise.envelope]）と同じ進行度で強まり・弱まる。
 *
 * v1.9.33: **ロングトーン部分の文字本体も親の [layout] で描く**ように統一した。
 * v1.9.22〜v1.9.32 はロングトーンの文字だけを切り出した組（ローカル座標 0..segWidth）に
 * 置いて描いていたため、[lyricSweepBrush] のグラデーション座標がその局部座標に合わせて
 * 解釈され、`revealX` が幅を超えて文節全体がいきなり `sungColor`（真っ白）で塗られていた
 * （実機「一気に光らせるところが白くなってて、その部分だけカラオケ方式になってない」）。
 * 親の [layout] なら通常文字と100%同じ座標系・カーニングなので、カラオケワイプが
 * 文節の中もそのまま一致して進む。描く範囲は従来どおり文字（run）ごとの横クリップ
 * [LyricRowFit.clipBounds] で絞る。
 */
internal fun DrawScope.drawSweptLyric(
    layout: TextLayoutResult,
    revealedChars: Float,
    sungColor: Color,
    dimColor: Color,
    top: Float,
    liftPx: Float,
    featherPx: Float,
    smoothLayers: List<GraphicsLayer> = emptyList(),
    originXPx: Float = 0f,
    clipRightPx: Float = layout.size.width.toFloat(),
    // v1.9.32: いま動いているロングトーンの文節（複数可）
    tones: List<LyricLongTone.Span> = emptyList(),
    // v1.9.24: ロングトーンの文字ごとの進みを作るための再生位置（歌詞の調整済み）。
    positionMs: Long = Long.MIN_VALUE,
    longToneExtraPx: Float = 0f,
    // v1.9.22: ロングトーンの文字だけを組んだもの（持ち上げ描画もグローもこれを描く）
    toneSegments: List<LongToneSegment> = emptyList(),
    // v2.3.14: 歌唱終了後にグローの強さだけを 0 へ戻すための、クランプされない再生位置と
    //   行の歌唱終了時刻（無ければ null）。渡されないとき（テストなど）は減光しない。
    glowClockMs: Long = Long.MIN_VALUE,
    lineSongEndMs: Long? = null,
    // v1.9.32: 行の全文字の歌唱時刻（通常 rise のバネ物理用）
    timeline: LyricLongTone.CharTimeline? = null,
    // v2.3.9: フレームごとに使う配列の使い回し（呼び側の [SweptLyricRow] が1行ぶん用意する）。
    //   渡されないとき（テストなどで直接呼ぶとき）は、この呼び出しの中だけで作る。
    scratch: SweptDrawScratch? = null,
    // v2.3.9: ロングトーンの文節ごとの文字単位の並び（[LyricLongTone.animationChars] の結果を
    //   呼び側で1回だけ作って覚えておいたもの）。無い文節はここで作る。
    toneCharItems: Map<LyricLongTone.Span, List<LyricLongTone.CharSpan>> = emptyMap()
) {
    if (layout.lineCount == 0) return
    val multiLine = layout.lineCount > 1
    val clipRight = clipRightPx.coerceAtLeast(originXPx + 1f)
    val textLength = layout.layoutInput.text.length
    if (textLength <= 0) return
    var smoothIndex = 0

    // v2.3.9: 描くたびに確保していた配列（行の文字数ぶんの FloatArray / BooleanArray と
    //   まとまりの配列）を使い回す。英語歌詞のように文字数が多く2〜3行に折り返す行では、
    //   この確保と GC が毎フレーム積み重なってカクつきの原因になっていた。
    val sc = if (scratch != null && scratch.capacity >= textLength) scratch else SweptDrawScratch(textLength)
    val raiseArr = sc.raiseArr
    val movingArr = sc.movingArr

    // v1.9.32: いま動いているロングトーンの文節ごとに、文字ごとのバネの盛り上がり・
    //   追加の持ち上がり・グローを計算する。重なっている文節は全部合成する。
    // v2.3.8: ロングトーンが 1 つも無いフレーム（普通の歌のほとんど）では配列を触らない。
    val hasTones = tones.isNotEmpty()
    val toneRisesList = if (!hasTones) {
        emptyList()
    } else {
        tones.map { span ->
            // v2.3.14: その文節を歌い終わって約350ms で、グローの強さだけを 0 へ戻す。
            val glowScale = LyricGlowFade.glowScale(
                positionMs = glowClockMs,
                songEndMs = LyricGlowFade.spanEndMs(span, lineSongEndMs)
            )
            span to LyricLongTone.charRises(
                span = span,
                positionMs = positionMs,
                liftPx = liftPx,
                extraPx = longToneExtraPx,
                revealedChars = revealedChars,
                items = toneCharItems[span] ?: LyricLongTone.animationChars(span),
                glowScale = glowScale
            )
        }
    }
    val extraArr = sc.toneExtraArr
    val toneMovingArr = sc.toneMovingArr
    if (hasTones) {
        // 前のフレームの値が残らないように、使う範囲だけ0に戻す（確保はしない）。
        java.util.Arrays.fill(extraArr, 0, textLength, 0f)
        java.util.Arrays.fill(toneMovingArr, 0, textLength, false)
        toneRisesList.forEach { (_, rises) ->
            rises.forEach { rise ->
                val first = rise.chars.first.coerceIn(0, textLength - 1)
                val last = rise.chars.last.coerceIn(0, textLength - 1)
                for (i in first..last) {
                    if (rise.extraPx > extraArr[i]) extraArr[i] = rise.extraPx
                    if (rise.moving) toneMovingArr[i] = true
                }
            }
        }
    }

    // v1.9.21: 行は **下から上へ** 描く。
    //   ロングトーンの行は、帯（別の行と重ならないよう切る範囲）を追加の持ち上がりぶん
    //   上へ広げる。広げた分には1つ上の行の下端（ディセンダ）が入るので、上の行を後に
    //   描いて上書きする（上の行の色が正しいまま残る）。
    for (line in layout.lineCount - 1 downTo 0) {
        val lineStart = layout.getLineStart(line)
        val lineEnd = layout.getLineEnd(line, visibleEnd = false)
        if (lineEnd <= lineStart) continue
        val lineLeft = layout.getLineLeft(line)
        val lineRight = layout.getLineRight(line)
        val revealX = LyricSweep.revealX(layout, revealedChars, line)
        val feather = min(featherPx, (lineRight - lineLeft).coerceAtLeast(1f))
        // v1.9.10: 色はキャンバス座標のまま塗る（切り出したテクスチャの中でも同じ座標で塗れる）。
        val brush = lyricSweepBrush(
            x = revealX,
            featherPx = feather,
            sungColor = sungColor,
            dimColor = dimColor
        )
        val lineTop = top + layout.getLineTop(line)
        val lineBottom = top + layout.getLineBottom(line)
        var lineExtraMax = 0f
        if (hasTones) {
            for (i in lineStart until minOf(lineEnd, textLength)) {
                if (extraArr[i] > lineExtraMax) lineExtraMax = extraArr[i]
            }
        }
        // 複数行のときは、描いている行の外へ文字が出ないよう上下を切る。
        // 浮いた字の頭が切れないよう、上は浮き上がり量ぶん広げる。
        val bandTop = if (multiLine) lineTop - liftPx - lineExtraMax else 0f
        val bandBottom = if (multiLine) lineBottom else size.height
        // 画布全体で切ってから、行の箱を中央（＝画布の左右 [originXPx] の内側）に置く。
        translate(left = originXPx) {
            // v1.9.21: グローは文字より先（後ろ）に、1回だけ薄く置く。
            // v1.9.32: 本家のキーフレーム（0%→0, 15%→0.8, 30%→1, 60%→0.3, 100%→0）で
            //   光って自然に消える。文字ごとの組を、その文字の高さで描く。
            // v2.3.9: 行ごとのフィルタ結果（リスト）を作らず、文節ごとにその行のグロー組を
            //   直接さがす（ロングトーンが無いフレームでは何もしない）。
            if (hasTones && toneSegments.isNotEmpty()) {
                toneRisesList.forEach { (span, rises) ->
                    var anyGlow = false
                    for (i in rises.indices) {
                        if (rises[i].glow > 0f) {
                            anyGlow = true
                            break
                        }
                    }
                    if (!anyGlow) return@forEach
                    val segment = toneSegments.firstOrNull { seg ->
                        seg.line == line && seg.startChar >= span.startChar && seg.endChar <= span.endChar
                    }
                    if (segment != null) {
                        drawLongToneGlow(
                            segment = segment,
                            rises = rises,
                            topPadding = top,
                            bandTop = bandTop,
                            bandBottom = bandBottom,
                            clipLeft = 0f,
                            clipRight = clipRight
                        )
                    }
                }
            }
            clipRect(left = 0f, top = bandTop, right = clipRight, bottom = bandBottom) {
                // v1.9.32: 文字ごとに、通常 rise（バネ物理）+ ロングトーンの追加リフトを合成し、
                //   高さ・移動中か・使う組が同じ隣り合う文字は1つのまとまりにまとめて描く。
                // v2.3.9: 配列は使い回し（[SweptDrawScratch]）。ほぼ上がりきった文字は 1 に丸めて
                //   静止した文字と同じまとまりにし、動いている文字は近い高さどうしを1まとまりに
                //   まとめて、テクスチャ（小数Y）の枚数と描画回数を減らす。
                for (charIndex in lineStart until minOf(lineEnd, textLength)) {
                    val normalProgress = if (timeline != null && timeline.hasTiming) {
                        timeline.normalProgress(charIndex, positionMs)
                    } else {
                        LyricRise.riseFraction(charIndex, revealedChars)
                    }
                    val settled = LyricRise.settleProgress(normalProgress)
                    val extra = if (hasTones) extraArr[charIndex] else 0f
                    raiseArr[charIndex] = liftPx * settled + extra
                    movingArr[charIndex] = LyricRise.isMovingProgress(normalProgress) ||
                        (hasTones && toneMovingArr[charIndex])
                }
                SweptRunGrouping.build(
                    raiseArr = raiseArr,
                    movingArr = movingArr,
                    from = lineStart,
                    to = minOf(lineEnd, textLength),
                    out = sc.runs
                )
                val runs = sc.runs
                for (r in 0 until runs.count) {
                    val runStart = runs.start[r]
                    val runEnd = runs.end[r]
                    val raisePx = runs.raise[r]
                    val moving = runs.moving[r]
                    // v1.6.10: 行頭・行末は箱の端まで広げて切り、端の文字が欠けないようにする。
                    val bounds = LyricRowFit.clipBounds(
                        runStart = runStart,
                        runEnd = runEnd,
                        lineStart = lineStart,
                        lineEnd = lineEnd,
                        runLeftPx = charX(layout, runStart, line, lineLeft, lineRight),
                        runRightPx = charX(layout, runEnd, line, lineLeft, lineRight),
                        canvasWidthPx = clipRight
                    )
                    if (bounds.isEmpty) continue
                    val cellLeft = bounds.left.coerceAtLeast(0f)
                    val cellRight = bounds.right.coerceAtMost(clipRight)
                    if (cellRight > cellLeft) {
                        clipRect(left = cellLeft, top = bandTop, right = cellRight, bottom = bandBottom) {
                            // v1.8.3: 動いている最中のまとまりは、テクスチャを小数の Y で置く。
                            // v1.9.27: 2行目以降でも使う。
                            // v1.9.32: 通常 rise もロングトーンもバネ物理で動くので、
                            //   動いているあいだは小数Yのテクスチャ経由で滑らかに置く。
                            // v1.9.33: ロングトーンの文字も**親の [layout] のまま**描く。
                            //   切り出した文節の組（ローカル座標）だと lyricSweepBrush の座標が
                            //   ズレて、その文節全体が真っ白（sungColor）になっていた。親の組なら
                            //   通常文字と同じ座標系でカラオケワイプが一致する。
                            val layer = if (moving) {
                                val candidate = smoothLayers.getOrNull(smoothIndex++)
                                val recorded = candidate != null && drawSmoothRun(
                                    layer = candidate,
                                    layout = layout,
                                    brush = brush,
                                    leftPx = cellLeft,
                                    rightPx = cellRight,
                                    textOriginX = 0f,
                                    textTopY = top,
                                    bandTopPx = bandTop,
                                    bandBottomPx = bandBottom
                                )
                                if (recorded) candidate else null
                            } else {
                                null
                            }
                            if (layer != null) {
                                translate(
                                    left = cellLeft,
                                    // v1.9.9: 帯を切り出したテクスチャは、その帯の位置へ戻して置く。
                                    top = LyricSubpixel.layerTopPx(bandTop, raisePx)
                                ) {
                                    drawLayer(layer)
                                }
                            } else {
                                drawText(
                                    textLayoutResult = layout,
                                    brush = brush,
                                    topLeft = Offset(0f, top - raisePx),
                                    // v1.7.6: 濃さを**毎回はっきり渡す**（NaN のままにしない）。
                                    alpha = 1f
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * v2.3.9: カラオケ描画（[drawSweptLyric]）がフレームごとに使う配列の使い回し。
 *
 * 以前は、1フレーム＝1視覚行ごとに `FloatArray(count)` と `BooleanArray(count)` を確保して
 * いた。日本語の短い行では目立たないが、英語歌詞のように文字数が多く2〜3行に折り返す行では、
 * 毎フレーム数十個の配列を捨てることになり、GC によるカクつきの原因になっていた。
 * 行の文字列ごとに1個作って、描くたびに中身だけ書き換える。
 *
 * [capacity] は行の文字列の UTF-16 長。ロングトーンの配列（[toneExtraArr]・[toneMovingArr]）は
 * ロングトーンのあるフレームでだけ読み書きする。
 */
internal class SweptDrawScratch(val capacity: Int) {
    val raiseArr = FloatArray(capacity.coerceAtLeast(1))
    val movingArr = BooleanArray(capacity.coerceAtLeast(1))
    val toneExtraArr = FloatArray(capacity.coerceAtLeast(1))
    val toneMovingArr = BooleanArray(capacity.coerceAtLeast(1))
    val runs = SweptRunBuffer(capacity.coerceAtLeast(1))
}

/** v2.3.9: 描くまとまり（[SweptRunGrouping.build] の結果）を入れる使い回しの入れ物。 */
internal class SweptRunBuffer(capacity: Int) {
    val start = IntArray(capacity)
    val end = IntArray(capacity)
    val raise = FloatArray(capacity)
    val moving = BooleanArray(capacity)
    var count: Int = 0
}

/**
 * v2.3.9: 文字ごとの持ち上がり量 [raiseArr] と「動いている最中か」[movingArr] から、
 * 実際に描くまとまりにグループ化する（純粋な計算・端末なしでテストできる）。
 *
 * - 動いていない文字（上の例では「上がりきった文字」と「まだ歌っていない文字」）は、
 *   高さが完全に同じ隣り合う文字をまとめて1回で描く。
 * - 動いている文字は、隣り合う文字どうしの高さの幅が [MERGE_SPAN_PX] 以内なら1まとまりに
 *   まとめ、そのまとまりの平均の高さで描く。1文字の位置の誤差は最大で半分の
 *   [MERGE_SPAN_PX] / 2（0.175px）で、15sp の文字では目に見えない。そのかわり、
 *   英語歌詞の速い行でも小数Y用のテクスチャ（[LyricSubpixel.MAX_LAYERS] 枚）と
 *   描画回数が 2〜3分の1になり、はみ出した文字が1文字ずつ直接描かれることも減る。
 */
internal object SweptRunGrouping {

    /** 動いている文字を1まとまりにまとめてよい、高さの幅の上限（px）。 */
    const val MERGE_SPAN_PX = 0.35f

    /** [from]..[to]（後ろは含まない）の文字をまとまりへ区切り、[out] に詰める。 */
    fun build(
        raiseArr: FloatArray,
        movingArr: BooleanArray,
        from: Int,
        to: Int,
        out: SweptRunBuffer
    ) {
        out.count = 0
        var k = from
        while (k < to) {
            val isMoving = movingArr[k]
            var endK = k + 1
            var raisePx = raiseArr[k]
            if (!isMoving) {
                val base = raiseArr[k]
                while (endK < to && !movingArr[endK] && raiseArr[endK] == base) endK++
            } else {
                var minRaise = raiseArr[k]
                var maxRaise = raiseArr[k]
                var sum = raiseArr[k]
                while (endK < to && movingArr[endK]) {
                    val r = raiseArr[endK]
                    val lo = if (r < minRaise) r else minRaise
                    val hi = if (r > maxRaise) r else maxRaise
                    if (hi - lo > MERGE_SPAN_PX) break
                    minRaise = lo
                    maxRaise = hi
                    sum += r
                    endK++
                }
                raisePx = sum / (endK - k)
            }
            if (out.count <= out.start.size - 1) {
                val index = out.count
                out.start[index] = k
                out.end[index] = endK
                out.raise[index] = raisePx
                out.moving[index] = isMoving
                out.count = index + 1
            } else {
                // 容量を超えることはない（1文字につき最大1まとまり）が、念のため蓄積をやめる。
                break
            }
            k = endK
        }
    }
}

/**
 * v1.9.22: ロングトーンの文字に、柔らかい光（グロー）を後ろから当てる（v1.9.32 で本家の
 * キーフレームに更新）。
 *
 * 描くのは [segment] の [LongToneSegment.charGlows]（**その文字だけ**を、文字は透明・
 * `Shadow` のぼかしだけの組にしたもの。v1.9.31）。なので、ほかの文字・ほかの語は
 * そもそも描かれない。文字ごとに別の組なので、隣の文字が別の高さで動いていても
 * 光が隣へ漏れない。
 *
 *  - 濃さは `drawText` の `alpha` に、その文字のグローの強さ [LyricLongTone.CharRise.glow]
 *    （`glowStrength × glowKeyframe`、0f..1f）を渡す。影の色に [LyricLongTone.GLOW_ALPHA]
 *    （0.38）が入っているので、実際の濃さは最大 0.38（本家 `glowMax`）になる。文字本体は
 *    透明なので、文字が二重にギラつかない。
 *  - 切るのは行の帯の上下と画布の左右だけ。上はぼかしの広がり分だけ広げて切る
 *    （ちょうどで切ると光が直線に切れて見える）。ぼかしは文節ごとに [LongToneSegment] が
 *    持っている。
 *  - 高さ（raisePx）は [LyricLongTone.CharRise.raisePx] をそのまま使う。文字側と
 *    **同じ [LyricLongTone.charRises] が作った同じ値**なので、グローと文字が1px もズレない。
 */
internal fun DrawScope.drawLongToneGlow(
    segment: LongToneSegment,
    rises: List<LyricLongTone.CharRise>,
    topPadding: Float,
    bandTop: Float,
    bandBottom: Float,
    clipLeft: Float,
    clipRight: Float
) {
    if (segment.charGlows.isEmpty()) return
    // 切る余白は、この文節のぼかしの広がり（[LongToneSegment.glowMarginPx]）に合わせる。
    val margin = if (segment.glowMarginPx.isFinite() && segment.glowMarginPx > 0f) {
        segment.glowMarginPx
    } else {
        0f
    }
    val top = (bandTop - margin).coerceAtLeast(0f)
    for (rise in rises) {
        // v1.9.32: グローの強さは本家キーフレーム（glowStrength × keyframe）の 0f..1f。
        val alpha = LyricLongTone.glowFactor(rise.glow)
        if (alpha <= 0f) continue
        val start = maxOf(rise.chars.first, segment.startChar)
        val end = minOf(rise.chars.last + 1, segment.endChar)
        if (end <= start) continue
        // 持ち上がりは文字側と同じ [CharRise.raisePx] をそのまま使う（1px もズレない）。
        val raisePx = rise.raisePx
        // このまとまりに入る文字の「その文字だけのグローの組」を、その文字の位置と高さで描く。
        for (glow in segment.charGlows) {
            if (glow.endChar <= start || glow.startChar >= end) continue
            val left = (glow.originXPx - margin).coerceAtLeast(clipLeft)
            val right = (glow.rightXPx + margin).coerceAtMost(clipRight)
            if (right <= left) continue
            clipRect(
                left = left,
                top = top,
                right = right,
                bottom = bandBottom
            ) {
                drawText(
                    textLayoutResult = glow.layout,
                    // 文字本体は透明（影の組の色も透明）。影（ぼかし）だけが白く光る。
                    color = Color.Transparent,
                    topLeft = Offset(
                        glow.originXPx - glow.layout.getLineLeft(0),
                        topPadding + glow.topOffsetY - raisePx
                    ),
                    // v1.7.6: 濃さは毎回はっきり渡す（前の描画の濃さを引き継がない）。
                    alpha = alpha
                )
            }
        }
    }
}

/**
 * v1.8.3: 浮き上がり中のまとまり [leftPx]〜[rightPx] を、その幅だけのテクスチャに描く。
 *
 * テクスチャの中では座標を [leftPx] だけ左へ、[bandTopPx] だけ上へずらす（切り出し）。そこに
 * テキストを普通に描いておき、あとは呼び側で `translate(top = -lift * rise)` して置くだけ。
 * 置くときに GPU が半端な Y 座標をバイリニアで補間するので、1px ずつ飛ばない。
 * 色（グラデーション）は [brush] を **キャンバス座標のまま** 渡す（v1.9.10）。
 *
 * v1.9.7: 切り出す縦の範囲を [bandTopPx]〜[bandBottomPx]（＝描いている行の帯）に限った。
 * 以前はキャンバス全体の高さで切り出していたので、2行に折り返した行では別の行の文字も
 * テクスチャの中に入り、浮き上がり中だけ別の行が少しずれて2重に見えることがあった。
 * 帯の外は `clipRect` で切るので、行の上の文字（アセンダ）も下の文字（ディセンダ）も混ざらない。
 *
 * v1.9.27: 2行目以降でも使うようになったので、レイヤーの中の切る高さを帯の高さ
 * [bandHeight] ちょうどにした（以前は `ceil` で 1px 広く取っていたので、小数の帯では
 * 次の行の頭が1px だけ入る可能性があった）。置く位置は `bandTop - raisePx` で、
 * 直接描くときの `textTopY - raisePx` と一致する。
 *
 * v1.9.10（色付けの虫食いを直した）: `drawText` にブラシを渡すと、グラデーションは
 * **キャンバス座標**で作られる（中の `translate` では動かない）。v1.9.7〜v1.9.9 は
 * 「切り出した分だけ色も戻す」と考えて `revealX - leftPx` を渡していたため、この
 * テクスチャで描く数文字だけ色が **leftPx ぶん左** にずれていた。その結果、いま歌っている
 * 文字（境界）が薄いまま取り残され、その手前は白・直後の文字はフェザーで半白になり、
 * 「白と白に挟まれた薄い文字」＝虫食いが見えていた（実機の動画と Robolectric の画素で確認）。
 * いまは [brush] をそのまま渡すので、テクスチャ経路と直接描画の色が完全に一致する。
 *
 * @return テクスチャを描けたら true（大きさが 0 のときは false を返し、呼び側が
 *   従来のテキスト描画に戻す。古いテクスチャをそのまま置いてしまわないため）
 */
internal fun DrawScope.drawSmoothRun(
    layer: GraphicsLayer,
    layout: TextLayoutResult,
    brush: Brush,
    leftPx: Float,
    rightPx: Float,
    textOriginX: Float,
    textTopY: Float,
    bandTopPx: Float,
    bandBottomPx: Float
): Boolean {
    val bandHeight = LyricSubpixel.bandHeight(bandTopPx, bandBottomPx) ?: return false
    val layerSize = LyricSubpixel.layerSize(leftPx, rightPx, bandHeight) ?: return false
    layer.record(size = layerSize) {
        // レイヤーの大きさがそのまま切り出しの枠になるので、中では
        // 座標を帯の左上（[leftPx], [bandTopPx]）ぶんだけ戻して描くだけでよい（v1.9.9）。
        // v1.9.22: レイヤーの大きさの外は `record` だけでは切られず、そのまま描かれて
        //   しまうので、必ずレイヤーの大きさで切る（v1.9.21 の「光が文全体にかかる」原因）。
        clipRect(
            left = 0f,
            top = 0f,
            right = layerSize.width.toFloat(),
            // v1.9.27: 高さは帯の高さちょうど（`ceil` で広げた分には何も描かない）。
            bottom = bandHeight
        ) {
            translate(left = -leftPx, top = -bandTopPx) {
                drawText(
                    textLayoutResult = layout,
                    brush = brush,
                    topLeft = Offset(textOriginX, textTopY),
                    alpha = 1f
                )
            }
        }
    }
    return true
}

/**
 * 行 [line] の文字 [charIndex] の左端（px）。行末を指す添字は行の右端にする。
 * 行の外へはみ出さないように収める。
 */
internal fun charX(
    layout: TextLayoutResult,
    charIndex: Int,
    line: Int,
    lineLeft: Float,
    lineRight: Float
): Float {
    if (charIndex <= layout.getLineStart(line)) return lineLeft
    if (charIndex >= layout.getLineEnd(line, visibleEnd = false)) return lineRight
    return layout
        .getHorizontalPosition(charIndex, usePrimaryDirection = true)
        .coerceIn(lineLeft, lineRight)
}
