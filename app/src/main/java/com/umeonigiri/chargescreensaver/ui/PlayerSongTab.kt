package com.umeonigiri.chargescreensaver.ui

import android.os.Build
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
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
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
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
import com.umeonigiri.chargescreensaver.data.JacketLyricsDisplay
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

/** 「曲」タブ。 */
@Composable
internal fun PlayerSongTab(
    media: MediaInfoState,
    lyrics: PlayerLyricsInfo,
    lyricsPositionMs: Long,
    timingOffsetMs: Int,
    artFilter: ColorFilter?,
    visualizer: AudioVisualizerMonitor,
    showVisualizer: Boolean,
    showInterludeDots: Boolean,
    artSizeDp: Float,
    colors: PlayerM3Colors,
    baseAlpha: Float,
    adjustActive: Boolean,
    hapticsEnabled: Boolean,
    hapticStrength: Float,
    onOpenLyrics: () -> Unit,
    onPreviousTrack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleAdjust: () -> Unit,
    /** v1.9.1 / v2.5.9: ジャケットのスライド量（アンビエントを薄くするために親が読む。持ち主つき）。 */
    dragFade: AmbientDragFade? = null,
    /** v1.9.1: 歌詞タブへ切り替えるときに、パーツをそのまま動かすためのスコープ。 */
    shared: PlayerSharedTransition? = null,
    /** v1.9.6: 通常画面⇄プレーヤーの1枚移動のためにジャケットの位置を記録する。 */
    jacketFlight: JacketFlightState? = null,
    /** v1.9.6: 移動のあいだ大ジャケットを隠す（0f）。 */
    artAlpha: Float = 1f,
    /** v2.2.5: 提供元クレジット（Lyrics by 〜）をタップしたとき（提供元の切り替えシートを開く）。 */
    onAttributionClick: (() -> Unit)? = null,
    /**
     * v2.3.9: 縦画面の曲⇄歌詞タブ切替で、ジャケット・曲名/歌手名・操作バーの移動を
     * タブ本体と同じ時間・曲線（0.75倍速の tween）にするための差し替え。
     * null のときは従来の既定のバネ。
     */
    sharedBoundsTransform: BoundsTransform? = null,
    /** v2.3.15: ジャケット拡大中（縦画面）の歌詞表示スタイル。既定は複数行（歌詞拡大モード風）。 */
    jacketLyricsDisplay: JacketLyricsDisplay = JacketLyricsDisplay.DEFAULT,
    /** v2.3.15: 複数行の歌詞を出すときの行の計測結果（歌詞タブと使い回す）。 */
    metricsCache: LyricShelfMetricsCache? = null,
    /** v2.3.15: 複数行の歌詞を出すときの文字サイズ倍率（%）。 */
    lyricsFontScalePercent: Int = LyricsSizeScale.DEFAULT_PERCENT,
    /**
     * v2.3.18: 複数行の歌詞エリアの高さ上限（dp）。[PlayerModeStyle.portraitJacketLayout] が
     * ジャケットと同時に配分した値。負・未指定なら従来の 112dp×倍率（システム文字サイズ連動）。
     */
    lyricsAreaMaxHeightDp: Float = -1f
) {
    val artBitmap = media.albumArt
    val artImage: ImageBitmap? = remember(artBitmap) { artBitmap?.asImageBitmap() }
    // v1.8.4: 曲送りの向き。スワイプでも操作バーの前へ／次へでも同じ向きを持たせ、
    //   ジャケットと曲情報が「どちらから入ってどちらへ抜けるか」を揃える。
    val trackKey = media.title + "\u0000" + media.artist + "\u0000" + media.durationMs
    var direction by remember { mutableStateOf(TrackDirection.NEXT) }
    val goNext: () -> Unit = {
        direction = TrackDirection.NEXT
        onNextTrack()
    }
    val goPrevious: () -> Unit = {
        direction = TrackDirection.PREVIOUS
        onPreviousTrack()
    }
    // v1.7.1: 通常画面と同じ間奏の判定（間奏・前奏・歌詞と歌詞の長い空き）を使う。
    // v2.3.15: 50ms ごとの再生位置ティックは、1行プレビュー／複数行の歌詞ビューポートの
    //   中だけで読む（以前はこの関数の先頭で読んでいたため、行が変わるたびにジャケット・
    //   曲名・操作バーまで 20Hz で組み直されていた）。
    // v2.3.15: 複数行の歌詞（行タップのシーク）で使うハプティクス。
    val haptics = rememberSettingHaptics(enabled = hapticsEnabled, strength = hapticStrength)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("playerSongTab")
            // v2.1.19: [曲|歌詞] ピル削除に伴い、曲タブの余白を左へスワイプしても歌詞タブへ。
            //   ジャケットの左右スワイプ（曲送り）やシークバーは子が先にドラッグを消費するので干渉しない。
            .playerTabSwipe(onSwipeLeft = onOpenLyrics),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // v1.9.13: 上に余白を取って中央に置くのをやめ、全体を上へ寄せた（依頼：「全体のUIをもう少し上に上げ」）。
        //   余った高さは、下の「操作バーの下・通知の上」に落とす。
        PlayerArtwork(
            image = artImage,
            colorFilter = artFilter,
            isPlaying = media.isPlaying,
            colors = colors,
            size = artSizeDp.dp,
            trackKey = trackKey,
            direction = direction,
            dragFade = dragFade,
            onPreviousTrack = goPrevious,
            onNextTrack = goNext,
            jacketFlight = jacketFlight,
            artAlpha = artAlpha,
            // v1.9.1: 歌詞タブのミニジャケットへ、そのまま縮んで動く
            modifier = Modifier.playerSharedBounds(
                key = PlayerSharedKeys.ART,
                shared = shared,
                resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(),
                boundsTransform = sharedBoundsTransform
            )
        )

        Spacer(modifier = Modifier.height(PlayerModeStyle.ART_TO_TITLE_GAP_DP.dp))

        // v1.9.13: 曲名・歌手名の**右横（同じ行）**にビジュアライザーを並べる。
        //   依頼：「ビジュアライザーは曲名・歌手名の右横（同じ行）に並べるイメージ」
        //   「ジャケット拡大中はビジュアライザーを曲名の部分に表示し、その分操作部分を上に上げ」。
        //   曲名側を weight(1f) にして、長い曲名でもビジュアライザーと重ならないようにする。
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            // 曲名・歌手名（v2.2.5: 提供元クレジットは右のビジュアライザーの真下へ移した）
            PlayerSongInfo(
                media = media,
                trackKey = trackKey,
                direction = direction,
                lyrics = lyrics,
                colors = colors,
                jacketFlight = jacketFlight,
                modifier = Modifier
                    .weight(1f)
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
            )

            // v2.2.5: 6本のビジュアライザー（曲名の行の右横）と、そのすぐ下に右揃えの提供元クレジット。
            //   依頼：「Lyrics by〜の文字はビジュアライザーのすぐ下に配置」。
            if (showVisualizer || lyrics.attributionVisible) {
                Column(
                    modifier = Modifier.padding(start = PlayerModeStyle.TITLE_TO_VISUALIZER_GAP_DP.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    if (showVisualizer) {
                        Box(
                            modifier = Modifier
                                .width(PlayerModeStyle.VISUALIZER_WIDTH_DP.dp)
                                // 曲名の行に高さを揃える（歌手名の行には広がらない）。
                                .height(PlayerModeStyle.SONG_INFO_TITLE_LINE_DP.dp),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            AudioVisualizerBars(
                                monitor = visualizer,
                                barCount = 6,
                                active = media.isPlaying,
                                color = colors.onSurface.copy(alpha = colors.onSurface.alpha * 0.88f),
                                modifier = Modifier
                                    .width(PlayerModeStyle.VISUALIZER_WIDTH_DP.dp)
                                    .height(PlayerModeStyle.VISUALIZER_HEIGHT_DP.dp)
                            )
                        }
                    }
                    if (lyrics.attributionVisible) {
                        // ビジュアライザーのすぐ下（右揃え・タップで提供元切り替え）。
                        LyricsAttributionText(
                            text = lyrics.attributionLabel,
                            color = colors.onSurfaceFaint,
                            fontSize = CcType.Micro.sp,
                            onClick = onAttributionClick,
                            links = lyrics.attributionLinks
                        )
                    }
                }
            }
        }

        // v2.3.15: ジャケット拡大中の歌詞表示。既定の複数行（歌詞拡大モード風）では、
        //   曲名・歌手名の下〜操作バーの上を歌詞エリアにして、歌詞拡大モードと同じ
        //   カラオケ歌詞（前後の行・スイープ・グロー・行タップでシーク）を出す。
        //   設定で従来の1行ライブ歌詞プレビューにも切り替えられる。
        if (jacketLyricsDisplay == JacketLyricsDisplay.MULTI_LINE) {
            Spacer(modifier = Modifier.height(PlayerModeStyle.PORTRAIT_JACKET_LYRICS_TOP_GAP_DP.dp))
            // v2.3.17: 依頼「ジャケットをもっと大きくし、歌詞のエリアは小さくして」。
            //   weight(1f) で残りの高さを全部食うのをやめ、コンパクトな高さ（約112dp）を
            //   上限にして、余った縦スペースはジャケットへ回す（残りは操作バーの下に空く）。
            //   fill = false なので、画面が低くて残りが上限に届かないときは縮んで収まる。
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(
                        max = (if (lyricsAreaMaxHeightDp >= 0f && lyricsAreaMaxHeightDp.isFinite()) {
                            lyricsAreaMaxHeightDp
                        } else {
                            PlayerModeStyle.portraitJacketLyricsHeightDp(
                                lyricsFontScalePercent,
                                LocalDensity.current.fontScale
                            )
                        }).dp
                    )
                    .testTag("playerJacketLyricsShelf")
            ) {
                when {
                    lyrics.hasLines -> PlayerLyricsViewportHost(
                        media = media,
                        lyrics = lyrics,
                        timingOffsetMs = timingOffsetMs,
                        showInterludeDots = showInterludeDots,
                        colors = colors,
                        baseAlpha = baseAlpha,
                        haptics = haptics,
                        onSeekTo = onSeekTo,
                        onBackToSong = onOpenLyrics,
                        fontScalePercent = lyricsFontScalePercent,
                        metricsCache = metricsCache,
                        centerFitContent = false,
                        // 左右スワイプは曲タブの playerTabSwipe（左で歌詞タブへ）に任せる。
                        allowBackSwipe = false,
                        // v2.3.17: コンパクトな歌詞エリアでも 2〜3 行が見えるよう、上下のフェードと
                        //   上余白を詰める（歌詞タブの広い表示は従来のまま）。
                        topFadeDp = PlayerModeStyle.JACKET_LYRICS_TOP_FADE_DP,
                        topPaddingDp = PlayerModeStyle.JACKET_LYRICS_TOP_PADDING_DP,
                        bottomFadeDp = PlayerModeStyle.JACKET_LYRICS_BOTTOM_FADE_DP,
                        modifier = Modifier.fillMaxSize()
                    )
                    lyrics.loading -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "歌詞取得中…",
                            color = colors.onSurfaceFaint,
                            fontSize = 14.sp
                        )
                    }
                    // 歌詞が無い曲（インスト等）では何も出さない。
                }
            }
            Spacer(modifier = Modifier.height(PlayerModeStyle.PREVIEW_TO_TRANSPORT_GAP_DP.dp))
        } else {
            // 1行ライブ歌詞プレビュー（従来のピル型）
            PlayerLyricPreviewHost(
                media = media,
                lyrics = lyrics,
                timingOffsetMs = timingOffsetMs,
                showInterludeDots = showInterludeDots,
                colors = colors,
                baseAlpha = baseAlpha,
                onOpenLyrics = onOpenLyrics,
                modifier = Modifier.fillMaxWidth()
            )
            // v1.9.13: ビジュアライザーの縦の場所が空いたので、その分だけ操作バーを上へ。
            Spacer(modifier = Modifier.height(PlayerModeStyle.PREVIEW_TO_TRANSPORT_GAP_DP.dp))
        }

        PlayerTransport(
            media = media,
            currentMs = lyricsPositionMs,
            colors = colors,
            baseAlpha = baseAlpha,
            adjustActive = adjustActive,
            hapticsEnabled = hapticsEnabled,
            hapticStrength = hapticStrength,
            onSeekTo = onSeekTo,
            onPreviousTrack = goPrevious,
            onTogglePlayPause = onTogglePlayPause,
            onNextTrack = goNext,
            onToggleAdjust = onToggleAdjust,
            // v1.9.7: 通常画面の3ボタンとつながる（移動中は実物を隠す）
            jacketFlight = jacketFlight,
            // v1.9.1: 歌詞タブの操作バーへ、同じ場所・同じ大きさのまま入れ替わる
            modifier = Modifier.playerSharedBounds(
                key = PlayerSharedKeys.TRANSPORT,
                shared = shared,
                boundsTransform = sharedBoundsTransform
            )
        )

        // 余った高さはここに落とす（操作バーのすぐ下に通知が来る）。
        // v2.3.15: 複数行の歌詞表示のときは歌詞エリア（weight 1f）が余った高さを使うので置かない。
        if (jacketLyricsDisplay == JacketLyricsDisplay.SINGLE_LINE) {
            Spacer(modifier = Modifier.weight(1f))
        }
    }
}

