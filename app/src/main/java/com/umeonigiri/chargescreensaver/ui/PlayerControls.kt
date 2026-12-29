package com.umeonigiri.chargescreensaver.ui

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.umeonigiri.chargescreensaver.audio.AudioVisualizerMonitor
import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.BatteryState
import com.umeonigiri.chargescreensaver.data.LyricsAlignment
import com.umeonigiri.chargescreensaver.data.LyricsFontSize
import com.umeonigiri.chargescreensaver.data.LyricsSizeScale
import com.umeonigiri.chargescreensaver.data.PlayerLeftButtonAction
import com.umeonigiri.chargescreensaver.service.MediaModeControl
import com.umeonigiri.chargescreensaver.data.TrackTiming
import com.umeonigiri.chargescreensaver.lyrics.LyricLine
import com.umeonigiri.chargescreensaver.lyrics.LyricWindow
import com.umeonigiri.chargescreensaver.lyrics.LyricsProvider
import com.umeonigiri.chargescreensaver.service.MediaInfoState
import com.umeonigiri.chargescreensaver.service.PlaybackSeek
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * M3E のシークバー（v1.7.2）。
 *
 * 依頼：「シークバーは M3E の波形の表現、または太めのシークバーにして」。
 * 再生中は `LinearWavyProgressIndicator` がゆっくり波打ち、一時停止中とドラッグ中は
 * 真っ直ぐになる（位置を合わせたいときは波を止める）。ツマミは M3E のサムのように
 * ドラッグで大きく膨らむ。タップ／横ドラッグでシークできる（離したときに確定）。
 */
