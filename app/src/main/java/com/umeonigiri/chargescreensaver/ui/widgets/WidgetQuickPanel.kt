package com.umeonigiri.chargescreensaver.ui.widgets

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.umeonigiri.chargescreensaver.data.EffectiveWidget
import com.umeonigiri.chargescreensaver.data.LayoutConfig
import com.umeonigiri.chargescreensaver.data.WidgetCapabilities
import com.umeonigiri.chargescreensaver.data.WidgetConfig
import com.umeonigiri.chargescreensaver.data.WidgetId
import com.umeonigiri.chargescreensaver.data.WidgetRegistry
import com.umeonigiri.chargescreensaver.ui.AppIcons
import com.umeonigiri.chargescreensaver.ui.CcColor
import com.umeonigiri.chargescreensaver.ui.LocalNotificationBottomLimitPx
import com.umeonigiri.chargescreensaver.ui.LocalNotificationViewportCapPx
import com.umeonigiri.chargescreensaver.ui.motionMillis
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * v2.1.13: クイックパネル自体をドラッグで移動するためのジェスチャー修飾子。
 * タップと誤認識しないよう detectDragGestures のスロップ判定に任せ、ドラッグ中だけ消費する。
 *
 * v2.4.0: 指を離したときの速度（px/s）も [onEnd] へ渡す。勢いよく投げたら、その方向の
 * 画面端へ隠す（投げ消し）ため。[VelocityTracker] で最後の動きを追う。
 */
@Composable
internal fun rememberPanelDragModifier(
    enabled: Boolean,
    onStart: () -> Unit,
    onDrag: (Float, Float) -> Unit,
    onEnd: (vx: Float, vy: Float) -> Unit
): Modifier {
    val latestStart = rememberUpdatedState(onStart)
    val latestDrag = rememberUpdatedState(onDrag)
    val latestEnd = rememberUpdatedState(onEnd)
    return Modifier.pointerInput(enabled) {
        if (!enabled) return@pointerInput
        val tracker = VelocityTracker()
        detectDragGestures(
            onDragStart = {
                tracker.resetTracking()
                latestStart.value()
            },
            onDragEnd = {
                val velocity = tracker.calculateVelocity()
                latestEnd.value(velocity.x, velocity.y)
            },
            onDragCancel = { latestEnd.value(0f, 0f) },
            onDrag = { change, dragAmount ->
                change.consume()
                tracker.addPosition(change.uptimeMillis, change.position)
                latestDrag.value(dragAmount.x, dragAmount.y)
            }
        )
    }
}