/**
 * 「曲」タブの1行歌詞プレビューの中身（v1.8.5 に [PlayerSongTab] から切り出し）。
 *
 *  - 歌詞の行 ⇄ 間奏の「・・・」は [InterludeCrossfade] で濃さを入れ替える（v1.7.4）
 *  - 行から行へは、進む向きを持った縦スライド＋フェードで入れ替える（v1.8.1）
 *  - 単語／文字のタイミングがある行は、歌詞タブ・通常画面と同じ [SweptLyricRow] で塗る（v1.8.2）
 *
 * 高さは呼び出し側の [PlayerLyricPreview] が決めている（歌詞でも「・・・」でも同じ高さ）。
 */
@Composable
internal fun PreviewLyricContent(
    previewDots: Boolean,
    previewText: Boolean,
    previewLine: PlayerLyricPreviewLine,
    lyrics: PlayerLyricsInfo,
    media: MediaInfoState,
    lyricPosition: Long,
    timingOffsetMs: Int,
    colors: PlayerM3Colors,
    lyricWindow: LyricWindow
) {
    InterludeCrossfade(
        showText = previewText,
        showDots = previewDots,
        modifier = Modifier.fillMaxSize(),
        text = {
            AnimatedContent(
                targetState = previewLine,
                transitionSpec = {
                    // 次の行へ進むときは下から入って上へ抜ける。
                    // 前に戻した（シーク）ときは上から入って下へ抜ける。
                    val forward = PlayerLyricPreviewMotion.isForward(
                        previousIndex = initialState.index,
                        currentIndex = targetState.index
                    )
                    val slide = tween<androidx.compose.ui.unit.IntOffset>(
                        durationMillis = PlayerLyricPreviewMotion.SLIDE_MS.motionMillis(),
                        easing = FastOutSlowInEasing
                    )
                    val fade = tween<Float>(
                        durationMillis = PlayerLyricPreviewMotion.FADE_MS.motionMillis()
                    )
                    val enter = fadeIn(fade) + slideInVertically(slide) { height ->
                        PlayerLyricPreviewMotion.enterOffsetPx(forward, height.toFloat())
                            .roundToInt()
                    }
                    val exit = fadeOut(fade) + slideOutVertically(slide) { height ->
                        PlayerLyricPreviewMotion.exitOffsetPx(forward, height.toFloat())
                            .roundToInt()
                    }
                    enter togetherWith exit
                },
                label = "playerPreviewLine"
            ) { line ->
                // v1.8.2: 単語／文字のタイミングがある行（TTML・YRC などの対応曲）は、
                //   歌詞タブ・通常画面とまったく同じ `SweptLyricRow` で1文字ずつ塗る。
                //   依頼：「ジャケット拡大画面の歌詞は対応してるやつだったら他の歌詞表示と
                //   同じように1文字ずつ変化するようにして」。
                //   行番号から元の行を引く（退場中の行も、行番号は歌詞の並びのまま）。
                val sourceLine = lyrics.lines.getOrNull(line.index)
                if (PlayerLyricPreviewSweep.usesSweep(sourceLine) && sourceLine != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            // 歌詞・「・・・」・「歌詞取得中…」は同じ左右の余白から始める。
                            .padding(horizontal = PREVIEW_TEXT_SIDE_PADDING_DP.dp)
                            // Canvas に描くので、読み上げ（とテスト）用に文字を添えておく。
                            .clearAndSetSemantics { text = AnnotatedString(sourceLine.text) },
                        contentAlignment = Alignment.CenterStart
                    ) {
                        SweptLyricRow(
                            text = sourceLine.text,
                            words = sourceLine.words,
                            media = media,
                            fallbackPositionMs = lyricPosition,
                            color = colors.onSurface.copy(
                                alpha = colors.onSurface.alpha * 0.92f
                            ),
                            fontSize = 14.sp,
                            lineHeight = 18.sp,
                            // プレビューの枠（PREVIEW_HEIGHT_DP）の中に1行だけ収める。
                            minRowHeight = 18.dp,
                            bold = false,
                            textAlign = TextAlign.Start,
                            lineStartMs = sourceLine.timeMs,
                            lineEndMs = sourceLine.endMs,
                            maxLines = 1,
                            timingOffsetMs = timingOffsetMs
                        )
                    }
                } else {
                    Text(
                        text = line.text,
                        color = colors.onSurface.copy(alpha = colors.onSurface.alpha * 0.92f),
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(
                            horizontal = PREVIEW_TEXT_SIDE_PADDING_DP.dp,
                            vertical = 11.dp
                        )
                    )
                }
            }
        },
        dots = {
            InterludeRow(
                color = colors.onSurface.copy(alpha = colors.onSurface.alpha * 0.92f),
                minRowHeight = PlayerModeStyle.PREVIEW_HEIGHT_DP.dp,
                positionMs = lyricPosition,
                startMs = lyricWindow.interludeStartMs,
                endMs = lyricWindow.interludeEndMs,
                dotScale = PlayerModeStyle.PREVIEW_DOT_SCALE,
                // プレビューの歌詞は左揃えなので、ドットも左から（v1.7.2）
                startAligned = true,
                // v1.9.1: 歌詞の文字が始まる左位置（左右16dpの内側）にドットの左端を揃える。
                //   依頼：「ジャケット拡大時の歌詞の部分、・・・だけ左に寄ってて枠から外れてる」。
                //   以前は枠の角丸の内側から出ていて、歌詞の行と左端が合っていなかった。
                modifier = Modifier
                    .testTag("playerPreviewDots")
                    .padding(horizontal = PREVIEW_TEXT_SIDE_PADDING_DP.dp)
            )
        }
    )
}

