# Changelog（ドラフト）

ChargeClock の主な変更履歴です。公開準備用のドラフトであり、日付・表現は公開前に整える必要があります。
細かな内部変更・テストのみの変更は省略しています。完全な履歴は開発本家（Private）にあります。

## v2.3.4

- **翻訳混在（バイリンガル）の歌詞を除外**：日本語1行ごとにベトナム語訳・英訳・ローマ字などが交互に並ぶ LRC が、かなを1文字でも含むというだけで表示されていました。`LyricsLanguageFilter.isTranslationMixed` を追加し、①かなを含まない意味のある外国語行が30%以上、②重複を除いた外国語行が4行以上、③同じタイムスタンプに日本語行と外国語行が重なった組が3組以上／ベトナム語のダイアクリティカル文字・ハングル・キリル文字などの行が3行以上／交互配置が多い、のすべてを満たす歌詞を翻訳混在と判定します。同じ英詞フレーズの繰り返しや、数行だけ英詞が混ざる普通のJ-POPは誤って弾きません。
- **純日本語の候補を優先し、無ければ日本語行だけ抜き出す**：LRCLIB の検索候補は純日本語を最優先に選び、翻訳混在しか無いときは日本語行・間奏だけを残して採用します（ほかの提供元も同様）。翻訳混在は日本語題の曲では不採用として次の提供元・検索へ回し、保存済みの古い翻訳混在キャッシュも取り直します。
- versionCode 167

## v2.3.3

- **カードの色切り替えアニメーションが効かない時がある不具合を根本修正**：v2.3.2 はジャケットの抽出色（`Tint`）を補間してからカード配色の規則（`resolveCardSurfaceColors`）を通していたため、次の切り替わりで最終的な色がジャンプしていました。①白黒・ジャケット無し ⇄ 有彩（`albumTintNeutral` で標準カードへ丸ごと分岐し、さらに遷移完了の瞬間に `isNeutral` が反転して飛ぶ）、②背景の明暗がしきい値をまたぐ瞬間（`isLight` で文字・アクセント・バッジが一括で明↔暗に反転）、③曲切替直後にジャケットだけが遅れて届くアプリで `albumArt` が一瞬 `null` になり標準カードへ戻ってしまう。規則を適用した**あとの最終出力色（`CardSurfaceColors` の全12色）**をそのまま 800ms（`dynamicColorFadeSpec`・FastOutSlowInEasing）で補間する `rememberAnimatedCardSurfaceColors` を追加し、画面のカード配色すべてをこれに通すようにしました。補間の入力にはテーマの遷移先配色（`LocalTargetColorScheme`）と生のジャケット抽出色を使い、二重に遅れないようにしています。
- **ジャケット取得待ちの一瞬の null 対策**：`MediaInfoState.albumArtPending` を追加し、ジャケット画像の取得を再試行中のあいだは直前のジャケットを色の計算に使い続けるようにしました（テーマ・カード・プレーヤー・アンビエント共通）。
- テーマ配色の補間対象に `surfaceDim`・`surfaceContainerLowest` を追加し、`rememberAnimatedAlbumTint` の `isNeutral` を遷移先基準に整理しました。
- versionCode 166

## v2.3.2

- **曲が変わるときのカラー変化をアニメーションで滑らかに**：曲が変わってジャケット由来の色が切り替わるとき、カード背景・テーマ配色・プレーヤー配色・文字・枠線・アンビエント背景がパッと切り替わらず、ひとつながりに溶け込むようにしました。テーマ配色（`ChargeClockTheme`）は主要色だけでなく `onSurface`・`onBackground`・`onSecondaryContainer`・`tertiaryContainer`・`surfaceContainerLow`／`surfaceContainerHighest`・`outline` などジャケットで変わる色をすべてアニメーションし、**800ms（ベース600ms × アプリ全体の0.75倍速）・FastOutSlowInEasing** にしています。テーマを通らない「ジャケット連動」のカード背景とプレーヤーモードの M3E 配色にも、共通の補間処理（`rememberAnimatedAlbumTint`）で同じ速さ・同じ曲線のアニメーションを適用しました。アンビエント背景の色の溶け込みも同じ仕様に揃えています。初回表示は現在色から始まるため、不要なフラッシュは起きません。
- versionCode 165

