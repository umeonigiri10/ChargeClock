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
 * その曲の歌詞タイミングを、プレーヤーからすぐ微調整できるシート。
 *
 * v1.7.3：通知スロットのスペースに**重ねる**シートにした（以前は下に
 * `expandVertically` で挿入していたので、開くと歌詞と再生コントロールが押し上げられていた）。
 * 開いてもレイアウトの高さは変わらない。
 *
 * v2.1.15：タイミング調整は通知スロットに閉じ込めず、**操作バーのレイヤーの上**に
 * 重ねて表示する（親の Box の上層に配置する）。地色は下が透けない不透明な
 * [PlayerM3Colors.panelOverlay] のまま。パネル上のタッチが背後の操作バーへ抜けないよう、
 * Surface 自身がタッチを受け止める。閉じるのは右上の×ボタン（または操作バーの
 * タイミングボタンをもう一度押す）。
 *
 * v2.4.0: 他の操作カードと同じく、ドラッグで移動・勢いよく投げると端へ隠れる・
 * つまみで再表示に対応する（[FloatingDismissPanelHost]）。パネルのスライダーやボタンの
 * 操作はそのまま（スライダーは子のドラッグとして優先される）。
 */
@Composable
internal fun PlayerTimingPanel(
    visible: Boolean,
    offsetMs: Int,
    commonOffsetMs: Int,
    saved: Boolean,
    colors: PlayerM3Colors,
    baseAlpha: Float,
    onTimingChange: (Int) -> Unit,
    onReset: (() -> Unit)?,
    onClose: () -> Unit,
    /** v2.4.0: 既定位置（下端中央）の下からの余白。通知があるときの持ち上げ量。 */
    bottomPadding: Dp = 0.dp
) {
    val density = LocalDensity.current
    FloatingDismissPanelHost(
        resetKey = visible,
        enabled = visible,
        // このホストはプレーヤーのパディング済みのペイン内に置くので、安全領域は追加しない。
        safe = FloatingSafeEdges(),
        panelWidth = { containerWidth, _ -> containerWidth },
        defaultPosition = { _, containerHeight, _, panelHeight, _ ->
            val bottomPx = with(density) { bottomPadding.toPx() }
            0f to (containerHeight - bottomPx - panelHeight).coerceAtLeast(0f)
        },
        handleTag = "playerTimingHandle",
        handleCrossFraction = 0.5f,
        handleLabel = "タイミング調整を表示"
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(200.motionMillis())) +
                slideInVertically(animationSpec = tween(280.motionMillis())) { it / 2 },
            exit = fadeOut(tween(160.motionMillis())) +
                slideOutVertically(animationSpec = tween(220.motionMillis())) { it / 2 },
            modifier = Modifier.fillMaxWidth(),
            label = "playerTimingPanel"
        ) {
            Surface(
                color = colors.panelOverlay,
                shape = RoundedCornerShape(PlayerM3.PANEL_CORNER_DP.dp),
                border = BorderStroke(1.dp, colors.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("playerTimingPanelSurface")
                    // v2.1.15: パネル上のタップ・ドラッグをここで受け止め、背後の操作バー
                    //   （シークバーや再生ボタン）へ抜けないようにする（押した表現は出さない）。
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { }
            ) {
            // v2.3.16: 余白を 4dp グリッド（CcSpace）へ揃えた（18/12/10/14 → 16/12/8/16）。
            Column(modifier = Modifier.padding(start = CcSpace.L, end = CcSpace.M, top = CcSpace.S, bottom = CcSpace.L)) {
                // v2.2.1: 横画面左ペイン（38%）の狭い幅でも×ボタンが押し潰されないよう、
                //   1行目は「見出し（weight で残り幅・省略あり）＋右端に固定幅の×ボタン」だけにする。
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "この曲の歌詞タイミング",
                        color = colors.onSurfaceVariant,
                        fontSize = CcType.Label.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    // v2.1.15: ⌄ から ×（Close）ボタンへ。タップしやすい丸ボタン。
                    //   シートだけを閉じる（操作バーのボタンをもう一度押しても閉じる）。
                    // v2.2.1: 地色を一段明るく・縁取りと白いアイコンで、暗いパネル上でも
                    //   はっきり見えるようにする。
                    // v2.3.16: 36dp は最小タップ領域（44dp）を下回っていたため 44dp へ拡大。
                    Surface(
                        onClick = onClose,
                        shape = CircleShape,
                        color = colors.surfaceContainerHighest,
                        contentColor = colors.onSurface,
                        border = BorderStroke(1.dp, colors.outline),
                        modifier = Modifier
                            .padding(start = CcSpace.S)
                            .size(CcTouch.CompactMin)
                            .testTag("playerTimingClose")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = AppIcons.Close,
                                contentDescription = "タイミング調整を閉じる",
                                tint = colors.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                // v2.2.1: 現在値と「共通に戻す」は2行目へ分ける（値は残り幅いっぱい・
                //   「共通に戻す」は固定幅で常に表示）。
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = TrackTiming.label(offsetMs),
                        color = colors.onSurface,
                        fontSize = CcType.Label.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (saved && onReset != null) {
                        // v2.3.16: 文字だけの小さな当たり判定（約20dp）だった「共通に戻す」を
                        //   44dp の高さのタップ領域へ広げ、文字は上下中央に置く。
                        Text(
                            text = "共通に戻す",
                            color = colors.primary,
                            fontSize = CcType.Caption.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            modifier = Modifier
                                .heightIn(min = CcTouch.CompactMin)
                                .wrapContentHeight(Alignment.CenterVertically)
                                .clip(RoundedCornerShape(CcRadius.Small))
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = onReset
                                )
                                .padding(horizontal = CcSpace.S)
                        )
                    }
                }
                val sliderState = rememberSyncedSliderState(
                    value = TrackTiming.toSliderValue(offsetMs),
                    range = -1f..1f,
                    steps = TrackTiming.SLIDER_STEPS,
                    resetKey = Unit
                )
                Slider(
                    state = sliderState,
                    onValueChange = { value ->
                        // v2.2.1: stateful Slider（M3 1.5.0）は onValueChange だけでは
                        //   つまみが動かないため、状態側も明示的に更新する（v1.0.18 の
                        //   実機不具合修正と同じ）。ここだけ更新漏れがあり、ラベルだけ
                        //   変わってバーが中央のまま動かなかった。
                        val next = value.coerceIn(-1f, 1f)
                        sliderState.value = next
                        onTimingChange(TrackTiming.fromSliderValue(next))
                    },
                    onValueChangeFinished = {
                        // ドラッグ終了時に 0.05秒（50ms）刻みへつまみの位置を合わせる。
                        sliderState.value = TrackTiming.toSliderValue(
                            TrackTiming.fromSliderValue(sliderState.value.coerceIn(-1f, 1f))
                        )
                    },
                    colors = SliderDefaults.colors(
                        thumbColor = colors.primary,
                        activeTrackColor = colors.primary,
                        inactiveTrackColor = colors.outlineVariant
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // v2.3.16: 薄すぎた凡例（onSurfaceFaint 10sp）を第2階層の色とサイズへ。
                    Text(
                        text = "遅く −",
                        color = colors.onSurfaceVariant,
                        fontSize = CcType.Micro.sp
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = "＋ 早く",
                        color = colors.onSurfaceVariant,
                        fontSize = CcType.Micro.sp
                    )
                }
            }
        }
        }
    }
}
