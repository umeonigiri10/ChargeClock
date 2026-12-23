package com.umeonigiri.chargescreensaver.lyrics

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 1つの提供元を試した結果の種類（v1.6.1）。
 */
enum class LyricsTraceStatus {
    /** 同期歌詞が取れて、画面に採用した。 */
    ADOPTED,

    /** 曲は見つかったが、画面に出せる同期歌詞が無かった。 */
    UNSYNCED,

    /** 曲そのものが見つからなかった。 */
    NOT_FOUND,

    /** 通信できなかった（オフライン・タイムアウト・サーバーエラー）。 */
    UNAVAILABLE
}

/**
 * 提供元1つぶんの試行結果（v1.6.1）。
 *
 * [steps] は「検索 HTTP 200 (候補 12件)」「採用: JPP301900716」のような途中経過で、
 * 設定画面ではこれを「 → 」でつないで1〜2行に収める。
 */
data class LyricsProviderAttempt(
    val provider: LyricsProvider,
    val lookup: LyricsLookup,
    val status: LyricsTraceStatus,
    val steps: List<String>,
    /**
     * v2.2.6: 「正常に検索して見つからなかった」のではなく、APIキー必須・レート制限などで
     * 歌詞の有無を判断できない試行か（提供元の確認状態を UNKNOWN にするために使う）。
     */
    val uncertain: Boolean = false
)

/** 提供元1つぶんの、画面に出す記録。 */
data class LyricsProviderTrace(
    val provider: LyricsProvider,
    val status: LyricsTraceStatus,
    val detail: String,
    /** v2.1.7: この提供元の取得にかかった時間（ms）。旧記録・未計測は null。 */
    val elapsedMs: Long? = null
)

/**
 * 歌詞検索1回ぶんの診断記録（v1.6.1）。
 *
 * 「LRCLIB以外から歌詞が来ない」と言われたときに、実機のlogcatを見ずに
 * どの提供元のどこ（検索・候補選び・歌詞本体・通信）で止まったかを確かめるためのもの。
 */
data class LyricsDiagnosticEntry(
    val requestedAtMs: Long,
    val title: String,
    val artist: String,
    val durationSec: Int,
    /** 実際に試した提供元（ONのものだけを優先順位どおりに並べたもの）。 */
    val providers: List<LyricsProvider> = emptyList(),
    /** キャッシュから返したか（＝今回通信していない）。 */
    val fromCache: Boolean = false,
    /** 最終的に採用した提供元（同期歌詞が取れたもの）。 */
    val adopted: LyricsProvider? = null,
    /** 最終結果の1行。 */
    val summary: String,
    val traces: List<LyricsProviderTrace> = emptyList()
) {

    /** 曲名・アーティスト・長さの1行。 */
    val songLine: String
        get() {
            val who = if (artist.isBlank()) "" else " — $artist"
            val length = if (durationSec > 0) " (${durationSec}秒)" else ""
            return "$title$who$length"
        }

    /** 検索した時刻（HH:mm:ss）。 */
    val timeLine: String get() = LyricsDiagnostics.formatTime(requestedAtMs)

    /**
     * 提供元ごとの表示（3つすべてを必ず並べる）。
     * 試していない提供元も「なぜ試していないか」が分かるようにする。
     */
    fun rows(): List<Pair<LyricsProvider, String>> = LyricsProvider.entries.map { provider ->
        val trace = traces.firstOrNull { it.provider == provider }
        provider to when {
            trace != null -> trace.detail
            fromCache && provider == adopted && provider == LyricsProvider.LOCAL ->
                "自分のファイルから表示（今回の通信なし）"
            fromCache && provider == adopted -> "キャッシュから表示（今回の通信なし）"
            fromCache -> "キャッシュを返したため未実行"
            provider !in providers -> "スキップ（設定OFF）"
            else -> "スキップ（前の提供元で採用）"
        }
    }

    /** 履歴の1行要約（最新より前の記録用）。 */
    val oneLine: String
        get() = "$timeLine ${songLine} → $summary"

    /** v2.1.7: 提供元の取得所要時間の表示（未計測なら null）。 */
    fun elapsedLine(provider: LyricsProvider): String? =
        traces.firstOrNull { it.provider == provider }
            ?.elapsedMs
            ?.let { "取得 ${it}ms" }
}

/**
 * 検索1回ぶんの記録を組み立てる（v1.6.1）。
 *
 * [LyricsRepository] が1曲ぶんの取得の最初に作り、提供元を試すたびに [add] し、
 * 最後に [toEntry] で [LyricsDiagnostics] へ渡す。
 */
