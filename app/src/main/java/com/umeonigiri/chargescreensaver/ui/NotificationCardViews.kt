@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.umeonigiri.chargescreensaver.ui

import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.SystemClock
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.umeonigiri.chargescreensaver.audio.AudioVisualizerMonitor
import com.umeonigiri.chargescreensaver.audio.AudioVisualizerPermission
import com.umeonigiri.chargescreensaver.audio.AudioVisualizerStatus
import com.umeonigiri.chargescreensaver.audio.VisualizerActivation
import com.umeonigiri.chargescreensaver.data.AlbumArtColorMode
import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.BatteryState
import com.umeonigiri.chargescreensaver.data.ChargePlugType
import com.umeonigiri.chargescreensaver.data.ChargingCell
import com.umeonigiri.chargescreensaver.data.ChargingCellKind
import com.umeonigiri.chargescreensaver.data.ChargingInfo
import com.umeonigiri.chargescreensaver.data.ChargingLayoutMode
import com.umeonigiri.chargescreensaver.data.EffectiveWidget
import com.umeonigiri.chargescreensaver.data.LayoutConfig
import com.umeonigiri.chargescreensaver.data.LayoutDefinition
import com.umeonigiri.chargescreensaver.data.LayoutEntryKind
import com.umeonigiri.chargescreensaver.data.LayoutLibrary
import com.umeonigiri.chargescreensaver.data.LayoutPreset
import com.umeonigiri.chargescreensaver.data.LayoutResolution
import com.umeonigiri.chargescreensaver.data.LayoutResolver
import com.umeonigiri.chargescreensaver.data.LayoutSchedule
import com.umeonigiri.chargescreensaver.data.LayoutTimeBandRules
import com.umeonigiri.chargescreensaver.data.NewsSettings
import com.umeonigiri.chargescreensaver.data.ProfileLayoutPlan
import com.umeonigiri.chargescreensaver.data.withLayoutVisibility
import com.umeonigiri.chargescreensaver.data.WidgetConfig
import com.umeonigiri.chargescreensaver.data.WidgetId
import com.umeonigiri.chargescreensaver.data.WidgetLayoutEngine
import com.umeonigiri.chargescreensaver.data.WidgetRegistry
import com.umeonigiri.chargescreensaver.data.LyricsAlignment
import com.umeonigiri.chargescreensaver.data.LyricsAttributionPosition
import com.umeonigiri.chargescreensaver.data.LyricsDisplayMode
import com.umeonigiri.chargescreensaver.data.LyricsFontSize
import com.umeonigiri.chargescreensaver.data.LyricsSizeScale
import com.umeonigiri.chargescreensaver.data.TrackTiming
import com.umeonigiri.chargescreensaver.lyrics.LyricInterlude
import com.umeonigiri.chargescreensaver.lyrics.LyricLine
import com.umeonigiri.chargescreensaver.lyrics.LyricWindow
import com.umeonigiri.chargescreensaver.lyrics.LrcParser
import com.umeonigiri.chargescreensaver.lyrics.LyricsController
import com.umeonigiri.chargescreensaver.lyrics.LyricsProvider
import com.umeonigiri.chargescreensaver.lyrics.LyricsTiming
import com.umeonigiri.chargescreensaver.lyrics.LyricsUiState
import com.umeonigiri.chargescreensaver.news.NewsArticle
import com.umeonigiri.chargescreensaver.news.NewsUiState
import com.umeonigiri.chargescreensaver.notifications.CardMessage
import com.umeonigiri.chargescreensaver.notifications.Chronometer
import com.umeonigiri.chargescreensaver.notifications.NotificationCard
import com.umeonigiri.chargescreensaver.notifications.NotificationIconColorMode
import com.umeonigiri.chargescreensaver.notifications.NotificationSwipeAction
import com.umeonigiri.chargescreensaver.notifications.NotificationSwipeGesture
import com.umeonigiri.chargescreensaver.service.MediaInfoState
import com.umeonigiri.chargescreensaver.service.MediaSessionHolder
import com.umeonigiri.chargescreensaver.service.PlaybackSeek
import com.umeonigiri.chargescreensaver.ui.widgets.ChargingInfoBox
import com.umeonigiri.chargescreensaver.ui.widgets.CombinedChargingBox
import com.umeonigiri.chargescreensaver.ui.widgets.FreeCanvasOrientation
import com.umeonigiri.chargescreensaver.ui.widgets.FreeWidgetCanvas
import com.umeonigiri.chargescreensaver.ui.widgets.LocalStackPageFill
import com.umeonigiri.chargescreensaver.ui.widgets.NewsCardsWidget
import com.umeonigiri.chargescreensaver.ui.widgets.NewsTickerWidget
import com.umeonigiri.chargescreensaver.ui.widgets.NewsWidgetColors
import com.umeonigiri.chargescreensaver.ui.widgets.StackPageFillMode
import com.umeonigiri.chargescreensaver.ui.widgets.WidgetCardScale
import com.umeonigiri.chargescreensaver.ui.widgets.WidgetHeightScale
import com.umeonigiri.chargescreensaver.ui.widgets.WidgetRenderScale
import com.umeonigiri.chargescreensaver.ui.widgets.linkedHeightFrameScale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * 通知カードのスロット。
 *
 * v1.0.13: 通知の出現・退場・差し替えをすべてアニメーション化した。
 * v1.2.0: 複数件（最大3件）を新しい順に積む。
 * - 1件のときは従来どおりの見やすいカード。2件以上になると各カードが自動でコンパクトになる
 *   （寸法は [cardMetrics]）。
 * - 追加・削除・並びの変化は内側の [AnimatedContent]（スライド＋フェード＋スケール＋高さの伸縮）で見せる。
 *   同じ通知の更新（勉強タイマーの秒更新など）は id が変わらないので、アニメーションし直さない。
 * - 退場（0件）は外側の shrinkVertically に高さを任せ、中身は短くフェードさせる。
 *
 * v1.4.0: 通知欄を縦にスクロールできるようにした（[viewportMaxHeight] まで）。
 * 画面に収まりきらない枚数でも上下スワイプで見られる。カード自体の横スワイプ（削除・保留）とは
 * 向きが違うので、縦はスクロール・横はカードの操作として自然に分かれる。
 * 右スワイプで保留した件数は、カードの下に控えめなヒントで出す。
 */
