package com.umeonigiri.chargescreensaver.lyrics

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withContext
import java.io.File
import java.util.LinkedHashMap

/**
 * `/api/get` の結果と `/api/search` の結果から、画面に使う1曲を選ぶ。
 * 同期歌詞があるものを最優先し、無ければプレーン歌詞、それも無ければインスト曲の情報を残す。
 */
object LyricsLookupChooser {
    fun choose(direct: LyricsSong?, searched: LyricsSong?): LyricsLookup {
        listOf(searched, direct).firstOrNull { it?.hasSynced == true }?.let {
            return LyricsLookup.Found(it)
        }
        listOf(direct, searched).firstOrNull { !it?.plain.isNullOrBlank() }?.let {
            return LyricsLookup.Found(it)
        }
        return (direct ?: searched)?.let { LyricsLookup.Found(it) } ?: LyricsLookup.NotFound
    }
}

/**
 * 再生中の曲の歌詞を、設定された優先順位で提供元から取り、メモリとディスクに保存する。
 *
 * - 新しい HTTP ライブラリは足さず、標準の [java.net.HttpURLConnection] だけで通信する。
 * - 同じ曲の連続リクエストは、メモリ → ディスク → 実行中の通信の順で使い回す。
 * - 「見つからなかった」も短期間覚えておき、未登録曲を連打しないようにする。
 * - オフラインなど曲の有無が分からない失敗は保存せず、次に再生したときに取り直す。
 * - v1.6.0: 提供元を優先順位どおりに試す。v2.2.10 からは6提供元（LRC.RED / AMLL / Better Lyrics / Unison / LRCLIB / lrcmux）。
 */
