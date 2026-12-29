package com.umeonigiri.chargescreensaver.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * v2.4.0: 編集画面やプレーヤーの「浮いている操作カード」（上部の編集バー・編集の案内カード・
 * クイックパネル・歌詞タイミング調整パネル）を共通で動かすためのロジックと入れ物。
 *
 * 依頼:
 *  - 「あとそれらのボタンを含むカードがインカメに被ってるからそのカードを移動できるようにしてほしい
 *    (ジェスチャーで勢いよく投げたら横に消えて見えなくなるように)」
 *  - 「上にもひょいってできるように」「他の操作系カードも同じようにしてほしいな」「上下」
 *
 * できること:
 *  - ドラッグで画面（安全領域）の中を上下左右に自由に移動（はみ出しはゴムバンドで抑える）
 *  - 勢いよく投げる（フリング）か、端を越えて十分に引っ張ると、その方向の画面端へスッと隠れる
 *  - 隠れた側の画面端に控えめなつまみ（ハンドル）を出し、タップまたは内側へのスワイプで戻す
 *  - 編集モード終了やカード切替では必ず表示状態へ戻す（詰み防止）
 *
 * 純粋な計算（[FloatingPanelDismiss]）は JVM の軽量ユニットテストで検証する。
 */
internal enum class FloatingHideEdge { LEFT, RIGHT, TOP, BOTTOM }

/** px 単位のクランプ範囲（パネルの左上座標が動ける範囲）。 */
internal data class FloatingBounds(
    val minLeft: Float,
    val minTop: Float,
    val maxLeft: Float,
    val maxTop: Float
)

/** ドラッグ中に各辺をどれだけ越えたか（px・0以上）。 */
internal data class FloatingOvershoot(
    val left: Float = 0f,
    val right: Float = 0f,
    val top: Float = 0f,
    val bottom: Float = 0f
)

/** 隠れたパネルを戻すためのつまみの矩形（px）。 */
internal data class FloatingHandleRect(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float
)

/** 安全領域の内側の余白（px）。プレーヤーのペイン内など、すでに余白の中では 0 を渡す。 */
internal data class FloatingSafeEdges(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 0f,
    val bottom: Float = 0f
)

/** v2.4.1: つまみのドラッグでどちらの操作を意図しているか。 */
internal enum class FloatingHandleDragMode {
    /** 内側へのスワイプ（パネルを再表示）。 */
    RESTORE,
    /** 端に沿ったドラッグ（つまみの位置を動かす）。 */
    MOVE
}

/**
 * 投げて隠した状態の純粋な状態遷移（表示 ⇄ 端に隠す）。
 *
 * v2.4.1: つまみを端に沿ってドラッグで動かした位置（端ごとのつまみの中心・px）も
 * 覚えておく。パネルを再表示してから同じ端にもう一度投げたときも、動かした位置に
 * つまみが出る。リセットで初期位置に戻る。
 */
internal data class FloatingPanelVisibility(
    val hiddenEdge: FloatingHideEdge? = null,
    val handleCenters: Map<FloatingHideEdge, Float> = emptyMap()
) {
    val isHidden: Boolean get() = hiddenEdge != null

    /** 勢いよく投げて端へ隠す（アニメーション完了後に呼ぶ）。つまみの位置は覚えたまま。 */
    fun flingTo(edge: FloatingHideEdge): FloatingPanelVisibility = copy(hiddenEdge = edge)

    /** つまみのタップ／内側スワイプで再表示する。つまみの位置は覚えたまま。 */
    fun reveal(): FloatingPanelVisibility = copy(hiddenEdge = null)

    /** 編集モード終了・カード切替などで表示状態・つまみの位置をリセットする。 */
    fun reset(): FloatingPanelVisibility = FloatingPanelVisibility(hiddenEdge = null)

    /** つまみを端に沿って動かした位置（中心 px）を覚える。 */
    fun moveHandle(edge: FloatingHideEdge, centerPx: Float): FloatingPanelVisibility =
        copy(handleCenters = handleCenters + (edge to centerPx))

    /** その端のつまみの位置（中心 px）。未移動なら null（初期位置）。 */
    fun handleCenterFor(edge: FloatingHideEdge): Float? = handleCenters[edge]
}

/** つまみが端に沿って動く軸の向き（上下端に隠したときは横、左右端に隠したときは縦）。 */
internal fun FloatingHideEdge.handleSlidesHorizontally(): Boolean =
    this == FloatingHideEdge.TOP || this == FloatingHideEdge.BOTTOM

internal object FloatingPanelDismiss {
    /** 投げ消しとみなすフリング速度（dp/s。アプリ既定の 0.75 倍速でも指の速さはそのまま）。 */
    const val FLING_VELOCITY_DP_PER_SEC = 850f