/**
 * 選択中ウィジェットを操作する下部のクイックパネル（v2.0.3）。
 *
 * ここだけで「文字サイズ／幅」「透明度」「左・中央・右の整列」「重なり順（背面へ／前面へ）」
 * 「表示 ON/OFF」「初期値に戻す」ができる。操作の前には [onBeginEdit] を呼んで Undo 用の
 * スナップショットを残す。
 *
 * v2.1.12: 「折りたたむ ▼」で小さな 1 行バーにたためる。
 * v2.1.13: 折りたたみ・展開を滑らかにアニメーションし、グリップ（折りたたみ中は左側の空き部分）
 * をドラッグしてパネル自体を画面内の好きな位置へ動かせる。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WidgetQuickPanel(
    widget: EffectiveWidget,
    geometry: WidgetGeometry,
    widthPx: Int,
    heightPx: Int,
    caps: WidgetCapabilities,
    isLandscape: Boolean,
    enabled: Boolean,
    /** v2.1.12: 編集メニューを小さなバーへ折りたたんでいるか。 */
    minimized: Boolean = false,
    onMinimizedChange: (Boolean) -> Unit = {},
    onBeginEdit: (() -> Unit)?,
    onUpdateWidget: ((WidgetId, (WidgetConfig) -> WidgetConfig) -> Unit)?,
    onResizeWidget: ((WidgetId, Float, Float, Float) -> Unit)?,
    onMoveWidget: ((WidgetId, Int, Int) -> Unit)?,
    onBringToFront: ((WidgetId) -> Unit)?,
    onSendToBack: ((WidgetId) -> Unit)?,
    /** v2.1.13: カード設定シートを開く。 */
    onOpenSettingsSheet: (() -> Unit)? = null,
    /** v2.1.14: クイックパネルの位置を初期状態（既定位置）に戻す。 */
    onResetPanelPosition: (() -> Unit)? = null,
    /** v2.1.17: 選択中のカードがスタックに合体中か（「スタックから外す」を出す）。 */
    inStack: Boolean = false,
    /** v2.1.17: 「スタック 1/2」のような位置表示。 */
    stackLabel: String? = null,
    /** v2.1.17: スタックから外して単体カードへ戻す。 */
    onDetachFromStack: (() -> Unit)? = null,
    onPanelDragStart: () -> Unit = {},
    onPanelDrag: (Float, Float) -> Unit = { _, _ -> },
    /** v2.4.0: 指を離したときの速度（px/s）。投げ消しの判定に使う。 */
    onPanelDragEnd: (vx: Float, vy: Float) -> Unit = { _, _ -> },
    expandedWidth: Dp = 320.dp,
    modifier: Modifier = Modifier
) {
    val id = widget.id
    val cfg = widget.config
    val canChangeConfig = enabled && onUpdateWidget != null
    val cornerRadius by animateDpAsState(
        targetValue = if (minimized) 26.dp else 18.dp,
        animationSpec = tween(240.motionMillis()),
        label = "quickPanelCorner"
    )
    val dragModifier = rememberPanelDragModifier(
        enabled = enabled,
        onStart = onPanelDragStart,
        onDrag = onPanelDrag,
        onEnd = onPanelDragEnd
    )

    fun applyConfig(transform: (WidgetConfig) -> WidgetConfig) {
        if (!canChangeConfig) return
        onBeginEdit?.invoke()
        onUpdateWidget?.invoke(id, transform)
    }

    Surface(
        // v2.3.11: 不透明寄りの地色（98%）。背後にあるスタック切替チップ（1 ニュースカード等）と
        //   重なっても、パネルの文字が透けて読みにくくならないようにする。
        color = CcColor.QuickPanelSurface.copy(alpha = 0.98f),
        shape = RoundedCornerShape(cornerRadius),
        // v2.1.13: パネルの余白をタップしても下のカードを選択してしまわないよう受け止める。
        // v2.1.14: テスト用のタグを付ける（見た目・操作は不変）。
        modifier = modifier
            .testTag("quickPanel")
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {}
    ) {
        AnimatedContent(
            targetState = minimized,
            transitionSpec = {
                (
                    fadeIn(tween(180.motionMillis())) +
                        expandVertically(tween(240.motionMillis()), expandFrom = Alignment.Top)
                    ) togetherWith (
                    fadeOut(tween(140.motionMillis())) +
                        shrinkVertically(tween(200.motionMillis()), shrinkTowards = Alignment.Top)
                    ) using SizeTransform(clip = false) { _, _ -> tween(240.motionMillis()) }
            },
            label = "quickPanelContent"
        ) { isMinimized ->
            if (isMinimized) {
                // v2.1.12: 折りたたみ中。ウィジェット名・「折りたたみ中」・「展開 ▲」の小さな 1 行バー。
                // v2.1.13: 左側の余白と名前の部分がドラッグ領域（折りたたみボタンはタップ専用のまま）。
                Row(
                    modifier = Modifier
                        .testTag("quickPanelMinimizedBar")
                        .padding(start = 8.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(50))
                            .then(dragModifier)
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.DragHandle,
                            contentDescription = "ドラッグでクイックパネルを移動",
                            tint = Color.White.copy(alpha = 0.75f),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = id.title,
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Text(
                            text = "折りたたみ中",
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 84.dp)
                        )
                    }
                    QuickTextChip(
                        text = "展開 ▲",
                        onClick = { onMinimizedChange(false) }
                    )
                }
            } else {
                // v2.3.11: 縦画面の狭い幅でも文字切れ・ボタンのバラけ・背後チップとの重なりが起きないよう、
                //   展開パネルを作り直した。
                //   - ヘッダー行に「グリップ・カード名・スタック位置・折りたたむ▼」をまとめ、本文の幅を潰さない。
                //   - サイズ調整軸と操作チップは固定幅の横スクロールではなく FlowRow で折り返す
                //     （ラベルが途中で切れない・どのボタンも潰れない）。
                //   - 地色は不透明寄り（98%）にして、背後にあるスタック切替チップと重なっても読めるようにする。
                Column(
                    modifier = Modifier
                        .testTag("quickPanelExpanded")
                        .width(expandedWidth)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  // v2.3.11: パネルが縦に大きくなりすぎないよう、タップ領域の下限を 48dp → 40dp に詰める
                  //   （ラベルは読める大きさのまま、全ボタンを折り返して見せる）。
                  CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 40.dp) {
                    // ヘッダー: ドラッググリップ・タイトル（＋スタック位置）・折りたたむ
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp, 40.dp)
                                .clip(CircleShape)
                                .then(dragModifier),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = AppIcons.DragHandle,
                                contentDescription = "ドラッグでクイックパネルを移動",
                                tint = Color.White.copy(alpha = 0.7f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(1.dp)
                        ) {
                            Text(
                                text = id.title,
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (stackLabel != null) {
                                Text(
                                    text = stackLabel,
                                    color = Color.White.copy(alpha = 0.65f),
                                    fontSize = 10.sp,
                                    maxLines = 1
                                )
                            }
                        }
                        QuickTextChip(
                            text = "折りたたむ ▼",
                            onClick = { onMinimizedChange(true) }
                        )
                    }

                    // サイズ調整軸（文字サイズ・幅・高さ・カードサイズ・透明度）。幅に合わせて折り返す。
                    if (caps.canAdjustFontScale || caps.canAdjustWidth || caps.canAdjustHeight ||
                        caps.canAdjustCardScale || caps.canAdjustOpacity
                    ) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (caps.canAdjustFontScale) {
                                QuickAxisGroup {
                                    QuickAxisControls(
                                        axis = FONT_AXIS,
                                        value = cfg.fontScalePercent,
                                        enabled = canChangeConfig,
                                        onStep = { next -> applyConfig { FONT_AXIS.write(it, next) } }
                                    )
                                }
                            }
                            // v2.1.1: 幅・高さ・文字サイズはそれぞれ独立した軸（お互いに連動させない）。
                            if (caps.canAdjustWidth) {
                                QuickAxisGroup {
                                    QuickAxisControls(
                                        axis = WIDTH_AXIS,
                                        value = cfg.widthPercent,
                                        enabled = canChangeConfig,
                                        onStep = { next -> applyConfig { WIDTH_AXIS.write(it, next) } }
                                    )
                                }
                            }
                            if (caps.canAdjustHeight) {
                                QuickAxisGroup {
                                    QuickAxisControls(
                                        axis = HEIGHT_AXIS,
                                        value = cfg.heightPercent,
                                        enabled = canChangeConfig,
                                        onStep = { next -> applyConfig { HEIGHT_AXIS.write(it, next) } }
                                    )
                                }
                            }
                            if (caps.canAdjustCardScale) {
                                QuickAxisGroup {
                                    QuickAxisControls(
                                        axis = CARD_SCALE_AXIS,
                                        value = cfg.cardScalePercent,
                                        enabled = canChangeConfig,
                                        onStep = { next -> applyConfig { CARD_SCALE_AXIS.write(it, next) } }
                                    )
                                }
                            }
                            if (caps.canAdjustOpacity) {
                                QuickAxisGroup {
                                    QuickAxisControls(
                                        axis = OPACITY_AXIS,
                                        value = cfg.opacityPercent.toFloat(),
                                        enabled = canChangeConfig,
                                        onStep = { next -> applyConfig { OPACITY_AXIS.write(it, next) } }
                                    )
                                }
                            }
                        }
                    }

                    // 操作チップ（カード設定・整列・重なり順・表示・リセットなど）。折り返して全部見せる。
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // v2.1.13: そのカードの設定シートを開く。
                        if (onOpenSettingsSheet != null) {
                            QuickTextChip(
                                text = "カード設定",
                                onClick = onOpenSettingsSheet
                            )
                        }
                        // v2.1.17: 合体中のカードは、スタックから外して単体に戻せる。
                        if (inStack && onDetachFromStack != null) {
                            QuickTextChip(
                                text = "スタックから外す",
                                enabled = canChangeConfig || enabled,
                                onClick = onDetachFromStack
                            )
                        }
                        // 整列（左・中央・右）
                        if (enabled && onMoveWidget != null && widthPx > 0) {
                            val yPct = if (heightPx > 0) {
                                ((geometry.baseTop / heightPx) * 100f).roundToInt().coerceIn(0, 100)
                            } else 50
                            val leftPct = (((geometry.width / 2f) / widthPx) * 100f)
                                .roundToInt().coerceIn(0, 100)
                            val rightPct = (((widthPx - geometry.width / 2f) / widthPx) * 100f)
                                .roundToInt().coerceIn(0, 100)
                            fun alignTo(xPct: Int) {
                                onBeginEdit?.invoke()
                                onMoveWidget(id, xPct, yPct)
                            }
                            QuickTextChip(text = "左", onClick = { alignTo(leftPct) })
                            QuickTextChip(text = "中央", onClick = { alignTo(50) })
                            QuickTextChip(text = "右", onClick = { alignTo(rightPct) })
                        }
                        // 重なり順
                        if (enabled && onBringToFront != null) {
                            QuickTextChip(
                                text = "前面へ",
                                onClick = {
                                    onBeginEdit?.invoke()
                                    onBringToFront(id)
                                }
                            )
                        }
                        if (enabled && onSendToBack != null) {
                            QuickTextChip(
                                text = "背面へ",
                                onClick = {
                                    onBeginEdit?.invoke()
                                    onSendToBack(id)
                                }
                            )
                        }
                        if (caps.canToggleVisibility) {
                            QuickTextChip(
                                text = if (cfg.visible) "隠す" else "表示する",
                                enabled = canChangeConfig,
                                active = !cfg.visible,
                                onClick = { applyConfig { it.copy(visible = !cfg.visible) } }
                            )
                        }
                        // 初期値に戻す（v2.0.7: いまの向きの既定値へ戻す）
                        QuickTextChip(
                            text = "リセット",
                            enabled = canChangeConfig,
                            onClick = {
                                applyConfig { LayoutConfig.defaultWidgetConfig(id, isLandscape) }
                            }
                        )
                        // v2.1.14: クイックパネル自体の位置を、このカード・この画面方向の既定位置へ戻す。
                        if (onResetPanelPosition != null) {
                            QuickTextChip(
                                text = "位置を初期状態に戻す",
                                enabled = enabled,
                                onClick = onResetPanelPosition
                            )
                        }
                    }

                    if (enabled && onResizeWidget != null && (caps.canAdjustCardScale || caps.canAdjustWidth || caps.canAdjustHeight)) {
                        Text(
                            text = "右辺=幅・下辺=高さ・右下=両方でサイズ変更",
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 10.sp
                        )
                    }
                  }
                }
            }
        }
    }
}