/** 大きな角丸ジャケット（再生中は少し大きい）。左右のスワイプで前後の曲へ。 */
@Composable
internal fun PlayerArtwork(
    image: ImageBitmap?,
    colorFilter: ColorFilter?,
    isPlaying: Boolean,
    colors: PlayerM3Colors,
    size: Dp,
    /** 曲が変わったかを見分けるキー（曲名・歌手名・曲の長さ）。 */
    trackKey: String,
    /** いまの曲送りの向き（ジャケットがどちらへ抜けるか）。 */
    direction: TrackDirection,
    /** v1.9.1 / v2.5.9: スライド量（親がアンビエントを薄くするために読む。持ち主つき）。 */
    dragFade: AmbientDragFade? = null,
    onPreviousTrack: () -> Unit,
    onNextTrack: () -> Unit,
    /** v1.9.6: ジャケットの位置を記録する（通常画面⇄プレーヤーの1枚移動）。 */
    jacketFlight: JacketFlightState? = null,
    /** v1.9.6: 移動のあいだ実物のジャケットを隠す（0f）。 */
    artAlpha: Float = 1f,
    /** v2.1.19: 横向き歌詞タブの大きなジャケットをタップしたときに曲タブへ戻す。 */
    onArtClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    // 通常画面⇄プレーヤーの1枚移動のために、このジャケットの位置を記録する。
    //   一時停止中は 0.94 倍で描いているので、その拡大率も掛けて記録する。
    JacketSiteLifecycle(flight = jacketFlight, role = JacketSiteRole.PLAYER)
    // v1.8.4: 曲が変わったとき、ジャケットがぬるっと入れ替わる。
    //   依頼：「アルバム左右スワイプのアニメーションを滑らかに」。
    //   向き（次へ＝左へ抜けて右から入る／前へ＝右へ抜けて左から入る）を持たせ、
    //   スライド＋フェード＋少しの縮小で入れ替える。
    AnimatedContent(
        targetState = trackKey,
        transitionSpec = {
            val slide = tween<androidx.compose.ui.unit.IntOffset>(
                durationMillis = ART_TRACK_SLIDE_MS.motionMillis(),
                easing = FastOutSlowInEasing
            )
            val fade = tween<Float>(durationMillis = ART_TRACK_FADE_MS.motionMillis())
            val enter = fadeIn(fade) +
                slideInHorizontally(slide) { width ->
                    PlayerSwipe.enterOffsetPx(direction, width.toFloat())
                } +
                scaleIn(
                    initialScale = PlayerSwipe.TRACK_SCALE,
                    animationSpec = tween(ART_TRACK_SLIDE_MS.motionMillis(), easing = FastOutSlowInEasing)
                )
            val exit = fadeOut(fade) +
                slideOutHorizontally(slide) { width ->
                    PlayerSwipe.exitOffsetPx(direction, width.toFloat())
                } +
                scaleOut(
                    targetScale = PlayerSwipe.TRACK_SCALE,
                    animationSpec = tween(ART_TRACK_SLIDE_MS.motionMillis())
                )
            enter togetherWith exit
        },
        modifier = modifier
            // v1.9.6: 開閉の移動中は、実物のジャケットを隠す（位置は確保したまま）。
            .alpha(artAlpha)
            .jacketFlightSite(
                flight = jacketFlight,
                role = JacketSiteRole.PLAYER,
                cornerRatio = PlayerModeStyle.ART_CORNER_DP / size.value.coerceAtLeast(1f),
                scale = PlayerModeStyle.artScale(isPlaying)
            ),
        label = "playerArtTrack"
    ) { key ->
        // 入れ替えの途中、抜けていく側は「その曲のジャケット」を出し続ける
        //   （曲が変わった瞬間に新しいジャケットへ差し替わって抜けていかないように）。
        var held by remember(key) { mutableStateOf(image) }
        LaunchedEffect(key, image) {
            if (key == trackKey) held = image
        }
        PlayerArtCard(
            image = if (key == trackKey) image else held,
            colorFilter = colorFilter,
            isPlaying = isPlaying,
            colors = colors,
            size = size,
            // スライド量をアンビエントに伝えるのは、いまの曲のジャケットだけ。
            //   抜けていく側には渡さない（v2.5.9: 渡さなくても pointerInput のコルーチンが
            //   古いクロージャを持ち続けるため、AmbientDragFade 側でも持ち主以外の書き込みを弾く）。
            dragFade = if (key == trackKey) dragFade else null,
            onPreviousTrack = onPreviousTrack,
            onNextTrack = onNextTrack,
            onArtClick = if (key == trackKey) onArtClick else null
        )
    }
}