    /** 勢いが弱くても、横にこの割合以上ドラッグして離したら横へ投げ消しとみなす。 */
    const val HORIZONTAL_FLING_FRACTION = 0.25f
    const val MIN_HORIZONTAL_FLING_DP = 64f

    /** 画面端を越えてこれ以上引っ張ったら、その端へ投げ消しとみなす。 */
    const val EDGE_PULL_DP = 28f

    /** 優勢な軸とみなす比（斜めドラッグで両軸が同じくらいなら速度の大きい方を採る）。 */
    const val AXIS_DOMINANCE = 1.25f

    /** クランプ範囲を越えた分の追従率（ゴムバンド）。 */
    const val RUBBER_BAND = 0.35f

    /** 隠すとき、パネルを画面外へどれだけ余分に出すか（dp）。 */
    const val HIDDEN_MARGIN_DP = 12f

    /** 投げ消しで画面外へ滑り出すアニメーションの基準時間（ms・0.75倍速で約293ms）。 */
    const val HIDE_ANIM_BASE_MS = 220

    /** つまみから戻すときのアニメーションの基準時間（ms・0.75倍速で約320ms）。 */
    const val REVEAL_ANIM_BASE_MS = 240

    /** つまみの長辺・短辺・端からの内側余白（dp）。小さく控えめ、でも押しやすい大きさ。 */
    const val HANDLE_LONG_DP = 48f
    const val HANDLE_THICK_DP = 28f
    const val HANDLE_INSET_DP = 4f

    /** つまみを内側へこれ以上スワイプしたら再表示する（dp）。 */
    const val SWIPE_RESTORE_DP = 16f

    /** 生の位置をクランプ範囲へ収める（範囲外は [RUBBER_BAND] 倍だけ追従させる）。 */
    fun dragPosition(rawLeft: Float, rawTop: Float, bounds: FloatingBounds): Pair<Float, Float> =
        rubberBand(rawLeft, bounds.minLeft, bounds.maxLeft) to
            rubberBand(rawTop, bounds.minTop, bounds.maxTop)

    fun rubberBand(raw: Float, min: Float, max: Float): Float = when {
        max < min -> min
        raw < min -> min + (raw - min) * RUBBER_BAND
        raw > max -> max + (raw - max) * RUBBER_BAND
        else -> raw
    }

    /** クランプ前の生の位置が、各辺をどれだけ越えているか（px・0以上）。 */
    fun overshoot(rawLeft: Float, rawTop: Float, bounds: FloatingBounds): FloatingOvershoot =
        FloatingOvershoot(
            left = (bounds.minLeft - rawLeft).coerceAtLeast(0f),
            right = (rawLeft - bounds.maxLeft).coerceAtLeast(0f),
            top = (bounds.minTop - rawTop).coerceAtLeast(0f),
            bottom = (rawTop - bounds.maxTop).coerceAtLeast(0f)
        )

    /** パネルの左上を画面内（クランプ範囲）に収める。 */
    fun clampPosition(left: Float, top: Float, bounds: FloatingBounds): Pair<Float, Float> {
        val maxLeft = if (bounds.maxLeft < bounds.minLeft) bounds.minLeft else bounds.maxLeft
        val maxTop = if (bounds.maxTop < bounds.minTop) bounds.minTop else bounds.maxTop
        return left.coerceIn(bounds.minLeft, maxLeft) to top.coerceIn(bounds.minTop, maxTop)
    }

