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
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.MultiMeasureLayout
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
import com.umeonigiri.chargescreensaver.ui.LocalNotificationBottomLimitPx
import com.umeonigiri.chargescreensaver.ui.LocalNotificationViewportCapPx
import com.umeonigiri.chargescreensaver.ui.motionMillis
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * v2.0.7: カードサイズ（全体スケール）と文字サイズを分けて描画する。
 *
 *  - [cardScale]（0.25〜3.0。v2.1.6 から縮小ガード [WidgetConfig.contentLinkScale] を
 *    掛けた合計 0.15〜4.0 も受け取る。v2.4.4 から連動倍率は枠が小さいときだけ 1 未満になる）:
 *    `density` と `fontScale` の **両方** に掛ける。
 *    dp（余白・アイコン・枠）も sp（文字）も一緒に拡大縮小するので、
 *    カード全体がバランスよく大きくなる。
 *  - [fontScale]（0.30〜3.0）: `fontScale` にだけ追加で掛ける。
 *    カードの枠や幅（dp）は変えず、中の文字だけを拡大縮小する。
 *
 * これにより「カードサイズ＝中身の大きさ」「幅・高さ＝枠の寸法」「文字 −/＋＝文字サイズだけ」の
 * 役割が分かれる（v2.4.4 から幅・高さのドラッグでは中身を拡大しない）。
 */
@Composable
fun WidgetRenderScale(
    cardScale: Float,
    fontScale: Float,
    content: @Composable () -> Unit
) {
    val base = LocalDensity.current
    // v2.1.6: カードサイズ連動（contentLinkScale）を掛けた合計を渡すため、範囲を広げた。
    val safeCard = cardScale.coerceIn(0.15f, 4f)
    val safeFont = fontScale.coerceIn(0.3f, 3f)
    if (safeCard == 1f && safeFont == 1f) {
        content()
        return
    }
    val scaled = remember(base, safeCard, safeFont) {
        Density(
            density = base.density * safeCard,
            fontScale = base.fontScale * safeFont
        )
    }
    CompositionLocalProvider(LocalDensity provides scaled) {
        content()
    }
}

/**
 * v2.1.6 / v2.4.4: カードの幅・高さに連動する「中のもの」の縮小倍率（[WidgetConfig.contentLinkScale]）。
 *
 * [WidgetRenderScale] に渡す cardScale に掛ける（`cardScale * link`）。
 * v2.4.4 から link は「枠が基準より小さいときだけ縮める」値なので、拡大には使われない。
 */
@Composable
fun WidgetCardScale(
    cardScale: Float,
    fontScale: Float,
    widthRatio: Float = 1f,
    heightRatio: Float = 1f,
    content: @Composable () -> Unit
) {
    val link = WidgetConfig.contentLinkScale(widthRatio, heightRatio)
    WidgetRenderScale(
        cardScale = (cardScale * link).coerceIn(0.15f, 4f),
        fontScale = fontScale,
        content = content
    )
}

/**
 * [WidgetHeightScale] に渡す高さの倍率。
 *
 * 中の内容を link 倍で描いているので、そのまま heightRatio を渡すと高さに二重に掛かる。
 * `heightRatio / link` にすることで、枠の高さは「自然な高さ × カードサイズ比 × 高さ比」になる。
 *
 * v2.4.4: [WidgetConfig.contentLinkScale] は「枠が基準より小さいときだけ縮める」倍率に
 * なったため常に link <= heightRatio（heightRatio / link >= 1）。高さ比を 100% 未満に
 * 絞ったときは link も同じ比まで下がるので中身は縮んで枠に収まり、100% 以上のときは
 * 枠だけが高くなる（中身の拡大は「カードサイズ」で行う）。
 */
/**
 * v2.4.6: 高さ枠の倍率（[linkedHeightFrameScale] / [WidgetHeightScale]）の上限。
 *
 * 設定できる最大の高さ比 400% を、連動倍率の下限 [WidgetConfig.MIN_CONTENT_LINK_SCALE]（15%）で
 * 割った値（約 26.67 倍）。v2.4.5 までは 20 倍で頭打ちだったため、幅 15%・高さ 400% の
 * 組み合わせでは高さが本来の 400% に届かず、300% 相当で止まっていた（レビュー指摘 3）。
 * 上限を撤廃せず、設定可能範囲から導いたこの値で頭打ちにする。実際の描画高さは
 * [WidgetHeightScale] が親の制約（`constraints.maxHeight`）へ収めるので、
 * 極端な設定でも画面やキャンバスより大きくはみ出すことはない。
 */
const val MAX_FRAME_HEIGHT_SCALE: Float =
    (WidgetConfig.MAX_HEIGHT / 100f) / WidgetConfig.MIN_CONTENT_LINK_SCALE + 0.001f

fun linkedHeightFrameScale(heightRatio: Float, link: Float): Float {
    if (!heightRatio.isFinite() || !link.isFinite() || link <= 0f) return 1f
    return maxOf(1f, heightRatio / link).coerceIn(0.1f, MAX_FRAME_HEIGHT_SCALE)
}

/**
 * v2.1.1: カードの高さだけを独立して変える（幅 [widthPercent] とは別の軸）。
 *
 * 中身を「自然な高さ」で一度計測し、その高さに [heightScale]（通常 25〜400%。v2.1.6 から
 * カードサイズ連動の打ち消し倍率として 0.1〜20 も受け取る）を掛けた
 * 枠を作って中央に置く。100% 未満のときは枠の上下でクリップし、100% を超えるときは
 * 増えた高さの中に中身を中央寄せで収める（文字を歪ませたり、はみ出したりさせない）。
 */
