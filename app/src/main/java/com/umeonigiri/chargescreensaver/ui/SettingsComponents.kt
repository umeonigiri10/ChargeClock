@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.umeonigiri.chargescreensaver.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import com.umeonigiri.chargescreensaver.audio.AudioVisualizerPermission
import com.umeonigiri.chargescreensaver.audio.VisualizerDiagnostics
import com.umeonigiri.chargescreensaver.data.AlbumArtColorMode
import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.AutoBrightness
import com.umeonigiri.chargescreensaver.data.hasLightSensor
import com.umeonigiri.chargescreensaver.data.LyricsAlignment
import com.umeonigiri.chargescreensaver.data.AmbientStrength
import com.umeonigiri.chargescreensaver.data.LyricsAttributionPosition
import com.umeonigiri.chargescreensaver.data.LyricsDisplayMode
import com.umeonigiri.chargescreensaver.data.LyricsFontSize
import com.umeonigiri.chargescreensaver.data.LyricsSizeScale
import com.umeonigiri.chargescreensaver.data.LyricsSizeTarget
import com.umeonigiri.chargescreensaver.data.MaterialYouSource
import com.umeonigiri.chargescreensaver.data.LayoutDefinition
import com.umeonigiri.chargescreensaver.data.LayoutEntryKind
import com.umeonigiri.chargescreensaver.data.LayoutLibrary
import com.umeonigiri.chargescreensaver.data.LayoutPreset
import com.umeonigiri.chargescreensaver.data.LayoutRepository
import com.umeonigiri.chargescreensaver.data.NewsSettings
import com.umeonigiri.chargescreensaver.data.ProfileLayoutPlan
import com.umeonigiri.chargescreensaver.news.NewsUiState
import com.umeonigiri.chargescreensaver.data.SettingsEditing
import com.umeonigiri.chargescreensaver.data.SettingsProfile
import com.umeonigiri.chargescreensaver.data.TrackTiming
import com.umeonigiri.chargescreensaver.data.TrackTimingUi
import com.umeonigiri.chargescreensaver.data.WidgetId
import com.umeonigiri.chargescreensaver.lyrics.LyricsDiagnostics
import com.umeonigiri.chargescreensaver.lyrics.LyricsProvider
import com.umeonigiri.chargescreensaver.lyrics.LyricsTiming
import com.umeonigiri.chargescreensaver.notifications.InstalledAppInfo
import com.umeonigiri.chargescreensaver.notifications.InstalledAppsLoader
import com.umeonigiri.chargescreensaver.notifications.NotificationIconColorMode
import com.umeonigiri.chargescreensaver.service.MediaControlDiagnostics
import com.umeonigiri.chargescreensaver.service.MediaControlLog
import com.umeonigiri.chargescreensaver.lyrics.ImportedLyricsStore
import com.umeonigiri.chargescreensaver.lyrics.LyricsRequest
import com.umeonigiri.chargescreensaver.service.MediaSessionHolder
import com.umeonigiri.chargescreensaver.service.describeMediaActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * 2〜3択のピル（選択チップ）。デザインタブの「ベースカラー」と「アルバムアートのカラー」で使う。
 * 選択中は primaryContainer の丸ピル、非選択は surfaceContainerHigh。
 */