    /**
     * 指を離したときに「投げて隠す」かどうかと、隠す画面端を決める。
     *
     *  1. フリング速度が [FLING_VELOCITY_DP_PER_SEC] 以上: 優勢な軸（横なら左右・縦なら上下）の向きの端。
     *     左右・上・下のすべてに対応する。
     *  2. 画面端を越えて [EDGE_PULL_DP] 以上引っ張った: その端（端に接しているパネルを押し出す操作）。
     *  3. 勢いが弱くても横へ [HORIZONTAL_FLING_FRACTION]（最低 [MIN_HORIZONTAL_FLING_DP]）以上
     *     ドラッグした: その左右の端。
     * どれにも当たらない（勢いが弱い）ときは null = クランプされた位置に収まる。
     */
    fun decideFling(
        vx: Float,
        vy: Float,
        dragDx: Float,
        dragDy: Float,
        overshoot: FloatingOvershoot,
        density: Float,
        screenWidth: Float,
        screenHeight: Float
    ): FloatingHideEdge? {
        val d = density.coerceAtLeast(0.01f)
        val speed = hypot(vx, vy)
        if (speed >= FLING_VELOCITY_DP_PER_SEC * d) {
            val horizontalDominant = abs(vx) >= abs(vy) * AXIS_DOMINANCE
            val verticalDominant = abs(vy) >= abs(vx) * AXIS_DOMINANCE
            return when {
                horizontalDominant -> if (vx < 0f) FloatingHideEdge.LEFT else FloatingHideEdge.RIGHT
                verticalDominant -> if (vy < 0f) FloatingHideEdge.TOP else FloatingHideEdge.BOTTOM
                // 斜めで優勢軸が決まらないほど速いときは、速度の大きい方の軸を採る。
                abs(vx) >= abs(vy) -> if (vx < 0f) FloatingHideEdge.LEFT else FloatingHideEdge.RIGHT
                else -> if (vy < 0f) FloatingHideEdge.TOP else FloatingHideEdge.BOTTOM
            }
        }
        val pullThreshold = EDGE_PULL_DP * d
        val pulls = arrayOf(
            FloatingHideEdge.LEFT to overshoot.left,
            FloatingHideEdge.RIGHT to overshoot.right,
            FloatingHideEdge.TOP to overshoot.top,
            FloatingHideEdge.BOTTOM to overshoot.bottom
        )
        val maxPull = pulls.maxByOrNull { it.second }
        if (maxPull != null && maxPull.second >= pullThreshold) {
            return maxPull.first
        }
        val horizontalDistance = maxOf(MIN_HORIZONTAL_FLING_DP * d, screenWidth * HORIZONTAL_FLING_FRACTION)
        if (abs(dragDx) >= horizontalDistance && abs(dragDx) >= abs(dragDy) * AXIS_DOMINANCE) {
            return if (dragDx < 0f) FloatingHideEdge.LEFT else FloatingHideEdge.RIGHT
        }
        // 縦方向は勢い（速度）か端を越える引っ張りだけで隠す。ゆっくり中ほどへ移動しただけで
        // 隠れないようにして、位置を決めるドラッグと区別する。
        return null
    }

    /** 投げた方向の画面外（パネルが完全に見えなくなる左上座標）を返す。 */
    fun hiddenPosition(
        edge: FloatingHideEdge,
        restingLeft: Float,
        restingTop: Float,
        panelWidth: Float,
        panelHeight: Float,
        screenWidth: Float,
        screenHeight: Float,
        marginPx: Float
    ): Pair<Float, Float> = when (edge) {
        FloatingHideEdge.LEFT -> (-panelWidth - marginPx) to restingTop
        FloatingHideEdge.RIGHT -> (screenWidth + marginPx) to restingTop
        FloatingHideEdge.TOP -> restingLeft to (-panelHeight - marginPx)
        FloatingHideEdge.BOTTOM -> restingLeft to (screenHeight + marginPx)
    }

    /**
     * 隠れたパネルを戻すつまみの位置。投げる前の中心（[anchorX], [anchorY]）に近い場所へ置き、
     * 必ず安全領域の内側（[safeTop] より下など）に収める。これでインカメ（パンチホール）や
     * ステータスバーに被らない。null でない [crossFraction] を渡すと、その割合（0..1）の位置に
     * 固定する（複数の操作カードを同じ端に隠したときの重なりを避けるため）。
     *
     * v2.4.1: [crossCenter]（端に沿う方向のつまみの中心・px）を渡すと、その位置に置く
     * （ドラッグで移動したあとの位置）。優先順位は [crossCenter] → [crossFraction] → 基準位置。
     */
    fun handleRect(
        edge: FloatingHideEdge,
        anchorX: Float,
        anchorY: Float,
        handleLong: Float,
        handleThick: Float,
        screenWidth: Float,
        screenHeight: Float,
        safeLeft: Float,
        safeTop: Float,
        safeRight: Float,
        safeBottom: Float,
        inset: Float,
        crossFraction: Float? = null,
        crossCenter: Float? = null
    ): FloatingHandleRect {
        val usableLeft = safeLeft + inset
        val usableTop = safeTop + inset
        val usableRight = (screenWidth - safeRight - inset).coerceAtLeast(usableLeft)
        val usableBottom = (screenHeight - safeBottom - inset).coerceAtLeast(usableTop)
        val horizontal = edge.handleSlidesHorizontally()
        val range = handleSlideCenterRange(
            edge, handleLong, screenWidth, screenHeight,
            safeLeft, safeTop, safeRight, safeBottom, inset
        )
        // 端に沿う方向のつまみの中心（px）。
        val centerAlong: Float = when {
            crossCenter != null -> crossCenter.coerceIn(range.start, range.endInclusive)
            crossFraction != null -> range.start + (range.endInclusive - range.start) * crossFraction.coerceIn(0f, 1f)
            horizontal -> anchorX
            else -> anchorY
        }.coerceIn(range.start, range.endInclusive)
        val along = (centerAlong - handleLong / 2f).coerceIn(range.start - handleLong / 2f, range.endInclusive - handleLong / 2f)
        return when (edge) {
            FloatingHideEdge.LEFT -> FloatingHandleRect(left = usableLeft, top = along, width = handleThick, height = handleLong)
            FloatingHideEdge.RIGHT -> FloatingHandleRect(
                left = (usableRight - handleThick).coerceAtLeast(usableLeft),
                top = along,
                width = handleThick,
                height = handleLong
            )
            FloatingHideEdge.TOP -> FloatingHandleRect(left = along, top = usableTop, width = handleLong, height = handleThick)
            FloatingHideEdge.BOTTOM -> FloatingHandleRect(
                left = along,
                top = (usableBottom - handleThick).coerceAtLeast(usableTop),
                width = handleLong,
                height = handleThick
            )
        }
    }

