package com.umeonigiri.chargescreensaver.news

import android.content.Context
import com.umeonigiri.chargescreensaver.data.NewsFeed
import com.umeonigiri.chargescreensaver.data.NewsSettings
import com.umeonigiri.chargescreensaver.data.NewsUrl
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Collections
import java.util.Locale

/** 1フィードの取得状況（設定画面の表示用）。 */
data class FeedStatus(
    val feedId: String,
    val title: String,
    val articleCount: Int,
    val fetchedAtMs: Long,
    val error: String? = null
)

/** ニュース画面へ渡す状態（描画はこの値だけを見る）。 */
data class NewsUiState(
    val cards: List<NewsArticle> = emptyList(),
    val ticker: List<NewsArticle> = emptyList(),
    val allCount: Int = 0,
    val isLoading: Boolean = false,
    val lastUpdatedMs: Long = 0L,
    val lastAttemptMs: Long = 0L,
    val statuses: List<FeedStatus> = emptyList(),
    val lastError: String? = null,
    /** キャッシュの読み込みが一通り終わったか。 */
    val ready: Boolean = false
)

/**
 * RSS ニュースの取得・キャッシュ・画面向けの状態づくり（v2.0.0）。
 *
 * 役割の分離（仕様 §4）:
 *  - 通信と解析はこのクラスの IO スコープで行い、画面（Composable）は [state] を読むだけ。
 *  - 通信中・失敗中・オフラインでも、画面の描画は止まらない。
 *  - 最後に取得できた記事を端末内のファイル（`filesDir/news_cache.json`）に保存し、
 *    オフライン時は前回の記事を表示する。
 *  - フィードごとにキャッシュするので、片方のフィードが失敗しても前回の記事は残る。
 *  - 例外はすべてこの中で握り、[NewsUiState.lastError] / [FeedStatus.error] に載せる。
 */