@Composable
internal fun <T> SettingPills(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selected
            Surface(
                onClick = {
                    if (!isSelected) haptics.click()
                    onSelect(value)
                },
                color = if (isSelected) colorScheme.primaryContainer else colorScheme.surfaceContainerHigh,
                shape = CircleShape,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = label,
                    color = if (isSelected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                    fontSize = CcType.Label.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    modifier = Modifier.padding(vertical = CcSpace.S, horizontal = CcSpace.XS),
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * v1.6.9: 「歌詞のタイミング調整」スライダー。
 *
 * 依頼：「カラオケ式の歌詞は0.2秒くらい次の行への切り替えを速くしてくれたら合うかも」「そこら辺調整できるようにして」。
 * プラスが「歌詞を早く」、マイナスが「遅く」。0.05秒刻みで -1.00秒〜+1.00秒。
 * シークバー・残り時間・ビジュアライザーは動かさず、歌詞の同期位置だけをずらす。
 */
@Composable
internal fun LyricsTimingSlider(
    offsetMs: Int,
    enabled: Boolean,
    title: String = "歌詞のタイミング調整",
    onOffset: (Int) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()
    val snapped = LyricsTiming.snap(offsetMs)
    Column(modifier = Modifier.padding(vertical = CcSpace.S)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, color = colorScheme.onSurface, fontSize = CcType.SectionTitle.sp)
            Text(
                text = LyricsTiming.label(snapped),
                color = if (enabled) colorScheme.primary else colorScheme.onSurfaceVariant,
                fontSize = CcType.RowTitle.sp,
                fontWeight = FontWeight.Medium
            )
        }
        // M3 1.5.0: stateful Slider（SliderState）へ移行（v2.1.16: 共通ヘルパーへ整理）
        val timingState = rememberSyncedSliderState(
            value = LyricsTiming.toSeconds(snapped),
            range = -1f..1f,
            steps = LyricsTiming.SLIDER_STEPS
        )
        Slider(
            state = timingState,
            onValueChange = { v ->
                val offset = LyricsTiming.fromSeconds(v)
                // stateful Slider は onValueChange だけではつまみが動かないため、
                // 状態側も明示的に更新する（v1.0.18 の実機不具合修正）
                timingState.value = LyricsTiming.toSeconds(offset)
                haptics.sliderTick(
                    (offset - LyricsTiming.MIN_OFFSET_MS).toFloat() /
                        (LyricsTiming.MAX_OFFSET_MS - LyricsTiming.MIN_OFFSET_MS),
                    steps = 40
                )
                onOffset(offset)
            },
            onValueChangeFinished = { haptics.sliderReleased() },
            enabled = enabled,
            modifier = Modifier.semantics {
                stateDescription = "歌詞のタイミング ${LyricsTiming.label(snapped)}"
            },
            colors = SliderDefaults.colors(
                thumbColor = colorScheme.primary,
                activeTrackColor = colorScheme.primary,
                inactiveTrackColor = colorScheme.surfaceContainerHigh,
                disabledThumbColor = colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                disabledActiveTrackColor = colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
                disabledInactiveTrackColor = colorScheme.surfaceContainerHigh.copy(alpha = 0.5f)
            )
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "-1.00秒（遅く）",
                color = colorScheme.onSurfaceVariant,
                fontSize = CcType.Micro.sp
            )
            Text(
                text = "+1.00秒（早く）",
                color = colorScheme.onSurfaceVariant,
                fontSize = CcType.Micro.sp
            )
        }
    }
}

@Composable
internal fun SettingsGroupCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Column {
        Text(
            text = title,
            color = colorScheme.primary,
            fontSize = CcType.Body.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = CcSpace.S, bottom = CcSpace.S)
        )
        Surface(
            color = colorScheme.surfaceContainer,
            // v2.3.16: 角丸 24 → 28（ExpressiveShapes.large = CcRadius.Large）。
            shape = RoundedCornerShape(CcRadius.Large),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                // v2.5.1: 条件付きの行やスライダーが出ても下の行がガクッと動かないよう、高さの変化をなめらかに。
                modifier = Modifier
                    .animateContentSize()
                    .padding(horizontal = CcSpace.CardHorizontal, vertical = CcSpace.CardVertical),
                content = content
            )
        }
    }
}

@Composable
internal fun SettingInfoRow(title: String, subtitle: String? = null) {
    val colorScheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.padding(vertical = CcSpace.RowVertical)) {
        Text(
            text = title,
            color = colorScheme.onSurface,
            fontSize = CcType.Body.sp,
            fontWeight = FontWeight.SemiBold
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                color = colorScheme.onSurfaceVariant,
                fontSize = CcType.Label.sp,
                lineHeight = 17.sp
            )
        }
    }
}

/**
 * 2〜3択を横並びのピルで選ぶ行（v1.4.6）。
 * 「アルバムアートのカラー」と同じ見た目で、全角1行のラベルを等幅で並べる。
 */
@Composable
internal fun <T> SettingSegmentRow(
    title: String,
    options: List<Pair<T, String>>,
    selected: T,
    subtitle: String? = null,
    enabled: Boolean = true,
    // v1.9.24: 選択肢ごとに押せないものを指定する（照度センサーの無い端末の「自動」など）。
    disabledOptions: Set<T> = emptySet(),
    onSelect: (T) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = CcSpace.RowVertical)
    ) {
        Text(title, color = colorScheme.onSurface, fontSize = CcType.SectionTitle.sp)
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                color = colorScheme.onSurfaceVariant,
                fontSize = CcType.Caption.sp,
                lineHeight = 16.sp
            )
        }
        Spacer(modifier = Modifier.height(CcSpace.S))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(CcSpace.S)
        ) {
            options.forEach { (value, label) ->
                val isSelected = value == selected
                val optionEnabled = enabled && value !in disabledOptions
                Surface(
                    onClick = {
                        haptics.click()
                        onSelect(value)
                    },
                    enabled = optionEnabled,
                    color = if (isSelected) colorScheme.primaryContainer
                    else colorScheme.surfaceContainerHigh,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = label,
                        color = when {
                            !optionEnabled -> colorScheme.onSurfaceVariant.copy(alpha = CcAlpha.Disabled)
                            isSelected -> colorScheme.onPrimaryContainer
                            else -> colorScheme.onSurfaceVariant
                        },
                        fontSize = CcType.Label.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        modifier = Modifier
                            .padding(vertical = CcSpace.S, horizontal = CcSpace.XS)
                            .fillMaxWidth(),
                        textAlign = TextAlign.Center,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
internal fun SettingToggle(
    label: String,
    subtitle: String? = null,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()
    // v2.5.1: スイッチだけでなく行全体をタップで切り替えられるようにする（Unslop 原則8）。
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = { v ->
                    haptics.click()
                    onCheckedChange(v)
                }
            )
            .padding(vertical = CcSpace.RowVertical),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = CcSpace.M)) {
            Text(
                text = label,
                color = colorScheme.onSurface,
                fontSize = CcType.SectionTitle.sp
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = colorScheme.onSurfaceVariant,
                    fontSize = CcType.Label.sp
                )
            }
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = null
        )
    }
}