@Composable
internal fun NotificationCardSlot(
    cards: List<NotificationCard>,
    attachToMedia: Boolean,
    containerColor: Color,
    badgeColor: Color,
    onBadgeColor: Color,
    titleColor: Color,
    bodyColor: Color,
    dividerColor: Color,
    iconColorMode: NotificationIconColorMode,
    onDismiss: (Long?) -> Unit,
    onOpen: (NotificationCard) -> Unit,
    onHold: (Long) -> Unit,
    heldCount: Int,
    viewportMaxHeight: Dp,
    modifier: Modifier = Modifier,
    /** v2.1.8: 「▼ 下へ」の目印の背景色（明るいカードのときは白っぽくする）。 */
    hintBackgroundColor: Color = Color.Black.copy(alpha = 0.55f),
    /**
     * v2.0.8: 通知リストの縦スクロール状態。
     *
     * 自由配置キャンバス（FreeWidgetCanvas）では、編集モード中の縦スワイプでも
     * リストをスクロールできるよう、呼び側（ScreensaverScreen）が持っている状態を渡す。
     * null ならこの中で [rememberScrollState] する。
     */
    scrollState: ScrollState? = null,
    /**
     * v2.2.2: スタック内で通知の背景ごと枠いっぱいに広げる（[LocalStackPageFill]）。
     * 通知カードの背面に同じ色・角丸の背景を枠いっぱいに敷き、カードの中身は中央揃えで重ねる。
     */
    stretch: Boolean = false
) {
    // v2.2.4: スタックの確定枠（FILL）では、呼び出し側の stretch 指定がなくても
    //   通知の背景ごと枠いっぱいに広げる（LocalStackPageFill を直接見て判定）。
    val stackFill = LocalStackPageFill.current == StackPageFillMode.FILL
    // v2.2.6: 基準サイズ計測（NATURAL）では、通知の件数変化アニメーションや寸法アニメーションの
    //   途中の高さを測ってしまわないよう、アニメーションなしの最終状態で描く。
    val stackNatural = LocalStackPageFill.current == StackPageFillMode.NATURAL
    val fillStretch = stretch || stackFill
    val state = scrollState ?: rememberScrollState()
    val topCardId = cards.firstOrNull()?.id
    // 新しいカードが一番上に入ったら、スクロールを先頭へ戻して見せる
    LaunchedEffect(topCardId) {
        if (cards.isNotEmpty() && state.value != 0) {
            state.animateScrollTo(0)
        }
    }

    // v2.0.10: スクロール領域の高さを「画面に実際に見えている残りの高さ」に収める。
    //   - 枠の上端は外側の Box を実測（AnimatedVisibility の拡大・縮小アニメーションの影響を受けない）。
    //   - 見えている下端は LocalNotificationBottomLimitPx（画面・キャンバスの実測値）。
    //   - 枠の上端から下端までの残りが上限 [viewportMaxHeight] より小さければ、そこまでに切り詰める。
    //   こうすると、画面外・テロップの裏・編集パネルの裏に隠れた部分もスクロールで見られる
    //   （maxValue にその分が含まれる）ようになる。
    val density = LocalDensity.current
    val bottomLimitPx = LocalNotificationBottomLimitPx.current
    val viewportCapPx = LocalNotificationViewportCapPx.current
    var slotTopPx by remember { mutableFloatStateOf(Float.NaN) }
    val chromePx = with(density) { (if (attachToMedia) 14.dp else 17.dp).toPx() }
    val cappedMaxPx = if (viewportCapPx < Float.MAX_VALUE / 2f) viewportCapPx else Float.MAX_VALUE
    val requestedMaxPx = minOf(with(density) { viewportMaxHeight.toPx() }, cappedMaxPx)
    val effectiveViewportHeight = if (viewportCapPx < Float.MAX_VALUE / 2f) {
        // 自由配置キャンバスから上限が渡されたときは、その値をそのまま使う
        //（実測位置と高さの連鎖で値が揺れないようにするため）。
        with(density) { requestedMaxPx.toDp() }
    } else if (slotTopPx.isFinite()) {
        val scrollTopPx = slotTopPx + chromePx
        with(density) {
            notificationViewportHeightPx(requestedMaxPx, scrollTopPx, bottomLimitPx).toDp()
        }
    } else {
        viewportMaxHeight
    }
    val hasMoreBelow = state.maxValue > 0 && state.value < state.maxValue

    Box(
        modifier = modifier
            .then(if (stackFill) Modifier.fillMaxWidth().fillMaxHeight() else Modifier)
            .onGloballyPositioned { coords ->
                val top = coords.positionInRoot().y
                if (top.isFinite() && top != slotTopPx) {
                    slotTopPx = top
                }
            }
    ) {
    AnimatedVisibility(
        visible = cards.isNotEmpty() || heldCount > 0,
        enter = fadeIn(animationSpec = tween(280.motionMillis())) +
            slideInVertically(
                animationSpec = spring(
                    dampingRatio = 0.72f,
                    stiffness = 360f.motionStiffness(),
                    visibilityThreshold = IntOffset.VisibilityThreshold
                )
            ) { it / 3 } +
            scaleIn(
                initialScale = 0.94f,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = 360f.motionStiffness())
            ) +
            expandVertically(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioLowBouncy,
                    stiffness = Spring.StiffnessMediumLow.motionStiffness(),
                    visibilityThreshold = IntSize.VisibilityThreshold
                ),
                expandFrom = Alignment.Top
            ),
        exit = fadeOut(animationSpec = tween(200.motionMillis())) +
            slideOutVertically(animationSpec = tween(220.motionMillis())) { it / 4 } +
            scaleOut(targetScale = 0.96f, animationSpec = tween(200.motionMillis())) +
            shrinkVertically(
                animationSpec = tween(240.motionMillis()),
                shrinkTowards = Alignment.Top
            ),
        label = "notificationCard",
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // v2.2.5: スタックの枠いっぱい（fillStretch）のときは、枠の外側に出す仕切り線や余白を描かない。
            //   枠そのものが 1 枚のカードになる。
            if (!fillStretch) {
                if (attachToMedia) {
                    Spacer(modifier = Modifier.height(14.dp))
                } else {
                    // メディアが出ていないときは仕切り線もカードと一緒に伸縮させる
                    HorizontalDivider(
                        modifier = Modifier.fillMaxWidth(0.92f),
                        thickness = 1.dp,
                        color = dividerColor
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (fillStretch) Modifier.fillMaxHeight() else Modifier)
            ) {
                if (fillStretch) {
                    // v2.2.5: スタックの枠いっぱいに「1枚の」角丸カードとして描く。
                    //   v2.2.2 で重ねていた背面の別 Surface（枠いっぱいの背景）をやめて、
                    //   二重の角丸・色段差・無理やり塗られた感じをなくす。
                    //   また枠の幅・高さから倍率を計算し、中の文字・アイコン・余白を
                    //   枠に合わせて拡大縮小する（[NotificationFillFit]）。
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight()
                            .testTag("notificationStackFrameFill")
                    ) {
                        // v2.2.6: 実際のカード内容（件数・まとめ行数・進捗バー）から自然な高さを求め、
                        //   その高さが枠に収まる倍率を選ぶ（狭い枠では 0.15 倍まで縮む）。
                        val fitCount = cards.size.coerceAtLeast(1)
                        val fitContentHeightDp = if (cards.isEmpty()) {
                            Float.NaN
                        } else {
                            NotificationFillFit.naturalHeightDp(cardMetrics(fitCount), cards)
                        }
                        val fitScale = NotificationFillFit.scale(
                            frameWidthDp = maxWidth.value,
                            frameHeightDp = maxHeight.value,
                            count = fitCount,
                            contentHeightDp = fitContentHeightDp
                        )
                        WidgetRenderScale(cardScale = fitScale, fontScale = 1f) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .fillMaxHeight(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                NotificationCardStack(
                                    cards = cards,
                                    containerColor = containerColor,
                                    badgeColor = badgeColor,
                                    onBadgeColor = onBadgeColor,
                                    titleColor = titleColor,
                                    bodyColor = bodyColor,
                                    iconColorMode = iconColorMode,
                                    onOpen = onOpen,
                                    onDismiss = onDismiss,
                                    onHold = onHold,
                                    fillFrame = true,
                                    animateChanges = !stackNatural,
                                    instantMetrics = stackNatural,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .then(if (cards.size <= 1) Modifier.fillMaxHeight() else Modifier)
                                )
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = effectiveViewportHeight)
                            .verticalScroll(state),
                        verticalArrangement = Arrangement.Top
                    ) {
                        NotificationCardStack(
                            cards = cards,
                            containerColor = containerColor,
                            badgeColor = badgeColor,
                            onBadgeColor = onBadgeColor,
                            titleColor = titleColor,
                            bodyColor = bodyColor,
                            iconColorMode = iconColorMode,
                            onOpen = onOpen,
                            onDismiss = onDismiss,
                            onHold = onHold,
                            fillFrame = false,
                            animateChanges = !stackNatural,
                            instantMetrics = stackNatural,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    // v2.0.10: 下にまだ続きがあるときだけ、控えめな「▼ 下へ」の目印を出す。
                    //   タップやスクロールは受け付けない（見た目だけ）。
                    if (hasMoreBelow) {
                        Text(
                            text = "▼ 下へ",
                            color = bodyColor.copy(alpha = 0.9f),
                            fontSize = CcType.Micro.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 2.dp)
                                .background(hintBackgroundColor, RoundedCornerShape(50))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            if (heldCount > 0) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "保留中 ${heldCount}件・しばらくすると戻ります",
                    // v2.3.16: 0.55 はコントラスト基準（CcAlpha.Caption=0.72）を下回っていた。
                    color = bodyColor.copy(alpha = CcAlpha.Caption),
                    fontSize = CcType.Caption.sp
                )
            }
        }
    }
    }
}

