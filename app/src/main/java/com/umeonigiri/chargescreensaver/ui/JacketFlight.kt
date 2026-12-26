package com.umeonigiri.chargescreensaver.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp as lerpColor
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/**
 * 通常画面 ⇄ 音楽プレーヤーモードのあいだで、**1組の部品**を滑らかに移動・拡大縮小する
 * 自前のアニメーション（v1.9.6 でジャケット、v1.9.7 で曲名/歌手名と操作バーへ拡張）。
 *
 * 依頼：「通常画面とプレーヤーモードの間でジャケットが移動するアニメーションを、
 * 2重に表示されず、1枚のまま滑らかに移動・拡大縮小する形で作ってほしい」（v1.9.6）、
 * 「曲名・歌手名・操作バーの1枚移動も、縦横どちらの向きでも同じように」（v1.9.7）。
 *
 * Compose の `sharedBounds`（Shared Element Transition）は、移動のあいだ
 * 「元の場所のコピー」と「次の場所のコピー」の **2枚を同時に描く**。大きさの違うジャケットや
 * 文字が2重に重なって見えるため（v1.9.4・v1.9.5 の実機の動画で確認）、開閉では使わない。
 *
 * 代わりに、
 *  1. 通常画面側・プレーヤー側それぞれの部品（[FlightPart]）の位置（ウィンドウ座標の [Rect]）を
 *     `onGloballyPositioned` で記録し（[JacketFlightState]）
 *  2. 遷移のあいだは **両側の実物の部品を alpha = 0** にして（場所はそのまま確保）
 *  3. 最前面の層に置いた **1組の部品**（[JacketFlightOverlay]）だけを、開始の矩形から
 *     到着の矩形へ補間して描く
 * という作りにする。移動が終わった時点でオーバーレイを外し、到着側の部品を alpha = 1 に戻す。
 * 到着側がまだ計測できていないときは、画面外へ飛ばさず **フェードにフォールバック** する。
 *
 * v1.9.7 では、曲名・歌手名は「位置・大きさ・文字の大きさ」を補間し（毎フレーム組み直すので
 * 拡大しても文字がぼやけない）、操作バーの共通の3ボタン（前へ・再生/一時停止・次へ）は
 * それぞれの丸の位置と大きさを補間して運ぶ。プレーヤー側だけにある部品
 * （シークバー・-10秒・設定ボタン）は、これまでどおり画面のフェードで出し入れする。
 */

/** 部品のどちら側か（通常画面／プレーヤーモード）。 */
internal enum class JacketSiteRole { CLOCK, PLAYER }

/**
 * 開閉のあいだ一緒に運ぶ部品（v1.9.7）。
 *
 * 通常画面とプレーヤーで **同じ役割** を持つものだけを運ぶ。増やすときは
 * [JacketFlightOverlay] の描き方を足す。
 */
internal enum class FlightPart {
    /** アルバムジャケット（v1.9.6）。 */
    ART,

    /** 曲名・歌手名（v1.9.7）。 */
    INFO,

    /** 前の曲。 */
    PREV,

    /** 再生／一時停止。 */
    PLAY,

    /** 次の曲。 */
    NEXT;

    companion object {
        /** ジャケット以外に一緒に運べる部品（計測が両側にそろったときだけ運ぶ）。 */
        val OPTIONAL = listOf(INFO, PREV, PLAY, NEXT)
    }
}

/**
 * 画面上の部品1つ分の位置（ウィンドウ座標・px）。
 *
 * @param rect 実際に描かれている矩形（再生中の拡大率なども掛けたもの）
 * @param cornerRatio 角丸の半径を辺の長さで割った比。移動中は大きさに比例して角丸も変わる。
 */
internal data class JacketSite(
    val rect: Rect,
    val cornerRatio: Float
) {
    val isValid: Boolean get() = rect.width > 0f && rect.height > 0f
}

/** 部品の1枚移動の決まりごと。 */
internal object JacketFlightSpec {
    /**
     * 移動にかける時間（ms・0.75倍速にする前の値）。
     *
     * 依頼の「320〜380ms 程度」に合わせ、開閉のフェード（90+240ms）より少しだけ長くして、
     * ジャケットが着地してから周りが落ち着くようにする。
     */
    const val FLY_MS = 360

    /** 到着側のジャケットが計測できるまで待つフレーム数（約60fpsで 8 フレーム ≒ 130ms）。 */
    const val WAIT_FRAMES = 8

    /** 記録した角丸の比として受け付ける範囲（異常値で丸くなりすぎないように）。 */
    val CORNER_RATIO_RANGE = 0f..0.35f

    /** 画面の端からこの px までは「はみ出していない」とみなす（1px の丸め誤差ぶん）。 */
    const val EDGE_TOLERANCE_PX = 2f
}

/**
 * 2つの位置のあいだを補間する計算（端末なしで確かめられる純粋な計算）。
 */
internal object JacketFlightMotion {

    /** [t]（0..1）の位置の矩形。0 で [from]、1 で [to]。 */
    fun lerpRect(from: Rect, to: Rect, t: Float): Rect {
        val f = t.coerceIn(0f, 1f)
        return Rect(
            left = lerp(from.left, to.left, f),
            top = lerp(from.top, to.top, f),
            right = lerp(from.right, to.right, f),
            bottom = lerp(from.bottom, to.bottom, f)
        )
    }

    /** 移動中の角丸（px）。開始と到着の比を混ぜて、いまの辺の長さに掛ける。 */
    fun cornerRadiusPx(fromRatio: Float, toRatio: Float, t: Float, width: Float): Float {
        val ratio = lerp(
            fromRatio.coerceIn(JacketFlightSpec.CORNER_RATIO_RANGE),
            toRatio.coerceIn(JacketFlightSpec.CORNER_RATIO_RANGE),
            t.coerceIn(0f, 1f)
        )
        return (ratio * width).coerceAtLeast(0f)
    }

