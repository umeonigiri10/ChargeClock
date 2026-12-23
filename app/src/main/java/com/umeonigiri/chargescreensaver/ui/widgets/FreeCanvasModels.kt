package com.umeonigiri.chargescreensaver.ui.widgets

import com.umeonigiri.chargescreensaver.data.StackMergeTarget
import com.umeonigiri.chargescreensaver.data.WidgetConfig
import com.umeonigiri.chargescreensaver.data.WidgetId
import kotlin.math.abs
import kotlin.math.roundToInt

/** ドラッグ中のウィジェット1件の状態（キャンバス座標の px）。v2.0.3 でスナップ結果も持つ。 */
internal data class WidgetDragState(
    val id: WidgetId,
    /** 実際に描く位置（画面内クランプ＋スナップ済み）。 */
    val left: Float,
    val top: Float,
    val guideX: Float? = null,
    val guideY: Float? = null,
    /** v2.1.17: いま重なっている合体先（合体可能なときだけ非 null）。 */
    val mergeTarget: StackMergeTarget? = null
)

/** v2.1.17: ドラッグ中のスタック枠1件の状態（キャンバス座標の px）。 */
internal data class StackDragState(
    val stackId: String,
    val left: Float,
    val top: Float,
    val guideX: Float? = null,
    val guideY: Float? = null
)

/** 1ウィジェットの基本位置・大きさ（v2.0.3）。スナップ計算にも使う。 */
internal data class WidgetGeometry(
    val baseLeft: Float,
    val baseTop: Float,
    /** v2.0.10: 設定位置から決まる上端（高さによる画面内クランプ前）。通知の表示高さの上限計算に使う。 */
    val anchorTop: Float,
    val width: Int,
    val height: Int,
    val maxLeft: Float,
    val maxTop: Float
)

/** スナップ計算の結果。 */
internal data class SnapOutcome(
    val left: Float,
    val top: Float,
    val guideX: Float? = null,
    val guideY: Float? = null,
    val snappedX: Boolean = false,
    val snappedY: Boolean = false
)

/**
 * ドラッグ中の位置を、中央・画面端・他のウィジェットの中心/端にマグネットスナップさせる（v2.0.3）。
 *
 * [thresholdPx] 以内の最も近い候補に吸着し、そのとき揃った線の位置（ガイド線）を返す。
 */
internal fun snapDragPosition(
    selfId: WidgetId,
    rawLeft: Float,
    rawTop: Float,
    itemWidth: Int,
    itemHeight: Int,
    widthPx: Int,
    heightPx: Int,
    geometries: Map<WidgetId, WidgetGeometry>,
    thresholdPx: Float
): SnapOutcome {
    val maxLeft = (widthPx - itemWidth).coerceAtLeast(0).toFloat()
    val maxTop = (heightPx - itemHeight).coerceAtLeast(0).toFloat()
    val clampedLeft = rawLeft.coerceIn(0f, maxLeft)
    val clampedTop = rawTop.coerceIn(0f, maxTop)

    // ---- 横方向（ウィジェットの中心 X を合わせる） ----
    // 候補: 画面中央、画面左端、画面右端、他のウィジェットの中心・左端・右端。
    var bestXLeft = clampedLeft
    var bestXGuide: Float? = null
    var bestXDiff = Float.MAX_VALUE
    val currentCenterX = clampedLeft + itemWidth / 2f
    fun considerX(targetCenterX: Float, guideX: Float) {
        val diff = abs(targetCenterX - currentCenterX)
        if (diff <= thresholdPx && diff < bestXDiff) {
            bestXDiff = diff
            bestXLeft = (targetCenterX - itemWidth / 2f).coerceIn(0f, maxLeft)
            bestXGuide = guideX
        }
    }
    considerX(widthPx / 2f, widthPx / 2f)
    considerX(0f, 0f)
    considerX(widthPx.toFloat(), widthPx.toFloat())
    for ((otherId, g) in geometries) {
        if (otherId == selfId || g.width <= 0 || g.height <= 0) continue
        val otherCenter = g.baseLeft + g.width / 2f
        considerX(otherCenter, otherCenter)
        considerX(g.baseLeft + itemWidth / 2f, g.baseLeft)
        considerX(g.baseLeft + g.width - itemWidth / 2f, g.baseLeft + g.width)
    }

    // ---- 縦方向（ウィジェットの上端 Y を合わせる） ----
    // 候補: 画面中央（ウィジェットの縦中心が画面中央）、画面上端、画面下端、他のウィジェットの上端・下端・中心。
    var bestYTop = clampedTop
    var bestYGuide: Float? = null
    var bestYDiff = Float.MAX_VALUE
    fun considerY(targetTop: Float, guideY: Float) {
        val diff = abs(targetTop - clampedTop)
        if (diff <= thresholdPx && diff < bestYDiff) {
            bestYDiff = diff
            bestYTop = targetTop.coerceIn(0f, maxTop)
            bestYGuide = guideY
        }
    }
    considerY(heightPx / 2f - itemHeight / 2f, heightPx / 2f)
    considerY(0f, 0f)
    considerY(heightPx - itemHeight.toFloat(), heightPx.toFloat())
    for ((otherId, g) in geometries) {
        if (otherId == selfId || g.width <= 0 || g.height <= 0) continue
        considerY(g.baseTop, g.baseTop)
        considerY(g.baseTop + g.height - itemHeight, g.baseTop + g.height)
        considerY(g.baseTop + g.height / 2f - itemHeight / 2f, g.baseTop + g.height / 2f)
    }

    return SnapOutcome(
        left = bestXLeft,
        top = bestYTop,
        guideX = bestXGuide,
        guideY = bestYGuide,
        snappedX = bestXGuide != null,
        snappedY = bestYGuide != null
    )
}

