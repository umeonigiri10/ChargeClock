@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.umeonigiri.chargescreensaver.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.umeonigiri.chargescreensaver.data.AtMusicArtCache
import com.umeonigiri.chargescreensaver.data.AtMusicArtist
import com.umeonigiri.chargescreensaver.data.AtMusicHighlight
import com.umeonigiri.chargescreensaver.data.AtMusicPeriod
import com.umeonigiri.chargescreensaver.data.AtMusicPeriodLabel
import com.umeonigiri.chargescreensaver.data.AtMusicQuery
import com.umeonigiri.chargescreensaver.data.AtMusicRepository
import com.umeonigiri.chargescreensaver.data.AtMusicSnapshot
import com.umeonigiri.chargescreensaver.data.AtMusicSong
import com.umeonigiri.chargescreensaver.data.AtMusicText
import com.umeonigiri.chargescreensaver.service.AtMusicMonitor
import com.umeonigiri.chargescreensaver.service.MediaSessionHolder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * v2.5.27: 設定カテゴリー「at Music」の画面（再生統計）。
 *
 * 本家『Music Widget』（うらん @zip629）の at Music の最新デザインに合わせて作り直した:
 *  - 背景はテーマ色の暗色＋半透明の有機シェイプ＋極細の波線（シードは画面を開くたびランダム）
 *  - ヘッダーは極太の「at Music」＋右上に「2026/12 ⌄」の期間ドロップダウン
 *  - 「再生時間」＋超大きな数字のヒーロー（7日グラフは廃止）
 *  - 「よく聴いた曲」（1〜3位は M3E シェイプバッジ）と「よく聴いたアーティスト」＋「全て見る ›」
 *  - 詳細画面は「よく聴いた曲」「よく聴いたアーティスト」の2タブを横スワイプ（HorizontalPager）で切替、
 *    再生中の曲・アーティストの行はピルで強調
 *  - 下部ドックはタブ＋検索（押すと検索バーへモーフ）、右下に丸い共有ボタン（X で共有にも対応）
 *  - フッターに実際のカウント基準を表示
 * 既存の集計ロジック・保存形式は変えない（AtMusicRepository / AtMusicTracker）。
 */
internal enum class AtMusicPane { SUMMARY, DETAIL }

