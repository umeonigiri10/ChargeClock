# ChargeClock デザインシステム基準（v2.3.16）

ChargeClock の UI は **Google Material 3 Expressive（M3E / `material3:1.5.0`）を主軸**とし、
その上で 6 つの公式デザインシステムの設計ルールを照らし合わせて統一する。

この文書は「何を優先するか」「どの値を使うか」「監査で何を直したか」を 1 ファイルにまとめた正。
実体のトークンは `app/src/main/java/com/umeonigiri/chargescreensaver/ui/DesignSystem.kt`
（`CcSpace` / `CcRadius` / `CcType` / `CcAlpha` / `CcTouch` / `CcLayout` / `CcColor`）。

---

## 1. 主軸（絶対に崩さないもの）

| 項目 | ルール | 実装 |
| --- | --- | --- |
| テーマ | `MaterialExpressiveTheme`。動的カラー（壁紙 / ジャケット色）をそのまま使う | `ui/Theme.kt` |
| 形状 | `ExpressiveShapes`（8 / 12 / 20 / 28 / 36dp）を既定の角丸にする | `ui/Theme.kt` |
| モーション | `MotionScheme.expressive().slowerMotion()` = **0.75倍速**。ジャケット⇄歌詞の共有部品の移動は `TabMoveEasing`・427ms | `ui/Motion.kt` |
| 面の階層 | 影ではなくトーナルな面（`surfaceContainerLow`〜`Highest`、ジャケット色を混ぜた半透明）で区切る | `ui/PlayerM3.kt` |
| アイコン操作 | `M3eTonalIconButton` / `M3ePlayButton`（押すと円→角丸四角へ形が変わる） | `ui/M3eButtons.kt` |
| シークバー | 再生中だけ波打つ `LinearWavyProgressIndicator`＋縦長の角丸サム | `ui/PlayerControls.kt` |

v2.3.12〜v2.3.15 の確定仕様（歌唱中だけのグロー・終了後約350msで消灯、文字本体は常に白、
歌詞左揃え、モード切替アニメ、縦横独立の歌詞表示設定、フォントサイズ連携、固定署名）は
この文書の変更で一切触らない。

---

## 2. 参照する 6 つのデザインシステム

| システム | 採用する考え方 | ChargeClock での落とし所 |
| --- | --- | --- |
| **Google Material Design 3** | 4dp グリッド・動的カラー・トーン・Expressive の形状とモーション（主軸） | `MaterialExpressiveTheme`、`ExpressiveShapes`、`CcSpace` の 4dp ステップ |
| **Apple HIG** | 明確な視覚階層（見出し／本文／補足）と 44pt 以上のヒット領域 | `CcType` の役割、`CcTouch.CompactMin = 44dp` |
| **Microsoft Fluent 2** | 4/8dp の一貫した余白リズム、控えめな角丸の段階 | `CcSpace.S/M/L/XL`、`CcRadius` |
| **IBM Carbon** | 2dp のハーフステップは光学的補正だけ、面の重なりはトーンで区切る | `CcSpace.Hair = 2dp` の限定使用、影 0dp のプレーヤー通知カード |
| **Atlassian Design System** | 8dp 間隔のスペーシング、44px の最小タッチ領域、状態の明示 | `CcSpace.S/M`、`CcTouch`、`CcAlpha.Disabled = 0.38` |
| **Ant Design** | 4/8dp グリッド、ブレークポイント、最大幅のアダプティブ | `CcLayout`（最大幅 640dp・360/600/840dp の目安） |

---

## 3. トークン

### 3.1 Spacing（余白・間隔）

4dp グリッド。`Hair = 2dp` は区切り線・バッジなど光学的な微調整だけに使う。

