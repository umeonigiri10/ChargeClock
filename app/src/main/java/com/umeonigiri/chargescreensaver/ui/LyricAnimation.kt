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
import androidx.compose.ui.layout.layout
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
 * 歌詞を「1本の文字列」として置き、歌った部分だけを左から右へ連続的に白くする（v1.6.6）。
 *
 * v1.6.0〜v1.6.5 は単語（日本語は1文字）ごとに別々の `Text` を並べていたため、
 * 単語の境目でカーニングや折り返しが分断され、色の変わり目も文字の箱ごとに
 * パキッと切れて見えていた。v1.6.6 以降は BitChord の `SweptLyricLine` と同じ考え方で、
 * 行を1本のテキストとして組み、歌った位置までの色を連続的に変える。
 *
 * 位置は「行の何文字目（小数）」の連続値 [LyricSweep.revealedChars] で持つので、
 * 文字と文字のあいだも段差なく進む（Apple Music の歌詞と同じ動き）。
 *
 * v1.6.9: 浮き上がりを「文字ごとに連続して上がる」描き方に変えた（[LyricRise]）。
 * 色は1本のテキストを横方向のグラデーション（[Brush]）で塗るので、境目は 30dp の
 * フェザーのまま滑らか。位置だけを文字ごとに `0f..-liftPx` のあいだで動かすので、
 * 「薄い文字が消えて白い文字が別の高さで現れる」2段の切り替えにならず、
 * 歌った文字がそのまま持ち上がる。
 */
internal object LyricSweep {

    /** 歌った部分と未唱の部分をつなぐフェザーの幅（dp）。v1.6.6 */
    const val FEATHER_DP = 30f

    /**
     * 単語の並びを、表示する行の文字列 [text] の文字範囲へ対応付ける。
     *
     * [text] は `WordHighlight.joinedText(words)`（＝パーサーが作る行の本文）と同じ並びなので、
     * 各単語は前の単語の直後から始まる。見つからない単語（末尾の空白だけ、など）は
     * 空の範囲にして、その位置で止まるようにする（表示が飛ばない）。
     */
    fun spans(words: List<WordTiming>, text: String): List<IntRange> {
        if (words.isEmpty() || text.isEmpty()) return emptyList()
        val spans = ArrayList<IntRange>(words.size)
        var cursor = 0
        words.forEach { word ->
            // そのままの文字列で見つからなければ、前後の空白を落として探し直す
            // （行の本文は前後の空白を落としているため）。
            var needle = word.text
            var found = if (needle.isEmpty()) -1 else text.indexOf(needle, cursor)
            if (found < 0) {
                needle = word.text.trim()
                found = if (needle.isEmpty()) -1 else text.indexOf(needle, cursor)
            }
            if (found < 0) {
                spans += cursor until cursor
            } else {
                val end = (found + needle.length).coerceAtMost(text.length)
                spans += found until end
                cursor = end
            }
        }
        return spans
    }

    /**
     * 再生位置 [positionMs] のとき、行 [text] の何文字目まで歌ったか（0f..text.length）。
     *
     * - 1文字目より前は 0f。
     * - 歌っている単語のあいだは、その単語の文字範囲 [startChar]..[endChar] を一定速度で進む
     *   （日本語の文節「明るく」も、3文字を均等に塗り進めるので境目が出ない）。
     * - 単語と単語の隙間（英語の語間など）は、直前の単語の終わりで止まる。
     *   次の単語はその位置から始まるので、隙間が明けても段差はない。
     * - 最後の単語を歌い終わったら行末（text.length）。
     */
    fun revealedChars(
        text: String,
        words: List<WordTiming>,
        positionMs: Long,
        spans: List<IntRange> = spans(words, text)
    ): Float {
        if (text.isEmpty() || words.isEmpty() || spans.size != words.size) return 0f
        val index = lastStartedIndex(words, positionMs)
        if (index < 0) return 0f
        val word = words[index]
        val span = spans[index]
        val length = text.length
        val startChar = span.first.coerceIn(0, length).toFloat()
        val endChar = (span.last + 1).coerceIn(0, length).toFloat().coerceAtLeast(startChar)
        if (positionMs >= word.endMs) return endChar
        val duration = word.endMs - word.startMs
        if (duration <= 0L) return endChar
        val progress = ((positionMs - word.startMs).toFloat() / duration).coerceIn(0f, 1f)
        return startChar + (endChar - startChar) * progress
    }

