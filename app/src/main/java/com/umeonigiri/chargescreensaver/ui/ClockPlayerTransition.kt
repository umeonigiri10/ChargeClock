package com.umeonigiri.chargescreensaver.ui

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope

/**
 * 通常画面⇄音楽プレーヤーモードのスコープ（v1.9.3・v1.9.5で整理）。
 *
 * 依頼：「通常画面⇄音楽プレーヤーモードの移動アニメーション（ジャケット・操作バー・曲名・歌手名）」。
 *
 * `ScreensaverScreen` の `SharedTransitionLayout` と、その遷移のスコープを
 * プレーヤーモードへ渡すための入れ物。プレーヤーの中で曲⇄歌詞のタブを切り替えるときの
 * 共有部品（[PlayerSharedKeys]）は、この `scope` を使って同じ `SharedTransitionLayout` の中で動く。
 *
 * v1.9.5: 通常画面⇄プレーヤーの開閉そのものは、共有部品ではなく
 * 画面全体のフェード（[ClockPlayerTransitionSpec]）で見せる。
 * 理由は [ScreensaverScreen] のジャケットのコメント（Compose が移動中に2枚描くため、
 * 大きさの違う文字やジャケットが2重に重なって見える）。
 *
 * v1.9.6: ジャケットだけは、最前面の **1枚** を自前で動かす（[JacketFlight]）。
 * 開閉の画面側はフェードだけにして、位置の計測（boundsInWindow）が毎フレーム動かないようにした。
 */
internal class ClockPlayerTransition(
    val scope: SharedTransitionScope,
    val visibility: AnimatedVisibilityScope
)

/**
 * 通常画面とプレーヤーモードで共有する部品のキー（v1.9.3）。
 *
 * v1.9.5: 開閉では共有部品を動かさないので、このキーは曲⇄歌詞のタブ切替
 * （[PlayerSharedKeys]）だけで使う。
 */
internal object ClockPlayerKeys {
    const val ART = "playerSharedArt"
    const val INFO = "playerSharedInfo"
    const val TRANSPORT = "playerSharedTransport"
}

/** 通常画面⇄プレーヤーモードの開閉のフェードにかける時間（ms・0.75倍速にする前の値）。 */
internal object ClockPlayerTransitionSpec {
    /**
     * 開く側（プレーヤー）のフェードの時間。
     *
     * v1.9.5: 通常画面が消えてからプレーヤーが出るように、[ENTER_DELAY_MS] だけ遅らせる。
     * 2つを同時にクロスフェードすると、大きさの違う時計・曲名・シークバーが重なって
     * 「2重に写っている」ように見える（実機の動画で確認）。
     */
    const val ENTER_MS = 240
    const val ENTER_DELAY_MS = 90
    /** 閉じる側（通常画面）のフェードの時間。 */
    const val EXIT_MS = 140
}
