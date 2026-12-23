package com.umeonigiri.chargescreensaver.lyrics

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 充電画面に出す歌詞の状態。 */
sealed interface LyricsUiState {
    /** 表示しない（トグルOFF・曲なし・歌詞なし・インスト曲・通信失敗）。 */
    data object Hidden : LyricsUiState

    /**
     * 再生中の曲の歌詞を取りに行っている間（v1.6.7）。
     * 画面は歌詞の位置に「歌詞取得中…」を出す。クレジットはまだ出さない。
     */
    data object Loading : LyricsUiState

    /** 同期歌詞が取れた。 */
    data class Ready(val song: LyricsSong) : LyricsUiState
}

/**
 * 取得結果から画面の状態を決める（v1.6.7）。
 *
 *  - まだ結果が無い（キャッシュにも無い）→ [LyricsUiState.Loading]（「歌詞取得中…」）
 *  - 同期歌詞がある → [LyricsUiState.Ready]（歌詞とクレジットを出す）
 *  - 歌詞なし・インスト曲・見つからない・通信失敗・プレーン歌詞だけ → [LyricsUiState.Hidden]
 *
 * 「歌詞取得中…」を出してよいのは、これから取りに行く（結果がまだ無い）ときだけ。
 * すでに「無い」と分かっている曲では出さない（曲を送るたびに一瞬だけ出るのを防ぐ）。
 * Android に依存しないのでユニットテストで検証する。
 */
object LyricsLoadState {

    /** 取得前・取得後の結果から、画面に出す状態を返す。[lookup] が null なら取得前。 */
    fun of(lookup: LyricsLookup?): LyricsUiState = when {
        lookup == null -> LyricsUiState.Loading
        lookup is LyricsLookup.Found && lookup.song.hasSynced -> LyricsUiState.Ready(lookup.song)
        else -> LyricsUiState.Hidden
    }

    /** いま歌詞を取りに行っている最中か（「歌詞取得中…」を出すか）。 */
    fun isLoading(state: LyricsUiState): Boolean = state is LyricsUiState.Loading

    /**
     * 新しい取得を始めるときの状態。
     *
     * 同じ曲を「取り直し」ているだけのとき（曲の長さが後から分かった、提供元の設定を
     * 変えたなど）は、いま出ている歌詞をそのまま見せる。すでに歌詞が出ている曲で
     * 「歌詞取得中…」に戻すと、見えている歌詞が一瞬消えてしまうため。
     */
    fun merge(previous: LyricsUiState, next: LyricsUiState, title: String, artist: String): LyricsUiState {
        if (next !is LyricsUiState.Loading) return next
        if (previous !is LyricsUiState.Ready) return next
        return if (sameSong(previous.song, title, artist)) previous else next
    }

    /** 同じ曲か（曲名とアーティスト名を表記ゆれをならして比べる。曲の長さは見ない）。 */
    fun sameSong(song: LyricsSong, title: String, artist: String): Boolean =
        LyricsRequest.normalize(song.trackName) == LyricsRequest.normalize(title) &&
            LyricsRequest.normalize(song.artistName) == LyricsRequest.normalize(artist)
}

/**
 * 再生中の曲に合わせて歌詞を取りに行き、画面用の状態へ変換する。
 * 曲が変わるたびに呼ばれる [bind] が、同じ曲なら何もしない（連続リクエスト防止）。
 *
 * v1.6.7: 取りに行っているあいだは [LyricsUiState.Loading] にして、画面に「歌詞取得中…」を出す。
 *
 * v2.2.5: 曲単位で提供元を切り替えられるようにした（[selectProvider]）。
 *  `Lyrics by 〜` をタップして別の提供元を選ぶと、その曲だけ優先順位を無視して
 *  その提供元 1 つで取り直す。選択は曲（曲名・アーティスト）ごとにメモリに覚え、
 *  別の曲に変わるかアプリを再起動すると「自動（既定の優先順位）」に戻る。
 *
 * v2.2.6:
 *  - 曲の識別キーから再生時間（duration）を外した。曲名・アーティストが先に届いて
 *    再生時間が後から分かっても、手動選択した提供元を維持する。MediaSession の
 *    安定した mediaId が届いた場合は、同じ曲名・アーティストでも別曲（別 mediaId）に
 *    選択を誤って引き継がないための手がかりに使う。
 *  - 提供元の切り替えシート向けに、いまの曲の提供元ごとの確認状態
 *    （[LyricProviderAvailability]）をバックグラウンドで順番に確認して公開する。
 */
class LyricsController(context: Context) {

    private val repository = LyricsRepository(context)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow<LyricsUiState>(LyricsUiState.Hidden)
    val state: StateFlow<LyricsUiState> = _state.asStateFlow()