/**
 * v1.6.6 / v1.6.7: 歌詞の提供元の並び替えリスト。
 *
 * 各行の左端の「≡」（ハンバーガー）を**長押しして上下にドラッグ**すると並び替えられる。
 *
 * v1.6.7: ドラッグ中は**表示順（[order]）を書き換えない**方式に変えた。
 *  - つかんだ行は `translationY = dragOffset` だけで指に遅れず追従する（拡大・前面・背景付き）
 *  - ほかの行は「いま何番目の位置まで運ばれたか」に応じて1行ぶん上／下へアニメーションでずれる
 *  - 指を離したときに新しい並びを [onReorder] で確定する（ドラッグ中は保存しない）
 * v1.6.6 の「その場で入れ替える」方式は、入れ替えのたびに `pointerInput` が作り直されて
 * ドラッグが途切れ、行が指の下でめり込んでガクガクしていた（実機の動画で確認）。
 *
 * 行の高さは説明文の長さで少し違うので、行ごとの実測値と区切り線の高さで行き先を決める
 * （[ProviderDragReorder]）。
 */
@Composable
internal fun LyricsProviderOrderList(
    order: List<LyricsProvider>,
    enabledProviders: Set<LyricsProvider>,
    enabled: Boolean,
    onToggle: (LyricsProvider, Boolean) -> Unit,
    onReorder: (List<LyricsProvider>) -> Unit
) {
    val haptics = currentSettingHaptics()
    val motionScheme = MaterialTheme.motionScheme
    val density = LocalDensity.current
    val dividerHeightPx = with(density) { PROVIDER_ROW_DIVIDER_HEIGHT.toPx() }

    // 行ごとの実際の高さ（説明文の行数で少しずつ違う）。
    val rowHeights = remember { mutableStateMapOf<LyricsProvider, Int>() }
    var draggingProvider by remember { mutableStateOf<LyricsProvider?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var targetIndex by remember { mutableIntStateOf(-1) }
    // ドロップ直後は、行のレイアウト上の位置が変わるので、ずらし量をアニメーションさせずに 0 へ戻す。
    var instantReset by remember { mutableStateOf(false) }

    val heights = order.map { provider -> (rowHeights[provider] ?: 0).toFloat() }
    val heightsNow = rememberUpdatedState(heights)
    val orderNow = rememberUpdatedState(order)

    val draggingIndex = draggingProvider?.let { provider ->
        order.indexOf(provider).takeIf { it >= 0 }
    }
    val draggingHeight = draggingProvider
        ?.let { provider -> (rowHeights[provider] ?: 0).toFloat() }
        ?: 0f
    val currentTarget = if (draggingIndex != null) {
        ProviderDragReorder.targetIndex(
            draggingIndex = draggingIndex,
            dragOffset = dragOffset,
            heights = heights,
            dividerHeight = dividerHeightPx
        )
    } else {
        draggingIndex ?: 0
    }

    LaunchedEffect(instantReset) {
        if (instantReset) {
            // 次のフレームで 0 に落としてから、通常のアニメーションへ戻す。
            withFrameNanos { }
            instantReset = false
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        order.forEachIndexed { index, provider ->
            key(provider) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    if (index > 0) SettingsGroupDivider()
                    val displacement = ProviderDragReorder.displacementY(
                        index = index,
                        draggingIndex = draggingIndex,
                        targetIndex = currentTarget,
                        draggingHeight = draggingHeight,
                        dividerHeight = dividerHeightPx
                    )
                    val animatedDisplacement by animateFloatAsState(
                        targetValue = displacement,
                        animationSpec = if (instantReset) {
                            snap()
                        } else {
                            motionScheme.defaultSpatialSpec<Float>()
                        },
                        label = "provider-shift-$index"
                    )
                    LyricsProviderRow(
                        provider = provider,
                        position = index + 1,
                        checked = provider in enabledProviders,
                        enabled = enabled,
                        dragging = draggingProvider == provider,
                        offsetY = if (draggingProvider == provider) dragOffset else animatedDisplacement,
                        onToggle = { checked -> onToggle(provider, checked) },
                        onMeasured = { height -> rowHeights[provider] = height },
                        dragModifier = Modifier.pointerInput(provider, enabled) {
                            if (!enabled) return@pointerInput
                            detectDragGesturesAfterLongPress(
                                onDragStart = {
                                    // 長押しでつかめたことが分かるよう、軽く鳴らす。
                                    haptics.tick()
                                    instantReset = false
                                    draggingProvider = provider
                                    dragOffset = 0f
                                    targetIndex = orderNow.value.indexOf(provider).coerceAtLeast(0)
                                },
                                onDragEnd = {
                                    val from = orderNow.value.indexOf(provider)
                                    val to = targetIndex
                                    draggingProvider = null
                                    dragOffset = 0f
                                    targetIndex = -1
                                    if (from >= 0 && to >= 0 && from != to) {
                                        // 見た目がすでに行き先にいるので、この並びで確定しても飛ばない。
                                        instantReset = true
                                        onReorder(ProviderDragReorder.reorder(orderNow.value, from, to))
                                    } else {
                                        instantReset = true
                                    }
                                },
                                onDragCancel = {
                                    // キャンセルは行をスッと元の位置へ戻す（アニメーションのまま）。
                                    instantReset = false
                                    draggingProvider = null
                                    dragOffset = 0f
                                    targetIndex = -1
                                },
                                onDrag = { change, dragAmount ->
                                    change.consume()
                                    dragOffset += dragAmount.y
                                    val from = orderNow.value.indexOf(provider)
                                    if (from >= 0) {
                                        val next = ProviderDragReorder.targetIndex(
                                            draggingIndex = from,
                                            dragOffset = dragOffset,
                                            heights = heightsNow.value,
                                            dividerHeight = dividerHeightPx
                                        )
                                        // 行き先が変わったときだけ、軽く振動する（同じ位置で連打しない）。
                                        if (next != targetIndex) {
                                            targetIndex = next
                                            if (next != from) haptics.tick()
                                        }
                                    }
                                }
                            )
                        }
                    )
                }
            }
        }
    }
}