@Composable
internal fun PlayerSeekBar(
    media: MediaInfoState,
    currentMs: Long,
    durationMs: Long,
    isPlaying: Boolean,
    colors: PlayerM3Colors,
    hapticsEnabled: Boolean,
    hapticStrength: Float,
    onSeekTo: (Long) -> Unit,
    /** 曲の識別（曲が変わったらドラッグ中の位置を持ち越さない）。 */
    trackKey: String = "",
    /** バーの幅（この列の幅に対する割合・v1.9.1）。横向きの歌詞タブでは 7/8。 */
    widthFraction: Float = 1f
) {
    val seekable = durationMs > 0L
    // v1.7.2: 同じ長さの別の曲に切り替わっても、ドラッグ中のツマミが残らないように。
    var scrubFraction by remember(durationMs, trackKey) { mutableStateOf<Float?>(null) }
    val isScrubbing = scrubFraction != null
    // 曲が変わったらドラッグ状態を捨てる（ツマミが別の曲に張り付かない）。
    LaunchedEffect(trackKey) { scrubFraction = null }
    val progress = PlaybackSeek.progress(currentMs, durationMs)
    // v1.8.2: バーの進捗を「1秒ごとの画面更新」ではなく、**毎フレーム**進める。
    //
    //   依頼：「ジャケット拡大画面での操作バーの動きが滑らかではないから他の操作バーと
    //   同じようにして」。
    //   この画面のバーは横幅いっぱい（通常画面のバーは時間表示と並ぶのでもっと短い）ため、
    //   1秒ごとの飛びがはっきり見えていた。描画のたびにセッションの位置（位置を書いた時刻
    //   からの経過×速度）で進め、値を**描画フェーズでだけ**読むので、再コンポーズは増やさない
    //   （波の位相も途切れない）。
    val liveFraction = remember { mutableFloatStateOf(progress.coerceIn(0f, 1f)) }
    val latestMedia by rememberUpdatedState(media)
    val latestCurrentMs by rememberUpdatedState(currentMs)
    LaunchedEffect(isPlaying, isScrubbing, durationMs) {
        if (!isPlaying || isScrubbing || durationMs <= 0L) {
            liveFraction.floatValue = PlayerSeekSmoothing.restingFraction(
                currentMs = latestCurrentMs,
                durationMs = durationMs,
                scrubFraction = scrubFraction
            )
            return@LaunchedEffect
        }
        while (true) {
            liveFraction.floatValue = PlayerSeekSmoothing.liveFraction(
                media = latestMedia,
                durationMs = durationMs,
                nowElapsedMs = SystemClock.elapsedRealtime()
            )
            withFrameNanos { }
        }
    }
    // 描画用の進捗（ドラッグ中は指の位置を優先）。読み取りは描画フェーズの中だけで行う。
    val displayProgress: () -> Float = {
        (scrubFraction ?: liveFraction.floatValue).coerceIn(0f, 1f)
    }
    // シーク・当たり判定の計算に使う値（コンポーズ時の値でよい）。
    // v1.8.2: 描画は displayProgress を使うので、ここでは使わない。
    val haptics = rememberSettingHaptics(enabled = hapticsEnabled, strength = hapticStrength)

    val density = LocalDensity.current
    val activeStroke = remember(density.density) {
        Stroke(width = with(density) { PlayerM3.SEEK_STROKE_DP.dp.toPx() }, cap = StrokeCap.Round)
    }
    val trackStroke = remember(density.density) {
        Stroke(width = with(density) { PlayerM3.SEEK_TRACK_STROKE_DP.dp.toPx() }, cap = StrokeCap.Round)
    }
    val amplitude = PlayerM3.seekAmplitude(isPlaying = isPlaying, isScrubbing = isScrubbing)

    // v1.7.5: ツマミはスクリーンセーバー画面と同じ「縦長の角丸棒」（ドラッグ中は少し伸びる）。
    //   以前は丸い点（drawCircle）だった。
    val thumbWidth = SeekThumbStyle.WIDTH_DP.dp
    val thumbHeight by animateDpAsState(
        targetValue = if (isScrubbing) {
            SeekThumbStyle.SCRUB_HEIGHT_DP.dp
        } else {
            SeekThumbStyle.HEIGHT_DP.dp
        },
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 600f.motionStiffness()),
        label = "playerSeekThumbHeight"
    )
    // 縦棒の色は、半透明の primary を黒地に合成した**不透明な色**にする（v1.7.5）。
    //   alpha のまま描くと、後ろを通る波線・トラックが縦棒の内側で透けて見える。
    val thumbColor = remember(colors.primary) {
        Color(
            red = SeekThumbStyle.overBlack(colors.primary.red, colors.primary.alpha),
            green = SeekThumbStyle.overBlack(colors.primary.green, colors.primary.alpha),
            blue = SeekThumbStyle.overBlack(colors.primary.blue, colors.primary.alpha),
            alpha = SeekThumbStyle.OPAQUE_ALPHA
        )
    }

    val gestureModifier = if (seekable) {
        Modifier
            .pointerInput(durationMs) {
                detectTapGestures { offset ->
                    val f = PlaybackSeek.fractionAt(offset.x, size.width.toFloat())
                    haptics.click()
                    onSeekTo(PlaybackSeek.positionMsAt(f, durationMs))
                }
            }
            .pointerInput(durationMs) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        scrubFraction = PlaybackSeek.fractionAt(offset.x, size.width.toFloat())
                        haptics.click()
                    },
                    onHorizontalDrag = { change, _ ->
                        val f = PlaybackSeek.fractionAt(change.position.x, size.width.toFloat())
                        scrubFraction = f
                        haptics.sliderTick(f, steps = 20)
                    },
                    onDragEnd = {
                        val f = scrubFraction
                        scrubFraction = null
                        haptics.sliderReleased()
                        if (f != null) onSeekTo(PlaybackSeek.positionMsAt(f, durationMs))
                    },
                    onDragCancel = { scrubFraction = null }
                )
            }
    } else {
        Modifier
    }

    val safeWidthFraction = if (widthFraction.isFinite()) widthFraction.coerceIn(0.3f, 1f) else 1f
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
    Column(modifier = Modifier.fillMaxWidth(safeWidthFraction)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(PlayerModeStyle.SEEK_ROW_HEIGHT_DP.dp)
                .then(gestureModifier)
                .testTag("playerSeekRow"),
            contentAlignment = Alignment.Center
        ) {
            // v1.7.5: スクリーンセーバー画面のシークバーと同じ仕様に揃える。
            //   ① 未再生のトラックと再生済みの波線を別々に描き、波線は縦棒の中心より右へ描かない
            //   ② ツマミは縦長の角丸棒（ドラッグ中は少し伸びる）
            //   ③ 縦棒の背後に少し太い下地を引いて、後ろの波線・トラックを塞ぐ
            //   ④ 色は白一色から、プレーヤーの M3E カラー（primary）へ
            LinearWavyProgressIndicator(
                // 未再生トラックは今と同じ進捗で描き、再生側の色だけ透明にする
                // （進捗 0 にするとトラックが波線の下を全幅で走り、波の位相がずれたときにのぞく）。
                progress = displayProgress,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(PlayerM3.SEEK_HEIGHT_DP.dp)
                    .clearAndSetSemantics { },
                color = Color.Transparent,
                trackColor = colors.outlineVariant,
                stroke = activeStroke,
                trackStroke = trackStroke,
                gapSize = 0.dp,
                stopSize = 0.dp,
                amplitude = { amplitude },
                wavelength = WaveMotion.wavelength,
                waveSpeed = WaveMotion.speed
            )
            LinearWavyProgressIndicator(
                progress = displayProgress,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(PlayerM3.SEEK_HEIGHT_DP.dp)
                    .drawWithContent {
                        // 曲の長さが分からないときは縦棒を出さないので、クリップしない。
                        if (!seekable) {
                            this@drawWithContent.drawContent()
                        } else {
                            // 波打つバーは StrokeCap.Round なので、そのままだと丸い線端が
                            // 進捗位置から線幅の半分だけ右へはみ出し、縦棒の右に飛び出て見える。
                            val centerX = PlaybackSeek.thumbCenterX(
                                fraction = displayProgress(),
                                widthPx = size.width,
                                thumbHalfWidthPx = thumbWidth.toPx() / 2f
                            )
                            clipRect(right = centerX) {
                                this@drawWithContent.drawContent()
                            }
                        }
                    }
                    .clearAndSetSemantics { },
                color = colors.primary,
                trackColor = Color.Transparent,
                stroke = activeStroke,
                trackStroke = trackStroke,
                // 縦棒が波線とトラックの継ぎ目を埋めるので gap は 0 にする
                gapSize = 0.dp,
                stopSize = 0.dp,
                amplitude = { amplitude },
                wavelength = WaveMotion.wavelength,
                waveSpeed = WaveMotion.speed
            )
            // 現在位置の縦長の棒（M3E のシークバーのサム）
            if (seekable) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("playerSeekThumb")
                ) {
                    val centerX = PlaybackSeek.thumbCenterX(
                        fraction = displayProgress(),
                        widthPx = size.width,
                        thumbHalfWidthPx = thumbWidth.toPx() / 2f
                    )
                    val centerY = size.height / 2f
                    val halfHeight = thumbHeight.toPx() / 2f
                    // 下地：縦棒より左右 1dp ずつ太く引いて、後ろの波線（丸い線端）と
                    // トラックを完全に隠す。プレーヤーのシークバーがある位置（画面の下から
                    // 1/4 あたり）は、背景のアンビエントグラデーション（上 64% まで）が
                    // もう黒なので、黒の下地で見た目が変わらない。
                    drawLine(
                        color = Color.Black,
                        start = Offset(centerX, centerY - halfHeight),
                        end = Offset(centerX, centerY + halfHeight),
                        strokeWidth = SeekThumbStyle.backingWidthDp().dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = thumbColor,
                        start = Offset(centerX, centerY - halfHeight),
                        end = Offset(centerX, centerY + halfHeight),
                        strokeWidth = thumbWidth.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = PlayerModeStyle.durationLabel(
                    scrubFraction?.let { PlaybackSeek.positionMsAt(it, durationMs) } ?: currentMs
                ),
                color = colors.onSurfaceVariant,
                fontSize = PlayerModeStyle.TIME_FONT_SIZE_SP.sp,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = PlayerModeStyle.durationLabel(durationMs),
                color = colors.onSurfaceVariant,
                fontSize = PlayerModeStyle.TIME_FONT_SIZE_SP.sp,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }
    }
    }
}