    /** いまの曲で選んでいる提供元（null = 自動＝既定の優先順位）。 */
    private val _selectedProvider = MutableStateFlow<LyricsProvider?>(null)
    val selectedProvider: StateFlow<LyricsProvider?> = _selectedProvider.asStateFlow()

    /**
     * v2.2.6: いまの曲について、提供元ごとに「歌詞が存在するか」を確認した状態。
     * 提供元の切り替えシートは、AVAILABLE の提供元だけを明るく、それ以外を暗く表示する。
     */
    private val _providerAvailability =
        MutableStateFlow<Map<LyricsProvider, LyricProviderAvailability>>(emptyMap())
    val providerAvailability: StateFlow<Map<LyricsProvider, LyricProviderAvailability>> =
        _providerAvailability.asStateFlow()

    /** 曲ごとの提供元の切り替え（曲キー → 提供元と、それを選んだときの mediaId）。最近使った曲を残す。 */
    private val providerOverrides =
        object : LinkedHashMap<String, ProviderChoice>(OVERRIDE_CAPACITY, 0.75f, true) {
            override fun removeEldestEntry(
                eldest: MutableMap.MutableEntry<String, ProviderChoice>?
            ): Boolean = size > OVERRIDE_CAPACITY
        }

    private data class ProviderChoice(val provider: LyricsProvider, val mediaId: String)

    private data class BindParams(
        val enabled: Boolean,
        val isActive: Boolean,
        val title: String,
        val artist: String,
        val durationMs: Long,
        val providers: List<LyricsProvider>,
        val mediaId: String = ""
    )

    private var lastParams: BindParams? = null
    private var currentRequest: LyricsRequest? = null
    /** 提供元の確認状態を引くための自動モードの要求（手動選択に関係なく、曲・長さ・有効提供元で決まる）。 */
    private var availabilityRequest: LyricsRequest? = null
    private var job: Job? = null

    /** 確認状態の世代。曲・要求が変わったら進めて、古い確認結果を捨てる。 */
    private var availabilityGeneration = 0
    private var availabilityJob: Job? = null
    private var availabilityLoopGeneration = -1
    private var providerSheetOpen = false

    fun bind(
        enabled: Boolean,
        isActive: Boolean,
        title: String,
        artist: String,
        durationMs: Long,
        providers: List<LyricsProvider> = LyricsProvider.DEFAULT_ORDER,
        mediaId: String = ""
    ) {
        val params = BindParams(enabled, isActive, title, artist, durationMs, providers, mediaId)
        lastParams = params
        if (!enabled || !isActive || title.isBlank()) {
            _selectedProvider.value = null
            hide()
            return
        }
        val override = choiceFor(title, artist, mediaId)?.provider
        val effectiveProviders = when {
            override == null -> providers
            override == LyricsProvider.LOCAL -> listOf(LyricsProvider.LOCAL)
            else -> listOf(override)
        }
        _selectedProvider.value = override
        if (effectiveProviders.isEmpty()) {
            hide()
            return
        }
        val autoRequest = LyricsRequest.of(title, artist, durationMs, providers)
        val request = if (override == null) {
            autoRequest
        } else {
            autoRequest.copy(providers = effectiveProviders, manualProvider = override)
        }
        if (request == currentRequest) return
        currentRequest = request

        // v2.2.6: 曲（曲名・アーティスト・長さ）が変わったら、前の曲の確認結果を新しい曲へ
        //   反映しないよう世代を進めてキャンセルし、新しい曲の確認状態を作り直す。
        if (availabilityRequest?.key != autoRequest.key) {
            resetAvailability(autoRequest)
        } else {
            availabilityRequest = autoRequest
        }

        // キャッシュに同期歌詞があれば、通信を待たずにすぐ出す。
        // 無ければ「歌詞取得中…」を出し、結果が来たら歌詞か非表示へ切り替える。
        // 同じ曲を取り直しているだけのときは、いま出ている歌詞をそのまま見せる。
        // v1.9.12: キャッシュの読み出し（ディスク）は IO で行うので、その結果を待ってから
        //   状態を決める（v1.9.11 までは bind の中でメインスレッドからファイルを読んでいた）。
        job?.cancel()
        job = scope.launch {
            val cached = repository.cached(request)
            if (currentRequest != request) return@launch
            _state.value = LyricsLoadState.merge(
                previous = _state.value,
                next = LyricsLoadState.of(cached),
                title = request.title,
                artist = request.artist
            )
            cached?.let { noteLookupResult(request, it) }
            val result = repository.lookup(request)
            if (currentRequest != request) return@launch
            _state.value = LyricsLoadState.of(result)
            noteLookupResult(request, result)
        }
    }

