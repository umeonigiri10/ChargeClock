@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.umeonigiri.chargescreensaver.ui.widgets

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.umeonigiri.chargescreensaver.data.EffectiveWidget
import com.umeonigiri.chargescreensaver.data.LayoutConfig
import com.umeonigiri.chargescreensaver.data.WidgetConfig
import com.umeonigiri.chargescreensaver.data.WidgetId
import com.umeonigiri.chargescreensaver.data.WidgetRegistry
import com.umeonigiri.chargescreensaver.ui.motionStiffness
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * v2.2.4: ウィジェットの幅設定（[WidgetConfig.widthPercent]）から、描画に使うカード幅の割合を求める。
 *
 * 単体カード（ScreensaverWidgetCard）とスタック枠（StackPagesHost）が同じ式を使うことで、
 * スタックの枠幅と中のカード幅がズレないようにするための共通関数。
 */
internal fun widgetCardWidthFraction(widgetId: WidgetId, widthPercent: Float): Float {
    val caps = WidgetRegistry.capabilities(widgetId)
    val widthFractionForWidget = if (caps.canAdjustWidth) {
        WidgetConfig.clampWidth(widthPercent) / 100f
    } else {
        1f
    }
    return when (widgetId) {
        WidgetId.MUSIC -> (0.98f * widthFractionForWidget).coerceIn(0.14f, 0.98f)
        WidgetId.NEWS_CARDS -> (0.94f * widthFractionForWidget).coerceIn(0.14f, 0.98f)
        WidgetId.BATTERY -> (0.94f * widthFractionForWidget).coerceIn(0.14f, 0.98f)
        WidgetId.CHARGING -> (0.92f * widthFractionForWidget).coerceIn(0.14f, 0.98f)
        WidgetId.NOTIFICATION -> widthFractionForWidget.coerceIn(0.15f, 1f)
        else -> if (caps.canAdjustWidth) widthFractionForWidget.coerceIn(0.15f, 1f) else 1f
    }
}

/**
 * v2.1.17: 合体中のカード端に出す控えめな縦ドットインジケーター。
 * 現在のページだけアクセント色で少し大きい。単体カードには出さない。
 */
@Composable
internal fun StackDotIndicator(
    count: Int,
    currentIndex: Int,
    modifier: Modifier = Modifier
) {
    if (count < 2) return
    val accent = MaterialTheme.colorScheme.primary
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        for (i in 0 until count) {
            Box(
                modifier = Modifier
                    .size(if (i == currentIndex) 6.dp else 5.dp)
                    .clip(CircleShape)
                    .background(if (i == currentIndex) accent else Color.White.copy(alpha = 0.38f))
            )
        }
    }
}

/**
 * スタック内のページの表示役割（v2.2.0）。
 */
private enum class StackPageRole { CURRENT, NEIGHBOR, HIDDEN }

/**
 * v2.2.3: スタック内ページの描画パス。
 *
 *  - [NONE]: スタック外の単体カード。従来どおりの自然なサイズ・高さ設定のまま。
 *  - [NATURAL]: 枠サイズを決める基準サイズ計測パス。各メンバーを「基準幅（既定幅）・等倍
 *    （cardScale = 1・高さ設定なし）」で測り、基準の高さだけを記録する。
 *    上限付きの制約で測るため、fillMaxHeight / stretch は使わない。
 *  - [FILL]: 計算した枠の固定制約で描くパス。カード背景ごと枠いっぱいに広がり、中身は歪めず中央揃え。
 *
 * v2.2.4: 枠の幅・高さは、基準計測で得た値に各メンバーの幅比・高さ比・カードサイズ比を
 * 掛けて毎回その場で計算する。幅・高さ・カードサイズを変えても基準計測（NATURAL）は
 * 走らないので、ドラッグ中も枠とカード背景が即座に一緒に伸び縮みする。
 */
internal enum class StackPageFillMode {
    NONE,
    NATURAL,
    FILL
}

/** v2.2.6: 縦方向のスタック切り替えと判定する角度（横成分の何倍以上の縦移動か）。 */
private const val VERTICAL_LOCK_RATIO = 1.15f

