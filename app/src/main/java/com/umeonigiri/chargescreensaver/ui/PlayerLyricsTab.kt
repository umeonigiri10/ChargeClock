package com.umeonigiri.chargescreensaver.ui

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LocalTextStyle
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
import androidx.compose.ui.draw.drawWithCache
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
import androidx.compose.ui.text.rememberTextMeasurer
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

/** 「歌詞」タブ。コンパクトな曲ヘッダー＋大きなカラオケ歌詞。 */
@Composable
internal fun PlayerLyricsTab(
    media: MediaInfoState,
    lyrics: PlayerLyricsInfo,
    timingOffsetMs: Int,
    artFilter: ColorFilter?,
    colors: PlayerM3Colors,
    baseAlpha: Float,
    showInterludeDots: Boolean,
    adjustActive: Boolean,
    hapticsEnabled: Boolean,
    hapticStrength: Float,
    onSeekTo: (Long) -> Unit,
    onPreviousTrack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onToggleAdjust: () -> Unit,
    onBackToSong: () -> Unit,
    /** v1.9.1: 曲タブからパーツをそのまま動かすためのスコープ。 */
    shared: PlayerSharedTransition? = null,
    /** v1.9.6: 通常画面⇄プレーヤーの1枚移動のためにジャケットの位置を記録する。 */
    jacketFlight: JacketFlightState? = null,
    /** v1.9.6: 移動のあいだミニジャケットを隠す（0f）。 */
    artAlpha: Float = 1f,
    /** v1.9.2: 歌詞の大きさの倍率（%）。 */
    fontScalePercent: Int = LyricsSizeScale.DEFAULT_PERCENT,
    /** v2.2.5: 提供元クレジット（Lyrics by 〜）をタップしたとき（提供元の切り替えシートを開く）。 */
    onAttributionClick: (() -> Unit)? = null,
    /**
     * v2.3.9: 縦画面の曲⇄歌詞タブ切替で、ミニジャケット・曲名/歌手名・操作バーの移動を
     * タブ本体と同じ時間・曲線（0.75倍速の tween）にするための差し替え。
     */
    sharedBoundsTransform: BoundsTransform? = null,
    /** v2.3.9: 歌詞の行の計測結果を持ち回る入れ物（タブを切り替えても測り直さない）。 */
    metricsCache: LyricShelfMetricsCache? = null
) {
    val haptics = rememberSettingHaptics(enabled = hapticsEnabled, strength = hapticStrength)

    Column(modifier = Modifier.fillMaxSize()) {
        // v2.3.8: 提供元クレジットはミニヘッダー（曲名横）から外し、歌詞の上へ移した
        //   （依頼「歌詞の提供元は歌詞の上に置くように」）。曲名・歌手名はヘッダー幅いっぱい。
        PlayerMiniHeader(
            media = media,
            artFilter = artFilter,
            colors = colors,
            baseAlpha = baseAlpha,
            haptics = haptics,
            onArtClick = onBackToSong,
            shared = shared,
            jacketFlight = jacketFlight,
            artAlpha = artAlpha,
            sharedBoundsTransform = sharedBoundsTransform
        )

        Spacer(modifier = Modifier.height(10.dp))

        if (lyrics.attributionVisible) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                LyricsAttributionStack(
                    credit = lyrics.effectiveCreditStack,
                    color = colors.onSurfaceFaint,
                    fontSize = CcType.Micro.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                        .testTag("playerLyricsCredit"),
                    horizontalAlignment = Alignment.End,
                    onClick = onAttributionClick
                )
            }
        }

        // v2.3.8: 50ms ごとの再生位置（行切り替え判定）は、この歌詞ビューポートの中だけで読む。
        //   以前は PlayerLyricsTab の先頭で読んでいたため、20Hz でミニヘッダー・シークバー・
        //   再生ボタンまで含むタブ全体を組み直していた。
        PlayerLyricsViewportHost(
            media = media,
            lyrics = lyrics,
            timingOffsetMs = timingOffsetMs,
            showInterludeDots = showInterludeDots,
            colors = colors,
            baseAlpha = baseAlpha,
            haptics = haptics,
            onSeekTo = onSeekTo,
            onBackToSong = onBackToSong,
            fontScalePercent = fontScalePercent,
            metricsCache = metricsCache,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )

        // v1.7.5: 下端のフェードを詰めたのに合わせて、あいだも 6dp → 2dp に。
        Spacer(modifier = Modifier.height(PlayerModeStyle.LYRIC_TO_TRANSPORT_GAP_DP.dp))

        // 歌詞タブでも、同じ位置・同じ操作でシークと再生ができる
        // v2.3.8: 再生位置の表示（時間ラベル）は 1 秒ごとの更新で十分なので、
        //   20Hz の歌詞ティックから切り離す（シークバー・ボタンの組直しを減らす）。
        PlayerTransportTimeHost(
            media = media,
            colors = colors,
            baseAlpha = baseAlpha,
            adjustActive = adjustActive,
            hapticsEnabled = hapticsEnabled,
            hapticStrength = hapticStrength,
            onSeekTo = onSeekTo,
            onPreviousTrack = onPreviousTrack,
            onTogglePlayPause = onTogglePlayPause,
            onNextTrack = onNextTrack,
            onToggleAdjust = onToggleAdjust,
            // v1.9.7: 通常画面の3ボタンとつながる（移動中は実物を隠す）
            jacketFlight = jacketFlight,
            // v1.9.1: 曲タブのシークバー・再生コントロールと入れ替わる
            modifier = Modifier.playerSharedBounds(
                key = PlayerSharedKeys.TRANSPORT,
                shared = shared,
                boundsTransform = sharedBoundsTransform
            )
        )
    }
}