    /** 中心を動かさずに [scale] 倍した矩形（プレーヤーの再生中／一時停止の拡大率を掛ける）。 */
    fun scaleAboutCenter(rect: Rect, scale: Float): Rect {
        if (scale == 1f) return rect
        val cx = rect.center.x
        val cy = rect.center.y
        val halfW = rect.width / 2f * scale
        val halfH = rect.height / 2f * scale
        return Rect(cx - halfW, cy - halfH, cx + halfW, cy + halfH)
    }

    /**
     * ジャケットを切り取る範囲（`ContentScale.Crop` と同じ中央切り取り）。
     *
     * @param imageWidth 元画像の幅（px）
     * @param imageHeight 元画像の高さ（px）
     * @param dstAspect 描く矩形の 幅÷高さ
     */
    fun centerCrop(imageWidth: Int, imageHeight: Int, dstAspect: Float): Rect {
        if (imageWidth <= 0 || imageHeight <= 0 || dstAspect <= 0f) {
            return Rect(0f, 0f, imageWidth.toFloat().coerceAtLeast(0f), imageHeight.toFloat().coerceAtLeast(0f))
        }
        val imageAspect = imageWidth.toFloat() / imageHeight.toFloat()
        return if (imageAspect > dstAspect) {
            val width = imageHeight * dstAspect
            val left = (imageWidth - width) / 2f
            Rect(left, 0f, left + width, imageHeight.toFloat())
        } else {
            val height = imageWidth / dstAspect
            val top = (imageHeight - height) / 2f
            Rect(0f, top, imageWidth.toFloat(), top + height)
        }
    }

    /**
     * 移動中のジャケットが画面の中に収まっているか（画面外へ飛ばないことの確認）。
     *
     * 画面の端にぴったり接するのは許し、[JacketFlightSpec.EDGE_TOLERANCE_PX] を超えて
     * はみ出したときだけ false を返す。
     */
    fun isInsideScreen(rect: Rect, screenWidth: Float, screenHeight: Float): Boolean {
        val tol = JacketFlightSpec.EDGE_TOLERANCE_PX
        if (rect.width <= 0f || rect.height <= 0f) return true
        return rect.left >= -tol &&
            rect.top >= -tol &&
            rect.right <= screenWidth + tol &&
            rect.bottom <= screenHeight + tol
    }

    private fun lerp(start: Float, stop: Float, fraction: Float): Float =
        start + (stop - start) * fraction
}

/**
 * 通常画面側・プレーヤー側の部品の位置を持ち、開閉の1枚移動を動かす状態（v1.9.6・v1.9.7）。
 *
 * 位置は `onGloballyPositioned` で毎回記録する（値が変わらなければ何も起きない）。
 * 部品が画面から消えたら [unregister] で場所を忘れるので、次に開くときは
 * 「新しく置かれた到着側」を待ってから動かせる。
 */
internal class JacketFlightState {

    private val partCount = FlightPart.entries.size
    private val clockSites = arrayOfNulls<JacketSite>(partCount)
    private val playerSites = arrayOfNulls<JacketSite>(partCount)

    // 移動中の出どころ・到着先は、**開始した時点の位置を控えておく**（v1.9.6 から）。
    //   出どころ側の画面はフェードで先に消えるので、そのまま [clockSites] を読むと
    //   移動の途中で位置が消えて、部品が画面から落ちてしまう。
    private val fromSites = arrayOfNulls<JacketSite>(partCount)
    private val toSites = arrayOfNulls<JacketSite>(partCount)

    /** プレーヤー側の色（移動中の文字・ボタンの色を、到着側の色へ寄せるために使う）。 */
    var playerColors: PlayerM3Colors? by mutableStateOf(null)

    /** オーバーレイの1組を描いているか。 */
    var flying: Boolean by mutableStateOf(false)
        private set

    /** いま一緒に運んでいる部品（[flying] のあいだだけ中身がある）。 */
    var parts: Set<FlightPart> by mutableStateOf(emptySet())
        private set

    /** 移動の出どころ・到着先（移動中は到着側の計測で [to] を更新する）。 */
    var source: JacketSiteRole = JacketSiteRole.CLOCK
        private set
    var destination: JacketSiteRole = JacketSiteRole.PLAYER
        private set

    /** オーバーレイの層のウィンドウ座標（記録した位置をこの層の座標へ直す）。 */
    var layerOrigin: Offset by mutableStateOf(Offset.Zero)

    /** 0 → 1 の移動の進み具合（描画のときだけ読む）。 */
    val progress = Animatable(1f, 0f)

    private var primed = false
    private val registrations = Array(JacketSiteRole.entries.size) { IntArray(partCount) }

    /** 画面が最初に組み上がったときの `playerModeVisible = false` では動かさない。 */
    fun shouldAnimateFirstChange(): Boolean {
        if (primed) return true
        primed = true
        return false
    }

    private fun sitesOf(role: JacketSiteRole): Array<JacketSite?> = when (role) {
        JacketSiteRole.CLOCK -> clockSites
        JacketSiteRole.PLAYER -> playerSites
    }

    fun siteOf(role: JacketSiteRole, part: FlightPart = FlightPart.ART): JacketSite? =
        sitesOf(role)[part.ordinal]

    /** 移動を始めた側の位置（[flying] のあいだだけ）。 */
    fun from(part: FlightPart = FlightPart.ART): JacketSite? = fromSites[part.ordinal]

    /** 到着側の位置（[flying] のあいだだけ。計測が動けばついてくる）。 */
    fun to(part: FlightPart = FlightPart.ART): JacketSite? = toSites[part.ordinal]

