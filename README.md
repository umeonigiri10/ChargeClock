# ChargeClock

> **ドラフト注意**：このリポジトリは ChargeClock の **公開準備用（Private）** です。
> 一般公開・Public への切り替え・一般向け APK 配布はまだ行っていません。
> ライセンスは **GPL-3.0-only** に確定しました（`LICENSE` と `docs/LICENSES_AUDIT.md` を参照。コードのみに適用され、歌詞本文・楽曲・提供元データは各権利者に帰属します）。

**ChargeClock** は、Android 端末を充電しているあいだ、時計・バッテリー情報・再生中の音楽・リアルタイム同期歌詞・通知・RSS ニュースなどを表示する **充電専用スクリーンセーバーアプリ**です。
Android 標準の `DreamService` を使い、充電中に起動します。AMOLED ディスプレイを意識した黒基調の画面を基本とし、Material 3 Expressive（M3E）のコンポーネントで操作画面をまとめています。

## 主な機能

- **時計・バッテリー・充電情報**：24/12 時間表記、日付・曜日、バッテリー残量、充電完了（80%・100%）／放電（20%・0%）の残り時間推定（推定値）、温度・電力・電圧・充電速度（取得できる項目のみ）
- **ウィジェット・レイアウト**：時計・バッテリー・音楽・歌詞・ニュース・通知・充電情報をウィジェットとして配置。プリセット（Standard / Music / Dashboard / Minimal / Custom）、自由配置、ドラッグ編集、最大 30 件のカスタムレイアウト保存、時間帯別の自動切り替え
- **音楽プレーヤーモード**：再生中の曲名・アーティスト・アルバムアート、再生／一時停止・曲送り・シーク、ジャケットをタップしてプレーヤー表示へ。曲⇄歌詞タブ、通知 1 件スロット。歌詞拡大モード（歌詞タブ）ではクレジットを上=投稿者（`submitted by 〜`）・下=提供元（`Lyrics from Unison` など）の2行で曲名・アーティスト名の横（右側）に表示（v2.3.5）。通常画面ではアーティスト名と同じ行の右端に表示（v2.3.6）
- **リアルタイム同期歌詞**：行同期・単語同期・文字単位のカラオケ表示、背景ボーカル（TTML の `x-bg`）、間奏の「・・・」、タイミング調整、文字サイズ調整、自分の `.lrc` / `.ttml` ファイルの取り込み
- **歌詞提供元**：LRC.RED / AMLL / Better Lyrics / Unison / LRCLIB / lrcmux と「自分のファイル」（v2.2.10 で非公式ルートの QQ Music・NetEase Cloud Music・KuGou をコードから削除。v2.3.0 で lrcmux の KuGou 等由来も除外し、Unison は ETag / `If-None-Match` で再検証）。設定で有効・無効と優先順を変更可能。`Lyrics by 〜` のクレジットから曲単位で提供元を切り替え可能
- **オーディオビジュアライザー**：Android 標準 `Visualizer` による 30fps 対数バンド FFT（曲タブと通常画面）
- **メッセージ通知**：選択したアプリの通知をカード表示。アプリ・会話単位のまとめ、スワイプ削除／保留
- **デザイン**：Material You ダイナミックカラー、モノクロ表示、壁紙／アルバムアート由来の配色、アンビエント、動きの強さ調整
- **明るさ・焼き付き防止**：画面輝度、ピクセルシフト、夜間減光、省電力表示、充電ケーブル抜去での終了
- **RSS ニュース**：RSS 2.0 / RSS 1.0 / Atom の汎用ビューア（カード／テロップ）。フィードは利用者が登録
- **再生統計**：再生時間・回数、月別／年別、Top 曲・アーティスト、直近 7 日グラフ、共有カード
- **診断**：メディアセッションの状態、歌詞取得の途中経過（提供元ごとの結果）

## 対応環境

| 項目 | 内容 |
| --- | --- |
| 対応 Android | Android 8.0（API 26）以降 |
| Compile / Target SDK | API 37 |
| 言語・UI | Kotlin / Jetpack Compose / Material 3 Expressive |
| スクリーンセーバー | Android `DreamService` |
| ビルド環境 | JDK 17 / Gradle 9.3.1 / Android Gradle Plugin 9.1.1 / Kotlin Compose Compiler Plugin 2.2.10 |

## 導入手順（開発者向け・ドラフト）

現在、一般向けの配布ページやストア掲載はありません。ソースからビルドして自分の端末に入れる手順だけを記載します。

