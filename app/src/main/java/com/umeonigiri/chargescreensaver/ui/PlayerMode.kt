package com.umeonigiri.chargescreensaver.ui

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.BoundsTransform
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalLayoutDirection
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
import com.umeonigiri.chargescreensaver.service.PlayerModeState
import com.umeonigiri.chargescreensaver.service.PlaybackSeek
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * 曲が変わるときのジャケット／曲情報の入れ替えにかける時間（ms・0.75倍速にする前の値）。v1.8.4
 */
internal const val ART_TRACK_SLIDE_MS = 300
internal const val ART_TRACK_FADE_MS = 220

/** プレーヤーモードのタブ（曲／歌詞）。 */
internal enum class PlayerTab { SONG, LYRICS }

/** 歌詞タブに渡す、いま出せる歌詞の状態（v1.7.0）。 */
internal data class PlayerLyricsInfo(
    val lines: List<LyricLine> = emptyList(),
    val loading: Boolean = false,
    val provider: LyricsProvider = LyricsProvider.LRCLIB,
    val attributionVisible: Boolean = false,
    val attributionLabel: String = LyricsAttribution.LABEL,
    /** v2.2.9: クレジット内のリンク（Unison の曲ページ・投稿者、lrc.red など）。 */
    val attributionLinks: List<AttributionLink> = emptyList(),
    /**
     * v2.2.10: 歌詞拡大モードの2行クレジット（上段＝投稿者 `submitted by 名前`、
     * 下段＝提供元 `Lyrics from Unison`）。null なら [attributionLabel] から1行だけ作る。
     */
    val attributionStack: LyricsCreditStack? = null
) {
    /** いま出せる歌詞があるか。 */
    val hasLines: Boolean get() = lines.isNotEmpty()

    /** v2.2.10: 画面に出す2行クレジット（未設定なら従来のラベルだけの下段）。 */
    val effectiveCreditStack: LyricsCreditStack
        get() = attributionStack ?: LyricsCreditStack(
            providerLine = attributionLabel,
            providerLinks = attributionLinks
        )
}

/**
 * 曲タブの1行歌詞に出す行（v1.8.1）。
 *
 * [AnimatedContent] の行き先（キー）として使う。同じ文字でも行が変われば動かし、
 * 同じ行のままなら動かさないために、行番号も持つ。
 */
internal data class PlayerLyricPreviewLine(
    val index: Int,
    val text: String
)

/**
 * 曲⇄歌詞のタブ切り替えで、同じパーツをそのまま移動・変形させるためのスコープ（v1.9.1）。
 *
 * 依頼：「ジャケット拡大モードから歌詞拡大モードに移る時、またはその逆それぞれで
 * 構成パーツが滑らかに場所移動するようにして欲しい」。
 *
 * ジャケット大⇄ミニジャケット・曲名/歌手名・シークバーと再生コントロールを、
 * `AnimatedContent` の入れ替え（フェード＋スライド）とは別に、
 * `SharedTransitionLayout` の Shared Element Transition で
 * 「前の位置・大きさ → 次の位置・大きさ」へ動かす。
 */
internal class PlayerSharedTransition(
    val scope: SharedTransitionScope,
    val visibility: AnimatedVisibilityScope
)

/**
 * 曲⇄歌詞の共有スコープを組む（v1.9.3）。
 *
 * 通常画面から開くときは、呼び出し側（`ScreensaverScreen`）が持つ
 * `SharedTransitionLayout` のスコープ [provided] をそのまま使う。こうしないと
 * 通常画面のジャケットとプレーヤーのジャケットが別々のスコープに分かれ、
 * 場所の移動が起きない。単体で出すとき（テストなど）は自分で1つ作る。
 */
@Composable
internal fun PlayerSharedRoot(
    provided: SharedTransitionScope?,
    content: @Composable (SharedTransitionScope) -> Unit
) {
    if (provided != null) {
        content(provided)
    } else {
        SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
            content(this)
        }
    }
}

/** タブ間で共有する要素のキー（v1.9.1・v1.9.4で通常画面のキーと統合）。 */
internal object PlayerSharedKeys {
    // v1.9.4: 通常画面⇄プレーヤーのキー（ClockPlayerKeys）と同じ文字列。
    //   こうすると1つの要素に `sharedBounds` を1つだけ掛ければ、通常画面⇄プレーヤー
    //   でも曲⇄歌詞タブでも同じように移動する（二重掛けの禁止）。
    const val ART = ClockPlayerKeys.ART
    const val INFO = ClockPlayerKeys.INFO
    const val TRANSPORT = ClockPlayerKeys.TRANSPORT
}

/**
 * [PlayerSharedTransition] があるときだけ、要素を Shared Element Transition に参加させる（v1.9.1）。
 *
 * v1.9.4: `sharedBounds` は **1つだけ** 掛ける。キーはタブ切り替えと通常画面⇄プレーヤーで
 * 共通なので、1つのノードで両方の移動に参加する（以前は2つ重ねていて、移動と変形が
 * 二重に掛かっていた）。
 *
 * 横向きの右ペインなど、同じキーの相手が居ない所では何もしない（普通のフェードのまま）。
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun Modifier.playerSharedBounds(
    key: String,
    shared: PlayerSharedTransition?,
    // v1.9.5: 既定を scaleToBounds へ（移動中の再計測によるカクつきをなくす）。
    resizeMode: SharedTransitionScope.ResizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(),
    // v2.1.20: 横画面のジャケット移動でも使えるよう、bounds のアニメーションを差し替えられる。
    // v2.1.23: 横画面の曲⇄歌詞タブ切替では、ジャケット・曲名/歌手名（INFO）・
    //   操作バー（TRANSPORT）がこの同じ boundsTransform（同じ時間・曲線・遅延）を
    //   共有して、3つが同じテンポで滑らかに移動する。
    boundsTransform: BoundsTransform? = null
): Modifier {
    if (shared == null) return this
    val state = with(shared.scope) { rememberSharedContentState(key = key) }
    return with(shared.scope) {
        if (boundsTransform != null) {
            // v2.1.23: 横画面のタブ切替は、共有要素の出入りのフェードも横画面のタブ切替の
            //   時間に合わせる。
            // v2.3.15: 依頼「最初と最後がカクカクしてる」への修正。
            //    - 入ってくる側は前の位置（出ていく側と同じ枠）からフェードなしでそのまま
            //      動き出す（以前は出ていく側と同時にクロスフェードして「錠剤錠剤」の
            //      ような二重写りになっていた）。
            //    - 出ていく側だけを素早く（SHARED_HANDOFF_FADE_MS）消す。
            this@playerSharedBounds.sharedBounds(
                sharedContentState = state,
                animatedVisibilityScope = shared.visibility,
                resizeMode = resizeMode,
                boundsTransform = boundsTransform,
                enter = EnterTransition.None,
                exit = fadeOut(tween(PlayerModeStyle.SHARED_HANDOFF_FADE_MS.motionMillis()))
            )
        } else {
            this@playerSharedBounds.sharedBounds(
                sharedContentState = state,
                animatedVisibilityScope = shared.visibility,
                resizeMode = resizeMode,
                enter = fadeIn(tween(240.motionMillis())),
                exit = fadeOut(tween(180.motionMillis()))
            )
        }
    }
}

/**
 * v2.1.20: 横画面の共有ジャケットの縮小・移動の時間（bounds）を決める。
 * 縦画面の既定（バネ）とちがい、[PlayerModeStyle.WIDE_TAB_ART_MOVE_MS] の tween で
 * はっきり着地させ、歌詞タブ左ペインの文字・操作バーが出るタイミングと揃える。
 *
 * v2.1.23: この1つのインスタンスを、ジャケット（ART）だけでなく曲名・歌手名（INFO）と
 * 操作バー（TRANSPORT）の共有要素にも渡す。3つとも同じ tween（同じ時間・曲線・遅延）で
 * 動くので、以前のようにバラバラのスプリングでズレたり重なったりしない。
 */
@Composable
internal fun rememberWideArtBoundsTransform(delayMillis: Int = 0): BoundsTransform =
    remember(delayMillis) {
        val spec: FiniteAnimationSpec<Rect> = tween(
            durationMillis = PlayerModeStyle.WIDE_TAB_ART_MOVE_MS.motionMillis(),
            delayMillis = delayMillis,
            // v2.3.15: 出だしと着地をゆっくりにした曲線へ（FastOutSlowInEasing は途中の
            //   1フレームに移動量が集中してカクついて見えた）。
            easing = TabMoveEasing
        )
        BoundsTransform { _, _ -> spec }
    }

