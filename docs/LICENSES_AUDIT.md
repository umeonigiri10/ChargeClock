# 依存ライブラリ・ライセンス監査（LICENSES_AUDIT）

- 確認日：**2026-12-23**
- 対象：リポジトリ `umeonigiri10/ChargeClock`（`app/build.gradle.kts`、`build.gradle.kts`、`gradle/wrapper/gradle-wrapper.properties`、`settings.gradle.kts` と、`gradle :app:dependencies --configuration releaseRuntimeClasspath` で解決された依存）
- 注意：**この文書は法的助言ではない。** 公開・配布前に必要に応じて専門家の確認を受けること。

---

## 1. 結論の要約

1. **ChargeClock は AMLL 本体（`applemusic-like-lyrics`、AGPL-3.0-only）を組み込んでいない。** 使っているのは HTTP API `api.amll.dev`（AMLL TTML DB）と TTML 形式の歌詞データのみで、TTML パーサーは ChargeClock 内の独自実装（`TtmlParser.kt`）。したがって、AMLL 本体に由来する **AGPL-3.0 のソース公開義務は現時点で発生しない**。
2. 実行時に組み込まれる依存は **AndroidX / Kotlin / kotlinx-coroutines 系（Apache-2.0）のみ**。テスト専用に JUnit 4.13.2（EPL-1.0）、org.json 20240303（Public Domain）、Robolectric 4.18.1（Apache-2.0）などがあるが、**テスト依存は配布 APK に含まれない**。
3. **プロジェクトのコードライセンスは GPL-3.0-only に確定しました（2026-12-24、依頼主の決定）**。`LICENSE` は正式な GNU General Public License v3.0（GPL-3.0-only）本文に差し替え、著作権表示はハンドル名（`Copyright (C) 2026 umeonigiri10`）としています（本名・個人メールは記載しません）。GPL-3.0-only は OSI 承認ライセンスであり、**Unison のオープンソースプロジェクト条件を満たします**。なお Unison 歌詞を全ユーザーに無料で提供する条件は別途維持が必要です（第 3 章）。
4. **歌詞データ自体はライセンスの対象外**であり、各権利者・提供元の条件に従う（`docs/LYRICS_AUDIT.md`）。「コードのライセンス」は歌詞本文の表示・再配布を許諾するものではない。

---

## 2. 利用中の依存ライブラリ一覧

### 2-1. 実行時（releaseRuntimeClasspath / APK に含まれる）

`app/build.gradle.kts` の直接依存（解決後の主なバージョン）：

| モジュール | 宣言バージョン | 解決後（2026-12-23 時点の依存解決） | ライセンス | 備考 |
| --- | --- | --- | --- | --- |
| `org.jetbrains.kotlin:kotlin-stdlib` | プラグイン 2.2.10 経由 | 2.2.20 | Apache-2.0 | Kotlin 標準ライブラリ |
| `androidx.core:core-ktx` | 1.13.1 | 1.16.0 | Apache-2.0 | AndroidX |
| `androidx.activity:activity-compose` | 1.9.3 | 1.9.3 | Apache-2.0 | AndroidX |
| `androidx.lifecycle:lifecycle-runtime-ktx` | 2.8.7 | 2.10.0 | Apache-2.0 | AndroidX |
| `androidx.compose.ui:ui` | 1.12.1 | 1.12.1 | Apache-2.0 | Jetpack Compose |
| `androidx.compose.ui:ui-graphics` | 1.12.1 | 1.12.1 | Apache-2.0 | Jetpack Compose |
| `androidx.compose.material3:material3` | 1.5.0 | 1.5.0 | Apache-2.0 | Material 3（M3E） |
| `androidx.compose.material:material-icons-core` | 1.7.8 | 1.7.8 | Apache-2.0 | アイコン |
| （推移的依存）kotlinx-coroutines, AndroidX collection/annotation/lifecycle/savedstate/graphics 等 | — | — | Apache-2.0 が主 | 標準的な AndroidX 推移依存。公開前に自動スキャンでの一覧化を推奨 |

