package com.umeonigiri.chargescreensaver.service

/**
 * どのメディアセッションを操作対象にするかを決める（v1.2.3）。
 *
 * `MediaSessionManager.getActiveSessions()` は「重要な順」で返るが、端末には
 * 再生していないウィジェット・Cast・終了済みの空セッションなども混ざる。
 * v1.2.2 までは `STATE_PLAYING || STATE_BUFFERING` か `metadata != null` だけで
 * 先頭を選んでいたため、曲名だけ持つ操作できないセッションを掴むと
 * 「表示は出るがボタンが効かない」状態になった。
 *
 * ここでは「実際に再生操作を受け付けるセッション」を最優先し、その中で
 * 再生中・メタデータありを優先する点付けを行う。Android の型を持たないので
 * そのままユニットテストできる。
 */

/** `PlaybackState.state` を、判定に要る粒度だけに落としたもの。 */
enum class MediaPlaybackStatus { NONE, STOPPED, PLAYING, BUFFERING, PAUSED, OTHER }

/** 1つのメディアセッションの、選択に要る情報だけを持つ。 */
data class MediaSessionCandidate(
    val packageName: String,
    val status: MediaPlaybackStatus,
    val capabilities: MediaCapabilities,
    val hasMetadata: Boolean,
    /** システムが返した順（0 が最優先）。同点のときの決め手にする。 */
    val order: Int,
    /** そのセッションが出している曲名。表示中の曲と同じセッションを選ぶのに使う（v1.3.3）。 */
    val title: String = ""
) {
    /** 再生/一時停止を受け付けるか。これが無いセッションは表示専用の可能性が高い。 */
    val canControlPlayback: Boolean get() = capabilities.canPlayPause
}

object MediaSessionSelection {

    /** 点が高いほど「操作対象にしたい」。 */
    fun score(candidate: MediaSessionCandidate): Int {
        var score = 0
        // 再生/一時停止を受け付けるセッションが最優先。表示専用セッションより必ず上に来る。
        if (candidate.capabilities.canPlayPause) score += 600
        // 曲送り・シークまでできるセッションは、同じ再生/一時停止でも少し優先する。
        if (candidate.capabilities.next || candidate.capabilities.previous) score += 40
        if (candidate.capabilities.seek) score += 40
        score += when (candidate.status) {
            MediaPlaybackStatus.PLAYING -> 300
            MediaPlaybackStatus.BUFFERING -> 250
            MediaPlaybackStatus.PAUSED -> 200
            MediaPlaybackStatus.OTHER -> 50
            MediaPlaybackStatus.STOPPED -> 0
            MediaPlaybackStatus.NONE -> -100
        }
        if (candidate.hasMetadata) score += 30
        return score
    }

    /**
     * 操作対象を選ぶ。同点ならシステムの優先順（先頭）を採る。
     * 候補が空なら null。
     */
    fun select(candidates: List<MediaSessionCandidate>): MediaSessionCandidate? {
        var best: MediaSessionCandidate? = null
        var bestScore = Int.MIN_VALUE
        for (candidate in candidates) {
            val score = score(candidate)
            if (score > bestScore) {
                best = candidate
                bestScore = score
            }
        }
        return best
    }

    /**
     * 操作の宛先として並べ替える（v1.3.3）。
     *
     * 再生操作は「画面に出している曲を鳴らしているセッション」へ送りたい。
     * アプリ（パッケージ）と曲名が一致するセッションを強く優先し、そのうえで
     * 再生中か・操作できるかで並べる。曲名が同じ別セッション（ウィジェット等）より、
     * パッケージが一致して再生中のセッションが先に来る。
     */
    fun rankForCommand(
        candidates: List<MediaSessionCandidate>,
        displayPackage: String,
        displayTitle: String
    ): List<MediaSessionCandidate> =
        candidates.sortedByDescending { commandScore(it, displayPackage, displayTitle) }

    /** 操作の宛先としての点。高いほど優先。 */
    fun commandScore(
        candidate: MediaSessionCandidate,
        displayPackage: String,
        displayTitle: String
    ): Int {
        var points = score(candidate)
        if (displayPackage.isNotEmpty() && candidate.packageName == displayPackage) points += 1_000
        if (displayTitle.isNotEmpty() && candidate.title == displayTitle) points += 200
        return points
    }

    /**
     * 曲名・ジャケットを出す価値があるか。
     * 空セッション（NONE でメタデータも操作も無い）は、画面に何も出せないので除外する。
     */
    fun isDisplayable(candidate: MediaSessionCandidate): Boolean =
        candidate.hasMetadata || candidate.status == MediaPlaybackStatus.PLAYING ||
            candidate.status == MediaPlaybackStatus.BUFFERING ||
            candidate.status == MediaPlaybackStatus.PAUSED ||
            candidate.capabilities.hasTransport
}