/**
 * 縦画面の曲⇄歌詞タブ切替で使う、共有部品（ジャケット・曲名/歌手名・操作バー）の移動（v2.3.9）。
 *
 * これまでは `sharedBounds` の既定のバネ（stiffness 380）のままだったため、タブ本体の
 * 0.75倍速 tween（[playerTabTransitionSpec]）と速さ・止まり方がずれていた。
 * 共有部品もタブ本体と同じ時間の tween にそろえ、3つが同じテンポで滑らかに着地する。
 * v2.3.15: 曲線も出だしと着地がゆっくりな [TabMoveEasing] にそろえた（途中の1フレームに
 * 移動が集中してカクついて見えていたため）。
 */
@Composable
internal fun rememberTabBoundsTransform(): BoundsTransform = remember {
    val spec: FiniteAnimationSpec<Rect> = tween(
        durationMillis = PlayerModeStyle.TAB_BOUNDS_MOVE_MS.motionMillis(),
        // v2.3.15: 横画面と同じく、最初と最後がゆっくりになる曲線へ。
        easing = TabMoveEasing
    )
    BoundsTransform { _, _ -> spec }
}

/**
 * 横画面の曲⇄歌詞タブ切替で使う、共有ジャケットの移動（v2.1.20）。
 *
 * 縦画面の [playerSharedBounds] とちがい、縮小・移動の時間を [PlayerModeStyle.WIDE_TAB_ART_MOVE_MS]
 * の tween にはっきり決める（v2.1.23 から中身は [playerSharedBounds] と同じもの）。
 * 歌詞タブ左ペインの文字・シークバー・操作ボタンは [PlayerModeStyle.WIDE_TAB_ENTER_DELAY_MS]
 * だけ遅れて現れるので、ジャケットが固定枠へ着地する前に文字と重なることがない。
 */
@Composable
internal fun Modifier.playerArtSharedBoundsWide(
    shared: PlayerSharedTransition?,
    boundsTransform: BoundsTransform
): Modifier = playerSharedBounds(
    key = PlayerSharedKeys.ART,
    shared = shared,
    resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(),
    boundsTransform = boundsTransform
)

/**
 * 横画面の曲⇄歌詞タブ切替の動き（v2.1.20）。
 *
 * 縦画面の [playerTabTransitionSpec] が使う上下スライド・拡大縮小は、横画面では
 * 曲名・シークバー・操作ボタンの位置を動かし、縮小中のジャケットと文字が重なる原因に
 * なっていた（実機の画面録画より）。横画面では、出ていく側を素早く消してから（[PlayerModeStyle.WIDE_TAB_EXIT_MS]）、
 * 入ってくる側を少し待ち時間をおいてフェードインさせ（[PlayerModeStyle.WIDE_TAB_ENTER_DELAY_MS]）、
 * 文字の位置を動かさない。
 * v2.3.15: 入ってくる側のフェード（[PlayerModeStyle.WIDE_TAB_ENTER_MS]）は、共有部品の
 * 移動（[PlayerModeStyle.WIDE_TAB_ART_MOVE_MS]）と同じ時刻に終わる。
 *
 * v2.1.23: 曲名・歌手名（INFO）と操作バー（TRANSPORT）の共有要素の移動を復活させた。
 * 共有要素は sharedBounds のオーバーレイに描かれるので、この間の親ペインのフェード
 * （出ていく側は WIDE_TAB_EXIT_MS、入ってくる側は WIDE_TAB_ENTER_DELAY_MS のあとに
 * WIDE_TAB_ENTER_MS）には引きずられない。共有要素自身のフェードは playerSharedBounds 側で
 * 横画面の時間に揃えてあるため、出ていく側は退場と同じ105msで消え、入ってくる側は
 * 移動時間（135ms）で現れる。
 */
internal fun AnimatedContentTransitionScope<PlayerTab>.playerWideTabTransitionSpec(
    target: PlayerTab
): ContentTransform {
    val enter = fadeIn(
        tween(
            durationMillis = PlayerModeStyle.WIDE_TAB_ENTER_MS.motionMillis(),
            delayMillis = PlayerModeStyle.WIDE_TAB_ENTER_DELAY_MS.motionMillis(),
            easing = FastOutSlowInEasing
        )
    )
    val exit = fadeOut(
        tween(
            durationMillis = PlayerModeStyle.WIDE_TAB_EXIT_MS.motionMillis(),
            easing = FastOutSlowInEasing
        )
    )
    return (enter togetherWith exit) using SizeTransform(clip = false) { _, _ ->
        tween(PlayerModeStyle.WIDE_TAB_EXIT_MS.motionMillis())
    }
}