    /**
     * 部品が置かれた／動いた。
     *
     * 移動中もここへ書き続けるので、到着側のレイアウトが動けば移動先もついてくる
     * （描画のたびに読み直すので、記録そのものは状態として持たない）。
     */
    fun record(role: JacketSiteRole, site: JacketSite, part: FlightPart = FlightPart.ART) {
        if (!site.isValid) return
        sitesOf(role)[part.ordinal] = site
        // 移動中に到着側が置き直されたら、移動先もその位置へ。
        if (flying && role == destination && part in parts) {
            toSites[part.ordinal] = site
        }
    }

    /** 部品が置かれた（同じ部品が複数あるときは数える）。 */
    fun register(role: JacketSiteRole, part: FlightPart = FlightPart.ART) {
        registrations[role.ordinal][part.ordinal]++
    }

    /** 部品が画面から消えた（同じ部品の最後の1つが消えたときだけ忘れる）。 */
    fun unregister(role: JacketSiteRole, part: FlightPart = FlightPart.ART) {
        val counts = registrations[role.ordinal]
        counts[part.ordinal] = (counts[part.ordinal] - 1).coerceAtLeast(0)
        if (counts[part.ordinal] == 0) {
            sitesOf(role)[part.ordinal] = null
        }
    }

    /** 移動のあいだ、この部品の実物を隠すか（オーバーレイの1組が代わりに描く）。 */
    fun isHidden(part: FlightPart): Boolean = flying && part in parts

    /** 1組の移動を始める。[parts] は両側の計測がそろった部品だけ。 */
    fun begin(source: JacketSiteRole, destination: JacketSiteRole, parts: Set<FlightPart>) {
        this.source = source
        this.destination = destination
        this.parts = parts
        for (part in FlightPart.entries) {
            val index = part.ordinal
            fromSites[index] = if (part in parts) siteOf(source, part) else null
            toSites[index] = if (part in parts) siteOf(destination, part) else null
        }
        flying = parts.isNotEmpty() && fromSites[FlightPart.ART.ordinal] != null
        if (!flying) this.parts = emptySet()
    }

    /** 1枚移動の進み具合を進める（0 → 1）。 */
    suspend fun animateToEnd() {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = JacketFlightSpec.FLY_MS.motionMillis(),
                easing = FastOutSlowInEasing
            )
        )
    }

    /** 移動を終える（オーバーレイを外し、実物の部品をまた見せる）。 */
    fun finish() {
        flying = false
        parts = emptySet()
        fromSites.fill(null)
        toSites.fill(null)
    }

}

/**
 * 部品の位置を [JacketFlightState] へ記録する Modifier。
 *
 * @param scale 実際に描かれている拡大率（プレーヤーは一時停止中に 0.94 倍で描かれる）
 * @param cornerRatio この部品の角丸の比（`角丸dp ÷ 一辺dp`）
 */
internal fun Modifier.jacketFlightSite(
    flight: JacketFlightState?,
    role: JacketSiteRole,
    part: FlightPart = FlightPart.ART,
    cornerRatio: Float = 0f,
    scale: Float = 1f
): Modifier {
    if (flight == null) return this
    return this.onGloballyPositioned { coordinates ->
        val bounds = coordinates.boundsInWindow()
        flight.record(
            role = role,
            part = part,
            site = JacketSite(
                rect = JacketFlightMotion.scaleAboutCenter(bounds, scale),
                cornerRatio = cornerRatio
            )
        )
    }
}

/**
 * 部品が置かれているあいだ [JacketFlightState] に登録し、消えたら外す。
 *
 * これを忘れると、閉じたプレーヤーの古い位置が残り、次に開くときに違う場所へ飛ぶ。
 */
@Composable
internal fun JacketSiteLifecycle(
    flight: JacketFlightState?,
    role: JacketSiteRole,
    part: FlightPart = FlightPart.ART
) {
    if (flight != null) {
        DisposableEffect(flight, role, part) {
            flight.register(role, part)
            onDispose { flight.unregister(role, part) }
        }
    }
}

/** 移動中の部品を描くときに使う、通常画面側とプレーヤー側の色。 */
internal data class FlightOverlayStyle(
    /** 通常画面の曲名・歌手名の色。 */
    val clockTitle: Color,
    val clockArtist: Color,
    /** 通常画面の操作バーの記号の色。 */
    val clockIcon: Color,
    val clockPlayContainer: Color,
    val clockPlayIcon: Color,
    /**
     * 前へ／次への丸の地色（v1.9.8、v1.9.9 で両画面共通に）。
     *
     * v1.9.9: 通常画面とプレーヤーのボタンの色を1組にしたので、移動中もこの色のまま
     * （色が移り変わると「途中だけ違う色」に見える）。
     */
    val sideContainer: Color = Color.Transparent
)

/**
 * 移動中の **1組だけの部品** を描く層（v1.9.6・v1.9.7）。
 *
 * 開始の矩形から到着の矩形へ、[JacketFlightState.progress] に合わせて位置・大きさを補間して描く。
 * 進み具合は描画のときにだけ読むので、毎フレームの組み直しは起きない
 * （曲名・歌手名の文字だけは、大きさに合わせて組み直す＝拡大してもぼやけない）。
 */
