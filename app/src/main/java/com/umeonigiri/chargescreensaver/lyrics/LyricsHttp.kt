package com.umeonigiri.chargescreensaver.lyrics

import android.util.Log
import com.umeonigiri.chargescreensaver.BuildConfig
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * 歌詞の通信を差し替えられるようにしたもの（v1.6.0）。
 *
 * 提供元が3つに増えたので、テストでは本物のサイトへ行かずに
 * 「このURLにはこう返す」を差し込めるようにしている。
 */
interface LyricsHttp {
    fun get(url: String, headers: Map<String, String> = emptyMap()): LyricsHttpResponse?

    /**
     * 直近の [get] が「通信エラー」で終わったときの理由（v1.6.1）。
     *
     * [get] が null を返したときにだけ意味を持つ（成功・HTTP 404/403 などは null）。
     * 例外の名前（`UnknownHostException` など）を返すので、診断表示にそのまま出せる。
     * 既定は null（テスト用の差し替え実装はそのままでよい）。
     */
    fun lastFailure(): String? = null
}

data class LyricsHttpResponse(
    val status: Int,
    val body: String?,
    /** v2.2.9: 応答ヘッダー（今は `Retry-After` だけを読む。無ければ空）。 */
    val headers: Map<String, String> = emptyMap()
) {
    /** ヘッダーを大文字小文字を区別せずに引く（v2.2.9）。 */
    fun header(name: String): String? =
        headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
}

/**
 * v2.2.9: `Retry-After` ヘッダーの解釈（レート制限 429/503 の待機時間）。
 *
 * 秒数のほか HTTP-date（RFC 1123）も受ける。解釈できなければ null。
 */
object RetryAfter {
    /** ヘッダーが無い・解釈できないときの最小待機。 */
    const val DEFAULT_WAIT_MS = 1_000L

    /** これより長い待機はせず、再試行を諦める（画面の歌詞取得を長く止めない）。 */
    const val MAX_WAIT_MS = 5_000L

    /** ヘッダーの値から待機ミリ秒を返す。解釈できなければ null。 */
    fun parseMs(header: String?, nowMs: Long = System.currentTimeMillis()): Long? {
        val value = header?.trim().orEmpty()
        if (value.isEmpty()) return null
        value.toLongOrNull()?.let { seconds ->
            return if (seconds < 0L) null else seconds * 1000L
        }
        return runCatching {
            val instant = java.time.format.DateTimeFormatter.RFC_1123_DATE_TIME.parse(
                value,
                java.time.Instant::from
            )
            (instant.toEpochMilli() - nowMs).coerceAtLeast(0L)
        }.getOrNull()
    }
}

/**
 * 標準の [HttpURLConnection] だけで通信する実装（新しいライブラリは足さない）。
 *
 * v1.9.12:
 *  - レスポンス本文は [MAX_RESPONSE_BYTES] までしか読まない。`Content-Length` は嘘を
 *    つける（圧縮・chunked・大きなファイル）ので、**実際に読んだバイト数**でも上限を見る。
 *    上限を超えたらその提供元は失敗として扱い、次の提供元へ回す（メモリを食い尽くさない）。
 *  - User-Agent は提供元ごとに使い分ける（[LyricsApi.userAgentForUrl]）。
 *    lrc.red は連絡先入りの User-Agent を求めているが、それ以外の提供元には
 *    メールアドレスを送らない。
 */
