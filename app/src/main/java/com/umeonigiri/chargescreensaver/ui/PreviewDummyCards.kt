package com.umeonigiri.chargescreensaver.ui

import android.content.Context
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.umeonigiri.chargescreensaver.lyrics.LyricLine
import com.umeonigiri.chargescreensaver.notifications.NotificationCard
import com.umeonigiri.chargescreensaver.service.MediaInfoState

/**
 * プレビュー用の仮データ（v2.0.4）。
 *
 * 依頼：「通常画面の通知カード、音楽カードもプレビューの時に仮の同じサイズのカードを出しておいてほしい。
 * 今のままだと小さなカードになってるから」。
 *
 * プレビュー中は再生中の曲が無いことや通知が来ていないことが多く、そのままでは
 * 音楽カード・歌詞・通知カードが非表示（小さな目印だけ）になって本番のサイズ感が
 * つかめなかった。本番と同じコンポーザブルへそのまま渡せるダミーデータをここに置き、
 * **サイズ・幅・フォントスケールは本番と完全に同じ**で描く。
 */

/** プレビュー用の仮の曲（音楽カードを本番と同じ寸法で描くため）。 */
internal val PreviewDummyMedia: MediaInfoState = MediaInfoState(
    isActive = true,
    title = "曲名がここに表示されます",
    artist = "アーティスト名",
    isPlaying = false,
    positionMs = 86_000L,
    durationMs = 218_000L,
    playbackSpeed = 1f
)

/** プレビュー用の仮の歌詞（歌詞パネルを本番と同じ寸法で描くため）。 */
internal val PreviewDummyLyrics: List<LyricLine> = listOf(
    LyricLine(timeMs = 0L, text = "サンプル歌詞 1行目（前の行）", endMs = 20_000L),
    LyricLine(timeMs = 20_000L, text = "サンプル歌詞 2行目（前の行）", endMs = 40_000L),
    LyricLine(timeMs = 40_000L, text = "サンプル歌詞 3行目（前の行）", endMs = 60_000L),
    LyricLine(timeMs = 60_000L, text = "サンプル歌詞 4行目（前の行）", endMs = 80_000L),
    LyricLine(timeMs = 80_000L, text = "サンプル歌詞：いま歌っている行です", endMs = 100_000L),
    LyricLine(timeMs = 100_000L, text = "サンプル歌詞：次の行です", endMs = 120_000L),
    LyricLine(timeMs = 120_000L, text = "サンプル歌詞：その次の行です", endMs = 140_000L)
)

/** プレビュー用の仮の通知カードの ID（本物の通知とぶつからない負の値）。 */
internal const val PREVIEW_DUMMY_NOTIFICATION_ID = -1001L

/**
 * プレビュー用の仮の通知カード（v2.0.4）。
 *
 * v2.0.6: 端末にインストールされている実アプリ（LINE・Gmail など）を探して、そのアプリ名や
 * アイコンを使うことはやめた。実在の特定アプリ名を出さない汎用的な仮カードとして、
 * アプリ名は「サンプルアプリ」、アイコンは ChargeClock 自身のアイコンを使う。
 * タイトル・本文入りで本番と同じ [NotificationCard] を作る。
 */
internal fun buildPreviewDummyNotificationCard(context: Context): NotificationCard? {
    val pm = context.packageManager
    // 実在の特定アプリ名・アイコンは使わず、ChargeClock 自身のアイコンで汎用の仮カードを作る。
    val icon = runCatching {
        context.applicationInfo.loadIcon(pm).toBitmap(96, 96).asImageBitmap()
    }.getOrNull() ?: return null

    return NotificationCard(
        id = PREVIEW_DUMMY_NOTIFICATION_ID,
        packageName = "com.umeonigiri.chargescreensaver.preview",
        appName = "サンプルアプリ",
        sender = "通知のタイトル",
        body = "ここに通知の本文が表示されます（プレビュー用の仮カード）",
        showBody = true,
        postedAtMs = System.currentTimeMillis(),
        icon = icon,
        isSenderIcon = false,
        appIcon = null,
        key = "preview_dummy_notification"
    )
}
