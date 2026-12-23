package com.umeonigiri.chargescreensaver.service

/**
 * 充電画面の再生操作を、Android の型を持たずに決めるための計画（v1.2.3）。
 *
 * v1.2.2 までは `MediaController.transportControls` を呼ぶだけだった。ところが端末には
 * 複数のメディアセッション（再生していないウィジェット系、Cast、終了済みの空セッションなど）が
 * 同時に存在し、そのセッションを掴んでいると、曲名・ジャケットが表示されても操作だけが
 * 無反応になることがある。そこで
 *
 * 1. セッションが実際に受け付ける操作（`PlaybackState.actions`）を見て、
 *    受け付ける操作は transportControls、受け付けない操作はメディアキー（AudioManager）へ回す
 * 2. その判断をここに純粋関数として置き、ユニットテストで固定する
 *
 * という形にした。Android の定数は呼び出し側（[MediaNotificationListenerService]）で
 * 分解し、このファイルは真偽値だけを扱う。
 */

/** 画面のボタンがしたいこと。 */
enum class MediaCommand { PLAY, PAUSE, TOGGLE, NEXT, PREVIOUS, SEEK }

/**
 * 再生／一時停止ボタンが押されたとき、どちらへ動かすかを決める（v1.3.4）。
 *
 * 画面の ▶／⏸ は `MediaInfoState.isPlaying` で描いているが、その値はセッションの
 * コールバックが途切れると古いまま残る。古い値で向きを決めると、再生中に「再生」を送る
 * ことになり、アプリ側では何も起きない（＝押しても反応しない）。押した瞬間に読み直した
 * 実際の再生状態を最優先し、読めないときだけ通知のボタン（一時停止ボタンが出ていれば再生中）
 * と、最後に画面の値を当てにする。
 */
object PlayPauseDecision {
    /**
     * @param sessionPlaying 押した瞬間に読めた再生状態（読めなければ null）。
     * @param notificationPauseButton 通知に「一時停止」ボタンがあるか（分からなければ null）。
     * @param fallbackPlaying 画面が持っている値（最後の拠りどころ）。
     * @return 再生したいなら true。
     */
    fun wantPlaying(
        sessionPlaying: Boolean?,
        notificationPauseButton: Boolean?,
        fallbackPlaying: Boolean
    ): Boolean {
        val playing = sessionPlaying
            ?: notificationPauseButton?.let { it }
            ?: fallbackPlaying
        return !playing
    }
}

/** AudioManager へ送るメディアキー。KEYCODE_MEDIA_* への変換は呼び出し側で行う。 */
enum class MediaKey { PLAY, PAUSE, PLAY_PAUSE, NEXT, PREVIOUS }

/**
 * セッションが受け付ける操作。`PlaybackState.actions` のフラグを分解したもの。
 * 既定はすべて false（何も受け付けない＝メタデータ表示専用のセッション）。
 */
data class MediaCapabilities(
    val play: Boolean = false,
    val pause: Boolean = false,
    val toggle: Boolean = false,
    val next: Boolean = false,
    val previous: Boolean = false,
    val seek: Boolean = false
) {
    val canPlayPause: Boolean get() = play || pause || toggle

    val hasTransport: Boolean get() = canPlayPause || next || previous || seek

    /**
     * 「再生／一時停止の切り替え」しか宣言していないセッションか（v1.3.2）。
     * こういうセッションには、向きを決めた play()/pause() ではなく
     * 切り替えキー（KEYCODE_MEDIA_PLAY_PAUSE）のほうが届くことがある。
     */
    val toggleOnly: Boolean get() = toggle && !play && !pause

    companion object {
        /**
         * `actions` が 0（＝アプリが操作フラグを宣言していない）ときの扱い。
         * 古いアプリや MediaSessionCompat の一部は actions を埋めないが、transportControls は
         * 従来どおり受け付けるため、操作できるものとして扱う。
         */
        val ALL = MediaCapabilities(
            play = true,
            pause = true,
            toggle = true,
            next = true,
            previous = true,
            seek = true
        )
    }
}

