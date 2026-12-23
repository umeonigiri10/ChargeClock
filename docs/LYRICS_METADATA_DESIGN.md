# 歌詞メタデータ設計案（提供元情報を失わないために）

- 作成日：2026-12-23
- 位置づけ：設計案（ドラフト）。既存の歌詞表示・同期・スクロール・背景ボーカル・キャッシュ互換を壊さずに、提供元情報を保持・表示できるようにするための提案。**2026-12-23 の v2.2.9 で以下を実装済み**（実装状況は本文末の「10. v2.2.9 実装状況」を参照）。さらに同日の **v2.2.10 で非公式3提供元（QQ Music / NetEase / KuGou）を削除して6提供元に整理し、歌詞拡大モードの帰属表示を2行（上=投稿者 `submitted by 〜`・下=提供元）に変更**（「11. v2.2.10 実装状況」を参照）。
- 関連：`docs/LYRICS_AUDIT.md`、`app/src/main/java/com/umeonigiri/chargescreensaver/lyrics/`
- **v2.3.0（2026-12-24）**：`LyricsMetadata.etag` を追加して歌詞キャッシュを v7 に（v5・v6 互換）、Unison の ETag / `If-None-Match` / `304 Not Modified` 再検証を実装。lrcmux の KuGou（および QQ Music / NetEase 相当）由来を除外し、LRC.RED の公開用連絡先メールを既定値化、コードライセンスを GPL-3.0-only に確定（「12. v2.3.0 実装状況」を参照）。

## 1. 目的

現在の `LyricsSong` は「どの提供元か（`provider`）」しか保持しておらず、次の情報を取得しても途中で捨てている：

- Unison の `videoId`・`submitter.displayName`・`submitter.keyId`（帰属表示が 2027-02-07 の必須対応）
- LRC.RED の ISRC（曲ページ／クレジットリンクに使える可能性）
- AMLL の `authorUsernames` / `authorIds`（TTML 投稿者）
- lrcmux の `meta.source{id,name,url}`（実際のソース提供元）
- LRCLIB の `id`

これらを「取得できたときだけ」保持し、歌詞表示画面のクレジットまで届けることで、提供元の利用条件を満たし、後から監査・表示改善ができるようにする。

**原則**

1. **取得できない提供元のメタデータは捏造しない**（不明は `null` のまま。もっともらしい URL や投稿者名を作らない）。
2. 既存の歌詞表示・単語同期・スクロール・背景ボーカル・歌詞提供元の優先順位・手動切替を壊さない（`LyricsSong.provider` と既存の呼び出しは維持）。
3. 歌詞本文のキャッシュ形式変更は **後方互換**（v5 を読める）を維持し、既存ユーザーのキャッシュを無駄に捨てない。
4. メタデータはコード側（アプリ）の著作権情報ではなく、**提供元・投稿者・利用条件の記録**である。歌詞本文の著作権は権利者に帰属することをドキュメントに明記する。

## 2. 保持するフィールド

| フィールド | 型 | 内容 | 例（架空のサンプル） |
| --- | --- | --- | --- |
| `provider` | `LyricsProvider` | 提供元 ID（既存の enum をそのまま使う） | `UNISON` |
| `songId` | `String?` | 提供元側の楽曲 ID。Unison は `videoId` を優先（無ければ数値 `id`）。LRCLIB はレコード ID、LRC.RED は ISRC、AMLL は数値 ID、lrcmux は ISRC（あれば） | `"VIDEO_ID_EXAMPLE"` |
| `providerUrl` | `String?` | 提供元の楽曲ページ URL。取得できた場合のみ | `"https://unison.betterlyrics.org/song/VIDEO_ID_EXAMPLE"` |
| `submitter` | `String?` | 投稿者名（Unison は `submitter.displayName`、AMLL は `authorUsernames` 先頭。LRCLIB・LRC.RED・Better Lyrics・lrcmux は投稿者情報なし → `null`） | `"sample_curator"` |
| `submitterUrl` | `String?` | 投稿者プロフィール URL（Unison は `https://unison.betterlyrics.org/curator/<submitter.keyId>`） | `"https://unison.betterlyrics.org/curator/KEY_EXAMPLE"` |
| `fetchedAt` | `Long?`（エポック ms） | 取得日時（キャッシュの `at` と同じでもよい。再取得で更新） | `1700000000000` |
| `licenseStatus` | `LyricsLicenseStatus` | 利用条件の確認状態（下記） | `ATTRIBUTION_REQUIRED` |