/**
 * シークバーと再生コントロール（曲タブ・歌詞タブ共通）。
 *
 * 歌詞タブでも同じ位置・同じ操作でシークと再生ができるよう、1か所にまとめた（v1.7.0）。
 */
@Composable
internal fun PlayerTransport(
    media: MediaInfoState,
    currentMs: Long,
    colors: PlayerM3Colors,
    baseAlpha: Float,
    adjustActive: Boolean,
    hapticsEnabled: Boolean,
    hapticStrength: Float,
    onSeekTo: (Long) -> Unit,
    onPreviousTrack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onToggleAdjust: () -> Unit,
    /**
     * シークバーの幅（このまとまりの幅に対する割合・v1.9.1）。
     * 横向きの歌詞タブでは 7/8 にして、曲の位置操作バーを少し短くする。
     */
    seekWidthFraction: Float = 1f,
    /** v1.9.7: 通常画面⇄プレーヤーの移動のために、3つのボタンの位置を記録する。 */
    jacketFlight: JacketFlightState? = null,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth().testTag("playerTransport")) {
        PlayerSeekBar(
            media = media,
            currentMs = currentMs,
            durationMs = media.durationMs,
            isPlaying = media.isPlaying,
            colors = colors,
            hapticsEnabled = hapticsEnabled,
            hapticStrength = hapticStrength,
            onSeekTo = onSeekTo,
            trackKey = media.title + "\u0000" + media.artist,
            widthFraction = seekWidthFraction
        )

        Spacer(modifier = Modifier.height(PlayerModeStyle.SEEK_TO_CONTROLS_GAP_DP.dp))

        PlayerControls(
            isPlaying = media.isPlaying,
            colors = colors,
            adjustActive = adjustActive,
            jacketFlight = jacketFlight,
            onSkipBack = {
                onSeekTo(
                    PlayerModeStyle.shiftedPositionMs(
                        currentMs = currentMs,
                        deltaMs = -10_000L,
                        durationMs = media.durationMs
                    )
                )
            },
            // v2.5.18: 左端に「10秒送り」を割り当てたとき用。
            onSeekForward = {
                onSeekTo(
                    PlayerModeStyle.shiftedPositionMs(
                        currentMs = currentMs,
                        deltaMs = 10_000L,
                        durationMs = media.durationMs
                    )
                )
            },
            onPreviousTrack = onPreviousTrack,
            onTogglePlayPause = onTogglePlayPause,
            onNextTrack = onNextTrack,
            onToggleAdjust = onToggleAdjust
        )
    }
}