## v2.3.1

- **文節分割で複合助詞（「からは」「までに」など）を独立した文節に修正**：`LyricBunsetsu` の複合助詞のうち、先頭が2文字以上の登録済み助詞で残りも登録済みの助詞に分けられるもの（`からは`＝`から`＋`は`、`までに`＝`まで`＋`に`、`からも`、`ってば`、`けれども` など）を2つの助詞の塊へ分けて数え、「ここからは」「朝までに」がそれぞれ「ここ」「からは」、「朝」「までに」に分かれるようにしました（ロングトーン・ハイライトの文節単位）。「でも」「のに」「には」のように先頭が1文字のものはこれまでどおり分けません。
- **未使用コードを削除**：設定画面に呼び出し元の無いまま残っていた旧プロファイル切替 UI（`ProfileSelector` / `ProfileBadge` / `ProfilePill`）を削除しました。
- **横画面の歌詞タブの目印を統一**：`PlayerLyricsViewport` と同じノードに重なっていた `testTag("playerLyricsWideBlock")` を外し、縦横とも `playerLyricsView` に統一しました。
- **古い UI テストの整理**：v2.1.0 以降のレイアウト別設定・設定 UI 刷新・意図した仕様変更にテストを追従させ、UI テスト 16 クラス 167 件・全体 1,474 件がすべてパスするようにしました。移設先のレイアウト編集 UI で検証し直したテスト（向き・歌詞の大きさ）と、役割が無くなった旧プロファイル切替（両方）の削除したテストを含みます。
- versionCode 164

## v2.3.0

- **lrcmux の KuGou 由来を除外**：lrcmux の応答 `meta.source`（`id` / `name` / `url`）を確認し、KuGou と、v2.2.10 で削除した QQ Music・NetEase に相当する由来（`kugou` / `qq` / `netease` / `163`・各ドメインなど）は採用せず `NotFound` として次の提供元へフォールバックするようにしました。旧キャッシュに KuGou 等の由来で保存された lrcmux の結果も読み捨てます。Deezer・YouTube Music は従来どおり利用します。
- **Unison の ETag / `If-None-Match` / `304 Not Modified` 対応**：Unison の応答ヘッダー `ETag`（前後の空白を除き、弱い ETag `W/"..."` もそのまま）を `LyricsMetadata.etag` に保存し、歌詞キャッシュを **v7** に上げました（v5・v6 も読める）。保存済みの ETag があれば Unison へのリクエストに `If-None-Match` を付け、`304` のときは保存済みの歌詞本文とメタデータを維持し取得日時（TTL）だけ新しくして再利用します。`200` のときは新しい歌詞と ETag に更新します。
- **LRC.RED の連絡先メール**：LRC.RED に送る連絡先を公開用アドレス `umeonigiri334@gmail.com` に変更し、`app/build.gradle.kts` の `LYRICS_CONTACT_EMAIL` 既定値にしました（ビルド時の環境変数／Gradle プロパティで差し替え可能）。
- **ライセンス確定**：プロジェクトのコードライセンスを **GPL-3.0-only** に確定し、`LICENSE` を正式な GNU GPL v3.0 本文（`Copyright (C) 2026 umeonigiri10`）に差し替えました。Unison の OSI 承認ライセンス条件を満たします（歌詞本文・提供元データは対象外）。
- **テスト整理**：v2.2.5〜v2.2.10 の仕様変更で古くなっていた歌詞まわりのテスト（`LyricsProviderSettingsTest`・`LyricsDiagnosticsTest`・`LyricsCacheCodecTest`）を現行仕様に更新し、lrcmux 除外と Unison ETag の回帰テストを追加しました（歌詞パッケージ 243 件パス）。
- versionCode 163

## 未リリース（公開準備）

- 公開準備用リポジトリ（Private）をクリーンな初回コミットで作成
- 個人メールアドレスをソースから除去し、ビルド設定（`LYRICS_CONTACT_EMAIL` / `lyricsContactEmail`）で渡す方式に変更（v2.3.0 で既定値を公開用アドレス `umeonigiri334@gmail.com` に設定）
- プロジェクト URL を公開準備用リポジトリへ更新
- テスト用の歌詞サンプルをすべて自作の短いサンプルに置き換え（実楽曲の歌詞・歌詞ファイルを含めない）
- 公開準備用のドキュメントを追加（歌詞提供元監査・メタデータ設計・ライセンス監査・プライバシーポリシー等）
- CI を開発用 Debug APK の Artifact 保存のみに変更（一般向け Release 配布なし）
- v2.2.10 で非公式ルートの QQ Music・NetEase Cloud Music・KuGou をコードから完全に削除し、通信提供元を 6 つ（＋自分のファイル）に整理。歌詞拡大モードのクレジットを2行化（上=投稿者・下=提供元）