- **追加の HTTP ライブラリ・JSON ライブラリ・歌詞ライブラリは実行時に組み込んでいない**（標準の `HttpURLConnection` と Android の `org.json`、独自パーサーを使用）。
- **AMLL 関連の実行時依存は一切ない**（`app/build.gradle.kts` に AMLL のモジュールは宣言されていない。`docs/LYRICS_AUDIT.md` のとおり API のみ利用）。

### 2-2. テスト時のみ（配布 APK に含まれない）

| モジュール | バージョン | ライセンス | 備考 |
| --- | --- | --- | --- |
| `junit:junit` | 4.13.2 | EPL-1.0 | テストランナー。配布物に含まれない |
| `org.json:json` | 20240303 | Public Domain（旧 JSON License から変更。Maven POM は Public Domain） | JVM テストで本物の `org.json` を使うため。配布物に含まれない（Android では OS の `org.json` を使用） |
| `org.robolectric:robolectric` | 4.18.1 | Apache-2.0（推移依存に BSD/ASM 等、Apache-2.0 系） | テストのみ |
| `androidx.compose.ui:ui-test-junit4` | 1.12.1 | Apache-2.0 | テストのみ |
| `androidx.compose.ui:ui-test-manifest` | 1.12.1 | Apache-2.0 | `debugImplementation`（Debug ビルドのみ。Release APK には含まれない） |

### 2-3. ビルドツール（配布物に含まれない）

| ツール | バージョン | ライセンス |
| --- | --- | --- |
| Android Gradle Plugin（`com.android.application`） | 9.1.1 | Apache-2.0 |
| Kotlin Compose Compiler Plugin（`org.jetbrains.kotlin.plugin.compose`） | 2.2.10 | Apache-2.0 |
| Gradle | 9.3.1（wrapper properties） | Apache-2.0 |

> 推移的依存の一部には Apache-2.0 以外（BSD-3-Clause、MIT、EPL など）が混ざる可能性がある。ビルドツール・テスト依存は再配布に影響しないが、**公開前に Gradle の依存レポートやライセンススキャン（例：`licensee`、OWASP Dependency-Check 等）で依存の全件とライセンスを確認することを推奨**。ChargeClock は現時点では自動ライセンススキャンを導入していない。

---

## 3. AMLL と歌詞提供元プロジェクトのライセンス

### 3-1. AMLL（`amll-dev/applemusic-like-lyrics`）

- リポジトリ：`https://github.com/amll-dev/applemusic-like-lyrics`
- ライセンス：**GNU Affero General Public License v3.0 only（AGPL-3.0-only）**。
  ルート LICENSE は AGPL v3.0。以前は `package.json` の `license` が `GPL-3.0` と誤記されていたが、2026-05-17 のコミット（#534）で **すべてのパッケージを `AGPL-3.0-only` に訂正**（`packages/*/package.json`）。AMLL Docs の Introduction にも「open-sourced under AGPL v3.0 only」と記載。
- 対象モジュール：`@applemusic-like-lyrics/core`、`react`、`vue`、`lyric`、`ttml` などの npm パッケージ（フロントエンド向け JS/TS ライブラリ群）。
- **ChargeClock の利用状況**：**本体コード・npm パッケージ・WASM 等は一切組み込んでいない。** ChargeClock は Android/Kotlin アプリで、AMLL とは無関係に `api.amll.dev`（AMLL TTML DB の HTTP API）へ GET リクエストし、返ってきた TTML を自前の `TtmlParser` で解析している。
- もし将来、AMLL のコードをコピー・移植・リンクする場合は、**AGPL-3.0 の条項**（配布時のソース提供、改変版のソース公開、ネットワーク提供時の Corresponding Source の提供、ライセンスの継承など）が ChargeClock 全体に及びうる。**現時点では該当しない**。

### 3-2. AMLL TTML DB（`amll-dev/amll-ttml-db`）と API サーバー（`amll-dev/amll-ttml-api`）