/**
 * 通知カードの束（v2.2.5 に [NotificationCardSlot] から切り出し）。
 * 普通の単体表示とスタック枠の中の描画の両方で使う。
 * [fillFrame] のときは 1 枚ごと枠いっぱいの高さに広げる（複数枚のときは自然な高さのまま）。
 */
@Composable
private fun NotificationCardStack(
    cards: List<NotificationCard>,
    containerColor: Color,
    badgeColor: Color,
    onBadgeColor: Color,
    titleColor: Color,
    bodyColor: Color,
    iconColorMode: NotificationIconColorMode,
    onOpen: (NotificationCard) -> Unit,
    onDismiss: (Long?) -> Unit,
    onHold: (Long) -> Unit,
    fillFrame: Boolean,
    modifier: Modifier = Modifier,
    /** v2.2.6: false のときは件数変化のアニメーションをせず、最終状態をそのまま描く（基準計測用）。 */
    animateChanges: Boolean = true,
    /** v2.2.6: true のときは寸法・文字サイズのアニメーションをせず、目標値でそのまま描く（基準計測用）。 */
    instantMetrics: Boolean = false
) {
    if (!animateChanges) {
        NotificationCardListColumn(
            list = cards,
            containerColor = containerColor,
            badgeColor = badgeColor,
            onBadgeColor = onBadgeColor,
            titleColor = titleColor,
            bodyColor = bodyColor,
            iconColorMode = iconColorMode,
            onOpen = onOpen,
            onDismiss = onDismiss,
            onHold = onHold,
            fillFrame = fillFrame,
            instantMetrics = instantMetrics,
            modifier = modifier
        )
        return
    }
    AnimatedContent(
        targetState = cards,
        contentKey = { list -> list.map { it.id } },
        transitionSpec = {
            when {
                // 最後の1枚が消えたときは、外側の shrinkVertically に高さを任せる
                targetState.isEmpty() -> ContentTransform(
                    targetContentEnter = EnterTransition.None,
                    initialContentExit = ExitTransition.None,
                    sizeTransform = null
                )
                // 最初の1枚：入場は外側の expandVertically に任せる
                initialState.isEmpty() -> ContentTransform(
                    targetContentEnter = EnterTransition.None,
                    initialContentExit = ExitTransition.None,
                    sizeTransform = null
                )
                // 追加・削除・並び替え：古い束がスッと引き、新しい束が軽く入る
                else -> ContentTransform(
                    targetContentEnter = fadeIn(animationSpec = tween(260.motionMillis())) +
                        slideInVertically(
                            animationSpec = spring(
                                dampingRatio = 0.75f,
                                stiffness = 380f.motionStiffness(),
                                visibilityThreshold = IntOffset.VisibilityThreshold
                            )
                        ) { it / 5 } +
                        scaleIn(
                            initialScale = 0.96f,
                            animationSpec = spring(dampingRatio = 0.75f, stiffness = 380f.motionStiffness())
                        ),
                    initialContentExit = fadeOut(animationSpec = tween(170.motionMillis())) +
                        slideOutVertically(animationSpec = tween(190.motionMillis())) { -it / 12 } +
                        scaleOut(targetScale = 0.985f, animationSpec = tween(190.motionMillis())),
                    sizeTransform = SizeTransform(clip = true) { _, _ ->
                        spring(
                            dampingRatio = 0.82f,
                            stiffness = Spring.StiffnessMediumLow.motionStiffness()
                        )
                    }
                )
            }
        },
        contentAlignment = Alignment.TopCenter,
        label = "notificationStack",
        modifier = modifier
    ) { list ->
        NotificationCardListColumn(
            list = list,
            containerColor = containerColor,
            badgeColor = badgeColor,
            onBadgeColor = onBadgeColor,
            titleColor = titleColor,
            bodyColor = bodyColor,
            iconColorMode = iconColorMode,
            onOpen = onOpen,
            onDismiss = onDismiss,
            onHold = onHold,
            fillFrame = fillFrame,
            instantMetrics = instantMetrics,
            modifier = Modifier
        )
    }
}