/** 提供元リストの行と行のあいだの区切り線の高さ（[GroupDivider] の1dp＋上下2dp）。 */
internal val PROVIDER_ROW_DIVIDER_HEIGHT = 5.dp

/**
 * v1.6.6: 歌詞の提供元1つぶんの行。
 *
 * 左端に並び替えの取っ手（≡）、名前と説明、ON/OFF のスイッチを並べる。
 * 取っ手を長押しして上下に動かすと並び替え（[LyricsProviderOrderList]）。
 */
@Composable
internal fun LyricsProviderRow(
    provider: LyricsProvider,
    position: Int,
    checked: Boolean,
    enabled: Boolean,
    dragging: Boolean,
    offsetY: Float,
    onToggle: (Boolean) -> Unit,
    onMeasured: (Int) -> Unit,
    dragModifier: Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()
    val scale = if (dragging) 1.02f else 1f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // ドラッグ中の行は、ほかの行より手前に浮かせて指に追従させる。
            .zIndex(if (dragging) 1f else 0f)
            .graphicsLayer {
                translationY = offsetY
                scaleX = scale
                scaleY = scale
            }
            .background(
                color = if (dragging) colorScheme.surfaceContainerHigh else Color.Transparent,
                shape = RoundedCornerShape(CcRadius.Small)
            )
            .onGloballyPositioned { layout -> onMeasured(layout.size.height) }
            .padding(vertical = CcSpace.RowVertical),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(width = 34.dp, height = CcTouch.CompactMin)
                .then(dragModifier)
                .semantics {
                    contentDescription = "${provider.displayName}の並び替え（長押しして上下に動かす）"
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = AppIcons.DragHandle,
                contentDescription = null,
                tint = if (enabled) {
                    colorScheme.onSurfaceVariant
                } else {
                    colorScheme.onSurfaceVariant.copy(alpha = CcAlpha.Disabled)
                },
                modifier = Modifier.size(CcSpace.XL)
            )
        }
        Column(modifier = Modifier.weight(1f).padding(end = CcSpace.S)) {
            Text(
                text = "$position. ${provider.displayName}",
                color = colorScheme.onSurface,
                fontSize = CcType.SectionTitle.sp,
                fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal
            )
            // v2.5.1: 長い説明は削り、クレジット必須の提供元だけ短く示す。
            if (provider.attributionRequired) {
                Text(
                    text = "クレジット表示必須",
                    color = colorScheme.onSurfaceVariant,
                    fontSize = CcType.Caption.sp,
                    lineHeight = 15.sp
                )
            }
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = { value ->
                haptics.click()
                onToggle(value)
            }
        )
    }
}
