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
 * 歌詞を取りに行っているあいだ、歌詞の位置に出す「歌詞取得中…」（v1.6.7）。
 *
 * 依頼：「歌詞取得中は歌詞取得中と歌詞を表示する部分に表示し」。
 *  - 歌詞パネルと同じ横幅・中央寄せで、前後行（まだ歌っていない行）と同じ 10/11/13sp と
 *    同じ薄い色にして、歌詞が届いたときの見た目の変化を小さくする。
 *  - 高さは現在行と同じ最小高さを確保し、歌詞が届いた瞬間にパネルの上端が動かないようにする。
 */
@Composable
internal fun LyricsLoadingRow(
    fontSize: LyricsFontSize,
    color: Color,
    modifier: Modifier = Modifier,
    // v1.9.2: 歌詞の大きさの倍率（%）
    fontScalePercent: Int = LyricsSizeScale.DEFAULT_PERCENT
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = LyricsLoading.rowMinHeight(fontSize, fontScalePercent)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = LyricsLoading.LABEL,
            color = color,
            fontSize = LyricsLoading.fontSizeSp(fontSize, fontScalePercent).sp,
            lineHeight = LyricsLoading.lineHeightSp(fontSize, fontScalePercent).sp,
            fontWeight = FontWeight.Normal,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

/**
 * 再生位置に合わせて、現在行を白く大きく、前後行を控えめなグレーで見せる歌詞パネル。
 * タップで「現在行だけ」↔「前後行つき」を切り替える（高さも滑らかに変わる）。
 *
 * 画面全体は1秒更新のままにして、歌詞だけ 250ms で進める。
 * 行が変わるときは [AnimatedContent] で、新しい行が下から入って古い行が上へ抜けるように
 * 軽くスライドさせる（速度は [MOTION_SPEED_SCALE] = 0.75 倍に合わせる）。
 *
 * v1.3.1: 現在行が長いと末尾が「…」で切れていたため、
 *  - 文字を 18sp → 15sp（前後行 12sp → 11sp）に下げ、
 *  - 現在行は折り返して全文を読めるようにした（v2.3.7 から `maxLines = 3`）。
 * 寸法は [LyricsMetrics] にまとめてある。
 *
 * v1.6.11: 左右の余白を詰めて広げたパネル幅（+20dp）は、実機では表示領域から
 * はみ出して長い行の端の文字が切れていたため、広げるのをやめた
 * （[LyricsMetrics.SIDE_EXTRA_WIDTH_DP] = 0）。文字は左右 [LyricRowFit.SIDE_GUTTER_DP] の
 * 余白を残して組むので、端の文字が欠けない。
 *
 * v1.4.6: 設定「歌詞の表示設定」の内容を反映する。
 *  - 表示モード（1行／タップで前後／常に前後）
 *  - 文字サイズ（小・標準・大）、文字の配置（中央・左）
 *  - 現在行を太字にするか、間奏の「・・・」を出すか
 *  - 歌詞の提供元（LRCLIB）のクレジットを出すか
 */
@Composable
internal fun LyricsPanel(
    lines: List<LyricLine>,
    media: MediaInfoState,
    expanded: Boolean,
    // v1.6.9: 歌詞のタイミング調整（＋で早く、－で遅く）。歌詞の同期位置だけに効かせる。
    timingOffsetMs: Int = 0,
    displayMode: LyricsDisplayMode = LyricsDisplayMode.EXPAND_ON_TAP,
    fontSize: LyricsFontSize = LyricsFontSize.MEDIUM,
    // v1.9.2: 歌詞の大きさの倍率（%。設定「歌詞の大きさ」の通常画面の値）
    fontScalePercent: Int = LyricsSizeScale.DEFAULT_PERCENT,
    alignment: LyricsAlignment = LyricsAlignment.CENTER,
    boldCurrent: Boolean = true,
    showInterludeDots: Boolean = true,
    showAttribution: Boolean = true,
    attributionLabel: String = LyricsAttribution.LABEL,
    /** v2.2.9: クレジット内のリンク（Unison の曲ページ・投稿者、lrc.red など）。 */
    attributionLinks: List<AttributionLink> = emptyList(),
    onAttributionClick: (() -> Unit)? = null,
    attributionPosition: LyricsAttributionPosition = LyricsAttributionPosition.MEDIA_TOP_RIGHT,
    /** v2.3.18: 音楽欄（MediaSection）が実際に描画されているか。MEDIA_TOP_RIGHT のフォールバックに使う。 */
    musicVisible: Boolean = true,
    onToggle: () -> Unit,
    /** v1.9.17: 手動スクロールの歌詞一覧で行をタップしたときに、その行の開始時刻へシークする。 */
    onSeekTo: (Long) -> Unit = {},
    primaryColor: Color,
    dimColor: Color,
    /** v2.1.12: 自由配置で大きく拡大されたとき、枠に合わせて現在行をより多く折り返す。 */
    currentMaxLines: Int = LyricsMetrics.CURRENT_MAX_LINES,
    neighborMaxLines: Int = LyricsMetrics.NEIGHBOR_MAX_LINES,
    modifier: Modifier = Modifier
) {
    var tickMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(media.isPlaying, media.title, media.durationMs) {
        tickMs = SystemClock.elapsedRealtime()
        if (!media.isPlaying) return@LaunchedEffect
        while (true) {
            // v1.9.16: 行切り替え判定の取りこぼしをなくすため 250ms → 50ms に短縮。
            delay(PlayerLyricShelf.LINE_TICK_INTERVAL_MS)
            tickMs = SystemClock.elapsedRealtime()
        }
    }
    val positionMs = media.currentPositionMs(tickMs)
    // v1.6.9: シークバーや残り時間はそのままに、歌詞が見る位置だけをずらす。
    val lyricsPositionMs = LyricsTiming.apply(positionMs, timingOffsetMs, media.durationMs)
    val window = LyricWindow.at(lines, lyricsPositionMs, media.durationMs)
    // v1.9.15: 背景ボーカルは、表示中の窓の現在行（[LyricWindow] と [BackgroundLyrics.isDisplayedAt]）から
    //   区間ごとに出す。ここで時刻だけの一覧を作らず、窓の内容と同じ行に紐づけて
    //   表示前・表示後の高さが残らないようにする。

    // v1.4.6: 表示モード・文字サイズ・配置をここで一度だけ決める。
    val tapsToggle = LyricsSlots.tapTogglesExpansion(displayMode)
    val currentFontSize = LyricsMetrics.currentFontSizeSp(fontSize, fontScalePercent).sp
    val currentLineHeight = LyricsMetrics.currentLineHeightSp(fontSize, fontScalePercent).sp
    val neighborFontSize = LyricsMetrics.neighborFontSizeSp(fontSize, fontScalePercent).sp
    val neighborLineHeight = LyricsMetrics.neighborLineHeightSp(fontSize, fontScalePercent).sp
    val currentMinRowHeight = LyricsMetrics.currentRowMinHeight(fontSize, fontScalePercent)
    val neighborRowHeight = LyricsMetrics.neighborRowHeight(fontSize, fontScalePercent)
    val leftAligned = alignment == LyricsAlignment.LEFT
    val rowAlignment = if (leftAligned) Alignment.Start else Alignment.CenterHorizontally
    val rowTextAlign = if (leftAligned) TextAlign.Start else TextAlign.Center
    // v1.4.7: クレジットを歌詞パネルの中に出すか（「音楽の右上」のときはここには出さない）。
    // v2.3.18: 音楽欄が描画されていないときは、MEDIA_TOP_RIGHT でも歌詞パネルの右上へフォールバックする。
    val resolvedAttributionPosition = LyricsAttribution.resolvedPosition(attributionPosition, musicVisible)
    val showAttributionInPanel = LyricsAttribution.isVisible(
        showLyrics = true,
        showAttribution = showAttribution
    ) && LyricsAttribution.showsInPanel(attributionPosition, musicVisible)
    // パネルは左右へ 10dp ずつ広げているので、左揃えのときは本文の左端を元の位置へ戻す。
    val contentPadding = if (leftAligned) {
        Modifier.padding(start = (LyricsMetrics.SIDE_EXTRA_WIDTH_DP / 2f).dp)
    } else {
        Modifier
    }

    // v1.9.17: 手動スクロール（曲全体の歌詞を上下にスワイプして閲覧する）。
    //   自動の3行表示（AnimatedContent）はそのまま残し、手動スクロール中だけ曲全体の
    //   一覧（LazyColumn）を出す。最後の手動操作から5秒で、現在の行へ滑らかに
    //   戻してから自動表示へ戻る。曲が変わったら状態をリセットする（remember のキー）。
    val scope = rememberCoroutineScope()
    val songKey = remember(lines, media.title, media.artist, media.durationMs) {
        Triple(lines.size, media.title, lines.firstOrNull())
    }
    val textLines = remember(lines) { LyricsManualScroll.textLines(lines) }
    val currentTextIndex = LrcParser.currentIndex(textLines, lyricsPositionMs)
    val latestCurrentTextIndex by rememberUpdatedState(currentTextIndex)
    var manualActive by remember(songKey) { mutableStateOf(false) }
    var lastManualInputMs by remember(songKey) { mutableLongStateOf(0L) }
    val manualListState = remember(songKey) { LazyListState() }
    val manualDragging by manualListState.interactionSource.collectIsDraggedAsState()
    var manualFlingJob by remember(songKey) { mutableStateOf<Job?>(null) }
    DisposableEffect(songKey) {
        onDispose { manualFlingJob?.cancel() }
    }

    // 手動操作の検出：一覧（LazyColumn）のドラッグ中だけ時刻を更新する。
    //   自動追従の animateScrollToItem はドラッグ操作ではないので、ここでは検出しない。
    LaunchedEffect(songKey) {
        snapshotFlow { manualDragging }.collectLatest { dragging ->
            if (!dragging) return@collectLatest
            manualActive = true
            while (true) {
                lastManualInputMs = SystemClock.elapsedRealtime()
                delay(100L)
            }
        }
    }

    // 最後の手動操作から5秒間なければ、現在の再生位置の歌詞へ滑らかに戻して自動表示へ。
    LaunchedEffect(manualActive, songKey) {
        if (!manualActive) return@LaunchedEffect
        // 手動スクロールを始めたら、いまの歌詞が真ん中あたりに見える位置から始める。
        if (textLines.isNotEmpty()) {
            val initialTarget = (latestCurrentTextIndex - 1).coerceIn(0, textLines.size - 1)
            try {
                manualListState.scrollToItem(initialTarget)
            } catch (e: CancellationException) {
                currentCoroutineContext().ensureActive()
            }
        }
        while (isActive) {
            val remaining = LyricsManualScroll.MANUAL_SCROLL_IDLE_MS -
                (SystemClock.elapsedRealtime() - lastManualInputMs)
            if (remaining > 0L) {
                delay(remaining.coerceAtMost(100L))
                continue
            }
            if (textLines.isNotEmpty()) {
                val targetIndex = latestCurrentTextIndex.coerceIn(0, textLines.size - 1)
                val scrollTarget = (targetIndex - 1).coerceAtLeast(0)
                try {
                    manualListState.animateScrollToItem(scrollTarget)
                } catch (e: CancellationException) {
                    // ユーザー操作で戻りアニメーションが中断された（画面自体は生きている）。
                    currentCoroutineContext().ensureActive()
                }
            }
            if (LyricsManualScroll.isIdle(lastManualInputMs, SystemClock.elapsedRealtime())) {
                manualActive = false
                break
            }
        }
    }

    val manualDragState = rememberDraggableState { delta ->
        lastManualInputMs = SystemClock.elapsedRealtime()
        manualFlingJob?.cancel()
        if (!manualActive) {
            // 自動3行表示へのドラッグで手動スクロールへ入る（このフレームの分は位置合わせに使う）。
            manualActive = true
        } else {
            scope.launch { manualListState.scrollBy(delta) }
        }
    }

    BoxWithConstraints(modifier = modifier, contentAlignment = Alignment.Center) {
        // 左右の余白を詰めるため、この行だけパネル幅を広げる（中央寄せのまま左右へ 10dp ずつ）。
        val widened = Modifier.requiredWidth(
            maxWidth + LyricsMetrics.SIDE_EXTRA_WIDTH_DP.dp
        )
        Box(
            modifier = widened
                .clip(RoundedCornerShape(10.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    // v1.4.6: 1行固定・常時3行のときはタップしても何も変わらない。
                    //   ただしタップは消費して、画面全体のタップ（操作ボタンの表示）へ漏らさない。
                    indication = null,
                    onClick = { if (tapsToggle) onToggle() }
                )
                // v1.9.17: 上下のドラッグで手動スクロールへ。一覧（LazyColumn）の上で
                //   始まったドラッグは子の LazyColumn が受け持つ（こちらは受け取らない）。
                .draggable(
                    state = manualDragState,
                    orientation = Orientation.Vertical,
                    onDragStarted = {
                        manualActive = true
                        lastManualInputMs = SystemClock.elapsedRealtime()
                    },
                    onDragStopped = { velocity ->
                        lastManualInputMs = SystemClock.elapsedRealtime()
                        if (manualActive && abs(velocity) > MANUAL_DRAG_MIN_FLING_VELOCITY) {
                            manualFlingJob?.cancel()
                            manualFlingJob = scope.launch {
                                var v = velocity
                                var lastMs = SystemClock.elapsedRealtime()
                                while (isActive && abs(v) > MANUAL_DRAG_FLING_STOP_VELOCITY) {
                                    delay(16L)
                                    val nowMs = SystemClock.elapsedRealtime()
                                    val dt = (nowMs - lastMs).coerceAtLeast(1L) / 1000f
                                    lastMs = nowMs
                                    val step = v * dt
                                    val consumed = manualListState.scrollBy(step)
                                    // 端に着いて動けなくなったら止める。
                                    if (abs(consumed) < abs(step) * 0.5f) break
                                    v *= kotlin.math.exp(-3.5f * dt).toFloat()
                                }
                            }
                        }
                    }
                )
                .animateContentSize(animationSpec = tween(320.motionMillis()))
                .padding(vertical = 2.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(contentPadding),
                horizontalAlignment = rowAlignment
            ) {
                // v1.4.7: 提供元の位置が「歌詞の右上」のときは、歌詞の上に小さく添える。
                // v2.3.18: 音楽欄が無い MEDIA_TOP_RIGHT は LYRICS_TOP_RIGHT に解決済み。
                if (showAttributionInPanel && resolvedAttributionPosition == LyricsAttributionPosition.LYRICS_TOP_RIGHT) {
                    LyricsAttributionText(
                        text = attributionLabel,
                        color = dimColor.copy(alpha = dimColor.alpha * LyricsAttribution.ALPHA),
                        fontSize = LyricsAttribution.FONT_SIZE_SP.sp,
                        textAlign = TextAlign.End,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = LyricsAttribution.TOP_PADDING_DP.dp)
                            .then(attributionClickModifier(onAttributionClick)),
                        links = attributionLinks
                    )
                }
                if (manualActive) {
                    // v1.9.17: 手動スクロール中は曲全体の歌詞（空行を除く）を一覧で出す。
                    //   3行ぶんの高さの窓の中で、上下にスワイプして曲中の好きな位置を閲覧できる。
                    val manualViewportHeight = currentMinRowHeight + neighborRowHeight * 2f
                    LazyColumn(
                        state = manualListState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(manualViewportHeight)
                    ) {
                        items(count = textLines.size) { i ->
                            val line = textLines[i]
                            ManualLyricRow(
                                text = line.text,
                                isCurrent = i == currentTextIndex,
                                currentFontSize = currentFontSize,
                                currentLineHeight = currentLineHeight,
                                neighborFontSize = neighborFontSize,
                                neighborLineHeight = neighborLineHeight,
                                currentMinRowHeight = currentMinRowHeight,
                                neighborRowHeight = neighborRowHeight,
                                color = primaryColor,
                                dimColor = dimColor,
                                boldCurrent = boldCurrent,
                                textAlign = rowTextAlign,
                                currentMaxLines = currentMaxLines,
                                neighborMaxLines = neighborMaxLines,
                                onClick = {
                                    // 行タップのシークを優先し、直後の自動追従で戻されないように
                                    //   最後の手動操作として時刻を更新する。
                                    lastManualInputMs = SystemClock.elapsedRealtime()
                                    manualFlingJob?.cancel()
                                    onSeekTo(
                                        LyricsManualScroll.seekPositionMs(line.timeMs, timingOffsetMs)
                                    )
                                    // 自動追従への戻りアニメーション中なら、いまの位置で止める。
                                    scope.launch {
                                        manualListState.scrollToItem(
                                            manualListState.firstVisibleItemIndex,
                                            manualListState.firstVisibleItemScrollOffset
                                        )
                                    }
                                }
                            )
                        }
                    }
                } else {
                AnimatedContent(
                    // v1.3.2: 間奏（・・・）への切り替えも1つの「表示」として扱うため、
                    //   行の添字ではなく窓全体を状態にする（同じ行のあいだは等しいので動かない）。
                    targetState = window,
                    transitionSpec = {
                        // v1.9.18: 歌詞の行切り替えアニメだけを v1.9.17 の1.25倍速にする。
                        //   歌詞の同期タイミング自体は変えず、見た目の速度だけを速める。
                        // v2.5.24: 依頼「2行の歌詞から1行の歌詞に移る時の挙動がキモい」→
                        //   2行→1行（行数が変わる切替）で、離れる行と入ってくる行の文字が中央で
                        //   重なって潰れて見え、高さも急に縮んでいた。次のように直す：
                        //   1) 古い行がほぼ消えてから（150基準ms遅らせて）新しい行を入れる
                        //   2) スライド量を高さの 1/3 に控えめにして、文字同士の重なりを防ぐ
                        //   3) 枠の高さ変化は SizeTransform で滑らかに追従させ、はみ出しは
                        //      クリップしない（入ってくる行が途中で切れないように）
                        (
                            fadeIn(
                                animationSpec = tween(
                                    durationMillis = 300.motionMillis(),
                                    delayMillis = 150.motionMillis(),
                                    easing = FastOutSlowInEasing
                                )
                            ) + slideInVertically(
                                animationSpec = tween(
                                    durationMillis = 380.motionMillis(),
                                    delayMillis = 150.motionMillis(),
                                    easing = FastOutSlowInEasing
                                )
                            ) { it / 3 }
                            ) togetherWith (
                            fadeOut(
                                animationSpec = tween(
                                    durationMillis = 160.motionMillis(),
                                    easing = FastOutSlowInEasing
                                )
                            ) + slideOutVertically(
                                animationSpec = tween(
                                    durationMillis = 260.motionMillis(),
                                    easing = FastOutSlowInEasing
                                )
                            ) { -it / 3 }
                            ) using SizeTransform(clip = false) { _, _ ->
                            tween(durationMillis = 320.motionMillis(), easing = FastOutSlowInEasing)
                        }
                    },
                    label = "lyricLine"
                ) { shown ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = rowAlignment
                    ) {
                        // v1.3.7: 前の歌詞が無い前奏（イントロ）では行そのものを描かない。
                        //   空文字の行を確保すると「・・・」が1行ぶん下へズレる（実機で確認）。
                        if (LyricsSlots.showPreviousRow(displayMode, expanded, shown.previous != null)) {
                            LyricRow(
                                text = shown.previous?.text.orEmpty(),
                                color = dimColor,
                                fontSize = neighborFontSize,
                                lineHeight = neighborLineHeight,
                                maxLines = neighborMaxLines,
                                minRowHeight = neighborRowHeight,
                                textAlign = rowTextAlign
                            )
                        }
                        if (shown.isInterlude) {
                            if (showInterludeDots) {
                                // 間奏・イントロ：Apple Music のように控えめな「・・・」を出す。
                                // v1.3.3: 間奏の区間に対する再生位置の割合で、左から順に濃くする。
                                InterludeRow(
                                    color = primaryColor,
                                    minRowHeight = currentMinRowHeight,
                                    positionMs = lyricsPositionMs,
                                    startMs = shown.interludeStartMs,
                                    endMs = shown.interludeEndMs,
                                    // v1.7.2: 歌詞が左揃えのときは「・・・」も左寄せ
                                    startAligned = rowTextAlign == TextAlign.Start,
                                    // v2.3.12: 左揃えの歌詞の文字と同じ左位置（左右の余白ぶん内側）から出す
                                    modifier = if (leftAligned) {
                                        Modifier.padding(start = LyricRowFit.SIDE_GUTTER_DP.dp)
                                    } else {
                                        Modifier
                                    }
                                )
                            }
                            // v1.9.15: 「・・・」を出さない設定のときは、行の高さも取らない
                            //   （v1.4.6 は空の行の高さを残していたため、間奏のあいだ空白になっていた）。
                        } else {
                            // v1.6.0: 単語ごとのタイミングがあれば、Apple Music のように
                            //   歌った単語から順に明るくしていく（カラオケ表示）。
                            // v1.9.17: 現在行が無いとき（短い前奏・しきい値未満の間奏）は
                            //   空の行・行高を残さない（不要な空白を作らない）。
                            val currentLine = shown.current
                            if (currentLine != null && currentLine.hasWordTiming) {
                                // v1.6.6: 行は1本の Text として組み、歌った位置までを
                                //   柔らかいマスクで塗る（Apple Music 風の滑らかなスイープ）。
                                SweptLyricRow(
                                    text = currentLine.text,
                                    words = currentLine.words,
                                    media = media,
                                    fallbackPositionMs = lyricsPositionMs,
                                    // v1.6.11: いまの行の範囲を使って、ライブ位置が行の外へ出たときに取り戻す。
                                    lineStartMs = currentLine.timeMs,
                                    lineEndMs = currentLine.endMs,
                                    timingOffsetMs = timingOffsetMs,
                                    color = primaryColor,
                                    fontSize = currentFontSize,
                                    lineHeight = currentLineHeight,
                                    minRowHeight = currentMinRowHeight,
                                    bold = boldCurrent,
                                    textAlign = rowTextAlign,
                                    maxLines = currentMaxLines
                                )
                            } else if (currentLine != null) {
                                LyricRow(
                                    text = currentLine.text,
                                    color = primaryColor,
                                    fontSize = currentFontSize,
                                    lineHeight = currentLineHeight,
                                    maxLines = currentMaxLines,
                                    minRowHeight = currentMinRowHeight,
                                    bold = boldCurrent,
                                    textAlign = rowTextAlign
                                )
                            }
                        }
                        // v1.9.15: 背景ボーカル（コーラス）は、表示中の現在行に付いた区間のうち
                        //   時刻で表示対象になったものだけを、メインの歌詞の下に出す。
                        //   歌詞タブと同じ [BackgroundLyrics.isDisplayedAt]（次のメイン歌詞まで）を見る。
                        //   表示前・消えた後は高さを持たない（空白を残さない）。現れるときは
                        //   フェード＋下からの持ち上がり＋高さの展開、消えるときはその逆で滑らかに。
                        if (!shown.isInterlude && shown.current != null) {
                            val hostLine = shown.current
                            val hostSegments = BackgroundLyrics.segments(hostLine)
                            if (hostSegments.isNotEmpty()) {
                                val displayEndMs = BackgroundLyrics.displayEndOf(
                                    lines = lines,
                                    index = shown.index,
                                    durationMs = media.durationMs
                                )
                                val bgSlidePx = with(LocalDensity.current) {
                                    BackgroundLyrics.RISE_DP.dp.roundToPx()
                                }
                                hostSegments.forEach { segment ->
                                    key(shown.index, segment.timeMs, segment.text) {
                                        val visible = BackgroundLyrics.isDisplayedAt(
                                            line = hostLine,
                                            segment = segment,
                                            displayEndMs = displayEndMs,
                                            positionMs = lyricsPositionMs
                                        )
                                        AnimatedVisibility(
                                            visible = visible,
                                            enter = expandVertically(
                                                animationSpec = tween<
                                                    androidx.compose.ui.unit.IntSize>(
                                                    durationMillis = BackgroundLyrics.appearMillis(),
                                                    easing = FastOutSlowInEasing
                                                ),
                                                expandFrom = Alignment.Top
                                            ) + fadeIn(
                                                animationSpec = tween(
                                                    durationMillis = BackgroundLyrics.appearMillis(),
                                                    easing = FastOutSlowInEasing
                                                )
                                            ) + slideInVertically(
                                                animationSpec = tween(
                                                    durationMillis = BackgroundLyrics.appearMillis(),
                                                    easing = FastOutSlowInEasing
                                                )
                                            ) { bgSlidePx },
                                            exit = shrinkVertically(
                                                animationSpec = tween(
                                                    durationMillis = BackgroundLyrics.disappearMillis(),
                                                    easing = FastOutSlowInEasing
                                                ),
                                                shrinkTowards = Alignment.Top
                                            ) + fadeOut(
                                                animationSpec = tween(
                                                    durationMillis = BackgroundLyrics.disappearMillis(),
                                                    easing = FastOutSlowInEasing
                                                )
                                            ) + slideOutVertically(
                                                animationSpec = tween(
                                                    durationMillis = BackgroundLyrics.disappearMillis(),
                                                    easing = FastOutSlowInEasing
                                                )
                                            ) { bgSlidePx },
                                            label = "backgroundVocal"
                                        ) {
                                            BackgroundVocalLine(
                                                segment = segment,
                                                media = media,
                                                positionMs = lyricsPositionMs,
                                                timingOffsetMs = timingOffsetMs,
                                                dimColor = dimColor,
                                                fontSize = BackgroundLyrics.fontSizeSp(
                                                    neighborFontSize.value
                                                ).sp,
                                                lineHeight = BackgroundLyrics.fontSizeSp(
                                                    neighborLineHeight.value
                                                ).sp,
                                                minRowHeight = BackgroundLyrics.rowHeightDp(
                                                    neighborRowHeight.value
                                                ).dp,
                                                textAlign = rowTextAlign
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        // v1.3.7: 次の歌詞が無い曲の終わりも同じく行を描かず、現在行の位置を保つ。
                        if (LyricsSlots.showNextRow(displayMode, expanded, shown.next != null)) {
                            LyricRow(
                                text = shown.next?.text.orEmpty(),
                                color = dimColor,
                                fontSize = neighborFontSize,
                                lineHeight = neighborLineHeight,
                                maxLines = neighborMaxLines,
                                minRowHeight = neighborRowHeight,
                                textAlign = rowTextAlign
                            )
                        }
                    }
                }
                } // else (自動の3行表示)
                // v1.4.6: 歌詞の提供元（LRCLIB）を控えめに添える。
                // v1.4.7: 位置を選べるようにした（音楽の右上 / 歌詞の下 / 歌詞の右上）。
                // v1.6.0: 提供元に合わせた文言と、タップで提供元のサイトを開く動作。
                if (showAttributionInPanel && resolvedAttributionPosition == LyricsAttributionPosition.LYRICS_BOTTOM) {
                    LyricsAttributionText(
                        text = attributionLabel,
                        color = dimColor.copy(alpha = dimColor.alpha * LyricsAttribution.ALPHA),
                        fontSize = LyricsAttribution.FONT_SIZE_SP.sp,
                        textAlign = rowTextAlign,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = LyricsAttribution.TOP_PADDING_DP.dp)
                            .then(attributionClickModifier(onAttributionClick)),
                        links = attributionLinks
                    )
                }
            }
        }
    }
}

/**
 * 通常画面の手動スクロール一覧（v1.9.17）の1行。
 *
 * タップすると、その歌詞の行の開始時刻へシークする（[LyricsManualScroll.seekPositionMs]）。
 * パネル全体のタップ（展開／縮小）とは別のクリック対象なので、行のタップと競合しない。
 */
@Composable
internal fun ManualLyricRow(
    text: String,
    isCurrent: Boolean,
    currentFontSize: TextUnit,
    currentLineHeight: TextUnit,
    neighborFontSize: TextUnit,
    neighborLineHeight: TextUnit,
    currentMinRowHeight: Dp,
    neighborRowHeight: Dp,
    color: Color,
    dimColor: Color,
    boldCurrent: Boolean,
    textAlign: TextAlign,
    currentMaxLines: Int = LyricsMetrics.CURRENT_MAX_LINES,
    neighborMaxLines: Int = LyricsMetrics.NEIGHBOR_MAX_LINES,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = if (isCurrent) currentMinRowHeight else neighborRowHeight)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = if (textAlign == TextAlign.Start) Alignment.CenterStart else Alignment.Center
    ) {
        Text(
            text = text,
            color = if (isCurrent) color else dimColor,
            fontSize = if (isCurrent) currentFontSize else neighborFontSize,
            lineHeight = if (isCurrent) currentLineHeight else neighborLineHeight,
            fontWeight = if (isCurrent && boldCurrent) FontWeight.SemiBold else FontWeight.Normal,
            textAlign = textAlign,
            maxLines = if (isCurrent) currentMaxLines else neighborMaxLines,
            overflow = TextOverflow.Clip,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** 手動スクロールのフリングを始める最小の速さ（px/s、v1.9.17）。 */
internal const val MANUAL_DRAG_MIN_FLING_VELOCITY = 120f

/** 手動スクロールのフリングが止まる速さ（px/s、v1.9.17）。 */
internal const val MANUAL_DRAG_FLING_STOP_VELOCITY = 40f

/**
 * メインの歌詞の下に、背景ボーカル（コーラス）の1区間を小さく出す（v1.9.12）。
 *
 * 区間ごとに独立した歌い始め・歌い終わりを持っているので、単語のタイミングがあれば
 * メインの歌詞と同じように「歌った所から白くなる」ように塗る（[SweptLyricRow]）。
 * 句が長い曲もあるため、あふれる分は折り返さずに 2 行までで切る。
 *
 * v1.9.15: 1区間だけを描く（出入りのアニメーションは呼び出し側の AnimatedVisibility が
 * 高さの展開・収納とフェード・移動を受け持つ）。
 */
@Composable
internal fun BackgroundVocalLine(
    segment: LyricLine,
    media: MediaInfoState,
    positionMs: Long,
    timingOffsetMs: Int,
    dimColor: Color,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    minRowHeight: Dp,
    textAlign: TextAlign
) {
    val color = BackgroundLyrics.colorOf(dimColor)
    if (segment.hasWordTiming) {
        SweptLyricRow(
            text = segment.text,
            words = segment.words,
            media = media,
            fallbackPositionMs = positionMs,
            color = color,
            fontSize = fontSize,
            lineHeight = lineHeight,
            minRowHeight = minRowHeight,
            bold = false,
            textAlign = textAlign,
            // v1.9.13: 単語のタイミングがあれば、その範囲で塗る。
            lineStartMs = BackgroundLyrics.startMsOf(segment),
            lineEndMs = BackgroundLyrics.endMsOf(segment),
            maxLines = BACKGROUND_MAX_LINES,
            timingOffsetMs = timingOffsetMs
        )
    } else {
        LyricRow(
            text = segment.text,
            color = color,
            fontSize = fontSize,
            lineHeight = lineHeight,
            maxLines = BACKGROUND_MAX_LINES,
            minRowHeight = minRowHeight,
            bold = false,
            textAlign = textAlign
        )
    }
}

/** 背景ボーカルの1区間に出す行数の上限（メインの行を押し出さないため）。v2.3.7: 2 → 3。 */
internal const val BACKGROUND_MAX_LINES = 3

/**
 * 歌詞の1行。
 *
 * 前後の行は1行・固定の高さで、切り替わっても全体が上下しないようにする。
 * 現在行は `maxLines = 3` まで折り返し、行数が増えるときだけ高さが伸びる
 * （[minRowHeight] は最小値なので、1行のときは今までどおりの高さに収まる）。
 * v2.3.7: 2行に収まらない歌詞を3行まで見せるため `CURRENT_MAX_LINES = 3`。
 */
@Composable
internal fun LyricRow(
    text: String,
    color: Color,
    fontSize: TextUnit,
    lineHeight: TextUnit,
    maxLines: Int,
    minRowHeight: Dp,
    bold: Boolean = false,
    textAlign: TextAlign = TextAlign.Center
) {
    // v2.3.12: 依頼「左揃えなのに中央寄りになる」。
    //   以前は子の Text に幅の指定が無く、文字列の自然幅に縮んだ Text を外側の Box が
    //   中央に置いていたため、短い行ほど中央寄りに見えていた（単語同期の SweptLyricRow は
    //   行の箱を全幅で組んでいたので起きていなかった）。
    //   Text を行の幅いっぱいに広げ、左揃えなら左端（SweptLyricRow と同じ左右余白の内側）、
    //   中央揃えなら中央に置く。折り返す行も textAlign どおりに揃う。
    val leftAligned = textAlign == TextAlign.Start
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = minRowHeight),
        contentAlignment = if (leftAligned) Alignment.CenterStart else Alignment.Center
    ) {
        Text(
            text = text.ifEmpty { " " },
            color = color,
            fontSize = fontSize,
            lineHeight = lineHeight,
            fontWeight = if (bold) FontWeight.SemiBold else FontWeight.Normal,
            textAlign = textAlign,
            maxLines = maxLines,
            overflow = TextOverflow.Clip,
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (leftAligned) {
                        Modifier.padding(horizontal = LyricRowFit.SIDE_GUTTER_DP.dp)
                    } else {
                        Modifier
                    }
                )
        )
    }
}

/** クレジットをタップできるようにする（v2.2.5: 提供元の切り替えシートを開く。最小タッチ領域を確保）。 */
@Composable
internal fun attributionClickModifier(onClick: (() -> Unit)?): Modifier =
    if (onClick == null) {
        Modifier
    } else {
        Modifier
            .heightIn(min = LyricsAttribution.MIN_TOUCH_DP.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = LyricsAttribution.SWITCH_ON_CLICK_LABEL,
                onClick = onClick
            )
    }

/**
 * 歌詞のクレジットをタップしたときに、提供元のサイトをブラウザで開く（v1.6.0）。
 *
 * この画面は DreamService（端末のスクリーンセーバー）からも出るため、
 * `FLAG_ACTIVITY_NEW_TASK` を付け、開けない端末では例外を握って落ちないようにする。
 */
@Composable
internal fun rememberLyricSourceOpener(): (LyricsProvider) -> Unit {
    val context = LocalContext.current
    return remember(context) {
        { provider ->
            try {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(LyricsAttribution.urlFor(provider)))
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
            } catch (e: Exception) {
                // ブラウザが無い・DreamService から開けない端末では何もしない
            }
        }
    }
}
