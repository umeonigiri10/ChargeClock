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
 * v2.1.0: 「画面設定」→「レイアウト」。
 *
 * プリセットレイアウト（Dashboard / Music / Minimal）と保存済みレイアウトを
 * 1 つの共通ライブラリとして一覧表示し、編集・複製・名前変更・削除・プレビュー・
 * 初期状態へのリセットを扱う。レイアウト本体は本番・疑似で共有する。
 */
@Composable
internal fun LayoutLibraryCategory(
    repository: LayoutRepository?,
    library: LayoutLibrary,
    realPlan: ProfileLayoutPlan,
    pseudoPlan: ProfileLayoutPlan,
    notices: List<String>,
    previewContent: (@Composable (LayoutDefinition, ((WidgetId) -> Unit)?, (() -> Unit)?) -> Unit)?,
    editingId: String?,
    onEditingIdChange: (String?) -> Unit,
    /** v2.1.12: 端末の戻る・「設定」戻るピルからの編集画面終了要求（カウンター）。 */
    exitRequestToken: Int = 0,
    /** v2.1.13: カードタップから対応する設定を開く要求。 */
    widgetSettingsFocus: WidgetSettingsFocus? = null,
    onWidgetSettingsFocusConsumed: () -> Unit = {},
    onOpenFullPreview: (LayoutFullPreviewTarget) -> Unit,
    onOpenDragEditPreview: (String) -> Unit,
    onOpenSchedule: () -> Unit,
    /** v2.1.3: レイアウト編集画面の RSS ニュース下書きをリポジトリへ反映する（プレビュー即時更新）。 */
    onApplyNewsSettings: (NewsSettings) -> Unit = {},
    /** v2.1.3: RSS ニュースを今すぐ更新する（下書きの設定で取得）。 */
    onRefreshNews: (NewsSettings) -> Unit = {},
    /** v2.1.3: レイアウト編集画面の RSS ニュース下書き表示用の状態。 */
    newsState: NewsUiState = NewsUiState()
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()

    // v2.1.4: 編集中のレイアウト ID は SettingsScreen へ持ち上げ、端末の戻る操作で
    //   編集画面 → レイアウト一覧へ1段戻せるようにした。
    // 一覧で使うダイアログの状態
    var renamingId by remember { mutableStateOf<String?>(null) }
    var duplicatingId by remember { mutableStateOf<String?>(null) }
    var copyingPreset by remember { mutableStateOf<LayoutPreset?>(null) }
    // v2.1.4: ユーザー追加プリセット（マイプリセット）のコピー・プリセット解除ダイアログ
    var copyingUserPresetId by remember { mutableStateOf<String?>(null) }
    var demotingPresetId by remember { mutableStateOf<String?>(null) }
    var blockedPresetDemote by remember {
        mutableStateOf<Pair<LayoutDefinition, Map<SettingsProfile, LayoutRepository.LayoutUsage>>?>(null)
    }
    // v2.1.2: 一から新規作成（Custom）の名前入力ダイアログ
    var creatingBlank by remember { mutableStateOf(false) }
    var blockedDelete by remember { mutableStateOf<Pair<LayoutDefinition, Map<SettingsProfile, LayoutRepository.LayoutUsage>>?>(null) }
    var deletingId by remember { mutableStateOf<String?>(null) }
    var confirmingResetAll by remember { mutableStateOf(false) }
    var actionMessage by remember { mutableStateOf<String?>(null) }

    val currentEditing: LayoutDefinition? = editingId?.let { id -> library.find(id) }

    if (currentEditing != null) {
        // v2.1.4: 全画面プレビューからも同じ下書きを直接編集できるよう、
        //   下書きの状態をここで持ってプレビューへ渡す。
        val draftState = remember(currentEditing.id, currentEditing.updatedAt) {
            mutableStateOf(currentEditing)
        }
        LayoutEditorContent(
            original = currentEditing,
            draftState = draftState,
            repository = repository,
            library = library,
            previewContent = previewContent,
            onOpenFullPreview = onOpenFullPreview,
            onBackToList = { onEditingIdChange(null) },
            exitRequestToken = exitRequestToken,
            widgetSettingsFocus = widgetSettingsFocus,
            onWidgetSettingsFocusConsumed = onWidgetSettingsFocusConsumed,
            onOpenSaved = { id -> onEditingIdChange(id) },
            onMessage = { actionMessage = it },
            onApplyNewsSettings = onApplyNewsSettings,
            onRefreshNews = onRefreshNews,
            newsState = newsState
        )
        return
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "レイアウトは本番・疑似で共有するライブラリです。レイアウトごとに配置・表示内容（ニュース・音楽・歌詞・通知・充電情報など）・詳細設定（時計・歌詞・ニュース・通知）・画面設定（画面の向き・デザイン・明るさ・自動化）を独立して持ち、時間帯切り替え画面で各時間帯に割り当てられます。",
            color = colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(start = 6.dp, end = 6.dp, bottom = 10.dp)
        )

        if (notices.isNotEmpty()) {
            SettingsGroupCard(title = "移行のお知らせ") {
                notices.forEach { notice ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            text = "・$notice",
                            color = colorScheme.onSurface,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                FilledTonalButton(
                    onClick = {
                        haptics.click()
                        repository?.dismissMigrationNotices()
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.height(CcTouch.CompactMin)
                ) { Text("確認して閉じる", fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        val message = actionMessage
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
                    TextButton(onClick = { actionMessage = null }, shapes = ButtonDefaults.shapes()) { Text("閉じる") }
                }
            }
        }

        // ------------------------------------------------ プリセット
        SettingsGroupCard(title = "プリセットレイアウト（組み込み・マイプリセット）") {
            LayoutPreset.entries.filter { it != LayoutPreset.CUSTOM }.forEachIndexed { index, preset ->
                if (index > 0) SettingsGroupDivider()
                val def = library.find(LayoutLibrary.builtInId(preset))
                if (def == null) {
                    SettingInfoRow(title = preset.label, subtitle = preset.description)
                } else {
                    val usages = buildList {
                        if (realPlan.defaultLayoutId == def.id) add("本番: デフォルト")
                        if (pseudoPlan.defaultLayoutId == def.id) add("疑似: デフォルト")
                        val realBands = realPlan.bands.count { it.layoutId == def.id }
                        val pseudoBands = pseudoPlan.bands.count { it.layoutId == def.id }
                        if (realBands > 0) add("本番: 時間帯 ${realBands}件")
                        if (pseudoBands > 0) add("疑似: 時間帯 ${pseudoBands}件")
                    }
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = preset.label,
                                color = colorScheme.onSurface,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(color = colorScheme.secondaryContainer, shape = CircleShape) {
                                Text(
                                    text = "プリセット",
                                    color = colorScheme.onSecondaryContainer,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = preset.description,
                            color = colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        )
                        // v2.1.4: プリセットに保存された表示・画面・詳細設定のサマリー
                        Text(
                            text = "${layoutVisibilitySummary(def.visibility)} · ${layoutAppearanceSummary(def.appearance)}",
                            color = colorScheme.onSurfaceVariant,
                            fontSize = 10.sp,
                            lineHeight = 15.sp
                        )
                        if (usages.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = usages.joinToString(" / "),
                                color = colorScheme.primary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        // v2.1.5: 「編集」「プレビュー」「カスタムとしてコピー」を折り返さず 1 行に収める。
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // v2.1.4: 組み込みプリセットも配置以外の設定は直接編集できる。
                            SlotPillButton(text = "編集", active = true, singleLine = true, onClick = {
                                haptics.click()
                                onEditingIdChange(def.id)
                            })
                            SlotPillButton(text = "プレビュー", singleLine = true, onClick = {
                                haptics.click()
                                onOpenFullPreview(LayoutFullPreviewTarget.BuiltIn(def))
                            })
                            SlotPillButton(text = "カスタムとしてコピー", singleLine = true, onClick = {
                                haptics.click()
                                copyingPreset = preset
                            })
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "組み込みプリセットは、カードの位置・サイズ以外の設定（表示・画面/デザイン/自動化・詳細設定）をそのまま編集できます。カードの自由配置まで編集したいときは「カスタムとしてコピー」で保存済みレイアウトを作ってください。",
                            color = colorScheme.onSurfaceVariant,
                            fontSize = 10.sp,
                            lineHeight = 14.sp
                        )
                    }
                }
            }

            // v2.1.4: 保存済みレイアウトから「プリセットに追加」したマイプリセット
            SettingsGroupDivider()
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                Text(
                    text = "マイプリセット（追加したプリセット）",
                    color = colorScheme.primary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
                val userPresets = library.userPresets()
                if (userPresets.isEmpty()) {
                    Text(
                        text = "まだマイプリセットはありません。下の保存済みレイアウトにある「プリセットに追加」を押すと、ここに追加されます。",
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                } else {
                    userPresets.forEachIndexed { index, def ->
                        if (index > 0) SettingsGroupDivider()
                        val realUsage = layoutUsageOf(realPlan, def.id)
                        val pseudoUsage = layoutUsageOf(pseudoPlan, def.id)
                        Column(modifier = Modifier.padding(vertical = 8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = def.name,
                                    color = colorScheme.onSurface,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(color = colorScheme.secondaryContainer, shape = CircleShape) {
                                    Text(
                                        text = if (realUsage.used || pseudoUsage.used) "使用中 · マイプリセット" else "マイプリセット",
                                        color = colorScheme.onSecondaryContainer,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${layoutConfigSummary(def.config)} · ${layoutVisibilitySummary(def.visibility)}",
                                color = colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                                lineHeight = 16.sp
                            )
                            Text(
                                text = layoutAppearanceSummary(def.appearance),
                                color = colorScheme.onSurfaceVariant,
                                fontSize = 10.sp,
                                lineHeight = 15.sp
                            )
                            val usageText = buildList {
                                if (realUsage.used) add(layoutUsageText(SettingsProfile.REAL_SCREENSAVER, realUsage))
                                if (pseudoUsage.used) add(layoutUsageText(SettingsProfile.PSEUDO_SCREENSAVER, pseudoUsage))
                            }
                            if (usageText.isNotEmpty()) {
                                Text(
                                    text = usageText.joinToString(" / "),
                                    color = colorScheme.primary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            // v2.1.5: 「編集」「プレビュー」「カスタムとしてコピー」を折り返さず 1 行に収める。
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SlotPillButton(text = "編集", active = true, singleLine = true, onClick = {
                                    haptics.click()
                                    onEditingIdChange(def.id)
                                })
                                SlotPillButton(text = "プレビュー", singleLine = true, onClick = {
                                    haptics.click()
                                    onOpenFullPreview(LayoutFullPreviewTarget.BuiltIn(def))
                                })
                                SlotPillButton(text = "カスタムとしてコピー", singleLine = true, onClick = {
                                    haptics.click()
                                    copyingUserPresetId = def.id
                                })
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SlotPillButton(text = "プリセットから削除", singleLine = true, onClick = {
                                    haptics.click()
                                    demotingPresetId = def.id
                                })
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "カードの配置は固定で、それ以外の設定は「編集」から変更できます。",
                                color = colorScheme.onSurfaceVariant,
                                fontSize = 10.sp,
                                lineHeight = 14.sp
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // ------------------------------------------------ 保存済みレイアウト
        val regularSavedLayouts = library.regularSavedLayouts()
        SettingsGroupCard(title = "保存済みレイアウト（${regularSavedLayouts.size}件 · マイプリセット ${library.userPresets().size}件 / 上限 ${LayoutLibrary.MAX_SAVED_LAYOUTS}）") {
            // v2.1.2: 一から新規作成（Custom）— 真っさらな Custom レイアウトを作ってそのまま編集画面へ。
            Column(modifier = Modifier.padding(top = 8.dp, bottom = 6.dp)) {
                FilledTonalButton(
                    onClick = {
                        haptics.click()
                        creatingBlank = true
                    },
                    enabled = library.savedLayouts.size < LayoutLibrary.MAX_SAVED_LAYOUTS,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CcTouch.CompactMin)
                ) {
                    Text(
                        text = if (library.savedLayouts.size >= LayoutLibrary.MAX_SAVED_LAYOUTS) {
                            "保存できる上限（${LayoutLibrary.MAX_SAVED_LAYOUTS}件）に達しています"
                        } else {
                            "＋ 一から新規作成（Custom）"
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "真っさらな Custom レイアウトを名前を付けて作成し、そのまま編集画面へ進みます。時計だけを表示した状態から、ウィジェットの表示や配置を自由に組み立てられます。",
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
            SettingsGroupDivider()
            if (regularSavedLayouts.isEmpty()) {
                Text(
                    text = "まだ保存済みレイアウトはありません。上の「一から新規作成（Custom）」、またはプリセットの「カスタムとしてコピー」で名前を付けて保存・編集できます。マイプリセットに追加したレイアウトは上のプリセット欄に表示されます。",
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                regularSavedLayouts.forEachIndexed { index, def ->
                    if (index > 0) SettingsGroupDivider()
                    val realUsage = layoutUsageOf(realPlan, def.id)
                    val pseudoUsage = layoutUsageOf(pseudoPlan, def.id)
                    Column(modifier = Modifier.padding(vertical = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = def.name,
                                color = colorScheme.onSurface,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f)
                            )
                            if (realUsage.used || pseudoUsage.used) {
                                Surface(color = colorScheme.primaryContainer, shape = CircleShape) {
                                    Text(
                                        text = "使用中",
                                        color = colorScheme.onPrimaryContainer,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${layoutConfigSummary(def.config)} · ${layoutVisibilitySummary(def.visibility)}",
                            color = colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        )
                        Text(
                            text = layoutAppearanceSummary(def.appearance),
                            color = colorScheme.onSurfaceVariant,
                            fontSize = 10.sp,
                            lineHeight = 15.sp
                        )
                        val usageText = buildList {
                            if (realUsage.used) add(layoutUsageText(SettingsProfile.REAL_SCREENSAVER, realUsage))
                            if (pseudoUsage.used) add(layoutUsageText(SettingsProfile.PSEUDO_SCREENSAVER, pseudoUsage))
                        }
                        if (usageText.isNotEmpty()) {
                            Text(
                                text = usageText.joinToString(" / "),
                                color = colorScheme.primary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SlotPillButton(text = "編集", active = true, onClick = {
                                haptics.click()
                                onEditingIdChange(def.id)
                            })
                            SlotPillButton(text = "プレビュー", singleLine = true, onClick = {
                                haptics.click()
                                onOpenFullPreview(LayoutFullPreviewTarget.Saved(def.id, def))
                            })
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (def.config.preset == LayoutPreset.CUSTOM && def.config.freePlacement) {
                                SlotPillButton(text = "ドラッグ配置編集", singleLine = true, onClick = {
                                    haptics.click()
                                    onOpenDragEditPreview(def.id)
                                })
                            }
                            SlotPillButton(text = "複製", singleLine = true, onClick = {
                                haptics.click()
                                duplicatingId = def.id
                            })
                            SlotPillButton(text = "名前変更", singleLine = true, onClick = {
                                haptics.click()
                                renamingId = def.id
                            })
                            SlotPillButton(text = "削除", singleLine = true, onClick = {
                                haptics.click()
                                // v2.1.1: 即削除せず、確認ダイアログをワンクッション挟む。
                                deletingId = def.id
                            })
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SlotPillButton(text = "プリセットに追加", singleLine = true, onClick = {
                                haptics.click()
                                if (repository?.setLayoutUserPreset(def.id, true) != true) {
                                    actionMessage = "プリセットに追加できませんでした"
                                }
                            })
                        }
                    }
                }
            }
            SettingsGroupDivider()
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                Text(
                    text = "レイアウトの削除は、本番・疑似のデフォルトや時間帯に使われている場合はできません。先に時間帯切り替え画面で別のレイアウトへ変更してください。",
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        SettingsGroupCard(title = "初期状態へのリセット") {
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                Text(
                    text = "保存済みレイアウト・マイプリセット・組み込みプリセットの編集内容をすべて消して、本番・疑似の時間帯プランも初期状態（デフォルト = Dashboard、時間帯なし）に戻します。音楽プレーヤー・歌詞・RSS フィード・通知の設定には影響しません。",
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                FilledTonalButton(
                    onClick = {
                        haptics.click()
                        confirmingResetAll = true
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CcTouch.CompactMin)
                ) { Text("すべて初期状態にリセット", fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
            }
        }
    }

    // ------------------------------------------------ ダイアログ群

    val renameTarget = renamingId?.let { library.findSaved(it) }
    if (renameTarget != null) {
        LayoutNameDialog(
            title = "レイアウト名を変更",
            initialName = renameTarget.name,
            confirmLabel = "変更",
            onDismiss = { renamingId = null },
            onConfirm = { name ->
                renamingId = null
                if (repository?.renameLayout(renameTarget.id, name) != true) {
                    actionMessage = "名前を変更できませんでした"
                }
            }
        )
    }

    val duplicateTarget = duplicatingId?.let { library.findSaved(it) }
    if (duplicateTarget != null) {
        LayoutNameDialog(
            title = "レイアウトを複製",
            initialName = LayoutLibrary.uniqueName("${duplicateTarget.name} のコピー", library.savedLayouts),
            confirmLabel = "複製",
            onDismiss = { duplicatingId = null },
            onConfirm = { name ->
                duplicatingId = null
                val created = repository?.duplicateLayout(duplicateTarget.id, name)
                if (created == null) {
                    actionMessage = "複製できませんでした（保存上限 ${LayoutLibrary.MAX_SAVED_LAYOUTS}件の可能性があります）"
                }
            }
        )
    }

    val presetCopy = copyingPreset
    if (presetCopy != null) {
        LayoutNameDialog(
            title = "${presetCopy.label} をカスタムとしてコピー",
            initialName = LayoutLibrary.uniqueName("${presetCopy.label} のコピー", library.savedLayouts),
            confirmLabel = "コピーを作成",
            onDismiss = { copyingPreset = null },
            onConfirm = { name ->
                copyingPreset = null
                val created = repository?.copyPresetToSaved(presetCopy, name)
                if (created == null) {
                    actionMessage = "コピーできませんでした（保存上限 ${LayoutLibrary.MAX_SAVED_LAYOUTS}件の可能性があります）"
                } else {
                    onEditingIdChange(created.id)
                }
            }
        )
    }

    // v2.1.4: マイプリセットをカスタム（通常の保存済みレイアウト）としてコピー
    val userPresetCopy = copyingUserPresetId?.let { library.findSaved(it) }
    if (userPresetCopy != null) {
        LayoutNameDialog(
            title = "${userPresetCopy.name} をカスタムとしてコピー",
            initialName = LayoutLibrary.uniqueName("${userPresetCopy.name} のコピー", library.savedLayouts),
            confirmLabel = "コピーを作成",
            onDismiss = { copyingUserPresetId = null },
            onConfirm = { name ->
                copyingUserPresetId = null
                val created = repository?.duplicateLayout(userPresetCopy.id, name)
                if (created == null) {
                    actionMessage = "コピーできませんでした（保存上限 ${LayoutLibrary.MAX_SAVED_LAYOUTS}件の可能性があります）"
                } else {
                    onEditingIdChange(created.id)
                }
            }
        )
    }

    // v2.1.4: マイプリセットをプリセットから外して保存済みレイアウトへ戻す
    val demoteTarget = demotingPresetId?.let { library.findSaved(it) }
    if (demoteTarget != null) {
        AlertDialog(
            onDismissRequest = { demotingPresetId = null },
            title = { Text("プリセットから削除") },
            text = {
                Text(
                    text = "「${demoteTarget.name}」をプリセットから削除して、保存済みレイアウトに戻しますか？\nレイアウト自体は保存済みとして残ります。",
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    haptics.click()
                    demotingPresetId = null
                    val usages = repository?.layoutUsage(demoteTarget.id).orEmpty()
                    if (usages.isNotEmpty()) {
                        blockedPresetDemote = demoteTarget to usages
                    } else if (repository?.setLayoutUserPreset(demoteTarget.id, false) != true) {
                        actionMessage = "プリセットから削除できませんでした"
                    }
                },
    shapes = ButtonDefaults.shapes()
) { Text("保存済みへ戻す", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { demotingPresetId = null }, shapes = ButtonDefaults.shapes()) { Text("キャンセル") }
            }
        )
    }

    blockedPresetDemote?.let { (def, usages) ->
        AlertDialog(
            onDismissRequest = { blockedPresetDemote = null },
            title = { Text("使用中のためプリセットから削除できません") },
            text = {
                Column {
                    Text(
                        text = "「${def.name}」は次の設定で使われています。",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    usages.forEach { (profile, usage) ->
                        Text(
                            text = "・${layoutUsageText(profile, usage)}",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "先に時間帯切り替え画面またはデフォルト設定で別のレイアウトに変更してから、プリセットから削除してください。",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    blockedPresetDemote = null
                    haptics.click()
                    onOpenSchedule()
                },
    shapes = ButtonDefaults.shapes()
) { Text("時間帯切り替え画面を開く") }
            },
            dismissButton = {
                TextButton(onClick = { blockedPresetDemote = null }, shapes = ButtonDefaults.shapes()) { Text("閉じる") }
            }
        )
    }

    if (creatingBlank) {
        LayoutNameDialog(
            title = "一から新規作成（Custom）",
            initialName = LayoutLibrary.uniqueName(
                LayoutLibrary.defaultSavedName(library.savedLayouts),
                library.savedLayouts
            ),
            confirmLabel = "作成",
            onDismiss = { creatingBlank = false },
            onConfirm = { name ->
                creatingBlank = false
                val created = repository?.createBlankCustomLayout(name)
                if (created == null) {
                    actionMessage = "作成できませんでした（保存上限 ${LayoutLibrary.MAX_SAVED_LAYOUTS}件の可能性があります）"
                } else {
                    onEditingIdChange(created.id)
                }
            }
        )
    }

    val deleteTarget = deletingId?.let { library.findSaved(it) }
    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { deletingId = null },
            title = { Text("レイアウトを削除") },
            text = {
                Text(
                    text = "「${deleteTarget.name}」を削除しますか？\n削除すると元に戻せません。",
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    haptics.click()
                    deletingId = null
                    val result = repository?.deleteLayout(deleteTarget.id)
                    when (result) {
                        is LayoutRepository.DeleteResult.InUse -> {
                            blockedDelete = deleteTarget to result.usages
                        }
                        LayoutRepository.DeleteResult.SaveFailed -> actionMessage = "削除を保存できませんでした"
                        LayoutRepository.DeleteResult.NotFound -> actionMessage = "レイアウトが見つかりませんでした"
                        else -> Unit
                    }
                },
    shapes = ButtonDefaults.shapes()
) { Text("削除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deletingId = null }, shapes = ButtonDefaults.shapes()) { Text("キャンセル") }
            }
        )
    }

    blockedDelete?.let { (def, usages) ->
        AlertDialog(
            onDismissRequest = { blockedDelete = null },
            title = { Text("使用中のため削除できません") },
            text = {
                Column {
                    Text(
                        text = "「${def.name}」は次の設定で使われています。",
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    usages.forEach { (profile, usage) ->
                        Text(
                            text = "・${layoutUsageText(profile, usage)}",
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "時間帯切り替え画面で別のレイアウトに割り当て・変更してから削除してください。",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        lineHeight = 17.sp
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    blockedDelete = null
                    haptics.click()
                    onOpenSchedule()
                },
    shapes = ButtonDefaults.shapes()
) { Text("時間帯切り替え画面を開く") }
            },
            dismissButton = {
                TextButton(onClick = { blockedDelete = null }, shapes = ButtonDefaults.shapes()) { Text("閉じる") }
            }
        )
    }

    if (confirmingResetAll) {
        AlertDialog(
            onDismissRequest = { confirmingResetAll = false },
            title = { Text("すべて初期状態にリセット") },
            text = {
                Text(
                    "保存済みレイアウト（${library.savedLayouts.size}件）と、本番・疑似の時間帯設定をすべて初期状態に戻します。" +
                        "音楽プレーヤー・歌詞・RSS フィード・通知の設定はそのまま残ります。よろしいですか？",
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmingResetAll = false
                    if (repository?.resetEverything() != true) {
                        actionMessage = "リセットを保存できませんでした"
                    }
                },
    shapes = ButtonDefaults.shapes()
) { Text("リセット", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmingResetAll = false }, shapes = ButtonDefaults.shapes()) { Text("キャンセル") }
            }
        )
    }
}

internal fun layoutUsageOf(plan: ProfileLayoutPlan, layoutId: String): LayoutRepository.LayoutUsage {
    val isDefault = plan.defaultLayoutId == layoutId
    val bandCount = plan.bands.count { it.layoutId == layoutId }
    return LayoutRepository.LayoutUsage(isDefault = isDefault, bandCount = bandCount)
}