/**
 * v2.1.13: カードをタップしたときに開く小さな設定パネル（ボトムシート風）。
 * 変更は即座に [onUpdateWidget] 経由で下書き・プレビューへ反映される。
 */
@Composable
internal fun WidgetSettingsSheet(
    widget: EffectiveWidget,
    caps: WidgetCapabilities,
    isLandscape: Boolean,
    enabled: Boolean,
    onBeginEdit: (() -> Unit)?,
    onUpdateWidget: ((WidgetId, (WidgetConfig) -> WidgetConfig) -> Unit)?,
    onOpenDetailedSettings: (() -> Unit)?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    maxHeight: Dp = 420.dp,
    /** v2.1.17: スタックに合体中か（「スタックから外す」を出す）。 */
    inStack: Boolean = false,
    stackLabel: String? = null,
    onDetachFromStack: (() -> Unit)? = null,
    /** v2.1.17: 「カードを重ねて合体（スタック）」の ON/OFF。 */
    stackEnabled: Boolean = true,
    onToggleStackEnabled: (() -> Unit)? = null
) {
    val id = widget.id
    val cfg = widget.config
    val canChangeConfig = enabled && onUpdateWidget != null

    fun applyConfig(transform: (WidgetConfig) -> WidgetConfig) {
        if (!canChangeConfig) return
        onBeginEdit?.invoke()
        onUpdateWidget?.invoke(id, transform)
    }

    Surface(
        color = CcColor.QuickPanelExpandedSurface.copy(alpha = 0.97f),
        shape = RoundedCornerShape(24.dp),
        // v2.1.13: シートの余白をタップしても後ろの scrim で閉じてしまわないよう受け止める。
        // v2.1.14: テスト用のタグを付ける。
        modifier = modifier
            .testTag("widgetSettingsSheet")
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {}
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${id.title}の設定",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = id.description,
                        color = Color.White.copy(alpha = 0.65f),
                        fontSize = 10.sp,
                        lineHeight = 14.sp
                    )
                }
                QuickTextChip(text = "閉じる", onClick = onClose)
            }
            if (caps.canAdjustFontScale || caps.canAdjustWidth || caps.canAdjustHeight ||
                caps.canAdjustCardScale || caps.canAdjustOpacity
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    // v2.1.17: 各行を全幅にし、左にラベル＋現在値（weight 1f）、右端に固定サイズの
                    //   − / ＋ ボタンを並べる。ラベルの長さに関わらずボタンが右端に一直線に揃う。
                    if (caps.canAdjustFontScale) {
                        SheetAxisRow(
                            axis = FONT_AXIS,
                            value = cfg.fontScalePercent,
                            enabled = canChangeConfig,
                            onStep = { next -> applyConfig { FONT_AXIS.write(it, next) } }
                        )
                    }
                    if (caps.canAdjustWidth) {
                        SheetAxisRow(
                            axis = WIDTH_AXIS,
                            value = cfg.widthPercent,
                            enabled = canChangeConfig,
                            onStep = { next -> applyConfig { WIDTH_AXIS.write(it, next) } }
                        )
                    }
                    if (caps.canAdjustHeight) {
                        SheetAxisRow(
                            axis = HEIGHT_AXIS,
                            value = cfg.heightPercent,
                            enabled = canChangeConfig,
                            onStep = { next -> applyConfig { HEIGHT_AXIS.write(it, next) } }
                        )
                    }
                    if (caps.canAdjustCardScale) {
                        SheetAxisRow(
                            axis = CARD_SCALE_AXIS,
                            value = cfg.cardScalePercent,
                            enabled = canChangeConfig,
                            onStep = { next -> applyConfig { CARD_SCALE_AXIS.write(it, next) } }
                        )
                    }
                    if (caps.canAdjustOpacity) {
                        SheetAxisRow(
                            axis = OPACITY_AXIS,
                            value = cfg.opacityPercent.toFloat(),
                            enabled = canChangeConfig,
                            onStep = { next -> applyConfig { OPACITY_AXIS.write(it, next) } }
                        )
                    }
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (caps.canToggleVisibility) {
                    QuickTextChip(
                        text = if (cfg.visible) "このウィジェットを隠す" else "表示する",
                        enabled = canChangeConfig,
                        active = !cfg.visible,
                        onClick = {
                            val nextVisible = !cfg.visible
                            applyConfig { it.copy(visible = nextVisible) }
                            // v2.1.14: 非表示にした時点でシートと暗幕（scrim）を閉じる。
                            //   表示対象リストからカードが消えても空の暗幕だけ残らないようにする。
                            if (!nextVisible) onClose()
                        }
                    )
                }
                QuickTextChip(
                    text = "初期値に戻す",
                    enabled = canChangeConfig,
                    onClick = { applyConfig { LayoutConfig.defaultWidgetConfig(id, isLandscape) } }
                )
            }
            // v2.1.17: 合体中のカードをスタックから外す（分離）。
            if (inStack && onDetachFromStack != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QuickTextChip(
                        text = "スタックから外す（分離）",
                        onClick = {
                            onBeginEdit?.invoke()
                            onDetachFromStack()
                        }
                    )
                    if (stackLabel != null) {
                        Text(
                            text = stackLabel,
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 10.sp
                        )
                    }
                }
            }
            // v2.1.17: 「カードを重ねて合体（スタック）」の ON/OFF をここからも切り替えられる。
            if (onToggleStackEnabled != null) {
                QuickTextChip(
                    text = if (stackEnabled) "重ねて合体 ON" else "重ねて合体 OFF",
                    active = stackEnabled,
                    onClick = onToggleStackEnabled
                )
            }
            if (onOpenDetailedSettings != null) {
                Surface(
                    onClick = onOpenDetailedSettings,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "レイアウト編集で詳細設定を開く",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = AppIcons.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

internal val OPACITY_AXIS = SizeAxis(
    label = "透明",
    min = WidgetConfig.MIN_OPACITY,
    max = WidgetConfig.MAX_OPACITY,
    step = WidgetConfig.OPACITY_STEP,
    read = { it.opacityPercent.toFloat() },
    write = { cfg, v -> cfg.copy(opacityPercent = WidgetConfig.snapOpacity(v).roundToInt()) },
    snap = { WidgetConfig.snapOpacity(it) }
)

/**
 * v2.1.17: カード設定シート用の1軸ぶんの調整行。
 * 左側にラベル＋現在値（weight 1f）、右端に固定サイズの − / ＋ ボタンを置く。
 */
@Composable
internal fun SheetAxisRow(
    axis: SizeAxis,
    value: Float,
    enabled: Boolean,
    onStep: (Float) -> Unit
) {
    val snapped = axis.snap(value)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sheetAxisRow_${axis.label}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = axis.snappedDisplay(value),
            color = Color.White.copy(alpha = 0.9f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        SizeStepButton(
            label = "−",
            enabled = enabled && snapped > axis.min,
            onClick = {
                val next = axis.snap(snapped - axis.step)
                if (next != snapped) onStep(next)
            }
        )
        SizeStepButton(
            label = "＋",
            enabled = enabled && snapped < axis.max,
            onClick = {
                val next = axis.snap(snapped + axis.step)
                if (next != snapped) onStep(next)
            }
        )
    }
}

/**
 * v2.3.11: クイックパネルの1軸ぶん（ラベル・値・−・＋）を、FlowRow の1アイテムとして
 * 折り返し可能な行にまとめる。
 */
@Composable
internal fun QuickAxisGroup(content: @Composable () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        content()
    }
}

/** 「文字 100% − ＋」のような1軸ぶんの小さな操作部（v2.0.3 / v2.0.7 Float対応）。 */
@Composable
internal fun QuickAxisControls(
    axis: SizeAxis,
    value: Float,
    enabled: Boolean,
    onStep: (Float) -> Unit
) {
    val snapped = axis.snap(value)
    Text(
        text = axis.snappedDisplay(value),
        color = Color.White.copy(alpha = 0.9f),
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium
    )
    SizeStepButton(
        label = "−",
        enabled = enabled && snapped > axis.min,
        onClick = {
            val next = axis.snap(snapped - axis.step)
            if (next != snapped) onStep(next)
        }
    )
    SizeStepButton(
        label = "＋",
        enabled = enabled && snapped < axis.max,
        onClick = {
            val next = axis.snap(snapped + axis.step)
            if (next != snapped) onStep(next)
        }
    )
}

/** クイックパネルの小さな文字チップ（v2.0.3）。 */
@Composable
internal fun QuickTextChip(
    text: String,
    enabled: Boolean = true,
    active: Boolean = false,
    onClick: () -> Unit,
    /**
     * v2.3.10: カードの上に重ねて出す用（スタック切り替えチップ）に、不透明寄りの濃い地色・
     * はっきりした縁取り・太めの文字・影を付ける。背面のカード文字と重なっても一目で読めて、
     * タップしやすい。クイックパネル内のチップ（既定 false）は従来の見た目のまま。
     */
    highContrast: Boolean = false
) {
    val accent = MaterialTheme.colorScheme.primary
    val shape = CircleShape
    val chipColor = when {
        active -> accent.copy(alpha = if (highContrast) 0.98f else 0.85f)
        enabled -> if (highContrast) Color(0xFF26262B).copy(alpha = 0.97f) else Color.White.copy(alpha = 0.16f)
        else -> Color.White.copy(alpha = 0.06f)
    }
    val chipContentColor = if (enabled) Color.White else Color.White.copy(alpha = 0.35f)
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = chipColor,
        contentColor = Color.White,
        shape = shape,
        border = if (highContrast) {
            androidx.compose.foundation.BorderStroke(
                width = 1.dp,
                color = if (active) Color.White.copy(alpha = 0.45f) else Color.White.copy(alpha = 0.38f)
            )
        } else null,
        shadowElevation = if (highContrast) 6.dp else 0.dp
    ) {
        Text(
            text = text,
            color = chipContentColor,
            fontSize = if (highContrast) 12.sp else 11.sp,
            fontWeight = if (highContrast) FontWeight.SemiBold else FontWeight.Medium,
            modifier = Modifier.padding(
                horizontal = if (highContrast) 12.dp else 10.dp,
                vertical = if (highContrast) 7.dp else 6.dp
            )
        )
    }
}

@Composable
internal fun QuickDivider() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(18.dp)
            .background(Color.White.copy(alpha = 0.2f))
    )
}

/** 選択中ウィジェットのサイズを 1 段ずつ変える小さな丸ボタン。 */
@Composable
internal fun SizeStepButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        onClick = onClick,
        enabled = enabled,
        color = if (enabled) accent.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.16f),
        contentColor = Color.White,
        shape = CircleShape,
        modifier = Modifier.size(30.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
