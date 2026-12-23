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

/** v2.1.5: コピー／ペーストする項目のカテゴリー別アコーディオン。 */
@Composable
internal fun LayoutCopyItemAccordion(
    selected: Set<LayoutCopyItem>,
    onSelectedChange: (Set<LayoutCopyItem>) -> Unit,
    allowConfig: Boolean,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()
    val expandedMap = remember { mutableStateMapOf<LayoutCopyCategory, Boolean>() }
    val availableAll = remember(allowConfig) { LayoutCopyItems.availableItems(allowConfig).toSet() }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SlotPillButton(
                text = "すべて選択",
                active = availableAll.isNotEmpty() && selected.containsAll(availableAll),
                singleLine = true,
                onClick = {
                    haptics.click()
                    onSelectedChange(selected + availableAll)
                }
            )
            SlotPillButton(
                text = "選択を解除",
                enabled = selected.isNotEmpty(),
                singleLine = true,
                onClick = {
                    haptics.click()
                    onSelectedChange(selected - availableAll)
                }
            )
        }
        LayoutCopyCategory.entries.forEach { category ->
            val items = LayoutCopyItems.categoryItems(category, allowConfig)
            if (items.isEmpty()) return@forEach
            val itemSet = items.toSet()
            val selectedInCategory = items.count { it in selected }
            val allSelected = selectedInCategory == items.size
            val someSelected = selectedInCategory > 0
            val isExpanded = expandedMap[category] == true
            val triState = when {
                allSelected -> ToggleableState.On
                someSelected -> ToggleableState.Indeterminate
                else -> ToggleableState.Off
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colorScheme.surfaceContainerHigh)
            ) {
                // カテゴリー行: 三状態チェック（全選択／一部選択／解除）＋名前＋選択数バッジ＋展開矢印。
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            haptics.click()
                            expandedMap[category] = !isExpanded
                        }
                        .padding(end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TriStateCheckbox(
                        state = triState,
                        onClick = {
                            haptics.click()
                            onSelectedChange(if (allSelected) selected - itemSet else selected + itemSet)
                        },
                        modifier = Modifier.padding(start = 2.dp)
                    )
                    Text(
                        text = category.label,
                        color = colorScheme.onSurface,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 2.dp, top = 10.dp, bottom = 10.dp)
                    )
                    Surface(color = colorScheme.secondaryContainer, shape = CircleShape) {
                        Text(
                            text = "$selectedInCategory/${items.size}",
                            color = colorScheme.onSecondaryContainer,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                    Icon(
                        imageVector = if (isExpanded) AppIcons.ChevronDown else AppIcons.ChevronRight,
                        contentDescription = if (isExpanded) "折りたたむ" else "展開する",
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(start = 4.dp)
                            .size(18.dp)
                    )
                }
                if (isExpanded) {
                    Column(modifier = Modifier.padding(start = 8.dp, end = 8.dp, bottom = 6.dp)) {
                        items.forEach { item ->
                            val checked = item in selected
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        haptics.click()
                                        onSelectedChange(if (checked) selected - item else selected + item)
                                    }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { value ->
                                        onSelectedChange(
                                            if (value) selected + item else selected - item
                                        )
                                    }
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(start = 2.dp)
                                ) {
                                    Text(item.label, color = colorScheme.onSurface, fontSize = 12.sp)
                                    Text(
                                        item.description,
                                        color = colorScheme.onSurfaceVariant,
                                        fontSize = 10.sp,
                                        lineHeight = 14.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        if (!allowConfig) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "配置が固定のプリセットが対象のため、「配置・サイズ」は対象外です（表示・画面/デザイン/自動化・詳細設定のみ選べます）。",
                color = colorScheme.onSurfaceVariant,
                fontSize = 10.sp,
                lineHeight = 14.sp
            )
        }
    }
}

