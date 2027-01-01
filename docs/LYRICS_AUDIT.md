# 歌詞提供元 全経路監査（LYRICS_AUDIT）

- 監査日（確認日）：**2026-12-23**
- 対象：リポジトリ `umeonigiri10/ChargeClock`（**v2.3.6** 時点の歌詞実装を監査）
- 最終更新：**2027-01-01**（公開版 v1.0.0 の README 整備に合わせ、監査時点の記述のうち実コードと食い違っていた箇所を更新。歌詞実装は6提供元・キャッシュ v7・帰属表示対応のまま）
- 関連コード：`app/src/main/java/com/umeonigiri/chargescreensaver/lyrics/*.kt`、`ui/LyricsAttribution.kt`、`ui/LyricProviderSheet.kt`、`ui/LyricsPanel.kt`、`ui/PlayerSongTab.kt`、`ui/PlayerLyricsTab.kt`、`ui/MediaSection.kt`

> **重要：この監査は法的助言ではありません。**
> 「API で取得できる」ことは「歌詞を自由に再配布できる」ことを意味しません。
> また、**コード（アプリ・サーバー・ライブラリ）のライセンス**と、**取得した歌詞本文の著作権**は別物です。この文書では両者を区別しています。
> 公式の利用規約・ドキュメントで確認できなかった項目は「**未確認**」と明記しています（問題なしとは判断していません）。

---

## 0. 現状の仕組み（全体像）

### 0-1. 提供元の一覧と既定の優先順

`lyrics/LyricsProvider.kt` の `LyricsProvider.DEFAULT_ORDER`（**v2.2.10 時点**）：

1. `LRC_RED`（LRC.RED）
2. `AMLL`（AMLL TTML DB）
3. `BETTER_LYRICS`（Better Lyrics）
4. `UNISON`（Unison）
5. `LRCLIB`（LRCLIB）
6. `LRCMUX`（lrcmux）

> **v2.2.10 で QQ Music（`QQ_MUSIC`）・NetEase Cloud Music（`NETEASE`）・KuGou（`KUGOU`）の3提供元をコードから完全に削除しました**（v2.2.9 では既定 OFF として残していましたが、今回の依頼で取得処理・パーサー・URL・設定項目・シートの選択肢をすべて削除）。旧設定や旧キャッシュに削除済みの名前が残っていても、読み込み時に知らない名前として無視されます（クラッシュしません）。

別枠：`LOCAL`（「自分のファイル」）。利用者が SAF で選んだ `.lrc` / `.ttml` を端末内のアプリ専用領域にコピーして使う。通信しない。

### 0-2. 取得の流れ

1. `ui/ScreensaverScreen.kt` が `LyricsController.bind(...)` を呼ぶ（曲名・アーティスト・再生時間・有効な提供元・mediaId）。
2. `LyricsController` → `LyricsRepository.lookup(request)`（IO スレッド）→ メモリ → ディスクキャッシュ → 無ければ `LyricsDiagnosedLookup.resolve` → `LyricsProviderChain.resolveConsensus`。
3. 各提供元は `LyricsProviderClient.attempt(provider, request)` が担当し、`LyricsApi`（`LyricsHttp.kt`）が URL とヘッダーを組み立て、`UrlConnectionLyricsHttp` が `HttpURLConnection` で GET する。
4. 応答は各パーサー（`LyricsProviderResponseParsers.kt`、`LrclibResponseParser.kt`、`LrcParser.kt`、`TtmlParser.kt`、`LyricsfileParser.kt`）で `LyricsSong`（`LyricsSong.synced: List<LyricLine>` / `plain` / `instrumental` / `trackName` / `artistName` / `durationSec` / `provider`）に変換する（v2.2.10 で NetEase 用の `NeteaseResponseParser`・QQ Music 用の `QrcParser` と `YrcParser.kt` を削除）。
5. v2.1.6 以降は複数提供元の歌詞本文の類似度（4-gram + Jaccard 係数、しきい値 `LyricsConsensus.CORROBORATE_THRESHOLD` = 0.25）による合議で採用を決める。孤立した同期歌詞は曲名・アーティストのメタデータ一致（`LyricsCandidateChooser.metadataIsStrong`）があるときだけ採用。
6. 結果は `LyricsCacheCodec` v7（v2.3.0〜、v5・v6 も読める）で JSON 保存（`cacheDir/lyrics/<sha256(cacheKey)>.json`）。メモリ LRU 16 件。v2.2.10 から削除済み提供元で保存された旧キャッシュは読み捨て、v2.3.0 から KuGou 等の由来で保存された lrcmux の旧キャッシュも読み捨てる。Unison は期限切れキャッシュの ETag で再検証（`If-None-Match` → `304`）する。

### 0-3. User-Agent とヘッダー

`LyricsHttp.kt` の `LyricsApi`：

- `PROJECT_URL = "https://github.com/umeonigiri10/ChargeClock"`
- `CONTACT_EMAIL = BuildConfig.LYRICS_CONTACT_EMAIL`（v2.3.0 から `app/build.gradle.kts` の既定値は公開用アドレス `umeonigiri334@gmail.com`。ビルド時に環境変数 `LYRICS_CONTACT_EMAIL` または Gradle プロパティ `lyricsContactEmail` で差し替え可能。明示的に空を渡すと空）
- 連絡先を入れない UA：`ChargeClock/<version> (https://github.com/umeonigiri10/ChargeClock)`
- 連絡先入りの UA：`ChargeClock/<version> (https://github.com/umeonigiri10/ChargeClock; <CONTACT_EMAIL>)`（連絡先が空なら上と同じ）
- **連絡先入りの UA を送るのはホストが `lrc.red` のときだけ**（`LyricsApi.userAgentForUrl`, `CONTACT_HOSTS = setOf("lrc.red")`）。他の提供元へはメールアドレスを送らない。
- 各リクエストに `Accept: */*`、タイムアウト（接続・読み取りとも 5 秒）、最小リクエスト間隔 250ms、応答本文の上限 2MB（実バイト数でも判定）を共通で適用（`UrlConnectionLyricsHttp`）。

### 0-4. キャッシュ・保存（詳細は第 2 章）

- 歌詞本体：`cacheDir/lyrics/<sha256>.json`（形式 v7、v5・v6 も読める）。Found は 30 日、NotFound は 3 日、Unavailable（通信失敗）は保存しない。
- 提供元の確認状態：`cacheDir/lyrics/provider_availability.json`（AVAILABLE 30 日／NOT_FOUND 3 日／最大 512 件／UNKNOWN は保存しない）。
- 自分の歌詞ファイル：`filesDir/imported_lyrics`（無期限・利用者が削除するまで）。
- このリポジトリには **実際の楽曲歌詞・歌詞キャッシュ・LRC/TTML/YRC ファイルを一切含めていない**。テスト内の歌詞サンプルはすべて自作の短いサンプル文字列に置き換え済み。

### 0-5. 監査結果の要約

| 提供元 | 直接／間接 | 形式 | クレジット義務の有無（確認範囲） | 状態 |
| --- | --- | --- | --- | --- |
| LRC.RED | 直接 API | TTML | **あり**（リンク必須・UA に連絡先） | **OK（v2.2.9 でリンク・v2.3.0 で連絡先メール対応）**（クレジット内の `lrc.red` と提供元シートから https://lrc.red へリンクする導線を追加。UA の連絡先はビルド既定値 `umeonigiri334@gmail.com`） |
| Unison | 直接 API | TTML / LRC / plain | **あり**（Unison リンク＋投稿者名リンク、期限 2027-02-07） | **OK（v2.2.9 で帰属対応・v2.3.0 で ETag 対応）**（`videoId`・`submitter.displayName`・`submitter.keyId` を保持し「Lyrics from Unison · submitted by 名前」＋曲ページ・投稿者プロフィールへのリンクを表示。`ETag` を保存して `If-None-Match` → `304` で再検証。公開時の OSI ライセンスは GPL-3.0-only に確定済み） |
| Better Lyrics | 直接 API | TTML | 推奨（「appreciate a link」） | **未確認**（歌詞の権利・再配布条件の明示なし） |
| AMLL（AMLL TTML DB） | 直接 API | TTML | 推奨（リンク・作者情報は強制ではない） | **問題なし（現状の API 利用範囲）／歌詞権利は未確認** |
| QQ Music | Better Lyrics 経由 | QRC（fallback LRC） | なし（提供元規約上は知的財産・複製等に制限） | **削除済み（v2.2.10）**（非公式ルート・規約上のリスクのためコードごと完全削除） |
| NetEase | 直接（非公式 API） | YRC / LRC / plain | なし（提供元規約上は知的財産・商業利用等に制限） | **削除済み（v2.2.10）**（非公式 API・規約上のリスクのためコードごと完全削除） |
| LRCLIB | 直接 API | LRC / Lyricsfile YAML / plain | 義務の明示なし（UA・レート・Retry-After 等の API 条件あり） | **問題なし**（v2.2.9で 429/503 の `Retry-After` 待機・1回再試行を実装。歌詞権利は利用者責任） |
| KuGou | Better Lyrics 経由 | LRC | なし（提供元規約上は知的財産・商業利用等に制限） | **削除済み（v2.2.10）**（非公式ルート・規約上のリスクのためコードごと完全削除） |
| lrcmux | 直接 API | JSON（words / lines） | なし（API docs に帰属条件の記載なし） | **未確認（歌詞権利）／API 技術面は問題なし**（v2.3.0 で KuGou・QQ Music・NetEase 相当の由来を除外） |

### 0-6. v2.2.9 での対応結果（2026-12-23・この監査の直後に実装）

