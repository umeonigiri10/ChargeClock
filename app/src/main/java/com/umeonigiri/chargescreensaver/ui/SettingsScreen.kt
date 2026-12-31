@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.umeonigiri.chargescreensaver.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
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
import androidx.compose.material.icons.rounded.Email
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
import com.umeonigiri.chargescreensaver.BuildConfig
import com.umeonigiri.chargescreensaver.data.UpdateCheckResult
import com.umeonigiri.chargescreensaver.data.UpdateNotification
import com.umeonigiri.chargescreensaver.data.UpdateRepository
import com.umeonigiri.chargescreensaver.data.isUpdateAvailable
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
import com.umeonigiri.chargescreensaver.data.LayoutLibrary
import com.umeonigiri.chargescreensaver.data.LayoutRepository
import com.umeonigiri.chargescreensaver.data.NewsSettings
import com.umeonigiri.chargescreensaver.data.ProfileLayoutPlan
import com.umeonigiri.chargescreensaver.news.NewsUiState
import com.umeonigiri.chargescreensaver.data.SettingsEditing
import com.umeonigiri.chargescreensaver.data.SettingsProfile
import com.umeonigiri.chargescreensaver.data.SettingsSync
import com.umeonigiri.chargescreensaver.data.SupportLinks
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
fun SettingsScreen(
    settings: AppSettings,
    profile: SettingsProfile,
    hasNotificationAccess: Boolean,
    onSelectProfile: (SettingsProfile) -> Unit,
    onCopyProfileSettings: () -> Unit,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    onStartPreview: () -> Unit,
    onOpenDreamSettings: () -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
    onPreviewNotification: () -> Unit,
    onPreviewLiveNotification: () -> Unit,
    /** v1.8.1: 本番と疑似の両方を同時に変えるか。 */
    syncBoth: Boolean = false,
    /** v1.8.1: 「両方（自動反映）」のON/OFF。 */
    onSetSyncBoth: (Boolean) -> Unit = {},
    /** v1.6.11: 再生中の曲の「この曲だけのタイミング調整」カードに出す内容。 */
    trackTiming: TrackTimingUi = TrackTimingUi(),
    onSetTrackOffset: (Int) -> Unit = {},
    onClearTrackOffset: () -> Unit = {},
    /** v2.0.0: RSS ニュースの取得状況（ニュースカテゴリの表示用）。 */
    newsState: NewsUiState = NewsUiState(),
    /** v2.0.0: RSS ニュースを今すぐ更新する。 */
    onRefreshNews: (NewsSettings) -> Unit = {},
    /** v2.0.1: プレビューを配置編集モードで開く（Custom の「プレビューでドラッグ配置を編集」）。 */
    onStartLayoutEditPreview: () -> Unit = {},
    /** v2.0.1: 設定画面で変えたニュース設定をリポジトリへ反映する（件数・速度のプレビューを即時更新）。 */
    onApplyNewsSettings: (NewsSettings) -> Unit = {},
    /** v2.1.0: 共通レイアウトライブラリ・本番／疑似の時間帯プラン（未指定なら空の既定値）。 */
    layoutRepository: LayoutRepository? = null,
    /** v2.1.0: レイアウト編集画面に埋め込むリアルタイムプレビュー（本番と同じ ScreensaverScreen）。 */
    layoutPreviewContent: (@Composable (LayoutDefinition, LayoutPreviewConfig, onExit: () -> Unit) -> Unit)? = null,
    /** v2.1.0: 保存済みレイアウトを指定してドラッグ配置編集プレビューを開く。 */
    onOpenDragEditPreview: (String) -> Unit = {},
    /** v2.1.4: MainActivity 側の全画面プレビューが重なっている間は、設定画面側の戻る処理を止める。 */
    previewOverlayActive: Boolean = false,
    /**
     * v2.1.9: 疑似スクリーンセーバーの歯車ボタンから戻ったとき、いま表示していた
     * レイアウトの編集画面（画面・デザイン＞レイアウト管理）を直接開くためのレイアウト ID。
     */
    openLayoutEditorRequest: String? = null,
    /** v2.1.9: [openLayoutEditorRequest] を処理したら呼ばれる（要求をクリアする）。 */
    onOpenLayoutEditorRequestConsumed: () -> Unit = {},
    /** v2.1.13: プレビューのカード設定シートから、編集画面の詳細設定を開く要求（レイアウトIDとウィジェット）。 */
    openWidgetSettingsRequest: Pair<String, WidgetId>? = null,
    onOpenWidgetSettingsRequestConsumed: () -> Unit = {},
    /**
     * v2.4.2: レイアウト編集画面・レイアウト一覧からの全画面プレビューの表示状態と、
     * そのプレビューに映しているレイアウトの「横向きを許可する」を MainActivity へ知らせる
     * （MainActivity が requestedOrientation を切り替える）。
     */
    onFullPreviewOrientationChange: (active: Boolean, allowLandscape: Boolean) -> Unit = { _, _ -> },
    /** v2.5.5: 更新通知のタップから開いたとき、設定トップへ戻して更新ダイアログを出す要求。 */
    openUpdateDialogRequest: Boolean = false,
    onOpenUpdateDialogRequestConsumed: () -> Unit = {}
) {
    // 振動のON/OFFと強さは設定画面全体で1つのハプティクスに集約する
    val haptics = rememberSettingHaptics(
        enabled = settings.hapticEnabled,
        strength = settings.hapticStrength
    )
    CompositionLocalProvider(LocalSettingHaptics provides haptics) {
        SettingsScreenContent(
            settings = settings,
            profile = profile,
            hasNotificationAccess = hasNotificationAccess,
            onSelectProfile = onSelectProfile,
            onCopyProfileSettings = onCopyProfileSettings,
            onUpdate = onUpdate,
            onStartPreview = onStartPreview,
            onOpenDreamSettings = onOpenDreamSettings,
            onOpenNotificationAccessSettings = onOpenNotificationAccessSettings,
            onPreviewNotification = onPreviewNotification,
            onPreviewLiveNotification = onPreviewLiveNotification,
            syncBoth = syncBoth,
            onSetSyncBoth = onSetSyncBoth,
            trackTiming = trackTiming,
            onSetTrackOffset = onSetTrackOffset,
            onClearTrackOffset = onClearTrackOffset,
            newsState = newsState,
            onRefreshNews = onRefreshNews,
            onStartLayoutEditPreview = onStartLayoutEditPreview,
            onApplyNewsSettings = onApplyNewsSettings,
            layoutRepository = layoutRepository,
            layoutPreviewContent = layoutPreviewContent,
            onOpenDragEditPreview = onOpenDragEditPreview,
            previewOverlayActive = previewOverlayActive,
            openLayoutEditorRequest = openLayoutEditorRequest,
            onOpenLayoutEditorRequestConsumed = onOpenLayoutEditorRequestConsumed,
            openWidgetSettingsRequest = openWidgetSettingsRequest,
            onOpenWidgetSettingsRequestConsumed = onOpenWidgetSettingsRequestConsumed,
            onFullPreviewOrientationChange = onFullPreviewOrientationChange,
            openUpdateDialogRequest = openUpdateDialogRequest,
            onOpenUpdateDialogRequestConsumed = onOpenUpdateDialogRequestConsumed
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SettingsScreenContent(
    settings: AppSettings,
    profile: SettingsProfile,
    hasNotificationAccess: Boolean,
    onSelectProfile: (SettingsProfile) -> Unit,
    onCopyProfileSettings: () -> Unit,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    onStartPreview: () -> Unit,
    onOpenDreamSettings: () -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
    onPreviewNotification: () -> Unit,
    onPreviewLiveNotification: () -> Unit,
    syncBoth: Boolean,
    onSetSyncBoth: (Boolean) -> Unit,
    trackTiming: TrackTimingUi,
    onSetTrackOffset: (Int) -> Unit,
    onClearTrackOffset: () -> Unit,
    newsState: NewsUiState,
    onRefreshNews: (NewsSettings) -> Unit,
    onStartLayoutEditPreview: () -> Unit,
    onApplyNewsSettings: (NewsSettings) -> Unit,
    layoutRepository: LayoutRepository?,
    layoutPreviewContent: (@Composable (LayoutDefinition, LayoutPreviewConfig, onExit: () -> Unit) -> Unit)?,
    onOpenDragEditPreview: (String) -> Unit,
    previewOverlayActive: Boolean,
    openLayoutEditorRequest: String?,
    onOpenLayoutEditorRequestConsumed: () -> Unit,
    openWidgetSettingsRequest: Pair<String, WidgetId>? = null,
    onOpenWidgetSettingsRequestConsumed: () -> Unit = {},
    onFullPreviewOrientationChange: (active: Boolean, allowLandscape: Boolean) -> Unit = { _, _ -> },
    openUpdateDialogRequest: Boolean = false,
    onOpenUpdateDialogRequestConsumed: () -> Unit = {}
) {
    val haptics = currentSettingHaptics()
    val context = LocalContext.current

    // v2.1.0: 共通レイアウトライブラリと本番／疑似の時間帯プラン
    val emptyLibrary = remember { MutableStateFlow(LayoutLibrary()) }
    val emptyPlan = remember { MutableStateFlow(ProfileLayoutPlan()) }
    val emptyNotices = remember { MutableStateFlow<List<String>>(emptyList()) }
    val layoutLibrary by (layoutRepository?.library ?: emptyLibrary).collectAsState()
    val realLayoutPlan by (layoutRepository?.realPlan ?: emptyPlan).collectAsState()
    val pseudoLayoutPlan by (layoutRepository?.pseudoPlan ?: emptyPlan).collectAsState()
    val layoutNotices by (layoutRepository?.migrationNotices ?: emptyNotices).collectAsState()

    // v2.1.3: ニュース設定はレイアウトごとの詳細設定へ移行した。
    //   以前はここで共通設定（settings.news）をリポジトリへ反映していたが、
    //   レイアウト編集画面の下書きを反映する（LayoutEditorContent → onApplyNewsSettings）へ移した。

    var showAppPicker by remember { mutableStateOf(false) }
    var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var isLoadingApps by remember { mutableStateOf(false) }

    // v1.4.3: null なら設定トップ、カテゴリーが入っていればその詳細画面
    // v2.1.10: 疑似プレビューを横画面で開いたまま歯車ボタンで設定へ戻ると、画面の向きの切替で
    //   Activity が作り直されることがある。選択中のカテゴリーとレイアウト編集画面 ID が
    //   回転でリセットされて設定トップ（最初の画面）に戻らないよう rememberSaveable で保持する。
    var selectedCategory by rememberSaveable(
        stateSaver = Saver(
            save = { category -> category?.name },
            restore = { name -> SettingsCategory.entries.firstOrNull { it.name == name } }
        )
    ) { mutableStateOf<SettingsCategory?>(null) }
    // v2.1.4: レイアウト編集画面の ID をここで持ち、端末の戻る操作を
    //   「全画面プレビュー → ダイアログ → レイアウト編集 → レイアウト一覧 → 設定トップ」の順で1段ずつ戻す。
    var editingLayoutId by rememberSaveable { mutableStateOf<String?>(null) }
    // v2.1.12: レイアウト編集画面の未保存警告を共通化するための終了要求カウンター。
    //   端末の戻る・「設定」戻るピル・「← レイアウト一覧」のどれからでも、
    //   LayoutEditorContent 側が未保存の変更を確かめてから抜ける。
    var layoutEditorExitRequest by remember { mutableIntStateOf(0) }
    // v2.1.0: レイアウト編集画面等の「全画面でプレビュー」。設定画面の状態を保ったまま重ねて表示する。
    // v2.1.4: プレビューから直接編集できるよう対象（下書き／保存済み／組み込み）を区別して持つ。
    var fullPreviewTarget by remember { mutableStateOf<LayoutFullPreviewTarget?>(null) }
    // v2.4.5: 全画面プレビューは表示専用にした（以前の fullPreviewStartEdit は廃止）。
    //   プレビューを開いた直後にドラッグ配置編集モードへ入ることはなく、プレビュー内から
    //   レイアウトを変更することもない（編集はレイアウト一覧の「ドラッグ配置編集」から）。
    // v2.1.13: カードをタップして対応する設定を開くためのフォーカス要求（編集画面へ渡す）。
    var widgetSettingsFocus by remember { mutableStateOf<WidgetSettingsFocus?>(null) }

    // v2.1.9: 疑似スクリーンセーバーの歯車ボタンから戻ったとき、画面・デザイン（レイアウト管理）の
    //   そのレイアウトの編集画面を直接開く。editingLayoutId をセットするだけなので、既存の
    //   「編集画面 → レイアウト一覧 → 設定トップ」の戻るスタックがそのまま使える。
    LaunchedEffect(openLayoutEditorRequest, layoutLibrary) {
        val requested = openLayoutEditorRequest?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val resolved = layoutLibrary.find(requested) ?: return@LaunchedEffect
        selectedCategory = SettingsCategory.LAYOUT
        editingLayoutId = resolved.id
        onOpenLayoutEditorRequestConsumed()
    }

    // v2.5.5: 更新通知のタップで戻ったときは、どの画面を開いていても設定トップへ戻す
    //   （更新ダイアログは SettingsHomeScreen 側が開く）。
    LaunchedEffect(openUpdateDialogRequest) {
        if (openUpdateDialogRequest) {
            selectedCategory = null
            editingLayoutId = null
            fullPreviewTarget = null
        }
    }

    // v2.1.13: 疑似プレビュー側のカード設定シートから「レイアウト編集で詳細設定を開く」で戻ったとき。
    LaunchedEffect(openWidgetSettingsRequest, layoutLibrary) {
        val request = openWidgetSettingsRequest ?: return@LaunchedEffect
        val resolved = layoutLibrary.find(request.first) ?: return@LaunchedEffect
        selectedCategory = SettingsCategory.LAYOUT
        editingLayoutId = resolved.id
        widgetSettingsFocus = WidgetSettingsFocus(resolved.id, request.second)
        onOpenWidgetSettingsRequestConsumed()
    }

    // v2.1.13: 全画面プレビューのカード設定シートからレイアウト編集画面の詳細設定へ移動する。
    fun openWidgetSettingsInEditor(layoutId: String, widgetId: WidgetId) {
        val resolved = layoutLibrary.find(layoutId) ?: return
        selectedCategory = SettingsCategory.LAYOUT
        editingLayoutId = resolved.id
        widgetSettingsFocus = WidgetSettingsFocus(resolved.id, widgetId)
        fullPreviewTarget = null
    }

    val previewDefinition: LayoutDefinition? = when (val target = fullPreviewTarget) {
        null -> null
        is LayoutFullPreviewTarget.BuiltIn -> target.definition
        is LayoutFullPreviewTarget.Draft -> target.draftState.value
        is LayoutFullPreviewTarget.Saved -> layoutLibrary.findSaved(target.layoutId) ?: target.initial
    }

    // v2.4.2: 全画面プレビュー（レイアウト編集画面の「全画面でプレビュー」・レイアウト一覧の
    //   「プレビュー」）でも、ドラッグ配置編集と同じく、映しているレイアウトの
    //   「横向きを許可する」に従って回転できるよう、表示状態と許可を MainActivity へ知らせる。
    //   閉じて編集画面へ戻ると非表示（＝縦固定）を伝え、向きが縦へ戻る。
    val fullPreviewActive = fullPreviewTarget != null && previewDefinition != null
    val fullPreviewAllowLandscape = PreviewOrientationPolicy.fullPreviewAllowsLandscape(
        fullPreviewActive,
        previewDefinition
    )
    LaunchedEffect(fullPreviewActive, fullPreviewAllowLandscape) {
        onFullPreviewOrientationChange(fullPreviewActive, fullPreviewAllowLandscape)
    }

    fun openFullPreview(target: LayoutFullPreviewTarget) {
        val def = when (target) {
            is LayoutFullPreviewTarget.BuiltIn -> target.definition
            is LayoutFullPreviewTarget.Draft -> target.draftState.value
            is LayoutFullPreviewTarget.Saved -> layoutLibrary.findSaved(target.layoutId) ?: target.initial
        }
        // v2.4.5: プレビューは表示専用。以前は保存済みの Custom 自由配置レイアウトを全画面プレビューで
        //   開くと自動でドラッグ配置編集モードに入っていたが、プレビューからは配置編集にしない
        //   （依頼「プレビューから入ったら配置編集にはならないようにしてほしい」）。
        //   編集したいときはレイアウト一覧の「ドラッグ配置編集」から開く。
        LayoutEditEntryPolicy.fullPreviewStartsEditOnOpen(
            kind = def.kind,
            isUserPreset = def.isUserPreset,
            preset = def.config.preset,
            freePlacement = def.config.freePlacement
        )
        fullPreviewTarget = target
    }

    // ダイアログを開いたときに一度だけ取得する（起動を重くしない）
    LaunchedEffect(showAppPicker) {
        if (showAppPicker && installedApps.isEmpty()) {
            isLoadingApps = true
            installedApps = runCatching {
                withContext(Dispatchers.IO) { InstalledAppsLoader.load(context) }
            }.getOrDefault(emptyList())
            isLoadingApps = false
        }
    }

    if (showAppPicker) {
        NotificationAppPickerDialog(
            selectedPackages = settings.notificationSelectedPackages,
            installedApps = installedApps,
            isLoading = isLoadingApps,
            onToggle = { packageName ->
                onUpdate { current ->
                    val selected = current.notificationSelectedPackages
                    current.copy(
                        notificationSelectedPackages = if (selected.contains(packageName)) {
                            selected - packageName
                        } else {
                            selected + packageName
                        }
                    )
                }
            },
            onDismiss = { showAppPicker = false }
        )
    }

    // カテゴリー詳細を開いている間は、端末の戻るボタン／ジェスチャーで設定トップへ戻す。
    // v1.6.7: Android 14 以降の予測型戻る（端からスワイプ）に合わせて、指の進み具合で
    //   詳細画面を少し縮小・角丸・右へのずれで追従させ、離したときにトップへ戻す。
    //   キャンセルしたときはバネで元の位置へ戻す。
    val backProgress = remember { Animatable(0f) }
    var backCancelTick by remember { mutableIntStateOf(0) }
    // v2.1.4: 戻る操作の優先順位を1か所で決める。
    //   1) 全画面プレビュー表示中（MainActivity 側の重なりを含む）→ 設定画面側では何もしない
    //   2) レイアウト編集画面（editingLayoutId != null）→ レイアウト一覧へ
    //   3) カテゴリー画面（selectedCategory != null）→ 設定トップへ
    //   ダイアログ（AlertDialog）は別ウィンドウが先に戻る操作を受け取り、そのまま閉じる。
    val previewOverlayOpen = previewOverlayActive || fullPreviewTarget != null
    val categoryBackEnabled = !previewOverlayOpen && editingLayoutId == null && selectedCategory != null
    PredictiveBackHandler(enabled = categoryBackEnabled) { progress ->
        var committed = false
        try {
            progress.collect { event ->
                backProgress.snapTo(BackGestureMotion.progress(event.progress))
            }
            committed = true
        } finally {
            // キャンセルされたときは、コンポジション側のバネで戻す。
            if (!committed) backCancelTick++
        }
        if (committed) {
            haptics.click()
            backProgress.snapTo(0f)
            selectedCategory = null
            editingLayoutId = null
        }
    }
    val editingBackEnabled = !previewOverlayOpen &&
        selectedCategory == SettingsCategory.LAYOUT &&
        editingLayoutId != null
    BackHandler(enabled = editingBackEnabled) {
        haptics.click()
        // v2.1.12: 未保存の変更があれば確認ダイアログを出すため、直接閉じずに編集画面へ終了を依頼する。
        layoutEditorExitRequest++
    }
    LaunchedEffect(backCancelTick) {
        if (backCancelTick > 0) {
            backProgress.animateTo(0f, BackGestureMotion.settleSpec())
        }
    }
    // transitionSpec は @Composable ではないので、モーションスペックはここで受け取っておく
    val motionScheme = MaterialTheme.motionScheme

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.TopCenter
    ) {
        AnimatedContent(
            targetState = selectedCategory,
            transitionSpec = {
                // アプリ共通のアニメ速度0.75倍を、M3E のモーションスペック経由でそのまま使う
                val spatial = motionScheme.defaultSpatialSpec<IntOffset>()
                val fade = motionScheme.defaultEffectsSpec<Float>()
                // 詳細を開くときは右から、トップへ戻るときは左から入る
                val openingDetail = targetState != null
                val enter = fadeIn(animationSpec = fade) + slideInHorizontally(animationSpec = spatial) { width ->
                    if (openingDetail) width / 6 else -width / 6
                }
                val exit = fadeOut(animationSpec = fade) + slideOutHorizontally(animationSpec = spatial) { width ->
                    if (openingDetail) -width / 6 else width / 6
                }
                enter togetherWith exit
            },
            modifier = Modifier
                .fillMaxSize()
                // v1.6.7: 予測型戻るの指の進み具合に合わせて、詳細画面を控えめに縮小・右へずらす。
                //   値は描画フェーズ（graphicsLayer）で読むので、スワイプ中に再コンポーズしない。
                .graphicsLayer {
                    val p = backProgress.value
                    val s = BackGestureMotion.scale(p)
                    scaleX = s
                    scaleY = s
                    translationX = BackGestureMotion.shiftDp(p) * density
                    alpha = BackGestureMotion.alpha(p)
                    val corner = BackGestureMotion.cornerRadiusDp(p)
                    if (corner > 0f) {
                        shape = RoundedCornerShape(corner.dp)
                        clip = true
                    }
                },
            contentAlignment = Alignment.TopCenter,
            label = "settings-category"
        ) { category ->
            if (category == null) {
                SettingsHomeScreen(
                    settings = settings,
                    hasNotificationAccess = hasNotificationAccess,
                    layoutLibrary = layoutLibrary,
                    realLayoutPlan = realLayoutPlan,
                    pseudoLayoutPlan = pseudoLayoutPlan,
                    onStartPreview = onStartPreview,
                    onOpenDreamSettings = onOpenDreamSettings,
                    onOpenNotificationAccessSettings = onOpenNotificationAccessSettings,
                    onSelectCategory = { selected ->
                        haptics.click()
                        editingLayoutId = null
                        selectedCategory = selected
                    },
                    openUpdateDialogRequest = openUpdateDialogRequest,
                    onOpenUpdateDialogRequestConsumed = onOpenUpdateDialogRequestConsumed
                )
            } else {
                SettingsCategoryScreen(
                    category = category,
                    settings = settings,
                    hasNotificationAccess = hasNotificationAccess,
                    onUpdate = onUpdate,
                    onOpenNotificationAccessSettings = onOpenNotificationAccessSettings,
                    onOpenDreamSettings = onOpenDreamSettings,
                    newsState = newsState,
                    onRefreshNews = onRefreshNews,
                    layoutRepository = layoutRepository,
                    layoutLibrary = layoutLibrary,
                    realLayoutPlan = realLayoutPlan,
                    pseudoLayoutPlan = pseudoLayoutPlan,
                    layoutNotices = layoutNotices,
                    layoutPreviewContent = layoutPreviewContent,
                    editingLayoutId = editingLayoutId,
                    onEditingLayoutIdChange = { editingLayoutId = it },
                    layoutEditorExitRequest = layoutEditorExitRequest,
                    widgetSettingsFocus = widgetSettingsFocus,
                    onWidgetSettingsFocusConsumed = { widgetSettingsFocus = null },
                    onOpenFullPreview = { target -> openFullPreview(target) },
                    onOpenDragEditPreview = onOpenDragEditPreview,
                    onApplyNewsSettings = onApplyNewsSettings,
                    onNavigateCategory = { target ->
                        haptics.click()
                        editingLayoutId = null
                        selectedCategory = target
                    },
                    onBack = {
                        haptics.click()
                        if (editingLayoutId != null) {
                            // v2.1.12: 編集画面の「設定」戻るピルも未保存警告を通す。
                            layoutEditorExitRequest++
                        } else {
                            selectedCategory = null
                        }
                    }
                )
            }
        }
        val previewTarget = fullPreviewTarget
        val previewDef = previewDefinition
        if (previewTarget != null && previewDef != null) {
            // v2.1.12: 全画面プレビュー（編集モード中含む）からの×・戻る・歯車はここで閉じる。
            //   - 編集画面から開いた Draft プレビュー: 編集結果は LayoutLibraryCategory の
            //     下書き（draftState）に入っているので、閉じても失われず編集画面に戻る。
            //     未保存のまま編集画面を抜けるときに未保存警告が出る。
            //   - 保存済みレイアウトのプレビュー: 変更は applyLayoutEdit で即時保存されるため、
            //     未保存の変更は無い。
            //   二重に警告を出さないよう、プレビュー側では確認ダイアログを出さない。
            BackHandler {
                haptics.click()
                fullPreviewTarget = null
            }
            // v2.4.5: 全画面プレビュー（編集画面の「全画面でプレビュー」・レイアウト一覧の「プレビュー」）は
            //   表示専用。onUpdateLayout / onAddLayoutWidget / startLayoutEdit を渡さないので、
            //   配置変更や編集モードへの切り替えは起きない（ScreensaverScreen 側でも
            //   allowDragEditEntry = false で編集不可にしている）。
            // v2.5.10: ただしプレビュー画面の鉛筆ボタン（「配置を編集」）をタップしたときだけ、
            //   その場でドラッグ配置編集モードに入れるよう保存先を配線する（開いた直後は従来どおり閲覧のみ・
            //   自動では編集モードに入らない）。
            //   - Saved（レイアウト一覧の「プレビュー」）: 共通レイアウトライブラリのそのレイアウトIDへ即時保存
            //   - Draft（編集画面の「全画面でプレビュー」）: 編集画面の下書き（同じレイアウトID）へ反映
            //   - BuiltIn（組み込みプリセット・マイプリセット = 読み取り専用）: 保存先なしなので鉛筆は出ない
            val previewEditProfiles = (
                if (syncBoth) SettingsSync.BOTH else listOf(profile)
            ).plus(SettingsProfile.PSEUDO_SCREENSAVER).distinct()
            val previewConfig = when (previewTarget) {
                is LayoutFullPreviewTarget.BuiltIn -> LayoutPreviewConfig(
                    showControlsOnStart = true
                )
                is LayoutFullPreviewTarget.Draft -> LayoutPreviewConfig(
                    showControlsOnStart = true,
                    onUpdateLayout = { _, transform ->
                        applyLayoutPreviewConfigEdit(previewTarget.draftState, transform)
                    },
                    onAddLayoutWidget = { _, id, landscape ->
                        applyLayoutPreviewAddWidget(previewTarget.draftState, id, landscape)
                    }
                )
                is LayoutFullPreviewTarget.Saved -> LayoutPreviewConfig(
                    showControlsOnStart = true,
                    onUpdateLayout = { layoutId, transform ->
                        val resultId = layoutRepository?.applyLayoutEdit(
                            layoutId = layoutId,
                            profiles = previewEditProfiles,
                            transform = transform
                        )
                        if (resultId == null) {
                            Toast.makeText(
                                context,
                                "レイアウトを保存できませんでした（端末の空き容量を確認してください）",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    onAddLayoutWidget = { layoutId, id, landscape ->
                        val resultId = layoutRepository?.addLayoutWidget(
                            layoutId = layoutId,
                            profiles = previewEditProfiles,
                            id = id,
                            landscape = landscape
                        )
                        if (resultId == null) {
                            Toast.makeText(
                                context,
                                "パーツを追加できませんでした（端末の空き容量を確認してください）",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                if (layoutPreviewContent != null) {
                    layoutPreviewContent.invoke(previewDef, previewConfig) {
                        fullPreviewTarget = null
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("プレビューはこの環境では利用できません。", color = Color.White)
                        Spacer(modifier = Modifier.height(12.dp))
                        FilledTonalButton(onClick = {
                            fullPreviewTarget = null
                        },
    shapes = ButtonDefaults.shapes()
) { Text("戻る") }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- 設定トップ

@Composable
internal fun SettingsHomeScreen(
    settings: AppSettings,
    hasNotificationAccess: Boolean,
    layoutLibrary: LayoutLibrary,
    realLayoutPlan: ProfileLayoutPlan,
    pseudoLayoutPlan: ProfileLayoutPlan,
    onStartPreview: () -> Unit,
    onOpenDreamSettings: () -> Unit,
    onOpenNotificationAccessSettings: () -> Unit,
    onSelectCategory: (SettingsCategory) -> Unit,
    openUpdateDialogRequest: Boolean = false,
    onOpenUpdateDialogRequestConsumed: () -> Unit = {}
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()
    val appContext = LocalContext.current
    // v2.5.2: アプリ内アップデート確認。設定トップを開いたときに軽量に1回（6時間キャッシュ）、
    //   「更新を確認」からはキャッシュを無視して確認する。
    val updateState by UpdateRepository.state.collectAsState()
    var showUpdateDialog by rememberSaveable { mutableStateOf(false) }
    // v1.0.0: お問い合わせは、診断情報をコピーして開くか選んでから外部ブラウザを開く。
    var showContactDialog by rememberSaveable { mutableStateOf(false) }
    var manualCheckPending by remember { mutableStateOf(false) }
    // v2.5.5: 更新の通知（バックグラウンドチェックで更新が見つかったら Android 通知）。
    var notifyEnabled by remember { mutableStateOf(UpdateNotification.isEnabled(appContext)) }
    var notifyPermission by remember { mutableStateOf(UpdateNotification.hasPermission(appContext)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notifyPermission = UpdateNotification.hasPermission(appContext)
                notifyEnabled = UpdateNotification.isEnabled(appContext)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifyPermission = UpdateNotification.hasPermission(appContext)
        if (granted) updateState.available?.let { UpdateNotification.notifyIfNew(appContext, it) }
    }
    fun onToggleUpdateNotify() {
        haptics.click()
        // v2.5.9: 「ON なのに通知が許可されていない」状態でタップしたら、OFF に落とさず
        //   許可を求める（既定 ON のため、以前は最初のタップで OFF になってしまっていた）。
        if (notifyEnabled && !UpdateNotification.hasRuntimePermission(appContext)) {
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            return
        }
        if (notifyEnabled) {
            UpdateNotification.setEnabled(appContext, false)
            notifyEnabled = false
            return
        }
        UpdateNotification.setEnabled(appContext, true)
        notifyEnabled = true
        if (!UpdateNotification.hasRuntimePermission(appContext)) {
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        } else {
            updateState.available?.let { UpdateNotification.notifyIfNew(appContext, it) }
        }
    }
    LaunchedEffect(Unit) {
        UpdateRepository.onSettingsShown(appContext)
    }
    // v2.5.5: 更新通知のタップから開いたとき。更新がまだ手元になければその場で確認する。
    LaunchedEffect(openUpdateDialogRequest) {
        if (!openUpdateDialogRequest) return@LaunchedEffect
        if (UpdateRepository.state.value.available != null) {
            showUpdateDialog = true
        } else {
            manualCheckPending = true
            UpdateRepository.checkNow(appContext)
        }
        onOpenUpdateDialogRequestConsumed()
    }
    LaunchedEffect(updateState.checking, updateState.lastCheckedAtMs, updateState.lastResult) {
        if (manualCheckPending && !updateState.checking) {
            manualCheckPending = false
            if (updateState.lastResult == UpdateCheckResult.UPDATE_AVAILABLE && updateState.available != null) {
                showUpdateDialog = true
            }
        }
    }
    LaunchedEffect(updateState.available) {
        if (updateState.available == null) showUpdateDialog = false
    }
    val atMusicVersion by com.umeonigiri.chargescreensaver.data.AtMusicRepository.version.collectAsState()
    val atMusicSummary = remember(atMusicVersion) {
        runCatching {
            com.umeonigiri.chargescreensaver.data.AtMusicRepository.categorySummary(appContext)
        }.getOrNull()
    }
    val fallbackDefaultName = layoutLibrary.find(LayoutLibrary.DEFAULT_LAYOUT_ID)?.name ?: "Dashboard"
    val realDefaultName = layoutLibrary.find(realLayoutPlan.defaultLayoutId)?.name ?: fallbackDefaultName
    val pseudoDefaultName = layoutLibrary.find(pseudoLayoutPlan.defaultLayoutId)?.name ?: fallbackDefaultName
    val layoutSummary = "保存済み ${layoutLibrary.savedLayouts.size}件"
    val scheduleSummary = "本番 ${realLayoutPlan.bands.size}件 · 疑似 ${pseudoLayoutPlan.bands.size}件"

    Column(
        modifier = Modifier
            .fillMaxHeight()
            // v2.3.16: 最大幅（CcLayout.MaxContentWidth）をトークンにし、広幅の画面では中央に寄せる
            //   （Ant Design / M3 のアダプティブ思考。狭幅 360dp では従来どおりいっぱいに使う）。
            .wrapContentWidth(Alignment.CenterHorizontally)
            .widthIn(max = CcLayout.MaxContentWidth)
            .fillMaxWidth()
            .systemBarsPadding()
            // v2.5.0: サポート（お問い合わせ）を追加したので、小さい画面・大きい文字サイズでも
            //   下端が切れないように縦スクロールを入れた（中身が収まるときはスクロールしない）。
            .verticalScroll(rememberScrollState())
            .padding(horizontal = CcSpace.ScreenHorizontal, vertical = CcSpace.M)
    ) {
        // M3E ヘッダー
        SettingsHeader()

        // v2.5.2: アップデートがあるときだけ、設定トップ上部にコンパクトな更新カードを出す。
        val availableUpdate = updateState.available
        if (availableUpdate != null) {
            Spacer(modifier = Modifier.height(CcSpace.SectionGap))
            UpdateBannerCard(
                info = availableUpdate,
                onClick = {
                    haptics.click()
                    showUpdateDialog = true
                }
            )
        }

        Spacer(modifier = Modifier.height(CcSpace.SectionGap))

        // v2.1.0: 最上部に「疑似スクリーンセーバーを起動」を目立つボタンとして配置（既存機能は維持）
        Button(
            onClick = {
                haptics.click()
                onStartPreview()
            },
            shapes = ButtonDefaults.shapes(),
            colors = ButtonDefaults.buttonColors(
                containerColor = colorScheme.primary,
                contentColor = colorScheme.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                // v2.3.16: 54 → 56（48dp + 8dp）。4dp グリッドに揃える。
                .height(56.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(CcSpace.XXL)
            )
            Spacer(modifier = Modifier.width(CcSpace.S))
            Text(
                text = "疑似スクリーンセーバーを起動",
                fontWeight = FontWeight.Bold,
                fontSize = CcType.SectionTitle.sp
            )
        }

        Spacer(modifier = Modifier.height(CcSpace.SectionGap))

        // 1) 画面設定（レイアウト / 時間帯切り替え）
        SettingsGroupCard(title = "画面設定") {
            SettingsCategoryRow(
                category = SettingsCategory.LAYOUT,
                summary = layoutSummary,
                onClick = { onSelectCategory(SettingsCategory.LAYOUT) }
            )
            SettingsGroupDivider()
            SettingsCategoryRow(
                category = SettingsCategory.SCHEDULE,
                summary = scheduleSummary,
                onClick = { onSelectCategory(SettingsCategory.SCHEDULE) }
            )
        }

        Spacer(modifier = Modifier.height(CcSpace.S))

        // 2) 振動  3) 診断  4) at Music（この順番）
        SettingsGroupCard(title = "基本設定") {
            SettingsCategoryRow(
                category = SettingsCategory.SYSTEM,
                summary = SettingsCategory.SYSTEM.summary(settings, hasNotificationAccess, atMusicSummary),
                onClick = { onSelectCategory(SettingsCategory.SYSTEM) }
            )
            SettingsGroupDivider()
            SettingsCategoryRow(
                category = SettingsCategory.DIAGNOSTICS,
                summary = if (!hasNotificationAccess) "通知アクセス未許可" else "",
                onClick = { onSelectCategory(SettingsCategory.DIAGNOSTICS) }
            )
            SettingsGroupDivider()
            SettingsCategoryRow(
                category = SettingsCategory.AT_MUSIC,
                summary = SettingsCategory.AT_MUSIC.summary(settings, hasNotificationAccess, atMusicSummary),
                onClick = { onSelectCategory(SettingsCategory.AT_MUSIC) }
            )
        }

        Spacer(modifier = Modifier.height(CcSpace.S))

        // v2.5.0: サポート（お問い合わせ・不具合報告）— 端末・OS とアプリバージョンを自動入力してフォームを開く
        // v2.5.2: 「更新を確認」を追加（現在バージョンと直近の確認結果を併記）
        SettingsGroupCard(title = "サポート") {
            SupportContactRow(
                title = "お問い合わせ・不具合報告",
                summary = "Googleフォームを開く",
                onClick = {
                    haptics.click()
                    showContactDialog = true
                }
            )
            SettingsGroupDivider()
            UpdateCheckRow(
                currentVersion = BuildConfig.VERSION_NAME,
                updateState = updateState,
                onClick = {
                    haptics.click()
                    manualCheckPending = true
                    UpdateRepository.checkNow(appContext)
                }
            )
            SettingsGroupDivider()
            UpdateNotifyRow(
                enabled = notifyEnabled,
                permissionGranted = notifyPermission,
                onToggle = { onToggleUpdateNotify() }
            )
        }

        Spacer(modifier = Modifier.height(CcSpace.SectionGap))

        // v2.1.1: トップの「その他の設定」カードは削除した（依頼：「最初の設定画面からはその他の設定を消して」）。
        //   共通設定（音楽プレーヤー・歌詞・ニュース・通知・時計・画面・自動化・充電）は
        //   レイアウト編集画面の各カテゴリーから開ける導線を残している。

        // 端末の設定へのショートカット
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(CcSpace.S)
        ) {
            FilledTonalButton(
                onClick = {
                    haptics.click()
                    onOpenDreamSettings()
                },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .weight(1f)
                    .height(CcTouch.CompactMin)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = null,
                    modifier = Modifier.size(CcSpace.XL)
                )
                Spacer(modifier = Modifier.width(CcSpace.XS))
                Text("セーバー設定", fontSize = CcType.Body.sp, maxLines = 1)
            }

            FilledTonalButton(
                onClick = {
                    haptics.click()
                    onOpenNotificationAccessSettings()
                },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .weight(1f)
                    .height(CcTouch.CompactMin)
            ) {
                Icon(
                    imageVector = AppIcons.MusicNote,
                    contentDescription = null,
                    modifier = Modifier.size(CcSpace.XL)
                )
                Spacer(modifier = Modifier.width(CcSpace.XS))
                Text(
                    text = if (hasNotificationAccess) "音楽連携: ON" else "音楽連携を許可",
                    fontSize = CcType.Body.sp,
                    maxLines = 1
                )
            }
        }

        Spacer(modifier = Modifier.height(CcSpace.S))
        Text(
            text = "使うには：セーバー設定で ChargeClock を選び、起動タイミングを「充電中」に",
            color = colorScheme.onSurfaceVariant,
            fontSize = CcType.Caption.sp,
            lineHeight = 15.sp,
            modifier = Modifier.padding(horizontal = CcSpace.S)
        )
        Spacer(modifier = Modifier.height(CcSpace.S))
    }

    // v2.5.2: 更新の詳細ダイアログ（単一の AlertDialog）。
    // v2.5.5: いまの版より新しいときだけ出す（アプリ更新直後に古いキャッシュのダイアログが残らない）。
    val dialogInfo = updateState.available?.takeIf {
        isUpdateAvailable(BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE, it)
    }
    if (showUpdateDialog && dialogInfo != null) {
        UpdateDialog(
            info = dialogInfo,
            currentVersion = BuildConfig.VERSION_NAME,
            onDismiss = { showUpdateDialog = false }
        )
    }

    // v1.0.0: お問い合わせ（診断内容をコピーして開く／コピーせずに開く）の確認ダイアログ。
    if (showContactDialog) {
        SupportContactDialog(onDismiss = { showContactDialog = false })
    }
}

@Composable
internal fun SettingsHeader() {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(horizontal = CcSpace.XS)
    ) {
        Surface(
            color = colorScheme.primaryContainer,
            // v2.3.16: 角丸 14 → 12（CcRadius.Small）、大きさ 42 → 44（タップ領域と揃える）。
            shape = RoundedCornerShape(CcRadius.Small),
            modifier = Modifier.size(CcTouch.CompactMin)
        ) {
            Icon(
                imageVector = AppIcons.Bolt,
                contentDescription = null,
                tint = colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(10.dp)
            )
        }
        Spacer(modifier = Modifier.width(CcSpace.M))
        Column {
            Text(
                text = "ChargeClock",
                color = colorScheme.onBackground,
                fontSize = CcType.PageTitle.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}


/** 設定トップの1行。アイコン・カテゴリー名・現在の状態サマリー・右向き矢印。 */
@Composable
internal fun SettingsCategoryRow(
    category: SettingsCategory,
    summary: String,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // v2.3.16: 角丸 18 → 20（CcRadius.Medium）、上下余白 7 → 8（4dp グリッド）。
            .clip(RoundedCornerShape(CcRadius.Medium))
            .clickable(onClick = onClick)
            .padding(horizontal = CcSpace.XS, vertical = CcSpace.RowVertical),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = colorScheme.primaryContainer,
            shape = CircleShape,
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = categoryIcon(category),
                    contentDescription = null,
                    tint = colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(CcSpace.XL)
                )
            }
        }
        Spacer(modifier = Modifier.width(CcSpace.M))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = category.title,
                color = colorScheme.onSurface,
                fontSize = CcType.RowTitle.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (summary.isNotBlank()) {
                Text(
                    text = summary,
                    color = colorScheme.onSurfaceVariant,
                    fontSize = CcType.Caption.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            imageVector = AppIcons.ChevronRight,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariant,
            modifier = Modifier.size(CcSpace.XL)
        )
    }
}

/**
 * v2.5.0: 設定トップの「サポート → お問い合わせ・不具合報告」の1行。
 * タップすると端末・OS とアプリバージョンを事前入力した Google フォームを開く。
 */
@Composable
internal fun SupportContactRow(
    title: String,
    summary: String,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(CcRadius.Medium))
            .clickable(onClick = onClick)
            .padding(horizontal = CcSpace.XS, vertical = CcSpace.RowVertical),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = colorScheme.primaryContainer,
            shape = CircleShape,
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Email,
                    contentDescription = null,
                    tint = colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(CcSpace.XL)
                )
            }
        }
        Spacer(modifier = Modifier.width(CcSpace.M))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = colorScheme.onSurface,
                fontSize = CcType.RowTitle.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (summary.isNotBlank()) {
                Text(
                    text = summary,
                    color = colorScheme.onSurfaceVariant,
                    fontSize = CcType.Caption.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            imageVector = AppIcons.ChevronRight,
            contentDescription = null,
            tint = colorScheme.onSurfaceVariant,
            modifier = Modifier.size(CcSpace.XL)
        )
    }
}

/**
 * v2.5.0: お問い合わせフォームを外部ブラウザ（ACTION_VIEW）で開く。
 * ブラウザが無い・起動できないときは URL をクリップボードへコピーして Toast で知らせる。
 */
internal fun openSupportContactForm(context: Context): Boolean {
    val url = SupportLinks.currentContactUrl()
    return try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            // Activity 以外の文脈からも開けるように NEW_TASK を付ける。
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        true
    } catch (_: ActivityNotFoundException) {
        copySupportUrlToClipboard(context, url)
        false
    } catch (_: Throwable) {
        copySupportUrlToClipboard(context, url)
        false
    }
}

private fun copySupportUrlToClipboard(context: Context, url: String) {
    runCatching {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("ChargeClock お問い合わせURL", url))
        Toast.makeText(
            context.applicationContext ?: context,
            "ブラウザを開けませんでした。URLをコピーしました",
            Toast.LENGTH_LONG
        ).show()
    }
}

internal fun categoryIcon(category: SettingsCategory): ImageVector = when (category) {
    SettingsCategory.LAYOUT -> AppIcons.Palette
    SettingsCategory.SCHEDULE -> AppIcons.Schedule
    SettingsCategory.SCREEN -> AppIcons.Brightness
    SettingsCategory.CLOCK -> AppIcons.Schedule
    SettingsCategory.MUSIC -> AppIcons.MusicNote
    SettingsCategory.LYRICS -> AppIcons.Subtitles
    SettingsCategory.NEWS -> AppIcons.Newspaper
    SettingsCategory.NOTIFICATIONS -> Icons.Rounded.Notifications
    SettingsCategory.CHARGING -> AppIcons.Bolt
    SettingsCategory.AUTOMATION -> AppIcons.Brightness
    SettingsCategory.SYSTEM -> AppIcons.Tune
    SettingsCategory.DIAGNOSTICS -> AppIcons.Tune
    SettingsCategory.AT_MUSIC -> AppIcons.Headphones
}

// ------------------------------------------------------------ カテゴリー詳細