/**
 * v2.5.18: 音楽プレーヤーの「1番左のボタン」に割り当てる機能と、シャッフル／リピートの状態。
 *
 * 左端のボタンの割り当て（[PlayerLeftButtonAction]）はアクティブなレイアウトの設定
 * （`settings.playerLeftButtonAction`）から、シャッフル／リピートの状態と操作は
 * [com.umeonigiri.chargescreensaver.service.MediaSessionHolder] から [PlayerMode] が受け取り、
 * CompositionLocal でここへ渡す（[PlayerSongTab]・[PlayerLyricsTab] の引数を増やさないため）。
 * 既定（何も提供しないとき）は v2.5.17 までと同じ「10秒戻し」。
 */
internal data class PlayerLeftSlot(
    val action: PlayerLeftButtonAction = PlayerLeftButtonAction.SEEK_BACK,
    val shuffleOn: Boolean = false,
    val repeatMode: Int = MediaModeControl.REPEAT_MODE_NONE,
    val onToggleShuffle: () -> Unit = {},
    val onCycleRepeat: () -> Unit = {}
)

/** v2.5.18: [PlayerLeftSlot] をプレーヤーの画面の奥から手前へ渡す。 */
internal val LocalPlayerLeftSlot = staticCompositionLocalOf { PlayerLeftSlot() }