- **LRC.RED**：クレジット内の `lrc.red` を `https://lrc.red` へリンクし、提供元シートにも「lrc.red を開く」ボタンを追加した（条件2を充足）。条件1の UA 連絡先は v2.3.0 で公開用アドレス `umeonigiri334@gmail.com` をビルド既定値にした（環境変数 `LYRICS_CONTACT_EMAIL` / Gradle プロパティ `lyricsContactEmail` で差し替え可能）。
- **Unison**：`videoId`・`submitter.displayName`・`submitter.keyId` をパースして `LyricsMetadata` に保持し、歌詞クレジットを `Lyrics from Unison · submitted by <displayName>` と表示、`Lyrics from Unison` → `https://unison.betterlyrics.org/song/<videoId>`、投稿者名 → `https://unison.betterlyrics.org/curator/<keyId>` にリンクするようにした（値が無い場合は URL を作らずプレーンテキスト）。キャッシュは v6 に上げ、v5 の Unison キャッシュ（投稿者なし）はヒットに使わず取り直す。ETag / `If-None-Match` は v2.3.0 で実装した（「0-8」参照）。
- **AMLL**：`authorUsernames`（GitHub ユーザー名）を取得し `submitter` / `submitterUrl`（`https://github.com/<username>`）として保持。クレジット表示は従来どおり `Lyrics by AMLL`。
- **lrcmux**：`meta.source{name,url}` と `track.isrc` を保持し、元提供元名があればクレジット内で元提供元 URL にリンク、シートに元提供元と lrcmux のリンクを追加。
- **QQ Music / NetEase / KuGou**：既定OFF・既定の自動取得順から除外（`LyricsProvider.OPT_IN_PROVIDERS`）。設定画面の説明とシートのバッジに「非公式ルート・規約要確認（既定OFF）」「非公式API・規約上リスク高（既定OFF）」と表示。設定でONにしない限り、シートを開いても自動で問い合わせない。旧設定キー（`lyricsEnabledProviders`）とレイアウト保存値（`LayoutDetailCodec` v1）からは一度だけ上記3社を OFF に戻して移行（新しい設定キー `lyricsEnabledProvidersV2` / codec v2）。
- **安定性・運用**：`LyricsRepository.lookup`・`LyricsProviderClient.attempt` に catch-all を追加（`CancellationException` は再送出し、想定外例外は `Unavailable` に倒す）。LRCLIB の 429/503 は `Retry-After`（秒数または RFC1123 日時）を待って1回再試行（上限5秒、長い場合は再試行しない）。設定 →「診断」→「歌詞キャッシュ」に削除ボタン（確認ダイアログ＋削除件数トースト、「自分のファイル」は残す）を追加。
- **キャッシュ v6**：`song.meta` に `songId` / `providerUrl` / `submitter` / `submitterUrl` / `sourceName` / `fetchedAt` / `licenseStatus` を保存。読み込みは v5 と v6 の両方に対応し、v5 はメタデータなしとしてそのまま読む。

### 0-7. v2.2.10 での対応結果（2026-12-23）

- **QQ Music / NetEase / KuGou を完全削除**：ユーザーの依頼（「完全アウトやないか　消しといてくれ」）を受け、v2.2.9 で既定 OFF にしていた3提供元をコードから削除した。`LyricsProvider` の enum 定数（`QQ_MUSIC` / `NETEASE` / `KUGOU`）、`LyricsProviderClient` の取得メソッド、`NeteaseResponseParser`・`QrcParser`・`YrcParser.kt`、`LyricsApi` の URL・ヘッダー、シートの選択肢、設定・診断の文言を削除。残る通信提供元は `LRC_RED` / `AMLL` / `BETTER_LYRICS` / `UNISON` / `LRCLIB` / `LRCMUX` の6つ（＋ `LOCAL`）。`DEFAULT_ORDER` = `ALL_ORDER` = `SELECTABLE_ORDER`（6件、`OPT_IN_PROVIDERS` は廃止）。
- **後方互換**：`LyricsProviderSettings.parseEnabled` / `parseOrder` は知らない名前を無視して読み飛ばすため、旧設定（`lyricsEnabledProvidersV2` / `lyricsEnabledProviders` / レイアウトの `lyricsEnabledProviders`）に削除済みの名前が残っていてもクラッシュしない。旧歌詞キャッシュは `parseProviderOrNull` で削除済み提供元の名前を `null` として扱い、別の提供元として誤表示せず読み捨てる。`provider_availability.json` の削除済み提供元の行も読み込み時に無視する。
- **lrcmux は維持**：lrcmux 自体は削除しない（応答の `meta.source` が `kugou` などを示す場合はあるが、そのまま lrcmux の歌詞として扱う）。
- **歌詞拡大モードの2行クレジット**（UI）：プレーヤーの歌詞タブ（横画面の大ジャケット表示・ミニヘッダー、縦画面のミニヘッダー）で、クレジットを **上段＝`submitted by 投稿者`、下段＝`Lyrics from 提供元`** の2行で表示する `LyricsAttributionStack` を追加（`LyricsAttribution.creditStackFor`）。投稿者が分からない提供元は下段のみ。インラインリンク（投稿者 → プロフィール、提供元 → 曲ページ/サイト）、タップで提供元切り替えシートを開く導線、24dp タッチ領域、編集モード・プレビュー時のタップ保護は維持。横画面の歌詞拡大モードでは `LYRICS_CREDIT_BLOCK_DP`（30dp）の別行に置き、アーティスト名がクレジットに押されて途中で切れる不具合を解消した（`PlayerSongInfo` からインラインクレジットを分離）。 v2.3.5 では配置を見直し、歌詞拡大モード（縦・横）のクレジットを曲名・アーティスト名の横（右側）に置くようにした（曲名・歌手名側は `weight(1f)` で残りいっぱい、クレジット側は `widthIn(max = 行幅の約36%)` で中身の幅だけ（右端揃え）。横画面の大ジャケットの大きさ・位置は v2.3.4 のまま `LYRICS_CREDIT_BLOCK_DP` の高さ予約を維持）。通常画面ではアーティスト名と同じ行の右端（v2.3.6、`weight(1f)` の歌手名＋中身幅・上限45%のクレジット）、ジャケット拡大時（曲タブ）は従来どおりビジュライザーの下。v2.3.7 では歌詞拡大モードのクレジット幅を固定 36% で切るのをやめ、曲名・歌手名の自然な幅を実測して「曲名・歌手名の自然幅を残した残りいっぱい」と「行幅の 58%（`LYRICS_CREDIT_MAX_FRACTION`）」の大きい方を上限にする（`LyricsCreditWidth.maxWidthPx`）。通常画面のクレジット上限も 45% → 58%（`ARTIST_CREDIT_MAX_FRACTION`）。あわせて歌詞の現在行の最大行数を 2 → 3（`LyricsMetrics.CURRENT_MAX_LINES` / 背景ボーカルも 3）にし、2行に収まらない歌詞は3行目まで表示する。 v2.3.8 では、歌詞拡大モードの2行クレジットを曲名・歌手名の横から「歌詞の上」（縦画面はミニヘッダーの下・歌詞エリアの上、横画面は右ペインの歌詞一覧の上、歌詞ブロックと同じ幅 86% に右揃え）へ移し、左ペインに残っていたクレジットの高さ予約（30dp）を廃止して大ジャケットを拡大した（105dp → 135dp）。タップで提供元切り替えシートを開く導線・インラインリンク・24dp タッチ領域は維持。描画幅を計測と同じ px 幅に固定する `lyricExactWidth` と文字帯の `heightIn(min)` で3行目の切れを修正した。 v2.3.9 では、カラオケ描画 `drawSweptLyric` の毎フレームの配列確保をやめ（`SweptDrawScratch`）、浮き上がりの 0.96 以上を静止扱い（`LyricRise.settleProgress`）、動いている文字を近い高さ（0.35px 以内）ごとにまとめ描き（`SweptRunGrouping`）するようにして英語歌詞のカクつきを抑えた。歌詞拡大モードの前後の行も計測・現在行と同じ SemiBold で描き、折り返しを大きい時にそろえている。横画面のジャケット拡大モード（曲タブ）の右ペインは、1行プレビューをやめて歌詞拡大モードと同じ複数行の歌詞表示（`PlayerLyricsViewport` → `PlayerLyricShelfView`）にした。プレーヤーの通知カードだけ影（`playerCardMetrics().elevation`）を 0dp にして、クリップされた影が角丸の切り欠きに黒い四角として残るのを防いでいる。
- テスト・lint・実機確認はユーザー方針により省略（`:app:compileDebugKotlin` と `assembleRelease` / `assembleDebug` の成功と署名一致を確認）。

### 0-8. v2.3.0 での対応結果（2026-12-24）