@Composable
internal fun JacketFlightOverlay(
    flight: JacketFlightState,
    image: ImageBitmap?,
    colorFilter: ColorFilter?,
    title: String,
    artist: String,
    isPlaying: Boolean,
    style: FlightOverlayStyle,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val measurer: TextMeasurer = rememberTextMeasurer()
    val prevPainter = rememberVectorPainter(AppIcons.SkipPrevious)
    val nextPainter = rememberVectorPainter(AppIcons.SkipNext)
    val playPainter = rememberVectorPainter(AppIcons.PlayArrow)
    val pausePainter = rememberVectorPainter(AppIcons.Pause)
    // v2.3.9: 移動中のジャケットを切り取る角丸パスを使い回す（毎フレーム Path を作らない）。
    val flightArtPath = remember { Path() }
    val playerColors = flight.playerColors

    // v1.9.11: 移動の向き（出どころが通常画面なら開く向き）。
    //   v1.9.10 までは、移動中の見た目を「通常画面 → プレーヤー」の向きで固定していたため、
    //   **戻る向きでは始まり側と到着側が見た目ごと入れ替わっていた**。とくに曲名は、
    //   出発（プレーヤー）で 16sp・到着（通常画面）で 26sp になり、実物へ戻す瞬間に
    //   26sp → 16sp と急に縮んでいた（＝依頼の「音楽プレーヤーから通常画面に戻る時、
    //   文字の大きさが急に変わってる」）。ボタンの記号の大きさ・再生ボタンの角丸・
    //   色の移り変わりも同じように逆になっていた。
    //   以後は向きを見て、始まり側（出どころ）と到着側の見た目を選ぶ（[PlayerInfoMotion.sides]）。
    val sourceIsClock = flight.source == JacketSiteRole.CLOCK

    // プレーヤー側の色。まだ分からないときは通常画面の色のまま（＝色は動かない）。
    val playerTitleColor = playerColors?.onSurface ?: style.clockTitle
    val playerArtistColor = playerColors?.onSurfaceVariant ?: style.clockArtist
    val playerIconColor = playerColors?.onSurface ?: style.clockIcon
    // v1.9.9: 前へ／次への丸は両画面で同じ色なので、移動中も色を変えない。
    val skipContainer = style.sideContainer
    val playerPlayContainerColor = playerColors?.primary ?: style.clockPlayContainer
    val playerPlayIconColor = playerColors?.onPrimary ?: style.clockPlayIcon

    // 移動の始まり側・到着側の見た目（v1.9.11。向きで入れ替わる）。
    val titleColors = PlayerInfoMotion.sides(sourceIsClock, style.clockTitle, playerTitleColor)
    val artistColors = PlayerInfoMotion.sides(sourceIsClock, style.clockArtist, playerArtistColor)
    val skipIconColors = PlayerInfoMotion.sides(sourceIsClock, style.clockIcon, playerIconColor)
    val playContainerColors = PlayerInfoMotion.sides(
        sourceIsClock,
        style.clockPlayContainer,
        playerPlayContainerColor
    )
    val playIconColors = PlayerInfoMotion.sides(sourceIsClock, style.clockPlayIcon, playerPlayIconColor)
    val skipIconFractions = PlayerInfoMotion.sides(
        sourceIsClock,
        MediaBandStyle.PREV_ICON_FRACTION,
        PlayerModeStyle.SKIP_ICON_FRACTION
    )
    val playIconFractions = PlayerInfoMotion.sides(
        sourceIsClock,
        MediaBandStyle.PLAY_ICON_FRACTION,
        PlayerModeStyle.PLAY_ICON_FRACTION
    )
    // v1.9.8: 通常画面も再生中は角が立ち（小さなボタン用の角丸）、プレーヤーの角丸四角へつながる。
    //   一時停止中はどちらも円。
    val playCornerFractions = PlayerInfoMotion.sides(
        sourceIsClock,
        PlayerM3.playCornerDp(
            isPlaying = isPlaying,
            sizeDp = MediaBandStyle.PLAY_BUTTON_SIZE_DP,
            cornerWhenPlayingDp = PlayerM3.SMALL_PLAY_CORNER_DP
        ) / MediaBandStyle.PLAY_BUTTON_SIZE_DP,
        PlayerM3.playCornerDp(
            isPlaying = isPlaying,
            sizeDp = PlayerModeStyle.PLAY_BUTTON_DP
        ) / PlayerModeStyle.PLAY_BUTTON_DP
    )
    val titleSizes = PlayerInfoMotion.sides(
        sourceIsClock,
        MediaBandStyle.TITLE_FONT_SIZE_SP,
        PlayerModeStyle.TITLE_FONT_SIZE_SP
    )
    val artistSizes = PlayerInfoMotion.sides(
        sourceIsClock,
        MediaBandStyle.ARTIST_FONT_SIZE_SP,
        PlayerModeStyle.ARTIST_FONT_SIZE_SP
    )

    // v1.9.10: 移動中の文字は、**実物の Text と同じ組式**（テーマの LocalTextStyle を
    //   マージし、太さも実物どおり）で組む。v1.9.9 までは素の TextStyle で組んでいたため
    //   行の高さが実物と違い、歌手名が到着時に約6px下へ飛んでいた。
    val baseTextStyle = LocalTextStyle.current

    // v1.9.9: 移動中に使う文字の組み方は、**始まりと到着の2通りだけ** を先に組んでおく
    //   （毎フレーム組み直すと、折り返しと幅が変わるたびに組み立てが走ってガクつく）。
    //   幅は両端のうち広い方で固定するので、移動中に切れ方が変わらない。
    val infoWidthPx = remember(flight.flying, title, artist) {
        val from = flight.from(FlightPart.INFO)?.rect?.width ?: 0f
        val to = flight.to(FlightPart.INFO)?.rect?.width ?: 0f
        maxOf(from, to).toInt().coerceAtLeast(1)
    }
    // v1.9.10: 太さは実物と同じにする（通常画面の曲名は SemiBold、プレーヤーの曲名は Bold、
    //   歌手名はどちらも Normal）。v1.9.9 の flightInfoLayout は `else` が Bold だったため、
    //   歌手名だけ移動中に太字になっていた。
    // 通常画面（16sp・SemiBold・字間なし）とプレーヤー（26sp・Bold・字間 -0.4sp）の2通り。
    val clockTitleLayout = remember(title, infoWidthPx, baseTextStyle) {
        flightInfoLayout(
            measurer = measurer,
            text = title,
            sizeSp = MediaBandStyle.TITLE_FONT_SIZE_SP,
            weight = FontWeight.SemiBold,
            letterSpacingSp = null,
            widthPx = infoWidthPx,
            base = baseTextStyle
        )
    }
    val playerTitleLayout = remember(title, infoWidthPx, baseTextStyle) {
        flightInfoLayout(
            measurer = measurer,
            text = title,
            sizeSp = PlayerModeStyle.TITLE_FONT_SIZE_SP,
            weight = FontWeight.Bold,
            letterSpacingSp = PlayerInfoMotion.LETTER_SPACING_SP,
            widthPx = infoWidthPx,
            base = baseTextStyle
        )
    }
    val clockArtistLayout = remember(artist, infoWidthPx, baseTextStyle) {
        if (artist.isBlank()) {
            null
        } else {
            flightInfoLayout(
                measurer = measurer,
                text = artist,
                sizeSp = MediaBandStyle.ARTIST_FONT_SIZE_SP,
                weight = FontWeight.Normal,
                letterSpacingSp = null,
                widthPx = infoWidthPx,
                base = baseTextStyle
            )
        }
    }
    val playerArtistLayout = remember(artist, infoWidthPx, baseTextStyle) {
        if (artist.isBlank()) {
            null
        } else {
            flightInfoLayout(
                measurer = measurer,
                text = artist,
                sizeSp = PlayerModeStyle.ARTIST_FONT_SIZE_SP,
                weight = FontWeight.Normal,
                letterSpacingSp = null,
                widthPx = infoWidthPx,
                base = baseTextStyle
            )
        }
    }
    // 移動の向きに合わせて、どちらを始まり側にするかを選ぶ（v1.9.11）。
    val titleLayouts = PlayerInfoMotion.sides(sourceIsClock, clockTitleLayout, playerTitleLayout)
    val artistLayouts = PlayerInfoMotion.sides(sourceIsClock, clockArtistLayout, playerArtistLayout)

    Box(
        modifier = modifier.onGloballyPositioned {
            // 記録した部品の位置（ウィンドウ座標）を、この層の座標へ直すために覚える。
            flight.layerOrigin = it.boundsInWindow().topLeft
        }
    ) {
        if (flight.flying) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(JacketFlightTags.OVERLAY)
            ) {
                // 進み具合は [JacketFlightState.animateToEnd] がすでに緩急をつけているので、
                //   ここではそのまま使う（二重にかけると動きが鈍くなる）。
                val t = flight.progress.value.coerceIn(0f, 1f)
                val origin = flight.layerOrigin

                /** 部品 [part] の、いま描くべき矩形（この層の座標）。 */
                fun rectOf(part: FlightPart): Rect? {
                    if (part !in flight.parts) return null
                    val from = flight.from(part) ?: return null
                    val to = flight.to(part) ?: return null
                    val rect = JacketFlightMotion.lerpRect(from.rect, to.rect, t)
                        .translate(-origin.x, -origin.y)
                    return if (rect.width <= 0f || rect.height <= 0f) null else rect
                }

                rectOf(FlightPart.ART)?.let { rect ->
                    if (image != null) {
                        drawFlightArt(flight, image, colorFilter, rect, t, flightArtPath)
                    }
                }

                rectOf(FlightPart.INFO)?.let { rect ->
                    drawFlightInfo(
                        sourceTitle = titleLayouts.start,
                        destTitle = titleLayouts.end,
                        sourceArtist = artistLayouts.start,
                        destArtist = artistLayouts.end,
                        rect = rect,
                        t = t,
                        sourceTitleSp = titleSizes.start,
                        destTitleSp = titleSizes.end,
                        sourceArtistSp = artistSizes.start,
                        destArtistSp = artistSizes.end,
                        titleColor = lerpColor(titleColors.start, titleColors.end, t),
                        artistColor = lerpColor(artistColors.start, artistColors.end, t)
                    )
                }

                rectOf(FlightPart.PREV)?.let { rect ->
                    drawFlightButton(
                        painter = prevPainter,
                        rect = rect,
                        t = t,
                        containerStart = skipContainer,
                        containerEnd = skipContainer,
                        iconStart = skipIconColors.start,
                        iconEnd = skipIconColors.end,
                        iconFractionStart = skipIconFractions.start,
                        iconFractionEnd = skipIconFractions.end
                    )
                }

                rectOf(FlightPart.NEXT)?.let { rect ->
                    drawFlightButton(
                        painter = nextPainter,
                        rect = rect,
                        t = t,
                        containerStart = skipContainer,
                        containerEnd = skipContainer,
                        iconStart = skipIconColors.start,
                        iconEnd = skipIconColors.end,
                        iconFractionStart = skipIconFractions.start,
                        iconFractionEnd = skipIconFractions.end
                    )
                }

                rectOf(FlightPart.PLAY)?.let { rect ->
                    drawFlightButton(
                        painter = if (isPlaying) pausePainter else playPainter,
                        rect = rect,
                        t = t,
                        containerStart = playContainerColors.start,
                        containerEnd = playContainerColors.end,
                        iconStart = playIconColors.start,
                        iconEnd = playIconColors.end,
                        iconFractionStart = playIconFractions.start,
                        iconFractionEnd = playIconFractions.end,
                        startCornerFraction = playCornerFractions.start,
                        endCornerFraction = playCornerFractions.end
                    )
                }
            }
        }
    }
}