/**
 * v2.3.8: 歌詞タブの歌詞ビューポート。50ms ごとの行切り替え判定をこの中だけで読む
 * （再コンポーズの範囲を歌詞エリアに閉じ込める）。
 *
 * v2.3.15: ジャケット拡大中（曲タブ）の複数行歌詞でも使えるよう、中央寄せの幅フィット・
 * 最長行幅のキャッシュ・右スワイプで曲タブへ戻る操作を選べるようにした。
 */
@Composable
internal fun PlayerLyricsViewportHost(
    media: MediaInfoState,
    lyrics: PlayerLyricsInfo,
    timingOffsetMs: Int,
    showInterludeDots: Boolean,
    colors: PlayerM3Colors,
    baseAlpha: Float,
    haptics: SettingHaptics,
    onSeekTo: (Long) -> Unit,
    onBackToSong: () -> Unit,
    fontScalePercent: Int,
    /** v2.3.9: 行の計測結果の持ち回り。 */
    metricsCache: LyricShelfMetricsCache? = null,
    /** v2.3.9: 横画面の最長行幅の実測の持ち回り。 */
    fitWidthCache: LyricFitWidthCache? = null,
    centerFitContent: Boolean = false,
    allowBackSwipe: Boolean = true,
    /** v2.3.17: 上端のフェード・現在行の上余白・下端のフェード（dp）。コンパクトな歌詞エリア用。 */
    topFadeDp: Float = PlayerModeStyle.LYRIC_FADE_DP,
    topPaddingDp: Float = PlayerModeStyle.LYRIC_TOP_PADDING_DP,
    bottomFadeDp: Float = PlayerModeStyle.LYRIC_BOTTOM_FADE_DP,
    modifier: Modifier = Modifier
) {
    // v1.9.16: 行切り替え判定の取りこぼしをなくすため 250ms → 50ms に短縮。
    var tickMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(media.isPlaying, media.title, media.durationMs) {
        tickMs = SystemClock.elapsedRealtime()
        if (!media.isPlaying) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(PlayerLyricShelf.LINE_TICK_INTERVAL_MS)
            tickMs = SystemClock.elapsedRealtime()
        }
    }
    val positionMs = media.currentPositionMs(tickMs)
    val lyricPosition = com.umeonigiri.chargescreensaver.lyrics.LyricsTiming.apply(
        positionMs = positionMs,
        offsetMs = timingOffsetMs,
        durationMs = media.durationMs
    )
    // v1.7.1: 通常画面と同じ間奏の判定（空行・前奏・歌詞と歌詞の長い空き）。
    val lyricWindow = remember(lyrics.lines, lyricPosition, media.durationMs) {
        LyricWindow.at(lyrics.lines, lyricPosition, media.durationMs)
    }
    PlayerLyricsViewport(
        lyrics = lyrics,
        currentIndex = lyricWindow.index,
        lyricWindow = lyricWindow,
        media = media,
        lyricPosition = lyricPosition,
        timingOffsetMs = timingOffsetMs,
        showInterludeDots = showInterludeDots,
        colors = colors,
        baseAlpha = baseAlpha,
        haptics = haptics,
        onSeekTo = onSeekTo,
        onBackToSong = onBackToSong,
        modifier = modifier,
        fontScalePercent = fontScalePercent,
        centerFitContent = centerFitContent,
        metricsCache = metricsCache,
        fitWidthCache = fitWidthCache,
        allowBackSwipe = allowBackSwipe,
        topFadeDp = topFadeDp,
        topPaddingDp = topPaddingDp,
        bottomFadeDp = bottomFadeDp
    )
}

/**
 * v2.3.15: 1行のライブ歌詞プレビュー（[PlayerLyricPreviewSlot]）に 50ms の再生位置ティックを
 * 付けたホスト。
 *
 * 依頼「モード切替のアニメーションがカクカクする」への対応。これまでは曲タブの先頭で
 * ティックを読んでいたため、プレビューの行が変わるたびにジャケット・曲名・操作バーまで
 * 20Hzで組み直していた。ティックをこの中だけに閉じ込める。
 */