/** v2.2.6: 指を離したときにページを確定する進行割合（枠の高さに対する割合）。 */
private const val SWIPE_THRESHOLD_FRACTION = 0.20f

/** v2.2.6: 短いスワイプでも勢いでページを送る速度閾値（px/秒）。 */
private const val FLING_THRESHOLD = 900f

/** v2.2.6: フリング速度の上限（px/秒）。 */
private const val MAX_FLING_VELOCITY = 6000f

/**
 * v2.2.3: いま [StackPagesHost] のページがどのパスで描かれているか。
 *
 * [StackPageFillMode.FILL] のとき、[com.umeonigiri.chargescreensaver.ui.ScreensaverWidgetCard] は
 * カード背景ごとスタックの枠いっぱいに広げ、中身は歪めず中央揃えのまま描く。
 */
internal val LocalStackPageFill = compositionLocalOf { StackPageFillMode.NONE }

/**
 * v2.2.4: 基準サイズ計測のキー。
 *
 * 幅・高さ・カードサイズは「後から掛け算で枠へ反映する」のでキーに含めない
 * （リサイズ中に NATURAL へ戻ってチカチカするのを防ぐ）。基準の高さが変わるのは
 * メンバー構成・文字サイズ・子へ渡す上限・向きが変わったときだけ。
 */
private data class StackBaseKey(
    val members: List<Pair<WidgetId, Float>>,
    val capWidth: Int,
    val capHeight: Int,
    val landscape: Boolean,
    /**
     * v2.2.6: 通知の件数・内容など、カードの自然な高さを変える表示状態のキー
     * （[com.umeonigiri.chargescreensaver.ui.notificationStackRevisionKey]）。
     * 通知が1件→複数件に変わったときなどに基準サイズを測り直して、枠とカードを同期させる。
     */
    val contentRevision: Any? = null
)

/**
 * v2.2.4: 基準サイズ計測で得た、メンバーごとの「基準幅・等倍での高さ」（px）。
 */
private data class StackBaseSpec(
    val key: StackBaseKey,
    val heights: Map<WidgetId, Int>
)

/** v2.2.4: measure ブロックから同じ確定要求を何度も launch しないための控え（state ではない）。 */
private class StackBaseRequest {
    var last: StackBaseSpec? = null
}

/**
 * v2.1.17: ウィジェットスタックのページ表示。
 *
 * - 通常表示（[swipeEnabled] = true）では、上下スワイプで [members] を順番に交代表示する。
 *   縦方向のスワイプだけを消費し、横方向（通知カードの左右スワイプなど）は子へ渡す。
 *   ページの切り替えは MaterialTheme.motionScheme（0.75倍 M3E スプリング）で動かす。
 * - 編集モード（[swipeEnabled] = false）では [pageIndex] のカードだけをそのまま表示する。
 * - 現在のページ位置は右端の [StackDotIndicator] に出す。
 *
 * v2.2.0:
 * - 外側のサイズを「members 全体の最大幅・最大高さ」に揃え（大きい方基準）、
 *   ページを切り替えても枠・ドット位置が動かない。
 * - ページ描画コンテナを clipToBounds() で切るので、スライド中のカードが枠の外の
 *   他のウィジェット（時計・音楽プレーヤー等）に重ならない。
 * - ドラッグ進行度に応じて現在ページはスライドしながらフェードアウト＋わずかに縮小、
 *   次のページは反対側からフェードイン＋わずかに拡大する。
 *
 * v2.2.2:
 * - 各ページを枠の固定制約で描き、カード背景を持つウィジェットは背景ごと枠いっぱいに
 *   広がり、中身は歪めず中央揃えのまま描かれる（[LocalStackPageFill]）。
 *
 * v2.2.3（クラッシュ緊急修正）:
 * - 1回の計測パスでは各 child を必ず1回だけ measure() する。
 * - 子へ渡す制約は Constraints.Infinity を使わず、親の上限（無限なら画面寸法）で必ずクランプする。
 * - 再計測要求は構成・設定が変わったときだけなので、無限再計測ループは起きない。
 *
 * v2.2.4（枠とカードの完全同期）:
 * - 基準計測（[StackPageFillMode.NATURAL]）では各メンバーを「基準幅（既定幅）・等倍」で測り、
 *   基準の高さだけを state に1回だけ記録する。
 * - 描画（[StackPageFillMode.FILL]）の枠サイズは、その基準値に各メンバーの
 *   幅比（widthPercent / 基準幅）・高さ比（heightPercent / 100）・カードサイズ比
 *   （cardScalePercent / 100）を掛けて毎回その場で計算する。
 *   リサイズ中にメンバーの設定（override 済みの値）を渡しても基準キーは変わらないため、
 *   再計測は走らず、枠とカード背景が即座に一緒に伸び縮みする（解放後も同じ式で同じサイズ）。
 */
