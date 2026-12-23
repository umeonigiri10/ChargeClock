package com.umeonigiri.chargescreensaver.lyrics

import kotlinx.coroutines.CancellationException
import java.net.HttpURLConnection
import java.util.Locale

/**
 * 提供元ごとに歌詞を取りに行く（v1.6.0）。
 *
 * 通信は [LyricsHttp] 越しに行うので、テストでは本物のサイトへ行かずに
 * 「この検索にはこの曲、この歌詞にはこのTTML」を差し込んで検証できる。
 *
 * v1.6.1: どこで止まったかを残すため、[attempt] が途中経過（[LyricsProviderAttempt.steps]）
 * 付きで返すようにした。[fetch] は従来どおり結果だけを返す。
 *
 * v2.2.9:
 *  - Unison / AMLL / LRC.RED / lrcmux のメタデータ（曲 ID・曲ページ URL・投稿者名・
 *    投稿者プロフィール URL・元提供元名）を [LyricsMetadata] として保持する。
 *  - LRCLIB の 429/503 は `Retry-After` を待って最小限だけ再試行する。
 *  - 提供元1つの想定外例外は [LyricsLookup.Unavailable] に倒し、次の提供元へ回す。
 */
class LyricsProviderClient(
    private val http: LyricsHttp,
    private val beforeRequest: () -> Unit = {},
    /** v2.2.9: レート制限の待機（テストで差し替えられるように）。 */
    private val sleepMs: (Long) -> Unit = { ms -> runCatching { Thread.sleep(ms) } },
    /** v2.2.9: 取得日時（メタデータ用）。 */
    private val nowMs: () -> Long = { System.currentTimeMillis() }
) {

    /** 結果だけが欲しいとき（既存の呼び出し・テスト）。 */
    fun fetch(provider: LyricsProvider, request: LyricsRequest): LyricsLookup =
        attempt(provider, request).lookup

    /**
     * 提供元1つを試し、結果と途中経過の両方を返す（v1.6.1）。
     * 途中経過は設定画面の「歌詞取得の診断」にそのまま出す。
     *
     * v2.2.9: パーサーなどの想定外の実行時例外でもアプリを落とさず、その提供元を
     * Unavailable として次の提供元へ回す（キャンセルはそのまま伝える）。
     */
    fun attempt(provider: LyricsProvider, request: LyricsRequest): LyricsProviderAttempt {
        return try {
            attemptProvider(provider, request)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            LyricsProviderAttempt(
                provider = provider,
                lookup = LyricsLookup.Unavailable,
                status = LyricsTraceStatus.UNAVAILABLE,
                steps = listOf("想定外のエラー: ${e.javaClass.simpleName}")
            )
        }
    }

    private fun attemptProvider(provider: LyricsProvider, request: LyricsRequest): LyricsProviderAttempt {
        if (request.title.isBlank()) {
            return attemptOf(provider, LyricsLookup.NotFound, "曲名が空のため検索なし")
        }
        val steps = ArrayList<String>(3)
        val raw = when (provider) {
            // LOCAL は通信する提供元ではない。LyricsRepository がチェーンの前に処理する。
            LyricsProvider.LOCAL -> LyricsLookup.NotFound
            LyricsProvider.LRC_RED -> fetchLrcRed(request, steps)
            LyricsProvider.AMLL -> fetchAmll(request, steps)
            LyricsProvider.BETTER_LYRICS -> fetchBetterLyrics(request, steps)
            LyricsProvider.UNISON -> fetchUnison(request, steps)
            LyricsProvider.QQ_MUSIC -> fetchQqMusic(request, steps)
            LyricsProvider.NETEASE -> fetchNetease(request, steps)
            LyricsProvider.LRCLIB -> fetchLrclib(request, steps)
            LyricsProvider.KUGOU -> fetchKugou(request, steps)
            LyricsProvider.LRCMUX -> fetchLrcMux(request, steps)
        }
        val lookup = gateByLanguage(raw, request, steps).let { gated ->
            if (gated is LyricsLookup.Found) LyricsLookup.Found(gated.song.stampFetchedAt(nowMs())) else gated
        }
        // v2.2.6: 401/429（APIキー必須・レート制限）で静かにスキップした NotFound は
        //   「正常に検索して歌詞なし」ではないので uncertain を付ける（確認状態は UNKNOWN にする）。
        val uncertain = raw is LyricsLookup.NotFound && steps.any {
            it.contains(UNCERTAIN_API_KEY) || it.contains(UNCERTAIN_RATE_LIMIT)
        }
        return LyricsProviderAttempt(provider, lookup, statusOf(lookup), steps.toList(), uncertain)
    }

    // ---------------------------------------------------------------- LRC.RED

    private fun fetchLrcRed(request: LyricsRequest, steps: MutableList<String>): LyricsLookup {
        val search = get(LyricsApi.lrcRedSearchUrl(request), LyricsApi.LRC_RED_HEADERS)
            ?: return unavailable("検索", steps)
        if (search.status == HttpURLConnection.HTTP_NOT_FOUND) {
            steps += "検索 HTTP 404"
            return LyricsLookup.NotFound
        }
        if (search.status !in 200..299) {
            steps += "検索 HTTP ${search.status}"
            return LyricsLookup.Unavailable
        }

        val candidates = LrcRedResponseParser.parseSearch(search.body)
        steps += "検索 HTTP ${search.status} (候補 ${candidates.size}件)"
        val candidate = LyricsCandidateChooser.choose(
            candidates = candidates,
            title = request.title,
            artist = request.artist,
            durationSec = request.durationSec
        )
        if (candidate == null) {
            steps += noMatch(candidates)
            return LyricsLookup.NotFound
        }
        steps += "採用: ${candidate.id}"

        val ttml = get(LyricsApi.lrcRedTtmlUrl(candidate.id), LyricsApi.LRC_RED_HEADERS)
            ?: return unavailable("歌詞", steps)
        if (ttml.status == HttpURLConnection.HTTP_NOT_FOUND) {
            steps += "歌詞 HTTP 404"
            return LyricsLookup.NotFound
        }
        if (ttml.status !in 200..299) {
            steps += "歌詞 HTTP ${ttml.status}"
            return LyricsLookup.Unavailable
        }

        val lines = TtmlParser.parse(ttml.body)
        val sung = lines.count { !it.isInterlude }
        val words = lines.sumOf { it.words.size }
        if (sung == 0) {
            steps += "TTML HTTP ${ttml.status} (歌詞なし)"
            return LyricsLookup.NotFound
        }
        steps += "TTML HTTP ${ttml.status} (${lines.size}行, 単語${words})"
        return LyricsLookup.Found(
            LyricsSong(
                synced = lines,
                plain = null,
                instrumental = false,
                trackName = candidate.title,
                artistName = candidate.artist,
                durationSec = candidate.durationSec,
                provider = LyricsProvider.LRC_RED,
                // v2.2.9: ISRC を曲 ID として保持（曲固有 URL の公式仕様は未確認なので providerUrl は null）。
                metadata = LyricsMetadata.forProvider(LyricsProvider.LRC_RED, nowMs()).copy(
                    songId = candidate.id.takeIf { it.isNotBlank() }
                )
            )
        )
    }

    // ---------------------------------------------------------------- AMLL（v1.6.4）

    /**
     * AMLL TTML DB（api.amll.dev）で探す。
     *
     * 1. 曲名（＋アーティスト）で検索し、一致する候補を上位 [MAX_TRIES] 件まで並べる。
     * 2. 候補ごとに TTML を取り、行のあるものを最初に見つかった時点で採用。
     *    1位が登録だけで中身が空・別バージョンということがあるため、諦めずに次を試す。
     */
    private fun fetchAmll(request: LyricsRequest, steps: MutableList<String>): LyricsLookup {
        val search = get(LyricsApi.amllSearchUrl(request), LyricsApi.AMLL_HEADERS)
            ?: return unavailable("検索", steps)
        if (search.status == HttpURLConnection.HTTP_NOT_FOUND) {
            steps += "検索 HTTP 404"
            return LyricsLookup.NotFound
        }
        if (search.status !in 200..299) {
            steps += "検索 HTTP ${search.status}"
            return LyricsLookup.Unavailable
        }

        var candidates = AmllResponseParser.parseSearch(search.body, request.title, request.artist)
        steps += "検索 HTTP ${search.status} (候補 ${candidates.size}件)"

        // アーティスト付きで0件なら、アーティスト無しでもう一度探す（表記の違いで落ちることがある）。
        if (candidates.isEmpty() && request.artist.isNotBlank()) {
            val retry = get(
                LyricsApi.amllSearchUrl(request, withArtist = false),
                LyricsApi.AMLL_HEADERS
            )
            if (retry == null) {
                // v2.2.7: 再検索できなかっただけなのに「歌詞なし」と確定させない
                //   （確認状態を UNKNOWN にするため Unavailable を返す）。
                steps += failure("再検索")
                return LyricsLookup.Unavailable
            } else if (retry.status in 200..299) {
                candidates = AmllResponseParser.parseSearch(retry.body, request.title, request.artist)
                steps += "アーティスト無しで再検索 HTTP ${retry.status} (候補 ${candidates.size}件)"
            } else if (retry.status == HttpURLConnection.HTTP_NOT_FOUND) {
                steps += "再検索 HTTP 404"
            } else {
                // v2.2.7: 429（レート制限）・5xx などは正常な「歌詞なし」ではない。
                steps += "再検索 HTTP ${retry.status}"
                return LyricsLookup.Unavailable
            }
        }

        val ranked = LyricsCandidateChooser.rank(
            candidates = candidates,
            title = request.title,
            artist = request.artist,
            durationSec = request.durationSec,
            limit = MAX_TRIES
        )
        if (ranked.isEmpty()) {
            // v2.1.6: アーティスト名が一致しない候補を落としたことが分かるようにする。
            if (request.artist.isNotBlank()) {
                val wrongArtist = candidates.count {
                    !LyricsCandidateChooser.artistMatches(request.artist, it.artist)
                }
                if (wrongArtist > 0) steps += "アーティスト不一致 ${wrongArtist}件を除外"
            }
            steps += noMatch(candidates)
            return LyricsLookup.NotFound
        }

        ranked.forEachIndexed { index, candidate ->
            val number = index + 1
            val ttml = get(LyricsApi.amllLyricUrl(candidate.id), LyricsApi.AMLL_HEADERS)
            if (ttml == null) {
                steps += failure("歌詞")
                return LyricsLookup.Unavailable
            }
            when {
                ttml.status == HttpURLConnection.HTTP_NOT_FOUND -> {
                    steps += "候補$number: ${candidate.id} → HTTP 404"
                }

                ttml.status !in 200..299 -> {
                    steps += "候補$number: ${candidate.id} → HTTP ${ttml.status}"
                    return LyricsLookup.Unavailable
                }

                else -> {
                    val body = AmllResponseParser.parseLyrics(ttml.body)
                    val lines = TtmlParser.parse(body)
                    val sung = lines.count { !it.isInterlude }
                    if (sung == 0) {
                        steps += "候補$number: ${candidate.id} → TTML ${lines.size}行（歌詞なし）"
                    } else {
                        val words = lines.sumOf { it.words.size }
                        steps += "採用: ${candidate.id} (TTML ${lines.size}行, 単語${words})"
                        return LyricsLookup.Found(
                            LyricsSong(
                                synced = lines,
                                plain = null,
                                instrumental = false,
                                trackName = candidate.title,
                                artistName = candidate.artist,
                                durationSec = candidate.durationSec,
                                provider = LyricsProvider.AMLL,
                                // v2.2.9: 曲 ID と TTML 投稿者（GitHub ユーザー名）を保持する。
                                metadata = LyricsMetadata.forProvider(LyricsProvider.AMLL, nowMs()).copy(
                                    songId = candidate.id,
                                    submitter = candidate.submitter?.takeIf { it.isNotBlank() },
                                    submitterUrl = candidate.submitter
                                        ?.takeIf { it.isNotBlank() }
                                        ?.let { "https://github.com/${encodePathSegment(it)}" }
                                )
                            )
                        )
                    }
                }
            }
        }
        steps += "候補${ranked.size}件すべて歌詞なし"
        return LyricsLookup.NotFound
    }

    // ---------------------------------------------------------------- Better Lyrics（v2.2.5）

    /**
     * Better Lyrics（api.betterlyrics.org）から単語同期の TTML を取る。
     *
     * キャッシュ済みの曲は API キー不要で 200 が返る。
     * キャッシュミス時の 401（APIキー必須）や 429（レート制限）はエラー扱いにせず、
     * 静かに [LyricsLookup.NotFound] として次の提供元へ回す。
     */
    private fun fetchBetterLyrics(request: LyricsRequest, steps: MutableList<String>): LyricsLookup {
        val response = get(LyricsApi.betterLyricsUrl(request), LyricsApi.BETTER_LYRICS_HEADERS)
            ?: return unavailable("取得", steps)
        when (response.status) {
            HttpURLConnection.HTTP_UNAUTHORIZED, 429 -> {
                steps += "HTTP ${response.status}（キャッシュ外はAPIキー必須のためスキップ）"
                return LyricsLookup.NotFound
            }
            HttpURLConnection.HTTP_NOT_FOUND -> {
                steps += "取得 HTTP 404"
                return LyricsLookup.NotFound
            }
            !in 200..299 -> {
                steps += "取得 HTTP ${response.status}"
                return LyricsLookup.Unavailable
            }
        }
        val ttml = BetterLyricsResponseParser.parseTtml(response.body)
        if (ttml == null) {
            steps += "取得 HTTP ${response.status} (TTMLなし)"
            return LyricsLookup.NotFound
        }
        val lines = TtmlParser.parse(ttml)
        val sung = lines.count { !it.isInterlude }
        if (sung == 0) {
            steps += "TTML HTTP ${response.status} (歌詞なし)"
            return LyricsLookup.NotFound
        }
        val words = lines.sumOf { it.words.size }
        steps += "TTML HTTP ${response.status} (${lines.size}行, 単語${words})"
        return LyricsLookup.Found(
            LyricsSong(
                synced = lines,
                plain = null,
                instrumental = false,
                trackName = request.title,
                artistName = request.artist,
                durationSec = request.durationSec,
                provider = LyricsProvider.BETTER_LYRICS
            )
        )
    }

    // ---------------------------------------------------------------- QQ Music（Better Lyrics 経由・v2.2.5）

    /**
     * QQ Music の歌詞（Better Lyrics 経由の QRC）を取る。
     *
     * 応答は `{"lyrics":"<?xml ...><Lyric_1 LyricContent=\"...\"/>"}`。
     * LyricContent 属性から QRC（単語同期）を取り出して [QrcParser] で読む。
     * 401 / 429 は静かにスキップする。
     */
    private fun fetchQqMusic(request: LyricsRequest, steps: MutableList<String>): LyricsLookup {
        val response = get(LyricsApi.qqMusicUrl(request), LyricsApi.BETTER_LYRICS_HEADERS)
            ?: return unavailable("取得", steps)
        when (response.status) {
            HttpURLConnection.HTTP_UNAUTHORIZED, 429 -> {
                steps += "HTTP ${response.status}（キャッシュ外はAPIキー必須のためスキップ）"
                return LyricsLookup.NotFound
            }
            HttpURLConnection.HTTP_NOT_FOUND -> {
                steps += "取得 HTTP 404"
                return LyricsLookup.NotFound
            }
            !in 200..299 -> {
                steps += "取得 HTTP ${response.status}"
                return LyricsLookup.Unavailable
            }
        }
        val raw = BetterLyricsResponseParser.parseLyrics(response.body)
        if (raw == null) {
            steps += "取得 HTTP ${response.status} (歌詞本文なし)"
            return LyricsLookup.NotFound
        }
        val content = BetterLyricsResponseParser.extractQrcContent(raw)
        val lines = when {
            content != null -> QrcParser.parse(content, request.title, request.artist)
            LRC_LINE_HEAD.containsMatchIn(raw.lineSequence().firstOrNull() ?: "") -> LrcParser.parse(raw)
            else -> emptyList()
        }
        val usable = if (lines.any { !it.isInterlude }) lines else emptyList()
        if (usable.isEmpty()) {
            steps += "QRC HTTP ${response.status} (歌詞なし)"
            return LyricsLookup.NotFound
        }
        val words = usable.sumOf { it.words.size }
        steps += "QRC HTTP ${response.status} (${usable.size}行, 単語${words})"
        return LyricsLookup.Found(
            LyricsSong(
                synced = usable,
                plain = null,
                instrumental = false,
                trackName = request.title,
                artistName = request.artist,
                durationSec = request.durationSec,
                provider = LyricsProvider.QQ_MUSIC
            )
        )
    }

    // ---------------------------------------------------------------- KuGou（Better Lyrics 経由・v2.2.5）

    /** KuGou の歌詞（Better Lyrics 経由の LRC）を取る。401 / 429 は静かにスキップする。 */
    private fun fetchKugou(request: LyricsRequest, steps: MutableList<String>): LyricsLookup {
        val response = get(LyricsApi.kugouUrl(request), LyricsApi.BETTER_LYRICS_HEADERS)
            ?: return unavailable("取得", steps)
        when (response.status) {
            HttpURLConnection.HTTP_UNAUTHORIZED, 429 -> {
                steps += "HTTP ${response.status}（キャッシュ外はAPIキー必須のためスキップ）"
                return LyricsLookup.NotFound
            }
            HttpURLConnection.HTTP_NOT_FOUND -> {
                steps += "取得 HTTP 404"
                return LyricsLookup.NotFound
            }
            !in 200..299 -> {
                steps += "取得 HTTP ${response.status}"
                return LyricsLookup.Unavailable
            }
        }
        val raw = BetterLyricsResponseParser.parseLyrics(response.body)
        if (raw == null) {
            steps += "取得 HTTP ${response.status} (歌詞本文なし)"
            return LyricsLookup.NotFound
        }
        val lines = LrcParser.parse(raw)
        if (lines.none { !it.isInterlude }) {
            steps += "LRC HTTP ${response.status} (歌詞なし)"
            return LyricsLookup.NotFound
        }
        steps += "LRC HTTP ${response.status} (${lines.size}行)"
        return LyricsLookup.Found(
            LyricsSong(
                synced = lines,
                plain = null,
                instrumental = false,
                trackName = request.title,
                artistName = request.artist,
                durationSec = request.durationSec,
                provider = LyricsProvider.KUGOU
            )
        )
    }

    // ---------------------------------------------------------------- lrcmux（v2.2.5）

    /**
     * lrcmux（api.lrcmux.dev）から歌詞を取る。
     *
     * 公開 API・キー不要で、Deezer / KuGou（単語同期）・YouTube Music（行同期）をまとめて検索する。
     * 応答は `format=json` の `lines[]`。行同期なら `words` が無いので行単位で表示する。
     */
    private fun fetchLrcMux(request: LyricsRequest, steps: MutableList<String>): LyricsLookup {
        val response = get(LyricsApi.lrcMuxUrl(request), LyricsApi.LRCMUX_HEADERS)
            ?: return unavailable("取得", steps)
        when {
            response.status == 404 -> {
                steps += "取得 HTTP 404"
                return LyricsLookup.NotFound
            }
            response.status == 400 || response.status == 422 -> {
                steps += "取得 HTTP ${response.status} (該当歌詞なし)"
                return LyricsLookup.NotFound
            }
            response.status == 429 -> {
                steps += "取得 HTTP 429（レート制限）→スキップ"
                return LyricsLookup.NotFound
            }
            response.status !in 200..299 -> {
                steps += "取得 HTTP ${response.status}"
                return LyricsLookup.Unavailable
            }
        }
        val song = LrcMuxResponseParser.parse(
            body = response.body,
            fallbackTitle = request.title,
            fallbackArtist = request.artist,
            fallbackDurationSec = request.durationSec
        )?.let { parsed ->
            // v2.2.9: 取得日時をメタデータに残す（meta.source はパーサー側で保持済み）。
            parsed.copy(metadata = parsed.metadata.copy(fetchedAtMs = nowMs()))
        }
        if (song == null) {
            steps += "JSON HTTP ${response.status} (歌詞なし)"
            return LyricsLookup.NotFound
        }
        val words = song.synced.sumOf { it.words.size }
        steps += "JSON HTTP ${response.status} (${song.synced.size}行, 単語${words})"
        return LyricsLookup.Found(song)
    }

    // ---------------------------------------------------------------- Unison（試験追加）

    /**
     * Unison（unison.betterlyrics.org）で探す。コミュニティ提供の単語同期（TTML）が売りで、
     * 曲数はまだ少ない。
     *
     * 検索結果に歌詞本文が入っていることが多く、そのときは追加の通信なしで採用する。
     * 本文が無い候補は `/lyrics/{id}` を取りに行く。AMLL と同じく上位 [MAX_TRIES] 件まで試す。
     */
    private fun fetchUnison(request: LyricsRequest, steps: MutableList<String>): LyricsLookup {
        val search = get(LyricsApi.unisonSearchUrl(request), LyricsApi.UNISON_HEADERS)
            ?: return unavailable("検索", steps)
        if (search.status == HttpURLConnection.HTTP_NOT_FOUND) {
            steps += "検索 HTTP 404"
            return LyricsLookup.NotFound
        }
        if (search.status !in 200..299) {
            steps += "検索 HTTP ${search.status}"
            return LyricsLookup.Unavailable
        }

        val entries = UnisonResponseParser.parseSearch(search.body)
        steps += "検索 HTTP ${search.status} (候補 ${entries.size}件)"
        val candidates = entries.map { entry ->
            LyricsCandidate(id = entry.id, title = entry.title, artist = entry.artist, durationSec = 0)
        }
        val ranked = LyricsCandidateChooser.rank(
            candidates = candidates,
            title = request.title,
            artist = request.artist,
            durationSec = request.durationSec,
            limit = MAX_TRIES
        )
        if (ranked.isEmpty()) {
            steps += noMatch(candidates)
            return LyricsLookup.NotFound
        }

        val byId = entries.associateBy { it.id }
        var plainOnly: LyricsSong? = null
        ranked.forEachIndexed { index, candidate ->
            val number = index + 1
            val entry = byId[candidate.id]
            var lyrics = entry?.lyrics
            var format = entry?.format.orEmpty()
            // v2.2.9: 帰属表示（期限 2027-02-07）に使う曲ページ ID・投稿者名・投稿者キー。
            var videoId = entry?.videoId
            var submitterName = entry?.submitterName
            var submitterKeyId = entry?.submitterKeyId
            if (lyrics == null) {
                val response = get(LyricsApi.unisonLyricUrl(candidate.id), LyricsApi.UNISON_HEADERS)
                if (response == null) {
                    steps += failure("歌詞")
                    return LyricsLookup.Unavailable
                }
                when {
                    response.status == HttpURLConnection.HTTP_NOT_FOUND -> {
                        steps += "候補$number: ${candidate.id} → HTTP 404"
                        return@forEachIndexed
                    }

                    response.status !in 200..299 -> {
                        steps += "候補$number: ${candidate.id} → HTTP ${response.status}"
                        return LyricsLookup.Unavailable
                    }

                    else -> {
                        val parsed = UnisonResponseParser.parseLyricsDetail(response.body)
                        if (parsed == null) {
                            steps += "候補$number: ${candidate.id} → 歌詞なし"
                            return@forEachIndexed
                        }
                        lyrics = parsed.lyrics
                        format = parsed.format
                        videoId = parsed.videoId ?: videoId
                        submitterName = parsed.submitterName ?: submitterName
                        submitterKeyId = parsed.submitterKeyId ?: submitterKeyId
                    }
                }
            }
            val body = lyrics
            val song = unisonSongOf(
                candidate = candidate,
                lyrics = body,
                format = format,
                videoId = videoId,
                submitterName = submitterName,
                submitterKeyId = submitterKeyId
            )
            if (song == null) {
                steps += "候補$number: ${candidate.id} → 歌詞なし ($format)"
            } else if (song.hasSynced) {
                val words = song.synced.sumOf { it.words.size }
                steps += "採用: ${candidate.id} ($format ${song.synced.size}行, 単語$words)"
                return LyricsLookup.Found(song)
            } else {
                steps += "候補$number: ${candidate.id} → プレーン歌詞のみ"
                if (plainOnly == null) plainOnly = song
            }
        }

        plainOnly?.let { return LyricsLookup.Found(it) }
        steps += "候補${ranked.size}件すべて歌詞なし"
        return LyricsLookup.NotFound
    }

    /** Unison の歌詞本文を形式に合わせて読む（TTML か LRC。それ以外はプレーンとして扱う）。 */
    private fun unisonSongOf(
        candidate: LyricsCandidate,
        lyrics: String,
        format: String,
        videoId: String? = null,
        submitterName: String? = null,
        submitterKeyId: String? = null
    ): LyricsSong? {
        val lower = format.lowercase(Locale.ROOT)
        val trimmed = lyrics.trimStart()
        val isTtml = lower == "ttml" || trimmed.startsWith("<tt")
        val isLrc = !isTtml && (lower == "lrc" || LRC_LINE_HEAD.containsMatchIn(trimmed.lineSequence().firstOrNull() ?: ""))
        val synced = when {
            isTtml -> TtmlParser.parse(lyrics)
            isLrc -> LrcParser.parse(lyrics)
            else -> emptyList()
        }
        // v2.2.9: 規約の帰属表示に使う URL は、取れた値からだけ作る（取れなければ null のまま）。
        val metadata = LyricsMetadata.forProvider(LyricsProvider.UNISON, nowMs()).copy(
            songId = videoId?.takeIf { it.isNotBlank() } ?: candidate.id,
            providerUrl = videoId?.takeIf { it.isNotBlank() }?.let {
                "https://unison.betterlyrics.org/song/${encodePathSegment(it)}"
            },
            submitter = submitterName?.takeIf { it.isNotBlank() },
            submitterUrl = submitterKeyId?.takeIf { it.isNotBlank() }?.let {
                "https://unison.betterlyrics.org/curator/${encodePathSegment(it)}"
            }
        )
        if (isTtml || isLrc) {
            if (synced.none { !it.isInterlude }) return null
            return LyricsSong(
                synced = synced,
                plain = null,
                instrumental = false,
                trackName = candidate.title,
                artistName = candidate.artist,
                durationSec = candidate.durationSec,
                provider = LyricsProvider.UNISON,
                metadata = metadata
            )
        }
        return LyricsSong(
            synced = emptyList(),
            plain = lyrics,
            instrumental = false,
            trackName = candidate.title,
            artistName = candidate.artist,
            durationSec = candidate.durationSec,
            provider = LyricsProvider.UNISON,
            metadata = metadata
        )
    }

    /** URL の経路1つぶんを安全にエンコードする（ID に記号が混ざっても壊れない）。 */
    private fun encodePathSegment(value: String): String =
        java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    // ---------------------------------------------------------------- NetEase

    /**
     * NetEase で探す（v1.6.0。v1.6.4: 候補を上位最大 [MAX_TRIES] 件まで順に試す）。
     *
     * 検索の1位が `uncollected`（歌詞未収録）や空の歌詞のことがあるため、1件で諦めない。
     * 単語同期（YRC）→ 行同期（LRC）の順に有効なものを採用し、どれも同期歌詞を持たないなら
     * 途中で見つかったプレーン歌詞を返す。
     */
    private fun fetchNetease(request: LyricsRequest, steps: MutableList<String>): LyricsLookup {
        val search = get(LyricsApi.neteaseSearchUrl(request), LyricsApi.NETEASE_HEADERS)
            ?: return unavailable("検索", steps)
        if (search.status == HttpURLConnection.HTTP_NOT_FOUND) {
            steps += "検索 HTTP 404"
            return LyricsLookup.NotFound
        }
        if (search.status !in 200..299) {
            steps += "検索 HTTP ${search.status}"
            return LyricsLookup.Unavailable
        }

        val candidates = NeteaseResponseParser.parseSearch(search.body)
        steps += "検索 HTTP ${search.status} (候補 ${candidates.size}件)"
        val ranked = LyricsCandidateChooser.rank(
            candidates = candidates,
            title = request.title,
            artist = request.artist,
            durationSec = request.durationSec,
            limit = MAX_TRIES
        )
        if (ranked.isEmpty()) {
            steps += noMatch(candidates)
            return LyricsLookup.NotFound
        }

        var plainFallback: LyricsSong? = null
        var instrumentalFallback: LyricsSong? = null
        ranked.forEachIndexed { index, candidate ->
            val number = index + 1
            val lyric = get(LyricsApi.neteaseLyricUrl(candidate.id), LyricsApi.NETEASE_HEADERS)
            if (lyric == null) {
                steps += failure("歌詞")
                return LyricsLookup.Unavailable
            }
            when {
                lyric.status == HttpURLConnection.HTTP_NOT_FOUND -> {
                    steps += "候補$number: ${candidate.id} → HTTP 404"
                }

                lyric.status !in 200..299 -> {
                    steps += "候補$number: ${candidate.id} → HTTP ${lyric.status}"
                    return LyricsLookup.Unavailable
                }

                else -> {
                    val parsedSong = NeteaseResponseParser.parseLyric(
                        body = lyric.body,
                        trackName = candidate.title,
                        artistName = candidate.artist,
                        durationSec = candidate.durationSec
                    )
                    // v2.2.9: 曲 ID と取得日時をメタデータに残す。
                    val song = parsedSong?.copy(
                        metadata = parsedSong.metadata.copy(
                            songId = candidate.id.takeIf { it.isNotBlank() },
                            fetchedAtMs = parsedSong.metadata.fetchedAtMs ?: nowMs()
                        )
                    )
                    when {
                        song == null -> steps += "候補$number: ${candidate.id} → 歌詞なし"
                        song.instrumental -> {
                            steps += "候補$number: ${candidate.id} → uncollected/nolyric"
                            if (instrumentalFallback == null) instrumentalFallback = song
                        }

                        song.synced.any { it.hasWordTiming } -> {
                            steps += "採用: ${candidate.id} (YRC ${song.synced.size}行, 単語あり)"
                            return LyricsLookup.Found(song)
                        }

                        song.synced.isNotEmpty() -> {
                            steps += "採用: ${candidate.id} (LRC ${song.synced.size}行)"
                            return LyricsLookup.Found(song)
                        }

                        else -> {
                            steps += "候補$number: ${candidate.id} → プレーン歌詞のみ"
                            if (plainFallback == null) plainFallback = song
                        }
                    }
                }
            }
        }

        plainFallback?.let { return LyricsLookup.Found(it) }
        instrumentalFallback?.let { return LyricsLookup.Found(it) }
        steps += "候補${ranked.size}件すべて歌詞なし"
        return LyricsLookup.NotFound
    }

    // ---------------------------------------------------------------- LRCLIB

    /**
     * v1.6.5: 邦楽のときにローマ字（または英訳）だけの歌詞を弾く。
     *
     * 曲名に日本語を含む邦楽（[LyricsLanguageFilter.SongLocale.JAPANESE_TITLE]）で、
     * インスト曲ではないのに本文へかなを含まない歌詞は不採用にし、次の提供元へ回す。
     * LRCLIB は [fetchLrclib] の中で先に処理しているため、ここでは
     * LRC.RED・AMLL・NetEase の取りこぼしを防ぐ最後の関門になる。
     */
    private fun gateByLanguage(
        lookup: LyricsLookup,
        request: LyricsRequest,
        steps: MutableList<String>
    ): LyricsLookup {
        val song = (lookup as? LyricsLookup.Found)?.song ?: return lookup
        val locale = LyricsLanguageFilter.localeOf(request.title, request.artist)
        if (!LyricsLanguageFilter.rejects(song, locale)) return lookup
        steps += "${LyricsLanguageFilter.rejectionReason(song)}のため不採用（邦楽）"
        return LyricsLookup.NotFound
    }

    /**
     * LRCLIB で探す。
     *
     * v1.6.5: 邦楽なのに `/api/get` がローマ字（英訳）だけの歌詞を返したときは、
     * そこで確定せず `/api/search` へ回し、候補から日本語の歌詞を選ぶ。
     * 曲名は英語でもアーティスト名が日本語の曲（メジャーな J-POP の英題曲など）は、
     * 全拒否はせず「日本語の候補があればそちら、無ければ `/api/get` の結果」にする。
     */
    private fun fetchLrclib(request: LyricsRequest, steps: MutableList<String>): LyricsLookup {
        val locale = LyricsLanguageFilter.localeOf(request.title, request.artist)

        // 1) 曲名・アーティスト・長さが一致する1曲を引く
        var direct: LyricsLookup? = null
        if (request.durationSec > 0) {
            val response = lrclibGet(LrclibUrls.getUrl(request), "取得", steps)
                ?: return unavailable("取得", steps)
            val status = response.status
            if (status == HttpURLConnection.HTTP_OK) {
                val song = LrclibResponseParser.parseTrack(response.body)
                when {
                    song == null -> steps += "取得 HTTP 200 (読めません)"
                    LyricsLanguageFilter.rejects(song, locale) -> {
                        // 邦楽なのに日本語の歌詞が無い（ローマ字・英訳だけ）。検索で日本語の候補を探す。
                        val body = if (song.hasSynced) {
                            "同期 ${song.synced.size}行"
                        } else {
                            "プレーン歌詞"
                        }
                        val reason = LyricsLanguageFilter.rejectionReason(song)
                        steps += "取得 HTTP 200 ($body・${reason}のため不採用)"
                    }

                    song.hasSynced && LyricsLanguageFilter.wantsJapaneseAlternative(song, locale) -> {
                        // 曲名は英語でもアーティスト名が日本語の曲。日本語の候補があればそちらを使う。
                        val reason = LyricsLanguageFilter.rejectionReason(song)
                        steps += "取得 HTTP 200 (同期 ${song.synced.size}行・${reason}のため検索へ)"
                        direct = LyricsLookup.Found(song)
                    }

                    song.hasSynced -> {
                        steps += "取得 HTTP 200 (同期 ${song.synced.size}行)"
                        return LyricsLookup.Found(song)
                    }

                    else -> {
                        steps += "取得 HTTP 200 (同期なし)"
                        // 同期歌詞があればそのまま使う。無ければ検索で別バージョンを探す。
                        direct = LyricsLookup.Found(song)
                    }
                }
            } else if (status == HttpURLConnection.HTTP_NOT_FOUND) {
                steps += "取得 HTTP 404"
            } else {
                steps += "取得 HTTP $status"
                return LyricsLookup.Unavailable
            }
        } else {
            steps += "取得 なし（曲の長さ不明）"
        }

        // 2) 見つからない・同期歌詞が無い・ローマ字だけのときは、検索で近いものを探す
        //    （表記ゆれ・長さ違い・別アップロードで同期歌詞があることが多い）
        val searchResponse = lrclibGet(LrclibUrls.searchUrl(request), "検索", steps)
            ?: run {
                steps += failure("検索")
                return direct ?: LyricsLookup.Unavailable
            }
        val searchStatus = searchResponse.status
        if (searchStatus != HttpURLConnection.HTTP_OK) {
            steps += when (searchStatus) {
                HttpURLConnection.HTTP_NOT_FOUND -> "検索 HTTP 404"
                else -> "検索 HTTP $searchStatus"
            }
            return when {
                direct != null -> direct
                searchStatus == HttpURLConnection.HTTP_NOT_FOUND -> LyricsLookup.NotFound
                else -> LyricsLookup.Unavailable
            }
        }
        val candidates = LrclibResponseParser.parseSongs(searchResponse.body)
        // v2.1.6: アーティスト名が一致しない候補は別の曲として除外する。
        val artistMatched = if (request.artist.isNotBlank()) {
            candidates.filter { LyricsCandidateChooser.artistMatches(request.artist, it.artistName) }
        } else {
            candidates
        }
        val droppedByArtist = candidates.size - artistMatched.size
        // v1.6.5: 邦楽の候補からローマ字（英訳）だけのものを外してから選ぶ。
        val filtered = LyricsLanguageFilter.filterCandidates(artistMatched, locale)
        steps += "検索 HTTP 200 (候補 ${candidates.size}件)"
        if (droppedByArtist > 0) {
            steps += "アーティスト不一致 ${droppedByArtist}件を除外"
        }
        filtered.reason?.let { reason ->
            steps += "$reason ${filtered.dropped}件を除外"
        }
        val found = LrclibResponseParser.choose(filtered.songs, request.durationSec * 1000L)
        if (found == null) {
            steps += if (filtered.dropped > 0) {
                "一致候補なし（日本語の歌詞なし）"
            } else {
                "一致候補なし"
            }
        } else if (found.hasSynced) {
            steps += "検索で採用 (同期 ${found.synced.size}行)"
        }
        return LyricsLookupChooser.choose(
            direct = (direct as? LyricsLookup.Found)?.song,
            searched = found
        )
    }

    // ---------------------------------------------------------------- helpers

    /**
     * v2.2.9: LRCLIB の GET。429/503 のときは `Retry-After` を守って1回だけ再試行する
     * （待ち時間が [RetryAfter.MAX_WAIT_MS] を超えるときは待たずにそのまま返す）。
     */
    private fun lrclibGet(url: String, label: String, steps: MutableList<String>): LyricsHttpResponse? {
        val first = get(url, LyricsApi.LRCLIB_HEADERS)
        if (first == null || (first.status != 429 && first.status != 503)) return first
        val parsed = RetryAfter.parseMs(first.header("Retry-After"), nowMs())
        val waitMs = parsed ?: RetryAfter.DEFAULT_WAIT_MS
        if (waitMs > RetryAfter.MAX_WAIT_MS) {
            steps += "$label HTTP ${first.status}（Retry-After ${waitMs}ms は長いため再試行しない）"
            return first
        }
        steps += "$label HTTP ${first.status}（Retry-After ${waitMs}ms 待って再試行）"
        if (waitMs > 0L) sleepMs(waitMs)
        return get(url, LyricsApi.LRCLIB_HEADERS)
    }

    private fun attemptOf(
        provider: LyricsProvider,
        lookup: LyricsLookup,
        step: String
    ): LyricsProviderAttempt =
        LyricsProviderAttempt(provider, lookup, statusOf(lookup), listOf(step))

    private fun statusOf(lookup: LyricsLookup): LyricsTraceStatus = when (lookup) {
        is LyricsLookup.Found ->
            if (lookup.song.hasSynced) LyricsTraceStatus.ADOPTED else LyricsTraceStatus.UNSYNCED

        LyricsLookup.NotFound -> LyricsTraceStatus.NOT_FOUND
        LyricsLookup.Unavailable -> LyricsTraceStatus.UNAVAILABLE
    }

    /** v2.2.9: メタデータに取得日時が無ければ付ける。 */
    private fun LyricsSong.stampFetchedAt(now: Long): LyricsSong =
        if (metadata.fetchedAtMs != null) this else copy(metadata = metadata.copy(fetchedAtMs = now))

    /** 通信エラーの1行（例外名があれば添える）。 */
    private fun failure(prefix: String): String {
        val name = http.lastFailure()
        return if (name.isNullOrBlank()) "$prefix 通信エラー" else "$prefix 通信エラー: $name"
    }

    private fun unavailable(prefix: String, steps: MutableList<String>): LyricsLookup {
        steps += failure(prefix)
        return LyricsLookup.Unavailable
    }

    /** 候補はあったが条件に合わなかったときの1行（先頭の曲名を添える）。 */
    private fun noMatch(candidates: List<LyricsCandidate>): String {
        val first = candidates.firstOrNull()?.title
        return if (first.isNullOrBlank()) "一致候補なし (候補0件)" else "一致候補なし (先頭: $first)"
    }

    private companion object {
        /** 1回の検索で歌詞を取りに行く候補の最大数（v1.6.4）。 */
        const val MAX_TRIES = LyricsCandidateChooser.MAX_CANDIDATE_TRIES

        /** LRC の行頭（`[分:秒`）の目印。Unison で format が無いときの判別用。 */
        val LRC_LINE_HEAD = Regex("""^\[\d{1,3}:\d{1,2}""")

        /** v2.2.6: 正常な「歌詞なし」と区別するステップ（APIキー必須でスキップ）。 */
        const val UNCERTAIN_API_KEY = "APIキー必須"

        /** v2.2.6: 正常な「歌詞なし」と区別するステップ（レート制限でスキップ）。 */
        const val UNCERTAIN_RATE_LIMIT = "レート制限"
    }

    private fun get(url: String, headers: Map<String, String>): LyricsHttpResponse? {
        beforeRequest()
        return http.get(url, headers)
    }
}