/**
 * v2.1.15: ジャケットを必ず正方形に収める（指定サイズと親の制約の小さい方の一辺）。
 *
 * 通知やレイアウトの切り替わりで縦の余白が一時的に詰まっても、`Modifier.size` のように
 * 幅だけ残して高さが押し潰される（縦横比が壊れる）のを防ぐ。
 * 毎フレームの再測定はこの1回のレイアウト計測だけで済み、親の BoxWithConstraints のように
 * サブコンポーズを伴わない。
 */
internal fun Modifier.squareArtwork(size: Dp): Modifier = layout { measurable, constraints ->
    val wanted = size.roundToPx()
    val side = minOf(wanted, constraints.maxWidth, constraints.maxHeight).coerceAtLeast(0)
    val placeable = measurable.measure(Constraints.fixed(side, side))
    layout(side, side) { placeable.place(0, 0) }
}

/**
 * 1枚ぶんのジャケット。指の横移動にそのまま付いてきて（軽く傾き・少し縮む）、
 * しきい値未満で離すとバネで中央へ、超えたらそのままスワイプ方向へ送り出して次の曲へ。
 *
 * v1.8.4: v1.8.3 までは生の `mutableFloatStateOf` を `onDragEnd` で即 `0f` に戻していたため、
 * 手を離した瞬間にガクッと戻っていた。`animate()` でバネ・トゥイーンを再生しながら値を進める。
 */
