package com.umeonigiri.chargescreensaver.ui

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.umeonigiri.chargescreensaver.lyrics.LyricLine
import com.umeonigiri.chargescreensaver.data.LyricsSizeScale
import com.umeonigiri.chargescreensaver.service.MediaInfoState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * 歌詞の段が切り替わるときのイージング（v1.9.2）。
 *
 * 出だしは少しだけ勢いをつけ、あとは長めにゆっくり減速する（easeOutCubic 寄り）。
 * 終わりで急に止まらず、自然に「上がって静まる」動きになる。
 */
private val LYRIC_SLIDE_EASING = CubicBezierEasing(0.22f, 0.61f, 0.36f, 1f)

/**
 * 歌詞タブの歌詞（v1.7.1 → v1.7.2）。
 *
 * 行を縦に並べ、現在行が変わると **列全体がスッと上へ動く**（1段ずれ）。
 * v1.7.1 は文字の大きさ・行送り・太さを毎フレーム変えていたため、文字を組み直すたびに
 * ガクついていた。v1.7.2 は次のように変えた。
 *
 *  - 文字は**現在行の大きさで1回だけ組む**（行の高さは折り返しに合わせて先に決める）
 *  - 移動・拡大縮小・濃さは `graphicsLayer` だけで動かす（[PlayerLyricShelf]）
 *  - 現在行は**歌詞エリアの上から少し下**（上余白だけ）に置き、下の歌詞エリアいっぱいに次の行を並べる
 *  - 間奏の「・・・」は**いまその間奏に入っているときだけ**出し、歌詞が左揃えなら
 *    ドットも歌詞と同じ左端から出す
 *
 * v1.7.4:
 *  - 現在行を上余白（[PlayerModeStyle.LYRIC_TOP_PADDING_DP]）ぶん下げ、上端のフェードに
 *    かからない位置にした（本人の「もう少し歌詞は下にずらしてほしい」）
 *  - 歌詞 ⇄「・・・」は `when` で入れ替えず、[InterludeCrossfade] で濃さを補間する
 *  - 前奏の枠（-1）は再生位置ではなく歌詞から決め、1行目に入った直後も残して
 *    列ごと滑らかに上へ抜けさせる（出入りで歌詞が飛ばない）
 */
