package com.umeonigiri.chargescreensaver.service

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

data class MediaInfoState(
    val hasPermission: Boolean = false,
    val isActive: Boolean = false,
    /** いま表示している曲を出しているアプリ。操作の宛先を選ぶのに使う（v1.3.3）。 */
    val packageName: String = "",
    /** そのセッションが宣言している操作（`PlaybackState.actions`）。診断用（v1.3.3）。 */
    val actions: Long = 0L,
    val title: String = "",
    val artist: String = "",
    val albumArt: Bitmap? = null,
    val isPlaying: Boolean = false,
    /**
     * v1.8.2: バッファリングを含めず、`STATE_PLAYING` のときだけ true。
     * at Music の再生時間は「実際に音が進んだ分」だけ数えたいので、
     * 表示用の [isPlaying]（バッファリングも再生中として扱う）とは分ける。
     */
    val playingStrict: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val playbackSpeed: Float = 1f,
    val lastPositionUpdateElapsedMs: Long = 0L,
    /** v2.2.6: MediaSession の安定した mediaId（METADATA_KEY_MEDIA_ID。無ければ空）。曲の識別に使う。 */
    val mediaId: String = "",
    /**
     * v2.3.3: 曲名だけが先に届き、ジャケット画像はまだ届いていない（取得を再試行中）のあいだ true。
     * 色の計算では、このあいだ直前のジャケットの色を使い続けて、一瞬の null で色が揺れないようにする。
     */
    val albumArtPending: Boolean = false
) {
    fun currentPositionMs(nowElapsedMs: Long = SystemClock.elapsedRealtime()): Long {
        // v1.6.11: 曲の長さが分からない通知（duration が 0）でも 0 に決め打ちしない。
        //   0 を返すと「シークバーが 0:00 のまま」「歌詞が暗いまま」になる。
        //   分かっている位置 [positionMs] をそのまま使う方が正しい。
        if (durationMs <= 0L) return positionMs.coerceAtLeast(0L)
        if (!isPlaying) return positionMs.coerceIn(0L, durationMs)
        val delta = (nowElapsedMs - lastPositionUpdateElapsedMs).coerceAtLeast(0L)
        return (positionMs + (delta * playbackSpeed).toLong()).coerceIn(0L, durationMs)
    }
}

class MediaNotificationListenerService : NotificationListenerService() {

    private val deduplicator = NotificationDeduplicator()

    /** 設定の読み直しを減らすためのメモリ上のキャッシュ。設定が変わると捨てる。 */
    @Volatile
    private var cachedPreferences: NotificationPreferences? = null

    private var realPreferences: SharedPreferences? = null
    private var pseudoPreferences: SharedPreferences? = null
    private var layoutLibraryPreferences: SharedPreferences? = null
    private var layoutRealPlanPreferences: SharedPreferences? = null
    private var layoutPseudoPlanPreferences: SharedPreferences? = null

