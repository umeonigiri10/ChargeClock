@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.umeonigiri.chargescreensaver.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.umeonigiri.chargescreensaver.data.AtMusicArtCache
import com.umeonigiri.chargescreensaver.data.AtMusicArtist
import com.umeonigiri.chargescreensaver.data.AtMusicDay
import com.umeonigiri.chargescreensaver.data.AtMusicGraph
import com.umeonigiri.chargescreensaver.data.AtMusicPeriod
import com.umeonigiri.chargescreensaver.data.AtMusicPeriodLabel
import com.umeonigiri.chargescreensaver.data.AtMusicRepository
import com.umeonigiri.chargescreensaver.data.AtMusicSong
import com.umeonigiri.chargescreensaver.data.AtMusicText
import com.umeonigiri.chargescreensaver.service.AtMusicMonitor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * v1.8.2: 設定カテゴリー「at Music」の中身（再生統計）。
 *
 * 依頼：「うらんのやつのAtmusic機能いいからパクりたい」「設定画面の一番下の方に追加しよう」
 * 「新しいタブで」。参考元 `Uraaaaan/music-widget` の at Music 画面の構成
 * （期間の切り替え・総再生時間のヒーロー・直近7日のグラフ・よく聴いた曲と
 * アーティスト）を、ChargeClock の黒地と M3E（0.75倍モーション）に合わせて作り直した。
 *
 * この画面は「設定」の中にあるが、中身は集計の閲覧が主なので、
 * トグル・期間・ランキング・共有・リセットだけを置く（ジャンルなどのカードは置かない）。
 */