@Composable
internal fun StackPagesHost(
    members: List<EffectiveWidget>,
    pageIndex: Int,
    onPageChange: (Int) -> Unit,
    swipeEnabled: Boolean,
    modifier: Modifier = Modifier,
    landscape: Boolean = false,
    /**
     * v2.2.6: 通知の件数・内容など、カードの自然な高さを変える表示状態のキー。
     * 変わったらスタックの基準サイズを再計測する。
     */
    contentRevision: Any? = null,
    content: @Composable (EffectiveWidget) -> Unit
) {
    if (members.isEmpty()) return
    val safeIndex = pageIndex.coerceIn(0, members.size - 1)
    var offsetPx by remember { mutableFloatStateOf(0f) }
    var heightPx by remember { mutableIntStateOf(0) }
    var settleJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val latestMembers = rememberUpdatedState(members)
    val latestIndex = rememberUpdatedState(safeIndex)
    val latestOnPageChange = rememberUpdatedState(onPageChange)
    val latestSwipeEnabled = rememberUpdatedState(swipeEnabled && members.size >= 2)
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current

    /**
     * v2.2.6: ページ送り・戻りのアニメーション。跳ね返りのない減衰バネ（DampingRatioNoBouncy）に
     * 指を離したときの速度を渡し、急な加速・減速や不自然なバネ感を出さない。
     */
    suspend fun settleOffset(from: Float, to: Float, initialVelocity: Float) {
        val anim = Animatable(from)
        anim.animateTo(
            targetValue = to,
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = 520f.motionStiffness(),
                visibilityThreshold = 0.5f
            ),
            initialVelocity = initialVelocity
        ) { offsetPx = value }
    }

    // v2.2.4: メンバーごとの「基準幅・等倍での高さ」（px）。
    var baseSpec by remember { mutableStateOf<StackBaseSpec?>(null) }
    val baseRequest = remember { StackBaseRequest() }

    LaunchedEffect(safeIndex, members.size) {
        settleJob?.cancel()
        settleJob = null
        if (offsetPx != 0f) offsetPx = 0f
    }

    // 符号が変わったときだけ再コンポーズする（毎フレームの再コンポーズを避ける）。
    val dragDirection by remember {
        derivedStateOf {
            when {
                offsetPx < 0f -> 1
                offsetPx > 0f -> -1
                else -> 0
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .onSizeChanged { if (it.height > 0) heightPx = it.height }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (!latestSwipeEnabled.value || heightPx <= 0) return@awaitEachGesture
                    // v2.2.6: 進行中のページ送りアニメーションがあれば止め、いまの位置を指の操作へ引き継ぐ。
                    //   （指を動かさず離した場合も、下の判定で続き／元の位置への戻りを自然に決める）
                    settleJob?.cancel()
                    settleJob = null
                    val velocityTracker = VelocityTracker()
                    velocityTracker.addPosition(down.uptimeMillis, down.position)
                    var lockedVertical = false
                    var abandoned = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        velocityTracker.addPosition(change.uptimeMillis, change.position)
                        if (!change.pressed || change.changedToUpIgnoreConsumed()) break
                        if (!lockedVertical) {
                            val dx = change.position.x - down.position.x
                            val dy = change.position.y - down.position.y
                            if (abs(dx) < viewConfiguration.touchSlop && abs(dy) < viewConfiguration.touchSlop) {
                                continue
                            }
                            // 縦方向に十分な角度のときだけ縦スワイプとして引き受ける。
                            // 横寄りなら何も消費せず、通知カードの左右スワイプなど子へ任せる。
                            if (abs(dy) > abs(dx) * VERTICAL_LOCK_RATIO && !change.isConsumed) {
                                lockedVertical = true
                            } else {
                                abandoned = true
                                break
                            }
                        }
                        if (lockedVertical) {
                            if (change.isConsumed) {
                                abandoned = true
                                break
                            }
                            val dy = change.positionChange().y
                            change.consume()
                            val h = heightPx.toFloat().coerceAtLeast(1f)
                            // 指の動きに 1:1 で追従させる（指が上へ動いたらカードも上へ）。
                            offsetPx = (offsetPx + dy).coerceIn(-h, h)
                        }
                    }
                    val h = heightPx.toFloat().coerceAtLeast(1f)
                    val current = offsetPx
                    if (!lockedVertical && current == 0f) return@awaitEachGesture
                    // 手を離した（またはアニメーション中に触れて止めた）ときの速度（px/秒）。
                    val velocityY = if (lockedVertical && !abandoned) {
                        runCatching { velocityTracker.calculateVelocity().y }
                            .getOrDefault(0f)
                            .coerceIn(-MAX_FLING_VELOCITY, MAX_FLING_VELOCITY)
                    } else {
                        0f
                    }
                    val threshold = h * SWIPE_THRESHOLD_FRACTION
                    val count = latestMembers.value.size.coerceAtLeast(1)
                    val goNext = count >= 2 && (
                        current <= -threshold || (current < 0f && velocityY <= -FLING_THRESHOLD)
                        )
                    val goPrev = count >= 2 && (
                        current >= threshold || (current > 0f && velocityY >= FLING_THRESHOLD)
                        )
                    if (goNext != goPrev) {
                        val target = if (goNext) -h else h
                        val nextIndex = if (goNext) {
                            (latestIndex.value + 1) % count
                        } else {
                            (latestIndex.value - 1 + count) % count
                        }
                        settleJob = scope.launch {
                            settleOffset(current, target, velocityY)
                            // v2.2.6: ページの切り替えとオフセットのリセットを同じスナップショットで
                            //   行い、切り替え完了時に位置が飛ばない（1フレームだけズレない）ようにする。
                            Snapshot.withMutableSnapshot {
                                latestOnPageChange.value(nextIndex)
                                offsetPx = 0f
                            }
                        }
                    } else if (current != 0f) {
                        // 閾値未満のキャンセルは、指の速度を引き継いだ減衰バネで自然に元の位置へ戻す。
                        settleJob = scope.launch {
                            settleOffset(current, 0f, velocityY)
                        }
                    }
                }
            }
    ) {
        // v2.2.3: 子へ渡す最大サイズ。Constraints.Infinity は使わず、親が無限のときだけ
        //   画面寸法へフォールバックする（BoxWithConstraints / fillMaxHeight の安全のため）。
        val capWidth = if (constraints.maxWidth == Constraints.Infinity) {
            with(density) { configuration.screenWidthDp.dp.roundToPx() }.coerceAtLeast(1)
        } else {
            constraints.maxWidth
        }
        val capHeight = if (constraints.maxHeight == Constraints.Infinity) {
            with(density) { configuration.screenHeightDp.dp.roundToPx() }.coerceAtLeast(1)
        } else {
            constraints.maxHeight
        }
        val baseKey = StackBaseKey(
            members = members.map { it.id to it.config.fontScalePercent },
            capWidth = capWidth,
            capHeight = capHeight,
            landscape = landscape,
            contentRevision = contentRevision
        )
        val validBase = baseSpec?.takeIf { it.key == baseKey }
        val pageMode = if (validBase != null) StackPageFillMode.FILL else StackPageFillMode.NATURAL

        // v2.2.4: メンバーの設定から、枠サイズに掛ける倍率を求める。
        //   幅比 = widthPercent / 向き別の基準幅、高さ比 = heightPercent / 100、
        //   カードサイズ比 = cardScalePercent / 100。基準幅比は 1.0 のとき、
        //   単体カードの見た目（既定の幅）と同じになる。
        fun widthRatioOf(member: EffectiveWidget): Float {
            val baseline = LayoutConfig.defaultWidthFor(member.id, landscape).coerceAtLeast(1f)
            return (member.config.widthPercent / baseline).coerceIn(0.1f, 8f)
        }
        fun heightRatioOf(member: EffectiveWidget): Float =
            (member.config.heightPercent / 100f).coerceIn(0.25f, 4f)
        fun cardScaleOf(member: EffectiveWidget): Float =
            (member.config.cardScalePercent / 100f).coerceIn(0.25f, 3f)

        // 枠幅は幅設定からそのまま決まる（各カードの幅割合の最大値 × 上限幅）。
        val frameWidthPx = members
            .maxOf { widgetCardWidthFraction(it.id, it.config.widthPercent) * capWidth }
            .roundToInt()
            .coerceIn(1, capWidth)
        // 枠高さは、基準計測で得た高さ × 幅比 × 高さ比 × カードサイズ比 の最大値。
        val frameHeightPx = if (validBase != null) {
            members.maxOf { member ->
                val base = validBase.heights[member.id] ?: 0
                base * widthRatioOf(member) * heightRatioOf(member) * cardScaleOf(member)
            }.roundToInt().coerceIn(1, capHeight)
        } else {
            0
        }

        val currentMember = members[safeIndex.coerceIn(0, members.size - 1)]
        val neighborMember = when (dragDirection) {
            1 -> if (members.size >= 2) members[(safeIndex + 1) % members.size] else null
            -1 -> if (members.size >= 2) members[(safeIndex - 1 + members.size) % members.size] else null
            else -> null
        }
        val currentId = currentMember.id
        val neighborId = neighborMember?.id
        val memberIds = members.map { it.id }
        Layout(
            // v2.2.0: スライド中のカードをスタック枠の外へはみ出させない（他のウィジェットに重ねない）。
            //   StackDotIndicator はこの Layout の兄弟なので切られない。
            modifier = Modifier.clipToBounds(),
            content = {
                // v2.2.0: 表示するのは現在ページと（ドラッグ中の）隣ページだけで、それ以外は画面外へ退避する。
                members.forEach { member ->
                    val role = when (member.id) {
                        currentId -> StackPageRole.CURRENT
                        neighborId -> StackPageRole.NEIGHBOR
                        else -> StackPageRole.HIDDEN
                    }
                    Box(
                        modifier = Modifier
                            .then(
                                if (role == StackPageRole.HIDDEN) {
                                    Modifier.clearAndSetSemantics {}
                                } else {
                                    Modifier
                                }
                            )
                            .graphicsLayer {
                                val h = heightPx.toFloat().coerceAtLeast(1f)
                                // バネ確定時のオーバーシュートは描画値では ±h にクランプして、
                                // 進行度（alpha・scale）が逆戻りしないようにする。
                                val renderOffset = offsetPx.coerceIn(-h, h)
                                val progress = (abs(renderOffset) / h).coerceIn(0f, 1f)
                                // v2.2.6: フェードの進行をなめらかな曲線（smoothstep）にして、
                                //   指の動きに合わせた自然なクロスフェードにする。
                                val eased = progress * progress * (3f - 2f * progress)
                                when (role) {
                                    StackPageRole.CURRENT -> {
                                        // スライドしながら消えていく。
                                        translationY = renderOffset
                                        alpha = (1f - eased).coerceIn(0f, 1f)
                                        val s = 1f - 0.03f * eased
                                        scaleX = s
                                        scaleY = s
                                    }
                                    StackPageRole.NEIGHBOR -> {
                                        // 反対側からスライドしながらフェードインする。
                                        val entering = if (renderOffset <= 0f) {
                                            renderOffset + h
                                        } else {
                                            renderOffset - h
                                        }
                                        translationY = entering
                                        alpha = eased.coerceIn(0f, 1f)
                                        val s = 1f - 0.03f * (1f - eased)
                                        scaleX = s
                                        scaleY = s
                                    }
                                    StackPageRole.HIDDEN -> {
                                        translationY = 0f
                                        alpha = 0f
                                        scaleX = 1f
                                        scaleY = 1f
                                    }
                                }
                            }
                    ) {
                        // v2.2.3: いまのパス（基準サイズ計測 / 計算した枠で描画）をカード描画へ伝える。
                        //   FILL のときだけカード背景ごとスタックの枠いっぱいに広がる。
                        CompositionLocalProvider(LocalStackPageFill provides pageMode) {
                            content(member)
                        }
                    }
                }
            }
        ) { measurables, constraints ->
            // v2.2.3: 1回の計測パスでは、すべての Measurable を必ず1回だけ measure() する。
            // - FILL（基準計測済み）: 計算した枠を constraints の範囲へクランプした
            //   Constraints.fixed(fw, fh) で1回だけ measure() して中央配置。
            // - NATURAL（基準未計測）: 上限付きの制約で1回だけ基準サイズを測り、高さを記録。
            //   記録は計測ブロック内で state を書かず、コルーチンで次のフレームへ1回だけ反映する。
            // どちらのパスも子へ渡す制約は必ず上限内にクランプし、Constraints.Infinity は使わない。
            val maxWLimit = if (constraints.maxWidth == Constraints.Infinity) {
                capWidth
            } else {
                minOf(capWidth, constraints.maxWidth)
            }
            val maxHLimit = if (constraints.maxHeight == Constraints.Infinity) {
                capHeight
            } else {
                minOf(capHeight, constraints.maxHeight)
            }
            val minW = constraints.minWidth.coerceIn(0, maxWLimit)
            val minH = constraints.minHeight.coerceIn(0, maxHLimit)
            if (validBase != null) {
                // 計算済みの枠（上限内にクランプ）。全メンバーを1回ずつ計測して中央配置。
                val fw = frameWidthPx.coerceIn(minW, maxWLimit)
                val fh = frameHeightPx.coerceIn(minH, maxHLimit)
                val fixedConstraints = Constraints.fixed(fw, fh)
                val placeables = measurables.map { it.measure(fixedConstraints) }
                layout(fw, fh) {
                    placeables.forEachIndexed { index, placeable ->
                        val id = memberIds.getOrNull(index)
                        val visible = id == currentId || id == neighborId
                        if (visible) {
                            placeable.place(
                                ((fw - placeable.width) / 2).coerceAtLeast(0),
                                ((fh - placeable.height) / 2).coerceAtLeast(0)
                            )
                        } else {
                            // 非表示ページは枠の外（画面外）へ。タップやスワイプを奪わない。
                            placeable.place(-fw - placeable.width - 1, 0)
                        }
                    }
                }
            } else {
                // 基準サイズ計測: 各メンバーは「基準幅・等倍」で描かれる（NATURAL）。
                val naturalConstraints = Constraints(
                    minWidth = 0,
                    maxWidth = maxWLimit,
                    minHeight = 0,
                    maxHeight = maxHLimit
                )
                val placeables = measurables.map { it.measure(naturalConstraints) }
                val heights = HashMap<WidgetId, Int>(members.size)
                var measuredMaxH = 0
                placeables.forEachIndexed { index, placeable ->
                    val member = members.getOrNull(index)
                    val id = memberIds.getOrNull(index)
                    if (member != null && id != null) {
                        heights[id] = placeable.height
                        val scaled = (placeable.height * widthRatioOf(member) *
                            heightRatioOf(member) * cardScaleOf(member)).roundToInt()
                        if (scaled > measuredMaxH) measuredMaxH = scaled
                    }
                }
                val outW = frameWidthPx.coerceIn(minW, maxWLimit)
                val outH = measuredMaxH.coerceIn(minH, maxHLimit)
                // measure ブロックでは state を書かず、次のフレームで基準サイズを確定してもらう。
                val request = StackBaseSpec(baseKey, heights)
                if (baseRequest.last != request) {
                    baseRequest.last = request
                    scope.launch { baseSpec = request }
                }
                layout(outW, outH) {
                    placeables.forEachIndexed { index, placeable ->
                        val id = memberIds.getOrNull(index)
                        val visible = id == currentId || id == neighborId
                        if (visible) {
                            placeable.place(
                                ((outW - placeable.width) / 2).coerceAtLeast(0),
                                ((outH - placeable.height) / 2).coerceAtLeast(0)
                            )
                        } else {
                            placeable.place(-outW - placeable.width - 1, 0)
                        }
                    }
                }
            }
        }
        StackDotIndicator(
            count = members.size,
            currentIndex = safeIndex,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 2.dp)
        )
    }
}