/**
 * 移動中に使う曲名・歌手名の組み方（v1.9.9）。
 *
 * 大きさはここで決めた1通りだけで組み、移動中は倍率で拡大縮小する（組み直さない）。
 * 曲名は通常画面が SemiBold・字間なし、プレーヤーが Bold・字間 -0.4sp。
 */
private fun flightInfoLayout(
    measurer: TextMeasurer,
    text: String,
    sizeSp: Float,
    weight: FontWeight,
    letterSpacingSp: Float?,
    widthPx: Int,
    base: TextStyle = TextStyle.Default
): TextLayoutResult = measurer.measure(
    text = AnnotatedString(text),
    // v1.9.10: 実物の Text と同じく、テーマの文字設定（行の高さ・字間など）をマージする。
    //   素の TextStyle で組むと行の高さや字間が実物と違い、到着時に文字が上下・左右に飛ぶ。
    style = base.merge(
        TextStyle(
            fontSize = sizeSp.sp,
            fontWeight = weight,
            letterSpacing = letterSpacingSp?.sp ?: base.letterSpacing
        )
    ),
    overflow = TextOverflow.Clip,
    softWrap = false,
    maxLines = 1,
    constraints = Constraints(maxWidth = widthPx.coerceAtLeast(1))
)

/** 移動中のジャケット1枚（v1.9.6）。 */
private fun DrawScope.drawFlightArt(
    flight: JacketFlightState,
    image: ImageBitmap,
    colorFilter: ColorFilter?,
    rect: Rect,
    t: Float,
    // v2.3.9: 角丸パスの使い回し（フレームごとに Path() を作らない）。
    path: Path = Path()
) {
    val from = flight.from(FlightPart.ART) ?: return
    val to = flight.to(FlightPart.ART) ?: return
    val corner = JacketFlightMotion.cornerRadiusPx(
        fromRatio = from.cornerRatio,
        toRatio = to.cornerRatio,
        t = t,
        width = rect.width
    )
    val source = JacketFlightMotion.centerCrop(
        imageWidth = image.width,
        imageHeight = image.height,
        dstAspect = rect.width / rect.height
    )
    path.reset()
    path.addRoundRect(RoundRect(rect, CornerRadius(corner)))
    clipPath(path) {
        drawImage(
            image = image,
            srcOffset = IntOffset(
                source.left.roundToInt(),
                source.top.roundToInt()
            ),
            srcSize = IntSize(
                source.width.roundToInt().coerceAtLeast(1),
                source.height.roundToInt().coerceAtLeast(1)
            ),
            dstOffset = IntOffset(
                rect.left.roundToInt(),
                rect.top.roundToInt()
            ),
            dstSize = IntSize(
                rect.width.roundToInt().coerceAtLeast(1),
                rect.height.roundToInt().coerceAtLeast(1)
            ),
            colorFilter = colorFilter
        )
    }
}

