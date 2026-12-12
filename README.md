# ReceiptAutoScan Android

領収書をカメラでスキャンし、OCRで読み取って端末内に保存・CSV出力するアプリ。

## 画面構成
画面下部のフッターでメインウィンドウを切り替える。

| タブ | 内容 |
|---|---|
| スキャン | 撮影中の映像とスキャンボタン。スキャンするとOCR結果（取引先・金額・日付・摘要）のウィンドウが出る。「保存」で確定、「撮り直す」で破棄。 |
| PC連携 | 枠のみ（準備中） |
| 一覧 | 件数、エクスポート（全件CSV）、全件削除。各行はサムネイル・日付・取引先・摘要・金額・削除。行をタップで編集画面へ。 |
| 設定 | 借方科目・貸方科目の編集、CSVフォーマットのカスタマイズ（枠のみ・準備中）。 |

- 編集画面：サムネイル、日付・取引先・摘要・金額、仕訳（借方・貸方）。ヘッダのごみ箱でこの1件を削除、保存で確定。
- 勘定科目編集：ON/OFF、∧∨で並び替え、＋で追加。ONの科目だけが仕訳の選択肢に出る。
- 同じ日付・取引先・金額のデータがあると、保存前に確認を出す。

## データ
- Room(SQLite)で端末内に保存。DBバージョン2（v1からの移行あり：勘定科目→借方、支払方法→貸方、日付は yyyy/MM/dd に統一）。
- 領収書画像はアプリ専用領域（`files/receipts`）に縮小して保存し、削除時に一緒に消す。
- CSV列：取引日, 取引先, 摘要, 金額, 借方, 貸方（UTF-8 BOM付き、CRLF）。

## コード構成
- `MainActivity` … フッターと画面の切り替え
- `ui/` … 各画面（`ScanScreen` `ListScreen` `EditScreen` `SettingsScreen` `AccountListScreen` `PlaceholderScreen`）
- `data/` … Room（`ReceiptEntity` `AccountEntity` と DAO、移行処理）
- `util/` … OCRテキストの解析（`ReceiptParser`）、画像保存、CSV出力

## ビルドとテスト
Android Studio でこのフォルダを開き、Gradle Sync 後に `app` を実行する（SDK Platform 35）。

```
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

テストは OCR 解析・CSV 出力の単体テストと、Robolectric による DB 移行・各画面の動作確認。
画面テストを実行すると `app/build/screenshots/` に各画面の画像が保存される。
カメラ撮影と実際のOCR精度は実機で確認すること。

## 開発用：OCRの生テキストを取り出す

読み取りルールを調べるため、デバッグビルド（Android Studio から入れたアプリ）では、スキャンするたびに
OCRの生テキストと各行の位置を、画像と同じ場所に `receipt_XXXX.jpg.ocr.json` として保存します。
リリースビルドでは保存しません。

- 保存済みの画像をまとめて読み取り直すとき：設定画面の「開発者向け」→「保存済み画像を再OCRして生テキストを保存」
- PCへの取り出し（PowerShell）：

```powershell
mkdir "$HOME\Desktop\receipts"
foreach ($f in (adb shell run-as com.example.receiptscan ls files/receipts)) { $f = $f.Trim(); cmd /c "adb exec-out run-as com.example.receiptscan cat files/receipts/$f > `"$HOME\Desktop\receipts\$f`"" }
```

領収書には個人情報が含まれるため、取り出した画像や ocr.json はリポジトリにコミットしないこと。