@Composable
internal fun PlayerLyricShelfView(
    lines: List<LyricLine>,
    /** いま歌っている行の添字（前奏は -1）。 */
    currentIndex: Int,
    /** いまの位置が間奏の区間か（通常画面の [com.umeonigiri.chargescreensaver.lyrics.LyricWindow] と同じ判定）。 */
    positionIsInterlude: Boolean,
    interludeStartMs: Long,
    interludeEndMs: Long,
    media: MediaInfoState,
    /** 歌詞の同期位置（タイミング調整済み）。 */
    positionMs: Long,
    timingOffsetMs: Int,
    showInterludeDots: Boolean,
    /** 歌詞の色（M3E の onSurface）。 */
    color: Color,
    baseAlpha: Float,
    haptics: SettingHaptics,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
    /**
     * 歌詞の大きさの倍率（%・v1.9.2）。
     *
     * 依頼：「歌詞の大きさを調整できるように（その場プレビュー付き＆個別/両方対応）」。
     * 行の高さ・行間・間奏の行の高さも同じ倍率で動かすので、文字だけが枠からはみ出さない。
     */
    fontScalePercent: Int = LyricsSizeScale.DEFAULT_PERCENT,
    /**
     * v2.3.9: 行の計測結果のキャッシュ（曲⇄歌詞タブを切り替えて歌詞タブを出し直すとき、
     * もう一度計測しないための入れ物）。呼び側（[PlayerMode]）が持ち回る。
     * 渡さないときはこの画面の中だけで覚える。
     */
    metricsCache: LyricShelfMetricsCache? = null,
    /**
     * v2.3.17: 現在行を置く上余白（dp）。既定は歌詞タブの [PlayerModeStyle.LYRIC_TOP_PADDING_DP]。
     * 縦画面ジャケット拡大のコンパクトな複数行歌詞では小さくして 2〜3 行が見えるようにする。
     */
    topPaddingDp: Float = PlayerModeStyle.LYRIC_TOP_PADDING_DP
) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val hasIntroInterlude = remember(lines) { PlayerLyricShelf.hasIntroInterlude(lines) }

    // 現在行の添字を小数のまま持つ。新しい曲・大きく飛んだシークでは、滑らずに合わせる。
    val slide = remember { Animatable(currentIndex.toFloat()) }
    // v1.7.2: 曲（歌詞のリスト）が変わったら、前の曲の行番号から滑らないよう即座に合わせる。
    //   （セカンドオピニオンの指摘：曲が変わっても slide が残り、前の曲の位置から
    //    高速スクロールして見えることがある）
    val songKey = lines.firstOrNull()?.let { Triple(lines.size, it.timeMs, it.text) } ?: lines.size
    var slideSongKey by remember { mutableStateOf(songKey) }
    LaunchedEffect(currentIndex, songKey) {
        val target = currentIndex.toFloat()
        val songChanged = songKey != slideSongKey
        slideSongKey = songKey
        if (songChanged || abs(target - slide.value) > 2f) {
            slide.snapTo(target)
        } else {
            // v1.9.2: 初速が銑く「シュッと跳ねて止まる」バネをやめ、動き出しから終わりまで
            //   なめらかに減速するイージングへ（依頼：「歌詞をもっと自然に上がるように」）。
            //   Apple Music の歌詞の送りに近い、終わりに向かってゆっくり静まるカーブ。
            slide.animateTo(
                targetValue = target,
                animationSpec = tween(
                    durationMillis = PlayerLyricShelf.slideMillis(),
                    easing = LYRIC_SLIDE_EASING
                )
            )
        }
    }

    // v1.9.17: 手動スクロール（曲全体の歌詞を上下にスワイプして閲覧する）。
    //   ユーザーのドラッグ入力でだけ manualActive を立て、自動追従（slide）による移動は
    //   手動操作として扱わない。曲が変わったら状態をリセットする（remember のキー）。
    val scope = rememberCoroutineScope()
    var manualActive by remember(songKey) { mutableStateOf(false) }
    var manualOffsetPx by remember(songKey) { mutableFloatStateOf(0f) }
    // 手動スクロール中は、自動追従の基準（現在行の位置）を操作開始時の位置で止める。
    var manualAnchorSlide by remember(songKey) { mutableFloatStateOf(0f) }
    var lastManualInputMs by remember(songKey) { mutableLongStateOf(0L) }
    var returnJob by remember(songKey) { mutableStateOf<Job?>(null) }
    var flingJob by remember(songKey) { mutableStateOf<Job?>(null) }
    val scrollBounds = remember(songKey) { ShelfScrollBounds() }
    val latestCurrentIndex by rememberUpdatedState(currentIndex)
    DisposableEffect(songKey) {
        onDispose {
            returnJob?.cancel()
            flingJob?.cancel()
        }
    }

    // 手動スクロールを始める（ドラッグ・行のタップ）。
    //   行へ渡すコールバックなので、組み直しのたびに別インスタンスにならないよう remember する。
    val beginManual: () -> Unit = remember(songKey) {
        {
            if (!manualActive) {
                manualActive = true
                manualAnchorSlide = slide.value
                manualOffsetPx = 0f
            }
            lastManualInputMs = SystemClock.elapsedRealtime()
            returnJob?.cancel()
            flingJob?.cancel()
        }
    }
    val manualDragState = rememberDraggableState { delta ->
        beginManual()
        manualOffsetPx = scrollBounds.clamp(manualOffsetPx + delta, manualAnchorSlide)
    }

    // 最後の手動操作から5秒間なければ、現在の再生位置の歌詞へ滑らかに戻す。
    //   自動スクロールは manualOffsetPx / manualAnchorSlide を動かすだけで、
    //   手動操作（manualActive・lastManualInputMs）としては検出されない。
    LaunchedEffect(manualActive, songKey) {
        if (!manualActive) return@LaunchedEffect
        while (isActive) {
            val remaining = LyricsManualScroll.MANUAL_SCROLL_IDLE_MS -
                (SystemClock.elapsedRealtime() - lastManualInputMs)
            if (remaining > 0L) {
                delay(remaining.coerceAtMost(100L))
                continue
            }
            // 行の切り替えアニメーション中なら、落ち着いてから戻す。
            if (slide.isRunning) {
                delay(32L)
                continue
            }
            val targetSlide = latestCurrentIndex.toFloat()
            if (manualOffsetPx == 0f && abs(manualAnchorSlide - targetSlide) < 0.001f) {
                manualActive = false
                break
            }
            val startOffset = manualOffsetPx
            val startAnchor = manualAnchorSlide
            val duration = LyricsManualScroll.returnAnimationMillis()
            val job = launch {
                val startTime = SystemClock.elapsedRealtime()
                while (isActive) {
                    val t = ((SystemClock.elapsedRealtime() - startTime).toFloat() / duration)
                        .coerceIn(0f, 1f)
                    val eased = LYRIC_SLIDE_EASING.transform(t)
                    manualOffsetPx = startOffset * (1f - eased)
                    manualAnchorSlide = startAnchor + (targetSlide - startAnchor) * eased
                    if (t >= 1f) break
                    delay(16L)
                }
            }
            returnJob = job
            job.join()
            returnJob = null
            if (LyricsManualScroll.isIdle(lastManualInputMs, SystemClock.elapsedRealtime()) &&
                !slide.isRunning &&
                abs(manualAnchorSlide - slide.value) < 0.001f
            ) {
                manualActive = false
                break
            }
        }
    }

    val textAlign = if (media.artist.isNotBlank()) TextAlign.Start else TextAlign.Center
    val dotsStartAligned = PlayerLyricShelf.dotsStartAligned(textAlign)

    // v1.9.2: 歌詞の大きさ（設定の倍率）。行間・行の高さも同じ比率で動かす。
    val lyricFontSp = LyricsSizeScale.sp(PlayerModeStyle.LYRIC_CURRENT_FONT_SIZE_SP, fontScalePercent)
    val lyricLineHeightSp = LyricsSizeScale.sp(
        PlayerModeStyle.LYRIC_CURRENT_LINE_HEIGHT_SP,
        fontScalePercent
    )
    // v1.9.12: 背景ボーカル（コーラス）は、前後の行よりさらに少し小さい文字で出す。
    val bgFontSp = BackgroundLyrics.fontSizeSp(
        LyricsSizeScale.sp(PlayerModeStyle.LYRIC_NEIGHBOR_FONT_SIZE_SP, fontScalePercent)
    )
    val bgLineHeightSp = BackgroundLyrics.fontSizeSp(
        LyricsSizeScale.sp(PlayerModeStyle.LYRIC_NEIGHBOR_LINE_HEIGHT_SP, fontScalePercent)
    )

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            // v1.9.17: 上下のドラッグで手動スクロール。自動追従（slide のアニメーション）は
            //   ここを通らないので、ユーザーのドラッグ入力だけを手動操作として扱う。
            .draggable(
                state = manualDragState,
                orientation = Orientation.Vertical,
                onDragStarted = { beginManual() },
                onDragStopped = { velocity ->
                    lastManualInputMs = SystemClock.elapsedRealtime()
                    if (manualActive && abs(velocity) > MANUAL_FLING_MIN_VELOCITY) {
                        flingJob?.cancel()
                        flingJob = scope.launch {
                            val decay = AnimationState(
                                initialValue = manualOffsetPx,
                                initialVelocity = velocity
                            )
                            decay.animateDecay(
                                animationSpec = exponentialDecay(
                                    frictionMultiplier = MANUAL_FLING_FRICTION,
                                    absVelocityThreshold = MANUAL_FLING_STOP_VELOCITY
                                )
                            ) {
                                val clamped = scrollBounds.clamp(decay.value, manualAnchorSlide)
                                manualOffsetPx = clamped
                                if (clamped != decay.value) cancelAnimation()
                                lastManualInputMs = SystemClock.elapsedRealtime()
                            }
                        }
                    }
                }
            )
    ) {
        val widthPx = with(density) { maxWidth.roundToPx() }.coerceAtLeast(1)
        val gapDp = LyricsSizeScale.dp(PlayerModeStyle.LYRIC_LINE_GAP_DP, fontScalePercent)
        // v1.7.5: 行を組む幅・スタイル・浮き上がりの余白を、実描画（`SweptLyricRow`）と
        //   まったく同じにする。v1.7.4 まではパネル全幅・テーマの文字設定なしで測っていたため、
        //   実際には2行に折り返す行を「1行」と判定し、枠からはみ出して下の歌詞に被っていた。
        val gutterPx = with(density) { LyricRowFit.SIDE_GUTTER_DP.dp.toPx() }
        val measureWidthPx = LyricRowFit.measureWidthPx(widthPx, gutterPx)
        val liftPx = with(density) { LyricLift.liftDp(lyricFontSp).dp.toPx() }
        val baseStyle = LocalTextStyle.current
        val currentStyle = remember(baseStyle, textAlign, fontScalePercent) {
            LyricRowFit.rowTextStyle(
                base = baseStyle,
                fontSize = lyricFontSp.sp,
                lineHeight = lyricLineHeightSp.sp,
                bold = true,
                textAlign = textAlign
            )
        }
        // v1.9.12: 背景ボーカルの行を測るための組み方（測定と描画で同じものを使う）。
        val backgroundStyle = remember(baseStyle, textAlign, fontScalePercent) {
            LyricRowFit.rowTextStyle(
                base = baseStyle,
                fontSize = bgFontSp.sp,
                lineHeight = bgLineHeightSp.sp,
                bold = false,
                textAlign = textAlign
            )
        }
        // v1.7.4: 行の高さは行ごとに1回だけ測って使い回す。
        //   行が変わるたびに範囲（first..last）がずれて全部を測り直すと、そのフレームだけ
        //   組み立てが重くなって段の切り替えがガクつくため。幅が変われば測り直す。
        val interludeRowDp = LyricsSizeScale.dp(
            PlayerModeStyle.LYRIC_INTERLUDE_ROW_DP,
            fontScalePercent
        )
        val interludeFullHeightDp = PlayerLyricShelf.interludeRowHeightDp(
            gapDp = gapDp,
            interludeRowDp = interludeRowDp
        )
        val bgLiftPx = with(density) { LyricLift.liftDp(bgFontSp).dp.toPx() }
        // v1.9.21: ロングトーン（1秒以上伸ばす語、v1.9.26から1秒）のある行は、追加の持ち上がりぶんだけ
        //   枠を高くする（描く側 [SweptLyricRow] と同じ計算を使う）。
        val mainExtraLiftPx = with(density) { LyricLongTone.extraLiftDp(lyricFontSp).dp.toPx() }
        val bgExtraLiftPx = with(density) { LyricLongTone.extraLiftDp(bgFontSp).dp.toPx() }
        val heightCache = remember(
            lines, widthPx, gapDp, currentStyle, backgroundStyle, fontScalePercent, metricsCache
        ) {
            metricsCache?.forConfig(
                lines = lines,
                widthPx = widthPx,
                gapDp = gapDp,
                currentStyle = currentStyle,
                backgroundStyle = backgroundStyle,
                fontScalePercent = fontScalePercent,
                density = density.density
            ) ?: HashMap<Int, ShelfRowMetrics>()
        }
        val singleRowDp = PlayerLyricShelf.rowHeightDp(
            textHeightDp = lyricLineHeightSp,
            gapDp = gapDp
        )
        val below = PlayerLyricShelf.rowsBelowCount(maxHeight.value, singleRowDp)
        val rawRange = PlayerLyricShelf.visibleRange(
            count = lines.size,
            anchor = currentIndex,
            below = below
        )
        // 前奏の枠（-1）を出すかは**歌詞そのもの**から決める（v1.7.4）。
        //   再生位置で決めるとイントロの途中で枠が出入りし、1行目が32dp飛んでいた。
        //   前奏の「・・・」が無い曲は、最初の行を現在行の位置に置く（-1 の枠は作らない）。
        val baseRange = PlayerLyricShelf.rangeWithIntroSlot(
            range = rawRange,
            showIntroSlot = PlayerLyricShelf.introSlotVisible(
                currentIndex = currentIndex,
                hasIntroInterlude = hasIntroInterlude
            )
        )
        // v1.9.17: 手動スクロール中は曲全体の歌詞を並べ、曲中のどこまでも閲覧できるようにする。
        val range = if (manualActive && lines.isNotEmpty()) {
            if (hasIntroInterlude) -1..(lines.size - 1) else 0..(lines.size - 1)
        } else {
            baseRange
        }
        if (range.isEmpty()) return@BoxWithConstraints

        val first = range.first
        val candidateCount = range.last - first + 1
        val viewportDp = maxHeight.value
        // v2.3.9: 計測（TextMeasurer）を全部先にやらず、画面の高さが実際に埋まるまでにする。
        //   英語歌詞のように1行が2〜3行に折り返す行は1行ぶんの高さが大きいので、
        //   歌詞タブを開いた瞬間に最大20〜30行を一気に計測していたのが、タブ切り替えや
        //   歌詞タブ表示の最初のフレームのカクつきの原因になっていた。
        //   現在行から下へ積み上げた高さがビューポート＋2行を超えたところで打ち切る
        //   （画面外の行は描いても見えない。段ずれのあいだも下が空かないよう 2行分の余裕を持たせる）。
        //   手動スクロール中は曲全体を並べるので打ち切らない。
        val anchorStart = maxOf(first, currentIndex)
        val metrics: Array<ShelfRowMetrics> = remember(
            first, range.last, currentIndex, widthPx, gapDp, currentStyle, backgroundStyle,
            heightCache, interludeFullHeightDp, density.density, viewportDp, manualActive, singleRowDp
        ) {
            val out = ArrayList<ShelfRowMetrics>(candidateCount)
            var visibleDp = 0f
            val limitDp = viewportDp + singleRowDp * 2f
            for (offset in 0 until candidateCount) {
                val index = first + offset
                val metric = heightCache.getOrPut(index) {
                    measureShelfRow(
                        index = index,
                        lines = lines,
                        measurer = measurer,
                        currentStyle = currentStyle,
                        backgroundStyle = backgroundStyle,
                        measureWidthPx = measureWidthPx,
                        mainLiftPx = liftPx,
                        bgLiftPx = bgLiftPx,
                        // v1.9.21: ロングトーンのある行・区間の追加の持ち上がり。
                        mainExtraLiftPx = mainExtraLiftPx,
                        bgExtraLiftPx = bgExtraLiftPx,
                        densityValue = density.density,
                        gapDp = gapDp,
                        interludeFullHeightDp = interludeFullHeightDp
                    )
                }
                out += metric
                if (index >= anchorStart) {
                    visibleDp += if (metric.isInterludeRow) {
                        metric.interludeHeightDp
                    } else {
                        var rowDp = metric.mainHeightDp
                        metric.backgroundHeightsDp.forEach { h -> rowDp += h }
                        rowDp
                    }
                }
                if (!manualActive && index >= anchorStart && visibleDp >= limitDp) break
            }
            out.toTypedArray()
        }
        val rangeCount = metrics.size
        // 大きく飛んだ位置（シーク）では、アニメーションを再生し直さず即座に合わせる。
        val seekTracker = remember { ShelfSeekTracker() }
        val isJump = remember(positionMs) { seekTracker.isJump(positionMs) }
        val rowHeightsDp = FloatArray(rangeCount)
        val bgFractions = Array(rangeCount) { NO_BG_FRACTIONS }
        for (offset in 0 until rangeCount) {
            val index = first + offset
            val metric = metrics[offset]
            key(index, songKey) {
                if (metric.isInterludeRow) {
                    // 間奏の行は、表示対象の間奏に入っているときだけ高さを持つ。
                    val dotsVisible = showInterludeDots && PlayerLyricShelf.showsAnimatedDots(
                        isCurrent = index == currentIndex,
                        positionIsInterlude = positionIsInterlude
                    )
                    val fraction = rememberPresenceFraction(
                        visible = dotsVisible,
                        snap = isJump,
                        enterMillis = PlayerLyricShelf.dotsHeightMillis(),
                        exitMillis = PlayerLyricShelf.dotsHeightMillis()
                    )
                    rowHeightsDp[offset] = metric.interludeHeightDp * fraction
                } else if (metric.backgroundSegments.isEmpty()) {
                    rowHeightsDp[offset] = metric.mainHeightDp
                } else {
                    val line = lines.getOrNull(index)
                    val displayEndMs = BackgroundLyrics.displayEndOf(lines, index, media.durationMs)
                    val fractions = FloatArray(metric.backgroundSegments.size)
                    var extraDp = 0f
                    metric.backgroundSegments.forEachIndexed { i, segment ->
                        val visible = line != null && BackgroundLyrics.isDisplayedAt(
                            line = line,
                            segment = segment,
                            displayEndMs = displayEndMs,
                            positionMs = positionMs
                        )
                        val fraction = rememberPresenceFraction(
                            visible = visible,
                            snap = isJump,
                            enterMillis = BackgroundLyrics.appearMillis(),
                            exitMillis = BackgroundLyrics.disappearMillis()
                        )
                        fractions[i] = fraction
                        extraDp += metric.backgroundHeightsDp[i] * fraction
                    }
                    bgFractions[offset] = fractions
                    rowHeightsDp[offset] = metric.mainHeightDp + extraDp
                }
            }
        }
        val offsetsPx = PlayerLyricShelf.offsetsPx(rowHeightsDp, density.density)
        val topPaddingPx = with(density) { topPaddingDp.dp.toPx() }
        val viewportPx = with(density) { maxHeight.toPx() }
        // 手動スクロールの可動範囲の計算に使う（状態ではないので組み直しは起きない）。
        scrollBounds.offsetsPx = offsetsPx
        scrollBounds.firstIndex = first
        scrollBounds.topPaddingPx = topPaddingPx
        scrollBounds.viewportPx = viewportPx

        Column(
            modifier = Modifier
                .fillMaxWidth()
                // v1.7.7: 列を**親の高さいっぱいの制約で切らない**。
                //   依頼：「なんか歌詞の下の方が切れてる」。
                //   制約のある Column は行を「残りの高さ」の中で測るため、下の方の行は
                //   `.height()` が残りぶんまでに縮められ、最後は高さ0になって消えていた
                //   （＝途中の行が頭だけ見えて、その下が真っ黒）。unbounded で各行を
                //   本来の高さのまま並べ、はみ出した所は外側の Box の `.clipToBounds()` が
                //   切り、下端は `BlendMode.DstIn` のフェードで薄く消える。
                .wrapContentHeight(align = Alignment.Top, unbounded = true)
                // 動かす量は描画のたびに読む（値が変わっても組み直さない＝ガクつかない）。
                .graphicsLayer {
                    if (manualActive) {
                        // v1.9.17: 手動スクロール中は操作開始時の行の位置を基準にして止める
                        //   （再生が進んでも自動追従で引き戻さない）。
                        val base = PlayerLyricShelf.translationPx(
                            offsetsPx = offsetsPx,
                            firstIndex = first,
                            slideIndex = manualAnchorSlide,
                            topPaddingPx = topPaddingPx
                        )
                        val anchor = PlayerLyricShelf.anchorOffsetPx(
                            offsetsPx = offsetsPx,
                            firstIndex = first,
                            slideIndex = manualAnchorSlide
                        )
                        val total = offsetsPx.getOrElse(offsetsPx.size - 1) { 0f }
                        val maxOffset = anchor.coerceAtLeast(0f)
                        val minOffset = minOf(0f, viewportPx - topPaddingPx + anchor - total)
                        translationY = base + manualOffsetPx.coerceIn(minOffset, maxOffset)
                    } else {
                        translationY = PlayerLyricShelf.translationPx(
                            offsetsPx = offsetsPx,
                            firstIndex = first,
                            slideIndex = slide.value,
                            topPaddingPx = topPaddingPx
                        )
                    }
                }
        ) {
            for (offset in 0 until rangeCount) {
                val index = first + offset
                // v1.7.6: 曲（歌詞のリスト）が変わったら行の状態（「・・・」を保っているかなど）も
                //   作り直す。添字だけで覚えていると、前の曲で「・・・」を出していた行が
                //   新しい曲でも文字を出さないままになる。
                key(index, songKey) {
                    val line = if (index < 0) null else lines.getOrNull(index)
                    val metric = metrics[offset]
                    // v1.9.17: いま再生位置で動く行（現在行・表示中の背景ボーカル）だけに
                    //   再生位置を渡す。手動スクロールで曲全体を並べても、他の行は組み直さない。
                    val bgLive = bgFractions[offset].any { it > 0f }
                    val rowPositionMs = if (index == currentIndex || bgLive) positionMs else 0L
                    PlayerLyricRow(
                        index = index,
                        line = line,
                        currentIndex = currentIndex,
                        heightDp = rowHeightsDp[offset],
                        // v2.3.8: 計測に使った幅（px）をそのまま描く側へ渡す（1px のズレで
                        //   折り返し行数が変わって 3 行目が切れるのを防ぐ）。
                        textMeasureWidthPx = measureWidthPx,
                        mainContentHeightDp = if (line?.hasWordTiming == true && index == currentIndex) {
                            metric.drawnHeightDp
                        } else {
                            metric.textHeightDp
                        },
                        slide = slide,
                        positionIsInterlude = positionIsInterlude,
                        interludeStartMs = interludeStartMs,
                        interludeEndMs = interludeEndMs,
                        showInterludeDots = showInterludeDots,
                        media = media,
                        positionMs = rowPositionMs,
                        timingOffsetMs = timingOffsetMs,
                        color = color,
                        baseAlpha = baseAlpha,
                        textAlign = textAlign,
                        dotsStartAligned = dotsStartAligned,
                        haptics = haptics,
                        onSeekTo = onSeekTo,
                        // v1.9.17: 行をタップしたら手動操作として時刻を更新し、
                        //   シーク直後に自動追従で別の位置へ戻されないようにする。
                        onRowTap = beginManual,
                        fontScalePercent = fontScalePercent,
                        bgFontSp = bgFontSp,
                        bgLineHeightSp = bgLineHeightSp,
                        // v1.9.15: 区間ごとの表示の進み（高さは行の高さに反映済み）。
                        bgFractions = bgFractions[offset]
                    )
                }
            }
        }
    }
}

