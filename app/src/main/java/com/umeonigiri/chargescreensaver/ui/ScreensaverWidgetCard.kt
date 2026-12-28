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
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animate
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
import androidx.compose.foundation.ScrollState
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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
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
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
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
import com.umeonigiri.chargescreensaver.data.LayoutEditGuideStore
import com.umeonigiri.chargescreensaver.data.LayoutEntryKind
import com.umeonigiri.chargescreensaver.data.LayoutLibrary
import com.umeonigiri.chargescreensaver.data.LayoutPreset
import com.umeonigiri.chargescreensaver.data.LayoutResolution
import com.umeonigiri.chargescreensaver.data.LayoutResolver
import com.umeonigiri.chargescreensaver.data.LayoutSchedule
import com.umeonigiri.chargescreensaver.data.LayoutTimeBandRules
import com.umeonigiri.chargescreensaver.data.LyricsAlignment
import com.umeonigiri.chargescreensaver.data.LyricsAttributionPosition
import com.umeonigiri.chargescreensaver.data.LyricsDisplayMode
import com.umeonigiri.chargescreensaver.data.LyricsFontSize
import com.umeonigiri.chargescreensaver.data.LyricsSizeScale
import com.umeonigiri.chargescreensaver.data.NewsSettings
import com.umeonigiri.chargescreensaver.data.ProfileLayoutPlan
import com.umeonigiri.chargescreensaver.data.StackMergeTarget
import com.umeonigiri.chargescreensaver.data.TrackTiming
import com.umeonigiri.chargescreensaver.data.WidgetConfig
import com.umeonigiri.chargescreensaver.data.WidgetId
import com.umeonigiri.chargescreensaver.data.WidgetLayoutEngine
import com.umeonigiri.chargescreensaver.data.WidgetRegistry
import com.umeonigiri.chargescreensaver.data.withLayoutVisibility
import com.umeonigiri.chargescreensaver.lyrics.LrcParser
import com.umeonigiri.chargescreensaver.lyrics.LyricInterlude
import com.umeonigiri.chargescreensaver.lyrics.LyricLine
import com.umeonigiri.chargescreensaver.lyrics.LyricWindow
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
import com.umeonigiri.chargescreensaver.ui.widgets.StackPageFillMode
import com.umeonigiri.chargescreensaver.ui.widgets.NewsCardsWidget
import com.umeonigiri.chargescreensaver.ui.widgets.newsCardsDisplayArgs
import com.umeonigiri.chargescreensaver.ui.widgets.NewsTickerWidget
import com.umeonigiri.chargescreensaver.ui.widgets.NewsWidgetColors
import com.umeonigiri.chargescreensaver.ui.widgets.WidgetCardScale
import com.umeonigiri.chargescreensaver.ui.widgets.WidgetHeightScale
import com.umeonigiri.chargescreensaver.ui.widgets.WidgetRenderScale
import com.umeonigiri.chargescreensaver.ui.widgets.linkedHeightFrameScale
import com.umeonigiri.chargescreensaver.ui.widgets.singleCardContentLinkScale
import com.umeonigiri.chargescreensaver.ui.widgets.singleCardFrameHeightScale
import com.umeonigiri.chargescreensaver.ui.widgets.singleCardFrameIsTallerThanContent
import com.umeonigiri.chargescreensaver.ui.widgets.widgetCardWidthFraction
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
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


/**
 * v2.1.22: 1つのウィジェット（カード）を描く。もとは [ScreensaverScreen] 内の renderWidget ラムダだったものを
 * 責務ごとにこのファイルへ切り出した（挙動・描画・引数は同じ）。
 *
 * - v2.1.21: レイアウト編集モード中は、カード内部の本来のアクション（ニュースを開く・更新、
 *   ジャケットタップで音楽プレーヤーへ、再生／曲送り・シーク、歌詞提供元リンク、歌詞の開閉・
 *   行タップのシーク、通知のタップ／ダブルタップ／左右スワイプ）を一切発火させない。
 * - v2.1.22: プレビューのカードタップ遷移（onWidgetTap != null）も同じくガードする。
 *   さらに、プレビューのカードタップ（onCardTap）はカード本体の前面に重ねた層で受け止め、
 *   カード内部の clickable がタップを先取りして設定へ移れない不具合を直した。
 */