- **lrcmux の KuGou 由来を除外**：`LrcMuxResponseParser.sourceOf` / `excludedSourceLabel` を追加し、応答の `meta.source`（`id` / `name` / `url`）が KuGou（`kugou` / `酷狗` / `kugou.com` など）と、v2.2.10 で削除した QQ Music・NetEase に相当する由来（`qq` / `qqmusic` / `y.qq.com`、`netease` / `163` / `music.163.com` / `网易` など）を示す場合は採用せず `NotFound` として次の提供元へフォールバックする。Deezer・YouTube Music は通す。旧キャッシュに KuGou 等の由来で保存された lrcmux の結果（`sourceName` / `providerUrl`）も `LyricsCacheCodec.decode` と `isFresh` で読み捨てる。
- **Unison の ETag / `If-None-Match` / `304 Not Modified`**：`LyricsMetadata.etag` を追加し、Unison の応答ヘッダー `ETag`（前後の空白のみ除去、弱い ETag `W/"..."` はそのまま）を保存する。歌詞キャッシュは **v7**（`song.meta.etag`、v5・v6 も読める）。保存済みの ETag がある期限切れキャッシュは、Unison へのリクエスト（動画 ID があれば `GET /lyrics?v=<videoId>`、検索・`/lyrics/{id}` も）に `If-None-Match` を付け、`304` では保存済みの歌詞本文とメタデータを維持して `fetchedAtMs`（TTL）だけ更新して再利用する。`200` では新しい歌詞と ETag に更新する。
- **LRC.RED の連絡先メール**：公開用アドレス `umeonigiri334@gmail.com` を `app/build.gradle.kts` の `LYRICS_CONTACT_EMAIL` 既定値にした。LRC.RED の条件1（UA に連絡先メール）を通常のビルドで満たす。
- **ライセンス確定**：コードライセンスを **GPL-3.0-only** に確定し、`LICENSE` を正式な GNU GPL v3.0 本文に差し替えた（`Copyright (C) 2026 umeonigiri10`）。Unison の OSI 承認ライセンス条件（全ソース公開・歌詞無料）を満たす。歌詞本文・提供元データは対象外。
- **テスト**：`LyricsProviderSettingsTest`・`LyricsDiagnosticsTest`・`LyricsCacheCodecTest` を現行仕様（6提供元・厳格な候補判定・キャッシュ v7）に更新し、lrcmux 由来除外と Unison ETag の回帰テスト（`ChargeClockV230LyricsTest`）を追加した。歌詞パッケージは 243 件すべてパス（lint・実機確認はユーザー方針により未実行）。

---

## 1. 提供元ごとの詳細監査

各提供元について「1) 直接 API か別ライブラリ経由か」「2) 実際のリクエスト先と取得コード」「3) データ形式」「4) クレジット情報の取得可否」「5) 表示・リンク・User-Agent・API キー・アクセス制限」「6) キャッシュ・ローカル保存・再配布」「7) 商用利用・OSS 公開の制限」「8) 利用規約・公式ドキュメント URL と確認日」「9) 条件を満たせない場合の代替案・無効化案」を記載する。

### 1-1. LRC.RED

1. **直接 API か別ライブラリ経由か**：直接 HTTP API（外部ライブラリなし）。
2. **リクエスト先と取得コード**
   - 検索：`https://lrc.red/search.json?q=<曲名 アーティスト>`（`LyricsApi.lrcRedSearchUrl`）
   - 歌詞：`https://lrc.red/s/<isrc>.ttml`（`LyricsApi.lrcRedTtmlUrl`）
   - コード：`LyricsProviderClient.fetchLrcRed` / `LrcRedResponseParser.parseSearch` / `TtmlParser.parse`
   - ヘッダー：`Accept: application/json, text/plain, */*`。UA は連絡先入り（ホスト `lrc.red`）。
3. **データ形式**：検索は JSON（`hits[]`：`isrc`, `title`, `artist`, `duration` など）。歌詞は **TTML**（単語・文節単位のタイミング、`ttm:role="x-bg"` の背景ボーカル、訳詞・よみは現状除外）。アプリは `TtmlParser` で行・単語・背景ボーカルを読む。
4. **クレジット情報の取得可否**：提供元名はコード固定（`Lyrics by lrc.red`、`LyricsProvider.LRC_RED.attributionLabel`）。サイト URL は `https://lrc.red`（`siteUrl`）だが、**曲固有のページ URL は取得していない**（ISRC があるので `https://lrc.red/s/<isrc>` 等を構成できる可能性はあるが、公式に曲ページとしての URL 仕様は未確認）。検索 API に投稿者情報はない。
5. **条件**
   - 公式 API ページ（`https://lrc.red/api`、確認日 2026-12-23）に「Two conditions」：
     1. **Send a `User-Agent` naming your site or app, with a link and an email address to reach you.**（ブラウザのスクリプトは `X-Client-ID` で同じ値を送ってよい。どちらも無い大量アクセスは IP ブロックのおそれ）
     2. **Credit lrc.red. Link back to lrc.red wherever its data is shown.**
   - その他：レート制限あり（ページに数値の明記なし。増枠は api@lrc.red へ問い合わせ）。
   - **現状のコードの状況**：
     - クレジット表示：`LyricsProvider.LRC_RED.attributionRequired = true` で、設定の「提供元を表示」が OFF でも歌詞表示中は必ず `Lyrics by lrc.red` を表示する（`ui/LyricsAttribution.kt` の `isVisibleFor`）。
     - **リンク義務：対応済み（v2.2.9）。** クレジット内の `lrc.red` が `https://lrc.red` へのインラインリンクになり（`LyricsAttribution.linksFor`）、提供元シートにも「lrc.red を開く」リンクを追加した。クレジット自体のタップは従来どおり提供元切り替えシートを開く（`ScreensaverScreen.kt` の `safeAttributionClick`）。
     - **UA の連絡先：** v2.3.0 で公開用アドレス `umeonigiri334@gmail.com` を `app/build.gradle.kts` の `LYRICS_CONTACT_EMAIL` 既定値にした（環境変数／Gradle プロパティで差し替え可能）。通常のビルドでは条件 1 を満たす。
6. **キャッシュ・ローカル保存・再配布**：API ページにキャッシュ・再配布の明示的な記載は確認できず（**未確認**）。アプリは端末内に 30 日（Found）／3 日（NotFound）のキャッシュを保存するが、条件への適合性は未確認。歌詞データの権利・出所（元の権利者）も lrc.red のページ上では明示が確認できず **未確認**。
7. **商用利用・OSS 公開の制限**：「Free for anyone, on two conditions.」とあり、条件 1・2 を守れば利用可と読める。商用・OSS 公開それぞれの明示的な追記は確認できず（**未確認**）。コードのライセンスもサイト上では未確認。
8. **URL と確認日**：`https://lrc.red/api`（確認日 2026-12-23）。
9. **代替案・無効化案**：
   - 修正案：クレジット行または提供元シート内に `lrc.red` へのリンク（`https://lrc.red` または ISRC ベースの URL）を追加し、タップ動作を「提供元切替」と「リンク」で両立させる（例：シート内の提供元名横に外部リンク、または長押し／別アイコン）。公開ビルドでは `LYRICS_CONTACT_EMAIL` を必ず設定する運用にする。
   - 条件を満たせない場合：既定順から外す／既定 OFF にする（`LyricsProvider.DEFAULT_ORDER`・`parseEnabled` の挙動と保存済み設定の互換に注意。既存の設定 OFF を上書きしない）。個別提供元の無効化は設定画面から可能（削除はしない）。
   - **状態：対応済み（v2.2.9 でリンク、v2.3.0 で連絡先メール）**

### 1-2. Unison

1. **直接 API か別ライブラリ経由か**：直接 HTTP API（`unison.betterlyrics.org`、Better Lyrics API ドキュメントの一部として公開）。
2. **リクエスト先と取得コード**
   - 検索：`https://unison.betterlyrics.org/lyrics/search?song=<曲名>&artist=<アーティスト>&duration=<秒>&limit=5`（`LyricsApi.unisonSearchUrl`）。※ドキュメントでは `?q=` は本文なしの候補、`song`+`artist` は完全一致で **フルレコード（本文含む）** を返すと記載。
   - 歌詞本文が無い候補：`https://unison.betterlyrics.org/lyrics/<id>`（`LyricsApi.unisonLyricUrl`）
   - コード：`LyricsProviderClient.fetchUnison` / `unisonSongOf` / `UnisonResponseParser.parseSearch`・`parseLyrics` / `TtmlParser.parse` / `LrcParser.parse`
   - ヘッダー：`Accept: application/json`。UA は連絡先なしの `ChargeClock/<version> (<PROJECT_URL>)`。
3. **データ形式**：`format` は `ttml` / `lrc` / `plain`。`syncType` は `richsync`（単語・音節）／`linesync`／`plain`。アプリは TTML または LRC を同期歌詞として読み、それ以外はプレーン扱い（画面は同期歌詞のみ表示）。
4. **クレジット情報の取得可否**
   - API レスポンスには **`videoId`・`submitter.displayName`・`submitter.keyId`**（および `id`, `isrc`, `album`, `syncType`, `confidence`, `voteCount` 等）が入る。公式ドキュメント：「Every lyric response carries both.」（`submitter.displayName` と `submitter.keyId`）
   - （監査時点の記述）当時は `UnisonResponseParser.UnisonEntry` が `videoId` と `submitter` を破棄していたが、**v2.2.9 で `UnisonResponseParser` が `videoId`・`submitter.displayName`・`submitter.keyId` を読み取り、`LyricsMetadata`（`songId` / `providerUrl` / `submitter` / `submitterUrl`）に保持**するよう実装済み。
   - クレジットは `Lyrics from Unison` → `https://unison.betterlyrics.org/song/<videoId>`、投稿者名 → `https://unison.betterlyrics.org/curator/<submitter.keyId>` のインラインリンクとして表示し、提供元シートからも開ける（`LyricsAttribution.linksFor` / `sheetLinksFor`）。値が無い場合は URL を作らずテキストのみ表示する。`LyricsProvider.UNISON.siteUrl` の固定値は使わない。
