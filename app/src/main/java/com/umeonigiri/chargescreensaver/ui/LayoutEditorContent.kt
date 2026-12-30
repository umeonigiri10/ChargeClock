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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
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
import com.umeonigiri.chargescreensaver.data.PlayerLeftButtonAction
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
import com.umeonigiri.chargescreensaver.data.OrientationScope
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
    /** v2.5.10: このレイアウトIDを対象にドラッグ配置編集プレビューを開く。 */
    onOpenDragEditPreview: (String) -> Unit = {},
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
    // v2.5.24: 編集スコープ（両方／縦画面／横画面）。既定は「両方」。
    var scopeName by rememberSaveable(original.id) { mutableStateOf(OrientationScope.BOTH.name) }
    val scope = OrientationScope.fromName(scopeName)
    // v2.1.3: 編集中のニュース下書きを即座にプレビューへ反映する（通信はしない）。
    // v2.5.24: スコープ（両方／縦画面／横画面）に応じた詳細設定の下書きを反映する。
    val newsDraft = when (scope) {
        OrientationScope.PORTRAIT -> draft.effectiveDetail(false).news
        OrientationScope.LANDSCAPE -> draft.effectiveDetail(true).news
        OrientationScope.BOTH -> draft.detail.news
    }
    LaunchedEffect(newsDraft) {
        onApplyNewsSettings(newsDraft)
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
                    now = now,
                    portraitOverrides = next.portraitOverrides,
                    landscapeOverrides = next.landscapeOverrides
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
    var editLandscapeChoice by rememberSaveable(original.id) { mutableStateOf(false) }
    // 配置編集で対象にする向き。スコープが縦画面／横画面のときはその向きに固定、両方のときは
    //   従来どおり「縦画面｜横画面」の切替（editLandscapeChoice）を使う。
    val editLandscape = when (scope) {
        OrientationScope.PORTRAIT -> false
        OrientationScope.LANDSCAPE -> true
        OrientationScope.BOTH -> editLandscapeChoice
    }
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

    // v2.5.24: スコープに応じて「いま画面に出している設定」を読む。
    //   両方 → 共有設定、縦画面 → 縦画面用（上書きが無ければ共有）、横画面 → 横画面用。
    fun currentVisibility(): LayoutVisibility = when (scope) {
        OrientationScope.BOTH -> draft.visibility
        OrientationScope.PORTRAIT -> draft.effectiveVisibility(false)
        OrientationScope.LANDSCAPE -> draft.effectiveVisibility(true)
    }
    fun currentAppearance(): LayoutAppearance = when (scope) {
        OrientationScope.BOTH -> draft.appearance
        OrientationScope.PORTRAIT -> draft.effectiveAppearance(false)
        OrientationScope.LANDSCAPE -> draft.effectiveAppearance(true)
    }
    fun currentDetail(): LayoutDetailSettings = when (scope) {
        OrientationScope.BOTH -> draft.detail
        OrientationScope.PORTRAIT -> draft.effectiveDetail(false)
        OrientationScope.LANDSCAPE -> draft.effectiveDetail(true)
    }

    fun updateDetail(transform: (LayoutDetailSettings) -> LayoutDetailSettings) {
        draft = draft.updateDetailScoped(scope) { transform(it).sanitized() }
    }

    fun updateVisibility(transform: (LayoutVisibility) -> LayoutVisibility) {
        draft = draft.updateVisibilityScoped(scope, transform)
    }

    fun updateAppearance(transform: (LayoutAppearance) -> LayoutAppearance) {
        draft = draft.updateAppearanceScoped(scope) { transform(it).sanitized() }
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
                text = "レイアウトを編集",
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
                    text = "組み込みプリセットの名前は変更できません",
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // リアルタイムプレビュー
        SettingsGroupCard(title = "プレビュー") {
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
                    Text("全画面でプレビュー", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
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
                } else if (original.isUserPreset) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "マイプリセットに追加済み",
                        color = colorScheme.onSurfaceVariant,
                        fontSize = 11.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // v2.1.2: 他のレイアウトとのコピー／ペースト（要望4・5）
        SettingsGroupCard(title = "コピー／ペースト") {
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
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
                    Text("設定をコピー", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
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
                    Text("設定をペースト", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // ---------------------------------------------------- 編集スコープ（v2.5.24）
        // 依頼「昔作ってた本番と疑似、両方みたいに各レイアウトそれぞれで縦画面と横画面で
        //   別の設定をできるようにしたい／設定欄のカテゴリーの上に配置みたいな」。
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OrientationScope.entries.forEach { option ->
                SlotPillButton(
                    text = option.label,
                    active = option == scope,
                    singleLine = true,
                    onClick = {
                        if (option != scope) haptics.click()
                        scopeName = option.name
                    }
                )
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = when (scope) {
                OrientationScope.BOTH -> "縦画面・横画面の両方に反映されます"
                OrientationScope.PORTRAIT -> "縦画面だけの設定を変更します"
                OrientationScope.LANDSCAPE -> "横画面だけの設定を変更します"
            },
            color = colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            modifier = Modifier.padding(bottom = 10.dp)
        )

        // ---------------------------------------------------- カテゴリー切替（v2.1.2）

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
                        text = "「${focusedWidget.title}」の設定",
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
                        checked = currentVisibility().showClock
                    ) { v -> updateVisibility { it.copy(showClock = v) } }
                    SettingsGroupDivider()
                    SettingToggle(
                        label = "日付・曜日を表示",
                        checked = currentVisibility().showDate
                    ) { v -> updateVisibility { it.copy(showDate = v) } }
                    SettingsGroupDivider()
                    SettingToggle(
                        label = "24時間表記",
                        checked = currentDetail().use24HourFormat
                    ) { v -> updateDetail { it.copy(use24HourFormat = v) } }
                }

                Spacer(modifier = Modifier.height(12.dp))

                SettingsGroupCard(title = "充電情報") {
                    SettingToggle(
                        label = "バッテリー残量を表示",
                        subtitle = null,
                        checked = currentVisibility().showBattery
                    ) { v -> updateVisibility { it.copy(showBattery = v) } }
                    SettingsGroupDivider()
                    SettingToggle(
                        label = "残り時間の予測を表示",
                        checked = currentVisibility().showChargeEstimate
                    ) { v -> updateVisibility { it.copy(showChargeEstimate = v) } }
                    SettingsGroupDivider()
                    SettingToggle(
                        label = "バッテリー温度（°C）",
                        checked = currentVisibility().showTemperature
                    ) { v -> updateVisibility { it.copy(showTemperature = v) } }
                    SettingsGroupDivider()
                    SettingToggle(
                        label = "充電電力（W）",
                        checked = currentVisibility().showPowerWatt
                    ) { v -> updateVisibility { it.copy(showPowerWatt = v) } }
                    SettingsGroupDivider()
                    SettingToggle(
                        label = "バッテリー電圧（V）",
                        checked = currentVisibility().showVoltage
                    ) { v -> updateVisibility { it.copy(showVoltage = v) } }
                    SettingsGroupDivider()
                    SettingToggle(
                        label = "充電速度（%/h・mA）",
                        checked = currentVisibility().showChargeSpeed
                    ) { v -> updateVisibility { it.copy(showChargeSpeed = v) } }
                    SettingsGroupDivider()
                    SettingSegmentRow(
                        title = "バッテリーカードの配置",
                        subtitle = currentVisibility().chargingLayoutMode.description,
                        options = ChargingLayoutMode.entries.map { it to it.label },
                        selected = currentVisibility().chargingLayoutMode
                    ) { mode -> updateVisibility { it.copy(chargingLayoutMode = mode) } }
                }
            }

            LayoutEditorSection.MUSIC_LYRICS -> {
                SettingsGroupCard(title = "音楽プレーヤー") {
                    SettingToggle(
                        label = "再生中の音楽情報を表示",
                        checked = currentVisibility().showMedia
                    ) { v -> updateVisibility { it.copy(showMedia = v) } }
                    SettingsGroupDivider()
                    SettingToggle(
                        label = "アルバムアートを表示",
                        checked = currentVisibility().showAlbumArt
                    ) { v -> updateVisibility { it.copy(showAlbumArt = v) } }
                    SettingsGroupDivider()
                    SettingToggle(
                        label = "オーディオビジュアライザーを表示",
                        checked = currentVisibility().showAudioVisualizer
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
                            selected = currentAppearance().albumArtColorMode,
                            onSelect = { mode ->
                                updateAppearance { it.copy(albumArtColorMode = mode) }
                            }
                        )
                    }
                    SettingsGroupDivider()
                    // v2.5.18: 音楽プレーヤーモードの1番左のボタンに割り当てる機能（既定はシャッフル）。
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp)
                    ) {
                        Text("プレーヤー左端のボタン", color = colorScheme.onSurface, fontSize = 15.sp)
                        Spacer(modifier = Modifier.height(8.dp))
                        SettingPills(
                            options = listOf(
                                PlayerLeftButtonAction.SHUFFLE to PlayerLeftButtonAction.SHUFFLE.label,
                                PlayerLeftButtonAction.SEEK_BACK to PlayerLeftButtonAction.SEEK_BACK.label,
                                PlayerLeftButtonAction.SEEK_FORWARD to PlayerLeftButtonAction.SEEK_FORWARD.label
                            ),
                            selected = currentAppearance().playerLeftButtonAction,
                            onSelect = { action ->
                                updateAppearance { it.copy(playerLeftButtonAction = action) }
                            }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        SettingPills(
                            options = listOf(
                                PlayerLeftButtonAction.REPEAT to PlayerLeftButtonAction.REPEAT.label,
                                PlayerLeftButtonAction.NONE to PlayerLeftButtonAction.NONE.label
                            ),
                            selected = currentAppearance().playerLeftButtonAction,
                            onSelect = { action ->
                                updateAppearance { it.copy(playerLeftButtonAction = action) }
                            }
                        )
                    }
                    SettingsGroupDivider()
                    SettingToggle(
                        label = "メイン画面のジャケット色アンビエント",
                        checked = currentAppearance().showMainAmbient
                    ) { v -> updateAppearance { it.copy(showMainAmbient = v) } }
                    SettingsGroupDivider()
                    SettingToggle(
                        label = "音に合わせて動かす（オーディオ連動）",
                        checked = currentAppearance().ambientAudioReactive
                    ) { v -> updateAppearance { it.copy(ambientAudioReactive = v) } }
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
                            selected = currentAppearance().ambientStrength,
                            onSelect = { strength ->
                                updateAppearance { it.copy(ambientStrength = strength) }
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                SettingsGroupCard(title = "歌詞") {
                    SettingToggle(
                        label = "歌詞を表示",
                        checked = currentVisibility().showLyrics
                    ) { v -> updateVisibility { it.copy(showLyrics = v) } }
                    SettingsGroupDivider()
                    LayoutLyricsEditor(
                        detail = currentDetail(),
                        enabled = currentVisibility().showLyrics,
                        onChange = { transform -> updateDetail(transform) }
                    )
                }
            }

            LayoutEditorSection.NEWS_NOTIFICATION -> {
                SettingsGroupCard(title = "ニュース") {
                    SettingToggle(
                        label = "ニュースカードを表示",
                        checked = currentVisibility().showNewsCards
                    ) { v -> updateVisibility { it.copy(showNewsCards = v) } }
                    SettingsGroupDivider()
                    SettingToggle(
                        label = "ニューステロップを表示",
                        checked = currentVisibility().showNewsTicker
                    ) { v -> updateVisibility { it.copy(showNewsTicker = v) } }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // v2.1.3: RSS フィード・更新間隔・件数・テロップ速度などもレイアウトごとに編集できる
                NewsSettingsEditor(
                    news = currentDetail().news,
                    onNewsChange = { updated -> updateDetail { it.copy(news = updated) } },
                    newsState = newsState,
                    onRefreshNews = onRefreshNews,
                    showLayoutVisibilityInfo = false
                )

                Spacer(modifier = Modifier.height(12.dp))

                SettingsGroupCard(title = "メッセージ通知") {
                    SettingToggle(
                        label = "通知カードを表示",
                        checked = currentVisibility().showNotification
                    ) { v -> updateVisibility { it.copy(showNotification = v) } }
                    SettingsGroupDivider()
                    LayoutNotificationEditor(
                        detail = currentDetail(),
                        onChange = { transform -> updateDetail(transform) }
                    )
                }
            }

            LayoutEditorSection.APPEARANCE -> {
                LayoutAppearanceEditor(
                    appearance = currentAppearance(),
                    onChange = { transform -> updateAppearance(transform) }
                )
            }

            LayoutEditorSection.PLACEMENT -> {
                if (isFixedPlacementPreset) {
                    // v2.1.4: プリセットのカード配置は固定。代わりに自由配置の
                    //   Custom レイアウトとしてコピーして編集する導線を出す。
                    SettingsGroupCard(title = "配置・リサイズ（プリセット固定）") {
                        Text(
                            text = "プリセットの配置は固定です。",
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
                                            showClock = currentVisibility().showClock,
                                            showDate = currentVisibility().showDate,
                                            showBattery = currentVisibility().showBattery,
                                            showChargeEstimate = currentVisibility().showChargeEstimate,
                                            showTemperature = currentVisibility().showTemperature,
                                            showPowerWatt = currentVisibility().showPowerWatt,
                                            showVoltage = currentVisibility().showVoltage,
                                            showChargeSpeed = currentVisibility().showChargeSpeed,
                                            showMedia = currentVisibility().showMedia,
                                            showLyrics = currentVisibility().showLyrics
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
                                    onMessage("コピーできませんでした")
                                } else {
                                    onOpenSaved(created.id)
                                }
                            },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp)
                        ) {
                            Text("Custom としてコピー", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else if (draft.config.preset != LayoutPreset.CUSTOM) {
                    SettingsGroupCard(title = "レイアウト配置") {
                        SettingInfoRow(
                            title = "${draft.config.preset.label} の配置をベースにしています"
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
                            Text("Custom に変換", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                } else {
                    SettingsGroupCard(title = "レイアウト配置（Custom）") {
                        // 編集する向き
                        // v2.5.24: 上のスコープが「縦画面」「横画面」のときはその向きの配置を編集する
                        //   （ここでの切替は出さない）。「両方」のときは従来どおり配置の向きを選べる。
                        if (scope == OrientationScope.BOTH) {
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
                                        editLandscapeChoice = false
                                    }
                                )
                                SlotPillButton(
                                    text = "横画面",
                                    active = editLandscape,
                                    onClick = {
                                        haptics.click()
                                        editLandscapeChoice = true
                                    }
                                )
                            }
                        } else {
                            Text(
                                text = "${orientationLabel}の配置を編集しています",
                                color = colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                                modifier = Modifier.padding(vertical = 6.dp)
                            )
                        }
                        SettingsGroupDivider()
                        SettingToggle(
                            label = "自由配置を使う",
                            checked = draft.config.freePlacement
                        ) { v ->
                            updateConfig { current ->
                                if (v) {
                                    LayoutConfig.fillDefaultPositions(
                                        current = current,
                                        showClock = currentVisibility().showClock,
                                        showDate = currentVisibility().showDate,
                                        showBattery = currentVisibility().showBattery,
                                        showChargeEstimate = currentVisibility().showChargeEstimate,
                                        showTemperature = currentVisibility().showTemperature,
                                        showPowerWatt = currentVisibility().showPowerWatt,
                                        showVoltage = currentVisibility().showVoltage,
                                        showChargeSpeed = currentVisibility().showChargeSpeed,
                                        showMedia = currentVisibility().showMedia,
                                        showLyrics = currentVisibility().showLyrics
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
                                checked = draft.config.stackEnabled
                            ) { v ->
                                updateConfig { it.copy(stackEnabled = v) }
                            }
                            SettingsGroupDivider()
                            // v2.5.24: 依頼「『縦方向→横方向』のカードは何をするのか全然説明がないから
                            //   混乱すると思う」→ 見出しと短い説明を添える。
                            Text(
                                text = "配置・表示をコピー",
                                color = colorScheme.onSurface,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(top = 6.dp)
                            )
                            Text(
                                text = "押した向きのカードの配置・サイズ・表示を、もう一方の向きへコピーします",
                                color = colorScheme.onSurfaceVariant,
                                fontSize = 11.sp,
                                lineHeight = 16.sp
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                SlotPillButton(text = "縦画面 → 横画面", onClick = {
                                    haptics.click()
                                    updateConfig { it.copyOrientationSettings(fromLandscape = false) }
                                    feedback = "縦画面のカード配置・サイズ・表示を横画面へコピーしました"
                                })
                                SlotPillButton(text = "横画面 → 縦画面", onClick = {
                                    haptics.click()
                                    updateConfig { it.copyOrientationSettings(fromLandscape = true) }
                                    feedback = "横画面のカード配置・サイズ・表示を縦画面へコピーしました"
                                })
                            }
                            // v2.5.10: このカードからも、いま編集中のレイアウトをそのまま
                            //   ドラッグ配置編集できる近道を追加（依頼「このレイアウト配置のところにも
                            //   ドラッグ配置編集っていう欄を追加したらいいかも」）。
                            //   未保存の編集があれば先に保存してから、レイアウトIDを対象に
                            //   ドラッグ配置編集プレビューを開く（保存先はこのレイアウトID）。
                            SettingsGroupDivider()
                            FilledTonalButton(
                                onClick = {
                                    haptics.click()
                                    if (saveDraft()) {
                                        onOpenDragEditPreview(draft.id)
                                    }
                                },
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .height(CcTouch.CompactMin)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "ドラッグ配置編集",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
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
                                    checked = cfg.visible
                                ) { v ->
                                    updateConfig { current ->
                                        val base = current.config(id, editLandscape)
                                        current.withConfig(id, base.copy(visible = v), editLandscape)
                                    }
                                }
                            } else {
                                SettingInfoRow(id.title)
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
                                            label = "文字サイズ",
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
                                            label = "幅",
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
                                            label = "高さ",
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
                                            label = "カードサイズ",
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
                                            label = "横位置",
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
                                            label = "縦位置",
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
                                        text = "初期値に戻す",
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
                        "「${draft.name}」を初期状態に戻します（保存で確定）。"
                    } else {
                        "「${draft.name}」を元のプリセットの既定値に戻します（保存で確定）。"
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
                feedback = "「${source.name}」から $parts をコピーしました"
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
                    count == 0 -> "変更はありませんでした"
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
        options = LyricsDisplayMode.entries.map { it to it.label },
        selected = detail.lyricsDisplayMode,
        enabled = enabled
    ) { mode -> onChange { it.copy(lyricsDisplayMode = mode) } }
    SettingsGroupDivider()
    // v2.3.15: ジャケット拡大中（曲タブ）の歌詞表示スタイル。縦画面と横画面で別々に選べる。
    SettingSegmentRow(
        title = "ジャケット拡大中の歌詞（縦画面）",
        options = JacketLyricsDisplay.entries.map { it to it.label },
        selected = detail.portraitJacketLyricsDisplay,
        enabled = enabled
    ) { mode -> onChange { it.copy(portraitJacketLyricsDisplay = mode) } }
    SettingsGroupDivider()
    SettingSegmentRow(
        title = "ジャケット拡大中の歌詞（横画面）",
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
        checked = detail.showInterludeDots,
        enabled = enabled
    ) { v -> onChange { it.copy(showInterludeDots = v) } }
    SettingsGroupDivider()
    SettingSegmentRow(
        title = "提供元の表示位置",
        options = LyricsAttributionPosition.entries.map { it to it.label },
        selected = detail.lyricsAttributionPosition,
        enabled = enabled
    ) { position -> onChange { it.copy(lyricsAttributionPosition = position) } }
    SettingsGroupDivider()
    Column(modifier = Modifier.padding(top = 8.dp)) {
        Text(
            text = "歌詞の提供元と優先順位",
            color = colorScheme.onSurface,
            fontSize = 15.sp
        )
        Text(
            text = "≡ を長押しして並び替え",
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
        checked = detail.notificationEnabled
    ) { v -> onChange { it.copy(notificationEnabled = v) } }
    SettingsGroupDivider()
    SettingToggle(
        label = "すべてのアプリから通知を受け取る",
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
                        detail.notificationAllowAllApps -> "すべてのアプリ"
                        detail.notificationSelectedPackages.isEmpty() -> "0件"
                        else -> "${detail.notificationSelectedPackages.size}件"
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
    }
    SettingsGroupDivider()
    SettingToggle(
        label = "通知の本文を表示",
        checked = detail.notificationShowBody,
        enabled = detail.notificationEnabled
    ) { v -> onChange { it.copy(notificationShowBody = v) } }
    SettingsGroupDivider()
    SettingSegmentRow(
        title = "通知アイコンの色",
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
