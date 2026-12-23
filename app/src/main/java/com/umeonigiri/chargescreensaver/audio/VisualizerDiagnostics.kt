package com.umeonigiri.chargescreensaver.audio

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * オーディオビジュアライザーが動かないときの理由を、画面と設定で共有する（v1.4.10）。
 *
 * 実機で「ビジュアライザーが動いていない」と報告があったとき、原因（権限・他アプリとの競合・
 * 端末非対応・音声出力の保護など）が分からないと次の手が打てない。`AudioVisualizerMonitor` が
 * 失敗したときの例外名・メッセージ・API の戻り値をここへ残し、設定画面がそれを読んで
 * やさしい言葉のヒントに変えて表示する。
 *
 * 設定画面側で `Visualizer(0)` を作り直して試すと、動いているスクリーンセーバーの取得を
 * 横取りしてしまう（しかも「競合している」という誤った理由になる）ため、設定画面は
 * 「最後に記録された理由」を共有して見るだけにしてある。
 */
object VisualizerDiagnostics {

    private val _lastFailure = MutableStateFlow<String?>(null)

    /** 最後に記録した失敗理由（成功・停止時は null）。プロセス内で共有する。 */
    val lastFailure: StateFlow<String?> = _lastFailure.asStateFlow()

    /** 例外を `RuntimeException: message` の形にする。 */
    fun describe(error: Throwable): String =
        "${error::class.java.simpleName}: ${error.message ?: "unknown"}"

    /**
     * `Visualizer` の API が例外ではなく戻り値で失敗したとき（setEnabled など）の理由。
     * 例: `setEnabled=ALREADY_EXISTS(-2)`
     */
    fun describe(code: Int, step: String): String = "$step=${codeName(code)}($code)"

    /** `AudioEffect` のエラーコード名。 */
    fun codeName(code: Int): String = when (code) {
        0 -> "SUCCESS"
        -1 -> "ERROR"
        -2 -> "ALREADY_EXISTS"
        -3 -> "INVALID_OPERATION"
        -4 -> "INVALID_PARAMETER"
        -5 -> "NO_INIT"
        -6 -> "BAD_VALUE"
        -7 -> "DEAD_OBJECT"
        else -> "UNKNOWN"
    }

    /** 記録する。null で消す（成功・停止時）。 */
    fun record(reason: String?) {
        _lastFailure.value = reason
    }

    /**
     * 失敗理由を、利用者がそのまま読める短いヒントにする。分からない理由なら一般的な案内。
     */
    fun hint(reason: String?): String? {
        if (reason.isNullOrBlank()) return null
        val lower = reason.lowercase()
        return when {
            lower.contains("no-fft") ->
                "解析は始まったものの、音のデータが届いていません。数秒おきに取り直しています。"
            lower.contains("already") ||
                lower.contains("cannot initialize") ||
                lower.contains("dead_object") ->
                "画面の上に波形を出すアプリなど、ほかのアプリが音声解析を使っていると、" +
                    "このバーは動きません。そのアプリを止めると動くことがあります。"
            lower.contains("linkage") || lower.contains("noclassdef") ->
                "この端末は音声解析（Visualizer）に対応していない可能性があります。"
            lower.contains("permission") || lower.contains("security") ->
                "マイクの権限が足りていません。上の「許可する」から許可してください。"
            else ->
                "端末の音声出力の状態によってはバーが動かないことがあります。" +
                    "音楽を再生し直すか、スクリーンセーバーを開き直すと直ることがあります。"
        }
    }
}