5. **条件**（公式ドキュメント `https://docs.betterlyrics.org/unison`・`https://unison.betterlyrics.org/docs`・`https://github.com/better-lyrics/unison`、確認日 2026-12-23）
   - **帰属表示（必須）**：Unison の歌詞を表示するアプリは、**Unison と投稿者の両方**をクレジットする必要がある。歌詞の末尾に置くか、常時見える場所／フッター／クレジット行で可（設定画面や About だけでは NG）。
   - API 利用時：`Lyrics from Unison` を **`https://unison.betterlyrics.org/song/<videoId>`** へリンク、投稿者の **`submitter.displayName`** を **`https://unison.betterlyrics.org/curator/<submitter.keyId>`** へリンクする。
   - **期限：2027 年 2 月 7 日**（公式ドキュメント・GitHub README に「Apps integrating Unison have until 7 February 2027 to add it.」と明記）。期限後、帰属を表示しないアプリは API アクセスを失う可能性がある（公式表現："may lose access to the API"）。※推測ではなく上記 URL の記載による。
   - レート制限：600 リクエスト/分/IP（超えると 429）。
   - API キー・サインイン：不要。
   - User-Agent の必須要件：確認したドキュメントには記載なし。
   - キャッシュ：ドキュメント「Keep the lyrics you fetch and check them before you download again.」— `GET /lyrics` は `ETag` を返すので保存し、`If-None-Match` で再検証（304 なら保存済みを使う）することを推奨。**v2.3.0 で実装済み**：`ETag` を保存（キャッシュ v7）し、期限切れキャッシュは `If-None-Match` で再検証、`304` なら歌詞本文とメタデータを維持して TTL だけ更新する。
   - 利用者・用途の制限（Who can use Unison）：利用できるのは、①個人（自分用、または販売しないプロジェクト用）、②非営利・学校・図書館・公共団体、③オープンソースプロジェクト（フルソースが **OSI 承認ライセンス** で公開され、Unison 歌詞が**すべてのアプリ利用者に無料**であること。有料ティアがあっても可）。**企業・事業者は不可（無料製品でも不可。2026-11-13 から適用）**。
   - データのライセンス：**Unison Community License 1.0**（API とデータベースダンプ。2026-11-13 より前に公開されたダンプは ODbL 1.0 のまま）。ソースコードは AGPL-3.0。
   - Unison は歌詞を所有しない（作詞家・出版社が権利を持つ）。権利者の削除要請窓口 `unison-takedown@boidu.dev`。
6. **キャッシュ・ローカル保存・再配布**：クライアント側のローカル保存は上記のとおり推奨（ETag 併用）。キャッシュを使うこと自体は条件に反しないと読める。API 経由のデータは Unison Community License 1.0 の下で利用（帰属必須・利用者条件あり）。**歌詞本文の著作権は権利者にあり、再配布の許諾を Unison が与えているわけではない**。
7. **商用利用・OSS 公開の制限**：事業者は利用不可（無料でも）。OSS プロジェクトは「全ソースが OSI 承認ライセンスで公開＋Unison 歌詞が全ユーザー無料」なら可（有料ティア可）。個人利用は可。
   - **ChargeClock への影響**：**v2.3.0 でコードライセンスを GPL-3.0-only（OSI 承認）に確定済み**。公開時は全ソース公開・Unison 歌詞無料の条件を維持する。非公開・個人利用の範囲なら「a person, for yourself or for a project you do not sell」に当たる。
8. **URL と確認日**：
   - `https://docs.betterlyrics.org/unison`
   - `https://unison.betterlyrics.org/docs`
   - `https://github.com/better-lyrics/unison`
   - `https://unison.betterlyrics.org/downloads`（Unison Community License 1.0 の記載）
   - 確認日：2026-12-23（2027-02-07 の期限・Attribution の文言を上記ページで再確認）
9. **代替案・無効化案**：詳細な修正案は第 3 章（Unison 重点確認）と `docs/LYRICS_METADATA_DESIGN.md`。期限までに対応できない、または公開時のライセンス方針が Unison の条件（OSI 承認・全ソース公開・歌詞無料）に合わない場合は、**Unison を既定順から外し、既定 OFF にする**（`DEFAULT_ORDER`/`parseEnabled` の互換に注意。設定から手動で ON にできる仕組みは残す）。勝手な削除はしない。
   - **状態：対応済み（v2.2.9 で帰属表示・v2.3.0 で ETag 再検証と GPL-3.0-only 確定）**

### 1-3. Better Lyrics

1. **直接 API か別ライブラリ経由か**：直接 HTTP API（`api.betterlyrics.org`）。Better Lyrics 拡張機能・サーバーのコードは組み込んでいない。
2. **リクエスト先と取得コード**
   - `https://api.betterlyrics.org/getLyrics?s=<曲名>&a=<アーティスト>&d=<秒>`（`LyricsApi.betterLyricsUrl` → `betterLyricsPathUrl`）
   - コード：`LyricsProviderClient.fetchBetterLyrics` / `BetterLyricsResponseParser.parseTtml` / `TtmlParser.parse`
   - ヘッダー：`Accept: application/json`。UA 連絡先なし。
   - ドキュメント推奨は `s/a/al/d` の 4 つすべて（`al` = アルバム名）。**アプリはアルバム名を持たないため `al` を送っていない**（レスポンスはキャッシュミスしやすくなり 401 になりうる）。
3. **データ形式**：JSON `{"ttml": "<?xml ...><tt ...>"}`（**TTML**、音節レベルのタイミング）。
4. **クレジット情報の取得可否**：レスポンスは `ttml` のみで、投稿者・曲ページ等のクレジット情報はない。提供元名はコード固定（`Lyrics by Better Lyrics`）、サイト `https://betterlyrics.org` の定数のみ。
5. **条件**
   - API キー：キャッシュ済みの応答はキー不要。キャッシュミス時は 401（API キー必須）、負荷時は 429。アプリは 401/429 をエラーにせず静かにスキップし次の提供元へ回す（`UNCERTAIN_API_KEY` / `UNCERTAIN_RATE_LIMIT` を付与）。
   - レート制限：2 段階のレート制限、キャッシュヒットは制限下でも返すと記載。具体値は未確認。
   - User-Agent 等の必須要件：ドキュメントに明示なし。
   - 帰属：「If your project uses this API, we'd appreciate a link to Better Lyrics.」（努力目標。必須とは書かれていない）。
   - ドキュメント末尾：「© 2026 Better Lyrics. All rights reserved.」
6. **キャッシュ・ローカル保存・再配布**：サーバー側で激しくキャッシュしているとの記載。**クライアント側のローカル保存・再配布の条件は確認できず（未確認）**。アプリは 30 日キャッシュを保存する。歌詞の権利・再配布可否は未確認。
7. **商用利用・OSS 公開**：API の商用利用に関する明示的記載は確認できず（**未確認**）。Better Lyrics の拡張機能・API リポジトリのコードは GPL-3.0（GitHub：`better-lyrics/better-lyrics`、`better-lyrics/api`）。ただし API を HTTP で呼ぶだけなので、GPL コードの配布には当たらない。README に「Lyrics and other content may belong to third parties.」とあり、歌詞は第三者に帰属しうる。
8. **URL と確認日**：`https://docs.betterlyrics.org/`、`https://github.com/better-lyrics/api`、`https://github.com/better-lyrics/better-lyrics`（確認日 2026-12-23）。
9. **代替案・無効化案**：キャッシュヒットのみの利用は現状のまま可（キーなし）。規約上の問題が明示された場合・API キー要件が厳しくなった場合は既定順から外す／既定 OFF。`al` 未送信によるヒット率低下は、将来アルバム名を MediaMetadata から取得して渡す改善が可能。**状態：未確認（歌詞権利・再配布条件）**。

### 1-4. AMLL（AMLL TTML DB）

1. **直接 API か別ライブラリ経由か**：直接 HTTP API（`api.amll.dev`）。**AMLL 本体（`applemusic-like-lyrics` のライブラリ・アプリ）は組み込んでいない**（Gradle 依存にも含まれない。TTML の読み取りは ChargeClock 側の `TtmlParser` の独自実装）。
2. **リクエスト先と取得コード**
   - 検索：`https://api.amll.dev/v1/lyrics/search?musicName=<曲名>&artistName=<アーティスト>`（`LyricsApi.amllSearchUrl`。アーティスト付きで 0 件なら `artistName` なしで再検索）
   - 取得：`https://api.amll.dev/v1/lyrics/get?id=<id>`（`LyricsApi.amllLyricUrl`）
   - コード：`LyricsProviderClient.fetchAmll` / `AmllResponseParser.parseSearch`・`parseLyrics` / `TtmlParser.parse`
   - ヘッダー：`Accept: application/json`。UA 連絡先なし。
3. **データ形式**：JSON。検索 `data.items[]`（`id`, `musicNames[]`, `artistNames[]`, `albumNames[]`, `ncmMusicIds[]`, `qqMusicIds[]`, `appleMusicIds[]`, `spotifyIds[]`, `isrcs[]` 等）。取得 `data.lyrics` に **TTML**（`format: "ttml"`）。`x-translation`（訳詞）・`x-roman`（よみ）はアプリが除外、`ttm:role="x-bg"` の背景ボーカルは保持。
4. **クレジット情報の取得可否**：API の `SongItem` には **`authorIds`（TTML 投稿者の GitHub ID）・`authorUsernames`（GitHub ユーザー名）** があり、v2.2.9 で `authorUsernames` を取得して `submitter` / `submitterUrl`（`https://github.com/<username>`）として保持し、`submitted by ...` としてクレジット表示している。曲固有の「楽曲ページ」という概念はなく、`amll.dev` や DB リポジトリへのリンクが考えられる。DB の README は「使用する際にリポジトリへのリンクや説明、または各歌詞ファイルの作者情報を表示すると嬉しい（強制ではない）」としている。
5. **条件**
   - 認証・API キー不要。CORS 全許可。
   - レート制限：平均 50 リクエスト/秒/IP、超えると 429（デバウンス・スロットリング・指数バックオフ推奨）。
   - User-Agent の必須要件：確認したドキュメントに記載なし。
   - キャッシュ推奨：`id` または `filename` で取得した歌詞は不変なので **長期キャッシュを推奨**。検索（曲名・アーティスト）やプラットフォーム ID の結果は更新されうるため短い TTL を推奨。
