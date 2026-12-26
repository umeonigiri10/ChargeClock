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
 * v2.1.0: 「画面設定」→「時間帯切り替え」。
 *
 * 本番用と疑似用で時間帯設定（デフォルトレイアウト・時間帯一覧）を完全に独立させて編集する。
 * レイアウト本体は共通ライブラリの保存済みデータを参照する。
 * 時間帯の重複は保存不可（24 時間・日またぎも正しく判定）。どの時間帯にも該当しない時間は
 * そのモードのデフォルトレイアウトを表示する。
 */
@Composable
internal fun LayoutScheduleCategory(
    repository: LayoutRepository?,
    library: LayoutLibrary,
    realPlan: ProfileLayoutPlan,
    pseudoPlan: ProfileLayoutPlan,
    onOpenLayouts: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()
    var profileName by rememberSaveable { mutableStateOf(SettingsProfile.REAL_SCREENSAVER.name) }
    val profile = SettingsProfile.entries.firstOrNull { it.name == profileName }
        ?: SettingsProfile.REAL_SCREENSAVER
    val plan = if (profile == SettingsProfile.REAL_SCREENSAVER) realPlan else pseudoPlan
    val minuteOfDay = rememberMinuteOfDayTick()
    val resolution = remember(library, plan, minuteOfDay) {
        LayoutResolver.resolveWithRule(library, plan, minuteOfDay)
    }
    val defaultDef = library.find(plan.defaultLayoutId)
    val defaultName = defaultDef?.name ?: "（未設定）"

    var creatingBand by remember { mutableStateOf(false) }
    var editingBandId by remember { mutableStateOf<String?>(null) }
    var changingDefault by remember { mutableStateOf(false) }
    var scheduleMessage by remember { mutableStateOf<String?>(null) }

    fun updatePlan(transform: (ProfileLayoutPlan) -> ProfileLayoutPlan): Boolean {
        val result = repository?.updatePlan(profile, transform)
        return when (result) {
            null -> true
            LayoutRepository.PlanSaveResult.Saved -> true
            is LayoutRepository.PlanSaveResult.Overlap -> {
                scheduleMessage = "「${LayoutTimeBandRules.rangeText(result.candidate)}」は「${LayoutTimeBandRules.rangeText(result.conflict)}」と重なっているため保存できません"
                false
            }
            is LayoutRepository.PlanSaveResult.UnknownLayout -> {
                scheduleMessage = "指定したレイアウトが見つからないため保存できません"
                false
            }
            is LayoutRepository.PlanSaveResult.TooManyBands -> {
                scheduleMessage = "時間帯は最大 ${result.limit} 件までです"
                false
            }
            is LayoutRepository.PlanSaveResult.InvalidBand -> {
                scheduleMessage = "時間帯の時刻が不正です"
                false
            }
            LayoutRepository.PlanSaveResult.SaveFailed -> {
                scheduleMessage = "保存できませんでした"
                false
            }
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "本番用と疑似用で時間帯設定は完全に独立しています（レイアウト本体は共通ライブラリを参照します）。時間帯の重複は保存できません。どの時間帯にも該当しない時間は、そのモードのデフォルトレイアウトを表示します。",
            color = colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(start = 6.dp, end = 6.dp, bottom = 10.dp)
        )

        // 本番／疑似の切替
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SettingsProfile.entries.forEach { option ->
                val selected = option == profile
                Surface(
                    onClick = {
                        if (!selected) haptics.click()
                        profileName = option.name
                        scheduleMessage = null
                    },
                    color = if (selected) colorScheme.primaryContainer else colorScheme.surfaceContainerHigh,
                    shape = CircleShape,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "${option.shortLabel}用の時間帯",
                        color = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "編集中: ${profile.label}（${profile.shortLabel}）",
            color = colorScheme.primary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        val message = scheduleMessage
        if (!message.isNullOrBlank()) {
            Surface(
                color = colorScheme.errorContainer,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = message,
                        color = colorScheme.onErrorContainer,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { scheduleMessage = null }, shapes = ButtonDefaults.shapes()) { Text("閉じる") }
                }
            }
        }

        // いまの状態
        SettingsGroupCard(title = "いまの状態（${LayoutTimeBandRules.formatTime(minuteOfDay)}）") {
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                val statusText = when {
                    !plan.scheduleEnabled -> "時間帯の自動切替は OFF です。デフォルト（$defaultName）を表示します。"
                    resolution.scheduled && resolution.band != null ->
                        "${LayoutTimeBandRules.rangeText(resolution.band)} の時間帯 → 「${resolution.definition.name}」を表示します"
                    else -> "どの時間帯にも該当しないため、デフォルト（$defaultName）を表示します。"
                }
                Text(
                    text = statusText,
                    color = if (resolution.scheduled) colorScheme.primary else colorScheme.onSurface,
                    fontSize = 13.sp,
                    lineHeight = 18.sp,
                    fontWeight = if (resolution.scheduled) FontWeight.SemiBold else FontWeight.Normal
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "デフォルトレイアウト: $defaultName（${defaultDef?.let { layoutVisibilitySummary(it.visibility) } ?: "未設定"}）",
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // デフォルトレイアウト
        SettingsGroupCard(title = "デフォルトレイアウト（${profile.shortLabel}）") {
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                Text(
                    text = "どの時間帯にも該当しない時間に表示するレイアウトを、${profile.shortLabel}用として選びます。保存済み・プリセットのどちらからでも指定できます。",
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                FilledTonalButton(
                    onClick = {
                        haptics.click()
                        changingDefault = true
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CcTouch.CompactMin)
                ) {
                    Text("デフォルトレイアウトを変更（現在: $defaultName）", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 時間帯一覧
        SettingsGroupCard(title = "時間帯（${profile.shortLabel}・${plan.bands.size}/${LayoutTimeBandRules.MAX_BANDS}）") {
            SettingToggle(
                label = "時間帯でレイアウトを自動切替",
                subtitle = "ONにすると、登録した時間帯に従ってレイアウトを自動で切り替えます（スクリーンセーバー起動中も時刻をまたいだ時点で切り替わります）",
                checked = plan.scheduleEnabled
            ) { v ->
                updatePlan { it.copy(scheduleEnabled = v) }
            }
            SettingsGroupDivider()
            if (plan.bands.isEmpty()) {
                Text(
                    text = "時間帯はまだありません。「＋ 時間帯を追加」から自由に時刻を指定して作成できます。24時間すべてを埋める必要はありません。",
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                plan.bands.forEachIndexed { index, band ->
                    if (index > 0) SettingsGroupDivider()
                    val target = library.find(band.layoutId)
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "${LayoutTimeBandRules.rangeText(band)} → ${target?.name ?: "（レイアウトが見つかりません）"}",
                                    color = if (band.enabled) colorScheme.onSurface else colorScheme.onSurfaceVariant,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    lineHeight = 19.sp
                                )
                                val note = buildList {
                                    if (LayoutTimeBandRules.crossesMidnight(band)) add("日またぎ（翌日まで）")
                                    if (LayoutTimeBandRules.isAllDay(band)) add("終日")
                                    if (!band.enabled) add("OFF（適用しません）")
                                }.joinToString(" · ")
                                if (note.isNotEmpty()) {
                                    Text(
                                        text = note,
                                        color = colorScheme.onSurfaceVariant,
                                        fontSize = 11.sp,
                                        lineHeight = 15.sp
                                    )
                                }
                            }
                            Switch(
                                checked = band.enabled,
                                onCheckedChange = { v ->
                                    haptics.click()
                                    updatePlan { current ->
                                        current.copy(
                                            bands = current.bands.map {
                                                if (it.id == band.id) it.copy(enabled = v) else it
                                            }
                                        )
                                    }
                                }
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SlotPillButton(text = "編集", onClick = {
                                haptics.click()
                                editingBandId = band.id
                            })
                            SlotPillButton(text = "削除", onClick = {
                                haptics.click()
                                updatePlan { current ->
                                    current.copy(bands = current.bands.filterNot { it.id == band.id })
                                }
                            })
                        }
                    }
                }
            }
            SettingsGroupDivider()
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                FilledTonalButton(
                    onClick = {
                        haptics.click()
                        creatingBand = true
                    },
                    enabled = plan.bands.size < LayoutTimeBandRules.MAX_BANDS,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CcTouch.CompactMin)
                ) {
                    Text(
                        text = if (plan.bands.size >= LayoutTimeBandRules.MAX_BANDS) {
                            "時間帯の上限（${LayoutTimeBandRules.MAX_BANDS}件）に達しています"
                        } else {
                            "＋ 時間帯を追加（残り ${LayoutTimeBandRules.MAX_BANDS - plan.bands.size}件）"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (plan.bands.isEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    SlotPillButton(text = "サンプルを追加（朝 06:00〜09:00 → Dashboard / 夜 22:00〜06:00 → Minimal）", onClick = {
                        haptics.click()
                        val now = System.currentTimeMillis()
                        val sampleMorning = LayoutTimeBand(
                            id = LayoutTimeBandRules.newBandId(now, plan.bands),
                            startMinute = 6 * 60,
                            endMinute = 9 * 60,
                            layoutId = LayoutLibrary.builtInId(LayoutPreset.DASHBOARD),
                            enabled = true
                        )
                        val sampleNight = LayoutTimeBand(
                            id = LayoutTimeBandRules.newBandId(now + 1, plan.bands + sampleMorning),
                            startMinute = 22 * 60,
                            endMinute = 6 * 60,
                            layoutId = LayoutLibrary.builtInId(LayoutPreset.MINIMAL),
                            enabled = true
                        )
                        updatePlan { it.copy(bands = it.bands + sampleMorning + sampleNight, scheduleEnabled = true) }
                    })
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "時間帯は自由な時刻で追加できます（朝・昼・夜などの固定区分はありません）。22:00〜06:00 のように開始より終了が早い時刻は日またぎ（翌日まで）です。開始と終了を同じにすると終日になります。重複する時間帯は保存できません。",
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
        SlotPillButton(text = "レイアウト一覧を開く", onClick = {
            haptics.click()
            onOpenLayouts()
        })
        Spacer(modifier = Modifier.height(8.dp))
    }

    // 追加ダイアログの初期値と ID は、ダイアログを開いたときに一度だけ作る
    // （親が再コンポーズされるたびに ID が変わって入力がリセットされるのを防ぐ）。
    val creatingInitial: LayoutTimeBand? = remember(creatingBand, plan.bands, plan.defaultLayoutId) {
        if (!creatingBand) {
            null
        } else {
            LayoutTimeBand(
                id = LayoutTimeBandRules.newBandId(System.currentTimeMillis(), plan.bands),
                startMinute = 22 * 60,
                endMinute = 6 * 60,
                layoutId = library.all().firstOrNull { it.id == plan.defaultLayoutId }?.id
                    ?: LayoutLibrary.DEFAULT_LAYOUT_ID,
                enabled = true
            )
        }
    }
    if (creatingInitial != null) {
        TimeBandDialog(
            title = "時間帯を追加",
            confirmLabel = "追加",
            initial = creatingInitial,
            existing = plan.bands,
            library = library,
            onDismiss = { creatingBand = false },
            onConfirm = { band ->
                creatingBand = false
                updatePlan { current ->
                    current.copy(bands = current.bands + band)
                }
            }
        )
    }

    val editingBand = editingBandId?.let { id -> plan.bands.firstOrNull { it.id == id } }
    if (editingBand != null) {
        TimeBandDialog(
            title = "時間帯を編集",
            confirmLabel = "保存",
            initial = editingBand,
            existing = plan.bands,
            library = library,
            onDismiss = { editingBandId = null },
            onConfirm = { updated ->
                editingBandId = null
                updatePlan { current ->
                    current.copy(
                        bands = current.bands.map { if (it.id == editingBand.id) updated.copy(id = editingBand.id) else it }
                    )
                }
            }
        )
    }

    if (changingDefault) {
        DefaultLayoutDialog(
            currentId = plan.defaultLayoutId,
            library = library,
            onDismiss = { changingDefault = false },
            onConfirm = { layoutId ->
                changingDefault = false
                updatePlan { it.copy(defaultLayoutId = layoutId) }
            }
        )
    }
}

/** デフォルトレイアウトを選ぶダイアログ（プリセット＋保存済み）。 */
@Composable
internal fun DefaultLayoutDialog(
    currentId: String,
    library: LayoutLibrary,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()
    var selectedId by remember(currentId) { mutableStateOf(currentId) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("デフォルトレイアウトを選択") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "どの時間帯にも該当しない時間に表示するレイアウトです。",
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                library.all().forEach { def ->
                    val selected = def.id == selectedId
                    Surface(
                        onClick = {
                            haptics.click()
                            selectedId = def.id
                        },
                        color = if (selected) colorScheme.primaryContainer else colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp)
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
                                    text = layoutVisibilitySummary(def.visibility),
                                    color = if (selected) colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else colorScheme.onSurfaceVariant,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(selectedId) },
                enabled = library.find(selectedId) != null
            ,
                shapes = ButtonDefaults.shapes()
) { Text("決定") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text("キャンセル") }
        }
    )
}

/** 時間帯の追加・編集ダイアログ（重複は保存不可）。 */
@Composable
internal fun TimeBandDialog(
    title: String,
    confirmLabel: String,
    initial: LayoutTimeBand,
    existing: List<LayoutTimeBand>,
    library: LayoutLibrary,
    onDismiss: () -> Unit,
    onConfirm: (LayoutTimeBand) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()
    var startMinutes by remember(initial.id) { mutableIntStateOf(initial.startMinute.coerceIn(0, 1439)) }
    var endMinutes by remember(initial.id) { mutableIntStateOf(initial.endMinute.coerceIn(0, 1439)) }
    var layoutId by remember(initial.id) {
        mutableStateOf(library.find(initial.layoutId)?.id ?: LayoutLibrary.DEFAULT_LAYOUT_ID)
    }

    val candidate = LayoutTimeBand(
        id = initial.id,
        startMinute = startMinutes,
        endMinute = endMinutes,
        layoutId = layoutId,
        enabled = initial.enabled
    )
    val conflict = remember(candidate, existing) { LayoutTimeBandRules.conflict(candidate, existing) }
    val targetExists = library.find(layoutId) != null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "よく使う時間帯（任意の時刻を下で指定できます）",
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 11.sp
                )
                Spacer(modifier = Modifier.height(4.dp))
                val quickRanges = listOf(
                    Triple("夜間 22:00〜06:00", 22 * 60, 6 * 60),
                    Triple("朝 06:00〜09:00", 6 * 60, 9 * 60),
                    Triple("昼 09:00〜18:00", 9 * 60, 18 * 60),
                    Triple("夜 18:00〜22:00", 18 * 60, 22 * 60)
                )
                quickRanges.chunked(2).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        rowItems.forEach { (label, s, e) ->
                            val selected = startMinutes == s && endMinutes == e
                            Surface(
                                onClick = {
                                    haptics.click()
                                    startMinutes = s
                                    endMinutes = e
                                },
                                color = if (selected) colorScheme.primaryContainer else colorScheme.surfaceContainerHigh,
                                shape = CircleShape,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = label,
                                    color = if (selected) colorScheme.onPrimaryContainer else colorScheme.onSurface,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(vertical = 7.dp, horizontal = 4.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text("開始時刻", color = colorScheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                BandTimeStepper(minutes = startMinutes, onChange = { startMinutes = it })
                Spacer(modifier = Modifier.height(2.dp))
                Text("終了時刻", color = colorScheme.onSurface, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                BandTimeStepper(minutes = endMinutes, onChange = { endMinutes = it })

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${LayoutTimeBandRules.rangeText(candidate)}（" +
                        when {
                            LayoutTimeBandRules.isAllDay(candidate) -> "終日"
                            LayoutTimeBandRules.crossesMidnight(candidate) -> "日またぎ・翌日まで"
                            else -> "同じ日"
                        } + "）",
                    color = colorScheme.primary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (LayoutTimeBandRules.isAllDay(candidate)) {
                    Text(
                        text = "終日は 24 時間すべてに一致するため、ほかの時間帯とは併用できません。",
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "この時間帯に表示するレイアウト",
                    color = colorScheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(2.dp))
                library.all().forEach { def ->
                    val selected = def.id == layoutId
                    Surface(
                        onClick = {
                            haptics.click()
                            layoutId = def.id
                        },
                        color = if (selected) colorScheme.primaryContainer else colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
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
                                    text = layoutVisibilitySummary(def.visibility),
                                    color = if (selected) colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else colorScheme.onSurfaceVariant,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (conflict != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(color = colorScheme.errorContainer, shape = RoundedCornerShape(12.dp)) {
                        Text(
                            text = "「${LayoutTimeBandRules.rangeText(conflict)}」と重なっています。時間帯は重複させられません。",
                            color = colorScheme.onErrorContainer,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(candidate) },
                enabled = conflict == null && targetExists
            ,
                shapes = ButtonDefaults.shapes()
) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text("キャンセル") }
        }
    )
}

/** 時・分のステッパー（時は ±1時間、分は ±5分、0:00〜23:55 を折り返す）。 */
@Composable
internal fun BandTimeStepper(
    minutes: Int,
    onChange: (Int) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()
    val safe = minutes.coerceIn(0, 1439)
    val hour = safe / 60
    val minute = safe % 60
    val day = 24 * 60
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        BandStepButton("−", onClick = {
            haptics.click()
            onChange((safe - 60 + day) % day)
        })
        Text(
            text = "${hour}時",
            color = colorScheme.onSurface,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(38.dp)
        )
        BandStepButton("＋", onClick = {
            haptics.click()
            onChange((safe + 60) % day)
        })
        Spacer(modifier = Modifier.width(4.dp))
        BandStepButton("−", onClick = {
            haptics.click()
            onChange((safe - LayoutTimeBandRules.MINUTE_STEP + day) % day)
        })
        Text(
            text = String.format(java.util.Locale.US, "%02d分", minute),
            color = colorScheme.onSurface,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(44.dp)
        )
        BandStepButton("＋", onClick = {
            haptics.click()
            onChange((safe + LayoutTimeBandRules.MINUTE_STEP) % day)
        })
    }
}

@Composable
internal fun BandStepButton(label: String, onClick: () -> Unit) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        color = colorScheme.surfaceContainerHigh,
        shape = CircleShape
    ) {
        Text(
            text = label,
            color = colorScheme.onSurface,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .width(30.dp)
                .padding(vertical = 6.dp)
        )
    }
}