/**
 * 再生／一時停止を試す1手（v1.3.4）。
 *
 * v1.3.3 までは「transportControls に送って 700ms 待つ → 効かなければ切り替えキー →
 * 向きを決めたキー」の順だった。ところが Apple Music（`com.apple.android.music`）は
 * `PlaybackState.actions` に PAUSE・PLAY_PAUSE・NEXT・PREV・SEEK を宣言しているのに、
 * 外部コントローラーからの `play()` / `pause()` を捨てる一方、向きを決めたメディアキー
 * （KEYCODE_MEDIA_PLAY）には反応する。宣言を見て「では transportControls だ」と決めると、
 * 効かない経路を1.4秒ぶん試してからキーに落ちることになり、押しても反応しないように見える。
 *
 * そこで「向きを決めたメディアキー」は待たずに最初から、しかも1手の中で同時に送る。
 * play() / pause() と PLAY / PAUSE キーは、どちらも同じ向きの操作なので、両方届いても
 * 二重には動かない（再生中の PLAY、停止中の PAUSE は無害）。
 */
sealed interface PlayPauseStep {
    /** `transportControls.play()` / `pause()` を送る。 */
    data object Transport : PlayPauseStep

    /** `AudioManager` のメディアキーを送る。 */
    data class Key(val key: MediaKey) : PlayPauseStep

    /** transportControls と、向きを決めたメディアキーを同時に送る（v1.3.4 の第一手）。 */
    data class TransportAndKey(val key: MediaKey) : PlayPauseStep

    /** メディア通知の再生／一時停止ボタン（PendingIntent）を押す。 */
    data object Notification : PlayPauseStep
}

/** 操作をどこへ流すか。 */
sealed interface ControlRoute {
    /** そのセッションの `transportControls` を使う（狙ったセッションへ確実に届く）。 */
    data object Transport : ControlRoute

    /** メディアキーを送る（端末が選んでいる再生先に届く。セッションを選ばないぶん確実）。 */
    data class Key(val key: MediaKey) : ControlRoute
}

/**
 * 曲送り・曲戻しを送り直すかの判断（v1.9.12）。
 *
 * v1.9.11 までは、transportControls が効かなかったときに 700ms 後で無条件に
 * メディアキー（NEXT / PREVIOUS）を送っていた。メディアキーは端末が選んでいる
 * 再生先へ届くので、その間に別のアプリが再生を始めていると、**そのアプリの曲**が
 * 飛んでしまう。また、対象のセッションがもう無いのにキーを送ると、意図しない
 * アプリが反応することがある。
 *
 * そこで、送り直す前に「まだ同じアプリのセッションがあるか」を確かめ、
 * 送り直しは [MAX_KEY_RETRIES] 回までにする。
 */
object SkipRetryPlan {

    /** メディアキーでの送り直しの上限回数（これ以上は診断ログに残して諦める）。 */
    const val MAX_KEY_RETRIES = 1

    /**
     * メディアキーを送り直すか。
     *
     * @param isSendStage まだ transportControls へ送った段階か（キーを送った後なら送り直さない）。
     * @param keyRetries これまでにメディアキーで送り直した回数。
     * @param sameTargetStillActive 送った時と同じアプリのセッションがまだ見えているか。
     */
    fun shouldRetryWithKey(
        isSendStage: Boolean,
        keyRetries: Int,
        sameTargetStillActive: Boolean
    ): Boolean {
        if (!isSendStage) return false
        if (!sameTargetStillActive) return false
        return keyRetries < MAX_KEY_RETRIES
    }
}

object MediaControlPlanner {

    /**
     * 操作1つぶんの行き先を決める。
     * null は「このセッションではどうやってもできない」（＝シークしか該当しない）。
     */
    fun plan(
        command: MediaCommand,
        capabilities: MediaCapabilities,
        isPlaying: Boolean
    ): ControlRoute? = when (command) {
        // 再生・一時停止は、その動作そのものを受け付けるなら transportControls。
        // 「再生/一時停止の切り替え」しか受け付けないセッションには playPause() を投げる。
        MediaCommand.PLAY -> when {
            capabilities.play || capabilities.toggle -> ControlRoute.Transport
            else -> ControlRoute.Key(MediaKey.PLAY)
        }

        MediaCommand.PAUSE -> when {
            capabilities.pause || capabilities.toggle -> ControlRoute.Transport
            else -> ControlRoute.Key(MediaKey.PAUSE)
        }

        // 画面のボタンは再生状態を見て ▶ / ⏸ を出し分けているので、押されたときは
        // 「今と逆へ」動かしたい。切り替えを受け付けるならそれが一番素直。
        MediaCommand.TOGGLE -> when {
            capabilities.toggle -> ControlRoute.Transport
            capabilities.play && capabilities.pause -> ControlRoute.Transport
            isPlaying -> ControlRoute.Key(MediaKey.PAUSE)
            else -> ControlRoute.Key(MediaKey.PLAY)
        }

        MediaCommand.NEXT -> if (capabilities.next) {
            ControlRoute.Transport
        } else {
            ControlRoute.Key(MediaKey.NEXT)
        }

        MediaCommand.PREVIOUS -> if (capabilities.previous) {
            ControlRoute.Transport
        } else {
            ControlRoute.Key(MediaKey.PREVIOUS)
        }

        // シークはメディアキーに相当する操作が無いので、セッションが受け付けなければ諦める。
        MediaCommand.SEEK -> if (capabilities.seek) ControlRoute.Transport else null
    }