/** v2.2.6: 通知カードの束の描画本体（[NotificationCardStack] から切り出し）。 */
@Composable
private fun NotificationCardListColumn(
    list: List<NotificationCard>,
    containerColor: Color,
    badgeColor: Color,
    onBadgeColor: Color,
    titleColor: Color,
    bodyColor: Color,
    iconColorMode: NotificationIconColorMode,
    onOpen: (NotificationCard) -> Unit,
    onDismiss: (Long?) -> Unit,
    onHold: (Long) -> Unit,
    fillFrame: Boolean,
    instantMetrics: Boolean,
    modifier: Modifier = Modifier
) {
    val metrics = cardMetrics(list.size)
    val singleFill = fillFrame && list.size == 1
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(if (singleFill) Modifier.fillMaxHeight() else Modifier),
        verticalArrangement = if (singleFill) Arrangement.Center else Arrangement.spacedBy(cardGap(list.size)),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        list.forEach { card ->
            key(card.id) {
                SwipeableNotificationCard(
                    card = card,
                    metrics = metrics,
                    containerColor = containerColor,
                    badgeColor = badgeColor,
                    onBadgeColor = onBadgeColor,
                    titleColor = titleColor,
                    bodyColor = bodyColor,
                    iconColorMode = iconColorMode,
                    onOpen = { onOpen(card) },
                    onDismiss = { onDismiss(card.id) },
                    onHold = { onHold(card.id) },
                    fillFrameHeight = singleFill,
                    instantMetrics = instantMetrics,
                    modifier = Modifier
                        .fillMaxWidth(if (fillFrame) 1f else 0.98f)
                        .then(if (singleFill) Modifier.fillMaxHeight() else Modifier)
                )
            }
        }
    }
}

/**
 * 音楽プレーヤーモードの最下部の通知エリア（v1.7.0）。
 *
 * 依頼：「初期状態で通知カードが1件だけ画面内に綺麗に収まる高さにし、上部に
 * 「通知 · 1 / N件」「↓ スライドで他の通知」を表示。下にスライドすると他の通知も
 * 順番に見られるようにする。既存の左スワイプ削除・右スワイプ35秒保留・ダブルタップで
 * 開く機能も維持」。
 *
 *  - 見出し行は固定し、いま何件目を見ているかをスクロール位置から出す
 *  - カードの高さは実測し、その高さ＋わずかな余白をスロットの上限にする
 *    （1枚だけが綺麗に収まり、下へスライドすると次が出てくる）
 *  - v1.7.2: 通知が0件でも**カード1枚ぶんの高さのスペースを確保**する。
 *    こうしておくと、通知の有無でシークバー・再生コントロールの高さが上下にガクッと変わらない。
 */
@Composable
internal fun PlayerNotificationArea(
    cards: List<NotificationCard>,
    heldCount: Int,
    containerColor: Color,
    badgeColor: Color,
    onBadgeColor: Color,
    titleColor: Color,
    bodyColor: Color,
    dividerColor: Color,
    iconColorMode: NotificationIconColorMode,
    onDismiss: (Long?) -> Unit,
    onOpen: (NotificationCard) -> Unit,
    onHold: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    // v1.7.2: 通知が無いときも、見出し＋カード1枚ぶんの高さを空けておく。
    //   （操作ボタン・シークバーの位置が、通知が来たときにガクッと動かないように）
    //   保留中だけのときも同じ高さにし、保留の案内はその中に出す（セカンドオピニオンの指摘）。
    if (cards.isEmpty()) {
        Column(
            modifier = modifier
                .fillMaxWidth()
                .height(PlayerModeStyle.notificationAreaHeightDp(measuredCardDp = 0f, count = 0).dp)
                .testTag("playerNotificationEmptySpace")
        ) {
            if (heldCount > 0) {
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "保留中 ${heldCount}件・しばらくすると戻ります",
                    color = bodyColor.copy(alpha = bodyColor.alpha * CcAlpha.Caption),
                    fontSize = CcType.Caption.sp
                )
            }
        }
        return
    }

    val density = LocalDensity.current
    val scrollState = rememberScrollState()
    var cardHeightPx by remember { mutableIntStateOf(0) }
    val gap = 8.dp
    val gapPx = with(density) { gap.toPx() }
    val slotDp = PlayerModeStyle.notificationSlotDp(
        measuredCardDp = with(density) { cardHeightPx.toDp().value }
    )
    val index = PlayerModeStyle.visibleNotificationIndex(
        scrollPx = scrollState.value.toFloat(),
        cardHeightPx = cardHeightPx.toFloat(),
        gapPx = gapPx,
        count = cards.size
    )
    // 新しいカードが一番上に入ったら、スクロールを先頭へ戻して見せる。
    val topCardId = cards.firstOrNull()?.id
    LaunchedEffect(topCardId) {
        if (cards.isNotEmpty() && scrollState.value != 0) {
            scrollState.animateScrollTo(0)
        }
    }

    Column(modifier = modifier.testTag("playerNotifications")) {
        if (cards.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(PlayerModeStyle.NOTIFICATION_HEADER_HEIGHT_DP.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = PlayerModeStyle.notificationHeaderLabel(index, cards.size),
                    color = bodyColor.copy(alpha = bodyColor.alpha * CcAlpha.Caption),
                    fontSize = CcType.Caption.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.weight(1f))
                val hint = PlayerModeStyle.notificationHintLabel(index, cards.size)
                if (hint.isNotEmpty()) {
                    Text(
                        text = hint,
                        color = bodyColor.copy(alpha = bodyColor.alpha * CcAlpha.Caption),
                        fontSize = CcType.Caption.sp,
                        maxLines = 1
                    )
                }
            }
            Spacer(modifier = Modifier.height(PlayerModeStyle.NOTIFICATION_HEADER_GAP_DP.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    // v1.7.2: 上端を実測の上限ではなく固定のスロット高さにする。
                    //   通知の有無でエリア全体の高さが変わらず、操作ボタンの位置も動かない。
                    .height(slotDp.dp)
                    .testTag("playerNotificationSlot")
                    .verticalScroll(scrollState)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(gap),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    cards.forEach { card ->
                        key(card.id) {
                            SwipeableNotificationCard(
                                card = card,
                                // v2.1.15: プレーヤー最下部の通知スロットは、1件カードの上下余白を
                                //   少し詰めた専用寸法でコンパクトに見せる（文字・2行表示はそのまま）。
                                metrics = playerCardMetrics(),
                                containerColor = containerColor,
                                badgeColor = badgeColor,
                                onBadgeColor = onBadgeColor,
                                titleColor = titleColor,
                                bodyColor = bodyColor,
                                iconColorMode = iconColorMode,
                                onOpen = { onOpen(card) },
                                onDismiss = { onDismiss(card.id) },
                                onHold = { onHold(card.id) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onSizeChanged { size ->
                                        if (size.height > 0) cardHeightPx = size.height
                                    }
                            )
                        }
                    }
                }
            }
        }

        if (heldCount > 0) {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "保留中 ${heldCount}件・しばらくすると戻ります",
                color = bodyColor.copy(alpha = CcAlpha.Caption),
                fontSize = CcType.Caption.sp
            )
        }
    }
}