### 2-1. `licenseStatus` の値（案）

| 値 | 意味 | 現在の割り当て案 |
| --- | --- | --- |
| `USER_IMPORTED` | 利用者が取り込んだ自分のファイル（LOCAL） | `LOCAL` |
| `ATTRIBUTION_REQUIRED` | 提供元の条件でクレジット／リンク表示が必須（実装で表示していることを前提に記録） | `LRC_RED`, `UNISON` |
| `ATTRIBUTION_RECOMMENDED` | クレジット表示が推奨（必須とまでは確認されていない） | `AMLL`, `BETTER_LYRICS`, `LRCMUX` |
| `NO_ATTRIBUTION_REQUIREMENT_CONFIRMED` | 表示義務の記載は確認範囲で見つからず、API 利用条件（UA 等）は満たしている | `LRCLIB` |
| `UNVERIFIED` | 利用条件・歌詞の権利が未確認 | （v2.2.10 で `QQ_MUSIC`, `NETEASE`, `KUGOU` を削除したため現在割当なし。旧キャッシュ読み戻し用に列挙のみ残存） |
| `UNKNOWN` | 未設定・不明 | 既定値 |

> `licenseStatus` は「利用条件の確認状態」であり、法的な許可証明ではない。監査結果（`docs/LYRICS_AUDIT.md`）の状態と対応させ、条件が変わったらコード（`LyricsProvider` の定義）と監査書を一緒に更新する。

## 3. 提供元ごとの取得可否（2026-12-23 時点のコードと公式ドキュメントに基づく）

| 提供元 | songId | providerUrl | submitter / submitterUrl | 備考 |
| --- | --- | --- | --- | --- |
| LRC.RED | ISRC（検索ヒットの `isrc`） | 曲固有 URL の公式仕様は未確認。`https://lrc.red` トップは既知 | なし（API に投稿者情報なし） | クレジットは `Lyrics by lrc.red` 必須＋トップへのリンク義務。推測で曲 URL を作らず、確認できるまで `providerUrl = null`（UI は `https://lrc.red` の固定リンクで代替可） |
| Unison | `videoId`（優先）/ 数値 `id` | `https://unison.betterlyrics.org/song/<videoId>` | `submitter.displayName` / `https://unison.betterlyrics.org/curator/<submitter.keyId>` | **公式に必須**・期限 2027-02-07。`videoId` が無い場合は URL を作らない |
| Better Lyrics | なし | `https://betterlyrics.org`（トップのみ） | なし | レスポンスに曲 ID・投稿者なし |
| AMLL | 数値 `id` | 楽曲ページの概念なし（`https://amll.dev` 等の固定リンク） | API は `authorUsernames` / `authorIds`（GitHub）を持つ。v2.2.9 で `authorUsernames` 先頭を `submitter`、`https://github.com/<username>` を `submitterUrl` として保持（公式は表示を「強制ではない」） | `authorUsernames` を GitHub プロフィール URL にするかは将来検討。捏造しない |
| QQ Music（Better Lyrics 経由） | — | — | — | **削除済み（v2.2.10）** |
| NetEase | — | — | — | **削除済み（v2.2.10）** |
| LRCLIB | レコード `id` | 曲ページ URL の公式仕様は未確認（`https://lrclib.net` トップのみ） | なし（API に投稿者情報なし） | クレジット義務の記載なし |
| KuGou（Better Lyrics 経由） | — | — | — | **削除済み（v2.2.10）** |
| lrcmux | `track.isrc`（あれば） | `meta.source.url`（元提供元の URL）を `providerUrl` に使えるか検討 | なし | `meta.source.name` をクレジットに反映する案（例：「Lyrics by lrcmux（source: KuGou）」）。`meta.source` は現状パーサーが破棄 |
| LOCAL | なし | なし | なし | ユーザーのファイル |

※ 上記の「なし」「未確認」は推測で埋めない。新たに公式仕様が確認できた場合のみ追加する。

## 4. データモデル案（Kotlin）

既存の `LyricsSong` にメタデータを追加し、既存のコンストラクタ呼び出し（デフォルト引数）を壊さない。

