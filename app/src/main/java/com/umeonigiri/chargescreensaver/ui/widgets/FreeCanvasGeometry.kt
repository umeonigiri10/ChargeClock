package com.umeonigiri.chargescreensaver.ui.widgets

import androidx.compose.ui.unit.IntSize
import com.umeonigiri.chargescreensaver.data.EffectiveWidget
import com.umeonigiri.chargescreensaver.data.LayoutConfig
import com.umeonigiri.chargescreensaver.data.WidgetId
import com.umeonigiri.chargescreensaver.data.WidgetStack

/**
 * v2.1.24: 自由配置キャンバスの「基礎配置」——ウィジェット一覧の索引・スタック構成・
 * 各ウィジェット／スタック枠の基本位置（[WidgetGeometry]）——を、副作用のない純粋関数として
 * [FreeWidgetCanvas] から切り出したもの。
 *
 * ここで扱うのは widgets・stacks・計測値（[IntSize] の Map）・キャンバス寸法・向きだけ。
 * ドラッグ位置（drag / stackDrag）・リサイズ中の一時値（resizeOverrides）・選択状態（selectedId）
 * は一切参照しないので、呼び出し側が基礎データを remember のキーにしておけば、
 * ドラッグや選択の状態が変わるたびに基礎配置を作り直さずに済む。
 */

/** スタック1件と、そのうち実際に表示するメンバー（順番は widgets の並びに従う）。 */
internal typealias ActiveStackEntry = Pair<WidgetStack, List<EffectiveWidget>>

/** widgets と stacks から決まる基礎データ（ドラッグ・選択状態に依存しない）。 */
internal data class FreeCanvasStackLayout(
    val widgetById: Map<WidgetId, EffectiveWidget>,
    val activeStacks: List<ActiveStackEntry>,
    val stackMemberIds: Set<WidgetId>,
    val stackByMember: Map<WidgetId, ActiveStackEntry>,
    val stackAnchor: Map<String, WidgetId>
)

/**
 * 表示中のウィジェットとスタック構成から、スタックの索引を組み立てる（v2.1.17 のロジックを
 * そのまま切り出し）。表示中のメンバーが1枚だけ（例：音楽が止まっていて音楽カードが非表示）
 * でもスタックの位置に留めて描く。
 */
internal fun buildFreeCanvasStackLayout(
    widgets: List<EffectiveWidget>,
    stacks: List<WidgetStack>
): FreeCanvasStackLayout {
    val widgetById = widgets.associateBy { it.id }
    val activeStacks = ArrayList<ActiveStackEntry>()
    val stackMemberIds = HashSet<WidgetId>()
    for (stack in stacks) {
        val members = ArrayList<EffectiveWidget>()
        for (memberId in stack.members) {
            if (memberId in stackMemberIds) continue
            val w = widgetById[memberId] ?: continue
            if (!w.visible) continue
            if (members.any { it.id == memberId }) continue
            members.add(w)
        }
        if (members.isNotEmpty()) {
            activeStacks.add(stack to members)
            for (m in members) stackMemberIds.add(m.id)
        }
    }
    val stackByMember = HashMap<WidgetId, ActiveStackEntry>()
    for (entry in activeStacks) {
        for (m in entry.second) stackByMember[m.id] = entry
    }
    // 描画順はウィジェットの並び（重なり順）に従い、スタックは最初に現れるメンバーの位置で描く。
    val stackAnchor = HashMap<String, WidgetId>()
    for (w in widgets) {
        val entry = stackByMember[w.id] ?: continue
        if (entry.first.id !in stackAnchor) stackAnchor[entry.first.id] = w.id
    }
    return FreeCanvasStackLayout(
        widgetById = widgetById,
        activeStacks = activeStacks,
        stackMemberIds = stackMemberIds,
        stackByMember = stackByMember,
        stackAnchor = stackAnchor
    )
}

/**
 * 全ウィジェットの基本位置を計算する（v2.0.0〜v2.1.11 の式をそのまま切り出し）。
 *
 * - 位置は設定の %（未設定なら向き別の既定位置、それも無ければ上から順に積む）。
 * - 画面内へ収まるようクランプする（[WidgetGeometry.maxLeft] / [WidgetGeometry.maxTop]）。
 * - 未計測（[measured] に無い）ウィジェットは幅＝キャンバス幅・高さ＝0 として扱い、
 *   上から順に積む `cursorY` も今までどおり「高さ＋[gapPx]」ずつ進める。
 * - [WidgetGeometry.anchorTop] にはクランプ前の上端（yTop）を入れる（v2.0.10 の通知上限計算用）。
 */