/** 背景ボーカルの1区間に出す行数の上限（メインの行を押し出さないため）。v2.3.7: 2 → 3。 */
private const val BACKGROUND_ROW_MAX_LINES = 3

/** 背景ボーカルのタイミングが無い行の進みの目安。 */
private val NO_BG_FRACTIONS = FloatArray(0)

/** これ以上再生位置が飛んだら（250msの更新に比べて大きすぎる）シークとみなす。 */
private const val SEEK_JUMP_MS = 1_500L

/** 手動スクロールのフリングを始める最小の速さ（px/s、v1.9.17）。 */
private const val MANUAL_FLING_MIN_VELOCITY = 120f

/** 手動スクロールのフリングが止まる速さ（px/s、v1.9.17）。 */
private const val MANUAL_FLING_STOP_VELOCITY = 40f

/** 手動スクロールのフリングの摩擦係数（v1.9.17、既定の1.0と同じ）。 */
private const val MANUAL_FLING_FRICTION = 1.0f

/**
 * プレーヤーモードの歌詞の手動スクロールで、列をどこまで動かしてよいかの計算（v1.9.17）。
 * Compose の状態ではないので、更新しても組み直しを起こさない。
 */
private class ShelfScrollBounds {
    var offsetsPx: FloatArray = FloatArray(0)
    var firstIndex: Int = 0
    var topPaddingPx: Float = 0f
    var viewportPx: Float = 0f