@Composable
internal fun AtMusicCategory(
    hasNotificationAccess: Boolean,
    onOpenNotificationAccessSettings: () -> Unit
) {
    val context = LocalContext.current
    val version by AtMusicRepository.version.collectAsState()
    var enabled by remember { mutableStateOf(AtMusicRepository.isEnabled(context)) }
    var showArt by remember { mutableStateOf(AtMusicRepository.isShowArt(context)) }
    var period by remember { mutableStateOf(AtMusicRepository.currentPeriod()) }

    // 集計が変わるたび（再生中は約1秒ごと）と期間を変えたときに読み直す。
    val snapshot = remember(version, period) { AtMusicRepository.snapshot(context, period) }
    val periods = remember(version) { AtMusicRepository.periods(context) }
    val days = remember(version) { AtMusicRepository.recentDays(context) }
    val artCount = remember(version, showArt) { AtMusicArtCache.count(context) }
    var periodMenuOpen by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var shareNote by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    // 共有カードの色は、テーマの色から先に作っておく（クリック時には @Composable を呼べない）。
    val sharePalette = atMusicSharePalette()

    AtMusicGroupCard(title = "集計") {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "再生を自動で集計",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "再生中の曲を1秒ごとに見て、月ごとの再生時間と回数を貯めます",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = enabled,
                onCheckedChange = { next ->
                    enabled = next
                    AtMusicRepository.setEnabled(context, next)
                    // v1.9.12: ON に戻したとき、すでに再生中の曲をその場から数え直す
                    //   （次のセッション更新を待たない）。
                    AtMusicMonitor.onSettingChanged()
                }
            )
        }
        if (!hasNotificationAccess) {
            SettingsGroupDivider()
            Text(
                text = "集計には「通知へのアクセス」が必要です（再生中の曲を通知から読み取るため）。",
                color = MaterialTheme.colorScheme.error,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(vertical = 6.dp)
            )
            FilledTonalButton(
                onClick = onOpenNotificationAccessSettings,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().height(44.dp)
            ) {
                Text("通知アクセスを許可", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        SettingsGroupDivider()
        Text(
            text = "15秒以上（曲が短いときは曲の長さの40%以上）聴くと1回と数えます。" +
                "一時停止・再開・シークでは二重に数えません。",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(vertical = 6.dp)
        )
    }

    Spacer(modifier = Modifier.height(16.dp))

    // ------------------------------------------------------------- 表示の設定 --
    // v1.8.3: 依頼「アルバムのジャケットは追加できないのかな／さすがに著作権？」「設定に追加しといて」。
    //   共有画像には入れず、アプリの画面にだけ出すためのトグル。
    AtMusicGroupCard(title = "表示") {
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "曲リストにジャケットを表示",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "「よく聴いた曲」に小さなジャケットを出します（保存済み ${artCount}曲）。" +
                        "共有画像には入りません。",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                checked = showArt,
                onCheckedChange = { next ->
                    showArt = next
                    AtMusicRepository.setShowArt(context, next)
                }
            )
        }
    }

    Spacer(modifier = Modifier.height(16.dp))

    // ---------------------------------------------------------------- ヒーロー --
    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .clickable { periodMenuOpen = true }
                .padding(vertical = 4.dp, horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = snapshot.title,
                color = MaterialTheme.colorScheme.primary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Icon(
                imageVector = AppIcons.ChevronDown,
                contentDescription = "期間を選ぶ",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
        DropdownMenu(
            expanded = periodMenuOpen,
            onDismissRequest = { periodMenuOpen = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
        ) {
            for (entry in periods) {
                PeriodMenuItem(
                    entry = entry,
                    selected = entry.period == period,
                    onClick = {
                        period = entry.period
                        periodMenuOpen = false
                    }
                )
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = AppIcons.Headphones,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (period is AtMusicPeriod.Year) "今年の合計" else "この月の合計",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 13.sp
                )
            }
            Spacer(modifier = Modifier.height(2.dp))
            HeroDuration(snapshot.totalSeconds)
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (!enabled) {
                    "集計 OFF（保存した記録はそのまま見られます）"
                } else {
                    "${AtMusicText.playsText(snapshot.totalPlays)} 再生"
                },
                color = if (!enabled) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 13.sp
            )
        }
        TrendGraph(
            days = days,
            fallbackSeconds = snapshot.totalSeconds,
            periodKey = period,
            modifier = Modifier.width(104.dp).height(92.dp)
        )
    }

    if (snapshot.isEmpty) {
        Spacer(modifier = Modifier.height(12.dp))
        AtMusicEmptyCard(enabled = enabled)
    } else {
        Spacer(modifier = Modifier.height(14.dp))
        TopSongsCard(snapshot.songs.take(5), showArt)
        Spacer(modifier = Modifier.height(12.dp))
        TopArtistsCard(snapshot.artists.take(5))
    }

    Spacer(modifier = Modifier.height(16.dp))

    SettingsGroupCardSurface {
        FilledTonalButton(
            onClick = {
                scope.launch {
                    shareNote = "画像を作っています…"
                    val palette = sharePalette
                    val daysNow = days
                    val bitmap = withContext(Dispatchers.IO) {
                        AtMusicShareCard.render(snapshot, daysNow, palette)
                    }
                    val file = withContext(Dispatchers.IO) {
                        AtMusicShareCard.save(context, bitmap, snapshot.period)
                    }
                    val intent = AtMusicShareCard.shareIntent(context, file)
                    runCatching { context.startActivity(intent) }
                        .onFailure { shareNote = "共有シートを開けませんでした" }
                        .onSuccess { shareNote = null }
                }
            },
            shapes = ButtonDefaults.shapes(),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Icon(
                imageVector = AppIcons.Share,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("統計カードを共有", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        }
        if (shareNote != null) {
            Text(
                text = shareNote.orEmpty(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 11.sp,
                modifier = Modifier.padding(top = 6.dp, start = 4.dp)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        FilledTonalButton(
            onClick = { confirmReset = true },
            shapes = ButtonDefaults.shapes(),
            enabled = !snapshot.isEmpty,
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
        Text(
            text = "リセットするのは表示中の期間だけです。ほかの月の記録は残ります。",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 11.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(top = 6.dp, start = 4.dp)
        )
    }

    // 共有したあとに画面が再構成されても、作成中の表示を残しすぎない。

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("記録をリセットしますか？") },
            text = {
                Text(
                    "${snapshot.title}の再生時間・回数・ランキングを消します。" +
                        "この操作は取り消せません。"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    AtMusicRepository.resetPeriod(context, period)
                    confirmReset = false
                    shareNote = null
                },
    shapes = ButtonDefaults.shapes()
) {
                    Text("リセット", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmReset = false }, shapes = ButtonDefaults.shapes()) { Text("やめる") }
            }
        )
    }
}

// --------------------------------------------------------------------- 部品 --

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

/** 「18 時間 42 分」のヒーロー。 */
@Composable
private fun HeroDuration(totalSeconds: Long) {
    val (hours, minutes) = AtMusicText.heroParts(totalSeconds)
    // v1.8.4: 分が変わるときに、数字がパッと差し替わらず小さく入ってくる。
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
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 48.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "時間",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 15.sp,
                modifier = Modifier.padding(start = 2.dp, bottom = 9.dp)
            )
            Text(
                text = shown.second.toString(),
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 32.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 8.dp)
            )
            Text(
                text = "分",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 15.sp,
                modifier = Modifier.padding(start = 2.dp, bottom = 5.dp)
            )
        }
    }
}