    private val preferencesChangeListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            cachedPreferences = null
        }

    override fun onCreate() {
        super.onCreate()
        // v1.4.8: 本番と疑似の2つの設定ファイルの両方を見る。
        val real = applicationContext.getSharedPreferences(
            SettingsRepository.PREFS_NAME,
            Context.MODE_PRIVATE
        )
        val pseudo = applicationContext.getSharedPreferences(
            SettingsRepository.PSEUDO_PREFS_NAME,
            Context.MODE_PRIVATE
        )
        real.registerOnSharedPreferenceChangeListener(preferencesChangeListener)
        pseudo.registerOnSharedPreferenceChangeListener(preferencesChangeListener)
        realPreferences = real
        pseudoPreferences = pseudo
        // v2.1.3: 通知の対象アプリなどはレイアウトごとの詳細設定（共通ライブラリ）へ移行した。
        val layoutLibrary = applicationContext.getSharedPreferences(
            LayoutRepository.PREFS_LAYOUT_LIBRARY,
            Context.MODE_PRIVATE
        )
        val layoutReal = applicationContext.getSharedPreferences(
            LayoutRepository.PREFS_LAYOUT_REAL,
            Context.MODE_PRIVATE
        )
        val layoutPseudo = applicationContext.getSharedPreferences(
            LayoutRepository.PREFS_LAYOUT_PSEUDO,
            Context.MODE_PRIVATE
        )
        layoutLibrary.registerOnSharedPreferenceChangeListener(preferencesChangeListener)
        layoutReal.registerOnSharedPreferenceChangeListener(preferencesChangeListener)
        layoutPseudo.registerOnSharedPreferenceChangeListener(preferencesChangeListener)
        layoutLibraryPreferences = layoutLibrary
        layoutRealPlanPreferences = layoutReal
        layoutPseudoPlanPreferences = layoutPseudo
        // v1.3.2: 通知から拾ったメディアセッションのトークンを使えるよう、ここでも初期化しておく。
        MediaSessionHolder.init(applicationContext)
    }

    override fun onDestroy() {
        realPreferences?.unregisterOnSharedPreferenceChangeListener(preferencesChangeListener)
        pseudoPreferences?.unregisterOnSharedPreferenceChangeListener(preferencesChangeListener)
        layoutLibraryPreferences?.unregisterOnSharedPreferenceChangeListener(preferencesChangeListener)
        layoutRealPlanPreferences?.unregisterOnSharedPreferenceChangeListener(preferencesChangeListener)
        layoutPseudoPlanPreferences?.unregisterOnSharedPreferenceChangeListener(preferencesChangeListener)
        realPreferences = null
        pseudoPreferences = null
        layoutLibraryPreferences = null
        layoutRealPlanPreferences = null
        layoutPseudoPlanPreferences = null
        super.onDestroy()
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        isConnected = true
        // v1.3.2: 接続し直した直後は、すでに出ている通知（音楽アプリの再生通知など）からも
        // メディアセッションのトークンを拾い直す。これが無いと、上書きインストール後などに
        // 「表示は出るのにボタンが効かない」状態から抜けられないことがある。
        runCatching {
            activeNotifications?.forEach { rememberMediaTokenOf(it) }
        }
        // v1.2.3: APK を上書きインストールした直後などは、リスナーは繋がり直すのに
        // 以前の MediaController を掴んだままになることがある。接続できた時点で
        // セッションを取り直す（同じセッションでもコントローラーを作り直す）。
        MediaSessionHolder.refresh(applicationContext, forceRebind = true)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        isConnected = false
        // v2.3.18: 切断時はコントローラー・トークン控え・待機コマンド・タイマーを全部片付ける。
        MediaSessionHolder.onListenerDisconnected()
    }

    /**
     * 設定で選ばれたアプリの通知だけを、充電画面用のカードに変換して渡す。
     * グループ要約・常駐通知・進捗系などはフィルタで落とし、重複も間引く。
     *
     * v1.0.10: 関係ないアプリの通知（端末に届く大半）は、本文を読む前に弾く。
     * 以前は全通知で SharedPreferences の読み直しと extras の展開を行っていたため、
     * 通知が多い時間帯にメインスレッドが詰まっていた。
     *
     * v1.0.16: 計測中・進行中の「ライブ通知」（Studyplus の勉強タイマー、タイマー、配達・ナビの進捗など）を
     * 通すようにした。同じ通知キーの更新はカードを差し替えず中身だけ更新し、
     * 通知が消えたらカードも閉じる（[onNotificationRemoved]）。
     */
    override fun onNotificationPosted(sbn: StatusBarNotification?, rankingMap: RankingMap?) {
        val posted = sbn ?: return
        // v1.3.2: 選んでいないアプリの通知でも、メディアセッションのトークンだけは先に控える。
        // セッション一覧が取れないときでも、これがあれば再生操作を届けられる。
        rememberMediaTokenOf(posted)
        val prefs = notificationPreferences()
        if (!prefs.enabled) return
        // 選んでいないアプリは、ライブ通知を出してよいアプリ以外は本文を読む前に弾く
        if (!prefs.isPackageSelected(posted.packageName) &&
            !MessageNotificationFilter.isAlwaysAllowedLive(posted.packageName)
        ) {
            return
        }

        val notification = posted.notification ?: return
        val event = runCatching { toIncomingNotification(posted, notification) }.getOrNull() ?: return
        val nowMs = System.currentTimeMillis()

        val reason = MessageNotificationFilter.rejectReason(event, prefs, nowMs)
        if (reason != null) return

        val appName = InstalledAppsLoader.applicationLabel(packageManager, posted.packageName)
        val content = MessageNotificationFormatter.format(
            event = event,
            appName = appName,
            showBody = prefs.showBody
        )
        // v1.4.0: ダブルタップで開けるよう、通知の contentIntent を預かっておく。
        // 同じ通知の更新でも最新のものを上書きする。
        NotificationLauncher.remember(
            notificationKey = event.key,
            conversationKey = content.conversationKey,
            contentIntent = posted.notification?.contentIntent
        )
        val fingerprint = NotificationDeduplicator.fingerprint(event, content.sender, content.body)
        if (!deduplicator.shouldAccept(fingerprint, nowMs)) return

        // v1.0.14: 送ってきた相手のアイコン（無ければアプリのアイコン）をカードに添える。
        // 重複して弾いた通知では画像を取りに行かない。
        // v1.0.16: 同じ通知の続き（タイマーの秒更新など）は表示中のカードのアイコンを使い回し、
        // 毎回デコードし直さない。
        // v1.2.0: 複数枚を表示するので、一番上だけでなく同じキーのカードを探して使い回す
        val showing = MessageNotificationCenter.cards.value
            .firstOrNull { it.key == event.key && it.icon != null }
        val reuseIcon = showing != null
        val icon = if (reuseIcon) {
            null
        } else {
            runCatching {
                SenderIconLoader.resolve(this, notification, posted.packageName)
            }.getOrNull()
        }

        MessageNotificationCenter.post(
            content.copy(
                icon = icon?.icon,
                isSenderIcon = icon?.isSenderIcon == true,
                appIcon = icon?.appIcon
            ),
            nowMs
        )
    }

    /**
     * 通知が消えたら、同じ通知キーのカードを自動で閉じる。
     * Studyplus の勉強計測終了、タイマーの終了、ユーザーによる通知の消去に連動する。v1.0.16
     */
    override fun onNotificationRemoved(sbn: StatusBarNotification?, rankingMap: RankingMap?, reason: Int) {
        super.onNotificationRemoved(sbn, rankingMap, reason)
        val key = sbn?.key ?: return
        MessageNotificationCenter.dismissByKey(key)
        NotificationLauncher.forget(key)
    }

    /** 通知に付いている `MediaSession.Token` と再生ボタンを控える（v1.3.2 / v1.3.3）。 */
    private fun rememberMediaTokenOf(sbn: StatusBarNotification?) {
        val notification = sbn?.notification ?: return
        val extras = notification.extras ?: return
        val token = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                extras.getParcelable(Notification.EXTRA_MEDIA_SESSION, MediaSession.Token::class.java)
            } else {
                @Suppress("DEPRECATION")
                extras.getParcelable(Notification.EXTRA_MEDIA_SESSION)
            }
        }.getOrNull()
        MediaSessionHolder.rememberMediaToken(token)
        val packageName = sbn.packageName.orEmpty()
        // v2.5.19: シャッフル・リピート診断用に、MediaStyle 通知（MediaSession.Token 付き）の
        //   アクション一覧（title と actionIntent の有無）を控える。icon だけのボタンは title が空になる。
        // v2.5.22: icon のリソースIDと、解決できたリソース名も控える（例: icon=0x7F0806E0 (name=ic_shuffle_on)）。
        val iconNameOf: (Int) -> String? = { resId ->
            runCatching {
                packageManager.getResourcesForApplication(packageName).getResourceEntryName(resId)
            }.getOrNull()
        }
        if (token != null) {
            val actions = notification.actions.orEmpty().map { action ->
                val iconResId = runCatching { action.icon }.getOrDefault(0)
                MediaOperationDiagnostics.NotificationActionRow(
                    title = runCatching { action.title?.toString() }.getOrNull().orEmpty(),
                    hasActionIntent = runCatching { action.actionIntent }.getOrNull() != null,
                    iconId = iconResId,
                    iconName = if (iconResId != 0) iconNameOf(iconResId).orEmpty() else ""
                )
            }
            MediaOperationDiagnostics.rememberNotification(packageName, actions)
        }
        // v2.5.21: title が空・独自表記のボタンでも icon のリソース名（ic_media_shuffle 等）から拾えるように。
        MediaNotificationActions.remember(packageName, notification) { resId -> iconNameOf(resId) }
    }

    private fun notificationPreferences(): NotificationPreferences {
        cachedPreferences?.let { return it }
        // v2.1.3: レイアウトごとの通知設定（共通ライブラリ）から、本番・疑似の
        //   参照中レイアウトのどれかで許可されていれば受け取る。
        //   まだレイアウトへ移行していない端末（旧データのみ）は従来の共通設定を使う。
        val layoutAdmission = readLayoutAdmission()
        val loaded = layoutAdmission ?: NotificationProfileRules.admission(
            readPreferences(realPreferences),
            readPreferences(pseudoPreferences)
        )
        cachedPreferences = loaded
        return loaded
    }

    /** v2.1.3: レイアウトの共通ライブラリと本番／疑似プランから取り込み用の通知設定を作る。 */
    private fun readLayoutAdmission(): NotificationPreferences? {
        val libraryRaw = layoutLibraryPreferences?.getString(LayoutRepository.KEY_LAYOUT_LIBRARY, null) ?: return null
        val library = LayoutLibraryCodec.decode(libraryRaw) ?: return null
        val realPlan = ProfileLayoutPlanCodec.decode(
            layoutRealPlanPreferences?.getString(LayoutRepository.KEY_LAYOUT_PLAN, null)
        ) ?: com.umeonigiri.chargescreensaver.data.ProfileLayoutPlan()
        val pseudoPlan = ProfileLayoutPlanCodec.decode(
            layoutPseudoPlanPreferences?.getString(LayoutRepository.KEY_LAYOUT_PLAN, null)
        ) ?: com.umeonigiri.chargescreensaver.data.ProfileLayoutPlan()
        return library.referencedNotificationAdmission(realPlan, pseudoPlan)
    }

    private fun readPreferences(prefs: SharedPreferences?): NotificationPreferences {
        val target = prefs
            ?: applicationContext.getSharedPreferences(
                SettingsRepository.PREFS_NAME,
                Context.MODE_PRIVATE
            )
        return NotificationPreferencesStorage.read(
            getBoolean = { key -> if (target.contains(key)) target.getBoolean(key, true) else null },
            getStringSet = { key -> target.getStringSet(key, null)?.toSet() },
            getString = { key -> target.getString(key, null) }
        )
    }

    private fun toIncomingNotification(
        sbn: StatusBarNotification,
        notification: Notification
    ): IncomingNotification {
        val extras = notification.extras
        val showChronometer = runCatching {
            extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER, false)
        }.getOrDefault(false)
        // クロノメーターの base は elapsedRealtime 基準と壁時計基準が混在するので揃える
        val chronometerBaseElapsedMs = if (showChronometer) {
            val rawBase = runCatching {
                if (extras.containsKey(Chronometer.EXTRA_CHRONOMETER_BASE)) {
                    extras.getLong(Chronometer.EXTRA_CHRONOMETER_BASE, -1L)
                } else {
                    notification.`when`
                }
            }.getOrDefault(-1L)
            Chronometer.toElapsedBase(
                rawBaseMs = rawBase,
                nowWallMs = System.currentTimeMillis(),
                nowElapsedMs = SystemClock.elapsedRealtime()
            )
        } else {
            null
        }
        val progressMax = runCatching {
            extras.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        }.getOrDefault(0).coerceAtLeast(0)
        val progress = runCatching {
            extras.getInt(Notification.EXTRA_PROGRESS, -1)
        }.getOrDefault(-1)

        return IncomingNotification(
            packageName = sbn.packageName,
            key = sbn.key ?: "",
            title = extras.stringOrEmpty(Notification.EXTRA_TITLE),
            conversationTitle = extras.stringOrEmpty(Notification.EXTRA_CONVERSATION_TITLE),
            subText = extras.stringOrEmpty(Notification.EXTRA_SUB_TEXT),
            text = extras.stringOrEmpty(Notification.EXTRA_TEXT),
            bigText = extras.stringOrEmpty(Notification.EXTRA_BIG_TEXT),
            textLines = extras.stringList(Notification.EXTRA_TEXT_LINES),
            flags = notification.flags,
            category = notification.category,
            isOngoing = sbn.isOngoing,
            isClearable = sbn.isClearable,
            postedAtMs = sbn.postTime,
            showChronometer = showChronometer,
            chronometerBaseElapsedMs = chronometerBaseElapsedMs,
            chronometerCountDown = chronometerBaseElapsedMs != null && runCatching {
                extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN, false)
            }.getOrDefault(false),
            progress = progress,
            progressMax = progressMax,
            // v1.4.0: category を付けないアプリでも会話のメッセージと分かるようにする
            isMessagingStyle = runCatching {
                extras.containsKey(Notification.EXTRA_MESSAGING_PERSON) ||
                    extras.containsKey("android.messages")
            }.getOrDefault(false)
        )
    }

    companion object {
        /** SettingsRepository と同じ設定ファイル（本当のスクリーンセーバー）。 */
        const val REAL_PREFS_NAME = SettingsRepository.PREFS_NAME

        /** 疑似スクリーンセーバーの設定ファイル（v1.4.8）。 */
        const val PSEUDO_PREFS_NAME = SettingsRepository.PSEUDO_PREFS_NAME

        /** 旧名。既存の参照との互換のために残す。 */
        const val PREFS_NAME = REAL_PREFS_NAME

        /**
         * 通知リスナーがシステムに繋がっているか（v1.2.3）。
         * 権限はあるのに繋がっていないときは requestRebind で繋ぎ直す。
         */
        @Volatile
        var isConnected: Boolean = false
            private set
    }
}