## v2.2.10

- **非公式 3 提供元を完全削除**：QQ Music・NetEase Cloud Music・KuGou の取得処理（QRC / YRC / KuGou 取得）・`NeteaseResponseParser`・`QrcParser`・`YrcParser`・URL・ヘッダー・設定項目・シートの選択肢・診断の説明文をすべて削除し、残る通信提供元は LRC.RED / AMLL / Better Lyrics / Unison / LRCLIB / lrcmux の 6 つ（＋自分のファイル）に
- 旧設定（`lyricsEnabledProvidersV2` / 旧 `lyricsEnabledProviders` / レイアウトの `lyricsEnabledProviders`）や旧優先順位に削除済みの名前が残っていても、読み込み時に無視してクラッシュしない
- 削除済み提供元で保存された旧歌詞キャッシュは別の提供元として誤表示せず読み捨てる（`LyricsProviderSettings.parseProviderOrNull`）。提供元確認状態キャッシュの削除済み行も無視
- **歌詞拡大モードのクレジットを 2 行化**：上段に投稿者（`submitted by 〜`）、下段に提供元（`Lyrics from Unison` など）。投稿者が分かる提供元（Unison・AMLL）のみ上段を表示。インラインリンク・タップで提供元切り替えシートを開く導線・24dp タッチ領域・編集モード保護は維持
- 横画面の歌詞拡大モードでは 2 行クレジットを曲名・歌手名の下の別行（`LYRICS_CREDIT_BLOCK_DP = 30dp`）に置き、アーティスト名がクレジットに押されて途中で切れる不具合を解消（`PlayerSongInfo` からインラインクレジットを分離）
- lrcmux はそのまま維持（応答の `meta.source` が `kugou` 等を示す場合があるが、lrcmux 自体の提供元として表示）
- versionCode 162

## v2.2.9

- 歌詞提供元の選択シートを表示中に Android の戻る操作でシートだけを閉じる `BackHandler` を追加
- 利用規約の再確認：`LyricsMetadata`（提供元メタデータ）とキャッシュ v6（v5 後方互換）、Unison の `Lyrics from Unison · submitted by 名前` と曲ページ／投稿者プロフィールへのリンク、LRC.RED の `lrc.red` リンク、AMLL `authorUsernames`・lrcmux `meta.source` 保持、シート内の出典リンク
- `LyricsRepository.lookup` / `LyricsProviderClient.attempt` の catch-all、LRCLIB の `Retry-After` 待機・1回再試行、診断画面の歌詞キャッシュ削除 UI

## v2.2.8

- 通常メディアカードの下段を修正：v2.2.5 で追加した歌詞提供元クレジットが操作バーの Row 内に入り、`fillMaxWidth()` が横幅を奪って経過時間・シークバー・全体時間が極小幅に潰れ縦1文字折り返しになり、ビジュアライザーも消えていた不具合を修正
- `BoxWithConstraints` 内を Column にして「1行目＝操作バー・2行目＝クレジット」の縦並びへ分離し、経過時間と全体時間に `maxLines = 1` / `softWrap = false` を追加
- 他画面（PlayerSongTab / PlayerLyricsTab / ScreensaverLandscape 等）の同種クレジット配置を確認し問題なし

## v2.2.7

- 通知の本文が変わったときの再計測キーを追加（文字数・改行数のみを見て、クロノメーターや進捗値では毎秒再計測しない）
- 歌詞提供元の確認状態で、AMLL のアーティスト無し再検索の通信エラー・429・5xx を「歌詞なし」と確定せず `UNKNOWN` に
- 単体提供元キャッシュの NotFound を確認状態に再利用せず、実検索で判定
- 手動取得の NotFound を即 `NOT_FOUND` とせず確認ループに委譲
- v2.2.5 で追加した提供元に伴うテストの `when` 網羅漏れと小さなユニットテストを修正