class NewsRepository(
    context: Context,
    private val http: RssHttp = UrlConnectionRssHttp(),
    private val clock: () -> Long = { System.currentTimeMillis() }
) {
    private data class FeedCacheEntry(
        val feedId: String,
        val feedUrl: String,
        val feedTitle: String,
        val fetchedAtMs: Long,
        val articles: List<NewsArticle>
    )

    private data class FetchOutcome(
        val entry: FeedCacheEntry?,
        val error: String?
    )

    private val appContext = context.applicationContext ?: context
    private val cacheFile = File(appContext.filesDir, CACHE_FILE_NAME)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refreshMutex = Mutex()
    private val lock = Any()

    private val _state = MutableStateFlow(NewsUiState())
    val state: StateFlow<NewsUiState> = _state.asStateFlow()

    @Volatile
    private var currentSettings: NewsSettings = NewsSettings()

    private var cache: MutableMap<String, FeedCacheEntry> = HashMap()
    private val errors = HashMap<String, String>()
    private var cacheLoaded = false

    @Volatile
    private var lastAttemptMs: Long = 0L

    /** 有効フィードの URL の並び。変わったら次の自動更新をすぐ試す。 */
    @Volatile
    private var lastFeedSignature: String = ""

    @Volatile
    private var forceNextRefresh: Boolean = false

    @Volatile
    private var closed = false

    private var inFlight: Job? = null

    init {
        // 端末内キャッシュの読み込みだけ（通信はしない）。
        scope.launch {
            runCatching {
                synchronized(lock) {
                    ensureCacheLoadedLocked()
                    rebuildStateLocked()
                }
            }
            // v2.0.1: キャッシュ済みの記事に画像が無ければ OGP 画像を裏で補完する。
            scheduleImageEnrichment()
        }
    }

    /**
     * 画面（プレビュー／本番／設定）で使う設定を反映する。
     * 通信はせず、手元のキャッシュから表示を組み直す。
     */
    fun applySettings(settings: NewsSettings) {
        if (closed) return
        currentSettings = settings
        val signature = settings.enabledFeeds.joinToString("|") { it.id + "=" + it.url }
        if (signature != lastFeedSignature) {
            // フィードの追加・削除・URL 変更があったら、次の自動更新ですぐ取りに行く。
            lastFeedSignature = signature
            lastAttemptMs = 0L
            forceNextRefresh = true
        }
        scope.launch {
            runCatching {
                synchronized(lock) {
                    ensureCacheLoadedLocked()
                    rebuildStateLocked()
                }
            }
            scheduleImageEnrichment()
        }
    }

    /**
     * 更新の間隔が来ていれば更新する（定期呼び出し用）。
     * ニュースが両方 OFF・フィードが無い・無効のときは通信しない。
     */
    fun refreshIfDue(settings: NewsSettings) {
        if (closed) return
        applySettings(settings)
        if (!settings.needsFetch) return
        val force = forceNextRefresh
        forceNextRefresh = false
        val now = clock()
        val intervalMs = settings.refreshInterval.minutes * 60_000L
        val last = maxOf(lastAttemptMs, _state.value.lastUpdatedMs)
        if (force || last == 0L || now - last >= intervalMs) {
            refreshNow(settings)
        }
    }

    /** いますぐ更新する（設定画面の「今すぐ更新」や初回取得）。 */
    fun refreshNow(settings: NewsSettings) {
        if (closed) return
        currentSettings = settings
        applySettings(settings)
        if (inFlight?.isActive == true) {
            // 取得中に設定が変わったときは、完了後の次のチェックでもう一度取り直す。
            forceNextRefresh = true
            return
        }
        forceNextRefresh = false
        inFlight = scope.launch {
            refreshInternal(settings)
        }
    }

    /**
     * 表示中・プレビュー中に呼ぶ自動更新ループ。
     * 呼び出し元のコルーチンがキャンセルされると止まる（画面が裏に回ったら通信しない）。
     */
    suspend fun autoRefreshLoop(settings: NewsSettings) {
        applySettings(settings)
        while (currentCoroutineContext().isActive) {
            refreshIfDue(settings)
            delay(AUTO_LOOP_INTERVAL_MS)
        }
    }

    fun close() {
        closed = true
        inFlight?.cancel()
        scope.cancel()
    }

    // ------------------------------------------------------------------ 取得本体

    private suspend fun refreshInternal(settings: NewsSettings) {
        if (!refreshMutex.tryLock()) return
        try {
            // v2.0.1: 更新のたびに、OGP 画像の再試行を一度だけ許す。
            ogAttempted.clear()
            synchronized(lock) { ensureCacheLoadedLocked() }
            val feeds = settings.enabledFeeds
            if (feeds.isEmpty()) {
                synchronized(lock) { rebuildStateLocked() }
                return
            }
            lastAttemptMs = clock()
            _state.value = _state.value.copy(isLoading = true)
            val maxPerFeed = settings.maxArticlesPerFeed
                .coerceIn(NewsSettings.MIN_ARTICLES, NewsSettings.MAX_ARTICLES)

            // 各フィードを並行取得（それぞれ別スレッド・短いタイムアウト・失敗しても他は続く）
            val results = coroutineScope {
                feeds.map { feed ->
                    async {
                        val outcome = try {
                            fetchFeed(feed, maxPerFeed)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (t: Throwable) {
                            FetchOutcome(null, t.javaClass.simpleName.ifBlank { "Error" })
                        }
                        feed to outcome
                    }
                }.awaitAll()
            }

            NewsImageLoader.forgetFailures()
            synchronized(lock) {
                ensureCacheLoadedLocked()
                errors.remove(ERROR_KEY_ALL)
                val newCache = HashMap(cache)
                for ((feed, outcome) in results) {
                    if (outcome.entry != null) {
                        // v2.0.1: 前回の取得で OGP から補完した画像 URL は、同じ記事なら引き継ぐ。
                        val prevByLink = cache[feed.id]
                            ?.takeIf { it.feedUrl == feed.url }
                            ?.articles
                            ?.associateBy { it.link }
                        val mergedArticles = outcome.entry.articles.map { article ->
                            if (article.imageUrl.isNullOrBlank()) {
                                prevByLink?.get(article.link)?.imageUrl
                                    ?.takeIf { it.isNotBlank() }
                                    ?.let { article.copy(imageUrl = it) }
                                    ?: article
                            } else {
                                article
                            }
                        }
                        newCache[feed.id] = outcome.entry.copy(articles = mergedArticles)
                        errors.remove(feed.id)
                    } else {
                        errors[feed.id] = outcome.error ?: "取得できませんでした"
                    }
                }
                cache = newCache
                saveCacheLocked()
                rebuildStateLocked()
                _state.value = _state.value.copy(isLoading = false, lastAttemptMs = lastAttemptMs)
            }
            // v2.0.1: 画像の無い記事ページから OGP 画像を裏で補完する（表示は待たせない）。
            scheduleImageEnrichment()
        } catch (e: CancellationException) {
            synchronized(lock) { _state.value = _state.value.copy(isLoading = false) }
            throw e
        } catch (t: Throwable) {
            synchronized(lock) {
                errors[ERROR_KEY_ALL] = t.javaClass.simpleName.ifBlank { "Error" }
                rebuildStateLocked()
                _state.value = _state.value.copy(isLoading = false, lastAttemptMs = lastAttemptMs)
            }
        } finally {
            refreshMutex.unlock()
        }
    }

    private fun fetchFeed(feed: NewsFeed, maxArticles: Int): FetchOutcome {
        return when (val response = http.get(feed.url)) {
            is RssHttpResult.Failure -> FetchOutcome(null, response.reason)
            is RssHttpResult.Success -> {
                if (response.status !in 200..299) {
                    FetchOutcome(null, "HTTP ${response.status}")
                } else {
                    val parsed = RssParser.parse(
                        bytes = response.bytes,
                        contentType = response.contentType,
                        baseUrl = response.finalUrl,
                        fallbackSource = feed.displayTitle
                    )
                    val parsedFeed = parsed.feed
                    if (parsedFeed == null) {
                        FetchOutcome(null, parsed.error ?: "解析できませんでした")
                    } else {
                        FetchOutcome(
                            entry = FeedCacheEntry(
                                feedId = feed.id,
                                feedUrl = feed.url,
                                feedTitle = parsedFeed.title.orEmpty().take(120),
                                fetchedAtMs = clock(),
                                articles = parsedFeed.articles.take(maxArticles)
                            ),
                            error = null
                        )
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------------ 表示用の状態を組み立てる

    private fun rebuildStateLocked() {
        val settings = currentSettings
        val feeds = settings.feeds
        val merged = ArrayList<NewsArticle>()
        val seen = HashSet<String>()
        for (feed in feeds) {
            if (!feed.enabled || !NewsUrl.isValidFeedUrl(feed.url)) continue
            val entry = cache[feed.id] ?: continue
            if (entry.feedUrl != feed.url) continue
            val sourceName = feed.title.trim().ifBlank {
                entry.feedTitle.ifBlank { NewsUrl.hostOf(feed.url) }
            }
            for (article in entry.articles) {
                val key = article.link.trim().lowercase(Locale.US).ifBlank {
                    (article.title.trim() + "|" + article.publishedAtMs).lowercase(Locale.US)
                }
                if (key.isBlank() || !seen.add(key)) continue
                merged.add(article.copy(source = sourceName))
            }
        }
        // 日時のある記事を新しい順に。日時の無い記事は元の順で後ろへ（安定ソート）。
        val sorted = merged.sortedWith(
            compareByDescending<NewsArticle> { it.publishedAtMs > 0L }
                .thenByDescending { it.publishedAtMs }
        )
        val maxCards = settings.maxCards.coerceIn(NewsSettings.MIN_CARDS, NewsSettings.MAX_CARDS)
        val maxTicker = settings.maxTickerItems
            .coerceIn(NewsSettings.MIN_TICKER, NewsSettings.MAX_TICKER)
        val cards = sorted.take(maxCards)
        val tickerSource = if (settings.avoidCardsTickerDuplicates) sorted.drop(cards.size) else sorted
        var ticker = tickerSource.take(maxTicker)
        if (ticker.isEmpty()) ticker = sorted.take(maxTicker)

        val statuses = feeds.map { feed ->
            val entry = cache[feed.id]?.takeIf { it.feedUrl == feed.url }
            FeedStatus(
                feedId = feed.id,
                title = feed.displayTitle,
                articleCount = entry?.articles?.size ?: 0,
                fetchedAtMs = entry?.fetchedAtMs ?: 0L,
                error = if (feed.enabled) errors[feed.id] else null
            )
        }
        val lastUpdated = feeds.filter { it.enabled }
            .mapNotNull { feed ->
                cache[feed.id]?.takeIf { it.feedUrl == feed.url }?.fetchedAtMs
            }
            .maxOrNull() ?: 0L
        val anyError = errors[ERROR_KEY_ALL]
            ?: errors.entries.firstOrNull { (key, value) ->
                key != ERROR_KEY_ALL && value.isNotBlank() && feeds.any { it.id == key && it.enabled }
            }?.value

        _state.value = _state.value.copy(
            cards = cards,
            ticker = ticker,
            allCount = sorted.size,
            statuses = statuses,
            lastError = anyError,
            lastUpdatedMs = lastUpdated,
            lastAttemptMs = lastAttemptMs,
            ready = true
        )
    }

    // ------------------------------------------------------------------ OGP 画像の補完（v2.0.1）

    private val ogAttempted: MutableSet<String> = Collections.synchronizedSet(HashSet<String>())
    private var imageJob: Job? = null

    @Volatile
    private var imageEnrichmentRequested = false

    /**
     * RSS に画像情報がない記事（画面に出ているカード・テロップ）について、
     * 記事ページの OGP 画像を裏で補完する。記事タイトル・本文の表示は待たせない。
     * 失敗した記事は [ogAttempted] に記録し、同じ取得サイクルで繰り返し取りに行かない。
     */
    private fun scheduleImageEnrichment() {
        if (closed) return
        imageEnrichmentRequested = true
        if (imageJob?.isActive == true) return
        imageJob = scope.launch {
            try {
                enrichDisplayedImages()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // 補完の失敗でアプリを止めない。
            }
        }
    }

    private suspend fun enrichDisplayedImages() {
        while (currentCoroutineContext().isActive) {
            imageEnrichmentRequested = false
            val pending: List<String> = synchronized(lock) {
                val state = _state.value
                if (state.cards.isEmpty() && state.ticker.isEmpty()) return
                val targets = HashSet<String>()
                state.cards.forEach { targets.add(it.link) }
                state.ticker.forEach { targets.add(it.link) }
                val out = ArrayList<String>()
                for (feed in currentSettings.feeds) {
                    if (!feed.enabled) continue
                    val entry = cache[feed.id] ?: continue
                    if (entry.feedUrl != feed.url) continue
                    for (article in entry.articles) {
                        if (article.link in targets &&
                            article.imageUrl.isNullOrBlank() &&
                            ogAttempted.add(article.link)
                        ) {
                            out.add(article.link)
                        }
                    }
                }
                out
            }
            if (pending.isEmpty()) {
                // 走っている間に新しい対象が増えていなければ終了。
                if (!imageEnrichmentRequested) break
                continue
            }
            val found = HashMap<String, String>()
            for (chunk in pending.chunked(OG_CONCURRENCY)) {
                coroutineScope {
                    chunk.map { link ->
                        async(Dispatchers.IO) {
                            val image = runCatching { OgImageFetcher.fetchImageUrl(link) }.getOrNull()
                            if (!image.isNullOrBlank()) {
                                synchronized(found) { found[link] = image }
                            }
                        }
                    }.awaitAll()
                }
            }
            if (found.isEmpty()) continue
            synchronized(lock) {
                val newCache = HashMap(cache)
                var changed = false
                for ((feedId, entry) in cache) {
                    var entryChanged = false
                    val updatedArticles = entry.articles.map { article ->
                        val image = found[article.link]
                        if (image != null && article.imageUrl.isNullOrBlank()) {
                            entryChanged = true
                            article.copy(imageUrl = image)
                        } else {
                            article
                        }
                    }
                    if (entryChanged) {
                        newCache[feedId] = entry.copy(articles = updatedArticles)
                        changed = true
                    }
                }
                if (changed) {
                    cache = newCache
                    saveCacheLocked()
                    rebuildStateLocked()
                }
            }
        }
    }

    // ------------------------------------------------------------------ キャッシュ（端末内ファイル）

    private fun ensureCacheLoadedLocked() {
        if (cacheLoaded) return
        cacheLoaded = true
        cache = loadCacheFromDisk()
    }

    private fun loadCacheFromDisk(): MutableMap<String, FeedCacheEntry> {
        val out = HashMap<String, FeedCacheEntry>()
        try {
            if (!cacheFile.isFile) return out
            val raw = cacheFile.readText(Charsets.UTF_8)
            if (raw.isBlank() || raw.length > MAX_CACHE_FILE_CHARS) return out
            val root = JSONObject(raw)
            val feeds = root.optJSONArray("feeds") ?: return out
            for (i in 0 until feeds.length()) {
                if (out.size >= MAX_CACHED_FEEDS) break
                val obj = feeds.optJSONObject(i) ?: continue
                val feedId = obj.optString("feedId", "").trim()
                val feedUrl = obj.optString("feedUrl", "").trim()
                if (feedId.isEmpty() || !NewsUrl.isValidFeedUrl(feedUrl)) continue
                val fetchedAt = obj.optLong("fetchedAtMs", 0L).takeIf { it > 0L } ?: 0L
                val arr = obj.optJSONArray("articles") ?: continue
                val articles = ArrayList<NewsArticle>()
                for (j in 0 until arr.length()) {
                    if (articles.size >= MAX_CACHED_PER_FEED) break
                    val a = arr.optJSONObject(j) ?: continue
                    val title = a.optString("title", "").trim().take(200)
                    val link = a.optString("link", "").trim()
                    if (title.isEmpty() || !NewsUrl.isValidArticleUrl(link)) continue
                    val image = a.optString("imageUrl", "").trim()
                        .takeIf { it.isNotEmpty() && NewsUrl.isValidArticleUrl(it) }
                    val summary = a.optString("summary", "").trim().take(200).ifEmpty { null }
                    val published = a.optLong("publishedAtMs", 0L)
                    val id = a.optString("id", "").trim().ifEmpty { link.hashCode().toString(16) }
                    articles.add(
                        NewsArticle(
                            id = id,
                            title = title,
                            link = link,
                            source = a.optString("source", "").trim().take(80),
                            publishedAtMs = if (published > 0L) published else 0L,
                            imageUrl = image,
                            summary = summary
                        )
                    )
                }
                out[feedId] = FeedCacheEntry(
                    feedId = feedId,
                    feedUrl = feedUrl,
                    feedTitle = obj.optString("feedTitle", "").trim().take(120),
                    fetchedAtMs = fetchedAt,
                    articles = articles
                )
            }
        } catch (_: Throwable) {
            // 壊れたキャッシュは無視して空から始める（アプリは止めない）。
            return HashMap()
        }
        return out
    }

    private fun saveCacheLocked() {
        try {
            val root = JSONObject()
            root.put("version", CACHE_VERSION)
            root.put("savedAtMs", clock())
            val feeds = JSONArray()
            for (entry in cache.values) {
                val obj = JSONObject()
                obj.put("feedId", entry.feedId)
                obj.put("feedUrl", entry.feedUrl)
                obj.put("feedTitle", entry.feedTitle)
                obj.put("fetchedAtMs", entry.fetchedAtMs)
                val articles = JSONArray()
                for (a in entry.articles.take(MAX_CACHED_PER_FEED)) {
                    articles.put(JSONObject().apply {
                        put("id", a.id)
                        put("title", a.title)
                        put("link", a.link)
                        put("source", a.source)
                        put("publishedAtMs", a.publishedAtMs)
                        if (!a.imageUrl.isNullOrBlank()) put("imageUrl", a.imageUrl)
                        if (!a.summary.isNullOrBlank()) put("summary", a.summary)
                    })
                }
                obj.put("articles", articles)
                feeds.put(obj)
            }
            root.put("feeds", feeds)
            val text = root.toString()
            if (text.length > MAX_CACHE_FILE_CHARS) return
            val tmp = File(cacheFile.parentFile, cacheFile.name + ".tmp")
            tmp.writeText(text, Charsets.UTF_8)
            if (!tmp.renameTo(cacheFile)) {
                cacheFile.writeText(text, Charsets.UTF_8)
                runCatching { tmp.delete() }
            }
        } catch (_: Throwable) {
            // 保存の失敗でアプリを止めない（メモリ上のキャッシュは使える）。
        }
    }

    companion object {
        private const val CACHE_FILE_NAME = "news_cache.json"
        private const val CACHE_VERSION = 1
        private const val MAX_CACHED_PER_FEED = 30
        private const val MAX_CACHED_FEEDS = 60
        private const val MAX_CACHE_FILE_CHARS = 600_000
        private const val AUTO_LOOP_INTERVAL_MS = 30_000L
        private const val ERROR_KEY_ALL = "_all"
        /** OGP 画像を同時に取りに行く本数（控えめにして回線・バッテリーへの負担を抑える）。 */
        private const val OG_CONCURRENCY = 4
    }
}