/**
 * 直近7日の日別グラフ（棒）＋上をなぞる折れ線。
 *
 * 曜日は出さない（参考元と同じ）。棒と棒の隙間は 0 で、上の角だけ丸くする。
 */
@Composable
private fun TrendGraph(
    days: List<AtMusicDay>,
    fallbackSeconds: Long,
    /** 期間（月／年）。これが変わったときに棒がもう一度伸びる（v1.8.4）。 */
    periodKey: Any? = null,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val heights = remember(days, fallbackSeconds) { AtMusicGraph.barHeights(days, fallbackSeconds) }
    val ink = scheme.onSurface
    val start = scheme.primary
    val end = scheme.tertiary
    // v1.8.4: 棒が下からぬっと伸びる（期間を切り替えたときも、もう一度伸びる）。
    //   値は描画のときに読むので、伸びているあいだの再コンポーズは起きない。
    val growth = remember { Animatable(1f) }
    LaunchedEffect(periodKey) {
        growth.snapTo(0.16f)
        growth.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.66f,
                stiffness = 210f.motionStiffness()
            )
        )
    }
    Canvas(modifier) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return@Canvas
        val grow = growth.value.coerceIn(0f, 1f)
        val bottom = height - 1.dp.toPx()
        val count = heights.size.coerceAtLeast(1)
        val barWidth = width / count
        val maxBar = height * 0.74f
        val barColor = ink.copy(alpha = 0.13f)
        val points = ArrayList<Offset>(count)
        heights.forEachIndexed { index, value ->
            val barHeight = (maxBar * value * grow).coerceAtLeast(1.dp.toPx() * grow)
            val left = index * barWidth
            val top = bottom - barHeight
            val radius = minOf(barWidth * 0.5f, 4.dp.toPx())
            val path = Path().apply {
                moveTo(left, bottom)
                lineTo(left, top + radius)
                quadraticTo(left, top, left + radius, top)
                lineTo(left + barWidth - radius, top)
                quadraticTo(left + barWidth, top, left + barWidth, top + radius)
                lineTo(left + barWidth, bottom)
                close()
            }
            drawPath(path, barColor)
            points += Offset(left + barWidth * 0.5f, top - height * 0.04f)
        }
        // 棒の頂上をなぞる折れ線（先端の矢印は付けない・控えめに）。
        if (points.size >= 2) {
            val line = Path().apply {
                moveTo(points.first().x, points.first().y)
                for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
            }
            drawPath(
                line,
                brush = Brush.horizontalGradient(listOf(start, end)),
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 2.4.dp.toPx(),
                    cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    join = androidx.compose.ui.graphics.StrokeJoin.Round
                )
            )
        }
    }
}

