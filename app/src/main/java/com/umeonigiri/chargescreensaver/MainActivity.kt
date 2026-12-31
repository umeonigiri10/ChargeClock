package com.umeonigiri.chargescreensaver

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.BatteryMonitor
import com.umeonigiri.chargescreensaver.data.BrightnessPolicy
import com.umeonigiri.chargescreensaver.data.LayoutConfig
import com.umeonigiri.chargescreensaver.data.LayoutDefinition
import com.umeonigiri.chargescreensaver.data.LayoutRepository
import com.umeonigiri.chargescreensaver.data.LayoutResolver
import com.umeonigiri.chargescreensaver.data.SettingsProfile
import com.umeonigiri.chargescreensaver.data.SettingsRepository
import com.umeonigiri.chargescreensaver.data.SettingsSync
import com.umeonigiri.chargescreensaver.data.TrackTiming
import com.umeonigiri.chargescreensaver.data.TrackTimingStore
import com.umeonigiri.chargescreensaver.data.UpdateCheckScheduler
import com.umeonigiri.chargescreensaver.data.UpdateNotification
import com.umeonigiri.chargescreensaver.data.UpdateNotificationPolicy
import com.umeonigiri.chargescreensaver.data.UpdateRepository
import com.umeonigiri.chargescreensaver.data.WidgetId
import com.umeonigiri.chargescreensaver.data.withActiveLayoutAppearance
import com.umeonigiri.chargescreensaver.data.withLibraryFetchDecision
import com.umeonigiri.chargescreensaver.data.withLayoutVisibility
import com.umeonigiri.chargescreensaver.notifications.IncomingNotification
import com.umeonigiri.chargescreensaver.notifications.InstalledAppsLoader
import com.umeonigiri.chargescreensaver.notifications.MessageNotificationCenter
import com.umeonigiri.chargescreensaver.notifications.MessageNotificationFormatter
import com.umeonigiri.chargescreensaver.notifications.MessageNotificationFilter
import com.umeonigiri.chargescreensaver.notifications.NotificationProfileRules
import com.umeonigiri.chargescreensaver.notifications.SenderIconLoader
import com.umeonigiri.chargescreensaver.news.NewsLinkOpener
import com.umeonigiri.chargescreensaver.news.NewsRepository
import com.umeonigiri.chargescreensaver.service.MediaSessionHolder
import com.umeonigiri.chargescreensaver.service.NotificationLauncher
import com.umeonigiri.chargescreensaver.service.WindowBrightnessController
import com.umeonigiri.chargescreensaver.ui.BackGestureMotion
import com.umeonigiri.chargescreensaver.ui.ChargeClockTheme
import com.umeonigiri.chargescreensaver.ui.LayoutPreviewConfig
import com.umeonigiri.chargescreensaver.ui.PreviewOrientationPolicy
import com.umeonigiri.chargescreensaver.ui.PreviewSampleMediaPolicy
import com.umeonigiri.chargescreensaver.ui.ScreensaverScreen
import com.umeonigiri.chargescreensaver.ui.SettingsScreen
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.Calendar

class MainActivity : ComponentActivity() {

    private lateinit var settingsRepository: SettingsRepository

    /** v2.1.0: 共通レイアウトライブラリと本番／疑似の時間帯プラン（既存の AppSettings とは別保存）。 */
    private lateinit var layoutRepository: LayoutRepository

    /** v1.6.11: 曲ごとの歌詞タイミング調整。 */
    private lateinit var trackTimingStore: TrackTimingStore
    private lateinit var batteryMonitor: BatteryMonitor

    /**
     * v1.9.24: 画面輝度の適用（手動・照度センサー連動の自動）。
     * プレビュー中だけ動かし、設定画面へ戻ったら OS の明るさに戻す。
     */
    private lateinit var brightnessController: WindowBrightnessController

    /** v2.0.0: RSS ニュースの取得・キャッシュ（プレビューと設定画面で共有）。 */
    private lateinit var newsRepository: NewsRepository

    /** v1.4.9: 画面が表にあるか。バックグラウンドではオーディオビジュアライザーの音声解析を止める。 */
    private val screenResumed = MutableStateFlow(true)

    /** v2.5.5: 更新通知のタップで起動・再開された回数（MainActivity から設定トップの更新ダイアログへ渡す）。 */
    private val openUpdateRequests = MutableStateFlow(0)