| トークン | 値 | 用途の例 |
| --- | --- | --- |
| `CcSpace.Hair` | 2dp | バッジの上下、区切り線の前後、最小の罫線間隔 |
| `CcSpace.XS` | 4dp | アイコンと文字、タイトと歌手名、小さなチップの間 |
| `CcSpace.S` | 8dp | 行の上下余白、カード同士、ボタン間 |
| `CcSpace.M` | 12dp | カード内の上下、セクション内の区切り |
| `CcSpace.L` | 16dp | 設定の左右、カード内の左右、シートの左右 |
| `CcSpace.XL` | 20dp | プレーヤーの左右、設定詳細の上下 |
| `CcSpace.XXL` | 24dp | 画面下の余白、大きなボタンのアイコン |
| `CcSpace.XXXL` | 32dp | 大きな見出し上の余白 |
| `CcSpace.Huge` / `Giant` | 40 / 48dp | 大きなブロック間、タップ領域基準 |

セマンティック: `ScreenHorizontal(16)`・`PlayerSide(20)`・`CardHorizontal(16)`・`CardVertical(12)`・
`SectionGap(12)`・`CardGap(8)`・`RowVertical(8)`・`PillHorizontal(12)`。

**監査で整理した端数**: 7 / 9 / 13 / 17 / 19 / 34 / 38 / 42 / 46 / 54dp のような意図のない値を
上下左右 2dp 以内で 4dp グリッドへ寄せた（例: 通知カード余白 13→12、ヘッダー間 7→8、
編集バーの余白 6/3→8/4、設定の行 7→8、ボタン高 42→44）。レイアウト計算テストが参照する
定数（`PlayerModeStyle`・`MediaBandStyle` の寸法）は、意味が変わらない範囲で値を揃えている。

### 3.2 Shape（角丸）

`ExpressiveShapes` が既定値。個別指定は下のトークンから選ぶ。

| トークン | 値 | 用途 |
| --- | --- | --- |
| `CcRadius.ExtraSmall` | 8dp | 小さなアイコン枠・バッジ |
| `CcRadius.Small` | 12dp | 小さな道具・丸ピル枠・設定ヘッダーのアイコン枠 |
| `CcRadius.Row` | 16dp | 選択肢の行、小さなカード |
| `CcRadius.Medium` | 20dp | カード・グループ・設定の行 |
| `CcRadius.Large` | 28dp | シート・大きなパネル・グループカード |
| `CcRadius.ExtraLarge` | 36dp | 特大パネル |
| `CcRadius.Artwork` | 20dp | ジャケット（アルバムアート） |
| `CcRadius.Card` | 22dp | 通知カード（1枚表示） |
| `CcRadius.MiniArtwork` | 12dp | 歌詞タブのミニジャケット |

### 3.3 Typography（文字の階層）

役割から選ぶ。サイズだけで階層が伝わるように、見出しと本文の差を 2 段以上空ける。

| 役割 | トークン | サイズ | 太さ | 行間 | 使う場所 |
| --- | --- | --- | --- | --- | --- |
| クロック見出し | `CcType.ClockHeader` | 25sp | SemiBold | — | プレーヤー上部の時計 |
| ページ見出し | `CcType.PageTitle` | 24sp | Bold | — | 設定トップ「ChargeClock」、カテゴリー名 |
| シート見出し | `CcType.SheetTitle` | 18sp | Bold | — | 歌詞の提供元シート |
| カード題名 | `CcType.CardTitle` | 17sp | SemiBold | 19sp | 通知カードの送信者 |
| セクション見出し | `CcType.SectionTitle` | 15sp | SemiBold（見出し）/ Normal（行） | — | 設定の行 | 
| 行タイトル | `CcType.RowTitle` | 14sp | Medium〜SemiBold | — | 歌手名、リスト項目、選択値 |
| 本文 | `CcType.Body` | 13sp | Normal〜SemiBold | 17〜18sp | 設定の説明、ボタン文言 |
| ラベル | `CcType.Label` | 12sp | Medium〜SemiBold | 15sp | ピル、状態、検索結果、シート副題 |
| キャプション | `CcType.Caption` | 11sp | Normal〜Medium | 15〜16sp | クレジット、通知の見出し行、補足 |
| マイクロ | `CcType.Micro` | 10sp | Normal〜Medium | 13〜15sp | 時刻、目印、バッジ、最小の注記 |