class UrlConnectionLyricsHttp(
    private val userAgent: String = LyricsApi.USER_AGENT
) : LyricsHttp {

    /** 同じ曲を続けて送ったときに叩きすぎないための最短間隔。 */
    private var lastRequestAtMs = 0L

    /**
     * 直近の通信エラー名（v1.6.1）。1曲ぶんの取得は同じスレッドで順に行うため、
     * スレッドごとに持てば、別の曲の取得と混ざらない。
     */
    private val lastFailureName = ThreadLocal<String?>()

    override fun lastFailure(): String? = lastFailureName.get()

    override fun get(url: String, headers: Map<String, String>): LyricsHttpResponse? {
        lastFailureName.set(null)
        throttle()
        var connection: HttpURLConnection? = null
        return try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                useCaches = false
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", LyricsApi.userAgentForUrl(url, userAgent))
                setRequestProperty("Accept", "*/*")
                headers.forEach { (key, value) -> setRequestProperty(key, value) }
            }
            connection = conn
            val status = conn.responseCode
            // v2.2.9: レート制限の待機時間を読む（LRCLIB の API terms が Retry-After の遵守を求めている）。
            val retryAfter = runCatching { conn.getHeaderField("Retry-After") }.getOrNull()
            val headers = if (!retryAfter.isNullOrBlank()) mapOf("Retry-After" to retryAfter) else emptyMap()
            val stream = if (status in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.let { input ->
                val bytes = readLimitedBody(input, declaredLength = conn.contentLengthLong)
                if (bytes == null) {
                    // 上限を超えた本文。中身は捨てて、失敗として扱う。
                    lastFailureName.set(BODY_TOO_LARGE)
                    return null
                }
                String(bytes, Charsets.UTF_8)
            }
            LyricsHttpResponse(status, body, headers)
        } catch (e: IOException) {
            Log.d(TAG, "lyrics request failed: ${e.javaClass.simpleName}")
            lastFailureName.set(e.javaClass.simpleName)
            null
        } catch (e: SecurityException) {
            Log.d(TAG, "lyrics request blocked")
            lastFailureName.set("SecurityException")
            null
        } finally {
            runCatching { connection?.disconnect() }
        }
    }

    private fun throttle() {
        val now = System.currentTimeMillis()
        val wait = NETWORK_MIN_INTERVAL_MS - (now - lastRequestAtMs)
        if (wait > 0L) {
            runCatching { Thread.sleep(wait) }
        }
        lastRequestAtMs = System.currentTimeMillis()
    }

    companion object {
        private const val TAG = "ChargeClockLyrics"

        /** 1回の応答で読む本文の上限（2MB）。歌詞の TTML は大きくても数百KB。 */
        const val MAX_RESPONSE_BYTES = 2 * 1024 * 1024

        /** 上限を超えたときに [lastFailure] が返す名前（診断表示に出す）。 */
        const val BODY_TOO_LARGE = "ResponseTooLarge"

        private const val CONNECT_TIMEOUT_MS = 5_000
        private const val READ_TIMEOUT_MS = 5_000
        private const val NETWORK_MIN_INTERVAL_MS = 250L

        /**
         * 本文を [maxBytes] まで読む。上限を超えたら null を返す（それ以上は読まない）。
         *
         * `Content-Length` が上限を超えているときは、読み始める前に諦める。
         * 圧縮されて実際の長さが分からないときは、読んだバイト数で判定する。
         */
        fun readLimitedBody(
            input: InputStream,
            declaredLength: Long = -1L,
            maxBytes: Int = MAX_RESPONSE_BYTES
        ): ByteArray? {
            require(maxBytes > 0)
            if (declaredLength > maxBytes) return null
            val output = ByteArrayOutputStream(minOf(maxBytes, 64 * 1024))
            val buffer = ByteArray(8 * 1024)
            var total = 0
            input.use { stream ->
                while (true) {
                    val count = stream.read(buffer)
                    if (count < 0) break
                    total += count
                    if (total > maxBytes) return null
                    output.write(buffer, 0, count)
                }
            }
            return output.toByteArray()
        }
    }
}

/**
 * 各提供元のURLと、送るヘッダー（v1.6.0）。
 *
 * lrc.red はアプリ名・リポジトリ・連絡先を入れた User-Agent を求めている。
 * バージョンは `BuildConfig.VERSION_NAME` から作るので、版を上げれば自動で変わる。
 *
 * v1.9.15: 連絡先（メールアドレス）を入れるのは、それを利用条件で求めている lrc.red だけにした。
 *  - lrc.red: 「アプリ名・リンク・連絡先メールアドレス」の User-Agent を利用条件で求めている。
 *  - LRCLIB: 利用条件は「アプリ名・版・ホームページ/プロジェクトのリンク **または**
 *    メールアドレス」（2026-12-16 に https://lrclib.net/docs で確認）。リンク
 *    （[PROJECT_URL]）を入れているので条件を満たすため、連絡先は送らない。
 *  - AMLL・NetEase・Unison: 連絡先は求められていないので、アプリ名と版・リポジトリだけ。
 * 送るのは `Accept` などのヘッダーだけで、メールアドレスが URL やクエリに載ることはない。
 */
object LyricsApi {

    /** プロジェクトの URL（User-Agent に載せる）。 */
    const val PROJECT_URL = "https://github.com/umeonigiri10/ChargeClock"