/** v2.1.2: 「他のレイアウトから設定をコピー（取り込み）」ダイアログ。v2.1.5: 項目を細分化しカテゴリー別アコーディオンに。 */
@Composable
internal fun CopySettingsFromDialog(
    currentId: String,
    library: LayoutLibrary,
    allowConfigCopy: Boolean = true,
    onDismiss: () -> Unit,
    onCopy: (source: LayoutDefinition, items: Set<LayoutCopyItem>) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()
    val candidates = remember(library, currentId) {
        library.builtIns().filter { it.id != currentId } + library.savedLayouts.filter { it.id != currentId }
    }
    var sourceId by remember { mutableStateOf<String?>(null) }
    var selectedItems by remember(allowConfigCopy) {
        mutableStateOf(LayoutCopyItems.availableItems(allowConfigCopy).toSet())
    }
    val selectedSource = candidates.firstOrNull { it.id == sourceId }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("他のレイアウトから設定をコピー") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "コピー元を選んでください（組み込み・マイプリセットからも取り込めます）。",
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                candidates.forEach { def ->
                    val selected = def.id == sourceId
                    Surface(
                        onClick = {
                            haptics.click()
                            sourceId = def.id
                        },
                        color = if (selected) colorScheme.primaryContainer else colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            RadioButton(selected = selected, onClick = null)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = def.name + if (def.kind == LayoutEntryKind.BUILT_IN || def.isUserPreset) "（プリセット）" else "",
                                    color = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                                    fontSize = 13.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = layoutVisibilitySummary(def.visibility) + " · " + layoutAppearanceSummary(def.appearance),
                                    color = if (selected) colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else colorScheme.onSurfaceVariant,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                SettingsGroupDivider()
                Text(
                    text = "コピーする内容（カテゴリーをタップで開いて項目ごとに選べます）",
                    color = colorScheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                )
                LayoutCopyItemAccordion(
                    selected = selectedItems,
                    onSelectedChange = { selectedItems = it },
                    allowConfig = allowConfigCopy
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = if (allowConfigCopy) {
                        "取り込むとこの編集画面の下書きに反映されます。「保存」を押すまで確定しません。"
                    } else {
                        "組み込みプリセットの配置は固定のため、配置はコピーされません。取り込むとこの編集画面の下書きに反映されます。「保存」を押すまで確定しません。"
                    },
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 10.sp,
                    lineHeight = 14.sp
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    selectedSource?.let { onCopy(it, selectedItems) }
                },
                enabled = selectedSource != null && selectedItems.isNotEmpty()
            ,
                shapes = ButtonDefaults.shapes()
) { Text("コピー") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text("キャンセル") }
        }
    )
}

/** v2.1.2: 「このレイアウトの設定を他のレイアウトへペースト」ダイアログ（複数選択可）。v2.1.5: 項目を細分化。 */
@Composable
internal fun PasteSettingsToDialog(
    currentId: String,
    sourceName: String,
    isDirty: Boolean,
    library: LayoutLibrary,
    onDismiss: () -> Unit,
    onPaste: (targetIds: Set<String>, items: Set<LayoutCopyItem>) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()
    val targets = remember(library, currentId) {
        // v2.1.4: 組み込みプリセットにもペーストできる（配置は固定のため無視される）。
        library.builtIns().filter { it.id != currentId } + library.savedLayouts.filter { it.id != currentId }
    }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var selectedItems by remember { mutableStateOf(LayoutCopyItems.availableItems(true).toSet()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("他のレイアウトへペースト") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "「$sourceName」の設定をペーストするレイアウトを選んでください（複数選択できます）。" +
                        "プリセット（組み込み・マイプリセット）にもペーストできます（配置は固定のため、配置はペーストされません）。",
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                if (targets.isEmpty()) {
                    Text(
                        text = "ペースト先になる他のレイアウトがありません。先に「一から新規作成（Custom）」や「カスタムとしてコピー」でレイアウトを作ってください。",
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                } else {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(vertical = 2.dp)
                    ) {
                        SlotPillButton(
                            text = "すべて選択",
                            active = targets.isNotEmpty() && selectedIds.size == targets.size,
                            singleLine = true,
                            onClick = {
                                haptics.click()
                                selectedIds = targets.map { it.id }.toSet()
                            }
                        )
                        SlotPillButton(
                            text = "選択を解除",
                            enabled = selectedIds.isNotEmpty(),
                            singleLine = true,
                            onClick = {
                                haptics.click()
                                selectedIds = emptySet()
                            }
                        )
                    }
                    targets.forEach { def ->
                        val checked = def.id in selectedIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    haptics.click()
                                    selectedIds = if (checked) selectedIds - def.id else selectedIds + def.id
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { v ->
                                    if (v) selectedIds = selectedIds + def.id else selectedIds = selectedIds - def.id
                                }
                            )
                            Column(modifier = Modifier
                                .weight(1f)
                                .padding(start = 4.dp)
                            ) {
                                Text(
                                    text = def.name + if (def.kind == LayoutEntryKind.BUILT_IN || def.isUserPreset) "（プリセット）" else "",
                                    color = colorScheme.onSurface,
                                    fontSize = 13.sp,
                                    fontWeight = if (checked) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = layoutVisibilitySummary(def.visibility) + " · " + layoutAppearanceSummary(def.appearance),
                                    color = colorScheme.onSurfaceVariant,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                SettingsGroupDivider()
                Text(
                    text = "ペーストする内容（カテゴリーをタップで開いて項目ごとに選べます）",
                    color = colorScheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                )
                LayoutCopyItemAccordion(
                    selected = selectedItems,
                    onSelectedChange = { selectedItems = it },
                    allowConfig = true
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = (if (isDirty) "編集中の内容（未保存の変更を含む）をペーストします。" else "このレイアウトの設定をペーストします。") +
                        "ペースト先にはすぐ保存されます（この編集画面の下書きは変わりません）。",
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 10.sp,
                    lineHeight = 14.sp
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onPaste(selectedIds, selectedItems)
                },
                enabled = selectedIds.isNotEmpty() && selectedItems.isNotEmpty()
            ,
                shapes = ButtonDefaults.shapes()
) { Text("ペースト") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text("キャンセル") }
        }
    )
}