@Composable
internal fun PlayerLyricPreviewHost(
    media: MediaInfoState,
    lyrics: PlayerLyricsInfo,
    timingOffsetMs: Int,
    showInterludeDots: Boolean,
    colors: PlayerM3Colors,
    baseAlpha: Float,
    onOpenLyrics: () -> Unit,
    modifier: Modifier = Modifier
) {
    var lyricTickMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(media.isPlaying, media.title, media.durationMs) {
        lyricTickMs = SystemClock.elapsedRealtime()
        if (!media.isPlaying) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(PlayerLyricShelf.LINE_TICK_INTERVAL_MS)
            lyricTickMs = SystemClock.elapsedRealtime()
        }
    }
    val lyricSyncMs = media.currentPositionMs(lyricTickMs)
    val lyricPosition = remember(lyrics.lines, lyricSyncMs, timingOffsetMs, media.durationMs) {
        com.umeonigiri.chargescreensaver.lyrics.LyricsTiming.apply(
            positionMs = lyricSyncMs,
            offsetMs = timingOffsetMs,
            durationMs = media.durationMs
        )
    }
    val lyricWindow = remember(lyrics.lines, lyricPosition, media.durationMs) {
        LyricWindow.at(lyrics.lines, lyricPosition, media.durationMs)
    }
    PlayerLyricPreviewSlot(
        lyrics = lyrics,
        lyricWindow = lyricWindow,
        currentLine = lyricWindow.current,
        lyricPosition = lyricPosition,
        timingOffsetMs = timingOffsetMs,
        media = media,
        showInterludeDots = showInterludeDots,
        colors = colors,
        baseAlpha = baseAlpha,
        onOpenLyrics = onOpenLyrics,
        modifier = modifier
    )
}

/** v2.3.8: 歌詞タブの操作バー。時間ラベルの更新を 1 秒ごとに抑える。 */
@Composable
private fun PlayerTransportTimeHost(
    media: MediaInfoState,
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
    jacketFlight: JacketFlightState?,
    modifier: Modifier = Modifier
) {
    var tickMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(media.isPlaying, media.title, media.durationMs) {
        tickMs = SystemClock.elapsedRealtime()
        if (!media.isPlaying) return@LaunchedEffect
        while (true) {
            delay(1_000L)
            tickMs = SystemClock.elapsedRealtime()
        }
    }
    PlayerTransport(
        media = media,
        currentMs = media.currentPositionMs(tickMs),
        colors = colors,
        baseAlpha = baseAlpha,
        adjustActive = adjustActive,
        hapticsEnabled = hapticsEnabled,
        hapticStrength = hapticStrength,
        onSeekTo = onSeekTo,
        onPreviousTrack = onPreviousTrack,
        onTogglePlayPause = onTogglePlayPause,
        onNextTrack = onNextTrack,
        onToggleAdjust = onToggleAdjust,
        jacketFlight = jacketFlight,
        modifier = modifier
    )
}

/**
 * 歌詞タブ上部のコンパクトな曲ヘッダー（ミニジャケット＋曲名＋歌手名）。
 *
 * v2.3.8: 提供元クレジットはヘッダーの曲名横から外し、歌詞の上（[PlayerLyricsTab]）へ移した。
 *
 * v1.7.7: 左の**ミニジャケットをタップすると「曲」タブへ戻る**（依頼：「歌詞表示拡大中に
 * アルバムのジャケットタップしたらジャケット拡大にして(滑らかなアニメーションで)」）。
 * 戻ったときの切れ替わりは上の `AnimatedContent` が 0.75 倍速で見せる。
 */