- DB リポジトリの LICENSE：**CC0 1.0 Universal**（GitHub 表示）。ただし README に「**外来データ部分は原データ提供元の共享協議に従う。投稿者自作部分は CC0 1.0**」と明記 → **歌詞本文の著作権は元のプラットフォーム・権利者に残る**。CC0 が及ぶのは主に投稿者のタイミング等の作業部分。API から取得した歌詞の表示・利用は権利者との関係で別途判断が必要（未確認）。
- API サーバー `amll-dev/amll-ttml-api`：MIT または Apache-2.0 のデュアル（README 表記。GitHub のライセンス表示は Apache-2.0）。
- 帰属：DB README は「使用時にリポジトリへのリンクや説明、または各歌詞の作者情報を表示すると嬉しい（強制ではない）」。API は `authorIds` / `authorUsernames` を返す。

### 3-3. Unison（`better-lyrics/unison`）

- ソースコード：**AGPL-3.0**（GitHub 表示）。
- データ（API・DB ダンプ）：**Unison Community License 1.0**（2026-11-13 より前に公開されたダンプは ODbL-1.0）。
- 利用者条件：個人（自分用・販売しないプロジェクト）、非営利・学校・図書館・公共団体、**オープンソースプロジェクト（全ソースを OSI 承認ライセンスで公開し、Unison 歌詞が全ユーザー無料）** に限る。**企業・事業者は不可（無料でも不可、2026-11-13 から）**。
- 帰属：`Lyrics from Unison`（曲ページへリンク）＋投稿者の `displayName`（プロフィールへリンク）。**期限 2027-02-07**。詳細は `docs/LYRICS_AUDIT.md` 第 3 章。
- ChargeClock は Unison のコードを組み込んでいない（HTTP API 利用のみ）。**v2.3.0 でコードライセンスを GPL-3.0-only（OSI 承認）に確定し、`LICENSE` も正式本文に差し替えました**。公開時は全ソースがこのリポジトリで公開され、Unison 歌詞を全ユーザーに無料で提供する条件を満たす必要があります。

### 3-4. Better Lyrics（`better-lyrics/better-lyrics`、`better-lyrics/api`）

- 拡張機能・API のリポジトリ：**GPL-3.0**（GitHub 表示）。README に「GPLv3、原著作者の表示と条件を守れば個人・商用利用可」の趣旨。
- API ドキュメント：`© 2026 Better Lyrics. All rights reserved.` と表記。API（`api.betterlyrics.org`）は HTTP 経由でのみ利用しており、GPL コードの配布には当たらない。
- 歌詞その他のコンテンツは第三者に帰属しうる（README に明記）。API 側のローカルキャッシュ・再配布条件は未確認。

### 3-5. LRC.RED

- サイト（`https://lrc.red/api`）にコードライセンスの記載は確認できず（未確認）。API は「Free for anyone, on two conditions」（UA にアプリ名・リンク・連絡先メール、lrc.red へのクレジットとリンク）。
- 歌詞データの権利・出所はサイト上で明示を確認できず（未確認）。

### 3-6. NetEase / QQ Music / KuGou の公式 API・規約

- 公式の歌詞 API・SDK は確認できず。NetEase は非公式エンドポイントを直接利用。QQ Music・KuGou は Better Lyrics 経由。
- 各社の利用規約は知的財産の帰属、無断複製・リンク・转载、商業利用の制限を定めている（`docs/LYRICS_AUDIT.md` 1-5〜1-7 参照）。
- **v2.2.10 でこれら3提供元（QQ Music / NetEase Cloud Music / KuGou）はアプリのコードから完全削除した**（現在の公開準備版はこれらを利用しない。旧設定・旧キャッシュの名前は読み込み時に無視）。

### 3-7. LRCLIB（`tranxuanthang/lrclib`）

- サーバーコード：**MIT**。ただし API terms 3 条で「API の利用許諾のみ。歌詞は第三者の著作権で保護されうる。歌詞の利用・表示・配布に必要な権利取得は利用者の責任」と明記。
- API 条件：UA 識別、レート制限・Retry-After 遵守、適切なキャッシュ。商用アプリの組み込みは登録開発者に対して明示的に許可。

### 3-8. lrcmux（`f1nniboy/lrcmux`）

- ソフトウェア：**MIT**。公開 API は無料・キー不要。元提供元（Deezer / YouTube Music。KuGou 等は v2.3.0 で除外済み）の権利・規約は未確認。

---

## 4. ChargeClock 全体への義務の整理（現状）

