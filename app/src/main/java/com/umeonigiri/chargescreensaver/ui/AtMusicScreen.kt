@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.umeonigiri.chargescreensaver.ui

import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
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
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * v2.5.28: 設定カテゴリー「at Music」の画面（再生統計）。
 *
 * うらん（@zip629）の『Music Widget』v4.0.2 の at Music UI コード一式
 * （MusicNowScreen.kt / AtMusicTheme.kt / RankBadgeShapes.kt / ShareCard.kt / Anton フォント）を
 * 承諾を得て ChargeClock 用に移植したもの:
 *  - テーマ連動（モノクロ＋差し色1色）。背景は大きなランダム M3 Expressive 図形
 *    （25種のシェイプをセッション＋期間のシードで配置。同じ期間では変わらない）
 *  - 見出し「at Music」・年月・再生時間の大きな数字・順位バッジの数字は Anton（SIL OFL）
 *  - ヒーローは「再生時間」＋大きな数字（時間／分）。7日グラフは廃止
 *  - 「よく聴いた曲」は 1〜3位を 25種の M3 シェイプバッジ（RankBadgeShapes）で表示、
 *    「よく聴いたアーティスト」は縦並び・細い区切り線・右揃えの回数と時間
 *  - 詳細画面は「よく聴いた曲」「よく聴いたアーティスト」の2タブ（横スワイプの
 *    HorizontalPager と同期）＋再生中の行をピルで強調
 *  - v2.5.28: 下部タブドックは廃止し、右下の丸い共有ボタンのみ残す。
 *    検索は詳細画面の上部バーの検索アイコン→検索バーへモーフ。詳細リストの順位は
 *    58.dp の固定幅にして3〜4桁でも改行せず（maxLines = 1, softWrap = false）、
 *    曲名・サムネイル・アーティスト名の左端をすべての行で揃える。
 *  - 既存の集計ロジック・保存形式は変えない（AtMusicRepository / AtMusicTracker）。
 */
internal enum class AtMusicPane { SUMMARY, DETAIL }

/** 詳細リストの順位列の幅（1〜3位の 58dp バッジと 4位以降の数字を同じ幅に揃え、3〜4桁でも改行しない）。 */
private val DetailRankColumnWidth = 58.dp

/** 概要画面のスクロール末尾の余白（右下の共有ボタン 62dp＋余白の上にフッター注記が収まる）。 */
private val SummaryBottomPadding = 120.dp