@Composable
private fun TopSongsCard(songs: List<AtMusicSong>, showArt: Boolean = false) {
    AtMusicGroupCard(title = "よく聴いた曲") {
        if (songs.isEmpty()) {
            Text(
                text = "まだ記録がありません",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                modifier = Modifier.padding(vertical = 8.dp)
            )
            return@AtMusicGroupCard
        }
        songs.forEachIndexed { index, song ->
            if (index > 0) SettingsGroupDivider()
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${index + 1}",
                    color = if (index == 0) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 15.sp,
                    fontWeight = if (index == 0) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.width(22.dp)
                )
                if (showArt) {
                    SongArtThumbnail(title = song.title, artist = song.artist)
                    Spacer(modifier = Modifier.width(10.dp))
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = song.title,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontSize = 14.sp,
                        fontWeight = if (index == 0) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = song.artist,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    // 依頼の「再生回数・時間」を両方出す（時間は曲ごとの再生秒数）。
                    text = AtMusicText.playsAndTimeText(song.plays, song.seconds),
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

/**
 * v1.8.3: 「よく聴いた曲」の行に出す、小さなアルバムジャケット。
 *
 * 再生中に保存しておいたサムネイル（[AtMusicArtCache]）があればそれを、無ければ音符の
 * アイコンを出す（行の高さが変わらないように、どちらも同じ箱に入れる）。
 * 読み込みは IO スレッドで行い、曲が変わったときだけ読み直す。
 */
@Composable
private fun SongArtThumbnail(title: String, artist: String) {
    val context = LocalContext.current
    val scheme = MaterialTheme.colorScheme
    var image by remember(title, artist) { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(title, artist) {
        image = withContext(Dispatchers.IO) {
            AtMusicArtCache.load(context, title, artist)?.asImageBitmap()
        }
    }
    Box(
        modifier = Modifier
            .size(42.dp)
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
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun TopArtistsCard(artists: List<AtMusicArtist>) {
    AtMusicGroupCard(title = "よく聴いたアーティスト") {
        if (artists.isEmpty()) {
            Text(
                text = "まだ記録がありません",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                modifier = Modifier.padding(vertical = 8.dp)
            )
            return@AtMusicGroupCard
        }
        artists.forEachIndexed { index, artist ->
            if (index > 0) SettingsGroupDivider()
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${index + 1}",
                    color = if (index == 0) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 15.sp,
                    fontWeight = if (index == 0) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier.width(22.dp)
                )
                Text(
                    text = artist.artist,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontSize = 14.sp,
                    fontWeight = if (index == 0) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = AtMusicText.playsAndTimeText(artist.plays, artist.seconds),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 11.sp
                )
            }
        }
    }
}

@Composable
private fun AtMusicEmptyCard(enabled: Boolean) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
        color = colorScheme.surfaceContainer,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AppIcons.Headphones,
                    contentDescription = null,
                    tint = colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "まだ記録がありません",
                color = colorScheme.onSurface,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (enabled) {
                    "音楽を再生すると、ここに再生時間・回数・よく聴いた曲が溜まります。"
                } else {
                    "集計が OFF です。上のスイッチを ON にすると貯まり始めます。"
                },
                color = colorScheme.onSurfaceVariant,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}

/** 見出し＋角丸カード（設定画面のグループと同じ見た目）。 */
@Composable
private fun AtMusicGroupCard(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    Column {
        Text(
            text = title,
            color = colorScheme.primary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
        )
        Surface(
            color = colorScheme.surfaceContainer,
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                content = content
            )
        }
    }
}

/** 見出しの無い、操作ボタンだけを載せる角丸カード。 */
@Composable
private fun SettingsGroupCardSurface(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            content = content
        )
    }
}

/** 共有カードの色（黒地の ChargeClock に合わせた M3 の色）。 */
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
