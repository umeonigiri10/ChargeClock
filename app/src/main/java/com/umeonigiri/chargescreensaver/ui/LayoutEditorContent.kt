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
import com.umeonigiri.chargescreensaver.data.JacketLyricsDisplay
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
 * 1 件のレイアウトの編集画面。
 * 未保存の変更は [draft] に持ち、プレビューへは常に [draft] を渡すので保存前から確認できる。
 */
@Composable
internal fun LayoutEditorContent(
    original: LayoutDefinition,
    draftState: MutableState<LayoutDefinition>,
    repository: LayoutRepository?,
    library: LayoutLibrary,
    previewContent: (@Composable (LayoutDefinition, ((WidgetId) -> Unit)?, (() -> Unit)?) -> Unit)?,
    onOpenFullPreview: (LayoutFullPreviewTarget) -> Unit,
    onBackToList: () -> Unit,
    /** v2.1.12: 端末の戻る・「設定」戻るピルからの終了要求（カウンター）。 */
    exitRequestToken: Int = 0,
    /** v2.1.13: カードタップから対応する設定を開く要求。 */
    widgetSettingsFocus: WidgetSettingsFocus? = null,
    onWidgetSettingsFocusConsumed: () -> Unit = {},
    onOpenSaved: (String) -> Unit,
    onMessage: (String) -> Unit,
    /** v2.1.3: レイアウト編集画面の RSS ニュース下書きをリポジトリへ反映する。 */
    onApplyNewsSettings: (NewsSettings) -> Unit = {},
    /** v2.1.3: RSS ニュースを今すぐ更新する（下書きの設定で取得）。 */
    onRefreshNews: (NewsSettings) -> Unit = {},
    /** v2.1.3: RSS ニュースの取得状況（レイアウト編集画面の表示用）。 */
    newsState: NewsUiState = NewsUiState()
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()

    // v2.1.4: 組み込みプリセット・ユーザー追加プリセット（マイプリセット）は
    //   「カードの配置以外」の設定を編集できる。配置は固定のため isFixedPlacementPreset で無効にする。
    val isBuiltInPreset = original.kind == LayoutEntryKind.BUILT_IN
    val isFixedPlacementPreset = isBuiltInPreset || original.isUserPreset

    // v2.1.4: ドラフトは LayoutLibraryCategory が持つ状態をそのまま使う。
    //   全画面プレビューから直接編集した結果もこの下書きへ反映される。
    var draft by draftState
    val openFullPreview = {
        if (isFixedPlacementPreset) {
            // プリセット（組み込み／マイプリセット）のプレビューは配置固定なので閲覧のみ。
            onOpenFullPreview(LayoutFullPreviewTarget.BuiltIn(draftState.value))
        } else {
            onOpenFullPreview(LayoutFullPreviewTarget.Draft(draftState))
        }
    }
    val dirty = draft != original
    // v2.1.3: 編集中のニュース下書きを即座にプレビューへ反映する（通信はしない）。
    LaunchedEffect(draft.detail.news) {
        onApplyNewsSettings(draft.detail.news)
    }
    var confirmReset by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }
    // v2.1.12: 未保存の変更があるまま編集画面を抜けようとしたときの確認ダイアログ。
    var showUnsavedDialog by remember { mutableStateOf(false) }

    // v2.1.12: 保存ボタンの中身を関数へ切り出し、確認ダイアログの「保存して戻る」と共通化。
    // v2.1.13: 保存成功後に未保存判定が残らないよう、リポジトリ側と同じ正規化
    //   （レイアウト名のサニタイズ・standaloneConfig・appearance/detail の sanitized）を
    //   下書き側にも適用してから保存・同期する。失敗時は下書きを保持したまま編集画面に留まる。
    fun saveDraft(): Boolean {
        if (!dirty) return true
        if (isBuiltInPreset) {
            // v2.1.4: 組み込みプリセットは表示・画面・詳細設定だけを
            //   プリセットのオーバーライドとして保存する（配置は固定）。
            val now = System.currentTimeMillis()
            val normalizedAppearance = draft.appearance.sanitized()
            val normalizedDetail = draft.detail.sanitized()
            val next = draft.copy(
                name = original.name,
                kind = LayoutEntryKind.BUILT_IN,
                config = original.config,
                appearance = normalizedAppearance,
                detail = normalizedDetail,
                updatedAt = now
            )
            return if (repository?.saveBuiltInOverride(
                    layoutId = original.id,
                    visibility = next.visibility,
                    appearance = next.appearance,
                    detail = next.detail,
                    now = now
                ) == true
            ) {
                draft = next
                feedback = "「${original.name}」の設定を保存しました"
                true
            } else {
                feedback = "保存できませんでした"
                false
            }
        }
        val sanitizedName = LayoutLibrary.sanitizeName(draft.name)
        if (sanitizedName == null) {
            feedback = "レイアウト名を入力してください"
            return false
        }
        val now = System.currentTimeMillis()
        val next = draft.copy(
            name = sanitizedName,
            kind = LayoutEntryKind.SAVED,
            config = draft.standaloneConfig(),
            appearance = draft.appearance.sanitized(),
            detail = draft.detail.sanitized(),
            updatedAt = now
        )
        val saved = repository?.replaceLayout(next) == true
        return if (saved) {
            draft = next
            feedback = "「$sanitizedName」を保存しました"
            true
        } else {
            feedback = "保存できませんでした"
            false
        }
    }

    // v2.1.12: 「← レイアウト一覧」でも端末の戻るでも、未保存なら確認ダイアログを出す。
    fun leaveEditorOrWarn() {
        if (dirty) showUnsavedDialog = true else onBackToList()
    }

    // 端末の戻る・「設定」戻るピルからの終了要求を受け取る。
    // 編集画面を開いた直後の初回コンポーズでは、前の画面で使った古いトークンで
    // 即座に閉じてしまわないよう、最初の値を処理済みとして始める。
    var handledExitToken by remember { mutableIntStateOf(exitRequestToken) }
    LaunchedEffect(exitRequestToken) {
        if (exitRequestToken != handledExitToken) {
            handledExitToken = exitRequestToken
            leaveEditorOrWarn()
        }
    }
    // v2.1.2: レイアウト編集画面のカテゴリー切替（選んだカテゴリーの設定だけを表示する）
    var selectedSectionName by rememberSaveable(original.id) {
        mutableStateOf(LayoutEditorSection.CLOCK_CHARGING.name)
    }
    val selectedSection = LayoutEditorSection.entries
        .firstOrNull { it.name == selectedSectionName } ?: LayoutEditorSection.CLOCK_CHARGING
    var copyingFrom by remember { mutableStateOf(false) }
    var pastingTo by remember { mutableStateOf(false) }
    val expandedWidgets = remember { mutableStateMapOf<WidgetId, Boolean>() }
    var editLandscape by rememberSaveable(original.id) { mutableStateOf(false) }
    val orientationLabel = if (editLandscape) "横画面" else "縦画面"

    // v2.1.13: プレビュー上でカードをタップしたときに、そのカードの設定カテゴリーへ直接移動する。
    var focusedWidgetId by remember { mutableStateOf<WidgetId?>(null) }
    var sectionScrollTick by remember { mutableIntStateOf(0) }
    val sectionRequester = remember { BringIntoViewRequester() }
    fun focusWidgetSettings(id: WidgetId) {
        selectedSectionName = editorSectionForWidget(id).name
        expandedWidgets[id] = true
        focusedWidgetId = id
        sectionScrollTick++
    }
    // 全画面プレビューのカード設定シートから「レイアウト編集で詳細設定を開く」で戻ったときの要求。
    LaunchedEffect(widgetSettingsFocus) {
        val request = widgetSettingsFocus ?: return@LaunchedEffect
        focusWidgetSettings(request.widgetId)
        onWidgetSettingsFocusConsumed()
    }
    LaunchedEffect(sectionScrollTick) {
        if (sectionScrollTick > 0) {
            delay(160)
            runCatching { sectionRequester.bringIntoView() }
        }
    }

    fun updateDetail(transform: (LayoutDetailSettings) -> LayoutDetailSettings) {
        draft = draft.copy(detail = transform(draft.detail).sanitized())
    }

    fun updateVisibility(transform: (LayoutVisibility) -> LayoutVisibility) {
        draft = draft.copy(visibility = transform(draft.visibility))
    }

    fun updateConfig(transform: (LayoutConfig) -> LayoutConfig) {
        // v2.1.4: プリセット（組み込み／マイプリセット）の配置は固定。
        if (isFixedPlacementPreset) return
        draft = draft.copy(
            config = transform(draft.config).let {
                it.copy(customSlots = emptyList(), activeCustomSlotId = null, scheduleEnabled = false, scheduleRules = emptyList())
            }
        )
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Surface(
            onClick = {
                haptics.click()
                // v2.1.12: 未保存の変更があれば確認してから抜ける。
                leaveEditorOrWarn()
            },
            color = colorScheme.surfaceContainerHigh,
            shape = CircleShape
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Text(
                    text = "← レイアウト一覧",
                    color = colorScheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = when {
                    isBuiltInPreset -> "レイアウトを編集（組み込みプリセット）"
                    original.isUserPreset -> "レイアウトを編集（マイプリセット）"
                    else -> "レイアウトを編集"
                },
                color = colorScheme.onBackground,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (dirty) {
                Surface(color = colorScheme.tertiaryContainer, shape = CircleShape) {
                    Text(
                        text = "未保存の変更あり",
                        color = colorScheme.onTertiaryContainer,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (isFixedPlacementPreset) {
                "プリセットのうち、カードの位置・サイズ以外の設定（表示・画面/デザイン/自動化・詳細設定）を編集できます。変更はすぐに下のプレビューへ反映され、「保存」を押すまで確定しません。"
            } else {
                "変更はすぐに下のプレビューへ反映されます。「保存」を押すまで保存済みレイアウトには反映されません。"
            },
            color = colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        val feedbackMessage = feedback
        if (!feedbackMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                color = colorScheme.secondaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = feedbackMessage,
                        color = colorScheme.onSecondaryContainer,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { feedback = null }, shapes = ButtonDefaults.shapes()) { Text("閉じる") }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // ---------------------------------------------------- 名前・プレビュー・保存/コピペ

        SettingsGroupCard(title = "名前") {
            OutlinedTextField(
                shape = MaterialTheme.shapes.medium,
                value = draft.name,
                onValueChange = { value ->
                    if (!isBuiltInPreset) {
                        draft = draft.copy(name = value.take(LayoutLibrary.MAX_LAYOUT_NAME_LENGTH))
                    }
                },
                enabled = !isBuiltInPreset,
                label = { Text("レイアウト名") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            )
            if (isBuiltInPreset) {
                Text(
                    text = "組み込みプリセットの名前は変更できません（「カスタムとしてコピー」で名前を付けて複製できます）。",
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
            Text(
                text = "${layoutConfigSummary(draft.config)} · ${layoutVisibilitySummary(draft.visibility)}",
                color = colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(bottom = 2.dp)
            )
            Text(
                text = layoutAppearanceSummary(draft.appearance),
                color = colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                modifier = Modifier.padding(bottom = 4.dp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // リアルタイムプレビュー
        SettingsGroupCard(title = "プレビュー（リアルタイム）") {
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                if (previewContent != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.55f)
                                .aspectRatio(9f / 18.5f)
                                .clip(RoundedCornerShape(20.dp))
                                .clipToBounds()
                                .background(Color.Black)
                        ) {
                            // v2.1.13: カードをタップするとそのカードの設定へ直接移動できる。
                            //   カード以外の余白をタップしたときは従来どおり全画面プレビューへ（ScreensaverScreen 側の
                            //   背景タップコールバック onPreviewBackgroundTap 経由）。
                            // v2.1.4: 実画面サイズで組んで均一に縮小し、全画面プレビューと同じ見た目にする。
                            LayoutScaledInlinePreview(modifier = Modifier.matchParentSize()) {
                                previewContent(
                                    draft,
                                    { id ->
                                        haptics.click()
                                        focusWidgetSettings(id)
                                    },
                                    {
                                        haptics.click()
                                        openFullPreview()
                                    }
                                )
                            }
                            // v2.1.13: 全画面で確認するための小さなボタン（カード以外でもタップできる）。
                            Surface(
                                onClick = {
                                    haptics.click()
                                    openFullPreview()
                                },
                                color = Color.Black.copy(alpha = 0.72f),
                                shape = CircleShape,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                            ) {
                                Text(
                                    text = "全画面",
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "プレビューは本番と同じ描画です。カードをタップするとそのカードの設定へ直接移動します。全画面で確認するには右上の「全画面」または下のボタンを押してください。",
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                } else {
                    Text(
                        text = "プレビューはこの環境では利用できません。",
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
                FilledTonalButton(
                    onClick = {
                        haptics.click()
                        openFullPreview()
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CcTouch.CompactMin)
                ) {
                    Text("全画面でプレビュー（保存前の内容で確認）", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // 保存・破棄・初期化
        SettingsGroupCard(title = "保存") {
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            haptics.click()
                            saveDraft()
                        },
                        enabled = dirty && (isBuiltInPreset || draft.name.trim().isNotEmpty()),
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) { Text("保存", fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }

                    FilledTonalButton(
                        onClick = {
                            haptics.click()
                            draft = original
                        },
                        enabled = dirty,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) { Text("変更を破棄", fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                }
                Spacer(modifier = Modifier.height(8.dp))
                SettingsGroupDivider()
                Spacer(modifier = Modifier.height(6.dp))
                SlotPillButton(
                    text = "このレイアウトを初期状態に戻す",
                    onClick = {
                        haptics.click()
                        confirmReset = true
                    }
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (isFixedPlacementPreset) {
                        "初期状態に戻すと、表示内容・画面設定・詳細設定が既定値に戻ります（配置は固定のまま。「保存」を押すと確定）。"
                    } else {
                        "初期状態に戻すと、配置・表示内容・画面設定が元のプリセットの既定値に戻ります（「保存」を押すと確定）。"
                    },
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
                if (!isBuiltInPreset && !original.isUserPreset) {
                    Spacer(modifier = Modifier.height(8.dp))
                    SettingsGroupDivider()
                    Spacer(modifier = Modifier.height(6.dp))
                    FilledTonalButton(
                        onClick = {
                            haptics.click()
                            val now = System.currentTimeMillis()
                            val next = draft.copy(
                                name = draft.name.trim().ifEmpty { original.name },
                                kind = LayoutEntryKind.SAVED,
                                isUserPreset = true,
                                updatedAt = now
                            )
                            if (repository?.replaceLayout(next) == true) {
                                draft = next
                                feedback = "「${next.name}」をプリセットに追加しました"
                            } else {
                                feedback = "プリセットに追加できませんでした"
                            }
                        },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(CcTouch.CompactMin)
                    ) {
                        Text("プリセットに追加（マイプリセット）", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "いまの内容をプリセット一覧の「マイプリセット」へ追加します。追加後も、カードの配置以外の設定は編集できます（配置は追加した時点の内容で固定されます）。",
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                } else if (original.isUserPreset) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "このレイアウトは「マイプリセット」に追加されています。不要になったら、レイアウト一覧のマイプリセットにある「プリセットから削除」で保存済みレイアウトへ戻せます。",
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // v2.1.2: 他のレイアウトとのコピー／ペースト（要望4・5）
        SettingsGroupCard(title = "他のレイアウトと設定を共有（コピー／ペースト）") {
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                Text(
                    text = if (isFixedPlacementPreset) {
                        "「他のレイアウトから設定をコピー」で、プリセットや他の保存済みレイアウトの設定を取り込めます。" +
                            "「他のレイアウトへペースト」で、このレイアウトの設定を他のレイアウト（複数選択可）へまとめて反映できます。" +
                            "コピー／ペーストする内容は「時計・充電」「音楽・歌詞」「ニュース・通知」「画面・デザイン・自動化」のカテゴリーごとに折りたたんで開き、項目単位で細かく選べます。" +
                            "プリセットの配置は固定のため、配置はコピー／ペーストの対象外です。"
                    } else {
                        "「他のレイアウトから設定をコピー」で、プリセットや他の保存済みレイアウトの設定を取り込めます。" +
                            "「他のレイアウトへペースト」で、このレイアウトの設定を他のレイアウト（複数選択可）へまとめて反映できます。" +
                            "コピー／ペーストする内容は「時計・充電」「音楽・歌詞」「ニュース・通知」「画面・デザイン・自動化」「配置・サイズ」のカテゴリーごとに折りたたんで開き、項目単位で細かく選べます。"
                    },
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
                Spacer(modifier = Modifier.height(8.dp))
                FilledTonalButton(
                    onClick = {
                        haptics.click()
                        copyingFrom = true
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CcTouch.CompactMin)
                ) {
                    Text("他のレイアウトから設定をコピー（取り込み）", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(modifier = Modifier.height(6.dp))
                FilledTonalButton(
                    onClick = {
                        haptics.click()
                        pastingTo = true
                    },
                    enabled = (library.builtIns() + library.savedLayouts).any { it.id != draft.id },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(CcTouch.CompactMin)
                ) {
                    Text("このレイアウトの設定を他のレイアウトへペースト", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                if (dirty) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "ペーストには編集中の内容（未保存の変更を含む）が使われます。ペースト先にはすぐ保存されます。",
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 10.sp,
                        lineHeight = 14.sp
                    )
                }
                if ((library.builtIns() + library.savedLayouts).none { it.id != draft.id }) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "ペースト先になる他のレイアウトがまだありません。「一から新規作成」や「カスタムとしてコピー」で作成できます。",
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 10.sp,
                        lineHeight = 14.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // ---------------------------------------------------- カテゴリー切替（v2.1.2）

        Text(
            text = "編集するカテゴリー",
            color = colorScheme.primary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 8.dp, bottom = 6.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LayoutEditorSection.entries.forEach { section ->
                SlotPillButton(
                    text = section.label,
                    active = section == selectedSection,
                    onClick = {
                        if (section != selectedSection) haptics.click()
                        selectedSectionName = section.name
                    }
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "「${selectedSection.label}」の設定だけを表示しています。上のボタンでカテゴリーを切り替えられます。",
            color = colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))

        // v2.1.13: カードをタップして開いたとき、どのカードの設定を表示中かを示す。
        val focusedWidget = focusedWidgetId
        if (focusedWidget != null) {
            Surface(
                color = colorScheme.secondaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp)
                ) {
                    Text(
                        text = "「${focusedWidget.title}」の設定を表示中（${editorSectionForWidget(focusedWidget).label}）",
                        color = colorScheme.onSecondaryContainer,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { focusedWidgetId = null }, shapes = ButtonDefaults.shapes()) { Text("閉じる") }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .bringIntoViewRequester(sectionRequester)
        ) {
        when (selectedSection) {
            LayoutEditorSection.CLOCK_CHARGING -> {
                SettingsGroupCard(title = "時計・日付") {
                    SettingToggle(
                        label = "時計を表示",
                        subtitle = "レイアウトごとに表示を切り替えられます",
                        checked = draft.visibility.showClock
                    ) { v -> updateVisibility { it.copy(showClock = v) } }
                    SettingsGroupDivider()
                    SettingToggle(
                        label = "日付・曜日を表示",
                        subtitle = null,
                        checked = draft.visibility.showDate
                    ) { v -> updateVisibility { it.copy(showDate = v) } }
                    SettingsGroupDivider()
                    SettingToggle(
                        label = "24時間表記（OFFで12時間）",
                        subtitle = "このレイアウトの時計にだけ適用されます",
                        checked = draft.detail.use24HourFormat
                    ) { v -> updateDetail { it.copy(use24HourFormat = v) } }
                }

                Spacer(modifier = Modifier.height(12.dp))

                SettingsGroupCard(title = "充電情報") {
                    SettingToggle(
                        label = "バッテリー残量を表示",
                        subtitle = null,
                        checked = draft.visibility.showBattery
                    ) { v -> updateVisibility { it.copy(showBattery = v) } }
                    SettingsGroupDivider()
                    SettingToggle(
                        label = "残り時間の予測を表示",
                        subtitle = "充電中は 80% / 100%、未充電時は 20% / 0% までの目安",
                        checked = draft.visibility.showChargeEstimate
                    ) { v -> updateVisibility { it.copy(showChargeEstimate = v) } }
                    SettingsGroupDivider()
                    SettingToggle(
                        label = "バッテリー温度（°C）",
                        subtitle = "取得できない端末では表示されません",
                        checked = draft.visibility.showTemperature
                    ) { v -> updateVisibility { it.copy(showTemperature = v) } }
                    SettingsGroupDivider()
                    SettingToggle(
                        label = "充電電力（W）",
                        subtitle = "電流と電圧が取得でき、充電中と分かったときだけ表示します",
                        checked = draft.visibility.showPowerWatt
                    ) { v -> updateVisibility { it.copy(showPowerWatt = v) } }
                    SettingsGroupDivider()
                    SettingToggle(
                        label = "バッテリー電圧（V）",
                        subtitle = "取得できない端末では表示されません",
                        checked = draft.visibility.showVoltage
                    ) { v -> updateVisibility { it.copy(showVoltage = v) } }
                    SettingsGroupDivider()
                    SettingToggle(
                        label = "充電速度（%/h・mA）",
                        subtitle = "未充電時は放電ペース（-%/h）を表示します",
                        checked = draft.visibility.showChargeSpeed
                    ) { v -> updateVisibility { it.copy(showChargeSpeed = v) } }
                    SettingsGroupDivider()
                    SettingSegmentRow(
                        title = "充電関連の配置",
                        subtitle = draft.visibility.chargingLayoutMode.description,
                        options = listOf(
                            ChargingLayoutMode.COMBINED to "統合（1枠）",
                            ChargingLayoutMode.LEGACY_SPLIT to "v1.xの配置"
                        ),
                        selected = draft.visibility.chargingLayoutMode
                    ) { mode -> updateVisibility { it.copy(chargingLayoutMode = mode) } }
                    SettingsGroupDivider()
                    SettingInfoRow(
                        title = "充電情報はこのレイアウト専用の設定です",
                        subtitle = "バッテリー残量・残り時間の予測・温度・電力・電圧・充電速度・充電関連の配置は、このレイアウトにだけ反映されます。"
                    )
                }
            }

            LayoutEditorSection.MUSIC_LYRICS -> {
                SettingsGroupCard(title = "音楽プレーヤー") {
                    SettingToggle(
                        label = "再生中の音楽情報を表示",
                        subtitle = "このレイアウトで音楽カードを表示します",
                        checked = draft.visibility.showMedia
                    ) { v -> updateVisibility { it.copy(showMedia = v) } }
                    SettingsGroupDivider()
                    SettingToggle(
                        label = "アルバムアートを表示",
                        subtitle = "音楽カード内にジャケットを表示します",
                        checked = draft.visibility.showAlbumArt
                    ) { v -> updateVisibility { it.copy(showAlbumArt = v) } }
                    SettingsGroupDivider()
                    SettingToggle(
                        label = "オーディオビジュアライザーを表示",
                        subtitle = "音楽カード内の再生バー右に、曲に合わせて動くバーを表示します（音声解析の権限は端末共通）",
                        checked = draft.visibility.showAudioVisualizer
                    ) { v -> updateVisibility { it.copy(showAudioVisualizer = v) } }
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
                            selected = draft.appearance.albumArtColorMode,
                            onSelect = { mode ->
                                draft = draft.copy(appearance = draft.appearance.copy(albumArtColorMode = mode))
                            }
                        )
                    }
                    SettingsGroupDivider()
                    SettingToggle(
                        label = "メイン画面のジャケット色アンビエント",
                        subtitle = "再生中のアルバムジャケットから抽出したグラデーションを背景に表示します",
                        checked = draft.appearance.showMainAmbient
                    ) { v -> draft = draft.copy(appearance = draft.appearance.copy(showMainAmbient = v)) }
                    SettingsGroupDivider()
                    SettingToggle(
                        label = "音に合わせて動かす（オーディオ連動）",
                        subtitle = "再生中の低音でアンビエントが脈打ちます（音声解析の権限は端末共通）",
                        checked = draft.appearance.ambientAudioReactive
                    ) { v -> draft = draft.copy(appearance = draft.appearance.copy(ambientAudioReactive = v)) }
                    SettingsGroupDivider()
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    ) {
                        Text("アンビエントの強さ", color = colorScheme.onSurface, fontSize = 15.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        SettingPills(
                            options = AmbientStrength.entries.map { it to it.label },
                            selected = draft.appearance.ambientStrength,
                            onSelect = { strength ->
                                draft = draft.copy(appearance = draft.appearance.copy(ambientStrength = strength))
                            }
                        )
                    }
                    SettingsGroupDivider()
                    SettingInfoRow(
                        title = "再生操作・メディア連携・音声解析の権限は端末共通",
                        subtitle = "再生／一時停止・曲送り・シーク・再生中の曲の取得・オーディオビジュアライザーのマイク権限はアプリ共通です。" +
                            "Material You のベースカラーや画面の向きは「画面・デザイン・自動化」でも変更できます。"
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                SettingsGroupCard(title = "歌詞") {
                    SettingToggle(
                        label = "歌詞を表示",
                        subtitle = "このレイアウトで歌詞を表示します",
                        checked = draft.visibility.showLyrics
                    ) { v -> updateVisibility { it.copy(showLyrics = v) } }
                    SettingsGroupDivider()
                    LayoutLyricsEditor(
                        detail = draft.detail,
                        enabled = draft.visibility.showLyrics,
                        onChange = { transform -> updateDetail(transform) }
                    )
                    SettingsGroupDivider()
                    SettingInfoRow(
                        title = "曲ごとのタイミング調整と取り込み歌詞は端末共通",
                        subtitle = "再生中の曲だけのタイミング調整（曲別オフセット）と、取り込んだ .lrc / .ttml ファイルは端末共通で保持されます。"
                    )
                }
            }

            LayoutEditorSection.NEWS_NOTIFICATION -> {
                SettingsGroupCard(title = "ニュース") {
                    SettingToggle(
                        label = "ニュースカードを表示",
                        subtitle = "このレイアウトで RSS ニュースのカードを表示します",
                        checked = draft.visibility.showNewsCards
                    ) { v -> updateVisibility { it.copy(showNewsCards = v) } }
                    SettingsGroupDivider()
                    SettingToggle(
                        label = "ニューステロップを表示",
                        subtitle = "このレイアウトで画面下部の見出しテロップを表示します",
                        checked = draft.visibility.showNewsTicker
                    ) { v -> updateVisibility { it.copy(showNewsTicker = v) } }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // v2.1.3: RSS フィード・更新間隔・件数・テロップ速度などもレイアウトごとに編集できる
                NewsSettingsEditor(
                    news = draft.detail.news,
                    onNewsChange = { updated -> updateDetail { it.copy(news = updated) } },
                    newsState = newsState,
                    onRefreshNews = onRefreshNews,
                    showLayoutVisibilityInfo = false
                )

                Spacer(modifier = Modifier.height(12.dp))

                SettingsGroupCard(title = "メッセージ通知") {
                    SettingToggle(
                        label = "通知カードを表示",
                        subtitle = "このレイアウトで通知カードを表示します",
                        checked = draft.visibility.showNotification
                    ) { v -> updateVisibility { it.copy(showNotification = v) } }
                    SettingsGroupDivider()
                    LayoutNotificationEditor(
                        detail = draft.detail,
                        onChange = { transform -> updateDetail(transform) }
                    )
                    SettingsGroupDivider()
                    SettingInfoRow(
                        title = "「通知へのアクセス」権限は端末共通",
                        subtitle = "OS の通知へのアクセス許可は端末共通です（「基本設定」→「診断」から確認・許可できます）。" +
                            "時間帯でこのレイアウトに切り替わっても通知の受信は止まりません。"
                    )
                }
            }

            LayoutEditorSection.APPEARANCE -> {
                LayoutAppearanceEditor(
                    appearance = draft.appearance,
                    onChange = { transform -> draft = draft.copy(appearance = transform(draft.appearance)) }
                )
            }

            LayoutEditorSection.PLACEMENT -> {
                if (isFixedPlacementPreset) {
                    // v2.1.4: プリセットのカード配置は固定。代わりに自由配置の
                    //   Custom レイアウトとしてコピーして編集する導線を出す。
                    SettingsGroupCard(title = "配置・リサイズ（プリセット固定）") {
                        Text(
                            text = "プリセットはカードの位置・サイズ・並びは固定のため、このカテゴリーは編集できません。" +
                                "カードを自由に動かしたいときは、自由配置（Custom）としてコピーしてから編集してください。" +
                                "このコピーには、いま編集している表示内容・画面設定・詳細設定も引き継がれます。",
                            color = colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            lineHeight = 17.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FilledTonalButton(
                            onClick = {
                                haptics.click()
                                val now = System.currentTimeMillis()
                                val customName = LayoutLibrary.uniqueName(
                                    "${original.name} のカスタム",
                                    library.savedLayouts
                                )
                                val sourcePreset = draft.config.preset
                                val baseConfig = if (sourcePreset == LayoutPreset.CUSTOM) {
                                    if (draft.config.freePlacement) {
                                        draft.config
                                    } else {
                                        LayoutConfig.fillDefaultPositions(
                                            current = draft.config,
                                            showClock = draft.visibility.showClock,
                                            showDate = draft.visibility.showDate,
                                            showBattery = draft.visibility.showBattery,
                                            showChargeEstimate = draft.visibility.showChargeEstimate,
                                            showTemperature = draft.visibility.showTemperature,
                                            showPowerWatt = draft.visibility.showPowerWatt,
                                            showVoltage = draft.visibility.showVoltage,
                                            showChargeSpeed = draft.visibility.showChargeSpeed,
                                            showMedia = draft.visibility.showMedia,
                                            showLyrics = draft.visibility.showLyrics
                                        )
                                    }
                                } else {
                                    seedCustomConfigFromPreset(
                                        sourcePreset,
                                        snapEnabled = draft.config.snapEnabled
                                    ).copy(freePlacement = true)
                                }
                                val created = repository?.addLayout(
                                    draft.copy(
                                        id = "",
                                        name = customName,
                                        kind = LayoutEntryKind.SAVED,
                                        config = baseConfig,
                                        basePreset = original.basePreset,
                                        fromScratch = false,
                                        isUserPreset = false,
                                        createdAt = now,
                                        updatedAt = now
                                    )
                                )
                                if (created == null) {
                                    onMessage("コピーできませんでした（保存上限 ${LayoutLibrary.MAX_SAVED_LAYOUTS}件の可能性があります）")
                                } else {
                                    onOpenSaved(created.id)
                                }
                            },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                        ) {
                            Text("自由配置（Custom）としてコピーして編集", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else if (draft.config.preset != LayoutPreset.CUSTOM) {
                    SettingsGroupCard(title = "レイアウト配置") {
                        SettingInfoRow(
                            title = "${draft.config.preset.label} の配置をベースにしています",
                            subtitle = "このレイアウトはプリセットと同じ並び（${draft.config.preset.label}）のまま、表示内容だけをレイアウト別に切り替えられます。" +
                                "ウィジェットの位置・幅・サイズ・自由配置まで編集したい場合は、Custom 配置に変換します（表示内容はそのまま引き継ぎます）。"
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        FilledTonalButton(
                            onClick = {
                                haptics.click()
                                draft = draft.copy(
                                    config = seedCustomConfigFromPreset(
                                        draft.config.preset,
                                        snapEnabled = draft.config.snapEnabled
                                    )
                                )
                            },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(CcTouch.CompactMin)
                        ) {
                            Text("配置を自由編集（Custom）に変換", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
                    SettingsGroupCard(title = "レイアウト配置（Custom）") {
                        // 編集する向き
                        Row(
                            modifier = Modifier.padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            SlotPillButton(
                                text = "縦画面",
                                active = !editLandscape,
                                onClick = {
                                    haptics.click()
                                    editLandscape = false
                                }
                            )
                            SlotPillButton(
                                text = "横画面",
                                active = editLandscape,
                                onClick = {
                                    haptics.click()
                                    editLandscape = true
                                }
                            )
                            Text(
                                text = "編集中: $orientationLabel",
                                color = colorScheme.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = "配置・表示 ON/OFF・位置・幅・高さ・カードサイズ・文字サイズ・透明度・並び順は、縦画面と横画面で別々に保存されます。",
                            color = colorScheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            lineHeight = 16.sp
                        )
                        SettingsGroupDivider()
                        SettingToggle(
                            label = "自由配置を使う（画面に対する割合 % で配置）",
                            subtitle = "ONにすると各ウィジェットを画面の幅・高さに対する割合（%）の位置に置けます。OFFは上から縦に並べます。",
                            checked = draft.config.freePlacement
                        ) { v ->
                            updateConfig { current ->
                                if (v) {
                                    LayoutConfig.fillDefaultPositions(
                                        current = current,
                                        showClock = draft.visibility.showClock,
                                        showDate = draft.visibility.showDate,
                                        showBattery = draft.visibility.showBattery,
                                        showChargeEstimate = draft.visibility.showChargeEstimate,
                                        showTemperature = draft.visibility.showTemperature,
                                        showPowerWatt = draft.visibility.showPowerWatt,
                                        showVoltage = draft.visibility.showVoltage,
                                        showChargeSpeed = draft.visibility.showChargeSpeed,
                                        showMedia = draft.visibility.showMedia,
                                        showLyrics = draft.visibility.showLyrics
                                    )
                                } else {
                                    current.copy(freePlacement = false)
                                }
                            }
                        }
                        if (draft.config.freePlacement) {
                            SettingsGroupDivider()
                            // v2.1.17: カードを重ねて合体（ウィジェットスタック）の ON/OFF
                            SettingToggle(
                                label = "カードを重ねて合体（スタック）",
                                subtitle = "ONのとき、レイアウト編集画面でカードを別のカードの上へドラッグして離すと1つのスタックに合体し、本番・疑似では上下スワイプで中のカードを交代表示できます。OFFでは従来どおり重ねて配置するだけになります（編集中は上部の「合体 ON/OFF」でも切り替えられます）。",
                                checked = draft.config.stackEnabled
                            ) { v ->
                                updateConfig { it.copy(stackEnabled = v) }
                            }
                            SettingsGroupDivider()
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                SlotPillButton(text = "縦画面 → 横画面", onClick = {
                                    haptics.click()
                                    updateConfig { it.copyOrientationSettings(fromLandscape = false) }
                                })
                                SlotPillButton(text = "横画面 → 縦画面", onClick = {
                                    haptics.click()
                                    updateConfig { it.copyOrientationSettings(fromLandscape = true) }
                                })
                            }
                            Text(
                                text = "いまの向きの設定（表示・位置・幅・高さ・カードサイズ・文字サイズ・透明度・並び順・スタック）をもう一方の向きへコピーします。",
                                color = colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                                lineHeight = 16.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "保存後に一覧の「ドラッグ配置編集」から、プレビュー上で長押し／ドラッグして直接配置を動かせます。",
                                color = colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                                lineHeight = 16.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // ウィジェットごとの調整
                    val order = draft.config.normalizedOrder(editLandscape)
                    order.forEachIndexed { index, id ->
                        val cfg = draft.config.config(id, editLandscape)
                        val caps = WidgetRegistry.capabilities(id)
                        SettingsGroupCard(title = "${index + 1}. ${id.title}（$orientationLabel）") {
                            if (caps.canToggleVisibility) {
                                SettingToggle(
                                    label = "このウィジェットを表示",
                                    subtitle = id.description,
                                    checked = cfg.visible
                                ) { v ->
                                    updateConfig { current ->
                                        val base = current.config(id, editLandscape)
                                        current.withConfig(id, base.copy(visible = v), editLandscape)
                                    }
                                }
                            } else {
                                SettingInfoRow(id.title, id.description)
                            }
                            FilledTonalButton(
                                onClick = {
                                    haptics.click()
                                    expandedWidgets[id] = !(expandedWidgets[id] ?: false)
                                },
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .height(CcTouch.CompactMin)
                            ) {
                                Text(
                                    text = if (expandedWidgets[id] == true) "閉じる" else "サイズ・透明度・位置を調整",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            if (expandedWidgets[id] == true) {
                                SettingsGroupDivider()
                                val hasAnyAdjust = caps.canAdjustOpacity || caps.canAdjustFontScale ||
                                    caps.canAdjustWidth || caps.canAdjustHeight || caps.canAdjustCardScale ||
                                    (draft.config.freePlacement && caps.canMoveFreely)
                                if (hasAnyAdjust) {
                                    if (caps.canAdjustOpacity) {
                                        PercentSliderRow(
                                            label = "透明度",
                                            value = WidgetConfig.snapOpacity(cfg.opacityPercent.toFloat()).toInt(),
                                            range = WidgetConfig.MIN_OPACITY..WidgetConfig.MAX_OPACITY,
                                            step = WidgetConfig.OPACITY_STEP,
                                            display = "${WidgetConfig.snapOpacity(cfg.opacityPercent.toFloat()).toInt()}%"
                                        ) { v ->
                                            updateConfig { current ->
                                                val base = current.config(id, editLandscape)
                                                current.withConfig(
                                                    id,
                                                    base.copy(opacityPercent = WidgetConfig.snapOpacity(v.toFloat()).toInt()),
                                                    editLandscape
                                                )
                                            }
                                        }
                                    }
                                    if (caps.canAdjustFontScale) {
                                        val fontValue = WidgetConfig.snapFontScaleInt(cfg.fontScalePercent)
                                        PercentSliderRow(
                                            label = "文字サイズ（カードの枠は変えず中の文字だけ）",
                                            value = fontValue,
                                            range = WidgetConfig.MIN_FONT_SCALE..WidgetConfig.MAX_FONT_SCALE,
                                            step = WidgetConfig.FONT_SCALE_STEP,
                                            display = "${fontValue}%"
                                        ) { v ->
                                            updateConfig { current ->
                                                val base = current.config(id, editLandscape)
                                                current.withConfig(
                                                    id,
                                                    base.copy(fontScalePercent = WidgetConfig.snapFontScale(v.toFloat())),
                                                    editLandscape
                                                )
                                            }
                                        }
                                    }
                                    if (caps.canAdjustWidth) {
                                        val widthValue = WidgetConfig.snapWidthInt(cfg.widthPercent)
                                        PercentSliderRow(
                                            label = "幅（カード枠の幅 15〜100%）",
                                            value = widthValue,
                                            range = WidgetConfig.MIN_WIDTH..WidgetConfig.MAX_WIDTH,
                                            step = WidgetConfig.WIDTH_STEP,
                                            display = "${widthValue}%"
                                        ) { v ->
                                            updateConfig { current ->
                                                val base = current.config(id, editLandscape)
                                                current.withConfig(
                                                    id,
                                                    base.copy(widthPercent = WidgetConfig.snapWidth(v.toFloat())),
                                                    editLandscape
                                                )
                                            }
                                        }
                                    }
                                    // v2.1.1: 高さは幅とは独立した軸（25〜400%・100% が中身の自然な高さ）。
                                    if (caps.canAdjustHeight) {
                                        val heightValue = WidgetConfig.snapHeightInt(cfg.heightPercent)
                                        PercentSliderRow(
                                            label = "高さ（中の高さに対する割合 25〜400%）",
                                            value = heightValue,
                                            range = WidgetConfig.MIN_HEIGHT..WidgetConfig.MAX_HEIGHT,
                                            step = WidgetConfig.HEIGHT_STEP,
                                            display = "${heightValue}%"
                                        ) { v ->
                                            updateConfig { current ->
                                                val base = current.config(id, editLandscape)
                                                current.withConfig(
                                                    id,
                                                    base.copy(heightPercent = WidgetConfig.snapHeight(v.toFloat())),
                                                    editLandscape
                                                )
                                            }
                                        }
                                    }
                                    if (caps.canAdjustCardScale) {
                                        val cardScaleValue = WidgetConfig.snapCardScaleInt(cfg.cardScalePercent)
                                        PercentSliderRow(
                                            label = "カードサイズ（全体スケール・文字も連動）",
                                            value = cardScaleValue,
                                            range = WidgetConfig.MIN_CARD_SCALE..WidgetConfig.MAX_CARD_SCALE,
                                            step = WidgetConfig.CARD_SCALE_STEP,
                                            display = "${cardScaleValue}%（${
                                                "%.1f".format(java.util.Locale.US, cardScaleValue / 100f)
                                            }x）"
                                        ) { v ->
                                            updateConfig { current ->
                                                val base = current.config(id, editLandscape)
                                                // v2.1.1: 幅・高さとは独立（カードサイズだけを変える）。
                                                current.withConfig(
                                                    id,
                                                    base.copy(cardScalePercent = WidgetConfig.snapCardScale(v.toFloat())),
                                                    editLandscape
                                                )
                                            }
                                        }
                                    }
                                    if (draft.config.freePlacement && caps.canMoveFreely) {
                                        val defaultPos = LayoutConfig.defaultPosition(id, editLandscape)
                                        val posX = (cfg.positionXPercent ?: defaultPos?.first ?: 50).coerceIn(0, 100)
                                        val posY = (cfg.positionYPercent ?: defaultPos?.second ?: 50).coerceIn(0, 100)
                                        PercentSliderRow(
                                            label = "$orientationLabel 横位置（画面幅に対する中心 %）",
                                            value = posX,
                                            range = 0..100,
                                            step = 1,
                                            display = "${posX}%"
                                        ) { v ->
                                            updateConfig { current ->
                                                val base = current.config(id, editLandscape)
                                                current.withConfig(
                                                    id,
                                                    base.withPosition(v.coerceIn(0, 100), posY),
                                                    editLandscape
                                                )
                                            }
                                        }
                                        PercentSliderRow(
                                            label = "$orientationLabel 縦位置（画面上端から %）",
                                            value = posY,
                                            range = 0..100,
                                            step = 1,
                                            display = "${posY}%"
                                        ) { v ->
                                            updateConfig { current ->
                                                val base = current.config(id, editLandscape)
                                                current.withConfig(
                                                    id,
                                                    base.withPosition(posX, v.coerceIn(0, 100)),
                                                    editLandscape
                                                )
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    SlotPillButton(
                                        text = "このウィジェットの$orientationLabel 設定を初期値に戻す",
                                        onClick = {
                                            haptics.click()
                                            updateConfig { current ->
                                                current.withConfig(
                                                    id,
                                                    LayoutConfig.defaultWidgetConfig(id, editLandscape),
                                                    editLandscape
                                                )
                                            }
                                        }
                                    )
                                } else {
                                    Text(
                                        text = "このウィジェットに固有の調整はありません",
                                        color = colorScheme.onSurfaceVariant,
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(vertical = 6.dp)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
        // bringIntoViewRequester を付けた Column の終端（v2.1.13）
        }

        Spacer(modifier = Modifier.height(20.dp))
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("このレイアウトを初期状態に戻す") },
            text = {
                Text(
                    if (isFixedPlacementPreset) {
                        "「${draft.name}」の表示内容・画面設定・詳細設定を既定値に戻します（配置は固定のまま）。「保存」を押すまで確定しません。"
                    } else {
                        "「${draft.name}」の配置・表示内容・画面設定を、元のプリセットの既定値に戻します（名前はそのまま）。「保存」を押すまで確定しません。"
                    },
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    draft = if (original.isUserPreset) {
                        draft.copy(
                            visibility = if (original.basePreset == LayoutPreset.CUSTOM) {
                                LayoutVisibility.blankCustom()
                            } else {
                                LayoutVisibility.defaultsForPreset(original.basePreset)
                            },
                            appearance = LayoutAppearance(),
                            detail = LayoutDetailSettings(),
                            updatedAt = System.currentTimeMillis()
                        )
                    } else {
                        draft.resetToInitial()
                    }
                },
    shapes = ButtonDefaults.shapes()
) { Text("初期状態に戻す", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }, shapes = ButtonDefaults.shapes()) { Text("キャンセル") }
            }
        )
    }

    if (copyingFrom) {
        CopySettingsFromDialog(
            currentId = draft.id,
            library = library,
            allowConfigCopy = !isFixedPlacementPreset,
            onDismiss = { copyingFrom = false },
            onCopy = { source, items ->
                copyingFrom = false
                // v2.1.5: 選んだ細分化項目だけをコピー元から下書きへ反映する。
                val allowConfig = !isFixedPlacementPreset
                draft = LayoutCopyItems.applyTo(
                    source = source,
                    target = draft,
                    items = items,
                    allowConfig = allowConfig
                )
                val parts = LayoutCopyItems.summaryText(items, allowConfig)
                feedback = "「${source.name}」から $parts をコピーしました（保存を押すまで確定しません）"
            }
        )
    }

    if (pastingTo) {
        PasteSettingsToDialog(
            currentId = draft.id,
            sourceName = draft.name,
            isDirty = dirty,
            library = library,
            onDismiss = { pastingTo = false },
            onPaste = { targetIds, items ->
                pastingTo = false
                val count = repository?.pasteLayoutSettings(
                    source = draft,
                    targetIds = targetIds,
                    items = items
                ) ?: 0
                feedback = when {
                    count < 0 -> "ペーストを保存できませんでした"
                    count == 0 -> "変更はありませんでした（内容が同じか、対象が見つかりませんでした）"
                    else -> "${count}件のレイアウトへペーストしました"
                }
            }
        )
    }

    // v2.1.12: 未保存の変更があるまま戻ろうとしたときの確認ダイアログ。
    if (showUnsavedDialog) {
        AlertDialog(
            onDismissRequest = { showUnsavedDialog = false },
            title = {
                Text(
                    text = "変更が保存されていません",
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Text(
                    text = "保存せずに戻ると、編集中の内容は失われます。",
                    fontSize = 13.sp,
                    lineHeight = 18.sp
                )
            },
            confirmButton = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = {
                            haptics.click()
                            if (saveDraft()) {
                                showUnsavedDialog = false
                                onBackToList()
                            } else {
                                // 名前が空などで保存できなかったときは編集画面へ戻り、案内を出す。
                                showUnsavedDialog = false
                            }
                        },
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colorScheme.primary,
                            contentColor = colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(CcTouch.CompactMin)
                    ) { Text("保存して戻る", fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                    FilledTonalButton(
                        onClick = {
                            haptics.click()
                            // 破棄して戻る（下書きを元に戻してから閉じる。破壊的アクションの色）。
                            showUnsavedDialog = false
                            draft = original
                            onBackToList()
                        },
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = colorScheme.errorContainer,
                            contentColor = colorScheme.onErrorContainer
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(CcTouch.CompactMin)
                    ) { Text("破棄して戻る", fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
                    TextButton(
                        onClick = {
                            haptics.click()
                            showUnsavedDialog = false
                        },
                        modifier = Modifier.fillMaxWidth()
                    ,
                        shapes = ButtonDefaults.shapes()
) { Text("編集を続ける", fontSize = 13.sp) }
                }
            },
            dismissButton = {}
        )
    }
}

/**
 * v2.1.3: レイアウトごとの歌詞設定エディタ（表示モード・文字サイズ・大きさ・配置・太字・
 * タイミング調整・間奏ドット・提供元の表示と優先順位）をまとめて編集する。
 */
@Composable
internal fun LayoutLyricsEditor(
    detail: LayoutDetailSettings,
    enabled: Boolean,
    onChange: ((LayoutDetailSettings) -> LayoutDetailSettings) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()

    SettingSegmentRow(
        title = "表示モード",
        subtitle = detail.lyricsDisplayMode.description,
        options = LyricsDisplayMode.entries.map { it to it.label },
        selected = detail.lyricsDisplayMode,
        enabled = enabled
    ) { mode -> onChange { it.copy(lyricsDisplayMode = mode) } }
    SettingsGroupDivider()
    // v2.3.15: ジャケット拡大中（曲タブ）の歌詞表示スタイル。縦画面と横画面で別々に選べる。
    SettingSegmentRow(
        title = "ジャケット拡大中の歌詞（縦画面）",
        subtitle = detail.portraitJacketLyricsDisplay.description,
        options = JacketLyricsDisplay.entries.map { it to it.label },
        selected = detail.portraitJacketLyricsDisplay,
        enabled = enabled
    ) { mode -> onChange { it.copy(portraitJacketLyricsDisplay = mode) } }
    SettingsGroupDivider()
    SettingSegmentRow(
        title = "ジャケット拡大中の歌詞（横画面）",
        subtitle = detail.landscapeJacketLyricsDisplay.description,
        options = JacketLyricsDisplay.entries.map { it to it.label },
        selected = detail.landscapeJacketLyricsDisplay,
        enabled = enabled
    ) { mode -> onChange { it.copy(landscapeJacketLyricsDisplay = mode) } }
    SettingsGroupDivider()
    SettingSegmentRow(
        title = "文字サイズ",
        options = LyricsFontSize.entries.map { it to it.label },
        selected = detail.lyricsFontSize,
        enabled = enabled
    ) { size -> onChange { it.copy(lyricsFontSize = size) } }
    SettingsGroupDivider()

    // 歌詞の大きさ（プレーヤー／通常画面／両方。このレイアウトの中で独立して保存する）
    val target = detail.lyricsSizeTarget
    val currentPercent = LyricsSizeScale.snap(
        if (target == LyricsSizeTarget.MAIN) {
            detail.mainLyricsScalePercent
        } else {
            detail.playerLyricsScalePercent
        }
    )
    val steps = (LyricsSizeScale.MAX_PERCENT - LyricsSizeScale.MIN_PERCENT) /
        LyricsSizeScale.STEP_PERCENT - 1
    val sliderState = rememberSyncedSliderState(
        value = currentPercent.toFloat(),
        range = LyricsSizeScale.MIN_PERCENT.toFloat()..LyricsSizeScale.MAX_PERCENT.toFloat(),
        steps = steps
    )
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        SettingSegmentRow(
            title = "歌詞の大きさを変える範囲",
            subtitle = target.description,
            options = LyricsSizeTarget.entries.map { it to it.label },
            selected = target,
            enabled = enabled
        ) { newTarget ->
            onChange {
                if (newTarget == LyricsSizeTarget.BOTH) {
                    it.copy(
                        lyricsSizeTarget = newTarget,
                        mainLyricsScalePercent = it.playerLyricsScalePercent
                    )
                } else {
                    it.copy(lyricsSizeTarget = newTarget)
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("歌詞の大きさ", color = colorScheme.onSurface, fontSize = 15.sp)
            Text(
                text = LyricsSizeScale.label(currentPercent),
                color = if (enabled) colorScheme.primary else colorScheme.onSurfaceVariant,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }
        Slider(
            state = sliderState,
            onValueChange = { value ->
                val percent = LyricsSizeScale.snap(value.roundToInt())
                sliderState.value = percent.toFloat()
                haptics.sliderTick(
                    (percent - LyricsSizeScale.MIN_PERCENT).toFloat() /
                        (LyricsSizeScale.MAX_PERCENT - LyricsSizeScale.MIN_PERCENT),
                    steps = 24
                )
                onChange {
                    when (target) {
                        LyricsSizeTarget.BOTH -> it.copy(
                            playerLyricsScalePercent = percent,
                            mainLyricsScalePercent = percent
                        )
                        LyricsSizeTarget.PLAYER -> it.copy(playerLyricsScalePercent = percent)
                        LyricsSizeTarget.MAIN -> it.copy(mainLyricsScalePercent = percent)
                    }
                }
            },
            onValueChangeFinished = { haptics.sliderReleased() },
            enabled = enabled,
            modifier = Modifier.semantics {
                stateDescription = "歌詞の大きさ ${LyricsSizeScale.label(currentPercent)}"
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
            Text("${LyricsSizeScale.MIN_PERCENT}%", color = colorScheme.onSurfaceVariant, fontSize = 10.sp)
            Text("${LyricsSizeScale.DEFAULT_PERCENT}%（標準）", color = colorScheme.onSurfaceVariant, fontSize = 10.sp)
            Text("${LyricsSizeScale.MAX_PERCENT}%", color = colorScheme.onSurfaceVariant, fontSize = 10.sp)
        }
        Text(
            text = "100%がこれまでの大きさです。プレーヤーは「文字サイズ」に関係なく、ここで決めた倍率で表示します。",
            color = colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
    SettingsGroupDivider()
    SettingSegmentRow(
        title = "文字の配置",
        options = LyricsAlignment.entries.map { it to it.label },
        selected = detail.lyricsAlignment,
        enabled = enabled
    ) { alignment -> onChange { it.copy(lyricsAlignment = alignment) } }
    SettingsGroupDivider()
    SettingToggle(
        label = "現在行を太字にする",
        subtitle = "OFFにすると現在行も前後行と同じ太さになります",
        checked = detail.lyricsBoldCurrent,
        enabled = enabled
    ) { v -> onChange { it.copy(lyricsBoldCurrent = v) } }
    SettingsGroupDivider()
    LyricsTimingSlider(
        offsetMs = detail.lyricsTimingOffsetMs,
        enabled = enabled,
        title = "歌詞のタイミング調整（このレイアウト）",
        onOffset = { ms -> onChange { it.copy(lyricsTimingOffsetMs = ms) } }
    )
    SettingsGroupDivider()
    SettingToggle(
        label = "間奏・イントロの「・・・」を表示",
        subtitle = "歌詞のない間奏で、再生位置に合わせてドットが濃くなります",
        checked = detail.showInterludeDots,
        enabled = enabled
    ) { v -> onChange { it.copy(showInterludeDots = v) } }
    SettingsGroupDivider()
    SettingToggle(
        label = "提供元を表示",
        subtitle = "「Lyrics by lrc.red」などを小さく添えます（位置は下で選べます）",
        checked = detail.showLyricsAttribution,
        enabled = enabled
    ) { v -> onChange { it.copy(showLyricsAttribution = v) } }
    SettingsGroupDivider()
    SettingSegmentRow(
        title = "提供元の表示位置",
        subtitle = LyricsAttributionPosition.entries
            .firstOrNull { it == detail.lyricsAttributionPosition }
            ?.description,
        options = LyricsAttributionPosition.entries.map { it to it.label },
        selected = detail.lyricsAttributionPosition,
        enabled = enabled && detail.showLyricsAttribution
    ) { position -> onChange { it.copy(lyricsAttributionPosition = position) } }
    SettingsGroupDivider()
    Column(modifier = Modifier.padding(top = 8.dp)) {
        Text(
            text = "歌詞の提供元と優先順位",
            color = colorScheme.onSurface,
            fontSize = 15.sp
        )
        Text(
            text = "上から順に検索し、最初に同期歌詞が見つかった提供元を使います。" +
                "左端の≡を長押しして上下に動かすと、順番を入れ替えられます。" +
                "lrc.red の歌詞はクレジット表示が必須のため、OFFにしても必ず出ます。",
            color = colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            lineHeight = 16.sp
        )
    }
    LyricsProviderOrderList(
        order = detail.lyricsProviderOrder,
        enabledProviders = detail.lyricsEnabledProviders,
        enabled = enabled,
        onToggle = { provider, checked ->
            onChange {
                it.copy(
                    lyricsEnabledProviders = if (checked) {
                        it.lyricsEnabledProviders + provider
                    } else {
                        it.lyricsEnabledProviders - provider
                    }
                )
            }
        },
        onReorder = { reordered -> onChange { it.copy(lyricsProviderOrder = reordered) } }
    )
}

/**
 * v2.1.3: レイアウトごとのメッセージ通知設定エディタ
 * （受信 ON/OFF・すべてのアプリ・対象アプリの選択・本文表示・アイコンの色）。
 */
@Composable
internal fun LayoutNotificationEditor(
    detail: LayoutDetailSettings,
    onChange: ((LayoutDetailSettings) -> LayoutDetailSettings) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()
    val context = LocalContext.current
    var showPicker by remember { mutableStateOf(false) }
    var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var loadingApps by remember { mutableStateOf(false) }
    LaunchedEffect(showPicker) {
        if (showPicker && installedApps.isEmpty()) {
            loadingApps = true
            installedApps = runCatching {
                withContext(Dispatchers.IO) { InstalledAppsLoader.load(context) }
            }.getOrDefault(emptyList())
            loadingApps = false
        }
    }
    if (showPicker) {
        NotificationAppPickerDialog(
            selectedPackages = detail.notificationSelectedPackages,
            installedApps = installedApps,
            isLoading = loadingApps,
            onToggle = { packageName ->
                onChange { d ->
                    d.copy(
                        notificationSelectedPackages = if (packageName in d.notificationSelectedPackages) {
                            d.notificationSelectedPackages - packageName
                        } else {
                            d.notificationSelectedPackages + packageName
                        }
                    )
                }
            },
            onDismiss = { showPicker = false }
        )
    }

    SettingToggle(
        label = "通知を受け取って表示する",
        subtitle = "選んだアプリの通知をカードで表示します",
        checked = detail.notificationEnabled
    ) { v -> onChange { it.copy(notificationEnabled = v) } }
    SettingsGroupDivider()
    SettingToggle(
        label = "すべてのアプリから通知を受け取る",
        subtitle = "ONにすると、アプリを選ばなくてもインストール済みの全アプリの通知を表示します（選んだアプリの設定は残ります）",
        checked = detail.notificationAllowAllApps,
        enabled = detail.notificationEnabled
    ) { v -> onChange { it.copy(notificationAllowAllApps = v) } }
    SettingsGroupDivider()
    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text("通知を表示するアプリ", color = colorScheme.onSurface, fontSize = 15.sp)
                Text(
                    text = when {
                        detail.notificationAllowAllApps -> "すべて許可中（全アプリ対象）"
                        detail.notificationSelectedPackages.isEmpty() -> "0件選択中・まだ何も表示されません"
                        else -> "${detail.notificationSelectedPackages.size}件選択中"
                    },
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
            }
            FilledTonalButton(
                onClick = {
                    haptics.click()
                    showPicker = true
                },
                enabled = detail.notificationEnabled,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.height(CcTouch.CompactMin)
            ) {
                Text("選ぶ", fontSize = 13.sp)
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "インストール済みのアプリから複数選べます（LINE・Instagram・メールなど）。",
            color = colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "勉強タイマーや配達の進捗など、計測中・進行中の通知（ライブ通知）もカードで表示します。" +
                "Studyplus の勉強記録は選ばなくても表示されます。",
            color = colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
    }
    SettingsGroupDivider()
    SettingToggle(
        label = "通知の本文を表示",
        subtitle = "OFFにすると送信者名とアプリ名だけになります",
        checked = detail.notificationShowBody,
        enabled = detail.notificationEnabled
    ) { v -> onChange { it.copy(notificationShowBody = v) } }
    SettingsGroupDivider()
    SettingSegmentRow(
        title = "通知アイコンの色",
        subtitle = NotificationIconColorMode.entries
            .firstOrNull { it == detail.notificationIconColorMode }
            ?.description,
        options = NotificationIconColorMode.entries.map { it to it.label },
        selected = detail.notificationIconColorMode,
        enabled = detail.notificationEnabled
    ) { mode -> onChange { it.copy(notificationIconColorMode = mode) } }
}

/** v2.1.2: レイアウト編集画面のカテゴリー（選んだカテゴリーの設定だけを表示する）。 */
internal enum class LayoutEditorSection(val label: String) {
    CLOCK_CHARGING("時計・充電"),
    MUSIC_LYRICS("音楽・歌詞"),
    NEWS_NOTIFICATION("ニュース・通知"),
    APPEARANCE("画面・デザイン・自動化"),
    PLACEMENT("配置・リサイズ")
}

/** v2.1.13: カード（ウィジェット）の種類から、レイアウト編集画面で開くべき設定カテゴリーを返す。 */
internal fun editorSectionForWidget(id: WidgetId): LayoutEditorSection = when (id) {
    WidgetId.CLOCK, WidgetId.BATTERY, WidgetId.CHARGING -> LayoutEditorSection.CLOCK_CHARGING
    WidgetId.MUSIC, WidgetId.LYRICS -> LayoutEditorSection.MUSIC_LYRICS
    WidgetId.NEWS_CARDS, WidgetId.NEWS_TICKER, WidgetId.NOTIFICATION -> LayoutEditorSection.NEWS_NOTIFICATION
    WidgetId.CALENDAR, WidgetId.WEATHER -> LayoutEditorSection.PLACEMENT
}