    /**
     * v2.4.1: つまみの中心が端に沿って動ける範囲（px）。安全領域の内側（[inset] 込み）に
     * つまみ全体が収まる範囲。
     */
    fun handleSlideCenterRange(
        edge: FloatingHideEdge,
        handleLong: Float,
        screenWidth: Float,
        screenHeight: Float,
        safeLeft: Float,
        safeTop: Float,
        safeRight: Float,
        safeBottom: Float,
        inset: Float
    ): ClosedFloatingPointRange<Float> {
        val usableLeft = safeLeft + inset
        val usableTop = safeTop + inset
        val usableRight = (screenWidth - safeRight - inset).coerceAtLeast(usableLeft)
        val usableBottom = (screenHeight - safeBottom - inset).coerceAtLeast(usableTop)
        return if (edge.handleSlidesHorizontally()) {
            val lo = usableLeft + handleLong / 2f
            val hi = (usableRight - handleLong / 2f).coerceAtLeast(lo)
            lo..hi
        } else {
            val lo = usableTop + handleLong / 2f
            val hi = (usableBottom - handleLong / 2f).coerceAtLeast(lo)
            lo..hi
        }
    }

    /**
     * v2.4.1: つまみのドラッグの優勢軸から、内側への復元スワイプか端に沿った位置移動かを決める。
     *
     *  - 内側への成分が [AXIS_DOMINANCE] 倍以上の優勢（例：上端のつまみを下へすっと引く）→ [FloatingHandleDragMode.RESTORE]
     *  - それ以外（端に沿う方向が同じくらいか優勢、または外側へ引いている）→ [FloatingHandleDragMode.MOVE]
     *
     * ドラッグの向きが確定した時点で一度だけ呼び、以後のドラッグはその判定に従う（途中で
     * 誤って復元に切り替わらないようにする）。
     */
    fun decideHandleDragMode(edge: FloatingHideEdge, dragDx: Float, dragDy: Float): FloatingHandleDragMode {
        val (ix, iy) = inwardDirection(edge)
        val inward = dragDx * ix + dragDy * iy
        val along = if (edge.handleSlidesHorizontally()) dragDx else dragDy
        return if (inward > 0f && inward >= abs(along) * AXIS_DOMINANCE) {
            FloatingHandleDragMode.RESTORE
        } else {
            FloatingHandleDragMode.MOVE
        }
    }

    /** 端に沿う方向のドラッグ量（px）。上下端なら横、左右端なら縦。 */
    fun handleAlongDelta(edge: FloatingHideEdge, dx: Float, dy: Float): Float =
        if (edge.handleSlidesHorizontally()) dx else dy

    /**
     * v2.4.1: 端に沿ったドラッグで動かしたつまみの中心（px）。安全領域の内側へクランプする。
     */
    fun movedHandleCenter(
        edge: FloatingHideEdge,
        currentCenter: Float,
        alongDelta: Float,
        handleLong: Float,
        screenWidth: Float,
        screenHeight: Float,
        safeLeft: Float,
        safeTop: Float,
        safeRight: Float,
        safeBottom: Float,
        inset: Float
    ): Float {
        val range = handleSlideCenterRange(
            edge, handleLong, screenWidth, screenHeight,
            safeLeft, safeTop, safeRight, safeBottom, inset
        )
        return (currentCenter + alongDelta).coerceIn(range.start, range.endInclusive)
    }

    /** パネルを内側へ戻す向き（隠れている端の反対向き）。 */
    fun inwardDirection(edge: FloatingHideEdge): Pair<Float, Float> = when (edge) {
        FloatingHideEdge.LEFT -> 1f to 0f
        FloatingHideEdge.RIGHT -> -1f to 0f
        FloatingHideEdge.TOP -> 0f to 1f
        FloatingHideEdge.BOTTOM -> 0f to -1f
    }