/**
 * 再生コントロール（-10秒・前へ・再生/一時停止・次へ・タイミング調整）。v1.7.2 で M3E に。
 * v2.5.18: 左端は [LocalPlayerLeftSlot] の割り当て（既定はシャッフル・設定で変更可）に。
 *
 * 真ん中の再生ボタンだけ大きく、**再生中は角丸四角・一時停止中は円** にバネで形が変わる。
 * 押すと縮んで弾む（`motionStiffness()` で 0.75 倍速）。
 *
 * v1.7.3：左右のボタン（-10秒・前へ・次へ・タイミング調整）を、素の透明なアイコンから
 * **M3 1.5.0 の本物の Expressive なアイコンボタン**にした。
 * `FilledTonalIconButton` に `IconButtonDefaults.shapes()` を渡しているので、
 * ジャケットの色を薄く混ぜたトーナルな丸が、押しているあいだだけ角丸四角に近づく
 * （M3E の押下表現。形の変化もテーマの `MotionScheme` で 0.75 倍速）。
 * 中央の再生ボタンとはサイズ（66 / 52 / 46dp）と色の強さで階層をつける。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun PlayerControls(
    isPlaying: Boolean,
    colors: PlayerM3Colors,
    adjustActive: Boolean,
    /** v1.9.7: 通常画面⇄プレーヤーの移動のために、3つのボタンの位置を記録する。 */
    jacketFlight: JacketFlightState? = null,
    onSkipBack: () -> Unit,
    /** v2.5.18: 左端に「10秒送り」を割り当てたときの動作。 */
    onSeekForward: () -> Unit = {},
    onPreviousTrack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onToggleAdjust: () -> Unit
) {
    val leftSlot = LocalPlayerLeftSlot.current
    // v1.9.7: 前へ・再生/一時停止・次へは、通常画面の同じ3つと「1組の移動」でつながる。
    //   移動中は実物を alpha 0 で隠し、最前面の1組が位置と大きさを変えて運ぶ。
    val transportAlpha = if (jacketFlight?.isHidden(FlightPart.PREV) == true) 0f else 1f
    FlightPart.OPTIONAL.forEach { part ->
        if (part != FlightPart.INFO) {
            JacketSiteLifecycle(flight = jacketFlight, role = JacketSiteRole.PLAYER, part = part)
        }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // v2.5.18: 1番左のボタン（シャッフル・10秒戻し・10秒送り・リピート・なし から選べる）。
        when (leftSlot.action) {
            PlayerLeftButtonAction.SHUFFLE -> ShuffleButton(
                active = leftSlot.shuffleOn,
                colors = colors,
                onClick = leftSlot.onToggleShuffle
            )
            PlayerLeftButtonAction.REPEAT -> RepeatButton(
                mode = leftSlot.repeatMode,
                colors = colors,
                onClick = leftSlot.onCycleRepeat
            )
            PlayerLeftButtonAction.SEEK_BACK -> SkipSecondsButton(
                seconds = 10,
                backwards = true,
                colors = colors,
                onClick = onSkipBack
            )
            PlayerLeftButtonAction.SEEK_FORWARD -> SkipSecondsButton(
                seconds = 10,
                backwards = false,
                colors = colors,
                onClick = onSeekForward
            )
            // なし：ボタンは出さないが、同じ幅の場所を空けて中央の再生ボタンのバランスを保つ。
            PlayerLeftButtonAction.NONE -> Spacer(
                modifier = Modifier.size(PlayerModeStyle.OUTER_BUTTON_DP.dp)
            )
        }

        M3eTonalIconButton(
            sizeDp = PlayerModeStyle.SKIP_BUTTON_DP,
            containerColor = colors.surfaceContainerHigh,
            contentColor = colors.onSurface,
            onClick = onPreviousTrack,
            modifier = Modifier
                .alpha(transportAlpha)
                .jacketFlightSite(
                    flight = jacketFlight,
                    role = JacketSiteRole.PLAYER,
                    part = FlightPart.PREV
                )
        ) {
            Icon(
                imageVector = AppIcons.SkipPrevious,
                contentDescription = "前の曲",
                tint = colors.onSurface,
                modifier = Modifier.size(PlayerModeStyle.SKIP_ICON_DP.dp)
            )
        }

        // 大きな再生／一時停止ボタン（M3E の形が変わるボタン）
        M3ePlayButton(
            isPlaying = isPlaying,
            sizeDp = PlayerModeStyle.PLAY_BUTTON_DP,
            containerColor = colors.primary,
            contentColor = colors.onPrimary,
            onClick = onTogglePlayPause,
            modifier = Modifier
                .alpha(transportAlpha)
                .jacketFlightSite(
                    flight = jacketFlight,
                    role = JacketSiteRole.PLAYER,
                    part = FlightPart.PLAY
                ),
            cornerWhenPlayingDp = PlayerM3.PLAY_CORNER_DP,
            testTag = "playerPlayButton"
        )

        M3eTonalIconButton(
            sizeDp = PlayerModeStyle.SKIP_BUTTON_DP,
            containerColor = colors.surfaceContainerHigh,
            contentColor = colors.onSurface,
            onClick = onNextTrack,
            modifier = Modifier
                .alpha(transportAlpha)
                .jacketFlightSite(
                    flight = jacketFlight,
                    role = JacketSiteRole.PLAYER,
                    part = FlightPart.NEXT
                )
        ) {
            Icon(
                imageVector = AppIcons.SkipNext,
                contentDescription = "次の曲",
                tint = colors.onSurface,
                modifier = Modifier.size(PlayerModeStyle.SKIP_ICON_DP.dp)
            )
        }

        // 右外側：この曲の歌詞タイミング調整をすぐ開く（開いているあいだはトーンを強く）
        M3eTonalIconButton(
            sizeDp = PlayerModeStyle.OUTER_BUTTON_DP,
            containerColor = if (adjustActive) colors.secondaryContainer else colors.surfaceContainerLow,
            contentColor = if (adjustActive) colors.onSecondaryContainer else colors.onSurfaceVariant,
            onClick = onToggleAdjust
        ) {
            Icon(
                imageVector = AppIcons.Tune,
                contentDescription = "この曲の歌詞タイミング",
                tint = if (adjustActive) colors.onSecondaryContainer else colors.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * v2.5.18: 左端の「シャッフル」ボタン。
 *
 * オンのあいだは他の強調ボタン（タイミング調整を開いているとき）と同じく
 * secondaryContainer でトーンを強めて、いまオンであることを示す。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ShuffleButton(
    active: Boolean,
    colors: PlayerM3Colors,
    onClick: () -> Unit
) {
    M3eTonalIconButton(
        sizeDp = PlayerModeStyle.OUTER_BUTTON_DP,
        containerColor = if (active) colors.secondaryContainer else colors.surfaceContainerLow,
        contentColor = if (active) colors.onSecondaryContainer else colors.onSurfaceVariant,
        onClick = onClick,
        modifier = Modifier.testTag("playerLeftShuffle")
    ) {
        Icon(
            imageVector = AppIcons.Shuffle,
            contentDescription = if (active) "シャッフル オン" else "シャッフル オフ",
            tint = if (active) colors.onSecondaryContainer else colors.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

/**
 * v2.5.18: 左端の「リピート」ボタン。
 *
 * オフ→全曲→1曲→オフの順に切り替える。全曲・1曲のあいだはトーンを強め、
 * 1曲のときはアイコンを [AppIcons.RepeatOne] にする。
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun RepeatButton(
    mode: Int,
    colors: PlayerM3Colors,
    onClick: () -> Unit
) {
    val active = mode != MediaModeControl.REPEAT_MODE_NONE
    M3eTonalIconButton(
        sizeDp = PlayerModeStyle.OUTER_BUTTON_DP,
        containerColor = if (active) colors.secondaryContainer else colors.surfaceContainerLow,
        contentColor = if (active) colors.onSecondaryContainer else colors.onSurfaceVariant,
        onClick = onClick,
        modifier = Modifier.testTag("playerLeftRepeat")
    ) {
        Icon(
            imageVector = if (mode == MediaModeControl.REPEAT_MODE_ONE) AppIcons.RepeatOne else AppIcons.Repeat,
            contentDescription = MediaModeControl.repeatLabel(mode),
            tint = if (active) colors.onSecondaryContainer else colors.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

/** 丸い矢印＋数字の「10秒戻る」（v1.7.3 から M3E のトーナルなアイコンボタン）。 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SkipSecondsButton(
    seconds: Int,
    backwards: Boolean,
    colors: PlayerM3Colors,
    onClick: () -> Unit
) {
    val tint = colors.onSurface.copy(alpha = colors.onSurface.alpha * 0.85f)
    M3eTonalIconButton(
        sizeDp = PlayerModeStyle.OUTER_BUTTON_DP,
        containerColor = colors.surfaceContainerLow,
        contentColor = tint,
        onClick = onClick
    ) {
        Box(contentAlignment = Alignment.Center) {
            // v2.5.18: 10秒送り（backwards = false）は左右反転して描く（数字はそのまま）。
            Canvas(modifier = Modifier.size(26.dp).graphicsLayer {
                if (!backwards) scaleX = -1f
            }) {
                val stroke = 1.5.dp.toPx()
                val radius = size.minDimension / 2f - stroke
                drawArc(
                    color = tint,
                    startAngle = 120f,
                    sweepAngle = 300f,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                    topLeft = Offset(
                        (size.width - radius * 2f) / 2f,
                        (size.height - radius * 2f) / 2f
                    ),
                    size = Size(radius * 2f, radius * 2f)
                )
                // 矢印の頭（円弧の始点に小さな三角）
                val angle = Math.toRadians(120.0)
                val cx = size.width / 2f
                val cy = size.height / 2f
                val tipX = cx + (radius * kotlin.math.cos(angle)).toFloat()
                val tipY = cy + (radius * kotlin.math.sin(angle)).toFloat()
                val head = 3.2.dp.toPx()
                val path = Path().apply {
                    moveTo(tipX - head * 0.2f, tipY - head)
                    lineTo(tipX + head * 0.9f, tipY - head * 0.2f)
                    lineTo(tipX - head * 0.9f, tipY + head * 0.2f)
                    close()
                }
                drawPath(path, color = tint)
            }
            Text(
                text = "$seconds",
                color = tint,
                fontSize = 8.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