    fun clamp(offset: Float, slideIndex: Float): Float {
        if (offsetsPx.size < 2) return 0f
        val anchor = PlayerLyricShelf.anchorOffsetPx(offsetsPx, firstIndex, slideIndex)
        val total = offsetsPx[offsetsPx.size - 1]
        // 先頭の行より上にはスクロールさせない（先頭は上余白の位置で止まる）。
        val maxOffset = anchor.coerceAtLeast(0f)
        // 最後の行が画面の下からはみ出さないところまで。
        val minOffset = minOf(0f, viewportPx - topPaddingPx + anchor - total)
        return offset.coerceIn(minOffset, maxOffset)
    }
}

/**
 * v2.3.9: 歌詞の行の計測結果（[ShelfRowMetrics]）を、曲⇄歌詞タブを切り替えても覚えておく入れ物。
 *
 * 歌詞タブは開くたびに組み立て直されるため、計測結果をこの中に残さないと、タブを
 * 切り替えるたびに同じ行を `TextMeasurer` で測り直していた（タブ切替の最初のフレームが重くなる）。
 * 曲（歌詞のリストの実体）・幅・文字設定・倍率・密度のどれかが変わったら、古い結果は捨てて測り直す。
 *
 * 状態ではないので、読み書きしても再コンポーズは起きない（UI スレッドだけで使う）。
 */