プレーヤーの曲名（26sp）・歌手名（14sp）・歌詞（現在行21sp／前後15sp）は `PlayerModeStyle` の
定数が正で、上の役割に沿う。v2.3.16 で歌手名を 14.5→14sp に揃えた。

### 3.4 Alpha（不透明度とコントラスト）

アンビエントやスモーク地の上に載る補足文字は、**10〜11sp でも 0.72 未満にしない**。
背景地に透ける面では、alpha は文字色に掛ける前に 0.72 以上を確保する。

| トークン | 値 | 用途 |
| --- | --- | --- |
| `CcAlpha.Full` | 1.0 | 主文字 |
| `CcAlpha.Secondary` | 0.78 | 第2階層（歌手名・サブタイトル）、`PlayerM3Colors.onSurfaceVariant` |
| `CcAlpha.Caption` | 0.72 | 10〜11sp の補足・ヒント・クレジット・古いメッセージ行 |
| `CcAlpha.Disabled` | 0.38 | 無効 |
| `CcAlpha.Divider` | 0.30 | 輪郭・区切り |
| `CcAlpha.Track` | 0.16 | 未再生トラック・下地 |
| `CcAlpha.Scrim` | 0.52 | シート背後の幕 |
| `CcAlpha.Smoke` | 0.97 | 編集バーなど濃いスモークの地 |

`PlayerM3Colors.onSurfaceFaint` は 0.42→0.58 へ引き上げた（歌詞クレジット・タイミング調整の凡例）。
`LyricsAttribution.ALPHA` は 0.65→0.72。

### 3.5 Touch（タップ領域）

| トークン | 値 | 用途 |
| --- | --- | --- |
| `CcTouch.MinTarget` | 48dp | 原則の最小タップ領域（M3 標準・余裕のある画面） |
| `CcTouch.CompactMin` | 44dp | プレーヤー・編集バーなど密度の高い画面の最小 |

- 閉じる（プレーヤーヘッダー）38→44dp、タイミング調整の× 36→44dp、通知の「共通に戻す」約20→44dp、
  歌詞提供元シートのリンク 28→44dp、編集の案内カードの× 36→44dp、レイアウト編集の各ボタン
  38/40/42→44dp に拡大した。
- プレーヤーの外側ボタン（-10秒・タイミング調整）46→48dp。
- M3 の `Surface(onClick)` / `IconButton` は既定で最小インタラクティブサイズ（48dp、
  編集バーでは 44dp を `LocalMinimumInteractiveComponentSize` で指定）を持つ。自前の
  `Modifier.clickable` を付ける場合は、`heightIn(min = CcTouch.*)` を必ず添える。

### 3.6 Layout（レスポンシブ）

| トークン | 値 | 意味 |
| --- | --- | --- |
| `CcLayout.MaxContentWidth` | 640dp | 設定画面の本文の最大幅。広幅では左右中央に寄せる |
| `CcLayout.CompactWidthDp` | 360dp | 狭幅スマホの目安 |
| `CcLayout.MediumWidthDp` | 600dp | 大画面・横持ちの目安 |
| `CcLayout.ExpandedWidthDp` | 840dp | タブレット・展開幅の目安 |

- 設定トップ・カテゴリー詳細は `wrapContentWidth(Alignment.CenterHorizontally)` ＋
  `widthIn(max = CcLayout.MaxContentWidth)` で、360dp では全幅、広幅では中央寄せ。
- プレーヤーの縦画面は幅 360〜411dp でジャケットが画面に収まるよう `PlayerModeStyle` の
  割合計算（`ART_WIDTH_RATIO_FILLED` など）を使う。横画面は `OrientationLayout`（左ペイン 38%）の
  2 列。余白は `PlayerSide = 20dp`、上端は 40dp（横画面 20dp）を最低確保。