```kotlin
enum class LyricsLicenseStatus {
    USER_IMPORTED,
    ATTRIBUTION_REQUIRED,
    ATTRIBUTION_RECOMMENDED,
    NO_ATTRIBUTION_REQUIREMENT_CONFIRMED,
    UNVERIFIED,
    UNKNOWN
}

data class LyricsMetadata(
    val provider: LyricsProvider,
    val songId: String? = null,
    val providerUrl: String? = null,
    val submitter: String? = null,
    val submitterUrl: String? = null,
    val fetchedAtMs: Long? = null,
    val licenseStatus: LyricsLicenseStatus = LyricsLicenseStatus.UNKNOWN
) {
    /** 表示義務のある帰属情報が揃っているか（Unison など）。 */
    val hasRequiredAttribution: Boolean
        get() = when (provider) {
            LyricsProvider.UNISON -> submitter != null && providerUrl != null
            else -> true
        }
}

data class LyricsSong(
    val synced: List<LyricLine>,
    val plain: String?,
    val instrumental: Boolean,
    val trackName: String = "",
    val artistName: String = "",
    val durationSec: Int = 0,
    val provider: LyricsProvider = LyricsProvider.LRCLIB,
    val metadata: LyricsMetadata = LyricsMetadata(provider = provider)
) {
    // 既存の hasSynced / isEmpty / attributionLabel / attributionRequired は維持
}
```

ポイント：

- `metadata.provider` と `song.provider` が二重になるが、既存コード（`provider` を参照するテスト・キャッシュ・UI）を壊さないため `provider` を残し、`metadata` は追加情報として扱う。将来的に `provider` を `metadata.provider` へ委譲してもよい。
- `fetchedAtMs` はキャッシュ作成時刻（`LyricsCacheEntry.fetchedAtMs`）と別に持てる。再取得時はパーサーが `System.currentTimeMillis()` を入れる（テストでは固定値を注入できるよう引数化）。
- `licenseStatus` は `LyricsProvider` ごとの既定値（上表）から `LyricsMetadata.forProvider(provider)` のようなファクトリで決め、提供元の利用条件が変わったら 1 か所を直す。

## 5. パーサーへの反映案

- `UnisonResponseParser`：
  - `UnisonEntry` に `videoId: String?`, `submitterName: String?`, `submitterKeyId: String?` を追加（`parseSearch` で `item.optString("videoId")`、`item.optJSONObject("submitter")?.optString("displayName")` / `optString("keyId")` を読む）。
  - `parseLyrics`（`/lyrics/{id}`）も同様に `data.submitter` と `data.videoId` を返せるようにオーバーロード／戻り値型の変更を行う。
  - `LyricsProviderClient.unisonSongOf` で `LyricsMetadata(provider = UNISON, songId = videoId ?: id, providerUrl = videoId?.let { "https://unison.betterlyrics.org/song/$it" }, submitter = displayName, submitterUrl = keyId?.let { "https://unison.betterlyrics.org/curator/$it" }, fetchedAtMs = nowMs, licenseStatus = ATTRIBUTION_REQUIRED)` を詰める。`videoId` が null なら `providerUrl` も null（捏造しない）。`id` は数値 ID として保持するが、`/song/<id>` には使わない。
- `LyricsProviderClient.fetchLrcRed`：候補の `isrc` を `songId` に。曲 URL は未確認のため `providerUrl = null`（クレジットの固定リンクは UI 側の `LyricsProvider.LRC_RED.siteUrl` を使う）。
- `LyricsProviderClient.fetchAmll`：`candidate.id` を `songId` に。`AmllResponseParser.parseSearch` が `authorUsernames` を読むようにした場合のみ `submitter` に（未対応なら null）。
- `LyricsProviderClient.fetchLrclib`：`LrclibResponseParser` が `id` を返すようにした場合のみ `songId` に（現状のレスポンスパーサーは `id` を読んでいない）。
- `LyricsProviderClient.fetchNetease`：`candidate.id` を `songId` に。
- `LyricsProviderClient.fetchLrcMux`：`track.isrc` を `songId`、`meta.source.url` を `providerUrl` 候補に（`meta.source.name` は将来のクレジット併記用。ただしリンクを「lrcmux の提供元」と表示するかは要検討）。
- `LyricsRepository.importedLookup`：`LOCAL` の `LyricsMetadata`（`licenseStatus = USER_IMPORTED`、他は null）。
- `LyricsProviderResponseParsers.kt` の各 `LyricsSong(...)` 生成箇所で `metadata = ...` を渡す。渡し忘れは既定値（`UNKNOWN`）になるため、提供元ごとのコンパニオンファクトリ（例：`LyricsProvider.defaultLicenseStatus`）を使う。