internal fun Bundle?.stringOrEmpty(key: String): String =
    runCatching { this?.getCharSequence(key)?.toString() }.getOrNull().orEmpty()

internal fun Bundle?.stringList(key: String): List<String> =
    runCatching { this?.getCharSequenceArray(key)?.mapNotNull { it?.toString() } }
        .getOrNull()
        .orEmpty()

/** 診断ログに出すメディアキー名（v1.3.4）。 */
internal fun MediaKey.label(): String = when (this) {
    MediaKey.PLAY -> "PLAY"
    MediaKey.PAUSE -> "PAUSE"
    MediaKey.PLAY_PAUSE -> "PLAY_PAUSE"
    MediaKey.NEXT -> "NEXT"
    MediaKey.PREVIOUS -> "PREVIOUS"
}

/**
 * 診断パネルに出す、いま見えているセッションと通知ボタン（v1.3.4）。
 *
 * 「全アクティブセッション数・各セッションの package/state/actions」と、
 * 「通知から取得できたボタン名一覧」をそのまま出せるようにしておく。
 * 次にまだ効かなかったとき、どのセッションを掴んでいたかを画面のスクショだけで確かめられる。
 */
object MediaControlDiagnostics {

    data class SessionRow(
        val packageName: String,
        val stateName: String,
        val actions: String,
        val title: String,
        val fromToken: Boolean
    )