    /** つまみを内側へ [thresholdPx] 以上スワイプしたか（再表示の判定）。 */
    fun shouldRestoreBySwipe(edge: FloatingHideEdge, dragDx: Float, dragDy: Float, thresholdPx: Float): Boolean {
        val (ix, iy) = inwardDirection(edge)
        return dragDx * ix + dragDy * iy >= thresholdPx
    }
}

/** 画面の安全領域（safeDrawing）を px で返す。Compose のローカル密度・向きを使う。 */
@Composable
internal fun rememberFloatingSafeEdges(): FloatingSafeEdges {
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val pad = WindowInsets.safeDrawing.asPaddingValues()
    return FloatingSafeEdges(
        left = with(density) { pad.calculateLeftPadding(layoutDirection).toPx() },
        top = with(density) { pad.calculateTopPadding().toPx() },
        right = with(density) { pad.calculateRightPadding(layoutDirection).toPx() },
        bottom = with(density) { pad.calculateBottomPadding().toPx() }
    )
}

/**
 * 浮いている操作パネルをドラッグ移動・投げ消し・つまみで再表示できる入れ物（v2.4.0）。
 *
 * @param resetKey 変わると位置・隠し状態をリセットして既定位置の表示に戻す（編集モード終了など）。
 * @param enabled true のときドラッグと投げ消しができる。
 * @param safe クランプとつまみの基準にする安全領域（px）。
 * @param panelWidth コンテナ幅からパネルの幅を決める。
 * @param defaultPosition コンテナ・パネル寸法から既定の左上位置を返す。
 * @param handleTag つまみの testTag。
 * @param handleCrossFraction つまみを画面端のどの割合の位置に置くか（null なら投げる前の中心）。
 * @param handleLabel つまみの contentDescription。
 */