- 設定の行・ピルは幅が狭いとき省略（Ellipsis）で折り返し崩れを防ぎ、`maxLines = 1` のラベルは
  文字を拡大設定にしてもはみ出さないよう `softWrap = false` / `TextOverflow` を併用する。

### 3.7 Color（固定色のトークン）

`ColorScheme` に属さない、画面をまたいで同じ値を使う地色だけ `CcColor` に置く。
動的カラーで変わる色は必ず `MaterialTheme.colorScheme` / `PlayerM3Colors` から取る。

| トークン | 値 | 用途 |
| --- | --- | --- |
| `CcColor.EditBarSurface` | `#1B1B1F` | 配置編集モードの上部バー |
| `CcColor.PanelOverlayBase` | `#101014` | タイミング調整パネルの地（不透明） |
| `CcColor.OnLightContainer` | `#101012` | 明るいコンテナ上の文字 |
| `CcColor.QuickPanelSurface` | `#131317` | クイックパネル（折りたたみ） |
| `CcColor.QuickPanelExpandedSurface` | `#17171A` | クイックパネル（展開） |

---

## 4. 画面ごとのルール

### プレーヤー（`PlayerMode.kt` / `PlayerSongTab.kt` / `PlayerLyricsTab.kt` / `PlayerControls.kt` / `PlayerTimingPanel.kt`）
- 左右余白 20dp（`CcSpace.PlayerSide`）。上端は最低 40dp、横画面は 20dp。
- ヘッダー高さ 44dp・閉じる 44dp・時計 25sp（`CcType.ClockHeader`）・バッテリー行 12sp（`CcType.Label`）。
- 操作ボタンは 66（再生）/ 52（前へ・次へ）/ 48（-10秒・タイミング）。全て 44dp 以上。
- 文字は白を基本とし、二次情報は `onSurfaceVariant`（0.78）、最小注記は `onSurfaceFaint`（0.58）以上。

### 設定（`SettingsScreen.kt` / `SettingsCategoryScreen.kt` / `SettingsComponents.kt`）
- 左右 16dp、カード内 16×12dp、グループ間 12dp、行の上下 8dp（行の高さ 48dp 以上）。
- グループカードの角丸は 28dp（`CcRadius.Large`）、行の選択・戻るピルは 48dp のタップ領域。
- ピル・セグメントは 12sp（`CcType.Label`）、見出しは 15sp（`CcType.SectionTitle`）、本文 13sp。

### 編集バー（`ScreensaverScreen.kt` / `ScreensaverScreenSupport.kt`）
- 地色 `CcColor.EditBarSurface` 97%・角丸 28dp（`CcRadius.Large`）・余白 8×4dp・チップ間 4dp。
- 各チップは最小 44dp（`LocalMinimumInteractiveComponentSize provides CcTouch.CompactMin`）。
  狭い縦画面で折り返すため、コンパクトなチップだけ左右 9dp（v2.3.11 の調整を維持）。
- 案内カードの閉じるボタンは 44dp、文字は 11sp（`CcType.Caption`）。

### 通知カード（`NotificationCardMetrics.kt` / `NotificationCardViews.kt`）
- 1枚: 余白 16×12、間隔 8、角丸 22、送信者 17sp / 本文 14sp（2行）。
- 2枚: 余白 12×8、間隔 8、角丸 20、送信者 14sp / 本文 12sp（1行）。
- 3枚以上: 余白 12×6、間隔 4、角丸 16、送信者 13.5sp / 本文 11.5sp（1行）。
- プレーヤーの通知カードは上下 10dp・影 0dp（黒い四角の修正を維持、v2.3.9）。
- 補足・ヒント・保留中・古いメッセージ行は `CcAlpha.Caption`（0.72）以上。

---

## 5. v2.3.16 の監査で直したファイル一覧