## 6. キャッシュ形式の互換案

現行：`LyricsCacheCodec.VERSION = 5`、読める版 `{5}`。JSON 例：

```json
{"v":5,"at":1700000000000,"status":"found","song":{"instrumental":false,"synced":[...],"plain":"","track":"...","artist":"...","duration":180,"provider":"UNISON"}}
```

提案：**v6** で `song.meta`（オブジェクト）を追加する。

```json
{"v":5...,"song":{...,"provider":"UNISON","meta":{"songId":"VIDEO_ID_EXAMPLE","providerUrl":"https://unison.betterlyrics.org/song/VIDEO_ID_EXAMPLE","submitter":"sample_curator","submitterUrl":"https://unison.betterlyrics.org/curator/KEY_EXAMPLE","fetchedAt":1700000000000,"licenseStatus":"ATTRIBUTION_REQUIRED"}}}
```

- 書き込みは v6。読み込みは **v5 と v6 の両方**を受け付ける（`READABLE_VERSIONS = setOf(5, 6)`）。
  - v5 のレコードは `meta` なし → `LyricsMetadata(provider = 保存された provider, licenseStatus = 既定値, 他は null, fetchedAtMs = at)` として読む（**既存キャッシュを捨てない**）。
  - v6 の `meta` に無いフィールドは null のまま。
- 既存の `LyricsCacheEntry.fetchedAtMs` と `isFresh`（Found 30 日／NotFound 3 日）は変えない。
- ただし v5 の Unison キャッシュには `submitter` がないため、**帰属必須の Unison は v5 キャッシュをヒットに使わず再取得する**（または v5 の Unison だけ TTL を短くする）案を検討。`LyricsCacheCodec.isFresh` に「`provider == UNISON && metadata.submitter == null` なら false」を入れると安全（既存キャッシュの大半は影響を受けない）。
- `LyricProviderAvailabilityStore` の `provider_availability.json` は形式変更不要（メタデータは持たない）。

## 7. 画面まで渡す経路

```
LyricsProviderClient.attempt
  → LyricsSong(metadata)
  → LyricsProviderChain.resolveConsensus（採用した song をそのまま返す。metadata 保持）
  → LyricsRepository（メモリ・ディスクキャッシュに保存）
  → LyricsUiState.Ready(song)
  → ScreensaverScreen（readyLyrics）
      ├─ 通常画面: LyricsPanel / MediaSection（attributionLabel 周辺）
      ├─ プレーヤー: PlayerSongTab / PlayerLyricsTab
      ├─ 横向き: ScreensaverLandscape
      └─ ウィジェット: ScreensaverWidgetCard
```

- `LyricsController` は既に `LyricsUiState.Ready(song)` として `LyricsSong` 全体を UI に渡しているため、**データ構造に metadata を追加するだけで UI まで届く**（新規の StateFlow は不要）。
- UI のクレジット表示は現在 `attributionLabel: String` だけを受け取る箇所が多い。共通の `LyricsCredit` composable（例：`provider`, `metadata`, `showAttribution`, `onProviderClick`）を追加し、各画面で使う：
  - 表示テキスト：基本は `provider.attributionLabel`。Unison で `submitter` があれば `Lyrics from Unison · submitted by <submitter>`。
  - リンク：Unison は `providerUrl`（曲ページ）と `submitterUrl`（投稿者プロフィール）。LRC.RED は固定の `https://lrc.red` など、提供元のサイト URL。
  - `attributionRequired` の提供元は設定 OFF でも表示（既存 `LyricsAttribution.isVisibleFor` を継承）。
  - 現在の「クレジットタップで提供元切替シート」を壊さない：リンクは別の小さなリンク要素（またはシート内のリンク行）にする。タッチ領域は 24dp 以上、読み上げラベルを付ける。
  - リンクが `null`（古いキャッシュ・videoId なし）の場合はプレーンテキストだけ表示し、壊れた URL を作らない。

## 8. 移行手順（実装するとき）