@Composable
fun WidgetHeightScale(
    heightScale: Float,
    modifier: Modifier = Modifier,
    /**
     * v2.4.5: true のとき、枠が中身の自然な高さより高くなったら、中身にも枠の高さ
     * （「自然な高さ × heightScale」）を固定制約として渡して測り直し、カード背景
     * （Surface / Box.background）が枠いっぱいに広がるようにする（fillMaxHeight が効く）。
     * 中身の文字・アイコンは伸ばさず、枠の中で中央寄せのまま（[WidgetRenderScale] の
     * 拡大は「カードサイズ」「文字サイズ」で行う）。
     *
     * v2.4.5 まで: 枠だけが高くなり、中身のカードは自然な高さのまま取り残されていた
     * （実機報告「大きさを編集してもそれに合わせてカードの大きさが変わってない 枠だけ大きくなってる」）。
     * スタック（[StackPageFillMode.FILL]）の「背景ごと枠いっぱいに広げて中身は中央」と同じ見え方になる。
     */
    fillFrame: Boolean = false,
    content: @Composable () -> Unit
) {
    // v2.4.6: 上限を 20 倍から [MAX_FRAME_HEIGHT_SCALE]（設定可能範囲の最大 = 400% / 15% ≒ 26.67 倍）へ。
    //   NaN など壊れた値が来たときは等倍として扱う。
    val safe = if (heightScale.isFinite()) {
        heightScale.coerceIn(0.1f, MAX_FRAME_HEIGHT_SCALE)
    } else {
        1f
    }
    if (safe == 1f) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) { content() }
        return
    }
    if (fillFrame && safe > 1f) {
        // v2.4.5: 枠が中身より高くなるときだけ、枠の高さを固定制約にしてカード背景を枠いっぱいに広げる。
        //   中身の自然な高さを測ってから同じ内容を枠の高さで測り直すため、複数回の計測が前提の
        //   MultiMeasureLayout を使う（通常の Layout の Measurable は 1 回のレイアウトパスで
        //   一度しか測れず、二度測ると IllegalStateException になる）。
        //   注: この API は非推奨だが、Compose に同し機能の代替はなく（SubcomposeLayout も
        //   同一パス内の再計測は不可）、この用途（非表示の検証用計測ではなく、枠の高さを
        //   固定するための 2 回計測）に限って使う。
        @Suppress("DEPRECATION")
        MultiMeasureLayout(
            modifier = modifier.clipToBounds(),
            content = { Box(contentAlignment = Alignment.Center) { content() } }
        ) { measurables, constraints ->
            // 1回目: 枠の基準になる中身の自然な高さを測る（高さは無制限）。
            val naturalPlaceables = measurables.map {
                it.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
            }
            val naturalWidth = naturalPlaceables.maxOfOrNull { it.width } ?: 0
            val naturalHeight = naturalPlaceables.maxOfOrNull { it.height } ?: 0
            val scaledHeight = (naturalHeight * safe).roundToInt().coerceAtLeast(1)
            val maxHeight = if (constraints.hasBoundedHeight) constraints.maxHeight else Int.MAX_VALUE
            val targetHeight = scaledHeight.coerceIn(constraints.minHeight, maxHeight)
            if (targetHeight > naturalHeight) {
                // 2回目: 枠の高さを固定制約にして測り直す。中身の fillMaxHeight / stretch が効き、
                //   カード背景が枠いっぱいに広がる（中身の文字・アイコンは中央寄せのまま）。
                val fixedConstraints = constraints.copy(
                    minHeight = targetHeight,
                    maxHeight = targetHeight
                )
                val placeables = measurables.map { it.measure(fixedConstraints) }
                val fixedWidth = placeables.maxOfOrNull { it.width } ?: naturalWidth
                layout(fixedWidth, targetHeight) {
                    placeables.forEach { it.placeRelative((fixedWidth - it.width) / 2, 0) }
                }
            } else {
                layout(naturalWidth, targetHeight) {
                    val yOffset = (targetHeight - naturalHeight) / 2
                    naturalPlaceables.forEach {
                        it.placeRelative((naturalWidth - it.width) / 2, yOffset)
                    }
                }
            }
        }
        return
    }
    Layout(
        content = { Box(contentAlignment = Alignment.Center) { content() } },
        modifier = modifier.clipToBounds()
    ) { measurables, constraints ->
        val placeables = measurables.map {
            it.measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
        }
        val width = placeables.maxOfOrNull { it.width } ?: 0
        val naturalHeight = placeables.maxOfOrNull { it.height } ?: 0
        val scaledHeight = (naturalHeight * safe).roundToInt().coerceAtLeast(1)
        val maxHeight = if (constraints.hasBoundedHeight) constraints.maxHeight else Int.MAX_VALUE
        val targetHeight = scaledHeight.coerceIn(constraints.minHeight, maxHeight)
        layout(width, targetHeight) {
            val yOffset = (targetHeight - naturalHeight) / 2
            placeables.forEach { it.placeRelative((width - it.width) / 2, yOffset) }
        }
    }
}

/** 自由配置キャンバスの向き（v2.0.2）。縦画面と横画面で保存する位置を分ける。 */
enum class FreeCanvasOrientation {
    PORTRAIT,
    LANDSCAPE
}