@Composable
internal fun FloatingDismissPanelHost(
    resetKey: Any?,
    enabled: Boolean,
    safe: FloatingSafeEdges,
    panelWidth: (containerWidth: Float, safe: FloatingSafeEdges) -> Float,
    defaultPosition: (
        containerWidth: Float,
        containerHeight: Float,
        panelWidth: Float,
        panelHeight: Float,
        safe: FloatingSafeEdges
    ) -> Pair<Float, Float>,
    modifier: Modifier = Modifier,
    handleTag: String = "floatingPanelHandle",
    handleCrossFraction: Float? = null,
    handleLabel: String = "隠した操作パネルを表示",
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val densityValue = density.density
    val scope = rememberCoroutineScope()
    val marginPx = with(density) { FloatingPanelDismiss.HIDDEN_MARGIN_DP.dp.toPx() }
    val restoreSwipePx = with(density) { FloatingPanelDismiss.SWIPE_RESTORE_DP.dp.toPx() }
    val handleLongPx = with(density) { FloatingPanelDismiss.HANDLE_LONG_DP.dp.toPx() }
    val handleThickPx = with(density) { FloatingPanelDismiss.HANDLE_THICK_DP.dp.toPx() }
    val handleInsetPx = with(density) { FloatingPanelDismiss.HANDLE_INSET_DP.dp.toPx() }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val containerW = constraints.maxWidth.toFloat()
        val containerH = constraints.maxHeight.toFloat()
        if (containerW <= 0f || containerH <= 0f) return@BoxWithConstraints
        val panelW = panelWidth(containerW, safe).coerceAtLeast(1f)
        var panelH by remember(resetKey) { mutableIntStateOf(0) }
        val (defaultLeft, defaultTop) = defaultPosition(containerW, containerH, panelW, panelH.toFloat(), safe)
        val bounds = remember(containerW, containerH, panelW, panelH, safe) {
            FloatingBounds(
                minLeft = safe.left,
                minTop = safe.top,
                maxLeft = (containerW - safe.right - panelW).coerceAtLeast(safe.left),
                maxTop = (containerH - safe.bottom - panelH.toFloat()).coerceAtLeast(safe.top)
            )
        }

        var visibility by remember(resetKey) { mutableStateOf(FloatingPanelVisibility()) }
        var initialized by remember(resetKey) { mutableStateOf(false) }
        var isDragging by remember(resetKey) { mutableStateOf(false) }
        var dragPos by remember(resetKey) { mutableStateOf(Offset(defaultLeft, defaultTop)) }
        var restingLeft by remember(resetKey) { mutableFloatStateOf(defaultLeft) }
        var restingTop by remember(resetKey) { mutableFloatStateOf(defaultTop) }
        var lastCenter by remember(resetKey) {
            mutableStateOf(Offset(defaultLeft + panelW / 2f, defaultTop + panelH / 2f))
        }
        val animX = remember(resetKey) { Animatable(defaultLeft) }
        val animY = remember(resetKey) { Animatable(defaultTop) }
        var animationJob by remember(resetKey) { mutableStateOf<Job?>(null) }
        var animating by remember(resetKey) { mutableStateOf(false) }
        DisposableEffect(resetKey) {
            onDispose { animationJob?.cancel() }
        }

        // 初回計測できたら、既定位置（クランプ後）へ置く。
        // v2.5.13: パネルの高さが分かった直後の最初のフレームで、この効果が
        //   「高さ0のときの defaultTop / bounds」を持ったまま実行されることがあり、
        //   下端の余白（bottomPadding）が効かず画面下端に張り付いていた。
        //   実行時に今の panelH で bounds と既定位置を計算し直す。
        val latestDefaultPosition by rememberUpdatedState(defaultPosition)
        LaunchedEffect(resetKey, panelH > 0, containerW, containerH, panelW) {
            if (panelH > 0 && !initialized) {
                val h = panelH.toFloat()
                val nowBounds = FloatingBounds(
                    minLeft = safe.left,
                    minTop = safe.top,
                    maxLeft = (containerW - safe.right - panelW).coerceAtLeast(safe.left),
                    maxTop = (containerH - safe.bottom - h).coerceAtLeast(safe.top)
                )
                val (dl, dt) = latestDefaultPosition(containerW, containerH, panelW, h, safe)
                val (cl, ct) = FloatingPanelDismiss.clampPosition(dl, dt, nowBounds)
                restingLeft = cl
                restingTop = ct
                animX.snapTo(cl)
                animY.snapTo(ct)
                dragPos = Offset(cl, ct)
                lastCenter = Offset(cl + panelW / 2f, ct + h / 2f)
                initialized = true
            }
        }

        // 画面回転やパネルの高さ変化で画面外に出そうならクランプし直す。
        LaunchedEffect(bounds, initialized, visibility.hiddenEdge, animating) {
            if (initialized && !isDragging && !animating && visibility.hiddenEdge == null && panelH > 0) {
                val (cl, ct) = FloatingPanelDismiss.clampPosition(restingLeft, restingTop, bounds)
                if (cl != restingLeft || ct != restingTop) {
                    restingLeft = cl
                    restingTop = ct
                    animX.snapTo(cl)
                    animY.snapTo(ct)
                    lastCenter = Offset(cl + panelW / 2f, ct + panelH / 2f)
                }
            }
        }

        val reveal: () -> Unit = {
            val edge = visibility.hiddenEdge
            if (edge != null) {
                animationJob?.cancel()
                visibility = visibility.reveal()
                animationJob = scope.launch {
                    animating = true
                    val (tl, tt) = FloatingPanelDismiss.clampPosition(restingLeft, restingTop, bounds)
                    val ms = FloatingPanelDismiss.REVEAL_ANIM_BASE_MS.motionMillis()
                    coroutineScope {
                        launch { animX.animateTo(tl, tween(ms, easing = FastOutSlowInEasing)) }
                        launch { animY.animateTo(tt, tween(ms, easing = FastOutSlowInEasing)) }
                    }
                    animating = false
                }
            }
        }

        val hiddenEdge = visibility.hiddenEdge
        if (hiddenEdge == null) {
            Box(
                modifier = Modifier
                    .offset {
                        val x = if (isDragging) dragPos.x else animX.value
                        val y = if (isDragging) dragPos.y else animY.value
                        IntOffset(x.roundToInt(), y.roundToInt())
                    }
                    .width(with(density) { panelW.toDp() })
                    .onSizeChanged { if (it.height > 0 && it.height != panelH) panelH = it.height }
                    .then(
                        if (!enabled) {
                            Modifier
                        } else {
                            Modifier.pointerInput(
                                resetKey,
                                containerW,
                                containerH,
                                panelW,
                                panelH,
                                bounds,
                                animX,
                                animY
                            ) {
                                val tracker = VelocityTracker()
                                var startLeft = 0f
                                var startTop = 0f
                                var dragDx = 0f
                                var dragDy = 0f
                                val boundsNow = bounds
                                val w = containerW
                                val h = containerH
                                val pw = panelW
                                val ph = panelH.toFloat()
                                val margin = marginPx
                                val d = densityValue
                                detectDragGestures(
                                    onDragStart = {
                                        animationJob?.cancel()
                                        animating = false
                                        isDragging = true
                                        startLeft = animX.value
                                        startTop = animY.value
                                        dragPos = Offset(startLeft, startTop)
                                        dragDx = 0f
                                        dragDy = 0f
                                        tracker.resetTracking()
                                    },
                                    onDrag = { change, dragAmount ->
                                        change.consume()
                                        dragDx += dragAmount.x
                                        dragDy += dragAmount.y
                                        tracker.addPosition(change.uptimeMillis, change.position)
                                        val rawLeft = startLeft + dragDx
                                        val rawTop = startTop + dragDy
                                        val (l, t) = FloatingPanelDismiss.dragPosition(rawLeft, rawTop, boundsNow)
                                        dragPos = Offset(l, t)
                                    },
                                    onDragEnd = {
                                        isDragging = false
                                        val velocity = tracker.calculateVelocity()
                                        val rawLeft = startLeft + dragDx
                                        val rawTop = startTop + dragDy
                                        val os = FloatingPanelDismiss.overshoot(rawLeft, rawTop, boundsNow)
                                        val edge = FloatingPanelDismiss.decideFling(
                                            vx = velocity.x,
                                            vy = velocity.y,
                                            dragDx = dragDx,
                                            dragDy = dragDy,
                                            overshoot = os,
                                            density = d,
                                            screenWidth = w,
                                            screenHeight = h
                                        )
                                        val released = dragPos
                                        val (cl, ct) = FloatingPanelDismiss.clampPosition(rawLeft, rawTop, boundsNow)
                                        restingLeft = cl
                                        restingTop = ct
                                        lastCenter = Offset(cl + pw / 2f, ct + ph / 2f)
                                        animationJob?.cancel()
                                        animationJob = scope.launch {
                                            animating = true
                                            animX.snapTo(released.x)
                                            animY.snapTo(released.y)
                                            if (edge != null) {
                                                val (hl, ht) = FloatingPanelDismiss.hiddenPosition(
                                                    edge = edge,
                                                    restingLeft = cl,
                                                    restingTop = ct,
                                                    panelWidth = pw,
                                                    panelHeight = ph,
                                                    screenWidth = w,
                                                    screenHeight = h,
                                                    marginPx = margin
                                                )
                                                val ms = FloatingPanelDismiss.HIDE_ANIM_BASE_MS.motionMillis()
                                                coroutineScope {
                                                    launch {
                                                        animX.animateTo(hl, tween(ms, easing = FastOutSlowInEasing))
                                                    }
                                                    launch {
                                                        animY.animateTo(ht, tween(ms, easing = FastOutSlowInEasing))
                                                    }
                                                }
                                                visibility = visibility.flingTo(edge)
                                            } else {
                                                val spec = spring<Float>(
                                                    dampingRatio = 0.82f,
                                                    stiffness = 380f.motionStiffness()
                                                )
                                                coroutineScope {
                                                    launch { animX.animateTo(cl, spec) }
                                                    launch { animY.animateTo(ct, spec) }
                                                }
                                            }
                                            animating = false
                                        }
                                    },
                                    onDragCancel = {
                                        isDragging = false
                                        val rawLeft = startLeft + dragDx
                                        val rawTop = startTop + dragDy
                                        val released = dragPos
                                        val (cl, ct) = FloatingPanelDismiss.clampPosition(rawLeft, rawTop, boundsNow)
                                        restingLeft = cl
                                        restingTop = ct
                                        lastCenter = Offset(cl + pw / 2f, ct + ph / 2f)
                                        animationJob?.cancel()
                                        animationJob = scope.launch {
                                            animating = true
                                            animX.snapTo(released.x)
                                            animY.snapTo(released.y)
                                            val ms = 160.motionMillis()
                                            coroutineScope {
                                                launch { animX.animateTo(cl, tween(ms)) }
                                                launch { animY.animateTo(ct, tween(ms)) }
                                            }
                                            animating = false
                                        }
                                    }
                                )
                            }
                        }
                    )
            ) {
                content()
            }
        } else {
            val rect = FloatingPanelDismiss.handleRect(
                edge = hiddenEdge,
                anchorX = lastCenter.x,
                anchorY = lastCenter.y,
                handleLong = handleLongPx,
                handleThick = handleThickPx,
                screenWidth = containerW,
                screenHeight = containerH,
                safeLeft = safe.left,
                safeTop = safe.top,
                safeRight = safe.right,
                safeBottom = safe.bottom,
                inset = handleInsetPx,
                crossFraction = handleCrossFraction,
                // v2.4.1: ドラッグで動かした位置（覚えている位置）に置く。
                crossCenter = visibility.handleCenterFor(hiddenEdge)
            )
            // v2.4.1: 端に沿ったドラッグでつまみ自身を安全領域内で動かせるようにする。
            //   内側へのスワイプ（復元）やタップは従来どおり。
            val moveHandleAlongEdge: (Float) -> Unit = move@{ delta ->
                val edgeNow = visibility.hiddenEdge ?: return@move
                val horizontal = edgeNow.handleSlidesHorizontally()
                // 2回目以降の移動は、覚えている位置（最新の state）から足す。
                val currentCenter = visibility.handleCenterFor(edgeNow)
                    ?: if (horizontal) rect.left + rect.width / 2f else rect.top + rect.height / 2f
                val next = FloatingPanelDismiss.movedHandleCenter(
                    edge = edgeNow,
                    currentCenter = currentCenter,
                    alongDelta = delta,
                    handleLong = handleLongPx,
                    screenWidth = containerW,
                    screenHeight = containerH,
                    safeLeft = safe.left,
                    safeTop = safe.top,
                    safeRight = safe.right,
                    safeBottom = safe.bottom,
                    inset = handleInsetPx
                )
                visibility = visibility.moveHandle(edgeNow, next)
            }
            FloatingDismissHandle(
                edge = hiddenEdge,
                onReveal = reveal,
                contentDescription = handleLabel,
                tag = handleTag,
                swipeThresholdPx = restoreSwipePx,
                onMoveAlongEdge = moveHandleAlongEdge,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset { IntOffset(rect.left.roundToInt(), rect.top.roundToInt()) }
                    .size(
                        with(density) { rect.width.toDp() },
                        with(density) { rect.height.toDp() }
                    )
            )
        }
    }
}

