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
import com.umeonigiri.chargescreensaver.data.StackMergeTarget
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
import com.umeonigiri.chargescreensaver.ui.widgets.NewsCardsWidget
import com.umeonigiri.chargescreensaver.ui.widgets.NewsTickerWidget
import com.umeonigiri.chargescreensaver.ui.widgets.NewsWidgetColors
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
 * v2.0.7: 向き（縦画面・横画面）ごとに解決したウィジェット描画用のセット。
 * Custom の設定が縦横で完全に分かれたので、それぞれの向きで別に作る。
 */
internal data class DisplayWidgetSet(
    val effective: List<EffectiveWidget>,
    val display: List<EffectiveWidget>,
    val byId: Map<WidgetId, EffectiveWidget>,
    val combinedChargingVisible: Boolean,
    val combinedChargingCells: List<ChargingCell>,
    val showMediaBand: Boolean,
    val showChargingWidget: Boolean,
    val showCombinedCharging: Boolean,
    val combinedChargingStatusCovered: Boolean,
    val showChargingArea: Boolean,
    val showNewsCards: Boolean,
    val showNewsTicker: Boolean,
    val notificationViewport: Dp
)

/**
 * v2.1.9: 横向きのニュースカード1ブロック分。
 * 2列レイアウトで左列（充電情報の下）と右列（音楽・歌詞の下、通知の上）の
 * どちらにも同じ見た目で置けるよう、幅・高さ連動の拡大縮小ごと切り出したもの。
 */
