package com.umeonigiri.chargescreensaver.ui.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.umeonigiri.chargescreensaver.data.EffectiveWidget
import com.umeonigiri.chargescreensaver.data.WidgetCapabilities
import com.umeonigiri.chargescreensaver.data.WidgetConfig
import com.umeonigiri.chargescreensaver.data.WidgetId
import com.umeonigiri.chargescreensaver.ui.AppIcons
import kotlin.math.roundToInt

/**
 * v2.1.22: プレビュー（インライン／閲覧）でカードをタップしたときに、カード内部の
 * clickable より先にタップを受け止めて [onTap] を呼ぶ、カード前面の重ね層（BoxScope）。
 *
 * - [passThroughDrag] = false: 通常の clickable。カード本体にはヒットしないので、
 *   ニュースを開く・再生操作・通知のタップなどカード内部の動作は発火しない。
 * - [passThroughDrag] = true: スタック内カード用。ダウンも移動も消費せず、タップ
 *   （touchSlop 以内で離す）のときだけ [onTap] を呼ぶ。縦スワイプは祖先の
 *   StackPagesHost（ページ切り替え）へそのまま届く。
 */
@Composable
internal fun BoxScope.PreviewTapLayer(
    onTap: () -> Unit,
    modifier: Modifier = Modifier,
    passThroughDrag: Boolean = false,
    gestureKey: Any? = null
) {
    val latestOnTap = rememberUpdatedState(onTap)
    val tapModifier = if (passThroughDrag) {
        Modifier.pointerInput(gestureKey) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                var released = false
                var cancelled = false
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        released = true
                        break
                    }
                    val moved = (change.position - down.position).getDistance()
                    if (moved > viewConfiguration.touchSlop) {
                        cancelled = true
                        break
                    }
                }
                if (released && !cancelled) latestOnTap.value()
            }
        }
    } else {
        Modifier.clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null
        ) { latestOnTap.value() }
    }
    Box(modifier = modifier.matchParentSize().then(tapModifier))
}

/**
 * v2.1.18: 選択中ウィジェット（単体カード・スタック内の選択中カードの両方）に出す
 * 右辺・下辺・右下のドラッグリサイズハンドル。
 *
 * 右辺＝幅だけ、下辺＝高さだけ、右下＝幅と高さの両方を独立に変える。
 * 5%刻みの丸めをせず、指の動きそのままの連続値で [resizeOverrides] を更新して描画へ即座に反映し、
 * 指を離したときに [latestResizeCallback]（onResizeWidget）へ保存する。
 */