6. **キャッシュ・ローカル保存・再配布**：上記のとおり長期キャッシュ推奨。DB のライセンス：**リポジトリの LICENSE は CC0 1.0** だが、README に「**外来データ部分は原データ提供元の共有協議に従う。投稿者自作部分は CC0 1.0**」とある。つまり **歌詞本文は元のプラットフォーム・権利者の権利が残る**（CC0 は主に投稿者のタイミング等の貢献部分）。再配布時は歌詞本文の権利に注意。
7. **商用利用・OSS 公開**：API/DB に商用禁止の記載は確認範囲ではない（**未確認**）。AMLL 本体アプリ・コアライブラリは **AGPL-3.0-only**（`package.json` の誤記も 2026-05 に AGPL-3.0-only へ訂正済み）。API サーバー `amll-ttml-api` は MIT/Apache-2.0 のデュアル。**ChargeClock は AMLL 本体のコードを一切含まないため、AMLL 由来の AGPL 義務は現時点で発生しない**（詳細は `docs/LICENSES_AUDIT.md`）。
8. **URL と確認日**：
   - `https://amll.dev/en/reference/http-api/overview.html`
   - `https://amll.dev/en/reference/http-api/native.html`
   - `https://github.com/amll-dev/amll-ttml-db`（CC0 1.0、外来データは原提供元に従う）
   - `https://github.com/amll-dev/amll-ttml-api`（MIT/Apache-2.0）
   - `https://github.com/amll-dev/applemusic-like-lyrics`（AGPL-3.0-only）
   - 確認日：2026-12-23
9. **代替案・無効化案**：API 仕様変更・停止時は設定 OFF／既定順から外す。作者クレジット（`authorUsernames`）は v2.2.9 で表示済み。DB へのリンクは未実装（任意）。**状態：問題なし（現状の API 利用範囲）／歌詞本文の権利は未確認**。

### 1-5. QQ Music（Better Lyrics 経由）

> **v2.2.10 で削除済み**（以下の内容は削除前の監査記録）。

1. **直接 API か別ライブラリ経由か**：**Better Lyrics API 経由**（`api.betterlyrics.org/qq/getLyrics`）。QQ Music 本体の API には直接アクセスしていない。
2. **リクエスト先と取得コード**
   - `https://api.betterlyrics.org/qq/getLyrics?s=<曲名>&a=<アーティスト>&d=<秒>`（`LyricsApi.qqMusicUrl`）
   - コード：`LyricsProviderClient.fetchQqMusic` / `BetterLyricsResponseParser.parseLyrics`・`extractQrcContent` / `QrcParser.parse` / `LrcParser.parse`（フォールバック）
   - ヘッダー：`Accept: application/json`。401/429 は静かにスキップ。
3. **データ形式**：応答 JSON の `lyrics` に `<?xml ...><QrcInfos>...<Lyric_1 LyricContent="..."/>` 形式の **QRC**（単語同期、`[行開始ms,長さms](単語開始ms,長さms)単語...`）。QRC がなく LRC 形式なら行同期として読む。
4. **クレジット情報の取得可否**：レスポンスの `provider: "qq"` 程度。QQ Music 側の曲ページ URL・投稿者名は取得しない。提供元名はコード固定（`Lyrics by QQ Music`）、`siteUrl = https://y.qq.com` の定数のみ。
5. **条件**
   - Better Lyrics API 側の条件は 1-3 と同じ（キャッシュヒットはキー不要、401/429 スキップ）。
   - **QQ Music / テンセント側の規約**（公式ページで確認）：
     - 《QQ音乐服务许可协议》第 3.1 条：本ソフトの利用許諾は個人・非譲渡・非独占で、**非商業目的**の単一终端でのインストール・使用に限る。明示的に許諾されていない権利はテンセントに留保。
     - 第 3.6.3 条：テンセントが知的財産権を持つ内容の使用・賃貸・貸与・複製・改変・リンク・转载・彙編・発表・出版・ミラーサイト運営等を禁止（書面許諾なし）。
     - 第 6.1 条・6.4 条：コンテンツの知的財産権はテンセント（第三者の権利を除く）。書面許諾なく使用・衍生作品の作成を禁止。
     - 《QQ音乐付费会员服务协议》1.7 条：QQ 音乐の一切の情報内容（文字・データ等）の知的財産権はテンセント。商業利用は書面同意が必要。
     - 《TME服务协议》4.1 条：個人の非商業利用のみ。10.4 条：書面許可なく複製・リンク・转载・ミラー等禁止。11.4 条：権利者の書面許可なく使用・衍生作品作成を禁止。
   - **QQ Music の公式な歌詞 API の提供は確認できなかった**（未確認）。QRC データの取得・表示・キャッシュ・再配布の許諾は確認できず（未確認）。
6. **キャッシュ・ローカル保存・再配布**：Better Lyrics API 側・QQ 側とも、クライアントキャッシュや再配布を明示的に許諾する記載は確認できず（**未確認**）。アプリは 30 日キャッシュを保存。
7. **商用利用・OSS 公開**：QQ Music 規約上、商業利用は書面同意が必要／禁止。OSS としてコードを公開すること自体は歌詞の再配布ではないが、公開アプリで QQ Music 歌詞を表示・キャッシュすることの権利は確認できない。**公開前の権利確認が必要**。
8. **URL と確認日**：
   - `https://y.qq.com/y/static/protocol/car_service.html`（QQ音乐服务许可协议）
   - `https://y.qq.com/msa/462/service_terms_new.html`（QQ音乐付费会员服务协议）
   - `https://www.tencentmusic.com/zh-cn/protocol.html`（TME 服务协议）
   - `https://docs.betterlyrics.org/`（Better Lyrics API）
   - 確認日：2026-12-23
9. **代替案・無効化案**：公開版では **既定 OFF または提供元から除外** を検討（現段階では監査結果の提示のみで削除はしない）。代替は権利が比較的明確な LRCLIB・AMLL・自分のファイル等。**状態：削除済み（v2.2.10 でコードから完全削除）**。

### 1-6. NetEase Cloud Music

> **v2.2.10 で削除済み**（以下の内容は削除前の監査記録）。

1. **直接 API か別ライブラリ経由か**：**直接 HTTP**（`music.163.com` の非公式 Web API エンドポイント）。公式ドキュメント・公式 SDK は確認できず。
2. **リクエスト先と取得コード**
   - 検索：`https://music.163.com/api/search/get?s=<曲名 アーティスト>&type=1&limit=10`（`LyricsApi.neteaseSearchUrl`）
   - 歌詞：`https://music.163.com/api/song/lyric?id=<songId>&lv=1&yv=1&tv=0`（`LyricsApi.neteaseLyricUrl`）
   - ヘッダー：`Referer: https://music.163.com/`、`Accept: application/json`（Referer が無いと弾かれることがある）。
   - コード：`LyricsProviderClient.fetchNetease` / `NeteaseResponseParser.parseSearch`・`parseLyric` / `YrcParser.parse` / `LrcParser.parse`
3. **データ形式**：JSON。`yrc.lyric`（**YRC**：`[行開始ms,長さms](単語開始ms,長さms,...)単語...` の単語同期）、`lrc.lyric`（**LRC** 行同期）、`nolyric` / `uncollected` フラグ、プレーン歌詞。アプリは YRC → LRC → プレーン → インストの順。
4. **クレジット情報の取得可否**：検索結果に曲 ID・曲名・アーティスト・長さはあるが、投稿者・クレジット情報はない。`LyricsSong` に曲 ID は保存していない。`siteUrl = https://music.163.com` の定数のみ。
5. **条件**
   - API キーなし・認証なし。公式の利用条件・レート制限の公開情報なし（**未確認**）。
   - **NetEase の利用規約**（《音乐服务条款》2023-11-01 施行、確認）：
     - 第 7 条：用户は网易公司の同意なく本サービスを販売その他の商業用途に利用してはならない（商業利用は書面通知と明確な許諾が必要）。
     - 第 8.5 条(1)：网易が開発・許諾・認可していない第三者互換ソフト・システムで本サービスにログイン・利用する行為を禁止。同(4)：情報等について、許可なく使用・賃貸・複製・改変・リンク・转载・彙編・発表・出版・ミラーサイト・衍生作品等を行うことを禁止。同(5)：メモリ上のデータやクライアント・サーバー間の通信データの複製・改変を禁止。
     - 第 10 条：コンテンツ（音頻、歌詞等の文字表述を含む）の知的財産権は网易公司に帰属。書面同意なく営利・非営利を問わず複製・再現・派生物の作成等を禁止。
     - 参考：2024 年 1 月、网易雲音楽が類似の非公式 API プロジェクト（NeteaseCloudMusicApi）へ法的通知を送付し、内容の削除等を求めたと報じられた（報道ベース：https://www.landian.news/archives/101953.html）。
6. **キャッシュ・ローカル保存・再配布**：規約上、許可なく複製・保存・再配布することが制限されていると読める（第 8.5 条・第 10 条）。**キャッシュの許諾は未確認**。
7. **商用利用・OSS 公開**：規約上、商業利用は禁止（第 7 条）。非商業でも、公開アプリでの歌詞表示・キャッシュの権利根拠は未確認。非公式 API 自体の利用継続リスクもあり（ブロック・法的通知の前例）。
8. **URL と確認日**：
   - `https://y.music.163.com/g/yida/6f6572a0d6cb4254b2d445507158e11f`（音乐服务条款、施行 2023-11-01）
   - `https://music.163.com/`
   - 確認日：2026-12-23
