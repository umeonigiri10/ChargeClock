package com.umeonigiri.chargescreensaver.ui.widgets

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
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
import androidx.compose.ui.zIndex
import com.umeonigiri.chargescreensaver.data.EffectiveWidget
import com.umeonigiri.chargescreensaver.data.StackMergeTarget
import com.umeonigiri.chargescreensaver.data.WidgetCapabilities
import com.umeonigiri.chargescreensaver.data.WidgetConfig
import com.umeonigiri.chargescreensaver.data.WidgetId
import com.umeonigiri.chargescreensaver.data.WidgetRegistry
import com.umeonigiri.chargescreensaver.data.WidgetStack
import com.umeonigiri.chargescreensaver.ui.AppIcons
import com.umeonigiri.chargescreensaver.ui.FloatingBounds
import com.umeonigiri.chargescreensaver.ui.FloatingDismissHandle
import com.umeonigiri.chargescreensaver.ui.FloatingHideEdge
import com.umeonigiri.chargescreensaver.ui.FloatingPanelDismiss
import com.umeonigiri.chargescreensaver.ui.LocalNotificationBottomLimitPx
import com.umeonigiri.chargescreensaver.ui.LocalNotificationViewportCapPx
import com.umeonigiri.chargescreensaver.ui.motionMillis
import com.umeonigiri.chargescreensaver.ui.motionStiffness
import com.umeonigiri.chargescreensaver.ui.handleSlidesHorizontally
import com.umeonigiri.chargescreensaver.ui.rememberFloatingSafeEdges
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Custom の自由配置キャンバス（v2.0.0、v2.0.1 でドラッグ配置、v2.0.2 で横画面・サイズ変更、
 * v2.0.3 でスナップガイド・クイックパネル・非表示ウィジェットの目印に対応）。
 *
 * 配置は画面（キャンバス）の幅・高さに対する割合（%）で保存した値を使う。
 *  - `positionXPercent`: 画面幅に対する中心の割合（null なら中央）
 *  - `positionYPercent`: 画面上端からの割合（null なら上から順に自動で積む）
 *  横画面（[FreeCanvasOrientation.LANDSCAPE]）では `positionXPercentLandscape` /
 *  `positionYPercentLandscape` を使う。
 *
 * 編集モード（[editMode] が true かつ [onMoveWidget] があるとき）:
 *  - ウィジェットを**タップ**すると選択状態になる（枠が強調され、下部にクイックパネルが出る）。
 *  - **選択中のウィジェットは、指を置いて動かした瞬間にドラッグ**できる（長押し不要）。
 *    未選択のウィジェットは長押し→ドラッグで移動し始める。
 *  - ドラッグ中は、画面中央・画面端・他のウィジェットの中心/端に吸着し（[snapEnabled]）、
 *    揃ったガイド線を表示する。
 *  - 選択中ウィジェットの**右辺・下辺・右下のハンドル**をドラッグするか、下部クイックパネルの
 *    −／＋ で、幅（[WidgetConfig.widthPercent]）と高さ（[WidgetConfig.heightPercent]）を
 *    それぞれ独立して変えられる。[onResizeWidget] はハンドル用（連続値）。
 *  - クイックパネルでは、文字サイズ・幅・高さ・透明度・左/中央/右の整列・重なり順（背面へ/前面へ）・
 *    表示 ON/OFF・初期値へリセットもできる。[onUpdateWidget] で [WidgetConfig] を直接更新する。
 *  - v2.1.1: 非表示のウィジェットは編集キャンバスにも描かない（表示 ON のパーツだけを描く）。
 *    非表示のパーツは編集モード上部の「＋」から追加して表示 ON にできる。
 *  - 通常表示（editMode = false）では操作層自体を置かないため、誤って動くことはない。
 *  - 画面外へはみ出さないように制限する（ウィジェットが完全に画面内に収まる範囲）。
 *  - ウィジェット同士の重なりは許容する（重なり順は Custom の並び順＝描画順）。
 */