    /**
     * いまの曲の提供元を切り替える（v2.2.5）。
     * [provider] が null なら「自動（既定の優先順位）」に戻す。
     * 選ぶとその場で歌詞を取り直し、状態とクレジットを更新する。
     *
     * v2.2.6: 選択は曲名・アーティストの曲キーで覚える（再生時間はキーに含めない）。
     * 選んだときの MediaSession mediaId も一緒に覚え、別の mediaId の曲へは引き継がない。
     */
    fun selectProvider(provider: LyricsProvider?) {
        val params = lastParams ?: return
        if (!params.enabled || !params.isActive || params.title.isBlank()) return
        val key = trackKeyOf(params.title, params.artist)
        synchronized(providerOverrides) {
            if (provider == null) {
                providerOverrides.remove(key)
            } else {
                providerOverrides[key] = ProviderChoice(provider, params.mediaId.trim())
            }
        }
        // 同じ曲のまま提供元だけ変えるので、キャッシュキーが変わる → 必ず取り直す。
        currentRequest = null
        bind(
            enabled = params.enabled,
            isActive = params.isActive,
            title = params.title,
            artist = params.artist,
            durationMs = params.durationMs,
            providers = params.providers,
            mediaId = params.mediaId
        )
    }

    /**
     * v2.2.6: 提供元の切り替えシートの開閉を受け取る。
     * 開いている間だけ、いまの曲の各提供元を順番にバックグラウンドで確認する
     * （シートを開くたびに毎回全部へ通信しないよう、結果はキャッシュする）。
     * 閉じたら残りの確認は止める（それまでの結果はキャッシュに残る）。
     */
    fun setProviderSheetVisible(visible: Boolean) {
        providerSheetOpen = visible
        if (visible) {
            ensureAvailabilityChecks()
        } else {
            cancelAvailabilityLoop()
        }
    }

    // ------------------------------------------------------------ 提供元の確認状態（v2.2.6）

    private fun resetAvailability(autoRequest: LyricsRequest) {
        availabilityGeneration++
        cancelAvailabilityLoop()
        availabilityRequest = autoRequest
        val generation = availabilityGeneration
        val order = AVAILABILITY_ORDER
        _providerAvailability.value = order.associateWith { LyricProviderAvailability.CHECKING }
        // 保存済みの確認結果とローカル歌詞の有無を読み込む（IO）。古い曲の結果は世代で捨てる。
        scope.launch {
            val seeded = repository.initialProviderAvailability(autoRequest, order)
            if (generation != availabilityGeneration) return@launch
            _providerAvailability.update { current -> mergeSeeded(current, seeded) }
            // シートを開いたまま曲が変わった場合も、新しい曲の確認を続けて始める。
            if (generation == availabilityGeneration && providerSheetOpen) {
                ensureAvailabilityChecks()
            }
        }
    }

    private fun cancelAvailabilityLoop() {
        availabilityLoopGeneration = -1
        availabilityJob?.cancel()
        availabilityJob = null
    }

    /** いまの曲の提供元のうち、AVAILABLE・NOT_FOUND になっていないものを順番に確認する。 */
    private fun ensureAvailabilityChecks() {
        val autoRequest = availabilityRequest ?: return
        val generation = availabilityGeneration
        if (availabilityLoopGeneration == generation) return
        availabilityLoopGeneration = generation
        availabilityJob?.cancel()
        availabilityJob = scope.launch {
            try {
                // まず保存済みの確認結果・ローカル判定を取り込む。
                val seeded = repository.initialProviderAvailability(autoRequest, AVAILABILITY_ORDER)
                if (generation != availabilityGeneration) return@launch
                _providerAvailability.update { current -> mergeSeeded(current, seeded) }
                // 並列数を増やさず、1つずつ順番に確認する（シートの操作は妨げない）。
                val enabledNow = autoRequest.providers.toSet()
                for (provider in AVAILABILITY_ORDER) {
                    if (generation != availabilityGeneration) return@launch
                    // v2.2.9: 既定OFF（規約上リスクの高い提供元）は、設定でONにしていない限り
                    //   こちらから問い合わせない（シートで手動選択したときだけ取りに行く）。
                    if (provider.defaultOff && provider !in enabledNow) continue
                    val known = _providerAvailability.value[provider]
                    if (known == LyricProviderAvailability.AVAILABLE ||
                        known == LyricProviderAvailability.NOT_FOUND
                    ) {
                        continue
                    }
                    _providerAvailability.update { it + (provider to LyricProviderAvailability.CHECKING) }
                    val result = repository.checkProviderAvailability(provider, autoRequest)
                    if (generation != availabilityGeneration) return@launch
                    _providerAvailability.update { it + (provider to result) }
                }
            } finally {
                if (availabilityLoopGeneration == generation) availabilityLoopGeneration = -1
            }
        }
    }