internal fun reportWidgetMove(
    id: WidgetId,
    left: Float,
    top: Float,
    itemWidth: Int,
    itemHeight: Int,
    widthPx: Int,
    heightPx: Int,
    onMove: ((WidgetId, Int, Int) -> Unit)?
) {
    if (onMove == null) return
    val xPct = if (widthPx > 0) {
        (((left + itemWidth / 2f) / widthPx) * 100f).roundToInt().coerceIn(0, 100)
    } else 50
    val yPct = if (heightPx > 0) {
        ((top / heightPx) * 100f).roundToInt().coerceIn(0, 100)
    } else 50
    onMove(id, xPct, yPct)
}

/** v2.1.17: ドラッグ中のスタック枠の位置（中心 X %・上端 Y %）を保存先へ返す。 */
internal fun reportStackMove(
    stackId: String,
    left: Float,
    top: Float,
    itemWidth: Int,
    itemHeight: Int,
    widthPx: Int,
    heightPx: Int,
    onMove: ((String, Int, Int) -> Unit)?
) {
    if (onMove == null) return
    val xPct = if (widthPx > 0) {
        (((left + itemWidth / 2f) / widthPx) * 100f).roundToInt().coerceIn(0, 100)
    } else 50
    val yPct = if (heightPx > 0) {
        ((top / heightPx) * 100f).roundToInt().coerceIn(0, 100)
    } else 50
    onMove(stackId, xPct, yPct)
}

/**
 * v2.1.17: ドラッグ中のカードが、合体可能な相手（単体カードまたは既存スタック）に
 * 重なっているかを判定する。
 *
 * ドラッグ中カードの中心が相手の領域に入っているか、重なり面積が小さい方の面積の
 * 半分以上なら合体候補とする。もっとも確からしい1件だけを返す。
 */