    private val _sessions = MutableStateFlow<List<SessionRow>>(emptyList())

    /** いま見えているメディアセッション（重複を除く）。 */
    val sessions: StateFlow<List<SessionRow>> = _sessions.asStateFlow()

    private val _notificationButtons = MutableStateFlow<List<String>>(emptyList())

    /** 通知から控えられたボタンの一覧（「パッケージ: 再生/一時停止」形式）。 */
    val notificationButtons: StateFlow<List<String>> = _notificationButtons.asStateFlow()

    fun update(sessions: List<SessionRow>, notificationButtons: List<String>) {
        _sessions.value = sessions
        _notificationButtons.value = notificationButtons
    }

    /** `PlaybackState.state` を、短い日本語にする。 */
    fun stateName(state: Int?): String = when (state) {
        null -> "読めず"
        PlaybackState.STATE_NONE -> "なし"
        PlaybackState.STATE_STOPPED -> "停止"
        PlaybackState.STATE_PAUSED -> "一時停止"
        PlaybackState.STATE_PLAYING -> "再生中"
        PlaybackState.STATE_BUFFERING -> "読み込み中"
        PlaybackState.STATE_ERROR -> "エラー"
        PlaybackState.STATE_CONNECTING -> "接続中"
        PlaybackState.STATE_SKIPPING_TO_NEXT -> "次へ移動中"
        PlaybackState.STATE_SKIPPING_TO_PREVIOUS -> "前へ移動中"
        PlaybackState.STATE_SKIPPING_TO_QUEUE_ITEM -> "曲へ移動中"
        else -> "その他($state)"
    }
}