@Composable
internal fun LandscapeNewsCardsBlock(
    news: NewsUiState,
    newsSettings: NewsSettings,
    colors: NewsWidgetColors,
    cfg: WidgetConfig,
    flowCustom: Boolean,
    onOpen: (NewsArticle) -> Unit,
    onRefresh: () -> Unit
) {
    val caps = WidgetRegistry.capabilities(WidgetId.NEWS_CARDS)
    val widthFraction = if (caps.canAdjustWidth) cfg.widthFraction else 1f
    // v2.1.6: ニュースカードも幅・高さに連動して中の文字・余白を拡大縮小する。
    WidgetCardScale(
        cardScale = if (caps.canAdjustCardScale) cfg.cardScale else 1f,
        fontScale = if (caps.canAdjustFontScale) cfg.fontScale else 1f,
        widthRatio = if (flowCustom) (cfg.widthPercent / LayoutConfig.defaultWidthFor(WidgetId.NEWS_CARDS, landscape = true)).coerceIn(0.1f, 4f) else 1f,
        heightRatio = if (caps.canAdjustHeight) cfg.heightScale else 1f
    ) {
        Box(modifier = Modifier.alpha(cfg.opacity.coerceIn(0.2f, 1f))) {
            NewsCardsWidget(
                articles = news.cards,
                settings = newsSettings,
                isLoading = news.isLoading,
                colors = colors,
                onOpen = onOpen,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxWidth((0.94f * widthFraction).coerceIn(0.14f, 0.98f)),
                compact = true
            )
        }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun ScreensaverLandscape(
    settings: AppSettings,
    battery: BatteryState,
    media: MediaInfoState,
    notifications: List<NotificationCard>,
    heldNotifications: List<NotificationCard>,
    nowMillis: Long,
    timeFormatter: SimpleDateFormat,
    dateFormatter: SimpleDateFormat,
    baseAlpha: Float,
    primaryColor: Color,
    accentColor: Color,
    secondaryColor: Color,
    subtleColor: Color,
    barTrackColor: Color,
    useMaterialYou: Boolean,
    surfaceContainerColor: Color,
    containerColor: Color,
    accentContainerColor: Color,
    onAccentContainerColor: Color,
    lyricLines: List<LyricLine>,
    lyricsLoading: Boolean,
    lyricsExpanded: Boolean,
    lyricAttributionVisible: Boolean,
    lyricAttributionLabel: String,
    /** v2.2.9: クレジット内のリンク（Unison の曲ページ・投稿者、lrc.red など）。 */
    lyricAttributionLinks: List<AttributionLink> = emptyList(),
    lyricsTimingOffsetMs: Int,
    openLyricSource: () -> Unit,
    onToggleLyrics: () -> Unit,
    visualizer: AudioVisualizerMonitor,
    positionTickMs: Long,
    shiftX: Dp,
    shiftY: Dp,
    heightDp: Float,
    onPreviousTrack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onAlbumArtClick: () -> Unit,
    /** v1.9.6: ジャケットの位置を記録する（通常画面⇄プレーヤーの1枚移動）。 */
    jacketFlight: JacketFlightState? = null,
    /** v1.9.6: 移動のあいだ実物のジャケットを隠す（0f）。 */
    albumArtAlpha: Float = 1f,
    onDismissNotification: (Long?) -> Unit,
    onOpenNotification: (NotificationCard) -> Unit,
    onHoldNotification: (Long) -> Unit,
    /** v2.0.4: プレビュー用の仮の通知カード（通知が無いとき・編集モードの非表示表示に使う）。 */
    previewDummyNotifications: List<NotificationCard> = emptyList(),
    // v2.0.0: ウィジェットの表示解決結果と RSS ニュース
    effectiveWidgets: List<EffectiveWidget> = emptyList(),
    news: NewsUiState = NewsUiState(),
    newsSettings: NewsSettings = NewsSettings(),
    onRefreshNews: () -> Unit = {},
    onOpenNewsArticle: (NewsArticle) -> Unit = {},
    // v2.0.2: 充電関連の統合1枠と、横画面での自由配置編集
    combinedCharging: Boolean = false,
    combinedChargingCells: List<ChargingCell> = emptyList(),
    canEditLayout: Boolean = false,
    layoutEditMode: Boolean = false,
    onUpdateLayout: (((LayoutConfig) -> LayoutConfig) -> Unit)? = null,
    onResizeWidget: ((WidgetId, Float, Float, Float) -> Unit)? = null,
    // v2.0.3: スナップ・クイックパネル・重なり順・Undo
    snapEnabled: Boolean = true,
    onBeginEdit: (() -> Unit)? = null,
    onUpdateWidget: ((WidgetId, (WidgetConfig) -> WidgetConfig) -> Unit)? = null,
    onBringToFront: ((WidgetId) -> Unit)? = null,
    onSendToBack: ((WidgetId) -> Unit)? = null,
    /** v2.0.8: 編集モード中の縦スワイプで通知カードの中身をスクロールする（FreeWidgetCanvas の onEditScroll）。 */
    onEditScroll: ((WidgetId, Float) -> Boolean)? = null,
    /** v2.1.13: 非編集モードのカードタップ通知と、カード設定シートからの詳細設定要求。 */
    onWidgetTap: ((WidgetId) -> Unit)? = null,
    onOpenWidgetSettings: ((WidgetId) -> Unit)? = null,
    /** v2.1.17: カードの合体（ウィジェットスタック）。 */
    onMoveStack: ((String, Int, Int) -> Unit)? = null,
    onMergeDrop: ((WidgetId, StackMergeTarget) -> Unit)? = null,
    onDetachFromStack: ((WidgetId) -> Unit)? = null,
    onToggleStackEnabled: (() -> Unit)? = null,
    /** v2.2.6: 通知の件数・内容など、スタックの基準サイズを再計測する表示状態のキー。 */
    stackContentRevision: Any? = null,
    renderWidget: (@Composable (WidgetId, WidgetConfig) -> Unit)? = null,
    /** v2.1.8: 背景色の設定を反映したカード配色（null のときは従来の引数から作る）。 */
    cardColors: CardSurfaceColors? = null
) {
    val calendar = remember(nowMillis) {
        Calendar.getInstance().apply { timeInMillis = nowMillis }
    }
    val hourOfDay = calendar.get(Calendar.HOUR_OF_DAY)
    val timeText = remember(nowMillis, timeFormatter) { timeFormatter.format(Date(nowMillis)) }
    val dateText = remember(nowMillis, dateFormatter) { dateFormatter.format(Date(nowMillis)) }
    val clockFontSize = OrientationLayout.clockFontSizeSp(heightDp)
    val batteryFontSize = OrientationLayout.batteryFontSizeSp(heightDp)

    // v2.0.0: ウィジェットの表示解決結果（左ペイン＝充電まわり、右ペイン＝音楽・歌詞・ニュース）
    val widgetById = remember(effectiveWidgets) { effectiveWidgets.associateBy { it.id } }
    fun widgetVisible(id: WidgetId): Boolean = widgetById[id]?.visible == true
    fun widgetCfg(id: WidgetId): WidgetConfig = widgetById[id]?.config ?: WidgetConfig.DEFAULT
    val clockVisible = widgetVisible(WidgetId.CLOCK)
    val batteryVisible = widgetVisible(WidgetId.BATTERY)
    val chargingVisible = widgetVisible(WidgetId.CHARGING)
    val musicVisible = widgetVisible(WidgetId.MUSIC)
    val lyricsVisible = widgetVisible(WidgetId.LYRICS)
    val newsCardsVisible = widgetVisible(WidgetId.NEWS_CARDS)
    val newsTickerVisible = widgetVisible(WidgetId.NEWS_TICKER)

    // v2.1.9: 横向きの v1.x 配置（分割表示・LEGACY_SPLIT）では、左列に時計・残量・充電情報が
    //   縦に積まれて高さが溢れやすい。テロップのぶんを除いた高さが足りないときは、左列の
    //   文字と余白を少しコンパクトにして、充電情報の下端（電圧・推定時間など）まで
    //   テロップ上に収める。
    val landscapePreset = settings.layout.preset
    val dashboardPreset = landscapePreset == LayoutPreset.DASHBOARD
    val legacySplit = !combinedCharging
    val legacyTight = legacySplit && OrientationLayout.splitLeftCompact(heightDp, newsTickerVisible)
    val clockFontForLayout = if (legacyTight) OrientationLayout.LANDSCAPE_SPLIT_CLOCK_SP else clockFontSize
    val batteryFontForLayout = if (legacyTight) OrientationLayout.LANDSCAPE_SPLIT_BATTERY_SP else batteryFontSize
    // v2.1.9: 横向きのニュースカードは右列（音楽・歌詞の下、通知の上）に置く:
    //   - Dashboard（Standard を統合したメインプリセット）は充電レイアウトに関係なく右列
    //   - それ以外のプリセットでも v1.x 配置（分割表示）のときは右列
    //     （左列の高さが一杯で、ニュースカードが画面外へ押し出されて消えていたため）
    //   - 統合（COMBINED）のその他のプリセットだけ、従来どおり左列の充電情報の下
    val newsCardsInRightPane = newsCardsVisible && (dashboardPreset || legacySplit)

    val statusText = chargeStatusLabel(battery)
    // v2.0.10: 固定の 96dp 切り詰めをやめ、実際の残り高さは NotificationCardSlot が
    //   LocalNotificationBottomLimitPx（右ペインの下端 − テロップ）から詰める。
    val notificationViewport = OrientationLayout.notificationViewportDp(heightDp).dp
    // v2.1.8: カード背景の設定を反映した配色。テストや従来の呼び出し（cardColors = null）は
    //   これまでの色計算をそのまま使う。
    val uiCardColors = cardColors ?: CardSurfaceColors.legacy(
        container = containerColor,
        chargingContainer = if (useMaterialYou) {
            surfaceContainerColor.copy(alpha = 0.90f)
        } else {
            Color.White.copy(alpha = 0.08f)
        },
        pillContainer = if (useMaterialYou) {
            surfaceContainerColor.copy(alpha = 0.85f)
        } else {
            Color.Transparent
        },
        placeholder = if (useMaterialYou) {
            surfaceContainerColor
        } else {
            Color.White.copy(alpha = 0.08f)
        },
        title = primaryColor,
        secondary = secondaryColor,
        accent = accentColor,
        subtle = subtleColor,
        barTrack = barTrackColor,
        badge = accentContainerColor,
        onBadge = onAccentContainerColor
    )
    val cardContainerColor = uiCardColors.container
    val newsColors = NewsWidgetColors(
        container = uiCardColors.container,
        title = uiCardColors.title,
        secondary = uiCardColors.secondary,
        accent = uiCardColors.accent,
        subtle = uiCardColors.subtle,
        placeholder = uiCardColors.placeholder
    )
    val mediaAttribution = lyricAttributionVisible &&
        settings.lyricsAttributionPosition == LyricsAttributionPosition.MEDIA_TOP_RIGHT &&
        lyricLines.isNotEmpty()

    // v2.0.2: Custom＋自由配置のときは、横画面でも縦画面と同じキャンバスで
    //   ドラッグ配置・サイズ変更ができる（位置は横画面用に別保存）。
    //   標準（2列）などの従来レイアウトはこれまでどおり下の2列表示を使う。
    val customFreeCanvas = settings.layout.preset == LayoutPreset.CUSTOM &&
        settings.layout.freePlacement && renderWidget != null
    // v2.1.6: 横向きの流し込みレイアウトでも、Custom のときだけ幅の基準に横画面の既定幅を使う。
    val flowCustom = settings.layout.preset == LayoutPreset.CUSTOM
    val moveLandscapeWidget: ((WidgetId, Int, Int) -> Unit)? = onUpdateLayout?.let { update ->
        { id, xPct, yPct ->
            update { current ->
                current.withConfig(
                    id,
                    current.config(id, landscape = true).withPosition(xPct, yPct),
                    landscape = true
                )
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (customFreeCanvas) {
            val landscapeEditMode = layoutEditMode && canEditLayout
            // v2.1.1: 編集モード中も、表示 ON のパーツだけをキャンバスに描く。
            // v2.1.25: 通知も保留通知も0件のときは、通常表示では通知ウィジェットを
            //   キャンバスへ渡さない（スタックのメンバーから外す）。通知が1件以上ある・
            //   保留中の通知がある（保留件数をカードに表示する）・レイアウト編集モード
            //   （仮通知カードを表示・編集する）のときは従来どおり通知ウィジェットを残す。
            val hasNotificationToDisplay =
                notifications.isNotEmpty() || heldNotifications.isNotEmpty()
            val landscapeCanvasWidgets = effectiveWidgets.filter { widget ->
                widget.visible && (
                    widget.id != WidgetId.NOTIFICATION ||
                        hasNotificationToDisplay ||
                        landscapeEditMode
                )
            }
            Box(modifier = Modifier.fillMaxSize()) {
                // v2.0.5: 通知カードも NOTIFICATION ウィジェットとして同じキャンバスに置く
                //   （編集モード中も仮の通知カード（実サイズ）をそのまま選択・移動・リサイズできる）。
                FreeWidgetCanvas(
                    widgets = landscapeCanvasWidgets,
                    modifier = Modifier
                        .fillMaxSize()
                        .offset(x = shiftX, y = shiftY)
                        // v2.1.11: 横画面も上端・下端いっぱいまで配置できるよう、最小限の安全域だけ確保する。
                        .padding(top = 4.dp, bottom = 4.dp),
                    editMode = landscapeEditMode,
                    orientation = FreeCanvasOrientation.LANDSCAPE,
                    snapEnabled = snapEnabled,
                    // v2.0.10: 通知リストの表示高さの上限（px）。
                    notificationViewportMaxPx = with(LocalDensity.current) {
                        OrientationLayout.notificationViewportDp(heightDp).dp.toPx()
                    },
                    // v2.2.6: 通知の件数・内容の変化をスタックの再計測へ伝える。
                    stackContentRevision = stackContentRevision,
                    onBeginEdit = onBeginEdit,
                    onMoveWidget = moveLandscapeWidget,
                    onResizeWidget = onResizeWidget,
                    onUpdateWidget = onUpdateWidget,
                    onBringToFront = onBringToFront,
                    onSendToBack = onSendToBack,
                    onEditScroll = onEditScroll,
                    onWidgetTap = onWidgetTap,
                    onOpenWidgetSettings = onOpenWidgetSettings,
                    // v2.1.17: カードの合体（ウィジェットスタック）
                    stacks = settings.layout.stacks(true),
                    stackEnabled = settings.layout.stackEnabled,
                    onMoveStack = onMoveStack,
                    onMergeDrop = onMergeDrop,
                    onDetachFromStack = onDetachFromStack,
                    onToggleStackEnabled = onToggleStackEnabled
                ) { id, cfg -> renderWidget?.invoke(id, cfg) }
            }
        } else {
        // v2.0.10: 右ペインの下端（テロップが出ているときはその 30dp 上）までに
        //   通知リストのスクロール領域を収める。
        val inheritedLandscapeLimit = LocalNotificationBottomLimitPx.current
        val landscapeTickerReservePx = with(LocalDensity.current) {
            if (newsTickerVisible) 30.dp.toPx() else 0f
        }
        val landscapeBottomLimit = if (inheritedLandscapeLimit == Float.MAX_VALUE) {
            inheritedLandscapeLimit
        } else {
            inheritedLandscapeLimit - landscapeTickerReservePx
        }
        CompositionLocalProvider(
            LocalNotificationBottomLimitPx provides landscapeBottomLimit
        ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = if (newsTickerVisible) 30.dp else 0.dp)
                .offset(x = shiftX, y = shiftY)
                .testTag("screensaverLandscape"),
            horizontalArrangement = Arrangement.spacedBy(OrientationLayout.PANE_GAP_DP.dp),
            verticalAlignment = Alignment.Top
        ) {
            // ------------------------------------------------ 左ペイン：充電まわり
            Column(
                modifier = Modifier
                    .weight(OrientationLayout.SCREENSAVER_LEFT_SHARE)
                    .fillMaxHeight()
                    .testTag("screensaverLandscapeLeft"),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 充電状態（左寄せ）。v2.0.2: 統合1枠に充電情報（状態を含む）が入っているときは出さない。
                // v2.0.5: 右側のセル一覧から状態を外したので、統合1枠の左側に状態が出るときだけ隠す。
                if (!(combinedCharging && batteryVisible && settings.showBattery)) {
                // v2.1.9: v1.x 配置のコンパクト表示中はステータスピルの余白・文字も少し詰める。
                val pillHorizontalPad = if (legacyTight) 10.dp else 12.dp
                val pillVerticalPad = if (legacyTight) 3.dp else 5.dp
                val pillIconSize = if (legacyTight) 12.dp else 14.dp
                val pillIconGap = if (legacyTight) 3.dp else 4.dp
                val pillFontSize = if (legacyTight) 12.sp else 13.sp
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = uiCardColors.pillContainer,
                        shape = CircleShape
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = pillHorizontalPad, vertical = pillVerticalPad),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (battery.isCharging || battery.isFull || battery.isBypassPower) {
                                Icon(
                                    imageVector = AppIcons.Bolt,
                                    contentDescription = null,
                                    tint = uiCardColors.accent,
                                    modifier = Modifier.size(pillIconSize)
                                )
                                Spacer(modifier = Modifier.width(pillIconGap))
                            }
                            Text(
                                text = statusText,
                                color = uiCardColors.title,
                                fontSize = pillFontSize,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
                }

                Spacer(modifier = Modifier.weight(0.10f))

                // 時計・日付（ウィジェット）
                if (clockVisible) {
                    val cfg = widgetCfg(WidgetId.CLOCK)
                    val caps = WidgetRegistry.capabilities(WidgetId.CLOCK)
                    WidgetCardScale(
                        cardScale = if (caps.canAdjustCardScale) cfg.cardScale else 1f,
                        fontScale = if (caps.canAdjustFontScale) cfg.fontScale else 1f,
                        widthRatio = if (flowCustom) (cfg.widthPercent / LayoutConfig.defaultWidthFor(WidgetId.CLOCK, landscape = true)).coerceIn(0.1f, 4f) else 1f,
                        heightRatio = if (caps.canAdjustHeight) cfg.heightScale else 1f
                    ) {
                        Column(
                            modifier = Modifier.alpha(cfg.opacity.coerceIn(0.2f, 1f)),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (settings.showClock) {
                                Row(verticalAlignment = Alignment.Bottom) {
                                    if (!settings.use24HourFormat) {
                                        Text(
                                            text = if (hourOfDay < 12) "AM" else "PM",
                                            color = secondaryColor,
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.Medium,
                                            modifier = Modifier.padding(end = 6.dp, bottom = if (legacyTight) 6.dp else 10.dp)
                                        )
                                    }
                                    Text(
                                        text = timeText,
                                        color = primaryColor,
                                        style = TextStyle(
                                            fontSize = clockFontForLayout.sp,
                                            fontWeight = FontWeight.Bold,
                                            fontFeatureSettings = "tnum",
                                            letterSpacing = (-1.5).sp
                                        )
                                    )
                                }
                            }
                            if (settings.showDate) {
                                Spacer(modifier = Modifier.height(if (legacyTight) 1.dp else 2.dp))
                                Text(
                                    text = dateText,
                                    color = primaryColor.copy(alpha = baseAlpha * 0.9f),
                                    fontSize = if (legacyTight) 14.sp else 17.sp,
                                    fontWeight = FontWeight.Normal
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(0.12f))

                // バッテリー残量・バー・充電方式（ウィジェット）
                if (batteryVisible) {
                    val cfg = widgetCfg(WidgetId.BATTERY)
                    val caps = WidgetRegistry.capabilities(WidgetId.BATTERY)
                    val widthFraction = if (caps.canAdjustWidth) cfg.widthFraction else 1f
                    val animatedProgress by animateFloatAsState(
                        targetValue = (battery.levelPercent / 100f).coerceIn(0f, 1f),
                        animationSpec = tween(durationMillis = 700.motionMillis()),
                        label = "batteryProgressLandscape"
                    )
                    if (combinedCharging) {
                        // v2.0.2: 充電関連を1枠に（左に大きな残量、右に充電情報）。
                        val plugLabel = if (battery.isBypassPower) {
                            val method = battery.plugType.label.removeSuffix("充電")
                            if (method.isNotBlank()) "ダイレクト給電 ($method)" else "ダイレクト給電"
                        } else {
                            battery.plugType.label
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        WidgetCardScale(
                            cardScale = if (caps.canAdjustCardScale) cfg.cardScale else 1f,
                            fontScale = if (caps.canAdjustFontScale) cfg.fontScale else 1f,
                            widthRatio = if (flowCustom) (cfg.widthPercent / LayoutConfig.defaultWidthFor(WidgetId.BATTERY, landscape = true)).coerceIn(0.1f, 4f) else 1f,
                            heightRatio = if (caps.canAdjustHeight) cfg.heightScale else 1f
                        ) {
                            Box(modifier = Modifier.alpha(cfg.opacity.coerceIn(0.2f, 1f))) {
                                CombinedChargingBox(
                                    levelPercent = battery.levelPercent,
                                    progress = animatedProgress,
                                    plugLabel = plugLabel,
                                    showPlugBolt = battery.plugType != ChargePlugType.NONE,
                                    cells = combinedChargingCells,
                                    containerColor = uiCardColors.chargingContainer,
                                    titleColor = uiCardColors.title,
                                    secondaryColor = uiCardColors.secondary,
                                    accentColor = uiCardColors.accent,
                                    subtleColor = uiCardColors.subtle,
                                    barTrackColor = uiCardColors.barTrack,
                                    modifier = Modifier.fillMaxWidth((0.98f * widthFraction).coerceIn(0.14f, 0.98f)),
                                    compact = true,
                                    showBatteryPart = settings.showBattery
                                )
                            }
                        }
                    } else {
                    WidgetCardScale(
                        cardScale = if (caps.canAdjustCardScale) cfg.cardScale else 1f,
                        fontScale = if (caps.canAdjustFontScale) cfg.fontScale else 1f,
                        widthRatio = if (flowCustom) (cfg.widthPercent / LayoutConfig.defaultWidthFor(WidgetId.BATTERY, landscape = true)).coerceIn(0.1f, 4f) else 1f,
                        heightRatio = if (caps.canAdjustHeight) cfg.heightScale else 1f
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth(widthFraction.coerceIn(0.15f, 1f))
                                .alpha(cfg.opacity.coerceIn(0.2f, 1f)),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            val batteryBarHeight = if (legacyTight) 11.dp else 14.dp
                            val batteryBarCorner = if (legacyTight) 5.5.dp else 7.dp
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = "${battery.levelPercent}",
                                    color = primaryColor,
                                    style = TextStyle(
                                        fontSize = batteryFontForLayout.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum",
                                        letterSpacing = (-2).sp
                                    )
                                )
                                Text(
                                    text = "%",
                                    color = primaryColor,
                                    fontSize = (batteryFontForLayout * 0.46f).sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(start = 2.dp, bottom = if (legacyTight) 5.dp else 8.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(if (legacyTight) 2.dp else 4.dp))

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.92f)
                                    .height(batteryBarHeight)
                                    .clip(RoundedCornerShape(batteryBarCorner))
                                    .background(barTrackColor)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(animatedProgress)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(batteryBarCorner))
                                        .background(accentColor)
                                )
                            }

                            Spacer(modifier = Modifier.height(if (legacyTight) 4.dp else 8.dp))

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (battery.plugType != ChargePlugType.NONE) {
                                    Icon(
                                        imageVector = AppIcons.Bolt,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(if (legacyTight) 13.dp else 15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                val plugLabel = if (battery.isBypassPower) {
                                    val method = battery.plugType.label.removeSuffix("充電")
                                    if (method.isNotBlank()) "ダイレクト給電 ($method)" else "ダイレクト給電"
                                } else {
                                    battery.plugType.label
                                }
                                Text(
                                    text = plugLabel,
                                    color = primaryColor.copy(alpha = baseAlpha * 0.92f),
                                    fontSize = if (legacyTight) 12.sp else 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                    }
                }

                // 充電情報（1つの枠にまとめる・v2.0.0）
                if (!combinedCharging && chargingVisible) {
                    val cells = ChargingInfo.cells(settings, battery)
                    if (cells.isNotEmpty()) {
                        val cfg = widgetCfg(WidgetId.CHARGING)
                        val caps = WidgetRegistry.capabilities(WidgetId.CHARGING)
                        val widthFraction = if (caps.canAdjustWidth) cfg.widthFraction else 1f
                        Spacer(modifier = Modifier.height(if (legacyTight) 4.dp else 6.dp))
                        WidgetCardScale(
                            cardScale = if (caps.canAdjustCardScale) cfg.cardScale else 1f,
                            fontScale = if (caps.canAdjustFontScale) cfg.fontScale else 1f,
                            widthRatio = if (flowCustom) (cfg.widthPercent / LayoutConfig.defaultWidthFor(WidgetId.CHARGING, landscape = true)).coerceIn(0.1f, 4f) else 1f,
                            heightRatio = if (caps.canAdjustHeight) cfg.heightScale else 1f
                        ) {
                            Box(modifier = Modifier.alpha(cfg.opacity.coerceIn(0.2f, 1f))) {
                                ChargingInfoBox(
                                    cells = cells,
                                    containerColor = uiCardColors.chargingContainer,
                                    titleColor = uiCardColors.title,
                                    secondaryColor = uiCardColors.secondary,
                                    accentColor = uiCardColors.accent,
                                    subtleColor = uiCardColors.subtle,
                                    modifier = Modifier.fillMaxWidth((0.96f * widthFraction).coerceIn(0.14f, 0.96f)),
                                    compact = true,
                                    columns = 3
                                )
                            }
                        }
                    }
                }

                // ニュースカード
                // v2.1.9: 横向きでは右列（音楽・歌詞の下、通知の上）へ移す（Dashboard は充電レイアウトに
                //   関係なく、それ以外も v1.x 配置（LEGACY_SPLIT）のとき）。ここは統合（COMBINED）の
                //   その他のプリセットだけに残る。
                if (newsCardsVisible && !newsCardsInRightPane) {
                    val cfg = widgetCfg(WidgetId.NEWS_CARDS)
                    Spacer(modifier = Modifier.height(6.dp))
                    LandscapeNewsCardsBlock(
                        news = news,
                        newsSettings = newsSettings,
                        colors = newsColors,
                        cfg = cfg,
                        flowCustom = flowCustom,
                        onOpen = onOpenNewsArticle,
                        onRefresh = onRefreshNews
                    )
                }

                Spacer(modifier = Modifier.weight(0.30f))
            }

            // ------------------------------------------------ 右ペイン：音楽・歌詞・通知
            Column(
                modifier = Modifier
                    .weight(1f - OrientationLayout.SCREENSAVER_LEFT_SHARE)
                    .fillMaxHeight()
                    .testTag("screensaverLandscapeRight")
            ) {
                if (musicVisible) {
                    val cfg = widgetCfg(WidgetId.MUSIC)
                    val caps = WidgetRegistry.capabilities(WidgetId.MUSIC)
                    val widthFraction = if (caps.canAdjustWidth) cfg.widthFraction else 1f
                    // v2.1.6: 音楽も幅・高さに連動して中の文字・ジャケット・余白を拡大縮小する。
                    WidgetCardScale(
                        cardScale = if (caps.canAdjustCardScale) cfg.cardScale else 1f,
                        fontScale = if (caps.canAdjustFontScale) cfg.fontScale else 1f,
                        widthRatio = if (flowCustom) (cfg.widthPercent / LayoutConfig.defaultWidthFor(WidgetId.MUSIC, landscape = true)).coerceIn(0.1f, 4f) else 1f,
                        heightRatio = if (caps.canAdjustHeight) cfg.heightScale else 1f
                    ) {
                    Box(modifier = Modifier.alpha(cfg.opacity.coerceIn(0.2f, 1f))) {
                        MediaSection(
                            media = media,
                            nowElapsedMs = { positionTickMs },
                            showAlbumArt = settings.showAlbumArt,
                            albumArtColorMode = settings.albumArtColorMode,
                            showAttribution = mediaAttribution,
                            attributionLabel = lyricAttributionLabel,
                            attributionLinks = lyricAttributionLinks,
                            onAttributionClick = openLyricSource,
                            visualizer = visualizer,
                            showVisualizer = settings.showAudioVisualizer,
                            primaryColor = primaryColor,
                            accentColor = accentColor,
                            accentContainerColor = accentContainerColor,
                            onAccentContainerColor = onAccentContainerColor,
                            secondaryColor = secondaryColor,
                            subtleColor = subtleColor,
                            useMaterialYou = useMaterialYou,
                            baseAlpha = baseAlpha,
                            onPreviousTrack = onPreviousTrack,
                            onTogglePlayPause = onTogglePlayPause,
                            onNextTrack = onNextTrack,
                            onSeekTo = onSeekTo,
                            hapticEnabled = settings.hapticEnabled,
                            hapticStrength = settings.hapticStrength,
                            onAlbumArtClick = onAlbumArtClick,
                            jacketFlight = jacketFlight,
                            albumArtAlpha = albumArtAlpha,
                            modifier = Modifier.fillMaxWidth((0.98f * widthFraction).coerceIn(0.14f, 0.98f))
                        )
                    }
                    }
                }

                // 歌詞（1行。タップで前後行つきへ開く：設定「歌詞の表示モード」に従う）
                if (lyricsVisible) {
                    val cfg = widgetCfg(WidgetId.LYRICS)
                    val caps = WidgetRegistry.capabilities(WidgetId.LYRICS)
                    val lyricsWidthFraction = if (caps.canAdjustWidth) cfg.widthFraction else 1f
                    WidgetCardScale(
                        cardScale = if (caps.canAdjustCardScale) cfg.cardScale else 1f,
                        fontScale = if (caps.canAdjustFontScale) cfg.fontScale else 1f,
                        widthRatio = if (flowCustom) (cfg.widthPercent / LayoutConfig.defaultWidthFor(WidgetId.LYRICS, landscape = true)).coerceIn(0.1f, 4f) else 1f,
                        heightRatio = if (caps.canAdjustHeight) cfg.heightScale else 1f
                    ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(lyricsWidthFraction.coerceIn(0.15f, 1f))
                            .alpha(cfg.opacity.coerceIn(0.2f, 1f))
                    ) {
                        if (lyricsLoading) {
                            Spacer(modifier = Modifier.height(8.dp))
                            LyricsLoadingRow(
                                fontSize = settings.lyricsFontSize,
                                color = Color.White.copy(alpha = baseAlpha * 0.42f),
                                fontScalePercent = settings.mainLyricsScalePercent
                            )
                        } else if (lyricLines.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            LyricsPanel(
                                lines = lyricLines,
                                media = media,
                                expanded = lyricsExpanded,
                                timingOffsetMs = lyricsTimingOffsetMs,
                                displayMode = settings.lyricsDisplayMode,
                                fontSize = settings.lyricsFontSize,
                                fontScalePercent = settings.mainLyricsScalePercent,
                                alignment = settings.lyricsAlignment,
                                boldCurrent = settings.lyricsBoldCurrent,
                                showInterludeDots = settings.showInterludeDots,
                                showAttribution = lyricAttributionVisible,
                                attributionLabel = lyricAttributionLabel,
                                attributionLinks = lyricAttributionLinks,
                                onAttributionClick = openLyricSource,
                                attributionPosition = settings.lyricsAttributionPosition,
                                musicVisible = musicVisible,
                                onToggle = onToggleLyrics,
                                onSeekTo = onSeekTo,
                                primaryColor = primaryColor,
                                dimColor = Color.White.copy(alpha = baseAlpha * 0.42f),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    }
                }

                // v2.1.9: 横向きのニュースカードは右列（音楽・歌詞の下、通知の上）に置く。
                //   Dashboard は充電レイアウトが統合（COMBINED）・v1.x 配置（LEGACY_SPLIT）のどちらでも、
                //   それ以外のプリセットでも v1.x 配置のときは右列に置く（左列の時計・残量・充電情報で
                //   高さが一杯になり、ニュースカードが画面外へ押し出されて消えていたため）。
                if (newsCardsInRightPane) {
                    val cfg = widgetCfg(WidgetId.NEWS_CARDS)
                    Spacer(modifier = Modifier.height(6.dp))
                    LandscapeNewsCardsBlock(
                        news = news,
                        newsSettings = newsSettings,
                        colors = newsColors,
                        cfg = cfg,
                        flowCustom = flowCustom,
                        onOpen = onOpenNewsArticle,
                        onRefresh = onRefreshNews
                    )
                }

                // v1.9.4: 音楽も出ていないときは、通知を下端に寄せる。
                //   v2.1.9: ニュースカードは Dashboard／v1.x 配置では右列（音楽・歌詞の下）へ置く。
                if (!musicVisible) {
                    Spacer(modifier = Modifier.weight(1f))
                }

                // v2.0.6: 仮の通知カードは編集モード中（layoutEditMode）で通知が無いときだけ渡される
                //   （通常のプレビュー表示では実通知が無ければ通知カードを出さない）。
                // v2.0.5: 通知カードも NOTIFICATION ウィジェットの設定（表示・幅・文字サイズ・透明度）に従う。
                if (widgetVisible(WidgetId.NOTIFICATION)) {
                    val notifCfg = widgetCfg(WidgetId.NOTIFICATION)
                    val notifCaps = WidgetRegistry.capabilities(WidgetId.NOTIFICATION)
                    val notifWidthFraction = if (notifCaps.canAdjustWidth) notifCfg.widthFraction else 1f
                    val showDummyNotificationsLandscape = notifications.isEmpty() && previewDummyNotifications.isNotEmpty()
                    WidgetCardScale(
                            cardScale = if (notifCaps.canAdjustCardScale) notifCfg.cardScale else 1f,
                            fontScale = if (notifCaps.canAdjustFontScale) notifCfg.fontScale else 1f,
                            widthRatio = if (flowCustom) (notifCfg.widthPercent / LayoutConfig.defaultWidthFor(WidgetId.NOTIFICATION, landscape = true)).coerceIn(0.1f, 4f) else 1f,
                            heightRatio = if (notifCaps.canAdjustHeight) notifCfg.heightScale else 1f
                        ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(notifWidthFraction.coerceIn(0.15f, 1f))
                                .alpha(notifCfg.opacity.coerceIn(0.2f, 1f)),
                            contentAlignment = Alignment.Center
                        ) {
                            NotificationCardSlot(
                                cards = if (showDummyNotificationsLandscape) previewDummyNotifications else notifications,
                                attachToMedia = musicVisible,
                                containerColor = cardContainerColor,
                                badgeColor = uiCardColors.badge,
                                onBadgeColor = uiCardColors.onBadge,
                                titleColor = uiCardColors.title,
                                bodyColor = uiCardColors.secondary,
                                dividerColor = uiCardColors.subtle,
                                hintBackgroundColor = if (uiCardColors.isLight) {
                                    Color.White.copy(alpha = 0.65f)
                                } else {
                                    Color.Black.copy(alpha = 0.55f)
                                },
                                iconColorMode = settings.notificationIconColorMode,
                                onDismiss = if (showDummyNotificationsLandscape) ({}) else onDismissNotification,
                                onOpen = if (showDummyNotificationsLandscape) ({}) else onOpenNotification,
                                onHold = if (showDummyNotificationsLandscape) ({}) else onHoldNotification,
                                heldCount = if (showDummyNotificationsLandscape) 0 else heldNotifications.size,
                                viewportMaxHeight = notificationViewport,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    // v1.9.4: 歌詞と通知の間の余白を確かめるための目印
                                    .testTag("screensaverLandscapeNotifications")
                            )
                        }
                    }
                }
            }
        }
        }

        // ニューステロップ（画面下部に固定・v2.0.0）
        if (newsTickerVisible) {
            val cfg = widgetCfg(WidgetId.NEWS_TICKER)
            val caps = WidgetRegistry.capabilities(WidgetId.NEWS_TICKER)
            val tickerWidthFraction = if (caps.canAdjustWidth) cfg.widthFraction else 1f
            WidgetCardScale(
                cardScale = if (caps.canAdjustCardScale) cfg.cardScale else 1f,
                fontScale = if (caps.canAdjustFontScale) cfg.fontScale else 1f,
                widthRatio = if (flowCustom) (cfg.widthPercent / LayoutConfig.defaultWidthFor(WidgetId.NEWS_TICKER, landscape = true)).coerceIn(0.1f, 4f) else 1f,
                heightRatio = if (caps.canAdjustHeight) cfg.heightScale else 1f
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .alpha(cfg.opacity.coerceIn(0.2f, 1f)),
                    contentAlignment = Alignment.Center
                ) {
                    NewsTickerWidget(
                        articles = news.ticker,
                        colors = newsColors,
                        onOpen = onOpenNewsArticle,
                        modifier = Modifier.fillMaxWidth(tickerWidthFraction),
                        compact = true,
                        speedDpPerSec = newsSettings.safeTickerSpeed.toFloat()
                    )
                }
            }
        }
        }
    }
}