@Composable
internal fun PlayerArtCard(
    image: ImageBitmap?,
    colorFilter: ColorFilter?,
    isPlaying: Boolean,
    colors: PlayerM3Colors,
    size: Dp,
    /** v1.9.1 / v2.5.9: このジャケットのスライド量を書き込む先（親がアンビエントの濃さに使う）。 */
    dragFade: AmbientDragFade? = null,
    onPreviousTrack: () -> Unit,
    onNextTrack: () -> Unit,
    /** v2.1.19: タップしたときの動作（横向き歌詞タブの大ジャケット→曲タブ）。null ならタップ無効。 */
    onArtClick: (() -> Unit)? = null
) {
    val density = LocalDensity.current
    val artClickInteraction = remember { MutableInteractionSource() }
    val scope = rememberCoroutineScope()
    var dragX by remember { mutableFloatStateOf(0f) }
    val sizePx = with(density) { size.toPx() }
    // v1.9.8: ジャケットの大きさは、通知の有無で滑らかに変わる（アニメーションする）。
    //   ジェスチャの途中で大きさが変わってもスワイプが中断されないよう、しきい値の計算に使う
    //   大きさだけを最新値として読む（`pointerInput` のキーに大きさを入れない）。
    val latestSizePx = rememberUpdatedState(sizePx)
    val thresholdPx = with(density) { PlayerModeStyle.ART_SWIPE_THRESHOLD_DP.dp.toPx() }
    // v2.5.9: このジャケット固有の持ち主トークン。アンビエントの薄さを書けるのは、
    //   いま最も新しい（＝表示中の）ジャケット1枚だけにする。
    val fadeOwner = remember { Any() }
    // v2.5.9: 曲を送り出したあとは、このカードの遅れて走るアニメ（中央へ戻す等）から
    //   アンビエントの薄さを二度と書かない（一度暗くなってから前のアンビエントが残る不具合の原因）。
    //   pointerInput のコルーチンがコンポーズ時の古いラムダを掴むため、値は stable な holder で持つ。
    val dragCommitted = remember { mutableStateOf(false) }
    // v2.5.23: 曲送りを確定したとき、前のジャケットが画面の外へ抜けきる距離を計算するために、
    //   このジャケットの位置（root 座標）と画面幅を読む。グラフィックスの移動前のレイアウト位置。
    val rootView = LocalView.current
    var artBoundsInRoot by remember { mutableStateOf(Rect.Zero) }
    // v1.9.1: 指の移動量を、曲送りのしきい値を1とした比にして親へ伝える。
    //   背景のアンビエントはこれを描画のときに読んで薄くなる（再コンポーズはしない）。
    val reportDrag: () -> Unit = {
        if (!dragCommitted.value) {
            dragFade?.report(fadeOwner, PlayerAmbient.dragRatio(dragX, thresholdPx))
        }
    }
    // このジャケットが出てきたときは、触っていない状態から始める（スライドの持ち主になる）。
    LaunchedEffect(Unit) {
        dragCommitted.value = false
        dragFade?.takeOver(fadeOwner)
    }
    DisposableEffect(Unit) {
        onDispose { dragFade?.releaseOwnership(fadeOwner) }
    }
    val scale by animateFloatAsState(
        targetValue = PlayerModeStyle.artScale(isPlaying),
        animationSpec = spring(
            dampingRatio = 0.68f,
            stiffness = 150f.motionStiffness()
        ),
        label = "playerArtScale"
    )
    val returnToCenter: suspend () -> Unit = {
        animate(
            initialValue = dragX,
            targetValue = 0f,
            animationSpec = spring(
                dampingRatio = PlayerSwipe.RETURN_DAMPING,
                stiffness = PlayerSwipe.RETURN_STIFFNESS.motionStiffness()
            )
        ) { value, _ ->
            dragX = value
            reportDrag()
        }
    }
    val artShape = RoundedCornerShape(PlayerModeStyle.ART_CORNER_DP.dp)
    // v1.9.3: 横にスライドしているあいだ、ジャケットをすりガラスのように曇らせる。
    //   依頼：「ジャケット横スライド時の『すりガラス風』曇り表現」。
    //   指の移動量（しきい値を1とした比）にぼかしと白い霞みを連動させ、
    //   離して中央へ戻ればスッと晴れ、そのまま送り出せば曇ったまま飛んでいく。
    // v2.3.8: 曇りの濃さは **描画フェーズでだけ** 読む（再コンポーズを無くす）。
    //   以前は dragX をコンポーズ中に読んで blur 半径と霞み層を毎フレーム作り直していたため、
    //   指を動かして戻るスプリングのあいだ PlayerArtCard 全体が毎フレーム組み直され、
    //   Modifier.blur（レイヤー）も毎フレーム張り替わってカクついていた。
    //   霞み層の有無だけは 0 → 非0 の切り替わり時だけ組み直せばよいので derivedStateOf で見る。
    val showGlassVeil by remember(thresholdPx) {
        derivedStateOf { PlayerGlass.progress(dragX, thresholdPx) > 0f }
    }
    Box(
        modifier = Modifier
            // v2.1.15: 縦が詰まっても縦横比が潰れないよう、必ず正方形に収める。
            .squareArtwork(size)
            .onGloballyPositioned { artBoundsInRoot = it.boundsInRoot() }
            .graphicsLayer {
                // 指の移動にそのまま追従し、向きに合わせて軽く傾き、少し縮む。
                val dragScale = PlayerSwipe.dragScale(dragX, thresholdPx)
                scaleX = scale * dragScale
                scaleY = scale * dragScale
                // v2.5.17: 指の移動量に [PlayerSwipe.FOLLOW] を掛けた控えめな移動（移動範囲を少し狭く）。
                translationX = PlayerSwipe.dragTranslationPx(dragX)
                rotationZ = PlayerSwipe.dragRotationDeg(dragX, sizePx)
            }
            .shadow(
                elevation = PlayerModeStyle.ART_SHADOW_DP.dp,
                shape = artShape,
                clip = false,
                ambientColor = Color.Black,
                spotColor = Color.Black
            )
            .clip(artShape)
            .background(colors.surfaceContainerHigh)
            .testTag("playerArt")
            // v2.1.19: タップで曲タブへ戻る（歌詞タブの大ジャケットのみ）。
            //   横ドラッグは下の pointerInput が先に消費するので、スワイプ曲送りとは競合しない。
            .then(
                if (onArtClick != null) {
                    Modifier.clickable(
                        interactionSource = artClickInteraction,
                        indication = null,
                        onClick = onArtClick
                    )
                } else {
                    Modifier
                }
            )
            .pointerInput(thresholdPx) {
                detectHorizontalDragGestures(
                    // v2.5.9: 新しいドラッグを始めたら、またこのカードが薄さを動かせるようにする
                    //   （曲が変わらなかったときに同じカードへ戻ってくることがあるため）。
                    onDragStart = {
                        dragCommitted.value = false
                    },
                    onDragEnd = {
                        when (val decision = PlayerSwipe.release(dragX, thresholdPx)) {
                            SwipeRelease.Return -> scope.launch { returnToCenter() }
                            is SwipeRelease.Commit -> scope.launch {
                                // しきい値を超えたら、急に戻さずそのままスワイプ方向へ送り出す。
                                //   送り出した所で曲を切り替え、新しいジャケットが反対側から入る。
                                // v2.5.23: 送り出しは、前のジャケットが画面の外へ完全に抜けきる距離まで動かす。
                                //   表示上の移動 = dragX × FOLLOW なので、ジャケットの中心から退場側の
                                //   画面端までの距離 ＋ 傾きではみ出す四隅 ＋ 余白 から目標値を出す。
                                //   v2.5.17 の FOLLOW 0.72 で表示上の移動が 0.81 辺しかなく、切り替わる瞬間に
                                //   前のジャケットの 4 割ほどが画面の端に残って、そのあと AnimatedContent の
                                //   exit で薄くぼけた残像が一瞬見えていた。
                                val sizeNow = latestSizePx.value
                                val boundsNow = artBoundsInRoot
                                val rootWidth = rootView.width.toFloat()
                                val centerToEdgePx = if (boundsNow.width > 0f && rootWidth > 0f) {
                                    when (decision.direction) {
                                        TrackDirection.NEXT -> boundsNow.center.x
                                        TrackDirection.PREVIOUS -> rootWidth - boundsNow.center.x
                                    }
                                } else {
                                    Float.NaN
                                }
                                val flyOutTarget = PlayerSwipe.flyOutPx(
                                    sizeNow,
                                    decision.direction,
                                    centerToEdgePx
                                )
                                animate(
                                    initialValue = dragX,
                                    targetValue = flyOutTarget,
                                    animationSpec = tween(
                                        durationMillis = PlayerSwipe
                                            .flyOutDurationMs(flyOutTarget, sizeNow)
                                            .motionMillis(),
                                        easing = FastOutSlowInEasing
                                    )
                                ) { value, _ ->
                                    dragX = value
                                    reportDrag()
                                }
                                // v2.5.17: 送り出しが終わったら、暗転（薄さ）を保持したまま曲送りを送る。
                                //   以前はここで薄さを 0 へ戻すアニメを流していたが、その時点の色ソースは
                                //   まだ前の曲のジャケット（取得待ちで保持中）なので、暗転が解けた瞬間に
                                //   前の曲のアンビエントが復活して見えていた。暗転を解くのは、新曲の
                                //   アンビエント色が揃ってから（PlayerMode 側で行う）。
                                dragCommitted.value = true
                                val fade = dragFade
                                if (fade != null && fade.isOwner(fadeOwner)) {
                                    fade.holdAfterCommit(
                                        fadeOwner,
                                        PlayerAmbient.dragRatio(dragX, thresholdPx)
                                    )
                                }
                                when (decision.direction) {
                                    TrackDirection.NEXT -> onNextTrack()
                                    TrackDirection.PREVIOUS -> onPreviousTrack()
                                }
                                // 曲が変わらなかったとき（キューが終わりなど）は中央へ戻す。
                                //   曲が変わったときは、この画面自体が入れ替わってこのコルーチンも消えるので、
                                //   戻す動きは走らない（＝新しいジャケットがそのまま入ってくる）。
                                //   通知から次の曲が届くまで少し間があるので、待ちすぎず短く待つ。
                                delay(400)
                                returnToCenter()
                            }
                        }
                    },
                    onDragCancel = { scope.launch { returnToCenter() } },
                    onHorizontalDrag = { change, amount ->
                        change.consume()
                        // 指に追従して動かす（画面の外までは行きすぎない）。
                        // v2.5.17: 移動できる範囲をジャケットの一辺の [PlayerSwipe.MAX_DRAG_FRACTION] までに
                        //   抑え、表示上の移動も [PlayerSwipe.FOLLOW] 倍だけ控えめにした。
                        val sizeNow = latestSizePx.value
                        dragX = PlayerSwipe.clampDragPx(dragX + amount, sizeNow)
                        reportDrag()
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        // 中身（ジャケット）だけをぼかす。枠の角丸は保ったままにして、
        //   曇りで四隅がにじまないようにする。
        // v2.3.8: `Modifier.blur(radius, BlurredEdgeTreatment(shape))` と同じ設定（角丸で
        //   クリップ＋BlurEffect(TileMode.Clamp)）を graphicsLayer の中で毎フレームの
        //   dragX から直接決める。再コンポーズも Modifier の張り替えも起きない。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val blurPx = PlayerGlass
                        .blurDp(PlayerGlass.progress(dragX, thresholdPx))
                        .dp.toPx()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && blurPx > 0.01f) {
                        clip = true
                        shape = artShape
                        renderEffect = BlurEffect(blurPx, blurPx, TileMode.Clamp)
                    } else {
                        renderEffect = null
                    }
                }
        ) {
            if (image != null) {
                Image(
                    bitmap = image,
                    contentDescription = "Album Art",
                    contentScale = ContentScale.Crop,
                    colorFilter = colorFilter,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = AppIcons.MusicNote,
                    contentDescription = null,
                    tint = colors.onSurfaceFaint,
                    modifier = Modifier.size(64.dp)
                )
            }
        }

        // ほんのり霞む層。v1.9.7 で白から **黒** へ（依頼：「黒色に」）。
        //   ジャケットの周りのアンビエントも黒に溶けていくので、霞みも黒のほうが
        //   ジャケットが暗がりに沈むように見えて、到着側（プレーヤーの黒地）となじむ。
        //   ぼかしの外側に置く。
        // v2.3.8: 濃さは graphicsLayer の中で描画のたびに読む（再コンポーズしない）。
        if (showGlassVeil) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = PlayerGlass.veilAlpha(PlayerGlass.progress(dragX, thresholdPx))
                    }
                    .background(Color.Black)
                    .testTag("playerArtGlass")
            )
        }
    }
}