@Composable
internal fun ScreensaverWidgetCard(
    widgetId: WidgetId,
    widgetCfg: WidgetConfig,
    compactWidgets: Boolean,
    notificationViewportMax: Dp,
    renderCombinedVisible: Boolean,
    renderCombinedCells: List<ChargingCell>,
    renderTickerVisible: Boolean,
    notificationScrollState: ScrollState?,
    frameParams: WidgetFrameParams,
    combinedCharging: Boolean,
    settings: AppSettings,
    battery: BatteryState,
    media: MediaInfoState,
    /**
     * v2.4.7: 仮の音楽カード・仮の歌詞（[PreviewDummyMedia] / [PreviewDummyLyrics]）を出すか。
     * 編集中のプレビューだけ true。疑似スクリーンセーバーを起動した画面と本番は false。
     */
    showSampleMedia: Boolean,
    notifications: List<NotificationCard>,
    heldNotifications: List<NotificationCard>,
    previewDummyNotification: NotificationCard?,
    news: NewsUiState,
    newsSettings: NewsSettings,
    newsColors: NewsWidgetColors,
    cardColors: CardSurfaceColors,
    cardContainerColor: Color,
    chargingContainerColor: Color,
    primaryColor: Color,
    secondaryColor: Color,
    accentColor: Color,
    accentContainerColor: Color,
    onAccentContainerColor: Color,
    subtleColor: Color,
    barTrackColor: Color,
    baseAlpha: Float,
    minuteMillis: Long,
    positionTickMs: Long,
    hourOfDay: Int,
    timeFormatter: SimpleDateFormat,
    dateFormatter: SimpleDateFormat,
    visualizerMonitor: AudioVisualizerMonitor,
    jacketFlight: JacketFlightState,
    jacketAlpha: Float,
    lyricLines: List<LyricLine>,
    lyricsLoading: Boolean,
    lyricsContent: LyricsPanelContent,
    lyricAttributionLabel: String,
    /** v2.2.9: クレジット内のリンク（Unison の曲ページ・投稿者、lrc.red など）。 */
    lyricAttributionLinks: List<AttributionLink> = emptyList(),
    lyricsAttributionVisible: Boolean,
    lyricsExpanded: Boolean,
    lyricsTimingOffsetMs: Int,
    layoutEditMode: Boolean,
    editModeActionsBlocked: Boolean,
    onDismissNotification: (Long?) -> Unit,
    onOpenNotification: (NotificationCard) -> Unit,
    onHoldNotification: (Long) -> Unit,
    safeOpenNews: (NewsArticle) -> Unit,
    safeRefreshNews: () -> Unit,
    safePreviousTrack: () -> Unit,
    safeTogglePlayPause: () -> Unit,
    safeNextTrack: () -> Unit,
    safeSeekTo: (Long) -> Unit,
    safeAttributionClick: () -> Unit,
    safeToggleLyrics: () -> Unit,
    safeAlbumArtClick: () -> Unit
) {
        val onTap = frameParams.onCardTap
        val widthBaselinePercent = frameParams.widthBaselinePercent
        val framePadding = frameParams.framePadding
        // v2.1.21: レイアウト編集モード中は、カード内部の本来のアクション（ニュースを開く・更新、
        //   ジャケットタップで音楽プレーヤーへ、再生／曲送り・シーク、歌詞提供元リンク、歌詞の開閉・
        //   行タップのシーク、通知のタップ／ダブルタップ／左右スワイプ）を一切発火させない。
        // v2.1.22: プレビューのカードタップ遷移（onWidgetTap != null）も同じくガードする。
        //   FreeWidgetCanvas の前面タップ層がタップを止めているが、万一すり抜けても
        //   カード本来の動作が起きないよう、ここでもコールバックを無効化する（二重防御）。
        val caps = WidgetRegistry.capabilities(widgetId)
        val fontScaleForWidget = if (caps.canAdjustFontScale) widgetCfg.fontScale else 1f
        val cardScaleForWidget = if (caps.canAdjustCardScale) widgetCfg.cardScale else 1f
        // v2.0.7: カード枠の幅はここで一度だけ決める（中の各ウィジェットは fillMaxWidth で埋める）。
        // v2.1.12: 最小幅 15% に対応するよう、下限を 0.14/0.15 へ下げた。
        // v2.2.4: スタックの枠幅計算（StackPagesHost）と同じ式を使う共通関数へ切り出し。
        val cardWidthFraction = widgetCardWidthFraction(widgetId, widgetCfg.widthPercent)
        // v2.1.1: 高さは幅とは独立した軸。自然な高さに heightScale を掛けた枠に中身を収める。
        val heightScaleForWidget = if (caps.canAdjustHeight) widgetCfg.heightScale else 1f
        // v2.4.4: 中身の連動倍率は「枠が基準より小さいときだけ縮める」倍率（min(1, 幅比, 高さ比)）。
        //   幅・高さのリサイズでは中身を拡大しない（拡大はカードサイズ・文字サイズで行う）。
        //   これにより幅を広げても中身の高さが伸びず、高さを伸ばしても中身が横に広がらない。
        val widthRatioForWidget = if (caps.canAdjustWidth) {
            (widgetCfg.widthPercent / widthBaselinePercent.coerceAtLeast(1f)).coerceIn(0.05f, 8f)
        } else {
            1f
        }
        // v2.1.12: 時計と歌詞は高さ方向に伸ばしたときも枠に合わせて中身を大きくできる
        //   （時計は幅に合わせた自動縮小、歌詞は折り返しで収まる）。v2.4.4 からは拡大に使わない。
        // v2.1.13: 幅が基準未満なら幅の比で頭打ちにする（狭い幅で文字がはみ出して切れないように）。
        // v2.4.5: 式を singleCardContentLinkScale へ集約（単体テストと同じ関数を使う）。
        val linkScaleForWidget = singleCardContentLinkScale(widthRatioForWidget, heightScaleForWidget)
        // v2.1.12: 歌詞は文字の大きさが幅に対して相対的に大きくなったとき（高さ方向に拡大した等）、
        //   枠の幅でより多くの行に折り返せるようにする（切れにくくする）。
        val lyricGrow = ((cardScaleForWidget * linkScaleForWidget) /
            widthRatioForWidget.coerceAtLeast(0.05f)).coerceAtLeast(1f)
        // v2.3.7: 基本の最大行数は LyricsMetrics.CURRENT_MAX_LINES（2 → 3）。
        val lyricCurrentMaxLines = if (lyricGrow > 1.15f) {
            (LyricsMetrics.CURRENT_MAX_LINES.toFloat() * lyricGrow).roundToInt()
                .coerceIn(LyricsMetrics.CURRENT_MAX_LINES, 8)
        } else {
            LyricsMetrics.CURRENT_MAX_LINES
        }
        val lyricNeighborMaxLines = if (lyricGrow > 1.15f) {
            lyricGrow.roundToInt().coerceIn(1, 4)
        } else {
            LyricsMetrics.NEIGHBOR_MAX_LINES
        }
        val cardTapInteraction = remember(widgetId) { MutableInteractionSource() }
        // v2.2.3: スタック（StackPagesHost）のページとして描かれているか、その描画パス。
        //   NATURAL = 枠サイズを決める自然サイズ計測（高さ設定は使わない）
        //   FILL    = 確定した枠いっぱいにカード背景ごと広げる
        //   NONE    = 単体カード（従来どおりの自然なサイズ・高さ設定）
        val stackMode = LocalStackPageFill.current
        val stackFill = stackMode == StackPageFillMode.FILL
        val stackNatural = stackMode == StackPageFillMode.NATURAL
        // v2.2.4: スタックの基準サイズ計測（NATURAL）は、幅設定によらず
        //   「基準幅（向き別の既定幅）・等倍」で中身の基準の高さを測る。
        //   実際の枠サイズは StackPagesHost が基準の高さに幅比・高さ比・カードサイズ比を
        //   掛けて毎回計算する。
        val naturalBaseWidthFraction = remember(widgetId, widthBaselinePercent) {
            widgetCardWidthFraction(
                widgetId,
                if (widthBaselinePercent > 0f) widthBaselinePercent else WidgetConfig.DEFAULT_WIDTH
            )
        }
        WidgetRenderScale(
            // v2.2.4: NATURAL は基準サイズ計測なので等倍（1f）で描く。
            cardScale = if (stackNatural) 1f else (cardScaleForWidget * linkScaleForWidget).coerceIn(0.15f, 4f),
            fontScale = fontScaleForWidget
        ) {
            Box(
                modifier = Modifier
                    .clipToBounds()
                    .alpha(widgetCfg.opacity.coerceIn(0.2f, 1f))
                    .then(
                        when {
                            // v2.2.4: スタックの確定枠で描く FILL は、個別の幅設定を使わず
                            //   枠いっぱいに背景ごと広げる（枠の右側に余白を残さない）。
                            stackFill -> Modifier.fillMaxWidth().fillMaxHeight()
                            // v2.2.4: 基準サイズ計測（NATURAL）は基準幅・等倍で測る。
                            stackNatural -> Modifier.fillMaxWidth(naturalBaseWidthFraction)
                            caps.canAdjustWidth -> Modifier.fillMaxWidth(cardWidthFraction)
                            else -> Modifier
                        }
                    )
                    .testTag("widgetCard_${widgetId.name}"),
                contentAlignment = Alignment.Center
            ) {
                // v2.2.2: 各ウィジェットの中身。fillFrame = true のときは、カード背景を持つ
                //   ウィジェットが背景（Surface / Box.background）ごと残りの枠いっぱいに広がり、
                //   中身は歪めず中央揃えのまま描く。
                val widgetBody: @Composable (Boolean) -> Unit = { fillFrame ->
                when (widgetId) {
                    WidgetId.CLOCK -> {
                        // v2.1.1: 幅を自由に変えられるようになったので、幅が足りないときは
                        //   時刻・日付を自動で縮小して1行に収める（途中で折り返さない）。
                        val timeText = remember(minuteMillis, timeFormatter) {
                            timeFormatter.format(Date(minuteMillis))
                        }
                        val dateText = remember(minuteMillis, dateFormatter) {
                            dateFormatter.format(Date(minuteMillis))
                        }
                        val clockMeasurer = rememberTextMeasurer()
                        val clockDensity = LocalDensity.current
                        BoxWithConstraints(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            val availWidthPx = with(clockDensity) { maxWidth.toPx() }.coerceAtLeast(1f)
                            val measuredTimePx = remember(timeText, clockDensity) {
                                clockMeasurer.measure(
                                    AnnotatedString(timeText),
                                    TextStyle(
                                        fontSize = 86.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum",
                                        letterSpacing = (-2).sp
                                    )
                                ).size.width
                            }
                            val measuredDatePx = remember(dateText, clockDensity) {
                                clockMeasurer.measure(
                                    AnnotatedString(dateText),
                                    TextStyle(fontSize = 21.sp)
                                ).size.width
                            }
                            val ampmReservePx = if (!settings.use24HourFormat) {
                                with(clockDensity) { 42.dp.toPx() }
                            } else 0f
                            val widestPx = maxOf(measuredTimePx.toFloat() + ampmReservePx, measuredDatePx.toFloat())
                                .coerceAtLeast(1f)
                            // v2.1.13: 幅を広げず高さだけ大きくしたときの内容拡大（最大3.5倍）に合わせて
                            //   時刻を縮小できるよう、下限を 0.35 から 0.1 へ広げてはみ出しを防ぐ。
                            val clockFit = (availWidthPx / widestPx).coerceIn(0.1f, 1f)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.clipToBounds()
                            ) {
                                if (settings.showClock) {
                                    Row(verticalAlignment = Alignment.Bottom) {
                                        if (!settings.use24HourFormat) {
                                            Text(
                                                text = if (hourOfDay < 12) "AM" else "PM",
                                                color = secondaryColor,
                                                fontSize = (20f * clockFit).sp,
                                                fontWeight = FontWeight.Medium,
                                                modifier = Modifier.padding(end = 8.dp, bottom = 14.dp),
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                        Text(
                                            text = timeText,
                                            color = primaryColor,
                                            style = TextStyle(
                                                fontSize = (86f * clockFit).sp,
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum",
                                                letterSpacing = (-2).sp
                                            ),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                                if (settings.showDate) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = dateText,
                                        color = primaryColor.copy(alpha = baseAlpha * 0.9f),
                                        fontSize = (21f * clockFit).sp,
                                        fontWeight = FontWeight.Normal,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }

                    WidgetId.BATTERY -> {
                        val animatedProgress by animateFloatAsState(
                            targetValue = (battery.levelPercent / 100f).coerceIn(0f, 1f),
                            animationSpec = tween(durationMillis = 700.motionMillis()),
                            label = "batteryProgress"
                        )
                        // v2.0.2: 統合1枠（左に残量・右に充電情報）か、v1.x の配置（残量だけ）か。
                        if (combinedCharging) {
                            if (renderCombinedVisible) {
                                val plugLabel = if (battery.isBypassPower) {
                                    val method = battery.plugType.label.removeSuffix("充電")
                                    if (method.isNotBlank()) "ダイレクト給電 ($method)" else "ダイレクト給電"
                                } else {
                                    battery.plugType.label
                                }
                                CombinedChargingBox(
                                    levelPercent = battery.levelPercent,
                                    progress = animatedProgress,
                                    plugLabel = plugLabel,
                                    showPlugBolt = battery.plugType != ChargePlugType.NONE,
                                    cells = renderCombinedCells,
                                    containerColor = chargingContainerColor,
                                    titleColor = cardColors.title,
                                    secondaryColor = cardColors.secondary,
                                    accentColor = cardColors.accent,
                                    subtleColor = cardColors.subtle,
                                    barTrackColor = cardColors.barTrack,
                                    modifier = Modifier.fillMaxWidth(),
                                    compact = false,
                                    showBatteryPart = settings.showBattery,
                                    stretch = fillFrame
                                )
                            }
                        } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = "${battery.levelPercent}",
                                    color = primaryColor,
                                    style = TextStyle(
                                        fontSize = 94.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum",
                                        letterSpacing = (-2).sp
                                    ),
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = "%",
                                    color = primaryColor,
                                    fontSize = 44.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(start = 4.dp, bottom = 14.dp),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.76f)
                                    .height(18.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(barTrackColor)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(animatedProgress)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(accentColor)
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (battery.plugType != ChargePlugType.NONE) {
                                    Icon(
                                        imageVector = AppIcons.Bolt,
                                        contentDescription = null,
                                        tint = accentColor,
                                        modifier = Modifier.size(18.dp)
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
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                        }
                    }

                    WidgetId.CHARGING -> {
                        val cells = ChargingInfo.cells(settings, battery)
                        if (!combinedCharging && cells.isNotEmpty()) {
                            ChargingInfoBox(
                                cells = cells,
                                containerColor = chargingContainerColor,
                                titleColor = cardColors.title,
                                secondaryColor = cardColors.secondary,
                                accentColor = cardColors.accent,
                                subtleColor = cardColors.subtle,
                                modifier = Modifier.fillMaxWidth(),
                                compact = false,
                                columns = 3,
                                stretch = fillFrame
                            )
                        }
                    }

                    WidgetId.MUSIC -> {
                        if (settings.showMedia && media.isActive) {
                            val mediaAttribution = lyricsAttributionVisible &&
                                settings.lyricsAttributionPosition == LyricsAttributionPosition.MEDIA_TOP_RIGHT &&
                                lyricLines.isNotEmpty()
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                HorizontalDivider(
                                    modifier = Modifier.fillMaxWidth(0.92f),
                                    thickness = 1.dp,
                                    color = subtleColor
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                MediaSection(
                                    media = media,
                                    nowElapsedMs = { positionTickMs },
                                    showAlbumArt = settings.showAlbumArt,
                                    albumArtColorMode = settings.albumArtColorMode,
                                    showAttribution = mediaAttribution,
                                    attributionLabel = lyricAttributionLabel,
                                    attributionLinks = lyricAttributionLinks,
                                    onAttributionClick = safeAttributionClick,
                                    visualizer = visualizerMonitor,
                                    showVisualizer = settings.showAudioVisualizer,
                                    primaryColor = primaryColor,
                                    accentColor = accentColor,
                                    accentContainerColor = accentContainerColor,
                                    onAccentContainerColor = onAccentContainerColor,
                                    secondaryColor = secondaryColor,
                                    subtleColor = subtleColor,
                                    useMaterialYou = settings.useMaterialYou,
                                    baseAlpha = baseAlpha,
                                    onPreviousTrack = safePreviousTrack,
                                    onTogglePlayPause = safeTogglePlayPause,
                                    onNextTrack = safeNextTrack,
                                    onSeekTo = safeSeekTo,
                                    hapticEnabled = settings.hapticEnabled,
                                    hapticStrength = settings.hapticStrength,
                                    onAlbumArtClick = safeAlbumArtClick,
                                    jacketFlight = jacketFlight,
                                    albumArtAlpha = jacketAlpha,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        } else if (showSampleMedia) {
                            // v2.0.4: プレビューでは再生中でなくても、本番とまったく同じ寸法の
                            //   仮の音楽カードを出す（設定の文字サイズ・幅もそのまま反映される）。
                            //   v2.4.7: 出すのは編集中のプレビューだけ（疑似SS起動では出さない）。
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                HorizontalDivider(
                                    modifier = Modifier.fillMaxWidth(0.92f),
                                    thickness = 1.dp,
                                    color = subtleColor
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                MediaSection(
                                    media = PreviewDummyMedia,
                                    nowElapsedMs = { PreviewDummyMedia.positionMs },
                                    showAlbumArt = settings.showAlbumArt,
                                    albumArtColorMode = settings.albumArtColorMode,
                                    showAttribution = false,
                                    visualizer = visualizerMonitor,
                                    showVisualizer = settings.showAudioVisualizer,
                                    primaryColor = primaryColor,
                                    accentColor = accentColor,
                                    accentContainerColor = accentContainerColor,
                                    onAccentContainerColor = onAccentContainerColor,
                                    secondaryColor = secondaryColor,
                                    subtleColor = subtleColor,
                                    useMaterialYou = settings.useMaterialYou,
                                    baseAlpha = baseAlpha,
                                    onPreviousTrack = {},
                                    onTogglePlayPause = {},
                                    onNextTrack = {},
                                    onSeekTo = {},
                                    hapticEnabled = settings.hapticEnabled,
                                    hapticStrength = settings.hapticStrength,
                                    onAlbumArtClick = {},
                                    jacketFlight = null,
                                    albumArtAlpha = 1f,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    WidgetId.LYRICS -> {
                        if (settings.showLyrics && media.isActive) {
                            // v2.0.3: 歌詞も幅を調整できる（折り返し幅）。
                            AnimatedVisibility(
                                visible = lyricsLoading || LyricsReveal.isVisible(
                                    showLyrics = settings.showLyrics,
                                    hasReadyLyrics = lyricsContent is LyricsPanelContent.Lines,
                                    lines = lyricLines
                                ),
                                enter = expandVertically(
                                    animationSpec = tween(
                                        durationMillis = LyricsReveal.expandMillis(),
                                        easing = FastOutSlowInEasing
                                    ),
                                    expandFrom = Alignment.Top
                                ) + fadeIn(tween(LyricsReveal.fadeInMillis())),
                                exit = shrinkVertically(
                                    animationSpec = tween(
                                        durationMillis = LyricsReveal.shrinkMillis(),
                                        easing = FastOutSlowInEasing
                                    ),
                                    shrinkTowards = Alignment.Top
                                ) + fadeOut(tween(LyricsReveal.fadeOutMillis()))
                            ) {
                                var heldLyricsContent by remember {
                                    mutableStateOf<LyricsPanelContent>(LyricsPanelContent.None)
                                }
                                LaunchedEffect(lyricsContent) {
                                    if (lyricsContent != LyricsPanelContent.None) {
                                        heldLyricsContent = lyricsContent
                                    }
                                }
                                val shownLyricsContent = LyricsReveal.closingContent(
                                    live = lyricsContent,
                                    held = heldLyricsContent
                                )
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .animateContentSize(animationSpec = tween(320.motionMillis())),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    when (shownLyricsContent) {
                                        LyricsPanelContent.None -> Unit
                                        LyricsPanelContent.Loading -> LyricsLoadingRow(
                                            fontSize = settings.lyricsFontSize,
                                            color = Color.White.copy(alpha = baseAlpha * 0.42f),
                                            fontScalePercent = settings.mainLyricsScalePercent
                                        )
                                        is LyricsPanelContent.Lines -> LyricsPanel(
                                            lines = shownLyricsContent.lines,
                                            media = media,
                                            expanded = lyricsExpanded,
                                            timingOffsetMs = lyricsTimingOffsetMs,
                                            displayMode = settings.lyricsDisplayMode,
                                            fontSize = settings.lyricsFontSize,
                                            fontScalePercent = settings.mainLyricsScalePercent,
                                            alignment = settings.lyricsAlignment,
                                            boldCurrent = settings.lyricsBoldCurrent,
                                            showInterludeDots = settings.showInterludeDots,
                                            showAttribution = lyricsAttributionVisible,
                                            attributionLabel = lyricAttributionLabel,
                                            attributionLinks = lyricAttributionLinks,
                                            onAttributionClick = safeAttributionClick,
                                            attributionPosition = settings.lyricsAttributionPosition,
                                            musicVisible = frameParams.musicVisible,
                                            onToggle = safeToggleLyrics,
                                            onSeekTo = safeSeekTo,
                                            primaryColor = primaryColor,
                                            dimColor = Color.White.copy(alpha = baseAlpha * 0.42f),
                                            currentMaxLines = lyricCurrentMaxLines,
                                            neighborMaxLines = lyricNeighborMaxLines,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }
                        } else if (showSampleMedia) {
                            // v2.0.4: プレビューでは再生中でなくても、本番と同じ寸法・文字サイズの
                            //   仮の歌詞パネルを出す。
                            //   v2.4.7: 出すのは編集中のプレビューだけ（疑似SS起動では出さない）。
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Spacer(modifier = Modifier.height(8.dp))
                                LyricsPanel(
                                    lines = PreviewDummyLyrics,
                                    media = PreviewDummyMedia,
                                    expanded = lyricsExpanded,
                                    timingOffsetMs = 0,
                                    displayMode = settings.lyricsDisplayMode,
                                    fontSize = settings.lyricsFontSize,
                                    fontScalePercent = settings.mainLyricsScalePercent,
                                    alignment = settings.lyricsAlignment,
                                    boldCurrent = settings.lyricsBoldCurrent,
                                    showInterludeDots = false,
                                    showAttribution = false,
                                    onToggle = {},
                                    onSeekTo = {},
                                    primaryColor = primaryColor,
                                    dimColor = Color.White.copy(alpha = baseAlpha * 0.42f),
                                    currentMaxLines = lyricCurrentMaxLines,
                                    neighborMaxLines = lyricNeighborMaxLines,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    WidgetId.NEWS_CARDS -> {
                        if (newsSettings.enabled && newsSettings.cardsEnabled) {
                            // v2.3.10: スタックの基準サイズ計測（NATURAL）では、実際の記事や
                            //   「ニュースを取得中…」の表示ではなく、常に「見出し2行＋画像＋配信元・日時」の
                            //   仮カードで高さを測る（newsStackMeasurementArticles）。
                            //   - 起動直後の取得中に小さい枠で測ったまま固定され、記事が届いても
                            //     カードが潰れて下が切れる不具合（「プレビューだと大きいのに実際に
                            //     見ると下の方が削れて見えない」）の根本修正。
                            //   - 記事の切り替え（12秒ごと）や見出しの行数で枠の高さが変わらないようにする。
                            val newsArgs = newsCardsDisplayArgs(news, measuringStackBase = stackNatural)
                            NewsCardsWidget(
                                articles = newsArgs.articles,
                                settings = newsSettings,
                                isLoading = newsArgs.isLoading,
                                colors = newsColors,
                                onOpen = safeOpenNews,
                                onRefresh = safeRefreshNews,
                                modifier = Modifier.fillMaxWidth(),
                                compact = compactWidgets,
                                stretch = fillFrame,
                                titleMinLines = newsArgs.titleMinLines
                            )
                        }
                    }

                    WidgetId.NEWS_TICKER -> {
                        if (renderTickerVisible) {
                            // v2.0.3: テロップも幅を調整できる。
                            NewsTickerWidget(
                                articles = news.ticker,
                                colors = newsColors,
                                onOpen = safeOpenNews,
                                modifier = Modifier.fillMaxWidth(),
                                speedDpPerSec = newsSettings.safeTickerSpeed.toFloat(),
                                stretch = fillFrame
                            )
                        }
                    }

                    WidgetId.NOTIFICATION -> {
                        // v2.0.5: 通知カードも独立ウィジェット。実通知があればそれを、
                        //   編集モード中（layoutEditMode）で通知が無いときだけ本番と同じサイズの仮の通知カードを使う
                        //   （通常のプレビュー表示では実通知が無ければ通知カードを出さない。v2.0.6）。
                        val showDummy = layoutEditMode && notifications.isEmpty() && previewDummyNotification != null
                        NotificationCardSlot(
                            cards = if (showDummy) {
                                listOf(previewDummyNotification!!)
                            } else {
                                notifications
                            },
                            attachToMedia = false,
                            containerColor = cardContainerColor,
                            badgeColor = cardColors.badge,
                            onBadgeColor = cardColors.onBadge,
                            titleColor = cardColors.title,
                            bodyColor = cardColors.secondary,
                            dividerColor = cardColors.subtle,
                            hintBackgroundColor = if (cardColors.isLight) {
                                Color.White.copy(alpha = 0.65f)
                            } else {
                                Color.Black.copy(alpha = 0.55f)
                            },
                            iconColorMode = settings.notificationIconColorMode,
                            // v2.1.21: 編集モード中は通知のタップ／ダブルタップ／左右スワイプも無効化する。
                            // v2.1.22: プレビューのカードタップ遷移中（onWidgetTap != null）も同様に無効化する。
                            onDismiss = if (showDummy || editModeActionsBlocked) ({}) else onDismissNotification,
                            onOpen = if (showDummy || editModeActionsBlocked) ({}) else onOpenNotification,
                            onHold = if (showDummy || editModeActionsBlocked) ({}) else onHoldNotification,
                            heldCount = if (showDummy) 0 else heldNotifications.size,
                            viewportMaxHeight = notificationViewportMax,
                            // v2.0.8: 自由配置キャンバスでは、外で持っているスクロール状態を使う
                            //   （編集モード中の縦スワイプでもスクロールできるように）。
                            scrollState = notificationScrollState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (fillFrame) Modifier.fillMaxHeight() else Modifier),
                            stretch = fillFrame
                        )
                    }

                    else -> Unit
                }
                }
                when (stackMode) {
                    StackPageFillMode.FILL -> {
                        // v2.2.2: スタック内のカード。確定した枠（固定制約）いっぱいに
                        //   背景ごと広げ、中身は歪めず中央揃え。
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight()
                                .padding(horizontal = framePadding, vertical = framePadding * 0.75f),
                            contentAlignment = Alignment.Center
                        ) {
                            widgetBody(true)
                        }
                    }
                    StackPageFillMode.NATURAL -> {
                        // v2.2.3: スタックの枠サイズを決める自然サイズ計測パス。
                        //   v2.2.2 の高さ上限なし計測と同じく高さ設定（WidgetHeightScale）は使わず、
                        //   中身の自然な高さで測る。上限付きの制約で fillMaxHeight / stretch が
                        //   枠いっぱいに膨らまないよう stretch=false で描く。
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = framePadding, vertical = framePadding * 0.75f),
                            contentAlignment = Alignment.Center
                        ) {
                            widgetBody(false)
                        }
                    }
                    StackPageFillMode.NONE -> {
                        // v2.4.5: 単体カードでも、高さの枠が中身の自然な高さより高くなったら
                        //   カード背景（Surface / Box.background）を枠いっぱいに広げる。
                        //   以前は WidgetHeightScale が枠だけを高くし、中身のカードは自然な高さの
                        //   まま（取り残された状態）だった。中身の文字・アイコンは伸ばさず枠の中で
                        //   中央寄せにする（拡大はカードサイズ・文字サイズで行う = v2.4.4 のまま）。
                        val frameHeightScale = singleCardFrameHeightScale(
                            heightScaleForWidget,
                            linkScaleForWidget
                        )
                        val fillCardFrame = singleCardFrameIsTallerThanContent(frameHeightScale)
                        WidgetHeightScale(
                            heightScale = frameHeightScale,
                            modifier = Modifier.fillMaxWidth(),
                            fillFrame = fillCardFrame
                        ) {
                        // v2.1.12: 自由配置キャンバスでは枠の縁に少し内側余白を取る（中身が枠線や
                        //   リサイズハンドルにぎりぎりまでくっつかないように）。余白もスケールに連動する。
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(if (fillCardFrame) Modifier.fillMaxHeight() else Modifier)
                                .padding(horizontal = framePadding, vertical = framePadding * 0.75f),
                            contentAlignment = Alignment.Center
                        ) {
                            widgetBody(fillCardFrame)
                        }
                        }
                    }
                }
                // v2.1.22: プレビューのカードタップ（設定への移動）は、カード本体の前面に
                //   重ねた層で受け止める。親に clickable を付けると、カード内部の clickable
                //   （ニュース・再生操作・通知タップ等）がタップを先取りして onTap が動かない。
                //   この枠は実際にカードを描画している範囲そのものなので、左右の余白では開かない。
                if (onTap != null) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .testTag("widgetCardTapLayer_${widgetId.name}")
                            .clickable(
                                interactionSource = cardTapInteraction,
                                indication = null
                            ) { onTap() }
                    )
                }
            }
        }
}

/**
 * v2.1.22: 通常レイアウト下の通知カード（独立ウィジェット NOTIFICATION）。
 * もとは [ScreensaverScreen] 内の renderNotifications ラムダだったものをこのファイルへ切り出した
 * （挙動・描画は同じ）。プレビューのカードタップは前面の重ね層で受け止める。
 */
@Composable
internal fun ScreensaverNotificationCard(
    notifWidget: EffectiveWidget?,
    attachToMedia: Boolean,
    viewport: Dp,
    notifications: List<NotificationCard>,
    heldNotifications: List<NotificationCard>,
    previewDummyNotification: NotificationCard?,
    customPreset: Boolean,
    layoutEditMode: Boolean,
    editModeActionsBlocked: Boolean,
    onWidgetTap: ((WidgetId) -> Unit)?,
    containerColor: Color,
    cardColors: CardSurfaceColors,
    iconColorMode: NotificationIconColorMode,
    onDismissNotification: (Long?) -> Unit,
    onOpenNotification: (NotificationCard) -> Unit,
    onHoldNotification: (Long) -> Unit
) {
    if (notifWidget == null || !notifWidget.visible) return
    val notifCfg = notifWidget.config
                                val notifCaps = WidgetRegistry.capabilities(WidgetId.NOTIFICATION)
                                val widthFraction = if (notifCaps.canAdjustWidth) notifCfg.widthFraction else 1f
                                // v2.1.6: 通知カードも幅・高さに連動して中の文字・アイコン・余白を拡大縮小する。
                                val notifWidthRatio = if (notifCaps.canAdjustWidth) {
                                    (notifCfg.widthPercent / (if (customPreset) {
                                        LayoutConfig.defaultWidthFor(WidgetId.NOTIFICATION, landscape = false)
                                    } else {
                                        WidgetConfig.DEFAULT_WIDTH
                                    })).coerceIn(0.1f, 4f)
                                } else 1f
                                val notifHeightRatio = if (notifCaps.canAdjustHeight) notifCfg.heightScale else 1f
                                val notifLinkBase = WidgetConfig.contentLinkScale(notifWidthRatio, notifHeightRatio)
                                // v2.1.13: 幅が基準未満のときに高さだけで内容が過剰に拡大されないよう幅の比で頭打ちにする。
                                val notifLink = if (notifWidthRatio < 1f) {
                                    minOf(notifLinkBase, notifWidthRatio.coerceAtLeast(0.15f))
                                } else {
                                    notifLinkBase
                                }
                                // v2.0.6: 仮の通知カードは編集モード中（layoutEditMode）で通知が無いときだけ出す。
                                val showDummy = layoutEditMode && notifications.isEmpty() && previewDummyNotification != null
                                // v2.2.4: スタックの確定枠（FILL）では幅設定で絞らず枠いっぱいに広げ、
                                //   高さの WidgetHeightScale も使わずに通知カードを枠いっぱいへ。
                                val notifStackFill = LocalStackPageFill.current == StackPageFillMode.FILL
                                WidgetRenderScale(
                                    cardScale = ((if (notifCaps.canAdjustCardScale) notifCfg.cardScale else 1f) * notifLink)
                                        .coerceIn(0.15f, 4f),
                                    fontScale = if (notifCaps.canAdjustFontScale) notifCfg.fontScale else 1f
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clipToBounds()
                                            .then(
                                                if (notifStackFill) {
                                                    Modifier.fillMaxWidth().fillMaxHeight()
                                                } else {
                                                    Modifier.fillMaxWidth(
                                                        if (notifCaps.canAdjustWidth) widthFraction.coerceIn(0.15f, 1f) else 1f
                                                    )
                                                }
                                            )
                                            .alpha(notifCfg.opacity.coerceIn(0.2f, 1f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val notificationSlot: @Composable () -> Unit = {
                                        NotificationCardSlot(
                                            cards = if (showDummy) listOf(previewDummyNotification!!) else notifications,
                                            attachToMedia = attachToMedia,
                                            containerColor = containerColor,
                                            badgeColor = cardColors.badge,
                                            onBadgeColor = cardColors.onBadge,
                                            titleColor = cardColors.title,
                                            bodyColor = cardColors.secondary,
                                            dividerColor = cardColors.subtle,
                                            hintBackgroundColor = if (cardColors.isLight) {
                                                Color.White.copy(alpha = 0.65f)
                                            } else {
                                                Color.Black.copy(alpha = 0.55f)
                                            },
                                            iconColorMode = iconColorMode,
                                            // v2.1.22: プレビューのカードタップ遷移中も通知のタップ／ダブルタップ／左右スワイプを無効化。
                                            onDismiss = if (showDummy || editModeActionsBlocked) ({}) else onDismissNotification,
                                            onOpen = if (showDummy || editModeActionsBlocked) ({}) else onOpenNotification,
                                            onHold = if (showDummy || editModeActionsBlocked) ({}) else onHoldNotification,
                                            heldCount = if (showDummy) 0 else heldNotifications.size,
                                            viewportMaxHeight = viewport,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        }
                                        if (notifStackFill) {
                                            notificationSlot()
                                        } else {
                                            WidgetHeightScale(
                                                heightScale = linkedHeightFrameScale(notifHeightRatio, notifLink),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                notificationSlot()
                                            }
                                        }
                                        // v2.1.22: インライン／閲覧プレビューでは通知カードのタップで通知設定へ。
                                        //   カード本体の前面に重ねた層で受け止め、内部のスワイプ／タップを発火させない。
                                        if (onWidgetTap != null && !layoutEditMode) {
                                            Box(
                                                modifier = Modifier
                                                    .matchParentSize()
                                                    .testTag("notificationPreviewTapLayer")
                                                    .clickable(
                                                        interactionSource = remember { MutableInteractionSource() },
                                                        indication = null
                                                    ) { onWidgetTap(WidgetId.NOTIFICATION) }
                                            )
                                        }
                                    }
                                }
}