    /**
     * 連絡先メールアドレス（lrc.red の利用条件で User-Agent に必要）。
     *
     * 個人のメールアドレスをソースに書かないため、ビルド時に環境変数
     * `LYRICS_CONTACT_EMAIL` か Gradle プロパティ `lyricsContactEmail` で渡す。
     * 未設定なら空文字になり、User-Agent には URL だけが入る
     * （その場合 lrc.red の利用条件は満たさない。公開配布時は設定が必要）。
     */
    val CONTACT_EMAIL: String = BuildConfig.LYRICS_CONTACT_EMAIL

    /** 連絡先を入れない User-Agent（それ以外の提供元用）。 */
    val USER_AGENT_PLAIN: String =
        "ChargeClock/${BuildConfig.VERSION_NAME} ($PROJECT_URL)"

    /** 連絡先入りの User-Agent（lrc.red 用。連絡先が未設定なら URL だけ）。 */
    val USER_AGENT: String = userAgentWithContact(CONTACT_EMAIL)

    /** 連絡先があれば括弧の中に URL と並べて書く。無ければ URL だけ。 */
    fun userAgentWithContact(contactEmail: String): String {
        val contact = contactEmail.trim()
        return if (contact.isEmpty()) {
            USER_AGENT_PLAIN
        } else {
            "ChargeClock/${BuildConfig.VERSION_NAME} ($PROJECT_URL; $contact)"
        }
    }

    /**
     * [url] の提供元に合わせた User-Agent を返す。
     * [contactAgent] は連絡先入りのもの（呼び出し側が差し替えたときもそれを尊重する）。
     */
    fun userAgentForUrl(url: String, contactAgent: String): String =
        if (hostOf(url) in CONTACT_HOSTS) contactAgent else USER_AGENT_PLAIN

    /** 連絡先入りの User-Agent を利用条件で求める提供元（lrc.red のみ）。 */
    private val CONTACT_HOSTS = setOf("lrc.red")

    private fun hostOf(url: String): String =
        runCatching { URL(url).host.lowercase() }.getOrDefault("")

    /** lrc.red の検索。 */
    fun lrcRedSearchUrl(request: LyricsRequest): String =
        "https://lrc.red/search.json?q=" + encode(query(request))

    /** lrc.red の歌詞（TTML）。 */
    fun lrcRedTtmlUrl(isrc: String): String = "https://lrc.red/s/$isrc.ttml"

    /**
     * AMLL TTML DB（api.amll.dev）の検索（v1.6.4）。
     *
     * 曲名は必須で、アーティストが分かるときだけ `artistName` を添える。
     * 曲名・アーティストだけで探し、返ってきた候補は曲名・アーティストの一致度で並べる。
     */
    fun amllSearchUrl(request: LyricsRequest, withArtist: Boolean = true): String {
        val base = "https://api.amll.dev/v1/lyrics/search?musicName=" + encode(request.title)
        return if (withArtist && request.artist.isNotBlank()) {
            base + "&artistName=" + encode(request.artist)
        } else {
            base
        }
    }

    /** AMLL TTML DB の歌詞（TTML 本文）。 */
    fun amllLyricUrl(id: String): String =
        "https://api.amll.dev/v1/lyrics/get?id=" + idEncode(id)

    /** NetEase の検索。 */
    fun neteaseSearchUrl(request: LyricsRequest): String =
        "https://music.163.com/api/search/get?s=" + encode(query(request)) + "&type=1&limit=10"

    /** NetEase の歌詞（単語同期 yrc と行同期 lrc）。 */
    fun neteaseLyricUrl(songId: String): String =
        "https://music.163.com/api/song/lyric?id=${idEncode(songId)}&lv=1&yv=1&tv=0"

    /**
     * Unison（unison.betterlyrics.org）の検索（試験追加）。
     *
     * 曲名は必須。アーティストと曲の長さ（秒）は分かるときだけ添える。
     * 応答は `{"success":true,"data":[...]}` で、候補に歌詞本文が入っていることが多い。
     */
    fun unisonSearchUrl(request: LyricsRequest): String {
        var url = "https://unison.betterlyrics.org/lyrics/search?song=" + encode(request.title)
        if (request.artist.isNotBlank()) url += "&artist=" + encode(request.artist)
        if (request.durationSec > 0) url += "&duration=" + request.durationSec
        return url + "&limit=" + UNISON_SEARCH_LIMIT
    }