/**
 * 移動中の曲名・歌手名（v1.9.7 → v1.9.9 で「組み直さない」に、v1.9.10 で「つながる」に）。
 *
 * v1.9.7〜v1.9.8 は、文字の大きさを補間して **毎フレーム組み直していた**
 * （`TextMeasurer.measure` を1フレームに2回）。枠の幅も毎フレーム変わるので、
 * 組み直しのたびに文字の折り返し・幅が変わり、実機では移動がガクガクしていた
 * （依頼：「移行で文字の大きさが異なって、そのせいでアニメーションがガクガクしてる」）。
 *
 * v1.9.9 は、**始まりの大きさ・到着の大きさの2通りだけを先に組んでおき**、
 * 描くときはそのどちらかを [PlayerInfoMotion.plan] の倍率で拡大縮小するだけにした。
 * 組み直しは移動のあいだに起きない（＝毎フレームの再レイアウトが無い）。
 *
 * v1.9.10（実機の「到着時にガクッと飛ぶ／途中で切り替わる」を直した）:
 *  - 歌手名の位置は、計算した曲名の高さではなく **記録した塊（INFO）の矩形の下端** から
 *    歌手名の行の高さぶん上に置く。到着側の実物とぴたりと一致する。
 *  - 2通りの組み方の切り替え（t=0.5）では、位置と幅が常に「始まりと到着を結んだ値」に
 *    なるよう横を補正する（[PlayerInfoMotion.widthCorrection]）。倍率で合わせた大きさは
 *    同じでも、字間・太さの違いで幅が数px違うため、そのまま入れ替えると幅が飛んでいた。
 *
 * v1.9.11（実機の「音楽プレーヤーから通常画面に戻る時、文字の大きさが急に変わってる」を直した）:
 *  - 始まり側・到着側の見た目を、移動の向きで入れ替える（[PlayerInfoMotion.sides]）。
 *    ここまでは「通常画面が始まり」で固定していたため、戻る向きでは曲名が 16sp で出発し
 *    26sp で着地して、実物へ戻す瞬間に急に縮んでいた。
 */
private fun DrawScope.drawFlightInfo(
    sourceTitle: TextLayoutResult?,
    destTitle: TextLayoutResult?,
    sourceArtist: TextLayoutResult?,
    destArtist: TextLayoutResult?,
    rect: Rect,
    t: Float,
    sourceTitleSp: Float,
    destTitleSp: Float,
    sourceArtistSp: Float,
    destArtistSp: Float,
    titleColor: Color,
    artistColor: Color
) {
    val f = if (t.isFinite()) t.coerceIn(0f, 1f) else 0f
    val titleTopLeft = Offset(rect.left, rect.top)

    // 曲名: 近い方の組み方を、補間した大きさ・幅で描く（v1.9.10）。
    //    どちらを使うかと倍率は、**移動の向きにそろえた**始まり・到着の大きさで決める（v1.9.11）。
    val titlePlan = PlayerInfoMotion.plan(sourceTitleSp, destTitleSp, f)
    val titleBase = (if (titlePlan.useStart) sourceTitle else destTitle) ?: return
    val titleCorrection = PlayerInfoMotion.widthCorrection(
        baseWidthPx = titleBase.size.width.toFloat(),
        startWidthPx = (sourceTitle ?: titleBase).size.width.toFloat(),
        endWidthPx = (destTitle ?: titleBase).size.width.toFloat(),
        fontScale = titlePlan.scale,
        t = f
    )
    drawInfoLine(
        layout = titleBase,
        scaleX = titlePlan.scale * titleCorrection,
        scaleY = titlePlan.scale,
        color = titleColor,
        topLeft = titleTopLeft
    )

    // 歌手名: 位置は「記録した塊（INFO）の下端から、歌手名の行の高さぶん上」。
    //   実物の Column と同じ並びなので、到着側・出発側ともぴたりと重なる（v1.9.10）。
    val artistRowHeight = lerpFloat(
        (sourceArtist?.size?.height ?: 0).toFloat(),
        (destArtist?.size?.height ?: 0).toFloat(),
        f
    )
    val artistTop = rect.top + (rect.height - artistRowHeight)
    val artistTopLeft = Offset(rect.left, artistTop)
    val artistPlan = PlayerInfoMotion.plan(sourceArtistSp, destArtistSp, f)
    val artistBase = (if (artistPlan.useStart) sourceArtist else destArtist) ?: return
    val artistCorrection = PlayerInfoMotion.widthCorrection(
        baseWidthPx = artistBase.size.width.toFloat(),
        startWidthPx = (sourceArtist ?: artistBase).size.width.toFloat(),
        endWidthPx = (destArtist ?: artistBase).size.width.toFloat(),
        fontScale = artistPlan.scale,
        t = f
    )
    drawInfoLine(
        layout = artistBase,
        scaleX = artistPlan.scale * artistCorrection,
        scaleY = artistPlan.scale,
        color = artistColor,
        topLeft = artistTopLeft
    )
}