/**
 * ジャケットをタップしたときに展開する音楽プレーヤーモード（v1.7.0）。
 *
 * 依頼（要約）：
 *  - 最上部1行：左に閉じる（⌄）＋現在時刻、右に充電アイコン＋残量％・満充電まで（必ず1行）
 *  - 背景：ジャケットから取った主色＋アクセント色を黒に溶かしたアンビエントグラデーション
 *  - v2.1.19: [曲|歌詞] の切り替えピルは削除。タブ切替は左右スワイプ（[playerTabSwipe]／
 *    [PlayerLyricsViewport]）、曲タブの1行歌詞ボックスのタップ、歌詞タブのジャケットのタップ
 *  - 曲タブ：大きな角丸ジャケット（再生中は少し大きい）・曲名・歌手名・提供元クレジット・
 *    1行歌詞プレビュー・6本のビジュアライザー・シークバー・再生コントロール
 *    （左外側 -10秒、右外側 その曲の歌詞タイミング調整）
 *  - 歌詞タブ：コンパクト曲ヘッダー＋大きなカラオケ歌詞（現在行が白く浮かび、
 *    前後は薄い。行をタップでその位置へシーク）
 *  - 最下部：通知カードが1件だけ収まる高さのスロット（下スライドで他の通知）
 *
 * デザインは Apple Music 風：深い黒、柔らかな光、丸みのある大きなジャケット、
 * 上品な細いシークバー、余白のある操作系。動きはアプリ共通の 0.75 倍速
 * （[MOTION_SPEED_SCALE] / [motionStiffness] / [motionMillis]）に合わせる。
 *
 * 画面全体を覆い、背景のタップ（本番ならロック画面へ）はここで受け止める。
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
internal fun PlayerMode(
    settings: AppSettings,
    battery: BatteryState,
    media: MediaInfoState,
    timeText: String,
    lyrics: PlayerLyricsInfo,
    timingOffsetMs: Int,
    positionTickMs: Long,
    baseAlpha: Float,
    /** 焼き付き防止のピクセルシフト（中身だけをずらす）。 */
    shiftX: Dp = 0.dp,
    shiftY: Dp = 0.dp,
    artFilter: ColorFilter?,
    visualizer: AudioVisualizerMonitor,
    backProgress: Float = 0f,
    onClose: () -> Unit,
    /**
     * 何も無い所（空いている部分）をタップしたとき（v1.7.7）。
     *
     * 依頼：「音楽プレーヤーモードでも空いてる部分タップしたらロック画面がつくようにして」。
     * 本番（`ChargeDreamService`）ではスクリーンセーバーを閉じてロック画面へ、
     * プレビューでは通常画面と同じく操作ボタンの表示切替を呼び出す。
     */
    onBackgroundTap: () -> Unit = {},
    onPreviousTrack: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextTrack: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onAttributionClick: (LyricsProvider) -> Unit,
    onTimingChange: ((Int) -> Unit)? = null,
    onTimingReset: (() -> Unit)? = null,
    timingSaved: Boolean = false,
    /**
     * v2.5.18: 再生中アプリのシャッフル・リピートの状態（画面のボタンのハイライト用）。
     * [MediaSessionHolder.playerModes] を渡す。既定はオフ・オフ。
     */
    playerModes: PlayerModeState = PlayerModeState(),
    /** v2.5.18: 左端のボタンに「シャッフル」を割り当てたときの切り替え。 */
    onToggleShuffle: () -> Unit = {},
    /** v2.5.18: 左端のボタンに「リピート」を割り当てたときの切り替え。 */
    onCycleRepeat: () -> Unit = {},
    /**
     * 通知カード（または保留中）があるか（v1.9.1）。
     *
     * 横向きの「曲」タブで、通知が無いときは左ペインをジャケットにめいっぱい使うために要る。
     * v1.9.8: 縦向きでも通知が無いときは通知エリアを詰めていた。
     * v1.9.13: 縦向きのジャケットは、通知の有無にかかわらず**常に最大化**する（この値では縮めない）。
     */
    hasNotifications: Boolean = true,
    notificationSlot: @Composable (Modifier) -> Unit,
    /** 開いたときのタブ（既定は「曲」）。テストや将来の「前回のタブを覚える」用。 */
    initialTab: PlayerTab = PlayerTab.SONG,
    /**
     * v1.9.3: 通常の充電時計画面のジャケット・曲名/歌手名・操作バーから、
     * そのまま場所と大きさを変えて移動させるためのスコープ。
     *
     * 呼び出し側（`ScreensaverScreen`）の `SharedTransitionLayout` を渡す。
     * 渡さないときはプレーヤーの中で自分のスコープを作る（単体表示・テスト用）。
     */
    screenShared: ClockPlayerTransition? = null,
    /**
     * v1.9.6: 通常画面⇄プレーヤーモードの1枚移動のために、ジャケットの位置を記録する。
     * 渡さないとき（単体表示・テスト）は何もしない。
     */
    jacketFlight: JacketFlightState? = null,
    /** v1.9.6: 移動のあいだ実物のジャケットを隠す（0f。場所はそのまま確保する）。 */
    artAlpha: Float = 1f,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    // v1.9.2: 縦横を切り替えても（画面の作り直し）、開いているタブとタイミング調整の開閉を保つ。
    //   依頼：「縦横切り替えでも同じ画面・タブをキープ」。
    var tab by rememberSaveable(initialTab) { mutableStateOf(initialTab) }
    var adjustOpen by rememberSaveable { mutableStateOf(false) }
    // v2.3.9: 歌詞タブを開き直すたびに同じ行を測り直さないよう、行の計測結果と横画面の行幅の
    //   実測を持ち回る（タブを切り替えても [PlayerMode] は生きているので、ここに置く）。
    val lyricMetricsCache = remember { LyricShelfMetricsCache() }
    val lyricFitWidthCache = remember { LyricFitWidthCache() }
    // v2.3.9: 縦画面のタブ切替で、共有部品をタブ本体と同じ 0.75倍速の tween で動かす。
    val tabBoundsTransform = rememberTabBoundsTransform()
    // v2.1.15: 通知スロットの中身の自然な高さ（px）。通知が来たときのジャケット縮小サイズを
    //   先に計算し、スロットの高さアニメーションと同じ曲線で補間するために親へ引き上げる。
    var notificationSlotNaturalHeightPx by remember { mutableIntStateOf(0) }

    val positionMs = media.currentPositionMs(positionTickMs)
    // v2.3.2: ジャケット抽出色は、曲が変わったときに急に切り替わらずなめらかに補間する。
    //   アンビエント背景は自分の中で色を補間する（[AlbumAmbientBackground]）ので、
    //   二重に遅れないようそこへは抽出したままの色を渡す。
    // v2.3.3: ジャケットだけが遅れて届く曲切替の一瞬の null で色が揺れないよう、
    //   取得待ちのあいだは直前のジャケットを色の計算に使う。
    val colorSourceAlbumArt = rememberColorSourceAlbumArt(
        media.albumArt,
        media.albumArtPending,
        media.isActive
    )
    val rawPalette = remember(colorSourceAlbumArt) { AlbumArtPalette.tintOf(colorSourceAlbumArt) }
    val palette = rememberAnimatedAlbumTint(rawPalette)
    val primaryTint = Color(palette.primaryArgb)
    val accentTint = Color(palette.accentArgb)
    val dim = baseAlpha.coerceIn(0.3f, 1f)

    // v1.9.1: ジャケットを左右にスライドしているあいだ、背景のアンビエントを薄くする。
    //   依頼：「ジャケットをスライドするにつれてアンビエントが薄くなっていったらいいね」。
    //   値は描画のときにだけ読む（[AlbumAmbientBackground] の fade）ので、
    //   ドラッグ中も画面全体の組み直しは起きない。
    // v2.5.9: 曲送りのスワイプ中に新旧2枚のジャケットが同居するあいだ、抜けていく側の
    //   遅れた書き込みでアンビエントが再び暗くならないよう、持ち主つきの [AmbientDragFade] にした。
    // v2.5.17: さらに、スワイプで送り出したあとは暗転を保持し（holding）、新曲のアンビエント色が
    //   揃ってから、前の曲の色から補間させずに新曲の色で立ち上げる。
    val artDrag = remember { AmbientDragFade() }
    // v2.5.17: アンビエントを新しい色で作り直すための世代。増やすと AlbumAmbientBackground が
    //   作り直され、色のアニメーションが今の対象（新曲の色）から始まる＝前の曲の色を補間しない。
    var ambientColorSnap by remember { mutableIntStateOf(0) }
    val ambientScope = rememberCoroutineScope()
    val latestColorSource = rememberUpdatedState(colorSourceAlbumArt)
    val latestTrackKey = rememberUpdatedState(
        media.title + "\u0000" + media.artist + "\u0000" + media.durationMs
    )
    // v2.5.17: スワイプ曲送り後の暗転解除。
    //   1) 曲が変わるまで暗転を保つ（変わらなければ送り出し不成立なので暗転だけ解く）
    //   2) 新曲のアンビエント色（ジャケット）が揃うまで暗転を保つ
    //   3) 揃ったら前の曲の色から補間させずに新曲の色へスナップし、その色のまま明るさを戻す
    //   ── これで「暗転 → 前の曲の色が復活 → 新曲の色」を断ち、暗転から直接新曲の色へ立ち上げる。
    LaunchedEffect(artDrag.holding) {
        if (!artDrag.holding) return@LaunchedEffect
        val heldTrack = latestTrackKey.value
        val heldArt = latestColorSource.value
        val trackChanged = withTimeoutOrNull(PlayerAmbient.HOLD_NO_CHANGE_TIMEOUT_MS) {
            snapshotFlow { latestTrackKey.value }.first { it != heldTrack }
        } != null
        if (trackChanged) {
            withTimeoutOrNull(PlayerAmbient.HOLD_TIMEOUT_MS) {
                snapshotFlow { latestColorSource.value }.first {
                    PlayerAmbient.colorSourceSwitched(heldArt, it)
                }
            }
            ambientColorSnap += 1
        }
        val epochAtStart = artDrag.reportEpoch
        artDrag.endHolding()
        val startRatio = artDrag.ratio.floatValue
        // v2.5.23: 暗転の立ち上げも、ぼかし・ドラッグ中の暗転と同じ進行カーブ（PlayerGlass）で
        //   進める。比（ratio）を直接 0 へ動かすと、5乗カーブのせいで暗転が解ける瞬間が
        //   1フレームほどで急に明るくなるため、進み具合（1 → 0）をアニメーションして
        //   比へ逆算（ratioForProgress）して書き戻す。暗転（0.18倍）から新曲色へなめらかに立ち上がる。
        val startProgress = PlayerGlass.progressOfRatio(startRatio)
        ambientScope.launch {
            animate(
                initialValue = startProgress,
                targetValue = 0f,
                animationSpec = tween(
                    durationMillis = PlayerAmbient.RELEASE_FADE_MS.motionMillis(),
                    easing = FastOutSlowInEasing
                )
            ) { value, _ ->
                artDrag.writeRelease(epochAtStart, PlayerGlass.ratioForProgress(value))
            }
        }
    }

    // v1.7.2: M3E の色。テーマの colorScheme にジャケットの2色を混ぜて、設定画面と揃える。
    val colorScheme = MaterialTheme.colorScheme
    val colors = remember(colorScheme, primaryTint, accentTint, dim) {
        PlayerM3Colors.of(colorScheme, primaryTint, accentTint, dim)
    }
    // v1.9.7: 開閉の移動中、曲名/歌手名と操作バーの色を「この画面の色」へ寄せるため、
    //   最前面の1組（[JacketFlightOverlay]）へこの画面の色を渡す。
    LaunchedEffect(colors, jacketFlight) { jacketFlight?.playerColors = colors }
    // v1.7.3: 実機でヘッダーがステータスバー／インカメラの際まで詰まっていたので、
    //   インセット＋余白ぶん中身を下げる（インセットが 0 でも最低 40dp は空ける）。
    // v2.1.20: 横画面でパンチホール（displayCutout）に UI が被らないよう、
    //   safeDrawing と displayCutout の左右・上下インセットを両方見て必ず確保する。
    val layoutDirection = LocalLayoutDirection.current
    val safeDrawingPadding = WindowInsets.safeDrawing.asPaddingValues()
    val displayCutoutPadding = WindowInsets.displayCutout.asPaddingValues()
    val insetStartDp = maxOf(
        safeDrawingPadding.calculateLeftPadding(layoutDirection).value,
        displayCutoutPadding.calculateLeftPadding(layoutDirection).value
    ).coerceAtLeast(0f)
    val insetEndDp = maxOf(
        safeDrawingPadding.calculateRightPadding(layoutDirection).value,
        displayCutoutPadding.calculateRightPadding(layoutDirection).value
    ).coerceAtLeast(0f)
    val insetTopDp = maxOf(
        safeDrawingPadding.calculateTopPadding().value,
        displayCutoutPadding.calculateTopPadding().value
    ).coerceAtLeast(0f)
    val insetBottomDp = maxOf(
        safeDrawingPadding.calculateBottomPadding().value,
        displayCutoutPadding.calculateBottomPadding().value
    ).coerceAtLeast(0f)
    val contentTopPaddingDp = PlayerModeStyle.contentTopPaddingDp(insetTopDp)
    val contentBottomPaddingDp = PlayerModeStyle.portraitContentBottomPaddingDp(insetBottomDp)
    val landscapeTopPaddingDp = PlayerModeStyle.landscapeContentTopPaddingDp(insetTopDp)
    val landscapeBottomPaddingDp = PlayerModeStyle.landscapeContentBottomPaddingDp(insetBottomDp)

    val secondary = colors.onSurfaceVariant
    val tertiary = colors.onSurfaceFaint
    // v2.1.15: 通知スロットの中身の自然な高さ（dp）。未実測のあいだはフォールバック。
    val notificationSlotNaturalDp = with(density) {
        if (notificationSlotNaturalHeightPx > 0) {
            notificationSlotNaturalHeightPx.toDp()
        } else {
            PlayerModeStyle.notificationAreaHeightDp(measuredCardDp = 0f, count = 1).dp
        }
    }
    // v2.5.13: タイミング調整カードを「操作バーのレイヤーの上」に重ねるための下端の余白。
    //   通知があるときは伸びた通知スロット（と縦画面のすき間）のぶんだけ持ち上げる。
    //   v2.4.0 の浮かぶパネル（FloatingDismissPanelHost）は既定位置を開いた瞬間に決めるため、
    //   伸縮アニメーション中の値を渡すと、画面を開いた直後に開いたときスロットの高さが
    //   まだ 0 に近く、通知エリアに重なってしまう。目標値をそのまま渡す。
    val timingPanelBottomInsetDp: Dp = if (hasNotifications) notificationSlotNaturalDp else 0.dp

    // v1.8.1: アンビエントを再生中の音に合わせて動かす（設定ON かつ 再生中だけ）。
    //   無音・権限なし（バーが 0）のときは動かず、ベースのアンビエントのまま静止する。
    val ambientLevels = visualizer.levels.collectAsState()
    val ambientPulse = rememberAmbientPulse(
        levels = ambientLevels,
        active = AlbumAmbient.shouldPulse(
            audioReactive = settings.ambientAudioReactive,
            mediaPlaying = media.isActive && media.isPlaying,
            visible = true
        ),
        enabled = settings.ambientAudioReactive
    )

    // v1.9.0: 横向きの2列レイアウトで、左のジャケットと右の曲情報・操作の向きを揃えるため、
    //   曲送りの向きとジャケットを画面（PlayerMode）側で持つ。縦向きは従来どおり
    //   [PlayerSongTab] が自分で持つ（この値は使わない）。
    val wideTrackKey = media.title + "\u0000" + media.artist + "\u0000" + media.durationMs
    var wideDirection by remember { mutableStateOf(TrackDirection.NEXT) }
    val wideGoNext: () -> Unit = {
        wideDirection = TrackDirection.NEXT
        onNextTrack()
    }
    val wideGoPrevious: () -> Unit = {
        wideDirection = TrackDirection.PREVIOUS
        onPreviousTrack()
    }
    val wideArt = media.albumArt
    val wideArtImage: ImageBitmap? = remember(wideArt) { wideArt?.asImageBitmap() }
    val wideHaptics = rememberSettingHaptics(
        enabled = settings.hapticEnabled,
        strength = settings.hapticStrength
    )
    // v2.1.8: プレーヤーモードの地色も画面全体の背景色の設定に従う（既定は純黒）。
    //   アンビエントはこの地色の上に重なって溶け合う。
    val playerScreenBackground = screenBackgroundColorOf(settings)

    // v2.5.18: 音楽プレーヤー左端のボタンの割り当て（設定）と、シャッフル／リピートの状態・操作を
    //   操作系（PlayerTransport / PlayerControls）へ渡す。表示中の曲のアプリに対する状態だけを使う。
    val leftSlot = PlayerLeftSlot(
        action = settings.playerLeftButtonAction,
        shuffleOn = playerModes.forPackage(media.packageName).shuffleEnabled,
        repeatMode = playerModes.forPackage(media.packageName).repeatMode,
        onToggleShuffle = onToggleShuffle,
        onCycleRepeat = onCycleRepeat
    )

    CompositionLocalProvider(LocalPlayerLeftSlot provides leftSlot) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(playerScreenBackground)
            .graphicsLayer {
                val p = backProgress.coerceIn(0f, 1f)
                scaleX = 1f - 0.06f * p
                scaleY = 1f - 0.06f * p
                alpha = 1f - 0.30f * p
            }
    ) {
        // ① アンビエントグラデーション（ジャケットの主色＋アクセント色を黒に溶かす）
        //   v1.8.0: 通常画面と共通の [AlbumAmbientBackground] に切り出した。
        //   v2.5.17: スワイプ曲送り後、新曲の色が揃ったタイミングで key を変えて作り直し、
        //   前の曲の色を補間せずに新曲の色から立ち上げる。
        key(ambientColorSnap) {
            AlbumAmbientBackground(
                tint = rawPalette,
                baseAlpha = dim,
                modifier = Modifier.fillMaxSize(),
                strength = settings.ambientStrength,
                pulse = { ambientPulse.value },
                fade = { PlayerAmbient.dragFade(artDrag.ratio.floatValue) }
            )
        }

        // 背景のタップ（本番ならロック画面へ／プレビューなら操作ボタン）をここで受ける。
        //   中身より後ろの層に置き、ボタンやシークバーの操作はそのまま届くようにする。
        //   v1.7.7: 以前は空の `{ }` でタップを吸い取るだけだったので、何も起きなかった。
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onBackgroundTap() }
        )

        // v1.9.0: 設定「横向きを許可する」がONで画面が横長のときは、左にジャケット
        //   （歌詞タブでは曲情報と操作）、右に曲名・歌詞・操作を並べる2列にする。
        //   OFF のときはこれまでどおりの縦1列。
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val wide = OrientationLayout.usesTwoPane(
                widthDp = maxWidth.value,
                heightDp = maxHeight.value,
                allowLandscape = settings.allowLandscape
            )
            // v1.9.1: 曲⇄歌詞の切り替えで、構成パーツ（ジャケット大⇄ミニジャケット、
            //   曲名/歌手名、シークバー・再生コントロール）を「いまの場所・大きさ →
            //   次の場所・大きさ」へ滑らかに移動・変形させる（Shared Element Transition）。
            //   縦向きも横向きも同じスコープを使う。
            // v1.9.3: 通常画面から開くときは、そのスコープをそのまま借りる
            //   （通常画面のジャケットからプレーヤーのジャケットへ移動するため）。
            PlayerSharedRoot(provided = screenShared?.scope) { sharedScope ->
                if (wide) {
                    // v2.1.15: 横向きの寸法は画面（BoxWithConstraints の外枠）から先に決める。
                    //   通知スロットの高さアニメーション中に、内側の BoxWithConstraints を毎フレーム
                    //   再測定・再コンポーズしないよう（カクつきの原因）、ジャケットの目標サイズを
                    //   ここで安定に計算し、animateDpAsState で直接補間する。
                    val rootWidthDp = maxWidth.value
                    val rootHeightDp = maxHeight.value
                    // v2.1.20: 左右の displayCutout／safeDrawing インセットも引いて、
                    //   実際に使える幅・高さからペインとジャケットの寸法を出す。
                    val wideRowWidthDp = (rootWidthDp - insetStartDp - insetEndDp -
                        PlayerModeStyle.SIDE_PADDING_DP * 2f -
                        OrientationLayout.PANE_GAP_DP).coerceAtLeast(0f)
                    val wideLeftPaneWidthDp = wideRowWidthDp * OrientationLayout.PLAYER_LEFT_SHARE
                    val widePaneHeightDp = (rootHeightDp - landscapeTopPaddingDp -
                        landscapeBottomPaddingDp).coerceAtLeast(0f)
                    val wideTabAreaHeightDp = (widePaneHeightDp - PlayerModeStyle.HEADER_HEIGHT_DP)
                        .coerceAtLeast(0f)
                    // v2.3.15: 曲→歌詞・歌詞→曲のどちらも、待ち時間なしで共有ジャケットを
                    //   そのまま動かす（以前は戻る方向だけ 187ms 待っていて、最初が止まって
                    //   見え、そのあと急に拡大してきた）。
                    val wideArtBoundsTransform = rememberWideArtBoundsTransform(0)
                    // 曲タブ左ペインの目標サイズ（通知あり／なし）。スロットの高さ補間と同じ
                    //   長さ・同じ曲線（NOTIFICATION_SLOT_ANIM_MS / FastOutSlowInEasing）で補間するので、
                    //   ジャケットがガクッとせず、縦横比を保ったまま滑らかに縮む。
                    val wideSongArtTargetDp = OrientationLayout.playerArtSizeDp(
                        paneWidthDp = wideLeftPaneWidthDp,
                        paneHeightDp = (wideTabAreaHeightDp -
                            if (hasNotifications) notificationSlotNaturalDp.value else 0f)
                            .coerceAtLeast(0f),
                        ratio = if (hasNotifications) {
                            OrientationLayout.PLAYER_ART_RATIO
                        } else {
                            OrientationLayout.PLAYER_ART_FILL_RATIO
                        }
                    )
                    val wideSongArtSizeDp by animateDpAsState(
                        targetValue = wideSongArtTargetDp.dp,
                        animationSpec = tween(
                            PlayerModeStyle.NOTIFICATION_SLOT_ANIM_MS.motionMillis(),
                            easing = FastOutSlowInEasing
                        ),
                        label = "playerWideArtSize"
                    )
                    // 歌詞タブの大ジャケット（通知なし時）の固定サイズ。通知でミニヘッダーへ
                    //   切り替わるあいだも退場側を毎フレーム縮めないので、scaleOut / fade が素直に動く。
                    // v2.3.8: 依頼「アーティスト名と操作バーに空白があるからそこうめてジャケットを
                    //   大きくしてほしい」。v2.2.10〜v2.3.7 は曲名・歌手名の下に使わなくなった
                    //   クレジット行（30dp）の高さを予約し続けていたため、その分が丸ごと空白になり、
                    //   大ジャケットの一辺がその高さぶん小さくなっていた。
                    //   クレジットを歌詞の上へ移した v2.3.8 では予約を廃止し、空いた高さを
                    //   大ジャケットへ回す（[PlayerModeStyle.WIDE_LYRICS_INFO_BLOCK_DP]）。
                    val wideLyricsInfoBlockDp = PlayerModeStyle.WIDE_LYRICS_INFO_BLOCK_DP
                    val wideLyricsBigArtSizeDp = OrientationLayout.playerArtSizeDp(
                        paneWidthDp = wideLeftPaneWidthDp,
                        paneHeightDp = (wideTabAreaHeightDp -
                            PlayerModeStyle.PLAYER_TRANSPORT_HEIGHT_DP - wideLyricsInfoBlockDp)
                            .coerceAtLeast(0f),
                        ratio = OrientationLayout.PLAYER_ART_FILL_RATIO
                    )
                    // v2.1.19: 横シフト方式は廃止（[OrientationLayout.PLAYER_SONG_WIDE_SHIFT_DP] /
                    //   [OrientationLayout.PLAYER_LYRICS_WIDE_SHIFT_DP] とも 0dp 固定）。
                    //   タブを切り替えてもヘッダー・左ペインの枠や余白は一切横に動かない。
                    //   歌詞タブのバランスは右ペインの歌詞コンテナ側の余白と文字サイズで整える。
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .offset(x = shiftX, y = shiftY)
                            .padding(
                                start = (insetStartDp + PlayerModeStyle.SIDE_PADDING_DP).dp,
                                end = (insetEndDp + PlayerModeStyle.SIDE_PADDING_DP).dp,
                                top = landscapeTopPaddingDp.dp,
                                bottom = landscapeBottomPaddingDp.dp
                            ),
                        horizontalArrangement = Arrangement.spacedBy(OrientationLayout.PANE_GAP_DP.dp)
                    ) {
                        // ---------------------------------------- 左ペイン
                        // v2.1.15: タイミング調整カードを操作バーのレイヤーの上に重ねるため、
                        //   ペインを Box で包み、その上層にカードを重ねる（レイアウトの高さは変えない）。
                        Box(
                            modifier = Modifier
                                .weight(OrientationLayout.PLAYER_LEFT_SHARE)
                                .fillMaxHeight()
                                .testTag("playerLandscapeLeft")
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                            PlayerHeaderRow(
                                timeText = timeText,
                                battery = battery,
                                colors = colors,
                                dim = dim,
                                onClose = onClose
                            )

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f),
                                contentAlignment = Alignment.Center
                            ) {
                                // v1.9.1: 曲⇄歌詞の入れ替えで、大ジャケットがミニジャケットへ
                                //   そのまま縮んで動くよう、左ペインも AnimatedContent にする。
                                AnimatedContent(
                                    targetState = tab,
                                    // v2.1.20: 横画面は上下スライドをやめ、フェードだけにする
                                    //   （切り替え中に曲名・シークバー・操作ボタンが上下に動かない）。
                                    transitionSpec = { playerWideTabTransitionSpec(targetState) },
                                    modifier = Modifier.fillMaxSize(),
                                    label = "playerLeftPaneWide"
                                ) { shownTab ->
                                    val shared = PlayerSharedTransition(sharedScope, this)
                                    when (shownTab) {
                                        PlayerTab.SONG -> Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            // v2.1.15: BoxWithConstraints の毎フレーム再測定をやめ、
                                            //   スロットの高さと同じ曲線で補間したサイズを直接使う。
                                            PlayerArtwork(
                                                image = wideArtImage,
                                                colorFilter = artFilter,
                                                isPlaying = media.isPlaying,
                                                colors = colors,
                                                size = wideSongArtSizeDp,
                                                trackKey = wideTrackKey,
                                                direction = wideDirection,
                                                dragFade = artDrag,
                                                onPreviousTrack = wideGoPrevious,
                                                onNextTrack = wideGoNext,
                                                jacketFlight = jacketFlight,
                                                artAlpha = artAlpha,
                                                modifier = Modifier.playerArtSharedBoundsWide(
                                                    shared = shared,
                                                    boundsTransform = wideArtBoundsTransform
                                                )
                                            )
                                        }

                                        PlayerTab.LYRICS -> Box(modifier = Modifier.fillMaxSize()) {
                                            // v2.1.6: 歌詞拡大中でも、通知が無い通常時は左ペインの空白を使って
                                            //   ジャケットを大きく配置する（依頼：「横向きの歌詞拡大中でもジャケットを
                                            //   大きく配置し、通知が来たときだけ今の画面に滑らかなアニメーションで
                                            //   移るようにしてほしい」）。
                                            //   通知が来たときだけ、ミニジャケット＋曲名カードの従来レイアウトへ
                                            //   滑らかに移り、通知が消えたらまた大きなジャケットへ戻る。
                                            // v2.1.15: 外側の BoxWithConstraints をやめ、大ジャケットは固定サイズに。
                                            val compact = hasNotifications
                                            Column(modifier = Modifier.fillMaxSize()) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .weight(1f),
                                                    contentAlignment = Alignment.TopCenter
                                                ) {
                                                    AnimatedContent(
                                                        targetState = compact,
                                                        transitionSpec = {
                                                            // 0.75倍速の共通モーションに合わせた、フェード＋少しの伸縮＋大きさの補間。
                                                            val enter = fadeIn(tween(260.motionMillis())) +
                                                                scaleIn(
                                                                    initialScale = 0.92f,
                                                                    animationSpec = tween(
                                                                        340.motionMillis(),
                                                                        easing = FastOutSlowInEasing
                                                                    )
                                                                )
                                                            val exit = fadeOut(tween(180.motionMillis())) +
                                                                scaleOut(
                                                                    targetScale = 0.94f,
                                                                    animationSpec = tween(
                                                                        260.motionMillis(),
                                                                        easing = FastOutSlowInEasing
                                                                    )
                                                                )
                                                            (enter togetherWith exit) using SizeTransform(clip = false) { _, _ ->
                                                                tween(
                                                                    340.motionMillis(),
                                                                    easing = FastOutSlowInEasing
                                                                )
                                                            }
                                                        },
                                                        modifier = Modifier.fillMaxSize(),
                                                        label = "playerLyricsWideArt"
                                                    ) { showCompact ->
                                                        // 切り替え中、出ていく側は共有部品を外して素直にフェードアウトさせる
                                                        //   （同じキーの共有部品が同時に2つになって視覚的にぶつからないように）。
                                                        val branchShared = if (showCompact == compact) shared else null
                                                        if (showCompact) {
                                                            // 通知があるとき：ミニジャケット＋曲名カード（従来のレイアウト）
                                                            // v2.3.8: 提供元クレジットは右ペインの歌詞の上へ移した。
                                                            PlayerMiniHeader(
                                                                media = media,
                                                                artFilter = artFilter,
                                                                colors = colors,
                                                                baseAlpha = dim,
                                                                haptics = wideHaptics,
                                                                onArtClick = { tab = PlayerTab.SONG },
                                                                shared = branchShared,
                                                                jacketFlight = jacketFlight,
                                                                artAlpha = artAlpha,
                                                                sharedBoundsTransform = wideArtBoundsTransform,
                                                                modifier = Modifier.fillMaxWidth()
                                                            )
                                                        } else {
                                                            // 通知が無いとき：大きな正方形ジャケット＋曲名・歌手名
                                                            // v2.1.15: 通知の切り替え中も縮まない固定サイズ。
                                                            //   親の縮む制約を無視して同じ大きさのまま scaleOut / fade で
                                                            //   抜けるようにし、BoxWithConstraints の再測定暴れを防ぐ。
                                                            // v2.1.20: ジャケット枠と曲名・歌手名枠を最初から固定サイズ・固定位置の
                                                            //   コンテナ（Box）で確保する。ジャケットが共有要素として縮小・移動しても、
                                                            //   その下の曲名・歌手名・シークバー・操作ボタンは一切上下に動かず、
                                                            //   ジャケットが着地してから（遅延フェードインで）重ならずに現れる。
                                                            Box(
                                                                modifier = Modifier
                                                                    .fillMaxSize()
                                                                    // v2.1.15: 固定サイズの大ジャケットが退場中に外へはみ出して
                                                                    //   ヘッダーや操作バーに重ならないよう、この枠でクリップする。
                                                                    .clipToBounds(),
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                Column(
                                                                    modifier = Modifier.requiredSize(
                                                                        width = wideLeftPaneWidthDp.dp,
                                                                        height = (wideLyricsBigArtSizeDp +
                                                                            wideLyricsInfoBlockDp).dp
                                                                    ),
                                                                    horizontalAlignment = Alignment.CenterHorizontally,
                                                                    verticalArrangement = Arrangement.Top
                                                                ) {
                                                                    // ① ジャケットの固定枠（最初から同じ位置・同じ大きさ）
                                                                    Box(
                                                                        modifier = Modifier
                                                                            .size(wideLyricsBigArtSizeDp.dp)
                                                                            .testTag("playerLyricsWideArtSlot"),
                                                                        contentAlignment = Alignment.Center
                                                                    ) {
                                                                        PlayerArtwork(
                                                                            image = wideArtImage,
                                                                            colorFilter = artFilter,
                                                                            isPlaying = media.isPlaying,
                                                                            colors = colors,
                                                                            size = wideLyricsBigArtSizeDp.dp,
                                                                            trackKey = wideTrackKey,
                                                                            direction = wideDirection,
                                                                            dragFade = artDrag,
                                                                            onPreviousTrack = wideGoPrevious,
                                                                            onNextTrack = wideGoNext,
                                                                            jacketFlight = jacketFlight,
                                                                            artAlpha = artAlpha,
                                                                            // v2.1.19: 歌詞タブの大きなジャケットもタップで曲タブ（ジャケット拡大）へ戻る。
                                                                            onArtClick = {
                                                                                wideHaptics.click()
                                                                                tab = PlayerTab.SONG
                                                                            },
                                                                            modifier =
                                                                                Modifier.playerArtSharedBoundsWide(
                                                                                    shared = branchShared,
                                                                                    boundsTransform = wideArtBoundsTransform
                                                                                )
                                                                        )
                                                                    }
                                                                    Spacer(modifier = Modifier.height(PlayerModeStyle.ART_TO_TITLE_GAP_DP.dp))
                                                                    // ② v2.3.5: 曲名・歌手名の固定枠（ジャケットの移動に影響されない）。
                                                                    // v2.3.8: 提供元クレジットを右ペインの「歌詞の上」へ移したので、
                                                                    //   曲名・歌手名が左ペインの幅いっぱいを使える（折り返しなし・Ellipsis は維持）。
                                                                    Row(
                                                                        modifier = Modifier
                                                                            .fillMaxWidth()
                                                                            .height(PlayerModeStyle.SONG_INFO_HEIGHT_DP.dp)
                                                                            .testTag("playerLyricsWideInfoSlot"),
                                                                        verticalAlignment = Alignment.CenterVertically
                                                                    ) {
                                                                        PlayerSongInfo(
                                                                            media = media,
                                                                            trackKey = wideTrackKey,
                                                                            direction = wideDirection,
                                                                            lyrics = lyrics,
                                                                            colors = colors,
                                                                            jacketFlight = jacketFlight,
                                                                            // v2.1.23: 曲タブ右ペインの曲名・歌手名から同じキーで
                                                                            //   この枠へ、ジャケットと同じ boundsTransform（同じ時間・
                                                                            //   曲線・遅延）で滑らかに移す。文字は Fit の縮尺で運ぶ。
                                                                            modifier = Modifier
                                                                                .weight(1f)
                                                                                .playerSharedBounds(
                                                                                    key = PlayerSharedKeys.INFO,
                                                                                    shared = branchShared,
                                                                                    resizeMode = SharedTransitionScope.ResizeMode.scaleToBounds(
                                                                                        contentScale = ContentScale.Fit,
                                                                                        alignment = Alignment.Center
                                                                                    ),
                                                                                    boundsTransform = wideArtBoundsTransform
                                                                                )
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                }
                                                // v1.9.1: 歌詞拡大時のシークバーは、ペイン幅の 7/8。
                                                // v2.1.20: 操作バーは下端の固定位置にそのまま置く。
                                                // v2.1.23: 曲タブ右ペインの操作バーから同じキーでこの位置へ、
                                                //   ジャケット・曲名と同じ boundsTransform（同じ時間・曲線・遅延）で
                                                //   滑らかに移す（下端の固定位置はそのまま）。
                                                PlayerTransport(
                                                    media = media,
                                                    currentMs = positionMs,
                                                    colors = colors,
                                                    baseAlpha = dim,
                                                    adjustActive = adjustOpen || timingSaved,
                                                    hapticsEnabled = settings.hapticEnabled,
                                                    hapticStrength = settings.hapticStrength,
                                                    onSeekTo = onSeekTo,
                                                    onPreviousTrack = wideGoPrevious,
                                                    onTogglePlayPause = onTogglePlayPause,
                                                    onNextTrack = wideGoNext,
                                                    onToggleAdjust = { adjustOpen = !adjustOpen },
                                                    seekWidthFraction =
                                                        OrientationLayout.PLAYER_LYRICS_SEEK_FRACTION,
                                                    jacketFlight = jacketFlight,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .playerSharedBounds(
                                                            key = PlayerSharedKeys.TRANSPORT,
                                                            shared = shared,
                                                            boundsTransform = wideArtBoundsTransform
                                                        )
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 通知（1件だけ）。v2.1.15: タイミング調整の開閉では高さを変えない
                            //   （adjustOpen を予約から外したので、開閉でジャケットが動かない）。
                            // v1.9.1: 通知が無いときは高さ0にして、左ペインをジャケットに
                            //   めいっぱい使う（通知が来たら滑らかに伸びてジャケットが縮む）。
                            PlayerReservedNotificationSlot(
                                reserved = hasNotifications,
                                content = notificationSlot,
                                onNaturalHeightChanged = { notificationSlotNaturalHeightPx = it }
                            )
                            } // Column(左ペイン)
                            // v2.1.15: 歌詞タブのタイミング調整カードは、左ペインの操作バーの
                            //   レイヤーの上に重ねて表示する（開閉してもレイアウトは動かない）。
                            if (onTimingChange != null && tab == PlayerTab.LYRICS) {
                                PlayerTimingPanel(
                                    visible = adjustOpen,
                                    offsetMs = timingOffsetMs,
                                    commonOffsetMs = settings.lyricsTimingOffsetMs,
                                    saved = timingSaved,
                                    colors = colors,
                                    baseAlpha = dim,
                                    onTimingChange = onTimingChange,
                                    onReset = onTimingReset,
                                    onClose = { adjustOpen = false },
                                    // v2.4.0: 通知があるときは伸びたスロットのぶん持ち上げて、
                                    //   左ペインの操作バーに重なる位置に置く。
                                    bottomPadding = timingPanelBottomInsetDp
                                )
                            }
                        } // Box(左ペイン)

                        // ---------------------------------------- 右ペイン
                        // v2.1.15: 曲タブのタイミング調整カードを操作バーのレイヤーの上に重ねるため、
                        //   右ペインも Box で包み、上層にカードを重ねる。
                        Box(
                            modifier = Modifier
                                .weight(1f - OrientationLayout.PLAYER_LEFT_SHARE)
                                .fillMaxHeight()
                                .testTag("playerLandscapeRight")
                        ) {
                            Column(modifier = Modifier.fillMaxSize()) {
                            // v2.1.19: [曲|歌詞] ピルを削除し、タブの中身を上から使う。

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                AnimatedContent(
                                    targetState = tab,
                                    // v2.1.20: 横画面のタブ切替は上下スライドをやめ、
                                    //   出ていく側を先に消してから入ってくる側をフェードインする。
                                    transitionSpec = { playerWideTabTransitionSpec(targetState) },
                                    modifier = Modifier.fillMaxSize(),
                                    label = "playerTabWide"
                                ) { shown ->
                                    // v2.1.23: 曲タブ⇄歌詞タブの切替で、右ペインの曲名・歌手名と
                                    //   操作バーを、左ペインの歌詞タブの同じキーの相手へ
                                    //   ジャケットと同じ boundsTransform で移動させる。
                                    val shared = PlayerSharedTransition(sharedScope, this)
                                    when (shown) {
                                        PlayerTab.SONG -> PlayerSongTabWide(
                                            media = media,
                                            lyrics = lyrics,
                                            lyricsPositionMs = positionMs,
                                            timingOffsetMs = timingOffsetMs,
                                            trackKey = wideTrackKey,
                                            direction = wideDirection,
                                            colors = colors,
                                            baseAlpha = dim,
                                            showVisualizer = settings.showAudioVisualizer,
                                            showInterludeDots = settings.showInterludeDots,
                                            visualizer = visualizer,
                                            adjustActive = adjustOpen || timingSaved,
                                            hapticsEnabled = settings.hapticEnabled,
                                            hapticStrength = settings.hapticStrength,
                                            onOpenLyrics = { tab = PlayerTab.LYRICS },
                                            onGoPrevious = wideGoPrevious,
                                            onTogglePlayPause = onTogglePlayPause,
                                            onGoNext = wideGoNext,
                                            onSeekTo = onSeekTo,
                                            onToggleAdjust = { adjustOpen = !adjustOpen },
                                            shared = shared,
                                            sharedBoundsTransform = wideArtBoundsTransform,
                                            jacketFlight = jacketFlight,
                                            onAttributionClick = { onAttributionClick(lyrics.provider) },
                                            // v2.3.9: 複数行の歌詞表示。歌詞タブと同じ計測キャッシュと倍率を使う。
                                            metricsCache = lyricMetricsCache,
                                            fitWidthCache = lyricFitWidthCache,
                                            lyricsFontScalePercent = PlayerModeStyle
                                                .wideLyricsScalePercent(settings.playerLyricsScalePercent),
                                            // v2.3.15: 横画面のジャケット拡大中の歌詞表示スタイル（設定で 1行⇄複数行）。
                                            jacketLyricsDisplay = settings.landscapeJacketLyricsDisplay
                                        )

                                        PlayerTab.LYRICS -> {
                                            // v1.9.16: 横向きの歌詞タブも行切り替え判定を 50ms ごとに更新する
                                            //   （1秒ごとの位置更新では改行が最大1秒遅れていた）。
                                            var wideTickMs by remember {
                                                mutableLongStateOf(SystemClock.elapsedRealtime())
                                            }
                                            LaunchedEffect(media.isPlaying, media.title, media.durationMs) {
                                                wideTickMs = SystemClock.elapsedRealtime()
                                                if (!media.isPlaying) return@LaunchedEffect
                                                while (true) {
                                                    kotlinx.coroutines.delay(PlayerLyricShelf.LINE_TICK_INTERVAL_MS)
                                                    wideTickMs = SystemClock.elapsedRealtime()
                                                }
                                            }
                                            val wideSyncMs = media.currentPositionMs(wideTickMs)
                                            val wideLyricPosition = remember(
                                                lyrics.lines,
                                                wideSyncMs,
                                                timingOffsetMs,
                                                media.durationMs
                                            ) {
                                                com.umeonigiri.chargescreensaver.lyrics.LyricsTiming.apply(
                                                    positionMs = wideSyncMs,
                                                    offsetMs = timingOffsetMs,
                                                    durationMs = media.durationMs
                                                )
                                            }
                                            val wideWindow = remember(
                                                lyrics.lines,
                                                wideLyricPosition,
                                                media.durationMs
                                            ) {
                                                LyricWindow.at(lyrics.lines, wideLyricPosition, media.durationMs)
                                            }
                                            // v2.1.20: 依頼「まだ歌詞拡大モードの右の空きが気になる」
                                            //   「左揃えはキープしたい」。右ペインの中央に歌詞ブロック（幅 86%）を
                                            //   置き、ブロックの中では行頭も文字も左揃え（TextAlign.Start）を保つ。
                                            //   ブロック自体を中央寄りにすることで、右側だけが大きく空くのを防ぐ。
                                            // v2.3.8: 依頼「歌詞の提供元は歌詞の上に置くように」。左ペインの曲名横から
                                            //   外し、右ペインの歌詞一覧の上（歌詞ブロックと同じ幅 86% の右端揃え）に置く。
                                            //   タップで提供元切り替えシートが開く動作はそのまま。
                                            Column(modifier = Modifier.fillMaxSize()) {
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
                                                                .fillMaxWidth(
                                                                    PlayerModeStyle
                                                                        .PLAYER_LYRICS_WIDE_BLOCK_WIDTH_FRACTION
                                                                )
                                                                .padding(
                                                                    bottom = PlayerModeStyle
                                                                        .LYRICS_CREDIT_BELOW_GAP_DP.dp
                                                                )
                                                                .testTag("playerLyricsWideCreditSlot"),
                                                            horizontalAlignment = Alignment.End,
                                                            onClick = { onAttributionClick(lyrics.provider) }
                                                        )
                                                    }
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .weight(1f),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    PlayerLyricsViewport(
                                                        lyrics = lyrics,
                                                        currentIndex = wideWindow.index,
                                                        lyricWindow = wideWindow,
                                                        media = media,
                                                        lyricPosition = wideLyricPosition,
                                                        timingOffsetMs = timingOffsetMs,
                                                        showInterludeDots = settings.showInterludeDots,
                                                        colors = colors,
                                                        baseAlpha = dim,
                                                        haptics = wideHaptics,
                                                        onSeekTo = onSeekTo,
                                                        onBackToSong = { tab = PlayerTab.SONG },
                                                        modifier = Modifier
                                                            .fillMaxHeight()
                                                            .fillMaxWidth(
                                                                PlayerModeStyle
                                                                    .PLAYER_LYRICS_WIDE_BLOCK_WIDTH_FRACTION
                                                            ),
                                                        // v2.3.1: ここに付いていた testTag("playerLyricsWideBlock") は、
                                                        //   PlayerLyricsViewport 自身の testTag("playerLyricsView") と
                                                        //   同じノードで重なって後者を隠していたため外した
                                                        //   （参照しているテスト・本番コードはなく、縦横で playerLyricsView に統一）。
                                                        fontScalePercent = PlayerModeStyle
                                                            .wideLyricsScalePercent(
                                                                settings.playerLyricsScalePercent
                                                            ),
                                                        centerFitContent = true,
                                                        metricsCache = lyricMetricsCache,
                                                        fitWidthCache = lyricFitWidthCache
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            } // Column(右ペイン)
                            // v2.1.15: 曲タブの操作バーは右ペインにあるので、タイミング調整カードは
                            //   その上に重ねて表示する。
                            if (onTimingChange != null && tab == PlayerTab.SONG) {
                                PlayerTimingPanel(
                                    visible = adjustOpen,
                                    offsetMs = timingOffsetMs,
                                    commonOffsetMs = settings.lyricsTimingOffsetMs,
                                    saved = timingSaved,
                                    colors = colors,
                                    baseAlpha = dim,
                                    onTimingChange = onTimingChange,
                                    onReset = onTimingReset,
                                    onClose = { adjustOpen = false },
                                    bottomPadding = 0.dp
                                )
                            }
                        } // Box(右ペイン)
                    }
                } else {
                    // v1.9.13: ジャケットの大きさは、画面全体の寸法から先に決めておく
                    //   （内側のスコープでは BoxWithConstraints の値が暗黙に読めないため）。
                    val portraitWidthDp = maxWidth.value
                    // v2.1.15: タイミング調整カードを操作バーのレイヤーの上に重ねるため、
                    //   画面全体を Box で包み、その上層にカードを重ねる（レイアウトは動かさない）。
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            // 焼き付き防止：背景はそのままに、中身だけをゆっくりずらす。
                            .offset(x = shiftX, y = shiftY)
                            .padding(
                                start = (insetStartDp + PlayerModeStyle.SIDE_PADDING_DP).dp,
                                end = (insetEndDp + PlayerModeStyle.SIDE_PADDING_DP).dp,
                                top = contentTopPaddingDp.dp,
                                bottom = contentBottomPaddingDp.dp
                            )
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                        // ② 最上部1行ヘッダー（閉じる＋時刻 ／ 充電）
                        PlayerHeaderRow(
                            timeText = timeText,
                            battery = battery,
                            colors = colors,
                            dim = dim,
                            onClose = onClose
                        )

                        Spacer(modifier = Modifier.height(PlayerModeStyle.PORTRAIT_HEADER_GAP_DP.dp))

                        // v2.1.19: [曲|歌詞] ピルを削除。ヘッダーとタブの中身のあいだの余白だけを残す。
                        Spacer(modifier = Modifier.height(PlayerModeStyle.PORTRAIT_CONTENT_GAP_DP.dp))

                        // v2.1.15: 通知エリアの高さは通知があるときだけ確保する（タイミング調整の
                        //   開閉では高さを変えないので、開閉でジャケットや操作バーが動かない）。
                        // v1.9.8: 通知が無いときは詰める。
                        val notificationReserved = hasNotifications

                        // v2.3.17: 複数行の歌詞エリアの高さは歌詞の大きさ設定（%）に連動する。
                        // v2.3.18: 実際のタブの高さ（通知スロットを除いた残り）から、ジャケットと歌詞上限を
                        //   同時に配分する（小画面・システム文字拡大でも溢れない）。
                        val portraitLyricsStyle = settings.portraitJacketLyricsDisplay

                        // ④ タブの中身（残りの高さ）
                        BoxWithConstraints(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            val contentHeightDp = maxHeight.value
                            val portraitLayout = PlayerModeStyle.portraitJacketLayout(
                                contentWidthDp = portraitWidthDp - PlayerModeStyle.SIDE_PADDING_DP * 2f,
                                availableHeightDp = contentHeightDp,
                                lyricsStyle = portraitLyricsStyle,
                                lyricsFontScalePercent = settings.playerLyricsScalePercent,
                                systemFontScale = density.fontScale
                            )
                            val portraitArtSizeDp = portraitLayout.artSizeDp
                            AnimatedContent(
                                targetState = tab,
                                transitionSpec = { playerTabTransitionSpec(targetState) },
                                label = "playerTab"
                            ) { shown ->
                                val shared = PlayerSharedTransition(sharedScope, this)
                                when (shown) {
                                    PlayerTab.SONG -> PlayerSongTab(
                                        media = media,
                                        lyrics = lyrics,
                                        lyricsPositionMs = positionMs,
                                        timingOffsetMs = timingOffsetMs,
                                        artFilter = artFilter,
                                        visualizer = visualizer,
                                        showVisualizer = settings.showAudioVisualizer,
                                        showInterludeDots = settings.showInterludeDots,
                                        artSizeDp = portraitArtSizeDp,
                                        colors = colors,
                                        baseAlpha = dim,
                                        adjustActive = adjustOpen || timingSaved,
                                        hapticsEnabled = settings.hapticEnabled,
                                        hapticStrength = settings.hapticStrength,
                                        onOpenLyrics = { tab = PlayerTab.LYRICS },
                                        onPreviousTrack = onPreviousTrack,
                                        onTogglePlayPause = onTogglePlayPause,
                                        onNextTrack = onNextTrack,
                                        onSeekTo = onSeekTo,
                                        onToggleAdjust = { adjustOpen = !adjustOpen },
                                        dragFade = artDrag,
                                        shared = shared,
                                        sharedBoundsTransform = tabBoundsTransform,
                                        jacketFlight = jacketFlight,
                                        artAlpha = artAlpha,
                                        onAttributionClick = { onAttributionClick(lyrics.provider) },
                                        // v2.3.15: 縦画面のジャケット拡大中の歌詞表示スタイル（設定で 1行⇄複数行）と、
                                        //   複数行のときに歌詞タブと計測結果を持ち回るキャッシュ。
                                        //   文字サイズの倍率も歌詞タブと同じ設定を使う。
                                        jacketLyricsDisplay = portraitLyricsStyle,
                                        metricsCache = lyricMetricsCache,
                                        lyricsFontScalePercent = settings.playerLyricsScalePercent,
                                        // v2.3.18: 配分した複数行歌詞エリアの高さ上限（小画面では縮む）。
                                        lyricsAreaMaxHeightDp = portraitLayout.lyricsMaxHeightDp
                                    )

                                    PlayerTab.LYRICS -> PlayerLyricsTab(
                                        media = media,
                                        lyrics = lyrics,
                                        timingOffsetMs = timingOffsetMs,
                                        artFilter = artFilter,
                                        colors = colors,
                                        baseAlpha = dim,
                                        showInterludeDots = settings.showInterludeDots,
                                        adjustActive = adjustOpen || timingSaved,
                                        hapticsEnabled = settings.hapticEnabled,
                                        hapticStrength = settings.hapticStrength,
                                        onSeekTo = onSeekTo,
                                        onPreviousTrack = onPreviousTrack,
                                        onTogglePlayPause = onTogglePlayPause,
                                        onNextTrack = onNextTrack,
                                        onToggleAdjust = { adjustOpen = !adjustOpen },
                                        onBackToSong = { tab = PlayerTab.SONG },
                                        shared = shared,
                                        sharedBoundsTransform = tabBoundsTransform,
                                        jacketFlight = jacketFlight,
                                        artAlpha = artAlpha,
                                        fontScalePercent = settings.playerLyricsScalePercent,
                                        onAttributionClick = { onAttributionClick(lyrics.provider) },
                                        metricsCache = lyricMetricsCache
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(PlayerModeStyle.NOTIFICATION_TOP_GAP_DP.dp))

                        // ⑥ 通知（1件だけ収まる高さ）
                        // v2.1.15: タイミング調整は通知スロットに閉じ込めず、操作バーのレイヤーの
                        //   上に重ねるようになった（この Box の外・下の上層）。開閉しても高さは変わらない。
                        // v1.9.8: 通知が無いときは高さ0にして、空いた高さをジャケットに回す
                        //   （横画面の左ペインと同じ。通知が来たら滑らかに伸びてジャケットが縮む）。
                        PlayerReservedNotificationSlot(
                            reserved = notificationReserved,
                            content = notificationSlot,
                            onNaturalHeightChanged = { notificationSlotNaturalHeightPx = it }
                        )
                        } // Column(縦画面)

                        // v2.1.15: 歌詞タイミング調整カードは操作バーのレイヤーの上（下端付近）に重ねる。
                        //   パネル上のタッチは背後の操作バーへ抜けない（上層の Surface が受け止める）。
                        if (onTimingChange != null) {
                            PlayerTimingPanel(
                                visible = adjustOpen,
                                offsetMs = timingOffsetMs,
                                commonOffsetMs = settings.lyricsTimingOffsetMs,
                                saved = timingSaved,
                                colors = colors,
                                baseAlpha = dim,
                                onTimingChange = onTimingChange,
                                onReset = onTimingReset,
                                onClose = { adjustOpen = false },
                                // v2.4.0: 通知スロットとその上のすき間（NOTIFICATION_TOP_GAP_DP）
                                //   のぶん持ち上げて、操作バーに重なる位置に置く。
                                bottomPadding = PlayerModeStyle.NOTIFICATION_TOP_GAP_DP.dp +
                                    timingPanelBottomInsetDp
                            )
                        }
                    }
                }
            }
        }
    }
    }
}

/** ヘッダー1行（閉じる＋時刻／充電）。v1.7.2 で M3E のトーンに。 */
@Composable
internal fun PlayerHeaderRow(
    timeText: String,
    battery: BatteryState,
    colors: PlayerM3Colors,
    dim: Float,
    onClose: () -> Unit
) {
    val batteryLine = PlayerHeaderInfo.batteryLine(
        levelPercent = battery.levelPercent,
        isCharging = battery.isCharging,
        isFull = battery.isFull,
        isBypassPower = battery.isBypassPower,
        isOnBattery = battery.isOnBattery,
        minutes = when {
            battery.isCharging -> battery.minutesTo100
            battery.isOnBattery -> battery.minutesTo0
            else -> null
        }
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(PlayerModeStyle.HEADER_HEIGHT_DP.dp)
            .testTag("playerHeader"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            onClick = onClose,
            shape = CircleShape,
            color = colors.surfaceContainerHigh,
            modifier = Modifier.size(PlayerModeStyle.CLOSE_BUTTON_SIZE_DP.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = AppIcons.ChevronDown,
                    contentDescription = "閉じる",
                    tint = colors.onSurface,
                    modifier = Modifier.size(PlayerModeStyle.CLOSE_ICON_SIZE_DP.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(CcSpace.M))
        Text(
            text = timeText,
            color = colors.onSurface,
            fontSize = CcType.ClockHeader.sp,
            fontWeight = FontWeight.SemiBold,
            style = TextStyle(fontFeatureSettings = "tnum", letterSpacing = (-0.4).sp),
            maxLines = 1
        )
        Spacer(modifier = Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = AppIcons.Bolt,
                contentDescription = null,
                tint = colors.onSurface.copy(alpha = colors.onSurface.alpha * 0.92f),
                modifier = Modifier.size(CcSpace.L)
            )
            Spacer(modifier = Modifier.width(CcSpace.XS))
            Text(
                text = batteryLine,
                color = colors.onSurfaceVariant,
                fontSize = CcType.Label.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
                style = TextStyle(fontFeatureSettings = "tnum")
            )
        }
    }
}