/** 通知カード1回分のスワイプ結果（v1.4.2）。 */
internal sealed interface SwipeOutcome {
    /** カード幅の半分弱に届き、指を離す前に確定した。 */
    data class Committed(val action: NotificationSwipeAction) : SwipeOutcome

    /** 指を離した。action が null なら 32% 未満なので、バネで中央へ戻す。 */
    data class Released(val action: NotificationSwipeAction?) : SwipeOutcome
}

/**
 * 横スワイプで操作できる通知カード（v1.4.0）。
 *
 * - 左スワイプ：指に追従して左へ動き、閾値を超えて離すと削除。
 * - 右スワイプ：指に追従して右へ動き、閾値を超えて離すと保留（裏に退避し、無操作が続くと再表示）。
 * - v1.4.1: カード幅の半分弱（[NotificationSwipeGesture.AUTO_COMMIT_FRACTION]）まで動かしたら、
 *   指を離すのを待たずにその場で削除／保留を確定し、最後まで滑り抜ける。
 * - ダブルタップ：その通知の contentIntent を開く。
 * - シングルタップ：何も起きない（全画面タップのロック遷移へは流さない）。
 *
 * 縦の動きは消費せず、通知欄のスクロールに任せる（横と縦の取り違えを防ぐ）。
 */