/**
 * 移動中の文字1本を、左上 [topLeft] を軸に [scaleX]×[scaleY] 倍で描く（v1.9.10）。
 *
 * 倍率は `graphicsLayer` ではなく描画の拡大（[withTransform] の `scale`）で掛ける。
 * 左上を軸にするので、位置はそのままで大きさだけが変わる。
 * 横と縦を別々に掛けるのは、組み方の切り替えで幅だけ補正するため。
 */
private fun DrawScope.drawInfoLine(
    layout: TextLayoutResult?,
    scaleX: Float,
    scaleY: Float,
    color: Color,
    topLeft: Offset
) {
    if (layout == null) return
    val sx = if (scaleX.isFinite() && scaleX > 0f) scaleX else 1f
    val sy = if (scaleY.isFinite() && scaleY > 0f) scaleY else 1f
    withTransform({ scale(sx, sy, pivot = topLeft) }) {
        drawText(
            textLayoutResult = layout,
            color = color,
            topLeft = topLeft
        )
    }
}

/**
 * 移動中の操作ボタン1つ（v1.9.7）。
 *
 * 前へ・次へは通常画面では地色なしのアイコンだけなので、地色を透明から
 * プレーヤーのトーンへ混ぜながら丸を出す（到着したとき、プレーヤーの丸と一致する）。
 * 再生ボタンは通常画面でも丸いので、円 → 角丸四角の形の変化も一緒に補間する。
 */
private fun DrawScope.drawFlightButton(
    painter: Painter,
    rect: Rect,
    t: Float,
    containerStart: Color,
    containerEnd: Color,
    iconStart: Color,
    iconEnd: Color,
    iconFractionStart: Float,
    iconFractionEnd: Float,
    startCornerFraction: Float = 0.5f,
    endCornerFraction: Float = 0.5f
) {
    val cornerFraction = lerpFloat(startCornerFraction, endCornerFraction, t)
    val container = lerpColor(containerStart, containerEnd, t)
    if (container.alpha > 0.004f) {
        val corner = (cornerFraction * rect.width).coerceIn(0f, rect.width / 2f)
        drawRoundRect(
            color = container,
            topLeft = Offset(rect.left, rect.top),
            size = Size(rect.width, rect.height),
            cornerRadius = CornerRadius(corner, corner)
        )
    }
    val iconFraction = lerpFloat(iconFractionStart, iconFractionEnd, t)
    val iconSize = (rect.width * iconFraction).coerceAtLeast(1f)
    val iconLeft = rect.left + (rect.width - iconSize) / 2f
    val iconTop = rect.top + (rect.height - iconSize) / 2f
    val tint = lerpColor(iconStart, iconEnd, t)
    translate(left = iconLeft, top = iconTop) {
        with(painter) {
            draw(size = Size(iconSize, iconSize), colorFilter = ColorFilter.tint(tint))
        }
    }
}

/** 曲名・歌手名の移動で使う決まりごと。 */
internal object PlayerInfoMotion {
    /** プレーヤー側の曲名の字間（sp・`PlayerSongInfo` と同じ）。 */
    const val LETTER_SPACING_SP = -0.4f

    /**
     * 移動の向きにそろえた、始まり側（出どころ）と到着側の値の組（v1.9.11）。
     *
     * @param start 移動を始める側（出どころ）の値
     * @param end 到着する側の値
     */
    data class Sides<T>(val start: T, val end: T)

    /**
     * 移動の向きに合わせて、始まり側・到着側の値を選ぶ（v1.9.11）。
     *
     * v1.9.10 までは「通常画面が始まり・プレーヤーが到着」で固定していたため、
     * 戻る向き（プレーヤー → 通常画面）では曲名の大きさが逆に補間され、
     * 16sp（通常画面）で出発して 26sp（プレーヤー）で着地していた。
     * 実物へ戻す瞬間に 26sp → 16sp と急に縮む（依頼：「文字の大きさが急に変わってる」）。
     *
     * @param sourceIsClock 移動の出どころが通常画面か（＝開く向き）
     * @param clock 通常画面側の値
     * @param player プレーヤー側の値
     */
    fun <T> sides(sourceIsClock: Boolean, clock: T, player: T): Sides<T> =
        if (sourceIsClock) Sides(start = clock, end = player) else Sides(start = player, end = clock)

    /**
     * 移動中に描く文字の組み方（v1.9.9）。
     *
     * @param useStart 始まり側（通常画面）の組み方を使うか（false なら到着側）
     * @param scale その組み方に掛ける倍率
     */
    data class TextPlan(val useStart: Boolean, val scale: Float) {
        /** 倍率を掛けたあとの文字の大きさ（sp）。 */
        fun effectiveSp(startSp: Float, endSp: Float): Float =
            (if (useStart) startSp else endSp) * scale
    }