    /**
     * transportControls が例外を投げたときの逃げ道。
     * シークだけはメディアキーで代用できないので null。
     */
    fun keyRoute(command: MediaCommand): ControlRoute.Key? = when (command) {
        MediaCommand.PLAY -> ControlRoute.Key(MediaKey.PLAY)
        MediaCommand.PAUSE -> ControlRoute.Key(MediaKey.PAUSE)
        MediaCommand.TOGGLE -> ControlRoute.Key(MediaKey.PLAY_PAUSE)
        MediaCommand.NEXT -> ControlRoute.Key(MediaKey.NEXT)
        MediaCommand.PREVIOUS -> ControlRoute.Key(MediaKey.PREVIOUS)
        MediaCommand.SEEK -> null
    }

    /**
     * 再生／一時停止を試す順番（v1.3.4）。
     *
     * @param wantPlaying true なら再生、false なら一時停止。
     * @param capabilities 宛先セッションが宣言している操作。
     * @param preferKeys そのアプリでは「コントローラー操作よりメディアキーのほうが届く」と
     *   分かっている（[PlaybackRouteMemory]）。最初からキーを先に送る。
     *
     * 最後の逃げ道として切り替えキー（PLAY_PAUSE）と通知ボタンを用意する。切り替えキーは
     * 二重に送ると往復してしまうため、状態を読めているときだけ使う（呼ぶ側で判断する）。
     */
    fun playPauseSteps(
        wantPlaying: Boolean,
        capabilities: MediaCapabilities,
        preferKeys: Boolean = false
    ): List<PlayPauseStep> {
        val absolute = if (wantPlaying) MediaKey.PLAY else MediaKey.PAUSE
        // その向きの操作をセッションが宣言しているか（切り替えだけ、でもよい）
        val declared = if (wantPlaying) {
            capabilities.play || capabilities.toggle
        } else {
            capabilities.pause || capabilities.toggle
        }
        return when {
            preferKeys -> listOf(
                PlayPauseStep.Key(absolute),
                PlayPauseStep.Transport,
                PlayPauseStep.Key(MediaKey.PLAY_PAUSE),
                PlayPauseStep.Notification
            )

            declared -> listOf(
                PlayPauseStep.TransportAndKey(absolute),
                PlayPauseStep.Key(MediaKey.PLAY_PAUSE),
                PlayPauseStep.Notification
            )

            else -> listOf(
                PlayPauseStep.Key(absolute),
                PlayPauseStep.Transport,
                PlayPauseStep.Key(MediaKey.PLAY_PAUSE),
                PlayPauseStep.Notification
            )
        }
    }

    /**
     * 再生／一時停止を、transportControls が効かなかったときに送るメディアキーの順番（v1.3.3）。
     *
     * 先頭は必ず「切り替え」（KEYCODE_MEDIA_PLAY_PAUSE）。イヤホンのボタンと同じキーで、
     * Android の `MediaSession.Callback.onMediaButtonEvent` はこれを
     * 「ACTION_PLAY_PAUSE か ACTION_PAUSE（再生中→止める）」「ACTION_PLAY_PAUSE か ACTION_PLAY
     * （停止中→再生）」のどちらかがあれば受け付ける。一方、向きを決めた KEYCODE_MEDIA_PAUSE /
     * KEYCODE_MEDIA_PLAY は、セッションがその action を宣言していないと捨てられる。
     * セッションが ACTION_PLAY_PAUSE しか宣言していない（toggleOnly）場合に、
     * 向きを決めたキーを送っても何も起きないのが「スキップは動くのに再生停止だけ無反応」の
     * 一因になりえるため、切り替えキーを先に使う。
     *
     * 2番目は向きを決めたキー（どちらも効かないセッション用の逃げ道）。
     */
    fun playPauseKeyChain(wantPlaying: Boolean): List<MediaKey> = listOf(
        MediaKey.PLAY_PAUSE,
        if (wantPlaying) MediaKey.PLAY else MediaKey.PAUSE
    )