1. **実行時に組み込まれた依存（Apache-2.0 の AndroidX / Kotlin）**
   - Apache-2.0 の条件：ライセンスの写しの同梱、著作権・特許・商標・帰属表示の保持、変更ファイルへの変更表示（ChargeClock 自身のソースには変更なし）。NOTICE ファイルがある依存はその内容を再現する必要がある。
   - **実務上**：公開時に `THIRD_PARTY_NOTICES`（またはアプリ内のライセンス画面）に AndroidX / Kotlin / kotlinx-coroutines 等の Apache-2.0 ライセンス文と著作権表示を用意することが望ましい。コピーレフトではないので、ChargeClock のソースを公開する義務は Apache-2.0 からは生じない。
2. **テスト依存（JUnit EPL-1.0、org.json Public Domain、Robolectric Apache-2.0 等）**
   - 配布 APK に含まれないため、再配布時の義務は原則として生じない。
   - EPL-1.0 は GPL 系と互換性がないとされるが、**テストのみで配布物に含まれない**ため、プロジェクト全体のライセンス選択（GPL-3.0 等）への影響は通常ない。念のため専門家確認の余地あり。
3. **AMLL 本体（AGPL-3.0-only）**：組み込んでいないため義務なし。**コードを将来組み込む場合は ChargeClock 全体を AGPL-3.0 互換にし、ソース公開・改変表示・ネットワーク条項への対応が必要**。
4. **Unison（データ：Unison Community License 1.0）**：Unison を利用する限り、①帰属表示（対応期限 2027-02-07。**ライセンス自体の有効期限ではない**）②利用者条件（公開時は OSI 承認ライセンスで全ソース公開＋歌詞無料）を満たす必要がある。**ChargeClock のコードライセンスは v2.3.0 で GPL-3.0-only（OSI 承認）に確定済み**。公開時は全ソース公開と歌詞無料の条件を維持する。
5. **歌詞本文**：全提供元について、コードライセンスは歌詞の権利を許諾しない。公開アプリでの表示・キャッシュ・再配布の許諾は別途（権利者・各提供元との関係で判断）。

---

## 5. プロジェクトライセンスの確定と候補比較（2026-12-24 確定：GPL-3.0-only）

> **確定事項（2026-12-24）**：依頼主の決定により、プロジェクトのコードライセンスは **GPL-3.0-only** としました。
> `LICENSE` は正式な GNU GPL v3.0 本文に差し替え済みで、冒頭に `Copyright (C) 2026 umeonigiri10` と「コードのみに適用、歌詞・楽曲・提供元データは各権利者に帰属」の注記を置いています（本名・個人メールは記載しません）。
> 以下の比較表は決定までの検討記録です。

| 候補 | OSI 承認 | Unison のオープンソース条件 | ランタイム依存（Apache-2.0）との互換性 | 義務の重さ | 所感 |
| --- | --- | --- | --- | --- | --- |
| **GPL-3.0-only** | ○ | ○（全ソース公開＋歌詞無料が前提） | ○（Apache-2.0 コードを組み込んで GPLv3 全体として配布可能。NOTICE 等の表示は保持） | 配布時にソース・改変部分の公開義務（コピーレフト）。ネットワーク条項なし | コミュニティ主導・歌詞エコシステム（lrcmux/Unison 周辺）と親和性が高い。サードパーティが改変版を閉じて配布できない |
| **AGPL-3.0-only** | ○ | ○ | ○ | GPL-3.0 に加え、ネットワーク経由で改変版を提供する場合のソース提供義務 | このアプリはローカル動作が中心でネットワーク条項の実益は薄い。AMLL 本体を将来組み込むなら整合しやすい |
| **Apache-2.0** | ○ | ○（OSI 承認・全ソース公開は同じ） | ○（自プロジェクトの標準的選択） | ライセンス・NOTICE の同梱、改変表示。ソース公開義務なし | Android アプリとして扱いやすく、利用者・貢献者を増やしやすい。コピーレフトなし |
| **MIT** | ○ | ○ | ○ | 著作権・許諾表示の保持のみ | 最も簡潔。同様に緩やか |

**現時点のメモ（判断は依頼主・公開時に行う）**