    /**
     * 開始時刻が [positionMs] 以前である最後の単語の添字（無ければ -1）。
     *
     * v2.3.18: 二分探索は `startMs` が昇順に並んでいることを前提とする。
     * 提供元データの異常等で逆転していた場合は、黙って誤った単語を返さず線形探索へフォールバックする。
     */
    private fun lastStartedIndex(words: List<WordTiming>, positionMs: Long): Int {
        for (i in 1 until words.size) {
            if (words[i].startMs < words[i - 1].startMs) {
                var answer = -1
                for (j in words.indices) {
                    if (words[j].startMs <= positionMs) answer = j
                }
                return answer
            }
        }
        var low = 0
        var high = words.size - 1
        var answer = -1
        while (low <= high) {
            val mid = (low + high) ushr 1
            if (words[mid].startMs <= positionMs) {
                answer = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return answer
    }

    /**
     * 描画に使う再生位置を決める（v1.6.11）。
     *
     * 依頼：「謎に暗いままな時があるからコードを確認して」。
     * 実機のスクショでは、`2:38`（`L20` の 2:32.647〜2:41.425 の中）を再生しているのに、
     * 表示している行が1行目も2行目も未唱の暗い色（alpha 0.32）になっていた。
     * 暗い色は [revealedChars] が 0 を返したとき（＝その行の1文字目より前の位置）にだけ出るので、
     * 描いた瞬間の位置が行の外（0 付近）になっていたことになる。
     *
     * 60fpsのライブ位置（`livePositionMs`）は、曲の切り替え・再開・シークのたびに作り直すが、
     * 作り直した直後やフレームが来ない場面では「曲の頭」の値を抱えたままになることがある。
     * そこで、ライブ位置が **いま表示している行の範囲の外** に出たら、
     * 画面が持っている再生位置 [fallbackMs]（250ms更新で、行の切り替えにも使っている値）を使う。
     * 行の切り替えと色の進行が同じ位置を見るので、両者がずれることもない。
     */
    fun resolvePosition(
        liveMs: Long,
        fallbackMs: Long,
        lineStartMs: Long,
        lineEndMs: Long
    ): Long {
        if (inLine(liveMs, lineStartMs, lineEndMs)) return liveMs
        if (inLine(fallbackMs, lineStartMs, lineEndMs)) return fallbackMs
        return liveMs
    }

    /** [positionMs] が行の範囲（[startMs]〜[endMs]、終わりが不明なら開始以降すべて）にあるか。 */
    fun inLine(positionMs: Long, startMs: Long, endMs: Long): Boolean {
        if (positionMs < startMs) return false
        return endMs <= startMs || positionMs < endMs
    }

    /**
     * 視覚行 [lineIndex] の、文字位置 [charPosition] にあたる X 座標（px）。
     *
     * - まだその行に来ていない（行の頭より前）なら null。
     * - 行を通り過ぎていれば行の右端。
     * - 途中なら、その文字の先頭 X と次の文字の先頭 X を小数ぶんだけ補間する
     *   （1文字ずつではなく、文字の幅の中も滑らかに光が進む）。
     *
     * v1.9.7: 折り返した行の **最後の1文字** を補間するときのバグを修正。
     * `getHorizontalPosition(lineEnd)` は、折り返しの行では「次の行の1文字目の位置」
     * （＝行の左端）を返すため、行末の文字を歌っているあいだだけ光が左へ逆戻りし、
     * また右へ戻っていた（依頼：「2行折り返しのカラオケ追従がおかしい」）。
     * 行末へ届く位置（`whole + 1 >= lineEnd`）では、その行の右端 [TextLayoutResult.getLineRight]
     * を使う。2行目（折り返し先）の行末でも同じで、右端へ向かって進む。
     */
    fun revealX(layout: TextLayoutResult, charPosition: Float, lineIndex: Int): Float? {
        if (lineIndex < 0 || lineIndex >= layout.lineCount) return null
        val lineStart = layout.getLineStart(lineIndex)
        val lineEnd = layout.getLineEnd(lineIndex, visibleEnd = false)
        val lineLeft = layout.getLineLeft(lineIndex)
        val lineRight = layout.getLineRight(lineIndex)
        if (charPosition <= lineStart) return null
        if (charPosition >= lineEnd) return lineRight
        val whole = floor(charPosition).toInt().coerceIn(lineStart, lineEnd)
        val fraction = (charPosition - whole).coerceIn(0f, 1f)
        val x0 = layout.getHorizontalPosition(whole, usePrimaryDirection = true)
        // v1.9.7: `whole + 1 == lineEnd` のとき、次の文字は「次の行の1文字目」なので
        //   getHorizontalPosition ではなく、この行の右端を使う（左へ戻らない）。
        val x1 = if (whole + 1 < lineEnd) {
            layout.getHorizontalPosition(whole + 1, usePrimaryDirection = true)
        } else {
            lineRight
        }
        val x = x0 + (x1 - x0) * fraction
        return x.coerceIn(lineLeft, lineRight)
    }
}

/**
 * 歌詞のカラオケ色を、**後ろへ戻さず・止まらずに** 進めるための計算（v1.9.9）。
 *
 * 依頼：「歌詞の色付けがバグってる」。
 *
 * 実機の動画では、現在行の白くなった部分が **一瞬で後ろへ戻ってまた進む**（ちらつき）
 * ことがあった。原因は、描画に使う再生位置が2つの別の値から来ていること。
 *
 *  - 毎フレームのライブ位置 `media.currentPositionMs()`（通知の `position` と
 *    `lastPositionUpdateTime` から外挿）は、アプリ（YouTube Music など）が通知を作り直す
 *    たびに、**少し前の位置** に飛び戻ることがある（位置を取った時刻と通知の時刻がずれる）。
 *  - 画面が1秒ごとに持っている位置（[SweptLyricRow] の `fallbackPositionMs`）は、
 *    行の切り替えと同じ値なので正しいが、1秒に1回しか動かない。
 *
 * そこで、
 *  1. 1秒ごとの位置を「錨」にして、フレーム時刻で **毎フレーム進める**
 *     （通知が止まっていても色が止まらない）
 *  2. ライブ位置の方が進んでいればそちらを使う（早く進む分には戻さない）
 *  3. この行の中で **一度白くなった所は戻さない**（ちらつきを消す）
 *  4. 大きく戻ったとき（シークで曲を戻した）と行が変わったときだけ、やり直す
 * とする。行の外へははみ出さない。
 */
internal class LyricPlayhead {

    /** これ以上前へ戻ったら「シークで戻した」とみなす幅（ms）。 */
    val seekBackMs: Long = 1_500L

    private var lineStart = Long.MIN_VALUE
    private var shown = Long.MIN_VALUE
    private var raw = Long.MIN_VALUE
    private var anchor = Long.MIN_VALUE
    private var anchorAtMs = 0L

    /**
     * このフレームで描く位置（ms）を決める。
     *
     * @param liveMs その瞬間の再生位置（`media.currentPositionMs()`・歌詞の調整済み）
     * @param fallbackMs 画面が持っている位置（1秒更新・歌詞の調整済み）
     * @param playing 再生中か（一時停止中は進めない）
     * @param nowMs フレーム時刻（`SystemClock.elapsedRealtime()`）
     */
    fun advance(
        lineStartMs: Long,
        lineEndMs: Long,
        liveMs: Long,
        fallbackMs: Long,
        playing: Boolean,
        nowMs: Long
    ): Long {
        if (lineStartMs != lineStart || shown == Long.MIN_VALUE) {
            lineStart = lineStartMs
            anchor = fallbackMs
            anchorAtMs = nowMs
            raw = Long.MIN_VALUE
            shown = clamp(maxOf(liveMs, fallbackMs), lineStartMs, lineEndMs)
            raw = shown
            return shown
        }
        if (fallbackMs != anchor) {
            anchor = fallbackMs
            anchorAtMs = nowMs
        }
        val elapsed = if (playing) (nowMs - anchorAtMs).coerceAtLeast(0L) else 0L
        val anchored = anchor + elapsed
        val candidate = clamp(maxOf(liveMs, anchored), lineStartMs, lineEndMs)
        // 大きく前へ戻ったときだけ、シークとみなしてやり直す（通知の小さな揺れは無視する）。
        shown = if (raw != Long.MIN_VALUE && candidate < raw - seekBackMs) {
            candidate
        } else {
            maxOf(shown, candidate)
        }
        raw = candidate
        return shown
    }

    private fun clamp(positionMs: Long, lineStartMs: Long, lineEndMs: Long): Long {
        val lower = positionMs.coerceAtLeast(lineStartMs)
        return if (lineEndMs > lineStartMs) lower.coerceAtMost(lineEndMs) else lower
    }
}

/**
 * 現在行の組み方と、描画するときの横方向の切れ目（v1.6.10、v1.6.11）。
 *
 * 依頼：「歌詞が左に寄ってるから直して」（中央揃えの `Oh boy` が画面の左端に寄り、`O` が少し切れていた）。
 *
 * 原因は [measureConstraints] に `maxWidth` だけを渡していたこと。`minWidth` が 0 のままだと
 * `TextLayoutResult` の幅が文字列の自然な幅まで縮み、`TextAlign.Center` は「その狭い箱の中」で
 * 中央に寄るだけになる。描画側はその箱を全幅 `Canvas` の `x = 0` に置いていたため、
 * 中央揃えの行が毎回 `Canvas` の左端に出ていた（左揃えの見た目）。
 *
 * v1.6.10 は行を「全幅ちょうど」（`minWidth = maxWidth = 幅`）で測る。箱が全幅になるので
 * 中央揃えなら行の左端 [TextLayoutResult.getLineLeft] が 0 より右になり、左揃えなら 0 のまま。
 *
 * v1.6.11: 依頼「長い1行目の左右が切れてる」（長い1行の両端の文字が欠けた件）。
 * 行の箱（レイアウト）と画布（Canvas）の幅がわずかに食い違うと、はみ出した分が画布の端で切れる。
 * そこで行は **画布より左右 [SIDE_GUTTER_DP] ずつ狭く** 組み、その狭い箱を画布の中央に置いて描く。
 * 端の文字の輪郭（アンチエイリアス・太字の張り出し・欧文の左サイドベアリング）が
 * 箱から数dpはみ出しても画布の内側に収まるので、文字が欠けない。
 */
internal object LyricRowFit {

    /**
     * 行の箱を画布より左右に狭くする余白（dp）。v1.6.11
     *
     * 画布（＝パネルの幅）はそのままなので、狭くした分は画布の端の余白になる。
     * 文字の輪郭が行の箱から 1〜2px はみ出しても切れないだけの余白を取る。
     */
    const val SIDE_GUTTER_DP = 6f

    /**
     * 現在行を測るときの制約。幅 [widthPx] ちょうどに固定する。
     *
     * `Constraints(maxWidth = widthPx)` だけだと `minWidth = 0` になり、短い行ほど
     * レイアウトが縮んで中央揃えが効かなくなる（v1.6.10 で修正）。
     */
    fun measureConstraints(widthPx: Int): Constraints {
        val width = widthPx.coerceAtLeast(1)
        return Constraints(minWidth = width, maxWidth = width)
    }

    /** 画布の幅 [canvasWidthPx] から、行の箱の幅を決める（左右に余白を残す）。v1.6.11 */
    fun measureWidthPx(canvasWidthPx: Int, gutterPx: Float): Int {
        val width = (canvasWidthPx - gutterPx * 2f).toInt()
        return width.coerceAtLeast(1)
    }

    /**
     * 行を組むときの文字のスタイル（v1.7.5）。
     *
     * 依頼：「2行になると歌詞の色が薄いまま＆下の歌詞と被る」。
     *
     * 高さを事前に測る側（`PlayerLyricShelfView`）と、実際に描く側（[SweptLyricRow]）で
     * 文字の組み方が違うと、**測った高さより実描画が高くなる**（＝枠からはみ出して
     * 下の歌詞に被り、上は上端のフェードに突っ込んで薄く見える）。
     * そこで組み方（テーマの [TextStyle] のマージ・太さ・行の揃え）をここ1か所で作り、
     * 両方が同じものを使う。
     */
    fun rowTextStyle(
        base: TextStyle,
        fontSize: TextUnit,
        lineHeight: TextUnit,
        bold: Boolean,
        textAlign: TextAlign
    ): TextStyle = base.merge(
        TextStyle(
            fontSize = fontSize,
            lineHeight = lineHeight,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            textAlign = textAlign
        )
    )

    /**
     * 実際に描く高さ（px）。組んだ文字の高さに、浮き上がりの余白（上下 [liftPx] ずつ）を足す。
     *
     * 歌った文字は [LyricRise] で最大 [liftPx] ぶん、ロングトーンの文字はさらに
     * [extraLiftPx] ぶん上へ動くので、その分を上下に確保しないと枠（＝次の行とのあいだを
     * 空けた領域）から文字がはみ出す（v1.7.5、[extraLiftPx] は v1.9.21）。
     *
     * [extraLiftPx] は [LyricLongTone] の追加の持ち上がり（px）。その行に5秒以上の
     * ロングトーンが無いときは 0f を渡す（＝従来と同じ高さ）。
     */
    fun drawnHeightPx(textHeightPx: Float, liftPx: Float, extraLiftPx: Float = 0f): Float {
        val text = if (textHeightPx.isFinite() && textHeightPx > 0f) textHeightPx else 0f
        if (text <= 0f) return 0f
        val lift = if (liftPx.isFinite() && liftPx > 0f) liftPx else 0f
        val extra = if (extraLiftPx.isFinite() && extraLiftPx > 0f) extraLiftPx else 0f
        return text + (lift + extra) * 2f
    }

    /**
     * 1つの描画のまとまり（文字 [runStart]..[runEnd]）を横方向に切る範囲。
     *
     * 行頭のまとまりの左端は 0、行末のまとまりの右端は [canvasWidthPx]（＝行の箱の幅）まで広げる。
     * 文字の輪郭（アンチエイリアス・太字の張り出し）は `getHorizontalPosition` の
     * 位置より 1〜2px 外へ出るので、ちょうどで切ると行頭・行末の文字だけ欠ける。
     */
    fun clipBounds(
        runStart: Int,
        runEnd: Int,
        lineStart: Int,
        lineEnd: Int,
        runLeftPx: Float,
        runRightPx: Float,
        canvasWidthPx: Float
    ): Bounds {
        val left = if (runStart <= lineStart) 0f else runLeftPx
        val right = if (runEnd >= lineEnd) canvasWidthPx else runRightPx
        return Bounds(left, right)
    }

    /** 横方向の切れ目（px）。 */
    data class Bounds(val left: Float, val right: Float) {
        val isEmpty: Boolean get() = right <= left
    }
}

/**
 * v2.3.8: 描く文字の幅を、計測（[TextMeasurer.measure]）に使った幅 [widthPx] と
 * 1px も違わないように固定する Modifier。
 *
 * これまでは `padding(horizontal = 6.dp)` で左右を空けていたが、Compose は dp→px を
 * 1辺ごとに四捨五入するため、画面の密度によっては描く幅が計測より 1px 狭くなることがあった
 * （AQUOS R10 のような密度では 6dp = 16.5px → 17px×2、計測は floor(33px)=… と食い違う）。
 * 1px 狭いと、折り返しの境目にある歌詞が計測より 1 行多く描かれ、3行目が枠の高さから
 * 切れてしまう。計測と同じ px 幅で文字を組み、中央に置くことで、計測した行数・高さと
 * 描画の行数・高さを完全に一致させる。
 */
internal fun Modifier.lyricExactWidth(widthPx: Int): Modifier = layout { measurable, constraints ->
    val w = widthPx.coerceIn(0, constraints.maxWidth)
    val placeable = measurable.measure(Constraints.fixedWidth(w))
    val h = placeable.height.coerceIn(constraints.minHeight, constraints.maxHeight)
    layout(constraints.maxWidth, h) {
        placeable.place((constraints.maxWidth - w) / 2, 0)
    }
}

/**
 * 歌った部分の浮き上がり（v1.6.8、v1.6.9 で連続補間）。
 *
 * 依頼：「歌詞が同期されるカラオケ方式の場合、色が変わったらほんの少しだけ上に歌詞が移動するようにしてほしい」、
 * v1.6.9「（v1.6.8で）上にずれるのかなんかぎこちないからスムーズに上にずれるようにして」。
 *
 * v1.6.8 は上下2枚の層（薄い色＝そのままの高さ／通常色＝最初から -1.5dp）を
 * 横方向のフェードマスクで切り替えていたため、境目で「0dp の薄い文字が消えながら
 * -1.5dp の白い文字が現れる」＝2段のクロスフェードに見え、段差が残っていた。
 *
 * v1.6.9 は、1本のテキストを文字ごとに切り出して描き、その文字の進み [riseFraction] に
 * 応じて Y 位置を `0f → -liftPx` へ連続的に動かす。文字の中心を歌っているあいだに
 * 少しずつ上がり、歌い終わるころに [TRANSITION_CHARS] 文字ぶん遅れて上がりきる。
 * 段差は「隣り合う文字のあいだ」にしか残らず、しかも各文字が時間とともに動くので、
 * 目には「歌った文字から順に、するっと持ち上がる」動きとして見える。
 *
 * v1.8.3: 依頼「対応してる歌詞の少し上に上がるモーションがガクガクしてると思う。滑らかにできる？」。
 *  - 遷移幅 [TRANSITION_CHARS] を 1.4 → 2.4 文字へ広げ、前後の文字と波のように連なるようにした。
 *  - 動いている最中の文字は、Android のテキスト描画が Y 座標を1px単位に丸めてしまう
 *    （ヒンティングによる「カクッ」）ため、切り出したテクスチャ（`GraphicsLayer`）を
 *    小数の Y で置くようにした（[LyricSubpixel]）。
 */
internal object LyricRise {

    /**
     * 1文字が浮き上がりきるまでに進む「文字数」。
     *
     * 1 にすると文字を歌い終わった瞬間に上がりきって慌ただしく、大きすぎると
     * 色の変わり目から浮き上がりが遅れて見える。
     *
     * v1.6.9 は 1.4（日本語で約0.2〜0.3秒）だったが、テンポの速い曲や日本語の1文字ごとの
     * 遷移では「カクッ、カクッ」と忙しく見えたため、v1.8.3 で 2.4 文字ぶん（同じ曲で
     * 約0.35〜0.5秒）へ広げた。隣り合う文字との間隔が詰まりすぎず、歌った位置から
     * 波が流れるように順に持ち上がる。
     */
    const val TRANSITION_CHARS = 2.4f

    /** 0f..1f を滑らかにつなぐ（両端の傾きが 0 になる）。 */
    fun smoothstep(t: Float): Float {
        val clamped = t.coerceIn(0f, 1f)
        return clamped * clamped * (3f - 2f * clamped)
    }

    /**
     * v1.9.32: Apple Music 本家の通常の浮き上がり（rise）に使うバネ物理。
     *
     * 本家（iPadOS 16.4 ネイティブ逆解析の `AmLyrics.ts`）は、日本語（CJK）の文字の
     * 通常の立ち上がりに減衰バネ `mass = 1, stiffness = 14, damping = 7` を使う。
     * `frequency = sqrt(14) ≈ 3.741657`、`damping = 3.5`（`damping = 7` の半分）、
     * `omega = sqrt(frequency^2 - damping^2) ≈ 1.322876` として
     * `pos(t) = exp(-damping * t) * (cos(omega * t) + (damping / omega) * sin(omega * t))`、
     * 進捗は `1 - pos(t)`。ふわっと立ち上がってわずかに揺れながら1.5〜2秒で落ち着く。
     *
     * v2.0.8（依頼「歌詞の上に上がる動き、日本語はいい感じだけど英語はまだ変な動き、日本語と
     * 同じ動きにして」「邦楽の歌詞にローマ字のみのものなどが含まれている」）：
     * 以前は非CJK（英語・ラテン文字）だけ臨界減衰スプリング（response = min(3, その語の長さ)）
     * に分岐していたため、短い英単語はすぐ跳ね上がって日本語と動きが違っていた。
     * **言語による分岐をなくし、英単語・ローマ字の1文字も日本語の1文字とまったく同じ
     * この減衰バネで立ち上がる**ように統一した（[normalRiseProgress] は全文字共通）。
     */
    const val RISE_SPRING_STIFFNESS = 14f
    const val RISE_SPRING_DAMPING = 3.5f
    val RISE_SPRING_FREQUENCY: Float = sqrt(RISE_SPRING_STIFFNESS)
    val RISE_SPRING_OMEGA: Float = sqrt(
        (RISE_SPRING_FREQUENCY * RISE_SPRING_FREQUENCY - RISE_SPRING_DAMPING * RISE_SPRING_DAMPING)
            .coerceAtLeast(0.0001f)
    )

    /** 通常 rise が落ち着ききる時間（秒）。v1.9.32 */
    const val RISE_SPRING_SPAN_SEC = 2.5f

    /**
     * v2.3.9: 浮き上がりのバネを「もう止まった」とみなす進み（0f..1f）と、見た目に分からない
     * 残りの持ち上がり（px）。
     *
     * 減衰バネ（[riseSpringProgress]）は 2.5秒までは 1 に達しないが、`t = 1.2秒` で 0.96、
     * `t = 1.5秒` で 0.989 になり、そのあいだ残っている移動は 1.25dp の浮き上がりの 1〜4%
     * （0.03〜0.13px）しかない＝**画面には止まって見えている**。
     * それでも以前の描画は `progress < 1f` を「動いている」とみなしていたため、英語歌詞のように
     * 1行の文字数・1秒あたりの文字数が多い行では、同時に「移動中」の文字が何十個も生まれ、
     * 小数Y用のテクスチャ（[LyricSubpixel.MAX_LAYERS] 枚）を使い切って残りを1文字ずつ
     * 直接描き直していた（v2.3.9 のカクつきの主因のひとつ）。
     * ここで 0.96 以上を 1 に丸め、残りの移動が [SETTLE_EPSILON_PX] 以下になった文字は
     * 静止した文字と同じ扱い（まとめて1回描く・テクスチャを使わない）にする。
     */
    const val SETTLE_PROGRESS = 0.96f

    /** これ以下しか動かない文字は [SETTLE_PROGRESS] で止まった扱いにする（px）。 */
    const val SETTLE_EPSILON_PX = 0.15f

    /**
     * v2.3.9: バネの進みを描画用に整える。
     *
     * ほぼ上がりきった所（[SETTLE_PROGRESS] 以上）は 1 に丸める。丸めで位置が変わるのは
     * 残り [SETTLE_EPSILON_PX] px 未満（15sp で 0.13px）だけで、目には見えない。
     * その代わり、上がりきった文字はすべて同じ高さ（ぴったり `liftPx`）になるので、隣り合う
     * 文字を1つのまとまりとして1回で描ける。
     */
    fun settleProgress(progress: Float): Float = when {
        !progress.isFinite() -> 1f
        progress >= SETTLE_PROGRESS -> 1f
        progress <= 0f -> 0f
        else -> progress
    }

    /** その文字がいま滑らかに動いている最中か（0 より大きく [SETTLE_PROGRESS] 未満）。v2.3.9 */
    fun isMovingProgress(progress: Float): Boolean =
        progress.isFinite() && progress > 0f && progress < SETTLE_PROGRESS

    /**
     * v1.9.32: 減衰バネ（通常 rise）の進捗（0f..1f）。
     * 本家 `AmLyrics.ts` の式をそのまま使う。v2.0.8 から全言語の文字で使う。
     */
    fun riseSpringProgress(tSec: Float): Float {
        if (tSec <= 0f) return 0f
        if (tSec >= RISE_SPRING_SPAN_SEC) return 1f
        val d = RISE_SPRING_DAMPING
        val omega = RISE_SPRING_OMEGA
        val pos = exp(-d * tSec) * (cos(omega * tSec) + (d / omega) * sin(omega * tSec))
        return (1f - pos).coerceIn(0f, 1f)
    }

    /**
     * v1.9.32: 臨界減衰スプリングの進捗（0f..1f）。ロングトーンのバネの山（[LyricLongTone.charRises]）で使う。
     *
     * `phase = 2πt / max(0.001, response)`、`1 - (1 + phase) * exp(-phase)`。
     * `t <= 0` は 0、`t >= response * 2` は 1（本家 `springProgress` と同じ）。
     */
    fun springProgress(tSec: Float, responseSec: Float): Float {
        if (tSec <= 0f) return 0f
        val response = maxOf(0.001f, if (responseSec.isFinite()) responseSec else 0.001f)
        if (tSec >= response * 2f) return 1f
        val phase = (2f * PI.toFloat() * tSec) / response
        return (1f - (1f + phase) * exp(-phase)).coerceIn(0f, 1f)
    }

    /**
     * v1.9.32: 1文字の通常の浮き上がり（rise）の進捗（0f..1f）。
     *
     * v2.0.8: 日本語・英語・ローマ字などの区別をなくし、**すべての文字**が同じ減衰バネ
     * （[riseSpringProgress]）で立ち上がる。以前は非CJKだけ `springProgress(response = min(3, その語の長さ))`
     * という別のバネだったため、英単語だけ動きが違って見えていた。
     */
    fun normalRiseProgress(positionMs: Long, startMs: Long): Float {
        val tSec = (positionMs - startMs) / 1000f
        if (tSec <= 0f) return 0f
        return riseSpringProgress(tSec)
    }

    /**
     * 文字 [charIndex]（行の先頭からの文字番号）の浮き上がりの進み（0f..1f）。
     *
     * 歌った位置 [revealedChars] がその文字の頭に来た時点で 0f から動きはじめ、
     * [transitionChars] 文字ぶん進んだところで 1f（＝[LyricLift.liftDp] ぶん上）になる。
     * まだ来ていない文字は 0f のまま。
     */
    fun riseFraction(
        charIndex: Int,
        revealedChars: Float,
        transitionChars: Float = TRANSITION_CHARS
    ): Float {
        val elapsed = revealedChars - charIndex
        if (elapsed <= 0f) return 0f
        if (transitionChars <= 0f) return 1f
        return smoothstep(elapsed / transitionChars)
    }

    /** 文字 [charIndex] をどれだけ上へ動かすか（px、上向きが負）。 */
    fun offsetPx(
        liftPx: Float,
        charIndex: Int,
        revealedChars: Float,
        transitionChars: Float = TRANSITION_CHARS
    ): Float = -liftPx * riseFraction(charIndex, revealedChars, transitionChars)

    /**
     * その文字が「いま動いている途中」（0 < rise < 1）か。v1.8.3
     *
     * 動いている文字だけをテクスチャ経由で描く（[LyricSubpixel]）ために使う。
     * 上がりきった文字・まだの文字は静止しているので、普通のテキスト描画
     * （ヒンティングの効いた一番くっきりの描き方）のままでよい。
     */
    fun isTransitioning(rise: Float): Boolean = rise > 0f && rise < 1f

    /**
     * 描画するまとまり。同じ浮き上がり量の文字が続くあいだは1回の描画で済ませる
     * （歌い終わったゾーン・まだのゾーンはそれぞれ1回、境目の数文字だけ個別）。
     */
    data class Run(val startChar: Int, val endChar: Int, val rise: Float)

    /**
     * 行の文字範囲 [charStart]..[charEnd]（後ろは含まない）を、同じ浮き上がり量ごとに
     * まとめた [Run] の並びにする。
     */
    fun runs(
        charStart: Int,
        charEnd: Int,
        revealedChars: Float,
        transitionChars: Float = TRANSITION_CHARS
    ): List<Run> {
        if (charEnd <= charStart) return emptyList()
        val out = ArrayList<Run>()
        var start = charStart
        var rise = riseFraction(charStart, revealedChars, transitionChars)
        for (index in charStart + 1 until charEnd) {
            val next = riseFraction(index, revealedChars, transitionChars)
            if (next == rise) continue
            out += Run(start, index, rise)
            start = index
            rise = next
        }
        out += Run(start, charEnd, rise)
        return out
    }
}

/**
 * 歌った部分の浮き上がり量（v1.6.8）。
 *
 * 依頼：「歌詞が同期されるカラオケ方式の場合、色が変わったらほんの少しだけ上に歌詞が移動するようにしてほしい」。
 * v1.6.2 の単語ごとの `Text` を並べていた頃は、発声中の単語だけを `graphicsLayer` の
 * translationY で浮かせていたが、v1.6.6 で行を1本のテキストにしたとき、その浮き上がりは
 * 失われていた。ここでは字の大きさに応じた微少な移動量を返す（描画側で使う）。
 *
 *  - 浮くのは「色が変わった部分」だけで、行の箱の大きさは変えない（再レイアウトしない）
 *  - v1.9.32: Apple Music 本家に合わせて **1.25dp**（本家の `--am-lyrics-character-rise-peak: -1.25px`）。
 *    大きい文字ほど少しだけ大きく浮かせ、小さい文字では控えめにする
 */
internal object LyricLift {

    /** 標準の文字サイズ（15sp）での浮き上がり量（dp）。v1.9.32: 1.5 → 1.25dp */
    const val MEDIUM_LIFT_DP = 1.25f

    /** 小さい文字（13sp 前後）での下限。これ以上小さくすると見えなくなる。 */
    const val MIN_LIFT_DP = 1.0f

    /** 大きい文字（18sp 前後）での上限。「ほんの少し」を超えないようにする。 */
    const val MAX_LIFT_DP = 1.5f

    /**
     * 文字サイズ [fontSizeSp] に対する浮き上がり量（dp）。
     *
     * 標準（[LyricsMetrics.CURRENT_FONT_SIZE_SP] = 15sp）で [MEDIUM_LIFT_DP]（1.25dp）、
     * 小（13sp）で約1.08dp、大（18sp）で1.5dp になる（[MIN_LIFT_DP]〜[MAX_LIFT_DP] に収まる）。
     * 文字サイズが分からない（0以下）ときは浮かせない。
     */
    fun liftDp(fontSizeSp: Float): Float {
        if (fontSizeSp <= 0f) return 0f
        val scaled = fontSizeSp / LyricsMetrics.CURRENT_FONT_SIZE_SP * MEDIUM_LIFT_DP
        return scaled.coerceIn(MIN_LIFT_DP, MAX_LIFT_DP)
    }
}

/**
 * Apple Music 本家風のロングトーン演出（v1.9.21）。
 *
 * 依頼：「Apple Music みたいに、2秒以上同じ言葉を伸ばすところは、より上まで浮き上がって
 * 少し光るようにしてほしい。歌い終わったらスッと戻って」。
 *
 * 本家の動きを3つに分けて作る。
 *
 *  1. **より上まで持ち上がる**：[LyricLift] の浮き上がり（1.5dp）に加えて、その区間だけ
 *     [EXTRA_LIFT_DP]（字の大きさに応じて 3〜5dp）を上へ足す。
 *  2. **少し光る**：同じ文字を、柔らかい影（`Shadow`のブラー）で後ろに1回描く（グロー）。
 *     標準の文字描画に影を付けるだけなので、太さ・字間は一切変わらない。
 *  3. **歌い終わるとスッと戻る**：先頭から時間差で立ち上がり、歌い終わり手前で全員
 *     いっしょに戻る（[charEnvelope]）。区間の終わり（`endMs`）で 0 に戻るので、
 *     次の語・次の行へ移る前に通常の高さ・光なしに戻る。
 *  4. **長さで強さが変わる**（v1.9.26）：[intensity] を持ち上がり・グローに掛ける。
 *
 * 発動するのは **1つの単語（日本語は文節）の継続時間が [MIN_DURATION_MS]（2秒、v1.9.27）以上**
 * のときだけ。日本語は `charLevelWords` で1文字ずつに割って色を塗るが、ロングトーンの判定は
 * **割る前の単語、v1.9.23 からは文節（[LyricBunsetsu]）** で行い、その文字範囲 [Span] を
 * まとめて持ち上げる。
 *
 * v1.9.23：立ち上がりを [RAMP_IN_MS] 600ms にして「ゆっくりじわっと」にし、判定を文節単位に
 * した（「だ」「け」「で」と1文字ずつ時刻があっても「だけで」全体が対象）。
 *
 * v1.9.24（依頼の4番・最重要）：判定は文節単位のまま、**描画は文字ごとの時刻で** 行う。
 * 文節全体が一斉に上がるのをやめ、先頭の文字から順に少しずつ時間差で上がり、
 * 歌い終わった文字から順に元の高さへ戻る（[charEnvelope]・[charRises]・[split]）。
 * v1.9.27 でこの戻りはやめ、文節の終わりに全員で戻る形にした（下の v1.9.27）。
 * グローも、いま歌っている文字に追従して濃さが変わる。
 *
 * v1.9.26（依頼「できるだけ本家に寄せた設定にして」）：本家（AMLL の解析）に寄せる。
 *  1. 判定のしきい値を 5秒 → **1秒** に広げる。ただし英語などの非CJKの単語は、本家と同じく
 *     「1秒以上・トリム後2〜7文字」に絞る（[isLongWord]）。1文字の “a” や “I” が
 *     長く伸びる語として扱われるのを防ぐ。
 *  2. 「上がってキープ」の台形をやめ、**山型の波** にする（[charEnvelope]）。立ち上がりは
 *     余弦でふわっと入り、頂点は平らにせず、そのあと字の終わりまでゆるやかに降りる
 *     （字ごとの時間差 `STAGGER_MS` はそのままなので、先頭から後続へ波が伝わる）。
 *  3. **長さで強さが変わる**（[intensity]）。2,000ms を基準に、1秒台はごく控えめ、
 *     2秒で標準、3秒以上でしっかり大きめ・明るめ（上限 [MAX_INTENSITY]）。強さは
 *     持ち上がり・グローの濃さとぼかしの全部に同じように掛かる。
 *
 * v1.9.27（実機の依頼「左にずれてる」「ガクガクしすぎてるから終わったらすぐに下がるとか
 * ではないほうがいい」）：
 *  1. **拡大をやめた**。v1.9.26 の拡大（`scale`）は、ピボットを字の中心寄りにしても
 *     和文のメトリクスでは左右に膨らんで見え、行の中央寄せと合わさって「左にずれて」
 *     見えていた。上への持ち上がり（Y方向）だけにして、横へは一切動かさない。
 *  2. **2行目以降も小数Yで描く**（[LyricSubpixel]）。v1.9.9 から「帯がキャンバス先頭から
 *     始まる行だけ」に限っていたため、2行目以降は1px刻みの整数描画になりガクガクしていた。
 *     帯の切り出しと置く位置の対応を検算して、全行で使うようにした。
 *  3. **落ち着いた動き**：しきい値を 1秒 → **2秒** に戻し、[charEnvelope] を
 *     「字が終わるたびに降りる」から「文節の終わり手前まで上で余韻を保ち、最後に
 *     全員ふわっと戻る」形にした。短い語で毎回ピョコピョコ上下しない。
 *
 * v1.9.28（実機の依頼「歌詞の光る時、一回上がってからさらに少し上がるっていう感じだけど、
 * それは別に1回目は無しでいいんじゃない？」）：ロングトーンの文節の文字には、先に通常の
 * 小浮き（`liftPx * run.rise`）を当てない。`0` から頂点（`liftPx + 追加の持ち上がり`）まで
 * **1本の余弦カーブ**で一気に上がり、戻りは通常の歌い終わった文字の高さ（`liftPx`）へ
 * 滑らかに着地する（[charRaisePx]）。文字側とグロー側は同じ [CharRise.raisePx] を使う。
 *
 * v1.9.29（実機の言葉「その歌う部分に来たら、やっぱりほんの少しだけ上に上げ、歌い始めたら
 * その文字ずつ上に上がっていくイメージ」「終わったらすぐに下がらない」「真上のみ・
 * ガクガクしない」）：ロングトーンを **構え → 1文字ずつの上昇 → 余韻 → 着地** の
 * 1つの連続した波（[charPhaseAt]）にまとめた。
 *  1. **構え**：文節の最初の文字が歌われる `PRE_LIFT_MS`（250ms）前から `span.startMs` まで、
 *     文節全体が `PRE_LIFT_RATIO`（`liftPx * 0.7f` ≒ 約1dp）へ余弦カーブでふわっと上がる。
 *     [activeSpan] も `preLiftStartMs`（＝`startMs - 250ms`。前の文節と重なる場合は
 *     前の文節の終わりまで詰める）から文節の終わりまでを対象にする。
 *  2. **1文字ずつ上昇**：各文字は **その文字自身の `WordTiming.startMs`**（時間情報が
 *     無い文字だけ `STAGGER_MS` ずつ遅らせる）から [CHAR_RISE_MS]（400ms）かけて、
 *     構えの高さから頂点（`liftPx + extraPx * liftFraction(intensity)`）まで余弦カーブで
 *     途中で止まらずに上がる。グローも同じ進み（[CharRise.envelope]）で1文字ずつ濃くなる。
 *  3. **余韻〜着地**：頂点に着いた文字は文節の終わり手前 `FALL_MS`（450ms）まで頂点で
 *     余韻を保ち（グローだけごくゆっくり `HOLD_END` へ呼吸）、最後の450msで文節全体が
 *     通常の歌い終わった文字の高さ（`baseLiftPx` ≒ `liftPx`）へ滑らかに着地する。
 *     （この構え・文節共通の着地は v1.9.31 で廃止した。）
 *
 * v1.9.30（08:06の指示メール「ロングトーンが文節全体で浮く問題・文字単位の構えへ修正」）：
 * 構えの時間軸も文字ごとに分けた（この版の構えそのものは v1.9.31 で廃止）。
 *
 * v1.9.31（2026-12-18 13:11の指示メール「歌詞アニメーションの文字単位化・滑らかさ改善」）：
 *  1. **上昇前の予備動作（構え）を廃止**：`PRE_LIFT_MS`・`PRE_LIFT_RATIO`・
 *     `Span.preLiftStartMs`・`charPreStart` をすべて撤去。キャラクターは自分の歌唱開始時刻
 *     （[CharSpan.startMs]）に到達してから直接上昇を始め、それより前は `raisePx = 0`・
 *     `envelope = 0` のまま動かない。
 *  2. **全言語で1文字単位に統一**：[WordHighlight.graphemeUnits] で英語などの単語も
 *     書記素（見た目の1文字）ごとに分け、単語の `startMs`〜`endMs` を文字数に応じて
 *     配分する（[charSpansOf]）。日本語・英語とも同じ `CharSpan` → [charPhaseAt] →
 *     描画処理を通るので、英単語のロングトーンも1文字ずつ順に上がる。
 *  3. **上昇と発光を同じ進行度で同期**：1文字の位相 [CharPhase] を、上昇ピークまでの
 *     進み `p`（0f..1f）1つで表し、持ち上がりは `raisePx = peak * p`、グローは
 *     `envelope = p` とする（どちらも同じ余弦カーブ）。途中で止まることも明滅もない。
 *  4. **歌い終わった文字から順に下降**：下降は文節全体で共通ではなく、各文字自身の
 *     歌唱終了時刻（[CharSpan.endMs]）から [FALL_MS] かけて余弦カーブで通常の
 *     歌い終わった高さ（`liftPx`。追加の持ち上がりは 0）へ戻る。まだ歌っている文字は
 *     頂点（`peak`）を維持し、グローも同じ進み `p` で 0 へ弱まる。
 *  5. **グローの周囲への漏れを防止**：グローは [LongToneSegment.charGlows] の
 *     **その文字だけを組んだ組**を描くようにした。隣の文字が別の高さで動いていても、
 *     その文字の光の中に隣の文字が混ざらない。
 *
 * v1.9.32（2026-12-18「歌詞のやつなんか違うんだよね」「Apple Music のそこら辺を詳しく調査し、
 * 丸パクリするようにして」「もう少し上がる位置を下にしてもいいかな」）：
 * 本家 Apple Music（iPadOS 16.4 ネイティブ逆解析の `AmLyrics.ts`）の物理演算に揃えた。
 *  1. **高さ**：通常の rise は **1.25dp**（[LyricLift.MEDIUM_LIFT_DP]）。ロングトーンの
 *     追加リフトは最大 ``2.5dp * emphasis * envelope``（[EXTRA_LIFT_DP]）。
 *     合計のピークは 1.25 + 2.5 = **3.75dp**（v1.9.31 の 5.5dp の約6割）。
 *     `emphasis = ((durationSec - 1.0) / 1.0).coerceIn(0, 1)`（[emphasis]）。
 *  2. **通常 rise のバネ**：CJK は減衰バネ `stiffness = 14, damping = 7`（[LyricRise.riseSpringProgress]）、
 *     非CJK は臨界減衰スプリング `response = min(3, durationSec)`（[LyricRise.springProgress]）。
 *     （v2.0.8 で全言語を減衰バネに統一。上の v2.0.8 の項を参照。）
 *     余弦の急上昇ではなく、ふわっと立ち上がってわずかに揺れながら落ち着く。
 *  3. **ロングトーンのバネの山**：`hold = 2 * durationSec / count`、`response = min(3, durationSec)`、
 *     `envelope = springProgress(t, response) * (1 - springProgress(t - hold, response))`、
 *     `spanDuration = max(hold + response * 2, if (cjk) 3 else 0)`。
 *     歌唱終了後に急に落ちるのをやめ、呼吸するように膨らんで数秒かけて 1.25dp へ沈む。
 *  4. **1文字ずつの伝播ディレイ**：`factor = if (cjk) 0.8 else 0.4`、
 *     `delaySec = min((durationSec / count) * factor, factor)`、`startDelay = index * delaySec`
 *     （先頭の文字は 0 始まり）。
 *  5. **グロー**：`glowMax = 0.38 * ((durationSec - 1.0) / 0.5).coerceIn(0, 1)`。
 *     時間経過 `u = t / spanDuration` に対し、本家キーフレーム
 *     `0%→0, 15%→0.8, 30%→1.0, 60%→0.3, 100%→0`（[glowKeyframe]）で光って自然に消える。
 *  6. **拡大（scale）は無し**（v1.9.27 で撤去済み。横ズレを起こさない）。
 *
 * v2.0.8（依頼「歌詞の上に上がる動き、日本語はいい感じだけど英語はまだ変な動き、日本語と
 * 同じ動きにして」「邦楽の歌詞にローマ字のみのものなどが含まれている」「薄く光るやつ、
 * 一律で3秒以上の歌詞だけ光るようにして」）：
 *  1. **言語による分岐を全廃**：通常 rise のバネ（日本語の減衰バネ `stiffness = 14, damping = 3.5` に統一。
 *     以前は非CJKだけ臨界減衰スプリング `response = min(3, その語の長さ)`）、
 *     伝播ディレイ係数（0.8 に統一。以前は非CJKだけ 0.4）、バネの山の最短の長さ（3秒に統一。
 *     以前は非CJKは 0）、ロングトーン判定の文字数制限（非CJKの「2〜7文字」を撤廃）、
 *     文節のまとめ方（英語・ローマ字の行も [LyricBunsetsu] を通す）をすべて日本語と同じにした。
 *      英語・ローマ字・英単語を含む邦楽の行も、1文字ずつ同じバネ・同じディレイで上昇・下降する。
 *  2. **グローは一律3秒以上だけ**：[glowStrength] は span の継続時間が [GLOW_MIN_DURATION_MS]
 *     （3,000ms）未満なら 0 を返し、**3秒以上でないと光らない**（以前は1.5秒以上で最大になっていた）。
 *
 * 高さの余白：上へ [EXTRA_LIFT_DP] だけ余分に動くので、[LyricRowFit.drawnHeightPx] に
 * その分を渡して画布・行の高さを確保する（ロングトーンの無い行は従来と同じ高さ）。
 */
internal object LyricLongTone {

    /**
     * ロングトーンとみなす、1つの単語（日本語は文節の中の単語）の最短の長さ（ms）。
     *
     * v1.9.21 は 2,000ms、v1.9.25 は 5,000ms、v1.9.26 は本家（AMLL）に寄せて 1,000ms
     * だったが、v1.9.27 の実機の依頼「ガクガクしすぎてる」で 2,000ms に戻していた。
     * v1.9.32 は本家 Apple Music の `AmLyrics.ts` に合わせて **1,000ms（1秒）** に戻す。
     * 1.0〜1.5秒は emphasis・グローともごく控えめ（連続的に効き始め）、2秒以上でしっかり。
     * バネ物理で滑らかに動くので、1秒台の語でもピョコピョコしない。
     * 前奏・間奏の「・・・」の [LyricInterlude.INTRO_DOT_MIN_GAP_MS]（2秒）とは別の値
     * なので混同しない。
     */
    const val MIN_DURATION_MS = 1_000L

    /**
     * v2.0.8（依頼「薄く光るやつ、一律で3秒以上の歌詞だけ光るようにして」）：
     * **グロー（薄く光る演出）を出す最短の長さ（ms）**。
     *
     * ロングトーンの持ち上がり（[MIN_DURATION_MS] = 1秒）とは別に、グローだけは
     * 言語・文字種を問わず一律で継続時間が **3秒（3,000ms）以上** のものに限る。
     * 3秒未満の語・文節は持ち上がりのみで光らない（[glowStrength] が 0）。
     */
    const val GLOW_MIN_DURATION_MS = 3_000L

    /** 標準の文字サイズ（15sp）での追加の持ち上がりの最大（dp）。v1.9.32: 4 → 2.5dp */
    const val EXTRA_LIFT_DP = 2.5f

    /** 小さい文字（11sp 前後）での下限。 */
    const val MIN_EXTRA_LIFT_DP = 1.8f

    /** 大きい文字（18sp 前後）での上限。本家の最大 2.5dp を超えない。 */
    const val MAX_EXTRA_LIFT_DP = 2.5f

    /**
     * グローの濃さの上限（文字の色に対する割合）。v1.9.32 は本家に合わせて 0.38。
     *
     * v1.9.21 は 0.6 だったが、白い文字の上にさらに濃い影が重なって「で」だけ白飛びしていた
     * （依頼「『で』自体も光りすぎてる」）。v1.9.22 から 0.30 に下げ、文字本体は透明にして
     * 影（ぼかし）だけを見せる。v1.9.32 からは本家の `glowMax = 0.38 * ramp` を
     * [glowFactor]（0f..1f）に掛け、`GLOW_ALPHA × この値` で白飛びしない範囲に収める。
     */
    const val GLOW_ALPHA = 0.38f

    /** グローの濃さの上限（v1.9.32）。[GLOW_ALPHA] を超えない。 */
    const val GLOW_ALPHA_MAX = 0.38f

    /** グローのぼかし半径（dp）。v1.9.21 の 4dp は芯が強く出たので、少し柔らかくする。 */
    const val GLOW_BLUR_DP = 5f

    /** グローのぼかしの上限（dp）。長く伸ばす語ほどぼかしも広げる（v1.9.26）。 */
    const val GLOW_BLUR_MAX_DP = 6f

    /** グローのぼかしの下限（dp）。短い語でも影が輪郭のように固くならないように。 */
    const val GLOW_BLUR_MIN_DP = 1.5f

    /**
     * グローを切るときの上下の余白（ぼかし半径に対する倍率）。
     *
     * グローは持ち上げた文字のまわりに広がるので、行の帯ちょうどで切ると上の光が直線に
     * 切れて見える。ぼかしの広がり分だけ上へ広げて切る（v1.9.22）。
     */
    const val GLOW_MARGIN_RATIO = 1.6f

    /**
     * v1.9.32: 長さに応じた強さ（本家の `emphasis`）が 1.0 になる、最長の側の長さ（ms）。
     *
     * `emphasis = ((durationSec - 1.0) / 1.0).coerceIn(0, 1)` なので、1.0秒で 0、2.0秒で 1。
     * すなわち 1秒から 2秒にかけて 0→1 へ線形に近づく。
     */
    /** 拡大（v1.9.26）は v1.9.27 で撤去した。理由は object の説明（左ズレ）を参照。 */

    /**
     * ロングトーンとみなす文節の、文字数の上限（v1.9.23）。
     *
     * ひらがなだけの行は ICU の辞書が1つの塊で返すことがあり、そのままだと行全体が
     * 持ち上がってしまう。文節がこれを超えたら、伸ばしている語のまわりだけに絞る。
     * v1.9.24: 伸ばしている語そのものがこの文字数を超える場合も、語の頭から
     * コードポイント（サロゲートペア）を割らずに切って、範囲を広げすぎない（[narrowSpan]）。
     */
    const val MAX_SPAN_CHARS = 6

    /**
     * 文字サイズ [fontSizeSp] に対する追加の持ち上がり（dp）。
     *
     * 標準（15sp）で [EXTRA_LIFT_DP]（2.5dp）、小（11sp）で約1.8dp、大（18sp）以上でも
     * 本家の最大 2.5dp を超えない。文字サイズが分からない（0以下）ときは 0（＝演出なし）。
     */
    fun extraLiftDp(fontSizeSp: Float): Float {
        if (fontSizeSp <= 0f) return 0f
        val scaled = fontSizeSp / LyricsMetrics.CURRENT_FONT_SIZE_SP * EXTRA_LIFT_DP
        return scaled.coerceIn(MIN_EXTRA_LIFT_DP, MAX_EXTRA_LIFT_DP)
    }

    /**
     * その単語がロングトーンとして扱えるか（v1.9.26・しきい値は v1.9.32 で 1秒）。
     *
     * v2.0.8: 言語による分岐をなくし、**英語・ローマ字も日本語と同じ扱い**にした。
     *  - 空白だけの単語は対象外。
     *  - 継続時間が [MIN_DURATION_MS]（1秒）以上なら、文字種・文字数を問わず対象。
     *    （以前は非CJKだけ「トリム後2〜7文字」に制限していたため、短い英単語や長い英単語で
     *    日本語と動作が違っていた。アポストロフィなどで短い語も日本語の「あー」と同じように扱う。）
     *  - 長すぎる範囲は [MAX_SPAN_CHARS] の側（[narrowSpan]）で絞る。
     */
    fun isLongWord(word: WordTiming): Boolean {
        if (word.text.isBlank()) return false
        return word.endMs - word.startMs >= MIN_DURATION_MS
    }

    /** その行にロングトーンがあるか（行の高さの余白を確保するかの判定）。 */
    fun hasLongTone(words: List<WordTiming>): Boolean = words.any { word -> isLongWord(word) }

    /**
     * v1.9.32: 長さに応じた強さ（本家の `emphasis`、0f..1f）。
     *
     * `((durationSec - 1.0f) / 1.0f).coerceIn(0f, 1f)`。1.0秒で 0、2.0秒以上で 1。
     * ロングトーンの追加リフト（`extraPx * emphasis * envelope`）と、
     * グローのぼかし半径に使う。
     */
    fun emphasis(durationMs: Long): Float {
        val durationSec = durationMs.coerceAtLeast(0L) / 1000f
        return ((durationSec - 1.0f) / 1.0f).coerceIn(0f, 1f)
    }

    /**
     * v1.9.32: グローの濃さの立ち上がり（0f..1f）。
     *
     * v2.0.8（依頼「薄く光るやつ、一律で3秒以上の歌詞だけ光るようにして」）：
     * 言語・文字種を問わず、**継続時間が [GLOW_MIN_DURATION_MS]（3秒）未満のときは 0**（光らない）。
     * 3秒以上なら 1（最大の濃さ）。以前は 1.0〜1.5秒で 0→1 に上げていたため、2秒台の語でも
     * 光ってしまっていた。グローの濃さは `GLOW_ALPHA × glowStrength × glowKeyframe`。
     *
     * v2.3.14（依頼「歌ってる間の光は欲しい」）：v2.3.13 で 0 固定にしていたグローを元の
     * 仕様（3秒以上で光る）へ戻した。歌い終わったあとは [LyricGlowFade] が
     * `glowScale` を 0 へ落とすので、歌唱終了後に光が残ることはない。
     */
    fun glowStrength(durationMs: Long): Float {
        if (durationMs < GLOW_MIN_DURATION_MS) return 0f
        return 1f
    }

    /**
     * v1.9.32: 本家 Apple Music のグローのキーフレーム（0f..1f）。
     *
     * `0% -> 0, 15% -> 0.8, 30% -> 1.0, 60% -> 0.3, 100% -> 0` を線形補間する。
     */
    fun glowKeyframe(u: Float): Float {
        val t = u.coerceIn(0f, 1f)
        return when {
            t <= 0f -> 0f
            t < 0.15f -> (t / 0.15f) * 0.8f
            t < 0.30f -> 0.8f + ((t - 0.15f) / 0.15f) * 0.2f
            t < 0.60f -> 1.0f - ((t - 0.30f) / 0.30f) * 0.7f
            t < 1f -> 0.3f * (1f - (t - 0.60f) / 0.40f)
            else -> 0f
        }
    }

    /**
     * v1.9.32: グローの濃さ（`drawText` の alpha に渡す値、0f..1f）。
     *
     * 影の色に [GLOW_ALPHA]（0.38）が入っているので、実際の濃さは
     * `GLOW_ALPHA × glowStrength × glowKeyframe`（最大 0.38）になる。
     */
    fun glowFactor(glow: Float): Float =
        glow.coerceIn(0f, GLOW_ALPHA_MAX / GLOW_ALPHA)

    /** グローのぼかし半径（dp）。長さの強さ（emphasis）が大きいほど少し広げる。 */
    fun glowBlurDp(emphasis: Float): Float =
        (GLOW_BLUR_DP * emphasis.coerceIn(0f, 1f))
            .coerceIn(GLOW_BLUR_MIN_DP, GLOW_BLUR_MAX_DP)

    /**
     * 文節の中の1文字（または1単位）ぶんの、文字範囲と時刻（v1.9.24）。
     *
     * 依頼「文節内の各文字について、対応する WordTiming の開始・終了時刻を参照する」。
     * AMLL などの TTML は1文字ずつ時刻を持つので、その1文字ぶんがそのまま1つになる。
     * v1.9.31 からは英語などの単語も [WordHighlight.graphemeUnits] で書記素ごとに分け、
     * 単語の時刻を文字数に応じて配分した1文字ぶんの [CharSpan] にする。
     */
    data class CharSpan(
        val startChar: Int,
        val endChar: Int,
        val startMs: Long,
        val endMs: Long,
        /**
         * この範囲がすでに書記素（見た目の1文字。サロゲートペアや結合文字・後ろに付いた空白を
         * 含む）単位になっているか。v1.9.31。
         * true の範囲は、[endChar] − [startChar] が 2 以上（絵文字など）でも途中で割らない。
         */
        val grapheme: Boolean = false
    )

    /** 文字範囲 [startChar]〜[endChar]（後ろは含まない）を持つロングトーンの文節。 */
    data class Span(
        val startChar: Int,
        val endChar: Int,
        val startMs: Long,
        val endMs: Long,
        /** 文節の中の文字ごとの時刻（[startChar]..[endChar] の範囲に収まる）。 */
        val chars: List<CharSpan> = emptyList(),
        /**
         * 長さに応じた強さ（v1.9.32 から本家の `emphasis`、0f..1f）。1秒で0、2秒以上で1。
         * 追加リフト（`extraPx * intensity * envelope`）とぼかしに使う。
         */
        val intensity: Float = 1f
        // v2.0.8: 以前は「日本語（CJK）かどうか」の cjk フラグを持ち、通常 rise のバネ・
        //   ディレイ係数（0.8 / 0.4）・バネの山の最短の長さ（3秒 / 0）を切り替えていた。
        //   英語・ローマ字も日本語とまったく同じ動きにするため、この分岐は廃止した。
    ) {
        val range: IntRange get() = startChar until endChar
    }

    /**
     * 1文字ぶんのロングトーンのバネの盛り上がり（0f..1f）と、持ち上がり量。v1.9.24、v1.9.32
     *
     * v1.9.32 から、通常の浮き上がり（rise）は [LyricRise.normalRiseProgress] の
     * バネ物理で別に計算し、ここではロングトーンの **追加リフト**
     * `extraPx = extraPx * emphasis * envelope` を持つ。
     * `raisePx = liftPx * normalProgress + extraPx`（テスト用の合計値）。
     * グローは本家のキーフレームを [glow]（0f..1f）に入れる。
     */
    data class CharRise(
        val chars: IntRange,
        /** バネの山の盛り上がり（0f..1f）。v1.9.32 */
        val envelope: Float,
        /** 合計の持ち上がり量（px。通常 rise + 追加リフト）。v1.9.32 */
        val raisePx: Float = 0f,
        /**
         * この文字がいま滑らかに動いている途中か。v1.9.29
         *
         * true のあいだは小数Y描画（[LyricSubpixel]）のテクスチャ経由で置く。
         * 歌う前の待機中・落ち着いた後は false。
         */
        val moving: Boolean = false,
        /** グローの強さ（0f..1f。glowStrength × glowKeyframe）。v1.9.32 */
        val glow: Float = 0f,
        /** ロングトーンによる追加の持ち上がり量（px。通常 rise を除く）。v1.9.32 */
        val extraPx: Float = 0f
    )

    /** 描画するまとまり。[Run] をロングトーンの範囲で切り分けたもの。 */
    data class RunPiece(
        val run: LyricRise.Run,
        /** ロングトーンの発光の進み（0f なら通常の文字）。v1.9.24 */
        val boost: Float = 0f,
        /**
         * この文字がロングトーンの文節（いま歌っている [Span]）に含まれるか。v1.9.28
         *
         * まだ歌っていない文字（[CharRise.envelope] が 0）も文節に含まれていれば true。
         * ロングトーンの文字は、[CharRise.raisePx]（通常 rise + 追加リフト）を使う。
         */
        val inTone: Boolean = false,
        /** この文字の持ち上がり量（px）。v1.9.28。文字側とグロー側で同じ値を使う。 */
        val raisePx: Float = 0f,
        /** この文字がいま滑らかに動いている途中か（[CharRise.moving]・v1.9.29）。 */
        val moving: Boolean = false
    )

    /**
     * 単語の並びから、ロングトーンの文字範囲を求める。
     *
     * [charWords]（1文字ずつに割った単語）と [charSpans]（[charWords] の行内の文字範囲）は
     * [SweptLyricRow] が色を塗るのに使っているもの。`charLevelWords` は単語1つを
     * 1文字ずつの単位に割る（割らない単語は1つのまま）ので、元の単語ごとの単位数を数えれば
     * 元の単語と [charWords] の添字が対応する。
     *
     * v1.9.23: 判定を **文節単位** にした。AMLL などの TTML は「だ」「け」「で」のように
     * 1文字ずつ時刻を持つことがあり、単語ごとの継続時間だけで見ると、伸ばしている
     * 最後の1文字（「で」）だけが持ち上がってしまっていた。
     *  - 日本語（CJK）を含む行は、行テキストを [LyricBunsetsu] で文節に区切り、
     *    その中に [isLongWord] に当たる単語が1つでもあれば **文節全体** を持ち上げる
     *    （「立ってるだけで」→「だけで」）。
     *  - 英語など非CJKの行・単語は従来どおり単語単位の判定（v1.9.26 から2〜7文字の語だけ）。
     *    ただし v1.9.31 から、実際に動かす [Span.chars] は英語の語も書記素ごとに分けて
     *    単語の時刻を文字数で配分する（[charSpansOf]）ので、日本語と同じく1文字ずつ動く。
     *  - 強さ（[Span.intensity]）は、その中でいちばん長く伸ばしている単語の長さで決める。
     *  - 時間は文節の最初の単語の `startMs` から最後の単語の `endMs` まで。
     *    v1.9.31 からは各文字が自分の歌唱開始時刻（[CharSpan.startMs]）から上昇し、
     *    自分の歌唱終了時刻（[CharSpan.endMs]）から下降する。
     *  - 文節が [MAX_SPAN_CHARS] 文字を超えるとき（辞書がひらがなを割れなかった等）は、
     *    伸ばしている語のまわりだけに絞って、行全体が持ち上がらないようにする。
     */
    fun spans(
        words: List<WordTiming>,
        charWords: List<WordTiming>,
        charSpans: List<IntRange>,
        text: String
    ): List<Span> {
        if (words.isEmpty() || charWords.size != charSpans.size) return emptyList()
        val textLength = text.length
        // 単語ごとの、[charWords]／[charSpans] の中での単位数と、その先頭の添字。
        val unitStart = IntArray(words.size)
        val unitCount = IntArray(words.size)
        var cursor = 0
        words.forEachIndexed { index, word ->
            val units = WordHighlight.splitUnits(word.text).let { if (it.size <= 1) 1 else it.size }
            unitStart[index] = cursor
            unitCount[index] = units
            cursor += units
        }
        val out = ArrayList<Span>(2)
        wordGroups(words, text).forEach { group ->
            val first = group.first
            val last = group.last
            if (first < 0 || last >= words.size) return@forEach
            val longWords = (first..last).filter { index -> isLongWord(words[index]) }
            if (longWords.isEmpty()) return@forEach
            val startUnit = unitStart[first]
            val endUnit = (unitStart[last] + unitCount[last] - 1).coerceAtMost(charSpans.size - 1)
            // 行に見つからない単語（範囲が空）は飛ばして、実際に描ける文字の範囲にする。
            var firstUnit = -1
            var lastUnit = -1
            for (unit in startUnit..endUnit) {
                if (charSpans[unit].last >= charSpans[unit].first) {
                    if (firstUnit < 0) firstUnit = unit
                    lastUnit = unit
                }
            }
            if (firstUnit < 0 || lastUnit < 0) return@forEach
            var startChar = charSpans[firstUnit].first.coerceIn(0, textLength)
            var endChar = (charSpans[lastUnit].last + 1).coerceIn(startChar, textLength)
            if (endChar <= startChar) return@forEach
            var startMs = words[first].startMs
            var endMs = words[last].endMs
            if (endChar - startChar > MAX_SPAN_CHARS) {
                // いちばん長く伸ばしている単語を中心に、文節の中で絞れるだけ絞る。
                val primary = longWords.maxByOrNull { index -> words[index].endMs - words[index].startMs }
                val narrow = primary?.let { index ->
                    charRangeOf(index, unitStart, unitCount, charSpans, textLength)
                }
                if (primary != null && narrow != null) {
                    val window = narrowSpan(text, narrow, startChar, endChar)
                    if (window != null) {
                        startChar = window.first
                        endChar = window.last + 1
                        // 絞った範囲に合わせて時間も、伸ばしている単語のものにする
                        // （文字ごとの時刻は、この範囲に収まるものだけを使う）。
                        startMs = words[primary].startMs
                        endMs = words[primary].endMs
                    }
                }
            }
            out += Span(
                startChar = startChar,
                endChar = endChar,
                startMs = startMs,
                endMs = endMs,
                chars = charSpansOf(
                    firstUnit = firstUnit,
                    lastUnit = lastUnit,
                    startChar = startChar,
                    endChar = endChar,
                    startMs = startMs,
                    endMs = endMs,
                    charWords = charWords,
                    charSpans = charSpans,
                    text = text
                ),
                // v1.9.32: 本家の emphasis（1秒で0、2秒以上で1）を文節の長さで決める。
                intensity = emphasis(endMs - startMs)
            )
        }
        return out
    }

    /**
     * [words] を文節ごとの単語添字の範囲に分ける（v1.9.23）。
     *
     * 単語を連結した行テキストを [LyricBunsetsu] で文節に区切り、単語の先頭がどの文節に
     * 入るかでまとめる（1つの単語が2つの文節にまたがっても、単語は割らない）。
     *
     * v2.0.8: 以前は非CJKの行だけ「1単語1範囲」に分岐していたが、言語による分岐をなくした。
     * 英語・ローマ字の行でも [LyricBunsetsu] を通す（日本語の辞書は英単語を1語ずつの塊として
     * 返し、空白・約物は直前の語に付くので、結果は単語ごとの範囲になる）。
     */
    private fun wordGroups(words: List<WordTiming>, text: String): List<IntRange> {
        val single = words.indices.map { index -> index..index }
        if (words.isEmpty()) return single
        val offsets = IntArray(words.size)
        val builder = StringBuilder()
        words.forEachIndexed { index, word ->
            offsets[index] = builder.length
            builder.append(word.text)
        }
        val raw = builder.toString()
        if (raw.isEmpty()) return single
        val ranges = LyricBunsetsu.groups(raw)
        if (ranges.isEmpty()) return single
        val groupOf = IntArray(words.size)
        var group = 0
        words.indices.forEach { index ->
            val offset = offsets[index]
            while (group < ranges.size - 1 && offset >= ranges[group].end) group++
            groupOf[index] = group
        }
        val out = ArrayList<IntRange>(ranges.size)
        var i = 0
        while (i < words.size) {
            var j = i
            while (j + 1 < words.size && groupOf[j + 1] == groupOf[i]) j++
            out += i..j
            i = j + 1
        }
        return out
    }

    /** [index] の単語の、行内の文字範囲（描ける範囲が無ければ null）。 */
    private fun charRangeOf(
        index: Int,
        unitStart: IntArray,
        unitCount: IntArray,
        charSpans: List<IntRange>,
        textLength: Int
    ): IntRange? {
        var first = -1
        var last = -1
        val endUnit = (unitStart[index] + unitCount[index] - 1).coerceAtMost(charSpans.size - 1)
        for (unit in unitStart[index]..endUnit) {
            if (unit < 0 || unit >= charSpans.size) continue
            if (charSpans[unit].last >= charSpans[unit].first) {
                if (first < 0) first = unit
                last = unit
            }
        }
        if (first < 0 || last < 0) return null
        val start = charSpans[first].first.coerceIn(0, textLength)
        val end = (charSpans[last].last + 1).coerceIn(start, textLength)
        return if (end > start) start until end else null
    }

    /**
     * 文節の中の、文字（1単位→書記素）ごとの時刻を集める（v1.9.24、v1.9.31で全言語に拡大）。
     *
     * [charWords]（CJK は1文字ずつに割った単語。英語などは単語のまま）と
     * [charSpans]（その行内の文字範囲）の [firstUnit]..[lastUnit] を、絞ったあとの
     * [startChar]..[endChar] に収まる範囲で写す。
     *
     * v1.9.31: 単語の単位を [WordHighlight.graphemeUnits] で **言語に関係なく書記素
     * （見た目の1文字）ごとに分ける**。英語などの単語単位の時刻しか無い場合は、その
     * 単語の `startMs`〜`endMs` を文字数に応じて文字ごとに配分する（日本語の
     * [WordHighlight.charLevelWords] と同じ配り方）。絵文字の結合やサロゲートペアは
     * 書記素の単位のままなので割れない。行に見つからない単位・範囲の外へはみ出す分は落とす。
     * 1つも取れなかったときは、文節全体を1単位として時間を付ける（[animationChars] が
     * さらに1文字ずつに割って均等に配り直す）。
     */
    private fun charSpansOf(
        firstUnit: Int,
        lastUnit: Int,
        startChar: Int,
        endChar: Int,
        startMs: Long,
        endMs: Long,
        charWords: List<WordTiming>,
        charSpans: List<IntRange>,
        text: String
    ): List<CharSpan> {
        val out = ArrayList<CharSpan>((lastUnit - firstUnit + 1).coerceAtLeast(1))
        for (unit in firstUnit..lastUnit) {
            if (unit < 0 || unit >= charSpans.size || unit >= charWords.size) continue
            val range = charSpans[unit]
            if (range.last < range.first) continue
            val unitStart = range.first.coerceIn(0, text.length)
            val unitEnd = (range.last + 1).coerceIn(unitStart, text.length)
            if (unitEnd <= unitStart) continue
            val timing = charWords[unit]
            val units = WordHighlight.graphemeUnits(text.substring(unitStart, unitEnd))
            if (units.size <= 1) {
                val start = maxOf(unitStart, startChar)
                val end = minOf(unitEnd, endChar)
                if (end > start) out += CharSpan(start, end, timing.startMs, timing.endMs, grapheme = true)
                continue
            }
            val count = units.size
            val span = (timing.endMs - timing.startMs).coerceAtLeast(0L)
            var cursor = unitStart
            units.forEachIndexed { index, unitText ->
                val charBegin = cursor
                val charEnd = (cursor + unitText.length).coerceAtMost(unitEnd)
                cursor = charEnd
                val start = maxOf(charBegin, startChar)
                val end = minOf(charEnd, endChar)
                if (end <= start) return@forEachIndexed
                val charStartMs = timing.startMs + span * index / count
                val charEndMs = timing.startMs + span * (index + 1) / count
                out += CharSpan(start, end, charStartMs, charEndMs, grapheme = true)
            }
        }
        if (out.isEmpty() && endChar > startChar) {
            out += CharSpan(startChar, endChar, startMs, endMs)
        }
        return out
    }

    /**
     * ロングトーンの範囲を [MAX_SPAN_CHARS] 文字までに絞る（v1.9.24）。
     *
     * 依頼（3番）「現在の MAX_SPAN_CHARS = 6 では、伸ばしている単語そのものが6文字を
     * 超える場合に、範囲を絞れない可能性があります。長い単語の場合も、演出範囲が
     * 不必要に広がらないように改善してください。ただし、単語の途中で不自然に切れたり、
     * サロゲートペアが分断されたりしないようにしてください」。
     *
     *  - 伸ばしている語 [narrow] が上限以内なら、その語を中心に前後へ上限まで広げる
     *    （サロゲートペアを割る位置では止める）。
     *  - 語そのものが上限を超えるときは、v1.9.23 までは絞るのを諦めて文節全体を
     *    持ち上げていた。ここでは **語の頭から** 文字（コードポイント）単位で上限までを取り、
     *    絵文字などの2コード単位の字を真ん中で切らない。
     */
    private fun narrowSpan(text: String, narrow: IntRange, outerStart: Int, outerEnd: Int): IntRange? {
        var start = narrow.first.coerceIn(outerStart, outerEnd)
        var end = (narrow.last + 1).coerceIn(start, outerEnd)
        if (end <= start) return null
        if (end - start > MAX_SPAN_CHARS) {
            end = codePointEnd(text, start, end, MAX_SPAN_CHARS)
            if (end - start > MAX_SPAN_CHARS) end = start
            return if (end > start) start until end else null
        }
        while (start > outerStart && end - (start - 1) <= MAX_SPAN_CHARS &&
            !splitsSurrogateAt(text, start - 1)
        ) {
            start--
        }
        while (end < outerEnd && (end + 1) - start <= MAX_SPAN_CHARS &&
            !splitsSurrogateAt(text, end)
        ) {
            end++
        }
        return start until end
    }

    /**
     * [start] から数えて [maxChars] 文字（UTF-16）以内に入る、コードポイントの境目の位置。
     * サロゲートペアの途中では切らない（2コード単位の字が入りきらないときは手前で止める）。
     */
    private fun codePointEnd(text: String, start: Int, limit: Int, maxChars: Int): Int {
        var end = start
        while (end < limit) {
            val next = end + Character.charCount(text.codePointAt(end))
            if (next - start > maxChars) break
            end = next
        }
        return end
    }

    /** [index] の位置で切るとサロゲートペア（絵文字など）を割ってしまうか。 */
    private fun splitsSurrogateAt(text: String, index: Int): Boolean =
        index in 1 until text.length &&
            Character.isLowSurrogate(text[index]) && Character.isHighSurrogate(text[index - 1])

    /**
     * v1.9.32: 行の文字（UTF-16 添字）ごとの歌唱時刻。
     *
     * 通常の浮き上がり（rise）を、本家 Apple Music と同じく「その文字を歌い始めた時刻からの
     * バネ物理」で計算するために使う。
     * v2.0.8: 文字種による分岐（CJK は減衰バネ、非CJK は臨界減衰スプリング）を廃止し、
     * 行の全文字が同じ減衰バネ（[LyricRise.normalRiseProgress]）で立ち上がる。
     */
    class CharTimeline(
        private val starts: LongArray,
        val hasTiming: Boolean
    ) {
        val length: Int get() = starts.size

        /** [charIndex] の通常 rise の進捗（0f..1f）。時刻が無い行は 0f。 */
        fun normalProgress(charIndex: Int, positionMs: Long): Float {
            if (!hasTiming || charIndex !in starts.indices) return 0f
            return LyricRise.normalRiseProgress(
                positionMs = positionMs,
                startMs = starts[charIndex]
            )
        }
    }

    /**
     * [charWords]（CJK は1文字ずつ、英語などは単語単位の時刻）と [charSpans]（行内の文字範囲）
     * から、行の全文字（UTF-16 添字）の歌唱開始時刻の表を作る（v1.9.32）。
     *
     * 複数文字を覆う単位（英語の単語など）は [WordHighlight.graphemeUnits] で書記素に分け、
     * 時刻を文字数で均等に配る（＝英語も日本語と同じく1文字ずつ順に立ち上がる）。
     * 時刻が無い文字（語間の空白など）は直前（先頭なら直後）の文字の時刻を借りる。
     * 時刻が1つも取れなかったときは [CharTimeline.hasTiming] が false になり、
     * 呼び側は従来の文字数ベースの浮き上がりに戻る。
     */
    fun charTimeline(
        charWords: List<WordTiming>,
        charSpans: List<IntRange>,
        text: String
    ): CharTimeline {
        val length = text.length
        val starts = LongArray(length) { Long.MIN_VALUE }
        if (length > 0 && charWords.isNotEmpty() && charWords.size == charSpans.size) {
            charWords.indices.forEach { unit ->
                val range = charSpans[unit]
                if (range.last < range.first) return@forEach
                val unitStart = range.first.coerceIn(0, length)
                val unitEnd = (range.last + 1).coerceIn(unitStart, length)
                if (unitEnd <= unitStart) return@forEach
                val timing = charWords[unit]
                val units = WordHighlight.graphemeUnits(text.substring(unitStart, unitEnd))
                if (units.size <= 1) {
                    for (i in unitStart until unitEnd) {
                        starts[i] = timing.startMs
                    }
                    return@forEach
                }
                val count = units.size
                val span = (timing.endMs - timing.startMs).coerceAtLeast(0L)
                var cursor = unitStart
                units.forEachIndexed { index, unitText ->
                    val charBegin = cursor
                    val charEnd = (cursor + unitText.length).coerceAtMost(unitEnd)
                    cursor = charEnd
                    if (charEnd <= charBegin) return@forEachIndexed
                    val s = timing.startMs + span * index / count
                    for (i in charBegin until charEnd) {
                        starts[i] = s
                    }
                }
            }
        }
        var hasTiming = false
        var lastStart = Long.MIN_VALUE
        for (i in 0 until length) {
            if (starts[i] != Long.MIN_VALUE) {
                lastStart = starts[i]
                hasTiming = true
            } else if (lastStart != Long.MIN_VALUE) {
                starts[i] = lastStart
            }
        }
        var nextStart = Long.MIN_VALUE
        for (i in length - 1 downTo 0) {
            if (starts[i] != Long.MIN_VALUE) {
                nextStart = starts[i]
            } else if (nextStart != Long.MIN_VALUE) {
                starts[i] = nextStart
            }
        }
        if (!hasTiming) {
            for (i in 0 until length) {
                starts[i] = 0L
            }
        }
        return CharTimeline(starts, hasTiming && length > 0)
    }

    /**
     * 文節 [span] の文字を、1文字ずつ有効な時刻 [CharSpan] の並びにする（v1.9.31）。
     *
     * 1. [Span.chars] が空（時刻の情報が無い）なら、文節全体を1つの範囲として扱う。
     * 2. 1つの [CharSpan] が複数の文字（コード単位）を覆っているときは、1文字ずつに
     *    割り、その [CharSpan.startMs]〜[CharSpan.endMs] を文字数で均等に配る。
     *    日本語は [spans] の段階で書記素単位の [CharSpan] になっているが、英語などの
     *    単語単位の時刻しか無い場合や、直接組み立てられた [Span] はここで文字単位になる。
     * 3. 時刻が範囲外・前の文字と同じ・長さ0などで文字ごとの時刻として使えないときは、
     *    文節全体の [Span.startMs]〜[Span.endMs] を文字数で均等に配り直す。
     *    タイミング情報が不足していても、文字単位で順に上がり・下がる。
     */
    internal fun animationChars(span: Span): List<CharSpan> {
        val raw = span.chars.filter { it.endChar > it.startChar }
        val baseItems = if (raw.isEmpty()) {
            listOf(CharSpan(span.startChar, span.endChar, span.startMs, span.endMs))
        } else {
            raw
        }
        val expanded = ArrayList<CharSpan>(baseItems.size)
        baseItems.forEach { item ->
            val count = item.endChar - item.startChar
            // 書記素として作られた範囲（絵文字のサロゲートペアや、文字に付いた空白を含む）は
            // 途中で割らない。書記素の印が無いまま複数文字を覆う範囲だけ、文字ごとに割る。
            if (item.grapheme || count <= 1) {
                expanded += item
                return@forEach
            }
            val dur = (item.endMs - item.startMs).coerceAtLeast(0L)
            for (i in 0 until count) {
                expanded += CharSpan(
                    startChar = item.startChar + i,
                    endChar = item.startChar + i + 1,
                    startMs = item.startMs + dur * i / count,
                    endMs = item.startMs + dur * (i + 1) / count,
                    grapheme = true
                )
            }
        }
        if (expanded.isEmpty()) return emptyList()

        // 文字ごとの時刻が使えるか（範囲内・長さあり・前の文字より後から始まる）。
        var trusted = true
        expanded.forEachIndexed { index, item ->
            if (item.endMs <= item.startMs) trusted = false
            if (item.startMs < span.startMs || item.endMs > span.endMs) trusted = false
            if (index > 0 && item.startMs <= expanded[index - 1].startMs) trusted = false
        }
        if (trusted) return expanded

        // 代替：文節全体の時間を文字数で均等に配る。
        val spanDur = (span.endMs - span.startMs).coerceAtLeast(0L)
        val count = expanded.size
        return expanded.mapIndexed { index, item ->
            CharSpan(
                startChar = item.startChar,
                endChar = item.endChar,
                startMs = span.startMs + spanDur * index / count,
                endMs = span.startMs + spanDur * (index + 1) / count,
                grapheme = item.grapheme
            )
        }
    }

    /**
     * v2.3.9: 文節 [span] を文字単位に分けたときの文字数（[animationChars] と同じ数え方）。
     *
     * 以前の [spanEnvelopeDurationMs] と [activeSpans] は毎フレーム [animationChars] を呼んで
     * いたため、リスト（と filter / map の結果）をフレームごとに確保していた。
     * 数だけなら確保せずに数えられる。
     */
    fun charCount(span: Span): Int {
        var count = 0
        span.chars.forEach { item ->
            val spanChars = item.endChar - item.startChar
            if (spanChars <= 0) return@forEach
            count += if (item.grapheme || spanChars <= 1) 1 else spanChars
        }
        return if (count <= 0) 1 else count
    }

    /**
     * v1.9.32: 文節 [span] のロングトーンのバネの山が終わるまでの長さ（ms）。
     *
     * `durationSec = span の長さ（秒）`、`count = 文字数`、`hold = 2 * durationSec / count`、
     * `response = min(3, durationSec)`、`spanDuration = max(hold + response * 2, 3)`。
     * 本家 `AmLyrics.ts` の式をそのまま使う（v2.0.8 から全言語で最短 3秒）。
     * v2.3.9: 文字数は [charCount] で数え、毎フレームのリスト確保をなくした。
     */
    fun spanEnvelopeDurationMs(span: Span): Long {
        val durationSec = (span.endMs - span.startMs).coerceAtLeast(0L) / 1000f
        val count = charCount(span)
        val hold = 2f * durationSec / count
        val response = min(3f, durationSec)
        // v2.0.8: 言語による分岐（cjk なら最短 3秒）をやめ、いつも最短 3秒。
        val spanDurationSec = maxOf(hold + response * 2f, 3f)
        return (spanDurationSec * 1000f).toLong().coerceAtLeast(0L)
    }

    /**
     * [spans] のうち、いま [positionMs] で動いている（バネの山の最中・または余韻の）文節。
     * v1.9.32。
     *
     * 開始時刻より後、[spanEnvelopeDurationMs] のあいだだけ返す。バネの山は数秒かけて
     * ゆっくり沈むので、歌唱が終わった後も余韻のあいだはここに入る。重なっている文節は全部返す。
     */
    fun activeSpans(spans: List<Span>, positionMs: Long): List<Span> {
        if (spans.isEmpty()) return emptyList()
        val out = ArrayList<Span>(2)
        activeSpansInto(out, spans, positionMs)
        return out
    }

    /**
     * v2.3.9: [activeSpans] の確保なし版。呼び側が持っている [out] を空にして詰め直す。
     * 描画のフレームごとに呼ばれるので、毎フレーム新しいリストを作らない。
     */
    fun activeSpansInto(out: MutableList<Span>, spans: List<Span>, positionMs: Long) {
        out.clear()
        spans.forEach { span ->
            if (positionMs > span.startMs && positionMs < span.startMs + spanEnvelopeDurationMs(span)) {
                out += span
            }
        }
    }

    /**
     * 文節 [span] の、文字ごとのロングトーンのバネの盛り上がりと追加の持ち上がり・グロー（v1.9.32）。
     *
     * 本家 Apple Music の `AmLyrics.ts` に揃えた：
     *  - `durationSec = span の長さ（秒）`、`count = 文字数`、`hold = 2 * durationSec / count`、
     *    `response = min(3, durationSec)`、`spanDuration = max(hold + response * 2, 3)`
     *    （v2.0.8: 言語による分岐を廃止し、英語・ローマ字も日本語と同じ式・同じ値）
     *  - 伝播ディレイ：`factor = 0.8`、`delaySec = min((durationSec / count) * factor, factor)`、
     *    各文字の時刻 `t = (positionMs - span.startMs) / 1000 - index * delaySec`
     *    （v2.0.8: 以前は非CJKだけ factor = 0.4 だったのを 0.8 に統一）
     *  - `envelope = springProgress(t, response) * (1 - springProgress(t - hold, response))`
     *    （`t <= 0` または `t >= spanDuration` は 0）
     *  - 追加リフト：`extraPx = extraPx * emphasis * envelope`
     *  - グロー：`glowStrength * glowKeyframe(t / spanDuration) * glowScale`（`u` は 0..1 に収める）。
     *    v2.0.8: `glowStrength` は span の長さが 3秒未満なら 0（光らせない）
     *    v2.3.14: [glowScale] は歌唱終了後にグローの強さだけを 0 へ戻す倍率（1f..0f、
     *    [LyricGlowFade.glowScale]）。既定の 1f は減光なし。
     *  - 通常 rise の進みは各文字の [CharSpan.startMs] からバネ物理で計算し、
     *    `raisePx = liftPx * normalProgress + extraPx`
     */
    fun charRises(
        span: Span,
        positionMs: Long,
        liftPx: Float,
        extraPx: Float,
        revealedChars: Float,
        // v2.3.9: 呼び側（SweptLyricRow）が行ごとに1回だけ作って覚えておく文字単位の並び。
        //   渡されないときは従来どおりここで作る。
        items: List<CharSpan> = animationChars(span),
        // v2.3.14: 歌唱終了後にグローの強さ（alpha / strength）だけを 0 へ戻す倍率
        //   （1f = そのまま、0f = 完全に消えた）。文字の持ち上がり・文字色には掛けない。
        glowScale: Float = 1f
    ): List<CharRise> {
        if (items.isEmpty()) return emptyList()
        val out = ArrayList<CharRise>(items.size)
        val lift = if (liftPx.isFinite()) liftPx.coerceAtLeast(0f) else 0f
        val extraMax = if (extraPx.isFinite() && extraPx > 0f) extraPx else 0f
        val spanDurationMs = (span.endMs - span.startMs).coerceAtLeast(0L)
        val durationSec = spanDurationMs / 1000f
        val count = items.size.coerceAtLeast(1)
        val emphasis = span.intensity.coerceIn(0f, 1f)
        val glowRamp = glowStrength(spanDurationMs).coerceIn(0f, 1f)
        val glowScaleSafe = if (glowScale.isFinite()) glowScale.coerceIn(0f, 1f) else 1f
        val hold = 2f * durationSec / count
        val response = min(3f, durationSec)
        val spanDurationSec = maxOf(hold + response * 2f, 3f)
        // v2.0.8: 伝播ディレイ係数は日本語と同じ 0.8 に統一（以前は非CJKだけ 0.4 だった）。
        val factor = 0.8f
        val delaySec = min((durationSec / count) * factor, factor)
        val elapsedSec = (positionMs - span.startMs) / 1000f
        items.forEachIndexed { index, item ->
            if (item.endChar <= item.startChar) return@forEachIndexed
            val normalProgress = LyricRise.normalRiseProgress(
                positionMs = positionMs,
                startMs = item.startMs
            )
            val normalPx = lift * normalProgress
            val t = elapsedSec - index * delaySec
            val envelope = if (t <= 0f || t >= spanDurationSec) {
                0f
            } else {
                LyricRise.springProgress(t, response) *
                    (1f - LyricRise.springProgress(t - hold, response))
            }
            val extra = extraMax * emphasis * envelope.coerceIn(0f, 1f)
            // v1.9.33: まだ歌われていない文字（歌唱開始前・カラオケの色が届く前）は光らせない。
            //   遅れて歌う文字のグローが、伝播ディレイだけで先に立ち上がってカラオケ感を
            //   邪魔しないよう、その文字の歌唱開始時刻 item.startMs と、色付けの進み
            //   revealedChars の両方が届いてから点ける。
            val sung = positionMs >= item.startMs && revealedChars > item.startChar.toFloat()
            val glow = if (!sung || t <= 0f || t >= spanDurationSec || glowScaleSafe <= 0f) {
                0f
            } else {
                glowRamp * glowKeyframe((t / spanDurationSec).coerceIn(0f, 1f)) * glowScaleSafe
            }
            val moving = (normalProgress > 0f && normalProgress < 1f) ||
                (t > 0f && t < spanDurationSec)
            out += CharRise(
                chars = item.startChar until item.endChar,
                envelope = envelope,
                raisePx = normalPx + extra,
                moving = moving,
                glow = glow,
                extraPx = extra
            )
        }
        return out
    }

    /**
     * 隣り合う文字の [CharRise] がまったく同じ（持ち上がり・グローの進み・移動中かが同じ）
     * なら1つにまとめる。v1.9.29
     *
     * v1.9.31 でも、まだ歌われていない待機中の文字や、余韻で頂点に保っている文字など、
     * 同じ高さ・同じ発光状態の隣り合う文字だけを1つのまとまりにして描く（動きや発光が
     * 違う文字は絶対にまとめない）。1文字ずつ別々のまとまりにすると、小数Yのテクスチャ
     * （[LyricSubpixel.MAX_LAYERS]）を無駄に使ってしまうので、同じ状態の隣り合う文字は
     * まとめて描く。
     */
    private fun mergeRises(rises: List<CharRise>): List<CharRise> {
        if (rises.size <= 1) return rises
        val out = ArrayList<CharRise>(rises.size)
        rises.forEach { rise ->
            val last = out.lastOrNull()
            if (last != null &&
                last.chars.last + 1 == rise.chars.first &&
                last.raisePx == rise.raisePx &&
                last.envelope == rise.envelope &&
                last.moving == rise.moving
            ) {
                out[out.size - 1] = last.copy(chars = last.chars.first..rise.chars.last)
            } else {
                out += rise
            }
        }
        return out
    }

    /**
     * 浮き上がりのまとまり [runs] を、文字ごとのロングトーン [rises] で切り分ける。v1.9.24
     *
     * 文字ごとの浮き上がり（[LyricRise.runs]）は、まだ歌っていない文字が長く続くあいだ
     * 1つのまとまりになる。そのまとまりの中でも、ロングトーンの文字は1文字ずつ違う高さに
     * なるので、文字の境目で切り分けて、それぞれの進み [RunPiece.boost] と持ち上がり量
     * [RunPiece.raisePx] を持たせる。
     *
     * v1.9.28: 進みが 0（歌唱前）の文字も境目にして [RunPiece.inTone] を付ける。
     * v1.9.29: 同じ動きの隣り合う文字は [mergeRises] でまとめ（待機中・余韻）、
     * 動いているか [RunPiece.moving] も持たせる。
     */
    fun split(runs: List<LyricRise.Run>, rises: List<CharRise>?): List<RunPiece> {
        val all = rises?.let { mergeRises(it) }.orEmpty()
        if (all.isEmpty()) return runs.map { RunPiece(it) }
        val out = ArrayList<RunPiece>(runs.size + all.size)
        runs.forEach { run ->
            var start = run.startChar
            while (start < run.endChar) {
                val end = boundaryAfter(all, start, run.endChar)
                val rise = riseAt(all, start)
                out += RunPiece(
                    run = LyricRise.Run(start, end, run.rise),
                    boost = rise?.envelope ?: 0f,
                    inTone = rise != null,
                    raisePx = rise?.raisePx ?: 0f,
                    moving = rise?.moving ?: false
                )
                start = end
            }
        }
        return out
    }

    /** [rises] の中で、[charIndex] 以降でいちばん近い区切りの位置（[limit] まで）。 */
    private fun boundaryAfter(rises: List<CharRise>, charIndex: Int, limit: Int): Int {
        var boundary = limit
        rises.forEach { rise ->
            val start = rise.chars.first
            val end = rise.chars.last + 1
            if (start in (charIndex + 1) until boundary) boundary = start
            if (end in (charIndex + 1) until boundary) boundary = end
        }
        return boundary
    }

    /** [charIndex] の文字が入っているロングトーンの進み（無ければ null）。 */
    private fun riseAt(rises: List<CharRise>, charIndex: Int): CharRise? {
        rises.forEach { rise ->
            if (charIndex >= rise.chars.first && charIndex <= rise.chars.last) return rise
        }
        return null
    }
}

/**
 * v1.9.22: ロングトーンのグロー用に、その範囲の文字を1文字ずつ組み直したもの。
 *
 * v1.9.21 の不具合（依頼「『だけで』の『で』が上がってるけど、横の『け』も上がってしまってる」
 * ／「光も『で』だけではなく全体の文にかかっている」）を受けて、グローはロングトーンの
 * 文字だけを切り出した組から描くようにした（隣の文字の影が混ざらない）。
 *
 * v1.9.33: **文字本体は親の [TextLayoutResult]（行全体の組）で描くようになった**ので、
 * ここが持つのはグロー用の [charGlows] と、切る余白・範囲だけになった。
 * 文字本体を切り出した組（ローカル座標 0..segWidth）で描くと `lyricSweepBrush` の
 * グラデーション座標がズレて、その文節全体がいきなり真っ白になっていた。
 *
 * @param line この範囲がある行（行の組の行番号）
 * @param startChar 行の中の開始文字（テキスト全体の添字）
 * @param endChar 終了文字（後ろは含まない）
 * @param charGlows 1文字ずつ「その文字だけ・文字は透明・影（ぼかし）だけ」で組んだグローの組（v1.9.31）
 * @param glowMarginPx グローを切るときに上下へ広げる余白（px）。ぼかしの広さに連動する（v1.9.26）
 */
internal class LongToneSegment(
    val line: Int,
    val startChar: Int,
    val endChar: Int,
    val charGlows: List<LongToneCharGlow>,
    val glowMarginPx: Float = 0f
)

/**
 * v1.9.31: 1文字ぶんのグローの組。
 *
 * v1.9.24〜v1.9.30 は文節全体のグローの組を描いて文字の箱で切っていたため、
 * 文字ごとに高さが違うとき、隣の文字の影が切り抜きの中に入り込むことがあった。
 * ここでは **その文字だけ** を透明・影だけで組んでおき、その文字の高さ（raisePx）で
 * 置く。中に隣の文字が1文字も入っていないので、光が隣へ漏れない。
 *
 * @param startChar 行の中でのこの文字の開始添字
 * @param endChar 終了添字（後ろは含まない）
 * @param layout この文字だけのグローの組（文字は透明・影だけ）
 * @param originXPx 行の箱の中での、この文字の左端（px）
 * @param rightXPx 行の箱の中での、この文字の右端（px。切り抜きの幅に使う）
 * @param topOffsetY この組の上端から行のベースラインまでの距離（組の上端から出す Y の調整）
 */
internal class LongToneCharGlow(
    val startChar: Int,
    val endChar: Int,
    val layout: TextLayoutResult,
    val originXPx: Float,
    val rightXPx: Float,
    val topOffsetY: Float
)

/**
 * v1.9.22: [tones]（ロングトーンの文字範囲）を、行ごとに「その文字だけのグローの組」にする。
 *
 * 1つのロングトーンが行をまたぐことはほとんど無いが、あっても行ごとに切って組む
 * （1つの組は必ず1行＝位置の対応が崩れない）。
 * v1.9.33: 文字本体は親の組で描くので、ここではグロー用の1文字ずつの組だけを作る。
 */
internal fun longToneSegments(
    measurer: TextMeasurer,
    text: String,
    layout: TextLayoutResult,
    style: TextStyle,
    tones: List<LyricLongTone.Span>,
    glowColor: Color,
    // v1.9.26: グローのぼかしは長さに応じて変わるので、dp→px の変換だけ受け取る。
    dpToPx: (Float) -> Float = { it }
): List<LongToneSegment> {
    if (tones.isEmpty() || layout.lineCount == 0 || text.isEmpty()) return emptyList()
    val out = ArrayList<LongToneSegment>(2)
    val segmentStyle = style.copy(textAlign = TextAlign.Left)
    tones.forEach { tone ->
        // v1.9.26: この文節の強さから、グローのぼかしと、切るときの余白を決める。
        val blurPx = dpToPx(LyricLongTone.glowBlurDp(tone.intensity))
        val marginPx = blurPx * LyricLongTone.GLOW_MARGIN_RATIO
        for (line in 0 until layout.lineCount) {
            val lineStart = layout.getLineStart(line)
            val lineEnd = layout.getLineEnd(line, visibleEnd = false)
            if (lineEnd <= lineStart) continue
            val start = maxOf(tone.startChar, lineStart)
            val end = minOf(tone.endChar, lineEnd)
            if (end <= start || end > text.length) continue
            val segmentText = text.substring(start, end)
            if (segmentText.isBlank()) continue
            val lineLeft = layout.getLineLeft(line)
            val lineRight = layout.getLineRight(line)
            val baselineY = layout.getLineBaseline(line)
            // v1.9.31: グローは「文字は透明・影だけ」の組を **1文字ずつ** 作る。
            //   影の色に濃さ（GLOW_ALPHA）を入れてある。文字の色は透明なので、グローの組を
            //   描いても文字本体は二重に描かれない。1文字ずつの組なので、隣の文字が別の
            //   高さで動いていても、この文字の光に隣の文字が混ざらない。
            val glowStyle = segmentStyle.copy(
                color = Color.Transparent,
                shadow = Shadow(
                    color = glowColor,
                    offset = Offset.Zero,
                    blurRadius = blurPx
                )
            )
            val charGlows = ArrayList<LongToneCharGlow>(segmentText.length)
            var charCursor = start
            WordHighlight.graphemeUnits(segmentText).forEach { unitText ->
                val charBegin = charCursor
                val charEnd = (charCursor + unitText.length).coerceAtMost(end)
                charCursor = charEnd
                if (charEnd <= charBegin || unitText.isBlank()) return@forEach
                val glowChar = measurer.measure(
                    text = AnnotatedString(unitText),
                    style = glowStyle,
                    overflow = TextOverflow.Clip,
                    softWrap = false,
                    maxLines = 1,
                    constraints = Constraints()
                )
                if (glowChar.lineCount == 0) return@forEach
                charGlows += LongToneCharGlow(
                    startChar = charBegin,
                    endChar = charEnd,
                    layout = glowChar,
                    originXPx = charX(layout, charBegin, line, lineLeft, lineRight),
                    rightXPx = charX(layout, charEnd, line, lineLeft, lineRight),
                    topOffsetY = baselineY - glowChar.getLineBaseline(0)
                )
            }
            out += LongToneSegment(
                line = line,
                startChar = start,
                endChar = end,
                charGlows = charGlows,
                glowMarginPx = marginPx
            )
        }
    }
    return out
}

/**
 * v1.8.3: 浮き上がりの最中だけ使う「小数 Y で置ける」描画。
 *
 * 依頼：「対応してる歌詞の少し上に上がるモーションがガクガクしてると思う。滑らかにできる？」
 *
 * 原因は [LyricRise] の計算ではなく **描画** にある。Android のテキスト描画（Skia）は
 * Y 座標を1px単位の行に丸めてから文字を焼く（ベースラインのスナッピング）ため、`1.5dp`
 * （約4px）の移動が4段の「カクッ」になる。`Paint.SUBPIXEL_TEXT_FLAG` は横方向しか
 * 効かず（縦は Android の公開 API では切れない）、`LINEAR_TEXT_FLAG` も助けにならない。
 *
 * そこで、動いている最中の文字（[LyricRise.isTransitioning]）だけを、横方向に切り出した
 * 小さなテクスチャ（`GraphicsLayer`・`CompositingStrategy.Offscreen`）に描いておき、
 * それを **小数の Y で置く**。置くときに GPU がバイリニアで補間するので、1.5dp の移動
 * でも 1px ずつ飛ばず、ぬるっと動く。
 *
 * 上がりきった文字・まだの文字は動かないので、従来どおりヒンティングの効いた
 * テキスト描画のまま（＝一番くっきりした見た目を崩さない）。テクスチャは動いている
 * 1〜3文字分だけなので小さく、毎フレーム作り直しても十分輕い。
 *
 * 色は切り出した中でも同じ位置になるように、**キャンバス座標のまま**渡す（v1.9.10）。
 * 切り出しのために中で `translate` した分だけ色も戻る、と考えると色がずれる
 * （詳しくは [drawSmoothRun] の注意）。
 */
internal object LyricSubpixel {

    /**
     * 同時に動けるまとまりの数。これを超えたら従来の描き方（ヒンティングあり）にする。
     *
     * v1.9.24: ロングトーンが「文字ごとに動く」ようになり、1行で同時に動くまとまりが
     * 増えた（浮き上がりの遷移中2〜3文字＋ロングトーンの出入りの2文字）。4 から 6 へ広げた。
     * v1.9.32: 通常 rise も1.5〜2秒のバネ物理になり、テンポの速い曲では同時に動く文字が
     * 増えるので 6 から 10 へ広げた（速い日本語曲で 6文字/秒 × 約1.5秒 ≈ 9文字）。
     * 1枚は1文字分の小さなテクスチャなので、負荷は小さい。
     */
    const val MAX_LAYERS = 10

    /** 切り出したテクスチャの大きさ（px）。幅か高さが 0 なら描かない。 */
    fun layerSize(leftPx: Float, rightPx: Float, heightPx: Float): IntSize? {
        val width = ceil(rightPx - leftPx).toInt()
        val height = ceil(heightPx).toInt()
        if (width <= 0 || height <= 0) return null
        return IntSize(width, height)
    }

    /**
     * テクスチャを切り出す縦の範囲（px）を、その行の帯に合わせる（v1.9.7）。
     *
     * 以前は2行に折り返した行でもキャンバス全体の高さで切り出していたため、
     * テクスチャの上下に別の行の文字が一緒に入り、浮き上がり中だけ別の行が
     * 少し上にずれて2重に見えることがあった。上下をその行の帯（[bandTop]〜[bandBottom]）に
     * 限ると、対象の行だけが切り出される。
     *
     * @return 切り出す高さ（px）。帯が空・逆さまのときは null（＝従来の描き方に戻す）。
     */
    fun bandHeight(bandTop: Float, bandBottom: Float): Float? {
        if (!bandTop.isFinite() || !bandBottom.isFinite()) return null
        val height = bandBottom - bandTop
        return if (height >= 1f) height else null
    }

    /**
     * 切り出したテクスチャを置く Y（px）。
     *
     * テクスチャは行の帯 [bandTopPx]〜[bandBottomPx] を切り出したものなので、
     * 置くときも **その帯の位置** に戻さなければならない（v1.9.9）。
     *
     * v1.9.7 は切り出す縦の範囲を帯に限った一方で、置く位置はキャンバスの先頭（0）のままだった。
     * そのため2行に折り返した行では、2行目の文字が浮き上がり中の数フレームだけ
     * **1行目の高さに描かれて**、同じ文字が上にも重なって見えていた（色付けが乱れる）。
     *
     * v1.9.21: 持ち上がり量 [raisePx] を直接受け取る（ロングトーンの追加の持ち上がりを
     * 含められるようにした）。
     */
    fun layerTopPx(bandTopPx: Float, raisePx: Float): Float {
        val top = if (bandTopPx.isFinite()) bandTopPx else 0f
        val raise = if (raisePx.isFinite()) raisePx.coerceAtLeast(0f) else 0f
        return top - raise
    }
}

/**
 * 歌った位置までを白くする、行の横方向グラデーション（v1.6.9）。
 *
 * 歌った位置 [x] から [featherPx] かけて通常色→未唱の薄い色へつなぐ。
 * `TileMode.Clamp`（既定）なので、[x] より左は通常色、[x]+[featherPx] より右は
 * 薄い色がそのまま続き、行全体を1回のブラシで塗れる。文字ごとに描いても、
 * 色は連続なので境目に色の段差が出ない。
 */
internal fun lyricSweepBrush(
    x: Float?,
    featherPx: Float,
    sungColor: Color,
    dimColor: Color
): Brush {
    if (x == null) return SolidColor(dimColor)
    val feather = featherPx.coerceAtLeast(0f)
    if (feather < 0.5f) return SolidColor(sungColor)
    return Brush.horizontalGradient(
        0f to sungColor,
        1f to dimColor,
        startX = x,
        endX = x + feather
    )
}
