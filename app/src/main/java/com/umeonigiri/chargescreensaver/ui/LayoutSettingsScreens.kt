@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.umeonigiri.chargescreensaver.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.umeonigiri.chargescreensaver.data.AlbumArtColorMode
import com.umeonigiri.chargescreensaver.data.AmbientStrength
import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.AutoBrightness
import com.umeonigiri.chargescreensaver.data.BackgroundColorRules
import com.umeonigiri.chargescreensaver.data.BackgroundSwatch
import com.umeonigiri.chargescreensaver.data.CardBackgroundMode
import com.umeonigiri.chargescreensaver.data.ChargingLayoutMode
import com.umeonigiri.chargescreensaver.data.LayoutAppearance
import com.umeonigiri.chargescreensaver.data.LayoutConfig
import com.umeonigiri.chargescreensaver.data.LayoutCopyCategory
import com.umeonigiri.chargescreensaver.data.LayoutCopyItem
import com.umeonigiri.chargescreensaver.data.LayoutCopyItems
import com.umeonigiri.chargescreensaver.data.LayoutDefinition
import com.umeonigiri.chargescreensaver.data.LayoutDetailSettings
import com.umeonigiri.chargescreensaver.data.LayoutEntryKind
import com.umeonigiri.chargescreensaver.data.LayoutLibrary
import com.umeonigiri.chargescreensaver.data.LayoutPreset
import com.umeonigiri.chargescreensaver.data.LayoutRepository
import com.umeonigiri.chargescreensaver.data.LayoutResolver
import com.umeonigiri.chargescreensaver.data.LayoutTimeBand
import com.umeonigiri.chargescreensaver.data.LayoutTimeBandRules
import com.umeonigiri.chargescreensaver.data.LayoutVisibility
import com.umeonigiri.chargescreensaver.data.LyricsAlignment
import com.umeonigiri.chargescreensaver.data.LyricsAttributionPosition
import com.umeonigiri.chargescreensaver.data.LyricsDisplayMode
import com.umeonigiri.chargescreensaver.data.LyricsFontSize
import com.umeonigiri.chargescreensaver.data.LyricsSizeScale
import com.umeonigiri.chargescreensaver.data.LyricsSizeTarget
import com.umeonigiri.chargescreensaver.data.MaterialYouSource
import com.umeonigiri.chargescreensaver.data.NewsSettings
import com.umeonigiri.chargescreensaver.data.ProfileLayoutPlan
import com.umeonigiri.chargescreensaver.data.ScreenBackgroundMode
import com.umeonigiri.chargescreensaver.data.SettingsProfile
import com.umeonigiri.chargescreensaver.data.WidgetConfig
import com.umeonigiri.chargescreensaver.data.WidgetId
import com.umeonigiri.chargescreensaver.data.WidgetRegistry
import com.umeonigiri.chargescreensaver.data.hasLightSensor
import com.umeonigiri.chargescreensaver.data.seedCustomConfigFromPreset
import com.umeonigiri.chargescreensaver.lyrics.LyricsProvider
import com.umeonigiri.chargescreensaver.lyrics.LyricsTiming
import com.umeonigiri.chargescreensaver.news.NewsUiState
import com.umeonigiri.chargescreensaver.notifications.InstalledAppInfo
import com.umeonigiri.chargescreensaver.notifications.InstalledAppsLoader
import com.umeonigiri.chargescreensaver.notifications.NotificationIconColorMode
import java.util.Calendar
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

// ---------------------------------------------------------------- プレビュー関連の型・補助

/** v2.1.4: 全画面プレビューから直接編集できるようにするための設定。 */
data class LayoutPreviewConfig(
    val onUpdateLayout: ((layoutId: String, transform: (LayoutConfig) -> LayoutConfig) -> Unit)? = null,
    val onAddLayoutWidget: ((layoutId: String, id: WidgetId, landscape: Boolean) -> Unit)? = null,
    val startLayoutEdit: Boolean = false,
    val onStartLayoutEditConsumed: () -> Unit = {},
    val showControlsOnStart: Boolean = false,
    /** v2.1.13: 非編集モードのプレビューでカードをタップしたときの通知（インラインからの設定移動用）。 */
    val onWidgetTap: ((WidgetId) -> Unit)? = null,
    /** v2.1.13: インラインプレビューのカード以外の余白をタップしたとき（全画面プレビューを開く）。 */
    val onPreviewBackgroundTap: (() -> Unit)? = null,
    /** v2.1.13: 編集モードのカード設定シートからレイアウト編集画面の詳細設定へ移動する要求。 */
    val onOpenWidgetSettings: ((layoutId: String, widgetId: WidgetId) -> Unit)? = null
)

/** v2.1.13: カードをタップして開くレイアウト編集画面内の設定フォーカス要求。 */
data class WidgetSettingsFocus(
    val layoutId: String,
    val widgetId: WidgetId
)