internal fun computeWidgetGeometries(
    widgets: List<EffectiveWidget>,
    measured: Map<WidgetId, IntSize>,
    widthPx: Int,
    heightPx: Int,
    gapPx: Float,
    isLandscape: Boolean
): Map<WidgetId, WidgetGeometry> {
    val geometries = HashMap<WidgetId, WidgetGeometry>(widgets.size)
    var cursorY = 0f
    for (w in widgets) {
        val cfg = w.config
        val size = measured[w.id]
        val itemHeight = size?.height ?: 0
        val itemWidth = size?.width ?: widthPx
        val maxLeft = (widthPx - itemWidth).coerceAtLeast(0).toFloat()
        // v2.1.11: 編集モード中も下部クイックパネルのぶんを空けず、通常時と同じく
        //   キャンバスの最下部まで配置・ドラッグできるようにする。
        val maxTop = (heightPx - itemHeight).coerceAtLeast(0).toFloat()
        val defaultPos = LayoutConfig.defaultPosition(w.id, isLandscape)
        // v2.0.7: 向きごとの設定（widgets / landscapeWidgets）がそのまま渡されるので、
        //   ここでは位置をそのまま読む。
        val savedX = cfg.positionXPercent
        val savedY = cfg.positionYPercent
        val effectiveX = savedX ?: defaultPos?.first
        val effectiveY = savedY ?: defaultPos?.second
        val xCenter = if (effectiveX != null) {
            widthPx * (effectiveX.coerceIn(0, 100) / 100f)
        } else {
            widthPx / 2f
        }
        val yTop = if (effectiveY != null) {
            heightPx * (effectiveY.coerceIn(0, 100) / 100f)
        } else {
            cursorY
        }
        val baseLeft = (xCenter - itemWidth / 2f).coerceIn(0f, maxLeft)
        val baseTop = yTop.coerceIn(0f, maxTop)
        geometries[w.id] = WidgetGeometry(
            baseLeft = baseLeft,
            baseTop = baseTop,
            anchorTop = yTop,
            width = itemWidth,
            height = itemHeight,
            maxLeft = maxLeft,
            maxTop = maxTop
        )
        cursorY += itemHeight + gapPx
    }
    return geometries
}

/**
 * スタック枠の基本位置（スタック位置 % と実測サイズから計算）を求める。
 * 未計測のスタック枠は幅＝キャンバス幅・高さ＝0 として扱う。
 */
internal fun computeStackGeometries(
    activeStacks: List<ActiveStackEntry>,
    stackMeasured: Map<String, IntSize>,
    widthPx: Int,
    heightPx: Int
): Map<String, WidgetGeometry> {
    val stackGeometries = HashMap<String, WidgetGeometry>(activeStacks.size)
    for ((stack, _) in activeStacks) {
        val size = stackMeasured[stack.id]
        val itemHeight = size?.height ?: 0
        val itemWidth = size?.width ?: widthPx
        val maxLeft = (widthPx - itemWidth).coerceAtLeast(0).toFloat()
        val maxTop = (heightPx - itemHeight).coerceAtLeast(0).toFloat()
        val xCenter = widthPx * (stack.positionXPercent.coerceIn(0, 100) / 100f)
        val yTop = heightPx * (stack.positionYPercent.coerceIn(0, 100) / 100f)
        val baseLeft = (xCenter - itemWidth / 2f).coerceIn(0f, maxLeft)
        val baseTop = yTop.coerceIn(0f, maxTop)
        stackGeometries[stack.id] = WidgetGeometry(
            baseLeft = baseLeft,
            baseTop = baseTop,
            anchorTop = yTop,
            width = itemWidth,
            height = itemHeight,
            maxLeft = maxLeft,
            maxTop = maxTop
        )
    }
    return stackGeometries
}

/**
 * 単体カードどうしのスナップ・合体判定では、スタック内メンバーの元の位置を候補から外す。
 */
internal fun computeSnapGeometries(
    geometries: Map<WidgetId, WidgetGeometry>,
    stackMemberIds: Set<WidgetId>
): Map<WidgetId, WidgetGeometry> = geometries.filterKeys { it !in stackMemberIds }
