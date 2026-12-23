package com.umeonigiri.chargescreensaver.service

/**
 * 掴んでいるメディアセッションのコントローラーを、そのまま使い続けてよいかを決める（v1.3.6）。
 *
 * v1.3.3〜v1.3.5 は「`getActiveSessions()` を取り直すたびに新しい `MediaController` へ
 * 差し替える」ようにしていた。死んだコントローラーを掴んだままにならないための変更だったが、
 * 4秒ごとの poll でも毎回作り直すことになり、シークの送信元が常に
 * 「作りたての使い捨てコントローラー」になっていた
 * （v1.2.0〜v1.2.1 でシークができていたときは、通知リスナーの接続時に掴んだ
 * コールバック登録済みのコントローラーを使い続けていた）。
 *
 * そこで「同じセッション（トークン一致）で、まだ状態を読めるなら使い続ける。
 * 状態を読めない（死んでいる）ときだけ差し替える」に戻す。判断だけを純粋関数にして、
 * Android の型を持たずにユニットテストできるようにしておく。
 */
object SessionBinding {

    /**
     * @param force 上書きインストール直後など、同じセッションでも作り直したいとき。
     * @param hasChosen 取り直した一覧から操作対象を選べたか。
     * @param sameSession 選んだセッションが、いま掴んでいるものと同じトークンか。
     * @param currentAlive いま掴んでいるコントローラーが状態を読める（生きている）か。
     * @return true なら今のコントローラーを維持する（作り直さない）。
     */
    fun shouldKeepCurrent(
        force: Boolean,
        hasChosen: Boolean,
        sameSession: Boolean,
        currentAlive: Boolean
    ): Boolean {
        if (force) return false
        if (!currentAlive) return false
        // 一覧が一時的に空でも、生きているコントローラーは手放さない
        // （手放すと「表示は出ているのに操作が届かない」時間ができる）。
        if (!hasChosen) return true
        return sameSession
    }
}