/**
 * 1行歌詞プレビューの文字と「・・・」の左右の余白（dp・v1.9.1）。
 *
 * 歌詞の文字はこの内側から始まるので、間奏の「・・・」も同じ左位置から出す。
 */
internal const val PREVIEW_TEXT_SIDE_PADDING_DP = 16f

/**
 * 1行のライブ歌詞プレビュー（タップで歌詞タブへ）。
 *
 * v1.7.1: 間奏の「・・・」も同じ枠に収めるため、中身を [content] で受け取る。
 * 高さは歌詞のときも「・・・」のときも同じにして、切り替わりで下の要素が動かないようにする。
 * v1.7.2: M3E のトーナルサーフェスに揃える。
 */
@Composable
internal fun PlayerLyricPreview(
    colors: PlayerM3Colors,
    baseAlpha: Float,
    onClick: () -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    Surface(
        color = colors.surfaceContainer,
        shape = RoundedCornerShape(PlayerM3.CHIP_CORNER_DP.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("playerLyricPreview")
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(PlayerModeStyle.PREVIEW_HEIGHT_DP.dp)
                // v1.8.1: 行が入れ替わるときに、スライドする文字が枠の外へ出ないように切る。
                .clipToBounds(),
            contentAlignment = Alignment.CenterStart,
            content = content
        )
    }
}