/**
 * メディア操作の直近の結果（v1.3.3）。
 *
 * 実機で「押しても反応しない」と言われたときに、logcat を見なくても
 * どこまで届いてどこで止まったかを確かめられるようにするための短い記録。
 * 設定画面の「メディア操作の診断」に、新しい順で表示する。
 */
object MediaControlLog {
    private const val MAX_ENTRIES = 10

    private val _entries = MutableStateFlow<List<String>>(emptyList())

    /** 新しい順の記録（最大 [MAX_ENTRIES] 件）。 */
    val entries: StateFlow<List<String>> = _entries.asStateFlow()

    fun record(line: String) {
        _entries.value = (listOf(line) + _entries.value).take(MAX_ENTRIES)
    }

    fun clear() {
        _entries.value = emptyList()
    }
}

/**
 * `PlaybackState.actions` を、人が読める短い文字列にする（設定画面の診断用・v1.3.3）。
 * どの操作を宣言しているか分かれば、「なぜ再生停止だけ届かないのか」を切り分けられる。
 */
fun describeMediaActions(actions: Long): String {
    if (actions == 0L) return "未宣言（0）"
    val capabilities = MediaControlPlanner.decodeActions(
        actions = actions,
        playBit = PlaybackState.ACTION_PLAY,
        pauseBit = PlaybackState.ACTION_PAUSE,
        toggleBit = PlaybackState.ACTION_PLAY_PAUSE,
        nextBit = PlaybackState.ACTION_SKIP_TO_NEXT,
        previousBit = PlaybackState.ACTION_SKIP_TO_PREVIOUS,
        seekBit = PlaybackState.ACTION_SEEK_TO
    )
    val names = buildList {
        if (capabilities.play) add("PLAY")
        if (capabilities.pause) add("PAUSE")
        if (capabilities.toggle) add("PLAY_PAUSE")
        if (capabilities.next) add("NEXT")
        if (capabilities.previous) add("PREV")
        if (capabilities.seek) add("SEEK")
    }
    return if (names.isEmpty()) "該当なし（0x${actions.toString(16)}）" else names.joinToString("・")
}