9. **代替案・無効化案**：公開版では **既定 OFF または提供元から除外** を強く推奨（監査提示の段階では削除しない）。代替：LRCLIB・AMLL・lrcmux（ただし lrcmux も権利面は未確認）・自分のファイル。**状態：削除済み（v2.2.10 でコードから完全削除）**。

### 1-7. KuGou

> **v2.2.10 で削除済み**（以下の内容は削除前の監査記録）。

1. **直接 API か別ライブラリ経由か**：**Better Lyrics API 経由**（`api.betterlyrics.org/kugou/getLyrics`）。KuGou 本体への直接アクセスなし。
2. **リクエスト先と取得コード**
   - `https://api.betterlyrics.org/kugou/getLyrics?s=<曲名>&a=<アーティスト>&d=<秒>`（`LyricsApi.kugouUrl`）
   - コード：`LyricsProviderClient.fetchKugou` / `BetterLyricsResponseParser.parseLyrics` / `LrcParser.parse`
   - ヘッダー：`Accept: application/json`。401/429 は静かにスキップ。
3. **データ形式**：JSON `{"lyrics":"[00:01.67]...", "provider":"kugou"}`（**LRC** 行同期）。
4. **クレジット情報の取得可否**：`provider:"kugou"` 程度。投稿者・曲ページ等なし。`siteUrl = https://www.kugou.com` の定数のみ。
5. **条件**
   - Better Lyrics API 側は 1-3 と同じ。
   - **Kugou の利用規約**（《酷狗用户服务协议》、確認）：
     - 5.1.3 条：ソフトは個人の非商業利用のみ。商業目的のインストール・使用・運行を禁止。
     - 5.1.5 条(3)：酷狗公司または関連会社が知的財産権を持つ内容の使用・賃貸・貸与・複製・改変・リンク・转载・彙編・発表・出版・ミラーサイト等を禁止（書面許可・法律の許容を除く）。同(4)(6)：非許諾の第三者ツール等の利用・制作・配布を禁止。
     - 6.1 条(5)(6)：書面許諾なく本ソフト・サービスやリンクの販売・貸与・配布・転許諾、商業利用・営利活動を禁止。
     - 9 条：知的財産権は酷狗公司/関連会社。書面同意なく商業・非商業目的での実施・利用・譲渡を禁止。
   - Kugou 公式の公開歌詞 API は確認できず（**未確認**）。歌詞データの取得・表示・キャッシュ・再配布許諾は未確認。
6. **キャッシュ・ローカル保存・再配布**：明示的な許諾記載は確認できず（**未確認**）。アプリは 30 日キャッシュを保存。
7. **商用利用・OSS 公開**：規約上、商業利用は書面許可が必要／禁止。非商業の個人利用に限られる。公開アプリでの表示・キャッシュは権利確認が必要。**未確認**。
8. **URL と確認日**：
   - `https://m.kugou.com/html/agreement.html`（酷狗用户服务协议）
   - `https://docs.betterlyrics.org/`（Better Lyrics API）
   - 確認日：2026-12-23
9. **代替案・無効化案**：公開版では **既定 OFF または提供元から除外** を検討（現段階では提示のみ）。代替：LRCLIB・AMLL・自分のファイル。**状態：削除済み（v2.2.10 でコードから完全削除）**。

### 1-8. LRCLIB

1. **直接 API か別ライブラリ経由か**：直接 HTTP API（`lrclib.net`）。外部ライブラリなし。
2. **リクエスト先と取得コード**
   - 直接取得：`https://lrclib.net/api/get?track_name=<曲名>&artist_name=<アーティスト>&duration=<秒>`（`LrclibUrls.getUrl`）
   - 検索：`https://lrclib.net/api/search?track_name=<曲名>&artist_name=<アーティスト>`（`LrclibUrls.searchUrl`）
   - コード：`LyricsProviderClient.fetchLrclib` / `LrclibResponseParser.parseTrack`・`parseSongs` / `LrcParser.parse` / `LyricsfileParser.parse`（単語同期 YAML）/ `LyricsLanguageFilter`（邦楽のローマ字のみ歌詞・翻訳併記の外国語行を除外）
   - ヘッダー：`Accept: application/json`。UA は連絡先なしの `ChargeClock/<version> (<PROJECT_URL>)`（アプリ名・版・プロジェクトリンクで API 要件を満たす）。
3. **データ形式**：JSON。`plainLyrics`（プレーン）、`syncedLyrics`（**LRC** 行同期）、`lyricsfile`（**Lyricsfile YAML Draft 1.0**、`lines[].words` の単語同期があれば優先）、`hasWordSync`、`instrumental`、`duration` など。
4. **クレジット情報の取得可否**：API は曲レコードの `id` を返し、v2.2.9 から `LyricsMetadata.songId` に保持する。投稿者名などのフィールドは API に存在しない（誰が投稿したかは返らない）。`siteUrl = https://lrclib.net` の定数のみ。**クレジット表示の義務は確認した文書に記載なし**（アプリは `Lyrics by LRCLIB` を表示）。
5. **条件**（`https://lrclib.net/docs`・`https://lrclib.net/developers/terms` Version 2026-09-30、確認日 2026-12-23）
   - **クライアント識別（必須）**：`User-Agent` にアプリ名・バージョン・ホームページ/プロジェクトへのリンク **または** メールアドレスを入れる（変更できない場合は `X-User-Agent` / `Lrclib-Client`）。→ 現状の UA は要件を満たす。
   - **レート制限**（おおよそ・予告なく変更）：汎用クライアント ~45 回/分/IP、識別クライアント ~90 回/分/IP、登録クライアント ~180 回/分/IP＋アプリ全体 ~6,000 回/分（登録は任意。クライアント側は公開の `Lrclib-App-Id`、サーバー側は秘密の `Lrclib-Api-Key`）。
   - 429/503 は `Retry-After` を守る（ジッター推奨）。リクエストは順次、200〜500ms の間隔（バッチ時）。→ アプリは最小 250ms 間隔・タイムアウト 5 秒・2MB 上限を実装。**v2.2.9 で 429/503 の `Retry-After`（秒数または RFC1123 日時、上限 5 秒）を待って 1 回再試行する処理を実装済み**。
   - API terms v2026-09-30：
     - 1 条：登録開発者は公開 API をアプリ（商用アプリを含む）に組み込める。API アクセスは無料、匿名アクセスも可能。
     - 2 条：UA で識別し、`Retry-After` を守り、同時接続を制限し、適切な場合は結果をキャッシュする。
     - 3 条：この許諾は **LRCLIB API の利用のみ**。歌詞は第三者の著作権で保護されうる。**歌詞の利用・表示・配布等に必要な権利の取得と適用法の遵守は利用者の責任**。
     - 6 条：濫用・権利侵害の申立て等で登録停止・許諾撤回がありうる。
   - Terms of Use（2026-12-04 更新）4 条：歌詞その他のコンテンツは第三者由来で著作権保護されうる。LRCLIB は所有権を主張しない。利用者の責任。
6. **キャッシュ・ローカル保存・再配布**：API terms 2 条「cache results where appropriate」。ローカルキャッシュは推奨の範囲。**再配布についての許諾は API 利用の範囲外**で、歌詞本文の権利は別途（第三者権利条項）。
7. **商用利用・OSS 公開**：API terms 1 条で商用アプリの API 組み込みは明示的に許可（登録開発者）。API 自体の利用は上記条件を満たす必要がある。歌詞の権利は利用者責任。サーバーコードは MIT（`tranxuanthang/lrclib`）。
8. **URL と確認日**：
   - `https://lrclib.net/docs`
   - `https://lrclib.net/developers/terms`（Version 2026-09-30）
   - `https://lrclib.net/terms`（Last updated December 4, 2026）
   - `https://github.com/tranxuanthang/lrclib`（MIT）
   - 確認日：2026-12-23
9. **代替案・無効化案**：現状の API 条件は満たしている。公開準備版で旧 UA の個人メールを除去したが、LRCLIB 要件は「リンク **または** メール」なので URL だけで充足。将来、登録アプリ（`Lrclib-App-Id`）を作るとレート枠を増やせる（任意）。**状態：問題なし**（歌詞の権利は利用者責任として明記）。

### 1-9. lrcmux

1. **直接 API か別ライブラリ経由か**：直接 HTTP API（`api.lrcmux.dev`）。lrcmux のコード（MIT）は組み込んでいない。
2. **リクエスト先と取得コード**
   - `https://api.lrcmux.dev/get?title=<曲名>&artist=<アーティスト>&duration=<秒>&format=json`（`LyricsApi.lrcMuxUrl`）
   - コード：`LyricsProviderClient.fetchLrcMux` / `LrcMuxResponseParser.parse` / `TtmlParser` 等は使わず JSON の `lines[].words[]` を直接 `LyricLine`/`WordTiming` 化。
   - ヘッダー：`Accept: application/json`。UA は連絡先なしの `ChargeClock/<version> (<PROJECT_URL>)`。