@Composable
internal fun PlayerMiniHeader(
    media: MediaInfoState,
    artFilter: ColorFilter?,
    colors: PlayerM3Colors,
    baseAlpha: Float,
    haptics: SettingHaptics,
    onArtClick: () -> Unit,
    /** v1.9.1: 曲タブの大ジャケット・曲名からパーツをそのまま動かすためのスコープ。 */
    shared: PlayerSharedTransition? = null,
    /** v1.9.6: 通常画面⇄プレーヤーの1枚移動のために、ミニジャケットの位置を記録する。 */
    jacketFlight: JacketFlightState? = null,
    /** v1.9.6: 移動のあいだミニジャケットを隠す（0f）。 */
    artAlpha: Float = 1f,
    /**
     * v2.1.20: 横画面のタブ切替で、ミニジャケットの縮小時間を共有ジャケットと揃える。
     * v2.1.23: 曲名・歌手名（INFO）の移動にも同じものを使う。
     */
    sharedBoundsTransform: BoundsTransform? = null,
    modifier: Modifier = Modifier
) {
    JacketSiteLifecycle(flight = jacketFlight, role = JacketSiteRole.PLAYER)
    val artBitmap = media.albumArt
    val artImage: ImageBitmap? = remember(artBitmap) { artBitmap?.asImageBitmap() }
    Surface(
        color = colors.surfaceContainer,
        shape = RoundedCornerShape(PlayerModeStyle.MINI_HEADER_CORNER_DP.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        // v2.3.8: 提供元クレジットを歌詞の上へ移したので、曲名・歌手名がヘッダーの幅いっぱいを使える。
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    // v1.9.1: 曲タブの大ジャケットから、そのまま縮んでここへ来る
                    .playerSharedBounds(
                        key = PlayerSharedKeys.ART,
                        shared = shared,
                        resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(),
                        boundsTransform = sharedBoundsTransform
                    )
                    .size(PlayerModeStyle.MINI_ART_DP.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.surfaceContainerHigh)
                    // v1.9.6: 開閉の移動中は実物を隠す（位置は確保したまま）。
                    .alpha(artAlpha)
                    .jacketFlightSite(
                        flight = jacketFlight,
                        role = JacketSiteRole.PLAYER,
                        cornerRatio = 10f / PlayerModeStyle.MINI_ART_DP
                    )
                    // v1.7.7: タップでジャケット拡大（曲タブ）へ戻る。
                    //   押したことが分かるよう、他の操作と同じハプティクスを鳴らす。
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        haptics.click()
                        onArtClick()
                    }
                    .testTag("playerMiniArt"),
                contentAlignment = Alignment.Center
            ) {
                if (artImage != null) {
                    Image(
                        bitmap = artImage,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        colorFilter = artFilter,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = AppIcons.MusicNote,
                        contentDescription = null,
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier
                    .weight(1f)
                    // v1.9.1: 曲タブの曲名・歌手名から、そのままここへ動く
                    // v2.1.23: 横画面ではジャケットと同じ boundsTransform で移動させる。
                    .playerSharedBounds(
                        key = PlayerSharedKeys.INFO,
                        shared = shared,
                        // v1.9.4: 文字は Fit の縮尺で動かす。以前の幅いっぱいの縮尺（FillWidth）は、
                        //   移動の途中で文字が枠からはみ出し、プレーヤー側の文字と2重に重なって
                        //   見えた。Fit なら字の形も縦横比も崩れず、枠からはみ出さない。
                        //   ※ 組み直し（RemeasureToBounds）は枠と文字の大きさが互いに影響して
                        //     組み立てが止まらなくなる（実測）ので使わない。
                        resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(
                            contentScale = ContentScale.Fit,
                            alignment = Alignment.Center
                        ),
                        boundsTransform = sharedBoundsTransform
                    )
            ) {
                Text(
                    text = media.title,
                    color = colors.onSurface,
                    fontSize = CcType.SectionTitle.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = media.artist,
                    color = colors.onSurfaceVariant,
                    fontSize = CcType.Label.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * 曲名・歌手名のまとまり（v1.9.0 に [PlayerSongTab] から切り出し）。
 *
 * 曲が変わるときは、ジャケットと同じ向きにスライド＋フェードで入れ替える（v1.8.4）。
 * 縦向き（[PlayerSongTab]）と横向き（[PlayerSongTabWide]）の両方から使う。
 * v2.2.10: 提供元クレジットはここには入れず、歌詞拡大モードでは別行の2行クレジット
 * （[LyricsAttributionStack]）に出す。曲タブではビジュアライザーの下に従来どおり出す。
 */
@Composable
internal fun PlayerSongInfo(
    media: MediaInfoState,
    trackKey: String,
    direction: TrackDirection,
    lyrics: PlayerLyricsInfo,
    colors: PlayerM3Colors,
    /** v1.9.7: 通常画面⇄プレーヤーの移動のために、曲名・歌手名の位置を記録する。 */
    jacketFlight: JacketFlightState? = null,
    modifier: Modifier = Modifier
) {
    // 曲名・歌手名の計測が消えたら忘れる（開閉のときはフェードに任せる）。
    JacketSiteLifecycle(flight = jacketFlight, role = JacketSiteRole.PLAYER, part = FlightPart.INFO)
    // 曲名・歌手名・提供元クレジット（左揃え・Apple Music 風）
    //   v1.8.4: 曲が変わるときは、ジャケットと同じ向きにスライド＋フェードで入れ替える。
    AnimatedContent(
        targetState = trackKey,
        transitionSpec = {
            val fade = tween<Float>(durationMillis = ART_TRACK_FADE_MS.motionMillis())
            val slide = tween<androidx.compose.ui.unit.IntOffset>(
                durationMillis = ART_TRACK_SLIDE_MS.motionMillis(),
                easing = FastOutSlowInEasing
            )
            val enter = fadeIn(fade) +
                slideInHorizontally(slide) { width ->
                    PlayerSwipe.infoEnterOffsetPx(direction, width.toFloat())
                }
            val exit = fadeOut(fade) +
                slideOutHorizontally(slide) { width ->
                    PlayerSwipe.infoExitOffsetPx(direction, width.toFloat())
                }
            enter togetherWith exit
        },
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopStart,
        label = "playerSongInfo"
    ) { shownKey ->
        // 抜けていく側は、その曲の曲名・歌手名のまま流れていく（新しい曲名へ差し替わらない）。
        val info = remember(shownKey) { media }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp)
                .testTag("playerSongInfo")
                // v1.9.7: 開閉の移動中は、この実物を隠し（場所は確保）、
                //   最前面の1組が同じ文字を運ぶ。
                .alpha(if (jacketFlight?.isHidden(FlightPart.INFO) == true) 0f else 1f)
                .jacketFlightSite(
                    flight = jacketFlight,
                    role = JacketSiteRole.PLAYER,
                    part = FlightPart.INFO
                )
        ) {
            Text(
                text = info.title,
                color = colors.onSurface,
                fontSize = PlayerModeStyle.TITLE_FONT_SIZE_SP.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                style = TextStyle(letterSpacing = (-0.4).sp),
                modifier = Modifier
                    .fillMaxWidth()
                    .basicMarquee(
                        iterations = MediaMarquee.ITERATIONS,
                        repeatDelayMillis = MediaMarquee.REPEAT_DELAY_MS,
                        initialDelayMillis = MediaMarquee.INITIAL_DELAY_MS,
                        velocity = MediaMarquee.velocity
                    )
            )
            if (info.artist.isNotBlank()) {
                Spacer(modifier = Modifier.height(PlayerModeStyle.TITLE_ARTIST_GAP_DP.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = info.artist,
                        color = colors.onSurfaceVariant,
                        fontSize = PlayerModeStyle.ARTIST_FONT_SIZE_SP.sp,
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
                }
            }
        }
    }
}

/**
 * 1行ライブ歌詞プレビュー（v1.9.0 に [PlayerSongTab] から切り出し）。
 *
 *  - 歌詞の行 ⇄ 間奏の「・・・」は [InterludeCrossfade] で濃さを入れ替える（v1.7.4）
 *  - 行から行へは、進む向きを持った縦スライド＋フェードで入れ替える（v1.8.1）
 *  - 歌詞のある曲 ⇄ ない曲で枠ごと伸縮し、空いたスペースを滑らかに埋める（v1.8.5）
 */
@Composable
internal fun PlayerLyricPreviewSlot(
    lyrics: PlayerLyricsInfo,
    lyricWindow: LyricWindow,
    currentLine: LyricLine?,
    lyricPosition: Long,
    timingOffsetMs: Int,
    media: MediaInfoState,
    showInterludeDots: Boolean,
    colors: PlayerM3Colors,
    baseAlpha: Float,
    onOpenLyrics: () -> Unit,
    modifier: Modifier = Modifier
) {
    // 1行ライブ歌詞プレビュー（タップで歌詞タブへ）
    // v1.7.4: 歌詞 ⇄「・・・」は滑らかに入れ替える（歌詞タブと同じ）。
    // v1.8.1: 歌詞の行が変わるときも、フェード＋縦スライドで滑らかに動かす。
    // v1.8.5: 歌詞のある曲 ⇄ ない曲の切り替えで、上の余白ごと枠が 1 フレームで
    //   現れたり消えたりして下の段がガクッと動いていた。枠（と余白）を
    //   AnimatedVisibility で伸縮＋フェードさせ、空いたスペースを滑らかに埋める／開く。
    val previewDots = lyrics.hasLines && lyricWindow.isInterlude && showInterludeDots
    val previewText = currentLine?.text?.isNotBlank() == true
    val previewLine = remember(lyricWindow.index, currentLine?.text) {
        PlayerLyricPreviewLine(index = lyricWindow.index, text = currentLine?.text.orEmpty())
    }
    val previewLiveKind = PlayerPreviewReveal.liveKind(
        previewDots = previewDots,
        previewText = previewText,
        loading = lyrics.loading
    )
    AnimatedVisibility(
        visible = PlayerPreviewReveal.isVisible(
            previewDots = previewDots,
            previewText = previewText,
            loading = lyrics.loading
        ),
        enter = expandVertically(
            animationSpec = tween(
                durationMillis = PlayerPreviewReveal.expandMillis(),
                easing = FastOutSlowInEasing
            ),
            // 曲名の下から下へ伸びる（下の段を押し下げる）向きに開く。
            expandFrom = Alignment.Top
        ) + fadeIn(tween(PlayerPreviewReveal.fadeInMillis())),
        exit = shrinkVertically(
            animationSpec = tween(
                durationMillis = PlayerPreviewReveal.shrinkMillis(),
                easing = FastOutSlowInEasing
            ),
            shrinkTowards = Alignment.Top
        ) + fadeOut(tween(PlayerPreviewReveal.fadeOutMillis())),
        label = "playerPreviewReveal"
    ) {
        // 閉じるあいだは、直前まで出ていた中身（「歌詞取得中…」か歌詞）のまま縮める。
        // 空の帯が縮んでいくように見えるのを防ぐ（通常画面の歌詞パネルと同じ）。
        var heldKind by remember { mutableStateOf(PlayerPreviewKind.LYRICS) }
        LaunchedEffect(previewLiveKind) {
            if (previewLiveKind != null) heldKind = previewLiveKind
        }
        val shownKind = PlayerPreviewReveal.closingKind(previewLiveKind, heldKind)
        Column(modifier = Modifier.fillMaxWidth()) {
            Spacer(modifier = Modifier.height(PlayerModeStyle.INFO_TO_PREVIEW_GAP_DP.dp))
            PlayerLyricPreview(
                colors = colors,
                baseAlpha = baseAlpha,
                onClick = onOpenLyrics
            ) {
                // v1.8.5: 「歌詞取得中…」⇄ 歌詞／「・・・」もクロスフェードで入れ替える
                //   （読み込みが終わった瞬間に文字がパッと差し替わらないように）。
                AnimatedContent(
                    targetState = shownKind,
                    transitionSpec = {
                        fadeIn(tween(PlayerPreviewReveal.kindFadeMillis())) togetherWith
                            fadeOut(tween(PlayerPreviewReveal.kindFadeMillis()))
                    },
                    label = "playerPreviewKind"
                ) { kind ->
                    when (kind) {
                        PlayerPreviewKind.LOADING -> Text(
                            text = "歌詞取得中…",
                            color = colors.onSurfaceFaint,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(
                                horizontal = PREVIEW_TEXT_SIDE_PADDING_DP.dp,
                                vertical = 11.dp
                            )
                        )
                        PlayerPreviewKind.LYRICS -> PreviewLyricContent(
                            previewDots = previewDots,
                            previewText = previewText,
                            previewLine = previewLine,
                            lyrics = lyrics,
                            media = media,
                            lyricPosition = lyricPosition,
                            timingOffsetMs = timingOffsetMs,
                            colors = colors,
                            lyricWindow = lyricWindow
                        )
                    }
                }
            }
        }
    }
}

/**
 * 歌詞タブの歌詞一覧（上下フェード＋右スワイプで曲タブへ）。v1.9.0 に [PlayerLyricsTab] から切り出し。
 *
 * 縦向きは画面の残りいっぱいに、横向きは右ペインいっぱいに置く（高さは呼び出し側が決める）。
 */
@Composable
internal fun PlayerLyricsViewport(
    lyrics: PlayerLyricsInfo,
    currentIndex: Int,
    lyricWindow: LyricWindow,
    media: MediaInfoState,
    lyricPosition: Long,
    timingOffsetMs: Int,
    showInterludeDots: Boolean,
    colors: PlayerM3Colors,
    baseAlpha: Float,
    haptics: SettingHaptics,
    onSeekTo: (Long) -> Unit,
    onBackToSong: () -> Unit,
    modifier: Modifier = Modifier,
    /** v1.9.2: 歌詞の大きさの倍率（%）。 */
    fontScalePercent: Int = LyricsSizeScale.DEFAULT_PERCENT,
    /**
     * v2.1.20: 横画面の歌詞タブ用。歌詞ブロックの幅を「いちばん長い行」の幅に合わせて
     * 中央に置く（行頭・文字自体は左揃えのまま）。呼び出し側が渡す幅が最大幅の上限になる。
     */
    centerFitContent: Boolean = false,
    /** v2.3.9: 歌詞の行の計測結果を持ち回る入れ物（タブを切り替えても測り直さない）。 */
    metricsCache: LyricShelfMetricsCache? = null,
    /** v2.3.9: 横画面の「いちばん長い行」の実測幅を持ち回る入れ物。 */
    fitWidthCache: LyricFitWidthCache? = null,
    /**
     * v2.3.9: 右スワイプで曲タブへ戻る操作を付けるか。
     * 横画面の曲タブ（ジャケット拡大）の中に同じ歌詞表示を置くときは false にする
     * （親の左右スワイプで歌詞タブへ移る操作と競合させない）。
     */
    allowBackSwipe: Boolean = true,
    /** v2.3.17: 上端のフェード・現在行の上余白・下端のフェード（dp）。 */
    topFadeDp: Float = PlayerModeStyle.LYRIC_FADE_DP,
    topPaddingDp: Float = PlayerModeStyle.LYRIC_TOP_PADDING_DP,
    bottomFadeDp: Float = PlayerModeStyle.LYRIC_BOTTOM_FADE_DP
) {
    var dragTotal by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    val thresholdPx = with(density) { PlayerModeStyle.TAB_SWIPE_THRESHOLD_DP.dp.toPx() }
    Box(
        modifier = modifier
            .testTag("playerLyricsView")
            // 上下のフェード（BlendMode.DstIn）をこの箱の中だけに閉じ込める。
            //   Offscreen にしないと、ブレンドが画面全体の描画に効いてしまい、
            //   背景が透ける（実機では壁紙が見える）ことがある。
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .clipToBounds()
            .pointerInput(allowBackSwipe) {
                if (!allowBackSwipe) return@pointerInput
                // 右へスワイプすると「曲」タブへ戻る（左は何もしない）。
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (dragTotal >= thresholdPx) onBackToSong()
                        dragTotal = 0f
                    },
                    onDragCancel = { dragTotal = 0f },
                    onHorizontalDrag = { change, amount ->
                        dragTotal += amount
                        if (abs(dragTotal) > viewConfiguration.touchSlop) change.consume()
                    }
                )
            }
            .drawWithCache {
                // v2.3.9: 上下のフェード用ブラシを描画のたびに作らず、大きさが変わるまで使い回す
                //   （以前は drawWithContent の中で毎フレーム Brush を 2 つ作っていた）。
                val fade = topFadeDp.dp.toPx()
                val bottomFade = bottomFadeDp.dp.toPx()
                val topBrush = Brush.verticalGradient(
                    0f to Color.Transparent,
                    1f to Color.Black,
                    startY = 0f,
                    endY = fade
                )
                val bottomBrush = Brush.verticalGradient(
                    0f to Color.Black,
                    1f to Color.Transparent,
                    startY = size.height - bottomFade,
                    endY = size.height
                )
                onDrawWithContent {
                    drawContent()
                    // 上下端を滑らかに消す（BlendMode.DstIn の縦グラデーションマスク）
                    drawRect(brush = topBrush, blendMode = BlendMode.DstIn)
                    // v1.7.5: 下端はごく控えめに（v1.7.4 は上端と同じ 28dp で、
                    //   シークバーまで不自然に空いていた）。
                    drawRect(brush = bottomBrush, blendMode = BlendMode.DstIn)
                }
            }
    ) {
        when {
            lyrics.hasLines -> if (centerFitContent) {
                // v2.1.20: 依頼「まだ歌詞拡大モードの右の空きが気になる」「左揃えはキープしたい」。
                //   いちばん長い行の幅（＋左右の余白）を歌詞ブロックの幅にし、そのブロックを
                //   右ペインの中央に置く。ブロックの中の行頭・文字は左揃えのままなので、
                //   右側だけが大きく空かず、左右の余白がバランスよくなる。
                BoxWithConstraints(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    val fitDensity = LocalDensity.current
                    val fitMeasurer = rememberTextMeasurer()
                    val fitBaseStyle = LocalTextStyle.current
                    val fitFontSp = LyricsSizeScale.sp(
                        PlayerModeStyle.LYRIC_CURRENT_FONT_SIZE_SP,
                        fontScalePercent
                    )
                    val fitLineHeightSp = LyricsSizeScale.sp(
                        PlayerModeStyle.LYRIC_CURRENT_LINE_HEIGHT_SP,
                        fontScalePercent
                    )
                    val fitStyle = remember(fitBaseStyle, fitFontSp, fitLineHeightSp) {
                        LyricRowFit.rowTextStyle(
                            base = fitBaseStyle,
                            fontSize = fitFontSp.sp,
                            lineHeight = fitLineHeightSp.sp,
                            bold = true,
                            textAlign = TextAlign.Start
                        )
                    }
                    val fitSignature = remember(fitStyle, fitDensity) {
                        var h = fitStyle.hashCode().toLong()
                        h = h * 31L + fitDensity.density.toBits()
                        h = h * 31L + fitDensity.fontScale.toBits()
                        h
                    }
                    val widestLinePx = remember(lyrics.lines, fitStyle, fitDensity, fitWidthCache) {
                        // v2.3.9: 曲の全行を1行ずつ組み直していたため、横画面で歌詞タブを開くと
                        //   最初のフレームで最大100行以上を測っていた（切り替えのカクつきの原因）。
                        //   実測結果を持ち回る入れ物に残し、2回目以降は計算しない。
                        //   計測も1行の折り返しをしない `maxLines = 1, softWrap = false` にする。
                        val measure = {
                            var widest = 0f
                            lyrics.lines.forEach { line ->
                                if (line.text.isNotBlank()) {
                                    val w = fitMeasurer.measure(
                                        text = AnnotatedString(line.text),
                                        style = fitStyle,
                                        overflow = TextOverflow.Clip,
                                        softWrap = false,
                                        maxLines = 1
                                    ).size.width.toFloat()
                                    if (w > widest) widest = w
                                }
                            }
                            widest
                        }
                        fitWidthCache?.getOrMeasure(lyrics.lines, fitSignature, measure) ?: measure()
                    }
                    val maxBlockPx = with(fitDensity) { maxWidth.toPx() }
                    val gutterPx = with(fitDensity) { LyricRowFit.SIDE_GUTTER_DP.dp.toPx() }
                    val safetyPx = with(fitDensity) {
                        (PlayerModeStyle.PLAYER_LYRICS_WIDE_BLOCK_SIDE_SAFETY_DP * 2f).dp.toPx()
                    }
                    val blockWidthDp = with(fitDensity) {
                        (widestLinePx + gutterPx * 2f + safetyPx)
                            .coerceAtMost(maxBlockPx)
                            .coerceAtLeast(1f)
                            .toDp()
                    }
                    PlayerLyricShelfView(
                        lines = lyrics.lines,
                        currentIndex = currentIndex,
                        positionIsInterlude = lyricWindow.isInterlude,
                        interludeStartMs = lyricWindow.interludeStartMs,
                        interludeEndMs = lyricWindow.interludeEndMs,
                        media = media,
                        positionMs = lyricPosition,
                        timingOffsetMs = timingOffsetMs,
                        showInterludeDots = showInterludeDots,
                        color = colors.onSurface,
                        baseAlpha = baseAlpha,
                        haptics = haptics,
                        onSeekTo = onSeekTo,
                        modifier = Modifier
                            .width(blockWidthDp)
                            .fillMaxHeight()
                            .testTag("playerLyricsWideShelf"),
                        fontScalePercent = fontScalePercent,
                        metricsCache = metricsCache,
                        topPaddingDp = topPaddingDp
                    )
                }
            } else {
                PlayerLyricShelfView(
                    lines = lyrics.lines,
                    currentIndex = currentIndex,
                    positionIsInterlude = lyricWindow.isInterlude,
                    interludeStartMs = lyricWindow.interludeStartMs,
                    interludeEndMs = lyricWindow.interludeEndMs,
                    media = media,
                    positionMs = lyricPosition,
                    timingOffsetMs = timingOffsetMs,
                    showInterludeDots = showInterludeDots,
                    color = colors.onSurface,
                    baseAlpha = baseAlpha,
                    haptics = haptics,
                    onSeekTo = onSeekTo,
                    fontScalePercent = fontScalePercent,
                    metricsCache = metricsCache,
                    topPaddingDp = topPaddingDp
                )
            }
            lyrics.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "歌詞取得中…",
                    color = colors.onSurfaceFaint,
                    fontSize = 15.sp
                )
            }
            else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = "歌詞がありません",
                    color = colors.onSurfaceFaint,
                    fontSize = 15.sp
                )
            }
        }
    }
}