@Composable
internal fun SwipeableNotificationCard(
    card: NotificationCard,
    metrics: CardMetrics,
    containerColor: Color,
    badgeColor: Color,
    onBadgeColor: Color,
    titleColor: Color,
    bodyColor: Color,
    iconColorMode: NotificationIconColorMode,
    onOpen: () -> Unit,
    onDismiss: () -> Unit,
    onHold: () -> Unit,
    /** v2.2.5: スタックの枠いっぱいの1枚として、カードの面を縦いっぱいに広げる。 */
    fillFrameHeight: Boolean = false,
    /** v2.2.6: 基準サイズ計測中は寸法アニメーションを使わず目標値で描く。 */
    instantMetrics: Boolean = false,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    // v1.4.2: 確定後の滑り抜けは、ジェスチャのコルーチンとは別に動かす
    // （指を離すのを待たず、途中でキャンセルされてもコールバックまで届かせる）
    val exitScope = rememberCoroutineScope()
    var cardWidthPx by remember { mutableFloatStateOf(0f) }
    var offsetX by remember(card.id) { mutableFloatStateOf(0f) }
    var lastTapUpMs by remember(card.id) { mutableLongStateOf(0L) }
    var lastTapPosition by remember(card.id) { mutableStateOf(Offset.Zero) }
    // v1.4.2: 指を離す前に確定した操作。確定したらカードが消えるまで再反応しない。
    var committedAction by remember(card.id) { mutableStateOf<NotificationSwipeAction?>(null) }
    val thresholdPx = NotificationSwipeGesture.thresholdPx(cardWidthPx, density.density)
    val swipeProgress = NotificationSwipeGesture.progress(offsetX, thresholdPx)
    val swipeAction = when {
        offsetX > 0f -> NotificationSwipeAction.HOLD
        offsetX < 0f -> NotificationSwipeAction.DELETE
        else -> null
    }

    // v1.4.2: 操作が確定したら、指が画面に残っていても、その場で最後まで滑り抜けてから
    // 削除／保留を実行する。ジェスチャのコルーチンが親スクロールやシステムの戻る操作で
    // キャンセルされても、コンポジションのスコープでアニメーションを完走させ、
    // finally でコールバックまで必ず呼ぶ。
    fun commit(action: NotificationSwipeAction) {
        if (committedAction != null) return
        committedAction = action
        val target = NotificationSwipeGesture.exitTargetPx(action, cardWidthPx, offsetX)
        exitScope.launch {
            try {
                animate(
                    initialValue = offsetX,
                    targetValue = target,
                    animationSpec = tween(200.motionMillis())
                ) { value, _ -> offsetX = value }
            } finally {
                // キャンセルされても中途半端な位置で止めない
                offsetX = target
                when (action) {
                    NotificationSwipeAction.DELETE -> onDismiss()
                    NotificationSwipeAction.HOLD -> onHold()
                }
            }
        }
    }

    Box(
        modifier = modifier
            .onSizeChanged { cardWidthPx = it.width.toFloat() }
            // v1.4.1: 指の座標は「動かない外側」で受ける。
            // graphicsLayer の translationX より内側に pointerInput を置くと、カードが動いた分だけ
            // 指のローカル座標も一緒に動き、次の positionChange() が相殺されてガタついて
            // 最後までスワイプできなくなる。
            // v1.4.2: awaitEachGesture をやめた。awaitEachGesture はブロックを抜けても
            // 指が全部離れるまで待つため、自動確定してもその間アニメーションが始まらず、
            // 指を離すまで真ん中で止まって見えていた。
            .pointerInput(card.id) {
                val slop = viewConfiguration.touchSlop
                val doubleTapTimeoutMs = viewConfiguration.doubleTapTimeoutMillis
                val longPressTimeoutMs = viewConfiguration.longPressTimeoutMillis
                while (true) {
                    if (committedAction != null) {
                        // 飛んでいる間は残った指のイベントを吸い、通知欄のスクロールや
                        // 画面ロックのタップに漏らさない（同じカードが再反応もしない）
                        awaitPointerEventScope {
                            while (true) {
                                val rest = awaitPointerEvent()
                                rest.changes.forEach { it.consume() }
                            }
                        }
                        continue
                    }

                    // 1ジェスチャ分を検出する。awaitPointerEventScope は制限付きスコープで、
                    // その中では animate() を呼べないため、ここでは結果だけを返し、
                    // 確定・滑り抜けは外側で始める（v1.4.2）。
                    val outcome = try {
                        awaitPointerEventScope {
                            // カード幅と閾値はジェスチャ開始時点の値を使う（レイアウト後に幅が入る）
                            val widthPx = cardWidthPx
                            val threshold = NotificationSwipeGesture.thresholdPx(widthPx, density.density)
                            val autoCommit = NotificationSwipeGesture.autoCommitThresholdPx(widthPx, density.density)
                            val maxTravel = if (widthPx > 0f) widthPx * 1.2f else 4000f
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val downTime = down.uptimeMillis
                            var total = Offset.Zero
                            var horizontal: Boolean? = null
                            var committed: NotificationSwipeAction? = null
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (change.changedToUpIgnoreConsumed()) {
                                    change.consume()
                                    val upTime = change.uptimeMillis
                                    val moved = (change.position - down.position).getDistance()
                                    if (horizontal != true && moved <= slop &&
                                        upTime - downTime < longPressTimeoutMs
                                    ) {
                                        // タップ（シングルでは何もしない／ダブルで開く）
                                        val isDoubleTap = upTime - lastTapUpMs <= doubleTapTimeoutMs &&
                                            (change.position - lastTapPosition).getDistance() <= slop * 8f
                                        if (isDoubleTap) {
                                            lastTapUpMs = 0L
                                            onOpen()
                                        } else {
                                            lastTapUpMs = upTime
                                            lastTapPosition = change.position
                                        }
                                    }
                                    break
                                }
                                val delta = change.positionChange()
                                total += delta
                                if (horizontal == null && total.getDistance() > slop) {
                                    // v2.0.10: 横がはっきり優勢なときだけ横スワイプとみなす。
                                    //   縦寄りの動きは通知欄のスクロールに任せる（何も消費しない）。
                                    horizontal = NotificationSwipeGesture.claimsHorizontal(total.x, total.y)
                                }
                                if (horizontal == false) break
                                if (horizontal == true) {
                                    change.consume()
                                    offsetX = (offsetX + delta.x).coerceIn(-maxTravel, maxTravel)
                                    // v1.4.2: カード幅の半分弱まで来たら、指を離すのを待つループを
                                    // 一切挟まず、その場で確定してすぐ滑り抜け始める
                                    val early = NotificationSwipeGesture.autoCommitAction(offsetX, autoCommit)
                                    if (early != null) {
                                        committed = early
                                        break
                                    }
                                }
                            }
                            when {
                                committed != null -> SwipeOutcome.Committed(committed)
                                horizontal == true -> SwipeOutcome.Released(
                                    NotificationSwipeGesture.actionFor(offsetX, threshold)
                                )
                                else -> null
                            }
                        }
                    } catch (cancelled: CancellationException) {
                        // 他のジェスチャに奪われた／画面が閉じた。
                        // 確定済みなら commit() 側が最後まで滑らせてコールバックを呼ぶので、
                        // まだ確定していない中途半端な位置だけ戻す
                        if (committedAction == null) offsetX = 0f
                        throw cancelled
                    }

                    when (outcome) {
                        is SwipeOutcome.Committed -> commit(outcome.action)
                        is SwipeOutcome.Released -> {
                            val action = outcome.action
                            if (action != null) {
                                // 32〜47% で離した：離した瞬間に確定して滑り抜ける
                                commit(action)
                            } else {
                                // 32% 未満で離した：バネで中央へ戻す
                                try {
                                    animate(
                                        initialValue = offsetX,
                                        targetValue = 0f,
                                        animationSpec = spring(
                                            dampingRatio = 0.72f,
                                            stiffness = 420f.motionStiffness()
                                        )
                                    ) { value, _ -> offsetX = value }
                                } catch (cancelled: CancellationException) {
                                    offsetX = 0f
                                    throw cancelled
                                }
                            }
                        }
                        null -> Unit
                    }
                }
            }
    ) {
        if (swipeAction != null && swipeProgress > 0.02f) {
            SwipeActionFeedback(
                action = swipeAction,
                progress = swipeProgress,
                cornerRadius = metrics.cornerRadius,
                titleColor = titleColor,
                bodyColor = bodyColor,
                modifier = Modifier.matchParentSize()
            )
        }

        NotificationCardView(
            card = card,
            metrics = metrics,
            containerColor = containerColor,
            badgeColor = badgeColor,
            onBadgeColor = onBadgeColor,
            titleColor = titleColor,
            bodyColor = bodyColor,
            iconColorMode = iconColorMode,
            fillHeight = fillFrameHeight,
            instantMetrics = instantMetrics,
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { translationX = offsetX }
        )
    }
}

