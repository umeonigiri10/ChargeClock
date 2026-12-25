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
import androidx.compose.foundation.layout.widthIn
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
 * 再生中メディア。アルバムジャケット・曲情報・再生ボタンを1段（同じ高さ）に横並びで揃える。
 * 再生位置の秒送りは [nowElapsedMs] をこのコンポーザブルの中で読むので、
 * 毎秒の再コンポーズはこのブロックだけに閉じる（時計やバッテリーは動かない）。
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun MediaSection(
    media: MediaInfoState,
    nowElapsedMs: () -> Long,
    showAlbumArt: Boolean,
    albumArtColorMode: AlbumArtColorMode,
    showAttribution: Boolean = false,
    /** v1.6.0: 使った提供元のクレジット（`Lyrics by lrc.red` など）。 */
    attributionLabel: String = LyricsAttribution.LABEL,
    /** v2.2.9: クレジット内のリンク（Unison の曲ページ・投稿者、lrc.red など）。 */
    attributionLinks: List<AttributionLink> = emptyList(),
    /** クレジットをタップしたときの動作（提供元の自己紹介シートを開く）。 */
    onAttributionClick: (() -> Unit)? = null,
    visualizer: AudioVisualizerMonitor,
    showVisualizer: Boolean,
    primaryColor: Color,
    accentColor: Color,
    accentContainerColor: Color,
    onAccentContainerColor: Color,
    secondaryColor: Color,
    subtleColor: Color,
    /** Material You（ジャケット色の配色）を使っているか。操作ボタンの色の決め方に使う。v1.9.8 */
    useMaterialYou: Boolean = false,
    /** 夜間減光の明るさ（1 = そのまま）。操作ボタンの色の不透明度に掛ける。v1.9.8 */
    baseAlpha: Float = 1f,
    onPreviousTrack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onSeekTo: (Long) -> Unit,
    hapticEnabled: Boolean,
    hapticStrength: Float,
    /** ジャケットをタップした（拡大表示する）。v1.5.5 */
    onAlbumArtClick: () -> Unit = {},
    /** v1.9.6: ジャケットの位置を記録する（通常画面⇄プレーヤーの1枚移動）。 */
    jacketFlight: JacketFlightState? = null,
    /** v1.9.6: 移動のあいだ実物のジャケットを隠す（0f。場所はそのまま確保する）。 */
    albumArtAlpha: Float = 1f,
    modifier: Modifier = Modifier
) {
    // プレーヤーモードへ移るときに、このジャケットの位置を教える／消えたら忘れる。
    JacketSiteLifecycle(flight = jacketFlight, role = JacketSiteRole.CLOCK)
    // v1.9.7: 曲名・歌手名と操作バーの3ボタンも同じ（計測が消えたら忘れて、フェードに任せる）。
    FlightPart.OPTIONAL.forEach { part ->
        JacketSiteLifecycle(flight = jacketFlight, role = JacketSiteRole.CLOCK, part = part)
    }
    // v1.9.8: プレーヤーモードと同じ M3E の階層（再生＝明るい primary／前へ・次へ＝トーナルな面）。
    val clockTransport = ClockTransportColors.of(
        scheme = MaterialTheme.colorScheme,
        useMaterialYou = useMaterialYou,
        baseAlpha = baseAlpha
    )
    val currentPosMs = media.currentPositionMs(nowElapsedMs())
    val progress = PlaybackSeek.progress(currentPosMs, media.durationMs)

    // v1.2.0: バーを触っている間だけの仮の位置。指を離す（またはタップする）と seek して戻す。
    val seekable = media.durationMs > 0L
    var scrubFraction by remember(media.title, media.durationMs) { mutableStateOf<Float?>(null) }
    val isScrubbing = scrubFraction != null
    val displayFraction = scrubFraction ?: progress
    val displayElapsedMs = scrubFraction?.let {
        PlaybackSeek.positionMsAt(it, media.durationMs)
    } ?: currentPosMs
    val haptics = rememberSettingHaptics(enabled = hapticEnabled, strength = hapticStrength)

    // v1.5.5: 色フィルタは拡大表示と共通の1か所で作る（小さなジャケットと拡大で同じ色）。
    val albumArtFilter = rememberAlbumArtFilter(albumArtColorMode)

    // Bitmap → ImageBitmap の変換も曲が変わったときだけ
    val artBitmap = media.albumArt
    val artImage: ImageBitmap? = remember(artBitmap) { artBitmap?.asImageBitmap() }

    // v1.4.5: 曲名・歌手名の表示幅を広げるため、操作ボタン群を下段へ下げた2段構成にする。
    //   上段＝ジャケット＋曲名／歌手名（右端までフル幅）、下段＝シークバー（左）＋操作ボタン群（右）。
    val artSize = MediaBandStyle.ART_SIZE_DP.dp

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showAlbumArt) {
            Box(
                modifier = Modifier
                    .size(artSize)
                    // v1.9.5: 通常画面⇄プレーヤーのあいだの共有部品（Shared Element Transition）は
                    //   やめた。Compose は移動中に「元の場所のコピー」と「次の場所のコピー」を
                    //   2枚描くため、16sp と 34sp の文字や 84dp と大きなジャケットが
                    //   2重に重なって見えていた（実機の動画で確認）。
                    //   開閉は画面全体のフェード＋わずかな拡大で見せ、曲⇄歌詞のタブ切替だけ
                    //   共有部品で動かす（そちらは要素の大きさが近く、2重に見えない）。
                    .clip(RoundedCornerShape(AlbumArtZoom.THUMB_CORNER_RADIUS_DP.dp))
                    // v1.9.7: 隠す（alpha 0）のは地色より前。順番が逆だと、移動中に
                    //   地色の薄い白だけが残り、ジャケットのあった場所に四角い残像が見える。
                    .alpha(albumArtAlpha)
                    .background(Color.White.copy(alpha = 0.08f))
                    // v1.9.6: 通常画面⇄プレーヤーのあいだは、この実物を隠し（場所は確保）、
                    //   最前面の1枚（JacketFlightOverlay）が同じ絵を運ぶ。
                    .jacketFlightSite(
                        flight = jacketFlight,
                        role = JacketSiteRole.CLOCK,
                        cornerRatio = AlbumArtZoom.THUMB_CORNER_RADIUS_DP / MediaBandStyle.ART_SIZE_DP
                    )
                    // v1.5.5: ジャケットをタップすると拡大表示（ジャケットがあるときだけ反応）
                    .then(
                        if (artImage != null) {
                            Modifier.clickable(onClickLabel = "ジャケットを拡大") { onAlbumArtClick() }
                        } else {
                            Modifier
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (artImage != null) {
                    Image(
                        bitmap = artImage,
                        contentDescription = "Album Art",
                        contentScale = ContentScale.Crop,
                        colorFilter = albumArtFilter,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = AppIcons.MusicNote,
                        contentDescription = null,
                        tint = secondaryColor,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(MediaBandStyle.ART_GAP_DP.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            // v1.4.5: 曲名・歌手名は右端までフル幅で表示し、それでも収まらないときだけ
            //   右から左へ流す（basicMarquee）。収まる曲は静止したまま。
            //   key() は曲が変わったときだけ変わるので、曲の切り替わりで流れが先頭に戻る。
            // v1.6.8: 提供元のクレジット（Lyrics by 〜）を「歌手名と同じ行の右端」へ移した。
            //   曲名は1行目を横幅いっぱいに使えるので、曲名のスペースが広がる。
            //   歌手名は weight(1f) で右端のクレジットと重ならない幅に収め、
            //   マーキーで流す（収まる名前は静止したまま）。
            // v1.9.5: 曲名・歌手名も、通常画面⇄プレーヤーの移動には参加させない
            //   （移動中に2重に重なって見えるため。上のジャケットのコメント参照）。
            // v1.9.7: 曲名・歌手名も「1組の移動」に参加する（位置・大きさ・文字の大きさを
            //   補間し、移動中はこの実物を alpha 0 で隠す）。
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("clockSongInfo")
                    .alpha(
                        if (jacketFlight?.isHidden(FlightPart.INFO) == true) 0f else 1f
                    )
                    .jacketFlightSite(
                        flight = jacketFlight,
                        role = JacketSiteRole.CLOCK,
                        part = FlightPart.INFO
                    )
            ) {
            key(MediaMarquee.restartKey(media.title, media.artist)) {
                // 1行目: 曲名（右端までフル幅）
                Text(
                    text = media.title,
                    color = primaryColor,
                    fontSize = MediaBandStyle.TITLE_FONT_SIZE_SP.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false,
                    // マーキー中に「…」で切れないように Clip（Ellipsis は使わない）
                    overflow = TextOverflow.Clip,
                    modifier = Modifier
                        .fillMaxWidth()
                        .basicMarquee(
                            iterations = MediaMarquee.ITERATIONS,
                            repeatDelayMillis = MediaMarquee.REPEAT_DELAY_MS,
                            initialDelayMillis = MediaMarquee.INITIAL_DELAY_MS,
                            velocity = MediaMarquee.velocity
                        )
                )
                // 2行目: 歌手名（左）＋提供元クレジット（右端）。
                // v2.3.6: 提供元のクレジット（Lyrics by 〜）を歌手名と同じ行の右端へ戻した。
                //   依頼「これ同じ行に置いて欲しいんだけど／アーティスト名の下に空白はいらない」。
                //   クレジットは独立した行（最小タッチ領域 24dp の高さ）を持たなくなり、
                //   歌手名の下に空いていた空白行が消える。
                //   歌手名は weight(1f) で残りいっぱい（長い名前はマーキー）、クレジットは
                //   中身の幅だけ（上限は行幅の45%）・Ellipsis に抑えて歌手名を潰さない。
                //   この行はシークバー・操作ボタン行とは別の Column 側なので、
                //   クレジットがシークバーや操作ボタンの幅を奪うことはない。
                //   歌手名が空のときもクレジットは右端に出す。
                if (media.artist.isNotBlank() || showAttribution) {
                    Spacer(modifier = Modifier.height(MediaBandStyle.TITLE_ARTIST_GAP_DP.dp))
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val creditMaxWidth = maxWidth * MediaBandStyle.ARTIST_CREDIT_MAX_FRACTION
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (media.artist.isNotBlank()) {
                                Text(
                                    text = media.artist,
                                    color = secondaryColor,
                                    fontSize = MediaBandStyle.ARTIST_FONT_SIZE_SP.sp,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Clip,
                                    modifier = Modifier
                                        .weight(1f)
                                        .basicMarquee(
                                            iterations = MediaMarquee.ITERATIONS,
                                            repeatDelayMillis = MediaMarquee.REPEAT_DELAY_MS,
                                            initialDelayMillis = MediaMarquee.INITIAL_DELAY_MS,
                                            velocity = MediaMarquee.velocity
                                        )
                                )
                            } else {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                            if (showAttribution) {
                                Spacer(modifier = Modifier.width(MediaBandStyle.ARTIST_ATTRIBUTION_GAP_DP.dp))
                                LyricsAttributionText(
                                    text = attributionLabel,
                                    color = secondaryColor.copy(
                                        alpha = secondaryColor.alpha * LyricsAttribution.ALPHA
                                    ),
                                    modifier = Modifier
                                        .widthIn(max = creditMaxWidth)
                                        .testTag("clockAttribution"),
                                    overflow = TextOverflow.Ellipsis,
                                    onClick = onAttributionClick,
                                    links = attributionLinks
                                )
                            }
                        }
                    }
                }
            }
            }

            Spacer(modifier = Modifier.height(MediaBandStyle.LINES_TO_SEEK_GAP_DP.dp))

            // v1.9.3: シークバーと再生コントロールを、プレーヤーモードの操作バーとつなぐ。

            // 再生バー（M3 1.5.0 Expressive の波打つバー）と経過／全体時間を1行にまとめる。
            // v1.2.0: バーのタップ／横ドラッグで再生位置を移動できる（再生中だけ波打つ）。
            val durationMs = media.durationMs
            val density = LocalDensity.current
            val activeStroke = remember(density.density) {
                Stroke(width = with(density) { 2.5.dp.toPx() }, cap = StrokeCap.Round)
            }
            val trackStroke = remember(density.density) {
                Stroke(width = with(density) { 2.dp.toPx() }, cap = StrokeCap.Round)
            }
            val thumbWidth = SeekThumbStyle.WIDTH_DP.dp
            val seekModifier = if (seekable) {
                Modifier
                    .pointerInput(durationMs) {
                        detectTapGestures { offset ->
                            val fraction = PlaybackSeek.fractionAt(
                                offset.x,
                                size.width.toFloat()
                            )
                            haptics.click()
                            onSeekTo(PlaybackSeek.positionMsAt(fraction, durationMs))
                        }
                    }
                    .pointerInput(durationMs) {
                        detectHorizontalDragGestures(
                            onDragStart = { offset ->
                                scrubFraction = PlaybackSeek.fractionAt(
                                    offset.x,
                                    size.width.toFloat()
                                )
                                haptics.click()
                            },
                            onHorizontalDrag = { change, _ ->
                                val fraction = PlaybackSeek.fractionAt(
                                    change.position.x,
                                    size.width.toFloat()
                                )
                                scrubFraction = fraction
                                haptics.sliderTick(fraction, steps = 20)
                            },
                            onDragEnd = {
                                val fraction = scrubFraction
                                scrubFraction = null
                                haptics.sliderReleased()
                                if (fraction != null) {
                                    onSeekTo(PlaybackSeek.positionMsAt(fraction, durationMs))
                                }
                            },
                            onDragCancel = { scrubFraction = null }
                        )
                    }
            } else {
                Modifier
            }

            // v1.4.5: 下段。左にシークバー、右に操作ボタン群を並べる。
            // v1.4.9: シークバーと操作ボタンのあいだにオーディオビジュアライザーを置く。
            //   曲情報に使える幅に応じて幅とバーの本数を切り替え、シークバーを潰さない。
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
            ) {
                val contentWidthDp = maxWidth.value
                val visualizerWidth = MediaBandStyle.visualizerWidthDp(contentWidthDp).dp
                val visualizerBars = MediaBandStyle.visualizerBarCount(contentWidthDp)

                // v2.2.8: 操作バー（経過時間・シークバー・全体時間・ビジュアライザー・操作ボタン）。
                // v2.3.6: 提供元クレジット（Lyrics by 〜）は歌手名と同じ行へ移したので、ここは
                //   操作バーの1行だけ（v2.3.5 の独立したクレジット行は撤去し、空白行を無くした）。
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = PlayerModeStyle.durationLabel(displayElapsedMs),
                            color = secondaryColor,
                            fontSize = 10.sp,
                            maxLines = 1,
                            softWrap = false,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        // 触りやすいよう、見た目は細いまま当たり判定を 24dp → 32dp に広げる（v1.3.2）
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp)
                                .then(seekModifier),
                            contentAlignment = Alignment.Center
                        ) {
                            // v1.2.2: 未再生トラックと再生済みの波線を分けて描き、波線は現在位置の
                            // 縦棒の中心（centerX）より右へ絶対に描かれないようクリップする。
                            // 波打つバーは StrokeCap.Round なので、そのままだと丸い線端の先端が
                            // 進捗位置から線幅の半分だけ右へはみ出し、縦棒の右に飛び出て見えていた。
                            val waveAmplitude = if (media.isPlaying || isScrubbing) 1f else 0f
                            LinearWavyProgressIndicator(
                                // 未再生トラックは今と同じ進捗で描き、再生側の色だけ透明にする。
                                // （進捗 0 にするとトラックが波線の下を全幅で走り、波の位相が
                                //   少しずれたときに波線の下からのぞくことがある）
                                progress = { displayFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .clearAndSetSemantics { },
                                color = Color.Transparent,
                                trackColor = subtleColor,
                                stroke = activeStroke,
                                trackStroke = trackStroke,
                                gapSize = 0.dp,
                                stopSize = 0.dp,
                                amplitude = { waveAmplitude },
                                wavelength = WaveMotion.wavelength,
                                // v1.3.1: 波の移動が速いため、速さだけ既定（1秒に1波長）の半分へ。
                                waveSpeed = WaveMotion.speed
                            )
                            LinearWavyProgressIndicator(
                                progress = { displayFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(10.dp)
                                    .drawWithContent {
                                        // 曲の長さが分からないときは縦棒を出さないので、クリップしない。
                                        if (!seekable) {
                                            this@drawWithContent.drawContent()
                                        } else {
                                            val centerX = PlaybackSeek.thumbCenterX(
                                                fraction = displayFraction,
                                                widthPx = size.width,
                                                thumbHalfWidthPx = thumbWidth.toPx() / 2f
                                            )
                                            clipRect(right = centerX) {
                                                this@drawWithContent.drawContent()
                                            }
                                        }
                                    }
                                    .semantics {
                                        contentDescription = "再生位置"
                                        progressBarRangeInfo = ProgressBarRangeInfo(
                                            displayFraction.coerceIn(0f, 1f),
                                            0f..1f
                                        )
                                    },
                                color = accentColor,
                                trackColor = Color.Transparent,
                                stroke = activeStroke,
                                trackStroke = trackStroke,
                                // v1.2.1: 縦棒が波線とトラックの継ぎ目を埋めるので、gap は 0 にする。
                                // （gap はトラック側からしか削られないため、空けても縦棒が実際の位置より
                                //   数 dp 先へずれて見えてしまう）
                                gapSize = 0.dp,
                                stopSize = 0.dp,
                                // 再生中とシーク中は波打たせ、一時停止中は真っ直ぐにする
                                amplitude = { waveAmplitude },
                                wavelength = WaveMotion.wavelength,
                                // v1.3.1: 波の移動が速いため、速さだけ既定（1秒に1波長）の半分へ。
                                waveSpeed = WaveMotion.speed
                            )

                            // v1.2.1: 今再生している位置の縦棒（M3E のシークバーのサム）
                            // v1.3.1: 夜間減光中に縦棒が半透明になり、後ろの波線の端が透けていた。
                            //   縦棒の色は alpha のままではなく黒背景へ合成した不透明な色にし、
                            //   その下に縦棒より少し太い黒の下地を引いて波線・トラックを塞ぐ。
                            if (seekable) {
                                val thumbHeight by animateDpAsState(
                                    targetValue = if (isScrubbing) {
                                        SeekThumbStyle.SCRUB_HEIGHT_DP.dp
                                    } else {
                                        SeekThumbStyle.HEIGHT_DP.dp
                                    },
                                    animationSpec = spring(dampingRatio = 0.7f, stiffness = 900f.motionStiffness()),
                                    label = "seekThumbHeight"
                                )
                                // 半透明の accentColor を黒の上に合成した「透けない」色（見た目の明るさは同じ）
                                val thumbColor = Color(
                                    red = SeekThumbStyle.overBlack(accentColor.red, accentColor.alpha),
                                    green = SeekThumbStyle.overBlack(accentColor.green, accentColor.alpha),
                                    blue = SeekThumbStyle.overBlack(accentColor.blue, accentColor.alpha),
                                    alpha = SeekThumbStyle.OPAQUE_ALPHA
                                )
                                Canvas(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(24.dp)
                                ) {
                                    val centerX = PlaybackSeek.thumbCenterX(
                                        fraction = displayFraction,
                                        widthPx = size.width,
                                        thumbHalfWidthPx = thumbWidth.toPx() / 2f
                                    )
                                    val centerY = size.height / 2f
                                    val halfHeight = thumbHeight.toPx() / 2f
                                    // 下地：背景と同じ黒で、縦棒より左右 1dp ずつ太く引いて
                                    // 後ろの波線（丸い線端）とトラックを完全に隠す。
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
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = PlayerModeStyle.durationLabel(durationMs),
                            color = secondaryColor,
                            fontSize = 10.sp,
                            maxLines = 1,
                            softWrap = false,
                            style = TextStyle(fontFeatureSettings = "tnum")
                        )
                    }

                if (showVisualizer) {
                    // v1.4.9: シークバーと再生ボタンのあいだ。停止中は控えめな0ライン。
                    Spacer(modifier = Modifier.width(MediaBandStyle.VISUALIZER_GAP_DP.dp))
                    AudioVisualizerBars(
                        monitor = visualizer,
                        barCount = visualizerBars,
                        active = media.isPlaying,
                        color = accentColor,
                        modifier = Modifier
                            .width(visualizerWidth)
                            .height(MediaBandStyle.VISUALIZER_HEIGHT_DP.dp)
                    )
                }

                Spacer(modifier = Modifier.width(MediaBandStyle.CONTROLS_GAP_DP.dp))

                // v1.4.5: 再生コントロール（前へ・再生/一時停止・次へ）は下段の右側へ。
                // v1.9.7: この3つはプレーヤーの同じ3つ（前へ・再生/一時停止・次へ）と
                //   「1組の移動」でつながる。移動中は実物を alpha 0 で隠し、
                //   最前面の1組（[JacketFlightOverlay]）が位置と大きさを変えて運ぶ。
                // v1.9.8: 見た目と押し心地をプレーヤーモードと同じ M3E の部品にそろえた
                //   （前へ／次へ＝押すと形が変わるトーナルな丸、再生＝形が変わる明るいボタン）。
                val transportAlpha = if (jacketFlight?.isHidden(FlightPart.PREV) == true) 0f else 1f
                // 帯の高さ（下段）に収めるため、タップ領域の最小サイズをボタンの大きさに合わせる。
                CompositionLocalProvider(
                    LocalMinimumInteractiveComponentSize provides MediaBandStyle.SIDE_BUTTON_SIZE_DP.dp
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        M3eTonalIconButton(
                            sizeDp = MediaBandStyle.SIDE_BUTTON_SIZE_DP,
                            containerColor = clockTransport.sideContainer,
                            contentColor = clockTransport.sideIcon,
                            onClick = onPreviousTrack,
                            modifier = Modifier
                                .alpha(transportAlpha)
                                .jacketFlightSite(
                                    flight = jacketFlight,
                                    role = JacketSiteRole.CLOCK,
                                    part = FlightPart.PREV
                                )
                        ) {
                            Icon(
                                imageVector = AppIcons.SkipPrevious,
                                contentDescription = "前の曲",
                                tint = clockTransport.sideIcon,
                                modifier = Modifier.size(MediaBandStyle.SIDE_ICON_SIZE_DP.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(MediaBandStyle.BUTTON_GAP_DP.dp))

                        M3ePlayButton(
                            isPlaying = media.isPlaying,
                            sizeDp = MediaBandStyle.PLAY_BUTTON_SIZE_DP,
                            containerColor = clockTransport.playContainer,
                            contentColor = clockTransport.playIcon,
                            onClick = onTogglePlayPause,
                            modifier = Modifier
                                .alpha(transportAlpha)
                                .jacketFlightSite(
                                    flight = jacketFlight,
                                    role = JacketSiteRole.CLOCK,
                                    part = FlightPart.PLAY
                                ),
                            cornerWhenPlayingDp = PlayerM3.SMALL_PLAY_CORNER_DP,
                            iconFraction = MediaBandStyle.PLAY_ICON_FRACTION,
                            testTag = "clockPlayButton"
                        )

                        Spacer(modifier = Modifier.width(MediaBandStyle.BUTTON_GAP_DP.dp))

                        M3eTonalIconButton(
                            sizeDp = MediaBandStyle.SIDE_BUTTON_SIZE_DP,
                            containerColor = clockTransport.sideContainer,
                            contentColor = clockTransport.sideIcon,
                            onClick = onNextTrack,
                            modifier = Modifier
                                .alpha(transportAlpha)
                                .jacketFlightSite(
                                    flight = jacketFlight,
                                    role = JacketSiteRole.CLOCK,
                                    part = FlightPart.NEXT
                                )
                        ) {
                            Icon(
                                imageVector = AppIcons.SkipNext,
                                contentDescription = "次の曲",
                                tint = clockTransport.sideIcon,
                                modifier = Modifier.size(MediaBandStyle.SIDE_ICON_SIZE_DP.dp)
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
 * 再生中の音楽に合わせて動く縦バーのオーディオビジュアライザー（v1.4.9 / v1.5.3）。
 *
 * 値は [AudioVisualizerMonitor] が流す 0f..1f の配列（RMS → 傾斜補正 → 全体＋帯域別の
 * ハイブリッド AGC → コントラストまで計算済み・v1.5.6 は全バー平等）。
 * ここでは **ディスプレイのフレーム（60fps+）に合わせて目標値へ補間**して描く:
 *  - FFT は最大 30fps なので、届いた値をそのまま描くとカクつく。
 *  - [withFrameNanos] のループで [VisualizerInterpolation] を使い、上げは速く・下げは
 *    ゆっくり寄せる（アプリが止まっていたときは 0.1 秒で頭打ち）。
 *  - 補間した値は `displayLevels`（`neverEqualPolicy` の状態）に入れ、Canvas の draw 側で
 *    それを読むだけにして、**再コンポーズを起こさずに毎フレーム再描画**する。
 *    時計やバッテリーの表示は再コンポーズしない。
 *  - 停止中・権限なし・端末非対応（`live == false`）のときはループを回さずゼロ負荷。
 *
 * 見た目は、無音時の線を細い横線ではなく**バーの幅と同じ真円のドット**にした（v1.5.2）。
 * 音が小さいうちは粒が並び、大きくなると上下中央から伸び縮みする。
 * v1.5.6 で山型をやめ、左から低音→高音のまま各バーが平等に動く。
 * 高さは v1.5.3 で 26dp へ広げた（[MediaBandStyle.VISUALIZER_HEIGHT_DP]）。
 */
@Composable
internal fun AudioVisualizerBars(
    monitor: AudioVisualizerMonitor,
    barCount: Int,
    active: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    val status by monitor.status.collectAsState()
    val live = active && status == AudioVisualizerStatus.ACTIVE
    val barAlpha by animateFloatAsState(
        targetValue = if (live) 0.92f else 0.22f,
        animationSpec = tween(durationMillis = 320.motionMillis()),
        label = "visualizerAlpha"
    )
    val barColor = color.copy(alpha = (color.alpha * barAlpha).coerceIn(0f, 1f))

    // 表示用の値。補間した配列を毎フレーム新しいインスタンスで入れるので、
    // 中の配列を書き換えても Canvas が古い値を描くことがない。
    // `neverEqualPolicy` で「同じ値でも」必ず通知する（配列は参照で比べられるため）。
    val displayLevels = remember(barCount) {
        mutableStateOf(FloatArray(barCount.coerceAtLeast(1)), neverEqualPolicy())
    }

    LaunchedEffect(live, barCount) {
        if (!live) {
            displayLevels.value = FloatArray(barCount.coerceAtLeast(1))
            return@LaunchedEffect
        }
        var previousNanos = 0L
        while (true) {
            withFrameNanos { nowNanos ->
                val dt = if (previousNanos == 0L) {
                    1f / VisualizerInterpolation.REFERENCE_FPS
                } else {
                    (nowNanos - previousNanos) / 1_000_000_000f
                }
                previousNanos = nowNanos
                // この状態は draw 側でだけ読むので、60fps の再描画は起きても
                // 再コンポーズは起きない（時計・バッテリー・歌詞に影響しない）。
                val next = displayLevels.value.copyOf()
                // collectAsState を使わずに直接読む（30fps の再コンポーズを起こさない）。
                VisualizerInterpolation.step(next, monitor.levels.value, dt)
                displayLevels.value = next
            }
        }
    }

    Canvas(modifier = modifier.clearAndSetSemantics { }) {
        val levels = displayLevels.value
        val count = barCount.coerceAtLeast(1)
        val gap = MediaBandStyle.VISUALIZER_BAR_GAP_DP.dp.toPx()
        val barWidth = ((size.width - gap * (count - 1)) / count).coerceAtLeast(1f)
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)
        // v1.5.2: 最小の高さをバーの幅と同じにして、丸いドット（真円）が並ぶようにする。
        val minHeight = barWidth.coerceAtMost(size.height)
        for (index in 0 until count) {
            val value = if (live && index < levels.size) {
                levels[index].coerceIn(0f, 1f)
            } else {
                0f
            }
            val barHeight = (value * size.height).coerceIn(minHeight, size.height)
            drawRoundRect(
                color = barColor,
                topLeft = Offset(
                    x = index * (barWidth + gap),
                    // v1.5.0 から上下中央揃え（無音のドットも中央に揃う）。
                    //   v1.5.6 で山型の重みを撤廃したので、高さは帯域のエネルギーだけで決まり、
                    //   左から低音→高音の並びのまま各バーが平等に伸び縮みする。
                    y = (size.height - barHeight) / 2f
                ),
                size = Size(barWidth, barHeight),
                cornerRadius = radius
            )
        }
    }
}
