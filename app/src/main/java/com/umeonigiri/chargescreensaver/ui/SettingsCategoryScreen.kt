@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.umeonigiri.chargescreensaver.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.layout.wrapContentWidth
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

@Composable
internal fun SettingsCategoryScreen(
    category: SettingsCategory,
    settings: AppSettings,
    hasNotificationAccess: Boolean,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
    onOpenDreamSettings: () -> Unit,
    newsState: NewsUiState,
    onRefreshNews: (NewsSettings) -> Unit,
    layoutRepository: LayoutRepository?,
    layoutLibrary: LayoutLibrary,
    realLayoutPlan: ProfileLayoutPlan,
    pseudoLayoutPlan: ProfileLayoutPlan,
    layoutNotices: List<String>,
    layoutPreviewContent: (@Composable (LayoutDefinition, LayoutPreviewConfig, onExit: () -> Unit) -> Unit)?,
    editingLayoutId: String?,
    onEditingLayoutIdChange: (String?) -> Unit,
    layoutEditorExitRequest: Int = 0,
    widgetSettingsFocus: WidgetSettingsFocus? = null,
    onWidgetSettingsFocusConsumed: () -> Unit = {},
    onOpenFullPreview: (LayoutFullPreviewTarget) -> Unit,
    onOpenDragEditPreview: (String) -> Unit,
    onApplyNewsSettings: (NewsSettings) -> Unit,
    onNavigateCategory: (SettingsCategory) -> Unit,
    onBack: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    // v1.8.2: 「at Music」の見出しの下にも、設定トップと同じ今月の集計を出す。
    val appContext = LocalContext.current
    val atMusicVersion by com.umeonigiri.chargescreensaver.data.AtMusicRepository.version.collectAsState()
    val atMusicSummary = remember(atMusicVersion) {
        runCatching {
            com.umeonigiri.chargescreensaver.data.AtMusicRepository.categorySummary(appContext)
        }.getOrNull()
    }
    // v2.1.0: 編集画面に埋め込むインラインプレビュー用（終了コールバックは使わない）
    // v2.1.13: カードをタップしたときの設定移動と、背景タップでの全画面プレビューも渡す。
    val inlineLayoutPreview: (@Composable (LayoutDefinition, ((WidgetId) -> Unit)?, (() -> Unit)?) -> Unit)? = layoutPreviewContent?.let { content ->
        { definition, onTapWidget, onBackgroundTap ->
            content(
                definition,
                LayoutPreviewConfig(
                    onWidgetTap = onTapWidget,
                    onPreviewBackgroundTap = onBackgroundTap
                ),
                {}
            )
        }
    }

    Column(
        modifier = Modifier
            .fillMaxHeight()
            // v2.3.16: 最大幅（CcLayout.MaxContentWidth）をトークンにし、広幅では中央に寄せる。
            .wrapContentWidth(Alignment.CenterHorizontally)
            .widthIn(max = CcLayout.MaxContentWidth)
            .fillMaxWidth()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = CcSpace.ScreenHorizontal, vertical = CcSpace.XL)
    ) {
        // 戻るピル＋カテゴリータイトル
        Surface(
            onClick = onBack,
            color = colorScheme.surfaceContainerHigh,
            shape = CircleShape
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                // v2.3.16: 左右 14 → 16（CcSpace.L）。Surface(onClick) の 48dp タップ領域はそのまま。
                modifier = Modifier.padding(horizontal = CcSpace.L, vertical = CcSpace.S)
            ) {
                Icon(
                    imageVector = AppIcons.ArrowBack,
                    contentDescription = "設定に戻る",
                    tint = colorScheme.onSurface,
                    modifier = Modifier.size(CcSpace.XL)
                )
                Spacer(modifier = Modifier.width(CcSpace.S))
                Text(
                    text = "設定",
                    color = colorScheme.onSurface,
                    fontSize = CcType.Body.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(modifier = Modifier.height(CcSpace.L))
        Text(
            text = category.title,
            color = colorScheme.onBackground,
            fontSize = CcType.PageTitle.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = CcSpace.S)
        )
        // v2.5.1: 説明だけのサマリーは見出し直下に出さない（状態を示すものだけ）。
        if (category == SettingsCategory.SYSTEM || category == SettingsCategory.AT_MUSIC) {
            Spacer(modifier = Modifier.height(CcSpace.XS))
            Text(
                text = category.summary(settings, hasNotificationAccess, atMusicSummary),
                color = colorScheme.onSurfaceVariant,
                fontSize = CcType.Label.sp,
                modifier = Modifier.padding(horizontal = CcSpace.S)
            )
        }

        Spacer(modifier = Modifier.height(CcSpace.XL))

        when (category) {
            SettingsCategory.LAYOUT -> LayoutLibraryCategory(
                repository = layoutRepository,
                library = layoutLibrary,
                realPlan = realLayoutPlan,
                pseudoPlan = pseudoLayoutPlan,
                notices = layoutNotices,
                previewContent = inlineLayoutPreview,
                editingId = editingLayoutId,
                onEditingIdChange = onEditingLayoutIdChange,
                exitRequestToken = layoutEditorExitRequest,
                widgetSettingsFocus = widgetSettingsFocus,
                onWidgetSettingsFocusConsumed = onWidgetSettingsFocusConsumed,
                onOpenFullPreview = onOpenFullPreview,
                onOpenDragEditPreview = onOpenDragEditPreview,
                onOpenSchedule = { onNavigateCategory(SettingsCategory.SCHEDULE) },
                onApplyNewsSettings = onApplyNewsSettings,
                onRefreshNews = onRefreshNews,
                newsState = newsState
            )
            SettingsCategory.SCHEDULE -> LayoutScheduleCategory(
                repository = layoutRepository,
                library = layoutLibrary,
                realPlan = realLayoutPlan,
                pseudoPlan = pseudoLayoutPlan,
                onOpenLayouts = { onNavigateCategory(SettingsCategory.LAYOUT) }
            )
            SettingsCategory.SYSTEM -> InteractionCategory(settings, onUpdate)
            SettingsCategory.DIAGNOSTICS -> DiagnosticsCategory(
                hasNotificationAccess = hasNotificationAccess,
                onOpenNotificationAccessSettings = onOpenNotificationAccessSettings,
                onOpenDreamSettings = onOpenDreamSettings,
                // v2.5.9: 本番SSの傾き自動回転は「いまアクティブな本番レイアウトの横向き許可」で決まる。
                realAllowLandscape = remember(layoutLibrary, realLayoutPlan) {
                    val now = java.util.Calendar.getInstance()
                    val minuteOfDay = now.get(java.util.Calendar.HOUR_OF_DAY) * 60 +
                        now.get(java.util.Calendar.MINUTE)
                    com.umeonigiri.chargescreensaver.data.LayoutResolver
                        .resolveWithRule(layoutLibrary, realLayoutPlan, minuteOfDay)
                        .definition.appearance.allowLandscape
                }
            )
            SettingsCategory.AT_MUSIC -> AtMusicCategory(
                hasNotificationAccess = hasNotificationAccess,
                onOpenNotificationAccessSettings = onOpenNotificationAccessSettings
            )
            // v2.1.16: 到達不能だった旧共通設定カテゴリ（SCREEN/CLOCK/MUSIC/LYRICS/NEWS/NOTIFICATIONS/CHARGING/AUTOMATION）の
            // 詳細画面分岐は削除した（設定トップの5カテゴリのみを扱う）。
            else -> Unit
        }

        Spacer(modifier = Modifier.height(CcSpace.XXL))
    }
}