1. `LyricsMetadata`・`LyricsLicenseStatus` を `LyricsProvider.kt`（または新規 `LyricsMetadata.kt`）に追加し、`LyricsSong` にデフォルト付きフィールドを追加（既存呼び出しはコンパイル維持）。
2. 提供元ごとの `licenseStatus` 既定値を定義（`docs/LYRICS_AUDIT.md` の要約表と一致させる）。
3. `UnisonResponseParser` の拡張と `LyricsProviderClient.unisonSongOf` のメタデータ設定（最優先）。
4. 他提供元は取れる ID だけ追加（LRC.RED の isrc → songId、LRCLIB のレコード id → songId など）。取れないものは null。
5. `LyricsCacheCodec` を v6 に拡張（v5 読み込み維持）。v5 の Unison を再取得する条件を追加。
6. 共通 `LyricsCredit` composable を作り、各画面のクレジット表示へ適用（Unison の必須クレジット＋リンクを最優先、LRC.RED のリンク義務）。
7. テスト追加（すべて自作の短いサンプル文字列・架空の videoId/keyId を使う。実在曲の歌詞・投稿者名は使わない）：
   - Unison パーサーが `videoId`・`submitter.displayName`・`submitter.keyId` を読むこと
   - metadata がキャッシュ v6 を往復すること、v5 を読むと null メタデータになること
   - `metadataIsStrong` などの既存の合議・選曲テストが壊れないこと
   - クレジット表示（Unison で submitter 名と両リンクが出る／`providerUrl` が null ならリンクを出さない）
8. 既存の歌詞表示・同期・スクロール・背景ボーカルのテストが通ること（開発本家から引き継いだ失敗テストは別途整理）。

## 9. 未解決・確認待ち

- Unison の全レスポンス種別（`/lyrics/search?song=&artist=`、`/lyrics/:id`、`/lyrics?v=`）で `submitter` と `videoId` が必ず返るか、実 API で確認する（公式ドキュメントは「Every lyric response carries both.」）。
- LRC.RED の ISRC から曲ページ URL として公式に使える形式があるか（`https://lrc.red/s/<isrc>` は TTML の直 URL であり、人間向けページかは未確認）。
- AMLL の `authorUsernames` を表示するか（義務ではなく推奨）。
- lrcmux の `meta.source` を「実際の提供元」として表示するか、lrcmux 名義のままでよいか。
- 上記の実装時期：Unison の期限 2027-02-07 から逆算し、2027 年 1 月中の実装・検証を目標にする案。間に合わない場合は公開版で Unison を既定 OFF にする。


## 10. v2.2.9 実装状況（2026-12-23）

### 実装したもの
- `lyrics/LyricsMetadata.kt` に `LyricsLicenseStatus` と `LyricsMetadata`（`provider`, `songId`, `providerUrl`, `submitter`, `submitterUrl`, `sourceName`, `fetchedAtMs`, `licenseStatus`）を追加し、`LyricsSong.metadata` として全生成箇所で使えるようにした（既定は `LyricsMetadata.forProvider(provider)`）。`LyricsSong.attributionLabel` は `metadata.attributionText` を返し、Unison は `Lyrics from Unison · submitted by <displayName>` になる。
- パーサー：
  - `UnisonResponseParser`：`UnisonEntry` に `videoId` / `submitterName` / `submitterKeyId` を追加。`/lyrics/{id}` 用に `parseLyricsDetail`（`UnisonDetail`）を追加し、`parseLyrics` は従来の `Pair<String,String>` を返すラッパーにした。`LyricsProviderClient.unisonSongOf` で `providerUrl = https://unison.betterlyrics.org/song/<videoId>`、`submitterUrl = https://unison.betterlyrics.org/curator/<keyId>` を組み立てる（`videoId` / `keyId` が無ければ `null`）。
  - `AmllResponseParser.parseSearch`：`authorUsernames` の先頭を `LyricsCandidate.submitter` に入れ、`LyricsProviderClient.fetchAmll` で `submitter` / `submitterUrl = https://github.com/<username>` として保存。
  - `LrcMuxResponseParser.parse`：`meta.source.name/url` と `track.isrc` をメタデータに保存。
  - `LyricsProviderClient.fetchLrcRed`：ISRC を `songId` に保存（`providerUrl` は未確認のため `null`）。`fetchNetease`：曲 ID を `songId` に保存。`LrclibResponseParser`：レコード `id` を `songId` に保存。
  - 取得日時 `fetchedAtMs` は `LyricsProviderClient`（`nowMs` 注入可）または `attempt` 後の `stampFetchedAt` で付与。