class LyricsRepository(
    context: Context,
    http: LyricsHttp = UrlConnectionLyricsHttp(),
    private val client: LyricsProviderClient = LyricsProviderClient(http)
) {

    private val appContext = context.applicationContext

    /** ユーザーが取り込んだ歌詞ファイル（v1.8.6）。通信・キャッシュより先に参照する。 */
    private val importedStore = ImportedLyricsStore.inAppFiles(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val cacheDir = File(appContext.cacheDir, "lyrics")

    /** v2.2.6: 曲・提供元ごとの「歌詞が存在するか」の確認結果キャッシュ。 */
    private val availabilityStore = LyricProviderAvailabilityStore(cacheDir)

    /** 直近の曲をメモリに持っておく（曲送りで戻ったときに即表示する）。 */
    private val memory = object : LinkedHashMap<String, LyricsCacheEntry>(MEMORY_CAPACITY, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, LyricsCacheEntry>?): Boolean =
            size > MEMORY_CAPACITY
    }

    /** 同じ曲を同時に2回取りに行かないための、実行中の通信。 */
    private val inFlight = HashMap<String, Deferred<LyricsLookup>>()

    /**
     * メモリ・ディスクにあって、まだ新しい結果だけを返す。
     *
     * v1.6.5: 邦楽なのにローマ字（英訳）だけの歌詞がキャッシュに残っている場合は、
     * ヒット扱いにせず取り直す（キャッシュの版を上げずに、ローマ字だった曲だけを更新できる）。
     *
     * v1.9.12: ディスクの読み込みは [Dispatchers.IO] で行う（呼び出し元がメインスレッドでも
     * UI を止めない）。メインスレッドから呼ぶときはこの suspend 版を使う。
     */
    suspend fun cached(request: LyricsRequest): LyricsLookup? = withContext(Dispatchers.IO) {
        // v2.2.6: 「自分のファイル」の手動選択はローカル歌詞から直接引く（歌詞キャッシュは使わない）。
        if (request.manualProvider == LyricsProvider.LOCAL) return@withContext null
        // 自動モードでは取り込み済みのローカル歌詞を最優先にする（v2.2.6: lookup と同じ順序）。
        // 外部提供元を手動選択したときはローカル歌詞を迂回する。
        if (request.manualProvider == null) {
            importedLookup(request)?.let { return@withContext it }
        }
        cachedBlocking(request)
    }

    /** [cached] の本体（ディスクを読むので、IO スレッドから呼ぶこと）。 */
    private fun cachedBlocking(request: LyricsRequest): LyricsLookup? {
        val now = System.currentTimeMillis()
        synchronized(memory) {
            val entry = memory[request.cacheKey]
            if (entry != null && LyricsCacheCodec.isFresh(entry, now)) {
                if (!rejectsCached(entry.lookup, request)) {
                    return entry.lookup
                }
                // 古い規則で保存された撮れた歌詞。捨てて取り直す。
                memory.remove(request.cacheKey)
            }
        }
        val entry = readDisk(request.cacheKey) ?: return null
        if (!LyricsCacheCodec.isFresh(entry, now)) return null
        if (rejectsCached(entry.lookup, request)) return null
        synchronized(memory) { memory[request.cacheKey] = entry }
        return entry.lookup
    }

    /**
     * 保存済みの歌詞を、今の規則で取り直すべきか。
     * v2.1.6: 曲名・アーティストの厳格な一致判定を入れたので、
     * 別アーティストの歌詞がキャッシュに残っていれば捨てて取り直す。
     */
    private fun rejectsCached(lookup: LyricsLookup, request: LyricsRequest): Boolean {
        if (LyricsLanguageFilter.rejects(lookup, request.title, request.artist)) return true
        val song = (lookup as? LyricsLookup.Found)?.song ?: return false
        if (song.provider == LyricsProvider.LOCAL) return false
        return LyricsCandidateChooser.isDifferentArtist(request.artist, song.artistName)
    }

    /**
     * 歌詞を引く。キャッシュが無ければ通信する。
     * 呼び出し側のコルーチンからは中断可能（[withContext] で IO に移る）。
     *
     * v1.6.1: キャッシュから返したときも含めて、1回ぶんの記録を [LyricsDiagnostics] に残す。
     * v1.9.12: 取得済みファイルの読み出しとキャッシュの参照も IO で行う（v1.9.11 までは
     * 呼び出し元のスレッドで動いていたため、画面から呼ぶとメインスレッドでディスクを読んでいた）。
     */
    suspend fun lookup(request: LyricsRequest): LyricsLookup = withContext(Dispatchers.IO) {
        try {
            lookupOnIo(request)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            // v2.2.9: 想定外の実行時例外でもアプリを落とさず、曲の有無が分からない状態として扱う
            //   （保存はしないので、次の再生で取り直す）。
            LyricsLookup.Unavailable
        }
    }

    private suspend fun lookupOnIo(request: LyricsRequest): LyricsLookup {
        // v2.2.6: 「自分のファイル」を手動選択したときは、ローカル歌詞だけを使う。
        if (request.manualProvider == LyricsProvider.LOCAL) {
            val hit = importedLookup(request) ?: LyricsLookup.NotFound
            LyricsDiagnostics.record(cacheEntryOf(request, hit))
            return hit
        }
        // v2.2.6: 自動モードは従来どおり取り込み済みのローカル歌詞を最優先にする。
        // 外部提供元を手動選択したときはローカル歌詞を迂回し、選んだ提供元だけで取りに行く。
        if (request.manualProvider == null) {
            importedLookup(request)?.let { hit ->
                LyricsDiagnostics.record(cacheEntryOf(request, hit))
                return hit
            }
        }
        cachedBlocking(request)?.let { hit ->
            LyricsDiagnostics.record(cacheEntryOf(request, hit))
            return hit
        }
        // v2.3.0: 期限切れの Unison キャッシュに ETag があれば、取得時に If-None-Match で再検証する。
        val staleUnison = staleUnisonSong(request)
        val deferred = synchronized(inFlight) {
            inFlight[request.cacheKey] ?: scope.async { fetchAndStore(request, staleUnison) }.also {
                inFlight[request.cacheKey] = it
            }
        }
        return try {
            deferred.await()
        } finally {
            synchronized(inFlight) {
                if (inFlight[request.cacheKey] === deferred) inFlight.remove(request.cacheKey)
            }
        }
    }

    /**
     * v2.2.6: 提供元ごとの確認状態を、保存済みのキャッシュとローカル歌詞の有無から初期化する。
     * 確認結果が無い提供元は [LyricProviderAvailability.CHECKING] を返す。
     * ローカルの確認はファイル読み取りを伴うので IO スレッドで行う。
     */
    suspend fun initialProviderAvailability(
        autoRequest: LyricsRequest,
        providers: List<LyricsProvider>
    ): Map<LyricsProvider, LyricProviderAvailability> = withContext(Dispatchers.IO) {
        val out = HashMap<LyricsProvider, LyricProviderAvailability>(providers.size)
        val hasLocal = if (providers.contains(LyricsProvider.LOCAL)) importedLookup(autoRequest) != null else false
        for (provider in providers) {
            out[provider] = when (provider) {
                LyricsProvider.LOCAL -> if (hasLocal) {
                    LyricProviderAvailability.AVAILABLE
                } else {
                    LyricProviderAvailability.NOT_FOUND
                }
                else -> availabilityStore.get(autoRequest.key, provider) ?: LyricProviderAvailability.CHECKING
            }
        }
        return@withContext out
    }

    /**
     * v2.2.6: 1つの提供元について、現在の曲の歌詞が存在するかを確認する。
     *
     * - 曲・提供元ごとの確認結果キャッシュがあればそれを返す（通信しない）。
     * - 既存の歌詞キャッシュ（同じ提供元単体で引いた結果・自動取得で採用された結果）も再利用する。
     * - 実際に探すときは [LyricsProviderClient.attempt]（既存のパーサーと言語フィルター）を通す。
     *   同期歌詞が得られたときだけ AVAILABLE、正常に探して無ければ NOT_FOUND、
     *   通信エラー・タイムアウト・APIキー必須/レート制限などは UNKNOWN とする。
     * - UNKNOWN は保存しない（次に確認したときに取り直す）。
     */
    suspend fun checkProviderAvailability(
        provider: LyricsProvider,
        autoRequest: LyricsRequest
    ): LyricProviderAvailability = withContext(Dispatchers.IO) {
        if (provider == LyricsProvider.LOCAL) {
            return@withContext if (importedLookup(autoRequest) != null) {
                LyricProviderAvailability.AVAILABLE
            } else {
                LyricProviderAvailability.NOT_FOUND
            }
        }
        availabilityStore.get(autoRequest.key, provider)?.let { return@withContext it }
        // 同じ曲をこの提供元 1 つで引いた既存の歌詞キャッシュ（手動選択時など）を再利用する。
        // v2.2.7: 再利用するのは「歌詞あり」と確認できた Found の結果だけ。キャッシュされた
        //   NotFound には、Better Lyrics などで 401/429 を静かにスキップした不確定な結果も
        //   混ざっているため、それを NOT_FOUND として 3 日保存してはいけない。
        //   Found でなければ下の実検索で、不確定かどうかまで確かめる。
        val cachedSingle = cachedBlocking(singleProviderRequest(autoRequest, provider))
        if (cachedSingle is LyricsLookup.Found) {
            val state = availabilityOf(cachedSingle)
            availabilityStore.put(autoRequest.key, provider, state)
            return@withContext state
        }
        // 自動取得のキャッシュがこの提供元の同期歌詞なら、それを再利用する。
        val autoCached = cachedBlocking(autoRequest)
        if (autoCached is LyricsLookup.Found && autoCached.song.hasSynced &&
            autoCached.song.provider == provider
        ) {
            availabilityStore.put(autoRequest.key, provider, LyricProviderAvailability.AVAILABLE)
            return@withContext LyricProviderAvailability.AVAILABLE
        }
        val attempt = client.attempt(provider, autoRequest)
        val state = when {
            attempt.lookup is LyricsLookup.Found && attempt.lookup.song.hasSynced ->
                LyricProviderAvailability.AVAILABLE
            attempt.lookup is LyricsLookup.Found -> LyricProviderAvailability.NOT_FOUND
            attempt.lookup is LyricsLookup.NotFound && attempt.uncertain -> LyricProviderAvailability.UNKNOWN
            attempt.lookup is LyricsLookup.NotFound -> LyricProviderAvailability.NOT_FOUND
            else -> LyricProviderAvailability.UNKNOWN
        }
        if (state != LyricProviderAvailability.UNKNOWN) {
            availabilityStore.put(autoRequest.key, provider, state)
        }
        return@withContext state
    }

    private fun availabilityOf(lookup: LyricsLookup): LyricProviderAvailability = when {
        lookup is LyricsLookup.Found && lookup.song.hasSynced -> LyricProviderAvailability.AVAILABLE
        lookup is LyricsLookup.Found -> LyricProviderAvailability.NOT_FOUND
        lookup is LyricsLookup.NotFound -> LyricProviderAvailability.NOT_FOUND
        else -> LyricProviderAvailability.UNKNOWN
    }

    private fun singleProviderRequest(request: LyricsRequest, provider: LyricsProvider): LyricsRequest =
        request.copy(providers = listOf(provider), manualProvider = provider)

    /**
     * v2.3.0: 期限切れ（TTL 外）の Unison キャッシュが ETag を持っていれば、再検証用に返す。
     * メモリ→ディスクの順で見る。言語フィルター等で捨てる対象のものは使わない。
     */
    private fun staleUnisonSong(request: LyricsRequest): LyricsSong? {
        val entry = synchronized(memory) { memory[request.cacheKey] } ?: readDisk(request.cacheKey) ?: return null
        val song = (entry.lookup as? LyricsLookup.Found)?.song ?: return null
        if (song.provider != LyricsProvider.UNISON) return null
        if (song.metadata.etag.isNullOrBlank()) return null
        if (rejectsCached(entry.lookup, request)) return null
        return song
    }

    private fun fetchAndStore(request: LyricsRequest, cachedUnison: LyricsSong? = null): LyricsLookup {
        val result = fetch(request, cachedUnison)
        if (result == LyricsLookup.Unavailable) return result
        val entry = LyricsCacheEntry(System.currentTimeMillis(), result)
        synchronized(memory) { memory[request.cacheKey] = entry }
        writeDisk(request.cacheKey, entry)
        return result
    }

    /**
     * 取り込み済みの歌詞ファイルがあればそれを返す（v1.8.6）。
     * ユーザーの明示的なファイルなので、どの提供元よりも優先する。
     */
    private fun importedLookup(request: LyricsRequest): LyricsLookup? {
        val found = importedStore.find(request.key) ?: return null
        val (lyric, text) = found
        val lines = importedStore.parse(lyric.format, text)
        if (lines.isEmpty()) return null
        return LyricsLookup.Found(
            LyricsSong(
                synced = lines,
                plain = null,
                instrumental = false,
                trackName = request.title,
                artistName = request.artist,
                durationSec = request.durationSec,
                provider = LyricsProvider.LOCAL
            )
        )
    }

    /** 有効な提供元を優先順位どおりに試す（v1.6.0）。v1.8.6: 取り込み済みファイルを先に見る。 */
    private fun fetch(request: LyricsRequest, cachedUnison: LyricsSong? = null): LyricsLookup {
        return try {
            val (result, entry) = LyricsDiagnosedLookup.resolve(
                request,
                client,
                cachedUnison = cachedUnison
            )
            LyricsDiagnostics.record(entry)
            result
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            // v2.2.9: catch-all。想定外の実行時例外でも時計・音楽カードへ波及させない。
            LyricsLookup.Unavailable
        }
    }

    /** キャッシュから返したときの記録（通信していないので提供元の内訳は無い）。 */
    private fun cacheEntryOf(request: LyricsRequest, lookup: LyricsLookup): LyricsDiagnosticEntry =
        LyricsDiagnosticRun(
            title = request.title,
            artist = request.artist,
            durationSec = request.durationSec,
            providers = request.providers,
            fromCache = true
        ).toEntry(lookup)

    private fun readDisk(key: String): LyricsCacheEntry? =
        runCatching {
            val file = File(cacheDir, LyricsCacheCodec.fileName(key))
            if (!file.isFile) null else LyricsCacheCodec.decode(file.readText(Charsets.UTF_8))
        }.getOrNull()

    private fun writeDisk(key: String, entry: LyricsCacheEntry) {
        runCatching {
            if (!cacheDir.isDirectory && !cacheDir.mkdirs()) return
            val file = File(cacheDir, LyricsCacheCodec.fileName(key))
            file.writeText(LyricsCacheCodec.encode(entry), Charsets.UTF_8)
        }
    }

    companion object {
        private const val MEMORY_CAPACITY = 16
    }
}

/**
 * v2.2.9: 歌詞キャッシュ（`cacheDir/lyrics` の曲ごとの JSON と提供元の確認状態）を管理する。
 *
 * 設定画面の「歌詞キャッシュを削除」から使う。取り込み済みの自分の歌詞ファイル
 * （`filesDir/imported_lyrics`）はここでは消さない。
 */
object LyricsCacheFiles {
    private const val DIR_NAME = "lyrics"

    fun directory(context: Context): File = File(context.applicationContext.cacheDir, DIR_NAME)

    /** キャッシュされているファイルの数（曲ごとの歌詞と提供元の確認状態の JSON）。 */
    fun count(context: Context): Int {
        val files = runCatching { directory(context).listFiles() }.getOrNull() ?: return 0
        return files.count { it.isFile }
    }

    /** キャッシュを削除して、消したファイル数を返す。 */
    fun clear(context: Context): Int {
        val files = runCatching { directory(context).listFiles() }.getOrNull() ?: return 0
        var deleted = 0
        files.forEach { file -> if (file.isFile && runCatching { file.delete() }.getOrDefault(false)) deleted++ }
        return deleted
    }
}