    private fun handleUpdateNotificationIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(UpdateNotificationPolicy.EXTRA_OPEN_UPDATE, false) != true) return
        intent.removeExtra(UpdateNotificationPolicy.EXTRA_OPEN_UPDATE)
        openUpdateRequests.value += 1
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleUpdateNotificationIntent(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // v2.5.4: 設定画面はダーク配色なので、ステータスバー・ナビゲーションバーは端末の
        //   ライト／ダーク設定に関係なく白アイコン固定（SystemBarStyle.dark）にする。
        //   既定の auto は端末がライトモードだと黒アイコンになり、黒背景に溶けて見えなくなっていた。
        //   描画中のテーマとの同期は ChargeClockTheme 側の SideEffect でも行う。
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.argb(0x80, 0x1b, 0x1b, 0x1b))
        )

        settingsRepository = SettingsRepository(this)
        layoutRepository = LayoutRepository(this)
        trackTimingStore = TrackTimingStore(this)
        batteryMonitor = BatteryMonitor(this)
        MediaSessionHolder.init(this)
        brightnessController = WindowBrightnessController { window }
        newsRepository = NewsRepository(this)
        // v2.5.6: 12時間おきのバックグラウンド更新チェック（JobScheduler）を登録し、
        //   更新通知のタップで起動されたときはダイアログ要求を積む。
        //   （v2.5.5 の WorkManager は R8 で Room 生成クラスのコンストラクタが消えて起動クラッシュしたため JobScheduler に置換。
        //   UpdateCheckScheduler.schedule は内部で runCatching し、失敗しても起動を止めない。）
        UpdateCheckScheduler.schedule(this, UpdateCheckScheduler.TRIGGER_APP_START)
        handleUpdateNotificationIntent(intent)

        setContent {
            // v2.5.11: 更新の通知は既定 ON だが、Android 13+ の POST_NOTIFICATIONS を
            //   一度も求めていなかった（設定のスイッチを触らない限り未許可のまま、バックグラウンドの
            //   通知が静かにスキップされていた）。アプリを開いたときに未許可なら許可を求める。
            val updateNotifyPermissionLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { }
            LaunchedEffect(Unit) {
                if (UpdateNotification.isEnabled(this@MainActivity) &&
                    !UpdateNotification.hasRuntimePermission(this@MainActivity)
                ) {
                    runCatching {
                        updateNotifyPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
            }
            // v2.5.5: 更新通知のタップで開いたときは、プレビューを閉じて設定トップの更新ダイアログへ進める。
            val openUpdateRequest by openUpdateRequests.collectAsState()
            // v1.4.8: 本番（DreamService）と疑似（プレビュー）で設定を分けて持つ
            val pseudoSettings by settingsRepository.pseudoSettings.collectAsState()
            // v2.1.0: 共通レイアウトライブラリと本番／疑似の時間帯プラン
            val layoutLibrary by layoutRepository.library.collectAsState()
            val realLayoutPlan by layoutRepository.realPlan.collectAsState()
            val pseudoLayoutPlan by layoutRepository.pseudoPlan.collectAsState()
            // v1.4.9: 画面がバックグラウンドへ行ったら音声解析を止める
            val screenVisible by screenResumed.collectAsState()
            // v2.0.0: RSS ニュースの状態
            val news by newsRepository.state.collectAsState()
            val battery by batteryMonitor.state.collectAsState()
            val media by MediaSessionHolder.state.collectAsState()
            val notifications by MessageNotificationCenter.cards.collectAsState()
            val heldNotifications by MessageNotificationCenter.heldCards.collectAsState()
            // v1.9.1: 横向きで画面が回り直しても（Activity の作り直し）、プレビューのままでいる。
            //   依頼：「プレビューだと（横向きにすると）すぐに設定画面に戻ってしまう」。
            //   v1.9.0 までは `remember` だったため、回転のたびに false（設定画面）へ戻っていた。
            var isPreviewMode by rememberSaveable { mutableStateOf(false) }
            // v2.0.1: 設定画面の「プレビューでドラッグ配置を編集」から、配置編集モードでプレビューを開く要求
            var startLayoutEdit by rememberSaveable { mutableStateOf(false) }
            // v2.1.0: 保存済みレイアウトを指定してドラッグ配置編集プレビューを開くときの対象 ID
            var dragEditLayoutId by rememberSaveable { mutableStateOf<String?>(null) }
            // v2.4.5: レイアウト一覧の「ドラッグ配置編集」など、編集専用の入口から開いたセッションか。
            //   設定の「プレビュー」ボタンから開いたときは false のままで、表示専用のプレビューになる
            //   （依頼「プレビューから入ったら配置編集にはならないようにしてほしい」）。
            var dragEditSession by rememberSaveable { mutableStateOf(false) }
            // v2.1.9: 疑似プレビューの歯車ボタンで設定へ戻るとき、いま表示していたアクティブな
            //   レイアウトの編集画面を直接開く要求（レイアウト ID）。SettingsScreen 側で処理後にクリアする。
            // v2.1.10: 横画面プレビューから設定へ戻ると設定画面を縦向きへ戻すため Activity が
            //   作り直される。その再生成をまたいでも要求が消えないよう rememberSaveable で保持する。
            var pendingLayoutEditorRequest by rememberSaveable { mutableStateOf<String?>(null) }
            // v2.1.13: プレビューのカード設定シートから「レイアウト編集で詳細設定を開く」を要求した
            //   ウィジェット名。pendingLayoutEditorRequest と一緒に使う。
            var pendingWidgetSettingsWidget by rememberSaveable { mutableStateOf<String?>(null) }
            // v2.4.2: レイアウト編集画面・レイアウト一覧から開く全画面プレビュー（SettingsScreen 側の
            //   オーバーレイ）も向きの制御に含める。表示中かどうかと、映しているレイアウトの
            //   「横向きを許可する」を SettingsScreen が知らせる。
            var fullPreviewActive by remember { mutableStateOf(false) }
            var fullPreviewAllowLandscape by remember { mutableStateOf(false) }
            // v2.5.5: 更新通知のタップから更新ダイアログを開く要求（SettingsScreen 側で処理後にクリア）。
            var openUpdateDialogRequest by rememberSaveable { mutableStateOf(false) }
            LaunchedEffect(openUpdateRequest) {
                if (openUpdateRequest > 0) {
                    isPreviewMode = false
                    dragEditLayoutId = null
                    dragEditSession = false
                    startLayoutEdit = false
                    openUpdateDialogRequest = true
                    openUpdateRequests.value = 0
                }
            }

            // 設定画面でどちらのプロファイルを編集しているか（回転しても保つ）
            var editingProfileName by rememberSaveable {
                mutableStateOf(SettingsProfile.REAL_SCREENSAVER.name)
            }
            val editingProfile = SettingsProfile.entries
                .firstOrNull { it.name == editingProfileName }
                ?: SettingsProfile.REAL_SCREENSAVER
            // v1.8.1: 「両方（自動反映）」を選んでいるときは、変更を本番と疑似の両方へ保存する。
            // v1.9.2: 既定を「両方」にした（依頼：設定画面のデフォルトを「両方（本番・疑似）」に）。
            //   最初から両方が選ばれた状態で開き、変えた設定が本番と疑似の両方に反映される。
            var syncBoth by rememberSaveable { mutableStateOf(true) }
            val editingSettings by settingsRepository.settingsFor(editingProfile).collectAsState()
            // v1.6.11: 曲ごとの歌詞タイミング調整（編集中のプロファイルのもの）
            val editingTrackOffsets by trackTimingStore.offsetsFor(editingProfile).collectAsState()
            // プレビューは疑似プロファイルの「曲ごとの値」を使う（本番は DreamService 側）。
            val pseudoTrackOffsets by trackTimingStore.pseudoOffsets.collectAsState()

            // v2.1.2: プレビューに映すアクティブなレイアウトを 1 分ごとに解決し、
            //   画面の向き・デザイン・明るさ・自動化もそのレイアウトの設定を使う。
            var previewMinuteOfDay by remember { mutableIntStateOf(currentMinuteOfDayForPreview()) }
            LaunchedEffect(Unit) {
                while (true) {
                    val now = System.currentTimeMillis()
                    previewMinuteOfDay = currentMinuteOfDayForPreview()
                    delay((60_000L - now % 60_000L).coerceAtLeast(200L))
                }
            }
            val previewActiveDefinition = remember(
                layoutLibrary,
                pseudoLayoutPlan,
                previewMinuteOfDay,
                dragEditLayoutId
            ) {
                dragEditLayoutId?.let { id -> layoutLibrary.find(id) }
                    ?: LayoutResolver.resolveWithRule(layoutLibrary, pseudoLayoutPlan, previewMinuteOfDay).definition
            }
            val previewSettings = remember(pseudoSettings, previewActiveDefinition) {
                pseudoSettings.withLayoutVisibility(previewActiveDefinition)
            }

            // v2.5.29: 設定画面全体のテーマ（ChargeClockTheme）にも、編集中のプロファイルで
            //   いまアクティブなレイアウトの appearance（useMaterialYou / materialYouSource）を重ねる。
            //   レイアウト編集でデザインを保存した・デフォルトのレイアウトを選び直した・
            //   時間帯で切り替わったときは、layoutRepository の StateFlow が更新されてここが即追従する。
            val editingThemeSettings = remember(
                editingSettings,
                editingProfile,
                layoutLibrary,
                realLayoutPlan,
                pseudoLayoutPlan,
                previewMinuteOfDay
            ) {
                editingSettings.withActiveLayoutAppearance(
                    profile = editingProfile,
                    library = layoutLibrary,
                    realPlan = realLayoutPlan,
                    pseudoPlan = pseudoLayoutPlan,
                    minuteOfDay = previewMinuteOfDay
                )
            }

            // プレビューは常に疑似スクリーンセーバーの設定で動かす。
            // v2.1.3: 通知の絞り込み（対象アプリ・本文表示・ON/OFF）もアクティブなレイアウトの個別設定を使う。
            val previewNotificationPreferences = remember(previewSettings) {
                previewSettings.toNotificationPreferences()
            }
            val previewNotifications = remember(notifications, previewNotificationPreferences) {
                NotificationProfileRules.visibleCards(notifications, previewNotificationPreferences)
            }
            val previewHeldNotifications = remember(heldNotifications, previewNotificationPreferences) {
                NotificationProfileRules.visibleCards(heldNotifications, previewNotificationPreferences)
            }
            // v2.1.3: RSS の取得（フィード・更新間隔・件数）もアクティブなレイアウトの個別設定を使う。
            val newsFetchSettings = previewSettings.news
            // 設定画面を開いた直後も、アクティブなレイアウトのニュース設定で手元の表示を組み直す。
            LaunchedEffect(previewSettings.news) {
                newsRepository.applySettings(previewSettings.news)
            }

            // v1.9.0: 向きはプレビュー中だけ疑似側の「横向きを許可する」に従う。
            //   OFF はこれまでどおり縦固定、ON は端末の向きに合わせて回転する
            //   （端末の回転ロックに関係なく追従するよう FULL_SENSOR を使う）。
            // v2.1.2: アクティブなレイアウトの画面の向き（allowLandscape）を使う。
            // v2.1.10: 設定画面・レイアウト編集画面は縦向きで表示する（横画面プレビューから
            //   歯車／終了で戻ったときも、横のままにせず縦向きへ戻す）。
            // v2.4.2: 編集画面・レイアウト一覧からの全画面プレビュー（fullPreviewActive）も、
            //   ドラッグ配置編集と同じく映しているレイアウトの「横向きを許可する」に従う。
            LaunchedEffect(
                isPreviewMode,
                previewSettings.allowLandscape,
                fullPreviewActive,
                fullPreviewAllowLandscape
            ) {
                requestedOrientation = PreviewOrientationPolicy.requestedOrientation(
                    previewOverlayActive = isPreviewMode,
                    previewAllowLandscape = previewSettings.allowLandscape,
                    fullPreviewActive = fullPreviewActive,
                    fullPreviewAllowLandscape = fullPreviewAllowLandscape
                )
            }

            // v1.9.24: 画面のバー表示・常時点灯・輝度をまとめて扱う。
            //   輝度は [WindowBrightnessController] に集約した（手動／自動で分岐しない）。
            //   画面が裏に回ったとき（screenVisible が false）もセンサーを止める。
            // v2.1.2: 明るさ・夜間減光・自動化もアクティブなレイアウトの設定を使う。
            LaunchedEffect(
                isPreviewMode,
                screenVisible,
                previewSettings.brightness,
                previewSettings.nightDimmingEnabled,
                previewSettings.brightnessAuto
            ) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                // プレビュー中と、画面が見えているときだけ明るさを制御する。
                if (isPreviewMode && screenVisible) {
                    controller.systemBarsBehavior =
                        WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

                    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                    // v2.5.0: 自動は OS の明るさ設定にそのまま従う（BRIGHTNESS_OVERRIDE_NONE）。
                    //   手動は設定値（夜間減光 ON かつ 22:00〜6:00 なら 0.35 倍）を固定で使う。
                    brightnessController.apply(
                        BrightnessPolicy.target(
                            brightnessAuto = previewSettings.brightnessAuto,
                            brightness = previewSettings.brightness,
                            nightDimmingEnabled = previewSettings.nightDimmingEnabled,
                            hour = hour
                        )
                    )
                } else {
                    controller.show(WindowInsetsCompat.Type.systemBars())
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    // アプリの上書きをやめ、OS の明るさ設定に戻す。
                    brightnessController.reset()
                }
            }

            // 画面が破棄されるとき（回転・終了）も、ウィンドウの上書きを外して OS へ返す。
            DisposableEffect(Unit) {
                onDispose { brightnessController.reset() }
            }

            // v2.0.0: プレビューを表示している間だけ、RSS ニュースを更新間隔に合わせて自動更新する
            //   （画面が裏に回ったら止める＝不要な通信を避ける）。
            LaunchedEffect(isPreviewMode, screenVisible, newsFetchSettings) {
                if (isPreviewMode && screenVisible) {
                    newsRepository.autoRefreshLoop(newsFetchSettings)
                }
            }

            // v2.5.29: 設定画面のテーマは、編集中のプロファイルでいまアクティブなレイアウトの
            //   appearance を重ねた設定から作る（レイアウト側の Material You 設定が即反映される）。
            val themeSettings = if (isPreviewMode) previewSettings else editingThemeSettings
            // v2.1.0: レイアウト編集画面に埋め込むリアルタイムプレビュー。
            //   本番と同じ ScreensaverScreen を、渡されたレイアウト定義（未保存ドラフト含む）で描く。
            // v2.1.2: プレビューするレイアウト自身の画面・デザイン設定（Material You 等）でテーマを当てる。
            // v2.1.4: 全画面プレビューからも直接編集できるよう、編集コールバックと開始状態を受け取る。
            val layoutPreviewContent: @Composable (LayoutDefinition, LayoutPreviewConfig, onExit: () -> Unit) -> Unit = { definition, previewConfig, onExit ->
                val previewAppearance = definition.appearance
                ChargeClockTheme(
                    useMaterialYou = previewAppearance.useMaterialYou,
                    materialYouSource = previewAppearance.materialYouSource,
                    albumArt = media.albumArt,
                    albumArtPending = media.albumArtPending,
                    albumArtActive = media.isActive
                ) {
                    ScreensaverScreen(
                        initialSettings = pseudoSettings,
                        battery = battery,
                        media = media,
                        notifications = previewNotifications,
                        heldNotifications = previewHeldNotifications,
                        isPreview = true,
                        screenVisible = screenVisible,
                        onPreviousTrack = {},
                        onTogglePlayPause = {},
                        onNextTrack = {},
                        onSeekTo = {},
                        onOpenSettings = onExit,
                        onDismissNotification = {},
                        onClose = onExit,
                        trackTimingOffsets = pseudoTrackOffsets,
                        news = news,
                        onRefreshNews = {},
                        onOpenNewsArticle = {},
                        layoutLibrary = layoutLibrary,
                        layoutPlan = pseudoLayoutPlan,
                        previewLayoutOverride = definition,
                        onUpdateLayout = previewConfig.onUpdateLayout,
                        onAddLayoutWidget = previewConfig.onAddLayoutWidget,
                        onWidgetTap = previewConfig.onWidgetTap,
                        onPreviewBackgroundTap = previewConfig.onPreviewBackgroundTap,
                        onOpenWidgetSettings = previewConfig.onOpenWidgetSettings,
                        startLayoutEdit = previewConfig.startLayoutEdit,
                        onStartLayoutEditConsumed = previewConfig.onStartLayoutEditConsumed,
                        // v2.4.5: 編集画面・一覧からのプレビュー（全画面・インライン）は表示専用。
                        allowDragEditEntry = false,
                        // v2.4.7: 編集中のプレビュー（インライン・全画面・一覧）では仮の音楽カード・
                        //   仮の歌詞を出す。
                        showSampleMedia = PreviewSampleMediaPolicy.showsSampleMedia(
                            isPreview = true,
                            editorPreview = true,
                            dragEditEntry = false
                        ),
                        startWithOverlayControls = previewConfig.showControlsOnStart
                    )
                }
            }
            // v1.8.0: Material You の色をジャケットから作る設定のときは、いま再生中のジャケットを渡す
            ChargeClockTheme(
                useMaterialYou = themeSettings.useMaterialYou,
                materialYouSource = themeSettings.materialYouSource,
                albumArt = media.albumArt,
                albumArtPending = media.albumArtPending,
                albumArtActive = media.isActive
            ) {
                // v1.6.7: 設定 ⇄ プレビューの切り替えに、フェード＋控えめな拡大縮小の
                //   アニメーションを付けた（以前は瞬時に切り替わっていた）。
                //   プレビューからは端のスワイプ（予測型戻る）でも設定へ戻れる。
                val mainMotionScheme = MaterialTheme.motionScheme
                val previewBack = remember { Animatable(0f) }
                var previewBackCancelTick by remember { mutableIntStateOf(0) }
                if (isPreviewMode) {
                    PredictiveBackHandler(true) { progress ->
                        var committed = false
                        try {
                            progress.collect { event ->
                                previewBack.snapTo(BackGestureMotion.progress(event.progress))
                            }
                            committed = true
                        } finally {
                            if (!committed) previewBackCancelTick++
                        }
                        if (committed) {
                            previewBack.snapTo(0f)
                            dragEditLayoutId = null
                            dragEditSession = false
                            isPreviewMode = false
                        }
                    }
                }
                LaunchedEffect(previewBackCancelTick) {
                    if (previewBackCancelTick > 0) {
                        previewBack.animateTo(0f, BackGestureMotion.settleSpec())
                    }
                }
                // v2.1.1: プレビューは設定画面を残したまま上に重ねて表示する。
                //   以前は AnimatedContent で設定画面を破棄していたため、プレビューの「×」で戻ると
                //   設定トップ（最初の画面）まで戻ってしまっていた。設定画面を裏に残すことで、
                //   レイアウト一覧・レイアウト編集画面・編集途中の下書きがそのまま保たれる。
                Box(modifier = Modifier.fillMaxSize()) {
                    SettingsScreen(
                        settings = editingSettings,
                        profile = editingProfile,
                        hasNotificationAccess = media.hasPermission,
                        previewOverlayActive = isPreviewMode,
                        onSelectProfile = { profile -> editingProfileName = profile.name },
                        // v1.8.1: 「両方（自動反映）」のON/OFF
                        syncBoth = syncBoth,
                        onSetSyncBoth = { both -> syncBoth = both },
                        onCopyProfileSettings = {
                            // v1.6.11: 曲ごとのタイミング調整も一緒にコピーする。
                            trackTimingStore.copyOffsets(editingProfile)
                            settingsRepository.copySettings(editingProfile)
                        },
                        onUpdate = { transform ->
                            // v1.8.1: 両方を選んでいれば、変えた項目だけを両方へ当てる
                            //   （変えていない他の項目の違いはそのまま残る）。
                            if (syncBoth) {
                                settingsRepository.updateBoth(transform)
                            } else {
                                settingsRepository.update(editingProfile, transform)
                            }
                        },
                        onStartPreview = {
                            // v1.5.1: v1.5.0 の最前面オーバーレイは実機クラッシュのため撤去し、
                            //   v1.4.11 までと同じアプリ内のプレビューだけに戻した。
                            // v2.4.5: 設定の「疑似スクリーンセーバーを起動」は表示専用のプレビュー。
                            //   ドラッグ配置編集には入らない。
                            dragEditLayoutId = null
                            dragEditSession = false
                            startLayoutEdit = false
                            isPreviewMode = true
                        },
                        onOpenDreamSettings = {
                            try {
                                startActivity(Intent(Settings.ACTION_DREAM_SETTINGS))
                            } catch (_: Exception) {
                                startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS))
                            }
                        },
                        onOpenNotificationAccessSettings = {
                            try {
                                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                            } catch (_: Exception) {
                                startActivity(Intent(Settings.ACTION_SETTINGS))
                            }
                        },
                        onPreviewNotification = {
                            // プレビューは疑似スクリーンセーバーの設定で見える（本文の伏せ字も含む）
                            val selected = previewSettings.notificationSelectedPackages.firstOrNull()
                            val samplePackage = selected
                                ?: this@MainActivity.packageName
                            val appName = selected?.let {
                                InstalledAppsLoader.applicationLabel(packageManager, it)
                            } ?: "ChargeClock"
                            val sample = IncomingNotification(
                                packageName = samplePackage,
                                title = "テスト送信者",
                                text = "通知カードのプレビューです。タップして閉じるまで表示されます。"
                            )
                            MessageNotificationCenter.post(
                                MessageNotificationFormatter.format(
                                    event = sample,
                                    appName = appName,
                                    // 本文の表示/非表示は画面の設定で切り替えるので、ここでは本文を保持する
                                    showBody = true
                                ).copy(
                                    // プレビューでもアイコンの見え方を確かめられるよう、アプリアイコンを添える
                                    icon = SenderIconLoader.appIcon(
                                        this@MainActivity,
                                        samplePackage
                                    )
                                ),
                                System.currentTimeMillis()
                            )
                            // v2.4.5: 通知の見た目確認も表示専用のプレビュー。
                            dragEditLayoutId = null
                            dragEditSession = false
                            startLayoutEdit = false
                            isPreviewMode = true
                        },
                        trackTiming = TrackTiming.cardState(
                            isActive = media.isActive && media.title.isNotBlank(),
                            title = media.title,
                            artist = media.artist,
                            savedOffsets = editingTrackOffsets,
                            commonOffsetMs = editingSettings.lyricsTimingOffsetMs
                        ),
                        onSetTrackOffset = { offsetMs ->
                            // v1.9.1: 曲ごとのタイミング調整は常に両方へ保存する（プロファイルに依らない）
                            trackTimingStore.setOffset(
                                title = media.title,
                                artist = media.artist,
                                offsetMs = offsetMs
                            )
                        },
                        onClearTrackOffset = {
                            trackTimingStore.clearOffset(
                                title = media.title,
                                artist = media.artist
                            )
                        },
                        // v2.0.0: RSS ニュースの状態と手動更新
                        newsState = news,
                        onRefreshNews = { newsSettings -> newsRepository.refreshNow(newsSettings) },
                        // v2.0.1: プレビューを配置編集モードで開く・設定変更をニュース表示へ即時反映
                        // v2.0.1: プレビューを配置編集モードで開く（編集専用の入口）。
                        onStartLayoutEditPreview = {
                            dragEditSession = true
                            startLayoutEdit = true
                            isPreviewMode = true
                        },
                        onApplyNewsSettings = { newsSettings ->
                            newsRepository.applySettings(newsSettings)
                        },
                        onPreviewLiveNotification = {
                            // Studyplus の勉強計測中通知の見た目を、実機で確かめるためのプレビュー
                            val packageName = MessageNotificationFilter.STUDYPLUS_PACKAGE
                            val baseElapsedMs = SystemClock.elapsedRealtime() - 25 * 60_000L - 30_000L
                            val sample = IncomingNotification(
                                packageName = packageName,
                                title = "勉強記録中",
                                text = "数学",
                                isOngoing = true,
                                category = "progress",
                                showChronometer = true,
                                chronometerBaseElapsedMs = baseElapsedMs,
                                progress = 25,
                                progressMax = 60,
                                postedAtMs = System.currentTimeMillis()
                            )
                            MessageNotificationCenter.post(
                                MessageNotificationFormatter.format(
                                    event = sample,
                                    appName = "Studyplus",
                                    showBody = true
                                ).copy(
                                    icon = SenderIconLoader.appIcon(this@MainActivity, packageName)
                                ),
                                System.currentTimeMillis()
                            )
                            // v2.4.5: 勉強計測中通知の見た目確認も表示専用のプレビュー。
                            dragEditLayoutId = null
                            dragEditSession = false
                            startLayoutEdit = false
                            isPreviewMode = true
                        },
                        // v2.1.0: 共通レイアウトライブラリ・時間帯プラン・編集画面のプレビュー
                        layoutRepository = layoutRepository,
                        layoutPreviewContent = layoutPreviewContent,
                        // v2.1.9: 疑似プレビューの歯車ボタンから、表示中レイアウトの編集画面を直接開く
                        openLayoutEditorRequest = pendingLayoutEditorRequest,
                        onOpenLayoutEditorRequestConsumed = { pendingLayoutEditorRequest = null },
                        openWidgetSettingsRequest = pendingLayoutEditorRequest?.let { layoutId ->
                            pendingWidgetSettingsWidget?.let { widgetName ->
                                WidgetId.fromName(widgetName)?.let { widgetId -> layoutId to widgetId }
                            }
                        },
                        onOpenWidgetSettingsRequestConsumed = { pendingWidgetSettingsWidget = null },
                        onOpenDragEditPreview = { layoutId ->
                            dragEditLayoutId = layoutId
                            dragEditSession = true
                            startLayoutEdit = true
                            isPreviewMode = true
                        },
                        // v2.4.2: 編集画面・一覧の全画面プレビューの向き（横向き可否）をここへ受け取る。
                        onFullPreviewOrientationChange = { active, allowLandscape ->
                            fullPreviewActive = active
                            fullPreviewAllowLandscape = allowLandscape
                        },
                        // v2.5.5: 更新通知のタップから設定トップの更新ダイアログを開く。
                        openUpdateDialogRequest = openUpdateDialogRequest,
                        onOpenUpdateDialogRequestConsumed = { openUpdateDialogRequest = false }
                    )
                    AnimatedVisibility(
                        visible = isPreviewMode,
                        enter = fadeIn(mainMotionScheme.defaultEffectsSpec<Float>()) +
                            scaleIn(mainMotionScheme.defaultSpatialSpec<Float>(), initialScale = 0.96f),
                        exit = fadeOut(mainMotionScheme.defaultEffectsSpec<Float>()) +
                            scaleOut(mainMotionScheme.defaultSpatialSpec<Float>(), targetScale = 0.92f),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // 拡大縮小のアニメーション中も、下の設定画面へタップが貫通しないための受け皿。
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) {}
                        ) {
                        // 予測型戻るの進み具合に合わせて、プレビューを控えめに縮小・薄くする。
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val s = BackGestureMotion.scale(previewBack.value)
                                    scaleX = s
                                    scaleY = s
                                    alpha = BackGestureMotion.alpha(previewBack.value)
                                }
                        ) {
                            ScreensaverScreen(
                        initialSettings = pseudoSettings,
                        battery = battery,
                        media = media,
                        notifications = previewNotifications,
                        isPreview = true,
                        screenVisible = screenVisible,
                        trackTimingOffsets = pseudoTrackOffsets,
                        layoutLibrary = layoutLibrary,
                        layoutPlan = pseudoLayoutPlan,
                        previewLayoutOverride = dragEditLayoutId?.let { id -> layoutLibrary.find(id) },
                        onPreviousTrack = { MediaSessionHolder.skipToPrevious() },
                        onTogglePlayPause = { MediaSessionHolder.togglePlayPause() },
                        onNextTrack = { MediaSessionHolder.skipToNext() },
                        onSeekTo = { MediaSessionHolder.seekTo(it) },
                        // v1.9.1: 曲ごとの歌詞タイミングは、どこから変えても本番・疑似の両方へ保存する。
                        onSetTrackTimingOffset = { offset ->
                            trackTimingStore.setOffset(
                                media.title,
                                media.artist,
                                offset
                            )
                        },
                        onClearTrackTimingOffset = {
                            trackTimingStore.clearOffset(
                                media.title,
                                media.artist
                            )
                        },
                        // v2.1.9: 歯車ボタンで設定へ戻るときは、いま疑似プレビューに映していた
                        //   アクティブなレイアウトの編集画面（画面・デザイン＞レイアウト管理）を直接開く。
                        onOpenSettings = {
                            pendingLayoutEditorRequest = previewActiveDefinition.id
                            pendingWidgetSettingsWidget = null
                            dragEditLayoutId = null
                            isPreviewMode = false
                        },
                        // v2.1.13: カード設定シートからレイアウト編集画面の詳細設定を開く。
                        onOpenWidgetSettings = { layoutId, widgetId ->
                            pendingLayoutEditorRequest = layoutId
                            pendingWidgetSettingsWidget = widgetId.name
                            dragEditLayoutId = null
                            isPreviewMode = false
                        },
                        onDismissNotification = { id -> MessageNotificationCenter.dismiss(id) },
                        heldNotifications = previewHeldNotifications,
                        onOpenNotification = { card ->
                            NotificationLauncher.open(this@MainActivity, card)
                            MessageNotificationCenter.dismiss(card.id)
                        },
                        onHoldNotification = { id ->
                            MessageNotificationCenter.hold(id, System.currentTimeMillis())
                        },
                        onUserInteraction = {
                            MessageNotificationCenter.onUserInteraction(System.currentTimeMillis())
                        },
                        onNotificationTick = {
                            MessageNotificationCenter.restoreDue(System.currentTimeMillis())
                        },
                        onNotificationConsolidate = {
                            MessageNotificationCenter.consolidateSameApp(System.currentTimeMillis())
                        },
                        // v2.0.0: RSS ニュース（取得は NewsRepository、描画は ScreensaverScreen）
                        news = news,
                        onRefreshNews = { newsRepository.refreshNow(newsFetchSettings) },
                        onOpenNewsArticle = { article ->
                            NewsLinkOpener.open(this@MainActivity, article.link)
                        },
                        // v2.1.0: プレビュー上のドラッグ配置編集は、共通レイアウトライブラリの
                        //   該当レイアウト（組み込みプリセットならプリセットを土台にした保存済みコピー）へ保存する。
                        // v2.4.5: ドラッグ配置編集の入口から開いたセッション（dragEditSession）だけに渡す。
                        //   設定の「プレビュー」から開いた表示専用のプレビューでは配置を変更しない。
                        onUpdateLayout = if (dragEditSession) { { layoutId, transform ->
                            val profiles = (
                                if (syncBoth) SettingsSync.BOTH else listOf(editingProfile)
                            ) + SettingsProfile.PSEUDO_SCREENSAVER
                            val resultId = layoutRepository.applyLayoutEdit(
                                layoutId = layoutId,
                                profiles = profiles.distinct(),
                                transform = transform
                            )
                            if (resultId != null) {
                                if (dragEditLayoutId == layoutId) {
                                    dragEditLayoutId = resultId
                                }
                            } else {
                                // v2.4.6: 保存に失敗したときは成功したように見せず、ユーザーへ失敗を伝える。
                                Toast.makeText(
                                    this@MainActivity,
                                    "レイアウトを保存できませんでした（端末の空き容量を確認してください）",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        } } else null,
                        // v2.1.1: 編集モードの「＋」から非表示パーツを追加（表示 ON）。
                        onAddLayoutWidget = if (dragEditSession) { { layoutId, id, landscape ->
                            val profiles = (
                                if (syncBoth) SettingsSync.BOTH else listOf(editingProfile)
                            ) + SettingsProfile.PSEUDO_SCREENSAVER
                            val resultId = layoutRepository.addLayoutWidget(
                                layoutId = layoutId,
                                profiles = profiles.distinct(),
                                id = id,
                                landscape = landscape
                            )
                            if (resultId != null) {
                                if (dragEditLayoutId == layoutId) {
                                    dragEditLayoutId = resultId
                                }
                            } else {
                                // v2.4.6: 保存に失敗したときは成功したように見せず、ユーザーへ失敗を伝える。
                                Toast.makeText(
                                    this@MainActivity,
                                    "パーツを追加できませんでした（端末の空き容量を確認してください）",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        } } else null,
                        startLayoutEdit = startLayoutEdit,
                        onStartLayoutEditConsumed = { startLayoutEdit = false },
                        allowDragEditEntry = dragEditSession,
                        // v2.4.7: 仮の音楽カード・仮の歌詞は編集中のプレビュー（ドラッグ配置編集）だけに出す。
                        //   設定の「疑似スクリーンセーバーを起動」や通知の見た目確認では出さず、
                        //   本番と同じく再生中だけ本物の曲情報・歌詞を表示する。
                        showSampleMedia = PreviewSampleMediaPolicy.showsSampleMedia(
                            isPreview = true,
                            editorPreview = false,
                            dragEditEntry = dragEditSession
                        ),
                        onClose = {
                            dragEditLayoutId = null
                            dragEditSession = false
                            startLayoutEdit = false
                            isPreviewMode = false
                        }
                            )
                        }
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        batteryMonitor.start()
        MediaSessionHolder.refresh(this)
    }

    override fun onResume() {
        super.onResume()
        screenResumed.value = true
        batteryMonitor.refresh()
        MediaSessionHolder.refresh(this)
        // v2.5.5: アプリを更新して戻ってきたとき、古い「更新あり」のキャッシュを即座に引っ込める。
        // v2.5.6: キャッシュの読み込み・突き合わせで万一例外が出ても onResume で起動を落とさないようガードする。
        runCatching { UpdateRepository.onResume(this) }
        // v2.5.14: 更新確認ジョブが未予約（予約に失敗したまま）なら、復帰のたびに再登録を試みる。
        //   すでに予約済みのときは何もしない（起動時に登録できている通常の端末では負荷なし）。
        runCatching { UpdateCheckScheduler.ensureScheduledOnResume(this) }
    }

    override fun onPause() {
        screenResumed.value = false
        super.onPause()
    }

    override fun onDestroy() {
        // v1.9.24: Activity が終わるときも、必ずセンサーの購読と輝度の上書きを手放す。
        brightnessController.reset()
        // v2.0.0: RSS ニュースの IO スコープも閉じる。
        if (::newsRepository.isInitialized) newsRepository.close()
        super.onDestroy()
    }

    override fun onStop() {
        batteryMonitor.stop()
        super.onStop()
    }
}

/** v2.1.2: プレビューで時間帯ごとのレイアウトを解決するための「0:00 からの分」。 */
private fun currentMinuteOfDayForPreview(): Int {
    val cal = Calendar.getInstance()
    return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
}