/** 詳細画面のスクロール末尾の余白（右下の共有ボタン＋余白）。 */
private val DetailBottomPadding = 108.dp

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

    // v2.5.28: 本家 v4.0.2 の AtMusicTheme（テーマ連動・モノクロ＋差し色1色）。
    // 実際に画面へ適用されている MaterialTheme の accent 色と背景の明暗から組み立てる。
    val dark = SystemBarAppearance.isDarkBackground(colorScheme.background.toArgb())
    val primaryArgb = colorScheme.primary.toArgb()
    val theme = remember(primaryArgb, dark) { AtMusicTheme.fromPrimary(primaryArgb, dark) }

    // 背景の図形・順位バッジのシェイプはセッション中は固定し、期間を切り替えたときだけ変える。
    val sessionSeed = AtMusicSeed.session
    val shapeSeed = remember(sessionSeed, period.id) { atMusicShapeSeed(sessionSeed, period.id) }
    val backdropShapes = remember(shapeSeed) { AtMusicShapes.backdrop(shapeSeed) }
    val rankShapes = remember(shapeSeed) { RankBadgeShapes.shuffled(shapeSeed) }
    val pagerState = rememberPagerState(pageCount = { 2 })

    fun openDetail(tab: Int) {
        detailStartPage = tab
        searchActive = false
        query = ""
        pane = AtMusicPane.DETAIL
    }

    fun shareStats(toX: Boolean) {
        scope.launch {
            shareNote = "画像を作っています…"
            val snap = snapshot
            val themeColors = theme
            val seed = shapeSeed
            val bitmap = withContext(Dispatchers.IO) {
                AtMusicShareCard.render(context, snap, themeColors, seed)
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

    CompositionLocalProvider(LocalAtMusicTheme provides theme) {
        Box(modifier = Modifier.fillMaxSize().background(Color(theme.background))) {
            // 背景（テーマ色のマット地＋大きなランダム M3 図形）。
            AtMusicBackdrop(shapes = backdropShapes, modifier = Modifier.fillMaxSize())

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
                    rankShapes = rankShapes,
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
                    searchActive = searchActive,
                    rankShapes = rankShapes,
                    onToggleSearch = { active ->
                        searchActive = active
                        if (!active) query = ""
                    },
                    onQueryChange = { query = it },
                    onBackToSummary = {
                        searchActive = false
                        query = ""
                        pane = AtMusicPane.SUMMARY
                    }
                )
            }

            // 右下の丸い共有ボタン（画像を共有／X で共有）。下部タブドックは v2.5.28 で廃止。
            AtMusicShareButton(
                modifier = Modifier.align(Alignment.BottomEnd),
                shareNote = shareNote,
                shareMenuOpen = shareMenuOpen,
                onShareMenuOpenChange = { shareMenuOpen = it },
                onShareImage = { shareStats(false) },
                onShareX = { shareStats(true) }
            )
        }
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
    rankShapes: List<String>,
    onBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSongs: () -> Unit,
    onOpenArtists: () -> Unit
) {
    val theme = LocalAtMusicTheme.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 20.dp, end = 20.dp, top = 0.dp, bottom = SummaryBottomPadding)
    ) {
        // 上段: 設定へ戻る＋at Music の設定（右上の歯車）。
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircleIconButton(onClick = onBack) {
                Icon(
                    imageVector = AppIcons.ArrowBack,
                    contentDescription = "設定に戻る",
                    tint = Color(theme.ink),
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            CircleIconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "at Music の設定",
                    tint = Color(theme.ink),
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        AtMusicHeader(
            period = period,
            periods = periods,
            periodMenuOpen = periodMenuOpen,
            onPeriodMenuOpenChange = onPeriodMenuOpenChange,
            onSelectPeriod = onSelectPeriod
        )

        // 集計が OFF のときの案内（本家 v4.0.2 の AtMusicOffNotice と同じ見た目）。
        if (!enabled) {
            AtMusicOffNotice()
        }

        if (!hasNotificationAccess) {
            NotificationAccessBanner(onOpen = onOpenSettings)
        }

        MusicNowHero(snapshot = snapshot)

        if (snapshot.isEmpty) {
            MusicNowEmpty()
        } else {
            Spacer(modifier = Modifier.height(6.dp))
            TopSongsSection(
                snapshot = snapshot,
                rankShapes = rankShapes,
                onSeeAll = onOpenSongs
            )
            Spacer(modifier = Modifier.height(22.dp))
            TopArtistsSection(
                snapshot = snapshot,
                onSeeAll = onOpenArtists
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // フッター注記: ChargeClock の実際のカウント基準。
        Text(
            text = AtMusicText.COUNTING_NOTE,
            style = MaterialTheme.typography.labelSmall,
            color = Color(theme.mutedInk),
            modifier = Modifier.padding(start = 2.dp)
        )
        Spacer(modifier = Modifier.height(8.dp))
    }
}

/** v4.0.2: at Music の見出し（Anton の太字コンデンスド）＋右上に期間のドロップダウン。 */
@Composable
private fun AtMusicHeader(
    period: AtMusicPeriod,
    periods: List<AtMusicPeriodLabel>,
    periodMenuOpen: Boolean,
    onPeriodMenuOpenChange: (Boolean) -> Unit,
    onSelectPeriod: (AtMusicPeriod) -> Unit
) {
    val theme = LocalAtMusicTheme.current
    val anton = remember { AtMusicFont.family() }
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Text(
            text = "at Music",
            style = TextStyle(
                fontFamily = anton,
                fontSize = 40.sp,
                lineHeight = 44.sp,
                letterSpacing = 0.2.sp
            ),
            color = Color(theme.ink),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.weight(1f)
        )
        Box {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable { onPeriodMenuOpenChange(true) }
                    .padding(start = 8.dp, end = 2.dp, bottom = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = AtMusicText.shortPeriodText(period),
                    style = TextStyle(
                        fontFamily = anton,
                        fontSize = 24.sp,
                        lineHeight = 26.sp,
                        letterSpacing = 0.4.sp
                    ),
                    color = Color(theme.ink),
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(modifier = Modifier.width(2.dp))
                Icon(
                    imageVector = AppIcons.ChevronDown,
                    contentDescription = "期間を選ぶ",
                    tint = Color(theme.subInk),
                    modifier = Modifier.size(20.dp)
                )
            }
            DropdownMenu(
                expanded = periodMenuOpen,
                onDismissRequest = { onPeriodMenuOpenChange(false) },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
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
}

/** v4.0.2: 集計が OFF のときの控えめな案内カード。 */
@Composable
private fun AtMusicOffNotice() {
    val theme = LocalAtMusicTheme.current
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(theme.ink).copy(alpha = 0.06f),
        border = BorderStroke(1.dp, Color(theme.divider)),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = AppIcons.MusicNote,
                contentDescription = null,
                tint = Color(theme.ink),
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "集計はオフです",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(theme.ink)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "右上の歯車から自動集計をオンにできます",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(theme.subInk)
                )
            }
        }
    }
}

@Composable
private fun NotificationAccessBanner(onOpen: () -> Unit) {
    val theme = LocalAtMusicTheme.current
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(theme.ink).copy(alpha = 0.06f),
        border = BorderStroke(1.dp, Color(theme.divider)),
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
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
}

/** v4.0.2: 「再生時間」＋超大きな数字のヒーロー（時間・分を別々に、Anton）。 */
@Composable
private fun MusicNowHero(snapshot: AtMusicSnapshot) {
    val theme = LocalAtMusicTheme.current
    val anton = remember { AtMusicFont.family() }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
        Spacer(modifier = Modifier.height(2.dp))
        Column(modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = AppIcons.Headphones,
                    contentDescription = null,
                    tint = Color(theme.subInk),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "再生時間",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Medium,
                    color = Color(theme.subInk)
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            val parts = AtMusicText.heroParts(snapshot.totalSeconds)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = parts.first.toString(),
                    style = TextStyle(
                        fontFamily = anton,
                        fontSize = 56.sp,
                        lineHeight = 58.sp
                    ),
                    color = Color(theme.ink),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.alignByBaseline()
                )
                Text(
                    text = "時間",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(theme.subInk),
                    modifier = Modifier.padding(start = 3.dp).alignByBaseline()
                )
                Text(
                    text = parts.second.toString(),
                    style = TextStyle(
                        fontFamily = anton,
                        fontSize = 44.sp,
                        lineHeight = 46.sp
                    ),
                    color = Color(theme.ink),
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(start = 10.dp).alignByBaseline()
                )
                Text(
                    text = "分",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(theme.subInk),
                    modifier = Modifier.padding(start = 3.dp).alignByBaseline()
                )
            }
        }
    }
}