| ファイル | 変更内容 |
| --- | --- |
| `ui/DesignSystem.kt`（新規） | トークン（Space / Radius / Type / Alpha / Touch / Layout / Color）を単一の正として定義 |
| `ui/PlayerModeStyle.kt` | 閉じる 38→44、ヘッダー 40→44、外側ボタン 46→48、歌手名 14.5→14sp、ジャケット角丸 18→20 |
| `ui/PlayerMode.kt` | ヘッダーの余白・バッテリーアイコン 14→16・文字サイズをトークン化、歌詞クレジット 10sp を `CcType.Micro` に |
| `ui/PlayerM3.kt` | 固定色を `CcColor` へ、`onSurfaceVariant` 0.66→0.78・`onSurfaceFaint` 0.42→0.58（コントラスト改善） |
| `ui/PlayerTimingPanel.kt` | 余白 18/10/14→16/8/16、閉じる 36→44、`共通に戻す` に 44dp タップ領域、凡例を `onSurfaceVariant` と `CcType.Micro` へ |
| `ui/NotificationCardMetrics.kt` | 余白 13→12 / 9→8 / 8→6、間隔 7→8 / 6→4、角丸 18→20、文字 14.5→14 / 12.5→12、バッジ余白を 4 の倍数へ |
| `ui/NotificationCardViews.kt` | 補足・ヒント・保留中・古い行・「ほか N件」の alpha を 0.5〜0.65→0.72 へ、見出しヒント 10.5→11sp |
| `ui/SettingsScreen.kt` | 最大幅を `CcLayout.MaxContentWidth` にして広幅で中央寄せ、余白 12/16 をトークンへ、起動ボタン 54→56、見出しアイコン 42→44・角丸 14→12、行の角丸 18→20・上下 7→8、文字を `CcType` へ |
| `ui/SettingsCategoryScreen.kt` | 最大幅・中央寄せ、戻るピル余白 14→16、見出し・本文サイズを `CcType` へ、振動設定の余白・文字をトークン化 |
| `ui/SettingsComponents.kt` | グループカード角丸 24→28・余白 16×12、行の上下 8、ピル・スイッチ・並び替え行の文字を `CcType` へ、無効 alpha を `CcAlpha.Disabled` へ |
| `ui/ScreensaverScreen.kt` | 編集バーの地色・角丸 26→28・余白 6/3→8/4、案内カードの× 36→44、案内文 11sp を `CcType.Caption` に |
| `ui/LyricProviderSheet.kt` | シート下余白 18→16、リンクボタン 28→44dp、選択行の角丸 16→`CcRadius.Row`・余白 12、文字を `CcType` へ |
| `ui/LayoutEditorContent.kt` / `LayoutLibraryList.kt` / `LayoutScheduleCategory.kt` / `SettingsNewsCategory.kt` | 38/40/42dp のボタン高を 44dp（`CcTouch.CompactMin`）へ |
| `ui/PlayerSongTab.kt` / `PlayerLyricsTab.kt` / `LyricsAttribution.kt` | クレジット・副題・クレジット alpha を `CcType` / `CcAlpha` へ（`LyricsAttribution.ALPHA` 0.65→0.72） |
| `ui/widgets/WidgetQuickPanel.kt` | 固定の地色を `CcColor` へ |

---

## 6. 新しい UI を足すときのチェックリスト

1. M3E の部品（`MaterialTheme.colorScheme`・`ExpressiveShapes`・`MotionScheme` 0.75倍速）を使う。
2. 余白・角丸・文字・alpha は `CcSpace` / `CcRadius` / `CcType` / `CcAlpha` から選ぶ。
   4dp グリッドに乗らない値はコメントで理由を書く（光学的調整は 2dp まで）。
3. タップするものは 44dp 以上（余裕があれば 48dp）。自前 `clickable` には `heightIn(min = ...)`。
4. 半透明の面の上の補足文字は alpha 0.72 以上。コントラストの低い固定色を新しく作らない。
5. 幅 360dp と横画面で崩れないことを確認し、広幅の本文は `CcLayout.MaxContentWidth` で中央寄せ。
6. 既存の寸法定数（`PlayerModeStyle` / `MediaBandStyle`）を変えたら、その定数を参照している
   レイアウト計算テストへの影響を確認する。
