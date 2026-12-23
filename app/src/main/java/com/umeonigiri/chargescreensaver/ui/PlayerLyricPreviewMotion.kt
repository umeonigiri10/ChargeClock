package com.umeonigiri.chargescreensaver.ui

import com.umeonigiri.chargescreensaver.lyrics.LyricLine

/**
 * 音楽プレーヤーモード「曲」タブの1行歌詞の、行が変わる動き（v1.8.1）。
 *
 * 依頼：「音楽プレーヤーモード中のジャケット拡大画面でも1行の歌詞は滑らかなアニメーションで動くようにして」。
 *
 * v1.7.4 までは [InterludeCrossfade] の中で `Text` の文字列を差し替えていただけなので、
 * 行が変わると文字がパッと入れ替わっていた。ここでは
 *  - 次の行へ進むとき：下からスッと入り、古い行は上へ抜ける
 *  - 前に戻した（シーク）とき：上から入り、古い行は下へ抜ける
 * のように向きを持たせ、フェードと縦スライドを同時にかける。
 *
 * 向きと移動量の決め方だけを純粋な関数に切り出し、ユニットテストで確かめられるようにしている。
 * 実際の描画（`AnimatedContent`）は `PlayerMode.kt` の `PlayerSongTab` 側。
 */
internal object PlayerLyricPreviewMotion {

    /** 文字の入れ替えにかける時間（アプリ共通の0.75倍速を掛ける前の値）。 */
    const val SLIDE_MS = 300

    /** 濃さの入れ替えにかける時間。スライドより少し短くして、動きの輪郭を見せる。 */
    const val FADE_MS = 180

    /**
     * 進む向きか（新しい行が下から入るか）。
     *
     * 行番号が増えた＝次の行へ進んだ。同じ行番号（歌詞の差し替えなど）は
     * 「進む」と同じ向きにしておく（戻ったように見せない）。
     * 行番号が分からない（-1 同士）ときも同じ扱い。
     */
    fun isForward(previousIndex: Int, currentIndex: Int): Boolean = currentIndex >= previousIndex

    /** 入ってくる行の開始位置（正＝下から）。 */
    fun enterOffsetPx(forward: Boolean, heightPx: Float): Float =
        if (forward) heightPx else -heightPx

    /** 抜けていく行の終了位置（正＝下へ）。 */
    fun exitOffsetPx(forward: Boolean, heightPx: Float): Float =
        if (forward) -heightPx else heightPx
}

/**
 * v1.8.2: 曲タブ（ジャケット拡大画面）の1行歌詞を、1文字ずつ塗るかどうかの判定。
 *
 * 依頼：「ごめんあとジャケット拡大画面の歌詞は対応してるやつだったら他の歌詞表示と
 * 同じように1文字ずつ変化するようにして」。
 *
 * 単語／文字のタイミングを持つ行（TTML・YRC などの対応曲）だけ
 * [SweptLyricRow] で塗る。行単位の歌詞（LRC だけ）は今までどおり単色の [Text]。
 * 判定をここに出しておくことで、描画なしで確かめられる。
 */
internal object PlayerLyricPreviewSweep {

    /** その行を1文字ずつ塗る（カラオケ表示する）か。 */
    fun usesSweep(line: LyricLine?): Boolean =
        line != null && line.hasWordTiming && line.text.isNotBlank()
}