    /** シート表示用に、いまの要求の歌詞取得結果から分かる提供元の状態を即座に反映する。 */
    private fun noteLookupResult(request: LyricsRequest, lookup: LyricsLookup) {
        val autoRequest = availabilityRequest ?: return
        if (request.key != autoRequest.key) return
        val generation = availabilityGeneration
        when (lookup) {
            is LyricsLookup.Found -> if (lookup.song.hasSynced) {
                markAvailability(generation, lookup.song.provider, LyricProviderAvailability.AVAILABLE)
            } else {
                request.manualProvider?.let {
                    markAvailability(generation, it, LyricProviderAvailability.NOT_FOUND)
                }
            }

            // v2.2.7: NotFound では即座に NOT_FOUND（歌詞なし）と決めない。手動取得の NotFound は
            //   APIキー必須・レート制限を静かにスキップした結果でも返ってくるため、判定は
            //   シートを開いている間の確認ループ（LyricsRepository.checkProviderAvailability）に
            //   任せ、不確定なら UNKNOWN のままにする。
            LyricsLookup.NotFound -> Unit

            LyricsLookup.Unavailable ->
                request.manualProvider?.let {
                    markAvailability(generation, it, LyricProviderAvailability.UNKNOWN)
                }
        }
    }

    private fun markAvailability(
        generation: Int,
        provider: LyricsProvider,
        state: LyricProviderAvailability
    ) {
        if (generation != availabilityGeneration) return
        _providerAvailability.update { current ->
            if (current.containsKey(provider)) current + (provider to state) else current
        }
    }

    private fun mergeSeeded(
        current: Map<LyricsProvider, LyricProviderAvailability>,
        seeded: Map<LyricsProvider, LyricProviderAvailability>
    ): Map<LyricsProvider, LyricProviderAvailability> {
        val merged = LinkedHashMap<LyricsProvider, LyricProviderAvailability>(AVAILABILITY_ORDER.size)
        for (provider in AVAILABILITY_ORDER) {
            val now = current[provider]
            val fromCache = seeded[provider]
            merged[provider] = if (now == null || now == LyricProviderAvailability.CHECKING) {
                if (fromCache != null && fromCache != LyricProviderAvailability.CHECKING) {
                    fromCache
                } else {
                    now ?: LyricProviderAvailability.CHECKING
                }
            } else {
                now
            }
        }
        return merged
    }

    private fun hide() {
        currentRequest = null
        job?.cancel()
        job = null
        availabilityGeneration++
        cancelAvailabilityLoop()
        availabilityRequest = null
        _providerAvailability.value = emptyMap()
        _state.value = LyricsUiState.Hidden
    }

    fun close() {
        job?.cancel()
        cancelAvailabilityLoop()
        scope.cancel()
    }

    // ------------------------------------------------------------ 曲キーと手動選択の記憶（v2.2.6）

    /**
     * 曲名・アーティストから曲キーを作る。表記ゆれをならし、再生時間（duration）は含めない。
     * 再生時間は後から届くことがあり、それをキーに含めると手動選択した提供元が解除されるため。
     */
    fun trackKeyOf(title: String, artist: String): String =
        "${LyricsCandidateChooser.normalize(title)}|${LyricsCandidateChooser.normalize(artist)}"

    /**
     * この曲で選んだ提供元を引く。
     * 選択時に mediaId を覚えていて、別の mediaId の曲（同じ曲名・アーティストでも別バージョン等）なら
     * 前の曲の選択を引き継がない。選択時に mediaId が無く後から届いた場合は、その値を紐付ける。
     */
    private fun choiceFor(title: String, artist: String, mediaId: String): ProviderChoice? =
        synchronized(providerOverrides) {
            val key = trackKeyOf(title, artist)
            val choice = providerOverrides[key] ?: return null
            val currentId = mediaId.trim()
            if (choice.mediaId.isNotEmpty() && currentId.isNotEmpty() && choice.mediaId != currentId) {
                return null
            }
            if (choice.mediaId.isEmpty() && currentId.isNotEmpty()) {
                val linked = choice.copy(mediaId = currentId)
                providerOverrides[key] = linked
                return linked
            }
            choice
        }

    companion object {
        /** 曲ごとの切り替えを覚えておく曲数。 */
        private const val OVERRIDE_CAPACITY = 32

        /** 確認状態を作る順番（選択肢に並ぶ通信提供元＋自分のファイル）。 */
        private val AVAILABILITY_ORDER: List<LyricsProvider> =
            LyricsProvider.SELECTABLE_ORDER + LyricsProvider.LOCAL
    }
}