- キャッシュ：`LyricsCacheCodec.VERSION = 6`、`READABLE_VERSIONS = setOf(5, 6)`。`song.meta` を追加（値の無い項目は書かない）。v5 は `meta` なしとして `LyricsMetadata.forProvider(provider, fetchedAtMs = at)` で読む。`isFresh` で `UNISON` かつ `submitter` が空のエントリはヒットにしない（v5 の Unison キャッシュは取り直す）。
- UI：`LyricsAttribution.linksFor(song)`（インラインリンク）と `LyricsAttribution.sheetLinksFor(song)`（シート内リンク）を追加。`LyricsAttributionText` は `links: List<AttributionLink>` を受け取り、`LinkAnnotation.Url` でクレジット内の該当文字をリンクにする（タップは `rememberUrlOpener()` で `FLAG_ACTIVITY_NEW_TASK` 付きで開く）。`LyricProviderSheet` に「表示中の歌詞」の帰属表示とリンクボタン（Unison：曲ページ／投稿者、LRC.RED：lrc.red、lrcmux：元提供元／lrcmux、その他：出典）を追加。`ScreensaverScreen` が `readyLyrics` の `LyricsSong` からラベルとリンクを作り、`MediaSection` / `LyricsPanel` / `PlayerLyricsInfo`（`PlayerSongTab`・`PlayerLyricsTab`）/ `ScreensaverLandscape` / `ScreensaverWidgetCard` へ渡す。従来どおりクレジットのタップで提供元切替シートが開く（リンク部分のタップだけがブラウザを開く）。
- 提供元の既定：`LyricsProvider.OPT_IN_PROVIDERS = setOf(QQ_MUSIC, NETEASE, KUGOU)` を追加し、`DEFAULT_ORDER`（既定ON）と `ALL_ORDER`（設定一覧用の全9件）を分けた。`parseOrder(null)` は `ALL_ORDER`、`parseEnabled(null)` は `DEFAULT_ORDER.toSet()`。旧キー `lyricsEnabledProviders` からの移行は `LyricsPreferencesStorage` の `lyricsEnabledProvidersV2` と `LayoutDetailCodec` v2 で一度だけ行う。

### 未実装・残る確認事項
- Unison の ETag / `If-None-Match`（304 再検証）。現状は30日TTLのローカルキャッシュのみ。
- LRC.RED の ISRC ベース曲ページ URL（公式仕様が未確認のため `providerUrl` は `null` のまま、サイトトップへのリンクのみ）。
- 公開ビルドの UA 連絡先メール（`LYRICS_CONTACT_EMAIL`）を誰のアドレスにするか。
- 公開時のライセンス（Unison のオープンソース条件：OSI 承認ライセンス・全ソース公開・歌詞無料）。
- Better Lyrics / AMLL / lrcmux の元データ・歌詞本文の権利（監査のとおり未確認）。情報表示のみで権利の許諾ではない。
- 実機での戻る操作・リンクタップ・キャッシュ移行の確認（方針によりテスト・lint・実機確認は省略、ユーザー側で確認）。

## 11. v2.2.10 実装状況（2026-12-23）