/**
 * 隠れたパネルを戻すための小さなつまみ（v2.4.0）。隠れた側の画面端に置き、タップまたは
 * 内側へのスワイプで再表示する。矢印は内側（戻す方向）を向く。
 *
 * v2.4.1: 端に沿ったドラッグ（上下端に隠したときは横、左右端に隠したときは縦）で
 * つまみの位置を動かせる（[onMoveAlongEdge] に累積の移動量 px が渡る）。
 * 内側へのスワイプ（優勢軸が内側）は従来どおり [onReveal] を呼ぶ。
 */
@Composable
internal fun FloatingDismissHandle(
    edge: FloatingHideEdge,
    onReveal: () -> Unit,
    contentDescription: String,
    swipeThresholdPx: Float,
    modifier: Modifier = Modifier,
    tag: String? = null,
    /** v2.4.1: 端に沿ったドラッグの累積移動量（px）。null なら位置移動を受け付けない。 */
    onMoveAlongEdge: ((Float) -> Unit)? = null
) {
    val latestReveal = rememberUpdatedState(onReveal)
    val latestMoveAlong = rememberUpdatedState(onMoveAlongEdge)
    val icon = when (edge) {
        FloatingHideEdge.LEFT -> AppIcons.ChevronRight
        FloatingHideEdge.RIGHT -> AppIcons.ChevronLeft
        FloatingHideEdge.TOP -> AppIcons.ChevronDown
        FloatingHideEdge.BOTTOM -> AppIcons.ChevronDown
    }
    val iconRotation = if (edge == FloatingHideEdge.BOTTOM) 180f else 0f
    Surface(
        color = CcColor.EditBarSurface.copy(alpha = 0.94f),
        contentColor = Color.White,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.26f)),
        modifier = modifier
            .then(if (tag != null) Modifier.testTag(tag) else Modifier)
            .pointerInput(edge, swipeThresholdPx) {
                var dragDx = 0f
                var dragDy = 0f
                var restored = false
                var mode: FloatingHandleDragMode? = null
                detectDragGestures(
                    onDragStart = {
                        dragDx = 0f
                        dragDy = 0f
                        restored = false
                        mode = null
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        dragDx += dragAmount.x
                        dragDy += dragAmount.y
                        // 向きが確定した瞬間（最初のドラッグ）に、復元スワイプか位置移動かを
                        //   優勢軸で決め、そのドラッグの間は判定を変えない。
                        val currentMode = mode ?: FloatingPanelDismiss.decideHandleDragMode(
                            edge = edge,
                            dragDx = dragDx,
                            dragDy = dragDy
                        ).also { mode = it }
                        when (currentMode) {
                            FloatingHandleDragMode.RESTORE -> {
                                if (!restored && FloatingPanelDismiss.shouldRestoreBySwipe(
                                        edge = edge,
                                        dragDx = dragDx,
                                        dragDy = dragDy,
                                        thresholdPx = swipeThresholdPx
                                    )
                                ) {
                                    restored = true
                                    latestReveal.value()
                                }
                            }
                            FloatingHandleDragMode.MOVE -> {
                                val delta = FloatingPanelDismiss.handleAlongDelta(edge, dragAmount.x, dragAmount.y)
                                if (delta != 0f) latestMoveAlong.value?.invoke(delta)
                            }
                        }
                    }
                )
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { latestReveal.value() }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier
                    .size(16.dp)
                    .rotate(iconRotation)
            )
        }
    }
}

