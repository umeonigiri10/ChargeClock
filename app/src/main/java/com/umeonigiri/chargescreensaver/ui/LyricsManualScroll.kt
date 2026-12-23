package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.lyrics.LyricLine
import com.umeonigiri.chargescreensaver.lyrics.LyricsTiming

/**
 * 歌詞の手動スクロール（v1.9.17）。
 *
 * 依頼メール（2026-12-16 22:07「歌詞表示3点」）:
 *  - 曲全体の歌詞をユーザー自身で上下にスワイプして閲覧できる。
 *  - ユーザーが手動スクロールしている間は、自動追従による再生位置への引き戻しを停止する。
 *  - 最後の手動操作から [MANUAL_SCROLL_IDLE_MS] 操作がなければ、現在の再生位置の歌詞へ
 *    滑らかに戻す。
 *  - 各歌詞行をタップすると、その行の開始時刻へ曲をシークする。シークには既存の
 *    `onSeekTo` を使い、歌詞タイミング調整値（[LyricsTiming]）との整合を保つ。
 *
 * Android の型を持たない値と計算だけをここに置き、通常画面（`LyricsPanel`）と
 * プレーヤーモードの歌詞タブ（`PlayerLyricShelfView`）が同じ値を見る。
 */
internal object LyricsManualScroll {

    /** 最後の手動操作からこの時間（ms）操作がなければ、自動追従へ戻す。 */
    const val MANUAL_SCROLL_IDLE_MS = 5_000L

    /** 自動追従へ戻るときに、現在の歌詞の位置へ滑らかに移動するアニメーションの基準時間（ms）。 */
    const val RETURN_ANIMATION_BASE_MS = 520

    /** 手動スクロールの一覧から、実際の歌詞（間奏の空行を除く）だけを取り出す。 */
    fun textLines(lines: List<LyricLine>): List<LyricLine> = lines.filterNot { it.isInterlude }

    /**
     * 歌詞の行をタップしたときのシーク先（曲の再生位置、ms）。
     *
     * 歌詞は [LyricsTiming.apply] で「再生位置 + timingOffsetMs」の位置を見ている。
     * そのため、その行の歌詞が始まる瞬間の再生位置は `lineTimeMs - timingOffsetMs` になる。
     * これを守らないと、シーク直後に歌詞の同期位置がずれて別の行が現在行に見える。
     */
    fun seekPositionMs(lineTimeMs: Long, timingOffsetMs: Int): Long =
        (lineTimeMs - timingOffsetMs.toLong()).coerceAtLeast(0L)

    /** 手動操作から [nowMs] までの経過が [idleMs] 以上か（＝自動追従に戻してよいか）。 */
    fun isIdle(
        lastManualInputMs: Long,
        nowMs: Long,
        idleMs: Long = MANUAL_SCROLL_IDLE_MS
    ): Boolean = lastManualInputMs <= 0L || nowMs - lastManualInputMs >= idleMs

    /** 自動追従へ戻すときのアニメーション時間（アプリ共通の0.75倍速）。 */
    fun returnAnimationMillis(): Int = RETURN_ANIMATION_BASE_MS.motionMillis()
}