/** 横スワイプ中にカードの後ろへ出る「削除」「保留」のヒント。 */
@Composable
internal fun SwipeActionFeedback(
    action: NotificationSwipeAction,
    progress: Float,
    cornerRadius: Dp,
    titleColor: Color,
    bodyColor: Color,
    modifier: Modifier = Modifier
) {
    val isDelete = action == NotificationSwipeAction.DELETE
    // v2.1.8: 明るいカードでは titleColor が暗いので、後ろに出るヒントの文字色は白へ切り替える。
    val darkTitle = titleColor.luminance() < 0.5f
    val feedbackContentColor = when {
        isDelete -> titleColor
        darkTitle -> Color.White
        else -> bodyColor
    }
    val accent = if (isDelete) {
        MaterialTheme.colorScheme.error.copy(alpha = 0.30f + 0.45f * progress)
    } else {
        titleColor.copy(alpha = 0.22f + 0.4f * progress)
    }
    val label = if (isDelete) "削除" else "保留"
    val icon = if (isDelete) AppIcons.Delete else AppIcons.Snooze

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(cornerRadius))
            .background(accent),
        contentAlignment = if (isDelete) Alignment.CenterEnd else Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = feedbackContentColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                color = feedbackContentColor,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/**
 * 通知カード。音楽スペースの下に、横幅いっぱいで表示する。
 * 自動では消えない。操作はカードの外側の [SwipeableNotificationCard] が受け持つ
 * （左スワイプで削除・右スワイプで保留・ダブルタップで開く。v1.4.0）。
 *
 * v1.0.16: クロノメーター付きのライブ通知（Studyplus の勉強タイマーなど）は、
 * カードの中で1秒刻みに時間を進めて表示し、進捗バー付きなら細いバーも出す。
 * v1.2.0: [metrics] で枚数に応じたコンパクトサイズを受け取り、変わるときは滑らかに伸縮する。
 * v1.4.0: 同じ相手からのメッセージは [NotificationCard.visibleMessages] を新しい順に並べる。
 */