@Composable
internal fun AtMusicScreen(
    hasNotificationAccess: Boolean,
    onOpenNotificationAccessSettings: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val version by AtMusicRepository.version.collectAsState()
    var enabled by remember { mutableStateOf(AtMusicRepository.isEnabled(context)) }
    var showArt by remember { mutableStateOf(AtMusicRepository.isShowArt(context)) }
    var period by remember { mutableStateOf(AtMusicRepository.currentPeriod()) }

    // 集計が変わるたび（再生中は約1秒ごと）と期間を変えたときに読み直す。
    val snapshot = remember(version, period) { AtMusicRepository.snapshot(context, period) }
    val periods = remember(version) { AtMusicRepository.periods(context) }
    // v2.5.12: サムネイルの保存・削除でも数と表示を更新する。
    val artVersion by AtMusicArtCache.version.collectAsState()
    val artCount = remember(artVersion, showArt) { AtMusicArtCache.count(context) }

    // いま再生中の曲（詳細画面の行をピルで強調する）。
    val media by MediaSessionHolder.state.collectAsState()
    val currentTitle = if (media.isActive) media.title else null
    val currentArtist = if (media.isActive) media.artist else null

    var pane by remember { mutableStateOf(AtMusicPane.SUMMARY) }
    var detailStartPage by remember { mutableIntStateOf(0) }
    var searchActive by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var periodMenuOpen by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var shareNote by remember { mutableStateOf<String?>(null) }
    var shareMenuOpen by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // 共有カードの色は、テーマの色から先に作っておく（クリック時には @Composable を呼べない）。
    val sharePalette = atMusicSharePalette()
    // 背景のシードは画面を開くたびにランダム（曲ごとに固定しない）。
    val backdropSeed = remember { Random.nextInt() }
    val pagerState = rememberPagerState(pageCount = { 2 })

    // 詳細画面のタブ位置（ドックの選択状態に使う）。
    val detailTab = pagerState.currentPage

    fun openDetail(tab: Int) {
        detailStartPage = tab
        pane = AtMusicPane.DETAIL
    }

    fun shareStats(toX: Boolean) {
        scope.launch {
            shareNote = "画像を作っています…"
            val palette = sharePalette
            val snap = snapshot
            val bitmap = withContext(Dispatchers.IO) {
                AtMusicShareCard.render(snap, emptyList(), palette)
            }
            val file = withContext(Dispatchers.IO) {
                AtMusicShareCard.save(context, bitmap, snap.period)
            }
            val intent = if (toX) {
                AtMusicShareCard.xShareIntent(context, file, AtMusicShareCard.shareText(snap))
            } else {
                AtMusicShareCard.shareIntent(context, file)
            }
            runCatching { context.startActivity(intent) }
                .onFailure { shareNote = "共有シートを開けませんでした" }
                .onSuccess { shareNote = null }
        }
    }

    // 戻る操作: 検索中なら検索を閉じる → 詳細なら概要へ → 設定へ。
    BackHandler(enabled = searchActive) {
        searchActive = false
        query = ""
    }
    BackHandler(enabled = !searchActive && pane == AtMusicPane.DETAIL) {
        pane = AtMusicPane.SUMMARY
    }

    Box(modifier = Modifier.fillMaxSize().background(colorScheme.surface)) {
        // 背景（テーマ色＋有機シェイプ＋波線）。
        AtMusicBackdrop(seed = backdropSeed, modifier = Modifier.fillMaxSize())

        if (pane == AtMusicPane.SUMMARY) {
            SummaryPane(
                snapshot = snapshot,
                period = period,
                periods = periods,
                enabled = enabled,
                hasNotificationAccess = hasNotificationAccess,
                periodMenuOpen = periodMenuOpen,
                onPeriodMenuOpenChange = { periodMenuOpen = it },
                onSelectPeriod = { next -> period = next; periodMenuOpen = false },
                onBack = onBack,
                onOpenSettings = { showSettings = true },
                onOpenSongs = { openDetail(0) },
                onOpenArtists = { openDetail(1) }
            )
        } else {
            DetailPane(
                snapshot = snapshot,
                query = query,
                showArt = showArt,
                currentTitle = currentTitle,
                currentArtist = currentArtist,
                pagerState = pagerState,
                startPage = detailStartPage,
                onBackToSummary = { pane = AtMusicPane.SUMMARY }
            )
        }

        // 下部ドック（タブ＋検索のモーフ検索バー）＋共有ボタン。
        AtMusicBottomBar(
            modifier = Modifier.align(Alignment.BottomCenter),
            pane = pane,
            detailTab = detailTab,
            searchActive = searchActive,
            query = query,
            shareNote = shareNote,
            shareMenuOpen = shareMenuOpen,
            onShareMenuOpenChange = { shareMenuOpen = it },
            onShareImage = { shareStats(false) },
            onShareX = { shareStats(true) },
            onToggleSearch = { active ->
                searchActive = active
                if (active) {
                    if (pane == AtMusicPane.SUMMARY) openDetail(detailTab)
                } else {
                    query = ""
                }
            },
            onQueryChange = { query = it },
            onSelectSummary = { pane = AtMusicPane.SUMMARY },
            onSelectTab = { tab ->
                if (pane == AtMusicPane.SUMMARY) {
                    openDetail(tab)
                } else {
                    scope.launch { pagerState.animateScrollToPage(tab) }
                }
            }
        )
    }

    // 設定ダイアログ（集計 ON/OFF・ジャケット・通知アクセス・リセット）。
    if (showSettings) {
        AtMusicSettingsDialog(
            enabled = enabled,
            onEnabledChange = { next ->
                enabled = next
                AtMusicRepository.setEnabled(context, next)
                // v1.9.12: ON に戻したとき、すでに再生中の曲をその場から数え直す。
                AtMusicMonitor.onSettingChanged()
            },
            showArt = showArt,
            artCount = artCount,
            onShowArtChange = { next ->
                showArt = next
                AtMusicRepository.setShowArt(context, next)
            },
            hasNotificationAccess = hasNotificationAccess,
            onOpenNotificationAccess = {
                showSettings = false
                onOpenNotificationAccessSettings()
            },
            canReset = !snapshot.isEmpty,
            onRequestReset = {
                showSettings = false
                confirmReset = true
            },
            onDismiss = { showSettings = false }
        )
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("記録をリセットしますか？") },
            text = {
                Text("${snapshot.title}の記録を消します。この操作は取り消せません。")
            },
            confirmButton = {
                TextButton(onClick = {
                    AtMusicRepository.resetPeriod(context, period)
                    confirmReset = false
                    shareNote = null
                }, shapes = ButtonDefaults.shapes()) {
                    Text("リセット", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }, shapes = ButtonDefaults.shapes()) {
                    Text("やめる")
                }
            }
        )
    }
}

// ------------------------------------------------------------------ 概要画面 --