/** v4.0.2: まだ記録が無いときの空表示カード。 */
@Composable
private fun MusicNowEmpty() {
    val theme = LocalAtMusicTheme.current
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = Color(theme.ink).copy(alpha = 0.06f),
        border = BorderStroke(1.dp, Color(theme.divider)),
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(Color(theme.accent)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AppIcons.MusicNote,
                    contentDescription = null,
                    tint = Color(theme.accentInk),
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "まだ記録がありません",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color(theme.ink)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "音楽を聴くと、ここに再生時間とランキングがたまります",
                style = MaterialTheme.typography.bodySmall,
                color = Color(theme.subInk),
                textAlign = TextAlign.Center
            )
        }
    }
}

// --------------------------------------------------------------- トップソング --

/** v4.0.2: 見出し（左）と「全て見る ›」（右）。 */
@Composable
private fun SectionHeader(title: String, onSeeAll: () -> Unit) {
    val theme = LocalAtMusicTheme.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = Color(theme.ink),
            modifier = Modifier.weight(1f)
        )
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .clickable(onClick = onSeeAll)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "全て見る",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color(theme.subInk)
            )
            Spacer(modifier = Modifier.width(2.dp))
            Icon(
                imageVector = AppIcons.ChevronDown,
                contentDescription = null,
                tint = Color(theme.subInk),
                modifier = Modifier.size(16.dp).graphicsLayer { rotationZ = -90f }
            )
        }
    }
}

