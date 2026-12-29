package com.umeonigiri.chargescreensaver.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.dreams.DreamService
import android.util.Log
import android.view.WindowManager
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.umeonigiri.chargescreensaver.MainActivity
import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.BatteryMonitor
import com.umeonigiri.chargescreensaver.data.BrightnessPolicy
import com.umeonigiri.chargescreensaver.data.DreamRotationDiagnostics
import com.umeonigiri.chargescreensaver.data.DreamRotationSnapshot
import com.umeonigiri.chargescreensaver.data.LayoutDefinition
import com.umeonigiri.chargescreensaver.data.LayoutRepository
import com.umeonigiri.chargescreensaver.data.LayoutResolver
import com.umeonigiri.chargescreensaver.data.SettingsProfile
import com.umeonigiri.chargescreensaver.data.SettingsRepository
import com.umeonigiri.chargescreensaver.data.TrackTimingStore
import com.umeonigiri.chargescreensaver.data.withLibraryFetchDecision
import com.umeonigiri.chargescreensaver.data.withLayoutVisibility
import com.umeonigiri.chargescreensaver.notifications.MessageNotificationCenter
import com.umeonigiri.chargescreensaver.notifications.NotificationProfileRules
import com.umeonigiri.chargescreensaver.news.NewsLinkOpener
import com.umeonigiri.chargescreensaver.news.NewsRepository
import com.umeonigiri.chargescreensaver.ui.ChargeClockTheme
import com.umeonigiri.chargescreensaver.ui.DreamAutoRotation
import com.umeonigiri.chargescreensaver.ui.DreamAutoRotationDecider
import com.umeonigiri.chargescreensaver.ui.DreamContentRotationHost
import com.umeonigiri.chargescreensaver.ui.ScreensaverScreen
import kotlinx.coroutines.delay
import java.util.Calendar