internal fun findStackMergeTarget(
    draggedId: WidgetId,
    left: Float,
    top: Float,
    itemWidth: Int,
    itemHeight: Int,
    geometries: Map<WidgetId, WidgetGeometry>,
    stackMemberIds: Set<WidgetId>,
    stackGeometries: Map<String, WidgetGeometry>
): StackMergeTarget? {
    if (itemWidth <= 0 || itemHeight <= 0) return null
    val cx = left + itemWidth / 2f
    val cy = top + itemHeight / 2f
    val draggedArea = itemWidth.toFloat() * itemHeight.toFloat()
    fun score(oLeft: Float, oTop: Float, oW: Int, oH: Int): Float {
        if (oW <= 0 || oH <= 0) return 0f
        val ix = maxOf(0f, minOf(left + itemWidth, oLeft + oW) - maxOf(left, oLeft))
        val iy = maxOf(0f, minOf(top + itemHeight, oTop + oH) - maxOf(top, oTop))
        val overlap = ix * iy
        val otherArea = oW.toFloat() * oH.toFloat()
        val ratio = overlap / minOf(draggedArea, otherArea).coerceAtLeast(1f)
        val centerInside = cx >= oLeft && cx <= oLeft + oW && cy >= oTop && cy <= oTop + oH
        return when {
            centerInside -> 1f + ratio
            ratio >= 0.5f -> ratio
            else -> 0f
        }
    }
    var best: StackMergeTarget? = null
    var bestScore = 0f
    for ((id, g) in geometries) {
        if (id == draggedId || id in stackMemberIds) continue
        val s = score(g.baseLeft, g.baseTop, g.width, g.height)
        if (s > bestScore) {
            bestScore = s
            best = StackMergeTarget.Widget(id)
        }
    }
    for ((stackId, g) in stackGeometries) {
        val s = score(g.baseLeft, g.baseTop, g.width, g.height)
        if (s > bestScore) {
            bestScore = s
            best = StackMergeTarget.Stack(stackId)
        }
    }
    return best
}

/** クイックパネルのサイズ調整の1軸（v2.0.7 で Float 対応・カードサイズ追加）。 */
internal data class SizeAxis(
    val label: String,
    val min: Int,
    val max: Int,
    val step: Int,
    val read: (WidgetConfig) -> Float,
    val write: (WidgetConfig, Float) -> WidgetConfig,
    val snap: (Float) -> Float = { it }
) {
    fun snappedDisplay(value: Float): String = "$label ${snap(value).roundToInt()}%"
}

internal val FONT_AXIS = SizeAxis(
    label = "文字",
    min = WidgetConfig.MIN_FONT_SCALE,
    max = WidgetConfig.MAX_FONT_SCALE,
    step = WidgetConfig.FONT_SCALE_STEP,
    read = { it.fontScalePercent },
    write = { cfg, v -> cfg.copy(fontScalePercent = WidgetConfig.clampFontScale(v)) },
    snap = WidgetConfig::snapFontScale
)

internal val WIDTH_AXIS = SizeAxis(
    label = "幅",
    min = WidgetConfig.MIN_WIDTH,
    max = WidgetConfig.MAX_WIDTH,
    step = WidgetConfig.WIDTH_STEP,
    read = { it.widthPercent },
    write = { cfg, v -> cfg.copy(widthPercent = WidgetConfig.clampWidth(v)) },
    snap = WidgetConfig::snapWidth
)

/** v2.1.1: 高さの軸（中身の自然な高さに対する倍率・幅とは独立）。 */
internal val HEIGHT_AXIS = SizeAxis(
    label = "高さ",
    min = WidgetConfig.MIN_HEIGHT,
    max = WidgetConfig.MAX_HEIGHT,
    step = WidgetConfig.HEIGHT_STEP,
    read = { it.heightPercent },
    write = { cfg, v -> cfg.copy(heightPercent = WidgetConfig.clampHeight(v)) },
    snap = WidgetConfig::snapHeight
)

internal val CARD_SCALE_AXIS = SizeAxis(
    label = "サイズ",
    min = WidgetConfig.MIN_CARD_SCALE,
    max = WidgetConfig.MAX_CARD_SCALE,
    step = WidgetConfig.CARD_SCALE_STEP,
    read = { it.cardScalePercent },
    write = { cfg, v -> cfg.copy(cardScalePercent = WidgetConfig.clampCardScale(v)) },
    snap = WidgetConfig::snapCardScale
)

/** 1ウィジェットのサイズ上書き（ドラッグ中のローカルプレビュー用・v2.0.7 / v2.1.1 で高さ追加）。 */
internal data class CardSizeOverride(
    val widthPercent: Float,
    val heightPercent: Float,
    val cardScalePercent: Float
)
