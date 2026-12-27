package com.umeonigiri.chargescreensaver.ui.widgets

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.umeonigiri.chargescreensaver.data.NewsSettings
import com.umeonigiri.chargescreensaver.news.NewsArticle
import com.umeonigiri.chargescreensaver.news.NewsUiState
import com.umeonigiri.chargescreensaver.news.NewsImageLoader
import com.umeonigiri.chargescreensaver.ui.AppIcons
import com.umeonigiri.chargescreensaver.ui.motionMillis
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

/** ニュースウィジェットの配色（画面のテーマ・夜間減光から作る）。 */
data class NewsWidgetColors(
    val container: Color,
    val title: Color,
    val secondary: Color,
    val accent: Color,
    val subtle: Color,
    val placeholder: Color
)

/**
 * ニュースカード（v2.0.0）。
 *
 * 記事画像・タイトル・配信元・日時をカードで1件ずつ表示する。
 *  - 12秒ごとに次の記事へ自動で切り替わる（前へ／次へボタンでも切り替え可）
 *  - 更新ボタンで RSS を再取得
 *  - カードをタップするとブラウザで記事を開く
 * 記事が0件のときは、取得中なら小さな「取得中」枠を出し、それ以外は何も出さない。
 */
@Composable
internal fun NewsCardsWidget(
    articles: List<NewsArticle>,
    settings: NewsSettings,
    isLoading: Boolean,
    colors: NewsWidgetColors,
    onOpen: (NewsArticle) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    /**
     * v2.2.2: スタック内でカード背景ごと枠いっぱいに広げる（[LocalStackPageFill]）。
     * 見出し行は上端のまま、記事カード（Surface）が残りの高さを満たし、記事の中身は中央揃え。
     */
    stretch: Boolean = false,
    /**
     * v2.3.10: 見出し（タイトル）の最低行数。通常表示は 1。
     * スタックの基準高さを測る計測パス（[StackPageFillMode.NATURAL]）だけ 2 を渡し、
     * 見出しが2行になる記事でも枠から切れない高さを確保する（[newsStackMeasurementArticles]）。
     */
    titleMinLines: Int = 1
) {
    if (articles.isEmpty()) {
        if (isLoading) {
            Surface(
                color = colors.container,
                shape = RoundedCornerShape(20.dp),
                modifier = if (stretch) modifier.fillMaxHeight() else modifier
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = colors.accent
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("ニュースを取得中…", color = colors.secondary, fontSize = 12.sp)
                }
            }
        }
        return
    }

    val linksKey = remember(articles) { articles.map { it.link } }
    var index by remember(linksKey) { mutableIntStateOf(0) }
    val safeIndex = index.coerceIn(0, articles.lastIndex)
    val current = articles[safeIndex]

    // 12秒ごとに次の記事へ（手動で切り替えたらその記事から12秒数え直す）
    LaunchedEffect(linksKey, safeIndex) {
        if (articles.size > 1) {
            delay(12_000L)
            index = (safeIndex + 1) % articles.size
        }
    }
    LaunchedEffect(articles.size) {
        if (index > articles.lastIndex) index = 0
    }

    Column(modifier = modifier.then(if (stretch) Modifier.fillMaxHeight() else Modifier)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = AppIcons.Newspaper,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(if (compact) 12.dp else 14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = "ニュース",
                color = colors.secondary,
                fontSize = if (compact) 10.sp else 11.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(13.dp),
                    strokeWidth = 2.dp,
                    color = colors.accent
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            val buttonSize = if (compact) 22.dp else 26.dp
            val iconSize = if (compact) 16.dp else 18.dp
            if (articles.size > 1) {
                NewsIconButton(
                    contentDescription = "前の記事",
                    size = buttonSize,
                    onClick = { index = (safeIndex - 1 + articles.size) % articles.size }
                ) {
                    Icon(
                        imageVector = AppIcons.ChevronLeft,
                        contentDescription = null,
                        tint = colors.secondary,
                        modifier = Modifier.size(iconSize)
                    )
                }
                NewsIconButton(
                    contentDescription = "次の記事",
                    size = buttonSize,
                    onClick = { index = (safeIndex + 1) % articles.size }
                ) {
                    Icon(
                        imageVector = AppIcons.ChevronRight,
                        contentDescription = null,
                        tint = colors.secondary,
                        modifier = Modifier.size(iconSize)
                    )
                }
            }
            NewsIconButton(contentDescription = "ニュースを更新", size = buttonSize, onClick = onRefresh) {
                Icon(
                    imageVector = AppIcons.Refresh,
                    contentDescription = null,
                    tint = colors.secondary,
                    modifier = Modifier.size(if (compact) 15.dp else 17.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(if (compact) 2.dp else 4.dp))

        Surface(
            color = colors.container,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (stretch) Modifier.fillMaxHeight() else Modifier)
        ) {
            AnimatedContent(
                targetState = current,
                contentKey = { it.link },
                transitionSpec = {
                    (fadeIn(tween(280.motionMillis())) + slideInHorizontally(tween(280.motionMillis())) { it / 10 }) togetherWith
                        (fadeOut(tween(180.motionMillis())) + slideOutHorizontally(tween(180.motionMillis())) { -it / 12 })
                },
                label = "newsCard",
                // v2.2.2: スタック内で縦に広がったカードでは、記事の中身を歪めず中央揃え。
                contentAlignment = if (stretch) Alignment.Center else Alignment.TopStart,
                modifier = if (stretch) Modifier.fillMaxSize() else Modifier
            ) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClickLabel = "記事を開く"
                        ) { onOpen(item) }
                        .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = if (compact) 5.dp else 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (settings.showCardImages) {
                        NewsThumb(
                            imageUrl = item.imageUrl,
                            colors = colors,
                            sizeDp = if (compact) 46 else 66
                        )
                        Spacer(modifier = Modifier.width(if (compact) 8.dp else 10.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            color = colors.title,
                            fontSize = if (compact) 12.sp else 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = if (compact) 15.sp else 19.sp,
                            minLines = titleMinLines.coerceAtLeast(1),
                            maxLines = maxOf(2, titleMinLines.coerceAtLeast(1)),
                            overflow = TextOverflow.Ellipsis
                        )
                        if (settings.showCardSourceAndTime) {
                            Spacer(modifier = Modifier.height(if (compact) 2.dp else 3.dp))
                            Text(
                                text = formatNewsMeta(item),
                                color = colors.secondary,
                                fontSize = if (compact) 9.sp else 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (articles.size > 1) {
                            Spacer(modifier = Modifier.height(if (compact) 3.dp else 4.dp))
                            if (articles.size <= 6) {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    repeat(articles.size) { i ->
                                        val active = i == safeIndex
                                        Box(
                                            modifier = Modifier
                                                .size(if (active) (if (compact) 5.dp else 6.dp) else (if (compact) 3.dp else 4.dp))
                                                .clip(CircleShape)
                                                .background(
                                                    if (active) colors.accent
                                                    else colors.secondary.copy(alpha = 0.45f)
                                                )
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = "${safeIndex + 1} / ${articles.size}",
                                    color = colors.secondary,
                                    fontSize = if (compact) 9.sp else 10.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NewsIconButton(
    contentDescription: String,
    size: androidx.compose.ui.unit.Dp = 26.dp,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onClick() }
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun NewsThumb(imageUrl: String?, colors: NewsWidgetColors, sizeDp: Int) {
    val image by produceState<ImageBitmap?>(initialValue = null, key1 = imageUrl) {
        value = NewsImageLoader.load(imageUrl)
    }
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(colors.placeholder),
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
                imageVector = AppIcons.Newspaper,
                contentDescription = null,
                tint = colors.secondary.copy(alpha = 0.7f),
                modifier = Modifier.size((sizeDp / 3).dp)
            )
        }
    }
}

/**
 * v2.3.10: スタックの基準高さ計測用の仮記事。
 *
 * 自由配置でニュースカードを通知カードなどと合体（スタック）させているとき、スタックの枠の高さは
 * 「基準幅・等倍で測った中身の自然な高さ × 高さ比 × カードサイズ比」で決まる（v2.4.4 から幅比には依存しない）。
 * 以前はこれを実際に表示中の内容で測っていたため、起動直後で記事を取得中
 * （「ニュースを取得中…」の小さな枠）のときに測ると、その小さい高さのまま固定され、
 * 記事が届いてもカードが潰れて下が切れていた（実機報告「配置のプレビューだと大きいのに
 * 実際に見ると下の方が削れて見えない」）。また記事は12秒ごとに切り替わるので、
 * 見出しが1行の記事と2行の記事で測るたびに高さが変わってしまう。
 *
 * そこで計測パス（[StackPageFillMode.NATURAL]）だけは、実際の記事や取得中表示ではなく
 * この仮記事と見出しの最低2行（[NewsCardsWidget] の `titleMinLines = 2`）で
 * 「一番高くなる状態」を測る。実データの有無・見出しの長さに左右されず、いつ測っても同じ高さになり、
 * どの記事（見出し2行・配信元/日時つき）でも枠から切れない。
 * 記事が2件以上あるときはページドット行と前へ/次へボタンも付くため、仮記事も2件にする。
 */
internal fun newsStackMeasurementArticles(actualCount: Int): List<NewsArticle> {
    val count = if (actualCount >= 2) 2 else 1
    return List(count) { index ->
        NewsArticle(
            id = "stack-measure-$index",
            title = "ニュースの見出しがここに入ります。長い見出しが2行になってもカードが切れないようにするための計測用の見出しです",
            link = "https://example.invalid/stack-measure-$index",
            source = "主要ニュース",
            publishedAtMs = 1L,
            imageUrl = null
        )
    }
}

/**
 * v2.3.10: [NewsCardsWidget] へ渡す表示引数。スタックの基準高さ計測パス
 * （[StackPageFillMode.NATURAL]）のときだけ、実際の記事・取得中表示ではなく仮カードで測る。
 */
internal data class NewsCardsDisplayArgs(
    val articles: List<NewsArticle>,
    val isLoading: Boolean,
    val titleMinLines: Int
)

internal fun newsCardsDisplayArgs(news: NewsUiState, measuringStackBase: Boolean): NewsCardsDisplayArgs =
    if (measuringStackBase) {
        NewsCardsDisplayArgs(
            articles = newsStackMeasurementArticles(news.cards.size),
            isLoading = false,
            titleMinLines = 2
        )
    } else {
        NewsCardsDisplayArgs(
            articles = news.cards,
            isLoading = news.isLoading,
            titleMinLines = 1
        )
    }

/** 配信元 · 日時の短い文字列（例：`NHK 主要ニュース · 12/18 19:45`）。 */
internal fun formatNewsMeta(article: NewsArticle): String {
    val parts = ArrayList<String>(2)
    if (article.source.isNotBlank()) parts.add(article.source)
    if (article.publishedAtMs > 0L) {
        val published = Calendar.getInstance().apply { timeInMillis = article.publishedAtMs }
        val now = Calendar.getInstance()
        val sameYear = published.get(Calendar.YEAR) == now.get(Calendar.YEAR)
        val format = SimpleDateFormat(if (sameYear) "M/d HH:mm" else "yyyy/M/d HH:mm", Locale.JAPAN)
        parts.add(format.format(Date(article.publishedAtMs)))
    }
    return parts.joinToString(" · ")
}

/**
 * ニューステロップ（v2.0.0、v2.0.1 で時間ベースの一定速度スクロールへ変更）。
 *
 * 複数の見出しを1本の帯に並べて、右から左へ横スクロールで流す。
 *  - 速度は [speedDpPerSec]（dp/秒）だけで決まり、記事の件数・文字数に左右されない。
 *  - 位置は `withFrameNanos` のフレーム時刻の差（秒）から計算するので、フレームレートに依存しない。
 *  - 帯を複数組つなげてシームレスにループするので、記事が少なくても途中で途切れない。
 *  - 位置は `offset` の配置フェーズだけで動かすので、毎フレーム再コンポーズしない。
 * 各見出しはタップでその記事をブラウザで開く。記事が0件のときは何も描かない。
 */
@Composable
internal fun NewsTickerWidget(
    articles: List<NewsArticle>,
    colors: NewsWidgetColors,
    onOpen: (NewsArticle) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    /** スクロール速度（dp/秒）。設定スライダーの値をそのまま渡す。 */
    speedDpPerSec: Float = NewsSettings.DEFAULT_TICKER_SPEED.toFloat(),
    /**
     * v2.2.2: スタック内で背景ごと枠いっぱいに広げ、テロップの行は縦中央に置く。
     */
    stretch: Boolean = false
) {
    if (articles.isEmpty()) return
    val density = LocalDensity.current
    val rowHeight = if (compact) 26.dp else 30.dp
    val linksKey = remember(articles) { articles.map { it.link } }
    // スライダーを動かしたときは、位置を最初へ戻さず次のフレームから新しい速度にする。
    val speedState = rememberUpdatedState(
        speedDpPerSec.coerceIn(
            NewsSettings.MIN_TICKER_SPEED.toFloat(),
            NewsSettings.MAX_TICKER_SPEED.toFloat()
        )
    )
    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(colors.container)
            .then(if (stretch) Modifier.fillMaxHeight() else Modifier)
            .clipToBounds(),
        contentAlignment = if (stretch) Alignment.Center else Alignment.TopStart
    ) {
        val containerWidthPx = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
        // 1組ぶん（最後の見出しの後ろの余白を含む）の幅。この距離だけ動いたら先頭へ戻すと継ぎ目なくループする。
        var copyWidthPx by remember(linksKey) { mutableIntStateOf(0) }
        // 1組が画面幅より短いときは、画面が切れないよう組の数を増やす（最小2組）。
        val copyCount = if (copyWidthPx > 0) {
            (ceil(containerWidthPx / copyWidthPx).toInt() + 1).coerceIn(2, 8)
        } else {
            2
        }
        var offsetPx by remember(linksKey, containerWidthPx) {
            mutableFloatStateOf(containerWidthPx)
        }
        LaunchedEffect(linksKey, containerWidthPx, copyWidthPx, density.density) {
            val stripWidth = copyWidthPx.toFloat()
            if (stripWidth <= 0f) return@LaunchedEffect
            if (offsetPx > containerWidthPx || offsetPx < -stripWidth) offsetPx = containerWidthPx
            var lastFrameNs = withFrameNanos { it }
            while (true) {
                withFrameNanos { frameNs ->
                    var dtSec = (frameNs - lastFrameNs) / 1_000_000_000f
                    lastFrameNs = frameNs
                    // 画面が休止していた直後などの大きな飛びを抑える（不自然な加速を防ぐ）。
                    if (dtSec < 0f) dtSec = 0f
                    if (dtSec > 0.1f) dtSec = 0.1f
                    val pxPerSec = speedState.value * density.density
                    var next = offsetPx - pxPerSec * dtSec
                    while (next <= -stripWidth) next += stripWidth
                    offsetPx = next
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(rowHeight),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                modifier = Modifier
                    .offset {
                        IntOffset(offsetPx.roundToInt(), 0)
                    }
                    .unboundedWidth()
                    .onSizeChanged { if (it.width > 0) copyWidthPx = it.width / copyCount },
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(copyCount) { copyIndex ->
                    Row(
                        modifier = if (copyIndex == 0) {
                            Modifier.onSizeChanged { if (it.width > 0) copyWidthPx = it.width }
                        } else {
                            Modifier
                        },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        articles.forEach { article ->
                            Row(
                                modifier = Modifier
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClickLabel = "記事を開く"
                                    ) { onOpen(article) }
                                    .padding(vertical = if (compact) 3.dp else 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(colors.accent)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = article.title,
                                    color = colors.title,
                                    fontSize = if (compact) 11.sp else 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Spacer(modifier = Modifier.width(24.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 子を制約の横幅に縛らずに測り、実際の幅をそのまま自分の幅として報告する。
 * テロップのように画面より長い1本の行を、切れずに流すために使う。
 */
private fun Modifier.unboundedWidth(): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(
        constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity)
    )
    layout(placeable.width, placeable.height) {
        placeable.place(0, 0)
    }
}