/**
 * メディア通知の「再生／一時停止」ボタンの `PendingIntent` を控えておく（v1.3.3）。
 *
 * 再生操作は `MediaController.transportControls` とメディアキーの2経路を使っているが、
 * どちらも届かないアプリがある。通知のボタンは OS が使っている経路そのものなので、
 * 最後の逃げ道として同じ `PendingIntent` を送る（押したときと同じ動きになる）。
 *
 * ボタンは言語ごとに題名が違うため、分かる題名のときだけ控える（推測で別のボタンを
 * 押してしまわないように）。
 */
object MediaNotificationActions {

    private const val MAX_PACKAGES = 4

    private data class Buttons(
        val play: PendingIntent?,
        val pause: PendingIntent?,
        // v2.5.20: シャッフル・リピートのボタン（Apple Music の MediaStyle 通知など）。
        val shuffle: PendingIntent? = null,
        val repeat: PendingIntent? = null,
        // v2.5.21: 診断用の控え状態（種別と取得時刻）。
        val shuffleKind: String? = null,
        val repeatKind: String? = null,
        val shuffleCapturedAtMs: Long = 0L,
        val repeatCapturedAtMs: Long = 0L
    )

    private val byPackage = LinkedHashMap<String, Buttons>()

    /** 一時停止のボタンとみなす題名（完全一致・小文字）。緩い判定にすると別のボタンを押しかねない。 */
    private val pauseTitles = setOf("pause", "一時停止", "停止", "ポーズ", "pause playback")

    /** 再生のボタンとみなす題名。 */
    private val playTitles = setOf("play", "resume", "再生", "再開", "playback")