- Unison を公開アプリで使い続けるなら、いずれの候補でも **「公開リポジトリで全ソースを公開し、Unison 歌詞を全ユーザー無料で提供する」** ことが条件（有料ティア自体は可）。
- **確定：GPL-3.0-only**。コピーレフトにより、サードパーティが改変版を閉じて配布できないようにしつつ、OSI 承認ライセンスとして Unison の条件を満たす。
- **歌詞本文・提供元データはこのライセンスに含まれない**旨を README と LICENSE 冒頭に明記済み。
- `LICENSE` は未確定プレースホルダーから正式な GNU GPL v3.0 本文へ差し替え済み。

---

## 6. 専門家確認が必要な論点

1. **歌詞の表示・キャッシュ・再配布の適法性**（LRC.RED、Better Lyrics、lrcmux の元提供元、Unison など。非公式ルートの NetEase / QQ Music / KuGou は v2.2.10 で削除済み）。日本の著作権法（引用・私的複製の範囲、公衆送信・表示）、各国の権利処理、提供元規約との整合。
2. **Unison Community License 1.0 の全文と「オープンソースプロジェクト」条件の解釈**（公開アプリの無料提供、有料ティアの有無、OSI 承認ライセンスの選択）。2027-02-07 は帰属表示の対応期限（ライセンス自体の有効期限ではない）で、帰属表示をしないアプリの API アクセス停止リスク。
3. **Apache-2.0 依存の NOTICE 同梱・表示の要否**と、アプリ内ライセンス表示の具体的な実装（AndroidX には NOTICE ファイルを持つものがある）。
4. **JUnit EPL-1.0 とテストのみの依存**が、GPL-3.0 系を選んだ場合のプロジェクト全体のライセンス互換性に与える影響（一般的には配布物に含まれないので問題になりにくいが、念のため）。
5. **将来 AMLL 本体（AGPL-3.0-only）や Unison/Better Lyrics の GPL/AGPL コードを組み込む場合**のライセンス整合性とソース公開義務の範囲。
6. **商標・名称**（「ChargeClock」、提供元名・ロゴの表示、AMLL/Unison/Better Lyrics/LRCLIB 等の名称使用）。

---

## 7. 確認した主な URL（確認日 2026-12-23）

- AMLL 本体 LICENSE / README：`https://github.com/amll-dev/applemusic-like-lyrics`（AGPL-3.0-only。package.json 訂正コミット 251e1fb）
- AMLL Docs Introduction：`https://amll.dev/en/guides/overview/intro.html`
- AMLL HTTP API Overview / Native Endpoints：`https://amll.dev/en/reference/http-api/overview.html`、`https://amll.dev/en/reference/http-api/native.html`
- AMLL TTML DB：`https://github.com/amll-dev/amll-ttml-db`（CC0 1.0、外来データは原提供元に従う）
- AMLL TTML API：`https://github.com/amll-dev/amll-ttml-api`（MIT / Apache-2.0）
- Unison：`https://github.com/better-lyrics/unison`、`https://docs.betterlyrics.org/unison`、`https://unison.betterlyrics.org/downloads`
- Better Lyrics：`https://github.com/better-lyrics/better-lyrics`（GPL-3.0）、`https://github.com/better-lyrics/api`、`https://docs.betterlyrics.org/`
- LRCLIB：`https://github.com/tranxuanthang/lrclib`（MIT）、`https://lrclib.net/developers/terms`、`https://lrclib.net/terms`
- LRC.RED：`https://lrc.red/api`
- lrcmux：`https://github.com/f1nniboy/lrcmux`（MIT）、`https://lrcmux.dev/docs`
- AndroidX ライセンス：`https://github.com/androidx/androidx/blob/androidx-main/LICENSE.txt`（Apache-2.0）
- org.json：`https://github.com/stleary/JSON-java`（2024 以降 Public Domain）
- QQ Music / TME 規約：`https://y.qq.com/y/static/protocol/car_service.html`、`https://www.tencentmusic.com/zh-cn/protocol.html`
- 酷狗 規約：`https://m.kugou.com/html/agreement.html`
- NetEase 規約：`https://y.music.163.com/g/yida/6f6572a0d6cb4254b2d445507158e11f`