@Composable
internal fun InteractionCategory(
    settings: AppSettings,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()

    // グループ5：操作のフィードバック
    SettingsGroupCard(title = "操作のフィードバック") {
        SettingToggle(
            label = "操作時の振動（ハプティック）",
            checked = settings.hapticEnabled
        ) { v ->
            onUpdate { it.copy(hapticEnabled = v) }
            // ONにした瞬間から効くように、その場で反映して1回鳴らす
            haptics.enabled = v
            if (v) haptics.click()
        }
        SettingsGroupDivider()
        Column(modifier = Modifier.padding(vertical = CcSpace.S)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("振動の強さ", color = colorScheme.onSurface, fontSize = CcType.SectionTitle.sp)
                Text(
                    text = when {
                        !settings.hapticEnabled -> "オフ"
                        settings.hapticStrength <= 0.005f -> "0%（オフ）"
                        else -> "${(settings.hapticStrength * 100).roundToInt()}%"
                    },
                    color = if (settings.hapticEnabled) colorScheme.primary
                    else colorScheme.onSurfaceVariant,
                    fontSize = CcType.RowTitle.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            // M3 1.5.0: stateful Slider（SliderState）へ移行（v2.1.16: 共通ヘルパーへ整理）
            val hapticStrengthState = rememberSyncedSliderState(
                value = settings.hapticStrength,
                range = 0f..1f
            )
            Slider(
                state = hapticStrengthState,
                onValueChange = { v ->
                    val strength = v.coerceIn(0f, 1f)
                    // stateful Slider は onValueChange だけではつまみが動かないため、
                    // 状態側も明示的に更新する（v1.0.18 の実機不具合修正）
                    hapticStrengthState.value = strength
                    // ドラッグ中の刻みごとに、その時点の強さで鳴らす
                    haptics.strength = strength
                    haptics.sliderTick(strength, steps = 20)
                    onUpdate { it.copy(hapticStrength = strength) }
                },
                onValueChangeFinished = { haptics.sliderReleased() },
                enabled = settings.hapticEnabled,
                modifier = Modifier.semantics {
                    stateDescription = if (!settings.hapticEnabled) "オフ"
                    else "振動の強さ ${(settings.hapticStrength * 100).roundToInt()}%"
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
        }
        SettingsGroupDivider()
        Column(modifier = Modifier.padding(vertical = CcSpace.XS)) {
            Spacer(modifier = Modifier.height(CcSpace.XS))
            FilledTonalButton(
                onClick = { haptics.test() },
                enabled = settings.hapticEnabled && settings.hapticStrength > 0.005f,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(CcTouch.CompactMin)
            ) {
                Text("振動をテスト", fontSize = CcType.RowTitle.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