    /**
     * 通知からボタンを控える。どのボタンも見つからなければ何もしない。
     *
     * v2.5.21: シャッフル・リピートは title の部分一致（「シャッフル」「Shuffle」「リピート」
     * 「Repeat」「繰り返し」等・[MediaModeControl.modeKindFromButtonTitle]）で判定し、
     * title が空や独自の言葉でも [iconNameOf] が返すアイコンリソース名
     * （例: `ic_media_shuffle`）で拾う。アイコン名の解決は呼び出し側（通知リスナー）が行う。
     */
    fun remember(
        packageName: String,
        notification: Notification,
        iconNameOf: (Int) -> String? = { null }
    ) {
        if (packageName.isEmpty()) return
        var play: PendingIntent? = null
        var pause: PendingIntent? = null
        var shuffle: PendingIntent? = null
        var repeat: PendingIntent? = null
        for (action in notification.actions.orEmpty()) {
            val title = action.title?.toString()?.trim()?.lowercase().orEmpty()
            val actionIntent = action.actionIntent
            if (title in pauseTitles) {
                pause = actionIntent
                continue
            }
            if (title in playTitles) {
                play = actionIntent
                continue
            }
            val iconResId = runCatching { action.icon }.getOrDefault(0)
            val iconName = if (iconResId != 0) {
                runCatching { iconNameOf(iconResId) }.getOrNull().orEmpty()
            } else {
                ""
            }
            when (MediaModeControl.modeKindFromButton(title, iconName)) {
                PlayerModeKind.SHUFFLE -> shuffle = actionIntent
                PlayerModeKind.REPEAT -> repeat = actionIntent
                null -> Unit
            }
        }
        // v2.5.20: 同じ通知の更新で一部のボタンが欠けても、直前に控えたボタンは残す。
        val previous = byPackage[packageName]
        val nowMs = System.currentTimeMillis()
        play = play ?: previous?.play
        pause = pause ?: previous?.pause
        // v2.5.21: 同じ PendingIntent を控え直したときは取得時刻を保ち、新しくなったときだけ更新する。
        val shuffleKind = if (shuffle != null) {
            if (previous?.shuffle === shuffle) previous.shuffleKind ?: pendingIntentKind(shuffle) else pendingIntentKind(shuffle)
        } else {
            previous?.shuffleKind
        }
        val repeatKind = if (repeat != null) {
            if (previous?.repeat === repeat) previous.repeatKind ?: pendingIntentKind(repeat) else pendingIntentKind(repeat)
        } else {
            previous?.repeatKind
        }
        val shuffleCapturedAtMs = if (shuffle != null) {
            if (previous?.shuffle === shuffle && previous.shuffleCapturedAtMs > 0L) previous.shuffleCapturedAtMs else nowMs
        } else {
            previous?.shuffleCapturedAtMs ?: 0L
        }
        val repeatCapturedAtMs = if (repeat != null) {
            if (previous?.repeat === repeat && previous.repeatCapturedAtMs > 0L) previous.repeatCapturedAtMs else nowMs
        } else {
            previous?.repeatCapturedAtMs ?: 0L
        }
        shuffle = shuffle ?: previous?.shuffle
        repeat = repeat ?: previous?.repeat
        if (play == null && pause == null && shuffle == null && repeat == null) return
        byPackage.remove(packageName)
        byPackage[packageName] = Buttons(
            play = play,
            pause = pause,
            shuffle = shuffle,
            repeat = repeat,
            shuffleKind = shuffleKind,
            repeatKind = repeatKind,
            shuffleCapturedAtMs = shuffleCapturedAtMs,
            repeatCapturedAtMs = repeatCapturedAtMs
        )
        while (byPackage.size > MAX_PACKAGES) {
            val oldest = byPackage.keys.firstOrNull()
            if (oldest == null) break
            byPackage.remove(oldest)
        }
    }

