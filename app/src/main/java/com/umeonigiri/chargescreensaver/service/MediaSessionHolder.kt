package com.umeonigiri.chargescreensaver.service

import android.app.ActivityOptions
import android.app.Notification
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.util.Log
import android.view.KeyEvent
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import com.umeonigiri.chargescreensaver.data.LayoutLibraryCodec
import com.umeonigiri.chargescreensaver.data.LayoutRepository
import com.umeonigiri.chargescreensaver.data.ProfileLayoutPlanCodec
import com.umeonigiri.chargescreensaver.data.SettingsRepository
import com.umeonigiri.chargescreensaver.data.referencedNotificationAdmission
import com.umeonigiri.chargescreensaver.notifications.Chronometer
import com.umeonigiri.chargescreensaver.notifications.IncomingNotification
import com.umeonigiri.chargescreensaver.notifications.InstalledAppsLoader
import com.umeonigiri.chargescreensaver.notifications.MessageNotificationCenter
import com.umeonigiri.chargescreensaver.notifications.MessageNotificationFilter
import com.umeonigiri.chargescreensaver.notifications.MessageNotificationFormatter
import com.umeonigiri.chargescreensaver.notifications.NotificationDeduplicator
import com.umeonigiri.chargescreensaver.notifications.NotificationPreferences
import com.umeonigiri.chargescreensaver.notifications.NotificationPreferencesStorage
import com.umeonigiri.chargescreensaver.notifications.NotificationProfileRules
import com.umeonigiri.chargescreensaver.notifications.SenderIconLoader
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.math.roundToInt

object MediaSessionHolder {
    private val _state = MutableStateFlow(MediaInfoState())
    val state: StateFlow<MediaInfoState> = _state.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private var appContext: Context? = null
    private var mediaSessionManager: MediaSessionManager? = null
    private var activeController: MediaController? = null
    private var listenerComponent: ComponentName? = null
    private var initialized = false

    /**
     * v1.3.2: 通知に付いてくる `MediaSession.Token` から作ったコントローラー。
     *
     * `MediaSessionManager.getActiveSessions()` は、通知リスナーが接続し直している間や
     * APK を上書きインストールした直後に `SecurityException` になることがある。
     * その間はセッション一覧が取れず「表示だけ残って操作が届かない」状態になるため、
     * 再生中のアプリが自分で出している通知のトークンから直接コントローラーを作って使う。
     * トークンからの `MediaController` は通知リスナー権限だけで作れ、transportControls も使える。
     */
    private val tokenControllers = LinkedHashMap<String, MediaController>()
    private var lastTokenPackage: String? = null

    /** トークンから作ったコントローラーの保持数上限。 */
    private const val MAX_TOKEN_CONTROLLERS = 4

    /** ポーリングの最短間隔（ミリ秒）。コールバックが主で、これは取りこぼしの保険。 */
    private const val POLL_MIN_INTERVAL_MS = 4_000L

    /** リスナーの繋ぎ直しを頼む最短間隔（ミリ秒）。 */
    private const val REBIND_MIN_INTERVAL_MS = 15_000L

    private const val TAG = "ChargeClockMedia"

    /** transportControls を送ってから、状態が変わったかを確かめるまでの待ち。 */
    private const val VERIFY_FIRST_MS = 700L

    /** メディアキーを送り直したあと、もう一度確かめるまでの待ち。 */
    private const val VERIFY_RETRY_MS = 700L

    /**
     * 再生／一時停止を送ってから、最初に状態を読むまでの待ち（v1.3.4）。
     * 向きを決めたメディアキーは直後に送るので、コントローラー操作より早く読める。
     */
    private const val PLAY_PAUSE_FIRST_MS = 350L

    /**
     * 再生／一時停止のあと、状態を見続ける間隔と回数（v1.3.4）。
     * Apple Music は `PlaybackState` を返し直すまで1秒以上かかることがあり、
     * 700ms で「効かず」と決めると、実は効いていた操作を重ねて送ってしまう。
     */
    private const val PLAY_PAUSE_CHECK_MS = 400L
    private const val PLAY_PAUSE_MAX_CHECKS = 5

    /** 再生／一時停止を、この手数まで試したら諦める（診断ログ用）。 */
    private const val PLAY_PAUSE_MAX_STEPS = 4

    /** セッションの状態を読めなかったときに、読み直すまでの待ち。 */
    private const val VERIFY_READ_AGAIN_MS = 400L

    /** 状態を読み直す回数の上限（これを超えたら経路を進める）。 */
    private const val MAX_READ_RETRIES = 2

    /** シークを送ってから位置を確かめるまでの待ち（診断ログ用・v1.3.6）。 */
    private const val SEEK_FIRST_MS = 800L

    /**
     * v2.5.22: シャッフル・リピートを送ったあと、実状態（customActions の icon）を読み直すまでの待ち。
     * `onPlaybackStateChanged` のコールバックが遅い・来ないアプリでも、左端ボタンの表示が
     * 実際のアイコンの状態に追従できるようにするための保険。
     */
    private val MODE_STATE_REFRESH_DELAYS_MS = longArrayOf(300L, 900L, 2000L)

    /** v2.5.22: 送信後の実状態読み直し用。 */
    private val modeStateRefreshRunnable = Runnable { updateFromController() }

    /** 送った操作が効いたかを確かめるための予約。 */
    private var pendingCommand: PendingCommand? = null

    private val verifyRunnable = Runnable { verifyLastCommand() }

    /** シーク後に、位置が反映されたかを診断ログに残すための控え（v1.3.6）。 */
    private data class SeekReport(val targetMs: Long, val sentAtElapsedMs: Long)

    private var seekReport: SeekReport? = null

    /**
     * シークのあと、位置が反映されたかを一度だけ読んで診断ログに残す（v1.3.6）。
     * 読み直すだけで、送り直しも表示の巻き戻しもしない。
     */
    private val seekReportRunnable = Runnable {
        val report = seekReport ?: return@Runnable
        seekReport = null
        val playback = runCatching { activeController?.playbackState }.getOrNull() ?: return@Runnable
        val playing = playback.state == PlaybackState.STATE_PLAYING ||
            playback.state == PlaybackState.STATE_BUFFERING
        val positionMs = PlaybackSeek.extrapolatedPositionMs(
            basePositionMs = playback.position,
            playing = playing,
            speed = playback.playbackSpeed,
            lastUpdateElapsedMs = playback.lastPositionUpdateTime,
            nowElapsedMs = SystemClock.elapsedRealtime()
        )
        val elapsed = SystemClock.elapsedRealtime() - report.sentAtElapsedMs
        val effective = MediaControlPlanner.seekTookEffectAfter(
            requestedMs = report.targetMs,
            actualMs = positionMs,
            elapsedSinceRequestMs = elapsed,
            playing = playing
        )
        MediaControlLog.record(
            if (effective) {
                "シーク OK ${positionMs / 1000}s"
            } else {
                "シーク: 位置の反映待ち（実測 ${positionMs / 1000}s・再送なし）"
            }
        )
        runCatching { captureDiagnostics() }
    }

    /** 操作の送信段階。効かなかったら次の段階へ進む。 */
    private enum class CommandStage {
        /** 取り直したセッションの transportControls に送った。 */
        SEND,

        /** 向きを決めたメディアキー（PLAY / PAUSE / NEXT / PREVIOUS）を送った。 */
        KEY_ABSOLUTE,

        /** メディア通知の再生／一時停止ボタン（PendingIntent）を送った。 */
        NOTIFICATION
    }

    /**
     * 送った操作と、その確認のために覚えておく値（v1.3.3）。
     * 効かなかったときに進む段階（[stage]）を持つ。
     * v1.3.6: シークは確認せずに送りっぱなしにしたので、シーク用の値は持たない。
     */
    private data class PendingCommand(
        val command: MediaCommand,
        /** その操作で目指す再生状態（再生したいなら true）。 */
        val wantPlaying: Boolean,
        /** 操作対象のアプリ。表示していた曲のアプリにだけ送る。 */
        val packageName: String,
        val titleBefore: String,
        val positionBeforeMs: Long,
        val playingBefore: Boolean,
        val stage: CommandStage,
        /** 状態を確かめた回数。 */
        val checks: Int = 0,
        /** 状態を読み直した回数。 */
        val readRetries: Int = 0,
        /** 再生／一時停止で試す手の並び（v1.3.4）。 */
        val steps: List<PlayPauseStep> = emptyList(),
        /** いま送った手の位置（[steps] の添字）。 */
        val stepIndex: Int = 0,
        /** メディアキーで送り直した回数（v1.9.12。曲送りの上限に使う）。 */
        val keyRetries: Int = 0
    )

    /** セッションから読み直した、いまの状態。 */
    private data class SessionSnapshot(
        val found: Boolean,
        val playing: Boolean,
        val title: String,
        val positionMs: Long,
        val state: Int
    )

    private var lastPollElapsedMs = 0L
    private var lastRebindRequestElapsedMs = 0L

    /** ジャケット画像の最大辺（px）。デコード時間とメモリを抑える。 */
    private const val MAX_ART_SIDE_PX = 480

    /**
     * 曲が変わった直後にジャケットだけが遅れて届くケースを取りに行く間隔。
     * メタデータ再通知が来ないアプリでも、この範囲で自然に埋まる。
     */
    private val artRetryDelaysMs = longArrayOf(80L, 220L, 450L, 900L, 1_600L)

    private var artRetryAttempt = 0
    private var artRetryKey: String? = null
    private var artRetryPending = false

    /**
     * v2.5.8: 曲が変わってから「ジャケットが無い曲」と確定するまでの猶予。
     * 曲キーが変わった時刻を覚えておき、猶予のあいだは albumArtPending を true にして
     * 画面が直前のジャケットの色を保てるようにする（曲切替の暗転・旧色フラッシュ対策）。
     */
    private var artGraceKey: String? = null
    private var artGraceStartedElapsedMs = 0L

    /**
     * アルバムアートのデコード結果キャッシュ。
     * v1.0.12: アートが null のまま固定しない（後から届くアートを取り直す）。
     */
    private val albumArtCache = AlbumArtCache<Bitmap> {
        !it.isRecycled && it.width > 0 && it.height > 0
    }

    private val artRetryRunnable = Runnable {
        // v2.3.18: 再試行のときは、失敗済みの画像も含めてバックグラウンド取得をやり直す。
        updateFromController(scheduleArtRetries = false, allowArtRetry = true)
        if (_state.value.albumArt == null) {
            postNextArtRetry()
            // v2.3.3: 再試行を使い切ったら「ジャケット未取得」を確定させ、色の待機を終える。
            if (!artRetryPending) updateFromController(scheduleArtRetries = false)
        } else {
            artRetryPending = false
        }
    }