    /**
     * 2通りの組み方に掛ける倍率（v1.9.10）。
     *
     * クロスフェードで両方の組み方を同時に描くため、それぞれの倍率が必要。
     * どちらも「いまの文字の大きさ」に揃うので、濃さを混ぜても大きさは変わらない。
     */
    data class ScalePlan(val start: Float, val end: Float) {}

    /** [t] のとき、始まり側・到着側の組み方それぞれに掛ける倍率。 */
    fun scales(startSp: Float, endSp: Float, t: Float): ScalePlan {
        val f = if (t.isFinite()) t.coerceIn(0f, 1f) else 0f
        val current = startSp + (endSp - startSp) * f
        return ScalePlan(
            start = if (startSp > 0f) current / startSp else 1f,
            end = if (endSp > 0f) current / endSp else 1f
        )
    }

    /**
     * 2通りの組み方の幅を、補間した幅にぴたりと合わせるための横の倍率（v1.9.10）。
     *
     * 移動中に使う組み方は t=0.5 で入れ替わる。倍率で大きさを合わせていても、字間・太さが
     * 違うぶん **幅が数px違う**（曲名で約2px）ので、そのまま入れ替えると文字の幅が飛ぶ。
     * そこで、どちらの組み方を使っているときも「始まりと到着の幅を [t] で結んだ値」に
     * なるように横だけ補正する。位置と幅が常に補間値と一致するので、切り替えで飛ばない。
     */
    fun widthCorrection(
        baseWidthPx: Float,
        startWidthPx: Float,
        endWidthPx: Float,
        fontScale: Float,
        t: Float
    ): Float {
        val f = if (t.isFinite()) t.coerceIn(0f, 1f) else 0f
        val uniform = if (fontScale.isFinite() && fontScale > 0f) fontScale else 1f
        val drawn = baseWidthPx * uniform
        val target = startWidthPx + (endWidthPx - startWidthPx) * f
        if (drawn <= 0f || target <= 0f) return 1f
        return target / drawn
    }

    /**
     * 進み [t] のときの、文字の組み方と倍率を決める。
     *
     * 始まりと到着の **2通りだけ** を組み、そのあいだは倍率だけで大きさを変える
     * （毎フレーム組み直すと、折り返しと幅が変わるたびに組み立てが走ってガクつく）。
     *
     * v1.9.11: どちらの組み方を使うかは **進み具合**（t=0.5）で決める。
     * v1.9.10 は「いまの大きさに近い方」で選んでいたため、戻る向き（26sp → 16sp）では
     * t=0 から到着側（16sp）の組み方を使うことになり、出発の瞬間に実物と行の高さが違う
     * 組み方で描かれて文字が上下に飛んでいた。進み具合で選べば、
     * 出発（t=0）は出どころの、到着（t=1）は到着先の組み方を倍率1でそのまま描くので、
     * どちらの向きでも実物とぴたりと重なる。
     *
     * @param startSp 移動を始める側（出どころ）の文字の大きさ
     * @param endSp 到着する側の文字の大きさ
     */
    fun plan(startSp: Float, endSp: Float, t: Float): TextPlan {
        val f = if (t.isFinite()) t.coerceIn(0f, 1f) else 0f
        val current = startSp + (endSp - startSp) * f
        return if (f <= 0.5f) {
            TextPlan(useStart = true, scale = if (startSp > 0f) current / startSp else 1f)
        } else {
            TextPlan(useStart = false, scale = if (endSp > 0f) current / endSp else 1f)
        }
    }
}

/** [a] から [b] へ [t] だけ寄せた値。 */
private fun lerpFloat(a: Float, b: Float, t: Float): Float {
    val f = if (t.isFinite()) t.coerceIn(0f, 1f) else 0f
    return a + (b - a) * f
}

/** テストから掴むためのタグ（移動中の部品は常に1組だけ）。 */
internal object JacketFlightTags {
    const val OVERLAY = "jacketFlightOverlay"
}

/**
 * 通常画面⇄プレーヤーモードの開閉で、部品の1組移動を走らせる（v1.9.6・v1.9.7）。
 *
 * ジャケットが両側で計測できていることを前提に、曲名・歌手名と操作バーの3ボタンは
 * 「両側に計測があるときだけ」一緒に運ぶ（無いときは、その部品はフェードに任せる）。
 *
 * @param open 開く向きか（true で通常画面 → プレーヤー）
 * @param awaitFrame 次のフレームまで待つ（テストでは差し替える）
 * @return 実際に移動を始めたら true。到着側のジャケットが計測できなければ false（＝フェードに任せる）。
 */
internal suspend fun runJacketFlight(
    flight: JacketFlightState,
    open: Boolean,
    awaitFrame: suspend () -> Unit = { androidx.compose.runtime.withFrameNanos { } }
): Boolean {
    val sourceRole = if (open) JacketSiteRole.CLOCK else JacketSiteRole.PLAYER
    val targetRole = if (open) JacketSiteRole.PLAYER else JacketSiteRole.CLOCK
    if (flight.siteOf(sourceRole, FlightPart.ART) == null) return false
    // 到着側は、切り替えた直後にはまだ計測できていない。数フレームだけ待つ。
    var waited = 0
    while (flight.siteOf(targetRole, FlightPart.ART) == null && waited < JacketFlightSpec.WAIT_FRAMES) {
        awaitFrame()
        waited++
    }
    if (flight.siteOf(targetRole, FlightPart.ART) == null) return false

    val parts = buildSet {
        add(FlightPart.ART)
        FlightPart.OPTIONAL.forEach { part ->
            val hasSource = flight.siteOf(sourceRole, part) != null
            val hasTarget = flight.siteOf(targetRole, part) != null
            if (hasSource && hasTarget) add(part)
        }
    }
    flight.begin(source = sourceRole, destination = targetRole, parts = parts)
    return true
}
