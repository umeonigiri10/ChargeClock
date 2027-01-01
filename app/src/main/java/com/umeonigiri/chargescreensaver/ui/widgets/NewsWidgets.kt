package com.umeonigiri.chargescreensaver.ui.widgets

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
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
import com.umeonigiri.chargescreensaver.news.NewsSwipeDirection
import com.umeonigiri.chargescreensaver.news.NewsSwipeGesture
import com.umeonigiri.chargescreensaver.news.NewsThumbPreload
import com.umeonigiri.chargescreensaver.ui.AppIcons
import com.umeonigiri.chargescreensaver.ui.motionMillis
import com.umeonigiri.chargescreensaver.ui.motionStiffness
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
 *  - v2.6.0: カードを左右に横スワイプしても切り替えられる（左で次・右で前・指に追従）。
 *    通常表示のときだけ有効で、レイアウト編集モードやプレビューのタップ遷移中は無効（[swipeEnabled]）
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
    titleMinLines: Int = 1,
    /**
     * v2.6.0: ニュースカードを左右にスワイプして前後の記事へ切り替えられるか。
     * スクリーンセーバーの通常表示のときだけ true。レイアウト編集モード（ドラッグ・リサイズ）や
     * プレビューのカードタップ遷移中は false にして、キャンバス操作と干渉させない。
     */
    swipeEnabled: Boolean = true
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

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current.density
    // v2.6.0: 横スワイプで記事を送るための状態。
    //   offsetPx は今の記事ページの横位置（左スワイプでマイナス）。隣のページは
    //   「offsetPx < 0 なら次の記事が offsetPx + 幅」「offsetPx > 0 なら前の記事が offsetPx - 幅」に並ぶ。
    var cardWidthPx by remember(linksKey) { mutableFloatStateOf(0f) }
    var offsetPx by remember(linksKey) { mutableFloatStateOf(0f) }
    var dragging by remember(linksKey) { mutableStateOf(false) }
    var slideJob by remember(linksKey) { mutableStateOf<Job?>(null) }
    val canSwipe = NewsSwipeGesture.enabled(articles.size, swipeEnabled)

    // 現在の位置から、その向きへ送り切って記事を切り替える。
    // 前へ／次へボタン・12秒ごとの自動送り・スワイプ確定のすべてがここを通る。
    fun slideTo(direction: NewsSwipeDirection) {
        if (articles.size <= 1) return
        val targetIndex = NewsSwipeGesture.indexFor(index, articles.size, direction)
        val width = cardWidthPx
        if (width <= 0f) {
            index = targetIndex
            offsetPx = 0f
            return
        }
        slideJob?.cancel()
        slideJob = scope.launch {
            val target = NewsSwipeGesture.exitOffsetPx(width, direction)
            val duration = NewsSwipeGesture.settleDurationMillis(offsetPx, width, direction)
            animate(
                initialValue = offsetPx,
                targetValue = target,
                animationSpec = tween(duration.motionMillis())
            ) { value, _ -> offsetPx = value }
            // 隣のページがちょうど中央に来た位置で、記事の番号を切り替える。
            // v2.6.1: 番号と位置のリセットは同じスナップショットで同時に確定する
            //   （別々に反映されると、確定の瞬間に前の記事が1フレーム中央に見える）。
            Snapshot.withMutableSnapshot {
                index = targetIndex
                offsetPx = 0f
            }
        }
    }

    // 閾値に届かず指を離したときは、バネで元の位置へ戻す。
    fun snapBack() {
        if (offsetPx == 0f) return
        slideJob?.cancel()
        slideJob = scope.launch {
            animate(
                initialValue = offsetPx,
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = NewsSwipeGesture.SNAP_BACK_STIFFNESS.motionStiffness()
                )
            ) { value, _ -> offsetPx = value }
            offsetPx = 0f
        }
    }

    // 12秒ごとに次の記事へ（手動で切り替えたらその記事から12秒数え直す。ドラッグ中は数えない）
    LaunchedEffect(linksKey, safeIndex, dragging) {
        if (articles.size > 1 && !dragging) {
            delay(12_000L)
            slideTo(NewsSwipeDirection.NEXT)
        }
    }
    // v2.6.1: 前後の記事（次の記事・前の記事）のサムネイルを先にメモリキャッシュへ読み込んでおく。
    //   スワイプを始めた最初のフレームや確定直後に、隣のページがプレースホルダーを挟まず
    //   画像を出せるようにする（読み込み済みの画像は NewsThumb が同期に取り出す）。
    val neighborImageUrls = remember(articles, safeIndex) {
        NewsThumbPreload.imageUrls(articles, safeIndex)
    }
    LaunchedEffect(neighborImageUrls) {
        if (neighborImageUrls.isEmpty()) return@LaunchedEffect
        coroutineScope {
            neighborImageUrls.forEach { url ->
                launch { runCatching { NewsImageLoader.preload(url) } }
            }
        }
    }
    LaunchedEffect(articles.size) {
        if (index > articles.lastIndex) index = 0
    }

    // v2.6.0: ニュースカードの横スワイプ。左で次の記事、右で前の記事。
    //   ・記事が2件以上あり、通常表示（swipeEnabled）のときだけ付ける。
    //   ・横がはっきり優勢なときだけ横スワイプとして受け取り、縦寄りの動きには何も消費せず任せる
    //     （通知カードの縦スクロール・スタックの上下スワイプと干渉しない）。
    //   ・スロップを超えるまで消費しないので、記事のタップ（clickable）もそのまま効く。
    val swipeModifier: Modifier = if (canSwipe) {
        Modifier.pointerInput(linksKey, density) {
            val slop = viewConfiguration.touchSlop
            while (true) {
                var claimed: Boolean? = null
                var velocityX = 0f
                var dragAnchorTotalX = 0f
                var dragStartOffset = 0f
                awaitPointerEventScope {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // 指が触れている間は自動送りを止める（離したあとに12秒数え直す）。
                    dragging = true
                    // 指が触れたら、進行中のスライド（ボタン・自動送り）は止める。
                    // 途中の位置は offsetPx に残っているので、そのまま指の操作へ引き継ぐ。
                    if (slideJob?.isActive == true) {
                        slideJob?.cancel()
                        slideJob = null
                    }
                    val tracker = VelocityTracker()
                    tracker.addPosition(down.uptimeMillis, down.position)
                    var total = Offset.Zero
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        tracker.addPosition(change.uptimeMillis, change.position)
                        if (!change.pressed || change.changedToUpIgnoreConsumed()) break
                        val delta = change.positionChange()
                        total += delta
                        if (claimed == null && total.getDistance() > slop) {
                            claimed = NewsSwipeGesture.claimsHorizontal(total.x, total.y)
                            if (claimed == true) {
                                dragStartOffset = offsetPx
                                dragAnchorTotalX = total.x
                            }
                        }
                        if (claimed == false) break
                        if (claimed == true) {
                            change.consume()
                            val limit = cardWidthPx.coerceAtLeast(1f)
                            offsetPx = (dragStartOffset + (total.x - dragAnchorTotalX)).coerceIn(-limit, limit)
                        }
                    }
                    if (claimed == true) {
                        velocityX = runCatching { tracker.calculateVelocity().x }.getOrDefault(0f)
                    }
                }
                // 指が離れた（または縦寄りの動きとして親に任せた）。
                if (dragging) dragging = false
                if (claimed == true) {
                    val direction = NewsSwipeGesture.directionFor(offsetPx, cardWidthPx, velocityX, density)
                    if (direction != null) {
                        slideTo(direction)
                    } else if (offsetPx != 0f) {
                        snapBack()
                    }
                } else if (offsetPx != 0f) {
                    // 途中で止まっていたスライドを、指を離したら元へ戻す。
                    snapBack()
                }
            }
        }
    } else Modifier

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
                    onClick = { slideTo(NewsSwipeDirection.PREVIOUS) }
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
                    onClick = { slideTo(NewsSwipeDirection.NEXT) }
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
            // v2.6.0: カードの中身を横スワイプのページ送りにした。
            //   指の座標は動かないこの Box で受け、記事ページだけを graphicsLayer で横にずらす。
            // v2.6.1: 各ページは記事のリンクで key 付けする。スライドの確定で隣のページ（次の記事）が
            //   現在のページへ繰り上がるとき、同じ key のコンポジションがそのまま引き継がれ、
            //   読み込み済みのサムネイル（NewsThumb の状態）も残る。key が無いと位置の枠で
            //   使い回され、切り替えた瞬間に前の記事の画像が一瞬見えてチカチカした。
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (stretch) Modifier.fillMaxHeight() else Modifier)
                    .clipToBounds()
                    .onSizeChanged { if (it.width > 0) cardWidthPx = it.width.toFloat() }
                    .then(swipeModifier)
            ) {
                key(current.link) {
                    NewsCardPage(
                        item = current,
                        itemIndex = safeIndex,
                        articleCount = articles.size,
                        settings = settings,
                        colors = colors,
                        compact = compact,
                        stretch = stretch,
                        titleMinLines = titleMinLines,
                        translationXPx = offsetPx,
                        onOpen = onOpen
                    )
                }
                // 隣のページは、指でのドラッグ中・送りのアニメーション中だけ描く。
                if (offsetPx < 0f) {
                    val nextIndex = NewsSwipeGesture.nextIndex(safeIndex, articles.size)
                    if (nextIndex != safeIndex) {
                        val next = articles[nextIndex]
                        key(next.link) {
                            NewsCardPage(
                                item = next,
                                itemIndex = nextIndex,
                                articleCount = articles.size,
                                settings = settings,
                                colors = colors,
                                compact = compact,
                                stretch = stretch,
                                titleMinLines = titleMinLines,
                                translationXPx = offsetPx + cardWidthPx,
                                onOpen = onOpen
                            )
                        }
                    }
                } else if (offsetPx > 0f) {
                    val prevIndex = NewsSwipeGesture.previousIndex(safeIndex, articles.size)
                    if (prevIndex != safeIndex) {
                        val prev = articles[prevIndex]
                        key(prev.link) {
                            NewsCardPage(
                                item = prev,
                                itemIndex = prevIndex,
                                articleCount = articles.size,
                                settings = settings,
                                colors = colors,
                                compact = compact,
                                stretch = stretch,
                                titleMinLines = titleMinLines,
                                translationXPx = offsetPx - cardWidthPx,
                                onOpen = onOpen
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * ニュースカードの1記事分のページ（v2.6.0）。
 *
 * 横スワイプで前後の記事を滑らせて切り替えるため、1記事ぶんをカード幅いっぱいの面として描き、
 * [translationXPx] だけ横へずらして重ねる。中身の並びは従来のカードと同じ。
 */
@Composable
private fun NewsCardPage(
    item: NewsArticle,
    itemIndex: Int,
    articleCount: Int,
    settings: NewsSettings,
    colors: NewsWidgetColors,
    compact: Boolean,
    stretch: Boolean,
    titleMinLines: Int,
    translationXPx: Float,
    onOpen: (NewsArticle) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (stretch) Modifier.fillMaxSize() else Modifier)
            .graphicsLayer { translationX = translationXPx },
        // v2.2.2: スタック内で縦に広がったカードでは、記事の中身を歪めず中央揃え。
        contentAlignment = if (stretch) Alignment.Center else Alignment.TopStart
    ) {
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
                if (articleCount > 1) {
                    Spacer(modifier = Modifier.height(if (compact) 3.dp else 4.dp))
                    if (articleCount <= 6) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            repeat(articleCount) { i ->
                                val active = i == itemIndex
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
                            text = "${itemIndex + 1} / $articleCount",
                            color = colors.secondary,
                            fontSize = if (compact) 9.sp else 10.sp
                        )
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
    // v2.6.1: スライド時の画像チカチカ対策。
    //   - メモリキャッシュにある画像は、コンポジション中に同期で取り出して最初のフレームから描く
    //     （NewsThumbPreload の先読みで、隣の記事もキャッシュに入っている）。
    //   - 以前は produceState(initialValue = null, key1 = imageUrl) で、状態が URL ごとに
    //     作り直されず null のまま始まっていた／URL を変えても前の記事の Bitmap を引きずっていた。
    //     そのため、隣のページを描き始めた最初のフレームはプレースホルダー（新聞アイコン）に、
    //     切り替え確定直後は前の記事の画像に一瞬なってから新しい画像へ差し替わっていた。
    //   - 画像がまだキャッシュに無いときだけ null（プレースホルダー）から始めて非同期で読み込む。
    var image by remember(imageUrl) { mutableStateOf<ImageBitmap?>(NewsImageLoader.cached(imageUrl)) }
    LaunchedEffect(imageUrl) {
        if (image == null) image = NewsImageLoader.load(imageUrl)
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