class LyricsDiagnosticRun(
    private val title: String,
    private val artist: String,
    private val durationSec: Int,
    private val providers: List<LyricsProvider>,
    private val fromCache: Boolean = false,
    private val startedAtMs: Long = System.currentTimeMillis()
) {

    private val traces = ArrayList<LyricsProviderTrace>(LyricsProvider.entries.size)

    fun add(attempt: LyricsProviderAttempt) {
        traces += LyricsProviderTrace(
            provider = attempt.provider,
            status = attempt.status,
            detail = attempt.steps.joinToString(" → ").ifBlank { attempt.status.defaultLabel }
        )
    }

    /**
     * v2.1.7: 提供元の取得所要時間（ms）を記録する。
     * [detail] の文字列（既存の診断テストが見る形）は変えず、別の項目として持つ。
     */
    fun recordElapsed(provider: LyricsProvider, elapsedMs: Long) {
        val index = traces.indexOfFirst { it.provider == provider }
        if (index < 0) return
        traces[index] = traces[index].copy(elapsedMs = elapsedMs)
    }

    /**
     * v2.1.6: 提供元の記録に、複数提供元の一致確認の結果を1行足す。
     *
     * 例: 「AMLL と歌詞が一致（78%）・一致確認済み」「他提供元の歌詞と一致せず不採用（孤立）」。
     */
    fun note(provider: LyricsProvider, note: String) {
        if (note.isBlank()) return
        val index = traces.indexOfFirst { it.provider == provider }
        if (index >= 0) {
            val old = traces[index]
            traces[index] = old.copy(
                detail = if (old.detail.isBlank()) note else old.detail + " → " + note
            )
        } else {
            traces += LyricsProviderTrace(provider, LyricsTraceStatus.ADOPTED, note)
        }
    }

    fun toEntry(result: LyricsLookup): LyricsDiagnosticEntry {
        val adopted = (result as? LyricsLookup.Found)
            ?.song
            ?.takeIf { it.hasSynced }
            ?.provider
        val base = summaryOf(result)
        return LyricsDiagnosticEntry(
            requestedAtMs = startedAtMs,
            title = title,
            artist = artist,
            durationSec = durationSec,
            providers = providers,
            fromCache = fromCache,
            adopted = adopted,
            summary = if (fromCache) "キャッシュ · $base" else base,
            traces = traces.toList()
        )
    }

    private fun summaryOf(result: LyricsLookup): String = when (result) {
        is LyricsLookup.Found -> {
            val song = result.song
            when {
                song.hasSynced -> "採用: ${song.provider.displayName}（同期 ${song.synced.size}行）"
                song.instrumental -> "表示なし（インスト曲・${song.provider.displayName}）"
                else -> "表示なし（同期歌詞なし・${song.provider.displayName}）"
            }
        }

        LyricsLookup.NotFound -> "未取得（どの提供元にも曲なし）"
        LyricsLookup.Unavailable -> "未取得（通信できず・次に再生したら再試行）"
    }
}

private val LyricsTraceStatus.defaultLabel: String
    get() = when (this) {
        LyricsTraceStatus.ADOPTED -> "採用"
        LyricsTraceStatus.UNSYNCED -> "同期歌詞なし"
        LyricsTraceStatus.NOT_FOUND -> "曲なし"
        LyricsTraceStatus.UNAVAILABLE -> "通信エラー"
    }

/**
 * 提供元を優先順位どおりに試し、途中経過も含めて1回ぶんの記録を作る（v1.6.1）。
 *
 * [LyricsRepository] から呼ばれる。Android の Context を使わないので、
 * ユニットテストで「どの提供元のどこで止まったか」まで検証できる。
 */
object LyricsDiagnosedLookup {

    fun resolve(
        request: LyricsRequest,
        client: LyricsProviderClient,
        startedAtMs: Long = System.currentTimeMillis(),
        /** v2.3.0: 期限切れの Unison キャッシュ（ETag 再検証に使う。無ければ null）。 */
        cachedUnison: LyricsSong? = null
    ): Pair<LyricsLookup, LyricsDiagnosticEntry> {
        val run = LyricsDiagnosticRun(
            title = request.title,
            artist = request.artist,
            durationSec = request.durationSec,
            providers = request.providers,
            startedAtMs = startedAtMs
        )
        if (request.providers.isEmpty()) {
            val skipped = LyricsLookup.NotFound
            return skipped to run.toEntry(skipped)
        }
        val outcome = LyricsProviderChain.resolveConsensus(request.providers, request) { provider ->
            // v2.1.7: 各提供元の取得所要時間（ms）を診断に残す。
            val startedNs = System.nanoTime()
            // v2.3.0: Unison には保存済みの歌詞（ETag 付き）を渡して再検証させる。
            val cached = if (provider == LyricsProvider.UNISON) cachedUnison else null
            val attempt = client.attempt(provider, request, cached)
            val elapsedMs = ((System.nanoTime() - startedNs) / 1_000_000L).coerceAtLeast(0L)
            run.add(attempt)
            run.recordElapsed(provider, elapsedMs)
            attempt.lookup
        }
        outcome.notes.forEach { (provider, notes) ->
            notes.forEach { run.note(provider, it) }
        }
        return outcome.lookup to run.toEntry(outcome.lookup)
    }
}

/**
 * 歌詞取得の診断を、アプリのプロセス内で共有する入れ物（v1.6.1）。
 *
 * 本番の DreamService でも疑似プレビューでも同じプロセスで動くので、
 * どちらで再生した歌詞でも設定画面から結果を見られる。スレッドセーフ
 * （[MutableStateFlow.update]）で、新しい順に直近 [CAPACITY] 件だけ持つ。
 */
object LyricsDiagnostics {

    /** 残す件数。 */
    const val CAPACITY = 5

    private val _entries = MutableStateFlow<List<LyricsDiagnosticEntry>>(emptyList())

    /** 新しい順の記録。設定画面はこれを collect して表示する。 */
    val entries: StateFlow<List<LyricsDiagnosticEntry>> = _entries.asStateFlow()

    /** いちばん新しい記録（まだ無ければ null）。 */
    val latest: LyricsDiagnosticEntry? get() = _entries.value.firstOrNull()

    fun record(entry: LyricsDiagnosticEntry) {
        _entries.update { current -> (listOf(entry) + current).take(CAPACITY) }
    }

    fun clear() {
        _entries.value = emptyList()
    }

    /** 設定画面に出す時刻（端末のタイムゾーン）。 */
    fun formatTime(atMs: Long): String =
        SimpleDateFormat("HH:mm:ss", Locale.JAPAN).format(Date(atMs))
}