/** v2.1.4: 全画面プレビューの対象。組み込みプリセットは不変のまま閲覧のみ。 */
internal sealed interface LayoutFullPreviewTarget {
    data class BuiltIn(val definition: LayoutDefinition) : LayoutFullPreviewTarget
    data class Draft(val draftState: MutableState<LayoutDefinition>) : LayoutFullPreviewTarget
    data class Saved(val layoutId: String, val initial: LayoutDefinition) : LayoutFullPreviewTarget
}

internal fun LayoutConfig.normalizedForLayoutEditorPreview(): LayoutConfig = copy(
    customSlots = emptyList(),
    activeCustomSlotId = null,
    scheduleEnabled = false,
    scheduleRules = emptyList()
)

/** v2.1.4: 編集画面の下書きへの配置編集を反映する（プレビュー直接編集用）。 */
internal fun applyLayoutPreviewConfigEdit(
    state: MutableState<LayoutDefinition>,
    transform: (LayoutConfig) -> LayoutConfig
) {
    val current = state.value
    val transformed = runCatching { transform(current.config) }.getOrNull() ?: return
    state.value = current.copy(config = transformed.normalizedForLayoutEditorPreview())
}

/** v2.1.4: 編集画面の下書きへ非表示パーツを追加（表示 ON・既定位置）する。 */
internal fun applyLayoutPreviewAddWidget(
    state: MutableState<LayoutDefinition>,
    id: WidgetId,
    landscape: Boolean
) {
    val current = state.value
    val base = current.config.config(id, landscape)
    val defaultPos = LayoutConfig.defaultPosition(id, landscape)
    val nextConfig = current.config.withConfig(
        id,
        base.copy(
            visible = true,
            positionXPercent = base.positionXPercent ?: defaultPos?.first ?: 50,
            positionYPercent = base.positionYPercent ?: defaultPos?.second ?: 50
        ),
        landscape
    ).normalizedForLayoutEditorPreview()
    val v = current.visibility
    val enabled = when (id) {
        WidgetId.CLOCK -> v.copy(showClock = true, showDate = true)
        WidgetId.BATTERY -> v.copy(showBattery = true)
        WidgetId.CHARGING -> v.copy(showChargeEstimate = true)
        WidgetId.MUSIC -> v.copy(showMedia = true)
        WidgetId.LYRICS -> v.copy(showLyrics = true)
        WidgetId.NEWS_CARDS -> v.copy(showNewsCards = true)
        WidgetId.NEWS_TICKER -> v.copy(showNewsTicker = true)
        WidgetId.NOTIFICATION -> v.copy(showNotification = true)
        WidgetId.CALENDAR, WidgetId.WEATHER -> v
    }
    state.value = current.copy(config = nextConfig, visibility = enabled)
}

/**
 * v2.1.4: レイアウト編集画面の小さなプレビュー枠。
 * 端末の実画面サイズ（縦向き基準）で中身をレイアウトしてから、枠に収まるよう
 * 均一に縮小して描く。小さい枠でも全画面プレビューと同じ比率・折り返しになり、
 * 文字やカードが重ならない。
 *
 * v2.1.5: 「プレビュー左上に寄ってる」不具合の修正。
 * v2.1.4 は requiredWidth/Height + BoxWithConstraints(contentAlignment) + graphicsLayer の
 * translation で中央寄せしようとしていたが、枠より大きい子は Box の配置計算では
 * 枠の左上基準で置かれ、translation も縮小後の座標系に載るため、縮小した画面が
 * 枠の左上に寄って右下が切れていた。ここでは子を実画面サイズの固定制約で測り、
 * 縮小後の左上位置（(枠 - 縮小後サイズ) / 2）を自分で計算して placeWithLayer で置く。
 * 基準点は子の左上（TransformOrigin(0, 0)）なので、置いた位置から縮小後の大きさだけ
 * 広がり、必ず枠の中央に収まる。
 */