@Composable
internal fun NotificationCardView(
    card: NotificationCard,
    metrics: CardMetrics,
    containerColor: Color,
    badgeColor: Color,
    onBadgeColor: Color,
    titleColor: Color,
    bodyColor: Color,
    iconColorMode: NotificationIconColorMode = NotificationIconColorMode.ORIGINAL,
    /** v2.2.5: スタックの枠いっぱいの1枚として、カードの面を縦いっぱいに広げる。 */
    fillHeight: Boolean = false,
    /** v2.2.6: 基準サイズ計測中は寸法・文字サイズをアニメーションせず、目標値でそのまま描く。 */
    instantMetrics: Boolean = false,
    modifier: Modifier = Modifier
) {
    val iconFilter = rememberNotificationIconFilter(iconColorMode)
    val timerBase = card.chronometerBaseElapsedMs
    // クロノメーターはカードが表示されている間だけ、このカードの中だけで1秒刻みに進める。
    var liveNowElapsedMs by remember(card.id) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(card.id, timerBase) {
        if (timerBase == null) return@LaunchedEffect
        liveNowElapsedMs = SystemClock.elapsedRealtime()
        while (true) {
            delay(1_000L)
            liveNowElapsedMs = SystemClock.elapsedRealtime()
        }
    }

    // 「通知の本文を表示」がOFFのときは、ライブの時間や進捗も伏せる（設定を尊重）
    val showLiveVisuals = card.showBody
    val timerText = if (showLiveVisuals && timerBase != null) {
        Chronometer.format(
            Chronometer.elapsedMs(timerBase, liveNowElapsedMs, card.chronometerCountDown)
        )
    } else {
        null
    }
    val progressFraction = if (showLiveVisuals && card.progress != null && card.progressMax > 0) {
        (card.progress.toFloat() / card.progressMax.toFloat()).coerceIn(0f, 1f)
    } else {
        null
    }

    // 1枚→2枚→3枚の切り替えで、寸法と文字サイズがなめらかに変わるようにする
    val sizeMotion = spring<Dp>(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow.motionStiffness())
    val avatarSizeAnimated by animateDpAsState(metrics.avatarSize, sizeMotion, label = "cardAvatarSize")
    val cornerRadiusAnimated by animateDpAsState(metrics.cornerRadius, sizeMotion, label = "cardCorner")
    val paddingHorizontalAnimated by animateDpAsState(
        metrics.paddingHorizontal, sizeMotion, label = "cardPaddingH"
    )
    val paddingVerticalAnimated by animateDpAsState(
        metrics.paddingVertical, sizeMotion, label = "cardPaddingV"
    )
    val headerGapAnimated by animateDpAsState(metrics.headerGap, sizeMotion, label = "cardHeaderGap")
    val elevationAnimated by animateDpAsState(metrics.elevation, sizeMotion, label = "cardElevation")
    val badgePaddingHorizontalAnimated by animateDpAsState(
        metrics.badgePaddingHorizontal, sizeMotion, label = "badgePaddingH"
    )
    val badgePaddingVerticalAnimated by animateDpAsState(
        metrics.badgePaddingVertical, sizeMotion, label = "badgePaddingV"
    )
    val badgeFontSizeAnimated by animateFloatAsState(
        metrics.badgeFontSize,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow.motionStiffness()),
        label = "badgeFontSize"
    )
    val titleFontSizeAnimated by animateFloatAsState(
        metrics.titleFontSize,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow.motionStiffness()),
        label = "titleFontSize"
    )
    val bodyFontSizeAnimated by animateFloatAsState(
        metrics.bodyFontSize,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow.motionStiffness()),
        label = "bodyFontSize"
    )
    val bodyLineHeightAnimated by animateFloatAsState(
        metrics.bodyLineHeight,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow.motionStiffness()),
        label = "bodyLineHeight"
    )
    // v2.2.6: 基準サイズ計測（instantMetrics）ではアニメーション途中ではなく目標値で測る。
    val avatarSize = if (instantMetrics) metrics.avatarSize else avatarSizeAnimated
    val cornerRadius = if (instantMetrics) metrics.cornerRadius else cornerRadiusAnimated
    val paddingHorizontal = if (instantMetrics) metrics.paddingHorizontal else paddingHorizontalAnimated
    val paddingVertical = if (instantMetrics) metrics.paddingVertical else paddingVerticalAnimated
    val headerGap = if (instantMetrics) metrics.headerGap else headerGapAnimated
    val elevation = if (instantMetrics) metrics.elevation else elevationAnimated
    val badgePaddingHorizontal = if (instantMetrics) metrics.badgePaddingHorizontal else badgePaddingHorizontalAnimated
    val badgePaddingVertical = if (instantMetrics) metrics.badgePaddingVertical else badgePaddingVerticalAnimated
    val badgeFontSize = if (instantMetrics) metrics.badgeFontSize else badgeFontSizeAnimated
    val titleFontSize = if (instantMetrics) metrics.titleFontSize else titleFontSizeAnimated
    val bodyFontSize = if (instantMetrics) metrics.bodyFontSize else bodyFontSizeAnimated
    val bodyLineHeight = if (instantMetrics) metrics.bodyLineHeight else bodyLineHeightAnimated

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(cornerRadius),
        shadowElevation = elevation,
        modifier = modifier
            .fillMaxWidth()
            .then(if (fillHeight) Modifier.fillMaxHeight() else Modifier)
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = Spring.StiffnessMediumLow.motionStiffness()
                )
            )
    ) {
        Row(
            modifier = Modifier
                .then(if (fillHeight) Modifier.fillMaxSize() else Modifier)
                .padding(
                    horizontal = paddingHorizontal,
                    vertical = paddingVertical
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NotificationCardAvatar(
                icon = card.icon,
                appIcon = if (card.isSenderIcon) card.appIcon else null,
                ringColor = containerColor,
                size = avatarSize,
                colorFilter = iconFilter
            )

            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = badgeColor,
                        shape = CircleShape
                    ) {
                        Text(
                            text = card.appName,
                            color = onBadgeColor,
                            fontSize = badgeFontSize.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(
                                horizontal = badgePaddingHorizontal,
                                vertical = badgePaddingVertical
                            )
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    AnimatedVisibility(
                        visible = metrics.showDismissHint,
                        enter = fadeIn(animationSpec = tween(180.motionMillis())),
                        exit = fadeOut(animationSpec = tween(120.motionMillis())),
                        label = "dismissHint"
                    ) {
                        Text(
                            text = "左で削除・右で保留",
                            color = bodyColor.copy(alpha = CcAlpha.Caption),
                            fontSize = CcType.Micro.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(headerGap))

                Text(
                    text = card.sender,
                    color = titleColor,
                    fontSize = titleFontSize.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val messageLines = card.visibleMessages.ifEmpty {
                    if (card.body.isNotBlank()) listOf(CardMessage(text = card.body)) else emptyList()
                }
                if (messageLines.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(if (metrics.bodyMaxLines > 1) 2.dp else 1.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        messageLines.forEachIndexed { index, message ->
                            val isLatest = index == 0
                            Text(
                                text = messageLine(card, message),
                                color = if (isLatest) bodyColor else bodyColor.copy(alpha = CcAlpha.Caption),
                                fontSize = if (isLatest) bodyFontSize.sp else (bodyFontSize * 0.92f).sp,
                                lineHeight = if (isLatest) bodyLineHeight.sp else (bodyLineHeight * 0.92f).sp,
                                maxLines = if (isLatest) metrics.bodyMaxLines else 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (card.hiddenMessageCount > 0) {
                            Text(
                                text = "ほか ${card.hiddenMessageCount}件",
                                color = bodyColor.copy(alpha = CcAlpha.Caption),
                                fontSize = CcType.Micro.sp,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (progressFraction != null) {
                    Spacer(modifier = Modifier.height(1.dp))
                    NotificationProgressBar(
                        fraction = progressFraction,
                        color = titleColor.copy(alpha = 0.85f),
                        trackColor = titleColor.copy(alpha = 0.18f)
                    )
                }
            }

            if (timerText != null) {
                Spacer(modifier = Modifier.width(8.dp))
                LiveTimerText(
                    timerText = timerText,
                    color = titleColor,
                    fontSize = metrics.timerFontSize
                )
            }
        }
    }
}

/** まとめカードの 1 行分の文字。グループ会話では発言者名を頭に付ける（1対1では付けない）。 */
internal fun messageLine(card: NotificationCard, message: CardMessage): String {
    val author = message.author
    return if (author.isNotBlank() && author != card.sender) {
        "$author: ${message.text}"
    } else {
        message.text
    }
}

/**
 * ライブ通知の時間表示（Studyplus の勉強時間など）。
 * 小さく点滅する LIVE ドットを添えて、「今も計測中」であることが一目で分かるようにする。
 */
@Composable
internal fun LiveTimerText(
    timerText: String,
    color: Color,
    fontSize: Float = 20f,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "livePulse")
    val dotAlpha by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900.motionMillis(), easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "liveDotAlpha"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(color.copy(alpha = dotAlpha))
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "LIVE",
                color = color.copy(alpha = CcAlpha.Caption),
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = timerText,
            color = color,
            fontSize = fontSize.sp,
            fontWeight = FontWeight.Bold,
            style = TextStyle(fontFeatureSettings = "tnum")
        )
    }
}

/** 通知カードの中の細い進捗バー（配達・アップロードなどの進行中通知用）。 */
@Composable
internal fun NotificationProgressBar(
    fraction: Float,
    color: Color,
    trackColor: Color
) {
    val animatedFraction by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 600.motionMillis()),
        label = "notificationProgress"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(3.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(trackColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animatedFraction)
                .fillMaxHeight()
                .clip(RoundedCornerShape(2.dp))
                .background(color)
        )
    }
}

/**
 * 通知カードのアイコン。
 *
 * v1.0.14: 送ってきた相手のアイコンを丸く出す（無ければアプリのアイコン）。
 * 相手アイコンのときは右下にアプリの小アイコンを重ねて、「誰から・どのアプリか」が一目で分かるようにする。
 * v1.4.7: [colorFilter] で通知アイコンの色（オリジナル / Material You / モノクロ）を切り替える。
 * 画像が取れなかったときは何も出さず、従来どおりのレイアウトになる。
 */
@Composable
internal fun NotificationCardAvatar(
    icon: ImageBitmap?,
    appIcon: ImageBitmap?,
    ringColor: Color,
    size: Dp = 46.dp,
    colorFilter: ColorFilter? = null
) {
    val bitmap = icon
    if (bitmap != null) {
        // アプリの小アイコンとその外側のリングは、相手アイコンの大きさに比例させる
        val badgeRingSize = size * 0.43f
        val badgeSize = size * 0.33f
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.08f))
        ) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = colorFilter,
                modifier = Modifier.fillMaxSize()
            )
            if (appIcon != null) {
                // 外側にカード色のリングを敷いて、相手の画像とアプリのアイコンを区切る
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(badgeRingSize)
                        .background(ringColor, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = appIcon,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        colorFilter = colorFilter,
                        modifier = Modifier
                            .size(badgeSize)
                            .clip(CircleShape)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.width(size * 0.28f))
    }
}
