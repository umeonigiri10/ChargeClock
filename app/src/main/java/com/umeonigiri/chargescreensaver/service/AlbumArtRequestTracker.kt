package com.umeonigiri.chargescreensaver.service

/**
 * v2.3.18: アルバムアートの非同期取得を管理する純粋なロジック（Android 非依存）。
 *
 * バックグラウンドで画像をデコード・縮小しているあいだに曲が切り替わっても、
 * 古い結果で新しい曲のジャケットを上書きしないようにするための世代管理。
 *
 *  - [update] は最新の曲キー・画像スタンプを反映し、取得が必要なら [Request] を返す。
 *  - 同じ曲・同じ画像の取得が進行中なら重複した [Request] は返さない。
 *  - 取得に失敗した曲は、明示的な再試行（[allowRetry]）か曲・画像の変化があるまで再試行しない
 *    （即時再取得の無限ループを防ぐ）。
 *  - [isCurrent] は結果が「いまの最新の曲のものか」を確かめる。古い結果は捨てる。
 */
internal class AlbumArtRequestTracker {

    data class Request(val key: String, val stamp: String, val generation: Long)

    private var generation = 0L
    private var latestKey: String? = null
    private var latestStamp: String? = null
    private var inFlightKey: String? = null
    private var inFlightStamp: String? = null
    private var failedKey: String? = null
    private var failedStamp: String? = null

    val currentKey: String? get() = latestKey
    val currentStamp: String? get() = latestStamp

    /**
     * 最新の曲・画像情報 [key], [stamp] を反映する。
     * 取得済み（[hasCachedArt]）・情報なし・取得中・失敗済み（[allowRetry] が false）のときは null。
     */
    fun update(
        key: String?,
        stamp: String?,
        hasCachedArt: Boolean,
        allowRetry: Boolean = false
    ): Request? {
        // v2.5.8: 同じ曲を見ているときに画像スタンプだけが読めない読み直し（定期的な poll や
        //   playbackState の更新など）で、進行中のデコードを打ち消さない。以前は stamp が
        //   null になっただけで世代を進めて inFlight を消していたため、取得中のジャケットが
        //   破棄され「未取得で確定」と誤判定されていた（曲切替の暗転の一因）。
        val sameTrackWithoutStamp = key != null && key == latestKey && stamp == null && latestStamp != null
        if (!sameTrackWithoutStamp && (key != latestKey || stamp != latestStamp)) {
            latestKey = key
            latestStamp = stamp
            generation++
            inFlightKey = null
            inFlightStamp = null
            failedKey = null
            failedStamp = null
        }
        if (key == null || stamp == null || hasCachedArt) return null
        if (inFlightKey == key && inFlightStamp == stamp) return null
        val wasFailed = failedKey == key && failedStamp == stamp
        if (wasFailed) {
            if (!allowRetry) return null
            failedKey = null
            failedStamp = null
        }
        inFlightKey = key
        inFlightStamp = stamp
        return Request(key, stamp, generation)
    }

    /** 取得結果がまだ最新の曲・画像に対するものか。 */
    fun isCurrent(request: Request): Boolean =
        request.generation == generation && request.key == latestKey && request.stamp == latestStamp

    /** 取得が終わった（成功なら [success] = true）。古い世代の結果は無視する。 */
    fun complete(request: Request, success: Boolean) {
        if (request.generation != generation) return
        if (inFlightKey == request.key && inFlightStamp == request.stamp) {
            inFlightKey = null
            inFlightStamp = null
        }
        if (!success && request.key == latestKey && request.stamp == latestStamp) {
            failedKey = request.key
            failedStamp = request.stamp
        }
    }

    /** この曲・画像の取得が進行中か。 */
    fun isInFlight(key: String?, stamp: String?): Boolean =
        key != null && stamp != null && inFlightKey == key && inFlightStamp == stamp

    /**
     * v2.5.8: スタンプが読めない読み直しでも、同じ曲の取得が進行中なら true。
     * （`isInFlight` は stamp が null だと false になるため、待機判定はこちらも見る）
     */
    fun isInFlightForKey(key: String?): Boolean =
        key != null && inFlightKey == key

    /** 曲が消えた・権限を失ったなどで、進行中の取得結果をすべて無効にする。 */
    fun invalidate() {
        generation++
        latestKey = null
        latestStamp = null
        inFlightKey = null
        inFlightStamp = null
        failedKey = null
        failedStamp = null
    }
}

/**
 * v2.5.8: `MediaInfoState.albumArtPending` を決める純粋な規則。
 *
 * 曲切替の途中（新しい曲名は届いたがジャケットはまだ）のあいだ true を返し、
 * 画面が直前のジャケットの色を保てるようにする。曲名が届いてから一定の猶予
 * （[graceMs]）のあいだも true にしておき、メタデータの届き方がアプリごとに
 * 違っても途中で「ジャケット無し」に確定して暗転しないようにする。
 */
internal object AlbumArtPendingPolicy {
    /** 曲が変わってから「ジャケットが無い曲」と確定するまでの猶予（ms）。 */
    const val GRACE_MS = 2_000L

    fun isPending(
        hasArt: Boolean,
        hasArtKey: Boolean,
        mediaActive: Boolean,
        inFlight: Boolean,
        retryWaiting: Boolean,
        withinGrace: Boolean
    ): Boolean = !hasArt && hasArtKey && mediaActive && (inFlight || retryWaiting || withinGrace)
}