@Composable
private fun SummaryPane(
    snapshot: AtMusicSnapshot,
    period: AtMusicPeriod,
    periods: List<AtMusicPeriodLabel>,
    enabled: Boolean,
    hasNotificationAccess: Boolean,
    periodMenuOpen: Boolean,
    onPeriodMenuOpenChange: (Boolean) -> Unit,
    onSelectPeriod: (AtMusicPeriod) -> Unit,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSongs: () -> Unit,
    onOpenArtists: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 128.dp)
    ) {
        // 上段: 設定へ戻る＋at Music の設定。
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = colorScheme.surfaceContainerHigh
            ) {
                Icon(
                    imageVector = AppIcons.ArrowBack,
                    contentDescription = "設定に戻る",
                    tint = colorScheme.onSurface,
                    modifier = Modifier.padding(10.dp).size(22.dp)
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Surface(
                onClick = onOpenSettings,
                shape = CircleShape,
                color = colorScheme.surfaceContainerHigh
            ) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "at Music の設定",
                    tint = colorScheme.onSurface,
                    modifier = Modifier.padding(10.dp).size(22.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // ヘッダー: 極太「at Music」＋右上に年月ドロップダウン。
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "at Music",
                color = colorScheme.onSurface,
                fontSize = 40.sp,
                lineHeight = 44.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-1.4).sp,
                maxLines = 1,
                modifier = Modifier.weight(1f)
            )
            Box {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable { onPeriodMenuOpenChange(true) }
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = AtMusicText.shortPeriodText(period),
                        color = colorScheme.onSurface,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = (-0.5).sp,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Icon(
                        imageVector = AppIcons.ChevronDown,
                        contentDescription = "期間を選ぶ",
                        tint = colorScheme.onSurface,
                        modifier = Modifier.size(22.dp)
                    )
                }
                DropdownMenu(
                    expanded = periodMenuOpen,
                    onDismissRequest = { onPeriodMenuOpenChange(false) },
                    containerColor = colorScheme.surfaceContainerHighest
                ) {
                    for (entry in periods) {
                        PeriodMenuItem(
                            entry = entry,
                            selected = entry.period == period,
                            onClick = { onSelectPeriod(entry.period) }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // 再生時間（ヘッドホン＋ラベル＋超大きな数字）。
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = AppIcons.Headphones,
                contentDescription = null,
                tint = colorScheme.onSurface,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "再生時間",
                color = colorScheme.onSurface,
                fontSize = 14.sp
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        HeroDuration(snapshot.totalSeconds)

        if (!enabled) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "集計 OFF",
                color = colorScheme.error,
                fontSize = 13.sp
            )
        }

        if (!hasNotificationAccess) {
            Spacer(modifier = Modifier.height(10.dp))
            NotificationAccessBanner(onOpen = onOpenSettings)
        }

        Spacer(modifier = Modifier.height(18.dp))

        // よく聴いた曲（1〜3位をシェイプバッジで）。
        SectionHeader(title = "よく聴いた曲", onClick = onOpenSongs)
        Spacer(modifier = Modifier.height(4.dp))
        if (snapshot.songs.isEmpty()) {
            EmptyListRow()
        } else {
            snapshot.songs.take(3).forEachIndexed { index, song ->
                SummarySongRow(rankIndex = index, song = song)
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // よく聴いたアーティスト（数字＋回数・時間）。
        SectionHeader(title = "よく聴いたアーティスト", onClick = onOpenArtists)
        Spacer(modifier = Modifier.height(2.dp))
        if (snapshot.artists.isEmpty()) {
            EmptyListRow()
        } else {
            val shown = snapshot.artists.take(3)
            shown.forEachIndexed { index, artist ->
                SummaryArtistRow(
                    index = index,
                    artist = artist,
                    showDivider = index < shown.lastIndex
                )
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        // フッター注記: ChargeClock の実際のカウント基準。
        Text(
            text = AtMusicText.COUNTING_NOTE,
            color = colorScheme.onSurfaceVariant,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
    }
}

@Composable
private fun NotificationAccessBanner(onOpen: () -> Unit) {
    val colorScheme = MaterialTheme.colorScheme
    Column {
        Text(
            text = "集計には「通知へのアクセス」が必要です",
            color = colorScheme.error,
            fontSize = 12.sp,
            lineHeight = 17.sp
        )
        Spacer(modifier = Modifier.height(6.dp))
        FilledTonalButton(
            onClick = onOpen,
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().height(44.dp)
        ) {
            Text("通知アクセスを許可", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** 見出し（左）と「全て見る ›」（右）。 */
@Composable
private fun SectionHeader(title: String, onClick: () -> Unit) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = colorScheme.onSurface,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        Surface(onClick = onClick, shape = CircleShape, color = Color.Transparent) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("全て見る", color = colorScheme.onSurfaceVariant, fontSize = 13.sp)
                Icon(
                    imageVector = AppIcons.ChevronRight,
                    contentDescription = null,
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun EmptyListRow() {
    Text(
        text = "まだ記録がありません",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 13.sp,
        modifier = Modifier.padding(vertical = 10.dp)
    )
}

/** 概要「よく聴いた曲」の1行（シェイプバッジ＋曲名／アーティスト＋回数）。 */
@Composable
private fun SummarySongRow(rankIndex: Int, song: AtMusicSong) {
    val colorScheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RankBadge(rank = rankIndex + 1)
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = colorScheme.onSurface,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = song.artist,
                color = colorScheme.onSurfaceVariant,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = AtMusicText.playsText(song.plays),
            color = if (rankIndex == 0) colorScheme.primary else colorScheme.onSurfaceVariant,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

/** 概要「よく聴いたアーティスト」の1行（数字＋名前＋回数・時間）。 */
@Composable
private fun SummaryArtistRow(index: Int, artist: AtMusicArtist, showDivider: Boolean) {
    val colorScheme = MaterialTheme.colorScheme
    Column {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${index + 1}",
                color = if (index == 0) colorScheme.primary else colorScheme.onSurfaceVariant,
                fontSize = 16.sp,
                fontWeight = if (index == 0) FontWeight.Bold else FontWeight.Medium,
                modifier = Modifier.width(28.dp)
            )
            Text(
                text = artist.artist,
                color = colorScheme.onSurface,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = AtMusicText.playsAndTimeText(artist.plays, artist.seconds),
                color = colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
        }
        if (showDivider) {
            HorizontalDivider(color = colorScheme.onSurface.copy(alpha = 0.08f))
        }
    }
}

/**
 * ランキング上位の M3E シェイプバッジ（本家 at Music の見た目に合わせた）。
 *  1位: 4葉のクローバー型（アクセント色の塗り）
 *  2位: アーチ（ドーム）型（中間トーンの塗り）
 *  3位: 八角形（細い枠線・中空）
 */
@Composable
private fun RankBadge(rank: Int, modifier: Modifier = Modifier) {
    val colorScheme = MaterialTheme.colorScheme
    val numberColor = when (rank) {
        1 -> colorScheme.onPrimary
        2 -> colorScheme.onSurface
        else -> colorScheme.onSurface
    }
    Box(modifier = modifier.size(48.dp), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            when (rank) {
                1 -> {
                    // 4葉のクローバー（上下左右の4つの丸＋中央）。
                    val petal = w * 0.25f
                    val c = Offset(w / 2f, h / 2f)
                    val d = w * 0.22f
                    drawCircle(colorScheme.primary, radius = petal, center = Offset(c.x, c.y - d))
                    drawCircle(colorScheme.primary, radius = petal, center = Offset(c.x, c.y + d))
                    drawCircle(colorScheme.primary, radius = petal, center = Offset(c.x - d, c.y))
                    drawCircle(colorScheme.primary, radius = petal, center = Offset(c.x + d, c.y))
                    drawCircle(colorScheme.primary, radius = w * 0.24f, center = c)
                }
                2 -> {
                    // アーチ（ドーム）型。
                    val left = w * 0.14f
                    val right = w * 0.86f
                    val top = h * 0.12f
                    val bottom = h * 0.90f
                    val radius = (right - left) / 2f
                    val path = Path().apply {
                        moveTo(left, bottom)
                        lineTo(left, top + radius)
                        arcTo(Rect(left, top, right, top + radius * 2f), 180f, 180f, false)
                        lineTo(right, bottom)
                        close()
                    }
                    drawPath(path, lerp(colorScheme.surface, colorScheme.primary, 0.55f))
                }
                else -> {
                    // 八角形の枠線（中空）。
                    val path = Path()
                    val c = Offset(w / 2f, h / 2f)
                    val r = w * 0.40f
                    for (i in 0 until 8) {
                        val angle = (PI / 8.0 + i * PI / 4.0).toFloat()
                        val p = Offset(c.x + cos(angle) * r, c.y + sin(angle) * r)
                        if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
                    }
                    path.close()
                    drawPath(
                        path,
                        colorScheme.primary,
                        style = Stroke(width = 2.5.dp.toPx(), join = StrokeJoin.Round)
                    )
                }
            }
        }
        Text(
            text = "$rank",
            color = numberColor,
            fontSize = 22.sp,
            fontWeight = FontWeight.Black
        )
    }
}

/** 「53 時間 30 分」のヒーロー（数字は極大・単位は小さくベースライン付近）。 */
@Composable
private fun HeroDuration(totalSeconds: Long) {
    val colorScheme = MaterialTheme.colorScheme
    val (hours, minutes) = AtMusicText.heroParts(totalSeconds)
    AnimatedContent(
        targetState = hours to minutes,
        transitionSpec = {
            (fadeIn(tween(260.motionMillis())) +
                slideInVertically(tween(300.motionMillis(), easing = FastOutSlowInEasing)) { it / 3 } +
                scaleIn(initialScale = 0.94f)) togetherWith
                (fadeOut(tween(160.motionMillis())) +
                    slideOutVertically(tween(220.motionMillis())) { -it / 3 })
        },
        label = "heroDuration"
    ) { shown ->
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = shown.first.toString(),
                color = colorScheme.onSurface,
                fontSize = 72.sp,
                lineHeight = 72.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-2).sp
            )
            Text(
                text = "時間",
                color = colorScheme.onSurfaceVariant,
                fontSize = 15.sp,
                modifier = Modifier.padding(start = 4.dp, bottom = 13.dp)
            )
            Text(
                text = shown.second.toString(),
                color = colorScheme.onSurface,
                fontSize = 48.sp,
                lineHeight = 48.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-1).sp,
                modifier = Modifier.padding(start = 14.dp)
            )
            Text(
                text = "分",
                color = colorScheme.onSurfaceVariant,
                fontSize = 15.sp,
                modifier = Modifier.padding(start = 3.dp, bottom = 9.dp)
            )
        }
    }
}

@Composable
private fun PeriodMenuItem(
    entry: AtMusicPeriodLabel,
    selected: Boolean,
    onClick: () -> Unit
) {
    DropdownMenuItem(
        text = {
            Column {
                Text(
                    text = entry.title,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                )
                Text(
                    text = entry.subtitle,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        onClick = onClick
    )
}

// ------------------------------------------------------------------ 詳細画面 --

private val DetailPageTitles = listOf("よく聴いた曲", "よく聴いたアーティスト")

@Composable
private fun DetailPane(
    snapshot: AtMusicSnapshot,
    query: String,
    showArt: Boolean,
    currentTitle: String?,
    currentArtist: String?,
    pagerState: PagerState,
    startPage: Int,
    onBackToSummary: () -> Unit
) {
    val scope = rememberCoroutineScope()
    // 概要の「全て見る ›」から来たときは、そのタブへ移る。
    LaunchedEffect(startPage) {
        if (pagerState.currentPage != startPage) pagerState.scrollToPage(startPage.coerceIn(0, 1))
    }
    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize()
    ) { page ->
        val songs = remember(query, snapshot) { AtMusicQuery.filterSongs(snapshot.songs, query) }
        val artists = remember(query, snapshot) { AtMusicQuery.filterArtists(snapshot.artists, query) }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 0.dp,
                bottom = 136.dp
            )
        ) {
            // ヘッダー＋タブピルはリストの先頭にあり、スクロールで一緒に流れる。
            item { DetailHeader(pagerState = pagerState, onBackToSummary = onBackToSummary, onSelectTab = { tab -> scope.launch { pagerState.animateScrollToPage(tab) } }) }
            if (page == 0) {
                if (songs.isEmpty()) {
                    item { DetailEmptyRow(if (query.isBlank()) "まだ記録がありません" else "一致する曲がありません") }
                } else {
                    items(count = songs.size, key = { index -> "song-$index" }) { index ->
                        val song = songs[index]
                        DetailSongRow(
                            rank = snapshot.songs.indexOf(song) + 1,
                            song = song,
                            showArt = showArt,
                            highlighted = AtMusicHighlight.isPlayingSong(song, currentTitle)
                        )
                    }
                }
            } else {
                if (artists.isEmpty()) {
                    item { DetailEmptyRow(if (query.isBlank()) "まだ記録がありません" else "一致するアーティストがありません") }
                } else {
                    items(count = artists.size, key = { index -> "artist-$index" }) { index ->
                        val artist = artists[index]
                        DetailArtistRow(
                            rank = snapshot.artists.indexOf(artist) + 1,
                            artist = artist,
                            showDivider = index < artists.lastIndex,
                            highlighted = AtMusicHighlight.isPlayingArtist(artist, currentArtist)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailHeader(
    pagerState: PagerState,
    onBackToSummary: () -> Unit,
    onSelectTab: (Int) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onBackToSummary,
                shape = CircleShape,
                color = colorScheme.surfaceContainerHigh
            ) {
                Icon(
                    imageVector = AppIcons.ArrowBack,
                    contentDescription = "at Music へ戻る",
                    tint = colorScheme.onSurface,
                    modifier = Modifier.padding(10.dp).size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "at Music",
                color = colorScheme.onSurface,
                fontSize = 16.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = (-0.4).sp
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        // タブピル（左右スワイプの位置に合わせて色と太さが滑らかに移る）。
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DetailPageTitles.forEachIndexed { index, title ->
                TabPill(
                    label = title,
                    index = index,
                    pagerState = pagerState,
                    onClick = { onSelectTab(index) }
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
private fun TabPill(
    label: String,
    index: Int,
    pagerState: PagerState,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    // スワイプ中のページ位置（0..1 の間をなめらかに動く）。
    val position = pagerState.currentPage + pagerState.currentPageOffsetFraction
    val selected = (1f - abs(position - index)).coerceIn(0f, 1f)
    val container = lerp(colorScheme.surfaceContainerHigh, colorScheme.primary, selected)
    val content = lerp(colorScheme.onSurfaceVariant, colorScheme.onPrimary, selected)
    Surface(onClick = onClick, shape = CircleShape, color = container) {
        Text(
            text = label,
            color = content,
            fontSize = 13.sp,
            fontWeight = if (selected > 0.5f) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun DetailEmptyRow(text: String) {
    Text(
        text = text,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontSize = 13.sp,
        modifier = Modifier.padding(vertical = 18.dp)
    )
}

@Composable
private fun DetailSongRow(
    rank: Int,
    song: AtMusicSong,
    showArt: Boolean,
    highlighted: Boolean
) {
    val colorScheme = MaterialTheme.colorScheme
    val content: @Composable () -> Unit = {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (rank in 1..3) {
                RankBadge(rank = rank, modifier = Modifier.size(42.dp))
            } else {
                Text(
                    text = "$rank",
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.width(26.dp)
                )
            }
            if (showArt) {
                Spacer(modifier = Modifier.width(8.dp))
                SongArtThumbnail(title = song.title, artist = song.artist)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    color = colorScheme.onSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song.artist,
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = AtMusicText.playsText(song.plays),
                    color = if (rank == 1) colorScheme.primary else colorScheme.onSurface,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = AtMusicText.durationText(song.seconds),
                    color = colorScheme.onSurfaceVariant,
                    fontSize = 11.sp
                )
            }
        }
    }
    HighlightRow(highlighted = highlighted, content = content)
}

@Composable
private fun DetailArtistRow(
    rank: Int,
    artist: AtMusicArtist,
    showDivider: Boolean,
    highlighted: Boolean
) {
    val colorScheme = MaterialTheme.colorScheme
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$rank",
                color = if (rank == 1) colorScheme.primary else colorScheme.onSurfaceVariant,
                fontSize = 15.sp,
                fontWeight = if (rank == 1) FontWeight.Bold else FontWeight.Medium,
                modifier = Modifier.width(28.dp)
            )
            Text(
                text = artist.artist,
                color = colorScheme.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = AtMusicText.playsAndTimeText(artist.plays, artist.seconds),
                color = colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )
        }
    }
    Column {
        HighlightRow(highlighted = highlighted, content = content)
        if (showDivider && !highlighted) {
            HorizontalDivider(color = colorScheme.onSurface.copy(alpha = 0.08f))
        }
    }
}

/** 再生中の行をピルで強調して包む（再生中でなければそのまま）。 */
@Composable
private fun HighlightRow(highlighted: Boolean, content: @Composable () -> Unit) {
    val colorScheme = MaterialTheme.colorScheme
    if (highlighted) {
        Surface(
            shape = CircleShape,
            color = colorScheme.primaryContainer.copy(alpha = 0.7f),
            border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
        ) {
            Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                content()
            }
        }
    } else {
        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            content()
        }
    }
}

/**
 * 曲の小さなアルバムジャケット（v1.8.3）。
 *
 * 再生中に保存しておいたサムネイル（[AtMusicArtCache]）があればそれを、無ければ音符の
 * アイコンを出す。読み込みは IO スレッドで行い、[AtMusicArtCache.version] が変わったら
 * まだ画像の無い行を読み直す（v2.5.12）。
 */
@Composable
private fun SongArtThumbnail(title: String, artist: String) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    val artVersion by AtMusicArtCache.version.collectAsState()
    var image by remember(title, artist) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(title, artist, artVersion) {
        if (image == null) {
            image = withContext(Dispatchers.IO) {
                AtMusicArtCache.load(context, title, artist)?.asImageBitmap()
            }
        }
    }
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(scheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center
    ) {
        val bitmap = image
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = AppIcons.MusicNote,
                contentDescription = null,
                tint = scheme.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

// ------------------------------------------------------------- 下部ドック --

@Composable
private fun AtMusicBottomBar(
    modifier: Modifier = Modifier,
    pane: AtMusicPane,
    detailTab: Int,
    searchActive: Boolean,
    query: String,
    shareNote: String?,
    shareMenuOpen: Boolean,
    onShareMenuOpenChange: (Boolean) -> Unit,
    onShareImage: () -> Unit,
    onShareX: () -> Unit,
    onToggleSearch: (Boolean) -> Unit,
    onQueryChange: (String) -> Unit,
    onSelectSummary: () -> Unit,
    onSelectTab: (Int) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (shareNote != null) {
            Text(
                text = shareNote,
                color = colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // ドック本体: タブ＋検索（検索を押すと検索バーへモーフ）。
            Surface(
                shape = CircleShape,
                color = colorScheme.surfaceContainerHigh,
                tonalElevation = 3.dp,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .animateContentSize(tween(280.motionMillis(), easing = FastOutSlowInEasing))
            ) {
                AnimatedContent(
                    targetState = searchActive,
                    transitionSpec = {
                        fadeIn(tween(180.motionMillis(), easing = FastOutSlowInEasing)) togetherWith
                            fadeOut(tween(120.motionMillis()))
                    },
                    label = "dockMorph"
                ) { searching ->
                    if (searching) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(62.dp)
                                .padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(start = 10.dp).size(22.dp)
                            )
                            BasicTextField(
                                value = query,
                                onValueChange = onQueryChange,
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = colorScheme.onSurface,
                                    fontSize = 15.sp
                                ),
                                cursorBrush = SolidColor(colorScheme.primary),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 10.dp),
                                decorationBox = { inner ->
                                    Box(contentAlignment = Alignment.CenterStart) {
                                        if (query.isEmpty()) {
                                            Text(
                                                text = "曲・アーティストを検索",
                                                color = colorScheme.onSurfaceVariant,
                                                fontSize = 15.sp,
                                                maxLines = 1
                                            )
                                        }
                                        inner()
                                    }
                                }
                            )
                            Surface(
                                onClick = { onToggleSearch(false) },
                                shape = CircleShape,
                                color = Color.Transparent
                            ) {
                                Icon(
                                    imageVector = AppIcons.Close,
                                    contentDescription = "検索を閉じる",
                                    tint = colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(10.dp).size(20.dp)
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.height(62.dp).padding(horizontal = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            DockTab(
                                icon = AppIcons.MusicNote,
                                label = "at Music",
                                selected = pane == AtMusicPane.SUMMARY,
                                onClick = onSelectSummary
                            )
                            DockTab(
                                icon = AppIcons.MusicNote,
                                label = "曲",
                                selected = pane == AtMusicPane.DETAIL && detailTab == 0,
                                onClick = { onSelectTab(0) }
                            )
                            DockTab(
                                icon = Icons.Rounded.Person,
                                label = "アーティスト",
                                selected = pane == AtMusicPane.DETAIL && detailTab == 1,
                                onClick = { onSelectTab(1) }
                            )
                            DockTab(
                                icon = Icons.Rounded.Search,
                                label = "検索",
                                selected = false,
                                onClick = { onToggleSearch(true) }
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.width(10.dp))
            // 右下の丸い共有ボタン（画像を共有／X で共有）。
            Box {
                Surface(
                    onClick = { onShareMenuOpenChange(true) },
                    shape = CircleShape,
                    color = colorScheme.primary,
                    shadowElevation = 6.dp,
                    modifier = Modifier.size(62.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = AppIcons.Share,
                            contentDescription = "統計カードを共有",
                            tint = colorScheme.onPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                DropdownMenu(
                    expanded = shareMenuOpen,
                    onDismissRequest = { onShareMenuOpenChange(false) },
                    containerColor = colorScheme.surfaceContainerHighest
                ) {
                    DropdownMenuItem(
                        text = { Text("画像を共有") },
                        leadingIcon = {
                            Icon(imageVector = AppIcons.Share, contentDescription = null)
                        },
                        onClick = {
                            onShareMenuOpenChange(false)
                            onShareImage()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("X で共有") },
                        leadingIcon = {
                            Icon(imageVector = AppIcons.XLogo, contentDescription = null)
                        },
                        onClick = {
                            onShareMenuOpenChange(false)
                            onShareX()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun DockTab(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    if (selected) {
        Surface(onClick = onClick, shape = CircleShape, color = colorScheme.primary) {
            Row(
                modifier = Modifier
                    .height(46.dp)
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colorScheme.onPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = label,
                    color = colorScheme.onPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }
    } else {
        Surface(onClick = onClick, shape = CircleShape, color = Color.Transparent) {
            Box(
                modifier = Modifier.size(46.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

// ------------------------------------------------------------------ 設定 -- 

@Composable
private fun AtMusicSettingsDialog(
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    showArt: Boolean,
    artCount: Int,
    onShowArtChange: (Boolean) -> Unit,
    hasNotificationAccess: Boolean,
    onOpenNotificationAccess: () -> Unit,
    canReset: Boolean,
    onRequestReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = "at Music の設定", fontSize = 18.sp, fontWeight = FontWeight.Bold)
        },
        text = {
            Column {
                SettingToggle(
                    label = "再生を自動で集計",
                    checked = enabled,
                    onCheckedChange = onEnabledChange
                )
                if (!hasNotificationAccess) {
                    Text(
                        text = "集計には「通知へのアクセス」が必要です",
                        color = colorScheme.error,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                    FilledTonalButton(
                        onClick = onOpenNotificationAccess,
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.fillMaxWidth().height(44.dp)
                    ) {
                        Text("通知アクセスを許可", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                SettingsGroupDivider()
                SettingToggle(
                    label = "曲リストにジャケットを表示",
                    subtitle = "保存済み ${artCount}曲",
                    checked = showArt,
                    onCheckedChange = onShowArtChange
                )
                Spacer(modifier = Modifier.height(8.dp))
                FilledTonalButton(
                    onClick = onRequestReset,
                    shapes = ButtonDefaults.shapes(),
                    enabled = canReset,
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.Restore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "この期間の記録をリセット",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) { Text("閉じる") }
        }
    )
}

// ------------------------------------------------------------------ 背景 -- 

/**
 * テーマカラーベースの背景（有機シェイプ＋極細の波線）。
 *
 * シード [seed] は画面を開くたびにランダム。「曲ごとに固定しない」ため、
 * 画面の再構成では同じ形のまま（remember されたシード）、開き直すと変わる。
 * ライトテーマでも破綻しないよう、色はすべてテーマの primary / secondary / onSurface に
 * 薄い不透明度をかけて重ねる。
 */
@Composable
private fun AtMusicBackdrop(seed: Int, modifier: Modifier = Modifier) {
    val colorScheme = MaterialTheme.colorScheme
    val shapeTint = colorScheme.primary
    val shapeTint2 = colorScheme.secondary
    val lineTint = colorScheme.onSurface
    Canvas(modifier = modifier) {
        val rnd = Random(seed)
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        // 大きな有機シェイプ（画面端へはみ出してよい）。
        repeat(10) { i ->
            val cx = rnd.nextFloat() * w
            val cy = rnd.nextFloat() * h
            val r = (0.16f + rnd.nextFloat() * 0.20f) * w
            val tint = if (i % 3 == 0) shapeTint2 else shapeTint
            val alpha = 0.05f + rnd.nextFloat() * 0.05f
            val rotation = rnd.nextFloat() * 6.28f
            when (rnd.nextInt(4)) {
                0 -> drawPath(roundedPolygonPath(cx, cy, r, 5, rotation), tint.copy(alpha = alpha))
                1 -> drawPath(roundedPolygonPath(cx, cy, r, 3, rotation), tint.copy(alpha = alpha))
                2 -> drawPath(roundedPolygonPath(cx, cy, r, 4, rotation), tint.copy(alpha = alpha * 0.9f))
                else -> {
                    // 4葉のクローバー型のブロブ。
                    val d = r * 0.52f
                    val c = Offset(cx, cy)
                    val petal = r * 0.55f
                    drawCircle(tint.copy(alpha = alpha), radius = petal, center = Offset(c.x, c.y - d))
                    drawCircle(tint.copy(alpha = alpha), radius = petal, center = Offset(c.x, c.y + d))
                    drawCircle(tint.copy(alpha = alpha), radius = petal, center = Offset(c.x - d, c.y))
                    drawCircle(tint.copy(alpha = alpha), radius = petal, center = Offset(c.x + d, c.y))
                }
            }
        }
        // 極細の波線を 3 本。
        repeat(3) { line ->
            val baseY = h * (0.10f + 0.34f * line + rnd.nextFloat() * 0.08f)
            val path = Path()
            var x = -w * 0.05f
            var y = baseY
            path.moveTo(x, y)
            while (x < w * 1.06f) {
                val step = w * (0.14f + rnd.nextFloat() * 0.08f)
                val nx = x + step
                val ny = baseY + (rnd.nextFloat() - 0.5f) * h * 0.16f
                val c1x = x + step * 0.35f
                val c1y = y + (rnd.nextFloat() - 0.5f) * h * 0.14f
                val c2x = x + step * 0.65f
                val c2y = ny + (rnd.nextFloat() - 0.5f) * h * 0.14f
                path.cubicTo(c1x, c1y, c2x, c2y, nx, ny)
                x = nx
                y = ny
            }
            drawPath(
                path,
                lineTint.copy(alpha = 0.08f),
                style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

/** 角の丸い正多角形のパスを作る（背景の有機シェイプ用）。 */
private fun roundedPolygonPath(
    cx: Float,
    cy: Float,
    radius: Float,
    sides: Int,
    rotation: Float
): Path {
    val path = Path()
    val points = List(sides) { i ->
        val angle = rotation + i * (2.0 * PI / sides).toFloat()
        Offset(cx + cos(angle) * radius, cy + sin(angle) * radius)
    }
    val last = points.last()
    val first = points.first()
    path.moveTo((last.x + first.x) / 2f, (last.y + first.y) / 2f)
    for (i in 0 until sides) {
        val p = points[i]
        val next = points[(i + 1) % sides]
        path.quadraticTo(p.x, p.y, (p.x + next.x) / 2f, (p.y + next.y) / 2f)
    }
    path.close()
    return path
}

/**
 * 背景を敷くときの下地色（テーマ色に少し寄せて、本家のような落ち着いた濃色にする）。
 * 描画には使っておらず、共有カードの色（[atMusicSharePalette]）と同じくテーマから作る。
 */
@Composable
private fun atMusicSharePalette(): AtMusicShareCard.Palette {
    val scheme = MaterialTheme.colorScheme
    return AtMusicShareCard.Palette(
        background = scheme.surfaceContainerLowest.toArgb(),
        card = scheme.surfaceContainer.toArgb(),
        ink = scheme.onSurface.toArgb(),
        sub = scheme.onSurfaceVariant.toArgb(),
        accent = scheme.primary.toArgb(),
        accentEnd = scheme.tertiary.toArgb(),
        track = scheme.outlineVariant.toArgb(),
        footer = scheme.outline.toArgb()
    )
}