    /**
     * `PlaybackState.actions` のビットを、操作できるかの真偽値に分ける（v1.3.3）。
     * 0（未宣言）は「全部受け付ける」として扱う。
     */
    fun decodeActions(
        actions: Long,
        playBit: Long,
        pauseBit: Long,
        toggleBit: Long,
        nextBit: Long,
        previousBit: Long,
        seekBit: Long
    ): MediaCapabilities {
        if (actions == 0L) return MediaCapabilities.ALL
        return MediaCapabilities(
            play = (actions and playBit) != 0L,
            pause = (actions and pauseBit) != 0L,
            toggle = (actions and toggleBit) != 0L,
            next = (actions and nextBit) != 0L,
            previous = (actions and previousBit) != 0L,
            seek = (actions and seekBit) != 0L
        )
    }

    /**
     * transportControls が効かなかったとき（状態が変わらなかったとき）に送り直すキー。
     *
     * 切り替え（PLAY_PAUSE）ではなく、狙った向きそのもの（PLAY / PAUSE）を送る。
     * こうしておけば、アプリの反応が遅くて二重に送ってしまっても
     * 「再生 → 即停止」「停止 → 即再生」のような往復にならない（同じ向きの再送は無害）。
     */
    fun absoluteKeyFor(command: MediaCommand, isPlaying: Boolean): MediaKey? = when (command) {
        MediaCommand.PLAY -> MediaKey.PLAY
        MediaCommand.PAUSE -> MediaKey.PAUSE
        MediaCommand.TOGGLE -> if (isPlaying) MediaKey.PAUSE else MediaKey.PLAY
        MediaCommand.NEXT -> MediaKey.NEXT
        MediaCommand.PREVIOUS -> MediaKey.PREVIOUS
        MediaCommand.SEEK -> null
    }

    /**
     * 状態が変わったかを見て「効いた」と判断できる操作かどうか。
     * v1.3.2: 曲送り・シークも、曲名や再生位置の変化で確かめるようにした。
     */
    fun isVerifiable(command: MediaCommand): Boolean = true

    /**
     * シークが効いたか。要求した位置と、実際の再生位置が [toleranceMs] 以内なら効いたとみなす。
     * 曲の終わり際でクランプされることがあるので、要求値を曲の長さに収めるのは呼び出し側で行う。
     */
    fun seekTookEffect(
        requestedMs: Long,
        actualMs: Long,
        toleranceMs: Long = 1_500L
    ): Boolean = kotlin.math.abs(actualMs - requestedMs) <= toleranceMs.coerceAtLeast(0L)

    /**
     * シークが効いたかを、要求からの経過時間も見て判定する（v1.3.4）。
     *
     * アプリが `PlaybackState` を返し直すまでに1秒以上かかることがあり、その間に再生が
     * 進むと「要求した位置」からは離れてしまう。再生中なら「要求位置＋経過時間」を期待値に
     * して比べる（止まっているときは要求位置のまま）。
     *
     * 位置がまだシーク前のまま（例：96秒から98秒へ動かしたいのに97秒のまま）のときは
     * 期待値から外れるので、効いていないと判定できる。
     */
    fun seekTookEffectAfter(
        requestedMs: Long,
        actualMs: Long,
        elapsedSinceRequestMs: Long,
        playing: Boolean,
        toleranceMs: Long = 1_800L
    ): Boolean {
        val advance = if (playing) elapsedSinceRequestMs.coerceAtLeast(0L) else 0L
        val expected = requestedMs + advance
        return kotlin.math.abs(actualMs - expected) <= toleranceMs.coerceAtLeast(0L)
    }

    /**
     * 曲送り・曲戻しが効いたか。曲名が変わったか、再生位置が動いていれば効いたとみなす。
     *
     * - NEXT: 曲名が変わる、または位置が大きく戻る（次の曲の頭へ）。
     * - PREVIOUS: 曲名が変わる、または位置が大きく戻る（前の曲・この曲の頭へ）。
     */
    fun trackChangeTookEffect(
        titleBefore: String,
        titleAfter: String,
        positionBeforeMs: Long,
        positionAfterMs: Long
    ): Boolean {
        if (titleBefore.isNotEmpty() && titleAfter.isNotEmpty() && titleBefore != titleAfter) {
            return true
        }
        // 同じ曲名でも、位置が3秒以上戻っていれば曲送り・曲戻しが効いている
        return positionAfterMs + 3_000L < positionBeforeMs
    }
}