internal class LyricShelfMetricsCache {
    private var linesRef: List<LyricLine>? = null
    private var widthPx: Int = -1
    private var gapDp: Float = Float.NaN
    private var currentStyle: TextStyle? = null
    private var backgroundStyle: TextStyle? = null
    private var fontScalePercent: Int = -1
    private var density: Float = Float.NaN
    private var map: HashMap<Int, ShelfRowMetrics> = HashMap()

    /** いまの設定に合う計測結果の入れ物を返す。設定が変わっていたら作り直す。 */
    fun forConfig(
        lines: List<LyricLine>,
        widthPx: Int,
        gapDp: Float,
        currentStyle: TextStyle,
        backgroundStyle: TextStyle,
        fontScalePercent: Int,
        density: Float
    ): HashMap<Int, ShelfRowMetrics> {
        val same = linesRef === lines &&
            this.widthPx == widthPx &&
            this.gapDp == gapDp &&
            this.currentStyle == currentStyle &&
            this.backgroundStyle == backgroundStyle &&
            this.fontScalePercent == fontScalePercent &&
            this.density == density
        if (!same) {
            linesRef = lines
            this.widthPx = widthPx
            this.gapDp = gapDp
            this.currentStyle = currentStyle
            this.backgroundStyle = backgroundStyle
            this.fontScalePercent = fontScalePercent
            this.density = density
            map = HashMap()
        }
        return map
    }
}

/**
 * 歌詞タブの1行ぶんの計測結果（v1.9.15）。
 *
 * 高さは再生位置で変わるので、ここには「地の高さ（メインの歌詞）」「間奏のときに
 * 出す高さ」「背景ボーカルの区間とその高さ」だけを持つ。[mainHeightDp] には
 * 行間（gap）を含む（従来の [PlayerLyricShelf.measuredRowHeightDp] と同じ）。
 */
internal data class ShelfRowMetrics(
    val isInterludeRow: Boolean,
    val mainHeightDp: Float,
    val interludeHeightDp: Float,
    /** メインの歌詞の実際の高さ（dp。浮き上がり余白を除いた、テーマの Text と同じ）。 */
    val textHeightDp: Float,
    /** 単語同期の SweptLyricRow で描くときの高さ（dp。上下の浮き上がり余白を含む）。 */
    val drawnHeightDp: Float,
    val backgroundSegments: List<LyricLine>,
    val backgroundHeightsDp: List<Float>
)

