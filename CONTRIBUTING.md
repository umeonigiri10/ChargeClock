# Contributing

ChargeClock への関心をお寄せいただきありがとうございます。コントリビューションの前に以下を確認してください。

## 不具合・改善案の報告

- GitHub Issues の「不具合報告（Bug report）」テンプレートを使ってください。
- **歌詞本文・歌詞ファイル（.lrc / .ttml など）・署名鍵・パスワード・API キー・トークン・個人情報（メールアドレス、住所、電話番号など）を Issue や PR に書かないでください。**
- スクリーンショットに通知内容や個人情報が写っていないか確認してください。
- 端末名・Android バージョン・ChargeClock のバージョン・関係する機能（歌詞提供元など）を書いてください。
- 曲について触れるときは、曲名・アーティスト名だけに留め、歌詞本文は引用しないでください。

## プルリクエストの前に

1. Issue で変更内容を相談するか、小さな修正は直接 PR にしてください。
2. 変更は目的に沿って小さく保ち、無関係なリファクタリングを含めないでください。
3. 既存の音楽プレーヤー設定・歌詞表示・歌詞クレジット表示を壊さないでください。
4. **歌詞提供元のクレジット表示を削除・弱化しないでください。** 特に LRC.RED と Unison はクレジット表示が利用条件です（`docs/LYRICS_AUDIT.md` 参照）。
5. 歌詞提供元を追加・変更する場合は、利用条件・クレジット義務・キャッシュ条件を確認し、`docs/LYRICS_AUDIT.md` を更新してください。確認できない条件を「問題なし」と書かず「未確認」と明記してください。
6. 実楽曲の歌詞・歌詞キャッシュをリポジトリに含めないでください。テスト用の歌詞サンプルは自作の短いものにしてください。
7. 署名鍵・keystore・`keystore.properties`・連絡先メールアドレス・ローカルパスなどの秘密情報・個人情報をコミットしないでください。
8. 一般公開用の Release 作成や、配布用の署名済み APK を PR に含めないでください。

## 技術構成

| 項目 | 内容 |
| --- | --- |
| 言語・UI | Kotlin / Jetpack Compose / Material 3 Expressive（M3E） |
| スクリーンセーバー | Android `DreamService` |
| 対応 Android | Android 8.0（API 26）以降（`minSdk` 26） |
| Compile / Target SDK | API 37 |
| アプリ ID | `com.umeonigiri.chargeclock`（`namespace` は `com.umeonigiri.chargescreensaver`） |
| 依存方針 | 新しい HTTP ライブラリは追加せず、標準の `HttpURLConnection` と独自パーサーを使う |

## 開発環境と確認

- JDK 17 / Gradle 9.3.1（`gradlew` は同梱していません） / Android Gradle Plugin 9.1.1 / Android SDK Platform 37.0 / Build Tools 36.0.0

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

変更した箇所に関係するユニットテストが通ることを確認してください。

## コードのスタイル

- Kotlin / Jetpack Compose。UI は Material 3 Expressive（M3E）の既存パターンに合わせてください。
- 既存のファイル構成・命名・コメントの言語（日本語）に合わせてください。
- 新しい HTTP ライブラリは追加せず、標準の `HttpURLConnection` と手書きパーサーを使う方針です（APK サイズ・ライセンス・依存の単純化のため）。
- 歌詞データのキャッシュ形式を変える場合は `LyricsCacheCodec` の版と後方互換を確認してください。

## ライセンスとコントリビューションの扱い

このリポジトリの**コード**は **GNU General Public License v3.0 only（GPL-3.0-only）** です（`LICENSE` / `docs/LICENSES_AUDIT.md`）。
コントリビューションは同じ GPL-3.0-only の下で受け入れます。歌詞本文・楽曲・提供元データ・商標はこのライセンスに含まれず、各権利者・提供元の条件に従います。