    /** Unison の歌詞（検索結果に本文が無かった候補の取得）。 */
    fun unisonLyricUrl(id: String): String =
        "https://unison.betterlyrics.org/lyrics/" + idEncode(id)

    /** Unison のヘッダー。 */
    val UNISON_HEADERS: Map<String, String> = mapOf("Accept" to "application/json")

    /** LRCLIB のヘッダー。 */
    val LRCLIB_HEADERS: Map<String, String> = mapOf("Accept" to "application/json")

    /** AMLL TTML DB のヘッダー（JSON だけを返してもらう）。 */
    val AMLL_HEADERS: Map<String, String> = mapOf("Accept" to "application/json")

    /** lrc.red のヘッダー。 */
    val LRC_RED_HEADERS: Map<String, String> = mapOf("Accept" to "application/json, text/plain, */*")

    /** NetEase のヘッダー（Referer が無いと弾かれることがある）。 */
    val NETEASE_HEADERS: Map<String, String> = mapOf(
        "Referer" to "https://music.163.com/",
        "Accept" to "application/json"
    )

    /** Unison の検索で取る候補の最大数。 */
    private const val UNISON_SEARCH_LIMIT = 5

    // ---------------------------------------------------------------- v2.2.5 追加の提供元

    /**
     * Better Lyrics（api.betterlyrics.org）の歌詞取得URL。
     *
     * 形式: `/getLyrics?s={title}&a={artist}&d={durationSec}`（GET・JSON）。
     * `al`（アルバム名）はアプリから取れないので送らない（空でも 200 で返ることを確認済み）。
     * キャッシュ済みの曲は API キー不要で返り、キャッシュミス時の 401 / 429 は
     * 呼び側が安全に次の提供元へフォールバックする。
     */
    fun betterLyricsUrl(request: LyricsRequest): String =
        betterLyricsPathUrl("/getLyrics", request)

    /** QQ Music（Better Lyrics 経由）の歌詞取得URL。中身は QRC（単語同期）の XML。 */
    fun qqMusicUrl(request: LyricsRequest): String =
        betterLyricsPathUrl("/qq/getLyrics", request)

    /** KuGou（Better Lyrics 経由）の歌詞取得URL。中身は行同期の LRC。 */
    fun kugouUrl(request: LyricsRequest): String =
        betterLyricsPathUrl("/kugou/getLyrics", request)

    private fun betterLyricsPathUrl(path: String, request: LyricsRequest): String {
        val sb = StringBuilder("https://api.betterlyrics.org").append(path)
            .append("?s=").append(encode(request.title))
        if (request.artist.isNotBlank()) sb.append("&a=").append(encode(request.artist))
        if (request.durationSec > 0) sb.append("&d=").append(request.durationSec)
        return sb.toString()
    }

    /** Better Lyrics（本体・QQ・KuGou）のヘッダー。 */
    val BETTER_LYRICS_HEADERS: Map<String, String> = mapOf("Accept" to "application/json")

    /**
     * lrcmux（api.lrcmux.dev）の歌詞取得URL。
     *
     * 公開 API・キー不要（2026-12-23 に openapi.json と実レスポンスで確認）。
     * `format=json` で `lines[]`（text / start / end / words[]）を受け取る。
     * User-Agent にはアプリ名とリポジトリ URL を入れている（先方の推奨）。
     */
    fun lrcMuxUrl(request: LyricsRequest): String {
        val sb = StringBuilder("https://api.lrcmux.dev/get?title=").append(encode(request.title))
        if (request.artist.isNotBlank()) sb.append("&artist=").append(encode(request.artist))
        if (request.durationSec > 0) sb.append("&duration=").append(request.durationSec)
        sb.append("&format=json")
        return sb.toString()
    }

    /** lrcmux のヘッダー。 */
    val LRCMUX_HEADERS: Map<String, String> = mapOf("Accept" to "application/json")

    /** 検索語は「曲名 アーティスト」。アーティストが空なら曲名だけ。 */
    fun query(request: LyricsRequest): String =
        listOf(request.title, request.artist).filter { it.isNotBlank() }.joinToString(" ")

    fun encode(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private fun idEncode(value: String): String =
        URLEncoder.encode(value, "UTF-8")
}
