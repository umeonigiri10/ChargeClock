# ChargeClock

[![License: GPL-3.0-only](https://img.shields.io/badge/License-GPL--3.0--only-blue.svg)](LICENSE)
[![Latest release](https://img.shields.io/github/v/release/umeonigiri10/ChargeClock?label=latest%20release)](https://github.com/umeonigiri10/ChargeClock/releases/latest)
[![Platform](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](#対応環境)

**ChargeClock** は、Android 端末を充電しているあいだ、時計・バッテリー情報・再生中の音楽・リアルタイム同期歌詞・通知・RSS ニュースなどを表示する **充電専用スクリーンセーバーアプリ**です。
Android 標準の `DreamService` を使うため、充電中に自動で起動し、充電ケーブルを抜くと終了します。表示する項目は自由に配置でき、端末を充電器につないでいるときの画面を自分好みに作れます。AMOLED ディスプレイを意識した黒基調の画面を基本に、Material 3 Expressive（M3E）のコンポーネントで操作画面をまとめています。

## 主な機能

- **時計・日付表示** — 24/12 時間表記、日付・曜日
- **バッテリー残量・充電情報** — バッテリー残量、充電完了／放電の残り時間推定、温度・電力・電圧・充電速度（取得できる項目のみ）
- **音楽情報の表示** — 再生中の曲名・アーティスト・アルバムアート、再生／一時停止・曲送り・シーク、シャッフル／リピート、曲⇄歌詞タブ
- **同期歌詞表示** — 行同期・単語同期・文字単位のカラオケ表示、タイミング調整、自分の `.lrc` / `.ttml` ファイルの取り込み
- **RSS ニュース表示** — RSS 2.0 / RSS 1.0 / Atom の汎用ビューア（カード／テロップ）。フィードは利用者が登録。ニュースカードは左右の横スワイプでも前後の記事へ切り替えできます（左で次・右で前）
- **通知表示** — 選択したアプリの通知をカード表示。アプリ・会話単位のまとめ、スワイプ削除／保留、ダブルタップで開く
- **自由配置レイアウト** — 時計・バッテリー・音楽・歌詞・ニュース・通知・充電情報をウィジェットとして自由に配置。プリセット、ドラッグ編集、カスタムレイアウト保存、時間帯別の自動切り替え、縦画面・横画面それぞれの配置
- **at Music（再生統計）** — 再生時間・回数、月別／年別、よく聴いた曲・アーティスト、共有カード（9:16・画像共有・X で共有）
- **そのほか** — オーディオビジュアライザー（Android 標準 `Visualizer` による FFT 解析）、Material You ダイナミックカラー（初期値はジャケット色ベース）・モノクロ表示・ジャケット連動の配色、画面輝度の自動（OS 追従）・夜間減光、焼き付き防止、診断（メディアセッション・歌詞取得・更新チェックの状態確認）

## ダウンロード方法

最新版の APK は **[Releases](https://github.com/umeonigiri10/ChargeClock/releases/latest)** からダウンロードできます。

- Releases の最新の安定版を開き、Assets にある `ChargeClock-vX.Y.Z.apk`（現在の最新版は `ChargeClock-v1.0.0.apk`）をダウンロードします。
- 配布は GitHub Releases のみです（アプリストアでは配布していません）。
- 古い版や過去のリリースは [Releases 一覧](https://github.com/umeonigiri10/ChargeClock/releases) から確認できます。

## インストール方法

1. Releases からダウンロードした `ChargeClock-vX.Y.Z.apk` を開きます。
2. 画面の案内に従ってインストールします（初回は端末の設定で「この提供元のアプリ」のインストールを許可する必要があります）。
3. インストールした **ChargeClock** を開きます。
4. 使う機能に応じて権限・アクセスを許可します（下表）。
5. Android の設定 → **スクリーンセーバー** で **ChargeClock** を選び、起動タイミングを「充電中」に設定します（アプリ内の「セーバー設定」ボタンからも開けます）。
6. アプリ内の「疑似スクリーンセーバーを起動」（プレビュー）でも表示を確認できます。

| 権限・アクセス | 用途 |
| --- | --- |
| 通知へのアクセス（NotificationListenerService） | 再生中のメディア情報、選択したアプリの通知、at Music |
| 音声取得権限（RECORD_AUDIO） | オーディオビジュアライザー（出力音の FFT 解析のみ。録音・保存・送信はしません） |
| インターネット（INTERNET） | オンライン歌詞の取得、RSS ニュース、OGP 画像、更新の確認 |
| 通知（POST_NOTIFICATIONS） | 新しい版のお知らせ（Android 13 以降） |
| ネットワーク状態（ACCESS_NETWORK_STATE）・起動完了（RECEIVE_BOOT_COMPLETED） | バックグラウンドの更新確認（JobScheduler） |
| 振動（VIBRATE）・WAKE_LOCK・MODIFY_AUDIO_SETTINGS | ハプティック、スクリーンセーバー表示、音量連携 |

> 通知本文は画面を見られる位置にいる人にも見えます。共有スペースでは対象アプリを絞るか、本文表示をオフにしてください。

## 初期設定・使い方

アプリを開くと、設定画面の上部に **「疑似スクリーンセーバーを起動」** と、端末設定へのショートカット **「セーバー設定」**、**「音楽連携を許可」**（許可済みなら「音楽連携: ON」）があります。

1. **スクリーンセーバーとして使う**
   アプリ内の「セーバー設定」から Android のスクリーンセーバー設定を開き、**ChargeClock スクリーンセーバー** を選んで起動タイミングを「充電中」にします。設定画面の下部にも同じ案内（「使うには：セーバー設定で ChargeClock を選び、起動タイミングを『充電中』に」）が表示されます。
2. **音楽・通知を表示する**
   アプリ上部の「音楽連携を許可」から通知へのアクセスを許可します。再生中の曲情報・アルバムアート・通知カード・at Music の集計が使えるようになります。
3. **見た目を確認する**
   「疑似スクリーンセーバーを起動」で、充電中に表示される画面をプレビューできます。レイアウトは **画面設定 → レイアウト** から選び、ドラッグでウィジェットの位置・大きさを編集して保存できます。**時間帯切り替え** で、本番・疑似それぞれの時間帯ごとに表示するレイアウトを設定できます。
4. **表示する項目を設定する**
   各ウィジェット（時計・バッテリー・音楽・歌詞・ニュース・通知・充電情報）の表示 ON/OFF や詳細は、レイアウト編集画面のカテゴリー（時計・日付／音楽・歌詞／ニュース／通知／充電 など）から設定します。
5. **歌詞を表示する**
   レイアウト編集画面の「歌詞」設定で歌詞表示をオンにし、必要に応じて提供元の有効・無効と優先順位を設定します。自分の `.lrc` / `.ttml` ファイルを取り込んで表示することもできます（提供元の詳細は [歌詞の提供元とクレジット](#歌詞の提供元とクレジット)）。
6. **RSS ニュースを表示する**
   レイアウト編集画面の「ニュース」設定から、表示したい RSS フィードの URL を登録します。
7. **通知を表示する**
   レイアウト編集画面の「メッセージ通知」設定から、通知を表示する対象アプリを選びます。通知へのアクセスが未許可の場合は先に許可してください。
8. **at Music（再生統計）を見る**
   設定画面の **基本設定 → at Music** から、集計の ON/OFF や月別・年別の再生統計（再生時間・回数、よく聴いた曲・アーティスト、共有カード）を確認できます。
9. **アップデートする**
   **サポート → 更新を確認**（または新しい版が見つかったときの通知）から確認できます。新しい版があるときは「アップデートあり」カードをタップし、**「ブラウザで開く」** を押すと、GitHub Releases にある該当 APK のダウンロードページが外部ブラウザで開きます（1タップ直リンク）。
   - アプリ内でのダウンロード・自動インストールは行いません（`REQUEST_INSTALL_PACKAGES` 権限も要求しません）。ダウンロードした APK は、端末のファイル管理アプリやブラウザのダウンロード一覧から開いてインストールしてください。
   - 更新の確認は GitHub Releases API（`api.github.com`）を読みます。通信できないときや新しい版が無いときは、静かに「最新です」「確認できませんでした」と表示します。

## 対応環境

| 項目 | 内容 |
| --- | --- |
| 対応 Android | Android 8.0（API 26）以降 |
| スクリーンセーバー | Android 標準の DreamService（Android の設定 → スクリーンセーバーから選択） |
| 画面の向き | 縦画面・横画面に対応（レイアウトごとに設定） |
| 権限 | 通知へのアクセスは任意（許可しなくても時計・バッテリーなどは使えます） |

開発環境・ビルド方法・技術構成（Kotlin / Jetpack Compose、SDK バージョン、アプリ ID など）は [`CONTRIBUTING.md`](CONTRIBUTING.md) にまとめています。

## プライバシー・権限・通信について

- アカウント登録は不要です。広告・アクセス解析 SDK はありません。開発者のサーバーへ利用者のデータを送る仕組みもありません。
- 歌詞の取得先・登録した RSS フィード・更新の確認先（GitHub）へは、端末から直接通信します。
- 詳しくは **[`PRIVACY_POLICY.md`](PRIVACY_POLICY.md)** を参照してください。

### 外部との通信先

| 機能 | 通信先 | 送る情報 |
| --- | --- | --- |
| 歌詞の取得（歌詞表示が ON で曲を再生中） | 有効な歌詞提供元（下記「歌詞の提供元とクレジット」の6つ） | 曲名・アーティスト名・曲の長さ（秒）、IP アドレス、User-Agent。LRC.RED に送るときだけ User-Agent に連絡先メールアドレスを含めます |
| RSS ニュース（フィード登録時・更新時） | 利用者が登録した RSS フィードの URL | IP アドレス、User-Agent など |
| 更新の確認（アプリを開いたとき・バックグラウンドの定期確認） | GitHub Releases API（`api.github.com`） | IP アドレス、User-Agent。取得するのは版名・変更点・ダウンロード URL などの公開情報のみ |

- 通知・メディア情報は端末内で読み取り、外部へ送信しません（歌詞取得のため曲名・アーティスト名を送る場合を除く）。
- 歌詞のキャッシュは端末内のアプリ専用キャッシュ領域に最大 30 日程度（見つからなかった記録は 3 日程度）保存します。設定 → 診断 → 歌詞キャッシュ から削除できるほか、Android の標準機能（設定 → アプリ → ストレージ → キャッシュを削除、またはアプリデータを消去／アンインストール）でも削除できます。
- アプリはバックアップを無効にしています（`android:allowBackup="false"`）。

## FAQ

### 充電してもスクリーンセーバーが起動しません

Android の設定 → スクリーンセーバー（またはアプリ内の「セーバー設定」）で **ChargeClock スクリーンセーバー** を選び、起動タイミングを「充電中」に設定してください。端末や省電力設定によっては、充電中でもロック画面や通知が優先されることがあります。

### 曲名・アルバムアート・通知が表示されません

アプリ上部の「音楽連携を許可」から、通知へのアクセス（NotificationListenerService）を許可してください。許可後、一度音楽を再生し直すと情報が反映されます。通知カードは、レイアウト編集画面の「メッセージ通知」設定で対象アプリを選ぶ必要があります。

### 歌詞が表示されません

次の点を確認してください。

- レイアウト編集画面の「歌詞」設定で歌詞表示がオンになっているか
- 再生中の曲名・アーティスト名が、歌詞提供元のデータと一致するか
- 端末がインターネットに接続されているか
- 設定 → 診断 の「歌詞取得の診断」で、どの提供元で失敗したかを確認する

提供元から見つからない曲は表示されません。自分の `.lrc` / `.ttml` ファイルを取り込んで表示することもできます。

### 歌詞のクレジット表記を消せますか

消せません。歌詞を表示しているときは、提供元のクレジット（`Lyrics by lrc.red` など）が必ず表示されます。提供元の利用条件（LRC.RED・Unison のクレジット義務など）に従うための表示です。

### アプリ内でアップデートや APK のインストールはできますか

できません。新しい版は「外部ブラウザで GitHub Releases のダウンロードページを開く」方式です。アプリは `REQUEST_INSTALL_PACKAGES` 権限を要求せず、APK のダウンロードや自動インストールも行いません。ダウンロードした APK はファイル管理アプリやブラウザから開いてインストールしてください。

### 音声の録音・送信はされますか

されません。RECORD_AUDIO はオーディオビジュアライザーのために出力音を解析する（Android `Visualizer` の FFT）だけで、録音・保存・外部送信は行いません。

### データの保存先と削除方法は

設定・レイアウト・at Music の集計・取り込んだ歌詞ファイルは端末内のアプリ専用領域に保存され、アプリをアンインストールするか、アプリデータを消去するまで残ります。キャッシュ類は Android の標準のキャッシュ削除、またはアプリデータの消去／アンインストールで削除されます（詳細は [`PRIVACY_POLICY.md`](PRIVACY_POLICY.md)）。

## 歌詞の提供元とクレジット

| 提供元 | 形式・特徴 | クレジット表示 |
| --- | --- | --- |
| LRC.RED | TTML（単語同期・背景ボーカル） | 必須（`Lyrics by lrc.red`。`lrc.red` はリンク） |
| AMLL（AMLL TTML DB） | TTML（単語・文字同期） | 必須（`Lyrics by AMLL`。投稿者名は `submitted by ...` として表示・プロフィールへリンク） |
| Better Lyrics | TTML（単語同期） | 表示（`Lyrics by Better Lyrics`） |
| Unison | TTML / LRC（コミュニティ提供） | 必須（`Lyrics from Unison`＋投稿者名。どちらもリンク） |
| LRCLIB | LRC / Lyricsfile YAML | 表示（`Lyrics by LRCLIB`） |
| lrcmux | JSON（Deezer / YouTube Music をまとめて検索。KuGou・QQ Music・NetEase 由来の応答は除外） | 表示（`Lyrics by lrcmux`。元提供元名はリンク） |
| 自分のファイル | 端末内の `.lrc` / `.ttml`（通信しない） | 表示（`自分の歌詞ファイル`） |

- 歌詞を表示しているときは、提供元のクレジットが必ず表示されます（OFF にできません）。
- 各提供元の有効・無効と優先順位は設定から変更できます（初期状態ではすべて有効）。QQ Music・NetEase Cloud Music・KuGou は非公式ルート・規約上のリスクのため、提供元から完全に削除しています（旧設定・旧キャッシュに名前が残っていても無視されます）。
- 提供元ごとの利用条件・クレジット義務・期限・未確認事項は **[`docs/LYRICS_AUDIT.md`](docs/LYRICS_AUDIT.md)** にまとめています。

### Unison の利用条件・クレジット（Unison Community License 1.0）

Unison は「Unison Community License 1.0」（2026-11-13 発効）で提供されています。これは Unison のデータ（データベースダンプと API が返すデータ）の**編纂物としての権利**を扱うライセンスで、**歌詞本文そのものの権利は許諾しません**（歌詞の権利は作詞家・出版社に帰属します）。

- **クレジット（必須）**: Unison の歌詞を表示するアプリは、**Unison と投稿者の両方**をクレジットする必要があります。ChargeClock は歌詞表示中に `Lyrics from Unison`（`https://unison.betterlyrics.org/song/<videoId>` へのリンク）と、投稿者の `submitter.displayName`（`https://unison.betterlyrics.org/curator/<submitter.keyId>` へのリンク）を表示します。値が取得できない場合は URL を作らずテキストのみ表示します。
- **対応期限: 2027 年 2 月 7 日**（公式ドキュメント: "Apps integrating Unison have until 7 February 2027 to add it."）。これは **API を利用するアプリが帰属表示を追加する期限**であり、**ライセンス自体の有効期限ではありません**。期限後、帰属表示をしないアプリは API アクセスを失う可能性があります（"may lose access to the API"）。ChargeClock は v2.2.9 で対応済みです。
- **ライセンス自体に固定の有効期限はありません**（2026-11-13 発効）。ライセンス違反があった場合は許可が終了しますが、初回の違反で通知から 30 日以内に修正すれば許可が戻ります。
- **利用できる主体**: ①個人（自分用、または販売しないプロジェクト用）、②非営利・学校・図書館・公共団体、③オープンソースプロジェクト（アプリの全ソースが OSI 承認ライセンスで公開され、Unison の歌詞がすべてのアプリ利用者に無料。有料ティアがあっても可）。**企業・事業者は無料製品でも利用不可**（2026-11-13 から適用）。
  - ChargeClock のコードは **GPL-3.0-only（OSI 承認）** で全ソースを公開しており、Unison の歌詞はすべての利用者に無料です。
- その他の条件（[`LICENSE-DATA.md`](https://github.com/better-lyrics/unison/blob/master/LICENSE-DATA.md)）: データを販売しない・Unison の歌詞をペイウォールの背後に置かない（Keep it free）、データから作ったデータベースを公開する場合は同じライセンスで公開する（Share alike）、権利者の削除要請に従う（Honour removals）。
- 確認日: 2026-12-23（`https://docs.betterlyrics.org/unison`）、2027-01-01（`https://github.com/better-lyrics/unison/blob/master/LICENSE-DATA.md`）。

歌詞本文・楽曲・提供元データは各権利者に帰属し、このリポジトリのコードライセンス（GPL-3.0-only）には含まれません。

## ライセンス

このリポジトリの**コード**は **GNU General Public License v3.0 only（GPL-3.0-only）** の下で公開されています。
詳細は [`LICENSE`](LICENSE) を参照してください（`Copyright (C) 2026 umeonigiri10`）。

- **歌詞本文・楽曲・提供元データ・商標**はこのライセンスに含まれず、各権利者・提供元の条件に従います（[`docs/LYRICS_AUDIT.md`](docs/LYRICS_AUDIT.md)・[`docs/LICENSES_AUDIT.md`](docs/LICENSES_AUDIT.md)）。
- サードパーティのフォントとして **Anton フォント**（SIL Open Font License 1.1）を含みます。ライセンス文は [`licenses/Anton-OFL.txt`](licenses/Anton-OFL.txt) を参照してください。

## クレジット・謝辞

- **at Music のデザイン・UI**: うらん（`@zip629`）の『Music Widget』（v4.0.2）の at Music 画面・共有カードのデザインと実装を、本人の承諾を得て ChargeClock 用に取り込んでいます。
- **Anton フォント**（`app/src/main/res/font/anton_regular.ttf`、at Music の見出しと数字）: Copyright 2020 The Anton Project Authors、SIL Open Font License 1.1（[`licenses/Anton-OFL.txt`](licenses/Anton-OFL.txt)）。

## お問い合わせ・不具合報告

- **お問い合わせフォーム**（設定 → **サポート → お問い合わせ・不具合報告** からも開けます。端末・OS とアプリのバージョンを自動入力）:
  https://docs.google.com/forms/d/e/1FAIpQLSdOLJZJ9BqRD4m_QNzRlBOpZkDfyRcf4sJAe3T9ubXwnt2lkQ/viewform
- **GitHub Issues**: https://github.com/umeonigiri10/ChargeClock/issues
- 連絡先メールアドレス: `umeonigiri334@gmail.com`

不具合報告の際は、**歌詞本文・歌詞ファイル・署名鍵・パスワード・トークン・個人情報は書かないでください。**

## ドキュメント

- [`docs/LYRICS_AUDIT.md`](docs/LYRICS_AUDIT.md) — 歌詞提供元の全経路監査（利用条件・クレジット・キャッシュ）
- [`docs/LYRICS_METADATA_DESIGN.md`](docs/LYRICS_METADATA_DESIGN.md) — 提供元情報を失わない歌詞データ設計
- [`docs/LICENSES_AUDIT.md`](docs/LICENSES_AUDIT.md) — 依存ライブラリとライセンスの監査
- [`docs/DESIGN_SYSTEM.md`](docs/DESIGN_SYSTEM.md) — デザインシステム基準
- [`PRIVACY_POLICY.md`](PRIVACY_POLICY.md) — プライバシーポリシー
- [`CHANGELOG.md`](CHANGELOG.md) — 変更履歴
- [`CONTRIBUTING.md`](CONTRIBUTING.md) — コントリビューションの案内・開発環境・ビルド方法
