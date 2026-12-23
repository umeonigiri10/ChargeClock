package com.umeonigiri.chargescreensaver.lyrics

/**
 * 複数の提供元を優先順位どおりに試す（v1.6.0 / v2.1.6 で複数提供元の一致確認を追加）。
 *
 * 規則:
 * 1. 有効な提供元を上から順に検索する。
 * 2. **同期歌詞**（画面に出せる歌詞）が取れた候補は、他の提供元の歌詞と重なり具合を見る。
 *    2つ以上の提供元の歌詞が [LyricsConsensus.CORROBORATE_THRESHOLD] 以上一致したら、
 *    そこで初めて「同じ曲の歌詞」と裏付けが取れたとみなし、一致した候補のうち
 *    優先順位がいちばん高いものを採用して残りの提供元は省く（v2.1.6）。
 * 3. どの提供元とも一致しない（孤立した）同期歌詞は、曲名・アーティストの両方が
 *    一致しているときだけ採用する。メタデータも弱ければ不採用にする（v2.1.6）。
 * 4. 同期歌詞がどこにも無ければ、途中で見つかったプレーン歌詞・インスト曲の情報を返す。
 * 5. どれも歌詞を持っていないとき、通信できなかった提供元があれば [LyricsLookup.Unavailable]
 *    （＝次に再生したとき取り直す）、すべて「曲が無い」なら [LyricsLookup.NotFound]。
 *
 * 2 で「同期歌詞を優先」するのは、前の提供元がプレーン歌詞しか持っていなくても、
 * 次の提供元がカラオケ表示できる歌詞を持っていることがあるため。画面は同期歌詞しか出さないので、
 * ここで打ち切ると表示できる歌詞を捨てることになる。
 */
object LyricsProviderChain {

    /** 一致確認で、提供元ごとに追加で残す診断メモつきの結果（v2.1.6）。 */
    data class Resolution(
        val lookup: LyricsLookup,
        val notes: Map<LyricsProvider, List<String>> = emptyMap()
    )

    /**
     * 従来の入口（v1.6.0）。最初の同期歌詞で打ち切る。
     * 一致確認つきの取得は [resolveConsensus] を使う。
     */
    fun resolve(
        providers: List<LyricsProvider>,
        fetch: (LyricsProvider) -> LyricsLookup
    ): LyricsLookup {
        var fallback: LyricsSong? = null
        var sawUnavailable = false
        var tried = 0

        for (provider in providers) {
            tried++
            when (val result = fetch(provider)) {
                is LyricsLookup.Found -> {
                    if (result.song.hasSynced) return result
                    if (fallback == null) fallback = result.song
                }

                LyricsLookup.NotFound -> Unit
                LyricsLookup.Unavailable -> sawUnavailable = true
            }
        }

        fallback?.let { return LyricsLookup.Found(it) }
        if (tried == 0) return LyricsLookup.NotFound
        return if (sawUnavailable) LyricsLookup.Unavailable else LyricsLookup.NotFound
    }

    /**
     * v2.1.6: 複数の提供元の歌詞を見比べて、正しい曲の歌詞を選ぶ。
     *
     * - 同期歌詞が取れた提供元を順に集め、取れた時点でペアの一致度を確かめる。
     *   一致するペアができたら、その中で優先順位がいちばん高い候補を採用して終わり
     *   （残りの提供元には通信しない）。
     * - 最後まで一致するペアができなければ、孤立した同期歌詞は
     *   [LyricsCandidateChooser.metadataIsStrong] を満たすときだけ採用する。
     *   満たさない候補は診断メモに「孤立のため不採用」と残して捨てる。
     */
    fun resolveConsensus(
        providers: List<LyricsProvider>,
        request: LyricsRequest?,
        fetch: (LyricsProvider) -> LyricsLookup
    ): Resolution {
        if (providers.isEmpty()) return Resolution(LyricsLookup.NotFound)

        val notes = LinkedHashMap<LyricsProvider, MutableList<String>>()
        fun addNote(provider: LyricsProvider, text: String) {
            notes.getOrPut(provider) { ArrayList() } += text
        }

        val synced = ArrayList<Pair<LyricsProvider, LyricsSong>>()
        var fallback: LyricsSong? = null
        var sawUnavailable = false

        fun partnerOf(provider: LyricsProvider, song: LyricsSong): Pair<LyricsProvider, Float>? {
            var best: Pair<LyricsProvider, Float>? = null
            for ((otherProvider, other) in synced) {
                if (otherProvider == provider) continue
                val sim = LyricsConsensus.similarity(song, other)
                if (sim >= LyricsConsensus.CORROBORATE_THRESHOLD &&
                    (best == null || sim > best.second)
                ) {
                    best = otherProvider to sim
                }
            }
            return best
        }

        // v2.1.7: 合議の前に、要求曲の曲名・アーティストと合う候補かを必ず確認する。
        //   万一、複数提供元が同じ誤った候補を返しても、本文の類似度だけで
        //   合議成立・採用してしまわないための最後の防御。
        fun hasStrongMetadata(song: LyricsSong): Boolean {
            val expected = request ?: return true
            return LyricsCandidateChooser.metadataIsStrong(
                title = expected.title,
                artist = expected.artist,
                foundTitle = song.trackName,
                foundArtist = song.artistName
            )
        }

        fun noteCorroborations(adoptedProvider: LyricsProvider?) {
            for ((provider, song) in synced) {
                val partner = partnerOf(provider, song) ?: continue
                val tag = if (provider == adoptedProvider) "一致確認済み" else "一致（他候補を優先）"
                addNote(
                    provider,
                    "${partner.first.displayName} と歌詞が一致（${LyricsConsensus.percent(partner.second)}%）・$tag"
                )
            }
        }

        for (provider in providers) {
            when (val result = fetch(provider)) {
                is LyricsLookup.Found -> {
                    val song = result.song
                    when {
                        !hasStrongMetadata(song) -> {
                            addNote(provider, "曲名またはアーティスト情報が一致しないため除外")
                        }

                        song.hasSynced -> {
                            synced += provider to song

                            // 優先順位が最も高く、他提供元と一致する候補を採用する。
                            val adopted = synced.firstOrNull { (candidateProvider, candidateSong) ->
                                partnerOf(candidateProvider, candidateSong) != null
                            }

                            if (adopted != null) {
                                noteCorroborations(adopted.first)
                                return Resolution(LyricsLookup.Found(adopted.second), notes)
                            }
                        }

                        else -> {
                            if (fallback == null) fallback = song
                        }
                    }
                }

                LyricsLookup.NotFound -> Unit
                LyricsLookup.Unavailable -> sawUnavailable = true
            }
        }

        // 一致するペアができなかった。孤立した同期歌詞は、メタデータが強いものだけ採用する。
        if (synced.isNotEmpty()) {
            for ((provider, song) in synced) {
                if (hasStrongMetadata(song)) {
                    addNote(provider, "他提供元に一致なし（単独）・曲名/アーティスト一致のため採用")
                    return Resolution(LyricsLookup.Found(song), notes)
                }
                addNote(provider, "他提供元の歌詞と一致せず不採用（孤立）")
            }
        }

        fallback?.let { return Resolution(LyricsLookup.Found(it), notes) }
        return Resolution(
            if (sawUnavailable) LyricsLookup.Unavailable else LyricsLookup.NotFound,
            notes
        )
    }
}