/** v4.0.2: 順位バッジの色（1位=アクセント、2位=中間トーン、3位=淡いティント＋枠線）。 */
internal data class RankBadgeColors(val fill: Int, val ink: Int, val stroke: Int)

internal fun rankBadgeColors(rank: Int, theme: AtMusicThemeColors): RankBadgeColors = when (rank) {
    1 -> RankBadgeColors(theme.accent, theme.accentInk, 0)
    2 -> RankBadgeColors(theme.rank2Fill, theme.rank2Ink, 0)
    3 -> RankBadgeColors(theme.rank3Fill, theme.rank3Ink, theme.rank3Stroke)
    else -> RankBadgeColors(theme.rank3Fill, theme.rank3Ink, theme.rank3Stroke)
}

/** v4.0.2: 1〜3位だけ M3 図形の背景バッジを使う。4位以降は図形なしの数字。 */
internal fun isShapeBadgeRank(rank: Int): Boolean = rank in 1..3

/** v4.0.2: 25種の M3 シェイプの上に順位数字（Anton）を描くバッジ。 */
@Composable
private fun ShapeRankBadge(
    rank: Int,
    shapeId: String,
    typeface: Typeface?,
    modifier: Modifier = Modifier
) {
    val theme = LocalAtMusicTheme.current
    val badge = rankBadgeColors(rank, theme)
    Canvas(modifier.size(58.dp)) {
        val w = size.width
        val h = size.height
        val strokePx = 2.2.dp.toPx()
        drawIntoCanvas { canvas ->
            RankBadgeShapes.draw(
                canvas = canvas.nativeCanvas,
                id = shapeId,
                rect = android.graphics.RectF(0f, 0f, w, h),
                fillColor = badge.fill,
                number = rank.toString(),
                numberColor = badge.ink,
                rotationDeg = 0f,
                numberScale = 0.82f,
                strokeColor = if (badge.stroke != 0) badge.stroke else null,
                strokeWidth = if (badge.stroke != 0) strokePx else 0f,
                numberTypeface = typeface
            )
        }
    }
}