@Composable
internal fun BoxScope.WidgetResizeHandles(
    widgetId: WidgetId,
    config: WidgetConfig,
    caps: WidgetCapabilities,
    cardHeightPx: Int,
    nearRightEdge: Boolean,
    nearBottomEdge: Boolean,
    widthPx: Int,
    accent: Color,
    resizeEnabled: Boolean,
    resizeOverrides: SnapshotStateMap<WidgetId, CardSizeOverride>,
    latestOnBeginEdit: State<(() -> Unit)?>,
    latestResizeCallback: State<((WidgetId, Float, Float, Float) -> Unit)?>,
    onSelect: () -> Unit
) {
    val latestConfig = rememberUpdatedState(config)
    val latestCardHeight = rememberUpdatedState(cardHeightPx)
    val latestOnSelect = rememberUpdatedState(onSelect)
    fun resizeHandleModifier(allowWidth: Boolean, allowHeight: Boolean): Modifier =
        Modifier.pointerInput(widgetId, resizeEnabled, widthPx, allowWidth, allowHeight) {
            if (!resizeEnabled) return@pointerInput
            var startWidth = WidgetConfig.DEFAULT_WIDTH
            var startHeight = WidgetConfig.DEFAULT_HEIGHT
            var startScale = WidgetConfig.DEFAULT_CARD_SCALE
            var naturalHeightPx = 1f
            var accumulatedW = 0f
            var accumulatedH = 0f
            detectDragGestures(
                onDragStart = {
                    latestOnBeginEdit.value?.invoke()
                    val current = latestConfig.value
                    startWidth = current.widthPercent
                    startHeight = current.heightPercent
                    startScale = current.cardScalePercent.coerceAtLeast(1f)
                    val curHeightScale = current.heightScale.coerceAtLeast(0.01f)
                    naturalHeightPx = (latestCardHeight.value.coerceAtLeast(1) / curHeightScale)
                        .coerceAtLeast(1f)
                    accumulatedW = 0f
                    accumulatedH = 0f
                    latestOnSelect.value()
                },
                onDrag = { change, dragAmount ->
                    change.consume()
                    if (allowWidth) accumulatedW += dragAmount.x
                    if (allowHeight) accumulatedH += dragAmount.y
                    val newWidth = if (allowWidth && widthPx > 0) {
                        WidgetConfig.clampWidth(startWidth + accumulatedW / widthPx * 100f)
                    } else {
                        startWidth
                    }
                    val newHeight = if (allowHeight) {
                        WidgetConfig.clampHeight(
                            startHeight + accumulatedH / naturalHeightPx * 100f
                        )
                    } else {
                        startHeight
                    }
                    resizeOverrides[widgetId] = CardSizeOverride(
                        widthPercent = newWidth,
                        heightPercent = newHeight,
                        cardScalePercent = startScale
                    )
                },
                onDragEnd = {
                    val final = resizeOverrides[widgetId]
                    if (final != null) {
                        latestResizeCallback.value?.invoke(
                            widgetId,
                            final.widthPercent,
                            final.heightPercent,
                            final.cardScalePercent
                        )
                    }
                    resizeOverrides.remove(widgetId)
                    accumulatedW = 0f
                    accumulatedH = 0f
                },
                onDragCancel = {
                    resizeOverrides.remove(widgetId)
                    accumulatedW = 0f
                    accumulatedH = 0f
                }
            )
        }
    if (caps.canAdjustWidth) {
        // 右辺ハンドル（横方向だけ）
        // v2.1.12: 枠の縁にまたがる位置へ半分外へ出し、中の文字やボタンに
        //   重なりにくくした（小さいカードでも干渉しにくい）。
        // v2.1.13: カードが画面右端に接しているときは内側へずらし、
        //   ハンドルが画面外へ出ても操作できなくなるのを防ぐ。
        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .offset(x = if (nearRightEdge) (-15).dp else 8.dp)
                .size(30.dp, 46.dp)
                .then(resizeHandleModifier(allowWidth = true, allowHeight = false)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(9.dp)
                    .height(32.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
        }
    }
    if (caps.canAdjustHeight) {
        // 下辺ハンドル（縦方向だけ）
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .offset(y = if (nearBottomEdge) (-15).dp else 8.dp)
                .size(54.dp, 30.dp)
                .then(resizeHandleModifier(allowWidth = false, allowHeight = true)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .width(32.dp)
                    .height(9.dp)
                    .clip(CircleShape)
                    .background(accent)
            )
        }
    }
    if (caps.canAdjustWidth || caps.canAdjustHeight) {
        // 右下ハンドル（幅と高さの両方）
        // v2.1.13: 右端／下端に接しているときは内側に収める。
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .offset(
                    x = if (nearRightEdge) 0.dp else 10.dp,
                    y = if (nearBottomEdge) 0.dp else 10.dp
                )
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(accent)
                .then(
                    resizeHandleModifier(
                        allowWidth = caps.canAdjustWidth,
                        allowHeight = caps.canAdjustHeight
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = AppIcons.Resize,
                contentDescription = "ドラッグで幅と高さを変更",
                tint = Color.White,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

/**
 * v2.1.18: スタック切り替えチップ（`1 ニュースカード` `2 メッセージ通知`）のフローティング表示。
 *
 * カード本体のレイアウト高さには一切含めない（キャンバス全体を覆う Layout に重ねて置く）ので、
 * スタックの当たり判定・maxTop はカード本体の大きさだけで計算され、画面最下部まで配置できる。
 * チップはカードの下に余白があれば下、無ければ（カードが画面下半分にあるときなど）上へ自動退避する。
 *
 * v2.4.5: [zIndex] で重なり順を明示する（[FreeCanvasZOrder.stackChipsZIndex]）。
 * 選択中でないスタックのチップは選択中カードより背面に置き、選択中カードの
 * 選択枠・リサイズハンドル・移動バーがチップより手前でタッチを受け取れるようにする。
 */
@Composable
internal fun StackSwitchChipsOverlay(
    stackId: String,
    members: List<EffectiveWidget>,
    selectedId: WidgetId?,
    stackLeft: Float,
    stackTop: Float,
    cardWidth: Int,
    cardHeight: Int,
    gapPx: Float,
    onSelect: (Int, WidgetId) -> Unit,
    zIndex: Float = FreeCanvasZOrder.STACK_CHIPS_BEHIND
) {
    Layout(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(zIndex)
            .testTag("stackChips_$stackId"),
        content = {
            Row(
                modifier = Modifier.testTag("stackChipsRow_$stackId"),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                members.forEachIndexed { index, member ->
                    // v2.3.10: カードの上に重ねて出るため、不透明寄りで縁取りのある
                    //   はっきりしたチップにして、背面のカード文字と重なっても読めるようにする。
                    QuickTextChip(
                        text = "${index + 1} ${member.id.title}",
                        active = member.id == selectedId,
                        onClick = { onSelect(index, member.id) },
                        highContrast = true
                    )
                }
            }
        }
    ) { measurables, constraints ->
        val chips = measurables.first().measure(Constraints())
        val chipsW = chips.width
        val chipsH = chips.height
        val screenW = if (constraints.hasBoundedWidth) {
            constraints.maxWidth
        } else {
            (stackLeft + cardWidth + chipsW).roundToInt().coerceAtLeast(1)
        }
        val screenH = if (constraints.hasBoundedHeight) {
            constraints.maxHeight
        } else {
            (stackTop + cardHeight + chipsH).roundToInt().coerceAtLeast(1)
        }
        // 横はカードの中心に合わせ、画面からはみ出さないようクランプする。
        val rawX = stackLeft + cardWidth / 2f - chipsW / 2f
        val maxX = (screenW - chipsW).coerceAtLeast(0).toFloat()
        val x = rawX.coerceIn(0f, maxX)
        // 縦は下に余白があれば下、無ければ上へ自動退避する。
        val belowY = stackTop + cardHeight + gapPx
        val aboveY = stackTop - chipsH - gapPx
        val y = when {
            belowY + chipsH <= screenH -> belowY
            aboveY >= 0f -> aboveY
            // どちらにも収まらない（カードがほぼ画面いっぱい）ときは余白の広い側へ。
            (screenH - (stackTop + cardHeight)) >= stackTop ->
                belowY.coerceAtMost((screenH - chipsH).coerceAtLeast(0).toFloat())
            else -> aboveY.coerceAtLeast(0f)
        }
        layout(screenW, screenH) {
            chips.place(x.roundToInt(), y.roundToInt())
        }
    }
}
