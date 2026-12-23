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

/**
 * v2.1.2: レイアウトごとの「画面・デザイン・自動化」設定エディタ。
 * 画面の向き・Material You・アンビエント・アルバムアートのカラー・焼き付き防止・
 * 明るさ（手動／自動）・夜間減光・省電力・電源を抜いたら終了を編集する。
 */
@Composable
internal fun LayoutAppearanceEditor(
    appearance: LayoutAppearance,
    onChange: ((LayoutAppearance) -> LayoutAppearance) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()
    val context = LocalContext.current

    // 1) 画面の向き
    SettingsGroupCard(title = "画面の向き") {
        SettingToggle(
            label = "横向きを許可する",
            subtitle = "OFFは縦画面で固定。ONにすると端末を横向きにしたときに、時計と再生中の音楽を左右2列で表示します（プレビューを回して確かめられます）",
            checked = appearance.allowLandscape
        ) { v -> onChange { it.copy(allowLandscape = v) } }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // 1.5) v2.1.8: 背景色（画面全体・カード）
    SettingsGroupCard(title = "画面全体の背景色") {
        SettingPills(
            options = ScreenBackgroundMode.entries.map { it to it.label },
            selected = appearance.screenBackgroundMode,
            onSelect = { mode ->
                haptics.click()
                onChange { it.copy(screenBackgroundMode = mode) }
            }
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "「純黒」はこれまでどおり #000000。カラー指定にすると、画面全体を下の色で塗ります。",
            color = colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            lineHeight = 16.sp
        )
        if (appearance.screenBackgroundMode == ScreenBackgroundMode.CUSTOM) {
            Spacer(modifier = Modifier.height(8.dp))
            BackgroundColorEditor(
                hex = appearance.screenBackgroundColorHex,
                onHexChange = { hex -> onChange { it.copy(screenBackgroundColorHex = hex) } },
                swatches = BackgroundColorRules.SCREEN_SWATCHES,
                alphaPreview = 100
            )
        }
        SettingsGroupDivider()
        Text(
            text = "音楽の「メイン画面のジャケット色アンビエント」がONで再生中のときは、この背景色の上にジャケットの色が重なって表示されます。",
            color = colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            lineHeight = 16.sp
        )
    }

    Spacer(modifier = Modifier.height(12.dp))

    SettingsGroupCard(title = "カードの背景色") {
        Text(
            text = "充電カード・ニュースカード・ニューステロップ・通知カードなどの背景に使います。",
            color = colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            lineHeight = 16.sp
        )
        Spacer(modifier = Modifier.height(8.dp))
        // 4択は横一列だと狭いので 2列×2行のチップにする。
        BackgroundCardModeChips(
            selected = appearance.cardBackgroundMode,
            onSelect = { mode ->
                haptics.click()
                onChange { it.copy(cardBackgroundMode = mode) }
            }
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = appearance.cardBackgroundMode.description,
            color = colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            lineHeight = 16.sp
        )
        if (appearance.cardBackgroundMode == CardBackgroundMode.CUSTOM) {
            Spacer(modifier = Modifier.height(8.dp))
            BackgroundColorEditor(
                hex = appearance.cardBackgroundColorHex,
                onHexChange = { hex -> onChange { it.copy(cardBackgroundColorHex = hex) } },
                swatches = BackgroundColorRules.CARD_SWATCHES,
                alphaPreview = appearance.cardBackgroundAlphaPercent
            )
            Spacer(modifier = Modifier.height(8.dp))
            BackgroundAlphaSlider(
                alphaPercent = appearance.cardBackgroundAlphaPercent,
                onValue = { percent -> onChange { it.copy(cardBackgroundAlphaPercent = percent) } }
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = if (appearance.cardBackgroundMode == CardBackgroundMode.CUSTOM) {
                "明るい色を選んでも文字が読めるよう、カードの上だけ自動で黒っぽい文字・アイコンに切り替わります。"
            } else {
                "「色を指定」にすると、定番色・自由な色・透明度を選べます。"
            },
            color = colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            lineHeight = 16.sp
        )
    }

    Spacer(modifier = Modifier.height(12.dp))

    // 2) デザイン・カラー
    SettingsGroupCard(title = "カラー・Material You") {
        SettingToggle(
            label = "Material You ダイナミックカラー",
            subtitle = "OFFにすると完全モノクロ（白黒）になります",
            checked = appearance.useMaterialYou
        ) { v -> onChange { it.copy(useMaterialYou = v) } }
        if (appearance.useMaterialYou) {
            SettingsGroupDivider()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                Text(
                    text = "Material You のベースカラー",
                    color = colorScheme.onSurface,
                    fontSize = 15.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                SettingPills(
                    options = MaterialYouSource.entries.map { it to it.label },
                    selected = appearance.materialYouSource,
                    onSelect = { source -> haptics.click(); onChange { it.copy(materialYouSource = source) } }
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (appearance.materialYouSource == MaterialYouSource.ALBUM_ART) {
                        "再生中のジャケットから色を作ります。ジャケットが無い・白黒のときは、端末の壁紙の色に自動で戻ります。"
                    } else {
                        "端末の壁紙から色を作ります（Android 12以降）。"
                    },
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        }
        SettingsGroupDivider()
        SettingToggle(
            label = "メイン画面のジャケット色アンビエント",
            subtitle = "再生中のアルバムジャケットから抽出したグラデーションを通常画面の背景にも表示します",
            checked = appearance.showMainAmbient
        ) { v -> onChange { it.copy(showMainAmbient = v) } }
        SettingsGroupDivider()
        SettingToggle(
            label = "音に合わせて動かす（オーディオ連動）",
            subtitle = "再生中の低音でアンビエントが脈打ち、中高音で光がわずかに揺れます。無音のときは静かに止まります",
            checked = appearance.ambientAudioReactive
        ) { v -> onChange { it.copy(ambientAudioReactive = v) } }
        SettingsGroupDivider()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            Text(
                text = "アンビエントの強さ",
                color = colorScheme.onSurface,
                fontSize = 15.sp
            )
            Spacer(modifier = Modifier.height(8.dp))
            SettingPills(
                options = AmbientStrength.entries.map { it to it.label },
                selected = appearance.ambientStrength,
                onSelect = { strength -> haptics.click(); onChange { it.copy(ambientStrength = strength) } }
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = appearance.ambientStrength.description,
                color = colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
        }
        SettingsGroupDivider()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            Text("アルバムアートのカラー", color = colorScheme.onSurface, fontSize = 15.sp)
            Spacer(modifier = Modifier.height(8.dp))
            SettingPills(
                options = listOf(
                    AlbumArtColorMode.ORIGINAL to "オリジナル",
                    AlbumArtColorMode.MATERIAL_YOU to "Material You",
                    AlbumArtColorMode.MONOCHROME to "モノクロ"
                ),
                selected = appearance.albumArtColorMode,
                onSelect = { mode -> haptics.click(); onChange { it.copy(albumArtColorMode = mode) } }
            )
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // 3) 焼き付き防止
    SettingsGroupCard(title = "焼き付き防止") {
        SettingToggle(
            label = "ピクセルシフト（焼き付き防止）",
            subtitle = "画面全体を少しずつずらして焼き付きを防ぎます",
            checked = appearance.burnInProtectionEnabled
        ) { v -> onChange { it.copy(burnInProtectionEnabled = v) } }
        if (appearance.burnInProtectionEnabled) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("シフト間隔", color = colorScheme.onSurface, fontSize = 14.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(60 to "1分", 120 to "2分", 300 to "5分").forEach { (sec, title) ->
                        val selected = appearance.pixelShiftIntervalSec == sec
                        Surface(
                            onClick = {
                                haptics.click()
                                onChange { it.copy(pixelShiftIntervalSec = sec) }
                            },
                            color = if (selected) colorScheme.primaryContainer else colorScheme.surfaceContainerHigh,
                            shape = CircleShape
                        ) {
                            Text(
                                text = title,
                                color = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // 4) 明るさ（手動・自動）
    SettingsGroupCard(title = "画面の明るさ（手動・自動）") {
        val sensorAvailable = remember { hasLightSensor(context) }
        SettingSegmentRow(
            title = "画面輝度",
            subtitle = if (!sensorAvailable) {
                "この端末には照度センサーが無いため、自動は選べません（手動の明るさを使います）"
            } else if (appearance.brightnessAuto) {
                "周囲の明るさに合わせて、アプリ内の画面だけを明るく/暗くします（OSの明るさは変えません）"
            } else {
                "設定した明るさをそのまま使います"
            },
            options = listOf(false to "手動", true to "自動"),
            selected = appearance.brightnessAuto && sensorAvailable,
            disabledOptions = if (sensorAvailable) emptySet() else setOf(true)
        ) { auto -> onChange { it.copy(brightnessAuto = auto) } }
        SettingsGroupDivider()
        AppearanceBrightnessSlider(
            brightness = appearance.brightness,
            manualDimmed = appearance.brightnessAuto && sensorAvailable,
            onValue = { value -> onChange { it.copy(brightness = value) } }
        )
        if (sensorAvailable) {
            SettingsGroupDivider()
            AppearanceAutoBrightnessRange(
                appearance = appearance,
                enabled = appearance.brightnessAuto,
                onChange = onChange
            )
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // 5) 時間・電源による自動化
    SettingsGroupCard(title = "時間・電源による自動化") {
        SettingToggle(
            label = "夜間減光（22:00〜6:00）",
            subtitle = "夜は画面を控えめに暗くします（手動・自動の明るさの両方に掛かります）",
            checked = appearance.nightDimmingEnabled
        ) { v -> onChange { it.copy(nightDimmingEnabled = v) } }
        SettingsGroupDivider()
        SettingToggle(
            label = "省電力表示モード",
            subtitle = "画面全体を控えめな明るさにします",
            checked = appearance.powerSavingMode
        ) { v -> onChange { it.copy(powerSavingMode = v) } }
        SettingsGroupDivider()
        SettingToggle(
            label = "充電ケーブルを抜いたら自動終了",
            subtitle = "本当のスクリーンセーバー（DreamService）でこのレイアウトを表示中に効きます",
            checked = appearance.exitOnUnplug
        ) { v -> onChange { it.copy(exitOnUnplug = v) } }
    }

    Spacer(modifier = Modifier.height(8.dp))
    Text(
        text = "画面の向き・デザイン・明るさ・自動化は、このレイアウト専用の設定として保存されます（「保存」を押すと確定）。" +
            "時間帯でこのレイアウトに切り替わると、ここで設定した内容が本番・プレビューの両方に適用されます。",
        color = colorScheme.onSurfaceVariant,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        modifier = Modifier.padding(horizontal = 6.dp)
    )
}

/** v2.1.8: カード背景のスタイル（4択）を 2列×2行のチップで選ぶ。 */
@Composable
internal fun BackgroundCardModeChips(
    selected: CardBackgroundMode,
    onSelect: (CardBackgroundMode) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CardBackgroundMode.entries.chunked(2).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { mode ->
                    val isSelected = mode == selected
                    Surface(
                        onClick = {
                            if (!isSelected) haptics.click()
                            onSelect(mode)
                        },
                        color = if (isSelected) colorScheme.primaryContainer else colorScheme.surfaceContainerHigh,
                        shape = CircleShape,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = mode.label,
                            color = if (isSelected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.padding(vertical = 9.dp, horizontal = 6.dp),
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (row.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

/** v2.1.8: 背景色の編集（プレビュー・定番スウォッチ・HEX入力・色相/彩度/明度スライダー）。 */
@Composable
internal fun BackgroundColorEditor(
    hex: String,
    onHexChange: (String) -> Unit,
    swatches: List<BackgroundSwatch>,
    alphaPreview: Int
) {
    val colorScheme = MaterialTheme.colorScheme
    val currentArgb = BackgroundColorRules.parseHexColor(hex) ?: BackgroundColorRules.BLACK
    val hsv = backgroundHexToHsv(hex)
    var hexText by remember(hex) {
        mutableStateOf(BackgroundColorRules.normalizeHex(hex) ?: BackgroundColorRules.DEFAULT_SCREEN_COLOR_HEX)
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            color = Color(BackgroundColorRules.BLACK),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, colorScheme.outlineVariant),
            modifier = Modifier.size(width = 64.dp, height = 32.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp)
                    .background(
                        Color(
                            BackgroundColorRules.withAlphaPercent(
                                currentArgb,
                                alphaPreview.coerceIn(0, 100)
                            )
                        )
                    )
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = BackgroundColorRules.formatHex(currentArgb),
            color = colorScheme.onSurface,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "変更はすぐプレビューに反映",
            color = colorScheme.onSurfaceVariant,
            fontSize = 10.sp
        )
    }

    Spacer(modifier = Modifier.height(8.dp))
    Text("定番色", color = colorScheme.onSurface, fontSize = 14.sp)
    Spacer(modifier = Modifier.height(6.dp))
    BackgroundSwatchGrid(swatches = swatches, selectedHex = hex, onSelect = onHexChange)

    Spacer(modifier = Modifier.height(10.dp))
    OutlinedTextField(
        shape = MaterialTheme.shapes.medium,
        value = hexText,
        onValueChange = { raw ->
            val limited = raw.take(7)
            hexText = limited
            val normalized = BackgroundColorRules.normalizeHex(limited)
            if (normalized != null) onHexChange(normalized)
        },
        label = { Text("HEXカラー（例: #121826）") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    Spacer(modifier = Modifier.height(4.dp))
    BackgroundColorSlider(
        label = "色相",
        value = hsv.hue,
        range = 0f..360f,
        valueText = "${hsv.hue.roundToInt()}°",
        onValue = { h -> onHexChange(backgroundHsvToHex(hsv.copy(hue = h))) }
    )
    BackgroundColorSlider(
        label = "彩度",
        value = hsv.saturation,
        range = 0f..1f,
        valueText = "${(hsv.saturation * 100).roundToInt()}%",
        onValue = { s -> onHexChange(backgroundHsvToHex(hsv.copy(saturation = s))) }
    )
    BackgroundColorSlider(
        label = "明度",
        value = hsv.value,
        range = 0f..1f,
        valueText = "${(hsv.value * 100).roundToInt()}%",
        onValue = { v -> onHexChange(backgroundHsvToHex(hsv.copy(value = v))) }
    )
}

/** v2.1.8: 定番色のスウォッチ（4列×行、選択中は枠を強調）。 */
@Composable
internal fun BackgroundSwatchGrid(
    swatches: List<BackgroundSwatch>,
    selectedHex: String,
    onSelect: (String) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        swatches.chunked(4).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { swatch ->
                    val selected = swatch.hex.equals(selectedHex, ignoreCase = true)
                    val swatchColor = Color(
                        BackgroundColorRules.parseHexColor(swatch.hex) ?: BackgroundColorRules.BLACK
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            onClick = {
                                if (!selected) haptics.click()
                                onSelect(swatch.hex)
                            },
                            color = swatchColor,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) colorScheme.primary else colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                        ) {}
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = swatch.label,
                            color = if (selected) colorScheme.primary else colorScheme.onSurfaceVariant,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                repeat(4 - row.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }
    }
}

/** v2.1.8: 背景色のカラーピッカーのスライダー 1 行（色相・彩度・明度）。 */
@Composable
internal fun BackgroundColorSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueText: String,
    onValue: (Float) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()
    val state = rememberSyncedSliderState(value = value, range = range)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = colorScheme.onSurface,
            fontSize = 13.sp,
            modifier = Modifier.width(52.dp)
        )
        Slider(
            state = state,
            onValueChange = { raw ->
                val next = raw.coerceIn(range.start, range.endInclusive)
                state.value = next
                haptics.sliderTick(next)
                onValue(next)
            },
            onValueChangeFinished = { haptics.sliderReleased() },
            modifier = Modifier
                .weight(1f)
                .semantics { stateDescription = "$label $valueText" },
            colors = SliderDefaults.colors(
                thumbColor = colorScheme.primary,
                activeTrackColor = colorScheme.primary,
                inactiveTrackColor = colorScheme.surfaceContainerHigh
            )
        )
        Text(
            text = valueText,
            color = colorScheme.primary,
            fontSize = 12.sp,
            modifier = Modifier.width(48.dp),
            textAlign = TextAlign.End
        )
    }
}

/** v2.1.8: カード背景の透明度スライダー（20〜100%）。 */
@Composable
internal fun BackgroundAlphaSlider(
    alphaPercent: Int,
    onValue: (Int) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()
    val min = BackgroundColorRules.MIN_CARD_ALPHA_PERCENT.toFloat()
    val max = BackgroundColorRules.MAX_CARD_ALPHA_PERCENT.toFloat()
    val value = alphaPercent.coerceIn(min.toInt(), max.toInt()).toFloat()
    val state = rememberSyncedSliderState(value = value, range = min..max)
    Column(modifier = Modifier.padding(vertical = 2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("カードの不透明度", color = colorScheme.onSurface, fontSize = 14.sp)
            Text(
                "${alphaPercent}%",
                color = colorScheme.primary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Slider(
            state = state,
            onValueChange = { raw ->
                val next = raw.roundToInt().coerceIn(min.toInt(), max.toInt())
                state.value = raw
                haptics.sliderTick(next.toFloat())
                onValue(next)
            },
            onValueChangeFinished = { haptics.sliderReleased() },
            modifier = Modifier.semantics {
                stateDescription = "カードの不透明度 ${alphaPercent}%"
            },
            colors = SliderDefaults.colors(
                thumbColor = colorScheme.primary,
                activeTrackColor = colorScheme.primary,
                inactiveTrackColor = colorScheme.surfaceContainerHigh
            )
        )
        Text(
            text = "下げるほど透明になり、画面の背景が透けます（20〜100%）。",
            color = colorScheme.onSurfaceVariant,
            fontSize = 10.sp,
            lineHeight = 14.sp
        )
    }
}

internal data class BackgroundHsv(val hue: Float, val saturation: Float, val value: Float)

internal fun backgroundHexToHsv(hex: String): BackgroundHsv {
    val argb = BackgroundColorRules.parseHexColor(hex) ?: BackgroundColorRules.BLACK
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(argb, hsv)
    return BackgroundHsv(hsv[0], hsv[1], hsv[2])
}

internal fun backgroundHsvToHex(hsv: BackgroundHsv): String {
    val argb = android.graphics.Color.HSVToColor(
        floatArrayOf(
            hsv.hue.coerceIn(0f, 360f),
            hsv.saturation.coerceIn(0f, 1f),
            hsv.value.coerceIn(0f, 1f)
        )
    )
    return BackgroundColorRules.formatHex(argb)
}

/** v2.1.2: 手動の明るさスライダー（0.05〜1.0）。 */
@Composable
internal fun AppearanceBrightnessSlider(
    brightness: Float,
    manualDimmed: Boolean,
    onValue: (Float) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()
    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (manualDimmed) "手動の明るさ（自動中も保存）" else "明るさ",
                color = if (manualDimmed) colorScheme.onSurfaceVariant else colorScheme.onSurface,
                fontSize = 15.sp
            )
            Text(
                "${(brightness * 100).roundToInt()}%",
                color = if (manualDimmed) colorScheme.onSurfaceVariant else colorScheme.primary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }
        val state = rememberSyncedSliderState(value = brightness, range = 0.05f..1.0f)
        Slider(
            state = state,
            onValueChange = { v ->
                val next = v.coerceIn(0.05f, 1.0f)
                state.value = next
                haptics.sliderTick(next)
                onValue(next)
            },
            onValueChangeFinished = { haptics.sliderReleased() },
            modifier = Modifier.semantics {
                stateDescription = "画面輝度 ${(brightness * 100).roundToInt()}%"
            },
            colors = SliderDefaults.colors(
                thumbColor = colorScheme.primary,
                activeTrackColor = colorScheme.primary,
                inactiveTrackColor = colorScheme.surfaceContainerHigh
            )
        )
    }
}

/** v2.1.2: 自動輝度の最低・最高輝度スライダー。 */
@Composable
internal fun AppearanceAutoBrightnessRange(
    appearance: LayoutAppearance,
    enabled: Boolean,
    onChange: ((LayoutAppearance) -> LayoutAppearance) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                "自動の明るさの範囲",
                color = if (enabled) colorScheme.onSurface else colorScheme.onSurfaceVariant,
                fontSize = 15.sp
            )
            Text(
                "${(appearance.autoBrightnessMin * 100).roundToInt()}%〜" +
                    "${(appearance.autoBrightnessMax * 100).roundToInt()}%",
                color = if (enabled) colorScheme.primary else colorScheme.onSurfaceVariant,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Text(
            text = "暗い場所では最低輝度、明るい場所では最高輝度になります。この範囲の外には出ません。",
            color = colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            lineHeight = 16.sp
        )
        Spacer(modifier = Modifier.height(6.dp))
        AppearanceAutoBrightnessSliderRow(
            label = "最低輝度（暗い場所）",
            value = appearance.autoBrightnessMin,
            enabled = enabled,
            onValue = { v ->
                val low = v.coerceIn(AutoBrightness.FLOOR, appearance.autoBrightnessMax)
                onChange { it.copy(autoBrightnessMin = low) }
            }
        )
        AppearanceAutoBrightnessSliderRow(
            label = "最高輝度（明るい場所）",
            value = appearance.autoBrightnessMax,
            enabled = enabled,
            onValue = { v ->
                val high = v.coerceIn(appearance.autoBrightnessMin, 1f)
                onChange { it.copy(autoBrightnessMax = high) }
            }
        )
    }
}

@Composable
internal fun AppearanceAutoBrightnessSliderRow(
    label: String,
    value: Float,
    enabled: Boolean,
    onValue: (Float) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()
    val state = rememberSyncedSliderState(value = value, range = AutoBrightness.FLOOR..1f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            color = if (enabled) colorScheme.onSurface else colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            modifier = Modifier.width(140.dp)
        )
        Slider(
            state = state,
            onValueChange = { raw ->
                val next = raw.coerceIn(AutoBrightness.FLOOR, 1f)
                state.value = next
                haptics.sliderTick(next)
                onValue(next)
            },
            onValueChangeFinished = { haptics.sliderReleased() },
            enabled = enabled,
            modifier = Modifier
                .weight(1f)
                .semantics {
                    stateDescription = "$label ${(value * 100).roundToInt()}%"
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
        Text(
            "${(value * 100).roundToInt()}%",
            color = if (enabled) colorScheme.primary else colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            modifier = Modifier.width(44.dp),
            textAlign = TextAlign.End
        )
    }
}