/** [index] の行を測る。幅・スタイルが変わらない間は親のキャッシュが再利用する。 */
private fun measureShelfRow(
    index: Int,
    lines: List<LyricLine>,
    measurer: TextMeasurer,
    currentStyle: TextStyle,
    backgroundStyle: TextStyle,
    measureWidthPx: Int,
    mainLiftPx: Float,
    bgLiftPx: Float,
    mainExtraLiftPx: Float,
    bgExtraLiftPx: Float,
    densityValue: Float,
    gapDp: Float,
    interludeFullHeightDp: Float
): ShelfRowMetrics {
    val line = if (index < 0) null else lines.getOrNull(index)
    val text = line?.text.orEmpty()
    if (index < 0 || PlayerLyricShelf.isInterludeText(text)) {
        return ShelfRowMetrics(
            isInterludeRow = true,
            mainHeightDp = 0f,
            interludeHeightDp = interludeFullHeightDp,
            textHeightDp = 0f,
            drawnHeightDp = 0f,
            backgroundSegments = emptyList(),
            backgroundHeightsDp = emptyList()
        )
    }
    val layout = measurer.measure(
        text = AnnotatedString(text),
        style = currentStyle,
        // 描画側（`SweptLyricRow`）と同じ折り返し・同じ切れ方で測る。
        overflow = TextOverflow.Clip,
        softWrap = true,
        maxLines = LyricsMetrics.CURRENT_MAX_LINES,
        constraints = LyricRowFit.measureConstraints(measureWidthPx)
    )
    val d = if (densityValue.isFinite() && densityValue > 0f) densityValue else 1f
    val textHeightDp = layout.size.height.toFloat() / d
    // v1.9.21: その行にロングトーンがあるときだけ、追加の持ち上がりぶんも枠に含める。
    val extraLiftPx = if (LyricLongTone.hasLongTone(line?.words.orEmpty())) {
        mainExtraLiftPx
    } else {
        0f
    }
    val drawnHeightDp = LyricRowFit.drawnHeightPx(
        layout.size.height.toFloat(),
        mainLiftPx,
        extraLiftPx
    ) / d
    val mainHeightDp = PlayerLyricShelf.measuredRowHeightDp(
        textHeightPx = layout.size.height.toFloat(),
        liftPx = mainLiftPx,
        density = densityValue,
        gapDp = gapDp,
        extraLiftPx = extraLiftPx
    )
    val segments = BackgroundLyrics.segments(line)
    val backgroundHeights = segments.map { segment ->
        backgroundSegmentHeightDp(
            segment = segment,
            measurer = measurer,
            style = backgroundStyle,
            widthPx = measureWidthPx,
            densityValue = d,
            liftPx = bgLiftPx,
            extraLiftPx = bgExtraLiftPx
        )
    }
    return ShelfRowMetrics(
        isInterludeRow = false,
        mainHeightDp = mainHeightDp,
        interludeHeightDp = interludeFullHeightDp,
        textHeightDp = textHeightDp,
        drawnHeightDp = drawnHeightDp,
        backgroundSegments = segments,
        backgroundHeightsDp = backgroundHeights
    )
}

/** 背景ボーカルの1区間が占める高さ（dp）。描く側と同じ条件（幅・組み方）で測る。 */
private fun backgroundSegmentHeightDp(
    segment: LyricLine,
    measurer: TextMeasurer,
    style: TextStyle,
    widthPx: Int,
    densityValue: Float,
    liftPx: Float,
    // v1.9.21: ロングトーンのある区間の追加の持ち上がり（px）。
    extraLiftPx: Float = 0f
): Float {
    val layout = measurer.measure(
        text = AnnotatedString(segment.text),
        style = style,
        overflow = TextOverflow.Clip,
        softWrap = true,
        maxLines = BACKGROUND_ROW_MAX_LINES,
        constraints = LyricRowFit.measureConstraints(widthPx)
    )
    val d = if (densityValue.isFinite() && densityValue > 0f) densityValue else 1f
    val layoutHeightDp = layout.size.height.toFloat() / d
    // 単語同期の区間は SweptLyricRow が上下の浮き上がり余白ぶん高い。
    // v1.9.21: ロングトーンのある区間は、追加の持ち上がりぶんも含める。
    val extraPx = if (LyricLongTone.hasLongTone(segment.words)) {
        extraLiftPx
    } else {
        0f
    }
    val liftExtraDp = if (segment.hasWordTiming) ((liftPx + extraPx) * 2f) / d else 0f
    return layoutHeightDp + liftExtraDp
}

/**
 * 再生位置が大きく飛んだか（シーク）を見る小さな追跡器（v1.9.15）。
 * Compose の状態ではないので、覚えていても組み直しを起こさない。
 */
private class ShelfSeekTracker {
    private var lastPositionMs: Long? = null

    fun isJump(positionMs: Long): Boolean {
        val previous = lastPositionMs
        lastPositionMs = positionMs
        return previous != null && abs(positionMs - previous) > SEEK_JUMP_MS
    }
}

/**
 * 表示するか（[visible]）に合わせて 0f〜1f を滑らかに動かす（v1.9.15）。
 *
 * シークなどで大きく位置が飛んだとき（[snap]）はアニメーションを挟まず即座に合わせる。
 * 一時停止中は [visible] が変わらないのでアニメーションは再生されない。
 */
@Composable
private fun rememberPresenceFraction(
    visible: Boolean,
    snap: Boolean,
    enterMillis: Int,
    exitMillis: Int
): Float {
    val anim = remember { Animatable(if (visible) 1f else 0f) }
    LaunchedEffect(visible, snap) {
        val target = if (visible) 1f else 0f
        if (snap || anim.value == target) {
            anim.snapTo(target)
        } else {
            anim.animateTo(
                targetValue = target,
                animationSpec = tween(
                    durationMillis = if (visible) enterMillis else exitMillis,
                    easing = LYRIC_SLIDE_EASING
                )
            )
        }
    }
    return anim.value
}

/**
 * 1行ぶんの枠。移動・拡大縮小・濃さは [slide] からの距離で `graphicsLayer` の中だけで決める。
 *
 * v1.9.15: 行の高さが再生位置で伸縮する（背景ボーカル・間奏の「・・・」）ようになったため、
 * 中身は上端から置き、上余白で従来の見た目の位置（中央寄せのときと同じ位置）に合わせる。
 * 背景ボーカルは [bgFractions] の進みに合わせてフェード＋下からの持ち上がりで出入りし、
 * 高さの伸縮は親（[PlayerLyricShelfView]）が行の高さと列全体の位置に反映する。
 */