@Composable
fun FreeWidgetCanvas(
    widgets: List<EffectiveWidget>,
    modifier: Modifier = Modifier,
    editMode: Boolean = false,
    orientation: FreeCanvasOrientation = FreeCanvasOrientation.PORTRAIT,
    snapEnabled: Boolean = true,
    onBeginEdit: (() -> Unit)? = null,
    onMoveWidget: ((WidgetId, Int, Int) -> Unit)? = null,
    /** v2.1.1: 右辺・下辺・右下ハンドルの連続値（幅%・高さ%・カード全体スケール%）を受け取る。 */
    onResizeWidget: ((WidgetId, Float, Float, Float) -> Unit)? = null,
    onUpdateWidget: ((WidgetId, (WidgetConfig) -> WidgetConfig) -> Unit)? = null,
    onBringToFront: ((WidgetId) -> Unit)? = null,
    onSendToBack: ((WidgetId) -> Unit)? = null,
    /**
     * v2.0.8: 編集モード中に、ウィジェットの中身を縦スワイプでスクロールさせるための処理。
     *
     * 長押しせずに指を縦へ動かしたとき、このラムダが呼ばれる（引数は「スクロール量（px）。
     * 正＝指を上へ動かした＝下の方を読む方向」）。スクロールを受け付けたウィジェットは true を返す
     * （通知カードなど）。v2.0.5 で通知カードがキャンバス上のウィジェットになってから、編集モードの
     * 操作層（タップ選択・長押しドラッグ）が縦スワイプも吸ってしまい、編集モード中は通知リストを
     * スクロールできなくなっていた（依頼「通知カードをスクロールして下を見ることができなくなってる」）。
     */
    onEditScroll: ((WidgetId, Float) -> Boolean)? = null,
    /**
     * v2.1.13: 非編集モード（インライン／閲覧プレビュー）でカードをタップしたときの通知。
     * プレビューからカードの設定へ直接移動するために使う。
     */
    onWidgetTap: ((WidgetId) -> Unit)? = null,
    /**
     * v2.1.13: 編集モードのカード設定シートから「レイアウト編集で詳細設定を開く」を押したときの通知。
     * プレビューを閉じてレイアウト編集画面の対応カテゴリーへ移動するために使う。
     */
    onOpenWidgetSettings: ((WidgetId) -> Unit)? = null,
    /**
     * v2.1.17: この向きのウィジェットスタック（重ねて合体したカードの組）。
     * 空なら従来どおり、すべてのカードを単体として配置・描画する。
     */
    stacks: List<WidgetStack> = emptyList(),
    /** v2.1.17: 「カードを重ねて合体（スタック）」が ON か。OFF のときはドロップで合体しない。 */
    stackEnabled: Boolean = true,
    /** v2.1.17: スタック枠をドラッグして動かしたときの位置（スタック ID, 中心 X %, 上端 Y %）。 */
    onMoveStack: ((String, Int, Int) -> Unit)? = null,
    /** v2.1.17: 単体カードを相手の上へドロップして合体する（編集モードのみ）。 */
    onMergeDrop: ((WidgetId, StackMergeTarget) -> Unit)? = null,
    /** v2.1.17: スタックから外して単体カードへ戻す（分離）。 */
    onDetachFromStack: ((WidgetId) -> Unit)? = null,
    /** v2.1.17: 「カードを重ねて合体（スタック）」の ON/OFF を切り替える。 */
    onToggleStackEnabled: (() -> Unit)? = null,
    /**
     * v2.0.10: スクロールする中身（通知リスト）の表示高さの上限（px）。
     * キャンバスでは設定位置（%）から残りの高さを計算して上限にする。
     */
    notificationViewportMaxPx: Float = Float.MAX_VALUE,
    /**
     * v2.2.6: スタックの基準サイズ再計測に使う、表示内容の状態キー。
     * 通知の件数・内容（[com.umeonigiri.chargescreensaver.ui.notificationStackRevisionKey]）など、
     * カードの自然な高さを変える状態を渡す。変わったらスタックの枠サイズを測り直す。
     */
    stackContentRevision: Any? = null,
    content: @Composable (WidgetId, WidgetConfig) -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    val mergeHighlight = MaterialTheme.colorScheme.tertiary
    val isLandscape = orientation == FreeCanvasOrientation.LANDSCAPE
    val hapticFeedback = LocalHapticFeedback.current
    val appContext = LocalContext.current
    BoxWithConstraints(modifier = modifier) {
        val density = LocalDensity.current
        val widthPx = constraints.maxWidth
        val heightPx = constraints.maxHeight
        val measured = remember { mutableStateMapOf<WidgetId, IntSize>() }
        // v2.0.7: 右下ハンドルのドラッグ中は、保存を待たずにここへ連続値を持って
        //   その場で描画を更新する（指の動きに遅延なく追従させるため）。
        val resizeOverrides = remember { mutableStateMapOf<WidgetId, CardSizeOverride>() }
        val gapPx = with(density) { 10.dp.toPx() }
        val snapThresholdPx = with(density) { 14.dp.toPx() }
        var drag by remember { mutableStateOf<WidgetDragState?>(null) }
        // v2.1.17: スタック枠のドラッグ状態と、スタックごとの実測サイズ・現在のページ位置。
        var stackDrag by remember { mutableStateOf<StackDragState?>(null) }
        val stackMeasured = remember { mutableStateMapOf<String, IntSize>() }
        val stackPageIndices = remember { mutableStateMapOf<String, Int>() }
        var selectedId by remember { mutableStateOf<WidgetId?>(null) }
        // v2.0.5: 選択中ウィジェットがクイックパネルに隠れすぎないよう、パネルの高さを実測して
        //   下端に出すと重なる場合は選択中ウィジェットの上へ出す。
        // v2.1.13: クイックパネル自体をドラッグで移動できるよう、位置と大きさを状態で持つ。
        //   位置は縦画面・横画面それぞれで専用の prefs に保存する（既存のレイアウトデータは触らない）。
        var panelSize by remember { mutableStateOf(IntSize.Zero) }
        // v2.1.14: クイックパネル位置はカード（widgetId）× 画面方向ごとに保存・復元する。
        //   選択中カードが変わったら、そのカード用の保存位置（未保存なら null＝既定位置）を読み直す。
        var panelFraction by remember(orientation, selectedId) {
            mutableStateOf(
                selectedId?.let { id ->
                    QuickPanelPositionStore.load(appContext, id, isLandscape)?.let { (x, y) -> x to y }
                }
            )
        }
        // ドラッグで今置いた位置は、カードと重なっていてもユーザーの選択として尊重する。
        var panelFractionUserSet by remember(orientation, selectedId) { mutableStateOf(false) }
        var panelDragActive by remember { mutableStateOf(false) }
        var panelDragStartLeft by remember { mutableFloatStateOf(0f) }
        var panelDragStartTop by remember { mutableFloatStateOf(0f) }
        var panelDragDx by remember { mutableFloatStateOf(0f) }
        var panelDragDy by remember { mutableFloatStateOf(0f) }
        // v2.4.0: クイックパネルも上下左右へ勢いよく投げると画面端へ隠れる（投げ消し）。
        //   隠れた側の画面端の小さなつまみをタップ／内側スワイプで戻す。
        val panelScope = rememberCoroutineScope()
        var panelHiddenEdge by remember { mutableStateOf<FloatingHideEdge?>(null) }
        // v2.4.1: 投げ消し後に隠れた側の画面端に出るつまみを、端に沿ってドラッグで動かした位置
        //   （端ごとの中心 px）。編集モードを抜ける・別のカードを選ぶ・位置を初期状態に戻すでリセットする。
        val panelHandleCenters = remember { mutableStateMapOf<FloatingHideEdge, Float>() }
        val panelAnimX = remember { Animatable(0f) }
        val panelAnimY = remember { Animatable(0f) }
        var panelBusy by remember { mutableStateOf(false) }
        var panelJob by remember { mutableStateOf<Job?>(null) }
        var panelPosSynced by remember(orientation, selectedId) { mutableStateOf(false) }
        var panelRestCenter by remember { mutableStateOf(Offset.Zero) }
        // キャンバスは上端の安全域を外しているので、上だけはインカメ・ステータスバーを避ける。
        val panelSafeTopPx = rememberFloatingSafeEdges().top
        // v2.1.12: 大きな編集メニューを折りたためるようにする。
        // v2.1.17: 折りたたみ状態をカード切替でリセットしない（「展開 ▲」を押すまで閉じたまま）。
        var quickPanelMinimized by remember { mutableStateOf(false) }
        // v2.1.13: カードをタップして開く小さな設定シート（ボトムシート風）。
        var settingsSheetWidgetId by remember { mutableStateOf<WidgetId?>(null) }
        var settingsSheetShownId by remember { mutableStateOf<WidgetId?>(null) }
        LaunchedEffect(settingsSheetWidgetId) {
            if (settingsSheetWidgetId != null) {
                settingsSheetShownId = settingsSheetWidgetId
            }
        }
        LaunchedEffect(editMode) {
            if (!editMode) settingsSheetWidgetId = null
        }
        // v2.0.10: キャンバスの実際の下端（ルート座標の px）。
        // v2.1.11: 編集モード中も下部クイックパネルのぶんを空けず、キャンバスの最下部まで
        //   配置・表示できるようにした（パネルは選択中パーツと重なるとき上へ退避する）。
        var canvasBottomPx by remember { mutableFloatStateOf(Float.MAX_VALUE) }
        var canvasTopPx by remember { mutableFloatStateOf(0f) }
        val inheritedBottomLimitPx = LocalNotificationBottomLimitPx.current
        val canvasBottomLimitPx = if (canvasBottomPx < Float.MAX_VALUE) {
            canvasBottomPx.coerceAtLeast(0f)
        } else {
            Float.MAX_VALUE
        }
        val effectiveBottomLimitPx = minOf(inheritedBottomLimitPx, canvasBottomLimitPx)
        val dragEnabled = editMode && onMoveWidget != null
        val resizeEnabled = editMode && onResizeWidget != null
        val ids = widgets.map { it.id }

        // ドラッグをやめた・編集モードを抜けたら状態を捨てる。
        LaunchedEffect(dragEnabled) {
            if (!dragEnabled) {
                drag = null
                stackDrag = null
            }
        }
        LaunchedEffect(editMode, ids) {
            if (!editMode) {
                selectedId = null
                settingsSheetWidgetId = null
                quickPanelMinimized = false
            } else if (selectedId != null && selectedId !in ids) {
                selectedId = null
                settingsSheetWidgetId = null
            }
        }
        // v2.4.0: 編集モードを抜けたとき・別のカードを選んだときは、投げて隠したクイックパネルを
        //   必ず表示状態へ戻す（隠れたまま戻せなくなって詰むのを防ぐ）。
        LaunchedEffect(editMode) {
            if (!editMode) {
                panelJob?.cancel()
                panelHiddenEdge = null
                panelHandleCenters.clear()
                panelBusy = false
            }
        }
        LaunchedEffect(selectedId) {
            panelJob?.cancel()
            panelHiddenEdge = null
            panelHandleCenters.clear()
            panelBusy = false
        }
        // v2.1.14: 設定シート表示中に対象カードが非表示になった・表示対象から外れた場合、
        //   シート本体だけでなく暗幕（scrim）も必ず閉じる。
        //   widgets が「表示中のカードだけ」のリストでも、visible=false を含むリストでも同じように扱う。
        LaunchedEffect(settingsSheetWidgetId, widgets) {
            val sheetId = settingsSheetWidgetId ?: return@LaunchedEffect
            val target = widgets.firstOrNull { it.id == sheetId }
            if (target == null || !target.visible) {
                settingsSheetWidgetId = null
            }
        }

        // v2.1.24: 基礎配置（ウィジェットの索引・スタック構成・各ウィジェットとスタック枠の
        //   基本位置）の計算は FreeCanvasGeometry.kt の副作用のない純粋関数へ切り出した。
        //   基礎データ（widgets / stacks / 計測値 / キャンバス寸法 / 向き）が変わったときだけ
        //   再計算し、drag・stackDrag・resizeOverrides・selectedId などの状態更新だけでは
        //   作り直さない。計測値は SnapshotStateMap のスナップショットを remember のキーにして、
        //   変化を確実に拾う。
        val measuredSnapshot = measured.toMap()
        val stackMeasuredSnapshot = stackMeasured.toMap()
        // v2.1.17: 表示中のウィジェットだけで構成されるスタックを集める。
        //   一時的に表示中のメンバーが1枚だけ（例：音楽が止まっていて音楽カードが非表示）でも
        //   スタックの位置に留めて描く（1枚だけならドット・スワイプなしの単体表示）。
        val stackLayout = remember(widgets, stacks) {
            buildFreeCanvasStackLayout(widgets, stacks)
        }
        val widgetById = stackLayout.widgetById
        val activeStacks = stackLayout.activeStacks
        val stackMemberIds = stackLayout.stackMemberIds
        val stackByMember = stackLayout.stackByMember
        val stackAnchor = stackLayout.stackAnchor
        // v2.1.25: 通知が0件になって通知ウィジェットがスタックから外れるなど、表示中の
        //   メンバーが減ったときは、保存しているページ番号（stackPageIndices）を現在の
        //   メンバー範囲（0..members.lastIndex）へ補正して state に書き戻す。
        //   ページ番号が範囲外のまま残ると、通知が再び届いてメンバーが増えたときに
        //   以前のページ（例：通知カード）が初期表示されてしまうため。
        //   例：ニュース＋通知の2枚構成で通知ページ（index = 1）を表示中に通知がすべて
        //   なくなる → ニュース1枚になるので index を 0 に補正。後から通知が届いて
        //   2枚に戻っても、ニュース（index = 0）から始まる。
        //   アクティブでなくなったスタック（メンバーが0枚）の古いページ番号もここで捨てる。
        val activeStackMemberIds = activeStacks.map { (stack, members) ->
            stack.id to members.map { it.id }
        }
        LaunchedEffect(activeStackMemberIds) {
            val activeStackIds = activeStacks.mapTo(HashSet()) { it.first.id }
            for (stackId in stackPageIndices.keys.toList()) {
                if (stackId !in activeStackIds) stackPageIndices.remove(stackId)
            }
            for ((stack, members) in activeStacks) {
                val current = stackPageIndices[stack.id] ?: continue
                val lastIndex = (members.size - 1).coerceAtLeast(0)
                val coerced = current.coerceIn(0, lastIndex)
                if (coerced != current) {
                    stackPageIndices[stack.id] = coerced
                }
            }
        }
        // 全ウィジェットの基本位置を先に計算する（スナップの基準にも使う）。
        val geometries = remember(widgets, measuredSnapshot, widthPx, heightPx, gapPx, isLandscape) {
            computeWidgetGeometries(
                widgets = widgets,
                measured = measuredSnapshot,
                widthPx = widthPx,
                heightPx = heightPx,
                gapPx = gapPx,
                isLandscape = isLandscape
            )
        }
        // スタック枠の基本位置（スタック位置 % と実測サイズから計算）。
        val stackGeometries = remember(activeStacks, stackMeasuredSnapshot, widthPx, heightPx) {
            computeStackGeometries(
                activeStacks = activeStacks,
                stackMeasured = stackMeasuredSnapshot,
                widthPx = widthPx,
                heightPx = heightPx
            )
        }
        // 単体カードどうしのスナップ・合体判定では、スタック内メンバーの元の位置を候補から外す。
        val snapGeometries = remember(geometries, stackMemberIds) {
            computeSnapGeometries(geometries, stackMemberIds)
        }
        // pointerInput のラムダは再コンポーズで作り直されないことがあるので、最新値は state 経由で読む。
        val latestGeometries = rememberUpdatedState(geometries)
        val latestSnapGeometries = rememberUpdatedState(snapGeometries)
        val latestStackGeometries = rememberUpdatedState(stackGeometries)
        val latestSnapEnabled = rememberUpdatedState(snapEnabled)
        val latestOnMove = rememberUpdatedState(onMoveWidget)
        val latestOnMoveStack = rememberUpdatedState(onMoveStack)
        val latestOnMergeDrop = rememberUpdatedState(onMergeDrop)
        val latestStackEnabled = rememberUpdatedState(stackEnabled)
        val latestOnBeginEdit = rememberUpdatedState(onBeginEdit)
        val latestOnEditScroll = rememberUpdatedState(onEditScroll)
        // v2.1.18: 単体カード・スタック内カードのどちらのリサイズハンドルからも使う。
        val latestResizeCallback = rememberUpdatedState(onResizeWidget)

        // v2.2.4: スタック内のカードで幅・高さの −/＋ を押したときも、同じ比率を
        //   スタックの他メンバーへ反映して、枠とカード背景を一緒に伸び縮みさせる。
        val stackAwareUpdateWidget: ((WidgetId, (WidgetConfig) -> WidgetConfig) -> Unit)? =
            onUpdateWidget?.let { cb ->
                { id, transform ->
                    val entry = stackByMember[id]
                    val baseCfg = entry?.second?.firstOrNull { it.id == id }?.config
                    if (entry == null || baseCfg == null || entry.second.size <= 1) {
                        cb(id, transform)
                    } else {
                        val newCfg = runCatching { transform(baseCfg) }.getOrNull()
                        if (newCfg == null) {
                            cb(id, transform)
                        } else {
                            val widthChanged = newCfg.widthPercent != baseCfg.widthPercent
                            val heightChanged = newCfg.heightPercent != baseCfg.heightPercent
                            val rW = if (widthChanged) {
                                (newCfg.widthPercent / baseCfg.widthPercent.coerceAtLeast(1f))
                                    .takeIf { it.isFinite() && it > 0f } ?: 1f
                            } else 1f
                            val rH = if (heightChanged) {
                                (newCfg.heightPercent / baseCfg.heightPercent.coerceAtLeast(1f))
                                    .takeIf { it.isFinite() && it > 0f } ?: 1f
                            } else 1f
                            // 選択したカードへはそのまま transform を適用
                            cb(id, transform)
                            if (widthChanged || heightChanged) {
                                for (other in entry.second) {
                                    if (other.id == id) continue
                                    val otherId = other.id
                                    cb(otherId) { otherCfg ->
                                        otherCfg.copy(
                                            widthPercent = if (widthChanged) {
                                                WidgetConfig.clampWidth(otherCfg.widthPercent * rW)
                                            } else {
                                                otherCfg.widthPercent
                                            },
                                            heightPercent = if (heightChanged) {
                                                WidgetConfig.clampHeight(otherCfg.heightPercent * rH)
                                            } else {
                                                otherCfg.heightPercent
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

        // v2.0.10: キャンバスの実際の下端を実測（余白を含まない中身の領域）。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    val bounds = coords.boundsInRoot()
                    if (bounds.bottom > 0f) {
                        if (bounds.bottom != canvasBottomPx) canvasBottomPx = bounds.bottom
                        if (bounds.top != canvasTopPx) canvasTopPx = bounds.top
                    }
                }
        )

        CompositionLocalProvider(
            LocalNotificationBottomLimitPx provides effectiveBottomLimitPx
        ) {
        for (widget in widgets) {
            // v2.1.17: スタックに属するウィジェットは、描画順で最初に現れるメンバーの位置で
            //   スタック枠としてまとめて描く（残りのメンバーはここでは描かない）。
            if (widget.id in stackMemberIds) {
                val entry = stackByMember[widget.id] ?: continue
                val stack = entry.first
                val members = entry.second
                if (stackAnchor[stack.id] != widget.id) continue
                val stackGeo = stackGeometries[stack.id] ?: continue
                val activeStackDrag = stackDrag?.takeIf { it.stackId == stack.id }
                val stackLeft = activeStackDrag?.left ?: stackGeo.baseLeft
                val stackTop = activeStackDrag?.top ?: stackGeo.baseTop
                val draggingStack = activeStackDrag != null
                val selectedInStack = members.firstOrNull { it.id == selectedId }
                val stackSelected = editMode && selectedInStack != null
                // v2.2.4: スタック内のカードをリサイズ中は、選んだカードの幅・高さの変化率を
                //   スタックの全メンバーへ同じ比率で掛け、枠と中のカード背景を一緒に伸び縮みさせる。
                //   ここでは描画用の設定にその比率を反映したリストを作る（保存は指を離したとき）。
                //   幅は「枠全体の等価幅（refW）」を基準にした比率で扱うので、
                //   小さいカードを大きいカードへ合体した直後でもドラッグ量と枠の変化がほぼ1:1になる。
                val stackMaxWidthFactor = members
                    .maxOf { widgetCardWidthFraction(it.id, 100f) }
                    .coerceAtLeast(0.01f)
                val stackFrameWidthStartPx = widthPx.coerceAtLeast(1) * members
                    .maxOf { widgetCardWidthFraction(it.id, it.config.widthPercent) }
                val stackRefWidthPercent = (
                    100f * stackFrameWidthStartPx /
                        (widthPx.coerceAtLeast(1) * stackMaxWidthFactor)
                    ).coerceIn(15f, 100f)
                val selectedResizeOverride = selectedInStack?.let { resizeOverrides[it.id] }
                val hostMembers = if (selectedInStack != null && selectedResizeOverride != null) {
                    val rW = (selectedResizeOverride.widthPercent / stackRefWidthPercent)
                        .takeIf { it.isFinite() && it > 0f } ?: 1f
                    val rH = (selectedResizeOverride.heightPercent / 100f)
                        .takeIf { it.isFinite() && it > 0f } ?: 1f
                    members.map { m ->
                        m.copy(
                            config = m.config.copy(
                                widthPercent = WidgetConfig.clampWidth(m.config.widthPercent * rW),
                                heightPercent = WidgetConfig.clampHeight(m.config.heightPercent * rH),
                                cardScalePercent = if (m.id == selectedInStack.id) {
                                    selectedResizeOverride.cardScalePercent
                                } else {
                                    m.config.cardScalePercent
                                }
                            )
                        )
                    }
                } else {
                    members
                }
                val storedPage = (stackPageIndices[stack.id] ?: 0).coerceIn(0, members.size - 1)
                val selectedIndex = selectedInStack?.let { sel ->
                    members.indexOfFirst { it.id == sel.id }
                } ?: -1
                val currentPage = if (editMode && selectedIndex >= 0) selectedIndex else storedPage
                val isMergeTarget = editMode && drag?.mergeTarget == StackMergeTarget.Stack(stack.id)
                val stackScale = if (draggingStack) 1.04f else 1f
                val stackBorderModifier = if (editMode) {
                    Modifier
                        .border(
                            width = when {
                                isMergeTarget -> 3.dp
                                draggingStack || stackSelected -> 2.dp
                                else -> 1.dp
                            },
                            color = when {
                                isMergeTarget -> mergeHighlight
                                draggingStack || stackSelected -> accent
                                else -> accent.copy(alpha = 0.55f)
                            },
                            shape = RoundedCornerShape(14.dp)
                        )
                        .then(
                            if (isMergeTarget) {
                                Modifier.background(
                                    mergeHighlight.copy(alpha = 0.12f),
                                    RoundedCornerShape(14.dp)
                                )
                            } else {
                                Modifier
                            }
                        )
                } else {
                    Modifier
                }
                key("stack_${stack.id}") {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(stackLeft.roundToInt(), stackTop.roundToInt()) }
                            // v2.4.5: 選択中（または移動中）のスタック本体と選択枠・ハンドルを最前面へ。
                            .zIndex(FreeCanvasZOrder.cardZIndex(stackSelected, draggingStack))
                            .testTag("freeCanvasStack_${stack.id}")
                            .onSizeChanged { stackMeasured[stack.id] = it }
                            .graphicsLayer {
                                scaleX = stackScale
                                scaleY = stackScale
                            },
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            // v2.1.21: スタックの編集操作層はカード本体と「兄弟」の重ね層に置く。
                            //   以前は StackPagesHost の modifier（＝カードの中身の祖先）に付けており、
                            //   中身の clickable が Main パスで先にタップを受け取って、編集モードでも
                            //   ニュースを開くなどカード本来の動作が発火していた。前面の兄弟に重ねれば
                            //   ヒットテストでカード本体には届かず、タップ選択・ドラッグだけが動く。
                            Box(contentAlignment = Alignment.TopCenter) {
                                StackPagesHost(
                                    members = hostMembers,
                                    pageIndex = currentPage,
                                    onPageChange = { stackPageIndices[stack.id] = it },
                                    swipeEnabled = !editMode,
                                    modifier = Modifier.then(stackBorderModifier),
                                    landscape = isLandscape,
                                    contentRevision = stackContentRevision
                                ) { member ->
                                    // v2.2.4: hostMembers にリサイズ中の比率を全メンバーへ反映済み。
                                    val shownMemberCfg = member.config
                                    // v2.1.22: プレビュー（インライン／閲覧）でカードをタップしたときは、
                                    //   カード本体の前面に重ねたタップ受け止め層が onWidgetTap を呼ぶ。
                                    //   以前はスタック枠の祖先に clickable を付けていたため、カード内部の
                                    //   clickable（ニュース・再生ボタン等）がタップを先取りして設定へ移れなかった。
                                    //   この層はタップだけを拾い、ダウンも移動も消費しないので、
                                    //   縦スワイプのページ切り替えはそのまま StackPagesHost が扱える。
                                    Box {
                                        content(member.id, shownMemberCfg)
                                        if (!editMode && onWidgetTap != null) {
                                            PreviewTapLayer(
                                                onTap = { onWidgetTap.invoke(member.id) },
                                                passThroughDrag = true,
                                                gestureKey = "stackTap_${member.id.name}",
                                                modifier = Modifier.testTag(
                                                    "freeCanvasStackTapLayer_${member.id.name}"
                                                )
                                            )
                                        }
                                    }
                                }
                                if (dragEnabled) {
                                    // 編集モードの操作層（タップ＝選択、選択中は即ドラッグ、未選択は長押し→ドラッグ）。
                                    Box(
                                        modifier = Modifier
                                            .matchParentSize()
                                            .testTag("freeCanvasStackEditLayer_${stack.id}")
                                            .pointerInput(
                                                "stack",
                                                stack.id,
                                                editMode,
                                                widthPx,
                                                heightPx,
                                                members.map { it.id }
                                            ) {
                                                if (!dragEnabled) return@pointerInput
                                                awaitEachGesture {
                                                    val down = awaitFirstDown(requireUnconsumed = false)
                                                    // v2.1.21: 操作層でダウンを消費し、下へ貫通させない。
                                                    down.consume()
                                                    val sg = latestStackGeometries.value[stack.id]
                                                        ?: return@awaitEachGesture
                                                    val memberIds = members.map { it.id }
                                                    val alreadySelected = selectedId in memberIds
                                                    if (alreadySelected) {
                                                        var draggingStackNow = false
                                                        var tappedSelected = false
                                                        var rawLeft = sg.baseLeft
                                                        var rawTop = sg.baseTop
                                                        while (true) {
                                                            val event = awaitPointerEvent()
                                                            val change = event.changes
                                                                .firstOrNull { it.id == down.id } ?: break
                                                            if (change.changedToUpIgnoreConsumed() || !change.pressed) {
                                                                // v2.1.21: 指を離すイベントも消費して下へ貫通させない。
                                                                change.consume()
                                                                tappedSelected = !draggingStackNow
                                                                break
                                                            }
                                                            if (!draggingStackNow) {
                                                                val move = change.position - down.position
                                                                if (move.getDistance() > viewConfiguration.touchSlop) {
                                                                    draggingStackNow = true
                                                                    latestOnBeginEdit.value?.invoke()
                                                                    stackDrag = StackDragState(
                                                                        stack.id, sg.baseLeft, sg.baseTop
                                                                    )
                                                                } else {
                                                                    continue
                                                                }
                                                            }
                                                            val delta = change.positionChange()
                                                            change.consume()
                                                            rawLeft = (rawLeft + delta.x)
                                                                .coerceIn(0f, sg.maxLeft)
                                                            rawTop = (rawTop + delta.y)
                                                                .coerceIn(0f, sg.maxTop)
                                                            val outcome = if (latestSnapEnabled.value) {
                                                                snapDragPosition(
                                                                    selfId = memberIds.first(),
                                                                    rawLeft = rawLeft,
                                                                    rawTop = rawTop,
                                                                    itemWidth = sg.width,
                                                                    itemHeight = sg.height,
                                                                    widthPx = widthPx,
                                                                    heightPx = heightPx,
                                                                    geometries = latestSnapGeometries.value,
                                                                    thresholdPx = snapThresholdPx
                                                                )
                                                            } else {
                                                                SnapOutcome(rawLeft, rawTop)
                                                            }
                                                            if (latestSnapEnabled.value &&
                                                                (outcome.snappedX || outcome.snappedY)
                                                            ) {
                                                                val prevGuide = stackDrag?.guideX != null ||
                                                                    stackDrag?.guideY != null
                                                                if (!prevGuide) {
                                                                    hapticFeedback.performHapticFeedback(
                                                                        HapticFeedbackType.LongPress
                                                                    )
                                                                }
                                                            }
                                                            stackDrag = StackDragState(
                                                                stack.id,
                                                                outcome.left,
                                                                outcome.top,
                                                                outcome.guideX,
                                                                outcome.guideY
                                                            )
                                                        }
                                                        if (draggingStackNow) {
                                                            val final = stackDrag?.takeIf {
                                                                it.stackId == stack.id
                                                            }
                                                            if (final != null) {
                                                                reportStackMove(
                                                                    stack.id, final.left, final.top,
                                                                    sg.width, sg.height, widthPx, heightPx,
                                                                    latestOnMoveStack.value
                                                                )
                                                            }
                                                        } else if (tappedSelected) {
                                                            settingsSheetWidgetId = selectedId
                                                                ?: memberIds.first()
                                                        }
                                                        stackDrag = null
                                                    } else {
                                                        var ended = false
                                                        var tapped = false
                                                        withTimeoutOrNull(
                                                            viewConfiguration.longPressTimeoutMillis
                                                        ) {
                                                            while (true) {
                                                                val event = awaitPointerEvent()
                                                                val change = event.changes
                                                                    .firstOrNull { it.id == down.id }
                                                                if (change == null) {
                                                                    ended = true
                                                                    break
                                                                }
                                                                if (change.changedToUpIgnoreConsumed()) {
                                                                    // v2.1.21: タップの離しも消費する（下へ貫通させない）。
                                                                    change.consume()
                                                                    ended = true
                                                                    tapped = true
                                                                    break
                                                                }
                                                                if (change.isConsumed) {
                                                                    ended = true
                                                                    break
                                                                }
                                                                val move = change.position - down.position
                                                                if (move.getDistance() > viewConfiguration.touchSlop) {
                                                                    ended = true
                                                                    break
                                                                }
                                                            }
                                                            null
                                                        }
                                                        if (!ended) {
                                                            selectedId = memberIds.first()
                                                            stackPageIndices[stack.id] = 0
                                                            latestOnBeginEdit.value?.invoke()
                                                            var rawLeft = sg.baseLeft
                                                            var rawTop = sg.baseTop
                                                            stackDrag = StackDragState(
                                                                stack.id, sg.baseLeft, sg.baseTop
                                                            )
                                                            while (true) {
                                                                val event = awaitPointerEvent()
                                                                val change = event.changes
                                                                    .firstOrNull { it.id == down.id } ?: break
                                                                if (change.changedToUpIgnoreConsumed()) {
                                                                    change.consume()
                                                                    break
                                                                }
                                                                val delta = change.positionChange()
                                                                change.consume()
                                                                rawLeft = (rawLeft + delta.x)
                                                                    .coerceIn(0f, sg.maxLeft)
                                                                rawTop = (rawTop + delta.y)
                                                                    .coerceIn(0f, sg.maxTop)
                                                                val outcome = if (latestSnapEnabled.value) {
                                                                    snapDragPosition(
                                                                        selfId = memberIds.first(),
                                                                        rawLeft = rawLeft,
                                                                        rawTop = rawTop,
                                                                        itemWidth = sg.width,
                                                                        itemHeight = sg.height,
                                                                        widthPx = widthPx,
                                                                        heightPx = heightPx,
                                                                        geometries = latestSnapGeometries.value,
                                                                        thresholdPx = snapThresholdPx
                                                                    )
                                                                } else {
                                                                    SnapOutcome(rawLeft, rawTop)
                                                                }
                                                                if (latestSnapEnabled.value &&
                                                                    (outcome.snappedX || outcome.snappedY)
                                                                ) {
                                                                    val prevGuide =
                                                                        stackDrag?.guideX != null ||
                                                                            stackDrag?.guideY != null
                                                                    if (!prevGuide) {
                                                                        hapticFeedback.performHapticFeedback(
                                                                            HapticFeedbackType.LongPress
                                                                        )
                                                                    }
                                                                }
                                                                stackDrag = StackDragState(
                                                                    stack.id,
                                                                    outcome.left,
                                                                    outcome.top,
                                                                    outcome.guideX,
                                                                    outcome.guideY
                                                                )
                                                                if (!change.pressed) break
                                                            }
                                                            val final = stackDrag?.takeIf {
                                                                it.stackId == stack.id
                                                            }
                                                            if (final != null) {
                                                                reportStackMove(
                                                                    stack.id, final.left, final.top,
                                                                    sg.width, sg.height, widthPx, heightPx,
                                                                    latestOnMoveStack.value
                                                                )
                                                            }
                                                            stackDrag = null
                                                        } else if (tapped) {
                                                            selectedId = memberIds.first()
                                                            stackPageIndices[stack.id] = 0
                                                        }
                                                    }
                                                }
                                            }
                                    )
                                }
                            }
                        }
                        // v2.1.18: スタック内の選択中カードにも、単体カードと同じ
                        //   右辺・下辺・右下のドラッグリサイズハンドルを出す。
                        //   選択中カードの widthPercent / heightPercent / cardScalePercent に反映する。
                        if (editMode && resizeEnabled && selectedInStack != null) {
                            val memberId = selectedInStack.id
                            val memberCaps = WidgetRegistry.capabilities(memberId)
                            if (memberCaps.canAdjustWidth || memberCaps.canAdjustHeight) {
                                val edgeThresholdPx = with(density) { 6.dp.toPx() }
                                val memberNearRight =
                                    stackGeo.baseLeft + stackGeo.width >= widthPx - edgeThresholdPx
                                val memberNearBottom =
                                    stackGeo.baseTop + stackGeo.height >= heightPx - edgeThresholdPx
                                // v2.2.4: 指を離したとき、ドラッグの比率（枠全体を基準にした値）を
                                //   スタックの全メンバーへ同じ比率で反映して保存する。
                                val resizeCb = onResizeWidget
                                val stackResizeCallback = rememberUpdatedState<
                                    ((WidgetId, Float, Float, Float) -> Unit)?
                                >(
                                    { _, widthPercent, heightPercent, cardScalePercent ->
                                        val rW = (widthPercent / stackRefWidthPercent)
                                            .takeIf { it.isFinite() && it > 0f } ?: 1f
                                        val rH = (heightPercent / 100f)
                                            .takeIf { it.isFinite() && it > 0f } ?: 1f
                                        members.forEach { m ->
                                            resizeCb(
                                                m.id,
                                                WidgetConfig.clampWidth(m.config.widthPercent * rW),
                                                WidgetConfig.clampHeight(m.config.heightPercent * rH),
                                                if (m.id == memberId) cardScalePercent else m.config.cardScalePercent
                                            )
                                        }
                                    }
                                )
                                WidgetResizeHandles(
                                    widgetId = memberId,
                                    // v2.2.4: ハンドルには枠全体の等価幅・高さ 100% を渡し、
                                    //   得られる変化値を「枠全体の倍率」として使う。
                                    config = selectedInStack.config.copy(
                                        widthPercent = stackRefWidthPercent,
                                        heightPercent = 100f
                                    ),
                                    caps = memberCaps,
                                    cardHeightPx = stackMeasured[stack.id]?.height ?: stackGeo.height,
                                    nearRightEdge = memberNearRight,
                                    nearBottomEdge = memberNearBottom,
                                    widthPx = widthPx,
                                    accent = accent,
                                    resizeEnabled = resizeEnabled,
                                    resizeOverrides = resizeOverrides,
                                    latestOnBeginEdit = latestOnBeginEdit,
                                    latestResizeCallback = stackResizeCallback,
                                    onSelect = { selectedId = memberId }
                                )
                            }
                        }
                    }
                }
                continue
            }
            val cfg = widget.config
            val geo = geometries[widget.id] ?: continue
            // v2.0.10: このウィジェットの表示高さの上限（px）を設定位置から決める。
            //   - 設定位置（%の上端 anchorTop）に置いても下端まで残るなら、その残りに収める。
            //   - 設定位置が下端（キャンバスの下端）より下になるなら、
            //     本来の上限（notificationViewportMaxPx）いっぱいまで使えるようにして、
            //     はみ出した分はウィジェットが上へずれる（geometry の maxTop クランプ）。
            //   どちらも高さの実測値に依存しない値なので、レイアウトが行ったり来たりしない。
            val widgetViewportCapPx = if (effectiveBottomLimitPx >= Float.MAX_VALUE / 2f) {
                Float.MAX_VALUE
            } else {
                val chromeReservePx = with(density) { 17.dp.toPx() }
                val minCapPx = with(density) { 48.dp.toPx() }
                val usableBottom = effectiveBottomLimitPx - canvasTopPx
                val availableAtAnchor = usableBottom - geo.anchorTop - chromeReservePx
                if (availableAtAnchor >= minCapPx) {
                    minOf(notificationViewportMaxPx, availableAtAnchor)
                } else {
                    minOf(notificationViewportMaxPx, (usableBottom - chromeReservePx).coerceAtLeast(minCapPx))
                }
            }
            val activeDrag = drag?.takeIf { it.id == widget.id }
            val left = activeDrag?.left ?: geo.baseLeft
            val top = activeDrag?.top ?: geo.baseTop
            val dragging = activeDrag != null
            val selected = editMode && selectedId == widget.id
            val isMergeTarget = editMode && drag?.mergeTarget == StackMergeTarget.Widget(widget.id)
            val scale = if (dragging) 1.04f else 1f
            val caps = WidgetRegistry.capabilities(widget.id)
            // v2.1.13: 画面端に寄せたときもリサイズハンドルが画面外へ出ないよう、
            //   右端／下端に接しているときは内側へずらす。
            val edgeThresholdPx = with(density) { 6.dp.toPx() }
            val nearRightEdge = geo.baseLeft + geo.width >= widthPx - edgeThresholdPx
            val nearBottomEdge = geo.baseTop + geo.height >= heightPx - edgeThresholdPx
            // v2.0.7: ドラッグ中はローカルの連続値を即座に描画へ反映する。
            val shownCfg = resizeOverrides[widget.id]?.let { override ->
                cfg.copy(
                    widthPercent = override.widthPercent,
                    heightPercent = override.heightPercent,
                    cardScalePercent = override.cardScalePercent
                )
            } ?: cfg

            // 幅の調整は各ウィジェットの中身（音楽・ニュースカード・歌詞・テロップ）が自分の描画幅に適用する。
            // ここで幅を絞ると二重に細くなるので、配置は中心合わせだけに使う。
            key(widget.id) {
                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = left.roundToInt(),
                                y = top.roundToInt()
                            )
                        }
                        // v2.4.5: 選択中（またはドラッグ中）のカード本体と、その選択枠・
                        //   リサイズハンドル・移動バーを最前面（他のカードやスタック切替チップより手前）へ。
                        //   ハンドルはこの Box の子なので zIndex も一緒に上がり、重なったチップより先にタッチを受け取る。
                        .zIndex(FreeCanvasZOrder.cardZIndex(selected, dragging))
                        .testTag("freeCanvasWidget_${widget.id.name}")
                        .onSizeChanged { measured[widget.id] = it }
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .then(
                            if (editMode) {
                                Modifier
                                    .border(
                                        width = when {
                                            isMergeTarget -> 3.dp
                                            dragging || selected -> 2.dp
                                            else -> 1.dp
                                        },
                                        color = when {
                                            isMergeTarget -> mergeHighlight
                                            dragging || selected -> accent
                                            else -> accent.copy(alpha = 0.55f)
                                        },
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .then(
                                        if (isMergeTarget) {
                                            Modifier.background(
                                                mergeHighlight.copy(alpha = 0.12f),
                                                RoundedCornerShape(14.dp)
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                            } else {
                                Modifier
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    // 透明度・文字サイズ・カードサイズ・幅は各ウィジェットの描画（ScreensaverScreen 側）で一度だけ適用する。
                    CompositionLocalProvider(
                        LocalNotificationViewportCapPx provides widgetViewportCapPx
                    ) {
                    if (widget.visible) {
                        content(widget.id, shownCfg)
                    }
                    // v2.1.1: 非表示のウィジェットは編集キャンバスにも描かない（表示 ON のパーツだけ）。
                    //   非表示パーツは上部の「＋」から追加して表示 ON にする。
                    }
                    // v2.1.22: プレビュー（インライン／閲覧）でカードをタップしたときは、
                    //   カード本体の前面に重ねたタップ受け止め層が onWidgetTap を呼ぶ。
                    //   以前は親 Box に clickable を付けていたため、カード内部の clickable
                    //   （ニュース・再生ボタン・通知カード等）が Main パスで先にタップを消費し、
                    //   設定遷移（onWidgetTap）が動かなかった。前面の兄弟層ならカード本体に
                    //   ヒットせず、内部クリックも発火しない。
                    if (!editMode && onWidgetTap != null) {
                        PreviewTapLayer(
                            onTap = { onWidgetTap(widget.id) },
                            modifier = Modifier.testTag("freeCanvasWidgetTapLayer_${widget.id.name}")
                        )
                    }
                    if (dragEnabled) {
                        // 編集モードの操作層。ウィジェットの中身より前面に重ね、通常のタップや操作を防ぐ。
                        // v2.0.3: 「タップ＝選択」「選択中は即ドラッグ」「未選択は長押し→ドラッグ」を
                        //   1つのジェスチャーハンドラで判定する。
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .pointerInput(widget.id, editMode, widthPx, heightPx, stackMemberIds) {
                                    if (!dragEnabled) return@pointerInput
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        // v2.1.21: 操作層でダウンを消費し、下のカード本来の操作へ貫通させない。
                                        down.consume()
                                        val g = latestGeometries.value[widget.id] ?: return@awaitEachGesture
                                        val alreadySelected = selectedId == widget.id
                                        if (alreadySelected) {
                                            var dragging = false
                                            var scrolling = false
                                            var tappedSelected = false
                                            var rawLeft = g.baseLeft
                                            var rawTop = g.baseTop
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                                if (change.changedToUpIgnoreConsumed() || !change.pressed) {
                                                    // v2.1.21: 指を離すイベントも消費して下へ貫通させない。
                                                    change.consume()
                                                    tappedSelected = !dragging && !scrolling
                                                    break
                                                }
                                                if (!dragging && !scrolling) {
                                                    val move = change.position - down.position
                                                    if (move.getDistance() > viewConfiguration.touchSlop) {
                                                        // v2.0.10: 選択中のウィジェットでも、通知カードのように
                                                        //   縦にスクロールできる中身なら縦スワイプはスクロールに使う
                                                        //   （横寄りやスクロールできないウィジェットは従来どおり移動）。
                                                        val handler = latestOnEditScroll.value
                                                        if (handler != null && abs(move.y) > abs(move.x) &&
                                                            handler(widget.id, -move.y)
                                                        ) {
                                                            change.consume()
                                                            scrolling = true
                                                        } else {
                                                            dragging = true
                                                            latestOnBeginEdit.value?.invoke()
                                                            drag = WidgetDragState(widget.id, g.baseLeft, g.baseTop)
                                                        }
                                                    } else {
                                                        continue
                                                    }
                                                }
                                                if (scrolling) {
                                                    val dy = change.positionChange().y
                                                    if (dy != 0f) {
                                                        change.consume()
                                                        latestOnEditScroll.value?.invoke(widget.id, -dy)
                                                    }
                                                    continue
                                                }
                                                val delta = change.positionChange()
                                                change.consume()
                                                rawLeft = (rawLeft + delta.x).coerceIn(0f, g.maxLeft)
                                                rawTop = (rawTop + delta.y).coerceIn(0f, g.maxTop)
                                                val outcome = if (latestSnapEnabled.value) {
                                                    snapDragPosition(
                                                        selfId = widget.id,
                                                        rawLeft = rawLeft,
                                                        rawTop = rawTop,
                                                        itemWidth = g.width,
                                                        itemHeight = g.height,
                                                        widthPx = widthPx,
                                                        heightPx = heightPx,
                                                        geometries = latestSnapGeometries.value,
                                                        thresholdPx = snapThresholdPx
                                                    )
                                                } else {
                                                    SnapOutcome(rawLeft, rawTop)
                                                }
                                                val mergeTarget = if (latestStackEnabled.value &&
                                                    latestOnMergeDrop.value != null
                                                ) {
                                                    findStackMergeTarget(
                                                        draggedId = widget.id,
                                                        left = outcome.left,
                                                        top = outcome.top,
                                                        itemWidth = g.width,
                                                        itemHeight = g.height,
                                                        geometries = latestSnapGeometries.value,
                                                        stackMemberIds = stackMemberIds,
                                                        stackGeometries = latestStackGeometries.value
                                                    )
                                                } else null
                                                if (latestSnapEnabled.value &&
                                                    (outcome.snappedX || outcome.snappedY)
                                                ) {
                                                    val prevGuide = drag?.guideX != null || drag?.guideY != null
                                                    if (!prevGuide) {
                                                        hapticFeedback.performHapticFeedback(
                                                            HapticFeedbackType.LongPress
                                                        )
                                                    }
                                                }
                                                if (mergeTarget != null && mergeTarget != drag?.mergeTarget) {
                                                    hapticFeedback.performHapticFeedback(
                                                        HapticFeedbackType.LongPress
                                                    )
                                                }
                                                drag = WidgetDragState(
                                                    id = widget.id,
                                                    left = outcome.left,
                                                    top = outcome.top,
                                                    guideX = outcome.guideX,
                                                    guideY = outcome.guideY,
                                                    mergeTarget = mergeTarget
                                                )
                                            }
                                            if (dragging) {
                                                val final = drag?.takeIf { it.id == widget.id }
                                                if (final != null) {
                                                    val mergeTarget = final.mergeTarget
                                                    if (mergeTarget != null &&
                                                        latestOnMergeDrop.value != null
                                                    ) {
                                                        latestOnMergeDrop.value?.invoke(
                                                            widget.id, mergeTarget
                                                        )
                                                    } else {
                                                        reportWidgetMove(
                                                            widget.id, final.left, final.top,
                                                            g.width, g.height, widthPx, heightPx,
                                                            latestOnMove.value
                                                        )
                                                    }
                                                }
                                            } else if (tappedSelected) {
                                                // v2.1.13: 選択中のカードをもう一度タップ（移動なし）したら
                                                //   そのカードの設定シートを開く。ドラッグとタップはスロップで区別する。
                                                settingsSheetWidgetId = widget.id
                                            }
                                            drag = null
                                        } else {
                                            var ended = false
                                            var tapped = false
                                            // v2.0.8: 長押し前に指が縦へ動き、そのウィジェットの中身が
                                            //   スクロールできる場合（通知カードのリストなど）は、
                                            //   編集モード中でも離すまでそのまま縦スクロールに渡す。
                                            var scrolling = false
                                            withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                                                while (true) {
                                                    val event = awaitPointerEvent()
                                                    val change = event.changes.firstOrNull { it.id == down.id }
                                                    if (change == null) {
                                                        ended = true
                                                        break
                                                    }
                                                    if (change.changedToUpIgnoreConsumed()) {
                                                        // v2.1.21: タップの離しも消費する（下へ貫通させない）。
                                                        change.consume()
                                                        ended = true
                                                        tapped = true
                                                        break
                                                    }
                                                    if (change.isConsumed) {
                                                        ended = true
                                                        break
                                                    }
                                                    val move = change.position - down.position
                                                    if (move.getDistance() > viewConfiguration.touchSlop) {
                                                        // 長押し前に指が動いたら、タップでもドラッグでもない。
                                                        // v2.0.8: 縦方向でスクロール対応なら、
                                                        //   スクロールへ渡す（指を上へ動かす＝下を見る）。
                                                        val handler = latestOnEditScroll.value
                                                        if (handler != null && abs(move.y) > abs(move.x)) {
                                                            if (handler(widget.id, -move.y)) {
                                                                change.consume()
                                                                scrolling = true
                                                            }
                                                        }
                                                        ended = true
                                                        break
                                                    }
                                                }
                                                null
                                            }
                                            if (scrolling) {
                                                // 指が離れるまで、縦の移動をそのまま中身のスクロールへ渡す。
                                                while (true) {
                                                    val event = awaitPointerEvent()
                                                    val change = event.changes.firstOrNull { it.id == down.id }
                                                        ?: break
                                                    if (change.changedToUpIgnoreConsumed() || !change.pressed) {
                                                        change.consume()
                                                        break
                                                    }
                                                    val dy = change.positionChange().y
                                                    if (dy != 0f) {
                                                        change.consume()
                                                        latestOnEditScroll.value?.invoke(widget.id, -dy)
                                                    }
                                                }
                                            } else if (!ended) {
                                                // 長押し成立 → 選択してドラッグ開始。
                                                selectedId = widget.id
                                                latestOnBeginEdit.value?.invoke()
                                                var rawLeft = g.baseLeft
                                                var rawTop = g.baseTop
                                                drag = WidgetDragState(widget.id, g.baseLeft, g.baseTop)
                                                while (true) {
                                                    val event = awaitPointerEvent()
                                                    val change = event.changes.firstOrNull { it.id == down.id }
                                                        ?: break
                                                    if (change.changedToUpIgnoreConsumed()) {
                                                        change.consume()
                                                        break
                                                    }
                                                    val delta = change.positionChange()
                                                    change.consume()
                                                    rawLeft = (rawLeft + delta.x).coerceIn(0f, g.maxLeft)
                                                    rawTop = (rawTop + delta.y).coerceIn(0f, g.maxTop)
                                                    val outcome = if (latestSnapEnabled.value) {
                                                        snapDragPosition(
                                                            selfId = widget.id,
                                                            rawLeft = rawLeft,
                                                            rawTop = rawTop,
                                                            itemWidth = g.width,
                                                            itemHeight = g.height,
                                                            widthPx = widthPx,
                                                            heightPx = heightPx,
                                                            geometries = latestSnapGeometries.value,
                                                            thresholdPx = snapThresholdPx
                                                        )
                                                    } else {
                                                        SnapOutcome(rawLeft, rawTop)
                                                    }
                                                    val mergeTarget = if (latestStackEnabled.value &&
                                                        latestOnMergeDrop.value != null
                                                    ) {
                                                        findStackMergeTarget(
                                                            draggedId = widget.id,
                                                            left = outcome.left,
                                                            top = outcome.top,
                                                            itemWidth = g.width,
                                                            itemHeight = g.height,
                                                            geometries = latestSnapGeometries.value,
                                                            stackMemberIds = stackMemberIds,
                                                            stackGeometries = latestStackGeometries.value
                                                        )
                                                    } else null
                                                    if (latestSnapEnabled.value &&
                                                        (outcome.snappedX || outcome.snappedY)
                                                    ) {
                                                        val prevGuide =
                                                            drag?.guideX != null || drag?.guideY != null
                                                        if (!prevGuide) {
                                                            hapticFeedback.performHapticFeedback(
                                                                HapticFeedbackType.LongPress
                                                            )
                                                        }
                                                    }
                                                    if (mergeTarget != null &&
                                                        mergeTarget != drag?.mergeTarget
                                                    ) {
                                                        hapticFeedback.performHapticFeedback(
                                                            HapticFeedbackType.LongPress
                                                        )
                                                    }
                                                    drag = WidgetDragState(
                                                        id = widget.id,
                                                        left = outcome.left,
                                                        top = outcome.top,
                                                        guideX = outcome.guideX,
                                                        guideY = outcome.guideY,
                                                        mergeTarget = mergeTarget
                                                    )
                                                    if (!change.pressed) break
                                                }
                                                val final = drag?.takeIf { it.id == widget.id }
                                                if (final != null) {
                                                    val mergeTarget = final.mergeTarget
                                                    if (mergeTarget != null &&
                                                        latestOnMergeDrop.value != null
                                                    ) {
                                                        latestOnMergeDrop.value?.invoke(
                                                            widget.id, mergeTarget
                                                        )
                                                    } else {
                                                        reportWidgetMove(
                                                            widget.id, final.left, final.top,
                                                            g.width, g.height, widthPx, heightPx,
                                                            latestOnMove.value
                                                        )
                                                    }
                                                }
                                                drag = null
                                            } else if (tapped) {
                                                selectedId = widget.id
                                            }
                                        }
                                    }
                                }
                        )
                    }
                    // v2.0.3: 選択中ウィジェットの上部に「そのままドラッグで移動」の目印（移動グリップ）を出す。
                    if (selected && dragEnabled) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .offset(y = (-14).dp)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(accent),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = AppIcons.DragHandle,
                                contentDescription = "そのままドラッグで移動",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    // v2.1.1: 選択中ウィジェットの右辺・下辺・右下ハンドル。
                    // v2.1.18: スタック内カードと共通の [WidgetResizeHandles] へ切り出した。
                    if (selected && resizeEnabled && (caps.canAdjustWidth || caps.canAdjustHeight)) {
                        WidgetResizeHandles(
                            widgetId = widget.id,
                            config = cfg,
                            caps = caps,
                            cardHeightPx = geo.height,
                            nearRightEdge = nearRightEdge,
                            nearBottomEdge = nearBottomEdge,
                            widthPx = widthPx,
                            accent = accent,
                            resizeEnabled = resizeEnabled,
                            resizeOverrides = resizeOverrides,
                            latestOnBeginEdit = latestOnBeginEdit,
                            latestResizeCallback = latestResizeCallback,
                            onSelect = { selectedId = widget.id }
                        )
                    }
                }
            }
        }
        }
        // v2.1.18: スタック切り替えチップはカード本体のレイアウト高さに含めず、
        //   キャンバス全体の座標に重ねてフローティング表示する（下端配置を邪魔しない）。
        if (editMode) {
            val chipGapPx = with(density) { 6.dp.toPx() }
            for ((stack, members) in activeStacks) {
                val geo = stackGeometries[stack.id] ?: continue
                val activeStackDrag = stackDrag?.takeIf { it.stackId == stack.id }
                StackSwitchChipsOverlay(
                    stackId = stack.id,
                    members = members,
                    selectedId = selectedId,
                    stackLeft = activeStackDrag?.left ?: geo.baseLeft,
                    stackTop = activeStackDrag?.top ?: geo.baseTop,
                    cardWidth = geo.width,
                    cardHeight = geo.height,
                    gapPx = chipGapPx,
                    // v2.4.5: 選択中でないスタックのチップは選択中カード・ハンドルより背面へ。
                    //   選択中スタック自身のチップは自分のカードより上に保ち、ページ切替を操作できるようにする。
                    zIndex = FreeCanvasZOrder.stackChipsZIndex(
                        stackSelected = selectedId != null && members.any { it.id == selectedId }
                    ),
                    onSelect = { index, memberId ->
                        selectedId = memberId
                        stackPageIndices[stack.id] = index
                    }
                )
            }
        }

        // v2.0.3: ドラッグ中のスナップガイド線（揃った位置に縦・横の線を出す）。
        val currentDrag = drag
        val currentStackDrag = stackDrag
        val activeGuideX = currentDrag?.guideX ?: currentStackDrag?.guideX
        val activeGuideY = currentDrag?.guideY ?: currentStackDrag?.guideY
        if (dragEnabled && (activeGuideX != null || activeGuideY != null)) {
            activeGuideX?.let { gx ->
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .zIndex(FreeCanvasZOrder.GUIDE)
                        .offset { IntOffset(gx.roundToInt() - 1, 0) }
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(accent.copy(alpha = 0.9f))
                )
            }
            activeGuideY?.let { gy ->
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .zIndex(FreeCanvasZOrder.GUIDE)
                        .offset { IntOffset(0, gy.roundToInt() - 1) }
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(accent.copy(alpha = 0.9f))
                )
            }
        }

        // ドラッグ中の位置表示（横 %・縦 %）
        fun snapNoteOf(gx: Float?, gy: Float?): String = when {
            gx != null && gy != null -> " · スナップ中（縦横）"
            gx != null -> " · スナップ中（縦線）"
            gy != null -> " · スナップ中（横線）"
            else -> ""
        }
        val dragIndicatorText: String? = if (!dragEnabled) {
            null
        } else if (currentDrag != null) {
            val geo = geometries[currentDrag.id]
            val dragWidth = (geo?.width ?: widthPx).coerceAtLeast(1)
            val xPct = if (widthPx > 0) {
                (((currentDrag.left + dragWidth / 2f) / widthPx) * 100f)
                    .roundToInt().coerceIn(0, 100)
            } else 50
            val yPct = if (heightPx > 0) {
                ((currentDrag.top / heightPx) * 100f).roundToInt().coerceIn(0, 100)
            } else 50
            val mergeNote = if (currentDrag.mergeTarget != null) " · ここで離すと合体" else ""
            "${currentDrag.id.title}  横 ${xPct}% · 縦 ${yPct}%" +
                snapNoteOf(currentDrag.guideX, currentDrag.guideY) + mergeNote + "（指を離して配置）"
        } else if (currentStackDrag != null) {
            val geo = stackGeometries[currentStackDrag.stackId]
            val dragWidth = (geo?.width ?: widthPx).coerceAtLeast(1)
            val xPct = if (widthPx > 0) {
                (((currentStackDrag.left + dragWidth / 2f) / widthPx) * 100f)
                    .roundToInt().coerceIn(0, 100)
            } else 50
            val yPct = if (heightPx > 0) {
                ((currentStackDrag.top / heightPx) * 100f).roundToInt().coerceIn(0, 100)
            } else 50
            "スタック  横 ${xPct}% · 縦 ${yPct}%" +
                snapNoteOf(currentStackDrag.guideX, currentStackDrag.guideY) + "（指を離して配置）"
        } else {
            null
        }
        if (dragIndicatorText != null) {
            Surface(
                color = Color.Black.copy(alpha = 0.78f),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .zIndex(FreeCanvasZOrder.PANEL)
                    .padding(bottom = 6.dp)
            ) {
                Text(
                    text = dragIndicatorText,
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        } else if (editMode && selectedId != null) {
            // v2.0.3: 選択中ウィジェットのクイックパネル（サイズ・透明度・整列・重ね順・表示・リセット）。
            // v2.1.13: パネル自体をドラッグで自由に動かせるようにした（展開・折りたたみ両方）。
            //   位置は画面の幅・高さに対する中心の割合で覚え、縦横それぞれで保存する。
            val selectedWidget = widgets.firstOrNull { it.id == selectedId }
            // v2.1.17: スタック内のカードを選択中なら、位置・整列はスタック枠に対して行う。
            val selectedStackEntry = selectedId?.let { stackByMember[it] }
            val selectedGeo = if (selectedStackEntry != null) {
                stackGeometries[selectedStackEntry.first.id]
            } else {
                selectedId?.let { geometries[it] }
            }
            if (selectedWidget != null && selectedGeo != null) {
                val id = selectedWidget.id
                val panelOnMoveWidget: ((WidgetId, Int, Int) -> Unit)? =
                    if (selectedStackEntry != null) {
                        val stackId = selectedStackEntry.first.id
                        if (onMoveStack != null) {
                            { _, xPct, yPct -> onMoveStack(stackId, xPct, yPct) }
                        } else {
                            null
                        }
                    } else {
                        onMoveWidget
                    }
                val stackLabel = selectedStackEntry?.let { entry ->
                    val index = entry.second.indexOfFirst { it.id == id }
                    "スタック ${index + 1}/${entry.second.size}"
                }
                val caps = WidgetRegistry.capabilities(id)
                val panelGapPx = with(density) { 8.dp.toPx() }
                val panelBottomPadPx = with(density) { 6.dp.toPx() }
                val panelEdgePadPx = with(density) { 4.dp.toPx() }
                val measuredPanelW = if (panelSize.width > 0) {
                    panelSize.width.toFloat()
                } else {
                    widthPx.toFloat().coerceAtLeast(1f)
                }
                val measuredPanelH = if (panelSize.height > 0) {
                    panelSize.height.toFloat()
                } else {
                    with(density) { 118.dp.toPx() }
                }
                // 未移動のときの既定位置：下部中央。選択中ウィジェットと重なるなら上へ退避。
                // v2.1.14: カード（widgetId）× 画面方向ごとの保存位置と、カード切替・初期配置での重なり回避は
                //   resolveQuickPanelPlacement にまとめた（保存位置が選択中カードと重なれば自動退避位置を使う）。
                val maxPanelLeft = (widthPx - measuredPanelW).coerceAtLeast(0f)
                val maxPanelTop = (heightPx - measuredPanelH).coerceAtLeast(0f)
                val minLeft = minOf(panelEdgePadPx, maxPanelLeft)
                val maxLeftClamped = (maxPanelLeft - panelEdgePadPx).coerceAtLeast(minLeft)
                val minTop = minOf(panelEdgePadPx, maxPanelTop)
                val maxTopClamped = (maxPanelTop - panelEdgePadPx).coerceAtLeast(minTop)
                val restingPlacement = resolveQuickPanelPlacement(
                    width = widthPx.toFloat(),
                    height = heightPx.toFloat(),
                    panelWidth = measuredPanelW,
                    panelHeight = measuredPanelH,
                    fraction = panelFraction,
                    widgetLeft = selectedGeo.baseLeft,
                    widgetTop = selectedGeo.baseTop,
                    widgetWidth = selectedGeo.width.toFloat(),
                    widgetHeight = selectedGeo.height.toFloat(),
                    gap = panelGapPx,
                    edgePad = panelEdgePadPx,
                    bottomPad = panelBottomPadPx,
                    avoidOverlap = !panelFractionUserSet
                )
                val basePanelLeft = restingPlacement.left
                val basePanelTop = restingPlacement.top
                val panelBounds = FloatingBounds(
                    minLeft = minLeft,
                    minTop = minTop,
                    maxLeft = maxLeftClamped,
                    maxTop = maxTopClamped
                )
                val rawPanelLeft = if (panelDragActive) panelDragStartLeft + panelDragDx else basePanelLeft
                val rawPanelTop = if (panelDragActive) panelDragStartTop + panelDragDy else basePanelTop
                // v2.4.0: ドラッグ中は画面端を越えたぶんをゴムバンドで追従させ（端を押し出すと投げ消し）、
                //   それ以外のときは投げ消し・復帰アニメーションの位置（panelAnimX/Y）を使う。
                val (dampedLeft, dampedTop) = FloatingPanelDismiss.dragPosition(rawPanelLeft, rawPanelTop, panelBounds)
                val panelLeft = if (panelDragActive) {
                    dampedLeft
                } else if (!panelPosSynced) {
                    basePanelLeft
                } else {
                    panelAnimX.value
                }
                val panelTop = if (panelDragActive) {
                    dampedTop
                } else if (!panelPosSynced) {
                    basePanelTop
                } else {
                    panelAnimY.value
                }
                val panelMaxWidth = with(density) {
                    (widthPx - panelEdgePadPx * 2f).coerceAtLeast(1f).toDp()
                }
                // 展開時の幅は、縦画面では画面幅いっぱい近くまで使う（v2.3.11: 狭いパネルでの
                //   文字切れ・ボタンバラけを解消）。横画面は従来どおり上限幅の 88%（最小280dp）。
                val expandedPanelWidth = quickPanelExpandedWidthDp(
                    panelMaxWidthDp = panelMaxWidth.value,
                    isLandscape = isLandscape
                ).dp
                // v2.4.0: パネルの位置を基礎位置へスナップし直す（カード切替・サイズ変更・復帰完了時）。
                //   ドラッグ中・投げ消し/復帰アニメーション中・隠している間はしない。
                LaunchedEffect(
                    basePanelLeft,
                    basePanelTop,
                    measuredPanelW,
                    measuredPanelH,
                    panelHiddenEdge,
                    panelDragActive,
                    panelBusy,
                    quickPanelMinimized
                ) {
                    if (!panelDragActive && !panelBusy && panelHiddenEdge == null) {
                        panelAnimX.snapTo(basePanelLeft)
                        panelAnimY.snapTo(basePanelTop)
                        panelPosSynced = true
                        panelRestCenter = Offset(
                            basePanelLeft + measuredPanelW / 2f,
                            basePanelTop + measuredPanelH / 2f
                        )
                    }
                }
                val revealQuickPanel: () -> Unit = reveal@{
                    if (panelHiddenEdge == null) return@reveal
                    panelJob?.cancel()
                    panelBusy = true
                    panelHiddenEdge = null
                    val targetLeft = basePanelLeft
                    val targetTop = basePanelTop
                    panelJob = panelScope.launch {
                        val ms = FloatingPanelDismiss.REVEAL_ANIM_BASE_MS.motionMillis()
                        coroutineScope {
                            launch { panelAnimX.animateTo(targetLeft, tween(ms, easing = FastOutSlowInEasing)) }
                            launch { panelAnimY.animateTo(targetTop, tween(ms, easing = FastOutSlowInEasing)) }
                        }
                        panelBusy = false
                    }
                }
                val hiddenEdgeNow = panelHiddenEdge
                if (hiddenEdgeNow == null) {
                    WidgetQuickPanel(
                        widget = selectedWidget,
                        geometry = selectedGeo,
                        widthPx = widthPx,
                        heightPx = heightPx,
                        caps = caps,
                        isLandscape = isLandscape,
                        enabled = dragEnabled,
                        minimized = quickPanelMinimized,
                        onMinimizedChange = { quickPanelMinimized = it },
                        onBeginEdit = onBeginEdit,
                        onUpdateWidget = stackAwareUpdateWidget,
                        onResizeWidget = onResizeWidget,
                        onMoveWidget = panelOnMoveWidget,
                        onBringToFront = onBringToFront,
                        onSendToBack = onSendToBack,
                        onOpenSettingsSheet = { settingsSheetWidgetId = id },
                        inStack = selectedStackEntry != null,
                        stackLabel = stackLabel,
                        onDetachFromStack = if (selectedStackEntry != null && onDetachFromStack != null) {
                            {
                                onBeginEdit?.invoke()
                                onDetachFromStack.invoke(id)
                            }
                        } else {
                            null
                        },
                        onResetPanelPosition = {
                            // v2.1.14: このカード・この画面方向の保存位置を消して、既定位置へ戻す。
                            QuickPanelPositionStore.resetPosition(appContext, id, isLandscape)
                            panelJob?.cancel()
                            panelHiddenEdge = null
                            panelHandleCenters.clear()
                            panelBusy = false
                            panelPosSynced = false
                            panelFraction = null
                            panelFractionUserSet = false
                            panelDragActive = false
                            panelDragDx = 0f
                            panelDragDy = 0f
                        },
                        onPanelDragStart = {
                            panelJob?.cancel()
                            panelBusy = false
                            panelDragStartLeft = if (panelPosSynced) panelAnimX.value else basePanelLeft
                            panelDragStartTop = if (panelPosSynced) panelAnimY.value else basePanelTop
                            panelDragDx = 0f
                            panelDragDy = 0f
                            panelDragActive = true
                        },
                        onPanelDrag = { dx, dy ->
                            panelDragDx += dx
                            panelDragDy += dy
                        },
                        onPanelDragEnd = { vx, vy ->
                            val rawLeft = panelDragStartLeft + panelDragDx
                            val rawTop = panelDragStartTop + panelDragDy
                            val os = FloatingPanelDismiss.overshoot(rawLeft, rawTop, panelBounds)
                            val edge = FloatingPanelDismiss.decideFling(
                                vx = vx,
                                vy = vy,
                                dragDx = panelDragDx,
                                dragDy = panelDragDy,
                                overshoot = os,
                                density = density.density,
                                screenWidth = widthPx.toFloat(),
                                screenHeight = heightPx.toFloat()
                            )
                            val released = FloatingPanelDismiss.dragPosition(rawLeft, rawTop, panelBounds)
                            val releasedLeft = released.first
                            val releasedTop = released.second
                            val (finalLeft, finalTop) = FloatingPanelDismiss.clampPosition(rawLeft, rawTop, panelBounds)
                            panelDragActive = false
                            panelDragDx = 0f
                            panelDragDy = 0f
                            val cx = ((finalLeft + measuredPanelW / 2f) / widthPx.coerceAtLeast(1))
                                .coerceIn(0f, 1f)
                            val cy = ((finalTop + measuredPanelH / 2f) / heightPx.coerceAtLeast(1))
                                .coerceIn(0f, 1f)
                            panelFraction = cx to cy
                            panelFractionUserSet = true
                            QuickPanelPositionStore.save(appContext, id, isLandscape, cx, cy)
                            panelRestCenter = Offset(
                                finalLeft + measuredPanelW / 2f,
                                finalTop + measuredPanelH / 2f
                            )
                            panelPosSynced = true
                            panelBusy = true
                            panelJob?.cancel()
                            panelJob = panelScope.launch {
                                panelAnimX.snapTo(releasedLeft)
                                panelAnimY.snapTo(releasedTop)
                                if (edge != null) {
                                    val (hideLeft, hideTop) = FloatingPanelDismiss.hiddenPosition(
                                        edge = edge,
                                        restingLeft = finalLeft,
                                        restingTop = finalTop,
                                        panelWidth = measuredPanelW,
                                        panelHeight = measuredPanelH,
                                        screenWidth = widthPx.toFloat(),
                                        screenHeight = heightPx.toFloat(),
                                        marginPx = with(density) { FloatingPanelDismiss.HIDDEN_MARGIN_DP.dp.toPx() }
                                    )
                                    val ms = FloatingPanelDismiss.HIDE_ANIM_BASE_MS.motionMillis()
                                    coroutineScope {
                                        launch { panelAnimX.animateTo(hideLeft, tween(ms, easing = FastOutSlowInEasing)) }
                                        launch { panelAnimY.animateTo(hideTop, tween(ms, easing = FastOutSlowInEasing)) }
                                    }
                                    panelHiddenEdge = edge
                                } else {
                                    val spec = spring<Float>(
                                        dampingRatio = 0.82f,
                                        stiffness = 380f.motionStiffness()
                                    )
                                    coroutineScope {
                                        launch { panelAnimX.animateTo(finalLeft, spec) }
                                        launch { panelAnimY.animateTo(finalTop, spec) }
                                    }
                                    panelPosSynced = true
                                }
                                panelBusy = false
                            }
                        },
                        expandedWidth = expandedPanelWidth,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .zIndex(FreeCanvasZOrder.PANEL)
                            .offset { IntOffset(panelLeft.roundToInt(), panelTop.roundToInt()) }
                            .onSizeChanged { if (it.width > 0 && it.height > 0) panelSize = it }
                            .widthIn(max = panelMaxWidth)
                    )
                } else {
                    // v2.4.0: 隠れた側の画面端に控えめなつまみを出す（タップ／内側スワイプで再表示）。
                    //   上端はインカメ・ステータスバーを避けた高さ（panelSafeTopPx）に置く。
                    val handleLong = with(density) { FloatingPanelDismiss.HANDLE_LONG_DP.dp.toPx() }
                    val handleThick = with(density) { FloatingPanelDismiss.HANDLE_THICK_DP.dp.toPx() }
                    val handleInset = with(density) { FloatingPanelDismiss.HANDLE_INSET_DP.dp.toPx() }
                    val handleRect = FloatingPanelDismiss.handleRect(
                        edge = hiddenEdgeNow,
                        anchorX = panelRestCenter.x,
                        anchorY = panelRestCenter.y,
                        handleLong = handleLong,
                        handleThick = handleThick,
                        screenWidth = widthPx.toFloat(),
                        screenHeight = heightPx.toFloat(),
                        safeLeft = 0f,
                        safeTop = panelSafeTopPx,
                        safeRight = 0f,
                        safeBottom = 0f,
                        inset = handleInset,
                        // v2.4.1: ドラッグで動かした位置に置く。
                        crossCenter = panelHandleCenters[hiddenEdgeNow]
                    )
                    val moveQuickPanelHandle: (Float) -> Unit = move@{ delta ->
                        val edgeNow = panelHiddenEdge ?: return@move
                        val horizontal = edgeNow.handleSlidesHorizontally()
                        val currentCenter = if (horizontal) handleRect.left + handleRect.width / 2f else handleRect.top + handleRect.height / 2f
                        panelHandleCenters[edgeNow] = FloatingPanelDismiss.movedHandleCenter(
                            edge = edgeNow,
                            currentCenter = currentCenter,
                            alongDelta = delta,
                            handleLong = handleLong,
                            screenWidth = widthPx.toFloat(),
                            screenHeight = heightPx.toFloat(),
                            safeLeft = 0f,
                            safeTop = panelSafeTopPx,
                            safeRight = 0f,
                            safeBottom = 0f,
                            inset = handleInset
                        )
                    }
                    FloatingDismissHandle(
                        edge = hiddenEdgeNow,
                        onReveal = revealQuickPanel,
                        contentDescription = "クイックパネルを表示",
                        swipeThresholdPx = with(density) { FloatingPanelDismiss.SWIPE_RESTORE_DP.dp.toPx() },
                        tag = "quickPanelHandle",
                        onMoveAlongEdge = moveQuickPanelHandle,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .zIndex(FreeCanvasZOrder.PANEL)
                            .offset { IntOffset(handleRect.left.roundToInt(), handleRect.top.roundToInt()) }
                            .size(
                                with(density) { handleRect.width.toDp() },
                                with(density) { handleRect.height.toDp() }
                            )
                    )
                }
            }
        }

        // v2.1.13: カードをタップして開く小さな設定パネル（ボトムシート風）。
        val sheetOpen = editMode && settingsSheetWidgetId != null
        val sheetShownWidget = settingsSheetShownId?.let { id -> widgets.firstOrNull { it.id == id } }
        AnimatedVisibility(
            visible = sheetOpen,
            enter = fadeIn(tween(180.motionMillis())),
            exit = fadeOut(tween(160.motionMillis())),
            modifier = Modifier.zIndex(FreeCanvasZOrder.SHEET)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("widgetSettingsScrim")
                    .background(Color.Black.copy(alpha = 0.45f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { settingsSheetWidgetId = null }
            )
        }
        AnimatedVisibility(
            visible = sheetOpen,
            enter = slideInVertically(tween(260.motionMillis())) { it } + fadeIn(tween(200.motionMillis())),
            exit = slideOutVertically(tween(220.motionMillis())) { it } + fadeOut(tween(160.motionMillis())),
            modifier = Modifier.align(Alignment.BottomCenter).zIndex(FreeCanvasZOrder.SHEET)
        ) {
            if (sheetShownWidget != null) {
                val sheetCaps = WidgetRegistry.capabilities(sheetShownWidget.id)
                val sheetStackEntry = stackByMember[sheetShownWidget.id]
                val sheetStackLabel = sheetStackEntry?.let { entry ->
                    val index = entry.second.indexOfFirst { it.id == sheetShownWidget.id }
                    "スタック ${index + 1}/${entry.second.size}"
                }
                WidgetSettingsSheet(
                    widget = sheetShownWidget,
                    caps = sheetCaps,
                    isLandscape = isLandscape,
                    enabled = editMode && stackAwareUpdateWidget != null,
                    onBeginEdit = onBeginEdit,
                    onUpdateWidget = stackAwareUpdateWidget,
                    onOpenDetailedSettings = onOpenWidgetSettings?.let { cb ->
                        {
                            settingsSheetWidgetId = null
                            cb(sheetShownWidget.id)
                        }
                    },
                    onClose = { settingsSheetWidgetId = null },
                    inStack = sheetStackEntry != null,
                    stackLabel = sheetStackLabel,
                    // 設定シート側が onBeginEdit を呼んでから onDetachFromStack を実行する。
                    onDetachFromStack = if (sheetStackEntry != null && onDetachFromStack != null) {
                        { onDetachFromStack.invoke(sheetShownWidget.id) }
                    } else {
                        null
                    },
                    stackEnabled = stackEnabled,
                    onToggleStackEnabled = if (onToggleStackEnabled != null) {
                        {
                            onBeginEdit?.invoke()
                            onToggleStackEnabled.invoke()
                        }
                    } else {
                        null
                    },
                    maxHeight = with(density) { (heightPx * 0.82f).coerceAtLeast(1f).toDp() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                )
            }
        }
    }
}