/**
 * 横向きの左ペインの下に置く、通知1件ぶんのスロット（v1.9.1）。
 *
 * 依頼：「ジャケット拡大時、通知が来てない時はもっとジャケットを大きくしといて
 * （通知がきたら上に小さくなりながら移動、アニメーションは滑らかに）」。
 *
 * v1.9.0 は通知が無くても [PlayerModeStyle.notificationAreaHeightDp] の高さを
 * 常に空けていたため、その分だけ左ペインのジャケットが小さかった。
 * ここでは通知があるときだけ高さを確保し、無いときは 0dp へ縮めて、
 * 空いた高さをジャケットに読ませる。
 *
 * v2.1.15: タイミング調整はこのスロットに含めない（開閉で高さを変えない）。
 * 高さの補間と同じ長さ・曲線（[PlayerModeStyle.NOTIFICATION_SLOT_ANIM_MS] / FastOutSlowInEasing）で
 * ジャケットの縮小サイズを補間できるよう、中身の自然な高さを [onNaturalHeightChanged] で親へ伝える。
 *
 * 高さはスロット自身の実測（大きい文字サイズの端末でも切れない）を使い、
 * カードは下端に揃えて、下から出てくるように見せる。
 */
@Composable
internal fun PlayerReservedNotificationSlot(
    /** 高さを確保するか（通知がある）。 */
    reserved: Boolean,
    content: @Composable (Modifier) -> Unit,
    /** v2.1.15: 中身の実測の自然な高さ（px）。親のジャケット縮小サイズ計算に使う。 */
    onNaturalHeightChanged: ((Int) -> Unit)? = null
) {
    val density = LocalDensity.current
    var naturalHeightPx by remember { mutableIntStateOf(0) }
    val fallbackDp = PlayerModeStyle
        .notificationAreaHeightDp(measuredCardDp = 0f, count = 1)
        .dp
    val naturalDp = if (naturalHeightPx > 0) {
        with(density) { naturalHeightPx.toDp() }
    } else {
        fallbackDp
    }
    val height by animateDpAsState(
        targetValue = if (reserved) naturalDp else 0.dp,
        animationSpec = tween(
            PlayerModeStyle.NOTIFICATION_SLOT_ANIM_MS.motionMillis(),
            easing = FastOutSlowInEasing
        ),
        label = "playerWideNotificationSlot"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            .clipToBounds()
            .testTag("playerWideNotificationSlot"),
        contentAlignment = Alignment.BottomCenter
    ) {
        // 高さ0のときも中身を本来の高さで測っておく（次に出すときに使う）。
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(align = Alignment.Bottom, unbounded = true)
                .onSizeChanged { size ->
                    if (size.height > 0 && size.height != naturalHeightPx) {
                        naturalHeightPx = size.height
                        onNaturalHeightChanged?.invoke(size.height)
                    }
                }
        ) {
            content(Modifier.fillMaxWidth())
        }
    }
}

/**
 * v2.3.9: 横画面の歌詞ブロック幅に使う「いちばん長い行」の実測幅を、タブを切り替えても覚えておく入れ物。
 *
 * 歌詞の行の並び（リストの実体）と文字設定（[signature]）が同じあいだは、前の実測値をそのまま返す。
 * 状態ではないので、読み書きしても再コンポーズは起きない。
 */
internal class LyricFitWidthCache {
    private var linesRef: List<LyricLine>? = null
    private var signature: Long = 0L
    private var value: Float = Float.NaN

    fun getOrMeasure(lines: List<LyricLine>, signature: Long, measure: () -> Float): Float {
        if (linesRef === lines && this.signature == signature && !value.isNaN()) return value
        val measured = measure()
        linesRef = lines
        this.signature = signature
        value = measured
        return measured
    }
}