@Composable
private fun TopSongsSection(
    snapshot: AtMusicSnapshot,
    rankShapes: List<String>,
    onSeeAll: () -> Unit
) {
    val context = LocalContext.current
    val typeface = remember { AtMusicFont.typeface(context) }
    val songs = snapshot.songs.take(3)
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(title = "よく聴いた曲", onSeeAll = onSeeAll)
        Spacer(modifier = Modifier.height(10.dp))
        for ((index, song) in songs.withIndex()) {
            val rank = index + 1
            SongRowV5(
                rank = rank,
                song = song,
                shapeId = rankShapes.getOrElse(index) { RankBadgeShapes.IDS[index % RankBadgeShapes.IDS.size] },
                typeface = typeface,
                modifier = Modifier.fillMaxWidth()
            )
            if (index != songs.lastIndex) Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

/**
 * v4.0.2: よく聴いた曲の行（1〜3位の M3 図形バッジ＋曲名／アーティスト＋回数）。
 * 曲名は1行に自動縮小して収める（1文字だけの孤立改行を防ぐ）。
 */
@Composable
private fun SongRowV5(
    rank: Int,
    song: AtMusicSong,
    shapeId: String,
    typeface: Typeface?,
    modifier: Modifier = Modifier
) {
    val theme = LocalAtMusicTheme.current
    Row(
        modifier = modifier.padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isShapeBadgeRank(rank)) {
            ShapeRankBadge(rank = rank, shapeId = shapeId, typeface = typeface)
        } else {
            Box(modifier = Modifier.size(58.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = rank.toString(),
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = Color(theme.mutedInk),
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            SingleLineShrinkText(
                text = song.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (rank == 1) FontWeight.Bold else FontWeight.SemiBold,
                color = Color(theme.ink),
                maxFontSize = 17.sp,
                minFontSize = 10.5.sp,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = song.artist,
                style = MaterialTheme.typography.labelMedium,
                color = Color(theme.subInk),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = AtMusicText.playsText(song.plays),
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = if (rank == 1) Color(theme.accent) else Color(theme.mutedInk),
            maxLines = 1,
            softWrap = false
        )
    }
}

/**
 * v4.0.2: 1行に収まるよう文字サイズを自動縮小するテキスト。
 * 「〜パン／ク」のような1文字だけの孤立改行を防ぐ（改行しない・必要なら縮小・最後は…）。
 */
@Composable
internal fun SingleLineShrinkText(
    text: String,
    style: TextStyle,
    fontWeight: FontWeight,
    color: Color,
    maxFontSize: TextUnit,
    minFontSize: TextUnit,
    modifier: Modifier = Modifier
) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val maxWidthPx = with(LocalDensity.current) { maxWidth.toPx() }.coerceAtLeast(1f)
        val chosenSize = remember(text, maxWidthPx, style, fontWeight, maxFontSize, minFontSize) {
            var size = maxFontSize.value
            var chosen = minFontSize.value
            while (size >= minFontSize.value) {
                val probe = style.copy(
                    fontSize = size.sp,
                    fontWeight = fontWeight,
                    fontFeatureSettings = ""
                )
                val measured = measurer.measure(text = text, style = probe, maxLines = 1, softWrap = false)
                if (measured.size.width <= maxWidthPx) {
                    chosen = size
                    break
                }
                size -= 0.5f
            }
            chosen
        }
        Text(
            text,
            style = style.copy(fontSize = chosenSize.sp),
            fontWeight = fontWeight,
            color = color,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

// ------------------------------------------------------------ トップアーティスト --

/** v4.0.2: 縦並び・細い区切り線・右揃え数字のすっきりした行。 */
@Composable
private fun TopArtistsSection(
    snapshot: AtMusicSnapshot,
    onSeeAll: () -> Unit
) {
    val theme = LocalAtMusicTheme.current
    val artists = snapshot.artists.take(3)
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(title = "よく聴いたアーティスト", onSeeAll = onSeeAll)
        Spacer(modifier = Modifier.height(4.dp))
        for ((index, artist) in artists.withIndex()) {
            if (index > 0) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(Color(theme.divider))
                )
            }
            ArtistRowV5(rank = index + 1, artist = artist)
        }
    }
}

@Composable
private fun ArtistRowV5(rank: Int, artist: AtMusicArtist) {
    val theme = LocalAtMusicTheme.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = rank.toString(),
            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            color = if (rank == 1) Color(theme.accent) else Color(theme.mutedInk),
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.width(30.dp)
        )
        Text(
            text = artist.artist,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (rank == 1) FontWeight.Bold else FontWeight.Medium,
            color = Color(theme.ink),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = AtMusicText.playsAndTimeText(artist.plays, artist.seconds),
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = Color(theme.subInk),
            maxLines = 1,
            softWrap = false
        )
    }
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
    searchActive: Boolean,
    rankShapes: List<String>,
    onToggleSearch: (Boolean) -> Unit,
    onQueryChange: (String) -> Unit,
    onBackToSummary: () -> Unit
) {
    val theme = LocalAtMusicTheme.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val typeface = remember { AtMusicFont.typeface(context) }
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
            modifier = Modifier.fillMaxSize().navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = 20.dp,
                end = 20.dp,
                top = 0.dp,
                bottom = DetailBottomPadding
            )
        ) {
            // ヘッダー＋タブはリストの先頭にあり、スクロールで一緒に流れる。
            item(key = "detail-header") {
                DetailHeader(
                    pagerState = pagerState,
                    searchActive = searchActive,
                    query = query,
                    onToggleSearch = onToggleSearch,
                    onQueryChange = onQueryChange,
                    onBackToSummary = onBackToSummary,
                    onSelectTab = { tab -> scope.launch { pagerState.animateScrollToPage(tab) } }
                )
            }
            if (page == 0) {
                if (songs.isEmpty()) {
                    item(key = "songs-empty") {
                        DetailEmptyRow(if (query.isBlank()) "まだ記録がありません" else "一致する曲がありません")
                    }
                } else {
                    items(count = songs.size, key = { index -> "song-$index" }) { index ->
                        val song = songs[index]
                        val rank = snapshot.songs.indexOf(song) + 1
                        DetailSongRow(
                            rank = rank,
                            song = song,
                            showArt = showArt,
                            highlighted = AtMusicHighlight.isPlayingSong(song, currentTitle),
                            shapeId = rankShapeFor(rank, rankShapes),
                            typeface = typeface
                        )
                    }
                }
            } else {
                if (artists.isEmpty()) {
                    item(key = "artists-empty") {
                        DetailEmptyRow(if (query.isBlank()) "まだ記録がありません" else "一致するアーティストがありません")
                    }
                } else {
                    items(count = artists.size, key = { index -> "artist-$index" }) { index ->
                        val artist = artists[index]
                        val rank = snapshot.artists.indexOf(artist) + 1
                        DetailArtistRow(
                            rank = rank,
                            artist = artist,
                            showDivider = index < artists.lastIndex,
                            highlighted = AtMusicHighlight.isPlayingArtist(artist, currentArtist),
                            shapeId = rankShapeFor(rank, rankShapes),
                            typeface = typeface
                        )
                    }
                }
            }
            item(key = "detail-note") {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = AtMusicText.COUNTING_NOTE,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(theme.mutedInk),
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
            }
        }
    }
}