class ChargeDreamService : DreamService(), LifecycleOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    private lateinit var settingsRepository: SettingsRepository

    /** v2.1.0: 共通レイアウトライブラリと本番用の時間帯プラン。 */
    private lateinit var layoutRepository: LayoutRepository

    /** v1.6.11: 曲ごとの歌詞タイミング調整。 */
    private lateinit var trackTimingStore: TrackTimingStore
    private lateinit var batteryMonitor: BatteryMonitor

    /**
     * v1.9.24: 画面輝度の適用（手動・照度センサー連動の自動）。
     * 夢の表示中だけ動かし、終わったらセンサーを外す。
     */
    private lateinit var brightnessController: WindowBrightnessController

    /** v2.0.0: RSS ニュースの取得・キャッシュ。 */
    private lateinit var newsRepository: NewsRepository

    /**
     * v2.5.8 / v2.5.9: 端末の傾きセンサーによる本番スクリーンセーバーの自動回転。
     * DreamService の窓は OS が回転させないことがあるため、傾きを自前で読んで中身を回す。
     *
     * v2.5.9: `OrientationEventListener` 任せをやめ、`SensorManager` の加速度センサー
     * （無ければ重力センサー）を直接購読して [DreamAutoRotation.angleFromAcceleration] で
     * 角度を求める。登録結果・受信回数・最後の角度は診断用に記録する。
     */
    private val dreamRotationDecider = DreamAutoRotationDecider()
    private var dreamSensorRotationDegrees by mutableIntStateOf(0)
    private var rotationSensor: Sensor? = null
    private var rotationSensorListener: SensorEventListener? = null
    private var rotationSensorRegistered = false
    private var rotationSensorCallbacks = 0
    private var rotationSensorName: String? = null
    private var dreamWindowWidthPx = 0
    private var dreamWindowHeightPx = 0

    private val powerDisconnectedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_POWER_DISCONNECTED &&
                effectiveRealSettings().exitOnUnplug
            ) {
                finish()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        settingsRepository = SettingsRepository(this)
        layoutRepository = LayoutRepository(this)
        trackTimingStore = TrackTimingStore(this)
        batteryMonitor = BatteryMonitor(this)
        MediaSessionHolder.init(this)
        brightnessController = WindowBrightnessController { window }
        newsRepository = NewsRepository(this)
        // 明るい画面として扱う閾値（従来どおり 0.45）。
        brightnessController.onApplied = { level -> isScreenBright = level >= 0.45f }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        // v2.5.9: 夢のセッションごとに傾き判定・診断カウンターを初期化する。
        rotationSensorCallbacks = 0
        dreamRotationDecider.forcePortrait()
        dreamSensorRotationDegrees = 0
        dreamWindowWidthPx = 0
        dreamWindowHeightPx = 0
        isInteractive = true
        isFullscreen = true
        val initialSettings = effectiveRealSettings()
        applyWindowBrightness(initialSettings)
        applyWindowOrientation(initialSettings.allowLandscape)

        val composeView = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@ChargeDreamService)
            setViewTreeSavedStateRegistryOwner(this@ChargeDreamService)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setContent {
                // v1.4.8: 本当のスクリーンセーバーは本番プロファイルの設定だけを使う
                val settings by settingsRepository.realSettings.collectAsState()
                // v2.1.0: 共通レイアウトライブラリ・本番用／疑似用の時間帯プラン
                val layoutLibrary by layoutRepository.library.collectAsState()
                val realLayoutPlan by layoutRepository.realPlan.collectAsState()
                val pseudoLayoutPlan by layoutRepository.pseudoPlan.collectAsState()
                // v2.1.2: いまの時刻でアクティブなレイアウトを解決し、画面の向き・デザイン・
                //   明るさ・自動化もそのレイアウトの設定を適用する（時間帯の切替にも追従）。
                var minuteOfDay by remember { mutableIntStateOf(currentMinuteOfDayForDream()) }
                LaunchedEffect(Unit) {
                    while (true) {
                        val now = System.currentTimeMillis()
                        minuteOfDay = currentMinuteOfDayForDream()
                        delay((60_000L - now % 60_000L).coerceAtLeast(200L))
                    }
                }
                val activeDefinition = remember(layoutLibrary, realLayoutPlan, minuteOfDay) {
                    LayoutResolver.resolveWithRule(layoutLibrary, realLayoutPlan, minuteOfDay).definition
                }
                val activeSettings = remember(settings, activeDefinition) {
                    settings.withLayoutVisibility(activeDefinition)
                }
                // v2.1.3: RSS の取得（フィード・更新間隔・件数）も、いまアクティブなレイアウトの
                //   個別設定（詳細設定＋表示 ON/OFF）を使う。
                val newsFetchSettings = activeSettings.news
                // v1.6.11: 曲ごとの歌詞タイミング調整（本番プロファイル）
                val trackTimingOffsets by trackTimingStore.realOffsets.collectAsState()
                val battery by batteryMonitor.state.collectAsState()
                // v2.0.0: RSS ニュースの状態（取得は NewsRepository 側）
                val news by newsRepository.state.collectAsState()
                val media by MediaSessionHolder.state.collectAsState()
                val notifications by MessageNotificationCenter.cards.collectAsState()
                val heldNotifications by MessageNotificationCenter.heldCards.collectAsState()
                // v2.1.3: 通知の絞り込み（対象アプリ・本文表示・ON/OFF）もアクティブなレイアウトの設定を使う。
                val notificationPreferences = remember(activeSettings) {
                    activeSettings.toNotificationPreferences()
                }
                val visibleNotifications = remember(notifications, notificationPreferences) {
                    NotificationProfileRules.visibleCards(notifications, notificationPreferences)
                }
                val visibleHeldNotifications = remember(heldNotifications, notificationPreferences) {
                    NotificationProfileRules.visibleCards(heldNotifications, notificationPreferences)
                }

                // v1.9.0 / v2.1.2: 「横向きを許可する」が変わったら、夢の窓の向きも追従させる
                // v2.5.9: OFF になったら傾き判定も縦へ戻す（ONならその時点の傾きに追従）。
                LaunchedEffect(activeSettings.allowLandscape) {
                    applyWindowOrientation(activeSettings.allowLandscape)
                    if (!activeSettings.allowLandscape) {
                        dreamRotationDecider.forcePortrait()
                        dreamSensorRotationDegrees = 0
                    }
                    persistDreamRotationDiagnostics(activeSettings.allowLandscape)
                }

                // v1.9.24 / v2.1.2 / v2.5.0: 明るさの設定が変わったら、その場で反映する
                //   （手動⇄自動（OSの明るさに合わせる）、夜間減光）。
                LaunchedEffect(
                    activeSettings.brightness,
                    activeSettings.brightnessAuto,
                    activeSettings.nightDimmingEnabled
                ) {
                    applyWindowBrightness(activeSettings)
                }

                // 夢の画面が破棄されるとき（終了・再生成）は、ウィンドウの上書きを外して OS へ返す。
                DisposableEffect(Unit) {
                    onDispose { brightnessController.reset() }
                }

                // v2.0.0: スクリーンセーバーを表示している間だけ、RSS ニュースを更新間隔に合わせて自動更新する。
                LaunchedEffect(newsFetchSettings) {
                    newsRepository.autoRefreshLoop(newsFetchSettings)
                }

                // v2.5.8 / v2.5.9: 本番 DreamService の窓が端末の回転に従わない端末では、傾きセンサーで
                //   向きを判定して中身を回転する。「横向きを許可する」が ON のときだけ。
                //   「窓がすでに横長か」の判定は [DreamContentRotationHost] が実測の px で行う
                //   （v2.5.8 は LocalConfiguration.orientation で見ていたが、Service の Context で
                //   作る ComposeView の構成は実際の窓と食い違うことがあった）。
                //
                // v1.8.0 / v2.1.2: Material You の色をジャケットから作る設定のときは、いま再生中のジャケットを渡す
                //   （素材はアクティブなレイアウトの画面・デザイン設定）
                ChargeClockTheme(
                    useMaterialYou = activeSettings.useMaterialYou,
                    materialYouSource = activeSettings.materialYouSource,
                    albumArt = media.albumArt,
                    albumArtPending = media.albumArtPending,
                    albumArtActive = media.isActive
                ) {
                  DreamContentRotationHost(
                      sensorRotationDegrees = dreamSensorRotationDegrees,
                      allowLandscape = activeSettings.allowLandscape,
                      onWindowSizePx = { w, h ->
                          if (w != dreamWindowWidthPx || h != dreamWindowHeightPx) {
                              dreamWindowWidthPx = w
                              dreamWindowHeightPx = h
                              persistDreamRotationDiagnostics(activeSettings.allowLandscape)
                          }
                      }
                  ) {
                    ScreensaverScreen(
                        initialSettings = settings,
                        battery = battery,
                        media = media,
                        notifications = visibleNotifications,
                        isPreview = false,
                        trackTimingOffsets = trackTimingOffsets,
                        layoutLibrary = layoutLibrary,
                        layoutPlan = realLayoutPlan,
                        onPreviousTrack = { MediaSessionHolder.skipToPrevious() },
                        onTogglePlayPause = { MediaSessionHolder.togglePlayPause() },
                        onNextTrack = { MediaSessionHolder.skipToNext() },
                        onSeekTo = { MediaSessionHolder.seekTo(it) },
                        // v1.7.0: プレーヤー上から、その曲の歌詞タイミングを合わせる
                        //   v1.9.1: 本番・疑似の両方へ保存する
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
                        onOpenSettings = {
                            val intent = Intent(this@ChargeDreamService, MainActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            startActivity(intent)
                            finish()
                        },
                        onDismissNotification = { id -> MessageNotificationCenter.dismiss(id) },
                        heldNotifications = visibleHeldNotifications,
                        onOpenNotification = { card ->
                            // ダブルタップ：通知の contentIntent を開き、そのカードは既読扱いで閉じる
                            NotificationLauncher.open(this@ChargeDreamService, card)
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
                            NewsLinkOpener.open(this@ChargeDreamService, article.link)
                        },
                        onClose = { finish() }
                    )
                  }
                }
            }
        }

        setContentView(composeView)
        // v2.5.9: 画面が出た直後から傾きセンサーを購読する（onDreamingStarted でも冪等に呼ぶ）。
        enableDreamRotationSensor()
    }

    override fun onDreamingStarted() {
        super.onDreamingStarted()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)

        batteryMonitor.start()
        MediaSessionHolder.refresh(this)
        // 画面が開く前に届いていた古いカードは出さない
        MessageNotificationCenter.clearStale(System.currentTimeMillis())
        // v1.4.0: 前に保留したまま画面を閉じていたカードは、開き直したときに戻す
        MessageNotificationCenter.releaseHeld()

        val filter = IntentFilter(Intent.ACTION_POWER_DISCONNECTED)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(powerDisconnectedReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(powerDisconnectedReceiver, filter)
        }
        applyWindowBrightness(effectiveRealSettings())
        applyWindowOrientation(effectiveRealSettings().allowLandscape)
        // v2.5.8 / v2.5.9: 夢の表示中だけ傾きセンサーを有効にする（終了時・破棄時に必ず解除する）。
        enableDreamRotationSensor()
        // v1.3.2: 輝度の書き込みでウィンドウ属性を作り直すため、タッチを受け付ける設定を
        // ここでも明示的に入れ直す（スクリーンセーバー上でシークバー・ボタンが効かない対策）。
        isInteractive = true
    }

    override fun onDreamingStopped() {
        super.onDreamingStopped()
        try {
            unregisterReceiver(powerDisconnectedReceiver)
        } catch (_: IllegalArgumentException) {
        }
        batteryMonitor.stop()
        // v2.5.8 / v2.5.9: 夢の表示が終わったら傾きセンサーを止める（リーク防止）。
        disableDreamRotationSensor()
        // v2.5.0: 画面が見えなくなったら、ウィンドウの明るさ上書きを外して OS に返す。
        brightnessController.reset()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
    }

    override fun onDestroy() {
        disableDreamRotationSensor()
        if (::newsRepository.isInitialized) newsRepository.close()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        super.onDestroy()
    }

    /**
     * 画面輝度を適用する（v2.5.0: 自動は OS の明るさ設定にそのまま従う）。
     *
     * OS 全体の明るさは変えず、夢のウィンドウの `screenBrightness` だけを書く。
     *  - 自動: `BRIGHTNESS_OVERRIDE_NONE`（-1f）で OS の明るさ（端末の自動明るさ調整を含む）に従う。
     *  - 手動: 設定値（夜間減光 ON かつ 22:00〜6:00 なら 0.35 倍）を固定値で書く。
     */
    private fun applyWindowBrightness(settings: AppSettings) {
        // 画面を消さない設定は、輝度に関係なく毎回入れ直す（v1.3.2 と同じ扱い）。
        window?.attributes = window?.attributes?.apply {
            flags = flags or WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        }
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        brightnessController.apply(
            BrightnessPolicy.target(
                brightnessAuto = settings.brightnessAuto,
                brightness = settings.brightness,
                nightDimmingEnabled = settings.nightDimmingEnabled,
                hour = hour
            )
        )
    }

    /**
     * v2.1.2: いまの時刻で本番用のアクティブなレイアウトを解決し、画面・デザイン・明るさ・
     * 自動化の設定を重ねた AppSettings を返す（保存はしない）。
     */
    private fun effectiveRealSettings(minuteOfDay: Int = currentMinuteOfDayForDream()): AppSettings =
        settingsRepository.realSettings.value.withLayoutVisibility(resolvedRealDefinition(minuteOfDay))

    private fun resolvedRealDefinition(minuteOfDay: Int = currentMinuteOfDayForDream()): LayoutDefinition =
        layoutRepository.resolve(SettingsProfile.REAL_SCREENSAVER, minuteOfDay).definition

    /**
     * v1.9.0: 設定「横向きを許可する」を夢の窓へ伝える（できる範囲で）。
     *
     * DreamService は Activity ではないので `requestedOrientation` が使えない。
     * ウィンドウ属性の `screenOrientation` を入れておき、端末が対応していれば回転する。
     * 対応していない端末（夢の窓が回転に従わない場合）でも、画面側の
     * [com.umeonigiri.chargescreensaver.ui.OrientationLayout] が
     * 「OFF なら縦長の枠に収める／ON なら2列」を自分で切り替えるので、見た目は崩れない。
     */
    /**
     * v2.5.8 / v2.5.9: 端末の傾きセンサーを有効にする。
     *
     * `OrientationEventListener` の内部（加速度センサー＋同じ数式）を自前で購読する。
     * 何度呼んでも1回だけ登録し、[onDreamingStopped]・[onDestroy] で必ず解除する。
     * 向きの判定は純粋な [DreamAutoRotationDecider]（デバウンス＋ヒステリシス）に任せ、
     * 回転角が変わったときだけ Compose の状態を更新する。
     */
    private fun enableDreamRotationSensor() {
        if (rotationSensorRegistered) return
        val manager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        if (manager == null) {
            Log.w(TAG, "DreamRotation: SensorManager を取得できない")
            persistDreamRotationDiagnostics(effectiveRealSettings().allowLandscape)
            return
        }
        val sensor = rotationSensor
            ?: manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.also { rotationSensor = it }
            ?: manager.getDefaultSensor(Sensor.TYPE_GRAVITY)?.also { rotationSensor = it }
        if (sensor == null) {
            Log.w(TAG, "DreamRotation: 加速度・重力センサーが見つからない")
            persistDreamRotationDiagnostics(effectiveRealSettings().allowLandscape)
            return
        }
        rotationSensorName = sensor.name
        val listener = rotationSensorListener ?: object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val v = event.values
                rotationSensorCallbacks += 1
                onDreamRotationAngle(DreamAutoRotation.angleFromAcceleration(v[0], v[1], v[2]))
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }.also { rotationSensorListener = it }
        val registered = runCatching {
            manager.registerListener(
                listener,
                sensor,
                SensorManager.SENSOR_DELAY_UI,
                Handler(Looper.getMainLooper())
            )
        }.getOrDefault(false)
        rotationSensorRegistered = registered
        Log.i(
            TAG,
            "DreamRotation: センサー登録 ${if (registered) "成功" else "失敗"} " +
                "sensor=${sensor.name} type=${sensor.type}"
        )
        persistDreamRotationDiagnostics(effectiveRealSettings().allowLandscape)
    }

    /** v2.5.9: 傾きセンサーの購読を止める。何度呼んでも安全。 */
    private fun disableDreamRotationSensor() {
        if (!rotationSensorRegistered) return
        runCatching {
            (getSystemService(Context.SENSOR_SERVICE) as? SensorManager)
                ?.unregisterListener(rotationSensorListener)
        }
        rotationSensorRegistered = false
        Log.i(
            TAG,
            "DreamRotation: センサー解除 callbacks=$rotationSensorCallbacks " +
                "lastAngle=${dreamRotationDecider.lastAngle} rotation=$dreamSensorRotationDegrees"
        )
        persistDreamRotationDiagnostics(effectiveRealSettings().allowLandscape)
    }

    /** v2.5.9: センサーの角度をデバウンス付きで回転角へ。変わったときだけ状態を更新して記録する。 */
    private fun onDreamRotationAngle(angle: Int) {
        val degrees = dreamRotationDecider.onOrientationChanged(angle, SystemClock.elapsedRealtime())
        if (degrees != dreamSensorRotationDegrees) {
            dreamSensorRotationDegrees = degrees
            Log.i(TAG, "DreamRotation: angle=$angle → $degrees°")
            persistDreamRotationDiagnostics(effectiveRealSettings().allowLandscape)
        }
    }

    /** v2.5.9: いまの自動回転の状態を診断用に残す（次に設定の「診断」で読める）。 */
    private fun persistDreamRotationDiagnostics(allowLandscape: Boolean) {
        runCatching {
            DreamRotationDiagnostics.save(
                this,
                DreamRotationSnapshot(
                    updatedAtMs = System.currentTimeMillis(),
                    allowLandscape = allowLandscape,
                    sensorRegistered = rotationSensorRegistered,
                    sensorName = rotationSensorName,
                    callbacks = rotationSensorCallbacks,
                    lastAngle = dreamRotationDecider.lastAngle,
                    rotationDegrees = dreamSensorRotationDegrees,
                    windowWidthPx = dreamWindowWidthPx,
                    windowHeightPx = dreamWindowHeightPx,
                    appliedDegrees = DreamAutoRotation.effectiveRotationDegrees(
                        dreamSensorRotationDegrees,
                        allowLandscape,
                        dreamWindowWidthPx,
                        dreamWindowHeightPx
                    )
                )
            )
        }
    }

    private fun applyWindowOrientation(allowLandscape: Boolean) {
        val allow = allowLandscape
        val wanted = if (allow) {
            ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR
        } else {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
        val current = window?.attributes ?: return
        if (current.screenOrientation == wanted) return
        current.screenOrientation = wanted
        window?.attributes = current
    }
}

private const val TAG = "ChargeDreamService"

/** v2.1.2: 本番 DreamService で時間帯ごとのレイアウトを解決するための「0:00 からの分」。 */
private fun currentMinuteOfDayForDream(): Int {
    val cal = Calendar.getInstance()
    return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
}