/**
 * 曲⇄歌詞のタブを切り替えるときの動き（v1.9.0 に縦向きから切り出し）。
 *
 *  - 歌詞へ：下から少しだけ上がってくる
 *  - 曲へ戻る：ミニジャケットが一回り小さい所からふわっと拡大して戻る（上から少し降りる）
 *  - 去る側は逆向きに抜け、歌詞は少し拡大しながら消える
 *
 * 縦向き・横向きの両方の `AnimatedContent` から使う。
 */
internal fun AnimatedContentTransitionScope<PlayerTab>.playerTabTransitionSpec(
    target: PlayerTab
): ContentTransform {
    val forward = target == PlayerTab.LYRICS
    val enter = if (forward) {
        // 歌詞へ：下から少しだけ上がってくる
        fadeIn(tween(240.motionMillis())) +
            slideInVertically(tween(320.motionMillis())) { it / 6 }
    } else {
        // v1.7.7: 歌詞タブから曲タブへ戻るとき（ミニジャケットをタップしたとき）は、
        //   ジャケットが一回り小さい所からふわっと拡大して戻る（下からではなく上から
        //   少しだけ降りてくる＝ミニジャケットが大ジャケットへ開く向き）。
        fadeIn(tween(260.motionMillis())) +
            scaleIn(
                initialScale = 0.92f,
                animationSpec = tween(360.motionMillis(), easing = FastOutSlowInEasing)
            ) +
            slideInVertically(tween(340.motionMillis())) { -it / 10 }
    }
    val exit = if (forward) {
        fadeOut(tween(180.motionMillis())) +
            slideOutVertically(tween(260.motionMillis())) { -it / 8 }
    } else {
        // 歌詞は下へ少し抜けながら消える（戻る側の曲タブと入れ違いになる）
        fadeOut(tween(200.motionMillis())) +
            slideOutVertically(tween(280.motionMillis())) { it / 8 } +
            scaleOut(targetScale = 1.03f, animationSpec = tween(280.motionMillis()))
    }
    return enter togetherWith exit
}

/**
 * 横向きの「曲」タブの右ペイン（v1.9.0）。
 *
 * 曲名・歌手名・1行歌詞プレビュー・ビジュアライザー・シークバー・再生／前後ボタンを
 * 縦に並べる。ジャケットは左ペインに出るので、ここには置かない。
 */