- **提供元の削除**：QQ Music / NetEase Cloud Music / KuGou を `LyricsProvider` enum から削除。v2.2.9 の `OPT_IN_PROVIDERS` / `defaultOff` / `riskCaution` は廃止し、`ALL_ORDER` = `DEFAULT_ORDER` = `SELECTABLE_ORDER`（6件：LRC_RED / AMLL / BETTER_LYRICS / UNISON / LRCLIB / LRCMUX）。`LEGACY_PROVIDERS` は `[LRC_RED, LRCLIB]`。
- **メタデータの互換**：`LyricsMetadata.licenseStatusOf` から削除済み3提供元の分岐を削除（`UNVERIFIED` は列挙のみ残す）。旧設定・旧レイアウト保存値の削除済み ID は `LyricsProviderSettings.parseEnabled` / `parseOrder` が知らない名前として読み飛ばす。旧歌詞キャッシュは `LyricsProviderSettings.parseProviderOrNull` が `null` を返して読み捨てる。`provider_availability.json` の削除済み提供元の行も読み込み時に無視。
- **2行クレジット**：`LyricsMetadata.submitterAttributionLine`（`submitted by <投稿者>`、投稿者が無ければ `null`）、`LyricsAttribution.creditStackFor(song)`（`LyricsCreditStack`：上段 submitterLine + submitterLinks、下段 providerLine + providerLinks）、`LyricsAttributionStack` composable を追加。`PlayerLyricsInfo.attributionStack`（既定 null 時は従来のラベルから下段のみ生成）を `ScreensaverScreen` から渡す。`PlayerMiniHeader`（縦画面歌詞タブ・横画面の通知あり時）と横画面歌詞タブの大ジャケット表示（`LYRICS_CREDIT_BLOCK_DP = 30dp` の別行）に配置。`PlayerSongInfo` からはインラインクレジット表示を削除。
- **残る確認事項**：上記「10. 未実装・残る確認事項」のうち、Unison の ETag・LRC.RED の連絡先メール・公開時ライセンスは **v2.3.0 で対応済み**（「12. v2.3.0 実装状況」参照）。他提供元の歌詞本文の権利は継続。

## 12. v2.3.0 実装状況（2026-12-24）

### Unison の ETag / `If-None-Match` / `304 Not Modified`
- `LyricsMetadata` に `etag: String?` を追加した。Unison の応答ヘッダー `ETag` を前後の空白だけ除いて保存する（弱い ETag `W/"..."` はそのまま）。
- 歌詞キャッシュを **v7** にした（`song.meta.etag`）。読み込みは **v5・v6・v7**（既存キャッシュはそのまま読める。v5・v6 は `etag = null`）。
- `LyricsRepository` は期限切れ（TTL 外）の Unison キャッシュが ETag を持っていれば、それを取得時の再検証ヒントとして渡す（`staleUnisonSong` → `LyricsDiagnosedLookup.resolve(..., cachedUnison)` → `LyricsProviderClient.attempt(..., cached)`）。
- `LyricsProviderClient.fetchUnison`：
  - 保存済みの ETag があれば、動画 ID で `GET /lyrics?v=<videoId>` に `If-None-Match` を付けて再検証する。
  - **304 Not Modified**：保存済みの歌詞本文とメタデータ（投稿者・曲ページ・ETag など）を維持し、`metadata.fetchedAtMs` だけ新しくする。リポジトリが新しい日時でキャッシュを書き直すので TTL も更新される。
  - **200 OK**：新しい歌詞と ETag に更新する（応答に無い帰属情報は保存済みの値を残す）。
  - 404 は検索へフォールバックする。検索・`/lyrics/{id}` のリクエストにも同じ ETag で `If-None-Match` を付け、同じ候補で 304 が返れば保存済みを再利用する。
  - `LyricsHttpResponse.etag()` でヘッダー（大文字小文字無視）を引き、`LyricsApi.unisonHeaders(etag)` で `If-None-Match` を組み立てる。

### lrcmux の KuGou 等由来の除外
- `LrcMuxResponseParser.sourceOf` と `excludedSourceLabel` を追加し、応答の `meta.source`（`id` / `name` / `url`）が KuGou（`kugou` / `酷狗` / `kugou.com` など）または削除済みの QQ Music・NetEase 相当（`qq` / `qqmusic` / `y.qq.com`、`netease` / `163` / `music.163.com` / `网易` など）を示す場合は、`parse` が null を返し、`fetchLrcMux` は「…由来のため除外」の診断ステップを付けて `NotFound` として次の提供元へ回す。Deezer・YouTube Music は通す。
- `LyricsCacheCodec.decode` と `isFresh` で、LRCMUX のキャッシュに KuGou 等の由来（`sourceName` / `providerUrl`）が記録されていれば読み捨て／ヒットに使わない。

### テスト
- 旧仕様のテスト（`LyricsProviderSettingsTest`・`LyricsDiagnosticsTest`・`LyricsCacheCodecTest`）を現行仕様（6提供元・厳格な候補判定・キャッシュ v7）に更新し、`ChargeClockV230LyricsTest`（lrcmux 由来除外と Unison ETag の回帰テスト）を追加した。歌詞パッケージは 243 件すべてパス。lint・実機確認はユーザー方針により未実行。