@Composable
internal fun LayoutScaledInlinePreview(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val configuration = LocalConfiguration.current
    val shortSide = configuration.screenWidthDp
    val longSide = configuration.screenHeightDp
    // 実画面サイズ（縦向き基準）。全画面プレビューと同じ大きさで組む。
    val virtualWidthDp = minOf(shortSide, longSide).coerceAtLeast(1)
    val virtualHeightDp = maxOf(shortSide, longSide).coerceAtLeast(1)
    Layout(
        content = content,
        modifier = modifier
    ) { measurables, constraints ->
        val virtualWidthPx = virtualWidthDp.dp.roundToPx().coerceAtLeast(1)
        val virtualHeightPx = virtualHeightDp.dp.roundToPx().coerceAtLeast(1)
        val frameWidthPx = if (constraints.hasBoundedWidth) constraints.maxWidth else virtualWidthPx
        val frameHeightPx = if (constraints.hasBoundedHeight) constraints.maxHeight else virtualHeightPx
        val scale = minOf(
            frameWidthPx.toFloat() / virtualWidthPx.toFloat(),
            frameHeightPx.toFloat() / virtualHeightPx.toFloat()
        ).coerceIn(0.01f, 1f)
        // 縮小後の表示サイズ（幅・高さとも枠以下）を枠の中央へ置くための左上位置。
        val offsetX = ((frameWidthPx - virtualWidthPx * scale) * 0.5f).roundToInt()
        val offsetY = ((frameHeightPx - virtualHeightPx * scale) * 0.5f).roundToInt()
        val placeables = measurables.map { measurable ->
            measurable.measure(Constraints.fixed(virtualWidthPx, virtualHeightPx))
        }
        layout(frameWidthPx, frameHeightPx) {
            placeables.forEach { placeable ->
                placeable.placeWithLayer(offsetX, offsetY) {
                    scaleX = scale
                    scaleY = scale
                    // 子の左上を基準に縮小する（置いた位置がそのまま縮小後の左上になる）。
                    transformOrigin = TransformOrigin(0f, 0f)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- 共通の小物

/** レイアウトの表示設定を短い 1 行にまとめる（一覧のサマリー用）。 */
internal fun layoutVisibilitySummary(v: LayoutVisibility): String = buildList {
    if (v.showClock || v.showDate) add("時計")
    if (v.showBattery || v.showChargeEstimate || v.showTemperature || v.showPowerWatt || v.showVoltage || v.showChargeSpeed) add("充電")
    if (v.showMedia) add(if (v.showAlbumArt) "音楽" else "音楽(ジャケットなし)")
    if (v.showLyrics) add("歌詞")
    if (v.showNewsCards || v.showNewsTicker) add(
        when {
            v.showNewsCards && v.showNewsTicker -> "ニュース"
            v.showNewsCards -> "ニュースカード"
            else -> "ニューステロップ"
        }
    )
    if (v.showNotification) add("通知")
    if (isEmpty()) add("表示なし")
}.joinToString(" · ")

internal fun layoutConfigSummary(config: LayoutConfig): String {
    val base = if (config.preset == LayoutPreset.CUSTOM) "Custom 配置" else "${config.preset.label} 配置"
    return if (config.preset == LayoutPreset.CUSTOM && config.freePlacement) "$base（自由配置）" else base
}

internal fun layoutUsageText(profile: SettingsProfile, usage: LayoutRepository.LayoutUsage): String {
    val parts = buildList {
        if (usage.isDefault) add("デフォルト")
        if (usage.bandCount > 0) add("時間帯 ${usage.bandCount}件")
    }
    return "${profile.shortLabel}: ${parts.joinToString("＋")}"
}

/** 現在時刻（0:00 からの分）。分の頭で自動更新する。 */
@Composable
internal fun rememberMinuteOfDayTick(): Int {
    val state = remember { mutableIntStateOf(currentMinuteOfDayForLayouts()) }
    LaunchedEffect(Unit) {
        while (true) {
            val now = System.currentTimeMillis()
            state.intValue = currentMinuteOfDayForLayouts()
            delay((60_000L - now % 60_000L).coerceAtLeast(200L))
        }
    }
    return state.intValue
}

internal fun currentMinuteOfDayForLayouts(): Int {
    val cal = Calendar.getInstance()
    return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
}

/** 名前を入力する小さなダイアログ（複製・名前変更・コピー時に使う）。 */
@Composable
internal fun LayoutNameDialog(
    title: String,
    initialName: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    shape = MaterialTheme.shapes.medium,
                    value = name,
                    onValueChange = { name = it.take(LayoutLibrary.MAX_LAYOUT_NAME_LENGTH) },
                    label = { Text("レイアウト名") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${LayoutLibrary.MAX_LAYOUT_NAME_LENGTH}文字まで。空白のときは変更しません。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isNotEmpty()) onConfirm(trimmed)
                }
            ,
                shapes = ButtonDefaults.shapes()
) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text("キャンセル") }
        }
    )
}

// ---------------------------------------------------------------- レイアウト一覧・編集

/** レイアウトの画面・デザイン・自動化設定の短い 1 行サマリー。 */
internal fun layoutAppearanceSummary(a: LayoutAppearance): String = buildList {
    add(if (a.useMaterialYou) "Material You" else "モノクロ")
    add(if (a.allowLandscape) "横向き可" else "縦固定")
    if (a.brightnessAuto) {
        add("明るさ OSの明るさに合わせる（自動）")
    } else {
        add("明るさ ${(a.brightness * 100).roundToInt()}%")
    }
    if (a.nightDimmingEnabled) add("夜間減光")
    if (a.powerSavingMode) add("省電力")
    // v2.1.8: 背景色（標準のままなら省略して短く保つ）
    if (a.screenBackgroundMode != ScreenBackgroundMode.PURE_BLACK) {
        add("画面背景 ${a.screenBackgroundColorHex}")
    }
    if (a.cardBackgroundMode != CardBackgroundMode.STANDARD) {
        add(
            when (a.cardBackgroundMode) {
                CardBackgroundMode.CUSTOM -> "カード背景 ${a.cardBackgroundColorHex} ${a.cardBackgroundAlphaPercent}%"
                else -> "カード背景 ${a.cardBackgroundMode.label}"
            }
        )
    }
}.joinToString(" · ")

// ---------------------------------------------------------------- 時間帯切り替え

