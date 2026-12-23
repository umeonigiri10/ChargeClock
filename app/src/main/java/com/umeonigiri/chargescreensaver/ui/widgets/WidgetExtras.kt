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
 *  - [cardScale]（0.25〜3.0。v2.1.6 からカードサイズ連動の [WidgetConfig.contentLinkScale] を
 *    掛けた合計 0.15〜4.0 も受け取る）: `density` と `fontScale` の **両方** に掛ける。
 *    dp（余白・アイコン・枠）も sp（文字）も一緒に拡大縮小するので、
 *    カード全体がバランスよく大きくなる（幅だけ広がって文字が小さいままにならない）。
 *  - [fontScale]（0.30〜3.0）: `fontScale` にだけ追加で掛ける。
 *    カードの枠や幅（dp）は変えず、中の文字だけを拡大縮小する。
 *
 * これにより「右下ハンドル＝カードの大きさ（文字も連動）」と
 * 「下部パネルの文字 −/＋＝文字サイズだけ（カード枠はそのまま）」の役割が分かれる。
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
 * v2.1.6: カードの幅・高さに連動する内容スケール。
 *
 * [WidgetRenderScale] に渡す cardScale に掛ける（`cardScale * link`）。
 * 高さの枠（[WidgetHeightScale]）を使うときは、内容が link 倍された分を打ち消して
 * 枠の高さは heightRatio のままにするため、[linkedHeightFrameScale] を渡す。
 */
@Composable
fun WidgetCardScale(
    cardScale: Float,
    fontScale: Float,
    widthRatio: Float = 1f,
    heightRatio: Float = 1f,
    content: @Composable () -> Unit
) {
    val baseLink = WidgetConfig.contentLinkScale(widthRatio, heightRatio)
    // v2.1.12: 幅が基準より狭いときは、高さを伸ばしても幅の比を超えて拡大しない
    //   （インライン／流し込みレイアウトで横にはみ出さないように）。
    val link = if (widthRatio < 1f && widthRatio.isFinite() && widthRatio > 0f) {
        minOf(baseLink, widthRatio)
    } else {
        baseLink
    }
    WidgetRenderScale(
        cardScale = (cardScale * link).coerceIn(0.15f, 4f),
        fontScale = fontScale,
        content = content
    )
}

/**
 * v2.1.6: [WidgetHeightScale] に渡す高さの倍率。
 *
 * 中の内容を link 倍したので、そのまま heightRatio を渡すと高さが二重に掛かる。
 * `heightRatio / link` にすることで、枠の高さは従来どおり「自然な高さ × heightRatio」のまま保つ。
 *
 * v2.1.12: 幅を広げて中身が heightRatio より大きくなったときは、中身が枠から
 * 切れないよう、枠の高さを中身に合わせて広げる（1 未満にしない）。
 */
fun linkedHeightFrameScale(heightRatio: Float, link: Float): Float {
    if (!heightRatio.isFinite() || !link.isFinite() || link <= 0f) return 1f
    return maxOf(1f, heightRatio / link).coerceIn(0.1f, 20f)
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
    content: @Composable () -> Unit
) {
    val safe = heightScale.coerceIn(0.1f, 20f)
    if (safe == 1f) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) { content() }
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

