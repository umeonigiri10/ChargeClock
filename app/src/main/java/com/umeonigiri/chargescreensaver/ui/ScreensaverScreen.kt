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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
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
import com.umeonigiri.chargescreensaver.data.LayoutEditGuideStore
import com.umeonigiri.chargescreensaver.data.StackMergeTarget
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

@Composable
fun ScreensaverScreen(
    initialSettings: AppSettings,
    battery: BatteryState,
    media: MediaInfoState,
    notifications: List<NotificationCard>,
    isPreview: Boolean,
    /** 画面が表に出ているか。バックグラウンドでは音声解析（マイク）を止める。v1.4.9 */
    screenVisible: Boolean = true,
    onPreviousTrack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onDismissNotification: (Long?) -> Unit,
    onClose: () -> Unit,
    /** 右スワイプで保留中の通知（件数の表示用）。v1.4.0 */
    heldNotifications: List<NotificationCard> = emptyList(),
    /** ダブルタップで通知を開く。v1.4.0 */
    onOpenNotification: (NotificationCard) -> Unit = {},
    /** 右スワイプで保留する。v1.4.0 */
    onHoldNotification: (Long) -> Unit = {},
    /** 画面のどこかを触った（保留の戻し時刻を先送りする）。v1.4.0 */
    onUserInteraction: () -> Unit = {},
    /** 保留カードを戻す時刻かどうかを定期確認する。v1.4.0 */
    onNotificationTick: () -> Unit = {},
    /** 同じアプリの通知を 1 枚にまとめる時刻かどうかを定期確認する。v1.4.7 */
    onNotificationConsolidate: () -> Unit = {},
    /** 曲ごとの歌詞タイミング調整（[TrackTiming.key] → ミリ秒）。v1.6.11 */
    trackTimingOffsets: Map<String, Int> = emptyMap(),
    /** プレーヤーモードから、その曲の歌詞タイミングを保存する。v1.7.0 */
    onSetTrackTimingOffset: ((Int) -> Unit)? = null,
    /** プレーヤーモードから、その曲の個別調整を消して共通の値に戻す。v1.7.0 */
    onClearTrackTimingOffset: (() -> Unit)? = null,
    /** v2.0.0: RSS ニュースの状態（描画だけに使う。取得は NewsRepository 側）。 */
    news: NewsUiState = NewsUiState(),
    /** v2.0.0: ニュースの更新ボタン。 */
    onRefreshNews: () -> Unit = {},
    /** v2.0.0: 記事をブラウザで開く。 */
    onOpenNewsArticle: (NewsArticle) -> Unit = {},
    /**
     * v2.1.0: プレビュー上のドラッグ配置編集などの保存先。
     * 編集対象のレイアウト ID と配置の変更関数を受け取り、呼び出し側（LayoutRepository）で保存する。
     * null のときはドラッグ編集を行わない（本番の DreamService など）。
     */
    onUpdateLayout: ((layoutId: String, transform: (LayoutConfig) -> LayoutConfig) -> Unit)? = null,
    /** v2.0.1: プレビューを配置編集モードで開く要求（設定画面のボタンから）。 */
    startLayoutEdit: Boolean = false,
    /** v2.0.1: 上記の要求を受け取った通知。 */
    onStartLayoutEditConsumed: () -> Unit = {},
    /**
     * v2.4.5: レイアウト一覧の「ドラッグ配置編集」など、編集専用の入口から開いたか。
     * false のときは表示専用のプレビューとして扱い、鉛筆ボタン・ドラッグ枠・リサイズハンドル・
     * 編集バーを出さず、レイアウトを変更しない（依頼「プレビューから入ったら配置編集には
     * ならないようにしてほしい」）。
     */
    allowDragEditEntry: Boolean = true,
    /**
     * v2.4.7: 仮の音楽カード・仮の歌詞（プレビュー用のサンプル）を表示するか。
     * 編集中のプレビュー（設定画面のインライン・全画面、レイアウト一覧のプレビュー、ドラッグ配置編集）では true。
     * 設定の「疑似スクリーンセーバーを起動」から開いた画面と本番では false
     * （再生中なら本物の曲情報・歌詞を表示し、再生していなければ非表示）。
     * 編集許可（[allowDragEditEntry]）とは別の概念として管理する。
     * 既定値の isPreview は、入口を明示しない既存呼び出し（テスト等）の互換のため。
     */
    showSampleMedia: Boolean = isPreview,
    /** v2.1.0: 共通レイアウトライブラリ（本番・疑似で共有）。 */
    layoutLibrary: LayoutLibrary = LayoutLibrary(),
    /** v2.1.0: この画面が従うプロファイルの時間帯プラン（本番 Dream = 本番用、プレビュー = 疑似用）。 */
    layoutPlan: ProfileLayoutPlan = ProfileLayoutPlan(),
    /** v2.1.0: 未保存の編集ドラフトや特定レイアウトを固定表示する（時間帯切り替えを止める）。 */
    previewLayoutOverride: LayoutDefinition? = null,
    /**
     * v2.1.1: 編集モード上部の「＋」から、非表示のパーツをキャンバスへ追加（表示 ON）する。
     * 配置（WidgetConfig）だけでなく、レイアウトの表示設定（LayoutVisibility）も一緒に有効にする。
     */
    onAddLayoutWidget: ((layoutId: String, id: WidgetId, landscape: Boolean) -> Unit)? = null,
    /**
     * v2.1.13: 非編集モードのプレビューでカードをタップしたときの通知（インラインからの設定移動用）。
     */
    onWidgetTap: ((WidgetId) -> Unit)? = null,
    /**
     * v2.1.13: インラインプレビューのカード以外の余白をタップしたとき（全画面プレビューを開く）。
     * null なら従来どおり操作ボタンの表示切替。
     */
    onPreviewBackgroundTap: (() -> Unit)? = null,
    /**
     * v2.1.13: 編集モードのカード設定シートから、レイアウト編集画面の詳細設定を開く要求。
     */
    onOpenWidgetSettings: ((layoutId: String, widgetId: WidgetId) -> Unit)? = null,
    /** v2.1.4: プレビューを開いた直後から上部の操作ボタンを出しておく（レイアウトのプレビュー用）。 */
    startWithOverlayControls: Boolean = false
) {
    val context = LocalContext.current
    // v2.0.4: プレビュー時は、通知が届いていなくても本番と同じサイズの仮の通知カードを出す
    //   （実際に端末へ入っているアプリのアイコン・タイトル・本文入り）。
    val previewDummyNotification: NotificationCard? = remember(context, isPreview) {
        if (isPreview) {
            runCatching { buildPreviewDummyNotificationCard(context) }.getOrNull()
        } else {
            null
        }
    }

    // 時計・日付用：1分ごとにだけ更新する（画面全体を毎秒再コンポーズしない）
    var minuteMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    // 再生バー用：再生中だけ1秒刻みで進める
    var positionTickMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var shiftStep by remember { mutableIntStateOf(0) }
    // v2.1.4: レイアウトのプレビューでは、開いた直後から鉛筆・×などの操作ボタンを表示する。
    var showOverlayControls by rememberSaveable { mutableStateOf(startWithOverlayControls) }
    // v2.0.1: ウィジェットのドラッグ配置を編集するモード（プレビューの Custom＋自由配置のとき有効）
    var layoutEditMode by rememberSaveable { mutableStateOf(false) }
    // v2.5.10: プレビュー画面の鉛筆ボタン（「配置を編集」）から編集を始めたか。
    //   開いた直後は false（閲覧のみ）で、タップしたときだけ true にしてドラッグ配置編集モードへ入る。
    var previewPencilEditRequested by rememberSaveable { mutableStateOf(false) }
    // v2.0.5: 編集モード上部の案内カード（「レイアウト編集：タップで選択…」）を「×」で閉じたか。
    // v2.1.17: 初回のみ（または「次回から表示しない」を選ぶまで）表示する。
    //   「×」では確認ポップアップを出し、「次回から表示しない」なら prefs に保存する。
    var layoutEditGuideDismissed by rememberSaveable { mutableStateOf(false) }
    var layoutEditGuideNeverShow by remember {
        mutableStateOf(LayoutEditGuideStore.isNeverShow(context))
    }
    var layoutEditGuideForceShow by remember { mutableStateOf(false) }
    var layoutEditGuideDialogOpen by remember { mutableStateOf(false) }
    LaunchedEffect(layoutEditMode) {
        if (!layoutEditMode) layoutEditGuideDialogOpen = false
    }
    // v2.1.1: 編集中に上部の「＋」から非表示パーツを追加するダイアログを開いているか。
    var addWidgetDialogOpen by remember { mutableStateOf(false) }
    LaunchedEffect(layoutEditMode) {
        if (!layoutEditMode) addWidgetDialogOpen = false
    }
    // v2.0.3: 他のプリセットからワンタップで Custom 編集へ引き継ぐときの保留フラグ
    var pendingLayoutEdit by rememberSaveable { mutableStateOf(false) }
    // v2.0.3: 1手戻す（Undo）用の直前スナップショット
    var layoutUndoSnapshot by remember { mutableStateOf<LayoutConfig?>(null) }
    // v2.1.0: 編集中のレイアウト ID（編集モード中は時間帯切替を止めて、このレイアウトを表示し続ける）
    var editingLayoutId by rememberSaveable { mutableStateOf<String?>(null) }

    // v2.1.0: 共通レイアウトライブラリとプロファイルの時間帯プランから、いま表示する
    //   レイアウトを解決する（本番 Dream = 本番用プラン、プレビュー = 疑似用プラン）。
    //   - 編集モード中・編集対象を開いた直後（scheduleSuspended）は、そのプロファイルの
    //     デフォルトレイアウトを表示する（時間帯による自動切替を一時停止）。
    //   - previewLayoutOverride（編集画面の未保存ドラフトやドラッグ編集対象）があれば固定表示。
    //   - 時刻は minuteMillis の1分更新に合わせて判定し直すので、スクリーンセーバー起動中でも
    //     時間帯をまたいだ時点で自動的に次のレイアウトへ切り替わる。
    val layoutEditAvailable = LayoutEditEntryPolicy.allowsDragEditing(
        isPreview = isPreview,
        hasUpdateLayout = onUpdateLayout != null,
        dragEditEntry = allowDragEditEntry,
        previewPencilEntry = previewPencilEditRequested
    )
    val minuteCalendarNow = remember(minuteMillis) {
        Calendar.getInstance().apply { timeInMillis = minuteMillis }
    }
    val minuteOfDayNow = minuteCalendarNow.get(Calendar.HOUR_OF_DAY) * 60 + minuteCalendarNow.get(Calendar.MINUTE)
    // 編集モード中は、時間帯による自動切替を止めて編集中のレイアウトを表示し続ける。
    // （pendingLayoutEdit 中は通常どおり解決し、プリセットからの変換後に新しい保存済みレイアウトへ切り替わる）
    val editingDefinition = if (layoutEditMode) editingLayoutId?.let { id -> layoutLibrary.find(id) } else null
    val activeResolution: LayoutResolution = remember(
        previewLayoutOverride,
        layoutLibrary,
        layoutPlan,
        minuteOfDayNow,
        layoutEditMode,
        editingDefinition
    ) {
        when {
            previewLayoutOverride != null -> LayoutResolution(
                definition = previewLayoutOverride,
                band = null,
                scheduled = false,
                usedDefault = false
            )
            editingDefinition != null -> LayoutResolution(
                definition = editingDefinition,
                band = null,
                scheduled = false,
                usedDefault = false
            )
            else -> LayoutResolver.resolveWithRule(layoutLibrary, layoutPlan, minuteOfDayNow)
        }
    }
    val activeDefinition = activeResolution.definition
    // v2.1.0: 描画用に、レイアウト別の表示設定を共通 AppSettings へ重ねる（保存はしない）。
    // v2.5.24: 縦画面と横画面で別々の設定を持てるようにした。端末が横長で、縦画面用の
    //   「横向きを許可」が ON のときは、横画面用の設定（向き別の上書きがあればそれ、無ければ
    //   共有設定）を重ね、それ以外は縦画面用の設定を使う。
    val landscapeDisplay = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val portraitResolvedSettings = remember(initialSettings, activeDefinition) {
        initialSettings.withLayoutVisibility(activeDefinition, landscape = false)
    }
    val useLandscapeSettings = landscapeDisplay && portraitResolvedSettings.allowLandscape
    val settings = remember(portraitResolvedSettings, initialSettings, activeDefinition, useLandscapeSettings) {
        if (useLandscapeSettings) {
            initialSettings.withLayoutVisibility(activeDefinition, landscape = true)
        } else {
            portraitResolvedSettings
        }
    }
    val layout = remember(activeDefinition) { activeDefinition.standaloneConfig() }
    // 横向き2列レイアウトなど、layout を直接参照する子にも同じ設定を渡す。
    val displaySettings = settings
    // v2.5.10: プレビュー画面（一覧の「プレビュー」・編集画面の「全画面でプレビュー」）でも、
    //   保存先が配線された保存済みレイアウトなら鉛筆ボタン（「配置を編集」）を出し、
    //   タップでその場からドラッグ配置編集モードへ入れるようにした。
    //   開いた直後は閲覧のみ（押すまで編集モードには入らない）。本番 Dream（isPreview=false）・
    //   保存先なし・組み込みプリセットやマイプリセット・時間帯の自動切替表示では出ない。
    val layoutConfigEditable = layout.preset == LayoutPreset.CUSTOM &&
        layout.freePlacement &&
        activeDefinition.kind == LayoutEntryKind.SAVED &&
        !activeDefinition.isUserPreset
    val previewEditPencilVisible = LayoutEditEntryPolicy.showsPreviewEditPencil(
        isPreview = isPreview,
        hasUpdateLayout = onUpdateLayout != null,
        editableLayout = activeDefinition.kind == LayoutEntryKind.SAVED &&
            !activeDefinition.isUserPreset &&
            !activeResolution.scheduled
    )
    // v2.1.4: ユーザー追加プリセット（マイプリセット）は配置固定なのでドラッグ編集しない。
    val canEditLayout = layoutEditAvailable && layoutConfigEditable
    // v2.1.0: ドラッグ配置編集などの変更は、いま表示しているレイアウトの ID と一緒に保存先へ渡す。
    val updateLayout: (((LayoutConfig) -> LayoutConfig) -> Unit)? = if (onUpdateLayout != null) {
        { transform -> onUpdateLayout.invoke(activeDefinition.id, transform) }
    } else null
    // v1.6.0: 提供元の優先順位・ON/OFFが変わったときも取り直す。
    val lyricsController = remember(context) { LyricsController(context) }
    DisposableEffect(lyricsController) {
        onDispose { lyricsController.close() }
    }
    val activeLyricsProviders = settings.activeLyricsProviders()
    LaunchedEffect(
        settings.showLyrics,
        media.isActive,
        media.title,
        media.artist,
        media.durationMs,
        media.mediaId,
        activeLyricsProviders
    ) {
        lyricsController.bind(
            enabled = settings.showLyrics,
            isActive = media.isActive,
            title = media.title,
            artist = media.artist,
            durationMs = media.durationMs,
            providers = activeLyricsProviders,
            mediaId = media.mediaId
        )
    }
    val lyricsState by lyricsController.state.collectAsState()

    // v1.4.9: 再生中の音楽に合わせて動くオーディオビジュアライザー（シークバーの右）。
    //   再生中・設定ON・RECORD_AUDIO 許可の3つがそろったときだけ Visualizer を有効にし、
    //   停止・設定OFF・画面破棄（DisposableEffect）では必ず無効化して解放する。
    val visualizerMonitor = remember(context) { AudioVisualizerMonitor(context) }
    DisposableEffect(visualizerMonitor) {
        onDispose { visualizerMonitor.close() }
    }
    LaunchedEffect(media.isActive, media.isPlaying, settings.showAudioVisualizer, settings.ambientAudioReactive, screenVisible) {
        val run = screenVisible && VisualizerActivation.shouldRun(
            // v1.8.1: バーを出していなくても「音に合わせて動かす」設定がONなら解析する
            //   （アンビエントを音で動かすために帯域が要る）。
            settingEnabled = settings.showAudioVisualizer || settings.ambientAudioReactive,
            isPlaying = media.isActive && media.isPlaying,
            hasPermission = AudioVisualizerPermission.hasPermission(context)
        )
        // Visualizer の生成・有効化は端末によって少し重いので、画面側スレッドを止めない。
        withContext(Dispatchers.Default) { visualizerMonitor.setActive(run) }
        if (!run) return@LaunchedEffect

        // v1.4.10: 他のアプリ（画面の上に波形を出すアプリなど）が音声解析を使っていると
        //   最初の取得に失敗したり、途中でデータが途絶えることがある。設定画面から戻ったときは
        //   screenVisible が変わってこの LaunchedEffect ごとやり直すので、その場でも取り直す。
        //   ここでは再生中・画面が表にあるあいだ、3秒ごとに様子を見て、取れていなければ
        //   10秒おきに取り直す（動かないときに偽のアニメーションでごまかすことはしない）。
        var lastAttemptMs = SystemClock.elapsedRealtime()
        while (true) {
            delay(VISUALIZER_WATCH_TICK_MS)
            val now = SystemClock.elapsedRealtime()
            withContext(Dispatchers.Default) {
                if (visualizerMonitor.status.value == AudioVisualizerStatus.ACTIVE) {
                    // 有効化できたのに FFT が届かない（横取り・出力の切替など）場合
                    if (visualizerMonitor.hasStalledFrames(now)) {
                        visualizerMonitor.reportStalledFrames()
                    }
                } else if (now - lastAttemptMs >= VISUALIZER_RETRY_INTERVAL_MS) {
                    lastAttemptMs = now
                    visualizerMonitor.setActive(true)
                }
            }
        }
    }
    // v1.8.1: 音楽に合わせて動くアンビエント。
    //   ビジュアライザーの帯域を、表示のフレームに合わせて滑らかに追いかける（無音なら静止）。
    val visualizerLevels = visualizerMonitor.levels.collectAsState()
    // v2.3.3: 曲切替直後にジャケットだけが遅れて届くあいだの一瞬の null で、テーマ・カード・
    //   アンビエントの色が「ジャケット無し」の色へ動き出さないよう、色の計算には
    //   取得待ちのあいだ直前のジャケットを使い続ける。
    val colorSourceAlbumArt = rememberColorSourceAlbumArt(
        media.albumArt,
        media.albumArtPending,
        media.isActive
    )
    // v2.5.8: 曲切替の一瞬の isActive=false でアンビエントを消して暗転させないよう、
    //   少しのあいだ「再生中」を保つ。
    val ambientMediaActive = rememberAmbientMediaActive(media.isActive)
    val mainAmbientVisible = AlbumAmbient.shouldShow(
        showMainAmbient = settings.showMainAmbient,
        mediaActive = ambientMediaActive,
        hasAlbumArt = colorSourceAlbumArt != null
    )
    val ambientPulse = rememberAmbientPulse(
        levels = visualizerLevels,
        active = AlbumAmbient.shouldPulse(
            audioReactive = settings.ambientAudioReactive,
            mediaPlaying = media.isActive && media.isPlaying,
            visible = true
        ),
        enabled = settings.ambientAudioReactive
    )
    // v1.4.6: 表示モードの初期状態。「常に前後」は展開、「1行だけ」は畳んだ状態で始める。
    // v1.9.2: 画面を回しても（Activity の作り直し）開いていた／閉じていた状態を保つ。
    var lyricsExpanded by rememberSaveable(settings.lyricsDisplayMode) {
        mutableStateOf(LyricsSlots.layoutExpanded(settings.lyricsDisplayMode, userExpanded = true))
    }
    // v1.6.0: 表示している歌詞の提供元（クレジットを正しく出すため）。
    // v1.6.8: フェードアウト中に見せる「直前の行」は画面（パネル）側が覚えるようにした。
    var lastLyricProvider by remember { mutableStateOf(LyricsProvider.LRCLIB) }
    val readyLyrics = lyricsState as? LyricsUiState.Ready
    LaunchedEffect(readyLyrics) {
        val synced = readyLyrics?.song?.synced
        if (!synced.isNullOrEmpty()) {
            lastLyricProvider = readyLyrics.song.provider
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            val now = System.currentTimeMillis()
            minuteMillis = now
            // 次の分の頭まで待つ（1秒ごとに起こさない）
            delay((60_000L - now % 60_000L).coerceAtLeast(100L))
        }
    }

    LaunchedEffect(media.isActive, media.isPlaying) {
        positionTickMs = SystemClock.elapsedRealtime()
        if (!media.isActive || !media.isPlaying) return@LaunchedEffect
        while (true) {
            delay(1_000L)
            positionTickMs = SystemClock.elapsedRealtime()
        }
    }

    // メディアセッションの保険ポーリング（実際の再取得は MediaSessionHolder 側で4秒に1回まで）
    LaunchedEffect(Unit) {
        while (true) {
            MediaSessionHolder.poll(context)
            delay(5_000L)
        }
    }

    // ピクセルシフトタイマー
    LaunchedEffect(settings.burnInProtectionEnabled, settings.pixelShiftIntervalSec) {
        if (!settings.burnInProtectionEnabled) {
            shiftStep = 0
            return@LaunchedEffect
        }
        while (true) {
            delay(settings.pixelShiftIntervalSec * 1000L)
            shiftStep = (shiftStep + 1) % ShiftPattern.size
        }
    }

    // タップ時コントロール自動非表示（編集モード中は出したままにする）
    LaunchedEffect(showOverlayControls, layoutEditMode) {
        if (showOverlayControls && !layoutEditMode) {
            delay(2500L)
            showOverlayControls = false
        }
    }

    // v1.4.0: 右スワイプで保留した通知を、無操作が続いたら表に戻すための定期確認。
    val currentNotificationTick by rememberUpdatedState(onNotificationTick)
    // v1.4.7: 届いてしばらく経った同じアプリの通知を 1 枚にまとめるための定期確認。
    val currentNotificationConsolidate by rememberUpdatedState(onNotificationConsolidate)
    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000L)
            currentNotificationTick()
            currentNotificationConsolidate()
        }
    }

    // v1.4.0: 画面のどこに触っても「操作した」とみなし、保留の戻しを先送りする。
    // Initial パスで見るだけで消費はしないので、カードのスワイプやスクロールはそのまま動く。
    val currentUserInteraction by rememberUpdatedState(onUserInteraction)

    // v1.4.0: 通知欄のスクロール領域の高さ。画面の高さに対する割合で、下の時計などを潰さない。
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val baseNotificationViewport = (screenHeightDp * 0.32f).dp.coerceAtLeast(120.dp)
    // v2.0.8: 自由配置キャンバス上の通知カードは、編集モード中も縦スワイプでスクロールできるよう、
    //   通知リストのスクロール状態をここで持って FreeWidgetCanvas の操作層（onEditScroll）に渡す。
    val portraitNotificationScroll = rememberScrollState()
    val landscapeNotificationScroll = rememberScrollState()
    // v2.0.10: 通知リストのスクロール領域が伸びてもよい「実際に見えている下端」（ルート座標の px）。
    //   通常画面の余白込みのコンテンツ領域を実測し、下の周囲に渡す（LocalNotificationBottomLimitPx）。
    var notificationBottomLimitPx by remember { mutableFloatStateOf(Float.MAX_VALUE) }

    // 通知カードは自動では消さない（自分でタップして閉じるまで表示）。
    // 焼き付きはピクセルシフトと合わせて防ぐ。

    val (targetDx, targetDy) = if (settings.burnInProtectionEnabled) {
        ShiftPattern[shiftStep]
    } else {
        0 to 0
    }
    val offsetX by animateDpAsState(
        targetValue = targetDx.dp,
        animationSpec = tween(durationMillis = 1200.motionMillis()),
        label = "pixelShiftX"
    )
    val offsetY by animateDpAsState(
        targetValue = targetDy.dp,
        animationSpec = tween(durationMillis = 1200.motionMillis()),
        label = "pixelShiftY"
    )

    val timeFormatter = remember(settings.use24HourFormat) {
        SimpleDateFormat(if (settings.use24HourFormat) "HH:mm" else "h:mm", Locale.JAPAN)
    }
    val dateFormatter = remember { SimpleDateFormat("M月d日 (E)", Locale.JAPAN) }

    val calendar = remember(minuteMillis) {
        Calendar.getInstance().apply { timeInMillis = minuteMillis }
    }
    val hourOfDay = calendar.get(Calendar.HOUR_OF_DAY)
    val isNight = settings.nightDimmingEnabled && (hourOfDay >= 22 || hourOfDay < 6)

    val baseAlpha = when {
        settings.powerSavingMode && isNight -> 0.58f
        settings.powerSavingMode -> 0.72f
        isNight -> 0.78f
        else -> 1.0f
    }
    val colorScheme = MaterialTheme.colorScheme
    val primaryColor = Color.White.copy(alpha = baseAlpha)
    val accentColor = if (settings.useMaterialYou) {
        colorScheme.primary.copy(alpha = baseAlpha)
    } else {
        primaryColor
    }
    val accentContainerColor = if (settings.useMaterialYou) {
        colorScheme.primaryContainer.copy(alpha = baseAlpha)
    } else {
        Color.White.copy(alpha = baseAlpha * 0.14f)
    }
    val onAccentContainerColor = if (settings.useMaterialYou) {
        colorScheme.onPrimaryContainer.copy(alpha = baseAlpha)
    } else {
        primaryColor
    }
    val secondaryColor = if (settings.useMaterialYou) {
        colorScheme.onSurfaceVariant.copy(alpha = baseAlpha)
    } else {
        Color.White.copy(alpha = baseAlpha * 0.72f)
    }
    val subtleColor = if (settings.useMaterialYou) {
        colorScheme.outlineVariant.copy(alpha = baseAlpha * 0.6f)
    } else {
        Color.White.copy(alpha = baseAlpha * 0.25f)
    }
    val barTrackColor = if (settings.useMaterialYou) {
        colorScheme.surfaceContainerHigh.copy(alpha = 0.85f)
    } else {
        Color.White.copy(alpha = 0.14f)
    }
    // v2.3.3: カード配色の最終出力を補間するための「遷移先」の色。
    //   入力にフレームごとに動くアニメーション中の値を使うと、出力側の補間と二重になって
    //   遅れるため、テーマの遷移先配色（[LocalTargetColorScheme]）から作った値を使う。
    val targetColorScheme = LocalTargetColorScheme.current ?: colorScheme
    val targetAccentColor = if (settings.useMaterialYou) {
        targetColorScheme.primary.copy(alpha = baseAlpha)
    } else {
        primaryColor
    }
    val targetAccentContainerColor = if (settings.useMaterialYou) {
        targetColorScheme.primaryContainer.copy(alpha = baseAlpha)
    } else {
        Color.White.copy(alpha = baseAlpha * 0.14f)
    }
    val targetOnAccentContainerColor = if (settings.useMaterialYou) {
        targetColorScheme.onPrimaryContainer.copy(alpha = baseAlpha)
    } else {
        primaryColor
    }
    val targetSecondaryColor = if (settings.useMaterialYou) {
        targetColorScheme.onSurfaceVariant.copy(alpha = baseAlpha)
    } else {
        Color.White.copy(alpha = baseAlpha * 0.72f)
    }
    val targetSubtleColor = if (settings.useMaterialYou) {
        targetColorScheme.outlineVariant.copy(alpha = baseAlpha * 0.6f)
    } else {
        Color.White.copy(alpha = baseAlpha * 0.25f)
    }
    val targetBarTrackColor = if (settings.useMaterialYou) {
        targetColorScheme.surfaceContainerHigh.copy(alpha = 0.85f)
    } else {
        Color.White.copy(alpha = 0.14f)
    }
    // v1.9.8: 通常画面の操作ボタン（プレーヤーと同じ M3E）の色。
    //   開閉の移動中（[JacketFlightOverlay]）の始まりの色にも使う。
    val clockTransport = ClockTransportColors.of(
        scheme = colorScheme,
        useMaterialYou = settings.useMaterialYou,
        baseAlpha = baseAlpha
    )

    // v2.0.0: ウィジェット・レイアウトの解決（プリセット・個別設定・既存の v1.x トグルから表示を決める）。
    // v2.1.0: 時間帯の自動切替は上の activeResolution で解決済み。
    val newsSettings = settings.news
    LaunchedEffect(canEditLayout, pendingLayoutEdit) {
        if (pendingLayoutEdit && canEditLayout) {
            layoutEditMode = true
            editingLayoutId = activeDefinition.id
            layoutEditGuideDismissed = false
            layoutEditGuideForceShow = false
            layoutEditGuideNeverShow = LayoutEditGuideStore.isNeverShow(context)
            pendingLayoutEdit = false
            showOverlayControls = true
        } else if (!canEditLayout && !pendingLayoutEdit) {
            layoutEditMode = false
            editingLayoutId = null
            layoutUndoSnapshot = null
        }
    }
    LaunchedEffect(startLayoutEdit, canEditLayout) {
        if (startLayoutEdit) {
            if (canEditLayout) {
                layoutEditMode = true
                editingLayoutId = activeDefinition.id
                layoutEditGuideDismissed = false
                layoutEditGuideForceShow = false
                layoutEditGuideNeverShow = LayoutEditGuideStore.isNeverShow(context)
                showOverlayControls = true
            } else if (layoutEditAvailable) {
                // v2.0.3: いまのプリセットから Custom を作ってそのまま編集に入る。
                pendingLayoutEdit = true
                showOverlayControls = true
                updateLayout?.invoke { current ->
                    LayoutConfig.enterCustomEditing(
                        current = current,
                        showClock = settings.showClock,
                        showDate = settings.showDate,
                        showBattery = settings.showBattery,
                        showChargeEstimate = settings.showChargeEstimate,
                        showTemperature = settings.showTemperature,
                        showPowerWatt = settings.showPowerWatt,
                        showVoltage = settings.showVoltage,
                        showChargeSpeed = settings.showChargeSpeed,
                        showMedia = settings.showMedia,
                        showLyrics = settings.showLyrics
                    )
                }
            }
            onStartLayoutEditConsumed()
        }
    }
    val hasNewsCardsForLayout = news.cards.isNotEmpty() ||
        (news.isLoading && news.cards.isEmpty() && newsSettings.cardsEnabled)
    // v2.0.7: 縦画面と横画面で Custom のウィジェット設定が完全に分かれたので、
    //   それぞれの向き用に解決したウィジェット一覧を作る。
    //   組み込みプリセット（Dashboard / Music / Minimal）は
    //   WidgetLayoutEngine が常に既定値で返すため、Custom の変更は漏れない。
    fun resolveEffectiveWidgets(landscape: Boolean): List<EffectiveWidget> = WidgetLayoutEngine.resolve(
        layout = layout,
        showClock = settings.showClock,
        showDate = settings.showDate,
        showBattery = settings.showBattery,
        showChargeEstimate = settings.showChargeEstimate,
        showTemperature = settings.showTemperature,
        showPowerWatt = settings.showPowerWatt,
        showVoltage = settings.showVoltage,
        showChargeSpeed = settings.showChargeSpeed,
        showMedia = settings.showMedia,
        // v2.0.4: プレビューでは再生中の曲が無くても音楽カード・歌詞を本番と同じサイズの
        //   仮カードとして出すため、プレビュー中は再生中と同じ扱いで表示対象にする。
        // v2.4.7: 仮の音楽カード・仮の歌詞を出すのは編集中のプレビューだけ（疑似SS起動では出さない）。
        mediaActive = media.isActive || showSampleMedia,
        showLyrics = settings.showLyrics,
        newsEnabled = newsSettings.enabled,
        newsCardsEnabled = newsSettings.cardsEnabled,
        newsTickerEnabled = newsSettings.tickerEnabled,
        hasNewsCards = hasNewsCardsForLayout,
        hasNewsTicker = news.ticker.isNotEmpty(),
        // v2.1.0: 通知カードはレイアウト別の表示 ON/OFF（描画だけに使う。受信判定には渡さない）。
        showNotification = settings.notificationDisplayEnabled && activeDefinition.effectiveVisibility(landscape).showNotification,
        landscape = landscape
    )
    val effectiveWidgetsPortrait = resolveEffectiveWidgets(false)
    val effectiveWidgetsLandscape = resolveEffectiveWidgets(true)
    // v2.0.2: 充電関連（バッテリー残量＋充電情報）を1枠にまとめるか、v1.x の配置（分けて表示）にするか。
    val combinedCharging = settings.chargingLayoutMode == ChargingLayoutMode.COMBINED
    val chargingCellsForLayout = ChargingInfo.cells(settings, battery)

    fun buildDisplayWidgetSet(effective: List<EffectiveWidget>): DisplayWidgetSet {
        val byId = effective.associateBy { it.id }
        val rawBatteryWidget = byId[WidgetId.BATTERY]
        val rawChargingWidget = byId[WidgetId.CHARGING]
        val rawChargingVisible = rawChargingWidget?.visible == true
        val combinedVisible = combinedCharging &&
            ((rawBatteryWidget?.visible == true) || rawChargingVisible)
        val display: List<EffectiveWidget> = if (!combinedCharging) {
            effective
        } else {
            effective.mapNotNull { w ->
                when (w.id) {
                    WidgetId.CHARGING -> null
                    WidgetId.BATTERY -> {
                        val source = if (rawBatteryWidget?.visible == true) rawBatteryWidget else rawChargingWidget
                        source?.let { EffectiveWidget(WidgetId.BATTERY, it.config, combinedVisible) }
                    }
                    else -> w
                }
            }
        }
        val combinedCells: List<ChargingCell> = if (combinedCharging && rawChargingVisible) {
            chargingCellsForLayout.filterNot { it.kind == ChargingCellKind.STATUS || it.key == "status" }
        } else {
            emptyList()
        }
        val displayById = display.associateBy { it.id }
        fun vis(id: WidgetId): Boolean = displayById[id]?.visible == true
        val showChargingWidget = vis(WidgetId.CHARGING)
        val showChargingArea = showChargingWidget || combinedVisible
        val showNewsCards = vis(WidgetId.NEWS_CARDS)
        // v2.0.10: 以前はニュースカードや充電枠があるときに 104dp / 150dp へ切り詰めていたが、
        //   その固定の切り詰めで「通知カードが 104dp で切れて、下に余白があるのにスクロールで
        //   下が全部見えない」状態になっていた。スクロール領域の実際の高さは
        //   NotificationCardSlot が画面内の残りの高さ（LocalNotificationBottomLimitPx）から
        //   計算するので、ここでは上限（画面高の 32%）だけを渡す。
        val viewport = baseNotificationViewport
        return DisplayWidgetSet(
            effective = effective,
            display = display,
            byId = displayById,
            combinedChargingVisible = combinedVisible,
            combinedChargingCells = combinedCells,
            showMediaBand = vis(WidgetId.MUSIC),
            showChargingWidget = showChargingWidget,
            showCombinedCharging = combinedVisible,
            combinedChargingStatusCovered = combinedCharging && combinedVisible && settings.showBattery,
            showChargingArea = showChargingArea,
            showNewsCards = showNewsCards,
            showNewsTicker = vis(WidgetId.NEWS_TICKER),
            notificationViewport = viewport
        )
    }
    val portraitWidgetSet = buildDisplayWidgetSet(effectiveWidgetsPortrait)
    val landscapeWidgetSet = buildDisplayWidgetSet(effectiveWidgetsLandscape)

    // v2.0.7 / v2.1.1: 左右それぞれの向き用のコールバック。Custom の設定は向きごとに別保存。
    //   ハンドルからは幅%・高さ%・カード全体スケール%の連続値を受け取る。
    fun makeResizeWidgetCallback(landscape: Boolean): ((WidgetId, Float, Float, Float) -> Unit)? =
        updateLayout?.let { update ->
            { id, widthPercent, heightPercent, cardScalePercent ->
                update { current ->
                    val base = current.config(id, landscape)
                    current.withConfig(
                        id,
                        base.copy(
                            widthPercent = WidgetConfig.clampWidth(widthPercent),
                            heightPercent = WidgetConfig.clampHeight(heightPercent),
                            cardScalePercent = WidgetConfig.clampCardScale(cardScalePercent)
                        ),
                        landscape
                    )
                }
            }
        }
    val resizeWidgetCallbackPortrait = makeResizeWidgetCallback(false)
    val resizeWidgetCallbackLandscape = makeResizeWidgetCallback(true)
    fun makeUpdateWidgetCallback(landscape: Boolean): ((WidgetId, (WidgetConfig) -> WidgetConfig) -> Unit)? =
        updateLayout?.let { update ->
            { id, transform ->
                update { current ->
                    current.withConfig(id, transform(current.config(id, landscape)), landscape)
                }
            }
        }
    val updateWidgetCallbackPortrait = makeUpdateWidgetCallback(false)
    val updateWidgetCallbackLandscape = makeUpdateWidgetCallback(true)
    fun makeBringToFrontCallback(landscape: Boolean): ((WidgetId) -> Unit)? =
        updateLayout?.let { update ->
            { id -> update { current -> current.moveWidgetToFront(id, landscape) } }
        }
    val bringWidgetToFrontPortrait = makeBringToFrontCallback(false)
    val bringWidgetToFrontLandscape = makeBringToFrontCallback(true)
    fun makeSendToBackCallback(landscape: Boolean): ((WidgetId) -> Unit)? =
        updateLayout?.let { update ->
            { id -> update { current -> current.moveWidgetToBack(id, landscape) } }
        }
    val sendWidgetToBackPortrait = makeSendToBackCallback(false)
    val sendWidgetToBackLandscape = makeSendToBackCallback(true)
    // v2.0.3: 編集モードのクイックパネル（透明度・幅・並列・重なり順・表示・リセット）と Undo 用のコールバック
    val beginLayoutEdit: () -> Unit = {
        layoutUndoSnapshot = layout
    }
    val undoLayoutEdit: (() -> Unit)? = if (layoutEditMode && layoutUndoSnapshot != null) {
        {
            val snapshot = layoutUndoSnapshot
            if (snapshot != null) {
                updateLayout?.invoke { snapshot }
                layoutUndoSnapshot = null
            }
        }
    } else null
    val toggleSnapEnabled: (() -> Unit)? = if (layoutEditAvailable) {
        { updateLayout?.invoke { current -> current.copy(snapEnabled = !current.snapEnabled) } }
    } else null
    // v2.1.17: カードの合体（ウィジェットスタック）の保存コールバック。
    fun makeMoveStackCallback(landscape: Boolean): ((String, Int, Int) -> Unit)? =
        updateLayout?.let { update ->
            { stackId, xPct, yPct ->
                update { current -> current.moveStack(stackId, xPct, yPct, landscape) }
            }
        }
    val moveStackCallbackPortrait = makeMoveStackCallback(false)
    val moveStackCallbackLandscape = makeMoveStackCallback(true)
    fun makeMergeDropCallback(landscape: Boolean): ((WidgetId, StackMergeTarget) -> Unit)? =
        updateLayout?.let { update ->
            { dragged, target ->
                update { current ->
                    when (target) {
                        is StackMergeTarget.Widget ->
                            current.mergeWidgetIntoStack(dragged, target.id, landscape)
                        is StackMergeTarget.Stack ->
                            current.mergeWidgetIntoStack(dragged, target.id, landscape)
                    }
                }
            }
        }
    val mergeDropCallbackPortrait = makeMergeDropCallback(false)
    val mergeDropCallbackLandscape = makeMergeDropCallback(true)
    fun makeDetachFromStackCallback(landscape: Boolean): ((WidgetId) -> Unit)? =
        updateLayout?.let { update ->
            { id -> update { current -> current.detachFromStack(id, landscape) } }
        }
    val detachFromStackCallbackPortrait = makeDetachFromStackCallback(false)
    val detachFromStackCallbackLandscape = makeDetachFromStackCallback(true)
    val toggleStackEnabled: (() -> Unit)? = if (layoutEditAvailable) {
        { updateLayout?.invoke { current -> current.copy(stackEnabled = !current.stackEnabled) } }
    } else null
    // 縦画面の描画で使う既存名
    val displayWidgets: List<EffectiveWidget> = portraitWidgetSet.display
    val displayWidgetById: Map<WidgetId, EffectiveWidget> = portraitWidgetSet.byId
    fun isWidgetVisible(id: WidgetId): Boolean = displayWidgetById[id]?.visible == true
    fun widgetConfigOf(id: WidgetId): WidgetConfig = displayWidgetById[id]?.config ?: WidgetConfig.DEFAULT
    val showMediaBand = portraitWidgetSet.showMediaBand
    val showChargingWidget = portraitWidgetSet.showChargingWidget
    val showCombinedCharging = portraitWidgetSet.showCombinedCharging
    // v2.0.5: 統合1枠の左側に充電状態（「バッテリー駆動」「AC充電」など）が出ているときは、
    //   右上の別バッジは出さない（右側のセル一覧からは状態セルを外したため）。
    val combinedChargingStatusCovered = portraitWidgetSet.combinedChargingStatusCovered
    val showChargingArea = portraitWidgetSet.showChargingArea
    val showNewsCards = portraitWidgetSet.showNewsCards
    val showNewsTicker = portraitWidgetSet.showNewsTicker
    // 充電情報カード・ニュースカードが出るときは、通知の表示領域を少し詰めて画面からはみ出しにくくする。
    //   ニュースカードがあるときは1枚ぶん（約100dp）に収め、2枚以上はその中でスクロールする。
    val notificationViewport = portraitWidgetSet.notificationViewport
    // v2.1.8: 画面全体の背景色。既定は純黒（これまでどおり）。
    val screenBackgroundColor = screenBackgroundColorOf(settings)
    // v2.1.8: ジャケット連動のカード背景用に、ジャケットの色は変わったときだけ取り出す。
    // v2.3.3: 抽出色を補間してから規則を通すと、白黒⇄有彩や明暗の境界で最終色が飛ぶため、
    //   規則を適用したあとの最終出力色（CardSurfaceColors）をそのまま補間する。
    val cardAlbumTint = remember(colorSourceAlbumArt) { AlbumArtPalette.tintOf(colorSourceAlbumArt) }
    // v2.1.8: カード背景（統合・分割充電カード、ニュースカード、テロップ、通知カード）。
    //   標準（黒）のときは従来の計算結果をそのまま使い、既存レイアウトの見た目を変えない。
    val cardColors = rememberAnimatedCardSurfaceColors(resolveCardSurfaceColors(
        settings = settings,
        colorScheme = targetColorScheme,
        albumTint = cardAlbumTint,
        baseAlpha = baseAlpha,
        legacyCardColor = if (settings.useMaterialYou) {
            targetColorScheme.surfaceContainerHigh.copy(alpha = 0.94f)
        } else {
            Color.White.copy(alpha = 0.10f)
        },
        legacyChargingColor = if (settings.useMaterialYou) {
            targetColorScheme.surfaceContainer.copy(alpha = 0.90f)
        } else {
            Color.White.copy(alpha = 0.08f)
        },
        legacyPillColor = if (settings.useMaterialYou) {
            targetColorScheme.surfaceContainer.copy(alpha = 0.85f)
        } else {
            Color.Transparent
        },
        legacyPlaceholderColor = if (settings.useMaterialYou) {
            targetColorScheme.surfaceContainer.copy(alpha = 0.9f)
        } else {
            Color.White.copy(alpha = 0.08f)
        },
        baseTitle = primaryColor,
        baseSecondary = targetSecondaryColor,
        baseAccent = targetAccentColor,
        baseSubtle = targetSubtleColor,
        baseBarTrack = targetBarTrackColor,
        baseBadge = targetAccentContainerColor,
        baseOnBadge = targetOnAccentContainerColor
    ))
    // 横向き2列レイアウト用（標準のカードの不透明度が 0.92 とわずかに違うため別に解決する）。
    val landscapeCardColors = rememberAnimatedCardSurfaceColors(resolveCardSurfaceColors(
        settings = settings,
        colorScheme = targetColorScheme,
        albumTint = cardAlbumTint,
        baseAlpha = baseAlpha,
        legacyCardColor = if (settings.useMaterialYou) {
            targetColorScheme.surfaceContainer.copy(alpha = 0.92f)
        } else {
            Color.White.copy(alpha = 0.10f)
        },
        legacyChargingColor = if (settings.useMaterialYou) {
            targetColorScheme.surfaceContainer.copy(alpha = 0.90f)
        } else {
            Color.White.copy(alpha = 0.08f)
        },
        legacyPillColor = if (settings.useMaterialYou) {
            targetColorScheme.surfaceContainer.copy(alpha = 0.85f)
        } else {
            Color.Transparent
        },
        legacyPlaceholderColor = if (settings.useMaterialYou) {
            targetColorScheme.surfaceContainer
        } else {
            Color.White.copy(alpha = 0.08f)
        },
        baseTitle = primaryColor,
        baseSecondary = targetSecondaryColor,
        baseAccent = targetAccentColor,
        baseSubtle = targetSubtleColor,
        baseBarTrack = targetBarTrackColor,
        baseBadge = targetAccentContainerColor,
        baseOnBadge = targetOnAccentContainerColor
    ))
    val cardContainerColor = cardColors.container
    val chargingContainerColor = cardColors.chargingContainer
    val newsColors = NewsWidgetColors(
        container = cardColors.container,
        title = cardColors.title,
        secondary = cardColors.secondary,
        accent = cardColors.accent,
        subtle = cardColors.subtle,
        placeholder = cardColors.placeholder
    )

    // v1.6.11: 歌詞のタイミング調整。曲ごとに保存されていればそれを、無ければ共通の値を使う。
    //   曲が変わると自動でその曲専用の値に切り替わる。
    val lyricsTimingOffsetMs = TrackTiming.effectiveOffset(
        savedOffsets = trackTimingOffsets,
        title = media.title,
        artist = media.artist,
        commonOffsetMs = settings.lyricsTimingOffsetMs
    )
    // v2.5.18: 音楽プレーヤー左端のシャッフル・リピートの状態（ボタンのハイライト用）。
    val playerModes by MediaSessionHolder.playerModes.collectAsState()

    // v1.7.0: 歌詞の状態は、通常画面の音楽帯とプレーヤーモードの両方で使うのでここでまとめる。
    val lyricsLoading = LyricsLoading.isVisible(settings.showLyrics, lyricsState)
    val lyricsContent = LyricsReveal.contentFor(settings.showLyrics, lyricsState)
    val lyricLines = (lyricsContent as? LyricsPanelContent.Lines)?.lines.orEmpty()
    val lyricProvider = readyLyrics?.song?.provider ?: lastLyricProvider
    // v2.2.9: Unison は規約どおりクレジットに投稿者名を添え、曲ページ・投稿者プロフィールへの
    //   リンク（取れた値があるときだけ）をクレジット内に埋め込む。
    val lyricAttributionLabel = readyLyrics?.song?.attributionLabel ?: LyricsAttribution.labelFor(lyricProvider)
    val lyricAttributionLinks = readyLyrics?.song?.let { LyricsAttribution.linksFor(it) }.orEmpty()
    // v2.2.10: 歌詞拡大モードの2行クレジット（上＝投稿者、下＝提供元）。
    val lyricAttributionStack = readyLyrics?.song?.let { LyricsAttribution.creditStackFor(it) }
    // v2.3.17: 提供元表記は必須表示（依頼「歌詞の提供元は必ず表記するようにし、消せないように変更」）。
    //   古い設定の false に関係なく、歌詞を表示しているときは常に出す。
    val lyricsAttributionVisible = LyricsAttribution.isVisibleFor(
        provider = lyricProvider,
        showLyrics = settings.showLyrics,
        showAttribution = true,
        hasLyrics = lyricsContent is LyricsPanelContent.Lines && lyricLines.isNotEmpty()
    )
    val openLyricSource = rememberLyricSourceOpener()
    // v2.2.5: `Lyrics by 〜` をタップしたときに開く、歌詞提供元の切り替えシート。
    var lyricProviderSheetVisible by remember { mutableStateOf(false) }
    val selectedLyricProvider by lyricsController.selectedProvider.collectAsState()
    // v2.2.6: 提供元ごとの確認状態（シートで AVAILABLE だけ明るく表示する）。
    val lyricProviderAvailability by lyricsController.providerAvailability.collectAsState()
    // シートを開いている間だけ、いまの曲の各提供元を順番にバックグラウンド確認する。
    LaunchedEffect(lyricProviderSheetVisible) {
        lyricsController.setProviderSheetVisible(lyricProviderSheetVisible)
    }

    // v1.7.0: ジャケットをタップしたときの音楽プレーヤーモード。
    //   黒い幕を画面の端まで敷き、背後の「画面タップで終了」に貫通させないため、
    //   余白を持たない最前面の層として重ねる（下の Box を参照）。
    // v1.9.2: 縦横を切り替えても（画面が回り直しても）開いている画面を保つ。
    //   プレーヤーモードを開いたまま横向きにすると、設定の画面へ戻っていた。
    var playerModeVisible by rememberSaveable { mutableStateOf(false) }
    // v1.9.6: 通常画面⇄プレーヤーモードのあいだを、ジャケット **1枚だけ** が
    //   開始の位置から到着の位置へ滑らかに移動・拡大縮小する（自前のアニメーション）。
    //   `sharedBounds` は移動中に2枚描いて2重に見えるので使わない（[JacketFlight] 参照）。
    val jacketFlight = remember { JacketFlightState() }
    LaunchedEffect(playerModeVisible) {
        // 最初の組み立て（閉じた状態）では動かさない。
        if (!jacketFlight.shouldAnimateFirstChange()) return@LaunchedEffect
        // 到着側がまだ計測できていなければ、画面外へ飛ばさずフェードに任せる。
        if (!runJacketFlight(jacketFlight, open = playerModeVisible)) return@LaunchedEffect
        try {
            jacketFlight.animateToEnd()
        } finally {
            // 途中で切り替え直されたときも、オーバーレイを残さず実物のジャケットへ戻す。
            jacketFlight.finish()
        }
    }
    // 移動のあいだは、通常画面側・プレーヤー側の実物のジャケットを隠す（場所は確保したまま）。
    val jacketAlpha = if (jacketFlight.flying) 0f else 1f
    val zoomArt = media.albumArt
    val zoomArtFilter = rememberAlbumArtFilter(settings.albumArtColorMode)
    // 設定でジャケット非表示・再生停止・ジャケット無しのときは開かない。
    val albumZoomAvailable = AlbumArtZoom.canZoom(
        showAlbumArt = settings.showAlbumArt,
        mediaActive = media.isActive,
        hasArt = zoomArt != null
    )
    // v2.3.19: プレーヤーモードを自動で閉じるのは、再生が本当に終わったときだけ。
    //   曲切替の直後は新しい曲のジャケットをバックグラウンドで取得するあいだ
    //   albumArt が一瞬 null になるため（v2.3.18 の非同期化）、ジャケットの有無で閉じると
    //   次の曲へ進むだけで通常画面へ戻ってしまう（縦横共通の不具合）。
    //   ジャケットの無い曲はプレーヤー内の音符プレースホルダーを出す。
    //   また曲切替の途中で isActive が一瞬 false に揺らぐことがあるので、
    //   猶予（AUTO_CLOSE_GRACE_MS）の間に true へ戻れば LaunchedEffect の取り直しで閉じない。
    LaunchedEffect(media.isActive) {
        if (!AlbumArtZoom.shouldAutoClose(media.isActive)) return@LaunchedEffect
        delay(AlbumArtZoom.AUTO_CLOSE_GRACE_MS)
        playerModeVisible = false
    }
    // 戻る操作で閉じる。DreamService（本番）には dispatcher が無いので、
    //   プレビューの Activity のときだけ登録する。
    //   v1.7.0: 指の動きに合わせてプレーヤーを控えめに縮小・フェードさせる（予測型戻る）。
    val playerBack = remember { Animatable(0f) }
    var playerBackCancelTick by remember { mutableIntStateOf(0) }
    if (LocalOnBackPressedDispatcherOwner.current != null) {
        PredictiveBackHandler(enabled = playerModeVisible) { progress ->
            var committed = false
            try {
                progress.collect { event ->
                    playerBack.snapTo(BackGestureMotion.progress(event.progress))
                }
                committed = true
            } finally {
                if (!committed) playerBackCancelTick++
            }
            if (committed) {
                playerBack.snapTo(0f)
                playerModeVisible = false
            }
        }
    }
    LaunchedEffect(playerBackCancelTick) {
        if (playerBackCancelTick > 0) {
            playerBack.animateTo(0f, BackGestureMotion.settleSpec())
        }
    }

    // v2.1.22: レイアウト編集モード中（layoutEditMode）と、プレビューのカードタップ遷移
    //   （onWidgetTap != null。インライン／閲覧プレビュー）では、カード内部の外部アクション
    //   （ニュースを開く・更新、再生／曲送り・シーク、歌詞提供元リンク、歌詞の開閉・行タップ、
    //   通知のタップ／ダブルタップ／左右スワイプ、音楽プレーヤー起動）を一切発火させない。
    //   通常表示（本番）＝ onWidgetTap == null && !layoutEditMode には影響しない。
    val editModeActionsBlocked = layoutEditMode || onWidgetTap != null
    val safeOpenNews: (NewsArticle) -> Unit = if (editModeActionsBlocked) { _ -> } else onOpenNewsArticle
    val safeRefreshNews: () -> Unit = if (editModeActionsBlocked) ({}) else onRefreshNews
    val safePreviousTrack: () -> Unit = if (editModeActionsBlocked) ({}) else onPreviousTrack
    val safeTogglePlayPause: () -> Unit = if (editModeActionsBlocked) ({}) else onTogglePlayPause
    val safeNextTrack: () -> Unit = if (editModeActionsBlocked) ({}) else onNextTrack
    val safeSeekTo: (Long) -> Unit = if (editModeActionsBlocked) { _ -> } else onSeekTo
    // v2.2.5: `Lyrics by 〜` をタップすると、提供元の切り替えシートを開く（旧: 提供元のサイトを開く）。
    //   編集中・プレビュー時のタップ貫通防止（editModeActionsBlocked）は維持する。
    val safeAttributionClick: () -> Unit = { if (!editModeActionsBlocked) lyricProviderSheetVisible = true }
    // v2.2.6: 通知の件数・内容が変わったらスタックの基準サイズを再計測するためのキー。
    // v2.3.10: 通知だけでなく、ニュースカードの高さを決める状態（取得中→記事あり・画像や
    //   配信元/日時の表示・記事が2件以上か）と充電情報のセル構成も含める。
    //   以前は通知しか見ていなかったため、起動直後にニュースが「取得中」の小さい枠で
    //   計測されると、記事が届いてもスタックの枠が小さいまま固定されてカードの下が
    //   切れていた（「配置のプレビューだと大きいのに実際に見ると下の方が削れて見えない」）。
    val chargingStackRevision = buildString {
        append(if (combinedCharging) 1 else 0).append('|')
        append(chargingCellsForLayout.size).append('|')
        append(if (settings.showBattery) 1 else 0)
    }
    val stackRevision = stackContentRevisionKey(
        notifications = notifications,
        heldCount = heldNotifications.size,
        dummyShown = layoutEditMode && notifications.isEmpty() && previewDummyNotification != null,
        news = news,
        newsSettings = newsSettings,
        chargingKey = chargingStackRevision
    )
    val safeToggleLyrics: () -> Unit = { if (!editModeActionsBlocked) lyricsExpanded = !lyricsExpanded }
    val safeDismissNotification: (Long?) -> Unit = if (editModeActionsBlocked) { _ -> } else onDismissNotification
    val safeOpenNotification: (NotificationCard) -> Unit = if (editModeActionsBlocked) { _ -> } else onOpenNotification
    val safeHoldNotification: (Long) -> Unit = if (editModeActionsBlocked) { _ -> } else onHoldNotification
    val safeAlbumArtClick: () -> Unit = {
        if (!editModeActionsBlocked && albumZoomAvailable) playerModeVisible = true
    }

    // v2.0.0: 1つのウィジェットを描く（各ウィジェットは独立したモジュールとして中身だけを描く）
    // v2.0.5: 通知カードも独立ウィジェット（WidgetId.NOTIFICATION）になったので、
    //   通知カードの高さ上限（viewport）を描画ごとに受け取る。
    // v2.1.22: 1つのウィジェットを描く実装は ScreensaverWidgetCard.kt へ切り出した（挙動は同じ）。
    val renderWidget: @Composable (
        WidgetId,
        WidgetConfig,
        Boolean,
        Dp,
        Boolean,
        List<ChargingCell>,
        Boolean,
        ScrollState?,
        WidgetFrameParams
    ) -> Unit = { widgetId, widgetCfg, compactWidgets, notificationViewportMax, renderCombinedVisible, renderCombinedCells, renderTickerVisible, notificationScrollState, frameParams ->
        ScreensaverWidgetCard(
            widgetId = widgetId,
            widgetCfg = widgetCfg,
            compactWidgets = compactWidgets,
            notificationViewportMax = notificationViewportMax,
            renderCombinedVisible = renderCombinedVisible,
            renderCombinedCells = renderCombinedCells,
            renderTickerVisible = renderTickerVisible,
            notificationScrollState = notificationScrollState,
            frameParams = frameParams,
            combinedCharging = combinedCharging,
            settings = settings,
            battery = battery,
            media = media,
            showSampleMedia = showSampleMedia,
            notifications = notifications,
            heldNotifications = heldNotifications,
            previewDummyNotification = previewDummyNotification,
            news = news,
            newsSettings = newsSettings,
            newsColors = newsColors,
            cardColors = cardColors,
            cardContainerColor = cardContainerColor,
            chargingContainerColor = chargingContainerColor,
            primaryColor = primaryColor,
            secondaryColor = secondaryColor,
            accentColor = accentColor,
            accentContainerColor = accentContainerColor,
            onAccentContainerColor = onAccentContainerColor,
            subtleColor = subtleColor,
            barTrackColor = barTrackColor,
            baseAlpha = baseAlpha,
            minuteMillis = minuteMillis,
            positionTickMs = positionTickMs,
            hourOfDay = hourOfDay,
            timeFormatter = timeFormatter,
            dateFormatter = dateFormatter,
            visualizerMonitor = visualizerMonitor,
            jacketFlight = jacketFlight,
            jacketAlpha = jacketAlpha,
            lyricLines = lyricLines,
            lyricsLoading = lyricsLoading,
            lyricsContent = lyricsContent,
            lyricAttributionLabel = lyricAttributionLabel,
            lyricAttributionLinks = lyricAttributionLinks,
            lyricsAttributionVisible = lyricsAttributionVisible,
            lyricsExpanded = lyricsExpanded,
            lyricsTimingOffsetMs = lyricsTimingOffsetMs,
            layoutEditMode = layoutEditMode,
            editModeActionsBlocked = editModeActionsBlocked,
            onDismissNotification = onDismissNotification,
            onOpenNotification = onOpenNotification,
            onHoldNotification = onHoldNotification,
            safeOpenNews = safeOpenNews,
            safeRefreshNews = safeRefreshNews,
            safePreviousTrack = safePreviousTrack,
            safeTogglePlayPause = safeTogglePlayPause,
            safeNextTrack = safeNextTrack,
            safeSeekTo = safeSeekTo,
            safeAttributionClick = safeAttributionClick,
            safeToggleLyrics = safeToggleLyrics,
            safeAlbumArtClick = safeAlbumArtClick
        )
    }
    // v1.5.5: ジャケットの拡大表示は、黒い幕を画面の端まで敷いて背後の「画面タップで終了」へ
    //   タップを貫通させないために、余白付きの中身とは別の層（外側の Box）として重ねる。
    Box(modifier = Modifier.fillMaxSize().background(screenBackgroundColor)) {
        // v1.8.0: 設定「メイン画面のジャケット色アンビエント」がONのとき、再生中の
        //   ジャケットの色を黒地に薄く溶かして最背面に敷く（タップ検出層・時計・中身より後ろ）。
        //   夜間減光・省電力の baseAlpha も掛かるので、暗い時間は控えめになる。
        // v1.8.4: ON/OFFで急に色が消えないよう、常に置いたうえで `visible` で出し入れする
        //   （OFFにしたときはゆっくり黒へ戻る）。
        AlbumAmbientBackground(
            albumArt = colorSourceAlbumArt,
            baseAlpha = baseAlpha,
            modifier = Modifier.fillMaxSize(),
            visible = mainAmbientVisible,
            strength = settings.ambientStrength,
            pulse = { ambientPulse.value }
        )
        // v1.9.0: 横向きを許可していないのに画面が横長のとき（本番のDreamServiceが端末の回転に
        //   従った場合など）は、縦向きの画面をそのまま縮めて中央に置く。
        //   縦向きのレイアウトは文字の大きさが固定なので、横長の枠へそのまま入れると
        //   時計が折り返して欠ける。基準の縦長（411×891dp）で組んでから縮めることで、
        //   縦向きの見た目を保ったまま収める。オーバーレイ操作ボタンとプレーヤーモードも
        //   この枠の中に入れる。
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val portraitFrame = OrientationLayout.needsPortraitFrame(
                widthDp = maxWidth.value,
                heightDp = maxHeight.value,
                allowLandscape = settings.allowLandscape
            )
            val frameWidth = OrientationLayout.portraitFrameWidthDp(
                maxWidthDp = maxWidth.value,
                maxHeightDp = maxHeight.value
            )
            val frameScale = OrientationLayout.portraitFrameScale(
                maxWidthDp = maxWidth.value,
                maxHeightDp = maxHeight.value
            )
            Box(
                modifier = (if (portraitFrame) {
                    Modifier
                        .fillMaxHeight()
                        .width(frameWidth.dp)
                        .clipToBounds()
                        .testTag("screensaverPortraitFrame")
                } else {
                    Modifier
                        .fillMaxSize()
                        .testTag("screensaverFrame")
                }).align(Alignment.Center)
            ) {
            // 縦長の枠に入れるときは、密度（dp と px の比）を縮めて、縦向きの画面を
            //   そのまま縮めた状態で組む。文字も余白も同じ比率で縮むので、はみ出さない。
            val baseDensity = LocalDensity.current
            val contentDensity = remember(baseDensity, frameScale, portraitFrame) {
                if (portraitFrame) {
                    Density(
                        density = baseDensity.density * frameScale,
                        fontScale = baseDensity.fontScale * frameScale
                    )
                } else {
                    baseDensity
                }
            }
            CompositionLocalProvider(LocalDensity provides contentDensity) {
        // v1.9.2: ここに黒い面を敷くと、背面のジャケット色アンビエントが完全に隠れてしまう
        //   （依頼：「アンビエント反映されてないんだよね」）。黒は一番外側の層が敷いているので、
        //   この中身の層は透明のまま重ねる（プレーヤーモードの幕は別の層）。
        // v1.9.4: 余白（safeDrawing ＋ 24/36/24/16）は「通常画面」の側だけに掛ける。
        //   ここに余白を付けたまま SharedTransitionLayout とプレーヤーモードを中に入れると、
        //   プレーヤーが自分の余白と二重になって一回り小さく縮んでしまう
        //   （依頼：「音楽プレーヤーモードが小さく縮んでいる（二重パディング）不具合の解消」）。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(PointerEventPass.Initial)
                            currentUserInteraction()
                        }
                    }
                }
        ) {
            // v1.3.2: 画面タップ（プレビューは操作ボタンの表示切替、本番はロック画面へ）の層を、
            // 中身の親ではなく「中身より後ろ」の独立した層にした。
            // 全画面の clickable が音楽カードの親だと、シークバーやボタンの滑りタッチが
            // 親のタップ判定に拾われる余地があるため、当たり判定の順序を確実にする。
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (isPreview) {
                            val backgroundTap = onPreviewBackgroundTap
                            if (backgroundTap != null) backgroundTap() else showOverlayControls = !showOverlayControls
                        } else {
                            onClose()
                        }
                    }
            )
    
            // v1.9.0: 設定「横向きを許可する」がONで画面が横長のときは、左に充電状態・時計・
            //   バッテリー、右に再生中の音楽・1行歌詞・通知を並べる2列レイアウトにする。
            //   OFF（縦のまま）のときは、これまでどおりの縦１列。
            // v1.9.3: 通常画面とプレーヤーモードを1つの SharedTransitionLayout に入れ、
            //   ジャケット・曲名/歌手名・操作バーが「画面上の元の場所」から移動・変形するようにした。
            //   依頼：「通常画面⇄音楽プレーヤーモードの移動アニメーション（ジャケット・
            //   操作バー・曲名・歌手名）」。
            // v1.9.5: 開閉のアニメーションを作り直した。
            //   - 2つの AnimatedVisibility を並べるのをやめ、**1つの AnimatedContent** にした。
            //     別々の遷移だと、通常画面側とプレーヤー側の要素が互いの位置へ同時に飛び、
            //     画面外へ吹き飛ぶ（実機の動画で確認）。
            //   - 画面全体をフェード＋わずかな拡大／縮小で入れ替える。共有部品（ジャケット・
            //     曲名・操作バー）を開閉で動かすのは Compose の Shared Element Transition が
            //     移動中に2枚描くため、大きさの違う文字やジャケットが2重に見えてしまう。
            //     曲⇄歌詞のタブ切替の共有部品はそのまま残す（要素の大きさが近い）。
            SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
                val clockSharedRoot = this
                Box(modifier = Modifier.fillMaxSize()) {
                AnimatedContent(
                    targetState = playerModeVisible,
                    transitionSpec = {
                        // v1.9.5: 出ていく側を先に消し、入ってくる側を少し遅らせる
                        //   （同時にクロスフェードすると、大きさの違う要素が重なって2重に見える）。
                        // v1.9.6: 画面全体の拡大／縮小はやめ、フェードだけにした。
                        //   ジャケットは最前面の1枚（[JacketFlightOverlay]）が場所と大きさを変えて
                        //   動くので、画面ごと拡大すると移動が二重になる。
                        //   また拡大が掛かっていると、ジャケットの画面上の位置（boundsInWindow）が
                        //   フレームごとに動いてしまい、到着先の矩形が定まらない。
                        val enterMs = ClockPlayerTransitionSpec.ENTER_MS.motionMillis()
                        val enterDelayMs = ClockPlayerTransitionSpec.ENTER_DELAY_MS.motionMillis()
                        val exitMs = ClockPlayerTransitionSpec.EXIT_MS.motionMillis()
                        fadeIn(tween(enterMs, delayMillis = enterDelayMs)) togetherWith
                            fadeOut(tween(exitMs, easing = FastOutSlowInEasing)) using
                            SizeTransform(clip = false)
                    },
                    modifier = Modifier.fillMaxSize(),
                    label = "clockPlayerScreen"
                ) { playerShown ->
                if (!playerShown) {
                    // v2.1.11: Custom＋自由配置のキャンバスでは、パーツを画面の上端・下端近くまで
                    //   置けるよう、通常画面の上下余白（上36dp・下16dp）を掛けない
                    //   （最低限の安全域は safeDrawingPadding とキャンバス側の小さな余白だけにする）。
                    //   それ以外のレイアウトは従来どおりの余白のまま。
                    val freeCanvasActive = layout.preset == LayoutPreset.CUSTOM && layout.freePlacement
                    // v2.1.11: Custom＋自由配置のキャンバスでは、パーツを画面の上端・下端近くまで
                    //   置けるよう、通常画面の上下余白（上36dp・下16dp）を掛けない
                    //   （最低限の安全域は safeDrawingPadding とキャンバス側の小さな余白だけにする）。
                    // v2.3.11: さらに自由配置では上端の安全域（パンチホール用のインセット 約31dp）を外し、
                    //   一番上のカードの枠を画面の上端近くまで置けるようにした（実機報告「上の方の枠が
                    //   合ってない感じ スペースが空いてる」＝時計カードの上に約31dpの黒い空きが出ていた）。
                    //   左右・下の安全域（横向きのパンチホール・ジェスチャーバー）は従来どおり残す。
                    //   通常のプリセット（Dashboard 等）はこれまでどおり safeDrawing 全体を守る。
                    val contentInsets = if (freeCanvasActive) {
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
                        )
                    } else {
                        WindowInsets.safeDrawing
                    }
                    // v1.9.4: 通常画面の余白はここで掛ける（プレーヤーモードには掛けない）。
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(contentInsets)
                            .padding(
                                start = 24.dp,
                                end = 24.dp,
                                top = if (freeCanvasActive) 0.dp else 36.dp,
                                bottom = if (freeCanvasActive) 0.dp else 16.dp
                            )
                    ) {
                        // v2.0.10: この通常画面のコンテンツ領域の大きさ（入れ子の Box/Provider の
                        //   中でも暗黙レシーバが曖昧にならないよう、ここで値を取り出しておく）。
                        val contentMaxWidthDp = maxWidth.value
                        val contentMaxHeightDp = maxHeight.value
                        // v2.1.11: 自由配置キャンバスで上下余白を外したぶん高さが増えても、
                        //   組み込みプリセット向けの判定（縦横の向き・コンパクト判定）は
                        //   従来の余白ありの高さで揃える。
                        val nominalContentHeightDp = if (freeCanvasActive) contentMaxHeightDp - 52f else contentMaxHeightDp
                        // v2.0.10: 通常画面の実際の表示領域（余白込み）を実測し、通知リストの
                        //   スクロール領域の下端をここに収める（画面外やニューステロップの裏まで
                        //   伸びて、見えない部分に最後までスクロールできなくなるのを防ぐ）。
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .onGloballyPositioned { coords ->
                                    val bottom = coords.boundsInRoot().bottom
                                    if (bottom > 0f && bottom != notificationBottomLimitPx) {
                                        notificationBottomLimitPx = bottom
                                    }
                                }
                        ) {
                        CompositionLocalProvider(
                            LocalNotificationBottomLimitPx provides notificationBottomLimitPx
                        ) {
                        val twoPane = OrientationLayout.usesTwoPane(
                            widthDp = contentMaxWidthDp,
                            heightDp = nominalContentHeightDp,
                            allowLandscape = settings.allowLandscape
                        )
                        if (twoPane) {
                            ScreensaverLandscape(
                                settings = displaySettings,
                                battery = battery,
                                // v2.0.4: プレビュー中に再生中の曲が無ければ、音楽・歌詞は仮データで
                                //   本番と同じ寸法に描く。
                                media = if (showSampleMedia && !media.isActive) PreviewDummyMedia else media,
                                                        notifications = notifications,
                                heldNotifications = heldNotifications,
                                // v2.2.6: 通知の件数・内容の変化をスタックの再計測へ伝える。
                                stackContentRevision = stackRevision,
                                nowMillis = minuteMillis,
                                timeFormatter = timeFormatter,
                                dateFormatter = dateFormatter,
                                baseAlpha = baseAlpha,
                                primaryColor = primaryColor,
                                accentColor = accentColor,
                                secondaryColor = secondaryColor,
                                subtleColor = subtleColor,
                                barTrackColor = barTrackColor,
                                useMaterialYou = settings.useMaterialYou,
                                surfaceContainerColor = colorScheme.surfaceContainer,
                                containerColor = if (settings.useMaterialYou) {
                                    colorScheme.surfaceContainerHigh.copy(alpha = 0.94f)
                        } else {
                                    Color.White.copy(alpha = 0.10f)
                                },
                                accentContainerColor = accentContainerColor,
                                onAccentContainerColor = onAccentContainerColor,
                                // v2.1.8: カード背景の設定（画面全体の背景色は呼び出し側の地色に反映済み）
                                cardColors = landscapeCardColors,
                                lyricLines = if (showSampleMedia && !media.isActive) PreviewDummyLyrics else lyricLines,
                                lyricsLoading = if (showSampleMedia && !media.isActive) false else lyricsLoading,
                                lyricsExpanded = lyricsExpanded,
                                lyricAttributionVisible = lyricsAttributionVisible,
                                lyricAttributionLabel = lyricAttributionLabel,
                                lyricAttributionLinks = lyricAttributionLinks,
                                lyricsTimingOffsetMs = lyricsTimingOffsetMs,
                                openLyricSource = safeAttributionClick,
                                onToggleLyrics = safeToggleLyrics,
                                visualizer = visualizerMonitor,
                                positionTickMs = positionTickMs,
                                shiftX = offsetX,
                                shiftY = offsetY,
                                heightDp = contentMaxHeightDp,
                                onPreviousTrack = safePreviousTrack,
                                onTogglePlayPause = safeTogglePlayPause,
                                onNextTrack = safeNextTrack,
                                onSeekTo = safeSeekTo,
                                onAlbumArtClick = safeAlbumArtClick,
                                jacketFlight = jacketFlight,
                                albumArtAlpha = jacketAlpha,
                                onDismissNotification = safeDismissNotification,
                                onOpenNotification = safeOpenNotification,
                                onHoldNotification = safeHoldNotification,
                                // v2.0.6: プレビュー用の仮の通知カードは編集モード中（layoutEditMode）で
                                //   通知が無いときだけ渡す（通常のプレビュー表示では通知カードを出さない）。
                                previewDummyNotifications = if (isPreview && layoutEditMode && previewDummyNotification != null) {
                                    listOf(previewDummyNotification)
                                } else {
                                    emptyList()
                                },
                                // v2.0.0 / v2.0.7: ウィジェットの表示解決結果（横画面用）と RSS ニュース
                                effectiveWidgets = landscapeWidgetSet.display,
                                news = news,
                                newsSettings = newsSettings,
                                onRefreshNews = safeRefreshNews,
                                onOpenNewsArticle = safeOpenNews,
                                // v2.0.2: 統合1枠と、横画面での自由配置編集（横画面用の設定・コールバック）
                                combinedCharging = combinedCharging,
                                combinedChargingCells = landscapeWidgetSet.combinedChargingCells,
                                canEditLayout = canEditLayout,
                                layoutEditMode = layoutEditMode,
                                onUpdateLayout = updateLayout,
                                onResizeWidget = resizeWidgetCallbackLandscape,
                                // v2.0.3: 横画面でもスナップ・クイックパネル・重なり順・Undo を使う
                                snapEnabled = layout.snapEnabled,
                                onBeginEdit = beginLayoutEdit,
                                onUpdateWidget = updateWidgetCallbackLandscape,
                                onBringToFront = bringWidgetToFrontLandscape,
                                onSendToBack = sendWidgetToBackLandscape,
                                onEditScroll = { id, delta ->
                                    if (id == WidgetId.NOTIFICATION && landscapeNotificationScroll.maxValue > 0) {
                                        if (delta != 0f) {
                                            landscapeNotificationScroll.dispatchRawDelta(delta)
                                        }
                                        true
                                    } else {
                                        false
                                    }
                                },
                                onWidgetTap = onWidgetTap,
                                onOpenWidgetSettings = onOpenWidgetSettings?.let { cb ->
                                    { id -> cb(activeDefinition.id, id) }
                                },
                                // v2.1.17: カードの合体（ウィジェットスタック）
                                onMoveStack = moveStackCallbackLandscape,
                                onMergeDrop = mergeDropCallbackLandscape,
                                onDetachFromStack = detachFromStackCallbackLandscape,
                                onToggleStackEnabled = toggleStackEnabled,
                                renderWidget = { id, cfg ->
                                    renderWidget(
                                        id,
                                        cfg,
                                        true,
                                        // v2.0.10: 横画面も固定の 96dp ではなく、横画面の通知表示領域の
                                        //   目安（右ペインの高さの36%）を使う。実際の残り高さは
                                        //   NotificationCardSlot が見えている下端から詰める。
                                        OrientationLayout.notificationViewportDp(contentMaxHeightDp).dp,
                                        landscapeWidgetSet.combinedChargingVisible,
                                        landscapeWidgetSet.combinedChargingCells,
                                        landscapeWidgetSet.showNewsTicker,
                                        landscapeNotificationScroll,
                                        // v2.1.6: 幅の基準は横画面の既定幅（46%前後）。
                                        // v2.1.12: 自由配置キャンバスの枠内余白（スケール連動）。
                                        WidgetFrameParams(
                                            widthBaselinePercent = LayoutConfig.defaultWidthFor(id, landscape = true),
                                            framePadding = 6.dp,
                                            // v2.3.18: 音楽ウィジェットが描画されていないときの提供元フォールバック。
                                            musicVisible = landscapeWidgetSet.showMediaBand
                                        )
                                    )
                                }
                            )
                        } else {
                            val preset = layout.preset
                            val customPreset = preset == LayoutPreset.CUSTOM
                            val freeCanvas = customPreset && layout.freePlacement
                            val tickerAnchoredAtBottom = !freeCanvas && showNewsTicker && !customPreset
                            val flowWidgets = displayWidgets.filter { w ->
                                if (!w.visible) false
                                else if (freeCanvas) false
                                // v2.0.5: 通知カードは独立ウィジェット（NOTIFICATION）として
                                //   自由配置キャンバスか、従来どおり画面下部の通知スロットへ描く。
                                else if (w.id == WidgetId.NOTIFICATION) false
                                else if (w.id == WidgetId.NEWS_TICKER && tickerAnchoredAtBottom) false
                                else true
                            }

                            // 画面の高さが足りない端末ではニュースカードを一段詰めて、ほかの要素と重なりにくくする。
                            val compactPortraitWidgets = nominalContentHeightDp < 820f

                            val statusBadgeRow: @Composable () -> Unit = {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val statusText = chargeStatusLabel(battery)
                                    Surface(
                                        color = cardColors.pillContainer,
                                        shape = CircleShape
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            if (battery.isCharging || battery.isFull || battery.isBypassPower) {
                                                Icon(
                                                    imageVector = AppIcons.Bolt,
                                                    contentDescription = null,
                                                    tint = cardColors.accent,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                            }
                                            Text(
                                                text = statusText,
                                                color = cardColors.title,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }

                            val renderNotifications: @Composable (Boolean, Dp) -> Unit = { attach, viewport ->
                                // v2.1.22: 通知カード描画は ScreensaverNotificationCard（ScreensaverWidgetCard.kt）へ切り出した。
                                ScreensaverNotificationCard(
                                    notifWidget = displayWidgetById[WidgetId.NOTIFICATION],
                                    attachToMedia = attach,
                                    viewport = viewport,
                                    notifications = notifications,
                                    heldNotifications = heldNotifications,
                                    previewDummyNotification = previewDummyNotification,
                                    customPreset = customPreset,
                                    layoutEditMode = layoutEditMode,
                                    editModeActionsBlocked = editModeActionsBlocked,
                                    onWidgetTap = onWidgetTap,
                                    containerColor = cardContainerColor,
                                    cardColors = cardColors,
                                    iconColorMode = settings.notificationIconColorMode,
                                    onDismissNotification = onDismissNotification,
                                    onOpenNotification = onOpenNotification,
                                    onHoldNotification = onHoldNotification
                                )
                            }

                            if (freeCanvas) {
                                // Custom（自由配置）: 画面の幅・高さに対する割合（%）の位置に各ウィジェットを置く。
                                val portraitEditMode = layoutEditMode && canEditLayout
                                // v2.1.1: 編集モード中も、表示 ON のパーツだけをキャンバスに描く
                                //   （非表示のカードは編集画面でも描かない）。
                                // v2.1.25: 通知も保留通知も0件のときは、通常表示では通知ウィジェットを
                                //   キャンバスへ渡さない（スタックのメンバーから外す）。ニュース＋通知の
                                //   スタックでも、通知が無い間はニュース1枚だけになり、スワイプしても
                                //   空の通知カードに切り替わらない。通知が1件以上ある・保留中の通知が
                                //   ある（保留件数をカードに表示する）・レイアウト編集モード（仮通知カードを
                                //   表示・編集する）のときは従来どおり通知ウィジェットを残す。
                                val hasNotificationToDisplay =
                                    notifications.isNotEmpty() || heldNotifications.isNotEmpty()
                                val portraitCanvasWidgets = displayWidgets.filter { widget ->
                                    widget.visible && (
                                        widget.id != WidgetId.NOTIFICATION ||
                                            hasNotificationToDisplay ||
                                            portraitEditMode
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .offset(x = offsetX, y = offsetY)
                                ) {
                                    FreeWidgetCanvas(
                                        widgets = portraitCanvasWidgets,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            // v2.1.11: 画面上端寄りにも置けるよう、上余白を 34dp から 4dp に縮小
                                            //   （最小限の安全域のみ確保）。
                                            .padding(top = 4.dp, bottom = 4.dp),
                                        editMode = portraitEditMode,
                                        orientation = FreeCanvasOrientation.PORTRAIT,
                                        snapEnabled = layout.snapEnabled,
                                        onWidgetTap = onWidgetTap,
                                        onOpenWidgetSettings = onOpenWidgetSettings?.let { cb ->
                                            { id -> cb(activeDefinition.id, id) }
                                        },
                                        // v2.1.17: カードの合体（ウィジェットスタック）
                                        stacks = layout.stacks(false),
                                        stackEnabled = layout.stackEnabled,
                                        onMoveStack = moveStackCallbackPortrait,
                                        onMergeDrop = mergeDropCallbackPortrait,
                                        onDetachFromStack = detachFromStackCallbackPortrait,
                                        onToggleStackEnabled = toggleStackEnabled,
                                        // v2.0.10: 通知リストの表示高さの上限（px）。
                                        notificationViewportMaxPx = with(LocalDensity.current) {
                                            notificationViewport.toPx()
                                        },
                                        // v2.2.6: 通知の件数・内容の変化をスタックの再計測へ伝える。
                                        stackContentRevision = stackRevision,
                                        onBeginEdit = beginLayoutEdit,
                                        onMoveWidget = if (updateLayout != null) { id, xPct, yPct ->
                                            updateLayout.invoke { current ->
                                                current.withConfig(
                                                    id,
                                                    current.config(id, landscape = false).withPosition(xPct, yPct),
                                                    landscape = false
                                                )
                                            }
                                        } else null,
                                        onResizeWidget = resizeWidgetCallbackPortrait,
                                        onUpdateWidget = updateWidgetCallbackPortrait,
                                        onBringToFront = bringWidgetToFrontPortrait,
                                        onSendToBack = sendWidgetToBackPortrait,
                                        // v2.0.8: 編集モード中の縦スワイプでも通知カードの中身をスクロールできるように。
                                        // v2.0.10: スクロールできる通知（maxValue > 0）のときだけ true を返す。
                                        //   スクロールしきっていて動かせないときは false にして、
                                        //   選択中のウィジェットなら移動ドラッグに使えるようにする。
                                        onEditScroll = { id, delta ->
                                            if (id == WidgetId.NOTIFICATION && portraitNotificationScroll.maxValue > 0) {
                                                if (delta != 0f) {
                                                    portraitNotificationScroll.dispatchRawDelta(delta)
                                                }
                                                true
                                            } else {
                                                false
                                            }
                                        }
                                    ) { id, cfg ->
                                        renderWidget(
                                            id,
                                            cfg,
                                            compactPortraitWidgets,
                                            notificationViewport,
                                            portraitWidgetSet.combinedChargingVisible,
                                            portraitWidgetSet.combinedChargingCells,
                                            portraitWidgetSet.showNewsTicker,
                                            portraitNotificationScroll,
                                            // v2.1.6: 幅の基準は縦画面の既定幅（100%／音楽96%・ニュース94%）。
                                            // v2.1.12: 自由配置キャンバスの枠内余白（スケール連動）。
                                            WidgetFrameParams(
                                                widthBaselinePercent = LayoutConfig.defaultWidthFor(id, landscape = false),
                                                framePadding = 6.dp,
                                                // v2.3.18: 音楽ウィジェットが描画されていないときの提供元フォールバック。
                                                musicVisible = portraitWidgetSet.showMediaBand
                                            )
                                        )
                                    }
                                }
                            } else {
                                // v2.0.10: 画面下部に固定するニューステロップ（30dp）のぶんだけ、
                                //   通知リストのスクロール領域の下端を上にずらす（テロップの裏に
                                //   最後のカードが隠れたまま見えなくなるのを防ぐ）。
                                val inheritedBottomLimit = LocalNotificationBottomLimitPx.current
                                val tickerReservePx = with(LocalDensity.current) {
                                    if (tickerAnchoredAtBottom) 30.dp.toPx() else 0f
                                }
                                val flowBottomLimit = if (inheritedBottomLimit == Float.MAX_VALUE) {
                                    inheritedBottomLimit
                                } else {
                                    inheritedBottomLimit - tickerReservePx
                                }
                                CompositionLocalProvider(
                                    LocalNotificationBottomLimitPx provides flowBottomLimit
                                ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .offset(x = offsetX, y = offsetY)
                                        .padding(bottom = if (tickerAnchoredAtBottom) 30.dp else 0.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    // v2.0.2: 統合1枠の左側に充電状態が入っているときは、
                                    // 右上の別バッジは出さない（充電関連を1枠にまとめる）。
                                    if (!combinedChargingStatusCovered) {
                                        statusBadgeRow()
                                    }

                                    if (preset == LayoutPreset.DASHBOARD) {
                                        // Dashboard（v2.1.9で Standard を統合）: v1.x までと同じ余白配分（上下の Spacer の重み）を保つ。
                                        Spacer(modifier = Modifier.weight(screensaverSpacers.top))
                                        flowWidgets.forEach { widget ->
                                            key(widget.id) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        // v2.1.14: ここは配置専用。カードタップの clickable は
                                                        //   実際のカード枠（renderWidget 内）に付け、左右の余白では開かない。
                                                        .testTag("widgetRow_${widget.id.name}"),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    renderWidget(
                                                        widget.id,
                                                        widget.config,
                                                        compactPortraitWidgets,
                                                        notificationViewport,
                                                        portraitWidgetSet.combinedChargingVisible,
                                                        portraitWidgetSet.combinedChargingCells,
                                                        portraitWidgetSet.showNewsTicker,
                                                        null,
                                                        // v2.1.6: 幅の基準。組み込みプリセットは 100%（既定設定）のまま。
                                                        WidgetFrameParams(
                                                            widthBaselinePercent = if (customPreset) {
                                                                LayoutConfig.defaultWidthFor(widget.id, landscape = false)
                                                            } else {
                                                                WidgetConfig.DEFAULT_WIDTH
                                                            },
                                                            onCardTap = if (!layoutEditMode) {
                                                                onWidgetTap?.let { tap -> { tap(widget.id) } }
                                                            } else null,
                                                            // v2.3.18: 音楽ウィジェットが描画されていないときの提供元フォールバック。
                                                            musicVisible = portraitWidgetSet.showMediaBand
                                                        )
                                                    )
                                                }
                                            }
                                            when (widget.id) {
                                                WidgetId.CLOCK -> Spacer(
                                                    modifier = Modifier.weight(screensaverSpacers.afterClock)
                                                )
                                                WidgetId.BATTERY -> {
                                                    if (combinedCharging) {
                                                        Spacer(
                                                            modifier = Modifier.weight(
                                                                screensaverSpacers.afterBattery +
                                                                    screensaverSpacers.afterEstimate
                                                            )
                                                        )
                                                    } else if (showChargingWidget) {
                                                        Spacer(modifier = Modifier.height(8.dp))
                                                    } else {
                                                        Spacer(
                                                            modifier = Modifier.weight(
                                                                screensaverSpacers.afterBattery +
                                                                    screensaverSpacers.afterEstimate
                                                            )
                                                        )
                                                    }
                                                }
                                                WidgetId.CHARGING -> Spacer(
                                                    modifier = Modifier.weight(
                                                        screensaverSpacers.afterBattery +
                                                            screensaverSpacers.afterEstimate
                                                    )
                                                )
                                                else -> Unit
                                            }
                                        }
                                        renderNotifications(showMediaBand, notificationViewport)
                                        Spacer(modifier = Modifier.weight(screensaverSpacers.bottom))
                                    } else {
                                        // Music / Minimal / Custom（縦並び）
                                        Spacer(modifier = Modifier.height(6.dp))
                                        flowWidgets.forEach { widget ->
                                            key(widget.id) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        // v2.1.14: ここは配置専用。カードタップの clickable は
                                                        //   実際のカード枠（renderWidget 内）に付け、左右の余白では開かない。
                                                        .testTag("widgetRow_${widget.id.name}"),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    renderWidget(
                                                        widget.id,
                                                        widget.config,
                                                        compactPortraitWidgets,
                                                        notificationViewport,
                                                        portraitWidgetSet.combinedChargingVisible,
                                                        portraitWidgetSet.combinedChargingCells,
                                                        portraitWidgetSet.showNewsTicker,
                                                        null,
                                                        // v2.1.6: 幅の基準。組み込みプリセットは 100%（既定設定）のまま。
                                                        WidgetFrameParams(
                                                            widthBaselinePercent = if (customPreset) {
                                                                LayoutConfig.defaultWidthFor(widget.id, landscape = false)
                                                            } else {
                                                                WidgetConfig.DEFAULT_WIDTH
                                                            },
                                                            onCardTap = if (!layoutEditMode) {
                                                                onWidgetTap?.let { tap -> { tap(widget.id) } }
                                                            } else null,
                                                            // v2.3.18: 音楽ウィジェットが描画されていないときの提供元フォールバック。
                                                            musicVisible = portraitWidgetSet.showMediaBand
                                                        )
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(10.dp))
                                        }
                                        Spacer(modifier = Modifier.weight(1f))
                                        renderNotifications(showMediaBand, notificationViewport)
                                    }
                                }
                                }

                                if (tickerAnchoredAtBottom) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            // v2.1.14: ここは配置専用。タップ判定は実際のテロップ幅に限定する。
                                            .testTag("widgetRow_NEWS_TICKER"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        val tickerCfg = widgetConfigOf(WidgetId.NEWS_TICKER)
                                        val tickerCaps = WidgetRegistry.capabilities(WidgetId.NEWS_TICKER)
                                        val tickerWidthFraction = if (tickerCaps.canAdjustWidth) {
                                            tickerCfg.widthFraction
                                        } else 1f
                                        // v2.1.22: プレビューのカードタップは前面層で受け止める。
                                        //   内部の記事タップ（ニュースを開く）は editModeActionsBlocked で止める。
                                        Box {
                                            NewsTickerWidget(
                                                articles = news.ticker,
                                                colors = newsColors,
                                                onOpen = safeOpenNews,
                                                modifier = Modifier
                                                    .fillMaxWidth(tickerWidthFraction)
                                                    .testTag("widgetCard_NEWS_TICKER"),
                                                speedDpPerSec = newsSettings.safeTickerSpeed.toFloat()
                                            )
                                            if (onWidgetTap != null && !layoutEditMode) {
                                                Box(
                                                    modifier = Modifier
                                                        .matchParentSize()
                                                        .testTag("newsTickerPreviewTapLayer")
                                                        .clickable(
                                                            interactionSource = remember { MutableInteractionSource() },
                                                            indication = null
                                                        ) { onWidgetTap?.invoke(WidgetId.NEWS_TICKER) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                }
                        }
                        }
            }
                } else {
                    val screenShared = ClockPlayerTransition(clockSharedRoot, this)
            PlayerMode(
                settings = settings,
                battery = battery,
                media = media,
                timeText = remember(minuteMillis, timeFormatter) {
                    timeFormatter.format(Date(minuteMillis))
                },
                lyrics = PlayerLyricsInfo(
                    lines = lyricLines,
                    loading = lyricsLoading,
                    provider = lyricProvider,
                    attributionVisible = lyricsAttributionVisible,
                    attributionLabel = lyricAttributionLabel,
                    attributionLinks = lyricAttributionLinks,
                    attributionStack = lyricAttributionStack
                ),
                timingOffsetMs = lyricsTimingOffsetMs,
                positionTickMs = positionTickMs,
                baseAlpha = baseAlpha,
                shiftX = offsetX,
                shiftY = offsetY,
                artFilter = zoomArtFilter,
                visualizer = visualizerMonitor,
                backProgress = playerBack.value,
                onClose = { playerModeVisible = false },
                // v1.7.7: プレーヤーモードでも、空いている部分のタップでスクリーンセーバーを閉じる。
                //   依頼：「音楽プレーヤーモードでも空いてる部分タップしたらロック画面がつくようにして」。
                //   本番（ChargeDreamService）は `finish()` でスクリーンセーバーを閉じてロック画面が点く。
                //   プレビューは通常画面と同じく操作ボタンの表示切替（タップだけで終了させない）。
                onBackgroundTap = {
                    if (isPreview) {
                        showOverlayControls = !showOverlayControls
                    } else {
                        onClose()
                    }
                },
                onPreviousTrack = onPreviousTrack,
                onTogglePlayPause = onTogglePlayPause,
                onNextTrack = onNextTrack,
                onSeekTo = onSeekTo,
                onAttributionClick = { _ -> if (!editModeActionsBlocked) lyricProviderSheetVisible = true },
                onTimingChange = onSetTrackTimingOffset,
                onTimingReset = onClearTrackTimingOffset,
                playerModes = playerModes,
                onToggleShuffle = { MediaSessionHolder.toggleShuffle() },
                onCycleRepeat = { MediaSessionHolder.cycleRepeat() },
                screenShared = screenShared,
                jacketFlight = jacketFlight,
                artAlpha = jacketAlpha,
                timingSaved = TrackTiming.hasSavedOffset(
                    savedOffsets = trackTimingOffsets,
                    title = media.title,
                    artist = media.artist
                ),
                // v1.9.1: 横向きの「曲」タブで、通知が無いときは左ペインをジャケットに使う
                hasNotifications = notifications.isNotEmpty() || heldNotifications.isNotEmpty(),
                notificationSlot = { slotModifier ->
                    PlayerNotificationArea(
                        cards = notifications,
                        heldCount = heldNotifications.size,
                        containerColor = cardContainerColor,
                        badgeColor = cardColors.badge,
                        onBadgeColor = cardColors.onBadge,
                        titleColor = cardColors.title,
                        bodyColor = cardColors.secondary,
                        dividerColor = cardColors.subtle,
                        iconColorMode = settings.notificationIconColorMode,
                        onDismiss = onDismissNotification,
                        onOpen = onOpenNotification,
                        onHold = onHoldNotification,
                        modifier = slotModifier
                    )
                }
            )
                }
                }

            // v1.9.6: 開閉のあいだだけ、部品の **1組** を最前面で運ぶ層。
            //   通常画面側・プレーヤー側の実物（ジャケット・曲名/歌手名・操作バーの3ボタン）は
            //   alpha = 0 で隠してあるので、この1組だけが開始の位置から到着の位置へ移動・拡大縮小する。
            //   座標はウィンドウ座標で記録しているので、縦向きの縮小枠（portraitFrame）の中でも
            //   同じ場所に描ける。
            JacketFlightOverlay(
                flight = jacketFlight,
                image = remember(zoomArt) { zoomArt?.asImageBitmap() },
                colorFilter = zoomArtFilter,
                title = media.title,
                artist = media.artist,
                isPlaying = media.isPlaying,
                style = FlightOverlayStyle(
                    clockTitle = primaryColor,
                    clockArtist = secondaryColor,
                    clockIcon = clockTransport.sideIcon,
                    clockPlayContainer = clockTransport.playContainer,
                    clockPlayIcon = clockTransport.playIcon,
                    sideContainer = clockTransport.sideContainer
                ),
                modifier = Modifier.matchParentSize()
            )

            // タップ時のみ表示される控えめな操作ボタン
            //   v1.9.4: 余白を通常画面側へ移したので、ここでも同じ余白の中に置く
            //   （以前と同じ場所に出す）。
            // v2.4.0: 操作ボタンの列（編集バー・通常の操作ボタンで共通）。
            //   編集モードでは上部の浮動編集バー（[FloatingDismissPanelHost]）に、通常は左上の
            //   控えめなボタン列に並べる。
            val barContentColor = if (layoutEditMode) {
                Color.White.copy(alpha = 0.95f)
            } else {
                // v2.4.1: 通常時の操作ボタンは薄い半透明カード（濃いスモーク）の上に載るので、
                //   背面が明るくても暗くてもはっきり読めるコントラストにする。
                Color.White.copy(alpha = 0.92f)
            }
            // v2.3.11: 縦画面（幅360dp前後）では ✓・元に戻す・スナップ・合体・？使い方・＋・⚙・× が
            //   1行に収まらず、右端の歯車が潰れて×が画面外に切れていた（実機報告
            //   「上の方の枠が合ってない感じ スペースが空いてる」）。
            //   ボタンをリストに貯め、編集モードでは幅に合わせて自動で折り返す FlowRow に並べる
            //   （横画面など幅が足りるときは1行、縦画面では2段）。個々のボタンは縮めず、
            //   44dp のタップ領域を保証するので、どのボタンも潰れず切れず押せる。
            val barItems = buildList<@Composable () -> Unit> {
                    if (previewEditPencilVisible || (layoutEditAvailable && activeDefinition.kind == LayoutEntryKind.SAVED &&
                        !activeDefinition.isUserPreset && !activeResolution.scheduled
                    )) {
                        // v2.0.1: 編集モードの切替。
                        // v2.1.4: 保存済みレイアウトならプリセットベースでも鉛筆ボタンを表示し、
                        //   押したときに自然に Custom 配置へ切り替えて編集に入れるようにした
                        //   （組み込みプリセットの閲覧プレビューは onUpdateLayout が null なので出ない）。
                        // v2.5.10: プレビュー画面の鉛筆（「配置を編集」）からも、その場でドラッグ配置編集モードに入れる。
                        add {
                            IconButton(
                                onClick = {
                                    if (layoutEditMode) {
                                        layoutEditMode = false
                                        editingLayoutId = null
                                        layoutUndoSnapshot = null
                                        showOverlayControls = true
                                    } else {
                                        // v2.5.10: プレビューから鉛筆で入るときは、まずこの場の編集許可を開く
                                        //   （開いた直後は閲覧のみ＝layoutEditAvailable=false のため）。
                                        val pencilEntry = !layoutEditAvailable && previewEditPencilVisible
                                        if (pencilEntry) previewPencilEditRequested = true
                                        if (canEditLayout || (pencilEntry && layoutConfigEditable)) {
                                            layoutEditMode = true
                                            editingLayoutId = activeDefinition.id
                                            layoutEditGuideDismissed = false
                                            layoutEditGuideForceShow = false
                                            layoutEditGuideNeverShow = LayoutEditGuideStore.isNeverShow(context)
                                            showOverlayControls = true
                                        } else {
                                            layoutUndoSnapshot = null
                                            pendingLayoutEdit = true
                                            showOverlayControls = true
                                            updateLayout?.invoke { current ->
                                                LayoutConfig.enterCustomEditing(
                                                    current = current,
                                                    showClock = settings.showClock,
                                                    showDate = settings.showDate,
                                                    showBattery = settings.showBattery,
                                                    showChargeEstimate = settings.showChargeEstimate,
                                                    showTemperature = settings.showTemperature,
                                                    showPowerWatt = settings.showPowerWatt,
                                                    showVoltage = settings.showVoltage,
                                                    showChargeSpeed = settings.showChargeSpeed,
                                                    showMedia = settings.showMedia,
                                                    showLyrics = settings.showLyrics
                                                )
                                            }
                                        }
                                    }
                                },
                                shapes = IconButtonDefaults.shapes(),
                                modifier = if (layoutEditMode) Modifier.size(44.dp) else Modifier
                            ) {
                                Icon(
                                    imageVector = if (layoutEditMode) Icons.Rounded.Check else Icons.Rounded.Edit,
                                    contentDescription = if (layoutEditMode) {
                                        "レイアウト編集を完了"
                                    } else {
                                        "配置を編集"
                                    },
                                    tint = if (layoutEditMode) accentColor else barContentColor
                                )
                            }
                        }
                    }
                    if (layoutEditMode && canEditLayout && undoLayoutEdit != null) {
                        add { EditTopPill(text = "元に戻す", onClick = undoLayoutEdit, compact = true) }
                    }
                    if (layoutEditMode && canEditLayout && toggleSnapEnabled != null) {
                        add {
                            EditTopPill(
                                text = if (layout.snapEnabled) "スナップ ON" else "スナップ OFF",
                                active = layout.snapEnabled,
                                onClick = toggleSnapEnabled,
                                compact = true
                            )
                        }
                    }
                    // v2.1.17: 「カードを重ねて合体（スタック）」の ON/OFF（編集モード上部バー）。
                    if (layoutEditMode && canEditLayout && toggleStackEnabled != null) {
                        add {
                            EditTopPill(
                                text = if (layout.stackEnabled) "合体 ON" else "合体 OFF",
                                active = layout.stackEnabled,
                                onClick = toggleStackEnabled,
                                compact = true
                            )
                        }
                    }
                    // v2.1.17: 「次回から表示しない」を選んだ後でも、その回だけ説明カードを再表示する。
                    if (layoutEditMode && canEditLayout) {
                        add {
                            EditTopPill(
                                text = "使い方",
                                onClick = {
                                    layoutEditGuideDismissed = false
                                    layoutEditGuideForceShow = true
                                    layoutEditGuideDialogOpen = false
                                },
                                compact = true
                            )
                        }
                    }
                    // v2.1.1: 非表示のパーツを追加する「＋」ボタン（編集モード上部バー）。
                    if (layoutEditMode && canEditLayout && onAddLayoutWidget != null) {
                        add {
                            IconButton(
                                onClick = { addWidgetDialogOpen = true },
                                shapes = IconButtonDefaults.shapes(),
                                modifier = Modifier.size(44.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = "非表示のパーツを追加",
                                    tint = accentColor
                                )
                            }
                        }
                    }
                    // v2.0.9: 自動切替でいま出ているレイアウトをさりげなく表示する。
                    val activeScheduleBand = activeResolution.band
                    if (activeResolution.scheduled && activeScheduleBand != null) {
                        add {
                            EditTopPill(
                                text = "自動切替: ${activeDefinition.name}（${LayoutTimeBandRules.rangeText(activeScheduleBand)}）",
                                active = true,
                                compact = layoutEditMode
                            )
                        }
                    } else if (layoutEditMode &&
                        layoutPlan.scheduleEnabled && layoutPlan.bands.isNotEmpty()
                    ) {
                        add { EditTopPill(text = "自動切替を一時停止", active = false, compact = true) }
                    }
                    add {
                        IconButton(
                            onClick = onOpenSettings,
                            shapes = IconButtonDefaults.shapes(),
                            modifier = if (layoutEditMode) Modifier.size(44.dp) else Modifier
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "設定",
                                tint = barContentColor
                            )
                        }
                    }
                    if (isPreview) {
                        add {
                            IconButton(
                                onClick = onClose,
                                shapes = IconButtonDefaults.shapes(),
                                modifier = if (layoutEditMode) Modifier.size(44.dp) else Modifier
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "終了",
                                    tint = barContentColor
                                )
                            }
                        }
                    }
                }
            // v2.4.0: 編集モードの上部バーは、浮動パネル共通のホストに載せる。
            //   - 初期位置：安全領域（インカメ・ステータスバー）の内側、左右 24dp・上 4dp
            //   - ドラッグで画面内の好きな位置へ移動（上下左右）
            //   - 左右・上へ勢いよく投げる（または端を越えて引っ張る）と画面端へ隠れる
            //   - 隠れたら端の小さなつまみをタップ／内側へスワイプで戻る
            //   - 編集モードを抜けるとホストごと消えるので、次に開いたときは必ず表示から始まる
            if (layoutEditMode) {
                val floatingDensity = LocalDensity.current
                val safeEdges = rememberFloatingSafeEdges()
                FloatingDismissPanelHost(
                    resetKey = layoutEditMode,
                    enabled = true,
                    safe = safeEdges,
                    panelWidth = { containerWidth, safe ->
                        // v2.3.11: キャンバス（カード）の左右端と揃える（左右 24dp の内側）。
                        (containerWidth - safe.left - safe.right -
                            with(floatingDensity) { 48.dp.toPx() }).coerceAtLeast(1f)
                    },
                    defaultPosition = { _, _, _, _, safe ->
                        // v2.4.0: インカメに被らないよう、上端は安全領域（displayCutout／statusBars）
                        //   の内側から 4dp 下げた位置を初期配置にする。
                        (safe.left + with(floatingDensity) { 24.dp.toPx() }) to
                            (safe.top + with(floatingDensity) { 4.dp.toPx() })
                    },
                    handleTag = "editBarHandle",
                    handleLabel = "編集バーを表示"
                ) {
                    // v2.3.16: 編集バーの地色・角丸・余白をトークンへ揃えた
                    //   （角丸 26 → 28 = CcRadius.Large、余白 6/3 → 8/4、地色 = CcColor.EditBarSurface）。
                    // v2.3.10: 配置編集モード中は、上部の操作バーを不透明寄りのスモーク色の
                    //   フローティングピル（角丸＋薄い縁取り）に載せる。
                    val barShape = RoundedCornerShape(CcRadius.Large)
                    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides CcTouch.CompactMin) {
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(CcColor.EditBarSurface.copy(alpha = CcAlpha.Smoke), barShape)
                                .border(1.dp, Color.White.copy(alpha = 0.22f), barShape)
                                .padding(horizontal = CcSpace.S, vertical = CcSpace.XS),
                            horizontalArrangement = Arrangement.spacedBy(CcSpace.XS),
                            verticalArrangement = Arrangement.spacedBy(CcSpace.Hair)
                        ) {
                            barItems.forEach { item -> item() }
                        }
                    }
                }
            } else {
                // タップ時のみ表示される控えめな操作ボタン
                // v2.4.1: 左上の操作アイコン列（✎ 編集・⚙ 設定・× 閉じる など）を、薄い半透明カード
                //   （フローティングピル）にまとめて見やすく・押しやすくする（依頼
                //   「左上の設定とかの部分は薄いカードにまとめたら見やすいかもね」）。
                //   ・地は濃いスモークの半透明、枠線は Surface の border 引数で 1dp に描く（外付け
                //     border だとタップ領域の外側に描かれて二重枠ズレになるため）。
                //   ・ボタンは最小タップ領域 44dp に揃える（CcTouch.CompactMin）。
                //   ・位置は安全領域の内側の左上すみ寄り（上 36dp・左 24dp → 上 4dp・左 8dp）へ寄せ、
                //     カード幅も詰めることで、横画面で背面の「72%」などの数字と丸被りしにくくする。
                AnimatedVisibility(
                    visible = showOverlayControls,
                    enter = fadeIn(tween(200.motionMillis())),
                    exit = fadeOut(tween(300.motionMillis())),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .safeDrawingPadding()
                        .padding(start = 8.dp, top = 4.dp)
                ) {
                    Surface(
                        color = CcColor.EditBarSurface.copy(alpha = 0.55f),
                        contentColor = Color.White,
                        shape = RoundedCornerShape(CcRadius.Large),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)),
                        modifier = Modifier.testTag("overlayControlPill")
                    ) {
                        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides CcTouch.CompactMin) {
                            Row(
                                modifier = Modifier.padding(horizontal = CcSpace.XS, vertical = CcSpace.Hair),
                                horizontalArrangement = Arrangement.spacedBy(0.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                barItems.forEach { item -> item() }
                            }
                        }
                    }
                }
            }

            // v2.0.1: 配置編集モード中のお知らせ（v2.0.3 で操作を更新）
            // v2.0.4: 左上の操作ボタン（元に戻す・スナップ・鉛筆/設定など）と重ならないよう、
            //   ボタン行（上 36dp ＋ 48dp）の下までずらす。
            // v2.0.5: 時計に被って見づらいという声を受け、右端の「×」でこの案内カードを
            //   閉じられるようにした（編集モードに入り直すと再表示）。
            if (isPreview && layoutEditMode && canEditLayout && !layoutEditGuideDismissed &&
                (!layoutEditGuideNeverShow || layoutEditGuideForceShow)
            ) {
                // v2.4.0: 編集の案内カードも他の操作カードと同じく、ドラッグ移動と投げ消し
                //   （上下左右の端へ隠す）・つまみで再表示に対応する。上部バーのすぐ下から始める
                //   （バーがインカメを避けて下がったぶん、案内カードも 94→108dp に下げる）。
                //   つまみは上部バーと重ならないよう、画面端の 75% 位置に出す。
                val guideDensity = LocalDensity.current
                val guideSafeEdges = rememberFloatingSafeEdges()
                FloatingDismissPanelHost(
                    resetKey = layoutEditMode,
                    enabled = true,
                    safe = guideSafeEdges,
                    panelWidth = { containerWidth, safe ->
                        (containerWidth - safe.left - safe.right -
                            with(guideDensity) { 32.dp.toPx() }).coerceAtLeast(1f)
                    },
                    defaultPosition = { _, _, _, _, safe ->
                        (safe.left + with(guideDensity) { 16.dp.toPx() }) to
                            (safe.top + with(guideDensity) { 108.dp.toPx() })
                    },
                    handleTag = "editGuideHandle",
                    handleCrossFraction = 0.75f,
                    handleLabel = "編集の案内を表示"
                ) {
                    Surface(
                        color = Color.Black.copy(alpha = 0.82f),
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                        modifier = Modifier.padding(start = CcSpace.L, end = CcSpace.XS, top = CcSpace.XS, bottom = CcSpace.XS),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "タップで選択・ドラッグで移動・重ねて合体・端のハンドルでサイズ変更",
                            color = Color.White,
                            fontSize = CcType.Caption.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = CcSpace.XS)
                        )
                        // 案内カードの右上（右端）の「×」ボタン。タップで確認ポップアップを出す。
                        // v2.3.16: 36dp → 44dp（最小タップ領域）。
                        IconButton(
                            onClick = { layoutEditGuideDialogOpen = true },
                            shapes = IconButtonDefaults.shapes(),
                            modifier = Modifier.size(CcTouch.CompactMin)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "編集の案内を閉じる",
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    }
                }
            }

            // v2.1.17: 説明カードの「×」を押したときの確認ポップアップ（M3E AlertDialog）。
            if (layoutEditGuideDialogOpen) {
                AlertDialog(
                    onDismissRequest = { layoutEditGuideDialogOpen = false },
                    title = {
                        Text(
                            text = "この説明を閉じますか？",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold
                        )
                    },
                    text = {
                        Text(
                            text = "次回から表示しないようにしますか？",
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                layoutEditGuideDialogOpen = false
                                layoutEditGuideDismissed = true
                                layoutEditGuideForceShow = false
                                layoutEditGuideNeverShow = true
                                LayoutEditGuideStore.setNeverShow(context, true)
                            },
                            shapes = ButtonDefaults.shapes()
                        ) { Text("次回から表示しない") }
                    },
                    dismissButton = {
                        TextButton(
                            onClick = {
                                layoutEditGuideDialogOpen = false
                                layoutEditGuideDismissed = true
                                layoutEditGuideForceShow = false
                            },
                            shapes = ButtonDefaults.shapes()
                        ) { Text("今回だけ閉じる") }
                    }
                )
            }

            // v2.1.1: 非表示のパーツを選んでキャンバスへ追加（表示 ON）するダイアログ。
            if (addWidgetDialogOpen && layoutEditMode && canEditLayout && onAddLayoutWidget != null) {
                val editConfiguration = LocalConfiguration.current
                val editingLandscape = settings.allowLandscape &&
                    editConfiguration.orientation == Configuration.ORIENTATION_LANDSCAPE
                val editingDisplay = if (editingLandscape) {
                    landscapeWidgetSet.display
                } else {
                    portraitWidgetSet.display
                }
                val shownIds = editingDisplay.filter { it.visible }.map { it.id }.toSet()
                // 統合充電枠（COMBINED）のときは CHARGING は BATTERY の枠に合わさるので、
                // 別パーツとしては追加候補に出さない。
                val hiddenWidgets = WidgetId.ACTIVE.filter {
                    it !in shownIds && !(combinedCharging && it == WidgetId.CHARGING)
                }
                AlertDialog(
                    onDismissRequest = { addWidgetDialogOpen = false },
                    title = { Text("非表示のパーツを追加") },
                    text = {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                        ) {
                            if (hiddenWidgets.isEmpty()) {
                                Text(
                                    text = "追加できるパーツはありません",
                                    fontSize = 13.sp
                                )
                            } else {
                                hiddenWidgets.forEach { id ->
                                    Surface(
                                        onClick = {
                                            beginLayoutEdit()
                                            onAddLayoutWidget.invoke(activeDefinition.id, id, editingLandscape)
                                            addWidgetDialogOpen = false
                                        },
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 3.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                            Text(
                                                text = id.title,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { addWidgetDialogOpen = false }, shapes = ButtonDefaults.shapes()) { Text("閉じる") }
                    }
                )
            }

            // v2.2.5: 歌詞提供元の切り替えシート（Lyrics by 〜 をタップすると開く）。
            //   通常画面・プレーヤーモード・横向きのどれからでも同じシートを最前面に出す。
            LyricProviderSheet(
                visible = lyricProviderSheetVisible,
                songTitle = media.title,
                songArtist = media.artist,
                autoProviders = activeLyricsProviders,
                selectedProvider = selectedLyricProvider,
                lyricsState = lyricsState,
                onSelect = { provider -> lyricsController.selectProvider(provider) },
                onDismiss = { lyricProviderSheetVisible = false },
                modifier = Modifier.matchParentSize(),
                availability = lyricProviderAvailability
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
 * 横向き（設定「横向きを許可する」ON）の充電画面。v1.9.0
 *
 * 左ペインに充電状態・時計・日付・バッテリー残量・残り時間、
 * 右ペインに再生中の音楽（ジャケット・曲名・シークバー・操作）・1行歌詞・通知一覧を置く。
 *
 * 縦向きの見た目（[ScreensaverScreen] の Column）はそのままにしてあるので、
 * ここは横向きのときだけ使う。文字の大きさだけは、横向きで高さが足りない端末でも
 * 下の要素と重ならないよう [OrientationLayout] が決めた値を使う。
 */