@Composable
private fun PlayerLyricRow(
    index: Int,
    line: LyricLine?,
    currentIndex: Int,
    heightDp: Float,
    /**
     * v2.3.8: 行の計測に使った文字の幅（px）。描く側の [Text] もこの幅ちょうどで組む
     * （計測と描画で幅が 1px ずれると、折り返しの境目で行数が変わって 3 行目が切れることがある）。
     */
    textMeasureWidthPx: Int,
    /** メインの歌詞の帯の高さ（dp。単語同期の SweptLyricRow か通常の Text かで決まる）。 */
    mainContentHeightDp: Float,
    slide: Animatable<Float, AnimationVector1D>,
    positionIsInterlude: Boolean,
    interludeStartMs: Long,
    interludeEndMs: Long,
    showInterludeDots: Boolean,
    media: MediaInfoState,
    positionMs: Long,
    timingOffsetMs: Int,
    color: Color,
    baseAlpha: Float,
    textAlign: TextAlign,
    dotsStartAligned: Boolean,
    haptics: SettingHaptics,
    onSeekTo: (Long) -> Unit,
    /** v1.9.17: 行をタップしたときに手動操作として時刻を更新する（自動追従で戻さない）。 */
    onRowTap: () -> Unit = {},
    /** v1.9.2: 歌詞の大きさの倍率（%）。 */
    fontScalePercent: Int = LyricsSizeScale.DEFAULT_PERCENT,
    /** v1.9.12: 背景ボーカルの文字の大きさ・行送り（sp）。 */
    bgFontSp: Float = PlayerModeStyle.LYRIC_NEIGHBOR_FONT_SIZE_SP,
    bgLineHeightSp: Float = PlayerModeStyle.LYRIC_NEIGHBOR_LINE_HEIGHT_SP,
    /** v1.9.15: 背景ボーカルの区間ごとの表示の進み（0 = 非表示、1 = 表示）。 */
    bgFractions: FloatArray = NO_BG_FRACTIONS
) {
    val isCurrent = index == currentIndex
    val text = line?.text.orEmpty()
    // 前奏の枠（-1）や、空行・記号だけの行は間奏の行として扱う。
    val isInterludeRow = index < 0 || PlayerLyricShelf.isInterludeText(text)
    // いまこの行が現在行で、そのあとの間奏に入っているか。
    val interludeNow = PlayerLyricShelf.showsAnimatedDots(isCurrent, positionIsInterlude)
    val showsDots = interludeNow && showInterludeDots
    // v1.7.6: いま「・・・」を出している行は、次の歌詞に移ったあとも歌詞を生やし直さない
    //   （スライドアウトしながら歌詞が復活してガクッと見えるのを防ぐ）。
    //   状態の更新は LaunchedEffect で行う（描画中の代入を避ける）。
    var dotsHold by remember { mutableStateOf(false) }
    LaunchedEffect(isCurrent, positionIsInterlude) {
        dotsHold = PlayerLyricShelf.nextDotsHold(
            holding = dotsHold,
            isCurrent = isCurrent,
            dotsNow = interludeNow
        )
    }
    // 歌詞の行でも、いまその間奏に入ったところなら「・・・」に切り替わる（通常画面と同じ）。
    val showsText = PlayerLyricShelf.showsTextWhileHolding(
        showsText = PlayerLyricShelf.showsText(isCurrent, positionIsInterlude, isText = !isInterludeRow),
        holding = dotsHold
    )
    val seekTarget = if (index < 0) interludeStartMs.coerceAtLeast(0L) else line?.timeMs ?: interludeStartMs
    // v1.9.17: 歌詞のタイミング調整値（timingOffsetMs）と整合するシーク先へ。
    //   再生位置 + timingOffsetMs がその行の開始時刻になる位置を探す。
    val seekPositionMs = LyricsManualScroll.seekPositionMs(
        lineTimeMs = seekTarget.coerceAtLeast(0L),
        timingOffsetMs = timingOffsetMs
    )
    val clickable = showsText || showsDots
    // v1.9.12: この行と一緒に歌われる背景ボーカル（コーラス）。
    // v1.9.15: 区間ごとの進み（[bgFractions]）で、出す・消すの見た目と高さを動かす。
    val bgSegments = if (isInterludeRow) emptyList() else BackgroundLyrics.segments(line)
    val bgColor = BackgroundLyrics.colorOf(color.copy(alpha = baseAlpha))

    val density = LocalDensity.current
    val currentFontSp = LyricsSizeScale.sp(PlayerModeStyle.LYRIC_CURRENT_FONT_SIZE_SP, fontScalePercent)
    val gapDp = LyricsSizeScale.dp(PlayerModeStyle.LYRIC_LINE_GAP_DP, fontScalePercent)
    val mainLiftDp = with(density) { LyricLift.liftDp(currentFontSp).dp.toPx() / density.density }
    val usesSweptMain = line != null && line.hasWordTiming && isCurrent
    // v1.9.15: 上端から置いたとき、以前の中央寄せと同じ位置にメインの歌詞が来る上余白。
    //   本来の行の高さ（文字 + 浮き上がり余白 + 行間）と中身の高さの差の半分。
    val mainTopInsetDp = gapDp / 2f + if (usesSweptMain) 0f else mainLiftDp
    val bgRisePx = with(density) { BackgroundLyrics.RISE_DP.dp.toPx() }

    val dotsContent: @Composable () -> Unit = {
        InterludeRow(
            color = color.copy(alpha = baseAlpha),
            minRowHeight = LyricsSizeScale.dp(
                PlayerModeStyle.LYRIC_INTERLUDE_ROW_DP,
                fontScalePercent
            ).dp,
            positionMs = positionMs,
            startMs = if (index < 0) 0L else interludeStartMs,
            endMs = interludeEndMs,
            animated = true,
            startAligned = dotsStartAligned,
            // v1.9.1: 左揃えのときの「・・・」を、歌詞の文字が始まる左位置に揃える。
            modifier = Modifier
                .testTag("playerLyricDots")
                .then(
                    if (dotsStartAligned) {
                        Modifier.padding(start = LyricRowFit.SIDE_GUTTER_DP.dp)
                    } else {
                        Modifier
                    }
                )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp.dp)
            // v1.7.5: 万一行の高さと中身の高さが食い違っても、はみ出した文字が
            //   下の歌詞に被らないようにする（高さ実描画と同じ条件で測っている）。
            //   v1.9.15: 高さの伸縮中もこのクリップの内側で中身が現れる。
            .clipToBounds()
            .then(if (isCurrent) Modifier.testTag("playerLyricCurrent") else Modifier)
            .graphicsLayer {
                val distance = PlayerLyricShelf.distanceOf(index, slide.value)
                val scale = PlayerLyricShelf.rowScale(distance)
                scaleX = scale
                scaleY = scale
                alpha = PlayerLyricShelf.rowAlpha(distance)
                // v1.7.3: 左揃えの歌詞は左端を基準に縮める（中央基準だと縮んだ行だけ字下げして見える）。
                transformOrigin = PlayerLyricShelf.rowTransformOrigin(textAlign)
            }
            .then(
                if (clickable) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        haptics.click()
                        onRowTap()
                        onSeekTo(seekPositionMs)
                    }
                } else {
                    Modifier
                }
            ),
        // 間奏の行は中央寄せ（拡がる高さの中心にドットが来る）。歌詞の行は上端から置き、
        // 上余白で従来の位置に合わせる（高さが伸び縮みしてもメインの歌詞が動かない）。
        contentAlignment = if (isInterludeRow) Alignment.CenterStart else Alignment.TopStart
    ) {
        if (isInterludeRow) {
            InterludeCrossfade(
                showText = false,
                showDots = showsDots,
                // 高さが伸び縮みしている間も中身は本来の大きさのまま中央に置く
                // （制約で潰れず、外側の clipToBounds で上下対称に現れる）。
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(align = Alignment.CenterVertically, unbounded = true),
                text = {},
                dots = { dotsContent() }
            )
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    // 高さの制約で子が縮められないよう、本来の高さのまま並べて外側で切る。
                    .wrapContentHeight(align = Alignment.Top, unbounded = true)
                    .padding(top = mainTopInsetDp.dp)
            ) {
                // 歌詞と「・・・」は `when` で入れ替えず重ねて濃さを補間する（v1.7.4）。
                // v1.9.15: 帯の高さを中身に合わせて固定し、文字が消えてもドットの位置が飛ばない。
                // v2.3.8: 計測高さちょうどの `height` だと、dp→px の丸めで 1px 足りないときに
                //   3行目の下端が切れることがあるので、下限だけ決める（文字は自然の高さで揃う）。
                InterludeCrossfade(
                    showText = showsText,
                    showDots = showsDots,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = mainContentHeightDp.dp),
                    text = {
                        // メインの歌詞（カラオケ行・通常の行）。
                        if (line != null && line.hasWordTiming && isCurrent) {
                            SweptLyricRow(
                                text = line.text,
                                words = line.words,
                                media = media,
                                fallbackPositionMs = positionMs,
                                color = color.copy(alpha = baseAlpha),
                                fontSize = LyricsSizeScale.sp(
                                    PlayerModeStyle.LYRIC_CURRENT_FONT_SIZE_SP,
                                    fontScalePercent
                                ).sp,
                                lineHeight = LyricsSizeScale.sp(
                                    PlayerModeStyle.LYRIC_CURRENT_LINE_HEIGHT_SP,
                                    fontScalePercent
                                ).sp,
                                minRowHeight = LyricsSizeScale.dp(
                                    PlayerModeStyle.LYRIC_CURRENT_LINE_HEIGHT_SP,
                                    fontScalePercent
                                ).dp,
                                bold = true,
                                textAlign = textAlign,
                                lineStartMs = line.timeMs,
                                lineEndMs = line.endMs,
                                timingOffsetMs = timingOffsetMs
                            )
                        } else {
                            Text(
                                text = text,
                                color = color.copy(alpha = baseAlpha),
                                fontSize = LyricsSizeScale.sp(
                                    PlayerModeStyle.LYRIC_CURRENT_FONT_SIZE_SP,
                                    fontScalePercent
                                ).sp,
                                lineHeight = LyricsSizeScale.sp(
                                    PlayerModeStyle.LYRIC_CURRENT_LINE_HEIGHT_SP,
                                    fontScalePercent
                                ).sp,
                                // v2.3.9（依頼「歌詞拡大時、小さい時だと1行に収まってても大きくなると2行に
                                //   なるときがあるから大きい時に合わせるようにして」）:
                                //   以前は前後の行だけ FontWeight 400（Normal）で描いていたが、行の計測と
                                //   現在行（SweptLyricRow・Text とも SemiBold）は 600 だった。Normal は
                                //   SemiBold よりわずかに狭いため、小さい（非アクティブ）ときは1行に
                                //   収まる行が、アクティブになって SemiBold になると2行に折り返していた。
                                //   前後の行も計測・現在行と同じ SemiBold で描き、折り返しの行数・位置を
                                //   大きい時にそろえる（区別は濃さと拡大率のまま）。
                                fontWeight = FontWeight.SemiBold,
                                textAlign = textAlign,
                                maxLines = LyricsMetrics.CURRENT_MAX_LINES,
                                overflow = TextOverflow.Ellipsis,
                                // v1.7.5: カラオケ行（`SweptLyricRow`）と同じ左右の余白で折り返す。
                                // v2.3.8: padding の四捨五入で計測と幅がずれないよう、計測と同じ px 幅で組む。
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .lyricExactWidth(textMeasureWidthPx)
                            )
                        }
                    },
                    dots = { dotsContent() }
                )
                // v1.9.15: 背景ボーカル。表示前・消えた後は組み立てず、高さも 0
                //   （親が [bgFractions] に合わせて行の高さを伸縮する）。
                bgSegments.forEachIndexed { i, segment ->
                    val fraction = bgFractions.getOrElse(i) { 0f }
                    if (fraction > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    alpha = fraction.coerceIn(0f, 1f)
                                    // 下から自然に現れ、消えるときは下へ抜ける。
                                    translationY = (1f - fraction.coerceIn(0f, 1f)) * bgRisePx
                                }
                        ) {
                            if (segment.hasWordTiming) {
                                SweptLyricRow(
                                    text = segment.text,
                                    words = segment.words,
                                    media = media,
                                    fallbackPositionMs = positionMs,
                                    color = bgColor,
                                    fontSize = bgFontSp.sp,
                                    lineHeight = bgLineHeightSp.sp,
                                    minRowHeight = bgLineHeightSp.dp,
                                    bold = false,
                                    textAlign = textAlign,
                                    // v1.9.13: 単語のタイミングがあれば、その範囲で塗る。
                                    lineStartMs = BackgroundLyrics.startMsOf(segment),
                                    lineEndMs = BackgroundLyrics.endMsOf(segment),
                                    maxLines = BACKGROUND_ROW_MAX_LINES,
                                    timingOffsetMs = timingOffsetMs
                                )
                            } else {
                                Text(
                                    text = segment.text,
                                    color = bgColor,
                                    fontSize = bgFontSp.sp,
                                    lineHeight = bgLineHeightSp.sp,
                                    fontWeight = FontWeight.Normal,
                                    textAlign = textAlign,
                                    maxLines = BACKGROUND_ROW_MAX_LINES,
                                    overflow = TextOverflow.Clip,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .lyricExactWidth(textMeasureWidthPx)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