    /**
     * v2.5.21: PendingIntent の種別（Broadcast / Service / ForegroundService / Activity）。
     * `isBroadcast()` 等の種別メソッドは API 35 以降の公開 API。古い OS では「不明」とする。
     */
    private fun pendingIntentKind(intent: PendingIntent): String {
        if (Build.VERSION.SDK_INT < 35) return "不明"
        return runCatching {
            when {
                intent.isBroadcast -> "Broadcast"
                intent.isForegroundService -> "ForegroundService"
                intent.isService -> "Service"
                intent.isActivity -> "Activity"
                else -> "不明"
            }
        }.getOrDefault("不明")
    }

    /** v2.5.21: 診断用に、控えているシャッフル／リピートの PendingIntent の状態を返す。 */
    fun modeIntentStatuses(): List<MediaOperationDiagnostics.ModeIntentStatus> =
        byPackage.map { (packageName, buttons) ->
            MediaOperationDiagnostics.ModeIntentStatus(
                packageName = packageName,
                shuffleKind = if (buttons.shuffle != null) buttons.shuffleKind ?: "不明" else null,
                repeatKind = if (buttons.repeat != null) buttons.repeatKind ?: "不明" else null,
                shuffleCapturedAtMs = buttons.shuffleCapturedAtMs,
                repeatCapturedAtMs = buttons.repeatCapturedAtMs
            )
        }

    /** v2.5.21: そのアプリのシャッフル／リピートの PendingIntent の種別（無ければ空）。 */
    fun modeIntentKind(packageName: String, kind: PlayerModeKind): String {
        val buttons = byPackage[packageName] ?: return ""
        return when (kind) {
            PlayerModeKind.SHUFFLE -> if (buttons.shuffle != null) buttons.shuffleKind ?: "不明" else ""
            PlayerModeKind.REPEAT -> if (buttons.repeat != null) buttons.repeatKind ?: "不明" else ""
        }
    }

    /** v2.5.21: そのボタンが Activity の PendingIntent か（バックグラウンド起動のオプションが要る）。 */
    fun isActivityModeIntent(packageName: String, kind: PlayerModeKind): Boolean =
        modeIntentKind(packageName, kind) == "Activity"

    /**
     * v2.5.20: そのアプリのシャッフル／リピートボタンの PendingIntent。控えていなければ null。
     * カスタムアクション送信が失敗したときの安全なフォールバックに使う。
     */
    fun modeIntentFor(packageName: String, kind: PlayerModeKind): PendingIntent? {
        if (packageName.isEmpty()) return null
        val buttons = byPackage[packageName] ?: return null
        return when (kind) {
            PlayerModeKind.SHUFFLE -> buttons.shuffle
            PlayerModeKind.REPEAT -> buttons.repeat
        }
    }

    /** そのアプリの、狙った向きのボタン。分からなければ null。 */
    fun intentFor(packageName: String, wantPlaying: Boolean): PendingIntent? {
        val buttons = byPackage[packageName] ?: return null
        return if (wantPlaying) buttons.play else buttons.pause
    }

    /**
     * 通知に「一時停止」ボタンが出ているか（v1.3.4）。
     *
     * どちらか一方だけが出ている通知では、そのボタンが「いまの状態の逆」を意味する。
     * 一時停止ボタンだけなら再生中、再生ボタンだけなら停止中と分かるので、
     * 画面の ▶／⏸ が古いときの拠りどころにする（両方・どちらも無いときは null）。
     */
    fun hasPauseButton(packageName: String): Boolean? {
        if (packageName.isEmpty()) return null
        val buttons = byPackage[packageName] ?: return null
        return when {
            buttons.pause != null && buttons.play == null -> true
            buttons.play != null && buttons.pause == null -> false
            else -> null
        }
    }

    /** 診断パネル用の一覧（どのアプリのどのボタンを控えたか・v1.3.4／v2.5.20 でシャッフル・リピートも）。 */
    fun summaries(): List<String> = byPackage.map { (packageName, buttons) ->
        val names = buildList {
            if (buttons.play != null) add("再生")
            if (buttons.pause != null) add("一時停止")
            if (buttons.shuffle != null) add("シャッフル")
            if (buttons.repeat != null) add("リピート")
        }
        "$packageName: " + if (names.isEmpty()) "ボタンなし" else names.joinToString("/")
    }

    /** そのアプリのボタンを忘れる。 */
    fun forget(packageName: String) {
        byPackage.remove(packageName)
    }
}