    private val sessionsChangedListener =
        MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
            mainHandler.post { bindController(controllers) }
        }

    /**
     * v2.3.18: コントローラーごとに専用のコールバックを作り、送信元を確実に識別する。
     * 差し替え直後に古いコントローラーの onSessionDestroyed が遅れて届いても、
     * 新しい現役コントローラー（[activeController]）は消さない。
     */
    private fun registerControllerCallback(controller: MediaController) {
        val callback = object : MediaController.Callback() {
            override fun onPlaybackStateChanged(state: PlaybackState?) {
                if (activeController !== controller) return
                updateFromController(scheduleArtRetries = true)
            }

            override fun onMetadataChanged(metadata: MediaMetadata?) {
                if (activeController !== controller) return
                updateFromController(scheduleArtRetries = true)
            }

            override fun onSessionDestroyed() {
                handleSessionDestroyed(controller)
            }
        }
        activeCallback = callback
        runCatching { controller.registerCallback(callback, mainHandler) }
    }

    /**
     * v2.3.18: セッション破棄の通知（[destroyed] から）を処理する。
     *
     *  - トークン由来の控え（[tokenControllers]）からは、その送信元のコントローラーだけを外す。
     *  - すでに別のコントローラーへ差し替わっている場合は、新しい現役を消さずに何もしない。
     */
    private fun handleSessionDestroyed(destroyed: MediaController) {
        val destroyedToken = runCatching { destroyed.sessionToken }.getOrNull()
        val removed = tokenControllers.entries.removeAll { (_, controller) ->
            controller === destroyed ||
                (destroyedToken != null && runCatching { controller.sessionToken == destroyedToken }.getOrDefault(false))
        }
        if (removed && tokenControllers.keys.lastOrNull() != lastTokenPackage) {
            lastTokenPackage = tokenControllers.keys.lastOrNull()
        }
        val current = activeController ?: return
        val sameToken = destroyedToken != null &&
            runCatching { current.sessionToken == destroyedToken }.getOrDefault(false)
        if (current !== destroyed && !sameToken) {
            // 送信元はすでに差し替え済みの古いコントローラー。新しい現役は残す。
            return
        }
        val callback = activeCallback
        if (callback != null) {
            runCatching { current.unregisterCallback(callback) }
        }
        activeController = null
        activeCallback = null
        controllerCallbackOwnerPackage = null
        artTracker.invalidate()
        cancelArtRetries()
        updateFromController()
    }

    private var controllerCallbackOwnerPackage: String? = null
    private var activeCallback: MediaController.Callback? = null

    /** v2.3.18: アルバムアートの非同期取得（バックグラウンドデコード・縮小）の管理。 */
    private val artTracker = AlbumArtRequestTracker()
    private val artExecutor = Executors.newFixedThreadPool(2) { runnable ->
        Thread(runnable, "ChargeClock-ArtDecode").apply { isDaemon = true }
    }

    fun hasNotificationAccess(context: Context): Boolean {
        return NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)
    }

    /**
     * 通知に付いていた `MediaSession.Token` を覚えておく（v1.3.2）。
     * 通知リスナーからは、選んでいないアプリの通知でもトークンだけは受け取れる。
     */
    fun rememberMediaToken(token: MediaSession.Token?) {
        val token = token ?: return
        val context = appContext ?: return
        val existing = tokenControllers.values.firstOrNull { it.sessionToken == token }
        if (existing != null) {
            lastTokenPackage = existing.packageName
            return
        }
        val controller = runCatching { MediaController(context, token) }.getOrNull() ?: return
        val packageName = runCatching { controller.packageName }.getOrNull().orEmpty()
        tokenControllers[packageName] = controller
        lastTokenPackage = packageName
        // 念のため上限を決めておく（通知を出すアプリが多い端末で増え続けない）
        while (tokenControllers.size > MAX_TOKEN_CONTROLLERS) {
            val oldest = tokenControllers.keys.firstOrNull { it != lastTokenPackage } ?: break
            tokenControllers.remove(oldest)
        }
        Log.d(TAG, "token controller ready: $packageName")

        // まだ操作対象を掴めていない（＝セッション一覧が取れていない）ときだけ、すぐ採用する。
        if (activeController == null) {
            adoptTokenController(controller)
            updateFromController()
        }
    }

    /** トークン由来のコントローラーを操作対象にする。 */
    private fun adoptTokenController(controller: MediaController) {
        unregisterController()
        activeController = controller
        controllerCallbackOwnerPackage = runCatching { controller.packageName }.getOrNull()
        registerControllerCallback(controller)
    }

    /** 生きているトークン由来のコントローラーを返す（直近に通知が来たものを優先）。 */
    private fun liveTokenController(): MediaController? {
        val ordered = lastTokenPackage?.let { last ->
            listOfNotNull(tokenControllers[last]) + tokenControllers.values.filter { it !== tokenControllers[last] }
        } ?: tokenControllers.values.toList()
        for (controller in ordered) {
            val alive = runCatching { controller.playbackState != null }.getOrDefault(false)
            val metadata = runCatching { controller.metadata != null }.getOrDefault(false)
            if (alive || metadata) return controller
        }
        return null
    }

    fun init(context: Context) {
        val appContext = context.applicationContext
        this.appContext = appContext
        if (!initialized) {
            mediaSessionManager =
                appContext.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
            listenerComponent =
                ComponentName(appContext, MediaNotificationListenerService::class.java)
            // v1.3.4: 「このアプリはキーのほうが届く」という学習を読み込む。
            PlaybackRouteMemory.init(appContext)
            initialized = true
        }
        // v1.8.2: 再生統計（at Music）の観測先をこのアプリへ向ける。
        AtMusicMonitor.attach(appContext)
        refresh(appContext)
    }

    fun refresh(context: Context, forceRebind: Boolean = false) {
        val appContext = context.applicationContext
        this.appContext = appContext
        val hasPerm = hasNotificationAccess(appContext)
        if (!hasPerm) {
            // v2.3.18: 権限を失ったら、コントローラー・トークン控え・待機コマンド・タイマーまで全部捨てる。
            clearAllSessionState(hasPermission = false)
            return
        }

        val manager = mediaSessionManager ?: return
        val component = listenerComponent ?: return

        try {
            manager.removeOnActiveSessionsChangedListener(sessionsChangedListener)
            manager.addOnActiveSessionsChangedListener(sessionsChangedListener, component, mainHandler)
            val controllers = manager.getActiveSessions(component)
            lastPollElapsedMs = SystemClock.elapsedRealtime()
            if (controllers.isEmpty() && !MediaNotificationListenerService.isConnected) {
                // 繋がっていないのに一覧が空なら、上書きインストール直後などで
                // リスナーがシステムから外れている可能性がある。繋ぎ直しを頼む。
                // （繋がっているときは、単に再生中の音楽が無いだけなので何もしない）
                requestListenerRebind(component)
            }
            bindController(controllers, force = forceRebind)
        } catch (_: SecurityException) {
            // v1.2.3: 権限はあるのに一覧が取れないのは、上書きインストール直後などで
            // リスナーがまだ繋がっていないだけのことがある。ここで表示を消すと
            // 「音楽が出たり消えたり」するので、繋ぎ直しを頼んで今の表示は保つ。
            requestListenerRebind(component)
            if (activeController == null) {
                // v1.3.2: 一覧が取れないときは、通知のトークンから作ったコントローラーへ切り替える。
                liveTokenController()?.let { adoptTokenController(it) }
            }
            if (activeController == null) {
                _state.value = MediaInfoState(hasPermission = true, isActive = false)
            }
        }
    }

    /**
     * 一定間隔でのみ再取得する軽いポーリング。
     * 再生・停止・曲変更は MediaController のコールバックで届くので、
     * これはセッションの出現・消滅を取りこぼしたときの保険。
     */
    fun poll(context: Context) {
        val appContext = context.applicationContext
        if (!hasNotificationAccess(appContext)) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastPollElapsedMs < POLL_MIN_INTERVAL_MS) return
        lastPollElapsedMs = now

        val manager = mediaSessionManager ?: return
        val component = listenerComponent ?: return
        try {
            val controllers = manager.getActiveSessions(component)
            // 権限はあるのに空、しかもリスナーが繋がっていないなら、繋ぎ直しを頼む。
            // （上書きインストール直後はこの状態になりやすい）
            if (controllers.isEmpty() && !MediaNotificationListenerService.isConnected) {
                requestListenerRebind(component)
            }
            bindController(controllers)
        } catch (_: SecurityException) {
            requestListenerRebind(component)
            if (activeController == null) {
                liveTokenController()?.let { adoptTokenController(it) }
            }
        }
    }

    /** リスナーの繋ぎ直しを頼む。連続で呼ばないよう間引く。 */
    private fun requestListenerRebind(component: ComponentName) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastRebindRequestElapsedMs < REBIND_MIN_INTERVAL_MS) return
        lastRebindRequestElapsedMs = now
        runCatching { NotificationListenerService.requestRebind(component) }
    }

    /**
     * 操作対象のセッションを選ぶ（v1.2.3）。
     *
     * 以前は「再生中か」「メタデータがあるか」だけで先頭を選んでいたため、
     * 曲名だけ持つ操作できないセッション（ウィジェット系・Cast・終了済みセッション）を
     * 掴むと、表示は出るのにボタンが効かなかった。
     * 実際に再生操作を受け付けるセッションを優先する。
     */
    private fun bindController(controllers: List<MediaController>?, force: Boolean = false) {
        val list = controllers.orEmpty()
        // 曲名も操作も無い空セッションは、選んでも何も出来ないので外す。
        val candidates = candidatesOf(list).filter { MediaSessionSelection.isDisplayable(it) }
        val best = MediaSessionSelection.select(candidates)
        var chosen = best?.let { list.getOrNull(it.order) }

        // v1.3.2: セッション一覧が取れない（リスナー切断・権限の取り直し中など）ときは、
        // 通知のトークンから作ったコントローラーを使い続ける。ここで諦めると、
        // 「表示は出ているのにボタンが効かない」無反応の状態になる。
        if (chosen == null) {
            chosen = liveTokenController()
        }

        // v1.3.6: v1.3.3〜v1.3.5 は「一覧を取り直すたびに新しいコントローラーへ差し替える」
        // ようにしていたが、これだと4秒ごとの poll でも毎回作り直すことになり、シークの
        // 送信元が常に「作りたての使い捨てコントローラー」になっていた。
        // v1.2.0〜v1.2.1 でシークができていたときは、通知リスナーの接続時に掴んで
        // コールバックを登録したコントローラーをそのまま使い続けていた。
        // 同じセッション（トークン一致）でまだ状態を読めるなら使い続け、状態を読めない
        // （死んでいる）ときだけ差し替える。上書きインストール直後だけは force で作り直す。
        val current = activeController
        val sameSession = chosen != null && current != null &&
            runCatching { chosen.sessionToken == current.sessionToken }.getOrDefault(false)
        val keepCurrent = SessionBinding.shouldKeepCurrent(
            force = force,
            hasChosen = chosen != null,
            sameSession = sameSession,
            currentAlive = isControllerAlive(current)
        )
        if (!keepCurrent) {
            unregisterController()
            activeController = chosen
            controllerCallbackOwnerPackage = packageNameOf(chosen)
            if (chosen != null) registerControllerCallback(chosen)
            if (chosen != null) {
                Log.d(
                    TAG,
                    "bind ${packageNameOf(chosen)} status=${best?.status} " +
                        "capabilities=${best?.capabilities}"
                )
            }
        }
        updateFromController()
    }

    private fun candidatesOf(controllers: List<MediaController>): List<MediaSessionCandidate> =
        controllers.mapIndexed { index, controller -> candidateOf(controller, index) }

    private fun statusOf(playback: PlaybackState?): MediaPlaybackStatus {
        val state = playback?.state ?: return MediaPlaybackStatus.NONE
        return when (state) {
            PlaybackState.STATE_NONE -> MediaPlaybackStatus.NONE
            PlaybackState.STATE_PLAYING -> MediaPlaybackStatus.PLAYING
            PlaybackState.STATE_BUFFERING -> MediaPlaybackStatus.BUFFERING
            PlaybackState.STATE_PAUSED -> MediaPlaybackStatus.PAUSED
            PlaybackState.STATE_STOPPED -> MediaPlaybackStatus.STOPPED
            else -> MediaPlaybackStatus.OTHER
        }
    }

    /** `PlaybackState.actions` を、そのままテストできる真偽値へ分解する。 */
    private fun capabilitiesOf(playback: PlaybackState?): MediaCapabilities =
        MediaControlPlanner.decodeActions(
            actions = playback?.actions ?: 0L,
            playBit = PlaybackState.ACTION_PLAY,
            pauseBit = PlaybackState.ACTION_PAUSE,
            toggleBit = PlaybackState.ACTION_PLAY_PAUSE,
            nextBit = PlaybackState.ACTION_SKIP_TO_NEXT,
            previousBit = PlaybackState.ACTION_SKIP_TO_PREVIOUS,
            seekBit = PlaybackState.ACTION_SEEK_TO
        )

    private fun unregisterController() {
        val current = activeController
        val callback = activeCallback
        if (current != null && callback != null) {
            runCatching { current.unregisterCallback(callback) }
        }
        activeController = null
        activeCallback = null
        controllerCallbackOwnerPackage = null
        // v2.3.18: 実行中の古いアート取得結果が次のセッションに適用されないようにする。
        artTracker.invalidate()
    }

    /**
     * v2.3.18: 権限喪失・リスナー切断のときに、セッション関連の状態をすべて片付ける。
     *
     * コントローラーとコールバックに加えて、通知トークンから作った控え・待機中の操作確認・
     * シーク診断のタイマー・ジャケットの取得状態まで確実に消す。
     */
    private fun clearAllSessionState(hasPermission: Boolean) {
        unregisterController()
        cancelArtRetries()
        albumArtCache.clear()
        artTracker.invalidate()
        tokenControllers.clear()
        lastTokenPackage = null
        controllerCallbackOwnerPackage = null
        activeCallback = null
        pendingCommand = null
        seekReport = null
        mainHandler.removeCallbacks(verifyRunnable)
        mainHandler.removeCallbacks(seekReportRunnable)
        mainHandler.removeCallbacks(modeStateRefreshRunnable)
        resetArtGrace()
        _playerModes.value = PlayerModeState()
        _state.value = MediaInfoState(hasPermission = hasPermission, isActive = false)
    }

    /**
     * v2.3.18: 通知リスナーがシステムから切断されたときの完全クリーンアップ。
     * 権限が残っていても、古いトークンコントローラーや確認タイマーを持ち越さない。
     */
    fun onListenerDisconnected() {
        val hasPerm = appContext?.let { hasNotificationAccess(it) } ?: false
        clearAllSessionState(hasPermission = hasPerm)
    }

    /**
     * そのコントローラーがまだ生きているか（状態を読めるか）を確かめる（v1.3.6）。
     * 死んだコントローラーは最後に読めた値をそのまま返すことがあるので、
     * null が返るかどうかで見分ける。
     */
    private fun isControllerAlive(controller: MediaController?): Boolean =
        controller != null && runCatching {
            controller.playbackState != null || controller.metadata != null
        }.getOrDefault(false)

    private fun updateFromController(
        scheduleArtRetries: Boolean = false,
        allowArtRetry: Boolean = false
    ) {
        val controller = activeController
        if (controller == null) {
            albumArtCache.clear()
            artTracker.invalidate()
            cancelArtRetries()
            resetArtGrace()
            // v2.5.22: セッションが消えたら、実状態の判定も持ち越さない。
            if (_playerModes.value != PlayerModeState()) {
                _playerModes.value = PlayerModeState()
            }
            _state.value = _state.value.copy(
                hasPermission = true,
                isActive = false,
                albumArtPending = false
            )
            // v1.8.2: セッションが消えたので、at Music の数えている分を締める。
            AtMusicMonitor.onMediaState(_state.value)
            return
        }

        val metadata = runCatching { controller.metadata }.getOrNull()
        val playback = runCatching { controller.playbackState }.getOrNull()

        // v1.3.3: セッションを取り直した直後のコントローラーは、まだ状態を返せないことがある。
        // そのときに表示を消すと、曲名が一瞬消えて戻るので、直前の表示をそのまま維持する。
        if (metadata == null && playback == null && _state.value.isActive) {
            return
        }

        // v2.5.22: セッションの更新（曲切替・通知操作・Apple Music 本体や標準プレーヤーでの切替）の
        //   たびに、customActions の icon からシャッフル・リピートの実状態を読み直して
        //   左端ボタンの表示を同期する。
        if (playback != null) {
            updatePlayerModesFromPlayback(packageNameOf(controller), playback)
        }

        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: ""
        val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
            ?: ""
        val artKey = artKeyOf(metadata, title, artist)
        // v2.3.18: ジャケットのデコード・コピー・縮小はバックグラウンドで行い、
        //   メインスレッドではキャッシュ済みの結果を参照するだけにする。
        // v2.5.8: 曲切替の途中でメタデータが一瞬 null / 空になってもキャッシュを消さない
        //   （曲キーが違えば参照されないし、元の曲に戻ったときも再デコードせず即座に使える）。
        val nowElapsedMs = SystemClock.elapsedRealtime()
        if (artKey != artGraceKey) {
            artGraceKey = artKey
            artGraceStartedElapsedMs = nowElapsedMs
        }
        val artStamp = metadata?.let { artStampTokenOf(it) }
        val exactArt = if (artKey != null) albumArtCache.peek(artKey, artStamp) else null
        // 同じ曲で画像だけ差し替わった場合も、取得が終わるまでは前のアートを見せてちらつきを防ぐ。
        val art = exactArt ?: if (artKey != null) albumArtCache.peekKey(artKey) else null
        val artRequest = artTracker.update(
            key = artKey,
            stamp = artStamp,
            hasCachedArt = exactArt != null,
            allowRetry = allowArtRetry
        )
        if (artRequest != null && metadata != null) {
            requestArtDecode(artRequest, metadata)
        }

        if (art != null) {
            cancelArtRetries()
        } else if (artKey != null && (scheduleArtRetries || artRetryKey != artKey)) {
            // v2.5.8: 定期的な poll で新しい曲を先に見つけた場合も、取りこぼさないよう
            //   リトライのバーストを始める（以前は scheduleArtRetries=true のときだけだった）。
            startArtRetryBurst(artKey)
        }

        val duration = metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L
        val mediaId = metadata?.getString(MediaMetadata.METADATA_KEY_MEDIA_ID).orEmpty()
        val pos = playback?.position?.coerceAtLeast(0L) ?: 0L
        val speed = playback?.playbackSpeed ?: 1f
        val updateTime = playback?.lastPositionUpdateTime?.takeIf { it > 0L }
            ?: SystemClock.elapsedRealtime()
        val isPlaying = playback?.state == PlaybackState.STATE_PLAYING ||
            playback?.state == PlaybackState.STATE_BUFFERING
        val isActive = title.isNotBlank() &&
            playback?.state != PlaybackState.STATE_NONE &&
            playback?.state != PlaybackState.STATE_STOPPED

        val next = MediaInfoState(
            hasPermission = true,
            isActive = isActive,
            packageName = packageNameOf(controller),
            actions = playback?.actions ?: 0L,
            title = title,
            artist = artist,
            albumArt = art,
            isPlaying = isPlaying,
            playingStrict = playback?.state == PlaybackState.STATE_PLAYING,
            positionMs = pos,
            durationMs = duration,
            playbackSpeed = if (speed > 0f) speed else 1f,
            lastPositionUpdateElapsedMs = updateTime,
            mediaId = mediaId,
            // v2.3.3: ジャケットだけが遅れて届く曲切替のあいだ true（色を直前のジャケットのまま保つ）。
            // v2.3.18: 非同期取得の進行中も待機中として扱う。
            // v2.5.8: 曲が変わってから猶予のあいだも待機中とみなし、一瞬の null で
            //   アンビエントが暗転して前の曲の色が戻る現象を防ぐ。
            albumArtPending = AlbumArtPendingPolicy.isPending(
                hasArt = art != null,
                hasArtKey = artKey != null,
                mediaActive = isActive,
                inFlight = artTracker.isInFlight(artKey, artStamp) || artTracker.isInFlightForKey(artKey),
                retryWaiting = artRetryPending && artRetryKey == artKey,
                withinGrace = nowElapsedMs - artGraceStartedElapsedMs < AlbumArtPendingPolicy.GRACE_MS
            )
        )
        // 同じ内容のときは流さない（2秒ごとのポーリングで再コンポーズさせない）
        if (next != _state.value) {
            _state.value = next
        }
        // v1.8.2: 再生統計（at Music）は、この状態の更新を合図に1秒ティックを回す。
        AtMusicMonitor.onMediaState(next)
    }

    /**
     * 曲を一意に決めるキー。アートのデコードを曲が変わったときだけに絞るために使う。
     * メディア ID を持つアプリではそれも混ぜて、別曲の取り違えを防ぐ。
     */
    private fun artKeyOf(metadata: MediaMetadata?, title: String, artist: String): String? {
        if (metadata == null) return null
        return buildString {
            append(title).append('|').append(artist).append('|')
            append(metadata.getString(MediaMetadata.METADATA_KEY_ALBUM)).append('|')
            append(metadata.getLong(MediaMetadata.METADATA_KEY_DURATION)).append('|')
            append(metadata.getLong(MediaMetadata.METADATA_KEY_TRACK_NUMBER)).append('|')
            append(metadata.getString(MediaMetadata.METADATA_KEY_MEDIA_ID))
        }
    }

    /**
     * v2.3.18: 元画像の同一性を表す文字列（スタンプ）を作る。
     *
     * Bitmap は参照そのものだと `MediaController.metadata` の読み直しで別インスタンスになるため、
     * 寸法・メモリ量・画素形式・密度で同じ画像かを見分ける。URI は値をそのまま使う。
     */
    private fun artStampTokenOf(metadata: MediaMetadata): String? {
        val bitmapKeys = arrayOf(
            MediaMetadata.METADATA_KEY_ALBUM_ART,
            MediaMetadata.METADATA_KEY_ART,
            MediaMetadata.METADATA_KEY_DISPLAY_ICON
        )
        for (key in bitmapKeys) {
            val bitmap = runCatching { metadata.getBitmap(key) }.getOrNull()
            if (bitmap != null && !bitmap.isRecycled && bitmap.width > 0 && bitmap.height > 0) {
                return "bitmap:${bitmap.width}x${bitmap.height}:${bitmap.allocationByteCount}:${bitmap.config}:${bitmap.density}"
            }
        }
        val uriKeys = arrayOf(
            MediaMetadata.METADATA_KEY_ALBUM_ART_URI,
            MediaMetadata.METADATA_KEY_ART_URI,
            MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI
        )
        for (key in uriKeys) {
            val uri = runCatching { metadata.getString(key) }.getOrNull()
            if (!uri.isNullOrBlank()) return "uri:$uri"
        }
        return null
    }

    /**
     * v2.3.18: ジャケットのデコード・コピー・縮小をバックグラウンドで実行する。
     * 完了後に送り主（コントローラーの世代）がまだ最新の曲かを確かめ、古い結果は捨てる。
     */
    private fun requestArtDecode(request: AlbumArtRequestTracker.Request, metadata: MediaMetadata) {
        val context = appContext?.applicationContext
        artExecutor.execute {
            val decoded = runCatching { decodeArt(metadata, context) }.getOrNull()
            mainHandler.post {
                artTracker.complete(request, success = decoded != null)
                // 曲が変わっていた・権限を失っていた等の古い結果は上書きしない。
                if (!artTracker.isCurrent(request)) return@post
                if (decoded != null) {
                    albumArtCache.store(request.key, request.stamp, decoded)
                }
                updateFromController(scheduleArtRetries = false)
            }
        }
    }

    /**
     * v2.3.18: メタデータからジャケットを取り出す（バックグラウンドスレッド専用）。
     * Bitmap が無ければ URI からも読む。Bitmap 経路は最大辺 [MAX_ART_SIDE_PX] 以下に縮小した
     * 自前のコピーだけを返し、コピーできない場合は他アプリ所有の Bitmap を保持せず null にする。
     */
    private fun decodeArt(metadata: MediaMetadata, context: Context?): Bitmap? {
        val bitmapKeys = arrayOf(
            MediaMetadata.METADATA_KEY_ALBUM_ART,
            MediaMetadata.METADATA_KEY_ART,
            MediaMetadata.METADATA_KEY_DISPLAY_ICON
        )
        for (key in bitmapKeys) {
            val bitmap = runCatching { metadata.getBitmap(key) }.getOrNull()
            if (bitmap != null && !bitmap.isRecycled && bitmap.width > 0 && bitmap.height > 0) {
                return ownCopy(bitmap)
            }
        }

        val uriKeys = arrayOf(
            MediaMetadata.METADATA_KEY_ALBUM_ART_URI,
            MediaMetadata.METADATA_KEY_ART_URI,
            MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI
        )
        for (key in uriKeys) {
            val uri = runCatching { metadata.getString(key) }.getOrNull()
            if (uri.isNullOrBlank()) continue
            decodeArtFromUri(context, uri)?.let { return it }
        }
        return null
    }

    /**
     * アプリが渡してくる Bitmap は、あとでアプリ側に recycle されることがある。
     * v2.3.18: 最大辺 [MAX_ART_SIDE_PX] へ縮小した自前の ARGB_8888 コピーだけを返す。
     * コピーに失敗したときは null（元の Bitmap は保持しない）。
     */
    private fun ownCopy(bitmap: Bitmap): Bitmap? = runCatching {
        val srcWidth = bitmap.width
        val srcHeight = bitmap.height
        if (srcWidth <= 0 || srcHeight <= 0 || bitmap.isRecycled) return@runCatching null
        val maxSide = maxOf(srcWidth, srcHeight)
        val scaled = if (maxSide > MAX_ART_SIDE_PX) {
            val ratio = MAX_ART_SIDE_PX.toFloat() / maxSide
            Bitmap.createScaledBitmap(
                bitmap,
                (srcWidth * ratio).roundToInt().coerceAtLeast(1),
                (srcHeight * ratio).roundToInt().coerceAtLeast(1),
                true
            )
        } else {
            bitmap
        }
        val independent = if (scaled === bitmap) {
            bitmap.copy(Bitmap.Config.ARGB_8888, false)
        } else if (scaled.config != Bitmap.Config.ARGB_8888) {
            val argb = scaled.copy(Bitmap.Config.ARGB_8888, false)
            scaled.recycle()
            argb
        } else {
            scaled
        }
        independent?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }
    }.getOrNull()?.takeIf { !it.isRecycled }

    /** ART_URI / DISPLAY_ICON_URI だけを渡すアプリ向けのフォールバック。 */
    private fun decodeArtFromUri(context: Context?, uriString: String): Bitmap? {
        val resolver = context?.contentResolver ?: return null
        return runCatching {
            val uri = Uri.parse(uriString)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_ART_SIDE_PX) {
                sample *= 2
            }
            val options = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
                ?: return@runCatching null
            scaleDownToMaxSide(decoded)
        }.getOrNull()?.takeIf { !it.isRecycled && it.width > 0 && it.height > 0 }
    }

    /** v2.3.18: inSampleSize だけでは最大辺が 480px を超える場合があるので、さらに縮小する。 */
    private fun scaleDownToMaxSide(bitmap: Bitmap): Bitmap {
        val maxSide = maxOf(bitmap.width, bitmap.height)
        if (maxSide <= MAX_ART_SIDE_PX) return bitmap
        val ratio = MAX_ART_SIDE_PX.toFloat() / maxSide
        return runCatching {
            val scaled = Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * ratio).roundToInt().coerceAtLeast(1),
                (bitmap.height * ratio).roundToInt().coerceAtLeast(1),
                true
            )
            if (scaled !== bitmap) bitmap.recycle()
            scaled
        }.getOrDefault(bitmap)
    }

    /**
     * アートが null のまま届いた直後だけ、短い間隔で数回取りに行く。
     * 2段階更新の2回目を取りこぼしても、ここで拾える。
     */
    private fun startArtRetryBurst(key: String) {
        if (artRetryPending && artRetryKey == key) return
        artRetryKey = key
        artRetryAttempt = 0
        artRetryPending = true
        postNextArtRetry()
    }

    private fun postNextArtRetry() {
        mainHandler.removeCallbacks(artRetryRunnable)
        if (artRetryAttempt >= artRetryDelaysMs.size) {
            artRetryPending = false
            return
        }
        val delayMs = artRetryDelaysMs[artRetryAttempt]
        artRetryAttempt++
        mainHandler.postDelayed(artRetryRunnable, delayMs)
    }

    private fun cancelArtRetries() {
        artRetryPending = false
        artRetryAttempt = 0
        artRetryKey = null
        mainHandler.removeCallbacks(artRetryRunnable)
    }

    /** v2.5.8: ジャケット待機の猶予タイマーをリセットする。 */
    private fun resetArtGrace() {
        artGraceKey = null
        artGraceStartedElapsedMs = 0L
    }

    /**
     * 再生 / 一時停止（v1.2.3 → v1.3.4）。
     *
     * v1.3.2 までは「掴んでいる [activeController]」へ pause()/play() を送っていた。
     * ところが `MediaController` は、掴んでいるセッションが死んでいても最後に読めた
     * 再生状態・曲名をそのまま返すことがあり、その場合画面は正しいのに操作だけが
     * どこにも届かない（押しても無反応）状態になる。
     *
     * v1.3.3 では押されるたびにセッション一覧を取り直し、いま表示している曲を出している
     * セッションを選んで、新しいコントローラーで送るようにした。
     *
     * v1.3.4: 向きを「押した瞬間に読み直した状態」で決め、向きを決めたメディアキーを
     * コントローラー操作と同時に送る（Apple Music が外部コントローラーの play/pause を
     * 捨てるため）。詳しい経緯は [sendPlayPause]。
     */
    fun togglePlayPause() {
        val current = _state.value
        val snapshot = freshSnapshot(current)
        val playingNow = if (snapshot.found) snapshot.playing else null
        // v1.3.4: 向きは「押した瞬間に読み直した実際の再生状態」で決める。画面の ▶／⏸ は
        // コールバックが途切れると古いままなので、それで決めると再生中に「再生」を送ってしまい、
        // 何も起きない（＝押しても反応しない）ように見える。
        val wantPlaying = PlayPauseDecision.wantPlaying(
            sessionPlaying = playingNow,
            notificationPauseButton = MediaNotificationActions.hasPauseButton(current.packageName),
            fallbackPlaying = current.isPlaying
        )
        if (snapshot.found) {
            _state.value = current.copy(
                isPlaying = snapshot.playing,
                positionMs = snapshot.positionMs,
                lastPositionUpdateElapsedMs = SystemClock.elapsedRealtime()
            )
        }
        MediaControlLog.record(
            "押下: 画面=" + (if (current.isPlaying) "再生中" else "停止中") +
                " / 実測=" + (playingNow?.let { if (it) "再生中" else "停止中" } ?: "読めず")
        )
        sendPlayPause(wantPlaying, snapshot)
    }

    /**
     * 再生位置を移動する（v1.2.0 準拠 / v1.3.6）。
     *
     * 呼んだ直後はカードの位置が古いままなので、状態を楽観的に更新して
     * バーが指を離した位置から戻って見えないようにする。
     * 実際の位置は、アプリからの playbackState の更新で追って正しくなる。
     */
    fun seekTo(positionMs: Long) {
        val state = _state.value
        val target = PlaybackSeek.targetMs(positionMs, state.durationMs)
        // v1.3.6: v1.2.0〜v1.2.1 でシークができていたときと同じ送り方に戻す。
        // 宛先は、通知リスナーの接続時から保持している（コールバック登録済みの）
        // [activeController] 1つだけ。`transportControls.seekTo(target)` を1回だけ送る。
        // 押すたびに `getActiveSessions()` から作り直したり、同じアプリの複数セッションへ
        // 同じ要求をまとめて送ったりはしない（Apple Music はそれを無視する）。
        var controller = activeController
        var refetched = false
        if (!isControllerAlive(controller)) {
            // 掴んでいるコントローラーが無い・死んでいる（上書きインストール直後など）ときだけ、
            // その場で一度取り直して、新しいコントローラーへ1回送る。送り直しはしない。
            refreshControllerNow()
            controller = activeController
            refetched = controller != null
        }
        var errorName: String? = null
        val sent = controller != null && runCatching {
            controller.transportControls.seekTo(target)
        }.onFailure { errorName = it.javaClass.simpleName }.isSuccess

        if (state.isActive) {
            _state.value = state.copy(
                positionMs = target,
                lastPositionUpdateElapsedMs = SystemClock.elapsedRealtime()
            )
        }
        MediaControlLog.record(
            "シーク ${target / 1000}s → " + when {
                controller == null -> "セッションなし"
                sent -> packageNameOf(controller) + if (refetched) " (取り直して送信)" else " (送信)"
                else -> packageNameOf(controller) + " (失敗 ${errorName ?: "?"})"
            }
        )
        // 送った直後はカードの位置が古いままなので、上の楽観的な更新で指を離した位置に
        // 留まらせる。実際の位置は、アプリからの playbackState で追って正しくなる。
        // 再送も、表示を実位置へ戻す動きもしない（v1.2.0 と同じ。実際には効いているのに
        // 「効かず」と誤判定してバーが戻る原因になっていた）。
        // 診断パネル用に、反映されたかどうかだけを一度確かめて残す。
        pendingCommand = null
        mainHandler.removeCallbacks(verifyRunnable)
        seekReport = SeekReport(targetMs = target, sentAtElapsedMs = SystemClock.elapsedRealtime())
        mainHandler.removeCallbacks(seekReportRunnable)
        mainHandler.postDelayed(seekReportRunnable, SEEK_FIRST_MS)
    }

    fun skipToNext() {
        sendSkip(MediaCommand.NEXT)
    }

    fun skipToPrevious() {
        sendSkip(MediaCommand.PREVIOUS)
    }

    // ---- シャッフル・リピート（v2.5.18 → v2.5.20） -----------------------------

    private val _playerModes = MutableStateFlow(PlayerModeState())

    /** v2.5.18: 最後に送ったシャッフル・リピートの状態（画面のボタンのハイライト用）。 */
    val playerModes: StateFlow<PlayerModeState> = _playerModes.asStateFlow()

    /** v2.5.20: シャッフル・リピートを1回のタップで送った結果。 */
    private data class ModeSendOutcome(
        /** 成功したルート。全ルート失敗なら null。 */
        val route: PlayerModeRoute?,
        /** 診断ログ用の説明（成功時は送った内容、失敗時は試した内容と理由）。 */
        val detail: String,
        /** 画面のハイライトを楽観更新してよいか（送信成功かつ実際に切り替わった見込み）。 */
        val updateHighlight: Boolean
    ) {
        val sent: Boolean get() = route != null
    }

    /**
     * v2.5.20 → v2.5.21: シャッフル／リピートを、アプリが公開している手段の優先順で1回だけ送る。
     *
     * 優先順位（[MediaModeControl.planPlayerModeSend]）：
     *  1. MediaStyle 通知の「シャッフル」/「リピート」ボタンの `PendingIntent` をそのまま送る
     *     （Android 標準のメディアプレーヤーがボタンを押したときと完全に同じ経路）。
     *     v2.5.20 の実機確認で customActions のトグルは例外なしで「成功」と記録されるのに
     *     Apple Music に反映されなかったため、v2.5.21 では通知ボタンを最優先にした。
     *  2. 通知ボタンが無い、または送信が例外になったときだけ `PlaybackState.customActions` の
     *     トグル用アクション（Apple Music の SHUFFLE / REPEAT）を `sendCustomAction(action, null)`。
     *  3. 最後の受け皿として従来の SET_SHUFFLE_MODE / SET_REPEAT_MODE（compat）。
     *  成功した時点で止めるので二重送信にはならない。
     */
    private fun dispatchPlayerMode(
        kind: PlayerModeKind,
        target: MediaController,
        playback: PlaybackState?,
        pkg: String,
        nextCompatMode: Int
    ): ModeSendOutcome {
        val customActions = runCatching { playback?.customActions }.getOrNull().orEmpty()
        val entries = modeActionEntries(pkg, playback)
        val actions = runCatching { playback?.actions ?: 0L }.getOrDefault(0L)
        val notificationIntent = MediaNotificationActions.modeIntentFor(pkg, kind)
        val plan = MediaModeControl.planPlayerModeSend(
            kind = kind,
            entries = entries,
            actions = actions,
            hasNotificationButton = notificationIntent != null
        )
        val failures = ArrayList<String>()
        for (route in plan.routesInOrder) {
            when (route) {
                PlayerModeRoute.CUSTOM_ACTION_TOGGLE -> {
                    val index = plan.customActionIndex ?: continue
                    val action = customActions.getOrNull(index) ?: continue
                    val actionName = entries.getOrNull(index)?.action.orEmpty()
                    val result = runCatching { target.transportControls.sendCustomAction(action, null) }
                    val error = result.exceptionOrNull()
                    if (error == null) {
                        return ModeSendOutcome(
                            route = route,
                            detail = "送信成功（customAction $actionName をトグル送信）",
                            updateHighlight = true
                        )
                    }
                    failures += "customAction 失敗(${error.javaClass.simpleName}: ${error.message ?: "メッセージなし"})"
                }

                PlayerModeRoute.NOTIFICATION_INTENT -> {
                    val intent = notificationIntent ?: continue
                    val intentKind = MediaNotificationActions.modeIntentKind(pkg, kind).ifEmpty { "種別不明" }
                    val result = sendModeNotificationIntent(intent, isActivityIntent = intentKind == "Activity")
                    val error = result.exceptionOrNull()
                    if (error == null) {
                        return ModeSendOutcome(
                            route = route,
                            detail = "送信成功（通知の「${kind.displayName}」ボタンを押下・$intentKind）",
                            updateHighlight = true
                        )
                    }
                    failures += "notificationIntent 失敗(${error.javaClass.simpleName}: ${error.message ?: "メッセージなし"})"
                }

                PlayerModeRoute.COMPAT_SET_MODE -> {
                    val actionName = MediaModeControl.compatActionName(kind)
                    val argKey = MediaModeControl.compatArgumentKey(kind)
                    val extras = Bundle().apply { putInt(argKey, nextCompatMode) }
                    val result = runCatching {
                        target.transportControls.sendCustomAction(actionName, extras)
                    }
                    val error = result.exceptionOrNull()
                    val supported = when (kind) {
                        PlayerModeKind.SHUFFLE -> MediaModeControl.supportsShuffle(actions)
                        PlayerModeKind.REPEAT -> MediaModeControl.supportsRepeat(actions)
                    }
                    if (error == null) {
                        val note = if (supported) "対応ビットあり" else "非対応の可能性（対応ビットなし）"
                        return ModeSendOutcome(
                            route = route,
                            detail = "送信成功（$actionName・$note）",
                            updateHighlight = supported
                        )
                    }
                    failures += "compatSet 失敗(${error.javaClass.simpleName}: ${error.message ?: "メッセージなし"})"
                }
            }
        }
        return ModeSendOutcome(
            route = null,
            detail = "送れず（" + failures.joinToString(" → ").ifEmpty { "送る手段なし" } + "）",
            updateHighlight = false
        )
    }

    /**
     * v2.5.21: 通知ボタンの `PendingIntent` を送る。
     *
     * Android 14（API 34）以降のバックグラウンドからの PendingIntent 送信制限では、
     * Activity の PendingIntent は `ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED` を
     * 付けないと起動が抑えられることがあるため、Activity のときだけ options を渡す。
     * Broadcast / Service の PendingIntent は通常どおり `send()` でよい。
     */
    private fun sendModeNotificationIntent(intent: PendingIntent, isActivityIntent: Boolean): Result<Unit> =
        runCatching {
            val context = appContext
            if (isActivityIntent && context != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val options = ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    )
                    .toBundle()
                intent.send(context, 0, null, null, null, null, options)
            } else {
                intent.send()
            }
            Unit
        }

    /**
     * v2.5.22: 再生中アプリのシャッフルを切り替える。
     *
     * まず MediaStyle 通知の「シャッフル」ボタンの PendingIntent を送り、無い／失敗時だけ
     * PlaybackState.customActions の独自トグル（Apple Music の SHUFFLE）→ 従来の compat へ落とす。
     *
     * v2.5.22: `PlaybackState.customActions` の `icon` から実状態（ON/OFF）が分かるときは、
     * それを基準に次の値を決め、送信後は楽観的に反転させずにセッション更新（と短時間の
     * 読み直し）で実際のアイコンの状態に追従させる。実状態が不明なアプリだけ、従来どおり
     * 送信成功時に楽観更新する（仮トグル）。
     */
    fun toggleShuffle() {
        val state = _state.value
        val target = commandTargets(state).firstOrNull()
        val pkg = target?.let { packageOf(it) } ?: state.packageName
        if (target == null) {
            MediaControlLog.record("シャッフル → セッションなし")
            return
        }
        val playback = runCatching { target.playbackState }.getOrNull()
        // 押した瞬間のセッションから実状態を読み直してから、次の値を決める。
        updatePlayerModesFromPlayback(pkg, playback)
        val prev = _playerModes.value
        val actualKnown = prev.shuffleIsActual
        val currentOn = prev.shuffleEnabled
        val nextOn = MediaModeControl.nextShuffleOn(currentOn)
        val nextMode = MediaModeControl.nextShuffleMode(currentOn)
        val outcome = dispatchPlayerMode(PlayerModeKind.SHUFFLE, target, playback, pkg, nextMode)
        val label = "シャッフル ${if (nextOn) "オン" else "オフ"}"
        val routeName = outcome.route?.logNameFor(PlayerModeKind.SHUFFLE)
        val beforeText = if (actualKnown) {
            "判定前の実状態=${MediaModeControl.shuffleActualLabel(prev.shuffleActual)}（${prev.shuffleEvidence.ifBlank { "根拠なし" }}）"
        } else {
            "実状態=不明（仮トグル）"
        }
        MediaControlLog.record(
            "$label → $pkg [ルート=${routeName ?: "なし"}] ${outcome.detail}（$beforeText）"
        )
        MediaOperationDiagnostics.recordLeftButton(
            "$label(mode=$nextMode) → $pkg / ルート=${routeName ?: "なし"} / 結果=${outcome.detail} / $beforeText"
        )
        if (actualKnown) {
            // 実状態が取得できている間は、画面の表示を勝手に反転させない（実状態と逆にしない）。
            // セッションが更新されたら updateFromController → updatePlayerModesFromPlayback が
            // 新しいアイコンを読み、表示が実状態に追従する。
            scheduleModeStateRefresh()
        } else if (outcome.updateHighlight) {
            _playerModes.value = prev.copy(
                packageName = pkg,
                shuffleEnabled = nextOn
            )
        }
    }

    /**
     * v2.5.18 → v2.5.22: 再生中アプリのリピートを切り替える。
     * シャッフルと同じく通知の「リピート」ボタンの PendingIntent を最優先し、
     * 無い／失敗時だけ customActions のトグル（REPEAT）→ compat へ落とす。
     * 実状態（OFF/ALL/ONE）が分かるときは表示を実状態に任せ、送信後は再読込で追従させる。
     */
    fun cycleRepeat() {
        val state = _state.value
        val target = commandTargets(state).firstOrNull()
        val pkg = target?.let { packageOf(it) } ?: state.packageName
        if (target == null) {
            MediaControlLog.record("リピート → セッションなし")
            return
        }
        val playback = runCatching { target.playbackState }.getOrNull()
        updatePlayerModesFromPlayback(pkg, playback)
        val prev = _playerModes.value
        val actualKnown = prev.repeatIsActual
        val currentMode = prev.repeatMode
        val nextMode = MediaModeControl.nextRepeatMode(currentMode)
        val outcome = dispatchPlayerMode(PlayerModeKind.REPEAT, target, playback, pkg, nextMode)
        val label = MediaModeControl.repeatLabel(nextMode)
        val routeName = outcome.route?.logNameFor(PlayerModeKind.REPEAT)
        val beforeText = if (actualKnown) {
            "判定前の実状態=${MediaModeControl.repeatActualLabel(prev.repeatActual)}（${prev.repeatEvidence.ifBlank { "根拠なし" }}）"
        } else {
            "実状態=不明（仮トグル）"
        }
        MediaControlLog.record(
            "$label → $pkg [ルート=${routeName ?: "なし"}] ${outcome.detail}（$beforeText）"
        )
        MediaOperationDiagnostics.recordLeftButton(
            "$label(mode=$nextMode) → $pkg / ルート=${routeName ?: "なし"} / 結果=${outcome.detail} / $beforeText"
        )
        if (actualKnown) {
            scheduleModeStateRefresh()
        } else if (outcome.updateHighlight) {
            _playerModes.value = prev.copy(
                packageName = pkg,
                repeatMode = nextMode
            )
        }
    }

    /**
     * v2.5.22: PlaybackState.customActions を、アイコンID・解決したリソース名つきの一覧にする。
     * リソース名は `PackageManager.getResourcesForApplication(pkg).getResourceEntryName(resId)`
     * で解決し、取れない場合は空のまま（既知IDフォールバックは [MediaModeControl] 側で行う）。
     */
    private fun modeActionEntries(pkg: String, playback: PlaybackState?): List<MediaModeControl.ModeActionEntry> {
        val customActions = runCatching { playback?.customActions }.getOrNull().orEmpty()
        return customActions.map { action ->
            val iconId = runCatching { action.icon }.getOrDefault(0)
            MediaModeControl.ModeActionEntry(
                action = runCatching { action.action }.getOrNull().orEmpty(),
                name = runCatching { action.name?.toString() }.getOrNull().orEmpty(),
                iconId = iconId,
                iconName = resourceEntryName(pkg, iconId)
            )
        }
    }

    /** v2.5.22: アイコンリソース名の解決結果の控え（同じIDを何度もPackageManagerに聞かない）。 */
    private val iconNameCache = HashMap<String, String>()

    /**
     * v2.5.22: リソースIDからアイコンのリソース名（例: `shuffle_on`）を解決する。
     * 取れないとき（未インストール・リソースが隠れている・IDが0など）は空文字。
     */
    private fun resourceEntryName(pkg: String, resId: Int): String {
        if (pkg.isEmpty() || resId == 0) return ""
        val key = "$pkg#$resId"
        iconNameCache[key]?.let { return it }
        val context = appContext ?: return ""
        val name = runCatching {
            context.packageManager.getResourcesForApplication(pkg).getResourceEntryName(resId)
        }.getOrNull().orEmpty()
        if (name.isNotEmpty()) {
            if (iconNameCache.size > 256) iconNameCache.clear()
            iconNameCache[key] = name
        }
        return name
    }

    /**
     * v2.5.22: セッションの PlaybackState から、シャッフル・リピートの実状態を判定して
     * [playerModes] へ反映する。
     *
     *  - 実状態が分かった項目は、画面表示（`shuffleEnabled` / `repeatMode`）を実状態に合わせる。
     *  - 分からない項目は、同じパッケージなら直前の表示（仮トグル）をそのまま残す。
     *  - 別のパッケージに替わったときは、仮トグルも初期値（オフ・オフ）から始める。
     */
    private fun updatePlayerModesFromPlayback(pkg: String, playback: PlaybackState?) {
        val prevRaw = _playerModes.value
        val samePackage = pkg.isNotEmpty() && prevRaw.packageName == pkg
        val prev = if (samePackage) prevRaw else PlayerModeState(packageName = pkg)
        if (playback == null) {
            val reset = prev.copy(
                shuffleActual = ShuffleActualState.UNKNOWN,
                repeatActual = RepeatActualState.UNKNOWN,
                shuffleEvidence = "",
                repeatEvidence = ""
            )
            if (reset != prevRaw) _playerModes.value = reset
            return
        }
        val entries = modeActionEntries(pkg, playback)
        val shuffleVerdict = MediaModeControl.resolveShuffleState(entries, pkg)
        val repeatVerdict = MediaModeControl.resolveRepeatState(entries, pkg)
        val next = prev.copy(
            packageName = pkg,
            shuffleActual = shuffleVerdict.state,
            repeatActual = repeatVerdict.state,
            shuffleEvidence = shuffleVerdict.evidence,
            repeatEvidence = repeatVerdict.evidence,
            shuffleEnabled = when (shuffleVerdict.state) {
                ShuffleActualState.ON -> true
                ShuffleActualState.OFF -> false
                ShuffleActualState.UNKNOWN -> prev.shuffleEnabled
            },
            repeatMode = when (repeatVerdict.state) {
                RepeatActualState.ALL -> MediaModeControl.REPEAT_MODE_ALL
                RepeatActualState.ONE -> MediaModeControl.REPEAT_MODE_ONE
                RepeatActualState.OFF -> MediaModeControl.REPEAT_MODE_NONE
                RepeatActualState.UNKNOWN -> prev.repeatMode
            }
        )
        if (next != prevRaw) _playerModes.value = next
    }

    /** v2.5.22: 送信後の実状態読み直しを予約する（コールバックが来なかったときの保険）。 */
    private fun scheduleModeStateRefresh() {
        mainHandler.removeCallbacks(modeStateRefreshRunnable)
        for (delayMs in MODE_STATE_REFRESH_DELAYS_MS) {
            mainHandler.postDelayed(modeStateRefreshRunnable, delayMs)
        }
    }

    // ---- 操作の送信（v1.3.3） ------------------------------------------------

    /**
     * 操作の宛先にするセッションを、取り直した一覧から選ぶ。
     *
     * 画面に出している曲のアプリ（パッケージ）が分かっているときは、そのアプリの
     * セッションだけに送る（別アプリの再生を止めてしまわないため）。
     * 分からないとき（通知のトークンから掴んだときなど）だけ、いちばん優先度の高い1つ。
     */
    private fun commandTargets(state: MediaInfoState): List<MediaController> {
        val pool = allControllers()
        if (pool.isEmpty()) return listOfNotNull(activeController)
        val candidates = pool.mapIndexed { index, controller -> candidateOf(controller, index) }
            .filter { MediaSessionSelection.isDisplayable(it) }
        if (candidates.isEmpty()) return emptyList()
        val ordered = MediaSessionSelection.rankForCommand(candidates, state.packageName, state.title)
        val sameApp = ordered.filter {
            state.packageName.isNotEmpty() && it.packageName == state.packageName
        }
        val chosen = when {
            sameApp.isNotEmpty() -> sameApp
            // 表示中のアプリが分からない（通知のトークンから掴んだときなど）だけ、
            // いちばん優先度の高い1つに送る。分かっているのに無いときは、
            // 別アプリの再生を止めてしまわないよう何も選ばない。
            state.packageName.isEmpty() -> ordered.take(1)
            else -> emptyList()
        }
        return chosen.mapNotNull { pool.getOrNull(it.order) }
    }

    /**
     * 再生／一時停止を、宛先と手順を決めて送る（v1.3.4）。
     *
     * v1.3.3 までは「transportControls へ送って 700ms 待つ」を必ず最初に行っていた。
     * Apple Music はこれを捨てるので、押してから1.4秒以上なにも起きず、
     * そのあいだに別の操作をすると往復する。宣言された操作を見て手順を選び、
     * 向きを決めたメディアキーは待たずに送る。
     */
    private fun sendPlayPause(wantPlaying: Boolean, snapshot: SessionSnapshot) {
        val state = _state.value
        val label = if (wantPlaying) "再生" else "一時停止"
        val targets = commandTargets(state)
        val capabilities = targets.firstOrNull()
            ?.let { controller -> capabilitiesOf(runCatching { controller.playbackState }.getOrNull()) }
            ?: MediaCapabilities.ALL
        val steps = MediaControlPlanner.playPauseSteps(
            wantPlaying = wantPlaying,
            capabilities = capabilities,
            preferKeys = PlaybackRouteMemory.prefersKeys(state.packageName)
        ).take(PLAY_PAUSE_MAX_STEPS)
        val pending = PendingCommand(
            command = MediaCommand.TOGGLE,
            wantPlaying = wantPlaying,
            packageName = state.packageName,
            titleBefore = state.title,
            positionBeforeMs = state.positionMs,
            playingBefore = if (snapshot.found) snapshot.playing else state.isPlaying,
            stage = CommandStage.SEND,
            steps = steps
        )
        pendingCommand = pending
        MediaControlLog.record(
            "$label → " + if (targets.isEmpty()) {
                "セッションなし（キーで送る）"
            } else {
                targets.joinToString { packageOf(it) }
            }
        )
        runPlayPauseStep(pending, 0)
    }

    /**
     * [index] 番目の手を送り、結果を確かめる予約をする（v1.3.4）。
     * どの手も「同じ向き」の操作なので、重なっても往復しない。
     */
    private fun runPlayPauseStep(pending: PendingCommand, index: Int) {
        val label = if (pending.wantPlaying) "再生" else "一時停止"
        val step = pending.steps.getOrNull(index)
        if (step == null) {
            finish("$label 効かず（${pending.steps.size}手試した）")
            return
        }
        val targets = commandTargets(_state.value)
        var detail = ""
        when (step) {
            PlayPauseStep.Transport -> {
                var sent = false
                var error: String? = null
                for (controller in targets) {
                    runCatching {
                        if (pending.wantPlaying) controller.transportControls.play()
                        else controller.transportControls.pause()
                    }.onSuccess { sent = true }.onFailure { error = it.javaClass.simpleName }
                }
                detail = "コントローラー" + when {
                    sent -> "送信"
                    error != null -> "失敗($error)"
                    else -> "宛先なし"
                }
            }

            is PlayPauseStep.TransportAndKey -> {
                val controllerSent = targets.isNotEmpty() && targets.all { controller ->
                    runCatching {
                        if (pending.wantPlaying) controller.transportControls.play()
                        else controller.transportControls.pause()
                    }.isSuccess
                }
                val keySent = dispatchMediaKey(step.key)
                detail = "${step.key.label()}キー" + (if (keySent) "" else "(送れず)") +
                    "＋コントローラー" + (if (controllerSent) "" else "(×)")
            }

            is PlayPauseStep.Key -> {
                val sent = dispatchMediaKey(step.key)
                detail = "${step.key.label()}キー" + if (sent) " 送信" else " 送れず"
            }

            PlayPauseStep.Notification -> {
                val error = sendNotificationButton(pending.packageName, pending.wantPlaying)
                detail = "通知ボタン" + if (error == null) " 押した" else " 失敗($error)"
            }
        }
        pendingCommand = pending.copy(stepIndex = index, checks = 0, readRetries = 0)
        MediaControlLog.record("$label: $detail" + if (index == 0) "" else "（再試行）")
        scheduleVerify(if (index == 0) PLAY_PAUSE_FIRST_MS else VERIFY_RETRY_MS)
    }

    private fun sendSkip(command: MediaCommand) {
        val label = if (command == MediaCommand.NEXT) "次へ" else "前へ"
        val state = _state.value
        val targets = commandTargets(state)
        // v1.9.12: 同じアプリのセッションが複数見えることがある（ウィジェット系・通知から
        //   作ったコントローラー）。全部へ送ると曲が2回飛ぶので、**並びの先頭1つにだけ**送る。
        val target = targets.firstOrNull()
        val capabilities = target
            ?.let { controller -> capabilitiesOf(runCatching { controller.playbackState }.getOrNull()) }
            ?: MediaCapabilities.ALL
        val route = MediaControlPlanner.plan(command, capabilities, state.isPlaying)
        var sent = false
        if (route is ControlRoute.Transport && target != null) {
            sent = runCatching {
                if (command == MediaCommand.NEXT) target.transportControls.skipToNext()
                else target.transportControls.skipToPrevious()
            }.isSuccess
        }
        MediaControlLog.record(
            "$label → " + when {
                target == null -> "セッションなし"
                else -> "${packageOf(target)} (${if (sent) "送信" else "キーへ"})"
            }
        )
        val stage = if (route is ControlRoute.Transport && sent) {
            CommandStage.SEND
        } else {
            val key = if (command == MediaCommand.NEXT) MediaKey.NEXT else MediaKey.PREVIOUS
            dispatchMediaKey(key)
            CommandStage.KEY_ABSOLUTE
        }
        pendingCommand = PendingCommand(
            command = command,
            wantPlaying = state.isPlaying,
            packageName = state.packageName.ifEmpty { target?.let { packageOf(it) }.orEmpty() },
            titleBefore = state.title,
            positionBeforeMs = state.positionMs,
            playingBefore = state.isPlaying,
            stage = stage
        )
        scheduleVerify(VERIFY_FIRST_MS)
    }

    private fun scheduleVerify(delayMs: Long) {
        mainHandler.removeCallbacks(verifyRunnable)
        mainHandler.postDelayed(verifyRunnable, delayMs)
    }

    private fun finish(message: String) {
        MediaControlLog.record(message)
        pendingCommand = null
        mainHandler.removeCallbacks(verifyRunnable)
        // 診断パネルのセッション一覧も、操作のたびに更新しておく。
        runCatching { captureDiagnostics() }
    }

    /**
     * 送った操作が本当に効いたかを、状態の読み直しで確かめる（v1.3.3）。
     *
     * 読む相手は掴んでいるコントローラーではなく、毎回取り直したセッション。
     * 効いていなければ次の経路（メディアキー → 向きを決めたキー）へ進む。
     */
    private fun verifyLastCommand() {
        val pending = pendingCommand ?: return
        val snapshot = snapshotFor(pending.packageName, pending.titleBefore)
        when (pending.command) {
            MediaCommand.TOGGLE, MediaCommand.PLAY, MediaCommand.PAUSE ->
                verifyPlayPause(pending, snapshot)

            MediaCommand.NEXT, MediaCommand.PREVIOUS -> verifySkip(pending, snapshot)
            // v1.3.6: シークは送ったきりで、成否を見て送り直さない（[seekTo] を参照）。
            MediaCommand.SEEK -> Unit
        }
    }

    /**
     * 再生／一時停止が効いたかを確かめる（v1.3.3 → v1.3.4）。
     *
     * v1.3.3 までは「状態が変わったら OK」としていたため、向きは逆でも成功として
     * 記録していた（「再生 OK」と出ているのにユーザーには何も起きていない、の原因）。
     * v1.3.4 では「狙った向きになったか」だけを成功とする。
     * アプリの反映が遅いので、同じ手のまましばらく（約2秒）見続けてから次の手へ進む。
     */
    private fun verifyPlayPause(pending: PendingCommand, snapshot: SessionSnapshot) {
        val label = if (pending.wantPlaying) "再生" else "一時停止"
        if (snapshot.found && snapshot.playing == pending.wantPlaying) {
            PlaybackRouteMemory.noteResult(
                packageName = pending.packageName,
                step = pending.steps.getOrNull(pending.stepIndex) ?: PlayPauseStep.Transport,
                success = true
            )
            applySnapshot(snapshot)
            finish("$label OK")
            return
        }
        // 状態を読めなかっただけかもしれない。送り直す前に、もう一度だけ読む。
        if (!snapshot.found && pending.readRetries < MAX_READ_RETRIES) {
            pendingCommand = pending.copy(readRetries = pending.readRetries + 1)
            scheduleVerify(VERIFY_READ_AGAIN_MS)
            return
        }
        // アプリの反映が遅いことがあるので、同じ手のまましばらく見続ける。
        if (pending.checks < PLAY_PAUSE_MAX_CHECKS) {
            pendingCommand = pending.copy(checks = pending.checks + 1, readRetries = 0)
            scheduleVerify(PLAY_PAUSE_CHECK_MS)
            return
        }
        if (snapshot.found && snapshot.playing != pending.playingBefore) {
            // アプリ側の操作などで動いた。二重に送ると往復するので、ここで止める。
            applySnapshot(snapshot)
            finish("$label: 状態が逆に変化（${if (snapshot.playing) "再生中" else "停止中"}）")
            return
        }
        // 次の手へ。切り替えキー（PLAY_PAUSE）は二重に送ると往復するので、
        // 状態を読めているときだけ使う。
        var next = pending.stepIndex + 1
        while (next < pending.steps.size) {
            val step = pending.steps[next]
            if (!snapshot.found && step is PlayPauseStep.Key && step.key == MediaKey.PLAY_PAUSE) {
                next += 1
                continue
            }
            break
        }
        if (next >= pending.steps.size) {
            if (snapshot.found) applySnapshot(snapshot)
            finish(
                "$label 効かず（実測 " +
                    (if (!snapshot.found) "読めず" else if (snapshot.playing) "再生中" else "停止中") +
                    "・${pending.steps.size}手）"
            )
            return
        }
        val nextPending = pending.copy(stepIndex = next, checks = 0, readRetries = 0)
        pendingCommand = nextPending
        runPlayPauseStep(nextPending, next)
    }

    /**
     * メディア通知の「再生／一時停止」ボタンを押す（v1.3.3 → v1.3.4）。
     * 押せたら null、押せなかったら理由（ボタンなし・例外名）を返す。
     *
     * Android 14 以降は、背面からの `PendingIntent.send()` が Background Activity Launch の
     * 制限に当たることもあるため、例外を握りつぶさずに診断ログへ出す。
     */
    private fun sendNotificationButton(packageName: String, wantPlaying: Boolean): String? {
        val intent = MediaNotificationActions.intentFor(packageName, wantPlaying) ?: return "ボタンなし"
        return runCatching {
            intent.send()
            null
        }.getOrElse {
            Log.d(TAG, "notification button failed: ${it.javaClass.simpleName}")
            it.javaClass.simpleName
        }
    }

    private fun verifySkip(pending: PendingCommand, snapshot: SessionSnapshot) {
        val label = if (pending.command == MediaCommand.NEXT) "次へ" else "前へ"
        if (snapshot.found && MediaControlPlanner.trackChangeTookEffect(
                titleBefore = pending.titleBefore,
                titleAfter = snapshot.title,
                positionBeforeMs = pending.positionBeforeMs,
                positionAfterMs = snapshot.positionMs
            )
        ) {
            finish("$label OK")
            return
        }
        if (!snapshot.found && pending.readRetries < MAX_READ_RETRIES) {
            pendingCommand = pending.copy(readRetries = pending.readRetries + 1)
            scheduleVerify(VERIFY_READ_AGAIN_MS)
            return
        }
        if (pending.stage == CommandStage.SEND) {
            // v1.9.12: 送り直す前に、送った時と同じアプリのセッションがまだ見えているかを確かめる。
            //   別のアプリが再生を始めていると、メディアキーはそちらへ届いてしまう。
            val sameTarget = skipTargetStillActive(pending)
            if (!SkipRetryPlan.shouldRetryWithKey(
                    isSendStage = true,
                    keyRetries = pending.keyRetries,
                    sameTargetStillActive = sameTarget
                )
            ) {
                finish(
                    if (!sameTarget) "$label: 対象のセッションが変わったため送り直さない"
                    else "$label 効かず（送り直しの上限）"
                )
                return
            }
            val key = if (pending.command == MediaCommand.NEXT) MediaKey.NEXT else MediaKey.PREVIOUS
            val sent = dispatchMediaKey(key)
            MediaControlLog.record("$label: 効かず → メディアキー ${if (sent) "送信" else "送れず"}")
            pendingCommand = pending.copy(
                stage = CommandStage.KEY_ABSOLUTE,
                readRetries = 0,
                keyRetries = pending.keyRetries + 1
            )
            scheduleVerify(VERIFY_RETRY_MS)
            return
        }
        finish("$label 効かず")
    }

    /**
     * 曲送りの送り直し先が、送った時と同じアプリのセッションか（v1.9.12）。
     *
     * 画面に出ていたアプリが別のアプリに変わっているとき、または送ったアプリの
     * セッションがもう見えないときは「同じ対象ではない」と判断する。
     */
    private fun skipTargetStillActive(pending: PendingCommand): Boolean {
        val state = _state.value
        if (pending.packageName.isNotEmpty() && state.packageName.isNotEmpty() &&
            state.packageName != pending.packageName
        ) {
            return false
        }
        if (pending.packageName.isEmpty()) return true
        return allControllers().any { packageOf(it) == pending.packageName }
    }

    /**
     * いまのセッションの状態を、取り直したコントローラーから読む。
     * 表示中のアプリ・曲名に合うセッションを優先する。
     */
    private fun snapshotFor(packageName: String, title: String): SessionSnapshot {
        val pool = allControllers()
        if (pool.isNotEmpty()) {
            val candidates = pool.mapIndexed { index, controller -> candidateOf(controller, index) }
            val ordered = MediaSessionSelection.rankForCommand(candidates, packageName, title)
            val pick = ordered.firstOrNull {
                packageName.isNotEmpty() && it.packageName == packageName
            } ?: ordered.firstOrNull()
            val snapshot = snapshotOf(pick?.let { pool.getOrNull(it.order) })
            if (snapshot.found) return snapshot
        }
        return snapshotOf(activeController)
    }

    /** 押した瞬間の再生状態を、画面の値に依らずに読む（v1.3.4）。 */
    private fun freshSnapshot(state: MediaInfoState): SessionSnapshot =
        snapshotFor(state.packageName, state.title)

    /** 1つのコントローラーから、判定に要る値だけを読む。 */
    private fun snapshotOf(controller: MediaController?): SessionSnapshot {
        val playback = runCatching { controller?.playbackState }.getOrNull()
            ?: return SessionSnapshot(false, false, "", 0L, -1)
        val playing = playback.state == PlaybackState.STATE_PLAYING ||
            playback.state == PlaybackState.STATE_BUFFERING
        // v1.3.5: 生の `position` ではなく、更新時刻から進めた「いまの位置」で判定する。
        // Apple Music のように位置の基準をたまにしか更新しないアプリでは、生の値だと
        // シークが効いていても古い位置に見えて「効かず」と誤判定してしまう。
        val positionMs = PlaybackSeek.extrapolatedPositionMs(
            basePositionMs = playback.position,
            playing = playing,
            speed = playback.playbackSpeed,
            lastUpdateElapsedMs = playback.lastPositionUpdateTime,
            nowElapsedMs = SystemClock.elapsedRealtime()
        )
        return SessionSnapshot(
            found = true,
            playing = playing,
            title = titleOf(controller),
            positionMs = positionMs,
            state = playback.state
        )
    }

    /** 読めた状態を画面へ反映する（再生中フラグと再生位置の基準時刻）。 */
    private fun applySnapshot(snapshot: SessionSnapshot) {
        if (!snapshot.found) return
        val current = _state.value
        _state.value = current.copy(
            isPlaying = snapshot.playing,
            positionMs = snapshot.positionMs,
            lastPositionUpdateElapsedMs = SystemClock.elapsedRealtime()
        )
    }

    /**
     * 操作先にできるコントローラーを全部集める（v1.3.4）。
     *
     * `getActiveSessions()` の一覧と、通知のトークンから作ったコントローラーは、
     * 同じアプリでも別のセッションを指していることがある（ウィジェット系の表示専用セッションなど）。
     * どちらが実際に音を鳴らしているかは外から見分けられないので、同じトークンを除いて
     * 両方を宛先の候補にする。
     */
    private fun allControllers(): List<MediaController> {
        val pool = ArrayList<MediaController>()
        val seen = HashSet<MediaSession.Token>()
        for (controller in freshControllers().orEmpty() + liveTokenControllers()) {
            val token = runCatching { controller.sessionToken }.getOrNull()
            if (token != null && !seen.add(token)) continue
            pool.add(controller)
        }
        return pool
    }

    /**
     * 診断パネル用に、いま見えているセッションと通知ボタンを控える（v1.3.4）。
     * 次に「効かない」と言われたときに、どのセッションを見ていたかが一発で分かるようにする。
     */
    fun captureDiagnostics() {
        val controllers = allControllers()
        val rows = controllers.map { controller ->
            val playback = runCatching { controller.playbackState }.getOrNull()
            MediaControlDiagnostics.SessionRow(
                packageName = packageOf(controller),
                stateName = MediaControlDiagnostics.stateName(playback?.state),
                actions = describeMediaActions(playback?.actions ?: 0L),
                title = titleOf(controller),
                fromToken = tokenControllers.values.any { it === controller }
            )
        }
        MediaControlDiagnostics.update(rows, MediaNotificationActions.summaries())
        // v2.5.19: シャッフル・リピート診断用のスナップショットも取り直す。
        captureOperationDiagnostics(controllers)
    }

    /**
     * v2.5.19: 「メディア操作（シャッフル・リピート）診断」用に、生の `MediaController` から
     * 見えている playbackState・customActions・extras を控える。
     *
     * 読めない項目があっても止めず、読めなかったものは読めなかったという事実を残す。
     */
    private fun captureOperationDiagnostics(controllers: List<MediaController>) {
        val state = _state.value
        val active = activeController
        val activePackage = packageNameOf(active).ifBlank { state.packageName }
        val nowText = runCatching {
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.JAPAN).format(Date())
        }.getOrDefault("")
        val sessionRows = controllers.map { controller ->
            val pkg = packageOf(controller)
            val playbackResult = runCatching { controller.playbackState }
            val playback = playbackResult.getOrNull()
            val controllerExtrasResult = runCatching { controller.extras }
            val controllerExtras = controllerExtrasResult.getOrNull()
            val playbackExtrasResult = runCatching { playback?.extras }
            val playbackExtras = playbackExtrasResult.getOrNull()
            val customActionsResult = runCatching {
                playback?.customActions.orEmpty().map { action ->
                    val actionExtras = runCatching { action.extras }.getOrNull()
                    val iconId = runCatching { action.icon }.getOrDefault(0)
                    MediaOperationDiagnostics.CustomActionRow(
                        action = runCatching { action.action }.getOrNull().orEmpty(),
                        name = runCatching { action.name?.toString() }.getOrNull().orEmpty(),
                        extrasKeys = bundleKeys(actionExtras),
                        // v2.5.21: ON/OFF でアイコンが差し替わるアプリの手がかりにリソースIDも控える。
                        iconId = iconId,
                        // v2.5.22: 解決したアイコンリソース名も控える（例: shuffle_on）。
                        iconName = resourceEntryName(pkg, iconId)
                    )
                }
            }
            // v2.5.22: 実状態の判定結果と根拠（リソース名優先・Apple Music は既知IDも）。
            val modeEntries = modeActionEntries(pkg, playback)
            val shuffleVerdict = MediaModeControl.resolveShuffleState(modeEntries, pkg)
            val repeatVerdict = MediaModeControl.resolveRepeatState(modeEntries, pkg)
            val errors = listOfNotNull(
                playbackResult.exceptionOrNull()?.let { "playbackState: ${describeError(it)}" },
                controllerExtrasResult.exceptionOrNull()?.let { "controller.extras: ${describeError(it)}" },
                playbackExtrasResult.exceptionOrNull()?.let { "playbackState.extras: ${describeError(it)}" },
                customActionsResult.exceptionOrNull()?.let { "customActions: ${describeError(it)}" }
            )
            MediaOperationDiagnostics.SessionRow(
                packageName = pkg,
                stateCode = playback?.state ?: -1,
                actions = playback?.actions ?: 0L,
                customActions = customActionsResult.getOrDefault(emptyList()),
                controllerExtrasKeys = bundleKeys(controllerExtras),
                playbackExtrasKeys = bundleKeys(playbackExtras),
                shuffleRepeatExtras =
                    shuffleRepeatExtras(controllerExtras, "controller.extras") +
                        shuffleRepeatExtras(playbackExtras, "PlaybackState.extras"),
                fromToken = tokenControllers.values.any { it === controller },
                isActive = if (active != null) {
                    controller === active
                } else {
                    activePackage.isNotEmpty() && pkg == activePackage
                },
                readError = errors.takeIf { it.isNotEmpty() }?.joinToString(" / "),
                shuffleVerdict = shuffleVerdict.state,
                shuffleEvidence = shuffleVerdict.evidence,
                repeatVerdict = repeatVerdict.state,
                repeatEvidence = repeatVerdict.evidence
            )
        }
        MediaOperationDiagnostics.updateSnapshot(
            MediaOperationDiagnostics.Snapshot(
                capturedAtText = nowText,
                activePackage = activePackage,
                sessions = sessionRows
            )
        )
    }

    private fun describeError(error: Throwable): String =
        "${error.javaClass.simpleName}: ${error.message ?: "（メッセージなし）"}"

    /** Bundle のキーを読めるだけ読む（読めなければ空）。 */
    private fun bundleKeys(extras: Bundle?): List<String> =
        runCatching { extras?.keySet()?.sorted().orEmpty() }.getOrDefault(emptyList())

    /**
     * extras の中で名前に shuffle / repeat を含むキーを、"label.key = 値" の形で短く並べる。
     * 値は長すぎるものを切り、読めないものはその旨を出す。
     */
    @Suppress("DEPRECATION") // API 37 で Bundle.get は非推奨だが、型の分からない値を短く見せるだけなので使う。
    private fun shuffleRepeatExtras(extras: Bundle?, label: String): List<String> {
        if (extras == null) return emptyList()
        val keys = bundleKeys(extras).filter { key ->
            val lower = key.lowercase(Locale.US)
            lower.contains("shuffle") || lower.contains("repeat")
        }
        return keys.map { key ->
            val value = runCatching { extras.get(key)?.toString() ?: "null" }
                .getOrElse { "（読めず: ${it.javaClass.simpleName}）" }
            val short = if (value.length > 120) value.take(120) + "…" else value
            "$label.$key = $short"
        }
    }

    private fun candidateOf(controller: MediaController, index: Int): MediaSessionCandidate {
        val playback = runCatching { controller.playbackState }.getOrNull()
        return MediaSessionCandidate(
            packageName = packageOf(controller),
            status = statusOf(playback),
            capabilities = capabilitiesOf(playback),
            hasMetadata = runCatching { controller.metadata }.getOrNull() != null,
            order = index,
            title = titleOf(controller)
        )
    }

    /** セッション一覧を取り直す。取れない（権限の取り直し中など）ときは null。 */
    private fun freshControllers(): List<MediaController>? {
        val manager = mediaSessionManager ?: return null
        val component = listenerComponent ?: return null
        return try {
            manager.getActiveSessions(component)
        } catch (_: SecurityException) {
            requestListenerRebind(component)
            null
        }
    }

    /** 通知のトークンから作ったコントローラー（生きているものだけ）。 */
    private fun liveTokenControllers(): List<MediaController> {
        val alive = tokenControllers.values.filter { controller ->
            runCatching { controller.playbackState != null || controller.metadata != null }
                .getOrDefault(false)
        }
        val last = lastTokenPackage
        return if (last != null && tokenControllers[last] in alive) {
            listOfNotNull(tokenControllers[last]) + alive.filter { it !== tokenControllers[last] }
        } else {
            alive
        }
    }

    private fun packageNameOf(controller: MediaController?): String =
        runCatching { controller?.packageName }.getOrNull().orEmpty()

    private fun packageOf(controller: MediaController): String = packageNameOf(controller)

    private fun titleOf(controller: MediaController?): String =
        runCatching {
            controller?.metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
        }.getOrNull().orEmpty()

    /** その場でセッションを取り直して、操作対象を選び直す。 */
    private fun refreshControllerNow() {
        val controllers = freshControllers() ?: run {
            liveTokenController()?.let { adoptTokenController(it) }
            return
        }
        bindController(controllers)
    }

    /** AudioManager 経由でメディアキーを送る（ACTION_DOWN + ACTION_UP）。送れたかを返す。 */
    private fun dispatchMediaKey(key: MediaKey?): Boolean {
        val code = key?.let { keyCodeOf(it) } ?: return false
        val audioManager = appContext?.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            ?: return false
        val now = SystemClock.uptimeMillis()
        return runCatching {
            audioManager.dispatchMediaKeyEvent(
                KeyEvent(now, now, KeyEvent.ACTION_DOWN, code, 0)
            )
            audioManager.dispatchMediaKeyEvent(
                KeyEvent(now, now + 1L, KeyEvent.ACTION_UP, code, 0)
            )
            true
        }.getOrElse {
            // メディアキーを送る権限が無い端末では例外になる。握りつぶさずに記録しておく。
            Log.d(TAG, "media key failed: $key ${it.javaClass.simpleName}")
            MediaControlLog.record("メディアキー送れず: ${it.javaClass.simpleName}")
            false
        }
    }

    private fun keyCodeOf(key: MediaKey): Int = when (key) {
        MediaKey.PLAY -> KeyEvent.KEYCODE_MEDIA_PLAY
        MediaKey.PAUSE -> KeyEvent.KEYCODE_MEDIA_PAUSE
        MediaKey.PLAY_PAUSE -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        MediaKey.NEXT -> KeyEvent.KEYCODE_MEDIA_NEXT
        MediaKey.PREVIOUS -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
    }
}