1. このリポジトリを取得し、下の「ビルド方法」で Debug APK を作成します。
2. APK を端末にインストールし、ChargeClock を起動します。
3. 使う機能に応じて権限を許可します。

   | 権限・アクセス | 用途 |
   | --- | --- |
   | 通知へのアクセス（NotificationListenerService） | 再生中のメディア情報、選択したアプリの通知、再生統計 |
   | 音声取得権限（RECORD_AUDIO） | オーディオビジュアライザー（再生音の出力ミックスを FFT 解析するため。録音・保存・送信はしません） |
   | インターネット（INTERNET） | オンライン歌詞の取得、RSS ニュース、OGP 画像の取得 |
   | 振動（VIBRATE） | 設定操作時のハプティック |

4. Android の設定 → スクリーンセーバーで ChargeClock を選び、起動条件を「充電中」に設定します。
5. アプリ内のプレビュー（疑似スクリーンセーバー）でも確認できます。DreamService としての画面とプレビューで設定は分けて管理できます。

> 通知本文は画面を見られる位置にいる人にも見えます。共有スペースでは対象アプリを絞るか、本文表示をオフにしてください。

## 歌詞提供元とクレジット

| 提供元 | 形式・特徴 | クレジット表示 |
| --- | --- | --- |
| LRC.RED | TTML（単語同期・背景ボーカル） | 必須（`Lyrics by lrc.red`） |
| AMLL（AMLL TTML DB） | TTML（単語・文字同期） | 表示（推奨情報あり） |
| Better Lyrics | TTML（単語同期） | 表示 |
| Unison | TTML / LRC（コミュニティ提供） | 必須（`Lyrics from Unison`＋投稿者クレジット。期限 2027-02-07） |
| LRCLIB | LRC / Lyricsfile YAML | 表示 |
| lrcmux | JSON（Deezer / KuGou / YouTube Music 集約） | 表示 |

> v2.2.10 で、非公式ルートで利用規約上のリスクがあった **QQ Music・NetEase Cloud Music・KuGou** の3提供元をコードから完全に削除しました（残る通信提供元は上記6つ＋「自分のファイル」）。旧設定や旧キャッシュに削除済みの提供元の名前が残っていても読み込み時に安全に無視されます。

歌詞拡大モード（プレーヤーの歌詞タブ）では、提供元クレジットを **上段＝投稿者（`submitted by 〜`）・下段＝提供元（`Lyrics from Unison` など）の2行** で表示します（投稿者が分かる提供元のみ上段が出ます）。v2.3.8 からクレジットは **歌詞の上**（縦画面はミニヘッダーの下・歌詞エリアの上、横画面は右ペインの歌詞一覧の上。歌詞ブロックと同じ幅 86% に右揃え）に置き、曲名・歌手名はヘッダー／左ペインの幅いっぱいを使えます。歌詞の1行は2行に収まらない場合に3行目まで折り返して表示します（1〜2行で収まる歌詞の間隔は従来どおり。v2.3.8 で描画幅を計測と完全に一致させ、3行目の切れを修正）。 v2.3.9 からは、横画面のジャケット拡大モード（曲タブ）の右ペインにも、1行プレビューの代わりに歌詞拡大モードと同じ複数行の歌詞表示（最大3行・行タップでシーク・歌詞が無い曲では空白のまま）を置いています。歌詞拡大モードの前後の行は、計測・現在行と同じ SemiBold で描いて折り返しを現在行（大きい時）にそろえました。 v2.3.10 では、自由配置で合体（スタック）したニュースカードが、起動直後の「取得中」の小さい枠で測ったまま固定されて下が切れる不具合を根本修正し（計測パスは見出し2行・画像・配信元/日時の仮カードで測る）、配置編集画面の上部操作バーと合体切り替えチップを見やすくしました（スモーク色のフローティングピル・高コントラストのチップ）。

提供元ごとの利用条件・クレジット義務・期限・未確認の権利関係は **`docs/LYRICS_AUDIT.md`** にまとめています。
公開前に必ず確認してください（特に Unison の帰属表示と 2027-02-07 の期限、LRC.RED のリンク義務）。

## ビルド方法

### 必要な環境

- JDK 17
- Gradle 9.3.1
- Android SDK Platform 37.0 / Build Tools 36.0.0

### Debug APK のビルド

```bash
gradle assembleDebug
```

生成先：`app/build/outputs/apk/debug/app-debug.apk`

### 署名について

署名鍵・パスワードはリポジトリに含めていません。ビルドする環境で次のどちらかを用意します。

- 環境変数 `KEYSTORE_PATH` / `KEYSTORE_PASSWORD` / `KEY_ALIAS` / `KEY_PASSWORD`
- リポジトリ直下の `keystore.properties`（`storeFile` / `storePassword` / `keyAlias` / `keyPassword`。`.gitignore` 済み）

鍵が無い場合は Debug は端末／環境のデバッグ鍵（無ければ署名なし）、Release は署名なしでビルドされます。
**既存の配布版と同じ署名鍵でないと上書き更新できない**ため、公開・配布用の鍵はリポジトリ外で安全に管理してください。