## v2.2.6

- 歌詞提供元の取得状況を明暗表示（シートで提供元ごとに `AVAILABLE` / `NOT_FOUND` / `UNKNOWN` / `CHECKING` を判定、曲×提供元キャッシュ最大 512 件・30 日／3 日）
- 曲切替は世代とキャンセルで古い結果を破棄し、並列を増やさず順番に確認
- 曲識別キーから再生時間を外し、MediaSession の `mediaId` を併用して手動選択を維持
- 手動外部提供元はローカル歌詞を迂回、「自分のファイル」手動はローカルのみ
- 通知カードのフィット計算（`NotificationFillFit` 最低倍率 0.15）、スタック基準キーに通知 revision を追加
- スタック上下スワイプの減衰バネ・速度引き継ぎ、フェードを smoothstep 化
- GitHub Actions に APK 存在／サイズ確認とサマリーを追加（Artifact 保存枠超過時は Release 添付へ）

## v2.2.5

- 通知カードの二重枠解消、枠に合わせた文字・アイコンのスケール
- `Lyrics by 〜` のクレジットをビジュアライザーすぐ下に右揃え配置、タップで提供元切り替えシート（曲単位で即再取得・最大 32 曲メモリ保持）
- 歌詞提供元を 4 つ追加：Better Lyrics（TTML）・QQ Music（QRC）・KuGou（LRC、Better Lyrics 経由）・lrcmux（JSON）。401/429 は静かにスキップ

## v2.2.4

- スタック枠と中のカード幅・高さを完全同期（FILL 時に枠いっぱいへ伸縮、計測は 1 パス 1 回 `measure()`）
- ドラッグ中のサイズ変更を全メンバーへ同率で適用し、クイックパネルの幅／高さ −／＋も同期

## v2.2.3

- ドラッグ編集クラッシュを緊急修正（1 計測パス 1 回 `measure()`、`Constraints.Infinity` 不使用）

## v2.2.2 / v2.2.1 / v2.2.0

- v2.2.2〜3：スタックのスライド＋フェード、最大サイズ揃え、タイミングバー修正、背景サイズ同期、二重 measure クラッシュ修正
- v2.2.1：歌詞タイミング調整の修正
- v2.2.0：スタックの上下スワイプ・スライド／フェード表示

## v2.1.x（最終 v2.1.25）

- 編集 UI 改善（配置制限解除、未保存警告、クイックパネル移動・折りたたみ、カード設定直行、スタック合体・リサイズ、横画面プレーヤー再設計）
- 歌詞提供元の合議判定（4-gram＋Jaccard 係数 0.25）と `LyricsCandidateChooser` のメタデータ厳格化
- コード大掃除・全 UI M3E・テスト整理・大ファイル分割
- レイアウトライブラリと時間帯切り替え（v2.1.0）、カスタムレイアウト最大 30 件、リアルタイムプレビュー

## v2.0.0 〜 v2.0.10

- ウィジェット基盤、Custom スロット、自由配置、RSS ニュース（カード／テロップ）、時間帯別自動切り替え
- 通知スクロール修正

## v1.x（最終 v1.9.33）

- v1.9.x：プレーヤーモード、単語・文字単位のカラオケ表示、背景ボーカル（TTML `x-bg`）、LRCLIB Lyricsfile の単語同期、長押し・曲別タイミング調整、ロングトーン演出、Unison 歌詞、自分の歌詞ファイル取り込み、再生統計、横画面対応
- v1.8.x：無認証の複数提供元チェーン、再生統計（at Music 移植）、音連動アンビエント、本番／疑似の設定分離
- v1.7.x：音楽プレーヤーモード、タイミング調整、プレビュー改善
- v1.6.x：複数歌詞提供元（LRC.RED / AMLL / NetEase / LRCLIB）・単語同期・背景ボーカル・文字単位展開・タイミング調整
- v1.0〜v1.5：基本時計・バッテリー・DreamService、歌詞表示（LRCLIB）、ビジュアライザー、通知まとめ、設定整備

## 初期

- 2026-11-24：ChargeClock 開発開始（Kotlin + Jetpack Compose、DreamService ベースの充電専用スクリーンセーバー）
