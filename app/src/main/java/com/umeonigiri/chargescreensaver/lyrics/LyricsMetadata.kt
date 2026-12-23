package com.umeonigiri.chargescreensaver.lyrics

/**
 * 歌詞提供元の利用条件の確認状態（v2.2.9）。
 *
 * 法的な許可証明ではなく、`docs/LYRICS_AUDIT.md` の監査結果と対応させるための記録。
 * 歌詞本文の著作権は各権利者に帰属する。
 */
enum class LyricsLicenseStatus {
    /** 利用者が取り込んだ自分のファイル（LOCAL）。 */
    USER_IMPORTED,

    /** 提供元の条件でクレジット／リンク表示が必須。 */
    ATTRIBUTION_REQUIRED,

    /** クレジット表示が推奨（必須とまでは確認されていない）。 */
    ATTRIBUTION_RECOMMENDED,

    /** 表示義務の記載は確認範囲で見つからず、API 利用条件（UA 等）は満たしている。 */
    NO_ATTRIBUTION_REQUIREMENT_CONFIRMED,

    /** 利用条件・歌詞の権利が未確認、または規約上リスクがある。 */
    UNVERIFIED,

    /** 未設定・不明。 */
    UNKNOWN
}

/**
 * 歌詞と一緒に保存する提供元メタデータ（v2.2.9）。
 *
 * 取得できなかった項目は null のままにする（URL や投稿者名を捏造しない）。
 * 既存の呼び出しを壊さないよう、既定値は [LyricsMetadata.Companion.forProvider] で提供元から作る。
 */
data class LyricsMetadata(
    val provider: LyricsProvider = LyricsProvider.LRCLIB,
    /** 提供元側の曲 ID（Unison は videoId、LRC.RED は ISRC、AMLL は数値 ID、LRCLIB はレコード ID）。 */
    val songId: String? = null,
    /** 提供元の曲ページ URL（取得できた場合のみ。Unison は /song/<videoId>）。 */
    val providerUrl: String? = null,
    /** 投稿者名（Unison は submitter.displayName、AMLL は authorUsernames）。 */
    val submitter: String? = null,
    /** 投稿者プロフィール URL（Unison は /curator/<keyId>）。 */
    val submitterUrl: String? = null,
    /** 元データの提供元名（lrcmux の meta.source.name）。 */
    val sourceName: String? = null,
    /** 取得日時（エポック ms）。 */
    val fetchedAtMs: Long? = null,
    /**
     * v2.3.0: 提供元が返した ETag（前後の空白だけを除いた値。`W/"..."` の弱い ETag もそのまま）。
     *
     * Unison は `GET /lyrics` の応答に ETag を付け、保存した値を `If-None-Match` で送ると
     * 歌詞が変わっていないとき 304 を返す。キャッシュ（v7）に保存し、再検証に使う。
     */
    val etag: String? = null,
    val licenseStatus: LyricsLicenseStatus = LyricsLicenseStatus.UNKNOWN
) {
    /** 表示義務のある帰属情報（Unison は曲ページ URL と投稿者名）が揃っているか。 */
    val hasRequiredAttribution: Boolean
        get() = when (provider) {
            LyricsProvider.UNISON -> !submitter.isNullOrBlank() && !providerUrl.isNullOrBlank()
            else -> true
        }

    /**
     * 画面に出すクレジット。Unison は規約どおり投稿者名を添える
     * （`Lyrics from Unison · submitted by <displayName>`）。
     */
    val attributionText: String
        get() {
            val base = provider.attributionLabel
            val name = submitter?.takeIf { it.isNotBlank() }
            return if (provider == LyricsProvider.UNISON && name != null) {
                "$base · submitted by $name"
            } else {
                base
            }
        }

    /**
     * v2.2.10: 歌詞拡大モードの2行クレジットの上段（`submitted by <投稿者>`）。
     * 投稿者が分からない提供元（LRCLIB・LRC.RED・Better Lyrics・lrcmux・自分のファイルなど）は null。
     */
    val submitterAttributionLine: String?
        get() = submitter?.takeIf { it.isNotBlank() }?.let { "submitted by $it" }

    companion object {
        /** 提供元の既定メタデータ（取得できない項目は null、利用条件の確認状態は提供元ごとの既定）。 */
        fun forProvider(provider: LyricsProvider, fetchedAtMs: Long? = null): LyricsMetadata =
            LyricsMetadata(
                provider = provider,
                fetchedAtMs = fetchedAtMs,
                licenseStatus = licenseStatusOf(provider)
            )

        /** 提供元ごとの利用条件の確認状態（docs/LYRICS_AUDIT.md の要約表と一致させる）。 */
        fun licenseStatusOf(provider: LyricsProvider): LyricsLicenseStatus = when (provider) {
            LyricsProvider.LOCAL -> LyricsLicenseStatus.USER_IMPORTED
            LyricsProvider.LRC_RED, LyricsProvider.UNISON -> LyricsLicenseStatus.ATTRIBUTION_REQUIRED
            LyricsProvider.AMLL, LyricsProvider.BETTER_LYRICS, LyricsProvider.LRCMUX ->
                LyricsLicenseStatus.ATTRIBUTION_RECOMMENDED
            LyricsProvider.LRCLIB -> LyricsLicenseStatus.NO_ATTRIBUTION_REQUIREMENT_CONFIRMED
            // v2.2.10: QQ Music / NetEase / KuGou は削除した。UNVERIFIED は旧キャッシュの
            //   読み戻し・将来の未確認提供元のために列挙だけ残している。
        }

        /** 保存名から確認状態を戻す（不明なら提供元の既定）。 */
        fun parseLicenseStatus(name: String?, provider: LyricsProvider): LyricsLicenseStatus =
            name?.takeIf { it.isNotBlank() }?.let { value ->
                runCatching { LyricsLicenseStatus.valueOf(value) }.getOrNull()
            } ?: licenseStatusOf(provider)
    }
}