### 歌詞連絡先メールアドレス（lrc.red 用）

LRC.RED の API 利用条件は User-Agent にアプリ名・リンク・連絡先メールアドレスを含めることです。
v2.3.0 から、公開用の連絡先 `umeonigiri334@gmail.com` を `app/build.gradle.kts` の既定値にしています
（個人用のメールアドレスは使いません）。ビルド時に差し替える場合は環境変数または Gradle プロパティで指定します。

```bash
LYRICS_CONTACT_EMAIL=your-contact@example.com gradle assembleDebug
# または
gradle assembleDebug -PlyricsContactEmail=your-contact@example.com
```

明示的に空を渡した場合、User-Agent にはプロジェクト URL だけが入ります（その状態では LRC.RED の利用条件を満たしません）。

### ユニットテスト

```bash
gradle testDebugUnitTest
```

> v2.3.0 で歌詞まわりのテストを現行仕様（6提供元・厳格な候補判定・キャッシュ v7）に更新し（歌詞パッケージ 243 件すべてパス）、v2.3.1 で v1.9〜v2.1 の画面再構成に追従していなかった古い UI テストを整理しました（UI テスト 16 クラス 167 件、全体 1,474 件すべてパス）。

## GitHub Actions（CI）

`.github/workflows/android-ci.yml` は **開発用の Debug APK をビルドして Artifact に保存するだけ** のワークフローです。

- 一般公開用の Release 作成、タグ付け、公開ダウンロードページへのアップロードは行いません。
- 署名鍵・Secrets は使いません。
- Artifact はリポジトリのコラボレーターのみ取得できます（保持 7 日）。

## プライバシー

取得する情報・端末内処理・外部通信の整理は **`PRIVACY_POLICY.md`**（ドラフト）を参照してください。
要点：アカウント不要、広告・解析 SDK なし、開発者のサーバーへのデータ送信なし。歌詞取得・RSS 取得のため、選択した提供元・登録したフィードへ曲名やアーティスト名などの必要な情報だけを端末から直接送信します。

## ドキュメント

- [`docs/LYRICS_AUDIT.md`](docs/LYRICS_AUDIT.md) — 歌詞提供元の全経路監査（利用条件・クレジット・キャッシュ・v2.3.0 での lrcmux 除外と Unison ETag 対応）
- [`docs/LYRICS_METADATA_DESIGN.md`](docs/LYRICS_METADATA_DESIGN.md) — 提供元情報（provider / songId / providerUrl / submitter / submitterUrl / etag / fetchedAt / licenseStatus）を失わないデータ設計と v2.3.0 実装状況
- [`docs/LICENSES_AUDIT.md`](docs/LICENSES_AUDIT.md) — 依存ライブラリと AMLL・各プロジェクトのライセンス監査、GPL-3.0-only 確定の記録
- [`PRIVACY_POLICY.md`](PRIVACY_POLICY.md) — プライバシーポリシー（ドラフト）
- [`CHANGELOG.md`](CHANGELOG.md) — 変更履歴（ドラフト）
- [`CONTRIBUTING.md`](CONTRIBUTING.md) — コントリビューションの案内（ドラフト）

## このリポジトリについて（分離方針）

- このリポジトリは、開発本家（Private の `umeonigiri10/charge-screensaver`）のコードを元に、公開候補として整理した **クリーンな初回コミット** から始まっています。
- 開発本家の Git 履歴はコピーしていません（過去の履歴に署名鍵などが含まれていたため）。
- 開発本家とこのリポジトリの同期は当面 **手動・レビュー制** です。自動同期は実装していません。
- まだ **Private** です。Public への切り替え・公開告知・一般向け APK 配布は行っていません。

## 不具合・改善案

GitHub の Issues にある不具合報告テンプレートからお願いします。
**歌詞本文・歌詞ファイル・署名鍵・パスワード・トークン・個人情報は書かないでください。**

## ライセンス

このリポジトリの**コード**は **GNU General Public License v3.0 only（GPL-3.0-only）** の下で公開されています。
詳細は `LICENSE` を参照してください（`Copyright (C) 2026 umeonigiri10`）。

- GPL-3.0-only は OSI 承認ライセンスであり、Unison の「オープンソースプロジェクト」条件（全ソースを OSI 承認ライセンスで公開し、Unison 歌詞を全ユーザー無料で提供）を満たします。
- **歌詞本文・楽曲・提供元データ・商標**はこのライセンスに含まれず、各権利者・提供元の条件に従います（`docs/LYRICS_AUDIT.md`・`docs/LICENSES_AUDIT.md`）。
- 経緯と検討内容は `docs/LICENSES_AUDIT.md` を参照してください。
