@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.umeonigiri.chargescreensaver.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.umeonigiri.chargescreensaver.data.AppSettings
import com.umeonigiri.chargescreensaver.data.NewsFeed
import com.umeonigiri.chargescreensaver.data.NewsRefreshInterval
import com.umeonigiri.chargescreensaver.data.NewsSettings
import com.umeonigiri.chargescreensaver.data.NewsUrl
import com.umeonigiri.chargescreensaver.data.SampleNewsFeeds
import com.umeonigiri.chargescreensaver.news.NewsArticle
import com.umeonigiri.chargescreensaver.news.NewsUiState
import com.umeonigiri.chargescreensaver.ui.widgets.NewsTickerWidget
import com.umeonigiri.chargescreensaver.ui.widgets.NewsWidgetColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * v2.1.3: RSS ニュースの設定を編集する中身。
 * 共通設定の「ニュース」画面と、レイアウト編集画面の「ニュース・通知」の両方から使う。
 */
@Composable
internal fun NewsSettingsEditor(
    news: NewsSettings,
    onNewsChange: (NewsSettings) -> Unit,
    newsState: NewsUiState,
    onRefreshNews: (NewsSettings) -> Unit,
    /** レイアウトごとの表示 ON/OFF の案内を出すか（旧共通カテゴリーで使うときだけ true）。 */
    showLayoutVisibilityInfo: Boolean = false
) {
    val colorScheme = MaterialTheme.colorScheme
    val haptics = currentSettingHaptics()
    val tickerSpeed = news.safeTickerSpeed
    val tickerCount = news.maxTickerItems.coerceIn(NewsSettings.MIN_TICKER, NewsSettings.MAX_TICKER)
    val previewArticles = remember(newsState.ticker, tickerCount) {
        tickerPreviewArticles(newsState, tickerCount)
    }
    val previewColors = NewsWidgetColors(
        container = colorScheme.surfaceContainerHighest,
        title = colorScheme.onSurface,
        secondary = colorScheme.onSurfaceVariant,
        accent = colorScheme.primary,
        subtle = colorScheme.outlineVariant,
        placeholder = colorScheme.surfaceContainerHigh
    )

    var editingFeed by remember { mutableStateOf<NewsFeed?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<NewsFeed?>(null) }

    // 1) 表示
    // v2.1.0: ニュースカード・テロップの表示 ON/OFF はレイアウトごとの設定（LayoutVisibility）へ移行。
    //   ここは共通の取得設定（RSS を使うか・フィード・更新間隔など）だけを持つ。
    SettingsGroupCard(title = "ニュース表示") {
        SettingToggle(
            label = "RSS ニュースを使う",
            subtitle = "登録した RSS フィードからニュースを取得して表示します（汎用 RSS ビューア）。OFFにすると取得も表示もしません",
            checked = news.enabled
        ) { v ->
            onNewsChange(news.copy(enabled = v))
        }
        if (showLayoutVisibilityInfo) {
            SettingsGroupDivider()
            SettingInfoRow(
                title = "ニュースカード／テロップを表示するかはレイアウトごと",
                subtitle = "「画面設定」→「レイアウト」で各レイアウトを開き、「ニュース」の項目からカード・テロップの表示 ON/OFF を切り替えられます。" +
                    "時間帯で表示しないレイアウトに切り替わっても、別の時間帯で必要な RSS の取得は止めません。"
            )
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    // 2) ニューステロップ（v2.0.1: 速度・プレビュー・表示件数）
    SettingsGroupCard(title = "ニューステロップ") {
        // スクロール速度（時間ベース: dp/秒）。記事の件数や文字数には依存しない。
        PercentSliderRow(
            label = "スクロール速度",
            value = tickerSpeed,
            range = NewsSettings.MIN_TICKER_SPEED..NewsSettings.MAX_TICKER_SPEED,
            step = NewsSettings.TICKER_SPEED_STEP,
            display = "$tickerSpeed dp/秒",
            fontSizeSp = 14f,
            showRangeLabels = true
        ) { v ->
            val clamped = v.coerceIn(NewsSettings.MIN_TICKER_SPEED, NewsSettings.MAX_TICKER_SPEED)
            onNewsChange(news.copy(tickerSpeedDpPerSec = clamped))
        }
        Text(
            text = "目安: ${tickerSpeedGuide(tickerSpeed)}（1秒間に約 ${tickerSpeed}dp 進みます）。" +
                "記事の件数や文字数が変わっても同じ速度で流れます。",
            color = colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "プレビュー",
            color = colorScheme.onSurface,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.height(4.dp))
        NewsTickerWidget(
            articles = previewArticles,
            colors = previewColors,
            onOpen = {},
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp),
            speedDpPerSec = tickerSpeed.toFloat()
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "本番と同じスクロール処理・速度計算です。スライダーを動かすとすぐに反映されます。" +
                "届いた見出しがまだ無いときはサンプルを流します。",
            color = colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        SettingsGroupDivider()
        // テロップに流す記事の件数（カードの件数とは独立）
        PercentSliderRow(
            label = "テロップに流す件数",
            value = tickerCount,
            range = NewsSettings.MIN_TICKER..NewsSettings.MAX_TICKER,
            step = 1,
            display = "${tickerCount}件",
            fontSizeSp = 14f,
            showRangeLabels = true
        ) { v ->
            val clamped = v.coerceIn(NewsSettings.MIN_TICKER, NewsSettings.MAX_TICKER)
            onNewsChange(news.copy(maxTickerItems = clamped))
        }
        Text(
            text = "1〜20件の範囲で設定できます。取得できた記事が設定件数に満たないときは、" +
                "取得できた分だけ表示します。ニュースカードの件数とは別に設定できます。",
            color = colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
        )
    }

    Spacer(modifier = Modifier.height(16.dp))

    // 3) 取得と表示件数
    SettingsGroupCard(title = "取得と表示件数") {
        SettingSegmentRow(
            title = "更新間隔",
            subtitle = "表示中・プレビュー中に、この間隔で自動更新します",
            options = NewsRefreshInterval.entries.map { it to it.label },
            selected = news.refreshInterval
        ) { interval ->
            onNewsChange(news.copy(refreshInterval = interval))
        }
        SettingsGroupDivider()
        val cardValues = listOf(3, 5, 8, 10)
        val cardOptions = cardValues.map { value -> value to "${value}件" }
        val selectedCardValue = nearestOption(news.maxCards, cardValues)
        SettingSegmentRow(
            title = "カードの最大件数",
            options = cardOptions,
            selected = selectedCardValue
        ) { value ->
            onNewsChange(news.copy(maxCards = value))
        }
        SettingsGroupDivider()
        SettingToggle(
            label = "カードに記事画像を表示",
            subtitle = "画像がない記事・読み込めないときは代わりにアイコンを表示します",
            checked = news.showCardImages
        ) { v ->
            onNewsChange(news.copy(showCardImages = v))
        }
        SettingsGroupDivider()
        SettingToggle(
            label = "カードに配信元・日時を表示",
            subtitle = null,
            checked = news.showCardSourceAndTime
        ) { v ->
            onNewsChange(news.copy(showCardSourceAndTime = v))
        }
        SettingsGroupDivider()
        SettingToggle(
            label = "カードとテロップで同じ記事を重複させない",
            subtitle = "テロップはカードに出ていない記事から流します（記事が少ないときは同じ記事も流れます）",
            checked = news.avoidCardsTickerDuplicates
        ) { v ->
            onNewsChange(news.copy(avoidCardsTickerDuplicates = v))
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    // 3) 取得状況・更新
    SettingsGroupCard(title = "取得状況・更新") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp)
        ) {
            Text(
                text = if (newsState.isLoading) "更新中…" else "最終更新: ${formatNewsTimestamp(newsState.lastUpdatedMs)}",
                color = colorScheme.onSurface,
                fontSize = 14.sp
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = when {
                    !news.enabled -> "ニュース表示がOFFです"
                    news.enabledFeeds.isEmpty() -> "有効なフィードがありません"
                    newsState.allCount == 0 && !newsState.lastError.isNullOrBlank() ->
                        "取得できませんでした（オフライン時は前回の記事を表示します）"
                    newsState.allCount == 0 -> "まだ記事を取得していません"
                    else -> "表示できる記事 ${newsState.allCount}件 · フィード ${news.enabledFeeds.size}件"
                },
                color = colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
            if (!newsState.lastError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "最後のエラー: ${newsState.lastError}（前回の記事はそのまま表示します）",
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
            }
        }
        SettingsGroupDivider()
        Column(modifier = Modifier.padding(vertical = 6.dp)) {
            FilledTonalButton(
                onClick = {
                    haptics.click()
                    onRefreshNews(news)
                },
                enabled = !newsState.isLoading && news.enabledFeeds.isNotEmpty(),
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
            ) {
                Icon(
                    imageVector = AppIcons.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("今すぐ更新", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "通信できないときは、前回取得した記事を端末内のキャッシュから表示します。" +
                    "フィードは端末から直接読み込み、通信中・失敗中でも画面は止まりません。",
                color = colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
        }
        val visibleStatuses = newsState.statuses.filter { status ->
            news.feeds.any { it.id == status.feedId }
        }
        if (visibleStatuses.isNotEmpty()) {
            SettingsGroupDivider()
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                Text(
                    text = "フィードごとの状況",
                    color = colorScheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(4.dp))
                visibleStatuses.forEach { status ->
                    val parts = ArrayList<String>()
                    parts.add(status.title)
                    if (status.articleCount > 0) parts.add("${status.articleCount}件")
                    if (status.fetchedAtMs > 0L) parts.add(formatNewsTimeShort(status.fetchedAtMs))
                    if (!status.error.isNullOrBlank()) parts.add("失敗: ${status.error}")
                    Text(
                        text = parts.joinToString(" · "),
                        color = if (!status.error.isNullOrBlank()) {
                            colorScheme.error.copy(alpha = 0.9f)
                        } else {
                            colorScheme.onSurfaceVariant
                        },
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        modifier = Modifier.padding(vertical = 1.dp)
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    // 4) 登録フィード
    SettingsGroupCard(title = "登録フィード（${news.feeds.size}件）") {
        if (news.feeds.isEmpty()) {
            SettingInfoRow(
                title = "フィードがありません",
                subtitle = "下の「フィードを追加」、またはサンプルから追加してください。"
            )
        } else {
            news.feeds.forEachIndexed { index, feed ->
                if (index > 0) SettingsGroupDivider()
                FeedRow(
                    feed = feed,
                    onToggle = { enabled ->
                        onNewsChange(
                            news.copy(
                                feeds = news.feeds.map { f ->
                                    if (f.id == feed.id) f.copy(enabled = enabled) else f
                                }
                            )
                        )
                    },
                    onEdit = { editingFeed = feed },
                    onDelete = { pendingDelete = feed }
                )
            }
        }
        SettingsGroupDivider()
        Column(modifier = Modifier.padding(vertical = 6.dp)) {
            FilledTonalButton(
                onClick = {
                    haptics.click()
                    showAddDialog = true
                },
                enabled = news.feeds.size < NewsSettings.MAX_FEEDS,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(CcTouch.CompactMin)
            ) {
                Icon(
                    imageVector = AppIcons.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("フィードを追加", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
            if (news.feeds.size >= NewsSettings.MAX_FEEDS) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "登録できるフィードは最大 ${NewsSettings.MAX_FEEDS} 件です",
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 11.sp
                )
            }
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // 5) サンプルから追加
    val existingUrls = news.feeds.map { it.url.trim().lowercase(Locale.US) }.toSet()
    val samples = SampleNewsFeeds.all.filter { it.url.lowercase(Locale.US) !in existingUrls }
    if (samples.isNotEmpty()) {
        SettingsGroupCard(title = "サンプルから追加") {
            samples.forEachIndexed { index, sample ->
                if (index > 0) SettingsGroupDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 8.dp)
                    ) {
                        Text(sample.title, color = colorScheme.onSurface, fontSize = 14.sp)
                        Text(
                            text = sample.url,
                            color = colorScheme.onSurfaceVariant,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            haptics.click()
                            if (news.feeds.size < NewsSettings.MAX_FEEDS) {
                                val baseId = "sample-${sample.key}"
                                val id = if (news.feeds.none { it.id == baseId }) {
                                    baseId
                                } else {
                                    newFeedId(news.feeds)
                                }
                                val feed = NewsFeed(
                                    id = id,
                                    url = sample.url,
                                    title = sample.title,
                                    enabled = true
                                )
                                onNewsChange(news.copy(feeds = news.feeds + feed))
                            }
                        },
                        enabled = news.feeds.size < NewsSettings.MAX_FEEDS,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text("追加", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "サンプルは 2026-12-17 時点で取得を確認したフィードです。" +
                    "NHK・Yahoo! などは利用規約上「個人利用のみ」の表記があるため、" +
                    "汎用ビューアとして利用者自身の端末から読み込む形にしています。",
                color = colorScheme.onSurfaceVariant,
                fontSize = 10.sp,
                lineHeight = 14.sp
            )
        }
    }

    // 追加ダイアログ
    if (showAddDialog) {
        NewsFeedDialog(
            feed = null,
            existingFeeds = news.feeds,
            onDismiss = { showAddDialog = false },
            onSave = { title, url ->
                if (news.feeds.size < NewsSettings.MAX_FEEDS) {
                    val feed = NewsFeed(
                        id = newFeedId(news.feeds),
                        url = url,
                        title = title,
                        enabled = true
                    )
                    onNewsChange(news.copy(feeds = news.feeds + feed))
                }
                showAddDialog = false
            }
        )
    }

    // 編集ダイアログ
    val editTarget = editingFeed
    if (editTarget != null) {
        NewsFeedDialog(
            feed = editTarget,
            existingFeeds = news.feeds,
            onDismiss = { editingFeed = null },
            onSave = { title, url ->
                onNewsChange(
                    news.copy(
                        feeds = news.feeds.map { f ->
                            if (f.id == editTarget.id) f.copy(title = title, url = url) else f
                        }
                    )
                )
                editingFeed = null
            }
        )
    }

    // 削除の確認
    val deleteTarget = pendingDelete
    if (deleteTarget != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("フィードを削除") },
            text = {
                Text(
                    "「${deleteTarget.displayTitle}」を登録フィードから削除しますか？\n" +
                        "（このフィードの記事は表示されなくなります）"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    haptics.click()
                    onNewsChange(
                        news.copy(
                            feeds = news.feeds.filterNot { it.id == deleteTarget.id }
                        )
                    )
                    pendingDelete = null
                },
    shapes = ButtonDefaults.shapes()
) {
                    Text("削除")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }, shapes = ButtonDefaults.shapes()) {
                    Text("キャンセル")
                }
            }
        )
    }
}

/** 登録フィード1件の行（ON/OFF・表示名・URL・編集・削除）。 */
@Composable
private fun FeedRow(
    feed: NewsFeed,
    onToggle: (Boolean) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            androidx.compose.material3.Switch(
                checked = feed.enabled,
                onCheckedChange = onToggle
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = feed.displayTitle,
                    color = colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = feed.url,
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End
        ) {
            TextButton(onClick = onEdit, shapes = ButtonDefaults.shapes()) {
                Text("編集", fontSize = 12.sp)
            }
            TextButton(onClick = onDelete, shapes = ButtonDefaults.shapes()) {
                Text("削除", fontSize = 12.sp, color = colorScheme.error)
            }
        }
    }
}

/** フィードの追加・編集ダイアログ（URL の検証と重複チェックつき）。 */
@Composable
private fun NewsFeedDialog(
    feed: NewsFeed?,
    existingFeeds: List<NewsFeed>,
    onDismiss: () -> Unit,
    onSave: (title: String, url: String) -> Unit
) {
    var title by remember(feed) { mutableStateOf(feed?.title ?: "") }
    var url by remember(feed) { mutableStateOf(feed?.url ?: "") }
    var error by remember(feed) { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (feed == null) "フィードを追加" else "フィードを編集") },
        text = {
            Column {
                OutlinedTextField(
                    shape = MaterialTheme.shapes.medium,
                    value = url,
                    onValueChange = {
                        url = it
                        error = null
                    },
                    label = { Text("RSS / Atom の URL") },
                    placeholder = { Text("https://example.com/feed.xml") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    shape = MaterialTheme.shapes.medium,
                    value = title,
                    onValueChange = {
                        title = it
                        error = null
                    },
                    label = { Text("表示名（任意）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "RSS 2.0 / RSS 1.0（RDF）/ Atom に対応しています。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp
                )
                val message = error
                if (message != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = message,
                        color = MaterialTheme.colorScheme.error,
                        fontSize = 12.sp
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val trimmedUrl = NewsUrl.normalizeFeedUrl(url)
                val trimmedTitle = title.trim().take(80)
                when {
                    trimmedUrl.isEmpty() -> error = "URL を入力してください"
                    !NewsUrl.isValidFeedUrl(trimmedUrl) ->
                        error = "http:// または https:// で始まる正しい URL を入力してください"
                    existingFeeds.any {
                        it.id != feed?.id && it.url.trim().equals(trimmedUrl, ignoreCase = true)
                    } -> error = "同じ URL のフィードが既に登録されています"
                    else -> onSave(trimmedTitle, trimmedUrl)
                }
            },
    shapes = ButtonDefaults.shapes()
) {
                Text("保存")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text("キャンセル")
            }
        }
    )
}

/** 登録済みと重ならないフィード ID を作る。 */
internal fun newFeedId(existing: List<NewsFeed>): String {
    val used = existing.map { it.id }.toSet()
    var attempt = 0
    while (attempt < 20) {
        val id = "user-" + UUID.randomUUID().toString().take(8)
        if (id !in used) return id
        attempt++
    }
    return "user-" + System.currentTimeMillis().toString(16)
}

/**
 * v2.0.1: ニュース設定用の数値スライダー（刻みに丸めて onChange へ渡す）。
 *
 * 表示値は呼び出し側で整形する（例: "46 dp/秒"、"8件"）。
 */
/** 速度（dp/秒）の目安を短い言葉で表す。 */
private fun tickerSpeedGuide(speedDpPerSec: Int): String = when {
    speedDpPerSec < 25 -> "ゆっくり"
    speedDpPerSec < 55 -> "ふつう"
    speedDpPerSec < 90 -> "はやめ"
    else -> "かなり速い"
}

/** プレビュー用の記事。届いた見出しがあればそれを使い、無ければサンプルを流す。 */
private fun tickerPreviewArticles(state: NewsUiState, maxItems: Int): List<NewsArticle> {
    val limit = maxItems.coerceIn(NewsSettings.MIN_TICKER, NewsSettings.MAX_TICKER)
    val real = state.ticker.take(limit)
    if (real.isNotEmpty()) return real
    val samples = listOf(
        "ニュースの見出しがここを右から左へ流れます（プレビュー）",
        "記事が少なくても多くても同じ速さで進みます",
        "スライダーを動かすと即座に速さが変わります"
    )
    return samples.take(limit).mapIndexed { index, title ->
        NewsArticle(
            id = "preview-$index",
            title = title,
            link = "https://example.com/chargeclock/preview/$index",
            source = "プレビュー"
        )
    }
}

/** 近い選択肢へ寄せる（保存値が選択肢にないときの表示用）。 */
private fun nearestOption(value: Int, options: List<Int>): Int {
    if (options.isEmpty()) return value
    return options.minByOrNull { kotlin.math.abs(it - value) } ?: value
}

private fun formatNewsTimestamp(ms: Long): String {
    if (ms <= 0L) return "まだありません"
    return runCatching {
        SimpleDateFormat("M/d HH:mm", Locale.JAPAN).format(Date(ms))
    }.getOrDefault("まだありません")
}

private fun formatNewsTimeShort(ms: Long): String = runCatching {
    SimpleDateFormat("M/d HH:mm", Locale.JAPAN).format(Date(ms))
}.getOrDefault("")