/** 順位（1〜3位）に対応するシェイプを返す（4位以降は使わない）。 */
private fun rankShapeFor(rank: Int, rankShapes: List<String>): String {
    val index = (rank - 1).coerceAtLeast(0)
    return rankShapes.getOrElse(index) { RankBadgeShapes.IDS[index % RankBadgeShapes.IDS.size] }
}

@Composable
private fun DetailHeader(
    pagerState: PagerState,
    searchActive: Boolean,
    query: String,
    onToggleSearch: (Boolean) -> Unit,
    onQueryChange: (String) -> Unit,
    onBackToSummary: () -> Unit,
    onSelectTab: (Int) -> Unit
) {
    val theme = LocalAtMusicTheme.current
    val anton = remember { AtMusicFont.family() }
    val focusRequester = remember { FocusRequester() }
    Column(modifier = Modifier.fillMaxWidth().statusBarsPadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircleIconButton(onClick = onBackToSummary) {
                Icon(
                    imageVector = AppIcons.ArrowBack,
                    contentDescription = "at Music へ戻る",
                    tint = Color(theme.ink),
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            // v2.5.28: 下部ドックを廃止し、検索は上部バーの検索アイコン→検索バーへモーフに整理。
            AnimatedContent(
                targetState = searchActive,
                modifier = Modifier.weight(1f),
                transitionSpec = {
                    fadeIn(tween(180.motionMillis(), easing = FastOutSlowInEasing)) togetherWith
                        fadeOut(tween(120.motionMillis()))
                },
                label = "detailSearchMorph"
            ) { searching ->
                if (searching) {
                    LaunchedEffect(Unit) {
                        runCatching { focusRequester.requestFocus() }
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color(theme.ink).copy(alpha = 0.08f),
                        modifier = Modifier.fillMaxWidth().height(44.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(start = 12.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = Color(theme.subInk),
                                modifier = Modifier.size(20.dp)
                            )
                            BasicTextField(
                                value = query,
                                onValueChange = onQueryChange,
                                singleLine = true,
                                textStyle = TextStyle(color = Color(theme.ink), fontSize = 14.sp),
                                cursorBrush = androidx.compose.ui.graphics.SolidColor(Color(theme.accent)),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 8.dp)
                                    .focusRequester(focusRequester),
                                decorationBox = { inner ->
                                    Box(contentAlignment = Alignment.CenterStart) {
                                        if (query.isEmpty()) {
                                            Text(
                                                text = "曲・アーティストを検索",
                                                color = Color(theme.subInk),
                                                fontSize = 14.sp,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                        inner()
                                    }
                                }
                            )
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .clickable { onToggleSearch(false) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = AppIcons.Close,
                                    contentDescription = "検索を閉じる",
                                    tint = Color(theme.subInk),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "at Music",
                            style = TextStyle(
                                fontFamily = anton,
                                fontSize = 26.sp,
                                lineHeight = 30.sp,
                                letterSpacing = 0.2.sp
                            ),
                            color = Color(theme.ink),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.weight(1f)
                        )
                        CircleIconButton(onClick = { onToggleSearch(true) }) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = "検索",
                                tint = Color(theme.ink),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        // v4.0.2: 「よく聴いた曲」「よく聴いたアーティスト」のセグメント（選択ピルはスワイプに連動して滑る）。
        val slide = (pagerState.currentPage + pagerState.currentPageOffsetFraction).coerceIn(0f, 1f)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Color(theme.ink).copy(alpha = 0.06f))
                .padding(4.dp)
        ) {
            val safeW = if (maxWidth.value.isFinite()) maxWidth else 0.dp
            val half = (safeW / 2).coerceAtLeast(0.dp)
            Box(
                modifier = Modifier
                    .offset { IntOffset((half * slide).roundToPx().coerceAtLeast(0), 0) }
                    .width(half)
                    .height(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(theme.accent))
            )
            Row(
                modifier = Modifier.fillMaxWidth().height(42.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DetailPageTitles.forEachIndexed { index, label ->
                    val selectedAmount = (1f - abs(slide - index)).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectTab(index) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (selectedAmount > 0.5f) FontWeight.Bold else FontWeight.Medium,
                            color = lerp(Color(theme.subInk), Color(theme.accentInk), selectedAmount),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
    }
}

@Composable
private fun CircleIconButton(onClick: () -> Unit, content: @Composable () -> Unit) {
    val theme = LocalAtMusicTheme.current
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Color(theme.ink).copy(alpha = 0.08f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun DetailEmptyRow(text: String) {
    Text(
        text = text,
        color = Color(LocalAtMusicTheme.current.subInk),
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 18.dp)
    )
}

/**
 * 詳細「よく聴いた曲」の1行。
 * 先頭の順位列は [DetailRankColumnWidth]（58dp）に固定し、1〜3位は M3 図形バッジ、
 * 4位以降は数字を1行（maxLines = 1, softWrap = false）で表示する。
 * これにより3〜4桁の順位でも改行せず、曲名・サムネイルの左端がすべての行で揃う。
 */
@Composable
private fun DetailSongRow(
    rank: Int,
    song: AtMusicSong,
    showArt: Boolean,
    highlighted: Boolean,
    shapeId: String,
    typeface: Typeface?
) {
    val theme = LocalAtMusicTheme.current
    val content: @Composable () -> Unit = {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.width(DetailRankColumnWidth),
                contentAlignment = Alignment.CenterStart
            ) {
                if (isShapeBadgeRank(rank)) {
                    ShapeRankBadge(rank = rank, shapeId = shapeId, typeface = typeface)
                } else {
                    Text(
                        text = rank.toString(),
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = Color(theme.mutedInk),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            if (showArt) {
                Spacer(modifier = Modifier.width(6.dp))
                SongArtThumbnail(title = song.title, artist = song.artist)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                SingleLineShrinkText(
                    text = song.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (rank == 1) FontWeight.Bold else FontWeight.SemiBold,
                    color = Color(theme.ink),
                    maxFontSize = 15.sp,
                    minFontSize = 10.sp,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(theme.subInk),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = AtMusicText.playsText(song.plays),
                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = if (rank == 1) Color(theme.accent) else Color(theme.mutedInk),
                maxLines = 1,
                softWrap = false
            )
        }
    }
    HighlightRow(highlighted = highlighted, content = content)
}

/**
 * 詳細「よく聴いたアーティスト」の1行。
 * 順位列は曲リストと同じ 58dp 固定（1〜3位は M3 図形バッジ、4位以降は改行しない数字）。
 */
@Composable
private fun DetailArtistRow(
    rank: Int,
    artist: AtMusicArtist,
    showDivider: Boolean,
    highlighted: Boolean,
    shapeId: String,
    typeface: Typeface?
) {
    val theme = LocalAtMusicTheme.current
    val content: @Composable () -> Unit = {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.width(DetailRankColumnWidth),
                contentAlignment = Alignment.CenterStart
            ) {
                if (isShapeBadgeRank(rank)) {
                    ShapeRankBadge(rank = rank, shapeId = shapeId, typeface = typeface)
                } else {
                    Text(
                        text = rank.toString(),
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.SemiBold,
                        color = Color(theme.mutedInk),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = artist.artist,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (rank == 1) FontWeight.Bold else FontWeight.Medium,
                color = Color(theme.ink),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = AtMusicText.playsAndTimeText(artist.plays, artist.seconds),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = Color(theme.subInk),
                maxLines = 1,
                softWrap = false
            )
        }
    }
    Column {
        HighlightRow(highlighted = highlighted, content = content)
        if (showDivider && !highlighted) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(Color(theme.divider))
            )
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

// ------------------------------------------------------------- 共有ボタン --

/**
 * 右下の丸い共有ボタン（画像を共有／X で共有）（v2.5.28）。
 * 下部タブドックを廃止したため、共有ボタンだけを画面右下に浮かせる。
 */
@Composable
private fun AtMusicShareButton(
    modifier: Modifier = Modifier,
    shareNote: String?,
    shareMenuOpen: Boolean,
    onShareMenuOpenChange: (Boolean) -> Unit,
    onShareImage: () -> Unit,
    onShareX: () -> Unit
) {
    val theme = LocalAtMusicTheme.current
    val colorScheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier
            .navigationBarsPadding()
            .padding(end = 16.dp, bottom = 12.dp),
        horizontalAlignment = Alignment.End
    ) {
        if (shareNote != null) {
            Text(
                text = shareNote,
                color = Color(theme.mutedInk),
                fontSize = 11.sp,
                modifier = Modifier.padding(bottom = 6.dp, end = 4.dp)
            )
        }
        Box {
            Surface(
                onClick = { onShareMenuOpenChange(true) },
                shape = CircleShape,
                color = Color(theme.accent),
                shadowElevation = 6.dp,
                modifier = Modifier.size(62.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = AppIcons.Share,
                        contentDescription = "統計カードを共有",
                        tint = Color(theme.accentInk),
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

// ------------------------------------------------------------------ 背景 --

/**
 * v4.0.2: テーマ色のマット地＋大きなランダム M3 Expressive 図形（25種からシードで配置）。
 * 同じシードなら同じ配置のまま（表示中はチラつかない）。画面端ではみ出して見切れる。
 */
@Composable
private fun AtMusicBackdrop(shapes: List<AtMusicBackdropShape>, modifier: Modifier = Modifier) {
    val theme = LocalAtMusicTheme.current
    val density = LocalDensity.current.density
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        drawRect(color = Color(theme.background))
        drawIntoCanvas { canvas ->
            AtMusicShapes.drawBackdrop(
                canvas = canvas.nativeCanvas,
                width = w,
                height = h,
                shapes = shapes,
                strokeColor = theme.shapeStroke,
                fillColor = theme.shapeFill,
                density = density
            )
        }
    }
}