@Composable
internal fun PlayerSongTabWide(
    media: MediaInfoState,
    lyrics: PlayerLyricsInfo,
    lyricsPositionMs: Long,
    timingOffsetMs: Int,
    trackKey: String,
    direction: TrackDirection,
    colors: PlayerM3Colors,
    baseAlpha: Float,
    showVisualizer: Boolean,
    showInterludeDots: Boolean,
    visualizer: AudioVisualizerMonitor,
    adjustActive: Boolean,
    hapticsEnabled: Boolean,
    hapticStrength: Float,
    onOpenLyrics: () -> Unit,
    onGoPrevious: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onGoNext: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleAdjust: () -> Unit,
    /** v1.9.2: 歌詞タブへ切り替えるときに、パーツをそのまま動かすためのスコープ。 */
    shared: PlayerSharedTransition? = null,
    /**
     * v2.1.23: 横画面の曲⇄歌詞タブ切替で、曲名・歌手名と操作バーを
     * ジャケットと同じ boundsTransform（同じ時間・曲線・遅延）で動かす。
     * null のとき（縦画面など）は既定のバネのまま。
     */
    sharedBoundsTransform: BoundsTransform? = null,
    /** v1.9.7: 通常画面⇄プレーヤーの移動のために、曲情報・3ボタンの位置を記録する。 */
    jacketFlight: JacketFlightState? = null,
    /** v2.2.5: 提供元クレジットをタップしたとき（提供元の切り替えシートを開く）。 */
    onAttributionClick: (() -> Unit)? = null,
    /** v2.3.9: 複数行の歌詞表示で使う、行の計測結果の持ち回り。 */
    metricsCache: LyricShelfMetricsCache? = null,
    /** v2.3.9: 複数行の歌詞表示で使う、いちばん長い行の実測幅の持ち回り。 */
    fitWidthCache: LyricFitWidthCache? = null,
    /** v2.3.9: 複数行の歌詞の文字サイズ倍率（歌詞タブの横画面と同じ値を受け取る）。 */
    lyricsFontScalePercent: Int = LyricsSizeScale.DEFAULT_PERCENT,
    /** v2.3.15: ジャケット拡大中（横画面）の歌詞表示スタイル。既定は複数行（歌詞拡大モード風）。 */
    jacketLyricsDisplay: JacketLyricsDisplay = JacketLyricsDisplay.DEFAULT
) {
    // v2.3.9: 複数行の歌詞の行タップ（シーク）に使うハプティクス。
    val haptics = rememberSettingHaptics(enabled = hapticsEnabled, strength = hapticStrength)
    // v2.3.15: 50ms ごとの再生位置ティックは、1行プレビュー／複数行の歌詞ビューポートの
    //   中だけで読む（以前はこの関数の先頭で読んでいたため、行が変わるたびに曲名・
    //   ビジュアライザー・操作バーまで 20Hz で組み直されていた）。

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("playerSongTabWide")
            // v2.1.19: [曲|歌詞] ピル削除に伴い、右ペインを左へスワイプしても歌詞タブへ。
            .playerTabSwipe(onSwipeLeft = onOpenLyrics)
    ) {
        // v2.1.6: 縦向きと同じく、曲名・歌手名の行の右横（同じ行）にビジュアライザーを並べる。
        //   依頼：「横向きでもビジュアライザーは右上の曲名と同じ行に移動してほしい」。
        //   曲名側を weight(1f) にして、長い曲名でもビジュアライザーと重ならないようにする。
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            // 曲名・歌手名・提供元クレジット（v1.9.0: 横向きと共通の [PlayerSongInfo] へ切り出し）
            // v2.1.7: 横向きの曲タブでは、右端の縦カラム（上＝ビジュアライザー、下＝クレジット）に
            //   まとめて右揃えで描くため、ここではクレジットを描かない。
            PlayerSongInfo(
                media = media,
                trackKey = trackKey,
                direction = direction,
                lyrics = lyrics,
                colors = colors,
                jacketFlight = jacketFlight,
                modifier = Modifier
                    .weight(1f)
                    // v1.9.2: 歌詞タブのミニヘッダーの曲名へ、そのまま縮んで動く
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
            )

            // v2.1.7: ビジュアライザーと歌詞提供元クレジットを右端の同じ縦カラムにまとめる。
            //   依頼：「ビジュアライザーと歌詞提供元は同じ行に入れて / 上にビジュアライザー、下に歌詞提供元を」。
            //   右揃えで上段＝ビジュアライザー（曲名の行）、下段＝クレジット（歌手名の行）。
            if (showVisualizer || lyrics.attributionVisible) {
                Column(
                    modifier = Modifier
                        .padding(start = PlayerModeStyle.TITLE_TO_VISUALIZER_GAP_DP.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    // 6本のオーディオビジュアライザー（曲名の行に高さを揃える）
                    if (showVisualizer) {
                        Box(
                            modifier = Modifier
                                .width(PlayerModeStyle.VISUALIZER_WIDTH_DP.dp)
                                .height(PlayerModeStyle.SONG_INFO_TITLE_LINE_DP.dp),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            AudioVisualizerBars(
                                monitor = visualizer,
                                barCount = 6,
                                active = media.isPlaying,
                                color = colors.onSurface.copy(alpha = colors.onSurface.alpha * 0.88f),
                                modifier = Modifier
                                    .width(PlayerModeStyle.VISUALIZER_WIDTH_DP.dp)
                                    .height(PlayerModeStyle.VISUALIZER_HEIGHT_DP.dp)
                                    .testTag("playerVisualizerWide")
                            )
                        }
                    } else if (lyrics.attributionVisible) {
                        // ビジュアライザー非表示でも、クレジットが曲名の行ではなく
                        // 歌手名の行の高さに来るよう、曲名行ぶんの高さを空ける。
                        Spacer(modifier = Modifier.height(PlayerModeStyle.SONG_INFO_TITLE_LINE_DP.dp))
                    }

                    // 歌詞提供元クレジット（ビジュアライザーのすぐ下・右揃え。タップで提供元切り替え）
                    if (lyrics.attributionVisible) {
                        Spacer(modifier = Modifier.height(1.dp))
                        Box(contentAlignment = Alignment.CenterEnd) {
                            LyricsAttributionText(
                                text = lyrics.attributionLabel,
                                color = colors.onSurfaceFaint,
                                fontSize = CcType.Micro.sp,
                                onClick = onAttributionClick,
                                links = lyrics.attributionLinks
                            )
                        }
                    }
                }
            }
        }

        // v2.3.9: 依頼「右側のデッドスペースが大きいから歌詞拡大モードの歌詞表示に変更しよう」。
        //   1行のピル型ライブ歌詞をやめ、アーティスト名の下〜シークバーの上を使う
        //   複数行の歌詞表示（歌詞拡大モードと同じ PlayerLyricShelfView）にした。
        //   左右スワイプは親の playerTabSwipe（左で歌詞タブへ）に任せるため allowBackSwipe は false。
        //   歌詞が無い曲（インスト等）では何も出さず、今までどおり空白を残す。
        // v2.3.15: 設定「ジャケット拡大中の歌詞（横画面）」で従来の1行ピル型にも切り替えられる。
        if (jacketLyricsDisplay == JacketLyricsDisplay.SINGLE_LINE) {
            PlayerLyricPreviewHost(
                media = media,
                lyrics = lyrics,
                timingOffsetMs = timingOffsetMs,
                showInterludeDots = showInterludeDots,
                colors = colors,
                baseAlpha = baseAlpha,
                onOpenLyrics = onOpenLyrics,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.weight(1f))
        } else when {
            lyrics.hasLines -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .testTag("playerJacketLyricsShelf")
                ) {
                    PlayerLyricsViewportHost(
                        media = media,
                        lyrics = lyrics,
                        timingOffsetMs = timingOffsetMs,
                        showInterludeDots = showInterludeDots,
                        colors = colors,
                        baseAlpha = baseAlpha,
                        haptics = haptics,
                        onSeekTo = onSeekTo,
                        onBackToSong = onOpenLyrics,
                        modifier = Modifier.fillMaxSize(),
                        fontScalePercent = lyricsFontScalePercent,
                        // v2.3.12: 依頼「歌詞の左端が曲名・シークバー左端とピシッと揃うように」。
                        //   内容幅に合わせて中央寄せすると、短い行の曲では歌詞ブロックごと
                        //   右へずれて中央寄りに見えるため、曲タブでは左端から左揃えで並べる
                        //   （左揃えの歌詞は曲名・再生位置と同じ左端）。
                        centerFitContent = false,
                        metricsCache = metricsCache,
                        fitWidthCache = fitWidthCache,
                        allowBackSwipe = false
                    )
                }
            }
            lyrics.loading -> {
                Box(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "歌詞取得中…",
                        color = colors.onSurfaceFaint,
                        fontSize = 14.sp
                    )
                }
            }
            else -> Spacer(modifier = Modifier.weight(1f))
        }

        PlayerTransport(
            media = media,
            currentMs = lyricsPositionMs,
            colors = colors,
            baseAlpha = baseAlpha,
            adjustActive = adjustActive,
            hapticsEnabled = hapticsEnabled,
            hapticStrength = hapticStrength,
            onSeekTo = onSeekTo,
            onPreviousTrack = onGoPrevious,
            onTogglePlayPause = onTogglePlayPause,
            onNextTrack = onGoNext,
            onToggleAdjust = onToggleAdjust,
            // v1.9.7: 通常画面の3ボタンとつながる（移動中は実物を隠す）
            jacketFlight = jacketFlight,
            // v1.9.2: 歌詞タブの左ペインの操作バーへ、同じキーで位置を移す
            // v2.1.23: 横画面ではジャケット・曲名と同じ boundsTransform で移動させる。
            modifier = Modifier.playerSharedBounds(
                key = PlayerSharedKeys.TRANSPORT,
                shared = shared,
                boundsTransform = sharedBoundsTransform
            )
        )
    }
}