3. **データ形式**：JSON `track{title, artist, album, cover, isrc, duration}`, `meta{level, instrumental, source{id,name,url}}`, `lines[]{text, start, end, words[]{text,start,end}}`。単語同期・行同期・プレーンに対応。`format` で `lrc` / `lyricsfile` / `srt` / `txt` / `vtt` にも切替可能だが、アプリは JSON のみ使用。
4. **クレジット情報の取得可否**：レスポンスの **`meta.source{id,name,url}`** に実際の提供元（Deezer / YouTube Music。KuGou 等は v2.3.0 で除外）の ID・名前・URL が入る。v2.2.9 以降は `sourceName` / `providerUrl` として保持し、v2.3.0 から KuGou と削除済み QQ Music・NetEase 相当の由来は採用しない（`LrcMuxResponseParser.excludedSourceLabel`）。投稿者情報はない。提供元名はコード固定（`Lyrics by lrcmux`）、`siteUrl = https://lrcmux.dev`。
5. **条件**（`https://lrcmux.dev/docs`、確認日 2026-12-23）
   - 公開 API・API キー不要・登録不要。
   - User-Agent：「必須ではないが、アプリ名とリポジトリ（または連絡方法）を入れることを推奨」→ 現状の UA で推奨を満たす。
   - レート制限：最大 60 リクエスト/分（均等補充、最大同時 10）。キャッシュヒットは無料で枠を消費しない。429 は `Retry-After` を守る。
   - 帰属・クレジットの条件は docs に記載なし。**未確認**。
   - 内部で問い合わせる提供元：docs では Deezer / KuGou / YouTube Music（OpenAPI の旧版は Genius / LRCLIB も記載）。各元提供元の規約・権利が関わる。
6. **キャッシュ・ローカル保存・再配布**：サービス側のキャッシュ（Cache HIT/MISS ヘッダー、X-Source）あり。**クライアントのローカル保存・再配布条件は docs に記載なし（未確認）**。歌詞本文は元提供元（Deezer・YouTube Music。KuGou 等は除外済み）の権利・規約に従う必要があり、**未確認**。
7. **商用利用・OSS 公開**：lrcmux のドキュメント/API に商用禁止の記載は確認範囲ではなし（**未確認**）。ソフトウェアは MIT（`f1nniboy/lrcmux`）。元プロバイダの権利・規約は未確認。
8. **URL と確認日**：
   - `https://lrcmux.dev/docs`
   - `https://lrcmux.dev/`
   - `https://github.com/f1nniboy/lrcmux`（MIT）
   - 確認日：2026-12-23
9. **代替案・無効化案**：`meta.source.name/url` を保存してクレジットに反映し、v2.3.0 から KuGou（および QQ Music・NetEase 相当）の由来は除外して次の提供元へ回す。規約・権利に問題がある場合は既定 OFF／除外。**状態：未確認（歌詞権利）／API 技術面は問題なし（KuGou 等由来は除外済み）**。

### 1-10. 参考：LOCAL（自分のファイル）

- 利用者が端末のファイルピッカー（SAF）で選んだ `.lrc` / `.ttml` を、`filesDir/imported_lyrics` にコピーして表示する（`ImportedLyricsStore.kt`）。
- 通信しない。提供元の利用条件・帰属義務はない。利用者が権利を有するか許諾を得たファイルを使う責任を負う（`PRIVACY_POLICY.md`・README に明記）。

---

## 2. 歌詞の保存・キャッシュ・失敗時の挙動（実コード確認）

### 2-1. 端末内キャッシュの場所・期間・削除

| 種類 | パス | 期間・上限 | 実装 |
| --- | --- | --- | --- |
| 歌詞本体（見つかった） | `cacheDir/lyrics/<sha256(cacheKey)>.json`（形式 v7、v5・v6 も読める） | **30 日**（Unison は期限切れ時に ETag 再検証、`304` なら再利用） | `LyricsCacheCodec.FOUND_TTL_MS`、`LyricsRepository.kt` |
| 歌詞本体（見つからない） | 同上 | **3 日** | `LyricsCacheCodec.NOT_FOUND_TTL_MS` |
| 歌詞本体（通信失敗 `Unavailable`） | — | 保存しない | `LyricsRepository.fetchAndStore` が `Unavailable` を保存しない |
| 提供元の確認状態 | `cacheDir/lyrics/provider_availability.json` | AVAILABLE 30 日／NOT_FOUND 3 日／最大 512 件／UNKNOWN・CHECKING は保存しない | `LyricsProviderAvailability.kt` |
| メモリキャッシュ | プロセス内 | LRU 16 曲＋実行中通信の重複排除 | `LyricsRepository.kt` |
| 自分の歌詞ファイル | `filesDir/imported_lyrics` | 利用者が削除するまで（無期限） | `ImportedLyricsStore.kt`（`remove()` でファイル削除） |

- キャッシュキーは「正規化した曲名・アーティスト・長さ（秒）＋有効な提供元の並び＋手動選択の提供元」（`LyricsRequest.cacheKey`）。設定で提供元の順序・ON/OFF を変えると別キーになり取り直す。
- **削除方法**：設定 → **診断 → 歌詞キャッシュ →「歌詞キャッシュを削除」**（v2.2.9。確認ダイアログあり、削除件数を表示、「自分のファイル」は残す）。Android の「設定 → アプリ → ChargeClock → ストレージ → キャッシュを削除」または「アプリデータを消去／アンインストール」でも `cacheDir` ごと削除される。`android:allowBackup="false"` のためバックアップにも含まれない。
- **キャッシュと提供元条件の整合性**：
  - LRCLIB：API terms が「cache results where appropriate」と推奨 → 30 日キャッシュは問題ない範囲。
  - AMLL：不変な `id` 取得結果は長期キャッシュ推奨 → 30 日キャッシュは問題ない範囲（必要ならさらに長期化も可）。
  - Unison：ETag/`If-None-Match` で更新確認することを推奨。**v2.3.0 で実装済み**（`LyricsMetadata.etag` を保存し、期限切れキャッシュを `If-None-Match` で再検証、`304` なら保存済みの歌詞本文とメタデータを維持して `fetchedAtMs` を更新）。
  - LRC.RED・Better Lyrics・lrcmux：**クライアント側キャッシュの許諾条件が明示されていない（未確認）**。lrcmux の KuGou 等由来の旧キャッシュは v2.3.0 で読み捨てる。QQ Music / NetEase / KuGou は v2.2.10 で削除済み（旧キャッシュも読み捨て）。
- **リポジトリに実歌詞を含めない対応**：
  - `app/src` のコード・コメント・テストフィクスチャから、実楽曲の歌詞フレーズと実在曲名・アーティスト名のサンプルを除去し、自作の短いサンプル（例：`光のしずく`、`夜明けのテスト曲` など）に置き換えた。
  - テストデータは各テスト内の短い文字列のみ。`.lrc` / `.ttml` / `.yrc` の実ファイルや歌詞キャッシュは含めていない。

### 2-2. 歌詞取得失敗時に他の機能が停止しないか（実コード確認）

**通常の失敗パターン（確認済み：他機能を止めない）**

- `UrlConnectionLyricsHttp.get` は `IOException`（接続失敗・タイムアウト・読み取り失敗など）と `SecurityException` を catch し `null` を返す（例外のクラス名を `lastFailure` に記録）。接続・読み取りタイムアウトは 5 秒、最小間隔 250ms、応答上限 2MB（`readLimitedBody` は実バイト数でも判定）。失敗しても `Unavailable` / `NotFound` として扱われ、例外は外へ出ない。
- 各パーサーは `runCatching { JSONObject(...) }`・null/空チェック・`toLongOrNull` 等で壊れた入力に耐える。`LyricsfileParser.parse` は `try/catch (Throwable)` で null。TtmlParser は正規表現走査のみ。
- 結果は `LyricsLookup.Found / NotFound / Unavailable` のシールド型。`LyricsController` は `StateFlow<LyricsUiState>` を `Hidden / Loading / Ready` に写すだけ。歌詞は `ScreensaverScreen` の独立した状態であり、**時計・バッテリー・充電情報・音楽カード・通知カードは別の state から描画される**（歌詞の取得失敗や非表示でこれらは変化しない）。
- 取得処理は `LyricsRepository` の `CoroutineScope(SupervisorJob() + Dispatchers.IO)` 上で動き、メインスレッドの描画やタイマーをブロックしない。`LyricsController.bind` は同じ曲で再取得を繰り返さない（`request == currentRequest` で return）。
- `LyricsProviderAvailabilityStore` のファイル読み書きも `runCatching` で失敗を握る。
- 401/429（Better Lyrics 等）や HTTP 404・5xx、通信エラー・JSON 破損はすべて `NotFound` / `Unavailable` に畳み込まれ、取得ループは次の提供元へ進むか終了する。

**catch-all の対応状況（v2.2.9 で解消済み）**

- 監査時点では `LyricsRepository.lookup` → `fetchAndStore` → `LyricsProviderClient.attempt` の間に catch-all の `try/catch` が無かったが、**v2.2.9 で `LyricsRepository.lookup`・`LyricsRepository.fetch`（取得全体）・`LyricsProviderClient.attempt`（提供元1つ）のすべてに `catch (e: Throwable)`（`CancellationException` は再送出）を追加し、想定外の例外は `LyricsLookup.Unavailable` に倒す**ようにした。歌詞取得の失敗が時計・バッテリー・音楽カードへ波及しないことをコード上でも保証している。
- `Retry-After` の解釈・再試行も v2.2.9 で実装済み（LRCLIB の 429/503 で `Retry-After` を待って1回再試行、上限5秒）。

---

## 3. Unison の重点確認（期限 2027-02-07）

### 3-1. 公式要件（確認日 2026-12-23）

> ※この表の「現状のコード」は監査時点（v2.2.8 相当）の記録です。**帰属表示とリンクは v2.2.9 で実装済み、ETag / `If-None-Match` は v2.3.0 で実装済み、コードライセンスは v2.3.0 で GPL-3.0-only に確定済み**です（「0-6」「0-8」参照）。

出典：
- `https://docs.betterlyrics.org/unison`
- `https://unison.betterlyrics.org/docs`
- `https://github.com/better-lyrics/unison`
- `https://github.com/better-lyrics/unison/blob/master/LICENSE-DATA.md`（Unison Community License 1.0 本文。確認日 2027-01-01）

