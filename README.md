# ChargeClock

[![License: GPL-3.0-only](https://img.shields.io/badge/License-GPL--3.0--only-blue.svg)](LICENSE)
[![Latest release](https://img.shields.io/github/v/release/umeonigiri10/ChargeClock?label=latest%20release)](https://github.com/umeonigiri10/ChargeClock/releases/latest)
[![Platform](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)](#対応環境)

**ChargeClock** は、Android 端末を充電しているあいだ、時計・バッテリー情報・再生中の音楽・リアルタイム同期歌詞・通知・RSS ニュースなどを表示する **充電専用スクリーンセーバーアプリ**です。
Android 標準の `DreamService` を使い、充電中に自動で起動します。AMOLED ディスプレイを意識した黒基調の画面を基本に、Material 3 Expressive（M3E）のコンポーネントで操作画面をまとめています。

## 主な機能

- **時計・バッテリー・充電情報** — 24/12 時間表記、日付・曜日、バッテリー残量、充電完了／放電の残り時間推定、温度・電力・電圧・充電速度（取得できる項目のみ）
- **ウィジェット・レイアウト** — 時計・バッテリー・音楽・歌詞・ニュース・通知・充電情報をウィジェットとして自由に配置。プリセット、ドラッグ編集、カスタムレイアウト保存、時間帯別の自動切り替え、縦画面・横画面それぞれの配置
- **音楽プレーヤーモード** — 再生中の曲名・アーティスト・アルバムアート、再生／一時停止・曲送り・シーク、シャッフル／リピート、曲⇄歌詞タブ
- **リアルタイム同期歌詞** — 行同期・単語同期・文字単位のカラオケ表示、タイミング調整、自分の `.lrc` / `.ttml` ファイルの取り込み
- **オーディオビジュアライザー** — Android 標準 `Visualizer` による対数バンド FFT（曲タブと通常画面）
- **通知カード** — 選択したアプリの通知をカード表示。アプリ・会話単位のまとめ、スワイプ削除／保留
- **RSS ニュース** — RSS 2.0 / RSS 1.0 / Atom の汎用ビューア（カード／テロップ）。フィードは利用者が登録
- **at Music（再生統計）** — 再生時間・回数、月別／年別、よく聴いた曲・アーティスト（テーマ連動の M3 図形バッジ・Anton フォントの見出しと数字、詳細は2タブ横スワイプ＋検索、再生中の行をピルで強調）、共有カード（9:16・画像共有・X で共有）
- **デザイン・明るさ** — Material You ダイナミックカラー（初期値はジャケット色ベース・ジャケットが無い／白黒のときは壁紙へ）、モノクロ表示、ジャケット連動の配色、画面輝度の自動（OS 追従）・夜間減光、焼き付き防止、充電ケーブル抜去での終了
- **診断** — メディアセッション、歌詞取得、更新チェック・通知の状態を画面で確認

## 対応環境

| 項目 | 内容 |
| --- | --- |
| 対応 Android | Android 8.0（API 26）以降 |
| Compile / Target SDK | API 37 |
| 言語・UI | Kotlin / Jetpack Compose / Material 3 Expressive |
| スクリーンセーバー | Android `DreamService` |
| アプリ ID | `com.umeonigiri.chargeclock` |

## インストール

最新版は **[Releases](https://github.com/umeonigiri10/ChargeClock/releases/latest)** からダウンロードできます。

1. Releases の最新の安定版から `ChargeClock-vX.Y.Z.apk` をダウンロードします。
2. APK を開き、画面の案内に従ってインストールします（初回は端末の設定で「この提供元のアプリ」を許可する必要があります）。
3. インストールした **ChargeClock** を開きます。
4. 使う機能に応じて権限・アクセスを許可します（下表）。
5. Android の設定 → **スクリーンセーバー** で **ChargeClock** を選び、起動タイミングを「充電中」に設定します。
6. アプリ内のプレビュー（疑似スクリーンセーバー）でも表示を確認できます。

| 権限・アクセス | 用途 |
| --- | --- |
| 通知へのアクセス（NotificationListenerService） | 再生中のメディア情報、選択したアプリの通知、at Music |
| 音声取得権限（RECORD_AUDIO） | オーディオビジュアライザー（出力音の FFT 解析のみ。録音・保存・送信はしません） |
| インターネット（INTERNET） | オンライン歌詞の取得、RSS ニュース、OGP 画像、更新の確認 |
| 通知（POST_NOTIFICATIONS） | 新しい版のお知らせ（Android 13 以降） |
| ネットワーク状態（ACCESS_NETWORK_STATE）・起動完了（RECEIVE_BOOT_COMPLETED） | バックグラウンドの更新確認（JobScheduler） |
| 振動（VIBRATE）・WAKE_LOCK・MODIFY_AUDIO_SETTINGS | ハプティック、スクリーンセーバー表示、音量連携 |

> 通知本文は画面を見られる位置にいる人にも見えます。共有スペースでは対象アプリを絞るか、本文表示をオフにしてください。

## アップデート

- 設定 → **サポート → 更新を確認**（または新しい版が見つかったときの通知）から更新できます。
- 新しい版があるときは「アップデートあり」カードをタップし、**「ブラウザで開く」** を押すと、GitHub Releases にある該当 APK のダウンロードページが外部ブラウザで開きます（1タップ直リンク）。
- アプリ内でのダウンロード・自動インストールは行いません（`REQUEST_INSTALL_PACKAGES` 権限も要求しません）。ダウンロードした APK は、端末のファイル管理アプリやブラウザのダウンロード一覧から開いてインストールしてください。
- 更新の確認は GitHub Releases API（`api.github.com`）を読みます。通信できないときや新しい版が無いときは、静かに「最新です」「確認できませんでした」と表示します。

## 歌詞の提供元とクレジット

| 提供元 | 形式・特徴 | クレジット表示 |
| --- | --- | --- |
| LRC.RED | TTML（単語同期・背景ボーカル） | 必須（`Lyrics by lrc.red`） |
| AMLL（AMLL TTML DB） | TTML（単語・文字同期） | 表示（推奨情報あり） |
| Better Lyrics | TTML（単語同期） | 表示 |
| Unison | TTML / LRC（コミュニティ提供） | 必須（`Lyrics from Unison`＋投稿者クレジット） |
| LRCLIB | LRC / Lyricsfile YAML | 表示 |
| lrcmux | JSON（Deezer / KuGou / YouTube Music 集約） | 表示 |

歌詞を表示しているときは、提供元のクレジットが必ず表示されます（OFF にできません）。
提供元ごとの利用条件・クレジット義務・期限は **[`docs/LYRICS_AUDIT.md`](docs/LYRICS_AUDIT.md)** にまとめています。歌詞本文・楽曲・提供元データは各権利者に帰属し、このリポジトリのライセンスには含まれません。

## プライバシー

- アカウント登録は不要です。広告・アクセス解析 SDK はありません。開発者のサーバーへ利用者のデータを送る仕組みもありません。
- 歌詞の取得先・登録した RSS フィード・更新の確認先（GitHub）へは、端末から直接通信します。
- 詳しくは **[`PRIVACY_POLICY.md`](PRIVACY_POLICY.md)** を参照してください。

## お問い合わせ・不具合報告

- **お問い合わせフォーム**（設定 → **サポート → お問い合わせ・不具合報告** からも開けます。端末・OS とアプリのバージョンを自動入力）:
  https://docs.google.com/forms/d/e/1FAIpQLSdOLJZJ9BqRD4m_QNzRlBOpZkDfyRcf4sJAe3T9ubXwnt2lkQ/viewform
- **GitHub Issues**: https://github.com/umeonigiri10/ChargeClock/issues
- 連絡先メールアドレス: `umeonigiri334@gmail.com`

不具合報告の際は、**歌詞本文・歌詞ファイル・署名鍵・パスワード・トークン・個人情報は書かないでください。**

## ビルド方法

### 必要な環境

- JDK 17
- Gradle 9.3.1（`gradlew` は同梱していません）
- Android SDK Platform 37.0 / Build Tools 36.0.0

### Debug APK

```bash
gradle assembleDebug
```

生成先: `app/build/outputs/apk/debug/app-debug.apk`

### Release APK（署名）

署名鍵・パスワードはリポジトリに含めていません。次のどちらかで用意します（`.gitignore` 済み）。

- 環境変数 `KEYSTORE_PATH` / `KEYSTORE_PASSWORD` / `KEY_ALIAS` / `KEY_PASSWORD`
- リポジトリ直下の `keystore.properties`（`storeFile` / `storePassword` / `keyAlias` / `keyPassword`）

```bash
gradle assembleRelease -PrequireReleaseSigning=true
```

`-PrequireReleaseSigning=true` を付けると、鍵が無い環境では明確に失敗します。鍵が無い場合の Debug は端末／環境のデバッグ鍵（無ければ署名なし）でビルドされます。
**配布版と同じ署名鍵でないと上書き更新できない**ため、配布用の鍵はリポジトリ外で安全に管理してください。

### 歌詞連絡先メールアドレス（LRC.RED 用）

LRC.RED の API 利用条件（User-Agent に連絡先メールアドレスを含める）のため、`app/build.gradle.kts` の既定値は `umeonigiri334@gmail.com` です。ビルド時に差し替える場合は環境変数 `LYRICS_CONTACT_EMAIL` または Gradle プロパティ `lyricsContactEmail` を指定します。

### ユニットテスト

```bash
gradle testDebugUnitTest
```

## ドキュメント

- [`docs/LYRICS_AUDIT.md`](docs/LYRICS_AUDIT.md) — 歌詞提供元の全経路監査（利用条件・クレジット・キャッシュ）
- [`docs/LYRICS_METADATA_DESIGN.md`](docs/LYRICS_METADATA_DESIGN.md) — 提供元情報を失わない歌詞データ設計
- [`docs/LICENSES_AUDIT.md`](docs/LICENSES_AUDIT.md) — 依存ライブラリとライセンスの監査
- [`docs/DESIGN_SYSTEM.md`](docs/DESIGN_SYSTEM.md) — デザインシステム基準
- [`PRIVACY_POLICY.md`](PRIVACY_POLICY.md) — プライバシーポリシー
- [`CHANGELOG.md`](CHANGELOG.md) — 変更履歴
- [`CONTRIBUTING.md`](CONTRIBUTING.md) — コントリビューションの案内

## ライセンス

このリポジトリの**コード**は **GNU General Public License v3.0 only（GPL-3.0-only）** の下で公開されています。
詳細は [`LICENSE`](LICENSE) を参照してください（`Copyright (C) 2026 umeonigiri10`）。

- **歌詞本文・楽曲・提供元データ・商標**はこのライセンスに含まれず、各権利者・提供元の条件に従います（[`docs/LYRICS_AUDIT.md`](docs/LYRICS_AUDIT.md)・[`docs/LICENSES_AUDIT.md`](docs/LICENSES_AUDIT.md)）。

## クレジット・謝辞

- **at Music のデザイン・UI**: うらん（`@zip629`）の『Music Widget』（v4.0.2）の at Music 画面・共有カードのデザインと実装を、本人の承諾を得て ChargeClock 用に取り込んでいます。
- **Anton フォント**（`app/src/main/res/font/anton_regular.ttf`、at Music の見出しと数字）: Copyright 2020 The Anton Project Authors、SIL Open Font License 1.1（[`licenses/Anton-OFL.txt`](licenses/Anton-OFL.txt)）。