| 要件 | 公式の内容 | 現状のコード（v2.2.9 以降） |
| --- | --- | --- |
| Unison へのクレジット | 「Any app that shows Unison lyrics must credit Unison and the person who submitted them.」テキストは `Lyrics from Unison` | **対応済み**：ラベル `Lyrics from Unison` を表示（`attributionRequired = true`。v2.3.17 から全提供元で歌詞表示中のクレジットは必須表示・OFF 不可） |
| 楽曲ページへのリンク | `Lyrics from Unison` を `https://unison.betterlyrics.org/song/<videoId>` へリンク | **対応済み（v2.2.9）**：`metadata.providerUrl`（`https://unison.betterlyrics.org/song/<videoId>`）へのインラインリンク。値が無いときは URL を作らずテキストのみ |
| 投稿者の `displayName` | 投稿者の `submitter.displayName` を表示 | **対応済み（v2.2.9）**：`UnisonResponseParser` が `submitter.displayName` を読み `LyricsMetadata.submitter` に保持し、`submitted by <displayName>` として表示 |
| 投稿者プロフィールへのリンク | `submitter.displayName` を `https://unison.betterlyrics.org/curator/<submitter.keyId>` へリンク | **対応済み（v2.2.9）**：`submitter.keyId` から `https://unison.betterlyrics.org/curator/<keyId>` を作り投稿者名をリンク |
| API レスポンスから投稿者情報を保持し歌詞表示画面まで渡せるか | 「Every lyric response carries both.」`videoId`・`submitter.displayName`・`submitter.keyId` が返る | **対応済み（v2.2.9、キャッシュは v7・v2.3.0 で ETag 追加）**：パーサー → `LyricsSong.metadata`（`LyricsMetadata`）→ キャッシュ → `LyricsUiState.Ready` → UI の経路で保持。提供元シートからも曲ページ・投稿者プロフィールを開ける |
| 対応期限 | **2027 年 2 月 7 日**までに帰属表示を追加（公式：「Apps integrating Unison have until 7 February 2027 to add it.」）。期限後、表示しないアプリは API アクセスを失う可能性（"may lose access to the API"） | **対応済み（v2.2.9）**。期限後も帰属表示を続ける |

補足：
- 公式の NG 例：「Unison credited, but the submitter left out」「"Unison" with no link」「No credit at all」「設定/About ページだけ」「他提供元の名義にすること」。
- 例として挙げられている形：「Under the last line: **Lyrics from Unison · submitted by boidu**, with both parts linked.」または常時見える場所・フッター・クレジット行。
- 「Every lyric response carries both.」とあるので、検索応答（`song`+`artist` 指定はフルレコード）にも `videoId` と `submitter` が含まれる想定。ただし **実レスポンスのサンプルに `submitter` の記載があり、全レスポンス種別で保証されているかは実機/API で再確認が必要**（不明な場合は `/lyrics?v=<videoId>` か `/lyrics/<id>` で取得し直す）。
- 利用者条件：ChargeClock を **公開する場合は OSI 承認ライセンスで全ソース公開＋ Unison 歌詞が全ユーザー無料** が条件。事業者（会社）の利用は不可（無料でも、2026-11-13 から適用）。個人・非営利は可。
- **ライセンスの期限についての注意**：上記の **2027-02-07 は API 利用アプリの帰属表示対応期限であり、Unison Community License 1.0 自体の有効期限ではない**。ライセンスは 2026-11-13 発効で固定の有効期限はなく、条件は「① Unison のクレジット（必須）・② 無料で提供（販売・ペイウォール化の禁止）・③ データから作った DB は同じライセンスで共有・④ 権利者の削除要請に従う」。違反があると許可が終了するが、初回の違反で通知から 30 日以内に修正すれば許可が戻る（LICENSE-DATA.md 第 7 条）。

### 3-2. 不足点の修正案（v2.2.9 で実装済み・当時の記録）

1. **データ構造**
   - `LyricsSong` にメタデータ（`LyricsMetadata`）を追加する（詳細は `docs/LYRICS_METADATA_DESIGN.md`）：
     - `provider`, `songId`（Unison は `videoId`。`id` も補助として保持）, `providerUrl`（`https://unison.betterlyrics.org/song/<videoId>`）, `submitter`（`submitter.displayName`）, `submitterUrl`（`https://unison.betterlyrics.org/curator/<submitter.keyId>`）, `fetchedAt`, `licenseStatus`。
   - 取得できない項目は `null` のままにする（**捏造しない**）。例：`videoId` が無ければ曲ページリンクは作らず、Unison 名のプレーンテキストだけにする。
2. **パーサー**
   - `UnisonResponseParser.UnisonEntry` に `videoId`, `submitterName`, `submitterKeyId`（必要なら `syncType`, `confidence`, `isrc`）を追加。
   - `parseSearch` で `/lyrics/search?song=&artist=` のフルレコードから読む。`/lyrics/{id}` フォールバック時も同様に読む。
   - `LyricsProviderClient.unisonSongOf` で `LyricsSong.metadata` に詰める。キャッシュにも保存する。
3. **キャッシュ**
   - `LyricsCacheCodec` の版を上げ、メタデータを保存。**v5 のキャッシュはメタデータなし（null）として読めるよう後方互換**を維持（既存キャッシュを捨てない。ただし Unison の旧キャッシュはメタデータが無いので、次回の再取得まで帰属が不足する点に注意）。
4. **表示（UI）**
   - 通常画面（`MediaSection` / `LyricsPanel`）、プレーヤーモード（`PlayerSongTab` / `PlayerLyricsTab`、縦横）、横向きスクリーンセーバー（`ScreensaverLandscape`）、ウィジェット（`ScreensaverWidgetCard`）で共通のクレジット composable を使う。
   - Unison のときは `Lyrics from Unison` と `submitted by <displayName>` を表示し、それぞれ `providerUrl` / `submitterUrl` へのリンクにする（`androidx.compose.ui.text.LinkAnnotation` か、クレジット領域を分割して別タップ対象にする）。
   - 現在の「クレジットタップで提供元切替シート」を維持しつつリンクを両立させる必要がある。一案：クレジットの1行表示は現状どおり提供元切替シートを開き、シート内の「表示中の提供元」行に「Unison で開く」「投稿者プロフィール」リンクを置く、または歌詞の末尾（最後の行の下）に小さく「Lyrics from Unison · submitted by ◯◯」をリンク付きで出す（公式が挙げる good example と同じ形）。
   - アクセシビリティ（タッチ領域 24dp 以上、`onClickLabel`、読み上げ）とダーク/ライト、DreamService 内での起動可否（`FLAG_ACTIVITY_NEW_TASK`）を確認する。
   - `LyricsProvider.UNISON.siteUrl` の固定値は使わず、メタデータの `providerUrl` を優先する。`providerUrl` が無い古いキャッシュでは、リンクなしのテキスト表示にフォールバックする。
5. **期限までの進め方**
   - 2027-02-07 までに上記を実装・実機確認できれば、そのまま Unison を有効のまま公開できる。
   - 間に合わない、または公開時のライセンス方針（全ソースの OSI ライセンス公開・歌詞無料）と合わない場合は、**公開版では Unison を既定 OFF にし、`DEFAULT_ORDER` から外す**（`LyricsProviderSettings.parseEnabled` の「新規提供元は既定 ON」挙動に注意し、保存済み設定を壊さない。手動で ON にできる残し方は選択の余地あり）。削除・無効化は必ず利用者の判断を経てから行う。
   - 期限・要件は変更される可能性があるため、実装直前に上記 URL を再確認する。

---

## 4. 公開前に人間の判断が必要な事項（歌詞関連）

1. **Unison の帰属対応**：→ **v2.2.9 で帰属表示を実装済み**（期限 2027-02-07）。**ライセンスは v2.3.0 で GPL-3.0-only（OSI 承認）に確定済み**。公開時は全ソース公開・歌詞無料の条件を維持する。
2. **LRC.RED のリンク義務と連絡先メール**：→ **v2.2.9 でリンク導線、v2.3.0 で公開用連絡先 `umeonigiri334@gmail.com` をビルド既定値にして対応済み**。
3. **NetEase / QQ Music / KuGou の扱い**：→ **v2.2.10 でコードから完全削除する方針を決定・実施済み**（下位互換のみ考慮：旧設定・旧キャッシュの名前は無視）。**v2.3.0 で lrcmux の KuGou 等由来も除外済み**。
4. **Better Lyrics・AMLL・lrcmux の歌詞本文の権利**：API 利用条件と歌詞の著作権は別問題。公開アプリでの表示が適法か、必要ならライセンス契約・許諾を検討するか（**引き続き人間の判断が必要**）。
5. **キャッシュの扱い**：→ **v2.2.10 で削除済み3提供元の旧キャッシュを読み捨て、v2.3.0 で Unison の ETag 再検証（304 で TTL 更新）と lrcmux の KuGou 等由来キャッシュの読み捨てに対応済み**。
6. **予期しない例外の catch-all 追加**（`LyricsRepository`）：→ **v2.2.9 で実施済み**。
7. **テストの整理**：→ **v2.3.0 で歌詞まわりの旧テスト（`LyricsProviderSettingsTest`・`LyricsDiagnosticsTest`・`LyricsCacheCodecTest`）を更新し、歌詞パッケージ 243 件パス**。**v2.3.1 で v1.9 時代の UI 描画テストも現行の画面（レイアウト別設定・レイアウト編集 UI）へ追従させ、UI テスト 16 クラス 167 件・全体 1,474 件すべてパス**。
